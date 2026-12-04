/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Packaging substance compliance rules under the PPWR, regulation (EU) 2025/40 (article 5),
 * read from the thresholds of the score definition so that a revised list of restricted
 * substances is a changed line and never a new release.
 *
 * <p>Each threshold row names a claim code in {@code bcpg:stlNutCode} and its scope in
 * {@code bcpg:stlCategory}:</p>
 * <ul>
 * <li>{@value #CATEGORY_ALL_PACKAGINGS}: claim checked on every packaging of the product,
 * across all packaging levels;</li>
 * <li>{@value #CATEGORY_CONTACT_ONLY}: claim checked only on packagings having at least one
 * element in contact with the product.</li>
 * </ul>
 * <p>An optional human-readable label may be provided in {@code bcpg:stlResult} and serves as
 * a fallback when no packaging carries a reference to the claim characteristic.</p>
 *
 * @author matthieu
 */
public final class PpwrSubstanceTable {

	/** Category of claims checked on every packaging of the product, all levels included */
	public static final String CATEGORY_ALL_PACKAGINGS = "allPackagings";

	/** Category of claims checked only on packagings with at least one element in food contact */
	public static final String CATEGORY_CONTACT_ONLY = "contactOnly";

	private final Set<String> allPackagingsClaims = new LinkedHashSet<>();

	private final Set<String> contactOnlyClaims = new LinkedHashSet<>();

	private final Map<String, String> labels = new LinkedHashMap<>();

	private PpwrSubstanceTable() {
		// Built by its factory
	}

	/**
	 * Reads the substance claim rules from the thresholds of a score definition.
	 *
	 * @param definition the definition of the score, may be {@code null}
	 * @return its table, empty when the definition holds no matching threshold
	 */
	public static PpwrSubstanceTable of(ScoreDefinitionItem definition) {
		PpwrSubstanceTable table = new PpwrSubstanceTable();
		if ((definition != null) && (definition.getThresholdList() != null)) {
			for (ScoreThresholdListDataItem threshold : definition.getThresholdList()) {
				if (threshold != null) {
					table.read(threshold);
				}
			}
		}
		return table;
	}

	/**
	 * Returns the claim codes applicable to a packaging depending on whether it has at least one
	 * element in contact with the product. Preserves threshold order without duplicates.
	 *
	 * @param foodContact {@code true} when at least one element of the packaging touches the product
	 * @return ordered, unmodifiable list of applicable claim codes
	 */
	public List<String> claimsFor(boolean foodContact) {
		if (!foodContact) {
			return List.copyOf(allPackagingsClaims);
		}
		Set<String> applicable = new LinkedHashSet<>(allPackagingsClaims);
		applicable.addAll(contactOnlyClaims);
		return List.copyOf(applicable);
	}

	/**
	 * Returns the claim codes configured for every packaging.
	 *
	 * @return ordered, unmodifiable list of claim codes
	 */
	public List<String> allPackagingsClaims() {
		return List.copyOf(allPackagingsClaims);
	}

	/**
	 * Returns the claim codes configured only for packagings in contact with the product.
	 *
	 * @return ordered, unmodifiable list of claim codes
	 */
	public List<String> contactOnlyClaims() {
		return List.copyOf(contactOnlyClaims);
	}

	/**
	 * Returns the optional description carried by the threshold row for a claim code.
	 *
	 * @param claimCode the claim code, may be {@code null}
	 * @return the trimmed label from {@code bcpg:stlResult}, empty when none was configured
	 */
	public Optional<String> labelOf(String claimCode) {
		if (claimCode == null) {
			return Optional.empty();
		}
		return Optional.ofNullable(labels.get(claimCode));
	}

	/**
	 * Indicates whether the table defines no substance claim rules.
	 *
	 * @return {@code true} when both scopes are empty
	 */
	public boolean isEmpty() {
		return allPackagingsClaims.isEmpty() && contactOnlyClaims.isEmpty();
	}

	private void read(ScoreThresholdListDataItem threshold) {
		String category = trim(threshold.getCategory());
		String code = trim(threshold.getNutCode());
		if (code == null) {
			return;
		}
		if (CATEGORY_ALL_PACKAGINGS.equals(category)) {
			allPackagingsClaims.add(code);
			recordLabel(code, threshold.getResult());
		} else if (CATEGORY_CONTACT_ONLY.equals(category)) {
			contactOnlyClaims.add(code);
			recordLabel(code, threshold.getResult());
		}
	}

	private void recordLabel(String code, String result) {
		String label = trim(result);
		if (label != null) {
			labels.putIfAbsent(code, label);
		}
	}

	private String trim(String value) {
		return (value == null) || value.isBlank() ? null : value.trim();
	}
}
