package fr.becpg.test.repo.product.nutrient;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;
import org.springframework.extensions.surf.util.I18NUtil;

import fr.becpg.model.PLMModel;
import fr.becpg.model.ReportModel;
import fr.becpg.repo.PlmRepoConsts;
import fr.becpg.repo.helper.MLTextHelper;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.productList.NutDataItem;
import fr.becpg.repo.product.data.productList.NutListDataItem;
import fr.becpg.repo.product.formulation.nutrient.facts.NutritionFactsData;
import fr.becpg.repo.product.formulation.nutrient.facts.NutritionFactsDataBuilder;
import fr.becpg.repo.product.formulation.nutrient.facts.NutritionFactsLabelResolver;
import fr.becpg.repo.product.formulation.nutrient.facts.NutritionFactsLine;
import fr.becpg.repo.product.formulation.nutrient.facts.NutritionFactsOptions;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;

/**
 * Checks that the model handed over to a nutrition facts template is complete, ordered and already
 * formatted, so that a template never has to compute or look anything up.
 */
public class NutritionFactsDataBuilderTest {

	private static final String NUTRITION_FACTS_BUNDLE = "alfresco/module/becpg-plm-core/messages/nutrition-facts";

	private static final String SUPPORTED_LOCALES = "en_US, fr_FR";

	private static final String VERTICAL_FORMAT = "vertical";

	private static final String CANADA_FORMAT = "canada";

	private static final String CANADA_LINEAR_FORMAT = "canadaLinear";

	private static final String CANADA_SUPPLEMENTED_FORMAT = "canadaSupplemented";

	private static final String CANADA_LINEAR_BILINGUAL_FORMAT = "canadaLinearBilingual";

	private static final String US_REGULATION_KEY = NutritionFactsOptions.US_REGULATION_KEY;

	private static final String CA_REGULATION_KEY = NutritionFactsOptions.CA_REGULATION_KEY;

	/** What Canada puts between a figure and its unit or its percent sign. */
	private static final String NBSP = "\u00A0";

	private static final NodeRef PRODUCT_NODE_REF = new NodeRef("workspace://SpacesStore/product");

	private NutritionFactsDataBuilder builder;

	private NodeService mlNodeService;

	private AlfrescoRepository<RepositoryEntity> alfrescoRepository;

	@SuppressWarnings("unchecked")
	@Before
	public void setUp() {
		MLTextHelper.setSupportedLocales(SUPPORTED_LOCALES);
		I18NUtil.registerResourceBundle(NUTRITION_FACTS_BUNDLE);

		mlNodeService = Mockito.mock(NodeService.class);
		alfrescoRepository = Mockito.mock(AlfrescoRepository.class);
		builder = new NutritionFactsDataBuilder(mlNodeService, alfrescoRepository);
	}

	@After
	public void tearDown() {
		MLTextHelper.setSupportedLocales(null);
	}

	@Test
	public void testNutrientsAreOrderedAndNamedAsTheRegulationRequires() {

		NutritionFactsData data = build(standardProduct());

		Assert.assertEquals("Calories", data.calories().label());
		Assert.assertEquals(List.of("Total Fat", "Saturated Fat", "Cholesterol", "Includes 10g Added Sugars"),
				data.nutrients().stream().map(NutritionFactsLine::label).toList());
		Assert.assertEquals(List.of("Vitamin D"), data.micronutrients().stream().map(NutritionFactsLine::label).toList());
	}

	@Test
	public void testIndentationAndBoldFollowTheRegulation() {

		NutritionFactsData data = build(standardProduct());

		NutritionFactsLine totalFat = lineOf(data, "Total Fat");
		Assert.assertEquals(1, totalFat.indentLevel());
		Assert.assertTrue("Total Fat is a bold, top level nutrient", totalFat.bold());

		NutritionFactsLine saturatedFat = lineOf(data, "Saturated Fat");
		Assert.assertEquals(2, saturatedFat.indentLevel());
		Assert.assertFalse("An indented nutrient is never bold", saturatedFat.bold());

		Assert.assertEquals("Added sugars sits two levels in, under total sugars", 3, lineOf(data, "Includes 10g Added Sugars").indentLevel());
	}

