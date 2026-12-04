/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.requirement;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.helper.MLTextHelper;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.ProductSpecificationData;
import fr.becpg.repo.product.data.productList.PackagingComponentListDataItem;
import fr.becpg.repo.product.formulation.PackagingComponentMaterials;
import fr.becpg.repo.regulatory.RequirementDataType;
import fr.becpg.repo.regulatory.RequirementListDataItem;
import fr.becpg.repo.regulatory.RequirementType;

/**
 * Checks packaging component requirements defined on product specifications against the
 * {@code pack:packagingComponentList} of a packaging entity.
 *
 * <p>Each specification line matches every declared component that satisfies all non-blank
 * criteria (component, material, product contact) and whose weight share in the packaging is
 * at least the minimum share stated on the specification line (if any). When a minimum
 * recycled percentage is set, components below the threshold or without a stated rate raise a
 * requirement; when no recycled percentage is set, any matching component raises a
 * requirement.</p>
 *
 * @author matthieu
 */
public class PackagingComponentRequirementScanner extends AbstractRequirementScanner<PackagingComponentListDataItem> {

	/** Message key when a component holds less recycled content than required by the specification */
	public static final String MESSAGE_BELOW_MINIMUM = "message.formulate.packagingComponent.belowMinimum";

	/** Message key when a component states no recycled content while the specification requires one */
	public static final String MESSAGE_NOT_STATED = "message.formulate.packagingComponent.notStated";

	/** Message key when a component matches a forbidden/restricted specification line */
	public static final String MESSAGE_FORBIDDEN = "message.formulate.packagingComponent.forbidden";

	private static final Log logger = LogFactory.getLog(PackagingComponentRequirementScanner.class);

	private static final double PERCENT = 100d;

	private static final double SHARE_PRECISION = 1_000_000d;

	private static final String ELEMENT_SEPARATOR = " / ";

	private static final String NO_NAME = "";

	/** {@inheritDoc} */
	@Override
	public List<RequirementListDataItem> checkRequirements(ProductData formulatedProduct, List<ProductSpecificationData> specifications) {
		List<RequirementListDataItem> results = new ArrayList<>();
		if ((formulatedProduct == null) || (specifications == null) || specifications.isEmpty()) {
			return results;
		}

		List<PackagingComponentListDataItem> components = PackagingComponentMaterials
				.declaredComponents(formulatedProduct.getPackagingComponentList());
		if (components.isEmpty()) {
			return results;
		}

		Map<ProductSpecificationData, List<PackagingComponentListDataItem>> specRequirements = extractRequirements(specifications);
		if (hasNoRequirements(specRequirements)) {
			return results;
		}

		double totalWeightKg = totalWeightKg(components);
		boolean sheetFoodContact = isSheetFoodContact(formulatedProduct.getNodeRef());

		for (Map.Entry<ProductSpecificationData, List<PackagingComponentListDataItem>> entry : specRequirements.entrySet()) {
			checkSpecification(formulatedProduct, entry.getKey(), entry.getValue(), components, totalWeightKg, sheetFoodContact, results);
		}
		return results;
	}

	private boolean hasNoRequirements(Map<ProductSpecificationData, List<PackagingComponentListDataItem>> specRequirements) {
		for (List<PackagingComponentListDataItem> list : specRequirements.values()) {
			if ((list != null) && !list.isEmpty()) {
				return false;
			}
		}
		return true;
	}

	private void checkSpecification(ProductData packaging, ProductSpecificationData specification,
			List<PackagingComponentListDataItem> requirements, List<PackagingComponentListDataItem> components,
			double totalWeightKg, boolean sheetFoodContact, List<RequirementListDataItem> results) {
		for (PackagingComponentListDataItem specItem : requirements) {
			if (!checkRegulatoryUsageMatch(specItem, packaging)) {
				continue;
			}
			for (PackagingComponentListDataItem component : components) {
				boolean foodContact = sheetFoodContact || Boolean.TRUE.equals(component.getFoodContact());
				if (matches(specItem, component, foodContact) && !isExemptByWeight(specItem, component, totalWeightKg)) {
					evaluateComponent(specItem, component, packaging, specification).ifPresent(results::add);
				}
			}
		}
	}

	private boolean isSheetFoodContact(NodeRef packagingNodeRef) {
		return (packagingNodeRef != null) && (mlNodeService != null)
				&& Boolean.TRUE.equals(mlNodeService.getProperty(packagingNodeRef, PLMModel.PROP_FOOD_CONTACT));
	}

	private boolean matches(PackagingComponentListDataItem specItem, PackagingComponentListDataItem component, boolean foodContact) {
		if ((specItem.getComponent() != null) && !specItem.getComponent().isBlank()
				&& !Objects.equals(specItem.getComponent().trim(), trim(component.getComponent()))) {
			return false;
		}
		if ((specItem.getMaterial() != null) && !Objects.equals(specItem.getMaterial(), component.getMaterial())) {
			return false;
		}
		if ((specItem.getFoodContact() != null) && (Boolean.TRUE.equals(specItem.getFoodContact()) != foodContact)) {
			return false;
		}
		return true;
	}

	private boolean isExemptByWeight(PackagingComponentListDataItem specItem, PackagingComponentListDataItem component, double totalWeightKg) {
		Double minShare = specItem.getPerc();
		if ((minShare == null) || (minShare <= 0d)) {
			return false;
		}
		Double share = weightShareOf(component, totalWeightKg);
		return (share != null) && (share < minShare);
	}

