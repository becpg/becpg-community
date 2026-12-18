/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo;

/**
 * beCPG constants for repository
 *
 * @author querephi
 * @version $Id: $Id
 */
public class PlmRepoConsts {

	/*-- Path query --*/

	/** Constant <code>PATH_ING_TYPES="ingTypeItem"</code> */
	public static final String PATH_ING_TYPES = "ingTypeItem";
	/** Constant <code>PATH_TRADEMARK_TYPES="TrademarkTypes"</code> */
	public static final String PATH_TRADEMARK_TYPES = "TrademarkTypes";
	/** Constant <code>PATH_NUT_GROUPS="NutGroups"</code> */
	public static final String PATH_NUT_GROUPS = "NutGroups";
	/** Constant <code>PATH_NUT_TYPES="NutTypes"</code> */
	public static final String PATH_NUT_TYPES = "NutTypes";
	/** Constant <code>PATH_NUT_FACTS_METHODS="NutFactsMethods"</code> */
	public static final String PATH_NUT_FACTS_METHODS = "NutFactsMethods";

	/**
	 * Report kind marking a nutrient of a product as a supplemental ingredient, which is what the
	 * Canadian supplemented food facts table declares in a block of its own.
	 *
	 * <p>It is a report kind so that the marking is done in the nutrition list itself, in a column
	 * that already exists. No report template may ever be given this kind: a report kind carried by
	 * a line filters the other lines out of that report.</p>
	 */
	public static final String REPORT_KIND_SUPPLEMENTAL_INGREDIENT = "SupplementalIngredient";
	/** Constant <code>PATH_NUTS="Nuts"</code> */
	public static final String PATH_NUTS = "Nuts";
	/** Constant <code>PATH_INGS="Ings"</code> */
	public static final String PATH_INGS = "Ings";
	/** Constant <code>PATH_ORGANOS="Organos"</code> */
	public static final String PATH_ORGANOS = "Organos";
	/** Constant <code>PATH_ALLERGENS="Allergens"</code> */
	public static final String PATH_ALLERGENS = "Allergens";
	/** Constant <code>PATH_COSTS="Costs"</code> */
	public static final String PATH_COSTS = "Costs";

	/** Constant <code>PATH_LCA="LifeCycleAnalysis"</code> */
	public static final String PATH_LCA = "LifeCycleAnalysis";

	/** Constant <code>PATH_SCORES="Scores"</code> */
	public static final String PATH_SCORES = "Scores";
	/** Constant <code>PATH_SCORE_DEFINITIONS="ScoreDefinitions"</code> */
	public static final String PATH_SCORE_DEFINITIONS = "ScoreDefinitions";
	/** Constant <code>PATH_SCORE_THRESHOLDS="ScoreThresholds"</code> */
	public static final String PATH_SCORE_THRESHOLDS = "ScoreThresholds";
	/** Constant <code>PATH_SCORE_BADGES="ScoreBadges"</code> */
	public static final String PATH_SCORE_BADGES = "ScoreBadges";
	/** Constant <code>PATH_SCORE_DEF_COEFFS="ScoreCoefficients"</code> */
	public static final String PATH_SCORE_DEF_COEFFS = "ScoreCoefficients";

	/** Constant <code>PATH_ECOBALYSE_CROP_GROUPS="EcobalyseCropGroups"</code> */
	public static final String PATH_ECOBALYSE_CROP_GROUPS = "EcobalyseCropGroups";

	/** Constant <code>PATH_LCA_LIST_METHODS="LcaListMethods"</code> */
	public static final String PATH_LCA_LIST_METHODS = "LcaListMethods";

