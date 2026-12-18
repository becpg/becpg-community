package fr.becpg.repo.web.scripts.regulatory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.StringWriter;
import java.util.Optional;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.model.SystemGroup;
import fr.becpg.repo.license.ModuleAccessGuard;
import fr.becpg.repo.regulatory.becpg.regulatory.RegulatoryComplianceViewService;

/**
 * Unit tests of the activation of the embedded regulatory view: configured on the instance, and open to the user.
 */
public class RegulatoryViewConfigWebScriptTest {

	private static final String UI_URL = "https://regulatory.becpg.fr";

	private final RegulatoryComplianceViewService service = mock(RegulatoryComplianceViewService.class);

	private final ModuleAccessGuard moduleAccessGuard = mock(ModuleAccessGuard.class);

	private final WebScriptRequest request = mock(WebScriptRequest.class);

	private final WebScriptResponse response = mock(WebScriptResponse.class);

	private final StringWriter body = new StringWriter();

	private final RegulatoryViewConfigWebScript webScript = new RegulatoryViewConfigWebScript();

	@Before
	public void setUp() throws Exception {
		webScript.setRegulatoryComplianceViewService(service);
		webScript.setModuleAccessGuard(moduleAccessGuard);
		when(response.getWriter()).thenReturn(body);
		when(service.uiUrl()).thenReturn(Optional.of(UI_URL));
	}

	@Test
	public void viewIsEnabledForAUserWithTheRegulatoryModule() throws Exception {
		when(moduleAccessGuard.isGrantedToCurrentUser(SystemGroup.RegulatoryUser)).thenReturn(true);

		webScript.execute(request, response);

		JSONObject config = new JSONObject(body.toString());
		assertTrue(config.getBoolean("enabled"));
		assertEquals(UI_URL, config.getString("uiUrl"));
	}

	@Test
	public void viewIsDisabledForAUserWithoutTheRegulatoryModule() throws Exception {
		when(moduleAccessGuard.isGrantedToCurrentUser(SystemGroup.RegulatoryUser)).thenReturn(false);

		webScript.execute(request, response);

		assertEquals("{\"enabled\":false}", body.toString());
	}
}
