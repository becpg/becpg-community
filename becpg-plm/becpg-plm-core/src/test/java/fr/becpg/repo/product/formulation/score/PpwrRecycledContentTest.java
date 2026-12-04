/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.GS1Model;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.formulation.PackagingElement;
import fr.becpg.repo.product.formulation.PackagingElementCollector;
import fr.becpg.repo.regulatory.RequirementDataType;
import fr.becpg.repo.regulatory.RequirementListDataItem;
import fr.becpg.repo.regulatory.RequirementType;
import fr.becpg.repo.score.ScoreContext;
import fr.becpg.repo.score.ScoreDefinitionService;
import fr.becpg.repo.score.ScorePart;
import fr.becpg.repo.score.ScoreResultWriter;
import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Unit tests of {@link PpwrRecycledContent}: what the plugin reads of a product, publishes
 * and raises on it.
 *
 * @author matthieu
 */
public class PpwrRecycledContentTest {

	private static final String LISTED_VERSION = "2030";

	private static final String PET_CODE = "PET";

	private static final String PET_NAME = "Polyethylene terephthalate";

	private static final String PP_CODE = "PP";

	private static final String PP_NAME = "Polypropylene";

	private static final String PAPER_CODE = "PAPER";

	private static final String MEDICAL_DEVICE = "MEDICAL_DEVICE";

	private static final String BOTTLE_LABEL = "Bottle";

	private static final String BOTTLE_NAME = "Bottle 500 mL";

	private static final String POT_NAME = "Pot 150 g";

	private static final String CAP_LABEL = "Cap";

	private static final String BOTTLE_TYPE = "BO";

	private static final String JAR_TYPE = "JR";

	private static final String BELOW_MINIMUM_STEP = PpwrRecycledContent.PART_PREFIX + "BELOW_MINIMUM";

	private final NodeRef productRef = new NodeRef("workspace://SpacesStore/product");

	private final NodeRef bottle = new NodeRef("workspace://SpacesStore/bottle");

	private final NodeRef cap = new NodeRef("workspace://SpacesStore/cap");

	private final NodeRef pet = new NodeRef("workspace://SpacesStore/pet");

	private final NodeRef polypropylene = new NodeRef("workspace://SpacesStore/pp");

	private final NodeRef paper = new NodeRef("workspace://SpacesStore/paper");

	private final NodeRef medicalDevice = new NodeRef("workspace://SpacesStore/medicalDevice");

	private NodeService nodeService;

	private ScoreDefinitionService scoreDefinitionService;

	private ScoreResultWriter scoreResultWriter;

	private PackagingElementCollector collector;

	private PpwrRecycledContent ppwrRecycledContent;

	private FinishedProductData product;

	private ScoreDefinitionItem definition;

	private List<Object[]> capturedMessageArgs;

