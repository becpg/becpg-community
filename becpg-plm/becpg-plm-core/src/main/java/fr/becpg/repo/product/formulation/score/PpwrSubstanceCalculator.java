/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import fr.becpg.repo.product.data.productList.LabelClaimListDataItem;

/**
 * Checks packaging compliance with the PPWR substances of concern requirements (regulation
 * (EU) 2025/40, article 5) based on supplier declarations carried as packaging claims.
 *
 * <p>Each packaging is evaluated against the claims applicable to its scope (every packaging,
 * plus contact-only claims when at least one element of the packaging touches the product).
 * The overall score class is {@value #CLASS_FAILING} if any checked pair is explicitly
 * {@link Status#REFUSED}, {@value #CLASS_COMPLIANT} when at least one pair was checked and
 * none is refused, and absent otherwise.</p>
 *
 * @author matthieu
 */
public final class PpwrSubstanceCalculator {

	/** Score class when at least one pair was checked and none is refused */
	public static final String CLASS_COMPLIANT = "OK";

	/** Score class when at least one pair is explicitly refused */
	public static final String CLASS_FAILING = "KO";

	/**
	 * Compliance status of one claim on one packaging.
	 *
	 * <p>Mapping from {@link LabelClaimListDataItem#getLabelClaimValue()}:</p>
	 * <ul>
	 * <li>{@link LabelClaimListDataItem#VALUE_TRUE} ({@code "true"}) and
	 * {@link LabelClaimListDataItem#VALUE_CERTIFIED} ({@code "certified"}) map to
	 * {@link #DECLARED};</li>
	 * <li>{@link LabelClaimListDataItem#VALUE_FALSE} ({@code "false"}) maps to
	 * {@link #REFUSED};</li>
	 * <li>missing line, {@code null}, {@link LabelClaimListDataItem#VALUE_EMPTY} ({@code ""}),
	 * {@link LabelClaimListDataItem#VALUE_NA} ({@code "na"}),
	 * {@link LabelClaimListDataItem#VALUE_SUITABLE} ({@code "suitable"}), and any other value
	 * map to {@link #NOT_STATED}.</li>
	 * </ul>
	 */
	public enum Status {
		/** The supplier declaration explicitly claims compliance */
		DECLARED,
		/** The supplier declaration explicitly states non-compliance */
		REFUSED,
		/** No declaration, empty value, not applicable, or unconfirmed value */
		NOT_STATED
	}

	/**
	 * One packaging of a product as seen by the substance check.
	 *
	 * @param id stable identifier of the packaging
	 * @param name display name of the packaging
	 * @param foodContact {@code true} when at least one element of the packaging touches the product
	 * @param claimValues raw claim values ({@code bcpg:lclClaimValue}) keyed by claim code
	 */
	public record Packaging(String id, String name, boolean foodContact, Map<String, String> claimValues) {
	}

	/**
	 * Verdict for one checked {@code (packaging, claim)} pair.
	 *
	 * @param packagingId identifier of the checked packaging
	 * @param packagingName display name of the checked packaging
	 * @param claimCode code of the checked claim
	 * @param status compliance status of the pair
	 */
	public record Verdict(String packagingId, String packagingName, String claimCode, Status status) {
	}

	private final PpwrSubstanceTable table;

	/**
	 * Creates a calculator backed by the given threshold table.
	 *
	 * @param table the claim rules per packaging scope
	 */
	public PpwrSubstanceCalculator(PpwrSubstanceTable table) {
		this.table = table;
	}

	/**
	 * Evaluates every applicable claim on every packaging, preserving packaging and table order.
	 *
	 * @param packagings the distinct packagings of the product
	 * @return one verdict per checked {@code (packaging, claim)} pair
	 */
	public List<Verdict> verdictsOf(List<Packaging> packagings) {
		if ((table == null) || table.isEmpty() || (packagings == null) || packagings.isEmpty()) {
			return List.of();
		}
		List<Verdict> verdicts = new ArrayList<>();
		for (Packaging packaging : packagings) {
			if (packaging != null) {
				addVerdicts(packaging, verdicts);
			}
		}
		return verdicts;
	}

