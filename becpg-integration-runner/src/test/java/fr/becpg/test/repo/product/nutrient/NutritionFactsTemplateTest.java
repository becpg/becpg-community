package fr.becpg.test.repo.product.nutrient;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import fr.becpg.repo.product.formulation.nutrient.facts.NutritionFactsData;
import fr.becpg.repo.product.formulation.nutrient.facts.NutritionFactsLine;
import fr.becpg.repo.product.formulation.nutrient.facts.NutritionFactsServing;
import fr.becpg.repo.product.formulation.nutrient.facts.NutritionFactsTranslation;
import freemarker.cache.ClassTemplateLoader;
import freemarker.template.Configuration;
import freemarker.template.TemplateExceptionHandler;

/**
 * Checks the SVG a nutrition facts template produces: it has to be well formed XML, free of the
 * constructs Batik refuses, and drawn with the rules and the indentation the regulation states.
 * Batik is what BIRT hands the panel to, so anything it cannot parse never reaches a PDF.
 */
public class NutritionFactsTemplateTest {

	private static final String VERTICAL_TEMPLATE = "nutritionFacts-vertical.ftlx";

	private static final String CANADA_TEMPLATE = "nutritionFacts-canada.ftlx";

	private static final String CANADA_LINEAR_TEMPLATE = "nutritionFacts-canadaLinear.ftlx";

	private static final String CANADA_HORIZONTAL_TEMPLATE = "nutritionFacts-canadaHorizontal.ftlx";

	private static final String CANADA_SUPPLEMENTED_TEMPLATE = "nutritionFacts-canadaSupplemented.ftlx";

	private static final String CANADIAN_FOOTNOTE = "* 5 % ou moins c'est peu, 15 % ou plus c'est beaucoup";

	private static final String ENGLISH_CANADIAN_FOOTNOTE = "* 5% or less is a little, 15% or more is a lot";

	private static final String MODEL_KEY = "nf_data";

	private static final String FOOTNOTE = "* The % Daily Value (DV) tells you how much a nutrient in a serving of food contributes to a daily "
			+ "diet. 2,000 calories a day is used for general nutrition advice.";

	private static final String BOLD = "bold";

	private static final String ARIAL = "Arial";

	private static final double HAIRLINE = 0.25d;

	/** Width of the standard vertical panel, shared with the side by side one (#36056). */
	private static final double PANEL_WIDTH = 160d;

	/** Width of a Canadian panel, which holds "% valeur quotidienne*" beside 10 point calories. */
	private static final String CANADA_PANEL_WIDTH = "162pt";

	/** Minimum width of a bilingual Canadian panel, which already holds its daily value header. */
	private static final String CANADA_BILINGUAL_PANEL_WIDTH = "180pt";

	/** Rules of the Canadian standard table, figure 1.1 of the directory of formats. */
	private static final double CA_HAIRLINE = 0.5d;

	private static final double CA_RULE_THICK = 2.5d;

	/** Thick rules of the Canadian horizontal format, figure 4.1. */
	private static final double CA_HORIZONTAL_RULE_THICK = 2d;

	/** Width of the left band of the Canadian horizontal format before it was fitted to its longest line. */
	private static final double CA_HORIZONTAL_FIXED_BAND = 140d;

	/** Leadings of the Canadian directory of formats, from one baseline to the next. */
	private static final double CA_ROW_LEAD = 9d;

	private static final double CA_HAIRLINE_LEAD = 12d;

	private static final double CA_THICK_LEAD = 14.5d;

	/** Asterisk calling a Canadian footnote: 9 point regular, its baseline lowered by 2 points. */
	private static final String ASTERISK_SIZE = "9";

	private static final String ASTERISK_DROP = "2";

	/** Advance width of an Arial Bold figure, as a ratio of its size. */
	private static final double DIGIT_HEAVY_RATIO = 0.556d;

	/** Ratios of the Arial cap height and descender to the font size. */
	private static final double ASCENT_RATIO = 0.716d;

	private static final double DESCENT_RATIO = 0.21d;

	private static final double TOLERANCE = 0.001d;

	/** Weight of the rule closing the opening block of a Canadian panel, lighter than its parts. */
	private static final double RULE_LIGHT = 1d;

	/** Reference a supplemented food facts table prints on the amounts its closing note covers. */
	private static final String SUPPLEMENT_MARK = "\u2020";

	private static final double INDENT = 5.5d;

	private static final double PAD = 4d;

	private static final String NBSP = "\u00A0";

	private static final String TABULAR_TEMPLATE = "nutritionFacts-tabular.ftlx";

	private static final String SIMPLIFIED_TEMPLATE = "nutritionFacts-simplified.ftlx";

	/** A serving size that only fits beside "Serving size" on a 160 pt vertical panel once set smaller. */
	private static final String LONG_SERVING_SIZE = "1 cup prepared (240g)";

	/** A serving size too long to stand beside "Serving size" even at 8 points, the client's example (#36056). */
	private static final String OVERLONG_SERVING_SIZE = "1 molten chocolate lava cake (113g)";

	private static final double SERVING_SIZE = 10d;

	private static final double SERVING_MIN_SIZE = 8d;

	/** Medium rule closing the nutrients, and the air a footnote keeps under it. */
	private static final double RULE_MEDIUM = 3d;

	private static final double FOOTNOTE_LEAD = 3d;

	private static final double CAPTION_SIZE = 6d;

	private static final String DUAL_COLUMN_TEMPLATE = "nutritionFacts-dualColumn.ftlx";

	private static final String LINEAR_TEMPLATE = "nutritionFacts-linear.ftlx";

	private static final String LINEAR_SMALL_TEMPLATE = "nutritionFacts-linearSmall.ftlx";

	/** Width of a tabular panel, and of the column its footnote stands in on the right. */
	private static final double TABULAR_WIDTH = 528d;

	private static final double TABULAR_FOOT_WIDTH = 72d;

	/** Width the left band of a tabular panel had before it was fitted to its longest line, its upper bound. */
	private static final double TABULAR_LEFT_MAX_WIDTH = 148d;

	/** Air between the rule closing the nutrients of a tabular panel and its vitamin line. */
	private static final double TABULAR_MICRO_GAP = 3d;

	private static final String LINEAR_SMALL_WIDTH = "504pt";

	private static final String TABULAR_SMALL_TEMPLATE = "nutritionFacts-tabularSmall.ftlx";

	/** Smallest type 21 CFR 101.9(j)(13)(ii)(A)(1) allows the value of the calories to be set in. */
	private static final double SMALL_TABULAR_CALORIES_MIN_SIZE = 14d;

	private static final double NUTRIENT_SIZE = 8d;

	private static final double DUAL_COLUMN_LABEL_WIDTH = 84d;

	private static final double PANEL_DUAL_COLUMN_WIDTH = 216d;

	private static final String ITALIC_TRANS = "<tspan font-style=\"italic\">Trans</tspan>";

	private Configuration configuration;

	@Before
	public void setUp() {
		configuration = new Configuration(Configuration.VERSION_2_3_30);
		configuration.setTemplateLoader(new ClassTemplateLoader(NutritionFactsTemplateTest.class, "/beCPG/templates"));
		configuration.setDefaultEncoding(StandardCharsets.UTF_8.name());
		configuration.setNumberFormat("computer");
		configuration.setRecognizeStandardFileExtensions(true);
		configuration.setTemplateExceptionHandler(TemplateExceptionHandler.RETHROW_HANDLER);
		configuration.setLogTemplateExceptions(false);
		configuration.setLocalizedLookup(true);
	}

	@Test
	public void testPanelIsWellFormedSvg() throws Exception {
		Element svg = render().getDocumentElement();

		Assert.assertEquals("svg", svg.getTagName());
		Assert.assertEquals("http://www.w3.org/2000/svg", svg.getAttribute("xmlns"));
		Assert.assertEquals("160pt", svg.getAttribute("width"));
		Assert.assertTrue("The panel must declare its height", svg.getAttribute("height").endsWith("pt"));
	}

	@Test
	public void testPanelIsSetInArialOnly() throws Exception {
		String svg = renderToString(CANADA_TEMPLATE, canadianPanel());

		Assert.assertTrue("The panel is set in Arial", parse(svg).getDocumentElement().getAttribute("font-family").startsWith(ARIAL));
		Assert.assertFalse("No text switches to another face", svg.contains("<text font-family") || svg.contains(" font-family=\"'"));
		Assert.assertFalse("Emphasis is the bold weight, never a black face", svg.contains("font-weight=\"900\""));
	}

	@Test
	public void testPanelAvoidsWhatBatikCannotRender() throws Exception {
		String svg = renderToString();

		Assert.assertFalse("A DOCTYPE makes Batik fetch a DTD over the network", svg.contains("<!DOCTYPE"));
		Assert.assertFalse("foreignObject is not rendered by the PDF path of Batik", svg.contains("foreignObject"));
		Assert.assertFalse("An external reference cannot be resolved by the report server", svg.contains("xlink:href"));
	}

	@Test
	public void testRulesAreDrawnAsRectanglesOfTheRequiredThickness() throws Exception {
		List<Element> rects = elements(render(), "rect");

		Assert.assertEquals("One hairline above each of the 10 nutrients, 3 between the 4 vitamins, one under the title", 14,
				countByHeight(rects, HAIRLINE));
		Assert.assertEquals("A thick rule under the serving block and another above the vitamins", 2, countByHeight(rects, 7d));
		Assert.assertEquals("A medium rule under the calories and another above the footnote", 2, countByHeight(rects, 3d));
	}

	@Test
	public void testNutrientLinesAreIndentedByTheirDepth() throws Exception {
		Document panel = render();

		Assert.assertEquals(PAD, textStart(panel, "Total Fat"), 0.01d);
		Assert.assertEquals(PAD + INDENT, textStart(panel, "Saturated Fat"), 0.01d);
		Assert.assertEquals(PAD + 2 * INDENT, textStart(panel, "Added Sugars"), 0.01d);
	}

	@Test
	public void testDailyValuesArePinnedToTheRightMargin() throws Exception {
		Element percent = findText(render(), "10%");

		Assert.assertEquals("end", percent.getAttribute("text-anchor"));
		Assert.assertEquals(PANEL_WIDTH - PAD, Double.parseDouble(percent.getAttribute("x")), 0.01d);
	}

	@Test
	public void testTitleIsCondensedToTheExactPanelWidth() throws Exception {
		Element title = findText(render(), "Nutrition Facts");

		Assert.assertEquals("spacingAndGlyphs", title.getAttribute("lengthAdjust"));
		Assert.assertEquals(PANEL_WIDTH - 2 * PAD, Double.parseDouble(title.getAttribute("textLength")), 0.01d);
	}

	@Test
	public void testLabelsAreEscapedSoThatTheSvgStaysParsable() throws Exception {
		NutritionFactsData data = panelData(line("FAT", "Fat & <oil>", "8g", "10%", 1, true));

		Assert.assertTrue("An ampersand must be escaped, SVG being strict XML", renderToString(data).contains("Fat &amp; &lt;oil&gt;"));
		Assert.assertNotNull("The panel must still parse", parse(renderToString(data)));
	}

