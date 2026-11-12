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
package fr.becpg.repo.product.formulation.details;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.List;
import java.util.Objects;

import org.alfresco.service.cmr.repository.NodeRef;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.model.PackModel;
import fr.becpg.repo.product.data.CharactDetails;
import fr.becpg.repo.product.data.CharactDetailsValue;
import fr.becpg.repo.product.data.PackagingMaterialData;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.PackMaterialListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.repo.product.formulation.CompositePackMaterials;
import fr.becpg.repo.product.formulation.FormulatedQties;
import fr.becpg.repo.product.formulation.FormulationFilters;
import fr.becpg.repo.product.formulation.FormulationHelper;
import fr.becpg.repo.product.formulation.PackagingComponentMaterials;
import fr.becpg.repo.product.formulation.PackagingComponentMaterials.ComponentShare;
import fr.becpg.repo.repository.model.SimpleCharactDataItem;

/**
 * <p>
 * PackagingMaterialCharactDetailsVisitor class.
 * </p>
 *
 * @author evelyne
 * @version $Id: $Id
 */
@Service
public class PackagingMaterialCharactDetailsVisitor extends SimpleCharactDetailsVisitor {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(PackagingMaterialCharactDetailsVisitor.class);

	private static class PackagingMaterialVisitorContext extends CharactDetailsVisitorContext {
		private final PackagingLevel filterLevel;

		public PackagingMaterialVisitorContext(ProductData rootProductData, Integer maxLevel, CharactDetails charactDetails, PackagingLevel filterLevel) {
			super(rootProductData, maxLevel, charactDetails);
			this.filterLevel = filterLevel;
		}

		public PackagingLevel getFilterLevel() {
			return filterLevel;
		}
	}

	/** {@inheritDoc} */
	@Override
	protected boolean shouldVisitPartItem(CharactDetailsVisitorContext context, ProductData partProduct, SimpleCharactDataItem simpleCharact) {
		if (simpleCharact instanceof PackMaterialListDataItem packMaterialListDataItem) {
			PackagingLevel filterLevel = null;
			if (context instanceof PackagingMaterialVisitorContext pContext) {
				filterLevel = pContext.getFilterLevel();
			}
			if (filterLevel == null) {
				return true;
			}
			PackagingLevel pkgLevel = packMaterialListDataItem.getPkgLevel();
			if (pkgLevel == null && partProduct.isRawMaterial()) {
				pkgLevel = PackagingLevel.Primary;
			}
			return Objects.equals(filterLevel, pkgLevel);	
		}
		return super.shouldVisitPartItem(context, partProduct, simpleCharact);
	}

	/** {@inheritDoc} */
	@Override
	public CharactDetails visit(ProductData formulatedProduct, List<NodeRef> dataListItems, Integer maxLevel)  {

		CharactDetails ret = createCharactDetails(dataListItems);

		if (maxLevel == null) {
			maxLevel = 0;
		}
		
		PackagingLevel filterLevel = null;
		if (dataListItems != null) {
			for (NodeRef dataListItem : dataListItems) {
				if (!entityDictionaryService.isSubClass(nodeService.getType(dataListItem), BeCPGModel.TYPE_CHARACT)) {
					PackMaterialListDataItem packMaterial = (PackMaterialListDataItem) alfrescoRepository.findOne(dataListItem);
					if (packMaterial != null && packMaterial.getPkgLevel() != null) {
						filterLevel = packMaterial.getPkgLevel();
						break;
					}
				}
			}
		}

		/*
		 * CompoList
		 */
		Double netQty = FormulationHelper.getNetQtyInLorKg(formulatedProduct, FormulationHelper.DEFAULT_NET_WEIGHT);
		Double netWeight = FormulationHelper.getNetWeight(formulatedProduct, FormulationHelper.DEFAULT_NET_WEIGHT);
		Double netVol = FormulationHelper.getNetVolume(formulatedProduct, FormulationHelper.DEFAULT_NET_WEIGHT);
		
		CharactDetailsVisitorContext context = new PackagingMaterialVisitorContext(formulatedProduct, maxLevel, ret, filterLevel);
		
		if ( !Boolean.TRUE.equals(formulatedProduct.getDropPackagingOfComponents())) {
			visitRecurPMaterial(context, formulatedProduct, 0, netWeight, netVol, netQty);
		}

		/*
		 * PackagingList
		 */

		if (formulatedProduct.hasPackagingListEl(FormulationFilters.EFFECTIVE_VARIANT_PACKAGING)) {

			for (PackagingListDataItem packagingListDataItem : formulatedProduct
					.getPackagingList(FormulationFilters.EFFECTIVE_VARIANT_PACKAGING)) {
				visitMaterial(context, formulatedProduct.getNodeRef(), packagingListDataItem, ret, 0, 1);
			}
		}

		return ret;
	}

