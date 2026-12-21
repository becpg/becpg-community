/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

import fr.becpg.repo.product.formulation.score.RepContributionCalculator.CategoryWeight;
import fr.becpg.repo.product.formulation.score.RepContributionCalculator.Contribution;
import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Unit tests of {@link RepContributionCalculator} on the Citeo 2027 tariff of the fresh
 * products sector and the sales units of ticket #36915, whose expected amounts come from the
 * UVC simulator of the eco-organisation.
 *
 * @author matthieu
 */
public class RepContributionCalculatorTest {

	private static final String PACKAGING = "Emballage";

	private static final String CLEAR_PET = "6.1";

	private static final String RIGID_PP = "6.3.2";

	private static final String RIGID_PET = "6.3.3";

	private static final String RIGID_PS = "6.5.1";

	private static final String ALUMINIUM = "2";

	private static final String PAPER = "3";

	private static final String GLASS = "5";

	private static final String BEVERAGES = "S2";

	private static final String GROCERY = "S4";

	private static final String FRESH_PRODUCTS = "S5";

	private static final String BONUS_OFFPACK = "C27B_OFFPACK";

	private static final String BONUS_REFILL = "C27B_REFILL";

	private static final String BONUS_WEIGHT = "C27B_WEIGHT";

	private static final String BONUS_REDUCTION_ALT = "C27B_REDUCTION_ALT";

	private static final String BONUS_REUSE = "C27B_REUSE";

	private static final String MALUS_M10_NO_PREMIUM = "C27M_1008";

	private static final String MALUS_CUMULABLE_GROUP = "C27M_1009";

	private static final String MALUS_CUMULABLE_BOTTLE = "C27M_1010";

	private static final String MALUS_CUMULABLE_COMBINED = "C27M_2004";

	private static final String MALUS_M50_NO_PREMIUM = "C27M_1003";

	private static final String MALUS_M100_NO_PREMIUM = "C27M_100001";

	private RepContributionCalculator calculator;

	@Before
	public void setUp() {
		calculator = calculatorForSector(FRESH_PRODUCTS);
	}

	private RepContributionCalculator calculatorForSector(String sector) {
		return new RepContributionCalculator(tariffForSector(sector));
	}

