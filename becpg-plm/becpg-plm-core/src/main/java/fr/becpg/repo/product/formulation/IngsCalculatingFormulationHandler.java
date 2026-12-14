/*
 *
 */
package fr.becpg.repo.product.formulation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.apache.commons.lang3.mutable.MutableInt;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.extensions.webscripts.GUID;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.data.hierarchicalList.Composite;
import fr.becpg.repo.data.hierarchicalList.CompositeHelper;
import fr.becpg.repo.formulation.FormulationBaseHandler;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.MLTextHelper;
import fr.becpg.repo.product.data.LocalSemiFinishedProductData;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.ProductSpecificationData;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.ing.IngItem;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.IngListDataItem;
import fr.becpg.repo.product.formulation.labeling.EvaporatedDataItem;
import fr.becpg.repo.product.helper.IngListHelper;
import fr.becpg.repo.regulatory.RegulatoryHelper;
import fr.becpg.repo.regulatory.RequirementDataType;
import fr.becpg.repo.regulatory.RequirementListDataItem;
import fr.becpg.repo.regulatory.RequirementType;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;

/**
 * The Class IngsCalculatingVisitor.
 *
 * @author querephi
 * @version $Id: $Id
 */
public class IngsCalculatingFormulationHandler extends FormulationBaseHandler<ProductData> {

	/** The Constant NO_GRP. */
	public static final String NO_GRP = "-";

	/** Constant <code>MESSAGE_MISSING_INGLIST="message.formulate.missing.ingList"</code> */
	private static final String MESSAGE_MISSING_INGLIST = "message.formulate.missing.ingList";
	/** Constant <code>MESSAGE_INCORRECT_INGLIST_TOTAL="message.formulate.incorrect.ingList.tot"{trunked}</code> */
	private static final String MESSAGE_INCORRECT_INGLIST_TOTAL = "message.formulate.incorrect.ingList.total";

	private static final double NO_CONCENTRATION = 1d;
	private static final double MIN_EVAPORATING_QTY = 0.000000001d;

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(IngsCalculatingFormulationHandler.class);

	private NodeService nodeService;

	private AssociationService associationService;

	protected AlfrescoRepository<RepositoryEntity> alfrescoRepository;

	/**
	 * <p>
	 * Setter for the field <code>nodeService</code>.
	 * </p>
	 *
	 * @param nodeService
	 *            a {@link org.alfresco.service.cmr.repository.NodeService}
	 *            object.
	 */
	public void setNodeService(NodeService nodeService) {
		this.nodeService = nodeService;
	}

	/**
	 * <p>Setter for the field <code>associationService</code>.</p>
	 *
	 * @param associationService a {@link fr.becpg.repo.helper.AssociationService} object
	 */
	public void setAssociationService(AssociationService associationService) {
		this.associationService = associationService;
	}

	/**
	 * <p>
	 * Setter for the field <code>alfrescoRepository</code>.
	 * </p>
	 *
	 * @param alfrescoRepository
	 *            a {@link fr.becpg.repo.repository.AlfrescoRepository} object.
	 */
	public void setAlfrescoRepository(AlfrescoRepository<RepositoryEntity> alfrescoRepository) {
		this.alfrescoRepository = alfrescoRepository;
	}

	/** {@inheritDoc} */
	@Override
	public boolean process(ProductData formulatedProduct) {

		if (!(formulatedProduct.getAspects().contains(BeCPGModel.ASPECT_ENTITY_TPL) || (formulatedProduct instanceof ProductSpecificationData))) {

			Map<NodeRef, RequirementListDataItem> reqCtrlMap = new HashMap<>();

			if (accept(formulatedProduct)) {

				if (formulatedProduct.getIngList() != null) {
					for (IngListDataItem il : formulatedProduct.getIngList()) {
						if (!Boolean.TRUE.equals(il.getIsManual())) {
							// reset
							il.setQtyPerc(null);
							il.setQtyPerc1(null);
							il.setQtyPerc2(null);
							il.setQtyPerc3(null);
							il.setQtyPerc4(null);
							il.setQtyPercWithYield(null);
							il.setQtyPercWithSecondaryYield(null);
							il.setMini(null);
							il.setMaxi(null);
							il.setIsGMO(false);
							il.setIsProcessingAid(true);
							il.setIsSupport(true);
							il.setIsImpurity(true);
							il.setIsNano(false);
							il.setIsIonized(false);
							il.getGeoOrigin().clear();
							il.getGeoTransfo().clear();
							il.getBioOrigin().clear();
							il.getClaims().clear();
							il.setDeclType(null);
							// Reconstitution is re-derived from the variants on each formulation (generic products)
							il.setReconstitutionRate(null);
							il.setReconstitutionPriority(null);
							il.setDiluentRef(null);
							il.setTargetReconstitutionRef(null);
							if (il.getAspects() != null) {
								il.getAspects().remove(PLMModel.ASPECT_RECONSTITUTABLE);
							}
						}
					}
				} else {
					formulatedProduct.setIngList(new ArrayList<>());
				}

				// IngList
				calculateIL(formulatedProduct, reqCtrlMap);
			}

			if (!reqCtrlMap.isEmpty()) {
				if (formulatedProduct.getReqCtrlList() == null) {
					formulatedProduct.setReqCtrlList(new ArrayList<>());
				}

				formulatedProduct.getReqCtrlList().addAll(reqCtrlMap.values());
			}
		}

		return true;
	}

	/**
	 * <p>accept.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @return a boolean
	 */
	private boolean accept(ProductData formulatedProduct) {
		return !Boolean.TRUE.equals(formulatedProduct.getIsIngListManual())
				&& formulatedProduct.hasCompoListEl(FormulationFilters.EFFECTIVE_VARIANT_COMPO)
				&& (alfrescoRepository.hasDataList(formulatedProduct, PLMModel.TYPE_INGLIST)
						|| alfrescoRepository.hasDataList(formulatedProduct, PLMModel.TYPE_INGLABELINGLIST));
	}

