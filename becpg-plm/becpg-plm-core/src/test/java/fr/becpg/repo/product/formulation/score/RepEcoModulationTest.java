/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.alfresco.service.cmr.dictionary.ConstraintDefinition;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.QName;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import fr.becpg.model.GS1Model;
import fr.becpg.model.PackModel;
import fr.becpg.repo.dictionary.constraint.DynListConstraint;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.productList.PackMaterialListDataItem;
import fr.becpg.repo.product.formulation.PackagingElement;
import fr.becpg.repo.product.formulation.PackagingElementCollector;
import fr.becpg.repo.score.ScoreContext;
import fr.becpg.repo.score.ScoreDefinitionService;
import fr.becpg.repo.score.ScorePart;
import fr.becpg.repo.score.ScoreResultWriter;
import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Unit tests of {@link RepEcoModulation}: what the plugin reads of a product.
 *
 * @author matthieu
 */
public class RepEcoModulationTest {

	private static final String RIGID_PP = "6.3.2";

	private static final String SECTOR = "S5";

	private static final String BONUS_REFILL = "C27B_REFILL";

	private static final String MALUS_CUMULABLE = "C27M_1009";

	private static final String MALUS_NO_PREMIUM = "C27M_1003";

	private static final String ORIGIN_OTHER_STREAMS = "OtherStreams";

	private static final String ORIGIN_HOUSEHOLD = "Household";

	private static final String BEVERAGES = "S2";

	private static final String MALUS_NO_PREMIUM_LABEL = "Plastique rigide et noir de carbone";

	private static final String MALUS_CUMULABLE_LABEL = "Emballages de groupement";

	private static final String BONUS_REFILL_LABEL = "Recharge";

	private final NodeRef productRef = new NodeRef("workspace://SpacesStore/product");

	private final NodeRef jar = new NodeRef("workspace://SpacesStore/jar");

	private final NodeRef lid = new NodeRef("workspace://SpacesStore/lid");

	private final NodeRef pallet = new NodeRef("workspace://SpacesStore/pallet");

	private final NodeRef polypropylene = new NodeRef("workspace://SpacesStore/pp");

	private NodeService nodeService;

	private ScoreResultWriter scoreResultWriter;

	private PackagingElementCollector collector;

	private RepEcoModulation repEcoModulation;

	private FinishedProductData product;

	private EntityDictionaryService entityDictionaryService;

	@Before
	public void setUp() {
		nodeService = mock(NodeService.class);
		when(nodeService.getProperty(polypropylene, PackModel.PROP_PACK_MATERIAL_ECOTAXE_CATEGORY)).thenReturn(RIGID_PP);
		scoreResultWriter = mock(ScoreResultWriter.class);
		collector = mock(PackagingElementCollector.class);

		List<ScoreThresholdListDataItem> thresholds = new ArrayList<>();
		thresholds.add(line("Emballage", RIGID_PP, 0.8051d));
		thresholds.add(line(RepTariffTable.CATEGORY_DEFAULT_SECTOR, SECTOR, null));
		thresholds.add(line(RepTariffTable.CATEGORY_SECTOR_UNIT, SECTOR, 0.001303d));
		thresholds.add(line(RepTariffTable.CATEGORY_SECTOR_UNIT, BEVERAGES, 0.001817d));
		thresholds.add(line(RepTariffTable.CATEGORY_RECYCLED_ORIGIN, ORIGIN_HOUSEHOLD, 0.55d));
		ScoreThresholdListDataItem step = line(RepTariffTable.CATEGORY_UNIT_STEP, null, 0.65d);
		step.setLowerBound(1d);
		step.setUpperBound(5d);
		thresholds.add(step);
		thresholds.add(line(RepTariffTable.CATEGORY_RECYCLED_PREMIUM, RIGID_PP, 0.55d));
		thresholds.add(line(RepTariffTable.CATEGORY_RECYCLED_ORIGIN, ORIGIN_OTHER_STREAMS, 0.45d));
		thresholds.add(line(RepTariffTable.CATEGORY_BONUS, BONUS_REFILL, "reduction", 8d));
		thresholds.add(line(RepTariffTable.CATEGORY_MALUS, MALUS_CUMULABLE, "m10", 25d));
		thresholds.add(line(RepTariffTable.CATEGORY_MALUS, MALUS_NO_PREMIUM, "m50|" + RepTariffTable.RESULT_NO_PREMIUM, 50d));
		ScoreDefinitionItem definition = new ScoreDefinitionItem();
		definition.setThresholdList(thresholds);
		ScoreDefinitionService scoreDefinitionService = mock(ScoreDefinitionService.class);
		when(scoreDefinitionService.findByCode(RepEcoModulation.SCORE_CODE, null)).thenReturn(Optional.of(definition));

		entityDictionaryService = mock(EntityDictionaryService.class);

		repEcoModulation = new RepEcoModulation(scoreDefinitionService, scoreResultWriter, nodeService, collector, entityDictionaryService);

		product = new FinishedProductData();
		product.setNodeRef(productRef);
		product.setPackMaterialList(new ArrayList<>(
				List.of(PackMaterialListDataItem.build().withMaterial(polypropylene).withWeight(12d).withPkgLevel(PackagingLevel.Primary))));
		when(collector.elementsOf(product)).thenReturn(List.of(new PackagingElement(jar, PackagingLevel.Primary, null, polypropylene, 12d),
				new PackagingElement(lid, PackagingLevel.Primary, "LID", polypropylene, 4d),
				new PackagingElement(pallet, PackagingLevel.Tertiary, null, polypropylene, 20000d)));
	}

