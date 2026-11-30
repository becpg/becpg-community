package fr.becpg.test.repo.batch;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.batch.BatchProcessor;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.junit.After;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.batch.BatchInfo;
import fr.becpg.repo.batch.BatchPriority;
import fr.becpg.repo.batch.BatchQueueService;
import fr.becpg.repo.batch.BatchStep;
import fr.becpg.repo.batch.BatchStepAdapter;
import fr.becpg.repo.batch.EntityListBatchProcessWorkProvider;
import fr.becpg.test.RepoBaseTestCase;

public class BatchQueueServiceIT extends RepoBaseTestCase {

	private static final String WRITTEN_BEFORE_FAILURE = "written before failure";

	private static final String LEFTOVER_NAME_PREFIX = "batch-leftover-";

	private static final String SIMULATED_FAILURE = "Simulated failure after writing";

	@Autowired
	private BatchQueueService batchQueueService;

	@Override
	@After
	public void tearDown() throws Exception {
		waitForBatchQueueToDrain();
		super.tearDown();
	}
	
	@Test
	public void testBatchEnd() throws InterruptedException {
		
		AtomicInteger processedEntries = new AtomicInteger(0);
		BatchInfo batchInfo = new BatchInfo("batch.id", "batch.desc");
		BatchStep<Integer> step = new BatchStep<>();
		batchInfo.setWorkerThreads(1);
		step.setWorkProvider(new EntityListBatchProcessWorkProvider<Integer>(IntStream.range(0, 10).boxed().toList()));
		step.setProcessWorker(new BatchProcessor.BatchProcessWorkerAdaptor<Integer>() {
			@Override
			public void process(Integer entry) throws Throwable {
				processedEntries.addAndGet(1);
				Thread.sleep(500);
			}
		});
		
		batchQueueService.queueBatch(batchInfo, List.of(step));
		waitForBatchEnd(batchInfo);
		assertEquals(10, processedEntries.get());
		
		assertTrue(batchQueueService.getBatchesInQueue().isEmpty());
		assertNull(batchQueueService.getRunningBatchInfo());
	}
	
	@Test
	public void testCancelBatch() throws InterruptedException {
		
		AtomicInteger processedEntries = new AtomicInteger(0);
		AtomicBoolean cancelAccepted = new AtomicBoolean(false);
		BatchInfo batchInfo = new BatchInfo("batch.id", "batch.desc");
		batchInfo.setWorkerThreads(1);
		BatchStep<Integer> step = new BatchStep<>();
		step.setWorkProvider(new EntityListBatchProcessWorkProvider<Integer>(IntStream.range(0, 10).boxed().toList()));
		step.setProcessWorker(new BatchProcessor.BatchProcessWorkerAdaptor<Integer>() {
			@Override
			public void process(Integer entry) throws Throwable {
				processedEntries.addAndGet(1);
				if (processedEntries.get() == 5) {
					cancelAccepted.set(batchQueueService.cancelBatch(batchInfo.getBatchId()));
				}
				Thread.sleep(500);
			}
		});
		
		batchQueueService.queueBatch(batchInfo, List.of(step));
		waitForBatchEnd(batchInfo);
		assertEquals(5, processedEntries.get());
		assertTrue(cancelAccepted.get());
		assertFalse(batchQueueService.cancelBatch(batchInfo.getBatchId()));
		
		assertTrue(batchQueueService.getBatchesInQueue().isEmpty());
		assertNull(batchQueueService.getRunningBatchInfo());
	}
	
