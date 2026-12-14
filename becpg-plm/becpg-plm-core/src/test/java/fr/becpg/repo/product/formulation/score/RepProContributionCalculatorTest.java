/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

import fr.becpg.repo.product.formulation.score.RepProContributionCalculator.ProCategoryWeight;
import fr.becpg.repo.product.formulation.score.RepProContributionCalculator.ProContribution;
import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Unit tests of {@link RepProContributionCalculator}, on the Citeo Pro 2027 tariff.
 *
 * @author matthieu
 */
public class RepProContributionCalculatorTest {

	private static final double DELTA = 0.0000001d;

	private static final String PLASTIC = "6.3.2";

	private static final String UNTARIFFED = "9.9";

	private RepProContributionCalculator calculator;

	@Before
	public void setUp() {
		ScoreDefinitionItem definition = new ScoreDefinitionItem();
		definition.setThresholdList(List.of(threshold("Emballage", PLASTIC, 0.28184d), threshold(RepTariffTable.CATEGORY_REUSABLE, null, 50d),
				threshold(RepTariffTable.CATEGORY_RECYCLED_PREMIUM, PLASTIC, 0.55d)));
		calculator = new RepProContributionCalculator(RepTariffTable.of(definition));
	}

	@Test
	public void theWeightIsChargedAtTheProfessionalTariff() {
		ProContribution contribution = calculator.contributionOf(Map.of(PLASTIC, new ProCategoryWeight(1000d, 0d, 0d, 1d)));

		assertEquals(0.28184d, contribution.byCategory().get(PLASTIC).doubleValue(), DELTA);
		assertEquals(0.28184d, contribution.net().doubleValue(), DELTA);
	}

	@Test
	public void aNewReusablePackagingPaysHalfItsWeightContribution() {
		ProContribution contribution = calculator.contributionOf(Map.of(PLASTIC, new ProCategoryWeight(1000d, 1000d, 0d, 1d)));

		assertEquals(0.14092d, contribution.reusable().doubleValue(), DELTA);
		assertEquals(0.14092d, contribution.net().doubleValue(), DELTA);
	}

	@Test
	public void theRecycledMaterialEarnsItsPremium() {
		ProContribution contribution = calculator.contributionOf(Map.of(PLASTIC, new ProCategoryWeight(1000d, 0d, 200d, 1d)));

		assertEquals(0.11d, contribution.premium().doubleValue(), DELTA);
		assertEquals(200d, contribution.recycledWeight(), DELTA);
		assertEquals(0.17184d, contribution.net().doubleValue(), DELTA);
	}

	@Test
	public void recycledMaterialOfANonEligibleOriginEarnsNothing() {
		ProContribution contribution = calculator.contributionOf(Map.of(PLASTIC, new ProCategoryWeight(1000d, 0d, 200d, 0d)));

		assertEquals(0d, contribution.premium().doubleValue(), DELTA);
		assertEquals(0d, contribution.recycledWeight(), DELTA);
	}

	@Test
	public void aCategoryWithoutTariffIsLeftOut() {
		ProContribution contribution = calculator.contributionOf(Map.of(UNTARIFFED, new ProCategoryWeight(1000d, 0d, 0d, 1d)));

		assertTrue(contribution.byCategory().isEmpty());
		assertEquals(0d, contribution.net().doubleValue(), DELTA);
	}

	private ScoreThresholdListDataItem threshold(String category, String code, Double points) {
		ScoreThresholdListDataItem item = new ScoreThresholdListDataItem();
		item.setCategory(category);
		item.setNutCode(code);
		item.setPoints(points);
		return item;
	}
}
