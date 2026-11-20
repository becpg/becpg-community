package fr.becpg.test.repo.repository;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.domain.node.NodeDAO;
import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Assert;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.ConcurrencyFailureException;

import fr.becpg.test.RepoBaseTestCase;

/**
 * Covers the repair of a node that lost its primary parent: reading it must re-home it under lost_found once,
 * instead of nesting repair transactions until the connection pool is empty.
 */
public class OrphanNodeRepairIT extends RepoBaseTestCase {

    private static final String NODE_DAO_BEAN = "nodeDAO";

    private static final long REPAIR_TIMEOUT_MS = 60000L;

    @Autowired
    @Qualifier(NODE_DAO_BEAN)
    private NodeDAO nodeDAO;

    @Test(timeout = REPAIR_TIMEOUT_MS)
    public void testOrphanNodeIsRehomedUnderLostAndFound() {
        NodeRef orphanNodeRef = inWriteTx(this::createOrphanNode);

        readPathIgnoringOrphanFailure(orphanNodeRef);

        NodeRef parentNodeRef = inReadTx(() -> nodeService.getPrimaryParent(orphanNodeRef).getParentRef());
        Assert.assertEquals(ContentModel.TYPE_LOST_AND_FOUND, inReadTx(() -> nodeService.getType(parentNodeRef)));

        inWriteTx(() -> {
            nodeService.deleteNode(orphanNodeRef);
            return null;
        });
    }

    /**
     * Behaviours are disabled so that no policy reads the parent of the node before the transaction commits.
     */
    private NodeRef createOrphanNode() {
        policyBehaviourFilter.disableBehaviour();
        try {
            NodeRef nodeRef = nodeService
                    .createNode(getTestFolderNodeRef(), ContentModel.ASSOC_CONTAINS, ContentModel.ASSOC_CONTAINS, ContentModel.TYPE_CONTENT)
                    .getChildRef();
            Long nodeId = nodeDAO.getNodePair(nodeRef).getFirst();
            nodeDAO.deleteChildAssoc(nodeDAO.getPrimaryParentAssoc(nodeId).getFirst());
            return nodeRef;
        } finally {
            policyBehaviourFilter.enableBehaviour();
        }
    }

    /**
     * The read that finds the orphan fails by design, the repair runs once its transaction is over.
     */
    private void readPathIgnoringOrphanFailure(NodeRef orphanNodeRef) {
        try {
            inReadTx(() -> nodeService.getPath(orphanNodeRef));
        } catch (ConcurrencyFailureException e) {
            Assert.assertTrue(e.getMessage().contains(orphanNodeRef.toString()));
        }
    }
}
