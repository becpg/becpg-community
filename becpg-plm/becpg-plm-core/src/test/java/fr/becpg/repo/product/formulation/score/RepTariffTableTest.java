/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import fr.becpg.repo.product.formulation.score.RepTariffTable.Bonus;
import fr.becpg.repo.product.formulation.score.RepTariffTable.Malus;
import fr.becpg.repo.product.formulation.score.RepTariffTable.PremiumMinRate;
import fr.becpg.repo.product.formulation.score.RepTariffTable.RecycledDiscount;
import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Unit tests of {@link RepTariffTable}: parsing of tariff lines by category.
 *
 * @author matthieu
 */
public class RepTariffTableTest {

	private static final double DELTA = 0.000001d;

	private static final String PAPER = "3";

	private static final String CLEAR_PET = "6.1";

	private static final String RIGID_PP = "6.3.2";

	private static final String BONUS_OFFPACK = "C27B_OFFPACK";

	private static final String FAMILY_AWARENESS = "awareness";

	private static final String SECTOR_BEVERAGES = "S2";

	private static final String SECTOR_GROCERY = "S4";

	private static final String MALUS_GROUP_10 = "m10";

	private static final String MALUS_GROUP_50 = "m50";

	private static final String MALUS_NO_PREMIUM_M10 = "C27M_1008";

	private static final String MALUS_CUMULABLE = "C27M_1009";

	private static final String MALUS_NO_PREMIUM = "C27M_1003";

	private static final String ORIGIN_HOUSEHOLD = "Household";

	private static final String ORIGIN_OTHER_STREAMS = "OtherStreams";

	private static final String ORIGIN_NOT_ELIGIBLE = "NotEligible";

	@Test
	public void bonusesMalusesAndPremiumMinRatesAreParsedAndNotReadAsWeightTariffs() {
		RepTariffTable table = tableOf(
				threshold(RepTariffTable.CATEGORY_DEFAULT_SECTOR, SECTOR_BEVERAGES, null, null),
				threshold("Emballage", RIGID_PP, "Emballage rigide en PP", 0.8051d),
				threshold(RepTariffTable.CATEGORY_BONUS, BONUS_OFFPACK, FAMILY_AWARENESS, 4d),
				threshold(RepTariffTable.CATEGORY_MALUS, MALUS_NO_PREMIUM_M10, MALUS_GROUP_10 + "|" + RepTariffTable.RESULT_NO_PREMIUM, 10d),
				threshold(RepTariffTable.CATEGORY_MALUS, MALUS_CUMULABLE, MALUS_GROUP_10, 25d),
				threshold(RepTariffTable.CATEGORY_MALUS, MALUS_NO_PREMIUM, MALUS_GROUP_50 + "|" + RepTariffTable.RESULT_NO_PREMIUM, 50d),
				threshold(RepTariffTable.CATEGORY_PREMIUM_MIN_RATE, CLEAR_PET, SECTOR_BEVERAGES, 25d));

		assertEquals(SECTOR_BEVERAGES, table.defaultSector());
		assertTrue(table.weightTariffOf(RIGID_PP).isPresent());
		assertTrue(table.weightTariffOf(BONUS_OFFPACK).isEmpty());
		assertTrue(table.weightTariffOf(MALUS_NO_PREMIUM_M10).isEmpty());
		assertTrue(table.weightTariffOf(MALUS_CUMULABLE).isEmpty());
		assertTrue(table.weightTariffOf(MALUS_NO_PREMIUM).isEmpty());
		assertTrue(table.weightTariffOf(CLEAR_PET).isEmpty());

		Bonus bonus = table.bonusOf(BONUS_OFFPACK).orElseThrow();
		assertEquals(FAMILY_AWARENESS, bonus.family());
		assertEquals(4d, bonus.rate(), DELTA);

		Malus m10NoPremium = table.malusOf(MALUS_NO_PREMIUM_M10).orElseThrow();
		assertEquals(MALUS_GROUP_10, m10NoPremium.group());
		assertEquals(10d, m10NoPremium.rate(), DELTA);
		assertTrue(m10NoPremium.cancelsPremium());

		Malus cumulable = table.malusOf(MALUS_CUMULABLE).orElseThrow();
		assertEquals(MALUS_GROUP_10, cumulable.group());
		assertEquals(25d, cumulable.rate(), DELTA);
		assertFalse(cumulable.cancelsPremium());

		Malus nonCumulable = table.malusOf(MALUS_NO_PREMIUM).orElseThrow();
		assertEquals(MALUS_GROUP_50, nonCumulable.group());
		assertEquals(50d, nonCumulable.rate(), DELTA);
		assertTrue(nonCumulable.cancelsPremium());

		PremiumMinRate rule = table.premiumMinRateRuleOf(CLEAR_PET).orElseThrow();
		assertEquals(SECTOR_BEVERAGES, rule.sector());
		assertEquals(25d, rule.rate(), DELTA);
		assertEquals(25d, table.premiumMinRateOf(CLEAR_PET), DELTA);
		assertEquals(0d, table.premiumMinRateOf(RIGID_PP), DELTA);
	}

