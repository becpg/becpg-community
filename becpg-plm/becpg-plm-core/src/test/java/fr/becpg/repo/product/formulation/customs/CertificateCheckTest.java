/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.customs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Test;

import fr.becpg.repo.product.formulation.customs.CertificateCheck.Certificate;
import fr.becpg.repo.product.formulation.customs.CertificateCheck.Finding;
import fr.becpg.repo.product.formulation.customs.CertificateCheck.Issue;

/**
 * Unit tests for {@link CertificateCheck}.
 *
 * @author matthieu
 */
public class CertificateCheckTest {

	private static final LocalDate TODAY = LocalDate.of(2027, 1, 15);

	private static final NodeRef SUPPLIER_A = new NodeRef("workspace://SpacesStore/supplier-a");

	private static final NodeRef SUPPLIER_B = new NodeRef("workspace://SpacesStore/supplier-b");

	@Test
	public void acceptsOneValidCertificatePerSupplier() {
		List<Finding> findings = CertificateCheck.findingsOf(List.of(SUPPLIER_A, SUPPLIER_B),
				List.of(certificate(SUPPLIER_A, "DDS-A", TODAY.plusYears(1)), certificate(SUPPLIER_B, "DDS-B", null)), TODAY);

		assertTrue(findings.isEmpty());
	}

	@Test
	public void keepsCertificateValidOnItsLastDay() {
		List<Finding> findings = CertificateCheck.findingsOf(List.of(SUPPLIER_A), List.of(certificate(SUPPLIER_A, "DDS-A", TODAY)), TODAY);

		assertTrue(findings.isEmpty());
	}

	@Test
	public void reportsSupplierWithoutCertificate() {
		List<Finding> findings = CertificateCheck.findingsOf(List.of(SUPPLIER_A, SUPPLIER_B), List.of(certificate(SUPPLIER_A, "DDS-A", null)),
				TODAY);

		assertEquals(List.of(new Finding(Issue.MISSING_FOR_SUPPLIER, SUPPLIER_B, null)), findings);
	}

	@Test
	public void reportsExpiredCertificateAndItsUncoveredSupplier() {
		Certificate expired = certificate(SUPPLIER_A, "DDS-A", TODAY.minusDays(1));

		List<Finding> findings = CertificateCheck.findingsOf(List.of(SUPPLIER_A), List.of(expired), TODAY);

		assertEquals(List.of(new Finding(Issue.EXPIRED, SUPPLIER_A, expired), new Finding(Issue.MISSING_FOR_SUPPLIER, SUPPLIER_A, null)), findings);
	}

	@Test
	public void reportsProductWithoutSupplierNorCertificate() {
		assertEquals(List.of(new Finding(Issue.NONE_LINKED, null, null)), CertificateCheck.findingsOf(null, null, TODAY));
	}

	@Test
	public void acceptsProductWithoutSupplierHoldingOneValidCertificate() {
		List<Finding> findings = CertificateCheck.findingsOf(List.of(), List.of(certificate(SUPPLIER_A, "DDS-A", null)), TODAY);

		assertTrue(findings.isEmpty());
	}

	private Certificate certificate(NodeRef supplier, String number, LocalDate validTo) {
		return new Certificate(supplier, number, validTo);
	}
}
