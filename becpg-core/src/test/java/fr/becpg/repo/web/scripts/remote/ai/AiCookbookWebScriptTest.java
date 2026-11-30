package fr.becpg.repo.web.scripts.remote.ai;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.StringWriter;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.service.cmr.repository.ContentReader;
import org.alfresco.service.cmr.repository.ContentService;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.repo.helper.RepoService;

/**
 * Unit tests of {@link AiCookbookWebScript}: what an instance answers as its cookbook.
 */
public class AiCookbookWebScriptTest {

	private static final String AI_FOLDER_PATH = "System/AI";
	private static final String COOKBOOK_FILE_NAME = "cookbook.md";
	private static final String SKELETON = "<!--\nDescribe what is specific to this instance.\n-->\n";

	private static final NodeRef AI_FOLDER = new NodeRef("workspace://SpacesStore/ai-folder");
	private static final NodeRef COOKBOOK = new NodeRef("workspace://SpacesStore/cookbook");

	private final RepoService repoService = mock(RepoService.class);
	private final NodeService nodeService = mock(NodeService.class);
	private final ContentService contentService = mock(ContentService.class);
	private final WebScriptResponse resp = mock(WebScriptResponse.class);
	private final StringWriter body = new StringWriter();

	private AiCookbookWebScript webScript;

	@BeforeClass
	public static void initAuthenticationUtil() throws Exception {
		new AuthenticationUtil().afterPropertiesSet();
	}

	@Before
	public void setUp() throws IOException {
		AuthenticationUtil.setFullyAuthenticatedUser("jdoe");
		when(resp.getWriter()).thenReturn(body);

		webScript = new AiCookbookWebScript();
		webScript.setRepoService(repoService);
		webScript.setNodeService(nodeService);
		webScript.setContentService(contentService);
	}

	@After
	public void tearDown() {
		AuthenticationUtil.clearCurrentSecurityContext();
	}

	@Test
	public void answersTheGuidanceWithoutTheExplanatoryComment() throws IOException {
		givenCookbookFile(SKELETON + "\n### Naming conventions\nRaw materials are coded MP-xxxx.\n");

		webScript.execute(mock(WebScriptRequest.class), resp);

		assertEquals("### Naming conventions\nRaw materials are coded MP-xxxx.", body.toString());
		verify(resp).setStatus(Status.STATUS_OK);
	}

	@Test
	public void answersNoContentForTheUntouchedSkeleton() throws IOException {
		givenCookbookFile(SKELETON);

		webScript.execute(mock(WebScriptRequest.class), resp);

		assertEquals("", body.toString());
		verify(resp).setStatus(Status.STATUS_NO_CONTENT);
	}

	@Test
	public void answersNoContentBeforeInitRepoCreatedTheFolder() throws IOException {
		when(repoService.getFolderByPath(AI_FOLDER_PATH)).thenReturn(null);

		webScript.execute(mock(WebScriptRequest.class), resp);

		verify(resp).setStatus(Status.STATUS_NO_CONTENT);
	}

	private void givenCookbookFile(String content) {
		ContentReader reader = mock(ContentReader.class);
		when(reader.exists()).thenReturn(true);
		when(reader.getContentString()).thenReturn(content);
		when(repoService.getFolderByPath(AI_FOLDER_PATH)).thenReturn(AI_FOLDER);
		when(nodeService.getChildByName(AI_FOLDER, ContentModel.ASSOC_CONTAINS, COOKBOOK_FILE_NAME)).thenReturn(COOKBOOK);
		when(contentService.getReader(COOKBOOK, ContentModel.PROP_CONTENT)).thenReturn(reader);
	}

}
