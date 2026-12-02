/*
 *
 */
package fr.becpg.repo.product.formulation;

import java.util.HashMap;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.model.ReportModel;
import fr.becpg.repo.helper.MLTextHelper;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.ProductSpecificationData;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.labelclaim.LabelClaimItem;
import fr.becpg.repo.product.data.productList.LabelClaimListDataItem;
import fr.becpg.repo.product.data.productList.NutDataItem;
import fr.becpg.repo.product.data.productList.NutListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.repo.product.data.productList.ProcessListDataItem;
import fr.becpg.repo.product.formulation.nutrient.CholesterolFreeCondition;
import fr.becpg.repo.product.formulation.nutrient.NutrientCode;
import fr.becpg.repo.product.formulation.nutrient.NutrientToleranceCriteria;
import fr.becpg.repo.product.formulation.nutrient.RegulationFormulationHelper;
import fr.becpg.repo.product.formulation.nutrient.SupplementalIngredientMarking;
import fr.becpg.repo.regulatory.RequirementDataType;
import fr.becpg.repo.regulatory.RequirementListDataItem;
import fr.becpg.repo.repository.model.VariantAwareDataItem;
import fr.becpg.repo.variant.filters.VariantFilters;
import fr.becpg.repo.variant.model.VariantData;

/**
 * The Class NutsCalculatingVisitor.
 *
 * @author querephi
 * @version $Id: $Id
 */
public class NutsCalculatingFormulationHandler extends AbstractSimpleListFormulationHandler<NutListDataItem> {

	/**
	 * Code ({@code bcpg:lvCode}) of the standard "Formulation" item of the {@code NutFactsMethods} list, written in
	 * {@code bcpg:nutListMethod} of every formulated nutrient. It is a list code, never a translated label: the
	 * {@code bcpg:nutListMethods} constraint matches the code of each list item (its value in the system language
	 * for an item without code), whatever the language of the user.
	 */
	public static final String NUT_FORMULATED = "Formulation";

	/** Constant <code>MESSAGE_MAXIMAL_DAILY_VALUE="message.formulate.nut.maximalDailyValue"</code> */
	public static final String MESSAGE_MAXIMAL_DAILY_VALUE = "message.formulate.nut.maximalDailyValue";

	/** Key of the Canadian regulation, whose serving size the "free of cholesterol" conditions are assessed on. */
	private static final String CANADIAN_REGULATION = "CA";

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(NutsCalculatingFormulationHandler.class);

	/** {@inheritDoc} */
	@Override
	protected boolean propagateModeEnable(ProductData formulatedProduct) {
		return formulatedProduct.getAspects().contains(PLMModel.ASPECT_PROPAGATE_UP)
				|| Boolean.parseBoolean(systemConfigurationService.confValue("beCPG.formulation.nutList.propagateUpEnable"));
	}

	/** {@inheritDoc} */
	@Override
	protected Class<NutListDataItem> getInstanceClass() {
		return NutListDataItem.class;
	}

	/** {@inheritDoc} */
	@Override
	protected NutListDataItem newSimpleListDataItem(NodeRef charactNodeRef) {
		NutListDataItem newNutListDataItem = new NutListDataItem();
		newNutListDataItem.setNut(charactNodeRef);
		return newNutListDataItem;
	}

