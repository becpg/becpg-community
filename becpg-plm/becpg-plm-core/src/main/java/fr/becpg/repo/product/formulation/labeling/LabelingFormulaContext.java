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
 * You should have received a copy of the GNU Lesser General Public License along with beCPG. If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.repo.product.formulation.labeling;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.Format;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.springframework.expression.Expression;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.extensions.surf.util.I18NUtil;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.model.ReportModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.formulation.spel.SpelFormulaContext;
import fr.becpg.repo.formulation.spel.SpelFormulaService;
import fr.becpg.repo.formulation.spel.SpelHelper;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.MLTextHelper;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.constraints.LabelingRuleType;
import fr.becpg.repo.product.data.constraints.PlaceOfActivityTypeCode;
import fr.becpg.repo.product.data.ing.CompositeLabeling;
import fr.becpg.repo.product.data.ing.IngItem;
import fr.becpg.repo.product.data.ing.IngTypeItem;
import fr.becpg.repo.product.data.ing.LabelingComponent;
import fr.becpg.repo.product.data.meat.MeatType;
import fr.becpg.repo.product.data.spel.LabelingFormulaFilterContext;
import fr.becpg.repo.product.formulation.nutrient.RegulationFormulationHelper;
import fr.becpg.repo.product.formulation.nutrient.facts.NutritionFactsData;
import fr.becpg.repo.product.formulation.nutrient.facts.NutritionFactsDataBuilder;
import fr.becpg.repo.product.formulation.nutrient.facts.NutritionFactsOptions;
import fr.becpg.repo.product.formulation.nutrient.facts.NutritionFactsPanelFormats;
import fr.becpg.repo.product.helper.AllergenHelper;
import fr.becpg.repo.product.helper.ReportLocaleHelper;
import fr.becpg.repo.regulatory.RequirementDataType;
import fr.becpg.repo.regulatory.RequirementListDataItem;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;
import fr.becpg.repo.score.marking.FrontOfPackMarkingService;
import fr.becpg.repo.score.marking.RenderedScoreMarking;
import fr.becpg.repo.score.marking.ScoreMarkingRenderer;
import fr.becpg.repo.template.BeCPGTemplateRenderService;

