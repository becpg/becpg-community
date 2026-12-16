package fr.becpg.repo.search;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.ChildAssociationRef;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.alfresco.service.namespace.RegexQNamePattern;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StopWatch;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.MPMModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.collection.data.ProductCollectionData;
import fr.becpg.repo.collection.data.list.ProductListDataItem;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.entity.datalist.WUsedListService;
import fr.becpg.repo.entity.datalist.WUsedListService.WUsedOperator;
import fr.becpg.repo.entity.datalist.data.MultiLevelListData;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.impl.AssociationCriteriaFilter;
import fr.becpg.repo.helper.impl.AssociationCriteriaFilter.AssociationCriteriaFilterMode;
import fr.becpg.repo.helper.impl.EntitySourceAssoc;
import fr.becpg.repo.product.data.ProductSpecificationData;
import fr.becpg.repo.product.data.productList.SpecCompatibilityDataItem;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;
import fr.becpg.repo.search.impl.AdvSearchIndexCompiler;
import fr.becpg.repo.search.impl.AdvSearchIndexCompiler.ClosureMode;
import fr.becpg.repo.search.impl.DataListSearchFilter;
import fr.becpg.repo.search.impl.DataListSearchFilterField;
import fr.becpg.repo.search.impl.SearchConfig;
import fr.becpg.repo.search.index.IndexClauses;
import fr.becpg.repo.search.index.IndexClosure;

