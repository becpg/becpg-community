/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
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
import fr.becpg.model.PLMModel;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.PackagingMaterialData;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.productList.LabelClaimListDataItem;
import fr.becpg.repo.product.formulation.PackagingElement;
import fr.becpg.repo.product.formulation.PackagingElementCollector;
import fr.becpg.repo.regulatory.RequirementDataType;
import fr.becpg.repo.regulatory.RequirementListDataItem;
import fr.becpg.repo.regulatory.RequirementType;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.score.ScoreContext;
import fr.becpg.repo.score.ScoreDefinitionService;
import fr.becpg.repo.score.ScorePart;
import fr.becpg.repo.score.ScoreResultWriter;
import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Unit tests of {@link PpwrSubstances}: what the plugin reads from the product packagings,
 * publishes in the score breakdown and raises as requirements.
 *
 * @author matthieu
 */
public class PpwrSubstancesTest {

	private static final String LISTED_VERSION = "2026";

	private static final String HEAVY_METALS_CODE = "PPWR_HEAVY_METALS";

	private static final String PFAS_FREE_CODE = "PPWR_PFAS_FREE";

	private static final String BPA_FREE_CODE = "BPA_FREE";

	private static final String HEAVY_METALS_NAME = "Heavy metals at most 100 mg/kg";

	private static final String PFAS_FREE_NAME = "No intentionally added PFAS";

	private static final String BPA_FREE_THRESHOLD_LABEL = "Bisphenol A free (Regulation (EU) 2024/3190)";

	private static final String JAR_NAME = "PET jar";

	private static final String CARTON_NAME = "Cardboard carton";

	private static final String DECLARED_PART = PpwrSubstances.PART_PREFIX + "DECLARED";

	private static final String REFUSED_PART = PpwrSubstances.PART_PREFIX + "REFUSED";

	private static final String NOT_STATED_PART = PpwrSubstances.PART_PREFIX + "NOT_STATED";

	private final NodeRef productRef = new NodeRef("workspace://SpacesStore/product");

	private final NodeRef jarRef = new NodeRef("workspace://SpacesStore/jar");

	private final NodeRef cartonRef = new NodeRef("workspace://SpacesStore/carton");

	private final NodeRef heavyMetalsRef = new NodeRef("workspace://SpacesStore/claim-heavy-metals");

	private final NodeRef pfasFreeRef = new NodeRef("workspace://SpacesStore/claim-pfas");

	private final NodeRef bpaFreeRef = new NodeRef("workspace://SpacesStore/claim-bpa");

	private NodeService nodeService;

	private AlfrescoRepository<ProductData> alfrescoRepository;

	private ScoreDefinitionService scoreDefinitionService;

	private ScoreResultWriter scoreResultWriter;

	private PackagingElementCollector collector;

	private PpwrSubstances ppwrSubstances;

	private FinishedProductData product;

	@SuppressWarnings("unchecked")
	@Before
	public void setUp() {
		nodeService = mock(NodeService.class);
		alfrescoRepository = mock(AlfrescoRepository.class);
		scoreResultWriter = mock(ScoreResultWriter.class);
		when(scoreResultWriter.listedVersions(any(), eq(PpwrSubstances.SCORE_CODE))).thenReturn(List.of(LISTED_VERSION));
		collector = mock(PackagingElementCollector.class);

		when(nodeService.getProperty(heavyMetalsRef, PLMModel.PROP_LABEL_CLAIM_CODE)).thenReturn(HEAVY_METALS_CODE);
		when(nodeService.getProperty(heavyMetalsRef, BeCPGModel.PROP_CHARACT_NAME)).thenReturn(HEAVY_METALS_NAME);
		when(nodeService.getProperty(pfasFreeRef, PLMModel.PROP_LABEL_CLAIM_CODE)).thenReturn(PFAS_FREE_CODE);
		when(nodeService.getProperty(pfasFreeRef, BeCPGModel.PROP_CHARACT_NAME)).thenReturn(PFAS_FREE_NAME);
		when(nodeService.getProperty(bpaFreeRef, PLMModel.PROP_LABEL_CLAIM_CODE)).thenReturn(BPA_FREE_CODE);

		ScoreDefinitionItem definition = new ScoreDefinitionItem();
		definition.setVersion("2026");
		definition.setScale("Grade");
		definition.setThresholdList(List.of(
				threshold(PpwrSubstanceTable.CATEGORY_ALL_PACKAGINGS, HEAVY_METALS_CODE, HEAVY_METALS_NAME),
				threshold(PpwrSubstanceTable.CATEGORY_CONTACT_ONLY, PFAS_FREE_CODE, PFAS_FREE_NAME),
				threshold(PpwrSubstanceTable.CATEGORY_CONTACT_ONLY, BPA_FREE_CODE, BPA_FREE_THRESHOLD_LABEL)));
		scoreDefinitionService = mock(ScoreDefinitionService.class);
		when(scoreDefinitionService.findByCode(PpwrSubstances.SCORE_CODE, null)).thenReturn(Optional.of(definition));

		ppwrSubstances = new PpwrSubstances(scoreDefinitionService, scoreResultWriter, nodeService, alfrescoRepository, collector) {

			@Override
			protected MLText message(String key, Object... arguments) {
				return new MLText(key + "|" + String.join("|", Arrays.stream(arguments).map(String::valueOf).toList()));
			}

			@Override
			protected NodeRef findClaim(String claimCode) {
				return null;
			}
		};

		product = new FinishedProductData();
		product.setNodeRef(productRef);
		product.setReqCtrlList(new ArrayList<>());
	}

