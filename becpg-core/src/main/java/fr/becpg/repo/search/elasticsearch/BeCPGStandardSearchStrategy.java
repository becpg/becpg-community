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

import java.io.IOException;
import java.util.Optional;

import org.alfresco.repo.search.impl.elasticsearch.client.ElasticsearchHttpClientFactory;
import org.alfresco.repo.search.impl.elasticsearch.query.SearchRequestBuilderService;
import org.alfresco.repo.search.impl.elasticsearch.query.SearchRequestWrapper;
import org.alfresco.repo.search.impl.elasticsearch.query.StandardSearchStrategy;
import org.alfresco.repo.search.impl.elasticsearch.resultset.ElasticsearchResultSetBuilder;
import org.alfresco.service.cmr.search.ResultSet;
import org.alfresco.service.cmr.search.SearchParameters;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.opensearch.client.opensearch._types.query_dsl.Query;
import org.opensearch.client.opensearch._types.query_dsl.QueryBuilders;
import org.opensearch.client.opensearch.core.SearchResponse;

import fr.becpg.repo.search.BeCPGSearchParameters;
import fr.becpg.repo.search.KnnClause;

/**
 * Standard (from/size) search strategy of the Elasticsearch subsystem that also hands the beCPG aggregations and the
 * last sort values of the response to the sink of {@link BeCPGSearchParameters}.
 *
 * <p>The upstream result set builder cannot be subclassed outside its package (its handlers are package-private), so
 * the response is read here: for a search with beCPG extras the upstream {@code executeSearch} is replayed with the same
 * public collaborators, any other search is delegated unchanged.</p>
 */
public class BeCPGStandardSearchStrategy extends StandardSearchStrategy {

    private static final Log logger = LogFactory.getLog(BeCPGStandardSearchStrategy.class);

    private final SearchRequestBuilderService requestBuilderService;

    private final ElasticsearchHttpClientFactory httpClientFactory;

    private final ElasticsearchResultSetBuilder resultSetBuilder;

    private final int maxResultWindow;

    /**
     * Creates the strategy with the collaborators of the upstream one.
     *
     * @param requestBuilderService builds the search request
     * @param httpClientFactory gives the OpenSearch client
     * @param resultSetBuilder builds the result set
     * @param maxResultWindow the {@code index.max_result_window} of the index
     */
    public BeCPGStandardSearchStrategy(SearchRequestBuilderService requestBuilderService, ElasticsearchHttpClientFactory httpClientFactory,
            ElasticsearchResultSetBuilder resultSetBuilder, int maxResultWindow) {
        super(requestBuilderService, httpClientFactory, resultSetBuilder, maxResultWindow);
        this.requestBuilderService = requestBuilderService;
        this.httpClientFactory = httpClientFactory;
        this.resultSetBuilder = resultSetBuilder;
        this.maxResultWindow = maxResultWindow;
    }

    /** {@inheritDoc} */
    @Override
    public ResultSet executeSearch(SearchParameters searchParameters, Query queryWithPermissions) throws IOException {
        if (searchParameters instanceof BeCPGSearchParameters beCPGSearchParameters && beCPGSearchParameters.hasExtras()) {
            return executeWithExtras(beCPGSearchParameters, queryWithPermissions);
        }
        return super.executeSearch(searchParameters, queryWithPermissions);
    }

    private ResultSet executeWithExtras(BeCPGSearchParameters searchParameters, Query queryWithPermissions) throws IOException {
        int limit = searchParameters.getLimit() < 0 ? maxResultWindow : searchParameters.getLimit();
        String indexName = requestBuilderService.getElasticIndex(searchParameters.getStores());
        Optional<KnnClause> knn = searchParameters.getKnnClause();
        if (knn.isPresent() && knn.get().isSeeded()) {
            resolveSeedVector(searchParameters, knn.get(), indexName);
        }
        SearchRequestWrapper wrapper = requestBuilderService.buildSearchRequest(searchParameters, queryWithPermissions, searchParameters.getSkipCount(),
                limit, indexName);
        if (logger.isDebugEnabled()) {
            logger.debug("Execute beCPG query request: " + wrapper.searchRequest().toJsonString());
        }
        SearchResponse<Object> searchResponse = httpClientFactory.getElasticsearchClient().search(wrapper.searchRequest(), Object.class);
        validateResponse(searchResponse);
        SearchResponseDispatcher.dispatch(searchParameters, searchResponse);
        return resultSetBuilder.build(searchParameters, searchResponse, wrapper.bucketsTranslator(), wrapper.complementaryBucketsTranslator());
    }

    /**
     * Gives a seeded k-NN search the vector stored for its seed entity; without one, the search finds nothing rather than
     * ranking on an empty vector.
     */
    private void resolveSeedVector(BeCPGSearchParameters searchParameters, KnnClause knn, String indexName) throws IOException {
        Optional<float[]> vector = SeedVectorReader.read(httpClientFactory.getElasticsearchClient(), indexName, knn.seedId(), knn.aspects());
        if (vector.isPresent()) {
            searchParameters.setKnnClause(knn.withVector(vector.get()));
            return;
        }
        if (logger.isDebugEnabled()) {
            logger.debug("No stored vector for the seed entity " + knn.seedId() + ", aspects " + knn.aspects());
        }
        searchParameters.setKnnClause(null);
        searchParameters.addFilterClause(QueryBuilders.matchNone().build().toQuery());
    }
}
