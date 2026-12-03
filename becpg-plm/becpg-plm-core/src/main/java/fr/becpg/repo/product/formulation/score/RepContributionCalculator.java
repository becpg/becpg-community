/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Contribution of one consumer sales unit to the packaging eco-organisation: what its
 * materials weigh, what its number of packaging units costs, the reuse contribution, less
 * the premium for the recycled material it holds.
 * <p>
 * Each amount is rounded as the simulator of the eco-organisation does: up to the fourth
 * decimal of a euro cent for each component, to the nearest for the total.
 *
 * @author matthieu
 */
public final class RepContributionCalculator {

	private static final BigDecimal GRAMS_PER_KILO = BigDecimal.valueOf(1000d);

	private static final BigDecimal PERCENT = BigDecimal.valueOf(100d);

	/** A euro cent is rounded to its fourth decimal, the sixth of a euro */
	private static final int EURO_SCALE = 6;

	private static final int NOISE_FREE_SCALE = 10;

	/**
	 * What a sales unit holds of one material category.
	 *
	 * @param weight the weight of the category, in grams
	 * @param recycledWeight the weight of recycled material in it, in grams
	 */
	public record CategoryWeight(double weight, double recycledWeight) {

		/**
		 * @param added the weight of a further line, in grams
		 * @param recycledPercentage its share of recycled material, may be {@code null}
		 * @return the category with the line added
		 */
		public CategoryWeight plus(double added, Double recycledPercentage) {
			double recycled = recycledPercentage != null ? (added * recycledPercentage) / PERCENT.doubleValue() : 0d;
			return new CategoryWeight(weight + added, recycledWeight + recycled);
		}
	}

	/**
	 * Contribution of a sales unit, in euro.
	 *
	 * @param byCategory the contribution of each material category of the tariff
	 * @param units the contribution for the number of packaging units
	 * @param reuse the reuse contribution
	 * @param premium the premium for recycled material, to deduct
	 * @param recycledWeight the weight of recycled material the premium is paid for, in grams
	 * @param net the contribution to pay
	 */
	public record Contribution(Map<String, BigDecimal> byCategory, BigDecimal units, BigDecimal reuse, BigDecimal premium, double recycledWeight,
			BigDecimal net) {
	}

	private final RepTariffTable tariff;

	/**
	 * <p>Constructor for RepContributionCalculator.</p>
	 *
	 * @param tariff the tariff of the year
	 */
	public RepContributionCalculator(RepTariffTable tariff) {
		this.tariff = tariff;
	}

	/**
	 * Computes the contribution of a sales unit.
	 *
	 * @param categories the weight of each material category it holds
	 * @param count its number of packaging units
	 * @return its contribution
	 */
	public Contribution contributionOf(Map<String, CategoryWeight> categories, PackagingUnitCount count) {
		Map<String, BigDecimal> byCategory = new LinkedHashMap<>();
		BigDecimal gross = BigDecimal.ZERO;
		BigDecimal premium = BigDecimal.ZERO;
		double recycledWeight = 0d;

		for (Map.Entry<String, CategoryWeight> entry : categories.entrySet()) {
			if (tariff.weightTariffOf(entry.getKey()).isPresent()) {
				BigDecimal amount = perKilo(entry.getValue().weight(), tariff.weightTariffOf(entry.getKey()).get().getPoints());
				byCategory.put(entry.getKey(), amount);
				gross = gross.add(amount);
			}
			double rate = tariff.recycledPremiumOf(entry.getKey());
			if ((rate > 0d) && (entry.getValue().recycledWeight() > 0d)) {
				premium = premium.add(perKilo(entry.getValue().recycledWeight(), rate));
				recycledWeight += entry.getValue().recycledWeight();
			}
		}

		BigDecimal units = unitsContribution(count);
		BigDecimal reuse = count.isEmpty() ? BigDecimal.ZERO : roundUp(BigDecimal.valueOf(tariff.reuse()));
		BigDecimal net = gross.add(units).add(reuse).subtract(premium).setScale(EURO_SCALE, RoundingMode.HALF_UP);

		return new Contribution(byCategory, units, reuse, premium, recycledWeight, net);
	}

	private BigDecimal unitsContribution(PackagingUnitCount count) {
		BigDecimal sectorUnit = BigDecimal.valueOf(tariff.sectorUnit());
		BigDecimal full = count.units() > 0 ? roundUp(sectorUnit.multiply(BigDecimal.valueOf(tariff.coefficientFor(count.units()))))
				: BigDecimal.ZERO;
		BigDecimal light = count.lightUnits() > 0
				? roundUp(sectorUnit.multiply(BigDecimal.valueOf(tariff.lightUnitShare())).multiply(BigDecimal.valueOf(count.lightUnits())))
				: BigDecimal.ZERO;
		return full.add(light);
	}

	private BigDecimal perKilo(double grams, double eurosPerKilo) {
		return roundUp(BigDecimal.valueOf(grams).multiply(BigDecimal.valueOf(eurosPerKilo)).divide(GRAMS_PER_KILO));
	}

	private BigDecimal roundUp(BigDecimal euros) {
		// the noise of floating point parameters is cleared first, or it would round a whole amount up
		return euros.setScale(NOISE_FREE_SCALE, RoundingMode.HALF_UP).setScale(EURO_SCALE, RoundingMode.UP);
	}
}