	@Test
	public void testCancelPausedBatch() throws InterruptedException {
		
		AtomicInteger lowProcessedEntries = new AtomicInteger(0);
		AtomicInteger highProcessedEntries = new AtomicInteger(0);
		AtomicBoolean cancelAccepted = new AtomicBoolean(false);
		
		BatchInfo lowBatchInfo = new BatchInfo("batch.low.id", "batch.low.desc");
		lowBatchInfo.setPriority(BatchPriority.LOW);
		lowBatchInfo.setWorkerThreads(1);
		BatchStep<Integer> lowStep = new BatchStep<>();
		lowStep.setWorkProvider(new EntityListBatchProcessWorkProvider<Integer>(IntStream.range(0, 10).boxed().toList()));
		lowStep.setProcessWorker(new BatchProcessor.BatchProcessWorkerAdaptor<Integer>() {
			@Override
			public void process(Integer entry) throws Throwable {
				lowProcessedEntries.addAndGet(1);
				Thread.sleep(500);
			}
		});
		
		batchQueueService.queueBatch(lowBatchInfo, List.of(lowStep));
		
		Thread.sleep(1000);
		
		BatchInfo highBatchInfo = new BatchInfo("batch.high.id", "batch.high.desc");
		highBatchInfo.setPriority(BatchPriority.HIGH);
		highBatchInfo.setWorkerThreads(1);
		BatchStep<Integer> highStep = new BatchStep<>();
		highStep.setWorkProvider(new EntityListBatchProcessWorkProvider<Integer>(IntStream.range(0, 10).boxed().toList()));
		highStep.setProcessWorker(new BatchProcessor.BatchProcessWorkerAdaptor<Integer>() {
			@Override
			public void process(Integer entry) throws Throwable {
				highProcessedEntries.addAndGet(1);
				if (highProcessedEntries.get() == 5) {
					cancelAccepted.set(batchQueueService.cancelBatch(lowBatchInfo.getBatchId()));
				}
				assertTrue(lowProcessedEntries.get() > 0);
				assertTrue(lowProcessedEntries.get() < 10);
				Thread.sleep(500);
			}
		});
		
		batchQueueService.queueBatch(highBatchInfo, List.of(highStep));
		
		waitForBatchEnd(highBatchInfo);
		assertEquals(10, highProcessedEntries.get());
		assertTrue(lowProcessedEntries.get() < 10);
		
		waitForBatchEnd(lowBatchInfo);
		assertTrue(lowProcessedEntries.get() < 10);
		assertTrue(cancelAccepted.get());
		
	}
	
	@Test
	public void testBatchPriority() throws InterruptedException {
		
		AtomicInteger lowProcessedEntries = new AtomicInteger(0);
		AtomicInteger mediumProcessedEntries = new AtomicInteger(0);
		AtomicInteger medium2ProcessedEntries = new AtomicInteger(0);
		AtomicInteger highProcessedEntries = new AtomicInteger(0);
		
		BatchInfo lowBatchInfo = new BatchInfo("batch.low.id", "batch.low.desc");
		lowBatchInfo.setPriority(BatchPriority.LOW);
		lowBatchInfo.setBatchSize(1);
		lowBatchInfo.setWorkerThreads(1);
		BatchStep<Integer> lowStep = new BatchStep<>();
		lowStep.setWorkProvider(new EntityListBatchProcessWorkProvider<Integer>(IntStream.range(0, 10).boxed().toList()));
		lowStep.setProcessWorker(new BatchProcessor.BatchProcessWorkerAdaptor<Integer>() {
			@Override
			public void process(Integer entry) throws Throwable {
				lowProcessedEntries.addAndGet(1);
				Thread.sleep(500);
			}
		});
		
		batchQueueService.queueBatch(lowBatchInfo, List.of(lowStep));
		
		Thread.sleep(1000);
		
		BatchInfo mediumBatchInfo = new BatchInfo("batch.medium.id", "batch.medium.desc");
		mediumBatchInfo.setPriority(BatchPriority.MEDIUM);
		mediumBatchInfo.setBatchSize(1);
		mediumBatchInfo.setWorkerThreads(1);
		BatchStep<Integer> mediumStep = new BatchStep<>();
		mediumStep.setWorkProvider(new EntityListBatchProcessWorkProvider<Integer>(IntStream.range(0, 10).boxed().toList()));
		mediumStep.setProcessWorker(new BatchProcessor.BatchProcessWorkerAdaptor<Integer>() {
			@Override
			public void process(Integer entry) throws Throwable {
				mediumProcessedEntries.addAndGet(1);
				assertTrue(lowProcessedEntries.get() > 0);
				assertTrue(lowProcessedEntries.get() < 10);
				assertEquals(0, medium2ProcessedEntries.get());
				Thread.sleep(500);
			}
		});
		
		batchQueueService.queueBatch(mediumBatchInfo, List.of(mediumStep));
		
		Thread.sleep(1000);
		
		BatchInfo highBatchInfo = new BatchInfo("batch.high.id", "batch.high.desc");
		highBatchInfo.setPriority(BatchPriority.HIGH);
		highBatchInfo.setBatchSize(1);
		highBatchInfo.setWorkerThreads(1);
		BatchStep<Integer> highStep = new BatchStep<>();
		highStep.setWorkProvider(new EntityListBatchProcessWorkProvider<Integer>(IntStream.range(0, 10).boxed().toList()));
		highStep.setProcessWorker(new BatchProcessor.BatchProcessWorkerAdaptor<Integer>() {
			@Override
			public void process(Integer entry) throws Throwable {
				highProcessedEntries.addAndGet(1);
				assertTrue(lowProcessedEntries.get() > 0);
				assertTrue(lowProcessedEntries.get() < 10);
				assertTrue(mediumProcessedEntries.get() > 0);
				assertTrue(mediumProcessedEntries.get() < 10);
				assertEquals(0, medium2ProcessedEntries.get());
				Thread.sleep(500);
			}
		});
		
		batchQueueService.queueBatch(highBatchInfo, List.of(highStep));
		
		BatchInfo medium2BatchInfo = new BatchInfo("batch.medium2.id", "batch.medium2.desc");
		medium2BatchInfo.setPriority(BatchPriority.MEDIUM);
		medium2BatchInfo.setBatchSize(1);
		medium2BatchInfo.setWorkerThreads(1);
		BatchStep<Integer> medium2Step = new BatchStep<>();
		medium2Step.setWorkProvider(new EntityListBatchProcessWorkProvider<Integer>(IntStream.range(0, 10).boxed().toList()));
		medium2Step.setProcessWorker(new BatchProcessor.BatchProcessWorkerAdaptor<Integer>() {
			@Override
			public void process(Integer entry) throws Throwable {
				medium2ProcessedEntries.addAndGet(1);
				assertTrue(lowProcessedEntries.get() > 0);
				assertTrue(lowProcessedEntries.get() < 10);
				assertEquals(10, mediumProcessedEntries.get());
				Thread.sleep(500);
			}
		});
		
		Thread.sleep(1000);
		
		batchQueueService.queueBatch(medium2BatchInfo, List.of(medium2Step));
		
		waitForBatchEnd(highBatchInfo);
		assertEquals(10, highProcessedEntries.get());
		assertTrue(lowProcessedEntries.get() < 10);
		assertTrue(mediumProcessedEntries.get() < 10);
		assertEquals(0, medium2ProcessedEntries.get());
		
		waitForBatchEnd(mediumBatchInfo);
		assertEquals(10, mediumProcessedEntries.get());
		assertTrue(lowProcessedEntries.get() < 10);
		assertTrue(medium2ProcessedEntries.get() < 10);
		
		waitForBatchEnd(medium2BatchInfo);
		assertEquals(10, medium2ProcessedEntries.get());
		assertTrue(lowProcessedEntries.get() < 10);
		
		waitForBatchEnd(lowBatchInfo);
		assertEquals(10, lowProcessedEntries.get());
		
	}
	
