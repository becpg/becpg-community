/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.report;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

import fr.becpg.repo.product.data.productList.CostListDataItem;

/**
 * Sums the costs a component brings to a line of the cost sheet (composition, packaging or process):
 * its variable costs of the type of the line, and its first-level costs as a fallback when no cost of
 * that type exists in the repository. Each column of the cost sheet gets its own sum, so the report
 * reads the cost of the line instead of the first row of the component's cost list (#38241).
 *
 * @author matthieu
 */
class ComponentCostSums {

	/**
	 * The cost columns written on the line, with the name of their report attribute.
	 */
	enum CostColumn {
		CURRENT("currentCost", null), PREVIOUS("previousCost", CostListDataItem::getPreviousValue),
		FUTURE("futureCost", CostListDataItem::getFutureValue), FUTURE2("futureCost2", CostListDataItem::getFutureValue2),
		FUTURE3("futureCost3", CostListDataItem::getFutureValue3), FUTURE4("futureCost4", CostListDataItem::getFutureValue4);

		private final String attribute;
		private final Function<CostListDataItem, Double> value;

		CostColumn(String attribute, Function<CostListDataItem, Double> value) {
			this.attribute = attribute;
			this.value = value;
		}

		String attribute() {
			return attribute;
		}
	}

	private static final int FIRST_LEVEL = 1;

	private final Map<CostColumn, Double> ofLineType = zeroSums();
	private final Map<CostColumn, Double> ofFirstLevel = zeroSums();

	/**
	 * Adds a variable cost of the component, in the currency of the product.
	 *
	 * @param cost the cost row of the component
	 * @param currentValue the current value of the row, already brought to the product (price lists), may be {@code null}
	 * @param ofLineTypeCost whether the cost is of the type of the line
	 */
	void add(CostListDataItem cost, Double currentValue, boolean ofLineTypeCost) {
		if (ofLineTypeCost) {
			addTo(ofLineType, cost, currentValue);
		} else if ((cost.getDepthLevel() == null) || (cost.getDepthLevel() == FIRST_LEVEL)) {
			addTo(ofFirstLevel, cost, currentValue);
		}
	}

	/**
	 * The report attributes of the line.
	 *
	 * @param byLineType {@code true} to give the costs of the type of the line, {@code false} for the first-level costs
	 * @return the value of each cost attribute, in column order
	 */
	Map<String, Double> attributes(boolean byLineType) {
		Map<CostColumn, Double> sums = byLineType ? ofLineType : ofFirstLevel;
		Map<String, Double> attributes = new LinkedHashMap<>();
		for (CostColumn column : CostColumn.values()) {
			attributes.put(column.attribute(), sums.get(column));
		}
		return attributes;
	}

	private static void addTo(Map<CostColumn, Double> sums, CostListDataItem cost, Double currentValue) {
		for (CostColumn column : CostColumn.values()) {
			Double value = column == CostColumn.CURRENT ? currentValue : column.value.apply(cost);
			if (value != null) {
				sums.merge(column, value, Double::sum);
			}
		}
	}

	private static Map<CostColumn, Double> zeroSums() {
		Map<CostColumn, Double> sums = new EnumMap<>(CostColumn.class);
		for (CostColumn column : CostColumn.values()) {
			sums.put(column, 0d);
		}
		return sums;
	}
}
