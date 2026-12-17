package fr.becpg.repo.search.index;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch._types.aggregations.Aggregate;
import org.opensearch.client.opensearch._types.aggregations.LongTermsBucket;
import org.opensearch.client.opensearch._types.aggregations.RangeBucket;
import org.opensearch.client.opensearch._types.aggregations.StringTermsBucket;

/**
 * Unit tests of the reading of a response by {@link IndexSearchResults}.
 */
public class IndexSearchResultsTest {

    private static final String FACET = "suppliers";
    private static final String SUPPLIER = "workspace://SpacesStore/s1";
    private static final FieldValue SORT_VALUE = FieldValue.of(42L);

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

    @Test
    public void aLineFacetCountsTheEntitiesNotTheLines() {
        IndexSearchResults results = new IndexSearchResults();
        StringTermsBucket bucket = StringTermsBucket.of(b -> b.key(SUPPLIER).docCount(7L).aggregations(IndexContract.FACET_ENTITIES_AGGREGATION,
                Aggregate.of(a -> a.reverseNested(r -> r.docCount(2L)))));
        Aggregate values = Aggregate.of(a -> a.sterms(t -> t.buckets(bk -> bk.array(List.of(bucket))).sumOtherDocCount(0L)));
        Aggregate nested = Aggregate.of(a -> a.nested(n -> n.docCount(7L).aggregations(IndexContract.FACET_VALUES_AGGREGATION, values)));

        results.accept(Map.of(FACET, nested), List.of());

        assertEquals(List.of(new FacetBucket(SUPPLIER, 2L)), results.getFacets().get(FACET));
    }

    @Test
    public void aBooleanFacetKeepsTheValueAsText() {
        IndexSearchResults results = new IndexSearchResults();
        LongTermsBucket bucket = LongTermsBucket.of(b -> b.key("1").keyAsString("true").docCount(3L));

        results.accept(Map.of(FACET, Aggregate.of(a -> a.lterms(t -> t.buckets(bk -> bk.array(List.of(bucket))).sumOtherDocCount(0L)))), List.of());

        assertEquals(List.of(new FacetBucket("true", 3L)), results.getFacets().get(FACET));
    }

    @Test
    public void rangeBucketsAreReadUnderTheKeyOfTheirRange() {
        IndexSearchResults results = new IndexSearchResults();
        RangeBucket bucket = RangeBucket.of(b -> b.key("0|10240").docCount(4L));

        results.accept(Map.of(FACET, Aggregate.of(a -> a.range(r -> r.buckets(bk -> bk.array(List.of(bucket)))))), List.of());

        assertEquals(List.of(new FacetBucket("0|10240", 4L)), results.getFacets().get(FACET));
    }

    @Test
    public void dateRangeBucketsAreReadUnderTheKeyOfTheirRange() {
        IndexSearchResults results = new IndexSearchResults();
        RangeBucket bucket = RangeBucket.of(b -> b.key("NOW|").docCount(2L));

        results.accept(Map.of(FACET, Aggregate.of(a -> a.dateRange(r -> r.buckets(bk -> bk.array(List.of(bucket)))))), List.of());

        assertEquals(List.of(new FacetBucket("NOW|", 2L)), results.getFacets().get(FACET));
    }
}
