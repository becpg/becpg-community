package fr.becpg.repo.license;

import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.service.cmr.security.AuthorityService;
import org.alfresco.service.cmr.security.PermissionService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.becpg.model.SystemGroup;

/**
 * Decides, on the server side, whether a user may call a licensed module (OLAP, AI, regulatory). Same rule as the
 * interface: the user is a member of the group of the module, and the license opens the module to that user. A
 * special license user gets no other privilege than a module open at quota 0: outside the group, access is denied.
 *
 * <p>Stateless and thread-safe.</p>
 */
@Service("moduleAccessGuard")
public class ModuleAccessGuard {

	private static final Log logger = LogFactory.getLog(ModuleAccessGuard.class);

	private final BeCPGLicenseManager licenseManager;

	private final AuthorityService authorityService;

	/**
	 * @param licenseManager the license of the instance
	 * @param authorityService the groups of the users
	 */
	public ModuleAccessGuard(BeCPGLicenseManager licenseManager, @Qualifier("authorityService") AuthorityService authorityService) {
		this.licenseManager = licenseManager;
		this.authorityService = authorityService;
	}

	/**
	 * Tells whether a user may call a module.
	 *
	 * @param moduleGroup the group of the module
	 * @param userName the user calling the module, null when the call is not authenticated
	 * @return true when the user is a member of the group and the license opens the module to that user
	 */
	public boolean isGranted(SystemGroup moduleGroup, String userName) {
		if (userName == null) {
			if (logger.isDebugEnabled()) {
				logger.debug("Module " + moduleGroup + " denied: the call is not authenticated");
			}
			return false;
		}
		boolean isMember = authorityService.getAuthoritiesForUser(userName).contains(PermissionService.GROUP_PREFIX + moduleGroup);
		boolean isGranted = isMember && licenseManager.isModuleOpenTo(moduleGroup, userName);
		if (logger.isDebugEnabled()) {
			logger.debug("Module " + moduleGroup + (isGranted ? " granted to " : " denied to ") + userName + ": "
					+ describeDecision(isMember, isGranted));
		}
		return isGranted;
	}

	private static String describeDecision(boolean isMember, boolean isGranted) {
		if (!isMember) {
			return "not a member of the group of the module";
		}
		return isGranted ? "member of the group, and the license opens the module to that user"
				: "member of the group, but the license does not open the module to that user";
	}

	/**
	 * Tells whether the authenticated user of the current request may call a module.
	 *
	 * @param moduleGroup the group of the module
	 * @return true when the authenticated user is a member of the group and the license opens the module to that user
	 */
	public boolean isGrantedToCurrentUser(SystemGroup moduleGroup) {
		return isGranted(moduleGroup, AuthenticationUtil.getFullyAuthenticatedUser());
	}
}
