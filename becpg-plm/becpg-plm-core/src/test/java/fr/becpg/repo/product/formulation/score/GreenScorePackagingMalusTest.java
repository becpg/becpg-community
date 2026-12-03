/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.model.PackModel;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.formulation.PackagingElement;
import fr.becpg.repo.product.formulation.PackagingElementCollector;
import fr.becpg.repo.product.formulation.ecoscore.EcoScoreContext;
import fr.becpg.repo.score.ScoreDefinitionService;

/**
 * Unit tests of {@link GreenScorePackagingMalus}: which elements of a product count.
 *
 * @author matthieu
 */
public class GreenScorePackagingMalusTest {

	private static final String VERSION = "2024";

	private final NodeRef jar = new NodeRef("workspace://SpacesStore/jar");

	private final NodeRef pallet = new NodeRef("workspace://SpacesStore/pallet");

	private final NodeRef paper = new NodeRef("workspace://SpacesStore/paper");

	private final NodeRef polystyrene = new NodeRef("workspace://SpacesStore/ps");

	private final FinishedProductData product = new FinishedProductData();

	private PackagingElementCollector collector;

	private GreenScorePackagingMalus packagingMalus;

	@Before
	public void setUp() {
		NodeService nodeService = mock(NodeService.class);
		when(nodeService.getProperty(paper, PackModel.PROP_PM_ECOSCORE)).thenReturn(92);
		when(nodeService.getProperty(polystyrene, PackModel.PROP_PM_ECOSCORE)).thenReturn(0);
		ScoreDefinitionService scoreDefinitionService = mock(ScoreDefinitionService.class);
		when(scoreDefinitionService.findByCode(EcoScoreContext.SCORE_CODE, VERSION)).thenReturn(Optional.empty());
		collector = mock(PackagingElementCollector.class);
		when(collector.elementsOf(product)).thenReturn(List.of());
		when(collector.materialElementsOf(product)).thenReturn(List.of());

		packagingMalus = new GreenScorePackagingMalus(collector, scoreDefinitionService, nodeService);
	}

	@Test
	public void onlyThePrimaryPackagingCounts() {
		when(collector.elementsOf(product)).thenReturn(List.of(new PackagingElement(jar, PackagingLevel.Primary, null, paper, 10d),
				new PackagingElement(pallet, PackagingLevel.Tertiary, null, polystyrene, 20000d)));

		assertEquals(-1, packagingMalus.malusOf(product, VERSION));
	}

	@Test
	public void anElementWithoutLevelIsPrimary() {
		when(collector.elementsOf(product)).thenReturn(List.of(new PackagingElement(jar, null, null, paper, 10d)));

		assertEquals(-1, packagingMalus.malusOf(product, VERSION));
	}

	@Test
	public void theMaterialListStandsInForAMissingPackagingListAsOneContainer() {
		// 10 g of paper (92) and 1 g of polystyrene (0) average 83.6, as when the malus was weighted by weight
		when(collector.materialElementsOf(product)).thenReturn(List.of(new PackagingElement(null, PackagingLevel.Primary, null, paper, 10d),
				new PackagingElement(null, PackagingLevel.Primary, null, polystyrene, 1d)));

		assertEquals(-2, packagingMalus.malusOf(product, VERSION));
	}

	@Test
	public void aProductWithoutAnyPackagingGetsTheWorstMalus() {
		assertEquals(PackagingMalusCalculator.WORST_MALUS, packagingMalus.malusOf(product, VERSION));
	}
}