	@Test
	public void testFootnoteIsWrappedInsideThePanel() throws Exception {
		List<Element> texts = elements(render(), "text");

		int footnoteLines = 0;
		double widest = 0;
		for (Element text : texts) {
			if (isFootnoteLine(text)) {
				footnoteLines++;
				widest = Math.max(widest, estimatedWidth(text));
			}
		}
		Assert.assertEquals("The disclaimer of the FDA takes three lines at the width of a vertical panel", 3, footnoteLines);
		Assert.assertTrue("No footnote line may run past the margin", widest <= PANEL_WIDTH - 2 * PAD);
	}

	@Test
	public void testEveryShippedFormatRendersAWellFormedPanel() throws Exception {
		for (String format : List.of("vertical", "sideBySide", "tabular", "tabularSmall", "linear", "linearSmall", "simplified", "dualColumn")) {
			String svg = renderToString("nutritionFacts-" + format + ".ftlx", standardPanel());

			Assert.assertEquals(format + " must be a svg", "svg", parse(svg).getDocumentElement().getTagName());
			Assert.assertFalse(format + " must not carry a DOCTYPE", svg.contains("<!DOCTYPE"));
			Assert.assertFalse(format + " must not use foreignObject", svg.contains("foreignObject"));
		}
	}

	@Test
	public void testEveryCanadianFormatRendersAWellFormedPanel() throws Exception {
		for (String format : List.of("canada", "canadaLinear", "canadaHorizontal", "canadaSupplemented")) {
			for (NutritionFactsData data : List.of(canadianPanel(), bilingualCanadianPanel())) {
				String svg = renderToString("nutritionFacts-" + format + ".ftlx", data);

				Assert.assertEquals(format + " must be a svg", "svg", parse(svg).getDocumentElement().getTagName());
				Assert.assertFalse(format + " must not carry a DOCTYPE", svg.contains("<!DOCTYPE"));
			}
		}
	}

	@Test
	public void testLinearFormatUsesTheRegulatedAbbreviations() throws Exception {
		NutritionFactsData data = panelData(new NutritionFactsLine("FASAT", "Saturated Fat", "Sat. Fat", "Saturated Fat", "Sat. Fat", "1g", null,
				"5%", null, 2, false, true, false, false, false));

		Assert.assertTrue("The linear format names nutrients by their abbreviation",
				sentence(renderToString(LINEAR_TEMPLATE, data)).contains("Sat. Fat 1g (5% DV)"));
	}

	@Test
	public void testLinearFormatKeepsTheSpaceBetweenTwoEmphasisedWords() throws Exception {
		Document panel = parse(renderToString("nutritionFacts-linearSmall.ftlx", standardPanel()));

		Assert.assertTrue("The whole declaration is one paragraph, heading included",
				findText(panel, "Nutrition Facts").getTextContent().startsWith("Nutrition Facts 8 servings per container,"));
	}

	@Test
	public void testSmallLinearFormatIsDrawnAcrossThePackage() throws Exception {
		Element svg = parse(renderToString(LINEAR_SMALL_TEMPLATE, standardPanel())).getDocumentElement();

		Assert.assertEquals("The small linear format states its declaration in a sentence, which needs width", LINEAR_SMALL_WIDTH,
				svg.getAttribute("width"));
	}

	@Test
	public void testLinearFormatIsAsWideAsItsHeading() throws Exception {
		Document panel = parse(renderToString(LINEAR_TEMPLATE, usLinearPanel()));
		double width = Double.parseDouble(panel.getDocumentElement().getAttribute("width").replace("pt", ""));

		Assert.assertTrue("The sentence wraps under its heading instead of running on past the serving size, " + width, width < 504d);
		Assert.assertTrue("The panel still holds its heading, " + width, width >= 216d);
	}

	@Test
	public void testSideBySideFormatHasTheWidthOfTheVerticalPanel() throws Exception {
		Element sideBySide = parse(renderToString("nutritionFacts-sideBySide.ftlx", standardPanel())).getDocumentElement();
		Element vertical = parse(renderToString(VERTICAL_TEMPLATE, standardPanel())).getDocumentElement();

		Assert.assertEquals("Both vertical formats line up on a range of products", vertical.getAttribute("width"), sideBySide.getAttribute("width"));
		Assert.assertEquals("160pt", sideBySide.getAttribute("width"));
	}

	@Test
	public void testServingSizeOfAFewWordsStaysBesideItsWordingOnAVerticalPanel() throws Exception {
		Document panel = parse(renderToString(VERTICAL_TEMPLATE, withServingSize(standardPanel(), "1 croissant (85g)")));

		Assert.assertEquals("The serving size shares the line of its wording", y(findText(panel, "Serving size")),
				y(findText(panel, "1 croissant (85g)")), TOLERANCE);
	}

	@Test
	public void testDailyValueOfAMicronutrientIsNotEmphasised() throws Exception {
		Document panel = render();

		Assert.assertEquals("The percentage of a mandatory nutrient is set in bold", BOLD, findText(panel, "10%").getAttribute("font-weight"));
		Assert.assertEquals("The percentage of a vitamin stays in the regular weight", "", findText(panel, "45%").getAttribute("font-weight"));
	}

	@Test
	public void testTabularFormatIsDrawnWider() throws Exception {
		Element svg = parse(renderToString("nutritionFacts-tabular.ftlx", standardPanel())).getDocumentElement();

		Assert.assertEquals("A tabular panel runs across the width", "528pt", svg.getAttribute("width"));

		String markup = renderToString("nutritionFacts-tabular.ftlx", standardPanel());
		Assert.assertTrue("Its title is stacked on two lines in the left band", markup.contains(">Nutrition<") && markup.contains(">Facts<"));
		Assert.assertTrue("Each column carries the Amount/serving header", markup.contains("Amount/serving"));
	}

	@Test
	public void testTabularFormatDrawsNoVerticalRule() throws Exception {
		List<Element> rects = elements(parse(renderToString("nutritionFacts-tabular.ftlx", standardPanel())), "rect");

		for (Element rect : rects) {
			Assert.assertNotEquals("The bands and the columns are told apart by the air between them, never by a vertical rule", HAIRLINE,
					Double.parseDouble(rect.getAttribute("width")), 0.001d);
		}
	}

	@Test
	public void testTabularLeftBandIsFittedToItsLongestLine() throws Exception {
		double leftBand = tabularLeftBand(elements(parse(renderToString(TABULAR_TEMPLATE, standardPanel())), "rect"));

		Assert.assertTrue("No air is left between the left band and the columns, " + leftBand, leftBand < TABULAR_LEFT_MAX_WIDTH);
	}

	@Test
	public void testTabularMicronutrientsShareOneLineWhenTheyFit() throws Exception {
		Document panel = parse(renderToString(TABULAR_TEMPLATE, standardPanel()));

		Assert.assertTrue("Potassium stays on the line of the other vitamins and minerals",
				findText(panel, "Vitamin" + NBSP + "D").getTextContent().contains("Potassium" + NBSP + "235mg" + NBSP + "6%"));
	}

	@Test
	public void testTabularMicronutrientsStandClearOfTheRuleAboveThem() throws Exception {
		Document panel = parse(renderToString(TABULAR_TEMPLATE, standardPanel()));
		Element micronutrients = findText(panel, "Vitamin" + NBSP + "D");
		double ruleBottom = 0;
		for (Element rect : elements(panel, "rect")) {
			double top = Double.parseDouble(rect.getAttribute("y"));
			double height = Double.parseDouble(rect.getAttribute("height"));
			if ((top < y(micronutrients)) && (Math.abs(height - 3d) < TOLERANCE)) {
				ruleBottom = Math.max(ruleBottom, top + height);
			}
		}
		double textTop = y(micronutrients) - NUTRIENT_SIZE * ASCENT_RATIO;

		Assert.assertTrue("The vitamin line is set down from the rule closing the nutrients", textTop - ruleBottom >= TABULAR_MICRO_GAP - TOLERANCE);
	}

	@Test
	public void testTabularRulesAreBrokenBetweenTheTwoColumns() throws Exception {
		List<Element> rects = elements(parse(renderToString("nutritionFacts-tabular.ftlx", standardPanel())), "rect");
		double columnWidth = tabularColumnWidth(rects);

		double hairlines = 0;
		for (Element rect : rects) {
			if ((Math.abs(Double.parseDouble(rect.getAttribute("height")) - HAIRLINE) < 0.001d)
					&& (Double.parseDouble(rect.getAttribute("width")) > columnWidth)) {
				hairlines++;
			}
		}
		Assert.assertEquals("No hairline runs from one column into the other", 0, hairlines, 0d);
	}

	@Test
	public void testTabularServingSizeStandsUnderItsWording() throws Exception {
		Document panel = parse(renderToString(TABULAR_TEMPLATE, standardPanel()));

		Assert.assertEquals("The wording stands alone on its line", "Serving size", findText(panel, "Serving size").getTextContent());
		Assert.assertTrue("and the serving size goes on the next one", y(findText(panel, "2/3 cup (55g)")) > y(findText(panel, "Serving size")));
	}

	@Test
	public void testTabularCaloriesValueIsCentredAgainstItsTwoLines() throws Exception {
		Document panel = parse(renderToString(TABULAR_TEMPLATE, standardPanel()));

		double calories = y(findText(panel, "Calories"));
		double perServing = y(findText(panel, "Per serving"));
		double value = y(findText(panel, "230"));
		Assert.assertTrue("The value sits between the baselines of Calories and Per serving", (value > calories) && (value < perServing));
	}

	@Test
	public void testTabularRuleAboveANestedLineStartsAtItsIndentation() throws Exception {
		List<Element> rects = elements(parse(renderToString(TABULAR_TEMPLATE, standardPanel())), "rect");

		double leftBand = tabularLeftBand(rects);
		double nestedStart = leftBand + tabularColumnWidth(rects) + 4d + 2 * INDENT;
		boolean found = false;
		for (Element rect : rects) {
			found |= Math.abs(Double.parseDouble(rect.getAttribute("x")) - nestedStart) < 0.001d;
		}
		Assert.assertTrue("The rule above Added Sugars starts where that line starts", found);
	}

	@Test
	public void testTabularMicronutrientDeclarationIsNeverSplit() throws Exception {
		String svg = renderToString(TABULAR_TEMPLATE, standardPanel());

		Assert.assertTrue("A declaration of the vitamin line wraps as a whole", svg.contains("Potassium" + NBSP + "235mg" + NBSP + "6%"));
	}

	@Test
	public void testDualColumnLeavesOutAPercentageTheServingColumnLeavesOut() throws Exception {
		String svg = renderToString(DUAL_COLUMN_TEMPLATE, panelData(line("PRO-", "Protein", "3g", null, 1, true, false, false, "55g", "110%")));

		Assert.assertFalse("Protein declares no daily value per serving, so none per container either", svg.contains("110%"));
	}

	@Test
	public void testDualColumnAmountStartsJustAfterItsRule() throws Exception {
		Element amount = findText(parse(renderToString(DUAL_COLUMN_TEMPLATE, standardPanel())), "8g");

		Assert.assertEquals("An amount is set against the rule opening its column, air kept after the rule",
				DUAL_COLUMN_LABEL_WIDTH + 4d, Double.parseDouble(amount.getAttribute("x")), 0.001d);
		Assert.assertEquals("and reads from there", "", amount.getAttribute("text-anchor"));
	}

