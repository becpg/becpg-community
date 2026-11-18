package fr.becpg.repo.comment.policy;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.Serializable;
import java.util.Collections;
import java.util.Map;

import org.alfresco.service.cmr.repository.AssociationRef;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.StoreRef;
import org.alfresco.service.namespace.QName;
import org.alfresco.util.GUID;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.comment.CommentThreadService;

/**
 * Unit tests for {@link CommentReplyPolicy}.
 */
public class CommentReplyPolicyTest {

	private static final Map<QName, Serializable> OPEN = Collections.singletonMap(BeCPGModel.PROP_RESTRICTED_ACCESS, false);

	private static final Map<QName, Serializable> RESTRICTED = Collections.singletonMap(BeCPGModel.PROP_RESTRICTED_ACCESS, true);

	private CommentThreadService commentThreadService;

	private CommentReplyPolicy policy;

	private NodeRef rootComment;

	private NodeRef reply;

	@Before
	public void setUp() {
		commentThreadService = mock(CommentThreadService.class);
		policy = new CommentReplyPolicy();
		policy.setCommentThreadService(commentThreadService);
		rootComment = newNodeRef();
		reply = newNodeRef();
		when(commentThreadService.getThreadRoot(rootComment)).thenReturn(rootComment);
		when(commentThreadService.getThreadRoot(reply)).thenReturn(rootComment);
	}

	@Test
	public void testNewReplyInheritsRestrictedAccess() {
		AssociationRef assocRef = new AssociationRef(reply, BeCPGModel.ASSOC_COMMENT_REPLY_TO, rootComment);
		when(commentThreadService.attachToThreadRoot(assocRef)).thenReturn(rootComment);

		policy.onCreateAssociation(assocRef);

		verify(commentThreadService).inheritRestrictedAccess(reply);
	}

	@Test
	public void testMovedReplyIsHandledByTheNewLink() {
		NodeRef firstReply = newNodeRef();
		AssociationRef assocRef = new AssociationRef(reply, BeCPGModel.ASSOC_COMMENT_REPLY_TO, firstReply);
		when(commentThreadService.attachToThreadRoot(assocRef)).thenReturn(rootComment);

		policy.onCreateAssociation(assocRef);

		verify(commentThreadService, never()).inheritRestrictedAccess(any());
	}

	@Test
	public void testRestrictingRootRestrictsReplies() {
		policy.onUpdateProperties(rootComment, OPEN, RESTRICTED);

		verify(commentThreadService).restrictReplies(rootComment);
	}

	@Test
	public void testOpeningRootLeavesRepliesAlone() {
		policy.onUpdateProperties(rootComment, RESTRICTED, OPEN);

		verify(commentThreadService, never()).restrictReplies(any());
	}

	@Test
	public void testOpeningReplyChecksItsThreadRoot() {
		policy.onUpdateProperties(reply, RESTRICTED, OPEN);

		verify(commentThreadService).inheritRestrictedAccess(reply);
	}

	@Test
	public void testOtherPropertyChangeIsIgnored() {
		policy.onUpdateProperties(reply, OPEN, OPEN);

		verify(commentThreadService, never()).getThreadRoot(any());
	}

	private static NodeRef newNodeRef() {
		return new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, GUID.generate());
	}

}
