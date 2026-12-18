/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.report;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.becpg.model.PLMModel;
import fr.becpg.model.PackModel;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.productList.PackMaterialListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.repo.product.formulation.CompositePackMaterials;
import fr.becpg.repo.product.formulation.FormulationFilters;
import fr.becpg.repo.repository.AlfrescoRepository;

/**
 * Lists the professional packagings of products, as the Citeo Pro identification template
 * expects them: one packaging reference each, whatever the number of products using it.
 *
 * <p>A professional packaging is a packaging of the tertiary level of a product. A packaging kit
 * of that level is replaced by the packagings it holds, at any level. A packaging line marked
 * recycled is a reused packaging, already declared: it is left out.</p>
 *
 * @author matthieu
 */
@Service
public class CiteoProPackagingCollector {

	private static final double GRAMS_PER_KILO = 1000d;

	private final AlfrescoRepository<ProductData> alfrescoRepository;

	private final NodeService nodeService;

	/**
	 * @param alfrescoRepository the repository the products and packagings are read from
	 * @param nodeService the service the material categories are read with
	 */
	@Autowired
	public CiteoProPackagingCollector(@Qualifier("alfrescoRepository") AlfrescoRepository<ProductData> alfrescoRepository,
			@Qualifier("nodeService") NodeService nodeService) {
		this.alfrescoRepository = alfrescoRepository;
		this.nodeService = nodeService;
	}

	/**
	 * @param products the products
	 * @return each professional packaging of the products, in the order first met, with the products using it
	 */
	public Map<NodeRef, Set<NodeRef>> professionalPackagingsOf(Collection<NodeRef> products) {
		Map<NodeRef, Set<NodeRef>> packagings = new LinkedHashMap<>();
		for (NodeRef productNodeRef : products) {
			for (PackagingListDataItem line : packagingLinesOf(alfrescoRepository.findOne(productNodeRef))) {
				if (PackagingLevel.Tertiary.equals(line.getPkgLevel())) {
					addPackaging(line.getProduct(), productNodeRef, packagings);
				}
			}
		}
		return packagings;
	}

	/**
	 * Weight of one packaging by material column of the template, read from its material list.
	 *
	 * @param packagingNodeRef the packaging
	 * @return the weight in kilos of each column it fills
	 */
	public Map<CiteoProMaterialFamily, Double> weightsOf(NodeRef packagingNodeRef) {
		Map<CiteoProMaterialFamily, Double> weights = new EnumMap<>(CiteoProMaterialFamily.class);
		ProductData packaging = alfrescoRepository.findOne(packagingNodeRef);
		for (PackMaterialListDataItem line : CompositePackMaterials.materialsOf(packaging.getPackMaterialList())) {
			Optional<CiteoProMaterialFamily> family = familyOf(line.getPmlMaterial());
			if (family.isPresent() && (line.getPmlWeight() != null) && (line.getPmlWeight() > 0d)) {
				weights.merge(family.get(), line.getPmlWeight() / GRAMS_PER_KILO, Double::sum);
			}
		}
		return weights;
	}

	private void addPackaging(NodeRef packagingNodeRef, NodeRef productNodeRef, Map<NodeRef, Set<NodeRef>> packagings) {
		if (PLMModel.TYPE_PACKAGINGKIT.equals(nodeService.getType(packagingNodeRef))) {
			for (PackagingListDataItem line : packagingLinesOf(alfrescoRepository.findOne(packagingNodeRef))) {
				addPackaging(line.getProduct(), productNodeRef, packagings);
			}
		} else {
			packagings.computeIfAbsent(packagingNodeRef, key -> new LinkedHashSet<>()).add(productNodeRef);
		}
	}

	/**
	 * Packaging lines of a product that bring a packaging to declare: a line with a packaging, not marked recycled.
	 */
	private List<PackagingListDataItem> packagingLinesOf(ProductData product) {
		if ((product == null) || !product.hasPackagingListEl(FormulationFilters.EFFECTIVE_VARIANT_PACKAGING)) {
			return List.of();
		}
		List<PackagingListDataItem> lines = new ArrayList<>();
		for (PackagingListDataItem line : product.getPackagingList(FormulationFilters.EFFECTIVE_VARIANT_PACKAGING)) {
			if ((line.getProduct() != null) && !Boolean.TRUE.equals(line.getIsRecycle())) {
				lines.add(line);
			}
		}
		return lines;
	}

	private Optional<CiteoProMaterialFamily> familyOf(NodeRef material) {
		if (material == null) {
			return Optional.empty();
		}
		return CiteoProMaterialFamily.ofCategory((String) nodeService.getProperty(material, PackModel.PROP_PACK_MATERIAL_ECOTAXE_CATEGORY));
	}
}
