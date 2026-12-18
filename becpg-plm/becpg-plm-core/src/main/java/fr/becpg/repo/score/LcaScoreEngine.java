/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.score;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.extensions.surf.util.I18NUtil;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.helper.MLTextHelper;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.productList.LCAListDataItem;
import fr.becpg.repo.product.formulation.ecobalyse.EcobalyseComplementsCalculator;
import fr.becpg.repo.project.formulation.ScoreRangeConverter;
import fr.becpg.repo.score.data.ScoreDefCoeffListDataItem;
import fr.becpg.repo.score.data.ScoreDefinitionItem;

/**
 * Aggregates the life cycle indicators of a product into a single score.
 *
 * <p>Each indicator is divided by its normalization factor then weighted, which is the
 * shape shared by the PEF single score and by the Ecobalyse environmental cost: only the
 * factors differ, and they are data. The factors come from the coefficients of the
 * definition, falling back on the ones carried by the indicator itself so a repository
 * that never declared coefficients keeps its historical single score.</p>
 *
 * @author matthieu
 */
@Service("lcaScoreEngine")
public class LcaScoreEngine {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(LcaScoreEngine.class);

	/** Code of the step summing the life cycle impacts, translated by {@code score.part.LCA_IMPACTS} */
	public static final String IMPACTS_STEP = "LCA_IMPACTS";

	/** Code of the step summing the non-LCA complements, translated by {@code score.part.LCA_COMPLEMENTS} */
	public static final String COMPLEMENTS_STEP = "LCA_COMPLEMENTS";

	private final ScoreDefinitionService scoreDefinitionService;

	private final NodeService nodeService;

	/**
	 * <p>Constructor for LcaScoreEngine.</p>
	 *
	 * @param scoreDefinitionService a {@link fr.becpg.repo.score.ScoreDefinitionService} object
	 * @param nodeService a {@link org.alfresco.service.cmr.repository.NodeService} object
	 */
	@Autowired
	public LcaScoreEngine(ScoreDefinitionService scoreDefinitionService, @Qualifier("nodeService") NodeService nodeService) {
		this.scoreDefinitionService = scoreDefinitionService;
		this.nodeService = nodeService;
	}

	/**
	 * <p>Computes the aggregated score of a product for one definition.</p>
	 *
	 * @param product a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param definition a {@link fr.becpg.repo.score.data.ScoreDefinitionItem} object
	 * @return a {@link fr.becpg.repo.score.ScoreContext} object, its parts empty when nothing could be aggregated
	 */
	public ScoreContext compute(ProductData product, ScoreDefinitionItem definition) {
		ScoreContext context = newContext(definition);

		if ((product.getLcaList() == null) || product.getLcaList().isEmpty()) {
			return context;
		}

		double total = 0d;

		for (LCAListDataItem line : selectLines(product.getLcaList(), definition)) {
			Optional<ScorePart> part = toPart(line, definition);
			if (part.isPresent()) {
				context.getParts().add(part.get());
				total += part.get().getContribution();
			}
		}

		if (context.getParts().isEmpty()) {
			return context;
		}

		context.setValue(total);
		addSteps(context, definition);

		if ((definition.getRange() != null) && !definition.getRange().isBlank()) {
			context.setScoreClass(new ScoreRangeConverter(definition.getRange()).getScoreLetter(total));
		}

		if (logger.isDebugEnabled()) {
			logger.debug("Aggregated " + context.getParts().size() + " indicators into " + context.getValue() + " for " + definition.getCode());
		}

		return context;
	}

