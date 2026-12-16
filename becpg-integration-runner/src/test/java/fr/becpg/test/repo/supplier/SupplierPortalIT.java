package fr.becpg.test.repo.supplier;

import static org.junit.Assert.assertThrows;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.forum.CommentService;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.repo.security.permissions.AccessDeniedException;
import org.alfresco.repo.transaction.RetryingTransactionHelper.RetryingTransactionCallback;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.security.AuthorityType;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.cmr.site.SiteInfo;
import org.alfresco.service.cmr.site.SiteService;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.extensions.surf.util.I18NUtil;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.model.ProjectModel;
import fr.becpg.model.ReportModel;
import fr.becpg.model.SystemGroup;
import fr.becpg.repo.admin.SupplierPortalInitRepoVisitor;
import fr.becpg.repo.authentication.UserAlreadyExistsException;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.AuthorityHelper;
import fr.becpg.repo.helper.TranslateHelper;
import fr.becpg.repo.jscript.SupplierPortalHelper;
import fr.becpg.repo.product.data.RawMaterialData;
import fr.becpg.repo.project.ProjectService;
import fr.becpg.repo.product.data.SupplierData;
import fr.becpg.repo.project.data.ProjectData;
import fr.becpg.repo.project.data.projectList.DeliverableListDataItem;
import fr.becpg.repo.project.data.projectList.DeliverableState;
import fr.becpg.repo.project.data.projectList.TaskListDataItem;
import fr.becpg.repo.project.data.projectList.TaskState;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.signature.SignatureProjectHelper;
import fr.becpg.repo.supplier.SupplierPortalService;
import fr.becpg.test.BeCPGPLMTestHelper;
import fr.becpg.test.PLMBaseTestCase;

public class SupplierPortalIT extends PLMBaseTestCase {

	// Constants
	private static final String TEST_SUPPLIER_NAME = "Junit Supplier test";
	private static final String TEST_SUPPLIER_PLANT_NAME = "Junit Supplier Plant test";
	private static final String TEST_SUPPLIER_EMAIL = "sample-supplier@becpg.fr";
	private static final String TEST_SUPPLIER_FIRST_NAME = "Junit";
	private static final String TEST_SUPPLIER_LAST_NAME = "Supplier";
	private static final String TEST_RAW_MATERIAL_NAME = "Junit Supplier portal MP test";
	private static final String TEST_INTERNAL_SUPPLIER_NAME = "Junit Supplier internal account test";
	private static final String TEST_INTERNAL_USER_NAME = "supplierPortalInternalUser";
	private static final String SUPPLIER_GROUP_PREFIX = "EXTERNAL_SUPPLIER_";
	private static final String TEST_EXTERNAL_SUPPLIER_NAME = "Junit Supplier external account test";
	private static final String TEST_EXTERNAL_SUPPLIER_EMAIL = "removed-supplier@becpg.fr";
	private static final String TEST_COMMENT_SUPPLIER_NAME = "Junit Supplier comment test";
	private static final String TEST_COMMENT_SUPPLIER_PLANT_NAME = "Junit Supplier comment plant test";
	private static final String SUPPLIER_COMMENT = "Supplier comment";
	private static final String UPDATED_SUPPLIER_COMMENT = "Updated supplier comment";
	private static final String TEST_CONCURRENT_SUPPLIER_NAME = "Junit Supplier concurrent project test";
	private static final String TEST_CONCURRENT_SUPPLIER_PLANT_NAME = "Junit Supplier concurrent project plant test";
	private static final String TEST_UPDATE_REQUEST_SUPPLIER_NAME = "Junit Supplier update request test";
	private static final String TEST_UPDATE_REQUEST_SUPPLIER_PLANT_NAME = "Junit Supplier update request plant test";
	private static final String TEST_UPDATE_REQUEST_OTHER_SUPPLIER_NAME = "Junit Supplier update request other test";

	@Autowired
	private SupplierPortalService supplierPortalService;

	@Autowired
	private AlfrescoRepository<RepositoryEntity> alfrescoRepository;

	@Autowired
	private AssociationService associationService;

	@Autowired
	private SiteService siteService;

	@Autowired
	private SignatureProjectHelper signatureProjectHelper;

	@Autowired
	private CommentService commentService;

