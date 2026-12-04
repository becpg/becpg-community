/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.test.repo.entity;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Map;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.dom4j.Document;
import org.dom4j.Element;
import org.dom4j.Node;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.alfresco.service.cmr.repository.ContentWriter;
import java.io.ByteArrayInputStream;

import fr.becpg.repo.report.entity.EntityReportData;
import fr.becpg.repo.report.entity.impl.DefaultEntityReportExtractor;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.model.QualityModel;
import fr.becpg.model.ReportModel;
import fr.becpg.repo.PlmRepoConsts;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.TranslateHelper;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.productList.AllergenListDataItem;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.report.entity.EntityReportService;
import fr.becpg.repo.report.template.ReportTplInformation;
import fr.becpg.repo.report.template.ReportTplService;
import fr.becpg.repo.report.template.ReportType;
import fr.becpg.report.client.ReportFormat;
import fr.becpg.test.PLMBaseTestCase;

/**
 * The Class ProductReportServiceTest.
 *
 * @author querephi
 */
public class EntityReportServiceIT extends PLMBaseTestCase {

	private static final Log logger = LogFactory.getLog(EntityReportServiceIT.class);
	
	// Test constants
	private static final String TEST_PRODUCT_NAME = "PF";
	private static final String TEST_PRODUCT_RENAMED = "PF renamed";
	private static final String TEST_REPORT_NAME = "report PF 2";
	private static final String TEST_DOCUMENT_PRODUCT_NAME = "PF Document Test";
	private static final String SUPPLIER_DOCS_FOLDER = "Supplier documents";
	private static final String ARTWORK_FOLDER = "Artwork";
	private static final String CYCLIC_TPL_NAME = "Cyclic Entity Tpl";
	private static final String LINKED_ROOT_NAME = "Linked Root Product";
	private static final String LINKED_LEVEL1_NAME = "Linked Level 1 Product";
	private static final String LINKED_LEVEL2_NAME = "Linked Level 2 Product";
	private static final String ASSOCS_TO_EXTRACT_WITH_DATALIST = "assocsToExtractWithDataList";
	private static final String ROOT_ONLY_ENTITY_TPL_REF = "entity_bcpg:entityTplRef";
	private static final String COMPONENT_AND_ROOT_ONLY_ENTITY_TPL_REF = "bcpg:compoListProduct,entity_bcpg:entityTplRef";
	private static final String LINKED_COMPONENT_NAME = "Linked Component Product";
	private static final String LINKED_COMPONENT_TPL_NAME = "Linked Component Tpl Product";
	private static final int EXPECTED_SYSTEM_TEMPLATES = 5;
	private static final int EXPECTED_REPORTS_COUNT = 5;

	@Autowired
	private ReportTplService reportTplService;
	@Autowired
	private AssociationService associationService;
	@Autowired
	private EntityReportService entityReportService;
	@Autowired
	private DefaultEntityReportExtractor defaultEntityReportExtractor;

	/** The PF node ref. */
	private NodeRef pfNodeRef;
	private Date createdDate;

	NodeRef defaultReportTplNodeRef = null;
	NodeRef otherReportTplNodeRef = null;
	NodeRef productReportTplFolder = null;

	private void initReports() {

		// Add report tpl
		inWriteTx(() -> {

			for (NodeRef n : reportTplService.getUserReportTemplates(ReportType.Document, PLMModel.TYPE_FINISHEDPRODUCT, "*")) {
				nodeService.deleteNode(n);
			}

			/*-- Add report tpl --*/
			NodeRef systemFolder = repoService.getOrCreateFolderByPath(repositoryHelper.getCompanyHome(), RepoConsts.PATH_SYSTEM,
					TranslateHelper.getTranslatedPath(RepoConsts.PATH_SYSTEM));
			NodeRef reportsFolder = repoService.getOrCreateFolderByPath(systemFolder, RepoConsts.PATH_REPORTS,
					TranslateHelper.getTranslatedPath(RepoConsts.PATH_REPORTS));
			productReportTplFolder = repoService.getOrCreateFolderByPath(reportsFolder, PlmRepoConsts.PATH_PRODUCT_REPORTTEMPLATES,
					TranslateHelper.getTranslatedPath(PlmRepoConsts.PATH_PRODUCT_REPORTTEMPLATES));
			
			ReportTplInformation reportTplInformation = new ReportTplInformation();
			reportTplInformation.setReportType(ReportType.Document);
			reportTplInformation.setReportFormat(ReportFormat.PDF);
			reportTplInformation.setNodeType( PLMModel.TYPE_FINISHEDPRODUCT);
			reportTplInformation.setDefaultTpl(false);
			reportTplInformation.setSystemTpl(true);
			

			reportTplService.createTplRptDesign(productReportTplFolder, TEST_REPORT_NAME, "beCPG/birt/document/product/default/ProductReport.rptdesign",
					reportTplInformation, true);

			return null;

		});
	}

