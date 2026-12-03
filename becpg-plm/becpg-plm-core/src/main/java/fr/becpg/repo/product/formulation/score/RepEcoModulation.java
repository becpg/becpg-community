/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.becpg.model.GS1Model;
import fr.becpg.model.PackModel;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.ScorableEntity;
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
 * The category is declared on the material itself, in {@code pack:pmEcoTaxeCategory}.</p>
 *
 * <p>To the weight, the scheme adds a contribution that grows with the number of packaging
 * units of the sales unit and a reuse contribution, and it deducts a premium for the recycled
 * material incorporated. The packaging units are counted on the primary packaging elements,
 * unless the product states their number in {@code gs1:packUnitNumber}.</p>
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

	/** Part stating the reuse contribution */
	public static final String PART_REUSE = "REP_REUSE";

	/** Part stating the premium for recycled material */
	public static final String PART_PREMIUM = "REP_PREMIUM";

	private static final String EURO = "EUR";

	private static final String GRAM = "g";

	private final ScoreDefinitionService scoreDefinitionService;

	private final ScoreResultWriter scoreResultWriter;

	private final NodeService nodeService;

	private final PackagingElementCollector packagingElementCollector;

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
		Map<String, CategoryWeight> categories = weighCategories(product);
		PackagingUnitCount count = countUnits(product, tariff);

		Contribution contribution = new RepContributionCalculator(tariff).contributionOf(categories, count);

		for (Map.Entry<String, BigDecimal> entry : contribution.byCategory().entrySet()) {
			String label = tariff.weightTariffOf(entry.getKey()).map(ScoreThresholdListDataItem::getResult).orElse(null);
			Double perKilo = tariff.weightTariffOf(entry.getKey()).map(ScoreThresholdListDataItem::getPoints).orElse(null);
			context.getParts().add(new ScorePart(entry.getKey()).withLabel(label).withValue(categories.get(entry.getKey()).weight(), GRAM)
					.withCoefficients(null, perKilo).withContribution(entry.getValue().doubleValue()));
		}
		if (!context.getParts().isEmpty()) {
			addOtherParts(context, contribution, count);
			context.setValue(contribution.net().doubleValue());
		}

		return context;
	}

	private void addOtherParts(ScoreContext context, Contribution contribution, PackagingUnitCount count) {
		if (contribution.units().signum() != 0) {
			context.getParts().add(new ScorePart(PART_UNITS).withValue((double) (count.units() + count.lightUnits()), null)
					.withContribution(contribution.units().doubleValue()));
		}
		if (contribution.reuse().signum() != 0) {
			context.getParts().add(new ScorePart(PART_REUSE).withContribution(contribution.reuse().doubleValue()));
		}
		if (contribution.premium().signum() != 0) {
			context.getParts().add(new ScorePart(PART_PREMIUM).withValue(contribution.recycledWeight(), GRAM)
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
	 * <p>Weight of each Citeo category, and of the recycled material it holds, in declaration order.</p>
	 */
	private Map<String, CategoryWeight> weighCategories(ProductData product) {
		Map<String, CategoryWeight> weights = new LinkedHashMap<>();

		for (PackMaterialListDataItem line : CompositePackMaterials.materialsOf(product.getPackMaterialList())) {
			String category = categoryOf(line);

			if ((category != null) && (line.getPmlWeight() != null) && (line.getPmlWeight() != 0d)) {
				weights.merge(category, new CategoryWeight(0d, 0d).plus(line.getPmlWeight(), line.getPmlRecycledPercentage()),
						(total, added) -> new CategoryWeight(total.weight() + added.weight(), total.recycledWeight() + added.recycledWeight()));
			}
		}

		return weights;
	}

	/**
	 * <p>Number of packaging units of the product: the one it states, or else the count of its
	 * primary packaging elements.</p>
	 */
	private PackagingUnitCount countUnits(ProductData product, RepTariffTable tariff) {
		Optional<Integer> stated = statedUnits(product);
		if (stated.isPresent()) {
			return PackagingUnitCount.stated(stated.get());
		}
		List<PackagingElement> primary = packagingElementCollector.elementsOf(product).stream().filter(PackagingElement::isPrimary).toList();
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
	 * <p>Citeo category declared on the material of a line.</p>
	 */
	private String categoryOf(PackMaterialListDataItem line) {
		NodeRef material = line.getPmlMaterial();

		if (material == null) {
			return null;
		}

		String category = (String) nodeService.getProperty(material, PackModel.PROP_PACK_MATERIAL_ECOTAXE_CATEGORY);

		return ((category == null) || category.isBlank()) ? null : category.trim();
	}
}
