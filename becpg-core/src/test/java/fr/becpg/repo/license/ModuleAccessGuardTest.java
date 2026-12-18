package fr.becpg.repo.license;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Set;

import org.alfresco.service.cmr.security.AuthorityService;
import org.alfresco.service.cmr.security.PermissionService;
import org.junit.Assert;
import org.junit.Test;

import fr.becpg.model.SystemGroup;

/**
 * Unit tests of the server-side access rule of a licensed module: the user is a member of the group of the module,
 * and the license opens the module to that user.
 */
public class ModuleAccessGuardTest {

	private static final String USER = "alice";

	private static final String OLAP_GROUP = PermissionService.GROUP_PREFIX + SystemGroup.OlapUser;

	private final BeCPGLicenseManager licenseManager = mock(BeCPGLicenseManager.class);

	private final AuthorityService authorityService = mock(AuthorityService.class);

	private final ModuleAccessGuard guard = new ModuleAccessGuard(licenseManager, authorityService);

	@Test
	public void memberOfAnOpenModuleIsGranted() {
		givenGroups(OLAP_GROUP);
		givenModuleOpen(true);

		Assert.assertTrue(guard.isGranted(SystemGroup.OlapUser, USER));
	}

	@Test
	public void memberOfAClosedModuleIsDenied() {
		givenGroups(OLAP_GROUP);
		givenModuleOpen(false);

		Assert.assertFalse(guard.isGranted(SystemGroup.OlapUser, USER));
	}

	@Test
	public void userOutsideTheGroupIsDeniedEvenWhenTheLicenseOpensTheModule() {
		givenGroups(PermissionService.GROUP_PREFIX + SystemGroup.AiUser);
		givenModuleOpen(true);

		Assert.assertFalse(guard.isGranted(SystemGroup.OlapUser, USER));
	}

	@Test
	public void unauthenticatedCallIsDenied() {
		Assert.assertFalse(guard.isGranted(SystemGroup.OlapUser, null));
	}

	private void givenGroups(String... groups) {
		when(authorityService.getAuthoritiesForUser(USER)).thenReturn(Set.of(groups));
	}

	private void givenModuleOpen(boolean open) {
		when(licenseManager.isModuleOpenTo(SystemGroup.OlapUser, USER)).thenReturn(open);
	}
}
