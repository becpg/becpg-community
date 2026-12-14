/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.util.List;
import java.util.Optional;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PackModel;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.formulation.PackagingElement;
import fr.becpg.repo.product.formulation.PackagingElementCollector;
import fr.becpg.repo.product.formulation.ecoscore.EcoScoreContext;
import fr.becpg.repo.product.formulation.score.PackagingMalusCalculator.MaterialReference;
import fr.becpg.repo.score.ScoreDefinitionService;
import fr.becpg.repo.score.data.ScoreDefinitionItem;

/**
 * Packaging malus of the Green-Score of a product. Only the primary packaging counts, what
 * the consumer receives. Its elements come from the packaging list of the product, or from
 * its material list when the packaging list describes none.
 *
 * @author matthieu
 */
@Service("greenScorePackagingMalus")
public class GreenScorePackagingMalus implements MaterialReference {

	private static final Log logger = LogFactory.getLog(GreenScorePackagingMalus.class);

	private final PackagingElementCollector packagingElementCollector;

	private final ScoreDefinitionService scoreDefinitionService;

	private final NodeService nodeService;

	/**
	 * <p>Constructor for GreenScorePackagingMalus.</p>
	 *
	 * @param packagingElementCollector lists the elements of a packaging
	 * @param scoreDefinitionService gives the thresholds of the Green-Score
	 * @param nodeService a {@link org.alfresco.service.cmr.repository.NodeService} object
	 */
	@Autowired
	public GreenScorePackagingMalus(PackagingElementCollector packagingElementCollector, ScoreDefinitionService scoreDefinitionService,
			@Qualifier("nodeService") NodeService nodeService) {
		this.packagingElementCollector = packagingElementCollector;
		this.scoreDefinitionService = scoreDefinitionService;
		this.nodeService = nodeService;
	}

	/**
	 * Computes the packaging malus of a product.
	 *
	 * @param product the product
	 * @param version the version of the Green-Score methodology
	 * @return the malus, from -15 to 0
	 */
	public int malusOf(ProductData product, String version) {
		List<PackagingElement> elements = primaryElementsOf(product);
		int malus = new PackagingMalusCalculator(tableOf(version), this).malusOf(elements);
		if (logger.isDebugEnabled()) {
			logger.debug("Packaging malus of " + product.getName() + ": " + malus + " for " + elements.size() + " primary element(s)");
		}
		return malus;
	}

	/** {@inheritDoc} */
	@Override
	public Integer scoreOf(NodeRef material) {
		return (Integer) nodeService.getProperty(material, PackModel.PROP_PM_ECOSCORE);
	}

	/** {@inheritDoc} */
	@Override
	public String codeOf(NodeRef material) {
		return (String) nodeService.getProperty(material, BeCPGModel.PROP_LV_CODE);
	}

	private List<PackagingElement> primaryElementsOf(ProductData product) {
		List<PackagingElement> elements = primaryOf(packagingElementCollector.elementsOf(product));
		if (elements.isEmpty()) {
			elements = primaryOf(packagingElementCollector.materialElementsOf(product));
		}
		return elements;
	}

	private List<PackagingElement> primaryOf(List<PackagingElement> elements) {
		return elements.stream().filter(PackagingElement::isPrimary).toList();
	}

	private PackagingScoreTable tableOf(String version) {
		Optional<ScoreDefinitionItem> definition = scoreDefinitionService.findByCode(EcoScoreContext.SCORE_CODE, version);
		return definition.map(PackagingScoreTable::of).orElseGet(PackagingScoreTable::empty);
	}
}
