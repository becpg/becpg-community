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
package fr.becpg.repo.web.scripts.remote;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Set;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

import org.alfresco.error.ExceptionStackUtil;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.query.EmptyPagingResults;
import org.alfresco.query.PagingResults;
import org.alfresco.service.cmr.repository.MimetypeService;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.alfresco.util.Pair;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.extensions.webscripts.AbstractWebScript;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptException;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.security.SecurityService;
import fr.becpg.repo.entity.remote.RemoteEntityFormat;
import fr.becpg.repo.entity.remote.RemoteEntityService;
import fr.becpg.repo.entity.remote.RemoteRateLimiter;
import fr.becpg.repo.entity.remote.extractor.RemoteFieldReadAccess;
import fr.becpg.repo.search.AdvSearchService;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.search.SearchWarning;
import fr.becpg.repo.search.WarnedPagingResults;
import fr.becpg.repo.search.IndexWaitStatus;
import fr.becpg.repo.search.IndexedWrite;
import fr.becpg.repo.search.impl.IndexedWriteRunner;
import fr.becpg.repo.search.index.IndexPageRequest;
import fr.becpg.repo.system.SystemConfigurationService;
import net.sf.acegisecurity.AccessDeniedException;

/**
 * Abstract remote entity webscript
 *
 * @author matthieu
 * @version $Id: $Id
 */
public abstract class AbstractEntityWebScript extends AbstractWebScript {

	/** Constant <code>logger</code> */
	protected static final Log logger = LogFactory.getLog(AbstractEntityWebScript.class);
	


	/** Constant <code>JSON_PARAM="jsonParam"</code> */
	protected static final String JSON_PARAM = "jsonParam";
	
	/** Constant <code>PARAM_TYPE="type"</code> */
	protected static final String PARAM_TYPE = "type";
	
	/** Constant <code>PARAM_PARAMS="params"</code> */
	protected static final String PARAM_PARAMS = "params";
	/** Constant <code>PARAM_QUERY="query"</code> */
	protected static final String PARAM_QUERY = "query";
	/** Constant <code>PARAM_PATH="path"</code> */
	protected static final String PARAM_PATH = "path";
	/** Constant <code>PARAM_FORMAT="format"</code> */
	protected static final String PARAM_FORMAT = "format";
	/** Constant <code>PARAM_NODEREF="nodeRef"</code> */
	protected static final String PARAM_NODEREF = "nodeRef";
	/** Constant <code>PARAM_ALL_VERSION="allVersion"</code> */
	protected static final String PARAM_ALL_VERSION = "allVersion";
	/** Constant <code>PARAM_FIELDS="fields"</code> */
	protected static final String PARAM_FIELDS = "fields";
	/** Constant <code>PARAM_LISTS="lists"</code> */
	protected static final String PARAM_LISTS = "lists";
	/** Constant <code>PARAM_EXCLUDE_SYSTEMS="excludeSystems"</code> */
	protected static final String PARAM_EXCLUDE_SYSTEMS = "excludeSystems";

	/** Constant <code>PARAM_MAX_RESULTS="maxResults"</code> */
	protected static final String PARAM_MAX_RESULTS = "maxResults";
	
	/** Constant <code>PARAM_PAGE="page"</code> */
	protected static final String PARAM_PAGE = "page";

	/**
	 * Cursor of the next page of an advanced search on the Elasticsearch subsystem, as returned in
	 * {@code pagination.pageCursor}: the page it names is read with search_after.
	 */
	protected static final String PARAM_PAGE_CURSOR = "pageCursor";

	/** Services **/

	protected NodeService nodeService;

	protected RemoteEntityService remoteEntityService;

	protected MimetypeService mimetypeService;

	protected PermissionService permissionService;
	
	protected NamespaceService namespaceService;
	
	private static final String STATUS = "status";

	private static final String STATUS_SUCCESS = "SUCCESS";

	private static final String JSON_CONTENT_TYPE = "application/json";

	/** HTTP 429: absent from Surf's Status, which stops before it. */
	private static final int STATUS_TOO_MANY_REQUESTS = 429;

	protected RemoteRateLimiter remoteRateLimiter;
	
	protected SystemConfigurationService systemConfigurationService;
	
	protected AdvSearchService advSearchService;

	protected SecurityService securityService;

	private IndexedWriteRunner indexedWriteRunner;

	/**
	 * Asks a write to answer only once it is searchable: {@code true} to wait for the beCPG search indexer on the
	 * Elasticsearch subsystem; accepted and ignored on Solr.
	 */
	protected static final String PARAM_WAIT_FOR_INDEX = "waitForIndex";

	/** How long a write waits for the index at most, in seconds; 30 by default, 120 at most. */
	protected static final String PARAM_WAIT_FOR_INDEX_TIMEOUT = "waitForIndexTimeout";

	/** Response header, and field of the JSON response, giving the index status of a write that waited for the index. */
	protected static final String INDEX_STATUS_HEADER = "X-BeCPG-Index-Status";

	private static final String INDEX_STATUS_FIELD = "indexStatus";

	private static final int DEFAULT_WAIT_FOR_INDEX_SECONDS = 30;

