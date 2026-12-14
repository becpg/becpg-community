/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.QName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.extensions.surf.util.I18NUtil;
import org.springframework.stereotype.Service;

import fr.becpg.model.GS1Model;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.ScorableEntity;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.productList.PackMaterialListDataItem;
import fr.becpg.repo.product.formulation.CompositePackMaterials;
import fr.becpg.repo.product.formulation.PackagingElement;
import fr.becpg.repo.product.formulation.PackagingElementCollector;
import fr.becpg.repo.product.formulation.score.RepContributionCalculator.CategoryWeight;
import fr.becpg.repo.product.formulation.score.RepContributionCalculator.Contribution;
import fr.becpg.repo.score.ScoreContext;
import fr.becpg.repo.score.ScoreDefinitionService;
import fr.becpg.repo.score.ScorePart;
import fr.becpg.repo.score.ScoreResultWriter;
import fr.becpg.repo.score.ScoredEntity;
import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Computes the extended producer responsibility contribution of a product, per consumer
 * sales unit.
 *
 * <p>The scheme charges by Citeo category, not by material: several materials of the
 * referential share a category, and it is the total weight of a category that is tariffed.
 * The category is declared on the material itself, in {@code pack:pmEcoTaxeCategory}. Only the
 * household packaging counts: the tertiary level, transport packaging, belongs to the
 * professional scheme.</p>
 *
 * <p>To the weight, the scheme adds a contribution that grows with the number of packaging
 * units of the sales unit and a reuse contribution, applies percentage bonus and malus
 * criteria declared in {@code gs1:sortingBonusCriteria} and {@code gs1:sortingMalusCriteria},
 * and deducts a premium for the recycled material incorporated unless a non-cumulable malus
 * cancels it. The packaging units are counted on the primary packaging elements, unless the
 * product states their number in {@code gs1:packUnitNumber}.</p>
 *
 * <p>The scale is data (see {@link RepTariffTable}). The breakdown states one part per
 * category and one per other component, so the published score reads like the simulation
 * sheet it replaces.</p>
 *
 * @author matthieu
 */
@Service("repEcoModulation")
public class RepEcoModulation implements ScoreCalculatingPlugin {

	/** Constant <code>SCORE_CODE="REPCITEO"</code> */
	public static final String SCORE_CODE = "REPCITEO";

	/** Part stating the contribution for the number of packaging units */
	public static final String PART_UNITS = "REP_UNITS";

	/** Step stating the number of packaging units of standard weight */
	public static final String STEP_UNITS_STANDARD = "REP_UNITS_STANDARD";

	/** Step stating the number of packaging units counted apart for their low weight */
	public static final String STEP_UNITS_LIGHT = "REP_UNITS_LIGHT";

	/** Part stating the reuse contribution */
	public static final String PART_REUSE = "REP_REUSE";

	/** Part stating the premium for recycled material */
	public static final String PART_PREMIUM = "REP_PREMIUM";

	/** Part stating the discount granted for recycled material */
	public static final String PART_DISCOUNT = "REP_DISCOUNT";

	/** Part stating the eco-modulation bonus */
	public static final String PART_BONUS = "REP_BONUS";

	/** Prefix of the steps stating the rate of the bonus criteria selected in a family, the family following it */
	public static final String STEP_BONUS_PREFIX = "REP_BONUS_";

	/** Prefix of the steps stating the rate of the malus criteria selected in a group, the group following it */
	public static final String STEP_MALUS_PREFIX = "REP_MALUS_";

	/** Part stating the eco-modulation malus */
	public static final String PART_MALUS = "REP_MALUS";

	/** Message explaining that a non-cumulable malus cancelled the recycled material premium */
	public static final String MESSAGE_PREMIUM_CANCELLED = "message.formulate.rep.premiumCancelled";

	private static final String EURO = "EUR";

	private static final String GRAM = "g";

	private static final String PERCENT = "%";

	private static final String CODE_SEPARATOR = ", ";

	private final ScoreDefinitionService scoreDefinitionService;

	private final ScoreResultWriter scoreResultWriter;

	private final NodeService nodeService;

	private final PackagingElementCollector packagingElementCollector;

	private final RepPackagingReader packagingReader;

