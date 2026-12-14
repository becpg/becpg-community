/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.spel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import fr.becpg.model.PLMModel;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.formulation.spel.ScoreSpelFunctions.ScoreSpelFunctionsWrapper;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;
import fr.becpg.repo.score.ScoreContext;
import fr.becpg.repo.score.ScorePart;
import fr.becpg.repo.score.data.RegulatoryScoreListDataItem;

/**
 * Unit tests of the parts and steps that {@code @score} reads in the breakdown of a score, on a
 * loaded product and on an entity known only by its node, as in a search export.
 *
 * @author matthieu
 */
public class ScoreSpelFunctionsTest {

	private static final String REP = "REPCITEO";

	private static final NodeRef PRODUCT = new NodeRef("workspace://SpacesStore/product");

	@SuppressWarnings("unchecked")
	private final AlfrescoRepository<RepositoryEntity> repository = mock(AlfrescoRepository.class);

	private final ScoreSpelFunctions functions = new ScoreSpelFunctions(repository);

	@Test
	public void aPartOfTheBreakdownIsReadByItsCode() {
		ScoreSpelFunctionsWrapper score = wrapperOf(productWith(citeoScore()));

		assertEquals(Double.valueOf(8d), score.part(REP, "REP_UNITS"));
		assertTrue(score.hasPart(REP, "REP_DISCOUNT"));
		assertNull(score.part(REP, "REP_BONUS"));
		assertFalse(score.hasPart(REP, "REP_BONUS"));
	}

	@Test
	public void aStepOfTheBreakdownIsReadByItsCode() {
		ScoreSpelFunctionsWrapper score = wrapperOf(productWith(citeoScore()));

		assertEquals(Double.valueOf(25d), score.step(REP, "REP_MALUS_m10"));
		assertNull(score.step(REP, "REP_MALUS_m50"));
	}

	@Test
	public void anUnpublishedScoreHasNoPart() {
		ScoreSpelFunctionsWrapper score = wrapperOf(productWith(citeoScore()));

		assertNull(score.part("PPWR", "REP_UNITS"));
		assertFalse(score.hasPart("PPWR", "REP_UNITS"));
	}

	@Test
	public void anEntityKnownByItsNodeHasItsScoresReadFromItsDatalist() {
		RegulatoryScoreListDataItem bare = new RegulatoryScoreListDataItem();
		bare.setNodeRef(PRODUCT);
		when(repository.loadDataList(PRODUCT, PLMModel.TYPE_ENTITY_SCORE_LIST.getLocalName(), PLMModel.TYPE_ENTITY_SCORE_LIST))
				.thenReturn(new ArrayList<>(List.of(citeoScore())));

		assertEquals(Double.valueOf(8d), wrapperOf(bare).part(REP, "REP_UNITS"));
	}

	@Test
	public void theScoresOfAnEntityKnownByItsNodeAreReadOncePerTransaction() {
		RegulatoryScoreListDataItem bare = new RegulatoryScoreListDataItem();
		bare.setNodeRef(PRODUCT);
		when(repository.loadDataList(PRODUCT, PLMModel.TYPE_ENTITY_SCORE_LIST.getLocalName(), PLMModel.TYPE_ENTITY_SCORE_LIST))
				.thenReturn(new ArrayList<>(List.of(citeoScore())));
		TransactionSynchronizationManager.initSynchronization();
		try {
			wrapperOf(bare).has(REP);
			wrapperOf(bare).part(REP, "REP_UNITS");
		} finally {
			// Alfresco keeps the resources of the cache in its own thread local until the transaction completes:
			// complete it, or they leak into the next tests of the same JVM
			for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
				synchronization.afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
			}
			TransactionSynchronizationManager.clearSynchronization();
		}

		verify(repository, times(1)).loadDataList(PRODUCT, PLMModel.TYPE_ENTITY_SCORE_LIST.getLocalName(), PLMModel.TYPE_ENTITY_SCORE_LIST);
	}

	private ScoreSpelFunctionsWrapper wrapperOf(RepositoryEntity entity) {
		return (ScoreSpelFunctionsWrapper) functions.create(entity);
	}

	private FinishedProductData productWith(RegulatoryScoreListDataItem score) {
		FinishedProductData product = new FinishedProductData();
		product.setNodeRef(PRODUCT);
		product.setRegulatoryScoreList(new ArrayList<>(List.of(score)));
		return product;
	}

	private RegulatoryScoreListDataItem citeoScore() {
		ScoreContext context = new ScoreContext();
		context.setCode(REP);
		context.setValue(0.0295d);
		context.getParts().add(new ScorePart("REP_UNITS").withValue(8d, null));
		context.getParts().add(new ScorePart("REP_DISCOUNT").withContribution(-0.000582d));
		context.getSteps().add(new ScorePart("REP_MALUS_m10").withValue(25d, "%"));
		RegulatoryScoreListDataItem score = new RegulatoryScoreListDataItem();
		score.setDetails(context.toJSON().toString());
		return score;
	}
}
