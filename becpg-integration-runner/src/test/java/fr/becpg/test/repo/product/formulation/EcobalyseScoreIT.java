package fr.becpg.test.repo.product.formulation;

import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.ContentWriter;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.junit.Assert;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.PlmRepoConsts;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.RawMaterialData;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.LCAListDataItem;
import fr.becpg.repo.score.LcaScoreEngine;
import fr.becpg.repo.score.ScoreContext;
import fr.becpg.repo.score.ScoreDefinitionService;
import fr.becpg.repo.score.ScoreEngine;
import fr.becpg.repo.score.ScorePart;
import fr.becpg.repo.score.ScoreScale;
import fr.becpg.repo.score.data.RegulatoryScoreListDataItem;
import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.test.PLMBaseTestCase;

/**
 * Checks the whole Ecobalyse chain: the Ecobalyse code of a raw material whose LCA list only
 * holds the empty lines of its template brings the impacts of the imported Ecobalyse database
 * and the non-LCA complements of the bundled reference, and changing the code changes the
 * environmental cost of the product.
 *
 * <p>Like the cost list, the LCA list of a product only formulates the indicators it lists:
 * the product holds the empty climate change line its template would bring.</p>
 *
 * @author matthieu
 */
public class EcobalyseScoreIT extends PLMBaseTestCase {

	private static final double PRECISION = 0.001d;

	private static final String DEFINITION_CODE = "ECOBALYSE_IT";

	private static final String DEFINITION_VERSION = "1.0";

	private static final double MICROPOINTS = 1000000d;

	private static final String CLIMATE_CHANGE = "CLIMATE_CHANGE";

	private static final String COMPLEMENTS = "BIODIVERSITY_COMPLEMENTS";

	private static final String CLIMATE_CHANGE_UNIT = "kg CO2 eq";

	private static final String COMPLEMENTS_UNIT = "Pt";

	private static final double CLIMATE_CHANGE_NORMALIZATION = 7553.08d;

	private static final double CLIMATE_CHANGE_WEIGHT = 0.2106d;

	/** soft-wheat-fr of ecobalyse_ingredients_3_1.csv: hedges 2.43, plot size 3.67 */
	private static final String WHEAT_ALIAS = "soft-wheat-fr";

	private static final String WHEAT_ID = "38788025-a65e-4edf-a92f-aab0b89b0d61";

	private static final double WHEAT_CLIMATE_CHANGE = 0.5d;

	private static final double WHEAT_SERVICES = 2.43d + 3.67d;

	/** barley-whole-fr of ecobalyse_ingredients_3_1.csv: hedges 2.5, plot size 4.09 */
	private static final String BARLEY_ALIAS = "barley-whole-fr";

	private static final String BARLEY_ID = "00150a93-dea5-55d1-ba56-990d4fa43592";

	private static final double BARLEY_CLIMATE_CHANGE = 2.9d;

	private static final double BARLEY_SERVICES = 2.5d + 4.09d;

	/** An Ecobalyse impact export as EcobalyseLCADatabasePlugin reads it: id, name, ecs then the impact columns */
	private static final String DATABASE_CONTENT = String.join("\n", "id;name;ecs;cch",
			WHEAT_ID + ";Soft wheat FR;100;" + WHEAT_CLIMATE_CHANGE, BARLEY_ID + ";Whole barley FR;200;" + BARLEY_CLIMATE_CHANGE);

	private static final String LCA_DATABASES_PATH = "/app:company_home/cm:System/cm:" + PlmRepoConsts.PATH_LCA_DATABASES;

	@Autowired
	private ScoreDefinitionService scoreDefinitionService;

