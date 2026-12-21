/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.NamespaceService;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.model.PLMModel;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.PackagingMaterialData;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.productList.LabelClaimListDataItem;
import fr.becpg.repo.product.data.productList.PackagingComponentListDataItem;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntityDefReader;
import fr.becpg.repo.repository.model.BeCPGDataObject;
import fr.becpg.repo.survey.SurveyService;
import fr.becpg.repo.survey.data.SurveyListDataItem;
import fr.becpg.repo.survey.data.SurveyQuestion;
import fr.becpg.repo.survey.data.SurveyQuestionCache;

/**
 * Unit tests for {@link SurveyListFormulationHandler}, verifying automatic question generation
 * filtered by packaging components ({@code survey:fsLinkedPackagingComponents}).
 *
 * @author matthieu
 */
public class SurveyListFormulationHandlerTest {

	private static final NodeRef Q_BOTTLE = new NodeRef("workspace://SpacesStore/q-bottle");

	private static final NodeRef Q_CAP = new NodeRef("workspace://SpacesStore/q-cap");

	private static final NodeRef Q_GENERIC = new NodeRef("workspace://SpacesStore/q-generic");

	private static final NodeRef PACK_NODE = new NodeRef("workspace://SpacesStore/pack-1");

	private SurveyQuestionCache questionCache;

	private RepositoryEntityDefReader<ProductData> defReader;

	private PackagingElementCollector collector;

	private SurveyListFormulationHandler handler;

	@SuppressWarnings("unchecked")
	@Before
	public void setUp() {
		NamespaceService namespaceService = mock(NamespaceService.class);
		AlfrescoRepository<BeCPGDataObject> repository = mock(AlfrescoRepository.class);
		SurveyService surveyService = mock(SurveyService.class);
		questionCache = mock(SurveyQuestionCache.class);
		defReader = mock(RepositoryEntityDefReader.class);
		collector = mock(PackagingElementCollector.class);

		when(surveyService.getSurveyQuestionCache()).thenReturn(questionCache);
		when(defReader.getType(PackagingMaterialData.class)).thenReturn(PLMModel.TYPE_PACKAGINGMATERIAL);
		when(defReader.getType(FinishedProductData.class)).thenReturn(PLMModel.TYPE_FINISHEDPRODUCT);

		handler = new SurveyListFormulationHandler(namespaceService, repository, surveyService, defReader);
		handler.setPackagingElementCollector(collector);
	}

	@Test
	public void generatesQuestionsMatchingPackagingComponentsOnPackagingSheet() {
		when(questionCache.getGeneratedSurveyQuestions()).thenReturn(List.of(
				question(Q_BOTTLE, List.of("Bottle")),
				question(Q_CAP, List.of("Cap")),
				question(Q_GENERIC, null)));

		PackagingMaterialData packaging = new PackagingMaterialData();
		packaging.setSurveyList(new ArrayList<>());
		PackagingComponentListDataItem bottle = PackagingComponentListDataItem.build().withComponent("Bottle");
		PackagingComponentListDataItem omittedCap = PackagingComponentListDataItem.build().withComponent("Cap");
		omittedCap.setDeclType(DeclarationType.Omit);
		packaging.setPackagingComponentList(List.of(bottle, omittedCap));
		when(collector.elementsOf(packaging)).thenReturn(List.of());

		handler.process(packaging);

		List<NodeRef> generated = packaging.getSurveyList().stream().map(SurveyListDataItem::getQuestion).toList();
		assertEquals(2, generated.size());
		assertTrue(generated.contains(Q_BOTTLE));
		assertTrue(generated.contains(Q_GENERIC));
	}

	@Test
	public void generatesQuestionsMatchingPackagingComponentsOnFinishedProductViaCollector() {
		when(questionCache.getGeneratedSurveyQuestions()).thenReturn(List.of(
				question(Q_BOTTLE, List.of("Bottle")),
				question(Q_CAP, List.of("Cap"))));

		FinishedProductData product = new FinishedProductData();
		product.setSurveyList(new ArrayList<>());
		when(collector.elementsOf(product)).thenReturn(List.of(
				new PackagingElement(PACK_NODE, PackagingLevel.Primary, null, null, 10d, 10d, 1d, null, true, "Cap")));

		handler.process(product);

		List<NodeRef> generated = product.getSurveyList().stream().map(SurveyListDataItem::getQuestion).toList();
		assertEquals(List.of(Q_CAP), generated);
	}

