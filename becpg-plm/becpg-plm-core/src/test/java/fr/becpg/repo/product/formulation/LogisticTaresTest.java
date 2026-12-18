package fr.becpg.repo.product.formulation;

import static org.junit.Assert.assertEquals;

import java.math.BigDecimal;

import org.junit.Test;

import fr.becpg.repo.product.data.packaging.VariantPackagingData;

/**
 * Unit tests of {@link LogisticTares}: the packaging of the components counts for each product of a logistic unit
 * (#31701).
 */
public class LogisticTaresTest {

	private static final double DELTA = 1e-9;
	private static final BigDecimal UNIT_TARE = new BigDecimal("0.3");
	private static final int PRODUCTS_PER_BOX = 10;
	private static final int BOXES_PER_PALLET = 50;

	@Test
	public void caseHoldsTheComponentSecondaryPackagingOfEachProduct() {
		LogisticTares tares = new LogisticTares(UNIT_TARE, packaging("0", "0.05", "0"), packaging("0", "0.04", "0"));

		assertEquals(3.45d, tares.secondaryTare(PRODUCTS_PER_BOX).doubleValue(), DELTA);
	}

	@Test
	public void palletHoldsWholeCasesPlusItsOwnPallet() {
		LogisticTares tares = new LogisticTares(UNIT_TARE, packaging("0", "0.05", "25"), packaging("0", "0.04", "0"));

		assertEquals(197.5d, tares.tertiaryTare(PRODUCTS_PER_BOX, BOXES_PER_PALLET).doubleValue(), DELTA);
	}

	@Test
	public void palletHoldsTheComponentTertiaryPackagingOfEachProduct() {
		LogisticTares tares = new LogisticTares(UNIT_TARE, packaging("0", "0", "0"), packaging("0", "0", "0.002"));

		assertEquals(150d + 1d, tares.tertiaryTare(PRODUCTS_PER_BOX, BOXES_PER_PALLET).doubleValue(), DELTA);
	}

	@Test
	public void innerPackHoldsTheComponentInnerPackagingOfEachProduct() {
		LogisticTares tares = new LogisticTares(UNIT_TARE, packaging("0.01", "0", "0"), packaging("0.02", "0", "0"));

		assertEquals(1.29d, tares.innerTare(4).doubleValue(), DELTA);
	}

	@Test
	public void withoutComponentPackagingTheCaseIsUnitTaresPlusItsOwnCase() {
		LogisticTares tares = new LogisticTares(UNIT_TARE, packaging("0", "0.2", "0"), new VariantPackagingData());

		assertEquals(3.2d, tares.secondaryTare(PRODUCTS_PER_BOX).doubleValue(), DELTA);
	}

	private static VariantPackagingData packaging(String inner, String secondary, String tertiary) {
		VariantPackagingData packaging = new VariantPackagingData();
		packaging.setTareInner(new BigDecimal(inner));
		packaging.setTareSecondary(new BigDecimal(secondary));
		packaging.setTareTertiary(new BigDecimal(tertiary));
		return packaging;
	}
}
