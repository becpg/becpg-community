package fr.becpg.test.repo.product.formulation;

import static org.junit.Assert.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.alfresco.model.ContentModel;
import org.alfresco.query.PagingResults;
import org.alfresco.repo.node.integrity.IntegrityChecker;
import org.alfresco.repo.security.authentication.AbstractAuthenticationService;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;
import org.alfresco.util.Pair;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.test.annotation.DirtiesContext;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.GS1Model;
import fr.becpg.model.PublicationModel;
import fr.becpg.repo.batch.BatchInfo;
import fr.becpg.repo.batch.BatchPriority;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.RawMaterialData;
import fr.becpg.repo.product.data.SemiFinishedProductData;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.formulation.job.FormulationChannelService;
import fr.becpg.repo.publication.PublicationChannelService.PublicationChannelAction;
import fr.becpg.repo.publication.PublicationChannelService.PublicationChannelStatus;
import fr.becpg.test.PLMBaseTestCase;

@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
public class FormulationChannelServiceIT extends PLMBaseTestCase {

	protected static final Log logger = LogFactory.getLog(FormulationChannelServiceIT.class);

	private static final QName PROP_GS1_DESCRIPTION_SHORT = QName.createQName(GS1Model.GS1_URI, "descriptionShort");

	private static final String DESCRIPTION_OVER_40_CHARS = "Gruyere AOP Michel Grossrieder 9M Moleson";

	private static final String MODIFICATION_AFTER_FORMULATION = "Modified after formulation";

	private static final String MIN_HOURS_SINCE_MODIFICATION = "4";

	private FormulationChannelService formulationChannelService;
	
	@Autowired
	@Qualifier("authenticationService")
	private AbstractAuthenticationService authenticationService;

	@Before
	public void init() {
		batchQueueService.cancelBatch(FormulationChannelService.REFORMULATE_BATCH_ID);
		batchQueueService.removeBatchFromQueue(FormulationChannelService.REFORMULATE_BATCH_ID);
		waitForBatchQueueToRelease(reformulateBatchInfo());
		publicationChannelService = Mockito.spy(publicationChannelService);
		systemConfigurationService = Mockito.spy(systemConfigurationService);
		doReturn("0").when(systemConfigurationService).confValue("beCPG.formulation.channel.minHoursSinceModification");
		doReturn("").when(systemConfigurationService).confValue("beCPG.formulation.channel.excludedTimeSlot");
		doReturn("true").when(systemConfigurationService).confValue("beCPG.formulation.channel.force");
		formulationChannelService = new FormulationChannelService(batchQueueService, publicationChannelService, systemConfigurationService,
				transactionService, nodeService, alfrescoRepository, entityDictionaryService, wUsedListService, formulationService,
				policyBehaviourFilter, namespaceService, authenticationService, 1, 1);
	}

	@SuppressWarnings("unchecked")
	@Override
	@After
	public void tearDown() throws Exception {
		if (Mockito.mockingDetails(publicationChannelService).isMock()) {
			Mockito.reset(publicationChannelService);
		}
		if (Mockito.mockingDetails(systemConfigurationService).isMock()) {
			Mockito.reset(systemConfigurationService);
		}
		if (Mockito.mockingDetails(formulationService).isMock()) {
			Mockito.reset(formulationService);
		}
		super.tearDown();
	}

	/**
	 * Names the batch the service queues, so that a run left over by a scheduled job or by the
	 * previous test can be waited for before this one queues its own.
	 *
	 * @return a {@link fr.becpg.repo.batch.BatchInfo} object
	 */
	private BatchInfo reformulateBatchInfo() {
		BatchInfo batchInfo = new BatchInfo(FormulationChannelService.REFORMULATE_BATCH_ID, FormulationChannelService.REFORMULATE_BATCH_DESC_ID);
		batchInfo.setPriority(BatchPriority.LOW);
		return batchInfo;
	}

	/**
	 * Asserts that the service did queue a batch, reporting what the queue was busy with when it
	 * did not: the service stays silent and returns null whenever the identifier is already taken.
	 *
	 * @param message the reason the batch was expected to run
	 * @param batchInfo the batch the service returned
	 */
	private void assertBatchQueued(String message, BatchInfo batchInfo) {
		assertNotNull(message + " - running batch: " + batchQueueService.getRunningBatchInfo() + ", queue: "
				+ batchQueueService.getBatchesInQueue(), batchInfo);
	}
	