	@Test
	public void thePrimaryElementsAreCountedAsPackagingUnits() {
		repEcoModulation.formulateScore(product);

		// two units: 0.1303 cent x (1 + 0.65)
		assertEquals(0.00215d, part(RepEcoModulation.PART_UNITS).getContribution(), 0.0000001d);
		assertEquals(Double.valueOf(2d), part(RepEcoModulation.PART_UNITS).getValue());
	}

	@Test
	public void theStatedNumberOfUnitsReplacesTheCount() {
		when(nodeService.getProperty(productRef, GS1Model.PROP_PACK_UNIT_NUMBER)).thenReturn("1");

		repEcoModulation.formulateScore(product);

		assertEquals(0.001303d, part(RepEcoModulation.PART_UNITS).getContribution(), 0.0000001d);
	}

	@Test
	public void aStatedNumberThatIsNotOneIsIgnored() {
		when(nodeService.getProperty(productRef, GS1Model.PROP_PACK_UNIT_NUMBER)).thenReturn("three");

		repEcoModulation.formulateScore(product);

		assertEquals(Double.valueOf(2d), part(RepEcoModulation.PART_UNITS).getValue());
	}

	@Test
	public void theTotalAddsTheWeightAndTheUnits() {
		repEcoModulation.formulateScore(product);

		// 12 g x 0.8051 = 0.009662, plus 0.00215 for the two units
		assertEquals(0.011812d, context().getValue(), 0.0000001d);
	}

	@Test
	public void nothingIsPublishedWithoutAnyTariffedMaterial() {
		when(nodeService.getProperty(polypropylene, PackModel.PROP_PACK_MATERIAL_ECOTAXE_CATEGORY)).thenReturn("9.9");

		repEcoModulation.formulateScore(product);

		verify(scoreResultWriter, never()).write(any(), any());
	}

	@Test
	public void bonusCriteriaProduceANegativeBonusPart() {
		when(nodeService.getProperty(productRef, GS1Model.PROP_SORTING_BONUS_CRITERIA))
				.thenReturn(new ArrayList<>(List.of(BONUS_REFILL)));

		repEcoModulation.formulateScore(product);

		ScorePart bonus = part(RepEcoModulation.PART_BONUS);
		assertEquals(Double.valueOf(8d), bonus.getValue());
		assertEquals("%", bonus.getUnit());
		// 8% of 0.011812 = 0.000945
		assertEquals(-0.000945d, bonus.getContribution(), 0.0000001d);
		assertEquals(0.010867d, context().getValue(), 0.0000001d);
	}

	@Test
	public void malusCriteriaProduceAPositiveMalusPart() {
		when(nodeService.getProperty(productRef, GS1Model.PROP_SORTING_MALUS_CRITERIA))
				.thenReturn(new ArrayList<>(List.of(MALUS_CUMULABLE)));

		repEcoModulation.formulateScore(product);

		ScorePart malus = part(RepEcoModulation.PART_MALUS);
		assertEquals(Double.valueOf(25d), malus.getValue());
		assertEquals("%", malus.getUnit());
		// 25% of 0.011812 = 0.002953
		assertEquals(0.002953d, malus.getContribution(), 0.0000001d);
		assertEquals(0.014765d, context().getValue(), 0.0000001d);
	}

