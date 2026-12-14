package fr.becpg.test.repo.product.formulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Assert;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.RawMaterialData;
import fr.becpg.repo.product.data.SemiFinishedProductData;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.constraints.LabelingRuleType;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.IngListDataItem;
import fr.becpg.repo.product.data.productList.LabelingRuleListDataItem;
import fr.becpg.repo.sample.CharactTestHelper;
import fr.becpg.repo.sample.StandardChocolateEclairTestProduct;
import fr.becpg.test.repo.product.AbstractFinishedProductTest;

public class EvaporatingLabelingFormulationIT extends AbstractFinishedProductTest {

	@Autowired
	protected AssociationService associationService;

	@Test
	public void testEvaporatedRate() {
		final NodeRef finishedProductNodeRef = inWriteTx(() -> {

			StandardChocolateEclairTestProduct testProduct = new StandardChocolateEclairTestProduct.Builder()
					.withAlfrescoRepository(alfrescoRepository).withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(true)
					.withLabeling(true).withIngredients(true).build();

			return testProduct.createTestProduct().getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));

		checkILL(finishedProductNodeRef, labelingRuleList,
				"pâte à choux 45,5% (eau 32,5%, lait 6,5%, sucre 6,5%), crème pâtissière 36,4% (chocolat 9,1%, lait 7,3%, oeuf 7,3%, sucre 7,3%, farine 5,5%), nappage 18,2% (oeuf 7,3%, chocolat 5,5%, sucre 5,5%)",
				Locale.FRENCH);

		labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		checkILL(finishedProductNodeRef, labelingRuleList,
				"pâte à choux 45,5% (sucre 41,3%, lait 4,1%), crème pâtissière 36,4% (chocolat 9,1%, lait 7,3%, oeuf 7,3%, sucre 7,3%, farine 5,5%), nappage 18,2% (oeuf 7,3%, chocolat 5,5%, sucre 5,5%)",
				Locale.FRENCH);

	}

