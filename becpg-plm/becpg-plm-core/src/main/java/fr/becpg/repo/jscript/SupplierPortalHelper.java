/*******************************************************************************
 * Copyright (C) 2010-2026 beCPG.
 *
 * This file is part of beCPG
 *
 * beCPG is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * beCPG is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License along with beCPG.
 * If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.repo.jscript;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.jscript.BaseScopableProcessorExtension;
import org.alfresco.repo.jscript.ScriptNode;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.repo.workflow.activiti.ActivitiScriptNode;
import org.alfresco.service.ServiceRegistry;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import fr.becpg.api.BeCPGPublicApi;
import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.model.SystemState;
import fr.becpg.repo.activity.EntityActivityService;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.entity.EntityService;
import fr.becpg.repo.entity.version.EntityVersionService;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.RepoService;
import fr.becpg.repo.project.ProjectService;
import fr.becpg.repo.project.data.ProjectData;
import fr.becpg.repo.project.data.projectList.DeliverableListDataItem;
import fr.becpg.repo.project.data.projectList.DeliverableScriptOrder;
import fr.becpg.repo.project.data.projectList.TaskListDataItem;
import fr.becpg.repo.project.data.projectList.TaskState;
import fr.becpg.repo.project.impl.ProjectHelper;
import fr.becpg.repo.supplier.SupplierPortalService;

/**
 * Utility script methods for supplier portal
 *
 * @author matthieu
 * @version $Id: $Id
 */
@BeCPGPublicApi
public final class SupplierPortalHelper extends BaseScopableProcessorExtension {

	/** Constant <code>SUPPLIER_SITE_ID="supplier-portal"</code> */
	public static final String SUPPLIER_SITE_ID = "supplier-portal";

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(SupplierPortalHelper.class);

	private AssociationService associationService;

	private NodeService nodeService;

	private PermissionService permissionService;

	private RepoService repoService;

	private EntityVersionService entityVersionService;

	private ProjectService projectService;

	private ServiceRegistry serviceRegistry;

	private SupplierPortalService supplierPortalService;

	protected EntityDictionaryService entityDictionaryService;

	private NamespaceService namespaceService;

	private EntityService entityService;

	private EntityActivityService entityActivityService;

	/**
	 * <p>Setter for the field <code>entityService</code>.</p>
	 *
	 * @param entityService a {@link fr.becpg.repo.entity.EntityService} object
	 */
	public void setEntityService(EntityService entityService) {
		this.entityService = entityService;
	}

	/**
	 * <p>Setter for the field <code>entityActivityService</code>.</p>
	 *
	 * @param entityActivityService a {@link fr.becpg.repo.activity.EntityActivityService} object
	 * @since 25.3.0.34
	 */
	public void setEntityActivityService(EntityActivityService entityActivityService) {
		this.entityActivityService = entityActivityService;
	}

	/**
	 * <p>Setter for the field <code>namespaceService</code>.</p>
	 *
	 * @param namespaceService a {@link org.alfresco.service.namespace.NamespaceService} object
	 */
	public void setNamespaceService(NamespaceService namespaceService) {
		this.namespaceService = namespaceService;
	}

	/**
	 * <p>Setter for the field <code>entityDictionaryService</code>.</p>
	 *
	 * @param entityDictionaryService a {@link fr.becpg.repo.entity.EntityDictionaryService} object
	 */
	public void setEntityDictionaryService(EntityDictionaryService entityDictionaryService) {
		this.entityDictionaryService = entityDictionaryService;
	}

	/**
	 * <p>Setter for the field <code>associationService</code>.</p>
	 *
	 * @param associationService a {@link fr.becpg.repo.helper.AssociationService} object
	 */
	public void setAssociationService(AssociationService associationService) {
		this.associationService = associationService;
	}

	/**
	 * <p>Setter for the field <code>nodeService</code>.</p>
	 *
	 * @param nodeService a {@link org.alfresco.service.cmr.repository.NodeService} object
	 */
	public void setNodeService(NodeService nodeService) {
		this.nodeService = nodeService;
	}

