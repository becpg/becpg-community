package fr.becpg.repo.product.report;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.namespace.QName;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PackModel;
import fr.becpg.repo.helper.ExcelHelper;
import fr.becpg.repo.helper.ExcelHelper.ExcelCellStyles;
import fr.becpg.repo.helper.impl.AttributeExtractorServiceImpl.AttributeExtractorStructure;
import fr.becpg.repo.product.ProductService;
import fr.becpg.repo.product.data.CharactDetails;
import fr.becpg.repo.product.data.CharactDetailsValue;
import fr.becpg.repo.report.search.impl.DefaultExcelReportSearchPlugin;
import fr.becpg.repo.report.search.impl.ExcelExportCache;
import fr.becpg.repo.repository.L2CacheSupport;

/**
 * <p>Exports the packaging material list of a product with what brings each material: one row
 * per packaging, packaging component or component of the composition, instead of one row per
 * material. The breakdown is the one the material details of the product show, computed on
 * demand: nothing of it is stored on the material list.</p>
 *
 * <p>A sheet asks for it with the {@code MaterialSources} parameter on its {@code TYPE} row. Each
 * row carries the columns of the material line it details, plus the {@code dyn_materialSource*}
 * columns. Rows of every depth are written, a packaging and then the components it is made of:
 * a total must be taken at a single depth.</p>
 *
 * @author matthieu
 */
@Service
public class PackMaterialSourceExcelReportSearchPlugin extends DefaultExcelReportSearchPlugin {

	/** Sheet parameter asking for the breakdown of the materials by source. */
	public static final String PARAM_MATERIAL_SOURCES = "MaterialSources";

	/** Name of what brings the material: a packaging, a packaging component or a component of the composition. */
	public static final String COLUMN_SOURCE = "dyn_materialSource";

	/** beCPG code of the source, empty for a packaging component. */
	public static final String COLUMN_SOURCE_CODE = "dyn_materialSourceCode";

	/** Name of what the source belongs to: the packaging of a component, the product for a first level source. */
	public static final String COLUMN_SOURCE_PARENT = "dyn_materialSourceParent";

	/** Depth of the source, 0 for what the product uses directly. */
	public static final String COLUMN_SOURCE_LEVEL = "dyn_materialSourceLevel";

	/** Weight of the material the source brings, in grams. */
	public static final String COLUMN_SOURCE_WEIGHT = "dyn_materialSourceWeight";

	private static final int ALL_LEVELS = -1;

	@Autowired
	private ProductService productService;

	/** {@inheritDoc} */
	@Override
	public boolean isDefault() {
		return false;
	}

