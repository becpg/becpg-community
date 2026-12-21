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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.namespace.NamespaceException;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.opensearch.client.json.JsonData;
import org.opensearch.client.opensearch._types.aggregations.Aggregate;
import org.opensearch.client.opensearch._types.aggregations.Aggregation;
import org.opensearch.client.opensearch._types.aggregations.Buckets;
import org.opensearch.client.opensearch._types.aggregations.DoubleTermsBucket;
import org.opensearch.client.opensearch._types.aggregations.FiltersBucket;
import org.opensearch.client.opensearch._types.aggregations.LongTermsBucket;
import org.opensearch.client.opensearch._types.aggregations.StringTermsBucket;
import org.opensearch.client.opensearch._types.aggregations.TermsAggregation;
import org.opensearch.client.opensearch._types.query_dsl.Query;
import org.opensearch.client.opensearch._types.query_dsl.QueryBuilders;
import org.opensearch.client.opensearch._types.query_dsl.RangeQuery;

import fr.becpg.repo.search.index.IndexContract;

/**
 * Translates the JSON aggregation definitions of {@code POST /becpg/remote/entity/aggregate} into OpenSearch
 * {@link Aggregation} objects ({@code terms}, inclusive {@code range}, {@code ancestors}, with recursive
 * sub-aggregations) and formats the returned OpenSearch {@link Aggregate} trees back into JSON.
 */
public class EntityAggregationTranslator {

    static final int DEFAULT_SIZE = 50;
    static final int MAX_SIZE = 500;
    static final int MAX_DEPTH = 3;
    static final int MAX_AGGREGATIONS_PER_LEVEL = 20;
    static final int MAX_RANGES = 50;
    static final int MAX_ANCESTOR_INCLUDES = 500;

    private static final String ANCESTOR_FIELD = "ANCESTOR";
    private static final String KEY_TERMS = "terms";
    private static final String KEY_RANGE = "range";
    private static final String KEY_ANCESTORS = "ancestors";
    private static final String KEY_AGGREGATIONS = "aggregations";
    private static final String KEY_FIELD = "field";
    private static final String KEY_SIZE = "size";
    private static final String KEY_RANGES = "ranges";
    private static final String KEY_KEY = "key";
    private static final String KEY_FROM = "from";
    private static final String KEY_TO = "to";
    private static final String KEY_INCLUDE = "include";
    private static final String KEY_BUCKETS = "buckets";
    private static final String KEY_COUNT = "count";
    private static final String KEY_OTHER_COUNT = "otherCount";

    private final DictionaryService dictionaryService;
    private final NamespaceService namespaceService;

    /**
     * Creates the translator.
     *
     * @param dictionaryService resolves property and association definitions
     * @param namespaceService resolves prefixed QNames
     */
    public EntityAggregationTranslator(DictionaryService dictionaryService, NamespaceService namespaceService) {
        this.dictionaryService = dictionaryService;
        this.namespaceService = namespaceService;
    }

    /**
     * Parses a JSON object of named aggregations into OpenSearch aggregations.
     *
     * @param aggregationsJson the {@code aggregations} JSON object, may be {@code null}
     * @return the OpenSearch aggregations by name
     * @throws IllegalArgumentException when an aggregation definition or field is invalid
     */
    public Map<String, Aggregation> parseAggregations(JSONObject aggregationsJson) {
        return parseLevel(aggregationsJson, 0);
    }

    /**
     * Formats OpenSearch aggregation results into the remote API JSON format.
     *
     * @param results the OpenSearch aggregates by name
     * @return the JSON object of formatted aggregations
     * @throws JSONException when JSON serialization fails
     */
    public JSONObject formatAggregations(Map<String, Aggregate> results) throws JSONException {
        JSONObject out = new JSONObject();
        for (Map.Entry<String, Aggregate> entry : results.entrySet()) {
            out.put(entry.getKey(), formatAggregate(entry.getValue()));
        }
        return out;
    }

