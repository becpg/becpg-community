/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static fr.becpg.repo.product.formulation.score.RepAmounts.NOISE_FREE_SCALE;
import static fr.becpg.repo.product.formulation.score.RepAmounts.perKilo;
import static fr.becpg.repo.product.formulation.score.RepAmounts.percentageRoundUp;
import static fr.becpg.repo.product.formulation.score.RepAmounts.rateOf;
import static fr.becpg.repo.product.formulation.score.RepAmounts.round;
import static fr.becpg.repo.product.formulation.score.RepAmounts.roundUp;

import fr.becpg.repo.product.formulation.score.RepTariffTable.Malus;
import fr.becpg.repo.product.formulation.score.RepTariffTable.RecycledDiscount;

/**
 * Contribution of one consumer sales unit to the packaging eco-organisation: what its
 * materials weigh, what its number of packaging units costs, the reuse contribution,
 * percentage bonus and malus modulations, less the premium for the recycled material it holds.
 *
 * <p>Simulator order of calculation ({@code Sub CT_UVC_Calculs}), with amounts in euro rounded to
 * the fourth decimal of a euro cent ({@code EURO_SCALE = 6}):
 * <ol>
 * <li>{@code gross K = ROUND(unit contribution + reuse contribution + weight contribution - discount, 4)},
 * the discount being the rate of a category holding at least its minimum recycled share applied to
 * its weight contribution (paper-carton with at least 50 % of recycled fibres: 10 %)
 * (each weight, unit, reuse and discount component is rounded up with {@code ROUNDUP(..., 4)});</li>
 * <li>malus: at most one malus per group (highest rate kept); each group amount is
 * {@code ROUNDUP(K * rate, 4)} and group amounts add up;</li>
 * <li>any selected malus (cumulable or not) cancels all bonuses;</li>
 * <li>bonus (only when no malus applies): at most one bonus per family (highest rate kept);
 * each family amount is {@code -ROUNDUP(K * rate, 4)} and family amounts add up, capped at
 * {@code -K}: {@code bonus = MAX(-K, sum of family bonuses)};</li>
 * <li>{@code net = ROUND(K + bonus + malus, 4)};</li>
 * <li>recycled premium: cancelled ({@code 0}) when at least one selected malus is not cumulable
 * with premiums, kept when only cumulable maluses apply; when a category is the product's main
 * packaging material and declares a {@code premiumMinRate} matching the sector of the product, or of the
 * company when the product chooses none (25 %
 * for clear PET bottles {@code 6.1} in sector {@code S2}), its eligible recycled weight is
 * {@code 0} below the minimum and {@code MIN(recycled weight, (recycled rate - min rate) * weight)}
 * otherwise;</li>
 * <li>{@code final = ROUND(K + ROUND(bonus + malus + premium, 4), 4)} with bonus and premium
 * negative and no floor at {@code 0}.</li>
 * </ol></p>
 *
 * @author matthieu
 */
public final class RepContributionCalculator {

	private static final BigDecimal PERCENT = BigDecimal.valueOf(100d);

	/**
	 * What a sales unit holds of one material category.
	 *
	 * @param weight the weight of the category, in grams
	 * @param recycledWeight the weight of recycled material in it, in grams
	 * @param premiumFactor the share of the premium of the category its recycled material earns, given its origin
	 */
	public record CategoryWeight(double weight, double recycledWeight, double premiumFactor) {

		/**
		 * A category whose recycled material earns the full premium.
		 *
		 * @param weight the weight of the category, in grams
		 * @param recycledWeight the weight of recycled material in it, in grams
		 */
		public CategoryWeight(double weight, double recycledWeight) {
			this(weight, recycledWeight, 1d);
		}

		/**
		 * @param factor the share of the premium the recycled material earns
		 * @return the category with that factor
		 */
		public CategoryWeight withPremiumFactor(double factor) {
			return new CategoryWeight(weight, recycledWeight, factor);
		}

		/**
		 * @param added the weight of a further line, in grams
		 * @param recycledPercentage its share of recycled material, may be {@code null}
		 * @return the category with the line added
		 */
		public CategoryWeight plus(double added, Double recycledPercentage) {
			double recycled = recycledPercentage != null ? (added * recycledPercentage) / PERCENT.doubleValue() : 0d;
			return new CategoryWeight(weight + added, recycledWeight + recycled, premiumFactor);
		}
	}

