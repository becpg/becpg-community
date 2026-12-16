package fr.becpg.repo.supplier.impl;

import java.io.Serializable;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.model.Repository;
import org.alfresco.repo.forum.CommentService;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.repo.security.permissions.AccessDeniedException;
import org.alfresco.service.cmr.repository.AssociationRef;
import org.alfresco.service.cmr.repository.ChildAssociationRef;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.AuthorityService;
import org.alfresco.service.cmr.security.AuthorityType;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.cmr.security.PersonService;
import org.alfresco.service.cmr.site.SiteInfo;
import org.alfresco.service.cmr.site.SiteService;
import org.alfresco.service.cmr.version.VersionType;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.alfresco.util.transaction.TransactionSupportUtil;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.extensions.surf.util.I18NUtil;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMGroup;
import fr.becpg.model.PLMModel;
import fr.becpg.model.ProjectModel;
import fr.becpg.model.SystemGroup;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.authentication.BeCPGUserAccount;
import fr.becpg.repo.authentication.BeCPGUserAccountService;
import fr.becpg.repo.authentication.SecurePasswordGenerator;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.entity.EntityService;
import fr.becpg.repo.entity.version.EntityVersionService;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.AuthorityHelper;
import fr.becpg.repo.helper.PropertiesHelper;
import fr.becpg.repo.helper.RepoService;
import fr.becpg.repo.helper.TranslateHelper;
import fr.becpg.repo.jscript.SupplierPortalHelper;
import fr.becpg.repo.project.data.ProjectData;
import fr.becpg.repo.project.data.ProjectState;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.supplier.SupplierPortalPolicy;
import fr.becpg.repo.supplier.SupplierPortalService;
import fr.becpg.repo.system.SystemConfigurationService;