	/** Constant <code>PATH_PHYSICO_CHEM="PhysicoChems"</code> */
	public static final String PATH_PHYSICO_CHEM = "PhysicoChems";
	/** Constant <code>PATH_MICROBIO_CONTROL_STEPS="MicrobioControlSteps"</code> */
	public static final String PATH_MICROBIO_CONTROL_STEPS = "MicrobioControlSteps";
	/** Constant <code>PATH_MICROBIOS="Microbios"</code> */
	public static final String PATH_MICROBIOS = "Microbios";
	/** Constant <code>PATH_GEO_ORIGINS="GeoOrigins"</code> */
	public static final String PATH_GEO_ORIGINS = "GeoOrigins";
	/** Constant <code>PATH_BIO_ORIGINS="BioOrigins"</code> */
	public static final String PATH_BIO_ORIGINS = "BioOrigins";
	/** Constant <code>PATH_SUBSIDIARIES="Subsidiaries"</code> */
	public static final String PATH_SUBSIDIARIES = "Subsidiaries";
	/** Constant <code>PATH_TRADEMARKS="Trademarks"</code> */
	public static final String PATH_TRADEMARKS = "Trademarks";
	/** Constant <code>PATH_PLANTS="Plants"</code> */
	public static final String PATH_PLANTS = "Plants";
	/** Constant <code>PATH_CUSTOMSCODES="CustomsCodes"</code> */
	public static final String PATH_CUSTOMSCODES = "CustomsCodes";
	/** Constant <code>PATH_CERTIFICATIONS="Certifications"</code> */
	public static final String PATH_CERTIFICATIONS = "Certifications";
	/** Constant <code>PATH_PROCESSSTEPS="ProcessSteps"</code> */
	public static final String PATH_PROCESSSTEPS = "ProcessSteps";
	/** Constant <code>PATH_RESOURCEPARAMS="ResourceParams"</code> */
	public static final String PATH_RESOURCEPARAMS = "ResourceParams";
	/** Constant <code>PATH_LABELCLAIMS="LabelClaims"</code> */
	public static final String PATH_LABELCLAIMS = "LabelClaims";
	/** Constant <code>PATH_LABELCLAIMS_TYPES="LabelClaimTypes"</code> */
	public static final String PATH_LABELCLAIMS_TYPES = "LabelClaimTypes";
	/** Constant <code>PATH_STORAGE_CONDITIONS="StorageConditions"</code> */
	public static final String PATH_STORAGE_CONDITIONS = "StorageConditions";
	/** Constant <code>PATH_PRECAUTION_OF_USE="PrecautionOfUse"</code> */
	public static final String PATH_PRECAUTION_OF_USE = "PrecautionOfUse";
	/** Constant <code>PATH_LABELING_TEMPLATES="LabelingTemplates"</code> */
	public static final String PATH_LABELING_TEMPLATES = "LabelingTemplates";
	/** Constant <code>PATH_LABELING_POSITIONS="LabelingPositions"</code> */
	public static final String PATH_LABELING_POSITIONS = "LabelingPositions";
	/** Constant <code>PATH_LABELING_TYPES="LabelingTypes"</code> */
	public static final String PATH_LABELING_TYPES = "LabelingTypes";

	/** Constant <code>PATH_MICROBIO_UNITS="MicrobioUnits"</code> */
	public static final String PATH_MICROBIO_UNITS = "MicrobioUnits";
	/** Constant <code>PATH_PHYSICO_UNITS="PhysicoUnits"</code> */
	public static final String PATH_PHYSICO_UNITS = "PhysicoUnits";
	/** Constant <code>PATH_PHYSICO_TYPES="PhysicoTypes"</code> */
	public static final String PATH_PHYSICO_TYPES = "PhysicoTypes";

	/** Constant <code>PATH_PM_MATERIALS="pmMaterials"</code> */
	public static final String PATH_PM_MATERIALS = "pmMaterials";
	/** Constant <code>PATH_PM_PRINT_TYPES="pmPrintTypes"</code> */
	public static final String PATH_PM_PRINT_TYPES = "pmPrintTypes";
	/** Constant <code>PATH_PM_PRINT_VANISHS="pmPrintVarnishs"</code> */
	public static final String PATH_PM_PRINT_VANISHS = "pmPrintVarnishs";
	/** Constant <code>PATH_PACKAGING_COMPONENTS="PackagingComponents"</code> */
	public static final String PATH_PACKAGING_COMPONENTS = "PackagingComponents";
	/** Constant <code>PATH_PACKAGING_PROCESSES="PackagingProcesses"</code> */
	public static final String PATH_PACKAGING_PROCESSES = "PackagingProcesses";
	/** Constant <code>PATH_GS1_HIERARCHY="gs1_Hierarchy"</code> */
	public static final String PATH_GS1_HIERARCHY = "gs1_Hierarchy";