	@Autowired
	private ProjectService projectService;

	@Test
	public void testOpenSupplierProjectIsFoundFromTheOriginalEntity() {
		NodeRef supplierNodeRef = createSupplier(TEST_CONCURRENT_SUPPLIER_NAME);
		NodeRef supplierAccountNodeRef = createSupplierAccount(supplierNodeRef, createSupplier(TEST_CONCURRENT_SUPPLIER_PLANT_NAME));
		NodeRef rawMaterialNodeRef = createRawMaterial(supplierNodeRef);

		assertNull("A product without project has no open supplier project",
				inReadTx(() -> supplierPortalService.findOpenSupplierProject(rawMaterialNodeRef)));

		createSupplierProject(rawMaterialNodeRef, supplierAccountNodeRef);

		assertNotNull("The project works on a branch, it must still be found from the original",
				inReadTx(() -> supplierPortalService.findOpenSupplierProject(rawMaterialNodeRef)));
	}

	@Test
	public void testSupplierAccountCanRequestTheUpdateOfItsSheetOnce() {
		NodeRef supplierNodeRef = createSupplier(TEST_UPDATE_REQUEST_SUPPLIER_NAME);
		NodeRef supplierAccountNodeRef = createSupplierAccount(supplierNodeRef, createSupplier(TEST_UPDATE_REQUEST_SUPPLIER_PLANT_NAME));
		// `createSupplierAccount` does not link an account that already exists: link it here.
		inWriteTx(() -> {
			associationService.update(supplierNodeRef, PLMModel.ASSOC_SUPPLIER_ACCOUNTS, Arrays.asList(supplierAccountNodeRef));
			return null;
		});
		NodeRef rawMaterialNodeRef = createRawMaterial(supplierNodeRef);

		NodeRef templateNodeRef = openTemplateToSuppliers();
		NodeRef projectNodeRef = inWriteTxAs(TEST_SUPPLIER_EMAIL,
				() -> supplierPortalService.requestSupplierUpdate(rawMaterialNodeRef, templateNodeRef, "New production site"));

		assertNotNull("The request starts a supplier project", projectNodeRef);
		assertTrue("The project carries the supplier's reason", inReadTx(() -> String.valueOf(
				nodeService.getProperty(projectNodeRef, ContentModel.PROP_DESCRIPTION)).contains("New production site")));
		assertThrows("A second request while the first is open is refused", IllegalStateException.class,
				() -> inWriteTxAs(TEST_SUPPLIER_EMAIL, () -> supplierPortalService.requestSupplierUpdate(rawMaterialNodeRef, templateNodeRef, "Again")));
	}

	@Test
	public void testUpdateRequestIsRefusedToAnAccountOfAnotherSupplier() {
		NodeRef supplierNodeRef = createSupplier(TEST_UPDATE_REQUEST_OTHER_SUPPLIER_NAME);
		NodeRef rawMaterialNodeRef = createRawMaterial(supplierNodeRef);
		createSupplierAccount(createSupplier(TEST_UPDATE_REQUEST_SUPPLIER_NAME), createSupplier(TEST_UPDATE_REQUEST_SUPPLIER_PLANT_NAME));

		NodeRef templateNodeRef = openTemplateToSuppliers();
		assertThrows(AccessDeniedException.class, () -> inWriteTxAs(TEST_SUPPLIER_EMAIL,
				() -> supplierPortalService.requestSupplierUpdate(rawMaterialNodeRef, templateNodeRef, "Not mine")));
	}

	@Test
	public void testOnlyTemplatesReadableByExternalUsersAreOpenToSuppliers() {
		NodeRef templateNodeRef = getSupplierProjectTemplate();
		inWriteTx(() -> {
			permissionService.deletePermission(templateNodeRef, PermissionService.GROUP_PREFIX + SystemGroup.ExternalUser, PermissionService.CONSUMER);
			return null;
		});
		assertFalse("Without the permission, the template is not offered",
				inReadTx(() -> supplierPortalService.findSupplierProjectTemplates().contains(templateNodeRef)));

		openTemplateToSuppliers();
		assertTrue("Consumer for GROUP_ExternalUser opens it",
				inReadTx(() -> supplierPortalService.findSupplierProjectTemplates().contains(templateNodeRef)));
	}

