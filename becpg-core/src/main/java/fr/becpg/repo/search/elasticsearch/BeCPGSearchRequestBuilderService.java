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

import org.alfresco.repo.search.impl.elasticsearch.query.SearchRequestBuilderService;
import org.alfresco.repo.search.impl.elasticsearch.query.SearchRequestWrapper;
import org.alfresco.repo.search.impl.elasticsearch.query.aggregation.ElasticsearchAggregationBuilder;
import org.alfresco.repo.search.impl.elasticsearch.query.highlight.ElasticsearchHighlightBuilder;
import org.alfresco.repo.search.impl.elasticsearch.query.language.LanguageQueryBuilder;
import org.alfresco.repo.search.impl.elasticsearch.query.sort.ElasticsearchSortBuilder;
import org.alfresco.repo.search.impl.elasticsearch.store.SearchStoreResolver;
import org.alfresco.service.cmr.search.SearchParameters;
import org.opensearch.client.opensearch._types.Time;
import org.opensearch.client.opensearch._types.query_dsl.Query;

import fr.becpg.repo.search.BeCPGSearchParameters;

/**
 * Search request builder of the Elasticsearch subsystem that adds the extras of {@link BeCPGSearchParameters} (nested
 * and term clauses, aggregations, search_after) to the request built upstream, through {@link SearchRequestExtender}.
 * Plain {@link SearchParameters} give the upstream request unchanged.
 */
public class BeCPGSearchRequestBuilderService extends SearchRequestBuilderService {

    /**
     * Creates the service with the collaborators of the upstream one.
     *
     * @param languageQueryBuilder the AFTS query builder
     * @param searchStoreResolver resolves the index of a store
     * @param elasticsearchSortBuilder builds the sorts
     * @param elasticsearchAggregationBuilder builds the Alfresco facets
     * @param elasticsearchHighlightBuilder builds the highlights
     */
    public BeCPGSearchRequestBuilderService(LanguageQueryBuilder languageQueryBuilder, SearchStoreResolver searchStoreResolver,
            ElasticsearchSortBuilder elasticsearchSortBuilder, ElasticsearchAggregationBuilder elasticsearchAggregationBuilder,
            ElasticsearchHighlightBuilder elasticsearchHighlightBuilder) {
        super(languageQueryBuilder, searchStoreResolver, elasticsearchSortBuilder, elasticsearchAggregationBuilder, elasticsearchHighlightBuilder);
    }

    /** {@inheritDoc} */
    @Override
    public SearchRequestWrapper buildSearchRequest(SearchParameters searchParameters, Query queryWithPermissions, int from, int size, String indexName) {
        return extended(super.buildSearchRequest(searchParameters, queryWithPermissions, from, size, indexName), searchParameters);
    }

    /** {@inheritDoc} */
    @Override
    public SearchRequestWrapper buildSearchRequest(SearchParameters searchParameters, Query queryWithPermissions, int size, Time scrollTime,
            String indexName) {
        return extended(super.buildSearchRequest(searchParameters, queryWithPermissions, size, scrollTime, indexName), searchParameters);
    }

    /**
     * Adds the beCPG extras to an upstream request, keeping its bucket translators.
     *
     * @param wrapper the upstream request and translators
     * @param searchParameters the search parameters
     * @return the extended wrapper, or the given one when there is nothing to add
     */
    static SearchRequestWrapper extended(SearchRequestWrapper wrapper, SearchParameters searchParameters) {
        if (!(searchParameters instanceof BeCPGSearchParameters beCPGSearchParameters) || !beCPGSearchParameters.hasExtras()) {
            return wrapper;
        }
        return SearchRequestWrapper.builder().searchRequest(SearchRequestExtender.extend(wrapper.searchRequest(), beCPGSearchParameters))
                .bucketsTranslator(wrapper.bucketsTranslator()).complementaryBucketsTranslator(wrapper.complementaryBucketsTranslator()).build();
    }
}
