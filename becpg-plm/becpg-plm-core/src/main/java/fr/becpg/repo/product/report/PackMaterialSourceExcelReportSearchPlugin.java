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
import fr.becpg.model.PLMModel;
import fr.becpg.model.PackModel;
import fr.becpg.repo.helper.ExcelHelper;
import fr.becpg.repo.helper.ExcelHelper.ExcelCellStyles;
import fr.becpg.repo.helper.impl.AttributeExtractorServiceImpl.AttributeExtractorStructure;
import fr.becpg.repo.product.ProductService;
import fr.becpg.repo.product.data.CharactDetails;
import fr.becpg.repo.product.data.CharactDetailsValue;
import fr.becpg.repo.report.search.impl.DefaultExcelReportSearchPlugin;
import fr.becpg.repo.report.search.impl.ExcelExportCache;
import fr.becpg.repo.report.search.impl.ExcelReportSearchPlugin;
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
 * <p>With the {@code MaterialSourceLeaves} parameter instead, only the sources no other source
 * details are written: each component of a packaging, or the packaging itself when it declares
 * no component of the material. The rows then add up to the weight of the material, one row per
 * final packaging component as the eco-packaging declarations expect.</p>
 *
 * @author matthieu
 */
@Service
public class PackMaterialSourceExcelReportSearchPlugin extends DefaultExcelReportSearchPlugin {

	/** Sheet parameter asking for the breakdown of the materials by source. */
	public static final String PARAM_MATERIAL_SOURCES = "MaterialSources";

	/** Sheet parameter asking for the final sources of the materials only, one row per final packaging component. */
	public static final String PARAM_MATERIAL_SOURCE_LEAVES = "MaterialSourceLeaves";

	/** Name of what brings the material: a packaging, a packaging component or a component of the composition. */
	public static final String COLUMN_SOURCE = "dyn_materialSource";

	/** beCPG code of the source, empty for a packaging component. */
	public static final String COLUMN_SOURCE_CODE = "dyn_materialSourceCode";

	/** Name of what the source belongs to: the packaging of a component, the product for a first level source. */
	public static final String COLUMN_SOURCE_PARENT = "dyn_materialSourceParent";

	/** beCPG code of what the source belongs to, empty when it may not be read. */
	public static final String COLUMN_SOURCE_PARENT_CODE = "dyn_materialSourceParentCode";

	/** Name of the first level source the source is part of: the packaging of a component, the source itself at depth 0. */
	public static final String COLUMN_SOURCE_PACKAGING = "dyn_materialSourcePackaging";

	/** beCPG code of the first level source the source is part of, empty when it may not be read. */
	public static final String COLUMN_SOURCE_PACKAGING_CODE = "dyn_materialSourcePackagingCode";

