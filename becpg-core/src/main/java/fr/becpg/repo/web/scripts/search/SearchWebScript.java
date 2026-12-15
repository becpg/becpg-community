/*
 *
 */
package fr.becpg.repo.web.scripts.search;

import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.alfresco.query.PagingResults;
import org.alfresco.repo.dictionary.constraint.ListOfValuesConstraint;
import org.alfresco.service.ServiceRegistry;
import org.alfresco.service.cmr.dictionary.ClassAttributeDefinition;
import org.alfresco.service.cmr.dictionary.ConstraintDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptException;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;
import org.springframework.util.StopWatch;

import fr.becpg.repo.helper.AttributeExtractorService;
import fr.becpg.repo.helper.SiteHelper;
import fr.becpg.repo.helper.extractors.BlogDataExtractor;
import fr.becpg.repo.helper.extractors.CalendarDataExtractor;
import fr.becpg.repo.helper.extractors.ContentDataExtractor;
import fr.becpg.repo.helper.extractors.DataListDataExtractor;
import fr.becpg.repo.helper.extractors.ForumDataExtractor;
import fr.becpg.repo.helper.extractors.LinkDataExtractor;
import fr.becpg.repo.helper.extractors.NodeDataExtractor;
import fr.becpg.repo.helper.extractors.WikiDataExtractor;
import fr.becpg.repo.helper.impl.AttributeExtractorField;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.search.AdvSearchResults;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.search.PaginatedSearchCache;
import fr.becpg.repo.search.SearchWarning;
import fr.becpg.repo.search.SearchWarningJson;
import fr.becpg.repo.search.index.FacetBucket;
import fr.becpg.repo.search.index.IndexFacet;
import fr.becpg.repo.search.index.IndexFacetResolver;
import fr.becpg.repo.search.index.IndexPageRequest;
import fr.becpg.repo.web.scripts.WebscriptHelper;

/**
 * Webscript that send the result of a search
 *
 * @author matthieu
 * @version $Id: $Id
 */
public class SearchWebScript extends AbstractSearchWebScript {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(SearchWebScript.class);

	/** Properties to count over the whole result list, comma separated prefixed names */
	static final String PARAM_FACET_FIELDS = "facetFields";

	private static final int FIRST_PAGE = 1;

	private static final String FACET_FIELD_SEPARATOR = ",";

	private static final int MAX_FACET_VALUES = 15;

	private static final int DEFAULT_PAGE_SIZE = 25;

	private static final String PARAM_QUERY_EXECUTION_ID = "queryExecutionId";

	/**
	 * Cursor of the next page on the Elasticsearch subsystem, returned with a page and sent back to read the next one
	 * with search_after.
	 */
	static final String PARAM_PAGE_CURSOR = "pageCursor";

	private static final String FACETS = "facets";

	private ServiceRegistry serviceRegistry;

	private AttributeExtractorService attributeExtractorService;

	private PaginatedSearchCache paginatedSearchCache;

	/**
	 * <p>Setter for the field <code>paginatedSearchCache</code>.</p>
	 *
	 * @param paginatedSearchCache the paginatedSearchCache to set
	 */
	public void setPaginatedSearchCache(PaginatedSearchCache paginatedSearchCache) {
		this.paginatedSearchCache = paginatedSearchCache;
	}

	/**
	 * <p>Setter for the field <code>attributeExtractorService</code>.</p>
	 *
	 * @param attributeExtractorService the propertyService to set
	 */
	public void setAttributeExtractorService(AttributeExtractorService attributeExtractorService) {
		this.attributeExtractorService = attributeExtractorService;
	}

	/**
	 * <p>Setter for the field <code>serviceRegistry</code>.</p>
	 *
	 * @param serviceRegistry
	 *            the serviceRegistry to set
	 */
	public void setServiceRegistry(ServiceRegistry serviceRegistry) {
		this.serviceRegistry = serviceRegistry;
	}