	@Test
	public void testBatchStepWithErrorHandling_AllSuccess() throws InterruptedException {
		// Create test nodes
		List<NodeRef> testNodes = createTestNodes(5);
		AtomicInteger processedCount = new AtomicInteger(0);
		
		BatchInfo batchInfo = new BatchInfo("test.error.batch", "test.error.batch.desc");
		batchInfo.setRunAsSystem(true);
		batchInfo.setWorkerThreads(1);
		
		BatchStep<NodeRef> step = batchQueueService.createBatchStepWithErrorHandling(
			batchInfo, 
			testNodes, 
			new BatchProcessor.BatchProcessWorkerAdaptor<NodeRef>() {
				@Override
				public void process(NodeRef entry) throws Throwable {
					processedCount.incrementAndGet();
					// Simulate successful processing
					nodeService.setProperty(entry, BeCPGModel.PROP_CODE, "processed");
				}
			}
		);
		
		batchQueueService.queueBatch(batchInfo, List.of(step));
		waitForBatchEnd(batchInfo);
		
		// All nodes should be processed successfully
		assertEquals(5, processedCount.get());
		
		// No nodes should have error markers
		for (NodeRef node : testNodes) {
			assertFalse(nodeService.hasAspect(node, BeCPGModel.ASPECT_BATCH_ERROR));
		}
	}
	
	@Test
	public void testBatchStepWithErrorHandling_SkipAlreadyFailed() throws InterruptedException {
		// Create test nodes
		List<NodeRef> testNodes = createTestNodes(3);
		AtomicInteger processedCount = new AtomicInteger(0);
		
		BatchInfo batchInfo = new BatchInfo("test.skip.batch", "test.skip.batch.desc");
		batchInfo.setRunAsSystem(true);
		batchInfo.setWorkerThreads(1);
		String batchFullId = batchInfo.getBatchId() + "|" + batchInfo.getBatchDescId();
		
		// Pre-mark node 1 as failed for this batch
		NodeRef preFailedNode = testNodes.get(1);
		inWriteTx(() -> {
			if (!nodeService.hasAspect(preFailedNode, BeCPGModel.ASPECT_BATCH_ERROR)) {
				nodeService.addAspect(preFailedNode, BeCPGModel.ASPECT_BATCH_ERROR, null);
			}
			nodeService.setProperty(preFailedNode, BeCPGModel.PROP_BATCH_ERROR_LOGS, "{\"" + batchFullId + "\":\"Pre-failed error\"}");
			return null;
		});
		
		BatchStep<NodeRef> step = batchQueueService.createBatchStepWithErrorHandling(
			batchInfo, 
			testNodes, 
			new BatchProcessor.BatchProcessWorkerAdaptor<NodeRef>() {
				@Override
				public void process(NodeRef entry) throws Throwable {
					processedCount.incrementAndGet();
					nodeService.setProperty(entry, BeCPGModel.PROP_CODE, "processed");
				}
			}
		);
		
		batchQueueService.queueBatch(batchInfo, List.of(step));
		waitForBatchEnd(batchInfo);
		
		// Only 2 nodes should be processed (node 1 should be skipped)
		assertEquals(2, processedCount.get());
		
		// Verify the pre-failed node still has the error marker
		String errorLogs = (String) nodeService.getProperty(preFailedNode, BeCPGModel.PROP_BATCH_ERROR_LOGS);
		assertNotNull(errorLogs);
		assertTrue(errorLogs.contains(batchFullId));
	}
	
