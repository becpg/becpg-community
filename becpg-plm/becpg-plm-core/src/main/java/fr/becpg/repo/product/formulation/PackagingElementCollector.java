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
import fr.becpg.repo.product.data.constraints.ProductUnit;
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

	private static final double ONE_PIECE = 1d;

	private final AlfrescoRepository<ProductData> alfrescoRepository;

	private final NodeService nodeService;

	/**
	 * A packaging of the packaging list, with what its line says of it.
	 *
	 * @param packaging the packaging
	 * @param level the level of its line
	 * @param pieces the number of packagings one product carries
	 */
	private record UsedPackaging(ProductData packaging, PackagingLevel level, double pieces) {
	}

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
		addElements(product, ONE_PIECE, elements);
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
			elements.add(new PackagingElement(product.getNodeRef(), line.getPkgLevel(), null, line.getPmlMaterial(), weightOf(line), weightOf(line),
					ONE_PIECE, line.getPmlRecycledPercentage(), false, null));
		}
		return elements;
	}

	private void addElements(ProductData product, double pieces, List<PackagingElement> elements) {
		if (!product.hasPackagingListEl(FormulationFilters.EFFECTIVE_VARIANT_PACKAGING)) {
			return;
		}
		for (PackagingListDataItem line : product.getPackagingList(FormulationFilters.EFFECTIVE_VARIANT_PACKAGING)) {
			if ((line.getProduct() != null) && !Boolean.TRUE.equals(line.getIsRecycle())) {
				ProductData packaging = alfrescoRepository.findOne(line.getProduct());
				addElements(line, packaging, pieces * piecesOf(product, line, packaging), elements);
			}
		}
	}

	private void addElements(PackagingListDataItem line, ProductData packaging, double pieces, List<PackagingElement> elements) {
		if (PLMModel.TYPE_PACKAGINGKIT.equals(nodeService.getType(line.getProduct()))) {
			addElements(packaging, pieces, elements);
		} else {
			elements.addAll(elementsOf(new UsedPackaging(packaging, line.getPkgLevel(), pieces)));
		}
	}

	private List<PackagingElement> elementsOf(UsedPackaging used) {
		List<PackagingComponentListDataItem> components = PackagingComponentMaterials
				.declaredComponents(used.packaging().getPackagingComponentList());
		if (!components.isEmpty()) {
			return componentElementsOf(used, components);
		}
		return sheetElementsOf(used);
	}

	private List<PackagingElement> componentElementsOf(UsedPackaging used, List<PackagingComponentListDataItem> components) {
		NodeRef source = used.packaging().getNodeRef();
		boolean sheetFoodContact = isFoodContact(source);
		List<PackagingElement> elements = new ArrayList<>();
		for (PackagingComponentListDataItem component : components) {
			double weight = PackagingComponentMaterials.weightInKg(component).doubleValue() * GRAMS_PER_KILO;
			double componentPieces = piecesOf(component);
			boolean foodContact = sheetFoodContact || Boolean.TRUE.equals(component.getFoodContact());
			elements.add(new PackagingElement(source, used.level(), blankToNull(component.getFeatureCode()), component.getMaterial(), weight,
					weight / componentPieces, used.pieces() * componentPieces, component.getRecycledPerc(), foodContact, component.getComponent(),
					blankToNull(component.getRecycledOrigin())));
		}
		return elements;
	}

	private List<PackagingElement> sheetElementsOf(UsedPackaging used) {
		NodeRef source = used.packaging().getNodeRef();
		String featureCode = blankToNull((String) nodeService.getProperty(source, GS1Model.PROP_PACKAGING_FEATURE_CODE));
		boolean foodContact = isFoodContact(source);
		String label = used.packaging().getName();
		List<PackagingElement> elements = new ArrayList<>();
		for (PackMaterialListDataItem line : CompositePackMaterials.materialsOf(used.packaging().getPackMaterialList())) {
			elements.add(new PackagingElement(source, used.level(), featureCode, line.getPmlMaterial(), weightOf(line), weightOf(line),
					used.pieces(), line.getPmlRecycledPercentage(), foodContact, label));
		}
		if (elements.isEmpty()) {
			elements.add(new PackagingElement(source, used.level(), featureCode, null, 0d, 0d, used.pieces(), null, foodContact, label));
		}
		return elements;
	}

	private boolean isFoodContact(NodeRef packaging) {
		return Boolean.TRUE.equals(nodeService.getProperty(packaging, PLMModel.PROP_FOOD_CONTACT));
	}

	/**
	 * Number of packagings of a line one product carries, read as the formulation reads it: a quantity in pieces
	 * ({@code P}), or one packaging for that many products ({@code PP}), divided by the products per case for the
	 * secondary level and per pallet for the tertiary level.
	 */
	private double piecesOf(ProductData product, PackagingListDataItem line, ProductData packaging) {
		boolean counted = (line.getQty() != null) && (line.getQty() > 0d)
				&& (ProductUnit.P.equals(line.getPackagingListUnit()) || ProductUnit.PP.equals(line.getPackagingListUnit()));
		if (!counted) {
			return ONE_PIECE;
		}
		Double pieces = FormulationHelper.getQtyForProductByPackagingLevel(product, line, packaging);
		return (pieces != null) && (pieces > 0d) ? pieces : ONE_PIECE;
	}

	private double piecesOf(PackagingComponentListDataItem component) {
		return (component.getQty() != null) && (component.getQty() > 0d) ? component.getQty() : ONE_PIECE;
	}

	private double weightOf(PackMaterialListDataItem line) {
		return line.getPmlWeight() != null ? line.getPmlWeight() : 0d;
	}

	private String blankToNull(String value) {
		return (value == null) || value.isBlank() ? null : value.trim();
	}
}
