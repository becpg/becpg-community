package fr.becpg.repo.license;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.security.authentication.AbstractAuthenticationService;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.service.cmr.repository.ContentReader;
import org.alfresco.service.cmr.repository.ContentService;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.AuthorityService;
import org.alfresco.service.cmr.security.PermissionService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Service;

import fr.becpg.model.SystemGroup;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.cache.BeCPGCacheService;
import fr.becpg.repo.helper.AuthorityHelper;
import fr.becpg.repo.helper.RepoService;

/**
 * <p>BeCPGLicenseManager class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
@Service("becpgLicenseManager")
@DependsOn
public class BeCPGLicenseManager {

	private static final String LICENSE_CACHE_KEY = "license";

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(BeCPGLicenseManager.class);

	@Autowired
	private BeCPGCacheService beCPGCacheService;

	@Autowired
	private RepoService repoService;

	@Autowired
	private NodeService nodeService;

	@Autowired
	private ContentService contentService;

	@Autowired
	private AbstractAuthenticationService authenticationService;

	@Autowired
	private AuthorityService authorityService;
	
	@Value("${beCPG.licence.showWarning:true}")
	private boolean showLicenseWarning;

	/**
	 * <p>isShowUnauthorizedWarning.</p>
	 *
	 * @return a boolean.
	 */
	public boolean isShowLicenseWarning() {
		return showLicenseWarning;
	}
	
	/**
	 * <p>getAllowedConcurrentRead.</p>
	 *
	 * @return a long.
	 */
	public long getAllowedConcurrentRead() {
		return getLicense().allowedConcurrentRead;
	}

	/**
	 * <p>getLicense.</p>
	 *
	 * @return a {@link fr.becpg.repo.license.BeCPGLicense} object
	 */
	private BeCPGLicense getLicense() {
		return beCPGCacheService.getFromCache(BeCPGLicenseManager.class.getName(), LICENSE_CACHE_KEY, () -> {
			JSONObject licenseFile = getLicenseFile();
			return licenseFile != null ? BeCPGLicenseParser.parse(licenseFile) : new BeCPGLicense();
		});
	}

	/**
	 * <p>getAllowedConcurrentWrite.</p>
	 *
	 * @return a long.
	 */
	public long getAllowedConcurrentWrite() {
		return getLicense().allowedConcurrentWrite;
	}

	/**
	 * <p>getAllowedConcurrentSupplier.</p>
	 *
	 * @return a long.
	 */
	public long getAllowedConcurrentSupplier() {
		return getLicense().allowedConcurrentSupplier;
	}

	/**
	 * <p>getAllowedNamedWrite.</p>
	 *
	 * @return a long.
	 */
	public long getAllowedNamedWrite() {
		return getLicense().allowedNamedWrite;
	}

	/**
	 * <p>getAllowedNamedRead.</p>
	 *
	 * @return a long.
	 */
	public long getAllowedNamedRead() {
		return getLicense().allowedNamedRead;
	}

	/**
	 * <p>getLicenseName.</p>
	 *
	 * @return a {@link java.lang.String} object.
	 */
	public String getLicenseName() {
		return getLicense().licenseName;
	}
	
	/**
	 * Tells whether the instance runs under a valid license: a license file is installed, its key matches its
	 * content and the named licenses are not exceeded.
	 *
	 * @return false when no license file is installed, when it is invalid or when a named license is exceeded
	 */
	public boolean isLicenseValid() {
		BeCPGLicense license = getLicense();
		return license.installed && !BeCPGLicenseParser.INVALID_LICENSE_FILE.equals(license.licenseName) && !namedLicenseExceeded();
	}

	private boolean namedLicenseExceeded() {
		return isQuotaExceeded(SystemGroup.LicenseReadNamed, getLicense().allowedNamedRead)
				|| isQuotaExceeded(SystemGroup.LicenseWriteNamed, getLicense().allowedNamedWrite);
	}

	private boolean isQuotaExceeded(SystemGroup group, long quota) {
		return (quota >= 0) && (countLicensedMembers(group) > quota);
	}

	/**
	 * Returns the number of named users a module is licensed for.
	 *
	 * @param moduleGroup the group of the module: {@link SystemGroup#OlapUser}, {@link SystemGroup#AiUser} or
	 *        {@link SystemGroup#RegulatoryUser}
	 * @return the quota of the module, 0 when the module is disabled, negative when it is unlimited
	 */
	public long getAllowedModuleNamed(SystemGroup moduleGroup) {
		return switch (moduleGroup) {
		case OlapUser -> getLicense().allowedOlapNamed;
		case AiUser -> getLicense().allowedAiNamed;
		case RegulatoryUser -> getLicense().allowedRegulatoryNamed;
		default -> throw new IllegalArgumentException("Not a module group: " + moduleGroup);
		};
	}

	/**
	 * Tells whether the license enables a module. An instance whose license checks are switched off
	 * ({@code beCPG.licence.showWarning=false}) opens every module, as it opens the write license.
	 *
	 * @param moduleGroup the group of the module
	 * @return true when the quota of the module is positive or unlimited, or when the license checks are off
	 */
	public boolean isModuleLicensed(SystemGroup moduleGroup) {
		return !showLicenseWarning || (getAllowedModuleNamed(moduleGroup) != 0);
	}

	/**
	 * Tells whether a member of the group of a module may use that module. The license decides, except for the
	 * special license users (administrators, beCPG support accounts): they consume no license, so no quota closes
	 * a module to them.
	 *
	 * @param moduleGroup the group of the module
	 * @param userName the member of the group
	 * @return true when the module is licensed or the user is a special license user
	 */
	public boolean isModuleOpenTo(SystemGroup moduleGroup, String userName) {
		return isSpecialLicenseUser(userName) || isModuleLicensed(moduleGroup);
	}

	/**
	 * Tells whether the group of a module holds more members than the license allows. Exceeding the quota blocks
	 * nobody: it is reported to the administrators.
	 *
	 * @param moduleGroup the group of the module
	 * @return true when the module has a positive quota and more members, special license users excluded
	 */
	public boolean isModuleQuotaExceeded(SystemGroup moduleGroup) {
		long quota = getAllowedModuleNamed(moduleGroup);
		return (quota > 0) && isQuotaExceeded(moduleGroup, quota);
	}

	/**
	 * Counts the members of a license group, sub-groups included, that consume a license.
	 *
	 * @param licenseGroup the license group to count
	 * @return the number of members, special license users excluded
	 */
	public long countLicensedMembers(SystemGroup licenseGroup) {
		Set<String> members = AuthorityHelper.extractPeople(PermissionService.GROUP_PREFIX + licenseGroup);
		members.removeIf(this::isSpecialLicenseUser);
		return members.size();
	}

	/**
	 * Counts the given users by the single license each of them consumes.
	 *
	 * @param userNames the users to count, typically the connected ones
	 * @return the number of users per license, licenses without any user omitted
	 */
	public Map<UserLicense, Long> countUsersByLicense(Collection<String> userNames) {
		Map<UserLicense, Long> counts = new EnumMap<>(UserLicense.class);
		for (String userName : userNames) {
			counts.merge(getUserLicense(userName), 1L, Long::sum);
		}
		return counts;
	}

	/**
	 * <p>isValid.</p>
	 *
	 * @param licenseKey a {@link java.lang.String} object.
	 * @param license a {@link fr.becpg.repo.license.BeCPGLicense} object.
	 * @return a boolean.
	 */
	public static boolean isValid(String licenseKey, BeCPGLicense license) {
		return BeCPGLicenseParser.isValidKey(licenseKey, license);
	}

	/**
	 * <p>computeLicenseKey.</p>
	 *
	 * @param license a {@link fr.becpg.repo.license.BeCPGLicense} object.
	 * @return a {@link java.lang.String} object.
	 */
	public static String computeLicenseKey(BeCPGLicense license) {
		return BeCPGLicenseParser.computeLicenseKey(license);
	}

	/**
	 * <p>getLicenseFile.</p>
	 *
	 * @return a {@link org.json.JSONObject} object
	 */
	private JSONObject getLicenseFile() {
		try {

			NodeRef licenseProfilesFolderNodeRef = repoService
					.getFolderByPath(RepoConsts.PATH_SYSTEM + RepoConsts.PATH_SEPARATOR + RepoConsts.PATH_LICENSE);
			if (licenseProfilesFolderNodeRef != null) {
				NodeRef licenseFileNodeRef = nodeService.getChildByName(licenseProfilesFolderNodeRef, ContentModel.ASSOC_CONTAINS, "license.json");

				if (licenseFileNodeRef != null) {

					ContentReader reader = contentService.getReader(licenseFileNodeRef, ContentModel.PROP_CONTENT);
					if(reader!=null) {
						String content = reader.getContentString();
						return new JSONObject(content);
					} else {
						logger.info("Empty license file installed");
					}
				} else {
					logger.info("No beCPG license file installed");
				}
			} else {
				logger.warn("No beCPG license folder, run init-repo");
			}

		} catch (JSONException e) {
			logger.error("Unable to serialize JSON", e);
		}

		return null;

	}
	
	private final Map<UserLicense, Set<String>> concurrentUsersAllowedMap = new ConcurrentHashMap<>();
	
	/**
	 * Tells whether the current user may connect, consuming a floating token when their license is a concurrent one.
	 * A user that also holds a named license never consumes a floating token.
	 *
	 * @return false when all the floating tokens of the user's license are taken
	 */
	public boolean isConcurrentUserAllowed() {
		String currentUser = AuthenticationUtil.getRunAsUser();
		UserLicense userLicense = getUserLicense(currentUser);
		if (!userLicense.isConcurrent()) {
			return true;
		}
		return acquireConcurrentToken(currentUser, userLicense);
	}

	private boolean acquireConcurrentToken(String userName, UserLicense userLicense) {
		Set<String> tokenHolders = concurrentUsersAllowedMap.computeIfAbsent(userLicense, k -> ConcurrentHashMap.newKeySet());
		if (tokenHolders.contains(userName)) {
			return true;
		}
		Set<String> connectedUsers = authenticationService.getUsersWithTickets(true);
		synchronized (tokenHolders) {
			tokenHolders.removeIf(u -> !connectedUsers.contains(u));
			if (tokenHolders.size() >= getAllowedConcurrent(userLicense)) {
				return false;
			}
			tokenHolders.add(userName);
			return true;
		}
	}

	private long getAllowedConcurrent(UserLicense userLicense) {
		return switch (userLicense) {
		case READ_CONCURRENT -> getAllowedConcurrentRead();
		case WRITE_CONCURRENT -> getAllowedConcurrentWrite();
		case SUPPLIER_CONCURRENT -> getAllowedConcurrentSupplier();
		default -> throw new IllegalArgumentException("Not a concurrent license: " + userLicense);
		};
	}

	/**
	 * <p>isSpecialLicenceUser.</p>
	 *
	 * @return a boolean
	 */
	public boolean isSpecialLicenceUser() {
		String runAsUser = AuthenticationUtil.getRunAsUser();
		return isSpecialLicenseUser(runAsUser);
	}

	/**
	 * <p>isSpecialLicenseUser.</p>
	 *
	 * @param runAsUser a {@link java.lang.String} object
	 * @return a boolean
	 */
	public boolean isSpecialLicenseUser(String runAsUser) {
		if(authenticationService.getDefaultAdministratorUserNames().contains(runAsUser)) {
			return true;
		}
		if (runAsUser.equals("admin") || runAsUser.endsWith("@becpg.fr")
				|| runAsUser.startsWith("admin@") ) {
			return true;
		}
		
		return false;
	}

	/**
	 * <p>getUserLicenseGroup.</p>
	 *
	 * @param username a {@link java.lang.String} object
	 * @return a {@link java.lang.String} containing the license group key identifier
	 */
	public String getUserLicenseGroup(String username) {
		return getUserLicense(username).getKey();
	}

	/**
	 * Returns the single license a user consumes, the named licenses taking priority over the concurrent ones.
	 *
	 * @param username the user name, may be null
	 * @return the license of the user, {@link UserLicense#SPECIAL_USER} for admins and beCPG accounts
	 */
	public UserLicense getUserLicense(String username) {
		if (username == null) {
			return UserLicense.NO_LICENSE;
		}
		if (isSpecialLicenseUser(username)) {
			return UserLicense.SPECIAL_USER;
		}
		return UserLicense.resolve(authorityService.getAuthoritiesForUser(username));
	}
	
	/**
	 * <p>hasWriteLicense.</p>
	 *
	 * @return a boolean
	 */
	public boolean hasWriteLicense() {
		String runAsUser = AuthenticationUtil.getRunAsUser();
		return beCPGCacheService.getFromCache(BeCPGLicenseManager.class.getName() + ".writeLicenses", runAsUser, () -> {
			if (!showLicenseWarning) {
				return true;
			}
			if(isSpecialLicenceUser()) {
				return true;
			}
			if (AuthorityHelper.hasGroupAuthority(runAsUser, SystemGroup.LicenseWriteNamed.toString())) {
				return true;
			}
			if (AuthorityHelper.hasGroupAuthority(runAsUser, SystemGroup.LicenseWriteConcurrent.toString())) {
				return true;
			}
			if (AuthorityHelper.hasGroupAuthority(runAsUser, SystemGroup.LicenseSupplierConcurrent.toString())) {
				return true;
			}
			return false;
		});
	}

}
