/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.report;

import static org.junit.Assert.assertEquals;

import java.util.Map;

import org.junit.Test;

import fr.becpg.repo.product.data.productList.CostListDataItem;

/**
 * Unit tests of the costs a component brings to a line of the cost sheet (#38241): the line shows the sum
 * of the component's costs of its type, not the first row of the component's cost list.
 *
 * @author matthieu
 */
public class ComponentCostSumsTest {

	private static final double DELTA = 1e-9;
	private static final boolean OF_LINE_TYPE = true;
	private static final boolean OTHER_TYPE = false;

	@Test
	public void semiFinishedLineShowsItsCompositionCostWhenTheTotalComesFirst() {
		ComponentCostSums sums = new ComponentCostSums();
		sums.add(cost(1, 0d), 0d, OTHER_TYPE);
		sums.add(cost(1, 5.069d), 5.069d, OF_LINE_TYPE);

		assertEquals(5.069d, sums.attributes(true).get("currentCost"), DELTA);
	}

	@Test
	public void costsOfTheLineTypeAreAdded() {
		ComponentCostSums sums = new ComponentCostSums();
		sums.add(cost(1, 2d), 2d, OF_LINE_TYPE);
		sums.add(cost(1, 3d), 3d, OF_LINE_TYPE);

		assertEquals(5d, sums.attributes(true).get("currentCost"), DELTA);
	}

	@Test
	public void everyFutureColumnIsSummed() {
		CostListDataItem cost = cost(1, 1d);
		cost.setPreviousValue(0.5d);
		cost.setFutureValue(2d);
		cost.setFutureValue2(3d);
		cost.setFutureValue3(4d);
		cost.setFutureValue4(5d);
		ComponentCostSums sums = new ComponentCostSums();
		sums.add(cost, 1d, OF_LINE_TYPE);

		Map<String, Double> attributes = sums.attributes(true);

		assertEquals(Map.of("currentCost", 1d, "previousCost", 0.5d, "futureCost", 2d, "futureCost2", 3d, "futureCost3", 4d, "futureCost4", 5d),
				attributes);
	}

	@Test
	public void fallbackKeepsToTheFirstLevelCosts() {
		ComponentCostSums sums = new ComponentCostSums();
		sums.add(cost(1, 4d), 4d, OTHER_TYPE);
		sums.add(cost(2, 10d), 10d, OTHER_TYPE);
		sums.add(cost(null, 1d), 1d, OTHER_TYPE);

		assertEquals(5d, sums.attributes(false).get("currentCost"), DELTA);
	}

	@Test
	public void missingCurrentValueCountsForNothing() {
		ComponentCostSums sums = new ComponentCostSums();
		sums.add(cost(1, null), null, OF_LINE_TYPE);

		assertEquals(0d, sums.attributes(true).get("currentCost"), DELTA);
	}

	private static CostListDataItem cost(Integer depthLevel, Double value) {
		CostListDataItem cost = new CostListDataItem();
		cost.setValue(value);
		cost.setDepthLevel(depthLevel);
		return cost;
	}
}
