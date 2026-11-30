/*******************************************************************************
 * Copyright (C) 2010-2026 beCPG.
 *
 * This file is part of beCPG
 *
 * beCPG is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * beCPG is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License along with beCPG.
 * If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.test.repo.sample;

import java.util.List;
import java.util.Locale;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;
import org.junit.Assert;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.GHSModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.product.ProductService;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.IngListDataItem;
import fr.becpg.repo.product.data.productList.IngRegulatoryListDataItem;
import fr.becpg.repo.sample.GreenScoreSpecificationTestProduct;
import fr.becpg.repo.sample.ProductInformationFileTestProduct;
import fr.becpg.repo.sample.StandardBodyMilkTestProduct;
import fr.becpg.repo.sample.StandardCakeWithLocalSemiFinishedTestProduct;
import fr.becpg.repo.sample.StandardChocolateEclairTestProduct;
import fr.becpg.repo.sample.StandardSoapTestProduct;
import fr.becpg.test.PLMBaseTestCase;

/**
 * Checks that every sample product can be built and formulated with all its optional data lists
 * enabled, which is the configuration produced by {@code SampleProductHelper} for scripts.
 */
public class SampleProductBuilderIT extends PLMBaseTestCase {

	private static final QName ASSOC_SDS_HAZARD_STATEMENTS = QName.createQName(GHSModel.GHS_URI, "sdsHazardStatements");
	private static final QName ASSOC_SDS_PRECAUTIONARY_STATEMENTS = QName.createQName(GHSModel.GHS_URI, "sdsPrecautionaryStatements");
	private static final QName ASSOC_SDS_PERSONAL_PROTECTIONS = QName.createQName(GHSModel.GHS_URI, "sdsPersonalProtections");
	private static final QName ASSOC_SDS_ONU_CODE = QName.createQName(GHSModel.GHS_URI, "sdsOnuCode");
	private static final QName PROP_SUPPLIER_REF_CODE = QName.createQName(BeCPGModel.BECPG_URI, "supplierRefCode");
	private static final QName PROP_CONTRACT_DATE = QName.createQName(BeCPGModel.BECPG_URI, "contractDate");
	private static final QName PROP_PACKAGING_DESCRIPTION = QName.createQName(BeCPGModel.BECPG_URI, "packagingDescription");
	private static final QName PROP_SDS_SAFETY_INSTRUCTIONS = QName.createQName(GHSModel.GHS_URI, "sdsSafetyInstructions");

	@Autowired
	protected ProductService productService;

	@Test
	public void testChocolateEclairWithAllLists() {
		final NodeRef productNodeRef = inWriteTx(() -> new StandardChocolateEclairTestProduct.Builder().withAlfrescoRepository(alfrescoRepository)
				.withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(true).withLabeling(true).withGenericRawMaterial(true)
				.withStocks(true).withIngredients(true).withSurvey(true).withScoreList(true).withClaim(true).withSpecification(true).withNuts(true)
				.withProcess(true).build().createTestProduct().getNodeRef());

		assertFormulates(productNodeRef);

		inReadTx(() -> {
			ProductData product = (ProductData) alfrescoRepository.findOne(productNodeRef);
			Assert.assertNotNull("Composition should be created", product.getCompoList());
			Assert.assertFalse("Composition should not be empty", product.getCompoList().isEmpty());
			Assert.assertNotNull("Ingredient list should be created", product.getIngList());
			Assert.assertFalse("Ingredient list should not be empty", product.getIngList().isEmpty());
			return null;
		});
	}

	@Test
	public void testSoapWithAllLists() {
		final NodeRef productNodeRef = inWriteTx(() -> new StandardSoapTestProduct.Builder().withAlfrescoRepository(alfrescoRepository)
				.withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(true).withPhysico(true).withSpecification(true)
				.withScore(true).withToxicology(true).withPackaging(true).withProcess(true).withLabeling(true).withClaim(true).withMicrobio(true)
				.withAllergens(true).withRegulatory(true).build().createTestProduct().getNodeRef());

		assertFormulates(productNodeRef);
	}

