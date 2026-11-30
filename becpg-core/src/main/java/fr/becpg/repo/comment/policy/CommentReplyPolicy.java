package fr.becpg.repo.comment.policy;

import java.io.Serializable;
import java.util.Map;

import org.alfresco.model.ForumModel;
import org.alfresco.repo.node.NodeServicePolicies;
import org.alfresco.repo.policy.JavaBehaviour;
import org.alfresco.service.cmr.repository.AssociationRef;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.comment.CommentThreadService;
import fr.becpg.repo.policy.AbstractBeCPGPolicy;

/**
 * Keeps comment replies one level deep and never less restricted than the comment they answer.
 *
 * @author matthieu
 */
public class CommentReplyPolicy extends AbstractBeCPGPolicy
		implements NodeServicePolicies.OnCreateAssociationPolicy, NodeServicePolicies.OnUpdatePropertiesPolicy {

	private CommentThreadService commentThreadService;

	/**
	 * <p>Setter for the field <code>commentThreadService</code>.</p>
	 *
	 * @param commentThreadService the comment thread service
	 */
	public void setCommentThreadService(CommentThreadService commentThreadService) {
		this.commentThreadService = commentThreadService;
	}

	/** {@inheritDoc} */
	@Override
	public void doInit() {
		policyComponent.bindAssociationBehaviour(NodeServicePolicies.OnCreateAssociationPolicy.QNAME, ForumModel.TYPE_POST,
				BeCPGModel.ASSOC_COMMENT_REPLY_TO, new JavaBehaviour(this, "onCreateAssociation"));
		policyComponent.bindClassBehaviour(NodeServicePolicies.OnUpdatePropertiesPolicy.QNAME, ForumModel.TYPE_POST,
				new JavaBehaviour(this, "onUpdateProperties"));
	}

	/** {@inheritDoc} */
	@Override
	public void onCreateAssociation(AssociationRef assocRef) {
		NodeRef rootNodeRef = commentThreadService.attachToThreadRoot(assocRef);
		if (rootNodeRef.equals(assocRef.getTargetRef())) {
			commentThreadService.inheritRestrictedAccess(assocRef.getSourceRef());
		}
	}

	/** {@inheritDoc} */
	@Override
	public void onUpdateProperties(NodeRef commentNodeRef, Map<QName, Serializable> before, Map<QName, Serializable> after) {
		if (!isRestrictedAccessTurnedOn(before, after) && !isRestrictedAccessTurnedOff(before, after)) {
			return;
		}
		if (commentThreadService.getThreadRoot(commentNodeRef).equals(commentNodeRef)) {
			restrictRepliesIfTurnedOn(commentNodeRef, before, after);
		} else {
			commentThreadService.inheritRestrictedAccess(commentNodeRef);
		}
	}

	private void restrictRepliesIfTurnedOn(NodeRef rootNodeRef, Map<QName, Serializable> before, Map<QName, Serializable> after) {
		if (isRestrictedAccessTurnedOn(before, after)) {
			commentThreadService.restrictReplies(rootNodeRef);
		}
	}

	private static boolean isRestrictedAccessTurnedOn(Map<QName, Serializable> before, Map<QName, Serializable> after) {
		return !isRestricted(before) && isRestricted(after);
	}

	private static boolean isRestrictedAccessTurnedOff(Map<QName, Serializable> before, Map<QName, Serializable> after) {
		return isRestricted(before) && !isRestricted(after);
	}

	private static boolean isRestricted(Map<QName, Serializable> properties) {
		return Boolean.TRUE.equals(properties.get(BeCPGModel.PROP_RESTRICTED_ACCESS));
	}

}
