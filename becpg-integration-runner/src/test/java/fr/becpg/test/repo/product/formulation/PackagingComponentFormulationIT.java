package fr.becpg.test.repo.product.formulation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Assert;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.GS1Model;
import fr.becpg.model.PLMModel;
import fr.becpg.model.PackModel;
import fr.becpg.repo.product.ProductService;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.PackagingMaterialData;
import fr.becpg.repo.product.data.ProductSpecificationData;
import fr.becpg.repo.product.data.RawMaterialData;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.constraints.TareUnit;
import fr.becpg.repo.product.data.productList.PackMaterialListDataItem;
import fr.becpg.repo.product.data.productList.PackagingComponentListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.repo.product.data.productList.SupplierPackagingListDataItem;
import fr.becpg.repo.product.formulation.PackagingElement;
import fr.becpg.repo.product.formulation.PackagingElementCollector;
import fr.becpg.repo.regulatory.RequirementType;
import fr.becpg.test.PLMBaseTestCase;

/**
 * Checks that the components of a packaging drive its tare and its materials, and that the
 * packaging its supplier delivers it in does not.
 * <p>
 * Component names are left unset on purpose: they are a constrained value list, empty until
 * the reference data is imported, and the formulation never reads them.
 *
 * @author matthieu
 */
public class PackagingComponentFormulationIT extends PLMBaseTestCase {

	private static final double DELTA = 0.01d;

	private static final String LID = "LID";

	private static final String SEAL = "PEEL_OFF_FOIL_LID";

	private static final String PLASTIC_CAP_MESSAGE = "Plastic cap under its minimum recycled content";

	@Autowired
	private ProductService productService;

	@Autowired
	private PackagingElementCollector packagingElementCollector;

	private NodeRef glassNodeRef;

	private NodeRef paperNodeRef;

	/** {@inheritDoc} */
	@Override
	public void setUp() throws Exception {
		super.setUp();
		inWriteTx(() -> {
			glassNodeRef = createMaterial("Glass");
			paperNodeRef = createMaterial("Paper");
			return null;
		});
	}

	@Test
	public void testComponentsDriveTareAndMaterials() {

		NodeRef bottleNodeRef = inWriteTx(() -> {
			PackagingMaterialData bottle = PackagingMaterialData.build().withName("Bottle 750ml");
			bottle.setPackagingComponentList(new ArrayList<>(List.of(
					PackagingComponentListDataItem.build().withTare(290d, TareUnit.g).withMaterial(glassNodeRef),
					PackagingComponentListDataItem.build().withTare(0.75d, TareUnit.g).withMaterial(paperNodeRef)
							.withRecycledPerc(50d),
					PackagingComponentListDataItem.build().withTare(0.6d, TareUnit.g).withMaterial(paperNodeRef))));
			return alfrescoRepository.create(getTestFolderNodeRef(), bottle).getNodeRef();
		});

		inWriteTx(() -> {
			productService.formulate(bottleNodeRef);
			return null;
		});

		inReadTx(() -> {
			PackagingMaterialData bottle = (PackagingMaterialData) alfrescoRepository.findOne(bottleNodeRef);

			Assert.assertEquals(TareUnit.g, bottle.getTareUnit());
			Assert.assertEquals(291.35d, bottle.getTare(), DELTA);

			Map<NodeRef, PackMaterialListDataItem> materials = byMaterial(bottle.getPackMaterialList());
			Assert.assertEquals(2, materials.size());

			PackMaterialListDataItem glass = materials.get(glassNodeRef);
			Assert.assertEquals(290d, glass.getPmlWeight(), DELTA);
			Assert.assertEquals(99.53d, glass.getPmlPerc(), DELTA);
			Assert.assertEquals(0d, glass.getPmlRecycledPercentage(), DELTA);

			// Both labels are merged: 1.35 g of paper, half of the 0.75 g one being recycled
			PackMaterialListDataItem paper = materials.get(paperNodeRef);
			Assert.assertEquals(1.35d, paper.getPmlWeight(), DELTA);
			Assert.assertEquals(0.46d, paper.getPmlPerc(), DELTA);
			Assert.assertEquals(27.77d, paper.getPmlRecycledPercentage(), DELTA);

			return null;
		});
	}

