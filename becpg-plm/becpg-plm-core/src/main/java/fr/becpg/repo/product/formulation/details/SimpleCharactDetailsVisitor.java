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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.formulation.FormulateException;
import fr.becpg.repo.product.CharactDetailsVisitor;
import fr.becpg.repo.product.data.CharactDetails;
import fr.becpg.repo.product.data.CharactDetailsValue;
import fr.becpg.repo.product.data.EffectiveFilters;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.repo.product.formulation.FormulatedQties;
import fr.becpg.repo.product.formulation.FormulationHelper;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;
import fr.becpg.repo.repository.model.CompositionDataItem;
import fr.becpg.repo.repository.model.ForecastValueDataItem;
import fr.becpg.repo.repository.model.MinMaxValueDataItem;
import fr.becpg.repo.repository.model.SimpleCharactDataItem;
import fr.becpg.repo.repository.model.UnitAwareDataItem;
import fr.becpg.repo.security.SecurityService;
import fr.becpg.repo.variant.filters.VariantFilters;

/**
 * <p>SimpleCharactDetailsVisitor class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
@Service
public class SimpleCharactDetailsVisitor implements CharactDetailsVisitor {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(SimpleCharactDetailsVisitor.class);

	protected AlfrescoRepository<? extends RepositoryEntity> alfrescoRepository;

	protected NodeService nodeService;

	protected EntityDictionaryService entityDictionaryService;

	protected QName dataListType;
	
	protected SecurityService securityService;
	
	protected NamespaceService namespaceService;
	
	/**
	 * <p>Setter for the field <code>namespaceService</code>.</p>
	 *
	 * @param namespaceService a {@link org.alfresco.service.namespace.NamespaceService} object
	 */
	public void setNamespaceService(NamespaceService namespaceService) {
		this.namespaceService = namespaceService;
	}
	
	/**
	 * <p>Setter for the field <code>securityService</code>.</p>
	 *
	 * @param securityService a {@link fr.becpg.repo.security.SecurityService} object
	 */
	public void setSecurityService(SecurityService securityService) {
		this.securityService = securityService;
	}

	/**
	 * <p>Setter for the field <code>entityDictionaryService</code>.</p>
	 *
	 * @param entityDictionaryService a {@link fr.becpg.repo.entity.EntityDictionaryService} object.
	 */
	public void setEntityDictionaryService(EntityDictionaryService entityDictionaryService) {
		this.entityDictionaryService = entityDictionaryService;
	}

	/**
	 * <p>Setter for the field <code>alfrescoRepository</code>.</p>
	 *
	 * @param alfrescoRepository a {@link fr.becpg.repo.repository.AlfrescoRepository} object.
	 */
	public void setAlfrescoRepository(AlfrescoRepository<? extends RepositoryEntity> alfrescoRepository) {
		this.alfrescoRepository = alfrescoRepository;
	}

	/**
	 * <p>Setter for the field <code>nodeService</code>.</p>
	 *
	 * @param nodeService a {@link org.alfresco.service.cmr.repository.NodeService} object.
	 */
	public void setNodeService(NodeService nodeService) {
		this.nodeService = nodeService;
	}

	/** {@inheritDoc} */
	@Override
	public void setDataListType(QName dataListType) {
		this.dataListType = dataListType;
	}

	/** {@inheritDoc} */
	@Override
	public CharactDetails visit(ProductData productData, List<NodeRef> dataListItems, Integer maxLevel) throws FormulateException {

		CharactDetails ret = createCharactDetails(dataListItems);

		if (maxLevel == null) {
			maxLevel = 0;
		}

		Double netQty = provideNetQty(productData);
		Double netWeight = FormulationHelper.getNetWeight(productData, FormulationHelper.DEFAULT_NET_WEIGHT);
		Double netVol = FormulationHelper.getNetVolume(productData, FormulationHelper.DEFAULT_NET_WEIGHT);
		

		CharactDetailsVisitorContext context = createVisitorContext(productData, dataListItems, maxLevel, ret);
		
		visitRecur(context, productData, 0, netWeight, netVol, netQty);

		return ret;
	}

	/**
	 * Creates the traversal context for {@link #visit(ProductData, List, Integer)}.
	 *
	 * @param productData the root product
	 * @param dataListItems the requested data list item or characteristic nodeRefs
	 * @param maxLevel the maximum recursion depth
	 * @param charactDetails the details container being populated
	 * @return the visitor context
	 */
	protected CharactDetailsVisitorContext createVisitorContext(ProductData productData, List<NodeRef> dataListItems, Integer maxLevel,
			CharactDetails charactDetails) {
		return new CharactDetailsVisitorContext(productData, maxLevel, charactDetails);
	}
	
	/**
	 * <p>applyYield.</p>
	 *
	 * @return a boolean
	 */
	protected boolean applyYield() {
		return true;
	}

	/**
	 * Whether a zero the component carries is shown in the details: it is a value, unlike a
	 * missing one, which stays blank. A visitor that turns a missing or non-numeric state into
	 * zero (claims) must hide it, or every blank component would show 0.
	 *
	 * @return {@code true} when a zero extracted from the component is shown
	 */
	protected boolean showsZeroValues() {
		return true;
	}

	/**
	 * Provides the quantity every detail value is related to: the net quantity when the yield applies,
	 * the recipe quantity used otherwise.
	 *
	 * @param productData the product whose characteristic is detailed
	 * @return the quantity basis of the detail values
	 */
	protected Double provideNetQty(ProductData productData) {
		return applyYield() ? FormulationHelper.getNetQtyInLorKg(productData, FormulationHelper.DEFAULT_NET_WEIGHT)
				: FormulationHelper.getQtyInKgFromComposition(productData, null, FormulationHelper.DEFAULT_NET_WEIGHT);
	}

	/**
	 * Tells whether a composition line contributes to the detailed characteristic. Omitted lines, and
	 * lines under an omitted parent, never contribute.
	 *
	 * @param compoListDataItem the composition line
	 * @return true when the line must be visited
	 */
	protected boolean shouldVisitCompoListItem(CompoListDataItem compoListDataItem) {
		return !omitItem(compoListDataItem);
	}

	/**
	 * Provides the factor applied to the quantity basis when visiting the composition of a component, on
	 * top of the component yield. Defaults to 1 (no adjustment).
	 *
	 * @param componentProduct the component whose composition is about to be visited
	 * @return the factor applied to the cumulated yield factor
	 */
	protected double provideComponentBasisFactor(ProductData componentProduct) {
		return 1d;
	}

	/**
	 * <p>areDetailsApplicable.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @return a boolean
	 */
	protected boolean areDetailsApplicable(ProductData productData) {
		return productData.isRawMaterial() || !productData.isGeneric();
	}

	/**
	 * <p>visitRecur.</p>
	 *
	 * @param context a {@link fr.becpg.repo.product.formulation.details.CharactDetailsVisitorContext} object
	 * @param subProductData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param currLevel a {@link java.lang.Integer} object
	 * @param parentNetWeight a {@link java.lang.Double} object
	 * @param parentVoume a {@link java.lang.Double} object
	 * @param parentQuantity a {@link java.lang.Double} object
	 * @return a {@link fr.becpg.repo.product.data.CharactDetails} object
	 * @throws fr.becpg.repo.formulation.FormulateException if any.
	 */
	public CharactDetails visitRecur(CharactDetailsVisitorContext context, ProductData subProductData, Integer currLevel, Double parentNetWeight,
			Double parentVoume, Double parentQuantity) throws FormulateException {
		
		if (areDetailsApplicable(subProductData)) {
			if (subProductData.hasCompoListEl(Arrays.asList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE), new VariantFilters<>()))) {
				for (CompoListDataItem compoListDataItem : subProductData
						.getCompoList(Arrays.asList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE), new VariantFilters<>()))) {
					
					if (compoListDataItem != null && shouldVisitCompoListItem(compoListDataItem)) {
						
						Double compoListWeight = computeCompoListWeight(subProductData, parentNetWeight, compoListDataItem);
						Double compoListVol = computeCompoListVol(subProductData, parentVoume, compoListDataItem);
						ProductData compoListProduct = (ProductData) alfrescoRepository.findOne(compoListDataItem.getProduct());
						
						FormulatedQties qties = new FormulatedQties(compoListWeight, compoListVol, parentQuantity, parentNetWeight);
						List<NodeRef> previousCompoIngTypes = context.getCurrentCompoIngTypes();
						if (compoListDataItem.getIngTypes() != null && !compoListDataItem.getIngTypes().isEmpty()) {
							context.setCurrentCompoIngTypes(compoListDataItem.getIngTypes());
						}
						visitPart(context, subProductData, compoListProduct, compoListDataItem.getNodeRef(), qties, currLevel);
						
						if (shouldVisitNextLevel(currLevel, context.getMaxLevel(), compoListDataItem)) {
							double previousYieldFactor = context.getCumulatedYieldFactor();
							double componentYieldFactor = previousYieldFactor * provideComponentBasisFactor(compoListProduct);
							Double componentYield = compoListProduct.getYield();
							if ((componentYield != null) && (componentYield != 0d)) {
								componentYieldFactor *= componentYield / 100d;
							}
							context.setCumulatedYieldFactor(componentYieldFactor);
							visitRecur(context, compoListProduct, currLevel + 1, compoListWeight, compoListVol, parentQuantity);
							context.setCumulatedYieldFactor(previousYieldFactor);
						}
						context.setCurrentCompoIngTypes(previousCompoIngTypes);
					}
				}
			}
			if (subProductData.hasPackagingListEl(Arrays.asList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE), new VariantFilters<>()))) {
				for (PackagingListDataItem packagingListDataItem : subProductData
						.getPackagingList(Arrays.asList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE), new VariantFilters<>()))) {
					
					if (packagingListDataItem != null && (packagingListDataItem.getProduct() != null)
							&& ((packagingListDataItem.getIsRecycle() == null) || !packagingListDataItem.getIsRecycle())) {
						ProductData partProduct = (ProductData) alfrescoRepository.findOne(packagingListDataItem.getProduct());
						Double qty = getQty(context.getRootProductData(), packagingListDataItem, partProduct);
						FormulatedQties qties = new FormulatedQties(qty, qty, getNetQty(context.getRootProductData()), getNetWeight(context.getRootProductData()));
						visitPart(context, subProductData, partProduct, packagingListDataItem.getNodeRef(), qties, currLevel);
						if (shouldVisitNextLevel(currLevel, context.getMaxLevel(), packagingListDataItem)) {
							visitRecur(context, partProduct, currLevel + 1, qty, qty, parentQuantity);
						}
					}
				}
			}
		}
		
		return context.getCharactDetails();
	}
	
	/**
	 * <p>getQty.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param packagingListDataItem a {@link fr.becpg.repo.product.data.productList.PackagingListDataItem} object
	 * @param componentProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @return a {@link java.lang.Double} object
	 */
	private Double getQty(ProductData formulatedProduct, PackagingListDataItem packagingListDataItem, ProductData componentProduct) {
		if (PackagingLevel.Primary.equals(packagingListDataItem.getPkgLevel())) {
			return FormulationHelper.getQtyForCostByPackagingLevel(formulatedProduct, packagingListDataItem, componentProduct);
		}
		return null;
	}
	
	/**
	 * <p>getNetQty.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @return a {@link java.lang.Double} object
	 */
	private Double getNetQty(ProductData formulatedProduct) {
		return FormulationHelper.getNetQtyInLorKg(formulatedProduct, null, FormulationHelper.DEFAULT_NET_WEIGHT);
	}
	
	/**
	 * <p>getNetWeight.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @return a {@link java.lang.Double} object
	 */
	private Double getNetWeight(ProductData formulatedProduct) {
		return FormulationHelper.getNetWeight(formulatedProduct, null, FormulationHelper.DEFAULT_NET_WEIGHT);
	}

	/**
	 * <p>shouldVisitNextLevel.</p>
	 *
	 * @param currLevel a {@link java.lang.Integer} object
	 * @param maxLevel a {@link java.lang.Integer} object
	 * @param compoListDataItem a {@link fr.becpg.repo.product.data.productList.CompoListDataItem} object
	 * @return a boolean
	 */
	protected boolean shouldVisitNextLevel(Integer currLevel, Integer maxLevel, CompositionDataItem compoListDataItem) {
		return ((maxLevel < 0) || (currLevel < maxLevel))
				&& !entityDictionaryService.isMultiLevelLeaf(nodeService.getType(compoListDataItem.getComponent()));
	}

	/**
	 * <p>computeCompoListVol.</p>
	 *
	 * @param subProductData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param subVol a {@link java.lang.Double} object
	 * @param compoListDataItem a {@link fr.becpg.repo.product.data.productList.CompoListDataItem} object
	 * @return a {@link java.lang.Double} object
	 */
	private Double computeCompoListVol(ProductData subProductData, Double subVol, CompoListDataItem compoListDataItem) {
		ProductData partProduct = (ProductData) alfrescoRepository.findOne(compoListDataItem.getProduct());
		Double volUsed = FormulationHelper.getNetVolume(compoListDataItem, partProduct);
		Double netVol = FormulationHelper.getNetVolume(subProductData, FormulationHelper.DEFAULT_NET_WEIGHT);
		if ((volUsed != null) && (netVol != null) && (netVol != 0d) && (subVol != null)) {
			volUsed = (volUsed / netVol) * subVol;
		}
		return volUsed;
	}

	/**
	 * <p>computeCompoListWeight.</p>
	 *
	 * @param subProductData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param parentProductNetWeight a {@link java.lang.Double} object
	 * @param compoListDataItem a {@link fr.becpg.repo.product.data.productList.CompoListDataItem} object
	 * @return a {@link java.lang.Double} object
	 */
	private Double computeCompoListWeight(ProductData subProductData, Double parentProductNetWeight, CompoListDataItem compoListDataItem) {
		Double compoListWeight = FormulationHelper.getQtyInKg(compoListDataItem);
		Double compoProductNetWeight = FormulationHelper.getNetWeight(subProductData, FormulationHelper.DEFAULT_NET_WEIGHT);
	
		if ((compoProductNetWeight != 0d) && (parentProductNetWeight != null)) {
			compoListWeight = (compoListWeight / compoProductNetWeight) * parentProductNetWeight;
		}
		return compoListWeight;
	}

	/**
	 * <p>omitItem.</p>
	 *
	 * @param compoListDataItem a {@link fr.becpg.repo.product.data.productList.CompoListDataItem} object
	 * @return a boolean
	 */
	private boolean omitItem(CompoListDataItem compoListDataItem) {
		//omit item if parent is omitted
		while (compoListDataItem != null) {
			if (DeclarationType.Omit.equals(compoListDataItem.getDeclType())) {
				return true;
			}
			compoListDataItem = compoListDataItem.getParent();
		}
		return false;
	}

	/**
	 * <p>createCharactDetails.</p>
	 *
	 * @param dataListItems a {@link java.util.List} object.
	 * @return a {@link fr.becpg.repo.product.data.CharactDetails} object.
	 */
	protected CharactDetails createCharactDetails(List<NodeRef> dataListItems) {

		List<NodeRef> tmp = new ArrayList<>();
		if (dataListItems != null) {
			for (NodeRef dataListItem : dataListItems) {
				
				if(entityDictionaryService.isSubClass(nodeService.getType(dataListItem), BeCPGModel.TYPE_CHARACT)) {
					tmp.add(dataListItem);
				} else {
					SimpleCharactDataItem o = (SimpleCharactDataItem) alfrescoRepository.findOne(dataListItem);
						if (o != null) {
							tmp.add(o.getCharactNodeRef());
					}
				}
			}
		}

		return new CharactDetails(tmp);
	}

	/**
	 * <p>visitPart.</p>
	 *
	 * @param componentDataList a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 * @param currLevel a {@link java.lang.Integer} object.
	 * @throws fr.becpg.repo.formulation.FormulateException if any.
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param partProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param qties a {@link fr.becpg.repo.product.formulation.FormulatedQties} object
	 * @param context a {@link fr.becpg.repo.product.formulation.details.CharactDetailsVisitorContext} object
	 */
	protected void visitPart(CharactDetailsVisitorContext context, ProductData formulatedProduct, ProductData partProduct, NodeRef componentDataList, FormulatedQties qties,
			Integer currLevel) throws FormulateException {

		if (partProduct == null) {
			return;
		}

		if (!alfrescoRepository.hasDataList(partProduct, dataListType)) {
			logger.debug("no datalist for this product, exit. dataListType: " + dataListType + " entity: " + partProduct.getNodeRef());
			return;
		}

		List<SimpleCharactDataItem> simpleCharactDataList = alfrescoRepository.getList(partProduct, dataListType, dataListType);

		for (SimpleCharactDataItem simpleCharact : simpleCharactDataList) {
			if ((simpleCharact != null) && context.getCharactDetails().hasElement(simpleCharact.getCharactNodeRef())) {

				if (!shouldVisitPartItem(context, partProduct, simpleCharact)) {
					continue;
				}

				String unit = provideUnit(context, simpleCharact);

				// calculate charact from qty or vol ?
				boolean formulateInVol = shouldFormulateInVolume(context, partProduct, simpleCharact);
				boolean forceWeight = shouldForceWeight(context, partProduct, simpleCharact);

				Double qtyUsed = qties.getQtyUsed(formulateInVol);
				Double netQty = qties.getNetQty(forceWeight);

				if ((qtyUsed != null)) {
					calculateCharactDetailsValues(context, formulatedProduct, partProduct, componentDataList, currLevel, simpleCharact, unit, qtyUsed,
							netQty);
				}
			}
		}
	}

	/**
	 * <p>calculateCharactDetailsValues.</p>
	 *
	 * @param context a {@link fr.becpg.repo.product.formulation.details.CharactDetailsVisitorContext} object
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param partProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param componentDataList a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param currLevel a {@link java.lang.Integer} object
	 * @param simpleCharact a {@link fr.becpg.repo.repository.model.SimpleCharactDataItem} object
	 * @param unit a {@link java.lang.String} object
	 * @param qtyUsed a {@link java.lang.Double} object
	 * @param netQty a {@link java.lang.Double} object
	 */
	private void calculateCharactDetailsValues(CharactDetailsVisitorContext context, ProductData formulatedProduct, ProductData partProduct,
			NodeRef componentDataList, Integer currLevel, SimpleCharactDataItem simpleCharact, String unit, Double qtyUsed, Double netQty) {
		Double basisQtyUsed = qtyUsed * provideQtyUsedBasisFactor(context);
		Double componentValue = extractValue(formulatedProduct, partProduct, simpleCharact);
		Double value = FormulationHelper.calculateValue(0d, basisQtyUsed, componentValue, netQty);

		CharactDetailsValue currentCharactDetailsValue = null;

		if ((value != null) && (simpleCharact.shouldDetailIfZero() || (value != 0d))) {

			if (logger.isDebugEnabled()) {
				logger.debug("Add new charact detail. Charact: "
						+ nodeService.getProperty(simpleCharact.getCharactNodeRef(), BeCPGModel.PROP_CHARACT_NAME) + " - entityNodeRef: "
						+ partProduct.getName() + " - netQty: " + netQty + " - qty: " + qtyUsed + " - value: " + value);
			}

			currentCharactDetailsValue = new CharactDetailsValue(formulatedProduct.getNodeRef(), partProduct.getNodeRef(),
					componentDataList, value, currLevel, unit);
			currentCharactDetailsValue.setAllowZeroValue(showsZeroValues() && (componentValue != null));
			
			if ((simpleCharact instanceof ForecastValueDataItem forecastValue) && !context.getCharactDetails().isMultiple()) {

				for (String forecastColumn : forecastValue.getForecastColumns()) {
					
					if (isColumnReadable(forecastColumn)) {
						logger.debug("ForecastDataItem, " + forecastColumn + "=" + forecastValue.getForecastValue(forecastColumn));
						// add future and past values
						if (forecastValue.getForecastValue(forecastColumn) != null) {
							currentCharactDetailsValue
							.setForecastValue(forecastColumn, FormulationHelper.calculateValue(0d, basisQtyUsed, forecastValue.getForecastValue(forecastColumn), netQty));
						}
					}

				}
			}

			if ((simpleCharact instanceof MinMaxValueDataItem) && !context.getCharactDetails().isMultiple()) {
				MinMaxValueDataItem minMaxValue = (MinMaxValueDataItem) simpleCharact;
				minMaxValue.setMaxi(FormulationHelper.flatPercValue(minMaxValue.getMaxi(), unit));
				minMaxValue.setMini(FormulationHelper.flatPercValue(minMaxValue.getMini(), unit));
				
				logger.debug("minMaxValue, prev=" + minMaxValue.getMini() + ", maxi=" + minMaxValue.getMaxi());
				// add future and past values
				if (minMaxValue.getMini() != null && isColumnReadable(getMiniPropName())) {
					currentCharactDetailsValue.setMini(FormulationHelper.calculateValue(0d, basisQtyUsed, minMaxValue.getMini(), netQty));
				}

				if (minMaxValue.getMaxi() != null && isColumnReadable(getMaxiPropName())) {
					currentCharactDetailsValue.setMaxi(FormulationHelper.calculateValue(0d, basisQtyUsed, minMaxValue.getMaxi(), netQty));
				}
			}
			
			if (!context.getCharactDetails().isMultiple()) {
				provideAdditionalValues(context, formulatedProduct, simpleCharact, unit, qtyUsed, netQty, currentCharactDetailsValue);
				removeUnreadableAdditionalValues(currentCharactDetailsValue);
			}
			
			context.getCharactDetails().addKeyValue(simpleCharact.getCharactNodeRef(), currentCharactDetailsValue);
		}
	}

	/**
	 * <p>removeUnreadableAdditionalValues.</p>
	 *
	 * @param currentCharactDetailsValue a {@link fr.becpg.repo.product.data.CharactDetailsValue} object
	 */
	private void removeUnreadableAdditionalValues(CharactDetailsValue currentCharactDetailsValue) {
		currentCharactDetailsValue.getAdditionalValues().removeIf(add -> !isColumnReadable(add.getColumnKey()));
	}

	/**
	 * <p>getMaxiPropName.</p>
	 *
	 * @return a {@link java.lang.String} object
	 */
	protected String getMaxiPropName() {
		return null;
	}

	/**
	 * <p>getMiniPropName.</p>
	 *
	 * @return a {@link java.lang.String} object
	 */
	protected String getMiniPropName() {
		return null;
	}

	/**
	 * <p>isColumnReadable.</p>
	 *
	 * @param columnKey a {@link java.lang.String} object
	 * @return a boolean
	 */
	protected boolean isColumnReadable(String columnKey) {
		return columnKey != null && securityService.computeAccessMode(null, dataListType, columnKey) != SecurityService.NONE_ACCESS;
	}

	/**
	 * <p>shouldForceWeight.</p>
	 *
	 * @param context a {@link fr.becpg.repo.product.formulation.details.CharactDetailsVisitorContext} object
	 * @param partProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param simpleCharact a {@link fr.becpg.repo.repository.model.SimpleCharactDataItem} object
	 * @return a boolean
	 */
	protected boolean shouldForceWeight(CharactDetailsVisitorContext context, ProductData partProduct, SimpleCharactDataItem simpleCharact) {
		return false;
	}

	/**
	 * Determines if a specific simple character data item should be visited during part traversal.
	 * Subclasses can override this to implement custom filtering.
	 *
	 * @param context a {@link fr.becpg.repo.product.formulation.details.CharactDetailsVisitorContext} object
	 * @param partProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param simpleCharact a {@link fr.becpg.repo.repository.model.SimpleCharactDataItem} object
	 * @return boolean
	 * @since 25.3.0.34
	 */
	protected boolean shouldVisitPartItem(CharactDetailsVisitorContext context, ProductData partProduct, SimpleCharactDataItem simpleCharact) {
		return true;
	}

	/**
	 * <p>shouldFormulateInVolume.</p>
	 *
	 * @param context a {@link fr.becpg.repo.product.formulation.details.CharactDetailsVisitorContext} object
	 * @param partProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param simpleCharact a {@link fr.becpg.repo.repository.model.SimpleCharactDataItem} object
	 * @return a boolean.
	 */
	protected boolean shouldFormulateInVolume(CharactDetailsVisitorContext context, ProductData partProduct, SimpleCharactDataItem simpleCharact) {
		return partProduct.isLiquid();
	}

	/**
	 * <p>provideUnit.</p>
	 *
	 * @param context a {@link fr.becpg.repo.product.formulation.details.CharactDetailsVisitorContext} object
	 * @param simpleCharact a {@link fr.becpg.repo.repository.model.SimpleCharactDataItem} object
	 * @return a {@link java.lang.String} object
	 */
	protected String provideUnit(CharactDetailsVisitorContext context, SimpleCharactDataItem simpleCharact) {
		if (simpleCharact instanceof UnitAwareDataItem unitAwareDataItem) {
			return unitAwareDataItem.getUnit();
		}
		return null;
	}

	/**
	 * Provides the factor applied to the used quantity when computing the main, mini, maxi
	 * and forecast values of a detail line. Defaults to 1 (no adjustment).
	 *
	 * @param context a {@link fr.becpg.repo.product.formulation.details.CharactDetailsVisitorContext} object
	 * @return the factor applied to the used quantity for the main value computation
	 */
	protected double provideQtyUsedBasisFactor(CharactDetailsVisitorContext context) {
		return 1d;
	}

	/**
	 * <p>provideAdditionalValues.</p>
	 *
	 * @param context a {@link fr.becpg.repo.product.formulation.details.CharactDetailsVisitorContext} object
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param simpleCharact a {@link fr.becpg.repo.repository.model.SimpleCharactDataItem} object
	 * @param unit a {@link java.lang.String} object
	 * @param qtyUsed a {@link java.lang.Double} object
	 * @param netQty a {@link java.lang.Double} object
	 * @param currentCharactDetailsValue a {@link fr.becpg.repo.product.data.CharactDetailsValue} object
	 */
	protected void provideAdditionalValues(CharactDetailsVisitorContext context, ProductData formulatedProduct, SimpleCharactDataItem simpleCharact, String unit, Double qtyUsed, Double netQty, CharactDetailsValue currentCharactDetailsValue) {
		// nothing by default
	}

	/**
	 * <p>extractValue.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param partProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param simpleCharact a {@link fr.becpg.repo.repository.model.SimpleCharactDataItem} object
	 * @return a {@link java.lang.Double} object
	 */
	protected Double extractValue(ProductData formulatedProduct, ProductData partProduct, SimpleCharactDataItem simpleCharact) {
		return simpleCharact.getValue();
	}
}
