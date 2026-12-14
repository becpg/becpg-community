/*******************************************************************************
 * Copyright (C) 2010-2026 beCPG.
 *
 * This file is part of beCPG
 *
 * beCPG is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * beCPG is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License along with beCPG.
 * If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.repo.product.formulation;

import java.util.List;

/**
 * Balances the water lost or gained by the yield set on the composition lines of a recipe.
 * <p>
 * The yield of a composition line is a loss (or a gain) of water: the dry matter of the component is kept.
 * The loss of a line is taken once from the water ingredients of its component, shared by their percentages.
 * When the component holds no water ingredient, the loss is kept here so that it can be taken from the water
 * of the whole recipe instead of being dropped, which left the "with yield" column above 100 % (see #39057).
 * A line with a negative quantity (co-product) takes nothing from the recipe: it must not offset the loss
 * of the other lines.
 * <p>
 * Not thread-safe: one instance is used per formulation of a product.
 *
 * @author matthieu
 */
public class ComponentYieldLossBalance {

	private static final double FULL_YIELD = 100d;

	private double unabsorbedLoss = 0d;

	/**
	 * Registers a composition line and tells how its yield loss is shared between its water ingredients.
	 *
	 * @param qty the quantity of the component put in the recipe, in kg
	 * @param yieldPerc the yield of the line, in percent
	 * @param waterPercentages the percentage of each water ingredient of the component
	 * @return the share of the loss each water ingredient of the line takes
	 */
	public WaterShare registerLine(double qty, double yieldPerc, List<Double> waterPercentages) {
		double lossPerc = FULL_YIELD - yieldPerc;
		double totalWaterPerc = 0d;
		for (Double waterPercentage : waterPercentages) {
			if ((waterPercentage != null) && (waterPercentage > 0d)) {
				totalWaterPerc += waterPercentage;
			}
		}
		if (waterPercentages.isEmpty() && (lossPerc > 0d) && (qty > 0d)) {
			unabsorbedLoss += qty * lossPerc;
		}
		return new WaterShare(lossPerc, totalWaterPerc, waterPercentages.size());
	}

	/**
	 * Gives the share of a composition line whose component lists no ingredient: nothing is known of what
	 * it loses, so its loss is not taken from the water of the recipe.
	 *
	 * @return a share without loss
	 */
	public WaterShare ignoreLine() {
		return new WaterShare(0d, 0d, 0);
	}

	/**
	 * Gives the loss of the lines whose component holds no water ingredient.
	 *
	 * @return the loss no water ingredient absorbed, in kg multiplied by percent like the ingredient totals
	 */
	public double getUnabsorbedLoss() {
		return unabsorbedLoss;
	}

	/**
	 * The way the yield loss of one composition line is shared between the water ingredients of its component.
	 *
	 * @param lossPerc the loss of the line in percent of the component, negative when the yield is above 100 %
	 * @param totalWaterPerc the sum of the positive percentages of the water ingredients
	 * @param waterCount the number of water ingredients of the component
	 */
	public record WaterShare(double lossPerc, double totalWaterPerc, int waterCount) {

		/**
		 * Gives the part of the line loss a water ingredient takes: all of it when it is the only water
		 * ingredient, a part in proportion to its percentage otherwise.
		 *
		 * @param waterPercentage the percentage of the water ingredient in the component
		 * @return the loss to take from this ingredient, in percent of the component
		 */
		public double lossOf(Double waterPercentage) {
			if (waterCount <= 1) {
				return lossPerc;
			}
			if (totalWaterPerc <= 0d) {
				return lossPerc / waterCount;
			}
			if ((waterPercentage == null) || (waterPercentage <= 0d)) {
				return 0d;
			}
			return (lossPerc * waterPercentage) / totalWaterPerc;
		}
	}
}
