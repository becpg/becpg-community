package fr.becpg.repo.product.extractor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.service.cmr.repository.NodeRef;

import fr.becpg.config.format.FormatMode;
import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PackModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.entity.datalist.MultiLevelDataListService;
import fr.becpg.repo.entity.datalist.PaginatedExtractedItems;
import fr.becpg.repo.entity.datalist.data.DataListFilter;
import fr.becpg.repo.entity.datalist.impl.MultiLevelExtractor;
import fr.becpg.repo.entity.datalist.impl.SimpleExtractor;
import fr.becpg.repo.helper.impl.AttributeExtractorField;
import fr.becpg.repo.product.ProductService;
import fr.becpg.repo.product.data.CharactDetails;
import fr.becpg.repo.product.data.CharactDetailsValue;

/**
 * <p>Extractor of the packaging material list. Each material line can be unfolded into what
 * brings the material: the packagings, the components those packagings declare and the
 * components of the composition. These rows are computed when the line is unfolded, the same way
 * the material details are: they are not items of the list, cannot be selected or edited, and
 * nothing of them is stored.</p>
 *
 * @author matthieu
 */
public class PackMaterialListExtractor extends SimpleExtractor {

	private static final String PACK_MATERIAL_LIST = "packMaterialList";

	/** Type of a computed row, which the grid tells apart from a material line by. */
	private static final String TYPE_MATERIAL_SOURCE = "materialSource";

	private static final String MATERIAL_KEY = "assoc_pack_pmlMaterial";

	private static final String WEIGHT_KEY = "prop_pack_pmlWeight";

	private static final String DEPTH_LEVEL_KEY = "prop_bcpg_depthLevel";

	private static final String TYPE_DOUBLE = "double";

	private static final String COLUMN_METADATA = "metadata";

	private static final String COLUMN_DISPLAY_VALUE = "displayValue";

	private static final String COLUMN_VALUE = "value";

	private static final List<String> USER_ACTIONS = List.of("delete", "create", "edit", "sort", "select", "wused", "details", "content");

	private static final int ALL_LEVELS = -1;

	/** Depth of a material line of the list, the sources being indented under it. */
	private static final int MATERIAL_DEPTH = 1;

	private ProductService productService;

	private MultiLevelDataListService multiLevelDataListService;

	/**
	 * <p>Setter for the field <code>productService</code>.</p>
	 *
	 * @param productService a {@link fr.becpg.repo.product.ProductService} object
	 */
	public void setProductService(ProductService productService) {
		this.productService = productService;
	}

	/**
	 * <p>Setter for the field <code>multiLevelDataListService</code>.</p>
	 *
	 * @param multiLevelDataListService a {@link fr.becpg.repo.entity.datalist.MultiLevelDataListService} object
	 */
	public void setMultiLevelDataListService(MultiLevelDataListService multiLevelDataListService) {
		this.multiLevelDataListService = multiLevelDataListService;
	}

	/** {@inheritDoc} */
	@Override
	public boolean applyTo(DataListFilter dataListFilter) {
		return !dataListFilter.isSimpleItem() && !dataListFilter.isVersionFilter() && PACK_MATERIAL_LIST.equals(dataListFilter.getDataListName());
	}

	/** {@inheritDoc} */
	@Override
	public PaginatedExtractedItems extract(DataListFilter dataListFilter, List<AttributeExtractorField> metadataFields) {
		PaginatedExtractedItems ret = simpleExtract(dataListFilter, metadataFields);
		if (isExport(dataListFilter) || (dataListFilter.getEntityNodeRef() == null)) {
			return ret;
		}

		List<Map<String, Object>> rows = new ArrayList<>(ret.getPageItems());
		ret.getPageItems().clear();
		for (Map<String, Object> row : rows) {
			ret.addItem(row);
			if (isMaterialLine(row)) {
				NodeRef materialLine = new NodeRef((String) row.get(PROP_NODE));
				boolean open = multiLevelDataListService.isExpandedNode(materialLine, false, false);
				markAsUnfoldable(row, open);
				if (open) {
					for (Map<String, Object> sourceRow : sourceRows(dataListFilter.getEntityNodeRef(), materialLine)) {
						ret.addItem(sourceRow);
					}
				}
			}
		}
		return ret;
	}