	@Test
	public void aNonCumulableMalusShowsZeroPremiumAndExplainsWhy() {
		withHalfRecycledJar(ORIGIN_HOUSEHOLD);
		when(nodeService.getProperty(productRef, GS1Model.PROP_SORTING_MALUS_CRITERIA))
				.thenReturn(new ArrayList<>(List.of(MALUS_NO_PREMIUM)));

		repEcoModulation.formulateScore(product);

		ScorePart premium = part(RepEcoModulation.PART_PREMIUM);
		assertEquals(0d, premium.getContribution(), 0.0000001d);
		assertNotNull(premium.getLabel());
		assertTrue(premium.getLabel().contains(MALUS_NO_PREMIUM));
	}

	@Test
	public void aNonCumulableMalusWithoutRecycledMaterialEmitsNoPremiumPart() {
		when(nodeService.getProperty(productRef, GS1Model.PROP_SORTING_MALUS_CRITERIA))
				.thenReturn(new ArrayList<>(List.of(MALUS_NO_PREMIUM)));

		repEcoModulation.formulateScore(product);

		assertFalse(hasPart(RepEcoModulation.PART_PREMIUM));
	}

	@Test
	public void aSelectedMalusCancelsBonusesInTheBreakdown() {
		withHalfRecycledJar(ORIGIN_HOUSEHOLD);
		when(nodeService.getProperty(productRef, GS1Model.PROP_SORTING_BONUS_CRITERIA))
				.thenReturn(new ArrayList<>(List.of(BONUS_REFILL)));
		when(nodeService.getProperty(productRef, GS1Model.PROP_SORTING_MALUS_CRITERIA))
				.thenReturn(new ArrayList<>(List.of(MALUS_CUMULABLE)));

		repEcoModulation.formulateScore(product);

		assertFalse(hasPart(RepEcoModulation.PART_BONUS));
		assertEquals(0.002953d, part(RepEcoModulation.PART_MALUS).getContribution(), 0.0000001d);
		assertEquals(-0.0033d, part(RepEcoModulation.PART_PREMIUM).getContribution(), 0.0000001d);
	}

	@Test
	public void legacyCriteriaCodesEmitNeitherBonusNorMalusPart() {
		when(nodeService.getProperty(productRef, GS1Model.PROP_SORTING_BONUS_CRITERIA))
				.thenReturn(new ArrayList<>(List.of("bonus1")));
		when(nodeService.getProperty(productRef, GS1Model.PROP_SORTING_MALUS_CRITERIA))
				.thenReturn(new ArrayList<>(List.of("malus1")));

		repEcoModulation.formulateScore(product);

		assertFalse(hasPart(RepEcoModulation.PART_BONUS));
		assertFalse(hasPart(RepEcoModulation.PART_MALUS));
		assertEquals(0.011812d, context().getValue(), 0.0000001d);
	}

	@Test
	public void tertiaryPackagingIsLeftToTheProfessionalScheme() {
		product.setPackMaterialList(new ArrayList<>(List.of(
				PackMaterialListDataItem.build().withMaterial(polypropylene).withWeight(12d).withPkgLevel(PackagingLevel.Primary),
				PackMaterialListDataItem.build().withMaterial(polypropylene).withWeight(20000d).withPkgLevel(PackagingLevel.Tertiary))));

		repEcoModulation.formulateScore(product);

		assertEquals(Double.valueOf(12d), part(RIGID_PP).getValue());
		assertEquals(0.011812d, context().getValue(), 0.0000001d);
	}

	@Test
	public void theSelectedCriteriaAreStatedPerFamilyAndGroupEvenWhenAMalusCancelsTheBonus() {
		when(nodeService.getProperty(productRef, GS1Model.PROP_SORTING_BONUS_CRITERIA)).thenReturn(new ArrayList<>(List.of(BONUS_REFILL)));
		when(nodeService.getProperty(productRef, GS1Model.PROP_SORTING_MALUS_CRITERIA)).thenReturn(new ArrayList<>(List.of(MALUS_CUMULABLE)));

		repEcoModulation.formulateScore(product);

		assertEquals(Double.valueOf(8d), step(RepEcoModulation.STEP_BONUS_PREFIX + "reduction").getValue());
		assertEquals(Double.valueOf(25d), step(RepEcoModulation.STEP_MALUS_PREFIX + "m10").getValue());
	}

	@Test
	public void theStandardAndLightUnitsAreStatedApart() {
		repEcoModulation.formulateScore(product);

		assertEquals(Double.valueOf(2d), step(RepEcoModulation.STEP_UNITS_STANDARD).getValue());
		assertEquals(Double.valueOf(0d), step(RepEcoModulation.STEP_UNITS_LIGHT).getValue());
	}