	/**
	 * Calculate the ingredient list of a product.
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param reqCtrlMap a {@link java.util.Map} object
	 */
	private void calculateIL(ProductData formulatedProduct, Map<NodeRef, RequirementListDataItem> reqCtrlMap) {

		List<CompoListDataItem> compoList = formulatedProduct.getCompoList(FormulationFilters.EFFECTIVE_VARIANT_COMPO);

		Map<String, IngListDataItem> totalQtyIngMap = new HashMap<>();
		Map<String, IngListDataItem> totalQtyOmittedIngMap = new HashMap<>();
		Set<String> hasExplicitMaxi = new HashSet<>();

		List<IngListDataItem> retainNodes = new ArrayList<>();

		// manuel
		for (IngListDataItem i : formulatedProduct.getIngList()) {
			if (Boolean.TRUE.equals(i.getIsManual())) {
				retainNodes.add(i);
			}
		}

		Set<NodeRef> visited = new HashSet<>();
		ComponentYieldLossBalance yieldLossBalance = new ComponentYieldLossBalance();

		boolean shouldSort = (compoList != null) && (compoList.size() > 1);

		double totalQtyUsedWithYield = 0d;
		double totalVolumeUsed = 0d;
		if (compoList != null) {
			for (CompoListDataItem compoItem : compoList) {

				if ((compoItem.getQtySubFormula() != null) && (compoItem.getQtySubFormula() > 0)) {
					ProductData componentProductData = (ProductData) alfrescoRepository.findOne(compoItem.getProduct());

					if ((!DeclarationType.Omit.equals(compoItem.getDeclType()))
							&& (!(componentProductData instanceof LocalSemiFinishedProductData))) {

						if (!shouldOmit(componentProductData)) {

							visitILOfPart(formulatedProduct, compoItem, componentProductData, retainNodes, totalQtyIngMap, totalQtyOmittedIngMap,
									hasExplicitMaxi, reqCtrlMap, visited, yieldLossBalance);

							Double qty = FormulationHelper.getQtyInKg(compoItem);
							if (qty != null) {
								totalQtyUsedWithYield += (qty * FormulationHelper.getYield(compoItem)) / 100d;
							}

							Double vol = compoItem.getVolume();
							if (vol != null) {
								totalVolumeUsed += vol / 100d;
							}
						}

					}

				}

			}
		}

		formulatedProduct.getIngList().retainAll(retainNodes);

		if (totalQtyUsedWithYield != 0d) {

			Set<EvaporatedDataItem> evaporatedDataItems = new HashSet<>();

			CompositeIngredientYieldBalancer yieldBalancer = new CompositeIngredientYieldBalancer(formulatedProduct.getIngList(),
					this::hasEvaporationData);

			for (IngListDataItem ingListDataItem : formulatedProduct.getIngList()) {

				IngListDataItem totalQtyIng = totalQtyIngMap.get(ingListDataItem.getName());
				IngListDataItem totalQtyOmittedIng = totalQtyOmittedIngMap.get(ingListDataItem.getName());

				// Use omitted ingredient totals if ingredient is omitted, otherwise use non-omitted totals
				IngListDataItem totalToUse = DeclarationType.Omit.equals(ingListDataItem.getDeclType()) ? totalQtyOmittedIng : totalQtyIng;

				Double totalQty = totalToUse != null ? totalToUse.getQtyPerc() : null;
				Double totalQty1 = totalToUse != null ? totalToUse.getQtyPerc1() : null;
				Double totalQty2 = totalToUse != null ? totalToUse.getQtyPerc2() : null;
				Double totalQty3 = totalToUse != null ? totalToUse.getQtyPerc3() : null;
				Double totalQty4 = totalToUse != null ? totalToUse.getQtyPerc4() : null;
				Double totalQty5 = totalToUse != null ? totalToUse.getQtyPerc5() : null;
				Double totalQtyMini = totalToUse != null ? totalToUse.getMini() : null;
				Double totalQtyMaxi = totalToUse != null ? totalToUse.getMaxi() : null;
				Double totalQtyIngWithYield = totalToUse != null ? totalToUse.getQtyPercWithYield() : null;
				Double totalVol = totalToUse != null ? totalToUse.getVolumeQtyPerc() : null;

				if (totalQty != null) {
					ingListDataItem.setQtyPerc(totalQty / totalQtyUsedWithYield);
				} else {
					ingListDataItem.setQtyPerc(null);
				}
				if (totalQty1 != null) {
					ingListDataItem.setQtyPerc1(totalQty1 / totalQtyUsedWithYield);
				} else {
					ingListDataItem.setQtyPerc1(null);
				}
				if (totalQty2 != null) {
					ingListDataItem.setQtyPerc2(totalQty2 / totalQtyUsedWithYield);
				} else {
					ingListDataItem.setQtyPerc2(null);
				}
				if (totalQty3 != null) {
					if (formulatedProduct.isGeneric()) {
						ingListDataItem.setQtyPerc3(totalQty3);
					} else {
						ingListDataItem.setQtyPerc3(totalQty3 / totalQtyUsedWithYield);
					}
				}
				if (totalQty4 != null) {
					if (formulatedProduct.isGeneric()) {
						ingListDataItem.setQtyPerc4(totalQty4);
					} else {
						ingListDataItem.setQtyPerc4(totalQty4 / totalQtyUsedWithYield);
					}
				}

				if (totalQty5 != null) {
					ingListDataItem.setQtyPerc5(totalQty5 / totalQtyUsedWithYield);
				} else {
					ingListDataItem.setQtyPerc5(null);
				}

				if (totalVol != null) {
					ingListDataItem.setVolumeQtyPerc(totalVol / totalVolumeUsed);
				} else {
					ingListDataItem.setVolumeQtyPerc(null);
				}

				if (totalQtyMini != null) {
					if (formulatedProduct.isGeneric()) {
						ingListDataItem.setMini(totalQtyMini);
					} else {
						ingListDataItem.setMini(totalQtyMini / totalQtyUsedWithYield);
					}
				}
				if (totalQtyMaxi != null && hasExplicitMaxi.contains(ingListDataItem.getName())) {
					if (formulatedProduct.isGeneric()) {
						ingListDataItem.setMaxi(totalQtyMaxi);
					} else {
						ingListDataItem.setMaxi(totalQtyMaxi / totalQtyUsedWithYield);
					}
				}

				if ((totalQtyIngWithYield != null) && !formulatedProduct.isGeneric()) {
					double primaryYieldFactor = formulatedProduct.getYield() != null ? formulatedProduct.getYield() / 100d : 1d;
					Double qtyPercWithYield = totalQtyIngWithYield / totalQtyUsedWithYield;

					if (yieldBalancer.isEvaporating(ingListDataItem)) {
						Double evaporateRate = getEvaporateRate(ingListDataItem);
						evaporatedDataItems.add(new EvaporatedDataItem(ingListDataItem.getIng(), evaporateRate, null, null));
					} else {
						qtyPercWithYield /= primaryYieldFactor;
					}
					ingListDataItem.setQtyPercWithYield(qtyPercWithYield);
				} else {
					ingListDataItem.setQtyPercWithYield(null);
				}

				// add detailable aspect
				if (!ingListDataItem.getAspects().contains(BeCPGModel.ASPECT_DETAILLABLE_LIST_ITEM)) {
					ingListDataItem.getAspects().add(BeCPGModel.ASPECT_DETAILLABLE_LIST_ITEM);
				}
			}

			Function<NodeRef, IngListDataItem> evaporationTarget = nodeRef -> findEvaporationTarget(formulatedProduct, yieldBalancer, nodeRef);

			if (!formulatedProduct.isGeneric()) {
				applyUnabsorbedComponentYieldLoss(formulatedProduct, new YieldEvaporation(evaporatedDataItems,
						yieldLossBalance.getUnabsorbedLoss() / totalQtyUsedWithYield, NO_CONCENTRATION, evaporationTarget), yieldBalancer);
				applyEvaporation(formulatedProduct, evaporatedDataItems, evaporationTarget, yieldBalancer);
			}

			initQtyPercWithSecondaryYield(formulatedProduct, evaporatedDataItems, yieldBalancer);

			if (!formulatedProduct.isGeneric()) {
				applySecondaryEvaporation(formulatedProduct, evaporatedDataItems, evaporationTarget, yieldBalancer);
			}

			boolean fixCompositeYield = !formulatedProduct.isGeneric() && !evaporatedDataItems.isEmpty()
					&& formulatedProduct.getIngList().stream().anyMatch(item -> item.getParent() != null);

			yieldBalancer.aggregateParentQtyPercWithYield();

			if (fixCompositeYield) {
				yieldBalancer.spreadEvaporationOverSubIngredients();
				normalizeQtyPercWithYield(formulatedProduct.getIngList());
			}

		}

		// sort collection
		if (shouldSort) {
			sortIL(formulatedProduct.getIngList());
		}
	}

