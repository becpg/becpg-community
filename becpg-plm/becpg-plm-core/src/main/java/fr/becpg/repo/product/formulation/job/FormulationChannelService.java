package fr.becpg.repo.product.formulation.job;

import java.lang.management.ManagementFactory;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import org.alfresco.error.ExceptionStackUtil;
import org.alfresco.model.ContentModel;
import org.alfresco.query.PagingRequest;
import org.alfresco.query.PagingResults;
import org.alfresco.repo.batch.BatchProcessor;
import org.alfresco.repo.node.integrity.IntegrityChecker;
import org.alfresco.repo.policy.BehaviourFilter;
import org.alfresco.repo.security.authentication.AbstractAuthenticationService;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.repo.transaction.RetryingTransactionHelper;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.NamespacePrefixResolver;
import org.alfresco.service.namespace.QName;
import org.alfresco.service.transaction.TransactionService;
import org.alfresco.util.transaction.TransactionListenerAdapter;
import org.alfresco.util.transaction.TransactionSupportUtil;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StopWatch;

import com.sun.management.OperatingSystemMXBean;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.MPMModel;
import fr.becpg.model.PLMModel;
import fr.becpg.model.PublicationModel;
import fr.becpg.model.ReportModel;
import fr.becpg.model.SecurityModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.batch.BatchInfo;
import fr.becpg.repo.batch.BatchPriority;
import fr.becpg.repo.batch.BatchQueuePlugin;
import fr.becpg.repo.batch.BatchQueueService;
import fr.becpg.repo.batch.BatchStep;
import fr.becpg.repo.batch.BatchStepAdapter;
import fr.becpg.repo.batch.EntityListBatchProcessWorkProvider;
import fr.becpg.repo.batch.WorkProviderFactory;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.entity.datalist.WUsedListService;
import fr.becpg.repo.entity.datalist.WUsedListService.WUsedOperator;
import fr.becpg.repo.entity.datalist.data.MultiLevelListData;
import fr.becpg.repo.formulation.FormulatedEntity;
import fr.becpg.repo.formulation.FormulationService;
import fr.becpg.repo.product.formulation.SecurityFormulationHandler;
import fr.becpg.repo.publication.ChannelData;
import fr.becpg.repo.publication.PublicationChannelService;
import fr.becpg.repo.publication.PublicationChannelService.PublicationChannelAction;
import fr.becpg.repo.publication.PublicationChannelService.PublicationChannelStatus;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.L2CacheSupport;
import fr.becpg.repo.repository.RepositoryEntity;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.security.data.ACLGroupData;
import fr.becpg.repo.security.data.dataList.ACLEntryDataItem;
import fr.becpg.repo.system.SystemConfigurationService;
import fr.becpg.util.BeCPGTransactionUtil;

/**
 * <p>FormulationChannelService class.</p>
 *
 * @author matthieu
 */
@Service("formulationChannelService")
public class FormulationChannelService implements BatchQueuePlugin {

	/** Constant <code>REFORMULATE_BATCH_DESC_ID="becpg.batch.formulation.channel.formula"{trunked}</code> */
	public static final String REFORMULATE_BATCH_DESC_ID = "becpg.batch.formulation.channel.formulateEntities";

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(FormulationChannelService.class);

	/** Runs after the level 0 listeners, hence after the entity catalog policy has notified the channels. */
	private static final int AFTER_CATALOG_NOTIFICATION_PRIORITY = 1;

	/** Constant <code>FORMULATE_ENTITIES_CHANNEL_ID="formulate-entities"</code> */
	public static final String FORMULATE_ENTITIES_CHANNEL_ID = "formulate-entities";
	
	/** Constant <code>REFORMULATE_BATCH_ID="reformulateChangedEntities"</code> */
	public static final String REFORMULATE_BATCH_ID = "reformulateChangedEntities";

	/**
	 * What the channel does with a product it found.
	 */
	private enum ChannelProductAction {
		/** The product changed since its last formulation: formulate it, then its where-used products. */
		FORMULATE,
		/** The product is up to date, typically formulated by hand: publish it and formulate its where-used products. */
		PUBLISH_AND_PROPAGATE,
		/** The product is archived: only publish it. */
		PUBLISH_ONLY,
		/** The product changed too recently: leave it untouched so that a later run picks it up again. */
		WAIT;
		
		private boolean isFormulate() {
			return this == FORMULATE;
		}

		private boolean isPublish() {
			return this == PUBLISH_AND_PROPAGATE || this == PUBLISH_ONLY;
		}

		private boolean isPropagate() {
			return this == FORMULATE || this == PUBLISH_AND_PROPAGATE;
		}
	}

	private BatchQueueService batchQueueService;

	private PublicationChannelService publicationChannelService;

	private SystemConfigurationService systemConfigurationService;
	
	private TransactionService transactionService;

	private NodeService nodeService;

	private AlfrescoRepository<RepositoryEntity> alfrescoRepository;

	private EntityDictionaryService entityDictionaryService;
	
	private WUsedListService wUsedListService;
	
	private FormulationService<FormulatedEntity> formulationService;
	
	private BehaviourFilter policyBehaviourFilter;

	private NamespacePrefixResolver namespacePrefixResolver;
	
	private AbstractAuthenticationService authenticationService;

	private Integer reformulateWorkerThreads;

	private Integer reformulateBatchSize;
	
