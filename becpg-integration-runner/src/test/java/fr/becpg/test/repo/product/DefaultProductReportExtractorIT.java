/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.test.repo.product;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;
import org.dom4j.Element;
import org.json.JSONObject;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.junit.Assert;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;

import fr.becpg.model.PLMModel;
import fr.becpg.model.PackModel;
import fr.becpg.repo.admin.PLMInitRepoVisitor;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.LocalSemiFinishedProductData;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.ProductSpecificationData;
import fr.becpg.repo.product.data.SemiFinishedProductData;
import fr.becpg.repo.product.data.constraints.CostType;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.productList.AllergenListDataItem;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.CostListDataItem;
import fr.becpg.repo.product.data.productList.NutListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.repo.product.data.productList.ResourceParamDataItem;
import fr.becpg.repo.product.report.ProductReportExtractorPlugin;
import fr.becpg.repo.report.entity.EntityReportData;

/**
 * The Class DefaultProductReportExtractorTest.
 *
 * @author querephi
 */
public class DefaultProductReportExtractorIT extends AbstractFinishedProductTest {

	
	private static final Log logger = LogFactory.getLog(DefaultProductReportExtractorIT.class);

	private static final String SF_WITH_LINE_INSTRUCTION = "SF with line instruction";

	private static final String SF_WITHOUT_LINE_INSTRUCTION = "SF without line instruction";

	private static final String SF_INSTRUCTION = "Preparation Step 1";

	private static final String LINE_INSTRUCTION = "(25 gr)";

	private static final String TAG_DATALISTS = "dataLists";

	private static final String TAG_COMPOLISTS = "compoLists";

	private static final String ATTR_COMPOLIST_PRODUCT = "compoListProduct";

	/** The preferences first set by hand on the cost sheets, which extracted every list of every component */
	private static final String WORKAROUND_COST_REPORT_PARAMETERS = "{\"prefs\":{\"componentDatalistsToExtract\":\"bcpg:costList\","
			+ "\"maxCompoListLevelToExtract\":\"2\",\"extractInMultiLevel\":\"true\","
			+ "\"assocsToExtractWithDataList\":\"bcpg:compoListProduct,bcpg:packagingListProduct,mpm:plResource\"}}";

	private static final String COMPONENT_COST_XPATH = "dataLists/compoLists/compoList/dataLists/costLists/costList";

	private static final String COMPONENT_XPATH = "dataLists/compoLists/compoList/compoListProduct/*";

	private static final String COMPOSITION_LINE_XPATH = "dataLists/compoLists/compoList";

	private static final String RAW_MATERIAL_LINE_XPATH = COMPOSITION_LINE_XPATH + "[compoListProduct/rawMaterial]";

	private static final String RAW_MATERIAL_LINE_WITH_COST_XPATH = RAW_MATERIAL_LINE_XPATH + "[dataLists/costLists/costList]";

	private static final String COMPONENT_LISTS_XPATH = COMPONENT_XPATH + "/dataLists/*";

	private static final String SEMI_FINISHED_LINE_XPATH = COMPOSITION_LINE_XPATH + "[compoListProduct/semiFinishedProduct]";

	private static final String LOCAL_SEMI_FINISHED_LINE_XPATH = COMPOSITION_LINE_XPATH + "[compoListProduct/localSemiFinishedProduct]";

	private static final String CURRENT_COST_ATTRIBUTE = "currentCost";

	private static final String ATTR_QTY_FOR_COST = "qtyForCost";

	private static final List<String> LINE_COST_ATTRIBUTES = List.of(CURRENT_COST_ATTRIBUTE, "previousCost", "futureCost", "futureCost2", "futureCost3",
			"futureCost4");

	@Autowired
	@Qualifier("productReportExtractor")
	private ProductReportExtractorPlugin defaultProductReportExtractor;

	@Autowired
	private AssociationService associationService;