	/** {@inheritDoc} */
	@Override
	public void execute(WebScriptRequest req, WebScriptResponse res) throws IOException {

		StopWatch watch = null;
		if (logger.isDebugEnabled()) {
			watch = new StopWatch();
			watch.start();
			logger.debug("SearchWebScript executeImpl()");
		}

		Integer page = getNumParameter(req, PARAM_PAGE);
		Integer pageSize = getNumParameter(req, PARAM_PAGE_SIZE);
		SearchPaging paging = new SearchPaging(page != null ? page : FIRST_PAGE, pageSize != null ? pageSize : DEFAULT_PAGE_SIZE,
				getNumParameter(req, PARAM_MAX_RESULTS), WebscriptHelper.extractMetadataFields(req), req.getParameter(PARAM_QUERY_EXECUTION_ID));

		try {
			List<QName> facetFields = paging.page() == FIRST_PAGE ? parseFacetFields(req.getParameter(PARAM_FACET_FIELDS)) : List.of();
			JSONObject ret = isPagedOnIndex(req, facetFields) ? searchPageOnIndex(req, paging, facetFields) : searchWithCache(req, paging, facetFields);

			res.setContentType("application/json");
			res.setContentEncoding("UTF-8");
			res.getWriter().write(ret.toString(3));

		} catch (JSONException e) {
			// Keep the cause: this catch also fires when the "query" parameter is not the expected
			// JSON criteria object, and the bare "Unable to serialize JSON" message sent the reader
			// looking for a serialization bug instead of a malformed request.
			throw new WebScriptException(Status.STATUS_BAD_REQUEST, "Unable to read the search criteria: " + e.getMessage(), e);
		} finally {
			if (logger.isDebugEnabled() && watch!=null) {
				watch.stop();
				logger.debug("SearchWebScript execute in " + watch.getTotalTimeSeconds() + "s");
			}

		}

	}

	/**
	 * The paging parameters of a search request.
	 *
	 * @param page the page number, from 1
	 * @param pageSize the number of results of a page
	 * @param maxResults the maximum number of results of the whole list, may be null
	 * @param metadataFields the fields to extract for each result
	 * @param queryExecutionId the identifier of the result list returned with a previous page, may be null
	 */
	private record SearchPaging(int page, int pageSize, Integer maxResults, List<AttributeExtractorField> metadataFields, String queryExecutionId) {
	}

