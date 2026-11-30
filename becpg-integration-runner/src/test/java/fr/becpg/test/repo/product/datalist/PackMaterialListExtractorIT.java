package fr.becpg.test.repo.product.datalist;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PackModel;
import fr.becpg.repo.entity.datalist.DataListExtractorFactory;
import fr.becpg.repo.entity.datalist.MultiLevelDataListService;
import fr.becpg.repo.entity.datalist.PaginatedExtractedItems;
import fr.becpg.repo.entity.datalist.data.DataListFilter;
import fr.becpg.repo.helper.impl.AttributeExtractorField;
import fr.becpg.repo.product.ProductService;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.PackagingMaterialData;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.constraints.TareUnit;
import fr.becpg.repo.product.data.productList.PackMaterialListDataItem;
import fr.becpg.repo.product.data.productList.PackagingComponentListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.test.PLMBaseTestCase;

/**
 * Integration test of the grid of the packaging material list: a material line unfolds into the
 * packagings and components bringing the material. It needs the repository, the rows being
 * computed from real packagings and the unfolded lines being remembered per user.
 *
 * @author matthieu
 */
public class PackMaterialListExtractorIT extends PLMBaseTestCase {

	private static final String PACK_MATERIAL_LIST = "packMaterialList";

	private static final String ITEM_TYPE = "itemType";

	private static final String ITEM_DATA = "itemData";

	private static final String NODE_REF = "nodeRef";

	private static final String SOURCE_TYPE = "materialSource";

	private static final String WEIGHT = "prop_pack_pmlWeight";

	private static final String VALUE = "value";

	private static final String IS_LEAF = "isLeaf";

	private static final String OPEN = "open";

	private static final String PLASTIC = "Plastic";

	private static final int PAGE_SIZE = 50;

	private static final double DELTA = 0.001d;

	@Autowired
	private DataListExtractorFactory dataListExtractorFactory;

	@Autowired
	private MultiLevelDataListService multiLevelDataListService;

	@Autowired
	private ProductService productService;

	/**
	 * Two pumps per product, each made of a 6 g cap and two 2 g springs of the same plastic.
	 */
	@Test
	public void testAMaterialLineUnfoldsIntoItsSources() {
		NodeRef productNodeRef = createProductWithAPump();

		List<Map<String, Object>> folded = inReadTx(() -> extractMaterialList(productNodeRef));
		assertEquals("A folded list only holds its material line", 1, folded.size());
		assertEquals("which the grid can unfold", Boolean.FALSE, itemData(folded.get(0)).get(IS_LEAF));
		assertEquals(Boolean.FALSE, itemData(folded.get(0)).get(OPEN));

		List<Map<String, Object>> unfolded = inReadTx(() -> {
			multiLevelDataListService.expandOrColapseNode(new NodeRef((String) folded.get(0).get(NODE_REF)), true);
			return extractMaterialList(productNodeRef);
		});

		assertEquals("The pump and its two components follow the material line", 4, unfolded.size());
		assertEquals(Boolean.TRUE, itemData(unfolded.get(0)).get(OPEN));
		assertEquals("The pump brings its 10 g of plastic twice", 20d, weight(unfolded.get(1)), DELTA);
		assertEquals("of which the caps account for 12 g", 12d, weight(unfolded.get(2)), DELTA);
		assertEquals("and the springs for 8 g", 8d, weight(unfolded.get(3)), DELTA);
		for (Map<String, Object> source : unfolded.subList(1, unfolded.size())) {
			assertEquals(SOURCE_TYPE, source.get(ITEM_TYPE));
			assertNull("A computed row is no item of the list", source.get(NODE_REF));
		}
	}

	/**
	 * On a packaging, which brings its materials from no other product, only a composite line can be
	 * unfolded: it is open at first and folding it hides its components (#38305).
	 */
	@Test
	public void testOnlyACompositeUnfoldsOnAPackaging() {
		NodeRef packagingNodeRef = createPackagingWithACompositeLid();

		List<Map<String, Object>> unfolded = inReadTx(() -> extractMaterialList(packagingNodeRef));
		assertEquals("The tray, the lid and its two layers", 4, unfolded.size());
		assertEquals("The tray has nothing to unfold into", Boolean.TRUE, itemData(unfolded.get(0)).get(IS_LEAF));
		assertEquals("The lid unfolds into its layers", Boolean.FALSE, itemData(unfolded.get(1)).get(IS_LEAF));
		assertEquals(Boolean.TRUE, itemData(unfolded.get(1)).get(OPEN));
		assertEquals(Boolean.TRUE, itemData(unfolded.get(2)).get(IS_LEAF));

		List<Map<String, Object>> folded = inReadTx(() -> {
			multiLevelDataListService.expandOrColapseNode(new NodeRef((String) unfolded.get(1).get(NODE_REF)), false);
			return extractMaterialList(packagingNodeRef);
		});
		assertEquals("Folding the lid hides its layers", 2, folded.size());
		assertEquals(Boolean.FALSE, itemData(folded.get(1)).get(OPEN));
	}

