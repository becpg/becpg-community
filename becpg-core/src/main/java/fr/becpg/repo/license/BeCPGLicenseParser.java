package fr.becpg.repo.license;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONException;
import org.json.JSONObject;

import fr.becpg.model.SystemGroup;

/**
 * Reads a license file into a {@link BeCPGLicense} and checks its key. Stateless and thread-safe.
 *
 * <p>A file without {@code LicenseVersion} is a version 1 license: its key covers the name and the five user
 * quotas, and it leaves the modules disabled. The key of a version 2 file also covers the module quotas it carries.</p>
 *
 * @author matthieu
 */
public final class BeCPGLicenseParser {

	/** Name given to the license read from a file whose key does not match its content. */
	public static final String INVALID_LICENSE_FILE = "Invalid license file";

	static final String KEY_LICENSE_NAME = "LicenseName";

	static final String KEY_LICENSE_KEY = "LicenseKey";

	static final String KEY_LICENSE_VERSION = "LicenseVersion";

	static final String KEY_OLAP_NAMED = "LicenseOlapNamed";

	static final String KEY_AI_NAMED = "LicenseAiNamed";

	static final String KEY_REGULATORY_NAMED = "LicenseRegulatoryNamed";

	private static final String MODULE_QUOTA_SEPARATOR = "|";

	private static final long UNLIMITED = -1L;

	private static final long DISABLED = 0L;

	private static final Log logger = LogFactory.getLog(BeCPGLicenseParser.class);

	private BeCPGLicenseParser() {
	}

	/**
	 * Reads a license file.
	 *
	 * @param licenseFile the content of the license file
	 * @return the license of the file, or a license named {@link #INVALID_LICENSE_FILE} with every quota at zero
	 *         when the file is unreadable or its key does not match its content
	 */
	public static BeCPGLicense parse(JSONObject licenseFile) {
		try {
			BeCPGLicense license = readLicense(licenseFile);
			if (isKnownVersion(license) && licenseFile.has(KEY_LICENSE_KEY)
					&& isValidKey(licenseFile.getString(KEY_LICENSE_KEY), license)) {
				return license;
			}
		} catch (JSONException e) {
			logger.error("Unreadable license file", e);
		}
		return invalidLicense();
	}

	/**
	 * Tells whether a key is the one of a license.
	 *
	 * @param licenseKey the key found in the license file
	 * @param license the license read from that file
	 * @return true when the key matches the name and the quotas of the license
	 */
	public static boolean isValidKey(String licenseKey, BeCPGLicense license) {
		boolean valid = licenseKey.trim().equalsIgnoreCase(computeLicenseKey(license));
		if (!valid) {
			logger.error("License key does not match the content of the license file for: " + license);
		}
		return valid;
	}

	/**
	 * Computes the key of a license, from its name and its quotas. The version 1 key covers the name and the five
	 * user quotas; the version 2 key adds the three module quotas, each behind a separator.
	 *
	 * @param license the license whose key is computed
	 * @return the key expected in the license file
	 */
	public static String computeLicenseKey(BeCPGLicense license) {
		StringBuilder key = new StringBuilder(license.licenseName).append(license.allowedNamedRead).append(license.allowedNamedWrite)
				.append(license.allowedConcurrentRead).append(license.allowedConcurrentWrite).append(license.allowedConcurrentSupplier);
		if (license.licenseVersion == BeCPGLicense.VERSION_2) {
			key.append(MODULE_QUOTA_SEPARATOR).append(license.allowedOlapNamed).append(MODULE_QUOTA_SEPARATOR)
					.append(license.allowedAiNamed).append(MODULE_QUOTA_SEPARATOR).append(license.allowedRegulatoryNamed);
		}
		return Base64.getEncoder().encodeToString(key.toString().getBytes(StandardCharsets.UTF_8));
	}

	private static BeCPGLicense readLicense(JSONObject licenseFile) {
		BeCPGLicense license = new BeCPGLicense();
		license.installed = true;
		license.licenseName = licenseFile.optString(KEY_LICENSE_NAME, license.licenseName);
		license.allowedNamedRead = readQuota(licenseFile, SystemGroup.LicenseReadNamed.toString(), UNLIMITED);
		license.allowedNamedWrite = readQuota(licenseFile, SystemGroup.LicenseWriteNamed.toString(), UNLIMITED);
		license.allowedConcurrentRead = readQuota(licenseFile, SystemGroup.LicenseReadConcurrent.toString(), UNLIMITED);
		license.allowedConcurrentWrite = readQuota(licenseFile, SystemGroup.LicenseWriteConcurrent.toString(), UNLIMITED);
		license.allowedConcurrentSupplier = readQuota(licenseFile, SystemGroup.LicenseSupplierConcurrent.toString(), UNLIMITED);
		license.licenseVersion = licenseFile.has(KEY_LICENSE_VERSION) ? licenseFile.getInt(KEY_LICENSE_VERSION) : BeCPGLicense.VERSION_1;
		if (license.licenseVersion == BeCPGLicense.VERSION_2) {
			license.withModules(readQuota(licenseFile, KEY_OLAP_NAMED, DISABLED), readQuota(licenseFile, KEY_AI_NAMED, DISABLED),
					readQuota(licenseFile, KEY_REGULATORY_NAMED, DISABLED));
		}
		return license;
	}

	private static long readQuota(JSONObject licenseFile, String key, long defaultQuota) {
		return licenseFile.has(key) ? licenseFile.getLong(key) : defaultQuota;
	}

	private static boolean isKnownVersion(BeCPGLicense license) {
		return (license.licenseVersion == BeCPGLicense.VERSION_1) || (license.licenseVersion == BeCPGLicense.VERSION_2);
	}

	private static BeCPGLicense invalidLicense() {
		BeCPGLicense license = new BeCPGLicense(INVALID_LICENSE_FILE, DISABLED, DISABLED, DISABLED, DISABLED, DISABLED);
		license.installed = true;
		return license;
	}

}