	@Test
	public void testOmittedComponentIsExcluded() {

		NodeRef crateNodeRef = inWriteTx(() -> {
			PackagingMaterialData crate = PackagingMaterialData.build().withName("Returnable crate");
			PackagingComponentListDataItem returnable = PackagingComponentListDataItem.build()
					.withTare(500d, TareUnit.g).withMaterial(glassNodeRef);
			returnable.setDeclType(DeclarationType.Omit);
			crate.setPackagingComponentList(new ArrayList<>(List.of(
					PackagingComponentListDataItem.build().withTare(2d, TareUnit.g).withMaterial(paperNodeRef),
					returnable)));
			return alfrescoRepository.create(getTestFolderNodeRef(), crate).getNodeRef();
		});

		inWriteTx(() -> {
			productService.formulate(crateNodeRef);
			return null;
		});

		inReadTx(() -> {
			PackagingMaterialData crate = (PackagingMaterialData) alfrescoRepository.findOne(crateNodeRef);

			Assert.assertEquals(2d, crate.getTare(), DELTA);

			Map<NodeRef, PackMaterialListDataItem> materials = byMaterial(crate.getPackMaterialList());
			Assert.assertEquals(1, materials.size());
			Assert.assertNotNull(materials.get(paperNodeRef));
			Assert.assertNull(materials.get(glassNodeRef));

			return null;
		});
	}

	@Test
	public void testChildComponentCarriesItsOwnWeight() {

		NodeRef bottleNodeRef = inWriteTx(() -> {
			PackagingMaterialData bottle = PackagingMaterialData.build().withName("Bottle with cap");
			PackagingComponentListDataItem body = PackagingComponentListDataItem.build()
					.withTare(100d, TareUnit.g).withMaterial(glassNodeRef);
			PackagingComponentListDataItem cap = PackagingComponentListDataItem.build().withTare(5d, TareUnit.g)
					.withMaterial(paperNodeRef).withParent(body);
			bottle.setPackagingComponentList(new ArrayList<>(List.of(body, cap)));
			return alfrescoRepository.create(getTestFolderNodeRef(), bottle).getNodeRef();
		});

		inWriteTx(() -> {
			productService.formulate(bottleNodeRef);
			return null;
		});

		inReadTx(() -> {
			PackagingMaterialData bottle = (PackagingMaterialData) alfrescoRepository.findOne(bottleNodeRef);
			// The hierarchy describes the assembly: a parent does not total its children
			Assert.assertEquals(105d, bottle.getTare(), DELTA);
			return null;
		});
	}

	@Test
	public void testSupplierPackagingLeavesTareUntouched() {

		NodeRef flourNodeRef = inWriteTx(() -> {
			RawMaterialData flour = RawMaterialData.build().withName("Flour");
			flour.setSupplierPackagingList(new ArrayList<>(List.of(
					SupplierPackagingListDataItem.build().withQty(1d).withTare(80d, TareUnit.g).withMaterial(paperNodeRef),
					SupplierPackagingListDataItem.build().withQty(1d).withTare(25000d, TareUnit.g)
							.withMaterial(glassNodeRef))));
			return alfrescoRepository.create(getTestFolderNodeRef(), flour).getNodeRef();
		});

		inWriteTx(() -> {
			productService.formulate(flourNodeRef);
			return null;
		});

		inReadTx(() -> {
			RawMaterialData flour = (RawMaterialData) alfrescoRepository.findOne(flourNodeRef);

			Assert.assertNull("Upstream packaging must not set the tare of the raw material", flour.getTare());
			Assert.assertTrue("Upstream packaging must not feed the packaging materials",
					(flour.getPackMaterialList() == null) || flour.getPackMaterialList().isEmpty());

			return null;
		});
	}

