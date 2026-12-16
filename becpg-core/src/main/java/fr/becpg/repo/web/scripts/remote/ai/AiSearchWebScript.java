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
package fr.becpg.repo.web.scripts.remote.ai;

import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.alfresco.query.PagingResults;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;
import org.alfresco.util.Pair;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptException;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.repo.entity.remote.extractor.RemoteFieldReadAccess;
import fr.becpg.repo.helper.BeCPGQueryHelper;
import fr.becpg.repo.search.hybrid.HybridEntitySearchService;
import fr.becpg.repo.search.hybrid.HybridSearchQuery;
import fr.becpg.repo.search.hybrid.SearchMode;
import fr.becpg.repo.web.scripts.remote.AbstractEntityWebScript;

/**
 * <p>AI-oriented entity search ({@code /becpg/remote/ai/search}).</p>
 * <p>
 * Reuses the standard search dispatch ({@link #findEntities}) — simple full-text search via {@code ?query=},
 * or an advanced criteria search via a POST JSON body — but returns a <b>compact</b> result
 * ({@code nodeRef}, {@code type}, {@code name}, {@code code}) instead of full entity serialization, to keep
 * AI token usage low. Search runs as the authenticated user, so tenant and permission filtering are inherited.
 * <p>
 * <b>Optional {@code fields} projection — performance-conscious by design.</b> When {@code ?fields=ns:p1,ns:p2}
 * is supplied, each hit also carries those properties under a {@code fields} object. To keep the cost bounded
 * and predictable we read the node's property map <b>once</b> ({@link org.alfresco.service.cmr.repository.NodeService#getProperties})
 * and return the requested <b>plain property values as-is</b>: we deliberately do <b>not</b> resolve
 * associations, characteristic names or datalists here (that is the expensive part of full serialization).
 * The number of projected fields is capped ({@link #MAX_PROJECTION_FIELDS}) and results are bounded by
 * {@code maxResults}. For richer (assoc-resolved) data the caller fetches the single entity on demand.
 * <p>
 * The code and the projected fields follow the field security rules of the user, like the remote export:
 * Chef AI and the MCP server search through this script (#37820).
 * <p>
 * With {@code becpg.search.hybrid.enabled=true} on the Elasticsearch subsystem, a first page of a plain text GET search
 * is ranked by {@link HybridEntitySearchService}: lexical and k-NN rankings fused, exact identifier matches first.
 * {@code mode=lexical} keeps the lexical ranking, {@code mode=semantic} ranks by the k-NN distance only (a search by
 * meaning), {@code mode=auto} (default) and {@code mode=hybrid} fuse both. {@code type=<prefix:name>} restricts the
 * entities, on both rankings, so that a typed search stays plain text. {@code aspects=sensory,composition} compares only
 * those embedding aspects of the entities (the aspects of the AI channel). The answer tells the {@code mode} that ran.
 *
 * @author matthieu
 */
public class AiSearchWebScript extends AbstractEntityWebScript {

	private static final int DEFAULT_MAX_RESULTS = 25;

	/** Hard cap on the number of projected fields, to keep the per-hit cost bounded. */
	private static final int MAX_PROJECTION_FIELDS = 20;

	private static final String METHOD_GET = "GET";

	private static final String PARAM_MODE = "mode";

	private static final String PARAM_ASPECTS = "aspects";

	private HybridEntitySearchService hybridEntitySearchService;

	/**
	 * Sets the hybrid search, used only when enabled.
	 *
	 * @param hybridEntitySearchService the hybrid search
	 */
	public void setHybridEntitySearchService(HybridEntitySearchService hybridEntitySearchService) {
		this.hybridEntitySearchService = hybridEntitySearchService;
	}

	/** {@inheritDoc} */
	@Override
	protected void executeInternal(WebScriptRequest req, WebScriptResponse resp) throws IOException {

		Integer maxResults = intParam(req, PARAM_MAX_RESULTS);
		if ((maxResults == null) || (maxResults <= 0) || (maxResults > maxResultsLimit())) {
			maxResults = DEFAULT_MAX_RESULTS;
		}

		Set<QName> projectedFields = parseFields(req.getParameter("fields"));

		String query = decodeParam(req.getParameter(PARAM_QUERY));
		if (!BeCPGQueryHelper.isValidFTSQuery(query)) {
			throw new WebScriptException(Status.STATUS_BAD_REQUEST, "Malformed full-text query");
		}

		SearchMode askedMode = parseMode(req);
		QName type = parseType(req);
		SearchMode mode = effectiveMode(req, query, askedMode);
		PagingResults<NodeRef> results = switch (mode) {
		case HYBRID, SEMANTIC -> findRanked(req, query, type, maxResults, mode);
		default -> findEntities(req, maxResults, true, type);
		};

		RemoteFieldReadAccess fieldReadAccess = new RemoteFieldReadAccess(securityService, nodeService, namespaceService);
		AiSearchHitWriter hitWriter = new AiSearchHitWriter(namespaceService, projectedFields, fieldReadAccess::canRead);

		try {
			JSONArray items = new JSONArray();
			for (NodeRef nodeRef : results.getPage()) {
				// Single property read per node (properties are loaded/cached with the node) — no extra
				// per-field lookups, no association/datalist resolution.
				items.put(hitWriter.write(nodeRef, nodeService.getType(nodeRef), nodeService.getProperties(nodeRef)));
			}

			JSONObject out = new JSONObject();
			out.put("count", items.length());
			out.put("hasMoreItems", results.hasMoreItems());
			out.put("mode", mode.name().toLowerCase(Locale.ROOT));
			out.put("items", items);

			resp.setContentType("application/json");
			resp.setContentEncoding("UTF-8");
			resp.getWriter().write(out.toString());
			resp.setStatus(Status.STATUS_OK);
		} catch (JSONException e) {
			throw new WebScriptException("Cannot serialize AI search result: " + e.getMessage());
		}
	}

