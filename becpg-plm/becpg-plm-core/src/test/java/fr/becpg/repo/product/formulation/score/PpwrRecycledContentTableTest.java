/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.Test;

import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Unit tests of {@link PpwrRecycledContentTable}: parsing of 2030 rates, 2040 rates,
 * beverage bottle thresholds and exemptions.
 *
 * @author matthieu
 */
public class PpwrRecycledContentTableTest {

	private static final String PET = "PET";

	private static final String PP = "PP";

	private static final String BOTTLE = "BO";

	private static final String MEDICAL_DEVICE = "DM";

	@Test
	public void reads2030And2040RatesBeverageRulesAndExemptions() {
		ScoreDefinitionItem definition = new ScoreDefinitionItem();
		definition.setThresholdList(List.of(threshold(PpwrRecycledContentTable.CATEGORY_CONTACT_RATE, " PET ", 30d),
				threshold(PpwrRecycledContentTable.CATEGORY_OTHER_RATE, PET, 35d),
				threshold(PpwrRecycledContentTable.CATEGORY_CONTACT_RATE_2040, PET, 50d),
				threshold(PpwrRecycledContentTable.CATEGORY_OTHER_RATE_2040, PET, 65d),
				threshold(PpwrRecycledContentTable.CATEGORY_BEVERAGE_CONTAINER_TYPE, " BO ", null),
				threshold(PpwrRecycledContentTable.CATEGORY_BEVERAGE_MAX_VOLUME, null, 3d),
				threshold(PpwrRecycledContentTable.CATEGORY_BEVERAGE_RATE, null, 30d),
				threshold(PpwrRecycledContentTable.CATEGORY_BEVERAGE_RATE_2040, null, 65d),
				threshold(PpwrRecycledContentTable.CATEGORY_EXEMPT_USAGE, " DM ", null),
				threshold(PpwrRecycledContentTable.CATEGORY_SMALL_PART, null, 5d)));

		PpwrRecycledContentTable table = PpwrRecycledContentTable.of(definition);

		assertTrue(table.isPlastic(PET));
		assertFalse(table.isPlastic(PP));
		assertFalse(table.isPlastic(null));
		assertEquals(Optional.of(30d), table.minimumRateOf(PET, true));
		assertEquals(Optional.of(35d), table.minimumRateOf(PET, false));
		assertEquals(Optional.of(50d), table.minimumRate2040Of(PET, true));
		assertEquals(Optional.of(65d), table.minimumRate2040Of(PET, false));
		assertTrue(table.isBeverageContainerType(BOTTLE));
		assertFalse(table.isBeverageContainerType("JR"));
		assertFalse(table.isBeverageContainerType(null));
		assertEquals(Optional.of(3d), table.beverageMaxVolume());
		assertEquals(Optional.of(30d), table.beverageRate());
		assertEquals(Optional.of(65d), table.beverageRate2040());
		assertTrue(table.exempts(List.of(MEDICAL_DEVICE)));
		assertEquals(5d, table.smallPartShare(), 0.0001d);
	}

	@Test
	public void emptyDefinitionGivesEmptyRatesAndNoBeverageRules() {
		PpwrRecycledContentTable table = PpwrRecycledContentTable.of(new ScoreDefinitionItem());

		assertFalse(table.isPlastic(PET));
		assertTrue(table.minimumRateOf(PET, true).isEmpty());
		assertTrue(table.minimumRate2040Of(PET, true).isEmpty());
		assertFalse(table.isBeverageContainerType(BOTTLE));
		assertTrue(table.beverageMaxVolume().isEmpty());
		assertTrue(table.beverageRate().isEmpty());
		assertTrue(table.beverageRate2040().isEmpty());
		assertEquals(0d, table.smallPartShare(), 0.0001d);
	}

	@Test
	public void ignoresBlankCodesAndMissingPointsOnRateRows() {
		ScoreDefinitionItem definition = new ScoreDefinitionItem();
		definition.setThresholdList(List.of(threshold(PpwrRecycledContentTable.CATEGORY_CONTACT_RATE, "  ", 30d),
				threshold(PpwrRecycledContentTable.CATEGORY_CONTACT_RATE, PET, null),
				threshold(PpwrRecycledContentTable.CATEGORY_BEVERAGE_CONTAINER_TYPE, " ", null)));

		PpwrRecycledContentTable table = PpwrRecycledContentTable.of(definition);

		assertFalse(table.isPlastic(PET));
		assertFalse(table.isBeverageContainerType(BOTTLE));
	}

	private ScoreThresholdListDataItem threshold(String category, String code, Double points) {
		ScoreThresholdListDataItem threshold = new ScoreThresholdListDataItem();
		threshold.setCategory(category);
		threshold.setNutCode(code);
		threshold.setPoints(points);
		return threshold;
	}
}