	@Before
	public void setUp() {
		nodeService = mock(NodeService.class);
		when(nodeService.getProperty(pet, BeCPGModel.PROP_LV_CODE)).thenReturn(PET_CODE);
		when(nodeService.getProperty(pet, BeCPGModel.PROP_LV_VALUE)).thenReturn(PET_NAME);
		when(nodeService.getProperty(polypropylene, BeCPGModel.PROP_LV_CODE)).thenReturn(PP_CODE);
		when(nodeService.getProperty(polypropylene, BeCPGModel.PROP_LV_VALUE)).thenReturn(PP_NAME);
		when(nodeService.getProperty(paper, BeCPGModel.PROP_LV_CODE)).thenReturn(PAPER_CODE);
		when(nodeService.getProperty(medicalDevice, PLMModel.PROP_REGULATORY_CODE)).thenReturn(MEDICAL_DEVICE);
		scoreResultWriter = mock(ScoreResultWriter.class);
		when(scoreResultWriter.listedVersions(any(), eq(PpwrRecycledContent.SCORE_CODE))).thenReturn(List.of(LISTED_VERSION));
		collector = mock(PackagingElementCollector.class);
		when(collector.materialElementsOf(any())).thenReturn(List.of());

		definition = new ScoreDefinitionItem();
		definition.setThresholdList(new ArrayList<>(List.of(threshold(PpwrRecycledContentTable.CATEGORY_CONTACT_RATE, PET_CODE, 30d),
				threshold(PpwrRecycledContentTable.CATEGORY_CONTACT_RATE, PP_CODE, 10d),
				threshold(PpwrRecycledContentTable.CATEGORY_OTHER_RATE, PET_CODE, 35d),
				threshold(PpwrRecycledContentTable.CATEGORY_OTHER_RATE, PP_CODE, 35d),
				threshold(PpwrRecycledContentTable.CATEGORY_BEVERAGE_CONTAINER_TYPE, BOTTLE_TYPE, null),
				threshold(PpwrRecycledContentTable.CATEGORY_BEVERAGE_MAX_VOLUME, null, 3d),
				threshold(PpwrRecycledContentTable.CATEGORY_BEVERAGE_RATE, null, 30d),
				threshold(PpwrRecycledContentTable.CATEGORY_EXEMPT_USAGE, MEDICAL_DEVICE, null),
				threshold(PpwrRecycledContentTable.CATEGORY_SMALL_PART, null, 5d))));
		scoreDefinitionService = mock(ScoreDefinitionService.class);
		when(scoreDefinitionService.findByCode(PpwrRecycledContent.SCORE_CODE, null)).thenReturn(Optional.of(definition));

		capturedMessageArgs = new ArrayList<>();
		ppwrRecycledContent = new PpwrRecycledContent(scoreDefinitionService, scoreResultWriter, nodeService, collector) {

			@Override
			protected MLText message(String key, Object... arguments) {
				capturedMessageArgs.add(Arrays.copyOf(arguments, arguments.length));
				return new MLText(key);
			}
		};

		product = new FinishedProductData();
		product.setNodeRef(productRef);
		product.setReqCtrlList(new ArrayList<>());
	}

	@Test
	public void theScoreCountsTheFailingElements() {
		packagedIn(element(bottle, BOTTLE_LABEL, 29d), element(cap, null, null), element(bottle, BOTTLE_LABEL, 30d));

		ppwrRecycledContent.formulateScore(product);

		assertEquals(Double.valueOf(2d), context().getValue());
		assertEquals(PpwrRecycledContent.CLASS_FAILING, context().getScoreClass());
	}

	@Test
	public void aCompliantPackagingIsClassedOkAndRaisesNoRequirement() {
		packagedIn(element(bottle, BOTTLE_LABEL, 30d));

		ppwrRecycledContent.formulateScore(product);

		assertEquals(Double.valueOf(0d), context().getValue());
		assertEquals(PpwrRecycledContent.CLASS_COMPLIANT, context().getScoreClass());
		assertTrue(product.getReqCtrlList().isEmpty());
	}

	@Test
	public void anElementBelowTheMinimumRaisesAForbiddenRequirement() {
		packagedIn(element(bottle, BOTTLE_LABEL, 29d));

		ppwrRecycledContent.formulateScore(product);

		RequirementListDataItem requirement = onlyRequirement();
		assertEquals(RequirementType.Forbidden, requirement.getReqType());
		assertEquals(RequirementDataType.Packaging, requirement.getReqDataType());
		assertEquals(List.of(bottle), requirement.getSources());
	}

	@Test
	public void anElementStatingNoRecycledContentRaisesAToleratedRequirement() {
		packagedIn(element(cap, null, null));

		ppwrRecycledContent.formulateScore(product);

		assertEquals(RequirementType.Tolerated, onlyRequirement().getReqType());
	}