    private Map<String, Aggregation> parseLevel(JSONObject aggregationsJson, int depth) {
        Map<String, Aggregation> parsed = new LinkedHashMap<>();
        if (aggregationsJson == null) {
            return parsed;
        }
        if (depth >= MAX_DEPTH) {
            throw new IllegalArgumentException("Aggregation nesting exceeds maximum depth " + MAX_DEPTH);
        }
        if (aggregationsJson.length() > MAX_AGGREGATIONS_PER_LEVEL) {
            throw new IllegalArgumentException("Too many aggregations at one level (max " + MAX_AGGREGATIONS_PER_LEVEL + ")");
        }
        for (String name : aggregationsJson.keySet()) {
            JSONObject def = aggregationsJson.optJSONObject(name);
            if (def == null) {
                throw new IllegalArgumentException("Aggregation '" + name + "' must be a JSON object");
            }
            parsed.put(name, parseOne(name, def, depth));
        }
        return parsed;
    }

    private Aggregation parseOne(String name, JSONObject def, int depth) {
        Map<String, Aggregation> subAggs = parseLevel(def.optJSONObject(KEY_AGGREGATIONS), depth + 1);
        return Aggregation.of(builder -> {
            Aggregation.Builder.ContainerBuilder container;
            if (def.has(KEY_TERMS)) {
                container = builder.terms(parseTerms(def.optJSONObject(KEY_TERMS), name));
            } else if (def.has(KEY_RANGE)) {
                container = builder.filters(f -> f.filters(b -> b.keyed(parseRangeFilters(def.optJSONObject(KEY_RANGE), name))));
            } else if (def.has(KEY_ANCESTORS)) {
                container = builder.terms(parseAncestors(def.optJSONObject(KEY_ANCESTORS), name));
            } else {
                throw new IllegalArgumentException("Aggregation '" + name + "' must declare terms, range or ancestors");
            }
            if (!subAggs.isEmpty()) {
                container.aggregations(subAggs);
            }
            return container;
        });
    }

    private TermsAggregation parseTerms(JSONObject termsJson, String name) {
        if (termsJson == null) {
            throw new IllegalArgumentException("terms of '" + name + "' must be a JSON object");
        }
        String indexField = resolveTermsField(termsJson.optString(KEY_FIELD, ""));
        int size = clampSize(termsJson.optInt(KEY_SIZE, DEFAULT_SIZE));
        return new TermsAggregation.Builder().field(indexField).size(size).build();
    }

    private Map<String, Query> parseRangeFilters(JSONObject rangeJson, String name) {
        if (rangeJson == null) {
            throw new IllegalArgumentException("range of '" + name + "' must be a JSON object");
        }
        String indexField = resolveRangeField(rangeJson.optString(KEY_FIELD, ""));
        JSONArray ranges = rangeJson.optJSONArray(KEY_RANGES);
        if ((ranges == null) || ranges.isEmpty()) {
            throw new IllegalArgumentException("range of '" + name + "' requires a non-empty ranges array");
        }
        if (ranges.length() > MAX_RANGES) {
            throw new IllegalArgumentException("range of '" + name + "' exceeds maximum of " + MAX_RANGES + " buckets");
        }
        Map<String, Query> filters = new LinkedHashMap<>();
        for (int i = 0; i < ranges.length(); i++) {
            JSONObject bucket = ranges.optJSONObject(i);
            if (bucket == null) {
                throw new IllegalArgumentException("Each range entry of '" + name + "' must be an object");
            }
            String key = bucket.optString(KEY_KEY, "");
            if (key.isBlank()) {
                throw new IllegalArgumentException("Each range entry of '" + name + "' requires a key");
            }
            filters.put(key, buildInclusiveRangeQuery(indexField, bucket));
        }
        return filters;
    }

    private static Query buildInclusiveRangeQuery(String indexField, JSONObject bucket) {
        RangeQuery.Builder range = QueryBuilders.range().field(indexField);
        String from = bucket.optString(KEY_FROM, "");
        String to = bucket.optString(KEY_TO, "");
        if (!from.isBlank()) {
            range.gte(JsonData.of(from));
        }
        if (!to.isBlank()) {
            range.lte(JsonData.of(to));
        }
        return range.build().toQuery();
    }