	@Test
	public void recycledMaterialFromOtherStreamsEarnsTheirLowerPremium() {
		withHalfRecycledJar(ORIGIN_OTHER_STREAMS);

		repEcoModulation.formulateScore(product);

		assertEquals(-0.0027d, part(RepEcoModulation.PART_PREMIUM).getContribution(), 0.0000001d);
	}

	@Test
	public void recycledMaterialWithoutDeclaredOriginEarnsNoPremium() {
		withHalfRecycledJar(null);

		repEcoModulation.formulateScore(product);

		assertFalse(hasPart(RepEcoModulation.PART_PREMIUM));
		assertEquals(0.011812d, context().getValue(), 0.0000001d);
	}

	@Test
	public void recycledMaterialWithoutDeclaredOriginIsStatedApart() {
		withHalfRecycledJar(null);

		repEcoModulation.formulateScore(product);

		ScorePart undeclared = step(RepEcoModulation.STEP_PREMIUM_NO_ORIGIN);
		assertEquals(6d, undeclared.getValue(), 0.0000001d);
		assertEquals(0d, undeclared.getContribution(), 0.0000001d);
	}

	@Test
	public void recycledMaterialOfADeclaredOriginIsNotStatedApart() {
		withHalfRecycledJar(ORIGIN_HOUSEHOLD);

		repEcoModulation.formulateScore(product);

		assertEquals(-0.0033d, part(RepEcoModulation.PART_PREMIUM).getContribution(), 0.0000001d);
		assertFalse(hasStep(RepEcoModulation.STEP_PREMIUM_NO_ORIGIN));
	}

	@Test
	public void theSectorChosenOnTheProductReplacesTheSectorOfTheCompany() {
		when(nodeService.getProperty(productRef, GS1Model.PROP_CITEO_SECTOR)).thenReturn(BEVERAGES);
		when(nodeService.getProperty(productRef, GS1Model.PROP_PACK_UNIT_NUMBER)).thenReturn("1");

		repEcoModulation.formulateScore(product);

		assertEquals(0.001817d, part(RepEcoModulation.PART_UNITS).getContribution(), 0.0000001d);
		assertEquals(BEVERAGES, step(RepEcoModulation.STEP_SECTOR).getLabel());
	}

	@Test
	public void aProductWithoutSectorIsTariffedInTheSectorOfTheCompany() {
		when(nodeService.getProperty(productRef, GS1Model.PROP_PACK_UNIT_NUMBER)).thenReturn("1");

		repEcoModulation.formulateScore(product);

		assertEquals(0.001303d, part(RepEcoModulation.PART_UNITS).getContribution(), 0.0000001d);
		assertEquals(SECTOR, step(RepEcoModulation.STEP_SECTOR).getLabel());
	}

	@Test
	public void theMalusStepIsNamedAfterItsCriterionWithItsAmount() {
		labelCriteria(GS1Model.PROP_SORTING_MALUS_CRITERIA, MALUS_CUMULABLE, MALUS_CUMULABLE_LABEL);
		when(nodeService.getProperty(productRef, GS1Model.PROP_SORTING_MALUS_CRITERIA)).thenReturn(new ArrayList<>(List.of(MALUS_CUMULABLE)));

		repEcoModulation.formulateScore(product);

		ScorePart malus = step(RepEcoModulation.STEP_MALUS_PREFIX + "m10");
		assertEquals(RepEcoModulation.MESSAGE_MALUS_STEP + " (emballages de groupement)", malus.getLabel());
		assertEquals(MALUS_CUMULABLE, malus.getCriterion());
		assertEquals(0.002953d, malus.getContribution(), 0.0000001d);
	}

	@Test
	public void theBonusStepStatesTheAmountItDeducts() {
		when(nodeService.getProperty(productRef, GS1Model.PROP_SORTING_BONUS_CRITERIA)).thenReturn(new ArrayList<>(List.of(BONUS_REFILL)));

		repEcoModulation.formulateScore(product);

		ScorePart bonus = step(RepEcoModulation.STEP_BONUS_PREFIX + "reduction");
		assertEquals(RepEcoModulation.MESSAGE_BONUS_STEP + " (" + BONUS_REFILL + ")", bonus.getLabel());
		assertEquals(-0.000945d, bonus.getContribution(), 0.0000001d);
	}

