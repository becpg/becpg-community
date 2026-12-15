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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.opensearch.client.opensearch._types.aggregations.Aggregate;
import org.opensearch.client.opensearch._types.aggregations.StringTermsBucket;

import fr.becpg.repo.search.BeCPGSearchResponseSink;

/**
 * Keeps what the last OpenSearch response of a query builder carried besides the nodes: the facet buckets and the sort
 * values to start the next search_after page from.
 *
 * <p>Only string terms aggregations are read, which is what a facet on a keyword field returns.</p>
 */
public class IndexSearchResults implements BeCPGSearchResponseSink {

    private Map<String, List<FacetBucket>> facets = Map.of();

    private List<String> nextSearchAfter = List.of();

    /** {@inheritDoc} */
    @Override
    public void accept(Map<String, Aggregate> aggregations, List<String> lastSortValues) {
        Map<String, List<FacetBucket>> buckets = new LinkedHashMap<>();
        for (Map.Entry<String, Aggregate> aggregation : aggregations.entrySet()) {
            if (aggregation.getValue().isSterms()) {
                buckets.put(aggregation.getKey(), toBuckets(aggregation.getValue()));
            }
        }
        this.facets = Collections.unmodifiableMap(buckets);
        this.nextSearchAfter = Collections.unmodifiableList(new ArrayList<>(lastSortValues));
    }

    /**
     * Gives the facet buckets of the last response, by facet name.
     *
     * @return the buckets, empty before the first response
     */
    public Map<String, List<FacetBucket>> getFacets() {
        return facets;
    }

    /**
     * Gives the sort values of the last hit, to pass to the next search_after page.
     *
     * @return the values, empty when the last response had no hit
     */
    public List<String> getNextSearchAfter() {
        return nextSearchAfter;
    }

    private static List<FacetBucket> toBuckets(Aggregate aggregate) {
        List<FacetBucket> buckets = new ArrayList<>();
        for (StringTermsBucket bucket : aggregate.sterms().buckets().array()) {
            buckets.add(new FacetBucket(bucket.key(), bucket.docCount()));
        }
        return buckets;
    }
}