	@Test
	public void testValuesAndDailyValuesAreAlreadyFormatted() {

		NutritionFactsData data = build(standardProduct());

		NutritionFactsLine totalFat = lineOf(data, "Total Fat");
		Assert.assertEquals("8g", totalFat.value());
		Assert.assertEquals("10%", totalFat.dailyValuePercent());
		Assert.assertTrue(totalFat.hasDailyValue());
	}

	@Test
	public void testMandatoryNutrientStaysOnThePanelAtZero() {

		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(List.of(nutListItem("CHOL-", "Cholesterol", 0d, 0d)));

		NutritionFactsData data = build(product);

		Assert.assertEquals("The FDA requires the cholesterol line even at zero", 1, data.nutrients().size());
		Assert.assertEquals("Cholesterol", data.nutrients().get(0).label());
	}

	@Test
	public void testOptionalNutrientAtZeroIsDropped() {

		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(List.of(nutListItem("FAMSCIS", "Monounsaturated", 0d, 0d)));

		Assert.assertTrue(build(product).isEmpty());
	}

	@Test
	public void testOptionalNutrientIsKeptWhenExplicitlyAsked() {

		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(List.of(nutListItem("FAMSCIS", "Monounsaturated", 0d, 0d)));

		NutritionFactsData data = builder.build(product, Locale.US, VERTICAL_FORMAT,
				NutritionFactsOptions.forRegulation(NutritionFactsOptions.US_REGULATION_KEY).withOptionalNutrients());

		Assert.assertEquals(1, data.nutrients().size());
	}

	@Test
	public void testServingHeaderComesFromTheProduct() {

		mockMlProperty(PLMModel.PROP_PRODUCT_NUMBER_OF_SERVINGS, "8");
		mockMlProperty(PLMModel.PROP_PRODUCT_SERVING_SIZE_TEXT, "2/3 cup (55g)");

		NutritionFactsData data = build(standardProduct());

		Assert.assertEquals("8", data.serving().servingsPerContainer());
		Assert.assertEquals("2/3 cup (55g)", data.serving().servingSize());
		Assert.assertTrue(data.serving().hasServingsPerContainer());
	}

	@Test
	public void testServingWordingCarriesTheMetricWeight() {

		mockMlProperty(PLMModel.PROP_PRODUCT_SERVING_SIZE_TEXT, "2/3 cup");
		ProductData product = standardProduct();
		product.setServingSize(55d);
		product.setServingSizeUnit(ProductUnit.g);

		Assert.assertEquals("The FDA states the household measure and its weight together", "2/3 cup (55g)",
				build(product).serving().servingSize());
	}

	@Test
	public void testServingWordingAlreadyStatingItsWeightIsLeftAlone() {

		mockMlProperty(PLMModel.PROP_PRODUCT_SERVING_SIZE_TEXT, "2/3 cup (55g)");
		ProductData product = standardProduct();
		product.setServingSize(55d);
		product.setServingSizeUnit(ProductUnit.g);

		Assert.assertEquals("2/3 cup (55g)", build(product).serving().servingSize());
	}

	@Test
	public void testServingWordingStatingTheExactWeightIsNotGivenTheRoundedOne() {

		mockMlProperty(PLMModel.PROP_PRODUCT_SERVING_SIZE_TEXT, "37.5g");
		ProductData product = standardProduct();
		product.setServingSize(37.5d);
		product.setServingSizeUnit(ProductUnit.g);

		Assert.assertEquals("37.5g", build(product).serving().servingSize());
	}

	@Test
	public void testAddedSugarsIsShortenedWhereTheAmountHasItsOwnColumn() {

		NutritionFactsLine addedSugars = lineOf(build(standardProduct()), "Includes 10g Added Sugars");

		Assert.assertEquals("A dual column panel puts the amount alongside, so the sentence is the shortened one",
				"Incl. Added Sugars", addedSugars.columnLabel());
	}