	/**
	 * <p>Constructor for FormulationChannelService.</p>
	 *
	 * @param batchQueueService a {@link fr.becpg.repo.batch.BatchQueueService} object
	 * @param publicationChannelService a {@link fr.becpg.repo.publication.PublicationChannelService} object
	 * @param systemConfigurationService a {@link fr.becpg.repo.system.SystemConfigurationService} object
	 * @param transactionService a {@link org.alfresco.service.transaction.TransactionService} object
	 * @param nodeService a {@link org.alfresco.service.cmr.repository.NodeService} object
	 * @param alfrescoRepository a {@link fr.becpg.repo.repository.AlfrescoRepository} object
	 * @param entityDictionaryService a {@link fr.becpg.repo.entity.EntityDictionaryService} object
	 * @param wUsedListService a {@link fr.becpg.repo.entity.datalist.WUsedListService} object
	 * @param formulationService a {@link fr.becpg.repo.formulation.FormulationService} object
	 * @param policyBehaviourFilter a {@link org.alfresco.repo.policy.BehaviourFilter} object
	 * @param namespacePrefixResolver a {@link org.alfresco.service.namespace.NamespacePrefixResolver} object
	 * @param authenticationService a {@link org.alfresco.repo.security.authentication.AbstractAuthenticationService} object
	 * @param reformulateWorkerThreads a {@link java.lang.Integer} object
	 * @param reformulateBatchSize a {@link java.lang.Integer} object
	 */
	public FormulationChannelService(BatchQueueService batchQueueService, PublicationChannelService publicationChannelService,
			SystemConfigurationService systemConfigurationService, TransactionService transactionService,
			@Qualifier("nodeService") NodeService nodeService, AlfrescoRepository<RepositoryEntity> alfrescoRepository,
			EntityDictionaryService entityDictionaryService, WUsedListService wUsedListService,
			FormulationService<FormulatedEntity> formulationService, @Qualifier("policyBehaviourFilter") BehaviourFilter policyBehaviourFilter,
			@Qualifier("namespaceService") NamespacePrefixResolver namespacePrefixResolver,
			@Qualifier("authenticationService") AbstractAuthenticationService authenticationService,
			@Value("${becpg.batch.automaticECO.reformulateChangedEntities.workerThreads}") Integer reformulateWorkerThreads,
			@Value("${becpg.batch.automaticECO.reformulateChangedEntities.batchSize}") Integer reformulateBatchSize) {
		super();
		this.batchQueueService = batchQueueService;
		this.publicationChannelService = publicationChannelService;
		this.systemConfigurationService = systemConfigurationService;
		this.transactionService = transactionService;
		this.nodeService = nodeService;
		this.alfrescoRepository = alfrescoRepository;
		this.entityDictionaryService = entityDictionaryService;
		this.wUsedListService = wUsedListService;
		this.formulationService = formulationService;
		this.policyBehaviourFilter = policyBehaviourFilter;
		this.namespacePrefixResolver = namespacePrefixResolver;
		this.authenticationService = authenticationService;
		this.reformulateWorkerThreads = reformulateWorkerThreads;
		this.reformulateBatchSize = reformulateBatchSize;
	}

	/**
	 * <p>statesToRegister.</p>
	 *
	 * @return a {@link java.lang.String} object
	 */
	private String statesToRegister() {
		return systemConfigurationService.confValue("beCPG.eco.automatic.states");
	}
	
	/**
	 * <p>minHoursSinceModification.</p>
	 *
	 * @return a {@link java.lang.Integer} object
	 */
	private Integer minHoursSinceModification() {
		return Integer.parseInt(systemConfigurationService.confValue("beCPG.formulation.channel.minHoursSinceModification"));
	}
	
	/**
	 * <p>maxProductsToFormulate.</p>
	 *
	 * @return a {@link java.lang.Integer} object
	 */
	private Integer maxProductsToFormulate() {
		return Integer.parseInt(systemConfigurationService.confValue("beCPG.formulation.channel.maxProducts"));
	}
	
	/**
	 * <p>maxCpuUsage.</p>
	 *
	 * @return a {@link java.lang.Double} object
	 */
	private Double maxCpuUsage() {
		String configValue = systemConfigurationService.confValue("beCPG.formulation.channel.maxCpuUsage");
	    return Double.parseDouble(configValue) / 100;
	}
	
	/**
	 * <p>force.</p>
	 *
	 * @return a {@link java.lang.Boolean} object
	 */
	private Boolean force() {
		String configValue = systemConfigurationService.confValue("beCPG.formulation.channel.force");
		return Boolean.parseBoolean(configValue);
	}
	
	/**
	 * <p>maxActiveUsers.</p>
	 *
	 * @return a {@link java.lang.Integer} object
	 */
	private Integer maxActiveUsers() {
		return Integer.parseInt(systemConfigurationService.confValue("beCPG.formulation.channel.maxActiveUsers"));
	}
	
	/**
	 * <p>excludedTimeSlot.</p>
	 *
	 * @return a {@link java.lang.String} object
	 */
	private String excludedTimeSlot() {
		return systemConfigurationService.confValue("beCPG.formulation.channel.excludedTimeSlot");
	}
	
	/**
	 * <p>isEnabled.</p>
	 *
	 * @return a {@link java.lang.Boolean} object
	 */
	private Boolean isEnabled() {
		return Boolean.parseBoolean(systemConfigurationService.confValue("beCPG.formulation.channel.enable"));
	}
	
	/**
	 * <p>enforceACL.</p>
	 *
	 * @return a boolean
	 */
	private boolean enforceACL() {
		return Boolean.parseBoolean(systemConfigurationService.confValue("beCPG.formulation.security.enforceACL"));
	}
	