	/**
	 * <p>Setter for the field <code>permissionService</code>.</p>
	 *
	 * @param permissionService a {@link org.alfresco.service.cmr.security.PermissionService} object
	 */
	public void setPermissionService(PermissionService permissionService) {
		this.permissionService = permissionService;
	}

	/**
	 * <p>Setter for the field <code>projectService</code>.</p>
	 *
	 * @param projectService a {@link fr.becpg.repo.project.ProjectService} object
	 */
	public void setProjectService(ProjectService projectService) {
		this.projectService = projectService;
	}

	/**
	 * <p>Setter for the field <code>serviceRegistry</code>.</p>
	 *
	 * @param serviceRegistry a {@link org.alfresco.service.ServiceRegistry} object
	 */
	public void setServiceRegistry(ServiceRegistry serviceRegistry) {
		this.serviceRegistry = serviceRegistry;
	}

	/**
	 * <p>Setter for the field <code>supplierPortalService</code>.</p>
	 *
	 * @param supplierPortalService a {@link fr.becpg.repo.supplier.SupplierPortalService} object
	 */
	public void setSupplierPortalService(SupplierPortalService supplierPortalService) {
		this.supplierPortalService = supplierPortalService;
	}

	/**
	 * <p>Setter for the field <code>repoService</code>.</p>
	 *
	 * @param repoService a {@link fr.becpg.repo.helper.RepoService} object
	 */
	public void setRepoService(RepoService repoService) {
		this.repoService = repoService;
	}

	/**
	 * <p>Setter for the field <code>entityVersionService</code>.</p>
	 *
	 * @param entityVersionService a {@link fr.becpg.repo.entity.version.EntityVersionService} object
	 */
	public void setEntityVersionService(EntityVersionService entityVersionService) {
		this.entityVersionService = entityVersionService;
	}

