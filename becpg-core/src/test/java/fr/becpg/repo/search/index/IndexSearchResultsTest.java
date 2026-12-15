package fr.becpg.repo.search.index;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.opensearch.client.opensearch._types.aggregations.Aggregate;
import org.opensearch.client.opensearch._types.aggregations.StringTermsBucket;

/**
 * Unit tests of the reading of a response by {@link IndexSearchResults}.
 */
public class IndexSearchResultsTest {

    private static final String FACET = "suppliers";
    private static final String SUPPLIER = "workspace://SpacesStore/s1";
    private static final String SORT_VALUE = "42";

    @Test
    public void stringTermsBucketsBecomeFacetBuckets() {
        IndexSearchResults results = new IndexSearchResults();

        results.accept(Map.of(FACET, stringTerms(SUPPLIER, 3L)), List.of(SORT_VALUE));

        assertEquals(List.of(new FacetBucket(SUPPLIER, 3L)), results.getFacets().get(FACET));
        assertEquals(List.of(SORT_VALUE), results.getNextSearchAfter());
    }

    @Test
    public void otherAggregationsAreIgnored() {
        IndexSearchResults results = new IndexSearchResults();

        results.accept(Map.of(FACET, Aggregate.of(a -> a.valueCount(v -> v.value(1d)))), List.of());

        assertTrue(results.getFacets().isEmpty());
        assertTrue(results.getNextSearchAfter().isEmpty());
    }

    private static Aggregate stringTerms(String key, long count) {
        StringTermsBucket bucket = StringTermsBucket.of(b -> b.key(key).docCount(count));
        return Aggregate.of(a -> a.sterms(t -> t.buckets(bk -> bk.array(List.of(bucket))).sumOtherDocCount(0L)));
    }
}
