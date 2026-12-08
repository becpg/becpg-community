package fr.becpg.repo.product.data.packaging;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Unit tests of the master packaging inheritance of {@link VariantPackagingData} (#31701).
 */
public class VariantPackagingDataTest {

	private static final String COMPONENT_TYPE_CODE = "BX";
	private static final String OWN_TYPE_CODE = "PX";

	@Test
	public void newPackagingHasEveryLevelWithoutMaster() {
		assertTrue(new VariantPackagingData().hasLevelWithoutMaster());
	}

	@Test
	public void packagingWithEveryMasterHasNoLevelWithoutMaster() {
		assertFalse(packagingWithMasters(false, false, false).hasLevelWithoutMaster());
	}

	@Test
	public void levelWithoutMasterTakesTheDimensionsOfTheComponentMaster() {
		VariantPackagingData product = new VariantPackagingData();

		product.inheritMasterDimensions(componentWithSecondaryMaster());

		assertEquals(Double.valueOf(400d), product.getSecondaryWidth());
		assertEquals(Double.valueOf(300d), product.getSecondaryDepth());
		assertEquals(Double.valueOf(200d), product.getSecondaryHeight());
		assertEquals(COMPONENT_TYPE_CODE, product.getSecondaryPackagingTypeCode());
		assertFalse(product.isManualSecondary());
	}

	@Test
	public void levelWithOwnMasterKeepsItsDimensions() {
		VariantPackagingData product = packagingWithMasters(true, false, true);
		product.setSecondaryWidth(100d);
		product.setSecondaryPackagingTypeCode(OWN_TYPE_CODE);

		product.inheritMasterDimensions(componentWithSecondaryMaster());

		assertEquals(Double.valueOf(100d), product.getSecondaryWidth());
		assertEquals(OWN_TYPE_CODE, product.getSecondaryPackagingTypeCode());
	}

	@Test
	public void levelWithoutMasterOnTheComponentStaysUnset() {
		VariantPackagingData product = new VariantPackagingData();

		product.inheritMasterDimensions(componentWithSecondaryMaster());

		assertNull(product.getWidth());
		assertNull(product.getTertiaryWidth());
		assertTrue(product.isManualPrimary());
		assertTrue(product.isManualTertiary());
	}

	@Test
	public void firstInheritedMasterIsKept() {
		VariantPackagingData product = new VariantPackagingData();
		VariantPackagingData otherComponent = componentWithSecondaryMaster();
		otherComponent.setSecondaryWidth(999d);

		product.inheritMasterDimensions(componentWithSecondaryMaster());
		product.inheritMasterDimensions(otherComponent);

		assertEquals(Double.valueOf(400d), product.getSecondaryWidth());
	}

	private static VariantPackagingData componentWithSecondaryMaster() {
		VariantPackagingData component = packagingWithMasters(true, false, true);
		component.setSecondaryWidth(400d);
		component.setSecondaryDepth(300d);
		component.setSecondaryHeight(200d);
		component.setSecondaryPackagingTypeCode(COMPONENT_TYPE_CODE);
		return component;
	}

	private static VariantPackagingData packagingWithMasters(boolean manualPrimary, boolean manualSecondary, boolean manualTertiary) {
		VariantPackagingData packaging = new VariantPackagingData();
		packaging.setManualPrimary(manualPrimary);
		packaging.setManualSecondary(manualSecondary);
		packaging.setManualTertiary(manualTertiary);
		return packaging;
	}
}