	@Test
	public void testPanelWordingIsSnapshotForTheTemplate() {

		NutritionFactsData data = build(standardProduct());

		Assert.assertEquals("Nutrition Facts", data.label(NutritionFactsLabelResolver.LABEL_TITLE));
		Assert.assertEquals("% Daily Value*", data.label(NutritionFactsLabelResolver.LABEL_DAILY_VALUE));
		Assert.assertTrue(data.footNote().startsWith("* The % Daily Value (DV)"));
		Assert.assertEquals("An unknown label must never leak a message key", "", data.label("noSuchLabel"));
	}

	@Test
	public void testNutrientUnknownToTheRegulationIsDropped() {

		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(List.of(nutListItem("NOT_A_NUT_CODE", "Exotic", 12d, 3d)));

		Assert.assertTrue(build(product).isEmpty());
	}

	@Test
	public void testAddedSugarsCarriesItsValueInsideTheRegulatedSentence() {

		NutritionFactsLine addedSugars = lineOf(build(standardProduct()), "Includes 10g Added Sugars");

		Assert.assertFalse("The sentence already carries the amount, a panel must not print it twice", addedSugars.printsValue());
		Assert.assertEquals("The amount stays available for the column formats", "10g", addedSugars.value());
		Assert.assertEquals("20%", addedSugars.dailyValuePercent());
	}

	@Test
	public void testCanadianSaturatedFatCarriesTheTransFatDailyValue() {

		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(List.of(nutListItem("FASAT", "Saturated", 1d, 5d, CA_REGULATION_KEY),
				nutListItem("FATRN", "Trans", 2d, 10d, CA_REGULATION_KEY)));

		NutritionFactsData data = builder.build(product, Locale.CANADA, "canada",
				NutritionFactsOptions.forRegulation(NutritionFactsOptions.CA_REGULATION_KEY));

		Assert.assertEquals("Saturated and trans fat share a single percentage under B.01.401", "15" + NBSP + "%",
				lineOf(data, "Saturated").dailyValuePercent());
		Assert.assertFalse("The trans fat line carries no percentage of its own", lineOf(data, "+ Trans").showDailyValue());
	}

	@Test
	public void testBilingualCanadianPanelJoinsTheTwoLanguagesOfEachNutrient() {

		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(
				List.of(nutListItem("FAT", "Fat, total", 8d, 10d, CA_REGULATION_KEY), nutListItem("NA", "Sodium", 160d, 7d, CA_REGULATION_KEY)));

		NutritionFactsData data = buildBilingualCanadian(product);

		Assert.assertEquals("A nutrient states its two languages on its own line, and a wording that reads the same in both only once",
				List.of("Fat / Lipides", "Sodium"), data.nutrients().stream().map(NutritionFactsLine::label).toList());
	}

	@Test
	public void testBilingualCanadianPanelCarriesTheFixedWordingOfBothLanguages() {

		NutritionFactsData data = buildBilingualCanadian(canadianProduct());

		Assert.assertTrue("A bilingual panel is a bilingual panel", data.isBilingual());
		Assert.assertEquals("Nutrition Facts", data.label(NutritionFactsLabelResolver.LABEL_TITLE));
		Assert.assertEquals("Valeur nutritive", data.secondaryLabel(NutritionFactsLabelResolver.LABEL_TITLE));
		Assert.assertTrue("Its footnote is stated in both languages", data.footNote().startsWith("* 5% or less"));
		Assert.assertTrue(data.secondaryFootNote().startsWith("* 5" + NBSP + "% ou moins"));
	}

	@Test
	public void testUnilingualPanelCarriesNoSecondLanguage() {

		Assert.assertFalse("A panel written in a single language must not print anything twice", build(standardProduct()).isBilingual());
		Assert.assertEquals("", build(standardProduct()).secondaryLabel(NutritionFactsLabelResolver.LABEL_TITLE));
	}

