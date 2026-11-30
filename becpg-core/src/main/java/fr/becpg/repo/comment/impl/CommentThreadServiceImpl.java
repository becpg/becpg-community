package fr.becpg.repo.comment.impl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Objects;

import org.alfresco.model.ContentModel;
import org.alfresco.model.ForumModel;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.service.cmr.repository.AssociationRef;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.comment.CommentThreadService;

/**
 * Keeps comment threads one level deep and their restricted access consistent.
 *
 * @author matthieu
 */
@Service("commentThreadService")
public class CommentThreadServiceImpl implements CommentThreadService {

	private static final Log logger = LogFactory.getLog(CommentThreadServiceImpl.class);

	private static final Date NO_DATE = new Date(0);

	@Autowired
	private NodeService nodeService;

	/**
	 * <p>Setter for the field <code>nodeService</code>.</p>
	 *
	 * @param nodeService the node service
	 */
	public void setNodeService(NodeService nodeService) {
		this.nodeService = nodeService;
	}

	/** {@inheritDoc} */
	@Override
	public NodeRef getThreadRoot(NodeRef commentNodeRef) {
		List<AssociationRef> replyAssocs = nodeService.getTargetAssocs(commentNodeRef, BeCPGModel.ASSOC_COMMENT_REPLY_TO);
		return replyAssocs.isEmpty() ? commentNodeRef : replyAssocs.get(0).getTargetRef();
	}

	/** {@inheritDoc} */
	@Override
	public List<NodeRef> getReplies(NodeRef rootCommentNodeRef) {
		List<AssociationRef> replyAssocs = nodeService.getSourceAssocs(rootCommentNodeRef, BeCPGModel.ASSOC_COMMENT_REPLY_TO);
		List<NodeRef> replies = new ArrayList<>(replyAssocs.size());
		for (AssociationRef replyAssoc : replyAssocs) {
			replies.add(replyAssoc.getSourceRef());
		}
		replies.sort(Comparator.comparing(this::getCreated));
		return replies;
	}

	/** {@inheritDoc} */
	@Override
	public NodeRef attachToThreadRoot(AssociationRef replyAssocRef) {
		NodeRef replyNodeRef = replyAssocRef.getSourceRef();
		NodeRef targetNodeRef = replyAssocRef.getTargetRef();
		checkIsCommentOfSameNode(replyNodeRef, targetNodeRef);
		NodeRef rootNodeRef = getThreadRoot(targetNodeRef);
		if (!rootNodeRef.equals(targetNodeRef)) {
			nodeService.removeAssociation(replyNodeRef, targetNodeRef, BeCPGModel.ASSOC_COMMENT_REPLY_TO);
			nodeService.createAssociation(replyNodeRef, rootNodeRef, BeCPGModel.ASSOC_COMMENT_REPLY_TO);
			if (logger.isDebugEnabled()) {
				logger.debug("Reply " + replyNodeRef + " moved from reply " + targetNodeRef + " to thread root " + rootNodeRef);
			}
		}
		return rootNodeRef;
	}

	/** {@inheritDoc} */
	@Override
	public void inheritRestrictedAccess(NodeRef replyNodeRef) {
		NodeRef rootNodeRef = getThreadRoot(replyNodeRef);
		if (!rootNodeRef.equals(replyNodeRef) && isRestricted(rootNodeRef) && !isRestricted(replyNodeRef)) {
			nodeService.setProperty(replyNodeRef, BeCPGModel.PROP_RESTRICTED_ACCESS, true);
		}
	}

	/** {@inheritDoc} */
	@Override
	public void restrictReplies(NodeRef rootCommentNodeRef) {
		AuthenticationUtil.runAsSystem(() -> {
			for (NodeRef replyNodeRef : getReplies(rootCommentNodeRef)) {
				if (!isRestricted(replyNodeRef)) {
					nodeService.setProperty(replyNodeRef, BeCPGModel.PROP_RESTRICTED_ACCESS, true);
				}
			}
			return null;
		});
	}

	private void checkIsCommentOfSameNode(NodeRef replyNodeRef, NodeRef targetNodeRef) {
		if (replyNodeRef.equals(targetNodeRef) || !ForumModel.TYPE_POST.equals(nodeService.getType(targetNodeRef))
				|| !Objects.equals(getParent(replyNodeRef), getParent(targetNodeRef))) {
			throw new IllegalArgumentException("A reply must target another comment of the same node: " + targetNodeRef);
		}
	}

	private NodeRef getParent(NodeRef commentNodeRef) {
		return nodeService.getPrimaryParent(commentNodeRef).getParentRef();
	}

	private boolean isRestricted(NodeRef commentNodeRef) {
		return Boolean.TRUE.equals(nodeService.getProperty(commentNodeRef, BeCPGModel.PROP_RESTRICTED_ACCESS));
	}

	private Date getCreated(NodeRef commentNodeRef) {
		Date created = (Date) nodeService.getProperty(commentNodeRef, ContentModel.PROP_CREATED);
		return created != null ? created : NO_DATE;
	}

}