	@Test
	public void testGreenScoreWithAllLists() {
		final NodeRef productNodeRef = inWriteTx(() -> new GreenScoreSpecificationTestProduct.Builder().withAlfrescoRepository(alfrescoRepository)
				.withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(true).withPhysico(true).withSpecification(true)
				.withScore(true).withToxicology(true).withPackaging(true).withProcess(true).withLabeling(true).withClaim(true).withMicrobio(true)
				.withAllergens(true).withRegulatory(true).build().createTestProduct().getNodeRef());

		assertFormulates(productNodeRef);
	}

	@Test
	public void testBodyMilkWithAllLists() {
		final NodeRef productNodeRef = inWriteTx(() -> new StandardBodyMilkTestProduct.Builder().withAlfrescoRepository(alfrescoRepository)
				.withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(true).withPhysico(true).withSpecification(true)
				.withScore(true).withToxicology(true).withPackaging(true).withProcess(true).withLabeling(true).withClaim(true).withMicrobio(true)
				.withAllergens(true).withRegulatory(true).build().createTestProduct().getNodeRef());

		assertFormulates(productNodeRef);
	}

	@Test
	public void testProductInformationFileProduct() {
		final NodeRef productNodeRef = inWriteTx(() -> new ProductInformationFileTestProduct.Builder().withAlfrescoRepository(alfrescoRepository)
				.withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(true).withPhysico(true).withToxicology(true)
				.withPackaging(true).withProcess(true).withLabeling(true).withClaim(true).withMicrobio(true).withAllergens(true)
				.withRegulatory(true).build().createTestProduct().getNodeRef());

		assertFormulates(productNodeRef);

		inReadTx(() -> {
			ProductData product = (ProductData) alfrescoRepository.findOne(productNodeRef);
			Assert.assertFalse("Ingredient list should be formulated", product.getIngList().isEmpty());
			Assert.assertTrue("Primary packaging should be present", product.getPackagingList().stream()
					.anyMatch(item -> PackagingLevel.Primary.equals(item.getPkgLevel())));
			Assert.assertFalse("Fragrance allergens should be formulated", product.getAllergenList().isEmpty());
			Assert.assertEquals(ProductInformationFileTestProduct.EAN_CODE, nodeService.getProperty(productNodeRef, PLMModel.PROP_EAN_CODE));
			Assert.assertEquals("The family is the product category of the PIF", ProductInformationFileTestProduct.PRODUCT_FAMILY,
					nodeService.getProperty(product.getHierarchy1(), BeCPGModel.PROP_LKV_VALUE));
			Assert.assertEquals(ProductInformationFileTestProduct.PRODUCT_SUB_FAMILY,
					nodeService.getProperty(product.getHierarchy2(), BeCPGModel.PROP_LKV_VALUE));
			return null;
		});
	}

	/**
	 * The PIF sample is a compliant product: its exposure scenario allows at least 100% of the product.
	 */
	@Test
	public void testProductInformationFileExposureScenarioIsCompliant() {
		final NodeRef productNodeRef = inWriteTx(() -> new ProductInformationFileTestProduct.Builder().withAlfrescoRepository(alfrescoRepository)
				.withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(true).withToxicology(true).build()
				.createTestProduct().getNodeRef());

		assertFormulates(productNodeRef);

		inReadTx(() -> {
			ProductData product = (ProductData) alfrescoRepository.findOne(productNodeRef);
			Assert.assertEquals("One exposure scenario", 1, product.getToxList().size());
			Double maxProductPerc = product.getToxList().get(0).getValue();
			StringBuilder ingredients = new StringBuilder();
			for (IngListDataItem ing : product.getIngList()) {
				ingredients.append('\n').append(nodeService.getProperty(ing.getIng(), BeCPGModel.PROP_CHARACT_NAME)).append(" ").append(ing.getQtyPerc())
						.append("% max=").append(nodeService.getProperty(ing.getIng(), PLMModel.PROP_ING_TOX_MAX_VALUES));
			}
			Assert.assertNotNull("The exposure scenario should be computed" + ingredients, maxProductPerc);
			Assert.assertTrue("The exposure scenario should allow the whole product, got " + maxProductPerc + "%" + ingredients, maxProductPerc >= 100d);
			return null;
		});
	}