	/**
	 * <p>Lines of the LCA list the definition aggregates, one per indicator code.</p>
	 *
	 * <p>The referential may hold several indicators sharing a code, they must not count
	 * twice. Among the lines of a code, the first one carrying a non-zero value is kept, so a
	 * duplicated empty line cannot hide the value of the other one.</p>
	 *
	 * @param lcaList the LCA list of the product
	 * @param definition a {@link fr.becpg.repo.score.data.ScoreDefinitionItem} object
	 * @return the selected lines, in the order of the list
	 */
	private Collection<LCAListDataItem> selectLines(List<LCAListDataItem> lcaList, ScoreDefinitionItem definition) {
		// a definition declaring its own coefficients states which indicators it aggregates;
		// only the historical single score falls back on the ones carried by the indicators
		boolean declared = !scoreDefinitionService.getCoefficients(definition).isEmpty();

		Map<String, LCAListDataItem> linesByCode = new LinkedHashMap<>();

		for (LCAListDataItem line : lcaList) {
			if ((line.getLca() == null) || (declared && scoreDefinitionService.findCoefficient(definition, line.getLca()).isEmpty())) {
				continue;
			}

			String code = code(line.getLca());
			LCAListDataItem kept = linesByCode.get(code);
			if ((kept == null) || (!hasValue(kept) && hasValue(line))) {
				linesByCode.put(code, line);
			}
		}

		return linesByCode.values();
	}

	/**
	 * <p>hasValue.</p>
	 *
	 * @param line a {@link fr.becpg.repo.product.data.productList.LCAListDataItem} object
	 * @return whether the line carries a non-zero value
	 */
	private boolean hasValue(LCAListDataItem line) {
		return (line.getValue() != null) && (line.getValue() != 0d);
	}

	/**
	 * <p>States the score as the life cycle impacts plus the non-LCA complements, when the
	 * definition aggregates complements.</p>
	 *
	 * @param context a {@link fr.becpg.repo.score.ScoreContext} object
	 * @param definition a {@link fr.becpg.repo.score.data.ScoreDefinitionItem} object
	 */
	private void addSteps(ScoreContext context, ScoreDefinitionItem definition) {
		List<ScorePart> complements = complementParts(context.getParts());

		if (complements.isEmpty() && !declaresComplements(definition)) {
			return;
		}

		double complementsTotal = sumContributions(complements);

		context.getSteps().add(new ScorePart(IMPACTS_STEP).withContribution(context.getValue() - complementsTotal));
		context.getSteps().add(new ScorePart(COMPLEMENTS_STEP).withContribution(complementsTotal));
	}

	/**
	 * <p>complementParts.</p>
	 *
	 * @param parts the parts of the score
	 * @return the parts holding the non-LCA complements
	 */
	private List<ScorePart> complementParts(List<ScorePart> parts) {
		List<ScorePart> complements = new ArrayList<>();
		for (ScorePart part : parts) {
			if (EcobalyseComplementsCalculator.COMPLEMENTS_LCA_CODE.equals(part.getCode())) {
				complements.add(part);
			}
		}
		return complements;
	}

	/**
	 * <p>sumContributions.</p>
	 *
	 * @param parts a {@link java.util.List} object
	 * @return the sum of their contributions
	 */
	private double sumContributions(List<ScorePart> parts) {
		double total = 0d;
		for (ScorePart part : parts) {
			total += part.getContribution();
		}
		return total;
	}

	/**
	 * <p>declaresComplements.</p>
	 *
	 * @param definition a {@link fr.becpg.repo.score.data.ScoreDefinitionItem} object
	 * @return whether the definition declares a coefficient for the non-LCA complements
	 */
	private boolean declaresComplements(ScoreDefinitionItem definition) {
		for (ScoreDefCoeffListDataItem coefficient : scoreDefinitionService.getCoefficients(definition)) {
			if ((coefficient.getLca() != null) && EcobalyseComplementsCalculator.COMPLEMENTS_LCA_CODE.equals(code(coefficient.getLca()))) {
				return true;
			}
		}
		return false;
	}

	/**
	 * <p>newContext.</p>
	 *
	 * @param definition a {@link fr.becpg.repo.score.data.ScoreDefinitionItem} object
	 * @return a {@link fr.becpg.repo.score.ScoreContext} object
	 */
	private ScoreContext newContext(ScoreDefinitionItem definition) {
		ScoreContext context = new ScoreContext();

		context.setCode(definition.getCode());
		context.setVersion(definition.getVersion());
		context.setScale(definition.getScale());
		context.setUnit(definition.getUnit());

		return context;
	}