	private NodeRef createPackagingWithACompositeLid() {
		return inWriteTx(() -> {
			NodeRef pp = createMaterial("PP");
			PackMaterialListDataItem lid = PackMaterialListDataItem.build().withMaterial(createMaterial("PET/PE"));
			PackagingMaterialData packaging = PackagingMaterialData.build().withName("Tray with a composite lid")
					.withPackMaterialList(List.of(PackMaterialListDataItem.build().withMaterial(pp).withWeight(18d), lid,
							PackMaterialListDataItem.build().withMaterial(createMaterial("PET")).withWeight(1.5d).withParent(lid),
							PackMaterialListDataItem.build().withMaterial(createMaterial("PE")).withWeight(2d).withParent(lid)));
			return alfrescoRepository.create(getTestFolderNodeRef(), packaging).getNodeRef();
		});
	}

	private NodeRef createMaterial(String name) {
		return nodeService.createNode(getTestFolderNodeRef(), ContentModel.ASSOC_CONTAINS, ContentModel.ASSOC_CONTAINS, PackModel.TYPE_PACKAGING_MATERIAL,
				Map.of(BeCPGModel.PROP_LV_VALUE, name)).getChildRef();
	}

	private List<Map<String, Object>> extractMaterialList(NodeRef productNodeRef) {
		DataListFilter dataListFilter = new DataListFilter();
		dataListFilter.setDataListName(PACK_MATERIAL_LIST);
		dataListFilter.setDataType(PackModel.PACK_MATERIAL_LIST_TYPE);
		dataListFilter.setEntityNodeRefs(Collections.singletonList(productNodeRef));
		dataListFilter.setParentNodeRef(entityListDAO.getList(entityListDAO.getListContainer(productNodeRef), PackModel.PACK_MATERIAL_LIST_TYPE));
		dataListFilter.setHasWriteAccess(true);
		dataListFilter.getPagination().setMaxResults(-1);
		dataListFilter.getPagination().setPageSize(PAGE_SIZE);

		List<AttributeExtractorField> metadataFields = new LinkedList<>();
		metadataFields.add(new AttributeExtractorField(PackModel.PROP_PACK_MATERIAL_LIST_WEIGHT.toPrefixString(namespaceService), null));

		PaginatedExtractedItems extractedItems = dataListExtractorFactory.getExtractor(dataListFilter).extract(dataListFilter, metadataFields);
		return new ArrayList<>(extractedItems.getPageItems());
	}

	@SuppressWarnings("unchecked")
	private Map<String, Object> itemData(Map<String, Object> row) {
		return (Map<String, Object>) row.get(ITEM_DATA);
	}

	@SuppressWarnings("unchecked")
	private double weight(Map<String, Object> row) {
		return ((Number) ((Map<String, Object>) itemData(row).get(WEIGHT)).get(VALUE)).doubleValue();
	}

	private NodeRef createProductWithAPump() {
		NodeRef pumpNodeRef = inWriteTx(() -> {
			NodeRef plastic = nodeService.createNode(getTestFolderNodeRef(), ContentModel.ASSOC_CONTAINS, ContentModel.ASSOC_CONTAINS,
					PackModel.TYPE_PACKAGING_MATERIAL, Map.of(BeCPGModel.PROP_LV_VALUE, PLASTIC)).getChildRef();
			PackagingMaterialData pump = PackagingMaterialData.build().withName("Pump unfolded in the grid");
			pump.setPackagingComponentList(
					new ArrayList<>(List.of(PackagingComponentListDataItem.build().withTare(6d, TareUnit.g).withMaterial(plastic),
							PackagingComponentListDataItem.build().withQty(2d).withTare(2d, TareUnit.g).withMaterial(plastic))));
			return alfrescoRepository.create(getTestFolderNodeRef(), pump).getNodeRef();
		});

		NodeRef productNodeRef = inWriteTx(() -> {
			productService.formulate(pumpNodeRef);
			FinishedProductData product = FinishedProductData.build().withName("Product unfolded in the grid").withUnit(ProductUnit.P).withQty(1d)
					.withPackagingList(List.of(PackagingListDataItem.build().withQty(2d).withUnit(ProductUnit.P)
							.withPkgLevel(PackagingLevel.Primary).withProduct(pumpNodeRef)));
			return alfrescoRepository.create(getTestFolderNodeRef(), product).getNodeRef();
		});

		inWriteTx(() -> {
			productService.formulate(productNodeRef);
			return null;
		});
		return productNodeRef;
	}
}
