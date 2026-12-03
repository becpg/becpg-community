/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Minimum recycled content of the plastic packaging under the PPWR, regulation (EU) 2025/40,
 * read from the thresholds of the definition of the score so that a revised rate is a changed
 * line and never a new release. A line belongs to the family its category names:
 * <ul>
 * <li>{@value #CATEGORY_CONTACT_RATE}: the criterion code is a material code, the points the
 * minimum share of recycled plastic, in percent, of an element touching the product;</li>
 * <li>{@value #CATEGORY_OTHER_RATE}: the criterion code is a material code, the points the
 * minimum share of an element that does not touch the product;</li>
 * <li>{@value #CATEGORY_EXEMPT_USAGE}: the criterion code is the code of a regulatory usage
 * (medicines, medical devices, food for special medical purposes) exempting the elements in
 * contact with the product;</li>
 * <li>{@value #CATEGORY_SMALL_PART}: the points are the share, in percent of the mass of its
 * packaging unit, under which an element is exempt.</li>
 * </ul>
 * A material with no rate line is not a plastic for this rule and carries no obligation.
 *
 * @author matthieu
 */
public final class PpwrRecycledContentTable {

	/** Category of the lines giving the minimum rate of an element in contact with the product */
	public static final String CATEGORY_CONTACT_RATE = "contactRate";

	/** Category of the lines giving the minimum rate of an element not in contact with the product */
	public static final String CATEGORY_OTHER_RATE = "otherRate";

	/** Category of the lines naming a regulatory usage that exempts the elements in contact */
	public static final String CATEGORY_EXEMPT_USAGE = "exemptUsage";

	/** Category of the line giving the share of the packaging unit under which an element is exempt */
	public static final String CATEGORY_SMALL_PART = "smallPart";

	private final Map<String, Double> contactRates = new HashMap<>();

	private final Map<String, Double> otherRates = new HashMap<>();

	private final Set<String> exemptUsages = new HashSet<>();

	private double smallPartShare = 0d;

	private PpwrRecycledContentTable() {
		// Built by its factory
	}

	/**
	 * Reads the minimum rates and the exemptions from the thresholds of a score definition.
	 *
	 * @param definition the definition of the score
	 * @return its table, empty when the definition holds no threshold
	 */
	public static PpwrRecycledContentTable of(ScoreDefinitionItem definition) {
		PpwrRecycledContentTable table = new PpwrRecycledContentTable();
		if (definition.getThresholdList() != null) {
			for (ScoreThresholdListDataItem threshold : definition.getThresholdList()) {
				table.read(threshold);
			}
		}
		return table;
	}

	/**
	 * Minimum share of recycled plastic an element of a material must hold.
	 *
	 * @param materialCode the code of the material, may be {@code null}
	 * @param foodContact whether the element touches the product
	 * @return the minimum rate in percent, empty when the table holds no rate of that family
	 *         for the material
	 */
	public Optional<Double> minimumRateOf(String materialCode, boolean foodContact) {
		if (materialCode == null) {
			return Optional.empty();
		}
		return Optional.ofNullable(foodContact ? contactRates.get(materialCode) : otherRates.get(materialCode));
	}

	/**
	 * Whether one of the regulatory usages of a product exempts its elements in contact.
	 *
	 * @param usageCodes the codes of the regulatory usages of the product
	 * @return {@code true} when one of them is listed as exempting
	 */
	public boolean exempts(Collection<String> usageCodes) {
		for (String usageCode : usageCodes) {
			if (exemptUsages.contains(usageCode)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * @return the share, in percent of the mass of its packaging unit, under which an element
	 *         is exempt, zero when the table grants no such exemption
	 */
	public double smallPartShare() {
		return smallPartShare;
	}

	private void read(ScoreThresholdListDataItem threshold) {
		String category = threshold.getCategory();
		String code = trim(threshold.getNutCode());
		if (CATEGORY_EXEMPT_USAGE.equals(category) && (code != null)) {
			exemptUsages.add(code);
		} else if (threshold.getPoints() != null) {
			readAmount(category, code, threshold.getPoints());
		}
	}

	private void readAmount(String category, String code, double points) {
		if (CATEGORY_SMALL_PART.equals(category)) {
			smallPartShare = points;
		} else if (code != null) {
			readRate(category, code, points);
		}
	}

	private void readRate(String category, String code, double points) {
		if (CATEGORY_CONTACT_RATE.equals(category)) {
			contactRates.put(code, points);
		} else if (CATEGORY_OTHER_RATE.equals(category)) {
			otherRates.put(code, points);
		}
	}

	private String trim(String value) {
		return (value == null) || value.isBlank() ? null : value.trim();
	}
}