	@Test
	public void testDoNotPropagateYield() {
		final NodeRef finishedProductNodeRef = inWriteTx(() -> {

			StandardChocolateEclairTestProduct testProduct = new StandardChocolateEclairTestProduct.Builder()
					.withAlfrescoRepository(alfrescoRepository).withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(false)
					.withLabeling(false).withIngredients(true).build();
			testProduct.initCompoProduct();

			FinishedProductData biscuit = testProduct.createTestProduct();
			biscuit.setName("Crousti-Flow 💧🍪");
			biscuit.withQty(100d);

			SemiFinishedProductData bisCuiCui = SemiFinishedProductData.build().withName("BisCuiCui 🐦🐦🐦").withQty(80d).withUnit(ProductUnit.kg)
					.withCompoList(List.of(
							CompoListDataItem.build().withQtyUsed(15d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
									.withProduct(testProduct.getWaterNodeRef()),
							CompoListDataItem.build().withQtyUsed(20d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
									.withProduct(testProduct.getFlourNodeRef()),
							CompoListDataItem.build().withQtyUsed(50d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
									.withProduct(testProduct.getEggNodeRef()),
							CompoListDataItem.build().withQtyUsed(15d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
									.withProduct(testProduct.getSugarNodeRef())));

			NodeRef biscuicuiNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), bisCuiCui).getNodeRef();

			biscuit.withCompoList(List.of(
					CompoListDataItem.build().withQtyUsed(50d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
							.withProduct(testProduct.getWaterNodeRef()),
					CompoListDataItem.build().withQtyUsed(50d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
							.withProduct(biscuicuiNodeRef)));

			return alfrescoRepository.save(biscuit).getNodeRef();
		});

		Assert.assertNotNull(finishedProductNodeRef);

		checkILL(finishedProductNodeRef, new ArrayList<>(List.of(
				LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render),
				LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})").withLabelingRuleType(LabelingRuleType.Format),
				LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
						.withLabelingRuleType(LabelingRuleType.Prefs),
				LabelingRuleListDataItem.build().withName("doNotPropagateYield").withFormula("doNotPropagateYield=true")
						.withLabelingRuleType(LabelingRuleType.Prefs))),
				"eau 50%, oeuf 28,1%, farine 12,5%, sucre 9,4%", Locale.FRENCH);

		// Verify ingredient list quantities match labeling
		inReadTx(() -> {
			FinishedProductData formulatedProduct = (FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef);

			Assert.assertNotNull("Ingredient list should not be null", formulatedProduct.getIngList());
			Assert.assertEquals("Should have 4 ingredients", 4, formulatedProduct.getIngList().size());

			// Expected: eau 50%, oeuf 28.1%, farine 12.5%, sucre 9.4%
			Assert.assertEquals("Water qtyPercWithYield should be 50%", 50.0, formulatedProduct.getIngList().get(0).getQtyPercWithYield(), 0.1);
			Assert.assertEquals("Egg qtyPercWithYield should be 28.1%", 28.1, formulatedProduct.getIngList().get(1).getQtyPercWithYield(), 0.1);
			Assert.assertEquals("Flour qtyPercWithYield should be 12.5%", 12.5, formulatedProduct.getIngList().get(2).getQtyPercWithYield(), 0.1);
			Assert.assertEquals("Sugar qtyPercWithYield should be 9.4%", 9.4, formulatedProduct.getIngList().get(3).getQtyPercWithYield(), 0.1);

			return null;
		});

	}

	@Test
	public void testMonoLevelWithoutEvap() {
		final NodeRef finishedProductNodeRef = inWriteTx(() -> {

			StandardChocolateEclairTestProduct testProduct = new StandardChocolateEclairTestProduct.Builder()
					.withAlfrescoRepository(alfrescoRepository).withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(false)
					.withLabeling(false).withIngredients(true).build();
			testProduct.initCompoProduct();

			FinishedProductData biscuit = testProduct.createTestProduct();
			biscuit.setName("testMonoLevelWithoutEvap - BisCuiCui 🐦");
			biscuit.withQty(80d);

			biscuit.withCompoList(List.of(
					CompoListDataItem.build().withQtyUsed(50d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
							.withProduct(testProduct.getWaterNodeRef()),
					CompoListDataItem.build().withQtyUsed(40d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
							.withProduct(testProduct.getFlourNodeRef()),
					CompoListDataItem.build().withQtyUsed(10d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
							.withProduct(testProduct.getSugarNodeRef())));

			return alfrescoRepository.save(biscuit).getNodeRef();
		});

		Assert.assertNotNull(finishedProductNodeRef);

		checkILL(finishedProductNodeRef,
				new ArrayList<>(List.of(
						LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render),
						LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
								.withLabelingRuleType(LabelingRuleType.Format),
						LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
								.withLabelingRuleType(LabelingRuleType.Prefs))),
				"farine 50%, eau 37,5%, sucre 12,5%", Locale.FRENCH);

		// Verify ingredient list quantities match labeling
		inReadTx(() -> {
			FinishedProductData formulatedProduct = (FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef);

			Assert.assertNotNull("Ingredient list should not be null", formulatedProduct.getIngList());
			Assert.assertEquals("Should have 3 ingredients", 3, formulatedProduct.getIngList().size());

			// Expected: farine 50%, eau 37.5%, sucre 12.5%
			Assert.assertEquals("Water qtyPercWithYield should be 37.5%", 37.5, formulatedProduct.getIngList().get(0).getQtyPercWithYield(), 0.1);
			Assert.assertEquals("Flour qtyPercWithYield should be 50%", 50.0, formulatedProduct.getIngList().get(1).getQtyPercWithYield(), 0.1);
			Assert.assertEquals("Sugar qtyPercWithYield should be 12.5%", 12.5, formulatedProduct.getIngList().get(2).getQtyPercWithYield(), 0.1);

			return null;
		});

	}

	@Test
	public void testMonoLevelWithoutEvap2() {
		final NodeRef finishedProductNodeRef = inWriteTx(() -> {

			StandardChocolateEclairTestProduct testProduct = new StandardChocolateEclairTestProduct.Builder()
					.withAlfrescoRepository(alfrescoRepository).withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(false)
					.withLabeling(false).withIngredients(true).build();
			testProduct.initCompoProduct();

			FinishedProductData biscuit = testProduct.createTestProduct();
			biscuit.setName("testMonoLevelWithoutEvap2 - BisCuiCui 🐦");
			biscuit.withQty(80d);

			biscuit.withCompoList(List.of(
					CompoListDataItem.build().withQtyUsed(10d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
							.withProduct(testProduct.getWaterNodeRef()),
					CompoListDataItem.build().withQtyUsed(40d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
							.withProduct(testProduct.getFlourNodeRef()),
					CompoListDataItem.build().withQtyUsed(50d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
							.withProduct(testProduct.getSugarNodeRef())));

			return alfrescoRepository.save(biscuit).getNodeRef();
		});

		Assert.assertNotNull(finishedProductNodeRef);

		checkILL(finishedProductNodeRef,
				new ArrayList<>(List.of(
						LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render),
						LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
								.withLabelingRuleType(LabelingRuleType.Format),
						LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
								.withLabelingRuleType(LabelingRuleType.Prefs))),
				"sucre 62,5%, farine 50%", Locale.FRENCH);

		// Verify ingredient list quantities match labeling
		inReadTx(() -> {
			FinishedProductData formulatedProduct = (FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef);

			Assert.assertNotNull("Ingredient list should not be null", formulatedProduct.getIngList());
			Assert.assertEquals("Should have 3 ingredients", 3, formulatedProduct.getIngList().size());

			// Expected: sucre 62.5%, farine 50%
			Assert.assertEquals("Sugar qtyPercWithYield should be 62.5%", 62.5, formulatedProduct.getIngList().get(0).getQtyPercWithYield(), 0.1);
			Assert.assertEquals("Flour qtyPercWithYield should be 50%", 50.0, formulatedProduct.getIngList().get(1).getQtyPercWithYield(), 0.1);

			return null;
		});

	}

	@Test
	public void testMonoLevelWithoutEvap3() {
		final NodeRef finishedProductNodeRef = inWriteTx(() -> {

			StandardChocolateEclairTestProduct testProduct = new StandardChocolateEclairTestProduct.Builder()
					.withAlfrescoRepository(alfrescoRepository).withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(false)
					.withLabeling(false).withIngredients(true).build();
			testProduct.initCompoProduct();

			FinishedProductData biscuit = testProduct.createTestProduct();
			biscuit.setName("testMonoLevelWithoutEvap3 - BisCuiCui 🐦");
			biscuit.withQty(80d);

			biscuit.withCompoList(List.of(
					CompoListDataItem.build().withQtyUsed(50d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
							.withProduct(testProduct.getFlourNodeRef()),
					CompoListDataItem.build().withQtyUsed(50d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
							.withProduct(testProduct.getSugarNodeRef())));

			return alfrescoRepository.save(biscuit).getNodeRef();
		});

		Assert.assertNotNull(finishedProductNodeRef);

		checkILL(finishedProductNodeRef,
				new ArrayList<>(List.of(
						LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render),
						LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
								.withLabelingRuleType(LabelingRuleType.Format),
						LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
								.withLabelingRuleType(LabelingRuleType.Prefs))),
				"farine 62,5%, sucre 62,5%", Locale.FRENCH);

		// Verify ingredient list quantities match labeling
		inReadTx(() -> {
			FinishedProductData formulatedProduct = (FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef);

			Assert.assertNotNull("Ingredient list should not be null", formulatedProduct.getIngList());
			Assert.assertEquals("Should have 2 ingredients", 2, formulatedProduct.getIngList().size());

			// Expected: farine 62.5%, sucre 62.5%
			Assert.assertEquals("Flour qtyPercWithYield should be 62.5%", 62.5, formulatedProduct.getIngList().get(0).getQtyPercWithYield(), 0.1);
			Assert.assertEquals("Sugar qtyPercWithYield should be 62.5%", 62.5, formulatedProduct.getIngList().get(1).getQtyPercWithYield(), 0.1);

			return null;
		});

	}

	/**
	 * One level, three ingredients, the loss larger than the free water.
	 *
	 * Its expected label moved from "lait 54,2 %, oeuf 45,8 %" to "lait 53,6 %, oeuf 46,4 %" in
	 * c48a5812db, on an unchanged fixture and without a word in the commit message. Recomputed from
	 * the rule #21401 specifies, the values it holds now are the right ones :
	 *
	 * <pre>
	 * 100 kg in for 80 kg net : 20 kg lost, water 10 kg at 100 % absorbs 10, leaving 10 to share
	 * available water : egg 40 x 10 % = 4, milk 50 x 20 % = 10, total 14
	 * milk 50 - 10 x 10 / 14 = 42.857 -> 53.57 %
	 * egg  40 - 10 x  4 / 14 = 37.143 -> 46.43 %
	 * </pre>
	 *
	 * So that commit corrected the calculation rather than regressing it. Recorded here because
	 * nothing else recorded it, and the scenario that would have shown it was replaced in the same
	 * commit - see {@link #testEvaporationDistributedByAvailableWater()}.
	 */
	@Test
	public void testMonoLevelEvap() {

		StandardChocolateEclairTestProduct testProduct = new StandardChocolateEclairTestProduct.Builder().withAlfrescoRepository(alfrescoRepository)
				.withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(false).withLabeling(false).withIngredients(true)
				.build();

		inWriteTx(() -> {
			testProduct.initCompoProduct();
			return null;
		});

		try {
			final NodeRef finishedProductNodeRef = inWriteTx(() -> {

				FinishedProductData biscuit = testProduct.createTestProduct();
				biscuit.setName("testMonoLevelEvap - BisCuiCui 🐦");
				biscuit.withQty(80d);

				nodeService.setProperty(testProduct.getMilkNodeRef(), PLMModel.PROP_EVAPORATED_RATE, 20d);
				nodeService.setProperty(testProduct.getIngMilkNodeRef(), PLMModel.PROP_EVAPORATED_RATE, 20d);

				biscuit.withCompoList(List.of(
						CompoListDataItem.build().withQtyUsed(10d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
								.withProduct(testProduct.getWaterNodeRef()),
						CompoListDataItem.build().withQtyUsed(40d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
								.withProduct(testProduct.getEggNodeRef()),
						CompoListDataItem.build().withQtyUsed(50d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
								.withProduct(testProduct.getMilkNodeRef())));

				return alfrescoRepository.save(biscuit).getNodeRef();
			});

			Assert.assertNotNull(finishedProductNodeRef);

			checkILL(finishedProductNodeRef,
					new ArrayList<>(List.of(
							LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render),
							LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
									.withLabelingRuleType(LabelingRuleType.Format),
							LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
									.withLabelingRuleType(LabelingRuleType.Prefs))),
					"lait 53,6%, oeuf 46,4%", Locale.FRENCH);

			// Verify ingredient list quantities match labeling
			inReadTx(() -> {
				FinishedProductData formulatedProduct = (FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef);

				Assert.assertNotNull("Ingredient list should not be null", formulatedProduct.getIngList());
				Assert.assertEquals("Should have 3 ingredients", 3, formulatedProduct.getIngList().size());

				// Expected: lait 54.2%, oeuf 45.8%
				Assert.assertEquals("Milk qtyPercWithYield should be 53,6%",53.6, formulatedProduct.getIngList().get(0).getQtyPercWithYield(), 0.1);
				Assert.assertEquals("Egg qtyPercWithYield should be 46,4%", 46.4, formulatedProduct.getIngList().get(1).getQtyPercWithYield(), 0.1);

				return null;
			});
		} finally {
			// Revert properties
			inWriteTx(() -> {
				nodeService.setProperty(testProduct.getIngMilkNodeRef(), PLMModel.PROP_EVAPORATED_RATE, 80d);
				return null;
			});
		}

	}

	/**
	 * The scenario #21401 was opened on, restored.
	 *
	 * It was the only cover of "distribute the evaporation over the water each ingredient actually
	 * holds" until c48a5812db replaced its composition wholesale while keeping its name, so the case
	 * the ticket is named after stopped being tested. What makes it worth its own test is the
	 * ingredient holding no water at all : sugar must come out untouched while the loss is shared
	 * between the three that can supply it.
	 *
	 * 117.46 kg in for 70 kg net : the 47.46 kg lost exceed what any single ingredient can give.
	 *
	 * The expected label is not the one the test carried before it was replaced. Applying the rule
	 * #21401 specifies - the ingredients at 100 % are consumed first, the rest is shared over the
	 * water each one actually holds - gives sugar 71.43, egg 16.54, flour 12.03 :
	 *
	 * <pre>
	 * water 38.46 absorbs 38.46 of the 47.46 lost, leaving 9.00 to share
	 * available water : flour 9 x 13.5 % = 1.215, egg 20 x 88 % = 17.6, total 18.815
	 * flour 9 - 9.00 x 1.215 / 18.815 = 8.4188 -> 12.03 %
	 * egg  20 - 9.00 x 17.6  / 18.815 = 11.5812 -> 16.54 %
	 * sugar holds no water and stays at 50 -> 71.43 %
	 * </pre>
	 *
	 * The 17.4 / 11.1 this test asserted until c48a5812db were therefore wrong, and that commit fixed
	 * them without saying so - it replaced the scenario in the same move, so nothing recorded it.
	 */
	@Test
	public void testEvaporationDistributedByAvailableWater() {
		StandardChocolateEclairTestProduct testProduct = new StandardChocolateEclairTestProduct.Builder().withAlfrescoRepository(alfrescoRepository)
				.withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(false).withLabeling(false).withIngredients(true)
				.build();

		inWriteTx(() -> {
			testProduct.initCompoProduct();
			return null;
		});

		try {
			final NodeRef finishedProductNodeRef = inWriteTx(() -> {
				FinishedProductData product = testProduct.createTestProduct();
				product.setName("testEvaporationDistributedByAvailableWater - BisCuiCui");
				product.withQty(70d);

				nodeService.setProperty(testProduct.getFlourNodeRef(), PLMModel.PROP_EVAPORATED_RATE, 13.5d);
				nodeService.setProperty(testProduct.getEggNodeRef(), PLMModel.PROP_EVAPORATED_RATE, 88d);
				nodeService.setProperty(testProduct.getIngFlourNodeRef(), PLMModel.PROP_EVAPORATED_RATE, 13.5d);
				nodeService.setProperty(testProduct.getIngEggNodeRef(), PLMModel.PROP_EVAPORATED_RATE, 88d);

				product.withCompoList(List.of(
						CompoListDataItem.build().withQtyUsed(9d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
								.withProduct(testProduct.getFlourNodeRef()),
						CompoListDataItem.build().withQtyUsed(20d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
								.withProduct(testProduct.getEggNodeRef()),
						CompoListDataItem.build().withQtyUsed(50d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
								.withProduct(testProduct.getSugarNodeRef()),
						CompoListDataItem.build().withQtyUsed(38.46d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
								.withProduct(testProduct.getWaterNodeRef())));

				return alfrescoRepository.save(product).getNodeRef();
			});

			Assert.assertNotNull(finishedProductNodeRef);

			checkILL(finishedProductNodeRef,
					new ArrayList<>(List.of(
							LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render),
							LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
									.withLabelingRuleType(LabelingRuleType.Format),
							LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
									.withLabelingRuleType(LabelingRuleType.Prefs))),
					"sucre 71,4%, oeuf 16,5%, farine 12%", Locale.FRENCH);

			inReadTx(() -> {
				FinishedProductData formulatedProduct = (FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef);
				Assert.assertNotNull("Ingredient list should not be null", formulatedProduct.getIngList());

				// Sugar holds no water : the evaporation must leave it exactly where it was.
				IngListDataItem sugar = findIngByName(formulatedProduct.getIngList(), StandardChocolateEclairTestProduct.SUGAR_NAME);
				Assert.assertNotNull("Sugar missing from the ingredient list", sugar);
				Assert.assertEquals("Sugar holds no water and must not evaporate", 71.4d, sugar.getQtyPercWithYield(), 0.1d);
				return null;
			});
		} finally {
			inWriteTx(() -> {
				nodeService.setProperty(testProduct.getIngFlourNodeRef(), PLMModel.PROP_EVAPORATED_RATE, 0d);
				nodeService.setProperty(testProduct.getIngEggNodeRef(), PLMModel.PROP_EVAPORATED_RATE, 10d);
				return null;
			});
		}
	}

	/**
	 * Water evaporation distribution based on available water.
	 *
	 * This test reproduces the scenario where:
	 * - Ingredients have different evaporation rates
	 * - Some ingredients have less water available than what the proportional rate would require
	 * - The fix ensures evaporation is distributed based on available water, not just rates
	 *
	 * Its composition replaced the one #21401 was opened on, in c48a5812db ; that original scenario
	 * lives in {@link #testEvaporationDistributedByAvailableWater()}.
	 */
	@Test
	public void testEvaporationWithLimitedAvailableWater() {
		StandardChocolateEclairTestProduct testProduct = new StandardChocolateEclairTestProduct.Builder().withAlfrescoRepository(alfrescoRepository)
				.withNodeService(nodeService).withDestFolder(getTestFolderNodeRef()).withCompo(false).withLabeling(false).withIngredients(true)
				.build();

		inWriteTx(() -> {
			testProduct.initCompoProduct();
			return null;
		});

		try {
			final NodeRef finishedProductNodeRef = inWriteTx(() -> {
				FinishedProductData product = testProduct.createTestProduct();
				product.setName("testEvaporationWithLimitedAvailableWater - BisCuiCui 🐦");
				product.withQty(70d);

				// Set rates on raw materials
				nodeService.setProperty(testProduct.getMilkNodeRef(), PLMModel.PROP_EVAPORATED_RATE, 20d);
				nodeService.setProperty(testProduct.getIngMilkNodeRef(), PLMModel.PROP_EVAPORATED_RATE, 20d);

				product.withCompoList(List.of(
						CompoListDataItem.build().withQtyUsed(20d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
								.withProduct(testProduct.getFlourNodeRef()), 
						CompoListDataItem.build().withQtyUsed(32d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
								.withProduct(testProduct.getMilkNodeRef()),
						CompoListDataItem.build().withQtyUsed(5d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
								.withProduct(testProduct.getEggNodeRef()), 
						CompoListDataItem.build().withQtyUsed(15d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
								.withProduct(testProduct.getSugarNodeRef()), 
						CompoListDataItem.build().withQtyUsed(45d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
								.withProduct(testProduct.getWaterNodeRef())));
				

				return alfrescoRepository.save(product).getNodeRef();
			});

			Assert.assertNotNull(finishedProductNodeRef);

			// New expected label based on corrected scenario
			checkILL(finishedProductNodeRef,
					new ArrayList<>(List.of(
							LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render),
							LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
									.withLabelingRuleType(LabelingRuleType.Format),
							LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
									.withLabelingRuleType(LabelingRuleType.Prefs))),
					"lait 43,1%, farine 28,6%, sucre 21,4%, oeuf 6,9%", Locale.FRENCH);

			inReadTx(() -> {
				FinishedProductData formulatedProduct = (FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef);

				Assert.assertNotNull("Ingredient list should not be null", formulatedProduct.getIngList());
				Assert.assertEquals("Should have 5 ingredients", 5, formulatedProduct.getIngList().size());

				Assert.assertEquals("Milk qtyPercWithYield should be 43.1%", 43.1, formulatedProduct.getIngList().get(1).getQtyPercWithYield(), 0.1);
				Assert.assertEquals("Egg qtyPercWithYield should be 6.94%",6.94d, formulatedProduct.getIngList().get(4).getQtyPercWithYield(), 0.1);

				return null;
			});
		} finally {
			// Revert properties
			inWriteTx(() -> {
				nodeService.setProperty(testProduct.getIngMilkNodeRef(), PLMModel.PROP_EVAPORATED_RATE, 90d);
				return null;
			});
		}
	}

	/**
	 * Reproduces #34702: a composite ingredient ("Tomate purée") whose sub-ingredient ("Tomate")
	 * carries an evaporation rate, used in a product that also contains free water which fully
	 * evaporates. The sum of the top-level "Qty with yield" percentages must stay at 100 %.
	 */
	@Test
	public void testSubIngredientEvaporation() {

		final NodeRef finishedProductNodeRef = inWriteTx(() -> {

			NodeRef ingFlour = CharactTestHelper.getOrCreateIng(nodeService, "ING Flour 34702");
			NodeRef ingWater = CharactTestHelper.getOrCreateIng(nodeService, "ING Water 34702");
			NodeRef ingTomatoPuree = CharactTestHelper.getOrCreateIng(nodeService, "ING Tomato puree 34702");
			NodeRef ingTomato = CharactTestHelper.getOrCreateIng(nodeService, "ING Tomato 34702");

			// Free water fully evaporates; the tomato sub-ingredient partially evaporates
			nodeService.setProperty(ingWater, PLMModel.PROP_EVAPORATED_RATE, 100d);
			nodeService.setProperty(ingTomato, PLMModel.PROP_EVAPORATED_RATE, 50d);

			// Sub-product detailing "Tomato puree" -> "Tomato" (the evaporating child)
			RawMaterialData tomatoPureeSub = RawMaterialData.build().withName("RM Tomato puree sub 34702").withQty(100d)
					.withUnit(ProductUnit.kg).withIngList(List.of(buildIng(ingTomato, 100d)));
			NodeRef tomatoPureeSubNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), tomatoPureeSub).getNodeRef();

			RawMaterialData tomatoPuree = RawMaterialData.build().withName("RM Tomato puree 34702").withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(buildIng(ingTomatoPuree, 100d)));
			NodeRef tomatoPureeNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), tomatoPuree).getNodeRef();
			associationService.update(ingTomatoPuree, BeCPGModel.ASSOC_PARENT_ENTITY, List.of(tomatoPureeSubNodeRef));

			RawMaterialData flour = RawMaterialData.build().withName("RM Flour 34702").withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(buildIng(ingFlour, 100d)));
			NodeRef flourNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), flour).getNodeRef();

			RawMaterialData water = RawMaterialData.build().withName("RM Water 34702").withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(buildIng(ingWater, 100d)));
			NodeRef waterNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), water).getNodeRef();

			// Finished product: 100 kg in, 80 kg net -> yield 80 %, 20 kg evaporated
			// (15 kg free water + 5 kg from the tomato sub-ingredient)
			FinishedProductData fp = FinishedProductData.build().withName("FP Pizza 34702").withUnit(ProductUnit.kg).withQty(80d)
					.withCompoList(List.of(
							CompoListDataItem.build().withQtyUsed(40d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
									.withProduct(flourNodeRef),
							CompoListDataItem.build().withQtyUsed(45d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
									.withProduct(tomatoPureeNodeRef),
							CompoListDataItem.build().withQtyUsed(15d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
									.withProduct(waterNodeRef)));

			return alfrescoRepository.create(getTestFolderNodeRef(), fp).getNodeRef();
		});

		inWriteTx(() -> {
			productService.formulate(finishedProductNodeRef);
			return null;
		});

		inReadTx(() -> {
			FinishedProductData formulatedProduct = (FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef);
			List<IngListDataItem> ingList = formulatedProduct.getIngList();
			Assert.assertNotNull("Ingredient list should not be null", ingList);

			double topLevelWithYield = 0d;
			for (IngListDataItem item : ingList) {
				if ((item.getParent() == null) && (item.getQtyPercWithYield() != null)) {
					topLevelWithYield += item.getQtyPercWithYield();
				}
			}

			IngListDataItem tomatoPuree = findIngByName(ingList, "ING Tomato puree 34702");
			IngListDataItem tomato = findIngByName(ingList, "ING Tomato 34702");
			Assert.assertNotNull("Tomato puree ingredient missing", tomatoPuree);
			Assert.assertNotNull("Tomato sub-ingredient missing", tomato);
			Assert.assertNotNull("Tomato should be a child of Tomato puree", tomato.getParent());

			// 100 kg in, 80 kg net; 15 kg free water + 5 kg tomato water evaporate -> 40 kg flour, 40 kg tomato out of 80 kg
			Assert.assertEquals("Sum of top-level Qty with yield should be 100%", 100d, topLevelWithYield, 0.1);
			Assert.assertEquals("Tomato puree Qty with yield should be 50%", 50d, tomatoPuree.getQtyPercWithYield(), 0.2);
			Assert.assertEquals("Tomato (child) Qty with yield should be 50%", 50d, tomato.getQtyPercWithYield(), 0.2);
			Assert.assertEquals("Parent Qty with yield should equal the sum of its children", tomatoPuree.getQtyPercWithYield(),
					tomato.getQtyPercWithYield(), 0.1);
			return null;
		});
	}

	/**
	 * Reproduces #34702 on the real test-product shape: a composite ("Tomato puree") whose
	 * sub-ingredients are a mix of an evaporating one ("Tomato") and a NON-evaporating one ("Oil"),
	 * used in a product that also contains free water which fully evaporates. The sum of the
	 * top-level "Qty with yield" percentages must stay at 100 % (dev currently shows > 100 %).
	 */
	@Test
	public void testSubIngredientEvaporationMixedChildren() {

		final NodeRef finishedProductNodeRef = inWriteTx(() -> {

			NodeRef ingFlour = CharactTestHelper.getOrCreateIng(nodeService, "ING Flour 34702b");
			NodeRef ingWater = CharactTestHelper.getOrCreateIng(nodeService, "ING Water 34702b");
			NodeRef ingTomatoPuree = CharactTestHelper.getOrCreateIng(nodeService, "ING Tomato puree 34702b");
			NodeRef ingTomato = CharactTestHelper.getOrCreateIng(nodeService, "ING Tomato 34702b");
			NodeRef ingOil = CharactTestHelper.getOrCreateIng(nodeService, "ING Oil 34702b");

			// Free water fully evaporates; the tomato sub-ingredient partially evaporates; oil does not
			nodeService.setProperty(ingWater, PLMModel.PROP_EVAPORATED_RATE, 100d);
			nodeService.setProperty(ingTomato, PLMModel.PROP_EVAPORATED_RATE, 50d);

			// Sub-product detailing "Tomato puree" -> "Tomato" (evaporating) + "Oil" (non-evaporating)
			RawMaterialData tomatoPureeSub = RawMaterialData.build().withName("RM Tomato puree sub 34702b").withQty(100d)
					.withUnit(ProductUnit.kg).withIngList(List.of(buildIng(ingTomato, 90d), buildIng(ingOil, 10d)));
			NodeRef tomatoPureeSubNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), tomatoPureeSub).getNodeRef();

			RawMaterialData tomatoPuree = RawMaterialData.build().withName("RM Tomato puree 34702b").withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(buildIng(ingTomatoPuree, 100d)));
			NodeRef tomatoPureeNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), tomatoPuree).getNodeRef();
			associationService.update(ingTomatoPuree, BeCPGModel.ASSOC_PARENT_ENTITY, List.of(tomatoPureeSubNodeRef));

			RawMaterialData flour = RawMaterialData.build().withName("RM Flour 34702b").withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(buildIng(ingFlour, 100d)));
			NodeRef flourNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), flour).getNodeRef();

			RawMaterialData water = RawMaterialData.build().withName("RM Water 34702b").withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(buildIng(ingWater, 100d)));
			NodeRef waterNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), water).getNodeRef();

			FinishedProductData fp = FinishedProductData.build().withName("FP Pizza 34702b").withUnit(ProductUnit.kg).withQty(80d)
					.withCompoList(List.of(
							CompoListDataItem.build().withQtyUsed(40d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
									.withProduct(flourNodeRef),
							CompoListDataItem.build().withQtyUsed(45d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
									.withProduct(tomatoPureeNodeRef),
							CompoListDataItem.build().withQtyUsed(15d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
									.withProduct(waterNodeRef)));

			return alfrescoRepository.create(getTestFolderNodeRef(), fp).getNodeRef();
		});

		inWriteTx(() -> {
			productService.formulate(finishedProductNodeRef);
			return null;
		});

		inReadTx(() -> {
			FinishedProductData formulatedProduct = (FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef);
			List<IngListDataItem> ingList = formulatedProduct.getIngList();
			Assert.assertNotNull("Ingredient list should not be null", ingList);

			double topLevelWithYield = 0d;
			for (IngListDataItem item : ingList) {
				if ((item.getParent() == null) && (item.getQtyPercWithYield() != null)) {
					topLevelWithYield += item.getQtyPercWithYield();
				}
			}

			Assert.assertEquals("Sum of top-level Qty with yield should be 100%", 100d, topLevelWithYield, 0.1);
			return null;
		});
	}

	/**
	 * Reproduces #34702 exactly as seen on the customer test product: a composite whose
	 * sub-ingredient evaporates, in a product whose net quantity implies MORE evaporation than the
	 * evaporating ingredients can supply (free water + the small tomato share). Before the fix the
	 * unabsorbed evaporation budget was dropped, leaving the top-level "Qty with yield" sum above
	 * 100 %. It must now stay at 100 %.
	 *
	 * The sum lands on 100 % because the unabsorbed part stays on the water as a negative, which is
	 * the behaviour Kb_yield specifies. Flooring it at zero was tried and reverted : it forced a
	 * rescaling of every other line, moving ingredients that had not evaporated at all.
	 */
	@Test
	public void testSubIngredientEvaporationBudgetShortfall() {

		final NodeRef finishedProductNodeRef = inWriteTx(() -> {

			NodeRef ingFlour = CharactTestHelper.getOrCreateIng(nodeService, "ING Flour 34702c");
			NodeRef ingWater = CharactTestHelper.getOrCreateIng(nodeService, "ING Water 34702c");
			NodeRef ingTomatoPuree = CharactTestHelper.getOrCreateIng(nodeService, "ING Tomato puree 34702c");
			NodeRef ingTomato = CharactTestHelper.getOrCreateIng(nodeService, "ING Tomato 34702c");
			NodeRef ingOil = CharactTestHelper.getOrCreateIng(nodeService, "ING Oil 34702c");

			// Free water fully evaporates; tomato sub-ingredient only partially (small water share)
			nodeService.setProperty(ingWater, PLMModel.PROP_EVAPORATED_RATE, 100d);
			nodeService.setProperty(ingTomato, PLMModel.PROP_EVAPORATED_RATE, 20d);

			RawMaterialData tomatoPureeSub = RawMaterialData.build().withName("RM Tomato puree sub 34702c").withQty(100d)
					.withUnit(ProductUnit.kg).withIngList(List.of(buildIng(ingTomato, 90d), buildIng(ingOil, 10d)));
			NodeRef tomatoPureeSubNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), tomatoPureeSub).getNodeRef();

			RawMaterialData tomatoPuree = RawMaterialData.build().withName("RM Tomato puree 34702c").withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(buildIng(ingTomatoPuree, 100d)));
			NodeRef tomatoPureeNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), tomatoPuree).getNodeRef();
			associationService.update(ingTomatoPuree, BeCPGModel.ASSOC_PARENT_ENTITY, List.of(tomatoPureeSubNodeRef));

			RawMaterialData flour = RawMaterialData.build().withName("RM Flour 34702c").withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(buildIng(ingFlour, 100d)));
			NodeRef flourNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), flour).getNodeRef();

			RawMaterialData water = RawMaterialData.build().withName("RM Water 34702c").withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(buildIng(ingWater, 100d)));
			NodeRef waterNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), water).getNodeRef();

			// 100 kg in, net 90 kg -> yield 90 % (budget 10 kg) while only ~3.5 kg can actually evaporate
			FinishedProductData fp = FinishedProductData.build().withName("FP Pizza 34702c").withUnit(ProductUnit.kg).withQty(90d)
					.withCompoList(List.of(
							CompoListDataItem.build().withQtyUsed(85d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
									.withProduct(flourNodeRef),
							CompoListDataItem.build().withQtyUsed(14d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
									.withProduct(tomatoPureeNodeRef),
							CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
									.withProduct(waterNodeRef)));

			return alfrescoRepository.create(getTestFolderNodeRef(), fp).getNodeRef();
		});

		inWriteTx(() -> {
			productService.formulate(finishedProductNodeRef);
			return null;
		});

		inReadTx(() -> {
			FinishedProductData formulatedProduct = (FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef);
			List<IngListDataItem> ingList = formulatedProduct.getIngList();
			Assert.assertNotNull("Ingredient list should not be null", ingList);

			double topLevelWithYield = 0d;
			for (IngListDataItem item : ingList) {
				if ((item.getParent() == null) && (item.getQtyPercWithYield() != null)) {
					topLevelWithYield += item.getQtyPercWithYield();
				}
			}

			IngListDataItem tomatoPuree = findIngByName(ingList, "ING Tomato puree 34702c");
			IngListDataItem tomato = findIngByName(ingList, "ING Tomato 34702c");
			IngListDataItem oil = findIngByName(ingList, "ING Oil 34702c");
			Assert.assertNotNull("Tomato puree missing", tomatoPuree);
			Assert.assertNotNull("Tomato child missing", tomato);
			Assert.assertNotNull("Oil child missing", oil);

			// A negative quantity is expected here and is not a defect : a product losing more than its
			// evaporating ingredients can supply carries the difference as a debt on the water, to be
			// reabsorbed by a level above (Kb_yield). It is what keeps the sum below at 100 %.
			Assert.assertEquals("Sum of top-level Qty with yield should be 100%", 100d, topLevelWithYield, 0.1);
			Assert.assertEquals("Parent Qty with yield should equal the sum of its children", tomato.getQtyPercWithYield() + oil.getQtyPercWithYield(),
					tomatoPuree.getQtyPercWithYield(), 0.1);
			return null;
		});
	}

	private IngListDataItem findIngByName(List<IngListDataItem> ingList, String charactName) {
		for (IngListDataItem item : ingList) {
			if ((item.getIng() != null) && charactName.equals(nodeService.getProperty(item.getIng(), BeCPGModel.PROP_CHARACT_NAME))) {
				return item;
			}
		}
		return null;
	}

	/**
	 * Reproduces the remaining KO of #34702: sub-ingredients declared in depth inside the raw
	 * material list (parent "Tomato puree" 99 % detailed as "Tomato" 99 % + "Oil" 1 %, children
	 * expressed relative to their parent). The finished product percentages of the children must be
	 * rescaled by the parent percentage — not by the raw material share — so that the composite
	 * always equals the sum of its sub-ingredients, on both the plain and the "with yield" columns.
	 */
	@Test
	public void testDepthDeclaredSubIngredientRelativePercentages() {

		final NodeRef semiFinishedNodeRef = inWriteTx(() -> {

			NodeRef ingCheese = CharactTestHelper.getOrCreateIng(nodeService, "ING Cheese 34702d");
			NodeRef ingPreservative = CharactTestHelper.getOrCreateIng(nodeService, "ING Preservative 34702d");
			NodeRef ingTomatoPuree = CharactTestHelper.getOrCreateIng(nodeService, "ING Tomato puree 34702d");
			NodeRef ingTomato = CharactTestHelper.getOrCreateIng(nodeService, "ING Tomato 34702d");
			NodeRef ingOil = CharactTestHelper.getOrCreateIng(nodeService, "ING Oil 34702d");
			NodeRef ingFlavour = CharactTestHelper.getOrCreateIng(nodeService, "ING Flavour 34702d");
			NodeRef ingSalt = CharactTestHelper.getOrCreateIng(nodeService, "ING Salt 34702d");

			nodeService.setProperty(ingTomato, PLMModel.PROP_EVAPORATED_RATE, 50d);

			// Raw material declared like the customer product: children relative to their parent,
			// plus a label-only wrapper (0 %) whose child carries the real percentage
			IngListDataItem preservative = buildIng(ingPreservative, 1d);
			IngListDataItem puree = buildIng(ingTomatoPuree, 99d);
			IngListDataItem tomato = buildIng(ingTomato, 99d).withParent(puree);
			IngListDataItem oil = buildIng(ingOil, 1d).withParent(puree);
			IngListDataItem flavour = buildIng(ingFlavour, 0d);
			IngListDataItem salt = buildIng(ingSalt, 100d).withParent(flavour);
			RawMaterialData tomatoRM = RawMaterialData.build().withName("RM Tomato 34702d").withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(preservative, puree, tomato, oil, flavour, salt));
			NodeRef tomatoRMNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), tomatoRM).getNodeRef();

			RawMaterialData cheese = RawMaterialData.build().withName("RM Cheese 34702d").withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(buildIng(ingCheese, 100d)));
			NodeRef cheeseNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), cheese).getNodeRef();

			SemiFinishedProductData topping = SemiFinishedProductData.build().withName("SF Topping 34702d").withUnit(ProductUnit.kg)
					.withQty(148d)
					.withCompoList(List.of(
							CompoListDataItem.build().withQtyUsed(80d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
									.withProduct(cheeseNodeRef),
							CompoListDataItem.build().withQtyUsed(68d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
									.withProduct(tomatoRMNodeRef)));

			return alfrescoRepository.create(getTestFolderNodeRef(), topping).getNodeRef();
		});

		inWriteTx(() -> {
			productService.formulate(semiFinishedNodeRef);
			return null;
		});

		inReadTx(() -> {
			SemiFinishedProductData formulatedTopping = (SemiFinishedProductData) alfrescoRepository.findOne(semiFinishedNodeRef);
			List<IngListDataItem> ingList = formulatedTopping.getIngList();
			Assert.assertNotNull("Topping ingredient list should not be null", ingList);

			IngListDataItem puree = findIngByName(ingList, "ING Tomato puree 34702d");
			IngListDataItem tomato = findIngByName(ingList, "ING Tomato 34702d");
			IngListDataItem oil = findIngByName(ingList, "ING Oil 34702d");
			Assert.assertNotNull("Tomato puree missing in topping", puree);
			Assert.assertNotNull("Tomato child missing in topping", tomato);
			Assert.assertNotNull("Oil child missing in topping", oil);

			// RM share: 68/148 = 45.946 %; puree = 99 % of it, children relative to the puree
			Assert.assertEquals("Puree qtyPerc in topping", 45.4864864d, puree.getQtyPerc(), 0.05);
			Assert.assertEquals("Tomato child must be 99% of the puree", puree.getQtyPerc() * 0.99d, tomato.getQtyPerc(), 0.05);
			Assert.assertEquals("Oil child must be 1% of the puree", puree.getQtyPerc() * 0.01d, oil.getQtyPerc(), 0.05);
			Assert.assertEquals("Puree must equal the sum of its children", tomato.getQtyPerc() + oil.getQtyPerc(), puree.getQtyPerc(), 0.05);

			// Children of a 0 % wrapper keep their own percentage instead of being zeroed
			IngListDataItem salt = findIngByName(ingList, "ING Salt 34702d");
			Assert.assertNotNull("Salt child missing in topping", salt);
			Assert.assertEquals("Salt child of a 0% wrapper must keep the raw material share", 45.9459459d, salt.getQtyPerc(), 0.05);
			return null;
		});

		final NodeRef finishedProductNodeRef = inWriteTx(() -> {

			NodeRef ingFlour = CharactTestHelper.getOrCreateIng(nodeService, "ING Flour 34702d");
			NodeRef ingWater = CharactTestHelper.getOrCreateIng(nodeService, "ING Water 34702d");
			nodeService.setProperty(ingWater, PLMModel.PROP_EVAPORATED_RATE, 100d);

			RawMaterialData flour = RawMaterialData.build().withName("RM Flour 34702d").withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(buildIng(ingFlour, 100d)));
			NodeRef flourNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), flour).getNodeRef();

			RawMaterialData water = RawMaterialData.build().withName("RM Water 34702d").withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(buildIng(ingWater, 100d)));
			NodeRef waterNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), water).getNodeRef();

			// 100 kg in, 80 kg net: 15 kg free water + 5 kg from the tomato sub-ingredient evaporate
			FinishedProductData fp = FinishedProductData.build().withName("FP Pizza 34702d").withUnit(ProductUnit.kg).withQty(80d)
					.withCompoList(List.of(
							CompoListDataItem.build().withQtyUsed(40d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
									.withProduct(flourNodeRef),
							CompoListDataItem.build().withQtyUsed(45d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
									.withProduct(semiFinishedNodeRef),
							CompoListDataItem.build().withQtyUsed(15d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
									.withProduct(waterNodeRef)));

			return alfrescoRepository.create(getTestFolderNodeRef(), fp).getNodeRef();
		});

		inWriteTx(() -> {
			productService.formulate(finishedProductNodeRef);
			return null;
		});

		inReadTx(() -> {
			FinishedProductData formulatedProduct = (FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef);
			List<IngListDataItem> ingList = formulatedProduct.getIngList();
			Assert.assertNotNull("Ingredient list should not be null", ingList);

			IngListDataItem puree = findIngByName(ingList, "ING Tomato puree 34702d");
			IngListDataItem tomato = findIngByName(ingList, "ING Tomato 34702d");
			IngListDataItem oil = findIngByName(ingList, "ING Oil 34702d");
			Assert.assertNotNull("Tomato puree missing", puree);
			Assert.assertNotNull("Tomato child missing", tomato);
			Assert.assertNotNull("Oil child missing", oil);
			Assert.assertNotNull("Tomato should be a child of Tomato puree", tomato.getParent());

			double topLevelQtyPerc = 0d;
			double topLevelWithYield = 0d;
			for (IngListDataItem item : ingList) {
				if (item.getParent() == null) {
					if (item.getQtyPerc() != null) {
						topLevelQtyPerc += item.getQtyPerc();
					}
					if (item.getQtyPercWithYield() != null) {
						topLevelWithYield += item.getQtyPercWithYield();
					}
				}
			}

			// RM tomato share in FP: 45 * 68/148 / 100 = 20.6757 %; puree = 99 % of it
			Assert.assertEquals("Sum of top-level Quantity should be 100%", 100d, topLevelQtyPerc, 0.1);
			Assert.assertEquals("Puree qtyPerc", 20.4689189d, puree.getQtyPerc(), 0.05);
			Assert.assertEquals("Tomato child must be 99% of the puree", puree.getQtyPerc() * 0.99d, tomato.getQtyPerc(), 0.05);
			Assert.assertEquals("Oil child must be 1% of the puree", puree.getQtyPerc() * 0.01d, oil.getQtyPerc(), 0.05);
			Assert.assertEquals("Puree must equal the sum of its children", tomato.getQtyPerc() + oil.getQtyPerc(), puree.getQtyPerc(), 0.05);

			Assert.assertEquals("Sum of top-level Qty with yield should be 100%", 100d, topLevelWithYield, 0.1);
			Assert.assertEquals("Puree Qty with yield must equal the sum of its children",
					tomato.getQtyPercWithYield() + oil.getQtyPercWithYield(), puree.getQtyPercWithYield(), 0.1);

			// Children of a 0 % wrapper keep their own percentage instead of being zeroed
			IngListDataItem salt = findIngByName(ingList, "ING Salt 34702d");
			Assert.assertNotNull("Salt child missing", salt);
			Assert.assertEquals("Salt child of a 0% wrapper must keep the raw material share", 20.6756756d, salt.getQtyPerc(), 0.05);

			for (IngListDataItem item : ingList) {
				if (item.getQtyPercWithYield() != null) {
					Assert.assertTrue("No ingredient should have a negative Qty with yield (" + item.getQtyPercWithYield() + ")",
							item.getQtyPercWithYield() >= -0.0001d);
				}
			}
			return null;
		});
	}

	private IngListDataItem buildIng(NodeRef ingNodeRef, double qtyPerc) {
		IngListDataItem item = IngListDataItem.build().withQtyPerc(qtyPerc).withIngredient(ingNodeRef);
		item.setQtyPercWithYield(qtyPerc);
		return item;
	}

	private IngListDataItem buildIngWithoutQtyPerc(NodeRef ingNodeRef) {
		return IngListDataItem.build().withIngredient(ingNodeRef);
	}

	/**
	 * Reproduces the regressions reported on #34702: a composite ingredient whose sub-ingredients are
	 * only partially declared must keep its own "with yield" percentage. Aggregating the children
	 * emptied the column when no child carried a percentage, and under-evaluated the parent when only
	 * part of them did.
	 */
	@Test
	public void testPartiallyDeclaredCompositeKeepsItsOwnYield() {

		final NodeRef finishedProductNodeRef = inWriteTx(() -> {

			NodeRef ingTomatoPuree = CharactTestHelper.getOrCreateIng(nodeService, "ING Tomato puree 34702e");
			NodeRef ingTomato = CharactTestHelper.getOrCreateIng(nodeService, "ING Tomato 34702e");
			NodeRef ingStarch = CharactTestHelper.getOrCreateIng(nodeService, "ING Starch 34702e");
			NodeRef ingDextrose = CharactTestHelper.getOrCreateIng(nodeService, "ING Dextrose 34702e");
			NodeRef ingCheese = CharactTestHelper.getOrCreateIng(nodeService, "ING Cheese 34702e");
			NodeRef ingWater = CharactTestHelper.getOrCreateIng(nodeService, "ING Water 34702e");
			nodeService.setProperty(ingWater, PLMModel.PROP_EVAPORATED_RATE, 100d);

			// Composite detailed by a sub-ingredient without any percentage
			IngListDataItem puree = buildIng(ingTomatoPuree, 30d);
			IngListDataItem tomato = buildIngWithoutQtyPerc(ingTomato).withParent(puree);
			// Composite detailed by a single sub-ingredient covering only half of it
			IngListDataItem starch = buildIng(ingStarch, 20d);
			IngListDataItem dextrose = buildIng(ingDextrose, 50d).withParent(starch);
			IngListDataItem cheese = buildIng(ingCheese, 50d);

			RawMaterialData sauce = RawMaterialData.build().withName("RM Sauce 34702e").withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(puree, tomato, starch, dextrose, cheese));
			NodeRef sauceNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), sauce).getNodeRef();

			RawMaterialData water = RawMaterialData.build().withName("RM Water 34702e").withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(buildIng(ingWater, 100d)));
			NodeRef waterNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), water).getNodeRef();

			// 100 kg in, 80 kg net: the 20 kg lost come from the free water
			FinishedProductData fp = FinishedProductData.build().withName("FP Sauce 34702e").withUnit(ProductUnit.kg).withQty(80d)
					.withCompoList(List.of(
							CompoListDataItem.build().withQtyUsed(60d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
									.withProduct(sauceNodeRef),
							CompoListDataItem.build().withQtyUsed(40d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
									.withProduct(waterNodeRef)));

			return alfrescoRepository.create(getTestFolderNodeRef(), fp).getNodeRef();
		});

		inWriteTx(() -> {
			productService.formulate(finishedProductNodeRef);
			return null;
		});

		inReadTx(() -> {
			FinishedProductData formulatedProduct = (FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef);
			List<IngListDataItem> ingList = formulatedProduct.getIngList();
			Assert.assertNotNull("Ingredient list should not be null", ingList);

			IngListDataItem puree = findIngByName(ingList, "ING Tomato puree 34702e");
			IngListDataItem tomato = findIngByName(ingList, "ING Tomato 34702e");
			IngListDataItem starch = findIngByName(ingList, "ING Starch 34702e");
			IngListDataItem dextrose = findIngByName(ingList, "ING Dextrose 34702e");
			IngListDataItem cheese = findIngByName(ingList, "ING Cheese 34702e");
			Assert.assertNotNull("Tomato puree missing", puree);
			Assert.assertNotNull("Tomato child missing: the unquantified sub-ingredient case is not reproduced", tomato);
			Assert.assertNotNull("Starch missing", starch);
			Assert.assertNotNull("Dextrose missing", dextrose);
			Assert.assertNotNull("Cheese missing", cheese);
			Assert.assertNotNull("Tomato should be a child of Tomato puree", tomato.getParent());
			Assert.assertNotNull("Dextrose should be a child of Starch", dextrose.getParent());

			// RM share 60 % : puree 18 %, starch 12 %, dextrose 6 %, cheese 30 %, water 40 %
			Assert.assertEquals("Puree qtyPerc", 18d, puree.getQtyPerc(), 0.05);
			Assert.assertEquals("Starch qtyPerc", 12d, starch.getQtyPerc(), 0.05);
			Assert.assertEquals("Dextrose qtyPerc", 6d, dextrose.getQtyPerc(), 0.05);
			Assert.assertEquals("Cheese qtyPerc", 30d, cheese.getQtyPerc(), 0.05);

			Assert.assertNotNull("Composite detailed by a sub-ingredient without percentage must keep a Qty with yield",
					puree.getQtyPercWithYield());
			Assert.assertNotNull("Partially detailed composite must keep a Qty with yield", starch.getQtyPercWithYield());
			Assert.assertNotNull("Cheese Qty with yield should not be null", cheese.getQtyPercWithYield());

			// Nothing evaporates outside the free water, so the non-evaporating ingredients keep their
			// relative proportions on the "with yield" column
			Assert.assertEquals("Composite with an unquantified child must keep its own Qty with yield", 18d / 30d,
					puree.getQtyPercWithYield() / cheese.getQtyPercWithYield(), 0.01);
			Assert.assertEquals("Partially detailed composite must not be reduced to the sum of its children", 12d / 30d,
					starch.getQtyPercWithYield() / cheese.getQtyPercWithYield(), 0.01);

			double topLevelWithYield = 0d;
			for (IngListDataItem item : ingList) {
				if ((item.getParent() == null) && (item.getQtyPercWithYield() != null)) {
					topLevelWithYield += item.getQtyPercWithYield();
				}
			}
			Assert.assertEquals("Sum of top-level Qty with yield should be 100%", 100d, topLevelWithYield, 0.1);
			return null;
		});
	}

	/**
	 * Answers the methodology point of #34702: an evaporation rate may be carried by a composite
	 * ingredient and by one of its sub-ingredients at the same time. Once the composite is used in a
	 * recipe, it is the composite that loses water (a mozzarella, not the milk it contains): the
	 * parent rate must win and the result be identical to the parent-only declaration. The two rates
	 * differ on purpose, so that the child-only declaration would give another result.
	 */
	@Test
	public void testEvaporationRateOnBothParentAndChild() {

		final NodeRef parentOnlyNodeRef = buildEvaporatingCompositeProduct("34702p", EvaporationRatePlacement.PARENT);
		final NodeRef parentAndChildNodeRef = buildEvaporatingCompositeProduct("34702q", EvaporationRatePlacement.BOTH);

		inWriteTx(() -> {
			productService.formulate(parentOnlyNodeRef);
			productService.formulate(parentAndChildNodeRef);
			return null;
		});

		inReadTx(() -> {
			List<IngListDataItem> parentOnly = ((FinishedProductData) alfrescoRepository.findOne(parentOnlyNodeRef)).getIngList();
			List<IngListDataItem> parentAndChild = ((FinishedProductData) alfrescoRepository.findOne(parentAndChildNodeRef)).getIngList();
			Assert.assertNotNull("Parent-only ingredient list should not be null", parentOnly);
			Assert.assertNotNull("Parent and child ingredient list should not be null", parentAndChild);

			for (String ingName : List.of("ING Tomato puree", "ING Tomato", "ING Oil", "ING Cheese")) {
				IngListDataItem expected = findIngByName(parentOnly, ingName + " 34702p");
				IngListDataItem actual = findIngByName(parentAndChild, ingName + " 34702q");
				Assert.assertNotNull(ingName + " missing in the parent-only product", expected);
				Assert.assertNotNull(ingName + " missing in the parent and child product", actual);
				Assert.assertEquals(ingName + " qtyPerc must not depend on where the evaporation rate is entered", expected.getQtyPerc(),
						actual.getQtyPerc(), 0.05);
				Assert.assertNotNull(ingName + " Qty with yield should not be null", actual.getQtyPercWithYield());
				Assert.assertEquals(ingName + " Qty with yield must ignore the sub-ingredient rate under an evaporating composite",
						expected.getQtyPercWithYield(), actual.getQtyPercWithYield(), 0.1);
			}

			// 100 kg in, 95 kg net: the puree loses the 5 kg, its 99 / 1 make-up is kept
			IngListDataItem puree = findIngByName(parentAndChild, "ING Tomato puree 34702q");
			IngListDataItem tomato = findIngByName(parentAndChild, "ING Tomato 34702q");
			IngListDataItem oil = findIngByName(parentAndChild, "ING Oil 34702q");
			Assert.assertEquals("Puree loses the water", 36.84d, puree.getQtyPercWithYield(), 0.01);
			Assert.assertEquals("Tomato keeps its declared share of the puree", 36.47d, tomato.getQtyPercWithYield(), 0.01);
			Assert.assertEquals("Oil keeps its declared share of the puree", 0.37d, oil.getQtyPercWithYield(), 0.01);

			double topLevelWithYield = 0d;
			for (IngListDataItem item : parentAndChild) {
				if ((item.getParent() == null) && (item.getQtyPercWithYield() != null)) {
					topLevelWithYield += item.getQtyPercWithYield();
				}
			}
			Assert.assertEquals("Sum of top-level Qty with yield should be 100%", 100d, topLevelWithYield, 0.1);
			return null;
		});
	}

	private enum EvaporationRatePlacement {
		PARENT, BOTH
	}

	/**
	 * Builds a finished product whose tomato puree is detailed by a tomato, the puree carrying a 50 %
	 * evaporation rate and, optionally, the tomato a 10 % one.
	 *
	 * @param suffix the ingredient naming suffix, so each product owns its own characteristics
	 * @param placement where the evaporation rates are entered
	 * @return the created finished product node reference
	 */
	private NodeRef buildEvaporatingCompositeProduct(String suffix, EvaporationRatePlacement placement) {
		return inWriteTx(() -> {

			NodeRef ingTomatoPuree = CharactTestHelper.getOrCreateIng(nodeService, "ING Tomato puree " + suffix);
			NodeRef ingTomato = CharactTestHelper.getOrCreateIng(nodeService, "ING Tomato " + suffix);
			NodeRef ingOil = CharactTestHelper.getOrCreateIng(nodeService, "ING Oil " + suffix);
			NodeRef ingCheese = CharactTestHelper.getOrCreateIng(nodeService, "ING Cheese " + suffix);

			nodeService.setProperty(ingTomatoPuree, PLMModel.PROP_EVAPORATED_RATE, 50d);
			if (placement == EvaporationRatePlacement.BOTH) {
				nodeService.setProperty(ingTomato, PLMModel.PROP_EVAPORATED_RATE, 10d);
			}

			IngListDataItem puree = buildIng(ingTomatoPuree, 40d);
			IngListDataItem tomato = buildIng(ingTomato, 99d).withParent(puree);
			IngListDataItem oil = buildIng(ingOil, 1d).withParent(puree);
			IngListDataItem cheese = buildIng(ingCheese, 60d);

			RawMaterialData sauce = RawMaterialData.build().withName("RM Sauce " + suffix).withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(puree, tomato, oil, cheese));
			NodeRef sauceNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), sauce).getNodeRef();

			FinishedProductData fp = FinishedProductData.build().withName("FP Sauce " + suffix).withUnit(ProductUnit.kg).withQty(95d)
					.withCompoList(List.of(CompoListDataItem.build().withQtyUsed(100d).withUnit(ProductUnit.kg)
							.withDeclarationType(DeclarationType.Detail).withProduct(sauceNodeRef)));

			return alfrescoRepository.create(getTestFolderNodeRef(), fp).getNodeRef();
		});
	}

	/**
	 * #34702, retest of 2026-11-05 : under a composite ingredient without evaporation rate, the sub-ingredient
	 * carrying the rate loses the water on its own account, as it would at the top level, and the other
	 * sub-ingredients keep their quantity. The composite declared 60 % / 40 % therefore comes out 50 % / 50 %
	 * once the tomato lost its water. The recipe proportions are only kept under a composite carrying its own rate.
	 */
	@Test
	public void testEvaporationStaysOnTheEvaporatingSubIngredient() {

		final NodeRef finishedProductNodeRef = inWriteTx(() -> {

			NodeRef ingSauce = CharactTestHelper.getOrCreateIng(nodeService, "ING Sauce 34702g");
			NodeRef ingTomato = CharactTestHelper.getOrCreateIng(nodeService, "ING Tomato 34702g");
			NodeRef ingOil = CharactTestHelper.getOrCreateIng(nodeService, "ING Oil 34702g");

			nodeService.setProperty(ingTomato, PLMModel.PROP_EVAPORATED_RATE, 50d);

			IngListDataItem sauce = buildIng(ingSauce, 100d);
			IngListDataItem tomato = buildIng(ingTomato, 60d).withParent(sauce);
			IngListDataItem oil = buildIng(ingOil, 40d).withParent(sauce);

			RawMaterialData sauceRM = RawMaterialData.build().withName("RM Sauce 34702g").withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(sauce, tomato, oil));
			NodeRef sauceNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), sauceRM).getNodeRef();

			// 100 kg in, 80 kg net : the 20 kg lost come from the tomato, which can supply 60 * 50 % = 30 kg
			FinishedProductData fp = FinishedProductData.build().withName("FP Sauce 34702g").withUnit(ProductUnit.kg).withQty(80d)
					.withCompoList(List.of(CompoListDataItem.build().withQtyUsed(100d).withUnit(ProductUnit.kg)
							.withDeclarationType(DeclarationType.Detail).withProduct(sauceNodeRef)));

			return alfrescoRepository.create(getTestFolderNodeRef(), fp).getNodeRef();
		});

		inWriteTx(() -> {
			productService.formulate(finishedProductNodeRef);
			return null;
		});

		inReadTx(() -> {
			FinishedProductData formulatedProduct = (FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef);
			List<IngListDataItem> ingList = formulatedProduct.getIngList();
			Assert.assertNotNull("Ingredient list should not be null", ingList);

			IngListDataItem sauce = findIngByName(ingList, "ING Sauce 34702g");
			IngListDataItem tomato = findIngByName(ingList, "ING Tomato 34702g");
			IngListDataItem oil = findIngByName(ingList, "ING Oil 34702g");
			Assert.assertNotNull("Sauce ingredient missing", sauce);
			Assert.assertNotNull("Tomato sub-ingredient missing", tomato);
			Assert.assertNotNull("Oil sub-ingredient missing", oil);

			// 80 kg out : tomato 60 - 20 = 40 kg, oil 40 kg
			Assert.assertEquals("Sauce Qty with yield should be 100%", 100d, sauce.getQtyPercWithYield(), 0.1);
			Assert.assertEquals("Evaporating sub-ingredient must bear its own loss", 50d, tomato.getQtyPercWithYield(), 0.1);
			Assert.assertEquals("Non evaporating sub-ingredient must keep its quantity", 50d, oil.getQtyPercWithYield(), 0.1);
			Assert.assertEquals("Parent Qty with yield should equal the sum of its children",
					tomato.getQtyPercWithYield() + oil.getQtyPercWithYield(), sauce.getQtyPercWithYield(), 0.1);

			// The Quantity column is not affected by the evaporation
			Assert.assertEquals("Tomato qtyPerc", 60d, tomato.getQtyPerc(), 0.1);
			Assert.assertEquals("Oil qtyPerc", 40d, oil.getQtyPerc(), 0.1);
			return null;
		});
	}


	/**
	 * Reproduces #34489: with a product yield and a secondary yield, the ingredient list must give the
	 * same "with secondary yield" percentages as the label. The secondary yield applies after the
	 * product yield, so the water must lose the secondary evaporation on top of the water already lost
	 * to the product yield. Starting it again from its raw quantity left the column above 100 %, and
	 * the rescaling then shrank every other ingredient.
	 * <p>
	 * 100 kg in, 80 kg net (yield 80 %) then a secondary yield of 75 %: 60 kg remain, all the 40 kg
	 * lost come from the 46 kg of water.
	 */
	@Test
	public void testSecondaryYieldAfterProductYield() {

		final NodeRef finishedProductNodeRef = inWriteTx(() -> {

			NodeRef ingFlour = CharactTestHelper.getOrCreateIng(nodeService, "farine 34489");
			NodeRef ingWater = CharactTestHelper.getOrCreateIng(nodeService, "eau 34489");
			NodeRef ingChocolate = CharactTestHelper.getOrCreateIng(nodeService, "chocolat 34489");
			NodeRef ingCocoa = CharactTestHelper.getOrCreateIng(nodeService, "cacao 34489");
			NodeRef ingSugar = CharactTestHelper.getOrCreateIng(nodeService, "sucre 34489");

			nodeService.setProperty(ingWater, PLMModel.PROP_EVAPORATED_RATE, 100d);

			IngListDataItem chocolate = buildIng(ingChocolate, 100d);
			RawMaterialData chocolateRM = RawMaterialData.build().withName("RM Chocolate 34489").withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(chocolate, buildIng(ingCocoa, 62.5d).withParent(chocolate), buildIng(ingSugar, 37.5d).withParent(chocolate)));
			NodeRef chocolateNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), chocolateRM).getNodeRef();

			RawMaterialData flour = RawMaterialData.build().withName("RM Flour 34489").withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(buildIng(ingFlour, 100d)));
			NodeRef flourNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), flour).getNodeRef();

			RawMaterialData water = RawMaterialData.build().withName("RM Water 34489").withQty(100d).withUnit(ProductUnit.kg)
					.withIngList(List.of(buildIng(ingWater, 100d)));
			NodeRef waterNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), water).getNodeRef();
			// The label evaporates the components, the ingredient list the ingredients
			nodeService.setProperty(waterNodeRef, PLMModel.PROP_EVAPORATED_RATE, 100d);

			FinishedProductData fp = FinishedProductData.build().withName("FP Brownie 34489").withUnit(ProductUnit.kg).withQty(80d)
					.withCompoList(List.of(
							CompoListDataItem.build().withQtyUsed(30d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
									.withProduct(flourNodeRef),
							CompoListDataItem.build().withQtyUsed(24d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
									.withProduct(chocolateNodeRef),
							CompoListDataItem.build().withQtyUsed(46d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
									.withProduct(waterNodeRef)));
			fp.setSecondaryYield(75d);

			return alfrescoRepository.create(getTestFolderNodeRef(), fp).getNodeRef();
		});

		checkILL(finishedProductNodeRef, new ArrayList<>(List.of(
				LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render),
				LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})").withLabelingRuleType(LabelingRuleType.Format),
				LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true").withLabelingRuleType(LabelingRuleType.Prefs),
				LabelingRuleListDataItem.build().withName("Param2").withFormula("useSecondaryYield=true").withLabelingRuleType(LabelingRuleType.Prefs))),
				"farine 34489 50%, chocolat 34489 (cacao 34489 25%, sucre 34489 15%), RM Water 34489 10%", Locale.FRENCH);

		inReadTx(() -> {
			FinishedProductData formulatedProduct = (FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef);
			List<IngListDataItem> ingList = formulatedProduct.getIngList();

			Assert.assertEquals("Flour Qty with yield", 37.5d, findIngByName(ingList, "farine 34489").getQtyPercWithYield(), 0.1);
			Assert.assertEquals("Water Qty with yield", 32.5d, findIngByName(ingList, "eau 34489").getQtyPercWithYield(), 0.1);

			Assert.assertEquals("Flour Qty with secondary yield", 50d, findIngByName(ingList, "farine 34489").getQtyPercWithSecondaryYield(), 0.1);
			Assert.assertEquals("Chocolate Qty with secondary yield", 40d, findIngByName(ingList, "chocolat 34489").getQtyPercWithSecondaryYield(),
					0.1);
			Assert.assertEquals("Cocoa Qty with secondary yield", 25d, findIngByName(ingList, "cacao 34489").getQtyPercWithSecondaryYield(), 0.1);
			Assert.assertEquals("Sugar Qty with secondary yield", 15d, findIngByName(ingList, "sucre 34489").getQtyPercWithSecondaryYield(), 0.1);
			Assert.assertEquals("Water Qty with secondary yield", 10d, findIngByName(ingList, "eau 34489").getQtyPercWithSecondaryYield(), 0.1);
			return null;
		});
	}
	private static final String ING_LARDONS = "lardons 34702e";
	private static final String ING_MILK = "lait 34702e";
	private static final String ING_EGGS = "oeufs 34702e";
	private static final String ING_CREAM = "creme 34702e";
	private static final String ING_WATER = "eau 34702e";
	private static final String ING_TOMATO = "tomate 34702e";
	private static final String ING_CHEESE = "fromage 34702e";
	private static final String ING_OIL = "huile 34702e";
	private static final String QUICHE_MIX_WITHOUT_RATE = "appareil vide 34702e";
	private static final String QUICHE_MIX_RATE_80 = "appareil 80 34702e";
	private static final String QUICHE_MIX_RATE_0 = "appareil 0 34702e";
	private static final String SAUCE_WITHOUT_RATE = "sauce vide 34702e";
	private static final String PUREE_WITHOUT_RATE = "puree vide 34702e";

	/**
	 * #34702, retest of 2026-11-05 (PF98451): the quiche mix carries no evaporation rate, its milk, eggs and cream
	 * do. Each sub-ingredient evaporates for itself as if it were a top-level ingredient, the mix loses the sum of
	 * their losses, and the label gives the same percentages as the ingredient list.
	 * <pre>
	 * 1 kg in, 0.85 kg net : 15 lost over the available water lardons 15, milk 31.5, eggs 15.75, cream 8.4 = 70.65
	 * lardons 30 - 3.18 -> 31.55 %, milk 35 - 6.69 -> 33.31 %, eggs 21 - 3.34 -> 20.77 %, cream 14 - 1.78 -> 14.37 %
	 * mix 33.31 + 20.77 + 14.37 = 68.45 %
	 * </pre>
	 */
	@Test
	public void testCompositeWithoutRateLosesTheWaterOfItsSubIngredients() {
		NodeRef finishedProductNodeRef = inWriteTx(() -> createQuicheProduct(QUICHE_MIX_WITHOUT_RATE, null));

		formulate(finishedProductNodeRef);

		assertQtyPercWithYield(finishedProductNodeRef, new double[] { 68.45d, 33.31d, 20.77d, 14.37d, 31.55d }, QUICHE_MIX_WITHOUT_RATE, ING_MILK,
				ING_EGGS, ING_CREAM, ING_LARDONS);

		checkILL(finishedProductNodeRef, detailedLabelingRules(QUICHE_MIX_WITHOUT_RATE),
				"appareil vide 34702e 68,45% (lait 34702e 33,31%, oeufs 34702e 20,77%, creme 34702e 14,37%), lardons 34702e 31,55%",
				Locale.FRENCH);
	}

	/**
	 * #34702, retest of 2026-11-05 (PF98462): the sauce carries no rate and holds water. The water evaporates first,
	 * even as a sub-ingredient, and covers the whole loss : the tomato and the lardons keep their quantity.
	 * <pre>
	 * 1 kg in, 0.85 kg net : water 28 - 15 = 13 -> 15.29 %, tomato 42 -> 49.41 %, lardons 30 -> 35.29 %
	 * sauce 13 + 42 = 55 -> 64.71 %
	 * </pre>
	 */
	@Test
	public void testWaterOfCompositeWithoutRateEvaporatesFirst() {
		NodeRef finishedProductNodeRef = inWriteTx(this::createSauceProduct);

		formulate(finishedProductNodeRef);

		assertQtyPercWithYield(finishedProductNodeRef, new double[] { 64.71d, 49.41d, 15.29d, 35.29d }, SAUCE_WITHOUT_RATE, ING_TOMATO,
				ING_WATER, ING_LARDONS);

		checkILL(finishedProductNodeRef, detailedLabelingRules(SAUCE_WITHOUT_RATE),
				"sauce vide 34702e 64,71% (tomate 34702e 49,41%, eau 34702e 15,29%), lardons 34702e 35,29%", Locale.FRENCH);
	}

	/**
	 * #34702, retest of 2026-11-05 (PF98466): the puree carries no rate and is only partially declared (tomato
	 * 75 %, oil without percentage). The tomato loss is taken off the puree, which is shown on the label without
	 * its sub-ingredients.
	 * <pre>
	 * 1 kg in, 0.98 kg net : tomato 30 - 2 = 28 -> 28.57 %, puree 40 - 2 = 38 -> 38.78 %, cheese 60 -> 61.22 %
	 * </pre>
	 */
	@Test
	public void testPartiallyDeclaredCompositeWithoutRateLosesTheWaterOfItsSubIngredients() {
		NodeRef finishedProductNodeRef = inWriteTx(this::createPureeProduct);

		List<LabelingRuleListDataItem> labelingRules = labelingRulesWithYield();
		labelingRules.add(LabelingRuleListDataItem.build().withName("DoNotDetails").withLabelingRuleType(LabelingRuleType.DoNotDetails)
				.withComponents(List.of(inReadTx(() -> ing(PUREE_WITHOUT_RATE)))).withReplacements(null));
		formulate(finishedProductNodeRef);

		assertQtyPercWithYield(finishedProductNodeRef, new double[] { 61.22d, 38.78d, 28.57d }, ING_CHEESE, PUREE_WITHOUT_RATE, ING_TOMATO);

		checkILL(finishedProductNodeRef, labelingRules, "fromage 34702e 61,22%, puree vide 34702e 38,78%", Locale.FRENCH);
	}

	/**
	 * #34702, control validated on 2026-11-05 (PF98465): the rate of a composite prevails over the rates of its
	 * sub-ingredients, and its loss is spread over them by their recipe proportions.
	 */
	@Test
	public void testCompositeRatePrevailsOverItsSubIngredients() {
		NodeRef finishedProductNodeRef = inWriteTx(() -> createQuicheProduct(QUICHE_MIX_RATE_80, 80d));
		formulate(finishedProductNodeRef);

		assertQtyPercWithYield(finishedProductNodeRef, new double[] { 68.43d, 34.22d, 20.53d, 13.69d, 31.57d }, QUICHE_MIX_RATE_80, ING_MILK,
				ING_EGGS, ING_CREAM, ING_LARDONS);

		checkILL(finishedProductNodeRef, detailedLabelingRules(QUICHE_MIX_RATE_80),
				"appareil 80 34702e 68,43% (lait 34702e 34,22%, oeufs 34702e 20,53%, creme 34702e 13,69%), lardons 34702e 31,57%",
				Locale.FRENCH);
	}

	/**
	 * #34702, control validated on 2026-11-05 (PF98453): a composite at 0 % blocks the evaporation of its
	 * sub-ingredients, the lardons take the whole loss.
	 */
	@Test
	public void testCompositeAtZeroRateBlocksItsSubIngredients() {
		NodeRef finishedProductNodeRef = inWriteTx(() -> createQuicheProduct(QUICHE_MIX_RATE_0, 0d));
		formulate(finishedProductNodeRef);

		assertQtyPercWithYield(finishedProductNodeRef, new double[] { 82.35d, 41.18d, 24.71d, 16.47d, 17.65d }, QUICHE_MIX_RATE_0, ING_MILK,
				ING_EGGS, ING_CREAM, ING_LARDONS);

		checkILL(finishedProductNodeRef, detailedLabelingRules(QUICHE_MIX_RATE_0),
				"appareil 0 34702e 82,35% (lait 34702e 41,18%, oeufs 34702e 24,71%, creme 34702e 16,47%), lardons 34702e 17,65%",
				Locale.FRENCH);
	}

	/**
	 * Builds the quiche of the #34702 retests : lardons 30 % and a quiche mix of 70 % made of milk 35 %, eggs 21 %
	 * and cream 14 % of the product, sub-ingredients being declared as percentages of their parent.
	 */
	private NodeRef createQuicheProduct(String mixName, Double mixRate) {
		NodeRef mix = ing(mixName);
		nodeService.setProperty(mix, PLMModel.PROP_EVAPORATED_RATE, mixRate);
		IngListDataItem quicheMix = buildIng(mix, 70d);
		List<IngListDataItem> ingList = List.of(buildIng(ingWithRate(ING_LARDONS, 50d), 30d), quicheMix,
				buildIng(ingWithRate(ING_MILK, 90d), 50d).withParent(quicheMix), buildIng(ingWithRate(ING_EGGS, 75d), 30d).withParent(quicheMix),
				buildIng(ingWithRate(ING_CREAM, 60d), 20d).withParent(quicheMix));
		return createFinishedProduct(mixName, ingList, 0.85d);
	}

	private NodeRef createSauceProduct() {
		NodeRef water = ing(ING_WATER);
		if (!nodeService.hasAspect(water, PLMModel.ASPECT_WATER)) {
			nodeService.addAspect(water, PLMModel.ASPECT_WATER, null);
		}
		IngListDataItem sauce = buildIng(ing(SAUCE_WITHOUT_RATE), 70d);
		List<IngListDataItem> ingList = List.of(sauce, buildIng(water, 40d).withParent(sauce),
				buildIng(ingWithRate(ING_TOMATO, 10d), 60d).withParent(sauce), buildIng(ingWithRate(ING_LARDONS, 50d), 30d));
		return createFinishedProduct(SAUCE_WITHOUT_RATE, ingList, 0.85d);
	}

	private NodeRef createPureeProduct() {
		IngListDataItem puree = buildIng(ing(PUREE_WITHOUT_RATE), 40d);
		List<IngListDataItem> ingList = List.of(buildIng(ing(ING_CHEESE), 60d), puree, buildIng(ingWithRate(ING_TOMATO, 10d), 75d).withParent(puree),
				buildIngWithoutQtyPerc(ing(ING_OIL)).withParent(puree));
		return createFinishedProduct(PUREE_WITHOUT_RATE, ingList, 0.98d);
	}

	/**
	 * #34702 : a sub-ingredient not declared on the label still loses its own water, and only its own : the sauce
	 * holds 28 % of hidden water out of which 15 evaporate, the lardons keep their quantity.
	 * <pre>
	 * 1 kg in, 0.85 kg net : sauce 70 - 15 = 55 -> 64.71 %, lardons 30 -> 35.29 %
	 * </pre>
	 */
	@Test
	public void testHiddenSubIngredientLosesOnlyItsOwnWater() {
		NodeRef finishedProductNodeRef = inWriteTx(this::createSauceProduct);

		List<LabelingRuleListDataItem> labelingRules = detailedLabelingRules(SAUCE_WITHOUT_RATE);
		labelingRules.add(LabelingRuleListDataItem.build().withName("Hide water").withLabelingRuleType(LabelingRuleType.DoNotDeclare)
				.withComponents(List.of(inReadTx(() -> ing(ING_WATER)))).withReplacements(null));

		checkILL(finishedProductNodeRef, labelingRules, "sauce vide 34702e 64,71% (tomate 34702e 49,41%), lardons 34702e 35,29%", Locale.FRENCH);
	}

	private static final String ING_FLOUR_39057 = "farine 39057";
	private static final String ING_WATER_39057 = "eau 39057";
	private static final String ING_BRINE_39057 = "saumure 39057";
	private static final String ING_SUGAR_39057 = "sucre 39057";
	private static final double COOKING_YIELD = 91.81d;
	private static final double NO_YIELD_LOSS = 100d;

	/**
	 * #39057 : the yield of a composition line whose component holds no water is a loss of water all the same.
	 * It is taken from the water of the recipe, so that a yield set on every line gives the percentages of the
	 * same yield set on the product, and the label gives the percentages of the ingredient list.
	 * <pre>
	 * dough 99 kg at 91.81 % -> 107.83 kg in (flour 65.35, water 42.48), sugar 1 kg at 91.81 % -> 1.089 kg in
	 * 100 kg out : flour 65.35 %, sugar 1.09 %, water 42.48 - 8.83 (dough) - 0.09 (sugar) = 33.56 %
	 * </pre>
	 */
	@Test
	public void testYieldLossOfLineWithoutWaterIsTakenFromRecipeWater() {
		NodeRef lineYieldProduct = inWriteTx(() -> createDoughAndSugarProduct("lignes", new double[] { COOKING_YIELD, COOKING_YIELD }, 100d));
		NodeRef productYieldProduct = inWriteTx(() -> createDoughAndSugarProduct("produit", new double[] { NO_YIELD_LOSS, NO_YIELD_LOSS }, COOKING_YIELD));

		formulate(lineYieldProduct);
		formulate(productYieldProduct);

		double[] expectedPercs = { 65.35d, 33.56d, 1.09d };
		assertQtyPercWithYield(lineYieldProduct, expectedPercs, ING_FLOUR_39057, ING_WATER_39057, ING_SUGAR_39057);
		assertQtyPercWithYield(productYieldProduct, expectedPercs, ING_FLOUR_39057, ING_WATER_39057, ING_SUGAR_39057);

		checkILL(lineYieldProduct, labelingRulesWithYield(), "farine 39057 65,35%, eau 39057 33,56%, sucre 39057 1,09%", Locale.FRENCH);
	}

	/**
	 * #39057 : a line added after cooking keeps its quantity. The quantity of a line carrying a yield is the
	 * quantity obtained after this yield, so the sugar added to the cooked dough stays at 1 kg in 100 kg.
	 * <pre>
	 * dough 99 kg at 91.81 % -> 107.83 kg in (flour 65.35, water 42.48), sugar 1 kg without yield
	 * 100 kg out : flour 65.35 %, water 42.48 - 8.83 = 33.65 %, sugar 1 %
	 * </pre>
	 */
	@Test
	public void testLineWithoutYieldKeepsItsQuantityNextToCookedLine() {
		NodeRef finishedProductNodeRef = inWriteTx(() -> createDoughAndSugarProduct("mixte", new double[] { COOKING_YIELD, NO_YIELD_LOSS }, 100d));

		formulate(finishedProductNodeRef);

		assertQtyPercWithYield(finishedProductNodeRef, new double[] { 65.35d, 33.65d, 1d }, ING_FLOUR_39057, ING_WATER_39057, ING_SUGAR_39057);
	}

	/**
	 * #39057 : the yield loss of a line is taken once, whatever the number of water ingredients of its component.
	 * It is shared between them by their quantity.
	 * <pre>
	 * 100 kg at 90 % -> 111.11 kg in : flour 66.67, water 33.33, brine 11.11, 11.11 lost
	 * water 33.33 - 8.33 = 25 %, brine 11.11 - 2.78 = 8.33 %, flour 66.67 %
	 * </pre>
	 */
	@Test
	public void testYieldLossOfLineIsSharedBetweenItsWaterIngredients() {
		NodeRef finishedProductNodeRef = inWriteTx(() -> {
			List<IngListDataItem> ingList = List.of(buildIng(ing(ING_FLOUR_39057), 60d), buildIng(water39057(), 30d),
					buildIng(ingWithRate(ING_BRINE_39057, 100d), 10d));
			NodeRef rawMaterialNodeRef = createRawMaterial("MP saumure 39057", ingList);
			return createProductWithYieldLines("PF saumure 39057", 100d, yieldLine(rawMaterialNodeRef, 100d, 90d));
		});

		formulate(finishedProductNodeRef);

		assertQtyPercWithYield(finishedProductNodeRef, new double[] { 66.67d, 25d, 8.33d }, ING_FLOUR_39057, ING_WATER_39057, ING_BRINE_39057);
	}

	/**
	 * Builds the recipe of #39057 : 99 kg of cooked dough (flour 60, water 39) and 1 kg of sugar.
	 *
	 * @param name the suffix of the product name
	 * @param lineYields the yield of the dough line, then of the sugar line
	 * @param netQty the net quantity of the product, below the 100 kg of the lines when the product is cooked
	 */
	private NodeRef createDoughAndSugarProduct(String name, double[] lineYields, double netQty) {
		NodeRef dough = createRawMaterial("MP pate 39057 " + name,
				List.of(buildIng(ing(ING_FLOUR_39057), 6000d / 99d), buildIng(water39057(), 3900d / 99d)));
		NodeRef sugar = createRawMaterial("MP sucre 39057 " + name, List.of(buildIng(ing(ING_SUGAR_39057), 100d)));
		return createProductWithYieldLines("PF 39057 " + name, netQty, yieldLine(dough, 99d, lineYields[0]), yieldLine(sugar, 1d, lineYields[1]));
	}

	private NodeRef water39057() {
		NodeRef water = ing(ING_WATER_39057);
		if (!nodeService.hasAspect(water, PLMModel.ASPECT_WATER)) {
			nodeService.addAspect(water, PLMModel.ASPECT_WATER, null);
		}
		return water;
	}

	private NodeRef createRawMaterial(String name, List<IngListDataItem> ingList) {
		RawMaterialData rawMaterial = RawMaterialData.build().withName(name).withQty(1d).withUnit(ProductUnit.kg).withIngList(ingList);
		return alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();
	}

	private CompoListDataItem yieldLine(NodeRef productNodeRef, double qtyUsed, double yieldPerc) {
		return CompoListDataItem.build().withQtyUsed(qtyUsed).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
				.withProduct(productNodeRef).withYieldPerc(yieldPerc);
	}

	private NodeRef createProductWithYieldLines(String name, double netQty, CompoListDataItem... lines) {
		FinishedProductData finishedProduct = FinishedProductData.build().withName(name).withUnit(ProductUnit.kg).withQty(netQty)
				.withCompoList(List.of(lines));
		return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
	}

	private NodeRef createFinishedProduct(String name, List<IngListDataItem> ingList, double netQty) {
		RawMaterialData rawMaterial = RawMaterialData.build().withName("MP " + name).withQty(1d).withUnit(ProductUnit.kg).withIngList(ingList);
		NodeRef rawMaterialNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();
		FinishedProductData finishedProduct = FinishedProductData.build().withName("PF " + name).withUnit(ProductUnit.kg).withQty(netQty)
				.withCompoList(List.of(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
						.withProduct(rawMaterialNodeRef)));
		return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
	}

	private void formulate(NodeRef productNodeRef) {
		inWriteTx(() -> {
			productService.formulate(productNodeRef);
			return null;
		});
	}

	private NodeRef ing(String name) {
		return CharactTestHelper.getOrCreateIng(nodeService, name);
	}

	private NodeRef ingWithRate(String name, double rate) {
		NodeRef ingNodeRef = ing(name);
		nodeService.setProperty(ingNodeRef, PLMModel.PROP_EVAPORATED_RATE, rate);
		return ingNodeRef;
	}

	private List<LabelingRuleListDataItem> labelingRulesWithYield() {
		return new ArrayList<>(List.of(
				LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render),
				LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.##%} ({2})").withLabelingRuleType(LabelingRuleType.Format),
				LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true").withLabelingRuleType(LabelingRuleType.Prefs),
				LabelingRuleListDataItem.build().withName("Param2").withFormula("subIngsDefaultFormat = \"{0} {1,number,0.##%} ({2})\"")
						.withLabelingRuleType(LabelingRuleType.Prefs)));
	}

	private List<LabelingRuleListDataItem> detailedLabelingRules(String compositeName) {
		List<LabelingRuleListDataItem> labelingRules = labelingRulesWithYield();
		labelingRules.add(LabelingRuleListDataItem.build().withName("Detail").withLabelingRuleType(LabelingRuleType.Detail)
				.withComponents(List.of(inReadTx(() -> ing(compositeName)))).withReplacements(null));
		return labelingRules;
	}

	private void assertQtyPercWithYield(NodeRef finishedProductNodeRef, double[] expectedPercs, String... ingNames) {
		inReadTx(() -> {
			List<IngListDataItem> ingList = ((FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef)).getIngList();
			StringBuilder actualPercs = new StringBuilder();
			for (IngListDataItem item : ingList) {
				actualPercs.append(nodeService.getProperty(item.getIng(), BeCPGModel.PROP_CHARACT_NAME)).append('=').append(item.getQtyPerc()).append('/')
						.append(item.getQtyPercWithYield()).append(' ');
			}
			for (int i = 0; i < ingNames.length; i++) {
				IngListDataItem item = findIngByName(ingList, ingNames[i]);
				Assert.assertNotNull(ingNames[i] + " missing from the ingredient list", item);
				Assert.assertEquals(ingNames[i] + " Qty with yield, ingredient list : " + actualPercs, expectedPercs[i], item.getQtyPercWithYield(), 0.01d);
			}
			return null;
		});
	}

}
