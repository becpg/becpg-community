package fr.becpg.repo.admin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

import org.alfresco.repo.batch.BatchProcessWorkProvider;
import org.alfresco.repo.batch.BatchProcessor;
import org.alfresco.repo.batch.BatchProcessor.BatchProcessWorker;
import org.alfresco.repo.domain.node.NodeDAO;
import org.alfresco.repo.domain.patch.PatchDAO;
import org.alfresco.repo.domain.qname.QNameDAO;
import org.alfresco.repo.node.integrity.IntegrityChecker;
import org.alfresco.repo.policy.BehaviourFilter;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.service.cmr.repository.AssociationRef;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.rule.RuleService;
import org.alfresco.service.namespace.QName;
import org.alfresco.service.transaction.TransactionService;
import org.alfresco.util.Pair;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import fr.becpg.repo.entity.EntityDictionaryService;

/**
 * Rewrites the mirror property {@code <association>AssocIndex} of the nodes of a type from their association
 * targets.
 *
 * @author matthieu
 * @deprecated since 26.3.0: the mirror properties {@code <association>AssocIndex} only let Solr search an association as a property. On OpenSearch, becpg-search-indexer indexes the associations themselves as keyword fields, searched through {@code AssociationAwareDictionaryServiceFactory}; the mechanism stays active as long as Solr is supported and goes away with it.
 */
@Deprecated(since = "26.3.0", forRemoval = true)
@Service
public class AssociationIndexerService {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(AssociationIndexerService.class);

	/** Constant <code>BATCH_THREADS=4</code> */
	protected static final int BATCH_THREADS = 1;
	/** Constant <code>BATCH_SIZE=50</code> */
	protected static final int BATCH_SIZE = 50;
	/** Constant <code>INC=BATCH_THREADS * BATCH_SIZE * 1L</code> */
	protected static final long INC = BATCH_THREADS * BATCH_SIZE * 1L;

	@Autowired
	private BehaviourFilter policyBehaviourFilter;
	@Autowired
	private RuleService ruleService;
	@Autowired
	private EntityDictionaryService entityDictionaryService;
	@Autowired
	private NodeDAO nodeDAO;
	@Autowired
	private PatchDAO patchDAO;
	@Autowired
	private QNameDAO qnameDAO;
	@Autowired
	private ApplicationEventPublisher applicationEventPublisher;
	@Autowired
	private TransactionService transactionService;
	@Autowired
	private NodeService nodeService;

	/**
	 * <p>reindexAssocs.</p>
	 *
	 * @param sourceName a {@link org.alfresco.service.namespace.QName} object
	 * @param assocQName a {@link org.alfresco.service.namespace.QName} object
	 */
	public void reindexAssocs(QName sourceName, QName assocQName) {
		if (entityDictionaryService.getAssocIndexQName(assocQName) == null) {
			logger.error("indexQName does not exist for assoc: " + assocQName);
		}
		if (entityDictionaryService.getType(sourceName) != null) {
			applyToType(sourceName, assocQName);
			for (QName subType : entityDictionaryService.getSubTypes(sourceName, true)) {
				applyToType(subType, assocQName);
			}
		} else if (entityDictionaryService.getAspect(sourceName) != null) {
			logger.info("reindex assoc for: " + sourceName);
			BatchProcessor<NodeRef> batchProcessor = createBatchAspectProcessor(sourceName);
			batchProcessor.processLong(getPatchWorker(assocQName), true);
		} else {
			throw new IllegalStateException("sourceName does not exist: " + sourceName);
		}
	}

	/**
	 * <p>applyToType.</p>
	 *
	 * @param toApplyType a {@link org.alfresco.service.namespace.QName} object
	 * @param assocQName a {@link org.alfresco.service.namespace.QName} object
	 */
	private void applyToType(QName toApplyType, QName assocQName) {
		logger.info("reindex assoc for: " + toApplyType);
		BatchProcessor<NodeRef> batchProcessor = createBatchTypeProcessor(toApplyType);
		batchProcessor.processLong(getPatchWorker(assocQName), true);
	}

