/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.spel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.alfresco.repo.transaction.AlfrescoTransactionSupport;
import org.alfresco.repo.transaction.AlfrescoTransactionSupport.TxnReadState;
import org.alfresco.repo.transaction.TransactionalResourceHelper;
import org.alfresco.service.cmr.repository.NodeRef;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import fr.becpg.model.PLMModel;
import fr.becpg.repo.formulation.spel.CustomSpelFunctions;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;
import fr.becpg.repo.score.ScoreContext;
import fr.becpg.repo.score.ScorePart;
import fr.becpg.repo.score.ScoredEntity;
import fr.becpg.repo.score.data.RegulatoryScoreListDataItem;

/**
 * <p>Custom SPEL helper accessible as {@code @score}.</p>
 *
 * <p>Reads the scores published on the entity, so a formula, a labelling rule or a report can
 * use a score without knowing how it was computed. A score is addressed by its code, the one
 * carried by {@code bcpg:scoreDefCode}.</p>
 *
 * <p>Usage examples:</p>
 * <pre>
 *   {@literal @}score.value("PLANETSCORE_CLIMAT")     // the value, null when not published
 *   {@literal @}score.grade("NUTRISCORE")             // the class, for instance "E"
 *   {@literal @}score.has("PLANETSCORE")              // whether the score was published
 *   {@literal @}score.codes()                         // every code published on the entity
 *   {@literal @}score.part("REPCITEO", "REP_UNITS")   // the value of a part of the breakdown
 *   {@literal @}score.hasPart("REPCITEO", "REP_DISCOUNT")
 *   {@literal @}score.step("REPCITEO", "REP_MALUS_m10") // the value of a step of the breakdown
 * </pre>
 *
 * <p>An entity known only by its node, as in a search export, has its scores read from its
 * datalist.</p>
 *
 * @author matthieu
 */
@Service
public class ScoreSpelFunctions implements CustomSpelFunctions {

	/** Transaction resource holding the scores already read for an entity known by its node */
	private static final String SCORE_CACHE_KEY = ScoreSpelFunctions.class.getName() + ".scores";

	private final AlfrescoRepository<RepositoryEntity> alfrescoRepository;

	/**
	 * <p>Constructor for ScoreSpelFunctions.</p>
	 *
	 * @param alfrescoRepository the repository reading the scores of an entity known only by its node
	 */
	public ScoreSpelFunctions(@Lazy AlfrescoRepository<RepositoryEntity> alfrescoRepository) {
		this.alfrescoRepository = alfrescoRepository;
	}

	/** {@inheritDoc} */
	@Override
	public boolean match(String beanName) {
		return "score".equals(beanName);
	}

	/** {@inheritDoc} */
	@Override
	public Object create(RepositoryEntity repositoryEntity) {
		return new ScoreSpelFunctionsWrapper(repositoryEntity);
	}

	/**
	 * Wrapper actually exposed to SPEL as {@code @score}.
	 */
	public class ScoreSpelFunctionsWrapper {

		private final RepositoryEntity entity;

		/**
		 * <p>Constructor for ScoreSpelFunctionsWrapper.</p>
		 *
		 * @param entity a {@link fr.becpg.repo.repository.RepositoryEntity} object
		 */
		public ScoreSpelFunctionsWrapper(RepositoryEntity entity) {
			this.entity = entity;
		}

		/**
		 * <p>Value of a score published on the entity.</p>
		 *
		 * @param code the score code
		 * @return a {@link java.lang.Double} object, null when the score is not published
		 */
		public Double value(String code) {
			RegulatoryScoreListDataItem score = find(code);
			return score != null ? score.getValue() : null;
		}

		/**
		 * <p>Class of a score published on the entity.</p>
		 *
		 * @param code the score code
		 * @return a {@link java.lang.String} object, null when the score is not published
		 */
		public String grade(String code) {
			RegulatoryScoreListDataItem score = find(code);
			return score != null ? score.getScoreClass() : null;
		}

		/**
		 * <p>Breakdown of a score, in the normalized detail format.</p>
		 *
		 * @param code the score code
		 * @return a {@link java.lang.String} object, null when the score is not published
		 */
		public String details(String code) {
			RegulatoryScoreListDataItem score = find(code);
			return score != null ? score.getDetails() : null;
		}