	/** Constant <code>PATH_SVHC_REASONS_FOR_INCLUSIONS="SvhcReasonsForInclusions"</code> */
	public static final String PATH_SVHC_REASONS_FOR_INCLUSIONS = "SvhcReasonsForInclusions";

	/** Constant <code>PATH_LABEL="Labels"</code> */
	public static final String PATH_LABEL = "Labels";
	/** Constant <code>PATH_LABEL_TYPES="LabelTypes"</code> */
	public static final String PATH_LABEL_TYPES = "LabelTypes";
	/** Constant <code>PATH_PRODUCT_TEMPLATES="ProductTemplates"</code> */
	public static final String PATH_PRODUCT_TEMPLATES = "ProductTemplates";
	/** Constant <code>PATH_QUALITY_TEMPLATES="QualityTemplates"</code> */
	public static final String PATH_QUALITY_TEMPLATES = "QualityTemplates";
	/** Constant <code>PATH_PRODUCTS="Products"</code> */
	public static final String PATH_PRODUCTS = "Products";
	/** Constant <code>PATH_IMPORT="Import"</code> */
	public static final String PATH_IMPORT = "Import";
	/** Constant <code>PATH_IMPORT_TO_TREAT="ImportToTreat"</code> */
	public static final String PATH_IMPORT_TO_TREAT = "ImportToTreat";
	/** Constant <code>PATH_IMPORT_TO_DO="ImportToDo"</code> */
	public static final String PATH_IMPORT_TO_DO = "ImportToDo";
	/** Constant <code>PATH_IMPORT_SUCCEEDED="ImportSucceeded"</code> */
	public static final String PATH_IMPORT_SUCCEEDED = "ImportSucceeded";
	/** Constant <code>PATH_IMPORT_FAILED="ImportFailed"</code> */
	public static final String PATH_IMPORT_FAILED = "ImportFailed";
	/** Constant <code>PATH_IMPORT_LOG="ImportLog"</code> */
	public static final String PATH_IMPORT_LOG = "ImportLog";
	/** Constant <code>PATH_IMPORT_USER="ImportUser"</code> */
	public static final String PATH_IMPORT_USER = "ImportUser";
	/** Constant <code>PATH_IMPORT_SAMPLES="ImportSamples"</code> */
	public static final String PATH_IMPORT_SAMPLES = "ImportSamples";
	/** Constant <code>PATH_MAPPING="Mapping"</code> */
	public static final String PATH_MAPPING = "Mapping";
	/** Constant <code>PATH_NUTRIENTPROFILES="NutrientProfiles"</code> */
	/** Constant <code>PATH_RESOURCE_PARAM_TYPES="ResourceParamTypes"</code> */
	public static final String PATH_RESOURCE_PARAM_TYPES = "ResourceParamTypes";
	//Quality
	/** Constant <code>PATH_QUALITY="Quality"</code> */
	public static final String PATH_QUALITY = "Quality";
	/** Constant <code>PATH_REGULATIONS="Regulations"</code> */
	public static final String PATH_REGULATIONS = "Regulations";
	/** Constant <code>PATH_PRODUCT_MICROBIO_CRITERIA="ProductMicrobioCriteria"</code> */
	public static final String PATH_PRODUCT_MICROBIO_CRITERIA = "ProductMicrobioCriteria";
	/** Constant <code>PATH_QUALITY_SPECIFICATIONS="QualitySpecifications"</code> */
	public static final String PATH_QUALITY_SPECIFICATIONS = "QualitySpecifications";
	/** Constant <code>PATH_PRODUCT_SPECIFICATIONS="ProductSpecifications"</code> */
	public static final String PATH_PRODUCT_SPECIFICATIONS = "ProductSpecifications";
	/** Constant <code>PATH_CONTROL_PLANS="ControlPlans"</code> */
	public static final String PATH_CONTROL_PLANS = "ControlPlans";
	/** Constant <code>PATH_CONTROL_POINTS="ControlPoints"</code> */
	public static final String PATH_CONTROL_POINTS = "ControlPoints";
	/** Constant <code>PATH_QUALITY_CONTROLS="QualityControls"</code> */
	public static final String PATH_QUALITY_CONTROLS = "QualityControls";
	/** Constant <code>PATH_NC="NonConformities"</code> */
	public static final String PATH_NC = "NonConformities";

