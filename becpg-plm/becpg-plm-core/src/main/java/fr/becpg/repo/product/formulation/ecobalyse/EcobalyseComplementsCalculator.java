/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.ecobalyse;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.LCAListDataItem;
import fr.becpg.repo.product.formulation.FormulationHelper;
import fr.becpg.repo.search.BeCPGQueryBuilder;

/**
 * Computes the non-LCA complements of the Ecobalyse environmental cost.
 *
 * <p>Ecobalyse publishes the ecosystemic services per kilogram of ingredient, already
 * carrying the thresholds and the weightings of the method, so this handler only has to
 * scale them by the quantity used and to sum them. The result lands in the LCA list as the
 * {@code BIODIVERSITY_COMPLEMENTS} indicator, which the environmental cost then aggregates
 * like any other indicator.</p>
 *
 * <p>A complement is a bonus: it is published as a negative contribution, which is how
 * Ecobalyse subtracts it from the cost.</p>
 *
 * @author matthieu
 */
public class EcobalyseComplementsCalculator {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(EcobalyseComplementsCalculator.class);

	/** Constant <code>COMPLEMENTS_LCA_CODE="BIODIVERSITY_COMPLEMENTS"</code> */
	public static final String COMPLEMENTS_LCA_CODE = "BIODIVERSITY_COMPLEMENTS";

	/** Farming practices are read from the life cycle list, their codes share this prefix */
	private static final String PRACTICE_PREFIX = "AP_";

	/** Constant <code>HEDGES="AP_HEDGES"</code> */
	private static final String HEDGES = "AP_HEDGES";

	/** Constant <code>PLOT_SIZE="AP_PLOT_SIZE"</code> */
	private static final String PLOT_SIZE = "AP_PLOT_SIZE";

	/** Constant <code>CROP_DIVERSITY="AP_CROP_DIVERSITY"</code> */
	private static final String CROP_DIVERSITY = "AP_CROP_DIVERSITY";

	/** Constant <code>PERMANENT_PASTURE="AP_PERMANENT_PASTURE"</code> */
	private static final String PERMANENT_PASTURE = "AP_PERMANENT_PASTURE";

	/** Constant <code>BIODIVERSITY_HEDGES="BIODIVERSITY_HEDGES"</code> */
	private static final String BIODIVERSITY_HEDGES = "BIODIVERSITY_HEDGES";

	/** Constant <code>BIODIVERSITY_CROP_DIVERSITY="BIODIVERSITY_CROP_DIVERSITY"</code> */
	private static final String BIODIVERSITY_CROP_DIVERSITY = "BIODIVERSITY_CROP_DIVERSITY";

	/** Constant <code>BIODIVERSITY_PERMANENT_PASTURE="BIODIVERSITY_PERMANENT_PASTURE"</code> */
	private static final String BIODIVERSITY_PERMANENT_PASTURE = "BIODIVERSITY_PERMANENT_PASTURE";

	/** The practices summed into the complements, by their historical code */
	private static final List<String> PRACTICES = List.of(CROP_DIVERSITY, HEDGES, PERMANENT_PASTURE, PLOT_SIZE);

	/**
	 * The reference data also declares some practices under a biodiversity code: both are read,
	 * the historical code prevailing when a component carries both. Plot size has no such twin.
	 */
	private static final Map<String, String> PRACTICE_ALIASES = Map.of(HEDGES, BIODIVERSITY_HEDGES, CROP_DIVERSITY, BIODIVERSITY_CROP_DIVERSITY,
			PERMANENT_PASTURE, BIODIVERSITY_PERMANENT_PASTURE);

	private NodeService nodeService;

	private EcobalyseIngredientService ecobalyseIngredientService;

	private AlfrescoRepository<RepositoryEntity> alfrescoRepository;

	/**
	 * <p>Setter for the field <code>alfrescoRepository</code>.</p>
	 *
	 * @param alfrescoRepository a {@link fr.becpg.repo.repository.AlfrescoRepository} object
	 */
	public void setAlfrescoRepository(AlfrescoRepository<RepositoryEntity> alfrescoRepository) {
		this.alfrescoRepository = alfrescoRepository;
	}

	/**
	 * <p>Setter for the field <code>nodeService</code>.</p>
	 *
	 * @param nodeService a {@link org.alfresco.service.cmr.repository.NodeService} object
	 */
	public void setNodeService(NodeService nodeService) {
		this.nodeService = nodeService;
	}