	/**
	 * Starts the "with secondary yield" percentages from the "with yield" ones once the evaporation of the
	 * product yield has been applied.
	 * <p>
	 * The secondary yield applies after the product yield (see #21401): an evaporating ingredient must
	 * therefore lose the secondary evaporation on top of the water already lost to the product yield, as
	 * the labeling does with the combined yield. Starting from the quantity before evaporation counted the
	 * water lost to the product yield as still present, and the rescaling to 100 % then spread the error
	 * over every other ingredient (see #34489). Non evaporating ingredients are concentrated by the
	 * secondary yield; evaporating ones keep their quantity until the secondary evaporation is applied.
	 *
	 * @param formulatedProduct the product being formulated
	 * @param evaporatedDataItems the evaporating ingredients, completed with those found here
	 * @param yieldBalancer tells which ingredients evaporate
	 */
	private void initQtyPercWithSecondaryYield(ProductData formulatedProduct, Set<EvaporatedDataItem> evaporatedDataItems,
			CompositeIngredientYieldBalancer yieldBalancer) {

		boolean hasSecondaryYield = !formulatedProduct.isGeneric() && (formulatedProduct.getSecondaryYield() != null)
				&& (formulatedProduct.getSecondaryYield() != 0d);

		for (IngListDataItem ingListDataItem : formulatedProduct.getIngList()) {
			Double qtyPercWithSecondaryYield = null;
			if (hasSecondaryYield) {
				qtyPercWithSecondaryYield = ingListDataItem.getQtyPercWithYield() != null ? ingListDataItem.getQtyPercWithYield()
						: ingListDataItem.getQtyPerc();
				if (qtyPercWithSecondaryYield != null) {
					qtyPercWithSecondaryYield = applySecondaryYieldFactor(formulatedProduct, ingListDataItem, qtyPercWithSecondaryYield,
							evaporatedDataItems, yieldBalancer);
				}
			}
			ingListDataItem.setQtyPercWithSecondaryYield(qtyPercWithSecondaryYield);
		}
	}

	/**
	 * Concentrates a percentage by the secondary yield, unless the ingredient evaporates: its quantity is
	 * then kept and the ingredient is registered for the secondary evaporation.
	 *
	 * @param formulatedProduct the product being formulated
	 * @param ingListDataItem the ingredient
	 * @param qtyPerc the percentage after the product yield
	 * @param evaporatedDataItems the evaporating ingredients
	 * @param yieldBalancer tells which ingredients evaporate
	 * @return the percentage before the secondary evaporation
	 */
	private Double applySecondaryYieldFactor(ProductData formulatedProduct, IngListDataItem ingListDataItem, Double qtyPerc,
			Set<EvaporatedDataItem> evaporatedDataItems, CompositeIngredientYieldBalancer yieldBalancer) {
		if (yieldBalancer.isEvaporating(ingListDataItem)) {
			evaporatedDataItems.add(new EvaporatedDataItem(ingListDataItem.getIng(), getEvaporateRate(ingListDataItem), null, null));
			return qtyPerc;
		}
		return qtyPerc / (formulatedProduct.getSecondaryYield() / 100d);
	}

	/**
	 * Restores the "sum of top-level percentages = 100 %" invariant on the "with yield" columns.
	 * <p>
	 * The top-level "with yield" percentages are mass fractions of the finished product and must
	 * therefore sum to 100 %, exactly like the plain {@code qtyPerc} column. When a sub-ingredient
	 * carries an evaporation rate but the evaporating ingredients cannot absorb the whole product
	 * yield loss (net quantity implying more evaporation than the rates account for), part of the
	 * evaporation budget stays unapplied and the items remain over-concentrated, producing a sum
	 * above 100 % (see #34702). Rescaling every "with yield" value by {@code 100 / topLevelSum} is
	 * equivalent to concentrating the non-evaporating ingredients by the effective yield (the
	 * evaporation actually applied) instead of the raw net/gross yield, and preserves the
	 * parent = sum-of-children invariant since parents and children are scaled by the same factor.
	 * <p>
	 * The correction is only applied when the list is a complete 100 % list (its {@code qtyPerc}
	 * top-level sum is ~100 %), so partial lists (omitted ingredients, etc.) are left untouched.
	 *
	 * @param ingList the formulated product ingredient list
	 */
	private void normalizeQtyPercWithYield(List<IngListDataItem> ingList) {

		double topLevelQtyPerc = 0d;
		for (IngListDataItem item : ingList) {
			if ((item.getParent() == null) && (item.getQtyPerc() != null)) {
				topLevelQtyPerc += item.getQtyPerc();
			}
		}

		if (Math.abs(topLevelQtyPerc - 100d) > 1d) {
			return;
		}

		rescaleToHundred(ingList, IngListDataItem::getQtyPercWithYield, IngListDataItem::setQtyPercWithYield);
		rescaleToHundred(ingList, IngListDataItem::getQtyPercWithSecondaryYield, IngListDataItem::setQtyPercWithSecondaryYield);
	}

	/**
	 * Rescales a "with yield" percentage column so that the top-level values sum to 100 %.
	 *
	 * @param ingList the ingredient list
	 * @param getter the accessor of the column to rescale
	 * @param setter the mutator of the column to rescale
	 */
	private void rescaleToHundred(List<IngListDataItem> ingList, Function<IngListDataItem, Double> getter,
			BiConsumer<IngListDataItem, Double> setter) {

		double topLevelSum = 0d;
		for (IngListDataItem item : ingList) {
			if (item.getParent() == null) {
				Double value = getter.apply(item);
				if (value != null) {
					topLevelSum += value;
				}
			}
		}

		if (topLevelSum <= 0.000001d) {
			return;
		}

		double factor = 100d / topLevelSum;
		if (Math.abs(factor - 1d) < 0.0001d) {
			return;
		}

		if (logger.isDebugEnabled()) {
			logger.debug("Normalizing ingList with-yield column: top-level sum=" + topLevelSum + " factor=" + factor);
		}

		for (IngListDataItem item : ingList) {
			Double value = getter.apply(item);
			if (value != null) {
				setter.accept(item, value * factor);
			}
		}
	}

	/**
	 * <p>shouldOmit.</p>
	 *
	 * @param componentProductData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @return a boolean
	 */
	private boolean shouldOmit(ProductData componentProductData) {
		boolean shouldOmit = false;
		if (componentProductData.getIngList() != null && !componentProductData.getIngList().isEmpty()) {
			shouldOmit = true;
			for (IngListDataItem ingListItem : componentProductData.getIngList()) {
				DeclarationType ingDeclarationType = ingListItem.getDeclType();

				if (!DeclarationType.Omit.equals(ingDeclarationType)) {
					shouldOmit = false;
					break;
				}
			}
		}
		return shouldOmit;
	}

