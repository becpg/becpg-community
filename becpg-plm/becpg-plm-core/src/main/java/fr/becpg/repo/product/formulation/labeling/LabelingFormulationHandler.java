/*
 *
 */
package fr.becpg.repo.product.formulation.labeling;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.DoubleConsumer;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

import javax.annotation.Nonnull;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.expression.Expression;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.extensions.surf.util.I18NUtil;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.GS1Model;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.data.hierarchicalList.Composite;
import fr.becpg.repo.data.hierarchicalList.CompositeHelper;
import fr.becpg.repo.formulation.FormulatedEntityHelper;
import fr.becpg.repo.formulation.FormulationBaseHandler;
import fr.becpg.repo.formulation.spel.SpelFormulaService;
import fr.becpg.repo.formulation.spel.SpelHelper;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.LargeTextHelper;
import fr.becpg.repo.helper.MLTextHelper;
import fr.becpg.repo.product.data.EffectiveFilters;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.ProductSpecificationData;
import fr.becpg.repo.product.data.allergen.AllergenItem;
import fr.becpg.repo.product.data.constraints.AllergenType;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.constraints.LabelingRuleType;
import fr.becpg.repo.product.data.constraints.PlaceOfActivityTypeCode;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.ing.CompositeLabeling;
import fr.becpg.repo.product.data.ing.IngItem;
import fr.becpg.repo.product.data.ing.IngTypeItem;
import fr.becpg.repo.product.data.ing.LabelingComponent;
import fr.becpg.repo.product.data.meat.MeatContentData;
import fr.becpg.repo.product.data.productList.AllergenListDataItem;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.IngLabelingListDataItem;
import fr.becpg.repo.product.data.productList.IngListDataItem;
import fr.becpg.repo.product.data.productList.LabelingRuleListDataItem;
import fr.becpg.repo.product.data.spel.LabelingFormulaFilterContext;
import fr.becpg.repo.product.formulation.EvaporatingFormulationHelper;
import fr.becpg.repo.product.formulation.nutrient.facts.NutritionFactsDataBuilder;
import fr.becpg.repo.product.formulation.FormulationHelper;
import fr.becpg.repo.product.helper.AllergenHelper;
import fr.becpg.repo.product.helper.IngListHelper;
import fr.becpg.repo.regulatory.RegulatoryHelper;
import fr.becpg.repo.regulatory.RequirementDataType;
import fr.becpg.repo.regulatory.RequirementListDataItem;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;
import fr.becpg.repo.score.marking.FrontOfPackMarkingService;
import fr.becpg.repo.score.marking.ScoreMarkingRenderer;
import fr.becpg.repo.system.SystemConfigurationService;
import fr.becpg.repo.template.BeCPGTemplateRenderService;
import fr.becpg.repo.variant.filters.VariantFilters;