	/**
	 * <p>Setter for the field <code>ecobalyseIngredientService</code>.</p>
	 *
	 * @param ecobalyseIngredientService a {@link fr.becpg.repo.product.formulation.ecobalyse.EcobalyseIngredientService} object
	 */
	public void setEcobalyseIngredientService(EcobalyseIngredientService ecobalyseIngredientService) {
		this.ecobalyseIngredientService = ecobalyseIngredientService;
	}

	/**
	 * Adds the complements of the product to its LCA list.
	 *
	 * <p>Called by the LCA handler once the list has been rebuilt from the composition,
	 * because a line that no component backs would otherwise be cleaned away.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 */
	public void addComplements(ProductData formulatedProduct) {
		if (!accept(formulatedProduct)) {
			return;
		}

		Double complements = computeComplements(formulatedProduct);

		if (complements != null) {
			publishComplements(formulatedProduct, complements);
		}
	}

	/**
	 * <p>accept.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @return a boolean
	 */
	private boolean accept(ProductData formulatedProduct) {
		return !formulatedProduct.getAspects().contains(BeCPGModel.ASPECT_ENTITY_TPL) && (formulatedProduct.getCompoList() != null)
				&& (formulatedProduct.getLcaList() != null);
	}

	/**
	 * Sums what every component brings, in points for the whole product.
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @return the complements, or null when no component is mapped to Ecobalyse
	 */
	private Double computeComplements(ProductData formulatedProduct) {
		Double netWeight = FormulationHelper.getNetWeight(formulatedProduct, FormulationHelper.DEFAULT_NET_WEIGHT);

		if ((netWeight == null) || (netWeight == 0d)) {
			return null;
		}

		Double total = null;

		for (CompoListDataItem compoItem : formulatedProduct.getCompoList()) {
			Double contribution = componentComplements(compoItem, netWeight);
			if (contribution != null) {
				total = (total == null ? 0d : total) + contribution;
			}
		}

		return total;
	}

	/**
	 * <p>componentComplements.</p>
	 *
	 * @param compoItem a {@link fr.becpg.repo.product.data.productList.CompoListDataItem} object
	 * @param netWeight the net weight of the formulated product
	 * @return the complements of the component, or null when it is not mapped
	 */
	private Double componentComplements(CompoListDataItem compoItem, Double netWeight) {
		if (compoItem.getProduct() == null) {
			return null;
		}

		Optional<Double> services = servicesPerKg(compoItem.getProduct());

		if (services.isEmpty()) {
			return null;
		}

		Double quantity = FormulationHelper.getQtyInKg(compoItem);

		if ((quantity == null) || (quantity == 0d)) {
			return null;
		}

		return (services.get() * quantity) / netWeight;
	}

	/**
	 * Ecosystemic services of a component per kilogram, from its Ecobalyse code first, then
	 * from its LCA list when the customer documents its own supply rather than a reference one.
	 *
	 * @param productNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link java.util.Optional} object, empty when the component is not mapped
	 */
	private Optional<Double> servicesPerKg(NodeRef productNodeRef) {
		String code = (String) nodeService.getProperty(productNodeRef, PLMModel.PROP_ECOBALYSE_CODE);

		Optional<EcobalyseIngredient> ingredient = ecobalyseIngredientService.findByCode(code);

		return ingredient.isPresent() ? Optional.of(ingredient.get().totalEcosystemicServices()) : lifeCycleServices(productNodeRef);
	}

	/**
	 * <p>Ecosystemic services read from the LCA list of a component.</p>
	 *
	 * <p>A component that already carries complements, a semi-finished product formulated
	 * from its own components, is taken as such: its practices only cover the components
	 * documented by practices and would drop the ones mapped by a code. Otherwise the
	 * practices themselves switch the complements on, no qualifier has to be entered beside
	 * them.</p>
	 *
	 * @param productNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link java.util.Optional} object, empty when the component carries neither
	 */
	private Optional<Double> lifeCycleServices(NodeRef productNodeRef) {
		Map<String, Double> indicators = complementIndicators(productNodeRef);

		if (indicators.containsKey(COMPLEMENTS_LCA_CODE)) {
			return Optional.of(-indicators.get(COMPLEMENTS_LCA_CODE));
		}

		if (indicators.isEmpty()) {
			return Optional.empty();
		}

		double total = 0d;
		for (String practice : PRACTICES) {
			total += practiceValue(indicators, practice);
		}
		return Optional.of(total);
	}

