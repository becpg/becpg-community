package fr.becpg.repo.product.report;

import java.math.BigDecimal;
import java.math.MathContext;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import fr.becpg.repo.audit.helper.StopWatchSupport;

import org.alfresco.model.ContentModel;
import org.alfresco.query.PagingRequest;
import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.dom4j.Element;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.extensions.surf.util.I18NUtil;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.DataListModel;
import fr.becpg.model.MPMModel;
import fr.becpg.model.PLMModel;
import fr.becpg.model.PackModel;
import fr.becpg.model.ReportModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.formulation.ReportableError;
import fr.becpg.repo.formulation.ReportableError.ReportableErrorType;
import fr.becpg.repo.entity.datalist.WUsedListService;
import fr.becpg.repo.entity.datalist.data.MultiLevelListData;
import fr.becpg.repo.helper.JsonFormulaHelper;
import fr.becpg.repo.helper.MLTextHelper;
import fr.becpg.repo.product.data.CurrentLevelQuantities;
import fr.becpg.repo.product.data.EffectiveFilters;
import fr.becpg.repo.product.data.PackagingMaterialData;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.ResourceProductData;
import fr.becpg.repo.product.data.constraints.CostType;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.packaging.PackagingData;
import fr.becpg.repo.product.data.packaging.VariantPackagingData;
import fr.becpg.repo.product.data.productList.AbstractEffectiveVariantListDataItem;
import fr.becpg.repo.product.data.productList.AbstractManualVariantListDataItem;
import fr.becpg.repo.product.data.productList.AllergenListDataItem;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.CostListDataItem;
import fr.becpg.repo.product.data.productList.DynamicCharactListItem;
import fr.becpg.repo.product.data.productList.IngLabelingListDataItem;
import fr.becpg.repo.product.data.productList.IngListDataItem;
import fr.becpg.repo.product.data.productList.LabelClaimListDataItem;
import fr.becpg.repo.product.data.productList.MicrobioListDataItem;
import fr.becpg.repo.product.data.productList.NutDataItem;
import fr.becpg.repo.product.data.productList.NutListDataItem;
import fr.becpg.repo.product.data.productList.OrganoListDataItem;
import fr.becpg.repo.product.data.productList.PackMaterialListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.repo.product.data.productList.PriceListDataItem;
import fr.becpg.repo.product.data.productList.ProcessListDataItem;
import fr.becpg.repo.product.data.productList.ResourceParamListItem;
import fr.becpg.repo.product.formulation.CompositePackMaterials;
import fr.becpg.repo.product.formulation.CostCalculatingHelper;
import fr.becpg.repo.product.formulation.FormulationHelper;
import fr.becpg.repo.product.formulation.LogisticTares;
import fr.becpg.repo.product.formulation.PackagingComponentMaterials;
import fr.becpg.repo.product.formulation.PackagingHelper;
import fr.becpg.repo.product.formulation.nutrient.RegulationFormulationHelper;
import fr.becpg.repo.product.formulation.nutrient.facts.NutritionFactsPanelRenderer;
import fr.becpg.repo.product.helper.AllocationHelper;
import fr.becpg.repo.product.helper.ReportLocaleHelper;
import fr.becpg.repo.product.helper.WUsedAssociationResolver;
import fr.becpg.repo.regulatory.RequirementDataType;
import fr.becpg.repo.regulatory.RequirementListDataItem;
import fr.becpg.repo.report.entity.EntityReportParameters;
import fr.becpg.repo.report.entity.EntityImageInfo;
import fr.becpg.repo.report.entity.impl.DefaultEntityReportExtractor;
import fr.becpg.repo.report.entity.impl.DefaultExtractorContext;
import fr.becpg.repo.report.svg.SvgDimensions;
import fr.becpg.repo.repository.RepositoryEntity;
import fr.becpg.repo.repository.model.BeCPGDataObject;
import fr.becpg.repo.repository.model.CompositionDataItem;
import fr.becpg.repo.score.marking.ScoreMarkingReportWriter;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.system.SystemConfigurationService;
import fr.becpg.repo.variant.model.VariantData;