	private Double weightShareOf(PackagingComponentListDataItem component, double totalWeightKg) {
		if (component.getPerc() != null) {
			return component.getPerc();
		}
		if (totalWeightKg <= 0d) {
			return null;
		}
		double weightKg = PackagingComponentMaterials.weightInKg(component).doubleValue();
		return Math.round(((weightKg * PERCENT) / totalWeightKg) * SHARE_PRECISION) / SHARE_PRECISION;
	}

	private double totalWeightKg(List<PackagingComponentListDataItem> components) {
		BigDecimal total = BigDecimal.ZERO;
		for (PackagingComponentListDataItem component : components) {
			total = total.add(PackagingComponentMaterials.weightInKg(component));
		}
		return total.doubleValue();
	}

	private Optional<RequirementListDataItem> evaluateComponent(PackagingComponentListDataItem specItem,
			PackagingComponentListDataItem component, ProductData packaging, ProductSpecificationData specification) {
		Double requiredRecycled = specItem.getRecycledPerc();
		if (requiredRecycled != null) {
			if (component.getRecycledPerc() == null) {
				RequirementType type = specItem.getRegulatoryType() != null ? specItem.getRegulatoryType() : RequirementType.Tolerated;
				MLText defaultMsg = message(MESSAGE_NOT_STATED, elementName(packaging, component), materialName(component.getMaterial()),
						requiredRecycled);
				return Optional.of(buildRequirement(type, resolveMessage(specItem, defaultMsg), packaging, specItem, specification));
			}
			if (component.getRecycledPerc() < requiredRecycled) {
				RequirementType type = specItem.getRegulatoryType() != null ? specItem.getRegulatoryType() : RequirementType.Forbidden;
				MLText defaultMsg = message(MESSAGE_BELOW_MINIMUM, elementName(packaging, component), materialName(component.getMaterial()),
						component.getRecycledPerc(), requiredRecycled);
				return Optional.of(buildRequirement(type, resolveMessage(specItem, defaultMsg), packaging, specItem, specification));
			}
			return Optional.empty();
		}

		RequirementType type = specItem.getRegulatoryType() != null ? specItem.getRegulatoryType() : RequirementType.Forbidden;
		if ((RequirementType.Info == type) && !Boolean.TRUE.equals(addInfoReqCtrl)) {
			return Optional.empty();
		}
		MLText defaultMsg = message(MESSAGE_FORBIDDEN, elementName(packaging, component), materialName(component.getMaterial()));
		return Optional.of(buildRequirement(type, resolveMessage(specItem, defaultMsg), packaging, specItem, specification));
	}

	private RequirementListDataItem buildRequirement(RequirementType reqType, MLText message, ProductData packaging,
			PackagingComponentListDataItem specItem, ProductSpecificationData specification) {
		RequirementListDataItem req = RequirementListDataItem.build()
				.ofType(reqType)
				.withMessage(message)
				.ofDataType(RequirementDataType.Packaging)
				.withRegulatoryCode(extractRegulatoryId(specItem, specification));
		if (packaging.getNodeRef() != null) {
			req.addSource(packaging.getNodeRef());
		}
		if (logger.isDebugEnabled()) {
			logger.debug("Raised packaging component requirement: type=" + reqType + ", packaging=" + packaging.getName());
		}
		return req;
	}

	private MLText resolveMessage(PackagingComponentListDataItem specItem, MLText defaultMessage) {
		if ((specItem.getRegulatoryMessage() != null) && !MLTextHelper.isEmpty(specItem.getRegulatoryMessage())) {
			return specItem.getRegulatoryMessage();
		}
		return defaultMessage;
	}

	/**
	 * Builds a localized message for a requirement. Overridable in unit tests.
	 *
	 * @param key the message key
	 * @param arguments the message arguments
	 * @return the localized message
	 */
	protected MLText message(String key, Object... arguments) {
		return MLTextHelper.getI18NMessage(key, arguments);
	}

	private String elementName(ProductData packaging, PackagingComponentListDataItem component) {
		String packagingName = trim(packaging.getName());
		if (packagingName == null) {
			packagingName = trim(nameOf(packaging.getNodeRef()));
		}
		String componentLabel = trim(component.getComponent());
		if ((packagingName != null) && (componentLabel != null) && !packagingName.equals(componentLabel)) {
			return packagingName + ELEMENT_SEPARATOR + componentLabel;
		}
		if (packagingName != null) {
			return packagingName;
		}
		return componentLabel != null ? componentLabel : NO_NAME;
	}

	private String materialName(NodeRef material) {
		if ((material == null) || (mlNodeService == null)) {
			return NO_NAME;
		}
		Serializable name = mlNodeService.getProperty(material, BeCPGModel.PROP_LV_VALUE);
		if ((name == null) || name.toString().isBlank()) {
			String fallback = nameOf(material);
			return fallback != null ? fallback : NO_NAME;
		}
		return name.toString();
	}

	private String nameOf(NodeRef node) {
		if ((node == null) || (mlNodeService == null)) {
			return null;
		}
		Serializable name = mlNodeService.getProperty(node, ContentModel.PROP_NAME);
		return name != null ? name.toString() : null;
	}

	private String trim(String value) {
		return ((value == null) || value.isBlank()) ? null : value.trim();
	}

	/** {@inheritDoc} */
	@Override
	protected List<PackagingComponentListDataItem> getDataListVisited(ProductData productData) {
		return (productData != null) && (productData.getPackagingComponentList() != null)
				? productData.getPackagingComponentList()
				: new ArrayList<>();
	}

	/** {@inheritDoc} */
	@Override
	protected void mergeRequirements(List<PackagingComponentListDataItem> ret, List<PackagingComponentListDataItem> toAdd) {
		ret.addAll(toAdd);
	}
}