	@Test
	public void anUnlistedScoreRaisesNoRequirement() {
		when(scoreResultWriter.listedVersions(any(), eq(PpwrSubstances.SCORE_CODE))).thenReturn(List.of());

		ppwrSubstances.formulateScore(product);

		verify(collector, never()).elementsOf(any());
		verify(scoreResultWriter, never()).write(any(), any());
		assertTrue(product.getReqCtrlList().isEmpty());
	}

	@Test
	public void acceptsProductDataAndExposesScoreCode() {
		assertTrue(ppwrSubstances.accept(product));
		assertEquals(PpwrSubstances.SCORE_CODE, ppwrSubstances.getCode());
		assertEquals(Optional.empty(), ppwrSubstances.getScoreContext(product));
	}

	@Test
	public void declaredClaimsYieldOkScoreAndNoRequirement() {
		registerPackaging(jarRef, JAR_NAME,
				claim(heavyMetalsRef, LabelClaimListDataItem.VALUE_TRUE),
				claim(pfasFreeRef, LabelClaimListDataItem.VALUE_CERTIFIED),
				claim(bpaFreeRef, LabelClaimListDataItem.VALUE_TRUE));
		packagedIn(element(jarRef, PackagingLevel.Primary, true));

		ppwrSubstances.formulateScore(product);

		ScoreContext context = context();
		assertEquals(Double.valueOf(0d), context.getValue());
		assertEquals(PpwrSubstances.CLASS_COMPLIANT, context.getScoreClass());
		assertEquals(1, context.getParts().size());
		assertEquals(DECLARED_PART, context.getParts().get(0).getCode());
		assertEquals(Double.valueOf(3d), context.getParts().get(0).getValue());
		assertEquals(PpwrSubstances.CLASS_COMPLIANT, context.getParts().get(0).getScoreClass());
		assertEquals(3, context.getSteps().size());
		assertTrue(product.getReqCtrlList().isEmpty());
	}

	@Test
	public void refusedClaimYieldsKoScoreAndForbiddenRequirement() {
		registerPackaging(jarRef, JAR_NAME,
				claim(heavyMetalsRef, LabelClaimListDataItem.VALUE_TRUE),
				claim(pfasFreeRef, LabelClaimListDataItem.VALUE_FALSE),
				claim(bpaFreeRef, LabelClaimListDataItem.VALUE_TRUE));
		packagedIn(element(jarRef, PackagingLevel.Primary, true));

		ppwrSubstances.formulateScore(product);

		ScoreContext context = context();
		assertEquals(Double.valueOf(1d), context.getValue());
		assertEquals(PpwrSubstances.CLASS_FAILING, context.getScoreClass());

		RequirementListDataItem requirement = onlyRequirement();
		assertEquals(RequirementType.Forbidden, requirement.getReqType());
		assertEquals(RequirementDataType.Packaging, requirement.getReqDataType());
		assertEquals(List.of(jarRef), requirement.getSources());
		assertEquals(PpwrSubstances.MESSAGE_NOT_DECLARED + "|" + JAR_NAME + "|" + PFAS_FREE_NAME,
				requirement.getReqMlMessage().getDefaultValue());
	}