	@Test
	public void premiumMinRateAppliesOnlyToItsDeclaredSector() {
		RepTariffTable groceryTable = tableOf(
				threshold(RepTariffTable.CATEGORY_DEFAULT_SECTOR, SECTOR_GROCERY, null, null),
				threshold(RepTariffTable.CATEGORY_PREMIUM_MIN_RATE, CLEAR_PET, SECTOR_BEVERAGES, 25d));

		assertEquals(0d, groceryTable.premiumMinRateOf(CLEAR_PET), DELTA);

		RepTariffTable unrestrictedTable = tableOf(
				threshold(RepTariffTable.CATEGORY_DEFAULT_SECTOR, SECTOR_GROCERY, null, null),
				threshold(RepTariffTable.CATEGORY_PREMIUM_MIN_RATE, CLEAR_PET, null, 25d));

		assertEquals(25d, unrestrictedTable.premiumMinRateOf(CLEAR_PET), DELTA);
	}

	@Test
	public void aRecycledDiscountAppliesFromItsMinimumRecycledShare() {
		ScoreThresholdListDataItem paperDiscount = threshold(RepTariffTable.CATEGORY_RECYCLED_DISCOUNT, PAPER, null, 10d);
		paperDiscount.setLowerBound(50d);
		RecycledDiscount discount = tableOf(paperDiscount).recycledDiscountOf(PAPER).orElseThrow();

		assertEquals(10d, discount.rate(), 0d);
		assertTrue(discount.appliesTo(20d, 10d));
		assertFalse(discount.appliesTo(20d, 9.9d));
		assertFalse(discount.appliesTo(0d, 0d));
		assertFalse(tableOf(paperDiscount).weightTariffOf(PAPER).isPresent());
	}

	@Test
	public void theHighestRateOfEachBonusFamilyAndMalusGroupIsKept() {
		RepTariffTable table = tableOf(threshold(RepTariffTable.CATEGORY_BONUS, "C27B_REFILL", "reduction", 8d),
				threshold(RepTariffTable.CATEGORY_BONUS, "C27B_ALT", "reduction", 5d), threshold(RepTariffTable.CATEGORY_BONUS, "C27B_OFFPACK", "awareness", 4d),
				threshold(RepTariffTable.CATEGORY_MALUS, "C27M_GROUP", "m10", 25d), threshold(RepTariffTable.CATEGORY_MALUS, "C27M_CUMUL", "m10", 50d),
				threshold(RepTariffTable.CATEGORY_MALUS, "C27M_BLACK", "m100|" + RepTariffTable.RESULT_NO_PREMIUM, 100d));

		assertEquals(Map.of("reduction", 8d, "awareness", 4d), table.bonusRatesByFamily(List.of("C27B_ALT", "C27B_REFILL", "C27B_OFFPACK", "UNKNOWN")));
		assertEquals(Map.of("m10", 50d, "m100", 100d), table.malusRatesByGroup(List.of("C27M_GROUP", "C27M_CUMUL", "C27M_BLACK")));
		assertTrue(table.bonusRatesByFamily(null).isEmpty());
	}

	@Test
	public void malusResultWithoutGroupStillParsesNoPremiumFlag() {
		RepTariffTable table = tableOf(
				threshold(RepTariffTable.CATEGORY_MALUS, MALUS_NO_PREMIUM, RepTariffTable.RESULT_NO_PREMIUM, 50d));

		Malus malus = table.malusOf(MALUS_NO_PREMIUM).orElseThrow();
		assertNull(malus.group());
		assertTrue(malus.cancelsPremium());
	}