	@Test
	public void testWhereUsedFormulation() throws InterruptedException {
		
		NodeRef finishedProductNodeRef = inWriteTx(() -> {
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("FP formulate test");
			finishedProduct.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(finishedProduct).getNodeRef();
		});
		
		NodeRef rawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("RM 1 formulate test");
			rawMaterial.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(rawMaterial).getNodeRef();
		});
		
		inWriteTx(() -> {
			FinishedProductData finishedProduct = (FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef);
			List<CompoListDataItem> compoList = new ArrayList<>();
			CompoListDataItem compoItem = new CompoListDataItem();
			compoItem.setQtySubFormula(1d);
			compoItem.setCompoListUnit(ProductUnit.kg);
			compoItem.setProduct(rawMaterialNodeRef);
			compoList.add(compoItem);
			finishedProduct.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.save(finishedProduct);
		});
		
		assertIsNotPublished(finishedProductNodeRef);
		assertIsNotPublished(rawMaterialNodeRef);
		
		doReturn(new PagingResults<NodeRef>() {
			@Override
			public List<NodeRef> getPage() {
				return List.of(rawMaterialNodeRef);
			}
			@Override
			public boolean hasMoreItems() {
				return false;
			}
			@Override
			public Pair<Integer, Integer> getTotalResultCount() {
				return null;
			}
			@Override
			public String getQueryExecutionId() {
				return null;
			}
		})
		.when(publicationChannelService).getEntitiesByChannel(any(), any());
		
		BatchInfo batchInfo = inWriteTx(() -> {
			return formulationChannelService.reformulateEntities();
		});
		
		assertBatchQueued("Batch should run", batchInfo);
		waitForBatchEnd(batchInfo);
		assertIsPublished(finishedProductNodeRef);
		assertIsPublished(rawMaterialNodeRef);
	}
	
	@Test
	public void testMultiLevelWhereUsedFormulation() throws InterruptedException {
		
		NodeRef finishedProductNodeRef = inWriteTx(() -> {
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("FP 2 formulate test");
			finishedProduct.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(finishedProduct).getNodeRef();
		});
		
		NodeRef semiFinishedProductNodeRef = inWriteTx(() -> {
			SemiFinishedProductData semiFinishedProduct = new SemiFinishedProductData();
			semiFinishedProduct.setName("SF 2 formulate test");
			semiFinishedProduct.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(semiFinishedProduct).getNodeRef();
		});
		
		NodeRef rawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("RM 2 formulate test");
			rawMaterial.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(rawMaterial).getNodeRef();
		});
		
		inWriteTx(() -> {
			SemiFinishedProductData semiFinishedProduct = (SemiFinishedProductData) alfrescoRepository.findOne(semiFinishedProductNodeRef);
			List<CompoListDataItem> compoList = new ArrayList<>();
			CompoListDataItem compoItem = new CompoListDataItem();
			compoItem.setQtySubFormula(1d);
			compoItem.setCompoListUnit(ProductUnit.kg);
			compoItem.setProduct(rawMaterialNodeRef);
			compoList.add(compoItem);
			semiFinishedProduct.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.save(semiFinishedProduct);
		});
		
		inWriteTx(() -> {
			FinishedProductData finishedProduct = (FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef);
			List<CompoListDataItem> compoList = new ArrayList<>();
			CompoListDataItem compoItem = new CompoListDataItem();
			compoItem.setQtySubFormula(1d);
			compoItem.setCompoListUnit(ProductUnit.kg);
			compoItem.setProduct(semiFinishedProductNodeRef);
			compoList.add(compoItem);
			finishedProduct.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.save(finishedProduct);
		});
		
		doReturn(new PagingResults<NodeRef>() {
			@Override
			public List<NodeRef> getPage() {
				return List.of(rawMaterialNodeRef, semiFinishedProductNodeRef, finishedProductNodeRef);
			}
			@Override
			public boolean hasMoreItems() {
				return false;
			}
			@Override
			public Pair<Integer, Integer> getTotalResultCount() {
				return null;
			}
			@Override
			public String getQueryExecutionId() {
				return null;
			}
		})
		.when(publicationChannelService).getEntitiesByChannel(any(), any());
		
		BatchInfo batchInfo = inWriteTx(() -> {
			return formulationChannelService.reformulateEntities();
		});
		
		assertBatchQueued("Batch should run", batchInfo);
		waitForBatchEnd(batchInfo);
		
		assertIsPublished(rawMaterialNodeRef);
		assertIsPublished(semiFinishedProductNodeRef);
		assertIsPublished(finishedProductNodeRef);
		
		inWriteTx(() -> {
			productService.formulate(semiFinishedProductNodeRef);
			productService.formulate(finishedProductNodeRef);
			return null;
		});
		
		inWriteTx(() -> {
			nodeService.setProperty(rawMaterialNodeRef, BeCPGModel.PROP_START_EFFECTIVITY, new Date());
			return null;
		});
		
		assertIsNotPublished(rawMaterialNodeRef);
		assertIsNotPublished(semiFinishedProductNodeRef);
		assertIsNotPublished(finishedProductNodeRef);

		doReturn(new PagingResults<NodeRef>() {
			@Override
			public List<NodeRef> getPage() {
				return List.of(rawMaterialNodeRef);
			}
			@Override
			public boolean hasMoreItems() {
				return false;
			}
			@Override
			public Pair<Integer, Integer> getTotalResultCount() {
				return null;
			}
			@Override
			public String getQueryExecutionId() {
				return null;
			}
		})
		.when(publicationChannelService).getEntitiesByChannel(any(), any());
		
		Date whereUsedModifiedDate = inReadTx(() -> (Date) nodeService.getProperty(semiFinishedProductNodeRef, ContentModel.PROP_MODIFIED));
		
		batchInfo = inWriteTx(() -> {
			return formulationChannelService.reformulateEntities();
		});
		
		assertBatchQueued("Batch should run", batchInfo);
		waitForBatchEnd(batchInfo);
		
		assertIsPublished(rawMaterialNodeRef);
		assertIsPublished(semiFinishedProductNodeRef);
		assertIsPublished(finishedProductNodeRef);
		
		assertEquals(whereUsedModifiedDate, inReadTx(() -> (Date) nodeService.getProperty(semiFinishedProductNodeRef, ContentModel.PROP_MODIFIED)));

	}
	
	@Test
	public void testFormulationOnlyIfNeeded() throws InterruptedException {
		
		NodeRef rawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("RM formulate test");
			rawMaterial.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(rawMaterial).getNodeRef();
		});
		
		inWriteTx(() -> {
			productService.formulate(rawMaterialNodeRef);
			return null;
		});
		
		Date formulatedDate = inReadTx(() -> (Date) nodeService.getProperty(rawMaterialNodeRef, BeCPGModel.PROP_FORMULATED_DATE));
		
		assertIsNotPublished(rawMaterialNodeRef);
		
		doReturn(new PagingResults<NodeRef>() {
			@Override
			public List<NodeRef> getPage() {
				return List.of(rawMaterialNodeRef);
			}
			@Override
			public boolean hasMoreItems() {
				return false;
			}
			@Override
			public Pair<Integer, Integer> getTotalResultCount() {
				return null;
			}
			@Override
			public String getQueryExecutionId() {
				return null;
			}
		})
		.when(publicationChannelService).getEntitiesByChannel(any(), any());
		
		BatchInfo batchInfo = inWriteTx(() -> {
			return formulationChannelService.reformulateEntities();
		});
		
		assertBatchQueued("Batch should run", batchInfo);
		waitForBatchEnd(batchInfo);
		assertIsPublished(rawMaterialNodeRef);
		
		// assert that RM was not reformulated by the Job
		Date newFormulatedDate = inReadTx(() -> (Date) nodeService.getProperty(rawMaterialNodeRef, BeCPGModel.PROP_FORMULATED_DATE));
		assertEquals(formulatedDate, newFormulatedDate);
	}
	
	@Test
	public void testWhereUsedFormulationOfProductFormulatedByHand() throws InterruptedException {
		NodeRef rawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("RM formulated by hand test");
			rawMaterial.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(rawMaterial).getNodeRef();
		});
		NodeRef finishedProductNodeRef = createFinishedProductUsing("FP where used of RM formulated by hand", rawMaterialNodeRef);
		Date whereUsedFormulatedDate = formulateByHand(finishedProductNodeRef);
		Date formulatedDate = formulateByHand(rawMaterialNodeRef);
		mockChannelEntities(List.of(rawMaterialNodeRef));

		BatchInfo batchInfo = inWriteTx(() -> formulationChannelService.reformulateEntities());
		assertBatchQueued("Batch should run", batchInfo);
		waitForBatchEnd(batchInfo);

		assertIsPublished(rawMaterialNodeRef);
		assertIsPublished(finishedProductNodeRef);
		assertEquals(formulatedDate, inReadTx(() -> nodeService.getProperty(rawMaterialNodeRef, BeCPGModel.PROP_FORMULATED_DATE)));
		assertNotEquals(whereUsedFormulatedDate, inReadTx(() -> nodeService.getProperty(finishedProductNodeRef, BeCPGModel.PROP_FORMULATED_DATE)));
	}

	@Test
	public void testWhereUsedFormulationOfProductWithChannelListFormulatedByHand() throws InterruptedException {
		NodeRef rawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("RM with channel list formulated by hand test");
			rawMaterial.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(rawMaterial).getNodeRef();
		});
		inWriteTx(() -> publicationChannelService.getOrCreateChannelListNodeRef(rawMaterialNodeRef, FormulationChannelService.FORMULATE_ENTITIES_CHANNEL_ID));
		NodeRef finishedProductNodeRef = createFinishedProductUsing("FP where used of RM with channel list formulated by hand", rawMaterialNodeRef);
		Date whereUsedFormulatedDate = formulateByHand(finishedProductNodeRef);
		formulateByHand(rawMaterialNodeRef);
		mockChannelEntities(List.of(rawMaterialNodeRef));

		BatchInfo batchInfo = inWriteTx(() -> formulationChannelService.reformulateEntities());
		assertBatchQueued("Batch should run", batchInfo);
		waitForBatchEnd(batchInfo);

		assertIsPublished(rawMaterialNodeRef);
		assertIsPublished(finishedProductNodeRef);
		assertNotEquals(whereUsedFormulatedDate, inReadTx(() -> nodeService.getProperty(finishedProductNodeRef, BeCPGModel.PROP_FORMULATED_DATE)));
	}

	@Test
	public void testArchivedWhereUsedProductIsLeftUntouched() throws InterruptedException {
		NodeRef rawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("RM used by archived product test");
			rawMaterial.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(rawMaterial).getNodeRef();
		});
		NodeRef archivedProductNodeRef = createFinishedProductUsing("FP archived where used test", rawMaterialNodeRef);
		archiveWithoutConversion(archivedProductNodeRef);
		mockChannelEntities(List.of(rawMaterialNodeRef));

		BatchInfo batchInfo = inWriteTx(() -> formulationChannelService.reformulateEntities());
		assertBatchQueued("Batch should run", batchInfo);
		waitForBatchEnd(batchInfo);

		assertIsPublished(rawMaterialNodeRef);
		verify(publicationChannelService, never()).getOrCreateChannelListNodeRef(eq(archivedProductNodeRef), any());
	}

	@Test
	public void testChannelListUpdateOnArchivedEntityCommits() {
		NodeRef rawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("RM archived with channel list test");
			rawMaterial.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(rawMaterial).getNodeRef();
		});
		NodeRef channelListNodeRef = inWriteTx(() -> publicationChannelService.getOrCreateChannelListNodeRef(rawMaterialNodeRef,
				FormulationChannelService.FORMULATE_ENTITIES_CHANNEL_ID));
		archiveWithoutConversion(rawMaterialNodeRef);

		try {
			inWriteTx(() -> {
				nodeService.setProperty(channelListNodeRef, PublicationModel.PROP_PUBCHANNELLIST_STATUS, PublicationChannelStatus.COMPLETED.toString());
				nodeService.setProperty(channelListNodeRef, PublicationModel.PROP_PUBCHANNELLIST_PUBLISHEDDATE, new Date());
				return null;
			});
		} catch (RuntimeException e) {
			fail("Updating the channel list of an archived entity should commit: " + e.getMessage());
		}

		assertIsPublished(rawMaterialNodeRef);
	}

	/**
	 * Adds the archived aspect without triggering the archiving batch, so that the entity keeps its
	 * datalists as nodes, as it does while its archiving is pending or after it failed.
	 *
	 * @param entityNodeRef the entity to archive
	 */
	private void archiveWithoutConversion(NodeRef entityNodeRef) {
		inWriteTx(() -> {
			policyBehaviourFilter.disableBehaviour(BeCPGModel.ASPECT_ARCHIVED_ENTITY);
			nodeService.addAspect(entityNodeRef, BeCPGModel.ASPECT_ARCHIVED_ENTITY, null);
			return null;
		});
	}

	/**
	 * Formulates a product the way a user does, which leaves its modified date untouched.
	 *
	 * @param productNodeRef the product to formulate
	 * @return the formulated date of the product
	 */
	private Date formulateByHand(NodeRef productNodeRef) {
		inWriteTx(() -> {
			productService.formulate(productNodeRef);
			return null;
		});
		return inReadTx(() -> (Date) nodeService.getProperty(productNodeRef, BeCPGModel.PROP_FORMULATED_DATE));
	}

	@Test
	public void testPublicationOfProductBreakingModelConstraint() throws InterruptedException {
		NodeRef rawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("RM breaking model constraint test");
			rawMaterial.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(rawMaterial).getNodeRef();
		});
		inWriteTx(() -> {
			IntegrityChecker.setWarnInTransaction();
			nodeService.setProperty(rawMaterialNodeRef, PROP_GS1_DESCRIPTION_SHORT, DESCRIPTION_OVER_40_CHARS);
			productService.formulate(rawMaterialNodeRef);
			return null;
		});
		mockChannelEntities(List.of(rawMaterialNodeRef));

		BatchInfo batchInfo = inWriteTx(() -> formulationChannelService.reformulateEntities());
		assertBatchQueued("Batch should run", batchInfo);
		waitForBatchEnd(batchInfo);

		assertIsPublished(rawMaterialNodeRef);
	}

	@Test
	public void testProductModifiedTooRecentlyIsLeftForLaterRun() throws InterruptedException {
		NodeRef rawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("RM modified too recently test");
			rawMaterial.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(rawMaterial).getNodeRef();
		});
		inWriteTx(() -> {
			productService.formulate(rawMaterialNodeRef);
			return null;
		});
		Date formulatedDate = inReadTx(() -> (Date) nodeService.getProperty(rawMaterialNodeRef, BeCPGModel.PROP_FORMULATED_DATE));
		inWriteTx(() -> {
			nodeService.setProperty(rawMaterialNodeRef, ContentModel.PROP_DESCRIPTION, MODIFICATION_AFTER_FORMULATION);
			return null;
		});
		doReturn(MIN_HOURS_SINCE_MODIFICATION).when(systemConfigurationService).confValue("beCPG.formulation.channel.minHoursSinceModification");
		mockChannelEntities(List.of(rawMaterialNodeRef));

		BatchInfo batchInfo = inWriteTx(() -> formulationChannelService.reformulateEntities());
		assertBatchQueued("Batch should run", batchInfo);
		waitForBatchEnd(batchInfo);

		assertIsNotPublished(rawMaterialNodeRef);
		assertEquals(formulatedDate, inReadTx(() -> nodeService.getProperty(rawMaterialNodeRef, BeCPGModel.PROP_FORMULATED_DATE)));
	}

	@Test
	public void testProductWithChannelListModifiedTooRecentlyIsLeftForLaterRun() throws InterruptedException {
		NodeRef rawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("RM with channel list modified too recently test");
			rawMaterial.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(rawMaterial).getNodeRef();
		});
		inWriteTx(() -> publicationChannelService.getOrCreateChannelListNodeRef(rawMaterialNodeRef, FormulationChannelService.FORMULATE_ENTITIES_CHANNEL_ID));
		Date formulatedDate = formulateByHand(rawMaterialNodeRef);
		inWriteTx(() -> {
			nodeService.setProperty(rawMaterialNodeRef, ContentModel.PROP_DESCRIPTION, MODIFICATION_AFTER_FORMULATION);
			return null;
		});
		doReturn(MIN_HOURS_SINCE_MODIFICATION).when(systemConfigurationService).confValue("beCPG.formulation.channel.minHoursSinceModification");
		mockChannelEntities(List.of(rawMaterialNodeRef));

		BatchInfo batchInfo = inWriteTx(() -> formulationChannelService.reformulateEntities());
		assertBatchQueued("Batch should run", batchInfo);
		waitForBatchEnd(batchInfo);

		assertIsNotPublished(rawMaterialNodeRef);
		assertEquals(formulatedDate, inReadTx(() -> nodeService.getProperty(rawMaterialNodeRef, BeCPGModel.PROP_FORMULATED_DATE)));
	}

	@Test
	public void testMarkedWhereUsedProductModifiedLongAgoIsFormulatedDespiteDelay() throws InterruptedException {
		NodeRef finishedProductNodeRef = inWriteTx(() -> {
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("FP marked where used modified long ago test");
			finishedProduct.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(finishedProduct).getNodeRef();
		});
		Date formulatedDate = formulateByHand(finishedProductNodeRef);
		inWriteTx(() -> publicationChannelService.getOrCreateChannelListNodeRef(finishedProductNodeRef, FormulationChannelService.FORMULATE_ENTITIES_CHANNEL_ID));
		backdateModification(finishedProductNodeRef);
		doReturn(MIN_HOURS_SINCE_MODIFICATION).when(systemConfigurationService).confValue("beCPG.formulation.channel.minHoursSinceModification");
		mockChannelEntities(List.of(finishedProductNodeRef));

		BatchInfo batchInfo = inWriteTx(() -> formulationChannelService.reformulateEntities());
		assertBatchQueued("Batch should run", batchInfo);
		waitForBatchEnd(batchInfo);

		assertIsPublished(finishedProductNodeRef);
		assertNotEquals(formulatedDate, inReadTx(() -> nodeService.getProperty(finishedProductNodeRef, BeCPGModel.PROP_FORMULATED_DATE)));
	}

	/**
	 * Moves the modified date of an entity back beyond the configured delay, as for a product
	 * nobody has edited for a while and that is only marked by the formulation of a component.
	 *
	 * @param entityNodeRef the entity to backdate
	 */
	private void backdateModification(NodeRef entityNodeRef) {
		Date longAgo = new Date(System.currentTimeMillis() - (Integer.parseInt(MIN_HOURS_SINCE_MODIFICATION) + 1) * 3600L * 1000L);
		inWriteTx(() -> {
			policyBehaviourFilter.disableBehaviour(ContentModel.ASPECT_AUDITABLE);
			nodeService.setProperty(entityNodeRef, ContentModel.PROP_MODIFIED, longAgo);
			return null;
		});
		assertEquals(longAgo, inReadTx(() -> nodeService.getProperty(entityNodeRef, ContentModel.PROP_MODIFIED)));
	}

	/**
	 * Creates a finished product holding the given component in its composition, left unformulated.
	 *
	 * @param name the finished product name
	 * @param componentNodeRef the component of the composition
	 * @return the finished product node
	 */
	private NodeRef createFinishedProductUsing(String name, NodeRef componentNodeRef) {
		return inWriteTx(() -> {
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName(name);
			finishedProduct.setParentNodeRef(getTestFolderNodeRef());
			CompoListDataItem compoItem = new CompoListDataItem();
			compoItem.setQtySubFormula(1d);
			compoItem.setCompoListUnit(ProductUnit.kg);
			compoItem.setProduct(componentNodeRef);
			List<CompoListDataItem> compoList = new ArrayList<>();
			compoList.add(compoItem);
			finishedProduct.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.save(finishedProduct).getNodeRef();
		});
	}

	@Test
	public void testSystemConditionsThresholds() throws InterruptedException {
		
		doReturn("false").when(systemConfigurationService).confValue("beCPG.formulation.channel.force");

		NodeRef rawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("RM threshold test");
			rawMaterial.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(rawMaterial).getNodeRef();
		});
		
		doReturn(new PagingResults<NodeRef>() {
			@Override
			public List<NodeRef> getPage() {
				return List.of(rawMaterialNodeRef);
			}
			@Override
			public boolean hasMoreItems() {
				return false;
			}
			@Override
			public Pair<Integer, Integer> getTotalResultCount() {
				return null;
			}
			@Override
			public String getQueryExecutionId() {
				return null;
			}
		})
		.when(publicationChannelService).getEntitiesByChannel(any(), any());
		
		// Test 1: maxCpuUsage = 0 (very restrictive, system load will likely exceed)
		doReturn("0").when(systemConfigurationService).confValue("beCPG.formulation.channel.maxCpuUsage");
		doReturn("999").when(systemConfigurationService).confValue("beCPG.formulation.channel.maxActiveUsers");
		
		BatchInfo batchInfo = inWriteTx(() -> formulationChannelService.reformulateEntities());
		// With maxCpuUsage=0, batch will likely not run unless system has negative load (impossible)
		// but depends on actual system conditions
		
		if (batchInfo != null) {
			waitForBatchEnd(batchInfo);
		}
		
		// Test 2: maxActiveUsers = 0 (very restrictive)
		doReturn("999").when(systemConfigurationService).confValue("beCPG.formulation.channel.maxCpuUsage");
		doReturn("0").when(systemConfigurationService).confValue("beCPG.formulation.channel.maxActiveUsers");
		
		batchInfo = inWriteTx(() -> formulationChannelService.reformulateEntities());
		// With maxActiveUsers=0, batch should NOT run if any user is connected
		// In test environment, at least the test user is connected
		assertNull("Batch should NOT run when maxActiveUsers=0 and users are connected", batchInfo);
		
		// Test 3: High thresholds - batch should run
		doReturn("999").when(systemConfigurationService).confValue("beCPG.formulation.channel.maxCpuUsage");
		doReturn("999").when(systemConfigurationService).confValue("beCPG.formulation.channel.maxActiveUsers");
		
		batchInfo = inWriteTx(() -> formulationChannelService.reformulateEntities());
		assertBatchQueued("Batch should run with high thresholds", batchInfo);
		waitForBatchEnd(batchInfo);
	}

	@Test
	public void testChannelBatchMetadataOnSuccess() throws InterruptedException {
		NodeRef rawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("RM batch metadata test");
			rawMaterial.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(rawMaterial).getNodeRef();
		});

		NodeRef channelNodeRef = inReadTx(() -> publicationChannelService.getChannelById(FormulationChannelService.FORMULATE_ENTITIES_CHANNEL_ID));
		inWriteTx(() -> {
			nodeService.setProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_BATCHID, "41");
			return null;
		});

		mockChannelEntities(List.of(rawMaterialNodeRef));

		BatchInfo batchInfo = inWriteTx(() -> formulationChannelService.reformulateEntities());
		assertBatchQueued("Batch should run", batchInfo);
		waitForBatchEnd(batchInfo);

		assertChannelStatus(channelNodeRef, PublicationChannelStatus.COMPLETED.toString(), "42", 0, 1);
		assertChannelListStatus(rawMaterialNodeRef, PublicationChannelStatus.COMPLETED.toString(), "42", null, null);
	}

	@Test
	public void testChannelFormulationKeepsTriggerModifiedDate() throws InterruptedException {
		NodeRef rawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("RM trigger date test");
			rawMaterial.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(rawMaterial).getNodeRef();
		});

		Date triggerDate = new Date(System.currentTimeMillis() - 3_600_000L);
		inWriteTx(() -> {
			NodeRef channelListNodeRef = publicationChannelService.getOrCreateChannelListNodeRef(rawMaterialNodeRef,
					FormulationChannelService.FORMULATE_ENTITIES_CHANNEL_ID);
			nodeService.setProperty(channelListNodeRef, PublicationModel.PROP_PUBCHANNELLIST_MODIFIED_DATE, triggerDate);
			return null;
		});

		mockChannelEntities(List.of(rawMaterialNodeRef));

		BatchInfo batchInfo = inWriteTx(() -> formulationChannelService.reformulateEntities());
		assertBatchQueued("Batch should run", batchInfo);
		waitForBatchEnd(batchInfo);

		assertNotNull(inReadTx(() -> nodeService.getProperty(rawMaterialNodeRef, BeCPGModel.PROP_FORMULATED_DATE)));
		assertEquals(triggerDate, inReadTx(() -> nodeService.getProperty(getChannelListNodeRef(rawMaterialNodeRef),
				PublicationModel.PROP_PUBCHANNELLIST_MODIFIED_DATE)));
		assertIsPublished(rawMaterialNodeRef);
	}

	@Test
	public void testFailedBatchPublishesErrorAndRetryAction() throws InterruptedException {
		NodeRef rawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("RM batch failure test");
			rawMaterial.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(rawMaterial).getNodeRef();
		});

		formulationService = Mockito.spy(formulationService);
		doThrow(new RuntimeException("Simulated formulation error")).when(formulationService).formulate(rawMaterialNodeRef);
		formulationChannelService = new FormulationChannelService(batchQueueService, publicationChannelService, systemConfigurationService,
				transactionService, nodeService, alfrescoRepository, entityDictionaryService, wUsedListService, formulationService,
				policyBehaviourFilter, namespaceService, authenticationService, 1, 1);

		NodeRef channelNodeRef = inReadTx(() -> publicationChannelService.getChannelById(FormulationChannelService.FORMULATE_ENTITIES_CHANNEL_ID));
		inWriteTx(() -> {
			nodeService.setProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_BATCHID, "0");
			return null;
		});
		mockChannelEntities(List.of(rawMaterialNodeRef));

		BatchInfo batchInfo = inWriteTx(() -> formulationChannelService.reformulateEntities());
		assertBatchQueued("Batch should run", batchInfo);
		waitForBatchEnd(batchInfo);

		assertChannelStatus(channelNodeRef, PublicationChannelStatus.FAILED.toString(), "1", 1, 1);
		assertChannelListStatus(rawMaterialNodeRef, PublicationChannelStatus.FAILED.toString(), "1", "Simulated formulation error", null);

		String batchFullId = batchInfo.getBatchId() + "|" + batchInfo.getBatchDescId();
		BatchInfo retryBatchInfo = inWriteTx(() -> batchQueueService.retryBatchInError(batchFullId));
		assertNotNull("Retry batch should run", retryBatchInfo);
		waitForBatchEnd(retryBatchInfo);

		inReadTx(() -> {
			@SuppressWarnings("unchecked")
			List<String> errorIds = (List<String>) nodeService.getProperty(rawMaterialNodeRef, BeCPGModel.PROP_BATCH_ERROR_IDS);
			if (errorIds != null) {
				assertFalse(errorIds.contains(batchFullId));
			}
			return null;
		});
		assertChannelListStatus(rawMaterialNodeRef, PublicationChannelStatus.FAILED.toString(), "1", "Simulated formulation error",
				PublicationChannelAction.RETRY.toString());
	}

	@Test
	public void testRetryActionClearsBatchErrorBeforeFormulation() throws InterruptedException {
		NodeRef rawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("RM retry formulation test");
			rawMaterial.setParentNodeRef(getTestFolderNodeRef());
			return alfrescoRepository.save(rawMaterial).getNodeRef();
		});

		inWriteTx(() -> {
			NodeRef channelListNodeRef = publicationChannelService.getOrCreateChannelListNodeRef(rawMaterialNodeRef,
					FormulationChannelService.FORMULATE_ENTITIES_CHANNEL_ID);
			List<String> batchErrorIds = new ArrayList<>();
			batchErrorIds.add("reformulateChangedEntities|becpg.batch.formulation.channel.formulateEntities");
			nodeService.setProperty(rawMaterialNodeRef, BeCPGModel.PROP_BATCH_ERROR_IDS, (Serializable) batchErrorIds);
			nodeService.setProperty(channelListNodeRef, PublicationModel.PROP_PUBCHANNELLIST_ACTION,
					PublicationChannelAction.RETRY.toString());
			return null;
		});

		NodeRef channelNodeRef = inReadTx(() -> publicationChannelService.getChannelById(FormulationChannelService.FORMULATE_ENTITIES_CHANNEL_ID));
		inWriteTx(() -> {
			nodeService.setProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_BATCHID, "0");
			return null;
		});
		mockChannelEntities(List.of(rawMaterialNodeRef));

		BatchInfo batchInfo = inWriteTx(() -> formulationChannelService.reformulateEntities());
		assertBatchQueued("Batch should run", batchInfo);
		waitForBatchEnd(batchInfo);

		assertIsPublished(rawMaterialNodeRef);
		assertChannelListStatus(rawMaterialNodeRef, PublicationChannelStatus.COMPLETED.toString(), "1", null, null);
		inReadTx(() -> {
			@SuppressWarnings("unchecked")
			List<String> errorIds = (List<String>) nodeService.getProperty(rawMaterialNodeRef, BeCPGModel.PROP_BATCH_ERROR_IDS);
			assertTrue(errorIds == null || !errorIds.contains("reformulateChangedEntities|becpg.batch.formulation.channel.formulateEntities"));
			assertNotNull(nodeService.getProperty(rawMaterialNodeRef, BeCPGModel.PROP_FORMULATED_DATE));
			return null;
		});
	}

	/**
	 * Mocks the channel entities returned by the publication channel service.
	 *
	 * @param nodeRefs the entities returned for the channel
	 */
	private void mockChannelEntities(List<NodeRef> nodeRefs) {
		doReturn(new PagingResults<NodeRef>() {
			@Override
			public List<NodeRef> getPage() {
				return nodeRefs;
			}

			@Override
			public boolean hasMoreItems() {
				return false;
			}

			@Override
			public Pair<Integer, Integer> getTotalResultCount() {
				return null;
			}

			@Override
			public String getQueryExecutionId() {
				return null;
			}
		}).when(publicationChannelService).getEntitiesByChannel(any(), any());
	}

	/**
	 * Asserts the batch metadata stored on the channel node.
	 *
	 * @param channelNodeRef the publication channel node
	 * @param expectedStatus the expected channel status
	 * @param expectedBatchId the expected batch identifier
	 * @param expectedFailCount the expected failure count
	 * @param expectedReadCount the expected read count
	 */
	private void assertChannelStatus(NodeRef channelNodeRef, String expectedStatus, String expectedBatchId, Integer expectedFailCount,
			Integer expectedReadCount) {
		inReadTx(() -> {
			assertEquals(expectedStatus, nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_STATUS));
			assertEquals(expectedBatchId, nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_BATCHID));
			assertEquals(expectedFailCount, nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_FAILCOUNT));
			assertEquals(expectedReadCount, nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_READCOUNT));
			assertNotNull(nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_BATCHSTARTTIME));
			assertNotNull(nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_BATCHENDTIME));
			assertNotNull(nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_BATCHDURATION));
			return null;
		});
	}

	/**
	 * Asserts the publication channel list metadata for an entity.
	 *
	 * @param entityNodeRef the published entity
	 * @param expectedStatus the expected list item status
	 * @param expectedBatchId the expected list item batch identifier
	 * @param expectedErrorPart the expected error message fragment, or {@code null}
	 * @param expectedAction the expected action, or {@code null}
	 */
	private void assertChannelListStatus(NodeRef entityNodeRef, String expectedStatus, String expectedBatchId, String expectedErrorPart,
			String expectedAction) {
		inReadTx(() -> {
			NodeRef channelListNodeRef = getChannelListNodeRef(entityNodeRef);
			assertNotNull(channelListNodeRef);
			assertEquals(expectedStatus, nodeService.getProperty(channelListNodeRef, PublicationModel.PROP_PUBCHANNELLIST_STATUS));
			assertEquals(expectedBatchId, nodeService.getProperty(channelListNodeRef, PublicationModel.PROP_PUBCHANNELLIST_BATCHID));
			assertEquals(expectedAction, nodeService.getProperty(channelListNodeRef, PublicationModel.PROP_PUBCHANNELLIST_ACTION));
			assertNotNull(nodeService.getProperty(channelListNodeRef, PublicationModel.PROP_PUBCHANNELLIST_PUBLISHEDDATE));
			String error = (String) nodeService.getProperty(channelListNodeRef, PublicationModel.PROP_PUBCHANNELLIST_ERROR);
			if (expectedErrorPart == null) {
				assertNull(error);
			} else {
				assertNotNull(error);
				assertTrue(error.contains(expectedErrorPart));
			}
			return null;
		});
	}

	/**
	 * Returns the publication channel list node for the given entity.
	 *
	 * @param entityNodeRef the entity node
	 * @return the associated publication channel list node
	 */
	private NodeRef getChannelListNodeRef(NodeRef entityNodeRef) {
		NodeRef listContainer = entityListDAO.getListContainer(entityNodeRef);
		assertNotNull(listContainer);
		NodeRef listNodeRef = entityListDAO.getList(listContainer, PublicationModel.TYPE_PUBLICATION_CHANNEL_LIST);
		assertNotNull(listNodeRef);
		NodeRef channelNodeRef = publicationChannelService.getChannelById(FormulationChannelService.FORMULATE_ENTITIES_CHANNEL_ID);
		assertNotNull(channelNodeRef);
		return entityListDAO.getListItem(listNodeRef, PublicationModel.ASSOC_PUBCHANNELLIST_CHANNEL, channelNodeRef);
	}

	@SuppressWarnings("unchecked")
	private void assertIsNotPublished(NodeRef entityNodeRef) {
		inReadTx(() -> {
			NodeRef channelNodeRef = publicationChannelService.getChannelById(FormulationChannelService.FORMULATE_ENTITIES_CHANNEL_ID);
			NodeRef listContainer = entityListDAO.getListContainer(entityNodeRef);
			if (listContainer != null) {
				NodeRef listNodeRef = entityListDAO.getList(listContainer, PublicationModel.TYPE_PUBLICATION_CHANNEL_LIST);
				if (listNodeRef != null) {
					NodeRef channelListNodeRef = entityListDAO.getListItem(listNodeRef, PublicationModel.ASSOC_PUBCHANNELLIST_CHANNEL, channelNodeRef);
					if (channelListNodeRef != null) {
						List<String> publishedChannelIds = (List<String>) nodeService.getProperty(entityNodeRef, PublicationModel.PROP_PUBLISHED_CHANNELIDS);
						assertTrue(publishedChannelIds == null || !publishedChannelIds.contains(FormulationChannelService.FORMULATE_ENTITIES_CHANNEL_ID));
					}
				}
			}
			return null;
		});
	}

	@SuppressWarnings("unchecked")
	private void assertIsPublished(NodeRef rawMaterialNodeRef) {
		inReadTx(() -> {
			NodeRef listContainer = entityListDAO.getListContainer(rawMaterialNodeRef);
			assertNotNull(listContainer);
			NodeRef listNodeRef = entityListDAO.getList(listContainer, PublicationModel.TYPE_PUBLICATION_CHANNEL_LIST);
			assertNotNull(listNodeRef);
			NodeRef channelNodeRef = publicationChannelService.getChannelById(FormulationChannelService.FORMULATE_ENTITIES_CHANNEL_ID);
			assertNotNull(channelNodeRef);
			NodeRef channelListNodeRef = entityListDAO.getListItem(listNodeRef, PublicationModel.ASSOC_PUBCHANNELLIST_CHANNEL, channelNodeRef);
			assertNotNull(channelListNodeRef);
			List<String> channelIds = (List<String>) nodeService.getProperty(rawMaterialNodeRef, PublicationModel.PROP_CHANNELIDS);
			assertTrue(channelIds != null && channelIds.contains(FormulationChannelService.FORMULATE_ENTITIES_CHANNEL_ID));
			List<String> publishedChannelIds = (List<String>) nodeService.getProperty(rawMaterialNodeRef, PublicationModel.PROP_PUBLISHED_CHANNELIDS);
			assertTrue(publishedChannelIds != null && publishedChannelIds.contains(FormulationChannelService.FORMULATE_ENTITIES_CHANNEL_ID));
			return null;
		});
	}

}