	//Quality Lists
	/** Constant <code>PATH_QUALITY_LISTS="QualityLists"</code> */
	public static final String PATH_QUALITY_LISTS = "QualityLists";
	/** Constant <code>PATH_CLAIM_ORIGIN_HIERARCHY="claimOrigin_Hierarchy"</code> */
	public static final String PATH_CLAIM_ORIGIN_HIERARCHY = "claimOrigin_Hierarchy";
	/** Constant <code>PATH_CLAIM_SOURCES="ClaimSources"</code> */
	public static final String PATH_CLAIM_SOURCES = "ClaimSources";
	/** Constant <code>PATH_CLAIM_TRACKING_VALUES="ClaimTrackingValues"</code> */
	public static final String PATH_CLAIM_TRACKING_VALUES = "ClaimTrackingValues";
	/** Constant <code>PATH_CLAIM_TYPES="ClaimTypes"</code> */
	public static final String PATH_CLAIM_TYPES = "ClaimTypes";
	/** Constant <code>PATH_CLAIM_RESPONSES_STATES="ClaimResponseStates"</code> */
	public static final String PATH_CLAIM_RESPONSES_STATES = "ClaimResponseStates";
	/** Constant <code>PATH_CONTROL_STEPS="ControlSteps"</code> */
	public static final String PATH_CONTROL_STEPS = "ControlSteps";
	/** Constant <code>PATH_CONTROL_METHODS="ControlMethods"</code> */
	public static final String PATH_CONTROL_METHODS = "ControlMethods";
	/** Constant <code>PATH_CONTROL_CHARACTS="ControlCharacts"</code> */
	public static final String PATH_CONTROL_CHARACTS = "ControlCharacts";
	/** Constant <code>PATH_CONTROL_UNITS="ControlUnits"</code> */
	public static final String PATH_CONTROL_UNITS = "ControlUnits";
	/** Constant <code>PATH_CLAIM_DISTRIBUTION_NETWORKS="ClaimDistributionNetworks"</code> */
	public static final String PATH_CLAIM_DISTRIBUTION_NETWORKS = "ClaimDistributionNetworks";
	/** Constant <code>PATH_CONTROL_TEMPERATURES="clTemperatures"</code> */
	public static final String PATH_CONTROL_TEMPERATURES = "clTemperatures";

	/** Constant <code>PATH_CONTROL_TYPES="ControlTypes"</code> */
	public static final String PATH_CONTROL_TYPES = "ControlTypes";

	// GHS
	/** Constant <code>PATH_SECURITY_LISTS="SecurityLists"</code> */
	public static final String PATH_SECURITY_LISTS = "SecurityLists";

	/** Constant <code>PATH_PERSONAL_PROTECTIONS="PersonalProtections"</code> */
	public static final String PATH_PERSONAL_PROTECTIONS = "PersonalProtections";
	/** Constant <code>PATH_PICTOGRAMS="Pictograms"</code> */
	public static final String PATH_PICTOGRAMS = "Pictograms";
	/** Constant <code>PATH_HAZARD_STATEMENTS="HazardStatements"</code> */
	public static final String PATH_HAZARD_STATEMENTS = "HazardStatements";
	/** Constant <code>PATH_PRECAUTIONARY_STATEMENTS="PrecautionaryStatements"</code> */
	public static final String PATH_PRECAUTIONARY_STATEMENTS = "PrecautionaryStatements";
	/** Constant <code>PATH_HAZARD_CATEGORIES="HazardCategories"</code> */
	public static final String PATH_HAZARD_CATEGORIES = "HazardCategories";
	/** Constant <code>PATH_HAZARD_CATEGORIES="OnuCodes"</code> */
	public static final String PATH_ONU_CODES = "OnuCodes";
	/** Constant <code>PATH_HAZARD_CATEGORIES="ClassCodes"</code> */
	public static final String PATH_CLASS_CODES = "ClassCodes";
	/** Constant <code>PATH_HAZARD_CATEGORIES="PackagingGroupCodes"</code> */
	public static final String PATH_PACKAGING_GROUP_CODES = "PackagingGroupCodes";