		/**
		 * <p>Value of a part of the breakdown of a score.</p>
		 *
		 * @param code the score code
		 * @param partCode the code of the part
		 * @return a {@link java.lang.Double} object, null when the score or the part is not published
		 */
		public Double part(String code, String partCode) {
			ScorePart part = find(breakdownParts(code, false), partCode);
			return part != null ? part.getValue() : null;
		}

		/**
		 * <p>Whether the breakdown of a score holds a part.</p>
		 *
		 * @param code the score code
		 * @param partCode the code of the part
		 * @return a boolean
		 */
		public boolean hasPart(String code, String partCode) {
			return find(breakdownParts(code, false), partCode) != null;
		}

		/**
		 * <p>Value of a step of the breakdown of a score.</p>
		 *
		 * @param code the score code
		 * @param stepCode the code of the step
		 * @return a {@link java.lang.Double} object, null when the score or the step is not published
		 */
		public Double step(String code, String stepCode) {
			ScorePart step = find(breakdownParts(code, true), stepCode);
			return step != null ? step.getValue() : null;
		}

		private List<ScorePart> breakdownParts(String code, boolean steps) {
			String details = details(code);
			if ((details == null) || details.isBlank()) {
				return Collections.emptyList();
			}
			ScoreContext context = ScoreContext.parse(details);
			return steps ? context.getSteps() : context.getParts();
		}

		private ScorePart find(List<ScorePart> parts, String partCode) {
			for (ScorePart part : parts) {
				if (Objects.equals(part.getCode(), partCode)) {
					return part;
				}
			}
			return null;
		}

		/**
		 * <p>Whether a score is published on the entity.</p>
		 *
		 * @param code the score code
		 * @return a boolean
		 */
		public boolean has(String code) {
			return find(code) != null;
		}

		/**
		 * <p>Codes of every score published on the entity.</p>
		 *
		 * @return a {@link java.util.List} object, never null
		 */
		public List<String> codes() {
			List<String> codes = new ArrayList<>();
			for (RegulatoryScoreListDataItem score : scores()) {
				String code = codeOf(score);
				if (code != null) {
					codes.add(code);
				}
			}
			return codes;
		}

		/**
		 * <p>find.</p>
		 *
		 * @param code the score code
		 * @return a {@link fr.becpg.repo.score.data.RegulatoryScoreListDataItem} object
		 */
		private RegulatoryScoreListDataItem find(String code) {
			for (RegulatoryScoreListDataItem score : scores()) {
				if (Objects.equals(codeOf(score), code)) {
					return score;
				}
			}
			return null;
		}

		/**
		 * The code is not stored on the line, the breakdown carries it: reading it there avoids
		 * loading the definition of every score to answer a formula.
		 *
		 * @param score a {@link fr.becpg.repo.score.data.RegulatoryScoreListDataItem} object
		 * @return a {@link java.lang.String} object
		 */
		private String codeOf(RegulatoryScoreListDataItem score) {
			String details = score.getDetails();
			if ((details == null) || details.isBlank()) {
				return null;
			}
			return ScoreContext.parse(details).getCode();
		}

		/**
		 * <p>scores.</p>
		 *
		 * @return a {@link java.util.List} object, never null
		 */
		private List<RegulatoryScoreListDataItem> scores() {
			if (entity instanceof ScoredEntity scored) {
				return scored.getRegulatoryScoreList() != null ? Collections.unmodifiableList(scored.getRegulatoryScoreList()) : Collections.emptyList();
			}
			if ((entity == null) || (entity.getNodeRef() == null)) {
				return Collections.emptyList();
			}
			if (AlfrescoTransactionSupport.getTransactionReadState() == TxnReadState.TXN_NONE) {
				return readScores(entity.getNodeRef());
			}
			// a search export evaluates several formulas per row: the list is read once per entity and transaction
			Map<NodeRef, List<RegulatoryScoreListDataItem>> cache = TransactionalResourceHelper.getMap(SCORE_CACHE_KEY);
			return cache.computeIfAbsent(entity.getNodeRef(), this::readScores);
		}

		private List<RegulatoryScoreListDataItem> readScores(NodeRef nodeRef) {
			List<RegulatoryScoreListDataItem> loaded = new ArrayList<>();
			for (RepositoryEntity item : alfrescoRepository.loadDataList(nodeRef, PLMModel.TYPE_ENTITY_SCORE_LIST.getLocalName(),
					PLMModel.TYPE_ENTITY_SCORE_LIST)) {
				if (item instanceof RegulatoryScoreListDataItem score) {
					loaded.add(score);
				}
			}
			return Collections.unmodifiableList(loaded);
		}

	}

}