	@Test
	public void eachElementIsStatedUnderItsLabelAndItsMaterial() {
		packagedIn(element(bottle, BOTTLE_LABEL, 29d));

		ppwrRecycledContent.formulateScore(product);

		ScorePart step = context().getSteps().get(0);
		assertEquals(BELOW_MINIMUM_STEP, step.getCode());
		assertEquals(BOTTLE_LABEL + " - " + PET_NAME, step.getLabel());
		assertEquals(Double.valueOf(29d), step.getValue());
		assertEquals(Double.valueOf(30d), step.getWeight());
	}

	@Test
	public void eachOutcomeIsAPartCountingItsElements() {
		packagedIn(element(bottle, BOTTLE_LABEL, 29d), element(cap, null, 10d));

		ppwrRecycledContent.formulateScore(product);

		ScorePart part = context().getParts().get(0);
		assertEquals(BELOW_MINIMUM_STEP, part.getCode());
		assertEquals(Double.valueOf(2d), part.getValue());
	}

	@Test
	public void theRegulatoryUsageOfTheProductIsReadFromTheRepository() {
		product.setRegulatoryUsagesRef(List.of(medicalDevice));
		packagedIn(element(bottle, BOTTLE_LABEL, 0d));

		ppwrRecycledContent.formulateScore(product);

		assertEquals(Double.valueOf(0d), context().getValue());
		assertTrue(product.getReqCtrlList().isEmpty());
	}

	@Test
	public void anUnlistedScoreRaisesNoRequirement() {
		when(scoreResultWriter.listedVersions(any(), eq(PpwrRecycledContent.SCORE_CODE))).thenReturn(List.of());
		when(collector.elementsOf(product))
				.thenReturn(List.of(new PackagingElement(bottle, PackagingLevel.Primary, null, polypropylene, 10d, 10d, 1d, null, true, null)));

		ppwrRecycledContent.formulateScore(product);

		verify(scoreResultWriter, never()).write(any(), any());
		assertTrue(product.getReqCtrlList().isEmpty());
	}

	@Test
	public void nothingIsPublishedWithoutAnyPlasticElement() {
		when(collector.elementsOf(product))
				.thenReturn(List.of(new PackagingElement(bottle, PackagingLevel.Primary, null, paper, 10d, 10d, 1d, null, true, null)));

		ppwrRecycledContent.formulateScore(product);

		verify(scoreResultWriter, never()).write(any(), any());
		assertTrue(product.getReqCtrlList().isEmpty());
	}

	@Test
	public void nothingIsPublishedWithoutAnyPackagingElement() {
		when(collector.elementsOf(product)).thenReturn(List.of());

		ppwrRecycledContent.formulateScore(product);

		verify(scoreResultWriter, never()).write(any(), any());
	}

	@Test
	public void nothingIsPublishedWithoutTheDefinitionOfTheScore() {
		when(scoreDefinitionService.findByCode(PpwrRecycledContent.SCORE_CODE, null)).thenReturn(Optional.empty());
		packagedIn(element(bottle, BOTTLE_LABEL, 29d));

		ppwrRecycledContent.formulateScore(product);

		verify(scoreResultWriter, never()).write(any(), any());
		assertTrue(product.getReqCtrlList().isEmpty());
	}

	@Test
	public void aProductSoldInMillilitresInABeverageBottleAppliesTheBeverageRate() {
		product.setUnit(ProductUnit.mL);
		product.setQty(500d);
		when(nodeService.getProperty(bottle, GS1Model.PROP_PACKAGING_TYPE_CODE)).thenReturn(BOTTLE_TYPE);
		packagedIn(new PackagingElement(bottle, PackagingLevel.Primary, null, polypropylene, 20d, 20d, 1d, 20d, true, BOTTLE_LABEL));

		ppwrRecycledContent.formulateScore(product);

		assertEquals(PpwrRecycledContent.CLASS_FAILING, context().getScoreClass());
		assertEquals(Double.valueOf(30d), context().getSteps().get(0).getWeight());
	}

