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
 * minimum share of recycled plastic, in percent, of an element touching the product (2030);</li>
 * <li>{@value #CATEGORY_OTHER_RATE}: the criterion code is a material code, the points the
 * minimum share of an element that does not touch the product (2030);</li>
 * <li>{@value #CATEGORY_CONTACT_RATE_2040} and {@value #CATEGORY_OTHER_RATE_2040}: same rates for
 * the 2040 horizon, shown for information only;</li>
 * <li>{@value #CATEGORY_BEVERAGE_CONTAINER_TYPE}: the criterion code is a GS1 packaging type code
 * identifying a single-use beverage bottle (e.g. {@code BO});</li>
 * <li>{@value #CATEGORY_BEVERAGE_MAX_VOLUME}: the points are the maximum net volume of a beverage
 * bottle, in litres;</li>
 * <li>{@value #CATEGORY_BEVERAGE_RATE} and {@value #CATEGORY_BEVERAGE_RATE_2040}: the points are
 * the minimum share of recycled plastic of a single-use plastic beverage bottle for 2030 and 2040;</li>
 * <li>{@value #CATEGORY_EXEMPT_USAGE}: the criterion code is the code of a regulatory usage
 * (medicines, medical devices, food for special medical purposes) exempting the elements in
 * contact with the product;</li>
 * <li>{@value #CATEGORY_SMALL_PART}: the points are the share, in percent of the mass of its
 * packaging unit, under which an element is exempt.</li>
 * </ul>
 * A material with no 2030 rate line is not a plastic for this rule and carries no obligation.
 *
 * @author matthieu
 */
public final class PpwrRecycledContentTable {

	/** Category of the lines giving the minimum rate of an element in contact with the product */
	public static final String CATEGORY_CONTACT_RATE = "contactRate";

	/** Category of the lines giving the minimum rate of an element not in contact with the product */
	public static final String CATEGORY_OTHER_RATE = "otherRate";

	/** Category of the lines giving the 2040 minimum rate of an element in contact with the product */
	public static final String CATEGORY_CONTACT_RATE_2040 = "contactRate2040";

	/** Category of the lines giving the 2040 minimum rate of an element not in contact with the product */
	public static final String CATEGORY_OTHER_RATE_2040 = "otherRate2040";

	/** Category of the lines naming a GS1 packaging type code of a beverage bottle */
	public static final String CATEGORY_BEVERAGE_CONTAINER_TYPE = "beverageContainerType";

	/** Category of the line giving the maximum net volume of a beverage bottle, in litres */
	public static final String CATEGORY_BEVERAGE_MAX_VOLUME = "beverageMaxVolume";

	/** Category of the line giving the 2030 minimum rate of a single-use plastic beverage bottle */
	public static final String CATEGORY_BEVERAGE_RATE = "beverageRate";

	/** Category of the line giving the 2040 minimum rate of a single-use plastic beverage bottle */
	public static final String CATEGORY_BEVERAGE_RATE_2040 = "beverageRate2040";

	/** Category of the lines naming a regulatory usage that exempts the elements in contact */
	public static final String CATEGORY_EXEMPT_USAGE = "exemptUsage";

	/** Category of the line giving the share of the packaging unit under which an element is exempt */
	public static final String CATEGORY_SMALL_PART = "smallPart";

	private final Map<String, Double> contactRates = new HashMap<>();

	private final Map<String, Double> otherRates = new HashMap<>();

	private final Map<String, Double> contactRates2040 = new HashMap<>();

	private final Map<String, Double> otherRates2040 = new HashMap<>();

	private final Set<String> beverageContainerTypes = new HashSet<>();

	private final Set<String> exemptUsages = new HashSet<>();

	private Double beverageMaxVolume;

	private Double beverageRate;

	private Double beverageRate2040;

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
	 * Whether a material is a plastic regulated by this table.
	 *
	 * @param materialCode the code of the material, may be {@code null}
	 * @return {@code true} when the table states at least one 2030 rate for it
	 */
	public boolean isPlastic(String materialCode) {
		return (materialCode != null) && (contactRates.containsKey(materialCode) || otherRates.containsKey(materialCode));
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
	 * 2040 minimum share of recycled plastic an element of a material will have to hold, for
	 * information only.
	 *
	 * @param materialCode the code of the material, may be {@code null}
	 * @param foodContact whether the element touches the product
	 * @return the 2040 minimum rate in percent, empty when the table holds no 2040 rate of that
	 *         family for the material
	 */
	public Optional<Double> minimumRate2040Of(String materialCode, boolean foodContact) {
		if (materialCode == null) {
			return Optional.empty();
		}
		return Optional.ofNullable(foodContact ? contactRates2040.get(materialCode) : otherRates2040.get(materialCode));
	}

	/**
	 * Whether a GS1 packaging type code identifies a single-use beverage bottle container.
	 *
	 * @param packagingTypeCode the GS1 packaging type code, may be {@code null}
	 * @return {@code true} when listed under {@value #CATEGORY_BEVERAGE_CONTAINER_TYPE}
	 */
	public boolean isBeverageContainerType(String packagingTypeCode) {
		return (packagingTypeCode != null) && beverageContainerTypes.contains(packagingTypeCode);
	}

	/**
	 * Maximum net volume of a single-use beverage bottle, in litres.
	 *
	 * @return the maximum volume in litres, empty when not configured
	 */
	public Optional<Double> beverageMaxVolume() {
		return Optional.ofNullable(beverageMaxVolume);
	}

	/**
	 * 2030 minimum share of recycled plastic of a single-use plastic beverage bottle, in percent.
	 *
	 * @return the minimum rate in percent, empty when not configured
	 */
	public Optional<Double> beverageRate() {
		return Optional.ofNullable(beverageRate);
	}

	/**
	 * 2040 minimum share of recycled plastic of a single-use plastic beverage bottle, in percent.
	 *
	 * @return the 2040 minimum rate in percent, empty when not configured
	 */
	public Optional<Double> beverageRate2040() {
		return Optional.ofNullable(beverageRate2040);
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
		if (readCodeList(category, code)) {
			return;
		}
		if (threshold.getPoints() != null) {
			readAmount(category, code, threshold.getPoints());
		}
	}

	private boolean readCodeList(String category, String code) {
		if (code == null) {
			return false;
		}
		if (CATEGORY_EXEMPT_USAGE.equals(category)) {
			exemptUsages.add(code);
			return true;
		}
		if (CATEGORY_BEVERAGE_CONTAINER_TYPE.equals(category)) {
			beverageContainerTypes.add(code);
			return true;
		}
		return false;
	}

	private void readAmount(String category, String code, double points) {
		if (CATEGORY_SMALL_PART.equals(category)) {
			smallPartShare = points;
		} else if (CATEGORY_BEVERAGE_MAX_VOLUME.equals(category)) {
			beverageMaxVolume = points;
		} else if (CATEGORY_BEVERAGE_RATE.equals(category)) {
			beverageRate = points;
		} else if (CATEGORY_BEVERAGE_RATE_2040.equals(category)) {
			beverageRate2040 = points;
		} else if (code != null) {
			readRate(category, code, points);
		}
	}

	private void readRate(String category, String code, double points) {
		if (CATEGORY_CONTACT_RATE.equals(category)) {
			contactRates.put(code, points);
		} else if (CATEGORY_OTHER_RATE.equals(category)) {
			otherRates.put(code, points);
		} else if (CATEGORY_CONTACT_RATE_2040.equals(category)) {
			contactRates2040.put(code, points);
		} else if (CATEGORY_OTHER_RATE_2040.equals(category)) {
			otherRates2040.put(code, points);
		}
	}

	private String trim(String value) {
		return (value == null) || value.isBlank() ? null : value.trim();
	}
}
