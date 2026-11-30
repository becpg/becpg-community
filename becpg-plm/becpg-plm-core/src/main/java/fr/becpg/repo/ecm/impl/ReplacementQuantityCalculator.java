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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License along with beCPG. If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.repo.ecm.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.util.Pair;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.repo.repository.model.CompositionDataItem;

/**
 * Computes the quantity a change order gives to the line that replaces a
 * composition or packaging line.
 *
 * The replaced line keeps its own quantity. The lines of the other sources of
 * the replacement are added to it, so that several different components merged
 * into one target keep their total. Other lines of the same component (another
 * effectivity period, another level of a kit) are not added: each of them is
 * replaced on its own.
 *
 * @author matthieu
 */
final class ReplacementQuantityCalculator {

	private static final Log logger = LogFactory.getLog(ReplacementQuantityCalculator.class);

	private ReplacementQuantityCalculator() {
	}

	/**
	 * Sums the composition quantity taken over by the replacing line.
	 *
	 * @param sources the source components of the replacement
	 * @param replacedItem the composition line being replaced
	 * @param compoList the composition of the where used entity
	 * @param target the target component of the replacement
	 * @return the quantity, corrected by the density of the target line when it is one of the sources, and its unit
	 */
	static Pair<Double, ProductUnit> sumCompo(List<NodeRef> sources, CompoListDataItem replacedItem, List<CompoListDataItem> compoList,
			NodeRef target) {
		double qty = 0;
		double densityFactor = 1;
		ProductUnit targetUnit = ProductUnit.kg;

		for (CompoListDataItem line : findCountedLines(sources, replacedItem, compoList)) {
			Double lineQty = line.getQty();
			if (lineQty != null) {
				qty += lineQty;
			}
			if (Objects.equals(line.getComponent(), target)) {
				densityFactor = calculateDensityFactor(line, densityFactor);
				targetUnit = line.getCompoListUnit();
			}
		}

		return new Pair<>(qty * densityFactor, targetUnit);
	}

	/**
	 * Sums the packaging quantity taken over by the replacing line, converted to
	 * the unit of the replaced line.
	 *
	 * @param sources the source components of the replacement
	 * @param replacedItem the packaging line being replaced
	 * @param packagingList the packaging list of the where used entity
	 * @return the quantity and the unit of the last line counted
	 */
	static Pair<Double, ProductUnit> sumPackaging(List<NodeRef> sources, PackagingListDataItem replacedItem,
			List<PackagingListDataItem> packagingList) {
		double qty = 0;
		ProductUnit currentUnit = replacedItem.getPackagingListUnit();
		ProductUnit targetUnit = ProductUnit.kg;

		for (PackagingListDataItem line : findCountedLines(sources, replacedItem, packagingList)) {
			ProductUnit lineUnit = line.getPackagingListUnit();
			Double unitFactor = calculateUnitFactor(currentUnit, lineUnit);
			if ((unitFactor != null) && (line.getQty() != null)) {
				qty += line.getQty() * unitFactor;
				targetUnit = lineUnit;
			} else {
				warnLeftOut(line, unitFactor, currentUnit);
			}
		}

		return new Pair<>(qty, targetUnit);
	}

	/**
	 * Lists the lines whose quantity goes to the replacing line: the replaced
	 * line itself, then the lines of the other source components.
	 *
	 * @param sources the source components of the replacement
	 * @param replacedItem the line being replaced
	 * @param lines the lines of the same list in the where used entity
	 * @param <T> the type of line
	 * @return the lines to count, the replaced line first
	 */
	static <T extends CompositionDataItem> List<T> findCountedLines(List<NodeRef> sources, T replacedItem, List<T> lines) {
		List<T> countedLines = new ArrayList<>();
		countedLines.add(replacedItem);
		if (lines == null) {
			return countedLines;
		}
		for (T line : lines) {
			NodeRef component = line.getComponent();
			if ((component != null) && sources.contains(component) && !component.equals(replacedItem.getComponent())) {
				countedLines.add(line);
			}
		}
		return countedLines;
	}

	/**
	 * Gives the factor that converts a quantity from one packaging unit to
	 * another.
	 *
	 * @param unit1 the unit to convert to
	 * @param unit2 the unit to convert from
	 * @return the factor, or <code>null</code> when the units cannot be converted
	 */
	static Double calculateUnitFactor(ProductUnit unit1, ProductUnit unit2) {
		if (Objects.equals(unit1, unit2)) {
			return 1d;
		} else if ((unit1 == null) || (unit2 == null)) {
			return null;
		} else if (ProductUnit.kg.equals(unit1) && ProductUnit.g.equals(unit2)) {
			return 0.001d;
		} else if (ProductUnit.g.equals(unit1) && ProductUnit.kg.equals(unit2)) {
			return 1000d;
		}
		return null;
	}

	private static double calculateDensityFactor(CompoListDataItem line, double defaultFactor) {
		Double lineQty = line.getQty();
		Double qtySubFormula = line.getQtySubFormula();
		if ((lineQty != null) && (lineQty != 0d) && (qtySubFormula != null)) {
			return qtySubFormula / lineQty;
		}
		return defaultFactor;
	}

	private static void warnLeftOut(PackagingListDataItem line, Double unitFactor, ProductUnit currentUnit) {
		if (unitFactor != null) {
			logger.warn("Packaging line without quantity, left out of the replacement quantity: " + line.getNodeRef());
		} else {
			logger.warn("Cannot convert a packaging quantity from " + line.getPackagingListUnit() + " to " + currentUnit
					+ ", the line is left out of the replacement quantity: " + line.getNodeRef());
		}
	}
}
