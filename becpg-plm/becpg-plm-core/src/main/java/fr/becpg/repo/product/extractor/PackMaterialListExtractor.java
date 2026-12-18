package fr.becpg.repo.product.extractor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;

import fr.becpg.config.format.FormatMode;
import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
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
 * nothing of them is stored. A composite material line unfolds into its component lines as
 * well, which are hidden while it is folded (#38305). A line with nothing to unfold into is a
 * leaf.</p>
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
		new MaterialRows(ret, dataListFilter.getEntityNodeRef(), rows).addAll();
		return ret;
	}

	/**
	 * <p>The rows of one page of the material list, with what each line unfolds into: its
	 * component lines for a composite, and the products bringing its material for a line of an
	 * entity that has a composition or packaging. A folded line hides its components.</p>
	 */
	private final class MaterialRows {

		private final PaginatedExtractedItems ret;

		private final NodeRef entityNodeRef;

		private final List<Map<String, Object>> rows;

		private final Map<NodeRef, NodeRef> parentByLine = new HashMap<>();

		private final Set<NodeRef> composites = new HashSet<>();

		private final Set<NodeRef> foldedLines = new HashSet<>();

		private final List<Map<String, Object>> pendingSourceRows = new ArrayList<>();

		private final boolean hasSources;

		private MaterialRows(PaginatedExtractedItems ret, NodeRef entityNodeRef, List<Map<String, Object>> rows) {
			this.ret = ret;
			this.entityNodeRef = entityNodeRef;
			this.rows = rows;
			this.hasSources = entityHasSources();
			for (Map<String, Object> row : rows) {
				NodeRef line = nodeRefOf(row);
				if (line != null) {
					NodeRef parentLine = (NodeRef) nodeService.getProperty(line, BeCPGModel.PROP_PARENT_LEVEL);
					parentByLine.put(line, parentLine);
					if (parentLine != null) {
						composites.add(parentLine);
					}
				}
			}
		}

		/**
		 * Adds every visible row of the page, each line followed by what it unfolds into.
		 */
		private void addAll() {
			for (Map<String, Object> row : rows) {
				NodeRef line = nodeRefOf(row);
				if (line == null) {
					ret.addItem(row);
				} else if (isHidden(line)) {
					foldedLines.add(line);
				} else {
					add(row, line);
				}
			}
			flush();
		}

		/**
		 * A component is hidden while its composite is folded, the composite being possibly on a
		 * previous page.
		 */
		private boolean isHidden(NodeRef line) {
			NodeRef parentLine = parentByLine.get(line);
			if (parentLine == null) {
				return false;
			}
			return foldedLines.contains(parentLine)
					|| (!parentByLine.containsKey(parentLine) && !multiLevelDataListService.isExpandedNode(parentLine, true, false));
		}

		private void add(Map<String, Object> row, NodeRef line) {
			boolean isRoot = parentByLine.get(line) == null;
			if (isRoot) {
				flush();
			}
			ret.addItem(row);

			boolean unfoldsIntoSources = hasSources && isRoot;
			boolean hasComponents = composites.contains(line);
			if (!unfoldsIntoSources && !hasComponents) {
				markAsLeaf(row);
				return;
			}
			boolean open = multiLevelDataListService.isExpandedNode(line, hasComponents, false);
			markAsUnfoldable(row, open);
			if (!open) {
				foldedLines.add(line);
			} else if (unfoldsIntoSources) {
				pendingSourceRows.addAll(sourceRows(line));
			}
		}

		/** The rows a material line unfolds into follow its component lines. */
		private void flush() {
			for (Map<String, Object> sourceRow : pendingSourceRows) {
				ret.addItem(sourceRow);
			}
			pendingSourceRows.clear();
		}

		/**
		 * Only the composition and the packaging of the entity bring its materials from elsewhere.
		 *
		 * @return {@code true} when the entity of the list has a composition or a packaging
		 */
		private boolean entityHasSources() {
			NodeRef listContainer = entityListDAO.getListContainer(entityNodeRef);
			return (listContainer != null) && (hasItems(listContainer, PLMModel.TYPE_COMPOLIST) || hasItems(listContainer, PLMModel.TYPE_PACKAGINGLIST));
		}

		/**
		 * The list item a row stands for.
		 *
		 * @param row an extracted row
		 * @return its node, {@code null} for a row standing for no item
		 */
		private NodeRef nodeRefOf(Map<String, Object> row) {
			Object nodeRef = row.get(PROP_NODE);
			return nodeRef != null ? new NodeRef(nodeRef.toString()) : null;
		}

		/**
		 * Marks a row as unfolding into component or source rows.
		 *
		 * @param row an extracted row
		 * @param open whether the row is unfolded
		 */
		@SuppressWarnings("unchecked")
		private void markAsUnfoldable(Map<String, Object> row, boolean open) {
			Map<String, Object> itemData = (Map<String, Object>) row.get(PROP_NODEDATA);
			itemData.put(MultiLevelExtractor.PROP_LEAF, false);
			itemData.put(MultiLevelExtractor.PROP_OPEN, open);
		}

		/**
		 * Marks a row as having nothing to unfold into.
		 *
		 * @param row an extracted row
		 */
		@SuppressWarnings("unchecked")
		private void markAsLeaf(Map<String, Object> row) {
			((Map<String, Object>) row.get(PROP_NODEDATA)).put(MultiLevelExtractor.PROP_LEAF, true);
		}

		/**
		 * The rows of the products bringing the material of a line of the entity.
		 *
		 * @param materialLine a root material line of the entity
		 * @return the source rows, empty when the line has no material or no source
		 */
		private List<Map<String, Object>> sourceRows(NodeRef materialLine) {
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

		/**
		 * Whether a list of the entity holds at least one item.
		 *
		 * @param listContainer the lists container of the entity
		 * @param listType the type of the list
		 * @return {@code true} when the list exists and is not empty
		 */
		private boolean hasItems(NodeRef listContainer, QName listType) {
			NodeRef list = entityListDAO.getList(listContainer, listType);
			return (list != null) && !entityListDAO.isEmpty(list, listType);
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

	private boolean isExport(DataListFilter dataListFilter) {
		return RepoConsts.FORMAT_CSV.equals(dataListFilter.getFormat()) || RepoConsts.FORMAT_XLSX.equals(dataListFilter.getFormat());
	}
}
