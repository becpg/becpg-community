package fr.becpg.test.repo.activity;

import java.io.IOException;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Assert;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import fr.becpg.repo.activity.unsubscribe.ActivitiesUnsubscribeService;
import fr.becpg.test.BeCPGTestHelper;
import fr.becpg.test.RepoBaseTestCase;
import fr.becpg.test.utils.TestWebscriptExecuters;
import fr.becpg.test.utils.TestWebscriptExecuters.GetRequest;
import fr.becpg.test.utils.TestWebscriptExecuters.PostRequest;
import fr.becpg.test.utils.TestWebscriptExecuters.Response;

/**
 * Integration tests of the one-click unsubscribe link of the activity emails (RFC 8058).
 *
 * @author valentin
 */
public class ActivitiesUnsubscribeWebScriptIT extends RepoBaseTestCase {

	private static final String UNSUBSCRIBE_URL = "/becpg/activities/unsubscribe?token=";

	private static final String TOKEN_PARAMETER = "token=";

	private static final String ONE_CLICK_BODY = "List-Unsubscribe=One-Click";

	private static final String FORM_CONTENT_TYPE = "application/x-www-form-urlencoded";

	@Autowired
	private ActivitiesUnsubscribeService activitiesUnsubscribeService;

	private NodeRef createRecipient(String userName) {
		return inWriteTx(() -> {
			NodeRef person = BeCPGTestHelper.createUser(userName);
			nodeService.setProperty(person, ContentModel.PROP_EMAIL_FEED_DISABLED, false);
			return person;
		});
	}

	private String tokenOf(String userName) {
		String url = inWriteTx(() -> activitiesUnsubscribeService.apply(userName));
		return url.substring(url.indexOf(TOKEN_PARAMETER) + TOKEN_PARAMETER.length());
	}

	private static String alter(String token) {
		char last = token.charAt(token.length() - 1);
		return token.substring(0, token.length() - 1) + (last == 'A' ? 'B' : 'A');
	}

	private boolean isFeedDisabled(NodeRef person) {
		return inReadTx(() -> Boolean.TRUE.equals(nodeService.getProperty(person, ContentModel.PROP_EMAIL_FEED_DISABLED)));
	}

	private static Response postOneClick(String token) throws IOException {
		return TestWebscriptExecuters.sendRequest(new PostRequest(UNSUBSCRIBE_URL + token, ONE_CLICK_BODY, FORM_CONTENT_TYPE), 200);
	}

	@Test
	public void testOneClickPostDisablesTheActivityEmails() throws IOException {
		NodeRef person = createRecipient("unsubscribeOneClickUser");

		postOneClick(tokenOf("unsubscribeOneClickUser"));

		Assert.assertTrue(isFeedDisabled(person));
	}

	@Test
	public void testAlteredTokenChangesNothingAndAnswersAlike() throws IOException {
		NodeRef person = createRecipient("unsubscribeAlteredTokenUser");
		String token = tokenOf("unsubscribeAlteredTokenUser");

		String alteredAnswer = postOneClick(alter(token)).getContentAsString();
		Assert.assertFalse(isFeedDisabled(person));

		String validAnswer = postOneClick(token).getContentAsString();
		Assert.assertTrue(isFeedDisabled(person));
		Assert.assertEquals(validAnswer, alteredAnswer);
	}

	@Test
	public void testConfirmationPageChangesNothing() throws IOException {
		NodeRef person = createRecipient("unsubscribeConfirmationUser");
		String token = tokenOf("unsubscribeConfirmationUser");

		Response page = TestWebscriptExecuters.sendRequest(new GetRequest(UNSUBSCRIBE_URL + token), 200);
		Assert.assertTrue(page.getContentAsString(), page.getContentAsString().contains("method=\"post\""));
		Assert.assertFalse(isFeedDisabled(person));

		postOneClick(token);
		Assert.assertTrue(isFeedDisabled(person));
	}
}
