package fr.becpg.repo.comment.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import org.alfresco.model.ContentModel;
import org.alfresco.model.ForumModel;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.service.cmr.repository.AssociationRef;
import org.alfresco.service.cmr.repository.ChildAssociationRef;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.repository.StoreRef;
import org.alfresco.util.GUID;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import fr.becpg.model.BeCPGModel;

/**
 * Unit tests for {@link CommentThreadServiceImpl}.
 */
public class CommentThreadServiceImplTest {

	private NodeService nodeService;

	private CommentThreadServiceImpl commentThreadService;

	private NodeRef commentsTopic;

	private NodeRef rootComment;

	private NodeRef reply;

	@BeforeClass
	public static void initAuthenticationUtil() throws Exception {
		new AuthenticationUtil().afterPropertiesSet();
	}

	@Before
	public void setUp() {
		nodeService = mock(NodeService.class);
		commentThreadService = new CommentThreadServiceImpl();
		commentThreadService.setNodeService(nodeService);
		commentsTopic = newNodeRef();
		rootComment = newComment(commentsTopic);
		reply = newComment(commentsTopic);
	}

	@Test
	public void testRootCommentIsItsOwnThreadRoot() {
		assertEquals(rootComment, commentThreadService.getThreadRoot(rootComment));
	}

	@Test
	public void testReplyThreadRootIsTheRepliedComment() {
		linkReply(reply, rootComment);

		assertEquals(rootComment, commentThreadService.getThreadRoot(reply));
	}

	@Test
	public void testRepliesAreSortedOldestFirst() {
		NodeRef olderReply = newComment(commentsTopic);
		when(nodeService.getProperty(reply, ContentModel.PROP_CREATED)).thenReturn(new Date(2000));
		when(nodeService.getProperty(olderReply, ContentModel.PROP_CREATED)).thenReturn(new Date(1000));
		when(nodeService.getSourceAssocs(rootComment, BeCPGModel.ASSOC_COMMENT_REPLY_TO)).thenReturn(
				Arrays.asList(replyAssoc(reply, rootComment), replyAssoc(olderReply, rootComment)));

		assertEquals(Arrays.asList(olderReply, reply), commentThreadService.getReplies(rootComment));
	}

	@Test
	public void testReplyToRootCommentIsKept() {
		AssociationRef assocRef = linkReply(reply, rootComment);

		assertEquals(rootComment, commentThreadService.attachToThreadRoot(assocRef));
		verify(nodeService, never()).removeAssociation(any(), any(), any());
	}

	@Test
	public void testReplyToReplyIsMovedOnThreadRoot() {
		NodeRef firstReply = newComment(commentsTopic);
		linkReply(firstReply, rootComment);
		AssociationRef assocRef = linkReply(reply, firstReply);

		assertEquals(rootComment, commentThreadService.attachToThreadRoot(assocRef));
		verify(nodeService).removeAssociation(reply, firstReply, BeCPGModel.ASSOC_COMMENT_REPLY_TO);
		verify(nodeService).createAssociation(reply, rootComment, BeCPGModel.ASSOC_COMMENT_REPLY_TO);
	}

	@Test
	public void testReplyToCommentOfAnotherNodeIsRefused() {
		NodeRef otherNodeComment = newComment(newNodeRef());
		AssociationRef assocRef = linkReply(reply, otherNodeComment);

		assertThrows(IllegalArgumentException.class, () -> commentThreadService.attachToThreadRoot(assocRef));
	}

	@Test
	public void testReplyToNonCommentIsRefused() {
		NodeRef document = newComment(commentsTopic);
		when(nodeService.getType(document)).thenReturn(ContentModel.TYPE_CONTENT);
		AssociationRef assocRef = linkReply(reply, document);

		assertThrows(IllegalArgumentException.class, () -> commentThreadService.attachToThreadRoot(assocRef));
	}

	@Test
	public void testReplyToItselfIsRefused() {
		AssociationRef assocRef = linkReply(reply, reply);

		assertThrows(IllegalArgumentException.class, () -> commentThreadService.attachToThreadRoot(assocRef));
	}

	@Test
	public void testReplyToRestrictedCommentIsRestricted() {
		linkReply(reply, rootComment);
		when(nodeService.getProperty(rootComment, BeCPGModel.PROP_RESTRICTED_ACCESS)).thenReturn(true);

		commentThreadService.inheritRestrictedAccess(reply);

		verify(nodeService).setProperty(reply, BeCPGModel.PROP_RESTRICTED_ACCESS, true);
	}

	@Test
	public void testReplyToOpenCommentKeepsItsOwnAccess() {
		linkReply(reply, rootComment);

		commentThreadService.inheritRestrictedAccess(reply);

		verify(nodeService, never()).setProperty(eq(reply), eq(BeCPGModel.PROP_RESTRICTED_ACCESS), anyBoolean());
	}

	@Test
	public void testRestrictingRootRestrictsOpenReplies() {
		NodeRef restrictedReply = newComment(commentsTopic);
		when(nodeService.getProperty(restrictedReply, BeCPGModel.PROP_RESTRICTED_ACCESS)).thenReturn(true);
		when(nodeService.getSourceAssocs(rootComment, BeCPGModel.ASSOC_COMMENT_REPLY_TO)).thenReturn(
				Arrays.asList(replyAssoc(reply, rootComment), replyAssoc(restrictedReply, rootComment)));

		commentThreadService.restrictReplies(rootComment);

		verify(nodeService).setProperty(reply, BeCPGModel.PROP_RESTRICTED_ACCESS, true);
		verify(nodeService, never()).setProperty(eq(restrictedReply), eq(BeCPGModel.PROP_RESTRICTED_ACCESS), anyBoolean());
	}

	private AssociationRef linkReply(NodeRef source, NodeRef target) {
		AssociationRef assocRef = replyAssoc(source, target);
		List<AssociationRef> assocs = Collections.singletonList(assocRef);
		when(nodeService.getTargetAssocs(source, BeCPGModel.ASSOC_COMMENT_REPLY_TO)).thenReturn(assocs);
		return assocRef;
	}

	private static AssociationRef replyAssoc(NodeRef source, NodeRef target) {
		return new AssociationRef(source, BeCPGModel.ASSOC_COMMENT_REPLY_TO, target);
	}

	private NodeRef newComment(NodeRef topic) {
		NodeRef comment = newNodeRef();
		when(nodeService.getType(comment)).thenReturn(ForumModel.TYPE_POST);
		when(nodeService.getPrimaryParent(comment))
				.thenReturn(new ChildAssociationRef(ContentModel.ASSOC_CONTAINS, topic, ContentModel.ASSOC_CONTAINS, comment));
		when(nodeService.getTargetAssocs(comment, BeCPGModel.ASSOC_COMMENT_REPLY_TO)).thenReturn(Collections.emptyList());
		return comment;
	}

	private static NodeRef newNodeRef() {
		return new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, GUID.generate());
	}

}
