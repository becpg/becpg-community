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

import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch._types.aggregations.Aggregation;
import org.opensearch.client.opensearch._types.aggregations.AggregationRange;
import org.opensearch.client.opensearch._types.aggregations.DateRangeExpression;
import org.opensearch.client.opensearch._types.aggregations.FieldDateMath;
import org.opensearch.client.opensearch._types.query_dsl.Query;

import fr.becpg.repo.search.BeCPGSearchParameters;
import fr.becpg.repo.search.KnnClause;

/**
 * The part of a beCPG query that only the OpenSearch index can answer: conditions every result matches, conditions no
 * result matches, facets, a search_after position and a k-NN search. It is filled by {@code BeCPGQueryBuilder} and copied into the
 * {@link BeCPGSearchParameters} of the search.
 *
 * <p>Not thread-safe: it belongs to one query builder.</p>
 */
public class IndexSearchRequest {

    private static final String EPOCH_MILLIS = "epoch_millis";

    private final List<IndexCondition> filters = new ArrayList<>();

    private final List<IndexCondition> exclusions = new ArrayList<>();

    private final List<IndexAggregation> facets = new ArrayList<>();

    private List<FieldValue> searchAfter = List.of();

    private boolean searchAfterPaging;

    private IndexKnn knn;

    /**
     * Requires every result to match the condition.
     *
     * @param condition the condition
     */
    public void addFilter(IndexCondition condition) {
        filters.add(condition);
    }

    /**
     * Excludes the documents matching the condition.
     *
     * @param condition the condition
     */
    public void addExclusion(IndexCondition condition) {
        exclusions.add(condition);
    }

    /**
     * Asks for a facet: the values of a keyword field or the ranges of a date or number field.
     *
     * @param facet the facet
     */
    public void addFacet(IndexAggregation facet) {
        facets.add(facet);
    }

    /**
     * Pages with search_after: starts the page after the hit holding these sort values, the first page when they are
     * empty.
     *
     * @param sortValues the sort values of the last hit of the previous page, empty for the first page
     */
    public void setSearchAfter(List<FieldValue> sortValues) {
        this.searchAfter = List.copyOf(sortValues);
        this.searchAfterPaging = true;
    }

    /**
     * Tells whether the results are paged with search_after.
     *
     * @return {@code true} once {@link #setSearchAfter(List)} was called
     */
    public boolean isSearchAfterPaging() {
        return searchAfterPaging;
    }

    /**
     * Ranks the results by their distance to a vector.
     *
     * @param knn the k-NN condition
     */
    public void setKnn(IndexKnn knn) {
        this.knn = knn;
    }

    /**
     * Drops the nearest neighbours of the k-NN condition, if any, whose similarity is below a threshold.
     *
     * @param similarity the cosine similarity below which a neighbour is dropped, 0 to keep the k nearest
     */
    public void setKnnMinSimilarity(float similarity) {
        if (knn != null) {
            knn = knn.withMinSimilarity(similarity);
        }
    }

    /**
     * Tells whether there is nothing for the index to add to the AFTS query.
     *
     * @return {@code true} when empty
     */
    public boolean isEmpty() {
        return filters.isEmpty() && exclusions.isEmpty() && facets.isEmpty() && !searchAfterPaging && (knn == null);
    }

    /**
     * Copies the request, for a cloned query builder.
     *
     * @return an independent copy
     */
    public IndexSearchRequest copy() {
        IndexSearchRequest copy = new IndexSearchRequest();
        copy.filters.addAll(filters);
        copy.exclusions.addAll(exclusions);
        copy.facets.addAll(facets);
        copy.searchAfter = searchAfter;
        copy.searchAfterPaging = searchAfterPaging;
        copy.knn = knn;
        return copy;
    }

    /**
     * Writes the conditions, facets and search_after position into the search parameters.
     *
     * @param searchParameters the parameters of the search
     */
    public void applyTo(BeCPGSearchParameters searchParameters) {
        for (IndexCondition filter : filters) {
            searchParameters.addFilterClause(IndexQueryFactory.toQuery(filter));
        }
        for (IndexCondition exclusion : exclusions) {
            searchParameters.addMustNotClause(IndexQueryFactory.toQuery(exclusion));
        }
        for (IndexAggregation facet : facets) {
            searchParameters.addAggregation(facet.name(), aggregationOf(facet));
        }
        if (searchAfterPaging) {
            searchParameters.setSearchAfter(searchAfter);
        }
        if (knn != null) {
            searchParameters.setKnnClause(knnClauseOf(knn));
        }
    }

