/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.customs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import fr.becpg.model.BeCPGModel;
import org.alfresco.service.cmr.repository.AssociationRef;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.model.PLMModel;
import fr.becpg.repo.entity.EntityListDAO;
import fr.becpg.repo.product.data.RawMaterialData;
import fr.becpg.repo.product.data.productList.LabelClaimListDataItem;
import fr.becpg.repo.regulatory.RequirementDataType;
import fr.becpg.repo.regulatory.RequirementListDataItem;
import fr.becpg.repo.regulatory.RequirementType;

/**
 * Unit tests for {@link CustomsCodeClaimFormulationHandler}.
 *
 * @author matthieu
 */
public class CustomsCodeClaimFormulationHandlerTest {

	private static final NodeRef PRODUCT = new NodeRef("workspace://SpacesStore/product");

	private static final NodeRef CUSTOMS_CODE = new NodeRef("workspace://SpacesStore/customs-code");

	private static final NodeRef CLAIM = new NodeRef("workspace://SpacesStore/claim-eudr");

	private static final NodeRef SUPPLIER = new NodeRef("workspace://SpacesStore/supplier");

	private static final NodeRef CERTIFICATE = new NodeRef("workspace://SpacesStore/dds");

	private NodeService nodeService;

	private RegulatedClaimService regulatedClaimService;

	private EntityListDAO entityListDAO;

	private CustomsCodeClaimFormulationHandler handler;

	@Before
	public void setUp() {
		nodeService = mock(NodeService.class);
		regulatedClaimService = mock(RegulatedClaimService.class);
		entityListDAO = mock(EntityListDAO.class);

		when(nodeService.getTargetAssocs(PRODUCT, PLMModel.ASSOC_CUSTOMSCODE))
				.thenReturn(List.of(new AssociationRef(PRODUCT, PLMModel.ASSOC_CUSTOMSCODE, CUSTOMS_CODE)));
		when(nodeService.getProperty(CUSTOMS_CODE, PLMModel.PROP_CUSTOMSCODE_CODE)).thenReturn("1806.20.10");
		when(nodeService.getProperty(CLAIM, PLMModel.PROP_LABEL_CLAIM_TYPE)).thenReturn("Certification");
		when(regulatedClaimService.claimsMatching(any())).thenReturn(List.of());
		when(regulatedClaimService.claimsMatching(List.of("1806.20.10"))).thenReturn(List.of(CLAIM));
		when(entityListDAO.getEntity(CERTIFICATE)).thenReturn(SUPPLIER);
		when(nodeService.getProperty(CERTIFICATE, PLMModel.PROP_CERTIFICATION_NUMBER)).thenReturn("26BEK7QX2M4T9P08");

		handler = new CustomsCodeClaimFormulationHandler() {
			@Override
			protected MLText message(String key, Object... arguments) {
				return new MLText(key);
			}
		};
		handler.setNodeService(nodeService);
		handler.setRegulatedClaimService(regulatedClaimService);
		handler.setEntityListDAO(entityListDAO);
	}

	@Test
	public void addsClaimOfCustomsCodeAndAsksSupplierCertificate() {
		RawMaterialData rawMaterial = rawMaterial();

		handler.process(rawMaterial);

		LabelClaimListDataItem line = rawMaterial.getLabelClaimList().get(0);
		assertEquals(CLAIM, line.getLabelClaim());
		assertEquals("Certification", line.getType());
		RequirementListDataItem requirement = rawMaterial.getReqCtrlList().get(0);
		assertEquals(RequirementType.Forbidden, requirement.getReqType());
		assertEquals(RequirementDataType.Labelclaim, requirement.getReqDataType());
		assertEquals(CustomsCodeClaimFormulationHandler.MESSAGE_MISSING_FOR_SUPPLIER, requirement.getReqMlMessage().getDefaultValue());
		assertEquals(List.of(SUPPLIER), requirement.getSources());
	}

	@Test
	public void keepsExistingLineAndAcceptsValidCertificate() {
		RawMaterialData rawMaterial = rawMaterial();
		rawMaterial.getLabelClaimList().add(line(LabelClaimListDataItem.VALUE_CERTIFIED, validUntil(LocalDate.now().plusYears(1))));

		handler.process(rawMaterial);

		assertEquals(1, rawMaterial.getLabelClaimList().size());
		assertTrue((rawMaterial.getReqCtrlList() == null) || rawMaterial.getReqCtrlList().isEmpty());
	}

	@Test
	public void reportsExpiredCertificate() {
		RawMaterialData rawMaterial = rawMaterial();
		rawMaterial.getLabelClaimList().add(line(LabelClaimListDataItem.VALUE_CERTIFIED, validUntil(LocalDate.now().minusDays(1))));

		handler.process(rawMaterial);

		List<String> messages = rawMaterial.getReqCtrlList().stream().map(item -> item.getReqMlMessage().getDefaultValue()).toList();
		assertEquals(List.of(CustomsCodeClaimFormulationHandler.MESSAGE_EXPIRED, CustomsCodeClaimFormulationHandler.MESSAGE_MISSING_FOR_SUPPLIER),
				messages);
	}

	@Test
	public void skipsClaimMarkedNotApplicable() {
		RawMaterialData rawMaterial = rawMaterial();
		rawMaterial.getLabelClaimList().add(line(LabelClaimListDataItem.VALUE_NA, null));

		handler.process(rawMaterial);

		assertTrue((rawMaterial.getReqCtrlList() == null) || rawMaterial.getReqCtrlList().isEmpty());
	}

	@Test
	public void leavesProductWithoutRegulatedCodeUntouched() {
		when(nodeService.getProperty(CUSTOMS_CODE, PLMModel.PROP_CUSTOMSCODE_CODE)).thenReturn("19059080");
		RawMaterialData rawMaterial = rawMaterial();

		handler.process(rawMaterial);

		assertTrue(rawMaterial.getLabelClaimList().isEmpty());
		assertTrue((rawMaterial.getReqCtrlList() == null) || rawMaterial.getReqCtrlList().isEmpty());
	}

	private RawMaterialData rawMaterial() {
		RawMaterialData rawMaterial = new RawMaterialData();
		rawMaterial.setNodeRef(PRODUCT);
		rawMaterial.setSuppliers(List.of(SUPPLIER));
		rawMaterial.setLabelClaimList(new ArrayList<>());
		return rawMaterial;
	}

	private LabelClaimListDataItem line(String value, Date validTo) {
		when(nodeService.getProperty(CERTIFICATE, BeCPGModel.PROP_CM_TO)).thenReturn(validTo);
		LabelClaimListDataItem line = new LabelClaimListDataItem();
		line.setLabelClaim(CLAIM);
		line.setLabelClaimValue(value);
		line.setCertifications(new ArrayList<>(List.of(CERTIFICATE)));
		return line;
	}

	private Date validUntil(LocalDate day) {
		return Date.from(day.atStartOfDay(ZoneId.systemDefault()).toInstant());
	}
}