	/**
	 * The INCI list of the PIF sample keeps the precision of the fragrance allergens: 0.015% of linalool is not
	 * rounded to 0.01% as in the allergen table.
	 */
	@Test
	public void testProductInformationFileInciListKeepsAllergenPrecision() {
		final NodeRef productNodeRef = inWriteTx(() -> new ProductInformationFileTestProduct.Builder().withAlfrescoRepository(alfrescoRepository)
				.withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(true).withLabeling(true).withAllergens(true).build()
				.createTestProduct().getNodeRef());

		assertFormulates(productNodeRef);

		inReadTx(() -> {
			ProductData product = (ProductData) alfrescoRepository.findOne(productNodeRef);
			Assert.assertFalse("The INCI list should be formulated", product.getLabelingListView().getIngLabelingList().isEmpty());
			String inciList = product.getLabelingListView().getIngLabelingList().get(0).getValue().getValue(Locale.ENGLISH);
			Assert.assertTrue("Linalool should keep its 0.015%: " + inciList, inciList.contains("LINALOOL 0.015%"));
			Assert.assertTrue("Water should keep its 77.475%: " + inciList, inciList.contains("AQUA 77.475%"));
			return null;
		});
	}

	/**
	 * With presentable names, the PIF sample, its raw materials and suppliers carry no emoji nor run timestamp, and a
	 * second product built in the same folder gets a numbered name and reuses the suppliers.
	 */
	@Test
	public void testProductInformationFilePresentableNames() {
		final NodeRef first = inWriteTx(() -> new ProductInformationFileTestProduct.Builder().withPresentableNames(true)
				.withAlfrescoRepository(alfrescoRepository).withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(true)
				.build().createTestProduct().getNodeRef());
		final NodeRef second = inWriteTx(() -> new ProductInformationFileTestProduct.Builder().withPresentableNames(true)
				.withAlfrescoRepository(alfrescoRepository).withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(true)
				.build().createTestProduct().getNodeRef());

		inReadTx(() -> {
			Assert.assertEquals(ProductInformationFileTestProduct.PRESENTABLE_PRODUCT_NAME, nodeService.getProperty(first, ContentModel.PROP_NAME));
			Assert.assertEquals(ProductInformationFileTestProduct.PRESENTABLE_PRODUCT_NAME + " (2)", nodeService.getProperty(second, ContentModel.PROP_NAME));

			NodeRef water = findRawMaterial(first, ProductInformationFileTestProduct.WATER);
			Assert.assertEquals(ProductInformationFileTestProduct.WATER, nodeService.getProperty(water, ContentModel.PROP_NAME));
			NodeRef waterSupplier = nodeService.getTargetAssocs(water, PLMModel.ASSOC_SUPPLIERS).get(0).getTargetRef();
			Assert.assertFalse("Supplier name without run timestamp",
					((String) nodeService.getProperty(waterSupplier, ContentModel.PROP_NAME)).matches(".* - \\d+$"));

			NodeRef secondWater = findRawMaterial(second, ProductInformationFileTestProduct.WATER);
			Assert.assertEquals(ProductInformationFileTestProduct.WATER + " (2)", nodeService.getProperty(secondWater, ContentModel.PROP_NAME));
			Assert.assertEquals("The supplier of the first product is reused", waterSupplier,
					nodeService.getTargetAssocs(secondWater, PLMModel.ASSOC_SUPPLIERS).get(0).getTargetRef());
			return null;
		});
	}