	@Override
	public void setUp() throws Exception {
		super.setUp();

		// create RM and lSF
		initParts();
	}

	@Test
	public void testReport() throws InterruptedException {

		logger.debug("testReport()");

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

			/*-- Create finished product --*/
			logger.debug("/*-- Create finished product --*/");
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Produit fini 1");
			finishedProduct.setLegalName("Legal Produit fini 1");
			finishedProduct.setHierarchy1(HIERARCHY1_FROZEN_REF);
			finishedProduct.setHierarchy2(HIERARCHY2_FISH_REF);
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setQty(2d);
			finishedProduct.setNetWeight(2d);
			List<PackagingListDataItem> packagingList = new ArrayList<>();
			packagingList.add(PackagingListDataItem.build().withQty(1d).withUnit(ProductUnit.P).withPkgLevel(PackagingLevel.Primary).withIsMaster(true).withProduct(packagingMaterial1NodeRef));
			packagingList.add(PackagingListDataItem.build().withQty(3d).withUnit(ProductUnit.m).withPkgLevel(PackagingLevel.Primary).withIsMaster(true).withProduct(packagingMaterial2NodeRef));
			packagingList.add(PackagingListDataItem.build().withQty(8d).withUnit(ProductUnit.PP).withPkgLevel(PackagingLevel.Tertiary).withIsMaster(true).withProduct(packagingMaterial3NodeRef));
			packagingList.add(PackagingListDataItem.build().withQty(2d).withUnit(ProductUnit.P).withPkgLevel(PackagingLevel.Secondary).withIsMaster(true).withProduct(packagingMaterial4NodeRef));
			finishedProduct.getPackagingListView().setPackagingList(packagingList);

			List<CostListDataItem> costList = new ArrayList<>();
			costList.add(new CostListDataItem(null, 1d, "€/P", null, pkgCost1, false));
			costList.add(new CostListDataItem(null, 2d, "€/P", null, pkgCost2, false));
			costList.add(new CostListDataItem(null, 0.5d, "€/kg", null, cost1, false));
			costList.add(new CostListDataItem(null, 1.2d, "€/kg", null, cost2, false));
			finishedProduct.setCostList(costList);

			List<NutListDataItem> nutList = new ArrayList<>();
			nutList.add(NutListDataItem.build().withValue(12d).withUnit("g/100g").withMini(0d).withMaxi(0d).withGroup("Group1").withNut(nut1).withIsManual(false));
			nutList.add(NutListDataItem.build().withValue(null).withUnit("g/100g").withMini(null).withMaxi(null).withGroup("Group1").withNut(nut2).withIsManual(false));
			nutList.add(NutListDataItem.build().withValue(15d).withUnit("g/100g").withMini(10d).withMaxi(20d).withGroup("Group2").withNut(nut3).withIsManual(false));
			nutList.add(NutListDataItem.build().withValue(5d).withUnit("mg/100g").withMini(2d).withMaxi(8d).withGroup("Group2").withNut(nut4).withIsManual(false));
			finishedProduct.setNutList(nutList);

			List<AllergenListDataItem> allergenList = new ArrayList<>();
			allergenList.add(AllergenListDataItem.build().withQtyPerc(1.5d).withVoluntary(true).withInVoluntary(false).withAllergen(allergen1).withIsManual(false));
			allergenList.add(AllergenListDataItem.build().withQtyPerc(0.1d).withVoluntary(false).withInVoluntary(true).withAllergen(allergen2).withIsManual(false));
			allergenList.add(AllergenListDataItem.build().withQtyPerc(null).withVoluntary(false).withInVoluntary(false).withAllergen(allergen3).withIsManual(false));
			allergenList.add(AllergenListDataItem.build().withQtyPerc(null).withVoluntary(false).withInVoluntary(false).withAllergen(allergen4).withIsManual(false));
			finishedProduct.setAllergenList(allergenList);

			// Level 1: Semi-finished 1
			SemiFinishedProductData sf1 = new SemiFinishedProductData();
			sf1.setName("Standard SF 1");
			sf1.setLegalName("Legal SF 1");
			NodeRef sf1NodeRef = alfrescoRepository.create(getTestFolderNodeRef(), sf1).getNodeRef();

			// Level 2: Semi-finished 2
			SemiFinishedProductData sf2 = new SemiFinishedProductData();
			sf2.setName("Standard SF 2");
			sf2.setLegalName("Legal SF 2");
			NodeRef sf2NodeRef = alfrescoRepository.create(getTestFolderNodeRef(), sf2).getNodeRef();

			// Level 1: Semi-finished 3
			SemiFinishedProductData sf3 = new SemiFinishedProductData();
			sf3.setName("Standard SF 3");
			sf3.setLegalName("Legal SF 3");
			NodeRef sf3NodeRef = alfrescoRepository.create(getTestFolderNodeRef(), sf3).getNodeRef();

			List<CompoListDataItem> sf1Compo = new ArrayList<>();
			sf1Compo.add(CompoListDataItem.build().withQtyUsed(0.5d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail).withProduct(sf2NodeRef));
			sf1Compo.add(CompoListDataItem.build().withQtyUsed(0.5d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial3NodeRef));
			sf1.getCompoListView().setCompoList(sf1Compo);
			alfrescoRepository.save(sf1);

			List<CompoListDataItem> sf2Compo = new ArrayList<>();
			sf2Compo.add(CompoListDataItem.build().withQtyUsed(0.8d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));
			sf2Compo.add(CompoListDataItem.build().withQtyUsed(0.2d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial2NodeRef));
			sf2.getCompoListView().setCompoList(sf2Compo);
			alfrescoRepository.save(sf2);

			List<CompoListDataItem> sf3Compo = new ArrayList<>();
			sf3Compo.add(CompoListDataItem.build().withQtyUsed(0.5d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial4NodeRef));
			sf3Compo.add(CompoListDataItem.build().withQtyUsed(0.5d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare).withProduct(rawMaterialWaterNodeRef));
			sf3.getCompoListView().setCompoList(sf3Compo);
			alfrescoRepository.save(sf3);

			List<CompoListDataItem> compoList = new ArrayList<>();
			compoList.add(CompoListDataItem.build().withQtyUsed(1.0d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail).withProduct(sf1NodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(1.0d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail).withProduct(sf3NodeRef));
			
			finishedProduct.getCompoListView().setCompoList(compoList);
			NodeRef finishedProductNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();

			// ProductSpecification
			ProductSpecificationData psd = new ProductSpecificationData();
			psd.setName("PSD");
			List<ResourceParamDataItem> resourceParams = new ArrayList<>();
			resourceParams.add(new ResourceParamDataItem("name", "title", "descr"));
			psd.setResourceParams(resourceParams);
			NodeRef psdNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), psd).getNodeRef();

