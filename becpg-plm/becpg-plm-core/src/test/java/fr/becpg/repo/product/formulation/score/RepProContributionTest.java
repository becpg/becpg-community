/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import fr.becpg.model.GS1Model;
import fr.becpg.model.PackModel;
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
 * Unit tests of {@link RepProContribution}: what the plugin reads of a product.
 *
 * @author matthieu
 */
public class RepProContributionTest {

	private static final double DELTA = 0.0000001d;

	private static final String PLASTIC = "6.3.2";

	private static final String STEEL = "1";

	private static final String STEEL_DANGEROUS = STEEL + RepProContribution.DANGEROUS_SUFFIX;

	private final NodeRef jar = new NodeRef("workspace://SpacesStore/jar");

	private final NodeRef stretchFilm = new NodeRef("workspace://SpacesStore/film");

	private final NodeRef drum = new NodeRef("workspace://SpacesStore/drum");

	private final NodeRef polyethylene = new NodeRef("workspace://SpacesStore/pe");

	private final NodeRef steel = new NodeRef("workspace://SpacesStore/steel");

	private NodeService nodeService;

	private ScoreResultWriter scoreResultWriter;

	private PackagingElementCollector collector;

	private RepProContribution repProContribution;

	private FinishedProductData product;

	@Before
	public void setUp() {
		nodeService = mock(NodeService.class);
		when(nodeService.getProperty(polyethylene, PackModel.PROP_PACK_MATERIAL_ECOTAXE_CATEGORY)).thenReturn(PLASTIC);
		when(nodeService.getProperty(steel, PackModel.PROP_PACK_MATERIAL_ECOTAXE_CATEGORY)).thenReturn(STEEL);
		scoreResultWriter = mock(ScoreResultWriter.class);
		collector = mock(PackagingElementCollector.class);

		ScoreDefinitionItem definition = new ScoreDefinitionItem();
		definition.setThresholdList(List.of(line("Emballage", PLASTIC, 0.28184d), line("Emballage", STEEL, 0.0089d),
				line("Emballage", STEEL_DANGEROUS, 0.0828d), line(RepTariffTable.CATEGORY_REUSABLE, null, 50d)));
		ScoreDefinitionService scoreDefinitionService = mock(ScoreDefinitionService.class);
		when(scoreDefinitionService.findByCode(RepProContribution.SCORE_CODE, null)).thenReturn(Optional.of(definition));

		repProContribution = new RepProContribution(scoreDefinitionService, scoreResultWriter, nodeService, collector);

		product = new FinishedProductData();
		product.setPackMaterialList(new ArrayList<>(List.of(PackMaterialListDataItem.build().withMaterial(polyethylene).withWeight(100d))));
		when(collector.elementsOf(product)).thenReturn(List.of(new PackagingElement(jar, PackagingLevel.Primary, null, polyethylene, 12d),
				new PackagingElement(stretchFilm, PackagingLevel.Tertiary, null, polyethylene, 1000d)));
	}

	@Test
	public void onlyTheTertiaryPackagingIsCharged() {
		repProContribution.formulateScore(product);

		assertEquals(Double.valueOf(1000d), part(PLASTIC).getValue());
		assertEquals(0.28184d, context().getValue(), DELTA);
	}

	@Test
	public void aReturnablePackagingGetsTheReusableReduction() {
		when(nodeService.getProperty(stretchFilm, GS1Model.PROP_IS_PACKAGING_MARKED_RETURNABLE)).thenReturn(Boolean.TRUE);

		repProContribution.formulateScore(product);

		assertEquals(-0.14092d, part(RepProContribution.PART_REUSABLE).getContribution(), DELTA);
		assertEquals(0.14092d, context().getValue(), DELTA);
	}

	@Test
	public void aDangerousSteelPackagingIsChargedAtTheDangerousWasteTariff() {
		when(collector.elementsOf(product)).thenReturn(List.of(new PackagingElement(drum, PackagingLevel.Tertiary, null, steel, 1000d)));
		when(nodeService.getProperty(drum, GS1Model.PROP_IS_DANGEROUS_SUBSTANCE)).thenReturn(Boolean.TRUE);

		repProContribution.formulateScore(product);

		assertFalse(hasPart(STEEL));
		assertEquals(0.0828d, part(STEEL_DANGEROUS).getContribution(), DELTA);
	}

	@Test
	public void nothingIsPublishedWithoutTertiaryPackaging() {
		when(collector.elementsOf(product)).thenReturn(List.of(new PackagingElement(jar, PackagingLevel.Primary, null, polyethylene, 12d)));

		repProContribution.formulateScore(product);

		verify(scoreResultWriter, never()).write(any(), any());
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
		ScoreThresholdListDataItem threshold = new ScoreThresholdListDataItem();
		threshold.setCategory(category);
		threshold.setNutCode(code);
		threshold.setPoints(points);
		return threshold;
	}
}