	/**
	 * Maps a raw {@code bcpg:lclClaimValue} string to its compliance {@link Status}.
	 *
	 * <ul>
	 * <li>{@link LabelClaimListDataItem#VALUE_TRUE} ({@code "true"}) and
	 * {@link LabelClaimListDataItem#VALUE_CERTIFIED} ({@code "certified"}) yield
	 * {@link Status#DECLARED};</li>
	 * <li>{@link LabelClaimListDataItem#VALUE_FALSE} ({@code "false"}) yields
	 * {@link Status#REFUSED};</li>
	 * <li>{@code null}, {@link LabelClaimListDataItem#VALUE_EMPTY} ({@code ""}),
	 * {@link LabelClaimListDataItem#VALUE_NA} ({@code "na"}),
	 * {@link LabelClaimListDataItem#VALUE_SUITABLE} ({@code "suitable"}), and any other value
	 * yield {@link Status#NOT_STATED}.</li>
	 * </ul>
	 *
	 * @param rawValue the raw claim value, may be {@code null}
	 * @return the corresponding status, never {@code null}
	 */
	public static Status statusOf(String rawValue) {
		if (rawValue == null) {
			return Status.NOT_STATED;
		}
		String normalized = rawValue.trim();
		if (LabelClaimListDataItem.VALUE_TRUE.equals(normalized) || LabelClaimListDataItem.VALUE_CERTIFIED.equals(normalized)) {
			return Status.DECLARED;
		}
		if (LabelClaimListDataItem.VALUE_FALSE.equals(normalized)) {
			return Status.REFUSED;
		}
		return Status.NOT_STATED;
	}

	/**
	 * Resolves the precedence when the same claim code appears more than once on a packaging:
	 * an explicit {@link Status#REFUSED} takes precedence over {@link Status#DECLARED}, which
	 * takes precedence over {@link Status#NOT_STATED}.
	 *
	 * @param existing the currently recorded raw value, may be {@code null}
	 * @param incoming the new raw value, may be {@code null}
	 * @return the raw value that should be retained
	 */
	public static String mergeClaimValue(String existing, String incoming) {
		Status existingStatus = statusOf(existing);
		Status incomingStatus = statusOf(incoming);
		if (incomingStatus == Status.REFUSED) {
			return incoming;
		}
		if ((existingStatus == Status.NOT_STATED) && (incomingStatus == Status.DECLARED)) {
			return incoming;
		}
		return existing;
	}

	/**
	 * Computes the overall score class from the list of verdicts: {@value #CLASS_FAILING} if any
	 * verdict is {@link Status#REFUSED}, {@value #CLASS_COMPLIANT} when at least one verdict was
	 * produced and none is refused, and empty when no pair was checked.
	 *
	 * @param verdicts the checked pairs
	 * @return the score class, or empty when no pair was checked
	 */
	public static Optional<String> scoreClassOf(List<Verdict> verdicts) {
		if ((verdicts == null) || verdicts.isEmpty()) {
			return Optional.empty();
		}
		return countRefused(verdicts) > 0 ? Optional.of(CLASS_FAILING) : Optional.of(CLASS_COMPLIANT);
	}

	/**
	 * Counts the number of {@link Status#REFUSED} verdicts.
	 *
	 * @param verdicts the checked pairs
	 * @return count of refused pairs
	 */
	public static int countRefused(List<Verdict> verdicts) {
		if (verdicts == null) {
			return 0;
		}
		int refused = 0;
		for (Verdict verdict : verdicts) {
			if (verdict.status() == Status.REFUSED) {
				refused++;
			}
		}
		return refused;
	}

	private void addVerdicts(Packaging packaging, List<Verdict> verdicts) {
		Map<String, String> claimValues = packaging.claimValues();
		for (String claimCode : table.claimsFor(packaging.foodContact())) {
			String rawValue = claimValues != null ? claimValues.get(claimCode) : null;
			verdicts.add(new Verdict(packaging.id(), packaging.name(), claimCode, statusOf(rawValue)));
		}
	}
}
