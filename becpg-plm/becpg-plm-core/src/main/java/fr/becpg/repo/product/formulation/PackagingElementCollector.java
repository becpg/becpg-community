/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation;

import java.util.ArrayList;
import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.becpg.model.GS1Model;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.productList.PackMaterialListDataItem;
import fr.becpg.repo.product.data.productList.PackagingComponentListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.repo.repository.AlfrescoRepository;

/**
 * Lists the separable elements of the packaging of a product (see {@link PackagingElement}).
 * The packaging list is walked like the material formulation does: a packaging kit is unfolded
 * and a reused packaging is left out. A packaging detailed by a component list gives one
 * element per declared component; any other packaging gives one element per material, all
 * bearing the packaging feature of its sheet.
 *
 * @author matthieu
 */
@Service("packagingElementCollector")
public class PackagingElementCollector {

	private static final double GRAMS_PER_KILO = 1000d;

	private final AlfrescoRepository<ProductData> alfrescoRepository;

	private final NodeService nodeService;

	/**
	 * <p>Constructor for PackagingElementCollector.</p>
	 *
	 * @param alfrescoRepository the repository the packagings are read from
	 * @param nodeService a {@link org.alfresco.service.cmr.repository.NodeService} object
	 */
	@Autowired
	public PackagingElementCollector(@Qualifier("alfrescoRepository") AlfrescoRepository<ProductData> alfrescoRepository,
			@Qualifier("nodeService") NodeService nodeService) {
		this.alfrescoRepository = alfrescoRepository;
		this.nodeService = nodeService;
	}

	/**
	 * Elements brought by the packaging list of a product, every level included.
	 *
	 * @param product the product
	 * @return its elements, empty when its packaging list brings none
	 */
	public List<PackagingElement> elementsOf(ProductData product) {
		List<PackagingElement> elements = new ArrayList<>();
		addElements(product, elements);
		return elements;
	}

	/**
	 * Elements read from the material list of a product, for a product whose packaging is not
	 * described by a packaging list. Nothing tells its elements apart, so its materials all
	 * belong to one container, the product itself.
	 *
	 * @param product the product
	 * @return one element per material line, components of a composite left out
	 */
	public List<PackagingElement> materialElementsOf(ProductData product) {
		List<PackagingElement> elements = new ArrayList<>();
		for (PackMaterialListDataItem line : CompositePackMaterials.materialsOf(product.getPackMaterialList())) {
			elements.add(new PackagingElement(product.getNodeRef(), line.getPkgLevel(), null, line.getPmlMaterial(), weightOf(line)));
		}
		return elements;
	}

	private void addElements(ProductData product, List<PackagingElement> elements) {
		if (!product.hasPackagingListEl(FormulationFilters.EFFECTIVE_VARIANT_PACKAGING)) {
			return;
		}
		for (PackagingListDataItem line : product.getPackagingList(FormulationFilters.EFFECTIVE_VARIANT_PACKAGING)) {
			if ((line.getProduct() != null) && !Boolean.TRUE.equals(line.getIsRecycle())) {
				addElements(line, elements);
			}
		}
	}

	private void addElements(PackagingListDataItem line, List<PackagingElement> elements) {
		ProductData packaging = alfrescoRepository.findOne(line.getProduct());
		if (PLMModel.TYPE_PACKAGINGKIT.equals(nodeService.getType(line.getProduct()))) {
			addElements(packaging, elements);
		} else {
			elements.addAll(elementsOf(packaging, line.getPkgLevel()));
		}
	}

	private List<PackagingElement> elementsOf(ProductData packaging, PackagingLevel level) {
		List<PackagingComponentListDataItem> components = PackagingComponentMaterials.declaredComponents(packaging.getPackagingComponentList());
		if (!components.isEmpty()) {
			return componentElementsOf(packaging, level, components);
		}
		return sheetElementsOf(packaging, level);
	}

	private List<PackagingElement> componentElementsOf(ProductData packaging, PackagingLevel level, List<PackagingComponentListDataItem> components) {
		List<PackagingElement> elements = new ArrayList<>();
		for (PackagingComponentListDataItem component : components) {
			double weight = PackagingComponentMaterials.weightInKg(component).doubleValue() * GRAMS_PER_KILO;
			elements.add(new PackagingElement(packaging.getNodeRef(), level, blankToNull(component.getFeatureCode()), component.getMaterial(), weight));
		}
		return elements;
	}

	private List<PackagingElement> sheetElementsOf(ProductData packaging, PackagingLevel level) {
		NodeRef source = packaging.getNodeRef();
		String featureCode = blankToNull((String) nodeService.getProperty(source, GS1Model.PROP_PACKAGING_FEATURE_CODE));
		List<PackagingElement> elements = new ArrayList<>();
		for (PackMaterialListDataItem line : CompositePackMaterials.materialsOf(packaging.getPackMaterialList())) {
			elements.add(new PackagingElement(source, level, featureCode, line.getPmlMaterial(), weightOf(line)));
		}
		if (elements.isEmpty()) {
			elements.add(new PackagingElement(source, level, featureCode, null, 0d));
		}
		return elements;
	}

	private double weightOf(PackMaterialListDataItem line) {
		return line.getPmlWeight() != null ? line.getPmlWeight() : 0d;
	}

	private String blankToNull(String value) {
		return (value == null) || value.isBlank() ? null : value.trim();
	}
}