	/**
	 * <p>hasEvaporationData.</p>
	 *
	 * @param ingListDataItem a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @return a boolean
	 */
	private boolean hasEvaporationData(IngListDataItem ingListDataItem) {
		return EvaporatingFormulationHelper.hasEvaporationData(ingListDataItem.getIng(), nodeService);
	}

	/**
	 * <p>getEvaporateRate.</p>
	 *
	 * @param ingListDataItem a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @return a {@link java.lang.Double} object
	 */
	private Double getEvaporateRate(IngListDataItem ingListDataItem) {
		return EvaporatingFormulationHelper.getEvaporateRate(ingListDataItem.getIng(), nodeService);
	}

	/**
	 * Applies the product yield evaporation on the "with yield" percentages.
	 *
	 * @param formulatedProduct the formulated product
	 * @param evaporatedDataItems the evaporating ingredients
	 * @param evaporationTarget finds the ingredient list item an evaporating ingredient applies to
	 * @param yieldBalancer tells which ingredients evaporate and keeps their ancestors consistent
	 */
	private void applyEvaporation(ProductData formulatedProduct, Set<EvaporatedDataItem> evaporatedDataItems,
			Function<NodeRef, IngListDataItem> evaporationTarget, CompositeIngredientYieldBalancer yieldBalancer) {
		applyEvaporation(formulatedProduct, YieldEvaporation.ofYield(evaporatedDataItems, formulatedProduct.getYield(), evaporationTarget),
				IngListDataItem::getQtyPercWithYield, IngListDataItem::setQtyPercWithYield, yieldBalancer);
	}

	/**
	 * Applies the secondary yield evaporation on the "with secondary yield" percentages.
	 *
	 * @param formulatedProduct the formulated product
	 * @param evaporatedDataItems the evaporating ingredients
	 * @param evaporationTarget finds the ingredient list item an evaporating ingredient applies to
	 * @param yieldBalancer tells which ingredients evaporate and keeps their ancestors consistent
	 */
	private void applySecondaryEvaporation(ProductData formulatedProduct, Set<EvaporatedDataItem> evaporatedDataItems,
			Function<NodeRef, IngListDataItem> evaporationTarget, CompositeIngredientYieldBalancer yieldBalancer) {
		applyEvaporation(formulatedProduct, YieldEvaporation.ofYield(evaporatedDataItems, formulatedProduct.getSecondaryYield(), evaporationTarget),
				IngListDataItem::getQtyPercWithSecondaryYield, IngListDataItem::setQtyPercWithSecondaryYield, yieldBalancer);
	}

	/**
	 * Takes the yield loss of the composition lines without water ingredient from the water of the recipe.
	 * <p>
	 * The loss is expressed on the mass obtained after the line yields, as the percentages are at this stage:
	 * the evaporating ingredients lose it and nothing is concentrated again (see #39057).
	 *
	 * @param formulatedProduct the formulated product
	 * @param evaporation the loss to take from the evaporating ingredients
	 * @param yieldBalancer tells which ingredients evaporate and keeps their ancestors consistent
	 */
	private void applyUnabsorbedComponentYieldLoss(ProductData formulatedProduct, YieldEvaporation evaporation,
			CompositeIngredientYieldBalancer yieldBalancer) {
		if (logger.isDebugEnabled() && evaporation.evaporates()) {
			logger.debug("Component yield loss taken from the water of " + formulatedProduct.getName() + ": " + evaporation.evaporatingQty());
		}
		applyEvaporation(formulatedProduct, evaporation, IngListDataItem::getQtyPercWithYield, IngListDataItem::setQtyPercWithYield, yieldBalancer);
	}

	/**
	 * An evaporation to apply on a "with yield" column: the evaporating ingredients, the quantity they lose,
	 * the factor concentrating what remains and the way to find their list items.
	 *
	 * @param evaporatedDataItems the evaporating ingredients
	 * @param evaporatingQty the quantity to evaporate, in percent points
	 * @param yieldFactor the factor the evaporating ingredients are divided by once evaporated
	 * @param evaporationTarget finds the ingredient list item an evaporating ingredient applies to
	 */
	private record YieldEvaporation(Set<EvaporatedDataItem> evaporatedDataItems, double evaporatingQty, double yieldFactor,
			Function<NodeRef, IngListDataItem> evaporationTarget) {

		static YieldEvaporation ofYield(Set<EvaporatedDataItem> evaporatedDataItems, Double currYield,
				Function<NodeRef, IngListDataItem> evaporationTarget) {
			boolean losesWater = (currYield != null) && (currYield > 0d) && (currYield < 100d);
			return new YieldEvaporation(evaporatedDataItems, losesWater ? 100d - currYield : 0d, losesWater ? currYield / 100d : NO_CONCENTRATION,
					evaporationTarget);
		}

		boolean evaporates() {
			return (evaporatingQty > MIN_EVAPORATING_QTY) && !evaporatedDataItems.isEmpty();
		}
	}

	/**
	 * Applies the evaporation of a yield on a "with yield" column, then takes the water lost by evaporating
	 * sub-ingredients off their ancestors (see #34702).
	 *
	 * @param formulatedProduct the formulated product
	 * @param evaporation the evaporation to apply
	 * @param getQtyPercWithYield the accessor of the column
	 * @param setQtyPercWithYield the mutator of the column
	 * @param yieldBalancer tells which ingredients evaporate and keeps their ancestors consistent
	 */
	private void applyEvaporation(ProductData formulatedProduct, YieldEvaporation evaporation, Function<IngListDataItem, Double> getQtyPercWithYield,
			BiConsumer<IngListDataItem, Double> setQtyPercWithYield, CompositeIngredientYieldBalancer yieldBalancer) {
		if (!evaporation.evaporates()) {
			return;
		}

		double yieldFactor = evaporation.yieldFactor();
		Map<IngListDataItem, Double> valuesBeforeEvaporation = captureEvaporatingSubIngredients(formulatedProduct, evaporation, getQtyPercWithYield);

		EvaporatingFormulationHelper.applyEvaporation(evaporation.evaporatingQty(), evaporation.evaporatedDataItems(), getQtyPercWithYield,
				setQtyPercWithYield, evaporation.evaporationTarget(), IngListDataItem::getName, null);

		for (EvaporatedDataItem evaporatedDataItem : evaporation.evaporatedDataItems()) {
			IngListDataItem ingListDataItem = evaporation.evaporationTarget().apply(evaporatedDataItem.getProductNodeRef());
			if ((ingListDataItem != null) && (getQtyPercWithYield.apply(ingListDataItem) != null)) {
				setQtyPercWithYield.accept(ingListDataItem, getQtyPercWithYield.apply(ingListDataItem) / yieldFactor);
			}
		}

		yieldBalancer.deductEvaporationFromAncestors(valuesBeforeEvaporation, yieldFactor, getQtyPercWithYield, setQtyPercWithYield);
	}

