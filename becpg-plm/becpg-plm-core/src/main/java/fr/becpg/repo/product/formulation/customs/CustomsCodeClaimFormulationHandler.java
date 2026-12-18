/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.customs;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.AssociationRef;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.entity.EntityListDAO;
import fr.becpg.repo.formulation.FormulationBaseHandler;
import fr.becpg.repo.helper.MLTextHelper;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.ProductSpecificationData;
import fr.becpg.repo.product.data.productList.LabelClaimListDataItem;
import fr.becpg.repo.product.formulation.customs.CertificateCheck.Certificate;
import fr.becpg.repo.product.formulation.customs.CertificateCheck.Finding;
import fr.becpg.repo.regulatory.RequirementDataType;
import fr.becpg.repo.regulatory.RequirementListDataItem;

/**
 * Puts on a product the claims a regulation attaches to its customs codes, and checks the
 * certificates these claims require. The EU deforestation regulation is the case: a product whose
 * customs code is listed in Annex I of Regulation (EU) 2023/1115 gets the deforestation claim, and the
 * due diligence statement of each supplier is a certificate linked to that claim.
 *
 * <p>A claim whose {@code bcpg:labelClaimCustomsCodes} covers a customs code of the product is added
 * to its claim list when missing. Unless the claim is marked not applicable, every supplier of the
 * product needs a valid certificate linked to the claim, and a product without supplier at least one
 * (see {@link CertificateCheck}); each gap raises a forbidden requirement.</p>
 *
 * <p>Runs after the claim formulation, so that a finished product is checked on the certificates its
 * components pass up.</p>
 *
 * @author matthieu
 */
public class CustomsCodeClaimFormulationHandler extends FormulationBaseHandler<ProductData> {

	private static final Log logger = LogFactory.getLog(CustomsCodeClaimFormulationHandler.class);

	/** Requirement message key when the product has no supplier and no valid certificate */
	public static final String MESSAGE_NONE_LINKED = "message.formulate.customsClaim.noneLinked";

	/**
	 * Requirement message key when a supplier has no valid certificate. The supplier is the source of the
	 * requirement, never written in the message: a supplier reading the product on the portal must not learn
	 * the other suppliers.
	 */
	public static final String MESSAGE_MISSING_FOR_SUPPLIER = "message.formulate.customsClaim.missingForSupplier";

	/** Requirement message key when a linked certificate is expired */
	public static final String MESSAGE_EXPIRED = "message.formulate.customsClaim.expired";

	private RegulatedClaimService regulatedClaimService;

	private NodeService nodeService;

	private EntityListDAO entityListDAO;

	/**
	 * Sets the service finding the claims of the customs codes.
	 *
	 * @param regulatedClaimService the service of the claims triggered by customs codes
	 */
	public void setRegulatedClaimService(RegulatedClaimService regulatedClaimService) {
		this.regulatedClaimService = regulatedClaimService;
	}

	/**
	 * Sets the node service reading customs codes, claims and certificates.
	 *
	 * @param nodeService the node service
	 */
	public void setNodeService(NodeService nodeService) {
		this.nodeService = nodeService;
	}

	/**
	 * Sets the DAO finding the supplier that holds a certificate.
	 *
	 * @param entityListDAO the entity list DAO
	 */
	public void setEntityListDAO(EntityListDAO entityListDAO) {
		this.entityListDAO = entityListDAO;
	}

	/** {@inheritDoc} */
	@Override
	public boolean process(ProductData productData) {
		if (!accept(productData)) {
			return true;
		}
		List<NodeRef> claims = regulatedClaimService.claimsMatching(customsCodesOf(productData.getNodeRef()));
		for (NodeRef claim : claims) {
			LabelClaimListDataItem line = claimLineOf(productData, claim);
			if (!LabelClaimListDataItem.VALUE_NA.equals(line.getLabelClaimValue())) {
				checkCertificates(productData, line);
			}
		}
		return true;
	}

	private boolean accept(ProductData productData) {
		return (productData.getNodeRef() != null) && !productData.getAspects().contains(BeCPGModel.ASPECT_ENTITY_TPL)
				&& !(productData instanceof ProductSpecificationData);
	}