	/**
	 * <p>Turns one indicator of the product into a weighted contribution.</p>
	 *
	 * @param line a {@link fr.becpg.repo.product.data.productList.LCAListDataItem} object
	 * @param definition a {@link fr.becpg.repo.score.data.ScoreDefinitionItem} object
	 * @return a {@link java.util.Optional} object
	 */
	private Optional<ScorePart> toPart(LCAListDataItem line, ScoreDefinitionItem definition) {
		if ((line.getLca() == null) || (line.getValue() == null)) {
			return Optional.empty();
		}

		// resolving a coefficient walks every declared coefficient and reads its code: it is
		// done once per indicator, not once per factor
		Optional<ScoreDefCoeffListDataItem> coefficient = scoreDefinitionService.findCoefficient(definition, line.getLca());

		Double normalization = normalization(line.getLca(), coefficient);
		Double weight = weight(line.getLca(), coefficient);

		if ((normalization == null) || (normalization == 0d) || (weight == null)) {
			return Optional.empty();
		}

		// scaled here rather than on the total, so the details read in the unit of the score
		double contribution = (line.getValue() / normalization) * weight * scaleFactor(definition);

		return Optional.of(new ScorePart(code(line.getLca())).withLabel(charactName(line.getLca())).withValue(line.getValue(), line.getUnit())
				.withCoefficients(normalization, weight).withContribution(contribution));
	}

	/**
	 * <p>Name of an indicator in the language of the user, so the breakdown does not show
	 * the technical code.</p>
	 *
	 * @param lcaNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return the name, null when the indicator has none, the code being shown then
	 */
	private String charactName(NodeRef lcaNodeRef) {
		Object name = nodeService.getProperty(lcaNodeRef, BeCPGModel.PROP_CHARACT_NAME);
		if (name instanceof MLText mlName) {
			return MLTextHelper.getClosestValue(mlName, I18NUtil.getLocale());
		}
		return name instanceof String text ? text : null;
	}

	/**
	 * <p>Normalization factor of an indicator, from the definition then from the indicator.</p>
	 *
	 * @param lcaNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param coefficient the coefficient the definition declares for this indicator
	 * @return a {@link java.lang.Double} object
	 */
	private Double normalization(NodeRef lcaNodeRef, Optional<ScoreDefCoeffListDataItem> coefficient) {
		if (coefficient.isPresent() && (coefficient.get().getNormalization() != null)) {
			return coefficient.get().getNormalization();
		}
		return (Double) nodeService.getProperty(lcaNodeRef, PLMModel.PROP_LCA_NORMALIZATION);
	}

	/**
	 * <p>Weight of an indicator, from the definition then from the indicator.</p>
	 *
	 * @param lcaNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param coefficient the coefficient the definition declares for this indicator
	 * @return a {@link java.lang.Double} object
	 */
	private Double weight(NodeRef lcaNodeRef, Optional<ScoreDefCoeffListDataItem> coefficient) {
		if (coefficient.isPresent() && (coefficient.get().getPonderation() != null)) {
			return coefficient.get().getPonderation();
		}
		return (Double) nodeService.getProperty(lcaNodeRef, PLMModel.PROP_LCA_PONDERATION);
	}

	/**
	 * <p>code.</p>
	 *
	 * @param lcaNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link java.lang.String} object
	 */
	private String code(NodeRef lcaNodeRef) {
		String lcaCode = (String) nodeService.getProperty(lcaNodeRef, PLMModel.PROP_LCA_CODE);
		return lcaCode != null ? lcaCode : lcaNodeRef.getId();
	}

	/**
	 * <p>Scale factor of the definition, the PEF publishing its single score with a factor
	 * of ten where Ecobalyse publishes micropoints.</p>
	 *
	 * @param definition a {@link fr.becpg.repo.score.data.ScoreDefinitionItem} object
	 * @return the factor, 1 when the definition declares none
	 */
	private double scaleFactor(ScoreDefinitionItem definition) {
		Double factor = definition.getScaleFactor();
		return (factor == null) || (factor == 0d) ? 1d : factor;
	}

	/**
	 * <p>Definitions aggregating life cycle indicators.</p>
	 *
	 * @param definitions the definitions to filter
	 * @return a {@link java.util.List} object
	 */
	public List<ScoreDefinitionItem> filter(List<ScoreDefinitionItem> definitions) {
		return definitions.stream().filter(definition -> ScoreEngine.Lca.equals(definition.getScoreEngine())).toList();
	}

}