	@Test
	public void testCanadianPanelDropsTheCountOfServings() {

		mockMlProperty(PLMModel.PROP_PRODUCT_NUMBER_OF_SERVINGS, "8");

		NutritionFactsData data = builder.build(canadianProduct(), Locale.CANADA, CANADA_FORMAT,
				NutritionFactsOptions.forRegulation(CA_REGULATION_KEY));

		Assert.assertFalse("B.01.401 opens on the serving alone, a bare count would state nothing",
				data.serving().hasServingsPerContainer());
	}

	@Test
	public void testMarkedNutrientIsDeclaredAsASupplementalIngredient() {

		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(List.of(markedAsSupplemental(nutListItem("CAFFN", "Caffein", 100d, null, CA_REGULATION_KEY)),
				nutListItem("VITC-", "Vitamin C", 12d, 13d, CA_REGULATION_KEY)));

		NutritionFactsData data = supplementedCanadianPanel(product);

		Assert.assertTrue("A marked nutrient is declared even though the regulation only authorises it", data.hasSupplementalIngredients());
		Assert.assertEquals("Named by the regulated wording, not the characteristic", List.of("Caffeine"),
				data.supplementalIngredients().stream().map(NutritionFactsLine::label).toList());
		Assert.assertTrue("An authorised nutrient that is not marked stays out of the panel", data.nutrients().isEmpty());
		Assert.assertTrue(data.micronutrients().isEmpty());
	}

	@Test
	public void testSupplementalIngredientFallsBackOnTheUnitOfItsCharacteristic() {

		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(List.of(
				markedAsSupplemental(withCharactUnit(nutListItem("CAFFN", "Caffein", 100d, null, CA_REGULATION_KEY), "mg/100g"))));

		NutritionFactsData data = supplementedCanadianPanel(product);

		Assert.assertEquals("An amount the regulation gives no unit is stated in the unit of the characteristic", "100" + NBSP + "mg",
				data.supplementalIngredients().get(0).value());
	}

	@Test
	public void testCanadianSaturatedFatFlagsItsPercentageAsCoveringTheTransFatLine() {

		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(List.of(nutListItem("FASAT", "Saturated", 1d, 5d, CA_REGULATION_KEY),
				nutListItem("FATRN", "Trans", 2d, 10d, CA_REGULATION_KEY)));

		NutritionFactsData data = builder.build(product, Locale.CANADA, CANADA_FORMAT,
				NutritionFactsOptions.forRegulation(CA_REGULATION_KEY));

		Assert.assertTrue("The percentage covers the two lines, and a panel prints it between them",
				lineOf(data, "Saturated").hasSharedDailyValue());
		Assert.assertFalse("The trans fat line has no percentage of its own to place", lineOf(data, "+ Trans").hasSharedDailyValue());
	}

	@Test
	public void testMarkingOfAnIngredientTheListDoesNotPermitIsIgnored() {

		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(List.of(markedAsSupplemental(nutListItem("NA", "Sodium", 160d, 7d, CA_REGULATION_KEY))));

		NutritionFactsData data = supplementedCanadianPanel(product);

		Assert.assertEquals("Sodium is no permitted supplemental ingredient: its line stays where the regulation puts it",
				List.of("Sodium"), data.nutrients().stream().map(NutritionFactsLine::label).toList());
		Assert.assertFalse(data.nutrients().get(0).supplemental());
		Assert.assertFalse(data.hasSupplementalIngredients());
	}

	@Test
	public void testMarkedAddedSugarsAndWaterStayOutOfTheSupplementalBlock() {

		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(List.of(markedAsSupplemental(nutListItem("SUGAD", "Added sugars", 10d, null, CA_REGULATION_KEY)),
				markedAsSupplemental(nutListItem("WATER", "Water", 56d, null, CA_REGULATION_KEY))));

		Assert.assertFalse("Only what the List of Permitted Supplemental Ingredients names is declared under Supplemented with",
				supplementedCanadianPanel(product).hasSupplementalIngredients());
	}