	/**
	 * Contribution of a sales unit, in euro.
	 *
	 * @param byCategory the contribution of each material category of the tariff, before discount
	 * @param discount the discount granted for recycled material, to deduct
	 * @param units the contribution for the number of packaging units
	 * @param reuse the reuse contribution
	 * @param bonus the bonus amount, to deduct (capped at gross, zero when a malus applies)
	 * @param bonusRate the applied bonus rate, in percent (capped at 100, zero when a malus applies)
	 * @param malus the malus amount, to add
	 * @param malusRate the sum of applied malus group rates, in percent
	 * @param premium the premium for recycled material, to deduct
	 * @param recycledWeight the weight of recycled material eligible for the premium, in grams
	 * @param premiumCancellingMaluses the non-cumulable malus codes that cancelled the premium, empty otherwise
	 * @param net the final contribution to pay (not floored at zero)
	 * @param bonusByFamily the bonus amount of each bonus family, to deduct, empty when a malus applies
	 * @param malusByGroup the malus amount of each malus group, to add
	 */
	public record Contribution(Map<String, BigDecimal> byCategory, BigDecimal discount, BigDecimal units, BigDecimal reuse, BigDecimal bonus, double bonusRate,
			BigDecimal malus, double malusRate, BigDecimal premium, double recycledWeight, List<String> premiumCancellingMaluses, BigDecimal net,
			Map<String, BigDecimal> bonusByFamily, Map<String, BigDecimal> malusByGroup) {

		/**
		 * @return {@code true} when a non-cumulable malus cancelled an eligible recycled material premium
		 */
		public boolean premiumCancelled() {
			return !premiumCancellingMaluses.isEmpty();
		}
	}

	private record ModulationSummary(BigDecimal amount, double rate, Map<String, BigDecimal> amounts) {

		private static final ModulationSummary NONE = new ModulationSummary(BigDecimal.ZERO, 0d, Map.of());
	}

	private record MalusSummary(ModulationSummary modulation, List<String> cancellingCodes) {

		private boolean hasMalus() {
			return !modulation.amounts().isEmpty();
		}
	}

	private final RepTariffTable tariff;

	private final String sector;

	/**
	 * Calculator for a product of the sector of the company.
	 *
	 * @param tariff the tariff of the year
	 */
	public RepContributionCalculator(RepTariffTable tariff) {
		this(tariff, tariff.defaultSector());
	}

	/**
	 * Calculator for a product of a given Citeo sector.
	 *
	 * @param tariff the tariff of the year
	 * @param sector the Citeo sector of the product, {@code null} when none is declared
	 */
	public RepContributionCalculator(RepTariffTable tariff, String sector) {
		this.tariff = tariff;
		this.sector = sector;
	}

	/**
	 * Computes the contribution of a sales unit without eco-modulation criteria.
	 *
	 * @param categories the weight of each material category it holds
	 * @param count its number of packaging units
	 * @return its contribution
	 */
	public Contribution contributionOf(Map<String, CategoryWeight> categories, PackagingUnitCount count) {
		return contributionOf(categories, count, List.of(), List.of());
	}

	/**
	 * Computes the contribution of a sales unit.
	 *
	 * @param categories the weight of each material category it holds
	 * @param count its number of packaging units
	 * @param bonusCodes the bonus criterion codes selected on the product
	 * @param malusCodes the malus criterion codes selected on the product
	 * @return its contribution
	 */
	public Contribution contributionOf(Map<String, CategoryWeight> categories, PackagingUnitCount count, Collection<String> bonusCodes,
			Collection<String> malusCodes) {
		String mainCategory = mainCategoryOf(categories);
		Map<String, BigDecimal> byCategory = new LinkedHashMap<>();
		BigDecimal weightTotal = BigDecimal.ZERO;
		BigDecimal discount = BigDecimal.ZERO;
		BigDecimal eligiblePremium = BigDecimal.ZERO;
		double recycledWeight = 0d;

		for (Map.Entry<String, CategoryWeight> entry : categories.entrySet()) {
			String category = entry.getKey();
			CategoryWeight categoryWeight = entry.getValue();
			if (tariff.weightTariffOf(category).isPresent()) {
				BigDecimal amount = perKilo(BigDecimal.valueOf(categoryWeight.weight()), tariff.weightTariffOf(category).get().getPoints());
				byCategory.put(category, amount);
				weightTotal = weightTotal.add(amount);
				discount = discount.add(discountOf(category, categoryWeight, amount));
			}
			double premiumRate = tariff.recycledPremiumOf(category) * categoryWeight.premiumFactor();
			if ((premiumRate > 0d) && (categoryWeight.recycledWeight() > 0d)) {
				BigDecimal eligibleWeight = eligibleRecycledWeight(category, categoryWeight, category.equals(mainCategory));
				if (eligibleWeight.signum() > 0) {
					eligiblePremium = eligiblePremium.add(perKilo(eligibleWeight, premiumRate));
					recycledWeight += eligibleWeight.doubleValue();
				}
			}
		}

		BigDecimal units = unitsContribution(count);
		BigDecimal reuse = count.isEmpty() ? BigDecimal.ZERO : roundUp(BigDecimal.valueOf(tariff.reuse()));
		BigDecimal gross = round(units.add(reuse).add(weightTotal).subtract(discount));

		MalusSummary malusSummary = summarizeMaluses(gross, malusCodes);
		ModulationSummary malus = malusSummary.modulation();
		ModulationSummary bonus = malusSummary.hasMalus() ? ModulationSummary.NONE : summarizeBonuses(gross, bonusCodes);
		List<String> cancellingMaluses = (eligiblePremium.signum() > 0) ? malusSummary.cancellingCodes() : List.of();
		BigDecimal premium = cancellingMaluses.isEmpty() ? eligiblePremium : BigDecimal.ZERO;
		BigDecimal total = applyCalculationOrder(gross, bonus.amount(), malus.amount(), premium);

		return new Contribution(byCategory, discount, units, reuse, bonus.amount(), bonus.rate(), malus.amount(), malus.rate(), premium, recycledWeight,
				cancellingMaluses, total, bonus.amounts(), malus.amounts());
	}