	private RepTariffTable tariffForSector(String sector) {
		List<ScoreThresholdListDataItem> thresholds = new ArrayList<>();
		thresholds.add(line(PACKAGING, CLEAR_PET, 0.7319d));
		thresholds.add(line(PACKAGING, RIGID_PP, 0.8051d));
		thresholds.add(line(PACKAGING, RIGID_PET, 0.8416d));
		thresholds.add(line(PACKAGING, RIGID_PS, 0.8051d));
		thresholds.add(line(PACKAGING, ALUMINIUM, 0.2544d));
		thresholds.add(line(PACKAGING, PAPER, 0.2643d));
		thresholds.add(line(PACKAGING, GLASS, 0.0206d));
		thresholds.add(line(RepTariffTable.CATEGORY_DEFAULT_SECTOR, sector, null));
		thresholds.add(line(RepTariffTable.CATEGORY_SECTOR_UNIT, BEVERAGES, 0.001817d));
		thresholds.add(line(RepTariffTable.CATEGORY_SECTOR_UNIT, GROCERY, 0.001722d));
		thresholds.add(line(RepTariffTable.CATEGORY_SECTOR_UNIT, FRESH_PRODUCTS, 0.001303d));
		thresholds.add(step(1d, 5d, 0.65d));
		thresholds.add(step(5d, 9d, 0.30d));
		thresholds.add(step(9d, 14d, 0.20d));
		thresholds.add(step(14d, 16d, 0.10d));
		thresholds.add(step(16d, null, 0.05d));
		thresholds.add(line(RepTariffTable.CATEGORY_REUSE, null, 0.000131d));
		thresholds.add(line(RepTariffTable.CATEGORY_RECYCLED_PREMIUM, CLEAR_PET, 0.55d));
		thresholds.add(line(RepTariffTable.CATEGORY_RECYCLED_PREMIUM, RIGID_PET, 0.55d));
		thresholds.add(line(RepTariffTable.CATEGORY_PREMIUM_MIN_RATE, CLEAR_PET, BEVERAGES, 25d));
		thresholds.add(line(RepTariffTable.CATEGORY_BONUS, BONUS_OFFPACK, "awareness", 4d));
		thresholds.add(line(RepTariffTable.CATEGORY_BONUS, BONUS_REFILL, "reduction", 8d));
		thresholds.add(line(RepTariffTable.CATEGORY_BONUS, BONUS_WEIGHT, "reduction", 8d));
		thresholds.add(line(RepTariffTable.CATEGORY_BONUS, BONUS_REDUCTION_ALT, "reduction", 5d));
		thresholds.add(line(RepTariffTable.CATEGORY_BONUS, BONUS_REUSE, "reuse", 100d));
		thresholds.add(line(RepTariffTable.CATEGORY_MALUS, MALUS_M10_NO_PREMIUM, "m10|" + RepTariffTable.RESULT_NO_PREMIUM, 10d));
		thresholds.add(line(RepTariffTable.CATEGORY_MALUS, MALUS_CUMULABLE_GROUP, "m10", 25d));
		thresholds.add(line(RepTariffTable.CATEGORY_MALUS, MALUS_CUMULABLE_BOTTLE, "m10", 25d));
		thresholds.add(line(RepTariffTable.CATEGORY_MALUS, MALUS_CUMULABLE_COMBINED, "m10", 50d));
		thresholds.add(line(RepTariffTable.CATEGORY_MALUS, MALUS_M50_NO_PREMIUM, "m50|" + RepTariffTable.RESULT_NO_PREMIUM, 50d));
		thresholds.add(line(RepTariffTable.CATEGORY_MALUS, MALUS_M100_NO_PREMIUM, "m100|" + RepTariffTable.RESULT_NO_PREMIUM, 100d));
		ScoreThresholdListDataItem paperDiscount = line(RepTariffTable.CATEGORY_RECYCLED_DISCOUNT, PAPER, 10d);
		paperDiscount.setLowerBound(50d);
		thresholds.add(paperDiscount);
		ScoreThresholdListDataItem lightUnit = line(RepTariffTable.CATEGORY_LIGHT_UNIT, null, 0.05d);
		lightUnit.setUpperBound(0.1d);
		thresholds.add(lightUnit);

		ScoreDefinitionItem definition = new ScoreDefinitionItem();
		definition.setThresholdList(thresholds);
		return RepTariffTable.of(definition);
	}

	@Test
	public void theUnitsAreTariffedInTheSectorOfTheProduct() {
		RepContributionCalculator beverageProduct = new RepContributionCalculator(tariffForSector(FRESH_PRODUCTS), BEVERAGES);

		Contribution contribution = beverageProduct.contributionOf(Map.of(GLASS, weight(200d, null)), new PackagingUnitCount(1, 0));

		assertAmount("0.001817", contribution.units());
	}

	@Test
	public void thePremiumMinimumFollowsTheSectorOfTheProduct() {
		RepContributionCalculator beverageProduct = new RepContributionCalculator(tariffForSector(GROCERY), BEVERAGES);

		Contribution contribution = beverageProduct.contributionOf(Map.of(CLEAR_PET, weight(20d, 40d)), new PackagingUnitCount(1, 0));

		assertEquals(3d, contribution.recycledWeight(), 0.000001d);
	}

	@Test
	public void eachBonusFamilyStatesItsAmount() {
		Contribution contribution = calculator.contributionOf(jarWithPolypropyleneLid(), new PackagingUnitCount(3, 0),
				List.of(BONUS_OFFPACK, BONUS_REFILL), List.of());

		// K = 0.016821: awareness ROUNDUP(4 %) = 0.000673, reduction ROUNDUP(8 %) = 0.001346
		assertAmount("0.000673", contribution.bonusByFamily().get("awareness"));
		assertAmount("0.001346", contribution.bonusByFamily().get("reduction"));
	}

	@Test
	public void eachMalusGroupStatesItsAmountAndCancelsTheBonusAmounts() {
		Contribution contribution = calculator.contributionOf(jarWithHalfRecycledLid(), new PackagingUnitCount(3, 0),
				List.of(BONUS_OFFPACK), List.of(MALUS_CUMULABLE_GROUP, MALUS_M50_NO_PREMIUM));

		assertAmount("0.004291", contribution.malusByGroup().get("m10"));
		assertAmount("0.008581", contribution.malusByGroup().get("m50"));
		assertTrue(contribution.bonusByFamily().isEmpty());
	}