/**
 * <p>SupplierPortalServiceImpl class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
@Service("supplierPortalService")
public class SupplierPortalServiceImpl implements SupplierPortalService {

	/** Constant <code>SUPPLIER_GROUP_PREFIX="EXTERNAL_SUPPLIER_"</code> */
	private static final String SUPPLIER_GROUP_PREFIX = "EXTERNAL_SUPPLIER_";

	/** Constant <code>EXTERNAL_USER_GROUP="GROUP_ExternalUser"</code> */
	private static final String EXTERNAL_USER_GROUP = PermissionService.GROUP_PREFIX + SystemGroup.ExternalUser;

	/** License groups an internal account belongs to: such accounts must never become external users. */
	private static final List<SystemGroup> INTERNAL_LICENSE_GROUPS = List.of(SystemGroup.LicenseReadNamed, SystemGroup.LicenseWriteNamed,
			SystemGroup.LicenseReadConcurrent, SystemGroup.LicenseWriteConcurrent);

	/** Permissions that let a group read a project template. */
	private static final Set<String> SUPPLIER_READ_PERMISSIONS = Set.of(PermissionService.READ, PermissionService.CONSUMER,
			PermissionService.CONTRIBUTOR, PermissionService.EDITOR, PermissionService.COORDINATOR, "Collaborator");

	/** Project states that mean someone is still working on the entity. */
	private static final Set<String> OPEN_PROJECT_STATES = Set.of(ProjectState.Planned.toString(), ProjectState.InProgress.toString(),
			ProjectState.OnHold.toString());

	/** Constant <code>logger</code> */
	private static Log logger = LogFactory.getLog(SupplierPortalServiceImpl.class);

	@Autowired
	private AssociationService associationService;

	@Autowired
	private Repository repository;

	@Autowired
	private NodeService nodeService;

	@Autowired
	private PermissionService permissionService;

	@Autowired
	private RepoService repoService;

	@Autowired
	private SiteService siteService;

	@Autowired
	private EntityDictionaryService entityDictionaryService;

	@Autowired
	private NamespaceService namespaceService;

	@Autowired
	private EntityVersionService entityVersionService;

	@Autowired
	private AlfrescoRepository<ProjectData> alfrescoRepository;

	@Autowired
	private BeCPGUserAccountService beCPGUserAccountService;

	@Autowired
	private AuthorityService authorityService;

	@Autowired
	private EntityService entityService;

	@Autowired
	private PersonService personService;

	@Autowired
	private SystemConfigurationService systemConfigurationService;

	@Autowired
	private CommentService commentService;

	/**
	 * <p>projectNameTpl.</p>
	 *
	 * @return a {@link java.lang.String} object
	 */
	private String projectNameTpl() {
		return systemConfigurationService.confValue("beCPG.sendToSupplier.projectName.format");
	}

	/**
	 * <p>entityNameTpl.</p>
	 *
	 * @return a {@link java.lang.String} object
	 */
	private String entityNameTpl() {
		return systemConfigurationService.confValue("beCPG.sendToSupplier.entityName.format");
	}

	/**
	 * Refuses a second supplier project while one is still open on the entity.
	 * A supplier project points at a branch, never at the original, so the
	 * branches of the entity are checked as well as the entity itself.
	 */
	private void checkNoOpenProject(NodeRef entityNodeRef) {
		String openProject = findOpenSupplierProject(entityNodeRef);
		if (openProject != null) {
			throw new IllegalStateException(I18NUtil.getMessage("message.supplier-project.already-open", openProject));
		}
	}

	/** {@inheritDoc} */
	@Override
	public String findOpenSupplierProject(NodeRef entityNodeRef) {
		NodeRef originNodeRef = entityNodeRef;
		NodeRef branchFrom = associationService.getTargetAssoc(entityNodeRef, BeCPGModel.ASSOC_BRANCH_FROM_ENTITY);
		if (branchFrom != null) {
			originNodeRef = branchFrom;
		}
		List<NodeRef> candidates = new ArrayList<>();
		candidates.add(originNodeRef);
		candidates.addAll(associationService.getSourcesAssocs(originNodeRef, BeCPGModel.ASSOC_BRANCH_FROM_ENTITY));

		for (NodeRef candidate : candidates) {
			for (NodeRef projectNodeRef : associationService.getSourcesAssocs(candidate, ProjectModel.ASSOC_PROJECT_ENTITY)) {
				if (isOpen(projectNodeRef) && isSupplierProject(projectNodeRef)) {
					return (String) nodeService.getProperty(projectNodeRef, ContentModel.PROP_NAME);
				}
			}
		}
		return null;
	}

	private boolean isOpen(NodeRef projectNodeRef) {
		return OPEN_PROJECT_STATES.contains((String) nodeService.getProperty(projectNodeRef, ProjectModel.PROP_PROJECT_STATE));
	}

	/**
	 * Any project may work on the entity, starting with the one whose deliverable
	 * creates the supplier project: only a project carrying supplier accounts
	 * was sent to a supplier.
	 */
	private boolean isSupplierProject(NodeRef projectNodeRef) {
		return !associationService.getTargetAssocs(projectNodeRef, PLMModel.ASSOC_SUPPLIER_ACCOUNTS).isEmpty();
	}

	/** {@inheritDoc} */
	@Override
	public NodeRef requestSupplierUpdate(NodeRef entityNodeRef, NodeRef templateNodeRef, String reason) {
		if ((reason == null) || reason.isBlank()) {
			throw new IllegalArgumentException(I18NUtil.getMessage("message.supplier-update.reason-missing"));
		}
		if (nodeService.hasAspect(entityNodeRef, BeCPGModel.ASPECT_ENTITY_BRANCH)) {
			throw new IllegalArgumentException(I18NUtil.getMessage("message.supplier-update.working-copy"));
		}
		String user = AuthenticationUtil.getFullyAuthenticatedUser();

		return AuthenticationUtil.runAsSystem(() -> {
			NodeRef supplierNodeRef = checkSupplierNodeRef(entityNodeRef, false);
			List<NodeRef> accounts = associationService.getTargetAssocs(supplierNodeRef, PLMModel.ASSOC_SUPPLIER_ACCOUNTS);
			NodeRef caller = personService.getPersonOrNull(user);
			if ((caller == null) || !accounts.contains(caller)) {
				throw new AccessDeniedException(I18NUtil.getMessage("message.supplier-update.not-account"));
			}
			if ((templateNodeRef == null) || !findSupplierProjectTemplates().contains(templateNodeRef)) {
				throw new AccessDeniedException(I18NUtil.getMessage("message.supplier-update.template-not-open"));
			}

			NodeRef projectNodeRef = createSupplierProject(entityNodeRef, templateNodeRef, accounts);
			String text = I18NUtil.getMessage("message.supplier-update.comment", user, reason.strip());
			nodeService.setProperty(projectNodeRef, ContentModel.PROP_DESCRIPTION, text);
			commentService.createComment(projectNodeRef, "", text, false);
			return projectNodeRef;
		});
	}

	/** {@inheritDoc} */
	@Override
	public List<NodeRef> findSupplierProjectTemplates() {
		return AuthenticationUtil.runAsSystem(() -> BeCPGQueryBuilder.createQuery().ofType(ProjectModel.TYPE_PROJECT)
				.withAspect(BeCPGModel.ASPECT_ENTITY_TPL).withAspect(PLMModel.ASPECT_SUPPLIERS).inDB().list().stream()
				.filter(this::isEnabledTemplate).filter(this::isOpenToSuppliers).toList());
	}

	private boolean isEnabledTemplate(NodeRef templateNodeRef) {
		return !Boolean.FALSE.equals(nodeService.getProperty(templateNodeRef, BeCPGModel.PROP_ENTITY_TPL_ENABLED));
	}

	/** {@code GROUP_ExternalUser} may read it — set, or inherited from the folder. */
	private boolean isOpenToSuppliers(NodeRef templateNodeRef) {
		return permissionService.getAllSetPermissions(templateNodeRef).stream()
				.anyMatch(permission -> EXTERNAL_USER_GROUP.equals(permission.getAuthority()) && permission.getAccessStatus() == AccessStatus.ALLOWED
						&& SUPPLIER_READ_PERMISSIONS.contains(permission.getPermission()));
	}

	/** {@inheritDoc} */
	@Override
	public String getProjectNameTpl() {
		return projectNameTpl();
	}

	/** {@inheritDoc} */
	@Override
	public String getEntityNameTpl() {
		return entityNameTpl();
	}

	/** {@inheritDoc} */
	@Override
	public NodeRef createSupplierProject(NodeRef entityNodeRef, NodeRef projectTemplateNodeRef, List<NodeRef> supplierAccountNodeRefs) {

		Date currentDate = Calendar.getInstance().getTime();

		boolean checkAccounts = (supplierAccountNodeRefs == null) || supplierAccountNodeRefs.isEmpty();

		NodeRef supplierNodeRef = checkSupplierNodeRef(entityNodeRef, checkAccounts);

		checkNoOpenProject(entityNodeRef);

		if (checkAccounts) {
			supplierAccountNodeRefs = associationService.getTargetAssocs(supplierNodeRef, PLMModel.ASSOC_SUPPLIER_ACCOUNTS);
		}

		NodeRef destNodeRef = associationService.getTargetAssoc(projectTemplateNodeRef, BeCPGModel.PROP_ENTITY_TPL_DEFAULT_DEST);
		if (destNodeRef == null) {
			throw new IllegalStateException(I18NUtil.getMessage("message.project-template.destination.missed"));
		}

		String projectName = repoService.getAvailableName(destNodeRef, createName(entityNodeRef, supplierNodeRef, projectNameTpl(), currentDate),
				false);

		ProjectData projectData = new ProjectData();
		projectData.setName(projectName);
		projectData.setParentNodeRef(destNodeRef);
		projectData.setState(ProjectState.InProgress.toString());

		if (entityDictionaryService.isSubClass(nodeService.getType(entityNodeRef), BeCPGModel.TYPE_ENTITY_V2)) {

			NodeRef branchNodeRef = null;

			if (entityNodeRef != supplierNodeRef) {

				NodeRef supplierDestFolder = getOrCreateSupplierDestFolder(supplierNodeRef, supplierAccountNodeRefs);

				String branchName = repoService.getAvailableName(supplierDestFolder,
						createName(entityNodeRef, supplierNodeRef, entityNameTpl(), currentDate), false);

				if (nodeService.hasAspect(entityNodeRef, BeCPGModel.ASPECT_ENTITY_BRANCH)) {
					branchNodeRef = entityNodeRef;

					List<AssociationRef> assocs = nodeService.getTargetAssocs(entityNodeRef, BeCPGModel.ASSOC_BRANCH_FROM_ENTITY);

					if (!assocs.isEmpty()) {
						entityNodeRef = assocs.get(0).getTargetRef();
					}
				} else {
					branchNodeRef = entityVersionService.createBranch(entityNodeRef, supplierDestFolder);
				}

				associationService.update(branchNodeRef, BeCPGModel.ASSOC_AUTO_MERGE_TO, entityNodeRef);
				nodeService.setProperty(branchNodeRef, BeCPGModel.PROP_AUTO_MERGE_VERSIONTYPE, VersionType.MAJOR.toString());
				nodeService.setProperty(branchNodeRef, BeCPGModel.PROP_AUTO_MERGE_COMMENTS, projectName);
				nodeService.setProperty(branchNodeRef, ContentModel.PROP_NAME, branchName);

			} else {
				branchNodeRef = supplierNodeRef;
			}

			NodeRef supplierDocumentsFolder = getOrCreateSupplierDocumentsFolder(branchNodeRef);
			
			for (ChildAssociationRef childAssoc : nodeService.getChildAssocs(supplierDocumentsFolder)) {
				NodeRef childNodeRef = childAssoc.getChildRef();
				nodeService.setProperty(childNodeRef, ContentModel.PROP_OWNER, AuthenticationUtil.SYSTEM_USER_NAME);
			}
			
			projectData.setEntities(Arrays.asList(branchNodeRef));

		}

		projectData.setProjectTpl(projectTemplateNodeRef);

		if (logger.isDebugEnabled()) {
			logger.debug("Creating supplier portal project : " + projectData.getName());
		}

		NodeRef projectNodeRef = alfrescoRepository.save(projectData).getNodeRef();

		associationService.update(projectNodeRef, PLMModel.ASSOC_SUPPLIERS, Collections.singletonList(supplierNodeRef));
		associationService.update(projectNodeRef, PLMModel.ASSOC_SUPPLIER_ACCOUNTS, supplierAccountNodeRefs);

		return projectNodeRef;

	}

	/** {@inheritDoc} */
	@Override
	public NodeRef getOrCreateSupplierDocumentsFolder(NodeRef entityNodeRef) {
		return getOrCreateDocumentFolder(entityNodeRef, RepoConsts.PATH_SUPPLIER_DOCUMENTS);

	}

	/**
	 * <p>getOrCreateDocumentFolder.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param path a {@link java.lang.String} object
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	private NodeRef getOrCreateDocumentFolder(NodeRef entityNodeRef, String path) {
		Map<QName, Serializable> properties = new HashMap<>();
		properties.put(ContentModel.PROP_NAME, TranslateHelper.getTranslatedPath(path));
		NodeRef documentsFolderNodeRef = nodeService.getChildByName(entityNodeRef, ContentModel.ASSOC_CONTAINS,
				(String) properties.get(ContentModel.PROP_NAME));
		if (documentsFolderNodeRef == null) {
			documentsFolderNodeRef = nodeService.createNode(entityNodeRef, ContentModel.ASSOC_CONTAINS,
					QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, QName.createValidLocalName(path)), ContentModel.TYPE_FOLDER, properties)
					.getChildRef();
		}
		return documentsFolderNodeRef;

	}

	/** {@inheritDoc} */
	@Override
	public String createName(NodeRef entityNodeRef, NodeRef supplierNodeRef, String nameFormat, Date currentDate) {

		Matcher patternMatcher = Pattern.compile("\\{([^}]+)\\}").matcher(nameFormat);
		StringBuffer sb = new StringBuffer();
		while (patternMatcher.find()) {

			String propQname = patternMatcher.group(1);
			String replacement = "";
			if (propQname.contains("|")) {
				for (String propQnameAlt : propQname.split("\\|")) {
					replacement = extractPropText(propQnameAlt, entityNodeRef, supplierNodeRef, currentDate);
					if ((replacement != null) && !replacement.isEmpty()) {
						break;
					}
				}

			} else {
				replacement = extractPropText(propQname, entityNodeRef, supplierNodeRef, currentDate);
			}

			patternMatcher.appendReplacement(sb, replacement != null ? replacement.replace("$", "") : "");

		}
		patternMatcher.appendTail(sb);

		return sb.toString().replace("-  -", "-").replace("- -", "-").trim().replaceAll("\\-$|\\(\\)", "").trim().replaceAll("\\-$|\\(\\)", "")
				.trim();

	}

	/**
	 * <p>extractPropText.</p>
	 *
	 * @param propQname a {@link java.lang.String} object
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param supplierNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param currentDate a {@link java.util.Date} object
	 * @return a {@link java.lang.String} object
	 */
	private String extractPropText(String propQname, NodeRef entityNodeRef, NodeRef supplierNodeRef, Date currentDate) {
		if (propQname != null) {
			if ((propQname.indexOf("supplier_") == 0) && (supplierNodeRef != null) && !supplierNodeRef.equals(entityNodeRef)) {

				QName prop = QName.createQName(propQname.replace("supplier_", ""), namespaceService);

				String entityProp = (String) nodeService.getProperty(entityNodeRef, prop);
				String supplierProp = (String) nodeService.getProperty(supplierNodeRef, prop);

				// case of supplier name already contained in entity name
				if ((entityProp != null) && (supplierProp != null) && entityProp.toLowerCase().contains(supplierProp.toLowerCase())) {
					return null;
				}

				return supplierProp;
			} else if (propQname.indexOf("entity_") == 0) {
				return (String) nodeService.getProperty(entityNodeRef, QName.createQName(propQname.replace("entity_", ""), namespaceService));
			} else if (propQname.indexOf("date_") == 0) {
				SimpleDateFormat dateFormat = new SimpleDateFormat(propQname.replace("date_", ""));
				return dateFormat.format(currentDate);
			}

		}
		return "";
	}

	/** {@inheritDoc} */
	@Override
	public NodeRef getSupplierNodeRef(NodeRef entityNodeRef) {
		NodeRef supplierNodeRef = null;
		if (PLMModel.TYPE_SUPPLIER.equals(nodeService.getType(entityNodeRef))) {
			if (nodeService.hasAspect(entityNodeRef, BeCPGModel.ASPECT_SUB_ENTITY)) {
				supplierNodeRef = associationService.getTargetAssoc(entityNodeRef, BeCPGModel.ASSOC_PARENT_ENTITY);
			}

			if (supplierNodeRef == null) {
				supplierNodeRef = entityNodeRef;
			}

		} else {
			supplierNodeRef = associationService.getTargetAssoc(entityNodeRef, PLMModel.ASSOC_SUPPLIERS);
		}
		return supplierNodeRef;
	}

	/**
	 * <p>checkSupplierNodeRef.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param checkAccounts a boolean
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	private NodeRef checkSupplierNodeRef(NodeRef entityNodeRef, boolean checkAccounts) {
		NodeRef supplierNodeRef = null;

		if (entityNodeRef != null) {
			supplierNodeRef = getSupplierNodeRef(entityNodeRef);

			if (supplierNodeRef != null) {
				if (checkAccounts) {
					List<NodeRef> accountNodeRefs = associationService.getTargetAssocs(supplierNodeRef, PLMModel.ASSOC_SUPPLIER_ACCOUNTS);
					if ((accountNodeRefs == null) || accountNodeRefs.isEmpty()) {
						throw new IllegalStateException(I18NUtil.getMessage("message.supplier-account.missed"));
					}
				}

			} else {
				throw new IllegalStateException(I18NUtil.getMessage("message.supplier.missed"));
			}
		}

		return supplierNodeRef;
	}

	/** {@inheritDoc} */
	@Override
	public String getOrCreateSupplierGroup(NodeRef supplierNodeRef, List<NodeRef> resources) {
		if (supplierNodeRef == null) {
			return null;
		}

		String code = (String) nodeService.getProperty(supplierNodeRef, BeCPGModel.PROP_CODE);
		if ((code == null) || code.isBlank()) {
			return null;
		}

		String groupName = SUPPLIER_GROUP_PREFIX + code;
		createSupplierGroupIfMissing(groupName);

		for (NodeRef resourceRef : resources) {
			String userName = (String) nodeService.getProperty(resourceRef, ContentModel.PROP_USERNAME);
			if ((userName != null) && !isInternalOrAdmin(userName)) {
				addToGroupIfMissing(groupName, userName);
				ensureExternalUserGroup(userName);
			} else if (logger.isDebugEnabled()) {
				logger.debug("Skip non supplier account '" + userName + "' for supplier group " + groupName);
			}
		}

		return groupName;
	}

	/** {@inheritDoc} */
	@Override
	public List<NodeRef> selectSupplierAccounts(List<NodeRef> candidates) {
		Set<NodeRef> supplierAccounts = new LinkedHashSet<>();
		for (NodeRef candidate : candidates) {
			if (isSupplierAccount(candidate)) {
				supplierAccounts.add(candidate);
			}
		}
		return new ArrayList<>(supplierAccounts);
	}

	/**
	 * <p>isSupplierAccount.</p>
	 *
	 * @param personNodeRef the person to check
	 * @return true when the person is an account that neither holds an internal license nor administers the instance
	 */
	private boolean isSupplierAccount(NodeRef personNodeRef) {
		String userName = (String) nodeService.getProperty(personNodeRef, ContentModel.PROP_USERNAME);
		return (userName != null) && !isInternalOrAdmin(userName);
	}

	/**
	 * <p>isInternalOrAdmin.</p>
	 *
	 * @param userName the account to check
	 * @return true when the account administers the instance or holds an internal license
	 */
	private boolean isInternalOrAdmin(String userName) {
		return authorityService.isAdminAuthority(userName) || isInternalAccount(authorityService.getAuthoritiesForUser(userName));
	}

	/**
	 * <p>createSupplierGroupIfMissing.</p>
	 *
	 * @param groupName the short name of the supplier group
	 */
	private void createSupplierGroupIfMissing(String groupName) {
		if (authorityService.authorityExists(PermissionService.GROUP_PREFIX + groupName)) {
			return;
		}

		Set<String> zones = new HashSet<>();
		zones.add(AuthorityService.ZONE_APP_DEFAULT);
		zones.add(AuthorityService.ZONE_AUTH_ALFRESCO);
		logger.debug("create group: " + groupName);
		authorityService.createAuthority(AuthorityType.GROUP, groupName, groupName, zones);
	}

	/**
	 * <p>addToGroupIfMissing.</p>
	 *
	 * @param groupName the short name of the group to join
	 * @param userName  the account to add
	 */
	private void addToGroupIfMissing(String groupName, String userName) {
		if (!authorityService.getAuthoritiesForUser(userName).contains(PermissionService.GROUP_PREFIX + groupName)) {
			authorityService.addAuthority(PermissionService.GROUP_PREFIX + groupName, userName);
		}
	}

	/**
	 * Guarantees that a supplier account also belongs to <code>GROUP_ExternalUser</code>.
	 *
	 * <p>
	 * The whole external user experience in Share (restricted header, external.css, forbidden pages)
	 * is driven by that single membership, and it is only granted when the account is created through
	 * {@link #createExternalUser(String, String, String, boolean, java.util.Map)}. An account that
	 * already existed when it was declared as a supplier contact would otherwise keep the full
	 * internal interface.
	 * </p>
	 *
	 * <p>
	 * Internal accounts assigned to a supplier task are deliberately left untouched: joining
	 * <code>GROUP_ExternalUser</code> would also make them consume a supplier license and strip their
	 * own interface.
	 * </p>
	 *
	 * @param userName the account to check
	 */
	private void ensureExternalUserGroup(String userName) {
		Set<String> authorities = authorityService.getAuthoritiesForUser(userName);
		if (authorities.contains(EXTERNAL_USER_GROUP) || isInternalAccount(authorities)) {
			return;
		}

		logger.info("Add supplier account '" + userName + "' to " + EXTERNAL_USER_GROUP);
		authorityService.addAuthority(EXTERNAL_USER_GROUP, userName);
	}

	/**
	 * <p>isInternalAccount.</p>
	 *
	 * @param authorities the authorities of the account
	 * @return true when the account holds an internal license, hence is not an external supplier
	 */
	private boolean isInternalAccount(Set<String> authorities) {
		for (SystemGroup licenseGroup : INTERNAL_LICENSE_GROUPS) {
			if (authorities.contains(PermissionService.GROUP_PREFIX + licenseGroup.toString())) {
				return true;
			}
		}
		return false;
	}

	/** {@inheritDoc} */
	@Override
	public boolean isCurrentUserInSupplierGroup(NodeRef supplierNodeRef) {
		if (supplierNodeRef != null) {
			String code = (String) nodeService.getProperty(supplierNodeRef, BeCPGModel.PROP_CODE);

			if ((code != null) && !code.isBlank()) {
				String groupName = SUPPLIER_GROUP_PREFIX + code;

				for (String currAuth : authorityService.getAuthorities()) {
					if ((PermissionService.GROUP_PREFIX + groupName).equals(currAuth)) {
						return true;
					}
				}
			}

			NodeRef userNodeRef = personService.getPerson(AuthenticationUtil.getFullyAuthenticatedUser());

			List<NodeRef> sourceAssocs = associationService.getSourcesAssocs(userNodeRef, PLMModel.ASSOC_SUPPLIER_ACCOUNTS);
			for (NodeRef sourceAssoc : sourceAssocs) {
				if (sourceAssoc.equals(supplierNodeRef)
						|| (entityService.getEntityNodeRef(sourceAssoc, nodeService.getType(sourceAssoc)).equals(supplierNodeRef))) {
					return true;
				}
			}

		}
		return false;
	}

	/** {@inheritDoc} */
	@Override
	public NodeRef getOrCreateSupplierDestFolder(NodeRef supplierNodeRef, List<NodeRef> resources) {

		if (supplierNodeRef != null) {

			NodeRef documentsFolderNodeRef = getOrCreateDocumentFolder(supplierNodeRef, RepoConsts.PATH_SUPPLIER_ENTITIES);

			SiteInfo siteInfo = siteService.getSite(SupplierPortalHelper.SUPPLIER_SITE_ID);

			if (siteInfo != null) {

				NodeRef documentLibraryNodeRef = siteService.getContainer(SupplierPortalHelper.SUPPLIER_SITE_ID, SiteService.DOCUMENT_LIBRARY);
				if (documentLibraryNodeRef != null) {
					Locale currentLocal = I18NUtil.getLocale();
					Locale currentContentLocal = I18NUtil.getContentLocale();

					try {
						I18NUtil.setLocale(Locale.getDefault());
						I18NUtil.setContentLocale(null);

						migrateOldSupplierDestFolder(supplierNodeRef, documentLibraryNodeRef, documentsFolderNodeRef);

						if (!siteInfo.equals(siteService.getSite(supplierNodeRef))) {
							repoService.moveNode(supplierNodeRef, documentLibraryNodeRef);
						}

						String supplierPermission = systemConfigurationService.confValue("beCPG.security.supplierPermission");

						for (NodeRef resourceRef : resources) {
							permissionService.setPermission(supplierNodeRef,
									(String) nodeService.getProperty(resourceRef, ContentModel.PROP_USERNAME), supplierPermission, true);
							if (!supplierPermission.equals(PermissionService.COORDINATOR)) {
								// remove this permission for old versions
								permissionService.deletePermission(supplierNodeRef,
										(String) nodeService.getProperty(resourceRef, ContentModel.PROP_USERNAME), PermissionService.COORDINATOR);
							}
						}
					} finally {
						I18NUtil.setLocale(currentLocal);
						I18NUtil.setContentLocale(currentContentLocal);
					}

				}

			} else if (!resources.isEmpty()) {

				//For old supplier portal dest folder was the userHome this should be deprecated
				NodeRef resourceRef = resources.get(0);
				NodeRef destFolder = repository.getUserHome(resourceRef);

				repoService.moveNode(supplierNodeRef, destFolder);

				permissionService.setPermission(destFolder, PermissionService.GROUP_PREFIX + PLMGroup.ReferencingMgr.toString(),
						PermissionService.CONTRIBUTOR, true);

			}

			return documentsFolderNodeRef;

		}

		return null;
	}

	/**
	 * <p>migrateOldSupplierDestFolder.</p>
	 *
	 * @param supplierNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param documentLibraryNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param documentsFolderNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	private void migrateOldSupplierDestFolder(NodeRef supplierNodeRef, NodeRef documentLibraryNodeRef, NodeRef documentsFolderNodeRef) {

		NodeRef destFolder = nodeService.getChildByName(documentLibraryNodeRef, ContentModel.ASSOC_CONTAINS,
				PropertiesHelper.cleanFolderName(I18NUtil.getMessage("path.referencing")));

		if (destFolder != null) {

			NodeRef oldSupplierDestNodeRef = repoService.getFolderByPath(destFolder, supplierNodeRef.getId());

			if (oldSupplierDestNodeRef == null) {

				oldSupplierDestNodeRef = nodeService.getChildByName(destFolder, ContentModel.ASSOC_CONTAINS,
						PropertiesHelper.cleanFolderName((String) nodeService.getProperty(supplierNodeRef, ContentModel.PROP_NAME)));
			}

			if ((oldSupplierDestNodeRef != null) && !isChildOf(documentsFolderNodeRef, oldSupplierDestNodeRef)) {

				List<ChildAssociationRef> childAssocs = nodeService.getChildAssocs(oldSupplierDestNodeRef);

				for (ChildAssociationRef childAssoc : childAssocs) {
					NodeRef childNode = childAssoc.getChildRef();
					nodeService.moveNode(childNode, documentsFolderNodeRef, ContentModel.ASSOC_CONTAINS, childAssoc.getQName());
				}

				nodeService.deleteNode(oldSupplierDestNodeRef);
			}
		}

	}

	/**
	 * <p>isChildOf.</p>
	 *
	 * @param child a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param targetParent a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a boolean
	 */
	private boolean isChildOf(NodeRef child, NodeRef targetParent) {

		ChildAssociationRef currentParent = nodeService.getPrimaryParent(child);

		if ((currentParent == null) || (currentParent.getParentRef() == null)) {
			return false;
		}

		if (currentParent.getParentRef().equals(targetParent)) {
			return true;
		}

		return isChildOf(currentParent.getParentRef(), targetParent);

	}

	/** {@inheritDoc} */
	@Override
	public NodeRef createExternalUser(String email, String firstName, String lastName, boolean notify, Map<QName, Serializable> extraProps) {

		final boolean isAdminOrSystem = AuthenticationUtil.isRunAsUserTheSystemUser() || authorityService.hasAdminAuthority();

		boolean hasAccess = AuthenticationUtil
				.runAsSystem(() -> isAdminOrSystem || authorityService.getAuthoritiesForUser(AuthenticationUtil.getFullyAuthenticatedUser())
						.contains(PermissionService.GROUP_PREFIX + SystemGroup.ExternalUserMgr.toString()));

		if (hasAccess) {

			if ((email == null) || email.isBlank()) {
				throw new IllegalStateException(I18NUtil.getMessage("message.supplier.missing-email"));
			}

			email = email.toLowerCase();

			if ((firstName == null) || firstName.isBlank()) {
				firstName = email;
			}

			if ((lastName == null) || lastName.isBlank()) {
				lastName = email;
			}

			BeCPGUserAccount userAccount = new BeCPGUserAccount();
			userAccount.setEmail(email);
			userAccount.setUserName(email);
			userAccount.setFirstName(firstName);
			userAccount.setLastName(lastName);
			userAccount.setPassword(SecurePasswordGenerator.generatePassword());
			userAccount.setNotify(notify);
			userAccount.getAuthorities().add(SystemGroup.ExternalUser.toString());
			userAccount.setSynchronizeWithIDS(true);

			if (extraProps == null) {
				extraProps = new HashMap<>();
			}
			extraProps.put(ContentModel.PROP_EMAIL_FEED_DISABLED, true);

			userAccount.getExtraProps().putAll(extraProps);

			return beCPGUserAccountService.getOrCreateUser(userAccount, true);

		}

		throw new IllegalAccessError("You should be member of ExternalUserMgr");
	}

	/** {@inheritDoc} */
	@Override
	public List<NodeRef> extractSupplierAccountRefs(NodeRef document) {
		NodeRef entityNodeRef = entityService.getEntityNodeRef(document, nodeService.getType(document));

		if (entityNodeRef != null) {
			NodeRef supplierNodeRef = getSupplierNodeRef(entityNodeRef);

			if (supplierNodeRef != null) {
				return associationService.getTargetAssocs(supplierNodeRef, PLMModel.ASSOC_SUPPLIER_ACCOUNTS);
			}
		}

		return new ArrayList<>();
	}

	/** {@inheritDoc} */
	@Override
	public void updateSupplierAccount(NodeRef supplierNodeRef, NodeRef contactListNodeRef) {
		String supplierEmail = (String) nodeService.getProperty(contactListNodeRef, PLMModel.PROP_CONTACT_LIST_EMAIL);
		String supplierFirstName = (String) nodeService.getProperty(contactListNodeRef, PLMModel.PROP_CONTACT_LIST_FIRST_NAME);
		String supplierLastName = (String) nodeService.getProperty(contactListNodeRef, PLMModel.PROP_CONTACT_LIST_LAST_NAME);
		List<NodeRef> supplierAccounts = associationService.getTargetAssocs(supplierNodeRef, PLMModel.ASSOC_SUPPLIER_ACCOUNTS);
		List<NodeRef> contactListAccounts = associationService.getTargetAssocs(contactListNodeRef, PLMModel.ASSOC_SUPPLIER_ACCOUNTS);
		if ((supplierEmail != null) && !supplierEmail.isBlank()) {
			NodeRef oldSupplierAccount = contactListAccounts.stream()
					.filter(a -> !supplierEmail.equals(nodeService.getProperty(a, ContentModel.PROP_EMAIL))).findFirst().orElse(null);
			NodeRef supplierAccount = null;
			if (personService.personExists(supplierEmail)) {
				supplierAccount = personService.getPerson(supplierEmail);
			} else {
				supplierAccount = createExternalUser(supplierEmail, supplierFirstName, supplierLastName, true, null);
			}
			String supplierUserName = (String) nodeService.getProperty(supplierAccount, ContentModel.PROP_USERNAME);
			if (!AuthorityHelper.isAccountEnabled(supplierUserName)) {
				AuthorityHelper.enableAccount(supplierUserName);
			}
			if (oldSupplierAccount != null) {
				nodeService.setProperty(oldSupplierAccount, ProjectModel.PROP_QNAME_DELEGATION_STATE, true);
				nodeService.setProperty(oldSupplierAccount, ProjectModel.PROP_QNAME_REASSIGN_TASK, true);
				nodeService.setProperty(oldSupplierAccount, ProjectModel.PROP_QNAME_REASSIGN_RESOURCE, supplierAccount);
				supplierAccounts.remove(oldSupplierAccount);
			}
			contactListAccounts.clear();
			contactListAccounts.add(supplierAccount);
			supplierAccounts.add(supplierAccount);
		} else {
			supplierAccounts.removeAll(contactListAccounts);
			contactListAccounts.clear();
		}
		associationService.update(supplierNodeRef, PLMModel.ASSOC_SUPPLIER_ACCOUNTS, supplierAccounts);
		associationService.update(contactListNodeRef, PLMModel.ASSOC_SUPPLIER_ACCOUNTS, contactListAccounts);
	}

	/** {@inheritDoc} */
	@Override
	public void deleteExternalUser(NodeRef userNodeRef, NodeRef supplierNodeRef) {
		TransactionSupportUtil.bindResource(SupplierPortalPolicy.FORCE_REFERENCING_MANAGER, true);
		List<NodeRef> sourceAssocs = associationService.getSourcesAssocs(userNodeRef, PLMModel.ASSOC_SUPPLIER_ACCOUNTS);
		for (NodeRef sourceAssoc : sourceAssocs) {
			if (sourceAssoc.equals(supplierNodeRef)
					|| (entityService.getEntityNodeRef(sourceAssoc, nodeService.getType(sourceAssoc)).equals(supplierNodeRef))) {
				nodeService.removeAssociation(sourceAssoc, userNodeRef, PLMModel.ASSOC_SUPPLIER_ACCOUNTS);
			}
		}
		String supplierUserName = (String) nodeService.getProperty(userNodeRef, ContentModel.PROP_USERNAME);
		if (associationService.getSourcesAssocs(userNodeRef, PLMModel.ASSOC_SUPPLIER_ACCOUNTS).isEmpty()
				&& AuthorityHelper.isAccountEnabled(supplierUserName)) {
			AuthorityHelper.disableAccount(supplierUserName);
		}
	}

}
