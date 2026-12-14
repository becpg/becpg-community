package fr.becpg.repo.product.formulation;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.alfresco.service.cmr.repository.NodeRef;

import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.productList.PackagingComponentListDataItem;

/**
 * Materials brought by the declared components of a packaging (bottle, cap, pump). The
 * formulation of the packaging sums them per material, and whatever details a material by its
 * source splits a weight back over the same components, so that both always agree.
 *
 * @author matthieu
 */
public final class PackagingComponentMaterials {

	/**
	 * Share of a material weight one component accounts for.
	 *
	 * @param component the component bringing the material
	 * @param weight the weight it accounts for, in the unit of the weight that was split
	 */
	public record ComponentShare(PackagingComponentListDataItem component, BigDecimal weight) {
	}

	private PackagingComponentMaterials() {
		// Do nothing
	}

	/**
	 * Components that count in the tare and the materials of the packaging, the omitted ones left out.
	 *
	 * @param components the component list of a packaging, may be null
	 * @return the declared components, in the order of the list
	 */
	public static List<PackagingComponentListDataItem> declaredComponents(List<PackagingComponentListDataItem> components) {
		List<PackagingComponentListDataItem> declared = new ArrayList<>();
		if (components != null) {
			for (PackagingComponentListDataItem component : components) {
				if (!DeclarationType.Omit.equals(component.getDeclType())) {
					declared.add(component);
				}
			}
		}
		return declared;
	}

	/**
	 * Tells whether a declared component of a packaging is in contact with the product.
	 *
	 * @param components the component list of a packaging, may be null
	 * @return true when a declared component is marked in contact with the product
	 */
	public static boolean anyInContactWithProduct(List<PackagingComponentListDataItem> components) {
		for (PackagingComponentListDataItem component : declaredComponents(components)) {
			if (Boolean.TRUE.equals(component.getFoodContact())) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Weight of a component line: its unit weight times its quantity, a missing quantity counting for one.
	 *
	 * @param component a component line
	 * @return the weight in kg, zero when the component states no weight
	 */
	public static BigDecimal weightInKg(PackagingComponentListDataItem component) {
		BigDecimal unitWeight = FormulationHelper.getTareInKg(component.getTare(), component.getTareUnit());
		if (unitWeight == null) {
			return BigDecimal.ZERO;
		}
		Double qty = component.getQty();
		return unitWeight.multiply(BigDecimal.valueOf((qty == null) || (qty == 0d) ? 1d : qty));
	}

	/**
	 * Splits the weight a packaging brings of a material over the declared components made of
	 * that material, in proportion to their own weights. The shares always add up to the weight
	 * split, whatever the quantity of packaging it was computed for.
	 *
	 * @param components the component list of the packaging, may be null
	 * @param material the material whose weight is split
	 * @param weight the weight to split
	 * @return one share per component made of the material, empty when none carries a weight
	 */
	public static List<ComponentShare> split(List<PackagingComponentListDataItem> components, NodeRef material, BigDecimal weight) {
		List<PackagingComponentListDataItem> carriers = new ArrayList<>();
		BigDecimal total = BigDecimal.ZERO;
		for (PackagingComponentListDataItem component : declaredComponents(components)) {
			if (Objects.equals(material, component.getMaterial()) && (weightInKg(component).signum() > 0)) {
				carriers.add(component);
				total = total.add(weightInKg(component));
			}
		}
		BigDecimal carriedWeight = total;
		return carriers.stream()
				.map(carrier -> new ComponentShare(carrier, weight.multiply(weightInKg(carrier)).divide(carriedWeight, MathContext.DECIMAL64)))
				.toList();
	}
}
