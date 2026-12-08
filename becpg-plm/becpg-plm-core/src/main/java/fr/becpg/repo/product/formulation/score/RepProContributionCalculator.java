/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import static fr.becpg.repo.product.formulation.score.RepAmounts.perKilo;
import static fr.becpg.repo.product.formulation.score.RepAmounts.percentageRoundUp;
import static fr.becpg.repo.product.formulation.score.RepAmounts.round;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Contribution of the professional packaging of one sales unit to the professional scheme of
 * the packaging eco-organisation (Citeo Pro): the weight of each material category at its tariff
 * per kilo, less the reduction of the new reusable packaging and the premium for the recycled
 * material it holds. The flat fee of small contributors is charged per company, not per product,
 * and is left out.
 *
 * @author matthieu
 */
public final class RepProContributionCalculator {

	/**
	 * What the professional packaging of a sales unit holds of one tariff category.
	 *
	 * @param weight the weight of the category, in grams
	 * @param reusableWeight the part of that weight made of new reusable packaging, in grams
	 * @param recycledWeight the weight of recycled material in it, in grams
	 * @param premiumFactor the share of the premium of the category its recycled material earns, given its origin
	 */
	public record ProCategoryWeight(double weight, double reusableWeight, double recycledWeight, double premiumFactor) {

		/**
		 * @param added a further weight, in grams
		 * @param reusable whether it is a new reusable packaging
		 * @param recycled the weight of recycled material in it, in grams
		 * @return the category with that weight added
		 */
		public ProCategoryWeight plus(double added, boolean reusable, double recycled) {
			return new ProCategoryWeight(weight + added, reusableWeight + (reusable ? added : 0d), recycledWeight + recycled, premiumFactor);
		}

		/**
		 * @param factor the share of the premium the recycled material earns
		 * @return the category with that factor
		 */
		public ProCategoryWeight withPremiumFactor(double factor) {
			return new ProCategoryWeight(weight, reusableWeight, recycledWeight, factor);
		}
	}

	/**
	 * Professional contribution of a sales unit, in euro.
	 *
	 * @param byCategory the contribution of each tariffed category, before reduction
	 * @param reusable the reduction granted to the new reusable packaging, to deduct
	 * @param premium the premium for recycled material, to deduct
	 * @param recycledWeight the weight of recycled material earning the premium, in grams
	 * @param net the contribution to pay
	 */
	public record ProContribution(Map<String, BigDecimal> byCategory, BigDecimal reusable, BigDecimal premium, double recycledWeight,
			BigDecimal net) {
	}

	private final RepTariffTable tariff;

	/**
	 * @param tariff the professional tariff of the year
	 */
	public RepProContributionCalculator(RepTariffTable tariff) {
		this.tariff = tariff;
	}

	/**
	 * Computes the professional contribution of a sales unit.
	 *
	 * @param categories the weight of each tariff category its professional packaging holds
	 * @return its contribution
	 */
	public ProContribution contributionOf(Map<String, ProCategoryWeight> categories) {
		Map<String, BigDecimal> byCategory = new LinkedHashMap<>();
		BigDecimal reusable = BigDecimal.ZERO;
		BigDecimal premium = BigDecimal.ZERO;
		double recycledWeight = 0d;

		for (Map.Entry<String, ProCategoryWeight> entry : categories.entrySet()) {
			Optional<ScoreThresholdListDataItem> weightTariff = tariff.weightTariffOf(entry.getKey());
			if (weightTariff.isPresent()) {
				double perKilo = weightTariff.get().getPoints();
				byCategory.put(entry.getKey(), perKilo(BigDecimal.valueOf(entry.getValue().weight()), perKilo));
				reusable = reusable.add(reusableReductionOf(entry.getValue(), perKilo));
			}
			BigDecimal categoryPremium = premiumOf(entry.getKey(), entry.getValue());
			if (categoryPremium.signum() > 0) {
				premium = premium.add(categoryPremium);
				recycledWeight += entry.getValue().recycledWeight();
			}
		}

		BigDecimal gross = byCategory.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
		return new ProContribution(byCategory, reusable, premium, recycledWeight, round(gross.subtract(reusable).subtract(premium)));
	}

	private BigDecimal reusableReductionOf(ProCategoryWeight weight, double perKilo) {
		if (weight.reusableWeight() <= 0d) {
			return BigDecimal.ZERO;
		}
		return percentageRoundUp(perKilo(BigDecimal.valueOf(weight.reusableWeight()), perKilo), tariff.reusableRate());
	}

	private BigDecimal premiumOf(String category, ProCategoryWeight weight) {
		double rate = tariff.recycledPremiumOf(category) * weight.premiumFactor();
		if ((rate <= 0d) || (weight.recycledWeight() <= 0d)) {
			return BigDecimal.ZERO;
		}
		return perKilo(BigDecimal.valueOf(weight.recycledWeight()), rate);
	}
}
