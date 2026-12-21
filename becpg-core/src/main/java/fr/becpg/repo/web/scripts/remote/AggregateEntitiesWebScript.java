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

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.repository.StoreRef;
import org.alfresco.service.cmr.search.LimitBy;
import org.alfresco.service.cmr.search.QueryConsistency;
import org.alfresco.service.cmr.search.ResultSet;
import org.alfresco.service.cmr.search.SearchService;
import org.alfresco.service.namespace.NamespaceException;
import org.alfresco.service.namespace.QName;
import org.json.JSONException;
import org.json.JSONObject;
import org.opensearch.client.opensearch._types.aggregations.Aggregate;
import org.opensearch.client.opensearch._types.aggregations.Aggregation;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptException;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.repo.helper.BeCPGQueryHelper;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.search.BeCPGSearchParameters;

/**
 * Computes exact counts and OpenSearch aggregations ({@code terms}, inclusive {@code range}, {@code ancestors}, with
 * recursive sub-aggregations) in one read-only call ({@code POST /becpg/remote/entity/aggregate}).
 *
 * <p>Returns HTTP 501 when the repository does not search on the Elasticsearch/OpenSearch subsystem.</p>
 */
public class AggregateEntitiesWebScript extends AbstractEntityWebScript {

    private static final String KEY_TYPE = "type";
    private static final String KEY_QUERY = "query";
    private static final String KEY_AGGREGATIONS = "aggregations";
    private static final String KEY_TOTAL = "total";

    private DictionaryService dictionaryService;

    private SearchService searchService;

    /**
     * @param dictionaryService resolves property and association definitions
     */
    public void setDictionaryService(DictionaryService dictionaryService) {
        this.dictionaryService = dictionaryService;
    }

    /**
     * @param searchService executes the OpenSearch aggregation query
     */
    public void setSearchService(SearchService searchService) {
        this.searchService = searchService;
    }

    /** {@inheritDoc} */
    @Override
    protected void executeInternal(WebScriptRequest req, WebScriptResponse resp) throws IOException {
        if (!BeCPGQueryBuilder.isIndexQuerySupported()) {
            throw new WebScriptException(Status.STATUS_NOT_IMPLEMENTED, "Entity aggregations require OpenSearch");
        }
        JSONObject body = readBody(req);
        String aftsQuery = buildAftsQuery(body);
        EntityAggregationTranslator translator = new EntityAggregationTranslator(dictionaryService, namespaceService);
        Map<String, Aggregation> aggregations = parseAggregations(translator, body.optJSONObject(KEY_AGGREGATIONS));

        BeCPGSearchParameters searchParameters = buildSearchParameters(aftsQuery, aggregations);
        Map<String, Aggregate> results = new LinkedHashMap<>();
        searchParameters.setResponseSink((aggs, lastSortValues) -> results.putAll(aggs));

        long total = executeSearch(searchParameters);
        writeResponse(resp, total, translator, results);
    }

    private JSONObject readBody(WebScriptRequest req) throws IOException {
        if (req.getContent() == null) {
            throw new WebScriptException(Status.STATUS_BAD_REQUEST, "A JSON request body is required");
        }
        String raw = req.getContent().getContent();
        if ((raw == null) || raw.isBlank()) {
            throw new WebScriptException(Status.STATUS_BAD_REQUEST, "A JSON request body is required");
        }
        try {
            return new JSONObject(raw);
        } catch (JSONException e) {
            throw new WebScriptException(Status.STATUS_BAD_REQUEST, "Malformed JSON body: " + e.getMessage(), e);
        }
    }

    private String buildAftsQuery(JSONObject body) {
        String rawQuery = body.optString(KEY_QUERY, "");
        if (!rawQuery.isBlank() && !BeCPGQueryHelper.isValidFTSQuery(rawQuery)) {
            throw new WebScriptException(Status.STATUS_BAD_REQUEST, "Malformed full-text query");
        }
        BeCPGQueryBuilder queryBuilder = BeCPGQueryBuilder.createQuery().excludeDefaults();
        String type = body.optString(KEY_TYPE, "");
        if (!type.isBlank()) {
            queryBuilder.inType(parseType(type));
        }
        if (!rawQuery.isBlank()) {
            queryBuilder.andFTSQuery(rawQuery);
        }
        if (type.isBlank() && rawQuery.isBlank()) {
            throw new WebScriptException(Status.STATUS_BAD_REQUEST, "Either type or query is required");
        }
        return queryBuilder.toString();
    }

    private QName parseType(String type) {
        try {
            return QName.createQName(type.trim(), namespaceService);
        } catch (NamespaceException e) {
            throw new WebScriptException(Status.STATUS_BAD_REQUEST, "Unknown type: " + type, e);
        }
    }

    private static Map<String, Aggregation> parseAggregations(EntityAggregationTranslator translator, JSONObject aggregationsJson) {
        try {
            return translator.parseAggregations(aggregationsJson);
        } catch (IllegalArgumentException e) {
            throw new WebScriptException(Status.STATUS_BAD_REQUEST, e.getMessage(), e);
        }
    }

    private static BeCPGSearchParameters buildSearchParameters(String aftsQuery, Map<String, Aggregation> aggregations) {
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();
        searchParameters.addStore(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE);
        searchParameters.setLanguage(SearchService.LANGUAGE_FTS_ALFRESCO);
        searchParameters.setQuery(aftsQuery);
        searchParameters.setQueryConsistency(QueryConsistency.EVENTUAL);
        searchParameters.setLimitBy(LimitBy.FINAL_SIZE);
        searchParameters.setLimit(0);
        for (Map.Entry<String, Aggregation> entry : aggregations.entrySet()) {
            searchParameters.addAggregation(entry.getKey(), entry.getValue());
        }
        return searchParameters;
    }

    private long executeSearch(BeCPGSearchParameters searchParameters) {
        ResultSet resultSet = null;
        try {
            resultSet = searchService.query(searchParameters);
            return resultSet.getNumberFound();
        } finally {
            if (resultSet != null) {
                resultSet.close();
            }
        }
    }

    private static void writeResponse(WebScriptResponse resp, long total, EntityAggregationTranslator translator,
            Map<String, Aggregate> results) throws IOException {
        try {
            JSONObject out = new JSONObject();
            out.put(KEY_TOTAL, total);
            out.put(KEY_AGGREGATIONS, translator.formatAggregations(results));
            resp.setContentType("application/json");
            resp.setContentEncoding("UTF-8");
            resp.getWriter().write(out.toString());
            resp.setStatus(Status.STATUS_OK);
        } catch (JSONException e) {
            throw new WebScriptException("Cannot serialize aggregation result: " + e.getMessage(), e);
        }
    }
}
