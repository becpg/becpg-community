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
package fr.becpg.repo.search;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.alfresco.service.cmr.search.SearchParameters;
import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch._types.aggregations.Aggregation;
import org.opensearch.client.opensearch._types.query_dsl.Query;

/**
 * Search parameters carrying OpenSearch clauses that the AFTS language cannot express: filter and exclusion clauses
 * (nested data list lines, term sets on association or closure fields), named aggregations, a search_after
 * position and a k-NN search.
 *
 * <p>Only the Elasticsearch search subsystem reads the extras, through the beCPG overrides of its request and result
 * builders: they are merged into the bool query the subsystem builds, inside its permission, alive and tenant filters.
 * {@link SearchParameters#copy()} keeps the plain parameters only; Alfresco uses it for filter queries and for the
 * database engine, which never see the extras (a query with extras is always run on the index).</p>
 */
public class BeCPGSearchParameters extends SearchParameters {

    private final List<Query> filterClauses = new ArrayList<>();

    private final List<Query> mustNotClauses = new ArrayList<>();

    private final Map<String, Aggregation> aggregations = new LinkedHashMap<>();

    private List<FieldValue> searchAfter = List.of();

    private boolean searchAfterPaging;

    private BeCPGSearchResponseSink responseSink = BeCPGSearchResponseSink.NONE;

    private KnnClause knnClause;

    /**
     * Adds a clause every result must match, without scoring.
     *
     * @param clause the OpenSearch query
     */
    public void addFilterClause(Query clause) {
        filterClauses.add(clause);
    }

    /**
     * Adds a clause no result may match.
     *
     * @param clause the OpenSearch query
     */
    public void addMustNotClause(Query clause) {
        mustNotClauses.add(clause);
    }

    /**
     * Adds a named aggregation.
     *
     * @param name the aggregation name, prefixed when sent to OpenSearch
     * @param aggregation the aggregation
     */
    public void addAggregation(String name, Aggregation aggregation) {
        aggregations.put(name, aggregation);
    }

    /**
     * Gives the filter clauses.
     *
     * @return the clauses, unmodifiable
     */
    public List<Query> getFilterClauses() {
        return Collections.unmodifiableList(filterClauses);
    }

    /**
     * Gives the exclusion clauses.
     *
     * @return the clauses, unmodifiable
     */
    public List<Query> getMustNotClauses() {
        return Collections.unmodifiableList(mustNotClauses);
    }

    /**
     * Gives the aggregations by name.
     *
     * @return the aggregations, unmodifiable
     */
    public Map<String, Aggregation> getAggregations() {
        return Collections.unmodifiableMap(aggregations);
    }

    /**
     * Gives the sort values of the last hit of the previous page.
     *
     * @return the values, empty for the first page
     */
    public List<FieldValue> getSearchAfter() {
        return searchAfter;
    }

    /**
     * Pages with search_after: starts the page after the hit holding these sort values, the first page when they are
     * empty.
     *
     * @param searchAfter the sort values of the last hit of the previous page, empty for the first page
     */
    public void setSearchAfter(List<FieldValue> searchAfter) {
        this.searchAfter = List.copyOf(searchAfter);
        this.searchAfterPaging = true;
    }

    /**
     * Tells whether the search is paged with search_after, so that a tie-breaker sort is needed on every page.
     *
     * @return {@code true} when {@link #setSearchAfter(List)} was called
     */
    public boolean isSearchAfterPaging() {
        return searchAfterPaging;
    }

    /**
     * Gives the sink receiving the aggregations and the last sort values.
     *
     * @return the sink, never {@code null}
     */
    public BeCPGSearchResponseSink getResponseSink() {
        return responseSink;
    }

    /**
     * Sets the sink receiving the aggregations and the last sort values.
     *
     * @param responseSink the sink
     */
    public void setResponseSink(BeCPGSearchResponseSink responseSink) {
        this.responseSink = responseSink != null ? responseSink : BeCPGSearchResponseSink.NONE;
    }

    /**
     * Ranks the results by their distance to a vector instead of the AFTS score.
     *
     * @param knnClause the k-NN search
     */
    public void setKnnClause(KnnClause knnClause) {
        this.knnClause = knnClause;
    }

    /**
     * Gives the k-NN search.
     *
     * @return the k-NN search, empty for a plain search
     */
    public Optional<KnnClause> getKnnClause() {
        return Optional.ofNullable(knnClause);
    }

    /**
     * Tells whether the request built by the subsystem has to be changed.
     *
     * @return {@code true} when there is a clause, an aggregation, a search_after paging or a k-NN search
     */
    public boolean hasExtras() {
        return !filterClauses.isEmpty() || !mustNotClauses.isEmpty() || !aggregations.isEmpty() || searchAfterPaging
                || (knnClause != null);
    }
}