	/** Constant <code>PATH_COMPANIES="Companies"</code> */
	public static final String PATH_COMPANIES = "Companies";
	/** Constant <code>PATH_SUPPLIERS="Suppliers"</code> */
	public static final String PATH_SUPPLIERS = "Suppliers";
	/** Constant <code>PATH_CLIENTS="Clients"</code> */
	public static final String PATH_CLIENTS = "Clients";

	/** Constant <code>PATH_CONTACTS="Contacts"</code> */
	public static final String PATH_CONTACTS = "Contacts";

	/** Constant <code>PATH_REGULATORY_USAGES="RegulatoryUsages"</code> */
	public static final String PATH_REGULATORY_USAGES = "RegulatoryUsages";
	
	/** Constant <code>PATH_TOXICITIES="Toxicities"</code> */
	public static final String PATH_TOXICITIES = "Toxicities";
	
	/** Constant <code>PATH_TOX_ING="ToxIng"</code> */
	public static final String PATH_TOX_ING = "ToxIng";
	
	/** Constant <code>PATH_DOCUMENT_TYPE="DocumentTypes"</code> */
	public static final String PATH_DOCUMENT_TYPE = "DocumentTypes";

	/** Constant <code>PATH_CONTACT_TYPES="ContactTypes"</code> */
	public static final String PATH_CONTACT_TYPES = "ContactTypes";

	/** Constant <code>PATH_PRODUCT_REPORTTEMPLATES="ProductReportTemplates"</code> */
	public static final String PATH_PRODUCT_REPORTTEMPLATES = "ProductReportTemplates";
	/** Constant <code>PATH_QUALITY_REPORTTEMPLATES="QualityReportTemplates"</code> */
	public static final String PATH_QUALITY_REPORTTEMPLATES = "QualityReportTemplates";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_PRODUCTS="ExportProducts"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_PRODUCTS = "ExportProducts";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_DOCUMENTS="ExportDocuments"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_DOCUMENTS = "ExportDocuments";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_RAWMATERIAL_INGLIST="ExportRawMaterialIngList"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_INGLIST = "ExportIngList";

	/** Constant <code>PATH_SIMPLIFIED_COMPARISON_REPORT="SimplifiedComparisonReport"</code> */
	public static final String PATH_SIMPLIFIED_COMPARISON_REPORT = "SimplifiedComparisonReport";

	/** Constant <code>PATH_MULTILEVEL_COMPARISON_REPORT="MultiLevelComparisonReport"</code> */
	public static final String PATH_MULTILEVEL_COMPARISON_REPORT = "MultiLevelComparisonReport";

	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_LABELCLAIMLIST="ExportLabelClaimList"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_LABELCLAIMLIST = "ExportLabelClaimList";

	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_PHYSICOCHEMICALLIST="ExportPhysicoChemicalList"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_PHYSICOCHEMICALLIST = "ExportPhysicoChemicalList";

	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_COMPOSITIONPACKAGING="ExportCompositionPackaging"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_COMPOSITIONPACKAGING = "ExportCompositionPackaging";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_PACKAGING_COMPONENTS="ExportPackagingComponents"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_PACKAGING_COMPONENTS = "ExportPackagingComponents";
	
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_SCORELIST="ExportScoreList"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_SCORELIST = "ExportScoreList";

	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_INGLABELING="ExportIngLabeling"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_LABELLING = "ExportLabelling";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_NON_CONFORMITIES="ExportNCSynthesis"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_NON_CONFORMITIES = "ExportNCSynthesis";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_SUPPLIERS_CONTACTS="ExportSuppliersContacts"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_SUPPLIERS_CONTACTS = "ExportSuppliersContacts";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_QUALITY_CONTROLS="ExportSuppliersContacts"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_QUALITY_CONTROLS = "ExportQualityControls";
	/** Constant <code>PATH_REPORTS_ECO="ECOReports"</code> */
	public static final String PATH_REPORTS_ECO = "ECOReports";
	