	@Test
	public void testDualColumnFootnoteHoldsOnThreeLines() throws Exception {
		Document panel = parse(renderToString(DUAL_COLUMN_TEMPLATE, standardPanel()));

		int footnoteLines = 0;
		for (Element text : elements(panel, "text")) {
			footnoteLines += Double.parseDouble(text.getAttribute("font-size")) == 6d && y(text) > y(findText(panel, "Potassium")) ? 1 : 0;
		}
		Assert.assertEquals("The disclaimer takes three lines", 3, footnoteLines);
	}

	@Test
	public void testLinearFormatOpensOnTheServingsAsTheFdaWordsThem() throws Exception {
		String sentence = sentence(renderToString(LINEAR_SMALL_TEMPLATE, usLinearPanel()));

		Assert.assertTrue("Servings then serving size, both followed by a colon",
				sentence.startsWith("Nutrition Facts Servings: 8, Serv. size: 2/3 cup (55g), Amount per serving: Calories 230,"));
	}

	@Test
	public void testLinearFormatStatesTheCaloriesAndTheFatInOneSentence() throws Exception {
		Element calories = findText(parse(renderToString(LINEAR_TEMPLATE, usLinearPanel())), "Amount per serving");

		Assert.assertTrue("Total Fat follows the calories on the same line", calories.getTextContent().contains("Calories 230, Total" + NBSP + "Fat 8g"));
	}

	@Test
	public void testLinearFormatEmphasisesOnlyTheNutrientsTheColumnsEmphasise() throws Exception {
		String svg = renderToString(LINEAR_TEMPLATE, usLinearPanel());

		Assert.assertTrue("Total Fat is set in bold", svg.contains(">Total" + NBSP + "Fat</tspan>"));
		Assert.assertFalse("Saturated Fat stays in the regular weight", svg.contains("Saturated" + NBSP + "Fat</tspan>"));
		Assert.assertFalse("and so does a vitamin", svg.contains("Vitamin" + NBSP + "D</tspan>"));
	}

	@Test
	public void testLinearFormatStatesAddedSugarsInsideTotalSugars() throws Exception {
		String sentence = sentence(renderToString(LINEAR_TEMPLATE, usLinearPanel()));

		Assert.assertTrue("Added sugars are stated in the parenthesis of total sugars",
				sentence.contains("Total Sugars 12g (Incl. 10g Added Sugars, 20% DV),"));
	}

	@Test
	public void testLinearFormatStatesAVitaminByItsPercentageAlone() throws Exception {
		String sentence = sentence(renderToString(LINEAR_TEMPLATE, usLinearPanel()));

		Assert.assertTrue("A vitamin is stated without its amount", sentence.contains("Vitamin D (10% DV), Calcium (20% DV)"));
		Assert.assertFalse("whatever its amount", sentence.contains("2mcg"));
	}

	@Test
	public void testLinearFormatLeavesOutTheFootnote() throws Exception {
		for (String template : List.of(LINEAR_TEMPLATE, LINEAR_SMALL_TEMPLATE)) {
			Assert.assertFalse(template + " states no daily value footnote", renderToString(template, usLinearPanel()).contains("tells you how much"));
		}
	}

	@Test
	public void testLinearFormatNeverBreaksADeclaration() throws Exception {
		for (String template : List.of(LINEAR_TEMPLATE, LINEAR_SMALL_TEMPLATE)) {
			for (Element text : elements(parse(renderToString(template, usLinearPanel())), "text")) {
				String content = text.getTextContent().trim();
				Assert.assertFalse(template + " starts a line with the figures of a nutrient: " + content,
						content.isEmpty() || Character.isDigit(content.charAt(0)) || content.startsWith("(") || content.startsWith("Incl."));
			}
		}
	}

	@Test
	public void testLinearFormatNeverBreaksANutrientName() throws Exception {
		for (Element text : elements(parse(renderToString(LINEAR_SMALL_TEMPLATE, usLinearPanel())), "text")) {
			String content = text.getTextContent().trim();
			Assert.assertFalse("No line starts with the second word of a name: " + content, content.startsWith("Carb.") || content.startsWith("Fat "));
		}
		Assert.assertTrue("The words of a name are joined by a no-break space", renderToString(LINEAR_TEMPLATE, usLinearPanel()).contains("Total" + NBSP + "Carb."));
	}

	@Test
	public void testTransIsSetInItalicsInEveryUsFormat() throws Exception {
		for (String format : List.of("vertical", "sideBySide", "simplified", "tabular", "dualColumn")) {
			Assert.assertTrue(format + " sets Trans in italics", renderToString("nutritionFacts-" + format + ".ftlx", standardPanel()).contains(ITALIC_TRANS + " Fat"));
		}
		for (String template : List.of(LINEAR_TEMPLATE, LINEAR_SMALL_TEMPLATE)) {
			Assert.assertTrue(template + " sets Trans in italics", renderToString(template, standardPanel()).contains(ITALIC_TRANS + NBSP + "Fat"));
		}
	}

	@Test
	public void testItalicsApplyToTheWholeWordOnly() throws Exception {
		String svg = renderToString(VERTICAL_TEMPLATE, panelData(line("TRANSG", "Transglutaminase", "1g", null, 1, false)));

		Assert.assertFalse("A word merely starting with Trans stays upright", svg.contains(ITALIC_TRANS));
	}

	@Test
	public void testCanadianPanelsSetNoWordInItalics() throws Exception {
		for (String template : List.of(CANADA_TEMPLATE, CANADA_LINEAR_TEMPLATE, CANADA_HORIZONTAL_TEMPLATE)) {
			Assert.assertFalse(template + " declares no italic word", renderToString(template, bilingualCanadianPanel()).contains("font-style"));
		}
	}

	@Test
	public void testDualColumnFormatCarriesBothColumnsOfFigures() throws Exception {
		String svg = renderToString("nutritionFacts-dualColumn.ftlx", standardPanel());

		Assert.assertEquals("Four columns of figures need a wider panel, 3 inches", "216pt", parse(svg).getDocumentElement().getAttribute("width"));
		Assert.assertTrue("The per container header must be drawn", svg.contains("Per container"));
	}

	@Test
	public void testSimplifiedFormatClosesOnItsStatement() throws Exception {
		Assert.assertTrue("A simplified panel states what it does not list",
				renderToString("nutritionFacts-simplified.ftlx", standardPanel()).contains("Not a significant source"));
	}

	@Test
	public void testServingSizeStandsBesideItsWordingWhenItFits() throws Exception {
		Document panel = parse(renderToString(SIMPLIFIED_TEMPLATE, standardPanel()));

		Assert.assertEquals(y(findText(panel, "Serving size")), y(findText(panel, "2/3 cup (55g)")), 0.001d);
	}

	@Test
	public void testServingSizeFittingBesideItsWordingKeepsItsSize() throws Exception {
		Element serving = findText(parse(renderToString(VERTICAL_TEMPLATE, standardPanel())), "2/3 cup (55g)");

		Assert.assertEquals("A serving that fits is set at the size of its wording", SERVING_SIZE, fontSize(serving), TOLERANCE);
	}

	@Test
	public void testServingSizeTooLongForItsLineIsSetSmallerBesideItsWording() throws Exception {
		for (String template : List.of(VERTICAL_TEMPLATE, "nutritionFacts-sideBySide.ftlx")) {
			Document panel = parse(renderToString(template, withServingSize(standardPanel(), LONG_SERVING_SIZE)));
			Element serving = findText(panel, LONG_SERVING_SIZE);

			Assert.assertEquals(template + " keeps the serving on the line of its wording", y(findText(panel, "Serving size")), y(serving), TOLERANCE);
			Assert.assertTrue(template + " sets it smaller, never under 8 points",
					(fontSize(serving) < SERVING_SIZE) && (fontSize(serving) >= SERVING_MIN_SIZE));
			Assert.assertEquals("end", serving.getAttribute("text-anchor"));
		}
	}

	@Test
	public void testServingSizeTooLongEvenAtEightPointsIsBrokenAgainstTheRightMargin() throws Exception {
		Document panel = parse(renderToString(VERTICAL_TEMPLATE, withServingSize(standardPanel(), OVERLONG_SERVING_SIZE)));
		Element first = findText(panel, "1 molten chocolate");
		Element second = findText(panel, "lava cake (113g)");

		Assert.assertEquals("The words that fit stay beside the wording", "1 molten chocolate", first.getTextContent());
		Assert.assertEquals(y(findText(panel, "Serving size")), y(first), TOLERANCE);
		Assert.assertTrue("and the rest goes on the next line", y(second) > y(first));
		for (Element part : List.of(first, second)) {
			Assert.assertEquals("Both lines are set at 8 points", SERVING_MIN_SIZE, fontSize(part), TOLERANCE);
			Assert.assertEquals("against the right margin", "end", part.getAttribute("text-anchor"));
		}
	}

	@Test
	public void testFootnoteKeepsAirUnderTheRuleAboveIt() throws Exception {
		for (String template : List.of(VERTICAL_TEMPLATE, "nutritionFacts-sideBySide.ftlx", DUAL_COLUMN_TEMPLATE)) {
			Document panel = parse(renderToString(template, standardPanel()));
			Element footNote = findText(panel, "* The % Daily Value");
			double ruleTop = lowestRuleTop(elements(panel, "rect"), RULE_MEDIUM);

			Assert.assertEquals(template + " leaves air between the rule and the footnote",
					ruleTop + RULE_MEDIUM + FOOTNOTE_LEAD + fontSize(footNote) * ASCENT_RATIO, y(footNote), TOLERANCE);
		}
	}

	@Test
	public void testDualColumnHeadersEndWithTheFiguresOfTheirColumn() throws Exception {
		Document panel = parse(renderToString(DUAL_COLUMN_TEMPLATE, standardPanel()));
		Element perServing = findText(panel, "Per serving");
		Element perContainer = findText(panel, "Per container");

		Assert.assertEquals("end", perServing.getAttribute("text-anchor"));
		Assert.assertEquals("end", perContainer.getAttribute("text-anchor"));
		Assert.assertEquals("Per serving ends where the percentages of its column end", textStart(panel, "10%"), textStart(panel, "Per serving"), TOLERANCE);
		Assert.assertEquals("Per container ends on the right margin of its column", PANEL_DUAL_COLUMN_WIDTH - PAD - 4d, textStart(panel, "Per container"),
				TOLERANCE);
	}

	@Test
	public void testDualColumnAbbreviatesTheTotalCarbohydrateOnly() throws Exception {
		Document panel = parse(renderToString(DUAL_COLUMN_TEMPLATE, usSmallTabularPanel()));

		Assert.assertEquals("Total Carb.", findText(panel, "Total Carb").getTextContent());
		Assert.assertEquals("The other nutrients keep their full name", "Saturated Fat", findText(panel, "Saturated").getTextContent());
		Assert.assertEquals("The vertical panel keeps the full name", "Total Carbohydrate 37g",
				findText(parse(renderToString(VERTICAL_TEMPLATE, usSmallTabularPanel())), "Total Carb").getTextContent());
	}