	@Test
	public void testSupplementalIngredientsAreDeclaredInTheOrderOfTheList() {

		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(List.of(markedAsSupplemental(nutListItem("CAFFN", "Caffein", 100d, null, CA_REGULATION_KEY)),
				markedAsSupplemental(nutListItem("VITD-", "Vitamin D", 2d, 10d, CA_REGULATION_KEY)),
				markedAsSupplemental(nutListItem("VITB6-", "Vitamin B-6", 1d, 76d, CA_REGULATION_KEY))));

		Assert.assertEquals("Vitamins first, B6 before D, then the other ingredients", List.of("Vitamin B6", "Vitamin D", "Caffeine"),
				supplementedCanadianPanel(product).supplementalIngredients().stream().map(NutritionFactsLine::label).toList());
	}

	@Test
	public void testMarkedCoreNutrientIsDeclaredInTheSupplementalBlockOnly() {

		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(List.of(markedAsSupplemental(nutListItem("K", "Potassium", 250d, 7d, CA_REGULATION_KEY)),
				nutListItem("CA", "Calcium", 260d, 20d, CA_REGULATION_KEY)));

		NutritionFactsData data = supplementedCanadianPanel(product);

		Assert.assertEquals("Guidelines 4.3.1.1 b: the table states neither its amount nor its daily value", List.of("Calcium"),
				data.micronutrients().stream().map(NutritionFactsLine::label).toList());
		Assert.assertEquals(List.of("Potassium"), data.supplementalIngredients().stream().map(NutritionFactsLine::label).toList());
	}

	@Test
	public void testSupplementalIngredientIsNamedInBothOfficialLanguages() {

		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(List.of(markedAsSupplemental(nutListItem("CAFFN", "Caffein", 100d, null, CA_REGULATION_KEY))));

		NutritionFactsData data = builder.build(product, Locale.CANADA, CANADA_SUPPLEMENTED_FORMAT + "Bilingual",
				NutritionFactsOptions.forRegulation(CA_REGULATION_KEY).withBothOfficialLanguages());

		Assert.assertEquals("Caffeine / Caf\u00E9ine", data.supplementalIngredients().get(0).label());
	}

	@Test
	public void testStandardCanadianPanelIgnoresTheMarking() {

		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(List.of(markedAsSupplemental(nutListItem("K", "Potassium", 250d, 7d, CA_REGULATION_KEY)),
				markedAsSupplemental(nutListItem("CAFFN", "Caffein", 100d, null, CA_REGULATION_KEY))));

		NutritionFactsData data = builder.build(product, Locale.CANADA, CANADA_FORMAT, NutritionFactsOptions.forRegulation(CA_REGULATION_KEY));

		Assert.assertEquals("The standard table keeps its potassium line and declares no supplemental ingredient", List.of("Potassium"),
				data.micronutrients().stream().map(NutritionFactsLine::label).toList());
		Assert.assertFalse(data.hasSupplementalIngredients());
	}

	@Test
	public void testMarkedNutrientUnknownToTheRegulationIsDropped() {

		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(List.of(markedAsSupplemental(nutListItem("NOT_A_NUT_CODE", "Exotic", 12d, 3d, CA_REGULATION_KEY))));

		NutritionFactsData data = supplementedCanadianPanel(product);

		Assert.assertFalse("A regulated table declares nothing the regulation does not name", data.hasSupplementalIngredients());
		Assert.assertTrue(data.isEmpty());
	}

	@Test
	public void testTheUnitedStatesKeepSaturatedAndTransFatApart() {

		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(List.of(nutListItem("FASAT", "Saturated", 1d, 5d), nutListItem("FATRN", "Trans", 2d, 10d)));

		Assert.assertEquals("The FDA gives saturated fat its own percentage", "5%",
				lineOf(build(product), "Saturated Fat").dailyValuePercent());
	}

	@Test
	public void testCaloriesArePrintedWithoutTheirUnit() {

		NutritionFactsData data = build(standardProduct());

		Assert.assertEquals("A panel writes Calories 230, never 230kcal", "230", data.calories().value());
	}