	private static final int MAX_WAIT_FOR_INDEX_SECONDS = 120;

	/**
	 * Gives the body of a write request, as many times as its transaction is retried.
	 */
	@FunctionalInterface
	protected interface RequestBody {

		/**
		 * Opens the body.
		 *
		 * @return the body stream
		 * @throws IOException when the body cannot be read
		 */
		InputStream open() throws IOException;
	}

	/**
	 * A write of the remote API reading the request body.
	 */
	@FunctionalInterface
	protected interface EntityWrite {

		/**
		 * Writes.
		 *
		 * @param body the request body
		 * @return the entity written
		 * @throws IOException when the body cannot be read
		 */
		NodeRef write(RequestBody body) throws IOException;
	}

	/**
	 * <p>Setter for the field <code>securityService</code>.</p>
	 *
	 * @param securityService a {@link fr.becpg.repo.security.SecurityService} object.
	 */
	public void setSecurityService(SecurityService securityService) {
		this.securityService = securityService;
	}

	/**
	 * <p>Setter for the field <code>advSearchService</code>.</p>
	 *
	 * @param advSearchService a {@link fr.becpg.repo.search.AdvSearchService} object
	 */
	public void setAdvSearchService(AdvSearchService advSearchService) {
		this.advSearchService = advSearchService;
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
	 * <p>Setter for the field <code>namespaceService</code>.</p>
	 *
	 * @param namespaceService a {@link org.alfresco.service.namespace.NamespaceService} object
	 */
	public void setNamespaceService(NamespaceService namespaceService) {
		this.namespaceService = namespaceService;
	}

	/**
	 * <p>Setter for the field <code>mimetypeService</code>.</p>
	 *
	 * @param mimetypeService a {@link org.alfresco.service.cmr.repository.MimetypeService} object.
	 */
	public void setMimetypeService(MimetypeService mimetypeService) {
		this.mimetypeService = mimetypeService;
	}

	/**
	 * <p>Setter for the field <code>remoteEntityService</code>.</p>
	 *
	 * @param remoteEntityService a {@link fr.becpg.repo.entity.remote.RemoteEntityService} object.
	 */
	public void setRemoteEntityService(RemoteEntityService remoteEntityService) {
		this.remoteEntityService = remoteEntityService;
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
	 * <p>Setter for the field <code>permissionService</code>.</p>
	 *
	 * @param permissionService a {@link org.alfresco.service.cmr.security.PermissionService} object.
	 */
	public void setPermissionService(PermissionService permissionService) {
		this.permissionService = permissionService;
	}

	/**
	 * <p>Setter for the field <code>remoteRateLimiter</code>.</p>
	 *
	 * @param remoteRateLimiter a {@link fr.becpg.repo.entity.remote.RemoteRateLimiter} object
	 */
	public void setRemoteRateLimiter(RemoteRateLimiter remoteRateLimiter) {
		this.remoteRateLimiter = remoteRateLimiter;
	}

	/**
	 * Sets the runner of the writes that may wait for the search index.
	 *
	 * @param indexedWriteRunner the runner
	 */
	public void setIndexedWriteRunner(IndexedWriteRunner indexedWriteRunner) {
		this.indexedWriteRunner = indexedWriteRunner;
	}

	/**
	 * Runs a write of the remote API. With {@code waitForIndex=true} the write runs in a transaction of its own and the
	 * call returns once the search index holds it (Elasticsearch subsystem with the beCPG search indexer), the request
	 * body being read in memory so that a retry reads it again; otherwise it runs in the transaction of the request.
	 *
	 * @param req the request
	 * @param write the write
	 * @return the entity written, with its index status when the caller asked to wait
	 * @throws IOException when the body cannot be read
	 */
	protected IndexedWrite<NodeRef> writeEntity(WebScriptRequest req, EntityWrite write) throws IOException {
		boolean waitForIndex = booleanParam(req, null, PARAM_WAIT_FOR_INDEX, false);
		RequestBody body = waitForIndex ? bufferedBody(req) : () -> req.getContent().getInputStream();
		return indexedWriteRunner.write(() -> write.write(body), waitForIndex, waitForIndexTimeout(req));
	}

	private static RequestBody bufferedBody(WebScriptRequest req) throws IOException {
		byte[] content = req.getContent() != null ? req.getContent().getInputStream().readAllBytes() : new byte[0];
		return () -> new ByteArrayInputStream(content);
	}

	private Duration waitForIndexTimeout(WebScriptRequest req) {
		Integer seconds = intParam(req, PARAM_WAIT_FOR_INDEX_TIMEOUT);
		if ((seconds == null) || (seconds <= 0)) {
			return Duration.ofSeconds(DEFAULT_WAIT_FOR_INDEX_SECONDS);
		}
		return Duration.ofSeconds(Math.min(seconds, MAX_WAIT_FOR_INDEX_SECONDS));
	}

	/**
	 * Answers a write: as {@link #sendOKStatus(NodeRef, WebScriptResponse, RemoteEntityFormat)}, plus the index status
	 * of a write that waited for the index, in the {@value #INDEX_STATUS_HEADER} header and the {@code indexStatus}
	 * field of a JSON answer.
	 *
	 * @param written the write result
	 * @param resp the response
	 * @param format the response format
	 * @throws IOException when the response cannot be written
	 */
	protected void sendOKStatus(IndexedWrite<NodeRef> written, WebScriptResponse resp, RemoteEntityFormat format) throws IOException {
		Optional<IndexWaitStatus> indexStatus = written.indexStatus();
		if (indexStatus.isEmpty()) {
			sendOKStatus(written.result(), resp, format);
			return;
		}
		resp.setHeader(INDEX_STATUS_HEADER, indexStatus.get().name());
		if (RemoteEntityFormat.json.equals(format) && (written.result() != null)) {
			writeJsonStatus(written.result(), indexStatus.get(), resp);
		} else {
			sendOKStatus(written.result(), resp, format);
		}
	}

	private void writeJsonStatus(NodeRef entityNodeRef, IndexWaitStatus indexStatus, WebScriptResponse resp) throws IOException {
		JSONObject ret = new JSONObject();
		ret.put(PARAM_NODEREF, entityNodeRef);
		ret.put(STATUS, STATUS_SUCCESS);
		ret.put(INDEX_STATUS_FIELD, indexStatus.name());
		resp.setContentType(JSON_CONTENT_TYPE);
		resp.setContentEncoding(StandardCharsets.UTF_8.name());
		ret.write(resp.getWriter());
	}

	

	/**
	 * <p>maxResultsLimit.</p>
	 *
	 * @return a {@link java.lang.Integer} object
	 */
	protected  Integer maxResultsLimit() {
		return Integer.parseInt(systemConfigurationService.confValue("beCPG.remote.maxResults.limit"));
	}

	/**
	 * <p>maxResultsHardLimit.</p>
	 *
	 * Ceiling up to which an explicit <code>maxResults</code> is honoured on a listing that requests
	 * <code>fields</code> or <code>lists</code>, read from <code>beCPG.remote.maxResults.hardLimit</code>.
	 * <p>
	 * It is shipped equal to <code>beCPG.remote.maxResults.limit</code> (256), so out of the box the
	 * behaviour is exactly the one of {@link #maxResultsLimit()} : anything above 256 is clamped to
	 * 256. Raising it — and only raising it — lets a caller ask for a bigger window (monitoring
	 * listings and server side sorting over more than ~250 entities) while
	 * <code>beCPG.remote.maxResults.limit</code> keeps being the default window size applied to every
	 * caller that does not ask for one. Falls back on {@link #maxResultsLimit()} when the property is
	 * missing or not a number.
	 *
	 * @return a {@link java.lang.Integer} object
	 */
	protected Integer maxResultsHardLimit() {
		String confValue = systemConfigurationService.confValue("beCPG.remote.maxResults.hardLimit");
		if ((confValue != null) && !confValue.isBlank()) {
			try {
				return Integer.parseInt(confValue.trim());
			} catch (NumberFormatException e) {
				logger.warn("Cannot parse beCPG.remote.maxResults.hardLimit: " + confValue + ", falling back on beCPG.remote.maxResults.limit");
			}
		}
		return maxResultsLimit();
	}
	
	
	/** {@inheritDoc} */
	@Override
	public void execute(WebScriptRequest req, WebScriptResponse resp) throws IOException {
		 if (!remoteRateLimiter.allowRequest()) {
			 // 429 rather than 500: a caller must be able to tell "slow down" from "the server is broken".
			 // Written straight on the response instead of thrown: a WebScriptException would go through
			 // AbstractRuntime, which logs an ERROR and a stack trace per rejected call - a client hitting
			 // the limit would then flood the log with hundreds of them. RemoteRateLimiter already logs
			 // one throttled WARN naming the offending client, which is the trace worth keeping.
			 resp.setStatus(STATUS_TOO_MANY_REQUESTS);
			 resp.setHeader("Retry-After", "1");
			 resp.setContentType("application/json");
			 resp.setContentEncoding(StandardCharsets.UTF_8.name());
			 resp.getWriter().write("{\"status\":429,\"message\":\"beCPG Remote API call rate limit reached, retry in a second\"}");
			 resp.getWriter().flush();
			 return;
	      }
		 executeInternal(req,resp);
	}
	
	/**
	 * <p>executeInternal.</p>
	 *
	 * @param req a {@link org.springframework.extensions.webscripts.WebScriptRequest} object
	 * @param resp a {@link org.springframework.extensions.webscripts.WebScriptResponse} object
	 * @throws java.io.IOException if any.
	 */
	protected abstract void executeInternal(WebScriptRequest req, WebScriptResponse resp) throws IOException;

	/**
	 * <p>findEntities.</p>
	 *
	 * @param req a {@link org.springframework.extensions.webscripts.WebScriptRequest} object.
	 * @return a {@link java.util.List} object.
	 * @param maxResults a {@link java.lang.Integer} object
	 * @param allowAdvancedSearch a {@link java.lang.Boolean} object
	 */
	protected PagingResults<NodeRef> findEntities(WebScriptRequest req, Integer maxResults, boolean allowAdvancedSearch) {
		return findEntities(req, maxResults, allowAdvancedSearch, null);
	}

	/**
	 * Finds entities, restricted to a type.
	 *
	 * @param req the request
	 * @param maxResults the maximum number of results
	 * @param allowAdvancedSearch whether a JSON body is read as advanced criteria
	 * @param entityType the type of the entities, {@code null} for no restriction (an advanced body still names its own)
	 * @return the entities found
	 */
	protected PagingResults<NodeRef> findEntities(WebScriptRequest req, Integer maxResults, boolean allowAdvancedSearch,
			QName entityType) {

		String path = decodeParam(req.getParameter(PARAM_PATH));
		String query = decodeParam(req.getParameter(PARAM_QUERY));
		JSONObject jsonParams = extractParams(req);
		Integer page = intParam(req, jsonParams, PARAM_PAGE);

		String entityQuery = null;
		if (allowAdvancedSearch) {
			try {
				entityQuery = extractBodyRequest(req);
			} catch (IOException e) {
				logger.error("Error while extracting request body: " + e.getMessage(), e);
			}
		}

		BeCPGQueryBuilder queryBuilder = BeCPGQueryBuilder.createQuery();

		boolean allVersion = booleanParam(req, jsonParams, PARAM_ALL_VERSION, false);
		boolean excludeSystems = booleanParam(req, jsonParams, PARAM_EXCLUDE_SYSTEMS, true);

		if (!allVersion) {
			if (excludeSystems) {
				queryBuilder.excludeDefaults();
			} else {
				queryBuilder.excludeVersions();
			}
		} else {
			if (excludeSystems) {
				queryBuilder.excludeSystems();
			}
		}
		if ((path != null) && (!path.isBlank())) {
			queryBuilder.inPath(path);
		}
		if ((query != null) && (!query.isBlank())) {
			queryBuilder.andFTSQuery(query);
		}
		if (entityQuery != null && !entityQuery.isBlank()) {
			JSONObject jsonEntity = new JSONObject(entityQuery);
			Map<String, String> criteria = remoteEntityService.toSearchCriterion(jsonEntity);
			QName type = entityType != null ? entityType : BeCPGModel.TYPE_ENTITY_V2;
			if (jsonEntity.has("type")) {
				type = QName.createQName(jsonEntity.getString("type"), namespaceService);
			}
			if (jsonEntity.has("parent")) {
				queryBuilder.parent(new NodeRef("workspace://SpacesStore/" + jsonEntity.getString("parent")));
			}
			
			Integer pageSize = maxResults;
			boolean isMaxResultsQuery = RepoConsts.MAX_RESULTS_UNLIMITED.equals(maxResults);
			if (BeCPGQueryBuilder.isIndexQuerySupported() && !isMaxResultsQuery) {
				IndexPageRequest pageRequest = IndexPageRequest.of(page, pageSize != null ? pageSize : RepoConsts.MAX_RESULTS_256,
						stringParam(req, jsonParams, PARAM_PAGE_CURSOR));
				PagingResults<NodeRef> indexPage = advSearchService.queryAdvSearchPage(type, queryBuilder, criteria, pageRequest);
				return withWarnings(queriedFieldsReadFilter(query, criteria).readable(indexPage), queryBuilder);
			}
			if (page == null || page <= 0 || isMaxResultsQuery) {
				page = 1;
			}
			if (pageSize == null) {
				pageSize = RepoConsts.MAX_RESULTS_256;
			}
			
			int advSearchMaxResults = page * pageSize + 1;
			if (isMaxResultsQuery || pageSize > RepoConsts.MAX_RESULTS_1000) {
				advSearchMaxResults = RepoConsts.MAX_RESULTS_5000; // unlimited in advSearch
			}
			
			List<NodeRef> advSearchResults = queriedFieldsReadFilter(query, criteria)
					.readable(advSearchService.queryAdvSearch(type, queryBuilder, criteria, advSearchMaxResults));
			int advSearchResultsSize = advSearchResults.size();
			List<NodeRef> pagingNodes;
			int startIndex = isMaxResultsQuery ? 0 : (page - 1) * pageSize;
			int endIndex = isMaxResultsQuery ? advSearchResultsSize : Math.min(startIndex + pageSize, advSearchResultsSize);

			if (startIndex >= advSearchResultsSize || advSearchResultsSize == 0) {
			    pagingNodes = List.of();
			} else {
			    pagingNodes = advSearchResults.subList(startIndex, endIndex);
			}
			boolean advSearchCapped = !isMaxResultsQuery && (advSearchResultsSize == advSearchMaxResults);
			return withWarnings(new PagingResults<NodeRef>() {
				@Override
				public boolean hasMoreItems() {
					return endIndex < advSearchResultsSize;
				}
				@Override
				public Pair<Integer, Integer> getTotalResultCount() {
					return new Pair<>(advSearchResultsSize, advSearchCapped ? null : advSearchResultsSize);
				}
				@Override
				public String getQueryExecutionId() {
					return null;
				}
				@Override
				public List<NodeRef> getPage() {
					return pagingNodes;
				}
			}, queryBuilder);
		} else {
			if (page != null ) {
				queryBuilder.page(page);
			}
			if (entityType != null) {
				queryBuilder.ofType(entityType);
			} else if ((query != null) && !query.toUpperCase().contains("TYPE")) {
				queryBuilder.ofType(BeCPGModel.TYPE_ENTITY_V2);
			}
			if (maxResults == null ) {
				queryBuilder.maxResults(RepoConsts.MAX_RESULTS_256);
			} else {
				queryBuilder.maxResults(maxResults);
			}
			PagingResults<NodeRef> refs = queryBuilder.inDBIfPossible().pagingResults();
			if ((refs != null) ) {
				if (logger.isDebugEnabled()) {
					logger.debug("Returning " + refs.getTotalResultCount() + " entities");
				}
				return queriedFieldsReadFilter(query, null).readable(withKnownTotalCount(refs, queryBuilder));
			}
			
			if (logger.isDebugEnabled()) {
				logger.debug("No entities found for query " + queryBuilder.toString());
			}
		}
		return new EmptyPagingResults<>();

	}

	/**
	 * Adds the warnings of the search to the page, for the JSON pagination block to tell the caller that the results
	 * are incomplete.
	 *
	 * @param results the page found
	 * @param queryBuilder the builder that ran the search
	 * @return the page, with the warnings when there are some
	 */
	static PagingResults<NodeRef> withWarnings(PagingResults<NodeRef> results, BeCPGQueryBuilder queryBuilder) {
		List<SearchWarning> warnings = queryBuilder.getWarnings();
		return warnings.isEmpty() ? results : new WarnedPagingResults(results, warnings);
	}

	/**
	 * Leaves out the entities matched through a field the current user may not read, so that a search
	 * filtered on a field hidden by a security rule does not tell its value (#37820).
	 *
	 * @param query the full text query, may be null
	 * @param criteria the advanced search criteria, may be null
	 * @return the filter of the results
	 */
	private QueriedFieldsReadFilter queriedFieldsReadFilter(String query, Map<String, String> criteria) {
		RemoteFieldReadAccess fieldReadAccess = new RemoteFieldReadAccess(securityService, nodeService, namespaceService);
		return new QueriedFieldsReadFilter(QueriedFieldsReadFilter.queriedFields(query, criteria, namespaceService), fieldReadAccess::canRead);
	}

	/**
	 * <p>Completes a page whose total is unknown with the number of matches reported by the index.</p>
	 *
	 * <p>The transactional query engine stops counting one row past the requested page, so it cannot tell
	 * how many entities match as soon as another page follows. The index reports that number without
	 * reading the nodes back, at the cost of its eventual consistency. An index that reports fewer
	 * entities than the page holds is not answering for this query, and the total is left unknown.</p>
	 *
	 * @param refs a {@link org.alfresco.query.PagingResults} object, the page returned by the query
	 * @param queryBuilder a {@link fr.becpg.repo.search.BeCPGQueryBuilder} object, the builder that ran the query
	 * @return a {@link org.alfresco.query.PagingResults} object
	 */
	private PagingResults<NodeRef> withKnownTotalCount(PagingResults<NodeRef> refs, BeCPGQueryBuilder queryBuilder) {

		if (refs.getTotalResultCount().getSecond() != null) {
			return refs;
		}

		int indexedCount = queryBuilder.indexedCount().intValue();
		if (indexedCount < refs.getPage().size()) {
			return refs;
		}

		int totalCount = Math.max(indexedCount, refs.getTotalResultCount().getFirst());

		return new PagingResults<NodeRef>() {
			@Override
			public List<NodeRef> getPage() {
				return refs.getPage();
			}

			@Override
			public boolean hasMoreItems() {
				return refs.hasMoreItems();
			}

			@Override
			public Pair<Integer, Integer> getTotalResultCount() {
				return new Pair<>(totalCount, totalCount);
			}

			@Override
			public String getQueryExecutionId() {
				return refs.getQueryExecutionId();
			}
		};
	}

	/**
	 * <p>extractBodyRequest.</p>
	 *
	 * @param req a {@link org.springframework.extensions.webscripts.WebScriptRequest} object
	 * @return a {@link java.lang.String} object
	 * @throws java.io.IOException if any.
	 */
	private String extractBodyRequest(WebScriptRequest req) throws IOException {
		if (req.getContent() == null) {
			return null;
		}
		return req.getContent().getContent();
	}

	/**
	 * <p>intParam.</p>
	 *
	 * @param req a {@link org.springframework.extensions.webscripts.WebScriptRequest} object
	 * @param paramName a {@link java.lang.String} object
	 * @return a {@link java.lang.Integer} object
	 */
	protected Integer intParam(WebScriptRequest req, String paramName) {
		return intParam(req, null, paramName);
	}

	/**
	 * <p>intParam.</p>
	 *
	 * @param req a {@link org.springframework.extensions.webscripts.WebScriptRequest} object
	 * @param jsonParams a {@link org.json.JSONObject} object
	 * @param paramName a {@link java.lang.String} object
	 * @return a {@link java.lang.Integer} object
	 */
	protected Integer intParam(WebScriptRequest req, JSONObject jsonParams, String paramName) {
		String paramString = req.getParameter(paramName);

		Integer ret = null;
		if (paramString != null) {
			try {
				ret = Integer.parseInt(paramString);
			} catch (NumberFormatException e) {
				logger.error("Cannot parse " + paramName + " argument", e);
			}
		}

		if (ret == null && jsonParams != null && jsonParams.has(paramName)) {
			ret = jsonParams.optInt(paramName);
		}

		return ret;
	}

	/**
	 * Reads a text parameter from the URL, or from the JSON params when the URL does not carry it.
	 *
	 * @param req the request
	 * @param jsonParams the JSON params, may be {@code null}
	 * @param paramName the parameter name
	 * @return the value, {@code null} when absent
	 */
	protected String stringParam(WebScriptRequest req, JSONObject jsonParams, String paramName) {
		String paramString = req.getParameter(paramName);
		if ((paramString == null) && (jsonParams != null) && jsonParams.has(paramName)) {
			return jsonParams.optString(paramName);
		}
		return paramString;
	}

	/**
	 * <p>booleanParam.</p>
	 *
	 * @param req a {@link org.springframework.extensions.webscripts.WebScriptRequest} object
	 * @param jsonParams a {@link org.json.JSONObject} object
	 * @param paramName a {@link java.lang.String} object
	 * @param defaultValue a boolean
	 * @return a boolean
	 */
	protected boolean booleanParam(WebScriptRequest req, JSONObject jsonParams, String paramName, boolean defaultValue) {
		String paramString = req.getParameter(paramName);
		if (paramString != null) {
			return Boolean.parseBoolean(paramString);
		}
		if (jsonParams != null && jsonParams.has(paramName)) {
			return jsonParams.optBoolean(paramName);
		}
		return defaultValue;
	}

	/**
	 * <p>findEntity.</p>
	 *
	 * A node the user cannot read answers 403, never 401: Share reloads the whole page on a 401,
	 * taking it for an expired session, which sends a wizard back to its first step.
	 *
	 * @param req a {@link org.springframework.extensions.webscripts.WebScriptRequest} object.
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 * @throws WebScriptException 403 when the node cannot be read, 404 when it does not exist
	 */
	protected NodeRef findEntity(WebScriptRequest req) {

		String nodeRef = req.getParameter(PARAM_NODEREF);
		if ((nodeRef != null) && !nodeRef.isBlank()) {
			NodeRef node = new NodeRef(nodeRef);
			if (nodeService.exists(node)) {
				if (AccessStatus.ALLOWED.equals(permissionService.hasReadPermission(node))) {
					return node;
				} else {
					throw accessDenied(node);
				}
			} else {
				throw new WebScriptException(Status.STATUS_NOT_FOUND ,"Node " + nodeRef + " doesn't exist in repository");
			}

		} else if (((req.getParameter(PARAM_PATH) == null) || req.getParameter(PARAM_PATH).isEmpty())
				&& ((req.getParameter(PARAM_QUERY) == null) || req.getParameter(PARAM_QUERY).isEmpty())) {
			throw new WebScriptException(Status.STATUS_NOT_IMPLEMENTED, "One of nodeRef query or path parameter is mandatory");
		}
		PagingResults<NodeRef> ret = findEntities(req, RepoConsts.MAX_RESULTS_SINGLE_VALUE, false);
		if ((ret != null) && !ret.getPage().isEmpty()) {
			return ret.getPage().get(0);
		}

		throw new WebScriptException(Status.STATUS_NOT_FOUND ,"No entity found for this parameters");
	}

	/**
	 * <p>sendOKStatus.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 * @param resp a {@link org.springframework.extensions.webscripts.WebScriptResponse} object.
	 * @param format a {@link fr.becpg.repo.entity.remote.RemoteEntityFormat} object.
	 * @throws java.io.IOException if any.
	 */
	protected void sendOKStatus(NodeRef entityNodeRef, WebScriptResponse resp, RemoteEntityFormat format) throws IOException {
		if ((resp != null) && (resp.getWriter() != null) && (entityNodeRef != null)) {
			if(RemoteEntityFormat.json.equals(format)) {
				JSONObject ret = new JSONObject();
				try {
					ret.put(PARAM_NODEREF, entityNodeRef);
					ret.put(STATUS, STATUS_SUCCESS);
	
					resp.setContentType(JSON_CONTENT_TYPE);
					resp.setContentEncoding("UTF-8");
					ret.write(resp.getWriter());
				} catch (JSONException e) {
					logger.error(e,e);
				}
			} else {
				resp.getWriter().write(entityNodeRef.toString());
			}
		}
	}

	/**
	 * <p>getFormat.</p>
	 *
	 * @param req a {@link org.springframework.extensions.webscripts.WebScriptRequest} object.
	 * @return a {@link fr.becpg.repo.entity.remote.RemoteEntityFormat} object.
	 */
	protected RemoteEntityFormat getFormat(WebScriptRequest req) {
		String format = req.getParameter(PARAM_FORMAT);
		if ((format != null) && RemoteEntityFormat.csv.toString().equalsIgnoreCase(format)) {
			return RemoteEntityFormat.csv;
		} else if ((format != null) && RemoteEntityFormat.xml_excel.toString().equalsIgnoreCase(format)) {
			return RemoteEntityFormat.xml_excel;
		} else if ((format != null) && RemoteEntityFormat.xml_all.toString().equalsIgnoreCase(format)) {
			return RemoteEntityFormat.xml_all;
		} else if ((format != null) && RemoteEntityFormat.xml_light.toString().equalsIgnoreCase(format)) {
			return RemoteEntityFormat.xml_light;
		} else if ((format != null) && RemoteEntityFormat.json.toString().equalsIgnoreCase(format)) {
			return RemoteEntityFormat.json;
		} else if ((format != null) && RemoteEntityFormat.json_all.toString().equalsIgnoreCase(format)) {
			return RemoteEntityFormat.json_all;
		} else if ((format != null) && RemoteEntityFormat.json_schema.toString().equalsIgnoreCase(format)) {
			return RemoteEntityFormat.json_schema;	
		} else if ((format != null) && RemoteEntityFormat.xsd.toString().equalsIgnoreCase(format)) {
			return RemoteEntityFormat.xsd;
		} else if ((format != null) && RemoteEntityFormat.xsd_excel.toString().equalsIgnoreCase(format)) {
			return RemoteEntityFormat.xsd_excel;
		}
		return RemoteEntityFormat.xml;
	}

	/**
	 * <p>getContentType.</p>
	 *
	 * @param req a {@link org.springframework.extensions.webscripts.WebScriptRequest} object.
	 * @return a {@link java.lang.String} object.
	 */
	protected String getContentType(WebScriptRequest req) {
		RemoteEntityFormat format = getFormat(req);
		if (RemoteEntityFormat.csv.equals(format)) {
			return "text/csv;charset=UTF-8";
		} else if (RemoteEntityFormat.json.equals(format) || RemoteEntityFormat.json_all.equals(format)) {
			return "application/json;charset=UTF-8";
		 } else if (RemoteEntityFormat.json_schema.equals(format)) {
			return "application/schema+json;charset=UTF-8"; 
		} else {
			return "application/xml";
		}
	}

	/**
	 * <p>extractFields.</p>
	 *
	 * @param req a {@link org.springframework.extensions.webscripts.WebScriptRequest} object.
	 * @return a {@link java.util.List} object.
	 */
	public Set<String> extractFields(WebScriptRequest req) {
		Set<String> fields = new HashSet<>();
		String fieldsParams = req.getParameter(PARAM_FIELDS);
		if ((fieldsParams != null) && (!fieldsParams.isBlank())) {

			for (String field : decodeParam(fieldsParams).split(",")) {
				fields.add(field);
				if (field.contains("|")) {
					fields.add(field.split("\\|")[0]);
				}
			}
		}
		return fields;
	}

	/**
	 * <p>extractLists.</p>
	 *
	 * @param req a {@link org.springframework.extensions.webscripts.WebScriptRequest} object.
	 * @return a {@link java.util.List} object.
	 */
	public Set<String> extractLists(WebScriptRequest req) {
		Set<String> lists = new HashSet<>();
		String listsParams = req.getParameter(PARAM_LISTS);
		
		if ((listsParams != null) && (!listsParams.isEmpty())) {

			String[] splitted = decodeParam(listsParams).split(",");
			for (String list : splitted) {
				
				String listToAdd = "";
				if (list.contains("@")) {
					String firstPart = list.split("@")[0];
					String secondPart = list.split("@")[1];
					listToAdd = formatListName(firstPart) + "@" + secondPart;
				} else {
					listToAdd = formatListName(list);
				}
				lists.add(listToAdd);
			}
		}
		return lists;
	}

	/**
	 * <p>formatListName.</p>
	 *
	 * @param list a {@link java.lang.String} object
	 * @return a {@link java.lang.String} object
	 */
	private String formatListName(String list) {
		String[] listName = list.split(":");
		if (listName.length > 1) {
			if (listName[0].startsWith("!")) {
				return "!" + listName[1];
			}
			return listName[1];
		}
		return listName[0];
	}

	/** Constant <code>BASE_64_PREFIX="b64-"</code> */
	private static final String BASE_64_PREFIX = "b64-";
	
	/** Constant <code>replacementMaps</code> */
	private static final Map<String,String> replacementMaps = new HashMap<>();
	{
		replacementMaps.put("bcpg:", "§");
	}
	
	
	/**
	 * <p>decodeParam.</p>
	 *
	 * @param param a {@link java.lang.String} object
	 * @return a {@link java.lang.String} object
	 */
	protected static  String decodeParam(String param)   {
		if ((param != null) && param.startsWith(BASE_64_PREFIX) ) {
		     try {
				 Inflater decompresser = new Inflater();
				 byte[] compressedData = Base64.decodeBase64(param.replaceFirst(BASE_64_PREFIX, ""));
			     decompresser.setInput(compressedData, 0, compressedData.length);
			     byte[] output = new byte[100000];
			     
			     int decompressedDataLength = decompresser.inflate(output);
			     decompresser.end();
			     String ret = (new String(output, 0, decompressedDataLength, StandardCharsets.UTF_8));
			     for(Entry<String,String> entry: replacementMaps.entrySet()) {
			    	 ret = ret.replaceAll( entry.getValue(), entry.getKey());
					}
			     
		    	 return ret;
			} catch (DataFormatException e) {
				logger.error("Error decoding param: "+ param,e);
			}
		}
		return param;
	}
	
	/**
	 * <p>extractParams.</p>
	 *
	 * @param req a {@link org.springframework.extensions.webscripts.WebScriptRequest} object
	 * @return a {@link org.json.JSONObject} object
	 */
	protected JSONObject extractParams(WebScriptRequest req) {

		JSONObject jsonParams = null;
		
		String params = req.getParameter(PARAM_PARAMS);
		if ((params != null) && !params.isEmpty()) {

			try {
				jsonParams = new JSONObject(params);
			} catch (JSONException e) {
				logger.error("Cannot parse params:" + params);
			}
		}
		
		for (String parameterName : req.getParameterNames()) {
			
			String jsonParamName = extractJsonParamName(parameterName);
			if (jsonParamName != null && !jsonParamName.isBlank()) {
				if (jsonParams == null) {
					jsonParams = new JSONObject();
				}
				jsonParams.put(jsonParamName, JSONObject.stringToValue(req.getParameter(parameterName)));
			}
		}
		
		return jsonParams;
	}

	/**
	 * <p>extractJsonParamName.</p>
	 *
	 * @param parameterName a {@link java.lang.String} object
	 * @return a {@link java.lang.String} object
	 */
	protected String extractJsonParamName(String parameterName) {
		if (parameterName.startsWith(JSON_PARAM)) {
			String[] split = parameterName.split(JSON_PARAM);
			
			if (split.length > 1) {
				String jsonParamName = split[1];
				char[] c = jsonParamName.toCharArray();
				c[0] = Character.toLowerCase(c[0]);
				return new String(c);
			}
		}
		
		return null;
	}
	

	/**
	 * <p>isBrokenPipe.</p>
	 *
	 * @param t a {@link java.lang.Throwable} object
	 * @return a boolean
	 */
	protected boolean isBrokenPipe(Throwable t) {
		while (t != null) {
			if (t instanceof IOException) {
				String msg = t.getMessage();
				if (msg != null && (
					"Broken pipe".equalsIgnoreCase(msg) ||
					"Connection reset".equalsIgnoreCase(msg) ||
					msg.contains("ClientAbortException") ||
					msg.contains("Connection aborted"))) {
					return true;
				}
			}
			
			String className = t.getClass().getName();
			if (className.endsWith("ClientAbortException") ||
				className.endsWith("ConnectionResetException")) {
				return true;
			}
			
			for (Throwable s : t.getSuppressed()) {
				if (isBrokenPipe(s)) {
					return true;
				}
			}
			
			t = t.getCause();
		}
		return false;
	}

	/** Constant <code>ACCESS_DENIED_MESSAGE="You have no right to see this node"</code> */
	protected static final String ACCESS_DENIED_MESSAGE = "You have no right to see this node";

	/**
	 * <p>accessDenied.</p>
	 *
	 * Builds the refusal to report to the caller, and records it without its stack: a permission
	 * the caller does not hold is an answer, not a server fault.
	 *
	 * @param nodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return the {@link org.springframework.extensions.webscripts.WebScriptException} to throw
	 */
	protected WebScriptException accessDenied(NodeRef nodeRef) {
		logger.warn("User " + AuthenticationUtil.getFullyAuthenticatedUser() + " is not allowed to read " + nodeRef);
		return new WebScriptException(Status.STATUS_FORBIDDEN, ACCESS_DENIED_MESSAGE);
	}

	/**
	 * <p>endOnError.</p>
	 *
	 * Reports the error to the caller, unless the response output stream has already been taken:
	 * the container then renders the error by asking the response for its writer, which fails on
	 * "getOutputStream() has already been called" and replaces the real cause with a message about
	 * the response. Past that point the caller keeps the truncated body it already holds, and the
	 * cause is only what the log says.
	 *
	 * @param resp a {@link org.springframework.extensions.webscripts.WebScriptResponse} object
	 * @param streaming whether the response output stream has already been taken
	 * @param error the error to report
	 */
	protected void endOnError(WebScriptResponse resp, boolean streaming, WebScriptException error) {
		if (streaming) {
			return;
		}
		resp.reset();
		throw error;
	}

	/**
	 * <p>isAccessDenied.</p>
	 *
	 * <p>Walks the cause chain for a refused permission. Both types are looked for on purpose: the
	 * {@code NodeService} AOP proxy translates the acegi one into
	 * {@link org.alfresco.repo.security.permissions.AccessDeniedException} before it leaves, and the
	 * two classes share no hierarchy. The export then wraps whichever it got into a
	 * {@link fr.becpg.common.BeCPGException}, so only the chain tells a refusal apart from a
	 * genuine internal error.</p>
	 *
	 * @param t a {@link java.lang.Throwable} object
	 * @return a boolean
	 */
	protected boolean isAccessDenied(Throwable t) {
		return ExceptionStackUtil.getCause(t, AccessDeniedException.class,
				org.alfresco.repo.security.permissions.AccessDeniedException.class) != null;
	}

}
