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
package fr.becpg.repo.search.elasticsearch;

import java.util.List;
import java.util.Map;

import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch._types.SortOptions;
import org.opensearch.client.opensearch._types.SortOrder;
import org.opensearch.client.opensearch._types.aggregations.Aggregation;
import org.opensearch.client.opensearch._types.query_dsl.BoolQuery;
import org.opensearch.client.opensearch._types.query_dsl.ChildScoreMode;
import org.opensearch.client.opensearch._types.query_dsl.KnnQuery;
import org.opensearch.client.opensearch._types.query_dsl.Query;
import org.opensearch.client.opensearch._types.query_dsl.QueryBuilders;
import org.opensearch.client.opensearch.core.SearchRequest;
import org.opensearch.client.opensearch.core.search.TrackHits;

import fr.becpg.repo.search.BeCPGSearchParameters;
import fr.becpg.repo.search.KnnClause;
import fr.becpg.repo.search.index.IndexContract;

/**
 * Adds the extras of {@link BeCPGSearchParameters} to the search request built by the Elasticsearch subsystem.
 *
 * <ul>
 * <li>the query becomes {@code bool { must: [original], filter: [extra filters], must_not: [extra exclusions] }}; the
 * original query already holds the AFTS query, the filter queries, the alive and tenant filters and the permission
 * filter, so wrapping it keeps every security clause;</li>
 * <li>each aggregation is added under its name prefixed by {@value IndexContract#AGGREGATION_PREFIX}, which the
 * Alfresco aggregation handler does not know and leaves alone;</li>
 * <li>a search_after paging starts every page at offset 0, after the given sort values from the second page on, counts
 * the total hits exactly ({@code track_total_hits: true}) and appends the node database id as a tie-breaker sort, on
 * the first page too, when the request does not sort on it already; a request ranked by relevance only is sorted on
 * {@code _score} first, so that the tie-breaker does not replace the relevance order;</li>
 * <li>a k-NN search turns the query into {@code knn { <field>: { vector, k, filter: <the query above> } }}: the AFTS
 * query, the permission, alive and tenant filters and the extra clauses filter the candidates inside the graph search
 * (efficient filtering), and the results are ranked by similarity only.</li>
 * </ul>
 */
public final class SearchRequestExtender {

    /** Aspect candidates read per entity asked: the nested k-NN is filtered by the secured query afterwards. */
    static final int ASPECT_OVERSAMPLING = 5;

    /** Most aspect candidates of a nested k-NN. */
    static final int MAX_ASPECT_CANDIDATES = 1000;


    private SearchRequestExtender() {
    }

    /**
     * Adds the extras to a request.
     *
     * @param request the request built by the subsystem
     * @param searchParameters the parameters holding the extras
     * @return the extended request, or the request itself when there is no extra
     */
    public static SearchRequest extend(SearchRequest request, BeCPGSearchParameters searchParameters) {
        if (!searchParameters.hasExtras()) {
            return request;
        }
        SearchRequest.Builder builder = request.toBuilder();
        Query securedQuery = extendedQuery(request.query(), searchParameters);
        builder.query(searchParameters.getKnnClause().map(knn -> knnQuery(knn, securedQuery)).orElse(securedQuery));
        searchParameters.getKnnClause().filter(knn -> knn.minSimilarity() > 0f).ifPresent(knn -> builder.minScore(minScoreOf(knn)));
        addAggregations(builder, searchParameters.getAggregations());
        if (searchParameters.isSearchAfterPaging()) {
            addSearchAfter(builder, request, searchParameters.getSearchAfter());
        }
        return builder.build();
    }

    private static Query extendedQuery(Query original, BeCPGSearchParameters searchParameters) {
        if (searchParameters.getFilterClauses().isEmpty() && searchParameters.getMustNotClauses().isEmpty()) {
            return original;
        }
        BoolQuery.Builder bool = QueryBuilders.bool();
        if (original != null) {
            bool.must(original);
        }
        searchParameters.getFilterClauses().forEach(bool::filter);
        searchParameters.getMustNotClauses().forEach(bool::mustNot);
        return bool.build().toQuery();
    }