	@Test
	public void testDualColumnRulesStopShortOfTheColumnRules() throws Exception {
		List<Element> rects = elements(parse(renderToString(DUAL_COLUMN_TEMPLATE, standardPanel())), "rect");

		for (Element columnRule : rects) {
			if (isColumnRule(columnRule)) {
				for (Element rule : rects) {
					Assert.assertFalse("A rule of the body stops on each side of a column rule, as the FDA figure draws it",
							crossesColumnRule(rule, columnRule));
				}
			}
		}
	}

	@Test
	public void testTabularColumnsEndOnTheLineTheCaloriesEnd() throws Exception {
		Document panel = parse(renderToString(TABULAR_TEMPLATE, standardPanel()));

		Assert.assertEquals("No air is left under the vitamins: they close the columns on the line Per serving closes the left band",
				y(findText(panel, "Per serving")), y(findTextContaining(panel, "Potassium")), 0.01d);
	}

	@Test
	public void testTabularFootnoteIsCentredAgainstTheBands() throws Exception {
		Document panel = parse(renderToString(TABULAR_TEMPLATE, standardPanel()));

		List<Double> baselines = new ArrayList<>();
		for (Element text : tabularFootnoteLines(panel)) {
			baselines.add(y(text));
		}
		double footnoteMiddle = (baselines.get(0) + baselines.get(baselines.size() - 1)) / 2;
		double panelMiddle = Double.parseDouble(panel.getDocumentElement().getAttribute("height").replace("pt", "")) / 2;
		Assert.assertEquals("The footnote stands in the middle of its column", panelMiddle, footnoteMiddle, CAPTION_SIZE);
	}

	@Test
	public void testTabularFootnoteLinesAreAlignedOnTheLeft() throws Exception {
		List<Element> lines = tabularFootnoteLines(parse(renderToString(TABULAR_TEMPLATE, standardPanel())));

		Assert.assertTrue("The footnote wraps in its narrow column", lines.size() > 1);
		for (Element line : lines) {
			Assert.assertEquals("Each line starts where the first one does", lines.get(0).getAttribute("x"), line.getAttribute("x"));
		}
	}

	/** Lines of the tabular footnote: the caption-sized texts starting the furthest right, in its own column. */
	private List<Element> tabularFootnoteLines(Document panel) {
		List<Element> captions = new ArrayList<>();
		double footnoteX = 0d;
		for (Element text : elements(panel, "text")) {
			if (text.getAttribute("text-anchor").isEmpty() && (Double.parseDouble(text.getAttribute("font-size")) == CAPTION_SIZE)) {
				captions.add(text);
				footnoteX = Math.max(footnoteX, Double.parseDouble(text.getAttribute("x")));
			}
		}
		List<Element> lines = new ArrayList<>();
		for (Element caption : captions) {
			if (Double.parseDouble(caption.getAttribute("x")) == footnoteX) {
				lines.add(caption);
			}
		}
		return lines;
	}

	@Test
	public void testSmallTabularServingsKeepPerContainerTogether() throws Exception {
		String svg = renderToString(TABULAR_SMALL_TEMPLATE, usSmallTabularPanel());

		Assert.assertTrue("per and container are joined by a no-break space", svg.contains("per" + NBSP + "container"));
		for (Element text : elements(parse(svg), "text")) {
			Assert.assertFalse("No line ends on per", text.getTextContent().trim().endsWith(" per"));
		}
	}

	@Test
	public void testSmallTabularFormatCarriesNoFootnote() throws Exception {
		String svg = renderToString(TABULAR_SMALL_TEMPLATE, usSmallTabularPanel());

		Assert.assertFalse("A small package drops the daily value footnote", svg.contains("general nutrition advice"));
		Assert.assertFalse("and no asterisk is left calling it", svg.contains("*"));
		Assert.assertEquals("Each column heads its percentages with % DV", "% DV",
				findText(parse(svg), "% DV").getTextContent());
	}

	@Test
	public void testSmallTabularFormatAbbreviatesTheNutrientsTheRegulationFigures() throws Exception {
		Document panel = parse(renderToString(TABULAR_SMALL_TEMPLATE, usSmallTabularPanel()));

		Assert.assertEquals("Sat. Fat 1g", findText(panel, "Sat. Fat").getTextContent());
		Assert.assertEquals("Total Carb. 37g", findText(panel, "Total Carb.").getTextContent());
		Assert.assertEquals("The amount stays inside the sentence that embeds it", "Incl. 10g Added Sugars",
				findText(panel, "Incl.").getTextContent());
		Assert.assertEquals("A nutrient the figure spells out keeps its full name", "Cholesterol 0mg", findText(panel, "Cholest").getTextContent());
	}

	@Test
	public void testSmallTabularVitaminsStateTheirPercentageOnOneLine() throws Exception {
		Document panel = parse(renderToString(TABULAR_SMALL_TEMPLATE, usSmallTabularPanel()));

		String vitamins = findText(panel, "Vitamin").getTextContent().replace(NBSP, " ");
		Assert.assertEquals("Vitamin D 10% \u2022 Calcium 20% \u2022 Iron 45% \u2022 Potassium 6%", vitamins);
	}

	@Test
	public void testSmallTabularColumnsEndOnTheLineTheCaloriesEnd() throws Exception {
		Document panel = parse(renderToString(TABULAR_SMALL_TEMPLATE, usSmallTabularPanel()));

		Assert.assertEquals("The vitamins close the columns on the line per serving closes the left band", y(findText(panel, "per serving")),
				y(findText(panel, "Vitamin")), 1d);
		Assert.assertEquals("The value of the calories stands on the baseline of per serving", y(findText(panel, "per serving")),
				y(findText(panel, "230")), TOLERANCE);
	}

	@Test
	public void testSmallTabularFormatKeepsTheMinimumTypeSizes() throws Exception {
		Document panel = parse(renderToString(TABULAR_SMALL_TEMPLATE, withCalories(usSmallTabularPanel(), "1000")));

		Assert.assertTrue("The value of the calories never goes under 14 point, however long",
				fontSize(findText(panel, "1000")) >= SMALL_TABULAR_CALORIES_MIN_SIZE);
		Assert.assertEquals(CAPTION_SIZE, fontSize(findText(panel, "Amount/serving")), TOLERANCE);
		Assert.assertEquals(NUTRIENT_SIZE, fontSize(findText(panel, "Sat. Fat")), TOLERANCE);
		Assert.assertEquals(NUTRIENT_SIZE, fontSize(findText(panel, "Vitamin")), TOLERANCE);
	}

	@Test
	public void testSmallTabularRulesAreBrokenBetweenTheTwoColumns() throws Exception {
		Element svg = parse(renderToString(TABULAR_SMALL_TEMPLATE, usSmallTabularPanel())).getDocumentElement();
		double columnWidth = (Double.parseDouble(svg.getAttribute("width").replace("pt", "")) - 84d) / 2;

		for (Element rect : elements(svg.getOwnerDocument(), "rect")) {
			boolean isFrame = Double.parseDouble(rect.getAttribute("x")) == 0d;
			Assert.assertTrue("No rule runs from one column into the other", isFrame || (width(rect) <= columnWidth));
		}
	}

	@Test
	public void testCanadianPanelOpensOnASingleServingLine() throws Exception {
		Document panel = parse(renderToString(CANADA_TEMPLATE, canadianPanel()));

		Assert.assertNotNull("The Canadian panel is titled Valeur nutritive in French", findText(panel, "Valeur nutritive"));
		Assert.assertNotNull("It opens on a Per <serving> line", findText(panel, "Pour 1 tasse"));
		Assert.assertNotNull("Its footnote states the little/lot rule", findText(panel, "* 5 % ou moins"));
	}

	@Test
	public void testCanadianPanelRulesTheGroupsAndNotEveryLine() throws Exception {
		List<Element> rects = elements(parse(renderToString(CANADA_TEMPLATE, canadianPanel())), "rect");

		Assert.assertEquals("A thick rule closes the calories, the core nutrients and the minerals", 3, countByHeight(rects, CA_RULE_THICK));
		Assert.assertEquals("The title and the serving are closed by a lighter rule", 1, countByHeight(rects, RULE_LIGHT));
		Assert.assertEquals("A half point hairline separates the declarations inside a group, and nothing else", 2,
				countRulesByHeight(rects, CA_HAIRLINE));
	}

	@Test
	public void testCanadianCaloriesAreClosedByARuleEndingWithTheirFigures() throws Exception {
		double threeFigures = caloriesRuleWidth(canadianPanel());
		double oneFigure = caloriesRuleWidth(withCalories(canadianPanel(), "5"));

		Assert.assertTrue("The rule under the calories leaves the daily value header standing free", threeFigures < (canadaPanelWidth() - 2 * PAD) / 2);
		Assert.assertEquals("and ends after the figures, never at a fixed length", 2 * DIGIT_HEAVY_RATIO * 10d, threeFigures - oneFigure, 0.01d);
	}

	@Test
	public void testCanadianOpeningBlockSetsTheLeadingsOfTheDirectory() throws Exception {
		Document panel = parse(renderToString(CANADA_TEMPLATE, canadianPanel()));

		Assert.assertEquals("The serving sits 11 points under the title", 11d, leading(panel, "Valeur nutritive", "Pour"), TOLERANCE);
		Assert.assertEquals("and the calories 14.5 points under the serving", CA_THICK_LEAD, leading(panel, "Pour", "Calories"), TOLERANCE);
	}

	@Test
	public void testCanadianNutrientsSetTheLeadingsOfTheDirectory() throws Exception {
		Document panel = parse(renderToString(CANADA_TEMPLATE, canadianPanel()));

		Assert.assertEquals("14.5 points under the thick rule closing the calories", CA_THICK_LEAD, leading(panel, "Calories", "Lipides"), TOLERANCE);
		Assert.assertEquals("9 points with no rule above", CA_ROW_LEAD, leading(panel, "Lipides", "saturés"), TOLERANCE);
		Assert.assertEquals(CA_ROW_LEAD, leading(panel, "saturés", "+ trans"), TOLERANCE);
		Assert.assertEquals("12 points under a hairline", CA_HAIRLINE_LEAD, leading(panel, "+ trans", "Sodium"), TOLERANCE);
		Assert.assertEquals("14.5 points under the thick rule opening the minerals", CA_THICK_LEAD, leading(panel, "Sodium", "Potassium"), TOLERANCE);
		Assert.assertEquals(CA_HAIRLINE_LEAD, leading(panel, "Potassium", "Calcium"), TOLERANCE);
	}

	@Test
	public void testCanadianFootnoteSetsTheLeadingsOfTheDirectory() throws Exception {
		Document panel = parse(renderToString(CANADA_TEMPLATE, canadianPanel()));

		Assert.assertEquals("The footnote opens 13 points under the last mineral", 13d, leading(panel, "Calcium", "* 5 %"), TOLERANCE);
		Assert.assertEquals("and runs on 7.5 points apart", 7.5d, leading(panel, "* 5 %", "beaucoup"), TOLERANCE);
	}

	@Test
	public void testBilingualCanadianPanelSetsTheFatUnderTheCaloriesAndNotUnderTheSecondHeader() throws Exception {
		Document panel = parse(renderToString(CANADA_TEMPLATE, bilingualCanadianPanel()));

		Assert.assertEquals("The second serving sits 10 points under the first one", 10d, leading(panel, "Per", "Pour"), TOLERANCE);
		Assert.assertEquals("The second header sits 7 points under the calories", 7d, leading(panel, "Calories", "% valeur quotidienne"), TOLERANCE);
		Assert.assertEquals("The fat keeps its 14.5 points under the calories", CA_THICK_LEAD, leading(panel, "Calories", "Lipides"), TOLERANCE);
	}