	@Test
	public void aProductSoldInKilogramsInABottleDoesNotApplyTheBeverageRate() {
		product.setUnit(ProductUnit.kg);
		product.setQty(1d);
		product.setNetVolume(1d);
		when(nodeService.getProperty(bottle, GS1Model.PROP_PACKAGING_TYPE_CODE)).thenReturn(BOTTLE_TYPE);
		packagedIn(new PackagingElement(bottle, PackagingLevel.Primary, null, polypropylene, 20d, 20d, 1d, 20d, true, BOTTLE_LABEL));

		ppwrRecycledContent.formulateScore(product);

		assertEquals(PpwrRecycledContent.CLASS_COMPLIANT, context().getScoreClass());
		assertEquals(Double.valueOf(10d), context().getSteps().get(0).getWeight());
	}

	@Test
	public void aProductAboveThreeLitresInABottleDoesNotApplyTheBeverageRate() {
		product.setUnit(ProductUnit.L);
		product.setQty(5d);
		when(nodeService.getProperty(bottle, GS1Model.PROP_PACKAGING_TYPE_CODE)).thenReturn(BOTTLE_TYPE);
		packagedIn(new PackagingElement(bottle, PackagingLevel.Primary, null, polypropylene, 20d, 20d, 1d, 20d, true, BOTTLE_LABEL));

		ppwrRecycledContent.formulateScore(product);

		assertEquals(PpwrRecycledContent.CLASS_COMPLIANT, context().getScoreClass());
		assertEquals(Double.valueOf(10d), context().getSteps().get(0).getWeight());
	}

	@Test
	public void aBottleWithAnotherPackagingTypeDoesNotApplyTheBeverageRate() {
		product.setUnit(ProductUnit.cL);
		product.setQty(50d);
		when(nodeService.getProperty(bottle, GS1Model.PROP_PACKAGING_TYPE_CODE)).thenReturn(JAR_TYPE);
		packagedIn(new PackagingElement(bottle, PackagingLevel.Primary, null, polypropylene, 20d, 20d, 1d, 20d, true, BOTTLE_LABEL));

		ppwrRecycledContent.formulateScore(product);

		assertEquals(PpwrRecycledContent.CLASS_COMPLIANT, context().getScoreClass());
		assertEquals(Double.valueOf(10d), context().getSteps().get(0).getWeight());
	}

	@Test
	public void the2040TargetIsShownInTheDetailWithoutChangingVerdictOrRequirements() {
		definition.getThresholdList().add(threshold(PpwrRecycledContentTable.CATEGORY_CONTACT_RATE_2040, PET_CODE, 50d));
		packagedIn(element(bottle, BOTTLE_LABEL, 30d));

		ppwrRecycledContent.formulateScore(product);

		ScoreContext ctx = context();
		assertEquals(PpwrRecycledContent.CLASS_COMPLIANT, ctx.getScoreClass());
		assertEquals(Double.valueOf(0d), ctx.getValue());
		assertTrue(product.getReqCtrlList().isEmpty());
		assertEquals(2, ctx.getSteps().size());
		ScorePart step2040 = ctx.getSteps().get(1);
		assertEquals(PpwrRecycledContent.PART_2040, step2040.getCode());
		assertEquals(Double.valueOf(30d), step2040.getValue());
		assertEquals(Double.valueOf(50d), step2040.getWeight());
		assertEquals(PpwrRecycledContent.CLASS_FAILING, step2040.getScoreClass());
	}

	@Test
	public void anElementMeeting2040ShowsOkOnThe2040Step() {
		definition.getThresholdList().add(threshold(PpwrRecycledContentTable.CATEGORY_CONTACT_RATE_2040, PET_CODE, 50d));
		packagedIn(element(bottle, BOTTLE_LABEL, 55d));

		ppwrRecycledContent.formulateScore(product);

		ScorePart step2040 = context().getSteps().get(1);
		assertEquals(PpwrRecycledContent.PART_2040, step2040.getCode());
		assertEquals(PpwrRecycledContent.CLASS_COMPLIANT, step2040.getScoreClass());
		assertEquals(Double.valueOf(50d), step2040.getWeight());
	}

