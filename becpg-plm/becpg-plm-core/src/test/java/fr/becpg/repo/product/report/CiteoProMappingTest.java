/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.report;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Optional;

import org.junit.Test;

/**
 * Unit tests of {@link CiteoProMaterialFamily} and {@link CiteoProTypology}: how beCPG codes map to the Citeo Pro template.
 *
 * @author matthieu
 */
public class CiteoProMappingTest {

	@Test
	public void householdCategoriesGoToTheirTemplateColumn() {
		assertEquals(Optional.of(CiteoProMaterialFamily.PAPER), CiteoProMaterialFamily.ofCategory("4"));
		assertEquals(Optional.of(CiteoProMaterialFamily.PE_FLEXIBLE), CiteoProMaterialFamily.ofCategory("6.4"));
		assertEquals(Optional.of(CiteoProMaterialFamily.PSE), CiteoProMaterialFamily.ofCategory(" 6.5.2 "));
		assertTrue(CiteoProMaterialFamily.ofCategory("9.9").isEmpty());
		assertTrue(CiteoProMaterialFamily.ofCategory(null).isEmpty());
	}

	@Test
	public void gs1PackagingTypesGiveTheCiteoTypology() {
		assertEquals(Optional.of(CiteoProTypology.PALLETS), CiteoProTypology.ofGs1Code("PX"));
		assertEquals(Optional.of(CiteoProTypology.FILMS), CiteoProTypology.ofGs1Code("STR"));
		assertEquals(Optional.of(CiteoProTypology.OTHERS), CiteoProTypology.ofGs1Code("SG"));
		assertTrue(CiteoProTypology.ofGs1Code(" ").isEmpty());
	}

	@Test
	public void theTypologyLabelIsTheCiteoValue() {
		assertEquals("Palettes, chevalets, fardeaux", CiteoProTypology.PALLETS.getLabel());
	}
}