	/** The configuration an administrator does: Consumer for GROUP_ExternalUser on the template. */
	private NodeRef openTemplateToSuppliers() {
		NodeRef templateNodeRef = getSupplierProjectTemplate();
		inWriteTx(() -> {
			permissionService.setPermission(templateNodeRef, PermissionService.GROUP_PREFIX + SystemGroup.ExternalUser, PermissionService.CONSUMER, true);
			return null;
		});
		return templateNodeRef;
	}

	@Test
	public void testSecondSupplierProjectIsRefusedWhileOneIsOpen() {
		NodeRef supplierNodeRef = createSupplier(TEST_CONCURRENT_SUPPLIER_NAME);
		NodeRef supplierAccountNodeRef = createSupplierAccount(supplierNodeRef, createSupplier(TEST_CONCURRENT_SUPPLIER_PLANT_NAME));
		NodeRef rawMaterialNodeRef = createRawMaterial(supplierNodeRef);
		createSupplierProject(rawMaterialNodeRef, supplierAccountNodeRef);

		assertThrows(IllegalStateException.class, () -> createSupplierProject(rawMaterialNodeRef, supplierAccountNodeRef));
	}

	@Test
	public void testSupplierPortal() {
		// Setup test data
		NodeRef supplierNodeRef = createSupplier(TEST_SUPPLIER_NAME);
		NodeRef supplierNodeRef2 = createSupplier(TEST_SUPPLIER_PLANT_NAME);
		NodeRef supplierAccountNodeRef = createSupplierAccount(supplierNodeRef, supplierNodeRef2);
		NodeRef supplierRMNodeRef = createRawMaterial(supplierNodeRef);

		// Create projects
		NodeRef projectNodeRef = createSupplierProject(supplierRMNodeRef, supplierAccountNodeRef);
		NodeRef projectNodeRef2 = createSupplierProject(supplierNodeRef, supplierAccountNodeRef);
		NodeRef projectNodeRef3 = createSupplierProject(supplierNodeRef2, supplierAccountNodeRef);

		// Verify initial setup
		verifyInitialSetup(supplierNodeRef, supplierRMNodeRef);

		// Test project workflow
		testProjectWorkflow(projectNodeRef);
		testProjectWorkflow(projectNodeRef2);
		testProjectWorkflow(projectNodeRef3);
	}

	@Test
	public void testInternalAccountStaysEnabledWhenRemovedFromSupplier() {
		NodeRef supplierNodeRef = createSupplier(TEST_INTERNAL_SUPPLIER_NAME);
		deletePersonIfExists(TEST_INTERNAL_USER_NAME);
		NodeRef internalUserNodeRef = inWriteTx(() -> BeCPGPLMTestHelper.createUser(TEST_INTERNAL_USER_NAME));

		addThenRemoveSupplierAccount(supplierNodeRef, internalUserNodeRef);

		assertTrue("An internal account removed from a supplier should stay enabled",
				inReadTx(() -> AuthorityHelper.isAccountEnabled(TEST_INTERNAL_USER_NAME)));
	}

	@Test
	public void testExternalAccountIsDisabledWhenRemovedFromSupplier() {
		NodeRef supplierNodeRef = createSupplier(TEST_EXTERNAL_SUPPLIER_NAME);
		deletePersonIfExists(TEST_EXTERNAL_SUPPLIER_EMAIL);
		NodeRef externalUserNodeRef = inWriteTx(() -> supplierPortalService.createExternalUser(TEST_EXTERNAL_SUPPLIER_EMAIL,
				TEST_SUPPLIER_FIRST_NAME, TEST_SUPPLIER_LAST_NAME, false, null));

		addThenRemoveSupplierAccount(supplierNodeRef, externalUserNodeRef);

		assertFalse("An external account removed from its last supplier should be disabled",
				inReadTx(() -> AuthorityHelper.isAccountEnabled(TEST_EXTERNAL_SUPPLIER_EMAIL)));
	}