	/**
	 * <p>createBatchTypeProcessor.</p>
	 *
	 * @param type a {@link org.alfresco.service.namespace.QName} object
	 * @return a {@link org.alfresco.repo.batch.BatchProcessor} object
	 */
	protected BatchProcessor<NodeRef> createBatchTypeProcessor(QName type) {
		BatchProcessWorkProvider<NodeRef> workProvider = new BatchProcessWorkProvider<>() {
			private final long maxNodeId = nodeDAO.getMaxNodeId();
			private final Pair<Long, QName> typeQNamePair = qnameDAO.getQName(type);
			private final List<NodeRef> result = new ArrayList<>();
			private long minSearchNodeId = 0;
			private long maxSearchNodeId = BATCH_SIZE;

			@Override
			public Collection<NodeRef> getNextWork() {
				result.clear();

				if (typeQNamePair == null) {
					return result;
				}

				Long typeQNameId = typeQNamePair.getFirst();

				while (result.isEmpty() && (minSearchNodeId < maxNodeId)) {
					List<Long> nodeIds = patchDAO.getNodesByTypeQNameId(typeQNameId, minSearchNodeId, maxSearchNodeId);
					result.addAll(nodeIds.stream().map(nodeDAO::getNodeIdStatus).filter(status -> !status.isDeleted()).map(NodeRef.Status::getNodeRef)
							.filter(Objects::nonNull).toList());
					minSearchNodeId += BATCH_SIZE;
					maxSearchNodeId += BATCH_SIZE;
				}

				return result;
			}

			@Override
			public int getTotalEstimatedWorkSize() {
				return result.size();
			}

			@Override
			public long getTotalEstimatedWorkSizeLong() {
				return getTotalEstimatedWorkSize();
			}
		};

		return new BatchProcessor<>(getClass().getSimpleName(), transactionService.getRetryingTransactionHelper(), workProvider, BATCH_THREADS,
				BATCH_SIZE, applicationEventPublisher, logger, 500);
	}

	/**
	 * <p>createBatchAspectProcessor.</p>
	 *
	 * @param type a {@link org.alfresco.service.namespace.QName} object
	 * @return a {@link org.alfresco.repo.batch.BatchProcessor} object
	 */
	protected BatchProcessor<NodeRef> createBatchAspectProcessor(QName type) {
		BatchProcessWorkProvider<NodeRef> workProvider = new BatchProcessWorkProvider<>() {
			private final long maxNodeId = nodeDAO.getMaxNodeId();
			private final Pair<Long, QName> typeQNamePair = qnameDAO.getQName(type);
			private final List<NodeRef> result = new ArrayList<>();
			private long minSearchNodeId = 0;
			private long maxSearchNodeId = BATCH_SIZE;

			@Override
			public Collection<NodeRef> getNextWork() {
				result.clear();

				if (typeQNamePair == null) {
					return result;
				}

				Long typeQNameId = typeQNamePair.getFirst();

				while (result.isEmpty() && (minSearchNodeId < maxNodeId)) {
					List<Long> nodeIds = patchDAO.getNodesByAspectQNameId(typeQNameId, minSearchNodeId, maxSearchNodeId);
					result.addAll(nodeIds.stream().map(nodeDAO::getNodeIdStatus).filter(status -> !status.isDeleted()).map(NodeRef.Status::getNodeRef)
							.filter(Objects::nonNull).toList());
					minSearchNodeId += BATCH_SIZE;
					maxSearchNodeId += BATCH_SIZE;
				}

				return result;
			}

			@Override
			public int getTotalEstimatedWorkSize() {
				return result.size();
			}

			@Override
			public long getTotalEstimatedWorkSizeLong() {
				return getTotalEstimatedWorkSize();
			}
		};

		return new BatchProcessor<>(getClass().getSimpleName(), transactionService.getRetryingTransactionHelper(), workProvider, BATCH_THREADS,
				BATCH_SIZE, applicationEventPublisher, logger, 500);
	}

	/**
	 * <p>getPatchWorker.</p>
	 *
	 * @param assocQName a {@link org.alfresco.service.namespace.QName} object
	 * @return a {@link org.alfresco.repo.batch.BatchProcessor.BatchProcessWorker} object
	 */
	private BatchProcessWorker<NodeRef> getPatchWorker(QName assocQName) {
		return new BatchProcessWorker<NodeRef>() {
			public void afterProcess() throws Throwable {
				//Do Nothing
			}

			public void beforeProcess() throws Throwable {
				//Do Nothing
			}

			public String getIdentifier(NodeRef entry) {
				return entry.toString();
			}

			@SuppressWarnings("unchecked")
			public void process(NodeRef nodeRef) throws Throwable {
				// Scoped to the batch transaction: IntegrityChecker.setEnabled(false) would switch off the check for the whole server
				IntegrityChecker.setWarnInTransaction();
				ruleService.disableRules();
				if (nodeService.exists(nodeRef)) {
					AuthenticationUtil.setAdminUserAsFullyAuthenticatedUser();
					policyBehaviourFilter.disableBehaviour();
					QName indexQName = entityDictionaryService.getAssocIndexQName(assocQName);
					for (AssociationRef assoc : nodeService.getTargetAssocs(nodeRef, assocQName)) {
						ArrayList<NodeRef> values = (ArrayList<NodeRef>) nodeService.getProperty(nodeRef, indexQName);
						if (values == null) {
							values = new ArrayList<>();
						}
						if (!values.contains(assoc.getTargetRef())) {
							values.add(assoc.getTargetRef());
						}
						nodeService.setProperty(nodeRef, indexQName, values);
					}
				} else {
					logger.warn("nodeRef doesn't exist : " + nodeRef);
				}
				ruleService.enableRules();
			}
		};
	}
}