	/**
	 * Captures the percentages of the evaporating sub-ingredients before the evaporation is applied.
	 *
	 * @param formulatedProduct the formulated product
	 * @param evaporation the evaporation about to be applied
	 * @param getter the accessor of the evaporated column
	 * @return the evaporating sub-ingredients with their percentage, by identity
	 */
	private Map<IngListDataItem, Double> captureEvaporatingSubIngredients(ProductData formulatedProduct, YieldEvaporation evaporation,
			Function<IngListDataItem, Double> getter) {
		Map<IngListDataItem, Double> values = new IdentityHashMap<>();
		for (EvaporatedDataItem evaporatedDataItem : evaporation.evaporatedDataItems()) {
			IngListDataItem item = evaporation.evaporationTarget().apply(evaporatedDataItem.getProductNodeRef());
			if ((item != null) && (item.getParent() != null) && (getter.apply(item) != null)) {
				values.put(item, getter.apply(item));
			}
		}
		if (logger.isDebugEnabled() && !values.isEmpty()) {
			logger.debug("Evaporating sub-ingredients of " + formulatedProduct.getName() + ": " + values.size());
		}
		return values;
	}

	/**
	 * Finds the ingredient list item an evaporating ingredient applies to, preferring the item whose rate is
	 * applied when the same ingredient is listed several times.
	 *
	 * @param formulatedProduct the formulated product
	 * @param yieldBalancer tells which ingredients evaporate
	 * @param ingNodeRef the evaporating ingredient
	 * @return the matching item, null when the ingredient is not listed
	 */
	private IngListDataItem findEvaporationTarget(ProductData formulatedProduct, CompositeIngredientYieldBalancer yieldBalancer, NodeRef ingNodeRef) {
		IngListDataItem firstMatch = null;
		for (IngListDataItem item : formulatedProduct.getIngList()) {
			if ((item != null) && ingNodeRef.equals(item.getIng())) {
				if (yieldBalancer.isEvaporating(item)) {
					return item;
				}
				if (firstMatch == null) {
					firstMatch = item;
				}
			}
		}
		return firstMatch;
	}

	/**
	 * <p>addReqCtrl.</p>
	 *
	 * @param reqCtrlMap a {@link java.util.Map} object
	 * @param reqNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param requirementType a {@link fr.becpg.repo.regulatory.RequirementType} object
	 * @param message a {@link org.alfresco.service.cmr.repository.MLText} object
	 * @param sourceNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param requirementDataType a {@link fr.becpg.repo.regulatory.RequirementDataType} object
	 */
	private void addReqCtrl(Map<NodeRef, RequirementListDataItem> reqCtrlMap, NodeRef reqNodeRef, RequirementType requirementType, MLText message,
			NodeRef sourceNodeRef, RequirementDataType requirementDataType) {

		RequirementListDataItem reqCtrl = reqCtrlMap.get(reqNodeRef);
		if (reqCtrl == null) {
			reqCtrl = RequirementListDataItem.build().ofType(requirementType).withMessage(message).ofDataType(requirementDataType);

			reqCtrlMap.put(reqNodeRef, reqCtrl);
		} else {
			reqCtrl.setReqDataType(requirementDataType);
		}

		reqCtrl.addSource(sourceNodeRef);

	}

	/**
	 * Add the ingredients of the part in the ingredient list.
	 *
	 * @param formulatedProduct product being formulated
	 * @param compoListDataItem the component list item in the formulation
	 * @param componentProductData the component product whose ingredients are added
	 * @param retainNodes list of ingredient items to retain
	 * @param totalQtyIngMap map accumulating total quantities per ingredient key
	 * @param reqCtrlMap map of requirement controls by node
	 * @param visited set tracking already visited nodeRefs to avoid cycles
	 * @param totalQtyOmittedIngMap a {@link java.util.Map} object
	 * @param yieldLossBalance shares the yield loss of the composition lines between the water ingredients
	 */
	private void visitILOfPart(ProductData formulatedProduct, CompoListDataItem compoListDataItem, ProductData componentProductData,
			List<IngListDataItem> retainNodes, Map<String, IngListDataItem> totalQtyIngMap, Map<String, IngListDataItem> totalQtyOmittedIngMap,
			Set<String> hasExplicitMaxi, Map<NodeRef, RequirementListDataItem> reqCtrlMap, Set<NodeRef> visited,
			ComponentYieldLossBalance yieldLossBalance) {

		if (!visited.contains(componentProductData.getNodeRef())) {

			visited.add(componentProductData.getNodeRef());

			// datalist ingList is null or empty
			if ((componentProductData.getIngList() == null) || componentProductData.getIngList().isEmpty()) {

				if ((compoListDataItem.getDeclType() == null) || (!compoListDataItem.getDeclType().equals(DeclarationType.DoNotDetails)
						&& !compoListDataItem.getDeclType().equals(DeclarationType.Omit))) {

					if (logger.isDebugEnabled()) {
						logger.debug("CompoItem: " + compoListDataItem.getProduct() + " - doesn't have ing ");
					}

					// req not respected
					addReqCtrl(reqCtrlMap, new NodeRef(RepoConsts.SPACES_STORE, "missing-inglist"), RequirementType.Tolerated,
							MLTextHelper.getI18NMessage(MESSAGE_MISSING_INGLIST), componentProductData.getNodeRef(), RequirementDataType.Ingredient);

				}

				return;

			} else if ((compoListDataItem.getDeclType() == null) || (!DeclarationType.DoNotDetails.equals(compoListDataItem.getDeclType())
					&& !DeclarationType.Omit.equals(compoListDataItem.getDeclType())) && !shouldOmit(componentProductData)) {

				double total = 0d;
				for (IngListDataItem ingListDataItem : componentProductData.getIngList()) {
					if ((ingListDataItem.getQtyPerc() != null) && !DeclarationType.Omit.equals(ingListDataItem.getDeclType())
							&& ((ingListDataItem.getDepthLevel() == null) || (ingListDataItem.getDepthLevel() == 1))) {
						total += ingListDataItem.getQtyPerc();
					}

				}

				// Due to double precision
				if (Math.abs(total - 100d) > 0.00001) {
					addReqCtrl(reqCtrlMap, new NodeRef(RepoConsts.SPACES_STORE, "incorrect-inglist-total"), RequirementType.Tolerated,
							MLTextHelper.getI18NMessage(MESSAGE_INCORRECT_INGLIST_TOTAL), componentProductData.getNodeRef(),
							RequirementDataType.Ingredient);
				}

			}
		}

		// calculate ingList of formulated product
		List<IngListDataItem> componentIngList = componentProductData.getIngList();
		if ((componentIngList != null) && !componentProductData.hasCompoListEl()) {
			componentIngList = IngListHelper.scaleRelativeDepthChildren(componentIngList);
		}
		Composite<IngListDataItem> compositeIngList = CompositeHelper
				.getHierarchicalCompoList(IngListHelper.extractParentList(componentIngList, associationService, alfrescoRepository));
		ComponentYieldLossBalance.WaterShare waterShare = yieldLossBalance.ignoreLine();
		if (!compositeIngList.getChildren().isEmpty()) {
			List<Double> waterPercentages = new ArrayList<>();
			collectWaterPercentages(compositeIngList, componentProductData, waterPercentages);
			waterShare = yieldLossBalance.registerLine(FormulationHelper.getQtyInKg(compoListDataItem),
					FormulationHelper.getYield(compoListDataItem), waterPercentages);
		}

		calculateILOfPart(formulatedProduct, componentProductData, compoListDataItem, compositeIngList, formulatedProduct.getIngList(), retainNodes,
				totalQtyIngMap, totalQtyOmittedIngMap, hasExplicitMaxi, null, formulatedProduct.isGeneric(), waterShare);
	}

