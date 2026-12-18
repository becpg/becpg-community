/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.Test;

import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Unit tests of {@link PpwrSubstanceTable}: parsing PPWR article 5 claim scopes and labels
 * from score definition thresholds.
 *
 * @author matthieu
 */
public class PpwrSubstanceTableTest {

	private static final String HEAVY_METALS = "PPWR_HEAVY_METALS";

	private static final String PFAS_FREE = "PPWR_PFAS_FREE";

	private static final String BPA_FREE = "BPA_FREE";

	private static final String UNKNOWN_CATEGORY = "otherScope";

	private static final String HEAVY_METALS_LABEL = "Heavy metals at most 100 mg/kg";

	private static final String PFAS_LABEL = "No intentionally added PFAS";

	@Test
	public void parsesAllPackagingsAndContactOnlyScopesInOrder() {
		ScoreDefinitionItem definition = definitionWith(
				threshold(PpwrSubstanceTable.CATEGORY_ALL_PACKAGINGS, HEAVY_METALS, HEAVY_METALS_LABEL),
				threshold(PpwrSubstanceTable.CATEGORY_CONTACT_ONLY, PFAS_FREE, PFAS_LABEL),
				threshold(PpwrSubstanceTable.CATEGORY_CONTACT_ONLY, BPA_FREE, null));

		PpwrSubstanceTable table = PpwrSubstanceTable.of(definition);

		assertFalse(table.isEmpty());
		assertEquals(List.of(HEAVY_METALS), table.allPackagingsClaims());
		assertEquals(List.of(PFAS_FREE, BPA_FREE), table.contactOnlyClaims());
		assertEquals(List.of(HEAVY_METALS), table.claimsFor(false));
		assertEquals(List.of(HEAVY_METALS, PFAS_FREE, BPA_FREE), table.claimsFor(true));
	}

	@Test
	public void deduplicatesClaimsPresentInBothScopes() {
		ScoreDefinitionItem definition = definitionWith(
				threshold(PpwrSubstanceTable.CATEGORY_ALL_PACKAGINGS, HEAVY_METALS, HEAVY_METALS_LABEL),
				threshold(PpwrSubstanceTable.CATEGORY_CONTACT_ONLY, HEAVY_METALS, "Duplicate label"),
				threshold(PpwrSubstanceTable.CATEGORY_CONTACT_ONLY, PFAS_FREE, PFAS_LABEL));

		PpwrSubstanceTable table = PpwrSubstanceTable.of(definition);

		assertEquals(List.of(HEAVY_METALS, PFAS_FREE), table.claimsFor(true));
		assertEquals(Optional.of(HEAVY_METALS_LABEL), table.labelOf(HEAVY_METALS));
	}

	@Test
	public void trimsWhitespaceAndStoresOptionalLabels() {
		ScoreDefinitionItem definition = definitionWith(
				threshold(" " + PpwrSubstanceTable.CATEGORY_ALL_PACKAGINGS + " ", " " + HEAVY_METALS + " ", " " + HEAVY_METALS_LABEL + " "),
				threshold(PpwrSubstanceTable.CATEGORY_CONTACT_ONLY, BPA_FREE, "   "));

		PpwrSubstanceTable table = PpwrSubstanceTable.of(definition);

		assertEquals(List.of(HEAVY_METALS), table.allPackagingsClaims());
		assertEquals(Optional.of(HEAVY_METALS_LABEL), table.labelOf(HEAVY_METALS));
		assertEquals(Optional.empty(), table.labelOf(BPA_FREE));
		assertEquals(Optional.empty(), table.labelOf(null));
	}

	@Test
	public void ignoresUnknownCategoriesBlankCodesAndNullRows() {
		ScoreDefinitionItem definition = new ScoreDefinitionItem();
		definition.setThresholdList(Arrays.asList(null,
				threshold(UNKNOWN_CATEGORY, HEAVY_METALS, HEAVY_METALS_LABEL),
				threshold(PpwrSubstanceTable.CATEGORY_ALL_PACKAGINGS, "   ", HEAVY_METALS_LABEL),
				threshold(PpwrSubstanceTable.CATEGORY_CONTACT_ONLY, null, PFAS_LABEL)));

		PpwrSubstanceTable table = PpwrSubstanceTable.of(definition);

		assertTrue(table.isEmpty());
		assertTrue(table.claimsFor(true).isEmpty());
		assertTrue(table.claimsFor(false).isEmpty());
	}

	@Test
	public void handlesNullDefinitionAndMissingThresholds() {
		assertTrue(PpwrSubstanceTable.of(null).isEmpty());
		assertTrue(PpwrSubstanceTable.of(new ScoreDefinitionItem()).isEmpty());
	}

	private ScoreDefinitionItem definitionWith(ScoreThresholdListDataItem... thresholds) {
		ScoreDefinitionItem definition = new ScoreDefinitionItem();
		definition.setThresholdList(List.of(thresholds));
		return definition;
	}

	private ScoreThresholdListDataItem threshold(String category, String code, String result) {
		ScoreThresholdListDataItem threshold = new ScoreThresholdListDataItem();
		threshold.setCategory(category);
		threshold.setNutCode(code);
		threshold.setResult(result);
		return threshold;
	}
}
