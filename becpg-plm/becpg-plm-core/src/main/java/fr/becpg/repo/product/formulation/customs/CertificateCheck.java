/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.customs;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.alfresco.service.cmr.repository.NodeRef;

/**
 * Checks the certificates linked to a claim that a regulation requires, the due diligence statements
 * of the EU deforestation regulation being the case: every supplier of the product needs one valid
 * certificate, and a product without supplier needs at least one.
 *
 * <p>A certificate is valid until the end of its last day of validity; one without an end date never
 * expires.</p>
 *
 * @author matthieu
 */
public final class CertificateCheck {

	/** What is wrong with the certificates of a claim. */
	public enum Issue {
		/** The product has no supplier and no valid certificate is linked */
		NONE_LINKED,
		/** No valid certificate of this supplier is linked */
		MISSING_FOR_SUPPLIER,
		/** A linked certificate is past its end date */
		EXPIRED
	}

	/**
	 * A certificate linked to a claim.
	 *
	 * @param supplier the supplier whose list holds the certificate, {@code null} when it belongs to no supplier
	 * @param number the certificate number
	 * @param validTo the last day of validity, {@code null} when it does not expire
	 */
	public record Certificate(NodeRef supplier, String number, LocalDate validTo) {

		boolean isExpiredOn(LocalDate day) {
			return (validTo != null) && validTo.isBefore(day);
		}
	}

	/**
	 * One problem found on the certificates of a claim.
	 *
	 * @param issue what is wrong
	 * @param supplier the supplier without certificate, for {@link Issue#MISSING_FOR_SUPPLIER}
	 * @param certificate the expired certificate, for {@link Issue#EXPIRED}
	 */
	public record Finding(Issue issue, NodeRef supplier, Certificate certificate) {
	}

	private CertificateCheck() {
		// Static checks only
	}

	/**
	 * Lists what is wrong with the certificates linked to a claim on a given day.
	 *
	 * @param suppliers the suppliers of the product; may be {@code null}
	 * @param certificates the certificates linked to the claim; may be {@code null}
	 * @param today the day of the check
	 * @return the findings, empty when the certificates are complete and valid
	 */
	public static List<Finding> findingsOf(List<NodeRef> suppliers, List<Certificate> certificates, LocalDate today) {
		List<Certificate> linked = certificates != null ? certificates : List.of();
		List<Finding> findings = new ArrayList<>(expiredOf(linked, today));
		List<Certificate> valid = linked.stream().filter(certificate -> !certificate.isExpiredOn(today)).toList();

		if ((suppliers == null) || suppliers.isEmpty()) {
			if (valid.isEmpty()) {
				findings.add(new Finding(Issue.NONE_LINKED, null, null));
			}
		} else {
			findings.addAll(missingSuppliersOf(suppliers, valid));
		}
		return findings;
	}

	private static List<Finding> expiredOf(List<Certificate> certificates, LocalDate today) {
		List<Finding> findings = new ArrayList<>();
		for (Certificate certificate : certificates) {
			if (certificate.isExpiredOn(today)) {
				findings.add(new Finding(Issue.EXPIRED, certificate.supplier(), certificate));
			}
		}
		return findings;
	}

	private static List<Finding> missingSuppliersOf(List<NodeRef> suppliers, List<Certificate> valid) {
		List<Finding> findings = new ArrayList<>();
		for (NodeRef supplier : suppliers) {
			boolean covered = valid.stream().anyMatch(certificate -> Objects.equals(certificate.supplier(), supplier));
			if (!covered) {
				findings.add(new Finding(Issue.MISSING_FOR_SUPPLIER, supplier, null));
			}
		}
		return findings;
	}
}
