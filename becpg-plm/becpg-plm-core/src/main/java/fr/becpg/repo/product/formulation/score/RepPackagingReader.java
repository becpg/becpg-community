/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.QName;

import fr.becpg.model.PackModel;
import fr.becpg.repo.product.formulation.PackagingElement;

/**
 * Reads, for the packaging eco-organisation scores, what the repository says of a packaging
 * element: the Citeo category of its material and the flags set on its packaging.
 *
 * @author matthieu
 */
final class RepPackagingReader {

	private final NodeService nodeService;

	/**
	 * @param nodeService the service the properties are read with
	 */
	RepPackagingReader(NodeService nodeService) {
		this.nodeService = nodeService;
	}

	/**
	 * @param material a packaging material, may be {@code null}
	 * @return the Citeo category declared on the material, empty when none is
	 */
	Optional<String> categoryOf(NodeRef material) {
		if (material == null) {
			return Optional.empty();
		}
		String category = (String) nodeService.getProperty(material, PackModel.PROP_PACK_MATERIAL_ECOTAXE_CATEGORY);
		return ((category == null) || category.isBlank()) ? Optional.empty() : Optional.of(category.trim());
	}

	/**
	 * Weight of recycled material each category holds, by origin of that material.
	 *
	 * @param elements the packaging elements of a product
	 * @return for each category, the weight in grams of each origin, {@code null} standing for an unstated origin
	 */
	Map<String, Map<String, Double>> recycledWeightByOrigin(Collection<PackagingElement> elements) {
		Map<String, Map<String, Double>> weights = new LinkedHashMap<>();
		for (PackagingElement element : elements) {
			double recycled = element.productRecycledWeight();
			Optional<String> category = categoryOf(element.material());
			if ((recycled > 0d) && category.isPresent()) {
				weights.computeIfAbsent(category.get(), key -> new HashMap<>()).merge(element.recycledOrigin(), recycled, Double::sum);
			}
		}
		return weights;
	}

	/**
	 * @param node a node, may be {@code null}
	 * @param property a boolean property
	 * @return {@code true} when the property is set to true on the node
	 */
	boolean isFlagged(NodeRef node, QName property) {
		return (node != null) && Boolean.TRUE.equals(nodeService.getProperty(node, property));
	}
}
