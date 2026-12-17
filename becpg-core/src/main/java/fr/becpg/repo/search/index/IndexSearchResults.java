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
import java.util.Optional;

import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch._types.aggregations.Aggregate;
import org.opensearch.client.opensearch._types.aggregations.DoubleTermsBucket;
import org.opensearch.client.opensearch._types.aggregations.LongTermsBucket;
import org.opensearch.client.opensearch._types.aggregations.MultiBucketBase;
import org.opensearch.client.opensearch._types.aggregations.RangeBucket;
import org.opensearch.client.opensearch._types.aggregations.StringTermsBucket;

import fr.becpg.repo.search.BeCPGSearchResponseSink;

/**
 * Keeps what the last OpenSearch response of a query builder carried besides the nodes: the facet buckets and the sort
 * values to start the next search_after page from.
 *
 * <p>The terms aggregations are read, on keyword, numeric or boolean fields, and the nested facets of data list lines,
 * whose bucket count is the number of entities given by their reverse nested sub-aggregation. Any other aggregation is
 * ignored.</p>
 */
public class IndexSearchResults implements BeCPGSearchResponseSink {

    private Map<String, List<FacetBucket>> facets = Map.of();

    private List<FieldValue> nextSearchAfter = List.of();

    /** {@inheritDoc} */
    @Override
    public void accept(Map<String, Aggregate> aggregations, List<FieldValue> lastSortValues) {
        Map<String, List<FacetBucket>> buckets = new LinkedHashMap<>();
        for (Map.Entry<String, Aggregate> aggregation : aggregations.entrySet()) {
            readFacetBuckets(aggregation.getValue()).ifPresent(facetBuckets -> buckets.put(aggregation.getKey(), facetBuckets));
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
    public List<FieldValue> getNextSearchAfter() {
        return nextSearchAfter;
    }

    /**
     * Reads the buckets of a facet aggregation.
     *
     * @param aggregate the aggregation of the response
     * @return the buckets, empty when the aggregation is not a facet
     */
    static Optional<List<FacetBucket>> readFacetBuckets(Aggregate aggregate) {
        if (aggregate.isRange()) {
            return Optional.of(readRangeBuckets(aggregate.range().buckets().array()));
        }
        if (aggregate.isDateRange()) {
            return Optional.of(readRangeBuckets(aggregate.dateRange().buckets().array()));
        }
        if (aggregate.isNested()) {
            Aggregate values = aggregate.nested().aggregations().get(IndexContract.FACET_VALUES_AGGREGATION);
            return values != null ? readTermsBuckets(values, true) : Optional.empty();
        }
        return readTermsBuckets(aggregate, false);
    }

    private static Optional<List<FacetBucket>> readTermsBuckets(Aggregate aggregate, boolean countsEntities) {
        List<FacetBucket> buckets = new ArrayList<>();
        if (aggregate.isSterms()) {
            for (StringTermsBucket bucket : aggregate.sterms().buckets().array()) {
                buckets.add(new FacetBucket(bucket.key(), countOf(bucket, countsEntities)));
            }
        } else if (aggregate.isLterms()) {
            for (LongTermsBucket bucket : aggregate.lterms().buckets().array()) {
                buckets.add(new FacetBucket(keyOf(bucket.keyAsString(), bucket.key()), countOf(bucket, countsEntities)));
            }
        } else if (aggregate.isDterms()) {
            for (DoubleTermsBucket bucket : aggregate.dterms().buckets().array()) {
                buckets.add(new FacetBucket(keyOf(bucket.keyAsString(), String.valueOf(bucket.key())), countOf(bucket, countsEntities)));
            }
        } else {
            return Optional.empty();
        }
        return Optional.of(buckets);
    }

    /**
     * Reads the buckets of a range aggregation, each under the key of its range.
     */
    private static List<FacetBucket> readRangeBuckets(List<RangeBucket> rangeBuckets) {
        List<FacetBucket> buckets = new ArrayList<>(rangeBuckets.size());
        for (RangeBucket bucket : rangeBuckets) {
            buckets.add(new FacetBucket(bucket.key(), bucket.docCount()));
        }
        return buckets;
    }

    private static String keyOf(String keyAsString, String key) {
        return keyAsString != null ? keyAsString : key;
    }

    /**
     * Gives the count of a bucket: its documents, or for a data list line facet the entities holding such a line.
     */
    private static long countOf(MultiBucketBase bucket, boolean countsEntities) {
        Aggregate entities = countsEntities ? bucket.aggregations().get(IndexContract.FACET_ENTITIES_AGGREGATION) : null;
        if ((entities != null) && entities.isReverseNested()) {
            return entities.reverseNested().docCount();
        }
        return bucket.docCount();
    }
}