	@Test
	public void missingClaimRaisesToleratedRequirementWhileScoreStaysOk() {
		registerPackaging(jarRef, JAR_NAME,
				claim(heavyMetalsRef, LabelClaimListDataItem.VALUE_TRUE),
				claim(pfasFreeRef, LabelClaimListDataItem.VALUE_NA));
		packagedIn(element(jarRef, PackagingLevel.Primary, true));

		ppwrSubstances.formulateScore(product);

		ScoreContext context = context();
		assertEquals(Double.valueOf(0d), context.getValue());
		assertEquals(PpwrSubstances.CLASS_COMPLIANT, context.getScoreClass());

		assertEquals(2, product.getReqCtrlList().size());
		RequirementListDataItem pfasReq = product.getReqCtrlList().get(0);
		assertEquals(RequirementType.Tolerated, pfasReq.getReqType());
		assertEquals(RequirementDataType.Packaging, pfasReq.getReqDataType());
		assertEquals(List.of(jarRef), pfasReq.getSources());
		assertEquals(PpwrSubstances.MESSAGE_NOT_STATED + "|" + JAR_NAME + "|" + PFAS_FREE_NAME,
				pfasReq.getReqMlMessage().getDefaultValue());

		RequirementListDataItem bpaReq = product.getReqCtrlList().get(1);
		assertEquals(RequirementType.Tolerated, bpaReq.getReqType());
		assertEquals(PpwrSubstances.MESSAGE_NOT_STATED + "|" + JAR_NAME + "|" + BPA_FREE_THRESHOLD_LABEL,
				bpaReq.getReqMlMessage().getDefaultValue());
	}

	@Test
	public void nonContactPackagingChecksOnlyAllPackagingsClaims() {
		registerPackaging(cartonRef, CARTON_NAME,
				claim(heavyMetalsRef, LabelClaimListDataItem.VALUE_TRUE),
				claim(pfasFreeRef, LabelClaimListDataItem.VALUE_FALSE));
		packagedIn(element(cartonRef, PackagingLevel.Secondary, false));

		ppwrSubstances.formulateScore(product);

		ScoreContext context = context();
		assertEquals(PpwrSubstances.CLASS_COMPLIANT, context.getScoreClass());
		assertEquals(1, context.getSteps().size());
		ScorePart step = context.getSteps().get(0);
		assertEquals(DECLARED_PART, step.getCode());
		assertEquals(CARTON_NAME + " - " + HEAVY_METALS_NAME, step.getLabel());
		assertEquals(HEAVY_METALS_CODE, step.getCriterion());
		assertTrue(product.getReqCtrlList().isEmpty());
	}

	@Test
	public void multiElementPackagingIsCheckedOnceAndTreatedAsContactIfAnyElementTouchesProduct() {
		registerPackaging(jarRef, JAR_NAME,
				claim(heavyMetalsRef, LabelClaimListDataItem.VALUE_TRUE),
				claim(pfasFreeRef, LabelClaimListDataItem.VALUE_FALSE),
				claim(bpaFreeRef, LabelClaimListDataItem.VALUE_EMPTY));
		packagedIn(element(jarRef, PackagingLevel.Primary, false), element(jarRef, PackagingLevel.Primary, true));

		ppwrSubstances.formulateScore(product);

		ScoreContext context = context();
		assertEquals(3, context.getSteps().size());
		assertEquals(PpwrSubstances.CLASS_FAILING, context.getScoreClass());
		assertEquals(REFUSED_PART, context.getSteps().get(1).getCode());
		assertEquals(PpwrSubstances.CLASS_FAILING, context.getSteps().get(1).getScoreClass());
		assertEquals(NOT_STATED_PART, context.getSteps().get(2).getCode());
		assertNull(context.getSteps().get(2).getScoreClass());
	}

	@Test
	public void fallsBackToNodeNameAndClaimCodeWhenLabelsAreAbsent() {
		ScoreDefinitionItem bareDefinition = new ScoreDefinitionItem();
		bareDefinition.setThresholdList(List.of(threshold(PpwrSubstanceTable.CATEGORY_ALL_PACKAGINGS, HEAVY_METALS_CODE, null)));
		when(scoreDefinitionService.findByCode(PpwrSubstances.SCORE_CODE, null)).thenReturn(Optional.of(bareDefinition));

		PackagingMaterialData unnamed = new PackagingMaterialData();
		unnamed.setNodeRef(cartonRef);
		when(alfrescoRepository.findOne(cartonRef)).thenReturn(unnamed);
		when(nodeService.getProperty(cartonRef, ContentModel.PROP_NAME)).thenReturn(CARTON_NAME);
		packagedIn(element(cartonRef, PackagingLevel.Secondary, false));

		ppwrSubstances.formulateScore(product);

		ScorePart step = context().getSteps().get(0);
		assertEquals(CARTON_NAME + " - " + HEAVY_METALS_CODE, step.getLabel());
	}