	/** {@inheritDoc} */
	@Override
	public boolean isApplicable(QName itemType, String[] parameters) {
		if (!PackModel.PACK_MATERIAL_LIST_TYPE.equals(itemType) || (parameters == null)) {
			return false;
		}
		for (String parameter : parameters) {
			if ((parameter != null) && parameter.contains(PARAM_MATERIAL_SOURCES)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * {@inheritDoc}
	 *
	 * The packagings of an entity are loaded once for all its material lines: the breakdown reads
	 * the same packaging for every material it is made of.
	 */
	@Override
	protected int fillEntityListRows(Sheet sheet, NodeRef entityNodeRef, QName mainType, QName itemType, int rownum,
			AttributeExtractorStructure keyColumn, List<AttributeExtractorStructure> metadataFields, ExcelExportCache cache,
			ExcelCellStyles excelCellStyles, boolean includeEmpty) {

		SheetRows rows = new SheetRows(sheet, entityNodeRef, extractKey(entityNodeRef, keyColumn), metadataFields, excelCellStyles, rownum);
		Map<String, Object> entityItems = getEntityProperties(entityNodeRef, mainType, metadataFields, cache);

		L2CacheSupport.doInCacheContext(() -> {
			for (List<NodeRef> materialLines : materialLinesByLevel(entityNodeRef, itemType).values()) {
				CharactDetails details = productService.formulateDetails(entityNodeRef, PackModel.PACK_MATERIAL_LIST_TYPE, null, materialLines,
						ALL_LEVELS);
				for (NodeRef materialLine : materialLines) {
					Map<String, Object> lineItems = doExtract(materialLine, itemType, metadataFields, nodeService.getProperties(materialLine), cache);
					lineItems.putAll(entityItems);
					appendSources(rows, materialLine, lineItems, details);
				}
			}
		}, false, false);

		if (includeEmpty && (rows.rownum == rownum)) {
			return createEmptyEntityRow(sheet, rownum, rows.key, metadataFields, entityItems, excelCellStyles);
		}
		return rows.rownum;
	}

	/**
	 * Material lines of the entity grouped by packaging level, the breakdown being computed for
	 * one level at a time. The component lines of a composite material only detail it and are left out.
	 */
	private Map<Serializable, List<NodeRef>> materialLinesByLevel(NodeRef entityNodeRef, QName itemType) {
		Map<Serializable, List<NodeRef>> linesByLevel = new LinkedHashMap<>();
		for (NodeRef materialLine : getListItems(entityNodeRef, itemType)) {
			if (nodeService.getProperty(materialLine, BeCPGModel.PROP_PARENT_LEVEL) == null) {
				Serializable level = nodeService.getProperty(materialLine, PackModel.PROP_PACK_MATERIAL_LIST_LEVEL);
				linesByLevel.computeIfAbsent(level, key -> new ArrayList<>()).add(materialLine);
			}
		}
		return linesByLevel;
	}

	private void appendSources(SheetRows rows, NodeRef materialLine, Map<String, Object> lineItems, CharactDetails details) {
		NodeRef material = associationService.getTargetAssoc(materialLine, PackModel.ASSOC_PACK_MATERIAL_LIST_MATERIAL);
		List<CharactDetailsValue> sources = material != null ? details.getData().get(material) : null;
		if (sources == null) {
			return;
		}
		for (CharactDetailsValue source : sources) {
			Map<String, Object> item = new LinkedHashMap<>(lineItems);
			item.putAll(sourceColumns(rows.entityNodeRef, source));
			appendRow(rows, materialLine, item);
		}
	}

	private Map<String, Object> sourceColumns(NodeRef entityNodeRef, CharactDetailsValue source) {
		NodeRef sourceNodeRef = source.getKeyNodeRef();
		NodeRef parentNodeRef = source.getParentNodeRef() != null ? source.getParentNodeRef() : entityNodeRef;
		Map<String, Object> columns = new LinkedHashMap<>();
		columns.put(COLUMN_SOURCE, attributeExtractorService.extractPropName(sourceNodeRef));
		columns.put(COLUMN_SOURCE_CODE, codeOf(sourceNodeRef));
		columns.put(COLUMN_SOURCE_PARENT, attributeExtractorService.extractPropName(parentNodeRef));
		columns.put(COLUMN_SOURCE_LEVEL, source.getLevel());
		columns.put(COLUMN_SOURCE_WEIGHT, source.getValue());
		return columns;
	}

	/** beCPG code of a source, left empty when the user exporting may not read the source. */
	private Serializable codeOf(NodeRef sourceNodeRef) {
		if (permissionService.hasReadPermission(sourceNodeRef) != AccessStatus.ALLOWED) {
			return null;
		}
		return nodeService.getProperty(sourceNodeRef, BeCPGModel.PROP_CODE);
	}

	private void appendRow(SheetRows rows, NodeRef materialLine, Map<String, Object> item) {
		for (AttributeExtractorStructure metadataField : rows.metadataFields) {
			if (metadataField.isFormulaField()) {
				item.put(metadataField.getFieldName(), formulaValue(rows.entityNodeRef, materialLine, metadataField, item));
			}
		}

		Row row = rows.sheet.createRow(rows.rownum++);
		int cellNum = 0;
		row.createCell(cellNum++).setCellValue(HEADER_VALUES);
		if (rows.key != null) {
			row.createCell(cellNum++).setCellValue(String.valueOf(rows.key));
		}
		ExcelHelper.appendExcelField(rows.metadataFields, null, item, rows.sheet, row, cellNum, rows.rownum, null, rows.excelCellStyles);
	}

	private Object formulaValue(NodeRef entityNodeRef, NodeRef materialLine, AttributeExtractorStructure field, Map<String, Object> item) {
		String fieldName = field.getFieldName();
		if (fieldName.startsWith("formula") || fieldName.startsWith("dyn_") || fieldName.startsWith("image_")) {
			return eval(entityNodeRef, materialLine, field.getFormula(), item);
		}
		return field.getFormula();
	}

	/** Where the rows of an entity are written, and the row reached so far. */
	private static final class SheetRows {

		private final Sheet sheet;
		private final NodeRef entityNodeRef;
		private final Serializable key;
		private final List<AttributeExtractorStructure> metadataFields;
		private final ExcelCellStyles excelCellStyles;
		private int rownum;

		private SheetRows(Sheet sheet, NodeRef entityNodeRef, Serializable key, List<AttributeExtractorStructure> metadataFields,
				ExcelCellStyles excelCellStyles, int rownum) {
			this.sheet = sheet;
			this.entityNodeRef = entityNodeRef;
			this.key = key;
			this.metadataFields = metadataFields;
			this.excelCellStyles = excelCellStyles;
			this.rownum = rownum;
		}
	}
}