	/**
	 * <p>formulateEntities.</p>
	 *
	 * @return a {@link fr.becpg.repo.batch.BatchInfo} object
	 */
	public BatchInfo formulateEntities() {
		if (Boolean.TRUE.equals(isEnabled())) {
			return reformulateEntities();
		}
		return null;
	}
	
	/**
	 * <p>reformulateEntities.</p>
	 *
	 * @return a {@link fr.becpg.repo.batch.BatchInfo} object
	 */
	public BatchInfo reformulateEntities() {
		
		// Check if system conditions allow batch to run
		if (!shouldRunBatch()) {
			if (logger.isDebugEnabled()) {
				logger.debug("Batch execution skipped due to system conditions");
			}
			return null;
		}
		
		BatchInfo batchInfo = new BatchInfo(REFORMULATE_BATCH_ID, REFORMULATE_BATCH_DESC_ID);
		batchInfo.setRunAsSystem(true);
		batchInfo.setWorkerThreads(reformulateWorkerThreads != null ? reformulateWorkerThreads : 1);
		batchInfo.setBatchSize(reformulateBatchSize != null ? reformulateBatchSize : 1);
		batchInfo.setPriority(BatchPriority.LOW);
		
		if (batchQueueService.isBatchInQueue(batchInfo)) {
			logger.info("reformulateChangedEntities batch is already in queue");
			return null;
		}
		
		NodeRef channelNodeRef = publicationChannelService.getChannelById(FORMULATE_ENTITIES_CHANNEL_ID);
		if (channelNodeRef == null) {
			if (logger.isDebugEnabled()) {
				logger.debug("Publication channel not found: " + FORMULATE_ENTITIES_CHANNEL_ID);
			}
			return null;
		}
		Integer newBatchId = 1;
		String lastBatchId = (String) nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_BATCHID);
		if (lastBatchId != null) {
			try {
				newBatchId = Integer.parseInt(lastBatchId) + 1;
			} catch (NumberFormatException e) {
				logger.warn("Invalid last batch ID format: " + lastBatchId + ". Using default value: 1");
			}
		}
		String batchId = String.valueOf(newBatchId);
		
		PagingResults<NodeRef> results = publicationChannelService.getEntitiesByChannel(channelNodeRef, new PagingRequest(maxProductsToFormulate()));
		List<NodeRef> channelProducts = results.getPage();
		logger.info("Channel products to scan: " + channelProducts.size());

		List<NodeRef> markedSecurityRules = new ArrayList<>();
		
		Set<NodeRef> impactedProducts = new HashSet<>();
		List<NodeRef> toFormulateProducts = new ArrayList<>();
		Set<NodeRef> toFormulateProductsSet = new HashSet<>();
		List<NodeRef> toPublishProducts = new ArrayList<>();
		Set<NodeRef> toPublishProductsSet = new HashSet<>();
		for (NodeRef channelProduct : channelProducts) {
			Date referenceDate = extractReferenceDate(channelProduct);
			if (SecurityModel.TYPE_ACL_GROUP.equals(nodeService.getType(channelProduct))) {
				markedSecurityRules.add(channelProduct);
				impactedProducts.addAll(getSecurityRuleProducts(channelProduct, referenceDate));
			} else {
				ChannelProductAction channelProductAction = evaluateChannelProductAction(channelProduct);
				if (logger.isDebugEnabled()) {
					logger.debug("Channel product " + channelProduct + " action: " + channelProductAction + ", reference date: " + referenceDate);
				}
				if (channelProductAction.isFormulate() && toFormulateProductsSet.add(channelProduct)) {
					toFormulateProducts.add(channelProduct);
				}
				if (channelProductAction.isPublish() && toPublishProductsSet.add(channelProduct)) {
					toPublishProducts.add(channelProduct);
				}
				if (channelProductAction.isPropagate()) {
					impactedProducts.addAll(getWhereUsedProducts(channelProduct, referenceDate));
				}
			}
		}
		logger.info("Impacted products to mark: " + impactedProducts.size());
		
		List<BatchStep<NodeRef>> steps = new ArrayList<>();
		
		BatchStep<NodeRef> retryProductsStep = new BatchStep<>();
		retryProductsStep.setStepDescId("becpg.batch.formulation.channel.formulateEntities.retryProducts");
		retryProductsStep.setWorkProvider(new EntityListBatchProcessWorkProvider<>(new ArrayList<>(toFormulateProducts)));
		retryProductsStep.setProcessWorker(new BatchProcessor.BatchProcessWorkerAdaptor<>() {
			@Override
			public void process(NodeRef entityNodeRef) throws Throwable {
				policyBehaviourFilter.disableBehaviour(ContentModel.ASPECT_AUDITABLE);
				tolerateInvalidEntityProperties();
				NodeRef channelListItem = publicationChannelService.getOrCreateChannelListNodeRef(entityNodeRef, FORMULATE_ENTITIES_CHANNEL_ID);
				String action = (String) nodeService.getProperty(channelListItem, PublicationModel.PROP_PUBCHANNELLIST_ACTION);
				if (PublicationChannelAction.RETRY.toString().equals(action)) {
					String batchFullId = REFORMULATE_BATCH_ID + "|" + REFORMULATE_BATCH_DESC_ID;
					batchQueueService.clearBatchError(entityNodeRef, batchFullId);
					logger.info("Retrying formulation for product: " + entityNodeRef);
					nodeService.setProperty(channelListItem, PublicationModel.PROP_PUBCHANNELLIST_MODIFIED_DATE, new Date());
				}
			}
		});
		steps.add(retryProductsStep);
		