	@Test
	public void duplicateClaimLinesOnPackagingPreferRefusedOverDeclared() {
		registerPackaging(cartonRef, CARTON_NAME,
				claim(heavyMetalsRef, LabelClaimListDataItem.VALUE_TRUE),
				claim(heavyMetalsRef, LabelClaimListDataItem.VALUE_FALSE));
		packagedIn(element(cartonRef, PackagingLevel.Secondary, false));

		ppwrSubstances.formulateScore(product);

		assertEquals(PpwrSubstances.CLASS_FAILING, context().getScoreClass());
		assertEquals(RequirementType.Forbidden, onlyRequirement().getReqType());
	}

	@Test
	public void nothingIsPublishedWithoutPackagingElements() {
		when(collector.elementsOf(product)).thenReturn(List.of());

		ppwrSubstances.formulateScore(product);

		verify(scoreResultWriter, never()).write(any(), any());
		assertTrue(product.getReqCtrlList().isEmpty());
	}

	@Test
	public void nothingIsPublishedWithoutScoreDefinition() {
		when(scoreDefinitionService.findByCode(PpwrSubstances.SCORE_CODE, null)).thenReturn(Optional.empty());
		packagedIn(element(jarRef, PackagingLevel.Primary, true));

		ppwrSubstances.formulateScore(product);

		verify(scoreResultWriter, never()).write(any(), any());
		assertTrue(product.getReqCtrlList().isEmpty());
	}

	@Test
	public void nothingIsPublishedWithEmptyThresholds() {
		ScoreDefinitionItem emptyDefinition = new ScoreDefinitionItem();
		emptyDefinition.setThresholdList(List.of());
		when(scoreDefinitionService.findByCode(PpwrSubstances.SCORE_CODE, null)).thenReturn(Optional.of(emptyDefinition));
		packagedIn(element(jarRef, PackagingLevel.Primary, true));

		ppwrSubstances.formulateScore(product);

		verify(scoreResultWriter, never()).write(any(), any());
		assertTrue(product.getReqCtrlList().isEmpty());
	}

	@Test
	public void nothingIsPublishedWhenNoClaimAppliesToPackagings() {
		ScoreDefinitionItem contactOnlyDefinition = new ScoreDefinitionItem();
		contactOnlyDefinition.setThresholdList(List.of(threshold(PpwrSubstanceTable.CATEGORY_CONTACT_ONLY, PFAS_FREE_CODE, PFAS_FREE_NAME)));
		when(scoreDefinitionService.findByCode(PpwrSubstances.SCORE_CODE, null)).thenReturn(Optional.of(contactOnlyDefinition));
		registerPackaging(cartonRef, CARTON_NAME);
		packagedIn(element(cartonRef, PackagingLevel.Secondary, false));

		ppwrSubstances.formulateScore(product);

		verify(scoreResultWriter, never()).write(any(), any());
		assertTrue(product.getReqCtrlList().isEmpty());
	}

	private void registerPackaging(NodeRef nodeRef, String name, LabelClaimListDataItem... claims) {
		PackagingMaterialData packaging = new PackagingMaterialData();
		packaging.setNodeRef(nodeRef);
		packaging.setName(name);
		packaging.setLabelClaimList(new ArrayList<>(List.of(claims)));
		when(alfrescoRepository.findOne(nodeRef)).thenReturn(packaging);
	}

	private LabelClaimListDataItem claim(NodeRef claimRef, String value) {
		return LabelClaimListDataItem.build().withLabelClaim(claimRef).withLabelClaimValue(value);
	}

	private void packagedIn(PackagingElement... elements) {
		when(collector.elementsOf(product)).thenReturn(List.of(elements));
	}

	private PackagingElement element(NodeRef source, PackagingLevel level, boolean foodContact) {
		return new PackagingElement(source, level, null, null, 10d, 10d, 1d, null, foodContact, null);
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

	private ScoreThresholdListDataItem threshold(String category, String code, String result) {
		ScoreThresholdListDataItem threshold = new ScoreThresholdListDataItem();
		threshold.setCategory(category);
		threshold.setNutCode(code);
		threshold.setResult(result);
		return threshold;
	}
}