	@Test
	public void aJarItsSealAndItsHalfRecycledLid() {
		Map<String, CategoryWeight> categories = new LinkedHashMap<>();
		categories.put(RIGID_PP, weight(12d, null));
		categories.put(ALUMINIUM, weight(0.97d, null));
		categories.put(RIGID_PET, weight(4.9d, 50d));

		Contribution contribution = calculator.contributionOf(categories, new PackagingUnitCount(3, 0));

		assertAmount("0.009662", contribution.byCategory().get(RIGID_PP));
		assertAmount("0.000247", contribution.byCategory().get(ALUMINIUM));
		assertAmount("0.004124", contribution.byCategory().get(RIGID_PET));
		assertAmount("0.002997", contribution.units());
		assertAmount("0.000131", contribution.reuse());
		assertAmount("0.001348", contribution.premium());
		assertAmount("0.015813", contribution.net());
	}

	@Test
	public void aJarItsSealAndAPolypropyleneLid() {
		Map<String, CategoryWeight> categories = new LinkedHashMap<>();
		categories.put(RIGID_PP, weight(16.7d, null));
		categories.put(ALUMINIUM, weight(0.97d, null));

		Contribution contribution = calculator.contributionOf(categories, new PackagingUnitCount(3, 0));

		assertAmount("0.016821", contribution.net());
	}

	@Test
	public void aPackOfSixJarsCountsTwelveUnits() {
		Map<String, CategoryWeight> categories = new LinkedHashMap<>();
		categories.put(RIGID_PS, weight(24.9d, null));
		categories.put(PAPER, weight(1.62d, null));

		Contribution contribution = calculator.contributionOf(categories, new PackagingUnitCount(12, 0));

		assertAmount("0.007037", contribution.units());
		assertAmount("0.027644", contribution.net());
	}

	@Test
	public void aCartonOfMostlyRecycledFibresIsDiscountedByTenPercent() {
		Contribution contribution = calculator.contributionOf(Map.of(PAPER, weight(20d, 60d)), new PackagingUnitCount(1, 0));

		assertAmount("0.005286", contribution.byCategory().get(PAPER));
		assertAmount("0.000529", contribution.discount());
		assertAmount("0.006191", contribution.net());
	}

	@Test
	public void aCartonAtExactlyHalfRecycledFibresIsDiscounted() {
		Contribution contribution = calculator.contributionOf(Map.of(PAPER, weight(20d, 50d)), new PackagingUnitCount(1, 0));

		assertAmount("0.000529", contribution.discount());
	}

	@Test
	public void aCartonBelowHalfRecycledFibresIsNotDiscounted() {
		Contribution contribution = calculator.contributionOf(Map.of(PAPER, weight(20d, 40d)), new PackagingUnitCount(1, 0));

		assertAmount("0", contribution.discount());
		assertAmount("0.006720", contribution.net());
	}

	@Test
	public void recycledPlasticEarnsNoFibreDiscount() {
		Contribution contribution = calculator.contributionOf(Map.of(RIGID_PET, weight(4.9d, 80d)), new PackagingUnitCount(1, 0));

		assertAmount("0", contribution.discount());
	}

	@Test
	public void aLightUnitCostsAShareOfTheSectorContribution() {
		Contribution contribution = calculator.contributionOf(Map.of(RIGID_PP, weight(12d, null)), new PackagingUnitCount(1, 2));

		// 0.1303 cent for the unit, 2 x 5 % of 0.1303 cent for the light ones
		assertAmount("0.001434", contribution.units());
	}

	@Test
	public void aCategoryOutOfTheTariffIsNotCharged() {
		Contribution contribution = calculator.contributionOf(Map.of("9.9", weight(50d, null)), new PackagingUnitCount(1, 0));

		assertEquals(0, contribution.byCategory().size());
	}

	@Test
	public void aSalesUnitWithoutPackagingUnitPaysNeitherUnitNorReuse() {
		Contribution contribution = calculator.contributionOf(Map.of(RIGID_PP, weight(12d, null)), new PackagingUnitCount(0, 0));

		assertAmount("0", contribution.units());
		assertAmount("0", contribution.reuse());
		assertAmount("0.009662", contribution.net());
	}

