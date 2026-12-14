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
 * Unit tests of {@link AiInstructionsWebScript}: what an instance answers as its MCP server instructions.
 */
public class AiInstructionsWebScriptTest {

	private static final String AI_FOLDER_PATH = "System/AI";
	private static final String INSTRUCTIONS_FILE_NAME = "instructions.md";
	private static final String EXPLANATORY_COMMENT = "<!--\nThis file replaces the default MCP server instructions.\n-->\n";

	private static final NodeRef AI_FOLDER = new NodeRef("workspace://SpacesStore/ai-folder");
	private static final NodeRef INSTRUCTIONS = new NodeRef("workspace://SpacesStore/instructions");

	private final RepoService repoService = mock(RepoService.class);
	private final NodeService nodeService = mock(NodeService.class);
	private final ContentService contentService = mock(ContentService.class);
	private final WebScriptResponse resp = mock(WebScriptResponse.class);
	private final StringWriter body = new StringWriter();

	private AiInstructionsWebScript webScript;

	@BeforeClass
	public static void initAuthenticationUtil() throws Exception {
		new AuthenticationUtil().afterPropertiesSet();
	}

	@Before
	public void setUp() throws IOException {
		AuthenticationUtil.setFullyAuthenticatedUser("jdoe");
		when(resp.getWriter()).thenReturn(body);

		webScript = new AiInstructionsWebScript();
		webScript.setRepoService(repoService);
		webScript.setNodeService(nodeService);
		webScript.setContentService(contentService);
	}

	@After
	public void tearDown() {
		AuthenticationUtil.clearCurrentSecurityContext();
	}

	@Test
	public void answersTheInstructionsWithoutTheExplanatoryComment() throws IOException {
		givenInstructionsFile(EXPLANATORY_COMMENT + "\n## Rules\n1. Ask before any deletion.\n");

		webScript.execute(mock(WebScriptRequest.class), resp);

		assertEquals("## Rules\n1. Ask before any deletion.", body.toString());
		verify(resp).setStatus(Status.STATUS_OK);
	}

	@Test
	public void answersNoContentForAFileEmptiedDownToItsComment() throws IOException {
		givenInstructionsFile(EXPLANATORY_COMMENT);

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

	private void givenInstructionsFile(String content) {
		ContentReader reader = mock(ContentReader.class);
		when(reader.exists()).thenReturn(true);
		when(reader.getContentString()).thenReturn(content);
		when(repoService.getFolderByPath(AI_FOLDER_PATH)).thenReturn(AI_FOLDER);
		when(nodeService.getChildByName(AI_FOLDER, ContentModel.ASSOC_CONTAINS, INSTRUCTIONS_FILE_NAME)).thenReturn(INSTRUCTIONS);
		when(contentService.getReader(INSTRUCTIONS, ContentModel.PROP_CONTENT)).thenReturn(reader);
	}

}