	/**
	 * Formulates a product from a raw material mapped to wheat, then to barley.
	 */
	@Test
	public void testEcobalyseCodeDrivesTheEnvironmentalCost() {
		NodeRef databaseNodeRef = inWriteTx(this::createEcobalyseDatabase);

		try {
			NodeRef definitionNodeRef = inWriteTx(this::getOrCreateDefinition);
			NodeRef rawMaterialNodeRef = inWriteTx(() -> createRawMaterial(WHEAT_ALIAS));
			NodeRef productNodeRef = inWriteTx(() -> createProduct(rawMaterialNodeRef, definitionNodeRef));

			ScoreContext wheatScore = formulateAndReadScore(productNodeRef, definitionNodeRef);
			assertScore(wheatScore, WHEAT_CLIMATE_CHANGE, WHEAT_SERVICES);
			assertClimateChange(productNodeRef, WHEAT_CLIMATE_CHANGE);

			inWriteTx(() -> {
				nodeService.setProperty(rawMaterialNodeRef, PLMModel.PROP_ECOBALYSE_CODE, BARLEY_ALIAS);
				return null;
			});

			ScoreContext barleyScore = formulateAndReadScore(productNodeRef, definitionNodeRef);
			assertScore(barleyScore, BARLEY_CLIMATE_CHANGE, BARLEY_SERVICES);
			assertClimateChange(productNodeRef, BARLEY_CLIMATE_CHANGE);
			Assert.assertNotEquals("Changing the Ecobalyse code must change the score", wheatScore.getValue(), barleyScore.getValue(), PRECISION);
		} finally {
			inWriteTx(() -> {
				nodeService.deleteNode(databaseNodeRef);
				return null;
			});
		}
	}

	/**
	 * <p>formulateAndReadScore.</p>
	 *
	 * @param productNodeRef the finished product
	 * @param definitionNodeRef the Ecobalyse definition
	 * @return the breakdown of the published score
	 */
	private ScoreContext formulateAndReadScore(NodeRef productNodeRef, NodeRef definitionNodeRef) {
		inWriteTx(() -> {
			productService.formulate(productNodeRef);
			return null;
		});

		return inReadTx(() -> {
			FinishedProductData product = (FinishedProductData) alfrescoRepository.findOne(productNodeRef);
			for (RegulatoryScoreListDataItem score : product.getRegulatoryScoreList()) {
				if (definitionNodeRef.equals(score.getScoreDef())) {
					Assert.assertNotNull("The Ecobalyse score should have been published", score.getDetails());
					return ScoreContext.parse(score.getDetails());
				}
			}
			throw new AssertionError("The product does not list the Ecobalyse score");
		});
	}

	/**
	 * <p>Checks the score is the impact of the ingredient minus its complements, stated as two steps.</p>
	 *
	 * @param context the breakdown of the score
	 * @param climateChange the climate change of the ingredient
	 * @param services the ecosystemic services of the ingredient
	 */
	private void assertScore(ScoreContext context, double climateChange, double services) {
		double impacts = (climateChange / CLIMATE_CHANGE_NORMALIZATION) * CLIMATE_CHANGE_WEIGHT * MICROPOINTS;

		Assert.assertEquals(impacts - services, context.getValue(), PRECISION);
		Assert.assertEquals(2, context.getSteps().size());
		assertStep(context.getSteps().get(0), LcaScoreEngine.IMPACTS_STEP, impacts);
		assertStep(context.getSteps().get(1), LcaScoreEngine.COMPLEMENTS_STEP, -services);
	}

	/**
	 * <p>assertStep.</p>
	 *
	 * @param step a step of the breakdown
	 * @param code the expected code
	 * @param contribution the expected contribution
	 */
	private void assertStep(ScorePart step, String code, double contribution) {
		Assert.assertEquals(code, step.getCode());
		Assert.assertEquals(contribution, step.getContribution(), PRECISION);
	}

