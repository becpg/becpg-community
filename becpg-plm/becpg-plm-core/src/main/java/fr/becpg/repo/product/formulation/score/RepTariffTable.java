/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Tariff of the packaging eco-organisation for one year, read from the thresholds of the
 * definition of the score so that a new year is a new set of lines and never a new release.
 * A line belongs to the family its category names:
 * <ul>
 * <li>{@value #CATEGORY_DEFAULT_SECTOR}: the criterion code is the sector of the company, applied to the
 * products that choose no sector of their own;</li>
 * <li>{@value #CATEGORY_SECTOR_UNIT}: the criterion code is a sector, the points its
 * contribution per consumer sales unit, in euro;</li>
 * <li>{@value #CATEGORY_UNIT_STEP}: between the lower bound (excluded) and the upper bound
 * (included), each further packaging unit adds the points to the coefficient of the sector
 * contribution, which starts at 1;</li>
 * <li>{@value #CATEGORY_LIGHT_UNIT}: a packaging unit lighter than the upper bound, in grams,
 * is counted apart, for the points as a share of the sector contribution;</li>
 * <li>{@value #CATEGORY_REUSE}: the points are the reuse contribution per sales unit, in euro;</li>
 * <li>{@value #CATEGORY_RECYCLED_PREMIUM}: the criterion code is a material category, the
 * points the premium per kilo of recycled material it holds, in euro;</li>
 * <li>{@value #CATEGORY_RECYCLED_ORIGIN}: the criterion code is an origin of the recycled
 * material ({@code Household}, {@code OtherStreams}, {@code NotEligible}), the points the premium
 * per kilo of recycled material of that origin, in euro; it replaces the premium of the category
 * for the recycled material whose origin is stated (see {@link #declaredOriginPremiumFactorOf(String, Map)}
 * for the scheme where an unstated origin earns nothing);</li>
 * <li>{@value #CATEGORY_REUSABLE}: the points are the reduction, in percent, of the weight
 * contribution of a reusable packaging put on the market for the first time;</li>
 * <li>{@value #CATEGORY_PREMIUM_MIN_RATE}: the criterion code is a material category, the
 * result the Citeo sector to which the minimum applies (empty for every sector), and the points
 * the minimum recycled share in percent deducted from the eligible weight when that category is
 * the product's main packaging material;</li>
 * <li>{@value #CATEGORY_RECYCLED_DISCOUNT}: the criterion code is a material category, the
 * lower bound the minimum recycled share of that category in percent, and the points the
 * discount in percent on its weight contribution (paper-carton: 10 % from 50 % of recycled fibres);</li>
 * <li>{@value #CATEGORY_BONUS}: the criterion code is a bonus criterion, the result its
 * family and the points its rate in percent;</li>
 * <li>{@value #CATEGORY_MALUS}: the criterion code is a malus criterion, the points its rate
 * in percent, and the result its group (e.g. {@code m10}, {@code m50}, {@code m100}) optionally
 * followed by {@value #RESULT_SEPARATOR}{@value #RESULT_NO_PREMIUM} when the malus is not
 * cumulable with the recycled material premium;</li>
 * <li>any other category: the criterion code is a material category, the points its tariff
 * per kilo, in euro.</li>
 * </ul>
 *
 * @author matthieu
 */
public final class RepTariffTable {

	/** Category of the line naming the sector of the company */
	public static final String CATEGORY_DEFAULT_SECTOR = "defaultSector";

	/** Category of the lines giving the contribution per sales unit of a sector */
	public static final String CATEGORY_SECTOR_UNIT = "sectorUnit";

	/** Category of the lines giving what each further packaging unit adds to the coefficient */
	public static final String CATEGORY_UNIT_STEP = "unitStep";

	/** Category of the line describing the packaging units counted apart for their low weight */
	public static final String CATEGORY_LIGHT_UNIT = "lightUnit";

	/** Category of the line giving the reuse contribution per sales unit */
	public static final String CATEGORY_REUSE = "reuse";

	/** Category of the lines giving the premium per kilo of recycled material */
	public static final String CATEGORY_RECYCLED_PREMIUM = "recycledPremium";

	/** Category of the lines giving the premium per kilo of recycled material by origin of that material */
	public static final String CATEGORY_RECYCLED_ORIGIN = "recycledOrigin";

	/** Category of the line giving the reduction granted to a new reusable packaging */
	public static final String CATEGORY_REUSABLE = "reusable";

	/** Category of the lines giving the minimum recycled share, in percent, required for the recycled premium */
	public static final String CATEGORY_PREMIUM_MIN_RATE = "premiumMinRate";

	/** Category of the lines giving the discount on the weight contribution of a category holding enough recycled material */
	public static final String CATEGORY_RECYCLED_DISCOUNT = "recycledDiscount";

	/** Category of the lines giving a percentage bonus criterion */
	public static final String CATEGORY_BONUS = "bonus";

	/** Category of the lines giving a percentage malus criterion */
	public static final String CATEGORY_MALUS = "malus";

	/** Result value flagging a malus that is not cumulable with the recycled material premium */
	public static final String RESULT_NO_PREMIUM = "noPremium";

	/** Separator between a malus group and flags in the result field */
	public static final String RESULT_SEPARATOR = "|";

	private static final Pattern RESULT_SEPARATOR_PATTERN = Pattern.compile(Pattern.quote(RESULT_SEPARATOR));

	/**
	 * Minimum recycled share rule for the recycled material premium.
	 *
	 * @param category the material category code
	 * @param sector the Citeo sector to which the minimum applies, or {@code null} for every sector
	 * @param rate the minimum recycled share, in percent
	 */
	public record PremiumMinRate(String category, String sector, double rate) {

		/**
		 * Checks whether this minimum rate applies to a company sector.
		 *
		 * @param companySector the Citeo sector of the company, may be {@code null}
		 * @return {@code true} when the rule specifies no sector or matches the company sector
		 */
		public boolean appliesToSector(String companySector) {
			return (sector == null) || sector.equals(companySector);
		}
	}

	/**
	 * Discount on the weight contribution of a category holding enough recycled material.
	 *
	 * @param rate the discount, in percent
	 * @param minRecycledShare the minimum recycled share of the category, in percent
	 */
	public record RecycledDiscount(double rate, double minRecycledShare) {

		/**
		 * @param weight the weight of the category, in grams
		 * @param recycledWeight the weight of recycled material in it, in grams
		 * @return {@code true} when the recycled share reaches the minimum of the discount
		 */
		public boolean appliesTo(double weight, double recycledWeight) {
			return (weight > 0d) && ((recycledWeight * 100d) >= (minRecycledShare * weight));
		}
	}

	/**
	 * Percentage bonus criterion of the tariff.
	 *
	 * @param code the criterion code
	 * @param family the bonus family (at most one bonus applies per family), may be {@code null}
	 * @param rate the bonus rate, in percent
	 */
	public record Bonus(String code, String family, double rate) {
	}

	/**
	 * Percentage malus criterion of the tariff.
	 *
	 * @param code the criterion code
	 * @param group the malus group (at most one malus applies per group), may be {@code null}
	 * @param rate the malus rate, in percent
	 * @param cancelsPremium {@code true} when this malus is not cumulable with the recycled material premium
	 */
	public record Malus(String code, String group, double rate, boolean cancelsPremium) {
	}

	/**
	 * What each further packaging unit adds to the coefficient, over a range of unit counts.
	 *
	 * @param from the count the range starts after
	 * @param to the last count of the range, {@code null} when it never ends
	 * @param increment what each unit of the range adds
	 */
	public record UnitStep(double from, Double to, double increment) {

		/**
		 * @param units a number of packaging units
		 * @return what the units falling in the range add to the coefficient
		 */
		public double incrementFor(int units) {
			double last = to != null ? Math.min(units, to) : units;
			return Math.max(0d, last - from) * increment;
		}
	}

	private final Map<String, ScoreThresholdListDataItem> weightTariffs = new HashMap<>();

	private final Map<String, Double> sectorUnits = new HashMap<>();

	private final Map<String, Double> recycledPremiums = new HashMap<>();

	private final Map<String, Double> recycledOriginPremiums = new HashMap<>();

	private final Map<String, PremiumMinRate> premiumMinRates = new HashMap<>();

	private final Map<String, RecycledDiscount> recycledDiscounts = new HashMap<>();

	private final Map<String, Bonus> bonuses = new HashMap<>();

	private final Map<String, Malus> maluses = new HashMap<>();

	private final List<UnitStep> unitSteps = new ArrayList<>();

	private String defaultSector;

	private double reuse = 0d;

	private double lightUnitWeight = 0d;

	private double lightUnitShare = 0d;

	private double reusableRate = 0d;

	private RepTariffTable() {
		// Built by its factory
	}

	/**
	 * Reads the tariff from the thresholds of a score definition.
	 *
	 * @param definition the definition of the score
	 * @return its tariff, empty when the definition holds no threshold
	 */
	public static RepTariffTable of(ScoreDefinitionItem definition) {
		RepTariffTable table = new RepTariffTable();
		if (definition.getThresholdList() != null) {
			for (ScoreThresholdListDataItem threshold : definition.getThresholdList()) {
				table.read(threshold);
			}
		}
		return table;
	}

	/**
	 * @param category a material category
	 * @return the line giving its tariff per kilo, empty when the tariff knows no such category
	 */
	public Optional<ScoreThresholdListDataItem> weightTariffOf(String category) {
		return Optional.ofNullable(weightTariffs.get(category));
	}

	/**
	 * @return the Citeo sector of the company, or {@code null} when none is declared
	 */
	public String defaultSector() {
		return defaultSector;
	}

	/**
	 * Citeo sector a product is declared in: the one chosen on the product, or else the sector of the company.
	 *
	 * @param productSector the sector chosen on the product, may be {@code null} or blank
	 * @return the sector to tariff the product with, {@code null} when neither is declared
	 */
	public String sectorOf(String productSector) {
		String chosen = trim(productSector);
		return chosen != null ? chosen : defaultSector;
	}

	/**
	 * @return the contribution per sales unit of the sector of the company, zero when the
	 *         tariff names no sector or does not know it
	 */
	public double sectorUnit() {
		return sectorUnit(defaultSector);
	}

	/**
	 * @param sector a Citeo sector, may be {@code null}
	 * @return the contribution per sales unit of that sector, zero when the tariff does not know it
	 */
	public double sectorUnit(String sector) {
		return sector == null ? 0d : sectorUnits.getOrDefault(sector, 0d);
	}

	/**
	 * Coefficient applied to the sector contribution for a number of packaging units.
	 *
	 * @param units the number of packaging units, at least one
	 * @return the coefficient, 1 for one unit
	 */
	public double coefficientFor(int units) {
		double coefficient = 1d;
		for (UnitStep step : unitSteps) {
			coefficient += step.incrementFor(units);
		}
		return coefficient;
	}

	/**
	 * @return the reuse contribution per sales unit, in euro
	 */
	public double reuse() {
		return reuse;
	}

	/**
	 * @return the weight in grams under which a packaging unit is counted apart, zero when
	 *         the tariff makes no such difference
	 */
	public double lightUnitWeight() {
		return lightUnitWeight;
	}

	/**
	 * @return the share of the sector contribution each light packaging unit costs
	 */
	public double lightUnitShare() {
		return lightUnitShare;
	}

	/**
	 * @param category a material category
	 * @return the premium per kilo of recycled material of that category, zero without premium
	 */
	public double recycledPremiumOf(String category) {
		return recycledPremiums.getOrDefault(category, 0d);
	}

	/**
	 * @param origin an origin of recycled material, may be {@code null}
	 * @return the premium per kilo of recycled material of that origin, empty when the tariff states none
	 */
	public Optional<Double> recycledOriginPremiumOf(String origin) {
		return origin == null ? Optional.empty() : Optional.ofNullable(recycledOriginPremiums.get(origin));
	}

	/**
	 * Share of the premium of a category that its recycled material earns, given the origin of that
	 * material: {@code 1} when every origin earns the premium of the category, less when part of it comes
	 * from a stream the tariff rewards less, {@code 0} when none of it is eligible.
	 *
	 * @param category a material category
	 * @param recycledWeightByOrigin the weight of recycled material of each origin, {@code null} for an unstated origin
	 * @return the factor to apply to the premium of the category
	 */
	public double premiumFactorOf(String category, Map<String, Double> recycledWeightByOrigin) {
		double categoryPremium = recycledPremiumOf(category);
		double weight = 0d;
		double earned = 0d;
		for (Map.Entry<String, Double> entry : recycledWeightByOrigin.entrySet()) {
			weight += entry.getValue();
			earned += entry.getValue() * recycledOriginPremiumOf(entry.getKey()).orElse(categoryPremium);
		}
		if ((categoryPremium <= 0d) || (weight <= 0d)) {
			return 1d;
		}
		return earned / (weight * categoryPremium);
	}

	/**
	 * Share of the premium of a category that its recycled material earns when only a declared origin earns
	 * a premium: recycled material whose origin is not stated earns nothing, and a stated origin the tariff
	 * does not list earns the premium of the category.
	 *
	 * @param category a material category
	 * @param recycledWeightByOrigin the weight of recycled material of each origin, {@code null} for an unstated origin
	 * @return the factor to apply to the premium of the category, {@code 0} when no origin is stated
	 */
	public double declaredOriginPremiumFactorOf(String category, Map<String, Double> recycledWeightByOrigin) {
		double categoryPremium = recycledPremiumOf(category);
		double weight = 0d;
		double earned = 0d;
		for (Map.Entry<String, Double> entry : recycledWeightByOrigin.entrySet()) {
			weight += entry.getValue();
			if ((entry.getKey() != null) && !entry.getKey().isBlank()) {
				earned += entry.getValue() * recycledOriginPremiumOf(entry.getKey()).orElse(categoryPremium);
			}
		}
		if ((categoryPremium <= 0d) || (weight <= 0d)) {
			return 0d;
		}
		return earned / (weight * categoryPremium);
	}

	/**
	 * @return the reduction, in percent, of the weight contribution of a new reusable packaging
	 */
	public double reusableRate() {
		return reusableRate;
	}

	/**
	 * Minimum recycled share, in percent, applicable to a material category for the company's
	 * current sector.
	 *
	 * @param category a material category
	 * @return the minimum recycled share in percent, zero when the tariff states no floor for
	 *         that category and sector
	 */
	public double premiumMinRateOf(String category) {
		return premiumMinRateOf(category, defaultSector);
	}

	/**
	 * Minimum recycled share, in percent, applicable to a material category in a Citeo sector.
	 *
	 * @param category a material category
	 * @param sector the Citeo sector of the product, may be {@code null}
	 * @return the minimum recycled share in percent, zero when the tariff states no floor for
	 *         that category and sector
	 */
	public double premiumMinRateOf(String category, String sector) {
		if (category == null) {
			return 0d;
		}
		PremiumMinRate rule = premiumMinRates.get(category);
		return (rule != null) && rule.appliesToSector(sector) ? rule.rate() : 0d;
	}

	/**
	 * @param category a material category
	 * @return the parsed minimum recycled share rule, empty when the tariff states none
	 */
	public Optional<PremiumMinRate> premiumMinRateRuleOf(String category) {
		return category == null ? Optional.empty() : Optional.ofNullable(premiumMinRates.get(category));
	}

	/**
	 * @param category a material category
	 * @return the discount granted to that category for its recycled material, empty when the tariff states none
	 */
	public Optional<RecycledDiscount> recycledDiscountOf(String category) {
		return category == null ? Optional.empty() : Optional.ofNullable(recycledDiscounts.get(category));
	}

	/**
	 * @param code a bonus criterion code
	 * @return the bonus definition, empty when the tariff knows no such criterion
	 */
	public Optional<Bonus> bonusOf(String code) {
		return code == null ? Optional.empty() : Optional.ofNullable(bonuses.get(code));
	}

	/**
	 * Highest rate of the selected bonus criteria in each bonus family, as the simulator keeps one bonus per family.
	 *
	 * @param codes the bonus criterion codes selected on a product, may be null
	 * @return the rate in percent of each family, in the order the families first appear
	 */
	public Map<String, Double> bonusRatesByFamily(Collection<String> codes) {
		Map<String, Double> rates = new LinkedHashMap<>();
		for (Map.Entry<String, Bonus> entry : bestBonusByFamily(codes).entrySet()) {
			rates.put(entry.getKey(), entry.getValue().rate());
		}
		return rates;
	}

	/**
	 * Selected bonus criterion of highest rate in each bonus family, the one the simulator applies.
	 *
	 * @param codes the bonus criterion codes selected on a product, may be null
	 * @return the applied criterion of each family, in the order the families first appear
	 */
	public Map<String, Bonus> bestBonusByFamily(Collection<String> codes) {
		Map<String, Bonus> best = new LinkedHashMap<>();
		if (codes != null) {
			for (String code : codes) {
				bonusOf(code).ifPresent(bonus -> best.merge(bonus.family() != null ? bonus.family() : bonus.code(), bonus,
						(kept, other) -> other.rate() > kept.rate() ? other : kept));
			}
		}
		return best;
	}

	/**
	 * Highest rate of the selected malus criteria in each malus group, as the simulator keeps one malus per group.
	 *
	 * @param codes the malus criterion codes selected on a product, may be null
	 * @return the rate in percent of each group, in the order the groups first appear
	 */
	public Map<String, Double> malusRatesByGroup(Collection<String> codes) {
		Map<String, Double> rates = new LinkedHashMap<>();
		for (Map.Entry<String, Malus> entry : bestMalusByGroup(codes).entrySet()) {
			rates.put(entry.getKey(), entry.getValue().rate());
		}
		return rates;
	}

	/**
	 * Selected malus criterion of highest rate in each malus group, the one the simulator applies.
	 *
	 * @param codes the malus criterion codes selected on a product, may be null
	 * @return the applied criterion of each group, in the order the groups first appear
	 */
	public Map<String, Malus> bestMalusByGroup(Collection<String> codes) {
		Map<String, Malus> best = new LinkedHashMap<>();
		if (codes != null) {
			for (String code : codes) {
				malusOf(code).ifPresent(malus -> best.merge(malus.group() != null ? malus.group() : malus.code(), malus,
						(kept, other) -> other.rate() > kept.rate() ? other : kept));
			}
		}
		return best;
	}

	/**
	 * @param code a malus criterion code
	 * @return the malus definition, empty when the tariff knows no such criterion
	 */
	public Optional<Malus> malusOf(String code) {
		return code == null ? Optional.empty() : Optional.ofNullable(maluses.get(code));
	}

	private void read(ScoreThresholdListDataItem threshold) {
		String category = threshold.getCategory();
		if (CATEGORY_DEFAULT_SECTOR.equals(category)) {
			defaultSector = trim(threshold.getNutCode());
		} else if (CATEGORY_UNIT_STEP.equals(category)) {
			readUnitStep(threshold);
		} else if (threshold.getPoints() != null) {
			readAmount(threshold, category);
		}
	}

	private void readUnitStep(ScoreThresholdListDataItem threshold) {
		if ((threshold.getPoints() != null) && (threshold.getLowerBound() != null)) {
			unitSteps.add(new UnitStep(threshold.getLowerBound(), threshold.getUpperBound(), threshold.getPoints()));
		}
	}

	private void readAmount(ScoreThresholdListDataItem threshold, String category) {
		String code = trim(threshold.getNutCode());
		if (CATEGORY_REUSE.equals(category)) {
			reuse = threshold.getPoints();
		} else if (CATEGORY_REUSABLE.equals(category)) {
			reusableRate = threshold.getPoints();
		} else if (CATEGORY_LIGHT_UNIT.equals(category)) {
			lightUnitShare = threshold.getPoints();
			lightUnitWeight = threshold.getUpperBound() != null ? threshold.getUpperBound() : 0d;
		} else if (code != null) {
			readCoded(threshold, category, code);
		}
	}

	private void readCoded(ScoreThresholdListDataItem threshold, String category, String code) {
		if (CATEGORY_SECTOR_UNIT.equals(category)) {
			sectorUnits.put(code, threshold.getPoints());
		} else if (CATEGORY_RECYCLED_PREMIUM.equals(category)) {
			recycledPremiums.put(code, threshold.getPoints());
		} else if (CATEGORY_RECYCLED_ORIGIN.equals(category)) {
			recycledOriginPremiums.put(code, threshold.getPoints());
		} else if (CATEGORY_PREMIUM_MIN_RATE.equals(category)) {
			premiumMinRates.put(code, new PremiumMinRate(code, trim(threshold.getResult()), threshold.getPoints()));
		} else if (CATEGORY_RECYCLED_DISCOUNT.equals(category)) {
			double minRecycledShare = threshold.getLowerBound() != null ? threshold.getLowerBound() : 0d;
			recycledDiscounts.put(code, new RecycledDiscount(threshold.getPoints(), minRecycledShare));
		} else if (CATEGORY_BONUS.equals(category)) {
			bonuses.put(code, new Bonus(code, trim(threshold.getResult()), threshold.getPoints()));
		} else if (CATEGORY_MALUS.equals(category)) {
			maluses.put(code, parseMalus(code, threshold.getResult(), threshold.getPoints()));
		} else {
			weightTariffs.put(code, threshold);
		}
	}

	private Malus parseMalus(String code, String rawResult, double rate) {
		String trimmed = trim(rawResult);
		if (trimmed == null) {
			return new Malus(code, null, rate, false);
		}
		String group = null;
		boolean cancelsPremium = false;
		for (String token : RESULT_SEPARATOR_PATTERN.split(trimmed)) {
			String part = trim(token);
			if (RESULT_NO_PREMIUM.equals(part)) {
				cancelsPremium = true;
			} else if ((part != null) && (group == null)) {
				group = part;
			}
		}
		return new Malus(code, group, rate, cancelsPremium);
	}

	private String trim(String value) {
		return (value == null) || value.isBlank() ? null : value.trim();
	}
}
