/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.alfresco.service.cmr.repository.NodeRef;

import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.formulation.PackagingElement;

/**
 * Checks the minimum recycled content of the plastic packaging under the PPWR, regulation
 * (EU) 2025/40, applicable from 2030.
 * <p>
 * The check is made element by element, never on an average: each plastic line of the
 * packaging gets its own verdict. In this order, an element in contact with a product whose
 * regulatory usage is exempt is exempt, an element lighter than the share of its packaging
 * unit the table sets is exempt, an element stating no recycled content is reported as such,
 * and any other element is compared with the minimum rate of its material.
 * <p>
 * The packaging unit of an element is its packaging level, a line stating none being primary.
 *
 * @author matthieu
 */
public final class PpwrRecycledContentCalculator {

	private static final double PERCENT = 100d;

	/** A share is compared to the millionth of a percent, finer than any weight is entered */
	private static final double SHARE_PRECISION = 1_000_000d;

	/**
	 * What the calculator needs to know of a packaging material.
	 */
	@FunctionalInterface
	public interface MaterialCodes {

		/**
		 * @param material a packaging material
		 * @return its code, {@code null} when it has none
		 */
		String codeOf(NodeRef material);
	}

	/**
	 * Outcome of the check of one element.
	 */
	public enum Status {
		/** The element holds at least the minimum rate */
		COMPLIANT,
		/** The element holds less than the minimum rate */
		BELOW_MINIMUM,
		/** The element states no recycled content */
		NOT_STATED,
		/** The element touches a product whose regulatory usage is exempt */
		EXEMPT_USAGE,
		/** The element weighs less than the exempt share of its packaging unit */
		EXEMPT_SMALL_PART;

		/**
		 * @return {@code true} when the element fails the rule
		 */
		public boolean isFailing() {
			return (this == BELOW_MINIMUM) || (this == NOT_STATED);
		}
	}

	/**
	 * Verdict on one plastic element.
	 *
	 * @param element the element checked
	 * @param status the outcome of the check
	 * @param requiredRate the minimum share of recycled plastic of the element, in percent
	 * @param unitShare the share of the element in the mass of its packaging unit, in percent,
	 *            {@code null} when the unit weighs nothing
	 */
	public record Verdict(PackagingElement element, Status status, double requiredRate, Double unitShare) {
	}

	private final PpwrRecycledContentTable table;

	private final MaterialCodes materials;

	/**
	 * <p>Constructor for PpwrRecycledContentCalculator.</p>
	 *
	 * @param table the minimum rates and the exemptions
	 * @param materials the codes of the packaging materials
	 */
	public PpwrRecycledContentCalculator(PpwrRecycledContentTable table, MaterialCodes materials) {
		this.table = table;
		this.materials = materials;
	}

	/**
	 * Checks every plastic element of a packaging.
	 *
	 * @param elements the elements of every packaging level of the product
	 * @param usageCodes the codes of the regulatory usages of the product
	 * @return one verdict per element whose material carries a minimum rate, in the order of
	 *         the elements
	 */
	public List<Verdict> verdictsOf(List<PackagingElement> elements, Collection<String> usageCodes) {
		Map<PackagingLevel, Double> unitMasses = massByLevel(elements);
		boolean usageExempt = table.exempts(usageCodes);
		List<Verdict> verdicts = new ArrayList<>();
		for (PackagingElement element : elements) {
			requiredRateOf(element).ifPresent(requiredRate -> verdicts
					.add(verdictOf(element, requiredRate, shareOf(element, unitMasses.get(levelOf(element))), usageExempt)));
		}
		return verdicts;
	}

	private Verdict verdictOf(PackagingElement element, double requiredRate, Double unitShare, boolean usageExempt) {
		return new Verdict(element, statusOf(element, usageExempt, requiredRate, unitShare), requiredRate, unitShare);
	}

	private Optional<Double> requiredRateOf(PackagingElement element) {
		if (element.material() == null) {
			return Optional.empty();
		}
		return table.minimumRateOf(materials.codeOf(element.material()), element.foodContact());
	}

	private Status statusOf(PackagingElement element, boolean usageExempt, double requiredRate, Double unitShare) {
		if (usageExempt && element.foodContact()) {
			return Status.EXEMPT_USAGE;
		}
		if ((unitShare != null) && (unitShare < table.smallPartShare())) {
			return Status.EXEMPT_SMALL_PART;
		}
		if (element.recycledPercentage() == null) {
			return Status.NOT_STATED;
		}
		return element.recycledPercentage() < requiredRate ? Status.BELOW_MINIMUM : Status.COMPLIANT;
	}

	private Map<PackagingLevel, Double> massByLevel(List<PackagingElement> elements) {
		Map<PackagingLevel, Double> masses = new EnumMap<>(PackagingLevel.class);
		for (PackagingElement element : elements) {
			masses.merge(levelOf(element), massOf(element), Double::sum);
		}
		return masses;
	}

	/**
	 * Share of an element in the mass of its packaging unit, cleared of the floating point
	 * noise of the sum so that an element of exactly the exempt share is not read as lighter.
	 */
	private Double shareOf(PackagingElement element, Double unitMass) {
		if ((unitMass == null) || (unitMass <= 0d)) {
			return null;
		}
		return Math.round(((massOf(element) * PERCENT) / unitMass) * SHARE_PRECISION) / SHARE_PRECISION;
	}

	private double massOf(PackagingElement element) {
		return element.unitWeight() * element.units();
	}

	private PackagingLevel levelOf(PackagingElement element) {
		return element.level() != null ? element.level() : PackagingLevel.Primary;
	}
}