    private static KnnClause knnClauseOf(IndexKnn knn) {
        List<Query> knnFilters = new ArrayList<>(knn.filters().size());
        for (IndexCondition condition : knn.filters()) {
            knnFilters.add(IndexQueryFactory.toQuery(condition));
        }
        return new KnnClause(knn.aspects().isEmpty() ? IndexContract.EMBEDDING_FIELD : IndexContract.EMBEDDING_ASPECT_VECTOR_FIELD,
                knn.vector(), knn.k(), knnFilters, knn.aspects(), knn.seedId(), knn.minSimilarity());
    }

    /**
     * Builds the aggregation of a facet.
     *
     * @param facet the facet
     * @return the aggregation
     */
    static Aggregation aggregationOf(IndexAggregation facet) {
        return switch (facet) {
        case IndexFacet termsFacet -> facetAggregation(termsFacet);
        case IndexRangeFacet rangeFacet -> rangeAggregation(rangeFacet);
        };
    }

    /**
     * Builds the aggregation of a range facet: a date_range aggregation whose bounds are epoch milliseconds on a date
     * field, a range aggregation on a number field. Each bucket carries the key of its range.
     *
     * @param facet the range facet
     * @return the aggregation
     */
    static Aggregation rangeAggregation(IndexRangeFacet facet) {
        if (facet.dates()) {
            List<DateRangeExpression> ranges = new ArrayList<>(facet.ranges().size());
            for (IndexRangeFacet.Range range : facet.ranges()) {
                ranges.add(dateRangeOf(range));
            }
            // The date fields of the index only read ISO dates unless the bounds declare their format
            return Aggregation.of(a -> a.dateRange(d -> d.field(facet.field()).format(EPOCH_MILLIS).ranges(ranges)));
        }
        List<AggregationRange> ranges = new ArrayList<>(facet.ranges().size());
        for (IndexRangeFacet.Range range : facet.ranges()) {
            ranges.add(numberRangeOf(range));
        }
        return Aggregation.of(a -> a.range(r -> r.field(facet.field()).ranges(ranges)));
    }

    private static DateRangeExpression dateRangeOf(IndexRangeFacet.Range range) {
        DateRangeExpression.Builder builder = new DateRangeExpression.Builder().key(range.key());
        if (range.hasFrom()) {
            builder.from(FieldDateMath.of(m -> m.value((double) range.from())));
        }
        if (range.hasTo()) {
            builder.to(FieldDateMath.of(m -> m.value((double) range.to())));
        }
        return builder.build();
    }

    private static AggregationRange numberRangeOf(IndexRangeFacet.Range range) {
        AggregationRange.Builder builder = new AggregationRange.Builder().key(range.key());
        if (range.hasFrom()) {
            builder.from(String.valueOf(range.from()));
        }
        if (range.hasTo()) {
            builder.to(String.valueOf(range.to()));
        }
        return builder.build();
    }

    /**
     * Builds the aggregation of a facet: a terms aggregation on a top level field, or a nested aggregation on the data
     * list holding a terms aggregation on the line field, whose buckets count their entities with a reverse nested
     * aggregation.
     *
     * @param facet the facet
     * @return the aggregation
     */
    static Aggregation facetAggregation(IndexFacet facet) {
        if (!facet.isNested()) {
            return Aggregation.of(a -> a.terms(t -> t.field(facet.field()).size(facet.size())));
        }
        String lineField = IndexContract.nestedField(facet.path(), facet.field());
        Aggregation entities = Aggregation.of(a -> a.reverseNested(r -> r));
        Aggregation values = Aggregation.of(a -> a.terms(t -> t.field(lineField).size(facet.size()))
                .aggregations(IndexContract.FACET_ENTITIES_AGGREGATION, entities));
        return Aggregation.of(a -> a.nested(n -> n.path(facet.path())).aggregations(IndexContract.FACET_VALUES_AGGREGATION, values));
    }
}