	private boolean isExport(DataListFilter dataListFilter) {
		return RepoConsts.FORMAT_CSV.equals(dataListFilter.getFormat()) || RepoConsts.FORMAT_XLSX.equals(dataListFilter.getFormat());
	}

	/** A line of the list standing for a material of its own, a component line of a composite material only detailing it. */
	private boolean isMaterialLine(Map<String, Object> row) {
		Object nodeRef = row.get(PROP_NODE);
		return (nodeRef != null) && (nodeService.getProperty(new NodeRef(nodeRef.toString()), BeCPGModel.PROP_PARENT_LEVEL) == null);
	}

	@SuppressWarnings("unchecked")
	private void markAsUnfoldable(Map<String, Object> row, boolean open) {
		Map<String, Object> itemData = (Map<String, Object>) row.get(PROP_NODEDATA);
		itemData.put(MultiLevelExtractor.PROP_LEAF, false);
		itemData.put(MultiLevelExtractor.PROP_OPEN, open);
	}

	private List<Map<String, Object>> sourceRows(NodeRef entityNodeRef, NodeRef materialLine) {
		List<Map<String, Object>> sourceRows = new ArrayList<>();
		NodeRef material = associationService.getTargetAssoc(materialLine, PackModel.ASSOC_PACK_MATERIAL_LIST_MATERIAL);
		if (material != null) {
			CharactDetails details = productService.formulateDetails(entityNodeRef, PackModel.PACK_MATERIAL_LIST_TYPE, PACK_MATERIAL_LIST,
					List.of(materialLine), ALL_LEVELS);
			List<CharactDetailsValue> sources = details.getData().get(material);
			if (sources != null) {
				for (CharactDetailsValue source : sources) {
					sourceRows.add(sourceRow(source));
				}
			}
		}
		return sourceRows;
	}

	private Map<String, Object> sourceRow(CharactDetailsValue source) {
		NodeRef sourceNodeRef = source.getKeyNodeRef();
		String name = attributeExtractorService.extractPropName(sourceNodeRef);
		int depth = MATERIAL_DEPTH + 1 + source.getLevel();

		Map<String, Object> itemData = HashMap.newHashMap(5);
		itemData.put(MATERIAL_KEY, List.of(column(nodeService.getType(sourceNodeRef).getLocalName(), name, sourceNodeRef.toString())));
		itemData.put(WEIGHT_KEY,
				column(TYPE_DOUBLE, attributeExtractorService.getPropertyFormats(FormatMode.JSON, false).formatDecimal(source.getValue()),
						source.getValue()));
		itemData.put(DEPTH_LEVEL_KEY, column(null, String.valueOf(depth), depth));
		itemData.put(MultiLevelExtractor.PROP_LEAF, true);

		Map<String, Object> row = HashMap.newHashMap(4);
		row.put(PROP_TYPE, TYPE_MATERIAL_SOURCE);
		row.put(PROP_PERMISSIONS, Map.of(PROP_USERACCESS, noUserAccess()));
		row.put(PROP_NODEDATA, itemData);
		return row;
	}

	private Map<String, Boolean> noUserAccess() {
		Map<String, Boolean> userAccess = HashMap.newHashMap(USER_ACTIONS.size());
		for (String action : USER_ACTIONS) {
			userAccess.put(action, false);
		}
		return userAccess;
	}

	private Map<String, Object> column(String metadata, String displayValue, Object value) {
		Map<String, Object> column = HashMap.newHashMap(3);
		column.put(COLUMN_METADATA, metadata);
		column.put(COLUMN_DISPLAY_VALUE, displayValue);
		column.put(COLUMN_VALUE, value);
		return column;
	}
}