	@Test
	public void aSingleBonusReducesTheGrossContribution() {
		Contribution contribution = calculator.contributionOf(jarWithPolypropyleneLid(), new PackagingUnitCount(3, 0),
				List.of(BONUS_OFFPACK), List.of());

		assertEquals(4d, contribution.bonusRate(), 0.000001d);
		assertAmount("0.000673", contribution.bonus());
		assertAmount("0.016148", contribution.net());
	}

	@Test
	public void twoBonusesOfTheSameFamilyKeepOnlyTheHighestRate() {
		Contribution contribution = calculator.contributionOf(jarWithPolypropyleneLid(), new PackagingUnitCount(3, 0),
				List.of(BONUS_REDUCTION_ALT, BONUS_REFILL, BONUS_WEIGHT), List.of());

		assertEquals(8d, contribution.bonusRate(), 0.000001d);
		assertAmount("0.001346", contribution.bonus());
		assertAmount("0.015475", contribution.net());
	}

	@Test
	public void bonusesOfDifferentFamiliesAddUp() {
		Contribution contribution = calculator.contributionOf(jarWithPolypropyleneLid(), new PackagingUnitCount(3, 0),
				List.of(BONUS_OFFPACK, BONUS_REFILL), List.of());

		assertEquals(12d, contribution.bonusRate(), 0.000001d);
		assertAmount("0.002019", contribution.bonus());
		assertAmount("0.014802", contribution.net());
	}

	@Test
	public void twoMalusesOfTheSameGroupKeepOnlyTheHighestRate() {
		Contribution contribution = calculator.contributionOf(jarWithPolypropyleneLid(), new PackagingUnitCount(3, 0),
				List.of(), List.of(MALUS_CUMULABLE_GROUP, MALUS_CUMULABLE_COMBINED));

		assertEquals(50d, contribution.malusRate(), 0.000001d);
		// ROUNDUP(0.016821 x 50 %, 6) = 0.008411
		assertAmount("0.008411", contribution.malus());
		assertAmount("0.025232", contribution.net());
	}

	@Test
	public void twoMalusesOfDifferentGroupsAddUpWithPerGroupRoundUp() {
		Contribution contribution = calculator.contributionOf(jarWithHalfRecycledLid(), new PackagingUnitCount(3, 0),
				List.of(), List.of(MALUS_CUMULABLE_GROUP, MALUS_M50_NO_PREMIUM));

		assertEquals(75d, contribution.malusRate(), 0.000001d);
		// K = 0.017161; m10: ROUNDUP(0.00429025) = 0.004291; m50: ROUNDUP(0.00858050) = 0.008581; sum = 0.012872
		assertAmount("0.012872", contribution.malus());
		assertTrue(contribution.premiumCancelled());
		assertAmount("0", contribution.premium());
		assertAmount("0.030033", contribution.net());
	}

	@Test
	public void reuseBonusOfOneHundredPercentGivesZero() {
		Contribution contribution = calculator.contributionOf(jarWithPolypropyleneLid(), new PackagingUnitCount(3, 0),
				List.of(BONUS_REUSE), List.of());

		assertEquals(100d, contribution.bonusRate(), 0.000001d);
		assertAmount("0.016821", contribution.bonus());
		assertAmount("0", contribution.net());
	}

	@Test
	public void bonusTotalIsCappedAtGrossAndFinalHasNoFloorAtZero() {
		Contribution withoutPremium = calculator.contributionOf(jarWithPolypropyleneLid(), new PackagingUnitCount(3, 0),
				List.of(BONUS_REUSE, BONUS_OFFPACK), List.of());

		assertEquals(100d, withoutPremium.bonusRate(), 0.000001d);
		assertAmount("0.016821", withoutPremium.bonus());
		assertAmount("0", withoutPremium.net());

		Contribution withPremium = calculator.contributionOf(jarWithHalfRecycledLid(), new PackagingUnitCount(3, 0),
				List.of(BONUS_REUSE, BONUS_OFFPACK), List.of());

		// K = 0.017161; bonus capped at K (0 before premium); final = 0 - 0.001348 = -0.001348
		assertEquals(100d, withPremium.bonusRate(), 0.000001d);
		assertAmount("0.017161", withPremium.bonus());
		assertAmount("0.001348", withPremium.premium());
		assertAmount("-0.001348", withPremium.net());
	}