	@Test
	public void testNutrientUnnamedByTheRegulationFallsBackOnItsCharactName() {

		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(List.of(nutListItemWithCharactName("NACL", "b7322239-9650-4983-b609", "Salt", 1d, 5d)));

		NutritionFactsData data = builder.build(product, Locale.US, VERTICAL_FORMAT,
				NutritionFactsOptions.forRegulation(US_REGULATION_KEY).withOptionalNutrients());

		Assert.assertEquals("A node identifier must never be printed on a label", "Salt", data.nutrients().get(0).label());
	}

	@Test
	public void testCanadianFiguresAreSpacedFromTheirUnitAndPercentSign() {

		NutritionFactsLine fat = buildBilingualCanadian(canadianProduct()).nutrients().get(0);

		Assert.assertEquals("Canada writes 8 g, the space being a no-break one", "8" + NBSP + "g", fat.value());
		Assert.assertEquals("and 10 %", "10" + NBSP + "%", fat.dailyValuePercent());
	}

	@Test
	public void testFrenchCanadianPanelWritesItsFiguresWithADecimalComma() {

		NutritionFactsData data = builder.build(supplementedWithVitaminD(), Locale.CANADA_FRENCH, CANADA_SUPPLEMENTED_FORMAT,
				NutritionFactsOptions.forRegulation(CA_REGULATION_KEY));

		Assert.assertEquals("Health Canada writes 0,6 µg in French", "0,6" + NBSP + "µg", data.supplementalIngredients().get(0).value());
	}

	@Test
	public void testEnglishCanadianPanelWritesItsFiguresWithADecimalPoint() {

		NutritionFactsData data = supplementedCanadianPanel(supplementedWithVitaminD());

		Assert.assertEquals("0.6" + NBSP + "µg", data.supplementalIngredients().get(0).value());
	}

	@Test
	public void testBilingualCanadianTableWritesItsFiguresTheWayOfItsFirstLanguage() {

		NutritionFactsData data = builder.build(supplementedWithVitaminD(), Locale.CANADA_FRENCH, CANADA_SUPPLEMENTED_FORMAT + "Bilingual",
				NutritionFactsOptions.forRegulation(CA_REGULATION_KEY).withBothOfficialLanguages());

		Assert.assertEquals("A figure stated once for both languages follows English, the first one", "0.6" + NBSP + "µg",
				data.supplementalIngredients().get(0).value());
	}

	@Test
	public void testFrenchCanadianServingWeightTakesADecimalComma() {

		ProductData product = canadianProduct();
		product.setServingSize(0.4d);
		product.setServingSizeUnit(ProductUnit.g);

		Assert.assertEquals("0,4" + NBSP + "g", builder.build(product, Locale.CANADA_FRENCH, CANADA_FORMAT,
				NutritionFactsOptions.forRegulation(CA_REGULATION_KEY)).serving().servingSize());
	}

	@Test
	public void testBilingualCanadianTableStatesOneServingWeight() {

		ProductData product = canadianProduct();
		product.setServingSize(27.5d);
		product.setServingSizeUnit(ProductUnit.g);

		NutritionFactsData data = buildBilingualCanadian(product);

		Assert.assertEquals("28" + NBSP + "g", data.serving().servingSize());
		Assert.assertFalse("The French line repeats the same weight, so it is not written twice", data.secondary().hasServingSize());
	}

	@Test
	public void testCanadianServingWeightIsSpacedFromItsUnit() {

		ProductData product = canadianProduct();
		product.setServingSize(56d);
		product.setServingSizeUnit(ProductUnit.g);

		Assert.assertEquals("56" + NBSP + "g", builder.build(product, Locale.CANADA, CANADA_FORMAT,
				NutritionFactsOptions.forRegulation(CA_REGULATION_KEY)).serving().servingSize());
	}