	/**
	 * <p>
	 * assignToSupplier.
	 * </p>
	 *
	 * @param project       a {@link fr.becpg.repo.project.data.ProjectData} object.
	 * @param task          a
	 *                      {@link fr.becpg.repo.project.data.projectList.TaskListDataItem}
	 *                      object.
	 * @param entityNode a {@link org.alfresco.repo.jscript.ScriptNode} object
	 * @return an array of {@link org.alfresco.repo.jscript.ScriptNode} objects
	 */
	public ScriptNode[] assignToSupplier(final ProjectData project, final TaskListDataItem task, final ScriptNode entityNode) {

		if (task != null) {
			if (entityNode != null) {
				NodeRef entityNodeRef = entityNode.getNodeRef();
				NodeRef supplierNodeRef = getSupplierNodeRef(project, entityNodeRef);

				if (supplierNodeRef != null) {

					List<NodeRef> accountNodeRefs = associationService.getTargetAssocs(project.getNodeRef(), PLMModel.ASSOC_SUPPLIER_ACCOUNTS);
					
					if (accountNodeRefs != null && !accountNodeRefs.isEmpty()) {
						if ((task.getResources() == null) || task.getResources().isEmpty()) {
							if (task.getResources() == null) {
								task.setResources(new ArrayList<>());
							}
							task.getResources().addAll(accountNodeRefs);
						}
					} else {
						logger.warn("No supplier account provided for project");
					}
					

					List<NodeRef> ret = AuthenticationUtil.runAs(() -> {

						List<NodeRef> resources = projectService.extractResources(project.getNodeRef(), task.getResources());

						resources.removeIf((resource -> ContentModel.TYPE_AUTHORITY_CONTAINER.equals(nodeService.getType(resource))));

						if ((resources != null) && !resources.isEmpty()) {

							List<NodeRef> supplierAccounts = collectSupplierAccounts(resources, accountNodeRefs);

							NodeRef dest = supplierPortalService.getOrCreateSupplierDestFolder(supplierNodeRef, supplierAccounts);

							if ((entityNodeRef != null) && !entityNodeRef.equals(supplierNodeRef)) {
								repoService.moveNode(entityNodeRef, dest);
							}

							if (!permissionService.getInheritParentPermissions(entityNodeRef)) {
								permissionService.setInheritParentPermissions(entityNodeRef, true);
							}

							String supplierGroup = supplierPortalService.getOrCreateSupplierGroup(supplierNodeRef, supplierAccounts);

							if (supplierGroup != null) {
								permissionService.setPermission(entityNodeRef, PermissionService.GROUP_PREFIX + supplierGroup,
										PermissionService.CONSUMER, true);
								nodeService.setProperty(entityNodeRef, PLMModel.PROP_EXTERNAL_ACCESS_GROUP,
										PermissionService.GROUP_PREFIX + supplierGroup);
							}

							for (NodeRef resourceRef : resources) {
								permissionService.setPermission(task.getNodeRef(),
										(String) nodeService.getProperty(resourceRef, ContentModel.PROP_USERNAME), PermissionService.CONTRIBUTOR,
										true);

								for (DeliverableListDataItem deliverable : ProjectHelper.getDeliverables(project, task.getNodeRef())) {
									permissionService.setPermission(deliverable.getNodeRef(),
											(String) nodeService.getProperty(resourceRef, ContentModel.PROP_USERNAME), PermissionService.CONTRIBUTOR,
											true);
									if ((deliverable.getContent() != null)
											&& ((deliverable.getScriptOrder() == null)
													|| DeliverableScriptOrder.None.equals(deliverable.getScriptOrder()))
											&& isInProjectFolder(deliverable.getContent(), project.getNodeRef())) {
										String name = (String) nodeService.getProperty(deliverable.getContent(), ContentModel.PROP_NAME);
										NodeRef existingNodeWithSameName = nodeService.getChildByName(entityNodeRef, ContentModel.ASSOC_CONTAINS,
												name);
										if (existingNodeWithSameName != null) {
											nodeService.deleteNode(deliverable.getContent());
											deliverable.setContent(existingNodeWithSameName);
										} else if ((deliverable.getContent() != null) && !deliverable.getContent().equals(supplierNodeRef)) {
											repoService.moveNode(deliverable.getContent(), entityNodeRef);
										}
									}

								}
							}
						} else {
							logger.warn("No one is assign to task");
							task.setTaskState(TaskState.OnHold);
						}

						return resources;
					}, AuthenticationUtil.SYSTEM_USER_NAME);

					return ret.stream().map(n -> new ActivitiScriptNode(n, serviceRegistry)).toArray(ScriptNode[]::new);

				} else {
					logger.info("No supplier provided for entity");
				}

			} else {
				logger.info("No entity provided for project");
			}

		} else {
			logger.error("No task provided");
		}

		return new ScriptNode[0];
	}

	/**
	 * Gathers the accounts that act for the supplier: the task resources and the project supplier
	 * accounts, without internal accounts, so the supplier gets access from the first task of the
	 * project even when that task is assigned to internal users.
	 *
	 * @param resources the people assigned to the task
	 * @param projectSupplierAccounts the supplier accounts of the project, possibly null
	 * @return the supplier accounts, without duplicates
	 */
	private List<NodeRef> collectSupplierAccounts(List<NodeRef> resources, List<NodeRef> projectSupplierAccounts) {
		List<NodeRef> candidates = new ArrayList<>(resources);
		if (projectSupplierAccounts != null) {
			candidates.addAll(projectSupplierAccounts);
		}
		return supplierPortalService.selectSupplierAccounts(candidates);
	}