			// assoc is readonly
			ArrayList<NodeRef> psdNodeRefs = new ArrayList<>();
			psdNodeRefs.add(psdNodeRef);
			associationService.update(finishedProduct.getNodeRef(), PLMModel.ASSOC_PRODUCT_SPECIFICATIONS, psdNodeRefs);

			// add labelingTemplate aspect
			ProductData finishedProductData = (ProductData) alfrescoRepository.findOne(finishedProductNodeRef);
			Map<QName, Serializable> properties = new HashMap<>();
			properties.put(PackModel.PROP_LABELING_POSITION, "Côté de la boîte");
			nodeService.addAspect(finishedProductData.getPackagingList().get(0).getNodeRef(), PackModel.ASPECT_LABELING, properties);
			associationService.update(finishedProductData.getPackagingList().get(0).getNodeRef(), PackModel.ASSOC_LABELING_TEMPLATE,
					labelingTemplateNodeRef);

			nodeService.setProperty(finishedProductNodeRef, ContentModel.PROP_DESCRIPTION,
					"Descr line 1 " + System.getProperty("line.separator") + " descr line 2");

			productService.formulate(sf2NodeRef);
			productService.formulate(sf1NodeRef);
			productService.formulate(sf3NodeRef);
			productService.formulate(finishedProductNodeRef);

