package fr.becpg.repo.product.formulation;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.formulation.FormulationBaseHandler;
import fr.becpg.repo.hierarchy.HierarchicalEntity;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.productList.LabelClaimListDataItem;
import fr.becpg.repo.product.data.productList.PackMaterialListDataItem;
import fr.becpg.repo.product.data.productList.PackagingComponentListDataItem;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.L2CacheSupport;
import fr.becpg.repo.repository.RepositoryEntityDefReader;
import fr.becpg.repo.repository.model.BeCPGDataObject;
import fr.becpg.repo.survey.SurveyModel;
import fr.becpg.repo.survey.SurveyService;
import fr.becpg.repo.survey.data.SurveyListDataItem;
import fr.becpg.repo.survey.data.SurveyQuestion;
import fr.becpg.repo.survey.data.SurveyableEntity;
import fr.becpg.repo.survey.helper.SurveyableEntityHelper;

/**
 * <p>
 * SurveyListFormulationHandler class.
 * </p>
 *
 * @author Alexandre Masanes
 * @version $Id: $Id
 */
public class SurveyListFormulationHandler extends FormulationBaseHandler<SurveyableEntity> {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(SurveyListFormulationHandler.class);

	private final NamespaceService namespaceService;

	private final AlfrescoRepository<BeCPGDataObject> alfrescoRepository;
	
	private final RepositoryEntityDefReader<ProductData> repositoryEntityDefReader;

	private final SurveyService surveyService;

	private PackagingElementCollector packagingElementCollector;

	/**
	 * Sets the collector used to read packaging components of products with a packaging list.
	 *
	 * @param packagingElementCollector a {@link fr.becpg.repo.product.formulation.PackagingElementCollector} object
	 */
	public void setPackagingElementCollector(PackagingElementCollector packagingElementCollector) {
		this.packagingElementCollector = packagingElementCollector;
	}

	/**
	 * <p>
	 * Constructor.
	 * </p>
	 *
	 * @param namespaceService a {@link org.alfresco.service.namespace.NamespaceService}
	 *                    object.
	 * @param alfrescoRepository a
	 *                           {@link fr.becpg.repo.repository.AlfrescoRepository}
	 *                           object.
	 * @param repositoryEntityDefReader a {@link fr.becpg.repo.repository.RepositoryEntityDefReader} object
	 * @param surveyService a {@link fr.becpg.repo.survey.SurveyService} object
	 */
	public SurveyListFormulationHandler(NamespaceService namespaceService, AlfrescoRepository<BeCPGDataObject> alfrescoRepository,
			SurveyService surveyService, RepositoryEntityDefReader<ProductData> repositoryEntityDefReader ) {
		super();
		this.namespaceService = namespaceService;
		this.alfrescoRepository = alfrescoRepository;
		this.repositoryEntityDefReader = repositoryEntityDefReader;
		this.surveyService = surveyService;
	}

	/** {@inheritDoc} */
	@Override
	public boolean process(SurveyableEntity formulatedProduct) {
		if (accept(formulatedProduct)) {

			final Map<String,List<SurveyListDataItem>> namesSurveyLists = SurveyableEntityHelper.getNamesSurveyLists(alfrescoRepository,
					formulatedProduct);

			if (namesSurveyLists.isEmpty()) {
				return true;
			}

			// Extract key data from the formulated product.
			final List<NodeRef> linkedCharactNodeRefs = getLinkedCharactNodeRefs(formulatedProduct);
			final List<String> packagingComponents = getPackagingComponents(formulatedProduct);
			final NodeRef hierarchyNodeRef = getHierarchyNodeRef(formulatedProduct);
			final QName productTypeQName = repositoryEntityDefReader.getType(formulatedProduct.getClass());
			final List<NodeRef> subsidiaryRefs = formulatedProduct instanceof ProductData productData ? productData.getSubsidiaryRefs() : List.of();
			final List<NodeRef> plants = formulatedProduct instanceof ProductData productData ? productData.getPlants() : List.of();
			final Set<SurveyQuestion> surveyQuestions = new HashSet<>();

			logger.debug("Starting SurveyQuestionFormulationHandler::process for " + formulatedProduct.getNodeRef());

			// Build criteria for linking survey questions.
			final Map<Criterion, List<? extends Serializable>> criteriaNodeRefs = buildCriteriaNodeRefs(linkedCharactNodeRefs,
					packagingComponents, hierarchyNodeRef, productTypeQName, subsidiaryRefs != null ? subsidiaryRefs : new ArrayList<>(),
					plants != null ? plants : new ArrayList<>());

			// Process associations based on the criteria.
			processSurveyQuestionAssociations(criteriaNodeRefs, surveyQuestions);

			removeStaleGeneratedLines(namesSurveyLists, surveyQuestions);

			// Update the survey lists for the formulated product.
			updateSurveyLists(formulatedProduct, surveyQuestions, namesSurveyLists);

			logger.debug("Ending SurveyQuestionFormulationHandler::process for " + formulatedProduct.getNodeRef());
		}

		return true;
	}

