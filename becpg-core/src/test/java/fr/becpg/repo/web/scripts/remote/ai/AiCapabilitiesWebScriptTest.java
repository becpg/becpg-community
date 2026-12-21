package fr.becpg.repo.web.scripts.remote.ai;

import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.StringWriter;

import org.alfresco.service.cmr.module.ModuleService;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.PersonService;
import org.alfresco.service.namespace.NamespaceService;
import org.json.JSONObject;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.model.SystemGroup;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.license.ModuleAccessGuard;
import fr.becpg.repo.system.SystemConfigurationKeys;
import fr.becpg.repo.system.SystemConfigurationService;

/**
 * Unit tests of the AI access that {@link AiCapabilitiesWebScript} announces to becpg-ai: the access of the caller to
 * the AI module, closed for everyone on an instance whose AI is switched off.
 */
public class AiCapabilitiesWebScriptTest {

	private static final String KEY_AI_ACCESS = "aiAccess";

	private final ModuleAccessGuard moduleAccessGuard = mock(ModuleAccessGuard.class);

	private final SystemConfigurationService configuration = mock(SystemConfigurationService.class, CALLS_REAL_METHODS);

	private final WebScriptResponse response = mock(WebScriptResponse.class);

	private final StringWriter answer = new StringWriter();

	private final AiCapabilitiesWebScript capabilities = new AiCapabilitiesWebScript();

	@Before
	public void setUp() throws IOException {
		capabilities.setNodeService(mock(NodeService.class));
		capabilities.setNamespaceService(mock(NamespaceService.class));
		capabilities.setPersonService(mock(PersonService.class));
		capabilities.setEntityDictionaryService(mock(EntityDictionaryService.class));
		capabilities.setModuleService(mock(ModuleService.class));
		capabilities.setModuleAccessGuard(moduleAccessGuard);
		capabilities.setSystemConfigurationService(configuration);
		when(response.getWriter()).thenReturn(answer);
	}

	@Test
	public void userWithTheAiModuleIsAnnouncedWithAiAccess() throws IOException {
		when(moduleAccessGuard.isGrantedToCurrentUser(SystemGroup.AiUser)).thenReturn(true);

		Assert.assertTrue(announcedAiAccess());
	}

	@Test
	public void userWithoutTheAiModuleIsAnnouncedWithoutAiAccess() throws IOException {
		when(moduleAccessGuard.isGrantedToCurrentUser(SystemGroup.AiUser)).thenReturn(false);

		Assert.assertFalse(announcedAiAccess());
	}

	@Test
	public void switchedOffInstanceAnnouncesNoAiAccessEvenToAUserWithTheAiModule() throws IOException {
		when(moduleAccessGuard.isGrantedToCurrentUser(SystemGroup.AiUser)).thenReturn(true);
		when(configuration.confValue(SystemConfigurationKeys.AI_ENABLED)).thenReturn("false");

		Assert.assertFalse(announcedAiAccess());
	}

	private boolean announcedAiAccess() throws IOException {
		capabilities.execute(mock(WebScriptRequest.class), response);
		return new JSONObject(answer.toString()).getBoolean(KEY_AI_ACCESS);
	}
}
