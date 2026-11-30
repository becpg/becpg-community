package fr.becpg.test.repo.activity;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.forum.CommentService;
import org.alfresco.repo.node.archive.NodeArchiveService;
import org.alfresco.repo.node.archive.RestoreNodeReport;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.StoreRef;
import org.alfresco.service.cmr.version.VersionType;
import org.alfresco.service.namespace.QName;
import org.alfresco.service.namespace.NamespaceService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONException;
import org.junit.Assert;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.EntityListState;
import fr.becpg.model.PLMModel;
import fr.becpg.model.SystemState;
import fr.becpg.repo.activity.EntityActivityService;
import fr.becpg.repo.activity.data.ActivityEvent;
import fr.becpg.repo.activity.data.ActivityListDataItem;
import fr.becpg.repo.activity.data.ActivityType;
import fr.becpg.repo.activity.helper.AuditActivityHelper;
import fr.becpg.repo.audit.model.AuditQuery;
import fr.becpg.repo.audit.model.AuditType;
import fr.becpg.repo.audit.plugin.impl.ActivityAuditPlugin;
import fr.becpg.repo.audit.service.BeCPGAuditService;
import fr.becpg.repo.entity.EntityService;
import fr.becpg.repo.entity.version.EntityVersionService;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.LocalSemiFinishedProductData;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;
import fr.becpg.test.repo.product.AbstractFinishedProductTest;

public class PlmActivityServiceIT extends AbstractFinishedProductTest {

	private static Log logger = LogFactory.getLog(PlmActivityServiceIT.class);
	protected static final String COMMENT_TITLE_TEXT = "Comment subject";
	protected static final String COMMENT_DATA_TEXT = "Comment body just for test";

	@Autowired
	protected AlfrescoRepository<RepositoryEntity> alfrescoRepository;

	@Autowired
	protected EntityActivityService entityActivityService;

	@Autowired
	protected CommentService commentService;

	@Autowired
	private EntityVersionService entityVersionService;

	@Autowired
	private NodeArchiveService nodeArchiveService;
	
	@Autowired
	protected BeCPGAuditService beCPGAuditService;

	@Autowired
	private EntityService entityService;

	private static final String VALIDATION_TRANSITION = "ToValidate>Valid";

	private static final String REOPENING_TRANSITION = "Valid>ToValidate";

	private static final String TRANSITION_SEPARATOR = ">";

	private static final String BEFORE_STATE = "beforeState";

	private static final String AFTER_STATE = "afterState";

	private static final String TITLE = "title";

	private static final String TITLED_VIEW_NAME = "View-titled";

	private static final String UNTITLED_VIEW_NAME = "View-untitled";

	private static final String VIEW_TITLE = "Reports";

	protected NodeRef getActivityList(NodeRef productNodeRef) {
		NodeRef listNodeRef = null;
		NodeRef listContainerNodeRef = entityListDAO.getListContainer(productNodeRef);
		if (listContainerNodeRef != null) {
			listNodeRef = entityListDAO.getList(listContainerNodeRef, BeCPGModel.TYPE_ACTIVITY_LIST);
		}
		return listNodeRef;

	}

	protected List<ActivityListDataItem> getActivities(NodeRef entityNodeRef, Map<String, Boolean> sortMap) {
		AuditQuery auditFilter = AuditQuery.createQuery().sortBy(ActivityAuditPlugin.PROP_CM_CREATED)
				.filter(ActivityAuditPlugin.ENTITY_NODEREF, entityNodeRef.toString());

		return transactionService.getRetryingTransactionHelper().doInTransaction(
				() -> beCPGAuditService.listAuditEntries(AuditType.ACTIVITY, auditFilter).stream()
						.map(json -> AuditActivityHelper.parseActivity(json)).collect(Collectors.toList()),
				false, true);

	}