	public static final String PATH_PRODUCT_SPEC_REPORT = "ProductSpecReport";
	public static final String PATH_PIF_REPORT = "PIFReport";
	/** Constant <code>PATH_PPWR_DECLARATION_REPORT="PPWRDeclarationReport"</code> */
	public static final String PATH_PPWR_DECLARATION_REPORT = "PPWRDeclarationReport";
	public static final String PATH_PRODUCT_REPORT_COMPO_QUALI_QUANTI_FOR_PIF = "productreportcompoqualiquantiforpiftemplate";

	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_CITEO="ExportCiteo"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_CITEO = "ExportCiteo";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_CITEO_PRO="ExportCiteoPro"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_CITEO_PRO = "ExportCiteoPro";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_ALLERGENS="ExportAllergens"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_ALLERGENS = "ExportAllergens";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_LCA="ExportLCA"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_LCA = "ExportLCA";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_SVHC="ExportSVHC"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_SVHC = "ExportSVHC";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_SURVEY="ExportSurvey"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_SURVEY = "ExportSurvey";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_NUTRIENTS="ExportNutrients"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_NUTRIENTS = "ExportNutrients";
	
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_SPECALLERGENS="ExportSpecAllergens"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_SPECALLERGENS = "ExportSpecAllergens";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_SPECNUTRIENTS="ExportSpecNutrients"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_SPECNUTRIENTS = "ExportSpecNutrients";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_SPECPHYSICOCHEMICALLIST="ExportSpecPhysicoChemicalList"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_SPECPHYSICOCHEMICALLIST = "ExportSpecPhysicoChemicalList";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_SPECLABELCLAIMLIST="ExportSpecLabelClaimList"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_SPECLABELCLAIMLIST = "ExportSpecLabelClaimList";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_FORBIDDENING="ExportForbiddenIng"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_FORBIDDENING = "ExportForbiddenIng";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_LABELINGRULELIST="ExportLabelingRuleList"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_LABELINGRULELIST = "ExportLabelingRuleList";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_SPECCOMPATIBILITYLIST="ExportSpecCompatibilityList"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_SPECCOMPATIBILITYLIST = "ExportSpecCompatibilityList";
	
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_CLIENTSURVEY="ExportClientSurvey"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_CLIENTSURVEY = "ExportClientSurvey";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_CLIENTSCORELIST="ExportClientScoreList"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_CLIENTSCORELIST = "ExportClientScoreList";
	
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_SUPPLIERSURVEY="ExportSupplierSurvey"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_SUPPLIERSURVEY = "ExportSupplierSurvey";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_SUPPLIERSCORELIST="ExportSupplierScoreList"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_SUPPLIERSCORELIST = "ExportSupplierScoreList";
	
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_PROJECTSURVEY="ExportProjectSurvey"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_PROJECTSURVEY = "ExportProjectSurvey";
	/** Constant <code>PATH_REPORTS_EXPORT_SEARCH_PROJECTSCORELIST="ExportProjectScoreList"</code> */
	public static final String PATH_REPORTS_EXPORT_SEARCH_PROJECTSCORELIST= "ExportProjectScoreList";

	// ECO
	/** Constant <code>PATH_ECO="ECO"</code> */
	public static final String PATH_ECO = "ECO";

	/** Constant <code>PATH_PRODUCT_HIERARCHY="/app:company_home/cm:System/cm:ProductH"{trunked}</code> */
	public static final String PATH_PRODUCT_HIERARCHY = "/app:company_home/cm:System/cm:ProductHierarchy/bcpg:entityLists/";