    private TermsAggregation parseAncestors(JSONObject ancestorsJson, String name) {
        if (ancestorsJson == null) {
            throw new IllegalArgumentException("ancestors of '" + name + "' must be a JSON object");
        }
        int size = clampSize(ancestorsJson.optInt(KEY_SIZE, DEFAULT_SIZE));
        TermsAggregation.Builder terms = new TermsAggregation.Builder().field(ANCESTOR_FIELD).size(size);
        JSONArray include = ancestorsJson.optJSONArray(KEY_INCLUDE);
        if ((include != null) && !include.isEmpty()) {
            if (include.length() > MAX_ANCESTOR_INCLUDES) {
                throw new IllegalArgumentException("ancestors include list of '" + name + "' exceeds " + MAX_ANCESTOR_INCLUDES);
            }
            List<String> values = new ArrayList<>(include.length());
            for (int i = 0; i < include.length(); i++) {
                String ref = include.optString(i, "");
                if (!ref.isBlank()) {
                    values.add(ref);
                }
            }
            if (!values.isEmpty()) {
                terms.include(inc -> inc.terms(values));
            }
        }
        return terms.build();
    }

    private String resolveTermsField(String prefixedField) {
        QName qname = parseQName(prefixedField);
        AssociationDefinition association = dictionaryService.getAssociation(qname);
        if (association != null) {
            return IndexContract.field(qname, namespaceService);
        }
        PropertyDefinition property = dictionaryService.getProperty(qname);
        if (property != null) {
            return IndexContract.untokenizedField(qname, namespaceService);
        }
        throw new IllegalArgumentException("Unknown field: " + prefixedField);
    }

    private String resolveRangeField(String prefixedField) {
        QName qname = parseQName(prefixedField);
        if (dictionaryService.getProperty(qname) == null) {
            throw new IllegalArgumentException("Unknown range field: " + prefixedField);
        }
        return IndexContract.field(qname, namespaceService);
    }

    private QName parseQName(String prefixedField) {
        if ((prefixedField == null) || prefixedField.isBlank()) {
            throw new IllegalArgumentException("field is required");
        }
        try {
            return QName.createQName(prefixedField.trim(), namespaceService);
        } catch (NamespaceException e) {
            throw new IllegalArgumentException("Invalid field QName: " + prefixedField, e);
        }
    }

    private static int clampSize(int size) {
        if (size <= 0) {
            return DEFAULT_SIZE;
        }
        return Math.min(size, MAX_SIZE);
    }

    private JSONObject formatAggregate(Aggregate aggregate) throws JSONException {
        JSONObject out = new JSONObject();
        JSONArray buckets = new JSONArray();
        if (aggregate.isSterms()) {
            for (StringTermsBucket bucket : aggregate.sterms().buckets().array()) {
                buckets.put(formatBucket(bucket.key(), bucket.docCount(), bucket.aggregations()));
            }
            out.put(KEY_OTHER_COUNT, aggregate.sterms().sumOtherDocCount());
        } else if (aggregate.isLterms()) {
            for (LongTermsBucket bucket : aggregate.lterms().buckets().array()) {
                buckets.put(formatBucket(bucket.key(), bucket.docCount(), bucket.aggregations()));
            }
            out.put(KEY_OTHER_COUNT, aggregate.lterms().sumOtherDocCount());
        } else if (aggregate.isDterms()) {
            for (DoubleTermsBucket bucket : aggregate.dterms().buckets().array()) {
                buckets.put(formatBucket(String.valueOf(bucket.key()), bucket.docCount(), bucket.aggregations()));
            }
            out.put(KEY_OTHER_COUNT, aggregate.dterms().sumOtherDocCount());
        } else if (aggregate.isFilters()) {
            Buckets<FiltersBucket> filterBuckets = aggregate.filters().buckets();
            if (filterBuckets.isKeyed()) {
                for (Map.Entry<String, FiltersBucket> entry : filterBuckets.keyed().entrySet()) {
                    buckets.put(formatBucket(entry.getKey(), entry.getValue().docCount(), entry.getValue().aggregations()));
                }
            }
        }
        out.put(KEY_BUCKETS, buckets);
        return out;
    }

    private JSONObject formatBucket(String key, long count, Map<String, Aggregate> subAggs) throws JSONException {
        JSONObject bucket = new JSONObject();
        bucket.put(KEY_KEY, key);
        bucket.put(KEY_COUNT, count);
        if ((subAggs != null) && !subAggs.isEmpty()) {
            bucket.put(KEY_AGGREGATIONS, formatAggregations(subAggs));
        }
        return bucket;
    }
}