	protected List<ActivityListDataItem> getActivityListDataItems(NodeRef entityNodeRef) {
			
		return transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			
			AuditQuery auditFilter = AuditQuery.createQuery().asc(false).dbAsc(false)
					.sortBy(ActivityAuditPlugin.PROP_CM_CREATED).filter("entityNodeRef", entityNodeRef.toString());

			return beCPGAuditService.listAuditEntries(AuditType.ACTIVITY, auditFilter).stream().map(json -> AuditActivityHelper.parseActivity(json)).collect(Collectors.toList());
			
		}, false,true);
	}

	private NodeRef createFinishedProduct() {
		// Create finished composite product with ActivityList
		return transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			// Create product
			FinishedProductData productData = new FinishedProductData();
			productData.setParentNodeRef(getTestFolderNodeRef());
			productData.setName("finished-product");
			alfrescoRepository.save(productData);
			// Add Activity List to product
			NodeRef listContainerNodeRef = entityListDAO.getListContainer(productData.getNodeRef());
			entityListDAO.createList(listContainerNodeRef, BeCPGModel.TYPE_ACTIVITY_LIST);

			return productData.getNodeRef();

		}, false, true);
	}

	@Test
	public void checkEntityCommentActivity() {

		NodeRef finishedProductNodeRef = createFinishedProduct();

		// Check if just one activity was created
		assertEquals("Check if No Activity", 1, getActivities(finishedProductNodeRef, null).size());

		// Add comment to finished product
		NodeRef commentOnFinishedProductNodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			NodeRef commentNodeRef = commentService.createComment(finishedProductNodeRef, COMMENT_TITLE_TEXT, COMMENT_DATA_TEXT, false);
			return commentNodeRef;
		}, false, true);

		// Check if comment activity was created
		assertEquals("Activity 3: comment creation", 2, getActivities(finishedProductNodeRef, null).size());

		// Update comment on finished product
		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			commentService.updateComment(commentOnFinishedProductNodeRef, COMMENT_TITLE_TEXT, COMMENT_DATA_TEXT);
			return null;
		}, false, true);

		// Check if comment activity was updated
		assertEquals("Activity 4: update comment", 3, getActivities(finishedProductNodeRef, null).size());

		// Delete finished product comment
		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			commentService.deleteComment(commentOnFinishedProductNodeRef);
			return null;
		}, false, true);

		// Check if comment activity was deleted
		Assert.assertEquals("Activity 5: delete comment", 4, getActivities(finishedProductNodeRef, null).size());

	}

	@Test
	public void checkEntityVersionActivity() {

		AuthenticationUtil.setAdminUserAsFullyAuthenticatedUser();

		final NodeRef productNodeRef = createFinishedProduct();

		// Check if No Activity was created
		assertEquals("Check create Activity", 1, getActivities(productNodeRef, null).size());

		if (!nodeService.hasAspect(productNodeRef, ContentModel.ASPECT_VERSIONABLE)) {
			transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
				logger.debug("Add versionnable aspect");
				Map<QName, Serializable> aspectProperties = new HashMap<>();
				aspectProperties.put(ContentModel.PROP_AUTO_VERSION_PROPS, false);
				nodeService.addAspect(productNodeRef, ContentModel.ASPECT_VERSIONABLE, aspectProperties);
				return productNodeRef;
			}, false, true);

		}

		// Check update product
		assertEquals("Check create Activity", 2, getActivities(productNodeRef, null).size());

		final NodeRef workingCopyNodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			
			NodeRef destNodeRef = nodeService.getPrimaryParent(productNodeRef).getParentRef();

			return entityVersionService.createBranch(productNodeRef, destNodeRef);

		}, false, true);

		// No activity on working copy
		assertEquals("Check if No Activity on working copy", 0, getActivities(workingCopyNodeRef, null).size());

		final NodeRef newRawMaterialNodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			return entityVersionService.mergeBranch(workingCopyNodeRef, productNodeRef, VersionType.MAJOR, "This is a test version");
		}, false, true);

		// Version activity
		assertEquals("Check version activity", 4, getActivities(newRawMaterialNodeRef, null).size());

	}

	@Test
	public void checkEntityBranchActivity() throws InterruptedException {

		AuthenticationUtil.setAdminUserAsFullyAuthenticatedUser();

		final NodeRef productNodeRef = createFinishedProduct();

		final NodeRef branchNodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

			return entityVersionService.createBranch(productNodeRef, getTestFolderNodeRef());

		}, false, true);

		// No Activity on branch
		assertEquals("Check if No Activity on branch", 0, getActivities(branchNodeRef, null).size());

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			nodeService.setProperty(branchNodeRef, PLMModel.PROP_PRODUCT_UNIT, ProductUnit.mL.toString());
			return null;
		}, false, true);

		// Activity recorded on branch
		assertEquals("Check update Activity", 1, getActivities(branchNodeRef, null).size());

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			return entityVersionService.mergeBranch(branchNodeRef, productNodeRef, VersionType.MAJOR, "Tests");
		}, false, true);

		// Merge activities
		assertEquals("Check Merge Activities", 5, getActivities(productNodeRef, null).size());

	}

	@Test
	public void checkChangeStateActivity() throws InterruptedException {

		AuthenticationUtil.setAdminUserAsFullyAuthenticatedUser();

		final NodeRef productNodeRef = createFinishedProduct();

		// Activity recorded on entity
		assertEquals("Check if No Activity", 1, getActivities(productNodeRef, null).size());

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			nodeService.setProperty(productNodeRef, PLMModel.PROP_PRODUCT_STATE, SystemState.Valid);
			return null;
		}, false, true);

		// Activity recorded on branch
		assertEquals("Check update Activity", 1, (int) getActivityListDataItems(productNodeRef).stream()
				.filter(el -> el.getActivityType().equals(ActivityType.State)).count());

	}

	@Test
	public void checkEntityDatalistActivity() {

		final NodeRef lSF1NodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			LocalSemiFinishedProductData lSF1 = new LocalSemiFinishedProductData();
			lSF1.setName("Local semi finished 1");
			return alfrescoRepository.create(getTestFolderNodeRef(), lSF1).getNodeRef();

		}, false, true);

		final NodeRef finishedProductNodeRef = createFinishedProduct();

		assertEquals("Check create Activity", 1, getActivities(finishedProductNodeRef, null).size());

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			List<CompoListDataItem> compoList = new ArrayList<>();
			compoList.add(CompoListDataItem.build().withParent(null).withQty(1d).withQtyUsed(1d).withUnit(ProductUnit.P).withLossPerc(0d).withDeclarationType(DeclarationType.Declare).withProduct(lSF1NodeRef));
			FinishedProductData finishedProduct;
			finishedProduct = ((FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef));
			finishedProduct.getCompoListView().setCompoList(compoList);
			alfrescoRepository.save(finishedProduct);
			return null;
		}, false, true);

		assertEquals("Check update Activity", 2, getActivities(finishedProductNodeRef, null).size());
	}

	/**
	 * An activity repeated in the transaction that recorded it replaces it, although its audit
	 * identifier is only known once the audit is read again.
	 */
	@Test
	public void checkRepeatedActivityInOneTransactionIsMerged() {
		final NodeRef lSF1NodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			LocalSemiFinishedProductData lSF1 = new LocalSemiFinishedProductData();
			lSF1.setName("Local semi finished repeated");
			return alfrescoRepository.create(getTestFolderNodeRef(), lSF1).getNodeRef();
		}, false, true);

		final NodeRef finishedProductNodeRef = createFinishedProduct();

		final NodeRef compoItemNodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			FinishedProductData finishedProduct = (FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef);
			finishedProduct.getCompoListView().setCompoList(List.of(CompoListDataItem.build().withParent(null).withQty(1d).withQtyUsed(1d)
					.withUnit(ProductUnit.P).withLossPerc(0d).withDeclarationType(DeclarationType.Declare).withProduct(lSF1NodeRef)));
			alfrescoRepository.save(finishedProduct);
			return finishedProduct.getCompoListView().getCompoList().get(0).getNodeRef();
		}, false, true);

		int activityCount = getActivities(finishedProductNodeRef, null).size();

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			entityActivityService.postDatalistActivity(finishedProductNodeRef, compoItemNodeRef, ActivityEvent.Create, null);
			entityActivityService.postDatalistActivity(finishedProductNodeRef, compoItemNodeRef, ActivityEvent.Create, null);
			return null;
		}, false, true);

		assertEquals("Repeated activities are merged", activityCount, getActivities(finishedProductNodeRef, null).size());
	}

	@Test
	public void checkEntityVariantActivity() {

		AuthenticationUtil.setAdminUserAsFullyAuthenticatedUser();

		final NodeRef finishedProductNodeRef = createFinishedProduct();

		assertEquals("Check create Activity", 1, getActivities(finishedProductNodeRef, null).size());

		final NodeRef variantNodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			Map<QName, Serializable> properties = new HashMap<>();
			properties.put(ContentModel.PROP_NAME, "Variant 1");
			properties.put(BeCPGModel.PROP_IS_DEFAULT_VARIANT, true);
			return nodeService
					.createNode(finishedProductNodeRef, BeCPGModel.ASSOC_VARIANTS, BeCPGModel.ASSOC_VARIANTS, BeCPGModel.TYPE_VARIANT, properties)
					.getChildRef();
		}, false, true);

		assertEquals("Check variant create Activity", 2, getActivities(finishedProductNodeRef, null).size());

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			nodeService.setProperty(variantNodeRef, ContentModel.PROP_NAME, "Variant 1 renamed");
			nodeService.setProperty(variantNodeRef, BeCPGModel.PROP_IS_DEFAULT_VARIANT, false);
			return null;
		}, false, true);

		assertEquals("Check variant update Activity", 3, getActivities(finishedProductNodeRef, null).size());

		ActivityListDataItem lastActivity = getActivityListDataItems(finishedProductNodeRef).get(0);
		Assert.assertEquals(ActivityType.Datalist, lastActivity.getActivityType());
		Assert.assertTrue(lastActivity.getActivityData().contains("\"className\":\"variant\""));
		Assert.assertTrue(lastActivity.getActivityData().contains("Variant 1 renamed"));
		Assert.assertTrue(lastActivity.getActivityData().contains(BeCPGModel.PROP_IS_DEFAULT_VARIANT.getLocalName()));

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			nodeService.deleteNode(variantNodeRef);
			return null;
		}, false, true);

		assertEquals("Check variant delete Activity", 4, getActivities(finishedProductNodeRef, null).size());
	}

	@Test
	public void checkEntityMoveActivity() {
		AuthenticationUtil.setAdminUserAsFullyAuthenticatedUser();

		final NodeRef firstFolderNodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			Map<QName, Serializable> properties = new HashMap<>();
			properties.put(ContentModel.PROP_NAME, "Folder 1");
			return nodeService.createNode(getTestFolderNodeRef(), ContentModel.ASSOC_CONTAINS, QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, "folder1"), ContentModel.TYPE_FOLDER, properties).getChildRef();
		}, false, true);

		final NodeRef secondFolderNodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			Map<QName, Serializable> properties = new HashMap<>();
			properties.put(ContentModel.PROP_NAME, "Folder 2");
			return nodeService.createNode(getTestFolderNodeRef(), ContentModel.ASSOC_CONTAINS, QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, "folder2"), ContentModel.TYPE_FOLDER, properties).getChildRef();
		}, false, true);

		final NodeRef productNodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			FinishedProductData productData = new FinishedProductData();
			productData.setParentNodeRef(firstFolderNodeRef);
			productData.setName("finished-product-move-test");
			alfrescoRepository.save(productData);

			NodeRef listContainerNodeRef = entityListDAO.getListContainer(productData.getNodeRef());
			entityListDAO.createList(listContainerNodeRef, BeCPGModel.TYPE_ACTIVITY_LIST);

			return productData.getNodeRef();
		}, false, true);

		assertEquals("Check if 1 Activity on creation", 1, getActivities(productNodeRef, null).size());

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			nodeService.moveNode(productNodeRef, secondFolderNodeRef, ContentModel.ASSOC_CONTAINS, ContentModel.ASSOC_CONTAINS);
			return null;
		}, false, true);

		assertEquals("Check if Move Activity recorded", 2, getActivities(productNodeRef, null).size());

		List<ActivityListDataItem> activities = getActivityListDataItems(productNodeRef);
		Assert.assertFalse(activities.isEmpty());
		ActivityListDataItem lastActivity = activities.get(0);
		Assert.assertEquals(ActivityType.Move, lastActivity.getActivityType());
		Assert.assertTrue(lastActivity.getActivityData().contains("Folder 1"));
		Assert.assertTrue(lastActivity.getActivityData().contains("Folder 2"));
		Assert.assertTrue(lastActivity.getActivityData().contains("beforeStateNodeRef"));
		Assert.assertTrue(lastActivity.getActivityData().contains("afterStateNodeRef"));
	}

	@Test
	public void checkClassifyMoveActivityDoesNotLog() {
		AuthenticationUtil.setAdminUserAsFullyAuthenticatedUser();

		final NodeRef productNodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			FinishedProductData productData = new FinishedProductData();
			productData.setParentNodeRef(getTestFolderNodeRef());
			productData.setName("finished-product-classify-test");
			alfrescoRepository.save(productData);

			NodeRef listContainerNodeRef = entityListDAO.getListContainer(productData.getNodeRef());
			entityListDAO.createList(listContainerNodeRef, BeCPGModel.TYPE_ACTIVITY_LIST);

			return productData.getNodeRef();
		}, false, true);

		assertEquals("Check if 1 Activity on creation", 1, getActivities(productNodeRef, null).size());

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			hierarchyService.classifyByHierarchy(getTestFolderNodeRef(), productNodeRef);
			return null;
		}, false, true);

		List<ActivityListDataItem> activities = getActivityListDataItems(productNodeRef);
		long moveActivityCount = activities.stream().filter(a -> a.getActivityType().equals(ActivityType.Move)).count();
		Assert.assertEquals(0, moveActivityCount);
	}

	/**
	 * Restoring an entity is a cross-store move: Alfresco replays a creation for every descendant, so
	 * an entity carrying a composition would record one activity per list item. Piled up in the single
	 * transaction of the restore, they used to exhaust the heap and make the restore itself fail.
	 */
	@Test
	public void checkRestoreDoesNotRecordActivities() {
		AuthenticationUtil.setAdminUserAsFullyAuthenticatedUser();

		final NodeRef lSF1NodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			LocalSemiFinishedProductData lSF1 = new LocalSemiFinishedProductData();
			lSF1.setName("Local semi finished restore");
			return alfrescoRepository.create(getTestFolderNodeRef(), lSF1).getNodeRef();
		}, false, true);

		final NodeRef productNodeRef = createFinishedProduct();

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			List<CompoListDataItem> compoList = new ArrayList<>();
			compoList.add(CompoListDataItem.build().withParent(null).withQty(1d).withQtyUsed(1d).withUnit(ProductUnit.P).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(lSF1NodeRef));
			FinishedProductData finishedProduct = (FinishedProductData) alfrescoRepository.findOne(productNodeRef);
			finishedProduct.getCompoListView().setCompoList(compoList);
			alfrescoRepository.save(finishedProduct);
			return null;
		}, false, true);

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			nodeService.deleteNode(productNodeRef);
			return null;
		}, false, true);

		int activityCountAfterDelete = getActivities(productNodeRef, null).size();

		NodeRef restoredNodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			NodeRef archivedNodeRef = new NodeRef(StoreRef.STORE_REF_ARCHIVE_SPACESSTORE, productNodeRef.getId());
			RestoreNodeReport report = nodeArchiveService.restoreArchivedNode(archivedNodeRef);
			assertEquals("Restore should be successful", RestoreNodeReport.RestoreStatus.SUCCESS, report.getStatus());
			return report.getRestoredNodeRef();
		}, false, true);

		assertTrue("Entity should exist after restore", nodeService.exists(restoredNodeRef));
		assertEquals("Restore should record no activity", activityCountAfterDelete, getActivities(restoredNodeRef, null).size());
	}


	/**
	 * Validating a list makes it read-only in the wizards, so validating it and reopening it are both traced.
	 */
	@Test
	public void checkDataListStateActivity() throws JSONException {
		AuthenticationUtil.setAdminUserAsFullyAuthenticatedUser();
		NodeRef productNodeRef = createFinishedProduct();
		NodeRef compoListNodeRef = getOrCreateCompoList(productNodeRef);

		setDataListState(compoListNodeRef, EntityListState.Valid);
		setDataListState(compoListNodeRef, EntityListState.ToValidate);

		List<String> transitions = getDataListStateTransitions(productNodeRef);
		assertEquals("Check list state activities", 2, transitions.size());
		assertTrue("Check validation activity", transitions.contains(VALIDATION_TRANSITION));
		assertTrue("Check reopening activity", transitions.contains(REOPENING_TRANSITION));
	}

	/**
	 * Views such as Reports or Documents have no translated list label, so the activity shows the title of the list menu.
	 */
	@Test
	public void checkDataListStateActivityShowsListMenuTitle() throws JSONException {
		AuthenticationUtil.setAdminUserAsFullyAuthenticatedUser();
		NodeRef productNodeRef = createFinishedProduct();
		NodeRef titledViewNodeRef = createViewList(productNodeRef, TITLED_VIEW_NAME);
		NodeRef untitledViewNodeRef = createViewList(productNodeRef, UNTITLED_VIEW_NAME);
		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			nodeService.setProperty(titledViewNodeRef, ContentModel.PROP_TITLE, VIEW_TITLE);
			return null;
		}, false, true);

		setDataListState(titledViewNodeRef, EntityListState.Valid);
		setDataListState(untitledViewNodeRef, EntityListState.Valid);

		List<String> titles = getDataListStateTitles(productNodeRef);
		assertTrue("Check title of a titled list", titles.contains(VIEW_TITLE));
		assertTrue("Check name of an untitled list", titles.contains(UNTITLED_VIEW_NAME));
	}

	/**
	 * A copy resets its lists to be validated: that is a system reset, not a user decision, so it is not traced.
	 */
	@Test
	public void checkCopiedEntityDoesNotRecordDataListStateActivity() throws JSONException {
		AuthenticationUtil.setAdminUserAsFullyAuthenticatedUser();
		NodeRef productNodeRef = createFinishedProduct();
		setDataListState(getOrCreateCompoList(productNodeRef), EntityListState.Valid);

		NodeRef copyNodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(
				() -> entityService.createOrCopyFrom(productNodeRef, getTestFolderNodeRef(), PLMModel.TYPE_FINISHEDPRODUCT, "finished-product-copy"),
				false, true);

		assertEquals("Check copied list is reset", EntityListState.ToValidate.toString(), getCompoListState(copyNodeRef));
		assertTrue("Check no list state activity on copy", getDataListStateTransitions(copyNodeRef).isEmpty());
	}

	private NodeRef getOrCreateCompoList(NodeRef productNodeRef) {
		return transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			NodeRef listContainerNodeRef = entityListDAO.getListContainer(productNodeRef);
			NodeRef listNodeRef = entityListDAO.getList(listContainerNodeRef, PLMModel.TYPE_COMPOLIST);
			if (listNodeRef == null) {
				listNodeRef = entityListDAO.createList(listContainerNodeRef, PLMModel.TYPE_COMPOLIST);
			}
			return listNodeRef;
		}, false, true);
	}

	private void setDataListState(NodeRef listNodeRef, EntityListState state) {
		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			nodeService.setProperty(listNodeRef, BeCPGModel.PROP_ENTITYLIST_STATE, state.toString());
			return null;
		}, false, true);
	}

	private Serializable getCompoListState(NodeRef entityNodeRef) {
		return transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			NodeRef listNodeRef = entityListDAO.getList(entityListDAO.getListContainer(entityNodeRef), PLMModel.TYPE_COMPOLIST);
			return nodeService.getProperty(listNodeRef, BeCPGModel.PROP_ENTITYLIST_STATE);
		}, true, false);
	}

	private NodeRef createViewList(NodeRef productNodeRef, String listName) {
		return transactionService.getRetryingTransactionHelper().doInTransaction(
				() -> entityListDAO.createList(entityListDAO.getListContainer(productNodeRef), listName, BeCPGModel.TYPE_ENTITYLIST_ITEM), false, true);
	}

	private List<String> getDataListStateTitles(NodeRef entityNodeRef) throws JSONException {
		List<String> titles = new ArrayList<>();
		for (ActivityListDataItem activity : getActivityListDataItems(entityNodeRef)) {
			if (ActivityType.DatalistState.equals(activity.getActivityType())) {
				titles.add(activity.getJSONData().getString(TITLE));
			}
		}
		return titles;
	}

	private List<String> getDataListStateTransitions(NodeRef entityNodeRef) throws JSONException {
		List<String> transitions = new ArrayList<>();
		for (ActivityListDataItem activity : getActivityListDataItems(entityNodeRef)) {
			if (ActivityType.DatalistState.equals(activity.getActivityType())) {
				transitions.add(String.join(TRANSITION_SEPARATOR, activity.getJSONData().getString(BEFORE_STATE),
						activity.getJSONData().getString(AFTER_STATE)));
			}
		}
		return transitions;
	}

}
