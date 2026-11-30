/*
 *
 */
package fr.becpg.repo.web.scripts.search;

import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import org.alfresco.repo.dictionary.constraint.ListOfValuesConstraint;
import org.alfresco.service.ServiceRegistry;
import org.alfresco.service.cmr.dictionary.ConstraintDefinition;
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
import fr.becpg.repo.search.PaginatedSearchCache;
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
			List<NodeRef> results = null;
			if (queryExecutionId != null && !queryExecutionId.isEmpty() && paginatedSearchCache != null) {
				results = paginatedSearchCache.getSearchResults(queryExecutionId);
			}

			if (results == null) {
				results = doSearch(req, maxResults);
				if (results != null && paginatedSearchCache != null) {
					queryExecutionId = paginatedSearchCache.storeSearchResults(results);
				}
			}

			if (results == null) {
				results = new ArrayList<>();
			}

			if (page == null) {
				page = FIRST_PAGE;
			}

			if (pageSize == null) {
				pageSize = 25;
			}
			int size = results.size();
			JSONArray facets = page == FIRST_PAGE ? facetsToJson(countFacets(results, req.getParameter(PARAM_FACET_FIELDS))) : null;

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
			if (facets != null) {
				ret.put("facets", facets);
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
	 * Counts the values of the requested properties over the whole result list, not only the page.
	 *
	 * @param results the nodes found
	 * @param facetFields the requested properties, comma separated prefixed names, may be null
	 * @return the facets, empty when none was requested
	 */
	private List<SearchFacetCounter.Facet> countFacets(List<NodeRef> results, String facetFields) {
		if (facetFields == null || facetFields.isBlank()) {
			return List.of();
		}
		NodeService nodeService = serviceRegistry.getNodeService();
		SearchFacetCounter counter = new SearchFacetCounter(
				(nodeRef, field) -> nodeService.exists(nodeRef) ? nodeService.getProperty(nodeRef, field) : null, this::getFacetValueLabel,
				MAX_FACET_VALUES);
		return counter.count(results, parseFacetFields(facetFields));
	}

	private List<QName> parseFacetFields(String facetFields) {
		List<QName> fields = new ArrayList<>();
		NamespaceService namespaceService = serviceRegistry.getNamespaceService();
		for (String field : facetFields.split(FACET_FIELD_SEPARATOR)) {
			QName qName = QName.createQName(field.trim(), namespaceService);
			if (serviceRegistry.getDictionaryService().getProperty(qName) != null) {
				fields.add(qName);
			}
		}
		return fields;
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
			PropertyDefinition propertyDef = serviceRegistry.getDictionaryService().getProperty(facet.field());
			JSONObject jsonFacet = new JSONObject();
			jsonFacet.put("field", facet.field().toPrefixString(serviceRegistry.getNamespaceService()));
			jsonFacet.put("label", propertyDef.getTitle(serviceRegistry.getDictionaryService()));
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
