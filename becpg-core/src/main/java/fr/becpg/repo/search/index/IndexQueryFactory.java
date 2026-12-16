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
package fr.becpg.repo.search.index;

import java.util.ArrayList;
import java.util.List;

import org.opensearch.client.json.JsonData;
import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch._types.query_dsl.BoolQuery;
import org.opensearch.client.opensearch._types.query_dsl.ChildScoreMode;
import org.opensearch.client.opensearch._types.query_dsl.Query;
import org.opensearch.client.opensearch._types.query_dsl.QueryBuilders;
import org.opensearch.client.opensearch._types.query_dsl.RangeQuery;
import org.opensearch.client.opensearch._types.query_dsl.TermsQueryField;

/**
 * Turns {@link IndexCondition}s into OpenSearch queries.
 *
 * <p>Every condition is a filter: it does not change the score of the documents it keeps. A nested condition becomes a
 * {@code nested} query whose conditions are all evaluated on the same line, with a {@code none} score mode.</p>
 */
public final class IndexQueryFactory {

    private static final String AT_LEAST_ONE = "1";

    private IndexQueryFactory() {
    }

    /**
     * Converts a condition on a top level document.
     *
     * @param condition the condition
     * @return the OpenSearch query
     */
    public static Query toQuery(IndexCondition condition) {
        return toQuery(condition, null);
    }

    /**
     * Converts a condition evaluated inside a nested path, or at the top level when the path is {@code null}.
     *
     * @param condition the condition
     * @param path the enclosing nested path, or {@code null}
     * @return the OpenSearch query
     */
    private static Query toQuery(IndexCondition condition, String path) {
        return switch (condition) {
        case IndexCondition.Terms terms -> termsQuery(qualified(path, terms.field()), terms.values());
        case IndexCondition.Range range -> rangeQuery(qualified(path, range.field()), range);
        case IndexCondition.Nested nested -> nestedQuery(nested);
        case IndexCondition.Missing missing -> missingQuery(qualified(path, missing.field()));
        case IndexCondition.AnyOf anyOf -> anyOfQuery(anyOf.conditions(), path);
        case IndexCondition.AllOf allOf -> allOfQuery(allOf.conditions(), path);
        };
    }

    /**
     * Builds a query requiring every condition, as non scoring filters.
     *
     * @param conditions the conditions
     * @param path the enclosing nested path, or {@code null}
     * @return a bool query with one filter per condition
     */
    private static Query allOfQuery(List<IndexCondition> conditions, String path) {
        BoolQuery.Builder bool = QueryBuilders.bool();
        for (IndexCondition condition : conditions) {
            bool.filter(toQuery(condition, path));
        }
        return bool.build().toQuery();
    }

    private static Query anyOfQuery(List<IndexCondition> conditions, String path) {
        BoolQuery.Builder bool = QueryBuilders.bool();
        for (IndexCondition condition : conditions) {
            bool.should(toQuery(condition, path));
        }
        return bool.minimumShouldMatch(AT_LEAST_ONE).build().toQuery();
    }

    private static Query missingQuery(String field) {
        return QueryBuilders.bool().mustNot(QueryBuilders.exists().field(field).build().toQuery()).build().toQuery();
    }

    private static Query nestedQuery(IndexCondition.Nested nested) {
        return QueryBuilders.nested()
                .path(nested.path())
                .query(allOfQuery(nested.conditions(), nested.path()))
                .scoreMode(ChildScoreMode.None)
                .build()
                .toQuery();
    }

    private static Query termsQuery(String field, List<String> values) {
        if (values.size() == 1) {
            return QueryBuilders.term().field(field).value(FieldValue.of(values.get(0))).build().toQuery();
        }
        List<FieldValue> fieldValues = new ArrayList<>(values.size());
        for (String value : values) {
            fieldValues.add(FieldValue.of(value));
        }
        return QueryBuilders.terms().field(field).terms(TermsQueryField.of(t -> t.value(fieldValues))).build().toQuery();
    }

    private static Query rangeQuery(String field, IndexCondition.Range range) {
        RangeQuery.Builder builder = QueryBuilders.range().field(field);
        if (isBound(range.from())) {
            builder.gte(JsonData.of(range.from()));
        }
        if (isBound(range.to())) {
            builder.lte(JsonData.of(range.to()));
        }
        return builder.build().toQuery();
    }

    private static boolean isBound(String value) {
        return value != null && !value.isBlank();
    }

    private static String qualified(String path, String field) {
        return path != null ? IndexContract.nestedField(path, field) : field;
    }
}
