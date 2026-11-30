/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.activity.policy;

import java.io.Serializable;
import java.util.Map;
import java.util.Optional;

import org.alfresco.model.ContentModel;
import org.alfresco.model.DataListModel;
import org.alfresco.repo.node.NodeServicePolicies;
import org.alfresco.repo.policy.JavaBehaviour;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.activity.EntityActivityService;
import fr.becpg.repo.activity.data.DataListStateTransition;
import fr.becpg.repo.entity.EntityListDAO;
import fr.becpg.repo.jscript.BeCPGStateHelper;
import fr.becpg.repo.policy.AbstractBeCPGPolicy;
import fr.becpg.repo.repository.L2CacheSupport;

/**
 * Records an activity when a data list is validated or reopened for validation.
 *
 * Validating a list makes it read-only in the wizards, so the change is traced on the entity holding the list. The
 * reset of the lists of a copied entity is a system action, not a user decision, and is not traced. Branch creation and
 * merge disable the auditable behaviour and are skipped like every other activity.
 *
 * @author valentin
 */
public class DataListStateActivityPolicy extends AbstractBeCPGPolicy implements NodeServicePolicies.OnUpdatePropertiesPolicy {

	private static final Log logger = LogFactory.getLog(DataListStateActivityPolicy.class);

	private EntityActivityService entityActivityService;

	private EntityListDAO entityListDAO;

	/**
	 * Sets the service recording the activities.
	 *
	 * @param entityActivityService the entity activity service
	 */
	public void setEntityActivityService(EntityActivityService entityActivityService) {
		this.entityActivityService = entityActivityService;
	}

	/**
	 * Sets the DAO resolving the entity holding a list.
	 *
	 * @param entityListDAO the entity list DAO
	 */
	public void setEntityListDAO(EntityListDAO entityListDAO) {
		this.entityListDAO = entityListDAO;
	}

	/** {@inheritDoc} */
	@Override
	public void doInit() {
		logger.debug("Init DataListStateActivityPolicy...");
		policyComponent.bindClassBehaviour(NodeServicePolicies.OnUpdatePropertiesPolicy.QNAME, DataListModel.TYPE_DATALIST,
				new JavaBehaviour(this, "onUpdateProperties"));
	}

	/** {@inheritDoc} */
	@Override
	public void onUpdateProperties(NodeRef listNodeRef, Map<QName, Serializable> before, Map<QName, Serializable> after) {
		Optional<DataListStateTransition> transition = DataListStateTransition.between(before.get(BeCPGModel.PROP_ENTITYLIST_STATE),
				after.get(BeCPGModel.PROP_ENTITYLIST_STATE));
		if (transition.isPresent() && isTraced(listNodeRef)) {
			entityActivityService.postDataListStateActivity(listNodeRef, transition.get());
		}
	}

	private boolean isTraced(NodeRef listNodeRef) {
		return isActivityRecordingEnabled() && !L2CacheSupport.isThreadLockEnable() && !isVersionStoreNode(listNodeRef)
				&& isUserChangeOnEntity(entityListDAO.getEntityFromList(listNodeRef));
	}

	private boolean isActivityRecordingEnabled() {
		return policyBehaviourFilter.isEnabled(ContentModel.ASPECT_AUDITABLE) && policyBehaviourFilter.isEnabled(BeCPGModel.TYPE_ACTIVITY_LIST);
	}

	private boolean isUserChangeOnEntity(NodeRef entityNodeRef) {
		return (entityNodeRef != null) && !isWorkingCopyOrVersion(entityNodeRef) && !BeCPGStateHelper.isOnCopyEntity(entityNodeRef);
	}
}
