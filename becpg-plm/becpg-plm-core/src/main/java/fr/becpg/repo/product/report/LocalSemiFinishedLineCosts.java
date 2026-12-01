/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.report;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import fr.becpg.repo.product.report.ComponentCostSums.CostColumn;

/**
 * Gives the cost sheet line of a local semi-finished product the cost of the lines it holds (#38241).
 * <p>
 * A local semi-finished product has no cost list of its own: formulation costs its children, losses
 * included. On the cost sheet, the line of the parent carries what its children cost, divided by its own
 * quantity for cost so that quantity times cost gives the children's total. The composition total then
 * only adds the first-level lines. Nested local semi-finished products are handled bottom up.
 * </p>
 *
 * @author matthieu
 */
final class LocalSemiFinishedLineCosts {

	/**
	 * One line of the composition, as extracted on the cost sheet.
	 *
	 * @param id the identifier of the composition line
	 * @param parentId the identifier of the local semi-finished line holding it, {@code null} at first level
	 * @param qtyForCost the quantity of the line used to cost it
	 * @param costs the cost of the line for each cost column, by report attribute name
	 */
	record Line(String id, String parentId, double qtyForCost, Map<String, Double> costs) {
	}

	private LocalSemiFinishedLineCosts() {
	}

	/**
	 * Computes the costs of the lines that hold other lines.
	 *
	 * @param lines the composition lines, each parent before its children
	 * @return the costs of every parent line, by line identifier then report attribute name
	 */
	static Map<String, Map<String, Double>> costsOfParentLines(List<Line> lines) {
		Map<String, Map<String, Double>> childrenTotals = new HashMap<>();
		Map<String, Map<String, Double>> parentCosts = new LinkedHashMap<>();
		List<Line> bottomUp = new ArrayList<>(lines);
		Collections.reverse(bottomUp);
		for (Line line : bottomUp) {
			Map<String, Double> lineTotal = childrenTotals.get(line.id());
			if (lineTotal != null) {
				parentCosts.put(line.id(), perQtyForCost(lineTotal, line.qtyForCost()));
			} else {
				lineTotal = totalOf(line);
			}
			if (line.parentId() != null) {
				addTo(childrenTotals.computeIfAbsent(line.parentId(), id -> zeroTotals()), lineTotal);
			}
		}
		return parentCosts;
	}

	private static Map<String, Double> totalOf(Line line) {
		Map<String, Double> total = zeroTotals();
		for (CostColumn column : CostColumn.values()) {
			Double cost = line.costs().get(column.attribute());
			if (cost != null) {
				total.put(column.attribute(), cost * line.qtyForCost());
			}
		}
		return total;
	}

	private static Map<String, Double> perQtyForCost(Map<String, Double> total, double qtyForCost) {
		Map<String, Double> costs = new LinkedHashMap<>();
		for (Map.Entry<String, Double> column : total.entrySet()) {
			costs.put(column.getKey(), qtyForCost != 0d ? column.getValue() / qtyForCost : 0d);
		}
		return costs;
	}

	private static void addTo(Map<String, Double> totals, Map<String, Double> added) {
		for (Map.Entry<String, Double> column : added.entrySet()) {
			totals.merge(column.getKey(), column.getValue(), Double::sum);
		}
	}

	private static Map<String, Double> zeroTotals() {
		Map<String, Double> totals = new LinkedHashMap<>();
		for (CostColumn column : CostColumn.values()) {
			totals.put(column.attribute(), 0d);
		}
		return totals;
	}
}
