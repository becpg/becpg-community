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
 * @author matthieu
 */
public record PackagingElement(NodeRef source, PackagingLevel level, String featureCode, NodeRef material, double weight, double unitWeight,
		double units, Double recycledPercentage, boolean foodContact, String label) {

	private static final double ONE_PIECE = 1d;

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
}
