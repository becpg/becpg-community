/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation;

import org.alfresco.service.cmr.repository.NodeRef;

import fr.becpg.repo.product.data.constraints.PackagingLevel;

/**
 * One separable element of the packaging of a product: a jar, its seal, its lid. An element is
 * what the consumer can pull apart, whatever the way it was entered: a packaging of the
 * packaging list, a line of the component list of a packaging, or a line of a material list.
 * <p>
 * Lines sharing the same {@link #source()} and {@link #featureCode()} describe the materials of
 * one element: a jar made of two materials is two lines and one element.
 *
 * @param source the packaging the element belongs to, or the product itself when the element
 *            is only known by its material list
 * @param level the packaging level, {@code null} when the line states none
 * @param featureCode the GS1 packaging feature (lid, seal, cap), {@code null} for a container
 * @param material the material of the element, may be {@code null}
 * @param weight the weight this line brings to one packaging, in grams, zero when unknown
 * @param unitWeight the weight of one piece of the line, in grams, zero when unknown
 * @param units the number of pieces one product carries
 * @param recycledPercentage the share of recycled material, {@code null} when not stated
 * @param foodContact whether the element touches the product
 * @param label the name the element is entered under, may be {@code null}
 * @param recycledOrigin the origin of its recycled material ({@code Household}, {@code OtherStreams}, {@code NotEligible}),
 *            {@code null} when not stated
 * @author matthieu
 */
public record PackagingElement(NodeRef source, PackagingLevel level, String featureCode, NodeRef material, double weight, double unitWeight,
		double units, Double recycledPercentage, boolean foodContact, String label, String recycledOrigin) {

	private static final double ONE_PIECE = 1d;

	private static final double PERCENT = 100d;

	/**
	 * An element whose recycled material has no stated origin.
	 * @param source the packaging the element belongs to
	 * @param level the packaging level
	 * @param featureCode the GS1 packaging feature, {@code null} for a container
	 * @param material the material of the element
	 * @param weight the weight this line brings to one packaging, in grams
	 * @param unitWeight the weight of one piece of the line, in grams
	 * @param units the number of pieces one product carries
	 * @param recycledPercentage the share of recycled material, {@code null} when not stated
	 * @param foodContact whether the element touches the product
	 * @param label the name the element is entered under
	 */
	public PackagingElement(NodeRef source, PackagingLevel level, String featureCode, NodeRef material, double weight, double unitWeight,
			double units, Double recycledPercentage, boolean foodContact, String label) {
		this(source, level, featureCode, material, weight, unitWeight, units, recycledPercentage, foodContact, label, null);
	}

	/**
	 * An element known by its weight only: one piece, no recycled share stated, no food contact.
	 *
	 * @param source the packaging the element belongs to
	 * @param level the packaging level
	 * @param featureCode the GS1 packaging feature, {@code null} for a container
	 * @param material the material of the element
	 * @param weight the weight of the element in grams
	 */
	public PackagingElement(NodeRef source, PackagingLevel level, String featureCode, NodeRef material, double weight) {
		this(source, level, featureCode, material, weight, weight, ONE_PIECE, null, false, null);
	}

	/**
	 * Whether the element reaches the consumer. A line that states no level is primary, as
	 * for the tare.
	 *
	 * @return {@code true} for a primary element
	 */
	public boolean isPrimary() {
		return (level == null) || PackagingLevel.Primary.equals(level);
	}

	/**
	 * Weight the element brings to one product: the weight of a piece times the pieces it carries.
	 * @return the weight in grams
	 */
	public double productWeight() {
		return unitWeight * units;
	}

	/**
	 * Weight of recycled material the element brings to one product.
	 * @return the weight in grams, zero when no recycled share is stated
	 */
	public double productRecycledWeight() {
		return recycledPercentage != null ? (productWeight() * recycledPercentage) / PERCENT : 0d;
	}
}
