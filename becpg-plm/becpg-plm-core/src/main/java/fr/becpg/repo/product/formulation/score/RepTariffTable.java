/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Tariff of the packaging eco-organisation for one year, read from the thresholds of the
 * definition of the score so that a new year is a new set of lines and never a new release.
 * A line belongs to the family its category names:
 * <ul>
 * <li>{@value #CATEGORY_DEFAULT_SECTOR}: the criterion code is the sector of the company;</li>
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

	private final List<UnitStep> unitSteps = new ArrayList<>();

	private String defaultSector;

	private double reuse = 0d;

	private double lightUnitWeight = 0d;

	private double lightUnitShare = 0d;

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
	 * @return the contribution per sales unit of the sector of the company, zero when the
	 *         tariff names no sector or does not know it
	 */
	public double sectorUnit() {
		return defaultSector == null ? 0d : sectorUnits.getOrDefault(defaultSector, 0d);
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
		} else {
			weightTariffs.put(code, threshold);
		}
	}

	private String trim(String value) {
		return (value == null) || value.isBlank() ? null : value.trim();
	}
}