	/** {@inheritDoc} */
	@Override
	public boolean process(ProductData formulatedProduct) {

		boolean accept = accept(formulatedProduct);

		if (accept) {
			logger.debug("Nuts calculating visitor");

			if (formulatedProduct.getNutList() == null) {
				formulatedProduct.setNutList(new ArrayList<>());
			}

			formulateSimpleList(formulatedProduct, formulatedProduct.getNutList(), new DefaultSimpleListQtyProvider(formulatedProduct) {

				@Override
				public Double getQty(PackagingListDataItem packagingListDataItem, ProductData componentProduct) {
					return 0d;
				}

				@Override
				public Double getQty(ProcessListDataItem processListDataItem, VariantData variant) {
					return 0d;
				}

				@Override
				public Double getNetQty(VariantData variant) {
					return FormulationHelper.getNetQtyForNuts(formulatedProduct, variant);
				}

			}, formulatedProduct.hasCompoListEl(new VariantFilters<>()));

			if (formulatedProduct.getNutList() != null) {
				ProductData reconstituant = null;
				if ((formulatedProduct.getReconstituant() != null) && (formulatedProduct.getReconstituantQty() != null)) {
					reconstituant = (ProductData) alfrescoRepository.findOne(formulatedProduct.getReconstituant());
					if (formulatedProduct.getPreparationQuantity() != null) {
						if (formulatedProduct.isPrepared()) {
							Double servingSizeOfPreparation = null;
							if ((formulatedProduct.getServingSizeUnit() != null) && formulatedProduct.getServingSizeUnit().isVolume()) {
								servingSizeOfPreparation = formulatedProduct.getPreparationQuantity() + formulatedProduct.getReconstituantQty();
							} else {
								servingSizeOfPreparation = formulatedProduct.getPreparationQuantity()
										+ (FormulationHelper.getDensity(reconstituant) * formulatedProduct.getReconstituantQty());
							}
							formulatedProduct.setServingSize(servingSizeOfPreparation);
						} else {
							formulatedProduct.setServingSize(formulatedProduct.getPreparationQuantity());
						}
					}
				}

				Set<NodeRef> claimedNutRefs = extractClaimedNutRefs(formulatedProduct);

				calculateNutListDataItem(formulatedProduct, reconstituant, false, formulatedProduct.hasCompoListEl(new VariantFilters<>()),
						claimedNutRefs);
				computeFormulatedList(formulatedProduct, formulatedProduct.getNutList(), PLMModel.PROP_NUT_FORMULA,
						"message.formulate.nutList.error");
				calculateNutListDataItem(formulatedProduct, reconstituant, true, formulatedProduct.hasCompoListEl(new VariantFilters<>()),
						claimedNutRefs);
				roundCholesterolOfCholesterolFreeProduct(formulatedProduct, claimedNutRefs);
			}
		}

		return true;
	}