	/** Constant <code>PATH_NUT_DATABASES="NutritionalDatabases"</code> */
	public static final String PATH_NUT_DATABASES = "NutritionalDatabases";
	/** Constant <code>PATH_CATALOGS="PropertyCatalogs"</code> */
	public static final String PATH_CATALOGS = "PropertyCatalogs";
	/** Constant <code>PATH_CONFIG="Config"</code> */
	public static final String PATH_CONFIG = "Config";
	/** Constant <code>PATH_WORKFLOW_SCRIPTS="WorkflowScripts"</code> */
	public static final String PATH_WORKFLOW_SCRIPTS = "WorkflowScripts";
	/** Constant <code>PATH_MEAT_TYPES="MeatTypes"</code> */
	public static final String PATH_MEAT_TYPES = "MeatTypes";

	/** Constant <code>PATH_LCA_UNITS="LCAUnits"</code> */
	public static final String PATH_LCA_UNITS = "LCAUnits";

	/** Constant <code>PATH_LCA_DATABASES="LCADatabases"</code> */
	public static final String PATH_LCA_DATABASES = "LCADatabases";


	
	/** Constant <code>PATH_CLP_DATABASES="CLPDatabases"</code> */
	public static final String PATH_CLP_DATABASES = "CLPDatabases";

	/** Constant <code>PATH_PAL_DATABASES="PALDatabases"</code> */
	public static final String PATH_PAL_DATABASES = "PALDatabases";

	//GS1
	/** Constant <code>PATH_GS1_PACKAGING_TYPE_CODES="PackagingTypeCodes"</code> */
	@Deprecated
	public static final String PATH_GS1_PACKAGING_TYPE_CODES = "PackagingTypeCodes";
	/** Constant <code>PATH_GS1_PALLET_TYPE_CODES="PalletTypeCodes"</code> */
	@Deprecated
	public static final String PATH_GS1_PALLET_TYPE_CODES = "PalletTypeCodes";
	/** Constant <code>PATH_GS1_PLATFORM_TERM_AND_CONDITIONS_CODES="PlatformTermsAndConditionsCodes"</code> */
	@Deprecated
	public static final String PATH_GS1_PLATFORM_TERM_AND_CONDITIONS_CODES = "PlatformTermsAndConditionsCodes";
	/** Constant <code>PATH_GS1_SORTING_BONUS_CRITERIA="SortingBonusCriteria"</code> */
	public static final String PATH_GS1_SORTING_BONUS_CRITERIA = "SortingBonusCriteria";

	/** Constant <code>PATH_GS1_SORTING_MALUS_CRITERIA="SortingMalusCriteria"</code> */
	public static final String PATH_GS1_SORTING_MALUS_CRITERIA = "SortingMalusCriteria";
	/** Constant <code>PATH_GS1_TARGET_MARKETS="SortingBonusCriteria"</code> */
	public static final String PATH_GS1_TARGET_MARKETS = "TargetMarkets";
	/** Constant <code>PATH_GS1_TARGET_MARKETS="PATH_GS1_DUTY_FEE_TAXES"</code> */
	public static final String PATH_GS1_DUTY_FEE_TAXES = "DutyFeeTaxes";