	/** Name of the source when it details another one, a packaging component for instance, empty at depth 0. */
	public static final String COLUMN_SOURCE_COMPONENT = "dyn_materialSourceComponent";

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
		return hasParameter(parameters, PARAM_MATERIAL_SOURCES) || hasParameter(parameters, PARAM_MATERIAL_SOURCE_LEAVES);
	}

	/** Tells whether one of the sheet parameters names the expected one. */
	private static boolean hasParameter(String[] parameters, String expected) {
		if (parameters != null) {
			for (String parameter : parameters) {
				if ((parameter != null) && parameter.contains(expected)) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * {@inheritDoc}
	 *
	 * Reads once whether the sheet asks for the final sources only, then writes the rows of each
	 * entity as the default plugin does.
	 */
	@Override
	public int fillSheet(Sheet sheet, List<NodeRef> searchResults, QName mainType, QName itemType, int rownum, String[] parameters,
			AttributeExtractorStructure keyColumn, List<AttributeExtractorStructure> metadataFields, ExcelExportCache cache) {
		ExcelCellStyles excelCellStyles = cache.getCellStyles(sheet.getWorkbook());
		SheetLayout layout = new SheetLayout(sheet, metadataFields, excelCellStyles, hasParameter(parameters, PARAM_MATERIAL_SOURCE_LEAVES));
		boolean includeEmpty = ExcelReportSearchPlugin.isIncludeEmpty(parameters);
		int currentRownum = rownum;
		for (NodeRef entityNodeRef : searchResults) {
			if (nodeService.exists(entityNodeRef) && entityDictionaryService.isSubClass(nodeService.getType(entityNodeRef), mainType)) {
				currentRownum = keyColumn != null
						? fillSourceRows(new SheetRows(layout, entityNodeRef, extractKey(entityNodeRef, keyColumn), currentRownum), mainType, itemType, cache,
								includeEmpty)
						: fillRow(sheet, entityNodeRef, entityNodeRef, itemType, metadataFields, cache, currentRownum, null, null, excelCellStyles);
			}
		}
		return currentRownum;
	}

	/**
	 * Writes the source rows of the material lines of one entity. The packagings of an entity are
	 * loaded once for all its material lines: the breakdown reads the same packaging for every
	 * material it is made of.
	 *
	 * @param rows where the rows of the entity are written
	 * @param mainType the type of the exported entities
	 * @param itemType the type of the material list
	 * @param cache the cache of the export
	 * @param includeEmpty whether an entity without source still gets a row
	 * @return the next row to write
	 */
	private int fillSourceRows(SheetRows rows, QName mainType, QName itemType, ExcelExportCache cache, boolean includeEmpty) {
		NodeRef entityNodeRef = rows.entityNodeRef;
		int rownum = rows.rownum;
		List<AttributeExtractorStructure> metadataFields = rows.layout.metadataFields();
		Map<String, Object> entityItems = getEntityProperties(entityNodeRef, mainType, metadataFields, cache);

		L2CacheSupport.doInCacheContext(() -> {
			for (List<NodeRef> materialLines : materialLinesByLevel(entityNodeRef, itemType).values()) {
				CharactDetails details = productService.formulateDetails(entityNodeRef, PackModel.PACK_MATERIAL_LIST_TYPE, null, materialLines,
						ALL_LEVELS);
				appendMaterialLines(rows, materialLines, entityItems, details, itemType, cache);
			}
		}, false, false);

		if (includeEmpty && (rows.rownum == rownum)) {
			return createEmptyEntityRow(rows.layout.sheet(), rownum, rows.key, metadataFields, entityItems, rows.layout.excelCellStyles());
		}
		return rows.rownum;
	}

	/** Writes the source rows of material lines whose breakdown has been formulated together. */
	private void appendMaterialLines(SheetRows rows, List<NodeRef> materialLines, Map<String, Object> entityItems, CharactDetails details,
			QName itemType, ExcelExportCache cache) {
		for (NodeRef materialLine : materialLines) {
			Map<String, Object> lineItems = doExtract(materialLine, itemType, rows.layout.metadataFields(), nodeService.getProperties(materialLine),
					cache);
			lineItems.putAll(entityItems);
			appendSources(rows, materialLine, lineItems, details);
		}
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
		MaterialSourceTree tree = new MaterialSourceTree(sources);
		for (CharactDetailsValue source : rows.layout.leavesOnly() ? tree.leaves() : sources) {
			Map<String, Object> item = new LinkedHashMap<>(lineItems);
			item.putAll(sourceColumns(rows.entityNodeRef, source));
			item.putAll(chainColumns(source, tree.packagingOf(source, this::isPackaging)));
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
		columns.put(COLUMN_SOURCE_PARENT_CODE, codeOf(parentNodeRef));
		columns.put(COLUMN_SOURCE_LEVEL, source.getLevel());
		columns.put(COLUMN_SOURCE_WEIGHT, source.getValue());
		return columns;
	}

	/**
	 * Columns placing a source in its chain: the packaging it is part of, and the source itself as
	 * a component when it details that packaging.
	 */
	private Map<String, Object> chainColumns(CharactDetailsValue source, CharactDetailsValue packaging) {
		NodeRef rootNodeRef = packaging.getKeyNodeRef();
		boolean isComponent = source != packaging;
		Map<String, Object> columns = new LinkedHashMap<>();
		columns.put(COLUMN_SOURCE_PACKAGING, attributeExtractorService.extractPropName(rootNodeRef));
		columns.put(COLUMN_SOURCE_PACKAGING_CODE, codeOf(rootNodeRef));
		columns.put(COLUMN_SOURCE_COMPONENT, isComponent ? attributeExtractorService.extractPropName(source.getKeyNodeRef()) : null);
		return columns;
	}

	private boolean isPackaging(NodeRef nodeRef) {
		QName type = nodeService.getType(nodeRef);
		return entityDictionaryService.isSubClass(type, PLMModel.TYPE_PACKAGINGMATERIAL) || entityDictionaryService.isSubClass(type, PLMModel.TYPE_PACKAGINGKIT);
	}

	/** beCPG code of a source, left empty when the user exporting may not read the source. */
	private Serializable codeOf(NodeRef sourceNodeRef) {
		if (permissionService.hasReadPermission(sourceNodeRef) != AccessStatus.ALLOWED) {
			return null;
		}
		return nodeService.getProperty(sourceNodeRef, BeCPGModel.PROP_CODE);
	}

	private void appendRow(SheetRows rows, NodeRef materialLine, Map<String, Object> item) {
		SheetLayout layout = rows.layout;
		for (AttributeExtractorStructure metadataField : layout.metadataFields()) {
			if (metadataField.isFormulaField()) {
				item.put(metadataField.getFieldName(), formulaValue(rows.entityNodeRef, materialLine, metadataField, item));
			}
		}

		Row row = layout.sheet().createRow(rows.rownum++);
		int cellNum = 0;
		row.createCell(cellNum++).setCellValue(HEADER_VALUES);
		if (rows.key != null) {
			row.createCell(cellNum++).setCellValue(String.valueOf(rows.key));
		}
		ExcelHelper.appendExcelField(layout.metadataFields(), null, item, layout.sheet(), row, cellNum, rows.rownum, null, layout.excelCellStyles());
	}

	private Object formulaValue(NodeRef entityNodeRef, NodeRef materialLine, AttributeExtractorStructure field, Map<String, Object> item) {
		String fieldName = field.getFieldName();
		if (fieldName.startsWith("formula") || fieldName.startsWith("dyn_") || fieldName.startsWith("image_")) {
			return eval(entityNodeRef, materialLine, field.getFormula(), item);
		}
		return field.getFormula();
	}

	/**
	 * What the sheet asks for, the same for every entity of the export.
	 *
	 * @param sheet the sheet written
	 * @param metadataFields the columns of the sheet
	 * @param excelCellStyles the cell styles of the workbook
	 * @param leavesOnly whether only the final sources are written
	 */
	private record SheetLayout(Sheet sheet, List<AttributeExtractorStructure> metadataFields, ExcelCellStyles excelCellStyles, boolean leavesOnly) {
	}

	/** Where the rows of an entity are written, and the row reached so far. */
	private static final class SheetRows {

		private final SheetLayout layout;
		private final NodeRef entityNodeRef;
		private final Serializable key;
		private int rownum;

		private SheetRows(SheetLayout layout, NodeRef entityNodeRef, Serializable key, int rownum) {
			this.layout = layout;
			this.entityNodeRef = entityNodeRef;
			this.key = key;
			this.rownum = rownum;
		}
	}
}