	@Test
	public void testCanadianRulesAreDrawnInTheAirBetweenTwoLines() throws Exception {
		Document panel = parse(renderToString(CANADA_SUPPLEMENTED_TEMPLATE, bilingualSupplementedCanadianPanel()));

		for (Element rect : elements(panel, "rect")) {
			if ((Double.parseDouble(rect.getAttribute("x")) > 0d) && (width(rect) > canadaPanelWidth() / 2)) {
				for (Element text : elements(panel, "text")) {
					Assert.assertFalse("A rule never runs through the line \"" + text.getTextContent() + "\"", overlaps(rect, text));
				}
			}
		}
	}

	@Test
	public void testCanadianNestedNutrientsAreIndentedSixPoints() throws Exception {
		Document panel = parse(renderToString(CANADA_TEMPLATE, canadianPanel()));

		Assert.assertEquals(6d, textStart(panel, "saturés") - textStart(panel, "Lipides"), TOLERANCE);
	}

	@Test
	public void testCanadianDailyValueHeaderCallsItsFootnoteWithTheAsteriskOfTheDirectory() throws Exception {
		assertRegulatoryAsterisk(findText(parse(renderToString(CANADA_TEMPLATE, canadianPanel())), "% valeur quotidienne"));
	}

	@Test
	public void testCanadianFootnoteOpensOnTheAsteriskOfTheDirectory() throws Exception {
		assertRegulatoryAsterisk(findText(parse(renderToString(CANADA_TEMPLATE, canadianPanel())), "* 5 %"));
	}

	@Test
	public void testCanadianLinearLegendCallsItsFootnoteWithTheAsteriskOfTheDirectory() throws Exception {
		assertRegulatoryAsterisk(findText(parse(renderToString(CANADA_LINEAR_TEMPLATE, canadianPanel())), "% = %"));
	}

	@Test
	public void testBilingualSupplementedTableIsSetInTheTypeOfFigure31() throws Exception {
		Document panel = parse(renderToString(CANADA_SUPPLEMENTED_TEMPLATE, bilingualSupplementedCanadianPanel()));

		Assert.assertEquals("A 12 point title", "12", findText(panel, "Supplemented Food Facts").getAttribute("font-size"));
		Assert.assertEquals("the second one 13 points under the first", 13d, leading(panel, "Supplemented Food Facts", "Info-aliment"), TOLERANCE);
		Assert.assertEquals("a 6.5 point footnote", "6.5", findText(panel, "* 5% or less").getAttribute("font-size"));
	}

	@Test
	public void testBilingualSupplementedBlockSetsTheLeadingsOfFigure31() throws Exception {
		Document panel = parse(renderToString(CANADA_SUPPLEMENTED_TEMPLATE, bilingualSupplementedCanadianPanel()));

		Element lastFootnoteLine = findTextContaining(panel, "beaucoup");
		Assert.assertEquals("The caption sits 13.5 points under the footnote", 13.5d,
				y(findText(panel, "Supplemented with")) - y(lastFootnoteLine), TOLERANCE);
		Assert.assertEquals("each ingredient 12 points under the line above", CA_HAIRLINE_LEAD, leading(panel, "Supplemented with", "Caffeine"), TOLERANCE);
		Assert.assertEquals("and the note 11.5 points under the last ingredient", 11.5d, leading(panel, "Vitamin B6", "Includes"), TOLERANCE);
		Assert.assertEquals("its second language 7.5 points further", 7.5d, leading(panel, "Includes", "Comprend"), TOLERANCE);
	}

	@Test
	public void testUnilingualSupplementedTableSetsItsNotesInTheTypeOfFigure11() throws Exception {
		Document panel = parse(renderToString(CANADA_SUPPLEMENTED_TEMPLATE, supplementedCanadianPanel()));

		Assert.assertEquals("A 13 point title", "13", findText(panel, "Info-aliment").getAttribute("font-size"));
		Assert.assertEquals("a 6 point footnote", "6", findText(panel, "* 5 %").getAttribute("font-size"));
		Assert.assertEquals("12.5 points under the last mineral", 12.5d, leading(panel, "Calcium", "* 5 %"), TOLERANCE);
		Assert.assertEquals("a 6 point note", "6", findText(panel, "Comprend").getAttribute("font-size"));
		Assert.assertEquals("11 points under the last ingredient", 11d, leading(panel, "Vitamine B6", "Comprend"), TOLERANCE);
	}

	@Test
	public void testCanadianSharedPercentageIsPrintedBetweenTheTwoLinesItCovers() throws Exception {
		Document panel = parse(renderToString(CANADA_TEMPLATE, canadianPanel()));

		double saturated = Double.parseDouble(findText(panel, "saturés").getAttribute("y"));
		double trans = Double.parseDouble(findText(panel, "+ trans").getAttribute("y"));
		double percent = Double.parseDouble(findText(panel, "5%").getAttribute("y"));

		Assert.assertTrue("A percentage covering saturated and trans fat sits between their two lines",
				(percent > saturated) && (percent < trans));
	}

	@Test
	public void testCanadianPercentagesStayInTheBodyFace() throws Exception {
		Document panel = parse(renderToString(CANADA_TEMPLATE, canadianPanel()));

		Assert.assertEquals("The Canadian panel leaves every percentage in the regular weight", "",
				findText(panel, "10%").getAttribute("font-weight"));
	}

	@Test
	public void testCanadianFootnoteSetsItsVerdictsInTheHeavyFace() throws Exception {
		String svg = renderToString(CANADA_TEMPLATE, canadianPanel());

		Assert.assertTrue("The little/lot rule states its two verdicts in bold",
				svg.contains("font-weight=\"bold\">peu</tspan>") && svg.contains("font-weight=\"bold\">beaucoup</tspan>"));
	}

	@Test
	public void testBilingualCanadianPanelStatesEveryFixedWordingTwice() throws Exception {
		Document panel = parse(renderToString(CANADA_TEMPLATE, bilingualCanadianPanel()));

		Assert.assertNotNull("A bilingual panel is titled in both official languages", findText(panel, "Nutrition Facts"));
		Assert.assertNotNull(findText(panel, "Valeur nutritive"));
		Assert.assertNotNull("Its serving is stated once per language", findText(panel, "Per 1 tasse"));
		Assert.assertNotNull(findText(panel, "Pour 1 tasse"));
		Assert.assertNotNull("So is its daily value header", findText(panel, "% Daily Value*"));
		Assert.assertNotNull(findText(panel, "% valeur quotidienne*"));
		Assert.assertNotNull("And so is its footnote", findText(panel, ENGLISH_CANADIAN_FOOTNOTE.substring(0, 12)));
	}

	@Test
	public void testCanadianPanelHoldsItsDailyValueHeaderBesideTheCalories() throws Exception {
		Element french = parse(renderToString(CANADA_TEMPLATE, canadianPanel())).getDocumentElement();
		Element bilingual = parse(renderToString(CANADA_TEMPLATE, bilingualCanadianPanel())).getDocumentElement();

		Assert.assertEquals("The header shares the line of the calories and must never be printed over them", CANADA_PANEL_WIDTH,
				french.getAttribute("width"));
		Assert.assertEquals("A bilingual panel states that same header within its own minimum width", CANADA_BILINGUAL_PANEL_WIDTH,
				bilingual.getAttribute("width"));
	}

	@Test
	public void testCanadianLinearPanelRunsItsHeadingIntoTheSentence() throws Exception {
		Document panel = parse(renderToString(CANADA_LINEAR_TEMPLATE, canadianPanel()));

		Assert.assertEquals("The title, the serving in lower case and the calories open the same sentence, a colon parting the last two",
				"Valeur nutritive pour 1 tasse (250 mL) : Calories 230", findText(panel, "Valeur nutritive").getTextContent().replace(NBSP, " "));
	}

	@Test
	public void testCanadianLinearPanelExplainsItsPercentages() throws Exception {
		String svg = renderToString(CANADA_LINEAR_TEMPLATE, canadianPanel());

		Assert.assertTrue("Canada states the bare percentage", svg.contains("(10%)"));
		Assert.assertNotNull("and explains it at the foot of the panel", findText(parse(svg), "% = % valeur quotidienne"));
	}

	@Test
	public void testCanadianLinearPanelStatesItsNutrientsInTheFourLinesOfTheRegulation() throws Exception {
		Document panel = parse(renderToString(CANADA_LINEAR_TEMPLATE, canadianPanel()));

		Assert.assertTrue("The fat line closes on the cholesterol, whatever the order of the table, no comma parting the two fats one percentage covers",
				findText(panel, "Lipides").getTextContent().replace(NBSP, " ").startsWith("Lipides 8 g (10%), saturés 1 g + trans 0 g (5%)"));
		Assert.assertNotNull("The sodium closes the line of the carbohydrates and the protein", findText(panel, "Sodium"));
		Assert.assertNotNull("The minerals take a line of their own", findText(panel, "Potassium"));
	}

	@Test
	public void testSupplementedPanelDeclaresWhatTheFoodWasSupplementedWith() throws Exception {
		Document panel = parse(renderToString(CANADA_SUPPLEMENTED_TEMPLATE, supplementedCanadianPanel()));

		Assert.assertNotNull("A supplemented food carries the title the regulation words", findText(panel, "Info-aliment"));
		Assert.assertNotNull("Its added ingredients are declared under their own caption", findText(panel, "Supplémenté en"));
		Assert.assertNotNull(findText(panel, "Caféine"));
		Assert.assertNotNull(findText(panel, "Vitamine B6"));
		Assert.assertNotNull("And the block closes on the note stating what the amounts cover", findText(panel, "Comprend les quantités"));
	}

	@Test
	public void testSupplementedBlockClosesThePanelUnderTheFootnote() throws Exception {
		Document panel = parse(renderToString(CANADA_SUPPLEMENTED_TEMPLATE, supplementedCanadianPanel()));

		double footNote = Double.parseDouble(findText(panel, "* 5 % ou moins").getAttribute("y"));
		double caption = Double.parseDouble(findText(panel, "Supplémenté en").getAttribute("y"));

		Assert.assertTrue("The little/lot rule reads on the table and not on the added ingredients", caption > footNote);
	}

	@Test
	public void testSupplementedTitleIsSetOnASingleLinePerLanguage() throws Exception {
		Document panel = parse(renderToString(CANADA_SUPPLEMENTED_TEMPLATE, supplementedCanadianPanel()));

		Assert.assertEquals("A title broken in two reads as two titles", "Info-aliment supplémenté",
				findText(panel, "Info-aliment").getTextContent());
	}

	@Test
	public void testSupplementedCaptionIsSetLikeADeclarationOfTheTable() throws Exception {
		Element caption = findText(parse(renderToString(CANADA_SUPPLEMENTED_TEMPLATE, supplementedCanadianPanel())), "Supplémenté en");

		Assert.assertEquals("The caption carries the weight the regulation gives the Sodium line", "8", caption.getAttribute("font-size"));
		Assert.assertEquals("and is set in bold", BOLD, caption.getAttribute("font-weight"));
		Assert.assertTrue("It opens the block the closing note explains", caption.getTextContent().endsWith(SUPPLEMENT_MARK));
	}