/**
 * <p>ProductReportExtractorPlugin class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
@SuppressWarnings("deprecation")
@Service("productReportExtractor")
public class ProductReportExtractorPlugin extends DefaultEntityReportExtractor {

	/** Element gathering the regulatory nutrition facts panels of an entity. */
	private static final String TAG_NUTRITION_FACTS = "nutritionFacts";

	private static final String TAG_NUTRITION_FACT = "nutritionFact";

	private static final String ATTR_IMAGE_ID = "imageId";

	private static final String ATTR_CODE = "code";

	private static final String ATTR_LOCALE = "locale";

	/** Prefix of the image id a report binds to, see reportContext.getAppContext(). */
	private static final String NUTRITION_FACTS_IMAGE_PREFIX = "nutritionFacts_";

	private static final String DEFAULT_PANEL_CODE = "default";

	/** Code of the panel rendered for the technical sheet itself, when no Render rule gives one. */
	private static final String REPORT_PANEL_CODE = "report";

	private static final String SVG_ROOT_ELEMENT = "<svg";

	private static final String SVG_MIME_TYPE = "image/svg+xml";


	/** Constant <code>KEY_PRODUCT_IMAGE="productImage"</code> */
	protected static final String KEY_PRODUCT_IMAGE = "productImage";

	/** Constant <code>DATALIST_SPECIFIC_EXTRACTOR</code> */
	protected static final List<QName> DATALIST_SPECIFIC_EXTRACTOR = Arrays.asList(PLMModel.TYPE_COMPOLIST, PLMModel.TYPE_PACKAGINGLIST,
			MPMModel.TYPE_PROCESSLIST, PLMModel.TYPE_MICROBIOLIST, PLMModel.TYPE_INGLABELINGLIST, PLMModel.TYPE_NUTLIST, PLMModel.TYPE_ORGANOLIST,
			PLMModel.TYPE_INGLIST, PLMModel.TYPE_FORBIDDENINGLIST, PLMModel.TYPE_LABELINGRULELIST, PLMModel.TYPE_REQCTRLLIST,
			PLMModel.TYPE_LABELCLAIMLIST, PLMModel.TYPE_ALLERGENLIST);

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(ProductReportExtractorPlugin.class);

	/** Constant <code>ATTR_LANGUAGE="language"</code> */
	protected static final String ATTR_LANGUAGE = "language";
	/** Constant <code>ATTR_LANGUAGE_CODE="languageCode"</code> */
	protected static final String ATTR_LANGUAGE_CODE = "languageCode";
	/** Constant <code>ATTR_GROUP="group"</code> */
	protected static final String ATTR_GROUP = "group";

	/** Constant <code>ATTR_PKG_TARE_LEVEL_1="tarePkgLevel1"</code> */
	private static final String ATTR_PKG_TARE_LEVEL_1 = "tarePkgLevel1";
	/** Constant <code>ATTR_PKG_TARE_LEVEL_2="tarePkgLevel2"</code> */
	private static final String ATTR_PKG_TARE_LEVEL_2 = "tarePkgLevel2";
	/** Constant <code>ATTR_PKG_TARE_LEVEL_3="tarePkgLevel3"</code> */
	private static final String ATTR_PKG_TARE_LEVEL_3 = "tarePkgLevel3";
	/** Constant <code>ATTR_PKG_NET_WEIGHT_LEVEL_1="netWeightPkgLevel1"</code> */
	private static final String ATTR_PKG_NET_WEIGHT_LEVEL_1 = "netWeightPkgLevel1";
	/** Constant <code>ATTR_PKG_NET_WEIGHT_LEVEL_2="netWeightPkgLevel2"</code> */
	private static final String ATTR_PKG_NET_WEIGHT_LEVEL_2 = "netWeightPkgLevel2";
	/** Constant <code>ATTR_PKG_NET_WEIGHT_LEVEL_3="netWeightPkgLevel3"</code> */
	private static final String ATTR_PKG_NET_WEIGHT_LEVEL_3 = "netWeightPkgLevel3";
	/** Constant <code>ATTR_PKG_GROSS_WEIGHT_LEVEL_1="grossWeightPkgLevel1"</code> */
	private static final String ATTR_PKG_GROSS_WEIGHT_LEVEL_1 = "grossWeightPkgLevel1";
	/** Constant <code>ATTR_PKG_GROSS_WEIGHT_LEVEL_2="grossWeightPkgLevel2"</code> */
	private static final String ATTR_PKG_GROSS_WEIGHT_LEVEL_2 = "grossWeightPkgLevel2";
	/** Constant <code>ATTR_PKG_GROSS_WEIGHT_LEVEL_3="grossWeightPkgLevel3"</code> */
	private static final String ATTR_PKG_GROSS_WEIGHT_LEVEL_3 = "grossWeightPkgLevel3";
	/** Constant <code>ATTR_NB_PRODUCTS_LEVEL_3="nbProductsPkgLevel3"</code> */
	private static final String ATTR_NB_PRODUCTS_LEVEL_3 = "nbProductsPkgLevel3";
	/** Constant <code>ATTR_NB_PRODUCTS_LEVEL_2="nbProductsPkgLevel2"</code> */
	private static final String ATTR_NB_PRODUCTS_LEVEL_2 = "nbProductsPkgLevel2";
	/** Constant <code>ATTR_VARIANT_ID="variantId"</code> */
	private static final String ATTR_VARIANT_ID = "variantId";
	/** Constant <code>ATTR_COMPOLIST_QTY_FOR_PRODUCT="compoListQtyForProduct"</code> */
	private static final String ATTR_COMPOLIST_QTY_FOR_PRODUCT = "compoListQtyForProduct";
	/** Constant <code>ATTR_PACKAGING_QTY_FOR_PRODUCT="packagingListQtyForProduct"</code> */
	private static final String ATTR_PACKAGING_QTY_FOR_PRODUCT = "packagingListQtyForProduct";
	/** Constant <code>ATTR_PROCESS_QTY_FOR_PRODUCT="processListQtyForProduct"</code> */
	private static final String ATTR_PROCESS_QTY_FOR_PRODUCT = "processListQtyForProduct";
	/** Constant <code>ATTR_QTY_FOR_COST="qtyForCost"</code> */
	private static final String ATTR_QTY_FOR_COST = "qtyForCost";

	/** Constant <code>TAG_PACKAGING_LEVEL_MEASURES="packagingLevelMeasures"</code> */
	private static final String TAG_PACKAGING_LEVEL_MEASURES = "packagingLevelMeasures";
	/** Constant <code>TAG_PACK_MATERIAL_LISTS="packMaterialLists"</code> */
	private static final String TAG_PACK_MATERIAL_LISTS = "packMaterialLists";
	/** Constant <code>PARAM_EXTRACT_PACKAGING_MATERIALS="extractPackagingMaterials"</code> */
	private static final String PARAM_EXTRACT_PACKAGING_MATERIALS = "extractPackagingMaterials";
	/** Constant <code>KG_TO_G</code> */
	private static final BigDecimal KG_TO_G = BigDecimal.valueOf(1000d);
	/** Constant <code>ONE_HUNDRED</code> */
	private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100d);
	/** Constant <code>ATTR_NODEREF="nodeRef"</code> */
	private static final String ATTR_NODEREF = "nodeRef";
	/** Constant <code>ATTR_PARENT_NODEREF="parentNodeRef"</code> */
	private static final String ATTR_PARENT_NODEREF = "parentNodeRef";

	/** Constant <code>ATTR_ALLERGENLIST_INVOLUNTARY_FROM_PROCESS="allergenListInVoluntaryFromProcess"</code> */
	private static final String ATTR_ALLERGENLIST_INVOLUNTARY_FROM_PROCESS = "allergenListInVoluntaryFromProcess";
	/** Constant <code>ATTR_ALLERGENLIST_INVOLUNTARY_FROM_RAW_MATERIAL="allergenListInVoluntaryFromRawMaterial"</code> */
	private static final String ATTR_ALLERGENLIST_INVOLUNTARY_FROM_RAW_MATERIAL = "allergenListInVoluntaryFromRawMaterial";
	/** Constant <code>TAG_WUSEDS="wUseds"</code> */
	private static final String TAG_WUSEDS = "wUseds";
	/** Constant <code>TAG_WUSED="wUsed"</code> */
	private static final String TAG_WUSED = "wUsed";
	/** Constant <code>DEFAULT_WUSED_MAX_RESULTS=20</code> */
	private static final int DEFAULT_WUSED_MAX_RESULTS = 20;
	/** Constant <code>MAX_LEVEL_PATTERN</code> */
	private static final Pattern MAX_LEVEL_PATTERN = Pattern.compile("^MaxLevel(\\d+)$", Pattern.CASE_INSENSITIVE);
	/** Constant <code>ONLY_LEVEL_PATTERN</code> */
	private static final Pattern ONLY_LEVEL_PATTERN = Pattern.compile("^OnlyLevel(\\d+)$", Pattern.CASE_INSENSITIVE);

	private final SystemConfigurationService systemConfigurationService;
	private final WUsedListService wUsedListService;
	private final WUsedAssociationResolver wUsedAssociationResolver;

	/**
	 * <p>extractInMultiLevel.</p>
	 *
	 * @return a {@link java.lang.Boolean} object
	 */
	private Boolean extractInMultiLevel() {
		return Boolean.parseBoolean(systemConfigurationService.confValue("beCPG.product.report.multiLevel"));
	}

	/**
	 * <p>extractNonEffectiveComponent.</p>
	 *
	 * @return a {@link java.lang.Boolean} object
	 */
	private Boolean extractNonEffectiveComponent() {
		return Boolean.parseBoolean(systemConfigurationService.confValue("beCPG.product.report.nonEffectiveComponent"));
	}

	/**
	 * <p>componentDatalistsToExtract.</p>
	 *
	 * @return a {@link java.lang.String} object
	 */
	private String componentDatalistsToExtract() {
		return systemConfigurationService.confValue("beCPG.product.report.componentDatalistsToExtract");
	}

	/**
	 * <p>extractPriceBreaks.</p>
	 *
	 * @return a {@link java.lang.Boolean} object
	 */
	private Boolean extractPriceBreaks() {
		return Boolean.parseBoolean(systemConfigurationService.confValue("beCPG.product.report.priceBreaks"));
	}

	/**
	 * <p>extractRawMaterial.</p>
	 *
	 * @return a {@link java.lang.Boolean} object
	 */
	private Boolean extractRawMaterial() {
		return Boolean.parseBoolean(systemConfigurationService.confValue("beCPG.product.report.extractRawMaterial"));
	}

	/**
	 * <p>extractWUsedConfig.</p>
	 *
	 * @return a {@link java.lang.String} object
	 */
	private String extractWUsedConfig() {
		return systemConfigurationService.confValue("beCPG.product.report.extractWUsed");
	}

	/**
	 * <p>extractWUsed.</p>
	 *
	 * @return a {@link java.lang.Boolean} object
	 */
	private Boolean extractWUsed() {
		String config = extractWUsedConfig();
		return (config != null) && !config.isBlank() && !"false".equalsIgnoreCase(config) && !"off".equalsIgnoreCase(config);
	}

	/**
	 * <p>showDeprecated.</p>
	 *
	 * @return a {@link java.lang.Boolean} object
	 */
	private Boolean showDeprecated() {
		return Boolean.parseBoolean(systemConfigurationService.confValue("beCPG.product.report.showDeprecatedXml"));
	}

	/**
	 * <p>nutLocalesToExtract.</p>
	 *
	 * @return a {@link java.lang.String} object
	 */
	private String nutLocalesToExtract() {
		return systemConfigurationService.confValue("beCPG.product.report.nutList.localesToExtract");
	}

	protected final PackagingHelper packagingHelper;

	private ScoreMarkingReportWriter scoreMarkingReportWriter;

	private NutritionFactsPanelRenderer nutritionFactsPanelRenderer;

	private IngredientIdentityReportWriter ingredientIdentityReportWriter;

	@Autowired
	/**
	 * <p>Constructor for ProductReportExtractorPlugin.</p>
	 *
	 * @param systemConfigurationService a {@link fr.becpg.repo.system.SystemConfigurationService} object
	 * @param packagingHelper a {@link fr.becpg.repo.product.formulation.PackagingHelper} object
	 * @param wUsedListService a {@link fr.becpg.repo.entity.datalist.WUsedListService} object
	 * @param wUsedAssociationResolver a {@link fr.becpg.repo.product.helper.WUsedAssociationResolver} object
	 */
	public ProductReportExtractorPlugin(SystemConfigurationService systemConfigurationService,
			PackagingHelper packagingHelper,
			WUsedListService wUsedListService,
			WUsedAssociationResolver wUsedAssociationResolver) {
		this.systemConfigurationService = systemConfigurationService;
		this.packagingHelper = packagingHelper;
		this.wUsedListService = wUsedListService;
		this.wUsedAssociationResolver = wUsedAssociationResolver;
	}

	/**
	 * <p>Setter for the field <code>scoreMarkingReportWriter</code>, injected by setter so that the
	 * extractors deriving from this one keep their constructor.</p>
	 *
	 * @param scoreMarkingReportWriter a {@link fr.becpg.repo.score.marking.ScoreMarkingReportWriter} object
	 */
	@Autowired
	public void setScoreMarkingReportWriter(ScoreMarkingReportWriter scoreMarkingReportWriter) {
		this.scoreMarkingReportWriter = scoreMarkingReportWriter;
	}

	/**
	 * <p>Setter for the field <code>nutritionFactsPanelRenderer</code>.</p>
	 *
	 * @param nutritionFactsPanelRenderer a {@link fr.becpg.repo.product.formulation.nutrient.facts.NutritionFactsPanelRenderer} object
	 */
	@Autowired
	public void setNutritionFactsPanelRenderer(NutritionFactsPanelRenderer nutritionFactsPanelRenderer) {
		this.nutritionFactsPanelRenderer = nutritionFactsPanelRenderer;
	}

	/**
	 * <p>Setter for the field <code>ingredientIdentityReportWriter</code>, injected by setter so that the
	 * extractors deriving from this one keep their constructor.</p>
	 *
	 * @param ingredientIdentityReportWriter a {@link fr.becpg.repo.product.report.IngredientIdentityReportWriter} object
	 */
	@Autowired
	public void setIngredientIdentityReportWriter(IngredientIdentityReportWriter ingredientIdentityReportWriter) {
		this.ingredientIdentityReportWriter = ingredientIdentityReportWriter;
	}

	static {
		hiddenNodeAttributes.add(PLMModel.PROP_NUT_FORMULA);
		hiddenNodeAttributes.add(PLMModel.PROP_LABEL_CLAIM_FORMULA);
		hiddenNodeAttributes.add(PLMModel.PROP_REQUIREMENT_CHECKSUM);
		
		hiddenDataListItemAttributes.add(PLMModel.PROP_REQUIREMENT_CHECKSUM);
		hiddenDataListItemAttributes.add(PLMModel.PROP_LCL_FORMULAERROR);
		hiddenDataListItemAttributes.add(PLMModel.ASSOC_LCL_MISSING_LABELCLAIMS);
		hiddenDataListItemAttributes.add(PLMModel.PROP_PHYSICOCHEMFORMULA_ERROR);
		hiddenDataListItemAttributes.add(PLMModel.PROP_NUTLIST_FORMULA_ERROR);
		hiddenDataListItemAttributes.add(PLMModel.PROP_NUTLIST_ROUNDED_VALUE);
		hiddenDataListItemAttributes.add(PLMModel.PROP_NUTLIST_PREPARED_ROUNDED_VALUE);
	}

	/**
	 * {@inheritDoc}
	 *
	 * load the datalists of the product data.
	 */
	@Override
	protected void loadDataLists(NodeRef entityNodeRef, Element dataListsElt, DefaultExtractorContext context) {
		loadDataLists(entityNodeRef, dataListsElt, context, true, 1);
	}

	/**
	 * <p>loadDataLists.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param dataListsElt a {@link org.dom4j.Element} object
	 * @param isExtractedProduct
	 *            extracted product (more info)
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 * @param level a int
	 */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	private void loadDataLists(NodeRef entityNodeRef, Element dataListsElt, DefaultExtractorContext context, boolean isExtractedProduct, int level) {

		RepositoryEntity entity = alfrescoRepository.findOne(entityNodeRef);

		QName type = nodeService.getType(entityNodeRef);

		Map<QName, List<? extends RepositoryEntity>> datalists = repositoryEntityDefReader.getDataLists(entity);

		NodeRef defaultVariantNodeRef = null;
		ProductData productData = null;

		if (entity instanceof ProductData) {
			productData = (ProductData) entity;
			defaultVariantNodeRef = loadVariants(productData, dataListsElt.getParent());
		}

		NodeRef listContainerNodeRef = entityListDAO.getListContainer(entityNodeRef);
		if (listContainerNodeRef != null) {
			List<NodeRef> listNodeRefs = entityListDAO.getExistingListsNodeRef(listContainerNodeRef);

			for (NodeRef listNodeRef : listNodeRefs) {
				QName dataListQName = QName.createQName((String) nodeService.getProperty(listNodeRef, DataListModel.PROP_DATALISTITEMTYPE),
						namespaceService);

				if (!DATALIST_SPECIFIC_EXTRACTOR.contains(dataListQName)) {
					
					String dataListName = (String) nodeService.getProperty(listNodeRef, ContentModel.PROP_NAME);

					StopWatchSupport.addCheckpoint("start_datalist_" + dataListQName.getLocalName());

					if ((datalists != null) && datalists.containsKey(dataListQName)
							&& shouldExtractList(isExtractedProduct, context, type, dataListQName)) {

					
						List<BeCPGDataObject> dataListItems = (List) datalists.get(dataListQName);
						if (dataListName.contains("@")) {
							dataListItems = alfrescoRepository.loadDataList(listNodeRef, dataListQName);
						}

						if ((dataListItems != null) && !dataListItems.isEmpty()) {

							Element dataListElt = dataListsElt.addElement(dataListQName.getLocalName() + "s");
							addDataListStateAndName(dataListElt, listNodeRef);

							for (BeCPGDataObject dataListItem : dataListItems) {
								Element nodeElt = dataListElt.addElement(dataListQName.getLocalName());

								if (dataListItem instanceof CompositionDataItem) {
									CompositionDataItem compositionDataItem = (CompositionDataItem) dataListItem;
									loadProductData(entityNodeRef, compositionDataItem.getComponent(), nodeElt, context, null);
								}

								loadDataListItemAttributesOverComponent(dataListItem, nodeElt, context);

								if (dataListItem instanceof AbstractManualVariantListDataItem) {
									extractVariants(((AbstractManualVariantListDataItem) dataListItem).getVariants(), nodeElt);
								}
							}
						}
					} else if (!BeCPGModel.TYPE_ACTIVITY_LIST.equals(dataListQName)
							&& shouldExtractList(isExtractedProduct, context, type, dataListQName)) {

						if ( dataListName.startsWith(RepoConsts.SMART_CONTENT_PREFIX) && isExtractedProduct) {
							loadSmartContent(dataListsElt,entityNodeRef, listNodeRef, dataListQName, context);
						} else {
							// extract specific datalists
							loadDataList(dataListsElt, listNodeRef, dataListQName, context);
						}
					}

					logDatalistStats(dataListsElt, dataListQName.getLocalName() + "s", dataListQName.getLocalName());
				}
			}
		}

		// the markings and the report panel are drawn for the entity the report is about, never for
		// the entities its associations extract with their lists
		boolean isReportEntity = isExtractedProduct && entityNodeRef.equals(context.getRootNodeRef());

		if (productData != null) {
			// lists extracted on entity and raw materials
			if (shouldExtractList(isExtractedProduct, context, type, PLMModel.TYPE_ORGANOLIST)) {
				StopWatchSupport.addCheckpoint("start_datalist_organo");
				loadOrganoLists(productData, dataListsElt, context);
				logDatalistStats(dataListsElt, PLMModel.TYPE_ORGANOLIST.getLocalName() + "s", "organo");
			}

			if (shouldExtractList(isExtractedProduct, context, type, PLMModel.TYPE_LABELCLAIMLIST)) {
				StopWatchSupport.addCheckpoint("start_datalist_labelclaim");
				loadLabelCLaimLists(productData, dataListsElt, context);
				logDatalistStats(dataListsElt, PLMModel.TYPE_LABELCLAIMLIST.getLocalName() + "s", "labelclaim");
			}

			if (shouldExtractList(isExtractedProduct, context, type, PLMModel.TYPE_INGLIST)) {
				StopWatchSupport.addCheckpoint("start_datalist_ing");
				loadIngLists(productData, dataListsElt, context);
				logDatalistStats(dataListsElt, PLMModel.TYPE_INGLIST.getLocalName() + "s", "ing");
			}

			if (shouldExtractList(isExtractedProduct, context, type, PLMModel.TYPE_NUTLIST)) {
				StopWatchSupport.addCheckpoint("start_datalist_nut");
				loadNutLists(productData, dataListsElt, context);
				loadNutritionFactsPanels(productData, dataListsElt, context, isReportEntity);
				logDatalistStats(dataListsElt, PLMModel.TYPE_NUTLIST.getLocalName() + "s", "nut");
			}

			// The markings are images drawn from the score list, not the list itself: a sheet that
			// narrows the lists it extracts, which most do, must still print its traffic lights.
			if (isReportEntity) {
				StopWatchSupport.addCheckpoint("start_score_markings");
				scoreMarkingReportWriter.write(productData, dataListsElt.getParent(), context.getReportData().getImages(), I18NUtil.getLocale());
			}
			
			if (!isExtractedProduct && shouldExtractList(isExtractedProduct, context, type, PLMModel.TYPE_DYNAMICCHARACTLIST)) {
				StopWatchSupport.addCheckpoint("start_datalist_dyncharact");
				loadDynamicCharactList(productData.getCompoListView().getDynamicCharactList(), dataListsElt);
				logDatalistStats(dataListsElt, PLMModel.TYPE_DYNAMICCHARACTLIST.getLocalName() + "s", "dyncharact");
			}

			if (shouldExtractList(isExtractedProduct, context, type, PLMModel.TYPE_MICROBIOLIST)) {
				StopWatchSupport.addCheckpoint("start_datalist_microbio");
				// MicrobioList
				List<MicrobioListDataItem> microbioList = null;
				NodeRef productMicrobioCriteriaNodeRef = null;

				if (!productData.getMicrobioList().isEmpty()) {
					microbioList = productData.getMicrobioList();
				} else {
					List<NodeRef> productMicrobioCriteriaNodeRefs = associationService.getTargetAssocs(entityNodeRef,
							PLMModel.ASSOC_PRODUCT_MICROBIO_CRITERIA);
					if (!productMicrobioCriteriaNodeRefs.isEmpty()) {
						productMicrobioCriteriaNodeRef = productMicrobioCriteriaNodeRefs.get(0);
						if (productMicrobioCriteriaNodeRef != null) {
							ProductData pmcData = (ProductData) alfrescoRepository.findOne(productMicrobioCriteriaNodeRef);
							microbioList = pmcData.getMicrobioList();
						}
					}
				}

				if ((microbioList != null) && !microbioList.isEmpty()) {
					Element microbioListsElt = dataListsElt.addElement(PLMModel.TYPE_MICROBIOLIST.getLocalName() + "s");
					addDataListStateAndName(microbioListsElt, microbioList.get(0).getParentNodeRef());
					if (productMicrobioCriteriaNodeRef != null) {
						loadNodeAttributes(productMicrobioCriteriaNodeRef, microbioListsElt, false, context);
					}
					for (MicrobioListDataItem dataItem : microbioList) {
						Element nodeElt = microbioListsElt.addElement(PLMModel.TYPE_MICROBIOLIST.getLocalName());
						loadDataListItemAttributes(dataItem, nodeElt, context);
					}
				}
				logDatalistStats(dataListsElt, PLMModel.TYPE_MICROBIOLIST.getLocalName() + "s", "microbio");
			}

			if (shouldExtractList(isExtractedProduct, context, type, PLMModel.TYPE_ALLERGENLIST)) {
				StopWatchSupport.addCheckpoint("start_datalist_allergen");
				loadAllergenLists(productData, dataListsElt, context);
				logDatalistStats(dataListsElt, PLMModel.TYPE_ALLERGENLIST.getLocalName() + "s", "allergen");
			}

			if (context.isPrefOn(EntityReportParameters.PARAM_EXTRACT_IN_MULTILEVEL, extractInMultiLevel())
					|| shouldExtractList(isExtractedProduct, context, type, PLMModel.TYPE_COMPOLIST)) {
				StopWatchSupport.addCheckpoint("start_datalist_compo");
				loadCompoList(productData, dataListsElt, context, level);
				logDatalistStats(dataListsElt, PLMModel.TYPE_COMPOLIST.getLocalName() + "s", "compo");
			}

			if (shouldExtractList(isExtractedProduct, context, type, PLMModel.TYPE_PACKAGINGLIST)) {
				StopWatchSupport.addCheckpoint("start_datalist_packaging");
				loadPackagingList(productData, dataListsElt, defaultVariantNodeRef, context, isExtractedProduct);
				logDatalistStats(dataListsElt, PLMModel.TYPE_PACKAGINGLIST.getLocalName() + "s", "packaging");
			}

			if (shouldExtractList(isExtractedProduct, context, type, MPMModel.TYPE_PROCESSLIST)) {
				StopWatchSupport.addCheckpoint("start_datalist_process");
				loadProcessList(productData, dataListsElt, context, isExtractedProduct);
				logDatalistStats(dataListsElt, MPMModel.TYPE_PROCESSLIST.getLocalName() + "s", "process");
			}

			if (isExtractedProduct && context.isPrefOn("extractPriceBreaks", extractPriceBreaks())) {
				StopWatchSupport.addCheckpoint("start_datalist_pricebreaks");
				extractPriceBreaks(productData, dataListsElt);
				logDatalistStats(dataListsElt, "priceBreaks", "pricebreaks");
			}

			// extract RawMaterials
			if (isExtractedProduct && context.isPrefOn("extractRawMaterial", extractRawMaterial())) {
				StopWatchSupport.addCheckpoint("start_datalist_rawmaterials");
				extractRawMaterials(productData, dataListsElt, context);
				logDatalistStats(dataListsElt, PLMModel.TYPE_RAWMATERIAL.getLocalName() + "s", "rawmaterials");
			}

			if (isExtractedProduct && (context.isPrefOn("extractWUsed", extractWUsed())
					|| hasExtractWUsedModePreference(context))) {
				StopWatchSupport.addCheckpoint("start_datalist_wused");
				extractWUsed(productData, dataListsElt, context);
				logDatalistStats(dataListsElt, TAG_WUSEDS, "wused");
			}

			if (shouldExtractList(isExtractedProduct, context, type, PLMModel.TYPE_INGLABELINGLIST)) {
				StopWatchSupport.addCheckpoint("start_datalist_inglabeling");
				// IngLabelingList
				if ((productData.getLabelingListView().getIngLabelingList() != null)
						&& !productData.getLabelingListView().getIngLabelingList().isEmpty()) {
					Element ingListElt = dataListsElt.addElement(PLMModel.TYPE_INGLABELINGLIST.getLocalName() + "s");
					addDataListStateAndName(ingListElt, productData.getLabelingListView().getIngLabelingList().get(0).getParentNodeRef());
					for (IngLabelingListDataItem dataItem : productData.getLabelingListView().getIngLabelingList()) {

						MLText labelingText = dataItem.getValue();
						MLText manualLabelingText = dataItem.getManualValue();

						Set<Locale> locales = new HashSet<>();
						if (labelingText != null) {
							locales.addAll(labelingText.getLocales());
						}

						if (manualLabelingText != null) {
							locales.addAll(manualLabelingText.getLocales());
						}

						for (Locale locale : locales) {

							if (logger.isTraceEnabled()) {
								logger.trace("ill, locale: " + locale);
							}

							String grpName = "";
							String grpKey = "";
							if (dataItem.getGrp() != null) {
								grpKey =  (String) nodeService.getProperty(dataItem.getGrp(), ContentModel.PROP_NAME);
								MLText grpMLText = (MLText) mlNodeService.getProperty(dataItem.getGrp(), PLMModel.PROP_LABELINGRULELIST_LABEL);
								if ((grpMLText != null) && (grpMLText.getValue(locale) != null) && !grpMLText.getValue(locale).isEmpty()) {
									grpName = grpMLText.getValue(locale);
								} else {
									grpName = grpKey;
								}
							}

							Element ingLabelingElt = ingListElt.addElement(PLMModel.TYPE_INGLABELINGLIST.getLocalName());

							List<QName> excludesProp = new ArrayList<>();
							excludesProp.add(PLMModel.ASSOC_ILL_GRP);
							excludesProp.add(PLMModel.PROP_ILL_VALUE);
							excludesProp.add(PLMModel.PROP_ILL_MANUAL_VALUE);
							excludesProp.add(PLMModel.PROP_ILL_LOG_VALUE);

							loadDataListItemAttributes(dataItem, ingLabelingElt, context, excludesProp);

							ingLabelingElt.addAttribute(ATTR_LANGUAGE, locale.getDisplayLanguage());
							ingLabelingElt.addAttribute(ATTR_LANGUAGE_CODE, locale.toString());
							ingLabelingElt.addAttribute(ATTR_GROUP, grpKey);
							addCDATA(ingLabelingElt, PLMModel.ASSOC_ILL_GRP, grpName, null);
							// #4510
							Element cDATAElt = ingLabelingElt.addElement(PLMModel.PROP_ILL_VALUE.getLocalName());
							cDATAElt.addCDATA(dataItem.getValue() != null ? dataItem.getValue().getValue(locale) : VALUE_NULL);
							cDATAElt = ingLabelingElt.addElement(PLMModel.PROP_ILL_MANUAL_VALUE.getLocalName());
							cDATAElt.addCDATA(dataItem.getManualValue() != null ? dataItem.getManualValue().getValue(locale) : VALUE_NULL);

							if (logger.isTraceEnabled()) {
								logger.trace("ingLabelingElt: " + ingLabelingElt.asXML());
							}
						}
					}
				}

				logDatalistStats(dataListsElt, PLMModel.TYPE_INGLABELINGLIST.getLocalName() + "s", "inglabeling");
			}

		}

	}



	/**
	 * <p>shouldExtractList.</p>
	 *
	 * @param isExtractedProduct a boolean
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 * @param type a {@link org.alfresco.service.namespace.QName} object
	 * @param dataListQName a {@link org.alfresco.service.namespace.QName} object
	 * @return a boolean
	 */
	private boolean shouldExtractList(boolean isExtractedProduct, DefaultExtractorContext context, QName type, QName dataListQName) {
		if (context != null && (context.isFilteredParam(dataListQName.getLocalName() + "s") || context.isFilteredParam("bcpg_" + dataListQName.getLocalName() + "s"))) {
			return false;
		}
		if (isExtractedProduct) {
			return !(context.isNotEmptyPrefs(EntityReportParameters.PARAM_ENTITY_DATALISTS_TO_EXTRACT, null)
					&& !context.multiPrefsEquals(EntityReportParameters.PARAM_ENTITY_DATALISTS_TO_EXTRACT, null,
							entityDictionaryService.toPrefixString(dataListQName)));
		}

		return context.multiPrefsEquals(EntityReportParameters.PARAM_COMPONENT_DATALISTS_TO_EXTRACT, componentDatalistsToExtract(),
				entityDictionaryService.toPrefixString(dataListQName))
				|| context.multiPrefsEquals(EntityReportParameters.PARAM_COMPONENT_DATALISTS_TO_EXTRACT, componentDatalistsToExtract(),
						entityDictionaryService.toPrefixString(dataListQName) + "|" + entityDictionaryService.toPrefixString(type));
	}

	/**
	 * Tells whether a characteristic is displayed in the language of the report, according to its
	 * report locales (see {@link ReportLocaleHelper#isLocaleListed}).
	 *
	 * @param charact the characteristic (nutrient, claim, allergen)
	 * @return true if it has no report locale or if the report language is one of them
	 */
	public boolean isCharactDisplayedForLocale(NodeRef charact) {
		if (mlNodeService.hasAspect(charact, ReportModel.ASPECT_REPORT_LOCALES)) {
			@SuppressWarnings("unchecked")
			List<String> langs = (List<String>) nodeService.getProperty(charact, ReportModel.PROP_REPORT_LOCALES);
			if ((langs != null) && !langs.isEmpty() && !"".equals(langs.get(0))) {
				return ReportLocaleHelper.isLocaleListed(langs, I18NUtil.getLocale());
			}
		}
		return true;
	}

	/** {@inheritDoc} */
	@Override
	protected void loadDataListItemAttributes(BeCPGDataObject dataListItem, Element nodeElt, DefaultExtractorContext context,
			List<QName> hiddentAttributes) {
		loadDataListItemAttributes(dataListItem, nodeElt, context, hiddentAttributes, false);
	}

	/**
	 * <p>loadCompoList.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param dataListsElt a {@link org.dom4j.Element} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 * @param level a int
	 */
	private void loadCompoList(ProductData productData, Element dataListsElt, DefaultExtractorContext context, int level) {
		// compoList
		String filter = "";
		if (!context.isPrefOn(EntityReportParameters.PARAM_EXTRACT_NON_EFFECTIVE_COMPONENT, extractNonEffectiveComponent())) {
			filter = EffectiveFilters.EFFECTIVE;
		}

		if (productData.hasCompoListEl(new EffectiveFilters<>(filter))) {
			List<CompoListDataItem> compoList = productData.getCompoList(new EffectiveFilters<>(filter));
			String reportKindCode = context != null ? context.getReportKindCode() : "";
			boolean hasReportKindAspect = false;
			if (reportKindCode != null && !reportKindCode.isEmpty()) {
				for (CompoListDataItem dataItem : compoList) {
					String[] repKindCodes = getReportKindCodes(dataItem.getNodeRef());
					if (Arrays.asList(repKindCodes).contains(reportKindCode)) {
						hasReportKindAspect = true;
						break;
					}
				}
			}

			List<CompoListDataItem> filteredCompos = new ArrayList<>();
			for (CompoListDataItem dataItem : compoList) {
				String[] repKindCodes = getReportKindCodes(dataItem.getNodeRef());
				if (Arrays.asList(repKindCodes).contains("None")) {
					continue;
				}
				if (hasReportKindAspect && !Arrays.asList(repKindCodes).contains(reportKindCode)) {
					continue;
				}
				filteredCompos.add(dataItem);
			}

			if (!filteredCompos.isEmpty()) {
				Element compoListElt = dataListsElt.addElement(PLMModel.TYPE_COMPOLIST.getLocalName() + "s");
				addDataListStateAndName(compoListElt, filteredCompos.get(0).getParentNodeRef());

				List<Map.Entry<CompoListDataItem, Element>> lineElements = new ArrayList<>();
				for (CompoListDataItem dataItem : filteredCompos) {
					if ((dataItem.getProduct() != null) && nodeService.exists(dataItem.getProduct())) {
						int lineIndex = compoListElt.elements().size();
						loadCompoListItem(productData.getNodeRef(), null, compoListElt, level,
								new CurrentLevelQuantities(alfrescoRepository, packagingHelper, productData, dataItem), context);
						if (compoListElt.elements().size() > lineIndex) {
							lineElements.add(Map.entry(dataItem, compoListElt.elements().get(lineIndex)));
						}
					}
				}
				costLocalSemiFinishedLines(lineElements);

				loadDynamicCharactList(productData.getCompoListView().getDynamicCharactList(), compoListElt);
				loadReqCtrlList(context, productData.getReqCtrlList(), compoListElt);
			}
		}

	}

	/**
	 * <p>loadProcessList.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param dataListsElt a {@link org.dom4j.Element} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 * @param isExtractedProduct a boolean
	 */
	private void loadProcessList(ProductData productData, Element dataListsElt, DefaultExtractorContext context, boolean isExtractedProduct) {
		String filter = "";
		if (!context.isPrefOn(EntityReportParameters.PARAM_EXTRACT_NON_EFFECTIVE_COMPONENT, extractNonEffectiveComponent())) {
			filter = EffectiveFilters.EFFECTIVE;
		}

		if (productData.hasProcessListEl(new EffectiveFilters<>(filter))) {
			Element processListElt = dataListsElt.addElement(MPMModel.TYPE_PROCESSLIST.getLocalName() + "s");
			addDataListStateAndName(processListElt, productData.getProcessList().get(0).getParentNodeRef());

			List<ProcessListDataItem> processList = productData.getProcessList(new EffectiveFilters<>(filter));
			String reportKindCode = context != null ? context.getReportKindCode() : "";
			boolean hasReportKindAspect = false;
			if (reportKindCode != null && !reportKindCode.isEmpty()) {
				for (ProcessListDataItem dataItem : processList) {
					String[] repKindCodes = getReportKindCodes(dataItem.getNodeRef());
					if (Arrays.asList(repKindCodes).contains(reportKindCode)) {
						hasReportKindAspect = true;
						break;
					}
				}
			}

			List<ProcessListDataItem> filteredProc = new ArrayList<>();
			for (ProcessListDataItem dataItem : processList) {
				String[] repKindCodes = getReportKindCodes(dataItem.getNodeRef());
				if (Arrays.asList(repKindCodes).contains("None")) {
					continue;
				}
				if (hasReportKindAspect && !Arrays.asList(repKindCodes).contains(reportKindCode)) {
					continue;
				}
				filteredProc.add(dataItem);
			}

			for (ProcessListDataItem dataItem : filteredProc) {
				loadProcessListItem(productData.getNodeRef(), new CurrentLevelQuantities(nodeService, alfrescoRepository, productData, dataItem),
						dataItem, processListElt, 1, context);
			}

			if (context.isPrefOn(EntityReportParameters.PARAM_EXTRACT_IN_MULTILEVEL, extractInMultiLevel()) && isExtractedProduct) {

				if (productData.hasCompoListEl(new EffectiveFilters<>(filter))) {

					for (CompoListDataItem dataItem : productData.getCompoList(new EffectiveFilters<>(filter))) {
						if ((dataItem.getProduct() != null) && nodeService.exists(dataItem.getProduct())) {

							if ((nodeService.getType(dataItem.getProduct()).equals(PLMModel.TYPE_SEMIFINISHEDPRODUCT)
									|| nodeService.getType(dataItem.getProduct()).equals(PLMModel.TYPE_FINISHEDPRODUCT))) {

								loadProcessListItemForCompo(productData.getNodeRef(), processListElt, 1,
										new CurrentLevelQuantities(alfrescoRepository, packagingHelper, productData, dataItem), context);
							}
						}
					}
				}

			}

			loadDynamicCharactList(productData.getProcessListView().getDynamicCharactList(), processListElt);
		}

	}

	/**
	 * <p>loadPackagingList.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param dataListsElt a {@link org.dom4j.Element} object
	 * @param defaultVariantNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 * @param isExtractedProduct a boolean
	 */
	private void loadPackagingList(ProductData productData, Element dataListsElt, NodeRef defaultVariantNodeRef, DefaultExtractorContext context,
			boolean isExtractedProduct) {
		String filter = "";
		if (!context.isPrefOn(EntityReportParameters.PARAM_EXTRACT_NON_EFFECTIVE_COMPONENT, extractNonEffectiveComponent())) {
			filter = EffectiveFilters.EFFECTIVE;
		}

		if (productData.hasPackagingListEl(new EffectiveFilters<>(filter))) {

			Element packagingListElt = dataListsElt.addElement(PLMModel.TYPE_PACKAGINGLIST.getLocalName() + "s");
			addDataListStateAndName(packagingListElt, productData.getPackagingList().get(0).getParentNodeRef());

			BigDecimal netWeightPrimary = BigDecimal.valueOf(FormulationHelper.getNetWeight(productData, FormulationHelper.DEFAULT_NET_WEIGHT));

			// display tare, net weight and gross weight
			BigDecimal tarePrimary = FormulationHelper.getTareInKg(productData.getTare(), productData.getTareUnit());
			if (tarePrimary == null) {
				tarePrimary = BigDecimal.valueOf(0d);
			}
			BigDecimal grossWeightPrimary = tarePrimary.add(netWeightPrimary);

			PackagingData packagingData = packagingHelper.getPackagingData(productData);
			// #31701: the packaging of the components counts for each unit of the product, as in the formulation
			VariantPackagingData compositionTare = PackagingHelper.getCompositionTareByLevel(productData);
			for (Map.Entry<NodeRef, VariantPackagingData> kv : packagingData.getVariants().entrySet()) {
				VariantPackagingData variantPackagingData = kv.getValue();
				LogisticTares logisticTares = new LogisticTares(tarePrimary, variantPackagingData, compositionTare);

				Element packgLevelMesuresElt = packagingListElt.addElement(TAG_PACKAGING_LEVEL_MEASURES);
				if (kv.getKey() != null) {
					packgLevelMesuresElt.addAttribute(ATTR_VARIANT_ID, (String) nodeService.getProperty(kv.getKey(), ContentModel.PROP_NAME));
					packgLevelMesuresElt.addAttribute(BeCPGModel.PROP_IS_DEFAULT_VARIANT.getLocalName(),
							Boolean.toString((Boolean) nodeService.getProperty(kv.getKey(), BeCPGModel.PROP_IS_DEFAULT_VARIANT)));
				} else {
					packgLevelMesuresElt.addAttribute(ATTR_VARIANT_ID, "");
					packgLevelMesuresElt.addAttribute(BeCPGModel.PROP_IS_DEFAULT_VARIANT.getLocalName(), "true");
				}

				packgLevelMesuresElt.addAttribute(ATTR_PKG_TARE_LEVEL_1, toString(tarePrimary));
				packgLevelMesuresElt.addAttribute(ATTR_PKG_NET_WEIGHT_LEVEL_1, toString(netWeightPrimary));
				packgLevelMesuresElt.addAttribute(ATTR_PKG_GROSS_WEIGHT_LEVEL_1, toString(grossWeightPrimary));

				if (variantPackagingData.getProductPerBoxes() != null) {

					BigDecimal tareSecondary = logisticTares.secondaryTare(variantPackagingData.getProductPerBoxes());

					BigDecimal netWeightSecondary = netWeightPrimary.multiply(BigDecimal.valueOf(variantPackagingData.getProductPerBoxes()));
					BigDecimal grossWeightSecondary = tareSecondary.add(netWeightSecondary);

					packgLevelMesuresElt.addAttribute(ATTR_PKG_TARE_LEVEL_2, toString(tareSecondary));
					packgLevelMesuresElt.addAttribute(ATTR_PKG_NET_WEIGHT_LEVEL_2, toString(netWeightSecondary));
					packgLevelMesuresElt.addAttribute(ATTR_PKG_GROSS_WEIGHT_LEVEL_2, toString(grossWeightSecondary));
					packgLevelMesuresElt.addAttribute(ATTR_NB_PRODUCTS_LEVEL_2, toString(variantPackagingData.getProductPerBoxes()));

					if (variantPackagingData.getBoxesPerPallet() != null) {

						BigDecimal tareTertiary = logisticTares.tertiaryTare(variantPackagingData.getProductPerBoxes(),
								variantPackagingData.getBoxesPerPallet());
						BigDecimal netWeightTertiary = netWeightSecondary.multiply(BigDecimal.valueOf(variantPackagingData.getBoxesPerPallet()));
						packgLevelMesuresElt.addAttribute(ATTR_PKG_TARE_LEVEL_3, toString(tareTertiary));
						packgLevelMesuresElt.addAttribute(ATTR_PKG_NET_WEIGHT_LEVEL_3, toString(netWeightTertiary));
						packgLevelMesuresElt.addAttribute(ATTR_PKG_GROSS_WEIGHT_LEVEL_3, toString(tareTertiary.add(netWeightTertiary)));
						packgLevelMesuresElt.addAttribute(ATTR_NB_PRODUCTS_LEVEL_3,
								toString(variantPackagingData.getProductPerBoxes() * variantPackagingData.getBoxesPerPallet()));
					}
				}
			}

			VariantPackagingData defaultVariantPackagingData = packagingData.getVariants().get(defaultVariantNodeRef);

			productData.setDefaultVariantPackagingData(defaultVariantPackagingData);

			List<PackagingListDataItem> pkgList = productData.getPackagingList(new EffectiveFilters<>(filter));
			String reportKindCode = context != null ? context.getReportKindCode() : "";
			boolean hasReportKindAspect = false;
			if (reportKindCode != null && !reportKindCode.isEmpty()) {
				for (PackagingListDataItem dataItem : pkgList) {
					String[] repKindCodes = getReportKindCodes(dataItem.getNodeRef());
					if (Arrays.asList(repKindCodes).contains(reportKindCode)) {
						hasReportKindAspect = true;
						break;
					}
				}
			}

			List<PackagingListDataItem> filteredPkgs = new ArrayList<>();
			for (PackagingListDataItem dataItem : pkgList) {
				String[] repKindCodes = getReportKindCodes(dataItem.getNodeRef());
				if (Arrays.asList(repKindCodes).contains("None")) {
					continue;
				}
				if (hasReportKindAspect && !Arrays.asList(repKindCodes).contains(reportKindCode)) {
					continue;
				}
				filteredPkgs.add(dataItem);
			}

			for (PackagingListDataItem dataItem : filteredPkgs) {
				loadPackagingItem(productData.getNodeRef(), new CurrentLevelQuantities(alfrescoRepository, productData, dataItem), dataItem,
						packagingListElt, context, 1, false, false);
			}

			if (context.isPrefOn(EntityReportParameters.PARAM_EXTRACT_IN_MULTILEVEL, extractInMultiLevel()) && isExtractedProduct) {

				if (productData.hasCompoListEl(new EffectiveFilters<>(filter))) {

					for (CompoListDataItem dataItem : productData.getCompoList(new EffectiveFilters<>(filter))) {
						if ((dataItem.getProduct() != null) && nodeService.exists(dataItem.getProduct())) {

							if ((nodeService.getType(dataItem.getProduct()).equals(PLMModel.TYPE_SEMIFINISHEDPRODUCT)
									|| nodeService.getType(dataItem.getProduct()).equals(PLMModel.TYPE_FINISHEDPRODUCT))) {

								loadPackagingListItemForCompo(productData.getNodeRef(), packagingListElt, 1,
										new CurrentLevelQuantities(alfrescoRepository, packagingHelper, productData, dataItem), context,
										defaultVariantNodeRef,
										(productData.getDropPackagingOfComponents() != null) && productData.getDropPackagingOfComponents());
							}
						}
					}
				}

			}

			loadDynamicCharactList(productData.getPackagingListView().getDynamicCharactList(), packagingListElt);
		}
	}

	/**
	 * <p>loadPackagingListItemForCompo.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param packagingListElt a {@link org.dom4j.Element} object
	 * @param level a int
	 * @param currentLevelQuantities a {@link fr.becpg.repo.product.data.CurrentLevelQuantities} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 * @param defaultVariantNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param dropPackagingOfComponents a boolean
	 */
	private void loadPackagingListItemForCompo(NodeRef entityNodeRef, Element packagingListElt, int level,
			CurrentLevelQuantities currentLevelQuantities, DefaultExtractorContext context, NodeRef defaultVariantNodeRef,
			boolean dropPackagingOfComponents) {

		if (level > 20) {
			addInfiniteLoopError(currentLevelQuantities, context);
			return;
		}

		if (currentLevelQuantities.getComponentProductData().hasPackagingListEl(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))
				|| hasCost(currentLevelQuantities.getComponentProductData(), CostType.Packaging)) {

			Element partElt = packagingListElt.addElement(PLMModel.TYPE_PACKAGINGLIST.getLocalName());

			loadProductData(entityNodeRef, currentLevelQuantities.getCompoListItem().getComponent(), partElt, context, CostType.Packaging);
			loadDataListItemAttributesOverComponent(currentLevelQuantities.getCompoListItem(), partElt, context);
			partElt.addAttribute(PLMModel.ASSOC_PACKAGINGLIST_PRODUCT.getLocalName(), currentLevelQuantities.getComponentProductData().getName());

			partElt.addAttribute(PLMModel.PROP_PACKAGINGLIST_LOSS_PERC.getLocalName(), Double.toString(currentLevelQuantities.getLossRatio()));
			partElt.addAttribute(PLMModel.PROP_PACKAGINGLIST_QTY.getLocalName(),
					currentLevelQuantities.getCompoListItem().getQtySubFormula() != null
							? currentLevelQuantities.getCompoListItem().getQtySubFormula().toString()
							: "");
			partElt.addAttribute(PLMModel.PROP_PACKAGINGLIST_UNIT.getLocalName(),
					currentLevelQuantities.getCompoListItem().getCompoListUnit() != null
							? currentLevelQuantities.getCompoListItem().getCompoListUnit().toString()
							: "");

			partElt.addAttribute(ATTR_PACKAGING_QTY_FOR_PRODUCT, Double.toString(currentLevelQuantities.getQtyForProduct()));
			partElt.addAttribute(ATTR_QTY_FOR_COST, Double.toString(currentLevelQuantities.getQtyForCost()));

			extractVariants(((AbstractEffectiveVariantListDataItem) currentLevelQuantities.getCompoListItem()).getVariants(), partElt);

			partElt.addAttribute(BeCPGModel.PROP_DEPTH_LEVEL.getLocalName(), Integer.toString(level));

			if (currentLevelQuantities.getComponentProductData().hasPackagingListEl(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {

				for (PackagingListDataItem packagingListDataItem : currentLevelQuantities.getComponentProductData()
						.getPackagingList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {

					loadPackagingItem(entityNodeRef, new CurrentLevelQuantities(alfrescoRepository, packagingListDataItem, currentLevelQuantities),
							packagingListDataItem, packagingListElt, context, level + 1, dropPackagingOfComponents, true);

				}
			}
		}

		if (currentLevelQuantities.getComponentProductData().hasCompoListEl(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {
			for (CompoListDataItem subDataItem : currentLevelQuantities.getComponentProductData()
					.getCompoList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {

				if ((subDataItem.getProduct() != null) && nodeService.exists(subDataItem.getProduct())) {

					if ((nodeService.getType(subDataItem.getProduct()).equals(PLMModel.TYPE_SEMIFINISHEDPRODUCT)
							|| nodeService.getType(subDataItem.getProduct()).equals(PLMModel.TYPE_FINISHEDPRODUCT))) {

						loadPackagingListItemForCompo(entityNodeRef, packagingListElt, level + 1,
								new CurrentLevelQuantities(alfrescoRepository, packagingHelper, subDataItem, currentLevelQuantities), context,
								defaultVariantNodeRef,
								dropPackagingOfComponents
										|| ((currentLevelQuantities.getComponentProductData().getDropPackagingOfComponents() != null)
												&& currentLevelQuantities.getComponentProductData().getDropPackagingOfComponents()));

					}

				}
			}

		}

	}

	/**
	 * <p>addInfiniteLoopError.</p>
	 *
	 * @param currentLevelQuantities a {@link fr.becpg.repo.product.data.CurrentLevelQuantities} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 */
	private void addInfiniteLoopError(CurrentLevelQuantities currentLevelQuantities, DefaultExtractorContext context) {
		context.setInfiniteLoop(true);
		String message = I18NUtil.getMessage("message.datasource.infinite-loop");
		context.getReportData().getLogs().add(new ReportableError(ReportableErrorType.ERROR, message,
				MLTextHelper.getI18NMessage("message.datasource.infinite-loop"), List.of(currentLevelQuantities.getCompoListItem().getNodeRef())));
		logger.error(
				"Infinite loop during datasource generation due to the following item: " + currentLevelQuantities.getCompoListItem().getNodeRef());
	}

	/**
	 * <p>loadProcessListItemForCompo.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param processListElt a {@link org.dom4j.Element} object
	 * @param level a int
	 * @param currentLevelQuantities a {@link fr.becpg.repo.product.data.CurrentLevelQuantities} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 */
	private void loadProcessListItemForCompo(NodeRef entityNodeRef, Element processListElt, int level, CurrentLevelQuantities currentLevelQuantities,
			DefaultExtractorContext context) {

		if (level > 20) {
			addInfiniteLoopError(currentLevelQuantities, context);
			return;
		}

		if (currentLevelQuantities.getComponentProductData().hasProcessListEl(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))
				|| hasCost(currentLevelQuantities.getComponentProductData(), CostType.Process)) {

			Element partElt = processListElt.addElement(MPMModel.TYPE_PROCESSLIST.getLocalName());
			loadProductData(entityNodeRef, currentLevelQuantities.getCompoListItem().getComponent(), partElt, context, CostType.Process);
			loadDataListItemAttributesOverComponent(currentLevelQuantities.getCompoListItem(), partElt, context);

			partElt.addAttribute(MPMModel.ASSOC_PL_RESOURCE.getLocalName(), currentLevelQuantities.getComponentProductData().getName());
			partElt.addAttribute(MPMModel.PROP_PL_QTY_RESOURCE.getLocalName(),
					currentLevelQuantities.getCompoListItem().getQtySubFormula() != null
							? currentLevelQuantities.getCompoListItem().getQtySubFormula().toString()
							: "");

			partElt.addAttribute(PLMModel.PROP_COMPOLIST_LOSS_PERC.getLocalName(), Double.toString(currentLevelQuantities.getLossRatio()));
			partElt.addAttribute(MPMModel.PROP_PL_QTY_RESOURCE.getLocalName(),
					currentLevelQuantities.getCompoListItem().getQtySubFormula() != null
							? currentLevelQuantities.getCompoListItem().getQtySubFormula().toString()
							: "");
			partElt.addAttribute(PLMModel.PROP_COMPOLIST_UNIT.getLocalName(),
					currentLevelQuantities.getCompoListItem().getCompoListUnit() != null
							? currentLevelQuantities.getCompoListItem().getCompoListUnit().toString()
							: "");

			partElt.addAttribute(ATTR_PROCESS_QTY_FOR_PRODUCT, Double.toString(currentLevelQuantities.getQtyForProduct()));
			partElt.addAttribute(ATTR_QTY_FOR_COST, Double.toString(currentLevelQuantities.getQtyForCost()));

			extractVariants(((AbstractEffectiveVariantListDataItem) currentLevelQuantities.getCompoListItem()).getVariants(), partElt);

			partElt.addAttribute(BeCPGModel.PROP_DEPTH_LEVEL.getLocalName(), Integer.toString(level));

			if (currentLevelQuantities.getComponentProductData().hasProcessListEl(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {

				for (ProcessListDataItem processListDataItem : currentLevelQuantities.getComponentProductData()
						.getProcessList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {

					loadProcessListItem(entityNodeRef,
							new CurrentLevelQuantities(nodeService, alfrescoRepository, processListDataItem, currentLevelQuantities),
							processListDataItem, processListElt, level + 1, context);

				}
			}
		}

		if (currentLevelQuantities.getComponentProductData().hasCompoListEl(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {
			for (CompoListDataItem subDataItem : currentLevelQuantities.getComponentProductData()
					.getCompoList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {
				if ((subDataItem.getProduct() != null) && nodeService.exists(subDataItem.getProduct())) {

					if ((nodeService.getType(subDataItem.getProduct()).equals(PLMModel.TYPE_SEMIFINISHEDPRODUCT)
							|| nodeService.getType(subDataItem.getProduct()).equals(PLMModel.TYPE_FINISHEDPRODUCT))) {

						loadProcessListItemForCompo(entityNodeRef, processListElt, level + 1,
								new CurrentLevelQuantities(alfrescoRepository, packagingHelper, subDataItem, currentLevelQuantities), context);
					}
				}
			}

		}

	}

	/**
	 * <p>hasCost.</p>
	 *
	 * @param componentProductData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param typeOfCost a {@link fr.becpg.repo.product.data.constraints.CostType} object
	 * @return a boolean
	 */
	private boolean hasCost(ProductData componentProductData, CostType typeOfCost) {
		for (CostListDataItem c : componentProductData.getCostList()) {
			if (c.getCost() != null) {
				String costType = (String) nodeService.getProperty(c.getCost(), PLMModel.PROP_COSTTYPE);
				if (typeOfCost.toString().equals(costType)) {
					return true;
				}

			}
		}
		return false;
	}

	/**
	 * <p>loadCompoListItem.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param parentDataItem a {@link fr.becpg.repo.product.data.productList.CompoListDataItem} object
	 * @param compoListElt a {@link org.dom4j.Element} object
	 * @param level a int
	 * @param currentLevelQuantities a {@link fr.becpg.repo.product.data.CurrentLevelQuantities} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 */
	protected void loadCompoListItem(NodeRef entityNodeRef, CompoListDataItem parentDataItem, Element compoListElt, int level,
			CurrentLevelQuantities currentLevelQuantities, DefaultExtractorContext context) {

		if (level > 20) {
			addInfiniteLoopError(currentLevelQuantities, context);
			return;
		}

		Element partElt = compoListElt.addElement(PLMModel.TYPE_COMPOLIST.getLocalName());
		loadProductData(entityNodeRef, currentLevelQuantities.getCompoListItem().getComponent(), partElt, context, CostType.Composition);
		loadDataListItemAttributesOverComponent(currentLevelQuantities.getCompoListItem(), partElt, context);

		partElt.addAttribute(ATTR_COMPOLIST_QTY_FOR_PRODUCT, Double.toString(currentLevelQuantities.getQtyForProduct()));
		partElt.addAttribute(ATTR_QTY_FOR_COST, Double.toString(currentLevelQuantities.getQtyForCost()));

		extractVariants(currentLevelQuantities.getCompoListItem().getVariants(), partElt);

		Element dataListsElt = null;
		if (context.isNotEmptyPrefs(EntityReportParameters.PARAM_COMPONENT_DATALISTS_TO_EXTRACT, componentDatalistsToExtract())) {

			boolean extractNextDatalist = true;

			if (context.getPreferences().containsKey(EntityReportParameters.PARAM_MAX_COMPOLIST_LEVEL_TO_EXTRACT)) {

				List<String> maxLevelPrefs = Arrays
						.asList(context.getPreferences().get(EntityReportParameters.PARAM_MAX_COMPOLIST_LEVEL_TO_EXTRACT).split(","));

				List<Integer> maxLevels = new ArrayList<>();

				for (String pref : maxLevelPrefs) {
					maxLevels.add(Integer.parseInt(pref));
				}

				int maxLevel = Collections.min(maxLevels);

				if (maxLevel < (level + 1)) {
					extractNextDatalist = false;
				}
			}

			if (extractNextDatalist) {
				dataListsElt = partElt.addElement(TAG_DATALISTS);
				loadDataLists(currentLevelQuantities.getCompoListItem().getProduct(), dataListsElt, context, false, level + 1);
			}
		}

		Integer depthLevel = currentLevelQuantities.getCompoListItem().getDepthLevel();
		if (depthLevel != null) {
			level = (depthLevel - 1) + level;
			partElt.addAttribute(BeCPGModel.PROP_DEPTH_LEVEL.getLocalName(), "" + level);
			partElt.addAttribute(ATTR_NODEREF, currentLevelQuantities.getCompoListItem().getNodeRef().toString());
			if (parentDataItem != null) {
				partElt.addAttribute(ATTR_PARENT_NODEREF, parentDataItem.getNodeRef().toString());
			}
		}

		if (context.isPrefOn(EntityReportParameters.PARAM_EXTRACT_IN_MULTILEVEL, extractInMultiLevel())) {

			if ((nodeService.getType(currentLevelQuantities.getCompoListItem().getProduct()).equals(PLMModel.TYPE_SEMIFINISHEDPRODUCT)
					|| nodeService.getType(currentLevelQuantities.getCompoListItem().getProduct()).equals(PLMModel.TYPE_FINISHEDPRODUCT))) {

				if (currentLevelQuantities.getComponentProductData().hasCompoListEl(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {
					if (dataListsElt != null) {
						loadDynamicCharactList(currentLevelQuantities.getComponentProductData().getCompoListView().getDynamicCharactList(),
								dataListsElt);
					}

					for (CompoListDataItem subDataItem : currentLevelQuantities.getComponentProductData()
							.getCompoList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {
						if (subDataItem.getProduct() != null) {

							boolean extractNextLevel = true;

							if (context.getPreferences().containsKey(EntityReportParameters.PARAM_MAX_COMPOLIST_LEVEL_TO_EXTRACT)) {
								List<String> maxLevelPrefs = Arrays
										.asList(context.getPreferences().get(EntityReportParameters.PARAM_MAX_COMPOLIST_LEVEL_TO_EXTRACT).split(","));

								List<Integer> maxLevels = new ArrayList<>();

								for (String pref : maxLevelPrefs) {
									maxLevels.add(Integer.parseInt(pref));
								}

								int maxLevel = Collections.min(maxLevels);

								if (maxLevel < (level + 1)) {
									extractNextLevel = false;
								}
							}

							if (extractNextLevel && !context.isInfiniteLoop()) {
								loadCompoListItem(entityNodeRef, currentLevelQuantities.getCompoListItem(), compoListElt, level + 1,
										new CurrentLevelQuantities(alfrescoRepository, packagingHelper, subDataItem, currentLevelQuantities),
										context);
							}
						}

					}

				}
			}
		}

	}

	/**
	 * <p>loadResourceParams.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ResourceProductData} object
	 * @param partElt a {@link org.dom4j.Element} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 */
	private void loadResourceParams(ResourceProductData productData, Element partElt, DefaultExtractorContext context) {
		if ((productData.getResourceParamList() != null) && !productData.getResourceParamList().isEmpty()) {

			Element dataListsElt = partElt.addElement(TAG_DATALISTS);
			Element resourceListsElt = dataListsElt.addElement(MPMModel.TYPE_RESOURCEPARAMLIST.getLocalName() + "s");
			addDataListStateAndName(resourceListsElt, productData.getResourceParamList().get(0).getParentNodeRef());

			for (ResourceParamListItem resourceParamListItem : productData.getResourceParamList()) {

				Element ressourceListElt = resourceListsElt.addElement(MPMModel.TYPE_RESOURCEPARAMLIST.getLocalName());

				loadDataListItemAttributes(resourceParamListItem, ressourceListElt, context);

			}
		}
	}

	/**
	 * <p>loadNutLists.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param dataListsElt a {@link org.dom4j.Element} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 */
	/**
	 * Hands the nutrition facts panels rendered by the labeling rules over to the report engine.
	 *
	 * <p>A panel is an SVG that lives only in the labeling value, so it is streamed as an in-memory
	 * image rather than written to the repository first. BIRT embeds it as vector graphics, which
	 * is what keeps the typography and the rules of a regulated panel exact in the PDF.</p>
	 */
	private void loadNutritionFactsPanels(ProductData productData, Element dataListsElt, DefaultExtractorContext context, boolean isReportEntity) {

		Element panelsElt = dataListsElt.getParent().addElement(TAG_NUTRITION_FACTS);
		String reportLocale = MLTextHelper.localeKey(I18NUtil.getLocale());
		boolean hasReportLocalePanel = false;

		for (IngLabelingListDataItem dataItem : labelingList(productData)) {
			for (Locale locale : panelLocales(dataItem)) {
				String panel = panelValue(dataItem, locale);
				if (isSvgPanel(panel)) {
					addNutritionFactsPanel(panelCode(dataItem), MLTextHelper.localeKey(locale), panel, panelsElt, context);
					hasReportLocalePanel = hasReportLocalePanel || reportLocale.equals(MLTextHelper.localeKey(locale));
				}
			}
		}

		if (isReportEntity && !hasReportLocalePanel) {
			addReportPanel(productData, panelsElt, context);
		}
	}

	private static List<IngLabelingListDataItem> labelingList(ProductData productData) {
		List<IngLabelingListDataItem> labelingList = productData.getLabelingListView().getIngLabelingList();
		return labelingList != null ? labelingList : List.of();
	}

	/**
	 * Without a Render rule for the locale of the report, the sheet still gets the panel its
	 * regulation asks for: the sheet used to draw it, it must not need a labeling rule to show it.
	 */
	private void addReportPanel(ProductData productData, Element panelsElt, DefaultExtractorContext context) {
		if (nutritionFactsPanelRenderer == null) {
			return;
		}
		Locale locale = I18NUtil.getLocale();
		nutritionFactsPanelRenderer.render(productData, locale)
				.ifPresent(panel -> addNutritionFactsPanel(REPORT_PANEL_CODE, MLTextHelper.localeKey(locale), panel, panelsElt, context));
	}

	private Set<Locale> panelLocales(IngLabelingListDataItem dataItem) {
		Set<Locale> locales = new HashSet<>();
		if (dataItem.getValue() != null) {
			locales.addAll(dataItem.getValue().getLocales());
		}
		if (dataItem.getManualValue() != null) {
			locales.addAll(dataItem.getManualValue().getLocales());
		}
		return locales;
	}

	private static boolean isSvgPanel(String panel) {
		return (panel != null) && panel.stripLeading().startsWith(SVG_ROOT_ELEMENT);
	}

	private void addNutritionFactsPanel(String code, String localeKey, String panel, Element panelsElt, DefaultExtractorContext context) {

		String imageId = NUTRITION_FACTS_IMAGE_PREFIX + toImageIdPart(code) + "_" + localeKey;

		Element panelElt = panelsElt.addElement(TAG_NUTRITION_FACT);
		panelElt.addAttribute(ATTR_IMAGE_ID, imageId);
		panelElt.addAttribute(ATTR_CODE, code);
		panelElt.addAttribute(ATTR_LOCALE, localeKey);
		SvgDimensions.of(panel).ifPresent(dimensions -> dimensions.writeTo(panelElt));

		context.getReportData().getImages().add(new EntityImageInfo(imageId, panel.getBytes(StandardCharsets.UTF_8), SVG_MIME_TYPE));
	}

	private String panelValue(IngLabelingListDataItem dataItem, Locale locale) {
		String manualValue = dataItem.getManualValue() != null ? dataItem.getManualValue().getValue(locale) : null;
		if ((manualValue != null) && !manualValue.isBlank()) {
			return manualValue;
		}
		return dataItem.getValue() != null ? dataItem.getValue().getValue(locale) : null;
	}

	/**
	 * An image id travels to the report engine as a resource key, and a rule is named freely by
	 * the user. Anything but letters, digits and underscores makes the image unreachable from the
	 * report, which fails with "The resource of this report item is not reachable".
	 */
	private String toImageIdPart(String code) {
		return code.replaceAll("[^A-Za-z0-9]+", "_");
	}

	private String panelCode(IngLabelingListDataItem dataItem) {
		if (dataItem.getGrp() == null) {
			return DEFAULT_PANEL_CODE;
		}
		return (String) nodeService.getProperty(dataItem.getGrp(), ContentModel.PROP_NAME);
	}

	private void loadNutLists(ProductData productData, Element dataListsElt, DefaultExtractorContext context) {

		if ((productData.getNutList() != null) && !productData.getNutList().isEmpty()) {

			Element nutListsElt = dataListsElt.addElement(PLMModel.TYPE_NUTLIST.getLocalName() + "s");
			addDataListStateAndName(nutListsElt, productData.getNutList().get(0).getParentNodeRef());

			for (NutListDataItem dataListItem : productData.getNutList()) {

				if (dataListItem.getNut() != null) {

					NutDataItem nut = (NutDataItem) alfrescoRepository.findOne(dataListItem.getNut());
					Element nutListElt = nutListsElt.addElement(PLMModel.TYPE_NUTLIST.getLocalName());

					loadDataListItemAttributes(dataListItem, nutListElt, context);

					String value = nutListElt.attributeValue(PLMModel.PROP_NUTLIST_VALUE.getLocalName());
					if ((value == null) || value.isEmpty()) {
						value = nutListElt.attributeValue(PLMModel.PROP_NUTLIST_FORMULATED_VALUE.getLocalName());
						nutListElt.addAttribute(PLMModel.PROP_NUTLIST_VALUE.getLocalName(), value);
					}

					value = nutListElt.attributeValue(PLMModel.PROP_NUTLIST_VALUE_PER_SERVING.getLocalName());
					if ((value == null) || value.isEmpty()) {
						value = nutListElt.attributeValue(PLMModel.PROP_NUTLIST_FORMULATED_VALUE_PER_SERVING.getLocalName());
						nutListElt.addAttribute(PLMModel.PROP_NUTLIST_VALUE_PER_SERVING.getLocalName(), value);
					}

					value = nutListElt.attributeValue(PLMModel.PROP_NUTLIST_MINI.getLocalName());
					if ((value == null) || value.isEmpty()) {
						value = nutListElt.attributeValue(PLMModel.PROP_NUTLIST_FORMULATED_MINI.getLocalName());
						nutListElt.addAttribute(PLMModel.PROP_NUTLIST_MINI.getLocalName(), value);
					}

					value = nutListElt.attributeValue(PLMModel.PROP_NUTLIST_MAXI.getLocalName());
					if ((value == null) || value.isEmpty()) {
						value = nutListElt.attributeValue(PLMModel.PROP_NUTLIST_FORMULATED_MAXI.getLocalName());
						nutListElt.addAttribute(PLMModel.PROP_NUTLIST_MAXI.getLocalName(), value);
					}

					value = nutListElt.attributeValue(PLMModel.PROP_NUTLIST_VALUE_PREPARED.getLocalName());
					if ((value == null) || value.isEmpty()) {
						value = nutListElt.attributeValue(PLMModel.PROP_NUTLIST_FORMULATED_PREPARED.getLocalName());
						nutListElt.addAttribute(PLMModel.PROP_NUTLIST_VALUE_PREPARED.getLocalName(), value);
					}

					for (RequirementListDataItem reqCtrlList : productData.getReqCtrlList()) {
						if (reqCtrlList.getReqDataType().equals(RequirementDataType.Nutrient)
								&& dataListItem.getCharactNodeRef().equals(reqCtrlList.getCharact())) {
							nutListElt.addAttribute(PLMModel.PROP_NUTLIST_FORMULA_ERROR.getLocalName(), "Error");
						}
					}

					nutListElt.addAttribute(RegulationFormulationHelper.ATTR_NUT_CODE, nut.getNutCode());
					nutListElt.addAttribute(BeCPGModel.PROP_COLOR.getLocalName(), nut.getNutColor());
					boolean isDisplayed = isCharactDisplayedForLocale(dataListItem.getNut());

					RegulationFormulationHelper.extractXMLAttribute(nutListElt, dataListItem.getRoundedValue(), I18NUtil.getLocale(), isDisplayed,
							context.getPrefValue("nutLocalesToExtract", nutLocalesToExtract()));

					if (Boolean.TRUE.equals(showDeprecated())) {

						addCDATA(nutListElt, PLMModel.PROP_NUTGDA, nut.getNutGDA() != null ? nut.getNutGDA().toString() : "", null);

						String assocNut = nutListElt.attributeValue(PLMModel.ASSOC_NUTLIST_NUT.getLocalName());
						if ((assocNut != null) && !assocNut.isEmpty()) {

							nutListsElt.addAttribute(generateKeyAttribute(assocNut), value != null ? value : "");

						} else {
							logger.warn("Nut is null for " + dataListItem.getNut());
						}
					}
				}
			}
		}
	}

	/**
	 * <p>loadOrganoLists.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param dataListsElt a {@link org.dom4j.Element} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 */
	private void loadOrganoLists(ProductData productData, Element dataListsElt, DefaultExtractorContext context) {
		if ((productData.getOrganoList() != null) && !productData.getOrganoList().isEmpty()) {
			Element organoListsElt = dataListsElt.addElement(PLMModel.TYPE_ORGANOLIST.getLocalName() + "s");
			addDataListStateAndName(organoListsElt, productData.getOrganoList().get(0).getParentNodeRef());

			for (OrganoListDataItem dataListItem : productData.getOrganoList()) {
				Element organoListElt = organoListsElt.addElement(PLMModel.TYPE_ORGANOLIST.getLocalName());
				loadDataListItemAttributes(dataListItem, organoListElt, context);
			}
		}
	}

	/**
	 * <p>loadLabelCLaimLists.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param dataListsElt a {@link org.dom4j.Element} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 */
	private void loadLabelCLaimLists(ProductData productData, Element dataListsElt, DefaultExtractorContext context) {
		if ((productData.getLabelClaimList() != null) && !productData.getLabelClaimList().isEmpty()) {
			Element lcListsElt = dataListsElt.addElement(PLMModel.TYPE_LABELCLAIMLIST.getLocalName() + "s");
			addDataListStateAndName(lcListsElt, productData.getLabelClaimList().get(0).getParentNodeRef());

			for (LabelClaimListDataItem dataListItem : productData.getLabelClaimList()) {
				if (dataListItem.getLabelClaim() != null) {
					Element lcListElt = lcListsElt.addElement(PLMModel.TYPE_LABELCLAIMLIST.getLocalName());
					loadDataListItemAttributes(dataListItem, lcListElt, context);

					boolean isDisplay = isCharactDisplayedForLocale(dataListItem.getLabelClaim());
					String displayMode = (isDisplay ? "O" : "");
					lcListElt.addAttribute("regulDisplayMode", displayMode);
				}
			}
		}
	}

	/**
	 * Writes the labeling threshold of an allergen on its allergen line, so that a report can tell whether the allergen
	 * has to be labeled, such as a fragrance allergen above 0.001 % in a leave-on cosmetic product.
	 *
	 * @param allergenNodeRef the allergen
	 * @param allergenListElt the allergen line element
	 */
	private void addRegulatoryThreshold(NodeRef allergenNodeRef, Element allergenListElt) {
		Double threshold = (Double) nodeService.getProperty(allergenNodeRef, PLMModel.PROP_ALLERGEN_REGULATORY_THRESHOLD);
		if (threshold != null) {
			allergenListElt.addAttribute(PLMModel.PROP_ALLERGEN_REGULATORY_THRESHOLD.getLocalName(), threshold.toString());
		}
	}

	/**
	 * <p>loadAllergenLists.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param dataListsElt a {@link org.dom4j.Element} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 */
	private void loadAllergenLists(ProductData productData, Element dataListsElt, DefaultExtractorContext context) {
		if ((productData.getAllergenList() != null) && !productData.getAllergenList().isEmpty()) {
			Element allergenListsElt = dataListsElt.addElement(PLMModel.TYPE_ALLERGENLIST.getLocalName() + "s");
			addDataListStateAndName(allergenListsElt, productData.getAllergenList().get(0).getParentNodeRef());

			String separator = ReportLocaleHelper.getListSeparator(I18NUtil.getLocale());
			StringBuilder volAllergens = null;
			StringBuilder inVolAllergens = null;
			StringBuilder inVolAllergensProcess = null;
			StringBuilder inVolAllergensRawMaterial = null;

			for (AllergenListDataItem dataListItem : productData.getAllergenList()) {
				if (dataListItem.getAllergen() != null) {
					Element allergenListElt = allergenListsElt.addElement(PLMModel.TYPE_ALLERGENLIST.getLocalName());
					loadDataListItemAttributes(dataListItem, allergenListElt, context);

					String allergenType = (String) nodeService.getProperty(dataListItem.getAllergen(), PLMModel.PROP_ALLERGEN_TYPE);
					addRegulatoryThreshold(dataListItem.getAllergen(), allergenListElt);
					boolean isDisplayed = isCharactDisplayedForLocale(dataListItem.getAllergen());
					String displayMode = "";

					if (isDisplayed) {
						displayMode = "O";

						if (allergenType != null) {
							allergenListElt.addAttribute("allergenType", allergenType);
							if (allergenType.equals("Major")) {

								displayMode = "M";
								String allergen = (String) nodeService.getProperty(dataListItem.getAllergen(), BeCPGModel.PROP_LEGAL_NAME);

								if ((allergen == null) || allergen.isEmpty()) {
									allergen = (String) nodeService.getProperty(dataListItem.getAllergen(), BeCPGModel.PROP_CHARACT_NAME);
								}

								if (allergen == null) {
									allergen = "###";
								}

								// concat allergens
								if (Boolean.TRUE.equals(dataListItem.getVoluntary())) {
									if (volAllergens == null) {
										volAllergens = new StringBuilder();
									} else {
										volAllergens.append(separator);
									}

									volAllergens.append(allergen);

								} else if (Boolean.TRUE.equals(dataListItem.getInVoluntary())) {
									if (inVolAllergens == null) {
										inVolAllergens = new StringBuilder();
									} else {
										inVolAllergens.append(separator);
									}
									inVolAllergens.append(allergen);

									boolean presentInRawMaterial = false;
									boolean presentInProcess = false;
									for (NodeRef inVoluntarySource : dataListItem.getInVoluntarySources()) {
										QName inVoluntarySourceType = nodeService.getType(inVoluntarySource);

										if (!presentInRawMaterial && PLMModel.TYPE_RAWMATERIAL.equals(inVoluntarySourceType)) {
											if (inVolAllergensRawMaterial == null) {
												inVolAllergensRawMaterial = new StringBuilder();
											} else {
												inVolAllergensRawMaterial.append(separator);
											}
											inVolAllergensRawMaterial.append(allergen);
											presentInRawMaterial = true;
										} else if (!presentInProcess && PLMModel.TYPE_RESOURCEPRODUCT.equals(inVoluntarySourceType)) {
											if (inVolAllergensProcess == null) {
												inVolAllergensProcess = new StringBuilder();
											} else {
												inVolAllergensProcess.append(separator);
											}
											inVolAllergensProcess.append(allergen);
											presentInProcess = true;
										}
									}

								}
							}
						}
					}
					allergenListElt.addAttribute("regulDisplayMode", displayMode);
				}

				allergenListsElt.addAttribute(PLMModel.PROP_ALLERGENLIST_VOLUNTARY.getLocalName(),
						volAllergens != null ? volAllergens.toString() : "");
				allergenListsElt.addAttribute(PLMModel.PROP_ALLERGENLIST_INVOLUNTARY.getLocalName(),
						inVolAllergens != null ? inVolAllergens.toString() : "");
				allergenListsElt.addAttribute(ATTR_ALLERGENLIST_INVOLUNTARY_FROM_PROCESS,
						inVolAllergensProcess != null ? inVolAllergensProcess.toString() : "");
				allergenListsElt.addAttribute(ATTR_ALLERGENLIST_INVOLUNTARY_FROM_RAW_MATERIAL,
						inVolAllergensRawMaterial != null ? inVolAllergensRawMaterial.toString() : "");
			}
		}
	}

	/**
	 * <p>loadIngLists.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param dataListsElt a {@link org.dom4j.Element} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 */
	private void loadIngLists(ProductData productData, Element dataListsElt, DefaultExtractorContext context) {
		if ((productData.getIngList() != null) && !productData.getIngList().isEmpty()) {
			Element ingListsElt = dataListsElt.addElement(PLMModel.TYPE_INGLIST.getLocalName() + "s");
			addDataListStateAndName(ingListsElt, productData.getIngList().get(0).getParentNodeRef());

			for (IngListDataItem dataListItem : productData.getIngList()) {
				if (dataListItem.getIng() != null) {
					Element ingListElt = ingListsElt.addElement(PLMModel.TYPE_INGLIST.getLocalName());
					ingredientIdentityReportWriter.write(dataListItem.getIng(), ingListElt);
					loadDataListItemAttributes(dataListItem, ingListElt, context);
				}
			}
		}
	}

	/**
	 * <p>extractRawMaterials.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param dataListsElt a {@link org.dom4j.Element} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 */
	private void extractRawMaterials(ProductData productData, Element dataListsElt, DefaultExtractorContext context) {

		Double productNetWeight = FormulationHelper.getNetWeight(productData, FormulationHelper.DEFAULT_NET_WEIGHT);

		Map<NodeRef, Double> rawMaterials = new HashMap<>();
		rawMaterials = AllocationHelper.extractAllocations(productData, rawMaterials, productNetWeight, alfrescoRepository);
		Double totalQty = 0d;
		for (Double qty : rawMaterials.values()) {
			totalQty += qty;
		}

		// sort
		List<Map.Entry<NodeRef, Double>> sortedRawMaterials = new ArrayList<>(rawMaterials.entrySet());
		Collections.sort(sortedRawMaterials, (r1, r2) -> r2.getValue().compareTo(r1.getValue()));

		// render
		Element rawMaterialsElt = dataListsElt.addElement(PLMModel.TYPE_RAWMATERIAL.getLocalName() + "s");
		for (Map.Entry<NodeRef, Double> entry : sortedRawMaterials) {
			Element rawMaterialElt = rawMaterialsElt.addElement(PLMModel.TYPE_RAWMATERIAL.getLocalName());
			loadAttributes(entry.getKey(), rawMaterialElt, true, null, context);
			addCDATA(rawMaterialElt, PLMModel.PROP_COMPOLIST_QTY, toString((100 * entry.getValue()) / (totalQty != 0d ? totalQty : 1d)), null);
			if (productNetWeight != 0d) {
				Element cDATAElt = rawMaterialElt.addElement(ATTR_COMPOLIST_QTY_FOR_PRODUCT);
				cDATAElt.addCDATA(
						toString((100 * entry.getValue()) / FormulationHelper.getNetWeight(productData, FormulationHelper.DEFAULT_NET_WEIGHT)));
			}
			Element rawMaterialDataListsElt = rawMaterialElt.addElement(TAG_DATALISTS);
			loadDataLists(entry.getKey(), rawMaterialDataListsElt, context, false, 1);
		}
	}

	/**
	 * <p>extractWUsed.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param dataListsElt a {@link org.dom4j.Element} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 */
	private void extractWUsed(ProductData productData, Element dataListsElt, DefaultExtractorContext context) {
		WUsedExtractionMode extractionMode = resolveWUsedExtractionMode(context);
		if (!extractionMode.isEnabled()) {
			return;
		}

		Element wUsedsElt = dataListsElt.addElement(TAG_WUSEDS);
		List<QName> associations = wUsedAssociationResolver.evaluateWUsedAssociations(productData.getNodeRef());
		PagingRequest pagingRequest = new PagingRequest(extractionMode.getMaxResults());

		for (QName association : associations) {
			MultiLevelListData wUsedData = wUsedListService.getWUsedEntity(productData.getNodeRef(), association,
					extractionMode.getMaxDepthLevel(), pagingRequest);
			appendWUsedEntries(wUsedsElt, wUsedData, extractionMode, context, association, null);
		}
	}

	/**
	 * <p>appendWUsedEntries.</p>
	 *
	 * @param wUsedsElt a {@link org.dom4j.Element} object
	 * @param wUsedData a {@link fr.becpg.repo.entity.datalist.data.MultiLevelListData} object
	 * @param extractionMode a {@link fr.becpg.repo.product.report.ProductReportExtractorPlugin.WUsedExtractionMode} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 * @param association a {@link org.alfresco.service.namespace.QName} object
	 * @param parentNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	private void appendWUsedEntries(Element wUsedsElt, MultiLevelListData wUsedData, WUsedExtractionMode extractionMode,
			DefaultExtractorContext context, QName association, NodeRef parentNodeRef) {

		for (Map.Entry<NodeRef, MultiLevelListData> entry : wUsedData.getTree().entrySet()) {
			NodeRef dataListItemNodeRef = entry.getKey();
			MultiLevelListData nextLevelData = entry.getValue();
			NodeRef sourceEntityNodeRef = nextLevelData.getEntityNodeRef();

			if ((sourceEntityNodeRef != null) && nodeService.exists(sourceEntityNodeRef)
					&& shouldExtractDepth(extractionMode, nextLevelData.getDepth())) {
				Element wUsedElt = wUsedsElt.addElement(TAG_WUSED);
				loadAttributes(sourceEntityNodeRef, wUsedElt, true, null, context);
				wUsedElt.addAttribute(BeCPGModel.PROP_DEPTH_LEVEL.getLocalName(), Integer.toString(nextLevelData.getDepth()));
				wUsedElt.addAttribute(ATTR_NODEREF, dataListItemNodeRef.toString());
				if (parentNodeRef != null) {
					wUsedElt.addAttribute(ATTR_PARENT_NODEREF, parentNodeRef.toString());
				}
				if (association != null) {
					wUsedElt.addAttribute("association", association.toPrefixString(namespaceService));
				}

				Element wUsedDataListsElt = wUsedElt.addElement(TAG_DATALISTS);
				loadDataLists(sourceEntityNodeRef, wUsedDataListsElt, context, false, 1);
			}

			appendWUsedEntries(wUsedsElt, nextLevelData, extractionMode, context, association, dataListItemNodeRef);
		}
	}

	/**
	 * <p>shouldExtractDepth.</p>
	 *
	 * @param extractionMode a {@link fr.becpg.repo.product.report.ProductReportExtractorPlugin.WUsedExtractionMode} object
	 * @param depth a int
	 * @return a boolean
	 */
	private boolean shouldExtractDepth(WUsedExtractionMode extractionMode, int depth) {
		if (extractionMode.onlyLevel()) {
			return depth == extractionMode.getMaxDepthLevel();
		}
		return true;
	}

	/**
	 * <p>resolveWUsedExtractionMode.</p>
	 *
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 * @return a {@link fr.becpg.repo.product.report.ProductReportExtractorPlugin.WUsedExtractionMode} object
	 */
	private WUsedExtractionMode resolveWUsedExtractionMode(DefaultExtractorContext context) {
		String modeConfig = context.getPrefValue("extractWUsed", extractWUsedConfig());
		if ("true".equalsIgnoreCase(modeConfig)) {
			modeConfig = extractWUsedConfig();
		}
		return WUsedExtractionMode.parse(modeConfig);
	}

	/**
	 * <p>hasExtractWUsedModePreference.</p>
	 *
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 * @return a boolean
	 */
	private boolean hasExtractWUsedModePreference(DefaultExtractorContext context) {
		if (!context.getPreferences().containsKey("extractWUsed")) {
			return false;
		}
		return WUsedExtractionMode.parse(context.getPrefValue("extractWUsed", null)).isEnabled();
	}

	private static final class WUsedExtractionMode {

		private final boolean enabled;
		private final boolean onlyLevel;
		private final int maxDepthLevel;
		private final int maxResults;

		private WUsedExtractionMode(boolean enabled, boolean onlyLevel, int maxDepthLevel, int maxResults) {
			this.enabled = enabled;
			this.onlyLevel = onlyLevel;
			this.maxDepthLevel = maxDepthLevel;
			this.maxResults = maxResults;
		}

		private static WUsedExtractionMode parse(String modeConfig) {
			if ((modeConfig == null) || modeConfig.isBlank() || "false".equalsIgnoreCase(modeConfig)
					|| "off".equalsIgnoreCase(modeConfig)) {
				return new WUsedExtractionMode(false, false, -1, DEFAULT_WUSED_MAX_RESULTS);
			}

			String[] tokens = modeConfig.split("\\|");
			String mode = tokens[0].trim();
			int maxResults = parseMaxResults(tokens);

			if ("AllLevel".equalsIgnoreCase(mode)) {
				return new WUsedExtractionMode(true, false, -1, maxResults);
			}

			Matcher maxLevelMatcher = MAX_LEVEL_PATTERN.matcher(mode);
			if (maxLevelMatcher.matches()) {
				int maxDepthLevel = Integer.parseInt(maxLevelMatcher.group(1));
				return new WUsedExtractionMode(maxDepthLevel > 0, false, maxDepthLevel, maxResults);
			}

			Matcher onlyLevelMatcher = ONLY_LEVEL_PATTERN.matcher(mode);
			if (onlyLevelMatcher.matches()) {
				int depthLevel = Integer.parseInt(onlyLevelMatcher.group(1));
				return new WUsedExtractionMode(depthLevel > 0, true, depthLevel, maxResults);
			}

			return new WUsedExtractionMode(false, false, -1, DEFAULT_WUSED_MAX_RESULTS);
		}

		private static int parseMaxResults(String[] tokens) {
			if (tokens.length < 2) {
				return DEFAULT_WUSED_MAX_RESULTS;
			}

			try {
				int maxResults = Integer.parseInt(tokens[1].trim());
				return maxResults > 0 ? maxResults : DEFAULT_WUSED_MAX_RESULTS;
			} catch (NumberFormatException e) {
				return DEFAULT_WUSED_MAX_RESULTS;
			}
		}

		private boolean isEnabled() {
			return enabled;
		}

		private boolean onlyLevel() {
			return onlyLevel;
		}

		private int getMaxDepthLevel() {
			return maxDepthLevel;
		}

		private int getMaxResults() {
			return maxResults;
		}
	}

	/**
	 * <p>extractPriceBreaks.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param dataListsElt a {@link org.dom4j.Element} object
	 */
	private void extractPriceBreaks(ProductData productData, Element dataListsElt) {

		Double netWeight = FormulationHelper.getNetWeight(productData, FormulationHelper.DEFAULT_NET_WEIGHT);

		List<PriceBreakReportData> priceBreaks = new ArrayList<>();
		extractPriceBreaks(productData, 1d, 1d, priceBreaks);

		Collections.sort(priceBreaks, (r1, r2) -> r2.getProjectedQty().compareTo(r1.getProjectedQty()));

		Map<Long, List<PriceBreakReportData>> ret = new LinkedHashMap<>();

		// Group by projected Qty
		for (PriceBreakReportData priceBreakReportData : priceBreaks) {
			Long projectedQty = 0L;
			if (priceBreakReportData.getProjectedQty() != null) {
				projectedQty = Math.round(priceBreakReportData.getProjectedQty() / netWeight);
			}

			if (ret.containsKey(projectedQty)) {
				ret.get(projectedQty).add(priceBreakReportData);
			} else {
				List<PriceBreakReportData> tmp = new ArrayList<>();
				tmp.add(priceBreakReportData);
				ret.put(projectedQty, tmp);
			}

		}

		// Merge PriceBreakReportData
		for (Map.Entry<Long, List<PriceBreakReportData>> entry : ret.entrySet()) {
			for (Map.Entry<Long, List<PriceBreakReportData>> entry2 : ret.entrySet()) {
				if (entry2.getKey() < entry.getKey()) {
					for (PriceBreakReportData pbrd : entry2.getValue()) {
						boolean add = true;
						for (PriceBreakReportData pbrd2 : entry.getValue()) {
							if (pbrd2.getProduct().equals(pbrd.getProduct())) {
								add = false;
								break;
							}
						}
						if (add) {
							entry.getValue().add(pbrd);
						}
					}

				}
			}

		}

		// Add to XML
		Element priceBreaksElt = dataListsElt.addElement("priceBreaks");

		for (Map.Entry<Long, List<PriceBreakReportData>> entry : ret.entrySet()) {

			Element priceBreakElt = priceBreaksElt.addElement("priceBreak");
			List<PriceBreakReportData> tmp = entry.getValue();
			priceBreakElt.addAttribute("projectedQty", entry.getKey().toString());

			String products = "";
			double totalSimulatedValue = 0d;

			for (PriceBreakReportData priceBreakReportData : tmp) {

				Element priceBreakEltDetailElt = priceBreakElt.addElement("priceBreakDetail");
				priceBreakEltDetailElt.addAttribute("cost",
						(String) nodeService.getProperty(priceBreakReportData.getCost(), BeCPGModel.PROP_CHARACT_NAME));

				String product = (String) nodeService.getProperty(priceBreakReportData.getProduct(), ContentModel.PROP_NAME);
				priceBreakEltDetailElt.addAttribute("product", product);
				priceBreakEltDetailElt.addAttribute("projectedQtyByKg", Math.round(priceBreakReportData.getProjectedQty()) + "");
				priceBreakEltDetailElt.addAttribute("projectedQty", Math.round(priceBreakReportData.getProjectedQty() / netWeight) + "");

				priceBreakEltDetailElt.addAttribute(PLMModel.PROP_PRICELIST_VALUE.getLocalName(), "" + priceBreakReportData.getPriceListValue());
				priceBreakEltDetailElt.addAttribute(PLMModel.PROP_PRICELIST_UNIT.getLocalName(), priceBreakReportData.getPriceListUnit());
				priceBreakEltDetailElt.addAttribute(PLMModel.PROP_PRICELIST_PURCHASE_QTY.getLocalName(),
						"" + priceBreakReportData.getPriceListPurchaseValue());
				priceBreakEltDetailElt.addAttribute(PLMModel.PROP_PRICELIST_PREF_RANK.getLocalName(),
						"" + priceBreakReportData.getPriceListPrefRank());
				priceBreakEltDetailElt.addAttribute(PLMModel.PROP_PRICELIST_PURCHASE_UNIT.getLocalName(),
						priceBreakReportData.getPriceListPurchaseUnit());

				String suppliers = "";
				if (priceBreakReportData.getSuppliers() != null) {
					for (NodeRef supplier : priceBreakReportData.getSuppliers()) {
						if (!suppliers.isEmpty()) {
							suppliers += ",";
						}
						suppliers += (String) nodeService.getProperty(supplier, ContentModel.PROP_NAME);
					}

				}

				priceBreakEltDetailElt.addAttribute("suppliers", suppliers);

				String geoOrigins = "";
				if (priceBreakReportData.getGeoOrigins() != null) {
					for (NodeRef geoOrigin : priceBreakReportData.getGeoOrigins()) {
						if (!geoOrigins.isEmpty()) {
							geoOrigins += ",";
						}
						geoOrigins += (String) nodeService.getProperty(geoOrigin, BeCPGModel.PROP_CHARACT_NAME);
					}

				}

				priceBreakEltDetailElt.addAttribute("geoOrigins", geoOrigins);

				if (!suppliers.isEmpty()) {
					product += " [" + suppliers + "]";
				}

				if (Math.round(priceBreakReportData.getProjectedQty() / netWeight) == entry.getKey()) {
					if (!products.isEmpty()) {
						products += ",";
					}

					products += product;

				}
				Double simulatedValue = priceBreakReportData.getSimulatedValue() != null ? priceBreakReportData.getSimulatedValue() : 0d;
				priceBreakEltDetailElt.addAttribute("simulatedValue", simulatedValue.toString());
				totalSimulatedValue += simulatedValue;

			}

			Double unitTotalCost = productData.getUnitTotalCost() != null ? productData.getUnitTotalCost() : 0d;

			if ((productData.getUnit() != null) && productData.getUnit().isP()) {
				unitTotalCost += totalSimulatedValue;
			} else {
				unitTotalCost += (netWeight * totalSimulatedValue);
			}
			priceBreakElt.addAttribute("products", products);
			priceBreakElt.addAttribute("simulatedValue", Double.toString(totalSimulatedValue));
			priceBreakElt.addAttribute("unitTotalCost", unitTotalCost.toString());

		}

	}

	/**
	 * <p>extractPriceBreaks.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param parentLossRatio a {@link java.lang.Double} object
	 * @param parentQty a {@link java.lang.Double} object
	 * @param priceBreaks a {@link java.util.List} object
	 */
	private void extractPriceBreaks(ProductData productData, Double parentLossRatio, Double parentQty, List<PriceBreakReportData> priceBreaks) {

		Double netWeight = FormulationHelper.getNetWeight(productData, FormulationHelper.DEFAULT_NET_WEIGHT);

		for (CompoListDataItem compoList : productData.getCompoList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {
			if ((compoList.getProduct() != null) && !DeclarationType.Omit.equals(compoList.getDeclType())) {
				Double qty = FormulationHelper.getQtyInKg(compoList);

				ProductData componentProduct = (ProductData) alfrescoRepository.findOne(compoList.getProduct());

				Double qtyForCost = FormulationHelper.getQtyForCost(compoList, parentLossRatio, componentProduct, false);

				if (logger.isDebugEnabled()) {
					logger.debug(
							"Get rawMaterial " + componentProduct.getName() + "qty: " + qty + " netWeight " + netWeight + " parentQty " + parentQty);
				}
				if ((qty != null) && (netWeight != 0d)) {
					qty = (parentQty * qty * FormulationHelper.getYield(compoList)) / (100 * netWeight);

					qtyForCost = (parentQty * qtyForCost * FormulationHelper.getYield(compoList)) / (100 * netWeight);

					if (componentProduct.isRawMaterial()) {

						createPriceBreakReportData(productData, componentProduct, qty, qtyForCost, priceBreaks);

					} else if (!componentProduct.isLocalSemiFinished()) {
						Double lossPerc = FormulationHelper.getComponentLossPerc(componentProduct, compoList);
						Double newLossPerc = FormulationHelper.calculateLossPerc(parentLossRatio, lossPerc);

						extractPriceBreaks(componentProduct, newLossPerc, qty, priceBreaks);
					}
				}
			}
		}

		extractPriceBreaksForPackaging(productData, priceBreaks, parentQty / (netWeight != 0d ? netWeight : 1d));
	}

	/**
	 * <p>extractPriceBreaksForPackaging.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param priceBreaks a {@link java.util.List} object
	 * @param parentQty a {@link java.lang.Double} object
	 */
	private void extractPriceBreaksForPackaging(ProductData productData, List<PriceBreakReportData> priceBreaks, Double parentQty) {

		for (PackagingListDataItem packagingListDataItem : productData.getPackagingList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {
			ProductData componentProduct = (ProductData) alfrescoRepository.findOne(packagingListDataItem.getComponent());

			Double qtyForCost = FormulationHelper.getQtyForCostByPackagingLevel(productData, packagingListDataItem, componentProduct);

			if (componentProduct.isPackagingKit()) {
				extractPriceBreaksForPackaging(componentProduct, priceBreaks, parentQty * qtyForCost);
			} else {
				createPriceBreakReportData(productData, componentProduct, qtyForCost * parentQty, qtyForCost * parentQty, priceBreaks);
			}

		}

	}

	/**
	 * <p>createPriceBreakReportData.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param componentProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param qty a {@link java.lang.Double} object
	 * @param qtyForCost a {@link java.lang.Double} object
	 * @param priceBreaks a {@link java.util.List} object
	 */
	private void createPriceBreakReportData(ProductData productData, ProductData componentProduct, Double qty, Double qtyForCost,
			List<PriceBreakReportData> priceBreaks) {
		if (componentProduct.getPriceList() != null) {
			for (PriceListDataItem item : componentProduct.getPriceList()) {
				PriceBreakReportData priceBreakReportData = new PriceBreakReportData();

				priceBreakReportData.setCost(item.getCost());
				priceBreakReportData.setProduct(componentProduct.getNodeRef());
				priceBreakReportData.setSuppliers(item.getSuppliers());
				priceBreakReportData.setGeoOrigins(item.getGeoOrigins());
				priceBreakReportData.setPriceListValue(item.getValue());
				priceBreakReportData.setPriceListUnit(item.getUnit());
				priceBreakReportData.setPriceListPrefRank(item.getPrefRank());
				priceBreakReportData.setPriceListPurchaseValue(item.getPurchaseValue());
				priceBreakReportData.setPriceListPurchaseUnit(item.getPurchaseUnit());

				Double purchaseValue = item.getPurchaseValue();

				if ((item.getPurchaseUnit() != null) && (!item.getPurchaseUnit().isEmpty())) {
					ProductUnit purchaseUnit = ProductUnit.valueOf(item.getPurchaseUnit());

					if (purchaseValue != null) {

						if (purchaseUnit.isWeight() || purchaseUnit.isVolume()) {
							purchaseValue = purchaseValue / purchaseUnit.getUnitFactor();
						} else if (purchaseUnit.isP()) {
							purchaseValue = purchaseValue * FormulationHelper.getNetWeight(productData, 1d);
						}

					}
				}

				if ((qty != 0) && (qty != null) && (purchaseValue != null)) {
					priceBreakReportData.setProjectedQty(item.getPurchaseValue() / qty);
				}

				if ((item.getValue() != null) && (qtyForCost != null)) {
					for (CostListDataItem cost : componentProduct.getCostList()) {
						if (((cost.getCost() != null) && (cost.getValue() != null)) && cost.getCost().equals(item.getCost())) {

							Double simulatedValue = (item.getValue() - cost.getValue()) * qtyForCost;
							priceBreakReportData.setSimulatedValue(simulatedValue);
							break;
						}

					}
				}

				priceBreaks.add(priceBreakReportData);
			}

		}
	}

	/** {@inheritDoc} */
	@Override
	protected boolean loadTargetAssoc(NodeRef entityNodeRef, AssociationDefinition assocDef, Element entityElt, DefaultExtractorContext context) {

		// compatibility with existing reports
		if (assocDef.getName().equals(PLMModel.ASSOC_STORAGE_CONDITIONS) || assocDef.getName().equals(PLMModel.ASSOC_PRECAUTION_OF_USE)) {
			extractTargetAssoc(entityNodeRef, assocDef, entityElt, context, false);
			return true;
		} else {
			return super.loadTargetAssoc(entityNodeRef, assocDef, entityElt, context);
		}
	}

	/**
	 * <p>loadPackagingItem.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param currentLevelQuantities a {@link fr.becpg.repo.product.data.CurrentLevelQuantities} object
	 * @param dataItem a {@link fr.becpg.repo.product.data.productList.PackagingListDataItem} object
	 * @param packagingListElt a {@link org.dom4j.Element} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 * @param level a int
	 * @param dropPackagingOfComponents a boolean
	 * @param isPackagingOfComponent a boolean
	 */
	private void loadPackagingItem(NodeRef entityNodeRef, CurrentLevelQuantities currentLevelQuantities, PackagingListDataItem dataItem,
			Element packagingListElt, DefaultExtractorContext context, int level, boolean dropPackagingOfComponents, boolean isPackagingOfComponent) {

		if (nodeService.getType(dataItem.getProduct()).equals(PLMModel.TYPE_PACKAGINGKIT)) {
			loadPackagingKit(entityNodeRef, currentLevelQuantities, dataItem, packagingListElt, context, level, dropPackagingOfComponents,
					isPackagingOfComponent);
			Element imgsElt = (Element) packagingListElt.getDocument().selectSingleNode(TAG_ENTITY + "/" + TAG_IMAGES);
			if (imgsElt != null) {
				extractPackagingImages(dataItem.getProduct(), imgsElt, context, dataItem, dropPackagingOfComponents, isPackagingOfComponent);
			}
		} else {
			loadPackaging(entityNodeRef, currentLevelQuantities, dataItem, packagingListElt, context, level, dropPackagingOfComponents,
					isPackagingOfComponent);
		}
	}

	/**
	 * <p>extractPackagingImages.</p>
	 *
	 * @param product a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param imgsElt a {@link org.dom4j.Element} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 * @param dataItem a {@link fr.becpg.repo.product.data.productList.PackagingListDataItem} object
	 * @param dropPackagingOfComponents a boolean
	 * @param isPackagingOfComponent a boolean
	 */
	private void extractPackagingImages(NodeRef product, Element imgsElt, DefaultExtractorContext context, PackagingListDataItem dataItem,
			boolean dropPackagingOfComponents, boolean isPackagingOfComponent) {

		Map<String, String> extraAttributes = new HashMap<>();

		PackagingLevel packLevel = dataItem.getPkgLevel();
		if (packLevel == null) {
			packLevel = PackagingLevel.Primary;
		}

		// #31701: keep secondary/tertiary packaging of sub-components in the report (only the explicit
		// "drop packaging of components" flag hides component packaging now).
		extraAttributes.put(PLMModel.PROP_PRODUCT_DROP_PACKAGING_OF_COMPONENTS.getLocalName(), Boolean.toString(dropPackagingOfComponents));

		extractEntityImages(product, imgsElt, context, extraAttributes);

	}

	/**
	 * <p>loadPackaging.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param currentLevelQuantities a {@link fr.becpg.repo.product.data.CurrentLevelQuantities} object
	 * @param dataItem a {@link fr.becpg.repo.product.data.productList.PackagingListDataItem} object
	 * @param packagingListElt a {@link org.dom4j.Element} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 * @param level a int
	 * @param dropPackagingOfComponents a boolean
	 * @param isPackagingOfComponent a boolean
	 * @return a {@link org.dom4j.Element} object
	 */
	private Element loadPackaging(NodeRef entityNodeRef, CurrentLevelQuantities currentLevelQuantities, PackagingListDataItem dataItem,
			Element packagingListElt, DefaultExtractorContext context, int level, boolean dropPackagingOfComponents, boolean isPackagingOfComponent) {

		Element partElt = packagingListElt.addElement(PLMModel.TYPE_PACKAGINGLIST.getLocalName());
		loadProductData(entityNodeRef, dataItem.getComponent(), partElt, context, CostType.Packaging);
		if (Boolean.TRUE.equals(dataItem.getIsRecycle())) {
			partElt.addAttribute("currentCost", Double.toString(0d));
			partElt.addAttribute("previousCost", Double.toString(0d));
			partElt.addAttribute("futureCost", Double.toString(0d));
		}
		loadDataListItemAttributesOverComponent(dataItem, partElt, context);
		loadPackagingMaterials(partElt, dataItem, context);

		extractVariants(dataItem.getVariants(), partElt);

		// we want labeling template <labelingTemplate>...</labelingTemplate>
		if (nodeService.hasAspect(dataItem.getNodeRef(), PackModel.ASPECT_LABELING)) {
			extractTargetAssoc(dataItem.getNodeRef(), dictionaryService.getAssociation(PackModel.ASSOC_LABELING_TEMPLATE), partElt, context, false);
		}

		partElt.addAttribute(BeCPGModel.PROP_DEPTH_LEVEL.getLocalName(), Integer.toString(level));
		PackagingLevel packLevel = dataItem.getPkgLevel();

		if (packLevel == null) {
			packLevel = PackagingLevel.Primary;
		}

		if ((dataItem.getQty() != null) && (dataItem.getPackagingListUnit() != null)) {

			// we display the quantity used in the SF
			// partElt.addAttribute(PLMModel.PROP_PACKAGINGLIST_QTY.getLocalName(),
			// Double.toString(dataItem.getQty() * sfQty));
			//			double qty = ProductUnit.PP.equals(dataItem.getPackagingListUnit()) ? 1 : dataItem.getQty();
			//			if ((dataItem.getPackagingListUnit() != null) && dataItem.getPackagingListUnit().isWeight()) {
			//				qty = qty / dataItem.getPackagingListUnit().getUnitFactor();
			//			}
			Double qtyForProduct = currentLevelQuantities.getQtyForProduct();
			Double qtyForCost = currentLevelQuantities.getQtyForCost();
			//			if (packLevel.equals(PackagingLevel.Secondary) && (defaultVariantPackagingData.getProductPerBoxes() != null)
			//					&& (defaultVariantPackagingData.getProductPerBoxes() != 0)) {
			//				qtyForProduct = ( currentLevelQuantities.getQtyForProduct()) / defaultVariantPackagingData.getProductPerBoxes();
			//				qtyForCost = currentLevelQuantities.getQtyForCost() / defaultVariantPackagingData.getProductPerBoxes();
			//			} else if (packLevel.equals(PackagingLevel.Tertiary) && (defaultVariantPackagingData.getProductPerPallet() != null)
			//					&& (defaultVariantPackagingData.getProductPerPallet() != 0)) {
			//				qtyForProduct = ( currentLevelQuantities.getQtyForProduct()) / defaultVariantPackagingData.getProductPerPallet();
			//				qtyForCost =  currentLevelQuantities.getQtyForCost() / defaultVariantPackagingData.getProductPerPallet();
			//			}
			partElt.addAttribute(ATTR_PACKAGING_QTY_FOR_PRODUCT, Double.toString(qtyForProduct));

			partElt.addAttribute(ATTR_QTY_FOR_COST, Double.toString(qtyForCost));

			// #31701: keep secondary/tertiary packaging of sub-components in the report.
			partElt.addAttribute(PLMModel.PROP_PRODUCT_DROP_PACKAGING_OF_COMPONENTS.getLocalName(),
					Boolean.toString(dropPackagingOfComponents));
		}
		return partElt;
	}

	/**
	 * <p>Details the materials of a packaging line, under a &lt;packMaterialLists&gt; element.</p>
	 * <p>
	 * The weights are computed as in
	 * {@link fr.becpg.repo.product.formulation.PackagingMaterialFormulationHandler}, so that the detail
	 * of a packaging line sums up to the packMaterialList formulated on the entity. Extraction is opt-in
	 * through the <code>extractPackagingMaterials</code> report preference (see #31702).
	 *
	 * @param packagingElt a {@link org.dom4j.Element} object
	 * @param dataItem a {@link fr.becpg.repo.product.data.productList.PackagingListDataItem} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 */
	private void loadPackagingMaterials(Element packagingElt, PackagingListDataItem dataItem, DefaultExtractorContext context) {

		if (!context.isPrefOn(PARAM_EXTRACT_PACKAGING_MATERIALS, Boolean.FALSE) || Boolean.TRUE.equals(dataItem.getIsRecycle())
				|| (dataItem.getProduct() == null) || !nodeService.exists(dataItem.getProduct())) {
			return;
		}

		if (!(alfrescoRepository.findOne(dataItem.getProduct()) instanceof PackagingMaterialData packagingMaterial)) {
			return;
		}

		BigDecimal tare = FormulationHelper.getTareInKg(dataItem, packagingMaterial).multiply(KG_TO_G);

		if ((packagingMaterial.getPackMaterialList() != null) && !packagingMaterial.getPackMaterialList().isEmpty()) {
			extractPackMaterialList(addPackMaterialListsElement(packagingElt, packagingMaterial), packagingMaterial, tare, context);
		} else if ((packagingMaterial.getPackagingMaterials() != null) && !packagingMaterial.getPackagingMaterials().isEmpty()) {
			extractPackagingMaterialRefs(addPackMaterialListsElement(packagingElt, packagingMaterial), packagingMaterial, tare);
		}
	}

	/**
	 * Adds the element detailing the materials of a packaging line. It states whether the packaging is in contact
	 * with the product, through its sheet or one of its declared components, as the packaging formulation does.
	 *
	 * @param packagingElt the element of the packaging line
	 * @param packagingMaterial the packaging of the line
	 * @return the added element
	 */
	private Element addPackMaterialListsElement(Element packagingElt, PackagingMaterialData packagingMaterial) {
		Element packMaterialListsElt = packagingElt.addElement(TAG_PACK_MATERIAL_LISTS);
		boolean foodContact = Boolean.TRUE.equals(nodeService.getProperty(packagingMaterial.getNodeRef(), PLMModel.PROP_FOOD_CONTACT))
				|| PackagingComponentMaterials.anyInContactWithProduct(packagingMaterial.getPackagingComponentList());
		packMaterialListsElt.addAttribute(PLMModel.PROP_FOOD_CONTACT.getLocalName(), Boolean.toString(foodContact));
		return packMaterialListsElt;
	}

	/**
	 * <p>extractPackMaterialList.</p>
	 *
	 * @param packMaterialListsElt a {@link org.dom4j.Element} object
	 * @param packagingMaterial a {@link fr.becpg.repo.product.data.PackagingMaterialData} object
	 * @param tare the weight in grams of the packaging line
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 */
	private void extractPackMaterialList(Element packMaterialListsElt, PackagingMaterialData packagingMaterial, BigDecimal tare,
			DefaultExtractorContext context) {

		BigDecimal unitTare = unitTareInG(packagingMaterial);

		for (PackMaterialListDataItem dataItem : CompositePackMaterials.materialsOf(packagingMaterial.getPackMaterialList())) {
			if (dataItem.getPmlWeight() == null) {
				continue;
			}

			Element packMaterialElt = packMaterialListsElt.addElement(PackModel.PACK_MATERIAL_LIST_TYPE.getLocalName());
			loadDataListItemAttributes(dataItem, packMaterialElt, context);

			BigDecimal materialWeight = BigDecimal.valueOf(dataItem.getPmlWeight());
			BigDecimal weight = materialWeight.multiply(tare);

			if (unitTare.signum() != 0) {
				weight = weight.divide(unitTare, MathContext.DECIMAL64);
			}

			packMaterialElt.addAttribute(PackModel.PROP_PACK_MATERIAL_LIST_WEIGHT.getLocalName(), toString(weight));

			if ((dataItem.getPmlPerc() == null) && (unitTare.signum() != 0)) {
				packMaterialElt.addAttribute(PackModel.PROP_PACK_MATERIAL_LIST_PERC.getLocalName(),
						toString(materialWeight.multiply(ONE_HUNDRED).divide(unitTare, MathContext.DECIMAL64)));
			}
		}
	}

	/**
	 * <p>Splits the tare evenly when the packaging only references its materials through
	 * <code>pack:pmMaterialRefs</code>, without any packMaterialList.</p>
	 *
	 * @param packMaterialListsElt a {@link org.dom4j.Element} object
	 * @param packagingMaterial a {@link fr.becpg.repo.product.data.PackagingMaterialData} object
	 * @param tare the weight in grams of the packaging line
	 */
	private void extractPackagingMaterialRefs(Element packMaterialListsElt, PackagingMaterialData packagingMaterial, BigDecimal tare) {

		List<NodeRef> packagingMaterials = packagingMaterial.getPackagingMaterials();
		BigDecimal materialCount = BigDecimal.valueOf(packagingMaterials.size());
		BigDecimal tareByMaterial = tare.divide(materialCount, MathContext.DECIMAL64);
		BigDecimal percByMaterial = ONE_HUNDRED.divide(materialCount, MathContext.DECIMAL64);

		for (NodeRef packagingMaterialRef : packagingMaterials) {
			Element packMaterialElt = packMaterialListsElt.addElement(PackModel.PACK_MATERIAL_LIST_TYPE.getLocalName());
			packMaterialElt.addAttribute(PackModel.ASSOC_PACK_MATERIAL_LIST_MATERIAL.getLocalName(),
					attributeExtractorService.extractPropName(nodeService.getType(packagingMaterialRef), packagingMaterialRef));
			packMaterialElt.addAttribute(PackModel.PROP_PACK_MATERIAL_LIST_WEIGHT.getLocalName(), toString(tareByMaterial));
			packMaterialElt.addAttribute(PackModel.PROP_PACK_MATERIAL_LIST_PERC.getLocalName(), toString(percByMaterial));
		}
	}

	/**
	 * <p>unitTareInG.</p>
	 *
	 * @param packagingMaterial a {@link fr.becpg.repo.product.data.PackagingMaterialData} object
	 * @return the tare of a single packaging unit in grams, zero when it is unknown
	 */
	private BigDecimal unitTareInG(PackagingMaterialData packagingMaterial) {
		BigDecimal unitTare = FormulationHelper.getTareInKg(packagingMaterial);
		return unitTare != null ? unitTare.multiply(KG_TO_G) : BigDecimal.ZERO;
	}

	/**
	 * <p>loadProcessListItem.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param currentLevelQuantities a {@link fr.becpg.repo.product.data.CurrentLevelQuantities} object
	 * @param dataItem a {@link fr.becpg.repo.product.data.productList.ProcessListDataItem} object
	 * @param processListElt a {@link org.dom4j.Element} object
	 * @param level a int
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 */
	private void loadProcessListItem(NodeRef entityNodeRef, CurrentLevelQuantities currentLevelQuantities, ProcessListDataItem dataItem,
			Element processListElt, int level, DefaultExtractorContext context) {

		if (level > 20) {
			addInfiniteLoopError(currentLevelQuantities, context);
			return;
		}

		Element partElt = processListElt.addElement(MPMModel.TYPE_PROCESSLIST.getLocalName());
		loadProductData(entityNodeRef, dataItem.getComponent(), partElt, context, CostType.Process);
		loadDataListItemAttributesOverComponent(dataItem, partElt, context);

		partElt.addAttribute(ATTR_PROCESS_QTY_FOR_PRODUCT, Double.toString(currentLevelQuantities.getQtyForProduct()));
		partElt.addAttribute(ATTR_QTY_FOR_COST, Double.toString(currentLevelQuantities.getQtyForCost()));
		extractVariants(((AbstractEffectiveVariantListDataItem) dataItem).getVariants(), partElt);
		partElt.addAttribute(BeCPGModel.PROP_DEPTH_LEVEL.getLocalName(), Integer.toString(level));

		if (currentLevelQuantities.getComponentProductData() != null) {

			loadResourceParams((ResourceProductData) currentLevelQuantities.getComponentProductData(), partElt, context);

			if (currentLevelQuantities.getComponentProductData().hasProcessListEl(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {
				for (ProcessListDataItem subDataItem : currentLevelQuantities.getComponentProductData()
						.getProcessList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {
					loadProcessListItem(entityNodeRef,
							new CurrentLevelQuantities(nodeService, alfrescoRepository, subDataItem, currentLevelQuantities), subDataItem,
							processListElt, level + 1, context);
				}
			}
		}

	}

	/**
	 * <p>loadPackagingKit.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param currentLevelQuantities a {@link fr.becpg.repo.product.data.CurrentLevelQuantities} object
	 * @param dataItem a {@link fr.becpg.repo.product.data.productList.PackagingListDataItem} object
	 * @param packagingListElt a {@link org.dom4j.Element} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 * @param level a int
	 * @param dropPackagingOfComponents a boolean
	 * @param isPackagingOfComponent a boolean
	 */
	private void loadPackagingKit(NodeRef entityNodeRef, CurrentLevelQuantities currentLevelQuantities, PackagingListDataItem dataItem,
			Element packagingListElt, DefaultExtractorContext context, int level, boolean dropPackagingOfComponents, boolean isPackagingOfComponent) {
		loadPackaging(entityNodeRef, currentLevelQuantities, dataItem, packagingListElt, context, level, dropPackagingOfComponents,
				isPackagingOfComponent);
		ProductData packagingKitData = (ProductData) alfrescoRepository.findOne(dataItem.getProduct());
		if (packagingKitData.hasPackagingListEl()) {
			for (PackagingListDataItem p : packagingKitData.getPackagingList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {
				if ((dataItem.getVariants() != null) && !dataItem.getVariants().isEmpty()) {
					p.setVariants(dataItem.getVariants());
				}
				loadPackagingItem(entityNodeRef, new CurrentLevelQuantities(alfrescoRepository, p, currentLevelQuantities), p, packagingListElt,
						context, level + 1, dropPackagingOfComponents, isPackagingOfComponent);
			}
		}
	}

	/**
	 * <p>toString.</p>
	 *
	 * @param value a {@link java.lang.Integer} object
	 * @return a {@link java.lang.String} object
	 */
	private String toString(Integer value) {
		return value == null ? VALUE_NULL : Integer.toString(value);
	}

	/**
	 * <p>toString.</p>
	 *
	 * @param value a {@link java.lang.Double} object
	 * @return a {@link java.lang.String} object
	 */
	private String toString(Double value) {

		return value == null ? VALUE_NULL : Double.toString(value);
	}

	/**
	 * <p>toString.</p>
	 *
	 * @param value a {@link java.math.BigDecimal} object
	 * @return a {@link java.lang.String} object
	 */
	private String toString(BigDecimal value) {

		return value == null ? VALUE_NULL : toString(value.doubleValue());
	}

	/**
	 * <p>loadVariants.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object.
	 * @param entityElt a {@link org.dom4j.Element} object.
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 */
	protected NodeRef loadVariants(ProductData productData, Element entityElt) {
		NodeRef defaultVariantNodeRef = null;

		Element variantsElt = entityElt.addElement(BeCPGModel.ASSOC_VARIANTS.getLocalName());
		if ((productData.getVariants() != null) && !productData.getVariants().isEmpty()) {
			for (VariantData variant : productData.getVariants()) {
				if (Boolean.TRUE.equals(variant.getIsDefaultVariant())) {
					defaultVariantNodeRef = variant.getNodeRef();
				}

				Element variantElt = variantsElt.addElement(BeCPGModel.TYPE_VARIANT.getLocalName());
				variantElt.addAttribute(ContentModel.PROP_NAME.getLocalName(), variant.getName());
				variantElt.addAttribute(BeCPGModel.PROP_VARIANT_COLUMN.getLocalName(), variant.getVariantColumn());
				variantElt.addAttribute(BeCPGModel.PROP_IS_DEFAULT_VARIANT.getLocalName(), Boolean.toString(variant.getIsDefaultVariant()));
			}
		} else {
			Element variantElt = variantsElt.addElement(BeCPGModel.TYPE_VARIANT.getLocalName());
			variantElt.addAttribute(ContentModel.PROP_NAME.getLocalName(), "");
			variantElt.addAttribute(BeCPGModel.PROP_VARIANT_COLUMN.getLocalName(), "");
			variantElt.addAttribute(BeCPGModel.PROP_IS_DEFAULT_VARIANT.getLocalName(), Boolean.TRUE.toString());
		}
		return defaultVariantNodeRef;
	}

	/**
	 * <p>extractVariants.</p>
	 *
	 * @param variantNodeRefs a {@link java.util.List} object.
	 * @param dataItemElt a {@link org.dom4j.Element} object.
	 */
	protected void extractVariants(List<NodeRef> variantNodeRefs, Element dataItemElt) {

		if ((variantNodeRefs != null) && !variantNodeRefs.isEmpty()) {
			Boolean isDefault = null;
			StringBuilder variantNames = new StringBuilder();
			for (NodeRef variantNodeRef : variantNodeRefs) {
				if (nodeService.exists(variantNodeRef)) {
					if (isDefault != null) {
						variantNames.append(",");
					}

					variantNames.append(((String) nodeService.getProperty(variantNodeRef, ContentModel.PROP_NAME)));

					if ((isDefault == null) || !Boolean.TRUE.equals(isDefault)) {
						isDefault = (Boolean) nodeService.getProperty(variantNodeRef, BeCPGModel.PROP_IS_DEFAULT_VARIANT);
					}

					if (isDefault == null) {
						isDefault = false;
					}
				}

			}
			dataItemElt.addAttribute(BeCPGModel.PROP_IS_DEFAULT_VARIANT.getLocalName(),
					isDefault != null ? isDefault.toString() : Boolean.FALSE.toString());
			dataItemElt.addAttribute(BeCPGModel.PROP_VARIANTIDS.getLocalName(), variantNames.toString());
		} else {
			dataItemElt.addAttribute(BeCPGModel.PROP_VARIANTIDS.getLocalName(), "");
			dataItemElt.addAttribute(BeCPGModel.PROP_IS_DEFAULT_VARIANT.getLocalName(), Boolean.TRUE.toString());
		}
	}

	/**
	 * <p>loadDynamicCharactList.</p>
	 *
	 * @param dynamicCharactList a {@link java.util.List} object.
	 * @param dataListElt a {@link org.dom4j.Element} object.
	 */
	protected void loadDynamicCharactList(List<DynamicCharactListItem> dynamicCharactList, Element dataListElt) {

		Element dynCharactListElt = dataListElt.addElement(PLMModel.TYPE_DYNAMICCHARACTLIST.getLocalName() + "s");
		for (DynamicCharactListItem dc : dynamicCharactList) {
			Element dynamicCharact = dynCharactListElt.addElement(PLMModel.TYPE_DYNAMICCHARACTLIST.getLocalName());
			dynamicCharact.addAttribute(PLMModel.PROP_DYNAMICCHARACT_TITLE.getLocalName(), dc.getTitle());
			String cmTitle = (dc.getMlTitle() != null) ? MLTextHelper.getClosestValue(dc.getMlTitle(), I18NUtil.getContentLocale()) : null;
			dynamicCharact.addAttribute(ContentModel.PROP_TITLE.getLocalName(), cmTitle != null ? cmTitle : dc.getTitle());
			Object ret = null;
			if (dc.getValue() != null) {
				ret = JsonFormulaHelper.cleanCompareJSON(dc.getValue().toString());
			}
			dynamicCharact.addAttribute(PLMModel.PROP_DYNAMICCHARACT_VALUE.getLocalName(), ret == null ? VALUE_NULL : ret.toString());
		}
	}

	/**
	 * <p>loadReqCtrlList.</p>
	 *
	 * @param context a DefaultExtractorContext object.
	 * @param reqCtrlList a {@link java.util.List} object.
	 * @param dataListElt a {@link org.dom4j.Element} object.
	 */
	protected void loadReqCtrlList(DefaultExtractorContext context, List<RequirementListDataItem> reqCtrlList, Element dataListElt) {

		Element reqCtrlListsElt = dataListElt.addElement(PLMModel.TYPE_REQCTRLLIST.getLocalName() + "s");
		for (RequirementListDataItem r : reqCtrlList) {

			Element reqCtrlListElt = reqCtrlListsElt.addElement(PLMModel.TYPE_REQCTRLLIST.getLocalName());

			List<QName> hiddenFields = new ArrayList<>();
			hiddenFields.add(ContentModel.PROP_NAME);

			if (!RequirementDataType.Specification.equals(r.getReqDataType())) {
				hiddenFields.add(PLMModel.PROP_RCL_SOURCES_V2);
			}

			loadDataListItemAttributes(r, reqCtrlListElt, context, hiddenFields);

		}
	}

	/**
	 * <p>loadProductData.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 * @param partProductNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 * @param dataListItemElt a {@link org.dom4j.Element} object.
	 * @param context a DefaultExtractorContext object.
	 * @param costType a {@link fr.becpg.repo.product.data.constraints.CostType} object.
	 */
	protected void loadProductData(NodeRef entityNodeRef, NodeRef partProductNodeRef, Element dataListItemElt, DefaultExtractorContext context,
			CostType costType) {
		if (partProductNodeRef != null) {
			String cacheKey = "prodData_" + partProductNodeRef.toString() + "_" + (costType != null ? costType.name() : "null");
			Element cached = context != null ? context.getCachedProductData(cacheKey) : null;
			if (cached != null) {
				for (Object attr : cached.attributes()) {
					org.dom4j.Attribute a = (org.dom4j.Attribute) attr;
					dataListItemElt.addAttribute(a.getQName(), a.getValue());
				}
				for (Object child : cached.elements()) {
					org.dom4j.Element c = (org.dom4j.Element) child;
					dataListItemElt.add((org.dom4j.Element) c.clone());
				}
				return;
			}

			Element tempElt = org.dom4j.DocumentHelper.createElement(dataListItemElt.getQName());
			context.doInDataListContext(() -> {
				loadNodeAttributes(partProductNodeRef, tempElt, false, context);
			});
			extractCost(entityNodeRef, partProductNodeRef, tempElt, costType, context);

			tempElt.addAttribute(ATTR_ITEM_TYPE, entityDictionaryService.toPrefixString(nodeService.getType(partProductNodeRef)));
			tempElt.addAttribute(ATTR_ASPECTS, extractAspects(partProductNodeRef));

			for (Object attr : tempElt.attributes()) {
				org.dom4j.Attribute a = (org.dom4j.Attribute) attr;
				dataListItemElt.addAttribute(a.getQName(), a.getValue());
			}
			for (Object child : tempElt.elements()) {
				org.dom4j.Element c = (org.dom4j.Element) child;
				dataListItemElt.add((org.dom4j.Element) c.clone());
			}

			if (context != null) {
				context.cacheProductData(cacheKey, tempElt);
			}
		}
	}

	/**
	 * Loads the attributes of a data list item into an element already holding the ones of its
	 * component, the item taking precedence over the component for the properties both define.
	 *
	 * @param dataListItem the data list item
	 * @param nodeElt the element holding the component properties
	 * @param context the extractor context
	 */
	private void loadDataListItemAttributesOverComponent(BeCPGDataObject dataListItem, Element nodeElt, DefaultExtractorContext context) {
		List<Element> componentElements = new ArrayList<>(nodeElt.elements());
		loadDataListItemAttributes(dataListItem, nodeElt, context);
		ComponentElementOverride.removeOverriddenComponentElements(nodeElt, componentElements);
	}

	/** Constant <code>SHOULD_EXTRACT_COST_CACHE_KEY="shouldExtractCost"</code> */
	private static final String SHOULD_EXTRACT_COST_CACHE_KEY = "shouldExtractCost";

	/**
	 * <p>shouldExtractCost.</p>
	 *
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 * @return a boolean
	 */
	private boolean shouldExtractCost(DefaultExtractorContext context) {
		if (context.getCache().containsKey(SHOULD_EXTRACT_COST_CACHE_KEY)) {
			return Boolean.TRUE.equals(context.getCache().get(SHOULD_EXTRACT_COST_CACHE_KEY));
		}
		Boolean shouldExtractCost = !BeCPGQueryBuilder.createQuery().ofType(PLMModel.TYPE_COST)
				.andPropEquals(PLMModel.PROP_COSTTYPE, CostType.Composition.toString()).inDB().list().isEmpty();
		context.getCache().put(SHOULD_EXTRACT_COST_CACHE_KEY, shouldExtractCost);

		return shouldExtractCost;
	}

	/**
	 * <p>extractCost.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param partProductNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param dataListItemElt a {@link org.dom4j.Element} object
	 * @param type a {@link fr.becpg.repo.product.data.constraints.CostType} object
	 * @param context a {@link fr.becpg.repo.report.entity.impl.DefaultExtractorContext} object
	 */
	private void extractCost(NodeRef entityNodeRef, NodeRef partProductNodeRef, Element dataListItemElt, CostType type,
			DefaultExtractorContext context) {

		if (alfrescoRepository.findOne(entityNodeRef) instanceof ProductData) {
			ProductData formulatedProduct = (ProductData) alfrescoRepository.findOne(entityNodeRef);
			ProductData partProduct = (ProductData) alfrescoRepository.findOne(partProductNodeRef);

			String productCurrency = (String) nodeService.getProperty(entityNodeRef, PLMModel.PROP_PRICE_CURRENCY);
			ComponentCostSums costSums = new ComponentCostSums();

			for (CostListDataItem c : partProduct.getCostList()) {
				if (isVariableCostInCurrency(c, productCurrency)) {
					Double currentValue = c.getValue() != null ? CostCalculatingHelper.extractValue(formulatedProduct, partProduct, c) : null;
					costSums.add(c, currentValue, isOfType(c, type) && !isOfType(c.getParent(), type));
				}
			}

			for (Map.Entry<String, Double> attribute : costSums.attributes(shouldExtractCost(context)).entrySet()) {
				dataListItemElt.addAttribute(attribute.getKey(), Double.toString(attribute.getValue()));
			}
		}

	}

	/**
	 * Writes on the line of each local semi-finished product the costs of the lines it holds, losses
	 * included, since it has no cost list of its own (#38241).
	 *
	 * @param lineElements the extracted composition lines of the product with their element, in list order
	 */
	private void costLocalSemiFinishedLines(List<Map.Entry<CompoListDataItem, Element>> lineElements) {
		Map<String, Element> elementsById = new HashMap<>();
		for (Map.Entry<CompoListDataItem, Element> lineElement : lineElements) {
			elementsById.put(lineElement.getKey().getNodeRef().toString(), lineElement.getValue());
		}
		List<LocalSemiFinishedLineCosts.Line> lines = new ArrayList<>(lineElements.size());
		for (Map.Entry<CompoListDataItem, Element> lineElement : lineElements) {
			lines.add(toCostLine(lineElement.getKey(), lineElement.getValue(), elementsById.keySet()));
		}
		for (Map.Entry<String, Map<String, Double>> parentCosts : LocalSemiFinishedLineCosts.costsOfParentLines(lines).entrySet()) {
			Element parentElt = elementsById.get(parentCosts.getKey());
			for (Map.Entry<String, Double> cost : parentCosts.getValue().entrySet()) {
				parentElt.addAttribute(cost.getKey(), Double.toString(cost.getValue()));
			}
		}
	}

	/**
	 * Reads back the quantity for cost and the costs written on an extracted composition line.
	 *
	 * @param dataItem the composition line
	 * @param lineElt its element on the cost sheet
	 * @param extractedLineIds the node references of the lines extracted on the cost sheet
	 * @return the line, attached to its parent only when the parent is extracted too
	 */
	private LocalSemiFinishedLineCosts.Line toCostLine(CompoListDataItem dataItem, Element lineElt, Set<String> extractedLineIds) {
		CompoListDataItem parent = dataItem.getParent();
		String parentId = (parent != null) && (parent.getNodeRef() != null) && extractedLineIds.contains(parent.getNodeRef().toString())
				? parent.getNodeRef().toString()
				: null;
		Map<String, Double> costs = new HashMap<>();
		for (ComponentCostSums.CostColumn column : ComponentCostSums.CostColumn.values()) {
			costs.put(column.attribute(), parseDouble(lineElt.attributeValue(column.attribute())));
		}
		return new LocalSemiFinishedLineCosts.Line(dataItem.getNodeRef().toString(), parentId,
				parseDouble(lineElt.attributeValue(ATTR_QTY_FOR_COST)), costs);
	}

	/**
	 * @param value an attribute value of the cost sheet, may be {@code null} or blank
	 * @return the number it holds, 0 when it holds none
	 */
	private static double parseDouble(String value) {
		return (value == null) || value.isBlank() ? 0d : Double.parseDouble(value);
	}

	/**
	 * A cost of the line type whose parent is of the same type is already counted in its parent.
	 */
	private boolean isOfType(CostListDataItem cost, CostType type) {
		return (cost != null) && type.toString().equals(nodeService.getProperty(cost.getCost(), PLMModel.PROP_COSTTYPE));
	}

	private boolean isVariableCostInCurrency(CostListDataItem cost, String productCurrency) {
		Boolean isFixed = (Boolean) nodeService.getProperty(cost.getCost(), PLMModel.PROP_COSTFIXED);
		String costCurrency = (String) nodeService.getProperty(cost.getCost(), PLMModel.PROP_COSTCURRENCY);
		return !Boolean.TRUE.equals(isFixed) && ((productCurrency == null) || (costCurrency == null) || productCurrency.equals(costCurrency));
	}

	/** {@inheritDoc} */
	@Override
	protected boolean isMultiLinesAttribute(QName attribute, DefaultExtractorContext context) {
		if (attribute != null) {
			if (attribute.equals(PLMModel.PROP_INSTRUCTION) || attribute.equals(PLMModel.PROP_PRODUCT_COMMENTS)
					|| attribute.equals(ContentModel.PROP_DESCRIPTION)) {
				return true;
			}

			if ((multilineProperties() != null)
					&& context.prefsContains("multilineProperties", multilineProperties(), attribute.toPrefixString(namespaceService))) {
				return true;
			}

		}
		return false;
	}

	/** {@inheritDoc} */
	@Override
	protected QName getPropNameOfType(QName type) {
		if ((type != null) && type.equals(PLMModel.TYPE_CERTIFICATION)) {
			return ContentModel.PROP_TITLE;
		} else if (entityDictionaryService.isSubClass(type, PLMModel.TYPE_PRODUCT)) {
			return ContentModel.PROP_NAME;
		}
		return null;

	}

	/** {@inheritDoc} */
	@Override
	public EntityReportExtractorPriority getMatchPriority(QName type) {
		return entityDictionaryService.isSubClass(type, PLMModel.TYPE_PRODUCT) ? EntityReportExtractorPriority.NORMAL
				: EntityReportExtractorPriority.NONE;
	}
}
