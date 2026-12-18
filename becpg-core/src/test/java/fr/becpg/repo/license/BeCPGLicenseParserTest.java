package fr.becpg.repo.license;

import org.json.JSONObject;
import org.junit.Assert;
import org.junit.Test;

import fr.becpg.model.SystemGroup;

/**
 * Unit tests of the reading of a license file by {@link BeCPGLicenseParser}: version 1 and version 2 keys, module
 * quotas and rejection of a file whose key does not match its content.
 */
public class BeCPGLicenseParserTest {

	private static final String LICENSE_NAME_KEY = "LicenseName";

	private static final String LICENSE_KEY_KEY = "LicenseKey";

	private static final String LICENSE_VERSION_KEY = "LicenseVersion";

	private static final String OLAP_KEY = "LicenseOlapNamed";

	private static final String AI_KEY = "LicenseAiNamed";

	private static final String REGULATORY_KEY = "LicenseRegulatoryNamed";

	private static final String SAMPLE_NAME = "beCPG Sample LICENSE";

	private static final String SAMPLE_V1_KEY = "YmVDUEcgU2FtcGxlIExJQ0VOU0UxMTEwMTEw";

	@Test
	public void deployedVersion1LicenseIsStillRead() {
		BeCPGLicense license = BeCPGLicenseParser.parse(sampleFile().put(LICENSE_KEY_KEY, SAMPLE_V1_KEY));

		Assert.assertEquals(SAMPLE_NAME, license.licenseName);
		Assert.assertEquals(1L, license.allowedNamedWrite);
		Assert.assertEquals(1L, license.allowedNamedRead);
		Assert.assertEquals(1L, license.allowedConcurrentWrite);
		Assert.assertEquals(10L, license.allowedConcurrentRead);
		Assert.assertEquals(10L, license.allowedConcurrentSupplier);
		Assert.assertTrue(license.installed);
	}

	@Test
	public void version1LicenseDisablesTheModulesEvenWhenTheFileNamesThem() {
		JSONObject file = sampleFile().put(LICENSE_KEY_KEY, SAMPLE_V1_KEY).put(OLAP_KEY, 5).put(AI_KEY, -1).put(REGULATORY_KEY, 3);

		BeCPGLicense license = BeCPGLicenseParser.parse(file);

		Assert.assertEquals(SAMPLE_NAME, license.licenseName);
		Assert.assertEquals(0L, license.allowedOlapNamed);
		Assert.assertEquals(0L, license.allowedAiNamed);
		Assert.assertEquals(0L, license.allowedRegulatoryNamed);
	}

	@Test
	public void version2LicenseCarriesTheModuleQuotas() {
		BeCPGLicense license = BeCPGLicenseParser.parse(version2File(0, 12, -1));

		Assert.assertEquals(SAMPLE_NAME, license.licenseName);
		Assert.assertEquals(BeCPGLicense.VERSION_2, license.licenseVersion);
		Assert.assertEquals(0L, license.allowedOlapNamed);
		Assert.assertEquals(12L, license.allowedAiNamed);
		Assert.assertEquals(-1L, license.allowedRegulatoryNamed);
		Assert.assertEquals(10L, license.allowedConcurrentRead);
	}

	@Test
	public void version2LicenseWithoutAModuleEntryDisablesThatModule() {
		JSONObject file = version2File(4, 0, 0);
		file.remove(AI_KEY);
		file.remove(REGULATORY_KEY);

		BeCPGLicense license = BeCPGLicenseParser.parse(file);

		Assert.assertEquals(4L, license.allowedOlapNamed);
		Assert.assertEquals(0L, license.allowedAiNamed);
		Assert.assertEquals(0L, license.allowedRegulatoryNamed);
	}

	@Test
	public void version1KeyOnAVersion2FileIsRejected() {
		JSONObject file = version2File(5, 5, 5).put(LICENSE_KEY_KEY, SAMPLE_V1_KEY);

		assertInvalid(BeCPGLicenseParser.parse(file));
	}

	@Test
	public void moduleQuotaChangedAfterSigningIsRejected() {
		JSONObject file = version2File(1, 1, 1).put(AI_KEY, 500);

		assertInvalid(BeCPGLicenseParser.parse(file));
	}

	@Test
	public void fileWithoutKeyIsRejected() {
		assertInvalid(BeCPGLicenseParser.parse(sampleFile()));
	}

	@Test
	public void unknownLicenseVersionIsRejected() {
		JSONObject file = sampleFile().put(LICENSE_KEY_KEY, SAMPLE_V1_KEY).put(LICENSE_VERSION_KEY, 3);

		assertInvalid(BeCPGLicenseParser.parse(file));
	}

	@Test
	public void version1KeyIsUnchanged() {
		BeCPGLicense license = new BeCPGLicense(SAMPLE_NAME, 10, 1, 10, 1, 1);

		Assert.assertEquals(SAMPLE_V1_KEY, BeCPGLicenseParser.computeLicenseKey(license));
		Assert.assertNotEquals(SAMPLE_V1_KEY, BeCPGLicenseParser.computeLicenseKey(license.withModules(0, 0, 0)));
	}

	@Test
	public void version2KeyTellsApartQuotasThatConcatenateAlike() {
		BeCPGLicense oneAndTen = new BeCPGLicense(SAMPLE_NAME, 10, 1, 10, 1, 1).withModules(1, 10, 0);
		BeCPGLicense elevenAndZero = new BeCPGLicense(SAMPLE_NAME, 10, 1, 10, 1, 1).withModules(11, 0, 0);

		Assert.assertNotEquals(BeCPGLicenseParser.computeLicenseKey(oneAndTen), BeCPGLicenseParser.computeLicenseKey(elevenAndZero));
	}

	private JSONObject sampleFile() {
		return new JSONObject().put(LICENSE_NAME_KEY, SAMPLE_NAME).put(SystemGroup.LicenseWriteNamed.toString(), 1)
				.put(SystemGroup.LicenseReadNamed.toString(), 1).put(SystemGroup.LicenseWriteConcurrent.toString(), 1)
				.put(SystemGroup.LicenseReadConcurrent.toString(), 10).put(SystemGroup.LicenseSupplierConcurrent.toString(), 10);
	}

	private JSONObject version2File(long olapNamed, long aiNamed, long regulatoryNamed) {
		BeCPGLicense signed = new BeCPGLicense(SAMPLE_NAME, 10, 1, 10, 1, 1).withModules(olapNamed, aiNamed, regulatoryNamed);
		return sampleFile().put(LICENSE_VERSION_KEY, BeCPGLicense.VERSION_2).put(OLAP_KEY, olapNamed).put(AI_KEY, aiNamed)
				.put(REGULATORY_KEY, regulatoryNamed).put(LICENSE_KEY_KEY, BeCPGLicenseParser.computeLicenseKey(signed));
	}

	private void assertInvalid(BeCPGLicense license) {
		Assert.assertEquals(BeCPGLicenseParser.INVALID_LICENSE_FILE, license.licenseName);
		Assert.assertTrue(license.installed);
		Assert.assertEquals(0L, license.allowedNamedRead);
		Assert.assertEquals(0L, license.allowedNamedWrite);
		Assert.assertEquals(0L, license.allowedConcurrentRead);
		Assert.assertEquals(0L, license.allowedConcurrentWrite);
		Assert.assertEquals(0L, license.allowedConcurrentSupplier);
		Assert.assertEquals(0L, license.allowedOlapNamed);
		Assert.assertEquals(0L, license.allowedAiNamed);
		Assert.assertEquals(0L, license.allowedRegulatoryNamed);
	}

}