	@Test
	public void testSupplementedCaptionCarriesItsMarkAsASuperscript() throws Exception {
		Element mark = (Element) findText(parse(renderToString(CANADA_SUPPLEMENTED_TEMPLATE, supplementedCanadianPanel())), "Supplémenté en")
				.getElementsByTagName("tspan").item(0);

		Assert.assertEquals(SUPPLEMENT_MARK, mark.getTextContent());
		Assert.assertTrue("Figure 1.1 raises the mark above the baseline", Double.parseDouble(mark.getAttribute("dy")) < 0d);
		Assert.assertTrue("and sets it smaller than the caption", Double.parseDouble(mark.getAttribute("font-size")) < 8d);
		Assert.assertEquals("in the regular weight", "normal", mark.getAttribute("font-weight"));
	}

	@Test
	public void testSupplementedNoteOpensOnARaisedMark() throws Exception {
		Document panel = parse(renderToString(CANADA_SUPPLEMENTED_TEMPLATE, supplementedCanadianPanel()));

		Element mark = findText(panel, SUPPLEMENT_MARK);
		Element note = findText(panel, "Comprend les quantités");
		Assert.assertTrue("The mark stands above the baseline of the note it opens", y(mark) < y(note));
		Assert.assertTrue("and the note starts after it", Double.parseDouble(note.getAttribute("x")) > Double.parseDouble(mark.getAttribute("x")));
	}

	@Test
	public void testSupplementedTableMarksNoLineOfTheTable() throws Exception {
		Document panel = parse(renderToString(CANADA_SUPPLEMENTED_TEMPLATE, supplementedCanadianPanel()));

		Assert.assertEquals("A nutrient of the table carries no mark, a supplemented one being declared in the block only",
				"Potassium 235 mg", findText(panel, "Potassium").getTextContent());
	}

	@Test
	public void testStandardCanadianPanelIgnoresTheSupplementalBlock() throws Exception {
		String svg = renderToString(CANADA_TEMPLATE, supplementedCanadianPanel());

		Assert.assertFalse("The standard table declares no supplemental ingredient, whatever the product carries",
				svg.contains("Supplémenté en") || svg.contains("Caféine"));
		Assert.assertFalse("and marks no amount, having no note to tie the mark to", svg.contains(SUPPLEMENT_MARK));
	}

	@Test
	public void testCanadianHorizontalPanelIsDrawnAcrossThePackage() throws Exception {
		Element svg = parse(renderToString(CANADA_HORIZONTAL_TEMPLATE, bilingualCanadianPanel())).getDocumentElement();

		Assert.assertEquals("A horizontal panel runs across the width", "504pt", svg.getAttribute("width"));
	}

	@Test
	public void testCanadianStandardPanelIsSetInTheTypeOfTheDirectory() throws Exception {
		Document panel = parse(renderToString(CANADA_TEMPLATE, canadianPanel()));

		Assert.assertEquals("A 13 point title", "13", findText(panel, "Valeur nutritive").getAttribute("font-size"));
		Assert.assertEquals("Calories in 10 point bold", "10", findText(panel, "Calories").getAttribute("font-size"));
		Assert.assertEquals("A 6.5 point footnote", "6.5", findText(panel, "* 5 %").getAttribute("font-size"));
	}

	@Test
	public void testCanadianFootnoteRunsOverTwoLinesRatherThanOutOfThePanel() throws Exception {
		Document panel = parse(renderToString(CANADA_TEMPLATE, canadianPanel()));

		Element opening = findText(panel, "* 5 %");
		Assert.assertFalse("The French footnote does not hold on one line at 6.5 points", opening.getTextContent().endsWith("beaucoup"));
		Assert.assertEquals("Its verdict keeps the heavy face on the line it is wrapped to", BOLD,
				((Element) findText(panel, "beaucoup").getElementsByTagName("tspan").item(0)).getAttribute("font-weight"));
	}

	@Test
	public void testBilingualCanadianPanelStatesTheFirstDailyValueHeaderOnTheCaloriesLine() throws Exception {
		Document panel = parse(renderToString(CANADA_TEMPLATE, bilingualCanadianPanel()));

		double calories = y(findText(panel, "Calories"));
		Assert.assertEquals("The English header sits on the line of the calories", calories, y(findText(panel, "% Daily Value*")), 0.001d);
		Assert.assertTrue("The French header comes right under it", y(findText(panel, "% valeur quotidienne*")) > calories);
	}

	@Test
	public void testCanadianHorizontalPanelPartsItsBandsWithoutVerticalRules() throws Exception {
		Document panel = parse(renderToString(CANADA_HORIZONTAL_TEMPLATE, bilingualCanadianPanel()));

		for (Element rect : elements(panel, "rect")) {
			double x = Double.parseDouble(rect.getAttribute("x"));
			boolean isFrame = (x < 1d) || (x > 503d) || (rect.getAttribute("width").equals(rect.getAttribute("height")));
			Assert.assertTrue("Only the frame is drawn upright, a gutter parts the columns",
					isFrame || (Double.parseDouble(rect.getAttribute("width")) > Double.parseDouble(rect.getAttribute("height"))));
		}
	}

	@Test
	public void testCanadianHorizontalPanelExplainsItsDailyValueHeaderUnderTheCalories() throws Exception {
		Document panel = parse(renderToString(CANADA_HORIZONTAL_TEMPLATE, bilingualCanadianPanel()));

		double calories = y(findText(panel, "Calories"));
		Assert.assertTrue("The legend of %DV* comes under the calories", y(findText(panel, "* DV = Daily Value")) > calories);
		Assert.assertTrue("and so does the one of %VQ*", y(findText(panel, "* VQ = valeur quotidienne")) > calories);
	}

	@Test
	public void testCanadianHorizontalFootnoteRunsUnderTheColumnsOnly() throws Exception {
		Element footNote = findText(parse(renderToString(CANADA_HORIZONTAL_TEMPLATE, bilingualCanadianPanel())), "* 5% or less");

		Assert.assertEquals("The footnote starts at the first column of nutrients", firstColumnX(CANADA_HORIZONTAL_TEMPLATE),
				Double.parseDouble(footNote.getAttribute("x")), 0.01d);
		Assert.assertTrue("and states both languages on its line", footNote.getTextContent().contains(" / * 5 % ou moins"));
	}

	@Test
	public void testCanadianHorizontalColumnsCloseOnRulesStoppingShortOfEachOther() throws Exception {
		List<Element> closing = new ArrayList<>();
		for (Element rect : elements(parse(renderToString(CANADA_HORIZONTAL_TEMPLATE, bilingualCanadianPanel())), "rect")) {
			if (Math.abs(Double.parseDouble(rect.getAttribute("height")) - CA_HORIZONTAL_RULE_THICK) < 0.001d) {
				closing.add(rect);
			}
		}
		Element first = closing.get(closing.size() - 2);
		Element second = closing.get(closing.size() - 1);

		Assert.assertEquals("Five points part the rule closing the first column from the one closing the second", 5d,
				Double.parseDouble(second.getAttribute("x")) - Double.parseDouble(first.getAttribute("x"))
						- Double.parseDouble(first.getAttribute("width")),
				0.01d);
	}

	@Test
	public void testCanadianHorizontalColumnsCloseOnTheirRulesWithoutAFootnote() throws Exception {
		NutritionFactsData withoutFootNote = canadianPanel(canadianLabels(true), new NutritionFactsTranslation(canadianLabels(false), null, ""), "");
		List<Element> withRules = elements(parse(renderToString(CANADA_HORIZONTAL_TEMPLATE, bilingualCanadianPanel())), "rect");
		List<Element> withoutRules = elements(parse(renderToString(CANADA_HORIZONTAL_TEMPLATE, withoutFootNote)), "rect");

		Assert.assertEquals("The columns close on their thick rules whether a footnote follows them or not",
				countByHeight(withRules, CA_HORIZONTAL_RULE_THICK), countByHeight(withoutRules, CA_HORIZONTAL_RULE_THICK));
	}

	@Test
	public void testCanadianHorizontalPanelLeavesTheMineralsUnruled() throws Exception {
		List<Element> rects = elements(parse(renderToString(CANADA_HORIZONTAL_TEMPLATE, canadianPanel())), "rect");

		Assert.assertEquals("A hairline heads each column, and none parts the minerals", 2, countRulesByHeight(rects, CA_HAIRLINE));
	}

	@Test
	public void testCanadianHorizontalPanelIsSetInACondensedFace() throws Exception {
		Document panel = parse(renderToString(CANADA_HORIZONTAL_TEMPLATE, canadianPanel()));

		for (String text : List.of("Valeur nutritive", "Pour", "Calories", "Lipides", "* 5 %")) {
			Element face = (Element) findText(panel, text).getParentNode();
			Assert.assertTrue("Figure 4.1 sets the whole table in a condensed face, " + text + " included",
					face.getAttribute("font-family").startsWith("'Liberation Sans Narrow'"));
		}
	}

	@Test
	public void testCanadianHorizontalLeftBandIsFittedToItsLongestLine() throws Exception {
		Assert.assertTrue("The first column starts 5 points after the left band, not at a fixed abscissa",
				firstColumnX(CANADA_HORIZONTAL_TEMPLATE) < CA_HORIZONTAL_FIXED_BAND - 30d);
	}

	@Test
	public void testCanadianHorizontalHeaderSpacesItsPercentSigns() throws Exception {
		Element header = findText(parse(renderToString(CANADA_HORIZONTAL_TEMPLATE, bilingualCanadianPanel())), "% DV*");

		Assert.assertEquals("% DV* / % VQ*", header.getTextContent());
		assertRegulatoryAsterisk(header);
	}

	@Test
	public void testCanadianHorizontalLeftBandSetsTheLeadingsOfFigure41() throws Exception {
		Document panel = parse(renderToString(CANADA_HORIZONTAL_TEMPLATE, bilingualCanadianPanel()));

		Assert.assertEquals("The serving sits 13 points under the title", 13d, leading(panel, "Valeur nutritive", "Per"), TOLERANCE);
		Assert.assertEquals("its second line 8 points under the first", 8d, leading(panel, "Per", "Pour"), TOLERANCE);
		Assert.assertEquals("the calories 13 points under the serving", 13d, leading(panel, "Pour", "Calories"), TOLERANCE);
		Assert.assertEquals("the legend 11 points under the calories", 11d, leading(panel, "Calories", "* DV"), TOLERANCE);
		Assert.assertEquals("its second line 7 points under the first", 7d, leading(panel, "* DV", "* VQ"), TOLERANCE);
	}

	@Test
	public void testCanadianHorizontalColumnsSetTheLeadingsOfFigure41() throws Exception {
		Document panel = parse(renderToString(CANADA_HORIZONTAL_TEMPLATE, bilingualCanadianPanel()));

		Assert.assertEquals("Second column: 13 points under a hairline", 13d, leading(panel, "% DV*", "Lipides"), TOLERANCE);
		Assert.assertEquals("9 points with no rule above", 9d, leading(panel, "Lipides", "saturés"), TOLERANCE);
		Assert.assertEquals("Third column: 11 points under a hairline", 11d, leading(panel, "% DV*", "Sodium"), TOLERANCE);
		Assert.assertEquals("13 points under a thick rule", 13d, leading(panel, "Sodium", "Potassium"), TOLERANCE);
		Assert.assertEquals("8 points with no rule above", 8d, leading(panel, "Potassium", "Calcium"), TOLERANCE);
		Assert.assertEquals("The footnote 12 points under the longest column", 12d, leading(panel, "Calcium", "* 5% or less"), TOLERANCE);
	}