	/**
	 * Collects the "with yield" percentage of every water ingredient of a component, sub-ingredients included.
	 *
	 * @param compositeIngList the ingredients of the component
	 * @param componentProductData the component
	 * @param waterPercentages the percentages found, completed here
	 */
	private void collectWaterPercentages(Composite<IngListDataItem> compositeIngList, ProductData componentProductData,
			List<Double> waterPercentages) {
		for (Composite<IngListDataItem> component : compositeIngList.getChildren()) {
			Double qtyIngWithYield = getQtyPercWithYield(component.getData(), componentProductData);
			if ((qtyIngWithYield != null) && isWater(component.getData())) {
				waterPercentages.add(qtyIngWithYield);
			}
			if (!component.isLeaf()) {
				collectWaterPercentages(component, componentProductData, waterPercentages);
			}
		}
	}

	/**
	 * Gives the percentage of an ingredient of a component once the yield of this component is applied.
	 *
	 * @param ingListDataItem the ingredient of the component
	 * @param componentProductData the component
	 * @return the "with yield" percentage, the plain percentage when there is none or for a generic component
	 */
	private Double getQtyPercWithYield(IngListDataItem ingListDataItem, ProductData componentProductData) {
		Double qtyIngWithYield = ingListDataItem.getQtyPercWithYield();
		if ((qtyIngWithYield == null) || componentProductData.isGeneric()) {
			return ingListDataItem.getQtyPerc();
		}
		return qtyIngWithYield;
	}

	/**
	 * Tells whether an ingredient is water: it carries the water aspect or evaporates entirely.
	 *
	 * @param ingListDataItem the ingredient
	 * @return true when the yield loss of a composition line is taken from this ingredient
	 */
	private boolean isWater(IngListDataItem ingListDataItem) {
		NodeRef ingNodeRef = ingListDataItem.getIng();
		if (nodeService.hasAspect(ingNodeRef, PLMModel.ASPECT_WATER)) {
			return true;
		}
		Double evaporatedRate = (Double) nodeService.getProperty(ingNodeRef, PLMModel.PROP_EVAPORATED_RATE);
		return (evaporatedRate != null) && (evaporatedRate == 100d);
	}

	/**
	 * Add the ingredients of the part in the ingredient list.
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param componentProductData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param compoListDataItem a {@link fr.becpg.repo.product.data.productList.CompoListDataItem} object
	 * @param compositeIngList a {@link fr.becpg.repo.data.hierarchicalList.Composite} object
	 * @param ingList a {@link java.util.List} object
	 * @param retainNodes a {@link java.util.List} object
	 * @param totalQtyIngMap a {@link java.util.Map} object
	 * @param parentIngListDataItem a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @param isGeneric a boolean
	 * @param totalQtyOmittedIngMap a {@link java.util.Map} object
	 * @param waterShare the share of the line yield loss each water ingredient of the component takes
	 */
	private void calculateILOfPart(ProductData formulatedProduct, ProductData componentProductData, CompoListDataItem compoListDataItem,
			Composite<IngListDataItem> compositeIngList, List<IngListDataItem> ingList, List<IngListDataItem> retainNodes,
			Map<String, IngListDataItem> totalQtyIngMap, Map<String, IngListDataItem> totalQtyOmittedIngMap, Set<String> hasExplicitMaxi,
			IngListDataItem parentIngListDataItem, boolean isGeneric, ComponentYieldLossBalance.WaterShare waterShare) {

		// OMIT is not taken in account
		if (compoListDataItem.getDeclType() == DeclarationType.Omit || shouldOmit(componentProductData)) {
			return;
		}

		for (Composite<IngListDataItem> component : compositeIngList.getChildren()) {

			IngListDataItem ingListDataItem = component.getData();
			List<NodeRef> effectiveIngTypes = RegulatoryHelper.resolveEffectiveIngTypes(compoListDataItem, ingListDataItem);

			IngListDataItem newIngListDataItem = findOrCreateIngListDataItem(ingList, ingListDataItem, parentIngListDataItem, effectiveIngTypes);

			boolean isOmit = DeclarationType.Omit.equals(ingListDataItem.getDeclType());

			if (!retainNodes.contains(newIngListDataItem)) {
				retainNodes.add(newIngListDataItem);
				if (isOmit) {
					newIngListDataItem.setDeclType(DeclarationType.Omit);
				}
				newIngListDataItem.getClaims().addAll(ingListDataItem.getClaims());
			} else {
				newIngListDataItem.getClaims().retainAll(ingListDataItem.getClaims());
			}

			if (!isOmit) {
				if (DeclarationType.Omit.equals(newIngListDataItem.getDeclType())) {
					newIngListDataItem.setDeclType(DeclarationType.Detail);
					IngListDataItem omittedIng = totalQtyOmittedIngMap.remove(newIngListDataItem.getName());
					if (omittedIng != null) {
						IngListDataItem target = totalQtyIngMap.computeIfAbsent(newIngListDataItem.getName(), k -> new IngListDataItem());
						mergeIngListDataItem(target, omittedIng);
					}
				} else {
					newIngListDataItem.setDeclType(ingListDataItem.getDeclType());
				}
			}

			IngListDataItem totalIng = DeclarationType.Omit.equals(newIngListDataItem.getDeclType())
					? totalQtyOmittedIngMap.computeIfAbsent(newIngListDataItem.getName(), k -> new IngListDataItem())
					: totalQtyIngMap.computeIfAbsent(newIngListDataItem.getName(), k -> new IngListDataItem());

			Double totalQtyIngWithYield = totalIng.getQtyPercWithYield();

			Double volumeQty = totalIng.getVolumeQtyPerc();

			// Calculate qty
			Double qty = FormulationHelper.getQtyInKg(compoListDataItem);
			Double qtyIngWithYield = getQtyPercWithYield(ingListDataItem, componentProductData);

			if (qty != null) {

				Double yieldFactor = FormulationHelper.getYield(compoListDataItem) / 100d;

				updateQty(qty, ingListDataItem.getQtyPerc(), totalIng::getQtyPerc, totalIng::setQtyPerc, yieldFactor);
				updateQty(qty, ingListDataItem.getQtyPerc1(), totalIng::getQtyPerc1, totalIng::setQtyPerc1, yieldFactor);
				updateQty(qty, ingListDataItem.getQtyPerc2(), totalIng::getQtyPerc2, totalIng::setQtyPerc2, yieldFactor);
				updateQty(qty, ingListDataItem.getQtyPerc5(), totalIng::getQtyPerc5, totalIng::setQtyPerc5, yieldFactor);
				updateMinMaxQty(qty, ingListDataItem.getQtyPerc3(), totalIng::getQtyPerc3, totalIng::setQtyPerc3, isGeneric, true);
				updateMinMaxQty(qty, ingListDataItem.getQtyPerc4(), totalIng::getQtyPerc4, totalIng::setQtyPerc4, isGeneric, true);

				if ((qtyIngWithYield != null)) {

					double valueToAdd = qty * qtyIngWithYield;

					if (totalQtyIngWithYield == null) {
						totalQtyIngWithYield = 0d;
					}

					if (isWater(ingListDataItem)) {
						valueToAdd = qty * (qtyIngWithYield - waterShare.lossOf(qtyIngWithYield));
					}

					totalQtyIngWithYield += valueToAdd;
					totalIng.setQtyPercWithYield(totalQtyIngWithYield);

				}
				updateMinMaxQty(qty, ingListDataItem.getMini(), totalIng::getMini, totalIng::setMini, isGeneric, false);
				if (ingListDataItem.getMaxi() != null) {
					hasExplicitMaxi.add(newIngListDataItem.getName());
				}
				Double effectiveMaxi = ingListDataItem.getMaxi() != null ? ingListDataItem.getMaxi() : ingListDataItem.getQtyPerc();
				updateMinMaxQty(qty, effectiveMaxi, totalIng::getMaxi, totalIng::setMaxi, isGeneric, true);

				if ((ingListDataItem.getVolumeQtyPerc() != null) && (compoListDataItem.getVolume() != null)) {

					if (volumeQty == null) {
						volumeQty = 0d;
					}
					totalIng.setVolumeQtyPerc(volumeQty + ((ingListDataItem.getVolumeQtyPerc() * compoListDataItem.getVolume()) / 100));
				}

			}

			// Calculate geo origins
			for (NodeRef geoOrigin : ingListDataItem.getGeoOrigin()) {
				if (!newIngListDataItem.getGeoOrigin().contains(geoOrigin)) {
					newIngListDataItem.getGeoOrigin().add(geoOrigin);
				}
			}

			// Calculate geo transfo
			for (NodeRef geoTransfo : ingListDataItem.getGeoTransfo()) {
				if (!newIngListDataItem.getGeoTransfo().contains(geoTransfo)) {
					newIngListDataItem.getGeoTransfo().add(geoTransfo);
				}
			}

			// Calculate bio origins
			for (NodeRef bioOrigin : ingListDataItem.getBioOrigin()) {
				if (!newIngListDataItem.getBioOrigin().contains(bioOrigin)) {
					newIngListDataItem.getBioOrigin().add(bioOrigin);
				}
			}

			// Processing Aid
			if ((ingListDataItem.getIsProcessingAid() == null) || !Boolean.TRUE.equals(ingListDataItem.getIsProcessingAid())) {
				newIngListDataItem.setIsProcessingAid(false);
			}

			// Support
			if ((ingListDataItem.getIsSupport() == null) || !Boolean.TRUE.equals(ingListDataItem.getIsSupport())) {
				newIngListDataItem.setIsSupport(false);
			}

			// Impurity
			if (!Boolean.TRUE.equals(ingListDataItem.getIsImpurity())) {
				newIngListDataItem.setIsImpurity(false);
			}

			// Nano
			if (Boolean.TRUE.equals(ingListDataItem.getIsNano())) {
				newIngListDataItem.setIsNano(true);
			}

			// GMO
			if (Boolean.TRUE.equals(ingListDataItem.getIsGMO()) && !Boolean.TRUE.equals(newIngListDataItem.getIsGMO())) {
				newIngListDataItem.setIsGMO(true);
			}

			// Ionized
			if (Boolean.TRUE.equals(ingListDataItem.getIsIonized()) && !Boolean.TRUE.equals(newIngListDataItem.getIsIonized())) {
				newIngListDataItem.setIsIonized(true);
			}

			// For generic products, propagate the reconstitution defined on the variants, keeping the highest rate
			if (isGeneric) {
				propagateReconstitution(newIngListDataItem, ingListDataItem);
			}

			// recursive
			if (!component.isLeaf()) {
				calculateILOfPart(formulatedProduct, componentProductData, compoListDataItem, component, ingList, retainNodes, totalQtyIngMap,
						totalQtyOmittedIngMap, hasExplicitMaxi, newIngListDataItem, isGeneric, waterShare);
			}

		}
	}

