package fr.becpg.repo.license;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashSet;

import org.alfresco.repo.security.authentication.AbstractAuthenticationService;
import org.alfresco.service.cmr.security.PermissionService;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.SystemGroup;
import fr.becpg.repo.cache.BeCPGCacheService;
import fr.becpg.repo.helper.AuthorityHelper;

/**
 * Unit tests of the quota rules of {@link BeCPGLicenseManager}: unlimited named licenses, instance without license
 * file, module activation and module quota, against a license and group members faked in memory.
 */
public class BeCPGLicenseManagerTest {

	private static final String LICENSE_NAME = "beCPG Test LICENSE";

	private static final String LICENSE_CACHE_KEY = "license";

	private static final String SHOW_LICENSE_WARNING_FIELD = "showLicenseWarning";

	@Mock
	private BeCPGCacheService beCPGCacheService;

	@Mock
	private AbstractAuthenticationService authenticationService;

	@InjectMocks
	private BeCPGLicenseManager licenseManager;

	private AutoCloseable mocks;

	private MockedStatic<AuthorityHelper> authorityHelper;

	@Before
	public void setUp() throws ReflectiveOperationException {
		mocks = MockitoAnnotations.openMocks(this);
		authorityHelper = mockStatic(AuthorityHelper.class);
		givenLicenseChecks(true);
		for (SystemGroup group : SystemGroup.values()) {
			givenMembers(group);
		}
	}

	@After
	public void tearDown() throws Exception {
		authorityHelper.close();
		mocks.close();
	}

	@Test
	public void unlimitedNamedLicensesAreNeverExceeded() {
		givenLicense(installed(new BeCPGLicense(LICENSE_NAME, 5, 5, 5, -1, -1)));
		givenMembers(SystemGroup.LicenseReadNamed, "alice", "bob", "carol");
		givenMembers(SystemGroup.LicenseWriteNamed, "dave", "erin");

		Assert.assertTrue(licenseManager.isLicenseValid());

		givenLicense(installed(new BeCPGLicense(LICENSE_NAME, 5, 5, 5, 1, -1)));

		Assert.assertFalse(licenseManager.isLicenseValid());
	}

	@Test
	public void instanceWithoutLicenseFileIsNotValid() {
		givenLicense(new BeCPGLicense());

		Assert.assertFalse(licenseManager.isLicenseValid());

		givenLicense(installed(new BeCPGLicense()));

		Assert.assertTrue(licenseManager.isLicenseValid());
	}

	@Test
	public void moduleIsLicensedWhenItsQuotaIsPositiveOrUnlimited() {
		givenLicense(installed(new BeCPGLicense(LICENSE_NAME, 5, 5, 5, 5, 5)).withModules(0, 12, -1));

		Assert.assertFalse(licenseManager.isModuleLicensed(SystemGroup.OlapUser));
		Assert.assertTrue(licenseManager.isModuleLicensed(SystemGroup.AiUser));
		Assert.assertTrue(licenseManager.isModuleLicensed(SystemGroup.RegulatoryUser));
		Assert.assertEquals(12L, licenseManager.getAllowedModuleNamed(SystemGroup.AiUser));
		Assert.assertEquals(-1L, licenseManager.getAllowedModuleNamed(SystemGroup.RegulatoryUser));
	}

	@Test
	public void modulesAreDisabledWithoutLicenseFile() {
		givenLicense(new BeCPGLicense());

		Assert.assertFalse(licenseManager.isModuleLicensed(SystemGroup.OlapUser));
		Assert.assertFalse(licenseManager.isModuleLicensed(SystemGroup.AiUser));
		Assert.assertFalse(licenseManager.isModuleLicensed(SystemGroup.RegulatoryUser));

		givenLicense(installed(new BeCPGLicense()).withModules(1, 1, 1));

		Assert.assertTrue(licenseManager.isModuleLicensed(SystemGroup.OlapUser));
	}

	@Test
	public void modulesAreOpenWhenLicenseChecksAreSwitchedOff() throws ReflectiveOperationException {
		givenLicense(new BeCPGLicense());

		Assert.assertFalse(licenseManager.isModuleLicensed(SystemGroup.AiUser));

		givenLicenseChecks(false);

		Assert.assertTrue(licenseManager.isModuleLicensed(SystemGroup.OlapUser));
		Assert.assertTrue(licenseManager.isModuleLicensed(SystemGroup.AiUser));
		Assert.assertTrue(licenseManager.isModuleLicensed(SystemGroup.RegulatoryUser));
	}

