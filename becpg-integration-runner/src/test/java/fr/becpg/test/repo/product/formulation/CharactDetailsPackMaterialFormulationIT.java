/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.test.repo.product.formulation;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.alfresco.service.cmr.repository.NodeRef;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.junit.Assert;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PackModel;
import fr.becpg.repo.helper.AttributeExtractorService;
import fr.becpg.repo.product.data.CharactDetails;
import fr.becpg.repo.product.data.CharactDetailsValue;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.PackagingMaterialData;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.constraints.TareUnit;
import fr.becpg.repo.product.data.productList.PackagingComponentListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.repo.web.scripts.product.CharactDetailsHelper;

/**
 * The Class FormulationTest.
 *
 */
public class CharactDetailsPackMaterialFormulationIT extends  FormulationPackMaterialIT {

	protected static final Log logger = LogFactory.getLog(CharactDetailsPackMaterialFormulationIT.class);

	private static final String PACK_MATERIAL_LIST = "packMaterialList";

	private static final int ALL_LEVELS = -1;

	private static final double ROUNDING = 1000d;

	@Autowired
	private AttributeExtractorService attributeExtractorService;

	@Override
	public void setUp() throws Exception {
		super.setUp();
	}

	/**
	 * Test formulate product and check pack material details
	 *
	 * @throws Exception
	 *             the exception
	 */
	@Test
	public void testFormulateCharactDetailsPackMaterial() throws Exception {

		logger.info("testFormulateCharactDetailsPackMaterial");

		final NodeRef finishedProductNodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

			FinishedProductData finishedProduct = createFinishedProduct();
			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();

		}, false, true);

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

			NodeRef listContainerNodeRef = entityListDAO.getListContainer(finishedProductNodeRef);
			if(entityListDAO.getList(listContainerNodeRef, PackModel.PACK_MATERIAL_LIST_TYPE) == null) {
				entityListDAO.createList(listContainerNodeRef, PackModel.PACK_MATERIAL_LIST_TYPE);
			}

			// formulate Details
			List<NodeRef> packMaterialNodeRefs = new ArrayList<>();
			productService.formulate(finishedProductNodeRef);
			CharactDetails ret = productService.formulateDetails(finishedProductNodeRef, PackModel.PACK_MATERIAL_LIST_TYPE, "packMaterialList",
					packMaterialNodeRefs, null);

			Assert.assertNotNull(ret);
			logger.info(CharactDetailsHelper.toJSONObject(ret, nodeService, attributeExtractorService).toString(3));

			// pack material
			int checks = 0;
			DecimalFormat df = new DecimalFormat("0.###");
			for (Map.Entry<NodeRef, List<CharactDetailsValue>> kv : ret.getData().entrySet()) {

				for (CharactDetailsValue kv2 : kv.getValue()) {

					String trace = "material: " + nodeService.getProperty(kv.getKey(), BeCPGModel.PROP_LV_VALUE) + " - source: " + kv2.getKeyNodeRef()
							+ " - value: " + kv2.getValue();
					logger.info(trace);

					// material 1 (Alluminium)
					if (kv.getKey().equals(packMaterial1NodeRef)) {

						if (kv2.getKeyNodeRef().equals(PF1NodeRef)) {
							checks++;
							assertEquals(df.format(20d), df.format(kv2.getValue()));
						} else if (kv2.getKeyNodeRef().equals(packaging1NodeRef)) {
							checks++;
							assertEquals(df.format(3d), df.format(kv2.getValue()));
						}
					}

					// material 2 (Carton)
					else if (kv.getKey().equals(packMaterial2NodeRef)) {

						if (kv2.getKeyNodeRef().equals(PF1NodeRef)) {
							checks++;
							assertEquals(df.format(40d), df.format(kv2.getValue()));
						} else if (kv2.getKeyNodeRef().equals(packaging2NodeRef)) {
							checks++;
							assertEquals(df.format(28.349523125d), df.format(kv2.getValue()));
						}
					}

					// material 3 (Fer)
					else if (kv.getKey().equals(packMaterial3NodeRef)) {

						if (kv2.getKeyNodeRef().equals(SF1NodeRef)) {
							checks++;
							assertEquals(df.format(60d), df.format(kv2.getValue()));
						} else if (kv2.getKeyNodeRef().equals(packaging3NodeRef)) {
							checks++;
							assertEquals(df.format(226.796d), df.format(kv2.getValue()));
						}
					}

					// material 4 (Plastique)
					else if (kv.getKey().equals(packMaterial4NodeRef)) {

						if (kv2.getKeyNodeRef().equals(SF1NodeRef)) {
							checks++;
							assertEquals(df.format(80d), df.format(kv2.getValue()));
						} else if (kv2.getKeyNodeRef().equals(packaging3NodeRef)) {
							checks++;
							assertEquals(df.format(226.796d), df.format(kv2.getValue()));
						} else if (kv2.getKeyNodeRef().equals(rawMaterial4NodeRef)) {
							checks++;
							assertEquals(df.format(24d), df.format(kv2.getValue()));
						}
					}
					// material 5 (Verre)
					else if (kv.getKey().equals(packMaterial5NodeRef)) {

						if (kv2.getKeyNodeRef().equals(rawMaterial1NodeRef)) {
							checks++;
							assertEquals(df.format(56.699d), df.format(kv2.getValue()));
						}
					}
					// material 6 (Papier)
					else if (kv.getKey().equals(packMaterial6NodeRef)) {
						
						if (kv2.getKeyNodeRef().equals(rawMaterial3NodeRef)) {
							checks++;
							assertEquals(df.format(20d), df.format(kv2.getValue()));
						}
					}

				}

			}

			assertEquals("Verify checks done", 11, checks);

			return null;

		}, false, true);

	}


	/**
	 * The details of a material go down to the declared components of the packaging bringing it:
	 * two pumps per product, each made of a 6 g cap and two 2 g springs of the same material.
	 */
	@Test
	public void testDetailsReachTheComponentsOfAPackaging() {

		final NodeRef pumpNodeRef = inWriteTx(() -> {
			PackagingMaterialData pump = PackagingMaterialData.build().withName("Pump with components");
			pump.setPackagingComponentList(new ArrayList<>(List.of(
					PackagingComponentListDataItem.build().withTare(6d, TareUnit.g).withMaterial(packMaterial4NodeRef),
					PackagingComponentListDataItem.build().withQty(2d).withTare(2d, TareUnit.g)
							.withMaterial(packMaterial4NodeRef),
					PackagingComponentListDataItem.build().withTare(50d, TareUnit.g).withMaterial(packMaterial5NodeRef))));
			return alfrescoRepository.create(getTestFolderNodeRef(), pump).getNodeRef();
		});

		final NodeRef finishedProductNodeRef = inWriteTx(() -> {
			productService.formulate(pumpNodeRef);
			FinishedProductData finishedProduct = FinishedProductData.build().withName("Finished product with a pump").withUnit(ProductUnit.P)
					.withQty(1d).withPackagingList(List.of(PackagingListDataItem.build().withQty(2d).withUnit(ProductUnit.P)
							.withPkgLevel(PackagingLevel.Primary).withProduct(pumpNodeRef)));
			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		inWriteTx(() -> {
			productService.formulate(finishedProductNodeRef);
			return null;
		});

		inReadTx(() -> {
			CharactDetails details = productService.formulateDetails(finishedProductNodeRef, PackModel.PACK_MATERIAL_LIST_TYPE, PACK_MATERIAL_LIST,
					new ArrayList<>(), ALL_LEVELS);

			List<CharactDetailsValue> plastic = details.getData().get(packMaterial4NodeRef);
			Assert.assertEquals("The pump brings its 10 g of plastic twice", List.of(20d), weightsAtLevel(plastic, 0));
			Assert.assertEquals("of which the springs account for 8 g and the caps for 12 g", List.of(8d, 12d), weightsAtLevel(plastic, 1));

			List<CharactDetailsValue> glass = details.getData().get(packMaterial5NodeRef);
			Assert.assertEquals("A component is only listed under the material it is made of", List.of(100d), weightsAtLevel(glass, 1));

			CharactDetails firstLevel = productService.formulateDetails(finishedProductNodeRef, PackModel.PACK_MATERIAL_LIST_TYPE,
					PACK_MATERIAL_LIST, new ArrayList<>(), null);
			Assert.assertTrue("Components only show once the details are unfolded",
					weightsAtLevel(firstLevel.getData().get(packMaterial4NodeRef), 1).isEmpty());
			return null;
		});
	}

	private List<Double> weightsAtLevel(List<CharactDetailsValue> values, int level) {
		List<Double> weights = new ArrayList<>();
		for (CharactDetailsValue value : values) {
			if (value.getLevel() == level) {
				weights.add(Math.round(value.getValue() * ROUNDING) / ROUNDING);
			}
		}
		Collections.sort(weights);
		return weights;
	}

}