			Map<String, String> preferences = new HashMap<>();
			preferences.put("extractInMultiLevel", "true");
			preferences.put("maxCompoListLevelToExtract", "5");
			preferences.put("extractRawMaterial", "true");
			preferences.put("extractPriceBreaks", "true");
			preferences.put("extractWUsed", "true");
			preferences.put("componentDatalistsToExtract", "compoList,packagingList,processList,nutList,allergenList,costList");

			EntityReportData entityReportData = defaultProductReportExtractor.extract(finishedProductNodeRef, preferences);
			Assert.assertNotNull( entityReportData.getXmlDataSource());
			logger.info("XmlData : " + entityReportData.getXmlDataSource().asXML());

			return null;
		}, false, true);
	}

	/**
	 * The cost sheet created at init extracts the costs of the components and their properties, but not their lists:
	 * those would blow up the data source of a rich product.
	 */
	@Test
	public void testCostSheetPreferencesKeepToTheCostLists() {
		inWriteTx(() -> {
			NodeRef finishedProductNodeRef = createTwoLevelFinishedProduct();

			Element costSheet = defaultProductReportExtractor.extract(finishedProductNodeRef, preferences(PLMInitRepoVisitor.COST_REPORT_PARAMETERS))
					.getXmlDataSource();
			Element workaround = defaultProductReportExtractor
					.extract(finishedProductNodeRef, preferences(WORKAROUND_COST_REPORT_PARAMETERS)).getXmlDataSource();

			logger.info("Cost sheet data source: " + costSheet.asXML().length() + " chars, " + workaround.asXML().length()
					+ " with the workaround preferences");
			Assert.assertFalse("the component costs are extracted", costSheet.selectNodes(COMPONENT_COST_XPATH).isEmpty());
			Assert.assertFalse("the components are extracted", costSheet.selectNodes(COMPONENT_XPATH).isEmpty());
			Assert.assertTrue("their lists are not", costSheet.selectNodes(COMPONENT_LISTS_XPATH).isEmpty());
			Assert.assertFalse("the workaround extracted them", workaround.selectNodes(COMPONENT_LISTS_XPATH).isEmpty());
			return null;
		});
	}

	/**
	 * #38241: the raw materials of a semi-finished product, and those of a semi-finished product nested in it, are
	 * listed on the cost sheet with the cost list of their component. With a maximum level, the lines of the last
	 * extracted level came without their cost and the deeper ones were not listed.
	 */
	@Test
	public void testCostSheetGivesEveryCompositionLineItsCosts() {
		inWriteTx(() -> {
			NodeRef finishedProductNodeRef = createThreeLevelFinishedProduct();

			Element costSheet = defaultProductReportExtractor.extract(finishedProductNodeRef, preferences(PLMInitRepoVisitor.COST_REPORT_PARAMETERS))
					.getXmlDataSource();

			Assert.assertEquals("the two semi-finished products and the two raw materials are listed", 4,
					costSheet.selectNodes(COMPOSITION_LINE_XPATH).size());
			Assert.assertEquals("the raw materials of both semi-finished products are listed", 2, costSheet.selectNodes(RAW_MATERIAL_LINE_XPATH).size());
			Assert.assertEquals("every raw material line carries its costs", 2, costSheet.selectNodes(RAW_MATERIAL_LINE_WITH_COST_XPATH).size());
			Assert.assertTrue("the components still come without their other lists", costSheet.selectNodes(COMPONENT_LISTS_XPATH).isEmpty());
			return null;
		});
	}

	/**
	 * #38241: a composition line carries the cost of its component as the cost sheet reads it, for every cost
	 * column: a semi-finished product shows the sum of its costs instead of the first row of its cost list.
	 */
	@Test
	public void testCostSheetLineCarriesTheCostsOfItsComponent() {
		inWriteTx(() -> {
			nodeService.setProperty(cost1, PLMModel.PROP_COSTTYPE, CostType.Composition.toString());
			nodeService.setProperty(cost2, PLMModel.PROP_COSTTYPE, CostType.Composition.toString());
			NodeRef finishedProductNodeRef = createThreeLevelFinishedProduct();

			Element costSheet = defaultProductReportExtractor.extract(finishedProductNodeRef, preferences(PLMInitRepoVisitor.COST_REPORT_PARAMETERS))
					.getXmlDataSource();

			for (Object line : costSheet.selectNodes(COMPOSITION_LINE_XPATH)) {
				for (String costAttribute : LINE_COST_ATTRIBUTES) {
					Assert.assertNotNull("every line carries " + costAttribute, ((Element) line).attributeValue(costAttribute));
				}
			}
			Element semiFinishedLine = (Element) costSheet.selectSingleNode(SEMI_FINISHED_LINE_XPATH);
			Assert.assertTrue("the semi-finished line carries the cost of its raw materials",
					Double.parseDouble(semiFinishedLine.attributeValue(CURRENT_COST_ATTRIBUTE)) > 0d);
			return null;
		});
	}

	/**
	 * The line of a local semi-finished product carries what its ingredients cost, its loss included,
	 * and the quantity of its ingredients includes that loss, as formulation counts it (#38241).
	 */
	@Test
	public void testLocalSemiFinishedLineCarriesTheCostOfItsIngredientsWithItsLoss() {
		inWriteTx(() -> {
			nodeService.setProperty(cost1, PLMModel.PROP_COSTTYPE, CostType.Composition.toString());
			nodeService.setProperty(cost2, PLMModel.PROP_COSTTYPE, CostType.Composition.toString());
			NodeRef finishedProductNodeRef = createFinishedProductWithLocalSemiFinished();

			Element costSheet = defaultProductReportExtractor.extract(finishedProductNodeRef, preferences(PLMInitRepoVisitor.COST_REPORT_PARAMETERS))
					.getXmlDataSource();

			Element localSemiFinishedLine = (Element) costSheet.selectSingleNode(LOCAL_SEMI_FINISHED_LINE_XPATH);
			List<Element> ingredientLines = new ArrayList<>();
			for (Object line : costSheet.selectNodes(RAW_MATERIAL_LINE_XPATH)) {
				ingredientLines.add((Element) line);
			}
			Assert.assertEquals(2, ingredientLines.size());

			double ingredientsCost = 0d;
			for (Element ingredientLine : ingredientLines) {
				Assert.assertEquals("the ingredient quantity includes the loss of its local semi-finished product", 0.55d,
						attributeOf(ingredientLine, ATTR_QTY_FOR_COST), 1e-9);
				ingredientsCost += attributeOf(ingredientLine, ATTR_QTY_FOR_COST) * attributeOf(ingredientLine, CURRENT_COST_ATTRIBUTE);
			}
			Assert.assertTrue("the ingredients have a cost", ingredientsCost > 0d);
			Assert.assertEquals("the local semi-finished line carries the cost of its ingredients", ingredientsCost,
					attributeOf(localSemiFinishedLine, ATTR_QTY_FOR_COST) * attributeOf(localSemiFinishedLine, CURRENT_COST_ATTRIBUTE), 1e-9);
			return null;
		});
	}

	private NodeRef createFinishedProductWithLocalSemiFinished() {
		LocalSemiFinishedProductData localSemiFinished = new LocalSemiFinishedProductData();
		localSemiFinished.setName("Cost sheet local SF");
		NodeRef localSemiFinishedNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), localSemiFinished).getNodeRef();

		FinishedProductData finishedProduct = new FinishedProductData();
		finishedProduct.setName("Cost sheet PF with local SF");
		finishedProduct.setUnit(ProductUnit.kg);
		finishedProduct.setQty(1d);
		List<CompoListDataItem> compoList = new ArrayList<>();
		compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(10d).withDeclarationType(DeclarationType.Detail)
				.withProduct(localSemiFinishedNodeRef));
		compoList.add(CompoListDataItem.build().withParent(compoList.get(0)).withQtyUsed(0.5d).withUnit(ProductUnit.kg).withLossPerc(0d)
				.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));
		compoList.add(CompoListDataItem.build().withParent(compoList.get(0)).withQtyUsed(0.5d).withUnit(ProductUnit.kg).withLossPerc(0d)
				.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial2NodeRef));
		finishedProduct.getCompoListView().setCompoList(compoList);
		NodeRef finishedProductNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		productService.formulate(finishedProductNodeRef);
		return finishedProductNodeRef;
	}

	private static double attributeOf(Element line, String attribute) {
		return Double.parseDouble(line.attributeValue(attribute));
	}

	private NodeRef createThreeLevelFinishedProduct() {
		NodeRef innerNodeRef = createFormulatedSemiFinishedProduct("Cost sheet inner SF", rawMaterial1NodeRef);
		NodeRef outerNodeRef = createFormulatedSemiFinishedProduct("Cost sheet outer SF", innerNodeRef, rawMaterial2NodeRef);

		FinishedProductData finishedProduct = new FinishedProductData();
		finishedProduct.setName("Cost sheet three level PF");
		finishedProduct.setUnit(ProductUnit.kg);
		finishedProduct.setQty(1d);
		finishedProduct.getCompoListView().setCompoList(new ArrayList<>(List.of(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg)
				.withDeclarationType(DeclarationType.Detail).withProduct(outerNodeRef))));
		NodeRef finishedProductNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		productService.formulate(finishedProductNodeRef);
		return finishedProductNodeRef;
	}

	private NodeRef createFormulatedSemiFinishedProduct(String name, NodeRef... components) {
		SemiFinishedProductData semiFinishedProduct = new SemiFinishedProductData();
		semiFinishedProduct.setName(name);
		List<CompoListDataItem> compoList = new ArrayList<>();
		for (NodeRef component : components) {
			compoList.add(CompoListDataItem.build().withQtyUsed(0.5d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
					.withProduct(component));
		}
		semiFinishedProduct.getCompoListView().setCompoList(compoList);
		semiFinishedProduct.setCostList(new ArrayList<>(List.of(new CostListDataItem(null, null, null, null, cost1, false),
				new CostListDataItem(null, null, null, null, cost2, false))));
		NodeRef semiFinishedNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), semiFinishedProduct).getNodeRef();
		productService.formulate(semiFinishedNodeRef);
		return semiFinishedNodeRef;
	}

	private NodeRef createTwoLevelFinishedProduct() {
		SemiFinishedProductData semiFinishedProduct = new SemiFinishedProductData();
		semiFinishedProduct.setName("Cost sheet SF");
		List<CompoListDataItem> sfCompo = new ArrayList<>();
		sfCompo.add(CompoListDataItem.build().withQtyUsed(0.5d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
				.withProduct(rawMaterial1NodeRef));
		sfCompo.add(CompoListDataItem.build().withQtyUsed(0.5d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
				.withProduct(rawMaterial2NodeRef));
		semiFinishedProduct.getCompoListView().setCompoList(sfCompo);
		NodeRef sfNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), semiFinishedProduct).getNodeRef();

		FinishedProductData finishedProduct = new FinishedProductData();
		finishedProduct.setName("Cost sheet PF");
		finishedProduct.setUnit(ProductUnit.kg);
		finishedProduct.setQty(1d);
		List<CompoListDataItem> compoList = new ArrayList<>();
		compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
				.withProduct(sfNodeRef));
		compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
				.withProduct(rawMaterial3NodeRef));
		finishedProduct.getCompoListView().setCompoList(compoList);
		NodeRef finishedProductNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();

		productService.formulate(sfNodeRef);
		productService.formulate(finishedProductNodeRef);
		return finishedProductNodeRef;
	}

	private static Map<String, String> preferences(String reportParameters) {
		JSONObject prefs = new JSONObject(reportParameters).getJSONObject("prefs");
		Map<String, String> preferences = new HashMap<>();
		for (String key : prefs.keySet()) {
			preferences.put(key, prefs.getString(key));
		}
		return preferences;
	}

	/**
	 * A composition line pointing to a semi-finished product exposes a single instruction element:
	 * the line's own when it has one, the semi-finished product's otherwise.
	 */
	@Test
	public void testLineInstructionOverridesComponentInstruction() {
		Map<String, List<Element>> instructionsByProduct = inWriteTx(() -> {
			NodeRef sfWithLineInstructionNodeRef = createSemiFinishedProductWithInstruction(SF_WITH_LINE_INSTRUCTION);
			NodeRef sfWithoutLineInstructionNodeRef = createSemiFinishedProductWithInstruction(SF_WITHOUT_LINE_INSTRUCTION);

			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Finished product with line instructions");
			List<CompoListDataItem> compoList = new ArrayList<>();
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
					.withProduct(sfWithLineInstructionNodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
					.withProduct(sfWithoutLineInstructionNodeRef));
			finishedProduct.getCompoListView().setCompoList(compoList);
			NodeRef finishedProductNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
			ProductData createdProduct = (ProductData) alfrescoRepository.findOne(finishedProductNodeRef);

			nodeService.setProperty(createdProduct.getCompoListView().getCompoList().get(0).getNodeRef(), PLMModel.PROP_INSTRUCTION,
					LINE_INSTRUCTION);

			Element entityElt = defaultProductReportExtractor.extract(finishedProductNodeRef, new HashMap<>()).getXmlDataSource();
			return collectInstructionsByProduct(entityElt);
		});

		assertSingleInstruction(LINE_INSTRUCTION, instructionsByProduct.get(SF_WITH_LINE_INSTRUCTION));
		assertSingleInstruction(SF_INSTRUCTION, instructionsByProduct.get(SF_WITHOUT_LINE_INSTRUCTION));
	}

	private NodeRef createSemiFinishedProductWithInstruction(String name) {
		SemiFinishedProductData semiFinishedProduct = new SemiFinishedProductData();
		semiFinishedProduct.setName(name);
		NodeRef semiFinishedProductNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), semiFinishedProduct).getNodeRef();
		nodeService.setProperty(semiFinishedProductNodeRef, PLMModel.PROP_INSTRUCTION, SF_INSTRUCTION);
		return semiFinishedProductNodeRef;
	}

	private static Map<String, List<Element>> collectInstructionsByProduct(Element entityElt) {
		Map<String, List<Element>> instructionsByProduct = new HashMap<>();
		Element compoListsElt = entityElt.element(TAG_DATALISTS).element(TAG_COMPOLISTS);
		for (Element compoListElt : compoListsElt.elements(PLMModel.TYPE_COMPOLIST.getLocalName())) {
			instructionsByProduct.put(compoListElt.attributeValue(ATTR_COMPOLIST_PRODUCT),
					compoListElt.elements(PLMModel.PROP_INSTRUCTION.getLocalName()));
		}
		return instructionsByProduct;
	}

	private static void assertSingleInstruction(String expectedInstruction, List<Element> instructions) {
		Assert.assertNotNull(instructions);
		Assert.assertEquals(1, instructions.size());
		Assert.assertEquals(expectedInstruction, instructions.get(0).getText().trim());
	}
}