	/**
	 * <p>Checks the impact of the Ecobalyse database reached the LCA list of the product.</p>
	 *
	 * @param productNodeRef the finished product
	 * @param expected the climate change of the ingredient, for one kilogram of product
	 */
	private void assertClimateChange(NodeRef productNodeRef, double expected) {
		inReadTx(() -> {
			ProductData product = (ProductData) alfrescoRepository.findOne(productNodeRef);
			for (LCAListDataItem line : product.getLcaList()) {
				if (CLIMATE_CHANGE.equals(nodeService.getProperty(line.getLca(), PLMModel.PROP_LCA_CODE))) {
					Assert.assertEquals(expected, line.getValue(), PRECISION);
					return null;
				}
			}
			throw new AssertionError("The product has no climate change line");
		});
	}

	/**
	 * <p>Drops the Ecobalyse impact export in the LCA database folder.</p>
	 *
	 * @return the database node
	 */
	private NodeRef createEcobalyseDatabase() {
		NodeRef folderNodeRef = BeCPGQueryBuilder.createQuery().inDB().selectNodeByPath(repositoryHelper.getCompanyHome(), LCA_DATABASES_PATH);
		Assert.assertNotNull("The LCA database folder is created by the PLM init", folderNodeRef);

		String fileName = "ecobalyse-it-" + System.nanoTime() + ".csv";
		Map<QName, Serializable> properties = new HashMap<>();
		properties.put(ContentModel.PROP_NAME, fileName);
		NodeRef databaseNodeRef = nodeService.createNode(folderNodeRef, ContentModel.ASSOC_CONTAINS,
				QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, fileName), ContentModel.TYPE_CONTENT, properties).getChildRef();

		ContentWriter writer = contentService.getWriter(databaseNodeRef, ContentModel.PROP_CONTENT, true);
		writer.setMimetype("text/csv");
		writer.setEncoding(StandardCharsets.UTF_8.name());
		writer.putContent(DATABASE_CONTENT);