	/**
	 * <p>getSupplierNodeRef.</p>
	 *
	 * @param project a {@link fr.becpg.repo.project.data.ProjectData} object
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	private NodeRef getSupplierNodeRef(final ProjectData project, NodeRef entityNodeRef) {
		NodeRef supplierNodeRef = supplierPortalService.getSupplierNodeRef(project.getNodeRef());

		if (supplierNodeRef == null) {
			supplierNodeRef = supplierPortalService.getSupplierNodeRef(entityNodeRef);
		}
		return supplierNodeRef;
	}

	/**
	 * <p>
	 * validateProjectEntity.
	 * </p>
	 *
	 * @param entityNode a {@link org.alfresco.repo.jscript.ScriptNode} object
	 * @return a {@link org.alfresco.repo.jscript.ScriptNode} object
	 */
	public ScriptNode validateProjectEntity(final ScriptNode entityNode) {

		if (entityNode != null && entityNode.getNodeRef() != null) {

			NodeRef entityNodeRef = entityNode.getNodeRef();

			if (nodeService.hasAspect(entityNodeRef, BeCPGModel.ASPECT_AUTO_MERGE_ASPECT)
					&& (nodeService.getProperty(entityNodeRef, BeCPGModel.PROP_AUTO_MERGE_DATE) == null)) {
				entityNodeRef = entityVersionService.mergeBranch(entityNodeRef, null);
			}

			if (entityNodeRef == null) {
				entityNodeRef = entityNode.getNodeRef();
			}

			QName type = nodeService.getType(entityNodeRef);

			String beforeState = null;
			QName stateProperty = null;

			if (entityDictionaryService.isSubClass(type, PLMModel.TYPE_PRODUCT)) {
				stateProperty = PLMModel.PROP_PRODUCT_STATE;
			} else if (entityDictionaryService.isSubClass(type, PLMModel.TYPE_SUPPLIER)) {
				stateProperty = PLMModel.PROP_SUPPLIER_STATE;
			}

			if (stateProperty != null) {
				Object currentState = nodeService.getProperty(entityNodeRef, stateProperty);
				beforeState = currentState != null ? currentState.toString() : "";
				nodeService.setProperty(entityNodeRef, stateProperty, SystemState.Valid);

				if (entityActivityService != null) {
					entityActivityService.postStateChangeActivity(entityNodeRef, null, beforeState, SystemState.Valid.toString());
				}
			}

			String supplierGroup = (String) nodeService.getProperty(entityNodeRef, PLMModel.PROP_EXTERNAL_ACCESS_GROUP);

			if (supplierGroup != null) {
				permissionService.setPermission(entityNodeRef, supplierGroup, PermissionService.CONSUMER, true);
			}

			return new ScriptNode(entityNodeRef, serviceRegistry, getScope());
		}

		return entityNode;
	}

	/**
	 * <p>extractSupplierProjectName.</p>
	 *
	 * @param items an array of {@link org.alfresco.repo.jscript.ScriptNode} objects
	 * @return a {@link java.lang.String} object
	 */
	public String extractSupplierProjectName(ScriptNode[] items) {
		if (items != null) {
			for (ScriptNode item : items) {
				Date currentDate = Calendar.getInstance().getTime();

				NodeRef entityNodeRef = entityService.getEntityNodeRef(item.getNodeRef(), nodeService.getType(item.getNodeRef()));

				NodeRef supplierNodeRef = supplierPortalService.getSupplierNodeRef(entityNodeRef);

				if (supplierNodeRef != null) {
					return supplierPortalService.createName(item.getNodeRef(), supplierNodeRef, supplierPortalService.getProjectNameTpl(),
							currentDate);
				}
			}
		}
		return "";
	}

	/**
	 * <p>extractSupplierAccountRefs.</p>
	 *
	 * @param items an array of {@link org.alfresco.repo.jscript.ScriptNode} objects
	 * @return an array of {@link org.alfresco.repo.jscript.ScriptNode} objects
	 */
	public ScriptNode[] extractSupplierAccountRefs(ScriptNode[] items) {
		if (items != null) {
			for (ScriptNode item : items) {

				List<NodeRef> accountNodeRefs = supplierPortalService.extractSupplierAccountRefs(item.getNodeRef());

				if (!accountNodeRefs.isEmpty()) {
					return accountNodeRefs.stream().map(n -> new ActivitiScriptNode(n, serviceRegistry)).toArray(ScriptNode[]::new);
				}
			}
		}

		return new ScriptNode[0];
	}