	/**
	 * <p>accept.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @return a boolean
	 */
	protected boolean accept(SurveyableEntity formulatedProduct) {
		if (formulatedProduct.getAspects().contains(BeCPGModel.ASPECT_ENTITY_TPL)) {
			return false;
		}
		return formulatedProduct.getSurveyList() instanceof List 
				|| alfrescoRepository.hasDataList(formulatedProduct, SurveyModel.TYPE_SURVEY_LIST);
	}

	/**
	 * Lists the characteristics a question can be linked to through {@code survey:fsLinkedCharactRefs}:
	 * the packaging materials of the product and the claims it carries, a claim marked not applicable
	 * excepted.
	 *
	 * @param formulatedProduct the formulated entity
	 * @return the characteristic node references, without duplicates
	 */
	private List<NodeRef> getLinkedCharactNodeRefs(SurveyableEntity formulatedProduct) {
		if (!(formulatedProduct instanceof ProductData productData)) {
			return List.of();
		}
		Set<NodeRef> characts = new LinkedHashSet<>();
		for (PackMaterialListDataItem item : CollectionUtils.emptyIfNull(productData.getPackMaterialList())) {
			characts.add(item.getCharactNodeRef());
		}
		for (LabelClaimListDataItem item : CollectionUtils.emptyIfNull(productData.getLabelClaimList())) {
			if ((item.getLabelClaim() != null) && !LabelClaimListDataItem.VALUE_NA.equals(item.getLabelClaimValue())) {
				characts.add(item.getLabelClaim());
			}
		}
		return new ArrayList<>(characts);
	}

	private List<String> getPackagingComponents(SurveyableEntity formulatedProduct) {
		if (!(formulatedProduct instanceof ProductData productData)) {
			return List.of();
		}
		Set<String> components = new HashSet<>();
		for (PackagingComponentListDataItem item : PackagingComponentMaterials.declaredComponents(productData.getPackagingComponentList())) {
			if ((item.getComponent() != null) && !item.getComponent().isBlank()) {
				components.add(item.getComponent().trim());
			}
		}
		if (packagingElementCollector != null) {
			for (PackagingElement element : packagingElementCollector.elementsOf(productData)) {
				if ((element.label() != null) && !element.label().isBlank()) {
					components.add(element.label().trim());
				}
			}
		}
		return new ArrayList<>(components);
	}