	/** Constant <code>PATH_GS1_DATA_CARRIER_TYPE_CODES="DataCarrierTypeCode"</code> */
	@Deprecated
	public static final String PATH_GS1_DATA_CARRIER_TYPE_CODES = "DataCarrierTypeCode";
	/** Constant <code>PATH_GS1_TRADE_ITEM_UNIT_DESCRIPTOR_CODES="TradeItemUnitDescriptorCode"</code> */
	@Deprecated
	public static final String PATH_GS1_TRADE_ITEM_UNIT_DESCRIPTOR_CODES = "TradeItemUnitDescriptorCode";
	/** Constant <code>PATH_GS1_PACKAGING_TERMS_AND_CONDITIONS_CODES="PackagingTermsAndConditionsCode"</code> */
	@Deprecated
	public static final String PATH_GS1_PACKAGING_TERMS_AND_CONDITIONS_CODES = "PackagingTermsAndConditionsCode";
	/** Constant <code>PATH_GS1_PACKAGING_RECYCLING_SCHEME_CODES="PackagingRecyclingSchemeCode"</code> */
	@Deprecated
	public static final String PATH_GS1_PACKAGING_RECYCLING_SCHEME_CODES = "PackagingRecyclingSchemeCode";
	/** Constant <code>PATH_GS1_TRADE_ITEM_TRADE_CHANNELS="TradeItemTradeChannel"</code> */
	@Deprecated
	public static final String PATH_GS1_TRADE_ITEM_TRADE_CHANNELS = "TradeItemTradeChannel";
	/** Constant <code>PATH_GS1_SELLING_UNITS="SellingUnitOfMeasure"</code> */
	public static final String PATH_GS1_SELLING_UNITS = "SellingUnitOfMeasure";
	/** Constant <code>PATH_GS1_HANDLING_INSTRUCTIONS="HandlingInstructions"</code> */
	@Deprecated
	public static final String PATH_GS1_HANDLING_INSTRUCTIONS = "HandlingInstructions";
	/** Constant <code>PATH_GS1_PREPARATION_TYPE="PreparationType"</code> */
	@Deprecated
	public static final String PATH_GS1_PREPARATION_TYPE = "PreparationType";
	/** Constant <code>PATH_GS1_SPECIES_FOR_FISHERY="SpeciesForFishery"</code> */
	public static final String PATH_GS1_SPECIES_FOR_FISHERY = "SpeciesForFishery";
	/** Constant <code>PATH_GS1_CATCH_METHID_CODES="CatchMethodCodes"</code> */
	@Deprecated
	public static final String PATH_GS1_CATCH_METHID_CODES = "CatchMethodCodes";
	/** Constant <code>PATH_GS1_CATCH_AREA_CODES="CatchAreaCodes"</code> */
	@Deprecated
	public static final String PATH_GS1_CATCH_AREA_CODES = "CatchAreaCodes";
	/** Constant <code>PATH_GS1_DUTY_FEE_TAX_AGENCY_CODES="DutyFeeTaxAgencyCodes"</code> */
	public static final String PATH_GS1_DUTY_FEE_TAX_AGENCY_CODES = "DutyFeeTaxAgencyCodes";
	/** Constant <code>PATH_GS1_DUTY_FEE_TAX_AGENCY_CODES="DutyFeeTaxTypeCodes"</code> */
	public static final String PATH_GS1_DUTY_FEE_TAX_TYPE_CODES = "DutyFeeTaxTypeCodes";
	/** Constant <code>PATH_GS1_DUTY_FEE_TAX_AGENCY_CODES="DutyFeeTaxCategoryCodes"</code> */
	public static final String PATH_GS1_DUTY_FEE_TAX_CATEGORY_CODES = "DutyFeeTaxCategoryCodes";
	/** Constant <code>PATH_PUBCHANNELS="PubChannels"</code> */
	public static final String PATH_PUBCHANNELS = "PubChannels";
	/** Constant <code>PATH_ACTIVITY_LIST="activityList"</code> */
	public static final String PATH_ACTIVITY_LIST = "activityList";
	/** Constant <code>PATH_MICROBIO_TYPES="MicrobioTypes"</code> */
	public static final String PATH_MICROBIO_TYPES = "MicrobioTypes";
	/** Constant <code>PATH_GS1_ALCOHOL_BEVERAGE_CONTAINERS="AlcoholBeverageContainers"</code> */
	public static final String PATH_GS1_ALCOHOL_BEVERAGE_CONTAINERS = "AlcoholBeverageContainers";
	/** Constant <code>PATH_LABORATORIES="Laboratories"</code> */
	public static final String PATH_LABORATORIES = "Laboratories";
	
	/** Constant <code>PATH_SURVEY_QUESTIONS="SurveyQuestions"</code> */
	public static final String PATH_SURVEY_QUESTIONS = "SurveyQuestions";
	
	/** Constant <code>PATH_DOCUMENT_CATEGORIES="DocumentCategories"</code> */
	public static final String PATH_DOCUMENT_CATEGORIES = "DocumentCategories";
	

}