	@Test
	public void no2040StepIsShownWhen2040RowsAreAbsent() {
		packagedIn(element(bottle, BOTTLE_LABEL, 30d));

		ppwrRecycledContent.formulateScore(product);

		assertEquals(1, context().getSteps().size());
	}

	@Test
	public void no2040StepIsShownForAnExemptElement() {
		definition.getThresholdList().add(threshold(PpwrRecycledContentTable.CATEGORY_CONTACT_RATE_2040, PET_CODE, 50d));
		product.setRegulatoryUsagesRef(List.of(medicalDevice));
		packagedIn(element(bottle, BOTTLE_LABEL, 0d));

		ppwrRecycledContent.formulateScore(product);

		assertEquals(1, context().getSteps().size());
	}

	@Test
	public void aProductDescribedOnlyByItsMaterialListRaisesAWarningAndPublishesNoScore() {
		when(collector.elementsOf(product)).thenReturn(List.of());
		when(collector.materialElementsOf(product)).thenReturn(List.of(element(productRef, null, 30d)));

		ppwrRecycledContent.formulateScore(product);

		verify(scoreResultWriter, never()).write(any(), any());
		RequirementListDataItem requirement = onlyRequirement();
		assertEquals(RequirementType.Tolerated, requirement.getReqType());
		assertEquals(RequirementDataType.Packaging, requirement.getReqDataType());
		assertEquals(PpwrRecycledContent.MESSAGE_MATERIAL_LIST_ONLY, requirement.getReqMessage());
		assertEquals(List.of(productRef), requirement.getSources());
	}

	@Test
	public void aComponentElementIsNamedByPackagingNameAndElementLabel() {
		when(nodeService.getProperty(bottle, ContentModel.PROP_NAME)).thenReturn(POT_NAME);
		packagedIn(element(bottle, CAP_LABEL, 10d));

		ppwrRecycledContent.formulateScore(product);

		assertEquals(POT_NAME + " / " + CAP_LABEL + " - " + PET_NAME, context().getSteps().get(0).getLabel());
		assertEquals(POT_NAME + " / " + CAP_LABEL, capturedMessageArgs.get(0)[0]);
	}

	@Test
	public void aPackagingSheetElementIsNamedByPackagingNameAlone() {
		when(nodeService.getProperty(bottle, ContentModel.PROP_NAME)).thenReturn(BOTTLE_NAME);
		packagedIn(element(bottle, BOTTLE_NAME, 10d));

		ppwrRecycledContent.formulateScore(product);

		assertEquals(BOTTLE_NAME + " - " + PET_NAME, context().getSteps().get(0).getLabel());
		assertEquals(BOTTLE_NAME, capturedMessageArgs.get(0)[0]);
	}

	private void packagedIn(PackagingElement... elements) {
		when(collector.elementsOf(product)).thenReturn(List.of(elements));
	}

	private PackagingElement element(NodeRef source, String label, Double recycled) {
		return new PackagingElement(source, PackagingLevel.Primary, null, pet, 10d, 10d, 1d, recycled, true, label);
	}

	private RequirementListDataItem onlyRequirement() {
		assertEquals(1, product.getReqCtrlList().size());
		return product.getReqCtrlList().get(0);
	}

	private ScoreContext context() {
		ArgumentCaptor<ScoreContext> captor = ArgumentCaptor.forClass(ScoreContext.class);
		verify(scoreResultWriter).write(eq(product), captor.capture());
		return captor.getValue();
	}

	private ScoreThresholdListDataItem threshold(String category, String code, Double points) {
		ScoreThresholdListDataItem threshold = new ScoreThresholdListDataItem();
		threshold.setCategory(category);
		threshold.setNutCode(code);
		threshold.setPoints(points);
		return threshold;
	}
}