	@Test
	public void testBatchStepWithErrorHandling_MultipleErrorIds() throws InterruptedException {
		// Create test nodes
		List<NodeRef> testNodes = createTestNodes(3);
		AtomicInteger processedCount = new AtomicInteger(0);
		
		// First batch - will fail on node 0
		BatchInfo batchInfo1 = new BatchInfo("test.multi.batch1", "test.multi.batch.desc");
		batchInfo1.setRunAsSystem(true);
		batchInfo1.setWorkerThreads(1);
		String batchFullId1 = batchInfo1.getBatchId() + "|" + batchInfo1.getBatchDescId();
		
		BatchStep<NodeRef> step1 = batchQueueService.createBatchStepWithErrorHandling(
			batchInfo1, 
			testNodes, 
			new BatchProcessor.BatchProcessWorkerAdaptor<NodeRef>() {
				@Override
				public void process(NodeRef entry) throws Throwable {
					processedCount.incrementAndGet();
					if (testNodes.indexOf(entry) == 0) {
						throw new RuntimeException("Error in batch 1");
					}
				}
			}
		);
		
		batchQueueService.queueBatch(batchInfo1, List.of(step1));
		waitForBatchEnd(batchInfo1);
		
		processedCount.set(0);
		
		// Second batch - will fail on node 0 again
		BatchInfo batchInfo2 = new BatchInfo("test.multi.batch2", "test.multi.batch.desc");
		batchInfo2.setRunAsSystem(true);
		batchInfo2.setWorkerThreads(1);
		String batchFullId2 = batchInfo2.getBatchId() + "|" + batchInfo2.getBatchDescId();
		
		BatchStep<NodeRef> step2 = batchQueueService.createBatchStepWithErrorHandling(
			batchInfo2, 
			testNodes, 
			new BatchProcessor.BatchProcessWorkerAdaptor<NodeRef>() {
				@Override
				public void process(NodeRef entry) throws Throwable {
					processedCount.incrementAndGet();
					if (testNodes.indexOf(entry) == 0) {
						throw new RuntimeException("Error in batch 2");
					}
				}
			}
		);
		
		batchQueueService.queueBatch(batchInfo2, List.of(step2));
		waitForBatchEnd(batchInfo2);
		
		// Check that node 0 has both error IDs in batchErrorLogs and batchErrorIds
		NodeRef failedNode = testNodes.get(0);
		String errorLogs = (String) nodeService.getProperty(failedNode, BeCPGModel.PROP_BATCH_ERROR_LOGS);
		
		assertNotNull(errorLogs);
		assertTrue(errorLogs.contains(batchFullId1));
		assertTrue(errorLogs.contains(batchFullId2));
		assertTrue(errorLogs.contains("Error in batch 1"));
		assertTrue(errorLogs.contains("Error in batch 2"));

		@SuppressWarnings("unchecked")
		List<String> nodeErrorIds = (List<String>) nodeService.getProperty(failedNode, BeCPGModel.PROP_BATCH_ERROR_IDS);
		assertNotNull(nodeErrorIds);
		assertEquals(2, nodeErrorIds.size());
		assertTrue(nodeErrorIds.contains(batchFullId1));
		assertTrue(nodeErrorIds.contains(batchFullId2));
	}

