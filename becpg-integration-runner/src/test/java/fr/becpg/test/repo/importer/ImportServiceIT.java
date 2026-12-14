/*
 *
 */
package fr.becpg.test.repo.importer;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.content.MimetypeMap;
import org.alfresco.repo.node.integrity.IntegrityException;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.repo.security.permissions.AccessDeniedException;
import org.alfresco.service.cmr.repository.AssociationRef;
import org.alfresco.service.cmr.repository.ChildAssociationRef;
import org.alfresco.service.cmr.repository.ContentWriter;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.search.SearchService;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.Assert;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ClassPathResource;
import org.springframework.extensions.surf.util.I18NUtil;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.DataListModel;
import fr.becpg.model.PLMModel;
import fr.becpg.model.SystemState;
import fr.becpg.repo.PlmRepoConsts;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.batch.BatchInfo;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.ExcelHelper;
import fr.becpg.repo.helper.TranslateHelper;
import fr.becpg.repo.hierarchy.HierarchyHelper;
import fr.becpg.repo.hierarchy.HierarchyService;
import fr.becpg.repo.importer.ImportService;
import fr.becpg.repo.importer.ImporterException;
import fr.becpg.repo.importer.impl.ImportHelper;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.constraints.LabelingRuleType;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.CostListDataItem;
import fr.becpg.repo.product.data.productList.IngLabelingListDataItem;
import fr.becpg.repo.product.data.productList.LabelingRuleListDataItem;
import fr.becpg.repo.product.data.productList.NutListDataItem;
import fr.becpg.repo.score.ScoreEngine;
import fr.becpg.repo.score.ScoreScale;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.survey.SurveyModel;
import fr.becpg.test.BeCPGTestHelper;
import fr.becpg.test.PLMBaseTestCase;

/**
 * The Class ImportServiceTest.
 *
 * @author querephi
 */
public class ImportServiceIT extends PLMBaseTestCase {

	private static final String ING_LABELING_LIST_TYPE = "bcpg:ingLabelingList";
	private static final String FINISHED_PRODUCT_TYPE = "bcpg:finishedProduct";
	private static final String ENTITY_LIST_ITEM_IMPORT = "EntityListItem";
	private static final String KEY_PARAM = "@Key";
	private static final String GROUP_NAME_KEY_PARAM = "@Assoc(key=\"cm:name\")";
	private static final String CODE_COLUMN = "bcpg:code";
	private static final String ILL_GRP_COLUMN = "bcpg:illGrp";
	private static final String ILL_MANUAL_VALUE_COLUMN = "bcpg:illManualValue";
	private static final String REWORKED_LABEL = "Reworked label 38616";
	private static final String MODEL_GROUP = "Model group 38616";
	private static final String OWN_GROUP = "Own group 38616";
	private static final String SHARED_GROUP = "Shared group 38616";
	private static final String FOREIGN_GROUP = "Foreign group 38616";
	private static final String PATH_TEMP = "Temp";
	private static final String PATH_PRODUCTS = "Products";
	private static final String PATH_SITE_FOLDER = "./st:sites/cm:folder";
	private static final String BATCH_COSTS_FOLDER = "ImportBatchCosts";
	private static final String PATH_BATCH_COSTS = "/" + PATH_TEMP + "/" + BATCH_COSTS_FOLDER;
	private static final String READ_ONLY_COSTS_FOLDER = "ImportReadOnlyCosts";
	private static final String PATH_READ_ONLY_COSTS = "/" + PATH_TEMP + "/" + READ_ONLY_COSTS_FOLDER;
	private static final String IMPORT_FILES_FOLDER = "ImportFiles";
	private static final String IMPORT_USER = "importBatchUser";
	private static final String XLSX_PROBE_FILE_NAME = "probe.xlsx";
	private static final long MIMETYPE_POLL_INTERVAL_MS = 500;
	private static final long MIMETYPE_TIMEOUT_MS = 120_000;
	private static final String PATH_IMPORT_MAPPING = "/app:company_home/cm:System/cm:Exchange/cm:Import/cm:Mapping";
	private static final String TEST_MAPPING = "TestMapping";
	private static final String COST_TYPE = "bcpg:cost";
	private static final String CHARACT_NAME_COLUMN = "bcpg:charactName";
	private static final String COST_CURRENCY_COLUMN = "bcpg:costCurrency";
	private static final String VALID_CURRENCY = "€";
	private static final String INVALID_CURRENCY = "XXX";
	private static final String KEY_ANNOTATION = "@Key";
	private static final String KEY_LIST_NAME = "KeyCostList ";
	private static final String SURVEY_QUESTION_TYPE = "survey:surveyQuestion";
	private static final String NAME_COLUMN = "cm:name";
	private static final String SURVEY_QUESTION_LABEL_COLUMN = "survey:questionLabel";
	private static final String SORT_COLUMN = "bcpg:sort";
	private static final String SORTED_QUESTIONS_LIST_NAME = "SortedQuestionList";
	private static final int FIRST_IMPORTED_SORT = 98361;
	private static final int SECOND_IMPORTED_SORT = 98362;
	/** The import header takes rows 0 to 4, the import is processed by batches of 10 rows. */
	private static final int FIRST_BATCH_FIRST_VALUES_ROW = 5;
	private static final int SECOND_BATCH_FIRST_ROW = 10;
	private static final int THIRD_BATCH_FIRST_ROW = 20;

	private static final String DEFAULT_MAPPING = "Default";
	private static final String LCAS_FOLDER = "ImportLcas";
	private static final String SCORE_COEFFICIENTS_FOLDER = "ImportScoreCoefficients";
	private static final String PATH_SCORE_COEFFICIENTS = "/" + PATH_TEMP + "/" + SCORE_COEFFICIENTS_FOLDER;
	private static final String SCORE_COEFFICIENT_TYPE = "bcpg:scoreDefCoeffList";
	private static final String[] SCORE_COEFFICIENT_COLUMNS = { ImportHelper.PFX_COLUMS, "cm:name", "bcpg:sdclScoreDef", "bcpg:sdclLca",
			"bcpg:sdclNormalization", "bcpg:sdclPonderation" };
	private static final String[] SCORE_COEFFICIENT_COLUMNS_PARAMS = { ImportHelper.PFX_COLUMNS_PARAMS, "@Key", "@Assoc(key=\"cm:name\")",
			"@Assoc(key=\"bcpg:lcaCode\")", "", "" };
	private static final String SCORE_DEFINITION_NAME = "Import score definition 35654";
	private static final String SCORE_DEFINITION_VERSION = "1";
	private static final String CLIMATE_CHANGE_CODE = "IMPORT_35654_CLIMATE_CHANGE";
	private static final String CLIMATE_CHANGE_RAW_MATERIAL_CODE = "IMPORT_35654_CLIMATE_CHANGE_RAW_MATERIAL";
	private static final String DUPLICATED_CODE = "IMPORT_35654_DUPLICATED";
	private static final String CLIMATE_CHANGE_COEFFICIENT = "Import coefficient climate change";
	private static final String RAW_MATERIAL_COEFFICIENT = "Import coefficient raw material";
	private static final String DUPLICATED_COEFFICIENT = "Import coefficient duplicated code";
	private static final String UNKNOWN_CODE = "IMPORT_35654_UNKNOWN";
	private static final String UNKNOWN_CODE_COEFFICIENT = "Import coefficient unknown code";
	private static final String COEFFICIENT_VALUE = "1";
	/** The score coefficient header takes rows 0 to 5. */
	private static final int SCORE_COEFFICIENT_FIRST_VALUES_ROW = 6;

	private static final Log logger = LogFactory.getLog(ImportServiceIT.class);

	@Autowired
	private ImportService importService;

	@Autowired
	@Qualifier("mlAwareNodeService")
	private NodeService mlNodeServiceImpl;

	@Autowired
	private SearchService searchService;

	@Autowired
	private NamespaceService namespaceService;

	@Autowired
	private HierarchyService hierarchyService;

	@Autowired
	private AssociationService associationService;

	/*
	 * (non-Javadoc)
	 *
	 * @see fr.becpg.test.RepoBaseTestCase#setUp()
	 */
	@Override
	public void setUp() throws Exception {
		super.setUp();

		cleanTempFolder();
	}

