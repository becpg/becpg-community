/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.formulation.PackagingElement;
import fr.becpg.repo.product.formulation.score.PpwrRecycledContentCalculator.Status;
import fr.becpg.repo.product.formulation.score.PpwrRecycledContentCalculator.Verdict;
import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Unit tests of {@link PpwrRecycledContentCalculator}: the minimum recycled content of the
 * plastic packaging under the PPWR, checked element by element.
 *
 * @author matthieu
 */
public class PpwrRecycledContentCalculatorTest {

	private static final String PET_CODE = "PET";

	private static final String PP_CODE = "PP";

	private static final String PAPER_CODE = "PAPER";

	private static final String MEDICAL_DEVICE = "MEDICAL_DEVICE";

	private static final String COSMETIC = "COSMETIC";

	private static final double DELTA = 0.000001d;

	private final NodeRef bottle = new NodeRef("workspace://SpacesStore/bottle");

	private final NodeRef cap = new NodeRef("workspace://SpacesStore/cap");

	private final NodeRef box = new NodeRef("workspace://SpacesStore/box");

	private final NodeRef film = new NodeRef("workspace://SpacesStore/film");

	private final NodeRef pet = new NodeRef("workspace://SpacesStore/pet");

	private final NodeRef polypropylene = new NodeRef("workspace://SpacesStore/pp");

	private final NodeRef paper = new NodeRef("workspace://SpacesStore/paper");

	private final Map<NodeRef, String> codes = new HashMap<>();

	private PpwrRecycledContentCalculator calculator;

	@Before
	public void setUp() {
		codes.put(pet, PET_CODE);
		codes.put(polypropylene, PP_CODE);
		codes.put(paper, PAPER_CODE);

		ScoreDefinitionItem definition = new ScoreDefinitionItem();
		definition.setThresholdList(List.of(threshold(PpwrRecycledContentTable.CATEGORY_CONTACT_RATE, PET_CODE, 30d),
				threshold(PpwrRecycledContentTable.CATEGORY_CONTACT_RATE, PP_CODE, 10d),
				threshold(PpwrRecycledContentTable.CATEGORY_OTHER_RATE, PET_CODE, 35d),
				threshold(PpwrRecycledContentTable.CATEGORY_OTHER_RATE, PP_CODE, 35d),
				threshold(PpwrRecycledContentTable.CATEGORY_EXEMPT_USAGE, MEDICAL_DEVICE, null),
				threshold(PpwrRecycledContentTable.CATEGORY_SMALL_PART, null, 5d)));

		calculator = new PpwrRecycledContentCalculator(PpwrRecycledContentTable.of(definition), codes::get);
	}

	@Test
	public void aPetBottleInContactWithThirtyPercentIsCompliant() {
		Verdict verdict = only(calculator.verdictsOf(List.of(contact(bottle, pet, 30d, 30d)), List.of()));

		assertEquals(Status.COMPLIANT, verdict.status());
		assertEquals(30d, verdict.requiredRate(), DELTA);
	}

	@Test
	public void aPetBottleInContactWithTwentyNinePercentIsBelowTheMinimum() {
		Verdict verdict = only(calculator.verdictsOf(List.of(contact(bottle, pet, 30d, 29d)), List.of()));

		assertEquals(Status.BELOW_MINIMUM, verdict.status());
	}

	@Test
	public void aPolypropyleneCapInContactNeedsTenPercent() {
		List<Verdict> verdicts = calculator.verdictsOf(List.of(contact(bottle, pet, 30d, 30d), contact(cap, polypropylene, 3d, 10d)), List.of());

		assertEquals(Status.COMPLIANT, verdicts.get(1).status());
		assertEquals(10d, verdicts.get(1).requiredRate(), DELTA);
	}

	@Test
	public void aPolypropyleneBoxWithoutContactNeedsThirtyFivePercent() {
		Verdict verdict = only(calculator.verdictsOf(List.of(noContact(box, PackagingLevel.Secondary, polypropylene, 50d, 34d)), List.of()));

		assertEquals(Status.BELOW_MINIMUM, verdict.status());
		assertEquals(35d, verdict.requiredRate(), DELTA);
	}

	@Test
	public void anExemptUsageExemptsTheElementsInContact() {
		Verdict verdict = only(calculator.verdictsOf(List.of(contact(bottle, pet, 30d, 0d)), List.of(COSMETIC, MEDICAL_DEVICE)));

		assertEquals(Status.EXEMPT_USAGE, verdict.status());
	}