	@Test
	public void anySelectedMalusCancelsAllBonuses() {
		Contribution contribution = calculator.contributionOf(jarWithPolypropyleneLid(), new PackagingUnitCount(3, 0),
				List.of(BONUS_REUSE, BONUS_REFILL, BONUS_OFFPACK), List.of(MALUS_CUMULABLE_BOTTLE));

		assertEquals(0d, contribution.bonusRate(), 0.000001d);
		assertAmount("0", contribution.bonus());
		// ROUNDUP(0.016821 x 25 %, 6) = 0.004206
		assertAmount("0.004206", contribution.malus());
		assertAmount("0.021027", contribution.net());
	}

	@Test
	public void aCumulableMalusKeepsTheRecycledPremiumButCancelsBonuses() {
		Contribution contribution = calculator.contributionOf(jarWithHalfRecycledLid(), new PackagingUnitCount(3, 0),
				List.of(BONUS_REFILL, BONUS_OFFPACK), List.of(MALUS_CUMULABLE_GROUP));

		assertEquals(0d, contribution.bonusRate(), 0.000001d);
		assertAmount("0", contribution.bonus());
		assertFalse(contribution.premiumCancelled());
		assertAmount("0.001348", contribution.premium());
		// K = 0.017161; ROUNDUP(0.017161 x 25 %, 6) = 0.004291; final = 0.017161 + 0.004291 - 0.001348 = 0.020104
		assertAmount("0.004291", contribution.malus());
		assertAmount("0.020104", contribution.net());
	}

	@Test
	public void aNonCumulableMalusCancelsBothBonusesAndTheRecycledPremium() {
		Contribution contribution = calculator.contributionOf(jarWithHalfRecycledLid(), new PackagingUnitCount(3, 0),
				List.of(BONUS_OFFPACK), List.of(MALUS_M50_NO_PREMIUM));

		assertEquals(0d, contribution.bonusRate(), 0.000001d);
		assertAmount("0", contribution.bonus());
		assertTrue(contribution.premiumCancelled());
		assertEquals(List.of(MALUS_M50_NO_PREMIUM), contribution.premiumCancellingMaluses());
		assertAmount("0", contribution.premium());
		assertAmount("0.008581", contribution.malus());
		assertAmount("0.025742", contribution.net());
	}

	@Test
	public void aLowerRateNonCumulableMalusInTheSameGroupStillCancelsThePremium() {
		Contribution contribution = calculator.contributionOf(jarWithHalfRecycledLid(), new PackagingUnitCount(3, 0),
				List.of(), List.of(MALUS_M10_NO_PREMIUM, MALUS_CUMULABLE_GROUP));

		assertEquals(25d, contribution.malusRate(), 0.000001d);
		assertAmount("0.004291", contribution.malus());
		assertTrue(contribution.premiumCancelled());
		assertEquals(List.of(MALUS_M10_NO_PREMIUM), contribution.premiumCancellingMaluses());
		assertAmount("0", contribution.premium());
		assertAmount("0.021452", contribution.net());
	}

	@Test
	public void clearPetBottleInBeverageSectorReceivesNoPremiumAtTwentyOrTwentyFivePercent() {
		RepContributionCalculator beverages = calculatorForSector(BEVERAGES);

		Contribution atTwenty = beverages.contributionOf(Map.of(CLEAR_PET, weight(20d, 20d)), new PackagingUnitCount(1, 0));
		assertAmount("0", atTwenty.premium());
		assertEquals(0d, atTwenty.recycledWeight(), 0.000001d);

		Contribution atTwentyFive = beverages.contributionOf(Map.of(CLEAR_PET, weight(20d, 25d)), new PackagingUnitCount(1, 0));
		assertAmount("0", atTwentyFive.premium());
		assertEquals(0d, atTwentyFive.recycledWeight(), 0.000001d);
	}

	@Test
	public void clearPetBottleInBeverageSectorReceivesPremiumOnlyOnTheShareAboveTwentyFivePercent() {
		RepContributionCalculator beverages = calculatorForSector(BEVERAGES);

		// 20 g bottle at 40 % recycled -> eligible weight = (40 % - 25 %) x 20 g = 3 g (15 % of bottle weight)
		Contribution contribution = beverages.contributionOf(Map.of(CLEAR_PET, weight(20d, 40d)), new PackagingUnitCount(1, 0));

		assertEquals(3d, contribution.recycledWeight(), 0.000001d);
		// 3 g x 0.55 EUR/kg = 0.001650 EUR
		assertAmount("0.001650", contribution.premium());
	}

