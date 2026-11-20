package fr.becpg.test.repo.web.scripts.entity;

import java.util.List;

import org.alfresco.service.cmr.repository.AssociationRef;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.security.AccessPermission;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.cmr.version.VersionType;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Assert;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.SystemGroup;
import fr.becpg.repo.entity.version.EntityVersionService;
import fr.becpg.test.BeCPGPLMTestHelper;
import fr.becpg.test.PLMBaseTestCase;
import fr.becpg.test.utils.TestWebscriptExecuters;
import fr.becpg.test.utils.TestWebscriptExecuters.GetRequest;
import fr.becpg.test.utils.TestWebscriptExecuters.PostRequest;
import fr.becpg.test.utils.TestWebscriptExecuters.Response;

/**
 * Comment threads (#37724): replies posted through the comments webscript, listed as threads,
 * restricted like the comment they answer, and kept by a branch merge.
 *
 * @author matthieu
 */
public class CommentThreadWebScriptIT extends PLMBaseTestCase {

	private static final String ADMIN = "admin";

	private static final String JSON = "application/json";

	private static final String REPLY_TO = "replyTo";

	private static final String EXTERNAL_USER_GROUP = PermissionService.GROUP_PREFIX + SystemGroup.ExternalUser.toString();

	@Autowired
	private EntityVersionService entityVersionService;

	@Test
	public void testReplyIsLinkedToTheAnsweredComment() throws Exception {
		NodeRef entityNodeRef = createRawMaterial("Comment thread - reply");
		NodeRef rootNodeRef = postComment(entityNodeRef, "Root", null, false);

		NodeRef replyNodeRef = postComment(entityNodeRef, "Reply", rootNodeRef, false);

		Assert.assertEquals(rootNodeRef, inReadTx(() -> getReplyTarget(replyNodeRef)));
	}

	@Test
	public void testReplyToAReplyIsAttachedToTheThreadRoot() throws Exception {
		NodeRef entityNodeRef = createRawMaterial("Comment thread - reply to reply");
		NodeRef rootNodeRef = postComment(entityNodeRef, "Root", null, false);
		NodeRef firstReplyNodeRef = postComment(entityNodeRef, "First reply", rootNodeRef, false);

		NodeRef secondReplyNodeRef = postComment(entityNodeRef, "Second reply", firstReplyNodeRef, false);

		Assert.assertEquals(rootNodeRef, inReadTx(() -> getReplyTarget(secondReplyNodeRef)));
	}

	@Test
	public void testReplyToACommentOfAnotherEntityIsRefused() throws Exception {
		NodeRef entityNodeRef = createRawMaterial("Comment thread - same entity");
		NodeRef otherEntityNodeRef = createRawMaterial("Comment thread - other entity");
		NodeRef otherRootNodeRef = postComment(otherEntityNodeRef, "Other root", null, false);

		TestWebscriptExecuters.sendRequest(new PostRequest(commentsUrl(entityNodeRef),
				commentJson("Misplaced reply", otherRootNodeRef, false), JSON), 400, ADMIN);

		Assert.assertEquals("The refused reply is not created", 0, getComments(entityNodeRef, false).getInt("total"));
		Assert.assertEquals("The other thread is left as it was", 1, getComments(otherEntityNodeRef, false).getInt("total"));
	}

	@Test
	public void testThreadedListPagesRootsAndNestsReplies() throws Exception {
		NodeRef entityNodeRef = createRawMaterial("Comment thread - list");
		NodeRef rootNodeRef = postComment(entityNodeRef, "Root", null, false);
		postComment(entityNodeRef, "Reply", rootNodeRef, false);
		postComment(entityNodeRef, "Other root", null, false);

		JSONObject threaded = getComments(entityNodeRef, true);
		JSONObject flat = getComments(entityNodeRef, false);

		Assert.assertEquals(2, threaded.getInt("total"));
		Assert.assertEquals(1, findItem(threaded.getJSONArray("items"), rootNodeRef).getJSONArray("replies").length());
		Assert.assertEquals("The flat list keeps every comment", 3, flat.getInt("total"));
	}

	@Test
	public void testReplyToARestrictedCommentIsRestricted() throws Exception {
		NodeRef entityNodeRef = createRawMaterial("Comment thread - restricted");
		NodeRef rootNodeRef = postComment(entityNodeRef, "Restricted root", null, true);

		NodeRef replyNodeRef = postComment(entityNodeRef, "Open reply", rootNodeRef, false);

		Assert.assertTrue(inReadTx(() -> isRestricted(replyNodeRef)));
		Assert.assertTrue("External users are denied the reply", inReadTx(() -> isDeniedToExternalUsers(replyNodeRef)));
	}

