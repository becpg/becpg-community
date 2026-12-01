/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.test.repo.web.scripts.remote;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.PermissionService;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptException;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.common.BeCPGException;
import fr.becpg.repo.web.scripts.remote.AbstractEntityWebScript;
import net.sf.acegisecurity.AccessDeniedException;

/**
 * Tells a refused permission apart from a genuine internal error, whichever of the two unrelated
 * {@code AccessDeniedException} classes was raised and however deep the export wrapped it. An
 * export that mistakes one for the other answers 500 where it owes a 403.
 *
 * Also pins the status of a node the user cannot read: 403, since Share reloads the whole page on
 * a 401 and sends a wizard back to its first step (#38992).
 *
 * @author matthieu
 */
public class AbstractEntityWebScriptTest {

	private static final String NODE_REF_PARAM = "nodeRef";

	private static final NodeRef ENTITY = new NodeRef("workspace://SpacesStore/entity-38992");

	/** Opens the analysis to the test, the base class keeping it to its own subclasses. */
	private static class ExportUnderTest extends AbstractEntityWebScript {

		@Override
		public void executeInternal(WebScriptRequest req, WebScriptResponse resp) throws IOException {
			// nothing to execute, only the exception analysis is under test
		}

		boolean refuses(Throwable t) {
			return isAccessDenied(t);
		}

		NodeRef find(WebScriptRequest req) {
			return findEntity(req);
		}
	}

	private final ExportUnderTest export = new ExportUnderTest();

	private final NodeService nodeService = mock(NodeService.class);

	private final PermissionService permissionService = mock(PermissionService.class);

	private final WebScriptRequest request = mock(WebScriptRequest.class);

	@Before
	public void setUp() {
		export.setNodeService(nodeService);
		export.setPermissionService(permissionService);
		when(request.getParameter(NODE_REF_PARAM)).thenReturn(ENTITY.toString());
		when(nodeService.exists(ENTITY)).thenReturn(true);
	}

	@Test
	public void detectsTheAcegiRefusal() {
		Assert.assertTrue(export.refuses(new AccessDeniedException("Access refused")));
	}

	@Test
	public void detectsTheRepositoryRefusal() {
		Assert.assertTrue(export.refuses(new org.alfresco.repo.security.permissions.AccessDeniedException("Access refused")));
	}

	@Test
	public void detectsARefusalTheExportWrapped() {
		BeCPGException wrapped = new BeCPGException("Cannot export entity",
				new org.alfresco.repo.security.permissions.AccessDeniedException("Access refused"));

		Assert.assertTrue(export.refuses(wrapped));
	}

	@Test
	public void leavesAnInternalErrorAlone() {
		Assert.assertFalse(export.refuses(new BeCPGException("Cannot export entity", new IllegalStateException("boom"))));
	}

	@Test
	public void findsAReadableEntity() {
		when(permissionService.hasReadPermission(ENTITY)).thenReturn(AccessStatus.ALLOWED);

		Assert.assertEquals(ENTITY, export.find(request));
	}

	@Test
	public void answersForbiddenOnAnUnreadableEntity() {
		when(permissionService.hasReadPermission(ENTITY)).thenReturn(AccessStatus.DENIED);

		WebScriptException refusal = Assert.assertThrows(WebScriptException.class, () -> export.find(request));

		Assert.assertEquals(Status.STATUS_FORBIDDEN, refusal.getStatus());
	}

	@Test
	public void answersNotFoundOnAMissingEntity() {
		when(nodeService.exists(ENTITY)).thenReturn(false);

		WebScriptException missing = Assert.assertThrows(WebScriptException.class, () -> export.find(request));

		Assert.assertEquals(Status.STATUS_NOT_FOUND, missing.getStatus());
	}
}