	@Test
	public void testProductInformationFileHazardousRawMaterialsHoldTheirSafetyData() {
		final NodeRef productNodeRef = inWriteTx(() -> new ProductInformationFileTestProduct.Builder().withAlfrescoRepository(alfrescoRepository)
				.withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(true).build().createTestProduct().getNodeRef());

		inReadTx(() -> {
			NodeRef fragrance = findRawMaterial(productNodeRef, ProductInformationFileTestProduct.FRAGRANCE);
			Assert.assertFalse("The fragrance should hold hazard statements", nodeService.getTargetAssocs(fragrance, ASSOC_SDS_HAZARD_STATEMENTS).isEmpty());
			Assert.assertFalse("The fragrance should hold precautionary statements",
					nodeService.getTargetAssocs(fragrance, ASSOC_SDS_PRECAUTIONARY_STATEMENTS).isEmpty());
			Assert.assertFalse("The fragrance should hold personal protections",
					nodeService.getTargetAssocs(fragrance, ASSOC_SDS_PERSONAL_PROTECTIONS).isEmpty());
			Assert.assertNotNull("The fragrance should hold safety instructions", nodeService.getProperty(fragrance, PROP_SDS_SAFETY_INSTRUCTIONS));
			Assert.assertFalse("The flammable fragrance should hold its UN number", nodeService.getTargetAssocs(fragrance, ASSOC_SDS_ONU_CODE).isEmpty());
			return null;
		});
	}

	@Test
	public void testProductInformationFileFragranceHoldsItsRegulatoryRestrictions() {
		final NodeRef productNodeRef = inWriteTx(() -> new ProductInformationFileTestProduct.Builder().withAlfrescoRepository(alfrescoRepository)
				.withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(true).build().createTestProduct().getNodeRef());

		inReadTx(() -> {
			ProductData fragrance = (ProductData) alfrescoRepository.findOne(findRawMaterial(productNodeRef, ProductInformationFileTestProduct.FRAGRANCE));
			Assert.assertNotNull("The fragrance should hold regulatory restrictions", fragrance.getIngRegulatoryList());
			Assert.assertFalse("The fragrance should hold regulatory restrictions", fragrance.getIngRegulatoryList().isEmpty());
			for (IngRegulatoryListDataItem restriction : fragrance.getIngRegulatoryList()) {
				Assert.assertNotNull("Each restriction should cite its regulation", restriction.getCitation());
				Assert.assertNotNull("Each restriction should hold its restriction level", restriction.getRestrictionLevels());
			}
			return null;
		});
	}

	@Test
	public void testProductInformationFileRawMaterialsHoldTheirSheetData() {
		final NodeRef productNodeRef = inWriteTx(() -> new ProductInformationFileTestProduct.Builder().withAlfrescoRepository(alfrescoRepository)
				.withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(true).build().createTestProduct().getNodeRef());

		inReadTx(() -> {
			ProductData product = (ProductData) alfrescoRepository.findOne(productNodeRef);
			for (CompoListDataItem compoItem : product.getCompoList()) {
				assertHoldsSheetData(compoItem.getProduct());
			}
			Assert.assertNotNull("A single substance raw material should hold its CAS number",
					nodeService.getProperty(findRawMaterial(productNodeRef, ProductInformationFileTestProduct.GLYCERIN), PLMModel.PROP_CAS_NUMBER));
			return null;
		});
	}