	/**
	 * Chooses the ranking: the k-NN rankings run only on the first page of a plain text GET search with the hybrid
	 * search enabled; otherwise, and for {@link SearchMode#LEXICAL}, the lexical one.
	 */
	private SearchMode effectiveMode(WebScriptRequest req, String query, SearchMode askedMode) {
		if ((askedMode == SearchMode.LEXICAL) || (hybridEntitySearchService == null) || !hybridEntitySearchService.appliesTo(query)
				|| !METHOD_GET.equalsIgnoreCase(getDescription().getMethod())) {
			return SearchMode.LEXICAL;
		}
		Integer page = intParam(req, PARAM_PAGE);
		if ((page != null) && (page > 1)) {
			return SearchMode.LEXICAL;
		}
		return askedMode == SearchMode.SEMANTIC ? SearchMode.SEMANTIC : SearchMode.HYBRID;
	}

	private static SearchMode parseMode(WebScriptRequest req) {
		try {
			return SearchMode.parse(req.getParameter(PARAM_MODE));
		} catch (IllegalArgumentException e) {
			throw new WebScriptException(Status.STATUS_BAD_REQUEST, "Unknown search mode, expected auto, lexical, hybrid or semantic");
		}
	}

	private static List<String> parseAspects(WebScriptRequest req) {
		String aspects = req.getParameter(PARAM_ASPECTS);
		if ((aspects == null) || aspects.isBlank()) {
			return List.of();
		}
		return java.util.Arrays.stream(aspects.split(",")).map(String::strip).filter(aspect -> !aspect.isEmpty()).toList();
	}

	private QName parseType(WebScriptRequest req) {
		String type = req.getParameter(PARAM_TYPE);
		if ((type == null) || type.isBlank()) {
			return null;
		}
		try {
			return QName.createQName(type.strip(), namespaceService);
		} catch (RuntimeException e) {
			throw new WebScriptException(Status.STATUS_BAD_REQUEST, "Unknown type " + type);
		}
	}

	private PagingResults<NodeRef> findRanked(WebScriptRequest req, String query, QName type, int maxResults, SearchMode mode) {
		PagingResults<NodeRef> lexical = findEntities(req, hybridEntitySearchService.lexicalDepth(maxResults), true, type);
		String path = decodeParam(req.getParameter(PARAM_PATH));
		HybridSearchQuery hybridQuery = new HybridSearchQuery(query, lexical.getPage(), path, type, parseAspects(req));
		List<NodeRef> ranked = mode == SearchMode.SEMANTIC ? hybridEntitySearchService.rankByMeaning(hybridQuery)
				: hybridEntitySearchService.rank(hybridQuery);
		return firstPage(ranked, maxResults);
	}

	private static PagingResults<NodeRef> firstPage(List<NodeRef> ranked, int maxResults) {
		List<NodeRef> page = ranked.subList(0, Math.min(maxResults, ranked.size()));
		return new PagingResults<>() {
			@Override
			public List<NodeRef> getPage() {
				return page;
			}

			@Override
			public boolean hasMoreItems() {
				return ranked.size() > maxResults;
			}

			@Override
			public Pair<Integer, Integer> getTotalResultCount() {
				return new Pair<>(ranked.size(), null);
			}

			@Override
			public String getQueryExecutionId() {
				return null;
			}
		};
	}

	/**
	 * Parses a comma-separated {@code fields} parameter into a bounded set of property QNames. Unknown
	 * prefixes / malformed tokens are skipped (best-effort), and the set is capped to keep the cost bounded.
	 */
	private Set<QName> parseFields(String fieldsParam) {
		Set<QName> fields = new LinkedHashSet<>();
		if ((fieldsParam == null) || fieldsParam.isBlank()) {
			return fields;
		}
		for (String token : fieldsParam.split(",")) {
			String trimmed = token.trim();
			if (trimmed.isEmpty()) {
				continue;
			}
			try {
				fields.add(QName.createQName(trimmed, namespaceService));
			} catch (Exception e) {
				// ignore unknown prefix / malformed field, keep the search resilient
			}
			if (fields.size() >= MAX_PROJECTION_FIELDS) {
				break;
			}
		}
		return fields;
	}

}