/**
 * <p>
 * LabelingFormulationHandler class.
 * </p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
public class LabelingFormulationHandler extends FormulationBaseHandler<ProductData> {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(LabelingFormulationHandler.class);

	/** Constant <code>NULL_ING_ERROR="message.formulate.labelRule.error.nullI"{trunked}</code> */
	private static final String NULL_ING_ERROR = "message.formulate.labelRule.error.nullIng";

	/** Constant <code>CONTENT_TOO_LONG="message.formulate.labelRule.contentToo"{trunked}</code> */
	private static final String CONTENT_TOO_LONG = "message.formulate.labelRule.contentTooLong";

	private NodeService nodeService;

	protected AlfrescoRepository<RepositoryEntity> alfrescoRepository;

	private NodeService mlNodeService;

	private AssociationService associationService;

	private SpelFormulaService formulaService;

	private SystemConfigurationService systemConfigurationService;

	private BeCPGTemplateRenderService templateRenderService;

	private ScoreMarkingRenderer scoreMarkingRenderer;

	private FrontOfPackMarkingService frontOfPackMarkingService;

	/**
	 * <p>Setter for the field <code>scoreMarkingRenderer</code>.</p>
	 *
	 * @param scoreMarkingRenderer a {@link fr.becpg.repo.score.marking.ScoreMarkingRenderer} object
	 */
	public void setScoreMarkingRenderer(ScoreMarkingRenderer scoreMarkingRenderer) {
		this.scoreMarkingRenderer = scoreMarkingRenderer;
	}

	/**
	 * <p>Setter for the field <code>frontOfPackMarkingService</code>.</p>
	 *
	 * @param frontOfPackMarkingService a {@link fr.becpg.repo.score.marking.FrontOfPackMarkingService} object
	 */
	public void setFrontOfPackMarkingService(FrontOfPackMarkingService frontOfPackMarkingService) {
		this.frontOfPackMarkingService = frontOfPackMarkingService;
	}

	/**
	 * <p>Setter for the field <code>templateRenderService</code>.</p>
	 *
	 * @param templateRenderService a {@link fr.becpg.repo.template.BeCPGTemplateRenderService} object
	 */
	public void setTemplateRenderService(BeCPGTemplateRenderService templateRenderService) {
		this.templateRenderService = templateRenderService;
	}

	/**
	 * <p>Setter for the field <code>systemConfigurationService</code>.</p>
	 *
	 * @param systemConfigurationService a {@link fr.becpg.repo.system.SystemConfigurationService} object
	 */
	public void setSystemConfigurationService(SystemConfigurationService systemConfigurationService) {
		this.systemConfigurationService = systemConfigurationService;
	}

	/**
	 * <p>ingsCalculatingWithYield.</p>
	 *
	 * @return a boolean
	 */
	private boolean ingsCalculatingWithYield() {
		return Boolean.parseBoolean(systemConfigurationService.confValue("beCPG.formulation.ingsCalculatingWithYield"));
	}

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

	/**
	 * <p>
	 * Setter for the field <code>mlNodeService</code>.
	 * </p>
	 *
	 * @param mlNodeService
	 *            a {@link org.alfresco.service.cmr.repository.NodeService}
	 *            object.
	 */
	public void setMlNodeService(NodeService mlNodeService) {
		this.mlNodeService = mlNodeService;
	}

	/**
	 * <p>
	 * Setter for the field <code>associationService</code>.
	 * </p>
	 *
	 * @param associationService
	 *            a {@link fr.becpg.repo.helper.AssociationService} object.
	 */
	public void setAssociationService(AssociationService associationService) {
		this.associationService = associationService;
	}

	/**
	 * <p>
	 * Setter for the field <code>formulaService</code>.
	 *
	 * @param formulaService
	 *            a {@link fr.becpg.repo.formulation.spel.SpelFormulaService}
	 *            object.
	 */
	public void setFormulaService(SpelFormulaService formulaService) {
		this.formulaService = formulaService;
	}

	/** {@inheritDoc} */
	@Override
	public boolean process(ProductData formulatedProduct) {

		if (!FormulatedEntityHelper.isLastFormulation(formulatedProduct)) {
			logger.debug("Skip labeling in reformulateCount " + formulatedProduct.getCurrentReformulateCount());
			return true;
		}

		// no compo => no formulation
		if (formulatedProduct.getAspects().contains(BeCPGModel.ASPECT_ENTITY_TPL) || ((formulatedProduct.getLabelingListView() == null)
				&& !alfrescoRepository.hasDataList(formulatedProduct, PLMModel.TYPE_INGLABELINGLIST))) {
			logger.debug("no labelingListView => no formulation - " + formulatedProduct.getName());
			return true;
		}

		if (formulatedProduct.getLabelingListView().getIngLabelingList() == null) {
			formulatedProduct.getLabelingListView().setIngLabelingList(new ArrayList<>());
		}

		copyTemplateLabelingRuleList(formulatedProduct);

		Map<String, List<LabelingRuleListDataItem>> labelingRuleListsByGroup = getLabelingRules(formulatedProduct);

		remapRulesFromOtherEntities(formulatedProduct, labelingRuleListsByGroup);
		
		List<IngLabelingListDataItem> retainNodes = new ArrayList<>();

		boolean shouldSkip = true;

		// Keep Manual ingList
		if (formulatedProduct.getLabelingListView().getIngLabelingList() != null) {
			for (IngLabelingListDataItem tmp : formulatedProduct.getLabelingListView().getIngLabelingList()) {
				boolean isEmpty = true;

				if ((tmp.getManualValue() != null) && !tmp.getManualValue().isEmpty()) {
					for (String trad : tmp.getManualValue().values()) {
						if ((trad != null) && !trad.isEmpty()) {
							isEmpty = false;
						}
					}

					if (!isEmpty) {
						tmp.setValue(null);
						retainNodes.add(tmp);
					}
				}

				if (isEmpty) {
					tmp.setManualValue(null);
				}
			}
		}

		int sortOrder = 0;

		for (Map.Entry<String, List<LabelingRuleListDataItem>> labelingRuleListsGroup : labelingRuleListsByGroup.entrySet()) {

			logger.debug("Calculate Ingredient Labeling for group : " + labelingRuleListsGroup.getKey() + " - " + formulatedProduct.getName());

			LabelingFormulaContext labelingFormulaContext = new LabelingFormulaContext(mlNodeService, associationService, alfrescoRepository,
					formulaService, templateRenderService, new NutritionFactsDataBuilder(mlNodeService, alfrescoRepository));

			labelingFormulaContext.setIngsLabelingWithYield(ingsCalculatingWithYield());
			labelingFormulaContext.setScoreMarkingServices(scoreMarkingRenderer, frontOfPackMarkingService);

			StandardEvaluationContext dataContext = formulaService.createCustomSpelContext(formulatedProduct, labelingFormulaContext);

			List<LabelingRuleListDataItem> labelingRuleLists = labelingRuleListsGroup.getValue();

			// Apply Prefs first
			Comparator<LabelingRuleListDataItem> customComparator = (item1, item2) -> {
				LabelingRuleType type1 = item1.getLabelingRuleType();
				LabelingRuleType type2 = item2.getLabelingRuleType();

				// Compare based on the desired order
				if (LabelingRuleType.Prefs.equals(type1) && !LabelingRuleType.Prefs.equals(type2)) {
					return -1; // item1 comes before item2
				} else if (!LabelingRuleType.Prefs.equals(type1) && LabelingRuleType.Prefs.equals(type2)) {
					return 1; // item2 comes before item1
				} else {
					return 0; // They have the same type or neither is Prefs
				}
			};

			// Sort the list using the custom comparator
			Collections.sort(labelingRuleLists, customComparator);

			// Apply before formula
			int groupSortOrder = 0;
			for (LabelingRuleListDataItem labelingRuleListDataItem : labelingRuleLists) {
				if (Boolean.TRUE.equals(labelingRuleListDataItem.getIsActive())) {
					LabelingRuleType type = labelingRuleListDataItem.getLabelingRuleType();
					if (LabelingRuleType.Prefs.equals(type)) {
						try {
							Expression exp = formulaService.parseExpression(SpelHelper.formatFormula(labelingRuleListDataItem.getFormula()));
							exp.getValue(dataContext, String.class);

						} catch (Exception e) {
							formulatedProduct.getReqCtrlList()
									.add(RequirementListDataItem.tolerated()
											.withMessage(MLTextHelper.getI18NMessage("message.formulate.labelRule.error",
													labelingRuleListDataItem.getName(), e.getLocalizedMessage()))
											.ofDataType(RequirementDataType.Labelling)

									);
							if (logger.isDebugEnabled()) {
								logger.warn("Error label rule formula : [" + labelingRuleListDataItem.getName() + "] - "
										+ SpelHelper.formatFormula(labelingRuleListDataItem.getFormula()), e);
							}
						}
					} else if (!LabelingRuleType.Render.equals(type)) {
						labelingFormulaContext.addRule(labelingRuleListDataItem.getNodeRef(), labelingRuleListDataItem.getName(),
								labelingRuleListDataItem.getComponents(), labelingRuleListDataItem.getReplacements(),
								labelingRuleListDataItem.getLabel(), labelingRuleListDataItem.getFormula(), type,
								labelingRuleListDataItem.getLocales(), groupSortOrder++);

					} else {
						shouldSkip = false;
					}

				}
			}

			if (shouldSkip) {
				logger.debug("No render rule for " + formulatedProduct.getName() + " skipping ");
				continue;
			}

			List<CompoListDataItem> compoList = new ArrayList<>();

			if ((formulatedProduct.isGeneric()) || Boolean.TRUE.equals(formulatedProduct.getIsIngListManual())
					|| !formulatedProduct.hasCompoListEl(Arrays.asList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE), new VariantFilters<>()))) {
				compoList.add(CompoListDataItem.build().withQty(1d).withQtyUsed(1d).withUnit(ProductUnit.kg)
						.withDeclarationType(DeclarationType.Declare).withProduct(formulatedProduct.getNodeRef()));

			} else {
				compoList = formulatedProduct.getCompoList(Arrays.asList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE), new VariantFilters<>()));
			}

			// Compute composite
			Composite<CompoListDataItem> compositeDefaultVariant = CompositeHelper.getHierarchicalCompoList(compoList);

			CompositeLabeling compositeLabeling = new CompositeLabeling(CompositeLabeling.ROOT);

			Double nextYield = labelingFormulaContext.getYield();
			if (nextYield == null) {
				nextYield = formulatedProduct.getYield();

				if (labelingFormulaContext.isUseSecondaryYield()) {
					Double secondaryYield = formulatedProduct.getSecondaryYield();

					if ((nextYield != null) && (secondaryYield != null)) {
						nextYield *= secondaryYield / 100d;
					} else if ((nextYield == null) && (secondaryYield != null)) {
						nextYield = secondaryYield;
					}
				}
			}

			visitCompoList(compositeLabeling, compositeDefaultVariant, labelingFormulaContext, BigDecimal.valueOf(1d), nextYield, true);

			if (logger.isTraceEnabled()) {
				logger.trace(" Before aggrate \n " + compositeLabeling.toString());
			}

			applyAggregateRules(compositeLabeling, labelingFormulaContext, true, false);

			if (logger.isTraceEnabled()) {
				logger.trace(" Before aggregate legalName \n " + compositeLabeling.toString());
			}

			aggregateLegalName(compositeLabeling, labelingFormulaContext, true);

			mergeAtEndLabeling(compositeLabeling, labelingFormulaContext, new HashMap<>(), true);

			if (logger.isTraceEnabled()) {
				logger.trace(" Before reorder \n " + compositeLabeling.toString());
			}

			applyMeatContentRules(formulatedProduct, compositeLabeling, labelingFormulaContext);

			reorderCompositeLabeling(labelingFormulaContext, compositeLabeling, true);

			if (logger.isDebugEnabled()) {
				logger.debug("\n" + compositeLabeling.toString());
			}

			if (!compositeLabeling.getIngList().isEmpty() || !compositeLabeling.getIngListAtEnd().isEmpty()) {

				CompositeLabeling mergeCompositeLabeling = mergeCompositeLabeling(compositeLabeling, labelingFormulaContext);

				if (logger.isTraceEnabled()) {
					logger.trace(" Create merged composite labeling\n " + mergeCompositeLabeling.toString());
				}

				// Store results
				labelingFormulaContext.setCompositeLabeling(compositeLabeling);

				labelingFormulaContext.setMergedLblCompositeContext(mergeCompositeLabeling);

				extractAllergens(labelingFormulaContext, formulatedProduct);

				for (LabelingRuleListDataItem labelingRuleListDataItem : labelingRuleLists) {
					if (LabelingRuleType.Render.equals(labelingRuleListDataItem.getLabelingRuleType())
							&& Boolean.TRUE.equals(labelingRuleListDataItem.getIsActive())) {

						String log = "";
						MLText label = new MLText();
						if ((labelingRuleListDataItem.getFormula() != null) && !labelingRuleListDataItem.getFormula().trim().isEmpty()) {
							Set<Locale> locales = (labelingRuleListDataItem.getLocales() != null) && !labelingRuleListDataItem.getLocales().isEmpty()
									? MLTextHelper.extractLocales(labelingRuleListDataItem.getLocales())
									: labelingFormulaContext.getLocales();

							if (locales.isEmpty()) {
								locales.add(Locale.of(Locale.getDefault().getLanguage()));
							}

							for (Locale locale : locales) {
								Locale currentLocal = I18NUtil.getLocale();
								Locale currentContentLocal = I18NUtil.getContentLocale();
								try {
									I18NUtil.setLocale(locale);
									I18NUtil.setContentLocale(null);

									labelingFormulaContext.setLocale(locale);

									String ret = "";

									String[] formulas = SpelHelper.formatMTFormulas(labelingRuleListDataItem.getFormula());
									for (String formula : formulas) {

										Matcher varFormulaMatcher = SpelHelper.formulaVarPattern.matcher(formula);
										if (varFormulaMatcher.matches()) {
											logger.debug(
													"Variable formula : " + varFormulaMatcher.group(2) + " (" + varFormulaMatcher.group(1) + ")");
											Expression exp = formulaService.parseExpression(varFormulaMatcher.group(2));
											dataContext.setVariable(varFormulaMatcher.group(1), exp.getValue(dataContext));
										} else {
											Expression exp = formulaService.parseExpression(formula);
											ret = exp.getValue(dataContext, String.class);
										}
									}

									if (logger.isDebugEnabled()) {
										logger.debug("Running renderFormula :" + labelingRuleListDataItem.getFormula() + " for locale :"
												+ locale.toString());
										logger.debug(" - render value :" + ret);
									}
									label.addValue(locale, ret);

								} catch (Exception e) {
									formulatedProduct.getReqCtrlList()
											.add(RequirementListDataItem.tolerated()
													.withMessage(MLTextHelper.getI18NMessage("message.formulate.labelRule.error",
															labelingRuleListDataItem.getName(), e.getLocalizedMessage()))
													.ofDataType(RequirementDataType.Labelling));

									if (logger.isDebugEnabled()) {
										logger.warn("Error in formula : (" + labelingRuleListDataItem.getNodeRef() + ")"
												+ SpelHelper.formatFormula(labelingRuleListDataItem.getFormula()), e);
									}
								} finally {
									I18NUtil.setLocale(currentLocal);
									I18NUtil.setContentLocale(currentContentLocal);
								}
							}

							// Create logs
							log = labelingFormulaContext
									.createJsonLog(labelingRuleListDataItem.getFormula().replace(" ", "").contains("render(false)"));
						}

						// Keep the label under the property size limit by dropping whole languages, never cutting a value
						label = dropOversizedLabelValues(label);

						retainNodes.addAll(getOrCreateILLDataItems(formulatedProduct, labelingRuleListDataItem.getNodeRef(), label, log,
								labelingFormulaContext, sortOrder));

						sortOrder = sortOrder + 50;
					}
				}

			}

			formulatedProduct.getReqCtrlList().addAll(labelingFormulaContext.getErrors());

		}

		formulatedProduct.getLabelingListView().getIngLabelingList().retainAll(retainNodes);

		return true;
	}

	/**
	 * <p>remapRulesFromOtherEntities.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param labelingRuleListsByGroup a {@link java.util.Map} object
	 */
	private void remapRulesFromOtherEntities(ProductData formulatedProduct, Map<String, List<LabelingRuleListDataItem>> labelingRuleListsByGroup) {
		List<LabelingRuleListDataItem> allRules = labelingRuleListsByGroup.values().stream().flatMap(k -> k.stream()).toList();
		
		for (IngLabelingListDataItem labelingListItem : formulatedProduct.getLabelingListView().getIngLabelingList()) {
			NodeRef grp = labelingListItem.getGrp();
			if (grp != null && allRules.stream().noneMatch(r -> r.getNodeRef() != null && r.getNodeRef().equals(grp))) {
				LabelingRuleListDataItem ruleToReplace = (LabelingRuleListDataItem) alfrescoRepository.findOne(grp);
				if (ruleToReplace != null) {
					LabelingRuleListDataItem ruleToChoose = allRules.stream()
							.filter(r -> r.getLabelingRuleType() != null && r.getLabelingRuleType().equals(ruleToReplace.getLabelingRuleType()))
							.filter(r -> r.getName() != null && r.getName().equals(ruleToReplace.getName())).findFirst().orElse(null);
					if (ruleToChoose != null) {
						labelingListItem.setGrp(ruleToChoose.getNodeRef());
					} else {
						labelingListItem.setGrp(null);
					}
				}
			}
		}
	}

	/**
	 * <p>extractAllergens.</p>
	 *
	 * @param labelingFormulaContext a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext} object
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 */
	private void extractAllergens(LabelingFormulaContext labelingFormulaContext, ProductData productData) {
		AllergenHelper.AllergenMaps maps = AllergenHelper.extract(productData, alfrescoRepository, nodeService);
		labelingFormulaContext.getAllergens().putAll(maps.getAllergens());
		labelingFormulaContext.getAllAllergens().putAll(maps.getAllAllergens());
		labelingFormulaContext.getInVolAllergens().putAll(maps.getInVolAllergens());
		labelingFormulaContext.getAllInVolAllergens().putAll(maps.getAllInVolAllergens());
		labelingFormulaContext.getInVolAllergensProcess().putAll(maps.getInVolAllergensProcess());
		labelingFormulaContext.getAllInVolAllergensProcess().putAll(maps.getAllInVolAllergensProcess());
		labelingFormulaContext.getInVolAllergensRawMaterial().putAll(maps.getInVolAllergensRawMaterial());
		labelingFormulaContext.getAllInVolAllergensRawMaterial().putAll(maps.getAllInVolAllergensRawMaterial());
	}

	/**
	 * <p>applyMeatContentRules.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param parent a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param labelingFormulaContext a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext} object
	 */
	private void applyMeatContentRules(ProductData formulatedProduct, CompositeLabeling parent, LabelingFormulaContext labelingFormulaContext) {

		if (!labelingFormulaContext.getMeatContentRules().isEmpty() && !formulatedProduct.getMeatContents().isEmpty()) {

			Set<CompositeLabeling> toAdd = new HashSet<>();

			for (MeatContentRule meatContentRule : labelingFormulaContext.getMeatContentRules()) {

				MeatContentData meatContentData = formulatedProduct.getMeatContents().get(meatContentRule.getMeatType());
				if ((meatContentData != null) && (meatContentData.getMeatContent() != null) && (meatContentData.getMeatContent() < 100)) {
					CompositeLabeling fatReplacement = null;

					if (meatContentRule.getFatReplacement() != null) {
						fatReplacement = parent.getIngList().get(meatContentRule.getFatReplacement());
						if (fatReplacement == null) {
							RepositoryEntity replacement = alfrescoRepository.findOne(meatContentRule.getFatReplacement());
							if (replacement instanceof IngItem ingItem) {
								fatReplacement = new IngItem(ingItem);
								fatReplacement.setQties(0d);

								if (logger.isTraceEnabled()) {
									logger.trace("Create new fat replacement :" + getName(fatReplacement));
								}
							} else {
								logger.warn("Invalid replacement :" + meatContentRule.getFatReplacement());
							}
						}
					}

					CompositeLabeling ctReplacement = null;

					if (meatContentRule.getCtReplacement() != null) {
						ctReplacement = parent.getIngList().get(meatContentRule.getCtReplacement());
						if (ctReplacement == null) {
							RepositoryEntity replacement = alfrescoRepository.findOne(meatContentRule.getCtReplacement());
							if (replacement instanceof IngItem ingItem) {
								ctReplacement = new IngItem(ingItem);
								ctReplacement.setQties(0d);

								if (logger.isTraceEnabled()) {
									logger.trace("Create new collagen replacement :" + getName(ctReplacement));
								}
							} else {
								logger.warn("Invalid replacement :" + meatContentRule.getCtReplacement());
							}
						}
					}

					for (CompositeLabeling component : parent.getIngList().values()) {
						if (component.getNodeRef().equals(meatContentRule.getComponent())) {

							if ((ctReplacement != null) && (fatReplacement != null)) {
								if (component.getQty() != null) {
									ctReplacement.setQty(component.getQty() * (meatContentData.getExCTPerc() / 100d));
									fatReplacement.setQty(component.getQty() * (meatContentData.getExFatPerc() / 100d));
								}
								if (component.getQtyWithYield() != null) {
									ctReplacement.setQtyWithYield(component.getQtyWithYield() * (meatContentData.getExCTPerc() / 100d));
									fatReplacement.setQtyWithYield(component.getQtyWithYield() * (meatContentData.getExFatPerc() / 100d));
								}

								if (component.getVolume() != null) {
									ctReplacement.setVolume(component.getVolume() * (meatContentData.getExCTPerc() / 100d));
									fatReplacement.setVolume(component.getVolume() * (meatContentData.getExFatPerc() / 100d));
								}

								if (component.getVolumeWithYield() != null) {
									ctReplacement.setVolumeWithYield(component.getVolumeWithYield() * (meatContentData.getExCTPerc() / 100d));
									fatReplacement.setVolumeWithYield(component.getVolumeWithYield() * (meatContentData.getExFatPerc() / 100d));
								}

								toAdd.add(ctReplacement);
							} else if (fatReplacement != null) {
								if (component.getQty() != null) {
									fatReplacement.setQty(component.getQty() * (1d - (meatContentData.getMeatContent() / 100d)));
								}
								if (component.getQtyWithYield() != null) {
									fatReplacement.setQtyWithYield(component.getQtyWithYield() * (1d - (meatContentData.getMeatContent() / 100d)));
								}
								if (component.getVolume() != null) {
									fatReplacement.setVolume(component.getVolume() * (1d - (meatContentData.getMeatContent() / 100d)));
								}
								if (component.getVolumeWithYield() != null) {
									fatReplacement
											.setVolumeWithYield(component.getVolumeWithYield() * (1d - (meatContentData.getMeatContent() / 100d)));
								}
							}

							if (component.getQty() != null) {
								component.setQty(component.getQty() * (meatContentData.getMeatContent() / 100d));
							}
							if (component.getQtyWithYield() != null) {
								component.setQtyWithYield(component.getQtyWithYield() * (meatContentData.getMeatContent() / 100d));
							}
							if (component.getVolume() != null) {
								component.setVolume(component.getVolume() * (meatContentData.getMeatContent() / 100d));
							}
							if (component.getVolumeWithYield() != null) {
								component.setVolumeWithYield(component.getVolumeWithYield() * (meatContentData.getMeatContent() / 100d));
							}
							if (fatReplacement != null) {
								toAdd.add(fatReplacement);
							}

							if (fatReplacement != null) {

								copyAttributes(fatReplacement, component);
							}

						} else {
							applyMeatContentRules(formulatedProduct, component, labelingFormulaContext);
						}
					}
				}
			}

			for (CompositeLabeling tmp : toAdd) {
				parent.add(tmp);
			}

		}

	}

	/**
	 * <p>aggregateLegalName.</p>
	 *
	 * @param parent a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param labelingFormulaContext a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext} object
	 * @param multiLevel a boolean
	 */
	private void aggregateLegalName(CompositeLabeling parent, LabelingFormulaContext labelingFormulaContext, boolean multiLevel) {

		Map<String, List<CompositeLabeling>> componentsByName = new HashMap<>();

		for (CompositeLabeling component : parent.getIngList().values()) {
			List<CompositeLabeling> tmp = new ArrayList<>();
			String name = labelingFormulaContext.getLegalIngName(component);
			if ((name != null) && !name.isEmpty()) {
				if (componentsByName.containsKey(name)) {
					tmp = componentsByName.get(name);
				}
				tmp.add(component);

				componentsByName.put(name, tmp);
			}
			if (multiLevel) {
				aggregateLegalName(component, labelingFormulaContext, multiLevel);
			}
		}

		for (List<CompositeLabeling> toAggregate : componentsByName.values()) {

			CompositeLabeling prev = null;
			for (CompositeLabeling component : toAggregate) {
				if (prev == null) {
					prev = component;
				} else if (((prev.getIngType() == null) || (component.getIngType() == null)) || prev.getIngType().equals(component.getIngType())) {

					merge(prev, component);
					parent.remove(component);

					if (labelingFormulaContext.getToApplyThresholdItems().contains(component.getNodeRef())) {
						labelingFormulaContext.getToApplyThresholdItems().add(prev.getNodeRef());
					}

				}

			}

		}

	}

	/**
	 * <p>mergeAtEndLabeling.</p>
	 *
	 * @param parent a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param labelingFormulaContext a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext} object
	 * @param componentsByName a {@link java.util.Map} object
	 * @param isRoot a boolean
	 */
	private void mergeAtEndLabeling(CompositeLabeling parent, LabelingFormulaContext labelingFormulaContext,
			Map<String, List<CompositeLabeling>> componentsByName, boolean isRoot) {

		List<CompositeLabeling> toRemove = new ArrayList<>();

		for (CompositeLabeling component : parent.getIngListAtEnd().values()) {
			List<CompositeLabeling> tmp = new ArrayList<>();
			String name = labelingFormulaContext.getLegalIngName(component);
			if ((name != null) && !name.isEmpty()) {
				if (componentsByName.containsKey(name)) {
					tmp = componentsByName.get(name);
				}
				tmp.add(component);
				componentsByName.put(name, tmp);
			}
			if (!isRoot) {
				toRemove.add(component);
			}

		}

		for (CompositeLabeling component : parent.getIngList().values()) {
			DeclarationType declarationType = component.getDeclarationType();

			boolean isGroup = DeclarationType.Group.equals(declarationType) || DeclarationType.Kit.equals(declarationType);

			if (!isGroup) {
				mergeAtEndLabeling(component, labelingFormulaContext, componentsByName, isGroup);
			} else {
				mergeAtEndLabeling(component, labelingFormulaContext, new HashMap<>(), isGroup);
			}
		}

		if (isRoot) {
			for (List<CompositeLabeling> toAggregate : componentsByName.values()) {

				CompositeLabeling prev = null;
				for (CompositeLabeling component : toAggregate) {

					if (prev == null) {
						prev = component;
					} else {
						merge(prev, component);
					}

					if (parent.getAtEnd(component.getNodeRef()) == null) {
						parent.addAtEnd(component);
					}
				}
			}
		} else {
			toRemove.forEach(ing -> parent.removeAtEnd(ing.getNodeRef()));
		}

	}

	/**
	 * <p>merge.</p>
	 *
	 * @param prev a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param component a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 */
	private void merge(CompositeLabeling prev, CompositeLabeling component) {
		if ((prev != null) && (component != null)) {
			if ((prev.getQty() != null) && (component.getQty() != null)) {
				prev.setQty(prev.getQty() + component.getQty());
			} else {
				prev.setQty(null);
			}
			if ((prev.getVolume() != null) && (component.getVolume() != null)) {
				prev.setVolume(prev.getVolume() + component.getVolume());
			} else {
				prev.setVolume(null);
			}

			if ((prev.getQtyTotal() != null) && (component.getQtyTotal() != null)) {
				prev.setQtyTotal(prev.getQtyTotal() + component.getQtyTotal());
			} else {
				prev.setQtyTotal(null);
			}
			if ((prev.getVolumeTotal() != null) && (component.getVolumeTotal() != null)) {
				prev.setVolumeTotal(prev.getVolumeTotal() + component.getVolumeTotal());
			} else {
				prev.setVolumeTotal(null);
			}

			if ((prev.getQtyWithYield() != null) && (component.getQtyWithYield() != null)) {
				prev.setQtyWithYield(prev.getQtyWithYield() + component.getQtyWithYield());
			} else {
				prev.setQtyWithYield(null);
			}
			if ((prev.getVolumeWithYield() != null) && (component.getVolumeWithYield() != null)) {
				prev.setVolumeWithYield(prev.getVolumeWithYield() + component.getVolumeWithYield());
			} else {
				prev.setVolumeWithYield(null);
			}

			for (CompositeLabeling ing : component.getIngList().values()) {
				if (prev.getIngList().containsKey(ing.getNodeRef())) {
					merge(prev.getIngList().get(ing.getNodeRef()), ing);
				} else {
					prev.add(ing);
				}
			}

			if (((prev.getPluralLegalName() == null) || prev.getPluralLegalName().isEmpty())
					&& ((component.getPluralLegalName() != null) && !component.getPluralLegalName().isEmpty())) {
				prev.setPluralLegalName(component.getPluralLegalName());
			}

			if ((prev.getIngType() == null) && (component.getIngType() != null)) {
				prev.setIngType(component.getIngType());
			}

			prev.setPlural(true);

			copyAttributes(prev, component);
		}
	}

	/**
	 * <p>copyAttributes.</p>
	 *
	 * @param prev a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param component a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 */
	private void copyAttributes(CompositeLabeling prev, CompositeLabeling component) {

		prev.getAllergens().addAll(component.getAllergens());
		prev.getBioOrigins().addAll(component.getBioOrigins());
		prev.getFootNotes().addAll(component.getFootNotes());
		prev.setAdditionalInformation(component.getAdditionalInformation());

		for (Map.Entry<PlaceOfActivityTypeCode, Set<NodeRef>> entry : component.getGeoOriginsByPlaceOfActivity().entrySet()) {
			if (prev.getGeoOriginsByPlaceOfActivity().containsKey(entry.getKey())) {
				prev.getGeoOriginsByPlaceOfActivity().get(entry.getKey()).addAll(entry.getValue());
			} else {
				prev.getGeoOriginsByPlaceOfActivity().put(entry.getKey(), entry.getValue());
			}

		}

	}

	/**
	 * <p>mergeCompositeLabeling.</p>
	 *
	 * @param lblCompositeContext a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param labelingFormulaContext a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext} object
	 * @return a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 */
	private CompositeLabeling mergeCompositeLabeling(CompositeLabeling lblCompositeContext, LabelingFormulaContext labelingFormulaContext) {
		CompositeLabeling merged = new CompositeLabeling();
		merged.setQtyTotal(lblCompositeContext.getQtyTotal());
		merged.setVolumeTotal(lblCompositeContext.getVolumeTotal());

		// Start adding all the components
		for (CompositeLabeling component : lblCompositeContext.getIngList().values()) {
			if (!labelingFormulaContext.isGroup(component)) {
				merged.add(component.createCopy());
			}
		}

		// Then merge
		for (CompositeLabeling component : lblCompositeContext.getIngList().values()) {
			if (labelingFormulaContext.isGroup(component)) {
				CompositeLabeling compositeLabeling = component;
				for (CompositeLabeling subComponent : compositeLabeling.getIngList().values()) {

					Double qty = computeQtyPerc(labelingFormulaContext, compositeLabeling, subComponent, compositeLabeling.getQty());
					Double volume = computeVolumePerc(labelingFormulaContext, compositeLabeling, subComponent, compositeLabeling.getVolume());

					Double qtyWithYield = computeQtyPerc(labelingFormulaContext, compositeLabeling, subComponent,
							compositeLabeling.getQtyWithYield());
					Double volumeWithYield = computeVolumePerc(labelingFormulaContext, compositeLabeling, subComponent,
							compositeLabeling.getVolumeWithYield());

					CompositeLabeling toMerged = merged.get(subComponent.getNodeRef());

					if (toMerged == null) {
						CompositeLabeling clonedSubComponent = subComponent.createCopy();
						clonedSubComponent.setQty(qty);
						clonedSubComponent.setVolume(volume);
						clonedSubComponent.setQtyWithYield(qtyWithYield);
						clonedSubComponent.setVolumeWithYield(volumeWithYield);

						merged.add(clonedSubComponent);
					} else {

						if ((qty != null) && (toMerged.getQty() != null)) {
							toMerged.setQty(toMerged.getQty() + qty);
						}
						if ((volume != null) && (toMerged.getVolume() != null)) {
							toMerged.setVolume(toMerged.getVolume() + volume);
						}

						if ((qtyWithYield != null) && (toMerged.getQtyWithYield() != null)) {
							toMerged.setQtyWithYield(toMerged.getQtyWithYield() + qtyWithYield);
						}
						if ((volumeWithYield != null) && (toMerged.getVolumeWithYield() != null)) {
							toMerged.setVolumeWithYield(toMerged.getVolumeWithYield() + volumeWithYield);
						}

						copyAttributes(toMerged, subComponent);

					}
				}
			}
		}

		// Level 1 only
		applyAggregateRules(merged, labelingFormulaContext, false, true);

		aggregateLegalName(merged, labelingFormulaContext, false);

		return merged;

	}

	/**
	 * <p>computeVolumePerc.</p>
	 *
	 * @param labelingFormulaContext a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext} object
	 * @param parent a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param component a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param ratio a {@link java.lang.Double} object
	 * @return a {@link java.lang.Double} object
	 */
	private Double computeVolumePerc(LabelingFormulaContext labelingFormulaContext, CompositeLabeling parent, CompositeLabeling component,
			Double ratio) {
		BigDecimal ret = labelingFormulaContext.computeVolumePerc(parent, component,
				ratio != null ? BigDecimal.valueOf(ratio) : LabelingFormulaContext.DEFAULT_RATIO);
		return ret != null ? ret.doubleValue() : null;
	}

	/**
	 * <p>computeQtyPerc.</p>
	 *
	 * @param labelingFormulaContext a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext} object
	 * @param parent a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param component a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param ratio a {@link java.lang.Double} object
	 * @return a {@link java.lang.Double} object
	 */
	private Double computeQtyPerc(LabelingFormulaContext labelingFormulaContext, CompositeLabeling parent, CompositeLabeling component,
			Double ratio) {
		BigDecimal ret = labelingFormulaContext.computeQtyPerc(parent, component,
				ratio != null ? BigDecimal.valueOf(ratio) : LabelingFormulaContext.DEFAULT_RATIO);
		return ret != null ? ret.doubleValue() : null;
	}

	/**
	 * <p>getLabelingRules.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @return a {@link java.util.Map} object
	 */
	private Map<String, List<LabelingRuleListDataItem>> getLabelingRules(ProductData formulatedProduct) {
		Map<String, List<LabelingRuleListDataItem>> ret = new TreeMap<>(Comparable::compareTo);
		if (formulatedProduct.getLabelingListView().getLabelingRuleList() != null) {

			for (LabelingRuleListDataItem entityLabelingRulList : formulatedProduct.getLabelingListView().getLabelingRuleList()) {
				addLabelingRule(ret, entityLabelingRulList);
			}

			if ((formulatedProduct.getEntityTpl() != null) && !formulatedProduct.getEntityTpl().equals(formulatedProduct)
					&& (formulatedProduct.getEntityTpl().getLabelingListView().getLabelingRuleList() != null)) {
				for (LabelingRuleListDataItem modelLabelingRuleListDataItem : formulatedProduct.getEntityTpl().getLabelingListView()
						.getLabelingRuleList()) {
					if (!modelLabelingRuleListDataItem.isSynchronisable() && Boolean.TRUE.equals(modelLabelingRuleListDataItem.getIsActive())) {
						addLabelingRule(ret, modelLabelingRuleListDataItem);
					}
				}
			}

			if (formulatedProduct.getProductSpecifications() != null) {
				for (ProductSpecificationData productSpecificationData : formulatedProduct.getProductSpecifications()) {
					if (productSpecificationData.getLabelingRuleList() != null) {
						for (LabelingRuleListDataItem modelLabelingRuleListDataItem : productSpecificationData.getLabelingRuleList()) {
							if (Boolean.TRUE.equals(modelLabelingRuleListDataItem.getIsActive())) {
								addLabelingRule(ret, modelLabelingRuleListDataItem);
							}
						}
					}
				}
			}
		}

		if (ret.size() > 1) {
			List<LabelingRuleListDataItem> defaultRules = ret.get(LabelingRuleListDataItem.DEFAULT_LABELING_GROUP);
			if (defaultRules != null) {
				for (Map.Entry<String, List<LabelingRuleListDataItem>> labelingRuleListsGroup : ret.entrySet()) {
					labelingRuleListsGroup.getValue().addAll(defaultRules);
				}

				ret.remove(LabelingRuleListDataItem.DEFAULT_LABELING_GROUP);
			}

		}

		return ret;
	}

	/**
	 * <p>addLabelingRule.</p>
	 *
	 * @param ret a {@link java.util.Map} object
	 * @param labelingRule a {@link fr.becpg.repo.product.data.productList.LabelingRuleListDataItem} object
	 */
	private void addLabelingRule(Map<String, List<LabelingRuleListDataItem>> ret, LabelingRuleListDataItem labelingRule) {
		if ((labelingRule.getGroups() != null) && !labelingRule.getGroups().isEmpty()) {
			for (String group : labelingRule.getGroups()) {
				if ((group == null) || group.isEmpty()) {
					group = LabelingRuleListDataItem.DEFAULT_LABELING_GROUP;
				}
				List<LabelingRuleListDataItem> tmp = ret.get(group);
				if (tmp == null) {
					tmp = new ArrayList<>();
				}
				tmp.add(labelingRule);
				ret.put(group, tmp);
			}
		} else {
			String group = LabelingRuleListDataItem.DEFAULT_LABELING_GROUP;
			List<LabelingRuleListDataItem> tmp = ret.get(group);
			if (tmp == null) {
				tmp = new ArrayList<>();
			}
			tmp.add(labelingRule);
			ret.put(group, tmp);
		}
	}

	/**
	 * <p>copyTemplateLabelingRuleList.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 */
	private void copyTemplateLabelingRuleList(ProductData formulatedProduct) {
		if ((formulatedProduct.getEntityTpl() != null) && !formulatedProduct.getEntityTpl().equals(formulatedProduct)
				&& (formulatedProduct.getEntityTpl().getLabelingListView().getLabelingRuleList() != null)) {
			for (LabelingRuleListDataItem modelLabelingRuleListDataItem : formulatedProduct.getEntityTpl().getLabelingListView()
					.getLabelingRuleList()) {
				if (modelLabelingRuleListDataItem.isSynchronisable()) {
					boolean contains = false;
					if (formulatedProduct.getLabelingListView().getLabelingRuleList() != null) {
						for (LabelingRuleListDataItem labelingRuleListDataItem : formulatedProduct.getLabelingListView().getLabelingRuleList()) {
							if (labelingRuleListDataItem.getName().equals(modelLabelingRuleListDataItem.getName())) {
								contains = true;
								if ((labelingRuleListDataItem.getIsManual() == null)
										|| !Boolean.TRUE.equals(labelingRuleListDataItem.getIsManual())) {
									labelingRuleListDataItem.update(modelLabelingRuleListDataItem);
								} else {
									labelingRuleListDataItem.setMlTitle(modelLabelingRuleListDataItem.getMlTitle());
								}
								break;
							}
						}
					} else {
						formulatedProduct.getLabelingListView().setLabelingRuleList(new ArrayList<>());
					}

					if (!contains) {
						modelLabelingRuleListDataItem.setNodeRef(null);
						modelLabelingRuleListDataItem.setParentNodeRef(null);
						formulatedProduct.getLabelingListView().getLabelingRuleList().add(modelLabelingRuleListDataItem);
					}

				}
			}

		}

	}

	/**
	 * <p>applyAggregateRules.</p>
	 *
	 * @param parent a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param labelingFormulaContext a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext} object
	 * @param recur a boolean
	 * @param mergedLabelling a boolean
	 */
	private void applyAggregateRules(CompositeLabeling parent, LabelingFormulaContext labelingFormulaContext, boolean recur,
			boolean mergedLabelling) {

		if (!labelingFormulaContext.getAggregateRules().isEmpty()) {

			Map<NodeRef, CompositeLabeling> toAdd = new HashMap<>();
			Map<NodeRef, CompositeLabeling> ingList = parent.getIngList();

			for (Iterator<Map.Entry<NodeRef, CompositeLabeling>> iterator = ingList.entrySet().iterator(); iterator.hasNext();) {
				CompositeLabeling component = iterator.next().getValue();

				// Recur
				if (recur) {
					applyAggregateRules(component, labelingFormulaContext, recur, mergedLabelling);
				}

				if (labelingFormulaContext.getAggregateRules().containsKey(component.getNodeRef())) {
					for (AggregateRule aggregateRule : labelingFormulaContext.getAggregateRules().get(component.getNodeRef())) {

						// Create a new
						if (!LabelingRuleType.Type.equals(aggregateRule.getLabelingRuleType())
								&& !(mergedLabelling && LabelingRuleType.Group.equals(aggregateRule.getLabelingRuleType()))) {

							NodeRef aggregateRuleNodeRef = aggregateRule.getKey();

							if (((aggregateRule.getReplacement() == null) || !aggregateRule.getReplacement().equals(component.getNodeRef()))
									&& (toAdd.containsKey(aggregateRuleNodeRef) || aggregateRule.matchAll(ingList.values(), recur))) {

								Double qty = component.getQty();
								Double volume = component.getVolume();
								Double qtyWithYield = component.getQtyWithYield();
								Double volumeWithYield = component.getVolumeWithYield();

								boolean is100Perc = (aggregateRule.getQty() == null) || (aggregateRule.getQty() == 100d);
								// Add ing to group
								if (aggregateRule.getQty() != null) {
									if (qty != null) {
										qty = (qty * aggregateRule.getQty()) / 100;
									}

									if (volume != null) {
										volume = (volume * aggregateRule.getQty()) / 100;
									}

									if (qtyWithYield != null) {
										qtyWithYield = (qtyWithYield * aggregateRule.getQty()) / 100;
									}

									if (volumeWithYield != null) {
										volumeWithYield = (volumeWithYield * aggregateRule.getQty()) / 100;
									}
								}

								if (logger.isTraceEnabled()) {
									logger.trace("Adding :" + getName(component) + "  to aggregate rule, qty " + qty + " is100Perc " + is100Perc);
								}

								CompositeLabeling current = toAdd.containsKey(aggregateRuleNodeRef) ? toAdd.get(aggregateRuleNodeRef)
										: ingList.get(aggregateRuleNodeRef);

								// Replacement
								if ((aggregateRule.getReplacement() != null)
										&& LabelingRuleType.DoNotDetails.equals(aggregateRule.getLabelingRuleType())) {

									if (current == null) {
										RepositoryEntity replacement = alfrescoRepository.findOne(aggregateRule.getReplacement());
										if (replacement instanceof IngItem ingItem) {
											current = new IngItem(ingItem);
											current.setQties(0d);

											if (logger.isTraceEnabled()) {
												logger.trace("Create new aggregate replacement :" + getName(current));
											}
										} else {
											logger.warn("Invalid replacement :" + aggregateRule.getReplacement());
										}

									}

									if (current != null) {

										if (ingList.containsKey(aggregateRuleNodeRef)) {
											current.setPlural(true);
										}

										if (!toAdd.containsKey(aggregateRuleNodeRef)) {
											toAdd.put(aggregateRuleNodeRef, current);
										} else {
											current.setPlural(true);
										}

										if ((qty != null) && (current.getQty() != null)) {
											current.setQty(current.getQty() + qty);
										}

										if ((volume != null) && (current.getVolume() != null)) {
											current.setVolume(current.getVolume() + volume);
										}

										if ((qtyWithYield != null) && (current.getQtyWithYield() != null)) {
											current.setQtyWithYield(current.getQtyWithYield() + qtyWithYield);
										}

										if ((volumeWithYield != null) && (current.getVolumeWithYield() != null)) {
											current.setVolumeWithYield(current.getVolumeWithYield() + volumeWithYield);
										}

										copyAttributes(current, component);

									}

								} else {

									CompositeLabeling compositeLabeling = null;
									if (current != null) {
										compositeLabeling = current;
									}

									if (compositeLabeling == null) {

										compositeLabeling = new CompositeLabeling();
										compositeLabeling.setNodeRef(aggregateRuleNodeRef);
										compositeLabeling.setName(aggregateRule.getName());
										compositeLabeling.setLegalName(aggregateRule.getLabel());
										compositeLabeling.setDeclarationType(DeclarationType.valueOf(aggregateRule.getLabelingRuleType().toString()));
										if (logger.isTraceEnabled()) {
											logger.trace("Create new aggregate group :" + compositeLabeling.getLegalName(Locale.getDefault()));
										}

									}

									if (!toAdd.containsKey(aggregateRuleNodeRef)) {
										compositeLabeling.setQties(0d);
										toAdd.put(aggregateRuleNodeRef, compositeLabeling);
									}

									RequirementListDataItem error = null;

									if (DeclarationType.Declare.equals(component.getDeclarationType())) {
										for (CompositeLabeling childComponent : component.getIngList().values()) {
											Double subQty = null;
											Double subVolume = null;
											Double subQtyWithYield = null;
											Double subVolumeWithYield = null;
											if ((qty != null) && (childComponent.getQty() != null)) {
												subQty = BigDecimal.valueOf(childComponent.getQty())
														.multiply(BigDecimal.valueOf(qty), LabelingFormulaContext.PRECISION)
														.divide(BigDecimal.valueOf(component.getQtyTotal()), LabelingFormulaContext.PRECISION)
														.doubleValue();
											}

											if ((qtyWithYield != null) && (childComponent.getQtyWithYield() != null)) {
												subQtyWithYield = BigDecimal.valueOf(childComponent.getQtyWithYield())
														.multiply(BigDecimal.valueOf(qtyWithYield), LabelingFormulaContext.PRECISION)
														.divide(BigDecimal.valueOf(component.getQtyTotal()), LabelingFormulaContext.PRECISION)
														.doubleValue();
											}

											if ((volume != null) && (childComponent.getVolume() != null)) {
												subVolume = BigDecimal.valueOf(childComponent.getVolume())
														.multiply(BigDecimal.valueOf(volume), LabelingFormulaContext.PRECISION)
														.divide(BigDecimal.valueOf(component.getVolumeTotal()), LabelingFormulaContext.PRECISION)
														.doubleValue();

											}

											if ((volumeWithYield != null) && (childComponent.getVolumeWithYield() != null)) {
												subVolumeWithYield = BigDecimal.valueOf(childComponent.getVolumeWithYield())
														.multiply(BigDecimal.valueOf(volumeWithYield), LabelingFormulaContext.PRECISION)
														.divide(BigDecimal.valueOf(component.getVolumeTotal()), LabelingFormulaContext.PRECISION)
														.doubleValue();

											}

											error = appendToAggregate(childComponent, compositeLabeling, aggregateRule, subQty, subVolume,
													subQtyWithYield, subVolumeWithYield);
										}

									} else {
										error = appendToAggregate(component, compositeLabeling, aggregateRule, qty, volume, qtyWithYield,
												volumeWithYield);
									}

									if (error != null) {

										if ((parent.getNodeRef() != null) && nodeService.exists(parent.getNodeRef())) {
											error.addSource(parent.getNodeRef());
										}
										if (logger.isDebugEnabled()) {
											logger.debug("Adding aggregate error " + error.toString());
										}
										labelingFormulaContext.getErrors().add(error);
									}

								}

								if (is100Perc) {
									if (logger.isTraceEnabled()) {
										logger.trace("Aggregate rule remove : " + getName(component));
									}
									iterator.remove();
									break;
								} else {

									if ((qty != null) && (component.getQty() != null)) {
										component.setQty(component.getQty() - qty);
									}
									if ((volume != null) && (component.getVolume() != null)) {
										component.setVolume(component.getVolume() - volume);
									}

									if ((qtyWithYield != null) && (component.getQtyWithYield() != null)) {
										component.setQtyWithYield(component.getQtyWithYield() - qtyWithYield);
									}
									if ((volumeWithYield != null) && (component.getVolumeWithYield() != null)) {
										component.setVolumeWithYield(component.getVolumeWithYield() - volumeWithYield);
									}
								}

							}
						}
					}

				}
			}

			for (CompositeLabeling ing : toAdd.values()) {
				parent.add(ing);
			}

		}

	}

	/**
	 * <p>appendToAggregate.</p>
	 *
	 * @param component a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param compositeLabeling a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param aggregateRule a {@link fr.becpg.repo.product.formulation.labeling.AggregateRule} object
	 * @param qty a {@link java.lang.Double} object
	 * @param volume a {@link java.lang.Double} object
	 * @param qtyWithYield a {@link java.lang.Double} object
	 * @param volumeWithYield a {@link java.lang.Double} object
	 * @return a {@link fr.becpg.repo.regulatory.RequirementListDataItem} object
	 */
	private RequirementListDataItem appendToAggregate(CompositeLabeling component, CompositeLabeling compositeLabeling, AggregateRule aggregateRule,
			Double qty, Double volume, Double qtyWithYield, Double volumeWithYield) {
		CompositeLabeling current = compositeLabeling.getIngList().get(component.getNodeRef());
		boolean is100Perc = (aggregateRule.getQty() == null) || (aggregateRule.getQty() == 100d);

		if (!LabelingRuleType.DoNotDetails.equals(aggregateRule.getLabelingRuleType()) && (current == null)) {
			if (!is100Perc) {
				current = component.createCopy();
			} else {
				current = component;
			}
			current.setQties(0d);
			if (logger.isTraceEnabled()) {
				logger.trace(" - Add new ing to aggregate  :" + getName(current) + " to " + getName(compositeLabeling));
			}

			if (DeclarationType.Group.equals(current.getDeclarationType())) {
				if (logger.isTraceEnabled()) {
					logger.trace(" - Downgrade group to Detail");
				}
				current.setDeclarationType(DeclarationType.Detail);
			}

			compositeLabeling.add(current);
		}

		if (current != null) {

			if ((qty != null) && (current.getQty() != null)) {
				if (logger.isTraceEnabled()) {
					logger.trace(" - Update aggregate ing qty  :" + getName(current) + " " + qty);
				}
				current.setQty(current.getQty() + qty);
			} else {
				current.setQty(null);
			}

			if ((current.getVolume() != null) && (volume != null)) {
				if (logger.isTraceEnabled()) {
					logger.trace(" - Update aggregate ing volume  :" + getName(current) + " " + volume);
				}
				current.setVolume(current.getVolume() + volume);
			} else {
				current.setVolume(null);
			}

			if ((qtyWithYield != null) && (current.getQtyWithYield() != null)) {
				if (logger.isTraceEnabled()) {
					logger.trace(" - Update aggregate ing qtyWithYield  :" + getName(current) + " " + qtyWithYield);
				}
				current.setQtyWithYield(current.getQtyWithYield() + qtyWithYield);
			} else {
				current.setQtyWithYield(null);
			}

			if ((current.getVolumeWithYield() != null) && (volumeWithYield != null)) {
				if (logger.isTraceEnabled()) {
					logger.trace(" - Update aggregate ing volumeWithYield  :" + getName(current) + " " + volumeWithYield);
				}
				current.setVolumeWithYield(current.getVolumeWithYield() + volumeWithYield);
			} else {
				current.setVolumeWithYield(null);
			}

			copyAttributes(current, component);

		} else {
			copyAttributes(compositeLabeling, component);
		}

		appendQtiesToLabeling(compositeLabeling, qty != null ? qty : 0d, qtyWithYield != null ? qtyWithYield : 0d, volume != null ? volume : 0d,
				volumeWithYield != null ? volumeWithYield : 0d, true, true);

		if ((qty == null) && (current != null)) {
			return RequirementListDataItem.forbidden().withMessage(MLTextHelper.getI18NMessage(NULL_ING_ERROR, getName(current)))
					.ofDataType(RequirementDataType.Labelling);

		}

		return null;
	}

	// Move Group at top
	/**
	 * <p>reorderCompositeLabeling.</p>
	 *
	 * @param context a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext} object
	 * @param current a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param isFirst a boolean
	 * @return a {@link java.util.List} object
	 */
	private List<CompositeLabeling> reorderCompositeLabeling(LabelingFormulaContext context, CompositeLabeling current, boolean isFirst) {
		List<CompositeLabeling> ret = new ArrayList<>();

		for (Iterator<Map.Entry<NodeRef, CompositeLabeling>> iterator = current.getIngList().entrySet().iterator(); iterator.hasNext();) {
			CompositeLabeling component = iterator.next().getValue();
			Double currQty = context.isIngsLabelingWithYield() ? component.getQtyWithYield() : component.getQty();
			ret.addAll(reorderCompositeLabeling(context, component, false));
			if (context.isIngsLabelingWithYield() ? !Objects.equals(component.getQtyWithYield(), currQty) && (component.getQtyWithYield() == 0)
					: !Objects.equals(component.getQty(), currQty) && (component.getQty() == 0)) {
				iterator.remove();
			} else if (!isFirst && component.isGroup()) {

				logger.trace("Found misplaced group :" + getName(component));
				// Remove from current
				iterator.remove();

				ret.add(component);

			}

		}
		if (!isFirst) {

			if (!ret.isEmpty()) {

				double qtyTotalToremove = 0;
				double volumeTotalToremove = 0;

				double qtyTotalToremoveWithYield = 0;
				double volumeTotalToremoveWithYield = 0;

				for (CompositeLabeling childGroup : ret) {
					// Reset qty

					if (childGroup.getQty() != null) {
						qtyTotalToremove += childGroup.getQty();
						childGroup.setQty((childGroup.getQty() * current.getQty()) / current.getQtyTotal().doubleValue());
					}

					if (childGroup.getVolume() != null) {
						volumeTotalToremove += childGroup.getVolume();
						childGroup.setVolume((childGroup.getVolume() * current.getVolume()) / current.getVolumeTotal().doubleValue());
					}

					if (childGroup.getQtyWithYield() != null) {
						qtyTotalToremoveWithYield += childGroup.getQtyWithYield();
						childGroup.setQtyWithYield((childGroup.getQtyWithYield() * current.getQtyWithYield()) / current.getQtyTotal().doubleValue());
					}

					if (childGroup.getVolumeWithYield() != null) {
						volumeTotalToremoveWithYield += childGroup.getVolumeWithYield();
						childGroup.setVolumeWithYield(
								(childGroup.getVolumeWithYield() * current.getVolumeWithYield()) / current.getVolumeTotal().doubleValue());
					}

					if (logger.isTraceEnabled()) {
						logger.trace(" - Move child group to level n-1 :" + getName(childGroup) + " new qty " + childGroup.getQty() + " new vol "
								+ childGroup.getVolume());
					}

				}
				current.setQty(current.getQty() - ((qtyTotalToremove * current.getQty()) / current.getQtyTotal().doubleValue()));

				current.setVolume(current.getVolume() - ((volumeTotalToremove * current.getVolume()) / current.getVolumeTotal().doubleValue()));

				current.setQtyWithYield(current.getQtyWithYield()
						- ((qtyTotalToremoveWithYield * current.getQtyWithYield()) / current.getVolumeTotal().doubleValue()));

				current.setVolumeWithYield(current.getVolumeWithYield()
						- ((volumeTotalToremoveWithYield * current.getVolumeWithYield()) / current.getQtyTotal().doubleValue()));

				current.setVolumeTotal(current.getVolumeTotal() - volumeTotalToremove);
				current.setQtyTotal(current.getQtyTotal() - qtyTotalToremove);

			}

		} else {
			for (CompositeLabeling childGroup : ret) {
				current.add(childGroup);
			}
		}

		return ret;
	}

	/**
	 * <p>getOrCreateILLDataItems.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param key a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param label a {@link org.alfresco.service.cmr.repository.MLText} object
	 * @param log a {@link java.lang.String} object
	 * @param labelingFormulaContext a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext} object
	 * @param sortOrder a int
	 * @return a {@link java.util.List} object
	 */
	private List<IngLabelingListDataItem> getOrCreateILLDataItems(ProductData formulatedProduct, NodeRef key, MLText label, String log,
			LabelingFormulaContext labelingFormulaContext, int sortOrder) {
		List<IngLabelingListDataItem> ret = new ArrayList<>();

		if (labelingFormulaContext.isLabelingByLanguage()) {
			List<Locale> langs = new ArrayList<>();
			for (Locale orderedLocale : labelingFormulaContext.availableLocales) {
				if (label.containsKey(orderedLocale)) {
					langs.add(orderedLocale);
				}
			}

			for (Locale lang : langs) {
				MLText newLabel = new MLText();
				newLabel.addValue(MLTextHelper.getNearestLocale(Locale.getDefault()), label.getValue(lang));
				ret.add(getOrCreateILLDataItem(formulatedProduct, key, newLabel, log, MLTextHelper.localeKey(lang), sortOrder++));
			}
		} else {
			ret.add(getOrCreateILLDataItem(formulatedProduct, key, label, log, null, sortOrder));
		}
		return ret;

	}

	/**
	 * <p>getOrCreateILLDataItem.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param key a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param label a {@link org.alfresco.service.cmr.repository.MLText} object
	 * @param log a {@link java.lang.String} object
	 * @param lang a {@link java.lang.String} object
	 * @param sortOrder a int
	 * @return a {@link fr.becpg.repo.product.data.productList.IngLabelingListDataItem} object
	 */
	/**
	 * Keeps every rendered labeling value (bcpg:illValue) within what its own property row can hold,
	 * to prevent property write failures. No value is ever cut: a language that does not fit is
	 * replaced as a whole by a notice in its own language, and the other languages are untouched. A
	 * partially cut ingredient list carries wrong data, whereas a notice tells the user what happened.
	 *
	 * @param label the rendered labeling value
	 * @return the labeling value fitting the size limit
	 */
	private MLText dropOversizedLabelValues(MLText label) {
		MLText result = LargeTextHelper.dropOversizedLocales(label, locale -> I18NUtil.getMessage(CONTENT_TOO_LONG, locale));
		logDroppedLocales(label, result);
		return result;
	}

	private void logDroppedLocales(MLText label, MLText result) {
		for (Entry<Locale, String> entry : label.entrySet()) {
			if (!Objects.equals(entry.getValue(), result.get(entry.getKey()))) {
				logger.warn("Rendered labeling value of " + entry.getValue().length() + " characters exceeds the "
						+ LargeTextHelper.MAX_LOCALE_SIZE_BYTES + " bytes a property row can hold for locale " + entry.getKey()
						+ ", replaced by a notice");
			}
		}
	}

	IngLabelingListDataItem getOrCreateILLDataItem(ProductData formulatedProduct, NodeRef key, MLText label, String log, String lang, int sortOrder) {

		IngLabelingListDataItem ill = null;
		for (IngLabelingListDataItem tmp : formulatedProduct.getLabelingListView().getIngLabelingList()) {
			if (((tmp.getGrp() == null) && (key == null)) || (((tmp.getGrp() != null) && tmp.getGrp().equals(key))
					&& ((lang == null) || ((tmp.getLocales() != null) && tmp.getLocales().contains(lang))))) {
				ill = tmp;
				break;
			}
		}

		if (ill == null) {
			ill = new IngLabelingListDataItem(null, key, label, Boolean.FALSE);
			formulatedProduct.getLabelingListView().getIngLabelingList().add(ill);
		} else if (!Boolean.TRUE.equals(ill.getIsManual())) {
			ill.setValue(label);
		}

		if (lang != null) {
			ill.setLocales(Arrays.asList(lang));
		} else {
			ill.setLocales(null);
		}

		// Limit to 50ko (Max 64k)
		if ((log != null) && (log.length() > LargeTextHelper.TEXT_SIZE_LIMIT)) {
			log = "{\"children\":[{\"cssClass\":\"error\",\"name\":\"error-too-long\",\"legal\":\"Details cannot be display, data too long\"}],\"name\":\"root\",\"legal\":\"root\"}";
		}

		ill.setLogValue(log);
		ill.setSort(sortOrder);

		if (!ill.getAspects().contains(BeCPGModel.ASPECT_DETAILLABLE_LIST_ITEM)) {
			ill.getAspects().add(BeCPGModel.ASPECT_DETAILLABLE_LIST_ITEM);
		}

		return ill;

	}

	/**
	 * <p>visitCompoList.</p>
	 *
	 * @param parent a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param parentComposite a {@link fr.becpg.repo.data.hierarchicalList.Composite} object
	 * @param labelingFormulaContext a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext} object
	 * @param ratio a {@link java.math.BigDecimal} object
	 * @param currYield a {@link java.lang.Double} object
	 * @param apply a boolean
	 */
	private void visitCompoList(CompositeLabeling parent, Composite<CompoListDataItem> parentComposite, LabelingFormulaContext labelingFormulaContext,
			final BigDecimal ratio, final Double currYield, final boolean apply) {

		Map<String, RequirementListDataItem> errors = new HashMap<>();

		for (Composite<CompoListDataItem> composite : parentComposite.getChildren()) {

			Double calculatedYield = (currYield != null) && (currYield != 0d) ? currYield : 100d;
			CompoListDataItem compoListDataItem = composite.getData();
			DeclarationType declarationType = getDeclarationType(compoListDataItem, null, labelingFormulaContext);
			DeclarationType requestedDeclarationType = declarationType;

			if (!DeclarationType.Omit.equals(declarationType)) {

				List<AggregateRule> aggregateRules = getAggregateRules(composite, parentComposite.getChildren(), labelingFormulaContext);

				NodeRef productNodeRef = compoListDataItem.getProduct();
				ProductData productData = (ProductData) alfrescoRepository.findOne(productNodeRef);

				if (logger.isTraceEnabled()) {
					logger.info("#########  Parse :" + productData.getName());
					logger.info("Calculated yield :" + calculatedYield);
					if ((aggregateRules != null) && !aggregateRules.isEmpty()) {
						logger.trace(aggregateRules.toString() + " match ");
					}
				}

				boolean isLocalSemiFinished = productData.isLocalSemiFinished();

				// Calculate qty
				Double qty = FormulationHelper.getQtyInKg(compoListDataItem);
				Double volume = FormulationHelper.getNetVolume(compoListDataItem, productData);

				Double componentYield = FormulationHelper.getYield(compoListDataItem);

				if ((qty != null) && (ratio != null)) {
					qty = BigDecimal.valueOf(qty).multiply(ratio, LabelingFormulaContext.PRECISION).doubleValue();
				}

				if ((volume != null) && (ratio != null)) {
					volume = BigDecimal.valueOf(volume).multiply(ratio, LabelingFormulaContext.PRECISION).doubleValue();
				}

				Double qtyWithYield = qty;

				if ((qty != null) && !DeclarationType.Group.equals(declarationType)) {
					qtyWithYield = BigDecimal.valueOf(qty).multiply(BigDecimal.valueOf(100d), LabelingFormulaContext.PRECISION)
							.divide(BigDecimal.valueOf(calculatedYield), LabelingFormulaContext.PRECISION).doubleValue();
				}
				Double volumeWithYield = volume;

				if ((volume != null) && !DeclarationType.Group.equals(declarationType)) {
					volumeWithYield = BigDecimal.valueOf(volume).multiply(BigDecimal.valueOf(100d), LabelingFormulaContext.PRECISION)
							.divide(BigDecimal.valueOf(calculatedYield), LabelingFormulaContext.PRECISION).doubleValue();
				}

				if (!isLocalSemiFinished) {
					if ((qty != null) && (componentYield != null)) {
						qty = BigDecimal.valueOf(qty).multiply(BigDecimal.valueOf(componentYield), LabelingFormulaContext.PRECISION)
								.divide(BigDecimal.valueOf(100d), LabelingFormulaContext.PRECISION).doubleValue();
					}

					if ((volume != null) && (componentYield != null)) {
						volume = BigDecimal.valueOf(volume).multiply(BigDecimal.valueOf(componentYield), LabelingFormulaContext.PRECISION)
								.divide(BigDecimal.valueOf(100d), LabelingFormulaContext.PRECISION).doubleValue();
					}
				}

				boolean isMultiLevel = false;

				if (parent == null) {
					parent = new CompositeLabeling(productData);

					fillAllergensAndGeos(parent, productData);

					parent.setQty(qty);
					parent.setVolume(volume);
					parent.setQtyWithYield(qtyWithYield);
					parent.setVolumeWithYield(volumeWithYield);

					if (logger.isTraceEnabled()) {
						logger.trace(
								"+ Creating new group [" + parent.getLegalName(I18NUtil.getContentLocaleLang()) + "] qtyUsed: " + parent.getQty());
					}
				}

				//Water loss
				if ((calculatedYield != null) && (calculatedYield.doubleValue() != 100d) && hasEvaporationData(productNodeRef)) {

					// Override declaration type
					if (!DeclarationType.DoNotDeclare.equals(declarationType)) {
						declarationType = DeclarationType.DoNotDetails;
					}

					Double evaporateRate = EvaporatingFormulationHelper.getEvaporateRate(productNodeRef, nodeService);

					Double maxEvaporableQty = EvaporatingFormulationHelper.calculateMaxEvaporableQty(qtyWithYield, evaporateRate);
					Double maxEvaporableVolume = EvaporatingFormulationHelper.calculateMaxEvaporableVolume(volumeWithYield, evaporateRate);

					if (logger.isTraceEnabled()) {
						logger.trace("Detected evaporated components (" + productData.getName() + " - " + productNodeRef + "), rate: " + evaporateRate
								+ ", qtyWithYield :" + qtyWithYield + ", maxEvaporableQty :" + maxEvaporableQty

						);
					}

					mergeEvaporatedItem(parent.getEvaporatedDataItems(),
							new EvaporatedDataItem(productNodeRef, evaporateRate, maxEvaporableQty, maxEvaporableVolume));

					labelingFormulaContext.getToApplyThresholdItems().add(productNodeRef);

				}

				// Reconstitution (skipped when the raw material quantity is 0 or when the recipe declares its legal name)
				if (nodeService.hasAspect(productNodeRef, PLMModel.ASPECT_RECONSTITUTABLE) && (qty != null) && (qty > 0d)
						&& isReconstitutionRequested(requestedDeclarationType)) {
					Double reconstitionRate = (Double) nodeService.getProperty(productNodeRef, PLMModel.PROP_RECONSTITUTION_RATE);
					if (reconstitionRate != null) {
						NodeRef diluentNodeRef = associationService.getTargetAssoc(productNodeRef, PLMModel.ASSOC_DILUENT_REF);
						NodeRef targetNodeRef = associationService.getTargetAssoc(productNodeRef, PLMModel.ASSOC_TARGET_RECONSTITUTION_REF);
						if ((diluentNodeRef != null) && (targetNodeRef != null)) {
							if (logger.isTraceEnabled()) {
								logger.trace("Found reconstitution rate for " + productData.getName() + " (" + reconstitionRate + ")");
							}

							// Override declaration type
							if (!DeclarationType.DoNotDeclare.equals(declarationType)) {
								declarationType = DeclarationType.DoNotDetails;
							}

							parent.getReconstituableDataItems()
									.add(new ReconstituableDataItem(productNodeRef, reconstitionRate,
											(Integer) nodeService.getProperty(productNodeRef, PLMModel.PROP_RECONSTITUTION_PRIORITY), diluentNodeRef,
											targetNodeRef));

							labelingFormulaContext.getToApplyThresholdItems().add(diluentNodeRef);
							labelingFormulaContext.getToApplyThresholdItems().add(targetNodeRef);

						} else {
							logger.warn("Diluent or Target ing is null for: " + productData.getName());
						}
					} else {
						logger.debug("No reconstitution rate on: " + productData.getName());
					}
				}

				CompositeLabeling compositeLabeling = parent;

				if (!DeclarationType.DoNotDeclare.equals(declarationType) || !aggregateRules.isEmpty()) {

					if (!isLocalSemiFinished) {
						// MultiLevel only if detail or group
						if ((!DeclarationType.DoNotDetails.equals(declarationType) || !DeclarationType.DoNotDetailsAtEnd.equals(declarationType))
								&& (!productData.isGeneric() && !Boolean.TRUE.equals(productData.getIsIngListManual()))) {
							Composite<CompoListDataItem> sfComposite = CompositeHelper.getHierarchicalCompoList(productData
									.getCompoList(Arrays.asList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE), new VariantFilters<>())));
							if ((sfComposite.getChildren() != null) && !sfComposite.getChildren().isEmpty()) {
								for (Composite<CompoListDataItem> sfChild : sfComposite.getChildren()) {
									composite.addChild(sfChild);
								}
								isMultiLevel = true;
							}
						}

						if (!isMultiLevel && (DeclarationType.Declare.equals(declarationType))) {
							// Case show ings and is empty use legalName instead #2558
							if (((productData.getIngList() == null) || productData.getIngList().isEmpty())) {
								declarationType = DeclarationType.DoNotDetails;
							} else {
								// Case all ingredients are omit
								boolean shouldOmit = true;
								for (IngListDataItem ingListItem : productData.getIngList()) {
									DeclarationType ingDeclarationType = getDeclarationType(compoListDataItem, ingListItem, labelingFormulaContext);

									if (!DeclarationType.Omit.equals(ingDeclarationType)) {
										shouldOmit = false;
										break;
									}
								}
								if (shouldOmit) {
									if (logger.isDebugEnabled()) {
										logger.debug("Only omitted ingredients, omit the raw material");
									}
									declarationType = DeclarationType.Omit;
								}

							}
						}
					}

					if (!DeclarationType.Omit.equals(declarationType)
							&& (!DeclarationType.Declare.equals(declarationType) || !aggregateRules.isEmpty())) {

						CompositeLabeling lc = null;
						if (DeclarationType.DoNotDetailsAtEnd.equals(declarationType)) {
							lc = parent.getAtEnd(productData.getNodeRef());
						} else {
							lc = parent.get(productData.getNodeRef());
						}

						if ((lc != null)) {
							compositeLabeling = lc;
							compositeLabeling.setPlural(true);

							appendQtiesToLabeling(compositeLabeling, qty, qtyWithYield, volume, volumeWithYield, true, composite.isLeaf());

						} else {
							compositeLabeling = new CompositeLabeling(productData);
							IngTypeItem compoIngType = resolveLabelingIngType(compoListDataItem, null);
							if (compoIngType != null) {
								compositeLabeling.setIngType(compoIngType);
							}

							fillAllergensAndGeos(compositeLabeling, productData);

							compositeLabeling.getFootNotes().addAll(extractFootNotes(compoListDataItem, null, labelingFormulaContext));

							compositeLabeling.setDeclarationType(declarationType);

							appendQtiesToLabeling(compositeLabeling, qty, qtyWithYield, volume, volumeWithYield, true, composite.isLeaf());

							if (composite.isLeaf()) {

								if (logger.isTraceEnabled()) {
									logger.trace("Set total qty (" + compositeLabeling.getName() + "): " + qty + " volume:" + volume);
								}

								compositeLabeling.setQtyTotal(qty);
								compositeLabeling.setVolumeTotal(volume);

								if ((qty != null) && (qtyWithYield != null) && !qty.equals(qtyWithYield)) {
									compositeLabeling.setEvaporatedQty(qtyWithYield - qty);
								}

								if ((volumeWithYield != null) && (volume != null) && !volume.equals(volumeWithYield)) {
									compositeLabeling.setEvaporatedVolume(volumeWithYield - volume);
								}

							}

						}
						if (DeclarationType.DoNotDetailsAtEnd.equals(declarationType)) {
							parent.addAtEnd(compositeLabeling);
						} else {
							parent.add(compositeLabeling);
						}

						if (logger.isTraceEnabled()) {
							logger.trace(" - Add detailed labeling component : " + getName(compositeLabeling) + " qty: " + qty + " qtyWithYield: "
									+ qtyWithYield);
						}
					}
				}
				if (!DeclarationType.Omit.equals(declarationType)) {

					if (!DeclarationType.DoNotDetails.equals(declarationType) && !DeclarationType.DoNotDetailsAtEnd.equals(declarationType)
							&& !DeclarationType.DoNotDeclare.equals(declarationType)) {

						if (!isMultiLevel && (productData.getIngList() != null) && !productData.getIngList().isEmpty()) {

							visitIngList(compositeLabeling, productData,
									CompositeHelper.getHierarchicalCompoList(
											IngListHelper.extractParentList(getAbsoluteIngList(productData), associationService, alfrescoRepository)),
									null, qty, volume, qtyWithYield, volumeWithYield, labelingFormulaContext, compoListDataItem, errors,
									calculatedYield);
						}

						BigDecimal computedRatio = BigDecimal.valueOf(1d);
						if (DeclarationType.Declare.equals(declarationType)) {
							if (isMultiLevel && (qty != null) && !isLocalSemiFinished) {

								Double qtyTotal = FormulationHelper.getQtyInKgFromComposition(productData, null,
										FormulationHelper.DEFAULT_NET_WEIGHT);

								if ((qtyTotal != null) && (qtyTotal != 0d)) {
									computedRatio = BigDecimal.valueOf(qty).divide(BigDecimal.valueOf(qtyTotal), LabelingFormulaContext.PRECISION);
								}

								if (logger.isTraceEnabled()) {
									logger.trace("Declare ratio for :" + productData.getName() + " " + computedRatio + " total:" + qtyTotal + " qty:"
											+ qty);
								}

							} else if (isLocalSemiFinished) {
								computedRatio = ratio;
							}
						}

						// Recur
						if (!composite.isLeaf()) {

							BigDecimal recurYield = BigDecimal.valueOf(calculatedYield);

							if ((componentYield != null) && (componentYield != 100d)) {
								recurYield = recurYield.multiply(BigDecimal.valueOf(componentYield), LabelingFormulaContext.PRECISION)
										.divide(BigDecimal.valueOf(100d), LabelingFormulaContext.PRECISION);
							}

							if (!isLocalSemiFinished) {
								recurYield = computeSubCompositionYield(productData.getYield(), recurYield, declarationType);
							}

							if (logger.isTraceEnabled()) {
								logger.trace(" -- Recur call " + productData.getName() + " yield " + recurYield + " ratio " + ratio);
								logger.trace(" --- prevCalculatedYield " + calculatedYield + " componentYield " + componentYield);
							}

							visitCompoList(compositeLabeling, composite, labelingFormulaContext, computedRatio,
									recurYield != null ? recurYield.doubleValue() : null, !parent.equals(compositeLabeling));
						}
					}

					// Update parent qty
					if (!(DeclarationType.Declare.equals(declarationType) && aggregateRules.isEmpty() && (isLocalSemiFinished || isMultiLevel))
							&& !DeclarationType.DoNotDetailsAtEnd.equals(declarationType)) {
						appendQtiesToLabeling(parent, qty, qtyWithYield, volume, volumeWithYield, false, true);
					}
				}

				if (logger.isTraceEnabled()) {
					logger.info("#########  End :" + productData.getName());
				}

			}

		}

		if (apply)

		{

			applyReconstitution(labelingFormulaContext, parent);
			applyEvaporation(labelingFormulaContext, parent);

		}
	}

	/**
	 * Tells whether a reconstitutable raw material is reconstituted in a recipe.
	 * <p>
	 * A reconstitutable raw material is always declared by its legal name, so choosing that declaration had no
	 * effect and the reconstitution could not be turned off without duplicating the raw material (#37354). The
	 * declaration requested on the compo line, or by a labeling rule targeting the raw material, now decides: asking
	 * for its legal name keeps the raw material as it is used, and its diluent stays on the label.
	 *
	 * @param requestedDeclarationType the declaration type requested for the raw material, before the overrides of
	 *            the water loss and of the reconstitution
	 * @return false when the legal name of the raw material is requested
	 */
	static boolean isReconstitutionRequested(DeclarationType requestedDeclarationType) {
		return !DeclarationType.DoNotDetails.equals(requestedDeclarationType) && !DeclarationType.DoNotDetailsAtEnd.equals(requestedDeclarationType);
	}

	/**
	 * <p>The yield handed to the components of a semi-finished product the labeling recurs into.</p>
	 *
	 * Declared components are merged into the level above, so they carry the yield inherited from that level on top
	 * of the semi-finished product own one. A detailed semi-finished product is rendered as a bracket that breaks down
	 * its own recipe, while the inherited yield already applies to the semi-finished product itself : handed down as
	 * well, it made the evaporating water inside the bracket absorb the loss of the levels above, the bracket was then
	 * scaled back up to its parent and every other component carried that yield twice (#37613). Its components
	 * therefore only carry its own yield.
	 *
	 * @param productYield the yield of the semi-finished product, null when unknown
	 * @param inheritedYield the yield inherited from the levels above, compo line yield included
	 * @param declarationType the declaration type of the semi-finished product
	 * @return the yield to hand to its components
	 */
	static BigDecimal computeSubCompositionYield(Double productYield, BigDecimal inheritedYield, DeclarationType declarationType) {

		BigDecimal ownYield = BigDecimal.valueOf((productYield != null) && (productYield != 0d) ? productYield : 100d);

		if (DeclarationType.Detail.equals(declarationType) || (inheritedYield == null)) {
			return ownYield;
		}

		return ownYield.multiply(inheritedYield, LabelingFormulaContext.PRECISION).divide(BigDecimal.valueOf(100d), LabelingFormulaContext.PRECISION);
	}

	/**
	 * <p>hasEvaporationData.</p>
	 *
	 * @param productNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a boolean
	 */
	private boolean hasEvaporationData(NodeRef productNodeRef) {
		return EvaporatingFormulationHelper.hasEvaporationData(productNodeRef, nodeService);
	}

	/**
	 * <p>appendQtiesToLabeling.</p>
	 *
	 * @param compositeLabeling a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param qty a {@link java.lang.Double} object
	 * @param qtyWithYield a {@link java.lang.Double} object
	 * @param volume a {@link java.lang.Double} object
	 * @param volumeWithYield a {@link java.lang.Double} object
	 * @param addToQty a boolean
	 * @param addToTotal a boolean
	 */
	private void appendQtiesToLabeling(CompositeLabeling compositeLabeling, Double qty, Double qtyWithYield, Double volume, Double volumeWithYield,
			boolean addToQty, boolean addToTotal) {
		if (addToQty) {
			if ((qty != null) && (compositeLabeling.getQty() != null)) {
				compositeLabeling.setQty(qty + compositeLabeling.getQty());
			} else {
				compositeLabeling.setQty(null);
			}
			if ((qtyWithYield != null) && (compositeLabeling.getQtyWithYield() != null)) {
				compositeLabeling.setQtyWithYield(qtyWithYield + compositeLabeling.getQtyWithYield());
			} else {
				compositeLabeling.setQtyWithYield(null);
			}
			if ((volume != null) && (compositeLabeling.getVolume() != null)) {
				compositeLabeling.setVolume(volume + compositeLabeling.getVolume());
			} else {
				compositeLabeling.setVolume(null);
			}
			if ((volumeWithYield != null) && (compositeLabeling.getVolumeWithYield() != null)) {
				compositeLabeling.setVolumeWithYield(volumeWithYield + compositeLabeling.getVolumeWithYield());
			} else {
				compositeLabeling.setVolumeWithYield(null);
			}
		}

		if (addToTotal) {

			if ((qty != null) && (compositeLabeling.getQtyTotal() != null)) {
				if (logger.isTraceEnabled()) {
					logger.trace("Add to totalQty (" + compositeLabeling.getName() + "): " + qty);
				}
				compositeLabeling.setQtyTotal(compositeLabeling.getQtyTotal() + qty);
			}

			if ((volume != null) && (compositeLabeling.getVolumeTotal() != null)) {
				if (logger.isTraceEnabled()) {
					logger.trace("Add to totalVolume ( " + compositeLabeling.getName() + "): " + +volume);
				}
				compositeLabeling.setVolumeTotal(compositeLabeling.getVolumeTotal() + volume);
			}

			if ((qty != null) && (qtyWithYield != null) && !qty.equals(qtyWithYield) && (compositeLabeling.getEvaporatedQty() != null)) {

				BigDecimal evaporatedQty = BigDecimal.valueOf(qtyWithYield).subtract(BigDecimal.valueOf(qty));
				if (logger.isTraceEnabled()) {
					logger.trace("Add to evaporate qty: " + evaporatedQty.doubleValue());
				}
				compositeLabeling.setEvaporatedQty(evaporatedQty.add(BigDecimal.valueOf(compositeLabeling.getEvaporatedQty())).doubleValue());
			}

			if ((volumeWithYield != null) && (volume != null) && !volume.equals(volumeWithYield)
					&& (compositeLabeling.getEvaporatedVolume() != null)) {

				BigDecimal evaporatedVolume = BigDecimal.valueOf(volumeWithYield).subtract(BigDecimal.valueOf(volume));

				if (logger.isTraceEnabled()) {
					logger.trace("Add to evaporate volume: " + evaporatedVolume);

				}
				compositeLabeling
						.setEvaporatedVolume(evaporatedVolume.add(BigDecimal.valueOf(compositeLabeling.getEvaporatedVolume())).doubleValue());

			}

		}
	}

	/**
	 * <p>fillAllergensAndGeos.</p>
	 *
	 * @param compositeLabeling a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 */
	private void fillAllergensAndGeos(CompositeLabeling compositeLabeling, ProductData productData) {

		for (AllergenListDataItem allergenListDataItem : productData.getAllergenList()) {

			AllergenItem allergen = (AllergenItem) alfrescoRepository.findOne(allergenListDataItem.getAllergen());

			if (Boolean.TRUE.equals(allergenListDataItem.getVoluntary()) && AllergenType.Major.toString().equals(allergen.getAllergenType())) {
				compositeLabeling.getAllergens().add(allergenListDataItem.getAllergen());
			}
		}

		if (productData.getGeoOrigins() != null) {
			addGeo(compositeLabeling, productData.getGeoOrigins(), PlaceOfActivityTypeCode.LAST_PROCESSING);
		}

	}

	/**
	 * <p>getName.</p>
	 *
	 * @param component a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @return a {@link java.lang.String} object
	 */
	private String getName(CompositeLabeling component) {
		if (component instanceof IngItem ingItem) {
			return ingItem.getCharactName();
		}
		return component.getName();
	}

	/**
	 * <p>mergeEvaporatedItem.</p>
	 *
	 * @param evaporatedDataItems a {@link java.util.Set} object
	 * @param evaporatedDataItem a {@link fr.becpg.repo.product.formulation.labeling.EvaporatedDataItem} object
	 */
	private void mergeEvaporatedItem(Set<EvaporatedDataItem> evaporatedDataItems, EvaporatedDataItem evaporatedDataItem) {

		EvaporatedDataItem existingItem = evaporatedDataItems.stream()
				.filter(item -> (item.getProductNodeRef() != null) && item.getProductNodeRef().equals(evaporatedDataItem.getProductNodeRef()))
				.findFirst().orElse(null);

		if (existingItem != null) {
			if ((existingItem.getMaxEvaporableQty() != null) && (evaporatedDataItem.getMaxEvaporableQty() != null)) {
				existingItem.setMaxEvaporableQty(existingItem.getMaxEvaporableQty() + evaporatedDataItem.getMaxEvaporableQty());
			} else {
				existingItem.setMaxEvaporableQty(null);
			}

			if ((existingItem.getMaxEvaporableVolume() != null) && (evaporatedDataItem.getMaxEvaporableVolume() != null)) {
				existingItem.setMaxEvaporableVolume(existingItem.getMaxEvaporableVolume() + evaporatedDataItem.getMaxEvaporableVolume());
			} else {
				existingItem.setMaxEvaporableVolume(null);
			}
		} else {
			evaporatedDataItems.add(evaporatedDataItem);
		}
	}

	/**
	 * Applies the water lost by the yield of a labeling level on its evaporating components and ingredients.
	 * <p>
	 * Ingredients evaporating at 100 % lose their water first, the rest is shared proportionally to the water
	 * each one can lose. The sub-ingredients of a composite ingredient without evaporation rate evaporate as the
	 * level ingredients do, and their composite loses the same water, so the label matches the ingredient list
	 * (see #34702). The rates below a composite carrying its own rate are ignored.
	 *
	 * @param labelingFormulaContext the labeling context
	 * @param parent the labeling level
	 */
	private void applyEvaporation(LabelingFormulaContext labelingFormulaContext, CompositeLabeling parent) {

		List<LabelingEvaporationTarget> targets = collectEvaporationTargets(parent);

		if (!targets.isEmpty()) {

			if (logger.isTraceEnabled()) {
				logger.trace("Before applyEvaporation \n" + parent.toString());
				logger.trace("- QTY to evaporate: " + parent.getEvaporatedQty());
				logger.trace("- VOL to evaporate: " + parent.getEvaporatedVolume());
			}

			boolean doNotPropagateYield = labelingFormulaContext.isDoNotPropagateYield();
			List<LabelingEvaporationTarget> fullEvaporationTargets = targets.stream().filter(LabelingEvaporationTarget::evaporatesFully).toList();
			List<LabelingEvaporationTarget> remainingTargets = targets.stream().filter(target -> !target.evaporatesFully()).toList();

			processEvaporation(parent, fullEvaporationTargets, doNotPropagateYield);
			processEvaporation(parent, remainingTargets, doNotPropagateYield);

			if ((parent.getEvaporatedQty() > 0) && !fullEvaporationTargets.isEmpty() && !doNotPropagateYield) {
				if (logger.isTraceEnabled()) {
					logger.trace("- STILL REMAINING evaporation: " + parent.getEvaporatedQty());
				}
				LabelingEvaporationTarget firstTarget = fullEvaporationTargets.get(0);
				if (firstTarget.node() != null) {
					firstTarget.evaporate(parent.getEvaporatedQty(), parent.getEvaporatedVolume());
				}
			}
		}
	}

	/**
	 * Collects the evaporating items of a labeling level: its own components and ingredients, and the
	 * sub-ingredients of its composite ingredients without evaporation rate.
	 *
	 * @param parent the labeling level
	 * @return the evaporation targets
	 */
	private List<LabelingEvaporationTarget> collectEvaporationTargets(CompositeLabeling parent) {
		List<LabelingEvaporationTarget> targets = parent.getEvaporatedDataItems().stream()
				.map(evaporatedDataItem -> new LabelingEvaporationTarget(evaporatedDataItem, parent.get(evaporatedDataItem.getProductNodeRef()), List.of()))
				.collect(Collectors.toCollection(ArrayList::new));
		for (CompositeLabeling component : parent.getIngList().values()) {
			collectSubIngredientEvaporationTargets(component, List.of(), targets);
		}
		return targets;
	}

	/**
	 * Collects the evaporating sub-ingredients of a composite ingredient without evaporation rate, recursively.
	 *
	 * @param composite the composite ingredient
	 * @param ancestors the composite ingredients above it, within the labeling level
	 * @param targets the targets to fill
	 */
	private void collectSubIngredientEvaporationTargets(CompositeLabeling composite, List<CompositeLabeling> ancestors,
			List<LabelingEvaporationTarget> targets) {
		if (!(composite instanceof IngItem) || (composite.getNodeRef() == null) || hasEvaporationData(composite.getNodeRef())) {
			return;
		}
		List<CompositeLabeling> chain = new ArrayList<>(ancestors);
		chain.add(composite);
		for (EvaporatedDataItem evaporatedDataItem : composite.getEvaporatedDataItems()) {
			if (evaporatedDataItem.isHeldByParent()) {
				targets.add(new LabelingEvaporationTarget(evaporatedDataItem, composite, ancestors));
			} else {
				targets.add(new LabelingEvaporationTarget(evaporatedDataItem, composite.get(evaporatedDataItem.getProductNodeRef()), chain));
			}
		}
		for (CompositeLabeling subIng : composite.getIngList().values()) {
			collectSubIngredientEvaporationTargets(subIng, chain, targets);
		}
	}

	/**
	 * Shares the remaining water loss of a labeling level over evaporation targets, proportionally to the water
	 * each one can lose.
	 *
	 * @param parent the labeling level
	 * @param targets the evaporation targets
	 * @param doNotPropagateYield true when the loss is limited to the evaporable quantities of the components
	 */
	private void processEvaporation(CompositeLabeling parent, List<LabelingEvaporationTarget> targets, boolean doNotPropagateYield) {
		if ((parent.getEvaporatedQty() == null) || (parent.getEvaporatedQty() <= 0d)) {
			return;
		}

		boolean hasVolumeToEvaporate = (parent.getEvaporatedVolume() != null) && (parent.getEvaporatedVolume() > 0d);
		double evaporatingQty = parent.getEvaporatedQty();
		double evaporatingVolume = orZero(parent.getEvaporatedVolume());
		double totalAvailableQty = 0d;
		double totalAvailableVolume = 0d;

		for (LabelingEvaporationTarget target : targets) {
			if (target.node() == null) {
				if (logger.isDebugEnabled()) {
					logger.debug("Take in account evaporation in Do Not declare");
				}
				double hiddenQty = Math.min(Math.max(evaporatingQty, 0d), orZero(target.item().getMaxEvaporableQty()));
				double hiddenVolume = Math.min(Math.max(evaporatingVolume, 0d), orZero(target.item().getMaxEvaporableVolume()));
				target.evaporateAncestors(hiddenQty, hiddenVolume);
				evaporatingQty -= hiddenQty;
				evaporatingVolume -= hiddenVolume;
			} else {
				totalAvailableQty += orZero(target.availableQty(doNotPropagateYield));
				totalAvailableVolume += orZero(target.availableVolume(doNotPropagateYield));
			}
		}

		double evaporatingQtyAtStart = evaporatingQty;
		double evaporatingVolumeAtStart = evaporatingVolume;

		for (LabelingEvaporationTarget target : targets) {
			if (target.node() != null) {
				double evaporatedQty = shareEvaporation(evaporatingQtyAtStart, target.availableQty(doNotPropagateYield), totalAvailableQty);
				double evaporatedVolume = hasVolumeToEvaporate
						? shareEvaporation(evaporatingVolumeAtStart, target.availableVolume(doNotPropagateYield), totalAvailableVolume)
						: 0d;
				target.evaporate(evaporatedQty, evaporatedVolume);
				if (logger.isDebugEnabled()) {
					logger.debug("Apply evaporation qty " + evaporatedQty + " on " + getName(target.node()) + " - remaining: "
							+ target.node().getQtyWithYield());
				}
				evaporatingQty -= evaporatedQty;
				evaporatingVolume -= evaporatedVolume;
			}
		}

		parent.setEvaporatedQty(evaporatingQty);
		if (parent.getEvaporatedVolume() != null) {
			parent.setEvaporatedVolume(evaporatingVolume);
		}
	}

	private static double shareEvaporation(double evaporatingQty, Double availableQty, double totalAvailableQty) {
		if ((availableQty == null) || (availableQty <= 0d) || (totalAvailableQty <= 0d)) {
			return 0d;
		}
		return FormulationHelper.calculateProportionalEvaporation(evaporatingQty, availableQty, totalAvailableQty);
	}

	private static double orZero(Double value) {
		return value != null ? value : 0d;
	}

	/**
	 * An evaporating item of a labeling level: the label node losing the water, null when the item is not
	 * declared, and the composite ingredients holding it, which lose the same water.
	 *
	 * @param item the evaporation data of the item
	 * @param node the label node losing the water
	 * @param ancestors the composite ingredients holding the node within the labeling level
	 */
	private record LabelingEvaporationTarget(EvaporatedDataItem item, CompositeLabeling node, List<CompositeLabeling> ancestors) {

		boolean evaporatesFully() {
			return (item.getRate() != null) && (item.getRate() == 100d);
		}

		Double availableQty(boolean doNotPropagateYield) {
			if (item.isHeldByParent()) {
				return item.getMaxEvaporableQty();
			}
			return available(node.getQtyWithYield(), item.getMaxEvaporableQty(), doNotPropagateYield);
		}

		Double availableVolume(boolean doNotPropagateYield) {
			if (item.isHeldByParent()) {
				return item.getMaxEvaporableVolume();
			}
			return available(node.getVolumeWithYield(), item.getMaxEvaporableVolume(), doNotPropagateYield);
		}

		private Double available(Double withYield, Double maxEvaporable, boolean doNotPropagateYield) {
			double rate = item.getRate() != null ? item.getRate() : 100d;
			if ((rate <= 0d) || (withYield == null) || (withYield <= 0d)) {
				return null;
			}
			double availableQty = (withYield * rate) / 100d;
			return doNotPropagateYield && (maxEvaporable != null) ? Math.min(availableQty, maxEvaporable) : availableQty;
		}

		void evaporate(Double evaporatedQty, Double evaporatedVolume) {
			subtract(node, evaporatedQty, evaporatedVolume);
			evaporateAncestors(evaporatedQty, evaporatedVolume);
		}

		void evaporateAncestors(Double evaporatedQty, Double evaporatedVolume) {
			for (CompositeLabeling ancestor : ancestors) {
				subtract(ancestor, evaporatedQty, evaporatedVolume);
			}
		}

		private static void subtract(CompositeLabeling labeling, Double evaporatedQty, Double evaporatedVolume) {
			if ((labeling.getQtyWithYield() != null) && (evaporatedQty != null)) {
				labeling.setQtyWithYield(labeling.getQtyWithYield() - evaporatedQty);
			}
			if ((labeling.getVolumeWithYield() != null) && (evaporatedVolume != null)) {
				labeling.setVolumeWithYield(labeling.getVolumeWithYield() - evaporatedVolume);
			}
		}
	}

	/**
	 * <p>applyReconstitution.</p>
	 *
	 * @param context a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext} object
	 * @param parent a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 */
	private void applyReconstitution(LabelingFormulaContext context, CompositeLabeling parent) {

		if (!parent.getReconstituableDataItems().isEmpty()) {
			if (logger.isTraceEnabled()) {
				logger.trace(" Before reconstitution \n " + parent.toString());
			}

			parent.getReconstituableDataItems().stream().sorted((e1, e2) -> Integer.compare(e2.getPriority(), e1.getPriority()))
					.forEach(reconstituableData -> {

						CompositeLabeling productLabelItem = parent.get(reconstituableData.getProductNodeRef());
						if ((productLabelItem != null) && (productLabelItem.getQty() != null)) {

							CompositeLabeling ingLabelItem = parent.get(reconstituableData.getDiluentIngNodeRef());

							if ((ingLabelItem != null) && (ingLabelItem.getQty() != null) && (reconstituableData.getRate() != 0d)
									&& (productLabelItem.getQty() > 0d)) {

								BigDecimal rate = BigDecimal.valueOf(reconstituableData.getRate());

								BigDecimal productQty = BigDecimal.valueOf(productLabelItem.getQty());
								BigDecimal ingQty = BigDecimal.valueOf(ingLabelItem.getQty());
								BigDecimal diluentQty = productQty.multiply(rate, LabelingFormulaContext.PRECISION).subtract(productQty);
								BigDecimal realDiluentQty = ingQty.min(diluentQty);
								BigDecimal realDiluentQtyRatio = (diluentQty.compareTo(BigDecimal.ZERO) == 0) ? (BigDecimal.valueOf(1d))
										: realDiluentQty.divide(diluentQty, LabelingFormulaContext.PRECISION);
								BigDecimal realQty = realDiluentQty.add(productQty.multiply(realDiluentQtyRatio, LabelingFormulaContext.PRECISION))
										.divide(rate, LabelingFormulaContext.PRECISION);
								ingLabelItem.setQty(ingQty.subtract(realDiluentQty).doubleValue());
								productLabelItem.setQty(productQty.subtract(realQty).doubleValue());

								BigDecimal productQtyWithYield = BigDecimal.valueOf(productLabelItem.getQtyWithYield());
								BigDecimal ingQtyWithYield = BigDecimal.valueOf(ingLabelItem.getQtyWithYield());
								BigDecimal diluentQtyWithYield = productQtyWithYield.multiply(rate, LabelingFormulaContext.PRECISION)
										.subtract(productQtyWithYield);
								BigDecimal realDiluentQtyWithYield = ingQtyWithYield.min(diluentQtyWithYield);
								BigDecimal realDiluentQtyRatioWithYield = (diluentQtyWithYield.compareTo(BigDecimal.ZERO) == 0)
										? (BigDecimal.valueOf(1d))
										: realDiluentQtyWithYield.divide(diluentQtyWithYield, LabelingFormulaContext.PRECISION);
								BigDecimal realQtyWithYield = realDiluentQtyWithYield
										.add(productQtyWithYield.multiply(realDiluentQtyRatioWithYield, LabelingFormulaContext.PRECISION))
										.divide(rate, LabelingFormulaContext.PRECISION);
								ingLabelItem.setQtyWithYield(ingQtyWithYield.subtract(realDiluentQtyWithYield).doubleValue());
								productLabelItem.setQtyWithYield(productQtyWithYield.subtract(realQtyWithYield).doubleValue());

								BigDecimal ingVol = BigDecimal.valueOf(ingLabelItem.getVolume());
								BigDecimal productVol = BigDecimal.valueOf(productLabelItem.getVolume());
								BigDecimal diluentVolume = rate.multiply(productVol, LabelingFormulaContext.PRECISION).subtract(productVol);
								BigDecimal readlDiluentvolume = ingVol.min(diluentVolume);
								BigDecimal readlDiluentvolumeRatio = (diluentVolume.compareTo(BigDecimal.ZERO) == 0) ? (BigDecimal.valueOf(1d))
										: readlDiluentvolume.divide(diluentVolume, LabelingFormulaContext.PRECISION);
								BigDecimal realVol = readlDiluentvolume
										.add(productVol.multiply(readlDiluentvolumeRatio, LabelingFormulaContext.PRECISION))
										.divide(rate, LabelingFormulaContext.PRECISION);
								ingLabelItem.setVolume(ingVol.subtract(readlDiluentvolume).doubleValue());
								productLabelItem.setVolume(productVol.subtract(realVol).doubleValue());

								BigDecimal ingVolWithYield = BigDecimal.valueOf(ingLabelItem.getVolume());
								BigDecimal productVolWithYield = BigDecimal.valueOf(productLabelItem.getVolume());
								BigDecimal diluentVolumeWithYield = rate.multiply(productVolWithYield, LabelingFormulaContext.PRECISION)
										.subtract(productVolWithYield);
								BigDecimal readlDiluentvolumeWithYield = ingVol.min(diluentVolumeWithYield);
								BigDecimal readlDiluentvolumeRatioWithYield = (diluentVolumeWithYield.compareTo(BigDecimal.ZERO) == 0)
										? (BigDecimal.valueOf(1d))
										: readlDiluentvolumeWithYield.divide(diluentVolumeWithYield, LabelingFormulaContext.PRECISION);
								BigDecimal realVolWithYield = readlDiluentvolumeWithYield
										.add(productVolWithYield.multiply(readlDiluentvolumeRatioWithYield, LabelingFormulaContext.PRECISION))
										.divide(rate, LabelingFormulaContext.PRECISION);
								ingLabelItem.setVolumeWithYield(ingVolWithYield.subtract(readlDiluentvolumeWithYield).doubleValue());
								productLabelItem.setVolumeWithYield(productVolWithYield.subtract(realVolWithYield).doubleValue());

								IngItem targetLabelItem = (IngItem) parent.get(reconstituableData.getTargetIngNodeRef());
								if (targetLabelItem == null) {
									targetLabelItem = new IngItem((IngItem) alfrescoRepository.findOne(reconstituableData.getTargetIngNodeRef()));
									targetLabelItem.setQty(0d);
									targetLabelItem.setVolume(0d);
									targetLabelItem.setQtyWithYield(0d);
									targetLabelItem.setVolumeWithYield(0d);
									parent.add(targetLabelItem);
								}

								targetLabelItem.setQty(BigDecimal.valueOf(targetLabelItem.getQty()).add(realQty).add(realDiluentQty).doubleValue());
								targetLabelItem.setVolume(
										BigDecimal.valueOf(targetLabelItem.getVolume()).add(realVol).add(readlDiluentvolume).doubleValue());
								targetLabelItem.setQtyWithYield(BigDecimal.valueOf(targetLabelItem.getQtyWithYield()).add(realQtyWithYield)
										.add(realDiluentQtyWithYield).doubleValue());
								targetLabelItem.setVolumeWithYield(BigDecimal.valueOf(targetLabelItem.getVolumeWithYield()).add(realVolWithYield)
										.add(readlDiluentvolumeWithYield).doubleValue());
								
								copyAttributes(targetLabelItem, productLabelItem);
								copyAttributes(targetLabelItem, ingLabelItem);

								if (logger.isTraceEnabled()) {
									logger.trace("Applying reconstitution:" + getName(productLabelItem) + " with " + getName(ingLabelItem) + " to "
											+ getName(targetLabelItem));
									logger.trace(" - rate: " + reconstituableData.getRate());
									logger.trace(" - diluentQty: " + diluentQty.doubleValue());
									logger.trace(" - realDiluentQty: " + realDiluentQty.doubleValue());
									logger.trace(" - realDiluentQtyRatio: " + realDiluentQtyRatio.doubleValue());
									logger.trace(" - realQty: " + realQty.doubleValue());
									logger.trace(" - diluent quantity: " + ingLabelItem.getQty());
									logger.trace(" - orig quantity: " + productLabelItem.getQty());
									logger.trace(" - new quantity: " + targetLabelItem.getQty());
								}

								if (targetLabelItem.getQty() < context.getQtyPrecisionThreshold()) {
									parent.getIngList().remove(targetLabelItem.getNodeRef());
								}

								if (productLabelItem.getQty() < context.getQtyPrecisionThreshold()) {
									parent.getIngList().remove(productLabelItem.getNodeRef());
								}

								if (ingLabelItem.getQty() < context.getQtyPrecisionThreshold()) {
									parent.getIngList().remove(ingLabelItem.getNodeRef());
								}

							}
						} else {
							logger.warn("No productLabelItem found for reconstituable: " + reconstituableData.toString());
						}
					});
		}

	}

	/**
	 * <p>getAggregateRules.</p>
	 *
	 * @param component a {@link fr.becpg.repo.data.hierarchicalList.Composite} object
	 * @param brothers a {@link java.util.List} object
	 * @param labelingFormulaContext a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext} object
	 * @return a {@link java.util.List} object
	 */
	@Nonnull
	private List<AggregateRule> getAggregateRules(Composite<CompoListDataItem> component, List<Composite<CompoListDataItem>> brothers,
			LabelingFormulaContext labelingFormulaContext) {
		if (labelingFormulaContext.getAggregateRules().containsKey(component.getData().getProduct())) {
			return labelingFormulaContext.getAggregateRules().get(component.getData().getProduct()).stream()
					.filter(r -> r.matchAll(brothers) && !LabelingRuleType.Type.equals(r.getLabelingRuleType())).toList();
		}
		return Collections.emptyList();
	}

	/**
	 * <p>visitIngList.</p>
	 *
	 * @param parent a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param product a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param compositeIngList a {@link fr.becpg.repo.data.hierarchicalList.Composite} object
	 * @param omitQtyPerc a {@link java.lang.Double} object
	 * @param qty a {@link java.lang.Double} object
	 * @param volume a {@link java.lang.Double} object
	 * @param qtyWithYield a {@link java.lang.Double} object
	 * @param volumeWithYield a {@link java.lang.Double} object
	 * @param labelingFormulaContext a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext} object
	 * @param compoListDataItem a {@link fr.becpg.repo.product.data.productList.CompoListDataItem} object
	 * @param errors a {@link java.util.Map} object
	 * @param calculatedYield a {@link java.lang.Double} object
	 * @return a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 */
	private CompositeLabeling visitIngList(CompositeLabeling parent, ProductData product, Composite<IngListDataItem> compositeIngList,
			Double omitQtyPerc, Double qty, Double volume, Double qtyWithYield, Double volumeWithYield, LabelingFormulaContext labelingFormulaContext,
			CompoListDataItem compoListDataItem, Map<String, RequirementListDataItem> errors, Double calculatedYield) {

		boolean applyThreshold = false;
		if (nodeService.hasAspect(product.getNodeRef(), PLMModel.ASPECT_WATER)
				|| (nodeService.hasAspect(product.getNodeRef(), PLMModel.ASPECT_EVAPORABLE)
						&& (nodeService.getProperty(product.getNodeRef(), PLMModel.PROP_EVAPORATED_RATE) != null))) {
			applyThreshold = true;
		}

		List<Composite<IngListDataItem>> toAddIngListItem = new ArrayList<>();

		// Only first level of subIng
		if (omitQtyPerc == null) {
			omitQtyPerc = 0d;
		}

		for (Composite<IngListDataItem> ingListItem : compositeIngList.getChildren()) {

			DeclarationType ingDeclarationType = getDeclarationType(compoListDataItem, ingListItem.getData(), labelingFormulaContext);

			if (!DeclarationType.Omit.equals(ingDeclarationType)) {
				toAddIngListItem.add(ingListItem);
			} else if (DeclarationType.Omit.equals(ingDeclarationType) && !DeclarationType.Omit.equals(ingListItem.getData().getDeclType())) {
				Double qtyPerc = ingListItem.getData().getQtyPerc();
				if (qtyPerc != null) {

					if (logger.isTraceEnabled()) {
						logger.trace("Removing ingredient " + ingListItem.getData().getName() + " qtyPerc " + qtyPerc);
					}

					omitQtyPerc += qtyPerc;
				}
			}
		}

		if (!toAddIngListItem.isEmpty()) {
			omitQtyPerc /= toAddIngListItem.size();
		}

		for (Composite<IngListDataItem> ingListItem : toAddIngListItem) {

			DeclarationType ingDeclarationType = getDeclarationType(compoListDataItem, ingListItem.getData(), labelingFormulaContext);

			if (DeclarationType.Declare.equals(ingDeclarationType) && !ingListItem.isLeaf()
					&& hasVisibleSubIng(compoListDataItem, ingListItem, labelingFormulaContext)) {
				logger.debug("Declaring ingredient: ");
				visitIngList(parent, product, ingListItem, omitQtyPerc, qty, volume, qtyWithYield, volumeWithYield, labelingFormulaContext,
						compoListDataItem, errors, calculatedYield);
			} else {

				if (DeclarationType.Declare.equals(ingDeclarationType)) {
					ingDeclarationType = DeclarationType.DoNotDetails;
				}

				NodeRef ingNodeRef = ingListItem.getData().getIng();
				IngTypeItem overrideIngType = resolveLabelingIngType(compoListDataItem, ingListItem.getData());
				NodeRef ingMapKey = overrideIngType != null && overrideIngType.getNodeRef() != null
						? buildTypedIngKey(ingNodeRef, overrideIngType.getNodeRef())
						: ingNodeRef;
				IngItem ingLabelItem = (IngItem) parent.get(ingMapKey);
				boolean isNew = true;

				if (ingLabelItem == null) {
					ingLabelItem = new IngItem((IngItem) alfrescoRepository.findOne(ingNodeRef));
					if (overrideIngType != null) {
						ingLabelItem.setIngType(overrideIngType);
					}
					ingLabelItem.getPluralParents().add(ingListItem.getData().getNodeRef());
					ingLabelItem.setDeclarationType(ingDeclarationType);

					if (!DeclarationType.DoNotDeclare.equals(ingDeclarationType)) {

						if (logger.isTraceEnabled()) {
							logger.trace("- Add new ing " + getName(ingLabelItem) + " to current Label " + getName(parent));
						}
						parent.add(ingMapKey, ingLabelItem);
					}

					if (applyThreshold) {
						labelingFormulaContext.getToApplyThresholdItems().add(ingNodeRef);
					}

				} else if (!DeclarationType.DoNotDeclare.equals(ingDeclarationType)) {
					if (logger.isTraceEnabled()) {
						logger.trace("- Update ing value: " + ingLabelItem.getLegalName(I18NUtil.getContentLocaleLang()));
					}
					isNew = false;
					if (!ingLabelItem.getPluralParents().contains(ingListItem.getData().getNodeRef())) {
						ingLabelItem.getPluralParents().add(ingListItem.getData().getNodeRef());
						ingLabelItem.setPlural(true);
					}
				}

				if (hasEvaporationData(ingNodeRef) && (calculatedYield != null) && (calculatedYield != 100d)) {

					Double evaporateRate = EvaporatingFormulationHelper.getEvaporateRate(ingNodeRef, nodeService);
					Double ingQtyPerc = ingListItem.getData().getQtyPerc();
					Double maxEvaporableQty = EvaporatingFormulationHelper
							.calculateMaxEvaporableQty(ingQtyPerc != null ? percentageOf(qtyWithYield, ingQtyPerc) : qtyWithYield, evaporateRate);
					Double maxEvaporableVolume = EvaporatingFormulationHelper.calculateMaxEvaporableVolume(
							ingQtyPerc != null ? percentageOf(volumeWithYield, ingQtyPerc) : volumeWithYield, evaporateRate);

					if (logger.isTraceEnabled()) {
						logger.trace("Detected evaporated ings (" + ingLabelItem.getLegalName(I18NUtil.getContentLocaleLang()) + "), rate: "
								+ evaporateRate + ", qtyWithYield :" + qtyWithYield + ", maxEvaporableQty :" + maxEvaporableQty);
					}

					mergeEvaporatedItem(parent.getEvaporatedDataItems(),
							new EvaporatedDataItem(ingNodeRef, evaporateRate, maxEvaporableQty, maxEvaporableVolume));

					labelingFormulaContext.getToApplyThresholdItems().add(ingNodeRef);

				}

				Double ingListReconstitutionRate = ingListItem.getData().getReconstitutionRate();
				if ((ingListReconstitutionRate != null) && (ingListItem.getData().getAspects() != null)
						&& ingListItem.getData().getAspects().contains(PLMModel.ASPECT_RECONSTITUTABLE) && (qty != null) && (qty > 0d)) {
					NodeRef diluentNodeRef = ingListItem.getData().getDiluentRef();
					NodeRef targetNodeRef = ingListItem.getData().getTargetReconstitutionRef();
					if ((diluentNodeRef != null) && (targetNodeRef != null)) {
						if (logger.isTraceEnabled()) {
							logger.trace("Found ingList reconstitution rate for " + ingLabelItem.getLegalName(I18NUtil.getContentLocaleLang())
									+ " (" + ingListReconstitutionRate + ")");
						}
						parent.getReconstituableDataItems().add(new ReconstituableDataItem(ingNodeRef, ingListReconstitutionRate,
								ingListItem.getData().getReconstitutionPriority(), diluentNodeRef, targetNodeRef));
						labelingFormulaContext.getToApplyThresholdItems().add(diluentNodeRef);
						labelingFormulaContext.getToApplyThresholdItems().add(targetNodeRef);
					} else {
						logger.warn("Diluent or Target ing is null for ingList item: " + ingLabelItem.getLegalName(I18NUtil.getContentLocaleLang()));
					}
				}

				if (!DeclarationType.DoNotDeclare.equals(ingDeclarationType)) {

					if (product.getAllergenList() != null) {
						for (AllergenListDataItem allergenListDataItem : product.getAllergenList()) {
							if (Boolean.TRUE.equals(allergenListDataItem.getVoluntary())
									&& (allergenListDataItem.getVoluntarySources().contains(ingNodeRef)
											|| (DeclarationType.DoNotDetails.equals(ingDeclarationType)
													&& allergenMatchSubIngs(allergenListDataItem.getVoluntarySources(), ingListItem)))) {
								AllergenItem allergen = (AllergenItem) alfrescoRepository.findOne(allergenListDataItem.getAllergen());
								if (AllergenType.Major.toString().equals(allergen.getAllergenType())) {
									ingLabelItem.getAllergens().add(allergenListDataItem.getAllergen());
								}
							}
						}
					}

					boolean hasGeoTransfo = false;
					if ((ingListItem.getData().getGeoTransfo() != null) && !ingListItem.getData().getGeoTransfo().isEmpty()) {
						hasGeoTransfo = addGeo(ingLabelItem, ingListItem.getData().getGeoTransfo(), PlaceOfActivityTypeCode.LAST_PROCESSING);
					}

					if (ingListItem.getData().getGeoOrigin() != null) {
						addGeo(ingLabelItem, ingListItem.getData().getGeoOrigin(), PlaceOfActivityTypeCode.EMPTY);
						if (!hasGeoTransfo) {
							addGeo(ingLabelItem, ingListItem.getData().getGeoOrigin(), PlaceOfActivityTypeCode.LAST_PROCESSING);
						}
					}

					if (ingListItem.getData().getBioOrigin() != null) {
						ingLabelItem.getBioOrigins().addAll(ingListItem.getData().getBioOrigin());
					}

					if (ingListItem.getData().getComments() != null) {
						ingLabelItem.setAdditionalInformation(ingListItem.getData().getComments());
					}

					ingLabelItem.getFootNotes().addAll(extractFootNotes(compoListDataItem, ingListItem.getData(), labelingFormulaContext));

					Double qtyPerc = ingListItem.getData().getQtyPerc();

					if (qtyPerc == null) {

						String message = I18NUtil.getMessage(NULL_ING_ERROR, getName(ingLabelItem));
						RequirementListDataItem error = errors.get(message);
						if (error != null) {
							error.addSource(product.getNodeRef());
						} else {
							if (logger.isDebugEnabled()) {
								logger.debug("Store error for future qtyPerc is null " + getName(ingLabelItem));
							}
							error = createError(ingLabelItem, product.getNodeRef());
							errors.put(message, error);
						}
						if ((ingLabelItem.getQty() != null) && !isNew) {
							if (logger.isDebugEnabled()) {
								logger.debug("Adding aggregate error " + error.toString());
							}
							labelingFormulaContext.getErrors().add(error);
						}

						ingLabelItem.setQties(null);
						ingLabelItem.setQtyTotal(null);
						ingLabelItem.setVolumeTotal(null);
					} else {

						qtyPerc += omitQtyPerc;

						updateIfNotNull(ingLabelItem.getQty(), qty, qtyPerc, ingLabelItem::setQty, "qty");
						updateIfNotNull(ingLabelItem.getVolume(), volume, qtyPerc, ingLabelItem::setVolume, "volume");

						if ((ingLabelItem.getQty() != null) && (qty != null)) {
							ingLabelItem.setQtyTotal(ingLabelItem.getQty());
						}
						if ((ingLabelItem.getVolume() != null) && (volume != null)) {
							ingLabelItem.setVolumeTotal(ingLabelItem.getVolume());
						}

						updateIfNotNull(ingLabelItem.getQtyWithYield(), qtyWithYield, qtyPerc, ingLabelItem::setQtyWithYield, "qtyWithYield");
						updateIfNotNull(ingLabelItem.getVolumeWithYield(), volumeWithYield, qtyPerc, ingLabelItem::setVolumeWithYield,
								"volumeWithYield");

						if ((ingLabelItem.getQty() == null) && (qty == null)) {

							String message = I18NUtil.getMessage(NULL_ING_ERROR, getName(ingLabelItem));
							RequirementListDataItem error = errors.get(message);
							if (error != null) {
								if ((qty == null) && !error.getSources().contains(product.getNodeRef())) {
									error.getSources().add(product.getNodeRef());
								}
								if (!Objects.equals(ingLabelItem.getQty(), qty)) {
									if (logger.isDebugEnabled()) {
										logger.debug("Adding aggregate error " + error.toString());
									}
									labelingFormulaContext.getErrors().add(error);
								}
							} else {
								if (logger.isDebugEnabled()) {
									logger.debug("Store error for future");
								}
								errors.put(message, createError(ingLabelItem, product.getNodeRef()));
							}

							if (qty == null) {
								ingLabelItem.setQties(null);
								ingLabelItem.setQtyTotal(null);
								ingLabelItem.setVolumeTotal(null);
							}
						}
					}
				}

				// Sub ings
				if (!ingListItem.isLeaf() && !DeclarationType.DoNotDeclare.equals(ingDeclarationType)
						&& !DeclarationType.DoNotDetails.equals(ingDeclarationType)) {
					if (logger.isTraceEnabled()) {
						logger.trace(" -- Adding subings " + ingListItem.getChildren().size() + " to current " + ingLabelItem.getIngList().size());
					}

					visitIngList(ingLabelItem, product, ingListItem, omitQtyPerc, qty, volume, qtyWithYield, volumeWithYield, labelingFormulaContext,
							compoListDataItem, errors, calculatedYield);

				} else if (!ingListItem.isLeaf() && DeclarationType.DoNotDetails.equals(ingDeclarationType) && (calculatedYield != null)
						&& (calculatedYield != 100d) && !hasEvaporationData(ingNodeRef)) {
					registerHiddenSubIngredientsEvaporation(ingLabelItem, ingListItem, qtyWithYield, volumeWithYield);
				}

			}
		}

		return parent;
	}

	/**
	 * Returns the ingredient list of a component with the percentages of its sub-ingredients expressed in percent of
	 * the component, as the ingredient list formulation reads them.
	 * <p>
	 * Sub-ingredients entered by hand are percentages of their parent ingredient. Reading them as percentages of the
	 * component made their evaporation and the loss taken off their parent use another unit than the other
	 * ingredients of the level (see #34702).
	 *
	 * @param productData the component
	 * @return the ingredient list with absolute sub-ingredient percentages
	 */
	private List<IngListDataItem> getAbsoluteIngList(ProductData productData) {
		if (productData.hasCompoListEl()) {
			return productData.getIngList();
		}
		return IngListHelper.scaleRelativeDepthChildren(productData.getIngList());
	}

	/**
	 * Registers on a composite ingredient shown without its sub-ingredients the evaporation of those
	 * sub-ingredients.
	 * <p>
	 * A composite ingredient without evaporation rate loses the water of its evaporating sub-ingredients, as the
	 * ingredient list computes it (see #34702). Its sub-ingredients are not on the label, so the composite carries
	 * their loss, limited to what they can lose themselves. A sub-ingredient carrying a rate supersedes the rates
	 * below it.
	 *
	 * @param ingLabelItem the composite ingredient on the label
	 * @param compositeIngList the composite ingredient in the ingredient list of the component
	 * @param qtyWithYield the quantity with yield of the component
	 * @param volumeWithYield the volume with yield of the component
	 */
	private void registerHiddenSubIngredientsEvaporation(CompositeLabeling ingLabelItem, Composite<IngListDataItem> compositeIngList,
			Double qtyWithYield, Double volumeWithYield) {
		for (Composite<IngListDataItem> subIng : compositeIngList.getChildren()) {
			NodeRef subIngNodeRef = subIng.getData().getIng();
			Double qtyPerc = subIng.getData().getQtyPerc();
			if ((subIngNodeRef == null) || (qtyPerc == null)) {
				continue;
			}
			if (hasEvaporationData(subIngNodeRef)) {
				Double evaporateRate = EvaporatingFormulationHelper.getEvaporateRate(subIngNodeRef, nodeService);
				EvaporatedDataItem evaporatedDataItem = new EvaporatedDataItem(subIngNodeRef, evaporateRate,
						EvaporatingFormulationHelper.calculateMaxEvaporableQty(percentageOf(qtyWithYield, qtyPerc), evaporateRate),
						EvaporatingFormulationHelper.calculateMaxEvaporableVolume(percentageOf(volumeWithYield, qtyPerc), evaporateRate));
				evaporatedDataItem.setHeldByParent(true);
				mergeEvaporatedItem(ingLabelItem.getEvaporatedDataItems(), evaporatedDataItem);
			} else if (!subIng.isLeaf()) {
				registerHiddenSubIngredientsEvaporation(ingLabelItem, subIng, qtyWithYield, volumeWithYield);
			}
		}
	}

	private static Double percentageOf(Double value, Double perc) {
		return value != null ? (value * perc) / 100d : null;
	}

	/**
	 * <p>updateIfNotNull.</p>
	 *
	 * @param oldValue a {@link java.lang.Double} object
	 * @param newValue a {@link java.lang.Double} object
	 * @param qtyPerc a {@link java.lang.Double} object
	 * @param updateFunction a {@link java.util.function.DoubleConsumer} object
	 * @param name a {@link java.lang.String} object
	 */
	private void updateIfNotNull(Double oldValue, Double newValue, Double qtyPerc, DoubleConsumer updateFunction, String name) {
		if ((oldValue != null) && (newValue != null)) {
			BigDecimal valueToAdd = BigDecimal.valueOf(newValue).multiply(BigDecimal.valueOf(qtyPerc), LabelingFormulaContext.PRECISION)
					.divide(BigDecimal.valueOf(100d), LabelingFormulaContext.PRECISION);
			if (logger.isTraceEnabled()) {
				logger.trace(" -- new value to add: " + valueToAdd.doubleValue() + " - to :" + name);
			}
			updateFunction.accept(valueToAdd.add(BigDecimal.valueOf(oldValue)).doubleValue());
		}
	}

	/**
	 * <p>allergenMatchSubIngs.</p>
	 *
	 * @param voluntarySources a {@link java.util.List} object
	 * @param ingListItem a {@link fr.becpg.repo.data.hierarchicalList.Composite} object
	 * @return a boolean
	 */
	private boolean allergenMatchSubIngs(List<NodeRef> voluntarySources, Composite<IngListDataItem> ingListItem) {
		if ((voluntarySources != null) && !voluntarySources.isEmpty() && !ingListItem.isLeaf()) {
			for (Composite<IngListDataItem> child : ingListItem.getChildren()) {
				if (voluntarySources.contains(child.getData().getIng()) || allergenMatchSubIngs(voluntarySources, child)) {
					return true;
				}

			}

		}
		return false;
	}

	/**
	 * <p>addGeo.</p>
	 *
	 * @param labelingComponent a {@link fr.becpg.repo.product.data.ing.LabelingComponent} object
	 * @param geoOrigins a {@link java.util.List} object
	 * @param defaultActivity a {@link fr.becpg.repo.product.data.constraints.PlaceOfActivityTypeCode} object
	 * @return a {@link java.lang.Boolean} object
	 */
	private Boolean addGeo(LabelingComponent labelingComponent, List<NodeRef> geoOrigins, PlaceOfActivityTypeCode defaultActivity) {

		boolean added = false;
		for (NodeRef geo : geoOrigins) {

			@SuppressWarnings("unchecked")
			List<String> placeOfActivityProps = (List<String>) nodeService.getProperty(geo, GS1Model.PROP_PRODUCT_ACTIVITY_TYPE_CODE);

			if ((placeOfActivityProps != null) && !placeOfActivityProps.isEmpty()) {
				for (String placeOfActivityProp : placeOfActivityProps) {
					if (!placeOfActivityProp.isBlank()) {
						labelingComponent.getGeoOriginsByPlaceOfActivity()
								.computeIfAbsent(PlaceOfActivityTypeCode.valueOf(placeOfActivityProp), a -> new HashSet<>()).add(geo);
						added = true;
					}
				}

			} else {
				added = true;
				labelingComponent.getGeoOriginsByPlaceOfActivity().computeIfAbsent(defaultActivity, a -> new HashSet<>()).add(geo);
			}

		}
		return added;

	}

	/**
	 * <p>hasVisibleSubIng.</p>
	 *
	 * @param compoListDataItem a {@link fr.becpg.repo.product.data.productList.CompoListDataItem} object
	 * @param ingListItem a {@link fr.becpg.repo.data.hierarchicalList.Composite} object
	 * @param labelingFormulaContext a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext} object
	 * @return a boolean
	 */
	private boolean hasVisibleSubIng(CompoListDataItem compoListDataItem, Composite<IngListDataItem> ingListItem,
			LabelingFormulaContext labelingFormulaContext) {
		for (Composite<IngListDataItem> subIngListItem : ingListItem.getChildren()) {

			DeclarationType ingDeclarationType = getDeclarationType(compoListDataItem, subIngListItem.getData(), labelingFormulaContext);
			if (!DeclarationType.Omit.equals(ingDeclarationType) && !DeclarationType.DoNotDeclare.equals(ingDeclarationType)) {
				return true;
			}

		}

		return false;
	}

	/**
	 * <p>createError.</p>
	 *
	 * @param ingItem a {@link fr.becpg.repo.product.data.ing.CompositeLabeling} object
	 * @param productNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link fr.becpg.repo.regulatory.RequirementListDataItem} object
	 */
	private RequirementListDataItem createError(CompositeLabeling ingItem, NodeRef productNodeRef) {
		List<NodeRef> sourceNodeRefs = new ArrayList<>();
		if (productNodeRef != null) {
			sourceNodeRefs.add(productNodeRef);
		}
		return RequirementListDataItem.forbidden().withMessage(MLTextHelper.getI18NMessage(NULL_ING_ERROR, getName(ingItem)))
				.ofDataType(RequirementDataType.Labelling).withSources(sourceNodeRefs);

	}

	/**
	 * <p>getDeclarationType.</p>
	 *
	 * @param compoListDataItem a {@link fr.becpg.repo.product.data.productList.CompoListDataItem} object
	 * @param ingListDataItem a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @param labelingFormulaContext a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext} object
	 * @return a {@link fr.becpg.repo.product.data.constraints.DeclarationType} object
	 */
	private DeclarationType getDeclarationType(CompoListDataItem compoListDataItem, IngListDataItem ingListDataItem,
			LabelingFormulaContext labelingFormulaContext) {

		if (ingListDataItem == null) {
			if (labelingFormulaContext.getNodeDeclarationFilters().containsKey(compoListDataItem.getProduct())) {
				for (DeclarationFilterRule declarationFilter : sorted(
						labelingFormulaContext.getNodeDeclarationFilters().get(compoListDataItem.getProduct()))) {
					if (!declarationFilter.isThreshold() && ((declarationFilter.getFormula() == null) || labelingFormulaContext
							.matchFormule(declarationFilter, new LabelingFormulaFilterContext(formulaService, compoListDataItem, ingListDataItem)))) {

						if (logger.isTraceEnabled()) {
							logger.trace(" -- Found declType : " + declarationFilter.getDeclarationType() + " for "
									+ nodeService.getProperty(compoListDataItem.getProduct(), ContentModel.PROP_NAME));
						}
						return declarationFilter.getDeclarationType();
					}
				}
			}

		} else {

			if (labelingFormulaContext.getNodeDeclarationFilters().containsKey(ingListDataItem.getIng())) {
				for (DeclarationFilterRule declarationFilter : sorted(
						labelingFormulaContext.getNodeDeclarationFilters().get(ingListDataItem.getIng()))) {
					if (!declarationFilter.isThreshold() && ((declarationFilter.getFormula() == null) || labelingFormulaContext
							.matchFormule(declarationFilter, new LabelingFormulaFilterContext(formulaService, compoListDataItem, ingListDataItem)))) {
						if (logger.isTraceEnabled()) {
							logger.trace(" -- Found declType : " + declarationFilter.getDeclarationType() + " for "
									+ nodeService.getProperty(ingListDataItem.getIng(), BeCPGModel.PROP_CHARACT_NAME));
						}
						return declarationFilter.getDeclarationType();
					}
				}
			}

			for (DeclarationFilterRule declarationFilter : sorted(labelingFormulaContext.getDeclarationFilters())) {
				if (!declarationFilter.isThreshold() && (declarationFilter.getFormula() != null) && labelingFormulaContext
						.matchFormule(declarationFilter, new LabelingFormulaFilterContext(formulaService, compoListDataItem, ingListDataItem))) {
					if (logger.isTraceEnabled()) {
						logger.trace(" -- Found declType : " + declarationFilter.getDeclarationType() + " for "
								+ nodeService.getProperty(ingListDataItem.getIng(), BeCPGModel.PROP_CHARACT_NAME));
					}
					return declarationFilter.getDeclarationType();
				}
			}

			DeclarationType declType = ingListDataItem.getDeclType();
			if ((declType != null)) {
				if (logger.isTraceEnabled()) {
					logger.trace(" -- Found declType : " + declType + " for "
							+ nodeService.getProperty(ingListDataItem.getIng(), BeCPGModel.PROP_CHARACT_NAME));
				}

				return declType;
			}

			if (logger.isTraceEnabled()) {
				logger.trace(" -- Default declType : " + DeclarationType.Detail + " for default "
						+ nodeService.getProperty(ingListDataItem.getIng(), BeCPGModel.PROP_CHARACT_NAME));
			}

			return DeclarationType.Detail;
		}

		if (logger.isTraceEnabled()) {

			logger.trace(" -- Found declType : " + compoListDataItem.getDeclType() + " for default "
					+ nodeService.getProperty(compoListDataItem.getProduct(), ContentModel.PROP_NAME));

		}
		return compoListDataItem.getDeclType();
	}

	/**
	 * <p>sorted.</p>
	 *
	 * @param toSort a {@link java.util.List} object
	 * @return a {@link java.util.List} object
	 */
	private List<DeclarationFilterRule> sorted(List<DeclarationFilterRule> toSort) {
		return toSort.stream().sorted(Comparator.comparingInt(rule -> {
			boolean hasFormula = (rule.getFormula() != null) && !rule.getFormula().isEmpty();
			boolean hasLocales = rule.hasLocales();

			if (hasFormula && hasLocales) {
				return 0; // Highest priority
			}
			if (hasFormula) {
				return 1;
			}
			if (hasLocales) {
				return 2;
			}
			return 3;
		})).toList();
	}

	/**
	 * <p>extractFootNotes.</p>
	 *
	 * @param compoListDataItem a {@link fr.becpg.repo.product.data.productList.CompoListDataItem} object
	 * @param ingListDataItem a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @param labelingFormulaContext a {@link fr.becpg.repo.product.formulation.labeling.LabelingFormulaContext} object
	 * @return a {@link java.util.Set} object
	 */
	private Set<FootNoteRule> extractFootNotes(CompoListDataItem compoListDataItem, IngListDataItem ingListDataItem,
			LabelingFormulaContext labelingFormulaContext) {

		Set<FootNoteRule> footNoteRules = new HashSet<>();

		if (ingListDataItem == null) {
			if (labelingFormulaContext.getNodeFootNoteRules().containsKey(compoListDataItem.getProduct())) {
				for (FootNoteRule footNoteRule : labelingFormulaContext.getNodeFootNoteRules().get(compoListDataItem.getProduct())) {
					if ((((footNoteRule.getFormula() == null) || footNoteRule.getFormula().isBlank()) || labelingFormulaContext
							.matchFormule(footNoteRule, new LabelingFormulaFilterContext(formulaService, compoListDataItem, ingListDataItem)))) {

						if (logger.isTraceEnabled()) {
							logger.trace(" -- Found footNote : " + footNoteRule.getRuleName() + " for "
									+ nodeService.getProperty(compoListDataItem.getProduct(), ContentModel.PROP_NAME));
						}
						labelingFormulaContext.getFootNotes().add(footNoteRule);
						footNoteRules.add(footNoteRule);
					}
				}
			}

		} else if (labelingFormulaContext.getNodeFootNoteRules().containsKey(ingListDataItem.getIng())) {
			for (FootNoteRule footNoteRule : labelingFormulaContext.getNodeFootNoteRules().get(ingListDataItem.getIng())) {
				if ((((footNoteRule.getFormula() == null) || footNoteRule.getFormula().isBlank()) || labelingFormulaContext.matchFormule(footNoteRule,
						new LabelingFormulaFilterContext(formulaService, compoListDataItem, ingListDataItem)))) {

					if (logger.isTraceEnabled()) {
						logger.trace(" -- Found footNote : " + footNoteRule.getRuleName() + " for "
								+ nodeService.getProperty(compoListDataItem.getProduct(), ContentModel.PROP_NAME));
					}
					labelingFormulaContext.getFootNotes().add(footNoteRule);
					footNoteRules.add(footNoteRule);
				}
			}
		}

		for (FootNoteRule footNoteRule : labelingFormulaContext.getFootNoteRules()) {
			if ((((footNoteRule.getFormula() == null) || footNoteRule.getFormula().isBlank()) || labelingFormulaContext.matchFormule(footNoteRule,
					new LabelingFormulaFilterContext(formulaService, compoListDataItem, ingListDataItem)))) {

				if (logger.isTraceEnabled()) {
					logger.trace(" -- Found footNote : " + footNoteRule.getRuleName() + " for "
							+ nodeService.getProperty(compoListDataItem.getProduct(), ContentModel.PROP_NAME));
				}
				labelingFormulaContext.getFootNotes().add(footNoteRule);
				footNoteRules.add(footNoteRule);
			}
		}

		return footNoteRules;
	}

	/**
	 * Resolves the labeling {@link IngTypeItem} override from the composition item or ingredient line.
	 *
	 * @param compoListDataItem the composition line, possibly null
	 * @param ingListDataItem the ingredient list line, possibly null
	 * @return the first resolved {@link IngTypeItem} override, or null when no override is configured
	 */
	private IngTypeItem resolveLabelingIngType(CompoListDataItem compoListDataItem, IngListDataItem ingListDataItem) {
		List<NodeRef> effectiveTypes = RegulatoryHelper.resolveEffectiveIngTypes(compoListDataItem, ingListDataItem);
		for (NodeRef typeRef : effectiveTypes) {
			if (alfrescoRepository.findOne(typeRef) instanceof IngTypeItem ingTypeItem) {
				return ingTypeItem;
			}
		}
		return null;
	}

	/**
	 * Builds a composite map key for an ingredient whose regulatory type has been overridden,
	 * preserving separate entries per type in {@link CompositeLabeling#getIngList()}.
	 *
	 * @param ingNodeRef the ingredient nodeRef
	 * @param ingTypeNodeRef the overriding ingredient type nodeRef
	 * @return a deterministic composite nodeRef key
	 */
	private NodeRef buildTypedIngKey(NodeRef ingNodeRef, NodeRef ingTypeNodeRef) {
		return new NodeRef(ingNodeRef.getStoreRef(), ingNodeRef.getId() + "|" + ingTypeNodeRef.getId());
	}

}