	private BigDecimal discountOf(String category, CategoryWeight weight, BigDecimal amount) {
		Optional<RecycledDiscount> discount = tariff.recycledDiscountOf(category);
		if (discount.isEmpty() || !discount.get().appliesTo(weight.weight(), weight.recycledWeight())) {
			return BigDecimal.ZERO;
		}
		return percentageRoundUp(amount, discount.get().rate());
	}

	private BigDecimal applyCalculationOrder(BigDecimal gross, BigDecimal bonus, BigDecimal malus, BigDecimal premium) {
		BigDecimal modulations = round(malus.subtract(bonus).subtract(premium));
		return round(gross.add(modulations));
	}

	private ModulationSummary summarizeBonuses(BigDecimal gross, Collection<String> bonusCodes) {
		if ((bonusCodes == null) || bonusCodes.isEmpty()) {
			return ModulationSummary.NONE;
		}
		ModulationSummary byFamily = summarize(gross, tariff.bonusRatesByFamily(bonusCodes));
		return new ModulationSummary(byFamily.amount().min(gross), Math.min(PERCENT.doubleValue(), byFamily.rate()), byFamily.amounts());
	}

	/**
	 * Applies each rate to the gross contribution, rounded up, and adds the amounts up.
	 */
	private ModulationSummary summarize(BigDecimal gross, Map<String, Double> rates) {
		Map<String, BigDecimal> amounts = new LinkedHashMap<>();
		BigDecimal total = BigDecimal.ZERO;
		double totalRate = 0d;
		for (Map.Entry<String, Double> rate : rates.entrySet()) {
			BigDecimal amount = percentageRoundUp(gross, rate.getValue());
			amounts.put(rate.getKey(), amount);
			total = total.add(amount);
			totalRate += rate.getValue();
		}
		return new ModulationSummary(total, totalRate, amounts);
	}

	private MalusSummary summarizeMaluses(BigDecimal gross, Collection<String> malusCodes) {
		if ((malusCodes == null) || malusCodes.isEmpty()) {
			return new MalusSummary(ModulationSummary.NONE, List.of());
		}
		Set<String> seen = new HashSet<>();
		Map<String, Double> bestByGroup = new LinkedHashMap<>();
		List<String> cancelling = new ArrayList<>();
		for (String code : malusCodes) {
			if (seen.add(code)) {
				Optional<Malus> malus = tariff.malusOf(code);
				if (malus.isPresent()) {
					String group = malus.get().group() != null ? malus.get().group() : malus.get().code();
					bestByGroup.merge(group, malus.get().rate(), Math::max);
					if (malus.get().cancelsPremium()) {
						cancelling.add(malus.get().code());
					}
				}
			}
		}
		return new MalusSummary(summarize(gross, bestByGroup), List.copyOf(cancelling));
	}

	private String mainCategoryOf(Map<String, CategoryWeight> categories) {
		String mainCategory = null;
		double maxWeight = 0d;
		for (Map.Entry<String, CategoryWeight> entry : categories.entrySet()) {
			if (entry.getValue().weight() > maxWeight) {
				maxWeight = entry.getValue().weight();
				mainCategory = entry.getKey();
			}
		}
		return mainCategory;
	}

	private BigDecimal eligibleRecycledWeight(String category, CategoryWeight weight, boolean isMainCategory) {
		BigDecimal recycled = BigDecimal.valueOf(weight.recycledWeight());
		double minRate = isMainCategory ? tariff.premiumMinRateOf(category, sector) : 0d;
		if (minRate <= 0d) {
			return recycled;
		}
		if (weight.weight() <= 0d) {
			return BigDecimal.ZERO;
		}
		BigDecimal minimum = BigDecimal.valueOf(weight.weight()).multiply(rateOf(minRate));
		BigDecimal aboveMinimum = recycled.subtract(minimum).setScale(NOISE_FREE_SCALE, RoundingMode.HALF_UP);
		if (aboveMinimum.signum() <= 0) {
			return BigDecimal.ZERO;
		}
		return recycled.min(aboveMinimum);
	}

	private BigDecimal unitsContribution(PackagingUnitCount count) {
		BigDecimal sectorUnit = BigDecimal.valueOf(tariff.sectorUnit(sector));
		BigDecimal full = count.units() > 0 ? roundUp(sectorUnit.multiply(BigDecimal.valueOf(tariff.coefficientFor(count.units()))))
				: BigDecimal.ZERO;
		BigDecimal light = count.lightUnits() > 0
				? roundUp(sectorUnit.multiply(BigDecimal.valueOf(tariff.lightUnitShare())).multiply(BigDecimal.valueOf(count.lightUnits())))
				: BigDecimal.ZERO;
		return full.add(light);
	}
}