	private void cleanTempFolder() {

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

			NodeRef folderNodeRef = nodeService.getChildByName(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS, PATH_TEMP);
			if (folderNodeRef != null) {
				fileFolderService.delete(folderNodeRef);
			}
			return null;
		}, false, true);
	}

	/**
	 * Test import text.
	 *
	 * @throws IOException
	 *             Signals that an I/O exception has occurred.
	 * @throws ImporterException
	 *             the be cpg exception
	 * @throws InterruptedException
	 */
	@Test
	public void testImportText() throws IOException, ImporterException, InterruptedException {

		BatchInfo batchInfo = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

			/*-- Create file to import --*/
			logger.debug("create file to import");
			Map<QName, Serializable> properties = new HashMap<>();
			properties.put(ContentModel.PROP_NAME, "import.xlsx");

			NodeRef nodeRef = nodeService.getChildByName(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS,
					(String) properties.get(ContentModel.PROP_NAME));
			if (nodeRef != null) {
				nodeService.deleteNode(nodeRef);
			}
			nodeRef = nodeService.createNode(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS,
					QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, (String) properties.get(ContentModel.PROP_NAME)),
					ContentModel.TYPE_CONTENT, properties).getChildRef();

			ContentWriter writer = contentService.getWriter(nodeRef, ContentModel.PROP_CONTENT, true);
			logger.debug("Load import.xlsx");
			InputStream in = (new ClassPathResource("beCPG/import/Import.xlsx")).getInputStream();

			logger.debug("import.xlsx loaded");
			writer.putContent(in);

			logger.debug("Start import");

			try {
				return importService.importText(nodeRef, true, false, null);

			} catch (Exception e) {
				e.printStackTrace();
			}

			return null;

		}, false, true);

		waitForBatchEnd(batchInfo);

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

			/*-- Check MLText property --*/
			logger.debug("Check MLText properties");
			NodeRef systemFolder = repoService.getFolderByPath(repositoryHelper.getCompanyHome(), RepoConsts.PATH_SYSTEM);
			assertNotNull("system folder should exist", systemFolder);
			NodeRef ingsFolder = entitySystemService.getSystemEntityDataList(systemFolder, RepoConsts.PATH_CHARACTS, PlmRepoConsts.PATH_INGS);
			assertNotNull("ings folder should exist", ingsFolder);

			// Abricot
			NodeRef ingNodeRef = nodeService.getChildByName(ingsFolder, ContentModel.ASSOC_CONTAINS, "Abricot");
			assertNotNull("abricot ing should exist", ingNodeRef);
			MLText mlText = (MLText) mlNodeServiceImpl.getProperty(ingNodeRef, BeCPGModel.PROP_LEGAL_NAME);
			assertNotNull("MLText exist", mlText);
			assertEquals("MLText exist has 2 Locales", 3, mlText.getLocales().size());
			assertEquals("Check default value", "Abricot french", mlText.getValue(I18NUtil.getContentLocaleLang()));
			assertEquals("Check english value", "Abricot english", mlText.getValue(Locale.ENGLISH));
			assertEquals("Check english value", "Abricot english US", mlText.getValue(Locale.US));

			// Acerola
			ingNodeRef = nodeService.getChildByName(ingsFolder, ContentModel.ASSOC_CONTAINS, "Acerola");
			assertNotNull("Acerola ing should exist", ingNodeRef);
			mlText = (MLText) mlNodeServiceImpl.getProperty(ingNodeRef, BeCPGModel.PROP_LEGAL_NAME);
			assertNotNull("MLText exist", mlText);
			assertEquals("MLText exist has 3 Locales", 3, mlText.getLocales().size());
			assertEquals("Check default value", "Acerola french", mlText.getValue(I18NUtil.getContentLocaleLang()));
			assertEquals("Check english value", "Acerola english", mlText.getValue(Locale.ENGLISH));
			assertEquals("Check english value", "Acerola english US", mlText.getValue(Locale.US));

			// Abricot1
			ingNodeRef = nodeService.getChildByName(ingsFolder, ContentModel.ASSOC_CONTAINS, "Abricot1");
			assertNotNull("Abricot1 ing should exist", ingNodeRef);
			mlText = (MLText) mlNodeServiceImpl.getProperty(ingNodeRef, BeCPGModel.PROP_LEGAL_NAME);
			assertNotNull("MLText exist", mlText);
			assertEquals("MLText exist has 3 Locales", 3, mlText.getLocales().size());
			assertEquals("Check default value", "Abricot1 french", mlText.getValue(I18NUtil.getContentLocaleLang()));
			assertEquals("Check english value", "Abricot1 english", mlText.getValue(Locale.ENGLISH));
			assertEquals("Check english value", "Abricot1 english US", mlText.getValue(Locale.US));

			// Acerola1
			ingNodeRef = nodeService.getChildByName(ingsFolder, ContentModel.ASSOC_CONTAINS, "Acerola1");
			assertNotNull("Acerola1 ing should exist", ingNodeRef);
			mlText = (MLText) mlNodeServiceImpl.getProperty(ingNodeRef, BeCPGModel.PROP_LEGAL_NAME);
			assertNotNull("MLText exist", mlText);
			assertEquals("MLText exist has 3 Locales", 3, mlText.getLocales().size());
			assertEquals("Check default value", "Acerola1 french", mlText.getValue(I18NUtil.getContentLocaleLang()));
			assertEquals("Check english value", "Acerola1 english", mlText.getValue(Locale.ENGLISH));
			assertEquals("Check english value", "Acerola1 english US", mlText.getValue(Locale.US));

			return null;

		}, false, true);
	}

	/**
	 * Test import products.
	 *
	 * @throws Exception
	 * @throws ParseException
	 */
	@Test
	public void testImportProducts() throws Exception {

		/*
		 * Delete temp, products folder Add mapping file
		 */
		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

			NodeRef tempNodeRef = nodeService.getChildByName(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS, PATH_TEMP);
			if (tempNodeRef != null) {
				logger.debug("delete temp folder");
				fileFolderService.delete(tempNodeRef);
			}

			// remove companies
			NodeRef companiesFolder = repoService.getFolderByPath(repositoryHelper.getCompanyHome(), PlmRepoConsts.PATH_COMPANIES);

			if (companiesFolder != null) {
				logger.debug("delete companies folder");
				nodeService.deleteNode(companiesFolder);
			}

			// remove site folder
			List<NodeRef> siteFoldernode = searchService.selectNodes(repositoryHelper.getCompanyHome(), PATH_SITE_FOLDER, null, namespaceService,
					false);

			if ((siteFoldernode != null) && (siteFoldernode.size() > 0)) {
				logger.debug("delete site folder");
				nodeService.deleteNode(siteFoldernode.get(0));
			}

			return null;

		}, false, true);

		/*
		 * Create file
		 */

		BatchInfo batchInfo = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

			logger.debug("create file to import");
			Map<QName, Serializable> properties = new HashMap<>();
			properties.put(ContentModel.PROP_NAME, "Import-Products.csv");

			NodeRef nodeRef = nodeService.getChildByName(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS,
					(String) properties.get(ContentModel.PROP_NAME));
			if (nodeRef != null) {
				nodeService.deleteNode(nodeRef);
			}
			nodeRef = nodeService.createNode(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS,
					QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, (String) properties.get(ContentModel.PROP_NAME)),
					ContentModel.TYPE_CONTENT, properties).getChildRef();

			ContentWriter writer = contentService.getWriter(nodeRef, ContentModel.PROP_CONTENT, true);
			logger.debug("Load import.csv");
			InputStream in = (new ClassPathResource("beCPG/import/Import-Products.csv")).getInputStream();
			logger.debug("import.csv loaded");
			writer.putContent(in);

			logger.debug("Start import");

			return importService.importText(nodeRef, true, false, null);

		}, false, true);

		waitForBatchEnd(batchInfo);

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

			/*
			 * check imported values
			 */
			NodeRef tempNodeRef = nodeService.getChildByName(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS, PATH_TEMP);
			assertNotNull("Temp folder should exist", tempNodeRef);
			NodeRef importFolderNodeRef = nodeService.getChildByName(tempNodeRef, ContentModel.ASSOC_CONTAINS, PATH_PRODUCTS);
			assertNotNull("import folder should exist", importFolderNodeRef);
			assertEquals(5, fileFolderService.list(importFolderNodeRef).size());

			/*
			 * check products in repo
			 */

			String productName = "Saumon surgelé 80x20x4";
			NodeRef product1NodeRef = nodeService.getChildByName(importFolderNodeRef, ContentModel.ASSOC_CONTAINS, productName);
			// productFolder => look for product

			assertNotNull("product 1 should exist", product1NodeRef);

			ProductData productData = (ProductData) alfrescoRepository.findOne(product1NodeRef);

			logger.debug("Props: " + nodeService.getProperties(product1NodeRef));

			// check Props : Saumon surgelé 80x20x4 saumon sugelé Sea food Fish
			// ToValidate Thu Mar 17 17:44:13 CET 2011 admin Mon Mar 21 22:44:26
			// CET
			// 2011 admin 0.0 0.0 0.0 0.0 0.0 0.0
			// /home/querephi/Documents/beCPG/projets/demo/jeu de
			// données/Sushi/sushi saumon/produit.jpg
			assertEquals("Saumon surgelé 80x20x4", productData.getName());
			assertEquals(SystemState.ToValidate, productData.getState());
			assertEquals("saumon sugelé", productData.getLegalName().getDefaultValue());
			assertEquals("Sea food", HierarchyHelper.getHierachyName(productData.getHierarchy1(), nodeService));
			assertEquals("Fish", HierarchyHelper.getHierachyName(productData.getHierarchy2(), nodeService));

			/*-- check associations --*/
			List<AssociationRef> supplierAssocRefs = nodeService.getTargetAssocs(product1NodeRef, PLMModel.ASSOC_SUPPLIERS);
			assertEquals("check product has 2 suppliers defined", 2, supplierAssocRefs.size());
			String supplier1Code = (String) nodeService.getProperty(supplierAssocRefs.get(0).getTargetRef(), BeCPGModel.PROP_ERP_CODE);
			String supplier2Code = (String) nodeService.getProperty(supplierAssocRefs.get(1).getTargetRef(), BeCPGModel.PROP_ERP_CODE);
			assertTrue("check supplier name", (supplier1Code.equals("1000012") && supplier2Code.equals("1000013"))
					|| (supplier2Code.equals("1000012") && supplier1Code.equals("1000013")));
			// does space between association values work ?

			/*
			 * Check Saumon
			 */
			productName = "Saumon 80x20x3";
			NodeRef product2NodeRef = nodeService.getChildByName(importFolderNodeRef, ContentModel.ASSOC_CONTAINS, productName);
			// productFolder => look for product

			assertNotNull("product 2 should exist", product2NodeRef);
			supplierAssocRefs = nodeService.getTargetAssocs(product2NodeRef, PLMModel.ASSOC_SUPPLIERS);
			assertEquals("check product has 2 suppliers defined", 2, supplierAssocRefs.size());
			supplier1Code = (String) nodeService.getProperty(supplierAssocRefs.get(0).getTargetRef(), BeCPGModel.PROP_ERP_CODE);
			supplier2Code = (String) nodeService.getProperty(supplierAssocRefs.get(1).getTargetRef(), BeCPGModel.PROP_ERP_CODE);
			assertTrue("check supplier name", (supplier1Code.equals("1000012") && supplier2Code.equals("1000014"))
					|| (supplier2Code.equals("1000012") && supplier1Code.equals("1000014")));

			/*-- check productLists --*/
			assertEquals("costs should exist", 2, productData.getCostList().size());
			assertEquals("nuts should exist", 3, productData.getNutList().size());
			String[] costNames = { "Coût MP", "Coût Emb" };
			double[] costValues = { 1.0d, 3.1d };
			String[] nutNames = { "Protéines", "Lipides", "Glucides" };
			double[] nutValues = { 2.5d, 3.6d, 5.6d };

			// check costs
			int costChecked = 0;
			int z_idx = 0;
			for (CostListDataItem c : productData.getCostList()) {
				String costName = (String) nodeService.getProperty(c.getCost(), BeCPGModel.PROP_CHARACT_NAME);

				for (String s : costNames) {
					if (s.equals(costName)) {
						assertEquals("Check cost value", costValues[z_idx], nodeService.getProperty(c.getNodeRef(), PLMModel.PROP_COSTLIST_VALUE));
						costChecked++;
						break;
					}
				}
				z_idx++;
			}
			assertEquals("2 costs have been checked", 2, costChecked);

			// check nuts
			int nutChecked = 0;
			z_idx = 0;
			for (NutListDataItem n : productData.getNutList()) {
				String nutName = (String) nodeService.getProperty(n.getNut(), BeCPGModel.PROP_CHARACT_NAME);

				for (String s : nutNames) {
					if (s.equals(nutName)) {
						assertEquals("Check nut value", nutValues[z_idx], nodeService.getProperty(n.getNodeRef(), PLMModel.PROP_NUTLIST_VALUE));
						nutChecked++;
						break;
					}
				}
				z_idx++;
			}
			assertEquals("3 nuts have been checked", 3, nutChecked);

			// check that file Images/produit.jpg has been imported and check
			// title
			NodeRef imagesNodeRef = nodeService.getChildByName(product2NodeRef, ContentModel.ASSOC_CONTAINS, "Images");
			assertNotNull("check Images exits", imagesNodeRef);

			NodeRef imgNodeRef = nodeService.getChildByName(imagesNodeRef, ContentModel.ASSOC_CONTAINS, "produit.jpg");
			assertNotNull("check produit.jpg exits", imgNodeRef);
			assertEquals("Check title on image", "sushi saumon", nodeService.getProperty(imgNodeRef, ContentModel.PROP_TITLE));

			/*
			 * check trim is done by CSVReader
			 */

			NodeRef product4NodeRef = nodeService.getChildByName(importFolderNodeRef, ContentModel.ASSOC_CONTAINS, "Thon 80x20x8");
			assertNotNull("product 4 should exist", product4NodeRef);

			/*
			 * check productTpl
			 */

			NodeRef productTplNodeRef = nodeService.getChildByName(importFolderNodeRef, ContentModel.ASSOC_CONTAINS, "productTpl");
			assertNotNull("productTpl should exist", productTplNodeRef);

			ProductData productTplData = (ProductData) alfrescoRepository.findOne(product1NodeRef);

			/*-- check productLists of productTpl --*/
			assertEquals("costs should exist", 2, productData.getCostList().size());
			assertEquals("nuts should exist", 3, productData.getNutList().size());

			// check costs
			costChecked = 0;
			z_idx = 0;
			for (CostListDataItem c : productTplData.getCostList()) {
				String costName = (String) nodeService.getProperty(c.getCost(), BeCPGModel.PROP_CHARACT_NAME);

				for (String s : costNames) {
					if (s.equals(costName)) {
						assertEquals("Check cost value", costValues[z_idx], nodeService.getProperty(c.getNodeRef(), PLMModel.PROP_COSTLIST_VALUE));
						costChecked++;
						break;
					}
				}
				z_idx++;
			}
			assertEquals("2 costs have been checked", 2, costChecked);

			// check nuts
			nutChecked = 0;
			z_idx = 0;
			for (NutListDataItem n : productTplData.getNutList()) {
				String nutName = (String) nodeService.getProperty(n.getNut(), BeCPGModel.PROP_CHARACT_NAME);

				for (String s : nutNames) {
					if (s.equals(nutName)) {
						assertEquals("Check nut value", nutValues[z_idx], nodeService.getProperty(n.getNodeRef(), PLMModel.PROP_NUTLIST_VALUE));
						nutChecked++;
						break;
					}
				}
				z_idx++;
			}

			assertEquals("3 nuts have been checked", 3, nutChecked);

			/*
			 * check products import in site, it is not classified
			 */

			List<NodeRef> siteFoldernode = BeCPGQueryBuilder.createQuery().selectNodesByPath(repositoryHelper.getCompanyHome(), PATH_SITE_FOLDER);
			assertEquals("classif folder should exist", 1, siteFoldernode.size());
			NodeRef siteFolderNodeRef = siteFoldernode.get(0);
			assertEquals("1 product should exist", 1, fileFolderService.list(siteFolderNodeRef).size());

			productName = "Saumon surgelé 80x20x4";
			product1NodeRef = nodeService.getChildByName(importFolderNodeRef, ContentModel.ASSOC_CONTAINS, productName);

			assertNotNull("product 1 should exist", product1NodeRef);

			return null;

		}, false, true);
	}

	@Test
	public void testCatchIntegrityException() throws IOException, ImporterException {

		Exception exception = null;

		/**
		 * Test the catch of integrity exception during import
		 */
		try {
			BatchInfo batchInfo = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

				/*-- Clean costs --*/
				NodeRef systemFolder = nodeService.getChildByName(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS,
						TranslateHelper.getTranslatedPath(RepoConsts.PATH_SYSTEM));
				NodeRef costsFolder = nodeService.getChildByName(systemFolder, ContentModel.ASSOC_CONTAINS,
						TranslateHelper.getTranslatedPath(PlmRepoConsts.PATH_COSTS));

				if (costsFolder != null) {
					nodeService.deleteNode(costsFolder);
				}

				/*-- Create file to import --*/
				logger.debug("create file to import");
				Map<QName, Serializable> properties = new HashMap<>();
				properties.put(ContentModel.PROP_NAME, "Import-with-IntegrityException.csv");

				NodeRef nodeRef = nodeService.getChildByName(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS,
						(String) properties.get(ContentModel.PROP_NAME));
				if (nodeRef != null) {
					nodeService.deleteNode(nodeRef);
				}
				nodeRef = nodeService.createNode(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS,
						QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, (String) properties.get(ContentModel.PROP_NAME)),
						ContentModel.TYPE_CONTENT, properties).getChildRef();

				ContentWriter writer = contentService.getWriter(nodeRef, ContentModel.PROP_CONTENT, true);
				InputStream in = (new ClassPathResource("beCPG/import/Import-with-IntegrityException.csv")).getInputStream();
				writer.putContent(in);

				logger.debug("Start import");

				importService.importText(nodeRef, true, false, null);

				return null;

			}, false, true);

			waitForBatchEnd(batchInfo);

			transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

				/*-- Clean costs --*/
				NodeRef systemFolder = nodeService.getChildByName(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS,
						TranslateHelper.getTranslatedPath(RepoConsts.PATH_SYSTEM));
				NodeRef costsFolder = nodeService.getChildByName(systemFolder, ContentModel.ASSOC_CONTAINS,
						TranslateHelper.getTranslatedPath(PlmRepoConsts.PATH_COSTS));

				/*-- check nothing is imported --*/
				systemFolder = nodeService.getChildByName(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS,
						TranslateHelper.getTranslatedPath(RepoConsts.PATH_SYSTEM));
				costsFolder = nodeService.getChildByName(systemFolder, ContentModel.ASSOC_CONTAINS,
						TranslateHelper.getTranslatedPath(PlmRepoConsts.PATH_COSTS));
				assertNull("costs should not exist", costsFolder);
				return null;

			}, false, true);

		} catch (Exception e) {
			// logger.error("error as expected while importing file.", e);
			exception = e;
		}

		assertNotNull("Check exception was thrown", exception);
	}

	/**
	 * Test import product lists
	 *
	 * @throws IOException
	 *             Signals that an I/O exception has occurred.
	 * @throws ImporterException
	 *             the be cpg exception
	 * @throws InterruptedException
	 */
	@Test
	public void testImportProductLists() throws IOException, ImporterException, InterruptedException {

		BatchInfo batchInfo = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

			/*-- Delete temp, products folder --*/
			NodeRef tempNodeRef = nodeService.getChildByName(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS, PATH_TEMP);
			if (tempNodeRef != null) {
				fileFolderService.delete(tempNodeRef);
			}

			/*-- Create file to import --*/
			logger.debug("create file to import");
			Map<QName, Serializable> properties = new HashMap<>();
			properties.put(ContentModel.PROP_NAME, "Import-ProductLists.csv");

			NodeRef nodeRef = nodeService.getChildByName(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS,
					(String) properties.get(ContentModel.PROP_NAME));
			if (nodeRef != null) {
				nodeService.deleteNode(nodeRef);
			}
			nodeRef = nodeService.createNode(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS,
					QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, (String) properties.get(ContentModel.PROP_NAME)),
					ContentModel.TYPE_CONTENT, properties).getChildRef();

			ContentWriter writer = contentService.getWriter(nodeRef, ContentModel.PROP_CONTENT, true);
			logger.debug("Load import.csv");
			InputStream in = (new ClassPathResource("beCPG/import/Import-ProductLists.csv")).getInputStream();
			logger.debug("import.csv loaded");
			writer.putContent(in);

			logger.debug("Start import");

			return importService.importText(nodeRef, true, false, null);

		}, false, true);

		waitForBatchEnd(batchInfo);

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

			/*-- check imported values --*/
			NodeRef tempNodeRef = nodeService.getChildByName(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS, PATH_TEMP);
			assertNotNull("Temp folder should exist", tempNodeRef);
			NodeRef importFolderNodeRef = nodeService.getChildByName(tempNodeRef, ContentModel.ASSOC_CONTAINS, PATH_PRODUCTS);
			assertNotNull("import folder should exist", importFolderNodeRef);
			logger.info("###fileFolderService.listFiles(importFolderNodeRef).size()" + fileFolderService.listFiles(importFolderNodeRef).size());
			assertEquals(4, fileFolderService.list(importFolderNodeRef).size());

			/*
			 * check products
			 */

			NodeRef product1NodeRef = nodeService.getChildByName(importFolderNodeRef, ContentModel.ASSOC_CONTAINS, "Saumon surgelé 80x20x4");

			assertNotNull("product 1 should exist", product1NodeRef);
			ProductData productData = (ProductData) alfrescoRepository.findOne(product1NodeRef);

			/*-- check productLists --*/

			assertEquals("compoList should exist", 3, productData.getCompoListView().getCompoList().size());
			String[] rmNames = { "MP1", "MP2", "MP3" };
			double[] qtyValues = { 1.0d, 2.0d, 3.2d };
			String[] unitValues = { "g", "kg", "g" };

			// check MP
			int rmChecked = 0;
			int z_idx = 0;
			for (CompoListDataItem c : productData.getCompoListView().getCompoList()) {
				String rmName = (String) nodeService.getProperty(c.getProduct(), ContentModel.PROP_NAME);

				for (String s : rmNames) {
					if (s.equals(rmName)) {
						assertEquals("Check rm value", qtyValues[z_idx], nodeService.getProperty(c.getNodeRef(), PLMModel.PROP_COMPOLIST_QTY));
						assertEquals("Check rm unit", unitValues[z_idx], nodeService.getProperty(c.getNodeRef(), PLMModel.PROP_COMPOLIST_UNIT));
						rmChecked++;
						break;
					}
				}
				z_idx++;
			}
			assertEquals("3 rm have been checked", 3, rmChecked);

			return null;

		}, false, true);
	}

	/**
	 * Test import text.
	 *
	 * @throws IOException
	 *             Signals that an I/O exception has occurred.
	 * @throws ImporterException
	 *             the be cpg exception
	 * @throws InterruptedException
	 */
	@Test
	public void testImportHierarchies() throws IOException, ImporterException, InterruptedException {

		importHierarchies();

		// 2nd time to check they are updated and not recreated
		importHierarchies();
		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			// search by name
			List<NodeRef> ret = hierarchyService.getHierarchiesByPath(HIERARCHY_RAWMATERIAL_PATH, null, "USDA", false);
			assertEquals(1, ret.size());

			// search by code
			assertNotNull(hierarchyService.getHierarchyByPath(HIERARCHY_RAWMATERIAL_PATH, null,
					(String) nodeService.getProperty(ret.get(0), BeCPGModel.PROP_CODE)));

			NodeRef parentNodeRef = ret.get(0);

			// search by name
			ret = hierarchyService.getHierarchiesByPath(HIERARCHY_RAWMATERIAL_PATH, parentNodeRef, "Dairy and Egg Products", false);

			assertEquals(1, ret.size());

			// search by code
			assertNotNull(hierarchyService.getHierarchyByPath(HIERARCHY_RAWMATERIAL_PATH, parentNodeRef,
					(String) nodeService.getProperty(ret.get(0), BeCPGModel.PROP_CODE)));

			return null;

		}, false, true);
	}

	private void importHierarchiesFile(final int i) throws InterruptedException {
		BatchInfo batchInfo = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

			/*-- Create file to import --*/
			logger.debug("create file to import");
			Map<QName, Serializable> properties = new HashMap<>();
			properties.put(ContentModel.PROP_NAME, "import-productHierarchies" + i + ".csv");

			NodeRef nodeRef = nodeService.getChildByName(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS,
					(String) properties.get(ContentModel.PROP_NAME));
			if (nodeRef != null) {
				nodeService.deleteNode(nodeRef);
			}
			nodeRef = nodeService.createNode(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS,
					QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, (String) properties.get(ContentModel.PROP_NAME)),
					ContentModel.TYPE_CONTENT, properties).getChildRef();

			ContentWriter writer = contentService.getWriter(nodeRef, ContentModel.PROP_CONTENT, true);
			logger.debug("Load import.csv");
			InputStream in = (new ClassPathResource("beCPG/import/import-productHierarchies" + i + ".csv")).getInputStream();
			logger.debug("import.csv loaded");
			writer.putContent(in);

			logger.debug("Start import");

			return importService.importText(nodeRef, true, false, null);

		}, false, true);

		waitForBatchEnd(batchInfo);
	}

	private void importHierarchies() throws InterruptedException {
		/*-- Check hierarchies --*/
		logger.debug("Check hierarchies");
		importHierarchiesFile(1);

		NodeRef hierarchy1USDA = transactionService.getRetryingTransactionHelper().doInTransaction(() -> hierarchyService.getHierarchyByPath(HIERARCHY_RAWMATERIAL_PATH, null, "USDA"), false, true);

		assertNotNull(hierarchy1USDA);

		importHierarchiesFile(2);

		NodeRef hierarchy2Dairy = transactionService.getRetryingTransactionHelper().doInTransaction(() -> hierarchyService.getHierarchyByPath(HIERARCHY_RAWMATERIAL_PATH, hierarchy1USDA, "Dairy and Egg Products"), false, true);

		assertNotNull(hierarchy2Dairy);

		NodeRef hierarchy2Spices = transactionService.getRetryingTransactionHelper().doInTransaction(() -> hierarchyService.getHierarchyByPath(HIERARCHY_RAWMATERIAL_PATH, hierarchy1USDA, "Spices and Herbs"), false, true);

		assertNotNull(hierarchy2Spices);

		importHierarchiesFile(3);

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			NodeRef hierarchy3Dairy = hierarchyService.getHierarchyByPath(HIERARCHY_RAWMATERIAL_PATH, hierarchy2Dairy, "Dairy");
			assertNotNull(hierarchy3Dairy);

			return null;

		}, false, true);

		importHierarchiesFile(4);
		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			// check unicity
			List<NodeRef> listItems = BeCPGQueryBuilder.createQuery().andID(hierarchy1USDA).inDB().list();
			assertEquals(1, listItems.size());
			listItems = BeCPGQueryBuilder.createQuery().andID(hierarchy2Dairy).inDB().list();
			assertEquals(1, listItems.size());
			listItems = BeCPGQueryBuilder.createQuery().andID(hierarchy2Spices).inDB().list();
			assertEquals(1, listItems.size());

			return null;

		}, false, true);
	}

	@Test
	public void testImportFormula() throws IOException, ImporterException, InterruptedException {

		BatchInfo batchInfo = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

			/*-- Create file to import --*/
			logger.debug("create file to import");
			Map<QName, Serializable> properties = new HashMap<>();
			properties.put(ContentModel.PROP_NAME, "importClaim.csv");

			NodeRef nodeRef = nodeService.createNode(getTestFolderNodeRef(), ContentModel.ASSOC_CONTAINS,
					QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, (String) properties.get(ContentModel.PROP_NAME)),
					ContentModel.TYPE_CONTENT, properties).getChildRef();

			ContentWriter writer = contentService.getWriter(nodeRef, ContentModel.PROP_CONTENT, true);
			logger.debug("Load importClaim.csv");
			InputStream in = (new ClassPathResource("beCPG/import/LabelClaims.csv")).getInputStream();
			logger.debug("import.csv loaded");
			writer.putContent(in);

			logger.debug("Start import");

			return importService.importText(nodeRef, true, false, null);

		}, false, true);

		waitForBatchEnd(batchInfo);

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

			NodeRef systemFolder = repoService.getFolderByPath(repositoryHelper.getCompanyHome(), RepoConsts.PATH_SYSTEM);

			NodeRef labelClaimListsFolder = entitySystemService.getSystemEntityDataList(systemFolder, RepoConsts.PATH_CHARACTS,
					PlmRepoConsts.PATH_LABELCLAIMS);
			List<NodeRef> labelClaimsFileInfo = entityListDAO.getListItems(labelClaimListsFolder, PLMModel.TYPE_LABEL_CLAIM);

			Assert.assertTrue(labelClaimsFileInfo.size() >= 3);

			int check = 0;
			for (NodeRef fileInfo : labelClaimsFileInfo) {
				String formula = (String) nodeService.getProperty(fileInfo, PLMModel.PROP_LABEL_CLAIM_FORMULA);
				if (formula != null) {
					check++;
				}

				logger.info(formula);
			}

			Assert.assertTrue(check >= 3);

			return null;

		}, false, true);
	}

	/**
	 * A batch rolled back when it is committed must not leave its lines reported as successful:
	 * all of them are reported in error and none is saved, while the other batches are imported.
	 *
	 * @throws Exception if the import fails to run
	 */
	@Test
	public void testRolledBackBatchLinesReportedInError() throws Exception {
		List<String[]> rows = importCostHeader(false);
		addCosts(rows, "Rollback cost A", 5);
		addCosts(rows, "Rollback cost B", 2);
		rows.add(new String[] { ImportHelper.PFX_VALUES, "Rollback cost B3", INVALID_CURRENCY });
		addCosts(rows, "Rollback cost B4-", 7);
		addCosts(rows, "Rollback cost C", 2);

		NodeRef importFileNodeRef = importXlsx("import-rolled-back-batch.xlsx", rows);

		List<String> importedCosts = findImportedCostNames();
		assertTrue(importedCosts.containsAll(List.of("Rollback cost A1", "Rollback cost A5", "Rollback cost C1", "Rollback cost C2")));
		assertTrue(importedCosts.stream().noneMatch(name -> name.startsWith("Rollback cost B")));

		assertRowsColor(importFileNodeRef, FIRST_BATCH_FIRST_VALUES_ROW, SECOND_BATCH_FIRST_ROW, ExcelHelper.createGreenColor());
		assertRowsColor(importFileNodeRef, SECOND_BATCH_FIRST_ROW, THIRD_BATCH_FIRST_ROW, ExcelHelper.createRedColor());
		assertRowsColor(importFileNodeRef, THIRD_BATCH_FIRST_ROW, THIRD_BATCH_FIRST_ROW + 2, ExcelHelper.createGreenColor());
	}

	/**
	 * Non-regression guard: when the import stops on the first error, the lines of the batch imported
	 * before the line in error are still saved, and the following lines and batches are not imported.
	 *
	 * @throws Exception if the import fails to run
	 */
	@Test
	public void testStopOnFirstErrorKeepsPreviousLinesOfBatch() throws Exception {
		List<String[]> rows = importCostHeader(true);
		addCosts(rows, "Stop cost A", 3);
		rows.add(new String[] { ImportHelper.PFX_VALUES, "", "" });
		rows.add(new String[] { ImportHelper.PFX_VALUES, "Stop cost A5", VALID_CURRENCY });
		addCosts(rows, "Stop cost B", 2);

		importXlsx("import-stop-on-first-error.xlsx", rows);

		List<String> importedCosts = findImportedCostNames();
		assertTrue(importedCosts.containsAll(List.of("Stop cost A1", "Stop cost A2", "Stop cost A3")));
		assertFalse(importedCosts.contains("Stop cost A5"));
		assertTrue(importedCosts.stream().noneMatch(name -> name.startsWith("Stop cost B")));
	}

	/**
	 * Non-regression guard: when the import goes on after an error, a line in error does not roll its
	 * batch back: only that line is reported in error, the other lines of the batch are saved.
	 *
	 * @throws Exception if the import fails to run
	 */
	@Test
	public void testLineErrorDoesNotRollBackBatch() throws Exception {
		List<String[]> rows = importCostHeader(false);
		addCosts(rows, "Line error cost A", 2);
		rows.add(new String[] { ImportHelper.PFX_VALUES, "", "" });
		addCosts(rows, "Line error cost B", 2);

		NodeRef importFileNodeRef = importXlsx("import-line-error.xlsx", rows);

		assertTrue(findImportedCostNames().containsAll(
				List.of("Line error cost A1", "Line error cost A2", "Line error cost B1", "Line error cost B2")));

		int lineInErrorRow = FIRST_BATCH_FIRST_VALUES_ROW + 2;
		assertRowsColor(importFileNodeRef, FIRST_BATCH_FIRST_VALUES_ROW, lineInErrorRow, ExcelHelper.createGreenColor());
		assertRowsColor(importFileNodeRef, lineInErrorRow, lineInErrorRow + 1, ExcelHelper.createRedColor());
		assertRowsColor(importFileNodeRef, lineInErrorRow + 1, lineInErrorRow + 3, ExcelHelper.createGreenColor());
	}

	/**
	 * A line failing inside a repository service, here the creation of a cost in a folder the user may
	 * only read, marks the transaction of its batch for rollback: the other lines of the batch are not
	 * saved either, so they must be reported in error instead of staying green.
	 *
	 * @throws Exception if the import fails to run
	 */
	@Test
	public void testLineFailingInRepositoryReportsBatchNotSaved() throws Exception {
		NodeRef importFileNodeRef = importWithLineDeniedByRepository(false, "import-repository-error.xlsx");

		List<String> importedCosts = findImportedCostNames();
		assertEquals("Imported costs: " + importedCosts, List.of("Repository error cost B1"), importedCosts);

		int deniedLineRow = FIRST_BATCH_FIRST_VALUES_ROW + 3;
		assertRowsColor(importFileNodeRef, FIRST_BATCH_FIRST_VALUES_ROW, FIRST_BATCH_FIRST_VALUES_ROW + 2, ExcelHelper.createRedColor());
		assertRowsColor(importFileNodeRef, deniedLineRow, deniedLineRow + 1, ExcelHelper.createRedColor());
		assertRowsColor(importFileNodeRef, SECOND_BATCH_FIRST_ROW, SECOND_BATCH_FIRST_ROW + 1, ExcelHelper.createGreenColor());
	}

	/**
	 * When the import stops on the first error, the error of the line that cancelled the whole batch
	 * is kept in the import log, the only place where it is reported.
	 *
	 * @throws Exception if the import fails to run
	 */
	@Test
	public void testStopOnFirstErrorKeepsLineErrorOfRolledBackBatchInLog() throws Exception {
		NodeRef importFileNodeRef = importWithLineDeniedByRepository(true, "import-repository-error-stop.xlsx");

		String importLog = transactionService.getRetryingTransactionHelper()
				.doInTransaction(() -> (String) nodeService.getProperty(importFileNodeRef, ContentModel.PROP_TITLE), true, true);
		assertTrue("Import log: " + importLog, importLog.contains(AccessDeniedException.class.getSimpleName()));
	}

	/**
	 * #35654 The Ecobalyse coefficients of becpg-data declare their COLUMNS_PARAMS after their COLUMNS:
	 * the <code>@Assoc(key="bcpg:lcaCode")</code> of the indicator column must still be honoured, so that
	 * each coefficient is linked to the indicator carrying its code and not looked up by name.
	 *
	 * @throws Exception if the import fails to run
	 */
	@Test
	public void testAssocKeyDeclaredAfterColumns() throws Exception {
		Map<String, NodeRef> lcas = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			NodeRef lcasFolderNodeRef = createLcasFolder();
			createScoreDefinition(lcasFolderNodeRef);
			Map<String, NodeRef> lcaByCode = new HashMap<>();
			lcaByCode.put(CLIMATE_CHANGE_CODE, createLca(lcasFolderNodeRef, "Climate change", CLIMATE_CHANGE_CODE));
			lcaByCode.put(CLIMATE_CHANGE_RAW_MATERIAL_CODE,
					createLca(lcasFolderNodeRef, "Climate change - raw material", CLIMATE_CHANGE_RAW_MATERIAL_CODE));
			return lcaByCode;
		}, false, true);

		try {
			List<String[]> rows = scoreCoefficientHeader(true, SCORE_COEFFICIENT_COLUMNS, SCORE_COEFFICIENT_COLUMNS_PARAMS);
			rows.add(scoreCoefficient(CLIMATE_CHANGE_COEFFICIENT, CLIMATE_CHANGE_CODE));
			rows.add(scoreCoefficient(RAW_MATERIAL_COEFFICIENT, CLIMATE_CHANGE_RAW_MATERIAL_CODE));
			importXlsx("import-assoc-key-after-columns.xlsx", rows);

			assertEquals(lcas.get(CLIMATE_CHANGE_CODE), findCoefficientLca(CLIMATE_CHANGE_COEFFICIENT));
			assertEquals(lcas.get(CLIMATE_CHANGE_RAW_MATERIAL_CODE), findCoefficientLca(RAW_MATERIAL_COEFFICIENT));
		} finally {
			cleanTempFolder();
		}
	}

	/**
	 * #35654 A code carried by two indicators, as when a French and an English set of indicators were
	 * both imported, is rejected instead of linking the coefficient to whichever indicator comes first.
	 * The header is the one of the Planet-score coefficients, COLUMNS_PARAMS before COLUMNS.
	 *
	 * The line in error, like a line whose code matches no indicator, must fail alone: the next line of
	 * the batch is imported and the import log keeps the error of the line instead of the integrity
	 * error of a coefficient left without its mandatory indicator.
	 *
	 * @throws Exception if the import fails to run
	 */
	@Test
	public void testAmbiguousAssocKeyIsRejected() throws Exception {
		NodeRef validLcaNodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			NodeRef lcasFolderNodeRef = createLcasFolder();
			createScoreDefinition(lcasFolderNodeRef);
			createLca(lcasFolderNodeRef, "Indicateur en double", DUPLICATED_CODE);
			createLca(lcasFolderNodeRef, "Duplicated indicator", DUPLICATED_CODE);
			return createLca(lcasFolderNodeRef, "Climate change", CLIMATE_CHANGE_CODE);
		}, false, true);

		try {
			List<String[]> rows = scoreCoefficientHeader(false, SCORE_COEFFICIENT_COLUMNS_PARAMS, SCORE_COEFFICIENT_COLUMNS);
			rows.add(scoreCoefficient(DUPLICATED_COEFFICIENT, DUPLICATED_CODE));
			rows.add(scoreCoefficient(UNKNOWN_CODE_COEFFICIENT, UNKNOWN_CODE));
			rows.add(scoreCoefficient(CLIMATE_CHANGE_COEFFICIENT, CLIMATE_CHANGE_CODE));
			NodeRef importFileNodeRef = importXlsx("import-ambiguous-assoc-key.xlsx", rows);

			assertNull(findCoefficientLca(DUPLICATED_COEFFICIENT));
			assertNull(findCoefficientLca(UNKNOWN_CODE_COEFFICIENT));
			assertEquals(validLcaNodeRef, findCoefficientLca(CLIMATE_CHANGE_COEFFICIENT));
			assertRowsColor(importFileNodeRef, SCORE_COEFFICIENT_FIRST_VALUES_ROW, SCORE_COEFFICIENT_FIRST_VALUES_ROW + 2,
					ExcelHelper.createRedColor());
			String lineError = readLastCell(importFileNodeRef, SCORE_COEFFICIENT_FIRST_VALUES_ROW);
			assertTrue("Line error: " + lineError, lineError.contains(DUPLICATED_CODE));
			String importLog = transactionService.getRetryingTransactionHelper()
					.doInTransaction(() -> (String) nodeService.getProperty(importFileNodeRef, ContentModel.PROP_TITLE), true, true);
			assertFalse("Import log: " + importLog, importLog.contains(IntegrityException.class.getSimpleName()));
		} finally {
			cleanTempFolder();
		}
	}

	private NodeRef createLcasFolder() {
		NodeRef tempFolderNodeRef = repoService.getOrCreateFolderByPaths(repositoryHelper.getCompanyHome(), List.of(PATH_TEMP));
		return repoService.getOrCreateFolderByPaths(tempFolderNodeRef, List.of(LCAS_FOLDER));
	}

	private NodeRef createLca(NodeRef folderNodeRef, String name, String code) {
		Map<QName, Serializable> properties = new HashMap<>();
		properties.put(ContentModel.PROP_NAME, name);
		properties.put(BeCPGModel.PROP_CHARACT_NAME, name);
		properties.put(PLMModel.PROP_LCA_CODE, code);
		return nodeService.createNode(folderNodeRef, ContentModel.ASSOC_CONTAINS, ContentModel.ASSOC_CONTAINS, PLMModel.TYPE_LCA, properties)
				.getChildRef();
	}

	private void createScoreDefinition(NodeRef folderNodeRef) {
		Map<QName, Serializable> properties = new HashMap<>();
		properties.put(ContentModel.PROP_NAME, SCORE_DEFINITION_NAME);
		properties.put(BeCPGModel.PROP_CHARACT_NAME, SCORE_DEFINITION_NAME);
		properties.put(PLMModel.PROP_SCORE_DEF_CODE, SCORE_DEFINITION_NAME);
		properties.put(PLMModel.PROP_SCORE_DEF_VERSION, SCORE_DEFINITION_VERSION);
		properties.put(PLMModel.PROP_SCORE_DEF_ENGINE, ScoreEngine.Plugin.name());
		properties.put(PLMModel.PROP_SCORE_DEF_SCALE, ScoreScale.Letter.name());
		nodeService.createNode(folderNodeRef, ContentModel.ASSOC_CONTAINS, ContentModel.ASSOC_CONTAINS, PLMModel.TYPE_SCORE_DEFINITION, properties);
	}

	/**
	 * The header of the score coefficient files of becpg-data.
	 *
	 * @param stopOnFirstError whether the import stops on the first line in error
	 * @param firstColumnsRow the first of the COLUMNS and COLUMNS_PARAMS rows
	 * @param secondColumnsRow the second of the COLUMNS and COLUMNS_PARAMS rows
	 * @return the header rows
	 */
	private List<String[]> scoreCoefficientHeader(boolean stopOnFirstError, String[] firstColumnsRow, String[] secondColumnsRow) {
		List<String[]> rows = new ArrayList<>();
		rows.add(new String[] { ImportHelper.PFX_MAPPING, DEFAULT_MAPPING });
		rows.add(new String[] { ImportHelper.PFX_STOP_ON_FIRST_ERROR, String.valueOf(stopOnFirstError) });
		rows.add(new String[] { ImportHelper.PFX_PATH, PATH_SCORE_COEFFICIENTS });
		rows.add(new String[] { ImportHelper.PFX_TYPE, SCORE_COEFFICIENT_TYPE });
		rows.add(firstColumnsRow);
		rows.add(secondColumnsRow);
		return rows;
	}

	private String[] scoreCoefficient(String name, String lcaCode) {
		return new String[] { ImportHelper.PFX_VALUES, name, SCORE_DEFINITION_NAME, lcaCode, COEFFICIENT_VALUE, COEFFICIENT_VALUE };
	}

	/**
	 * @param coefficientName the name of an imported score coefficient
	 * @return the indicator the coefficient is linked to, or null when the coefficient was not imported
	 */
	private NodeRef findCoefficientLca(String coefficientName) {
		return transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			NodeRef tempFolderNodeRef = nodeService.getChildByName(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS, PATH_TEMP);
			NodeRef folderNodeRef = tempFolderNodeRef == null ? null
					: nodeService.getChildByName(tempFolderNodeRef, ContentModel.ASSOC_CONTAINS, SCORE_COEFFICIENTS_FOLDER);
			NodeRef coefficientNodeRef = folderNodeRef == null ? null
					: nodeService.getChildByName(folderNodeRef, ContentModel.ASSOC_CONTAINS, coefficientName);
			if (coefficientNodeRef == null) {
				return null;
			}
			List<AssociationRef> lcaAssocs = nodeService.getTargetAssocs(coefficientNodeRef, PLMModel.ASSOC_SDCL_LCA);
			assertEquals(1, lcaAssocs.size());
			return lcaAssocs.get(0).getTargetRef();
		}, true, true);
	}

	/**
	 * #36836 - a key that is not unique across the repository only updates the rows of the data list
	 * given by the PATH: the other list of the same type is left untouched.
	 *
	 * @throws Exception if the import fails to run
	 */
	@Test
	public void testImportInDataListDoesNotUpdateOtherListOfSameType() throws Exception {
		NodeRef importedListNodeRef = createCostDataListWith("Key cost A1");
		NodeRef otherListNodeRef = createCostDataListWith("Key cost B1");

		importXlsx("import-key-in-data-list.xlsx", importCostByCurrencyKey(importedListNodeRef, "Key cost A1 updated"));

		assertEquals(List.of("Key cost A1 updated"), findCostNames(importedListNodeRef));
		assertEquals(List.of("Key cost B1"), findCostNames(otherListNodeRef));
	}

	/**
	 * #36836 - a key matching several nodes puts the line in error instead of updating the first one found.
	 *
	 * @throws Exception if the import fails to run
	 */
	@Test
	public void testAmbiguousKeyReportsLineInError() throws Exception {
		NodeRef dataListNodeRef = createCostDataListWith("Key cost A1", "Key cost A2");

		List<String[]> rows = importCostByCurrencyKey(dataListNodeRef, "Key cost updated");
		NodeRef importFileNodeRef = importXlsx("import-ambiguous-key.xlsx", rows);

		List<String> costNames = new ArrayList<>(findCostNames(dataListNodeRef));
		costNames.sort(null);
		assertEquals(List.of("Key cost A1", "Key cost A2"), costNames);
		int keyedLineRow = rows.size() - 1;
		assertRowsColor(importFileNodeRef, keyedLineRow, keyedLineRow + 1, ExcelHelper.createRedColor());
	}

	/**
	 * #36836 - the questions created by an import keep the sort of the file without a depth level
	 * column: they are root rows, so the sortable list policy must not compute a new sort.
	 *
	 * @throws Exception if the import fails to run
	 */
	@Test
	public void testImportedSortIsKeptOnNewRootRows() throws Exception {
		NodeRef dataListNodeRef = createSurveyQuestionDataList();
		String dataListName = transactionService.getRetryingTransactionHelper()
				.doInTransaction(() -> (String) nodeService.getProperty(dataListNodeRef, ContentModel.PROP_NAME), true, true);

		List<String[]> rows = new ArrayList<>();
		rows.add(new String[] { ImportHelper.PFX_MAPPING, TEST_MAPPING });
		rows.add(new String[] { ImportHelper.PFX_STOP_ON_FIRST_ERROR, String.valueOf(false) });
		rows.add(new String[] { ImportHelper.PFX_PATH, "/" + PATH_TEMP + "/" + dataListName });
		rows.add(new String[] { ImportHelper.PFX_TYPE, SURVEY_QUESTION_TYPE });
		rows.add(new String[] { ImportHelper.PFX_COLUMS, NAME_COLUMN, SURVEY_QUESTION_LABEL_COLUMN, SORT_COLUMN });
		rows.add(new String[] { ImportHelper.PFX_VALUES, "Sorted question 1", "Sorted question 1", String.valueOf(FIRST_IMPORTED_SORT) });
		rows.add(new String[] { ImportHelper.PFX_VALUES, "Sorted question 2", "Sorted question 2", String.valueOf(SECOND_IMPORTED_SORT) });
		importXlsx("import-sorted-questions.xlsx", rows);

		Map<Integer, Integer> depthLevelBySort = findDepthLevelBySort(dataListNodeRef);
		assertEquals(Map.of(FIRST_IMPORTED_SORT, RepoConsts.DEFAULT_LEVEL, SECOND_IMPORTED_SORT, RepoConsts.DEFAULT_LEVEL), depthLevelBySort);
	}

	/**
	 * Creates a survey question data list in the temp folder; the data list policy renames it after its
	 * item type, so the caller reads its name back.
	 */
	private NodeRef createSurveyQuestionDataList() {
		return transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			NodeRef tempFolderNodeRef = repoService.getOrCreateFolderByPaths(repositoryHelper.getCompanyHome(), List.of(PATH_TEMP));
			Map<QName, Serializable> listProperties = new HashMap<>();
			listProperties.put(ContentModel.PROP_NAME, SORTED_QUESTIONS_LIST_NAME);
			listProperties.put(DataListModel.PROP_DATALISTITEMTYPE, SURVEY_QUESTION_TYPE);
			return nodeService.createNode(tempFolderNodeRef, ContentModel.ASSOC_CONTAINS, SurveyModel.TYPE_SURVEY_QUESTION,
					DataListModel.TYPE_DATALIST, listProperties).getChildRef();
		}, false, true);
	}

	private Map<Integer, Integer> findDepthLevelBySort(NodeRef dataListNodeRef) {
		return transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			Map<Integer, Integer> depthLevelBySort = new HashMap<>();
			for (ChildAssociationRef childAssoc : nodeService.getChildAssocs(dataListNodeRef)) {
				NodeRef questionNodeRef = childAssoc.getChildRef();
				depthLevelBySort.put((Integer) nodeService.getProperty(questionNodeRef, BeCPGModel.PROP_SORT),
						(Integer) nodeService.getProperty(questionNodeRef, BeCPGModel.PROP_DEPTH_LEVEL));
			}
			return depthLevelBySort;
		}, true, true);
	}

	/**
	 * Builds an import of one cost into the given data list, keyed on its currency, which every test cost shares.
	 */
	private List<String[]> importCostByCurrencyKey(NodeRef dataListNodeRef, String costName) {
		String dataListName = transactionService.getRetryingTransactionHelper()
				.doInTransaction(() -> (String) nodeService.getProperty(dataListNodeRef, ContentModel.PROP_NAME), true, true);
		List<String[]> rows = new ArrayList<>();
		rows.add(new String[] { ImportHelper.PFX_MAPPING, TEST_MAPPING });
		rows.add(new String[] { ImportHelper.PFX_STOP_ON_FIRST_ERROR, String.valueOf(false) });
		rows.add(new String[] { ImportHelper.PFX_PATH, "/" + PATH_TEMP + "/" + dataListName });
		rows.add(new String[] { ImportHelper.PFX_TYPE, COST_TYPE });
		rows.add(new String[] { ImportHelper.PFX_COLUMNS_PARAMS, "", KEY_ANNOTATION });
		rows.add(new String[] { ImportHelper.PFX_COLUMS, CHARACT_NAME_COLUMN, COST_CURRENCY_COLUMN });
		rows.add(new String[] { ImportHelper.PFX_VALUES, costName, VALID_CURRENCY });
		return rows;
	}

	/**
	 * Creates a cost data list in the temp folder; the data list policy renames it after its item type
	 * (cost, cost@1...), as in the characteristics folder.
	 */
	private NodeRef createCostDataListWith(String... costNames) {
		return transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			NodeRef tempFolderNodeRef = repoService.getOrCreateFolderByPaths(repositoryHelper.getCompanyHome(), List.of(PATH_TEMP));
			Map<QName, Serializable> listProperties = new HashMap<>();
			listProperties.put(ContentModel.PROP_NAME, KEY_LIST_NAME + costNames[0]);
			listProperties.put(DataListModel.PROP_DATALISTITEMTYPE, COST_TYPE);
			NodeRef dataListNodeRef = nodeService.createNode(tempFolderNodeRef, ContentModel.ASSOC_CONTAINS, PLMModel.TYPE_COST,
					DataListModel.TYPE_DATALIST, listProperties).getChildRef();

			for (String costName : costNames) {
				Map<QName, Serializable> costProperties = new HashMap<>();
				costProperties.put(BeCPGModel.PROP_CHARACT_NAME, costName);
				costProperties.put(PLMModel.PROP_COSTCURRENCY, VALID_CURRENCY);
				nodeService.createNode(dataListNodeRef, ContentModel.ASSOC_CONTAINS, PLMModel.TYPE_COST, PLMModel.TYPE_COST, costProperties);
			}
			return dataListNodeRef;
		}, false, true);
	}

	private List<String> findCostNames(NodeRef dataListNodeRef) {
		return transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			List<String> names = new ArrayList<>();
			for (ChildAssociationRef childAssoc : nodeService.getChildAssocs(dataListNodeRef)) {
				names.add((String) nodeService.getProperty(childAssoc.getChildRef(), BeCPGModel.PROP_CHARACT_NAME));
			}
			return names;
		}, true, true);
	}

	/**
	 * Imports, as a user who may only read one of the folders, two costs then a cost created in that
	 * folder, refused inside NodeService, then a cost in the next batch.
	 */
	private NodeRef importWithLineDeniedByRepository(boolean stopOnFirstError, String fileName) throws InterruptedException {
		NodeRef importFilesFolderNodeRef = transactionService.getRetryingTransactionHelper()
				.doInTransaction(this::createImportUserFolders, false, true);

		List<String[]> rows = importCostHeader(stopOnFirstError);
		addCosts(rows, "Repository error cost A", 2);
		rows.add(new String[] { ImportHelper.PFX_PATH, PATH_READ_ONLY_COSTS });
		rows.add(new String[] { ImportHelper.PFX_VALUES, "Repository error cost denied", VALID_CURRENCY });
		rows.add(new String[] { ImportHelper.PFX_PATH, PATH_BATCH_COSTS });
		addCosts(rows, "Repository error cost B", 1);

		NodeRef mappingFolderNodeRef = findImportMappingFolder();
		setMappingReadPermission(mappingFolderNodeRef, true);
		try {
			return AuthenticationUtil.runAs(() -> importXlsx(importFilesFolderNodeRef, fileName, rows), IMPORT_USER);
		} finally {
			setMappingReadPermission(mappingFolderNodeRef, false);
		}
	}

	private NodeRef findImportMappingFolder() {
		return transactionService.getRetryingTransactionHelper().doInTransaction(
				() -> BeCPGQueryBuilder.createQuery().selectNodeByPath(repositoryHelper.getCompanyHome(), PATH_IMPORT_MAPPING), true, true);
	}

	private void setMappingReadPermission(NodeRef mappingFolderNodeRef, boolean granted) {
		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			if (granted) {
				permissionService.setPermission(mappingFolderNodeRef, IMPORT_USER, PermissionService.CONSUMER, true);
			} else {
				permissionService.deletePermission(mappingFolderNodeRef, IMPORT_USER, PermissionService.CONSUMER);
			}
			return null;
		}, false, true);
	}

	private NodeRef createImportUserFolders() {
		BeCPGTestHelper.createUser(IMPORT_USER);
		NodeRef tempFolderNodeRef = repoService.getOrCreateFolderByPaths(repositoryHelper.getCompanyHome(), List.of(PATH_TEMP));
		permissionService.setPermission(tempFolderNodeRef, IMPORT_USER, PermissionService.CONSUMER, true);

		NodeRef batchCostsFolderNodeRef = repoService.getOrCreateFolderByPaths(tempFolderNodeRef, List.of(BATCH_COSTS_FOLDER));
		permissionService.setPermission(batchCostsFolderNodeRef, IMPORT_USER, PermissionService.COORDINATOR, true);

		repoService.getOrCreateFolderByPaths(tempFolderNodeRef, List.of(READ_ONLY_COSTS_FOLDER));

		NodeRef importFilesFolderNodeRef = repoService.getOrCreateFolderByPaths(tempFolderNodeRef, List.of(IMPORT_FILES_FOLDER));
		permissionService.setPermission(importFilesFolderNodeRef, IMPORT_USER, PermissionService.COORDINATOR, true);
		return importFilesFolderNodeRef;
	}

	private List<String[]> importCostHeader(boolean stopOnFirstError) {
		List<String[]> rows = new ArrayList<>();
		rows.add(new String[] { ImportHelper.PFX_MAPPING, TEST_MAPPING });
		rows.add(new String[] { ImportHelper.PFX_STOP_ON_FIRST_ERROR, String.valueOf(stopOnFirstError) });
		rows.add(new String[] { ImportHelper.PFX_PATH, PATH_BATCH_COSTS });
		rows.add(new String[] { ImportHelper.PFX_TYPE, COST_TYPE });
		rows.add(new String[] { ImportHelper.PFX_COLUMS, CHARACT_NAME_COLUMN, COST_CURRENCY_COLUMN });
		return rows;
	}

	private void addCosts(List<String[]> rows, String namePrefix, int count) {
		for (int i = 1; i <= count; i++) {
			rows.add(new String[] { ImportHelper.PFX_VALUES, namePrefix + i, VALID_CURRENCY });
		}
	}

	/**
	 * #38616 A labeling group stored on the template of the product (group mode 'Model') is found
	 * when the reworked labels are imported without a path on the group column.
	 *
	 * @throws Exception if the import fails to run
	 */
	@Test
	public void testImportLabelingGroupOfTemplate() throws Exception {
		NodeRef templateNodeRef = inWriteTx(() -> createLabelingEntity("ILL template", null, MODEL_GROUP));
		NodeRef productNodeRef = inWriteTx(() -> createLabelingEntity("ILL product", templateNodeRef, OWN_GROUP));

		importReworkedLabel(productNodeRef, MODEL_GROUP, "illGrp-template.xlsx");

		assertEquals(findLabelingRule(templateNodeRef, MODEL_GROUP), findImportedLabelGroup(productNodeRef));
	}

	/**
	 * #38616 A labeling group defined both on the product and on its template is linked to the rule of
	 * the product.
	 *
	 * @throws Exception if the import fails to run
	 */
	@Test
	public void testImportLabelingGroupOfProductBeforeTemplate() throws Exception {
		NodeRef templateNodeRef = inWriteTx(() -> createLabelingEntity("ILL shared template", null, SHARED_GROUP));
		NodeRef productNodeRef = inWriteTx(() -> createLabelingEntity("ILL shared product", templateNodeRef, SHARED_GROUP));

		importReworkedLabel(productNodeRef, SHARED_GROUP, "illGrp-product.xlsx");

		assertEquals(findLabelingRule(productNodeRef, SHARED_GROUP), findImportedLabelGroup(productNodeRef));
	}

	/**
	 * #28587 non-regression: a labeling group of another product, which is not the template of the
	 * imported one, is never linked.
	 *
	 * @throws Exception if the import fails to run
	 */
	@Test
	public void testImportLabelingGroupOfOtherProductIsNotLinked() throws Exception {
		inWriteTx(() -> createLabelingEntity("ILL other product", null, FOREIGN_GROUP));
		NodeRef productNodeRef = inWriteTx(() -> createLabelingEntity("ILL lonely product", null, OWN_GROUP));

		importReworkedLabel(productNodeRef, FOREIGN_GROUP, "illGrp-foreign.xlsx");

		assertNull(findImportedLabelGroup(productNodeRef));
	}

	/**
	 * #38616 Two products of the same file, each with its own group of the same name, are each linked
	 * to their own group: the group found for the first product is not reused for the second one.
	 *
	 * @throws Exception if the import fails to run
	 */
	@Test
	public void testImportLabelingGroupPerProductInSameFile() throws Exception {
		NodeRef firstProductNodeRef = inWriteTx(() -> createLabelingEntity("ILL first product", null, SHARED_GROUP));
		NodeRef secondProductNodeRef = inWriteTx(() -> createLabelingEntity("ILL second product", null, SHARED_GROUP));

		List<String[]> rows = reworkedLabelHeader();
		rows.add(reworkedLabel(firstProductNodeRef, SHARED_GROUP));
		rows.add(reworkedLabel(secondProductNodeRef, SHARED_GROUP));
		try {
			importXlsx("illGrp-two-products.xlsx", rows);
		} finally {
			cleanTempFolder();
		}

		assertEquals(findLabelingRule(firstProductNodeRef, SHARED_GROUP), findImportedLabelGroup(firstProductNodeRef));
		assertEquals(findLabelingRule(secondProductNodeRef, SHARED_GROUP), findImportedLabelGroup(secondProductNodeRef));
	}

	private NodeRef createLabelingEntity(String name, NodeRef templateNodeRef, String groupName) {
		FinishedProductData entity = new FinishedProductData();
		entity.setName(name);
		NodeRef entityNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), entity).getNodeRef();
		FinishedProductData savedEntity = (FinishedProductData) alfrescoRepository.findOne(entityNodeRef);
		LabelingRuleListDataItem rule = new LabelingRuleListDataItem();
		rule.setName(groupName);
		rule.setLabelingRuleType(LabelingRuleType.Render);
		savedEntity.getLabelingListView().setLabelingRuleList(new ArrayList<>(List.of(rule)));
		alfrescoRepository.save(savedEntity);
		if (templateNodeRef != null) {
			// linked directly: saving the template on the data object would copy its rules into the entity
			associationService.update(entityNodeRef, BeCPGModel.ASSOC_ENTITY_TPL_REF, templateNodeRef);
		}
		return entityNodeRef;
	}

	private void importReworkedLabel(NodeRef productNodeRef, String groupName, String fileName) throws InterruptedException {
		List<String[]> rows = reworkedLabelHeader();
		rows.add(reworkedLabel(productNodeRef, groupName));
		try {
			importXlsx(fileName, rows);
		} finally {
			cleanTempFolder();
		}
	}

	private List<String[]> reworkedLabelHeader() {
		List<String[]> rows = new ArrayList<>();
		rows.add(new String[] { ImportHelper.PFX_TYPE, ING_LABELING_LIST_TYPE });
		rows.add(new String[] { ImportHelper.PFX_ENTITY_TYPE, FINISHED_PRODUCT_TYPE });
		rows.add(new String[] { ImportHelper.PFX_IMPORT_TYPE, ENTITY_LIST_ITEM_IMPORT });
		rows.add(new String[] { ImportHelper.PFX_COLUMNS_PARAMS, KEY_PARAM, GROUP_NAME_KEY_PARAM });
		rows.add(new String[] { ImportHelper.PFX_COLUMS, CODE_COLUMN, ILL_GRP_COLUMN, ILL_MANUAL_VALUE_COLUMN });
		return rows;
	}

	private String[] reworkedLabel(NodeRef productNodeRef, String groupName) {
		String productCode = inReadTx(() -> (String) nodeService.getProperty(productNodeRef, BeCPGModel.PROP_CODE));
		return new String[] { ImportHelper.PFX_VALUES, productCode, groupName, REWORKED_LABEL };
	}

	private NodeRef findLabelingRule(NodeRef entityNodeRef, String groupName) {
		return inReadTx(() -> {
			FinishedProductData entity = (FinishedProductData) alfrescoRepository.findOne(entityNodeRef);
			for (LabelingRuleListDataItem rule : entity.getLabelingListView().getLabelingRuleList()) {
				if (groupName.equals(rule.getName())) {
					return rule.getNodeRef();
				}
			}
			return null;
		});
	}

	/**
	 * @param productNodeRef the product the reworked label was imported on
	 * @return the group of the imported reworked label, or null when no label was imported
	 */
	private NodeRef findImportedLabelGroup(NodeRef productNodeRef) {
		return inReadTx(() -> {
			FinishedProductData product = (FinishedProductData) alfrescoRepository.findOne(productNodeRef);
			List<IngLabelingListDataItem> labels = product.getLabelingListView().getIngLabelingList();
			return labels == null || labels.isEmpty() ? null : labels.get(0).getGrp();
		});
	}

	private NodeRef importXlsx(String fileName, List<String[]> rows) throws InterruptedException {
		return importXlsx(repositoryHelper.getCompanyHome(), fileName, rows);
	}

	private NodeRef importXlsx(NodeRef parentNodeRef, String fileName, List<String[]> rows) throws InterruptedException {
		waitForSpreadsheetMimetype();

		NodeRef importFileNodeRef = transactionService.getRetryingTransactionHelper()
				.doInTransaction(() -> createXlsxImportFile(parentNodeRef, fileName, rows), false, true);

		BatchInfo batchInfo = transactionService.getRetryingTransactionHelper()
				.doInTransaction(() -> importService.importText(importFileNodeRef, true, false, null), false, true);
		waitForBatchEnd(batchInfo);

		return importFileNodeRef;
	}

	/**
	 * The import picks its reader from the mimetype guessed from the file name, and the mimetype
	 * configuration is loaded asynchronously after a restart: until then a spreadsheet would be read
	 * as a CSV file.
	 *
	 * @throws InterruptedException if interrupted while waiting
	 */
	private void waitForSpreadsheetMimetype() throws InterruptedException {
		long waited = 0;
		while (!MimetypeMap.MIMETYPE_OPENXML_SPREADSHEET.equals(mimetypeService.guessMimetype(XLSX_PROBE_FILE_NAME))) {
			if (waited >= MIMETYPE_TIMEOUT_MS) {
				fail("The spreadsheet mimetype is still unknown after " + MIMETYPE_TIMEOUT_MS + " ms");
			}
			Thread.sleep(MIMETYPE_POLL_INTERVAL_MS);
			waited += MIMETYPE_POLL_INTERVAL_MS;
		}
	}

	private NodeRef createXlsxImportFile(NodeRef parentNodeRef, String fileName, List<String[]> rows) throws IOException {
		NodeRef existingNodeRef = nodeService.getChildByName(parentNodeRef, ContentModel.ASSOC_CONTAINS, fileName);
		if (existingNodeRef != null) {
			nodeService.deleteNode(existingNodeRef);
		}

		NodeRef fileNodeRef = fileFolderService.create(parentNodeRef, fileName, ContentModel.TYPE_CONTENT).getNodeRef();
		ContentWriter writer = contentService.getWriter(fileNodeRef, ContentModel.PROP_CONTENT, true);
		writer.setMimetype(MimetypeMap.MIMETYPE_OPENXML_SPREADSHEET);
		writer.putContent(new ByteArrayInputStream(writeWorkbook(rows)));
		return fileNodeRef;
	}

	private byte[] writeWorkbook(List<String[]> rows) throws IOException {
		try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			XSSFSheet sheet = workbook.createSheet();
			for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
				XSSFRow row = sheet.createRow(rowIndex);
				String[] cells = rows.get(rowIndex);
				for (int cellIndex = 0; cellIndex < cells.length; cellIndex++) {
					row.createCell(cellIndex).setCellValue(cells[cellIndex]);
				}
			}
			workbook.write(out);
			return out.toByteArray();
		}
	}

	private List<String> findImportedCostNames() {
		return transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			List<String> names = new ArrayList<>();
			NodeRef tempFolderNodeRef = nodeService.getChildByName(repositoryHelper.getCompanyHome(), ContentModel.ASSOC_CONTAINS, PATH_TEMP);
			NodeRef folderNodeRef = tempFolderNodeRef == null ? null
					: nodeService.getChildByName(tempFolderNodeRef, ContentModel.ASSOC_CONTAINS, BATCH_COSTS_FOLDER);
			if (folderNodeRef != null) {
				for (ChildAssociationRef childAssoc : nodeService.getChildAssocs(folderNodeRef)) {
					names.add((String) nodeService.getProperty(childAssoc.getChildRef(), BeCPGModel.PROP_CHARACT_NAME));
				}
			}
			return names;
		}, true, true);
	}

	private void assertRowsColor(NodeRef importFileNodeRef, int firstRow, int endRow, XSSFColor expectedColor) throws IOException {
		try (XSSFWorkbook workbook = readWorkbook(importFileNodeRef)) {
			XSSFSheet sheet = workbook.getSheetAt(workbook.getNumberOfSheets() - 1);
			for (int rowIndex = firstRow; rowIndex < endRow; rowIndex++) {
				XSSFColor rowColor = sheet.getRow(rowIndex).getCell(0).getCellStyle().getFillForegroundXSSFColor();
				assertNotNull("Row " + rowIndex + " should be colored", rowColor);
				assertTrue("Unexpected color of row " + rowIndex, Arrays.equals(expectedColor.getRGB(), rowColor.getRGB()));
			}
		}
	}

	private String readLastCell(NodeRef importFileNodeRef, int rowIndex) throws IOException {
		try (XSSFWorkbook workbook = readWorkbook(importFileNodeRef)) {
			XSSFRow row = workbook.getSheetAt(workbook.getNumberOfSheets() - 1).getRow(rowIndex);
			return row.getCell(row.getLastCellNum() - 1).getStringCellValue();
		}
	}

	private XSSFWorkbook readWorkbook(NodeRef importFileNodeRef) throws IOException {
		return transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			try (InputStream in = contentService.getReader(importFileNodeRef, ContentModel.PROP_CONTENT).getContentInputStream()) {
				return new XSSFWorkbook(in);
			}
		}, true, true);
	}

}
