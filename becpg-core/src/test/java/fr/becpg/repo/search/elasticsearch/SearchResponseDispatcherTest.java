package fr.becpg.repo.search.elasticsearch;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch._types.aggregations.Aggregate;
import org.opensearch.client.opensearch.core.SearchResponse;
import org.opensearch.client.opensearch.core.search.Hit;
import org.opensearch.client.opensearch.core.search.HitsMetadata;

import fr.becpg.repo.search.BeCPGSearchParameters;

/**
 * Unit tests of the hand-over of a response to the beCPG sink.
 */
public class SearchResponseDispatcherTest {

    private static final String FACET = "suppliers";
    private static final String ALFRESCO_FACET = "@cm:creator";
    private static final FieldValue SORT_VALUE = FieldValue.of(1797328831134L);

    @Test
    public void onlyThePrefixedAggregationsAreKeptWithoutTheirPrefix() {
        Aggregate aggregate = Aggregate.of(a -> a.valueCount(v -> v.value(1d)));

        Map<String, Aggregate> kept = SearchResponseDispatcher.beCPGAggregations(Map.of("becpg_" + FACET, aggregate, ALFRESCO_FACET, aggregate));

        assertEquals(Map.of(FACET, aggregate), kept);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void theSinkReceivesTheTypedSortValuesOfTheLastHit() {
        SearchResponse<Object> response = mock(SearchResponse.class);
        HitsMetadata<Object> hits = mock(HitsMetadata.class);
        Hit<Object> lastHit = mock(Hit.class);
        when(response.aggregations()).thenReturn(Map.of());
        when(response.hits()).thenReturn(hits);
        when(hits.hits()).thenReturn(List.of(mock(Hit.class), lastHit));
        when(lastHit.sortVals()).thenReturn(List.of(SORT_VALUE));
        List<FieldValue> received = new ArrayList<>();
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();
        searchParameters.setResponseSink((aggregations, lastSortValues) -> received.addAll(lastSortValues));

        SearchResponseDispatcher.dispatch(searchParameters, response);

        assertEquals(List.of(SORT_VALUE), received);
    }
}
