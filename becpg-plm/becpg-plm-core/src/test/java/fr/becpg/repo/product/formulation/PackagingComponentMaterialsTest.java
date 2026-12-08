package fr.becpg.repo.product.formulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Test;

import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.constraints.TareUnit;
import fr.becpg.repo.product.data.productList.PackagingComponentListDataItem;
import fr.becpg.repo.product.formulation.PackagingComponentMaterials.ComponentShare;

/**
 * Unit tests of the split of a material weight over the declared components of a packaging.
 *
 * @author matthieu
 */
public class PackagingComponentMaterialsTest {

	private static final NodeRef GLASS = new NodeRef("workspace://SpacesStore/glass");
	private static final NodeRef PP = new NodeRef("workspace://SpacesStore/pp");
	private static final double DELTA = 1e-9;

	@Test
	public void weightIsTheUnitWeightTimesTheQuantity() {
		assertEquals(0.004d, PackagingComponentMaterials.weightInKg(component("Cap", PP, 2d, 2d)).doubleValue(), DELTA);
	}

	@Test
	public void aMissingQuantityCountsForOne() {
		assertEquals(0.002d, PackagingComponentMaterials.weightInKg(component("Cap", PP, 2d, null)).doubleValue(), DELTA);
	}

	@Test
	public void aComponentWithoutWeightWeighsNothing() {
		assertEquals(0d, PackagingComponentMaterials.weightInKg(component("Cap", PP, null, 1d)).doubleValue(), DELTA);
	}

	@Test
	public void omittedComponentsAreNotDeclared() {
		PackagingComponentListDataItem omitted = component("Seal", PP, 1d, 1d);
		omitted.setDeclType(DeclarationType.Omit);
		PackagingComponentListDataItem cap = component("Cap", PP, 2d, 1d);

		assertEquals(List.of(cap), PackagingComponentMaterials.declaredComponents(List.of(omitted, cap)));
	}

	@Test
	public void aPackagingIsInContactWhenOneDeclaredComponentIs() {
		PackagingComponentListDataItem pot = component("Pot", PP, 10d, 1d);
		pot.setFoodContact(true);

		assertTrue(PackagingComponentMaterials.anyInContactWithProduct(List.of(component("Label", PP, 1d, 1d), pot)));
	}

	@Test
	public void anOmittedComponentInContactDoesNotCount() {
		PackagingComponentListDataItem seal = component("Seal", PP, 1d, 1d);
		seal.setFoodContact(true);
		seal.setDeclType(DeclarationType.Omit);

		assertFalse(PackagingComponentMaterials.anyInContactWithProduct(List.of(seal, component("Label", PP, 1d, 1d))));
		assertFalse(PackagingComponentMaterials.anyInContactWithProduct(null));
	}

	@Test
	public void aMissingComponentListDeclaresNothing() {
		assertTrue(PackagingComponentMaterials.declaredComponents(null).isEmpty());
		assertTrue(PackagingComponentMaterials.split(null, PP, BigDecimal.TEN).isEmpty());
	}

	@Test
	public void theWeightIsSplitInProportionToTheComponentsOfThatMaterial() {
		PackagingComponentListDataItem bottle = component("Bottle", GLASS, 85d, 1d);
		PackagingComponentListDataItem cap = component("Cap", PP, 6d, 1d);
		PackagingComponentListDataItem pump = component("Pump", PP, 2d, 2d);

		List<ComponentShare> shares = PackagingComponentMaterials.split(List.of(bottle, cap, pump), PP, BigDecimal.valueOf(30d));

		assertEquals(2, shares.size());
		assertEquals(cap, shares.get(0).component());
		assertEquals(18d, shares.get(0).weight().doubleValue(), DELTA);
		assertEquals(pump, shares.get(1).component());
		assertEquals(12d, shares.get(1).weight().doubleValue(), DELTA);
	}

	@Test
	public void theSharesAddUpToTheWeightSplit() {
		List<ComponentShare> shares = PackagingComponentMaterials.split(
				List.of(component("Cap", PP, 1d, 1d), component("Pump", PP, 1d, 1d), component("Collar", PP, 1d, 1d)), PP, BigDecimal.TEN);

		BigDecimal total = BigDecimal.ZERO;
		for (ComponentShare share : shares) {
			total = total.add(share.weight());
		}
		assertEquals(10d, total.doubleValue(), DELTA);
	}

	@Test
	public void componentsOmittedOrWithoutWeightTakeNoShare() {
		PackagingComponentListDataItem omitted = component("Seal", PP, 5d, 1d);
		omitted.setDeclType(DeclarationType.Omit);
		PackagingComponentListDataItem weightless = component("Label", PP, null, 1d);
		PackagingComponentListDataItem cap = component("Cap", PP, 2d, 1d);

		List<ComponentShare> shares = PackagingComponentMaterials.split(List.of(omitted, weightless, cap), PP, BigDecimal.TEN);

		assertEquals(1, shares.size());
		assertEquals(cap, shares.get(0).component());
		assertEquals(10d, shares.get(0).weight().doubleValue(), DELTA);
	}

	@Test
	public void aMaterialNoComponentIsMadeOfHasNoShare() {
		assertTrue(PackagingComponentMaterials.split(List.of(component("Cap", PP, 2d, 1d)), GLASS, BigDecimal.TEN).isEmpty());
	}

	private PackagingComponentListDataItem component(String name, NodeRef material, Double weightInG, Double qty) {
		PackagingComponentListDataItem component = new PackagingComponentListDataItem();
		component.setComponent(name);
		component.setMaterial(material);
		component.setTare(weightInG);
		component.setTareUnit(TareUnit.g);
		component.setQty(qty);
		return component;
	}
}
