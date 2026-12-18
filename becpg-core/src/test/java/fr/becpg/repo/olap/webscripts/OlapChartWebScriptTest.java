package fr.becpg.repo.olap.webscripts;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.StringWriter;
import java.util.List;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.model.SystemGroup;
import fr.becpg.repo.license.ModuleAccessGuard;
import fr.becpg.repo.olap.OlapService;

/**
 * Unit tests of the access control of {@link OlapChartWebScript}: a user without the OLAP module gets neither a
 * query result nor the address of the OLAP server.
 */
public class OlapChartWebScriptTest {

	private static final String NOT_LICENSED_ANSWER = "{\"error\":\"olapNotLicensed\"}";

	private final OlapService olapService = mock(OlapService.class);

	private final ModuleAccessGuard moduleAccessGuard = mock(ModuleAccessGuard.class);

	private final WebScriptRequest request = mock(WebScriptRequest.class);

	private final WebScriptResponse response = mock(WebScriptResponse.class);

	private final StringWriter answer = new StringWriter();

	private final OlapChartWebScript webScript = new OlapChartWebScript();

	@Before
	public void setUp() throws IOException {
		webScript.setOlapService(olapService);
		webScript.setModuleAccessGuard(moduleAccessGuard);
		when(response.getWriter()).thenReturn(answer);
	}

	@Test
	public void userWithoutTheOlapModuleIsRefusedBeforeAnyQuery() {
		when(moduleAccessGuard.isGrantedToCurrentUser(SystemGroup.OlapUser)).thenReturn(false);
		when(request.getParameter("mdx")).thenReturn("SELECT");
		when(request.getParameter("cube")).thenReturn("Products");

		webScript.execute(request, response);

		verify(response).setStatus(Status.STATUS_FORBIDDEN);
		Assert.assertEquals(NOT_LICENSED_ANSWER, answer.toString());
		verifyNoInteractions(olapService);
	}

	@Test
	public void userWithTheOlapModuleGetsTheCharts() {
		when(moduleAccessGuard.isGrantedToCurrentUser(SystemGroup.OlapUser)).thenReturn(true);
		when(olapService.retrieveOlapCharts()).thenReturn(List.of());

		webScript.execute(request, response);

		verify(olapService).retrieveOlapCharts();
		Assert.assertTrue(answer.toString().contains("\"queries\""));
	}
}