	@Test
	public void aMaterialCategoryCanHaveBothWeightTariffAndPremiumMinRate() {
		RepTariffTable table = tableOf(
				threshold("Emballage", CLEAR_PET, "Clear PET bottle", 0.7319d),
				threshold(RepTariffTable.CATEGORY_RECYCLED_PREMIUM, CLEAR_PET, null, 0.55d),
				threshold(RepTariffTable.CATEGORY_PREMIUM_MIN_RATE, CLEAR_PET, null, 25d));

		assertEquals(0.7319d, table.weightTariffOf(CLEAR_PET).orElseThrow().getPoints(), DELTA);
		assertEquals(0.55d, table.recycledPremiumOf(CLEAR_PET), DELTA);
		assertEquals(25d, table.premiumMinRateOf(CLEAR_PET), DELTA);
	}

	@Test
	public void unknownCriteriaAndIncompleteRowsAreIgnored() {
		RepTariffTable table = tableOf(
				threshold(RepTariffTable.CATEGORY_BONUS, BONUS_OFFPACK, FAMILY_AWARENESS, null),
				threshold(RepTariffTable.CATEGORY_MALUS, " ", RepTariffTable.RESULT_NO_PREMIUM, 50d),
				threshold(RepTariffTable.CATEGORY_PREMIUM_MIN_RATE, CLEAR_PET, null, null));

		assertTrue(table.bonusOf(BONUS_OFFPACK).isEmpty());
		assertTrue(table.bonusOf("bonus1").isEmpty());
		assertTrue(table.malusOf("malus1").isEmpty());
		assertEquals(0d, table.premiumMinRateOf(CLEAR_PET), DELTA);
	}

	@Test
	public void theOriginOfTheRecycledMaterialWeighsThePremiumOfItsCategory() {
		RepTariffTable table = tableOf(threshold(RepTariffTable.CATEGORY_RECYCLED_PREMIUM, RIGID_PP, null, 0.55d),
				threshold(RepTariffTable.CATEGORY_RECYCLED_ORIGIN, ORIGIN_OTHER_STREAMS, null, 0.45d),
				threshold(RepTariffTable.CATEGORY_RECYCLED_ORIGIN, ORIGIN_NOT_ELIGIBLE, null, 0d));

		assertEquals(1d, table.premiumFactorOf(RIGID_PP, Map.of()), DELTA);
		assertEquals(0.45d / 0.55d, table.premiumFactorOf(RIGID_PP, Map.of(ORIGIN_OTHER_STREAMS, 10d)), DELTA);
		assertEquals(0d, table.premiumFactorOf(RIGID_PP, Map.of(ORIGIN_NOT_ELIGIBLE, 10d)), DELTA);
		assertEquals(0.5d, table.premiumFactorOf(RIGID_PP, Map.of(ORIGIN_NOT_ELIGIBLE, 10d, ORIGIN_HOUSEHOLD, 10d)), DELTA);
	}

	@Test
	public void recycledMaterialWithoutDeclaredOriginEarnsNoPremium() {
		RepTariffTable table = tableOf(threshold(RepTariffTable.CATEGORY_RECYCLED_PREMIUM, RIGID_PP, null, 0.55d),
				threshold(RepTariffTable.CATEGORY_RECYCLED_ORIGIN, ORIGIN_HOUSEHOLD, null, 0.55d),
				threshold(RepTariffTable.CATEGORY_RECYCLED_ORIGIN, ORIGIN_OTHER_STREAMS, null, 0.45d));

		assertEquals(0d, table.declaredOriginPremiumFactorOf(RIGID_PP, Map.of()), DELTA);
		assertEquals(0d, table.declaredOriginPremiumFactorOf(RIGID_PP, nullOriginOf(10d)), DELTA);
	}

	@Test
	public void aDeclaredOriginKeepsItsRate() {
		RepTariffTable table = tableOf(threshold(RepTariffTable.CATEGORY_RECYCLED_PREMIUM, RIGID_PP, null, 0.55d),
				threshold(RepTariffTable.CATEGORY_RECYCLED_ORIGIN, ORIGIN_HOUSEHOLD, null, 0.55d),
				threshold(RepTariffTable.CATEGORY_RECYCLED_ORIGIN, ORIGIN_OTHER_STREAMS, null, 0.45d));

		assertEquals(1d, table.declaredOriginPremiumFactorOf(RIGID_PP, Map.of(ORIGIN_HOUSEHOLD, 10d)), DELTA);
		assertEquals(0.45d / 0.55d, table.declaredOriginPremiumFactorOf(RIGID_PP, Map.of(ORIGIN_OTHER_STREAMS, 10d)), DELTA);
	}

