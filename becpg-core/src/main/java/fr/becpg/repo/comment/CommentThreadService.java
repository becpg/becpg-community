package fr.becpg.repo.comment;

import java.util.List;

import org.alfresco.service.cmr.repository.AssociationRef;
import org.alfresco.service.cmr.repository.NodeRef;

/**
 * Organises the comments of a node into threads: a root comment and the replies linked to it by
 * <code>bcpg:commentReplyTo</code>. Threads are one level deep: a reply always targets a root comment.
 *
 * @author matthieu
 */
public interface CommentThreadService {

	/**
	 * Returns the root comment of the thread a comment belongs to.
	 *
	 * @param commentNodeRef a root comment or a reply
	 * @return the replied comment for a reply, the comment itself otherwise
	 */
	NodeRef getThreadRoot(NodeRef commentNodeRef);

	/**
	 * Returns the replies of a root comment, oldest first.
	 *
	 * @param rootCommentNodeRef the root comment
	 * @return the replies, empty when the comment has none
	 */
	List<NodeRef> getReplies(NodeRef rootCommentNodeRef);

	/**
	 * Validates a newly created reply link and moves it onto the thread root when it targets a reply.
	 *
	 * @param replyAssocRef the <code>bcpg:commentReplyTo</code> association just created
	 * @return the root comment the reply is now linked to
	 * @throws IllegalArgumentException when the target is not a comment of the same node
	 */
	NodeRef attachToThreadRoot(AssociationRef replyAssocRef);

	/**
	 * Restricts the reply when the root comment of its thread is restricted, so that an external user
	 * never sees a reply to a comment hidden from them.
	 *
	 * @param replyNodeRef the reply
	 */
	void inheritRestrictedAccess(NodeRef replyNodeRef);

	/**
	 * Restricts every reply of a root comment, whoever wrote them.
	 *
	 * @param rootCommentNodeRef the root comment that has just been restricted
	 */
	void restrictReplies(NodeRef rootCommentNodeRef);

}