	@Test
	public void testBatchStepWithErrorHandling_NonTransactionalStep() throws InterruptedException {
		List<NodeRef> testNodes = createTestNodes(3);
		AtomicInteger processedCount = new AtomicInteger(0);

		BatchInfo batchInfo = new BatchInfo("test.nontx.batch", "test.nontx.batch.desc");
		batchInfo.setRunAsSystem(true);
		batchInfo.setWorkerThreads(1);
		String batchFullId = batchInfo.getBatchId() + "|" + batchInfo.getBatchDescId();

		BatchStep<NodeRef> step = batchQueueService.createBatchStepWithErrorHandling(
			batchInfo,
			testNodes,
			new BatchProcessor.BatchProcessWorkerAdaptor<NodeRef>() {
				@Override
				public void process(NodeRef entry) throws Throwable {
					processedCount.incrementAndGet();
					if (testNodes.indexOf(entry) == 0) {
						throw new RuntimeException("Error in non transactional step");
					}
				}
			}
		);
		step.setTransactional(false);

		batchQueueService.queueBatch(batchInfo, List.of(step));
		waitForBatchEnd(batchInfo);

		assertEquals(3, processedCount.get());

		NodeRef failedNode = testNodes.get(0);
		@SuppressWarnings("unchecked")
		List<String> nodeErrorIds = (List<String>) nodeService.getProperty(failedNode, BeCPGModel.PROP_BATCH_ERROR_IDS);
		assertNotNull(nodeErrorIds);
		assertTrue(nodeErrorIds.contains(batchFullId));

		String errorLogs = (String) nodeService.getProperty(failedNode, BeCPGModel.PROP_BATCH_ERROR_LOGS);
		assertNotNull(errorLogs);
		assertTrue(errorLogs.contains("Error in non transactional step"));
	}
	
	@Test
	public void testBatchStepWithErrorHandling_RollsBackFailedEntry() throws InterruptedException {
		List<NodeRef> testNodes = createTestNodes(2);
		NodeRef failingNode = testNodes.get(0);
		List<NodeRef> handledErrors = new CopyOnWriteArrayList<>();
		BatchInfo batchInfo = new BatchInfo("test.rollback.batch", "test.rollback.batch.desc");
		batchInfo.setBatchSize(1);

		runBatchWritingThenFailingOn(batchInfo, testNodes, failingNode, handledErrors);

		assertFalse("The writes of the failed entry must be rolled back", hasWrites(failingNode));
		assertTrue(isFlaggedInError(failingNode, batchInfo));
		assertEquals(List.of(failingNode), handledErrors);
		assertTrue(hasAllWrites(testNodes.get(1)));
		assertFalse(isFlaggedInError(testNodes.get(1), batchInfo));
	}

	@Test
	public void testBatchStepWithErrorHandling_FailedEntryKeepsWritesOfItsBatchSiblings() throws InterruptedException {
		List<NodeRef> testNodes = createTestNodes(3);
		NodeRef failingNode = testNodes.get(1);
		List<NodeRef> handledErrors = new CopyOnWriteArrayList<>();
		BatchInfo batchInfo = new BatchInfo("test.rollback.sibling.batch", "test.rollback.sibling.batch.desc");
		batchInfo.setBatchSize(3);

		runBatchWritingThenFailingOn(batchInfo, testNodes, failingNode, handledErrors);

		assertFalse("The writes of the failed entry must be rolled back", hasWrites(failingNode));
		assertTrue(isFlaggedInError(failingNode, batchInfo));
		assertTrue(hasAllWrites(testNodes.get(0)));
		assertTrue(hasAllWrites(testNodes.get(2)));
	}