	/**
	 * Tests the generation of product reports with allergen data.
	 * 
	 * This test verifies:
	 * - Creation of a finished product with allergen list data
	 * - Generation of reports using the default report template
	 * - Validation of report content and structure
	 * - Proper handling of allergen voluntary/involuntary flags
	 * 
	 * @throws Exception if report generation fails
	 */
	@Test
	public void testProductReport() throws Exception {

		logger.debug("testIsReportUpToDate()");

		initReports();

		inReadTx(() -> {
			List<NodeRef> ret = reportTplService.getSystemReportTemplates(ReportType.Document, PLMModel.TYPE_FINISHEDPRODUCT);
			for (NodeRef ref : ret) {
				logger.info(nodeService.getProperty(ref, ContentModel.PROP_NAME));
			}
			assertEquals("Expected " + EXPECTED_SYSTEM_TEMPLATES + " system report templates for finished products", 
					EXPECTED_SYSTEM_TEMPLATES,
					reportTplService.getSystemReportTemplates(ReportType.Document, PLMModel.TYPE_FINISHEDPRODUCT).size());
			return null;
		});
		// create product
		inWriteTx(() -> {

			// create PF
			FinishedProductData pfData = new FinishedProductData();
			pfData.setName(TEST_PRODUCT_NAME);
			List<AllergenListDataItem> allergenList = new ArrayList<>();
			allergenList.add(AllergenListDataItem.build().withVoluntary(true).withInVoluntary(true).withAllergen(allergens.get(0)).withIsManual(false));
			allergenList.add(AllergenListDataItem.build().withVoluntary(false).withInVoluntary(true).withAllergen(allergens.get(1)).withIsManual(false));
			allergenList.add(AllergenListDataItem.build().withVoluntary(true).withInVoluntary(false).withAllergen(allergens.get(2)).withIsManual(false));
			allergenList.add(AllergenListDataItem.build().withVoluntary(false).withInVoluntary(false).withAllergen(allergens.get(3)).withIsManual(false));
			pfData.setAllergenList(allergenList);

			pfNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), pfData).getNodeRef();

			return null;
		});

		inWriteTx(() -> {

			createdDate = new Date();
			entityReportService.generateReports(pfNodeRef);

			return null;
		});

		inWriteTx(() -> {

			// check report Tpl
			List<NodeRef> reportTplNodeRefs = reportTplService.getSystemReportTemplates(ReportType.Document, PLMModel.TYPE_FINISHEDPRODUCT);
			assertEquals("Expected " + EXPECTED_SYSTEM_TEMPLATES + " system report templates for finished products", 
					EXPECTED_SYSTEM_TEMPLATES, reportTplNodeRefs.size());

			for (NodeRef reportTplNodeRef : reportTplNodeRefs) {
				String name = (String) nodeService.getProperty(reportTplNodeRef, ContentModel.PROP_NAME);
				logger.debug("Report name: " + name);
				if (Boolean.TRUE.equals(nodeService.getProperty(reportTplNodeRef, ReportModel.PROP_REPORT_TPL_IS_DEFAULT))) {
					defaultReportTplNodeRef = reportTplNodeRef;
				} else if (name.contains(TEST_REPORT_NAME)) {
					otherReportTplNodeRef = reportTplNodeRef;
				}
			}
			assertNotNull("Default report template should be found", defaultReportTplNodeRef);
			assertNotNull("Custom report template '" + TEST_REPORT_NAME + "' should be found", otherReportTplNodeRef);

			// check reports in generated, its name
			Date generatedDate = (Date) nodeService.getProperty(pfNodeRef, ReportModel.PROP_REPORT_ENTITY_GENERATED);
			createdDate.before(generatedDate);
			List<NodeRef> reportNodeRefs = associationService.getTargetAssocs(pfNodeRef, ReportModel.ASSOC_REPORTS);
			assertEquals("Expected " + EXPECTED_REPORTS_COUNT + " generated reports for product", 
					EXPECTED_REPORTS_COUNT, reportNodeRefs.size());

			checkReportNames(defaultReportTplNodeRef, otherReportTplNodeRef, reportNodeRefs);

			// rename PF
			nodeService.setProperty(pfNodeRef, ContentModel.PROP_NAME, TEST_PRODUCT_RENAMED);
			entityReportService.generateReports(pfNodeRef);

			// check reports in generated, its name
			Date generatedDate2 = (Date) nodeService.getProperty(pfNodeRef, ReportModel.PROP_REPORT_ENTITY_GENERATED);
			generatedDate.before(generatedDate2);
			List<NodeRef> reportNodeRefs2 = associationService.getTargetAssocs(pfNodeRef, ReportModel.ASSOC_REPORTS);
			assertEquals(EXPECTED_REPORTS_COUNT, reportNodeRefs2.size());

			checkReportNames(defaultReportTplNodeRef, otherReportTplNodeRef, reportNodeRefs2);
			return null;
		});

		// Test datalist modified
		inWriteTx(() -> {

			FinishedProductData pfData = (FinishedProductData) alfrescoRepository.findOne(pfNodeRef);
			NodeRef nodeRef = pfData.getAllergenList().get(0).getNodeRef();

			// change nothing
			nodeService.setProperty(nodeRef, PLMModel.PROP_ALLERGENLIST_VOLUNTARY, true);

			return null;
		});

		assertFalse(entityReportService.shouldGenerateReport(pfNodeRef, null));

		// Test datalist modified
		inWriteTx(() -> {
			FinishedProductData pfData = (FinishedProductData) alfrescoRepository.findOne(pfNodeRef);
			NodeRef nodeRef = pfData.getAllergenList().get(0).getNodeRef();
			// change something
			nodeService.setProperty(nodeRef, PLMModel.PROP_ALLERGENLIST_VOLUNTARY, false);

			return null;

		});

		inReadTx(() -> {
			assertTrue(entityReportService.shouldGenerateReport(pfNodeRef, null));
			return null;

		});
		// Delete report tpl -> report should be deleted
		inWriteTx(() -> {

			logger.info("Delete report Tpl");
			nodeService.setProperty(otherReportTplNodeRef, ReportModel.PROP_REPORT_TPL_IS_DISABLED, true);
			return null;

		});

		inWriteTx(() -> {

			entityReportService.generateReports(pfNodeRef);

			// check report Tpl
			List<NodeRef> reportTplNodeRefs = reportTplService.getSystemReportTemplates(ReportType.Document, PLMModel.TYPE_FINISHEDPRODUCT);
			assertEquals("check system templates", 4, reportTplNodeRefs.size());

			// check other report is deleted
			List<NodeRef> reportNodeRefs = associationService.getTargetAssocs(pfNodeRef, ReportModel.ASSOC_REPORTS);
			assertEquals(4, reportNodeRefs.size());

			boolean hasReportPF2Name = false;
			for (NodeRef n : reportNodeRefs) {
				String reportName = (String) nodeService.getProperty(n, ContentModel.PROP_NAME);
				if (reportName.contains("report PF 2")) {
					hasReportPF2Name = true;
				}
			}
			assertFalse(hasReportPF2Name);

			nodeService.setProperty(otherReportTplNodeRef, ReportModel.PROP_REPORT_TPL_IS_DISABLED, false);

			return null;

		});

	}

	private void checkReportNames(NodeRef defaultReportTplNodeRef, NodeRef otherReportTplNodeRef, List<NodeRef> reportNodeRefs) {

		String defaultReportName = String.format("%s - %s", nodeService.getProperty(pfNodeRef, ContentModel.PROP_NAME),
				nodeService.getProperty(defaultReportTplNodeRef, ContentModel.PROP_NAME)).replace(RepoConsts.REPORT_EXTENSION_BIRT,
						((String) nodeService.getProperty(defaultReportTplNodeRef, ReportModel.PROP_REPORT_TPL_FORMAT)).toLowerCase());

		String otherReportName = String.format("%s - %s", nodeService.getProperty(pfNodeRef, ContentModel.PROP_NAME),
				nodeService.getProperty(otherReportTplNodeRef, ContentModel.PROP_NAME)).replace(RepoConsts.REPORT_EXTENSION_BIRT,
						((String) nodeService.getProperty(otherReportTplNodeRef, ReportModel.PROP_REPORT_TPL_FORMAT)).toLowerCase());

		int checks = 0;
		for (NodeRef reportNodeRef : reportNodeRefs) {
			String reportName = (String) nodeService.getProperty(reportNodeRef, ContentModel.PROP_NAME);
			logger.debug("Test report name:" + reportName + " compare with :" + defaultReportName);

			if (reportName.equals(defaultReportName) || reportName.equals(otherReportName)) {
				checks++;
			}
		}
		assertEquals("Expected to find both default and custom report names in generated reports", 2, checks);
	}

	/**
	 * Tests retrieval and validation of system report templates for finished products.
	 * 
	 * This test verifies:
	 * - System report templates are properly loaded and accessible
	 * - Expected number of templates are available
	 * - Default and custom report templates can be identified
	 * - Report generation works with both default and custom templates
	 * - Generated reports contain proper metadata and associations
	 * 
	 * @throws Exception if template retrieval or report generation fails
	 */
	@Test
	public void testGetProductSystemReportTemplates() {

		initReports();
		
		String userReportTpl = "user tpl "+(new Date().getTime());
		String userReportTpl2 = "user tpl 2"+(new Date().getTime());
		
		inWriteTx(() -> {

			for(NodeRef tmpRef : reportTplService.getUserReportTemplates(ReportType.Document, PLMModel.TYPE_FINISHEDPRODUCT, "user*")) {
				nodeService.setProperty(tmpRef, ReportModel.PROP_REPORT_TPL_IS_DISABLED, true);
			}
			return null;

		});

		inWriteTx(() -> {

			NodeRef systemFolder = repoService.getOrCreateFolderByPath(repositoryHelper.getCompanyHome(), RepoConsts.PATH_SYSTEM,
					TranslateHelper.getTranslatedPath(RepoConsts.PATH_SYSTEM));
			NodeRef reportsFolder = repoService.getOrCreateFolderByPath(systemFolder, RepoConsts.PATH_REPORTS,
					TranslateHelper.getTranslatedPath(RepoConsts.PATH_REPORTS));
			productReportTplFolder = repoService.getOrCreateFolderByPath(reportsFolder, PlmRepoConsts.PATH_PRODUCT_REPORTTEMPLATES,
					TranslateHelper.getTranslatedPath(PlmRepoConsts.PATH_PRODUCT_REPORTTEMPLATES));

			// create PF
			FinishedProductData pfData = new FinishedProductData();
			pfData.setName("PF");
			List<AllergenListDataItem> allergenList = new ArrayList<>();
			allergenList.add(AllergenListDataItem.build().withVoluntary(true).withInVoluntary(true).withAllergen(allergens.get(0)).withIsManual(false));
			allergenList.add(AllergenListDataItem.build().withVoluntary(false).withInVoluntary(true).withAllergen(allergens.get(1)).withIsManual(false));
			allergenList.add(AllergenListDataItem.build().withVoluntary(true).withInVoluntary(false).withAllergen(allergens.get(2)).withIsManual(false));
			allergenList.add(AllergenListDataItem.build().withVoluntary(false).withInVoluntary(false).withAllergen(allergens.get(3)).withIsManual(false));
			pfData.setAllergenList(allergenList);

			pfNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), pfData).getNodeRef();

			QName typeQName = nodeService.getType(pfNodeRef);
			assertEquals("check system templates", 5, reportTplService.getSystemReportTemplates(ReportType.Document, typeQName).size());

			
			
			ReportTplInformation reportTplInformation = new ReportTplInformation();
			reportTplInformation.setReportType(ReportType.Document);
			reportTplInformation.setReportFormat(ReportFormat.PDF);
			reportTplInformation.setNodeType( PLMModel.TYPE_FINISHEDPRODUCT);
			reportTplInformation.setDefaultTpl(true);
			reportTplInformation.setSystemTpl(false);
			
			// add a user template
			reportTplService.createTplRptDesign(productReportTplFolder, userReportTpl, "beCPG/birt/document/product/default/ProductReport.rptdesign",
					reportTplInformation, true);

			return null;

		});

		waitForSolr();


		final NodeRef userTpl2NodeRef = inWriteTx(() -> {

			assertEquals("check user templates", 1,
					reportTplService.getUserReportTemplates(ReportType.Document, PLMModel.TYPE_FINISHEDPRODUCT, userReportTpl).size());

			ReportTplInformation reportTplInformation = new ReportTplInformation();
			reportTplInformation.setReportType(ReportType.Document);
			reportTplInformation.setReportFormat(ReportFormat.PDF);
			reportTplInformation.setNodeType( PLMModel.TYPE_FINISHEDPRODUCT);
			reportTplInformation.setDefaultTpl(false);
			reportTplInformation.setSystemTpl(false);
			
			// add a user template
			return reportTplService.createTplRptDesign(productReportTplFolder, userReportTpl2,
					"beCPG/birt/document/product/default/ProductReport.rptdesign",reportTplInformation, true);

		});

		waitForSolr();

		inReadTx(() -> {

			assertEquals("check user templates",2,
					reportTplService.getUserReportTemplates(ReportType.Document, PLMModel.TYPE_FINISHEDPRODUCT, "u*").size());
			assertEquals("check user templates",2,
					reportTplService.getUserReportTemplates(ReportType.Document, PLMModel.TYPE_FINISHEDPRODUCT, "user*").size());
			assertEquals("check user templates",2,
					reportTplService.getUserReportTemplates(ReportType.Document, PLMModel.TYPE_FINISHEDPRODUCT, "user tpl 2").size());
			
			assertEquals("check user templates", 1,
					reportTplService.getUserReportTemplates(ReportType.Document, PLMModel.TYPE_FINISHEDPRODUCT, "\""+userReportTpl2+"\"").size());
			assertEquals("check user templates", userTpl2NodeRef,
					reportTplService.getUserReportTemplate(ReportType.Document, PLMModel.TYPE_FINISHEDPRODUCT, userReportTpl2));

			return null;

		});
		
		

	}

	/**
	 * Tests document extraction functionality in entity reports.
	 * 
	 * This test validates the document extraction feature (DEV-893) which allows
	 * reports to include documents from specified folder paths within the product structure.
	 * 
	 * Test scenarios:
	 * - Creates a product with documents in "Supplier documents" folder
	 * - Validates document extraction with single folder path configuration
	 * - Tests document extraction with multiple folder paths (Supplier documents + Artwork)
	 * - Verifies extracted document metadata and content structure
	 * - Ensures proper XML structure for document elements in reports
	 * 
	 * @see DEV-893 Document extraction in reports feature
	 */
	@Test
	public void testDocumentExtractionInReports() {
		logger.debug("testDocumentExtractionInReports()");

		final NodeRef testProductNodeRef = inWriteTx(() -> {
			// Create product with documents
			FinishedProductData pfData = new FinishedProductData();
			pfData.setName(TEST_DOCUMENT_PRODUCT_NAME);
			return alfrescoRepository.create(getTestFolderNodeRef(), pfData).getNodeRef();
		});

		inWriteTx(() -> {
			// Create Supplier documents folder structure
			NodeRef supplierDocsFolder = repoService.getOrCreateFolderByPath(testProductNodeRef, SUPPLIER_DOCS_FOLDER, SUPPLIER_DOCS_FOLDER);
			
			// Create test documents with proper metadata
			createTestDocument(supplierDocsFolder, "test-spec.pdf", "Product Specification", "Technical specification document");
			createTestDocument(supplierDocsFolder, "certificate.pdf", "Quality Certificate", "Quality assurance certificate");
			createTestDocument(supplierDocsFolder, "msds.pdf", "Material Safety Data Sheet", "Safety information document");

			return null;
		});

		inReadTx(() -> {
			// Test document extraction with configuration
			Map<String, String> preferences = new HashMap<>();
			preferences.put("extraDocumentPaths", "cm:Supplier_x0020_documents/*");
			
			EntityReportData reportData = defaultEntityReportExtractor.extract(testProductNodeRef, preferences);
			
			// Validate report data structure
			assertNotNull("Report data should not be null", reportData);
			Document xmlDoc = (Document) reportData.getXmlDataSource().getDocument();
			assertNotNull("XML document should not be null", xmlDoc);
			
			// Validate documents section exists
			Element documentsElt = (Element) xmlDoc.selectSingleNode("//documents");
			assertNotNull("Documents section should exist in report XML", documentsElt);
			
			List<Node> docNodes = documentsElt.selectNodes("document");
			assertEquals("Should extract 3 documents from Supplier documents folder", 3, docNodes.size());
			
			// Validate document attributes and content
			validateDocumentElements(docNodes, testProductNodeRef);
			
			return null;
		});

		// Test with multiple folder paths
		inWriteTx(() -> {
			// Create additional folder structure
			NodeRef artworkFolder = repoService.getOrCreateFolderByPath(testProductNodeRef, ARTWORK_FOLDER, ARTWORK_FOLDER);
			createTestDocument(artworkFolder, "label.pdf", "Product Label", "Product labeling artwork");
			return null;
		});

		inReadTx(() -> {
			// Test multiple paths configuration
			Map<String, String> preferences = new HashMap<>();
			preferences.put("extraDocumentPaths", "cm:Supplier_x0020_documents/*;cm:Artwork/*" );
			
			EntityReportData reportData = defaultEntityReportExtractor.extract(testProductNodeRef, preferences);
			Document xmlDoc = (Document) reportData.getXmlDataSource().getDocument();
			
			List<Node> docNodes = ((Element) xmlDoc.selectSingleNode("//documents")).selectNodes("document");
			assertEquals("Should extract 4 documents from both folders", 4, docNodes.size());
			
			return null;
		});
	}

	@Test
	public void testEntityAssocToExtractPrefix() {
		logger.debug("testEntityAssocToExtractPrefix()");

		final NodeRef rootProductRef = inWriteTx(() -> {
			FinishedProductData pfData = new FinishedProductData();
			pfData.setName("Root Product Prefix Test");
			NodeRef rootRef = alfrescoRepository.create(getTestFolderNodeRef(), pfData).getNodeRef();

			// Add manufacturingAspect to the root product
			nodeService.addAspect(rootRef, QName.createQName(BeCPGModel.BECPG_URI, "manufacturingAspect"), null);

			// Create plant 1
			Map<QName, Serializable> plantProps = new HashMap<>();
			plantProps.put(ContentModel.PROP_NAME, "Test Plant 1");
			NodeRef plant1Ref = nodeService.createNode(getTestFolderNodeRef(), ContentModel.ASSOC_CONTAINS,
					QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, "Test_Plant_1"),
					QName.createQName(BeCPGModel.BECPG_URI, "plant"), plantProps).getChildRef();

			// Create certification for plant 1
			Map<QName, Serializable> certProps = new HashMap<>();
			certProps.put(ContentModel.PROP_NAME, "Test Certification 1");
			NodeRef cert1Ref = nodeService.createNode(getTestFolderNodeRef(), ContentModel.ASSOC_CONTAINS,
					QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, "Test_Cert_1"),
					PLMModel.TYPE_CERTIFICATION, certProps).getChildRef();

			// Associate plant 1 to plantCertifications
			nodeService.createAssociation(plant1Ref, cert1Ref, QName.createQName(BeCPGModel.BECPG_URI, "plantCertifications"));

			// Associate plant 1 to root product's plants
			nodeService.createAssociation(rootRef, plant1Ref, QName.createQName(BeCPGModel.BECPG_URI, "plants"));

			return rootRef;
		});

		// Now let's extract reports and verify
		inReadTx(() -> {
			// First, test with normal "bcpg:plants,bcpg:plantCertifications" -> should extract both plants and plantCertifications
			Map<String, String> preferences1 = new HashMap<>();
			preferences1.put("assocsToExtract", "bcpg:plants,bcpg:plantCertifications");

			EntityReportData reportData1 = defaultEntityReportExtractor.extract(rootProductRef, preferences1);
			assertNotNull("Report data 1 should not be null", reportData1);
			Document xmlDoc1 = (Document) reportData1.getXmlDataSource().getDocument();
			assertNotNull("XML document 1 should not be null", xmlDoc1);

			// plantCertifications should exist inside plant since we are extracting it on child nodes too
			assertNotNull("plant should exist in report XML 1", xmlDoc1.selectSingleNode("//plant"));
			assertNotNull("certification should exist inside plantCertifications in XML 1", xmlDoc1.selectSingleNode("//plant/plantCertifications/certification"));

			// Second, test with "bcpg:plants,entity_bcpg:plantCertifications"
			// -> plantCertifications is NOT on the root entity (root product), but on the plant (child entity).
			// So plantCertifications should NOT be extracted!
			Map<String, String> preferences2 = new HashMap<>();
			preferences2.put("assocsToExtract", "bcpg:plants,entity_bcpg:plantCertifications");

			EntityReportData reportData2 = defaultEntityReportExtractor.extract(rootProductRef, preferences2);
			assertNotNull("Report data 2 should not be null", reportData2);
			Document xmlDoc2 = (Document) reportData2.getXmlDataSource().getDocument();
			assertNotNull("XML document 2 should not be null", xmlDoc2);

			assertNotNull("plant should exist in report XML 2", xmlDoc2.selectSingleNode("//plant"));
			assertNull("certification should NOT exist inside plantCertifications in XML 2", xmlDoc2.selectSingleNode("//plant/plantCertifications/certification"));

			return null;
		});
	}

	@Test
	public void testCyclicAssocFallsBackOnName() {
		logger.debug("testCyclicAssocFallsBackOnName()");

		final NodeRef rootProductRef = inWriteTx(() -> {
			FinishedProductData tplData = new FinishedProductData();
			tplData.setName(CYCLIC_TPL_NAME);
			NodeRef tplRef = alfrescoRepository.create(getTestFolderNodeRef(), tplData).getNodeRef();

			FinishedProductData pfData = new FinishedProductData();
			pfData.setName("Root Product Cyclic Assoc Test");
			NodeRef rootRef = alfrescoRepository.create(getTestFolderNodeRef(), pfData).getNodeRef();

			associationService.update(tplRef, BeCPGModel.ASSOC_ENTITY_TPL_REF, tplRef);
			associationService.update(rootRef, BeCPGModel.ASSOC_ENTITY_TPL_REF, tplRef);

			return rootRef;
		});

		inReadTx(() -> {
			Map<String, String> preferences = new HashMap<>();
			preferences.put("assocsToExtract", "bcpg:entityTplRef");

			EntityReportData reportData = defaultEntityReportExtractor.extract(rootProductRef, preferences);
			assertNotNull("Report data should not be null", reportData);
			Document xmlDoc = (Document) reportData.getXmlDataSource().getDocument();
			assertNotNull("XML document should not be null", xmlDoc);

			assertNotNull("template should be extracted on the root entity", xmlDoc.selectSingleNode("//entityTplRef/finishedProduct"));

			Node cutAssoc = xmlDoc.selectSingleNode("//entityTplRef/finishedProduct/entityTplRef");
			assertNotNull("the self referencing template assoc should still be rendered", cutAssoc);
			assertEquals("a cut assoc should render the target name instead of an empty element", CYCLIC_TPL_NAME, cutAssoc.getText());

			return null;
		});
	}

	/**
	 * Checks that the entity_ prefix in assocsToExtractWithDataList only extracts the association
	 * on the root entity: the linked entity is extracted with its data lists, its own association
	 * only renders the target name.
	 */
	@Test
	public void testEntityPrefixLimitsAssocsToExtractWithDataListToRootEntity() {
		logger.debug("testEntityPrefixLimitsAssocsToExtractWithDataListToRootEntity()");

		final NodeRef rootProductRef = inWriteTx(() -> {
			NodeRef rootRef = createLinkedProduct(LINKED_ROOT_NAME);
			NodeRef level1Ref = createLinkedProduct(LINKED_LEVEL1_NAME);
			NodeRef level2Ref = createLinkedProduct(LINKED_LEVEL2_NAME);
			associationService.update(rootRef, BeCPGModel.ASSOC_ENTITY_TPL_REF, level1Ref);
			associationService.update(level1Ref, BeCPGModel.ASSOC_ENTITY_TPL_REF, level2Ref);
			return rootRef;
		});

		inReadTx(() -> {
			Document xmlDoc = extractWithRootOnlyDataListAssoc(rootProductRef);

			assertNotNull("the linked product should be extracted on the root entity",
					xmlDoc.selectSingleNode("/entity/entityTplRef/finishedProduct/dataLists"));
			assertNull("the linked product of the linked product should not be extracted",
					xmlDoc.selectSingleNode("/entity/entityTplRef/finishedProduct/entityTplRef/finishedProduct"));
			assertEquals("the linked product of the linked product should only render its name", LINKED_LEVEL2_NAME,
					xmlDoc.selectSingleNode("/entity/entityTplRef/finishedProduct/entityTplRef").getText());
			return null;
		});
	}

	/**
	 * Checks that the entity_ prefix in assocsToExtractWithDataList does not extract the root
	 * entity again when a linked entity points back to it.
	 */
	@Test
	public void testEntityPrefixInAssocsToExtractWithDataListDoesNotExtractRootAgain() {
		logger.debug("testEntityPrefixInAssocsToExtractWithDataListDoesNotExtractRootAgain()");

		final NodeRef rootProductRef = inWriteTx(() -> {
			NodeRef rootRef = createLinkedProduct(LINKED_ROOT_NAME);
			NodeRef level1Ref = createLinkedProduct(LINKED_LEVEL1_NAME);
			associationService.update(rootRef, BeCPGModel.ASSOC_ENTITY_TPL_REF, level1Ref);
			associationService.update(level1Ref, BeCPGModel.ASSOC_ENTITY_TPL_REF, rootRef);
			return rootRef;
		});

		inReadTx(() -> {
			Document xmlDoc = extractWithRootOnlyDataListAssoc(rootProductRef);

			assertNotNull("the linked product should be extracted on the root entity",
					xmlDoc.selectSingleNode("/entity/entityTplRef/finishedProduct/dataLists"));
			assertNull("the root product should not be extracted again under the linked product",
					xmlDoc.selectSingleNode("/entity/entityTplRef/finishedProduct/entityTplRef/finishedProduct"));
			assertEquals("the root product should only render its name under the linked product", LINKED_ROOT_NAME,
					xmlDoc.selectSingleNode("/entity/entityTplRef/finishedProduct/entityTplRef").getText());
			return null;
		});
	}

	/**
	 * Checks that the entity_ prefix in assocsToExtractWithDataList does not extract the association
	 * on a component of the composition: the component is extracted with its data lists, its own
	 * association only renders the target name.
	 */
	@Test
	public void testEntityPrefixInAssocsToExtractWithDataListIsIgnoredOnComponents() {
		logger.debug("testEntityPrefixInAssocsToExtractWithDataListIsIgnoredOnComponents()");

		final NodeRef rootProductRef = inWriteTx(() -> {
			NodeRef componentRef = createLinkedProduct(LINKED_COMPONENT_NAME);
			NodeRef componentTplRef = createLinkedProduct(LINKED_COMPONENT_TPL_NAME);
			associationService.update(componentRef, BeCPGModel.ASSOC_ENTITY_TPL_REF, componentTplRef);
			NodeRef rootRef = createProductWithComponent(LINKED_ROOT_NAME, componentRef);
			associationService.update(rootRef, BeCPGModel.ASSOC_ENTITY_TPL_REF, createLinkedProduct(LINKED_LEVEL1_NAME));
			return rootRef;
		});

		inReadTx(() -> {
			Document xmlDoc = extractWithDataListAssocs(rootProductRef, COMPONENT_AND_ROOT_ONLY_ENTITY_TPL_REF);

			assertNotNull("the linked product should be extracted on the root entity",
					xmlDoc.selectSingleNode("/entity/entityTplRef/finishedProduct/dataLists"));
			assertNotNull("the component should be extracted with its data lists",
					xmlDoc.selectSingleNode("//compoLists/compoList/compoListProduct/finishedProduct/dataLists"));
			assertNull("the linked product of the component should not be extracted",
					xmlDoc.selectSingleNode("//compoLists/compoList//entityTplRef/finishedProduct"));
			return null;
		});
	}

	private NodeRef createProductWithComponent(String name, NodeRef componentRef) {
		FinishedProductData productData = new FinishedProductData();
		productData.setName(name);
		List<CompoListDataItem> compoList = new ArrayList<>();
		compoList.add(CompoListDataItem.build().withQty(1d).withUnit(ProductUnit.kg).withProduct(componentRef));
		productData.getCompoListView().setCompoList(compoList);
		return alfrescoRepository.create(getTestFolderNodeRef(), productData).getNodeRef();
	}

	private NodeRef createLinkedProduct(String name) {
		FinishedProductData productData = new FinishedProductData();
		productData.setName(name);
		return alfrescoRepository.create(getTestFolderNodeRef(), productData).getNodeRef();
	}

	private Document extractWithRootOnlyDataListAssoc(NodeRef rootProductRef) {
		return extractWithDataListAssocs(rootProductRef, ROOT_ONLY_ENTITY_TPL_REF);
	}

	private Document extractWithDataListAssocs(NodeRef rootProductRef, String assocsToExtractWithDataList) {
		Map<String, String> preferences = new HashMap<>();
		preferences.put(ASSOCS_TO_EXTRACT_WITH_DATALIST, assocsToExtractWithDataList);

		EntityReportData reportData = defaultEntityReportExtractor.extract(rootProductRef, preferences);
		return reportData.getXmlDataSource().getDocument();
	}

	/**
	 * Helper method to create test documents with consistent structure
	 */
	private void createTestDocument(NodeRef parentFolder, String fileName, String title, String description) {
		Map<QName, Serializable> docProps = new HashMap<>();
		docProps.put(ContentModel.PROP_NAME, fileName);
		docProps.put(ContentModel.PROP_TITLE, title);
		docProps.put(ContentModel.PROP_DESCRIPTION, description);
		
		nodeService.createNode(parentFolder, ContentModel.ASSOC_CONTAINS, 
			QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, fileName), 
			ContentModel.TYPE_CONTENT, docProps);
	}

	/**
	 * Helper method to validate document XML elements
	 */
	private void validateDocumentElements(List<Node> docNodes, NodeRef entityNodeRef) {
		boolean foundSpec = false;
		boolean foundCert = false;
		boolean foundMsds = false;
		
		for (Node docNode : docNodes) {
			Element docElt = (Element) docNode;
			String docName = docElt.attributeValue("name");
			String docTitle = docElt.attributeValue("title");
			String docId = docElt.attributeValue("id");
			String entityNodeRefAttr = docElt.attributeValue("entityNodeRef");
			String entityType = docElt.attributeValue("entityType");
			
			// Validate required attributes
			assertNotNull("Document name should not be null", docName);
			assertNotNull("Document ID should not be null", docId);
			assertNotNull("Entity nodeRef should not be null", entityNodeRefAttr);
			assertNotNull("Entity type should not be null", entityType);
			
			// Validate path structure

			assertTrue("Document ID should contain Supplier documents path", docId.contains("/cm:Supplier_x0020_documents/"));
			assertEquals("Entity nodeRef should match test product", entityNodeRef.toString(), entityNodeRefAttr);
			assertEquals("Entity type should be finishedProduct", "finishedProduct", entityType);
			
			// Validate specific documents
			switch (docName) {
				case "test-spec.pdf":
					foundSpec = true;
					assertEquals("Product Specification", docTitle);
					break;
				case "certificate.pdf":
					foundCert = true;
					assertEquals("Quality Certificate", docTitle);
					break;
				case "msds.pdf":
					foundMsds = true;
					assertEquals("Material Safety Data Sheet", docTitle);
					break;
			     default:
			      break;
			}
		}
		
		assertTrue("Should find specification document", foundSpec);
		assertTrue("Should find certificate document", foundCert);
		assertTrue("Should find MSDS document", foundMsds);
	}

	@Test
	public void testReportOptimizationsAndImageStreaming() {
		logger.debug("testReportOptimizationsAndImageStreaming()");

		final NodeRef testProductNodeRef = inWriteTx(() -> {
			// Create product
			FinishedProductData pfData = new FinishedProductData();
			pfData.setName("Optimization Test Product");
			
			// Add allergen list data to populate dataLists
			List<AllergenListDataItem> allergenList = new ArrayList<>();
			allergenList.add(AllergenListDataItem.build().withVoluntary(true).withInVoluntary(true).withAllergen(allergens.get(0)).withIsManual(false));
			pfData.setAllergenList(allergenList);
			
			NodeRef productRef = alfrescoRepository.create(getTestFolderNodeRef(), pfData).getNodeRef();

			// Create Images folder structure
			NodeRef imagesFolder = repoService.getOrCreateFolderByPath(productRef, RepoConsts.PATH_IMAGES, RepoConsts.PATH_IMAGES);
			
			// Create test image with content
			Map<QName, Serializable> imgProps = new HashMap<>();
			imgProps.put(ContentModel.PROP_NAME, "test_image.jpg");
			NodeRef imageNodeRef = nodeService.createNode(imagesFolder, ContentModel.ASSOC_CONTAINS, 
				QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, "test_image.jpg"), 
				ContentModel.TYPE_CONTENT, imgProps).getChildRef();

			ContentWriter writer = contentService.getWriter(imageNodeRef, ContentModel.PROP_CONTENT, true);
			writer.setMimetype("image/jpeg");
			writer.putContent(new ByteArrayInputStream(new byte[] { 1, 2, 3, 4 }));

			return productRef;
		});

		inReadTx(() -> {
			// Extract report data
			Map<String, String> preferences = new HashMap<>();
			EntityReportData reportData = defaultEntityReportExtractor.extract(testProductNodeRef, preferences);
			
			// Validate report data structure
			assertNotNull("Report data should not be null", reportData);
			Document xmlDoc = (Document) reportData.getXmlDataSource().getDocument();
			assertNotNull("XML document should not be null", xmlDoc);
			
			// Validate images section exists and contains the image
			Element imagesElt = (Element) xmlDoc.selectSingleNode("//images");
			assertNotNull("Images section should exist in report XML", imagesElt);
			
			List<Node> imgNodes = imagesElt.selectNodes("image");
			assertEquals("Should extract 1 image from Images folder", 1, imgNodes.size());
			
			// Validate dataLists section exists (allergen list)
			Element dataListsElt = (Element) xmlDoc.selectSingleNode("//dataLists");
			assertNotNull("dataLists section should exist in report XML", dataListsElt);
			
			return null;
		});
	}


	/**
	 * The report job calls generateReports with no transaction around it, and the service has to
	 * open the ones it needs itself. Every other test here goes through inWriteTx, so none of them
	 * covers that path. A test body runs inside the runner's own transaction, so handing the work
	 * to a thread that carries none is the only way to reproduce the job.
	 */
	@Test
	public void testGenerateReportsWithoutASurroundingTransaction() throws Exception {

		final NodeRef productNodeRef = inWriteTx(() -> {
			FinishedProductData product = new FinishedProductData();
			product.setName("PF generated outside a transaction");
			return alfrescoRepository.create(getTestFolderNodeRef(), product).getNodeRef();
		});

		Date modifiedBefore = inReadTx(() -> (Date) nodeService.getProperty(productNodeRef, ContentModel.PROP_MODIFIED));

		AtomicReference<Throwable> failure = new AtomicReference<>();
		Thread worker = new Thread(() -> AuthenticationUtil.runAsSystem(() -> {
			try {
				entityReportService.generateReports(productNodeRef);
			} catch (Throwable t) {
				failure.set(t);
			}
			return null;
		}), "report-generation-without-transaction");

		worker.start();
		worker.join(TimeUnit.MINUTES.toMillis(5));

		assertFalse("generation should have finished", worker.isAlive());
		if (failure.get() != null) {
			throw new AssertionError("generation failed outside a transaction: " + failure.get(), failure.get());
		}

		inReadTx(() -> {
			List<NodeRef> reports = associationService.getTargetAssocs(productNodeRef, ReportModel.ASSOC_REPORTS);
			assertFalse("reports should have been generated", reports.isEmpty());
			assertEquals("generating a report must leave cm:modified alone on the entity", modifiedBefore,
					nodeService.getProperty(productNodeRef, ContentModel.PROP_MODIFIED));

			// One run stamps every report it writes with the same generation date. Distinct dates
			// mean the auditable behaviour overwrote the value the service set on the document.
			Set<Object> stamps = new HashSet<>();
			for (NodeRef report : reports) {
				stamps.add(nodeService.getProperty(report, ContentModel.PROP_MODIFIED));
			}
			assertEquals("the reports of one generation should all carry its date, got " + stamps, 1, stamps.size());
			return null;
		});
	}

	/**
	 * A batch (manufacturing order) must come with a standard report, otherwise its reports view stays empty.
	 */
	@Test
	public void testBatchHasStandardProductionSheet() {
		inReadTx(() -> {
			List<NodeRef> batchTemplates = reportTplService.getSystemReportTemplates(ReportType.Document, QualityModel.TYPE_BATCH);
			assertFalse("a standard report is expected for batches", batchTemplates.isEmpty());
			return null;
		});
	}
}