	@Test
	public void anExemptUsageLeavesTheBoxOfAMedicalDeviceUnderTheRule() {
		Verdict verdict = only(
				calculator.verdictsOf(List.of(noContact(box, PackagingLevel.Secondary, polypropylene, 50d, 20d)), List.of(MEDICAL_DEVICE)));

		assertEquals(Status.BELOW_MINIMUM, verdict.status());
		assertEquals(35d, verdict.requiredRate(), DELTA);
	}

	@Test
	public void anElementUnderFivePercentOfItsUnitIsExempt() {
		List<Verdict> verdicts = calculator
				.verdictsOf(List.of(contact(bottle, pet, 96d, 30d), noContact(film, PackagingLevel.Primary, polypropylene, 4d, null)), List.of());

		assertEquals(Status.EXEMPT_SMALL_PART, verdicts.get(1).status());
		assertEquals(4d, verdicts.get(1).unitShare(), DELTA);
	}

	@Test
	public void anElementOfExactlyFivePercentOfItsUnitIsNotExempt() {
		List<Verdict> verdicts = calculator
				.verdictsOf(List.of(contact(bottle, pet, 95d, 30d), noContact(film, PackagingLevel.Primary, polypropylene, 5d, 0d)), List.of());

		assertEquals(Status.BELOW_MINIMUM, verdicts.get(1).status());
		assertEquals(5d, verdicts.get(1).unitShare(), DELTA);
	}

	@Test
	public void theNumberOfPiecesCountsInTheMassOfALine() {
		PackagingElement fourCaps = new PackagingElement(cap, PackagingLevel.Primary, null, polypropylene, 1d, 1d, 4d, 0d, true, null);

		List<Verdict> verdicts = calculator.verdictsOf(List.of(contact(bottle, pet, 76d, 30d), fourCaps), List.of());

		assertEquals(5d, verdicts.get(1).unitShare(), DELTA);
		assertEquals(Status.BELOW_MINIMUM, verdicts.get(1).status());
	}

	@Test
	public void anElementStatingNoRecycledContentIsReportedAsSuch() {
		Verdict verdict = only(calculator.verdictsOf(List.of(contact(bottle, pet, 30d, null)), List.of()));

		assertEquals(Status.NOT_STATED, verdict.status());
	}

	@Test
	public void aMaterialWithoutRateGivesNoVerdict() {
		assertTrue(calculator.verdictsOf(List.of(noContact(box, PackagingLevel.Secondary, paper, 50d, null)), List.of()).isEmpty());
	}

	@Test
	public void anElementWithoutMaterialGivesNoVerdict() {
		assertTrue(calculator.verdictsOf(List.of(noContact(box, PackagingLevel.Secondary, null, 50d, null)), List.of()).isEmpty());
	}

	@Test
	public void eachPackagingLevelHasItsOwnMass() {
		List<Verdict> verdicts = calculator
				.verdictsOf(List.of(contact(bottle, pet, 1000d, 30d), noContact(film, PackagingLevel.Secondary, polypropylene, 20d, null)), List.of());

		assertEquals(100d, verdicts.get(1).unitShare(), DELTA);
		assertEquals(Status.NOT_STATED, verdicts.get(1).status());
	}

	@Test
	public void aLineWithoutLevelWeighsInThePrimaryUnit() {
		List<Verdict> verdicts = calculator
				.verdictsOf(List.of(contact(bottle, pet, 96d, 30d), noContact(film, null, polypropylene, 4d, null)), List.of());

		assertEquals(Status.EXEMPT_SMALL_PART, verdicts.get(1).status());
	}

	private Verdict only(List<Verdict> verdicts) {
		assertEquals(1, verdicts.size());
		return verdicts.get(0);
	}

	private PackagingElement contact(NodeRef source, NodeRef material, double weight, Double recycled) {
		return new PackagingElement(source, PackagingLevel.Primary, null, material, weight, weight, 1d, recycled, true, null);
	}

	private PackagingElement noContact(NodeRef source, PackagingLevel level, NodeRef material, double weight, Double recycled) {
		return new PackagingElement(source, level, null, material, weight, weight, 1d, recycled, false, null);
	}

	private ScoreThresholdListDataItem threshold(String category, String code, Double points) {
		ScoreThresholdListDataItem threshold = new ScoreThresholdListDataItem();
		threshold.setCategory(category);
		threshold.setNutCode(code);
		threshold.setPoints(points);
		return threshold;
	}
}