	/**
	 * <p>updateQty.</p>
	 *
	 * @param qty a {@link java.lang.Double} object
	 * @param qtyIng a {@link java.lang.Double} object
	 * @param getTotalQty a {@link java.util.function.Supplier} object
	 * @param setTotalQty a {@link java.util.function.Consumer} object
	 * @param factor a {@link java.lang.Double} object
	 */
	private void updateQty(Double qty, Double qtyIng, Supplier<Double> getTotalQty, Consumer<Double> setTotalQty, Double factor) {
		if (qtyIng != null) {
			Double totalQty = getTotalQty.get();
			if (totalQty == null) {
				totalQty = 0d;
			}
			totalQty += qty * qtyIng * factor;
			setTotalQty.accept(totalQty);
		}
	}

	/**
	 * <p>updateMinMaxQty.</p>
	 *
	 * @param qty a {@link java.lang.Double} object
	 * @param qtyIng a {@link java.lang.Double} object
	 * @param getTotalQty a {@link java.util.function.Supplier} object
	 * @param setTotalQty a {@link java.util.function.Consumer} object
	 * @param isGeneric a boolean
	 * @param isMax a boolean
	 */
	private void updateMinMaxQty(Double qty, Double qtyIng, Supplier<Double> getTotalQty, Consumer<Double> setTotalQty, boolean isGeneric,
			boolean isMax) {
		if (qtyIng != null) {
			Double totalQty = getTotalQty.get();
			if (isGeneric) {
				if ((totalQty == null) || (isMax ? qtyIng > totalQty : qtyIng < totalQty)) {
					totalQty = qtyIng;
				}
			} else {
				if (totalQty == null) {
					totalQty = 0d;
				}
				totalQty += qty * qtyIng;
			}
			setTotalQty.accept(totalQty);
		}
	}

	/**
	 * <p>findIngListDataItem.</p>
	 *
	 * @param ingLists a {@link java.util.List} object
	 * @param ingList a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @return a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 */
	private IngListDataItem findIngListDataItem(List<IngListDataItem> ingLists, IngListDataItem ingList,
			IngListDataItem parentIngListDataItem, List<NodeRef> effectiveIngTypes) {

		if ((ingList != null) && (ingList.getIng() != null)) {
			for (IngListDataItem i : ingLists) {
				if (ingList.getIng().equals(i.getIng())
						&& effectiveIngTypes.equals(RegulatoryHelper.normalizeIngTypes(i.getIngTypes()))
						&& hasMatchingParentChain(parentIngListDataItem, i.getParent())) {
					return i;
				}
			}
		}
		return null;
	}

	private boolean hasMatchingParentChain(IngListDataItem expectedParent, IngListDataItem candidateParent) {
		IngListDataItem expected = expectedParent;
		IngListDataItem candidate = candidateParent;
		int depth = 0;
		while ((expected != null) || (candidate != null)) {
			if ((depth > 256) || (expected == null) || (candidate == null)) {
				return false;
			}
			if (!sameIngAndTypes(expected, candidate)) {
				return false;
			}
			expected = expected.getParent();
			candidate = candidate.getParent();
			depth++;
		}
		return true;
	}