/**
 * <p>
 * LabelingFormulaContext class.
 * </p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
public class LabelingFormulaContext extends RuleParser implements SpelFormulaContext<ProductData> {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(LabelingFormulaContext.class);

	/** Constant <code>DEFAULT_RATIO</code> */
	public static final BigDecimal DEFAULT_RATIO = BigDecimal.valueOf(1d);

	/** Constant <code>PRECISION_RATIO=16</code> */
	private static final int PRECISION_RATIO = 16;
	/** Constant <code>PRECISION</code> */
	public static final MathContext PRECISION = new MathContext(PRECISION_RATIO, RoundingMode.HALF_UP);

	/** Constant <code>ALLERGEN_DETECTION_PATTERN</code> */
	public static final Pattern ALLERGEN_DETECTION_PATTERN = Pattern.compile(
			"(<\\s*up[^>]*>.*?<\\s*/\\s*up>|<\\s*b[^>]*>.*?<\\s*/\\s*b>|<\\s*u[^>]*>.*?<\\s*/\\s*u>|<\\s*i[^>]*>.*?<\\s*/\\s*i>|[A-Z]{4,}|\\p{Lu}{4,})");

	/** Argument index of the quantity in a labeling table row format: {@code {1}} */
	private static final int QTY_ARGUMENT_INDEX = 1;
	/** Argument index of the quantity after yield in a labeling table row format: {@code {4}} */
	private static final int QTY_WITH_YIELD_ARGUMENT_INDEX = 4;

	/** Constant <code>UNSUPPORTED_ING_TYPE="Unsupported ing type. Name: %s"</code> */
	private static final String UNSUPPORTED_ING_TYPE = "Unsupported ing type. Name: %s";
	/** Constant <code>REMOVING_NULL_QTY="Removing ing with qty of 0: %s"</code> */
	private static final String REMOVING_NULL_QTY = "Removing ing with qty of 0: %s";

	private CompositeLabeling lblCompositeContext;

	private CompositeLabeling mergedLblCompositeContext;

	private final AssociationService associationService;

	private final AlfrescoRepository<RepositoryEntity> alfrescoRepository;

	private final SpelFormulaService formulaService;

	private List<RequirementListDataItem> errors = new ArrayList<>();

	private Map<Locale, Set<String>> detectedAllergensByLocale = new HashMap<>();

	private Map<NodeRef, Double> allergens = new HashMap<>();
	private Map<NodeRef, Double> allAllergens = new HashMap<>();
	private Map<NodeRef, Double> inVolAllergens = new HashMap<>();
	private Map<NodeRef, Double> allInVolAllergens = new HashMap<>();
	private Map<NodeRef, Double> inVolAllergensProcess = new HashMap<>();
	private Map<NodeRef, Double> allInVolAllergensProcess = new HashMap<>();
	private Map<NodeRef, Double> inVolAllergensRawMaterial = new HashMap<>();
	private Map<NodeRef, Double> allInVolAllergensRawMaterial = new HashMap<>();

	private Set<FootNoteRule> footNotes = new HashSet<>();

	private Set<NodeRef> toApplyThresholdItems = new HashSet<>();

	/** Name under which the labeling context itself is exposed to a template. */
	private static final String MODEL_CONTEXT = "ctx";

	/** Name under which the formulated product is exposed to a template. */
	private static final String MODEL_ENTITY = "entity";

	private static final String DEFAULT_NUTRITION_FACTS_FORMAT = "vertical";

	private final BeCPGTemplateRenderService templateRenderService;

	private final NutritionFactsDataBuilder nutritionFactsDataBuilder;

	/**
	 * A formulation renders one panel per locale and possibly several Render rules ask for the same
	 * one, so the model is built once per format, regulation and locale.
	 */
	private final Map<String, NutritionFactsData> nutritionFactsCache = new HashMap<>();

	private String nutritionFactsFormat = DEFAULT_NUTRITION_FACTS_FORMAT;

	private boolean nutritionFactsShowOptional = false;

	private ScoreMarkingRenderer scoreMarkingRenderer;

	private FrontOfPackMarkingService frontOfPackMarkingService;

	// Spel variable
	private Locale locale;

	// Spel variable
	private ProductData entity;

	/**
	 * <p>
	 * Getter for the field <code>locale</code>.
	 * </p>
	 *
	 * @return a {@link java.util.Locale} object.
	 */
	public Locale getLocale() {
		return locale;
	}

	/**
	 * <p>
	 * Setter for the field <code>locale</code>.
	 * </p>
	 *
	 * @param locale
	 *            a {@link java.util.Locale} object.
	 */
	public void setLocale(Locale locale) {
		this.locale = locale;
	}

	/**
	 * {@inheritDoc}
	 *
	 * <p>
	 * Getter for the field <code>entity</code>.
	 * </p>
	 */
	@Override
	public ProductData getEntity() {
		return entity;
	}

	/**
	 * {@inheritDoc}
	 *
	 * <p>
	 * Setter for the field <code>entity</code>.
	 * </p>
	 */
	@Override
	public void setEntity(ProductData entity) {
		this.entity = entity;
	}

	/**
	 * <p>
	 * Getter for the field <code>errors</code>.
	 * </p>
	 *
	 * @return a {@link java.util.List} object.
	 */
	public List<RequirementListDataItem> getErrors() {
		return errors;
	}

	/**
	 * <p>
	 * Setter for the field <code>errors</code>.
	 * </p>
	 *
	 * @param errors
	 *            a {@link java.util.List} object.
	 */
	public void setErrors(List<RequirementListDataItem> errors) {
		this.errors = errors;
	}

	/**
	 * <p>
	 * Getter for the field <code>allergens</code>.
	 * </p>
	 *
	 * @return a {@link java.util.Set} object.
	 */
	public Map<NodeRef, Double> getAllergens() {
		return allergens;
	}

	/**
	 * <p>
	 * Getter for the field <code>allAllergens</code>.
	 * </p>
	 *
	 * @return a {@link java.util.Set} object.
	 */
	public Map<NodeRef, Double> getAllAllergens() {
		return allAllergens;
	}

	/**
	 * <p>addAllergens.</p>
	 *
	 * @param toAdd a {@link java.util.List} object
	 */
	public void addAllergens(List<NodeRef> toAdd) {
		if (toAdd != null) {
			toAdd.forEach(a -> allergens.putIfAbsent(a, null));
		}
	}

	/**
	 * <p>
	 * Getter for the field <code>inVolAllergens</code>.
	 * </p>
	 *
	 * @return a {@link java.util.Set} object.
	 */
	public Map<NodeRef, Double> getInVolAllergens() {
		return inVolAllergens;
	}

	/**
	 * <p>
	 * Getter for the field <code>allInVolAllergens</code>.
	 * </p>
	 *
	 * @return a {@link java.util.Set} object.
	 */
	public Map<NodeRef, Double> getAllInVolAllergens() {
		return allInVolAllergens;
	}

	/**
	 * <p>addInVolAllergens.</p>
	 *
	 * @param toAdd a {@link java.util.List} object
	 */
	public void addInVolAllergens(List<NodeRef> toAdd) {
		if (toAdd != null) {
			toAdd.forEach(a -> inVolAllergens.putIfAbsent(a, null));
		}
	}

	/**
	 * <p>
	 * Getter for the field <code>inVolAllergensProcess</code>.
	 * </p>
	 *
	 * @return a {@link java.util.Set} object.
	 */
	public Map<NodeRef, Double> getInVolAllergensProcess() {
		return inVolAllergensProcess;
	}

	/**
	 * <p>
	 * Getter for the field <code>allInVolAllergensProcess</code>.
	 * </p>
	 *
	 * @return a {@link java.util.Set} object.
	 */
	public Map<NodeRef, Double> getAllInVolAllergensProcess() {
		return allInVolAllergensProcess;
	}

	/**
	 * <p>addInVolAllergensProcess.</p>
	 *
	 * @param toAdd a {@link java.util.List} object
	 */
	public void addInVolAllergensProcess(List<NodeRef> toAdd) {
		if (toAdd != null) {
			toAdd.forEach(a -> inVolAllergensProcess.putIfAbsent(a, null));
		}
	}

	/**
	 * <p>
	 * Getter for the field <code>inVolAllergensRawMaterial</code>.
	 * </p>
	 *
	 * @return a {@link java.util.Set} object.
	 */
	public Map<NodeRef, Double> getInVolAllergensRawMaterial() {
		return inVolAllergensRawMaterial;
	}

	/**
	 * <p>
	 * Getter for the field <code>allInVolAllergensRawMaterial</code>.
	 * </p>
	 *
	 * @return a {@link java.util.Set} object.
	 */
	public Map<NodeRef, Double> getAllInVolAllergensRawMaterial() {
		return allInVolAllergensRawMaterial;
	}

	/**
	 * <p>addInVolAllergensRawMaterial.</p>
	 *
	 * @param toAdd a {@link java.util.List} object
	 */
	public void addInVolAllergensRawMaterial(List<NodeRef> toAdd) {
		if (toAdd != null) {
			toAdd.forEach(a -> inVolAllergensRawMaterial.putIfAbsent(a, null));
		}
	}

	/**
	 * <p>
	 * getCompositeLabeling.
	 * </p>
	 *
	 * @return a {@link fr.becpg.repo.product.data.ing.CompositeLabeling}
	 *         object.
	 */
	public CompositeLabeling getCompositeLabeling() {
		return lblCompositeContext;
	}

	/**
	 * <p>Getter for the field <code>footNotes</code>.</p>
	 *
	 * @return a {@link java.util.Set} object
	 */
	public Set<FootNoteRule> getFootNotes() {
		return footNotes;
	}

	/**
	 * <p>
	 * Getter for the field <code>toApplyThresholdItems</code>.
	 * </p>
	 *
	 * @return a {@link java.util.Set} object.
	 */
	public Set<NodeRef> getToApplyThresholdItems() {
		return toApplyThresholdItems;
	}

	/**
	 * <p>
	 * setCompositeLabeling.
	 * </p>
	 *
	 * @param compositeLabeling
	 *            a {@link fr.becpg.repo.product.data.ing.CompositeLabeling}
	 *            object.
	 */
	public void setCompositeLabeling(CompositeLabeling compositeLabeling) {
		this.lblCompositeContext = compositeLabeling;
	}

	/**
	 * <p>
	 * Getter for the field <code>mergedLblCompositeContext</code>.
	 * </p>
	 *
	 * @return a {@link fr.becpg.repo.product.data.ing.CompositeLabeling}
	 *         object.
	 */
	public CompositeLabeling getMergedLblCompositeContext() {
		return mergedLblCompositeContext;
	}

	/**
	 * <p>
	 * Setter for the field <code>mergedLblCompositeContext</code>.
	 * </p>
	 *
	 * @param mergedLblCompositeContext
	 *            a {@link fr.becpg.repo.product.data.ing.CompositeLabeling}
	 *            object.
	 */
	public void setMergedLblCompositeContext(CompositeLabeling mergedLblCompositeContext) {
		this.mergedLblCompositeContext = mergedLblCompositeContext;
	}

	/**
	 * <p>
	 * Constructor for LabelingFormulaContext.
	 * </p>
	 *
	 * @param mlNodeService
	 *            a {@link org.alfresco.service.cmr.repository.NodeService}
	 *            object.
	 * @param associationService
	 *            a {@link fr.becpg.repo.helper.AssociationService} object.
	 * @param alfrescoRepository
	 *            a {@link fr.becpg.repo.repository.AlfrescoRepository} object.
	 * @param formulaService a {@link fr.becpg.repo.formulation.spel.SpelFormulaService} object
	 * @param templateRenderService a {@link fr.becpg.repo.template.BeCPGTemplateRenderService} object
	 * @param nutritionFactsDataBuilder a {@link fr.becpg.repo.product.formulation.nutrient.facts.NutritionFactsDataBuilder} object
	 */
	public LabelingFormulaContext(NodeService mlNodeService, AssociationService associationService,
			AlfrescoRepository<RepositoryEntity> alfrescoRepository, SpelFormulaService formulaService,
			BeCPGTemplateRenderService templateRenderService, NutritionFactsDataBuilder nutritionFactsDataBuilder) {
		super(mlNodeService);
		this.alfrescoRepository = alfrescoRepository;
		this.associationService = associationService;
		this.formulaService = formulaService;
		this.templateRenderService = templateRenderService;
		this.nutritionFactsDataBuilder = nutritionFactsDataBuilder;
	}

	/**
	 * <p>Renders a template, the labeling context being available to it as {@code ctx} so that a
	 * template can call back into {@code render()} or {@code renderAllergens()}.</p>
	 *
	 * @param templateName a {@link java.lang.String} object
	 * @return a {@link java.lang.String} object
	 */
	public String renderTemplate(String templateName) {
		return renderTemplate(templateName, Collections.emptyMap());
	}

	/**
	 * <p>Renders a template with extra variables merged into its model.</p>
	 *
	 * @param templateName a {@link java.lang.String} object
	 * @param extraModel a {@link java.util.Map} object
	 * @return a {@link java.lang.String} object
	 */
	public String renderTemplate(String templateName, Map<String, Object> extraModel) {
		Map<String, Object> model = new HashMap<>(extraModel);
		model.put(MODEL_CONTEXT, this);
		model.put(MODEL_ENTITY, getEntity());
		return templateRenderService.render(templateName, I18NUtil.getLocale(), model);
	}

	/**
	 * <p>Renders the regulatory nutrition facts panel as inline SVG, for the regulation the current
	 * locale belongs to.</p>
	 *
	 * @param format a {@link java.lang.String} object, the panel format code such as "vertical"
	 * @return a {@link java.lang.String} object
	 */
	public String renderNutritionFacts(String format) {
		return renderNutritionFacts(format, null);
	}

	/**
	 * <p>Renders the regulatory nutrition facts panel as inline SVG.</p>
	 *
	 * @param format a {@link java.lang.String} object, the panel format code such as "vertical",
	 *            suffixed with "Bilingual" for a panel stating both official languages
	 * @param regulationKey a {@link java.lang.String} object, overrides the regulation of the locale
	 * @return a {@link java.lang.String} object
	 */
	public String renderNutritionFacts(String format, String regulationKey) {

		String panelFormat = (format != null) && !format.isBlank() ? format : nutritionFactsFormat;
		Locale locale = I18NUtil.getLocale();

		NutritionFactsData nutritionFacts = nutritionFactsCache.computeIfAbsent(nutritionFactsCacheKey(panelFormat, regulationKey, locale),
				key -> buildNutritionFacts(panelFormat, regulationKey, locale));

		return renderTemplate(NutritionFactsPanelFormats.templateName(panelFormat), Map.of(NutritionFactsPanelFormats.MODEL_NUTRITION_FACTS, nutritionFacts));
	}

	/**
	 * <p>Renders the regulatory marking of a score of the product as inline SVG, "MTL" giving the
	 * traffic lights. The marking is drawn from the score list, as the previous formulation left
	 * it: a score computed after the labeling shows on the next formulation.</p>
	 *
	 * @param code a {@link java.lang.String} object, the score code
	 * @return a {@link java.lang.String} object, empty when the product has no such score or no template draws it
	 */
	public String renderScore(String code) {
		if (scoreMarkingRenderer == null) {
			return "";
		}
		return scoreMarkingRenderer.renderScore(getEntity().getRegulatoryScoreList(), code, I18NUtil.getLocale()).map(RenderedScoreMarking::svg).orElse("");
	}

	/**
	 * <p>Renders the UK front of pack marking of the product as inline SVG, as the technical sheet
	 * prints it: amounts per serving, colours of the Multiple Traffic Lights score.</p>
	 *
	 * @return a {@link java.lang.String} object, empty without a Multiple Traffic Lights score or a serving size
	 */
	public String renderFrontOfPack() {
		if (frontOfPackMarkingService == null) {
			return "";
		}
		return frontOfPackMarkingService.render(getEntity(), I18NUtil.getLocale()).map(RenderedScoreMarking::svg).orElse("");
	}

	/**
	 * <p>Setter for the services drawing the score markings, which a context built outside the
	 * labeling formulation can do without.</p>
	 *
	 * @param scoreMarkingRenderer a {@link fr.becpg.repo.score.marking.ScoreMarkingRenderer} object
	 * @param frontOfPackMarkingService a {@link fr.becpg.repo.score.marking.FrontOfPackMarkingService} object
	 */
	public void setScoreMarkingServices(ScoreMarkingRenderer scoreMarkingRenderer, FrontOfPackMarkingService frontOfPackMarkingService) {
		this.scoreMarkingRenderer = scoreMarkingRenderer;
		this.frontOfPackMarkingService = frontOfPackMarkingService;
	}

	/**
	 * <p>Setter for the field <code>nutritionFactsFormat</code>, the panel format a Render rule uses
	 * when it does not name one itself.</p>
	 *
	 * @param nutritionFactsFormat a {@link java.lang.String} object
	 */
	public void setNutritionFactsFormat(String nutritionFactsFormat) {
		this.nutritionFactsFormat = nutritionFactsFormat;
	}

	/**
	 * <p>Setter for the field <code>nutritionFactsShowOptional</code>, whether the panel carries the
	 * nutrients the regulation allows but does not require. The panel carries them anyway when the
	 * product asks its reports for them, through the report parameter the technical sheet reads.</p>
	 *
	 * @param nutritionFactsShowOptional a boolean
	 */
	public void setNutritionFactsShowOptional(boolean nutritionFactsShowOptional) {
		this.nutritionFactsShowOptional = nutritionFactsShowOptional;
	}

	private NutritionFactsData buildNutritionFacts(String format, String regulationKey, Locale locale) {
		String regulation = (regulationKey != null) && !regulationKey.isBlank() ? regulationKey
				: RegulationFormulationHelper.getLocalKey(locale);
		NutritionFactsOptions options = NutritionFactsPanelFormats.options(regulation, format, nutritionFactsShowOptional || showsOptionalNutrients());
		return nutritionFactsDataBuilder.build(getEntity(), locale, format, options);
	}

	/** Tells whether the product asks its reports for the nutrients the regulation merely authorises. */
	private boolean showsOptionalNutrients() {
		NodeRef entityNodeRef = getEntity().getNodeRef();
		if ((entityNodeRef == null) || !mlNodeService.exists(entityNodeRef)) {
			return false;
		}
		return NutritionFactsPanelFormats.hasReportParameter(mlNodeService.getProperty(entityNodeRef, ReportModel.PROP_REPORT_PARAMETERS),
				NutritionFactsPanelFormats.SHOW_OPTIONAL_NUTRIENTS_PARAMETER);
	}

	private String nutritionFactsCacheKey(String format, String regulationKey, Locale locale) {
		return format + "|" + regulationKey + "|" + locale;
	}

	/**
	 *
	 * Supported tag <b>bold</b> <u>underline</u> <i>italic</i>
	 * <up>uppercase</up> <lo>lowercase</lo> <ca>capitalize</ca>
	 *
	 * i,u, b are html tag and will be print as it into label up, lo, ca will
	 * replace containing text with transformed text value and remove tag ca
	 * will be the first transformation appended then lo then up.
	 *
	 * For exemple if you define detailsDefaultFormat = "<ca>{0}</ca>
	 * (<lo>{2}</lo>) and allergenReplacementPattern = "<up>$1</up>" for
	 * following labelling <ca>sugar</ca>,<ca>garniture</ca> (
	 * <lo><up>Milk</up>, <ca>Lactose</ca> (<up>Milk</up>), <ca>Sugar</ca></lo>)
	 * you will get Sugar, Garniture ( MILK, lactose (MILK), sugar)
	 *
	 *
	 */
	private static final String HTML_BREAK_LINE = "<br/>";

	/**
	 * Default format for ingredients in labeling text.
	 * Available indices:
	 * <ul>
	 * <li>{0}: Legal name</li>
	 * <li>{1}: Qty Percentage</li>
	 * <li>{2}: Detailed sub-ingredients</li>
	 * <li>{3}: Geographical Origins (LAST_PROCESSING)</li>
	 * <li>{4}: Bio Origins</li>
	 * <li>{5}: Additional Information</li>
	 * <li>{6}: Other Geographical Origins (EMPTY)</li>
	 * </ul>
	 */
	private String ingDefaultFormat = "{0} [{3}]";
	private String groupDefaultFormat = "<b>{0}:</b> {2}";
	private String groupListDefaultFormat = "<b>{0}</b>";
	private String detailsDefaultFormat = "{0} ({2}) [{3}]";
	private String ingTypeDefaultFormat = "{0}: {2} [{3}]";
	private String ingTypeSingleValueFormat = null;
	private String ingTypeDecThresholdFormat = "{0} [{3}]";
	private String subIngsDefaultFormat = "{0} ({2}) [{3}]";
	private String geoPlaceOfActivityFormat = "{0}: {1}";

	private String allergenDetailsFormat = "{0} ({2})";
	private String allergenReplacementPattern = "<b>$1</b>";

	/**
	 * Default format for HTML table rows in labeling.
	 * Available indices:
	 * <ul>
	 * <li>{0}: Label (Ingredient name)</li>
	 * <li>{1}: Qty Percentage</li>
	 * <li>{2}: Geographical Origins (LAST_PROCESSING)</li>
	 * <li>{3}: Bio Origins</li>
	 * <li>{4}: Qty Percentage with Yield</li>
	 * <li>{5}: Other Geographical Origins (EMPTY)</li>
	 * <li>{6}: Additional Information</li>
	 * </ul>
	 */
	private String htmlTableRowFormat = "<tr><td style=\"border: solid 1px; padding: 5px;\" >{0}</td>"
			+ "<td style=\"border: solid 1px;padding: 5px;\" >{2}</td>"
			+ "<td style=\"border: solid 1px;padding: 5px;\" >{3}</td>"
			+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">{1,number,0.#%}</td>"
			+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">{4,number,0.#%}</td></tr>";
	private String htmlTableHeaderFormat = "<thead><tr><th style=\"border: solid 1px; padding: 5px;\" >{0}</th>"
			+ "<th style=\"border: solid 1px;padding: 5px;\" >{2}</th>"
			+ "<th style=\"border: solid 1px;padding: 5px;\" >{3}</th>"
			+ "<th style=\"border: solid 1px;padding: 5px;text-align:center;\">{1}</th>"
			+ "<th style=\"border: solid 1px;padding: 5px;text-align:center;\">{4}</th></tr></thead>";
	private String htmlTableFooterFormat = "<tfoot><tr><th style=\"border: solid 1px; padding: 5px;\" ><b>{0}</b></th>"
			+ "<td style=\"border: solid 1px;padding: 5px;\"></td>"
			+ "<td style=\"border: solid 1px; padding: 5px;\"></td>"
			+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\"><b>{1,number,0.#%}</b></td>"
			+ "<td style=\"border: solid 1px;padding: 5px;\"></td></tr></tfoot>";

	/** Quantity columns of {@link #htmlFlatTableRowFormat}, read once per flat table rendering. */
	private DisplayedQtyColumns flatDisplayedColumns;

	/**
	 * Default format for flat HTML table rows in labeling.
	 * Available indices:
	 * <ul>
	 * <li>{0}: Label (Ingredient name)</li>
	 * <li>{1}: Qty Percentage</li>
	 * <li>{2}: Geographical Origins (LAST_PROCESSING)</li>
	 * <li>{3}: Bio Origins</li>
	 * <li>{4}: Qty Percentage with Yield</li>
	 * <li>{5}: Other Geographical Origins (EMPTY)</li>
	 * <li>{6}: Additional Information</li>
	 * </ul>
	 */
	private String htmlFlatTableRowFormat = "<tr><td style=\"border: solid 1px; padding: 5px;\" >{0}</td>"
			+ "<td style=\"border: solid 1px;padding: 5px;\" >{2}</td>"
			+ "<td style=\"border: solid 1px;padding: 5px;\" >{3}</td>"
			+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">{1,number,0.#%}</td>"
			+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">{4,number,0.#%}</td></tr>";
	private String htmlFlatTableHeaderFormat = "<thead><tr><th style=\"border: solid 1px; padding: 5px;\" >{0}</th>"
			+ "<th style=\"border: solid 1px;padding: 5px;\" >{2}</th>"
			+ "<th style=\"border: solid 1px;padding: 5px;\" >{3}</th>"
			+ "<th style=\"border: solid 1px;padding: 5px;text-align:center;\">{1}</th>"
			+ "<th style=\"border: solid 1px;padding: 5px;text-align:center;\">{4}</th></tr></thead>";
	private String htmlFlatTableFooterFormat = "<tfoot><tr><th style=\"border: solid 1px; padding: 5px;\" ><b>{0}</b></th>"
			+ "<td style=\"border: solid 1px;padding: 5px;\"></td>"
			+ "<td style=\"border: solid 1px; padding: 5px;\"></td>"
			+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\"><b>{1,number,0.#%}</b></td>"
			+ "<td style=\"border: solid 1px;padding: 5px;\"></td></tr></tfoot>";

	private String defaultSeparator = RepoConsts.LABEL_SEPARATOR;
	private String atEndSeparator = RepoConsts.LABEL_SEPARATOR;
	private String groupDefaultSeparator = RepoConsts.LABEL_SEPARATOR;
	private String ingTypeDefaultSeparator = RepoConsts.LABEL_SEPARATOR;
	private String allergensSeparator = RepoConsts.LABEL_SEPARATOR;
	private String geoOriginsSeparator = RepoConsts.LABEL_SEPARATOR;
	private String geoPlaceOfActiviySeparator = RepoConsts.LABEL_SEPARATOR;
	private String bioOriginsSeparator = RepoConsts.LABEL_SEPARATOR;
	private String additionalInformationSeparator = RepoConsts.LABEL_SEPARATOR;
	private String subIngsSeparator = RepoConsts.LABEL_SEPARATOR;
	private String footNotesLabelSeparator = HTML_BREAK_LINE;
	private String sortWithSpecificLocale = null;

	private boolean showIngCEECode = false;
	private boolean useVolume = false;
	private boolean ingsLabelingWithYield = false;
	private boolean doNotPropagateYield = false;

	private boolean uncapitalizeLegalName = false;
	private boolean shouldBreakIngType = false;
	private boolean labelingByLanguage = false;
	private boolean force100Perc = false;
	private boolean useSecondaryYield = false;
	private boolean forceKeepOrder = false;

	private Double yield = null;

	/**
	 * Use to disable allergen detection in legalName - Comma separated list of
	 * locale codes - Empty for all allergens - Wildcard (*) can be used for
	 * disable all Language
	 */
	private String disableAllergensForLocales = "";

	/**
	 * Use to completely disable allergen detection - Can be set via SPEL
	 */
	private boolean disableAllergenDetection = false;

	private Integer maxPrecision = 4;

	private Double qtyPrecisionThreshold = 1d / Math.pow(10, (double) maxPrecision + (double) 2);

	/**
	 * <p>Getter for the field <code>qtyPrecisionThreshold</code>.</p>
	 *
	 * @return a {@link java.lang.Double} object
	 */
	public Double getQtyPrecisionThreshold() {
		return qtyPrecisionThreshold;
	}

	/**
	 * <p>
	 * isShouldBreakIngType.
	 * </p>
	 *
	 * @return a boolean.
	 */
	public boolean isShouldBreakIngType() {
		return shouldBreakIngType;
	}

	/**
	 * <p>
	 * Setter for the field <code>shouldBreakIngType</code>.
	 * </p>
	 *
	 * @param shouldBreakIngType
	 *            a boolean.
	 */
	public void setShouldBreakIngType(boolean shouldBreakIngType) {
		this.shouldBreakIngType = shouldBreakIngType;
	}

	/**
	 * <p>
	 * Setter for the field <code>disableAllergensForLocales</code>.
	 * </p>
	 *
	 * @param disableAllergensForLocales
	 *            a {@link java.lang.String} object.
	 */
	public void setDisableAllergensForLocales(String disableAllergensForLocales) {
		this.disableAllergensForLocales = disableAllergensForLocales;
	}

	/**
	 * <p>
	 * Getter for the field <code>disableAllergenDetection</code>.
	 * </p>
	 *
	 * @return a boolean.
	 */
	public boolean isDisableAllergenDetection() {
		return disableAllergenDetection;
	}

	/**
	 * <p>
	 * Setter for the field <code>disableAllergenDetection</code>.
	 * </p>
	 *
	 * @param disableAllergenDetection
	 *            a boolean.
	 */
	public void setDisableAllergenDetection(boolean disableAllergenDetection) {
		this.disableAllergenDetection = disableAllergenDetection;
	}

	/**
	 * <p>
	 * Setter for the field <code>useVolume</code>.
	 * </p>
	 *
	 * @param useVolume
	 *            a boolean.
	 */
	public void setUseVolume(boolean useVolume) {
		this.useVolume = useVolume;
	}

	/**
	 * <p>
	 * Setter for the field <code>showIngCEECode</code>.
	 * </p>
	 *
	 * @param showIngCEECode
	 *            a boolean.
	 */
	public void setShowIngCEECode(boolean showIngCEECode) {
		this.showIngCEECode = showIngCEECode;
	}

	/**
	 * <p>
	 * isIngsLabelingWithYield.
	 * </p>
	 *
	 * @return a boolean.
	 */
	public boolean isIngsLabelingWithYield() {
		return ingsLabelingWithYield;
	}

	/**
	 * <p>
	 * Setter for the field <code>ingsLabelingWithYield</code>.
	 * </p>
	 *
	 * @param ingsLabelingWithYield
	 *            a boolean.
	 */
	public void setIngsLabelingWithYield(boolean ingsLabelingWithYield) {
		this.ingsLabelingWithYield = ingsLabelingWithYield;
	}

	/**
	 * <p>isDoNotPropagateYield.</p>
	 *
	 * @return a boolean
	 */
	public boolean isDoNotPropagateYield() {
		return doNotPropagateYield;
	}

	/**
	 * <p>Setter for the field <code>doNotPropagateYield</code>.</p>
	 *
	 * @param doNotPropagateYield a boolean
	 */
	public void setDoNotPropagateYield(boolean doNotPropagateYield) {
		this.doNotPropagateYield = doNotPropagateYield;
	}

	/**
	 * <p>
	 * Getter for the field <code>yield</code>.
	 * </p>
	 *
	 * @return a {@link java.lang.Double} object.
	 */
	public Double getYield() {
		return yield;
	}

	/**
	 * <p>
	 * Setter for the field <code>yield</code>.
	 * </p>
	 *
	 * @param yield
	 *            a {@link java.lang.Double} object.
	 */
	public void setYield(Double yield) {
		this.yield = yield;
		this.ingsLabelingWithYield = true;
	}

	/**
	 * <p>isUseSecondaryYield.</p>
	 *
	 * @return a boolean
	 */
	public boolean isUseSecondaryYield() {
		return useSecondaryYield;
	}

	/**
	 * <p>Setter for the field <code>useSecondaryYield</code>.</p>
	 *
	 * @param useSecondaryYield a boolean
	 */
	public void setUseSecondaryYield(boolean useSecondaryYield) {
		this.useSecondaryYield = useSecondaryYield;
	}

	/**
	 * <p>Setter for the field <code>geoPlaceOfActivityFormat</code>.</p>
	 *
	 * @param geoPlaceOfActivityFormat a {@link java.lang.String} object
	 */
	public void setGeoPlaceOfActivityFormat(String geoPlaceOfActivityFormat) {
		this.geoPlaceOfActivityFormat = geoPlaceOfActivityFormat;
	}

	/**
	 * <p>Setter for the field <code>geoPlaceOfActiviySeparator</code>.</p>
	 *
	 * @param geoPlaceOfActiviySeparator a {@link java.lang.String} object
	 */
	public void setGeoPlaceOfActiviySeparator(String geoPlaceOfActiviySeparator) {
		this.geoPlaceOfActiviySeparator = geoPlaceOfActiviySeparator;
	}

	/**
	 * <p>
	 * Setter for the field <code>ingDefaultFormat</code>.
	 * </p>
	 *
	 * @param ingDefaultFormat
	 *            a {@link java.lang.String} object.
	 */
	public void setIngDefaultFormat(String ingDefaultFormat) {
		this.ingDefaultFormat = ingDefaultFormat;
	}

	/**
	 * <p>
	 * Setter for the field <code>groupDefaultFormat</code>.
	 * </p>
	 *
	 * @param groupDefaultFormat
	 *            a {@link java.lang.String} object.
	 */
	public void setGroupDefaultFormat(String groupDefaultFormat) {
		this.groupDefaultFormat = groupDefaultFormat;
	}

	/**
	 * <p>
	 * Setter for the field <code>allergenDetailsFormat</code>.
	 * </p>
	 *
	 * @param allergenDetailsFormat
	 *            a {@link java.lang.String} object.
	 */
	public void setAllergenDetailsFormat(String allergenDetailsFormat) {
		this.allergenDetailsFormat = allergenDetailsFormat;
	}

	/**
	 * <p>
	 * Setter for the field <code>groupListDefaultFormat</code>.
	 * </p>
	 *
	 * @param groupListDefaultFormat
	 *            a {@link java.lang.String} object.
	 */
	public void setGroupListDefaultFormat(String groupListDefaultFormat) {
		this.groupListDefaultFormat = groupListDefaultFormat;
	}

	/**
	 * <p>
	 * Setter for the field <code>uncapitalizeLegalName</code>.
	 * </p>
	 *
	 * @param uncapitalizeLegalName
	 *            a boolean.
	 */
	public void setUncapitalizeLegalName(boolean uncapitalizeLegalName) {
		this.uncapitalizeLegalName = uncapitalizeLegalName;
	}

	/**
	 * <p>
	 * Setter for the field <code>detailsDefaultFormat</code>.
	 * </p>
	 *
	 * @param detailsDefaultFormat
	 *            a {@link java.lang.String} object.
	 */
	public void setDetailsDefaultFormat(String detailsDefaultFormat) {
		this.detailsDefaultFormat = detailsDefaultFormat;
	}

	/**
	 * <p>
	 * Setter for the field <code>ingTypeDefaultFormat</code>.
	 * </p>
	 *
	 * @param ingTypeDefaultFormat
	 *            a {@link java.lang.String} object.
	 */
	public void setIngTypeDefaultFormat(String ingTypeDefaultFormat) {
		this.ingTypeDefaultFormat = ingTypeDefaultFormat;
	}

	/**
	 * <p>Setter for the field <code>ingTypeSingleValueFormat</code>.</p>
	 *
	 * @param ingTypeSingleValueFormat a {@link java.lang.String} object
	 */
	public void setIngTypeSingleValueFormat(String ingTypeSingleValueFormat) {
		this.ingTypeSingleValueFormat = ingTypeSingleValueFormat;
	}

	/**
	 * <p>
	 * Setter for the field <code>subIngsDefaultFormat</code>.
	 * </p>
	 *
	 * @param subIngsDefaultFormat
	 *            a {@link java.lang.String} object.
	 */
	public void setSubIngsDefaultFormat(String subIngsDefaultFormat) {
		this.subIngsDefaultFormat = subIngsDefaultFormat;
	}

	/**
	 * <p>
	 * Setter for the field <code>htmlTableRowFormat</code>.
	 * </p>
	 *
	 * @param htmlTableRowFormat
	 *            a {@link java.lang.String} object.
	 */
	public void setHtmlTableRowFormat(String htmlTableRowFormat) {
		this.htmlTableRowFormat = htmlTableRowFormat;
	}

	/**
	 * <p>Setter for the field <code>htmlTableHeaderFormat</code>.</p>
	 *
	 * @param htmlTableHeaderFormat a {@link java.lang.String} object
	 */
	public void setHtmlTableHeaderFormat(String htmlTableHeaderFormat) {
		this.htmlTableHeaderFormat = htmlTableHeaderFormat;
	}

	/**
	 * <p>Setter for the field <code>htmlTableFooterFormat</code>.</p>
	 *
	 * @param htmlTableFooterFormat a {@link java.lang.String} object
	 */
	public void setHtmlTableFooterFormat(String htmlTableFooterFormat) {
		this.htmlTableFooterFormat = htmlTableFooterFormat;
	}

	/**
	 * <p>Setter for the field <code>htmlFlatTableRowFormat</code>.</p>
	 *
	 * @param htmlFlatTableRowFormat a {@link java.lang.String} object
	 */
	public void setHtmlFlatTableRowFormat(String htmlFlatTableRowFormat) {
		this.htmlFlatTableRowFormat = htmlFlatTableRowFormat;
	}

	/**
	 * <p>Setter for the field <code>htmlFlatTableHeaderFormat</code>.</p>
	 *
	 * @param htmlFlatTableHeaderFormat a {@link java.lang.String} object
	 */
	public void setHtmlFlatTableHeaderFormat(String htmlFlatTableHeaderFormat) {
		this.htmlFlatTableHeaderFormat = htmlFlatTableHeaderFormat;
	}

	/**
	 * <p>Setter for the field <code>htmlFlatTableFooterFormat</code>.</p>
	 *
	 * @param htmlFlatTableFooterFormat a {@link java.lang.String} object
	 */
	public void setHtmlFlatTableFooterFormat(String htmlFlatTableFooterFormat) {
		this.htmlFlatTableFooterFormat = htmlFlatTableFooterFormat;
	}

	/**
	 * <p>
	 * Setter for the field <code>ingTypeDecThresholdFormat</code>.
	 * </p>
	 *
	 * @param ingTypeDecThresholdFormat
	 *            a {@link java.lang.String} object.
	 */
	public void setIngTypeDecThresholdFormat(String ingTypeDecThresholdFormat) {
		this.ingTypeDecThresholdFormat = ingTypeDecThresholdFormat;
	}

	/**
	 * <p>
	 * Setter for the field <code>defaultSeparator</code>.
	 * </p>
	 *
	 * @param defaultSeparator
	 *            a {@link java.lang.String} object.
	 */
	public void setDefaultSeparator(String defaultSeparator) {
		this.defaultSeparator = defaultSeparator;
	}

	/**
	 * <p>
	 * Setter for the field <code>atEndSeparator</code>.
	 * </p>
	 *
	 * @param atEndSeparator
	 *            a {@link java.lang.String} object.
	 */
	public void setAtEndSeparator(String atEndSeparator) {
		this.atEndSeparator = atEndSeparator;
	}

	/**
	 * <p>
	 * Setter for the field <code>groupDefaultSeparator</code>.
	 * </p>
	 *
	 * @param groupDefaultSeparator
	 *            a {@link java.lang.String} object.
	 */
	public void setGroupDefaultSeparator(String groupDefaultSeparator) {
		this.groupDefaultSeparator = groupDefaultSeparator;
	}

	/**
	 * <p>
	 * Setter for the field <code>ingTypeDefaultSeparator</code>.
	 * </p>
	 *
	 * @param ingTypeDefaultSeparator
	 *            a {@link java.lang.String} object.
	 */
	public void setIngTypeDefaultSeparator(String ingTypeDefaultSeparator) {
		this.ingTypeDefaultSeparator = ingTypeDefaultSeparator;
	}

	/**
	 * <p>
	 * Setter for the field <code>allergensSeparator</code>.
	 * </p>
	 *
	 * @param allergensSeparator
	 *            a {@link java.lang.String} object.
	 */
	public void setAllergensSeparator(String allergensSeparator) {
		this.allergensSeparator = allergensSeparator;
	}

	/**
	 * <p>
	 * Setter for the field <code>subIngsSeparator</code>.
	 * </p>
	 *
	 * @param subIngsSeparator
	 *            a {@link java.lang.String} object.
	 */
	public void setSubIngsSeparator(String subIngsSeparator) {
		this.subIngsSeparator = subIngsSeparator;
	}

	/**
	 * <p>
	 * Setter for the field <code>geoOriginsSeparator</code>.
	 * </p>
	 *
	 * @param geoOriginsSeparator
	 *            a {@link java.lang.String} object.
	 */
	public void setGeoOriginsSeparator(String geoOriginsSeparator) {
		this.geoOriginsSeparator = geoOriginsSeparator;
	}

	/**
	 * <p>
	 * Setter for the field <code>geoOriginsSeparator</code>.
	 * </p>
	 *
	 * @param bioOriginsSeparator
	 *            a {@link java.lang.String} object.
	 */
	public void setBioOriginsSeparator(String bioOriginsSeparator) {
		this.bioOriginsSeparator = bioOriginsSeparator;
	}

	/**
	 * <p>Setter for the field <code>footNotesLabelSeparator</code>.</p>
	 *
	 * @param footNotesLabelSeparator a {@link java.lang.String} object
	 */
	public void setFootNotesLabelSeparator(String footNotesLabelSeparator) {
		this.footNotesLabelSeparator = footNotesLabelSeparator;
	}

	/**
	 * <p>
	 * Setter for the field <code>allergenReplacementPattern</code>.
	 * </p>
	 *
	 * @param allergenReplacementPattern
	 *            a {@link java.lang.String} object.
	 */
	public void setAllergenReplacementPattern(String allergenReplacementPattern) {
		this.allergenReplacementPattern = allergenReplacementPattern;
	}

	/**
	 * <p>
	 * Setter for the field <code>qtyPrecisionThreshold</code>.
	 * </p>
	 *
	 * @param qtyPrecisionThreshold
	 *            a {@link java.lang.Double} object.
	 */
	public void setQtyPrecisionThreshold(Double qtyPrecisionThreshold) {
		this.qtyPrecisionThreshold = qtyPrecisionThreshold;
	}

	/**
	 * <p>
	 * Setter for the field <code>maxPrecision</code>.
	 * </p>
	 *
	 * @param maxPrecision
	 *            a {@link java.lang.Integer} object.
	 */
	public void setMaxPrecision(Integer maxPrecision) {
		this.maxPrecision = maxPrecision;
	}

	/**
	 * <p>
	 * isLabelingByLanguage.
	 * </p>
	 *
	 * @return a boolean.
	 */
	public boolean isLabelingByLanguage() {
		return labelingByLanguage;
	}

	/**
	 * <p>
	 * Setter for the field <code>labelingByLanguage</code>.
	 * </p>
	 *
	 * @param labelingByLanguage
	 *            a boolean.
	 */
	public void setLabelingByLanguage(boolean labelingByLanguage) {
		this.labelingByLanguage = labelingByLanguage;
	}

	/**
	 * <p>
	 * Setter for the field <code>force100Perc</code>.
	 * </p>
	 *
	 * @param force100Perc
	 *            a boolean.
	 */
	public void setForce100Perc(boolean force100Perc) {
		this.force100Perc = force100Perc;
	}

	/**
	 * <p>Setter for the field <code>forceKeepOrder</code>.</p>
	 *
	 * @param forceKeepOrder a boolean
	 */
	public void setForceKeepOrder(boolean forceKeepOrder) {
		this.forceKeepOrder = forceKeepOrder;
	}

	/** {@inheritDoc} */
	@Override
	void updateDefaultFormat(TextFormatRule textFormatRule) {

		formatsByName.put("ingDefaultFormat", textFormatRule);
		formatsByName.put("detailsDefaultFormat", textFormatRule);

	}

	/**
	 * <p>Setter for the field <code>additionalInformationSeparator</code>.</p>
	 *
	 * @param additionalInformationSeparator a {@link java.lang.String} object
	 */
	public void setAdditionalInformationSeparator(String additionalInformationSeparator) {
		this.additionalInformationSeparator = additionalInformationSeparator;
	}

	/**
	 * <p>Getter for the field <code>sortWithSpecificLocale</code>.</p>
	 *
	 * @return a {@link java.lang.String} object
	 */
	public String getSortWithSpecificLocale() {
		return sortWithSpecificLocale;
	}

	/**
	 * <p>Setter for the field <code>sortWithSpecificLocale</code>.</p>
	 *
	 * @param sortWithSpecificLocale a {@link java.lang.String} object
	 */
	public void setSortWithSpecificLocale(String sortWithSpecificLocale) {
		this.sortWithSpecificLocale = sortWithSpecificLocale;
	}

	/* formaters */
	/**
	 * <p>getIngTextFormat.</p>
	 *
	 * @param lblComponent a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @param qty a {@link java.lang.Double} object
	 * @param multiple a boolean
	 * @return a {@link java.text.MessageFormat} object
	 */
	private MessageFormat getIngTextFormat(LabelingComponent lblComponent, Double qty, boolean multiple) {

		if (textFormaters.containsKey(lblComponent.getNodeRef())) {
			TextFormatRule textFormatRule = textFormaters.get(lblComponent.getNodeRef());
			if (textFormatRule.matchLocale(I18NUtil.getLocale())) {
				return applyRoundingMode(new MessageFormat(textFormatRule.getTextFormat(), getContentLocale()), qty);
			}
		}

		if (lblComponent instanceof CompositeLabeling) {
			if (((CompositeLabeling) lblComponent).isGroup()) {
				return applyRoundingMode(new MessageFormat(getTextFormatByName("groupDefaultFormat", groupDefaultFormat), getContentLocale()), qty);
			}
			if (DeclarationType.Detail.equals(((CompositeLabeling) lblComponent).getDeclarationType())) {
				if (lblComponent instanceof IngItem) {
					if (!((CompositeLabeling) lblComponent).getIngList().isEmpty()) {
						return applyRoundingMode(
								new MessageFormat(getTextFormatByName("subIngsDefaultFormat", subIngsDefaultFormat), getContentLocale()), qty);
					} else {
						return applyRoundingMode(new MessageFormat(getTextFormatByName("ingDefaultFormat", ingDefaultFormat), getContentLocale()),
								qty);
					}
				}
				return applyRoundingMode(new MessageFormat(getTextFormatByName("detailsDefaultFormat", detailsDefaultFormat), getContentLocale()),
						qty);
			}
		} else if (lblComponent instanceof IngTypeItem) {
			if (isDoNotDetails((IngTypeItem) lblComponent)) {
				return applyRoundingMode(
						new MessageFormat(getTextFormatByName("ingTypeDecThresholdFormat", ingTypeDecThresholdFormat), getContentLocale()), qty);
			} else if ((ingTypeSingleValueFormat != null) && !multiple) {
				return applyRoundingMode(
						new MessageFormat(getTextFormatByName("ingTypeSingleValueFormat", ingTypeSingleValueFormat), getContentLocale()), qty);
			}
			return applyRoundingMode(new MessageFormat(getTextFormatByName("ingTypeDefaultFormat", ingTypeDefaultFormat), getContentLocale()), qty);
		}

		return applyRoundingMode(new MessageFormat(getTextFormatByName("ingDefaultFormat", ingDefaultFormat), getContentLocale()), qty);
	}

	/**
	 * <p>getTextFormatByName.</p>
	 *
	 * @param formatName a {@link java.lang.String} object
	 * @param defaultFormat a {@link java.lang.String} object
	 * @return a {@link java.lang.String} object
	 */
	private String getTextFormatByName(String formatName, String defaultFormat) {
		if (formatsByName.containsKey(formatName)) {
			TextFormatRule textFormatRule = formatsByName.get(formatName);
			if (textFormatRule.matchLocale(I18NUtil.getLocale())) {
				return textFormatRule.getTextFormat();
			}
		}
		return defaultFormat;
	}

	/**
	 * <p>applyRoundingMode.</p>
	 *
	 * @param messageFormat a {@link java.text.MessageFormat} object
	 * @param qty a {@link java.lang.Double} object
	 * @return a {@link java.text.MessageFormat} object
	 */
	private MessageFormat applyRoundingMode(MessageFormat messageFormat, Double qty) {
		return applyRoundingMode(messageFormat, qty, false);
	}

	/**
	 * <p>applyTotalRoundingMode.</p>
	 *
	 * @param messageFormat a {@link java.text.MessageFormat} object
	 * @return a {@link java.text.MessageFormat} object
	 */
	private MessageFormat applyTotalRoundingMode(MessageFormat messageFormat) {
		return applyRoundingMode(messageFormat, qtyPrecisionThreshold, true);
	}

	/**
	 * <p>applyRoundingMode.</p>
	 *
	 * @param messageFormat a {@link java.text.MessageFormat} object
	 * @param qty a {@link java.lang.Double} object
	 * @param useTotalPrecision a boolean
	 * @return a {@link java.text.MessageFormat} object
	 */
	private MessageFormat applyRoundingMode(MessageFormat messageFormat, Double qty, boolean useTotalPrecision) {
		if (messageFormat.getFormats() != null) {
			for (Format format : messageFormat.getFormats()) {
				if (format instanceof DecimalFormat decimalFormat) {
					applyAutomaticPrecicion(decimalFormat, qty, defaultRoundingMode, useTotalPrecision);
					break;
				}
			}
		}
		return messageFormat;
	}

	/**
	 * <p>applyAutomaticPrecicion.</p>
	 *
	 * @param decimalFormat a {@link java.text.DecimalFormat} object
	 * @param qty a {@link java.lang.Double} object
	 * @param roundingMode a {@link java.math.RoundingMode} object
	 * @param useTotalPrecision a boolean
	 */
	private void applyAutomaticPrecicion(DecimalFormat decimalFormat, Double qty, RoundingMode roundingMode, boolean useTotalPrecision) {

		RoundingMode maxRoundingMode = RoundingMode.FLOOR;
		if (useTotalPrecision) {
			maxRoundingMode = RoundingMode.HALF_UP;
		}
		decimalFormat.setRoundingMode(roundingMode);
		if ((qty != null) && (qty > -1) && (qty != 0d)) {
			int maxNum = decimalFormat.getMaximumFractionDigits();
			while (((Math.pow(10, maxNum + 2d) * qty) < 1)) {
				if (maxNum >= maxPrecision) {
					decimalFormat.setRoundingMode(maxRoundingMode);
					decimalFormat.setMaximumFractionDigits(maxNum);
					decimalFormat.setMinimumFractionDigits(maxNum);
					break;
				}
				maxNum++;
			}
			decimalFormat.setMaximumFractionDigits(maxNum);
			decimalFormat.setMinimumIntegerDigits(1);
		}

	}

	/**
	 * <p>getName.</p>
	 *
	 * @param lblComponent a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @return a {@link java.lang.String} object
	 */
	private String getName(LabelingComponent lblComponent) {
		if (lblComponent instanceof IngItem ingItem) {
			return ingItem.getCharactName();
		}
		return lblComponent.getName();
	}

	/**
	 * <p>
	 * getLegalIngName.
	 * </p>
	 *
	 * @param lblComponent
	 *            a {@link fr.becpg.repo.product.data.ing.LabelingComponent}
	 *            object.
	 * @return a {@link java.lang.String} object.
	 */
	public String getLegalIngName(LabelingComponent lblComponent) {
		String ingLegalName = lblComponent.getLegalName(I18NUtil.getLocale());

		if (renameRules.containsKey(lblComponent.getNodeRef())) {
			RenameRule renameRule = renameRules.get(lblComponent.getNodeRef());
			if (renameRule.matchLocale(I18NUtil.getLocale())) {
				ingLegalName = renameRule.getClosestValue(I18NUtil.getLocale(), false);
			}
		}

		return ingLegalName;
	}

	/**
	 * <p>getLegalIngName.</p>
	 *
	 * @param lblComponent a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @param qty a {@link java.lang.Double} object
	 * @param plural a boolean
	 * @param useTotalPrecision a boolean
	 * @return a {@link java.lang.String} object
	 */
	private String getLegalIngName(LabelingComponent lblComponent, Double qty, boolean plural, boolean useTotalPrecision) {

		if ((lblComponent instanceof IngTypeItem ingItem) && ingItem.doNotDeclare()) {
			return null;
		}

		String ingLegalName = getBaseLegalIngName(lblComponent, isPluralLegalName(lblComponent, plural));

		if (!lblComponent.getAllergens().isEmpty()) {
			ingLegalName = createAllergenAwareLabel(ingLegalName, lblComponent.getAllergens(),
					!((lblComponent instanceof CompositeLabeling) && ((CompositeLabeling) lblComponent).getIngList().isEmpty()));
		}

		if (!lblComponent.getFootNotes().isEmpty()) {
			ingLegalName = createFootNoteMarkersLabel(ingLegalName, lblComponent.getFootNotes());
		}

		if (qty != null) {
			ingLegalName = createPercAwareLabel(lblComponent, ingLegalName, qty, useTotalPrecision);
		}

		return ingLegalName;
	}

	/**
	 * Tells whether the plural legal name of a component is used.
	 *
	 * @param lblComponent the labeling component
	 * @param plural whether the plural is asked for an ingredient type
	 * @return true when the plural legal name is used
	 */
	private boolean isPluralLegalName(LabelingComponent lblComponent, boolean plural) {
		return lblComponent.isPlural() || (plural && (lblComponent instanceof IngTypeItem));
	}

	/**
	 * Returns the legal name of a component in the current locale, after the
	 * rename rules, the CEE code option and the uncapitalize option, but before
	 * any allergen, footnote or percentage decoration.
	 *
	 * @param lblComponent the labeling component
	 * @param isPlural whether the plural legal name is used
	 * @return the legal name before decoration
	 */
	private String getBaseLegalIngName(LabelingComponent lblComponent, boolean isPlural) {
		Locale currentLocale = I18NUtil.getLocale();
		String ingLegalName = isPlural ? lblComponent.getPluralLegalName(currentLocale) : lblComponent.getLegalName(currentLocale);

		if (isRenamedByRule(lblComponent)) {
			ingLegalName = renameRules.get(lblComponent.getNodeRef()).getClosestValue(currentLocale, isPlural);
		} else if (isShownAsCEECode(lblComponent)) {
			ingLegalName = ((IngItem) lblComponent).getIngCEECode();
		}

		if (uncapitalizeLegalName) {
			ingLegalName = uncapitalize(ingLegalName);
		}
		return ingLegalName;
	}

	/**
	 * Tells whether a rename rule of the current locale applies to a component.
	 *
	 * @param lblComponent the labeling component
	 * @return true when a rename rule replaces its legal name
	 */
	private boolean isRenamedByRule(LabelingComponent lblComponent) {
		RenameRule renameRule = renameRules.get(lblComponent.getNodeRef());
		return (renameRule != null) && renameRule.matchLocale(I18NUtil.getLocale());
	}

	/**
	 * Tells whether an ingredient is labeled with its CEE code.
	 *
	 * @param lblComponent the labeling component
	 * @return true when the CEE code replaces its legal name
	 */
	private boolean isShownAsCEECode(LabelingComponent lblComponent) {
		return showIngCEECode && !renameRules.containsKey(lblComponent.getNodeRef()) && (lblComponent instanceof IngItem ingItem)
				&& (ingItem.getIngCEECode() != null) && !ingItem.getIngCEECode().isEmpty();
	}

	/**
	 * A legal name can be translated when rendering the labeling details only
	 * when it is the legal name of the node itself: a rename rule, whatever its
	 * locales, a CEE code, an aggregate label or a node created by the labeling
	 * itself (aggregates, ingredient type copies) keeps the name computed at
	 * formulation.
	 *
	 * @param lblComponent the labeling component
	 * @return true when the details may show the legal name of the node in the
	 *         locale of the reader
	 */
	private boolean hasTranslatableLegalName(LabelingComponent lblComponent) {
		NodeRef nodeRef = lblComponent.getNodeRef();
		return (nodeRef != null) && !renameRules.containsKey(nodeRef) && !isShownAsCEECode(lblComponent) && mlNodeService.exists(nodeRef)
				&& Objects.equals(lblComponent.getLegalName(), mlNodeService.getProperty(nodeRef, BeCPGModel.PROP_LEGAL_NAME));
	}

	/**
	 * <p>createFootNoteMarkersLabel.</p>
	 *
	 * @param ingLegalName a {@link java.lang.String} object
	 * @param footNotes a {@link java.util.Set} object
	 * @return a {@link java.lang.String} object
	 */
	private String createFootNoteMarkersLabel(String ingLegalName, Set<FootNoteRule> footNotes) {

		String footNoteLabel = footNotes.stream().filter(f -> f.matchLocale(I18NUtil.getLocale())).sorted().map(FootNoteRule::getFootNoteMarker)
				.collect(Collectors.joining(" "));
		if ((footNoteLabel != null) && !footNoteLabel.isBlank()) {
			return ingLegalName + footNoteLabel;
		}

		return ingLegalName;
	}

	/**
	 * <p>createPercAwareLabel.</p>
	 *
	 * @param lblComponent a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @param ingLegalName a {@link java.lang.String} object
	 * @param qty a {@link java.lang.Double} object
	 * @param useTotalPrecision a boolean
	 * @return a {@link java.lang.String} object
	 */
	private String createPercAwareLabel(LabelingComponent lblComponent, String ingLegalName, Double qty, boolean useTotalPrecision) {
		if (qty != null) {
			qty = getForcedPercentage(lblComponent, qty);
			QtyFormater qtyFormater = getQtyFormater(lblComponent, qty, useTotalPrecision);
			if (qtyFormater != null) {
				ingLegalName = ingLegalName + " " + qtyFormater.format(qty);
			}
		}

		return ingLegalName;
	}

	/**
	 * <p>Evaluates the ForcePercentage rule for the given component.</p>
	 *
	 * The rule formula always works in percentage units (0-100): the {@code #qty} SpEL
	 * variable exposes the original computed percentage and the formula must return a
	 * percentage. The result is converted back to a ratio (0-1) for internal use. There is
	 * no magnitude-based heuristic, so a computed value keeps a predictable meaning
	 * (e.g. {@code 1} yields 1%, {@code 50} yields 50%).
	 *
	 * @param lblComponent a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @param qty the original ratio (0-1) for the component
	 * @return the forced ratio (0-1), or the original {@code qty} when no rule applies
	 */
	private Double getForcedPercentage(LabelingComponent lblComponent, Double qty) {
		ForcePercentageRule forcePercentageRule = getSelectedForcePercentageRule(lblComponent);
		if ((forcePercentageRule == null) || (forcePercentageRule.getFormula() == null) || forcePercentageRule.getFormula().isEmpty()) {
			return qty;
		}

		try {
			StandardEvaluationContext dataContext = formulaService.createCustomSpelContext(entity, this, false);
			dataContext.setVariable("lblComponent", lblComponent);
			dataContext.setVariable("qty", qty * 100d);

			Expression exp = formulaService.parseExpression(SpelHelper.formatFormula(forcePercentageRule.getFormula()));
			Number forcedPercentage = exp.getValue(dataContext, Number.class);

			if (forcedPercentage != null) {
				return forcedPercentage.doubleValue() / 100d;
			}
		} catch (Exception e) {
			getEntity().getReqCtrlList()
					.add(RequirementListDataItem.forbidden()
							.withMessage(MLTextHelper.getI18NMessage("message.formulate.labelRule.error", forcePercentageRule.getRuleName(),
									e.getLocalizedMessage()))
							.ofDataType(RequirementDataType.Labelling));
			if (logger.isDebugEnabled()) {
				logger.debug("Cannot evaluate force percentage formula :" + forcePercentageRule.getFormula() + " on " + lblComponent, e);
			}
		}

		return qty;
	}

	/**
	 * <p>getSelectedForcePercentageRule.</p>
	 *
	 * @param lblComponent a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @return a {@link fr.becpg.repo.product.formulation.labeling.ForcePercentageRule} object
	 */
	private ForcePercentageRule getSelectedForcePercentageRule(LabelingComponent lblComponent) {
		NodeRef nodeRef = lblComponent.getNodeRef();

		if (forcePercentageRules.containsKey(nodeRef)) {
			ForcePercentageRule forcePercentageRule = forcePercentageRules.get(nodeRef);
			if (forcePercentageRule.matchLocale(I18NUtil.getLocale())) {
				return forcePercentageRule;
			}
		}

		if (renameRules.containsKey(nodeRef)) {
			RenameRule renameRule = renameRules.get(nodeRef);
			if (renameRule.matchLocale(I18NUtil.getLocale()) && (renameRule.getReplacement() != null)
					&& forcePercentageRules.containsKey(renameRule.getReplacement())) {
				ForcePercentageRule forcePercentageRule = forcePercentageRules.get(renameRule.getReplacement());
				if (forcePercentageRule.matchLocale(I18NUtil.getLocale())) {
					return forcePercentageRule;
				}
			}
		}

		for (Map.Entry<NodeRef, RenameRule> entry : renameRules.entrySet()) {
			RenameRule renameRule = entry.getValue();
			if (Objects.equals(renameRule.getReplacement(), nodeRef) && renameRule.matchLocale(I18NUtil.getLocale())
					&& forcePercentageRules.containsKey(entry.getKey())) {
				ForcePercentageRule forcePercentageRule = forcePercentageRules.get(entry.getKey());
				if (forcePercentageRule.matchLocale(I18NUtil.getLocale())) {
					return forcePercentageRule;
				}
			}
		}

		return null;
	}

	/**
	 * <p>showPerc.</p>
	 *
	 * @param lblComponent a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @return a boolean
	 */
	private boolean showPerc(LabelingComponent lblComponent) {
		return showPercRules.isEmpty() || (getSelectedRule(lblComponent, null) != null);
	}

	/**
	 * <p>getDefaultQtyFormater.</p>
	 *
	 * @param decimalFormat a {@link java.text.DecimalFormat} object
	 * @param qty a {@link java.lang.Double} object
	 * @return a {@link fr.becpg.repo.product.formulation.labeling.QtyFormater} object
	 */
	private QtyFormater getDefaultQtyFormater(DecimalFormat decimalFormat, Double qty) {
		if (decimalFormat == null) {
			DecimalFormatSymbols symbols = new DecimalFormatSymbols(getContentLocale());
			decimalFormat = new DecimalFormat(defaultPercFormat, symbols);
		}
		applyAutomaticPrecicion(decimalFormat, qty, defaultRoundingMode, false);

		return new QtyFormater(decimalFormat, defaultRoundingMode, null);
	}

	/**
	 * <p>getQtyFormater.</p>
	 *
	 * @param lblComponent a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @param qty a {@link java.lang.Double} object
	 * @param useTotalPrecision a boolean
	 * @return a {@link fr.becpg.repo.product.formulation.labeling.QtyFormater} object
	 */
	private QtyFormater getQtyFormater(LabelingComponent lblComponent, Double qty, boolean useTotalPrecision) {
		DecimalFormat decimalFormat = null;
		RoundingMode roundingMode = defaultRoundingMode;
		String qtyFormula = null;

		DecimalFormatSymbols symbols = new DecimalFormatSymbols(getContentLocale());
		if ((lblComponent != null)) {

			boolean applyAllPerc = true;

			if (lblComponent instanceof IngTypeItem ingItem && !isDoNotDetails(ingItem)) {
				applyAllPerc = false;
			}

			ShowRule selectedRule = getSelectedRule(lblComponent, qty);

			if ((selectedRule == null) && applyAllPerc) {
				for (ShowRule showRule : showAllPerc) {
					if (isShowRuleMatch(selectedRule, showRule, qty)) {
						selectedRule = showRule;
					}
				}
			}

			if (selectedRule != null) {
				decimalFormat = new DecimalFormat(
						(selectedRule.format != null) && !selectedRule.format.isEmpty() ? selectedRule.format : defaultPercFormat, symbols);
				if (selectedRule.roundingMode != null) {
					roundingMode = selectedRule.roundingMode;
				}

				qtyFormula = selectedRule.qtyFormula;

			}

			if (decimalFormat != null) {

				applyAutomaticPrecicion(decimalFormat, useTotalPrecision ? qtyPrecisionThreshold : qty, roundingMode, useTotalPrecision);

				return new QtyFormater(decimalFormat, roundingMode, qtyFormula);
			}

		}
		return null;
	}

	/**
	 * <p>getSelectedRule.</p>
	 *
	 * @param lblComponent a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @param qty a {@link java.lang.Double} object
	 * @return a {@link fr.becpg.repo.product.formulation.labeling.ShowRule} object
	 */
	private ShowRule getSelectedRule(LabelingComponent lblComponent, Double qty) {
		NodeRef nodeRef = lblComponent.getNodeRef();

		ShowRule selectedRule = null;

		if (showPercRules.containsKey(nodeRef)) {
			for (ShowRule showRule : showPercRules.get(nodeRef)) {
				if (isShowRuleMatch(selectedRule, showRule, qty)) {
					selectedRule = showRule;
				}
			}
		} else {

			if (renameRules.containsKey(nodeRef)) {
				RenameRule renameRule = renameRules.get(nodeRef);
				if (renameRule.matchLocale(I18NUtil.getLocale()) && (renameRule.getReplacement() != null)
						&& showPercRules.containsKey(renameRule.getReplacement())) {
					for (ShowRule showRule : showPercRules.get(renameRule.getReplacement())) {
						if (isShowRuleMatch(selectedRule, showRule, qty)) {
							selectedRule = showRule;
						}
					}
				}
			}

			for (Map.Entry<NodeRef, RenameRule> entry : renameRules.entrySet()) {
				NodeRef entryNodeRef = entry.getKey();
				RenameRule renameRule = entry.getValue();

				if (Objects.equals(renameRule.getReplacement(), nodeRef) && renameRule.matchLocale(I18NUtil.getLocale())
						&& (showPercRules.get(entryNodeRef) != null)) {

					for (ShowRule showRule : showPercRules.get(entryNodeRef)) {
						if (isShowRuleMatch(selectedRule, showRule, qty)) {
							selectedRule = showRule;
						}
					}
				}
			}
		}

		return selectedRule;
	}

	/**
	 * <p>isShowRuleMatch.</p>
	 *
	 * @param selectedRule a {@link fr.becpg.repo.product.formulation.labeling.ShowRule} object
	 * @param showRule a {@link fr.becpg.repo.product.formulation.labeling.ShowRule} object
	 * @param qty a {@link java.lang.Double} object
	 * @return a boolean
	 */
	private boolean isShowRuleMatch(ShowRule selectedRule, ShowRule showRule, Double qty) {
		if (showRule.matchLocale(I18NUtil.getLocale()) && showRule.matchQty(qty)) {
			if ((selectedRule == null) || ((selectedRule.getThreshold() == null) && (showRule.getThreshold() != null))
					|| ((selectedRule.getThreshold() != null) && (showRule.getThreshold() != null)
							&& (selectedRule.getThreshold() > showRule.getThreshold()))) {
				return true;
			}

		}
		return false;
	}

	/**
	 * <p>uncapitalize.</p>
	 *
	 * @param legalName a {@link java.lang.String} object
	 * @return a {@link java.lang.String} object
	 */
	private String uncapitalize(String legalName) {
		return LabelingLegalNames.uncapitalize(legalName);
	}

	/** Constant <code>ESCAPED_ALLERGEN_TAGS</code> */
	private static final String[] ESCAPED_ALLERGEN_TAGS = { "<b>", "</b>", "<u>", "</u>", "<i>", "</i>", "<up>", "</up>" };

	/** CSS class of the ingredient type nodes of the labeling details. */
	private static final String JSON_ING_TYPE_CSS_CLASS = "ingType";

	/** Message key prefix of the declaration type labels. */
	public static final String DECLARATION_TYPE_MESSAGE_PREFIX = "listconstraint.bcpg_declarationTypes.";

	/** Constant <code>ING_TYPE_PREFIX="ingType-"</code> */
	private static final String ING_TYPE_PREFIX = "ingType-";

	/**
	 * <p>createAllergenAwareLabel.</p>
	 *
	 * @param ingLegalName a {@link java.lang.String} object
	 * @param allergens a {@link java.util.Set} object
	 * @param boldOnly a boolean
	 * @return a {@link java.lang.String} object
	 */
	private String createAllergenAwareLabel(String ingLegalName, Set<NodeRef> allergens, boolean boldOnly) {
		if (isAllergensDisableForLocale()) {
			return ingLegalName;
		}

		Set<String> detectedAllergens = getDetectedAllergens();

		Matcher ma = ALLERGEN_DETECTION_PATTERN.matcher(ingLegalName);
		if (!disableAllergenDetection && (ma.find() && (ma.group(1) != null))) {
			String allergenName = ma.group(1);
			for (String toEscape : ESCAPED_ALLERGEN_TAGS) {
				allergenName = allergenName.replace(toEscape, "");
			}

			detectedAllergens.add(allergenName);
			return ma.replaceFirst(allergenReplacementPattern.replace("$1", allergenName));
		}

		StringBuilder ret = new StringBuilder();
		for (NodeRef allergen : allergens) {
			if (!isAllergenDisableForLocale(allergen)) {
				boolean shouldAppend = !boldOnly;
				if (getAllergens().containsKey(allergen)) {
					String allergenName = getCharactName(allergen);
					if ((allergenName != null) && !allergenName.isEmpty()) {
						if (!ret.isEmpty()) {
							ret.append(getLocaleSeparator(allergensSeparator));
						} else {
							ma = Pattern.compile("\\b(" + Pattern.quote(allergenName) + "(s?))\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS).matcher(ingLegalName);
							if (ma.find() && (ma.group(1) != null)) {

								detectedAllergens.add(ma.group(1));
								ingLegalName = ma.replaceAll(allergenReplacementPattern);
								shouldAppend = false;
							} else {
								for (NodeRef subAllergen : associationService.getTargetAssocs(allergen, PLMModel.ASSOC_ALLERGENSUBSETS)) {
									String subAllergenName = uncapitalize(getCharactName(subAllergen));
									if ((subAllergenName != null) && !subAllergenName.isEmpty()) {
										ma = Pattern.compile("\\b(" + Pattern.quote(subAllergenName) + "(s?))\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS)
												.matcher(ingLegalName);
										if (ma.find() && (ma.group(1) != null)) {

											detectedAllergens.add(ma.group(1));
											ingLegalName = ma.replaceAll(allergenReplacementPattern);
											shouldAppend = false;
										}
									}
								}
							}
						}
						if (shouldAppend) {
							detectedAllergens.add(allergenName);
							ret.append(allergenName.replaceFirst("(.*)", allergenReplacementPattern));
						}
					}
				}
			}
		}
		return applyRoundingMode(new MessageFormat(allergenDetailsFormat), null).format(new Object[] { ingLegalName, null, ret.toString(), null });
	}

	private Set<Locale> disableAllergensForLocalesCache = null;

	/**
	 * <p>isAllergensDisableForLocale.</p>
	 *
	 * @return a boolean
	 */
	private boolean isAllergensDisableForLocale() {

		if (disableAllergensForLocales.isEmpty()) {
			return false;
		}

		if ("*".equals(disableAllergensForLocales)) {
			return true;
		}

		if (disableAllergensForLocalesCache == null) {
			disableAllergensForLocalesCache = MLTextHelper.extractLocales(Arrays.asList(disableAllergensForLocales.split(",")));
		}

		return disableAllergensForLocalesCache.contains(I18NUtil.getLocale());
	}

	/**
	 * <p>isAllergenDisableForLocale.</p>
	 *
	 * @param allergen a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a boolean
	 */
	@SuppressWarnings("unchecked")
	private boolean isAllergenDisableForLocale(NodeRef allergen) {
		if (mlNodeService.hasAspect(allergen, ReportModel.ASPECT_REPORT_LOCALES)) {
			List<String> langs = (List<String>) mlNodeService.getProperty(allergen, ReportModel.PROP_REPORT_LOCALES);
			if ((langs != null) && !langs.isEmpty()) {
				return !ReportLocaleHelper.isLocaleListed(langs, I18NUtil.getLocale());
			}
		}
		return false;
	}

	/**
	 * <p>createAllergenAwareLabel.</p>
	 *
	 * @param ingLegalName a {@link java.lang.String} object
	 * @param ingList a {@link java.util.List} object
	 * @return a {@link java.lang.String} object
	 */
	private String createAllergenAwareLabel(String ingLegalName, List<LabelingComponent> ingList) {
		Map<NodeRef, Double> tmp = new HashMap<>();
		for (LabelingComponent ing : ingList) {
			for (NodeRef allergen : ing.getAllergens()) {
				Double qty = ing.getQty(ingsLabelingWithYield);

				if (tmp.containsKey(allergen) && (qty != null) && (tmp.get(allergen) != null)) {
					qty += tmp.get(allergen);
				}

				tmp.put(allergen, qty);
			}
		}

		return createAllergenAwareLabel(ingLegalName, sorted(tmp), false);
	}

	/**
	 * <p>getCharactName.</p>
	 *
	 * @param charact a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link java.lang.String} object
	 */
	private String getCharactName(NodeRef charact) {

		Locale currentLocale = I18NUtil.getLocale();

		MLText legalName = (MLText) mlNodeService.getProperty(charact, BeCPGModel.PROP_LEGAL_NAME);

		String ret = MLTextHelper.getClosestValue(legalName, currentLocale);

		if ((ret == null) || ret.isEmpty()) {
			legalName = (MLText) mlNodeService.getProperty(charact, BeCPGModel.PROP_CHARACT_NAME);

			ret = MLTextHelper.getClosestValue(legalName, currentLocale);
		}

		return ret;

	}

	/**
	 * <p>allVoluntaryAllergenSet.</p>
	 *
	 * @return a {@link java.util.Set} object
	 */
	private Set<NodeRef> allVoluntaryAllergenSet() {
		return (this.allAllergens != null) ? this.allAllergens.keySet() : Set.of();
	}

	/**
	 * <p>
	 * render.
	 * </p>
	 *
	 * @return a {@link java.lang.String} object.
	 */
	public String render() {
		return render(true);
	}

	/**
	 * <p>
	 * render.
	 * </p>
	 *
	 * @param showGroup
	 *            a boolean.
	 * @return a {@link java.lang.String} object.
	 */
	public String render(boolean showGroup) {

		if (logger.isTraceEnabled()) {
			logger.trace(" Render label (showGroup:" + showGroup + "): ");
		}

		BigDecimal total = null;
		if (showGroup) {
			if (force100Perc) {
				total = getTotal(lblCompositeContext, ingsLabelingWithYield);
			}

			return decorate(renderCompositeIng(lblCompositeContext, DEFAULT_RATIO, total, false, false));
		} else {
			if (force100Perc) {
				total = getTotal(mergedLblCompositeContext, ingsLabelingWithYield);
			}

			return decorate(renderCompositeIng(mergedLblCompositeContext, DEFAULT_RATIO, total, false, false));
		}

	}

	/**
	 * <p>
	 * renderGroupList.
	 * </p>
	 *
	 * @return a {@link java.lang.String} object.
	 */
	public String renderGroupList() {
		StringBuilder ret = new StringBuilder();

		if (logger.isTraceEnabled()) {
			logger.trace(" Render Group list ");
		}

		List<LabelingComponent> components = new ArrayList<>(lblCompositeContext.getIngList().values());

		sort(components, lblCompositeContext);

		for (LabelingComponent component : components) {

			Double qtyPerc = roundedDouble(computeQtyPerc(lblCompositeContext, component, DEFAULT_RATIO));

			String ingName = getLegalIngName(component, qtyPerc, false, false);

			if (isGroup(component)) {
				if (!ret.isEmpty()) {
					ret.append(getLocaleSeparator(groupDefaultSeparator));
				}
				ret.append(applyRoundingMode(new MessageFormat(groupListDefaultFormat), qtyPerc).format(new Object[] { ingName, qtyPerc }));
			}
		}

		return decorate(ret.toString());
	}

	/**
	 * <p>roundedDouble.</p>
	 *
	 * @param qtyPerc a {@link java.math.BigDecimal} object
	 * @return a {@link java.lang.Double} object
	 */
	public static Double roundedDouble(BigDecimal qtyPerc) {
		if (qtyPerc != null) {
			return qtyPerc.round(new MathContext(PRECISION_RATIO - 6, RoundingMode.HALF_UP)).stripTrailingZeros().doubleValue();
		}
		return null;
	}

	/**
	 * <p>
	 * renderAllergens.
	 * </p>
	 *
	 * @return a {@link java.lang.String} object.
	 */
	public String renderAllergens() {
		return renderAllergens(sorted(this.allergens));
	}

	/**
	 * <p>
	 * renderDetectedAllergens.
	 * </p>
	 *
	 * @return a {@link java.lang.String} object.
	 */
	public String renderDetectedAllergens() {
		StringBuilder ret = new StringBuilder();

		if (logger.isTraceEnabled()) {
			logger.trace(" Render Allergens list ");
		}

		Set<String> detectedAllergens = getDetectedAllergens();

		for (String allergen : detectedAllergens) {
			if (ret.length() > 0) {
				ret.append(getLocaleSeparator(allergensSeparator));
			}
			ret.append(allergen);
		}

		return decorate(ret.toString());

	}

	/**
	 * <p>getDetectedAllergens.</p>
	 *
	 * @return a {@link java.util.Set} object
	 */
	private Set<String> getDetectedAllergens() {
		return detectedAllergensByLocale.computeIfAbsent(I18NUtil.getLocale(), r -> new LinkedHashSet<>());
	}

	private static class CompositeParent {
		CompositeLabeling parent;
		LabelingComponent component;
		BigDecimal ratio;

		public CompositeParent(CompositeLabeling parent, LabelingComponent component, BigDecimal ratio) {
			this.parent = parent;
			this.component = component;
			this.ratio = ratio;
		}
	}

	/**
	 * <p>renderFootNotes.</p>
	 *
	 * @return a {@link java.lang.String} object
	 */
	public String renderFootNotes() {

		return footNotes.stream().filter(f -> f.matchLocale(I18NUtil.getLocale())).sorted().map(f -> {
			Double qtyPerc = 0d;
			Queue<CompositeParent> queue = new LinkedList<>();

			// Add all LabelingComponents with a ratio of 1 to the queue
			for (LabelingComponent component : lblCompositeContext.getIngList().values()) {
				queue.add(new CompositeParent(lblCompositeContext, component, DEFAULT_RATIO));
			}

			while (!queue.isEmpty()) {
				CompositeParent compositeParent = queue.poll();

				BigDecimal subQty = computeQtyPerc(compositeParent.parent, compositeParent.component, compositeParent.ratio);

				if ((subQty != null) && (compositeParent.component.getFootNotes() != null) && compositeParent.component.getFootNotes().contains(f)) {
					qtyPerc += roundedDouble(subQty);

				}

				if (compositeParent.component instanceof CompositeLabeling composite) {
					// If the CompositeLabeling component is a Kit, set subRatio to 1
					if (DeclarationType.Kit.equals(composite.getDeclarationType())) {
						subQty = DEFAULT_RATIO;
					}

					// Add all child LabelingComponents to the queue with the updated ratio
					for (LabelingComponent child : composite.getIngList().values()) {
						queue.add(new CompositeParent(composite, child, subQty));
					}
				}
			}
			MessageFormat messageFormat = new MessageFormat(f.getFootNoteLabel(I18NUtil.getLocale()), getContentLocale());

			return messageFormat.format(new Object[] { qtyPerc });

		}).collect(Collectors.joining(footNotesLabelSeparator));
	}

	/**
	 * <p>
	 * renderInvoluntaryAllergens.
	 * </p>
	 *
	 * @return a {@link java.lang.String} object.
	 */
	public String renderInvoluntaryAllergens() {
		return renderAllergens(sorted(this.inVolAllergens), sorted(this.allInVolAllergens), true);

	}

	/**
	 * <p>
	 * renderInvoluntaryAllergenInProcess.
	 * </p>
	 *
	 * @return a {@link java.lang.String} object.
	 */
	public String renderInvoluntaryAllergenInProcess() {
		return renderAllergens(sorted(this.inVolAllergensProcess), sorted(this.allInVolAllergensProcess), true);

	}

	/**
	 * <p>
	 * renderInvoluntaryInRawMaterial.
	 * </p>
	 *
	 * @return a {@link java.lang.String} object.
	 */
	public String renderInvoluntaryInRawMaterial() {
		return renderAllergens(sorted(this.inVolAllergensRawMaterial), sorted(this.allInVolAllergensRawMaterial), true);
	}

	/**
	 * <p>Renders the precautionary allergen labelling (PAL) of the labelled product.</p>
	 *
	 * <p>The involuntary allergens are those whose contamination exceeds the action limit of
	 * the selected regulatory framework. Returns an empty string when the product carries no
	 * framework, so that a labelling rule dedicated to PAL leaves the products still relying
	 * on the fixed thresholds untouched.</p>
	 *
	 * @return a {@link java.lang.String} object
	 */
	public String renderPALAllergens() {
		if (!hasAllergenRegulatoryFramework()) {
			return "";
		}
		return renderInvoluntaryAllergens();
	}

	/**
	 * <p>Tells whether a PAL regulatory framework is selected on the labelled product.</p>
	 *
	 * @return true when a framework is selected
	 */
	private boolean hasAllergenRegulatoryFramework() {
		String framework = (entity != null) ? entity.getAllergenRegulatoryFramework() : null;
		return (framework != null) && !framework.isBlank();
	}

	/**
	 * <p>sorted.</p>
	 *
	 * @param toSortHashMap a {@link java.util.Map} object
	 * @return a {@link java.util.Set} object
	 */
	private Set<NodeRef> sorted(Map<NodeRef, Double> toSortHashMap) {
		return toSortHashMap.entrySet().stream()
				.sorted(Comparator.comparing(Map.Entry<NodeRef, Double>::getValue, Comparator.nullsLast(Comparator.naturalOrder())))
				.map(Map.Entry<NodeRef, Double>::getKey).collect(Collectors.toSet());
	}

	/**
	 * <p>sort.</p>
	 *
	 * @param toSort a {@link java.util.List} object
	 * @param parent a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 */
	private void sort(List<LabelingComponent> toSort, CompositeLabeling parent) {
		Locale currentLocal = I18NUtil.getLocale();
		try {
			if (sortWithSpecificLocale != null) {
				I18NUtil.setLocale(MLTextHelper.parseLocale(sortWithSpecificLocale));
			}

			sortInLocale(toSort, computeSortQties(toSort, parent));

		} finally {
			I18NUtil.setLocale(currentLocal);
		}
	}

	/**
	 * <p>Sorts the components with the locale already positioned by the caller.</p>
	 *
	 * @param toSort a {@link java.util.List} object
	 * @param sortQties the quantities to sort on, keyed by component identity
	 */
	private void sortInLocale(List<LabelingComponent> toSort, Map<LabelingComponent, Double> sortQties) {
		Collections.sort(toSort, (a, b) -> {
			int result = compareLabelingComponents(a, b, sortQties);
			if (result == 0) {
				result = compareIngredientNames(a, b);
			}
			return result;
		});
	}

	/**
	 * <p>Computes the quantities the components have to be sorted on.</p>
	 *
	 * The label is ordered on the percentage it actually shows, so a ForcePercentage rule is
	 * applied here as well. The forced percentage is converted back to the component quantity
	 * scale, keeping the comparison unit of {@code qtyPrecisionThreshold} unchanged.
	 *
	 * An {@link java.util.IdentityHashMap} is required: labeling components rely on a
	 * value-based equality, so two occurrences of the same ingredient would otherwise share a
	 * single entry.
	 *
	 * @param toSort a {@link java.util.List} object
	 * @param parent a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @return the quantities to sort on, keyed by component identity
	 */
	private Map<LabelingComponent, Double> computeSortQties(List<LabelingComponent> toSort, CompositeLabeling parent) {
		Map<LabelingComponent, Double> sortQties = new IdentityHashMap<>();

		for (LabelingComponent component : toSort) {
			Double sortQty = computeSortQty(component, parent);
			if (sortQty != null) {
				sortQties.put(component, sortQty);
			}
		}

		return sortQties;
	}

	/**
	 * <p>Sums the sort quantities of an ingredient type, so that a type is ranked on the
	 * percentages its ingredients actually show.</p>
	 *
	 * @param components the components belonging to the type, in their current order
	 * @param sortQties the quantities to sort on, keyed by component identity
	 * @return the sum of the quantities
	 */
	private Double sumSortQties(List<LabelingComponent> components, Map<LabelingComponent, Double> sortQties) {
		Double sum = 0d;
		for (LabelingComponent component : components) {
			Double sortQty = sortQties.get(component);
			if (sortQty != null) {
				sum += sortQty;
			}
		}
		return sum;
	}

	/**
	 * <p>computeSortQty.</p>
	 *
	 * @param component a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @param parent a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @return the quantity to sort the component on, {@code null} when it has none
	 */
	private Double computeSortQty(LabelingComponent component, CompositeLabeling parent) {
		Double qty = useVolume ? component.getVolume(ingsLabelingWithYield) : component.getQty(ingsLabelingWithYield);
		if (qty == null) {
			return null;
		}

		Double total = useVolume ? parent.getVolumeTotal() : parent.getQtyTotal();
		boolean hasTotal = (total != null) && (total != 0d);

		Double qtyPerc = hasTotal ? qty / total : qty;
		Double forcedQtyPerc = getForcedPercentage(component, qtyPerc);

		if (forcedQtyPerc.equals(qtyPerc)) {
			return qty;
		}

		return hasTotal ? forcedQtyPerc * total : forcedQtyPerc;
	}

	/**
	 * <p>compareLabelingComponents.</p>
	 *
	 * @param a a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @param b a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @param sortQties the quantities to sort on, keyed by component identity
	 * @return a int
	 */
	private int compareLabelingComponents(LabelingComponent a, LabelingComponent b, Map<LabelingComponent, Double> sortQties) {

		if ((b instanceof CompositeLabeling) && ((CompositeLabeling) b).isGroup()
				&& !((a instanceof CompositeLabeling) && ((CompositeLabeling) a).isGroup())) {
			return 1;
		}

		if (!((b instanceof CompositeLabeling) && ((CompositeLabeling) b).isGroup())
				&& ((a instanceof CompositeLabeling) && ((CompositeLabeling) a).isGroup())) {
			return -1;
		}

		if (((a instanceof IngTypeItem) && IngTypeItem.DEFAULT_GROUP.equals(a)) || ((b instanceof IngTypeItem) && ((IngTypeItem) b).lastGroup())) {
			return -1;
		}

		if (((b instanceof IngTypeItem) && IngTypeItem.DEFAULT_GROUP.equals(b)) || ((a instanceof IngTypeItem) && ((IngTypeItem) a).lastGroup())) {
			return 1;
		}

		Double qtyA = getSortQty(a, sortQties);
		Double qtyB = getSortQty(b, sortQties);

		if ((qtyA == null) && (qtyB == null)) {
			return 0;
		} else if (qtyA == null) {
			return 1; // b is considered greater if a is null
		} else if (qtyB == null) {
			return -1; // a is considered greater if b is null
		}
		if (Math.abs(qtyB - qtyA) < qtyPrecisionThreshold) {
			return 0; // Consider them equal if within the threshold
		} else {
			return Double.compare(qtyB, qtyA);
		}

	}

	/**
	 * <p>getSortQty.</p>
	 *
	 * @param component a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @param sortQties the quantities to sort on, keyed by component identity
	 * @return the quantity to sort the component on
	 */
	private Double getSortQty(LabelingComponent component, Map<LabelingComponent, Double> sortQties) {
		if (sortQties.containsKey(component)) {
			return sortQties.get(component);
		}

		return useVolume ? component.getVolume(ingsLabelingWithYield) : component.getQty(ingsLabelingWithYield);
	}

	/**
	 * <p>compareIngredientNames.</p>
	 *
	 * @param a a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @param b a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @return a int
	 */
	private int compareIngredientNames(LabelingComponent a, LabelingComponent b) {
		String nameA = getLegalIngName(a);
		String nameB = getLegalIngName(b);
		return (nameA == null ? "" : nameA).compareTo(nameB == null ? "" : nameB);
	}

	/**
	 * <p>
	 * renderAllergens.
	 * </p>
	 *
	 * @param allergensList
	 *            a {@link java.util.Set} object.
	 * @return a {@link java.lang.String} object.
	 */
	public String renderAllergens(Set<NodeRef> allergensList) {
		return renderAllergens(allergensList, false);
	}

	/**
	 * <p>
	 * renderAllergens.
	 * </p>
	 *
	 * <p>When {@code involuntary} is {@code true}, allergens belonging to a category whose
	 * parent defines a non-blank {@code bcpg:allergenOthersLegalName} for the current locale
	 * are replaced by that grouped label and deduplicated (e.g. almond + walnut + pecan are
	 * collapsed into a single "autres fruits à coque" entry in FR).</p>
	 *
	 * @param allergensList
	 *            a {@link java.util.Set} object.
	 * @param involuntary
	 *            {@code true} when rendering an involuntary / traces allergen list
	 * @return a {@link java.lang.String} object.
	 */
	public String renderAllergens(Set<NodeRef> allergensList, boolean involuntary) {
		return renderAllergens(allergensList, allergensList, involuntary);
	}

	/**
	 * <p>renderAllergens.</p>
	 *
	 * @param allergensList a {@link java.util.Set} object
	 * @param groupingAllergensList a {@link java.util.Set} object
	 * @param involuntary a boolean
	 * @return a {@link java.lang.String} object
	 */
	private String renderAllergens(Set<NodeRef> allergensList, Set<NodeRef> groupingAllergensList, boolean involuntary) {
		if (logger.isTraceEnabled()) {
			logger.trace(" Render Allergens list ");
		}

		if (((allergensList == null) || allergensList.isEmpty()) && ((groupingAllergensList == null) || groupingAllergensList.isEmpty())) {
			return decorate("");
		}

		Locale currentLocale = I18NUtil.getLocale();
		String separator = getLocaleSeparator(allergensSeparator);

		List<NodeRef> filtered = new ArrayList<>();
		if (allergensList != null) {
			for (NodeRef allergen : allergensList) {
				if (!isAllergenDisableForLocale(allergen)) {
					filtered.add(allergen);
				}
			}
		}

		String rendered;
		if (involuntary) {
			List<NodeRef> voluntary = new ArrayList<>();
			for (NodeRef allergen : allVoluntaryAllergenSet()) {
				if (!isAllergenDisableForLocale(allergen)) {
					voluntary.add(allergen);
				}
			}
			List<NodeRef> groupingFiltered = new ArrayList<>();
			if (groupingAllergensList != null) {
				for (NodeRef allergen : groupingAllergensList) {
					if (!isAllergenDisableForLocale(allergen)) {
						groupingFiltered.add(allergen);
					}
				}
			}
			rendered = AllergenHelper.renderInvoluntaryAllergens(filtered, groupingFiltered, voluntary, currentLocale, separator, mlNodeService,
					associationService);
		} else {
			rendered = AllergenHelper.renderAllergens(filtered, currentLocale, separator, mlNodeService);
		}

		return decorate(rendered);

	}

	/**
	 * <p>
	 * renderAsHtmlTable.
	 * </p>
	 *
	 * @return a {@link java.lang.String} object.
	 */
	public String renderAsHtmlTable() {
		return renderAsHtmlTable(null, false);
	}

	/**
	 * <p>
	 * renderAsHtmlTable.
	 * </p>
	 *
	 * @param styleCss
	 *            a {@link java.lang.String} object.
	 * @param showTotal
	 *            a boolean.
	 * @return a {@link java.lang.String} object.
	 */
	public String renderAsHtmlTable(String styleCss, boolean showTotal) {
		return renderAsHtmlTable(styleCss, showTotal, false);
	}

	/**
	 * <p>
	 * renderAsHtmlTable.
	 * </p>
	 *
	 * @param styleCss
	 *            a {@link java.lang.String} object.
	 * @param showTotal
	 *            a boolean.
	 * @return a {@link java.lang.String} object.
	 * @param force100PercForTable a boolean
	 */
	public String renderAsHtmlTable(String styleCss, boolean showTotal, boolean force100PercForTable) {
		StringBuilder ret = new StringBuilder();
		StringBuilder tableContent = new StringBuilder();

		BigDecimal total = getTotal(lblCompositeContext, new QtyColumn(htmlTableRowFormat, false));
		BigDecimal totalWithYield = getTotal(lblCompositeContext, new QtyColumn(htmlTableRowFormat, true));

		ret.append("<table class=\"labelingTable\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\""
				+ ((styleCss == null) || (styleCss).isBlank() ? "border: solid 1px; border-collapse:collapse" : styleCss) + "\" rules=\"none\">");

		if ((htmlTableHeaderFormat != null) && !htmlTableHeaderFormat.isBlank()) {
			ret.append(new MessageFormat(htmlTableHeaderFormat, getContentLocale())
					.format(new Object[] { I18NUtil.getMessage("bcpg_bcpgmodel.association.bcpg_ingListIng.title"),
							I18NUtil.getMessage("bcpg_bcpgmodel.property.bcpg_ingListQtyPerc.title"),
							I18NUtil.getMessage("bcpg_bcpgmodel.association.bcpg_ingListGeoOrigin.title"),
							I18NUtil.getMessage("bcpg_bcpgmodel.association.bcpg_ingListBioOrigin.title"),
							I18NUtil.getMessage("bcpg_bcpgmodel.property.bcpg_ingListQtyPercWithYield.title") }));
		}

		ret.append("<tbody>");

		boolean first = true;
		String firstLabel = "";
		Double firstQtyPerc = 0d;
		Double firstQtyPercWithYield = 0d;
		LabelingComponent firstLabelingComponent = null;
		String firstGeo = "";
		String firstOtherGeo = "";
		String firstBio = "";
		String firstAdditionalInformation = "";
		QtyColumn withYieldColumn = new QtyColumn(htmlTableRowFormat, true);
		DisplayedQtyColumns displayedColumns = DisplayedQtyColumns.of(htmlTableRowFormat);
		BigDecimal displayedTotalWithYield = BigDecimal.valueOf(0d);
		for (Map.Entry<IngTypeItem, List<LabelingComponent>> kv : getSortedIngListByType(lblCompositeContext).entrySet()) {

			if ((kv.getKey() != null) && (getLegalIngName(kv.getKey(), null, false, false) != null)) {

				Double qtyPerc = roundedDouble(computeQtyPerc(lblCompositeContext, kv.getKey(), DEFAULT_RATIO, false));
				Double volumePerc = roundedDouble(computeVolumePerc(lblCompositeContext, kv.getKey(), DEFAULT_RATIO, false));
				Double qtyPercWithYield = roundedDouble(computeQtyPerc(lblCompositeContext, kv.getKey(), DEFAULT_RATIO, true));
				Double volumePercWithYield = roundedDouble(computeVolumePerc(lblCompositeContext, kv.getKey(), DEFAULT_RATIO, true));

				qtyPerc = (useVolume ? volumePerc : qtyPerc);
				qtyPercWithYield = (useVolume ? volumePercWithYield : qtyPercWithYield);

				boolean shouldSkipWithYield = shouldSkip(kv.getKey(), qtyPercWithYield);

				String ingTypeLegalName = getLegalIngName(kv.getKey(), null,
						((kv.getValue().size() > 1) || (!kv.getValue().isEmpty() && kv.getValue().get(0).isPlural())), false);

				if (isDoNotDetails(kv.getKey())) {
					ingTypeLegalName = createAllergenAwareLabel(ingTypeLegalName, kv.getValue());
				}

				String geoOriginsLabel = createGeoOriginsLabel(null, kv.getValue(), PlaceOfActivityTypeCode.LAST_PROCESSING);
				String otherGeoOriginsLabel = createGeoOriginsLabel(null, kv.getValue(), PlaceOfActivityTypeCode.EMPTY);
				String bioOriginsLabel = createBioOriginsLabel(null, kv.getValue());
				String additionalInformation = createAdditionalInformationLabel(kv.getValue());
				NodeRef origNodeRef = kv.getKey().getOrigNodeRef() != null ? kv.getKey().getOrigNodeRef() : kv.getKey().getNodeRef();

				String subLabel = getIngTextFormat(kv.getKey(), qtyPerc, kv.getValue().size() > 1).format(new Object[] { ingTypeLegalName, null,
						isDoNotDetails(origNodeRef) ? null
								: renderLabelingComponent(lblCompositeContext, kv.getValue(), true, DEFAULT_RATIO,
										ingsLabelingWithYield && force100Perc ? totalWithYield : null, true, true),
						geoOriginsLabel, bioOriginsLabel, additionalInformation, otherGeoOriginsLabel });

				// The quantity of an ingredient type group is always printed, so only its quantity after yield can empty the row
				if ((subLabel != null) && !subLabel.isEmpty() && displayedColumns.isRowDisplayed(false, shouldSkipWithYield)) {

					if (force100Perc && (totalWithYield != null) && (qtyPercWithYield != null)) {
						qtyPercWithYield = roundedDouble(
								BigDecimal.valueOf(qtyPercWithYield).divide(totalWithYield, PRECISION).multiply(BigDecimal.valueOf(1d), PRECISION));
					}
					displayedTotalWithYield = addDisplayedQty(displayedTotalWithYield, kv.getKey(),
							shouldSkipWithYield ? null : qtyPercWithYield, withYieldColumn);

					if (first) {
						first = false;
						firstLabelingComponent = kv.getKey();
						firstLabel = subLabel;
						firstQtyPerc = qtyPerc;
						firstQtyPercWithYield = qtyPercWithYield;
						firstGeo = geoOriginsLabel != null ? geoOriginsLabel : "";
						firstBio = bioOriginsLabel != null ? bioOriginsLabel : "";
						firstAdditionalInformation = additionalInformation != null ? additionalInformation : "";
						firstOtherGeo = otherGeoOriginsLabel != null ? otherGeoOriginsLabel : "";
					} else {

						boolean showPerc = showPerc(kv.getKey());

						tableContent.append(getHtmlTableRowFormat(htmlTableRowFormat, kv.getKey(), qtyPerc, qtyPercWithYield, false)
								.format(new Object[] { decorate(subLabel), showPerc ? formatQty(kv.getKey(), qtyPerc, false) : null,
										geoOriginsLabel != null ? decorate(geoOriginsLabel) : "",
										bioOriginsLabel != null ? decorate(bioOriginsLabel) : "",
										showPerc && !shouldSkipWithYield ? formatQty(kv.getKey(), qtyPercWithYield, false) : null,
										otherGeoOriginsLabel, additionalInformation }));
					}

				}

			} else {

				for (LabelingComponent component : kv.getValue()) {

					Double qtyPerc = roundedDouble(computeQtyPerc(lblCompositeContext, component, DEFAULT_RATIO, false));
					Double volumePerc = roundedDouble(computeVolumePerc(lblCompositeContext, component, DEFAULT_RATIO, false));

					Double qtyPercWithYield = roundedDouble(computeQtyPerc(lblCompositeContext, component, DEFAULT_RATIO, true));
					Double volumePercWithYield = roundedDouble(computeVolumePerc(lblCompositeContext, component, DEFAULT_RATIO, true));

					String ingName = getLegalIngName(component, null, false, false);
					String geoOriginsLabel = createGeoOriginsLabel(null, component.getGeoOriginsByPlaceOfActivity(),
							PlaceOfActivityTypeCode.LAST_PROCESSING);
					String otherGeoOriginsLabel = createGeoOriginsLabel(null, component.getGeoOriginsByPlaceOfActivity(),
							PlaceOfActivityTypeCode.EMPTY);
					String bioOriginsLabel = createBioOriginsLabel(null, component.getBioOrigins());
					String additionalInformation = createAdditionalInformationLabel(component.getAdditionalInformation());

					qtyPerc = (useVolume ? volumePerc : qtyPerc);
					qtyPercWithYield = (useVolume ? volumePercWithYield : qtyPercWithYield);

					boolean shouldSkip = shouldSkip(component, qtyPerc);
					boolean shouldSkipWithYield = shouldSkip(component, qtyPercWithYield);

					if (displayedColumns.isRowDisplayed(shouldSkip, shouldSkipWithYield)) {

						String subLabel = "";
						if (component instanceof CompositeLabeling) {
							BigDecimal subRatio = computeSubIngsRatio(lblCompositeContext, component, DEFAULT_RATIO);

							if (DeclarationType.Kit.equals(((CompositeLabeling) component).getDeclarationType()) || computePercByParent) {
								subRatio = DEFAULT_RATIO;
							}

							subLabel = getIngTextFormat(component, qtyPerc, ((CompositeLabeling) component).getIngList().size() > 1)
									.format(new Object[] { ingName, qtyPerc, renderCompositeIng((CompositeLabeling) component, subRatio,
											ingsLabelingWithYield && force100Perc ? totalWithYield : null, true, true), geoOriginsLabel, bioOriginsLabel,
											additionalInformation, otherGeoOriginsLabel });

						} else {
							logger.error(String.format(UNSUPPORTED_ING_TYPE, component.getName()));
						}

						if ((subLabel != null) && !subLabel.isEmpty()) {

							if (force100Perc && (totalWithYield != null) && (qtyPercWithYield != null)) {
								qtyPercWithYield = roundedDouble(BigDecimal.valueOf(qtyPercWithYield).divide(totalWithYield, PRECISION)
										.multiply(BigDecimal.valueOf(1d), PRECISION));
							}
							displayedTotalWithYield = addDisplayedQty(displayedTotalWithYield, component,
									shouldSkipWithYield ? null : qtyPercWithYield, withYieldColumn);

							if (first) {
								firstLabelingComponent = component;
								first = false;
								firstLabel = subLabel;
								firstQtyPerc = qtyPerc;
								firstQtyPercWithYield = qtyPercWithYield;
								firstGeo = geoOriginsLabel != null ? geoOriginsLabel : "";
								firstBio = bioOriginsLabel != null ? bioOriginsLabel : "";
								firstAdditionalInformation = additionalInformation != null ? additionalInformation : "";
								firstOtherGeo = otherGeoOriginsLabel != null ? otherGeoOriginsLabel : "";
							} else {
								boolean showPerc = showPerc(component);

								tableContent.append(getHtmlTableRowFormat(htmlTableRowFormat, component, qtyPerc, qtyPercWithYield, false).format(
										new Object[] { decorate(subLabel), showPerc && !shouldSkip ? formatQty(component, qtyPerc, false) : null,
												geoOriginsLabel != null ? decorate(geoOriginsLabel) : "",
												bioOriginsLabel != null ? decorate(bioOriginsLabel) : "",
												showPerc && !shouldSkipWithYield ? formatQty(component, qtyPercWithYield, false) : null,
												otherGeoOriginsLabel, additionalInformation }));
							}

						}

					} else {
						logger.debug(String.format(REMOVING_NULL_QTY, ingName));
					}

				}
			}

		}

		if (force100PercForTable) {

			BigDecimal diffValue = BigDecimal.valueOf(1d).subtract(total);
			total = total.add(diffValue);
			firstQtyPerc = roundeedValue(firstLabelingComponent, firstQtyPerc, new QtyColumn(htmlTableRowFormat, false))
					+ roundedDouble(diffValue);

		}

		if (force100Perc && (totalWithYield != null) && (firstQtyPercWithYield != null) && (firstQtyPercWithYield > 0d)) {
			// The rows after yield are divided by their total: the footer shows 100 % and the first row takes the rounding gap
			BigDecimal withYieldGap = BigDecimal.valueOf(1d).subtract(displayedTotalWithYield);
			firstQtyPercWithYield = roundeedValue(firstLabelingComponent, firstQtyPercWithYield, withYieldColumn) + roundedDouble(withYieldGap);
			totalWithYield = BigDecimal.valueOf(1d);
		}

		ret.append(
				getHtmlTableRowFormat(htmlTableRowFormat, firstLabelingComponent, firstQtyPerc, firstQtyPercWithYield,
						force100PercForTable)
								.format(new Object[] { decorate(firstLabel),
										showPerc(firstLabelingComponent) ? formatQty(firstLabelingComponent, firstQtyPerc, force100PercForTable)
												: null,
										decorate(firstGeo), decorate(firstBio),
										showPerc(firstLabelingComponent) ? formatQty(firstLabelingComponent, firstQtyPercWithYield, false) : null,
										firstOtherGeo, firstAdditionalInformation }));

		ret.append(tableContent);

		if (showTotal && (total.doubleValue() > 0)) {
			ret.append(applyTotalRoundingMode(new MessageFormat(htmlTableFooterFormat, getContentLocale())).format(new Object[] {
					I18NUtil.getMessage("entity.datalist.item.details.total"), roundedDouble(total), "", "", roundedDouble(totalWithYield) }));
		}

		ret.append("</tbody></table>");
		return ret.toString().replaceAll(" null| \\(null\\)| \\(\\)| \\[null\\]", "").replace(">null<", "><");

	}

	/**
	 * <p>One of the two percentage columns of a labeling table, the quantity and the quantity after yield.</p>
	 *
	 * @param rowFormat the row format the column is displayed with, null to round on the default percentage format
	 * @param withYield true for the "quantity after yield" column, which is the second number of a row
	 */
	private record QtyColumn(String rowFormat, boolean withYield) {
	}

	/**
	 * <p>The quantity columns a labeling table row format shows: the quantity {@code {1}} and the quantity after
	 * yield {@code {4}}.</p>
	 *
	 * @param qty true when the row format shows the quantity
	 * @param qtyWithYield true when the row format shows the quantity after yield
	 */
	record DisplayedQtyColumns(boolean qty, boolean qtyWithYield) {

		private static final Pattern QTY_ARGUMENT = Pattern.compile("\\{" + QTY_ARGUMENT_INDEX + "[,}]");

		private static final Pattern QTY_WITH_YIELD_ARGUMENT = Pattern.compile("\\{" + QTY_WITH_YIELD_ARGUMENT_INDEX + "[,}]");

		/**
		 * <p>Reads the quantity columns of a row format, on its normalized pattern so that quoted braces are not
		 * taken for an argument.</p>
		 *
		 * @param rowFormat the row format, null when there is none
		 * @return the quantity columns shown by the row format
		 */
		static DisplayedQtyColumns of(String rowFormat) {
			if ((rowFormat == null) || rowFormat.isBlank()) {
				return new DisplayedQtyColumns(false, false);
			}
			String pattern = new MessageFormat(rowFormat, Locale.ROOT).toPattern();
			return new DisplayedQtyColumns(QTY_ARGUMENT.matcher(pattern).find(), QTY_WITH_YIELD_ARGUMENT.matcher(pattern).find());
		}

		/**
		 * <p>Tells whether a row is generated: a row whose shown quantity columns are all to be skipped would only
		 * display empty cells, so it is left out. A row format showing no quantity keeps a row as long as one of its
		 * quantities is not skipped.</p>
		 *
		 * @param qtySkipped true when the quantity of the row is to be skipped
		 * @param qtyWithYieldSkipped true when the quantity after yield of the row is to be skipped
		 * @return true when the row is generated
		 */
		boolean isRowDisplayed(boolean qtySkipped, boolean qtyWithYieldSkipped) {
			if (!qty && !qtyWithYield) {
				return !(qtySkipped && qtyWithYieldSkipped);
			}
			return (qty && !qtySkipped) || (qtyWithYield && !qtyWithYieldSkipped);
		}
	}

	/**
	 * <p>Tells whether a row of the flat table is generated, once its quantity is kept: a flat row format that only
	 * shows the quantity after yield leaves out the rows whose quantity after yield is skipped (#39764).</p>
	 *
	 * @param component the component of the row
	 * @param qtyPercWithYield the quantity after yield of the row
	 * @return true when the row is generated
	 */
	private boolean isFlatRowDisplayed(LabelingComponent component, Double qtyPercWithYield) {
		DisplayedQtyColumns columns = flatDisplayedColumns != null ? flatDisplayedColumns : DisplayedQtyColumns.of(htmlFlatTableRowFormat);
		return columns.isRowDisplayed(false, shouldSkip(component, qtyPercWithYield));
	}

	/**
	 * <p>Rounds a quantity the way the given column of a labeling table displays it.</p>
	 *
	 * @param component a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @param qty a {@link java.lang.Double} object
	 * @param column a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext.QtyColumn} object
	 * @return a {@link java.lang.Double} object
	 */
	private Double roundeedValue(LabelingComponent component, Double qty, QtyColumn column) {
		QtyFormater qtyFormater = getQtyFormater(component, qty, false);

		if (qtyFormater != null) {
			return qtyFormater.round(qty);
		}

		return getDefaultQtyFormater(getQtyDecimalFormat(column), qty).round(qty);
	}

	/**
	 * <p>Adds a row of a labeling table to the total of a column, rounded as the row displays it.</p>
	 *
	 * @param total the total of the rows already displayed
	 * @param component the component of the row
	 * @param qty the quantity of the row in the column, null or 0 when the row shows none
	 * @param column the column summed
	 * @return the total including the row
	 */
	private BigDecimal addDisplayedQty(BigDecimal total, LabelingComponent component, Double qty, QtyColumn column) {
		if ((qty == null) || (qty <= 0d)) {
			return total;
		}
		return total.add(BigDecimal.valueOf(roundeedValue(component, qty, column)));
	}

	/**
	 * <p>The decimal format a table column displays its percentages with.</p>
	 *
	 * A fresh format is built on each call: applying an automatic precision only ever raises the number of decimals
	 * of a format, so a shared instance would keep the precision of the smallest value it has seen.
	 *
	 * @param column a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext.QtyColumn} object
	 * @return a {@link java.text.DecimalFormat} object, null when the row format holds no number
	 */
	private DecimalFormat getQtyDecimalFormat(QtyColumn column) {
		if (column.rowFormat() == null) {
			return null;
		}

		return getColumnDecimalFormat(new MessageFormat(column.rowFormat(), getContentLocale()),
				column.withYield() ? QTY_WITH_YIELD_ARGUMENT_INDEX : QTY_ARGUMENT_INDEX);
	}

	/**
	 * <p>The decimal format of one argument of a row format, found by its argument index and not by its rank in the
	 * pattern: a row format may show the quantity after yield {@code {4}} without the quantity {@code {1}}.</p>
	 *
	 * @param messageFormat the row format
	 * @param argumentIndex {@link #QTY_ARGUMENT_INDEX} or {@link #QTY_WITH_YIELD_ARGUMENT_INDEX}
	 * @return the decimal format of the argument, shared with the message format, or null when the argument is not
	 *         formatted as a number
	 */
	private static DecimalFormat getColumnDecimalFormat(MessageFormat messageFormat, int argumentIndex) {
		Format[] formatsByArgument = messageFormat.getFormatsByArgumentIndex();
		if ((argumentIndex < formatsByArgument.length) && (formatsByArgument[argumentIndex] instanceof DecimalFormat decimalFormat)) {
			return decimalFormat;
		}
		return null;
	}

	/**
	 * <p>The row format of a labeling table, with the precision of its quantity columns set for this row.</p>
	 *
	 * @param rowFormat the row format, {@code {1}} being the quantity and {@code {4}} the quantity after yield
	 * @param component the component of the row
	 * @param qtyPerc the quantity of the row
	 * @param qtyPercWithYield the quantity after yield of the row
	 * @param isForce100Perc true for the row that takes the rounding gap of a table forced to 100 %
	 * @return the row format to apply to the row
	 */
	MessageFormat getHtmlTableRowFormat(String rowFormat, LabelingComponent component, Double qtyPerc, Double qtyPercWithYield,
			boolean isForce100Perc) {

		MessageFormat messageFormat = new MessageFormat(rowFormat, getContentLocale());

		DecimalFormat qtyFormat = getColumnDecimalFormat(messageFormat, QTY_ARGUMENT_INDEX);
		if (qtyFormat != null) {
			if (isForce100Perc) {
				applyRoundingGapPrecision(qtyFormat, qtyPerc);
			} else {
				applyColumnPrecision(qtyFormat, component, qtyPerc);
			}
		}

		DecimalFormat withYieldFormat = getColumnDecimalFormat(messageFormat, QTY_WITH_YIELD_ARGUMENT_INDEX);
		if (withYieldFormat != null) {
			applyColumnPrecision(withYieldFormat, component, qtyPercWithYield);
		}

		return messageFormat;
	}

	/**
	 * <p>Sets the precision of a quantity column from the formatter of the component, or from the quantity itself.</p>
	 *
	 * @param decimalFormat the format of the column
	 * @param component the component of the row
	 * @param qty the quantity displayed in the column
	 */
	private void applyColumnPrecision(DecimalFormat decimalFormat, LabelingComponent component, Double qty) {
		QtyFormater qtyFormater = getQtyFormater(component, qty, false);

		if (qtyFormater != null) {
			decimalFormat.applyPattern(qtyFormater.getDecimalFormat().toPattern());
			applyAutomaticPrecicion(decimalFormat, qty, qtyFormater.getRoundingMode(), false);
		} else {
			applyAutomaticPrecicion(decimalFormat, qty, defaultRoundingMode, false);
		}
	}

	/**
	 * <p>Sets the precision of the row that takes the rounding gap of a table forced to 100 %.</p>
	 *
	 * The row keeps the decimals of the row format, and shows more only when the gap holds more, as when it comes
	 * from a small row displayed with an automatic precision: the rows then still add up to the total. The binary
	 * noise of the sum is dropped at {@code maxPrecision} decimals.
	 *
	 * @param decimalFormat the format of the quantity column
	 * @param qty the quantity of the row, including the rounding gap
	 */
	private void applyRoundingGapPrecision(DecimalFormat decimalFormat, Double qty) {
		decimalFormat.setRoundingMode(RoundingMode.HALF_UP);
		decimalFormat.setMinimumIntegerDigits(1);
		if (qty == null) {
			return;
		}

		int multiplierDigits = (int) Math.round(Math.log10(decimalFormat.getMultiplier()));
		int qtyDecimals = BigDecimal.valueOf(qty).setScale(maxPrecision + multiplierDigits, RoundingMode.HALF_UP).stripTrailingZeros().scale()
				- multiplierDigits;
		decimalFormat.setMaximumFractionDigits(Math.max(decimalFormat.getMaximumFractionDigits(), Math.min(qtyDecimals, maxPrecision)));
	}

	/**
	 * <p>formatQty.</p>
	 *
	 * @param component a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @param qtyPerc a {@link java.lang.Double} object
	 * @param isForce100Perc a boolean
	 * @return a {@link java.lang.Double} object
	 */
	private Double formatQty(LabelingComponent component, Double qtyPerc, boolean isForce100Perc) {
		QtyFormater qtyFormater = getQtyFormater(component, qtyPerc, false);

		if ((qtyFormater != null) && !(isForce100Perc)) {
			return qtyFormater.apply(qtyPerc);
		}
		return qtyPerc;
	}

	/**
	 * <p>
	 * renderAsFlatHtmlTable.
	 * </p>
	 *
	 * @return a {@link java.lang.String} object.
	 */
	public String renderAsFlatHtmlTable() {
		return renderAsFlatHtmlTable("border-collapse:collapse", false);
	}

	/**
	 * <p>
	 * renderAsFlatHtmlTable.
	 * </p>
	 *
	 * @param styleCss
	 *            a {@link java.lang.String} object.
	 * @param showTotal
	 *            a boolean.
	 * @return a {@link java.lang.String} object.
	 */
	public String renderAsFlatHtmlTable(String styleCss, boolean showTotal) {
		return renderAsFlatHtmlTable(styleCss, showTotal, false);
	}

	private static class HtmlTableStruct {
		String label;
		Double qtyPerc;
		Double qtyPercWithYield;
		String geoOriginsLabel;
		String otherGeoOriginsLabel;
		String bioOriginsLabel;
		String additionalInformation;
		Integer level;
		LabelingComponent component;

		public HtmlTableStruct(LabelingComponent component, String label, Double qtyPerc, Double qtyPercWithYield, String geoOriginsLabel,
				String otherGeoOriginsLabel, String bioOriginsLabel, String additionalInformation, Integer level) {
			this.component = component;
			this.label = label;
			this.geoOriginsLabel = geoOriginsLabel;
			this.otherGeoOriginsLabel = otherGeoOriginsLabel;
			this.bioOriginsLabel = bioOriginsLabel;
			this.additionalInformation = additionalInformation;
			this.qtyPerc = qtyPerc;
			this.qtyPercWithYield = qtyPercWithYield;
			this.level = level;
		}

	}

	/**
	 * <p>
	 * renderAsFlatHtmlTable.
	 * </p>
	 *
	 * @param styleCss
	 *            a {@link java.lang.String} object.
	 * @param showTotal
	 *            a boolean.
	 * @param force100Perc
	 *            a boolean.
	 * @return a {@link java.lang.String} object.
	 */
	public String renderAsFlatHtmlTable(String styleCss, boolean showTotal, boolean force100Perc) {

		StringBuilder tableContent = new StringBuilder();
		StringBuilder ret = new StringBuilder();

		try {
			shouldBreakIngType = true;

			tableContent.append("<table class=\"labelingTable\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\""
					+ ((styleCss == null) || (styleCss).isBlank() ? "border: solid 1px; border-collapse:collapse" : styleCss) + "\" rules=\"none\">");

			flatDisplayedColumns = DisplayedQtyColumns.of(htmlFlatTableRowFormat);
			List<HtmlTableStruct> flatList = flatCompositeLabeling(lblCompositeContext, DEFAULT_RATIO, DEFAULT_RATIO, 0);
			BigDecimal total = getFlatTotal(flatList, new QtyColumn(htmlFlatTableRowFormat, false));
			BigDecimal totalWithYield = getFlatTotalWithYield(flatList);

			if (!flatList.isEmpty()) {

				if ((htmlFlatTableHeaderFormat != null) && !htmlFlatTableHeaderFormat.isBlank()) {
					tableContent.append(new MessageFormat(htmlFlatTableHeaderFormat, getContentLocale())
							.format(new Object[] { I18NUtil.getMessage("bcpg_bcpgmodel.association.bcpg_ingListIng.title"),
									I18NUtil.getMessage("bcpg_bcpgmodel.property.bcpg_ingListQtyPerc.title"),
									I18NUtil.getMessage("bcpg_bcpgmodel.association.bcpg_ingListGeoOrigin.title"),
									I18NUtil.getMessage("bcpg_bcpgmodel.association.bcpg_ingListBioOrigin.title"),
									I18NUtil.getMessage("bcpg_bcpgmodel.property.bcpg_ingListQtyPercWithYield.title") }));
				}

				tableContent.append("<tbody>");

				boolean first = true;
				for (HtmlTableStruct tmp : flatList) {

					if (first && force100Perc) {
						first = false;
					} else {

						Double qtyPercWithYield = tmp.qtyPercWithYield;
						boolean showPerc = showPerc(tmp.component);

						ret.append(getHtmlTableRowFormat(htmlFlatTableRowFormat, tmp.component, tmp.qtyPerc, qtyPercWithYield, false)
								.format(new Object[] { indent(decorate(tmp.label), tmp.level),
										showPerc ? formatQty(tmp.component, tmp.qtyPerc, false) : null, decorate(tmp.geoOriginsLabel),
										decorate(tmp.bioOriginsLabel), showPerc ? formatQty(tmp.component, qtyPercWithYield, false) : null,
										tmp.otherGeoOriginsLabel, tmp.additionalInformation }));

					}
				}

				if (force100Perc) {
					BigDecimal diffValue = BigDecimal.valueOf(1d).subtract(total);

					total = total.add(diffValue);

					Double qtyPerc = roundeedValue(flatList.get(0).component, flatList.get(0).qtyPerc,
							new QtyColumn(htmlFlatTableRowFormat, false)) + roundedDouble(diffValue);

					Double qtyPercWithYield = flatList.get(0).qtyPercWithYield;

					tableContent.append(getHtmlTableRowFormat(htmlFlatTableRowFormat, flatList.get(0).component, qtyPerc, qtyPercWithYield,
							force100Perc)
									.format(new Object[] { decorate(flatList.get(0).label),
											formatQty(flatList.get(0).component, qtyPerc, force100Perc),
											decorate(flatList.get(0).geoOriginsLabel), decorate(flatList.get(0).bioOriginsLabel),
											formatQty(flatList.get(0).component, qtyPercWithYield, false), flatList.get(0).otherGeoOriginsLabel,
											flatList.get(0).additionalInformation }));

				}
				tableContent.append(ret);

				if (showTotal && (total.doubleValue() > 0)) {
					tableContent.append(applyTotalRoundingMode(new MessageFormat(htmlFlatTableFooterFormat, getContentLocale()))
							.format(new Object[] { I18NUtil.getMessage("entity.datalist.item.details.total"), roundedDouble(total), null, null,
									roundedDouble(totalWithYield) }));
				}
			}

			tableContent.append("</tbody></table>");

			return tableContent.toString().replaceAll(" null| \\(null\\)| \\(\\)| \\[null\\]", "").replace(">null<", "><");
		} finally {
			shouldBreakIngType = false;
		}

	}

	/**
	 * <p>The total of the flat table, summed on its rows as they are displayed.</p>
	 *
	 * The tree table rounds each ingredient type as a whole, but the flat table shows one row per ingredient of the
	 * type: summing the types would round the emulsifiers once whereas two rows are rounded on their own, and the
	 * total would no longer be the sum of the rows (#36438). Only the rows of the first level are summed, the sub
	 * ingredients being a breakdown of their parent.
	 *
	 * The rows are rounded on the row format of the table, which a preference rule can set to more decimals than the
	 * default percentage format: rounding the total on the default format instead would display a total that is not
	 * the sum of the rows, 99,921 % for rows summing to 100,0007 % (#36438).
	 *
	 * @param flatList a {@link java.util.List} object, the rows of the table
	 * @param column a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext.QtyColumn} object, the
	 *            column to sum
	 * @return a {@link java.math.BigDecimal} object
	 */
	private BigDecimal getFlatTotal(List<HtmlTableStruct> flatList, QtyColumn column) {
		BigDecimal total = BigDecimal.valueOf(0d);

		for (HtmlTableStruct row : flatList) {
			Double qtyPerc = column.withYield() ? row.qtyPercWithYield : row.qtyPerc;

			if ((row.level == 0) && (qtyPerc != null) && (qtyPerc > 0)) {
				total = total.add(BigDecimal.valueOf(roundeedValue(row.component, qtyPerc, column)));
			}
		}

		return total;
	}

	/**
	 * <p>The "with yield" total of the flat table, which is the yield itself when the labeling is not computed after
	 * yield.</p>
	 *
	 * @param flatList a {@link java.util.List} object, the rows of the table
	 * @return a {@link java.math.BigDecimal} object
	 */
	private BigDecimal getFlatTotalWithYield(List<HtmlTableStruct> flatList) {
		if (!ingsLabelingWithYield && (yield != null) && (yield != 0)) {
			return BigDecimal.valueOf(yield).divide(BigDecimal.valueOf(100d), PRECISION);
		}

		return getFlatTotal(flatList, new QtyColumn(htmlFlatTableRowFormat, true));
	}

	/**
	 * <p>indent.</p>
	 *
	 * @param label a {@link java.lang.String} object
	 * @param level a {@link java.lang.Integer} object
	 * @return a {@link java.lang.String} object
	 */
	private String indent(String label, Integer level) {
		if ((level != null) && (level > 0)) {
			StringBuilder indent = new StringBuilder();
			for (int i = 0; i < level; i++) {
				indent.append("&nbsp;&nbsp;");
			}
			return indent.append(label).toString();

		}

		return label;
	}

	/**
	 * <p>Flattens a labeling tree into the rows of the table, which carries a "without yield" and a "with yield"
	 * column side by side.</p>
	 *
	 * Each column needs its own ratio : sharing one leaves the sub ingredients of the second column scaled in the
	 * space of the first, so the bracket repeats the raw percentages after the yield (#34758).
	 *
	 * @param parent a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param ratio a {@link java.math.BigDecimal} object, the ratio of the "without yield" column
	 * @param ratioWithYield a {@link java.math.BigDecimal} object, the ratio of the "with yield" column
	 * @param level a {@link java.lang.Integer} object
	 * @return a {@link java.util.List} object
	 */
	private List<HtmlTableStruct> flatCompositeLabeling(CompositeLabeling parent, BigDecimal ratio, BigDecimal ratioWithYield, Integer level) {
		List<HtmlTableStruct> ret = new ArrayList<>();

		for (Map.Entry<IngTypeItem, List<LabelingComponent>> kv : getSortedIngListByType(parent).entrySet()) {

			for (LabelingComponent component : kv.getValue()) {

				Double qtyPerc = roundedDouble(computeQtyPerc(parent, component, ratio));
				Double volumePerc = roundedDouble(computeVolumePerc(parent, component, ratio));

				qtyPerc = (useVolume ? volumePerc : qtyPerc);

				Double qtyPercWithYield = roundedDouble(computeQtyPerc(parent, component, ratioWithYield, true));
				Double volumePercWithYield = roundedDouble(computeVolumePerc(parent, component, ratioWithYield, true));

				qtyPercWithYield = (useVolume ? volumePercWithYield : qtyPercWithYield);

				String ingName = getLegalIngName(component, qtyPerc, false, false);

				if ((kv.getKey() != null) && (getLegalIngName(kv.getKey(), null, false, false) != null)) {

					String ingTypeLegalName = getLegalIngName(kv.getKey(), null,
							((kv.getValue().size() > 1) || (!kv.getValue().isEmpty() && kv.getValue().get(0).isPlural())), false);

					if (isDoNotDetails(kv.getKey())) {
						ingTypeLegalName = createAllergenAwareLabel(ingTypeLegalName, kv.getValue());
					}

					NodeRef origNodeRef = kv.getKey().getOrigNodeRef() != null ? kv.getKey().getOrigNodeRef() : kv.getKey().getNodeRef();

					ingName = getIngTextFormat(kv.getKey(), qtyPerc, false)
							.format(new Object[] { ingTypeLegalName, null, isDoNotDetails(origNodeRef) ? null : ingName, null });

				}

				String geoOriginsLabel = createGeoOriginsLabel(component.getNodeRef(), List.of(component),
						PlaceOfActivityTypeCode.LAST_PROCESSING);
				String otherGeoOriginsLabel = createGeoOriginsLabel(component.getNodeRef(), List.of(component),
						PlaceOfActivityTypeCode.EMPTY);
				String bioOriginsLabel = createBioOriginsLabel(component.getNodeRef(), List.of(component));
				String additionalInformation = createAdditionalInformationLabel(component.getAdditionalInformation());

				if (!shouldSkip(component, qtyPerc) && isFlatRowDisplayed(component, qtyPercWithYield)) {
					if (component instanceof CompositeLabeling) {
						// One ratio per column : the sub ingredients of the "with yield" column must be scaled in
						// that space, otherwise the bracket repeats the raw percentages after the yield (#34758).
						BigDecimal subRatio = computeSubIngsRatio(parent, component, ratio, false);
						BigDecimal subRatioWithYield = computeSubIngsRatio(parent, component, ratioWithYield, true);
						if (DeclarationType.Kit.equals(((CompositeLabeling) component).getDeclarationType()) || computePercByParent) {
							subRatio = DEFAULT_RATIO;
							subRatioWithYield = DEFAULT_RATIO;
						}

						ret.add(new HtmlTableStruct(component, ingName, qtyPerc, qtyPercWithYield, geoOriginsLabel != null ? geoOriginsLabel : "",
								otherGeoOriginsLabel != null ? otherGeoOriginsLabel : "", bioOriginsLabel != null ? bioOriginsLabel : "",
								additionalInformation, level));

						ret.addAll(flatCompositeLabeling((CompositeLabeling) component, subRatio, subRatioWithYield, level + 1));

					} else {
						logger.error(String.format(UNSUPPORTED_ING_TYPE, component.getName()));
					}

				} else {
					logger.debug(String.format(REMOVING_NULL_QTY, ingName));
				}

			}
		}

		return ret;
	}

	/**
	 * <p>isDoNotDetails.</p>
	 *
	 * @param ingTypeItem a {@link fr.becpg.repo.product.data.ing.IngTypeItem} object
	 * @return a boolean
	 */
	private boolean isDoNotDetails(IngTypeItem ingTypeItem) {
		return isDoNotDetails(ingTypeItem.getOrigNodeRef() != null ? ingTypeItem.getOrigNodeRef() : ingTypeItem.getNodeRef())
				|| ((ingTypeItem.getDecThreshold() != null) && (ingTypeItem.getQty(ingsLabelingWithYield) <= (ingTypeItem.getDecThreshold() / 100)));
	}

	/**
	 * <p>isDoNotDetails.</p>
	 *
	 * @param nodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a boolean
	 */
	private boolean isDoNotDetails(NodeRef nodeRef) {

		Locale currentLocale = I18NUtil.getLocale();
		if (nodeDeclarationFilters.containsKey(nodeRef)) {
			for (DeclarationFilterRule declarationFilter : nodeDeclarationFilters.get(nodeRef)) {
				if (DeclarationType.DoNotDetails.equals(declarationFilter.getDeclarationType())
						&& matchFormule(declarationFilter, new LabelingFormulaFilterContext(formulaService, null))
						&& declarationFilter.matchLocale(currentLocale)) {
					return true;
				}
			}

		}
		return false;
	}

	/**
	 * <p>The total the text declaration distributes over its components, rounded on the default percentage
	 * format.</p>
	 *
	 * @param compositeLabeling a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param withYield a boolean
	 * @return a {@link java.math.BigDecimal} object
	 */
	private BigDecimal getTotal(CompositeLabeling compositeLabeling, boolean withYield) {
		return getTotal(compositeLabeling, new QtyColumn(null, withYield));
	}

	/**
	 * <p>The total of a table, summed on the row format its percentages are displayed with.</p>
	 *
	 * Each row is rounded as it is displayed, so a row format set to more decimals than the default percentage
	 * format must round the total the same way, or the total is no longer the sum of the rows (#36438).
	 *
	 * @param compositeLabeling a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param column a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext.QtyColumn} object, the
	 *            column to sum
	 * @return a {@link java.math.BigDecimal} object
	 */
	private BigDecimal getTotal(CompositeLabeling compositeLabeling, QtyColumn column) {
		boolean withYield = column.withYield();
		BigDecimal total = BigDecimal.valueOf(0d);

		for (Map.Entry<IngTypeItem, List<LabelingComponent>> kv : getSortedIngListByType(compositeLabeling).entrySet()) {

			if ((kv.getKey() != null) && (getLegalIngName(kv.getKey(), null, false, false) != null)) {

				Double qtyPerc = roundedDouble(computeQtyPerc(compositeLabeling, kv.getKey(), DEFAULT_RATIO, withYield));
				Double volumePerc = roundedDouble(computeVolumePerc(compositeLabeling, kv.getKey(), DEFAULT_RATIO, withYield));
				qtyPerc = (useVolume ? volumePerc : qtyPerc);

				if ((qtyPerc != null) && (qtyPerc > 0d)) {
					total = total.add(BigDecimal.valueOf(roundeedValue(kv.getKey(), qtyPerc, column)));
				}

			} else {

				for (LabelingComponent component : kv.getValue()) {

					Double qtyPerc = roundedDouble(computeQtyPerc(compositeLabeling, component, DEFAULT_RATIO, withYield));
					Double volumePerc = roundedDouble(computeVolumePerc(compositeLabeling, component, DEFAULT_RATIO, withYield));

					qtyPerc = (useVolume ? volumePerc : qtyPerc);

					if (!shouldSkip(component, qtyPerc) && (qtyPerc != null) && (qtyPerc > 0)) {
						total = total.add(BigDecimal.valueOf(roundeedValue(component, qtyPerc, column)));

					}
				}
			}
		}
		return total;

	}

	/**
	 * <p>renderCompositeIng.</p>
	 *
	 * @param compositeLabeling a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param ratio a {@link java.math.BigDecimal} object
	 * @param total a {@link java.math.BigDecimal} object
	 * @param hideGeo a boolean
	 * @param hideBio a boolean
	 * @return a {@link java.lang.String} object
	 */
	private String renderCompositeIng(CompositeLabeling compositeLabeling, BigDecimal ratio, BigDecimal total, boolean hideGeo, boolean hideBio) {
		StringBuilder ret = new StringBuilder();
		boolean appendEOF = false;
		boolean first = true;

		boolean applySeparatorRule = true;

		for (Map.Entry<IngTypeItem, List<LabelingComponent>> kv : getSortedIngListByType(compositeLabeling).entrySet()) {

			StringBuilder toAppend = new StringBuilder();

			Double qtyPerc = null;

			BigDecimal subTotal = first || ingsLabelingWithYield ? total : null;
			if ((kv.getKey() != null) && (getLegalIngName(kv.getKey(), null, false, false) != null)) {

				qtyPerc = roundedDouble(computeQtyPerc(compositeLabeling, kv.getKey(), ratio));
				Double volumePerc = roundedDouble(computeVolumePerc(compositeLabeling, kv.getKey(), ratio));
				qtyPerc = (useVolume ? volumePerc : qtyPerc);
				if (ingsLabelingWithYield) {
					kv.getKey().setQtyWithYield(qtyPerc);
					kv.getKey().setVolumeWithYield(volumePerc);
				} else {
					kv.getKey().setQty(qtyPerc);
					kv.getKey().setVolume(volumePerc);
				}

				String ingTypeLegalName = getLegalIngName(kv.getKey(), qtyPerc,
						((kv.getValue().size() > 1) || (!kv.getValue().isEmpty() && kv.getValue().get(0).isPlural())), false);

				if (isDoNotDetails(kv.getKey())) {
					ingTypeLegalName = createAllergenAwareLabel(ingTypeLegalName, kv.getValue());
				}

				String geoOriginsLabel = createGeoOriginsLabel(kv.getKey().getNodeRef(), kv.getValue(), PlaceOfActivityTypeCode.LAST_PROCESSING);
				String otherGeoOriginsLabel = createGeoOriginsLabel(kv.getKey().getNodeRef(), kv.getValue(), PlaceOfActivityTypeCode.EMPTY);
				String bioOriginsLabel = createBioOriginsLabel(kv.getKey().getNodeRef(), kv.getValue());
				String additionalInformation = createAdditionalInformationLabel(kv.getValue());

				NodeRef origNodeRef = kv.getKey().getOrigNodeRef() != null ? kv.getKey().getOrigNodeRef() : kv.getKey().getNodeRef();

				toAppend.append(getIngTextFormat(kv.getKey(), qtyPerc, kv.getValue().size() > 1).format(new Object[] { ingTypeLegalName, qtyPerc,
						isDoNotDetails(origNodeRef) ? null
								: renderLabelingComponent(compositeLabeling, kv.getValue(), true, ratio, subTotal, hideGeo, hideBio),
						hideGeo ? null : geoOriginsLabel, hideBio ? null : bioOriginsLabel, additionalInformation, otherGeoOriginsLabel }));

			} else {
				if (!kv.getValue().isEmpty()) {
					qtyPerc = roundedDouble(computeQtyPerc(compositeLabeling, kv.getValue().get(0), ratio));
					Double volumePerc = roundedDouble(computeVolumePerc(compositeLabeling, kv.getValue().get(0), ratio));
					qtyPerc = (useVolume ? volumePerc : qtyPerc);
				}

				toAppend.append(renderLabelingComponent(compositeLabeling, kv.getValue(), false, ratio, subTotal, hideGeo, hideBio));
			}

			first = false;
			if ((toAppend != null) && !toAppend.toString().isEmpty()) {
				if (ret.length() > 0) {
					if (appendEOF) {
						ret.append(HTML_BREAK_LINE);
					} else if ((separatorRules != null) && !separatorRules.isEmpty() && applySeparatorRule) {

						for (SeparatorRule separatorRule : separatorRules) {
							if (separatorRule.matchLocale(I18NUtil.getLocale()) && (qtyPerc != null) && (qtyPerc <= separatorRule.getThreshold())) {
								ret.append(separatorRule.getClosestValue(I18NUtil.getLocale()));
								applySeparatorRule = false;
								break;
							}
						}
						if (applySeparatorRule) {

							if (compositeLabeling instanceof IngItem) {
								ret.append(getLocaleSeparator(subIngsSeparator));
							} else {
								ret.append(getLocaleSeparator(defaultSeparator));
							}
						}
					} else if (compositeLabeling instanceof IngItem) {
						ret.append(getLocaleSeparator(subIngsSeparator));
					} else {
						ret.append(getLocaleSeparator(defaultSeparator));
					}
				}
				if (IngTypeItem.DEFAULT_GROUP.equals(kv.getKey())) {
					appendEOF = true;
				} else {
					appendEOF = false;
				}

				ret.append(toAppend);

			}

		}

		if (!compositeLabeling.getIngListAtEnd().isEmpty()) {
			if (ret.length() > 0) {
				ret.append(getLocaleSeparator(atEndSeparator));
			}
			ret.append(renderLabelingComponent(compositeLabeling, compositeLabeling.getIngListAtEnd().values().stream().collect(Collectors.toList()),
					false, null, null, true, true));
		}

		return ret.toString().trim();
	}

	/**
	 * <p>getLocaleSeparator.</p>
	 *
	 * @param separator a {@link java.lang.String} object
	 * @return a {@link java.lang.String} object
	 */
	private String getLocaleSeparator(String separator) {
		if ("ar".equalsIgnoreCase((I18NUtil.getContentLocale().getLanguage()))) {
			return separator.replace(",", "،");
		}
		return separator;
	}

	/**
	 * <p>getContentLocale.</p>
	 *
	 * @return a {@link java.util.Locale} object
	 */
	private Locale getContentLocale() {
		if ("ar".equalsIgnoreCase((I18NUtil.getContentLocale().getLanguage()))) {
			return Locale.US;
		}
		return I18NUtil.getContentLocale();
	}

	/**
	 * <p>renderLabelingComponent.</p>
	 *
	 * @param parent a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param subComponents a {@link java.util.List} object
	 * @param isIngType a boolean
	 * @param ratio a {@link java.math.BigDecimal} object
	 * @param total a {@link java.math.BigDecimal} object
	 * @param hideGeo a boolean
	 * @param hideBio a boolean
	 * @return a {@link java.lang.StringBuilder} object
	 */
	private StringBuilder renderLabelingComponent(CompositeLabeling parent, List<LabelingComponent> subComponents, boolean isIngType,
			BigDecimal ratio, BigDecimal total, boolean hideGeo, boolean hideBio) {

		StringBuilder ret = new StringBuilder();

		boolean appendEOF = false;
		boolean first = true;

		for (LabelingComponent component : subComponents) {

			Double qtyPerc = roundedDouble(computeQtyPerc(parent, component, ratio));
			Double volumePerc = roundedDouble(computeVolumePerc(parent, component, ratio));
			BigDecimal subTotal = first || ingsLabelingWithYield ? total : null;
			Boolean useTotalPrecision = first && (total != null);

			qtyPerc = (useVolume ? volumePerc : qtyPerc);
			Double scaledQtyPerc = null;
			if (ingsLabelingWithYield && (total != null) && (qtyPerc != null)) {
				scaledQtyPerc = roundedDouble(BigDecimal.valueOf(qtyPerc).divide(total, PRECISION).multiply(BigDecimal.valueOf(1d), PRECISION));
				qtyPerc = roundeedValue(component, scaledQtyPerc, new QtyColumn(null, false));
			} else if (!ingsLabelingWithYield && first && (total != null)) {
				// The rounding remainder belongs to the first ingredient of a label that is not scaled after yield:
				// after yield the total only rescales quantities, a sub ingredient without quantity keeps none (#38839)
				BigDecimal diffValue = BigDecimal.valueOf(1d).subtract(total);
				qtyPerc = roundeedValue(component, qtyPerc, new QtyColumn(null, false)) + roundedDouble(diffValue);
			}

			String ingName = getLegalIngName(component, qtyPerc, false, useTotalPrecision);

			String geoOriginsLabel = createGeoOriginsLabel(component.getNodeRef(), component.getGeoOriginsByPlaceOfActivity(),
					PlaceOfActivityTypeCode.LAST_PROCESSING);
			String otherGeoOriginsLabel = createGeoOriginsLabel(component.getNodeRef(), component.getGeoOriginsByPlaceOfActivity(),
					PlaceOfActivityTypeCode.EMPTY);
			String bioOriginsLabel = createBioOriginsLabel(component.getNodeRef(), component.getBioOrigins());
			String additionalInformation = createAdditionalInformationLabel(component.getAdditionalInformation());
			if (logger.isDebugEnabled()) {

				logger.debug(" --" + ingName + "(" + component.getNodeRef() + ") qtyRMUsed: " + parent.getQtyTotal() + " qtyPerc " + qtyPerc
						+ " apply precision ("
						+ (toApplyThresholdItems.contains(component.getNodeRef()) && (((qtyPerc != null ? qtyPerc : 0) - qtyPrecisionThreshold) > 0))
						+ "), ratio: " + ratio);
			}

			// A tiny quantity rescaled after yield and rounded to 0 must stay displayed, as it is without the rescale (#38839)
			if (!shouldSkip(component, scaledQtyPerc != null ? scaledQtyPerc : qtyPerc)) {

				String toAppend = "";

				if (component instanceof CompositeLabeling) {

					MessageFormat formater = getIngTextFormat(component, qtyPerc, ((CompositeLabeling) component).getIngList().size() > 1);
					BigDecimal subRatio = computeSubIngsRatio(parent, component, ratio);

					if (DeclarationType.Kit.equals(((CompositeLabeling) component).getDeclarationType()) || computePercByParent) {
						subRatio = DEFAULT_RATIO;
					} else if (Boolean.TRUE.equals(useTotalPrecision)) {
						applyTotalRoundingMode(formater);
					}

					toAppend = formater.format(
							new Object[] { ingName, qtyPerc, renderCompositeIng((CompositeLabeling) component, subRatio, subTotal, hideGeo, hideBio),
									hideGeo ? null : geoOriginsLabel, hideBio ? null : bioOriginsLabel, additionalInformation, hideGeo ? null : otherGeoOriginsLabel });

					first = false;

				} else {
					logger.error(String.format(UNSUPPORTED_ING_TYPE, component.getName()));
				}

				if ((toAppend != null) && !toAppend.isEmpty()) {
					if (ret.length() > 0) {
						if (appendEOF) {
							ret.append(HTML_BREAK_LINE);
						} else if (isIngType) {
							ret.append(getLocaleSeparator(ingTypeDefaultSeparator));
						} else if (parent instanceof IngItem) {
							ret.append(getLocaleSeparator(subIngsSeparator));
						} else {
							ret.append(getLocaleSeparator(defaultSeparator));
						}
					}

					if (isGroup(component)) {
						appendEOF = true;
					} else {
						appendEOF = false;
					}

					ret.append(toAppend);
				}

			} else {
				logger.debug(String.format(REMOVING_NULL_QTY, ingName));
			}

		}

		return ret;
	}

	/**
	 * <p>createGeoOriginsLabel.</p>
	 *
	 * @param nodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param components a {@link java.util.List} object
	 * @param placeOfActivity a {@link fr.becpg.repo.product.data.constraints.PlaceOfActivityTypeCode} object
	 * @return a {@link java.lang.String} object
	 */
	private String createGeoOriginsLabel(NodeRef nodeRef, List<LabelingComponent> components, PlaceOfActivityTypeCode placeOfActivity) {

		if (((showAllGeo != null) && showAllGeo.matchLocale(I18NUtil.getLocale()))
				|| ((nodeRef != null) && showGeoRules.containsKey(nodeRef) && showGeoRules.get(nodeRef).matchLocale(I18NUtil.getLocale()))) {

			if ((components != null) && !components.isEmpty()) {

				EnumMap<PlaceOfActivityTypeCode, Set<NodeRef>> geoOrigins = new EnumMap<>(PlaceOfActivityTypeCode.class);

				for (LabelingComponent component : components) {

					for (Map.Entry<PlaceOfActivityTypeCode, Set<NodeRef>> entry : component.getGeoOriginsByPlaceOfActivity().entrySet()) {
						if (geoOrigins.containsKey(entry.getKey())) {
							geoOrigins.get(entry.getKey()).addAll(entry.getValue());
						} else {
							geoOrigins.put(entry.getKey(), new HashSet<>(entry.getValue()));
						}

					}
				}

				return createGeoOriginsLabel(null, geoOrigins, placeOfActivity);
			}

		}

		return null;
	}

	/**
	 * <p>createGeoOriginsLabel.</p>
	 *
	 * @param nodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param geoOriginsByPlaceOfActivity a {@link java.util.Map} object
	 * @param placeOfActivity a {@link fr.becpg.repo.product.data.constraints.PlaceOfActivityTypeCode} object
	 * @return a {@link java.lang.String} object
	 */
	private String createGeoOriginsLabel(NodeRef nodeRef, Map<PlaceOfActivityTypeCode, Set<NodeRef>> geoOriginsByPlaceOfActivity,
			PlaceOfActivityTypeCode placeOfActivity) {

		ShowRule showRule = showAllGeo;
		if (showGeoRules.containsKey(nodeRef) && showGeoRules.get(nodeRef).matchLocale(I18NUtil.getLocale())) {
			showRule = showGeoRules.get(nodeRef);
		}

		if ((showRule != null) && showRule.matchLocale(I18NUtil.getLocale())) {

			List<PlaceOfActivityTypeCode> filters = new ArrayList<>();

			if ((showRule.format != null) && !showRule.format.isEmpty()) {
				for (String splitted : showRule.format.split(",")) {
					try {
						filters.add(PlaceOfActivityTypeCode.valueOf(splitted));
					} catch (IllegalArgumentException e) {
						//Do nothing
					}
				}
			}

			if (filters.isEmpty()) {
				filters.add(placeOfActivity);
			}

			StringBuilder ret = new StringBuilder();

			for (PlaceOfActivityTypeCode filter : filters) {

				if (!ret.toString().isBlank()) {
					ret.append(geoPlaceOfActiviySeparator);
				}

				Set<NodeRef> geoOrigins = geoOriginsByPlaceOfActivity.get(filter);

				if ((geoOrigins != null) && !geoOrigins.isEmpty()) {

					Set<String> geoOriginsBuffer = new HashSet<>();
					for (NodeRef geoOrigin : geoOrigins) {
						geoOriginsBuffer.add(getCharactName(geoOrigin));
					}

					if ((filters.size() > 1) && !PlaceOfActivityTypeCode.EMPTY.equals(filter)) {
						ret.append((MessageFormat.format(geoPlaceOfActivityFormat, getPlaceOfActivityName(filter),
								String.join(getLocaleSeparator(geoOriginsSeparator), geoOriginsBuffer))));
					} else {
						ret.append(String.join(getLocaleSeparator(geoOriginsSeparator), geoOriginsBuffer));
					}
				}

			}
			return ret.toString().isBlank() ? null : ret.toString();
		}
		return null;
	}

	/**
	 * <p>getPlaceOfActivityName.</p>
	 *
	 * @param filter a {@link fr.becpg.repo.product.data.constraints.PlaceOfActivityTypeCode} object
	 * @return a {@link java.lang.String} object
	 */
	private String getPlaceOfActivityName(PlaceOfActivityTypeCode filter) {
		return I18NUtil.getMessage("listconstraint.gs1_productActivityTypeCodes." + filter.toString());
	}

	/**
	 * <p>createBioOriginsLabel.</p>
	 *
	 * @param nodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param components a {@link java.util.List} object
	 * @return a {@link java.lang.String} object
	 */
	private String createBioOriginsLabel(NodeRef nodeRef, List<LabelingComponent> components) {

		if (((showAllBio != null) && showAllBio.matchLocale(I18NUtil.getLocale()))
				|| ((nodeRef != null) && showBioRules.containsKey(nodeRef) && showBioRules.get(nodeRef).matchLocale(I18NUtil.getLocale()))) {

			if ((components != null) && !components.isEmpty()) {

				Set<NodeRef> bioOrigins = new HashSet<>();

				for (LabelingComponent component : components) {
					if (component.getBioOrigins() != null) {
						bioOrigins.addAll(component.getBioOrigins());
					}
				}

				return createBioOriginsLabel(null, bioOrigins);
			}

		}

		return null;
	}

	/**
	 * <p>createBioOriginsLabel.</p>
	 *
	 * @param nodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param bioOrigins a {@link java.util.Set} object
	 * @return a {@link java.lang.String} object
	 */
	private String createBioOriginsLabel(NodeRef nodeRef, Set<NodeRef> bioOrigins) {

		if (((showAllBio != null) && showAllBio.matchLocale(I18NUtil.getLocale()))
				|| ((nodeRef != null) && showBioRules.containsKey(nodeRef) && showBioRules.get(nodeRef).matchLocale(I18NUtil.getLocale()))) {

			if ((bioOrigins != null) && !bioOrigins.isEmpty()) {

				Set<String> bioOriginsBuffer = new HashSet<>();
				for (NodeRef bioOrigin : bioOrigins) {
					bioOriginsBuffer.add(getCharactName(bioOrigin));
				}
				return String.join(getLocaleSeparator(bioOriginsSeparator), bioOriginsBuffer);
			}
		}
		return null;
	}

	/**
	 * <p>createAdditionalInformationLabel.</p>
	 *
	 * @param components a {@link java.util.List} object
	 * @return a {@link java.lang.String} object
	 */
	private String createAdditionalInformationLabel(List<LabelingComponent> components) {

		Set<String> tmp = new HashSet<>();
		for (LabelingComponent component : components) {
			String toAdd = createAdditionalInformationLabel(component.getAdditionalInformation());
			if (toAdd != null) {
				tmp.add(toAdd);
			}
		}
		return String.join(getLocaleSeparator(additionalInformationSeparator), tmp);
	}

	/**
	 * <p>createAdditionalInformationLabel.</p>
	 *
	 * @param additionalInformation a {@link org.alfresco.service.cmr.repository.MLText} object
	 * @return a {@link java.lang.String} object
	 */
	private String createAdditionalInformationLabel(MLText additionalInformation) {
		if (additionalInformation != null) {
			return MLTextHelper.getClosestValue(additionalInformation, I18NUtil.getLocale());
		}
		return null;
	}

	/**
	 * <p>shouldSkip.</p>
	 *
	 * @param nodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param qtyPerc a {@link java.lang.Double} object
	 * @return a boolean
	 */
	private boolean shouldSkip(LabelingComponent component, Double qtyPerc) {
		return shouldSkip(component.getNodeRef(), getForcedPercentage(component, qtyPerc));
	}

	private boolean shouldSkip(NodeRef nodeRef, Double qtyPerc) {

		boolean shouldSkip = !((qtyPerc == null) || (toApplyThresholdItems.contains(nodeRef) && (qtyPerc > qtyPrecisionThreshold))
				|| (!toApplyThresholdItems.contains(nodeRef) && (qtyPerc > 0)));

		if (!shouldSkip && (qtyPerc != null)) {

			Locale currentLocale = I18NUtil.getLocale();

			if (nodeDeclarationFilters.containsKey(nodeRef)) {
				for (DeclarationFilterRule declarationFilter : nodeDeclarationFilters.get(nodeRef)) {
					if (declarationFilter.isThreshold() && (qtyPerc < (declarationFilter.getThreshold() / 100d))
							&& declarationFilter.matchLocale(currentLocale)) {
						return true;
					}
				}
			}

			for (DeclarationFilterRule declarationFilter : declarationFilters) {
				if (declarationFilter.isThreshold() && (qtyPerc < (declarationFilter.getThreshold() / 100d))
						&& declarationFilter.matchLocale(currentLocale)) {
					return true;
				}

			}

		}

		return shouldSkip;
	}

	/**
	 * <p>
	 * createJsonLog.
	 * </p>
	 *
	 * @param mergedLabeling
	 *            a boolean.
	 * @return a {@link java.lang.String} object.
	 */
	public String createJsonLog(boolean mergedLabeling) {
		JSONObject root = createJsonLog(mergedLabeling ? mergedLblCompositeContext : lblCompositeContext, null, DEFAULT_RATIO, new HashSet<>());
		root.put(LabelingDetailsLocalizer.LOCALIZABLE, true);
		if (uncapitalizeLegalName) {
			root.put(LabelingDetailsLocalizer.UNCAPITALIZE, true);
		}
		return root.toString();
	}

	/**
	 * Puts the decorated legal name of a component in the details tree, with
	 * what the labeling details need to translate it for the reader.
	 *
	 * @param json the node of the details tree
	 * @param component the labeling component
	 * @param plural whether the plural is asked for an ingredient type
	 */
	@SuppressWarnings("unchecked")
	private void putLegalName(JSONObject json, LabelingComponent component, boolean plural) {
		String legal = decorate(getLegalIngName(component, null, plural, false));
		json.put(LabelingDetailsLocalizer.LEGAL, legal);
		if (legal.isEmpty() || !hasTranslatableLegalName(component)) {
			json.put(LabelingDetailsLocalizer.FIXED_LEGAL, true);
		} else {
			boolean isPlural = isPluralLegalName(component, plural);
			if (isPlural) {
				json.put(LabelingDetailsLocalizer.PLURAL, true);
			}
			String base = getBaseLegalIngName(component, isPlural);
			if ((base != null) && !base.equals(legal)) {
				json.put(LabelingDetailsLocalizer.BASE_LEGAL, base);
			}
		}
	}

	/**
	 * Puts the names of characteristics (allergens, origins) in the details
	 * tree, with their node ids so that they can be translated for the reader.
	 *
	 * @param json the node of the details tree
	 * @param characts the characteristics
	 * @param namesKey the key of the names
	 * @param refsKey the key of the node ids
	 */
	@SuppressWarnings("unchecked")
	private void putCharacts(JSONObject json, Collection<NodeRef> characts, String namesKey, String refsKey) {
		JSONArray names = new JSONArray();
		JSONArray refs = new JSONArray();
		for (NodeRef charact : characts) {
			names.add(getCharactName(charact));
			refs.add(charact.getId());
		}
		json.put(namesKey, names);
		json.put(refsKey, refs);
	}

	/**
	 * Rounds a percentage to keep the detail JSON log compact and free of floating-point noise
	 * (e.g. 28.999999999999996 -&gt; 29). Reduces the size of the generated tree stored in illLogValue.
	 *
	 * @param perc the percentage value (already multiplied by 100)
	 * @return the rounded percentage, or {@code null} if the input is {@code null}
	 */
	private static Double compactPerc(Double perc) {
		if (perc == null) {
			return null;
		}
		return BigDecimal.valueOf(perc).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros().doubleValue();
	}

	/**
	 * <p>createJsonLog.</p>
	 *
	 * @param component a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @param parent a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param ratio a {@link java.math.BigDecimal} object
	 * @param visited a {@link java.util.Set} object
	 * @return a {@link org.json.simple.JSONObject} object
	 */
	@SuppressWarnings("unchecked")
	private JSONObject createJsonLog(LabelingComponent component, CompositeLabeling parent, BigDecimal ratio, Set<LabelingComponent> visited) {

		JSONObject tree = new JSONObject();

		if (visited.contains(component)) {
			return tree;
		}

		if (!(component instanceof IngItem)) {
			visited.add(component);
		}

		if (component != null) {

			if ((component.getNodeRef() != null) && mlNodeService.exists(component.getNodeRef())) {
				tree.put(LabelingDetailsLocalizer.NODE_REF, component.getNodeRef().toString());
				tree.put(LabelingDetailsLocalizer.CSS_CLASS, mlNodeService.getType(component.getNodeRef()).getLocalName());
			}

			tree.put(LabelingDetailsLocalizer.NAME, getName(component));
			putLegalName(tree, component, component.isPlural());

			Double qtyPerc = roundedDouble(computeQtyPerc(parent, component, ratio));
			Double volumePerc = roundedDouble(computeVolumePerc(parent, component, ratio));

			if (volumePerc != null) {
				tree.put("vol", compactPerc(volumePerc * 100));
			}
			if (qtyPerc != null) {
				tree.put("qte", compactPerc(qtyPerc * 100));

				if (component instanceof CompositeLabeling) {

					ratio = BigDecimal.valueOf(qtyPerc);
					if (DeclarationType.Kit.equals(((CompositeLabeling) component).getDeclarationType()) || computePercByParent) {
						ratio = DEFAULT_RATIO;
					}

				}

			}
			if (!component.getAllergens().isEmpty()
					&& (!(component instanceof CompositeLabeling) || ((CompositeLabeling) component).getIngList().isEmpty())) {
				putCharacts(tree, component.getAllergens(), LabelingDetailsLocalizer.ALLERGENS, LabelingDetailsLocalizer.ALLERGEN_REFS);
			}

			Set<NodeRef> geos = component.getGeoOriginsByPlaceOfActivity().computeIfAbsent(PlaceOfActivityTypeCode.LAST_PROCESSING,
					a -> new HashSet<>());

			if (!geos.isEmpty() && (!(component instanceof CompositeLabeling) || ((CompositeLabeling) component).getIngList().isEmpty())) {
				putCharacts(tree, geos, LabelingDetailsLocalizer.GEO_ORIGINS, LabelingDetailsLocalizer.GEO_ORIGIN_REFS);
			}

			if (!component.getBioOrigins().isEmpty()
					&& (!(component instanceof CompositeLabeling) || ((CompositeLabeling) component).getIngList().isEmpty())) {
				putCharacts(tree, component.getBioOrigins(), LabelingDetailsLocalizer.BIO_ORIGINS, LabelingDetailsLocalizer.BIO_ORIGIN_REFS);
			}

			if (component instanceof CompositeLabeling composite) {
				if (composite.getDeclarationType() != null) {
					tree.put(LabelingDetailsLocalizer.DECLARATION,
							I18NUtil.getMessage(DECLARATION_TYPE_MESSAGE_PREFIX + composite.getDeclarationType().toString()));
					tree.put(LabelingDetailsLocalizer.DECLARATION_TYPE, composite.getDeclarationType().toString());
				}

				JSONArray children = new JSONArray();
				for (Map.Entry<IngTypeItem, List<LabelingComponent>> kv : getSortedIngListByType(composite).entrySet()) {

					if ((kv.getKey() != null) && (getLegalIngName(kv.getKey(), null, false, false) != null)) {

						JSONObject ingTypeJson = new JSONObject();
						ingTypeJson.put(LabelingDetailsLocalizer.NODE_REF, kv.getKey().getNodeRef().toString());
						ingTypeJson.put(LabelingDetailsLocalizer.CSS_CLASS, JSON_ING_TYPE_CSS_CLASS);
						ingTypeJson.put(LabelingDetailsLocalizer.NAME, getName(kv.getKey()));
						putLegalName(ingTypeJson, kv.getKey(),
								(kv.getValue().size() > 1) || (!kv.getValue().isEmpty() && kv.getValue().get(0).isPlural()));

						qtyPerc = roundedDouble(computeQtyPerc((CompositeLabeling) component, kv.getKey(), ratio));
						volumePerc = roundedDouble(computeVolumePerc((CompositeLabeling) component, kv.getKey(), ratio));
						if (ingsLabelingWithYield) {
							kv.getKey().setQtyWithYield(qtyPerc);
							kv.getKey().setVolumeWithYield(volumePerc);
						} else {
							kv.getKey().setQty(qtyPerc);
							kv.getKey().setVolume(volumePerc);
						}

						if (volumePerc != null) {
							ingTypeJson.put("vol", compactPerc(volumePerc * 100));
						}
						if (qtyPerc != null) {
							ingTypeJson.put("qte", compactPerc(qtyPerc * 100));
						}

						JSONArray ingTypeJsonChildren = new JSONArray();
						for (LabelingComponent childComponent : kv.getValue()) {
							ingTypeJsonChildren.add(createJsonLog(childComponent, composite, ratio, visited));
						}
						ingTypeJson.put(LabelingDetailsLocalizer.CHILDREN, ingTypeJsonChildren);
						children.add(ingTypeJson);
					} else {

						for (LabelingComponent childComponent : kv.getValue()) {
							children.add(createJsonLog(childComponent, composite, ratio, visited));
						}
					}

				}

				tree.put(LabelingDetailsLocalizer.CHILDREN, children);

			}

		}

		return tree;
	}

	/**
	 * <p>decorate.</p>
	 *
	 * @param input a {@link java.lang.String} object
	 * @return a {@link java.lang.String} object
	 */
	private String decorate(String input) {
		if (input != null) {

			for (LabelingDecorator labelingDecorator : labelingDecorators) {
				if (labelingDecorator.matchLocale(I18NUtil.getLocale())) {
					input = labelingDecorator.decorate(input);
				}
			}

			return input.replaceAll(" null| \\(null\\)| \\(\\)| \\[null\\]| \\[\\]", "").replaceAll("null|\\(null\\)|\\(\\)|\\[null\\]|\\[\\]", "")
					.replace(":,", ",").replaceAll(":$", "").replace(">null<", "><").replace("  ", "").trim();
		}
		return "";
	}

	/**
	 * <p>
	 * isGroup.
	 * </p>
	 *
	 * @param component
	 *            a {@link fr.becpg.repo.product.data.ing.LabelingComponent}
	 *            object.
	 * @return a boolean.
	 */
	public boolean isGroup(LabelingComponent component) {
		return (component instanceof CompositeLabeling) && ((CompositeLabeling) component).isGroup();
	}

	/**
	 * <p>
	 * computeQtyPerc.
	 * </p>
	 *
	 * @param parent
	 *            a {@link fr.becpg.repo.product.data.ing.CompositeLabeling}
	 *            object.
	 * @param component
	 *            a {@link fr.becpg.repo.product.data.ing.LabelingComponent}
	 *            object.
	 * @param ratio
	 *            a {@link java.lang.Double} object.
	 * @return a {@link java.lang.Double} object.
	 */
	public BigDecimal computeQtyPerc(CompositeLabeling parent, LabelingComponent component, BigDecimal ratio) {
		return computeQtyPerc(parent, component, ratio, ingsLabelingWithYield);
	}

	/**
	 * <p>The ratio to hand to the sub ingredients of a detailed ingredient, so that they add up to it.</p>
	 *
	 * The sub ingredients of a composite are divided by the total their parent carries, while their own quantities are
	 * expressed against the item that brings them - the two only coincide when the composite covers that item on its
	 * own. As soon as it shares it, the bracket adds up to more than the ingredient it details (#34702). Scaling the
	 * rendered ratio by that discrepancy makes the bracket a breakdown of its parent again.
	 *
	 * This holds whether or not the yield is rendered : the discrepancy comes from the composite not covering its
	 * item, not from the yield, which only widens it.
	 *
	 * Only an overshoot is corrected. Sub ingredients adding up to less than their parent are a composite that is
	 * only partly declared - a raw material detailing one of its four ingredients - and rescaling those would inflate
	 * the few that are declared up to the whole parent.
	 *
	 * @param parent a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param component a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @param ratio a {@link java.math.BigDecimal} object
	 * @return a {@link java.math.BigDecimal} object
	 */
	private BigDecimal computeSubIngsRatio(CompositeLabeling parent, LabelingComponent component, BigDecimal ratio) {
		return computeSubIngsRatio(parent, component, ratio, ingsLabelingWithYield);
	}

	/**
	 * <p>The ratio to hand to the sub ingredients of a detailed ingredient, in a given yield space.</p>
	 *
	 * The flat table renders a "without yield" and a "with yield" column side by side, so it needs one ratio per
	 * column : a single one leaves the sub ingredients of the second column scaled in the space of the first, and
	 * the bracket then repeats the raw percentages after the yield (#34758).
	 *
	 * @param parent a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param component a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @param ratio a {@link java.math.BigDecimal} object
	 * @param withYield a boolean
	 * @return a {@link java.math.BigDecimal} object
	 */
	private BigDecimal computeSubIngsRatio(CompositeLabeling parent, LabelingComponent component, BigDecimal ratio, boolean withYield) {

		if (!(component instanceof CompositeLabeling composite)) {
			return computeQtyPerc(parent, component, ratio, false);
		}

		BigDecimal renderedRatio = useVolume ? computeVolumePerc(parent, component, ratio, withYield)
				: computeQtyPerc(parent, component, ratio, withYield);
		Double qtyTotal = useVolume ? composite.getVolumeTotal() : composite.getQtyTotal();
		Double subIngsQty = sumSubIngsQty(composite, withYield);

		if ((renderedRatio == null) || (qtyTotal == null) || (subIngsQty == null) || (subIngsQty == 0d)) {
			return computeQtyPerc(parent, component, ratio, false);
		}

		// After the yield, a composite ingredient without evaporation rate holds exactly what its sub ingredients hold
		// once they lost their water : they are rendered as their share of it, whatever the water they lost. A
		// composite carrying its own rate loses water its sub ingredients do not : they add up to more than it and are
		// scaled back to it, keeping the proportions of the recipe (#34702).
		Double qtyWithYield = useVolume ? composite.getVolume(true) : composite.getQty(true);
		if (withYield && (composite instanceof IngItem) && (qtyWithYield != null) && (qtyWithYield > 0d)) {
			return renderedRatio.multiply(BigDecimal.valueOf(qtyTotal), PRECISION)
					.divide(BigDecimal.valueOf(Math.max(qtyWithYield, subIngsQty)), PRECISION);
		}

		// Sub ingredients falling short of their parent are a partial declaration, which is legitimate :
		// only an overshoot is impossible, and it is the signature of the scale artefact corrected here.
		if (subIngsQty <= qtyTotal) {
			return renderedRatio;
		}

		return renderedRatio.multiply(BigDecimal.valueOf(qtyTotal), PRECISION).divide(BigDecimal.valueOf(subIngsQty), PRECISION);
	}

	/**
	 * <p>The quantity the sub ingredients of a composite add up to, read in the space the labeling renders.</p>
	 *
	 * Answers null as soon as one sub ingredient carries no quantity : a composite that is only partly quantified
	 * cannot be rebalanced on its sub ingredients without inflating the few that do carry one.
	 *
	 * @param composite a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param withYield a boolean
	 * @return a {@link java.lang.Double} object, or null
	 */
	private Double sumSubIngsQty(CompositeLabeling composite, boolean withYield) {

		double sum = 0d;

		for (CompositeLabeling subIng : composite.getIngList().values()) {
			Double qty = useVolume ? subIng.getVolume(withYield) : subIng.getQty(withYield);
			if (qty == null) {
				return null;
			}
			sum += qty;
		}

		return sum;
	}

	/**
	 * <p>computeQtyPerc.</p>
	 *
	 * @param parent a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param component a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @param ratio a {@link java.math.BigDecimal} object
	 * @param withYield a boolean
	 * @return a {@link java.math.BigDecimal} object
	 */
	private BigDecimal computeQtyPerc(CompositeLabeling parent, LabelingComponent component, BigDecimal ratio, boolean withYield) {

		if ((ratio == null) || (parent == null)) {
			return null;
		}
		Double qty = component.getQty(withYield);

		if ((parent.getQtyTotal() != null) && (parent.getQtyTotal() != 0d) && (qty != null)) {

			return BigDecimal.valueOf(qty).multiply(ratio, PRECISION).divide(BigDecimal.valueOf(parent.getQtyTotal()), PRECISION);
		}
		return qty != null ? BigDecimal.valueOf(qty) : null;
	}

	/**
	 * <p>
	 * computeVolumePerc.
	 * </p>
	 *
	 * @param parent
	 *            a {@link fr.becpg.repo.product.data.ing.CompositeLabeling}
	 *            object.
	 * @param component
	 *            a {@link fr.becpg.repo.product.data.ing.LabelingComponent}
	 *            object.
	 * @param ratio
	 *            a {@link java.lang.Double} object.
	 * @return a {@link java.lang.Double} object.
	 */
	public BigDecimal computeVolumePerc(CompositeLabeling parent, LabelingComponent component, BigDecimal ratio) {
		return computeVolumePerc(parent, component, ratio, ingsLabelingWithYield);
	}

	/**
	 * <p>computeVolumePerc.</p>
	 *
	 * @param parent a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param component a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @param ratio a {@link java.math.BigDecimal} object
	 * @param withYield a boolean
	 * @return a {@link java.math.BigDecimal} object
	 */
	private BigDecimal computeVolumePerc(CompositeLabeling parent, LabelingComponent component, BigDecimal ratio, boolean withYield) {
		if ((ratio == null) || (parent == null)) {
			return null;
		}

		Double volume = component.getVolume(withYield);
		if ((parent.getVolumeTotal() != null) && (parent.getVolumeTotal() != 0d) && (volume != null)) {
			return BigDecimal.valueOf(volume).multiply(ratio, PRECISION).divide(BigDecimal.valueOf(parent.getVolumeTotal()), PRECISION);
		}
		return volume != null ? BigDecimal.valueOf(volume) : null;
	}

	/**
	 * <p>getSortedIngListByType.</p>
	 *
	 * @param compositeLabeling a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @return a {@link java.util.Map} object
	 */
	Map<IngTypeItem, List<LabelingComponent>> getSortedIngListByType(CompositeLabeling compositeLabeling) {

		Locale currentLocale = I18NUtil.getLocale();

		Map<IngTypeItem, List<LabelingComponent>> tmp = new LinkedHashMap<>();

		boolean keepOrder = false;
		for (CompositeLabeling lblComponent : compositeLabeling.getIngList().values()) {
			IngTypeItem ingType = lblComponent.getIngType() != null ? lblComponent.getIngType().createCopy() : null;

			if (aggregateRules.containsKey(lblComponent.getNodeRef())) {
				for (AggregateRule aggregateRule : aggregateRules.get(lblComponent.getNodeRef())) {
					if (LabelingRuleType.Type.equals(aggregateRule.getLabelingRuleType()) && aggregateRule.matchLocale(currentLocale)) {
						ingType = getReplacementIngType(aggregateRule);
					}
				}
			}

			if (ingType != null) {

				// Type replacement
				if (aggregateRules.containsKey(ingType.getNodeRef())) {
					for (AggregateRule aggregateRule : aggregateRules.get(ingType.getNodeRef())) {
						if (LabelingRuleType.Type.equals(aggregateRule.getLabelingRuleType()) && aggregateRule.matchLocale(currentLocale)) {
							ingType = getReplacementIngType(aggregateRule);
						}
					}
					// Ing IngType replacement
				}

				// If Omit
				if ((ingType != null) && nodeDeclarationFilters.containsKey(ingType.getNodeRef())) {
					boolean shouldBreak = false;
					for (DeclarationFilterRule declarationFilter : nodeDeclarationFilters.get(ingType.getNodeRef())) {
						if (DeclarationType.Omit.equals(declarationFilter.getDeclarationType()) && declarationFilter.matchLocale(currentLocale)
								&& matchFormule(declarationFilter, new LabelingFormulaFilterContext(formulaService, ingType))) {
							shouldBreak = true;
							break;
						} else if ((DeclarationType.DoNotDeclare.equals(declarationFilter.getDeclarationType()) && !declarationFilter.isThreshold()
								&& matchFormule(declarationFilter, new LabelingFormulaFilterContext(formulaService, ingType))
								&& declarationFilter.matchLocale(currentLocale))) {
							ingType = ingType.createCopy();
							ingType.setIsDoNotDeclare(true);
						} else if ((DeclarationType.DoNotDetailsAtEnd.equals(declarationFilter.getDeclarationType())
								&& !declarationFilter.isThreshold() && declarationFilter.matchLocale(currentLocale))
								&& matchFormule(declarationFilter, new LabelingFormulaFilterContext(formulaService, ingType))) {
							ingType = ingType.createCopy();
							ingType.setIsLastGroup(true);
						}
					}
					if (shouldBreak) {
						continue;
					}

				}

				if ((ingType != null) && ingType.doNotDeclare() && !ingType.lastGroup()) {
					ingType = null;
				}

			}

			if ((lblComponent.getQty(ingsLabelingWithYield) == null) || (useVolume && (lblComponent.getVolume(ingsLabelingWithYield) == null))) {
				keepOrder = true;
			}

			if ((lblComponent instanceof CompositeLabeling) && lblComponent.isGroup()) {
				ingType = IngTypeItem.DEFAULT_GROUP;
			} else if (shouldBreakIngType && (ingType != null)) {

				ingType = ingType.createCopy();

				if ((ingType.getNodeRef() != null) && (ingType.getOrigNodeRef() == null)) {
					ingType.setOrigNodeRef(ingType.getNodeRef());
				}
				ingType.setNodeRef(new NodeRef(RepoConsts.SPACES_STORE, ING_TYPE_PREFIX + lblComponent.getNodeRef().hashCode()));

			}

			if (ingType == null) {
				ingType = new IngTypeItem();
				ingType.setNodeRef(new NodeRef(RepoConsts.SPACES_STORE, ING_TYPE_PREFIX + lblComponent.getNodeRef().hashCode()));
			}

			// Reset qty for equality
			ingType.setQties(0d);

			List<LabelingComponent> subSortedList = tmp.get(ingType);

			if (subSortedList == null) {
				subSortedList = new ArrayList<>();
				tmp.put(ingType, subSortedList);
			}
			subSortedList.add(lblComponent);

		}

		keepOrder = forceKeepOrder || (DeclarationType.Detail.equals(compositeLabeling.getDeclarationType()) && keepOrder);

		List<Map.Entry<IngTypeItem, List<LabelingComponent>>> entries = new ArrayList<>(tmp.entrySet());
		/*
		 * Compute IngType Qty
		 */

		for (Map.Entry<IngTypeItem, List<LabelingComponent>> entry : entries) {
			Double qty = 0d;
			Double vol = 0d;
			Double qtyWithYield = 0d;
			Double volWithYield = 0d;

			for (LabelingComponent lblComponent : entry.getValue()) {
				if (lblComponent.getQty() != null) {
					qty += lblComponent.getQty();
				}
				if (lblComponent.getVolume() != null) {
					vol += lblComponent.getVolume();
				}
				if (lblComponent.getQtyWithYield() != null) {
					qtyWithYield += lblComponent.getQtyWithYield();
				}
				if (lblComponent.getVolumeWithYield() != null) {
					volWithYield += lblComponent.getVolumeWithYield();
				}
			}
			entry.getKey().setQty(qty);
			entry.getKey().setVolume(vol);
			entry.getKey().setQtyWithYield(qtyWithYield);
			entry.getKey().setVolumeWithYield(volWithYield);

		}

		/*
		 * Sort by qty, default is always first
		 */

		if (!keepOrder) {

			Locale currentLocal = I18NUtil.getLocale();
			try {
				if (sortWithSpecificLocale != null) {
					I18NUtil.setLocale(MLTextHelper.parseLocale(sortWithSpecificLocale));
				}

				Map<LabelingComponent, Double> ingTypeSortQties = new IdentityHashMap<>();

				for (Map.Entry<IngTypeItem, List<LabelingComponent>> entry : entries) {
					Map<LabelingComponent, Double> groupSortQties = computeSortQties(entry.getValue(), compositeLabeling);
					ingTypeSortQties.put(entry.getKey(), sumSortQties(entry.getValue(), groupSortQties));
					sortInLocale(entry.getValue(), groupSortQties);
				}

				Collections.sort(entries, (a, b) -> {
					int result = compareLabelingComponents(a.getKey(), b.getKey(), ingTypeSortQties);
					if (result == 0) {
						String nameA = getLegalIngName(a.getKey());
						if ((nameA == null) && !a.getValue().isEmpty()) {
							nameA = getLegalIngName(a.getValue().get(0));
						}

						String nameB = getLegalIngName(b.getKey());
						if ((nameB == null) && !b.getValue().isEmpty()) {
							nameB = getLegalIngName(b.getValue().get(0));
						}

						result = Comparator.nullsLast(String::compareTo).compare(nameA, nameB);
					}
					return result;
				});

			} finally {
				I18NUtil.setLocale(currentLocal);
			}
		}

		Map<IngTypeItem, List<LabelingComponent>> sortedIngListByType = new LinkedHashMap<>();
		for (Map.Entry<IngTypeItem, List<LabelingComponent>> entry : entries) {
			sortedIngListByType.put(entry.getKey(), entry.getValue());
		}

		if (shouldBreakIngType) {

			Map.Entry<IngTypeItem, List<LabelingComponent>> prec = null;
			Set<IngTypeItem> toRemove = new HashSet<>();

			for (Map.Entry<IngTypeItem, List<LabelingComponent>> entry : sortedIngListByType.entrySet()) {

				if ((prec != null)
						&& ((prec.getKey().getOrigNodeRef() != null) && prec.getKey().getOrigNodeRef().equals(entry.getKey().getOrigNodeRef()))) {

					if ((prec.getKey().getQty() != null) && (entry.getKey().getQty() != null)) {
						prec.getKey().setQty(prec.getKey().getQty() + entry.getKey().getQty());
					}

					if ((prec.getKey().getVolume() != null) && (entry.getKey().getVolume() != null)) {
						prec.getKey().setVolume(prec.getKey().getVolume() + entry.getKey().getVolume());
					}

					if ((prec.getKey().getQtyWithYield() != null) && (entry.getKey().getQtyWithYield() != null)) {
						prec.getKey().setQtyWithYield(prec.getKey().getQtyWithYield() + entry.getKey().getQtyWithYield());
					}

					if ((prec.getKey().getVolumeWithYield() != null) && (entry.getKey().getVolumeWithYield() != null)) {
						prec.getKey().setVolumeWithYield(prec.getKey().getVolumeWithYield() + entry.getKey().getVolumeWithYield());
					}

					prec.getValue().addAll(entry.getValue());
					toRemove.add(entry.getKey());

				} else {
					prec = entry;
				}

			}

			for (IngTypeItem entry : toRemove) {
				sortedIngListByType.remove(entry);
			}

		}

		return sortedIngListByType;
	}

	/**
	 * <p>getReplacementIngType.</p>
	 *
	 * @param aggregateRule a {@link fr.becpg.repo.product.formulation.labeling.AggregateRule} object
	 * @return a {@link fr.becpg.repo.product.data.ing.IngTypeItem} object
	 */
	private IngTypeItem getReplacementIngType(AggregateRule aggregateRule) {
		IngTypeItem ingType = null;

		if (aggregateRule.getReplacement() != null) {
			RepositoryEntity repositoryEntity = alfrescoRepository.findOne(aggregateRule.getReplacement());
			if (repositoryEntity instanceof IngTypeItem) {
				ingType = (IngTypeItem) repositoryEntity;
			}
		} else if ((aggregateRule.getLabel() != null) && !MLTextHelper.isEmpty(aggregateRule.getLabel())) {

			ingType = new IngTypeItem();
			ingType.setLegalName(aggregateRule.getLabel());
			ingType.setNodeRef(new NodeRef(RepoConsts.SPACES_STORE, ING_TYPE_PREFIX + aggregateRule.getLabel().getDefaultValue()));
		}

		return ingType;
	}

	/**
	 * <p>
	 * matchFormule.
	 * </p>
	 *
	 * @return a boolean.
	 * @param formulaFilter a {@link fr.becpg.repo.product.formulation.labeling.AbstractFormulaFilterRule} object
	 * @param formulaFilterContext a {@link fr.becpg.repo.product.data.spel.LabelingFormulaFilterContext} object
	 */
	public boolean matchFormule(AbstractFormulaFilterRule formulaFilter, LabelingFormulaFilterContext formulaFilterContext) {
		if ((formulaFilter.getFormula() != null) && !formulaFilter.getFormula().isEmpty()) {
			if (!MeatType.isMeatType(formulaFilter.getFormula())) {
				try {

					StandardEvaluationContext dataContext = formulaService.createCustomSpelContext(entity, formulaFilterContext, false);

					Expression exp = formulaService.parseExpression(SpelHelper.formatFormula(formulaFilter.getFormula()));

					Boolean ret = exp.getValue(dataContext, Boolean.class);

					if (Boolean.TRUE.equals(ret) && logger.isDebugEnabled()) {
						logger.debug("Matching formula :" + formulaFilter.getFormula());
					}

					return Boolean.TRUE.equals(ret);
				} catch (Exception e) {

					getEntity().getReqCtrlList().add(RequirementListDataItem.forbidden().withMessage(
							MLTextHelper.getI18NMessage("message.formulate.labelRule.error", formulaFilter.getRuleName(), e.getLocalizedMessage()))
							.ofDataType(RequirementDataType.Labelling)

					);
					if (logger.isDebugEnabled()) {
						logger.debug("Cannot evaluate formula :" + formulaFilter.getFormula() + " on " + formulaFilterContext.toString(), e);
					}
				}
			}
			return false;
		}
		return true;
	}

	/** {@inheritDoc} */
	@Override
	public String toString() {
		return "LabelingFormulaContext [compositeLabeling=" + lblCompositeContext + ", textFormaters=" + textFormaters + ", renameRules="
				+ renameRules + ", nodeDeclarationFilters=" + nodeDeclarationFilters + ", declarationFilters=" + declarationFilters + "]";
	}

}
