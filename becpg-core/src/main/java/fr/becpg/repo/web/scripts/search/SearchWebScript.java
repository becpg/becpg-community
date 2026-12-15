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
import fr.becpg.repo.search.index.FacetBucket;
import fr.becpg.repo.search.index.IndexFacet;
import fr.becpg.repo.search.index.IndexFacetResolver;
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

		Integer maxResults = getNumParameter(req, PARAM_MAX_RESULTS);
		Integer page = getNumParameter(req, PARAM_PAGE);
		Integer pageSize = getNumParameter(req, PARAM_PAGE_SIZE);
		List<AttributeExtractorField> metadataFields = WebscriptHelper.extractMetadataFields(req);
		String queryExecutionId = req.getParameter("queryExecutionId");

		try {
			if (page == null) {
				page = FIRST_PAGE;
			}

			if (pageSize == null) {
				pageSize = 25;
			}

			List<QName> facetFields = page == FIRST_PAGE ? parseFacetFields(req.getParameter(PARAM_FACET_FIELDS)) : List.of();
			List<NodeRef> results = null;
			List<SearchFacetCounter.Facet> facets = null;
			if (queryExecutionId != null && !queryExecutionId.isEmpty() && paginatedSearchCache != null) {
				results = paginatedSearchCache.getSearchResults(queryExecutionId);
			}

			if (results == null) {
				FacetedResults searched = search(req, maxResults, facetFields);
				results = searched.nodes();
				facets = searched.facets();
				if (paginatedSearchCache != null) {
					queryExecutionId = paginatedSearchCache.storeSearchResults(results);
				}
			}

			if (facets == null) {
				facets = countFacets(results, facetFields, Map.of(), Map.of());
			}

			int size = results.size();
			JSONArray facetsJson = page == FIRST_PAGE ? facetsToJson(facets) : null;

			// Pagination
			if (size > 0) {
				results = results.subList(Math.max((page - 1) * pageSize, 0), Math.min(page * pageSize, size));
			}

			JSONObject ret = processResults(results, metadataFields);
			ret.put("page", page);
			ret.put("pageSize", pageSize);
			ret.put("fullListSize", size);
			if (queryExecutionId != null) {
				ret.put("queryExecutionId", queryExecutionId);
			}
			if (facetsJson != null) {
				ret.put("facets", facetsJson);
			}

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
	 * The nodes of a search and the facets of the requested fields.
	 *
	 * @param nodes the nodes found
	 * @param facets the facets, empty when none was requested
	 */
	private record FacetedResults(List<NodeRef> nodes, List<SearchFacetCounter.Facet> facets) {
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
		return new FacetedResults(results.nodes(), countFacets(results.nodes(), facetFields, indexFacets, buckets));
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
		IndexFacetResolver resolver = new IndexFacetResolver(serviceRegistry.getDictionaryService(), serviceRegistry.getNamespaceService());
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
