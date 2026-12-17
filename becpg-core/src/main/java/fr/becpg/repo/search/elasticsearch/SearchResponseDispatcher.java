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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch._types.aggregations.Aggregate;
import org.opensearch.client.opensearch.core.SearchResponse;
import org.opensearch.client.opensearch.core.search.Hit;

import fr.becpg.repo.search.BeCPGSearchParameters;
import fr.becpg.repo.search.BeCPGSearchResponseSink;
import fr.becpg.repo.search.index.IndexContract;

/**
 * Hands the beCPG part of an OpenSearch response, the aggregations added by beCPG and the sort values of the last hit,
 * to the {@link BeCPGSearchResponseSink} of the search parameters.
 */
public final class SearchResponseDispatcher {

    private SearchResponseDispatcher() {
    }

    /**
     * Hands the beCPG part of a response to the sink of the search parameters.
     *
     * @param searchParameters the parameters of the search
     * @param searchResponse the OpenSearch response
     */
    public static void dispatch(BeCPGSearchParameters searchParameters, SearchResponse<Object> searchResponse) {
        searchParameters.getResponseSink().accept(beCPGAggregations(searchResponse.aggregations()), lastSortValues(searchResponse));
    }

    /**
     * Keeps the aggregations added by beCPG, under their name without prefix.
     *
     * @param aggregations every aggregation of the response
     * @return the beCPG aggregations
     */
    static Map<String, Aggregate> beCPGAggregations(Map<String, Aggregate> aggregations) {
        Map<String, Aggregate> ret = new LinkedHashMap<>();
        for (Map.Entry<String, Aggregate> aggregation : aggregations.entrySet()) {
            if (aggregation.getKey().startsWith(IndexContract.AGGREGATION_PREFIX)) {
                ret.put(aggregation.getKey().substring(IndexContract.AGGREGATION_PREFIX.length()), aggregation.getValue());
            }
        }
        return ret;
    }

    private static List<FieldValue> lastSortValues(SearchResponse<Object> searchResponse) {
        List<Hit<Object>> hits = searchResponse.hits().hits();
        return hits.isEmpty() ? List.of() : hits.get(hits.size() - 1).sortVals();
    }
}