	/**
	 * Chooses the hierarchy node reference using hierarchy2 if present, otherwise hierarchy1.
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.survey.data.SurveyableEntity} object
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	private NodeRef getHierarchyNodeRef(SurveyableEntity formulatedProduct) {
	    if (formulatedProduct instanceof HierarchicalEntity productData) {
	        return productData.getHierarchy2() != null
	                ? productData.getHierarchy2()
	                : productData.getHierarchy1();
	    }
	    return null;
	}


	/**
	 * Builds a map of criteria to their associated node references.
	 *
	 * @param linkedCharactNodeRefs the packaging materials and claims of the product
	 * @param hierarchyNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param productTypeQName a {@link org.alfresco.service.namespace.QName} object
	 * @param subsidiaryRefs a {@link java.util.List} object
	 * @param plants a {@link java.util.List} object
	 * @return a {@link java.util.Map} object
	 */
	private Map<Criterion, List<? extends Serializable>> buildCriteriaNodeRefs(
			List<NodeRef> linkedCharactNodeRefs, List<String> packagingComponents, NodeRef hierarchyNodeRef, QName productTypeQName,
			List<NodeRef> subsidiaryRefs, List<NodeRef> plants) {
		final Map<String, QName> qNameCache = new HashMap<>();
		return Map.of(
				new Criterion("LinkedCharacts",
						surveyQuestion -> CollectionUtils.isEmpty(surveyQuestion.getFsLinkedCharactRefs())
								|| surveyQuestion.getFsLinkedCharactRefs().stream().anyMatch(linkedCharactNodeRefs::contains)),
				linkedCharactNodeRefs,
				new Criterion("PackagingComponent",
						surveyQuestion -> CollectionUtils.isEmpty(surveyQuestion.getFsLinkedPackagingComponents())
								|| !Collections.disjoint(surveyQuestion.getFsLinkedPackagingComponents(), packagingComponents)),
				packagingComponents,
				new Criterion("Hierarchy",
						surveyQuestion -> CollectionUtils.isEmpty(surveyQuestion.getFsLinkedHierarchy())
								|| surveyQuestion.getFsLinkedHierarchy().contains(hierarchyNodeRef)),
				hierarchyNodeRef != null ? Collections.singletonList(hierarchyNodeRef) : Collections.emptyList(),
				new Criterion("Type",
						surveyQuestion -> CollectionUtils.isEmpty(surveyQuestion.getFsLinkedTypes()) || surveyQuestion.getFsLinkedTypes().stream()
								.filter(typeName -> typeName != null && !typeName.isEmpty())
								.map(typeName -> qNameCache.computeIfAbsent(typeName,
										q -> QName.resolveToQName(namespaceService, typeName)))
								.anyMatch(productTypeQName::equals)),
				Collections.singletonList(productTypeQName.toPrefixString()),
				new Criterion("SubsidiaryRefs",
						surveyQuestion -> CollectionUtils.isEmpty(surveyQuestion.getSubsidiaryRefs())
								|| !Collections.disjoint(surveyQuestion.getSubsidiaryRefs(), subsidiaryRefs)),
				subsidiaryRefs, new Criterion("Plants", surveyQuestion -> CollectionUtils.isEmpty(surveyQuestion.getPlants())
						|| !Collections.disjoint(surveyQuestion.getPlants(), plants)),
				plants);
	}

	/**
	 * Iterates over the criteria and, for each association found, checks if the corresponding
	 * survey question meets all the criteria. If so, the question is added to the surveyQuestions set.
	 *
	 * @param criteriaNodeRefs a {@link java.util.Map} object
	 * @param surveyQuestions a {@link java.util.Set} object
	 */
	private void processSurveyQuestionAssociations(Map<Criterion, List<? extends Serializable>> criteriaNodeRefs,
			Set<SurveyQuestion> surveyQuestions) {
		final Set<NodeRef> surveyQuestionNodeRefs = surveyQuestions.stream().map(SurveyQuestion::getNodeRef)
				.collect(Collectors.toSet());
		final List<SurveyQuestion> generatedSurveyQuestions = surveyService.getSurveyQuestionCache().getGeneratedSurveyQuestions();
		for (final Entry<Criterion, List<? extends Serializable>> entry : criteriaNodeRefs.entrySet()) {
			final Criterion criterion = entry.getKey();
			generatedSurveyQuestions.stream().filter(criterion.filter())
					.filter(surveyQuestion -> !surveyQuestionNodeRefs.contains(surveyQuestion.getNodeRef())).map(SurveyQuestion.class::cast)
					.forEach(surveyQuestion -> {
						// Check that the survey question passes the type filter and all other criteria.
						boolean criteriaMatch = criteriaNodeRefs.keySet().stream().map(Criterion::filter)
								.filter(filter -> !filter.equals(criterion.filter())).allMatch(filter -> filter.test(surveyQuestion));
						if (criteriaMatch) {
							logger.debug(String.format("Found SurveyQuestion %s matching %s criteria", surveyQuestion.getNodeRef(),
									criterion.displayedName()));
							surveyQuestions.add(surveyQuestion);
						}
					});
		}
	}