		BatchStep<NodeRef> impactedProductsStep = new BatchStep<>();
		impactedProductsStep.setStepDescId("becpg.batch.formulation.channel.formulateEntities.impactedProducts");
		impactedProductsStep.setWorkProvider(new EntityListBatchProcessWorkProvider<>(new ArrayList<>(impactedProducts)));
		steps.add(impactedProductsStep);
		impactedProductsStep.setProcessWorker(new BatchProcessor.BatchProcessWorkerAdaptor<>() {
			@Override
			public void process(NodeRef entityNodeRef) throws Throwable {
				policyBehaviourFilter.disableBehaviour(ContentModel.ASPECT_AUDITABLE);
				tolerateInvalidEntityProperties();
				NodeRef channelListItem = publicationChannelService.getOrCreateChannelListNodeRef(entityNodeRef, FORMULATE_ENTITIES_CHANNEL_ID);
				nodeService.setProperty(channelListItem, PublicationModel.PROP_PUBCHANNELLIST_MODIFIED_DATE, new Date());
			}
		});
		impactedProductsStep.setBatchStepListener(new BatchStepAdapter() {
			@Override
			public void afterStep() {
				if (!batchInfo.isCancelled()) {
					for (NodeRef markedSecurityRule : markedSecurityRules) {
						publicationChannelService.publishEntityChannel(markedSecurityRule, FORMULATE_ENTITIES_CHANNEL_ID,
								ChannelData.builder().status(PublicationChannelStatus.COMPLETED.toString()).batchId(batchId).build());
					}
				}
			}
		});
		
		List<NodeRef> totalNodesToProcess = new ArrayList<>();
		totalNodesToProcess.addAll(toFormulateProducts);
		totalNodesToProcess.addAll(toPublishProducts);
		Set<NodeRef> totalNodesToProcessSet = new HashSet<>(totalNodesToProcess);
		
		if (totalNodesToProcess.size() < maxProductsToFormulate()) {
			Iterator<NodeRef> it = impactedProducts.iterator();
			while (it.hasNext() && totalNodesToProcess.size() < maxProductsToFormulate()) {
				NodeRef next = it.next();
				if (toFormulateProductsSet.add(next) && totalNodesToProcessSet.add(next)) {
					toFormulateProducts.add(next);
					totalNodesToProcess.add(next);
				}
			}
		}
		logger.info("Products to formulate: " + toFormulateProducts.size());
		logger.info("Products to publish: " + toPublishProducts.size());
		Map<NodeRef, Integer> typePriorities = new HashMap<>();
		for (NodeRef nodeRef : totalNodesToProcess) {
			typePriorities.put(nodeRef, nodeService.exists(nodeRef) ? getTypePriority(nodeService.getType(nodeRef)) : Integer.MAX_VALUE);
		}
		totalNodesToProcess.sort((node1, node2) -> {
			int priority1 = typePriorities.getOrDefault(node1, Integer.MAX_VALUE);
			int priority2 = typePriorities.getOrDefault(node2, Integer.MAX_VALUE);
			return Integer.compare(priority1, priority2);
		});
		
		AtomicReference<Integer> numberOfErrors = new AtomicReference<>(0);
		
		ReformulateChangedEntitiesProcessWorker processWorker = new ReformulateChangedEntitiesProcessWorker(toPublishProductsSet, batchId, numberOfErrors);
		BatchStep<NodeRef> formulateStep = batchQueueService.createBatchStepWithErrorHandling(batchInfo, totalNodesToProcess, processWorker,
				(nodeRef, throwable) -> {
					tolerateInvalidEntityProperties();
					publicationChannelService.publishEntityChannel(nodeRef, FORMULATE_ENTITIES_CHANNEL_ID,
							ChannelData.builder()
							.status(PublicationChannelStatus.FAILED.toString())
							.batchId(batchId)
							.error(getRootCause(throwable).getMessage())
							.build());
					numberOfErrors.set(numberOfErrors.get() + 1);
				});
		formulateStep.setStepDescId("becpg.batch.formulation.channel.formulateEntities.formulation");
		steps.add(formulateStep);
		
		publicationChannelService.startChannel(channelNodeRef, batchId);
		batchQueueService.queueBatch(batchInfo, steps, () -> {
			publicationChannelService.completeChannel(channelNodeRef,
					ChannelData.builder()
					.status(numberOfErrors.get() > 0 ? PublicationChannelStatus.FAILED.toString() : PublicationChannelStatus.COMPLETED.toString())
					.batchId(batchId)
					.failCount(numberOfErrors.get())
					.readCount(toFormulateProducts.size())
					.build());
		});