	@Test
	public void testPackagingElementsOfAFinishedProduct() {

		NodeRef jarNodeRef = inWriteTx(() -> {
			PackagingMaterialData jar = PackagingMaterialData.build().withName("Jar with its lid");
			jar.setPackagingComponentList(new ArrayList<>(List.of(
					PackagingComponentListDataItem.build().withTare(12d, TareUnit.g).withMaterial(glassNodeRef).withFoodContact(true),
					PackagingComponentListDataItem.build().withTare(4.9d, TareUnit.g).withMaterial(paperNodeRef).withFeatureCode(LID))));
			return alfrescoRepository.create(getTestFolderNodeRef(), jar).getNodeRef();
		});

		NodeRef sealNodeRef = inWriteTx(() -> {
			PackagingMaterialData seal = PackagingMaterialData.build().withName("Seal described by its sheet");
			seal.setPackMaterialList(new ArrayList<>(List.of(PackMaterialListDataItem.build().withMaterial(paperNodeRef).withWeight(0.97d))));
			NodeRef nodeRef = alfrescoRepository.create(getTestFolderNodeRef(), seal).getNodeRef();
			nodeService.setProperty(nodeRef, GS1Model.PROP_PACKAGING_FEATURE_CODE, SEAL);
			return nodeRef;
		});

		NodeRef productNodeRef = inWriteTx(() -> {
			FinishedProductData product = FinishedProductData.build().withName("Product in a jar");
			product.getPackagingListView().setPackagingList(new ArrayList<>(List.of(
					PackagingListDataItem.build().withProduct(jarNodeRef).withQty(1d).withUnit(ProductUnit.P).withPkgLevel(PackagingLevel.Primary),
					PackagingListDataItem.build().withProduct(sealNodeRef).withQty(1d).withUnit(ProductUnit.P)
							.withPkgLevel(PackagingLevel.Primary))));
			return alfrescoRepository.create(getTestFolderNodeRef(), product).getNodeRef();
		});

		inReadTx(() -> {
			PackagingMaterialData jar = (PackagingMaterialData) alfrescoRepository.findOne(jarNodeRef);
			Assert.assertEquals(Boolean.TRUE, jar.getPackagingComponentList().get(0).getFoodContact());
			Assert.assertEquals(LID, jar.getPackagingComponentList().get(1).getFeatureCode());

			List<PackagingElement> elements = packagingElementCollector.elementsOf((FinishedProductData) alfrescoRepository.findOne(productNodeRef));

			Assert.assertEquals(3, elements.size());
			Assert.assertNull(elements.get(0).featureCode());
			Assert.assertEquals(glassNodeRef, elements.get(0).material());
			Assert.assertEquals(12d, elements.get(0).weight(), DELTA);
			Assert.assertEquals(LID, elements.get(1).featureCode());
			Assert.assertEquals(jarNodeRef, elements.get(1).source());
			Assert.assertEquals(SEAL, elements.get(2).featureCode());
			Assert.assertEquals(paperNodeRef, elements.get(2).material());
			Assert.assertTrue(elements.get(2).isPrimary());

			return null;
		});
	}