	@Test
	public void clearPetInBeverageSectorGetsFullPremiumWhenItIsNotTheMainMaterial() {
		RepContributionCalculator beverages = calculatorForSector(BEVERAGES);
		Map<String, CategoryWeight> categories = new LinkedHashMap<>();
		categories.put(GLASS, weight(200d, null));
		categories.put(CLEAR_PET, weight(20d, 40d));

		Contribution contribution = beverages.contributionOf(categories, new PackagingUnitCount(2, 0));

		assertEquals(8d, contribution.recycledWeight(), 0.000001d);
		assertAmount("0.004400", contribution.premium());
	}

	@Test
	public void clearPetBottleInGrocerySectorReceivesPremiumOnWholeRecycledWeight() {
		RepContributionCalculator grocery = calculatorForSector(GROCERY);

		Contribution atTwenty = grocery.contributionOf(Map.of(CLEAR_PET, weight(20d, 20d)), new PackagingUnitCount(1, 0));
		assertEquals(4d, atTwenty.recycledWeight(), 0.000001d);
		assertAmount("0.002200", atTwenty.premium());

		Contribution atForty = grocery.contributionOf(Map.of(CLEAR_PET, weight(20d, 40d)), new PackagingUnitCount(1, 0));
		assertEquals(8d, atForty.recycledWeight(), 0.000001d);
		assertAmount("0.004400", atForty.premium());
	}

	@Test
	public void legacyBonusAndMalusCodesAreIgnored() {
		Contribution contribution = calculator.contributionOf(jarWithHalfRecycledLid(), new PackagingUnitCount(3, 0),
				List.of("bonus1", "bonus6"), List.of("malus1", "malus7"));

		assertEquals(0d, contribution.bonusRate(), 0.000001d);
		assertEquals(0d, contribution.malusRate(), 0.000001d);
		assertFalse(contribution.premiumCancelled());
		assertAmount("0.001348", contribution.premium());
		assertAmount("0.015813", contribution.net());
	}

	@Test
	public void aLegacyMalusCodeDoesNotCancelATwentyTwentySevenBonus() {
		Contribution contribution = calculator.contributionOf(jarWithPolypropyleneLid(), new PackagingUnitCount(3, 0),
				List.of(BONUS_OFFPACK), List.of("malus1"));

		assertEquals(4d, contribution.bonusRate(), 0.000001d);
		assertAmount("0.000673", contribution.bonus());
		assertAmount("0.016148", contribution.net());
	}

	private Map<String, CategoryWeight> jarWithHalfRecycledLid() {
		Map<String, CategoryWeight> categories = new LinkedHashMap<>();
		categories.put(RIGID_PP, weight(12d, null));
		categories.put(ALUMINIUM, weight(0.97d, null));
		categories.put(RIGID_PET, weight(4.9d, 50d));
		return categories;
	}

	private Map<String, CategoryWeight> jarWithPolypropyleneLid() {
		Map<String, CategoryWeight> categories = new LinkedHashMap<>();
		categories.put(RIGID_PP, weight(16.7d, null));
		categories.put(ALUMINIUM, weight(0.97d, null));
		return categories;
	}

	private void assertAmount(String expected, BigDecimal actual) {
		assertEquals(0, new BigDecimal(expected).compareTo(actual));
	}

	private CategoryWeight weight(double grams, Double recycledPercentage) {
		return new CategoryWeight(0d, 0d).plus(grams, recycledPercentage);
	}

	private ScoreThresholdListDataItem line(String category, String code, Double points) {
		return line(category, code, null, points);
	}

	private ScoreThresholdListDataItem line(String category, String code, String result, Double points) {
		ScoreThresholdListDataItem threshold = new ScoreThresholdListDataItem();
		threshold.setCategory(category);
		threshold.setNutCode(code);
		threshold.setResult(result);
		threshold.setPoints(points);
		return threshold;
	}

	private ScoreThresholdListDataItem step(Double from, Double to, double increment) {
		ScoreThresholdListDataItem threshold = line(RepTariffTable.CATEGORY_UNIT_STEP, null, increment);
		threshold.setLowerBound(from);
		threshold.setUpperBound(to);
		return threshold;
	}
}