	@Test
	public void testRestrictingTheRootRestrictsItsReplies() throws Exception {
		NodeRef entityNodeRef = createRawMaterial("Comment thread - restrict root");
		NodeRef rootNodeRef = postComment(entityNodeRef, "Root", null, false);
		NodeRef replyNodeRef = postComment(entityNodeRef, "Reply", rootNodeRef, false);

		inWriteTx(() -> {
			nodeService.setProperty(rootNodeRef, BeCPGModel.PROP_RESTRICTED_ACCESS, true);
			return null;
		});

		Assert.assertTrue(inReadTx(() -> isRestricted(replyNodeRef)));
	}

	@Test
	public void testBranchMergeKeepsThreadsAndRestrictedAccess() throws Exception {
		NodeRef entityNodeRef = createRawMaterial("Comment thread - merge");
		NodeRef branchNodeRef = inWriteTx(() -> entityVersionService.createBranch(entityNodeRef, getTestFolderNodeRef()));
		NodeRef rootNodeRef = postComment(branchNodeRef, "Branch root", null, true);
		postComment(branchNodeRef, "Branch reply", rootNodeRef, true);

		NodeRef mergedNodeRef = inWriteTx(
				() -> entityVersionService.mergeBranch(branchNodeRef, entityNodeRef, VersionType.MINOR, "Comment threads"));

		JSONArray items = getComments(mergedNodeRef, true).getJSONArray("items");
		Assert.assertEquals(1, items.length());
		JSONObject root = items.getJSONObject(0);
		Assert.assertTrue("The merged root stays restricted", root.getBoolean("restricted"));
		Assert.assertEquals("The merged reply stays under its root", 1, root.getJSONArray("replies").length());
	}

	private NodeRef postComment(NodeRef entityNodeRef, String content, NodeRef replyTo, boolean restricted) throws Exception {
		Response response = TestWebscriptExecuters.sendRequest(
				new PostRequest(commentsUrl(entityNodeRef), commentJson(content, replyTo, restricted), JSON), 200, ADMIN);
		return new NodeRef(new JSONObject(response.getContentAsString()).getJSONObject("item").getString("nodeRef"));
	}

	private JSONObject getComments(NodeRef entityNodeRef, boolean threaded) throws Exception {
		String url = commentsUrl(entityNodeRef) + "?pageSize=50&threaded=" + threaded;
		return new JSONObject(TestWebscriptExecuters.sendRequest(new GetRequest(url), 200, ADMIN).getContentAsString());
	}

	private static String commentsUrl(NodeRef entityNodeRef) {
		return "/api/node/" + entityNodeRef.toString().replace("://", "/") + "/comments";
	}

	private static String commentJson(String content, NodeRef replyTo, boolean restricted) throws Exception {
		JSONObject json = new JSONObject();
		json.put("title", "");
		json.put("content", "<p>" + content + "</p>");
		json.put("restricted", restricted);
		if (replyTo != null) {
			json.put(REPLY_TO, replyTo.toString());
		}
		return json.toString();
	}

	private static JSONObject findItem(JSONArray items, NodeRef nodeRef) throws Exception {
		for (int i = 0; i < items.length(); i++) {
			if (nodeRef.toString().equals(items.getJSONObject(i).getString("nodeRef"))) {
				return items.getJSONObject(i);
			}
		}
		throw new AssertionError("Comment not listed: " + nodeRef);
	}

	private NodeRef getReplyTarget(NodeRef replyNodeRef) {
		List<AssociationRef> assocs = nodeService.getTargetAssocs(replyNodeRef, BeCPGModel.ASSOC_COMMENT_REPLY_TO);
		return assocs.isEmpty() ? null : assocs.get(0).getTargetRef();
	}

	private boolean isRestricted(NodeRef commentNodeRef) {
		return Boolean.TRUE.equals(nodeService.getProperty(commentNodeRef, BeCPGModel.PROP_RESTRICTED_ACCESS));
	}

	private boolean isDeniedToExternalUsers(NodeRef commentNodeRef) {
		for (AccessPermission permission : permissionService.getAllSetPermissions(commentNodeRef)) {
			if (EXTERNAL_USER_GROUP.equals(permission.getAuthority()) && permission.getAccessStatus() == AccessStatus.DENIED) {
				return true;
			}
		}
		return false;
	}

	private NodeRef createRawMaterial(String name) {
		return inWriteTx(() -> BeCPGPLMTestHelper.createRawMaterial(getTestFolderNodeRef(), name));
	}

}