	@Test
	public void onlyTheShareOfDeclaredOriginEarnsThePremium() {
		RepTariffTable table = tableOf(threshold(RepTariffTable.CATEGORY_RECYCLED_PREMIUM, RIGID_PP, null, 0.55d),
				threshold(RepTariffTable.CATEGORY_RECYCLED_ORIGIN, ORIGIN_HOUSEHOLD, null, 0.55d));
		Map<String, Double> origins = nullOriginOf(10d);
		origins.put(ORIGIN_HOUSEHOLD, 10d);

		assertEquals(0.5d, table.declaredOriginPremiumFactorOf(RIGID_PP, origins), DELTA);
	}

	@Test
	public void theSectorOfTheProductPrevailsOverTheSectorOfTheCompany() {
		RepTariffTable table = tableOf(threshold(RepTariffTable.CATEGORY_DEFAULT_SECTOR, SECTOR_GROCERY, null, null),
				threshold(RepTariffTable.CATEGORY_SECTOR_UNIT, SECTOR_GROCERY, null, 0.001722d),
				threshold(RepTariffTable.CATEGORY_SECTOR_UNIT, SECTOR_BEVERAGES, null, 0.001817d));

		assertEquals(SECTOR_BEVERAGES, table.sectorOf(SECTOR_BEVERAGES));
		assertEquals(0.001817d, table.sectorUnit(table.sectorOf(SECTOR_BEVERAGES)), DELTA);
	}

	@Test
	public void aProductWithoutSectorTakesTheSectorOfTheCompany() {
		RepTariffTable table = tableOf(threshold(RepTariffTable.CATEGORY_DEFAULT_SECTOR, SECTOR_GROCERY, null, null),
				threshold(RepTariffTable.CATEGORY_SECTOR_UNIT, SECTOR_GROCERY, null, 0.001722d));

		assertEquals(SECTOR_GROCERY, table.sectorOf(null));
		assertEquals(SECTOR_GROCERY, table.sectorOf(" "));
		assertEquals(0.001722d, table.sectorUnit(table.sectorOf(null)), DELTA);
	}

	@Test
	public void premiumMinRateFollowsTheSectorOfTheProduct() {
		RepTariffTable table = tableOf(threshold(RepTariffTable.CATEGORY_DEFAULT_SECTOR, SECTOR_GROCERY, null, null),
				threshold(RepTariffTable.CATEGORY_PREMIUM_MIN_RATE, CLEAR_PET, SECTOR_BEVERAGES, 25d));

		assertEquals(25d, table.premiumMinRateOf(CLEAR_PET, SECTOR_BEVERAGES), DELTA);
		assertEquals(0d, table.premiumMinRateOf(CLEAR_PET, SECTOR_GROCERY), DELTA);
	}

	@Test
	public void theMalusOfHighestRateIsAppliedInEachGroup() {
		RepTariffTable table = tableOf(threshold(RepTariffTable.CATEGORY_MALUS, MALUS_NO_PREMIUM_M10, MALUS_GROUP_10, 10d),
				threshold(RepTariffTable.CATEGORY_MALUS, MALUS_CUMULABLE, MALUS_GROUP_10, 25d));

		assertEquals(MALUS_CUMULABLE, table.bestMalusByGroup(List.of(MALUS_NO_PREMIUM_M10, MALUS_CUMULABLE)).get(MALUS_GROUP_10).code());
	}

	private Map<String, Double> nullOriginOf(double weight) {
		Map<String, Double> origins = new HashMap<>();
		origins.put(null, weight);
		return origins;
	}

	@Test
	public void theReusableReductionIsReadAndNotTakenForAWeightTariff() {
		RepTariffTable table = tableOf(threshold(RepTariffTable.CATEGORY_REUSABLE, null, null, 50d));

		assertEquals(50d, table.reusableRate(), DELTA);
		assertTrue(table.weightTariffOf(RepTariffTable.CATEGORY_REUSABLE).isEmpty());
	}

	private RepTariffTable tableOf(ScoreThresholdListDataItem... items) {
		ScoreDefinitionItem definition = new ScoreDefinitionItem();
		definition.setThresholdList(List.of(items));
		return RepTariffTable.of(definition);
	}

	private ScoreThresholdListDataItem threshold(String category, String code, String result, Double points) {
		ScoreThresholdListDataItem item = new ScoreThresholdListDataItem();
		item.setCategory(category);
		item.setNutCode(code);
		item.setResult(result);
		item.setPoints(points);
		return item;
	}
}