	/**
	 * <p>visitMaterial.</p>
	 * <p>
	 * Recycled packaging is skipped so that the details stay consistent with the packaging material
	 * list, which excludes it as well (see #35780).
	 *
	 * @param context a {@link fr.becpg.repo.product.formulation.details.CharactDetailsVisitorContext} object
	 * @param parent a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param packagingListDataItem a {@link fr.becpg.repo.product.data.productList.PackagingListDataItem} object
	 * @param charactDetails a {@link fr.becpg.repo.product.data.CharactDetails} object
	 * @param currLevel a {@link java.lang.Integer} object
	 * @param subQty a double
	 */
	private void visitMaterial(CharactDetailsVisitorContext context, NodeRef parent, PackagingListDataItem packagingListDataItem, CharactDetails charactDetails, Integer currLevel,
			double subQty)  {

		if (Boolean.TRUE.equals(packagingListDataItem.getIsRecycle())) {
			return;
		}

		if (nodeService.getType(packagingListDataItem.getProduct()).equals(PLMModel.TYPE_PACKAGINGKIT)) {
			PackagingLevel filterLevel = null;
			if (context instanceof PackagingMaterialVisitorContext pContext) {
				filterLevel = pContext.getFilterLevel();
			}
			if ((packagingListDataItem.getQty() != null) && ProductUnit.P.equals(packagingListDataItem.getPackagingListUnit())
					&& (filterLevel == null || filterLevel.equals(packagingListDataItem.getPkgLevel())) ) {
				subQty *= packagingListDataItem.getQty();
			}
			ProductData packagingListDataItemProduct = (ProductData) alfrescoRepository.findOne(packagingListDataItem.getProduct());
			if (packagingListDataItemProduct.hasPackagingListEl()) {
				for (PackagingListDataItem p : packagingListDataItemProduct.getPackagingList(FormulationFilters.EFFECTIVE_VARIANT_PACKAGING)) {
					visitMaterial(context, parent, p, charactDetails, currLevel, subQty);
				}
			}
		} else {
			visitMaterialPackaging(context, parent, packagingListDataItem, charactDetails, currLevel, subQty);
		}

	}

