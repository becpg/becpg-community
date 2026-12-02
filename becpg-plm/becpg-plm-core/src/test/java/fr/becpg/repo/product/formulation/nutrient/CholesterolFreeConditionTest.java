package fr.becpg.repo.product.formulation.nutrient;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

import fr.becpg.repo.product.data.productList.NutListDataItem;

/**
 * Unit tests of the Canadian "free of cholesterol" conditions: less than 2 mg of cholesterol, at most
 * 2 g of saturated and trans fatty acids and at most 15 % of the energy from them.
 */
public class CholesterolFreeConditionTest {

	private static final double DELTA = 1e-9;

	private static final double FORTY_GRAM_SERVING = 0.04d;

	private final Map<String, NutListDataItem> lines = new HashMap<>();

	private void line(String nutCode, double valuePerHundredGrams, String unit) {
		lines.put(nutCode, NutListDataItem.build().withValue(valuePerHundredGrams).withUnit(unit));
	}

	@Test
	public void isMetBelowEveryThreshold() {
		line(NutrientCode.Cholesterol, 1.5d, "mg/100g");
		line(NutrientCode.FatSaturated, 1d, "g/100g");
		line(NutrientCode.Energykcal, 400d, "kcal/100g");

		assertTrue(CholesterolFreeCondition.of(lines, null).isMet());
	}

	@Test
	public void assessesTheAmountsOfTheServing() {
		line(NutrientCode.Cholesterol, 4.45d, "mg/100g");
		line(NutrientCode.FatSaturated, 4.4d, "g/100g");
		line(NutrientCode.Energykcal, 400d, "kcal/100g");

		CholesterolFreeCondition condition = CholesterolFreeCondition.of(lines, FORTY_GRAM_SERVING);

		assertEquals(1.78d, condition.cholesterol(), DELTA);
		assertEquals(1.76d, condition.saturatedAndTransFat(), DELTA);
		assertTrue(condition.isMet());
	}

	@Test
	public void addsTheTransFattyAcidsToTheSaturatedOnes() {
		line(NutrientCode.Cholesterol, 1d, "mg/100g");
		line(NutrientCode.FatSaturated, 1.5d, "g/100g");
		line(NutrientCode.FatTrans, 600d, "mg/100g");
		line(NutrientCode.Energykcal, 400d, "kcal/100g");

		assertFalse(CholesterolFreeCondition.of(lines, null).isMet());
	}

	@Test
	public void isNotMetFromTwoMilligramsOfCholesterol() {
		line(NutrientCode.Cholesterol, 2d, "mg/100g");
		line(NutrientCode.FatSaturated, 0d, "g/100g");

		assertFalse(CholesterolFreeCondition.of(lines, null).isMet());
	}

	@Test
	public void isNotMetWhenTheFattyAcidsBringMoreThanFifteenPercentOfTheEnergy() {
		line(NutrientCode.Cholesterol, 1d, "mg/100g");
		line(NutrientCode.FatSaturated, 2d, "g/100g");
		line(NutrientCode.Energykcal, 100d, "kcal/100g");

		assertFalse(CholesterolFreeCondition.of(lines, null).isMet());
	}

	@Test
	public void isNotMetWithoutSaturatedFattyAcidLine() {
		line(NutrientCode.Cholesterol, 1d, "mg/100g");

		assertFalse(CholesterolFreeCondition.of(lines, null).isMet());
	}

	@Test
	public void cannotBeAssessedWithoutCholesterolLine() {
		line(NutrientCode.FatSaturated, 1d, "g/100g");

		assertNull(CholesterolFreeCondition.of(lines, null));
	}
}