		return batchInfo;
	}
	
	/**
	 * <p>getRootCause.</p>
	 *
	 * @param throwable a {@link java.lang.Throwable} object
	 * @return a {@link java.lang.Throwable} object
	 */
	private Throwable getRootCause(Throwable throwable) {
		Throwable rootCause = throwable;
		while (rootCause.getCause() != null && rootCause.getCause() != rootCause) {
			rootCause = rootCause.getCause();
		}
		return rootCause;
	}
	
	/**
	 * Checks if the batch should run based on system conditions:
	 * - System load average threshold
	 * - Number of connected users threshold
	 * - Skipped time slot configuration
	 *
	 * @return true if batch should run, false otherwise
	 */
	private boolean shouldRunBatch() {
		if (Boolean.TRUE.equals(force())) {
			if (logger.isDebugEnabled()) {
				logger.debug("Batch execution forced by configuration");
			}
			return true;
		}
		try {
			// Check system load average
			OperatingSystemMXBean os = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
			double cpuUsage = os.getCpuLoad();
			
			if (cpuUsage > 0 && maxCpuUsage() > 0 && cpuUsage >= maxCpuUsage()) {
				if (logger.isDebugEnabled()) {
					logger.debug(String.format("CPU usage too high: %.0f%% >= %.0f%%", cpuUsage * 100, maxCpuUsage() * 100));
				}
				return false;
			}
			
			// Check number of connected users
			Set<String> usersWithTickets = authenticationService.getUsersWithTickets(true);
			int connectedUsers = usersWithTickets != null ? usersWithTickets.size() : 0;
			
			if (connectedUsers > maxActiveUsers()) {
				if (logger.isDebugEnabled()) {
					logger.debug("Too many users connected: " + connectedUsers + " > " + maxActiveUsers());
				}
				return false;
			}
			
			// Check if current time is in skipped time slot
			if (isInSkippedTimeSlot()) {
				if (logger.isDebugEnabled()) {
					logger.debug("Current time is in skipped time slot: " + excludedTimeSlot());
				}
				return false;
			}
			
			return true;
			
		} catch (Exception e) {
			logger.warn("Error checking batch execution conditions, allowing batch to proceed", e);
			return true;
		}
	}
	
	/**
	 * Checks if the current time is within the configured skipped time slot.
	 * Expected format: "HH:mm-HH:mm" (e.g., "09:00-17:00")
	 *
	 * @return true if current time is in skipped slot, false otherwise
	 */
	private boolean isInSkippedTimeSlot() {
		String timeSlot = excludedTimeSlot();
		if (timeSlot == null || timeSlot.isBlank()) {
			return false;
		}
		
		try {
			String[] parts = timeSlot.split("-");
			if (parts.length != 2) {
				logger.warn("Invalid skipped time slot format: " + timeSlot + ". Expected format: HH:mm-HH:mm");
				return false;
			}
			
			DateTimeFormatter formatter = DateTimeFormatter.ofPattern("HH:mm");
			LocalTime startTime = LocalTime.parse(parts[0].trim(), formatter);
			LocalTime endTime = LocalTime.parse(parts[1].trim(), formatter);
			LocalTime currentTime = LocalTime.now();
			
			// Handle time slots that span midnight
			if (endTime.isBefore(startTime)) {
				return !currentTime.isBefore(startTime) || !currentTime.isAfter(endTime);
			} else {
				return !currentTime.isBefore(startTime) && !currentTime.isAfter(endTime);
			}
			
		} catch (Exception e) {
			logger.warn("Error parsing skipped time slot: " + timeSlot, e);
			return false;
		}
	}

	/**
	 * <p>getWhereUsedProducts.</p>
	 *
	 * @param channelProduct a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param referenceDate a {@link java.util.Date} object
	 * @return a {@link java.util.List} object
	 */
	private List<NodeRef> getWhereUsedProducts(NodeRef channelProduct, Date referenceDate) {
		try {
			QName associationQName = evaluateWUsedAssociation(channelProduct);
			if (associationQName != null) {
				MultiLevelListData wUsedData = wUsedListService.getWUsedEntity(Arrays.asList(channelProduct), WUsedOperator.AND, associationQName,
						RepoConsts.MAX_DEPTH_LEVEL);
				
				List<NodeRef> allWhereUsed = wUsedData.getAllChilds();
				if (logger.isTraceEnabled()) {
					logger.trace("WUsed to apply:" + wUsedData.toString());
					logger.trace("WUsed size :" + allWhereUsed.size());
					
				}
				
				List<NodeRef> wUsedList = new ArrayList<>(allWhereUsed);
				wUsedList.removeIf(w -> {
					Date formulatedDate = (Date) nodeService.getProperty(w, BeCPGModel.PROP_FORMULATED_DATE);
					boolean isUpToDate = formulatedDate != null && formulatedDate.after(referenceDate);
					if (isUpToDate && logger.isDebugEnabled()) {
						logger.debug("Skipping where-used product " + w + " of " + channelProduct + ": formulated on " + formulatedDate
								+ ", after the reference date " + referenceDate);
					}
					return isUpToDate;
				});

				wUsedList.removeIf(e -> !accept(e));
				if (logger.isDebugEnabled()) {
					logger.debug("Where-used products to mark for " + channelProduct + ": " + wUsedList.size() + " of " + allWhereUsed.size());
				}
				return wUsedList;
			}
		} catch (Exception e) {
			Throwable validCause = ExceptionStackUtil.getCause(e, RetryingTransactionHelper.RETRY_EXCEPTIONS);
			if (validCause != null) {
				throw (RuntimeException) validCause;
			}
			logger.error(e, e);
		}
		return List.of();
	}

	/**
	 * Downgrades the integrity check of the current transaction to warnings. Updating the channel list rewrites the channel ids on
	 * the entity node, which makes Alfresco check every property of the entity again: an entity already holding a value that
	 * breaks a model constraint would otherwise fail the commit, and loop in the channel since even its failure cannot be saved.
	 */
	private static void tolerateInvalidEntityProperties() {
		IntegrityChecker.setWarnInTransaction();
	}

	/**
	 * <p>getSecurityRuleProducts.</p>
	 *
	 * @param channelProduct a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param referenceDate a {@link java.util.Date} object
	 * @return a {@link java.util.List} object
	 */
	private List<NodeRef> getSecurityRuleProducts(NodeRef channelProduct, Date referenceDate) {
		DateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS");
		String dateRange = dateFormat.format(referenceDate);
		ACLGroupData aclGroupData = (ACLGroupData) alfrescoRepository.findOne(channelProduct);
		String nodeTypeString = aclGroupData.getNodeType();
		if ((nodeTypeString != null) && nodeTypeString.contains(":")) {
			QName nodeType = QName.createQName(nodeTypeString.split(":")[0], nodeTypeString.split(":")[1], namespacePrefixResolver);
			if (entityDictionaryService.isSubClass(nodeType, PLMModel.TYPE_PRODUCT) && isACLApplied(aclGroupData)) {
				return transactionService.getRetryingTransactionHelper()
						.doInTransaction(() -> {
							BeCPGQueryBuilder queryBuilder = BeCPGQueryBuilder.createQuery()
									.excludeVersions()
									.excludeArchivedEntities()
									.ofType(nodeType)
									.orBetween(BeCPGModel.PROP_FORMULATED_DATE, "MIN", dateRange)
									.inDB().ftsLanguage();
							return WorkProviderFactory.fromQueryBuilder(queryBuilder).collect();
						}, false, true);
			}
		}
		return List.of();
	}
	
	/**
	 * Decides what the channel does with a product it found. A product to formulate that was
	 * modified within the configured delay is left for a later run, whatever made it eligible.
	 *
	 * @param channelProduct the product found in the channel
	 * @return the action to apply to the product
	 */
	private ChannelProductAction evaluateChannelProductAction(NodeRef channelProduct) {
		ChannelProductAction action = evaluateChannelProductState(channelProduct);
		Date modifiedDate = (Date) nodeService.getProperty(channelProduct, ContentModel.PROP_MODIFIED);
		if (action.isFormulate() && !hasEnoughTimePassedSinceModification(modifiedDate)) {
			if (logger.isDebugEnabled()) {
				logger.debug("Product modified too recently, waiting for the next run: " + channelProduct);
			}
			return ChannelProductAction.WAIT;
		}
		return action;
	}

	/**
	 * Decides what the channel does with a product from its state alone, before the delay since
	 * its last modification is applied.
	 *
	 * @param channelProduct the product found in the channel
	 * @return the action the state of the product calls for
	 */
	@SuppressWarnings("unchecked")
	private ChannelProductAction evaluateChannelProductState(NodeRef channelProduct) {
		if (nodeService.hasAspect(channelProduct, BeCPGModel.ASPECT_ARCHIVED_ENTITY)) {
			return ChannelProductAction.PUBLISH_ONLY;
		}
		List<String> channelIds = (List<String>) nodeService.getProperty(channelProduct, PublicationModel.PROP_CHANNELIDS);
		if (channelIds != null && channelIds.contains(FORMULATE_ENTITIES_CHANNEL_ID)) {
			return ChannelProductAction.FORMULATE;
		}
		Date formulatedDate = (Date) nodeService.getProperty(channelProduct, BeCPGModel.PROP_FORMULATED_DATE);
		if (formulatedDate == null) {
			return ChannelProductAction.FORMULATE;
		}
		Date modifiedDate = (Date) nodeService.getProperty(channelProduct, ContentModel.PROP_MODIFIED);
		if (modifiedDate == null || !modifiedDate.after(formulatedDate)) {
			return ChannelProductAction.PUBLISH_AND_PROPAGATE;
		}
		return ChannelProductAction.FORMULATE;
	}

	/**
	 * Checks if enough time has passed since the last modification based on
	 * the configured numberOfHoursBeforeFormulation.
	 *
	 * @param modifiedDate the date of last modification
	 * @return true if enough time has passed, false otherwise
	 */
	private boolean hasEnoughTimePassedSinceModification(Date modifiedDate) {
		if (modifiedDate == null) {
			return true;
		}
		
		try {
			Integer minHoursSinceModification = minHoursSinceModification();
			if (minHoursSinceModification == null || minHoursSinceModification <= 0) {
				// If not configured or set to 0, no waiting period required
				return true;
			}
			
			Calendar cal = Calendar.getInstance();
			cal.setTime(modifiedDate);
			cal.add(Calendar.HOUR_OF_DAY, minHoursSinceModification);
			Date thresholdDate = cal.getTime();
			
			Date now = new Date();
			return now.after(thresholdDate);
			
		} catch (Exception e) {
			logger.warn("Error checking time since modification, allowing formulation to proceed", e);
			return true;
		}
	}
	
	/**
	 * <p>getTypePriority.</p>
	 *
	 * @param type a {@link org.alfresco.service.namespace.QName} object
	 * @return a int
	 */
	private int getTypePriority(QName type) {
		// Priority 1: Base materials that are usually children
		if (entityDictionaryService.isSubClass(type, PLMModel.TYPE_RAWMATERIAL)
				|| entityDictionaryService.isSubClass(type, PLMModel.TYPE_PACKAGINGMATERIAL)) {
			return 1;
		}
		// Priority 2: Intermediate products
		if (entityDictionaryService.isSubClass(type, PLMModel.TYPE_SEMIFINISHEDPRODUCT)
				|| entityDictionaryService.isSubClass(type, PLMModel.TYPE_PACKAGINGKIT)) {
			return 2;
		}
		// Priority 3: Top-level products
		if (entityDictionaryService.isSubClass(type, PLMModel.TYPE_FINISHEDPRODUCT)) {
			return 3;
		}
		// Priority 4: Other complex types
		if (entityDictionaryService.isSubClass(type, PLMModel.TYPE_LOGISTICUNIT)) {
			return 4;
		}

		// Default priority for anything else
		return 10;
	}
	
	/**
	 * Returns the date of the last change of the entity data, its where-used products formulated after it being up to date. A
	 * formulation by hand does not update the modified date, hence the formulated date when it is more recent.
	 *
	 * @param entityNodeRef the entity found in the channel
	 * @return the most recent of the modified and formulated dates, the created date when none is set
	 */
	private Date extractReferenceDate(NodeRef entityNodeRef) {
		Date referenceDate = (Date) nodeService.getProperty(entityNodeRef, ContentModel.PROP_MODIFIED);
		if (referenceDate == null) {
			referenceDate = (Date) nodeService.getProperty(entityNodeRef, ContentModel.PROP_CREATED);
		}
		Date formulatedDate = (Date) nodeService.getProperty(entityNodeRef, BeCPGModel.PROP_FORMULATED_DATE);
		if (formulatedDate != null && (referenceDate == null || formulatedDate.after(referenceDate))) {
			return formulatedDate;
		}
		return referenceDate;
	}
	
	private class ReformulateChangedEntitiesProcessWorker extends BatchProcessor.BatchProcessWorkerAdaptor<NodeRef> {

		private Set<NodeRef> toPublishProducts;
		private String batchId;
		private AtomicReference<Integer> numberOfErrors;

		public ReformulateChangedEntitiesProcessWorker(Set<NodeRef> toPublishProducts, String batchId, AtomicReference<Integer> numberOfErrors) {
			this.toPublishProducts = toPublishProducts;
			this.batchId = batchId;
			this.numberOfErrors = numberOfErrors;
		}

		@Override
		public void process(NodeRef toProcess) throws Throwable {
			// First check: Does the node still exist?
			if (!nodeService.exists(toProcess)) {
				return;
			}
			
			if (toPublishProducts.contains(toProcess)) {
				tolerateInvalidEntityProperties();
				publicationChannelService.publishEntityChannel(toProcess, FORMULATE_ENTITIES_CHANNEL_ID,
						ChannelData.builder().status(PublicationChannelStatus.COMPLETED.toString()).batchId(batchId).build());
				return;
			}
			
			// Get the entity data
			RepositoryEntity entity = alfrescoRepository.findOne(toProcess);
			if (!(entity instanceof FormulatedEntity)) {
				return;
			}

			// If the check passes, proceed with formulation
			if (logger.isDebugEnabled()) {
				logger.debug("Reformulating product: " + nodeService.getProperty(toProcess, ContentModel.PROP_NAME) + " (" + toProcess + ")");
			}

			policyBehaviourFilter.disableBehaviour(ReportModel.ASPECT_REPORT_ENTITY);
			policyBehaviourFilter.disableBehaviour(ContentModel.ASPECT_AUDITABLE);
			policyBehaviourFilter.disableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);

			// Initialize stopwatch only in debug mode
			StopWatch stopWatch = null;
			String nodeName = null;
			if (logger.isDebugEnabled()) {
				stopWatch = new StopWatch("formulation");
				stopWatch.start("formulate");
				nodeName = nodeService.getProperty(toProcess, ContentModel.PROP_NAME).toString();
			}
			
			NodeRef channelListNodeRef = publicationChannelService.getOrCreateChannelListNodeRef(toProcess, FORMULATE_ENTITIES_CHANNEL_ID);
			Date triggerDate = getChannelModifiedDate(channelListNodeRef);

			// Using L2CacheSupport is good practice.
			L2CacheSupport.doInCacheContext(() -> AuthenticationUtil.runAsSystem(() -> formulationService.formulate(toProcess)), false, true);
			
			// Log execution time only in debug mode
			if (logger.isDebugEnabled() && stopWatch != null) {
				stopWatch.stop();
				logger.debug("Formulation time for " + nodeName + " (" + toProcess + "): " + stopWatch.getTotalTimeMillis() + " ms");
			}

			AtomicReference<Date> formulationDate = bindFormulationDateCapture(channelListNodeRef);

			BeCPGTransactionUtil.bindLateTransactionListener(new TransactionListenerAdapter() {
				@Override
				public void afterCommit() {
					transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
						try {
							tolerateInvalidEntityProperties();
							publicationChannelService.publishEntityChannel(toProcess, FORMULATE_ENTITIES_CHANNEL_ID,
									ChannelData.builder().status(PublicationChannelStatus.COMPLETED.toString()).batchId(batchId).build());
							restoreChannelModifiedDate(channelListNodeRef, triggerDate, formulationDate.get());
						} catch (Exception e) {
							logger.error("Error publishing product to channel after formulation: " + toProcess, e);
							publicationChannelService.publishEntityChannel(toProcess, FORMULATE_ENTITIES_CHANNEL_ID,
									ChannelData.builder()
									.status(PublicationChannelStatus.FAILED.toString())
									.batchId(batchId)
									.error(getRootCause(e).getMessage())
									.build());
							numberOfErrors.set(numberOfErrors.get() + 1);
						
						}
						return null;
					}, false, true);
				}
			});
		}

		/**
		 * Reads the channel modified date, which holds the date of the change that triggered the formulation.
		 *
		 * @param channelListNodeRef the formulate-entities channel list item of the entity
		 * @return the channel modified date, null when not set
		 */
		private Date getChannelModifiedDate(NodeRef channelListNodeRef) {
			return channelListNodeRef != null ? (Date) nodeService.getProperty(channelListNodeRef, PublicationModel.PROP_PUBCHANNELLIST_MODIFIED_DATE) : null;
		}

		/**
		 * Captures, at the very end of the formulation transaction, the channel modified date written by the formulation itself.
		 *
		 * @param channelListNodeRef the formulate-entities channel list item of the entity
		 * @return the holder filled with the captured date once the transaction is about to commit
		 */
		private AtomicReference<Date> bindFormulationDateCapture(NodeRef channelListNodeRef) {
			AtomicReference<Date> formulationDate = new AtomicReference<>();
			TransactionSupportUtil.bindListener(new TransactionListenerAdapter() {
				@Override
				public void beforeCommit(boolean readOnly) {
					formulationDate.set(getChannelModifiedDate(channelListNodeRef));
				}
			}, AFTER_CATALOG_NOTIFICATION_PRIORITY);
			return formulationDate;
		}

		/**
		 * Puts back the channel modified date overwritten by the formulation itself: the formulated date change notifies every
		 * channel of the entity, this one included, which would otherwise lose the date of the change that triggered it.
		 * The date is left untouched when it no longer is the one written by the formulation, so that a change saved after the
		 * formulation commit still triggers the next reformulation.
		 *
		 * @param channelListNodeRef the formulate-entities channel list item of the entity
		 * @param triggerDate the channel modified date read before the formulation
		 * @param formulationDate the channel modified date written by the formulation
		 */
		private void restoreChannelModifiedDate(NodeRef channelListNodeRef, Date triggerDate, Date formulationDate) {
			if (triggerDate == null || !Objects.equals(getChannelModifiedDate(channelListNodeRef), formulationDate)) {
				return;
			}
			boolean isEnabledAudit = policyBehaviourFilter.isEnabled(ContentModel.ASPECT_AUDITABLE);
			try {
				policyBehaviourFilter.disableBehaviour(ContentModel.ASPECT_AUDITABLE);
				nodeService.setProperty(channelListNodeRef, PublicationModel.PROP_PUBCHANNELLIST_MODIFIED_DATE, triggerDate);
			} finally {
				if (isEnabledAudit) {
					policyBehaviourFilter.enableBehaviour(ContentModel.ASPECT_AUDITABLE);
				}
			}
		}
	}
	
	/** {@inheritDoc} */
	@Override
	public void onRetryBatchError(NodeRef entry, String batchId) {
		if (batchId.equals(REFORMULATE_BATCH_ID)) {
			NodeRef channelListNodeRef = publicationChannelService.getOrCreateChannelListNodeRef(entry, FORMULATE_ENTITIES_CHANNEL_ID);
			nodeService.setProperty(channelListNodeRef, PublicationModel.PROP_PUBCHANNELLIST_ACTION, PublicationChannelAction.RETRY.toString());
		}
	}
	
	/**
	 * <p>isACLApplied.</p>
	 *
	 * @param aclGroupData a {@link fr.becpg.repo.security.data.ACLGroupData} object
	 * @return a boolean
	 */
	private boolean isACLApplied(ACLGroupData aclGroupData) {
		for (ACLEntryDataItem acl : aclGroupData.getAcls()) {
			String propNameString = acl.getPropName();
			if (SecurityFormulationHandler.VIEW_DOCUMENTS.equals(propNameString)) {
				return true;
			}
			if ((propNameString != null) && propNameString.contains(":") && enforceACL()) {
				QName propName = QName.createQName(propNameString.split(":")[0], propNameString.split(":")[1], namespacePrefixResolver);
				if (entityDictionaryService.isSubClass(propName, BeCPGModel.TYPE_ENTITYLIST_ITEM)) {
					return true;
				}
			}
		}
		return false;
	}
	
	/**
	 * <p>evaluateWUsedAssociation.</p>
	 *
	 * @param targetAssocNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link org.alfresco.service.namespace.QName} object
	 */
	private QName evaluateWUsedAssociation(NodeRef targetAssocNodeRef) {

		QName nodeType = nodeService.getType(targetAssocNodeRef);

		if (nodeType.isMatch(PLMModel.TYPE_RAWMATERIAL) || nodeType.isMatch(PLMModel.TYPE_LOCALSEMIFINISHEDPRODUCT)
				|| nodeType.isMatch(PLMModel.TYPE_SEMIFINISHEDPRODUCT) || nodeType.isMatch(PLMModel.TYPE_FINISHEDPRODUCT)
				|| nodeType.isMatch(PLMModel.TYPE_LOGISTICUNIT)) {
			return PLMModel.ASSOC_COMPOLIST_PRODUCT;
		} else if (nodeType.isMatch(PLMModel.TYPE_PACKAGINGMATERIAL) || nodeType.isMatch(PLMModel.TYPE_PACKAGINGKIT)) {
			return PLMModel.ASSOC_PACKAGINGLIST_PRODUCT;
		} else if (nodeType.isMatch(PLMModel.TYPE_RESOURCEPRODUCT)) {
			return MPMModel.ASSOC_PL_RESOURCE;
		}

		return null;
	}
	
	/**
	 * <p>accept.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a boolean
	 */
	private boolean accept(NodeRef entityNodeRef) {
		if (nodeService.exists(entityNodeRef)) {

			String productState = (String) nodeService.getProperty(entityNodeRef, PLMModel.PROP_PRODUCT_STATE);
			if ((productState == null) || productState.isEmpty() || !statesToRegister().contains(productState)) {
				if (logger.isDebugEnabled()) {
					logger.debug("Skipping product " + entityNodeRef + " in state: " + productState);
				}
				return false;
			}

			if (nodeService.hasAspect(entityNodeRef, BeCPGModel.ASPECT_ARCHIVED_ENTITY)) {
				if (logger.isDebugEnabled()) {
					logger.debug("Skipping archived product " + entityNodeRef);
				}
				return false;
			}

			QName nodeType = nodeService.getType(entityNodeRef);

			if (PLMModel.TYPE_LOCALSEMIFINISHEDPRODUCT.equals(nodeType)) {
				if (logger.isDebugEnabled()) {
					logger.debug("Skipping local semi finished product " + entityNodeRef);
				}
				return false;
			}

			return true;
		}
		return false;
	}

}