	@Test
	public void testBilingualCanadianLinearPanelStatesTwoCompleteTextsSideBySide() throws Exception {
		Document panel = parse(renderToString(CANADA_LINEAR_TEMPLATE, bilingualCanadianPanelWithLanguagePanels()));

		Element english = findText(panel, "Nutrition Facts");
		Element french = findText(panel, "Valeur nutritive");
		Assert.assertEquals("The two texts open on the same line", y(english), y(french), 0.001d);
		Assert.assertTrue("the French one beside the English one", Double.parseDouble(french.getAttribute("x")) > 200d);
		Assert.assertFalse("No nutrient mixes the two languages", renderToString(CANADA_LINEAR_TEMPLATE, bilingualCanadianPanelWithLanguagePanels())
				.contains("Lipides / "));
	}

	@Test
	public void testCanadianLinearPanelDrawsNoRuleAboveItsFooter() throws Exception {
		List<Element> rects = elements(parse(renderToString(CANADA_LINEAR_TEMPLATE, canadianPanel())), "rect");

		Assert.assertEquals("The ground and the four sides of the frame, nothing else", 5, rects.size());
	}

	@Test
	public void testCanadianLinearLineAlwaysClosesOnAWholeDeclaration() throws Exception {
		Document panel = parse(renderToString(CANADA_LINEAR_TEMPLATE, bilingualCanadianPanelWithLanguagePanels()));

		for (Element text : elements(panel, "text")) {
			String content = text.getTextContent().trim();
			boolean isSentenceLine = "7".equals(text.getAttribute("font-size"));
			Assert.assertTrue("A nutrient is never parted from its amount: " + content,
					!isSentenceLine || content.endsWith(",") || content.endsWith("."));
		}
	}

	@Test
	public void testCanadianLinearPanelIsSetInTheTypeOfTheDirectory() throws Exception {
		String svg = renderToString(CANADA_LINEAR_TEMPLATE, canadianPanel());

		Assert.assertTrue("A 10 point title", svg.contains("font-size=\"10\">Valeur nutritive</tspan>"));
		Assert.assertEquals("Nutrients in 7 point", "7", findText(parse(svg), "Lipides").getAttribute("font-size"));
		Assert.assertEquals("A 6 point legend", "6", findText(parse(svg), "% = %").getAttribute("font-size"));
	}

	private NutritionFactsData canadianPanel() {
		return canadianPanel(canadianLabels(false), NutritionFactsTranslation.none(), CANADIAN_FOOTNOTE);
	}

	/** The same panel stating both official languages, which is what B.01.454 asks for. */
	private NutritionFactsData bilingualCanadianPanel() {
		NutritionFactsTranslation secondary = new NutritionFactsTranslation(canadianLabels(false), null, CANADIAN_FOOTNOTE);
		return canadianPanel(canadianLabels(true), secondary, ENGLISH_CANADIAN_FOOTNOTE);
	}

	/** The bilingual panel carrying the panel of each language, which the linear format states as two texts. */
	private NutritionFactsData bilingualCanadianPanelWithLanguagePanels() {
		NutritionFactsData bilingual = bilingualCanadianPanel();
		NutritionFactsData english = canadianPanel(canadianLabels(true), NutritionFactsTranslation.none(), ENGLISH_CANADIAN_FOOTNOTE);
		return new NutritionFactsData("canadaLinearBilingual", "CA", bilingual.serving(), bilingual.calories(), bilingual.nutrients(),
				bilingual.micronutrients(), List.of(), bilingual.footNote(), "", bilingual.labels(), bilingual.secondary(),
				List.of(english, canadianPanel()));
	}

	private NutritionFactsData canadianPanel(Map<String, String> labels, NutritionFactsTranslation secondary, String footNote) {
		return new NutritionFactsData("canada", "CA", new NutritionFactsServing(null, "1 tasse (250 mL)"),
				line("US_ENER-E14", "Calories", "230", null, 1, true),
				List.of(line("FAT", "Lipides", "8 g", "10%", 1, true), line("FASAT", "saturés", "1 g", "5%", 2, false, true),
						line("FATRN", "+ trans", "0 g", null, 2, false), line("NA", "Sodium", "160 mg", "7%", 1, true)),
				List.of(line("K", "Potassium", "235 mg", "5%", 1, false), line("CA", "Calcium", "260 mg", "20%", 1, false)), List.of(), footNote, "",
				labels, secondary);
	}

	/** The same panel, of a food supplemented with caffeine and vitamin B6. */
	private NutritionFactsData supplementedCanadianPanel() {
		Map<String, String> labels = canadianLabels(false);
		NutritionFactsData panel = canadianPanel();
		return new NutritionFactsData("canadaSupplemented", "CA", panel.serving(), panel.calories(), panel.nutrients(),
				List.of(line("K", "Potassium", "235 mg", "5%", 1, false), line("CA", "Calcium", "260 mg", "20%", 1, false)),
				List.of(line("CAFFN", "Caféine", "100 mg", null, 1, false), line("VITB6-", "Vitamine B6", "1,3 mg", "76%", 1, false)),
				panel.footNote(), "", labels, NutritionFactsTranslation.none());
	}

	/** The same panel stating both official languages, English first. */
	private NutritionFactsData bilingualSupplementedCanadianPanel() {
		NutritionFactsData panel = bilingualCanadianPanel();
		return new NutritionFactsData("canadaSupplemented", "CA", panel.serving(), panel.calories(), panel.nutrients(), panel.micronutrients(),
				List.of(line("CAFFN", "Caffeine / Caféine", "100 mg", null, 1, false), line("VITB6-", "Vitamin B6 / Vitamine B6", "1,3 mg", "76%", 1, false)),
				panel.footNote(), "", panel.labels(), panel.secondary());
	}

	private NutritionFactsData withCalories(NutritionFactsData data, String calories) {
		return new NutritionFactsData(data.format(), data.regulationKey(), data.serving(), line("US_ENER-E14", "Calories", calories, null, 1, true),
				data.nutrients(), data.micronutrients(), data.supplementalIngredients(), data.footNote(), data.notSignificantSource(), data.labels(),
				data.secondary());
	}

	/** Width of the shortest thick rule of a Canadian panel, the one closing its calories. */
	private double caloriesRuleWidth(NutritionFactsData data) throws Exception {
		double shortest = canadaPanelWidth();
		for (Element rect : elements(parse(renderToString(CANADA_TEMPLATE, data)), "rect")) {
			if (Math.abs(height(rect) - CA_RULE_THICK) < TOLERANCE) {
				shortest = Math.min(shortest, width(rect));
			}
		}
		return shortest;
	}

	/** Abscissa the first column of nutrients of a panel laid out across its width starts at, read on its hairlines. */
	private double firstColumnX(String template) throws Exception {
		double first = Double.MAX_VALUE;
		for (Element rect : elements(parse(renderToString(template, bilingualCanadianPanel())), "rect")) {
			double x = Double.parseDouble(rect.getAttribute("x"));
			if ((x > 0d) && (Math.abs(height(rect) - CA_HAIRLINE) < TOLERANCE)) {
				first = Math.min(first, x);
			}
		}
		return first;
	}

	/** Distance from the baseline of the first line starting with upper to the one of the first line starting with lower. */
	private double leading(Document panel, String upper, String lower) {
		return y(findText(panel, lower)) - y(findText(panel, upper));
	}

	/** Whether a rule crosses the space a line of text takes, from its cap height to its descender. */
	private boolean overlaps(Element rect, Element text) {
		double size = Double.parseDouble(text.getAttribute("font-size"));
		double top = y(text) - size * ASCENT_RATIO;
		double bottom = y(text) + size * DESCENT_RATIO;
		return (y(rect) < bottom) && (y(rect) + height(rect) > top);
	}

	/** Checks that a text sets its asterisk in 9 point regular, its baseline lowered by 2 points. */
	private void assertRegulatoryAsterisk(Element text) {
		NodeList spans = text.getElementsByTagName("tspan");
		for (int i = 0; i < spans.getLength(); i++) {
			Element span = (Element) spans.item(i);
			if ("*".equals(span.getTextContent())) {
				Assert.assertEquals("A 9 point asterisk", ASTERISK_SIZE, span.getAttribute("font-size"));
				Assert.assertEquals("in the regular weight", "normal", span.getAttribute("font-weight"));
				Assert.assertEquals("its baseline lowered by 2 points", ASTERISK_DROP, span.getAttribute("dy"));
				return;
			}
		}
		throw new AssertionError("No asterisk set apart in " + text.getTextContent());
	}

	/** Width the Canadian panels are drawn at, as a figure the geometry of a rule can be checked against. */
	private double canadaPanelWidth() {
		return Double.parseDouble(CANADA_PANEL_WIDTH.replace("pt", ""));
	}

	private Map<String, String> canadianLabels(boolean english) {
		Map<String, String> labels = new LinkedHashMap<>();
		labels.put("title", english ? "Nutrition Facts" : "Valeur nutritive");
		labels.put("servingSize", english ? "Per" : "Pour");
		labels.put("dailyValue", english ? "% Daily Value*" : "% valeur quotidienne*");
		labels.put("dailyValueSuffix", "");
		labels.put("linearLegend", english ? "% = % Daily Value*" : "% = % valeur quotidienne*");
		labels.put("dailyValueLegend", english ? "* DV = Daily Value" : "* VQ = valeur quotidienne");
		labels.put("servingColon", english ? ":" : NBSP + ":");
		labels.put("footNoteEmphasis", english ? "a little,a lot" : "peu,beaucoup");
		labels.put("dailyValueShort", english ? "% DV*" : "% VQ*");
		labels.put("supplementedTitle", english ? "Supplemented Food Facts" : "Info-aliment supplémenté");
		labels.put("supplementedWith", english ? "Supplemented with" : "Supplémenté en");
		labels.put("supplementedNote", english ? "Includes naturally occurring and supplemental amounts"
				: "Comprend les quantités naturelles et supplémentées");
		return labels;
	}

	/** Tells a drawn line of the disclaimer from any other text of the panel. */
	private boolean isFootnoteLine(Element text) {
		return (text.getTextContent().length() > 20) && FOOTNOTE.contains(text.getTextContent());
	}

	/** Width a line of text takes, counted with the average glyph of Arial at that size. */
	private double estimatedWidth(Element text) {
		return text.getTextContent().length() * Double.parseDouble(text.getAttribute("font-size")) * 0.43d;
	}

	/** A vertical rule of the dual column format, parting the wording from the figures or the two columns. */
	private boolean isColumnRule(Element rect) {
		return (Math.abs(width(rect) - HAIRLINE) < 0.001d) && (height(rect) > 10d);
	}

