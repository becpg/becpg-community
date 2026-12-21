/*
 *
 */
package fr.becpg.repo.web.scripts.search;

import java.io.IOException;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.alfresco.query.PagingResults;
import org.alfresco.repo.dictionary.constraint.ListOfValuesConstraint;
import org.alfresco.repo.search.impl.solr.facet.SolrFacetProperties;
import org.alfresco.repo.search.impl.solr.facet.SolrFacetService;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.service.ServiceRegistry;
import org.alfresco.service.cmr.dictionary.ClassAttributeDefinition;
import org.alfresco.service.cmr.dictionary.ConstraintDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.namespace.NamespaceException;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.extensions.surf.util.I18NUtil;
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
import fr.becpg.repo.search.ContentAttributeField;
import fr.becpg.repo.search.PaginatedSearchCache;
import fr.becpg.repo.search.SearchWarning;
import fr.becpg.repo.search.SearchWarningJson;
import fr.becpg.repo.search.index.FacetBucket;
import fr.becpg.repo.search.index.IndexAggregation;
import fr.becpg.repo.search.index.IndexFacetResolver;
import fr.becpg.repo.search.index.IndexRangeFacet;
import fr.becpg.repo.search.index.IndexPageRequest;
import fr.becpg.repo.search.hybrid.HybridEntitySearchService;
import fr.becpg.repo.search.hybrid.SearchMode;
import fr.becpg.repo.web.scripts.search.DisjunctiveFacetCounter.CountedFacet;
import fr.becpg.repo.web.scripts.search.SearchResultRanker.RankingQuery;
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

	/** Set to true to count, after the facetFields, the filters of the Alfresco Search Manager */
	static final String PARAM_SEARCH_MANAGER_FACETS = "searchManagerFacets";

	private static final int FIRST_PAGE = 1;

	private static final String FACET_FIELD_SEPARATOR = ",";

	private static final int MAX_FACET_VALUES = SearchFacetRequestFactory.DEFAULT_MAX_VALUES;

	private static final int DEFAULT_PAGE_SIZE = 25;

	private static final String PARAM_QUERY_EXECUTION_ID = "queryExecutionId";

	/**
	 * Cursor of the next page on the Elasticsearch subsystem, returned with a page and sent back to read the next one
	 * with search_after.
	 */
	static final String PARAM_PAGE_CURSOR = "pageCursor";

	private static final String FACETS = "facets";

	private static final String FACET_FIELD = "field";

	private static final String FACET_LABEL = "label";

	private static final String FACET_LABEL_KEY = "labelKey";

	private static final String FACET_CRITERION = "criterion";

	private static final String FACET_VALUES = "values";

	private static final String FACET_VALUE = "value";

	private static final String FACET_COUNT = "count";

	private static final String FACET_SELECTED = "selected";

	private static final String FACET_MULTIPLE = "multiple";

	/** A facet counted over the search without its picked values only needs the buckets of the index. */
	private static final int FACET_COUNT_RESULTS = 1;

	/** The ranking asked by the user: lexical (default), hybrid or semantic. */
	static final String PARAM_MODE = "mode";

	private static final String SEARCH_MODE = "searchMode";

	private static final String HYBRID_AVAILABLE = "hybridAvailable";

	private ServiceRegistry serviceRegistry;

	private AttributeExtractorService attributeExtractorService;

	private PaginatedSearchCache paginatedSearchCache;

	private SolrFacetService solrFacetService;

	private SearchResultRanker resultRanker = new SearchResultRanker(null);

	/**
	 * <p>Setter for the field <code>hybridEntitySearchService</code>.</p>
	 *
	 * @param hybridEntitySearchService ranks the results by the meaning of the search text, on demand
	 */
	public void setHybridEntitySearchService(HybridEntitySearchService hybridEntitySearchService) {
		this.resultRanker = new SearchResultRanker(hybridEntitySearchService);
	}

	/**
	 * <p>Setter for the field <code>solrFacetService</code>.</p>
	 *
	 * @param solrFacetService reads the filters of the Alfresco Search Manager
	 */
	public void setSolrFacetService(SolrFacetService solrFacetService) {
		this.solrFacetService = solrFacetService;
	}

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
			List<SearchFacetRequest> facetFields = paging.page() == FIRST_PAGE ? facetRequests(req) : List.of();
			SearchMode mode = resultRanker.effectiveMode(parseMode(req), req.getParameter(PARAM_TERM));
			JSONObject ret = (mode == SearchMode.LEXICAL) && isPagedOnIndex(req, facetFields) ? searchPageOnIndex(req, paging, facetFields)
					: searchWithCache(req, paging, facetFields, mode);
			ret.put(SEARCH_MODE, mode.name().toLowerCase(Locale.ROOT));
			ret.put(HYBRID_AVAILABLE, resultRanker.isAvailable());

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
	private boolean isPagedOnIndex(WebScriptRequest req, List<SearchFacetRequest> facetFields) throws JSONException {
		if (!BeCPGQueryBuilder.isIndexQuerySupported()) {
			return false;
		}
		QName datatype = prepareSearch(req).datatype();
		IndexFacetResolver resolver = newFacetResolver();
		for (SearchFacetRequest facetField : facetFields) {
			if (indexAggregationOf(resolver, facetField, datatype).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Gives the aggregation the index counts a facet with: the values of a keyword field, or the ranges of a date or
	 * size facet.
	 */
	private static Optional<IndexAggregation> indexAggregationOf(IndexFacetResolver resolver, SearchFacetRequest facetField, QName datatype) {
		if (facetField.kind().isRange()) {
			return resolver.resolveRange(facetField.field(), datatype, toIndexRanges(facetField.buckets())).map(IndexAggregation.class::cast);
		}
		return resolver.resolve(facetField.field(), datatype, Math.max(facetField.maxValues(), MAX_FACET_VALUES)).map(IndexAggregation.class::cast);
	}

	private static List<IndexRangeFacet.Range> toIndexRanges(List<RangeBucket> buckets) {
		List<IndexRangeFacet.Range> ranges = new ArrayList<>(buckets.size());
		for (RangeBucket bucket : buckets) {
			ranges.add(new IndexRangeFacet.Range(bucket.value(), bucket.from(), bucket.to()));
		}
		return ranges;
	}

	/**
	 * Reads one page from the index: the first page and the pages reached through the cursor of the previous one with
	 * search_after, the facets in the same request. The whole result list, which the actions on all pages read, is
	 * only searched when such an action asks for it.
	 *
	 * @param req the search request
	 * @param paging the paging parameters
	 * @param facetFields the facets to count, on the first page
	 * @return the response
	 * @throws JSONException when the criteria cannot be read
	 */
	private JSONObject searchPageOnIndex(WebScriptRequest req, SearchPaging paging, List<SearchFacetRequest> facetFields) throws JSONException {
		SearchQuery searchQuery = prepareSearch(req);
		Map<QName, String> indexFacets = requestIndexFacets(searchQuery, facetFields);
		IndexPageRequest pageRequest = IndexPageRequest.of(paging.page(), paging.pageSize(), req.getParameter(PARAM_PAGE_CURSOR));
		PagingResults<NodeRef> results = advSearchService.queryAdvSearchPage(searchQuery.datatype(), searchQuery.queryBuilder(), searchQuery.criteria(),
				pageRequest);
		JSONObject ret = processResults(results.getPage(), paging.metadataFields());
		putPaging(ret, paging, results.getTotalResultCount().getFirst(), storeWholeSearch(req, paging));
		if (results.getQueryExecutionId() != null) {
			ret.put(PARAM_PAGE_CURSOR, results.getQueryExecutionId());
		}
		if (paging.page() == FIRST_PAGE) {
			IndexCounts indexCounts = new IndexCounts(indexFacets, searchQuery.queryBuilder().getFacets());
			FacetScope scope = new FacetScope(req, searchQuery.criteria(), maxResultsOf(paging.maxResults()));
			ret.put(FACETS, facetsToJson(countFacets(scope, results.getPage(), facetFields, indexCounts)));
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
	 * @param facetFields the facets to count, on the first page
	 * @return the response
	 * @throws JSONException when the criteria cannot be read
	 */
	private JSONObject searchWithCache(WebScriptRequest req, SearchPaging paging, List<SearchFacetRequest> facetFields, SearchMode mode)
			throws JSONException {
		String queryExecutionId = paging.queryExecutionId();
		List<NodeRef> results = null;
		List<CountedFacet> facets = null;
		List<SearchWarning> warnings = List.of();
		if (queryExecutionId != null && !queryExecutionId.isEmpty() && paginatedSearchCache != null) {
			results = paginatedSearchCache.getSearchResults(queryExecutionId);
		}
		if (results == null) {
			FacetedResults searched = search(req, paging.maxResults(), facetFields, mode);
			results = searched.nodes();
			facets = searched.facets();
			warnings = searched.warnings();
			if (paginatedSearchCache != null) {
				queryExecutionId = paginatedSearchCache.storeSearchResults(results);
			}
		}
		if (facets == null) {
			Map<String, String> criteria = facetFields.isEmpty() ? null : prepareSearch(req).criteria();
			facets = countFacets(new FacetScope(req, criteria, maxResultsOf(paging.maxResults())), results, facetFields, IndexCounts.NONE);
		}
		int size = results.size();
		int fromIndex = Math.max((paging.page() - 1) * paging.pageSize(), 0);
		List<NodeRef> pageNodes = (size > 0) && (paging.pageSize() > 0) && (fromIndex < size)
				? results.subList(fromIndex, Math.min(fromIndex + paging.pageSize(), size))
				: List.of();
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
		boolean countsFacets = ((facetFields != null) && !facetFields.isBlank()) || isSearchManagerFacetsRequested(req);
		return countsFacets && ((page == null) || (page == FIRST_PAGE));
	}

	private static boolean isSearchManagerFacetsRequested(WebScriptRequest req) {
		return Boolean.parseBoolean(req.getParameter(PARAM_SEARCH_MANAGER_FACETS));
	}

	/**
	 * The nodes of a search, the facets of the requested fields and the warnings of the search.
	 *
	 * @param nodes the nodes found
	 * @param facets the facets, empty when none was requested
	 * @param warnings the warnings of the search, empty when the results are complete
	 */
	private record FacetedResults(List<NodeRef> nodes, List<CountedFacet> facets, List<SearchWarning> warnings) {
	}

	/**
	 * The search whose facets are counted, to run it again without the values picked in a facet.
	 *
	 * @param req the search request
	 * @param criteria the advanced search criteria already parsed from the request
	 * @param maxResults the most results counted when the facets are counted over the result list
	 */
	private record FacetScope(WebScriptRequest req, Map<String, String> criteria, int maxResults) {
	}

	/**
	 * What the index counted along with the results.
	 *
	 * @param indexFacets the name of the facet asked to the index, by field
	 * @param buckets the values counted by the index, by facet name
	 */
	private record IndexCounts(Map<QName, String> indexFacets, Map<String, List<FacetBucket>> buckets) {

		private static final IndexCounts NONE = new IndexCounts(Map.of(), Map.of());

		private Optional<List<FacetBucket>> bucketsOf(QName field) {
			String indexFacet = indexFacets.get(field);
			return Optional.ofNullable(indexFacet != null ? buckets.get(indexFacet) : null);
		}
	}

	private static int maxResultsOf(Integer maxResults) {
		return maxResults != null ? maxResults : RepoConsts.MAX_RESULTS_256;
	}

	/**
	 * Runs the search. On the Elasticsearch subsystem the facets the index can count are asked in the same request as
	 * the results; the others, and all of them when a plugin filtered the results afterwards, are counted over the
	 * result list.
	 *
	 * @param req the search request
	 * @param maxResults the maximum number of nodes, may be null
	 * @param facetFields the facets to count
	 * @return the nodes and the facets
	 * @throws JSONException when the criteria cannot be read
	 */
	private FacetedResults search(WebScriptRequest req, Integer maxResults, List<SearchFacetRequest> facetFields, SearchMode mode)
			throws JSONException {
		SearchQuery searchQuery = prepareSearch(req);
		Map<QName, String> indexFacets = requestIndexFacets(searchQuery, facetFields);
		FacetScope scope = new FacetScope(req, searchQuery.criteria(), maxResultsOf(maxResults));
		AdvSearchResults results = advSearchService.queryAdvSearchResults(searchQuery.datatype(), searchQuery.queryBuilder(), searchQuery.criteria(),
				scope.maxResults());
		if (mode != SearchMode.LEXICAL) {
			RankingQuery rankingQuery = new RankingQuery(mode, req.getParameter(PARAM_TERM), searchQuery.datatype(),
					searchQuery.queryBuilder().getPath());
			List<NodeRef> ranked = resultRanker.rank(rankingQuery, results.nodes(), nearest -> keepMatchingCriteria(req, nearest));
			return new FacetedResults(ranked, countFacets(scope, ranked, facetFields, IndexCounts.NONE), searchQuery.queryBuilder().getWarnings());
		}
		IndexCounts indexCounts = results.filteredAfterQuery() ? IndexCounts.NONE : new IndexCounts(indexFacets, searchQuery.queryBuilder().getFacets());
		return new FacetedResults(results.nodes(), countFacets(scope, results.nodes(), facetFields, indexCounts), searchQuery.queryBuilder().getWarnings());
	}

	/**
	 * Keeps the nearest entities that match every other criterion of the search: the search without its text,
	 * restricted to them.
	 *
	 * @param req the search request
	 * @param nearest the nearest entities, nearest first
	 * @return the matching ones, in the same order
	 */
	private List<NodeRef> keepMatchingCriteria(WebScriptRequest req, List<NodeRef> nearest) {
		try {
			SearchQuery criteriaQuery = prepareSearch(req, false);
			criteriaQuery.queryBuilder().andIDs(new HashSet<>(nearest));
			Set<NodeRef> matching = new HashSet<>(advSearchService.queryAdvSearch(criteriaQuery.datatype(), criteriaQuery.queryBuilder(),
					criteriaQuery.criteria(), nearest.size()));
			List<NodeRef> kept = new ArrayList<>(matching.size());
			for (NodeRef nodeRef : nearest) {
				if (matching.contains(nodeRef)) {
					kept.add(nodeRef);
				}
			}
			return kept;
		} catch (JSONException e) {
			throw new WebScriptException(Status.STATUS_BAD_REQUEST, "Unable to read the search criteria: " + e.getMessage(), e);
		}
	}

	/**
	 * {@inheritDoc}
	 *
	 * <p>The lexical ranking is boosted on the index; the hybrid and meaning rankings keep their own order.</p>
	 */
	@Override
	protected boolean ranksByRelevanceOnIndex(WebScriptRequest req) {
		return resultRanker.effectiveMode(parseMode(req), req.getParameter(PARAM_TERM)) == SearchMode.LEXICAL;
	}

	private static SearchMode parseMode(WebScriptRequest req) {
		try {
			return SearchMode.parse(req.getParameter(PARAM_MODE));
		} catch (IllegalArgumentException e) {
			throw new WebScriptException(Status.STATUS_BAD_REQUEST, "Unknown search mode, expected lexical, hybrid or semantic");
		}
	}

	/**
	 * Asks the index for the facets it can count, on the Elasticsearch subsystem only.
	 *
	 * @param searchQuery the query receiving the facets
	 * @param facetFields the requested facets
	 * @return the name of the index facet of each field the index counts
	 */
	private Map<QName, String> requestIndexFacets(SearchQuery searchQuery, List<SearchFacetRequest> facetFields) {
		Map<QName, String> indexFacets = new LinkedHashMap<>();
		if (facetFields.isEmpty() || !BeCPGQueryBuilder.isIndexQuerySupported()) {
			return indexFacets;
		}
		IndexFacetResolver resolver = newFacetResolver();
		for (SearchFacetRequest facetField : facetFields) {
			indexAggregationOf(resolver, facetField, searchQuery.datatype()).ifPresent(facet -> {
				indexFacets.put(facetField.field(), facet.name());
				searchQuery.queryBuilder().facet(facet);
			});
		}
		return indexFacets;
	}

	/**
	 * Gives the facets of the requested fields, from the index buckets when it counted them, over the whole result
	 * list otherwise. A facet with picked values is counted over the search without them, so that its other values
	 * stay listed (see {@link DisjunctiveFacetCounter}).
	 *
	 * @param scope the search, to run again without the values picked in a facet
	 * @param results the nodes found
	 * @param facetFields the requested facets
	 * @param indexCounts the values the index counted with the results
	 * @return the facets having at least one value, in the requested order
	 */
	private List<CountedFacet> countFacets(FacetScope scope, List<NodeRef> results, List<SearchFacetRequest> facetFields, IndexCounts indexCounts) {
		if (facetFields.isEmpty()) {
			return List.of();
		}
		SearchFacetCounter counter = newFacetCounter();
		DisjunctiveFacetCounter disjunctiveCounter = new DisjunctiveFacetCounter(scope.criteria(),
				serviceRegistry.getNamespaceService(), facetField -> countOverResults(counter, results, facetField, indexCounts),
				(criteria, facetField) -> countOverSearch(scope, criteria, facetField, counter));
		return disjunctiveCounter.count(facetFields);
	}

	private static Optional<SearchFacetCounter.Facet> countOverResults(SearchFacetCounter counter, List<NodeRef> results, SearchFacetRequest facetField,
			IndexCounts indexCounts) {
		Optional<List<FacetBucket>> buckets = indexCounts.bucketsOf(facetField.field());
		return buckets.isPresent() ? counter.toFacet(facetField, buckets.get()) : counter.count(results, facetField);
	}

	/**
	 * Counts a facet over the search run with other criteria: from the buckets of the index when it counts the facet,
	 * over the result list otherwise or when a plugin filtered the results afterwards. When a plugin filtered the
	 * results during the index-facet probe, those already-filtered nodes are reused directly instead of running the
	 * search a second time.
	 */
	private Optional<SearchFacetCounter.Facet> countOverSearch(FacetScope scope, Map<String, String> criteria, SearchFacetRequest facetField,
			SearchFacetCounter counter) {
		SearchQuery searchQuery = prepareSearch(scope.req());
		IndexCounts indexCounts = new IndexCounts(requestIndexFacets(searchQuery, List.of(facetField)), Map.of());
		if (!indexCounts.indexFacets().isEmpty()) {
			AdvSearchResults results = advSearchService.queryAdvSearchResults(searchQuery.datatype(), searchQuery.queryBuilder(), criteria,
					FACET_COUNT_RESULTS);
			if (results.filteredAfterQuery()) {
				return counter.count(results.nodes(), facetField);
			}
			Optional<List<FacetBucket>> buckets = new IndexCounts(indexCounts.indexFacets(), searchQuery.queryBuilder().getFacets())
					.bucketsOf(facetField.field());
			if (buckets.isPresent()) {
				return counter.toFacet(facetField, buckets.get());
			}
			searchQuery = prepareSearch(scope.req());
		}
		return counter.count(advSearchService.queryAdvSearch(searchQuery.datatype(), searchQuery.queryBuilder(), criteria, scope.maxResults()),
				facetField);
	}

	private SearchFacetCounter newFacetCounter() {
		NodeService nodeService = serviceRegistry.getNodeService();
		return new SearchFacetCounter((nodeRef, field) -> nodeService.exists(nodeRef) ? readFacetValue(nodeService, nodeRef, field) : null,
				this::getFacetValueLabel);
	}

	/**
	 * Reads the value a facet counts: a property, or the mimetype or size of a content.
	 */
	private static Serializable readFacetValue(NodeService nodeService, NodeRef nodeRef, QName field) {
		Serializable value = nodeService.getProperty(nodeRef, field);
		if (value != null) {
			return value;
		}
		return ContentAttributeField.of(field)
				.flatMap(contentField -> contentField.read(nodeService.getProperty(nodeRef, contentField.contentProperty()))).orElse(null);
	}

	/**
	 * Lists the facets of the search: those of the beCPG search configuration for the searched type, sent as
	 * facetFields, then the Search Manager filters when asked, those typed for the searched type first.
	 *
	 * @param req the search request
	 * @return the facets, in display order
	 * @throws JSONException when the query parameter is not a JSON object
	 */
	private List<SearchFacetRequest> facetRequests(WebScriptRequest req) throws JSONException {
		List<QName> typeFields = parseFacetFields(req.getParameter(PARAM_FACET_FIELDS));
		List<SolrFacetProperties> configuredFacets = isSearchManagerFacetsRequested(req) ? searchManagerFacetsOf(req) : List.of();
		return newFacetRequestFactory().create(typeFields, configuredFacets);
	}

	/**
	 * Keeps the Search Manager filters serving the searched site and type.
	 */
	private List<SolrFacetProperties> searchManagerFacetsOf(WebScriptRequest req) throws JSONException {
		List<SolrFacetProperties> siteFacets = SearchFacetRequestFactory.inScope(readSearchManagerFacets(), req.getParameter(PARAM_SITE));
		DictionaryService dictionaryService = serviceRegistry.getDictionaryService();
		FacetTypeScope typeScope = new FacetTypeScope(serviceRegistry.getNamespaceService(), dictionaryService::isSubClass);
		return typeScope.select(siteFacets, searchedType(req));
	}

	private List<SolrFacetProperties> readSearchManagerFacets() {
		if (solrFacetService == null) {
			return List.of();
		}
		return AuthenticationUtil.runAsSystem(solrFacetService::getFacets);
	}

	private SearchFacetRequestFactory newFacetRequestFactory() {
		FacetKindResolver kindResolver = new FacetKindResolver(serviceRegistry.getDictionaryService(), BeCPGQueryBuilder.isIndexQuerySupported());
		List<RangeBucket> dateBuckets = FacetRangeBuckets.dateBuckets(LocalDate.now(), ZoneId.systemDefault(), SearchWebScript::getMessage);
		List<RangeBucket> sizeBuckets = FacetRangeBuckets.sizeBuckets(SearchWebScript::getMessage);
		return new SearchFacetRequestFactory(kindResolver::kindOf, kind -> switch (kind) {
		case DATE -> dateBuckets;
		case SIZE -> sizeBuckets;
		default -> List.of();
		});
	}

	private static String getMessage(String key) {
		String message = I18NUtil.getMessage(key);
		return message != null ? message : key;
	}

	/**
	 * Reads the requested fields, comma separated prefixed names.
	 *
	 * @param facetFields the requested fields, may be null
	 * @return the fields
	 */
	private List<QName> parseFacetFields(String facetFields) {
		List<QName> fields = new ArrayList<>();
		if (facetFields == null || facetFields.isBlank()) {
			return fields;
		}
		NamespaceService namespaceService = serviceRegistry.getNamespaceService();
		for (String field : facetFields.split(FACET_FIELD_SEPARATOR)) {
			String trimmed = field.trim();
			if (!trimmed.isEmpty()) {
				try {
					fields.add(QName.createQName(trimmed, namespaceService));
				} catch (NamespaceException e) {
					logger.warn("Ignoring unknown facet field " + trimmed + ": " + e.getMessage());
				}
			}
		}
		return fields;
	}

	/**
	 * Gives a facet value as the user reads it: the name of a node, the name of a person for a user name, the display
	 * name of a mimetype, the label of a list of values, the value itself otherwise.
	 */
	private String getFacetValueLabel(QName field, Serializable value) {
		if (value instanceof NodeRef nodeRef) {
			if (serviceRegistry.getPermissionService().hasReadPermission(nodeRef) != AccessStatus.ALLOWED) {
				return null;
			}
			return serviceRegistry.getNodeService().exists(nodeRef) ? attributeExtractorService.extractPropName(nodeRef) : null;
		}
		Optional<String> personName = new PersonFacetLabels(attributeExtractorService::getPersonDisplayName).labelOf(field, value);
		if (personName.isPresent()) {
			return personName.get();
		}
		if (isMimetypeField(field)) {
			return serviceRegistry.getMimetypeService().getDisplaysByMimetype().get(value.toString());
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

	private static boolean isMimetypeField(QName field) {
		return ContentAttributeField.of(field).filter(contentField -> contentField.attribute() == ContentAttributeField.Attribute.MIMETYPE).isPresent();
	}

	/**
	 * Writes the facets: field, title, the message key of a title for the search page to translate, the criterion a
	 * picked value becomes when it is not the default one of the field, and the values.
	 */
	private JSONArray facetsToJson(List<CountedFacet> countedFacets) throws JSONException {
		NamespaceService namespaceService = serviceRegistry.getNamespaceService();
		FacetTitleResolver titleResolver = new FacetTitleResolver(key -> Optional.ofNullable(I18NUtil.getMessage(key)), this::getFieldTitle);
		JSONArray json = new JSONArray();
		for (CountedFacet countedFacet : countedFacets) {
			SearchFacetCounter.Facet facet = countedFacet.facet();
			FacetTitleResolver.FacetTitle title = titleResolver.titleOf(facet.request());
			JSONObject jsonFacet = new JSONObject();
			jsonFacet.put(FACET_FIELD, facet.field().toPrefixString(namespaceService));
			jsonFacet.put(FACET_LABEL, title.label());
			if (!title.messageKey().isEmpty()) {
				jsonFacet.put(FACET_LABEL_KEY, title.messageKey());
			}
			Optional<String> criterion = facet.request().criterion(namespaceService);
			if (criterion.isPresent()) {
				jsonFacet.put(FACET_CRITERION, criterion.get());
			}
			jsonFacet.put(FACET_MULTIPLE, !facet.request().kind().isRange());
			jsonFacet.put(FACET_VALUES, facetValuesToJson(facet.values(), countedFacet.selection()));
			json.put(jsonFacet);
		}
		return json;
	}

	private static JSONArray facetValuesToJson(List<SearchFacetCounter.FacetValue> facetValues, FacetSelection selection) throws JSONException {
		JSONArray values = new JSONArray();
		for (SearchFacetCounter.FacetValue value : facetValues) {
			JSONObject jsonValue = new JSONObject();
			jsonValue.put(FACET_VALUE, value.value());
			jsonValue.put(FACET_LABEL, value.label());
			jsonValue.put(FACET_COUNT, value.count());
			jsonValue.put(FACET_SELECTED, selection.isSelected(value.value()));
			values.put(jsonValue);
		}
		return values;
	}

	/**
	 * Gives the title of a field: of the property or association, of the d:content property for a content field, the
	 * prefixed name when the dictionary has no title.
	 */
	private String getFieldTitle(QName field) {
		DictionaryService dictionaryService = serviceRegistry.getDictionaryService();
		QName titledField = ContentAttributeField.of(field).filter(contentField -> dictionaryService.getProperty(field) == null)
				.map(ContentAttributeField::contentProperty).orElse(field);
		ClassAttributeDefinition definition = dictionaryService.getProperty(titledField);
		if (definition == null) {
			definition = dictionaryService.getAssociation(titledField);
		}
		String title = definition != null ? definition.getTitle(dictionaryService) : null;
		return (title != null) && !title.isBlank() ? title : field.toPrefixString(serviceRegistry.getNamespaceService());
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