	@Test
	public void testRetryBatchInError() throws InterruptedException {
		// Create test nodes
		List<NodeRef> testNodes = createTestNodes(3);
		
		BatchInfo batchInfo = new BatchInfo("test.retry.batch", "test.retry.batch.desc");
		batchInfo.setRunAsSystem(true);
		batchInfo.setWorkerThreads(1);
		String batchFullId = batchInfo.getBatchId() + "|" + batchInfo.getBatchDescId();
		
		// First run - fail all nodes
		BatchStep<NodeRef> step1 = batchQueueService.createBatchStepWithErrorHandling(
			batchInfo, 
			testNodes, 
			new BatchProcessor.BatchProcessWorkerAdaptor<NodeRef>() {
				@Override
				public void process(NodeRef entry) throws Throwable {
					throw new RuntimeException("Simulated error");
				}
			}
		);
		
		batchQueueService.queueBatch(batchInfo, List.of(step1));
		waitForBatchEnd(batchInfo);
		
		// Verify all nodes have error markers, batchErrorIds and error logs
		for (NodeRef node : testNodes) {
			assertTrue(inReadTx(() -> nodeService.hasAspect(node, BeCPGModel.ASPECT_BATCH_ERROR)));
			String errorLogs = inReadTx(() -> (String) nodeService.getProperty(node, BeCPGModel.PROP_BATCH_ERROR_LOGS));
			assertNotNull(errorLogs);
			assertTrue(errorLogs.contains("Simulated error"));
			@SuppressWarnings("unchecked")
			List<String> errorIds = inReadTx(() -> (List<String>) nodeService.getProperty(node, BeCPGModel.PROP_BATCH_ERROR_IDS));
			assertNotNull(errorIds);
			assertTrue(errorIds.contains(batchFullId));
		}

		// Verify viewErrors JSON structure
		String viewErrorsJson = inReadTx(() -> batchQueueService.viewErrors(batchFullId));
		assertNotNull(viewErrorsJson);
		assertTrue(viewErrorsJson.contains("test.retry.batch"));
		assertTrue(viewErrorsJson.contains("Simulated error"));
		assertTrue(viewErrorsJson.contains("entities"));
		
		// Retry single entity first
		NodeRef singleNode = testNodes.get(0);
		BatchInfo singleRetryBatch = batchQueueService.retryBatchEntryInError(batchFullId, singleNode);
		waitForBatchEnd(singleRetryBatch);
		
		// Verify single entity has error removed from both properties
		String singleErrorLogs = inReadTx(() -> (String) nodeService.getProperty(singleNode, BeCPGModel.PROP_BATCH_ERROR_LOGS));
		assertTrue(singleErrorLogs == null || !singleErrorLogs.contains(batchFullId));
		@SuppressWarnings("unchecked")
		List<String> singleErrorIds = inReadTx(() -> (List<String>) nodeService.getProperty(singleNode, BeCPGModel.PROP_BATCH_ERROR_IDS));
		assertTrue(singleErrorIds == null || !singleErrorIds.contains(batchFullId));
		
		// Retry the rest of the batch
		batchInfo = batchQueueService.retryBatchInError(batchFullId);
		waitForBatchEnd(batchInfo);
		
		// Verify error markers, batchErrorIds and error logs are removed for all
		for (NodeRef node : testNodes) {
			String nodeErrorLogs = inReadTx(() -> (String) nodeService.getProperty(node, BeCPGModel.PROP_BATCH_ERROR_LOGS));
			if (nodeErrorLogs != null) {
				assertFalse(nodeErrorLogs.contains(batchFullId));
			}
			@SuppressWarnings("unchecked")
			List<String> nodeErrorIds = inReadTx(() -> (List<String>) nodeService.getProperty(node, BeCPGModel.PROP_BATCH_ERROR_IDS));
			if (nodeErrorIds != null) {
				assertFalse(nodeErrorIds.contains(batchFullId));
			}
			assertFalse(inReadTx(() -> nodeService.hasAspect(node, BeCPGModel.ASPECT_BATCH_ERROR)));
		}
	}
	
	@Test
	public void testBatchStepWithErrorHandling_SkipDeletedNode() throws InterruptedException {
		List<NodeRef> testNodes = createTestNodes(3);
		NodeRef deletedNode = testNodes.get(1);
		AtomicInteger processedCount = new AtomicInteger(0);
		AtomicBoolean stepInError = new AtomicBoolean(false);
		
		inWriteTx(() -> {
			nodeService.deleteNode(deletedNode);
			return null;
		});
		
		BatchInfo batchInfo = new BatchInfo("test.deleted.batch", "test.deleted.batch.desc");
		batchInfo.setRunAsSystem(true);
		batchInfo.setWorkerThreads(1);
		
		BatchStep<NodeRef> step = batchQueueService.createBatchStepWithErrorHandling(
			batchInfo, 
			testNodes, 
			new BatchProcessor.BatchProcessWorkerAdaptor<NodeRef>() {
				@Override
				public void process(NodeRef entry) throws Throwable {
					processedCount.incrementAndGet();
					nodeService.setProperty(entry, BeCPGModel.PROP_CODE, "processed");
				}
			}
		);
		
		step.setBatchStepListener(new BatchStepAdapter() {
			@Override
			public void onError(String lastErrorEntryId, String lastError) {
				stepInError.set(true);
			}
		});
		
		batchQueueService.queueBatch(batchInfo, List.of(step));
		waitForBatchEnd(batchInfo);
		
		// The deleted node is skipped instead of failing the batch over and over
		assertEquals(2, processedCount.get());
		assertFalse("Deleted node should not be reported as a batch error", stepInError.get());
	}
	
