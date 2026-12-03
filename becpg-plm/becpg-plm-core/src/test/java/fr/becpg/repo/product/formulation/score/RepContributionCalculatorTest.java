/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import static org.junit.Assert.assertEquals;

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

	private static final String RIGID_PP = "6.3.2";

	private static final String RIGID_PET = "6.3.3";

	private static final String RIGID_PS = "6.5.1";

	private static final String ALUMINIUM = "2";

	private static final String PAPER = "3";

	private static final String FRESH_PRODUCTS = "S5";

	private RepContributionCalculator calculator;

	@Before
	public void setUp() {
		List<ScoreThresholdListDataItem> thresholds = new ArrayList<>();
		thresholds.add(line(PACKAGING, RIGID_PP, 0.8051d));
		thresholds.add(line(PACKAGING, RIGID_PET, 0.8416d));
		thresholds.add(line(PACKAGING, RIGID_PS, 0.8051d));
		thresholds.add(line(PACKAGING, ALUMINIUM, 0.2544d));
		thresholds.add(line(PACKAGING, PAPER, 0.2643d));
		thresholds.add(line(RepTariffTable.CATEGORY_DEFAULT_SECTOR, FRESH_PRODUCTS, null));
		thresholds.add(line(RepTariffTable.CATEGORY_SECTOR_UNIT, FRESH_PRODUCTS, 0.001303d));
		thresholds.add(line(RepTariffTable.CATEGORY_SECTOR_UNIT, "S2", 0.001817d));
		thresholds.add(step(1d, 5d, 0.65d));
		thresholds.add(step(5d, 9d, 0.30d));
		thresholds.add(step(9d, 14d, 0.20d));
		thresholds.add(step(14d, 16d, 0.10d));
		thresholds.add(step(16d, null, 0.05d));
		thresholds.add(line(RepTariffTable.CATEGORY_REUSE, null, 0.000131d));
		thresholds.add(line(RepTariffTable.CATEGORY_RECYCLED_PREMIUM, RIGID_PET, 0.55d));
		ScoreThresholdListDataItem lightUnit = line(RepTariffTable.CATEGORY_LIGHT_UNIT, null, 0.05d);
		lightUnit.setUpperBound(0.1d);
		thresholds.add(lightUnit);

		ScoreDefinitionItem definition = new ScoreDefinitionItem();
		definition.setThresholdList(thresholds);
		calculator = new RepContributionCalculator(RepTariffTable.of(definition));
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

	private void assertAmount(String expected, BigDecimal actual) {
		assertEquals(0, new BigDecimal(expected).compareTo(actual));
	}

	private CategoryWeight weight(double grams, Double recycledPercentage) {
		return new CategoryWeight(0d, 0d).plus(grams, recycledPercentage);
	}

	private ScoreThresholdListDataItem line(String category, String code, Double points) {
		ScoreThresholdListDataItem threshold = new ScoreThresholdListDataItem();
		threshold.setCategory(category);
		threshold.setNutCode(code);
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