	/**
	 * <p>calculateNutListDataItem.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param reconstituant a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param onlyFormulaNutrient a boolean
	 * @param hasCompo a boolean
	 * @param claimedNutRefs the set of nutrient nodeRefs subject to an active claim on the product
	 */
	private void calculateNutListDataItem(ProductData formulatedProduct, ProductData reconstituant, boolean onlyFormulaNutrient, boolean hasCompo,
			Set<NodeRef> claimedNutRefs) {
		formulatedProduct.getNutList().forEach(n -> {
			if (n.getNut() != null) {
				NutDataItem nut = (NutDataItem) alfrescoRepository.findOne(n.getNut());

				if ((onlyFormulaNutrient && (nut.getNutFormula() != null) && !nut.getNutFormula().isEmpty())
						|| (!onlyFormulaNutrient && ((nut.getNutFormula() == null) || nut.getNutFormula().isEmpty()))) {
					n.setGroup(nut.getNutGroup());
					n.setUnit(calculateUnit(formulatedProduct.getUnit(), formulatedProduct.getServingSizeUnit(), nut.getNutUnit()));

					if (n.getLossPerc() != null) {
						if ((n.getValue() != null) && (n.getManualValue() == null)) {
							n.setValue((n.getValue() * (100 - n.getLossPerc())) / 100);
						}
						if ((n.getMini() != null) && (n.getManualMini() == null)) {
							n.setMini((n.getMini() * (100 - n.getLossPerc())) / 100);
						}
						if ((n.getMaxi() != null) && (n.getManualMaxi() == null)) {
							n.setMaxi((n.getMaxi() * (100 - n.getLossPerc())) / 100);
						}
						for (int i = 1; i <= VariantAwareDataItem.VARIANT_COLUMN_SIZE; i++) {
							if (n.getValue(VariantAwareDataItem.VARIANT_COLUMN_NAME + i) != null) {
								n.setValue(((n.getValue(VariantAwareDataItem.VARIANT_COLUMN_NAME + i) * (100 - n.getLossPerc())) / 100),
										VariantAwareDataItem.VARIANT_COLUMN_NAME + i);
							}
						}
					}

					Double preparedValue = null;

					if (reconstituant != null) {
						preparedValue = n.getValue();

						if ((preparedValue != null) && (formulatedProduct.getReconstituantQty() != null)) {
							// Find the corresponding NutListDataItem in the reconstituant's NutList
							NutListDataItem reconstituantNutListDataItem = reconstituant.getNutList().stream()
									.filter(s -> n.getCharactNodeRef().equals(s.getCharactNodeRef())).findFirst().orElse(null);

							Double reconstituantValue = reconstituantNutListDataItem != null ? reconstituantNutListDataItem.getValue() : null;
							if (reconstituantValue == null) {
								reconstituantValue = 0d;
							}
							// Calculate product and reconstituant quantities
							Double preparationQuantity = formulatedProduct.getPreparationQuantity() != null
									? formulatedProduct.getPreparationQuantity()
									: 100d;
							double reconstituantQty = FormulationHelper.getDensity(reconstituant) * formulatedProduct.getReconstituantQty();

							// Calculate total reconstituted quantity
							double totalReconstitutedQty = reconstituantQty + preparationQuantity;

							// Compute the prepared value
							preparedValue = ((preparedValue * preparationQuantity) / totalReconstitutedQty)
									+ ((reconstituantValue * reconstituantQty) / totalReconstitutedQty);

						}
					}

					if ((formulatedProduct.getSecondaryYield() != null) && (formulatedProduct.getSecondaryYield() != 0d)) {
						if (preparedValue == null) {
							preparedValue = n.getValue();
						}

						if (preparedValue != null) {
							preparedValue /= (formulatedProduct.getSecondaryYield() / 100d);
						}

					}
					n.setPreparedValue(preparedValue);
					MLText reductionValue = new MLText();

					if (n.getReferenceValue() != null) {

						for (Map.Entry<Locale, String> refValueEntry : n.getReferenceValue().entrySet()) {
							Double refValue = parseToDouble(refValueEntry.getValue());

							if (refValue != null) {
								Double baseValue = (formulatedProduct.isPrepared() && (preparedValue != null)) ? preparedValue : n.getValue();

								if (baseValue != null) {

									Double roundedBaseValue = RegulationFormulationHelper.round(baseValue, nut.getNutCode(), refValueEntry.getKey(),
											n.getUnit());

									Double reduction = calculateReduction(refValue, roundedBaseValue);
									reductionValue.put(refValueEntry.getKey(), reduction.toString());
								}
							}
						}
					}

					// Set the formulated reduction value
					n.setFormulatedReductionValue(reductionValue);

					Double servingSize = FormulationHelper.getServingSizeInLorKg(formulatedProduct);
					Double valueForServing = (formulatedProduct.isPrepared() && (n.getPreparedValue() != null)) ? n.getPreparedValue() : n.getValue();

					if ((servingSize != null) && (valueForServing != null)) {
						Double valuePerserving = (valueForServing * (servingSize * 1000d)) / 100;
						n.setValuePerServing(valuePerserving);
						Double gda = nut.getNutGDA();
						if ((gda != null) && (gda != 0d)) {
							n.setGdaPerc((100 * n.getValuePerServing()) / gda);
						}
						Double ul = nut.getNutUL();
						if ((ul != null) && (n.getValuePerServing() > ul)) {
							MLText message = MLTextHelper.getI18NMessage(MESSAGE_MAXIMAL_DAILY_VALUE, nut.getCharactName());

							formulatedProduct.getReqCtrlList().add(RequirementListDataItem.forbidden().withMessage(message).withCharact(n.getNut())
									.ofDataType(RequirementDataType.Specification));
						}

					} else {
						n.setValuePerServing(null);
						n.setGdaPerc(null);
					}

					if ((isCharactFormulated(n) && hasCompo) && (n.getManualValue() == null)) {
						n.setMethod(NUT_FORMULATED);
					}

					boolean isClaimed = (n.getNut() != null) && claimedNutRefs.contains(n.getNut());
					RegulationFormulationHelper.extractRoundedValue(formulatedProduct, nut.getNutCode(), n,
							NutrientToleranceCriteria.ofLine(isClaimed, isAddedNutrient(n)));

					if (transientFormulation) {
						n.setTransient(true);
					}
				}
			}
		});

	}