	@Test
	public void aBonusCancelledByAMalusSaysSoAndDeductsNothing() {
		labelCriteria(GS1Model.PROP_SORTING_BONUS_CRITERIA, BONUS_REFILL, BONUS_REFILL_LABEL);
		labelCriteria(GS1Model.PROP_SORTING_MALUS_CRITERIA, MALUS_CUMULABLE, MALUS_CUMULABLE_LABEL);
		when(nodeService.getProperty(productRef, GS1Model.PROP_SORTING_BONUS_CRITERIA)).thenReturn(new ArrayList<>(List.of(BONUS_REFILL)));
		when(nodeService.getProperty(productRef, GS1Model.PROP_SORTING_MALUS_CRITERIA)).thenReturn(new ArrayList<>(List.of(MALUS_CUMULABLE)));

		repEcoModulation.formulateScore(product);

		ScorePart bonus = step(RepEcoModulation.STEP_BONUS_PREFIX + "reduction");
		assertEquals(RepEcoModulation.MESSAGE_BONUS_CANCELLED + " (recharge, " + MALUS_CUMULABLE_LABEL + ")", bonus.getLabel());
		assertEquals(Double.valueOf(8d), bonus.getValue());
		assertEquals(0d, bonus.getContribution(), 0.0000001d);
	}

	@Test
	public void theCancelledPremiumNamesTheMalusByItsLabel() {
		labelCriteria(GS1Model.PROP_SORTING_MALUS_CRITERIA, MALUS_NO_PREMIUM, MALUS_NO_PREMIUM_LABEL);
		withHalfRecycledJar(ORIGIN_HOUSEHOLD);
		when(nodeService.getProperty(productRef, GS1Model.PROP_SORTING_MALUS_CRITERIA)).thenReturn(new ArrayList<>(List.of(MALUS_NO_PREMIUM)));

		repEcoModulation.formulateScore(product);

		String label = part(RepEcoModulation.PART_PREMIUM).getLabel();
		assertTrue(label.contains(MALUS_NO_PREMIUM_LABEL));
		assertFalse(label.contains(MALUS_NO_PREMIUM));
	}

	private void withHalfRecycledJar(String origin) {
		product.setPackMaterialList(new ArrayList<>(List.of(PackMaterialListDataItem.build().withMaterial(polypropylene).withWeight(12d)
				.withRecycledPerc(50d).withPkgLevel(PackagingLevel.Primary))));
		when(collector.elementsOf(product)).thenReturn(List.of(
				new PackagingElement(jar, PackagingLevel.Primary, null, polypropylene, 12d, 12d, 1d, 50d, false, null, origin),
				new PackagingElement(lid, PackagingLevel.Primary, "LID", polypropylene, 4d),
				new PackagingElement(pallet, PackagingLevel.Tertiary, null, polypropylene, 20000d)));
	}

	private void labelCriteria(QName property, String code, String label) {
		DynListConstraint listOfValues = mock(DynListConstraint.class);
		when(listOfValues.getDisplayLabel(code)).thenReturn(label);
		ConstraintDefinition constraint = mock(ConstraintDefinition.class);
		when(constraint.getConstraint()).thenReturn(listOfValues);
		PropertyDefinition definition = mock(PropertyDefinition.class);
		when(definition.getConstraints()).thenReturn(List.of(constraint));
		when(entityDictionaryService.getProperty(property)).thenReturn(definition);
	}

	private boolean hasStep(String code) {
		for (ScorePart step : context().getSteps()) {
			if (code.equals(step.getCode())) {
				return true;
			}
		}
		return false;
	}

	private ScorePart step(String code) {
		for (ScorePart step : context().getSteps()) {
			if (code.equals(step.getCode())) {
				return step;
			}
		}
		throw new AssertionError("No step " + code);
	}

	private boolean hasPart(String code) {
		for (ScorePart part : context().getParts()) {
			if (code.equals(part.getCode())) {
				return true;
			}
		}
		return false;
	}

	private ScorePart part(String code) {
		for (ScorePart part : context().getParts()) {
			if (code.equals(part.getCode())) {
				return part;
			}
		}
		throw new AssertionError("No part " + code);
	}

	private ScoreContext context() {
		ArgumentCaptor<ScoreContext> captor = ArgumentCaptor.forClass(ScoreContext.class);
		verify(scoreResultWriter).write(eq(product), captor.capture());
		return captor.getValue();
	}

	private ScoreThresholdListDataItem line(String category, String code, Double points) {
		return line(category, code, null, points);
	}

	private ScoreThresholdListDataItem line(String category, String code, String result, Double points) {
		ScoreThresholdListDataItem threshold = new ScoreThresholdListDataItem();
		threshold.setCategory(category);
		threshold.setNutCode(code);
		threshold.setResult(result);
		threshold.setPoints(points);
		return threshold;
	}
}