	private List<String> customsCodesOf(NodeRef productNodeRef) {
		List<String> codes = new ArrayList<>();
		for (AssociationRef assoc : nodeService.getTargetAssocs(productNodeRef, PLMModel.ASSOC_CUSTOMSCODE)) {
			Serializable code = nodeService.getProperty(assoc.getTargetRef(), PLMModel.PROP_CUSTOMSCODE_CODE);
			if (code != null) {
				codes.add(code.toString());
			}
		}
		return codes;
	}

	/**
	 * Finds the line of a claim in the claim list of the product, adding it when missing.
	 *
	 * @param productData the formulated product
	 * @param claim the claim
	 * @return the line of the claim
	 */
	private LabelClaimListDataItem claimLineOf(ProductData productData, NodeRef claim) {
		if (productData.getLabelClaimList() == null) {
			productData.setLabelClaimList(new ArrayList<>());
		}
		for (LabelClaimListDataItem line : productData.getLabelClaimList()) {
			if (claim.equals(line.getLabelClaim())) {
				return line;
			}
		}
		LabelClaimListDataItem line = new LabelClaimListDataItem();
		line.setLabelClaim(claim);
		line.setType((String) nodeService.getProperty(claim, PLMModel.PROP_LABEL_CLAIM_TYPE));
		productData.getLabelClaimList().add(line);
		if (logger.isDebugEnabled()) {
			logger.debug("Claim " + claim + " added by customs code on " + productData.getNodeRef());
		}
		return line;
	}

	private void checkCertificates(ProductData productData, LabelClaimListDataItem line) {
		List<Certificate> certificates = new ArrayList<>();
		for (NodeRef certificate : Optional.ofNullable(line.getCertifications()).orElse(List.of())) {
			certificates.add(certificateOf(certificate));
		}
		List<Finding> findings = CertificateCheck.findingsOf(productData.getSuppliers(), certificates, LocalDate.now(ZoneId.systemDefault()));
		if (!findings.isEmpty() && (productData.getReqCtrlList() == null)) {
			productData.setReqCtrlList(new ArrayList<>());
		}
		for (Finding finding : findings) {
			productData.getReqCtrlList().add(requirementOf(finding, line.getLabelClaim()));
		}
	}

	private Certificate certificateOf(NodeRef certificate) {
		Serializable number = nodeService.getProperty(certificate, PLMModel.PROP_CERTIFICATION_NUMBER);
		Serializable validTo = nodeService.getProperty(certificate, BeCPGModel.PROP_CM_TO);
		LocalDate lastDay = validTo instanceof Date date ? date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate() : null;
		return new Certificate(entityListDAO.getEntity(certificate), number != null ? number.toString() : null, lastDay);
	}

	private RequirementListDataItem requirementOf(Finding finding, NodeRef claim) {
		String claimName = nameOf(claim);
		MLText message = switch (finding.issue()) {
		case NONE_LINKED -> message(MESSAGE_NONE_LINKED, claimName);
		case MISSING_FOR_SUPPLIER -> message(MESSAGE_MISSING_FOR_SUPPLIER, claimName);
		case EXPIRED -> message(MESSAGE_EXPIRED, claimName, finding.certificate().validTo());
		};
		RequirementListDataItem requirement = RequirementListDataItem.forbidden().withMessage(message).withCharact(claim)
				.ofDataType(RequirementDataType.Labelclaim);
		if (finding.supplier() != null) {
			requirement.withSources(List.of(finding.supplier()));
		}
		return requirement;
	}

	/**
	 * Builds the message of a requirement in every language of the repository.
	 *
	 * @param key the key of the message
	 * @param arguments its arguments
	 * @return the message
	 */
	protected MLText message(String key, Object... arguments) {
		return MLTextHelper.getI18NMessage(key, arguments);
	}

	private String nameOf(NodeRef node) {
		Serializable name = nodeService.getProperty(node, BeCPGModel.PROP_CHARACT_NAME);
		if ((name == null) || name.toString().isBlank()) {
			name = nodeService.getProperty(node, ContentModel.PROP_NAME);
		}
		return name != null ? name.toString() : "";
	}
}