	/**
	 * Rounds again the cholesterol of a product meeting the Canadian "free of cholesterol" conditions,
	 * once every nutrient line is computed: the lines are rounded one by one, before the saturated
	 * fatty acids and the energy the conditions read are known. Only such a product may declare 0 mg.
	 *
	 * @param formulatedProduct the product
	 * @param claimedNutRefs the nutrients subject to an active claim on the product
	 */
	private void roundCholesterolOfCholesterolFreeProduct(ProductData formulatedProduct, Set<NodeRef> claimedNutRefs) {
		Map<String, NutListDataItem> linesByCode = nutListByCode(formulatedProduct);
		CholesterolFreeCondition condition = CholesterolFreeCondition.of(linesByCode,
				RegulationFormulationHelper.getServingSize(CANADIAN_REGULATION, formulatedProduct));
		if ((condition != null) && condition.isMet()) {
			NutListDataItem cholesterol = linesByCode.get(NutrientCode.Cholesterol);
			boolean isClaimed = claimedNutRefs.contains(cholesterol.getNut());
			RegulationFormulationHelper.extractRoundedValue(formulatedProduct, NutrientCode.Cholesterol, cholesterol,
					NutrientToleranceCriteria.ofLine(isClaimed, isAddedNutrient(cholesterol)).withCholesterolFree(true));
		}
	}

	/**
	 * Indexes the nutrient lines of a product by nutrient code.
	 *
	 * @param formulatedProduct the product
	 * @return the lines by nutrient code, lines without nutrient or code left out
	 */
	private Map<String, NutListDataItem> nutListByCode(ProductData formulatedProduct) {
		Map<String, NutListDataItem> linesByCode = new HashMap<>();
		for (NutListDataItem line : formulatedProduct.getNutList()) {
			if (line.getNut() != null) {
				String nutCode = ((NutDataItem) alfrescoRepository.findOne(line.getNut())).getNutCode();
				if (nutCode != null) {
					linesByCode.putIfAbsent(nutCode, line);
				}
			}
		}
		return linesByCode;
	}

	/**
	 * Tells whether the formulator marked the nutrient line as added to the product (fortification),
	 * which the Canadian regulation assesses without any tolerance. A line not saved yet carries no
	 * marking.
	 *
	 * @param nutListItem the nutrient line
	 * @return {@code true} when the line is marked as a supplemental ingredient
	 */
	private boolean isAddedNutrient(NutListDataItem nutListItem) {
		if ((nutListItem.getNodeRef() == null) || !nodeService.exists(nutListItem.getNodeRef())) {
			return false;
		}
		return SupplementalIngredientMarking.isMarked(nodeService.getProperty(nutListItem.getNodeRef(), ReportModel.PROP_REPORT_KINDS));
	}

	/**
	 * Collects the nutrients ({@code bcpg:nut} nodeRefs) that are subject to an active claim on the product.
	 * A claim is active when its list item is claimed ({@link LabelClaimListDataItem#getIsClaimed()}); the
	 * concerned nutrients are read from the claim's generic {@code bcpg:labelClaimLinkedCharacts} association.
	 * These nutrients get the claim-specific tolerances (EU Table 3) during rounding.
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @return the set of claimed nutrient nodeRefs, never {@code null}
	 */
	private Set<NodeRef> extractClaimedNutRefs(ProductData formulatedProduct) {
		Set<NodeRef> claimedNutRefs = new HashSet<>();
		if (formulatedProduct.getLabelClaimList() != null) {
			for (LabelClaimListDataItem labelClaimListItem : formulatedProduct.getLabelClaimList()) {
				if (Boolean.TRUE.equals(labelClaimListItem.getIsClaimed()) && (labelClaimListItem.getLabelClaim() != null)) {
					LabelClaimItem labelClaim = (LabelClaimItem) alfrescoRepository.findOne(labelClaimListItem.getLabelClaim());
					if ((labelClaim != null) && (labelClaim.getLinkedCharacts() != null)) {
						claimedNutRefs.addAll(labelClaim.getLinkedCharacts());
					}
				}
			}
		}
		return claimedNutRefs;
	}