	@Test
	public void testBilingualCanadianPanelCarriesThePanelOfEachLanguage() {

		List<NutritionFactsData> panels = builder.build(canadianProduct(), Locale.CANADA, CANADA_LINEAR_BILINGUAL_FORMAT,
				NutritionFactsOptions.forRegulation(CA_REGULATION_KEY).withBothOfficialLanguages()).languagePanels();

		Assert.assertEquals("One panel per official language, English first", 2, panels.size());
		Assert.assertEquals("Fat", panels.get(0).nutrients().get(0).label());
		Assert.assertEquals("Lipides", panels.get(1).nutrients().get(0).label());
		Assert.assertFalse("Each of them is written in its language alone", panels.get(1).isBilingual());
		Assert.assertEquals("Valeur nutritive", panels.get(1).label(NutritionFactsLabelResolver.LABEL_TITLE));
	}

	@Test
	public void testBilingualTableCarriesNoPanelPerLanguage() {

		Assert.assertTrue("A table joins its languages line by line and needs no panel per language",
				buildBilingualCanadian(canadianProduct()).languagePanels().isEmpty());
	}

	@Test
	public void testUnilingualPanelCarriesNoPanelPerLanguage() {

		Assert.assertTrue(builder.build(canadianProduct(), Locale.CANADA, CANADA_LINEAR_FORMAT,
				NutritionFactsOptions.forRegulation(CA_REGULATION_KEY)).languagePanels().isEmpty());
	}

	@Test
	public void testServingSizeFallsBackOnTheQuantityWhenNoWordingIsGiven() {

		ProductData product = standardProduct();
		product.setServingSize(55d);
		product.setServingSizeUnit(ProductUnit.g);

		Assert.assertEquals("55g", builder.build(product, Locale.US, VERTICAL_FORMAT).serving().servingSize());
	}

	@Test
	public void testDecimalServingWeightIsPrintedInWholeGrams() {

		ProductData product = standardProduct();
		product.setServingSize(37.5d);
		product.setServingSizeUnit(ProductUnit.g);

		Assert.assertEquals("38g", builder.build(product, Locale.US, VERTICAL_FORMAT).serving().servingSize());
	}

	private NutListDataItem nutListItemWithCharactName(String nutCode, String nodeName, String charactName, Double value, Double gdaPerc) {
		NodeRef nutNodeRef = new NodeRef("workspace://SpacesStore/" + nutCode.toLowerCase());
		NutDataItem nut = new NutDataItem();
		nut.setNutCode(nutCode);
		nut.setName(nodeName);
		nut.setCharactName(new MLText(Locale.ENGLISH, charactName));
		nut.setNodeRef(nutNodeRef);
		Mockito.when(alfrescoRepository.findOne(nutNodeRef)).thenReturn(nut);

		NutListDataItem item = new NutListDataItem();
		item.setNut(nutNodeRef);
		item.setValue(value);
		item.setValuePerServing(value);
		item.setRoundedValue(roundedValue(value, gdaPerc, US_REGULATION_KEY));
		return item;
	}

	/** Gives the characteristic the unit the referential holds for it, "mg/100g". */
	private NutListDataItem withCharactUnit(NutListDataItem nutListItem, String nutUnit) {
		((NutDataItem) alfrescoRepository.findOne(nutListItem.getNut())).setNutUnit(nutUnit);
		return nutListItem;
	}

	/** Marks the line the way a formulator does, with the report kind of a supplemental ingredient. */
	private NutListDataItem markedAsSupplemental(NutListDataItem nutListItem) {
		NodeRef nodeRef = new NodeRef("workspace://SpacesStore/marked-" + nutListItem.getNut().getId());
		nutListItem.setNodeRef(nodeRef);
		Mockito.when(mlNodeService.exists(nodeRef)).thenReturn(true);
		Mockito.when(mlNodeService.getProperty(nodeRef, ReportModel.PROP_REPORT_KINDS))
				.thenReturn((java.io.Serializable) List.of(PlmRepoConsts.REPORT_KIND_SUPPLEMENTAL_INGREDIENT));
		return nutListItem;
	}

	private NutritionFactsData build(ProductData product) {
		return builder.build(product, Locale.US, VERTICAL_FORMAT);
	}