		return databaseNodeRef;
	}

	/**
	 * <p>Creates the Ecobalyse definition aggregating the climate change and the complements.</p>
	 *
	 * @return the definition node
	 */
	private NodeRef getOrCreateDefinition() {
		NodeRef climateChange = getOrCreateIndicator(CLIMATE_CHANGE, CLIMATE_CHANGE_UNIT);
		NodeRef complements = getOrCreateIndicator(COMPLEMENTS, COMPLEMENTS_UNIT);

		Optional<ScoreDefinitionItem> existing = scoreDefinitionService.findByCode(DEFINITION_CODE, DEFINITION_VERSION);
		if (existing.isPresent()) {
			return existing.get().getNodeRef();
		}

		NodeRef definitionNodeRef = createDefinition();
		createCoefficient(definitionNodeRef, climateChange, CLIMATE_CHANGE_NORMALIZATION, CLIMATE_CHANGE_WEIGHT);
		createCoefficient(definitionNodeRef, complements, MICROPOINTS, 1d);

		scoreDefinitionService.clearCache();

		return definitionNodeRef;
	}

	/**
	 * <p>createDefinition.</p>
	 *
	 * @return the definition node
	 */
	private NodeRef createDefinition() {
		NodeRef listNodeRef = entitySystemService.getSystemEntityDataList(systemFolderNodeRef, PlmRepoConsts.PATH_SCORES,
				PlmRepoConsts.PATH_SCORE_DEFINITIONS);

		Map<QName, Serializable> properties = new HashMap<>();
		properties.put(ContentModel.PROP_NAME, DEFINITION_CODE + " " + DEFINITION_VERSION);
		properties.put(BeCPGModel.PROP_CHARACT_NAME, DEFINITION_CODE + " " + DEFINITION_VERSION);
		properties.put(PLMModel.PROP_SCORE_DEF_CODE, DEFINITION_CODE);
		properties.put(PLMModel.PROP_SCORE_DEF_VERSION, DEFINITION_VERSION);
		properties.put(PLMModel.PROP_SCORE_DEF_ENGINE, ScoreEngine.Lca.name());
		properties.put(PLMModel.PROP_SCORE_DEF_SCALE, ScoreScale.Numeric.name());
		properties.put(PLMModel.PROP_SCORE_DEF_SCALE_FACTOR, MICROPOINTS);

		return nodeService.createNode(listNodeRef, ContentModel.ASSOC_CONTAINS, ContentModel.ASSOC_CONTAINS, PLMModel.TYPE_SCORE_DEFINITION,
				properties).getChildRef();
	}

	/**
	 * <p>createCoefficient.</p>
	 *
	 * @param definitionNodeRef the definition
	 * @param lcaNodeRef the indicator
	 * @param normalization the normalization factor
	 * @param weight the weighting factor
	 */
	private void createCoefficient(NodeRef definitionNodeRef, NodeRef lcaNodeRef, double normalization, double weight) {
		NodeRef listNodeRef = entitySystemService.getSystemEntityDataList(systemFolderNodeRef, PlmRepoConsts.PATH_SCORES,
				PlmRepoConsts.PATH_SCORE_DEF_COEFFS);

		Map<QName, Serializable> properties = new HashMap<>();
		properties.put(PLMModel.PROP_SDCL_NORMALIZATION, normalization);
		properties.put(PLMModel.PROP_SDCL_PONDERATION, weight);

		NodeRef coefficientNodeRef = nodeService.createNode(listNodeRef, ContentModel.ASSOC_CONTAINS, ContentModel.ASSOC_CONTAINS,
				PLMModel.TYPE_SCORE_DEF_COEFF_LIST, properties).getChildRef();
		nodeService.createAssociation(coefficientNodeRef, definitionNodeRef, PLMModel.ASSOC_SDCL_SCORE_DEF);
		nodeService.createAssociation(coefficientNodeRef, lcaNodeRef, PLMModel.ASSOC_SDCL_LCA);
	}

	/**
	 * <p>Indicator holding a code, created when the repository has none. Its unit, which
	 * the formulation writes on the LCA lines, is a value of the LCA units list.</p>
	 *
	 * @param code the indicator code
	 * @param unit the unit of the indicator
	 * @return the indicator node
	 */
	private NodeRef getOrCreateIndicator(String code, String unit) {
		getOrCreateLcaUnit(unit);

		NodeRef indicatorNodeRef = findIndicator(code);
		if (indicatorNodeRef == null) {
			indicatorNodeRef = createIndicator(code);
		}
		if (nodeService.getProperty(indicatorNodeRef, PLMModel.PROP_LCAUNIT) == null) {
			nodeService.setProperty(indicatorNodeRef, PLMModel.PROP_LCAUNIT, unit);
		}
		return indicatorNodeRef;
	}

	/**
	 * <p>findIndicator.</p>
	 *
	 * @param code the indicator code
	 * @return the first indicator holding the code, null when none does
	 */
	private NodeRef findIndicator(String code) {
		List<NodeRef> existing = BeCPGQueryBuilder.createQuery().inDB().ofType(PLMModel.TYPE_LCA).andPropEquals(PLMModel.PROP_LCA_CODE, code)
				.list();
		return existing.isEmpty() ? null : existing.get(0);
	}

	/**
	 * <p>createIndicator.</p>
	 *
	 * @param code the indicator code
	 * @return the indicator node, without unit
	 */
	private NodeRef createIndicator(String code) {
		NodeRef charactsFolder = entitySystemService.getSystemEntity(systemFolderNodeRef, RepoConsts.PATH_CHARACTS);
		NodeRef lcaFolder = entitySystemService.getSystemEntityDataList(charactsFolder, PlmRepoConsts.PATH_LCA);

		Map<QName, Serializable> properties = new HashMap<>();
		properties.put(BeCPGModel.PROP_CHARACT_NAME, code);
		properties.put(PLMModel.PROP_LCA_CODE, code);

		return nodeService.createNode(lcaFolder, ContentModel.ASSOC_CONTAINS, QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, code),
				PLMModel.TYPE_LCA, properties).getChildRef();
	}

	/**
	 * <p>Adds a unit to the LCA units list when it does not hold it yet.</p>
	 *
	 * @param unit the unit
	 */
	private void getOrCreateLcaUnit(String unit) {
		NodeRef listsFolder = entitySystemService.getSystemEntity(systemFolderNodeRef, RepoConsts.PATH_LISTS);
		NodeRef unitsFolder = entitySystemService.getSystemEntityDataList(listsFolder, PlmRepoConsts.PATH_LCA_UNITS);

		for (NodeRef listValue : entityListDAO.getListItems(unitsFolder, BeCPGModel.TYPE_LIST_VALUE)) {
			if (unit.equals(nodeService.getProperty(listValue, BeCPGModel.PROP_LV_VALUE))) {
				return;
			}
		}

		Map<QName, Serializable> properties = new HashMap<>();
		properties.put(BeCPGModel.PROP_LV_VALUE, unit);
		nodeService.createNode(unitsFolder, ContentModel.ASSOC_CONTAINS, QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, unit),
				BeCPGModel.TYPE_LIST_VALUE, properties);
		beCPGCacheService.clearAllCaches();
	}

	/**
	 * <p>Creates a raw material mapped to an Ecobalyse ingredient, whose LCA list only holds
	 * the empty climate change line of the standard raw material template.</p>
	 *
	 * @param ecobalyseCode the alias of the ingredient
	 * @return the raw material node
	 */
	private NodeRef createRawMaterial(String ecobalyseCode) {
		RawMaterialData rawMaterial = new RawMaterialData();
		rawMaterial.setName("Ecobalyse raw material " + System.nanoTime());
		rawMaterial.setUnit(ProductUnit.kg);
		rawMaterial.setQty(1d);
		rawMaterial.setNetWeight(1d);
		rawMaterial.setLcaList(templateLcaList());

		NodeRef rawMaterialNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();

		Map<QName, Serializable> properties = new HashMap<>();
		properties.put(PLMModel.PROP_ECOBALYSE_CODE, ecobalyseCode);
		nodeService.addAspect(rawMaterialNodeRef, PLMModel.ASPECT_ECOBALYSE, properties);

		return rawMaterialNodeRef;
	}

	/**
	 * <p>Creates one kilogram of finished product made of one kilogram of the raw material,
	 * listing the Ecobalyse score and the climate change indicator for the formulation to fill.</p>
	 *
	 * @param rawMaterialNodeRef the raw material
	 * @param definitionNodeRef the Ecobalyse definition
	 * @return the finished product node
	 */
	private NodeRef createProduct(NodeRef rawMaterialNodeRef, NodeRef definitionNodeRef) {
		FinishedProductData product = new FinishedProductData();
		product.setName("Ecobalyse finished product " + System.nanoTime());
		product.setUnit(ProductUnit.kg);
		product.setQty(1d);
		product.setNetWeight(1d);
		product.withCompoList(new ArrayList<>(
				List.of(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withProduct(rawMaterialNodeRef))));
		product.setRegulatoryScoreList(new ArrayList<>(List.of(listing(definitionNodeRef))));
		product.setLcaList(templateLcaList());

		return alfrescoRepository.create(getTestFolderNodeRef(), product).getNodeRef();
	}

	/**
	 * <p>The climate change line a product template brings, without value.</p>
	 *
	 * @return a {@link java.util.List} object
	 */
	private List<LCAListDataItem> templateLcaList() {
		LCAListDataItem line = new LCAListDataItem();
		line.setLca(findIndicator(CLIMATE_CHANGE));
		return new ArrayList<>(List.of(line));
	}

	/**
	 * <p>A score line listing the definition, left empty for the formulation.</p>
	 *
	 * @param definitionNodeRef the definition
	 * @return a {@link fr.becpg.repo.score.data.RegulatoryScoreListDataItem} object
	 */
	private RegulatoryScoreListDataItem listing(NodeRef definitionNodeRef) {
		RegulatoryScoreListDataItem item = new RegulatoryScoreListDataItem();
		item.setScoreDef(definitionNodeRef);
		return item;
	}

}