	/**
	 * <p>Value of a practice, under its historical code or else under its biodiversity code.</p>
	 *
	 * @param indicators the values by indicator code
	 * @param practice the historical code of the practice
	 * @return the value, 0 when missing
	 */
	private double practiceValue(Map<String, Double> indicators, String practice) {
		Double value = indicators.get(practice);
		if ((value == null) && PRACTICE_ALIASES.containsKey(practice)) {
			value = indicators.get(PRACTICE_ALIASES.get(practice));
		}
		return value != null ? value : 0d;
	}

	/**
	 * <p>Whether an indicator code is read to compute the complements of a component.</p>
	 *
	 * @param code the indicator code, may be null
	 * @return a boolean
	 */
	private boolean isComplementIndicator(String code) {
		return (code != null) && (code.startsWith(PRACTICE_PREFIX) || COMPLEMENTS_LCA_CODE.equals(code) || PRACTICE_ALIASES.containsValue(code));
	}

	/**
	 * <p>Farming practices and complements of a component, read from its LCA list.</p>
	 *
	 * @param productNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return the values by indicator code, never null
	 */
	private Map<String, Double> complementIndicators(NodeRef productNodeRef) {
		Map<String, Double> values = new HashMap<>();

		ProductData component = (ProductData) alfrescoRepository.findOne(productNodeRef);
		if ((component == null) || (component.getLcaList() == null)) {
			return values;
		}

		for (LCAListDataItem line : component.getLcaList()) {
			if ((line.getLca() == null) || (line.getValue() == null)) {
				continue;
			}

			String code = (String) nodeService.getProperty(line.getLca(), PLMModel.PROP_LCA_CODE);
			if (isComplementIndicator(code)) {
				values.put(code, line.getValue());
			}
		}

		return values;
	}

	/**
	 * <p>Publishes the complements as a negative contribution of the LCA list.</p>
	 *
	 * <p>Every line of the complements code receives the value: a repository holding several
	 * indicators under that code must not leave a stale or zero line beside the computed one.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param complements the complements of the product, in points
	 */
	private void publishComplements(ProductData formulatedProduct, Double complements) {
		List<LCAListDataItem> items = findComplementsItems(formulatedProduct);

		if (items.isEmpty()) {
			Optional<LCAListDataItem> created = createComplementsItem(formulatedProduct);
			if (created.isEmpty()) {
				logger.debug("No " + COMPLEMENTS_LCA_CODE + " indicator in the repository, skipping the Ecobalyse complements");
				return;
			}
			items.add(created.get());
		}

		for (LCAListDataItem item : items) {
			item.setValue(-complements);
		}

		if (logger.isDebugEnabled()) {
			logger.debug("Ecobalyse complements of " + formulatedProduct.getName() + ": " + -complements);
		}
	}

	/**
	 * <p>findComplementsIndicator.</p>
	 *
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	private NodeRef findComplementsIndicator() {
		List<NodeRef> found = BeCPGQueryBuilder.createQuery().inDB().ofType(PLMModel.TYPE_LCA)
				.andPropEquals(PLMModel.PROP_LCA_CODE, COMPLEMENTS_LCA_CODE).list();

		return ((found == null) || found.isEmpty()) ? null : found.get(0);
	}

	/**
	 * <p>Lines of the LCA list whose indicator carries the complements code.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @return a mutable {@link java.util.List} object, empty when the list holds none
	 */
	private List<LCAListDataItem> findComplementsItems(ProductData formulatedProduct) {
		List<LCAListDataItem> items = new ArrayList<>();
		for (LCAListDataItem item : formulatedProduct.getLcaList()) {
			if ((item.getLca() != null)
					&& Objects.equals(COMPLEMENTS_LCA_CODE, nodeService.getProperty(item.getLca(), PLMModel.PROP_LCA_CODE))) {
				items.add(item);
			}
		}
		return items;
	}

	/**
	 * <p>Adds a complements line to the LCA list.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @return the new line, empty when the repository holds no complements indicator
	 */
	private Optional<LCAListDataItem> createComplementsItem(ProductData formulatedProduct) {
		NodeRef complementsLca = findComplementsIndicator();
		if (complementsLca == null) {
			return Optional.empty();
		}

		LCAListDataItem item = new LCAListDataItem();
		item.setLca(complementsLca);
		formulatedProduct.getLcaList().add(item);

		return Optional.of(item);
	}

}