	/**
	 * <p>Constructor for RepEcoModulation.</p>
	 *
	 * @param scoreDefinitionService a {@link fr.becpg.repo.score.ScoreDefinitionService} object
	 * @param scoreResultWriter a {@link fr.becpg.repo.score.ScoreResultWriter} object
	 * @param nodeService a {@link org.alfresco.service.cmr.repository.NodeService} object
	 * @param packagingElementCollector lists the packaging elements of a product
	 */
	@Autowired
	public RepEcoModulation(ScoreDefinitionService scoreDefinitionService, ScoreResultWriter scoreResultWriter,
			@Qualifier("nodeService") NodeService nodeService, PackagingElementCollector packagingElementCollector) {
		this.scoreDefinitionService = scoreDefinitionService;
		this.scoreResultWriter = scoreResultWriter;
		this.nodeService = nodeService;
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
		if (definition.isEmpty()) {
			return true;
		}

		ScoreContext context = buildContext((ProductData) scorableEntity, definition.get());

		if (!context.getParts().isEmpty()) {
			scoreResultWriter.write(scoredEntity, context);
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
		List<PackagingElement> elements = packagingElementCollector.elementsOf(product);
		Map<String, CategoryWeight> categories = weighCategories(product, tariff, elements);
		PackagingUnitCount count = countUnits(product, tariff, elements);
		List<String> bonusCriteria = criteriaOf(product, GS1Model.PROP_SORTING_BONUS_CRITERIA);
		List<String> malusCriteria = criteriaOf(product, GS1Model.PROP_SORTING_MALUS_CRITERIA);

		Contribution contribution = new RepContributionCalculator(tariff).contributionOf(categories, count, bonusCriteria, malusCriteria);

		for (Map.Entry<String, BigDecimal> entry : contribution.byCategory().entrySet()) {
			String label = tariff.weightTariffOf(entry.getKey()).map(ScoreThresholdListDataItem::getResult).orElse(null);
			Double perKilo = tariff.weightTariffOf(entry.getKey()).map(ScoreThresholdListDataItem::getPoints).orElse(null);
			context.getParts().add(new ScorePart(entry.getKey()).withLabel(label).withValue(categories.get(entry.getKey()).weight(), GRAM)
					.withCoefficients(null, perKilo).withContribution(entry.getValue().doubleValue()));
		}
		if (!context.getParts().isEmpty()) {
			addOtherParts(context, contribution, count);
			addUnitSteps(context, count);
			addCriteriaSteps(context, tariff.bonusRatesByFamily(bonusCriteria), STEP_BONUS_PREFIX);
			addCriteriaSteps(context, tariff.malusRatesByGroup(malusCriteria), STEP_MALUS_PREFIX);
			context.setValue(contribution.net().doubleValue());
		}

		return context;
	}

	/**
	 * States the rate of the criteria selected on the product, per bonus family or malus group, as the
	 * declaration and its export expect them, whether or not they change the contribution.
	 */
	private void addCriteriaSteps(ScoreContext context, Map<String, Double> rates, String prefix) {
		for (Map.Entry<String, Double> rate : rates.entrySet()) {
			context.getSteps().add(new ScorePart(prefix + rate.getKey()).withValue(rate.getValue(), PERCENT));
		}
	}

	/**
	 * States the packaging units of standard weight and the light ones apart, as the declaration counts them.
	 */
	private void addUnitSteps(ScoreContext context, PackagingUnitCount count) {
		if (!count.isEmpty()) {
			context.getSteps().add(new ScorePart(STEP_UNITS_STANDARD).withValue((double) count.units(), null));
			context.getSteps().add(new ScorePart(STEP_UNITS_LIGHT).withValue((double) count.lightUnits(), null));
		}
	}

	private void addOtherParts(ScoreContext context, Contribution contribution, PackagingUnitCount count) {
		if (contribution.discount().signum() != 0) {
			context.getParts().add(new ScorePart(PART_DISCOUNT).withContribution(contribution.discount().negate().doubleValue()));
		}
		if (contribution.units().signum() != 0) {
			context.getParts().add(new ScorePart(PART_UNITS).withValue((double) (count.units() + count.lightUnits()), null)
					.withContribution(contribution.units().doubleValue()));
		}
		if (contribution.reuse().signum() != 0) {
			context.getParts().add(new ScorePart(PART_REUSE).withContribution(contribution.reuse().doubleValue()));
		}
		if (contribution.bonus().signum() != 0) {
			context.getParts().add(new ScorePart(PART_BONUS).withValue(contribution.bonusRate(), PERCENT)
					.withContribution(contribution.bonus().negate().doubleValue()));
		}
		if (contribution.malus().signum() != 0) {
			context.getParts().add(new ScorePart(PART_MALUS).withValue(contribution.malusRate(), PERCENT)
					.withContribution(contribution.malus().doubleValue()));
		}
		addPremiumPart(context, contribution);
	}

	private void addPremiumPart(ScoreContext context, Contribution contribution) {
		if (contribution.premiumCancelled()) {
			String malusCodes = String.join(CODE_SEPARATOR, contribution.premiumCancellingMaluses());
			context.getParts().add(new ScorePart(PART_PREMIUM).withLabel(message(MESSAGE_PREMIUM_CANCELLED, malusCodes))
					.withValue(contribution.recycledWeight(), GRAM).withContribution(0d));
		} else if (contribution.premium().signum() != 0) {
			context.getParts().add(new ScorePart(PART_PREMIUM).withValue(contribution.recycledWeight(), GRAM)
					.withContribution(contribution.premium().negate().doubleValue()));
		}
	}

	/**
	 * Formats a localized message for the score breakdown. Falls back to the key and its
	 * arguments when no message bundle is registered.
	 *
	 * @param key the key of the message
	 * @param arguments its arguments
	 * @return the formatted message
	 */
	protected String message(String key, Object... arguments) {
		String formatted = I18NUtil.getMessage(key, arguments);
		if (formatted != null) {
			return formatted;
		}
		if (arguments.length == 0) {
			return key;
		}
		List<String> values = new ArrayList<>(arguments.length);
		for (Object argument : arguments) {
			values.add(String.valueOf(argument));
		}
		return key + " (" + String.join(CODE_SEPARATOR, values) + ")";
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
	 * <p>Weight of each Citeo category, and of the recycled material it holds, in declaration order, tertiary
	 * packaging left out. The premium each category earns depends on the origin of its recycled material.</p>
	 */
	private Map<String, CategoryWeight> weighCategories(ProductData product, RepTariffTable tariff, List<PackagingElement> elements) {
		Map<String, CategoryWeight> weights = new LinkedHashMap<>();

		for (PackMaterialListDataItem line : CompositePackMaterials.materialsOf(product.getPackMaterialList())) {
			if (PackagingLevel.Tertiary.equals(line.getPkgLevel())) {
				continue;
			}
			String category = categoryOf(line);

			if ((category != null) && (line.getPmlWeight() != null) && (line.getPmlWeight() != 0d)) {
				weights.merge(category, new CategoryWeight(0d, 0d).plus(line.getPmlWeight(), line.getPmlRecycledPercentage()),
						(total, added) -> new CategoryWeight(total.weight() + added.weight(), total.recycledWeight() + added.recycledWeight()));
			}
		}

		applyRecycledOrigins(weights, tariff, elements);
		return weights;
	}

	private void applyRecycledOrigins(Map<String, CategoryWeight> weights, RepTariffTable tariff, List<PackagingElement> elements) {
		List<PackagingElement> household = elements.stream().filter(element -> !PackagingLevel.Tertiary.equals(element.level())).toList();
		Map<String, Map<String, Double>> origins = packagingReader.recycledWeightByOrigin(household);
		weights.replaceAll((category, weight) -> weight.withPremiumFactor(tariff.premiumFactorOf(category, origins.getOrDefault(category, Map.of()))));
	}

	/**
	 * <p>Number of packaging units of the product: the one it states, or else the count of its
	 * primary packaging elements.</p>
	 */
	private PackagingUnitCount countUnits(ProductData product, RepTariffTable tariff, List<PackagingElement> elements) {
		Optional<Integer> stated = statedUnits(product);
		if (stated.isPresent()) {
			return PackagingUnitCount.stated(stated.get());
		}
		List<PackagingElement> primary = elements.stream().filter(PackagingElement::isPrimary).toList();
		return PackagingUnitCount.of(primary, tariff.lightUnitWeight());
	}

	private Optional<Integer> statedUnits(ProductData product) {
		if (product.getNodeRef() == null) {
			return Optional.empty();
		}
		String stated = (String) nodeService.getProperty(product.getNodeRef(), GS1Model.PROP_PACK_UNIT_NUMBER);
		if ((stated == null) || stated.isBlank()) {
			return Optional.empty();
		}
		try {
			int units = Integer.parseInt(stated.trim());
			return units > 0 ? Optional.of(units) : Optional.empty();
		} catch (NumberFormatException e) {
			return Optional.empty();
		}
	}

	/**
	 * <p>Bonus or malus criterion codes selected on the product.</p>
	 */
	private List<String> criteriaOf(ProductData product, QName property) {
		if (product.getNodeRef() == null) {
			return List.of();
		}
		Serializable raw = nodeService.getProperty(product.getNodeRef(), property);
		if (raw instanceof Collection<?> values) {
			List<String> codes = new ArrayList<>();
			for (Object value : values) {
				if ((value != null) && !value.toString().isBlank()) {
					codes.add(value.toString().trim());
				}
			}
			return codes;
		}
		if ((raw instanceof String value) && !value.isBlank()) {
			return List.of(value.trim());
		}
		return List.of();
	}

	/**
	 * <p>Citeo category declared on the material of a line.</p>
	 */
	private String categoryOf(PackMaterialListDataItem line) {
		return packagingReader.categoryOf(line.getPmlMaterial()).orElse(null);
	}
}