	/**
	 * Removes the generated lines whose question no longer matches every criterion of the entity,
	 * for instance after a family condition was added to a question generated from its packaging
	 * components. A line answered, or entered by hand, is kept: removing it would lose data.
	 *
	 * @param namesSurveyLists the survey lists of the entity, by name
	 * @param matchingQuestions the generated questions matching the entity
	 */
	private void removeStaleGeneratedLines(Map<String, List<SurveyListDataItem>> namesSurveyLists, Set<SurveyQuestion> matchingQuestions) {
		Set<NodeRef> generatedQuestions = new HashSet<>();
		for (SurveyQuestion question : surveyService.getSurveyQuestionCache().getGeneratedSurveyQuestions()) {
			generatedQuestions.add(question.getNodeRef());
		}
		for (SurveyQuestion question : matchingQuestions) {
			generatedQuestions.remove(question.getNodeRef());
		}
		for (List<SurveyListDataItem> surveyLines : namesSurveyLists.values()) {
			if (surveyLines != null) {
				surveyLines.removeIf(line -> isStaleGeneratedLine(line, generatedQuestions));
			}
		}
	}

	private boolean isStaleGeneratedLine(SurveyListDataItem line, Set<NodeRef> unmatchedQuestions) {
		return Boolean.TRUE.equals(line.getGenerated()) && unmatchedQuestions.contains(line.getQuestion()) && !isAnswered(line);
	}

	private boolean isAnswered(SurveyListDataItem line) {
		return CollectionUtils.isNotEmpty(line.getChoices()) || ((line.getComment() != null) && !line.getComment().isBlank())
				|| (line.getNumberComment() != null) || (line.getDateComment() != null);
	}

	/**
	 * Updates the survey lists for the formulated product by adding any missing survey questions.
	 * If not in a transient context, the data is saved to the repository.
	 *
	 * @param namesSurveyLists a {@link java.util.Map} object
	 * @param formulatedProduct a {@link fr.becpg.repo.survey.data.SurveyableEntity} object
	 * @param surveyQuestions a {@link java.util.Set} object
	 */
	private void updateSurveyLists(SurveyableEntity formulatedProduct, Set<SurveyQuestion> surveyQuestions,
			Map<String, List<SurveyListDataItem>> namesSurveyLists) {
		for (final SurveyQuestion surveyQuestion : surveyQuestions) {
			final NodeRef surveyQuestionNodeRef = surveyQuestion.getNodeRef();
			final String fsSurveyListName = surveyQuestion.getFsSurveyListName();
			if (namesSurveyLists.containsKey(fsSurveyListName)) {
				final List<SurveyListDataItem> surveyLists = namesSurveyLists.computeIfAbsent(fsSurveyListName,
						unused -> {
					final List<SurveyListDataItem> empty = new ArrayList<>();
					if (SurveyableEntityHelper.isDefault(fsSurveyListName)) {
						formulatedProduct.setSurveyList(empty);
					}
					return empty;
				});
				boolean alreadyPresent = surveyLists.stream().map(SurveyListDataItem::getQuestion)
						.anyMatch(nodeRef -> nodeRef.equals(surveyQuestionNodeRef));
				if (!alreadyPresent) {
					logger.debug(String.format("Creating SurveyList with SurveyQuestion %s into %s",
							surveyQuestionNodeRef, fsSurveyListName));
					final SurveyListDataItem surveyListDataItem = new SurveyListDataItem(surveyQuestionNodeRef, true);
					surveyListDataItem.setSort(surveyQuestion.getSort());
					surveyLists.add(surveyListDataItem);
				}
			}
		}

		// If we are not in a test (transient) context, save the survey lists.
		if (!SurveyableEntityHelper.isTransient(formulatedProduct) && !L2CacheSupport.isCacheOnlyEnable()) {
			final NodeRef dataListContainerNodeRef = alfrescoRepository.getOrCreateDataListContainer((BeCPGDataObject) formulatedProduct);
			namesSurveyLists.entrySet().stream().filter(entry -> !SurveyableEntityHelper.isDefault(entry.getKey()))
					.forEach(entry -> alfrescoRepository.saveDataList(dataListContainerNodeRef,
							SurveyModel.TYPE_SURVEY_LIST, entry.getKey(), entry.getValue()));
		}
	}

	/**
	 * A simple record to group a display name, a predicate filter and a transformer together.
	 */
	private record Criterion(String displayedName, Predicate<SurveyQuestion> filter) {
	}

}
