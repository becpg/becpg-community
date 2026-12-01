/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.report;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.Test;

import fr.becpg.repo.product.report.LocalSemiFinishedLineCosts.Line;

/**
 * Unit tests of the cost sheet line of a local semi-finished product (#38241): it carries what its
 * children cost, so that its quantity for cost times its cost gives their total.
 *
 * @author matthieu
 */
public class LocalSemiFinishedLineCostsTest {

	private static final double DELTA = 1e-9;
	private static final String CURRENT = "currentCost";
	private static final String PREVIOUS = "previousCost";
	private static final String FUTURE4 = "futureCost4";

	@Test
	public void localSemiFinishedLineCarriesTheCostOfItsChildren() {
		Line filling = line("filling", null, 0.2387, 0d);
		Line cream = line("cream", "filling", 0.0999, 3d);
		Line lightCream = line("lightCream", "filling", 0.0385, 3d);

		Map<String, Map<String, Double>> costs = LocalSemiFinishedLineCosts.costsOfParentLines(List.of(filling, cream, lightCream));

		assertEquals((0.0999 * 3d) + (0.0385 * 3d), costs.get("filling").get(CURRENT) * 0.2387, DELTA);
	}

	@Test
	public void nestedLocalSemiFinishedIsCountedOnceInItsParent() {
		Line outer = line("outer", null, 2d, 0d);
		Line inner = line("inner", "outer", 1d, 0d);
		Line innerLeaf = line("innerLeaf", "inner", 1d, 4d);
		Line outerLeaf = line("outerLeaf", "outer", 1d, 6d);

		Map<String, Map<String, Double>> costs = LocalSemiFinishedLineCosts.costsOfParentLines(List.of(outer, inner, innerLeaf, outerLeaf));

		assertEquals(4d, costs.get("inner").get(CURRENT), DELTA);
		assertEquals((4d + 6d) / 2d, costs.get("outer").get(CURRENT), DELTA);
	}

	@Test
	public void linesWithoutChildrenKeepTheirOwnCosts() {
		Line semiFinished = line("semiFinished", null, 0.19, 5.069);
		Line rawMaterial = line("rawMaterial", null, 0.1, 2d);

		Map<String, Map<String, Double>> costs = LocalSemiFinishedLineCosts.costsOfParentLines(List.of(semiFinished, rawMaterial));

		assertTrue(costs.isEmpty());
	}

	@Test
	public void everyCostColumnIsCarriedToTheParent() {
		Line parent = line("parent", null, 1d, 0d);
		Line child = new Line("child", "parent", 0.5, Map.of(CURRENT, 2d, PREVIOUS, 4d, FUTURE4, 8d));

		Map<String, Double> costs = LocalSemiFinishedLineCosts.costsOfParentLines(List.of(parent, child)).get("parent");

		assertEquals(1d, costs.get(CURRENT), DELTA);
		assertEquals(2d, costs.get(PREVIOUS), DELTA);
		assertEquals(4d, costs.get(FUTURE4), DELTA);
	}

	@Test
	public void parentWithoutQuantityCostsNothing() {
		Line parent = line("parent", null, 0d, 0d);
		Line child = line("child", "parent", 1d, 3d);

		assertEquals(0d, LocalSemiFinishedLineCosts.costsOfParentLines(List.of(parent, child)).get("parent").get(CURRENT), DELTA);
	}

	private static Line line(String id, String parentId, double qtyForCost, double currentCost) {
		return new Line(id, parentId, qtyForCost, Map.of(CURRENT, currentCost));
	}
}
