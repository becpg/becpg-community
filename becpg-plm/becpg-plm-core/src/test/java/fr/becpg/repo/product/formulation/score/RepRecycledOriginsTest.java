/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import static org.junit.Assert.assertEquals;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import fr.becpg.repo.product.formulation.score.RepContributionCalculator.CategoryWeight;
import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Unit tests of {@link RepRecycledOrigins}: the recycled material left without premium for want of a declared origin.
 *
 * @author matthieu
 */
public class RepRecycledOriginsTest {

	private static final double DELTA = 0.000001d;

	private static final String RIGID_PP = "6.3.2";

	private static final String GLASS = "5";

	private static final String HOUSEHOLD = "Household";

	private final RepTariffTable tariff = tariffRewarding(RIGID_PP);

	@Test
	public void recycledMaterialWithoutAnyOriginIsUndeclared() {
		Map<String, CategoryWeight> categories = Map.of(RIGID_PP, new CategoryWeight(12d, 6d));

		assertEquals(6d, RepRecycledOrigins.undeclaredRecycledWeight(categories, Map.of(), tariff), DELTA);
	}

	@Test
	public void onlyTheShareWithoutOriginIsUndeclared() {
		Map<String, Double> origins = new HashMap<>();
		origins.put(HOUSEHOLD, 4d);
		origins.put(null, 1.5d);
		origins.put("  ", 0.5d);

		double undeclared = RepRecycledOrigins.undeclaredRecycledWeight(Map.of(RIGID_PP, new CategoryWeight(12d, 6d)), Map.of(RIGID_PP, origins), tariff);

		assertEquals(2d, undeclared, DELTA);
	}

	@Test
	public void aCategoryWithoutPremiumIsLeftOut() {
		Map<String, CategoryWeight> categories = Map.of(GLASS, new CategoryWeight(200d, 100d));

		assertEquals(0d, RepRecycledOrigins.undeclaredRecycledWeight(categories, Map.of(), tariff), DELTA);
	}

	private static RepTariffTable tariffRewarding(String category) {
		ScoreThresholdListDataItem premium = new ScoreThresholdListDataItem();
		premium.setCategory(RepTariffTable.CATEGORY_RECYCLED_PREMIUM);
		premium.setNutCode(category);
		premium.setPoints(0.55d);
		ScoreDefinitionItem definition = new ScoreDefinitionItem();
		definition.setThresholdList(List.of(premium));
		return RepTariffTable.of(definition);
	}
}
