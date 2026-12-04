/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.Before;
import org.junit.Test;

import fr.becpg.repo.product.data.productList.LabelClaimListDataItem;
import fr.becpg.repo.product.formulation.score.PpwrSubstanceCalculator.Packaging;
import fr.becpg.repo.product.formulation.score.PpwrSubstanceCalculator.Status;
import fr.becpg.repo.product.formulation.score.PpwrSubstanceCalculator.Verdict;
import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Unit tests of {@link PpwrSubstanceCalculator}: claim value mapping, packaging scope
 * filtering and overall score class rules.
 *
 * @author matthieu
 */
public class PpwrSubstanceCalculatorTest {

	private static final String HEAVY_METALS = "PPWR_HEAVY_METALS";

	private static final String PFAS_FREE = "PPWR_PFAS_FREE";

	private static final String BPA_FREE = "BPA_FREE";

	private static final String JAR_ID = "pkg-jar";

	private static final String JAR_NAME = "PET jar";

	private static final String CARTON_ID = "pkg-carton";

	private static final String CARTON_NAME = "Cardboard box";

	private PpwrSubstanceCalculator calculator;

	@Before
	public void setUp() {
		ScoreDefinitionItem definition = new ScoreDefinitionItem();
		definition.setThresholdList(List.of(
				threshold(PpwrSubstanceTable.CATEGORY_ALL_PACKAGINGS, HEAVY_METALS),
				threshold(PpwrSubstanceTable.CATEGORY_CONTACT_ONLY, PFAS_FREE),
				threshold(PpwrSubstanceTable.CATEGORY_CONTACT_ONLY, BPA_FREE)));
		calculator = new PpwrSubstanceCalculator(PpwrSubstanceTable.of(definition));
	}

	@Test
	public void mapsAllClaimValuesToExpectedStatus() {
		assertEquals(Status.DECLARED, PpwrSubstanceCalculator.statusOf(LabelClaimListDataItem.VALUE_TRUE));
		assertEquals(Status.DECLARED, PpwrSubstanceCalculator.statusOf(LabelClaimListDataItem.VALUE_CERTIFIED));
		assertEquals(Status.REFUSED, PpwrSubstanceCalculator.statusOf(LabelClaimListDataItem.VALUE_FALSE));
		assertEquals(Status.NOT_STATED, PpwrSubstanceCalculator.statusOf(null));
		assertEquals(Status.NOT_STATED, PpwrSubstanceCalculator.statusOf(LabelClaimListDataItem.VALUE_EMPTY));
		assertEquals(Status.NOT_STATED, PpwrSubstanceCalculator.statusOf(LabelClaimListDataItem.VALUE_NA));
		assertEquals(Status.NOT_STATED, PpwrSubstanceCalculator.statusOf(LabelClaimListDataItem.VALUE_SUITABLE));
		assertEquals(Status.NOT_STATED, PpwrSubstanceCalculator.statusOf("unknown"));
	}

	@Test
	public void mergeClaimValuePrefersRefusedOverDeclaredOverNotStated() {
		assertEquals(LabelClaimListDataItem.VALUE_FALSE,
				PpwrSubstanceCalculator.mergeClaimValue(LabelClaimListDataItem.VALUE_TRUE, LabelClaimListDataItem.VALUE_FALSE));
		assertEquals(LabelClaimListDataItem.VALUE_FALSE,
				PpwrSubstanceCalculator.mergeClaimValue(LabelClaimListDataItem.VALUE_FALSE, LabelClaimListDataItem.VALUE_TRUE));
		assertEquals(LabelClaimListDataItem.VALUE_TRUE,
				PpwrSubstanceCalculator.mergeClaimValue(LabelClaimListDataItem.VALUE_NA, LabelClaimListDataItem.VALUE_TRUE));
		assertEquals(LabelClaimListDataItem.VALUE_CERTIFIED,
				PpwrSubstanceCalculator.mergeClaimValue(LabelClaimListDataItem.VALUE_CERTIFIED, LabelClaimListDataItem.VALUE_EMPTY));
	}

	@Test
	public void checksAllPackagingsAndContactClaimsOnFoodContactPackaging() {
		Map<String, String> claims = Map.of(
				HEAVY_METALS, LabelClaimListDataItem.VALUE_TRUE,
				PFAS_FREE, LabelClaimListDataItem.VALUE_CERTIFIED,
				BPA_FREE, LabelClaimListDataItem.VALUE_FALSE);
		Packaging jar = new Packaging(JAR_ID, JAR_NAME, true, claims);

		List<Verdict> verdicts = calculator.verdictsOf(List.of(jar));

		assertEquals(3, verdicts.size());
		assertEquals(new Verdict(JAR_ID, JAR_NAME, HEAVY_METALS, Status.DECLARED), verdicts.get(0));
		assertEquals(new Verdict(JAR_ID, JAR_NAME, PFAS_FREE, Status.DECLARED), verdicts.get(1));
		assertEquals(new Verdict(JAR_ID, JAR_NAME, BPA_FREE, Status.REFUSED), verdicts.get(2));
		assertEquals(Optional.of(PpwrSubstanceCalculator.CLASS_FAILING), PpwrSubstanceCalculator.scoreClassOf(verdicts));
		assertEquals(1, PpwrSubstanceCalculator.countRefused(verdicts));
	}