	/**
	 * Tells whether the page is read from the index: on the Elasticsearch subsystem, when every requested facet is one
	 * the index counts.
	 */
	private boolean isPagedOnIndex(WebScriptRequest req, List<QName> facetFields) throws JSONException {
		if (!BeCPGQueryBuilder.isIndexQuerySupported()) {
			return false;
		}
		QName datatype = prepareSearch(req).datatype();
		IndexFacetResolver resolver = newFacetResolver();
		for (QName field : facetFields) {
			if (resolver.resolve(field, datatype, MAX_FACET_VALUES).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Reads one page from the index: the first page and the pages reached through the cursor of the previous one with
	 * search_after, the facets in the same request. The whole result list, which the actions on all pages read, is
	 * only searched when such an action asks for it.
	 *
	 * @param req the search request
	 * @param paging the paging parameters
	 * @param facetFields the fields to count, on the first page
	 * @return the response
	 * @throws JSONException when the criteria cannot be read
	 */
	private JSONObject searchPageOnIndex(WebScriptRequest req, SearchPaging paging, List<QName> facetFields) throws JSONException {
		SearchQuery searchQuery = prepareSearch(req);
		Map<QName, IndexFacet> indexFacets = requestIndexFacets(searchQuery, facetFields);
		IndexPageRequest pageRequest = IndexPageRequest.of(paging.page(), paging.pageSize(), req.getParameter(PARAM_PAGE_CURSOR));
		PagingResults<NodeRef> results = advSearchService.queryAdvSearchPage(searchQuery.datatype(), searchQuery.queryBuilder(), searchQuery.criteria(),
				pageRequest);
		JSONObject ret = processResults(results.getPage(), paging.metadataFields());
		putPaging(ret, paging, results.getTotalResultCount().getFirst(), storeWholeSearch(req, paging));
		if (results.getQueryExecutionId() != null) {
			ret.put(PARAM_PAGE_CURSOR, results.getQueryExecutionId());
		}
		if (paging.page() == FIRST_PAGE) {
			ret.put(FACETS, facetsToJson(countFacets(results.getPage(), facetFields, indexFacets, searchQuery.queryBuilder().getFacets())));
		}
		SearchWarningJson.putWarnings(ret, searchQuery.queryBuilder().getWarnings());
		return ret;
	}

	/**
	 * Gives the identifier of the whole result list: the one of the previous page, or a new one whose search runs when
	 * an action on all pages reads it.
	 */
	private String storeWholeSearch(WebScriptRequest req, SearchPaging paging) throws JSONException {
		if ((paginatedSearchCache == null) || isKnownSearch(paging.queryExecutionId())) {
			return paging.queryExecutionId();
		}
		SearchQuery wholeQuery = prepareSearch(req);
		int maxResults = paging.maxResults() != null ? paging.maxResults() : RepoConsts.MAX_RESULTS_256;
		return paginatedSearchCache.storeSearchQuery(
				() -> advSearchService.queryAdvSearch(wholeQuery.datatype(), wholeQuery.queryBuilder(), wholeQuery.criteria(), maxResults));
	}

	private boolean isKnownSearch(String queryExecutionId) {
		return (queryExecutionId != null) && !queryExecutionId.isEmpty() && paginatedSearchCache.containsSearch(queryExecutionId);
	}

	/**
	 * Runs the search up to its maximum number of results, keeps the list in the paginated search cache and cuts the
	 * page from it, as on Solr.
	 *
	 * @param req the search request
	 * @param paging the paging parameters
	 * @param facetFields the fields to count, on the first page
	 * @return the response
	 * @throws JSONException when the criteria cannot be read
	 */
	private JSONObject searchWithCache(WebScriptRequest req, SearchPaging paging, List<QName> facetFields) throws JSONException {
		String queryExecutionId = paging.queryExecutionId();
		List<NodeRef> results = null;
		List<SearchFacetCounter.Facet> facets = null;
		List<SearchWarning> warnings = List.of();
		if (queryExecutionId != null && !queryExecutionId.isEmpty() && paginatedSearchCache != null) {
			results = paginatedSearchCache.getSearchResults(queryExecutionId);
		}
		if (results == null) {
			FacetedResults searched = search(req, paging.maxResults(), facetFields);
			results = searched.nodes();
			facets = searched.facets();
			warnings = searched.warnings();
			if (paginatedSearchCache != null) {
				queryExecutionId = paginatedSearchCache.storeSearchResults(results);
			}
		}
		if (facets == null) {
			facets = countFacets(results, facetFields, Map.of(), Map.of());
		}
		int size = results.size();
		List<NodeRef> pageNodes = size > 0 ? results.subList(Math.max((paging.page() - 1) * paging.pageSize(), 0), Math.min(paging.page() * paging.pageSize(), size))
				: results;
		JSONObject ret = processResults(pageNodes, paging.metadataFields());
		putPaging(ret, paging, size, queryExecutionId);
		if (paging.page() == FIRST_PAGE) {
			ret.put(FACETS, facetsToJson(facets));
		}
		SearchWarningJson.putWarnings(ret, warnings);
		return ret;
	}

	private static void putPaging(JSONObject ret, SearchPaging paging, int fullListSize, String queryExecutionId) throws JSONException {
		ret.put("page", paging.page());
		ret.put("pageSize", paging.pageSize());
		ret.put("fullListSize", fullListSize);
		if (queryExecutionId != null) {
			ret.put(PARAM_QUERY_EXECUTION_ID, queryExecutionId);
		}
	}

	private IndexFacetResolver newFacetResolver() {
		return new IndexFacetResolver(serviceRegistry.getDictionaryService(), serviceRegistry.getNamespaceService());
	}

	/**
	 * {@inheritDoc}
	 *
	 * The facets of the first page read a property on every node found.
	 */
	@Override
	protected boolean readsEveryResult(WebScriptRequest req) {
		String facetFields = req.getParameter(PARAM_FACET_FIELDS);
		Integer page = getNumParameter(req, PARAM_PAGE);
		return facetFields != null && !facetFields.isBlank() && (page == null || page == FIRST_PAGE);
	}

	/**
	 * The nodes of a search, the facets of the requested fields and the warnings of the search.
	 *
	 * @param nodes the nodes found
	 * @param facets the facets, empty when none was requested
	 * @param warnings the warnings of the search, empty when the results are complete
	 */
	private record FacetedResults(List<NodeRef> nodes, List<SearchFacetCounter.Facet> facets, List<SearchWarning> warnings) {
	}

	/**
	 * Runs the search. On the Elasticsearch subsystem the facets the index can count are asked in the same request as
	 * the results; the others, and all of them when a plugin filtered the results afterwards, are counted over the
	 * result list.
	 *
	 * @param req the search request
	 * @param maxResults the maximum number of nodes, may be null
	 * @param facetFields the fields to count
	 * @return the nodes and the facets
	 * @throws JSONException when the criteria cannot be read
	 */
	private FacetedResults search(WebScriptRequest req, Integer maxResults, List<QName> facetFields) throws JSONException {
		SearchQuery searchQuery = prepareSearch(req);
		Map<QName, IndexFacet> indexFacets = requestIndexFacets(searchQuery, facetFields);
		AdvSearchResults results = advSearchService.queryAdvSearchResults(searchQuery.datatype(), searchQuery.queryBuilder(), searchQuery.criteria(),
				maxResults != null ? maxResults : RepoConsts.MAX_RESULTS_256);
		Map<String, List<FacetBucket>> buckets = results.filteredAfterQuery() ? Map.of() : searchQuery.queryBuilder().getFacets();
		return new FacetedResults(results.nodes(), countFacets(results.nodes(), facetFields, indexFacets, buckets), searchQuery.queryBuilder().getWarnings());
	}

	/**
	 * Asks the index for the facets it can count, on the Elasticsearch subsystem only.
	 *
	 * @param searchQuery the query receiving the facets
	 * @param facetFields the requested fields
	 * @return the index facet of each field the index counts
	 */
	private Map<QName, IndexFacet> requestIndexFacets(SearchQuery searchQuery, List<QName> facetFields) {
		Map<QName, IndexFacet> indexFacets = new LinkedHashMap<>();
		if (facetFields.isEmpty() || !BeCPGQueryBuilder.isIndexQuerySupported()) {
			return indexFacets;
		}
		IndexFacetResolver resolver = newFacetResolver();
		for (QName field : facetFields) {
			Optional<IndexFacet> indexFacet = resolver.resolve(field, searchQuery.datatype(), MAX_FACET_VALUES);
			indexFacet.ifPresent(facet -> {
				indexFacets.put(field, facet);
				searchQuery.queryBuilder().facet(facet);
			});
		}
		return indexFacets;
	}

	/**
	 * Gives the facets of the requested fields, from the index buckets when it counted them, over the whole result
	 * list otherwise.
	 *
	 * @param results the nodes found
	 * @param facetFields the requested fields
	 * @param indexFacets the facets asked to the index
	 * @param buckets the values counted by the index, by facet name
	 * @return the facets having at least one value, in the requested order
	 */
	private List<SearchFacetCounter.Facet> countFacets(List<NodeRef> results, List<QName> facetFields, Map<QName, IndexFacet> indexFacets,
			Map<String, List<FacetBucket>> buckets) {
		SearchFacetCounter counter = newFacetCounter();
		List<SearchFacetCounter.Facet> facets = new ArrayList<>(facetFields.size());
		for (QName field : facetFields) {
			IndexFacet indexFacet = indexFacets.get(field);
			if ((indexFacet != null) && buckets.containsKey(indexFacet.name())) {
				counter.toFacet(field, buckets.get(indexFacet.name())).ifPresent(facets::add);
			} else {
				facets.addAll(counter.count(results, List.of(field)));
			}
		}
		return facets;
	}

	private SearchFacetCounter newFacetCounter() {
		NodeService nodeService = serviceRegistry.getNodeService();
		return new SearchFacetCounter((nodeRef, field) -> nodeService.exists(nodeRef) ? nodeService.getProperty(nodeRef, field) : null,
				this::getFacetValueLabel, MAX_FACET_VALUES);
	}

	/**
	 * Reads the requested fields: properties, and on the Elasticsearch subsystem associations too, which only the index
	 * counts.
	 *
	 * @param facetFields the requested fields, comma separated prefixed names, may be null
	 * @return the known fields
	 */
	private List<QName> parseFacetFields(String facetFields) {
		List<QName> fields = new ArrayList<>();
		if (facetFields == null || facetFields.isBlank()) {
			return fields;
		}
		NamespaceService namespaceService = serviceRegistry.getNamespaceService();
		for (String field : facetFields.split(FACET_FIELD_SEPARATOR)) {
			QName qName = QName.createQName(field.trim(), namespaceService);
			if (isFacetField(qName)) {
				fields.add(qName);
			}
		}
		return fields;
	}

	private boolean isFacetField(QName qName) {
		DictionaryService dictionaryService = serviceRegistry.getDictionaryService();
		return (dictionaryService.getProperty(qName) != null)
				|| ((dictionaryService.getAssociation(qName) != null) && BeCPGQueryBuilder.isIndexQuerySupported());
	}

	/**
	 * Gives a facet value as the user reads it: the name of a node, the label of a list of
	 * values, the value itself otherwise.
	 */
	private String getFacetValueLabel(QName field, Serializable value) {
		if (value instanceof NodeRef nodeRef) {
			return serviceRegistry.getNodeService().exists(nodeRef) ? attributeExtractorService.extractPropName(nodeRef) : null;
		}
		PropertyDefinition propertyDef = serviceRegistry.getDictionaryService().getProperty(field);
		if (propertyDef == null) {
			return null;
		}
		for (ConstraintDefinition constraintDef : propertyDef.getConstraints()) {
			if (constraintDef.getConstraint() instanceof ListOfValuesConstraint listConstraint) {
				return listConstraint.getDisplayLabel(value.toString(), serviceRegistry.getDictionaryService());
			}
		}
		return null;
	}

	private JSONArray facetsToJson(List<SearchFacetCounter.Facet> facets) throws JSONException {
		JSONArray json = new JSONArray();
		for (SearchFacetCounter.Facet facet : facets) {
			JSONObject jsonFacet = new JSONObject();
			jsonFacet.put("field", facet.field().toPrefixString(serviceRegistry.getNamespaceService()));
			jsonFacet.put("label", getFieldTitle(facet.field()));
			JSONArray values = new JSONArray();
			for (SearchFacetCounter.FacetValue value : facet.values()) {
				JSONObject jsonValue = new JSONObject();
				jsonValue.put("value", value.value());
				jsonValue.put("label", value.label());
				jsonValue.put("count", value.count());
				values.put(jsonValue);
			}
			jsonFacet.put("values", values);
			json.put(jsonFacet);
		}
		return json;
	}

	private String getFieldTitle(QName field) {
		DictionaryService dictionaryService = serviceRegistry.getDictionaryService();
		ClassAttributeDefinition definition = dictionaryService.getProperty(field);
		if (definition == null) {
			definition = dictionaryService.getAssociation(field);
		}
		return definition.getTitle(dictionaryService);
	}

	/**
	 * <p>getNumParameter.</p>
	 *
	 * @param req a {@link org.springframework.extensions.webscripts.WebScriptRequest} object
	 * @param paramName a {@link java.lang.String} object
	 * @return a {@link java.lang.Integer} object
	 */
	private Integer getNumParameter(WebScriptRequest req, String paramName) {
		String param = req.getParameter(paramName);

		Integer ret = null;
		if (param != null) {
			try {
				ret = Integer.parseInt(param);
			} catch (NumberFormatException e) {
				logger.error("Cannot parse page argument", e);
			}
		}
		return ret;
	}

	/**
	 * <p>processResults.</p>
	 *
	 * @param results a {@link java.util.List} object
	 * @param metadataFields a {@link java.util.List} object
	 * @return a {@link org.json.JSONObject} object
	 * @throws org.json.JSONException if any.
	 */
	private JSONObject processResults(List<NodeRef> results, List<AttributeExtractorField> metadataFields) throws JSONException {

		JSONArray items = new JSONArray();

		for (NodeRef nodeRef : results) {
			if (serviceRegistry.getNodeService().exists(nodeRef)
					&& (serviceRegistry.getPermissionService().hasPermission(nodeRef, "Read") == AccessStatus.ALLOWED)) {
				try {
					items.put(new JSONObject(getExtractor(nodeRef, metadataFields).extract(nodeRef)));
				} catch (RuntimeException e) {
					// One unextractable node must not cost the user the whole result page. Name it in
					// the log so the offending data can be found, and carry on with the other hits.
					logger.error("Skipping " + nodeRef + " in the search results: " + e.getMessage(), e);
				}
			}
		}

		JSONObject obj = new JSONObject();
		obj.put("items", items);
		return obj;

	}

	/**
	 * <p>getExtractor.</p>
	 *
	 * @param nodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param metadataFields a {@link java.util.List} object
	 * @return a {@link fr.becpg.repo.helper.extractors.NodeDataExtractor} object
	 */
	private NodeDataExtractor getExtractor(NodeRef nodeRef, List<AttributeExtractorField> metadataFields) {

		String path = serviceRegistry.getNodeService().getPath(nodeRef).toPrefixString(namespaceService);

		String container = SiteHelper.extractContainerId(path);
		if (container != null) {
			switch (container) {
			case "blog":
				return new BlogDataExtractor(serviceRegistry, attributeExtractorService);
			case "discussions":
				return new ForumDataExtractor(serviceRegistry, attributeExtractorService);
			case "calendar":
				return new CalendarDataExtractor(serviceRegistry, attributeExtractorService);
			case "wiki":
				return new WikiDataExtractor(serviceRegistry, attributeExtractorService);
			case "links":
				return new LinkDataExtractor(serviceRegistry, attributeExtractorService);
			case "dataLists":
				return new DataListDataExtractor(serviceRegistry, attributeExtractorService);
			default:
				return new ContentDataExtractor(metadataFields, serviceRegistry, attributeExtractorService);
			}
		}

		return new ContentDataExtractor(metadataFields, serviceRegistry, attributeExtractorService);

	}

}
