package fr.becpg.repo.product.formulation;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import fr.becpg.repo.product.formulation.ComponentYieldLossBalance.WaterShare;

public class ComponentYieldLossBalanceTest {

	private static final double DELTA = 0.0000001d;

	private static final double COOKING_YIELD = 91.81d;

	private static final double COOKING_LOSS = 100d - COOKING_YIELD;

	private final ComponentYieldLossBalance balance = new ComponentYieldLossBalance();

	@Test
	public void singleWaterIngredientTakesTheWholeLineLoss() {
		WaterShare share = balance.registerLine(107.83d, COOKING_YIELD, List.of(39.39d));

		assertEquals(COOKING_LOSS, share.lossOf(39.39d), DELTA);
		assertEquals(0d, balance.getUnabsorbedLoss(), DELTA);
	}

	@Test
	public void lineWithoutWaterKeepsItsLossForTheRecipe() {
		balance.registerLine(1.0892d, COOKING_YIELD, Collections.emptyList());

		assertEquals(1.0892d * COOKING_LOSS, balance.getUnabsorbedLoss(), DELTA);
	}

	@Test
	public void unabsorbedLossesOfSeveralLinesAddUp() {
		balance.registerLine(2d, 90d, Collections.emptyList());
		balance.registerLine(4d, 75d, Collections.emptyList());
		balance.registerLine(10d, 80d, List.of(50d));

		assertEquals((2d * 10d) + (4d * 25d), balance.getUnabsorbedLoss(), DELTA);
	}

	@Test
	public void lineWithoutYieldLossLeavesNothingToAbsorb() {
		balance.registerLine(5d, 100d, Collections.emptyList());

		assertEquals(0d, balance.getUnabsorbedLoss(), DELTA);
	}

	@Test
	public void gainOfALineWithoutWaterIsNotTakenFromTheRecipe() {
		balance.registerLine(1.5d, 200d, Collections.emptyList());

		assertEquals(0d, balance.getUnabsorbedLoss(), DELTA);
	}

	@Test
	public void coProductLineWithoutWaterDoesNotOffsetTheLossOfTheOthers() {
		balance.registerLine(10d, 90d, Collections.emptyList());
		balance.registerLine(-10d, 90d, Collections.emptyList());

		assertEquals(10d * 10d, balance.getUnabsorbedLoss(), DELTA);
	}

	@Test
	public void lineWithoutIngredientIsIgnored() {
		WaterShare share = balance.ignoreLine();

		assertEquals(0d, share.lossOf(50d), DELTA);
		assertEquals(0d, balance.getUnabsorbedLoss(), DELTA);
	}

	@Test
	public void singleWaterIngredientTakesTheWholeLineGain() {
		WaterShare share = balance.registerLine(1.5d, 200d, List.of(10d));

		assertEquals(-100d, share.lossOf(10d), DELTA);
	}

	@Test
	public void severalWaterIngredientsShareTheLineLossOnce() {
		WaterShare share = balance.registerLine(10d, 90d, List.of(30d, 10d));

		assertEquals(7.5d, share.lossOf(30d), DELTA);
		assertEquals(2.5d, share.lossOf(10d), DELTA);
		assertEquals(10d, share.lossOf(30d) + share.lossOf(10d), DELTA);
	}

	@Test
	public void waterIngredientWithoutQuantityTakesNothingWhenAnotherHoldsWater() {
		WaterShare share = balance.registerLine(10d, 90d, Arrays.asList(20d, 0d));

		assertEquals(10d, share.lossOf(20d), DELTA);
		assertEquals(0d, share.lossOf(0d), DELTA);
	}

	@Test
	public void waterIngredientsWithoutQuantityShareTheLineLossEvenly() {
		WaterShare share = balance.registerLine(10d, 90d, Arrays.asList(0d, 0d));

		assertEquals(5d, share.lossOf(0d), DELTA);
		assertEquals(0d, balance.getUnabsorbedLoss(), DELTA);
	}

	@Test
	public void singleWaterIngredientWithoutQuantityStillTakesTheLineLoss() {
		WaterShare share = balance.registerLine(10d, 90d, List.of(0d));

		assertEquals(10d, share.lossOf(0d), DELTA);
	}
}
