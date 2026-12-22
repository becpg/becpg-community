/*******************************************************************************
 * Copyright (C) 2010-2026 beCPG.
 *
 * This file is part of beCPG
 *
 * beCPG is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * beCPG is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License along with beCPG. If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.test.repo.product.formulation;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.junit.Assert;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.extensions.surf.util.I18NUtil;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.RawMaterialData;
import fr.becpg.repo.product.data.SemiFinishedProductData;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.constraints.LabelingRuleType;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.productList.AllergenListDataItem;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.IngLabelingListDataItem;
import fr.becpg.repo.product.data.productList.IngListDataItem;
import fr.becpg.repo.product.data.productList.LabelingRuleListDataItem;
import fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext;
import fr.becpg.repo.regulatory.RequirementListDataItem;
import fr.becpg.repo.sample.CharactTestHelper;
import fr.becpg.repo.regulatory.RequirementType;
import fr.becpg.test.repo.product.AbstractFinishedProductTest;
import fr.becpg.test.repo.product.LabelingInvariants;

/**
 *
 * @author matthieu
 *
 */
public class LabelingFormulationIT extends AbstractFinishedProductTest {

	protected static final Log logger = LogFactory.getLog(LabelingFormulationIT.class);

	@Autowired
	private AssociationService associationService;

	@Autowired
	@Qualifier("mlAwareNodeService")
	private NodeService mlNodeService;

	@Override
	public void setUp() throws Exception {
		super.setUp();
		// create RM and lSF
		initParts();
	}