    /**
     * The score of a k-NN hit on the inner product space of the vector fields is {@code 1 + similarity} for a positive
     * similarity (OpenSearch k-NN scoring), so a similarity threshold is a {@code min_score} one above.
     */
    static double minScoreOf(KnnClause knn) {
        return 1d + knn.minSimilarity();
    }

    private static Query knnQuery(KnnClause knn, Query securedQuery) {
        if (!knn.aspects().isEmpty()) {
            return aspectKnnQuery(knn, securedQuery);
        }
        Query filter = securedQuery;
        if (!knn.filters().isEmpty()) {
            BoolQuery.Builder bool = QueryBuilders.bool();
            if (securedQuery != null) {
                bool.filter(securedQuery);
            }
            knn.filters().forEach(bool::filter);
            filter = bool.build().toQuery();
        }
        KnnQuery.Builder knnQuery = new KnnQuery.Builder().field(knn.field()).vector(knn.vector()).k(knn.k());
        if (filter != null) {
            knnQuery.filter(filter);
        }
        return knnQuery.build().toQuery();
    }

    /**
     * k-NN on the vectors of some aspects ({@code emb_aspects}, nested): an entity scores its best aspect. OpenSearch 2.19
     * cannot use the fields of the entity in the filter of a nested k-NN, so the secured query filters the entities once
     * the nearest aspects are found, among {@link #ASPECT_OVERSAMPLING} times more candidates than asked.
     */
    private static Query aspectKnnQuery(KnnClause knn, Query securedQuery) {
        Query aspectFilter = QueryBuilders.terms().field(IndexContract.EMBEDDING_ASPECT_NAME_FIELD)
                .terms(values -> values.value(knn.aspects().stream().map(FieldValue::of).toList())).build().toQuery();
        int candidates = Math.min(MAX_ASPECT_CANDIDATES, knn.k() * ASPECT_OVERSAMPLING);
        Query nearest = new KnnQuery.Builder().field(knn.field()).vector(knn.vector()).k(candidates).filter(aspectFilter).build().toQuery();
        Query nested = QueryBuilders.nested().path(IndexContract.EMBEDDING_ASPECTS_FIELD).scoreMode(ChildScoreMode.Max).query(nearest)
                .build().toQuery();
        BoolQuery.Builder bool = QueryBuilders.bool().must(nested);
        if (securedQuery != null) {
            bool.filter(securedQuery);
        }
        knn.filters().forEach(bool::filter);
        return bool.build().toQuery();
    }

    private static void addAggregations(SearchRequest.Builder builder, Map<String, Aggregation> aggregations) {
        if (!aggregations.isEmpty()) {
            builder.trackTotalHits(TrackHits.of(t -> t.enabled(true)));
        }
        for (Map.Entry<String, Aggregation> aggregation : aggregations.entrySet()) {
            builder.aggregations(IndexContract.AGGREGATION_PREFIX + aggregation.getKey(), aggregation.getValue());
        }
    }

    private static void addSearchAfter(SearchRequest.Builder builder, SearchRequest request, List<FieldValue> searchAfter) {
        builder.from(0);
        builder.trackTotalHits(TrackHits.of(t -> t.enabled(true)));
        if (!searchAfter.isEmpty()) {
            builder.searchAfterVals(searchAfter);
        }
        if (request.sort().isEmpty()) {
            builder.sort(SortOptions.of(s -> s.score(score -> score.order(SortOrder.Desc))));
        }
        if (!sortsOnTieBreaker(request)) {
            builder.sort(SortOptions.of(s -> s.field(f -> f.field(IndexContract.NODE_DBID_FIELD).order(SortOrder.Asc))));
        }
    }

    private static boolean sortsOnTieBreaker(SearchRequest request) {
        for (SortOptions sort : request.sort()) {
            if (sort.isField() && IndexContract.NODE_DBID_FIELD.equals(sort.field().field())) {
                return true;
            }
        }
        return false;
    }
}