	/**
	 * <p>visitMaterialPackaging.</p>
	 *
	 * @param context a {@link fr.becpg.repo.product.formulation.details.CharactDetailsVisitorContext} object
	 * @param parent a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param packagingListDataItem a {@link fr.becpg.repo.product.data.productList.PackagingListDataItem} object
	 * @param charactDetails a {@link fr.becpg.repo.product.data.CharactDetails} object
	 * @param currLevel a {@link java.lang.Integer} object
	 * @param subQty a double
	 */
	private void visitMaterialPackaging(CharactDetailsVisitorContext context, NodeRef parent, PackagingListDataItem packagingListDataItem, CharactDetails charactDetails, Integer currLevel,
			double subQty)  {
		
		PackagingLevel filterLevel = null;
		if (context instanceof PackagingMaterialVisitorContext) {
			filterLevel = ((PackagingMaterialVisitorContext) context).getFilterLevel();
		}

		if ((packagingListDataItem.getProduct() != null) && (filterLevel == null || Objects.equals(filterLevel, packagingListDataItem.getPkgLevel()))) {

			PackagingMaterialData packagingMaterial = (PackagingMaterialData) alfrescoRepository.findOne(packagingListDataItem.getProduct());

			BigDecimal tare = FormulationHelper.getTareInKg(packagingListDataItem, packagingMaterial).multiply(BigDecimal.valueOf(subQty*1000d));

			if (alfrescoRepository.hasDataList(packagingMaterial, PackModel.PACK_MATERIAL_LIST_TYPE)
					&& (packagingMaterial.getPackMaterialList() != null)) {

				for (PackMaterialListDataItem packMateriDataItem : CompositePackMaterials.materialsOf(packagingMaterial.getPackMaterialList())) {
					if (packMateriDataItem.getPmlWeight() != null) {

							if (charactDetails.hasElement(packMateriDataItem.getCharactNodeRef())) {

								BigDecimal plmWeight = BigDecimal.valueOf(packMateriDataItem.getPmlWeight()).multiply(tare);

								BigDecimal productTare = FormulationHelper.getTareInKg(packagingMaterial);
								if(productTare!=null) {
									 plmWeight = plmWeight.divide(productTare.multiply(BigDecimal.valueOf(1000d)), MathContext.DECIMAL64);
								}
								
								Double value = plmWeight.doubleValue();

								if ((value != null)) {
									if (logger.isDebugEnabled()) {
										logger.debug("Add new charact detail - 1 . Charact: "
												+ nodeService.getProperty(packMateriDataItem.getCharactNodeRef(), BeCPGModel.PROP_CHARACT_NAME)
												+ " - entityNodeRef: " + packagingMaterial.getName() + " - value: " + value);
									}

									CharactDetailsValue currentCharactDetailsValue = new CharactDetailsValue(parent, packagingMaterial.getNodeRef(),
											packagingListDataItem.getNodeRef(), value, currLevel, null);

									charactDetails.addKeyValue(packMateriDataItem.getCharactNodeRef(), currentCharactDetailsValue);
									addComponentDetails(context, packagingMaterial, packMateriDataItem.getCharactNodeRef(), plmWeight, currLevel);

								}

							}
					}
				}

			} else if ((packagingMaterial.getPackagingMaterials() != null) && !packagingMaterial.getPackagingMaterials().isEmpty()) {

				for (NodeRef simpleCharact : packagingMaterial.getPackagingMaterials()) {
					if ((simpleCharact != null) && charactDetails.hasElement(simpleCharact)) {

						BigDecimal tareByMaterial = tare
								.divide(BigDecimal.valueOf(packagingMaterial.getPackagingMaterials().size()), MathContext.DECIMAL64);

						Double value = tareByMaterial.doubleValue();

						if ((value != null)) {
							if (logger.isDebugEnabled()) {
								logger.debug("Add new charact detail - 2. Charact: "
										+ nodeService.getProperty(simpleCharact, BeCPGModel.PROP_CHARACT_NAME)
										+ " - entityNodeRef: " + packagingMaterial.getName() + " - value: " + value);
							}

							CharactDetailsValue currentCharactDetailsValue = new CharactDetailsValue(parent, packagingMaterial.getNodeRef(),
									packagingListDataItem.getNodeRef(), value, currLevel, null);

							charactDetails.addKeyValue(simpleCharact, currentCharactDetailsValue);

						}
					}
				}
			}
		}
	}

	/**
	 * Details, one level under a packaging, the declared components its weight of a material
	 * comes from. Nothing is added when the packaging declares no component made of that material.
	 */
	private void addComponentDetails(CharactDetailsVisitorContext context, PackagingMaterialData packaging, NodeRef material, BigDecimal weight,
			Integer currLevel) {
		Integer maxLevel = context.getMaxLevel();
		if ((maxLevel >= 0) && (currLevel >= maxLevel)) {
			return;
		}
		for (ComponentShare share : PackagingComponentMaterials.split(packaging.getPackagingComponentList(), material, weight)) {
			NodeRef component = share.component().getNodeRef();
			context.getCharactDetails().addKeyValue(material,
					new CharactDetailsValue(packaging.getNodeRef(), component, component, share.weight().doubleValue(), currLevel + 1, null));
		}
	}

