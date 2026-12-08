/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.alfresco.service.cmr.repository.NodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.becpg.model.GS1Model;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.ScorableEntity;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.formulation.PackagingElement;
import fr.becpg.repo.product.formulation.PackagingElementCollector;
import fr.becpg.repo.product.formulation.score.RepProContributionCalculator.ProCategoryWeight;
import fr.becpg.repo.product.formulation.score.RepProContributionCalculator.ProContribution;
import fr.becpg.repo.score.ScoreContext;
import fr.becpg.repo.score.ScoreDefinitionService;
import fr.becpg.repo.score.ScorePart;
import fr.becpg.repo.score.ScoreResultWriter;
import fr.becpg.repo.score.ScoredEntity;
import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Computes the contribution of the professional packaging of a product, per sales unit, to the
 * professional scheme of the packaging eco-organisation (Citeo Pro).
 *
 * <p>Only the tertiary level counts, the household packaging being left to {@link RepEcoModulation}.
 * The tariff is read per Citeo category of the material, the one the household scheme uses, so the
 * same referential serves both. A packaging whose packaging list line is marked recycled is reused
 * and owes nothing. A packaging marked returnable in {@code gs1:isPackagingMarkedReturnable} is a new
 * reusable packaging and gets the reduction of the tariff; one flagged in
 * {@code gs1:isDangerousSubstance} is charged at the dangerous waste tariff of its category when the
 * tariff states one, under the key of the category followed by {@value #DANGEROUS_SUFFIX}.</p>
 *
 * @author matthieu
 */
@Service("repProContribution")
public class RepProContribution implements ScoreCalculatingPlugin {

	/** Constant <code>SCORE_CODE="REPCITEOPRO"</code> */
	public static final String SCORE_CODE = "REPCITEOPRO";

	/** Part stating the reduction granted to the new reusable packaging */
	public static final String PART_REUSABLE = "REP_PRO_REUSABLE";

	/** Suffix of the tariff key of a category charged as dangerous waste */
	public static final String DANGEROUS_SUFFIX = "|dangerous";

	private static final String EURO = "EUR";

	private static final String GRAM = "g";

	private final ScoreDefinitionService scoreDefinitionService;

	private final ScoreResultWriter scoreResultWriter;

	private final PackagingElementCollector packagingElementCollector;

	private final RepPackagingReader packagingReader;

	/**
	 * <p>Constructor for RepProContribution.</p>
	 *
	 * @param scoreDefinitionService a {@link fr.becpg.repo.score.ScoreDefinitionService} object
	 * @param scoreResultWriter a {@link fr.becpg.repo.score.ScoreResultWriter} object
	 * @param nodeService a {@link org.alfresco.service.cmr.repository.NodeService} object
	 * @param packagingElementCollector lists the packaging elements of a product
	 */
	@Autowired
	public RepProContribution(ScoreDefinitionService scoreDefinitionService, ScoreResultWriter scoreResultWriter,
			@Qualifier("nodeService") NodeService nodeService, PackagingElementCollector packagingElementCollector) {
		this.scoreDefinitionService = scoreDefinitionService;
		this.scoreResultWriter = scoreResultWriter;
		this.packagingElementCollector = packagingElementCollector;
		this.packagingReader = new RepPackagingReader(nodeService);
	}

	/** {@inheritDoc} */
	@Override
	public boolean accept(ScorableEntity scorableEntity) {
		return (scorableEntity instanceof ProductData product) && (product.getPackMaterialList() != null)
				&& !product.getPackMaterialList().isEmpty();
	}

	/** {@inheritDoc} */
	@Override
	public String getCode() {
		return SCORE_CODE;
	}

	/** {@inheritDoc} */
	@Override
	public boolean formulateScore(ScorableEntity scorableEntity) {
		if (!(scorableEntity instanceof ScoredEntity scoredEntity)) {
			return true;
		}
		Optional<ScoreDefinitionItem> definition = scoreDefinitionService.findByCode(SCORE_CODE, null);
		if (definition.isPresent()) {
			ScoreContext context = buildContext((ProductData) scorableEntity, definition.get());
			if (!context.getParts().isEmpty()) {
				scoreResultWriter.write(scoredEntity, context);
			}
		}
		return true;
	}

	/**
	 * {@inheritDoc}
	 *
	 * The score is published by the plugin itself, once its scale is read.
	 */
	@Override
	public Optional<ScoreContext> getScoreContext(ScorableEntity scorableEntity) {
		return Optional.empty();
	}

	private ScoreContext buildContext(ProductData product, ScoreDefinitionItem definition) {
		ScoreContext context = newContext(definition);
		RepTariffTable tariff = RepTariffTable.of(definition);
		Map<String, ProCategoryWeight> categories = weighCategories(tertiaryElementsOf(product), tariff);
		ProContribution contribution = new RepProContributionCalculator(tariff).contributionOf(categories);

		for (Map.Entry<String, BigDecimal> entry : contribution.byCategory().entrySet()) {
			Optional<ScoreThresholdListDataItem> weightTariff = tariff.weightTariffOf(entry.getKey());
			context.getParts().add(new ScorePart(entry.getKey()).withLabel(weightTariff.map(ScoreThresholdListDataItem::getResult).orElse(null))
					.withValue(categories.get(entry.getKey()).weight(), GRAM)
					.withCoefficients(null, weightTariff.map(ScoreThresholdListDataItem::getPoints).orElse(null))
					.withContribution(entry.getValue().doubleValue()));
		}
		if (!context.getParts().isEmpty()) {
			addReductionParts(context, contribution);
			context.setValue(contribution.net().doubleValue());
		}
		return context;
	}

	private void addReductionParts(ScoreContext context, ProContribution contribution) {
		if (contribution.reusable().signum() != 0) {
			context.getParts().add(new ScorePart(PART_REUSABLE).withContribution(contribution.reusable().negate().doubleValue()));
		}
		if (contribution.premium().signum() != 0) {
			context.getParts().add(new ScorePart(RepEcoModulation.PART_PREMIUM).withValue(contribution.recycledWeight(), GRAM)
					.withContribution(contribution.premium().negate().doubleValue()));
		}
	}

	private ScoreContext newContext(ScoreDefinitionItem definition) {
		ScoreContext context = new ScoreContext();
		context.setCode(SCORE_CODE);
		context.setVersion(definition.getVersion());
		context.setScale(definition.getScale());
		context.setUnit(EURO);
		return context;
	}

	/**
	 * <p>Tertiary elements of the product, read from its packaging list, or from its material list when it has none.
	 * The collector already leaves out the packaging marked recycled.</p>
	 */
	private List<PackagingElement> tertiaryElementsOf(ProductData product) {
		List<PackagingElement> elements = packagingElementCollector.elementsOf(product);
		if (elements.isEmpty()) {
			elements = packagingElementCollector.materialElementsOf(product);
		}
		return elements.stream().filter(element -> PackagingLevel.Tertiary.equals(element.level())).toList();
	}

	/**
	 * <p>Weight of each tariff category, in declaration order, with the premium factor of its recycled material.</p>
	 */
	private Map<String, ProCategoryWeight> weighCategories(List<PackagingElement> elements, RepTariffTable tariff) {
		Map<String, ProCategoryWeight> weights = new LinkedHashMap<>();
		for (PackagingElement element : elements) {
			Optional<String> category = packagingReader.categoryOf(element.material());
			if (category.isPresent() && (element.productWeight() > 0d)) {
				boolean reusable = packagingReader.isFlagged(element.source(), GS1Model.PROP_IS_PACKAGING_MARKED_RETURNABLE);
				weights.merge(tariffKeyOf(category.get(), element, tariff),
						new ProCategoryWeight(0d, 0d, 0d, 1d).plus(element.productWeight(), reusable, element.productRecycledWeight()),
						(total, added) -> total.plus(added.weight(), added.reusableWeight() > 0d, added.recycledWeight()));
			}
		}
		Map<String, Map<String, Double>> origins = packagingReader.recycledWeightByOrigin(elements);
		weights.replaceAll((key, weight) -> weight.withPremiumFactor(tariff.premiumFactorOf(key, origins.getOrDefault(key, Map.of()))));
		return weights;
	}

	private String tariffKeyOf(String category, PackagingElement element, RepTariffTable tariff) {
		String dangerous = category + DANGEROUS_SUFFIX;
		boolean charged = packagingReader.isFlagged(element.source(), GS1Model.PROP_IS_DANGEROUS_SUBSTANCE) && tariff.weightTariffOf(dangerous).isPresent();
		return charged ? dangerous : category;
	}
}
