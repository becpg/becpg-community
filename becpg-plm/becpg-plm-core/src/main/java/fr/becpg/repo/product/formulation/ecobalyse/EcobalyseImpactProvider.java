/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.ecobalyse;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import fr.becpg.model.PLMModel;
import fr.becpg.repo.cache.BeCPGCacheService;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.productList.LCAListDataItem;
import fr.becpg.repo.product.formulation.lca.LCADatabaseService;
import fr.becpg.repo.product.formulation.lca.plugin.EcobalyseLCADatabasePlugin;

/**
 * Chooses the life cycle impacts a component brings to the formulation of its parent.
 *
 * <p>A component whose LCA list holds values keeps it. A component without one, or holding only
 * the empty or zero lines its template brings, mapped to the
 * Ecobalyse reference by {@code bcpg:ecobalyseCode}, takes the impacts of that ingredient from
 * the Ecobalyse database imported in the LCA folder, so changing the code changes the score of
 * the products using it. The code is resolved by alias, identifier or name.</p>
 *
 * @author matthieu
 */
public class EcobalyseImpactProvider {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(EcobalyseImpactProvider.class);

	/** Transaction cache remembering the codes already reported as missing */
	private static final String MISSING_CODES_CACHE = EcobalyseImpactProvider.class.getName() + ".missingCodes";

	private NodeService nodeService;

	private EcobalyseIngredientService ecobalyseIngredientService;

	private LCADatabaseService lcaDatabaseService;

	private BeCPGCacheService beCPGCacheService;

	/**
	 * <p>Setter for the field <code>beCPGCacheService</code>.</p>
	 *
	 * @param beCPGCacheService a {@link fr.becpg.repo.cache.BeCPGCacheService} object
	 */
	public void setBeCPGCacheService(BeCPGCacheService beCPGCacheService) {
		this.beCPGCacheService = beCPGCacheService;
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
	 * <p>Setter for the field <code>lcaDatabaseService</code>.</p>
	 *
	 * @param lcaDatabaseService a {@link fr.becpg.repo.product.formulation.lca.LCADatabaseService} object
	 */
	public void setLcaDatabaseService(LCADatabaseService lcaDatabaseService) {
		this.lcaDatabaseService = lcaDatabaseService;
	}

	/**
	 * <p>LCA list a component brings to the formulation.</p>
	 *
	 * @param component a {@link fr.becpg.repo.product.data.ProductData} object
	 * @return the entered list when it holds a value, else the Ecobalyse impacts of its code,
	 *         else the entered list as it is, possibly null or empty
	 */
	public List<LCAListDataItem> getLcaList(ProductData component) {
		List<LCAListDataItem> entered = component.getLcaList();

		if (hasEnteredValue(entered) || (component.getNodeRef() == null)) {
			return entered;
		}

		Optional<String> code = ecobalyseCode(component.getNodeRef());
		if (code.isEmpty()) {
			return entered;
		}

		List<LCAListDataItem> impacts = findImpacts(code.get());

		if (impacts.isEmpty()) {
			warnMissingCode(code.get(), component.getName());
			return entered;
		}

		if (logger.isDebugEnabled()) {
			logger.debug("Ecobalyse code " + code.get() + " of " + component.getName() + " brings " + impacts.size() + " impacts");
		}

		return impacts;
	}

	/**
	 * <p>Reports, once per code and per transaction, a code no Ecobalyse database entry
	 * matches, so a key mismatch between the code and the imported export shows in the logs.</p>
	 *
	 * @param code the Ecobalyse code of the component
	 * @param componentName the name of the component
	 */
	private void warnMissingCode(String code, String componentName) {
		beCPGCacheService.getFromTransactionCache(MISSING_CODES_CACHE, code, () -> {
			logger.warn("No Ecobalyse database entry matches the Ecobalyse code " + code + " of " + componentName
					+ ", the component brings no impact");
			return Boolean.TRUE;
		});
	}

	/**
	 * <p>Whether an LCA list was entered: the lines a template synchronizes carry no value, or
	 * zero once the component is saved or formulated, and must not hide the Ecobalyse code.</p>
	 *
	 * @param lcaList the LCA list of a component, may be null
	 * @return whether one of its lines holds a non-zero value
	 */
	private boolean hasEnteredValue(List<LCAListDataItem> lcaList) {
		if (lcaList == null) {
			return false;
		}
		for (LCAListDataItem line : lcaList) {
			if ((line.getValue() != null) && (line.getValue() != 0d)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * <p>ecobalyseCode.</p>
	 *
	 * @param productNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return the Ecobalyse code of the product, empty when blank
	 */
	private Optional<String> ecobalyseCode(NodeRef productNodeRef) {
		String code = (String) nodeService.getProperty(productNodeRef, PLMModel.PROP_ECOBALYSE_CODE);
		return ((code == null) || code.isBlank()) ? Optional.empty() : Optional.of(code.trim());
	}

	/**
	 * <p>Impacts of the first Ecobalyse database holding the ingredient.</p>
	 *
	 * @param code the Ecobalyse code of a component
	 * @return a {@link java.util.List} object, empty when no database holds it
	 */
	private List<LCAListDataItem> findImpacts(String code) {
		List<String> keys = lookupKeys(code);

		for (NodeRef databaseNodeRef : lcaDatabaseService.findDatabases(EcobalyseLCADatabasePlugin.METHOD)) {
			List<LCAListDataItem> impacts = lcaDatabaseService.findLCAList(databaseNodeRef, keys);
			if (!impacts.isEmpty()) {
				return impacts;
			}
		}

		return new ArrayList<>();
	}

	/**
	 * <p>Keys the ingredient may be known by in the database: the code as entered, then the
	 * identifier, the alias and the name of the ingredient it resolves to.</p>
	 *
	 * @param code the Ecobalyse code of a component
	 * @return the distinct keys, in order of preference
	 */
	List<String> lookupKeys(String code) {
		List<String> keys = new ArrayList<>();
		keys.add(code);

		Optional<EcobalyseIngredient> ingredient = ecobalyseIngredientService.findByCode(code);
		if (ingredient.isPresent()) {
			addKey(keys, ingredient.get().getId());
			addKey(keys, ingredient.get().getAlias());
			addKey(keys, ingredient.get().getName());
		}

		return keys;
	}

	/**
	 * <p>addKey.</p>
	 *
	 * @param keys the keys gathered so far
	 * @param key a candidate key, skipped when blank or already gathered
	 */
	private void addKey(List<String> keys, String key) {
		if ((key != null) && !key.isBlank() && !keys.contains(key)) {
			keys.add(key);
		}
	}

}