	@Test
	public void testSupplierCanModifyEntityCommentOnlyUntilProjectFormulation() {
		NodeRef supplierNodeRef = createSupplier(TEST_COMMENT_SUPPLIER_NAME);
		NodeRef supplierAccountNodeRef = createSupplierAccount(supplierNodeRef, createSupplier(TEST_COMMENT_SUPPLIER_PLANT_NAME));
		NodeRef rawMaterialNodeRef = createRawMaterial(supplierNodeRef);
		NodeRef projectNodeRef = createSupplierProject(rawMaterialNodeRef, supplierAccountNodeRef);
		NodeRef projectEntityNodeRef = inWriteTx(() -> {
			NodeRef entityNodeRef = ((ProjectData) alfrescoRepository.findOne(projectNodeRef)).getEntities().get(0);
			permissionService.setPermission(entityNodeRef, TEST_SUPPLIER_EMAIL, PermissionService.COORDINATOR, true);
			return entityNodeRef;
		});

		NodeRef commentNodeRef = inWriteTxAs(TEST_SUPPLIER_EMAIL,
				() -> commentService.createComment(projectEntityNodeRef, "", SUPPLIER_COMMENT, false));
		updateCommentAsSupplier(commentNodeRef);

		inWriteTx(() -> {
			projectService.formulate(projectNodeRef);
			return null;
		});
		assertThrows(AccessDeniedException.class, () -> updateCommentAsSupplier(commentNodeRef));
	}

	private void updateCommentAsSupplier(NodeRef commentNodeRef) {
		inWriteTxAs(TEST_SUPPLIER_EMAIL, () -> {
			commentService.updateComment(commentNodeRef, "", UPDATED_SUPPLIER_COMMENT);
			return null;
		});
	}

	private void deletePersonIfExists(String userName) {
		inWriteTx(() -> {
			if (personService.personExists(userName)) {
				personService.deletePerson(userName);
			}
			return null;
		});
	}

	private void addThenRemoveSupplierAccount(NodeRef supplierNodeRef, NodeRef accountNodeRef) {
		inWriteTx(() -> {
			associationService.update(supplierNodeRef, PLMModel.ASSOC_SUPPLIER_ACCOUNTS, Arrays.asList(accountNodeRef));
			return null;
		});
		inWriteTx(() -> {
			associationService.update(supplierNodeRef, PLMModel.ASSOC_SUPPLIER_ACCOUNTS, Collections.emptyList());
			return null;
		});
	}

	private NodeRef createSupplier(String supplierName) {
		return inWriteTx(() -> {
			SupplierData supplier = new SupplierData();
			supplier.setName(supplierName);
			supplier.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(supplier).getNodeRef();
		});
	}

	private NodeRef createSupplierAccount(NodeRef supplierNodeRef, NodeRef supplierNodeRef2) {
		return inWriteTx(() -> {
			try {
				NodeRef personNodeRef = supplierPortalService.createExternalUser(TEST_SUPPLIER_EMAIL, TEST_SUPPLIER_FIRST_NAME,
						TEST_SUPPLIER_LAST_NAME, false, null);

				associationService.update(supplierNodeRef, PLMModel.ASSOC_SUPPLIER_ACCOUNTS, Arrays.asList(personNodeRef));
				associationService.update(supplierNodeRef2, BeCPGModel.ASSOC_PARENT_ENTITY, Arrays.asList(supplierNodeRef));
				return personNodeRef;
			} catch (UserAlreadyExistsException e) {
				return personService.getPerson(TEST_SUPPLIER_EMAIL);
			}

		});
	}

