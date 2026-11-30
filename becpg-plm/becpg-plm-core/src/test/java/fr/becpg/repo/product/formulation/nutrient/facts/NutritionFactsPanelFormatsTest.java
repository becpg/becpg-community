/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.nutrient.facts;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.junit.Test;

/**
 * Unit tests of {@link NutritionFactsPanelFormats} and of the formats the technical sheet prints.
 *
 * @author matthieu
 */
public class NutritionFactsPanelFormatsTest {

	@Test
	public void testFormatIsDrawnByItsTemplate() {
		assertEquals("nutritionFacts-vertical.ftlx", NutritionFactsPanelFormats.templateName("vertical"));
	}

	@Test
	public void testBilingualFormatSharesTheTemplateOfItsFormat() {
		assertEquals("nutritionFacts-canada.ftlx", NutritionFactsPanelFormats.templateName("canadaBilingual"));
	}

	@Test
	public void testOnlyTheCanadianLinearFormatStatesEachLanguageApart() {
		assertTrue(NutritionFactsPanelFormats.statesEachLanguageApart("canadaLinearBilingual"));
		assertFalse(NutritionFactsPanelFormats.statesEachLanguageApart("canadaBilingual"));
		assertFalse(NutritionFactsPanelFormats.statesEachLanguageApart("linear"));
		assertFalse(NutritionFactsPanelFormats.statesEachLanguageApart(null));
	}

	@Test
	public void testOnlyTheSupplementedFormatDeclaresSupplementalIngredients() {
		assertTrue(NutritionFactsPanelFormats.declaresSupplementalIngredients("canadaSupplemented"));
		assertTrue(NutritionFactsPanelFormats.declaresSupplementalIngredients("canadaSupplementedBilingual"));
		assertFalse(NutritionFactsPanelFormats.declaresSupplementalIngredients("canada"));
		assertFalse(NutritionFactsPanelFormats.declaresSupplementalIngredients(null));
	}

	@Test
	public void testCanadianHorizontalFormatIsAlwaysStatedInBothOfficialLanguages() {
		assertEquals("B.01.454 figures the horizontal table in both languages only", List.of(Locale.ENGLISH, Locale.FRENCH),
				NutritionFactsPanelFormats.options("CA", "canadaHorizontal", false).languages(Locale.CANADA_FRENCH));
	}

	@Test
	public void testCanadianHorizontalBilingualFormatKeepsBothOfficialLanguages() {
		assertEquals(List.of(Locale.ENGLISH, Locale.FRENCH),
				NutritionFactsPanelFormats.options("CA", "canadaHorizontalBilingual", false).languages(Locale.CANADA));
	}

	@Test
	public void testCanadianStandardFormatStaysInTheLanguageOfTheLabel() {
		assertEquals("A unilingual standard table is what an exempted product falls back on", List.of(Locale.CANADA_FRENCH),
				NutritionFactsPanelFormats.options("CA", "canada", false).languages(Locale.CANADA_FRENCH));
	}

	@Test
	public void testReportParameterIsFoundInAListOrAsASingleValue() {
		assertTrue(NutritionFactsPanelFormats.hasReportParameter(new ArrayList<>(List.of("Show traffic lights", "Show dual NFP")), "Show dual NFP"));
		assertTrue(NutritionFactsPanelFormats.hasReportParameter("Show dual NFP", "Show dual NFP"));
		assertFalse(NutritionFactsPanelFormats.hasReportParameter(null, "Show dual NFP"));
		assertFalse(NutritionFactsPanelFormats.hasReportParameter("Show traffic lights", "Show dual NFP"));
	}

	@Test
	public void testUnitedStatesSheetPrintsTheVerticalPanel() {
		assertEquals(Optional.of("vertical"), NutritionFactsPanelRenderer.panelFormat("US", null));
	}

	@Test
	public void testUnitedStatesSheetPrintsTheDualColumnPanelOnRequest() {
		assertEquals(Optional.of("dualColumn"), NutritionFactsPanelRenderer.panelFormat("US", new ArrayList<>(List.of("Show dual NFP"))));
	}

	@Test
	public void testCanadianSheetPrintsTheBilingualCanadianPanel() {
		assertEquals(Optional.of("canadaBilingual"), NutritionFactsPanelRenderer.panelFormat("CA", null));
	}

	@Test
	public void testRegulationWithoutPanelPrintsNone() {
		assertEquals(Optional.empty(), NutritionFactsPanelRenderer.panelFormat("EU", null));
	}

}
