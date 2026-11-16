package fr.becpg.repo.product.formulation;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import fr.becpg.repo.product.data.productList.PackMaterialListDataItem;

/**
 * Composite packaging materials of a material list. A composite (layers that cannot
 * be separated, such as a PET/PE lidding film) is a line with component lines under
 * it. The composite counts as one material: its weight and its share of the tare are
 * the sums of its components, its recycled and bio-based shares are their
 * weight-weighted averages, while the component lines only detail it and must never
 * be counted on their own.
 *
 * @author matthieu
 */
public final class CompositePackMaterials {

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100d);

	private CompositePackMaterials() {
		// Static helper
	}

	/**
	 * Whether the line details a composite material instead of standing for a material
	 * of its own.
	 *
	 * @param packMaterial a material line
	 * @return {@code true} for a component line
	 */
	public static boolean isComponent(PackMaterialListDataItem packMaterial) {
		return packMaterial.getParent() != null;
	}

	/**
	 * The materials to count in a list: every line but the components of a composite.
	 *
	 * @param packMaterials the material list, may be {@code null}
	 * @return the mono-material and composite lines
	 */
	public static List<PackMaterialListDataItem> materialsOf(List<PackMaterialListDataItem> packMaterials) {
		List<PackMaterialListDataItem> materials = new ArrayList<>();
		if (packMaterials != null) {
			for (PackMaterialListDataItem packMaterial : packMaterials) {
				if (!isComponent(packMaterial)) {
					materials.add(packMaterial);
				}
			}
		}
		return materials;
	}

	/**
	 * The component lines of a composite.
	 *
	 * @param composite the candidate composite line
	 * @param packMaterials the material list it belongs to
	 * @return its components, empty for a mono-material
	 */
	public static List<PackMaterialListDataItem> componentsOf(PackMaterialListDataItem composite, List<PackMaterialListDataItem> packMaterials) {
		List<PackMaterialListDataItem> components = new ArrayList<>();
		for (PackMaterialListDataItem packMaterial : packMaterials) {
			if (isComponent(packMaterial) && isSameLine(packMaterial.getParent(), composite)) {
				components.add(packMaterial);
			}
		}
		return components;
	}

	/**
	 * Computes every composite line of the list from its components.
	 *
	 * @param packMaterials the material list, may be {@code null}
	 */
	public static void rollUp(List<PackMaterialListDataItem> packMaterials) {
		if (packMaterials == null) {
			return;
		}
		for (PackMaterialListDataItem packMaterial : packMaterials) {
			rollUp(packMaterial, packMaterials);
		}
	}

	/**
	 * Computes a composite line from its components, leaving a mono-material untouched.
	 *
	 * @param composite the candidate composite line
	 * @param packMaterials the material list it belongs to
	 */
	public static void rollUp(PackMaterialListDataItem composite, List<PackMaterialListDataItem> packMaterials) {
		List<PackMaterialListDataItem> components = componentsOf(composite, packMaterials);
		if (!components.isEmpty()) {
			rollUpComponents(composite, components);
		}
	}

	/**
	 * Whether one of the components of the line was entered by hand. Such a composite is
	 * described by the user and is never computed from the packaging of the product.
	 *
	 * @param composite the candidate composite line
	 * @param packMaterials the material list it belongs to
	 * @return {@code true} when a component is a manual line
	 */
	public static boolean hasManualComponent(PackMaterialListDataItem composite, List<PackMaterialListDataItem> packMaterials) {
		for (PackMaterialListDataItem component : componentsOf(composite, packMaterials)) {
			if (Boolean.TRUE.equals(component.getIsManual())) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Inserts new component lines right after the composite and its existing components, so
	 * that the list keeps every composite followed by its components.
	 *
	 * @param packMaterials the material list holding the composite
	 * @param composite the composite line
	 * @param newComponents the component lines to insert
	 */
	public static void addComponents(List<PackMaterialListDataItem> packMaterials, PackMaterialListDataItem composite,
			List<PackMaterialListDataItem> newComponents) {
		int insertionIndex = packMaterials.size();
		for (int i = 0; i < packMaterials.size(); i++) {
			PackMaterialListDataItem packMaterial = packMaterials.get(i);
			if ((packMaterial == composite) || (isComponent(packMaterial) && isSameLine(packMaterial.getParent(), composite))) {
				insertionIndex = i + 1;
			}
		}
		packMaterials.addAll(insertionIndex, newComponents);
	}

	private static void rollUpComponents(PackMaterialListDataItem composite, List<PackMaterialListDataItem> components) {
		BigDecimal weight = BigDecimal.ZERO;
		BigDecimal recycledWeight = BigDecimal.ZERO;
		BigDecimal bioBasedWeight = BigDecimal.ZERO;

		for (PackMaterialListDataItem component : components) {
			if (component.getPmlWeight() != null) {
				BigDecimal componentWeight = BigDecimal.valueOf(component.getPmlWeight());
				weight = weight.add(componentWeight);
				recycledWeight = recycledWeight.add(shareOf(componentWeight, component.getPmlRecycledPercentage()));
				bioBasedWeight = bioBasedWeight.add(shareOf(componentWeight, component.getPmlBioBasedPercentage()));
			}
		}

		composite.setPmlWeight(weight.doubleValue());
		composite.setPmlPerc(tareShareOf(components));
		composite.setPmlRecycledPercentage(percentageOf(recycledWeight, weight));
		composite.setPmlBioBasedPercentage(percentageOf(bioBasedWeight, weight));
	}

	private static Double tareShareOf(List<PackMaterialListDataItem> components) {
		BigDecimal tareShare = null;
		for (PackMaterialListDataItem component : components) {
			if (component.getPmlPerc() != null) {
				BigDecimal componentShare = BigDecimal.valueOf(component.getPmlPerc());
				tareShare = tareShare == null ? componentShare : tareShare.add(componentShare);
			}
		}
		return tareShare != null ? tareShare.doubleValue() : null;
	}

	private static BigDecimal shareOf(BigDecimal weight, Double percentage) {
		if (percentage == null) {
			return BigDecimal.ZERO;
		}
		return weight.multiply(BigDecimal.valueOf(percentage)).divide(HUNDRED, MathContext.DECIMAL64);
	}

	private static Double percentageOf(BigDecimal share, BigDecimal weight) {
		if (weight.signum() == 0) {
			return null;
		}
		return share.multiply(HUNDRED).divide(weight, MathContext.DECIMAL64).doubleValue();
	}

	private static boolean isSameLine(PackMaterialListDataItem parent, PackMaterialListDataItem candidate) {
		if (parent == candidate) {
			return true;
		}
		return (parent.getNodeRef() != null) && Objects.equals(parent.getNodeRef(), candidate.getNodeRef());
	}
}