	@Test
	public void generatesQuestionsLinkedToClaimsTheProductCarries() {
		NodeRef eudrClaim = new NodeRef("workspace://SpacesStore/claim-eudr");
		NodeRef rsoClaim = new NodeRef("workspace://SpacesStore/claim-rspo");
		NodeRef eudrQuestion = new NodeRef("workspace://SpacesStore/q-eudr");
		NodeRef rspoQuestion = new NodeRef("workspace://SpacesStore/q-rspo");
		when(questionCache.getGeneratedSurveyQuestions()).thenReturn(List.of(
				claimQuestion(eudrQuestion, eudrClaim),
				claimQuestion(rspoQuestion, rsoClaim)));

		FinishedProductData product = new FinishedProductData();
		product.setSurveyList(new ArrayList<>());
		product.setLabelClaimList(new ArrayList<>(List.of(claimLine(eudrClaim, null), claimLine(rsoClaim, LabelClaimListDataItem.VALUE_NA))));
		when(collector.elementsOf(product)).thenReturn(List.of());

		handler.process(product);

		List<NodeRef> generated = product.getSurveyList().stream().map(SurveyListDataItem::getQuestion).toList();
		assertEquals(List.of(eudrQuestion), generated);
	}

	@Test
	public void requiresTheFamilyAndThePackagingComponentOfAQuestionTogether() {
		NodeRef crystalBox = new NodeRef("workspace://SpacesStore/family-crystal-box");
		NodeRef otherFamily = new NodeRef("workspace://SpacesStore/family-other");
		SurveyQuestion capInCrystalBox = question(Q_CAP, List.of("Cap"));
		capInCrystalBox.setFsLinkedHierarchy(List.of(crystalBox));
		when(questionCache.getGeneratedSurveyQuestions()).thenReturn(List.of(capInCrystalBox));

		FinishedProductData product = productWithCap(otherFamily);
		handler.process(product);
		assertTrue(product.getSurveyList().isEmpty());

		FinishedProductData crystalProduct = productWithCap(crystalBox);
		handler.process(crystalProduct);
		assertEquals(List.of(Q_CAP), crystalProduct.getSurveyList().stream().map(SurveyListDataItem::getQuestion).toList());
	}

	@Test
	public void removesUnansweredGeneratedQuestionsThatNoLongerMatch() {
		NodeRef crystalBox = new NodeRef("workspace://SpacesStore/family-crystal-box");
		SurveyQuestion capInCrystalBox = question(Q_CAP, List.of("Cap"));
		capInCrystalBox.setFsLinkedHierarchy(List.of(crystalBox));
		SurveyQuestion bottle = question(Q_BOTTLE, List.of("Bottle"));
		when(questionCache.getGeneratedSurveyQuestions()).thenReturn(List.of(capInCrystalBox, bottle));

		FinishedProductData product = productWithCap(new NodeRef("workspace://SpacesStore/family-other"));
		SurveyListDataItem answeredBottle = new SurveyListDataItem(Q_BOTTLE, true);
		answeredBottle.setComment("Glass");
		SurveyListDataItem manualCap = new SurveyListDataItem(Q_CAP, false);
		product.getSurveyList().add(new SurveyListDataItem(Q_CAP, true));
		product.getSurveyList().add(answeredBottle);
		product.getSurveyList().add(manualCap);

		handler.process(product);

		assertEquals(List.of(answeredBottle, manualCap), product.getSurveyList());
	}

	private FinishedProductData productWithCap(NodeRef family) {
		FinishedProductData product = new FinishedProductData();
		product.setHierarchy1(family);
		product.setSurveyList(new ArrayList<>());
		when(collector.elementsOf(product)).thenReturn(List.of(
				new PackagingElement(PACK_NODE, PackagingLevel.Primary, null, null, 10d, 10d, 1d, null, true, "Cap")));
		return product;
	}

	private SurveyQuestion claimQuestion(NodeRef nodeRef, NodeRef claim) {
		SurveyQuestion question = question(nodeRef, null);
		question.setFsLinkedCharactRefs(List.of(claim));
		return question;
	}

	private LabelClaimListDataItem claimLine(NodeRef claim, String value) {
		LabelClaimListDataItem line = new LabelClaimListDataItem();
		line.setLabelClaim(claim);
		line.setLabelClaimValue(value);
		return line;
	}

	private SurveyQuestion question(NodeRef nodeRef, List<String> components) {
		SurveyQuestion question = new SurveyQuestion();
		question.setNodeRef(nodeRef);
		question.setFsSurveyListName("surveyList");
		question.setFsLinkedPackagingComponents(components);
		return question;
	}
}