	@Test
	public void testPausedBatchResumeOrder() throws InterruptedException {
		AtomicInteger mediumProcessed = new AtomicInteger(0);
		AtomicInteger lowProcessed = new AtomicInteger(0);
		AtomicInteger mediumProcessedWhenLowStarted = new AtomicInteger(-1);
		
		BatchInfo mediumBatchInfo = new BatchInfo("batch.starved.medium.id", "batch.starved.medium.desc");
		mediumBatchInfo.setPriority(BatchPriority.MEDIUM);
		mediumBatchInfo.setBatchSize(1);
		mediumBatchInfo.setWorkerThreads(1);
		BatchStep<Integer> mediumStep = new BatchStep<>();
		mediumStep.setWorkProvider(new EntityListBatchProcessWorkProvider<Integer>(IntStream.range(0, 10).boxed().toList()));
		mediumStep.setProcessWorker(new BatchProcessor.BatchProcessWorkerAdaptor<Integer>() {
			@Override
			public void process(Integer entry) throws Throwable {
				mediumProcessed.addAndGet(1);
				Thread.sleep(500);
			}
		});
		
		batchQueueService.queueBatch(mediumBatchInfo, List.of(mediumStep));
		
		Thread.sleep(1000);
		
		BatchInfo highBatchInfo = new BatchInfo("batch.starved.high.id", "batch.starved.high.desc");
		highBatchInfo.setPriority(BatchPriority.HIGH);
		highBatchInfo.setBatchSize(1);
		highBatchInfo.setWorkerThreads(1);
		BatchStep<Integer> highStep = new BatchStep<>();
		highStep.setWorkProvider(new EntityListBatchProcessWorkProvider<Integer>(IntStream.range(0, 5).boxed().toList()));
		highStep.setProcessWorker(new BatchProcessor.BatchProcessWorkerAdaptor<Integer>() {
			@Override
			public void process(Integer entry) throws Throwable {
				Thread.sleep(500);
			}
		});
		
		// The high priority batch preempts the medium one, which is paused first
		batchQueueService.queueBatch(highBatchInfo, List.of(highStep));
		
		Thread.sleep(1000);
		
		BatchInfo lowBatchInfo = new BatchInfo("batch.starved.low.id", "batch.starved.low.desc");
		lowBatchInfo.setPriority(BatchPriority.LOW);
		lowBatchInfo.setBatchSize(1);
		lowBatchInfo.setWorkerThreads(1);
		BatchStep<Integer> lowStep = new BatchStep<>();
		lowStep.setWorkProvider(new EntityListBatchProcessWorkProvider<Integer>(IntStream.range(0, 5).boxed().toList()));
		lowStep.setProcessWorker(new BatchProcessor.BatchProcessWorkerAdaptor<Integer>() {
			@Override
			public void process(Integer entry) throws Throwable {
				mediumProcessedWhenLowStarted.compareAndSet(-1, mediumProcessed.get());
				lowProcessed.addAndGet(1);
				Thread.sleep(200);
			}
		});
		
		// The low priority batch pauses itself behind the high priority one
		batchQueueService.queueBatch(lowBatchInfo, List.of(lowStep));
		
		waitForBatchEnd(highBatchInfo);
		waitForBatchEnd(mediumBatchInfo);
		waitForBatchEnd(lowBatchInfo);
		
		assertEquals(10, mediumProcessed.get());
		assertEquals(5, lowProcessed.get());
		
		// The medium batch was paused first: it must resume before the low priority one
		assertEquals("Low priority batch resumed before the starved medium one", 10, mediumProcessedWhenLowStarted.get());
	}
	
	private List<NodeRef> createTestNodes(int count) {
		return inWriteTx(() -> {
			List<NodeRef> nodes = new ArrayList<>();
			for (int i = 0; i < count; i++) {
				NodeRef node = createEntity(i);
				nodes.add(node);
			}
			return nodes;
		});
	}
	
	private NodeRef createEntity(int index) {
		// Create a simple node for testing
		// Adjust according to your entity creation method
		return nodeService.createNode(
			getTestFolderNodeRef(),
			ContentModel.ASSOC_CONTAINS,
			ContentModel.ASSOC_CONTAINS,
			ContentModel.TYPE_CONTENT
		).getChildRef();
	}

	/**
	 * Queues an error handling batch whose worker writes on every entry and next to it, then fails on one of them.
	 */
	private void runBatchWritingThenFailingOn(BatchInfo batchInfo, List<NodeRef> entries, NodeRef failingEntry, List<NodeRef> handledErrors)
			throws InterruptedException {
		batchInfo.setRunAsSystem(true);
		batchInfo.setWorkerThreads(1);

		BatchStep<NodeRef> step = batchQueueService.createBatchStepWithErrorHandling(batchInfo, entries,
				new BatchProcessor.BatchProcessWorkerAdaptor<NodeRef>() {
					@Override
					public void process(NodeRef entry) throws Throwable {
						nodeService.setProperty(entry, ContentModel.PROP_TITLE, WRITTEN_BEFORE_FAILURE);
						createLeftover(entry);
						if (entry.equals(failingEntry)) {
							throw new IllegalStateException(SIMULATED_FAILURE);
						}
					}
				}, (entry, throwable) -> handledErrors.add(entry));

		batchQueueService.queueBatch(batchInfo, List.of(step));
		waitForBatchEnd(batchInfo);
	}