/**
 * <p>ProductAdvSearchPlugin class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
@Service
public class ProductAdvSearchPlugin implements AdvSearchPlugin {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(ProductAdvSearchPlugin.class);

	@Autowired
	private NodeService nodeService;

	@Autowired
	private AssociationService associationService;

	@Autowired
	private NamespaceService namespaceService;

	@Autowired
	private EntityDictionaryService entityDictionaryService;

	@Autowired
	private WUsedListService wUsedListService;

	@Autowired
	private AlfrescoRepository<RepositoryEntity> alfrescoRepository;

	@Autowired
	private AdvSearchIndexCompiler advSearchIndexCompiler;

	/** Constant <code>CRITERIA_PACKAGING_LIST_PRODUCT="assoc_bcpg_packagingListProduct_added"</code> */
	private static final String CRITERIA_PACKAGING_LIST_PRODUCT = "assoc_bcpg_packagingListProduct_added";
	/** Constant <code>CRITERIA_PROCESS_LIST_RESSOURCE="assoc_mpm_plResource_added"</code> */
	private static final String CRITERIA_PROCESS_LIST_RESSOURCE = "assoc_mpm_plResource_added";
	/** Constant <code>CRITERIA_COMPO_LIST_PRODUCT="assoc_bcpg_compoListProduct_added"</code> */
	private static final String CRITERIA_COMPO_LIST_PRODUCT = "assoc_bcpg_compoListProduct_added";
	/** Constant <code>CRITERIA_PRODUCT_COLLECTIONS="assoc_bcpg_productCollections_added"</code> */
	private static final String CRITERIA_PRODUCT_COLLECTIONS = "assoc_bcpg_productCollections_added";

	/** Constant <code>CRITERIA_NOTRESPECTED_SPECIFICATIONS="assoc_bcpg_advNotRespectedProductSpecs_"{trunked}</code> */
	private static final String CRITERIA_NOTRESPECTED_SPECIFICATIONS = "assoc_bcpg_advNotRespectedProductSpecs_added";

	/** The property searched on the lines leaving a filter property empty: the formulated value of a nutrient. */
	private static final Map<QName, QName> EMPTY_VALUE_FALLBACKS = Map.of(PLMModel.PROP_NUTLIST_VALUE, PLMModel.PROP_NUTLIST_FORMULATED_VALUE);
	/** Constant <code>CRITERIA_RESPECTED_SPECIFICATIONS="assoc_bcpg_advRespectedProductSpecs_add"{trunked}</code> */
	private static final String CRITERIA_RESPECTED_SPECIFICATIONS = "assoc_bcpg_advRespectedProductSpecs_added";

	/** {@inheritDoc} */
	@Override
	public List<NodeRef> filter(List<NodeRef> nodes, QName datatype, Map<String, String> criteria, SearchConfig searchConfig) {

		boolean doFilter = isSearchFiltered(criteria);

		if (doFilter) {

			nodes = filterByAssociations(searchConfig, nodes, datatype, criteria);

			if ((datatype != null)) {
				if (entityDictionaryService.isSubClass(datatype, BeCPGModel.TYPE_ENTITY_V2)) {
					if ((searchConfig.getDataListSearchFilters() != null) && !nodes.isEmpty()) {
						for (DataListSearchFilter filter : searchConfig.getDataListSearchFilters()) {
							nodes = getSearchNodesByListCriteria(nodes, criteria, filter);
						}
					}
				}

				if (entityDictionaryService.isSubClass(datatype, PLMModel.TYPE_PRODUCT) && !nodes.isEmpty()) {
					getSearchNodesByWUsedCriteria(nodes, criteria, CRITERIA_PACKAGING_LIST_PRODUCT, PLMModel.ASSOC_PACKAGINGLIST_PRODUCT);
					getSearchNodesByWUsedCriteria(nodes, criteria, CRITERIA_COMPO_LIST_PRODUCT, PLMModel.ASSOC_COMPOLIST_PRODUCT);
					getSearchNodesByWUsedCriteria(nodes, criteria, CRITERIA_PROCESS_LIST_RESSOURCE, MPMModel.ASSOC_PL_RESOURCE);
					getSearchNodesByCollectionCriteria(nodes, criteria);

				}
				nodes = getSearchNodesBySpecificationCriteria(nodes, criteria);

			}
		}

		return nodes;
	}

	/** {@inheritDoc} */
	@Override
	public AdvSearchQueryFilter buildQueryFilter(QName datatype, Map<String, String> criteria, SearchConfig searchConfig) {
		AdvSearchQueryFilter queryFilter = AdvSearchQueryFilter.empty();
		if (isSearchFiltered(criteria) && (datatype != null)) {
			queryFilter.merge(buildAssociationsQueryFilter(searchConfig, datatype, criteria));
			if (entityDictionaryService.isSubClass(datatype, BeCPGModel.TYPE_ENTITY_V2) && (searchConfig.getDataListSearchFilters() != null)) {
				for (DataListSearchFilter filter : searchConfig.getDataListSearchFilters()) {
					queryFilter.merge(buildDataListQueryFilter(criteria, filter));
				}
			}
			if (entityDictionaryService.isSubClass(datatype, PLMModel.TYPE_PRODUCT)) {
				queryFilter.merge(buildWUsedQueryFilter(criteria, CRITERIA_PACKAGING_LIST_PRODUCT, PLMModel.ASSOC_PACKAGINGLIST_PRODUCT));
				queryFilter.merge(buildWUsedQueryFilter(criteria, CRITERIA_COMPO_LIST_PRODUCT, PLMModel.ASSOC_COMPOLIST_PRODUCT));
				queryFilter.merge(buildWUsedQueryFilter(criteria, CRITERIA_PROCESS_LIST_RESSOURCE, MPMModel.ASSOC_PL_RESOURCE));
				queryFilter.merge(buildCollectionQueryFilter(criteria));
			}
			queryFilter.merge(buildSpecificationQueryFilter(criteria));
		}
		return queryFilter;
	}

	/**
	 * Compiles the association, data list, where-used, collection and specification criteria into index conditions,
	 * under the same conditions on the searched type as {@link #filter(List, QName, Map, SearchConfig)}.
	 *
	 * @param datatype the searched type
	 * @param criteria the advanced search criteria
	 * @param searchConfig the search configuration
	 * @param queryBuilder the query receiving the index conditions
	 * @return always <code>true</code>: every criterion of this plugin is answered by the index
	 */
	@Override
	public boolean addIndexQuery(QName datatype, Map<String, String> criteria, SearchConfig searchConfig, BeCPGQueryBuilder queryBuilder) {
		if (isSearchFiltered(criteria)) {
			IndexClauses clauses = advSearchIndexCompiler.compileAssociations(criteria, getIgnoredFields(datatype, searchConfig));
			if (datatype != null) {
				clauses.addAll(dataListIndexClauses(datatype, criteria, searchConfig)).addAll(productIndexClauses(datatype, criteria))
						.addAll(specificationIndexClauses(criteria));
			}
			clauses.addTo(queryBuilder);
		}
		return true;
	}

	/**
	 * Compiles the data list filters of the search configuration, for an entity type.
	 *
	 * @param datatype the searched type
	 * @param criteria the advanced search criteria
	 * @param searchConfig the search configuration
	 * @return the clauses
	 */
	private IndexClauses dataListIndexClauses(QName datatype, Map<String, String> criteria, SearchConfig searchConfig) {
		IndexClauses clauses = new IndexClauses();
		if (entityDictionaryService.isSubClass(datatype, BeCPGModel.TYPE_ENTITY_V2) && (searchConfig.getDataListSearchFilters() != null)) {
			for (DataListSearchFilter filter : searchConfig.getDataListSearchFilters()) {
				clauses.addAll(advSearchIndexCompiler.compileDataListFilter(filter, criteria, EMPTY_VALUE_FALLBACKS));
			}
		}
		return clauses;
	}

	/**
	 * Compiles the where-used and collection criteria, for a product type.
	 *
	 * @param datatype the searched type
	 * @param criteria the advanced search criteria
	 * @return the clauses
	 */
	private IndexClauses productIndexClauses(QName datatype, Map<String, String> criteria) {
		IndexClauses clauses = new IndexClauses();
		if (entityDictionaryService.isSubClass(datatype, PLMModel.TYPE_PRODUCT)) {
			clauses.addAll(closureIndexClauses(criteria, CRITERIA_PACKAGING_LIST_PRODUCT, IndexClosure.WUSED_PACKAGING, ClosureMode.ANY));
			clauses.addAll(closureIndexClauses(criteria, CRITERIA_COMPO_LIST_PRODUCT, IndexClosure.WUSED_COMPO, ClosureMode.ANY));
			clauses.addAll(closureIndexClauses(criteria, CRITERIA_PROCESS_LIST_RESSOURCE, IndexClosure.WUSED_RESOURCE, ClosureMode.ANY));
			clauses.addAll(closureIndexClauses(criteria, CRITERIA_PRODUCT_COLLECTIONS, IndexClosure.COLLECTIONS, ClosureMode.ANY));
		}
		return clauses;
	}

	/**
	 * Compiles the specification criteria: a product does not respect every specification of the first criterion, and
	 * is absent from the non-compliance of every specification of the second one, as on the database path.
	 *
	 * @param criteria the advanced search criteria
	 * @return the clauses
	 */
	private IndexClauses specificationIndexClauses(Map<String, String> criteria) {
		return closureIndexClauses(criteria, CRITERIA_NOTRESPECTED_SPECIFICATIONS, IndexClosure.SPECS_NOT_RESPECTED, ClosureMode.EACH)
				.addAll(closureIndexClauses(criteria, CRITERIA_RESPECTED_SPECIFICATIONS, IndexClosure.SPECS_NOT_RESPECTED, ClosureMode.NONE));
	}

	private IndexClauses closureIndexClauses(Map<String, String> criteria, String criterionKey, IndexClosure closure, ClosureMode mode) {
		String value = criteria.get(criterionKey);
		if ((value == null) || value.isBlank()) {
			return new IndexClauses();
		}
		return advSearchIndexCompiler.compileClosure(closure, value, mode);
	}

	/**
	 * Finds the data list lines matching an association filter and the property filters of its data list. A nutrient
	 * line is matched on its entered value or, when it has none, on its formulated value: the value the user sees.
	 *
	 * @param lineQuery the association values, attribute and line type searched
	 * @param criteria the advanced search criteria
	 * @param filter the data list filter
	 * @return the matching lines
	 */
	private List<EntitySourceAssoc> findSourceAssocs(LineQuery lineQuery, Map<String, String> criteria, DataListSearchFilter filter) {
		List<EntitySourceAssoc> found = getEntitySourceAssocs(lineQuery, buildCriteriaFilters(criteria, filter, Map.of()));
		QName emptyAttribute = emptyFallbackAttribute(criteria, filter);
		if (emptyAttribute != null) {
			Set<EntitySourceAssoc> merged = new LinkedHashSet<>(found);
			for (EntitySourceAssoc line : getEntitySourceAssocs(lineQuery, buildCriteriaFilters(criteria, filter, EMPTY_VALUE_FALLBACKS))) {
				if (nodeService.getProperty(line.getDataListItemNodeRef(), emptyAttribute) == null) {
					merged.add(line);
				}
			}
			return new ArrayList<>(merged);
		}
		return found;
	}

	private List<EntitySourceAssoc> getEntitySourceAssocs(LineQuery lineQuery, List<AssociationCriteriaFilter> criteriaFilters) {
		List<EntitySourceAssoc> found = associationService.getEntitySourceAssocs(lineQuery.nodeRefs(), lineQuery.attribute(), lineQuery.sourceType(),
				lineQuery.isOrOperator(), criteriaFilters);
		return found != null ? found : new ArrayList<>();
	}

	/**
	 * Gives the property of the filter searched with a value that also has a fallback, or null.
	 */
	private QName emptyFallbackAttribute(Map<String, String> criteria, DataListSearchFilter filter) {
		for (DataListSearchFilterField propFilter : filter.getPropFilters()) {
			String value = propFilter.getValue() != null ? propFilter.getValue() : criteria.get(propFilter.getHtmlId());
			if ((value != null) && !value.isBlank() && EMPTY_VALUE_FALLBACKS.containsKey(propFilter.getAttributeQname())) {
				return propFilter.getAttributeQname();
			}
		}
		return null;
	}

	/**
	 * The association values, attribute and line type of a data list filter search.
	 */
	private record LineQuery(List<NodeRef> nodeRefs, QName attribute, QName sourceType, boolean isOrOperator) {
	}

	/**
	 * <p>buildAssociationsQueryFilter.</p>
	 *
	 * @param searchConfig a {@link fr.becpg.repo.search.impl.SearchConfig} object
	 * @param datatype a {@link org.alfresco.service.namespace.QName} object
	 * @param criteria a {@link java.util.Map} object
	 * @return a {@link fr.becpg.repo.search.AdvSearchQueryFilter} object
	 */
	private AdvSearchQueryFilter buildAssociationsQueryFilter(SearchConfig searchConfig, QName datatype, Map<String, String> criteria) {
		AdvSearchQueryFilter queryFilter = AdvSearchQueryFilter.empty();
		Set<NodeRef> nodesToKeepOr = new HashSet<>();
		boolean hasOrOperand = false;
		for (Map.Entry<String, String> criterion : criteria.entrySet()) {
			String key = criterion.getKey();
			String propValue = criterion.getValue();
			if (key.startsWith("assoc_") && (propValue != null) && !propValue.isBlank()) {
				String assocName = key.substring(6);
				if (assocName.endsWith("_added") && !getIgnoredFields(datatype, searchConfig).contains(key)) {
					boolean isOROperand = false;
					if (assocName.endsWith("_or_added")) {
						isOROperand = true;
						hasOrOperand = true;
						assocName = assocName.substring(0, assocName.length() - 9);
					} else {
						assocName = assocName.substring(0, assocName.length() - 6);
					}
					Set<NodeRef> nodesToKeep = getAssociationCandidateIds(datatype, assocName, propValue);
					if (!isOROperand) {
						queryFilter.retainIncludeIds(nodesToKeep);
					} else {
						nodesToKeepOr.addAll(nodesToKeep);
					}
				}
			}
		}
		if (hasOrOperand) {
			queryFilter.retainIncludeIds(nodesToKeepOr);
		}
		return queryFilter;
	}

	/**
	 * <p>getAssociationCandidateIds.</p>
	 *
	 * @param datatype a {@link org.alfresco.service.namespace.QName} object
	 * @param assocName a {@link java.lang.String} object
	 * @param propValue a {@link java.lang.String} object
	 * @return a {@link java.util.Set} object
	 */
	private Set<NodeRef> getAssociationCandidateIds(QName datatype, String assocName, String propValue) {
		QName assocQName = QName.createQName(assocName.replace("_", ":"), namespaceService);
		Set<NodeRef> nodesToKeep = new HashSet<>();
		Set<NodeRef> nodeRefs = new HashSet<>();
		String[] arrValues = propValue.split(RepoConsts.MULTI_VALUES_SEPARATOR);
		for (String strNodeRef : arrValues) {
			NodeRef nodeRef = new NodeRef(strNodeRef);
			if (nodeService.exists(nodeRef)) {
				nodeRefs.add(nodeRef);
				if (nodeService.getType(nodeRef).equals(ContentModel.TYPE_PERSON)) {
					for (ChildAssociationRef assoc : nodeService.getParentAssocs(nodeRef, ContentModel.ASSOC_MEMBER, RegexQNamePattern.MATCH_ALL)) {
						nodeRefs.add(assoc.getParentRef());
					}
				}
			}
		}
		if (!nodeRefs.isEmpty()) {
			List<EntitySourceAssoc> entitySourceAssocs = associationService.getEntitySourceAssocs(new ArrayList<>(nodeRefs), assocQName, datatype, true, null);
			for (EntitySourceAssoc assocRef : entitySourceAssocs) {
				nodesToKeep.add(assocRef.getDataListItemNodeRef());
			}
		}
		return nodesToKeep;
	}


	/**
	 * <p>buildDataListQueryFilter.</p>
	 *
	 * @param criteria a {@link java.util.Map} object
	 * @param filter a {@link fr.becpg.repo.search.impl.DataListSearchFilter} object
	 * @return a {@link fr.becpg.repo.search.AdvSearchQueryFilter} object
	 */
	private AdvSearchQueryFilter buildDataListQueryFilter(Map<String, String> criteria, DataListSearchFilter filter) {
		AdvSearchQueryFilter queryFilter = AdvSearchQueryFilter.empty();
		List<EntitySourceAssoc> entitySourceAssocs = null;
		List<EntitySourceAssoc> notEntitySourceAssocs = null;

		for (DataListSearchFilterField assocFilter : filter.getAssocsFilters()) {
			String propValue = assocFilter.getValue() != null ? assocFilter.getValue() : criteria.get(assocFilter.getHtmlId());
			if ((propValue != null) && !propValue.isBlank()) {
				boolean isOrOperator = "or".equals(assocFilter.getOperator()) || "not".equals(assocFilter.getOperator());
				List<EntitySourceAssoc> tmp = findSourceAssocs(new LineQuery(extractNodeRefs(propValue, isOrOperator), assocFilter.getAttributeQname(),
						assocFilter.getSourceTypeQname(), isOrOperator), criteria, filter);

				if ("not".equals(assocFilter.getOperator())) {
					if (notEntitySourceAssocs == null) {
						notEntitySourceAssocs = tmp;
					} else {
						merge(notEntitySourceAssocs, tmp);
					}
				} else if (entitySourceAssocs == null) {
					entitySourceAssocs = tmp;
				} else {
					merge(entitySourceAssocs, tmp);
				}
			}
		}

		if (entitySourceAssocs != null) {
			queryFilter.retainIncludeIds(entitySourceAssocs.stream().map(EntitySourceAssoc::getEntityNodeRef).collect(Collectors.toSet()));
		}
		if (notEntitySourceAssocs != null) {
			queryFilter.addExcludeIds(notEntitySourceAssocs.stream().map(EntitySourceAssoc::getEntityNodeRef).collect(Collectors.toSet()));
		}
		return queryFilter;
	}

	/**
	 * <p>buildCollectionQueryFilter.</p>
	 *
	 * @param criteria a {@link java.util.Map} object
	 * @return a {@link fr.becpg.repo.search.AdvSearchQueryFilter} object
	 */
	private AdvSearchQueryFilter buildCollectionQueryFilter(Map<String, String> criteria) {
		AdvSearchQueryFilter queryFilter = AdvSearchQueryFilter.empty();
		if (criteria.containsKey(CRITERIA_PRODUCT_COLLECTIONS)) {
			String propValue = criteria.get(CRITERIA_PRODUCT_COLLECTIONS);
			if ((propValue != null) && !propValue.isBlank()) {
				Set<NodeRef> retainNodes = new HashSet<>();
				for (NodeRef nodeRef : extractNodeRefs(propValue, false)) {
					ProductCollectionData productCollection = (ProductCollectionData) alfrescoRepository.findOne(nodeRef);
					for (ProductListDataItem dataItem : productCollection.getProductList()) {
						if (dataItem.getProduct() != null) {
							retainNodes.add(dataItem.getProduct());
						}
					}
				}
				queryFilter.retainIncludeIds(retainNodes);
			}
		}
		return queryFilter;
	}

	/**
	 * <p>buildWUsedQueryFilter.</p>
	 *
	 * @param criteria a {@link java.util.Map} object
	 * @param criteriaAssocString a {@link java.lang.String} object
	 * @param criteriaAssoc a {@link org.alfresco.service.namespace.QName} object
	 * @return a {@link fr.becpg.repo.search.AdvSearchQueryFilter} object
	 */
	private AdvSearchQueryFilter buildWUsedQueryFilter(Map<String, String> criteria, String criteriaAssocString, QName criteriaAssoc) {
		AdvSearchQueryFilter queryFilter = AdvSearchQueryFilter.empty();
		if (criteria.containsKey(criteriaAssocString)) {
			String propValue = criteria.get(criteriaAssocString);
			if ((propValue != null) && !propValue.isBlank()) {
				List<NodeRef> toFilterByNodes = extractNodeRefs(propValue, false);
				if (!toFilterByNodes.isEmpty()) {
					MultiLevelListData ret = wUsedListService.getWUsedEntity(toFilterByNodes, WUsedOperator.OR, criteriaAssoc, -1);
					if (ret != null) {
						queryFilter.retainIncludeIds(new HashSet<>(ret.getAllChilds()));
					} else {
						queryFilter.retainIncludeIds(new HashSet<>());
					}
				}
			}
		}
		return queryFilter;
	}

	/**
	 * <p>buildSpecificationQueryFilter.</p>
	 *
	 * @param criteria a {@link java.util.Map} object
	 * @return a {@link fr.becpg.repo.search.AdvSearchQueryFilter} object
	 */
	private AdvSearchQueryFilter buildSpecificationQueryFilter(Map<String, String> criteria) {
		AdvSearchQueryFilter queryFilter = AdvSearchQueryFilter.empty();
		if (criteria.containsKey(CRITERIA_NOTRESPECTED_SPECIFICATIONS)) {
			String propValue = criteria.get(CRITERIA_NOTRESPECTED_SPECIFICATIONS);
			if ((propValue != null) && !propValue.isBlank()) {
				Set<NodeRef> retainNodes = new HashSet<>();
				for (NodeRef nodeRef : extractNodeRefs(propValue, false)) {
					ProductSpecificationData productSpecificationData = (ProductSpecificationData) alfrescoRepository.findOne(nodeRef);
					for (SpecCompatibilityDataItem dataItem : productSpecificationData.getSpecCompatibilityList()) {
						if (dataItem.getSourceItem() != null) {
							retainNodes.add(dataItem.getSourceItem());
						}
					}
				}
				queryFilter.retainIncludeIds(retainNodes);
			}
		}
		if (criteria.containsKey(CRITERIA_RESPECTED_SPECIFICATIONS)) {
			String propValue = criteria.get(CRITERIA_RESPECTED_SPECIFICATIONS);
			if ((propValue != null) && !propValue.isBlank()) {
				Set<NodeRef> excludedNodes = new HashSet<>();
				for (NodeRef nodeRef : extractNodeRefs(propValue, false)) {
					ProductSpecificationData productSpecificationData = (ProductSpecificationData) alfrescoRepository.findOne(nodeRef);
					for (SpecCompatibilityDataItem dataItem : productSpecificationData.getSpecCompatibilityList()) {
						if (dataItem.getSourceItem() != null) {
							excludedNodes.add(dataItem.getSourceItem());
						}
					}
				}
				queryFilter.addExcludeIds(excludedNodes);
			}
		}
		return queryFilter;
	}

	/**
	 * <p>getSearchNodesByCollectionCriteria.</p>
	 *
	 * @param nodes a {@link java.util.List} object
	 * @param criteria a {@link java.util.Map} object
	 */
	private void getSearchNodesByCollectionCriteria(List<NodeRef> nodes, Map<String, String> criteria) {

		StopWatch watch = null;
		if (logger.isDebugEnabled()) {
			watch = new StopWatch();
			watch.start();
		}

		if (criteria.containsKey(CRITERIA_PRODUCT_COLLECTIONS)) {

			String propValue = criteria.get(CRITERIA_PRODUCT_COLLECTIONS);
			if ((propValue != null) && !propValue.isBlank()) {
				Set<NodeRef> retainNodes = new HashSet<>();
				for (NodeRef nodeRef : extractNodeRefs(propValue, false)) {
					ProductCollectionData productCollection = (ProductCollectionData) alfrescoRepository.findOne(nodeRef);
					for (ProductListDataItem dataItem : productCollection.getProductList()) {
						if ((dataItem.getProduct() != null)) {
							retainNodes.add(dataItem.getProduct());

						}
					}
				}
				nodes.retainAll(retainNodes);
			}
		}

		if (logger.isDebugEnabled() && (watch != null)) {
			watch.stop();
			logger.debug("getSearchNodesByCollectionCriteria executed in  " + watch.getTotalTimeSeconds() + " seconds - size after " + nodes.size());
		}

	}

	/**
	 * <p>getSearchNodesByListCriteria.</p>
	 *
	 * @param nodes a {@link java.util.List} object
	 * @param criteria a {@link java.util.Map} object
	 * @param filter a {@link fr.becpg.repo.search.impl.DataListSearchFilter} object
	 * @return a {@link java.util.List} object
	 */
	private List<NodeRef> getSearchNodesByListCriteria(List<NodeRef> nodes, Map<String, String> criteria, DataListSearchFilter filter) {

		if (nodes.isEmpty()) {
			return nodes;
		}

		StopWatch watch = null;
		if (logger.isDebugEnabled()) {
			watch = new StopWatch();
			watch.start();
		}

		List<EntitySourceAssoc> entitySourceAssocs = null;
		List<EntitySourceAssoc> notEntitySourceAssocs = null;
		Set<NodeRef> entities = new HashSet<>();

		for (DataListSearchFilterField assocFilter : filter.getAssocsFilters()) {
			String propValue = null;

			if (assocFilter.getValue() != null) {
				propValue = assocFilter.getValue();
			} else {
				propValue = criteria.get(assocFilter.getHtmlId());
			}

			if ((propValue != null) && !propValue.isBlank()) {

				boolean isOrOperator = "or".equals(assocFilter.getOperator()) || "not".equals(assocFilter.getOperator());

				List<EntitySourceAssoc> tmp = findSourceAssocs(new LineQuery(extractNodeRefs(propValue, isOrOperator), assocFilter.getAttributeQname(),
						assocFilter.getSourceTypeQname(), isOrOperator), criteria, filter);

				if ("not".equals(assocFilter.getOperator())) {

					if (notEntitySourceAssocs == null) {
						notEntitySourceAssocs = tmp;
					} else {
						merge(notEntitySourceAssocs, tmp);
					}

				} else {

					if (entitySourceAssocs == null) {
						entitySourceAssocs = tmp;
					} else {
						merge(entitySourceAssocs, tmp);
					}
				}

				if (logger.isDebugEnabled()) {
					logger.debug("Found dataList items to filter: " + assocFilter.getAttributeQname() + ", size:  " + tmp.size()
							+ " items, operator: " + assocFilter.getOperator());
				}
			}
		}

		if (entitySourceAssocs != null) {

			Set<NodeRef> nodesSet = new HashSet<>(nodes);
			for (EntitySourceAssoc assocRef : entitySourceAssocs) {

				if (nodesSet.contains(assocRef.getEntityNodeRef())) {
					entities.add(assocRef.getEntityNodeRef());
				}
			}

			nodes.retainAll(entities);

		}

		if (notEntitySourceAssocs != null) {
			nodes.removeAll(notEntitySourceAssocs.stream().map(EntitySourceAssoc::getEntityNodeRef).collect(Collectors.toSet()));

		}

		if (logger.isDebugEnabled() && (watch != null)) {
			watch.stop();
			logger.debug("getSearchNodesByListCriteria " + filter.getName() + " executed in  " + watch.getTotalTimeSeconds()
					+ " seconds - size after " + nodes.size());
		}

		return nodes;

	}

	/**
	 * Builds the line property conditions of a data list filter.
	 *
	 * @param criteria the advanced search criteria
	 * @param filter the data list filter
	 * @param attributeReplacements the properties searched instead of the filter ones, none for the filter properties
	 * @return the line conditions
	 */
	private List<AssociationCriteriaFilter> buildCriteriaFilters(Map<String, String> criteria, DataListSearchFilter filter, Map<QName, QName> attributeReplacements) {
		List<AssociationCriteriaFilter> criteriaFilters = new ArrayList<>();

		for (DataListSearchFilterField propFilter : filter.getPropFilters()) {

			String criteriaValue = null;

			if (propFilter.getValue() != null) {
				criteriaValue = propFilter.getValue();
			} else {
				criteriaValue = criteria.get(propFilter.getHtmlId());
			}

			if ((criteriaValue != null) && !criteriaValue.isBlank()) {
				QName attributeQName = attributeReplacements.getOrDefault(propFilter.getAttributeQname(), propFilter.getAttributeQname());

				PropertyDefinition propertyDef = entityDictionaryService.getProperty(attributeQName);
				if (propertyDef != null) {
					
					criteriaValue = cleanValueForDB(criteriaValue);

					AssociationCriteriaFilter criteriaFilter = new AssociationCriteriaFilter(attributeQName, criteriaValue,
							(propFilter.getHtmlId() != null) && propFilter.getHtmlId().contains("-range") ? AssociationCriteriaFilterMode.RANGE
									: AssociationCriteriaFilterMode.EQUALS);

					criteriaFilters.add(criteriaFilter);

				}

			}

		}
		return criteriaFilters;
	}

	/**
	 * <p>cleanValueForDB.</p>
	 *
	 * @param criteriaValue a {@link java.lang.String} object
	 * @return a {@link java.lang.String} object
	 */
	private String cleanValueForDB(String criteriaValue) {
		if (criteriaValue != null && criteriaValue.startsWith("=")) {
			return criteriaValue.substring(1);
		}
		return criteriaValue;
	}

	/**
	 * <p>merge.</p>
	 *
	 * @param sources a {@link java.util.List} object
	 * @param targets a {@link java.util.List} object
	 */
	private void merge(List<EntitySourceAssoc> sources, List<EntitySourceAssoc> targets) {

		Iterator<EntitySourceAssoc> e = sources.iterator();
		while (e.hasNext()) {
			EntitySourceAssoc source = e.next();

			boolean contains = false;
			for (EntitySourceAssoc target : targets) {
				if (target.getDataListItemNodeRef().equals(source.getDataListItemNodeRef())
						&& target.getEntityNodeRef().equals(source.getEntityNodeRef())) {
					contains = true;
					break;
				}
			}

			if (!contains) {
				e.remove();
			}

		}

	}

	/** {@inheritDoc} */
	@Override
	public Set<String> getIgnoredFields(QName datatype, SearchConfig searchConfig) {
		Set<String> ret = new HashSet<>();
		if ((datatype != null) && entityDictionaryService.isSubClass(datatype, BeCPGModel.TYPE_ENTITY_V2)) {
			ret.add(CRITERIA_PACKAGING_LIST_PRODUCT);
			ret.add(CRITERIA_PROCESS_LIST_RESSOURCE);
			ret.add(CRITERIA_COMPO_LIST_PRODUCT);
			ret.add(CRITERIA_PRODUCT_COLLECTIONS);
			ret.add(CRITERIA_NOTRESPECTED_SPECIFICATIONS);
			ret.add(CRITERIA_RESPECTED_SPECIFICATIONS);
			ret.addAll(searchConfig.getKeysToExclude());
			ret.addAll(AdvSearchService.IGNORED_FIELDS);
		}
		return ret;
	}

	/**
	 * Take in account criteria on associations (ie :
	 * assoc_bcpg_supplierAssoc_added)
	 *
	 * @param datatype a {@link org.alfresco.service.namespace.QName} object
	 * @return filtered list of nodes by associations
	 * @param searchConfig a {@link fr.becpg.repo.search.impl.SearchConfig} object
	 * @param nodes a {@link java.util.List} object
	 * @param criteria a {@link java.util.Map} object
	 */
	private List<NodeRef> filterByAssociations(SearchConfig searchConfig, List<NodeRef> nodes, QName datatype, Map<String, String> criteria) {

		if (nodes.isEmpty()) {
			return nodes;
		}

		StopWatch watch = null;
		if (logger.isDebugEnabled()) {
			watch = new StopWatch();
			watch.start();
		}
		Set<NodeRef> nodesToKeepOr = new HashSet<>();
		boolean hasOrOperand = false;

		for (Map.Entry<String, String> criterion : criteria.entrySet()) {

			String key = criterion.getKey();
			String propValue = criterion.getValue();

			// association
			if (key.startsWith("assoc_") && !propValue.isEmpty()) {

				String assocName = key.substring(6);
				if (assocName.endsWith("_added")) {
					if (!getIgnoredFields(datatype, searchConfig).contains(key)) {

						boolean isOROperand = false;

						if (assocName.endsWith("_or_added")) {
							isOROperand = true;
							hasOrOperand = true;
							assocName = assocName.substring(0, assocName.length() - 9);
						} else {

							assocName = assocName.substring(0, assocName.length() - 6);
						}
						assocName = assocName.replace("_", ":");
						QName assocQName = QName.createQName(assocName, namespaceService);

						String[] arrValues = propValue.split(RepoConsts.MULTI_VALUES_SEPARATOR);
						Set<NodeRef> nodesToKeep = new HashSet<>();

						Set<NodeRef> nodeRefs = new HashSet<>();

						for (String strNodeRef : arrValues) {
							NodeRef nodeRef = new NodeRef(strNodeRef);
							if (nodeService.exists(nodeRef)) {

								nodeRefs.add(nodeRef);

								if (nodeService.getType(nodeRef).equals(ContentModel.TYPE_PERSON)) {
									for (ChildAssociationRef assoc : nodeService.getParentAssocs(nodeRef, ContentModel.ASSOC_MEMBER,
											RegexQNamePattern.MATCH_ALL)) {
										nodeRefs.add(assoc.getParentRef());

									}
								}

							}
						}

						if (!nodeRefs.isEmpty()) {

							List<EntitySourceAssoc> entitySourceAssocs = associationService.getEntitySourceAssocs(new ArrayList<>(nodeRefs),
									assocQName, datatype, true, null);
							for (EntitySourceAssoc assocRef : entitySourceAssocs) {
								nodesToKeep.add(assocRef.getDataListItemNodeRef());
							}
						}

						if (!isOROperand) {
							nodes.retainAll(nodesToKeep);
						} else {
							nodesToKeepOr.addAll(nodesToKeep);
						}
					}
				}
			}
		}

		if (hasOrOperand) {
			nodes.retainAll(nodesToKeepOr);
		}

		if (logger.isDebugEnabled() && (watch != null)) {
			watch.stop();
			logger.debug("filterByAssociations executed in  " + watch.getTotalTimeSeconds() + " seconds - size after " + nodes.size());
		}

		return nodes;
	}

	/**
	 * <p>extractNodeRefs.</p>
	 *
	 * @param propValue a {@link java.lang.String} object
	 * @param isOrOperator a boolean
	 * @return a {@link java.util.List} object
	 */
	private List<NodeRef> extractNodeRefs(String propValue, boolean isOrOperator) {
		String[] arrValues = propValue.split(RepoConsts.MULTI_VALUES_SEPARATOR);
		List<NodeRef> ret = new ArrayList<>();

		for (String strNodeRef : arrValues) {

			if (!strNodeRef.isBlank()) {

				NodeRef nodeRef = new NodeRef(strNodeRef);

				if (nodeService.exists(nodeRef)) {
					ret.add(nodeRef);
					if (isOrOperator) {
						if (logger.isDebugEnabled()) {
							int size = associationService.getSourcesAssocs(nodeRef, BeCPGModel.ASSOC_LINKED_SEARCH_ASSOCIATION).size();
							if (size > 0) {
								logger.debug("Found linked  associated search to add :" + size);
							}

						}

						ret.addAll(associationService.getSourcesAssocs(nodeRef, BeCPGModel.ASSOC_LINKED_SEARCH_ASSOCIATION));
					}
				}
			}

		}

		return ret;
	}

	/**
	 * <p>getSearchNodesBySpecificationCriteria.</p>
	 *
	 * @param nodes a {@link java.util.List} object
	 * @param criteria a {@link java.util.Map} object
	 * @return a {@link java.util.List} object
	 */
	private List<NodeRef> getSearchNodesBySpecificationCriteria(List<NodeRef> nodes, Map<String, String> criteria) {

		if (nodes.isEmpty()) {
			return nodes;
		}

		StopWatch watch = null;
		if (logger.isDebugEnabled()) {
			watch = new StopWatch();
			watch.start();
		}

		if (criteria.containsKey(CRITERIA_NOTRESPECTED_SPECIFICATIONS)) {

			String propValue = criteria.get(CRITERIA_NOTRESPECTED_SPECIFICATIONS);
			if ((propValue != null) && !propValue.isBlank()) {
				for (NodeRef nodeRef : extractNodeRefs(propValue, false)) {

					ProductSpecificationData productSpecificationData = (ProductSpecificationData) alfrescoRepository.findOne(nodeRef);
					Set<NodeRef> retainNodes = new HashSet<>();
					for (NodeRef productNodeRef : nodes) {
						boolean retain = false;
						for (SpecCompatibilityDataItem dataItem : productSpecificationData.getSpecCompatibilityList()) {
							if ((dataItem.getSourceItem() != null) && dataItem.getSourceItem().equals(productNodeRef)) {
								retain = true;
								break;
							}

						}
						if (retain) {
							retainNodes.add(productNodeRef);
						}

					}
					nodes.retainAll(retainNodes);

				}

			}
		}

		if (criteria.containsKey(CRITERIA_RESPECTED_SPECIFICATIONS)) {

			String propValue = criteria.get(CRITERIA_RESPECTED_SPECIFICATIONS);
			if ((propValue != null) && !propValue.isEmpty()) {
				for (NodeRef nodeRef : extractNodeRefs(propValue, false)) {
					ProductSpecificationData productSpecificationData = (ProductSpecificationData) alfrescoRepository.findOne(nodeRef);
					Set<NodeRef> removedNodes = new HashSet<>();
					for (NodeRef productNodeRef : nodes) {
						boolean remove = false;
						for (SpecCompatibilityDataItem dataItem : productSpecificationData.getSpecCompatibilityList()) {
							if ((dataItem.getSourceItem() != null) && dataItem.getSourceItem().equals(productNodeRef)) {
								remove = true;
								break;
							}

						}
						if (remove) {
							removedNodes.add(productNodeRef);
						}

					}
					nodes.removeAll(removedNodes);

				}
			}

		}

		if (logger.isDebugEnabled() && (watch != null)) {
			watch.stop();
			logger.debug(
					"getSearchNodesBySpecificationCriteria executed in  " + watch.getTotalTimeSeconds() + " seconds - size after " + nodes.size());
		}

		return nodes;

	}

	/**
	 * <p>getSearchNodesByWUsedCriteria.</p>
	 *
	 * @param nodes a {@link java.util.List} object
	 * @param criteria a {@link java.util.Map} object
	 * @param criteriaAssocString a {@link java.lang.String} object
	 * @param criteriaAssoc a {@link org.alfresco.service.namespace.QName} object
	 * @return a {@link java.util.List} object
	 */
	private List<NodeRef> getSearchNodesByWUsedCriteria(List<NodeRef> nodes, Map<String, String> criteria, String criteriaAssocString,
			QName criteriaAssoc) {

		StopWatch watch = null;
		if (logger.isDebugEnabled()) {
			watch = new StopWatch();
			watch.start();
		}

		if (criteria.containsKey(criteriaAssocString)) {

			String propValue = criteria.get(criteriaAssocString);

			if ((propValue != null) && !propValue.isBlank()) {

				List<NodeRef> toFilterByNodes = extractNodeRefs(propValue, false);

				if (!toFilterByNodes.isEmpty()) {

					MultiLevelListData ret = wUsedListService.getWUsedEntity(toFilterByNodes, WUsedOperator.OR, criteriaAssoc, -1);
					if (ret != null) {
						nodes.retainAll(new HashSet<>(ret.getAllChilds()));
					}
				}
			}

		}

		if (logger.isDebugEnabled() && (watch != null)) {
			watch.stop();
			logger.debug(criteriaAssocString + " getSearchNodesByWUsedCriteria executed in  " + watch.getTotalTimeSeconds() + " seconds - size after "
					+ nodes.size());
		}

		return nodes;
	}

	/** {@inheritDoc} */
	@Override
	public boolean isSearchFiltered(Map<String, String> criteria) {

		if (criteria != null) {
			for (Map.Entry<String, String> criterion : criteria.entrySet()) {
				String key = criterion.getKey();
				String value = criterion.getValue();
				// association
				if (key.startsWith("assoc_") && (value != null) && !value.isEmpty()) {
					return true;
				}
			}
		}
		return false;
	}

}