	private NutritionFactsData supplementedCanadianPanel(ProductData product) {
		return builder.build(product, Locale.CANADA, CANADA_SUPPLEMENTED_FORMAT, NutritionFactsOptions.forRegulation(CA_REGULATION_KEY));
	}

	private NutritionFactsData buildBilingualCanadian(ProductData product) {
		return builder.build(product, Locale.CANADA, CANADA_FORMAT,
				NutritionFactsOptions.forRegulation(CA_REGULATION_KEY).withBothOfficialLanguages());
	}

	private ProductData supplementedWithVitaminD() {
		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(List.of(markedAsSupplemental(withCharactUnit(nutListItem("VITD-", "Vitamin D", 0.6d, 4d, CA_REGULATION_KEY), "µg/100g"))));
		return product;
	}

	private ProductData canadianProduct() {
		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);
		product.setNutList(List.of(nutListItem("FAT", "Fat, total", 8d, 10d, CA_REGULATION_KEY)));
		return product;
	}

	private ProductData standardProduct() {
		ProductData product = new ProductData();
		product.setNodeRef(PRODUCT_NODE_REF);

		List<NutListDataItem> nutList = new ArrayList<>();
		nutList.add(nutListItem("VITD-", "Vitamin D", 2d, 10d));
		nutList.add(nutListItem("SUGAD", "Added sugars", 10d, 20d));
		nutList.add(nutListItem("FAT", "Fat, total", 8d, 10d));
		nutList.add(nutListItem("US_ENER-E14", "Energy", 230d, 12d));
		nutList.add(nutListItem("CHOL-", "Cholesterol", 0d, 0d));
		nutList.add(nutListItem("FASAT", "Fatty acids, saturated", 1d, 5d));
		product.setNutList(nutList);

		return product;
	}

	private NutListDataItem nutListItem(String nutCode, String charactName, Double value, Double gdaPerc) {
		return nutListItem(nutCode, charactName, value, gdaPerc, US_REGULATION_KEY);
	}

	private NutListDataItem nutListItem(String nutCode, String charactName, Double value, Double gdaPerc, String regulationKey) {

		NodeRef nutNodeRef = new NodeRef("workspace://SpacesStore/" + nutCode.replace("_", "").replace("-", ""));

		NutDataItem nut = new NutDataItem();
		nut.setNutCode(nutCode);
		nut.setName(charactName);
		nut.setNodeRef(nutNodeRef);
		Mockito.when(alfrescoRepository.findOne(nutNodeRef)).thenReturn(nut);

		NutListDataItem nutListItem = new NutListDataItem();
		nutListItem.setNut(nutNodeRef);
		nutListItem.setValue(value);
		nutListItem.setValuePerServing(value);
		nutListItem.setRoundedValue(roundedValue(value, gdaPerc, regulationKey));
		return nutListItem;
	}

	/**
	 * The rounded values the formulation leaves on a line. A nutrient the regulation gives no daily
	 * value carries no percentage at all, which is how the formulation writes it: a null entry would
	 * be a value the reader of that JSON never sees.
	 */
	private String roundedValue(Double value, Double gdaPerc, String regulationKey) {
		String percent = gdaPerc != null ? "{\"" + regulationKey + "\":" + gdaPerc + "}" : "{}";
		return "{\"v\":{\"" + regulationKey + "\":" + value + "},\"vps\":{\"" + regulationKey + "\":" + value + "},\"gda\":" + percent + "}";
	}

	private void mockMlProperty(org.alfresco.service.namespace.QName property, String value) {
		MLText mlText = new MLText();
		mlText.addValue(Locale.US, value);
		Mockito.when(mlNodeService.getProperty(PRODUCT_NODE_REF, property)).thenReturn(mlText);
	}

	private NutritionFactsLine lineOf(NutritionFactsData data, String label) {
		List<NutritionFactsLine> lines = new ArrayList<>(data.nutrients());
		lines.addAll(data.micronutrients());
		for (NutritionFactsLine line : lines) {
			if (label.equals(line.label())) {
				return line;
			}
		}
		throw new AssertionError("No line labelled " + label);
	}

}
