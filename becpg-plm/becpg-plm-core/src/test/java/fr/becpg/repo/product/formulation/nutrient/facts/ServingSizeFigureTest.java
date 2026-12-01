/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.nutrient.facts;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Locale;

import org.junit.Test;

import fr.becpg.repo.product.data.constraints.ProductUnit;

/**
 * Unit tests of the serving size figure of a nutrition facts panel (#36056): metric servings are printed
 * in whole units, rounded to the nearest one.
 *
 * @author matthieu
 */
public class ServingSizeFigureTest {

	@Test
	public void halfGramIsRoundedUp() {
		assertEquals("38", ServingSizeFigure.format(37.5d, ProductUnit.g, Locale.US));
	}

	@Test
	public void gramsAreRoundedToTheNearestOne() {
		assertEquals("37", ServingSizeFigure.format(37.4d, ProductUnit.g, Locale.US));
	}

	@Test
	public void millilitresAreRoundedToo() {
		assertEquals("241", ServingSizeFigure.format(240.6d, ProductUnit.mL, Locale.US));
	}

	@Test
	public void servingBelowHalfAUnitKeepsItsDecimals() {
		assertEquals("0,4", ServingSizeFigure.format(0.4d, ProductUnit.g, Locale.CANADA_FRENCH));
	}

	@Test
	public void otherUnitsKeepTwoDecimals() {
		assertEquals("1.33", ServingSizeFigure.format(1.333d, ProductUnit.oz, Locale.US));
	}

	@Test
	public void servingWithoutUnitKeepsTwoDecimals() {
		assertEquals("2.5", ServingSizeFigure.format(2.5d, null, Locale.US));
	}

	@Test
	public void servingOfHalfAGramIsNotDoubled() {
		assertEquals("0.5", ServingSizeFigure.format(0.5d, ProductUnit.g, Locale.US));
	}

	@Test
	public void wordingStatingTheTypedWeightIsRecognised() {
		assertTrue(ServingSizeFigure.isStatedIn("37.5g", 37.5d, ProductUnit.g));
		assertTrue(ServingSizeFigure.isStatedIn("1 portion 37,5 g", 37.5d, ProductUnit.g));
	}

	@Test
	public void wordingWithoutTheWeightIsNotTakenForIt() {
		assertFalse(ServingSizeFigure.isStatedIn("1 croissant", 1d, ProductUnit.g));
		assertFalse(ServingSizeFigure.isStatedIn("137.5g", 37.5d, ProductUnit.g));
		assertFalse(ServingSizeFigure.isStatedIn("37.5g", null, ProductUnit.g));
	}

	@Test
	public void wholeServingStaysAsIs() {
		assertEquals("55", ServingSizeFigure.format(55d, ProductUnit.g, Locale.US));
	}
}