	@Test
	public void skipsContactOnlyClaimsOnNonContactPackaging() {
		Map<String, String> claims = Map.of(
				HEAVY_METALS, LabelClaimListDataItem.VALUE_TRUE,
				PFAS_FREE, LabelClaimListDataItem.VALUE_FALSE);
		Packaging carton = new Packaging(CARTON_ID, CARTON_NAME, false, claims);

		List<Verdict> verdicts = calculator.verdictsOf(List.of(carton));

		assertEquals(1, verdicts.size());
		assertEquals(new Verdict(CARTON_ID, CARTON_NAME, HEAVY_METALS, Status.DECLARED), verdicts.get(0));
		assertEquals(Optional.of(PpwrSubstanceCalculator.CLASS_COMPLIANT), PpwrSubstanceCalculator.scoreClassOf(verdicts));
	}

	@Test
	public void scoresOkWhenClaimsAreNotStatedAndNoneIsRefused() {
		Map<String, String> claims = new HashMap<>();
		claims.put(HEAVY_METALS, LabelClaimListDataItem.VALUE_NA);
		claims.put(PFAS_FREE, LabelClaimListDataItem.VALUE_EMPTY);
		Packaging jar = new Packaging(JAR_ID, JAR_NAME, true, claims);

		List<Verdict> verdicts = calculator.verdictsOf(List.of(jar));

		assertEquals(3, verdicts.size());
		assertEquals(Status.NOT_STATED, verdicts.get(0).status());
		assertEquals(Status.NOT_STATED, verdicts.get(1).status());
		assertEquals(Status.NOT_STATED, verdicts.get(2).status());
		assertEquals(Optional.of(PpwrSubstanceCalculator.CLASS_COMPLIANT), PpwrSubstanceCalculator.scoreClassOf(verdicts));
		assertEquals(0, PpwrSubstanceCalculator.countRefused(verdicts));
	}

	@Test
	public void scoresKoAsSoonAsOnePackagingRefusesOneClaim() {
		Packaging carton = new Packaging(CARTON_ID, CARTON_NAME, false, Map.of(HEAVY_METALS, LabelClaimListDataItem.VALUE_TRUE));
		Packaging jar = new Packaging(JAR_ID, JAR_NAME, true, Map.of(
				HEAVY_METALS, LabelClaimListDataItem.VALUE_TRUE,
				PFAS_FREE, LabelClaimListDataItem.VALUE_FALSE));

		List<Verdict> verdicts = calculator.verdictsOf(List.of(carton, jar));

		assertEquals(4, verdicts.size());
		assertEquals(Optional.of(PpwrSubstanceCalculator.CLASS_FAILING), PpwrSubstanceCalculator.scoreClassOf(verdicts));
		assertEquals(1, PpwrSubstanceCalculator.countRefused(verdicts));
	}

	@Test
	public void returnsNoVerdictAndNoClassWithEmptyTable() {
		PpwrSubstanceCalculator emptyCalculator = new PpwrSubstanceCalculator(PpwrSubstanceTable.of(new ScoreDefinitionItem()));
		Packaging jar = new Packaging(JAR_ID, JAR_NAME, true, Map.of(HEAVY_METALS, LabelClaimListDataItem.VALUE_FALSE));

		List<Verdict> verdicts = emptyCalculator.verdictsOf(List.of(jar));

		assertTrue(verdicts.isEmpty());
		assertEquals(Optional.empty(), PpwrSubstanceCalculator.scoreClassOf(verdicts));
	}

	@Test
	public void returnsNoVerdictAndNoClassWithoutPackagings() {
		List<Verdict> verdicts = calculator.verdictsOf(List.of());

		assertTrue(verdicts.isEmpty());
		assertEquals(Optional.empty(), PpwrSubstanceCalculator.scoreClassOf(verdicts));
	}

	@Test
	public void returnsNoVerdictWhenOnlyContactRulesExistAndNoPackagingTouchesProduct() {
		ScoreDefinitionItem contactOnlyDefinition = new ScoreDefinitionItem();
		contactOnlyDefinition.setThresholdList(List.of(threshold(PpwrSubstanceTable.CATEGORY_CONTACT_ONLY, PFAS_FREE)));
		PpwrSubstanceCalculator contactOnlyCalculator = new PpwrSubstanceCalculator(PpwrSubstanceTable.of(contactOnlyDefinition));
		Packaging carton = new Packaging(CARTON_ID, CARTON_NAME, false, Map.of());

		List<Verdict> verdicts = contactOnlyCalculator.verdictsOf(List.of(carton));

		assertTrue(verdicts.isEmpty());
		assertEquals(Optional.empty(), PpwrSubstanceCalculator.scoreClassOf(verdicts));
	}

	private ScoreThresholdListDataItem threshold(String category, String code) {
		ScoreThresholdListDataItem threshold = new ScoreThresholdListDataItem();
		threshold.setCategory(category);
		threshold.setNutCode(code);
		return threshold;
	}
}