	/**
	 * <p>createSupplierProject.</p>
	 *
	 * @param items an array of {@link org.alfresco.repo.jscript.ScriptNode} objects
	 * @param projectTemplate a {@link org.alfresco.repo.jscript.ScriptNode} object
	 * @param supplierAccounts an array of {@link java.lang.String} objects
	 * @return a {@link org.alfresco.repo.jscript.ScriptNode} object
	 */
	public ScriptNode createSupplierProject(ScriptNode[] items, ScriptNode projectTemplate, String[] supplierAccounts) {
		if ((items != null) && (items.length > 0)) {
			List<NodeRef> supplierAccountNodeRefs = new ArrayList<>();

			if (supplierAccounts != null) {
				for (String tmp : supplierAccounts) {
					supplierAccountNodeRefs.add(new NodeRef(tmp));
				}
			}

			return new ActivitiScriptNode(
					supplierPortalService.createSupplierProject(items[0].getNodeRef(), projectTemplate.getNodeRef(), supplierAccountNodeRefs),
					serviceRegistry);

		}

		return null;

	}

	/**
	 * The supplier project template open to suppliers, when there is exactly one
	 * — what an unattended rule starts. With none, or with several to choose
	 * from, it answers null and the rule leaves the entity alone.
	 *
	 * @return the template, or null
	 */
	public ScriptNode findSupplierProjectTemplate() {
		List<NodeRef> templates = supplierPortalService.findSupplierProjectTemplates();
		return templates.size() == 1 ? new ActivitiScriptNode(templates.get(0), serviceRegistry) : null;
	}

	/**
	 * Is a supplier project still open on this entity or on one of its branches?
	 *
	 * @param entity an entity, an entity branch or a supplier
	 * @return true when a Planned, InProgress or OnHold supplier project points at it
	 */
	public boolean hasOpenProject(ScriptNode entity) {
		return (entity != null) && (supplierPortalService.findOpenSupplierProject(entity.getNodeRef()) != null);
	}

	/**
	 * <p>isInProjectFolder.</p>
	 *
	 * @param documentNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param projectNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a boolean
	 */
	private boolean isInProjectFolder(NodeRef documentNodeRef, NodeRef projectNodeRef) {

		if (documentNodeRef != null) {
			NodeRef folderNodeRef = nodeService.getPrimaryParent(documentNodeRef).getParentRef();

			while ((folderNodeRef != null) && !nodeService.hasAspect(folderNodeRef, BeCPGModel.ASPECT_ENTITYLISTS)) {
				folderNodeRef = nodeService.getPrimaryParent(folderNodeRef).getParentRef();
			}

			if ((folderNodeRef != null) && folderNodeRef.equals(projectNodeRef)) {
				return true;
			}

		}
		return false;
	}

	/**
	 * <p>createExternalUser.</p>
	 *
	 * @param email a {@link java.lang.String} object
	 * @param firstName a {@link java.lang.String} object
	 * @param lastName a {@link java.lang.String} object
	 * @param notify a boolean
	 * @param extraProps a {@link java.util.Map} object
	 * @return a {@link org.alfresco.repo.jscript.ScriptNode} object
	 */
	public ScriptNode createExternalUser(String email, String firstName, String lastName, boolean notify, Map<String, Serializable> extraProps) {
		Map<QName, Serializable> convertedExtraProps = new HashMap<>();
		if (extraProps != null) {
			for (Entry<String, Serializable> entry : extraProps.entrySet()) {
				convertedExtraProps.put(QName.createQName(entry.getKey(), namespaceService), entry.getValue());
			}
		}
		return new ScriptNode(supplierPortalService.createExternalUser(email, firstName, lastName, notify, convertedExtraProps), serviceRegistry,
				getScope());
	}

	/**
	 * <p>deleteExternalUser.</p>
	 *
	 * @param userNode a {@link org.alfresco.repo.jscript.ScriptNode} object
	 * @param supplierNode a {@link org.alfresco.repo.jscript.ScriptNode} object
	 */
	public void deleteExternalUser(ScriptNode userNode, ScriptNode supplierNode) {
		supplierPortalService.deleteExternalUser(userNode.getNodeRef(), supplierNode.getNodeRef());
	}

}
