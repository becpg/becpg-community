/*******************************************************************************
 * Copyright (C) 2010-2026 beCPG.
 *
 * This file is part of beCPG
 *
 * beCPG is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * beCPG is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License along with beCPG. If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.repo.web.scripts.search;

import java.util.List;
import java.util.Map;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.extensions.webscripts.AbstractWebScript;
import org.springframework.extensions.webscripts.WebScriptRequest;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.entity.datalist.data.DataListFilter;
import fr.becpg.repo.helper.json.JsonHelper;
import fr.becpg.repo.search.AdvSearchService;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.web.scripts.WebscriptHelper;

/**
 * <p>Abstract AbstractSearchWebScript class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
public abstract class AbstractSearchWebScript extends AbstractWebScript {

	/** Constant <code>PARAM_QUERY="query"</code> */
	protected static final String PARAM_QUERY = "query";

	private static final String QUERY_DATATYPE = "datatype";

	/** Constant <code>PARAM_SORT="sort"</code> */
	protected static final String PARAM_SORT = "sort";

	/** Constant <code>PARAM_TERM="term"</code> */
	protected static final String PARAM_TERM = "term";

	/** Constant <code>PARAM_TAG="tag"</code> */
	protected static final String PARAM_TAG = "tag";

	/** Constant <code>PARAM_CONTAINER="container"</code> */
	protected static final String PARAM_CONTAINER = "container";

	/** Constant <code>PARAM_SITE="site"</code> */
	protected static final String PARAM_SITE = "site";

	/** Constant <code>PARAM_REPOSITORY="repo"</code> */
	protected static final String PARAM_REPOSITORY = "repo";

	/** Constant <code>PARAM_NODEREF="nodeRef"</code> */
	protected static final String PARAM_NODEREF = "nodeRef";

	/** Constant <code>PARAM_ITEMTYPE="itemType"</code> */
	protected static final String PARAM_ITEMTYPE = "itemType";

	/** Pagination **/

	protected static final String PARAM_PAGE = "page";

	/** Constant <code>PARAM_PAGE_SIZE="pageSize"</code> */
	protected static final String PARAM_PAGE_SIZE = "pageSize";

	/** Constant <code>PARAM_MAX_RESULTS="maxResults"</code> */
	protected static final String PARAM_MAX_RESULTS = "maxResults";

	/** Constant <code>PARAM_FILTER="filter"</code> */
	protected static final String PARAM_FILTER = "filter";

	/** Constant <code>PARAM_FILTER_DATA="filterData"</code> */
	protected static final String PARAM_FILTER_DATA = "filterData";

	/** Constant <code>PARAM_FILTER_PARAMS="filterParams"</code> */
	protected static final String PARAM_FILTER_PARAMS = "filterParams";

	/** Constant <code>PARAM_EXTRA_PARAMS="extraParams"</code> */
	protected static final String PARAM_EXTRA_PARAMS = "extraParams";

	/** Services **/

	/**
	 * The node service for handling node operations.
	 */
	protected NodeService nodeService;

	/**
	 * The advanced search service for performing complex searches.
	 */
	protected AdvSearchService advSearchService;

	/**
	 * The namespace service for handling namespace operations.
	 */
	protected NamespaceService namespaceService;

	/**
	 * <p>Setter for the field <code>advSearchService</code>.</p>
	 *
	 * @param advSearchService a {@link fr.becpg.repo.search.AdvSearchService} object.
	 */
	public void setAdvSearchService(AdvSearchService advSearchService) {
		this.advSearchService = advSearchService;
	}

	/**
	 * <p>Setter for the field <code>namespaceService</code>.</p>
	 *
	 * @param namespaceService a {@link org.alfresco.service.namespace.NamespaceService} object.
	 */
	public void setNamespaceService(NamespaceService namespaceService) {
		this.namespaceService = namespaceService;
	}

	/**
	 * <p>Setter for the field <code>nodeService</code>.</p>
	 *
	 * @param nodeService a {@link org.alfresco.service.cmr.repository.NodeService} object.
	 */
	public void setNodeService(NodeService nodeService) {
		this.nodeService = nodeService;
	}

	/**
	 * <p>doSearch.</p>
	 *
	 * @param req a {@link org.springframework.extensions.webscripts.WebScriptRequest} object.
	 * @param maxResults a {@link java.lang.Integer} object.
	 * @return a {@link java.util.List} object.
	 * @throws org.json.JSONException if any.
	 */
	protected List<NodeRef> doSearch(WebScriptRequest req, Integer maxResults) throws JSONException {
		SearchQuery searchQuery = prepareSearch(req);
		return advSearchService.queryAdvSearch(searchQuery.datatype(), searchQuery.queryBuilder(), searchQuery.criteria(),
				maxResults != null ? maxResults : RepoConsts.MAX_RESULTS_256);
	}

	/**
	 * The query of a search request, before the advanced search criteria are added to it.
	 *
	 * @param datatype the searched type, may be {@code null}
	 * @param queryBuilder the query
	 * @param criteria the advanced search criteria, may be {@code null}
	 */
	protected record SearchQuery(QName datatype, BeCPGQueryBuilder queryBuilder, Map<String, String> criteria) {
	}

	/**
	 * Reads the type searched by a request, from the datatype of its query parameter.
	 *
	 * @param req the search request
	 * @return the searched type, {@code null} for a search across types
	 * @throws JSONException when the query parameter is not a JSON object
	 */
	protected QName searchedType(WebScriptRequest req) throws JSONException {
		String query = req.getParameter(PARAM_QUERY);
		return (query != null) && !query.isEmpty() ? datatypeOf(new JSONObject(query)) : null;
	}

	private QName datatypeOf(JSONObject query) throws JSONException {
		if (query.has(QUERY_DATATYPE) && !query.getString(QUERY_DATATYPE).isEmpty()) {
			return QName.createQName(query.getString(QUERY_DATATYPE), namespaceService);
		}
		return null;
	}

	/**
	 * Builds the query of a search request: terms, tag, site, path, data list filter and sort.
	 *
	 * @param req the search request
	 * @return the query and the advanced search criteria
	 * @throws JSONException when the query or filter data parameter is not a JSON object
	 */
	protected SearchQuery prepareSearch(WebScriptRequest req) throws JSONException {
		return prepareSearch(req, true);
	}

	/**
	 * Builds the query of a search request, with or without its search text.
	 *
	 * @param req the search request
	 * @param withTerm false to leave the search text out, to check the other criteria only
	 * @return the query and the advanced search criteria
	 * @throws JSONException when the query or filter data parameter is not a JSON object
	 */
	protected SearchQuery prepareSearch(WebScriptRequest req, boolean withTerm) throws JSONException {

		String query = req.getParameter(PARAM_QUERY);
		String sort = req.getParameter(PARAM_SORT);
		Map<String, Boolean> sortMap = WebscriptHelper.extractSortMap(sort, namespaceService);
		String term = withTerm ? req.getParameter(PARAM_TERM) : null;
		String tag = req.getParameter(PARAM_TAG);
		String siteId = req.getParameter(PARAM_SITE);
		String containerId = req.getParameter(PARAM_CONTAINER);
		String repo = req.getParameter(PARAM_REPOSITORY);
		String itemType = req.getParameter(PARAM_ITEMTYPE);

		String filterId = req.getParameter(PARAM_FILTER);
		String filterData = req.getParameter(PARAM_FILTER_DATA);
		String filterParams = req.getParameter(PARAM_FILTER_PARAMS);
		String extraParams = req.getParameter(PARAM_EXTRA_PARAMS);

		QName datatype = null;
		Map<String, String> criteriaMap = null;
		DataListFilter dataListFilter = null;
		
		if ((query != null) && !query.isEmpty()) {

			JSONObject jsonObject = new JSONObject(query);
			criteriaMap = JsonHelper.extractCriteria(jsonObject);
			datatype = datatypeOf(jsonObject);

		}



		BeCPGQueryBuilder queryBuilder = null;

		String nodeRef = req.getParameter(PARAM_NODEREF);
		if ((nodeRef != null) && !nodeRef.isEmpty()) {
			queryBuilder = BeCPGQueryBuilder.createQuery().inPath(getPath(nodeRef)).excludeSearch().excludeType(BeCPGModel.TYPE_ENTITYLIST_ITEM);
			if ((itemType != null) && !itemType.isEmpty()) {
				queryBuilder.ofType(QName.createQName(itemType, namespaceService));
			}
		}

	

		boolean isRepo = false;
		if ((repo != null) && repo.equals("true")) {
			isRepo = true;
		}


		if ((filterId != null) && !filterId.isEmpty()) {

			dataListFilter = new DataListFilter();
			dataListFilter.setFilterId(filterId);
			dataListFilter.setFilterData(filterData);
			dataListFilter.setFilterParams(filterParams);
			dataListFilter.setExtraParams(extraParams);
			dataListFilter.setSiteId(siteId);
			dataListFilter.setContainerId(containerId);
			dataListFilter.setRepo(isRepo);
			dataListFilter.setDataType(datatype);
			
			if (filterId!=null && filterId.equals(DataListFilter.FORM_FILTER) && (filterData != null)) {
				JSONObject jsonObject = new JSONObject(filterData);
				criteriaMap = JsonHelper.extractCriteria(jsonObject);
			}
			queryBuilder = dataListFilter.getSearchQuery();
		}
		

		if (queryBuilder == null) {
			queryBuilder = advSearchService.createSearchQuery(datatype, term, tag, isRepo, siteId, containerId);
		}

		queryBuilder.andOperator().addSort(sortMap).bulkFetchEnabled(readsEveryResult(req));
		if (sortMap.isEmpty() && (term != null) && !term.isBlank() && ranksByRelevanceOnIndex(req)) {
			advSearchService.addRelevanceBoosts(queryBuilder);
		}

		return new SearchQuery(datatype, queryBuilder, criteriaMap);

	}

	/**
	 * Tells whether a search sorted by relevance is ranked on the index, the valid entities and the finished products
	 * first. A search ranked otherwise, such as by meaning, keeps the plain relevance of its text.
	 *
	 * @param req the search request
	 * @return true when the relevance boosts apply
	 */
	protected boolean ranksByRelevanceOnIndex(WebScriptRequest req) {
		return false;
	}

	/**
	 * Tells whether the request reads every node the search finds, and not only the page shown.
	 * The search then loads the nodes in a few batches, instead of leaving each read to load its
	 * own node. It is not worth it otherwise: batch loading brings the properties of every node
	 * found, where a page reads a few dozen of them.
	 *
	 * @param req the search request
	 * @return true when every node found is read
	 */
	protected boolean readsEveryResult(WebScriptRequest req) {
		return false;
	}

	/**
	 * <p>getPath.</p>
	 *
	 * @param nodeRef a {@link java.lang.String} object
	 * @return a {@link java.lang.String} object
	 */
	private String getPath(String nodeRef) {
		return nodeService.getPath(new NodeRef(nodeRef)).toPrefixString(namespaceService);
	}

}