	/**
	 * <p>
	 * visitRecurPMaterial.
	 * </p>
	 *
	 * @param subProductData
	 *            a {@link fr.becpg.repo.product.data.ProductData} object.
	 * @param currLevel
	 *            a {@link java.lang.Integer} object.
	 * @param subWeight
	 *            a {@link java.lang.Double} object.
	 * @param subVol
	 *            a {@link java.lang.Double} object.
	 * @param netQty
	 *            a {@link java.lang.Double} object.
	 * @return a {@link fr.becpg.repo.product.data.CharactDetails} object.
	 * @throws fr.becpg.repo.formulation.FormulateException
	 *             if any.
	 * @param context a {@link fr.becpg.repo.product.formulation.details.CharactDetailsVisitorContext} object
	 */
	public CharactDetails visitRecurPMaterial(CharactDetailsVisitorContext context, ProductData subProductData, Integer currLevel, Double subWeight,
			Double subVol, Double netQty)  {

		if (areDetailsApplicable(subProductData) && subProductData.hasCompoListEl(FormulationFilters.EFFECTIVE_VARIANT_COMPO)) {

			for (CompoListDataItem compoListDataItem : subProductData
					.getCompoList(FormulationFilters.EFFECTIVE_VARIANT_COMPO)) {

				Double weightUsed = FormulationHelper.getQtyInKg(compoListDataItem);
				Double netWeight = FormulationHelper.getNetWeight(subProductData, FormulationHelper.DEFAULT_NET_WEIGHT);

				if ((netWeight != 0d) && (subWeight != null)) {
					weightUsed = (weightUsed / netWeight) * subWeight;
				}
				
				if (compoListDataItem.getCompoListUnit().isP()) {
					Double compoQty = compoListDataItem.getQtySubFormula();
					if (compoQty == null || compoQty == 0d) {
						compoQty = compoListDataItem.getQty();
					}
					weightUsed = compoQty != null ? compoQty : 1d;
					if ((netWeight != 0d) && (subWeight != null)) {
						weightUsed = (weightUsed / netWeight) * subWeight;
					}
				}

				Double volUsed = FormulationHelper.getNetVolume(compoListDataItem, subProductData);
				Double netVol = FormulationHelper.getNetVolume(subProductData, FormulationHelper.DEFAULT_NET_WEIGHT);
				if ((volUsed != null) && (netVol != null) && (netVol != 0d) && (subVol != null)) {
					volUsed = (volUsed / netVol) * subVol;
				}

				ProductData compoListProduct = (ProductData) alfrescoRepository.findOne(compoListDataItem.getProduct());

				// get compoProduct qty
				Double compoProductQty = compoListProduct.getQty();
				if (compoProductQty == null) {
					compoProductQty = 1d;
				}

				if (compoListDataItem.getCompoListUnit().isP()) {
					if ((compoListProduct.getUnit() != null) && !compoListProduct.getUnit().isP()) {
						compoProductQty = 1d;
					}

				} else if (compoListDataItem.getCompoListUnit().isWeight() || compoListDataItem.getCompoListUnit().isVolume()) {

					compoProductQty = FormulationHelper.getNetWeight(compoListProduct, 1d);
				}
				
				FormulatedQties qties = new FormulatedQties(weightUsed, volUsed, compoProductQty, compoProductQty);

				visitPart(context, subProductData, compoListProduct, compoListDataItem.getNodeRef(), qties, currLevel);
				if (shouldVisitNextLevel(currLevel, context.getMaxLevel(), compoListDataItem)) {
					visitRecurPMaterial(context, compoListProduct, currLevel + 1, weightUsed, volUsed, netQty);
				}

			}
		}

		return context.getCharactDetails();
	}

}