	private void createLeftover(NodeRef entry) {
		String name = LEFTOVER_NAME_PREFIX + entry.getId();
		nodeService.createNode(getTestFolderNodeRef(), ContentModel.ASSOC_CONTAINS,
				QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, name), ContentModel.TYPE_CONTENT,
				Map.of(ContentModel.PROP_NAME, name));
	}

	private boolean hasWrites(NodeRef entry) {
		return inReadTx(() -> (nodeService.getProperty(entry, ContentModel.PROP_TITLE) != null)
				|| (nodeService.getChildByName(getTestFolderNodeRef(), ContentModel.ASSOC_CONTAINS, LEFTOVER_NAME_PREFIX + entry.getId()) != null));
	}

	private boolean hasAllWrites(NodeRef entry) {
		return inReadTx(() -> (nodeService.getProperty(entry, ContentModel.PROP_TITLE) != null)
				&& (nodeService.getChildByName(getTestFolderNodeRef(), ContentModel.ASSOC_CONTAINS, LEFTOVER_NAME_PREFIX + entry.getId()) != null));
	}

	@SuppressWarnings("unchecked")
	private boolean isFlaggedInError(NodeRef entry, BatchInfo batchInfo) {
		String batchFullId = batchInfo.getBatchId() + "|" + batchInfo.getBatchDescId();
		List<String> errorIds = inReadTx(() -> (List<String>) nodeService.getProperty(entry, BeCPGModel.PROP_BATCH_ERROR_IDS));
		return (errorIds != null) && errorIds.contains(batchFullId);
	}

	@Test
	public void testPausedBatchResumeState() throws InterruptedException {
		AtomicInteger highProcessed = new AtomicInteger(0);
		AtomicInteger lowProcessed = new AtomicInteger(0);

		BatchInfo highBatchInfo = new BatchInfo("batch.high.id", "batch.high.desc");
		highBatchInfo.setPriority(BatchPriority.HIGH);
		highBatchInfo.setWorkerThreads(1);
		BatchStep<Integer> highStep = new BatchStep<>();
		highStep.setWorkProvider(new EntityListBatchProcessWorkProvider<Integer>(IntStream.range(0, 5).boxed().toList()));
		highStep.setProcessWorker(new BatchProcessor.BatchProcessWorkerAdaptor<Integer>() {
			@Override
			public void process(Integer entry) throws Throwable {
				highProcessed.addAndGet(1);
				Thread.sleep(500);
			}
		});

		BatchInfo lowBatchInfo = new BatchInfo("batch.low.id", "batch.low.desc");
		lowBatchInfo.setPriority(BatchPriority.LOW);
		lowBatchInfo.setWorkerThreads(1);
		BatchStep<Integer> lowStep = new BatchStep<>();
		lowStep.setWorkProvider(new EntityListBatchProcessWorkProvider<Integer>(IntStream.range(0, 10).boxed().toList()));
		lowStep.setProcessWorker(new BatchProcessor.BatchProcessWorkerAdaptor<Integer>() {
			@Override
			public void process(Integer entry) throws Throwable {
				lowProcessed.addAndGet(1);
				Thread.sleep(500);
			}
		});

		// 1. Queue high priority batch
		batchQueueService.queueBatch(highBatchInfo, List.of(highStep));
		Thread.sleep(500); // Allow it to start running

		// 2. Queue low priority batch (it will start and pause immediately because high is running)
		batchQueueService.queueBatch(lowBatchInfo, List.of(lowStep));
		Thread.sleep(1000); // Allow it to register as paused

		// Verify it is in the queue list because it is paused
		assertFalse(batchQueueService.getBatchesInQueue().isEmpty());

		// 3. Wait for the high priority batch to finish
		waitForBatchEnd(highBatchInfo);
		assertEquals(5, highProcessed.get());

		// 4. Wait a bit for the low priority batch to resume and start processing
		Thread.sleep(1000);
		assertTrue(lowProcessed.get() > 0);

		// 5. At this point, the low priority batch is running.
		// It should be reported as the running batch, NOT be in the queue list.
		assertNotNull("Running batch info should not be null", batchQueueService.getRunningBatchInfo());
		assertTrue("Running batch info should contain low batch id", batchQueueService.getRunningBatchInfo().contains("batch.low.id"));
		assertTrue("Queue should be empty for the low batch since it is now running", batchQueueService.getBatchesInQueue().isEmpty());

		// Cleanup
		waitForBatchEnd(lowBatchInfo);
	}
	
}