	/**
	 * Checks a raw material holds the data its technical sheet prints: codes, commercial data, conditions and shelf life.
	 *
	 * @param rawMaterialNodeRef the raw material
	 */
	private void assertHoldsSheetData(NodeRef rawMaterialNodeRef) {
		String name = (String) nodeService.getProperty(rawMaterialNodeRef, ContentModel.PROP_NAME);
		for (QName property : List.of(BeCPGModel.PROP_ERP_CODE, PLMModel.PROP_EAN_CODE, PROP_SUPPLIER_REF_CODE, ContentModel.PROP_TITLE,
				ContentModel.PROP_DESCRIPTION, PLMModel.PROP_PRODUCT_COMMENTS, PLMModel.PROP_PRODUCT_DENSITY, PLMModel.PROP_USE_BY_DATE,
				PLMModel.PROP_PERIOD_AFTER_OPENING, PROP_CONTRACT_DATE, PROP_PACKAGING_DESCRIPTION, PLMModel.PROP_ING_TYPE_V2)) {
			Assert.assertNotNull(name + " should hold " + property.getLocalName(), nodeService.getProperty(rawMaterialNodeRef, property));
		}
		Assert.assertFalse(name + " should hold storage conditions",
				nodeService.getTargetAssocs(rawMaterialNodeRef, PLMModel.ASSOC_STORAGE_CONDITIONS).isEmpty());
		Assert.assertFalse(name + " should hold precautions of use", nodeService.getTargetAssocs(rawMaterialNodeRef, PLMModel.ASSOC_PRECAUTION_OF_USE).isEmpty());
	}

	@Test
	public void testProductInformationFileRawMaterialsHoldTheirSafetyInstructions() {
		final NodeRef productNodeRef = inWriteTx(() -> new ProductInformationFileTestProduct.Builder().withAlfrescoRepository(alfrescoRepository)
				.withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(true).build().createTestProduct().getNodeRef());

		inReadTx(() -> {
			ProductData product = (ProductData) alfrescoRepository.findOne(productNodeRef);
			Assert.assertFalse("The PIF product should have raw materials", product.getCompoList().isEmpty());
			for (CompoListDataItem compoItem : product.getCompoList()) {
				Assert.assertNotNull("Each raw material should hold safety instructions: " + nodeService.getProperty(compoItem.getProduct(), ContentModel.PROP_NAME),
						nodeService.getProperty(compoItem.getProduct(), PROP_SDS_SAFETY_INSTRUCTIONS));
			}
			return null;
		});
	}

	/**
	 * Finds a raw material of the composition by the name its unique node name starts with.
	 *
	 * @param productNodeRef the product
	 * @param name the name of the raw material
	 * @return the raw material
	 */
	private NodeRef findRawMaterial(NodeRef productNodeRef, String name) {
		ProductData product = (ProductData) alfrescoRepository.findOne(productNodeRef);
		for (CompoListDataItem compoItem : product.getCompoList()) {
			if (((String) nodeService.getProperty(compoItem.getProduct(), ContentModel.PROP_NAME)).startsWith(name)) {
				return compoItem.getProduct();
			}
		}
		throw new AssertionError("The composition should hold " + name);
	}

	@Test
	public void testCakeWithLocalSemiFinished() {
		final NodeRef productNodeRef = inWriteTx(
				() -> new StandardCakeWithLocalSemiFinishedTestProduct.Builder().withAlfrescoRepository(alfrescoRepository)
						.withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(true).build().createTestProduct().getNodeRef());

		assertFormulates(productNodeRef);

		inReadTx(() -> {
			ProductData product = (ProductData) alfrescoRepository.findOne(productNodeRef);
			Assert.assertNotNull("Composition should be created", product.getCompoList());
			Assert.assertFalse("Composition should not be empty", product.getCompoList().isEmpty());
			return null;
		});
	}

	/**
	 * Formulates the product and checks it is still readable afterwards.
	 *
	 * @param productNodeRef the product to formulate
	 */
	private void assertFormulates(NodeRef productNodeRef) {
		Assert.assertNotNull("Product should have been created", productNodeRef);

		inWriteTx(() -> {
			productService.formulate(productNodeRef);
			return null;
		});

		inReadTx(() -> {
			Assert.assertNotNull("Product should be readable after formulation", alfrescoRepository.findOne(productNodeRef));
			return null;
		});
	}

}