	private NodeRef createRawMaterial(NodeRef supplierNodeRef) {
		return inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName(TEST_RAW_MATERIAL_NAME);
			rawMaterial.setSuppliers(Arrays.asList(supplierNodeRef));
			rawMaterial.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(rawMaterial).getNodeRef();
		});
	}

	private NodeRef createSupplierProject(NodeRef entityNodeRef, NodeRef supplierAccountNodeRef) {
		return inWriteTx(() -> {
			NodeRef templateNodeRef = getSupplierProjectTemplate();
			return supplierPortalService.createSupplierProject(entityNodeRef, templateNodeRef, Arrays.asList(supplierAccountNodeRef));
		});
	}

	private NodeRef getSupplierProjectTemplate() {
		return BeCPGQueryBuilder.createQuery().ofType(ProjectModel.TYPE_PROJECT).withAspect(BeCPGModel.ASPECT_ENTITY_TPL)
				.withAspect(PLMModel.ASPECT_SUPPLIERS)
				.andPropEquals(ContentModel.PROP_NAME, I18NUtil.getMessage(SupplierPortalInitRepoVisitor.SUPPLIER_PJT_TPL_NAME)).inDB().singleValue();
	}

	private void verifyInitialSetup(NodeRef supplierNodeRef, NodeRef supplierRMNodeRef) {
		inWriteTx(() -> {
			verifyUserAuthorities();
			verifySupplierGroupMembers(supplierNodeRef);
			verifySupplierNodeRefs(supplierNodeRef, supplierRMNodeRef);
			verifySiteInfo(supplierNodeRef);
			return true;
		});
	}

	private void verifyUserAuthorities() {
		assertTrue("User should have external user authority", authorityService.getAuthoritiesForUser(TEST_SUPPLIER_EMAIL)
				.contains(PermissionService.GROUP_PREFIX + SystemGroup.ExternalUser.toString()));
	}

	private void verifySupplierGroupMembers(NodeRef supplierNodeRef) {
		String supplierGroup = PermissionService.GROUP_PREFIX + SUPPLIER_GROUP_PREFIX + nodeService.getProperty(supplierNodeRef, BeCPGModel.PROP_CODE);
		Set<String> members = authorityService.getContainedAuthorities(AuthorityType.USER, supplierGroup, true);
		assertTrue("Supplier account should be in the supplier group", members.contains(TEST_SUPPLIER_EMAIL));
		assertFalse("Administrator should not be in the supplier group", members.contains(AuthenticationUtil.getAdminUserName()));
	}

	private void verifySupplierNodeRefs(NodeRef supplierNodeRef, NodeRef supplierRMNodeRef) {
		assertEquals("Supplier node ref should match", supplierPortalService.getSupplierNodeRef(supplierNodeRef), supplierNodeRef);
		assertEquals("Raw material supplier node ref should match", supplierPortalService.getSupplierNodeRef(supplierRMNodeRef), supplierNodeRef);
	}

	private void verifySiteInfo(NodeRef supplierNodeRef) {
		SiteInfo siteInfo = siteService.getSite(supplierNodeRef);
		assertNotNull("Site info should not be null", siteInfo);
		assertEquals("Site short name should match", SupplierPortalHelper.SUPPLIER_SITE_ID, siteInfo.getShortName());
	}

	private void testProjectWorkflow(NodeRef projectNodeRef) {
		// Complete referencing task
		ProjectData project = completeInProgressTask(projectNodeRef);
		verifyProjectState(project, "completing referencing task", 7, 0, 4, 1);

		// Reject validation task
		project = rejectInProgressTask(projectNodeRef);
		verifyProjectState(project, "rejecting validation task",  7, 1, 5, 1);

		// Complete referencing task again after rejection
		project = completeInProgressTask(projectNodeRef);
		verifyProjectState(project, "completing referencing task again after rejection", 7, 0, 4, 1);

		project = completeInProgressTask(projectNodeRef);
		verifyProjectState(project, "completing validation task ", 7, 2, 1, 1);

		project = completeInProgressTask(projectNodeRef);
		verifyProjectState(project, "completing signature task ", 7, 1, 0, 1);


		// Complete validation task
		project = completeInProgressTask(projectNodeRef);
		verifyFinalProjectState(project, projectNodeRef);
	}

	private ProjectData completeInProgressTask(NodeRef projectNodeRef) {
		return updateTaskState(projectNodeRef, TaskState.Completed);
	}

	private ProjectData rejectInProgressTask(NodeRef projectNodeRef) {
		return updateTaskState(projectNodeRef, TaskState.Refused);
	}

	private ProjectData updateTaskState(NodeRef projectNodeRef, TaskState newState) {
		return inWriteTx(() -> {
			ProjectData proj = (ProjectData) alfrescoRepository.findOne(projectNodeRef);

			for (TaskListDataItem task : proj.getTaskList()) {
				if (TaskState.InProgress.equals(task.getTaskState())) {
					task.setTaskState(newState);
					break;
				}
			}

			return (ProjectData) alfrescoRepository.save(proj);
		});
	}

	private void verifyFinalProjectState(ProjectData project, NodeRef projectNodeRef) {
		inReadTx(() -> {
			verifyProjectState(project, "completing validation task", 7, 0, 0, 1);
			verifyCleanupWorked(projectNodeRef);
			return null;
		});
	}

	private void verifyCleanupWorked(NodeRef projectNodeRef) {
		NodeRef projectEntityNodeRef = associationService.getTargetAssoc(projectNodeRef, ProjectModel.ASSOC_PROJECT_ENTITY);
		String supplierDocumentsName = TranslateHelper.getTranslatedPath("SupplierDocuments");
		NodeRef supplierDocumentsNodeRef = nodeService.getChildByName(projectEntityNodeRef, ContentModel.ASSOC_CONTAINS, supplierDocumentsName);

		List<NodeRef> allDocs = associationService.getChildAssocs(supplierDocumentsNodeRef, ContentModel.ASSOC_CONTAINS);
		long reportCount = allDocs.stream().filter(doc -> nodeService.hasAspect(doc, ReportModel.ASPECT_REPORT_TEMPLATES) && !nodeService.hasAspect(doc,ContentModel.ASPECT_WORKING_COPY)).count();

		assertEquals("Should have exactly one report after cleanup and re-creation", 1, reportCount);
	}

	private void verifyProjectState(ProjectData project, String testName, int expectedDeliverables, int expectedInProgress, int expectedPlanned,
			int expectedReports) {

		inReadTx(() -> {
			verifyReports(project, testName, expectedReports);
			verifyDeliverables(project, testName, expectedDeliverables, expectedInProgress, expectedPlanned);
			return null;
		});
	}

	private void verifyReports(ProjectData project, String testName, int expectedReports) {
			Map<NodeRef, List<DeliverableListDataItem>> deliverableByDocuments = signatureProjectHelper.getDeliverableByDocuments(project);
	
			List<NodeRef> reports = deliverableByDocuments.keySet().stream()
					.filter(doc -> nodeService.exists(doc) && nodeService.hasAspect(doc, ReportModel.ASPECT_REPORT_TEMPLATES))
					.toList();
	
			assertNotNull("Reports should not be null for " + testName, reports);
			assertEquals("Expected " + expectedReports + " reports for " + testName, expectedReports, reports.size());
		}

	private void verifyDeliverables(ProjectData project, String testName, int expectedDeliverables, int expectedInProgress, int expectedPlanned) {

		DeliverableStats stats = calculateDeliverableStats(project);

		assertEquals("Expected " + expectedDeliverables + " deliverables for " + testName, expectedDeliverables, stats.totalDeliverables);
		assertEquals("Expected " + expectedInProgress + " in-progress deliverables for " + testName, expectedInProgress, stats.inProgress);
		assertEquals("Expected " + expectedPlanned + " planned deliverables for " + testName, expectedPlanned, stats.planned);
	}

	private DeliverableStats calculateDeliverableStats(ProjectData project) {
		int totalDeliverables = 0;
		int inProgress = 0;
		int planned = 0;

		for (DeliverableListDataItem del : project.getDeliverableList()) {
				totalDeliverables++;
				if (DeliverableState.InProgress.equals(del.getState())) {
					inProgress++;
				} else if (DeliverableState.Planned.equals(del.getState())) {
					planned++;
				}
		}

		return new DeliverableStats(totalDeliverables, inProgress, planned);
	}

	private static class DeliverableStats {
		final int totalDeliverables;
		final int inProgress;
		final int planned;

		DeliverableStats(int totalDeliverables, int inProgress, int planned) {
			this.totalDeliverables = totalDeliverables;
			this.inProgress = inProgress;
			this.planned = planned;
		}
	}

	/**
	 * Runs a write transaction as a user logged in, the identity Alfresco records as the creator of a node.
	 *
	 * @param userName the user to log in
	 * @param callback the work to run
	 * @return the work result
	 */
	private <T> T inWriteTxAs(String userName, RetryingTransactionCallback<T> callback) {
		String previousUser = AuthenticationUtil.getFullyAuthenticatedUser();
		AuthenticationUtil.setFullyAuthenticatedUser(userName);
		try {
			return inWriteTx(callback);
		} finally {
			AuthenticationUtil.setFullyAuthenticatedUser(previousUser);
		}
	}
}
