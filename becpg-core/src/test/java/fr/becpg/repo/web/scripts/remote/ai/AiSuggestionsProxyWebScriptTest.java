package fr.becpg.repo.web.scripts.remote.ai;

import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.StringWriter;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.repo.authentication.BeCPGTicketService;
import fr.becpg.repo.license.ModuleAccessGuard;
import fr.becpg.model.SystemGroup;
import fr.becpg.repo.system.SystemConfigurationKeys;
import fr.becpg.repo.system.SystemConfigurationService;

/**
 * Unit tests of the refusals of {@link AiSuggestionsProxyWebScript}: an instance whose AI is switched off, or a user
 * without the AI module, starts no suggestion, even with a becpg-ai address configured.
 */
public class AiSuggestionsProxyWebScriptTest {

	private static final String CONF_AI_SERVER_URL = "beCPG.ai.serverUrl";

	private static final String UNREACHABLE_AI_SERVER = "http://localhost:1";

	private static final String NOT_CONFIGURED_ANSWER = "{\"error\":\"aiNotConfigured\"}";

	private static final String NOT_LICENSED_ANSWER = "{\"error\":\"aiNotLicensed\"}";

	private final SystemConfigurationService configuration = mock(SystemConfigurationService.class, CALLS_REAL_METHODS);

	private final BeCPGTicketService ticketService = mock(BeCPGTicketService.class);

	private final ModuleAccessGuard moduleAccessGuard = mock(ModuleAccessGuard.class);

	private final WebScriptRequest request = mock(WebScriptRequest.class);

	private final WebScriptResponse response = mock(WebScriptResponse.class);

	private final StringWriter answer = new StringWriter();

	private final AiSuggestionsProxyWebScript proxy = new AiSuggestionsProxyWebScript();

	@Before
	public void setUp() throws IOException {
		proxy.setSystemConfigurationService(configuration);
		proxy.setBeCPGTicketService(ticketService);
		proxy.setModuleAccessGuard(moduleAccessGuard);
		proxy.setOperation("suggestions");
		when(response.getWriter()).thenReturn(answer);
		when(configuration.confValue(CONF_AI_SERVER_URL)).thenReturn(UNREACHABLE_AI_SERVER);
	}

	@Test
	public void switchedOffInstanceStartsNoSuggestion() throws IOException {
		when(configuration.confValue(SystemConfigurationKeys.AI_ENABLED)).thenReturn("false");

		proxy.execute(request, response);

		verify(response).setStatus(Status.STATUS_SERVICE_UNAVAILABLE);
		Assert.assertEquals(NOT_CONFIGURED_ANSWER, answer.toString());
		verify(ticketService, never()).getCurrentAuthToken();
	}

	@Test
	public void userWithoutTheAiModuleStartsNoSuggestion() throws IOException {
		when(moduleAccessGuard.isGrantedToCurrentUser(SystemGroup.AiUser)).thenReturn(false);

		proxy.execute(request, response);

		verify(response).setStatus(Status.STATUS_FORBIDDEN);
		Assert.assertEquals(NOT_LICENSED_ANSWER, answer.toString());
		verify(ticketService, never()).getCurrentAuthToken();
	}

	@Test
	public void userWithTheAiModuleReachesTheAiServer() throws IOException {
		when(moduleAccessGuard.isGrantedToCurrentUser(SystemGroup.AiUser)).thenReturn(true);
		when(request.getParameter("nodeRef")).thenReturn("workspace://SpacesStore/0000");

		proxy.execute(request, response);

		verify(ticketService).getCurrentAuthToken();
		verify(response, never()).setStatus(Status.STATUS_FORBIDDEN);
	}
}