	@Test
	public void moduleQuotaIsExceededAboveItsNumberOfNamedUsers() {
		givenLicense(installed(new BeCPGLicense(LICENSE_NAME, 5, 5, 5, 5, 5)).withModules(0, 2, 0));
		givenMembers(SystemGroup.AiUser, "alice", "bob");

		Assert.assertFalse(licenseManager.isModuleQuotaExceeded(SystemGroup.AiUser));

		givenMembers(SystemGroup.AiUser, "alice", "bob", "carol");

		Assert.assertTrue(licenseManager.isModuleQuotaExceeded(SystemGroup.AiUser));
	}

	@Test
	public void unlimitedOrDisabledModuleNeverExceedsItsQuota() {
		givenLicense(installed(new BeCPGLicense(LICENSE_NAME, 5, 5, 5, 5, 5)).withModules(-1, 0, 1));
		givenMembers(SystemGroup.OlapUser, "alice", "bob", "carol");
		givenMembers(SystemGroup.AiUser, "alice", "bob", "carol");
		givenMembers(SystemGroup.RegulatoryUser, "alice", "bob", "carol");

		Assert.assertFalse(licenseManager.isModuleQuotaExceeded(SystemGroup.OlapUser));
		Assert.assertFalse(licenseManager.isModuleQuotaExceeded(SystemGroup.AiUser));
		Assert.assertTrue(licenseManager.isModuleQuotaExceeded(SystemGroup.RegulatoryUser));
	}

	@Test
	public void specialUsersDoNotConsumeAModuleLicense() {
		givenLicense(installed(new BeCPGLicense(LICENSE_NAME, 5, 5, 5, 5, 5)).withModules(0, 1, 0));
		givenMembers(SystemGroup.AiUser, "admin", "support@becpg.fr", "alice");

		Assert.assertFalse(licenseManager.isModuleQuotaExceeded(SystemGroup.AiUser));

		givenMembers(SystemGroup.AiUser, "admin", "support@becpg.fr", "alice", "bob");

		Assert.assertTrue(licenseManager.isModuleQuotaExceeded(SystemGroup.AiUser));
	}

	@Test
	public void unlicensedModuleStaysOpenToSpecialUsersOnly() {
		givenLicense(installed(new BeCPGLicense(LICENSE_NAME, 5, 5, 5, 5, 5)).withModules(0, 0, 3));

		Assert.assertTrue(licenseManager.isModuleOpenTo(SystemGroup.AiUser, "admin"));
		Assert.assertTrue(licenseManager.isModuleOpenTo(SystemGroup.AiUser, "support@becpg.fr"));
		Assert.assertFalse(licenseManager.isModuleOpenTo(SystemGroup.AiUser, "alice"));
		Assert.assertTrue(licenseManager.isModuleOpenTo(SystemGroup.RegulatoryUser, "alice"));
	}

	@Test
	public void groupThatIsNotAModuleHasNoQuota() {
		givenLicense(installed(new BeCPGLicense(LICENSE_NAME, 5, 5, 5, 5, 5)).withModules(1, 1, 1));

		Assert.assertThrows(IllegalArgumentException.class, () -> licenseManager.getAllowedModuleNamed(SystemGroup.SystemMgr));
	}

	private BeCPGLicense installed(BeCPGLicense license) {
		license.installed = true;
		return license;
	}

	private void givenLicenseChecks(boolean enabled) throws ReflectiveOperationException {
		Field showLicenseWarning = BeCPGLicenseManager.class.getDeclaredField(SHOW_LICENSE_WARNING_FIELD);
		showLicenseWarning.setAccessible(true);
		showLicenseWarning.setBoolean(licenseManager, enabled);
	}

	private void givenLicense(BeCPGLicense license) {
		when(beCPGCacheService.<BeCPGLicense> getFromCache(eq(BeCPGLicenseManager.class.getName()), eq(LICENSE_CACHE_KEY), any()))
				.thenReturn(license);
	}

	private void givenMembers(SystemGroup group, String... members) {
		authorityHelper.when(() -> AuthorityHelper.extractPeople(PermissionService.GROUP_PREFIX + group))
				.thenAnswer(invocation -> new HashSet<>(Arrays.asList(members)));
	}

}
