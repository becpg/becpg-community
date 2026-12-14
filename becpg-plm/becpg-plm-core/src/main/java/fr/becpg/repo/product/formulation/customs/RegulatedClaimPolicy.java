/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.customs;

import java.io.Serializable;
import java.util.Map;
import java.util.Set;

import org.alfresco.repo.node.NodeServicePolicies;
import org.alfresco.repo.node.NodeServicePolicies.OnUpdatePropertiesPolicy;
import org.alfresco.repo.policy.JavaBehaviour;
import org.alfresco.service.cmr.repository.ChildAssociationRef;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;

import fr.becpg.model.PLMModel;
import fr.becpg.repo.policy.AbstractBeCPGPolicy;

/**
 * Clears the cached customs code prefixes of the claims when a claim is created, changed or deleted,
 * so that an imported or edited regulation applies at the next formulation without a restart.
 *
 * @author matthieu
 */
public class RegulatedClaimPolicy extends AbstractBeCPGPolicy
		implements NodeServicePolicies.OnCreateNodePolicy, NodeServicePolicies.OnDeleteNodePolicy, OnUpdatePropertiesPolicy {

	private RegulatedClaimService regulatedClaimService;

	/**
	 * Sets the service whose cache is cleared.
	 *
	 * @param regulatedClaimService the service of the claims triggered by customs codes
	 */
	public void setRegulatedClaimService(RegulatedClaimService regulatedClaimService) {
		this.regulatedClaimService = regulatedClaimService;
	}

	/**
	 * Binds the behaviours on the label claim type.
	 */
	public void doInit() {
		policyComponent.bindClassBehaviour(NodeServicePolicies.OnCreateNodePolicy.QNAME, PLMModel.TYPE_LABEL_CLAIM,
				new JavaBehaviour(this, "onCreateNode"));
		policyComponent.bindClassBehaviour(NodeServicePolicies.OnDeleteNodePolicy.QNAME, PLMModel.TYPE_LABEL_CLAIM,
				new JavaBehaviour(this, "onDeleteNode"));
		policyComponent.bindClassBehaviour(OnUpdatePropertiesPolicy.QNAME, PLMModel.TYPE_LABEL_CLAIM, new JavaBehaviour(this, "onUpdateProperties"));
	}

	/** {@inheritDoc} */
	@Override
	public void onCreateNode(ChildAssociationRef childAssocRef) {
		queueNode(childAssocRef.getChildRef());
	}

	/** {@inheritDoc} */
	@Override
	public void onDeleteNode(ChildAssociationRef childAssocRef, boolean isNodeArchived) {
		queueNode(childAssocRef.getChildRef());
	}

	/** {@inheritDoc} */
	@Override
	public void onUpdateProperties(NodeRef nodeRef, Map<QName, Serializable> before, Map<QName, Serializable> after) {
		queueNode(nodeRef);
	}

	/** {@inheritDoc} */
	@Override
	protected boolean doBeforeCommit(String key, Set<NodeRef> pendingNodes) {
		if (!pendingNodes.isEmpty()) {
			regulatedClaimService.clearCache();
		}
		return true;
	}
}
