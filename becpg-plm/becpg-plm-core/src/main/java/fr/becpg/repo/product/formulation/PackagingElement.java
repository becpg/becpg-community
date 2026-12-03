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
 *
 * @param source the packaging the element belongs to, or the product itself when the element
 *            is only known by its material list
 * @param level the packaging level, {@code null} when the line states none
 * @param featureCode the GS1 packaging feature (lid, seal, cap), {@code null} for a container
 * @param material the material of the element, may be {@code null}
 * @param weight the weight of the element in grams, zero when unknown
 * @author matthieu
 */
public record PackagingElement(NodeRef source, PackagingLevel level, String featureCode, NodeRef material, double weight) {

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
