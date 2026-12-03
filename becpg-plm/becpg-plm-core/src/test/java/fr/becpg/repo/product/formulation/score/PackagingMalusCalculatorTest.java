/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import static org.junit.Assert.assertEquals;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.formulation.PackagingElement;
import fr.becpg.repo.product.formulation.score.PackagingMalusCalculator.MaterialReference;
import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Unit tests of {@link PackagingMalusCalculator} on the packagings of ticket #38871, whose
 * expected malus follows the method of Open Food Facts.
 *
 * @author matthieu
 */
public class PackagingMalusCalculatorTest {

	private static final String LID = "LID";

	private static final String SEAL = "PEEL_OFF_FOIL_LID";

	private static final String UNKNOWN_FEATURE = "HANDLE";

	private static final String ALUMINIUM_CODE = "METAL_ALUMINUM";

	private final NodeRef jar = new NodeRef("workspace://SpacesStore/jar");

	private final NodeRef seal = new NodeRef("workspace://SpacesStore/seal");

	private final NodeRef lid = new NodeRef("workspace://SpacesStore/lid");

	private final NodeRef polypropylene = new NodeRef("workspace://SpacesStore/pp");

	private final NodeRef polyethyleneTerephthalate = new NodeRef("workspace://SpacesStore/pet");

	private final NodeRef polystyrene = new NodeRef("workspace://SpacesStore/ps");

	private final NodeRef aluminium = new NodeRef("workspace://SpacesStore/aluminium");

	private final NodeRef paper = new NodeRef("workspace://SpacesStore/paper");

	private final NodeRef unscored = new NodeRef("workspace://SpacesStore/unscored");

	private final Map<NodeRef, Integer> scores = new HashMap<>();

	private PackagingMalusCalculator calculator;

	@Before
	public void setUp() {
		scores.put(polypropylene, 21);
		scores.put(polyethyleneTerephthalate, 21);
		scores.put(polystyrene, 0);
		scores.put(aluminium, 72);
		scores.put(paper, 92);

		ScoreDefinitionItem definition = new ScoreDefinitionItem();
		definition.setThresholdList(List.of(threshold(PackagingScoreTable.CATEGORY_RATIO, LID, 0.2d),
				threshold(PackagingScoreTable.CATEGORY_RATIO, SEAL, 0.1d),
				threshold(PackagingScoreTable.CATEGORY_MATERIAL_SCORE, ALUMINIUM_CODE + PackagingScoreTable.COUPLE_SEPARATOR + SEAL, 36d)));

		calculator = new PackagingMalusCalculator(PackagingScoreTable.of(definition), new MaterialReference() {

			@Override
			public Integer scoreOf(NodeRef material) {
				return scores.get(material);
			}

			@Override
			public String codeOf(NodeRef material) {
				return aluminium.equals(material) ? ALUMINIUM_CODE : null;
			}
		});
	}

	@Test
	public void aJarItsAluminiumSealAndItsLidLoseTenPoints() {
		// 100 - (79 x 1 + 64 x 0.1 + 79 x 0.2) = -1.2
		assertEquals(-10, calculator.malusOf(List.of(element(jar, null, polypropylene, 12d), element(seal, SEAL, aluminium, 0.97d),
				element(lid, LID, polyethyleneTerephthalate, 4.9d))));
	}

	@Test
	public void theWeightOfAnElementDoesNotCount() {
		assertEquals(-10, calculator.malusOf(List.of(element(jar, null, polypropylene, 11d), element(seal, SEAL, aluminium, 0.97d),
				element(lid, LID, polypropylene, 4.7d))));
	}

	@Test
	public void sixPolystyreneJarsWithPaperSealsLoseTenPoints() {
		// 100 - (100 x 1 + 8 x 0.1) = -0.8
		assertEquals(-10, calculator.malusOf(List.of(element(jar, null, polystyrene, 24.9d), element(seal, SEAL, paper, 1.62d))));
	}

	@Test
	public void aProductWithoutPackagingGetsTheWorstMalus() {
		assertEquals(PackagingMalusCalculator.WORST_MALUS, calculator.malusOf(List.of()));
	}

	@Test
	public void theMalusNeverGoesBelowItsFloor() {
		assertEquals(PackagingMalusCalculator.WORST_MALUS,
				calculator.malusOf(List.of(element(jar, null, polystyrene, 10d), element(lid, null, polystyrene, 10d))));
	}

	@Test
	public void aFeatureWithoutRatioCountsAsAContainer() {
		// 100 - (8 x 1) = 92
		assertEquals(-1, calculator.malusOf(List.of(element(jar, UNKNOWN_FEATURE, paper, 5d))));
	}

	@Test
	public void aMaterialWithoutScoreCountsForZero() {
		assertEquals(-10, calculator.malusOf(List.of(element(jar, null, unscored, 5d))));
		assertEquals(-10, calculator.malusOf(List.of(element(jar, null, null, 0d))));
	}

	@Test
	public void theLinesOfOneContainerCountOnceOnTheirWeightedAverage() {
		// one jar: 3/4 paper (92) and 1/4 polystyrene (0) = 69, so 100 - 31 = 69
		assertEquals(-3, calculator.malusOf(List.of(element(jar, null, paper, 30d), element(jar, null, polystyrene, 10d))));
	}

	@Test
	public void linesWithoutWeightAverageEvenly() {
		// one jar: paper (92) and polystyrene (0) = 46, so 100 - 54 = 46
		assertEquals(-5, calculator.malusOf(List.of(element(jar, null, paper, 0d), element(jar, null, polystyrene, 0d))));
	}

	@Test
	public void aluminiumScoresHigherAsAContainerThanAsASeal() {
		// container: 100 - 28 = 72 ; seal: 100 - 64 x 0.1 = 93.6
		assertEquals(-3, calculator.malusOf(List.of(element(jar, null, aluminium, 10d))));
		assertEquals(-1, calculator.malusOf(List.of(element(seal, SEAL, aluminium, 1d))));
	}

	private PackagingElement element(NodeRef source, String featureCode, NodeRef material, double weight) {
		return new PackagingElement(source, PackagingLevel.Primary, featureCode, material, weight);
	}

	private ScoreThresholdListDataItem threshold(String category, String code, double points) {
		ScoreThresholdListDataItem threshold = new ScoreThresholdListDataItem();
		threshold.setCategory(category);
		threshold.setNutCode(code);
		threshold.setPoints(points);
		return threshold;
	}
}