	private boolean sameIngAndTypes(IngListDataItem first, IngListDataItem second) {
		boolean sameIng = (first.getIng() == null && second.getIng() == null)
				|| (first.getIng() != null && first.getIng().equals(second.getIng()));
		return sameIng && RegulatoryHelper.normalizeIngTypes(first.getIngTypes())
				.equals(RegulatoryHelper.normalizeIngTypes(second.getIngTypes()));
	}

	/**
	 * <p>findOrCreateIngListDataItem.</p>
	 *
	 * @param ingList a {@link java.util.List} object
	 * @param ingListDataItem a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @param parentIngListDataItem a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @param effectiveIngTypes normalized ingredient types for this line
	 * @return a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 */
	private IngListDataItem findOrCreateIngListDataItem(List<IngListDataItem> ingList, IngListDataItem ingListDataItem,
			IngListDataItem parentIngListDataItem, List<NodeRef> effectiveIngTypes) {
		IngListDataItem newIngListDataItem = findIngListDataItem(ingList, ingListDataItem, parentIngListDataItem, effectiveIngTypes);
		if (newIngListDataItem == null) {
			newIngListDataItem = new IngListDataItem();
			newIngListDataItem.setName(GUID.generate());
			newIngListDataItem.setIng(ingListDataItem.getIng());
			newIngListDataItem.setIngTypes(new ArrayList<>(effectiveIngTypes));
			newIngListDataItem.setParent(parentIngListDataItem);
			newIngListDataItem.setDepthLevel(parentIngListDataItem == null ? 1 : parentIngListDataItem.getDepthLevel() + 1);
			newIngListDataItem.setIsProcessingAid(true);
			newIngListDataItem.setIsSupport(true);
			newIngListDataItem.setIsImpurity(true);
			ingList.add(newIngListDataItem);
		}
		newIngListDataItem.setSort(ingListDataItem.getSort());
		return newIngListDataItem;
	}

	/**
	 * Sort ingList by qty perc in descending order group by parent
	 *
	 * @param ingList a {@link java.util.List} object
	 */
	private void sortIL(List<IngListDataItem> ingList) {
		if (!ingList.isEmpty()) {
			final IngListDataItem nullPlaceholder = new IngListDataItem();
			Map<IngListDataItem, List<IngListDataItem>> byParent = ingList.stream()
					.collect(Collectors.groupingBy(item -> item.getParent() == null ? nullPlaceholder : item.getParent()));

			List<IngListDataItem> sortedList = new ArrayList<>();
			MutableInt index = new MutableInt(1);

			sorted(byParent.getOrDefault(nullPlaceholder, Collections.emptyList())).forEach(root -> processItem(root, byParent, sortedList));

			sortedList.forEach(item -> item.setSort(index.getAndIncrement()));
			ingList.sort(Comparator.comparing(IngListDataItem::getSort, Comparator.nullsLast(Comparator.naturalOrder())));
		}
	}

	/**
	 * <p>processItem.</p>
	 *
	 * @param item a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @param byParent a {@link java.util.Map} object
	 * @param sortedList a {@link java.util.List} object
	 */
	private void processItem(IngListDataItem item, Map<IngListDataItem, List<IngListDataItem>> byParent, List<IngListDataItem> sortedList) {
		sortedList.add(item);
		sorted(byParent.getOrDefault(item, Collections.emptyList())).forEach(child -> processItem(child, byParent, sortedList));
	}

	/**
	 * <p>sorted.</p>
	 *
	 * @param items a {@link java.util.List} object
	 * @return a {@link java.util.List} object
	 */
	private List<IngListDataItem> sorted(List<IngListDataItem> items) {
		return items.stream().sorted(Comparator.comparing(IngListDataItem::getQtyPerc, Comparator.nullsLast(Comparator.reverseOrder()))
				.thenComparing(Comparator.comparing(this::getLegalName))).toList();
	}

	/**
	 * <p>getLegalName.</p>
	 *
	 * @param ingListDataItem a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @return a {@link java.lang.String} object
	 */
	private String getLegalName(IngListDataItem ingListDataItem) {

		if (ingListDataItem.getIng() != null) {
			IngItem ingItem = (IngItem) alfrescoRepository.findOne(ingListDataItem.getIng());
			return ingItem.getLegalName(Locale.getDefault());
		}
		return ingListDataItem.getName();
	}

	/**
	 * Propagates the reconstitution definition of a variant ingredient onto the aggregated generic
	 * ingredient. When several variants define a reconstitution for the same ingredient, the highest
	 * rate is retained along with its diluent, target and priority.
	 *
	 * @param target the aggregated generic ingredient
	 * @param source the variant ingredient
	 */
	private void propagateReconstitution(IngListDataItem target, IngListDataItem source) {
		Double sourceRate = source.getReconstitutionRate();
		if ((sourceRate == null) || (source.getAspects() == null) || !source.getAspects().contains(PLMModel.ASPECT_RECONSTITUTABLE)) {
			return;
		}

		Double targetRate = target.getReconstitutionRate();
		if ((targetRate == null) || (sourceRate > targetRate)) {
			target.setReconstitutionRate(sourceRate);
			target.setReconstitutionPriority(source.getReconstitutionPriority());
			target.setDiluentRef(source.getDiluentRef());
			target.setTargetReconstitutionRef(source.getTargetReconstitutionRef());
			if (!target.getAspects().contains(PLMModel.ASPECT_RECONSTITUTABLE)) {
				target.getAspects().add(PLMModel.ASPECT_RECONSTITUTABLE);
			}
		}
	}

	/**
	 * <p>mergeIngListDataItem.</p>
	 *
	 * @param target a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @param source a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 */
	private void mergeIngListDataItem(IngListDataItem target, IngListDataItem source) {
		target.setQtyPerc(sum(target.getQtyPerc(), source.getQtyPerc()));
		target.setQtyPerc1(sum(target.getQtyPerc1(), source.getQtyPerc1()));
		target.setQtyPerc2(sum(target.getQtyPerc2(), source.getQtyPerc2()));
		target.setQtyPerc3(sum(target.getQtyPerc3(), source.getQtyPerc3()));
		target.setQtyPerc4(sum(target.getQtyPerc4(), source.getQtyPerc4()));
		target.setQtyPerc5(sum(target.getQtyPerc5(), source.getQtyPerc5()));
		target.setMini(sum(target.getMini(), source.getMini()));
		target.setMaxi(sum(target.getMaxi(), source.getMaxi()));
		target.setQtyPercWithYield(sum(target.getQtyPercWithYield(), source.getQtyPercWithYield()));
		target.setVolumeQtyPerc(sum(target.getVolumeQtyPerc(), source.getVolumeQtyPerc()));
	}

	/**
	 * <p>sum.</p>
	 *
	 * @param d1 a {@link java.lang.Double} object
	 * @param d2 a {@link java.lang.Double} object
	 * @return a {@link java.lang.Double} object
	 */
	private Double sum(Double d1, Double d2) {
		if ((d1 == null) && (d2 == null)) {
			return null;
		}
		if (d1 == null) {
			return d2;
		}
		if (d2 == null) {
			return d1;
		}
		return d1 + d2;
	}

}