	private NodeRef createTestProduct(final List<LabelingRuleListDataItem> labelingRuleList) {
		return inWriteTx(() -> {

			/**
			 * Finished product 1
			 */
			logger.debug("/*************************************/");
			logger.debug("/*-- Create Finished product 1--*/");
			logger.debug("/*************************************/");
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Finished product " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setLegalName("legal Finished product 1");
			finishedProduct1.setQty(2d);
			finishedProduct1.setUnit(ProductUnit.kg);
			finishedProduct1.setDensity(1d);
			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Detail).withProduct(localSF11NodeRef));
			compoList1.add(CompoListDataItem.build().withParent(compoList1.get(0)).withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial11NodeRef));
			compoList1.add(CompoListDataItem.build().withParent(compoList1.get(0)).withQtyUsed(2d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Detail).withProduct(rawMaterial12NodeRef));
			compoList1.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Detail).withProduct(localSF12NodeRef));
			compoList1.add(CompoListDataItem.build().withParent(compoList1.get(3)).withQtyUsed(3d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial13NodeRef));
			compoList1.add(CompoListDataItem.build().withParent(compoList1.get(3)).withQtyUsed(3d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial14NodeRef));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			finishedProduct1.getLabelingListView().setLabelingRuleList(labelingRuleList);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});
	}

	@Test
	public void testRenderFlatHtmlTable() {

		NodeRef flatTableRawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("Flat table raw material " + Calendar.getInstance().getTimeInMillis());
			MLText legalName = new MLText("Legal Flat table raw material");
			legalName.addValue(Locale.FRENCH, "Legal Flat table raw material");
			legalName.addValue(Locale.ENGLISH, "Legal Flat table raw material");
			rawMaterial.setLegalName(legalName);
			rawMaterial.setDensity(1d);

			List<IngListDataItem> ingList = new ArrayList<>();
			ingList.add(IngListDataItem.build().withQtyPerc(25d).withIngredient(ing1).withIsManual(false));
			ingList.add(IngListDataItem.build().withQtyPerc(55d).withIngredient(ing3).withIsManual(false));
			ingList.add(IngListDataItem.build().withQtyPerc(20d).withIngredient(ing2).withIsManual(false));
			rawMaterial.setIngList(ingList);

			return alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();
		});

		NodeRef finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Finished product flat " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setLegalName("legal Finished product flat");
			finishedProduct1.setQty(1d);
			finishedProduct1.setUnit(ProductUnit.kg);
			finishedProduct1.setYield(80d); // Set yield to 80% to see 125% (100/0.8) for the RM in the table

			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(2d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(flatTableRawMaterialNodeRef));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("renderAsFlatHtmlTable('', true, false)").withLabelingRuleType(LabelingRuleType.Render));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Declare").withLabelingRuleType(LabelingRuleType.Declare)
				.withComponents(Collections.singletonList(flatTableRawMaterialNodeRef)).withReplacements(null));

		String expectedHtml = "<table class=\"labelingTable\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"border: solid 1px; border-collapse:collapse\" rules=\"none\">"
				+ "<thead><tr><th style=\"border: solid 1px; padding: 5px;\" >Ingrédient</th>"
				+ "<th style=\"border: solid 1px;padding: 5px;\" >Origine géographique</th>"
				+ "<th style=\"border: solid 1px;padding: 5px;\" >Origine biologique</th>"
				+ "<th style=\"border: solid 1px;padding: 5px;text-align:center;\">Quantité (%)</th>"
				+ "<th style=\"border: solid 1px;padding: 5px;text-align:center;\">Qté ap. rdmt (%)</th></tr></thead>"
				+ "<tbody>"
				+ "<tr><td style=\"border: solid 1px; padding: 5px;\" >ing3 french</td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\" ></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\" ></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">55%</td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">110%</td></tr>"
				+ "<tr><td style=\"border: solid 1px; padding: 5px;\" >ing1 french</td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\" ></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\" ></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">25%</td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">50%</td></tr>"
				+ "<tr><td style=\"border: solid 1px; padding: 5px;\" >ing2 french</td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\" ></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\" ></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">20%</td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">40%</td></tr>"
				+ "<tfoot><tr><th style=\"border: solid 1px; padding: 5px;\" ><b>Total</b></th>"
				+ "<td style=\"border: solid 1px;padding: 5px;\"></td>"
				+ "<td style=\"border: solid 1px; padding: 5px;\"></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\"><b>100%</b></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\"></td></tr></tfoot>"
				+ "</tbody></table>";

		checkILL(finishedProductNodeRef1, labelingRuleList, expectedHtml, Locale.FRENCH);
	}

	/**
	 * The total of the flat table is the sum of its rows as they are displayed: two thickeners rounded on their own
	 * rows (0,3% + 0,3%) must not be summed as one rounded type (0,5%) in the total (#36438).
	 */
	@Test
	public void testRenderFlatHtmlTableTotalSumsRows() {

		NodeRef flatTableRawMaterialNodeRef = inWriteTx(() -> {
			NodeRef thickenerANodeRef = createThickener("Thickener A");
			NodeRef thickenerBNodeRef = createThickener("Thickener B");

			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("Flat table total raw material " + Calendar.getInstance().getTimeInMillis());
			MLText legalName = new MLText("Legal Flat table total raw material");
			legalName.addValue(Locale.FRENCH, "Legal Flat table total raw material");
			legalName.addValue(Locale.ENGLISH, "Legal Flat table total raw material");
			rawMaterial.setLegalName(legalName);
			rawMaterial.setDensity(1d);

			List<IngListDataItem> ingList = new ArrayList<>();
			ingList.add(IngListDataItem.build().withQtyPerc(99.47d).withIngredient(ing1).withIsManual(false));
			ingList.add(IngListDataItem.build().withQtyPerc(0.27d).withIngredient(thickenerANodeRef).withIsManual(false));
			ingList.add(IngListDataItem.build().withQtyPerc(0.26d).withIngredient(thickenerBNodeRef).withIsManual(false));
			rawMaterial.setIngList(ingList);

			return alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();
		});

		NodeRef finishedProductNodeRef = inWriteTx(() -> {
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Finished product flat total " + Calendar.getInstance().getTimeInMillis());
			finishedProduct.setLegalName("legal Finished product flat total");
			finishedProduct.setQty(1d);
			finishedProduct.setUnit(ProductUnit.kg);

			List<CompoListDataItem> compoList = new ArrayList<>();
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(flatTableRawMaterialNodeRef));

			finishedProduct.getCompoListView().setCompoList(compoList);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("renderAsFlatHtmlTable('', true, false)")
				.withLabelingRuleType(LabelingRuleType.Render));

		String expectedHtml = "<table class=\"labelingTable\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"border: solid 1px; border-collapse:collapse\" rules=\"none\">"
				+ "<thead><tr><th style=\"border: solid 1px; padding: 5px;\" >Ingrédient</th>"
				+ "<th style=\"border: solid 1px;padding: 5px;\" >Origine géographique</th>"
				+ "<th style=\"border: solid 1px;padding: 5px;\" >Origine biologique</th>"
				+ "<th style=\"border: solid 1px;padding: 5px;text-align:center;\">Quantité (%)</th>"
				+ "<th style=\"border: solid 1px;padding: 5px;text-align:center;\">Qté ap. rdmt (%)</th></tr></thead>"
				+ "<tbody>"
				+ "<tr><td style=\"border: solid 1px; padding: 5px;\" >ing1 french</td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\" ></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\" ></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">99,5%</td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">99,5%</td></tr>"
				+ "<tr><td style=\"border: solid 1px; padding: 5px;\" >epaississants french : thickener A french</td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\" ></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\" ></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">0,3%</td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">0,3%</td></tr>"
				+ "<tr><td style=\"border: solid 1px; padding: 5px;\" >epaississants french : thickener B french</td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\" ></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\" ></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">0,3%</td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">0,3%</td></tr>"
				+ "<tfoot><tr><th style=\"border: solid 1px; padding: 5px;\" ><b>Total</b></th>"
				+ "<td style=\"border: solid 1px;padding: 5px;\"></td>"
				+ "<td style=\"border: solid 1px; padding: 5px;\"></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\"><b>100,1%</b></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\"></td></tr></tfoot>"
				+ "</tbody></table>";

		checkILL(finishedProductNodeRef, labelingRuleList, expectedHtml, Locale.FRENCH);
	}

	/**
	 * The total of the flat table follows the number of decimals of its row format: rows displayed with three
	 * decimals must not be summed on the one decimal of the default percentage format, which showed a total of
	 * 100,1 % under rows summing to exactly 100 % (#36438).
	 */
	@Test
	public void testRenderFlatHtmlTableTotalFollowsRowFormat() {

		final String suffix = String.valueOf(Calendar.getInstance().getTimeInMillis());

		NodeRef flatTableRawMaterialNodeRef = inWriteTx(() -> {
			NodeRef thickenerANodeRef = createThickener("Thickener row format A " + suffix);
			NodeRef thickenerBNodeRef = createThickener("Thickener row format B " + suffix);

			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("Flat table row format raw material " + suffix);
			MLText legalName = new MLText("Legal Flat table row format raw material");
			legalName.addValue(Locale.FRENCH, "Legal Flat table row format raw material");
			legalName.addValue(Locale.ENGLISH, "Legal Flat table row format raw material");
			rawMaterial.setLegalName(legalName);
			rawMaterial.setDensity(1d);

			List<IngListDataItem> ingList = new ArrayList<>();
			ingList.add(IngListDataItem.build().withQtyPerc(99.47d).withIngredient(ing1).withIsManual(false));
			ingList.add(IngListDataItem.build().withQtyPerc(0.27d).withIngredient(thickenerANodeRef).withIsManual(false));
			ingList.add(IngListDataItem.build().withQtyPerc(0.26d).withIngredient(thickenerBNodeRef).withIsManual(false));
			rawMaterial.setIngList(ingList);

			return alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();
		});

		NodeRef finishedProductNodeRef = inWriteTx(() -> {
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Finished product flat row format " + suffix);
			finishedProduct.setLegalName("legal Finished product flat row format");
			finishedProduct.setQty(1d);
			finishedProduct.setUnit(ProductUnit.kg);

			List<CompoListDataItem> compoList = new ArrayList<>();
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(flatTableRawMaterialNodeRef));

			finishedProduct.getCompoListView().setCompoList(compoList);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Lignes")
				.withFormula("htmlFlatTableRowFormat = '<tr><td>{0}</td><td>{2}</td><td>{3}</td>"
						+ "<td>{1,number,0.000%}</td><td>{4,number,0.000%}</td></tr>'")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("renderAsFlatHtmlTable('', true, false)")
				.withLabelingRuleType(LabelingRuleType.Render));

		String expectedHtml = "<table class=\"labelingTable\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"border: solid 1px; border-collapse:collapse\" rules=\"none\">"
				+ "<thead><tr><th style=\"border: solid 1px; padding: 5px;\" >Ingrédient</th>"
				+ "<th style=\"border: solid 1px;padding: 5px;\" >Origine géographique</th>"
				+ "<th style=\"border: solid 1px;padding: 5px;\" >Origine biologique</th>"
				+ "<th style=\"border: solid 1px;padding: 5px;text-align:center;\">Quantité (%)</th>"
				+ "<th style=\"border: solid 1px;padding: 5px;text-align:center;\">Qté ap. rdmt (%)</th></tr></thead>"
				+ "<tbody>"
				+ "<tr><td>ing1 french</td><td></td><td></td><td>99,470%</td><td>99,470%</td></tr>"
				+ "<tr><td>epaississants french : thickener row format A " + suffix + " french</td><td></td><td></td>"
				+ "<td>0,270%</td><td>0,270%</td></tr>"
				+ "<tr><td>epaississants french : thickener row format B " + suffix + " french</td><td></td><td></td>"
				+ "<td>0,260%</td><td>0,260%</td></tr>"
				+ "<tfoot><tr><th style=\"border: solid 1px; padding: 5px;\" ><b>Total</b></th>"
				+ "<td style=\"border: solid 1px;padding: 5px;\"></td>"
				+ "<td style=\"border: solid 1px; padding: 5px;\"></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\"><b>100%</b></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\"></td></tr></tfoot>"
				+ "</tbody></table>";

		checkILL(finishedProductNodeRef, labelingRuleList, expectedHtml, Locale.FRENCH);
	}

	private NodeRef createThickener(String name) {
		Map<QName, Serializable> properties = new HashMap<>();
		properties.put(BeCPGModel.PROP_CHARACT_NAME, name);
		properties.put(PLMModel.PROP_ING_TYPE_V2, ingType1);
		MLText legalName = new MLText();
		legalName.addValue(I18NUtil.getContentLocaleLang(), name + " default");
		legalName.addValue(Locale.ENGLISH, name + " english");
		legalName.addValue(Locale.FRENCH, name + " french");
		properties.put(BeCPGModel.PROP_LEGAL_NAME, legalName);

		return nodeService.createNode(getTestFolderNodeRef(), ContentModel.ASSOC_CONTAINS,
				QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, name), PLMModel.TYPE_ING, properties).getChildRef();
	}

	@Test
	public void testRenderFlatHtmlTableSubIngsWithYield() {

		NodeRef flatTableRawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("Flat table sub ings raw material " + Calendar.getInstance().getTimeInMillis());
			MLText legalName = new MLText("Legal Flat table sub ings raw material");
			legalName.addValue(Locale.FRENCH, "Legal Flat table sub ings raw material");
			legalName.addValue(Locale.ENGLISH, "Legal Flat table sub ings raw material");
			rawMaterial.setLegalName(legalName);
			rawMaterial.setDensity(1d);

			List<IngListDataItem> ingList = new ArrayList<>();
			ingList.add(IngListDataItem.build().withQtyPerc(100d).withIngredient(ing3).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withQtyPerc(60d).withIngredient(ing1).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withQtyPerc(40d).withIngredient(ing2).withIsManual(false));
			rawMaterial.setIngList(ingList);

			return alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();
		});

		NodeRef finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Finished product flat sub ings " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setLegalName("legal Finished product flat sub ings");
			finishedProduct1.setQty(1d);
			finishedProduct1.setUnit(ProductUnit.kg);
			finishedProduct1.setYield(80d);

			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(2d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(flatTableRawMaterialNodeRef));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("renderAsFlatHtmlTable('', false, false)")
				.withLabelingRuleType(LabelingRuleType.Render));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Detail").withLabelingRuleType(LabelingRuleType.Detail)
				.withComponents(Collections.singletonList(ing3)).withReplacements(null));

		String expectedHtml = "<table class=\"labelingTable\" cellpadding=\"0\" cellspacing=\"0\" width=\"100%\" style=\"border: solid 1px; border-collapse:collapse\" rules=\"none\">"
				+ "<thead><tr><th style=\"border: solid 1px; padding: 5px;\" >Ingrédient</th>"
				+ "<th style=\"border: solid 1px;padding: 5px;\" >Origine géographique</th>"
				+ "<th style=\"border: solid 1px;padding: 5px;\" >Origine biologique</th>"
				+ "<th style=\"border: solid 1px;padding: 5px;text-align:center;\">Quantité (%)</th>"
				+ "<th style=\"border: solid 1px;padding: 5px;text-align:center;\">Qté ap. rdmt (%)</th></tr></thead>"
				+ "<tbody>"
				+ "<tr><td style=\"border: solid 1px; padding: 5px;\" >ing3 french</td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\" ></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\" ></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">100%</td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">200%</td></tr>"
				+ "<tr><td style=\"border: solid 1px; padding: 5px;\" >&nbsp;&nbsp;ing1 french</td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\" ></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\" ></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">60%</td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">120%</td></tr>"
				+ "<tr><td style=\"border: solid 1px; padding: 5px;\" >&nbsp;&nbsp;ing2 french</td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\" ></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;\" ></td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">40%</td>"
				+ "<td style=\"border: solid 1px;padding: 5px;text-align:center;\">80%</td></tr>"
				+ "</tbody></table>";

		checkILL(finishedProductNodeRef1, labelingRuleList, expectedHtml, Locale.FRENCH);
	}

	/**
	 * #34702 : same product as {@link #testRenderFlatHtmlTableSubIngsWithYield()}, rendered as text this time. The
	 * sub-ingredients of a detailed composite ingredient must carry the parent yield exactly once, so that they still
	 * sum up to their parent (100/200 %, 60/120 %, 40/80 % in the flat table). The yield used to be applied twice on
	 * them - once through the parent ratio, once through their own "with yield" quantity - which inflated them by
	 * 1/yield (240 % and 160 % here).
	 */
	@Test
	public void testRenderSubIngsWithYield() {

		NodeRef subIngsRawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("Text sub ings raw material " + Calendar.getInstance().getTimeInMillis());
			MLText legalName = new MLText("Legal Text sub ings raw material");
			legalName.addValue(Locale.FRENCH, "Legal Text sub ings raw material");
			legalName.addValue(Locale.ENGLISH, "Legal Text sub ings raw material");
			rawMaterial.setLegalName(legalName);
			rawMaterial.setDensity(1d);

			List<IngListDataItem> ingList = new ArrayList<>();
			ingList.add(IngListDataItem.build().withQtyPerc(100d).withIngredient(ing3).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withQtyPerc(60d).withIngredient(ing1).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withQtyPerc(40d).withIngredient(ing2).withIsManual(false));
			rawMaterial.setIngList(ingList);

			return alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();
		});

		NodeRef finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Finished product text sub ings " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setLegalName("legal Finished product text sub ings");
			finishedProduct1.setQty(1d);
			finishedProduct1.setUnit(ProductUnit.kg);
			finishedProduct1.setYield(80d);

			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(2d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(subIngsRawMaterialNodeRef));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		// show the percentage of the detailed composite ingredient itself, like the customer template does
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param2").withFormula("subIngsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Detail").withLabelingRuleType(LabelingRuleType.Detail)
				.withComponents(Collections.singletonList(ing3)).withReplacements(null));

		checkILL(finishedProductNodeRef1, labelingRuleList, "ing3 french 200% (ing1 french 120%, ing2 french 80%)", Locale.FRENCH);
	}

	/**
	 * #34702, retest of 2026-08-14: the ingredient list is right but the labeling is not. When a sub-ingredient
	 * evaporates, the percentages rendered for the sub-ingredients must stay aligned with the "Qty with yield" column
	 * of the ingredient list, and the composite parent must remain the sum of its children.
	 */
	@Test
	public void testRenderSubIngsWithYieldAndEvaporation() {

		NodeRef evaporatingRawMaterialNodeRef = inWriteTx(() -> {

			nodeService.setProperty(ing1, PLMModel.PROP_EVAPORATED_RATE, 50d);

			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("Evaporating sub ings raw material " + Calendar.getInstance().getTimeInMillis());
			MLText legalName = new MLText("Legal Evaporating sub ings raw material");
			legalName.addValue(Locale.FRENCH, "Legal Evaporating sub ings raw material");
			legalName.addValue(Locale.ENGLISH, "Legal Evaporating sub ings raw material");
			rawMaterial.setLegalName(legalName);
			rawMaterial.setDensity(1d);

			List<IngListDataItem> ingList = new ArrayList<>();
			ingList.add(IngListDataItem.build().withQtyPerc(100d).withIngredient(ing3).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withQtyPerc(60d).withIngredient(ing1).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withQtyPerc(40d).withIngredient(ing2).withIsManual(false));
			rawMaterial.setIngList(ingList);

			return alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();
		});

		// 2 kg in, 1.6 kg net : the 400 g lost are taken from ing1, the only ingredient that evaporates
		NodeRef finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Finished product evaporating sub ings " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setLegalName("legal Finished product evaporating sub ings");
			finishedProduct1.setQty(1.6d);
			finishedProduct1.setUnit(ProductUnit.kg);

			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(2d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(evaporatingRawMaterialNodeRef));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.###%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param2").withFormula("force100Perc=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		// show the percentage of the detailed composite ingredient itself, like the customer template does
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param3").withFormula("subIngsDefaultFormat = \"{0} {1,number,0.###%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Detail").withLabelingRuleType(LabelingRuleType.Detail)
				.withComponents(Collections.singletonList(ing3)).withReplacements(null));

		ProductData formulatedProduct = formulateWithLabelingRules(finishedProductNodeRef1, labelingRuleList);

		Map<NodeRef, Double> qtyPercWithYieldByIng = new HashMap<>();
		for (IngListDataItem ingListDataItem : formulatedProduct.getIngList()) {
			qtyPercWithYieldByIng.put(ingListDataItem.getIng(), ingListDataItem.getQtyPercWithYield());
		}

		String rendered = getFirstIll(formulatedProduct, Locale.FRENCH);
		String context = "\n   - labeling  : " + rendered + "\n   - ingList   : composite=" + qtyPercWithYieldByIng.get(ing3) + " evaporating="
				+ qtyPercWithYieldByIng.get(ing1) + " other=" + qtyPercWithYieldByIng.get(ing2);
		logger.info("Rendered labeling with evaporating sub ingredient:" + context);

		List<Double> renderedPercs = extractPercentages(rendered);
		Assert.assertEquals("Expecting the composite ingredient and its two sub ingredients:" + context, 3, renderedPercs.size());

		double parentPerc = renderedPercs.get(0);
		double firstChildPerc = renderedPercs.get(1);
		double secondChildPerc = renderedPercs.get(2);

		// Before the fix the yield was applied twice on the sub ingredients : they came out at 75 % and 50 % while
		// their parent stayed at 100 %, so the parenthesis no longer added up to the ingredient it details.
		Assert.assertEquals("The composite ingredient must be the sum of its sub ingredients:" + context, parentPerc,
				firstChildPerc + secondChildPerc, 0.2d);
		Assert.assertEquals("The only top level ingredient must be at 100%:" + context, 100d, parentPerc, 0.2d);

		// The composite carries no rate : ing1 loses the 400 g on its own account, as it would at the top level, and
		// ing2 keeps its quantity (#34702, retest of 2026-11-05). 1.2 - 0.4 = 0.8 kg and 0.8 kg out of 1.6 kg.
		Assert.assertEquals("Evaporating sub ingredient must bear its own loss:" + context, 50d, firstChildPerc, 0.2d);
		Assert.assertEquals("Sub ingredient must keep its quantity:" + context, 50d, secondChildPerc, 0.2d);

		// The labeling must tell the same story as the "Qty with yield" column of the ingredient list
		Assert.assertNotNull("Composite ingredient missing from the ingredient list", qtyPercWithYieldByIng.get(ing3));
		Assert.assertNotNull("Evaporating sub ingredient missing from the ingredient list", qtyPercWithYieldByIng.get(ing1));
		Assert.assertNotNull("Sub ingredient missing from the ingredient list", qtyPercWithYieldByIng.get(ing2));

		Assert.assertEquals("Composite ingredient percentage differs from the ingredient list:" + context,
				qtyPercWithYieldByIng.get(ing3).doubleValue(), parentPerc, 0.2d);
		Assert.assertEquals("Evaporating sub ingredient percentage differs from the ingredient list:" + context,
				qtyPercWithYieldByIng.get(ing1).doubleValue(), firstChildPerc, 0.2d);
		Assert.assertEquals("Sub ingredient percentage differs from the ingredient list:" + context,
				qtyPercWithYieldByIng.get(ing2).doubleValue(), secondChildPerc, 0.2d);
	}

	/**
	 * #34702 : a detailed composite standing next to other ingredients, in a product that loses weight. The composite
	 * covers its raw material on its own here, which is the case that already worked - it is kept as the control of
	 * {@link #testRenderSubIngsOfNestedCompositeInYieldingProduct()}, where the composite shares its raw material.
	 */
	@Test
	public void testRenderSubIngsOfCompositeInYieldingProduct() {

		NodeRef compositeRawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("Composite sub ings raw material " + Calendar.getInstance().getTimeInMillis());
			MLText legalName = new MLText("Legal composite raw material");
			legalName.addValue(Locale.FRENCH, "Legal composite raw material");
			legalName.addValue(Locale.ENGLISH, "Legal composite raw material");
			rawMaterial.setLegalName(legalName);
			rawMaterial.setDensity(1d);

			List<IngListDataItem> ingList = new ArrayList<>();
			ingList.add(IngListDataItem.build().withQtyPerc(100d).withIngredient(ing3).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withQtyPerc(60d).withIngredient(ing1).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withQtyPerc(40d).withIngredient(ing2).withIsManual(false));
			rawMaterial.setIngList(ingList);

			return alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();
		});

		NodeRef waterRawMaterialNodeRef = inWriteTx(() -> {
			NodeRef water = CharactTestHelper.getOrCreateIng(nodeService, "ING Water 34702p");
			nodeService.setProperty(water, PLMModel.PROP_EVAPORATED_RATE, 100d);

			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("Evaporating water raw material " + Calendar.getInstance().getTimeInMillis());
			MLText legalName = new MLText("Legal water raw material");
			legalName.addValue(Locale.FRENCH, "Legal water raw material");
			legalName.addValue(Locale.ENGLISH, "Legal water raw material");
			rawMaterial.setLegalName(legalName);
			rawMaterial.setDensity(1d);
			rawMaterial.setIngList(List.of(IngListDataItem.build().withQtyPerc(100d).withIngredient(water).withIsManual(false)));

			return alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();
		});

		// 100 kg in, 80 kg net : the 20 kg lost are the water, so the product carries a yield of its own on top of
		// the composite - which is what Elodie's pizza does and what the first fix did not cover.
		NodeRef finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Finished product composite in yielding product " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setLegalName("legal Finished product composite in yielding product");
			finishedProduct1.setQty(80d);
			finishedProduct1.setUnit(ProductUnit.kg);

			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(20d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(compositeRawMaterialNodeRef));
			compoList1.add(CompoListDataItem.build().withQtyUsed(20d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(waterRawMaterialNodeRef));
			compoList1.add(CompoListDataItem.build().withQtyUsed(60d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.###%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param2").withFormula("force100Perc=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param3").withFormula("subIngsDefaultFormat = \"{0} {1,number,0.###%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Detail").withLabelingRuleType(LabelingRuleType.Detail)
				.withComponents(Collections.singletonList(ing3)).withReplacements(null));

		ProductData formulatedProduct = formulateWithLabelingRules(finishedProductNodeRef1, labelingRuleList);

		Map<NodeRef, Double> qtyPercWithYieldByIng = new HashMap<>();
		for (IngListDataItem ingListDataItem : formulatedProduct.getIngList()) {
			qtyPercWithYieldByIng.put(ingListDataItem.getIng(), ingListDataItem.getQtyPercWithYield());
		}

		String rendered = getFirstIll(formulatedProduct, Locale.FRENCH);
		String context = "\n   - labeling  : " + rendered + "\n   - ingList   : composite=" + qtyPercWithYieldByIng.get(ing3) + " child1="
				+ qtyPercWithYieldByIng.get(ing1) + " child2=" + qtyPercWithYieldByIng.get(ing2);
		logger.info("Rendered labeling of a composite in a yielding product:" + context);

		double compositePerc = extractCompositePerc(rendered);
		List<Double> subPercs = extractSubIngPercentages(rendered);

		Assert.assertEquals("Expecting the two sub ingredients between brackets:" + context, 2, subPercs.size());

		double childrenSum = subPercs.get(0) + subPercs.get(1);

		// The parenthesis details the ingredient it follows : it cannot add up to more than that ingredient.
		Assert.assertEquals("The composite ingredient must be the sum of its sub ingredients:" + context, compositePerc, childrenSum, 0.2d);

		// And it must tell the same story as the "Qty with yield" column of the ingredient list.
		Assert.assertNotNull("Composite ingredient missing from the ingredient list", qtyPercWithYieldByIng.get(ing3));
		Assert.assertNotNull("First sub ingredient missing from the ingredient list", qtyPercWithYieldByIng.get(ing1));
		Assert.assertNotNull("Second sub ingredient missing from the ingredient list", qtyPercWithYieldByIng.get(ing2));

		Assert.assertEquals("Composite percentage differs from the ingredient list:" + context,
				qtyPercWithYieldByIng.get(ing3).doubleValue(), compositePerc, 0.2d);
		Assert.assertEquals("First sub ingredient differs from the ingredient list:" + context,
				qtyPercWithYieldByIng.get(ing1).doubleValue(), subPercs.get(0), 0.2d);
		Assert.assertEquals("Second sub ingredient differs from the ingredient list:" + context,
				qtyPercWithYieldByIng.get(ing2).doubleValue(), subPercs.get(1), 0.2d);
	}

	/**
	 * #34702, retest of 2026-08-18 on Elodie's pizza : the ingredient list is right but the labeling still inflated the
	 * sub ingredients - "tomato puree 21.6% (tomato 25.3%, vegetable oil 0.3%)", where the bracket has to add up to the
	 * ingredient it details.
	 *
	 * What the previous fix missed is a composite that does not cover the item bringing it : the tomato puree is 99 %
	 * of its raw material, next to 1 % of lysozyme, and comes through a topping while the product loses its water. The
	 * sub ingredients are then divided by a total that is not the one their own quantities add up to, and the bracket
	 * overflows its parent - by 1 % here, by 17 % on the pizza.
	 */
	@Test
	public void testRenderSubIngsOfNestedCompositeInYieldingProduct() {

		NodeRef compositeRawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("Nested composite raw material " + Calendar.getInstance().getTimeInMillis());
			MLText legalName = new MLText("Legal nested composite raw material");
			legalName.addValue(Locale.FRENCH, "Legal nested composite raw material");
			legalName.addValue(Locale.ENGLISH, "Legal nested composite raw material");
			rawMaterial.setLegalName(legalName);
			rawMaterial.setDensity(1d);

			// The composite is only a part of the raw material : it has a sibling, like Elodie's tomato
			// raw material where the puree sits at 99 % next to 1 % of lysozyme.
			List<IngListDataItem> ingList = new ArrayList<>();
			ingList.add(IngListDataItem.build().withQtyPerc(99d).withIngredient(ing3).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withQtyPerc(99d).withIngredient(ing1).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withQtyPerc(1d).withIngredient(ing2).withIsManual(false));
			ingList.add(IngListDataItem.build().withQtyPerc(1d).withIngredient(ing4).withIsManual(false));
			rawMaterial.setIngList(ingList);

			return alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();
		});

		NodeRef waterRawMaterialNodeRef = inWriteTx(() -> {
			NodeRef water = CharactTestHelper.getOrCreateIng(nodeService, "ING Water 34702n");
			nodeService.setProperty(water, PLMModel.PROP_EVAPORATED_RATE, 100d);

			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("Nested water raw material " + Calendar.getInstance().getTimeInMillis());
			MLText legalName = new MLText("Legal nested water raw material");
			legalName.addValue(Locale.FRENCH, "Legal nested water raw material");
			legalName.addValue(Locale.ENGLISH, "Legal nested water raw material");
			rawMaterial.setLegalName(legalName);
			rawMaterial.setDensity(1d);
			rawMaterial.setIngList(List.of(IngListDataItem.build().withQtyPerc(100d).withIngredient(water).withIsManual(false)));

			return alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();
		});

		// The topping : 20 kg of composite + 20 kg of water, and it keeps its own weight
		NodeRef semiFinishedNodeRef = inWriteTx(() -> {
			SemiFinishedProductData semiFinished = new SemiFinishedProductData();
			semiFinished.setName("Topping nested composite " + Calendar.getInstance().getTimeInMillis());
			semiFinished.setLegalName("legal topping nested composite");
			semiFinished.setQty(40d);
			semiFinished.setUnit(ProductUnit.kg);

			List<CompoListDataItem> compoList = new ArrayList<>();
			compoList.add(CompoListDataItem.build().withQtyUsed(20d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(compositeRawMaterialNodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(20d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(waterRawMaterialNodeRef));

			semiFinished.getCompoListView().setCompoList(compoList);

			return alfrescoRepository.create(getTestFolderNodeRef(), semiFinished).getNodeRef();
		});

		// 100 kg in, 80 kg net : the 20 kg lost are the water carried by the topping
		NodeRef finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Finished product nested composite " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setLegalName("legal Finished product nested composite");
			finishedProduct1.setQty(80d);
			finishedProduct1.setUnit(ProductUnit.kg);

			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(40d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(semiFinishedNodeRef));
			compoList1.add(CompoListDataItem.build().withQtyUsed(60d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.###%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param2").withFormula("force100Perc=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param3").withFormula("subIngsDefaultFormat = \"{0} {1,number,0.###%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Detail").withLabelingRuleType(LabelingRuleType.Detail)
				.withComponents(Collections.singletonList(ing3)).withReplacements(null));

		ProductData formulatedProduct = formulateWithLabelingRules(finishedProductNodeRef1, labelingRuleList);

		Map<NodeRef, Double> qtyPercWithYieldByIng = new HashMap<>();
		for (IngListDataItem ingListDataItem : formulatedProduct.getIngList()) {
			qtyPercWithYieldByIng.put(ingListDataItem.getIng(), ingListDataItem.getQtyPercWithYield());
		}

		String rendered = getFirstIll(formulatedProduct, Locale.FRENCH);
		String context = "\n   - labeling  : " + rendered + "\n   - ingList   : composite=" + qtyPercWithYieldByIng.get(ing3) + " child1="
				+ qtyPercWithYieldByIng.get(ing1) + " child2=" + qtyPercWithYieldByIng.get(ing2);
		logger.info("Rendered labeling of a nested composite in a yielding product:" + context);

		double compositePerc = extractCompositePerc(rendered);
		List<Double> subPercs = extractSubIngPercentages(rendered);

		Assert.assertEquals("Expecting the two sub ingredients between brackets:" + context, 2, subPercs.size());

		Assert.assertEquals("The composite ingredient must be the sum of its sub ingredients:" + context, compositePerc,
				subPercs.get(0) + subPercs.get(1), 0.2d);

		Assert.assertEquals("Composite percentage differs from the ingredient list:" + context,
				qtyPercWithYieldByIng.get(ing3).doubleValue(), compositePerc, 0.2d);
		Assert.assertEquals("First sub ingredient differs from the ingredient list:" + context,
				qtyPercWithYieldByIng.get(ing1).doubleValue(), subPercs.get(0), 0.2d);
		Assert.assertEquals("Second sub ingredient differs from the ingredient list:" + context,
				qtyPercWithYieldByIng.get(ing2).doubleValue(), subPercs.get(1), 0.2d);
	}

	private static final String HTML_TABLE_ROW_FORMAT = "<tr><td>{0}</td><td>{1,number,0.#%}</td><td>{4,number,0.#%}</td></tr>";
	private static final String HTML_TABLE_FOOTER_FORMAT = "<tfoot><tr><td>{0}</td><td>{1,number,0.#%}</td><td>{4,number,0.#%}</td></tr></tfoot>";
	private static final Pattern HTML_TABLE_CELLS = Pattern.compile("<tr><td>(.*?)</td><td>(.*?)</td><td>(.*?)</td></tr>");
	private static final String HTML_TABLE_WITH_YIELD_ROW_FORMAT = "<tr><td>{0}</td><td>{4,number,0.#%}</td><td></td></tr>";
	private static final String HTML_TABLE_WITH_YIELD_FOOTER_FORMAT = "<tfoot><tr><td>{0}</td><td>{4,number,0.#%}</td><td></td></tr></tfoot>";
	private static final String HTML_TABLE_WATER_ING = "ING Water 38839";

	/**
	 * #38839 : a two-column HTML table (quantity / quantity after yield) with force100Perc, in a product losing more
	 * than its evaporating water, so that the column after yield adds up to 112,5 % (89,5 % at the customer's). The
	 * rows were divided by that total but the footer kept it; every sub ingredient without a quantity was given the
	 * "1 - total" remainder of the flat label, a negative one here, which dropped them; and the sub ingredients of a
	 * trace ingredient, rounded to 0 once divided, were dropped too.
	 */
	@Test
	public void testRenderHtmlTableWithYieldForcedTo100Perc() {

		NodeRef finishedProductNodeRef = createHtmlTableYieldingProduct();

		ProductData formulatedProduct = formulateWithLabelingRules(finishedProductNodeRef, createHtmlTableForce100PercRules());
		String rendered = formulatedProduct.getLabelingListView().getIngLabelingList().get(0).getValue().getValue(Locale.FRENCH);
		logger.info("Rendered HTML table forced to 100%: " + rendered);

		List<String[]> rows = extractHtmlTableRows(rendered);
		String[] footer = rows.remove(rows.size() - 1);

		Assert.assertEquals("The footer after yield must be forced to 100%: " + rendered, 100d, parseHtmlTablePerc(footer[2]), 0.001d);
		Assert.assertEquals("The rows after yield must add up to the footer: " + rendered, 100d, sumHtmlTableColumn(rows, 2), 0.05d);

		String compositeLabel = findHtmlTableRowLabel(rows, "ing3", rendered);
		Assert.assertTrue("Sub ingredients without quantity must not be dropped: " + rendered,
				compositeLabel.contains("ing1 french") && compositeLabel.contains("ing2 french"));
		Assert.assertFalse("Sub ingredients without quantity must not be given a percentage: " + rendered, compositeLabel.contains("%"));

		String traceLabel = findHtmlTableRowLabel(rows, "ing5", rendered);
		Assert.assertTrue("Sub ingredients of a trace ingredient must not be dropped: " + rendered,
				traceLabel.contains("ing5 french (") && traceLabel.contains("ing2 french"));
	}

	/**
	 * #39764 : a table whose row format only shows the quantity after yield leaves out the water that evaporates
	 * entirely, instead of a row with an empty cell.
	 */
	@Test
	public void testRenderHtmlTableWithoutDisplayedQuantityLeavesOutTheRow() {

		String rendered = renderHtmlTableYieldingProduct(HTML_TABLE_WITH_YIELD_ROW_FORMAT, HTML_TABLE_WITH_YIELD_FOOTER_FORMAT);
		String renderedWithQty = renderHtmlTableYieldingProduct(HTML_TABLE_ROW_FORMAT, HTML_TABLE_FOOTER_FORMAT);

		Assert.assertEquals("The evaporated water shows no quantity after yield, its row must be left out: " + rendered,
				extractHtmlTableRows(renderedWithQty).size() - 1, extractHtmlTableRows(rendered).size());
		Assert.assertFalse("The evaporated water shows no quantity after yield, its row must be left out: " + rendered,
				rendered.contains(HTML_TABLE_WATER_ING));
		Assert.assertEquals("The rows after yield must still add up to 100%: " + rendered, 100d,
				sumHtmlTableColumn(withoutFooter(extractHtmlTableRows(rendered)), 1), 0.05d);
	}

	/**
	 * #39764 : with the quantity column shown, the evaporated water keeps its row for its raw quantity.
	 */
	@Test
	public void testRenderHtmlTableWithDisplayedQuantityKeepsTheRow() {

		String rendered = renderHtmlTableYieldingProduct(HTML_TABLE_ROW_FORMAT, HTML_TABLE_FOOTER_FORMAT);

		Assert.assertTrue("The evaporated water shows its raw quantity, its row must be kept: " + rendered, rendered.contains(HTML_TABLE_WATER_ING));
	}

	private String renderHtmlTableYieldingProduct(String rowFormat, String footerFormat) {
		NodeRef finishedProductNodeRef = createHtmlTableYieldingProduct();

		List<LabelingRuleListDataItem> labelingRuleList = createHtmlTableForce100PercRules(rowFormat, footerFormat);
		ProductData formulatedProduct = formulateWithLabelingRules(finishedProductNodeRef, labelingRuleList);
		String rendered = formulatedProduct.getLabelingListView().getIngLabelingList().get(0).getValue().getValue(Locale.FRENCH);
		logger.info("Rendered HTML table with row format " + rowFormat + ": " + rendered);
		return rendered;
	}

	private List<String[]> withoutFooter(List<String[]> rows) {
		rows.remove(rows.size() - 1);
		return rows;
	}

	/**
	 * 30 kg of a composite whose sub ingredients carry no quantity, 60 kg of ing4, a trace of a detailed ingredient and
	 * 10 kg of water evaporating entirely, for 80 kg net : the column after yield adds up to 90 / 80 = 112,5 %.
	 */
	private NodeRef createHtmlTableYieldingProduct() {
		NodeRef compositeRawMaterialNodeRef = createRawMaterialWithIngList("Composite without sub quantities 38839", () -> {
			List<IngListDataItem> ingList = new ArrayList<>();
			ingList.add(IngListDataItem.build().withQtyPerc(100d).withIngredient(ing3).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withIngredient(ing1).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withIngredient(ing2).withIsManual(false));
			return ingList;
		});
		NodeRef traceRawMaterialNodeRef = createRawMaterialWithIngList("Trace composite 38839", () -> {
			List<IngListDataItem> ingList = new ArrayList<>();
			ingList.add(IngListDataItem.build().withQtyPerc(100d).withIngredient(ing5).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withQtyPerc(60d).withIngredient(ing6).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withQtyPerc(40d).withIngredient(ing2).withIsManual(false));
			return ingList;
		});
		NodeRef otherRawMaterialNodeRef = createRawMaterialWithIngList("Other raw material 38839",
				() -> List.of(IngListDataItem.build().withQtyPerc(100d).withIngredient(ing4).withIsManual(false)));
		NodeRef waterRawMaterialNodeRef = createRawMaterialWithIngList("Water raw material 38839", () -> {
			NodeRef water = CharactTestHelper.getOrCreateIng(nodeService, HTML_TABLE_WATER_ING);
			nodeService.setProperty(water, PLMModel.PROP_EVAPORATED_RATE, 100d);
			return List.of(IngListDataItem.build().withQtyPerc(100d).withIngredient(water).withIsManual(false));
		});

		return inWriteTx(() -> {
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Finished product HTML table forced 38839 " + Calendar.getInstance().getTimeInMillis());
			finishedProduct.setLegalName("legal Finished product HTML table forced");
			finishedProduct.setQty(80d);
			finishedProduct.setUnit(ProductUnit.kg);

			List<CompoListDataItem> compoList = new ArrayList<>();
			compoList.add(CompoListDataItem.build().withQtyUsed(30d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(compositeRawMaterialNodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(59.99999d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(otherRawMaterialNodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(0.00001d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(traceRawMaterialNodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(10d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(waterRawMaterialNodeRef));
			finishedProduct.getCompoListView().setCompoList(compoList);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});
	}

	private NodeRef createRawMaterialWithIngList(String name, Supplier<List<IngListDataItem>> ingListSupplier) {
		return inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName(name + " " + Calendar.getInstance().getTimeInMillis());
			MLText legalName = new MLText("Legal " + name);
			legalName.addValue(Locale.FRENCH, "Legal " + name);
			legalName.addValue(Locale.ENGLISH, "Legal " + name);
			rawMaterial.setLegalName(legalName);
			rawMaterial.setDensity(1d);
			rawMaterial.setIngList(ingListSupplier.get());
			return alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();
		});
	}

	private List<LabelingRuleListDataItem> createHtmlTableForce100PercRules() {
		return createHtmlTableForce100PercRules(HTML_TABLE_ROW_FORMAT, HTML_TABLE_FOOTER_FORMAT);
	}

	private List<LabelingRuleListDataItem> createHtmlTableForce100PercRules(String rowFormat, String footerFormat) {
		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("renderAsHtmlTable(\"border-collapse:collapse\", true, false)")
				.withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param2").withFormula("force100Perc=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param3").withFormula("htmlTableRowFormat=\"" + rowFormat + "\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param4").withFormula("htmlTableFooterFormat=\"" + footerFormat + "\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param5").withFormula("htmlTableHeaderFormat=\"\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		return labelingRuleList;
	}

	/** The cells of every row of the table, the footer last. */
	private List<String[]> extractHtmlTableRows(String rendered) {
		List<String[]> rows = new ArrayList<>();
		Matcher matcher = HTML_TABLE_CELLS.matcher(rendered);
		while (matcher.find()) {
			rows.add(new String[] { matcher.group(1), matcher.group(2), matcher.group(3) });
		}
		Assert.assertTrue("Expecting rows and a footer in: " + rendered, rows.size() > 1);
		return rows;
	}

	private double sumHtmlTableColumn(List<String[]> rows, int column) {
		double sum = 0d;
		for (String[] row : rows) {
			sum += parseHtmlTablePerc(row[column]);
		}
		return sum;
	}

	/** A percentage cell rendered in French ("36,1 %"), 0 when the cell is empty. */
	private double parseHtmlTablePerc(String cell) {
		String number = cell.replaceAll("[^0-9,.]", "").replace(',', '.');
		return number.isEmpty() ? 0d : Double.parseDouble(number);
	}

	private String findHtmlTableRowLabel(List<String[]> rows, String ingName, String rendered) {
		for (String[] row : rows) {
			if (row[0].contains(ingName)) {
				return row[0];
			}
		}
		Assert.fail("No row for " + ingName + " in: " + rendered);
		return "";
	}

	/**
	 * #37613 : a detailed semi-finished product holding evaporating water, inside a semi-finished product that loses
	 * weight. The yield of the outer semi-finished product used to be handed down into the bracket : the water there
	 * absorbed the loss of the level above, the bracket was scaled back up to the detailed product and the prune
	 * carried the yield twice - "prux 66.7% (water 37%, prune 29.6%)" instead of the 60 / 40 of its recipe.
	 */
	@Test
	public void testRenderDetailedSemiFinishedWithWaterInYieldingSemiFinished() {

		NodeRef waterNodeRef = createSingleIngRawMaterial("ING Water 37613", true);
		NodeRef pruneNodeRef = createSingleIngRawMaterial("ING Prune 37613", false);
		NodeRef sugarNodeRef = createSingleIngRawMaterial("ING Sugar 37613", false);

		// 1 kg in, 1 kg out : the detailed product has no yield of its own
		NodeRef pruxNodeRef = createSemiFinished("prux 37613", 1d, List.of(
				CompoListDataItem.build().withQtyUsed(0.6d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
						.withProduct(waterNodeRef),
				CompoListDataItem.build().withQtyUsed(0.4d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
						.withProduct(pruneNodeRef)));

		// 1 kg in, 0.9 kg out : the cream loses 10 %
		NodeRef creamNodeRef = createSemiFinished("cream 37613", 0.9d, List.of(
				CompoListDataItem.build().withQtyUsed(0.4d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
						.withProduct(sugarNodeRef),
				CompoListDataItem.build().withQtyUsed(0.6d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Detail)
						.withProduct(pruxNodeRef)));

		NodeRef finishedProductNodeRef = inWriteTx(() -> {
			FinishedProductData finishedProduct = FinishedProductData.build().withName("Finished product 37613 " + Calendar.getInstance().getTimeInMillis())
					.withLegalName("legal Finished product 37613").withUnit(ProductUnit.kg).withQty(1d).withDensity(1d)
					.withCompoList(List.of(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg)
							.withDeclarationType(DeclarationType.Declare).withProduct(creamNodeRef)));
			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.###%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param2")
				.withFormula("detailsDefaultFormat = \"{0} {1,number,0.###%} ({2})\"").withLabelingRuleType(LabelingRuleType.Prefs));

		String rendered = getFirstIll(formulateWithLabelingRules(finishedProductNodeRef, labelingRuleList), Locale.FRENCH);
		logger.info("Rendered labeling of a detailed semi-finished product in a yielding one: " + rendered);

		List<Double> subPercs = extractSubIngPercentages(rendered);
		Assert.assertEquals("Expecting the water and the prune between brackets: " + rendered, 2, subPercs.size());

		Assert.assertEquals("The detailed product carries the yield of the cream: " + rendered, 66.667d, extractCompositePerc(rendered), 0.01d);
		Assert.assertEquals("Water keeps its share of the recipe: " + rendered, 40d, subPercs.get(0), 0.01d);
		Assert.assertEquals("Prune carries the yield once: " + rendered, 26.667d, subPercs.get(1), 0.01d);
	}

	private NodeRef createSingleIngRawMaterial(String ingName, boolean evaporating) {
		return inWriteTx(() -> {
			NodeRef ing = CharactTestHelper.getOrCreateIng(nodeService, ingName);

			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("RM " + ingName + " " + Calendar.getInstance().getTimeInMillis());
			rawMaterial.setDensity(1d);
			rawMaterial.setIngList(List.of(IngListDataItem.build().withQtyPerc(100d).withIngredient(ing).withIsManual(false)));
			NodeRef rawMaterialNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();

			if (evaporating) {
				nodeService.setProperty(ing, PLMModel.PROP_EVAPORATED_RATE, 100d);
				nodeService.setProperty(rawMaterialNodeRef, PLMModel.PROP_EVAPORATED_RATE, 100d);
			}
			return rawMaterialNodeRef;
		});
	}

	/** Creates and formulates a semi-finished product, so that it carries the yield the labeling reads. */
	private NodeRef createSemiFinished(String name, double netQty, List<CompoListDataItem> compoList) {
		NodeRef semiFinishedNodeRef = inWriteTx(() -> {
			SemiFinishedProductData semiFinished = SemiFinishedProductData.build().withName(name + " " + Calendar.getInstance().getTimeInMillis())
					.withUnit(ProductUnit.kg).withQty(netQty).withDensity(1d).withCompoList(compoList);
			semiFinished.setLegalName(name);
			return alfrescoRepository.create(getTestFolderNodeRef(), semiFinished).getNodeRef();
		});

		inWriteTx(() -> {
			productService.formulate(semiFinishedNodeRef);
			return null;
		});

		return semiFinishedNodeRef;
	}

	/**
	 * #34702, retour du 19/08 sur « FA - PIZZA PIECE » : l'étiquetage cru gonfle lui aussi le détail.
	 *
	 * The first fix was gated on {@code ingsLabelingWithYield}, so a label rendered without the yield
	 * kept the old calculation : "tomate purée 20,2 % (tomate 20,2 %, huile végétale 0,2 %)" where the
	 * ingredient list reads 20.1685 / 19.9668 / 0.2017. The bracket overflowed its parent by 1.2 %.
	 *
	 * The discrepancy comes from the composite not covering the raw material that brings it - here
	 * 99 % next to a 1 % sibling - and not from the yield, so it shows up with or without it.
	 */
	@Test
	public void testRenderSubIngsOfSharedCompositeWithoutYield() {

		NodeRef compositeRawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("Shared composite raw material " + Calendar.getInstance().getTimeInMillis());
			MLText legalName = new MLText("Legal shared composite raw material");
			legalName.addValue(Locale.FRENCH, "Legal shared composite raw material");
			legalName.addValue(Locale.ENGLISH, "Legal shared composite raw material");
			rawMaterial.setLegalName(legalName);
			rawMaterial.setDensity(1d);

			List<IngListDataItem> ingList = new ArrayList<>();
			ingList.add(IngListDataItem.build().withQtyPerc(99d).withIngredient(ing3).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withQtyPerc(99d).withIngredient(ing1).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withQtyPerc(1d).withIngredient(ing2).withIsManual(false));
			ingList.add(IngListDataItem.build().withQtyPerc(1d).withIngredient(ing4).withIsManual(false));
			rawMaterial.setIngList(ingList);

			return alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();
		});

		// No yield anywhere : 100 kg in, 100 kg net.
		NodeRef finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Finished product shared composite raw " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setLegalName("legal Finished product shared composite raw");
			finishedProduct1.setQty(100d);
			finishedProduct1.setUnit(ProductUnit.kg);

			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(20d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(compositeRawMaterialNodeRef));
			compoList1.add(CompoListDataItem.build().withQtyUsed(80d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.###%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		// Deliberately no ingsLabelingWithYield : this is the raw label.
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("subIngsDefaultFormat = \"{0} {1,number,0.###%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Detail").withLabelingRuleType(LabelingRuleType.Detail)
				.withComponents(Collections.singletonList(ing3)).withReplacements(null));

		ProductData formulatedProduct = formulateWithLabelingRules(finishedProductNodeRef1, labelingRuleList);

		Map<NodeRef, Double> qtyPercByIng = new HashMap<>();
		for (IngListDataItem ingListDataItem : formulatedProduct.getIngList()) {
			qtyPercByIng.put(ingListDataItem.getIng(), ingListDataItem.getQtyPerc());
		}

		String rendered = getFirstIll(formulatedProduct, Locale.FRENCH);
		String context = "\n   - labeling  : " + rendered + "\n   - ingList   : composite=" + qtyPercByIng.get(ing3) + " child1="
				+ qtyPercByIng.get(ing1) + " child2=" + qtyPercByIng.get(ing2);
		logger.info("Rendered raw labeling of a shared composite:" + context);

		double compositePerc = extractCompositePerc(rendered);
		List<Double> subPercs = extractSubIngPercentages(rendered);

		Assert.assertEquals("Expecting the two sub ingredients between brackets:" + context, 2, subPercs.size());
		Assert.assertEquals("The composite ingredient must be the sum of its sub ingredients:" + context, compositePerc,
				subPercs.get(0) + subPercs.get(1), 0.2d);

		// And the raw label must tell the same story as the "Quantity" column of the ingredient list.
		Assert.assertEquals("Composite percentage differs from the ingredient list:" + context,
				qtyPercByIng.get(ing3).doubleValue(), compositePerc, 0.2d);
		Assert.assertEquals("First sub ingredient differs from the ingredient list:" + context,
				qtyPercByIng.get(ing1).doubleValue(), subPercs.get(0), 0.2d);
		Assert.assertEquals("Second sub ingredient differs from the ingredient list:" + context,
				qtyPercByIng.get(ing2).doubleValue(), subPercs.get(1), 0.2d);
	}

	/**
	 * #34758 (Pasquier) : the flat table renders a "Quantité" and a "Qté ap. rdmt" column side by side, and each needs
	 * its own ratio. Sharing one left the sub ingredients of the second column scaled in the space of the first, so
	 * the bracket repeated the raw percentages after the yield.
	 *
	 * Asserted as an invariant rather than on a fixed HTML string : in both columns the children of the composite must
	 * add up to it. The composite shares its raw material (99 % next to a 1 % sibling), which is what makes the two
	 * spaces diverge.
	 */
	@Test
	public void testRenderFlatHtmlTableSubIngsOfSharedComposite() {

		NodeRef sharedCompositeNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("Flat table shared composite " + Calendar.getInstance().getTimeInMillis());
			MLText legalName = new MLText("Legal flat table shared composite");
			legalName.addValue(Locale.FRENCH, "Legal flat table shared composite");
			legalName.addValue(Locale.ENGLISH, "Legal flat table shared composite");
			rawMaterial.setLegalName(legalName);
			rawMaterial.setDensity(1d);

			List<IngListDataItem> ingList = new ArrayList<>();
			ingList.add(IngListDataItem.build().withQtyPerc(99d).withIngredient(ing3).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withQtyPerc(99d).withIngredient(ing1).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withQtyPerc(1d).withIngredient(ing2).withIsManual(false));
			ingList.add(IngListDataItem.build().withQtyPerc(1d).withIngredient(ing4).withIsManual(false));
			rawMaterial.setIngList(ingList);

			return alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();
		});

		NodeRef finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Finished product flat shared composite " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setLegalName("legal Finished product flat shared composite");
			finishedProduct1.setQty(1d);
			finishedProduct1.setUnit(ProductUnit.kg);
			finishedProduct1.setYield(80d);

			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(2d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(sharedCompositeNodeRef));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("renderAsFlatHtmlTable('', false, false)")
				.withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Detail").withLabelingRuleType(LabelingRuleType.Detail)
				.withComponents(Collections.singletonList(ing3)).withReplacements(null));

		ProductData formulatedProduct = formulateWithLabelingRules(finishedProductNodeRef1, labelingRuleList);
		String table = formulatedProduct.getLabelingListView().getIngLabelingList().get(0).getValue().getValue(Locale.FRENCH);

		List<double[]> rows = parseFlatTableRows(table);
		Assert.assertFalse("No row parsed from the flat table : " + table, rows.isEmpty());

		// Row 0 is the composite, rows 1 and 2 its two children.
		Assert.assertTrue("Expecting the composite and its two children, got " + rows.size() + " rows : " + table, rows.size() >= 3);

		double[] composite = rows.get(0);
		double[] firstChild = rows.get(1);
		double[] secondChild = rows.get(2);

		Assert.assertEquals("Quantité column : the children must add up to their parent. Table : " + table, composite[0],
				firstChild[0] + secondChild[0], 0.35d);
		Assert.assertEquals("Qté ap. rdmt column : the children must add up to their parent. Table : " + table, composite[1],
				firstChild[1] + secondChild[1], 0.35d);

		// And the two columns must not be identical : the yield has to move the values.
		Assert.assertNotEquals("The two columns are identical, the yield was not applied. Table : " + table, composite[0], composite[1], 0.35d);
	}

	/**
	 * The other side of the rule #34702 introduced : sub ingredients adding up to LESS than their parent are a
	 * composite that is only partly declared - a raw material detailing one of its ingredients and not the rest - and
	 * must be left alone. Rescaling those would inflate the few that are declared up to the whole parent.
	 */
	@Test
	public void testRenderSubIngsOfPartlyDeclaredCompositeAreNotRescaled() {

		NodeRef partlyDeclaredNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("Partly declared composite " + Calendar.getInstance().getTimeInMillis());
			MLText legalName = new MLText("Legal partly declared composite");
			legalName.addValue(Locale.FRENCH, "Legal partly declared composite");
			legalName.addValue(Locale.ENGLISH, "Legal partly declared composite");
			rawMaterial.setLegalName(legalName);
			rawMaterial.setDensity(1d);

			// The composite is declared at 100 %, but only a quarter of it is detailed.
			List<IngListDataItem> ingList = new ArrayList<>();
			ingList.add(IngListDataItem.build().withQtyPerc(100d).withIngredient(ing3).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withQtyPerc(25d).withIngredient(ing1).withIsManual(false));
			rawMaterial.setIngList(ingList);

			return alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();
		});

		NodeRef finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Finished product partly declared " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setLegalName("legal Finished product partly declared");
			finishedProduct1.setQty(1d);
			finishedProduct1.setUnit(ProductUnit.kg);

			finishedProduct1.getCompoListView().setCompoList(List.of(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg)
					.withLossPerc(0d).withDeclarationType(DeclarationType.Declare).withProduct(partlyDeclaredNodeRef)));

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.###%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("subIngsDefaultFormat = \"{0} {1,number,0.###%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Detail").withLabelingRuleType(LabelingRuleType.Detail)
				.withComponents(Collections.singletonList(ing3)).withReplacements(null));

		ProductData formulatedProduct = formulateWithLabelingRules(finishedProductNodeRef1, labelingRuleList);
		String rendered = getFirstIll(formulatedProduct, Locale.FRENCH);

		double compositePerc = extractCompositePerc(rendered);
		List<Double> subPercs = extractSubIngPercentages(rendered);

		Assert.assertEquals("Expecting the single declared sub ingredient : " + rendered, 1, subPercs.size());
		Assert.assertEquals("The composite must stay at 100 % : " + rendered, 100d, compositePerc, 0.2d);
		Assert.assertEquals("A quarter declared must stay a quarter, not be rescaled up to its parent : " + rendered, 25d, subPercs.get(0), 0.2d);
	}

	/**
	 * Characterisation of {@code computePercByParent}, the "declare on 100 % of parent" preference, which had no test
	 * at all. #27570 reports that it does not hold when the yield is displayed : this records what it does today, with
	 * and without the yield, so any change to it is a deliberate one.
	 *
	 * What the ticket asks for - sub ingredient percentages identical baked and unbaked - is not decided : it conflicts
	 * with a sub ingredient that evaporates inside its parent, whose share genuinely moves. Hence a characterisation
	 * rather than an expectation.
	 */
	@Test
	public void testComputePercByParentCharacterisation() {

		NodeRef byParentRawMaterialNodeRef = inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName("Perc by parent raw material " + Calendar.getInstance().getTimeInMillis());
			MLText legalName = new MLText("Legal perc by parent raw material");
			legalName.addValue(Locale.FRENCH, "Legal perc by parent raw material");
			legalName.addValue(Locale.ENGLISH, "Legal perc by parent raw material");
			rawMaterial.setLegalName(legalName);
			rawMaterial.setDensity(1d);

			List<IngListDataItem> ingList = new ArrayList<>();
			ingList.add(IngListDataItem.build().withQtyPerc(100d).withIngredient(ing3).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withQtyPerc(60d).withIngredient(ing1).withIsManual(false));
			ingList.add(IngListDataItem.build().withParent(ingList.get(0)).withQtyPerc(40d).withIngredient(ing2).withIsManual(false));
			rawMaterial.setIngList(ingList);

			return alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();
		});

		NodeRef finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Finished product perc by parent " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setLegalName("legal Finished product perc by parent");
			finishedProduct1.setQty(1d);
			finishedProduct1.setUnit(ProductUnit.kg);
			finishedProduct1.setYield(80d);

			finishedProduct1.getCompoListView().setCompoList(List.of(CompoListDataItem.build().withQtyUsed(2d).withUnit(ProductUnit.kg)
					.withLossPerc(0d).withDeclarationType(DeclarationType.Declare).withProduct(byParentRawMaterialNodeRef)));

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		// Without the yield : the sub ingredients are their share of their parent, 60 / 40.
		Assert.assertEquals("computePercByParent without yield", "60 / 40",
				renderPercByParent(finishedProductNodeRef1, false));

		// With the yield : they move, which is exactly what #27570 reports.
		Assert.assertEquals("computePercByParent with yield", "120 / 80",
				renderPercByParent(finishedProductNodeRef1, true));
	}

	/** Renders the product with computePercByParent and returns the two sub ingredient percentages, as "a / b". */
	private String renderPercByParent(NodeRef productNodeRef, boolean withYield) {

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.###%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("computePercByParent=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		if (withYield) {
			labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param2").withFormula("ingsLabelingWithYield=true")
					.withLabelingRuleType(LabelingRuleType.Prefs));
		}
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param3").withFormula("subIngsDefaultFormat = \"{0} {1,number,0.###%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Detail").withLabelingRuleType(LabelingRuleType.Detail)
				.withComponents(Collections.singletonList(ing3)).withReplacements(null));

		ProductData formulatedProduct = formulateWithLabelingRules(productNodeRef, labelingRuleList);
		String rendered = getFirstIll(formulatedProduct, Locale.FRENCH);
		List<Double> subPercs = extractSubIngPercentages(rendered);

		logger.info("computePercByParent withYield=" + withYield + " -> " + rendered);
		Assert.assertEquals("Expecting the two sub ingredients : " + rendered, 2, subPercs.size());

		return Math.round(subPercs.get(0)) + " / " + Math.round(subPercs.get(1));
	}

	/** Reads the two percentage columns of each flat table row, in document order. */
	private List<double[]> parseFlatTableRows(String table) {
		List<double[]> rows = new ArrayList<>();
		Matcher row = Pattern.compile("<tr>(.*?)</tr>", Pattern.DOTALL).matcher(table == null ? "" : table);
		while (row.find()) {
			List<Double> percentages = new ArrayList<>();
			Matcher cell = Pattern.compile(">([0-9]+(?:[.,][0-9]+)?)\\s*%<").matcher(row.group(1));
			while (cell.find()) {
				percentages.add(Double.parseDouble(cell.group(1).replace(',', '.')));
			}
			if (percentages.size() == 2) {
				rows.add(new double[] { percentages.get(0), percentages.get(1) });
			}
		}
		return rows;
	}

	/** The percentage rendered for the ingredient that carries a detail, ie the one followed by a bracket. */
	private double extractCompositePerc(String rendered) {
		Matcher matcher = Pattern.compile("([0-9]+(?:[.,][0-9]+)?)\\s*%\\s*\\(").matcher(rendered);
		Assert.assertTrue("No detailed ingredient in : " + rendered, matcher.find());
		return Double.parseDouble(matcher.group(1).replace(',', '.'));
	}

	/** The percentages rendered between the brackets, ie the sub ingredients of the detailed ingredient. */
	private List<Double> extractSubIngPercentages(String rendered) {
		Matcher brackets = Pattern.compile("\\(([^)]*)\\)").matcher(rendered);
		Assert.assertTrue("No bracket in : " + rendered, brackets.find());
		return extractPercentages(brackets.group(1));
	}

	private ProductData formulateWithLabelingRules(final NodeRef productNodeRef, final List<LabelingRuleListDataItem> labelingRuleList) {
		return inWriteTx(() -> {
			ProductData ret = (ProductData) alfrescoRepository.findOne(productNodeRef);
			ret.getLabelingListView().getLabelingRuleList().clear();
			ret.getLabelingListView().getLabelingRuleList().addAll(labelingRuleList);

			alfrescoRepository.save(ret);
			productService.formulate(ret);
			alfrescoRepository.save(ret);

			return ret;
		});
	}

	private String getFirstIll(ProductData formulatedProduct, Locale locale) {
		Assert.assertNotNull("IngLabelingList is null", formulatedProduct.getLabelingListView().getIngLabelingList());
		Assert.assertFalse("IngLabelingList is empty", formulatedProduct.getLabelingListView().getIngLabelingList().isEmpty());

		IngLabelingListDataItem first = formulatedProduct.getLabelingListView().getIngLabelingList().get(0);
		String rendered = first.getValue().getValue(locale);

		// The tests below go through formulateWithLabelingRules, not checkILL, so the invariants are
		// checked here too rather than only on the labels checkILL compares.
		LabelingInvariants.assertHolds(rendered, formulatedProduct.getName());

		return rendered;
	}

	private List<Double> extractPercentages(String rendered) {
		List<Double> ret = new ArrayList<>();
		Matcher matcher = Pattern.compile("([0-9]+(?:[.,][0-9]+)?)\\s*%").matcher(rendered);
		while (matcher.find()) {
			ret.add(Double.valueOf(matcher.group(1).replace(',', '.')));
		}
		return ret;
	}

	@Test
	public void testNullIng() {

		NodeRef finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Finished product " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setLegalName("legal Finished product 1");
			finishedProduct1.setQty(2d);
			finishedProduct1.setUnit(ProductUnit.kg);
			finishedProduct1.setDensity(1d);
			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial16NodeRef));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		// └──[root - 0.0 (1.0)]
		// ├──[ing1 french - null]
		// ├──[ing3 french - 0.55]
		// └──[ing2 french - null]

		// Declare
		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Declare").withLabelingRuleType(LabelingRuleType.Declare)
				.withComponents(Collections.singletonList(rawMaterial16NodeRef)).withReplacements(null));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));

		checkILL(finishedProductNodeRef1, labelingRuleList, "ing3 french 55%, ing1 french, ing2 french", Locale.FRENCH);

		labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Declare").withLabelingRuleType(LabelingRuleType.Declare)
				.withComponents(Collections.singletonList(rawMaterial16NodeRef)).withReplacements(null));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(
				LabelingRuleListDataItem.build().withName("Param1").withFormula("forceKeepOrder=true").withLabelingRuleType(LabelingRuleType.Prefs));
		checkILL(finishedProductNodeRef1, labelingRuleList, "ing1 french, ing3 french 55%, ing2 french", Locale.FRENCH);

		labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Detail").withLabelingRuleType(LabelingRuleType.Detail)
				.withComponents(Collections.singletonList(rawMaterial16NodeRef)).withReplacements(null));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));

		checkILL(finishedProductNodeRef1, labelingRuleList, "legal Raw material 16 100% (ing1 french, ing3 french 55%, ing2 french)", Locale.FRENCH);

		final NodeRef finishProduct1 = createTestProduct(null);

		final NodeRef finishProduct2 = createTestProduct(null);

		inWriteTx(() -> {

			FinishedProductData finishedProduct2 = (FinishedProductData) alfrescoRepository.findOne(finishProduct2);
			finishedProduct2.setLegalName("legal Finished product 2");
			alfrescoRepository.save(finishedProduct2);
			return null;
		});

		finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Finished product " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setLegalName("legal Finished product 1");
			finishedProduct1.setQty(2d);
			finishedProduct1.setUnit(ProductUnit.kg);
			finishedProduct1.setDensity(1d);
			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Detail).withProduct(localSF11NodeRef));
			compoList1.add(CompoListDataItem.build().withParent(compoList1.get(0)).withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Kit).withProduct(finishProduct1));
			compoList1.add(CompoListDataItem.build().withParent(compoList1.get(0)).withQtyUsed(2d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Kit).withProduct(finishProduct2));
			compoList1.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Detail).withProduct(localSF12NodeRef));
			compoList1.add(CompoListDataItem.build().withParent(compoList1.get(3)).withQtyUsed(3d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial13NodeRef));
			compoList1.add(CompoListDataItem.build().withParent(compoList1.get(3)).withQtyUsed(3d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial16NodeRef));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("% group")
				.withFormula("groupDefaultFormat=\"<up>{0} ({1,number,0.#%}):</up> {2}\"").withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Aggr").withLabelingRuleType(LabelingRuleType.Group)
				.withComponents(Arrays.asList(rawMaterial13NodeRef, rawMaterial16NodeRef)));

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"AGGR (38,7%) : ing3 french 38,7%, ing1 french, ing2 french<br/>LEGAL FINISHED PRODUCT 2 (33,3%) : garniture french 50% (ing3 french 41,7%, ing4 french 8,3%), pâte french 50% (legal Raw material 12 33,3% (ing2 french 25%, ing1 french 8,3%), ing2 french 11,1%, ing1 french 5,6%)<br/>LEGAL FINISHED PRODUCT 1 (16,7%) : garniture french 50% (ing3 french 41,7%, ing4 french 8,3%), pâte french 50% (legal Raw material 12 33,3% (ing2 french 25%, ing1 french 8,3%), ing2 french 11,1%, ing1 french 5,6%)<br/>garniture french 11,2%",
				Locale.FRENCH);

		checkError(finishedProductNodeRef1, labelingRuleList,
				"Impossible de déclarer ou d'aggreger l'ingrédient ing2 sans quantité, changer le type de déclaration du composant");

	}

	@Test
	public void testIngsLabelingWithYield() {

		// En libellé légal:
		// A -> Rdm1
		// --- EAU
		// --- MP1
		// --- MP2
		//
		//

		NodeRef finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Test Yield 1 " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setQty(2d);
			finishedProduct1.setUnit(ProductUnit.kg);

			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.DoNotDetails).withProduct(rawMaterialWaterNodeRef));
			compoList1.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.DoNotDetails).withProduct(rawMaterial1NodeRef));
			compoList1.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.DoNotDetails).withProduct(rawMaterial2NodeRef));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"legal Raw material 1 (<b>allergen1</b>) 50%, legal Raw material 2 (<b>allergen1</b>) 50%", Locale.FRENCH);

		finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Test Yield 1b " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setQty(2d);
			finishedProduct1.setUnit(ProductUnit.kg);

			List<CompoListDataItem> compoList1 = new ArrayList<>();

			compoList1.add(CompoListDataItem.build().withQtyUsed(2d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Detail).withProduct(localSF11NodeRef));
			compoList1.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.DoNotDetails).withProduct(rawMaterialWaterNodeRef));
			compoList1.add(CompoListDataItem.build().withParent(compoList1.get(0)).withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.DoNotDetails).withProduct(rawMaterial1NodeRef));
			compoList1.add(CompoListDataItem.build().withParent(compoList1.get(0)).withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.DoNotDetails).withProduct(rawMaterial2NodeRef));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1bis").withFormula("detailsDefaultFormat = \"{0} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"pâte french 100% (legal Raw material 1 (<b>allergen1</b>) 50%, legal Raw material 2 (<b>allergen1</b>) 50%)", Locale.FRENCH);

		// En ingrédient:
		//		Qty	Meo	netQty	Rdmt	Qty perc	Qty with yield
		//		B	3	3	2	66,6666666666667	100	150
		//		MP2	2	3	2	44,4444444444444	66,6666666666667	150
		//		--- ing1	25,00 %			44,4	16,6666666666667	37,5375375375375
		//		--- ing2	75,00 %			44,4	50	112,612612612613
		//		C	1	3	2	44,4444444444444	33,3333333333333	75
		//		MP1	1	2	2	44,4444444444444	16,6666666666667	37,5
		//		-- ing1	33,00 %			44,4	5,5	12,3873873873874
		//		-- ing2	66,00 %			44,4	11	24,7747747747748
		//		EAU	1	2	2	44,4444444444444	16,6666666666667	37,5

		//

		finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Test Yield 2 " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setQty(2d);
			finishedProduct1.setUnit(ProductUnit.kg);

			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(0.5d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterialWaterNodeRef));
			compoList1.add(CompoListDataItem.build().withQtyUsed(0.5d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterialWaterNodeRef));
			compoList1.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));
			compoList1.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial2NodeRef));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		checkILL(finishedProductNodeRef1, labelingRuleList, "ing2 french 70,8%, ing1 french 29,2%", Locale.FRENCH);

		labelingRuleList = new ArrayList<>();
		//#
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Detail").withLabelingRuleType(LabelingRuleType.Detail)
				.withComponents(Collections.singletonList(rawMaterial1NodeRef)).withReplacements(null));

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"legal Raw material 1 50% (ing2 french 33,3%, ing1 french 16,7%), ing2 french 37,5%, ing1 french 12,5%", Locale.FRENCH);

		//
		// En ingrédient:
		// A -> Rdm1 Decl.
		// -- B -> Rdm2 Decl.
		// --- C
		// ---- MP1
		// ---- EAU
		// --- MP2

		NodeRef finishedProductNodeRefC = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Test yield Sub - C " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setLegalName("Test yield Sub - C");
			finishedProduct1.setQty(2d);
			finishedProduct1.setUnit(ProductUnit.kg);

			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterialWaterNodeRef));
			compoList1.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		NodeRef finishedProductNodeRefB = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Test yield Sub - B " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setLegalName("Test yield Sub - B");
			finishedProduct1.setQty(2d);
			finishedProduct1.setUnit(ProductUnit.kg);

			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(finishedProductNodeRefC));
			compoList1.add(CompoListDataItem.build().withQtyUsed(2d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial2NodeRef));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Test yield 3 " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setQty(2d);
			finishedProduct1.setUnit(ProductUnit.kg);

			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(3d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(finishedProductNodeRefB));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		// └──[root - 0.0 (200.00000000000006, vol: 200.00000000000006) ]
		// ├──[Test yield Sub - C 1476452333120 - 150.0 (88.8888888888889, vol:
		// 88.8888888888889) Detail]
		// │ ├──[eau - -11.111111111111112 ( vol : 100.0) ]
		// │ ├──[ing1 french - 33.333333333333336 ( vol : 33.333333333333336) ]
		// │ └──[ing2 french - 66.66666666666667 ( vol : 66.66666666666667) ]
		// ├──[ing1 french - 75.0 ( vol : 75.0) ]
		// └──[ing2 french - 225.0 ( vol : 225.0) ]

		checkILL(finishedProductNodeRef1, labelingRuleList, "ing2 french 137,5%, ing1 french 50%", Locale.FRENCH);

		labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(
				LabelingRuleListDataItem.build().withName("Param2").withFormula("force100Perc=true").withLabelingRuleType(LabelingRuleType.Prefs));

		checkILL(finishedProductNodeRef1, labelingRuleList, "ing2 french 73,3%, ing1 french 26,7%", Locale.FRENCH);

		//
		// En group:
		// #2640

		// └──[root - 0.0 (19.0, vol: 20.9) ]
		// ├──[Test yield Sub - C - 16.0 (200.0, vol: 190.0) Group]
		// │ ├──[eau - 89.99999999999999 ( vol : 100.0) ]

		// │ ├──[ing1 french - 33.333333333333336 ( vol : 33.333333333333336) ]
		// │ └──[ing2 french - 66.66666666666667 ( vol : 66.66666666666667) ]
		// └──[Test yield Sub - B - 4.0 (200.0, vol: 190.0) Group]
		// ├──[eau - 13.333333333333329 ( vol : 50.0) ]
		// ├──[ing1 french - 66.66666666666667 ( vol : 66.66666666666667) ]
		// └──[ing2 french - 183.33333333333334 ( vol : 183.33333333333334) ]

		// C
		// - ing1 = 200÷190×160÷200×0.333333333÷2 --> 0,140350877
		// - ing2 = 200÷190×160÷200×0.666666666÷2 --> 0.28070
		// B
		// - ing1 = 200÷190×40÷200×0.666666666÷2 --> 0,070
		// - ing2 = 200÷190×40÷200×1.83÷2 --> 0.192

		finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Test yield 4 " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setQty(190d);
			finishedProduct1.setUnit(ProductUnit.g);

			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(160d).withUnit(ProductUnit.g).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Group).withProduct(finishedProductNodeRefC));
			compoList1.add(CompoListDataItem.build().withQtyUsed(40d).withUnit(ProductUnit.g).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Group).withProduct(finishedProductNodeRefB));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("% group")
				.withFormula("groupDefaultFormat=\"<b>{0} ({1,number,0.#%}):</b> {2}\"").withLabelingRuleType(LabelingRuleType.Prefs));

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"<b>test yield Sub - C (80%) :</b> eau 37,9%, ing2 french 28,1%, ing1 french 14%<br/><b>test yield Sub - B (20%) :</b> ing2 french 19,3%, ing1 french 7%",
				Locale.FRENCH);
		//<b>test yield Sub - C (80%) :</b> eau 35,8%, ing2 french 28,1%, ing1 french 14%<br/><b>test yield Sub - B (20%) :</b> ing2 french 19,3%, ing1 french 7%
		//<b>test yield Sub - C (84,2%) :</b> eau 35,8%, ing2 french 28,1%, ing1 french 14%<br/><b>test yield Sub - B (21,1%) :</b> ing2 french 19,3%, ing1 french 7%

		// #2944

		NodeRef finishedProductNodeRefD = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Test yield Sub - D " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setLegalName("Test yield Sub - D");
			finishedProduct1.setQty(2d);
			finishedProduct1.setUnit(ProductUnit.kg);

			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterialWaterNodeRef));
			compoList1.add(CompoListDataItem.build().withQtyUsed(3d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Test yield 5 " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setQty(190d);
			finishedProduct1.setUnit(ProductUnit.g);

			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(160d).withUnit(ProductUnit.g).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Group).withProduct(finishedProductNodeRefD));
			compoList1.add(CompoListDataItem.build().withQtyUsed(40d).withUnit(ProductUnit.g).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Group).withProduct(finishedProductNodeRefB));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("% group")
				.withFormula("groupDefaultFormat=\"<b>{0} ({1,number,0.#%}):</b> {2}\"").withLabelingRuleType(LabelingRuleType.Prefs));

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"<b>test yield Sub - D (80%) :</b> ing2 french 84,2%, ing1 french 42,1%<br/><b>test yield Sub - B (20%) :</b> ing2 french 19,3%, ing1 french 7%",
				Locale.FRENCH);

		//#16323

		NodeRef sfProductNodeRef1 = inWriteTx(() -> {
			SemiFinishedProductData finishedProduct1 = new SemiFinishedProductData();
			finishedProduct1.setName("#16323 SF with yield " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setUnit(ProductUnit.kg);

			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(3d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.DoNotDetails).withProduct(rawMaterial1NodeRef));
			compoList1.add(CompoListDataItem.build().withQtyUsed(6d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.DoNotDetails).withProduct(rawMaterial2NodeRef));
			compoList1.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.DoNotDetails).withProduct(rawMaterialWaterNodeRef));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		NodeRef sfProductNodeRef2 = inWriteTx(() -> {
			SemiFinishedProductData finishedProduct1 = new SemiFinishedProductData();
			finishedProduct1.setName("#16323 SF with no yield " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setUnit(ProductUnit.kg);

			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(10d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.DoNotDetails).withProduct(rawMaterial3NodeRef));
			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Test #16323 " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setUnit(ProductUnit.kg);

			List<CompoListDataItem> compoList1 = new ArrayList<>();

			CompoListDataItem yieldCompoListDataItem = CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(sfProductNodeRef1);
			yieldCompoListDataItem.setYieldPerc(90d);
			compoList1.add(yieldCompoListDataItem);
			compoList1.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(sfProductNodeRef2));

			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("").withLabelingRuleType(LabelingRuleType.ShowPerc));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"legal Raw material 3 (<b>allergen3</b>) 50%, legal Raw material 2 (<b>allergen1</b>) 33,3%, legal Raw material 1 (<b>allergen1</b>) 16,7%",
				Locale.FRENCH);

	}

	@Test
	public void testMultiLevelSFGroup() {

		final NodeRef finishProduct1 = createTestProduct(null);

		final NodeRef finishProduct2 = createTestProduct(null);
		inWriteTx(() -> {

			FinishedProductData finishedProduct2 = (FinishedProductData) alfrescoRepository.findOne(finishProduct2);
			finishedProduct2.setLegalName("legal Finished product 2");
			alfrescoRepository.save(finishedProduct2);
			return null;
		});

		NodeRef finishedProductNodeRef1 = inWriteTx(() -> {
			FinishedProductData finishedProduct1 = new FinishedProductData();
			finishedProduct1.setName("Finished product " + Calendar.getInstance().getTimeInMillis());
			finishedProduct1.setLegalName("legal Finished product 1");
			finishedProduct1.setQty(2d);
			finishedProduct1.setUnit(ProductUnit.kg);
			finishedProduct1.setDensity(1d);
			List<CompoListDataItem> compoList1 = new ArrayList<>();
			compoList1.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Detail).withProduct(localSF11NodeRef));
			compoList1.add(CompoListDataItem.build().withParent(compoList1.get(0)).withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Group).withProduct(finishProduct1));
			compoList1.add(CompoListDataItem.build().withParent(compoList1.get(0)).withQtyUsed(2d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Group).withProduct(finishProduct2));
			compoList1.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Detail).withProduct(localSF12NodeRef));
			compoList1.add(CompoListDataItem.build().withParent(compoList1.get(3)).withQtyUsed(3d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Detail).withProduct(rawMaterial13NodeRef));
			compoList1.add(CompoListDataItem.build().withParent(compoList1.get(3)).withQtyUsed(3d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial14NodeRef));
			finishedProduct1.getCompoListView().setCompoList(compoList1);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct1).getNodeRef();
		});

		// Declare
		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("% group")
				.withFormula("groupDefaultFormat=\"<b>{0} ({1,number,0.#%}):</b> {2}\"").withLabelingRuleType(LabelingRuleType.Prefs));

		// └──[root - 0.0 (2.0) ]
		// ├──[garniture french - 1.0 (6.0) Detail]
		// │ ├──[legal Raw material 13 - 3.0 (3.0) Detail]
		// │ │ └──[ing3 french - 3.0]
		// │ ├──[ing3 french - 2.0]
		// │ └──[ing4 french - 1.0]
		// ├──[legal Finished product 1 - 0.3333333333333333 (2.0) Group]
		// │ ├──[pâte french - 1.0 (3.0) Detail]
		// │ │ ├──[ing1 french - 0.33333333333333337]
		// │ │ ├──[ing2 french - 0.6666666666666667]
		// │ │ └──[legal Raw material 12 - 2.0 (2.0) Detail]
		// │ │ ├──[ing1 french - 0.5]
		// │ │ └──[ing2 french - 1.5]
		// │ └──[garniture french - 1.0 (6.0) Detail]
		// │ ├──[ing3 french - 5.0]
		// │ └──[ing4 french - 1.0]
		// └──[legal Finished product 1 - 0.6666666666666666 (2.0) Group]
		// ├──[pâte french - 1.0 (3.0) Detail]
		// │ ├──[ing1 french - 0.33333333333333337]
		// │ ├──[ing2 french - 0.6666666666666667]
		// │ └──[legal Raw material 12 - 2.0 (2.0) Detail]
		// │ ├──[ing1 french - 0.5]
		// │ └──[ing2 french - 1.5]
		// └──[garniture french - 1.0 (6.0) Detail]
		// ├──[ing3 french - 5.0]
		// └──[ing4 french - 1.0]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"<b>legal Finished product 2 (33,3%) :</b> garniture french 16,7% (ing3 french 13,9%, ing4 french 2,8%), pâte french 16,7% (legal Raw material 12 11,1% (ing2 french 8,3%, ing1 french 2,8%), ing2 french 3,7%, ing1 french 1,9%)<br/><b>legal Finished product 1 (16,7%) :</b> garniture french 8,3% (ing3 french 6,9%, ing4 french 1,4%), pâte french 8,3% (legal Raw material 12 5,6% (ing2 french 4,2%, ing1 french 1,4%), ing2 french 1,9%, ing1 french 0,9%)<br/>garniture french 50% (legal Raw material 13 25% (ing3 french 25%), ing3 french 16,7%, ing4 french 8,3%)",
				Locale.FRENCH);

		labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("% group")
				.withFormula("groupDefaultFormat=\"<b>{0} ({1,number,0.#%}):</b> {2}\"").withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Aggr").withLabelingRuleType(LabelingRuleType.Group)
				.withComponents(Arrays.asList(rawMaterial13NodeRef, rawMaterial14NodeRef)).withReplacements(null));

		// └──[root - 0.0 (2.0) ]
		// ├──[Aggr - 1.0 (6.0) Group]
		// │ ├──[legal Raw material 13 - 3.0 (3.0) Detail]
		// │ │ └──[ing3 french - 3.0]
		// │ ├──[ing3 french - 2.0]
		// │ └──[ing4 french - 1.0]
		// ├──[legal Finished product 1 - 0.16666666666666666 (1.0) Group]
		// │ └──[pâte french - 1.0 (3.0) Detail]
		// │ ├──[ing1 french - 0.33333333333333337]
		// │ ├──[ing2 french - 0.6666666666666667]
		// │ └──[legal Raw material 12 - 2.0 (2.0) Detail]
		// │ ├──[ing1 french - 0.5]
		// │ └──[ing2 french - 1.5]
		// └──[legal Finished product 1 - 0.3333333333333333 (1.0) Group]
		// └──[pâte french - 1.0 (3.0) Detail]
		// ├──[ing1 french - 0.33333333333333337]
		// ├──[ing2 french - 0.6666666666666667]
		// └──[legal Raw material 12 - 2.0 (2.0) Detail]
		// ├──[ing1 french - 0.5]
		// └──[ing2 french - 1.5]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"<b>aggr (50%) :</b> legal Raw material 13 25% (ing3 french 25%), ing3 french 16,7%, ing4 french 8,3%<br/><b>legal Finished product 2 (16,7%) :</b> pâte french 16,7% (legal Raw material 12 11,1% (ing2 french 8,3%, ing1 french 2,8%), ing2 french 3,7%, ing1 french 1,9%)<br/><b>legal Finished product 1 (8,3%) :</b> pâte french 8,3% (legal Raw material 12 5,6% (ing2 french 4,2%, ing1 french 1,4%), ing2 french 1,9%, ing1 french 0,9%)",
				Locale.FRENCH);

	}

	@Test
	public void testIngTypeDecl() {

		/** Do not detail ingType */

		final NodeRef finishedProductNodeRef = inWriteTx(() -> {
			logger.debug("/*-- Create finished product --*/");
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Produit fini 4");
			finishedProduct.setLegalName("Legal Produit fini 4");
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setQty(4d);
			finishedProduct.setDensity(1d);
			List<CompoListDataItem> compoList = new ArrayList<>();

			compoList.add(CompoListDataItem.build().withQtyUsed(3d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial7NodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));

			finishedProduct.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("DoNotDetail").withLabelingRuleType(LabelingRuleType.DoNotDetails)
				.withComponents(Collections.singletonList(ingType1)).withReplacements(null));

		// └──[root - 0.0 (11.0, vol: 11.0) ]
		// ├──[ing5 french - 5.0 (10.0, vol: 10.0) Detail]
		// │ ├──[ing1 french - 7.0 ( vol : 7.0) ]
		// │ └──[ing4 french - 3.0 ( vol : 3.0) ]
		// └──[Juice - 6.0 (6.0, vol: 6.0) Detail]
		// ├──[ing1 french - 2.0 ( vol : 2.0) ]
		// └──[ing2 french - 4.0 ( vol : 4.0) ]

		checkILL(finishedProductNodeRef, labelingRuleList, "epaississant french, ing2 french 16,7%, ing1 french 8,3%", Locale.FRENCH);

	}

	@Test
	public void testShowPerc() {

		/** Do not detail ingType */

		final NodeRef finishedProductNodeRef = inWriteTx(() -> {
			logger.debug("/*-- Create finished product --*/");
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Produit fini 4");
			finishedProduct.setLegalName("Legal Produit fini 4");
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setQty(4d);
			finishedProduct.setDensity(1d);
			List<CompoListDataItem> compoList = new ArrayList<>();

			compoList.add(CompoListDataItem.build().withQtyUsed(3d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial7NodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));

			finishedProduct.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("%").withFormula("#.#%|HALF_DOWN").withLabelingRuleType(LabelingRuleType.ShowPerc));

		// └──[root - 0.0 (11.0, vol: 11.0) ]
		// ├──[ing5 french - 5.0 (10.0, vol: 10.0) Detail]
		// │ ├──[ing1 french - 7.0 ( vol : 7.0) ]
		// │ └──[ing4 french - 3.0 ( vol : 3.0) ]
		// └──[Juice - 6.0 (6.0, vol: 6.0) Detail]
		// ├──[ing1 french - 2.0 ( vol : 2.0) ]
		// └──[ing2 french - 4.0 ( vol : 4.0) ]

		checkILL(finishedProductNodeRef, labelingRuleList,
				"epaississant french : ing5 french 75% (ing1 french 52,5%, ing4 french 22,5%), ing2 french 16,7%, ing1 french 8,3%", Locale.FRENCH);

		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("%").withFormula("#.#%|HALF_DOWN").withLabelingRuleType(LabelingRuleType.ShowPerc));
		LabelingRuleListDataItem forcePercentageRule = LabelingRuleListDataItem.build().withName("Force percentage").withFormula("#qty * 2")
				.withLabelingRuleType(LabelingRuleType.ForcePercentage).withComponents(Collections.singletonList(ing2));
		forcePercentageRule.setLocales(Collections.singletonList(Locale.FRENCH.toString()));
		labelingRuleList.add(forcePercentageRule);

		checkILL(finishedProductNodeRef, labelingRuleList,
				"epaississant french : ing5 french 75% (ing1 french 52,5%, ing4 french 22,5%), ing2 french 33,3%, ing1 french 8,3%", Locale.FRENCH);

		forcePercentageRule.setLocales(Collections.singletonList(Locale.ENGLISH.toString()));
		checkILL(finishedProductNodeRef, labelingRuleList,
				"epaississant french : ing5 french 75% (ing1 french 52,5%, ing4 french 22,5%), ing2 french 16,7%, ing1 french 8,3%", Locale.FRENCH);

		// #32476 ForcePercentage to 0 must omit the ingredient (the threshold/omit decision uses the forced %)
		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("%").withFormula("#.#%|HALF_DOWN").withLabelingRuleType(LabelingRuleType.ShowPerc));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Force zero").withFormula("0")
				.withLabelingRuleType(LabelingRuleType.ForcePercentage).withComponents(Collections.singletonList(ing2)));

		checkILL(finishedProductNodeRef, labelingRuleList,
				"epaississant french : ing5 french 75% (ing1 french 52,5%, ing4 french 22,5%), ing1 french 8,3%", Locale.FRENCH);

		// #32476 The forced value is always a percentage (0-100), predictable regardless of magnitude: 1 -> 1%, 2 -> 2%
		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("%").withFormula("#.#%|HALF_DOWN").withLabelingRuleType(LabelingRuleType.ShowPerc));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Force one").withFormula("1")
				.withLabelingRuleType(LabelingRuleType.ForcePercentage).withComponents(Collections.singletonList(ing2)));

		// The label is ordered on the forced percentage, so ing2 forced to 1% now comes after ing1
		checkILL(finishedProductNodeRef, labelingRuleList,
				"epaississant french : ing5 french 75% (ing1 french 52,5%, ing4 french 22,5%), ing1 french 8,3%, ing2 french 1%", Locale.FRENCH);

		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("%").withFormula("#.#%|HALF_DOWN").withLabelingRuleType(LabelingRuleType.ShowPerc));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Force two").withFormula("2")
				.withLabelingRuleType(LabelingRuleType.ForcePercentage).withComponents(Collections.singletonList(ing2)));

		checkILL(finishedProductNodeRef, labelingRuleList,
				"epaississant french : ing5 french 75% (ing1 french 52,5%, ing4 french 22,5%), ing1 french 8,3%, ing2 french 2%", Locale.FRENCH);

		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("#.#%|UP").withLabelingRuleType(LabelingRuleType.ShowPerc));

		checkILL(finishedProductNodeRef, labelingRuleList,
				"epaississant french : ing5 french 75% (ing1 french 52,5%, ing4 french 22,5%), ing2 french 16,7%, ing1 french 8,4%", Locale.FRENCH);

		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("#.#%").withLabelingRuleType(LabelingRuleType.ShowPerc));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref1").withFormula("defaultRoundingMode=T(java.math.RoundingMode).UP")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		checkILL(finishedProductNodeRef, labelingRuleList,
				"epaississant french : ing5 french 75% (ing1 french 52,5%, ing4 french 22,5%), ing2 french 16,7%, ing1 french 8,4%", Locale.FRENCH);

		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("#.#%|DOWN").withLabelingRuleType(LabelingRuleType.ShowPerc)
				.withComponents(Arrays.asList(ing2)));

		checkILL(finishedProductNodeRef, labelingRuleList,
				"epaississant french : ing5 french (ing1 french, ing4 french), ing2 french 16,6%, ing1 french", Locale.FRENCH);

		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("#.#%|HALF_UP||NEAREST_HALF_DOWN")
				.withLabelingRuleType(LabelingRuleType.ShowPerc).withComponents(Arrays.asList(ing2)));

		checkILL(finishedProductNodeRef, labelingRuleList,
				"epaississant french : ing5 french (ing1 french, ing4 french), ing2 french 16,5%, ing1 french", Locale.FRENCH);

		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("#.#%|HALF_UP||NEAREST_HALF_UP")
				.withLabelingRuleType(LabelingRuleType.ShowPerc).withComponents(Arrays.asList(ing2)));

		checkILL(finishedProductNodeRef, labelingRuleList,
				"epaississant french : ing5 french (ing1 french, ing4 french), ing2 french 17%, ing1 french", Locale.FRENCH);

	}

	@Test
	public void testForcePercentageOrdering() {

		/** #32476 The label is ordered on the forced percentage, not on the computed one */

		final NodeRef finishedProductNodeRef = inWriteTx(() -> {
			logger.debug("/*-- Create finished product --*/");
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Produit fini 4");
			finishedProduct.setLegalName("Legal Produit fini 4");
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setQty(4d);
			finishedProduct.setDensity(1d);
			List<CompoListDataItem> compoList = new ArrayList<>();

			compoList.add(CompoListDataItem.build().withQtyUsed(3d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial7NodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));

			finishedProduct.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("%").withFormula("#.#%|HALF_DOWN").withLabelingRuleType(LabelingRuleType.ShowPerc));

		checkILL(finishedProductNodeRef, labelingRuleList,
				"epaississant french : ing5 french 75% (ing1 french 52,5%, ing4 french 22,5%), ing2 french 16,7%, ing1 french 8,3%", Locale.FRENCH);

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Force five").withFormula("5")
				.withLabelingRuleType(LabelingRuleType.ForcePercentage).withComponents(Collections.singletonList(ing2)));

		checkILL(finishedProductNodeRef, labelingRuleList,
				"epaississant french : ing5 french 75% (ing1 french 52,5%, ing4 french 22,5%), ing1 french 8,3%, ing2 french 5%", Locale.FRENCH);

	}

	@Test
	public void testIngDeclType() {

		/** Do not detail ingType */

		final NodeRef finishedProductNodeRef = inWriteTx(() -> {
			logger.debug("/*-- Create finished product --*/");
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Produit fini 4");
			finishedProduct.setLegalName("Legal Produit fini 4");
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setQty(4d);
			finishedProduct.setDensity(1d);
			List<CompoListDataItem> compoList = new ArrayList<>();

			compoList.add(CompoListDataItem.build().withQtyUsed(3d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial7NodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));

			finishedProduct.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("%").withFormula("#.#%|HALF_DOWN").withLabelingRuleType(LabelingRuleType.ShowPerc));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Decl ing5 ").withLabelingRuleType(LabelingRuleType.Declare)
				.withComponents(Arrays.asList(ing5)));

		// └──[root - 0.0 (11.0, vol: 11.0) ]
		// ├──[ing5 french - 5.0 (10.0, vol: 10.0) Detail]
		// │ ├──[ing1 french - 7.0 ( vol : 7.0) ]
		// │ └──[ing4 french - 3.0 ( vol : 3.0) ]
		// └──[Juice - 6.0 (6.0, vol: 6.0) Detail]
		// ├──[ing1 french - 2.0 ( vol : 2.0) ]
		// └──[ing2 french - 4.0 ( vol : 4.0) ]

		checkILL(finishedProductNodeRef, labelingRuleList, "ing1 french 60,8%, ing4 french 22,5%, ing2 french 16,7%", Locale.FRENCH);
		labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("%").withFormula("#.#%|HALF_DOWN").withLabelingRuleType(LabelingRuleType.ShowPerc));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Decl ing5 ").withLabelingRuleType(LabelingRuleType.Declare)
				.withComponents(Arrays.asList(ing5)).withReplacements(null));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("DoNotDecl ing1 ").withFormula("ingListDataItem.isProcessingAid == true")
				.withLabelingRuleType(LabelingRuleType.DoNotDeclare));

		checkILL(finishedProductNodeRef, labelingRuleList, "ing4 french 22,5%, ing2 french 16,7%, ing1 french 8,3%", Locale.FRENCH);

		labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("%").withFormula("#.#%|HALF_DOWN").withLabelingRuleType(LabelingRuleType.ShowPerc));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Decl ing5 ").withLabelingRuleType(LabelingRuleType.Declare)
				.withComponents(Arrays.asList(ing5)).withReplacements(null));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Omit ing1 ").withFormula("ingListDataItem.isProcessingAid == true")
				.withLabelingRuleType(LabelingRuleType.Omit));

		checkILL(finishedProductNodeRef, labelingRuleList, "ing4 french 75%, ing2 french 16,7%, ing1 french 8,3%", Locale.FRENCH);
	}

	@Test
	public void testReconstitutionLabeling() {
		// 1. Liste d'ingrédients par ordre pondéral
		//
		// Les sucres et l'acide : les pourcentages pondéraux du saccharose et
		// de l'acide citrique sont calculés sur la matière sèche (mise en œuvre
		// de sucre sec et d'acide citrique en poudre)
		// le pourcentage pondéral du glucose est calculé sur le glucose liquide
		// (mise en œuvre d'un sirop de glucose)
		// (voir colonne %P/P avant ou après reconstitution)
		//
		// Les jus : Les jus mis en œuvre sont des jus concentrés, le
		// pourcentage pondéral est calculé après reconstitution des jus (voir
		// colonne %P/P après reconstitution des jus)
		//
		// 2. Déclaration des jus La réglementation des sirops impose une
		// déclaration de la liste d'ingrédients par ordre pondéral avec
		// reconstitution des jus,
		// et déclaration de la quantité de jus reconstitués totale et de la
		// quantité du jus reconstitué de la dénomination (ici la fraise) en
		// pourcentage volume / volume
		// (voir colonne %P/P avant reconstitution des jus)
		// Avec l'exemple du cas pratique sirop de fraise :
		// sucre, sirop de glucose-fructose, eau, jus de fruits à base de
		// concentrés 13% ( fraise 10%, sureau), acidifiant: acide citrique,
		// arôme, colorant: E 129.
		//

		/** FULL Reconstitution **/

		final NodeRef finishedProductNodeRef1 = inWriteTx(() -> {
			logger.debug("/*-- Create finished product --*/");
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Produit fini 1");
			finishedProduct.setLegalName("Legal Produit fini 1");
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setQty(4d);
			finishedProduct.setDensity(1d);
			List<CompoListDataItem> compoList = new ArrayList<>();

			compoList.add(CompoListDataItem.build().withQtyUsed(10d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial7NodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));

			Map<QName, Serializable> props = new HashMap<>();
			props.put(PLMModel.PROP_RECONSTITUTION_RATE, 5d);
			nodeService.addAspect(rawMaterial1NodeRef, PLMModel.ASPECT_RECONSTITUTABLE, props);
			associationService.update(rawMaterial1NodeRef, PLMModel.ASSOC_DILUENT_REF, ing5);
			associationService.update(rawMaterial1NodeRef, PLMModel.ASSOC_TARGET_RECONSTITUTION_REF, ing6);

			finishedProduct.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		// Declare
		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref2").withFormula("ingDefaultFormat = \"{0} {1,number,0.#%}\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref3")
				.withFormula("groupDefaultFormat = \"<b>{0} ({1,number,0.#%}):</b> {2}\"").withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref4").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref5").withFormula("ingTypeDefaultFormat = \"{0}: {2}\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref6").withFormula("subIngsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));

		// └──[root - 0.0 (11.0, vol: 11.0) ]
		// ├──[ing5 french - 5.0 (10.0, vol: 10.0) Detail]
		// │ ├──[ing1 french - 7.0 ( vol : 7.0) ]
		// │ └──[ing4 french - 3.0 ( vol : 3.0) ]
		// └──[Juice - 6.0 (6.0, vol: 6.0) Detail]
		// ├──[ing1 french - 2.0 ( vol : 2.0) ]
		// └──[ing2 french - 4.0 ( vol : 4.0) ]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"epaississant french : ing5 french 54,5% (ing1 french 38,2%, ing4 french 16,4%), epices french : ing6 french (<b>allergen1</b>) 45,5%", Locale.FRENCH);

		/** Partial Reconstitution **/

		final NodeRef finishedProductNodeRef2 = inWriteTx(() -> {
			logger.debug("/*-- Create finished product --*/");
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Produit fini 2");
			finishedProduct.setLegalName("Legal Produit fini 2");
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setQty(4d);
			finishedProduct.setDensity(1d);
			List<CompoListDataItem> compoList = new ArrayList<>();

			compoList.add(CompoListDataItem.build().withQtyUsed(3d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial7NodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));

			Map<QName, Serializable> props = new HashMap<>();
			props.put(PLMModel.PROP_RECONSTITUTION_RATE, 5d);
			nodeService.addAspect(rawMaterial1NodeRef, PLMModel.ASPECT_RECONSTITUTABLE, props);
			associationService.update(rawMaterial1NodeRef, PLMModel.ASSOC_DILUENT_REF, ing5);
			associationService.update(rawMaterial1NodeRef, PLMModel.ASSOC_TARGET_RECONSTITUTION_REF, ing6);

			finishedProduct.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		// └──[root - 0.0 (11.0, vol: 11.0) ]
		// ├──[ing5 french - 5.0 (10.0, vol: 10.0) Detail]
		// │ ├──[ing1 french - 7.0 ( vol : 7.0) ]
		// │ └──[ing4 french - 3.0 ( vol : 3.0) ]
		// └──[Juice - 6.0 (6.0, vol: 6.0) Detail]
		// ├──[ing1 french - 2.0 ( vol : 2.0) ]
		// └──[ing2 french - 4.0 ( vol : 4.0) ]

		checkILL(finishedProductNodeRef2, labelingRuleList, "epices french : ing6 french (<b>allergen1</b>) 93,7%, legal Raw material 1 (<b>allergen1</b>) 6,2%",
				Locale.FRENCH);

		/** Test with priority **/

		final NodeRef finishedProductNodeRef3 = inWriteTx(() -> {
			logger.debug("/*-- Create finished product --*/");
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Produit fini 3");
			finishedProduct.setLegalName("Legal Produit fini 3");
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setQty(4d);
			finishedProduct.setDensity(1d);
			List<CompoListDataItem> compoList = new ArrayList<>();

			compoList.add(CompoListDataItem.build().withQtyUsed(5d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial7NodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial2NodeRef));

			Map<QName, Serializable> props = new HashMap<>();
			props.put(PLMModel.PROP_RECONSTITUTION_RATE, 5d);
			nodeService.addAspect(rawMaterial1NodeRef, PLMModel.ASPECT_RECONSTITUTABLE, props);
			associationService.update(rawMaterial1NodeRef, PLMModel.ASSOC_DILUENT_REF, ing5);
			associationService.update(rawMaterial1NodeRef, PLMModel.ASSOC_TARGET_RECONSTITUTION_REF, ing6);
			props = new HashMap<>();
			props.put(PLMModel.PROP_RECONSTITUTION_RATE, 5d);
			props.put(PLMModel.PROP_RECONSTITUTION_PRIORITY, 2);
			nodeService.addAspect(rawMaterial2NodeRef, PLMModel.ASPECT_RECONSTITUTABLE, props);
			associationService.update(rawMaterial2NodeRef, PLMModel.ASSOC_DILUENT_REF, ing5);
			associationService.update(rawMaterial2NodeRef, PLMModel.ASSOC_TARGET_RECONSTITUTION_REF, ing4);

			finishedProduct.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		checkILL(finishedProductNodeRef3, labelingRuleList, "ing4 french (<b>allergen1</b>) 71,4%, epices french (<b>allergen1</b>), legal Raw material 1 (<b>allergen1</b>) 10,7%",
				Locale.FRENCH);

		// Test allergen rules
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("PrefAllergen").withFormula("disableAllergensForLocales = \"fr\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Langue").withFormula("fr,en").withLabelingRuleType(LabelingRuleType.Locale));

		checkILL(finishedProductNodeRef3, labelingRuleList, "ing4 french 71,4%, epices french, legal Raw material 1 10,7%", Locale.FRENCH);
		checkILL(finishedProductNodeRef3, labelingRuleList, "ing4 english (<b>allergen1</b>) 71.4%, epices english (<b>allergen1</b>), legal Raw material 1 (<b>allergen1</b>) 10.7%",
				Locale.ENGLISH);

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("PrefAllergen2").withFormula("disableAllergensForLocales = \"*\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		checkILL(finishedProductNodeRef3, labelingRuleList, "ing4 english 71.4%, epices english, legal Raw material 1 10.7%", Locale.ENGLISH);
	}

	@Test
	public void testReconstitutionSkippedWhenQtyZero() {

		// #32476 - A reconstitutable raw material used at quantity 0 must not trigger reconstitution
		final NodeRef finishedProductNodeRef = inWriteTx(() -> {
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Produit fini reconstitution qty 0");
			finishedProduct.setLegalName("Legal reconstitution qty 0");
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setQty(4d);
			finishedProduct.setDensity(1d);
			List<CompoListDataItem> compoList = new ArrayList<>();

			compoList.add(CompoListDataItem.build().withQtyUsed(10d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial7NodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(0d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));

			Map<QName, Serializable> props = new HashMap<>();
			props.put(PLMModel.PROP_RECONSTITUTION_RATE, 5d);
			nodeService.addAspect(rawMaterial1NodeRef, PLMModel.ASPECT_RECONSTITUTABLE, props);
			associationService.update(rawMaterial1NodeRef, PLMModel.ASSOC_DILUENT_REF, ing5);
			associationService.update(rawMaterial1NodeRef, PLMModel.ASSOC_TARGET_RECONSTITUTION_REF, ing6);

			finishedProduct.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));

		String label = inWriteTx(() -> {
			ProductData ret = (ProductData) alfrescoRepository.findOne(finishedProductNodeRef);
			ret.getLabelingListView().getLabelingRuleList().clear();
			ret.getLabelingListView().getLabelingRuleList().addAll(labelingRuleList);
			alfrescoRepository.save(ret);
			productService.formulate(ret);
			alfrescoRepository.save(ret);

			StringBuilder sb = new StringBuilder();
			for (IngLabelingListDataItem illDataItem : ret.getLabelingListView().getIngLabelingList()) {
				sb.append(illDataItem.getValue().getValue(Locale.FRENCH));
			}
			return sb.toString();
		});

		// ing6 is the reconstitution target; it must be absent since the reconstitutable raw material qty is 0
		Assert.assertFalse("Reconstitution target should be absent when the raw material qty is 0, label: " + label,
				label.contains("ing6 french"));

		inWriteTx(() -> {
			nodeService.removeAspect(rawMaterial1NodeRef, PLMModel.ASPECT_RECONSTITUTABLE);
			return null;
		});
	}

	/**
	 * #34702 : the sub-ingredients of a raw material are entered as percentages of their parent ingredient. A partly
	 * declared composite used to show its only sub-ingredient at the percentage of the composite itself, whereas the
	 * ingredient list gives 75 % of 70 % = 52.5 %. The label now reads the same percentages as the ingredient list.
	 */
	@Test
	public void testPartiallyDeclaredSubIngIsScaledByItsParent() {
		NodeRef finishedProductNodeRef = inWriteTx(() -> createPartiallyDeclaredCompositeProduct("34702p", 1d));

		checkILL(finishedProductNodeRef, partiallyDeclaredCompositeRules("34702p", false),
				"compose 34702p 70% (enfant 34702p 52,5%), autre 34702p 30%", Locale.FRENCH);
	}

	/**
	 * #34702 : same recipe in a product that loses 15 % of its weight, none of the ingredients carrying an evaporation
	 * rate. Every percentage is concentrated by the yield, the sub-ingredient included : 52.5 / 0.85 = 61.76 %.
	 */
	@Test
	public void testPartiallyDeclaredSubIngIsScaledByItsParentWithYield() {
		NodeRef finishedProductNodeRef = inWriteTx(() -> createPartiallyDeclaredCompositeProduct("34702y", 0.85d));

		checkILL(finishedProductNodeRef, partiallyDeclaredCompositeRules("34702y", true),
				"compose 34702y 82,35% (enfant 34702y 61,76%), autre 34702y 35,29%", Locale.FRENCH);
	}

	private NodeRef createPartiallyDeclaredCompositeProduct(String key, double netQty) {
		IngListDataItem composite = IngListDataItem.build().withQtyPerc(70d)
				.withIngredient(CharactTestHelper.getOrCreateIng(nodeService, "compose " + key));
		List<IngListDataItem> ingList = List.of(composite,
				IngListDataItem.build().withQtyPerc(75d).withIngredient(CharactTestHelper.getOrCreateIng(nodeService, "enfant " + key))
						.withParent(composite),
				IngListDataItem.build().withQtyPerc(30d).withIngredient(CharactTestHelper.getOrCreateIng(nodeService, "autre " + key)));
		RawMaterialData rawMaterial = RawMaterialData.build().withName("MP compose " + key).withQty(1d).withUnit(ProductUnit.kg)
				.withIngList(ingList);
		NodeRef rawMaterialNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef();
		FinishedProductData finishedProduct = FinishedProductData.build().withName("PF compose " + key).withUnit(ProductUnit.kg).withQty(netQty)
				.withCompoList(List.of(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
						.withProduct(rawMaterialNodeRef)));
		return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
	}

	private List<LabelingRuleListDataItem> partiallyDeclaredCompositeRules(String key, boolean withYield) {
		List<LabelingRuleListDataItem> rules = new ArrayList<>();
		rules.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		rules.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.##%} ({2})").withLabelingRuleType(LabelingRuleType.Format));
		rules.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("subIngsDefaultFormat = \"{0} {1,number,0.##%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		if (withYield) {
			rules.add(LabelingRuleListDataItem.build().withName("Param2").withFormula("ingsLabelingWithYield=true")
					.withLabelingRuleType(LabelingRuleType.Prefs));
		}
		rules.add(LabelingRuleListDataItem.build().withName("Detail").withLabelingRuleType(LabelingRuleType.Detail)
				.withComponents(List.of(inReadTx(() -> CharactTestHelper.getOrCreateIng(nodeService, "compose " + key)))).withReplacements(null));
		return rules;
	}

	/**
	 * #34702 : a sub-ingredient brought by two raw materials is declared in the plural. The label reads the
	 * sub-ingredients through rescaled copies of the ingredient list, which must keep the identity the plural
	 * detection relies on.
	 */
	@Test
	public void testSubIngBroughtByTwoRawMaterialsIsPlural() {
		NodeRef finishedProductNodeRef = inWriteTx(() -> {
			NodeRef composite = CharactTestHelper.getOrCreateIng(nodeService, "base 34702pl");
			MLText pluralLegalName = new MLText();
			pluralLegalName.addValue(I18NUtil.getContentLocaleLang(), "noisettes 34702pl");
			pluralLegalName.addValue(Locale.FRENCH, "noisettes 34702pl");
			NodeRef nut = CharactTestHelper.getOrCreateIng(nodeService, "noisette 34702pl");
			nodeService.setProperty(nut, PLMModel.PROP_PLURAL_LEGAL_NAME, pluralLegalName);

			List<CompoListDataItem> compoList = new ArrayList<>();
			for (String rawMaterialName : List.of("MP base A 34702pl", "MP base B 34702pl")) {
				IngListDataItem parent = IngListDataItem.build().withQtyPerc(100d).withIngredient(composite);
				RawMaterialData rawMaterial = RawMaterialData.build().withName(rawMaterialName).withQty(1d).withUnit(ProductUnit.kg)
						.withIngList(List.of(parent, IngListDataItem.build().withQtyPerc(100d).withIngredient(nut).withParent(parent)));
				compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
						.withProduct(alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial).getNodeRef()));
			}
			FinishedProductData finishedProduct = FinishedProductData.build().withName("PF pluriel 34702pl").withUnit(ProductUnit.kg).withQty(2d)
					.withCompoList(compoList);
			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		List<LabelingRuleListDataItem> rules = new ArrayList<>();
		rules.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		rules.add(LabelingRuleListDataItem.build().withName("Detail").withLabelingRuleType(LabelingRuleType.Detail)
				.withComponents(List.of(inReadTx(() -> CharactTestHelper.getOrCreateIng(nodeService, "base 34702pl")))).withReplacements(null));

		String label = getFirstIll(formulateWithLabelingRules(finishedProductNodeRef, rules), Locale.FRENCH);

		Assert.assertTrue("The sub-ingredient brought by two raw materials must be plural, label: " + label,
				label.toLowerCase(Locale.FRENCH).contains("noisettes 34702pl"));
	}

	/**
	 * #37354 : the legal name declaration chosen on the compo line of a reconstitutable raw material turns its
	 * reconstitution off. The raw material is declared as it is used and its diluent stays on the label.
	 */
	@Test
	public void testLegalNameDeclarationTurnsReconstitutionOff() {
		NodeRef finishedProductNodeRef = createReconstitutionProduct("Produit fini 37354 lib legal", DeclarationType.DoNotDetails);
		try {
			String label = renderReconstitutionLabel(finishedProductNodeRef, new ArrayList<>());

			Assert.assertFalse("The reconstitution target must be absent, label: " + label, label.contains("ing6 french"));
			Assert.assertTrue("The raw material must be declared by its legal name, label: " + label, label.contains("Legal Raw material 1"));
		} finally {
			removeReconstitution();
		}
	}

	/**
	 * #37354 : a "do not detail" labeling rule targeting a reconstitutable raw material turns its reconstitution off
	 * as well, the compo line staying declared.
	 */
	@Test
	public void testDoNotDetailsRuleTurnsReconstitutionOff() {
		NodeRef finishedProductNodeRef = createReconstitutionProduct("Produit fini 37354 regle", DeclarationType.Declare);
		try {
			List<LabelingRuleListDataItem> rules = new ArrayList<>();
			rules.add(LabelingRuleListDataItem.build().withName("Lib legal").withLabelingRuleType(LabelingRuleType.DoNotDetails)
					.withComponents(List.of(rawMaterial1NodeRef)).withReplacements(null));

			String label = renderReconstitutionLabel(finishedProductNodeRef, rules);

			Assert.assertFalse("The reconstitution target must be absent, label: " + label, label.contains("ing6 french"));
			Assert.assertTrue("The raw material must be declared by its legal name, label: " + label, label.contains("Legal Raw material 1"));
		} finally {
			removeReconstitution();
		}
	}

	/**
	 * #37354 : without reconstitution, the water loss set on the water of the diluent raw material is still applied.
	 * <pre>
	 * 1 kg of powder + 4 kg of water in, 4.5 kg net : the water loses 0.5 kg
	 * water 3.5 / 4.5 = 77.8 %, powder 1 / 4.5 = 22.2 %
	 * </pre>
	 */
	@Test
	public void testWaterLossIsKeptWhenReconstitutionIsOff() {
		NodeRef finishedProductNodeRef = inWriteTx(this::createRehydratedProduct);

		List<LabelingRuleListDataItem> rules = new ArrayList<>();
		rules.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		rules.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%}").withLabelingRuleType(LabelingRuleType.Format));
		rules.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true").withLabelingRuleType(LabelingRuleType.Prefs));

		checkILL(finishedProductNodeRef, rules, "eau 37354 77,8%, poudre 37354 22,2%", Locale.FRENCH);
	}

	private NodeRef createReconstitutionProduct(String name, DeclarationType reconstitutableDeclarationType) {
		return inWriteTx(() -> {
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName(name);
			finishedProduct.setLegalName("Legal " + name);
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setQty(4d);
			finishedProduct.setDensity(1d);
			finishedProduct.getCompoListView().setCompoList(List.of(
					CompoListDataItem.build().withQtyUsed(10d).withUnit(ProductUnit.kg).withLossPerc(0d).withDeclarationType(DeclarationType.Declare)
							.withProduct(rawMaterial7NodeRef),
					CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
							.withDeclarationType(reconstitutableDeclarationType).withProduct(rawMaterial1NodeRef)));

			Map<QName, Serializable> props = new HashMap<>();
			props.put(PLMModel.PROP_RECONSTITUTION_RATE, 5d);
			nodeService.addAspect(rawMaterial1NodeRef, PLMModel.ASPECT_RECONSTITUTABLE, props);
			associationService.update(rawMaterial1NodeRef, PLMModel.ASSOC_DILUENT_REF, ing5);
			associationService.update(rawMaterial1NodeRef, PLMModel.ASSOC_TARGET_RECONSTITUTION_REF, ing6);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});
	}

	private String renderReconstitutionLabel(NodeRef finishedProductNodeRef, List<LabelingRuleListDataItem> rules) {
		rules.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		return getFirstIll(formulateWithLabelingRules(finishedProductNodeRef, rules), Locale.FRENCH);
	}

	private void removeReconstitution() {
		inWriteTx(() -> {
			nodeService.removeAspect(rawMaterial1NodeRef, PLMModel.ASPECT_RECONSTITUTABLE);
			return null;
		});
	}

	private NodeRef createRehydratedProduct() {
		NodeRef water = CharactTestHelper.getOrCreateIng(nodeService, "eau 37354");
		if (!nodeService.hasAspect(water, PLMModel.ASPECT_WATER)) {
			nodeService.addAspect(water, PLMModel.ASPECT_WATER, null);
		}
		NodeRef driedFruit = CharactTestHelper.getOrCreateIng(nodeService, "fruit sec 37354");
		NodeRef fruit = CharactTestHelper.getOrCreateIng(nodeService, "fruit 37354");

		RawMaterialData waterRawMaterial = RawMaterialData.build().withName("MP eau 37354").withQty(1d).withUnit(ProductUnit.kg)
				.withIngList(List.of(IngListDataItem.build().withQtyPerc(100d).withIngredient(water)));
		NodeRef waterNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), waterRawMaterial).getNodeRef();

		RawMaterialData powder = RawMaterialData.build().withName("MP poudre 37354").withQty(1d).withUnit(ProductUnit.kg)
				.withIngList(List.of(IngListDataItem.build().withQtyPerc(100d).withIngredient(driedFruit)));
		powder.setLegalName("poudre 37354");
		NodeRef powderNodeRef = alfrescoRepository.create(getTestFolderNodeRef(), powder).getNodeRef();

		Map<QName, Serializable> props = new HashMap<>();
		props.put(PLMModel.PROP_RECONSTITUTION_RATE, 5d);
		nodeService.addAspect(powderNodeRef, PLMModel.ASPECT_RECONSTITUTABLE, props);
		associationService.update(powderNodeRef, PLMModel.ASSOC_DILUENT_REF, water);
		associationService.update(powderNodeRef, PLMModel.ASSOC_TARGET_RECONSTITUTION_REF, fruit);

		FinishedProductData finishedProduct = FinishedProductData.build().withName("PF rehydrate 37354").withUnit(ProductUnit.kg).withQty(4.5d)
				.withCompoList(List.of(
						CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.DoNotDetails)
								.withProduct(powderNodeRef),
						CompoListDataItem.build().withQtyUsed(4d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
								.withProduct(waterNodeRef)));
		return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
	}

	@Test
	public void testRenderAllergens() {

		final NodeRef finishedProductNodeRef = inWriteTx(() -> {
			logger.debug("/*-- Create finished product --*/");
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Produit fini 2");
			finishedProduct.setLegalName("Legal Produit fini 2");
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setQty(4d);
			finishedProduct.setDensity(1d);
			List<CompoListDataItem> compoList = new ArrayList<>();

			compoList.add(CompoListDataItem.build().withQtyUsed(3d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial7NodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial2NodeRef));

			finishedProduct.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		// Declare
		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();
		labelingRuleList.add(
				LabelingRuleListDataItem.build().withName("Rendu").withFormula("renderAllergens()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rendu2").withFormula("renderInvoluntaryAllergens()")
				.withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rendu3").withFormula("renderInvoluntaryAllergenInProcess()")
				.withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rendu4").withFormula("renderInvoluntaryInRawMaterial()")
				.withLabelingRuleType(LabelingRuleType.Render));

		checkILL(finishedProductNodeRef, labelingRuleList, "allergen1", Locale.FRENCH, "Rendu");
		checkILL(finishedProductNodeRef, labelingRuleList, "allergen2", Locale.FRENCH, "Rendu2");
		checkILL(finishedProductNodeRef, labelingRuleList, "", Locale.FRENCH, "Rendu3");
		checkILL(finishedProductNodeRef, labelingRuleList, "allergen2", Locale.FRENCH, "Rendu4");

	}

	@Test
	public void testRenderAllergenInvoluntaryOtherLegalName() {

		final NodeRef parentAllergen = inWriteTx(() -> {
			Map<QName, Serializable> properties = new HashMap<>();
			properties.put(BeCPGModel.PROP_CHARACT_NAME, "Fruits a coque");
			properties.put(PLMModel.PROP_ALLERGEN_TYPE, "Major");
			MLText othersLegalName = new MLText();
			othersLegalName.addValue(Locale.FRENCH, "autres fruits a coque");
			properties.put(PLMModel.PROP_ALLERGEN_INVOLUNTARY_OTHER_LEGAL_NAME, othersLegalName);

			NodeRef parent = nodeService
					.createNode(getTestFolderNodeRef(), org.alfresco.model.ContentModel.ASSOC_CONTAINS,
							QName.createQName(org.alfresco.service.namespace.NamespaceService.CONTENT_MODEL_1_0_URI, "fruitsACoque"),
							PLMModel.TYPE_ALLERGEN, properties)
					.getChildRef();

			associationService.update(parent, PLMModel.ASSOC_ALLERGENSUBSETS, Arrays.asList(allergen1, allergen2));
			return parent;
		});

		final NodeRef finishedProductNodeRef = inWriteTx(() -> {
			logger.debug("/*-- Create finished product (allergenOthersLegalName) --*/");
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Produit fini Allergen Others");
			finishedProduct.setLegalName("Legal Produit fini Allergen Others");
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setQty(4d);
			finishedProduct.setDensity(1d);
			List<CompoListDataItem> compoList = new ArrayList<>();

			compoList.add(CompoListDataItem.build().withQtyUsed(3d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial7NodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial2NodeRef));

			finishedProduct.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();
		labelingRuleList.add(
				LabelingRuleListDataItem.build().withName("Rendu").withFormula("renderAllergens()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rendu2").withFormula("renderInvoluntaryAllergens()")
				.withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rendu4").withFormula("renderInvoluntaryInRawMaterial()")
				.withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Langue").withFormula("fr,en")
				.withLabelingRuleType(LabelingRuleType.Locale));

		checkILL(finishedProductNodeRef, labelingRuleList, "allergen1", Locale.FRENCH, "Rendu");
		checkILL(finishedProductNodeRef, labelingRuleList, "allergen1", Locale.ENGLISH, "Rendu");

		checkILL(finishedProductNodeRef, labelingRuleList, "autres fruits a coque", Locale.FRENCH, "Rendu2");
		checkILL(finishedProductNodeRef, labelingRuleList, "autres fruits a coque", Locale.ENGLISH, "Rendu2");

		checkILL(finishedProductNodeRef, labelingRuleList, "autres fruits a coque", Locale.FRENCH, "Rendu4");
		checkILL(finishedProductNodeRef, labelingRuleList, "autres fruits a coque", Locale.ENGLISH, "Rendu4");

		inWriteTx(() -> {
			nodeService.setProperty(allergen2, PLMModel.PROP_ALLERGEN_TYPE, "Minor");
			return null;
		});

		checkILL(finishedProductNodeRef, labelingRuleList, "autres fruits a coque", Locale.FRENCH, "Rendu2");
		checkILL(finishedProductNodeRef, labelingRuleList, "autres fruits a coque", Locale.FRENCH, "Rendu4");

		inWriteTx(() -> {
			nodeService.setProperty(allergen2, PLMModel.PROP_ALLERGEN_TYPE, "Major");
			associationService.update(parentAllergen, PLMModel.ASSOC_ALLERGENSUBSETS, Collections.emptyList());
			return null;
		});

		checkILL(finishedProductNodeRef, labelingRuleList, "allergen2", Locale.FRENCH, "Rendu2");
		checkILL(finishedProductNodeRef, labelingRuleList, "allergen2", Locale.ENGLISH, "Rendu2");
	}

	@Test
	public void testRenderAllergenInvoluntaryOtherLegalNameMinor() {

	        inWriteTx(() -> {
	                Map<QName, Serializable> properties = new HashMap<>();
	                properties.put(BeCPGModel.PROP_CHARACT_NAME, "Fruits a coque");
	                properties.put(PLMModel.PROP_ALLERGEN_TYPE, "Major");
	                MLText othersLegalName = new MLText();
	                othersLegalName.addValue(Locale.FRENCH, "autres fruits a coque");
	                properties.put(PLMModel.PROP_ALLERGEN_INVOLUNTARY_OTHER_LEGAL_NAME, othersLegalName);

	                NodeRef parent = nodeService
	                                .createNode(getTestFolderNodeRef(), org.alfresco.model.ContentModel.ASSOC_CONTAINS,
	                                                QName.createQName(org.alfresco.service.namespace.NamespaceService.CONTENT_MODEL_1_0_URI, "fruitsACoque"),
	                                                PLMModel.TYPE_ALLERGEN, properties)
	                                .getChildRef();

	                associationService.update(parent, PLMModel.ASSOC_ALLERGENSUBSETS, Arrays.asList(allergen1, allergen2));
	                return parent;
	        });

	        inWriteTx(() -> {
	                nodeService.setProperty(allergen1, PLMModel.PROP_ALLERGEN_TYPE, "Minor");
	                nodeService.setProperty(allergen2, PLMModel.PROP_ALLERGEN_TYPE, "Minor");
	                return null;
	        });

	        final NodeRef finishedProductNodeRef = inWriteTx(() -> {
	                logger.debug("/*-- Create finished product (allergenOthersLegalName minor) --*/");
	                FinishedProductData finishedProduct = new FinishedProductData();
	                finishedProduct.setName("Produit fini Allergen Others Minor");
	                finishedProduct.setLegalName("Legal Produit fini Allergen Others Minor");
	                finishedProduct.setUnit(ProductUnit.kg);
	                finishedProduct.setQty(4d);
	                finishedProduct.setDensity(1d);
	                List<CompoListDataItem> compoList = new ArrayList<>();

	                RawMaterialData rmInVol = new RawMaterialData();
	                rmInVol.setName("RM InVol");
	                List<AllergenListDataItem> allergenListInVol = new ArrayList<>();
	                allergenListInVol.add(AllergenListDataItem.build().withAllergen(allergen1).withInVoluntary(true).withQtyPerc(1d));
	                allergenListInVol.add(AllergenListDataItem.build().withAllergen(allergen2).withInVoluntary(true).withQtyPerc(1d));
	                rmInVol.setAllergenList(allergenListInVol);
	                NodeRef rmInVolRef = alfrescoRepository.create(getTestFolderNodeRef(), rmInVol).getNodeRef();

	                compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
	                                .withDeclarationType(DeclarationType.Declare).withProduct(rmInVolRef));

	                finishedProduct.getCompoListView().setCompoList(compoList);
	                return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
	        });

	        List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();
	        labelingRuleList.add(
	                        LabelingRuleListDataItem.build().withName("Rendu").withFormula("renderAllergens()").withLabelingRuleType(LabelingRuleType.Render));
	        labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rendu2").withFormula("renderInvoluntaryAllergens()")
	                        .withLabelingRuleType(LabelingRuleType.Render));
	        labelingRuleList.add(LabelingRuleListDataItem.build().withName("Langue").withFormula("fr_FR,en")
	                        .withLabelingRuleType(LabelingRuleType.Locale));

	        // No voluntary allergens, renderAllergens() should be empty
	        checkILL(finishedProductNodeRef, labelingRuleList, "", Locale.FRANCE, "Rendu");

	        // allergen1 and allergen2 are Minor type, so they are not included in involuntary allergen list for labeling
	        // (only Major allergens are displayed on labels)
	        checkILL(finishedProductNodeRef, labelingRuleList, "", Locale.FRANCE, "Rendu2");
	        checkILL(finishedProductNodeRef, labelingRuleList, "", Locale.ENGLISH, "Rendu2");
	}

	@Test
	public void testRenderAllergenInvoluntaryOtherLegalNameMinorVoluntary() {

		 inWriteTx(() -> {
			Map<QName, Serializable> properties = new HashMap<>();
			properties.put(BeCPGModel.PROP_CHARACT_NAME, "Fruits a coque");
			properties.put(PLMModel.PROP_ALLERGEN_TYPE, "Major");
			MLText othersLegalName = new MLText();
			othersLegalName.addValue(Locale.FRENCH, "autres fruits a coque");
			properties.put(PLMModel.PROP_ALLERGEN_INVOLUNTARY_OTHER_LEGAL_NAME, othersLegalName);

			NodeRef parent = nodeService
					.createNode(getTestFolderNodeRef(), org.alfresco.model.ContentModel.ASSOC_CONTAINS,
							QName.createQName(org.alfresco.service.namespace.NamespaceService.CONTENT_MODEL_1_0_URI, "fruitsACoque"),
							PLMModel.TYPE_ALLERGEN, properties)
					.getChildRef();

			associationService.update(parent, PLMModel.ASSOC_ALLERGENSUBSETS, Arrays.asList(allergen1, allergen2));
			return parent;
		});

		inWriteTx(() -> {
			nodeService.setProperty(allergen1, PLMModel.PROP_ALLERGEN_TYPE, "Minor");
			nodeService.setProperty(allergen2, PLMModel.PROP_ALLERGEN_TYPE, "Minor");
			return null;
		});

		final NodeRef finishedProductNodeRef = inWriteTx(() -> {
			logger.debug("/*-- Create finished product (allergenOthersLegalName minor voluntary) --*/");
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Produit fini Allergen Others Minor Vol");
			finishedProduct.setLegalName("Legal Produit fini Allergen Others Minor Vol");
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setQty(4d);
			finishedProduct.setDensity(1d);
			List<CompoListDataItem> compoList = new ArrayList<>();

			RawMaterialData rmVol = new RawMaterialData();
			rmVol.setName("RM Vol");
			List<AllergenListDataItem> allergenListVol = new ArrayList<>();
			allergenListVol.add(AllergenListDataItem.build().withAllergen(allergen1).withVoluntary(true).withQtyPerc(1d));
			rmVol.setAllergenList(allergenListVol);
			NodeRef rmVolRef = alfrescoRepository.create(getTestFolderNodeRef(), rmVol).getNodeRef();

			RawMaterialData rmInVol = new RawMaterialData();
			rmInVol.setName("RM InVol");
			List<AllergenListDataItem> allergenListInVol = new ArrayList<>();
			allergenListInVol.add(AllergenListDataItem.build().withAllergen(allergen2).withInVoluntary(true).withQtyPerc(1d));
			rmInVol.setAllergenList(allergenListInVol);
			NodeRef rmInVolRef = alfrescoRepository.create(getTestFolderNodeRef(), rmInVol).getNodeRef();

			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rmVolRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rmInVolRef));

			finishedProduct.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();
		labelingRuleList.add(
				LabelingRuleListDataItem.build().withName("Rendu").withFormula("renderAllergens()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rendu2").withFormula("renderInvoluntaryAllergens()")
				.withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Langue").withFormula("fr_FR,en")
				.withLabelingRuleType(LabelingRuleType.Locale));

		// allergen1 is minor, so renderAllergens() should be empty
		checkILL(finishedProductNodeRef, labelingRuleList, "", Locale.FRANCE, "Rendu");

		// allergen2 is minor, but it should be grouped under "autres fruits a coque" because allergen1 (same family) is voluntary
		checkILL(finishedProductNodeRef, labelingRuleList, "autres fruits a coque", Locale.FRANCE, "Rendu2");
		checkILL(finishedProductNodeRef, labelingRuleList, "autres fruits a coque", Locale.ENGLISH, "Rendu2");
	}

	/**
	 * Reproduces ticket #33442 on Camille's dev product: the parent allergen ("Fruits a coque") is added
	 * MANUALLY on the finished product as both voluntary AND involuntary, the involuntary minor child
	 * ("Noisette") is added MANUALLY (no raw-material source), and the voluntary presence of the family
	 * comes from a real composition ingredient ("Amande"). The involuntary render must still group the
	 * minor child under "autres fruits a coque".
	 */
	@Test
	public void testRenderAllergenInvoluntaryOtherLegalNameMinorVoluntaryManual() {

		final NodeRef parentAllergen = inWriteTx(() -> {
			Map<QName, Serializable> properties = new HashMap<>();
			properties.put(BeCPGModel.PROP_CHARACT_NAME, "Fruits a coque");
			properties.put(PLMModel.PROP_ALLERGEN_TYPE, "Major");
			MLText othersLegalName = new MLText();
			othersLegalName.addValue(Locale.FRENCH, "autres fruits a coque");
			properties.put(PLMModel.PROP_ALLERGEN_INVOLUNTARY_OTHER_LEGAL_NAME, othersLegalName);

			NodeRef parent = nodeService
					.createNode(getTestFolderNodeRef(), org.alfresco.model.ContentModel.ASSOC_CONTAINS,
							QName.createQName(org.alfresco.service.namespace.NamespaceService.CONTENT_MODEL_1_0_URI, "fruitsACoqueManual"),
							PLMModel.TYPE_ALLERGEN, properties)
					.getChildRef();

			// allergen1 = Amande (voluntary via composition), allergen2 = Noisette (manual involuntary child)
			associationService.update(parent, PLMModel.ASSOC_ALLERGENSUBSETS, Arrays.asList(allergen1, allergen2));
			return parent;
		});

		inWriteTx(() -> {
			nodeService.setProperty(allergen1, PLMModel.PROP_ALLERGEN_TYPE, "Minor");
			nodeService.setProperty(allergen2, PLMModel.PROP_ALLERGEN_TYPE, "Minor");
			return null;
		});

		final NodeRef finishedProductNodeRef = inWriteTx(() -> {
			logger.debug("/*-- Create finished product (allergenOthersLegalName minor voluntary manual) --*/");
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Produit fini Allergen Others Minor Vol Manual");
			finishedProduct.setLegalName("Legal Produit fini Allergen Others Minor Vol Manual");
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setQty(4d);
			finishedProduct.setDensity(1d);

			// Composition brings allergen1 (Amande) as voluntary presence (real ingredient)
			RawMaterialData rmVol = new RawMaterialData();
			rmVol.setName("RM Vol Amande");
			List<AllergenListDataItem> allergenListVol = new ArrayList<>();
			allergenListVol.add(AllergenListDataItem.build().withAllergen(allergen1).withVoluntary(true).withQtyPerc(1d));
			rmVol.setAllergenList(allergenListVol);
			NodeRef rmVolRef = alfrescoRepository.create(getTestFolderNodeRef(), rmVol).getNodeRef();

			List<CompoListDataItem> compoList = new ArrayList<>();
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rmVolRef));
			finishedProduct.getCompoListView().setCompoList(compoList);

			// Manual allergen declarations on the finished product (as Camille does):
			// - the involuntary minor child "Noisette" entered by hand (no source)
			// - the parent "Fruits a coque" flagged both voluntary and involuntary by hand
			List<AllergenListDataItem> manualAllergens = new ArrayList<>();
			manualAllergens.add(AllergenListDataItem.build().withAllergen(allergen2).withInVoluntary(true).withIsManual(true));
			manualAllergens.add(AllergenListDataItem.build().withAllergen(parentAllergen).withVoluntary(true).withInVoluntary(true)
					.withIsManual(true));
			finishedProduct.setAllergenList(manualAllergens);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();
		labelingRuleList.add(
				LabelingRuleListDataItem.build().withName("Rendu").withFormula("renderAllergens()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rendu2").withFormula("renderInvoluntaryAllergens()")
				.withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Langue").withFormula("fr_FR,en")
				.withLabelingRuleType(LabelingRuleType.Locale));

		// The manually-entered minor involuntary child must be grouped under "autres fruits a coque"
		// because the family is voluntary (Amande from composition + parent flagged voluntary manually).
		checkILL(finishedProductNodeRef, labelingRuleList, "autres fruits a coque", Locale.FRANCE, "Rendu2");
		checkILL(finishedProductNodeRef, labelingRuleList, "autres fruits a coque", Locale.ENGLISH, "Rendu2");

		inWriteTx(() -> {
			associationService.update(parentAllergen, PLMModel.ASSOC_ALLERGENSUBSETS, Collections.emptyList());
			return null;
		});
	}

	@Test
	public void testManualInvoluntaryAllergenWithZeroComposition() {
		final NodeRef finishedProductNodeRef = inWriteTx(() -> {
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Zero Compo Manual Allergen Product");
			finishedProduct.setLegalName("Legal Zero Compo Manual Allergen Product");
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setQty(1d);
			finishedProduct.setDensity(1d);

			List<AllergenListDataItem> allergenList = new ArrayList<>();
			allergenList.add(AllergenListDataItem.build()
					.withAllergen(allergen1)
					.withInVoluntary(true)
					.withIsManual(true));
			finishedProduct.setAllergenList(allergenList);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		inReadTx(() -> {
			FinishedProductData product = (FinishedProductData) alfrescoRepository.findOne(finishedProductNodeRef);
			Assert.assertNotNull(product);
			List<AllergenListDataItem> list = product.getAllergenList();
			Assert.assertFalse(list.isEmpty());
			AllergenListDataItem item = list.get(0);
			Assert.assertEquals(allergen1, item.getAllergen());
			Assert.assertTrue(item.getInVoluntary());
			return null;
		});
	}

	@Test
	public void testDisableAllergenDetection() {

		final NodeRef finishedProductNodeRef = inWriteTx(() -> {
			logger.debug("/*-- Create finished product --*/");
			
			// Create custom raw materials with UPPERCASE allergen names in legal names to trigger ALLERGEN_DETECTION_PATTERN
			RawMaterialData rawMat1 = new RawMaterialData();
			rawMat1.setName("Raw material allergen test 1");
			MLText legalName1 = new MLText("legal Raw material with ALLERG");
			legalName1.addValue(Locale.FRENCH, "legal Raw material with ALLERG");
			rawMat1.setLegalName(legalName1);
			rawMat1.setDensity(1d);
			List<AllergenListDataItem> allergenList = new ArrayList<>();
			allergenList.add(AllergenListDataItem.build().withAllergen(allergen1).withVoluntary(true).withQtyPerc(100d));
			rawMat1.setAllergenList(allergenList);
			
			NodeRef rawMat1Ref = alfrescoRepository.create(getTestFolderNodeRef(), rawMat1).getNodeRef();
			
			RawMaterialData rawMat2 = new RawMaterialData();
			rawMat2.setName("Raw material allergen test 2");
			MLText legalName2 = new MLText("legal Raw material with ALLERG");
			legalName2.addValue(Locale.FRENCH, "legal Raw material with ALLERG");
			rawMat2.setLegalName(legalName2);
			rawMat2.setDensity(1d);
			rawMat2.setAllergenList(allergenList);
			NodeRef rawMat2Ref = alfrescoRepository.create(getTestFolderNodeRef(), rawMat2).getNodeRef();
			
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Test Allergen Detection");
			finishedProduct.setLegalName("Legal Test");
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setQty(2d);
			finishedProduct.setDensity(1d);
			List<CompoListDataItem> compoList = new ArrayList<>();

			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.DoNotDetails).withProduct(rawMat1Ref));
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.DoNotDetails).withProduct(rawMat2Ref));

			finishedProduct.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		// Test with allergen detection enabled (default) - UPPERCASE words get wrapped in bold tags
		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()")
				.withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%}")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Langue").withFormula("fr")
				.withLabelingRuleType(LabelingRuleType.Locale));

		checkILL(finishedProductNodeRef, labelingRuleList, "legal Raw material with <b>ALLERG</b> 100%",
				Locale.FRENCH);

		// Test with allergen detection disabled - UPPERCASE words stay as-is (no bold wrapping)
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("DisableAllergenDetection")
				.withFormula("disableAllergenDetection = true").withLabelingRuleType(LabelingRuleType.Prefs));

		checkILL(finishedProductNodeRef, labelingRuleList, "legal Raw material with ALLERG (<b>allergen1</b>) 100%",
				Locale.FRENCH);

		// Test re-enabling allergen detection - UPPERCASE words get wrapped in bold tags again
		labelingRuleList.clear();
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()")
				.withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%}")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Langue").withFormula("fr")
				.withLabelingRuleType(LabelingRuleType.Locale));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("EnableAllergenDetection")
				.withFormula("disableAllergenDetection = false").withLabelingRuleType(LabelingRuleType.Prefs));

		checkILL(finishedProductNodeRef, labelingRuleList, "legal Raw material with <b>ALLERG</b> 100%",
				Locale.FRENCH);
	}


	@Test
	public void testSPELFormula() {

		final NodeRef finishedProductNodeRef = inWriteTx(() -> {
			logger.debug("/*-- Create finished product --*/");
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Produit fini 2");
			finishedProduct.setLegalName("Legal Produit fini 2");
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setQty(4d);
			finishedProduct.setDensity(1d);
			List<CompoListDataItem> compoList = new ArrayList<>();

			compoList.add(CompoListDataItem.build().withQtyUsed(3d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial7NodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial2NodeRef));

			finishedProduct.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		// Declare
		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("entity.name+\"-\"+renderAllergens()")
				.withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rendu2").withFormula("var a=3;\n#a+\"-\"+renderInvoluntaryAllergens()")
				.withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rendu3").withFormula("locale").withLabelingRuleType(LabelingRuleType.Render));

		checkILL(finishedProductNodeRef, labelingRuleList, "Produit fini 2-allergen1", Locale.FRENCH, "Rendu");
		checkILL(finishedProductNodeRef, labelingRuleList, "3-allergen2", Locale.FRENCH, "Rendu2");
		checkILL(finishedProductNodeRef, labelingRuleList, "fr", Locale.FRENCH, "Rendu3");
	}

	@Test
	public void testRawMaterialIngType() {

		final NodeRef finishedProductNodeRef1 = inWriteTx(() -> {
			logger.debug("/*-- Create finished product --*/");
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Produit fini 1");
			finishedProduct.setLegalName("Legal Produit fini 1");
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setQty(4d);
			finishedProduct.setDensity(1d);
			List<CompoListDataItem> compoList = new ArrayList<>();

			compoList.add(CompoListDataItem.build().withQtyUsed(10d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.DoNotDetails).withProduct(rawMaterial7NodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));

			Map<QName, Serializable> props = new HashMap<>();
			props.put(PLMModel.PROP_ING_TYPE_V2, ingType2);
			nodeService.addAspect(rawMaterial7NodeRef, PLMModel.ASPECT_ING_TYPE, props);

			finishedProduct.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		// Declare
		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref2").withFormula("ingDefaultFormat = \"{0} {1,number,0.#%}\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref3")
				.withFormula("groupDefaultFormat = \"<b>{0} ({1,number,0.#%}):</b> {2}\"").withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref4").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref5").withFormula("ingTypeDefaultFormat = \"{0}: {2};\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref6").withFormula("subIngsDefaultFormat = \"{0} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));

		checkILL(finishedProductNodeRef1, labelingRuleList, "epices french : legal Raw material 7 90,9% ;, ing2 french 6,1%, ing1 french 3%",
				Locale.FRENCH);

		inWriteTx(() -> {
			nodeService.removeAspect(rawMaterial7NodeRef, PLMModel.ASPECT_ING_TYPE);
			return null;
		});
	}

	@Test
	public void testThresholdRules() {

		final NodeRef finishedProductNodeRef1 = inWriteTx(() -> {
			logger.debug("/*-- Create finished product --*/");
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Produit fini 1");
			finishedProduct.setLegalName("Legal Produit fini 1");
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setQty(4d);
			finishedProduct.setDensity(1d);
			List<CompoListDataItem> compoList = new ArrayList<>();

			compoList.add(CompoListDataItem.build().withQtyUsed(10d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.DoNotDetails).withProduct(rawMaterial7NodeRef));
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));

			Map<QName, Serializable> props = new HashMap<>();
			props.put(PLMModel.PROP_ING_TYPE_V2, ingType2);
			nodeService.addAspect(rawMaterial7NodeRef, PLMModel.ASPECT_ING_TYPE, props);

			finishedProduct.getCompoListView().setCompoList(compoList);
			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		// Declare
		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref2").withFormula("ingDefaultFormat = \"{0} {1,number,0.#%}\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref3")
				.withFormula("groupDefaultFormat = \"<b>{0} ({1,number,0.#%}):</b> {2}\"").withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref4").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref5").withFormula("ingTypeDefaultFormat = \"{0}: {2};\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref6").withFormula("subIngsDefaultFormat = \"{0} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Threshold").withFormula("6.2")
				.withLabelingRuleType(LabelingRuleType.DeclareThreshold).withComponents(Arrays.asList(ing2)));

		checkILL(finishedProductNodeRef1, labelingRuleList, "epices french : legal Raw material 7 90,9% ;, ing1 french 3%", Locale.FRENCH);

		labelingRuleList = new ArrayList<>();

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref2").withFormula("ingDefaultFormat = \"{0} {1,number,0.#%}\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref3")
				.withFormula("groupDefaultFormat = \"<b>{0} ({1,number,0.#%}):</b> {2}\"").withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref4").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref5").withFormula("ingTypeDefaultFormat = \"{0}: {2};\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref6").withFormula("subIngsDefaultFormat = \"{0} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Threshold").withFormula("6.0")
				.withLabelingRuleType(LabelingRuleType.DeclareThreshold).withComponents(Arrays.asList(ing2)));

		checkILL(finishedProductNodeRef1, labelingRuleList, "epices french : legal Raw material 7 90,9% ;, ing2 french 6,1%, ing1 french 3%",
				Locale.FRENCH);

		labelingRuleList = new ArrayList<>();

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref2").withFormula("ingDefaultFormat = \"{0} {1,number,0.#%}\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref3")
				.withFormula("groupDefaultFormat = \"<b>{0} ({1,number,0.#%}):</b> {2}\"").withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref4").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref5").withFormula("ingTypeDefaultFormat = \"{0}: {2};\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Pref6").withFormula("subIngsDefaultFormat = \"{0} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));

		labelingRuleList.add(
				LabelingRuleListDataItem.build().withName("Threshold").withFormula("6.2").withLabelingRuleType(LabelingRuleType.DeclareThreshold));

		checkILL(finishedProductNodeRef1, labelingRuleList, "epices french : legal Raw material 7 90,9% ;", Locale.FRENCH);

		inWriteTx(() -> {
			nodeService.removeAspect(rawMaterial7NodeRef, PLMModel.ASPECT_ING_TYPE);
			return null;
		});
	}

	@Test
	public void testAggregateAndRename() {

		// Par défaut
		// └──[root - 0.0 (2.0)]
		// ├──[pâte french - 1.0 (3.0)]
		// │ ├──[ing1 french - 0.33333333333333337]
		// │ ├──[ing2 french - 0.6666666666666667]
		// │ └──[legal Raw material 12 - 2.0 (2.0)]
		// │ ├──[ing1 french - 0.5]
		// │ └──[ing2 french - 1.5]
		// └──[garniture french - 1.0 (6.0)]
		// ├──[ing3 french - 5.0]
		// └──[ing4 french - 1.0]

		final NodeRef finishedProductNodeRef1 = inWriteTx(() -> {
			logger.debug("/*-- Create finished product --*/");

			// Create finished product using builders
			FinishedProductData finishedProduct = FinishedProductData.build().withName("Aggr Etiq Test 1").withLegalName("Aggr Etiq Test 1")
					.withUnit(ProductUnit.kg).withQty(3d).withDensity(1d)
					.withCompoList(Arrays.asList(
							CompoListDataItem.build().withQtyUsed(2d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.DoNotDetails)
									.withProduct(rawMaterial1NodeRef),
							CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.DoNotDetails)
									.withProduct(rawMaterial2NodeRef)));

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		// Declare
		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format).withComponents(Arrays.asList(rawMaterial1NodeRef, rawMaterial2NodeRef)));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Aggregate 1").withLabelingRuleType(LabelingRuleType.DoNotDetails)
				.withComponents(Arrays.asList(rawMaterial1NodeRef, rawMaterial2NodeRef))
				.withReplacements(Collections.singletonList(rawMaterial2NodeRef)));

		checkILL(finishedProductNodeRef1, labelingRuleList, "legal Raw material 2 (<b>allergen1</b>) 100%", Locale.FRENCH);

		labelingRuleList.clear();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format).withComponents(Arrays.asList(rawMaterial1NodeRef, rawMaterial2NodeRef)));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rename 1").withLabelingRuleType(LabelingRuleType.Rename)
				.withComponents(Arrays.asList(rawMaterial1NodeRef)).withReplacements(Collections.singletonList(rawMaterial2NodeRef)));

		checkILL(finishedProductNodeRef1, labelingRuleList, "legal Raw material 2 (<b>allergen1</b>) 100%", Locale.FRENCH);

		labelingRuleList.clear();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format).withComponents(Arrays.asList(ing2)));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Declare 1").withLabelingRuleType(LabelingRuleType.Declare)
				.withComponents(Arrays.asList(rawMaterial1NodeRef, rawMaterial2NodeRef)));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Aggregate 1").withLabelingRuleType(LabelingRuleType.DoNotDetails)
				.withComponents(Arrays.asList(ing1, ing2)).withReplacements(Collections.singletonList(ing2)));

		checkILL(finishedProductNodeRef1, labelingRuleList, "ing2 french 100%", Locale.FRENCH);
	}

	@Test
	public void testAggregateWithYield() {

		final NodeRef semiFinishedProductNodeRef1 = inWriteTx(() -> {
			List<CompoListDataItem> compoList = Arrays.asList(
					CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
							.withProduct(rawMaterial1NodeRef),
					CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withDeclarationType(DeclarationType.Declare)
							.withProduct(rawMaterial2NodeRef));

			SemiFinishedProductData semiFinishedProduct = SemiFinishedProductData.build().withName("SF with yield").withUnit(ProductUnit.kg)
					.withQty(1.8d).withDensity(1d).withCompoList(compoList);

			return alfrescoRepository.create(getTestFolderNodeRef(), semiFinishedProduct).getNodeRef();
		});

		final NodeRef finishedProductNodeRef1 = inWriteTx(() -> {
			List<CompoListDataItem> compoList = Collections.singletonList(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg)
					.withDeclarationType(DeclarationType.Declare).withProduct(semiFinishedProductNodeRef1));

			FinishedProductData finishedProduct = FinishedProductData.build().withName("Aggr Etiq Test 1").withLegalName("Aggr Etiq Test 1")
					.withUnit(ProductUnit.kg).withQty(1d).withDensity(1d).withCompoList(compoList);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		// Declare
		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Show Perc").withLabelingRuleType(LabelingRuleType.ShowPerc));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("ingsLabelingWithYield=true")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Aggregate 1").withFormula("100").withLabelingRuleType(LabelingRuleType.Detail)
				.withComponents(Arrays.asList(ing1)).withReplacements(Collections.singletonList(ing3)));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Aggregate 1 - 2").withFormula("37.8")
				.withLabelingRuleType(LabelingRuleType.Detail).withComponents(Arrays.asList(ing2)).withReplacements(Collections.singletonList(ing3)));

		//32,4+ 78,7*0.38

		checkILL(finishedProductNodeRef1, labelingRuleList, "ing3 french 62,2% (ing1 french 32,4%, ing2 french 29,7%), ing2 french 49%",
				Locale.FRENCH);
	}

	/**
	 * Test ingredients calculating.
	 *
	 * @throws Exception
	 *             the exception
	 */
	@Test
	public void testCalculateILL() {

		// Par défaut
		// └──[root - 0.0 (2.0)]
		// ├──[pâte french - 1.0 (3.0)]
		// │ ├──[ing1 french - 0.33333333333333337]
		// │ ├──[ing2 french - 0.6666666666666667]
		// │ └──[legal Raw material 12 - 2.0 (2.0)]
		// │ ├──[ing1 french - 0.5]
		// │ └──[ing2 french - 1.5]
		// └──[garniture french - 1.0 (6.0)]
		// ├──[ing3 french - 5.0]
		// └──[ing4 french - 1.0]

		final NodeRef finishedProductNodeRef1 = createTestProduct(null);

		// Declare
		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Declare").withLabelingRuleType(LabelingRuleType.Declare)
				.withComponents(Arrays.asList(localSF11NodeRef, rawMaterial12NodeRef, localSF12NodeRef)).withReplacements(null));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format).withComponents(Arrays.asList(ing1, ing2, ing3, ing4)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		// └──[root - 0.0 (9.0)]
		// ├──[ing1 french - 0.8333333333333334]
		// ├──[ing2 french - 2.166666666666667]
		// ├──[ing3 french - 5.0]
		// └──[ing4 french - 1.0]

		checkILL(finishedProductNodeRef1, labelingRuleList, "ing3 french 55,6%, ing2 french 24,1%, ing4 french 11,1%, ing1 french 9,3%",
				Locale.FRENCH);

		// Omit
		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Omit").withLabelingRuleType(LabelingRuleType.Omit)
				.withComponents(Collections.singletonList(localSF12NodeRef)).withReplacements(null));
		// Ing2 dans rawMaterial 12 est un auxiliare
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Auxiliare").withFormula("ingListDataItem.isProcessingAid == true")
				.withLabelingRuleType(LabelingRuleType.Omit));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format).withComponents(Arrays.asList(ing1, ing2, ing3, ing4)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		// └──[root - 0.0 (1.0)]
		// └──[pâte french - 1.0 (3.0)]
		// ├──[ing1 french - 0.33333333333333337]
		// ├──[ing2 french - 0.6666666666666667]
		// └──[legal Raw material 12 - 2.0 (2.0)]
		// └──[ing1 french - 0.5]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"pâte french 100% (legal Raw material 12 66,7% (ing1 french 66,7%), ing2 french 22,2%, ing1 french 11,1%)", Locale.FRENCH);

		// Do not declare
		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Omit").withLabelingRuleType(LabelingRuleType.Omit)
				.withComponents(Collections.singletonList(localSF12NodeRef)).withReplacements(null));
		// Ing2 dans rawMaterial 12 est un auxiliare
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Auxiliare").withFormula("ingListDataItem.isProcessingAid == true")
				.withLabelingRuleType(LabelingRuleType.DoNotDeclare));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format).withComponents(Arrays.asList(ing1, ing2, ing3, ing4)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		// └──[root - 0.0 (1.0)]
		// └──[pâte french - 1.0 (3.0)]
		// ├──[ing1 french - 0.33333333333333337]
		// ├──[ing2 french - 0.6666666666666667]
		// └──[legal Raw material 12 - 2.0 (2.0)]
		// └──[ing1 french - 0.5]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"pâte french 100% (legal Raw material 12 66,7% (ing1 french 16,7%), ing2 french 22,2%, ing1 french 11,1%)", Locale.FRENCH);

		// Test Do not Declare IngType
		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Aggregate 2").withLabelingRuleType(LabelingRuleType.DoNotDetails)
				.withComponents(Collections.singletonList(ing4)).withReplacements(Collections.singletonList(ing5)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Do not declare").withLabelingRuleType(LabelingRuleType.DoNotDeclare)
				.withComponents(Collections.singletonList(ingType1)).withReplacements(null));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		//
		// └──[root - 0.0 (2.0)]
		// ├──[pâte french - 1.0 (3.0)]
		// │ ├──[ing1 french - 0.33333333333333337]
		// │ ├──[ing2 french - 0.6666666666666667]
		// │ └──[legal Raw material 12 - 2.0 (2.0)]
		// │ ├──[ing1 french - 0.5]
		// │ └──[ing2 french - 1.5]
		// └──[garniture french - 1.0 (6.0)]
		// ├──[ing3 french - 5.0]
		// └──[ing5 french - 1.0]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"garniture french 50% (ing3 french, ing5 french), pâte french 50% (legal Raw material 12 33,3% (ing2 french, ing1 french), ing2 french, ing1 french)",
				Locale.FRENCH);

		// Test Omit IngType
		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Aggregate 2").withLabelingRuleType(LabelingRuleType.DoNotDetails)
				.withComponents(Collections.singletonList(ing4)).withReplacements(Collections.singletonList(ing5)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Omit").withLabelingRuleType(LabelingRuleType.Omit)
				.withComponents(Collections.singletonList(ingType1)).withReplacements(null));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		//
		// └──[root - 0.0 (2.0)]
		// ├──[pâte french - 1.0 (3.0)]
		// │ ├──[ing1 french - 0.33333333333333337]
		// │ ├──[ing2 french - 0.6666666666666667]
		// │ └──[legal Raw material 12 - 2.0 (2.0)]
		// │ ├──[ing1 french - 0.5]
		// │ └──[ing2 french - 1.5]
		// └──[garniture french - 1.0 (6.0)]
		// ├──[ing3 french - 5.0]
		// └──[ing5 french - 1.0]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"garniture french 50% (ing3 french), pâte french 50% (legal Raw material 12 33,3% (ing2 french, ing1 french), ing2 french, ing1 french)",
				Locale.FRENCH);

		// Details
		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Details").withLabelingRuleType(LabelingRuleType.Detail)
				.withComponents(Collections.singletonList(rawMaterial11NodeRef)).withReplacements(null));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format).withComponents(Arrays.asList(ing1, ing2, ing3, ing4)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		// └──[root - 0.0 (2.0)]
		// ├──[pâte french - 1.0 (3.0)]
		// │ ├──[legal Raw material 11 - 1.0 (1.0)]
		// │ │ ├──[ing1 french - 0.33333333333333337]
		// │ │ └──[ing2 french - 0.6666666666666667]
		// │ └──[legal Raw material 12 - 2.0 (2.0)]
		// │ ├──[ing1 french - 0.5]
		// │ └──[ing2 french - 1.5]
		// └──[garniture french - 1.0 (6.0)]
		// ├──[ing3 french - 5.0]
		// └──[ing4 french - 1.0]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"garniture french 50% (ing3 french 41,7%, ing4 french 8,3%), pâte french 50% (legal Raw material 12 33,3% (ing2 french 25%, ing1 french 8,3%), legal Raw material 11 16,7% (ing2 french 11,1%, ing1 french 5,6%))",
				Locale.FRENCH);

		// Do not details
		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("DoNotDetails").withLabelingRuleType(LabelingRuleType.DoNotDetails)
				.withComponents(Collections.singletonList(rawMaterial11NodeRef)).withReplacements(null));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format).withComponents(Arrays.asList(ing1, ing2, ing3, ing4)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		// └──[root - 0.0 (2.0)]
		// ├──[pâte french - 1.0 (3.0)]
		// │ ├──[legal Raw material 11 - 1.0 (1.0)]
		// │ └──[legal Raw material 12 - 2.0 (2.0)]
		// │ ├──[ing1 french - 0.5]
		// │ └──[ing2 french - 1.5]
		// └──[garniture french - 1.0 (6.0)]
		// ├──[ing3 french - 5.0]
		// └──[ing4 french - 1.0]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"garniture french 50% (ing3 french 41,7%, ing4 french 8,3%), pâte french 50% (legal Raw material 12 33,3% (ing2 french 25%, ing1 french 8,3%), legal Raw material 11)",

				Locale.FRENCH);

		// Rename
		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rename 1").withLabelingRuleType(LabelingRuleType.Rename)
				.withComponents(Collections.singletonList(ing1)).withReplacements(Collections.singletonList(ing5)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Aggregate 2").withLabelingRuleType(LabelingRuleType.DoNotDetails)
				.withComponents(Collections.singletonList(ing4)).withReplacements(Collections.singletonList(ing5)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rename 2").withFormula("Test rename2")
				.withLabelingRuleType(LabelingRuleType.Rename).withComponents(Collections.singletonList(rawMaterial12NodeRef)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Rename 3").withFormula("path.allergens")
				.withLabelingRuleType(LabelingRuleType.Rename).withComponents(Collections.singletonList(ingType1)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		// └──[root - 0.0 (2.0)]
		// ├──[pâte french - 1.0 (3.0)]
		// │ ├──[ing1 french - 0.33333333333333337]
		// │ ├──[ing2 french - 0.6666666666666667]
		// │ └──[legal Raw material 12 - 2.0 (2.0)]
		// │ ├──[ing1 french - 0.5]
		// │ └──[ing2 french - 1.5]
		// └──[garniture french - 1.0 (6.0)]
		// ├──[ing3 french - 5.0]
		// └──[ing5 french - 1.0]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"garniture french 50% (ing3 french, allergènes : ing5 french), pâte french 50% (test rename2 33,3% (ing2 french, ing5 french), ing2 french, ing5 french)",
				Locale.FRENCH);

		// Aggregate
		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Aggregate 1").withLabelingRuleType(LabelingRuleType.DoNotDetails)
				.withComponents(Arrays.asList(ing1, ing2)).withReplacements(Collections.singletonList(ing3)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Aggregate 2").withLabelingRuleType(LabelingRuleType.DoNotDetails)
				.withComponents(Collections.singletonList(ing4)).withReplacements(Collections.singletonList(ing5)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		// └──[root - 0.0 (2.0)]
		// ├──[pâte french - 1.0 (3.0)]
		// │ ├──[ing3 french - 1.0]
		// │ └──[legal Raw material 12 - 2.0 (2.0)]
		// │ └──[ing3 french - 2.0]
		// └──[garniture french - 1.0 (6.0)]
		// ├──[ing3 french - 5.0]
		// └──[ing5 french - 1.0]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"garniture french 50% (ing3 french, epaississant french : ing5 french), pâte french 50% (legal Raw material 12 33,3% (ing3 french), ing3 french)",
				Locale.FRENCH);

		// Separator tests and plural

		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Aggregate 1").withLabelingRuleType(LabelingRuleType.DoNotDetails)
				.withComponents(Arrays.asList(ing1, ing2)).withReplacements(Collections.singletonList(ing3)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Aggregate 2").withLabelingRuleType(LabelingRuleType.DoNotDetails)
				.withComponents(Collections.singletonList(ing4)).withReplacements(Collections.singletonList(ing5)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Change type").withLabelingRuleType(LabelingRuleType.Type)
				.withComponents(Collections.singletonList(ing3)).withReplacements(Collections.singletonList(ingType1)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param2").withFormula("defaultSeparator = \"; \"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param3").withFormula("ingTypeDefaultSeparator = \"# \"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param4").withFormula("groupDefaultSeparator = \"! \"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"garniture french 50% (epaississants french : ing3 french# ing5 french) ; pâte french 50% (legal Raw material 12 33,3% (epaississant french : ing3 french) ; epaississant french : ing3 french)",
				Locale.FRENCH);

		// Combine

		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Combine 1").withLabel(new MLText("Comb 1")).withFormula("20,30")
				.withLabelingRuleType(LabelingRuleType.Detail).withComponents(Arrays.asList(ing1, ing2)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format).withComponents(Arrays.asList(ing1, ing2, ing3, ing4)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		// └──[root - 0.0 (2.0)]
		// ├──[pâte french - 1.0 (3.0)]
		// │ ├──[ing1 french - 0.2666666666666667]
		// │ ├──[ing2 french - 0.4666666666666667]
		// │ ├──[legal Raw material 12 - 2.0 (2.0)]
		// │ │ ├──[ing1 french - 0.4]
		// │ │ ├──[ing2 french - 1.05]
		// │ │ └──[Comb 1 - 0.55 (0.55)]
		// │ │ ├──[ing1 french - 0.1]
		// │ │ └──[ing2 french - 0.45]
		// │ └──[Comb 1 - 0.2666666666666667 (0.2666666666666667)]
		// │ ├──[ing1 french - 0.06666666666666668]
		// │ └──[ing2 french - 0.20000000000000004]
		// └──[garniture french - 1.0 (6.0)]
		// ├──[ing3 french - 5.0]
		// └──[ing4 french - 1.0]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"garniture french 50% (ing3 french 41,7%, ing4 french 8,3%), pâte french 50% (legal Raw material 12 33,3% (ing2 french 17,5%, comb 1 9,2% (ing2 french 7,5%, ing1 french 1,7%), ing1 french 6,7%), ing2 french 7,8%, comb 1 4,4% (ing2 french 3,3%, ing1 french 1,1%), ing1 french 4,4%)",
				Locale.FRENCH);

		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Combine 1").withLabel(new MLText("Comb 1")).withFormula("100,30")
				.withLabelingRuleType(LabelingRuleType.Detail).withComponents(Arrays.asList(ing1, ing2)));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format).withComponents(Arrays.asList(ing1, ing2, ing3, ing4)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		// └──[root - 0.0 (2.0)]
		// ├──[pâte french - 1.0 (3.0)]
		// │ ├──[ing2 french - 0.4666666666666667]
		// │ ├──[legal Raw material 12 - 2.0 (2.0)]
		// │ │ ├──[ing2 french - 1.05]
		// │ │ └──[Comb 1 - 0.95 (0.95)]
		// │ │ ├──[ing1 french - 0.5]
		// │ │ └──[ing2 french - 0.45]
		// │ └──[Comb 1 - 0.5333333333333334 (0.5333333333333334)]
		// │ ├──[ing1 french - 0.33333333333333337]
		// │ └──[ing2 french - 0.20000000000000004]
		// └──[garniture french - 1.0 (6.0)]
		// ├──[ing3 french - 5.0]
		// └──[ing4 french - 1.0]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"garniture french 50% (ing3 french 41,7%, ing4 french 8,3%), pâte french 50% (legal Raw material 12 33,3% (ing2 french 17,5%, comb 1 15,8% (ing1 french 8,3%, ing2 french 7,5%)), comb 1 8,9% (ing1 french 5,6%, ing2 french 3,3%), ing2 french 7,8%)",
				Locale.FRENCH);

		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Combine 2").withLabel(new MLText("Decors 1"))
				.withLabelingRuleType(LabelingRuleType.Group).withComponents(Arrays.asList(localSF11NodeRef, localSF12NodeRef)));

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("% group")
				.withFormula("groupDefaultFormat=\"<b>{0} ({1,number,0.#%}):</b> {2}\"").withLabelingRuleType(LabelingRuleType.Prefs));

		// └──[root - 0.0 (2.0)]
		// └──[Decors 1 - 2.0 (2.0)]
		// ├──[pâte french - 1.0 (3.0)]
		// │ ├──[ing1 french - 0.33333333333333337]
		// │ ├──[ing2 french - 0.6666666666666667]
		// │ └──[legal Raw material 12 - 2.0 (2.0)]
		// │ ├──[ing1 french - 0.5]
		// │ └──[ing2 french - 1.5]
		// └──[garniture french - 1.0 (6.0)]
		// ├──[ing3 french - 5.0]
		// └──[ing4 french - 1.0]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"<b>decors 1 (100%) :</b> garniture french 50% (ing3 french, ing4 french), pâte french 50% (legal Raw material 12 33,3% (ing2 french, ing1 french), ing2 french, ing1 french)",
				Locale.FRENCH);

		// Group
		labelingRuleList = new ArrayList<>();
		labelingRuleList.add(
				LabelingRuleListDataItem.build().withName("Rendu").withFormula("renderGroupList()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Group 1").withLabelingRuleType(LabelingRuleType.Group)
				.withComponents(Collections.singletonList(localSF11NodeRef)).withReplacements(null));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Group 2").withLabelingRuleType(LabelingRuleType.Group)
				.withComponents(Collections.singletonList(localSF12NodeRef)).withReplacements(null));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format).withComponents(Arrays.asList(ing1, ing2, ing3, ing4)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("% grouplist")
				.withFormula("groupListDefaultFormat = \"<b>{0} {1,number,0.#%}</b>\"").withLabelingRuleType(LabelingRuleType.Prefs));

		// └──[root - 0.0 (2.0)]
		// ├──[pâte french - 1.0 (3.0)]
		// │ ├──[ing1 french - 0.33333333333333337]
		// │ ├──[ing2 french - 0.6666666666666667]
		// │ └──[legal Raw material 12 - 2.0 (2.0)]
		// │ ├──[ing1 french - 0.5]
		// │ └──[ing2 french - 1.5]
		// └──[garniture french - 1.0 (6.0)]
		// ├──[ing3 french - 5.0]
		// └──[ing4 french - 1.0]

		checkILL(finishedProductNodeRef1, labelingRuleList, "<b>garniture french 50%</b>, <b>pâte french 50%</b>", Locale.FRENCH);

		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu 1").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Group 1").withLabelingRuleType(LabelingRuleType.Group)
				.withComponents(Collections.singletonList(localSF11NodeRef)).withReplacements(null));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Group 2").withLabelingRuleType(LabelingRuleType.Group)
				.withComponents(Collections.singletonList(localSF12NodeRef)).withReplacements(null));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format).withComponents(Arrays.asList(ing1, ing2, ing3, ing4)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("% group")
				.withFormula("groupDefaultFormat=\"<b>{0} ({1,number,0.#%}):</b> {2}\"").withLabelingRuleType(LabelingRuleType.Prefs));

		// └──[root - 0.0 (2.0)]
		// ├──[pâte french - 1.0 (3.0)]
		// │ ├──[ing1 french - 0.33333333333333337]
		// │ ├──[ing2 french - 0.6666666666666667]
		// │ └──[legal Raw material 12 - 2.0 (2.0)]
		// │ ├──[ing1 french - 0.5]
		// │ └──[ing2 french - 1.5]
		// └──[garniture french - 1.0 (6.0)]
		// ├──[ing3 french - 5.0]
		// └──[ing4 french - 1.0]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"<b>garniture french (50%) :</b> ing3 french 41,7%, ing4 french 8,3%<br/><b>pâte french (50%) :</b> legal Raw material 12 33,3% (ing2 french 25%, ing1 french 8,3%), ing2 french 11,1%, ing1 french 5,6%",
				Locale.FRENCH);

		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu 2").withFormula("render(false)").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Group 1").withLabelingRuleType(LabelingRuleType.Group)
				.withComponents(Collections.singletonList(localSF11NodeRef)).withReplacements(null));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Group 2").withLabelingRuleType(LabelingRuleType.Group)
				.withComponents(Collections.singletonList(localSF12NodeRef)).withReplacements(null));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format).withComponents(Arrays.asList(ing1, ing2, ing3, ing4)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		// └──[root - 0.0 (2.0)]
		// ├──[ing1 french - 0.11111111111111112]
		// ├──[ing2 french - 0.22222222222222224]
		// ├──[legal Raw material 12 - 0.6666666666666666 (2.0)]
		// │ ├──[ing1 french - 0.5]
		// │ └──[ing2 french - 1.5]
		// ├──[ing3 french - 0.8333333333333334]
		// └──[ing4 french - 0.16666666666666666]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"ing3 french 41,7%, legal Raw material 12 33,3% (ing2 french 25%, ing1 french 8,3%), ing2 french 11,1%, ing4 french 8,3%, ing1 french 5,6%",
				Locale.FRENCH);

		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu 2").withFormula("render(false)").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Aggregate 1").withLabelingRuleType(LabelingRuleType.DoNotDetails)
				.withComponents(Collections.singletonList(ing1)).withReplacements(Collections.singletonList(ing3)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Group 1").withLabelingRuleType(LabelingRuleType.Group)
				.withComponents(Collections.singletonList(localSF11NodeRef)).withReplacements(null));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Group 2").withLabelingRuleType(LabelingRuleType.Group)
				.withComponents(Collections.singletonList(localSF12NodeRef)).withReplacements(null));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format).withComponents(Arrays.asList(ing1, ing2, ing3, ing4)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		// └──[root - 0.0 (2.0)]
		// ├──[ing1 french - 0.11111111111111112]
		// ├──[ing2 french - 0.22222222222222224]
		// ├──[legal Raw material 12 - 0.6666666666666666 (2.0)]
		// │ ├──[ing1 french - 0.5]
		// │ └──[ing2 french - 1.5]
		// ├──[ing3 french - 0.8333333333333334]
		// └──[ing4 french - 0.16666666666666666]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"ing3 french 47,2%, legal Raw material 12 33,3% (ing2 french 25%, ing3 french 8,3%), ing2 french 11,1%, ing4 french 8,3%",
				Locale.FRENCH);

		// Sub Ingredients ing5 (ing1,ing4)

		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		inWriteTx(() -> {
			ProductData formulatedProduct = (ProductData) alfrescoRepository.findOne(finishedProductNodeRef1);
			formulatedProduct.getCompoListView().getCompoList().get(2).setProduct(rawMaterial7NodeRef);
			alfrescoRepository.save(formulatedProduct);
			return null;
		});

		// └──[root - 0.0 (2.0)]
		// ├──[pâte french - 1.0 (3.0)]
		// │ ├──[ing1 french - 0.33333333333333337]
		// │ ├──[ing2 french - 0.6666666666666667]
		// │ └──[legal Raw material 7 - 2.0 (2.0)]
		// │ └──[ing5 french - 2.0]
		// └──[garniture french - 1.0 (6.0)]
		// ├──[ing3 french - 5.0]
		// └──[ing4 french - 1.0]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"garniture french 50% (ing3 french, ing4 french), pâte french 50% (legal Raw material 7 33,3% (epaississant french : ing5 french (ing1 french, ing4 french)), ing2 french, ing1 french)",
				Locale.FRENCH);

		// MultiLevel

		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render(false)").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		final NodeRef finishProduct2 = createTestProduct(null);

		inWriteTx(() -> {
			productService.formulate(finishProduct2);
			ProductData formulatedProduct = (ProductData) alfrescoRepository.findOne(finishedProductNodeRef1);
			formulatedProduct.setQty(7d);
			formulatedProduct.getCompoListView().getCompoList().get(2).setProduct(finishProduct2);
			formulatedProduct.getCompoListView().getCompoList().add(CompoListDataItem.build().withParent(null).withQty(5d).withQtyUsed(null)
					.withUnit(ProductUnit.kg).withLossPerc(0d).withDeclarationType(DeclarationType.Group).withProduct(finishProduct2));
			alfrescoRepository.save(formulatedProduct);
			return null;
		});

		// └──[root - 0.0 (7.0, vol: null) ]
		// ├──[pâte french - 1.0 (3.0, vol: null) Detail]
		// │ ├──[ing1 french - 0.33333333333333337 ( vol : null) ]
		// │ ├──[ing2 french - 0.6666666666666667 ( vol : null) ]
		// │ └──[legal Finished product 1 - 2.0 (2.0, vol: null) Detail]
		// │ ├──[pâte french - 1.0 (3.0, vol: null) Detail]
		// │ │ ├──[ing1 french - 0.33333333333333337 ( vol : null) ]
		// │ │ ├──[ing2 french - 0.6666666666666667 ( vol : null) ]
		// │ │ └──[legal Raw material 12 - 2.0 (2.0, vol: null) Detail]
		// │ │ ├──[ing1 french - 0.5 ( vol : null) ]
		// │ │ └──[ing2 french - 1.5 ( vol : null) ]
		// │ └──[garniture french - 1.0 (6.0, vol: null) Detail]
		// │ ├──[ing3 french - 5.0 ( vol : null) ]
		// │ └──[ing4 french - 1.0 ( vol : null) ]
		// ├──[garniture french - 1.0 (6.0, vol: null) Detail]
		// │ ├──[ing3 french - 5.0 ( vol : null) ]
		// │ └──[ing4 french - 1.0 ( vol : null) ]
		// └──[legal Finished product 1 - 5.0 (2.0, vol: null) Group]
		// ├──[pâte french - 1.0 (3.0, vol: null) Detail]
		// │ ├──[ing1 french - 0.33333333333333337 ( vol : null) ]
		// │ ├──[ing2 french - 0.6666666666666667 ( vol : null) ]
		// │ └──[legal Raw material 12 - 2.0 (2.0, vol: null) Detail]
		// │ ├──[ing1 french - 0.5 ( vol : null) ]
		// │ └──[ing2 french - 1.5 ( vol : null) ]
		// └──[garniture french - 1.0 (6.0, vol: null) Detail]
		// ├──[ing3 french - 5.0 ( vol : null) ]
		// └──[ing4 french - 1.0 ( vol : null) ]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"garniture french 50% (ing3 french 41,7%, ing4 french 8,3%), pâte french 50% (legal Finished product 1 33,3% (garniture french 16,7% (ing3 french 13,9%, ing4 french 2,8%), pâte french 16,7% (legal Raw material 12 11,1% (ing2 french 8,3%, ing1 french 2,8%), ing2 french 3,7%, ing1 french 1,9%)), ing2 french 11,1%, ing1 french 5,6%)",
				Locale.FRENCH);

		// Declare multilevel
		labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render(false)").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Declare").withLabelingRuleType(LabelingRuleType.Declare)
				.withComponents(Collections.singletonList(finishProduct2)).withReplacements(null));

		// └──[root - 0.0 (200.0, vol: 49.99999999999999) ]
		// ├──[Pâte french - 100.0 (444.44444444444446, vol: 411.1111111111111)
		// Detail]
		// │ ├──[ing1 french (false) - 66.66666666666667 ( vol :
		// 66.66666666666667) ]
		// │ ├──[ing2 french (false) - 133.33333333333334 ( vol :
		// 133.33333333333334) ]
		// │ ├──[Pâte french - 22.22222222222222 (300.0, vol: 300.0) Detail]
		// │ │ ├──[ing1 french (false) - 33.333333333333336 ( vol :
		// 33.333333333333336) ]
		// │ │ ├──[ing2 french (false) - 66.66666666666667 ( vol :
		// 66.66666666666667) ]
		// │ │ └──[Legal Raw material 12 - 200.0 (200.0, vol: 200.0) Detail]
		// │ │ ├──[ing1 french (false) - 50.0 ( vol : 50.0) ]
		// │ │ └──[ing2 french (false) - 150.0 ( vol : 150.0) ]
		// │ ├──[Garniture french - 22.22222222222222 (600.0, vol: 600.0)
		// Detail]
		// │ │ ├──[ing3 french (false) - 500.0 ( vol : 500.0) ]
		// │ │ └──[ing4 french (false) - 100.0 ( vol : 100.0) ]
		// │ └──[Legal Raw material 12 - 200.0 (200.0, vol: 200.0) Detail]
		// │ ├──[ing1 french (false) - 50.0 ( vol : 50.0) ]
		// │ └──[ing2 french (false) - 150.0 ( vol : 150.0) ]
		// └──[Garniture french - 100.0 (1200.0, vol: 1200.0) Detail]
		// ├──[ing3 french (false) - 1000.0 ( vol : 1000.0) ]
		// └──[ing4 french (false) - 200.0 ( vol : 200.0) ]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"garniture french 50% (ing3 french 41,7%, ing4 french 8,3%), pâte french 50% (legal Raw material 12 22,5% (ing2 french 16,9%, ing1 french 5,6%), ing2 french 15%, ing1 french 7,5%, garniture french 2,5% (ing3 french 2,1%, ing4 french 0,4%), pâte french 2,5% (legal Raw material 12 1,7% (ing2 french 1,2%, ing1 french 0,4%), ing2 french 0,6%, ing1 french 0,3%))",
				Locale.FRENCH);

	}

	/**
	 * Test that a single component with DoNotDetailsAtEnd rule produces correct labeling.
	 * Bug: When there is only one component in the composition and it is set to DoNotDetailsAtEnd,
	 * the labeling was empty because the main ingList was empty and only ingListAtEnd contained elements.
	 */
	@Test
	public void testSingleComponentDoNotDetailsAtEnd() {

		final NodeRef finishedProductNodeRef = inWriteTx(() -> {
			FinishedProductData finishedProduct = new FinishedProductData();
			finishedProduct.setName("Test Single Component DoNotDetailsAtEnd " + Calendar.getInstance().getTimeInMillis());
			finishedProduct.setLegalName("Test Single Component");
			finishedProduct.setQty(1d);
			finishedProduct.setUnit(ProductUnit.kg);
			finishedProduct.setDensity(1d);

			List<CompoListDataItem> compoList = new ArrayList<>();
			compoList.add(CompoListDataItem.build().withQtyUsed(1d).withUnit(ProductUnit.kg).withLossPerc(0d)
					.withDeclarationType(DeclarationType.Declare).withProduct(rawMaterial1NodeRef));

			finishedProduct.getCompoListView().setCompoList(compoList);

			return alfrescoRepository.create(getTestFolderNodeRef(), finishedProduct).getNodeRef();
		});

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("DoNotDetailsAtEnd").withLabelingRuleType(LabelingRuleType.DoNotDetailsAtEnd)
				.withComponents(Collections.singletonList(rawMaterial1NodeRef)).withReplacements(null));

		checkILL(finishedProductNodeRef, labelingRuleList, "legal Raw material 1 (<b>allergen1</b>)", Locale.FRENCH);
	}

	private void checkError(final NodeRef productNodeRef, final List<LabelingRuleListDataItem> labelingRuleList, final String errorMessage) {
		inWriteTx(() -> {

			ProductData formulatedProduct = (ProductData) alfrescoRepository.findOne(productNodeRef);

			formulatedProduct.getLabelingListView().setLabelingRuleList(labelingRuleList);

			productService.formulate(formulatedProduct);

			assertFalse(formulatedProduct.getReqCtrlList().isEmpty());

			boolean found = false;
			for (RequirementListDataItem reqCtrlListDataItem : formulatedProduct.getReqCtrlList()) {
				if (RequirementType.Forbidden.equals(reqCtrlListDataItem.getReqType())) {

					String error = reqCtrlListDataItem.getReqMessage();
					if (error.equals(errorMessage)) {
						found = true;

					}
				}
			}

			Assert.assertTrue("Error not found " + errorMessage, found);
			return null;

		});

	}

	@Test
	public void testMultiLingualLabelingFormulation() {

		logger.info("testLabelingFormulation");

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();

		// Test locale + format %
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Langue").withFormula("fr,en").withLabelingRuleType(LabelingRuleType.Locale));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("%").withFormula("{0} {1,number,0.#%} ({2})")
				.withLabelingRuleType(LabelingRuleType.Format).withComponents(Arrays.asList(ing2, ing3, ing4)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		final NodeRef finishedProductNodeRef1 = createTestProduct(labelingRuleList);

		inWriteTx(() -> {

			/*-- Formulate product --*/
			logger.debug("/*-- Formulate product --*/");
			productService.formulate(finishedProductNodeRef1);

			/*-- Verify formulation --*/
			logger.debug("/*-- Verify formulation --*/");
			ProductData formulatedProduct1 = (ProductData) alfrescoRepository.findOne(finishedProductNodeRef1);

			assertTrue(formulatedProduct1.getLabelingListView().getLabelingRuleList().size() > 0);

			// verify IngLabelingList
			assertNotNull("IngLabelingList is null", formulatedProduct1.getLabelingListView().getIngLabelingList());
			assertTrue(formulatedProduct1.getLabelingListView().getIngLabelingList().size() > 0);

			for (IngLabelingListDataItem illDataItem : formulatedProduct1.getLabelingListView().getIngLabelingList()) {

				checkILL("Garniture french 50% (ing3 french 41,7%, ing4 french 8,3%)",
						"Pâte french 50% (Legal Raw material 12 33,3% (ing2 french 25%, ing1 french), ing2 french 11,1%, ing1 french)",
						illDataItem.getValue().getValue(Locale.FRENCH));

				checkILL("Garniture english 50% (ing3 english 41.7%, ing4 english 8.3%)",
						"Pâte english 50% (Legal Raw material 12 33.3% (ing2 english 25%, ing1 english), ing2 english 11.1%, ing1 english)",
						illDataItem.getValue().getValue(Locale.ENGLISH));

			}

			return null;

		});
	}

	@Test
	public void testIncTypeThreshold() {

		List<LabelingRuleListDataItem> labelingRuleList = new ArrayList<>();
		labelingRuleList
				.add(LabelingRuleListDataItem.build().withName("Rendu").withFormula("render()").withLabelingRuleType(LabelingRuleType.Render));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Aggregate 1").withLabelingRuleType(LabelingRuleType.DoNotDetails)
				.withComponents(Arrays.asList(ing1, ing2)).withReplacements(Collections.singletonList(ing3)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Aggregate 2").withLabelingRuleType(LabelingRuleType.DoNotDetails)
				.withComponents(Collections.singletonList(ing4)).withReplacements(Collections.singletonList(ing6)));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1").withFormula("detailsDefaultFormat = \"{0} {1,number,0.#%} ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param1bis").withFormula("ingDefaultFormat = \"{0} {1,number,0.#%}\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param2").withFormula("ingTypeDefaultFormat = \"{0} {1,number,0.#%}: ({2})\"")
				.withLabelingRuleType(LabelingRuleType.Prefs));
		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param3")
				.withFormula("ingTypeDecThresholdFormat = \"{0} {1,number,0.#%} [{2}] \"").withLabelingRuleType(LabelingRuleType.Prefs));

		final NodeRef finishedProductNodeRef1 = createTestProduct(labelingRuleList);

		// └──[root - 0.0 (2.0)]
		// ├──[pâte french - 1.0 (3.0)]
		// │ ├──[ing3 french - 1.0]
		// │ └──[legal Raw material 12 - 2.0 (2.0)]
		// │ └──[ing3 french - 2.0]
		// └──[garniture french - 1.0 (6.0)]
		// ├──[ing3 french - 5.0]
		// └──[ing5 french - 1.0]

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"garniture french 50% (ing3 french 41,7%, epices french 8,3% [ing6 french 8,3%]), pâte french 50% (legal Raw material 12 33,3% (ing3 french 33,3%), ing3 french 16,7%)",
				Locale.FRENCH);

		labelingRuleList.add(LabelingRuleListDataItem.build().withName("Param4").withFormula("showIngCEECode = true")
				.withLabelingRuleType(LabelingRuleType.Prefs));

		checkILL(finishedProductNodeRef1, labelingRuleList,
				"garniture french 50% (ing3 french 41,7%, epices french 8,3% [CEE6 8,3%]), pâte french 50% (legal Raw material 12 33,3% (ing3 french 33,3%), ing3 french 16,7%)",
				Locale.FRENCH);

	}

	@Test
	public void testAllergenIdentification() {
		if (!LabelingFormulaContext.ALLERGEN_DETECTION_PATTERN.matcher("SOIJAlesitiin").find()) {
			fail();
		}
		if (!LabelingFormulaContext.ALLERGEN_DETECTION_PATTERN.matcher("λεκιθίνη ΣΌΓΙΑΣ").find()) {
			fail();
		}
		if (!LabelingFormulaContext.ALLERGEN_DETECTION_PATTERN.matcher("SZÓJAlecitin").find()) {
			fail();
		}
		if (LabelingFormulaContext.ALLERGEN_DETECTION_PATTERN.matcher("SzÓjalecitin").find()) {
			fail();
		}

		if (!LabelingFormulaContext.ALLERGEN_DETECTION_PATTERN.matcher("Lecitine de SOJA").find()) {
			fail();
		}
		if (!LabelingFormulaContext.ALLERGEN_DETECTION_PATTERN.matcher("lecitine de <b>soja</b>").find()) {
			fail();
		}
		if (!LabelingFormulaContext.ALLERGEN_DETECTION_PATTERN.matcher("lecitine de <i>soja</i>").find()) {
			fail();
		}
		if (!LabelingFormulaContext.ALLERGEN_DETECTION_PATTERN.matcher("lecitine de <u>soja</u>").find()) {
			fail();
		}
		if (LabelingFormulaContext.ALLERGEN_DETECTION_PATTERN.matcher("lecitine de soja").find()) {
			fail();
		}

		if (LabelingFormulaContext.ALLERGEN_DETECTION_PATTERN.matcher("大豆卵磷脂").find()) {
			fail();
		}
		assertEquals(replaceAllergen("соевый", "какао-бобы, сахар, какао-масло, эмульгатор: соевый лецитин , натуральный ванильный экстракт"),
				"какао-бобы, сахар, какао-масло, эмульгатор: <b>соевый</b> лецитин , натуральный ванильный экстракт");

	}

	String replaceAllergen(String allergenName, String ingLegalName) {
		Matcher ma = Pattern.compile("\\b(" + Pattern.quote(allergenName) + "(s?))\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS).matcher(ingLegalName);
		if (ma.find() && (ma.group(1) != null)) {
			return ma.replaceAll("<b>$1</b>");
		}
		return ingLegalName + " " + allergenName.replaceFirst("(.*)", "<b>$1</b>");
	}

	
}