	/** Whether a horizontal rule runs through a column rule within the height the column rule covers. */
	private boolean crossesColumnRule(Element rule, Element columnRule) {
		double x = Double.parseDouble(columnRule.getAttribute("x"));
		double top = y(columnRule);
		double ruleX = Double.parseDouble(rule.getAttribute("x"));
		return (width(rule) > height(rule)) && (ruleX < x + HAIRLINE) && (ruleX + width(rule) > x) && (y(rule) >= top)
				&& (y(rule) < top + height(columnRule));
	}

	private double width(Element rect) {
		return Double.parseDouble(rect.getAttribute("width"));
	}

	private double height(Element rect) {
		return Double.parseDouble(rect.getAttribute("height"));
	}

	private NutritionFactsData withServingSize(NutritionFactsData data, String servingSize) {
		return new NutritionFactsData(data.format(), data.regulationKey(), new NutritionFactsServing(data.serving().servingsPerContainer(), servingSize),
				data.calories(), data.nutrients(), data.micronutrients(), data.supplementalIngredients(), data.footNote(), data.notSignificantSource(),
				data.labels(), data.secondary());
	}

	private double textStart(Document panel, String label) {
		return Double.parseDouble(findText(panel, label).getAttribute("x"));
	}

	/** Every text of a panel read as one sentence, no-break spaces read as spaces. */
	private String sentence(String svg) throws Exception {
		StringBuilder sentence = new StringBuilder();
		for (Element text : elements(parse(svg), "text")) {
			sentence.append(text.getTextContent().trim()).append(' ');
		}
		return sentence.toString().replace(NBSP, " ").replaceAll("\\s+", " ").trim();
	}

	/** Top of the lowest rule of a given thickness, the medium rule closing the nutrients for instance. */
	private double lowestRuleTop(List<Element> rects, double height) {
		double lowest = -1d;
		for (Element rect : rects) {
			if (Math.abs(Double.parseDouble(rect.getAttribute("height")) - height) < TOLERANCE) {
				lowest = Math.max(lowest, Double.parseDouble(rect.getAttribute("y")));
			}
		}
		return lowest;
	}

	private double y(Element text) {
		return Double.parseDouble(text.getAttribute("y"));
	}

	private Element findTextContaining(Document panel, String part) {
		for (Element text : elements(panel, "text")) {
			if (text.getTextContent().contains(part)) {
				return text;
			}
		}
		throw new AssertionError("No text containing " + part);
	}

	private Element findText(Document panel, String startsWith) {
		for (Element text : elements(panel, "text")) {
			if (text.getTextContent().startsWith(startsWith)) {
				return text;
			}
		}
		throw new AssertionError("No text starting with " + startsWith);
	}

	private int countByHeight(List<Element> rects, double height) {
		int count = 0;
		for (Element rect : rects) {
			if (Math.abs(Double.parseDouble(rect.getAttribute("height")) - height) < 0.001d) {
				count++;
			}
		}
		return count;
	}

	/** Same count, the frame left out: its sides are as thick as a Canadian hairline. */
	private int countRulesByHeight(List<Element> rects, double height) {
		List<Element> rules = new ArrayList<>();
		for (Element rect : rects) {
			if (Double.parseDouble(rect.getAttribute("x")) > 0d) {
				rules.add(rect);
			}
		}
		return countByHeight(rules, height);
	}

	private List<Element> elements(Document panel, String tagName) {
		NodeList nodes = panel.getElementsByTagName(tagName);
		List<Element> elements = new ArrayList<>();
		for (int i = 0; i < nodes.getLength(); i++) {
			elements.add((Element) nodes.item(i));
		}
		return elements;
	}

	private Document render() throws Exception {
		return parse(renderToString());
	}

	private Document parse(String svg) throws Exception {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setNamespaceAware(false);
		return factory.newDocumentBuilder().parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
	}

	/** Width of the left band of a tabular panel, read from the hairline closing its title, which spans the band. */
	private double tabularLeftBand(List<Element> rects) {
		for (Element rect : rects) {
			if ((Double.parseDouble(rect.getAttribute("x")) == 0d) && (Math.abs(Double.parseDouble(rect.getAttribute("height")) - HAIRLINE) < TOLERANCE)) {
				return Double.parseDouble(rect.getAttribute("width"));
			}
		}
		throw new AssertionError("The left band of the tabular panel has no hairline under its title");
	}

	/** Width of one column of nutrients of a tabular panel, what the left band and the footnote leave of the panel. */
	private double tabularColumnWidth(List<Element> rects) {
		return (TABULAR_WIDTH - tabularLeftBand(rects) - TABULAR_FOOT_WIDTH) / 2;
	}

	private String renderToString() throws Exception {
		return renderToString(standardPanel());
	}

	private String renderToString(NutritionFactsData data) throws Exception {
		return renderToString(VERTICAL_TEMPLATE, data);
	}

	private String renderToString(String templateName, NutritionFactsData data) throws Exception {
		java.io.StringWriter writer = new java.io.StringWriter();
		configuration.getTemplate(templateName, Locale.US).process(Map.of(MODEL_KEY, data), writer);
		return writer.toString();
	}

	private NutritionFactsData standardPanel() {
		return panelData(line("FAT", "Total Fat", "8g", "10%", 1, true), line("FASAT", "Saturated Fat", "1g", "5%", 2, false),
				line("FATRN", "Trans Fat", "0g", null, 2, false), line("CHOL-", "Cholesterol", "0mg", "0%", 1, true),
				line("NA", "Sodium", "160mg", "7%", 1, true), line("CHO-", "Total Carbohydrate", "37g", "13%", 1, true),
				line("FIBTG", "Dietary Fiber", "4g", "14%", 2, false), line("SUGAR", "Total Sugars", "12g", null, 2, false),
				line("SUGAD", "Added Sugars", "10g", "20%", 3, false), line("PRO-", "Protein", "3g", null, 1, true));
	}

	private NutritionFactsData panelData(NutritionFactsLine... nutrients) {
		return new NutritionFactsData("vertical", "US", new NutritionFactsServing("8", "2/3 cup (55g)"),
				line("US_ENER-E14", "Calories", "230", null, 1, true), List.of(nutrients),
				List.of(line("VITD-", "Vitamin D", "2mcg", "10%", 1, false), line("CA", "Calcium", "260mg", "20%", 1, false),
						line("FE", "Iron", "8mg", "45%", 1, false), line("K", "Potassium", "235mg", "6%", 1, false)),
				List.of(), FOOTNOTE,
				"Not a significant source of other nutrients.", panelLabels(), NutritionFactsTranslation.none());
	}

	/** A US panel with the wordings the FDA gives the linear format, Includes Added Sugars embedding its amount. */
	private NutritionFactsData usLinearPanel() {
		Map<String, String> labels = panelLabels();
		labels.put("servingsShort", "Servings:");
		labels.put("servingSizeShort", "Serv. size:");
		List<NutritionFactsLine> nutrients = List.of(line("FAT", "Total Fat", "8g", "10%", 1, true), line("FASAT", "Saturated Fat", "1g", "5%", 2, false),
				line("CHO-", "Total Carbohydrate", "Total Carb.", "37g", "13%", 1, true), line("SUGAR", "Total Sugars", "12g", null, 2, false),
				new NutritionFactsLine("SUGAD", "Includes 10g Added Sugars", "Incl. 10g Added Sugars", "Includes Added Sugars", "Incl. Added Sugars",
						"10g", null, "20%", null, 3, false, true, true, false, false));
		NutritionFactsData standard = panelData();
		return new NutritionFactsData("linear", "US", standard.serving(), standard.calories(), nutrients, standard.micronutrients(), List.of(),
				FOOTNOTE, "", labels, NutritionFactsTranslation.none());
	}

	/** A US panel worded as the tabular display for small packages needs it, abbreviations included. */
	private NutritionFactsData usSmallTabularPanel() {
		List<NutritionFactsLine> nutrients = List.of(line("FAT", "Total Fat", "8g", "10%", 1, true),
				line("FASAT", "Saturated Fat", "Sat. Fat", "1g", "5%", 2, false), line("FATRN", "Trans Fat", "0g", null, 2, false),
				line("CHOL-", "Cholesterol", "Cholest.", "0mg", "0%", 1, true), line("NA", "Sodium", "160mg", "7%", 1, true),
				line("CHO-", "Total Carbohydrate", "Total Carb.", "37g", "13%", 1, true),
				line("FIBTG", "Dietary Fiber", "Fiber", "4g", "14%", 2, false), line("SUGAR", "Total Sugars", "12g", null, 2, false),
				new NutritionFactsLine("SUGAD", "Includes 10g Added Sugars", "Incl. 10g Added Sugars", "Includes Added Sugars", "Incl. Added Sugars",
						"10g", null, "20%", null, 3, false, true, true, false, false),
				line("PRO-", "Protein", "3g", null, 1, true));
		NutritionFactsData standard = panelData();
		return new NutritionFactsData("tabularSmall", "US", standard.serving(), standard.calories(), nutrients, standard.micronutrients(),
				List.of(), FOOTNOTE, "", panelLabels(), NutritionFactsTranslation.none());
	}

	private double fontSize(Element text) {
		return Double.parseDouble(text.getAttribute("font-size"));
	}

	private Map<String, String> panelLabels() {
		Map<String, String> labels = new LinkedHashMap<>();
		labels.put("title", "Nutrition Facts");
		labels.put("servingsPerContainer", "servings per container");
		labels.put("servingSize", "Serving size");
		labels.put("amountPerServing", "Amount per serving");
		labels.put("amountPerServingShort", "Amount/serving");
		labels.put("dailyValue", "% Daily Value*");
		labels.put("perServing", "Per serving");
		labels.put("perContainer", "Per container");
		labels.put("dailyValueSuffix", "DV");
		labels.put("italicWord", "Trans");
		return labels;
	}

	private NutritionFactsLine line(String nutCode, String label, String value, String dailyValue, int indentLevel, boolean bold) {
		return line(nutCode, label, value, dailyValue, indentLevel, bold, false);
	}

	private NutritionFactsLine line(String nutCode, String label, String value, String dailyValue, int indentLevel, boolean bold,
			boolean sharedDailyValue) {
		return line(nutCode, label, value, dailyValue, indentLevel, bold, sharedDailyValue, false);
	}

	private NutritionFactsLine line(String nutCode, String label, String value, String dailyValue, int indentLevel, boolean bold,
			boolean sharedDailyValue, boolean supplemental) {
		return line(nutCode, label, value, dailyValue, indentLevel, bold, sharedDailyValue, supplemental, value, dailyValue);
	}

	private NutritionFactsLine line(String nutCode, String label, String value, String dailyValue, int indentLevel, boolean bold,
			boolean sharedDailyValue, boolean supplemental, String valuePerContainer, String dailyValuePerContainer) {
		return new NutritionFactsLine(nutCode, label, label, label, label, value, valuePerContainer, dailyValue, dailyValuePerContainer,
				indentLevel, bold, dailyValue != null, false, sharedDailyValue, supplemental);
	}

	/** A line whose abbreviated wording differs from its full one, "Total Carb.". */
	private NutritionFactsLine line(String nutCode, String label, String abbreviation, String value, String dailyValue, int indentLevel,
			boolean bold) {
		return new NutritionFactsLine(nutCode, label, abbreviation, label, abbreviation, value, value, dailyValue, dailyValue, indentLevel, bold,
				dailyValue != null, false, false, false);
	}

}
