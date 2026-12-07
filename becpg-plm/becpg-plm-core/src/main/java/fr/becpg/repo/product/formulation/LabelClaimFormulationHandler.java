package fr.becpg.repo.product.formulation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.expression.Expression;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.extensions.surf.util.I18NUtil;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.formulation.FormulateException;
import fr.becpg.repo.formulation.FormulationBaseHandler;
import fr.becpg.repo.formulation.spel.SpelFormulaService;
import fr.becpg.repo.formulation.spel.SpelHelper;
import fr.becpg.repo.helper.MLTextHelper;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.ProductSpecificationData;
import fr.becpg.repo.product.data.labelclaim.LabelClaimItem;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.LabelClaimListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.repo.product.data.productList.ProcessListDataItem;
import fr.becpg.repo.regulatory.RequirementDataType;
import fr.becpg.repo.regulatory.RequirementListDataItem;
import fr.becpg.repo.regulatory.RequirementType;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.filters.DataListFilter;
import fr.becpg.repo.repository.model.BeCPGDataObject;
import fr.becpg.repo.repository.model.CompositionDataItem;

/**
 * <p>LabelClaimFormulationHandler class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
public class LabelClaimFormulationHandler extends FormulationBaseHandler<ProductData> {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(LabelClaimFormulationHandler.class);

	/** Constant <code>MESSAGE_MISSING_CLAIM="message.formulate.labelClaim.missing"</code> */
	public static final String MESSAGE_MISSING_CLAIM = "message.formulate.labelClaim.missing";

	/** Constant <code>MESSAGE_LABELCLAIM_ERROR="message.formulate.labelClaim.error"</code> */
	public static final String MESSAGE_LABELCLAIM_ERROR = "message.formulate.labelClaim.error";

	/** Constant <code>MESSAGE_NULL_PERC="message.formulate.allergen.error.nullQt"{trunked}</code> */
	public static final String MESSAGE_NULL_PERC = "message.formulate.labelClaim.error.nullQtyPerc";
	
	/** Constant <code>MESSAGE_NULL_PERC="message.formulate.allergen.error.nullQt"{trunked}</code> */
	public static final String MESSAGE_CERTIFIED_ERROR = "message.formulate.labelClaim.certifiedError";

	private static final int BASE_SORT_EXPONENT = 2;

	private static final int MAX_SORT_EXPONENT = 6;
	
	private NodeService mlNodeService;

	private SpelFormulaService formulaService;

	private AlfrescoRepository<BeCPGDataObject> alfrescoRepository;

	/**
	 * <p>Setter for the field <code>mlNodeService</code>.</p>
	 *
	 * @param mlNodeService a {@link org.alfresco.service.cmr.repository.NodeService} object.
	 */
	public void setMlNodeService(NodeService mlNodeService) {
		this.mlNodeService = mlNodeService;
	}

	/**
	 * <p>Setter for the field <code>formulaService</code>.</p>
	 *
	 * @param formulaService a {@link fr.becpg.repo.formulation.spel.SpelFormulaService} object.
	 */
	public void setFormulaService(SpelFormulaService formulaService) {
		this.formulaService = formulaService;
	}

	/**
	 * <p>Setter for the field <code>alfrescoRepository</code>.</p>
	 *
	 * @param alfrescoRepository a {@link fr.becpg.repo.repository.AlfrescoRepository} object.
	 */
	public void setAlfrescoRepository(AlfrescoRepository<BeCPGDataObject> alfrescoRepository) {
		this.alfrescoRepository = alfrescoRepository;
	}

	/** {@inheritDoc} */
	@Override
	public boolean process(ProductData productData) throws FormulateException {

		if (productData.getAspects().contains(BeCPGModel.ASPECT_ENTITY_TPL) || (productData instanceof ProductSpecificationData)) {
			return true;
		}

		int sort = BASE_SORT_EXPONENT;
		if (((productData.getEntityTpl() != null) && !productData.getEntityTpl().equals(productData))) {
			synchronizeTemplate(productData.getEntityTpl().getLabelClaimList(), productData.getLabelClaimList(), sort, false);
		}

		List<ProductSpecificationData> specDatas = new ArrayList<>(extractSpecifications(productData.getProductSpecifications()));
		if ((specDatas != null) && !specDatas.isEmpty()) {
			specDatas.sort((o1, o2) -> o1.getName().compareTo(o2.getName()));

			for (ProductSpecificationData specData : specDatas) {
				List<LabelClaimListDataItem> specLabelClaims = specData.getLabelClaimList();
				if ((specLabelClaims != null) && !specLabelClaims.isEmpty()) {
					synchronizeTemplate(specLabelClaims, productData.getLabelClaimList(), ++sort, true);
				}
			}
		}

		StandardEvaluationContext context = formulaService.createEntitySpelContext(productData);

		if ((productData.getLabelClaimList() != null) && !productData.getLabelClaimList().isEmpty()) {

			productData.getLabelClaimList().forEach(labelClaimItem -> labelClaimItem.getMissingLabelClaims().clear());
			

			List<CompositionDataItem> compoItems = new ArrayList<>();
			List<DataListFilter<ProductData, CompoListDataItem>> compoFilters = FormulationFilters.EFFECTIVE_VARIANT_COMPO;
			List<DataListFilter<ProductData, PackagingListDataItem>> packagingFilters = FormulationFilters.EFFECTIVE_VARIANT_PACKAGING;
			List<DataListFilter<ProductData, ProcessListDataItem>> processFilters = FormulationFilters.EFFECTIVE_VARIANT_PROCESS;

			if (productData.hasCompoListEl(compoFilters)) {
				compoItems.addAll(productData.getCompoList(compoFilters));
			}

			if (productData.hasPackagingListEl(packagingFilters)) {
				compoItems.addAll(productData.getPackagingList(packagingFilters));
			}

			if (productData.hasProcessListEl(processFilters)) {
				compoItems.addAll(productData.getProcessList(processFilters));
			}

			if (!compoItems.isEmpty()) {
				Set<LabelClaimListDataItem> toRemove = new HashSet<>();

				Double netQty = FormulationHelper.getNetWeight(productData, FormulationHelper.DEFAULT_NET_WEIGHT);

				productData.getLabelClaimList().forEach(labelClaimItem -> {

					LabelClaimItem labelClaim = (LabelClaimItem) alfrescoRepository.findOne(labelClaimItem.getLabelClaim());
					
					labelClaimItem.setType(labelClaim.getLabelClaimType());

					Boolean isManual = labelClaim.getIsManualListItem();

					if ((isManual != null) && isManual) {
						labelClaimItem.setIsManual(true);
					}

					if ((labelClaimItem.getIsManual() == null) || !Boolean.TRUE.equals(labelClaimItem.getIsManual())) {

						Boolean isPropagateUp = labelClaim.getIsCharactPropagateUp();

						if (Boolean.TRUE.equals(isPropagateUp)) {
							toRemove.add(labelClaimItem);
						}

						if (!LabelClaimListDataItem.VALUE_CERTIFIED.equals(labelClaimItem.getLabelClaimValue())) {
							labelClaimItem.setLabelClaimValue(null);
						}
						labelClaimItem.setPercentApplicable(null);
						labelClaimItem.setPercentClaim(null);
						
					     if ( Boolean.TRUE.equals(labelClaim.getIsCertificationPropagateUp())) {
							labelClaimItem.setCertifications(new ArrayList<>());
						 }
					}

				});

				for (CompositionDataItem compoItem : compoItems) {

					NodeRef part = compoItem.getComponent();

					Double qty = compoItem instanceof CompoListDataItem compoListDataItem ? compoListDataItem.getQtySubFormula() : compoItem.getQty();

					if ((qty != null) && (qty > 0)) {
						ProductData partProduct = (ProductData) alfrescoRepository.findOne(part);

						Double qtyUsed = compoItem instanceof CompoListDataItem compoListDataItem ? FormulationHelper.getQtyInKg(compoListDataItem) : 0d;

						if (!partProduct.isLocalSemiFinished() && partProduct.getLabelClaimList() != null) {
							for (LabelClaimListDataItem labelClaim : partProduct.getLabelClaimList()) {

								visitPart(productData, partProduct, qtyUsed, netQty, labelClaim, toRemove);

							}
						}
					}
				}

				productData.getLabelClaimList().removeAll(toRemove);

				for (LabelClaimListDataItem labelClaimDataListItem : productData.getLabelClaimList()) {
					if (!labelClaimDataListItem.getAspects().contains(BeCPGModel.ASPECT_DETAILLABLE_LIST_ITEM)) {
						labelClaimDataListItem.getAspects().add(BeCPGModel.ASPECT_DETAILLABLE_LIST_ITEM);
					}
				}
			}

			computeClaimList(productData, context);

		}
		
		if (productData.getLabelClaimList() != null) {

			productData.getLabelClaimList().forEach(labelClaimListDataItem -> {			
				LabelClaimItem labelClaim = (LabelClaimItem) alfrescoRepository.findOne(labelClaimListDataItem.getLabelClaim());

				if (!Boolean.TRUE.equals(labelClaimListDataItem.getIsManual())) {
					Double regulatoryThreshold = getLabelClaimRegulatoryThreshold(labelClaim);
					Double percentage = null;
					
					if (labelClaimListDataItem.getPercentClaim() != null) {
						if (labelClaimListDataItem.getPercentApplicable() != null) {
							percentage = labelClaimListDataItem.getPercentClaim() / labelClaimListDataItem.getPercentApplicable() * 100;
						} else {
							percentage = labelClaimListDataItem.getPercentClaim();
						}
					}
					
					String labelClaimValue = labelClaimListDataItem.getLabelClaimValue();
					if (regulatoryThreshold != null && percentage != null) {
						if (regulatoryThreshold > percentage) {
							if (labelClaimValue.equals("certified") || labelClaimValue.equals("true")) {
								productData.addError(MLTextHelper.getI18NMessage(MESSAGE_CERTIFIED_ERROR, 
									mlNodeService.getProperty(labelClaimListDataItem.getLabelClaim(), BeCPGModel.PROP_CHARACT_NAME),
									percentage,
									regulatoryThreshold));
							}
							
							labelClaimListDataItem.setLabelClaimValue("false");
						} else if (regulatoryThreshold <= percentage && !labelClaimValue.equals("certified") && !labelClaimValue.equals("suitable")) {
							labelClaimListDataItem.setLabelClaimValue("true");
						}
					}
				}
			});
		}


		return true;
	}
	
	/**
	 * <p>getLabelClaimRegulatoryThreshold.</p>
	 *
	 * @param labelClaim a {@link fr.becpg.repo.product.data.labelclaim.LabelClaimItem} object
	 * @return a {@link java.lang.Double} object
	 */
	private Double getLabelClaimRegulatoryThreshold(LabelClaimItem labelClaim) {
		return labelClaim.getLabelClaimRegulatoryThreshold();
	}

	/**
	 * <p>extractSpecifications.</p>
	 *
	 * @param specifications a {@link java.util.List} object
	 * @return a {@link java.util.Set} object
	 */
	private Set<ProductSpecificationData> extractSpecifications(List<ProductSpecificationData> specifications) {

		Set<ProductSpecificationData> ret = new HashSet<>();
		if (specifications != null) {
			for (ProductSpecificationData specification : specifications) {
				ret.add(specification);
				ret.addAll(extractSpecifications(specification.getProductSpecifications()));
			}
		}
		return ret;
	}

	/**
	 * Synchronizes a product's label claim list against a template or specification list and updates sort order.
	 *
	 * @param templateSimpleListDataList template or specification label claims
	 * @param simpleListDataList product label claims to synchronize
	 * @param sortExponent power-of-ten exponent used to space sort values
	 * @param preserveUnmatchedSort when {@code true}, items absent from {@code templateSimpleListDataList} keep their existing sort
	 */
	void synchronizeTemplate(List<LabelClaimListDataItem> templateSimpleListDataList, List<LabelClaimListDataItem> simpleListDataList,
			int sortExponent, boolean preserveUnmatchedSort) {

		if ((templateSimpleListDataList == null) || templateSimpleListDataList.isEmpty() || (simpleListDataList == null)) {
			return;
		}

		addMissingLabelClaims(templateSimpleListDataList, simpleListDataList);
		updateLabelClaimSorting(templateSimpleListDataList, simpleListDataList, sortExponent, preserveUnmatchedSort);
	}

	private void addMissingLabelClaims(List<LabelClaimListDataItem> templateList, List<LabelClaimListDataItem> targetList) {
		for (LabelClaimListDataItem tsl : templateList) {
			if ((tsl.getLabelClaim() != null) && (findLabelClaimItem(targetList, tsl.getLabelClaim()) == null)) {
				LabelClaimListDataItem toAdd = tsl.copy();
				toAdd.setName(null);
				toAdd.setNodeRef(null);
				toAdd.setParentNodeRef(null);
				toAdd.setLabelClaimValue(null);
				toAdd.setSort(null);
				targetList.add(toAdd);
			}
		}
	}

	private void updateLabelClaimSorting(List<LabelClaimListDataItem> templateList, List<LabelClaimListDataItem> targetList,
			int sortExponent, boolean preserveUnmatchedSort) {
		int sortFactor = computeSortFactor(sortExponent);
		int lastSort = 0;
		for (LabelClaimListDataItem sl : targetList) {
			if (sl.getLabelClaim() != null) {
				LabelClaimListDataItem tsl = findLabelClaimItem(templateList, sl.getLabelClaim());
				if (tsl != null) {
					Integer tplSort = tsl.getSort();
					lastSort = (tplSort != null ? tplSort : 0) * sortFactor;
					sl.setSort(lastSort);
				} else if (!preserveUnmatchedSort) {
					sl.setSort(++lastSort);
				}
			}
		}
	}

	private LabelClaimListDataItem findLabelClaimItem(List<LabelClaimListDataItem> items, NodeRef labelClaim) {
		for (LabelClaimListDataItem item : items) {
			if (labelClaim.equals(item.getLabelClaim())) {
				return item;
			}
		}
		return null;
	}

	private int computeSortFactor(int sortExponent) {
		int boundedExponent = Math.max(0, Math.min(sortExponent, MAX_SORT_EXPONENT));
		return (int) Math.pow(10, boundedExponent);
	}

	/**
	 * <p>visitPart.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param partProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param qtyUsed a {@link java.lang.Double} object
	 * @param netQty a {@link java.lang.Double} object
	 * @param subLabelClaimItem a {@link fr.becpg.repo.product.data.productList.LabelClaimListDataItem} object
	 * @param toRemove a {@link java.util.Set} object
	 */
	private void visitPart(ProductData productData, ProductData partProduct, Double qtyUsed, Double netQty, LabelClaimListDataItem subLabelClaimItem,
			Set<LabelClaimListDataItem> toRemove) {

		LabelClaimListDataItem labelClaimItem = productData.getLabelClaimList().stream()
				.filter(n -> ((n.getLabelClaim() != null) && n.getLabelClaim().equals(subLabelClaimItem.getLabelClaim()))).findFirst().orElse(null);
		
		LabelClaimItem labelClaim = (LabelClaimItem) alfrescoRepository.findOne(subLabelClaimItem.getLabelClaim());
		
		if ((labelClaimItem == null) && Boolean.TRUE.equals(labelClaim.getIsCharactPropagateUp())) {

			labelClaimItem = subLabelClaimItem.copy();
			labelClaimItem.setName(null);
			labelClaimItem.setNodeRef(null);
			labelClaimItem.setParentNodeRef(null);
			labelClaimItem.setLabelClaimValue(null);
			labelClaimItem.setSort(null);
			labelClaimItem.setCertifications(new ArrayList<>());
			productData.getLabelClaimList().add(labelClaimItem);
		} 

		if (labelClaimItem != null) {

			if (((labelClaimItem.getIsManual() == null) || !Boolean.TRUE.equals(labelClaimItem.getIsManual()))) {

				if (logger.isDebugEnabled()) {
					logger.debug("Visiting labelClaim " + extractName(labelClaimItem.getLabelClaim()) + " isManual: " + labelClaimItem.getIsManual()
							+ " equals to subLabelClaimItem: " + subLabelClaimItem.equals(labelClaimItem));
				}

				Double percApplicable = subLabelClaimItem.getPercentApplicable();

				if (percApplicable == null) {
					percApplicable = 100d;
				}

				Double percClaim = subLabelClaimItem.getPercentClaim();

				if (subLabelClaimItem.getLabelClaimValue() != null) {
					switch (subLabelClaimItem.getLabelClaimValue()) {
					case LabelClaimListDataItem.VALUE_TRUE:
					case LabelClaimListDataItem.VALUE_CERTIFIED:
						if ((labelClaimItem.getLabelClaimValue() == null)
								|| LabelClaimListDataItem.VALUE_NA.equals(labelClaimItem.getLabelClaimValue())) {
							labelClaimItem.setIsClaimed(true);
						}

						if (percClaim == null) {
							percClaim = 100d;
						}

						break;
					case LabelClaimListDataItem.VALUE_NA:
						if (labelClaimItem.getLabelClaimValue() == null) {
							labelClaimItem.setLabelClaimValue(LabelClaimListDataItem.VALUE_NA);
						}

						percApplicable = 0d;
						percClaim = 0d;

						break;
					case LabelClaimListDataItem.VALUE_SUITABLE:
						if ((labelClaimItem.getIsClaimed() || (labelClaimItem.getLabelClaimValue() == null))
								|| LabelClaimListDataItem.VALUE_NA.equals(labelClaimItem.getLabelClaimValue())) {
							labelClaimItem.setLabelClaimValue(LabelClaimListDataItem.VALUE_SUITABLE);
						}

						if (percClaim == null) {
							percClaim = 100d;
						}

						break;
					case LabelClaimListDataItem.VALUE_FALSE:
						if ((labelClaimItem.getLabelClaimValue() == null) || !labelClaimItem.getLabelClaimValue().isEmpty()) {
							labelClaimItem.setIsClaimed(false);
						}
						if (!Boolean.TRUE.equals(labelClaimItem.getIsFormulated())) {
							addMissingLabelClaims(partProduct, labelClaimItem);
						}
						percClaim = 0d;

						break;
					case LabelClaimListDataItem.VALUE_EMPTY:
					default:
						if (logger.isDebugEnabled()) {
							logger.debug("case empty/default for " + extractName(subLabelClaimItem.getLabelClaim()) + " (value is: \""
									+ subLabelClaimItem.getLabelClaimValue() + "\")");
						}
						if (!Boolean.TRUE.equals(labelClaimItem.getIsFormulated())) {
							addMissingLabelClaimReq(productData, partProduct, labelClaimItem);
							addMissingLabelClaims(partProduct, labelClaimItem);
						}

						percClaim = 0d;

						labelClaimItem.setLabelClaimValue(LabelClaimListDataItem.VALUE_EMPTY);
						break;
					}
				} else {
					if (logger.isDebugEnabled()) {
						logger.debug(extractName(subLabelClaimItem.getLabelClaim()) + " has null label claim value");
					}
					percClaim = 0d;

					if (!Boolean.TRUE.equals(labelClaimItem.getIsFormulated())) {
						addMissingLabelClaimReq(productData, partProduct, labelClaimItem);
						addMissingLabelClaims(partProduct, labelClaimItem);
					}

					labelClaimItem.setLabelClaimValue(LabelClaimListDataItem.VALUE_EMPTY);
				}

				// Add qty
				if (productData.isGeneric()) {
					// Generic raw material
					if (subLabelClaimItem.getPercentClaim() != null) {
						if ((labelClaimItem.getPercentClaim() == null) || (labelClaimItem.getPercentClaim() > subLabelClaimItem.getPercentClaim())) {
							labelClaimItem.setPercentClaim(subLabelClaimItem.getPercentClaim());
						}
					}

					if (subLabelClaimItem.getPercentApplicable() != null) {
						if ((labelClaimItem.getPercentApplicable() == null)
								|| (labelClaimItem.getPercentApplicable() < subLabelClaimItem.getPercentApplicable())) {
							labelClaimItem.setPercentApplicable(subLabelClaimItem.getPercentApplicable());
						}
					}

				} else {

					if ((percApplicable != null) && (qtyUsed != null)) {

						Double value = percApplicable * qtyUsed;
						if ((netQty != null) && (netQty != 0d)) {
							value = value / netQty;
						}
						if (labelClaimItem.getPercentApplicable() != null) {
							value += labelClaimItem.getPercentApplicable();
						}

						labelClaimItem.setPercentApplicable(value);

					}

					if ((percClaim != null) && (qtyUsed != null)) {

						Double value = percClaim * qtyUsed;
						if ((netQty != null) && (netQty != 0d)) {
							value = value / netQty;
						}

						if (logger.isDebugEnabled()) {
							logger.debug("Add " + extractName(subLabelClaimItem.getLabelClaim()) + "[" + partProduct.getName() + "] - " + percClaim
									+ "% * " + qtyUsed + " / " + netQty + "(=" + value + " ) kg to " + labelClaimItem.getPercentClaim());
						}
						if (labelClaimItem.getPercentClaim() != null) {
							value += labelClaimItem.getPercentClaim();
						}

						labelClaimItem.setPercentClaim(value);

					}

				}

			}
			if (Boolean.TRUE.equals(labelClaim.getIsCertificationPropagateUp())) {
				List<NodeRef> currentCerts = labelClaimItem.getCertifications();
				if (currentCerts == null) {
					currentCerts = new ArrayList<>();
					labelClaimItem.setCertifications(currentCerts);
				}
				for (NodeRef cert : subLabelClaimItem.getCertifications()) {
					if ((cert != null) && !currentCerts.contains(cert)) {
						currentCerts.add(cert);
					}
				}
			}
			toRemove.remove(labelClaimItem);

		}

	}

	/**
	 * <p>addMissingLabelClaims.</p>
	 *
	 * @param partProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param labelClaimItem a {@link fr.becpg.repo.product.data.productList.LabelClaimListDataItem} object
	 */
	private void addMissingLabelClaims(ProductData partProduct, LabelClaimListDataItem labelClaimItem) {
		if (!labelClaimItem.getMissingLabelClaims().contains(partProduct.getNodeRef())) {
			if (logger.isDebugEnabled()) {
				logger.debug("Adding part " + partProduct.getName() + " (" + partProduct.getNodeRef() + ") to missing list");
			}
			labelClaimItem.getMissingLabelClaims().add(partProduct.getNodeRef());
			List<LabelClaimListDataItem> partMatchingLclItems = getLclItemFromProduct(partProduct, labelClaimItem.getLabelClaim());
			for (LabelClaimListDataItem matchingLclItem : partMatchingLclItems) {
				for (NodeRef toAdd : matchingLclItem.getMissingLabelClaims()) {
					if (!labelClaimItem.getMissingLabelClaims().contains(toAdd)) {
						labelClaimItem.getMissingLabelClaims().add(toAdd);
					}
				}
			}
		}
	}

	/**
	 * <p>addMissingLabelClaimReq.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param partProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param labelClaimItem a {@link fr.becpg.repo.product.data.productList.LabelClaimListDataItem} object
	 */
	private void addMissingLabelClaimReq(ProductData productData, ProductData partProduct, LabelClaimListDataItem labelClaimItem) {

		productData.getReqCtrlList()
				.add(RequirementListDataItem.build().ofType(RequirementType.Info)
						.withMessage(MLTextHelper.getI18NMessage(MESSAGE_MISSING_CLAIM,
								mlNodeService.getProperty(labelClaimItem.getLabelClaim(), BeCPGModel.PROP_CHARACT_NAME)))
						.withCharact(labelClaimItem.getLabelClaim()).ofDataType(RequirementDataType.Labelclaim)
						.withSources(Arrays.asList(partProduct.getNodeRef())));

	}

	/**
	 * <p>getLclItemFromProduct.</p>
	 *
	 * @param product a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param lclCharact a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link java.util.List} object
	 */
	private List<LabelClaimListDataItem> getLclItemFromProduct(ProductData product, NodeRef lclCharact) {
		return product.getLabelClaimList().stream().filter(lcl -> lclCharact.equals(lcl.getLabelClaim())).collect(Collectors.toList());
	}

	/**
	 * <p>extractName.</p>
	 *
	 * @param labelClaimNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link java.lang.String} object
	 */
	private String extractName(NodeRef labelClaimNodeRef) {
		LabelClaimItem labelClaim = (LabelClaimItem) alfrescoRepository.findOne(labelClaimNodeRef);
		return labelClaim.getCharactName();
	}

	/**
	 * <p>computeClaimList.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param context a {@link org.springframework.expression.spel.support.StandardEvaluationContext} object
	 */
	private void computeClaimList(ProductData productData, StandardEvaluationContext context) {
		if (productData.getLabelClaimList() != null) {
			for (LabelClaimListDataItem labelClaimListDataItem : productData.getLabelClaimList()) {
				labelClaimListDataItem.setIsFormulated(false);
				labelClaimListDataItem.setErrorLog(null);
				if (((labelClaimListDataItem.getIsManual() == null) || !labelClaimListDataItem.getIsManual())
						&& (labelClaimListDataItem.getLabelClaim() != null)) {
					
					LabelClaimItem labelClaim = (LabelClaimItem) alfrescoRepository.findOne(labelClaimListDataItem.getLabelClaim());

					String formulaText = labelClaim.getLabelClaimFormula();
					if ((formulaText != null) && (formulaText.length() > 0)) {
						try {
							labelClaimListDataItem.setIsFormulated(true);

							String[] formulas = SpelHelper.formatMTFormulas(formulaText);
							for (String formula : formulas) {

								Matcher varFormulaMatcher = SpelHelper.formulaVarPattern.matcher(formula);
								if (varFormulaMatcher.matches()) {
									Expression exp = formulaService.parseExpression(varFormulaMatcher.group(2));
									context.setVariable(varFormulaMatcher.group(1), exp.getValue(context));
								} else {
									Expression exp = formulaService.parseExpression(formula);
									Object ret = exp.getValue(context);
									if (ret instanceof Boolean) {
										labelClaimListDataItem.setIsClaimed((Boolean) ret);
									} else {
										if(ret instanceof String) {
											labelClaimListDataItem.setLabelClaimValue((String) ret);
										} else {
											labelClaimListDataItem.setLabelClaimValue(LabelClaimListDataItem.VALUE_EMPTY);
											labelClaimListDataItem.setErrorLog(
													I18NUtil.getMessage("message.formulate.formula.incorrect.type.boolean", Locale.getDefault()));
										}
									}
								}
							}

						} catch (Exception e) {
							labelClaimListDataItem.setErrorLog(e.getLocalizedMessage());
							if (logger.isDebugEnabled()) {
								logger.debug("Error in formula :" + SpelHelper.formatFormula(formulaText), e);
							}
						}
					}
				}

				if (labelClaimListDataItem.getErrorLog() != null) {

					productData.getReqCtrlList()
							.add(RequirementListDataItem.tolerated()
									.withMessage(MLTextHelper.getI18NMessage(MESSAGE_LABELCLAIM_ERROR,
											mlNodeService.getProperty(labelClaimListDataItem.getLabelClaim(), BeCPGModel.PROP_CHARACT_NAME),
											labelClaimListDataItem.getErrorLog()))
									.withCharact(labelClaimListDataItem.getLabelClaim()).ofDataType(RequirementDataType.Labelclaim));
				}

			}
		}

	}

}
