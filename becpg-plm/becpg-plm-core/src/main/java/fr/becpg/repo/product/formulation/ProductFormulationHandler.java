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
package fr.becpg.repo.product.formulation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.lock.LockService;
import org.alfresco.service.cmr.lock.LockStatus;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.util.transaction.TransactionSupportUtil;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.extensions.surf.util.I18NUtil;
import org.springframework.util.StopWatch;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.model.PackModel;
import fr.becpg.repo.formulation.FormulateException;
import fr.becpg.repo.formulation.FormulationBaseHandler;
import fr.becpg.repo.helper.MLTextHelper;
import fr.becpg.repo.product.ProductService;
import fr.becpg.repo.product.data.EffectiveFilters;
import fr.becpg.repo.product.data.LocalSemiFinishedProductData;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.ResourceProductData;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.IngListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.repo.regulatory.RequirementDataType;
import fr.becpg.repo.regulatory.RequirementListDataItem;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.model.CompositionDataItem;
import fr.becpg.repo.variant.filters.VariantFilters;

/**
 * <p>ProductFormulationHandler class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
public class ProductFormulationHandler extends FormulationBaseHandler<ProductData> {

	private static final String UP_TO_DATE_NODES_TX_KEY = "ProductFormulationHandler.upToDateNodes";
	/** Constant <code>MESSAGE_MISSING_UNIT="message.formulate.missing.unit"</code> */
	private static final String MESSAGE_MISSING_UNIT = "message.formulate.missing.unit";
	/** Constant <code>MESSAGE_MISSING_DENSITY="message.formulate.missing.density"</code> */
	private static final String MESSAGE_MISSING_DENSITY = "message.formulate.missing.density";
	/** Constant <code>MESSAGE_WRONG_UNIT="message.formulate.wrong.unit"</code> */
	private static final String MESSAGE_WRONG_UNIT = "message.formulate.wrong.unit";
	/** Constant <code>MESSAGE_MISSING_TARE="message.formulate.missing.tare"</code> */
	private static final String MESSAGE_MISSING_TARE = "message.formulate.missing.tare";
	private static final String MESSAGE_INGLIST_PARENT_LOOP = "message.formulate.ingList.parentLoop";

	/** Constant <code>logger</code> */
	protected static final Log logger = LogFactory.getLog(ProductFormulationHandler.class);

	private NodeService nodeService;

	private ProductService productService;

	private AlfrescoRepository<ProductData> alfrescoRepository;

	private LockService lockService;

	private boolean formulateChildren = false;

	/**
	 * <p>Setter for the field <code>nodeService</code>.</p>
	 *
	 * @param nodeService a {@link org.alfresco.service.cmr.repository.NodeService} object.
	 */
	public void setNodeService(NodeService nodeService) {
		this.nodeService = nodeService;
	}

	/**
	 * <p>Setter for the field <code>lockService</code>.</p>
	 *
	 * @param lockService a {@link org.alfresco.service.cmr.lock.LockService} object.
	 */
	public void setLockService(LockService lockService) {
		this.lockService = lockService;
	}

	/**
	 * <p>Setter for the field <code>productService</code>.</p>
	 *
	 * @param productService a {@link fr.becpg.repo.product.ProductService} object.
	 */
	public void setProductService(ProductService productService) {
		this.productService = productService;
	}

	/**
	 * <p>Setter for the field <code>alfrescoRepository</code>.</p>
	 *
	 * @param alfrescoRepository a {@link fr.becpg.repo.repository.AlfrescoRepository} object.
	 */
	public void setAlfrescoRepository(AlfrescoRepository<ProductData> alfrescoRepository) {
		this.alfrescoRepository = alfrescoRepository;
	}

	/**
	 * <p>Setter for the field <code>formulateChildren</code>.</p>
	 *
	 * @param formulateChildren a boolean.
	 */
	public void setFormulateChildren(boolean formulateChildren) {
		this.formulateChildren = formulateChildren;
	}

	/** {@inheritDoc} */
	@Override
	public boolean process(ProductData productData) throws FormulateException {

		checkNoIngListParentLoop(productData);

		if (productData.getReqCtrlList() != null) {
			productData.getReqCtrlList().removeIf(r -> r.getNodeRef() == null);
		} else {
			productData.setReqCtrlList(new ArrayList<>());
		}

		if ((productData.hasCompoListEl(new VariantFilters<>())) || (productData.hasPackagingListEl(new VariantFilters<>()))
				|| (productData.hasProcessListEl(new VariantFilters<>()))) {

			if (formulateChildren) {
				checkShouldFormulateComponents(true, productData);
			}

			checkMissingProperties(productData);

		}

		return true;
	}

	/**
	 * Stops the formulation when ingredient lines that formulation keeps form a bcpg:parentLevel loop (#39409): the
	 * user must fix the parent level of the lines named in the message, formulation would otherwise run on a broken
	 * hierarchy.
	 *
	 * @param productData the product being formulated
	 * @throws fr.becpg.repo.formulation.FormulateException naming the product and the ingredients in the loop
	 */
	private void checkNoIngListParentLoop(ProductData productData) throws FormulateException {
		Map<NodeRef, IngListDataItem> savedLines = new LinkedHashMap<>();
		Map<NodeRef, NodeRef> parentByLine = new LinkedHashMap<>();
		for (IngListDataItem line : getIngListKeptByFormulation(productData)) {
			if (line.getNodeRef() != null) {
				savedLines.put(line.getNodeRef(), line);
				parentByLine.put(line.getNodeRef(), (NodeRef) nodeService.getProperty(line.getNodeRef(), BeCPGModel.PROP_PARENT_LEVEL));
			}
		}
		List<NodeRef> linesInLoop = IngListParentLoopDetector.findLinesInParentLoop(parentByLine);
		if (!linesInLoop.isEmpty()) {
			throw new FormulateException(
					I18NUtil.getMessage(MESSAGE_INGLIST_PARENT_LOOP, productData.getName(), getIngredientNames(linesInLoop, savedLines)));
		}
	}

	/**
	 * Ingredient lines that survive formulation: all of them when the ingredient list is entered by hand, only the
	 * manual lines when it is calculated from the composition, since the calculated ones are rebuilt.
	 *
	 * @param productData the product being formulated
	 * @return the ingredient lines to check, never null
	 */
	private List<IngListDataItem> getIngListKeptByFormulation(ProductData productData) {
		List<IngListDataItem> ingList = productData.getIngList() != null ? productData.getIngList() : new ArrayList<>();
		if (Boolean.TRUE.equals(productData.getIsIngListManual()) || !productData.hasCompoListEl(FormulationFilters.EFFECTIVE_VARIANT_COMPO)) {
			return ingList;
		}
		List<IngListDataItem> manualLines = new ArrayList<>();
		for (IngListDataItem line : ingList) {
			if (Boolean.TRUE.equals(line.getIsManual())) {
				manualLines.add(line);
			}
		}
		return manualLines;
	}

	/**
	 * Names of the ingredients of the given lines, for the error message.
	 *
	 * @param lineNodeRefs the node references of the ingredient lines
	 * @param savedLines the loaded ingredient lines by node reference
	 * @return the ingredient names separated by commas, the line reference when a line has no ingredient
	 */
	private String getIngredientNames(List<NodeRef> lineNodeRefs, Map<NodeRef, IngListDataItem> savedLines) {
		List<String> names = new ArrayList<>();
		for (NodeRef lineNodeRef : lineNodeRefs) {
			NodeRef ing = savedLines.get(lineNodeRef).getIng();
			names.add(ing != null ? (String) nodeService.getProperty(ing, ContentModel.PROP_NAME) : lineNodeRef.toString());
		}
		return String.join(", ", names);
	}

	/**
	 * <p>checkShouldFormulateComponents.</p>
	 *
	 * @param isRoot a boolean
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @return a boolean
	 * @throws fr.becpg.repo.formulation.FormulateException if any.
	 */
	private boolean checkShouldFormulateComponents(boolean isRoot, ProductData productData) throws FormulateException {
		boolean isFormulated = false;

		NodeRef nodeRef = productData.getNodeRef();
		boolean alreadyUpToDate = false;
		Set<NodeRef> upToDateNodes = null;
		if (nodeRef != null) {
			upToDateNodes = TransactionSupportUtil.getResource(UP_TO_DATE_NODES_TX_KEY);
			if (upToDateNodes == null) {
				upToDateNodes = new HashSet<>();
				TransactionSupportUtil.bindResource(UP_TO_DATE_NODES_TX_KEY, upToDateNodes);
			}
			alreadyUpToDate = upToDateNodes.contains(nodeRef);
		}

		if (!alreadyUpToDate) {

			if (nodeRef != null && upToDateNodes != null) {
				upToDateNodes.add(nodeRef);
			}

			if (logger.isDebugEnabled()) {
				logger.debug("checkShouldFormulateComponents: " + productData.getName());
			}

			if (((nodeRef == null) || (lockService.getLockStatus(nodeRef) == LockStatus.NO_LOCK))
					&& !(productData instanceof LocalSemiFinishedProductData)) {

				boolean shouldFormulate = false;

				if (productData.hasCompoListEl(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {
					for (CompositionDataItem c : productData.getCompoList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {
						if ((c.getComponent() != null)) {
							ProductData subComponent = alfrescoRepository.findOne(c.getComponent());
							if (checkShouldFormulateComponents(false, subComponent)
									|| ((productData.getFormulatedDate() == null) || ((subComponent.getFormulatedDate() != null)
											&& (productData.getFormulatedDate().getTime() < subComponent.getFormulatedDate().getTime())))) {
								shouldFormulate = true;
							}
						}
					}
				}
				if (productData.getPackagingList() != null) {
					for (CompositionDataItem c : productData.getPackagingList()) {
						if ((c.getComponent() != null)) {
							ProductData subComponent = alfrescoRepository.findOne(c.getComponent());
							if (checkShouldFormulateComponents(false, subComponent)
									|| ((productData.getFormulatedDate() == null) || ((subComponent.getFormulatedDate() != null)
											&& (productData.getFormulatedDate().getTime() < subComponent.getFormulatedDate().getTime())))) {
								shouldFormulate = true;
							}
						}
					}
				}
				if (productData.getProcessList() != null) {
					for (CompositionDataItem c : productData.getProcessList()) {
						if ((c.getComponent() != null)) {
							ProductData subComponent = alfrescoRepository.findOne(c.getComponent());
							if (checkShouldFormulateComponents(false, subComponent)
									|| ((productData.getFormulatedDate() == null) || ((subComponent.getFormulatedDate() != null)
											&& (productData.getFormulatedDate().getTime() < subComponent.getFormulatedDate().getTime())))) {
								shouldFormulate = true;
							}
						}
					}
				}

				if (!isRoot) {

					// Check modified date on component and template
					Date tplModified = productData.getEntityTpl() != null ? productData.getEntityTpl().getModifiedDate() : null;
					Date modified = productData.getModifiedDate();
					if (tplModified != null) {
						if ((modified == null) || (tplModified.getTime() > modified.getTime())) {
							modified = tplModified;
						}
					}

					Date formulatedDate = productData.getFormulatedDate();
					if (shouldFormulate || ((modified == null) || (formulatedDate == null) || (modified.getTime() > formulatedDate.getTime()))) {

						StopWatch watch = null;
						if (logger.isDebugEnabled()) {
							watch = new StopWatch();
							watch.start();
							logger.debug("auto-formulate: " + productData.getName());
						}

						productService.formulate(productData);
						alfrescoRepository.save(productData);

						if (logger.isDebugEnabled() && watch!=null) {
							watch.stop();
							logger.debug("auto-formulate : " + this.getClass().getName() + " takes " + watch.getTotalTimeSeconds() + " seconds");
						}
						isFormulated = true;
					}
				}

			}
		}
		return isFormulated;
	}

	/**
	 * <p>checkMissingProperties.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 */
	private void checkMissingProperties(ProductData formulatedProduct) {

		checkFormulatedProduct(formulatedProduct);

		if (formulatedProduct.hasCompoListEl()) {
			for (CompoListDataItem c : formulatedProduct.getCompoList()) {
				if (c.getCompoListUnit() == null) {
					addMissingReq(formulatedProduct.getReqCtrlList(), null, MESSAGE_WRONG_UNIT, RequirementDataType.Composition);
				} else {
					checkCompositionItem(formulatedProduct.getReqCtrlList(), c.getProduct(), c);
				}
			}
		}
		if (formulatedProduct.hasPackagingListEl()) {
			for (PackagingListDataItem p : formulatedProduct.getPackagingList()) {
				if (p.getPackagingListUnit() == null) {
					addMissingReq(formulatedProduct.getReqCtrlList(), null, MESSAGE_WRONG_UNIT, RequirementDataType.Packaging);
				} else {
					checkPackagingItem(formulatedProduct.getReqCtrlList(), p);
				}

			}
		}
	}

	/**
	 * <p>checkFormulatedProduct.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 */
	private void checkFormulatedProduct(ProductData formulatedProduct) {

		if (!(formulatedProduct instanceof ResourceProductData)) {
			ProductUnit productUnit = formulatedProduct.getUnit();
			if (productUnit == null) {
				addMissingReq(formulatedProduct.getReqCtrlList(), formulatedProduct.getNodeRef(), MESSAGE_MISSING_UNIT,
						RequirementDataType.Formulation);
			}
		}
	}

	/**
	 * <p>checkCompositionItem.</p>
	 *
	 * @param reqCtrlListDataItem a {@link java.util.List} object
	 * @param productNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param c a {@link fr.becpg.repo.product.data.productList.CompoListDataItem} object
	 */
	private void checkCompositionItem(List<RequirementListDataItem> reqCtrlListDataItem, NodeRef productNodeRef, CompoListDataItem c) {

		if ((productNodeRef != null) && !PLMModel.TYPE_LOCALSEMIFINISHEDPRODUCT.isMatch(nodeService.getType(productNodeRef))) {

			ProductData subComponent = alfrescoRepository.findOne(c.getComponent());

			ProductUnit productUnit = subComponent.getUnit();

			boolean shouldUseLiter = (productUnit != null) && productUnit.isVolume();
			boolean useLiter = (c.getCompoListUnit() != null) && c.getCompoListUnit().isVolume();
			Double density = subComponent.getDensity();

			if ((density == null) && ((shouldUseLiter && !useLiter) || (!shouldUseLiter && useLiter))) {
				addMissingReq(reqCtrlListDataItem, productNodeRef, MESSAGE_WRONG_UNIT, RequirementDataType.Composition);
				addMissingReq(reqCtrlListDataItem, productNodeRef, MESSAGE_MISSING_DENSITY, RequirementDataType.Composition);
			}
			Double overrunPerc = c.getOverrunPerc();
			if (((productUnit != null) && productUnit.isVolume()) || (overrunPerc != null)) {
				if ((density == null) || density.equals(0d)) {
					addMissingReq(reqCtrlListDataItem, productNodeRef, MESSAGE_MISSING_DENSITY, RequirementDataType.Composition);
				}
			}
		}
	}

	/**
	 * <p>checkPackagingItem.</p>
	 *
	 * @param reqCtrlListDataItem a {@link java.util.List} object
	 * @param p a {@link fr.becpg.repo.product.data.productList.PackagingListDataItem} object
	 */
	private void checkPackagingItem(List<RequirementListDataItem> reqCtrlListDataItem, PackagingListDataItem p) {
		NodeRef productNodeRef = p.getProduct();
		if (productNodeRef == null) {
			return;
		}
		ProductData subComponent = alfrescoRepository.findOne(productNodeRef);

		ProductUnit productUnit = subComponent.getUnit();
		if (productUnit == null) {
			addMissingReq(reqCtrlListDataItem, productNodeRef, MESSAGE_MISSING_UNIT, RequirementDataType.Packaging);
		} else {
			boolean wrongUnit = false;
			if (productUnit.isWeight()) {
				if (!((p.getPackagingListUnit() != null) && p.getPackagingListUnit().isWeight())) {
					wrongUnit = true;
				}
			} else if (productUnit.isVolume()) {
				if (!((p.getPackagingListUnit() != null) && p.getPackagingListUnit().isVolume())) {
					wrongUnit = true;
				}
			} else if (productUnit.isM()) {
				if (!((p.getPackagingListUnit() != null) && p.getPackagingListUnit().isM())) {
					wrongUnit = true;
				}
			} else {
				if (ProductUnit.PP.equals(p.getPackagingListUnit())) {
					if (!ProductUnit.P.equals(productUnit)) {
						wrongUnit = true;
					}
				} else if (!productUnit.equals(p.getPackagingListUnit())) {
					wrongUnit = true;
				}
			}

			if (wrongUnit) {
				addMissingReq(reqCtrlListDataItem, productNodeRef, MESSAGE_WRONG_UNIT, RequirementDataType.Packaging);
			}
		}

		if (!nodeService.hasAspect(p.getProduct(), PackModel.ASPECT_PALLET)) {
			BigDecimal tare = FormulationHelper.getTareInKg(subComponent);
			if (tare == null) {
				addMissingReq(reqCtrlListDataItem, productNodeRef, MESSAGE_MISSING_TARE, RequirementDataType.Packaging);
			}
		}
	}

	/**
	 * <p>addMissingReq.</p>
	 *
	 * @param reqCtrlListDataItem a {@link java.util.List} object
	 * @param sourceNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param reqMsg a {@link java.lang.String} object
	 * @param reqDataType a {@link fr.becpg.repo.regulatory.RequirementDataType} object
	 */
	private void addMissingReq(List<RequirementListDataItem> reqCtrlListDataItem, NodeRef sourceNodeRef, String reqMsg, RequirementDataType reqDataType) {
		reqCtrlListDataItem.add(RequirementListDataItem.forbidden().withMessage(MLTextHelper.getI18NMessage(reqMsg))
				.withSources(Arrays.asList(sourceNodeRef)).ofDataType(reqDataType));
	}
}