	@Test
	public void testComponentListFormulatedOnFinishedProductAndCheckedAgainstItsSpecification() {

		NodeRef plasticNodeRef = inWriteTx(() -> createMaterial("Plastic"));
		NodeRef cosmeticUsageNodeRef = inWriteTx(() -> nodeService.createNode(getTestFolderNodeRef(), ContentModel.ASSOC_CONTAINS,
				ContentModel.ASSOC_CONTAINS, PLMModel.TYPE_REGULATORY_USAGE, Map.of(ContentModel.PROP_NAME, "Cosmetic")).getChildRef());

		NodeRef bottleNodeRef = inWriteTx(() -> {
			PackagingMaterialData bottle = PackagingMaterialData.build().withName("Bottle and cap");
			bottle.setPackagingComponentList(new ArrayList<>(List.of(
					PackagingComponentListDataItem.build().withTare(100d, TareUnit.g).withMaterial(glassNodeRef).withRecycledPerc(30d)
							.withFoodContact(true),
					PackagingComponentListDataItem.build().withTare(10d, TareUnit.g).withMaterial(plasticNodeRef).withRecycledPerc(0d)
							.withFoodContact(true))));
			return alfrescoRepository.create(getTestFolderNodeRef(), bottle).getNodeRef();
		});

		NodeRef sleeveNodeRef = inWriteTx(() -> {
			PackagingMaterialData sleeve = PackagingMaterialData.build().withName("Sleeve described by its sheet");
			sleeve.setPackMaterialList(new ArrayList<>(List.of(PackMaterialListDataItem.build().withMaterial(paperNodeRef).withWeight(5d))));
			return alfrescoRepository.create(getTestFolderNodeRef(), sleeve).getNodeRef();
		});

		NodeRef productNodeRef = inWriteTx(() -> {
			FinishedProductData product = FinishedProductData.build().withName("Cream in a bottle");
			product.setRegulatoryUsagesRef(new ArrayList<>(List.of(cosmeticUsageNodeRef)));
			product.getPackagingListView().setPackagingList(new ArrayList<>(List.of(
					PackagingListDataItem.build().withProduct(bottleNodeRef).withQty(1d).withUnit(ProductUnit.P)
							.withPkgLevel(PackagingLevel.Primary),
					PackagingListDataItem.build().withProduct(sleeveNodeRef).withQty(1d).withUnit(ProductUnit.P)
							.withPkgLevel(PackagingLevel.Primary))));
			NodeRef nodeRef = alfrescoRepository.create(getTestFolderNodeRef(), product).getNodeRef();
			entityListDAO.createList(entityListDAO.getListContainer(nodeRef), PackModel.TYPE_PACKAGING_COMPONENT_LIST);
			return nodeRef;
		});

		inWriteTx(() -> {
			NodeRef specificationNodeRef = nodeService.createNode(getTestFolderNodeRef(), ContentModel.ASSOC_CONTAINS,
					ContentModel.ASSOC_CONTAINS, PLMModel.TYPE_PRODUCT_SPECIFICATION, Map.of(ContentModel.PROP_NAME, "Plastic caps"))
					.getChildRef();
			ProductSpecificationData specification = (ProductSpecificationData) alfrescoRepository.findOne(specificationNodeRef);
			specification.setPackagingComponentList(new ArrayList<>(List.of(PackagingComponentListDataItem.build().withMaterial(plasticNodeRef)
					.withRecycledPerc(10d).withPerc(5d).withRegulatoryType(RequirementType.Forbidden)
					.withRegulatoryMessage(new MLText(PLASTIC_CAP_MESSAGE))
					.withRegulatoryUsagesRef(new ArrayList<>(List.of(cosmeticUsageNodeRef))))));
			alfrescoRepository.save(specification);
			nodeService.createAssociation(productNodeRef, specificationNodeRef, PLMModel.ASSOC_PRODUCT_SPECIFICATIONS);
			return null;
		});

		inWriteTx(() -> {
			productService.formulate(productNodeRef);
			return null;
		});

		inReadTx(() -> {
			FinishedProductData product = (FinishedProductData) alfrescoRepository.findOne(productNodeRef);

			List<PackagingComponentListDataItem> lines = product.getPackagingComponentList();
			Assert.assertEquals(3, lines.size());
			PackagingComponentListDataItem cap = lineOf(lines, plasticNodeRef);
			Assert.assertEquals(bottleNodeRef, cap.getProduct());
			Assert.assertEquals(PackagingLevel.Primary, cap.getPkgLevel());
			Assert.assertEquals(8.70d, cap.getPerc(), DELTA);
			Assert.assertEquals(Boolean.TRUE, cap.getFoodContact());
			PackagingComponentListDataItem sleeve = lineOf(lines, paperNodeRef);
			Assert.assertEquals(sleeveNodeRef, sleeve.getProduct());
			Assert.assertEquals(PackagingLevel.Primary, sleeve.getPkgLevel());
			Assert.assertEquals(4.35d, sleeve.getPerc(), DELTA);
			Assert.assertNull("A packaging described by its sheet carries no component", sleeve.getComponent());

			long raised = product.getReqCtrlList().stream()
					.filter(requirement -> PLASTIC_CAP_MESSAGE.equals(requirement.getReqMessage())).count();
			Assert.assertEquals(1L, raised);
			return null;
		});
	}

	private PackagingComponentListDataItem lineOf(List<PackagingComponentListDataItem> lines, NodeRef material) {
		for (PackagingComponentListDataItem line : lines) {
			if (material.equals(line.getMaterial())) {
				return line;
			}
		}
		throw new AssertionError("No component line of material " + material);
	}

	private NodeRef createMaterial(String name) {
		return nodeService.createNode(getTestFolderNodeRef(), ContentModel.ASSOC_CONTAINS, ContentModel.ASSOC_CONTAINS,
				PackModel.TYPE_PACKAGING_MATERIAL, Map.of(BeCPGModel.PROP_LV_VALUE, name)).getChildRef();
	}

	private Map<NodeRef, PackMaterialListDataItem> byMaterial(List<PackMaterialListDataItem> packMaterialList) {
		Map<NodeRef, PackMaterialListDataItem> materials = new HashMap<>();
		if (packMaterialList != null) {
			for (PackMaterialListDataItem material : packMaterialList) {
				materials.put(material.getPmlMaterial(), material);
			}
		}
		return materials;
	}

}