	/** {@inheritDoc} */
	@Override
	protected boolean accept(ProductData formulatedProduct) {
		return !(formulatedProduct.getAspects().contains(BeCPGModel.ASPECT_ENTITY_TPL) || (formulatedProduct instanceof ProductSpecificationData)
				|| ((formulatedProduct.getNutList() == null) && !alfrescoRepository.hasDataList(formulatedProduct, PLMModel.TYPE_NUTLIST))
				|| isLogisticUnitWithoutList(formulatedProduct, PLMModel.TYPE_NUTLIST));
	}

	/**
	 * Calculate the nutListUnit
	 *
	 * @param productUnit a {@link fr.becpg.repo.product.data.constraints.ProductUnit} object.
	 * @param servingSizeUnit a {@link fr.becpg.repo.product.data.constraints.ProductUnit} object.
	 * @param nutUnit a {@link java.lang.String} object.
	 * @return a {@link java.lang.String} object.
	 */
	public static String calculateUnit(ProductUnit productUnit, ProductUnit servingSizeUnit, String nutUnit) {
		if ((nutUnit == null) || nutUnit.contains("/")) {
			return nutUnit;
		}
		nutUnit += calculateSuffixUnit(productUnit, servingSizeUnit);
		return nutUnit;
	}

	/**
	 * Calculate the suffix of nutListUnit
	 *
	 * @param productUnit a {@link fr.becpg.repo.product.data.constraints.ProductUnit} object.
	 * @param servingSizeUnit a {@link fr.becpg.repo.product.data.constraints.ProductUnit} object.
	 * @return a {@link java.lang.String} object.
	 */
	public static String calculateSuffixUnit(ProductUnit productUnit, ProductUnit servingSizeUnit) {
		if ((servingSizeUnit != null) && !servingSizeUnit.equals(ProductUnit.kg)) {
			if (servingSizeUnit.isVolume()) {
				return NutListDataItem.UNIT_PER100ML;
			} else {
				return NutListDataItem.UNIT_PER100G;
			}
		} else if ((productUnit != null) && productUnit.isVolume()) {
			return NutListDataItem.UNIT_PER100ML;
		} else {
			return NutListDataItem.UNIT_PER100G;
		}
	}

	/** {@inheritDoc} */
	@Override
	protected List<NutListDataItem> getDataListVisited(ProductData partProduct) {
		return partProduct.getNutList();
	}

	/** {@inheritDoc} */
	@Override
	protected Map<NodeRef, List<NodeRef>> getMandatoryCharacts(ProductData formulatedProduct, QName componentType) {
		Map<NodeRef, List<NodeRef>> mandatoryCharacts = new HashMap<>();
		if (PLMModel.TYPE_RAWMATERIAL.equals(componentType)) {
			for (Map.Entry<NodeRef, List<NodeRef>> kv : getMandatoryCharactsFromList(formulatedProduct.getNutList()).entrySet()) {
				if (kv.getKey() != null) {
					String formula = (String) nodeService.getProperty(kv.getKey(), PLMModel.PROP_NUT_FORMULA);
					if ((formula == null) || formula.isEmpty()) {
						mandatoryCharacts.put(kv.getKey(), kv.getValue());
					}
				}
			}
		}
		return mandatoryCharacts;
	}

	/** {@inheritDoc} */
	@Override
	protected RequirementDataType getRequirementDataType() {
		return RequirementDataType.Nutrient;
	}

	/**
	 * Parses a string to a Double, returning null if the input is not a valid number.
	 *
	 * @param value a {@link java.lang.String} object
	 * @return a {@link java.lang.Double} object
	 */
	private Double parseToDouble(String value) {
		try {
			return Double.parseDouble(value);
		} catch (NumberFormatException e) {
			// Log the error for debugging purposes, but allow the flow to continue
			logger.debug("Invalid number format for value: " + value);
			return null;
		}
	}

	/**
	 * Calculates the percentage reduction based on the reference value and the base value (either prepared or unprepared).
	 *
	 * @param refValue a {@link java.lang.Double} object
	 * @param baseValue a {@link java.lang.Double} object
	 * @return a {@link java.lang.Double} object
	 */
	private Double calculateReduction(Double refValue, Double baseValue) {

		return 100d-(baseValue/refValue*100d);
	}
}
