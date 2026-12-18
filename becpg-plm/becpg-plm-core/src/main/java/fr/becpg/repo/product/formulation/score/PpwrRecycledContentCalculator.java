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
 * (EU) 2025/40, applicable from 2030, with the 2040 target reported for information only.
 * <p>
 * The check is made element by element, never on an average: each plastic line of the
 * packaging gets its own verdict. A container element (empty feature code) carried by a
 * packaging whose GS1 type is listed as a beverage container, for a product sold by volume
 * at most the configured maximum volume, receives the single-use beverage bottle minimum
 * rate whatever the plastic and the contact. In this order, an element in contact with a
 * product whose regulatory usage is exempt is exempt, an element lighter than the share of
 * its packaging unit the table sets is exempt, an element stating no recycled content is
 * reported as such, and any other element is compared with its minimum rate.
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
	 * What the calculator needs to know of a packaging sheet.
	 */
	@FunctionalInterface
	public interface PackagingTypes {

		/**
		 * @param packaging a packaging sheet
		 * @return its GS1 packaging type code, {@code null} when it states none
		 */
		String typeOf(NodeRef packaging);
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

		/**
		 * @return {@code true} when the element is exempt from the minimum rate
		 */
		public boolean isExempt() {
			return (this == EXEMPT_USAGE) || (this == EXEMPT_SMALL_PART);
		}
	}

	/**
	 * Verdict on one plastic element.
	 *
	 * @param element the element checked
	 * @param status the outcome of the 2030 check
	 * @param requiredRate the 2030 minimum share of recycled plastic of the element, in percent
	 * @param unitShare the share of the element in the mass of its packaging unit, in percent,
	 *            {@code null} when the unit weighs nothing
	 * @param requiredRate2040 the 2040 minimum share of recycled plastic, in percent,
	 *            {@code null} when the table states no 2040 rate for the element
	 * @param status2040 the outcome against the 2040 minimum, {@code null} when
	 *            {@code requiredRate2040} is {@code null}
	 */
	public record Verdict(PackagingElement element, Status status, double requiredRate, Double unitShare, Double requiredRate2040,
			Status status2040) {

		/**
		 * Verdict without 2040 target information.
		 *
		 * @param element the element checked
		 * @param status the outcome of the check
		 * @param requiredRate the minimum share of recycled plastic, in percent
		 * @param unitShare the share of the element in the mass of its packaging unit, in percent
		 */
		public Verdict(PackagingElement element, Status status, double requiredRate, Double unitShare) {
			this(element, status, requiredRate, unitShare, null, null);
		}
	}

	private final PpwrRecycledContentTable table;

	private final MaterialCodes materials;

	private final PackagingTypes packagingTypes;

	/**
	 * <p>Constructor for PpwrRecycledContentCalculator.</p>
	 *
	 * @param table the minimum rates and the exemptions
	 * @param materials the codes of the packaging materials
	 */
	public PpwrRecycledContentCalculator(PpwrRecycledContentTable table, MaterialCodes materials) {
		this(table, materials, packaging -> null);
	}

	/**
	 * <p>Constructor for PpwrRecycledContentCalculator.</p>
	 *
	 * @param table the minimum rates and the exemptions
	 * @param materials the codes of the packaging materials
	 * @param packagingTypes the GS1 packaging type codes of the packaging sheets
	 */
	public PpwrRecycledContentCalculator(PpwrRecycledContentTable table, MaterialCodes materials, PackagingTypes packagingTypes) {
		this.table = table;
		this.materials = materials;
		this.packagingTypes = packagingTypes;
	}

	/**
	 * Checks every plastic element of a packaging, for a product without beverage volume context.
	 *
	 * @param elements the elements of every packaging level of the product
	 * @param usageCodes the codes of the regulatory usages of the product
	 * @return one verdict per element whose material carries a minimum rate, in the order of
	 *         the elements
	 */
	public List<Verdict> verdictsOf(List<PackagingElement> elements, Collection<String> usageCodes) {
		return verdictsOf(elements, usageCodes, null);
	}

	/**
	 * Checks every plastic element of a packaging.
	 *
	 * @param elements the elements of every packaging level of the product
	 * @param usageCodes the codes of the regulatory usages of the product
	 * @param productVolumeLitres the net volume of the finished product in litres when sold by
	 *            volume, {@code null} otherwise
	 * @return one verdict per element whose material carries a minimum rate, in the order of
	 *         the elements
	 */
	public List<Verdict> verdictsOf(List<PackagingElement> elements, Collection<String> usageCodes, Double productVolumeLitres) {
		Map<PackagingLevel, Double> unitMasses = massByLevel(elements);
		boolean usageExempt = table.exempts(usageCodes);
		boolean beverageVolume = isBeverageVolume(productVolumeLitres);
		List<Verdict> verdicts = new ArrayList<>();
		for (PackagingElement element : elements) {
			evaluateElement(element, unitMasses, usageExempt, beverageVolume).ifPresent(verdicts::add);
		}
		return verdicts;
	}

	private Optional<Verdict> evaluateElement(PackagingElement element, Map<PackagingLevel, Double> unitMasses, boolean usageExempt,
			boolean beverageVolume) {
		String materialCode = materialCodeOf(element);
		if (!table.isPlastic(materialCode)) {
			return Optional.empty();
		}
		boolean beverageBottle = isBeverageBottle(element, beverageVolume);
		Optional<Double> requiredRate = requiredRateOf(materialCode, element.foodContact(), beverageBottle);
		if (requiredRate.isEmpty()) {
			return Optional.empty();
		}
		Double unitShare = shareOf(element, unitMasses.get(levelOf(element)));
		Status status = statusOf(element, usageExempt, requiredRate.get(), unitShare);
		Double requiredRate2040 = requiredRate2040Of(materialCode, element.foodContact(), beverageBottle).orElse(null);
		Status status2040 = requiredRate2040 != null ? statusOf(element, usageExempt, requiredRate2040, unitShare) : null;
		return Optional.of(new Verdict(element, status, requiredRate.get(), unitShare, requiredRate2040, status2040));
	}

	private String materialCodeOf(PackagingElement element) {
		return element.material() != null ? materials.codeOf(element.material()) : null;
	}

	private boolean isBeverageVolume(Double productVolumeLitres) {
		Optional<Double> maxVolume = table.beverageMaxVolume();
		return (productVolumeLitres != null) && (productVolumeLitres > 0d) && maxVolume.isPresent() && (productVolumeLitres <= maxVolume.get());
	}

	private boolean isBeverageBottle(PackagingElement element, boolean beverageVolume) {
		if (!beverageVolume || !isContainer(element) || (element.source() == null)) {
			return false;
		}
		return table.isBeverageContainerType(packagingTypes.typeOf(element.source()));
	}

	private boolean isContainer(PackagingElement element) {
		return (element.featureCode() == null) || element.featureCode().isBlank();
	}

	private Optional<Double> requiredRateOf(String materialCode, boolean foodContact, boolean beverageBottle) {
		if (beverageBottle && table.beverageRate().isPresent()) {
			return table.beverageRate();
		}
		return table.minimumRateOf(materialCode, foodContact);
	}

	private Optional<Double> requiredRate2040Of(String materialCode, boolean foodContact, boolean beverageBottle) {
		if (beverageBottle) {
			return table.beverageRate2040();
		}
		return table.minimumRate2040Of(materialCode, foodContact);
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
