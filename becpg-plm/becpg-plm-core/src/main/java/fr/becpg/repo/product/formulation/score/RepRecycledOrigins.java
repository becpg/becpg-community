/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.util.Map;

import fr.becpg.repo.product.formulation.score.RepContributionCalculator.CategoryWeight;

/**
 * What the origin declared on the packaging components says of the recycled material of a sales unit,
 * for the recycled material premium of the packaging eco-organisation: only a declared origin earns it.
 *
 * @author matthieu
 */
final class RepRecycledOrigins {

	private RepRecycledOrigins() {
		// Static rules only
	}

	/**
	 * Weight of recycled material left without premium because no origin is declared for it, in the
	 * categories the tariff rewards.
	 *
	 * @param categories the weight of each material category of the sales unit, and of the recycled material it holds
	 * @param recycledWeightByOrigin for each category, the recycled weight of each declared origin, {@code null} standing for an unstated one
	 * @param tariff the tariff of the year
	 * @return the weight in grams, zero when every recycled material of a rewarded category states its origin
	 */
	static double undeclaredRecycledWeight(Map<String, CategoryWeight> categories, Map<String, Map<String, Double>> recycledWeightByOrigin,
			RepTariffTable tariff) {
		double undeclared = 0d;
		for (Map.Entry<String, CategoryWeight> entry : categories.entrySet()) {
			if (tariff.recycledPremiumOf(entry.getKey()) > 0d) {
				double declared = declaredWeight(recycledWeightByOrigin.getOrDefault(entry.getKey(), Map.of()));
				undeclared += Math.max(0d, entry.getValue().recycledWeight() - declared);
			}
		}
		return RepAmounts.noiseFree(undeclared);
	}

	private static double declaredWeight(Map<String, Double> weightByOrigin) {
		double declared = 0d;
		for (Map.Entry<String, Double> entry : weightByOrigin.entrySet()) {
			if ((entry.getKey() != null) && !entry.getKey().isBlank()) {
				declared += entry.getValue();
			}
		}
		return declared;
	}
}
