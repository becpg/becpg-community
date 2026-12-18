/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.service.cmr.repository.NodeRef;

import fr.becpg.repo.product.formulation.PackagingElement;

/**
 * Number of packaging units of a sales unit, as the eco-organisation counts them: one per
 * piece the consumer can pull apart. The units too light to be charged in full are counted
 * apart.
 *
 * @param units the packaging units charged in full
 * @param lightUnits the packaging units lighter than the limit of the tariff
 * @author matthieu
 */
public record PackagingUnitCount(int units, int lightUnits) {

	private record ElementKey(NodeRef source, String featureCode) {
	}

	private static final class Pieces {

		private double units = 0d;

		private double unitWeight = 0d;

		private void add(PackagingElement line) {
			units = Math.max(units, line.units());
			unitWeight += line.unitWeight();
		}
	}

	/**
	 * A count stated by the user, which stands for the whole sales unit.
	 *
	 * @param units the number of packaging units
	 * @return the count, without light unit
	 */
	public static PackagingUnitCount stated(int units) {
		return new PackagingUnitCount(units, 0);
	}

	/**
	 * Counts the packaging units of a list of elements. The lines of one element (same
	 * packaging, same packaging feature) are its materials and count once.
	 *
	 * @param elements the elements of the sales unit
	 * @param lightUnitWeight the weight in grams under which a unit is light, zero to count none apart
	 * @return the count
	 */
	public static PackagingUnitCount of(List<PackagingElement> elements, double lightUnitWeight) {
		Map<ElementKey, Pieces> pieces = new LinkedHashMap<>();
		for (PackagingElement line : elements) {
			pieces.computeIfAbsent(new ElementKey(line.source(), line.featureCode()), k -> new Pieces()).add(line);
		}
		int units = 0;
		int lightUnits = 0;
		for (Pieces element : pieces.values()) {
			int count = (int) Math.round(element.units);
			if ((element.unitWeight > 0d) && (element.unitWeight < lightUnitWeight)) {
				lightUnits += count;
			} else {
				units += count;
			}
		}
		return new PackagingUnitCount(units, lightUnits);
	}

	/**
	 * @return whether the sales unit carries any packaging unit
	 */
	public boolean isEmpty() {
		return (units + lightUnits) == 0;
	}
}
