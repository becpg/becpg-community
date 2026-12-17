package fr.becpg.repo.search.index;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;
import org.opensearch.client.opensearch._types.aggregations.Aggregation;
import org.opensearch.client.opensearch._types.aggregations.TermsAggregation;
import org.opensearch.client.opensearch.core.SearchRequest;

import fr.becpg.repo.search.BeCPGSearchParameters;

/**
 * Unit tests of the copy of an {@link IndexSearchRequest} into the search parameters.
 */
public class IndexSearchRequestTest {

    private static final String WUSED = IndexClosure.WUSED_COMPO.field();
    private static final String NODE_A = "workspace://SpacesStore/a";
    private static final String SUPPLIERS_FACET = "suppliers";

    @Test
    public void aNewRequestIsEmpty() {
        assertTrue(new IndexSearchRequest().isEmpty());
    }

    @Test
    public void filtersAndExclusionsBecomeClauses() {
        IndexSearchRequest request = new IndexSearchRequest();
        request.addFilter(IndexCondition.terms(WUSED, List.of(NODE_A)));
        request.addExclusion(IndexCondition.terms(WUSED, List.of(NODE_A)));
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();

        request.applyTo(searchParameters);

        assertEquals(1, searchParameters.getFilterClauses().size());
        assertEquals(1, searchParameters.getMustNotClauses().size());
        assertFalse(searchParameters.isSearchAfterPaging());
    }

    @Test
    public void aFacetBecomesATermsAggregation() {
        IndexSearchRequest request = new IndexSearchRequest();
        request.addFacet(new IndexFacet(SUPPLIERS_FACET, "bcpg%3Asuppliers", 10));
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();

        request.applyTo(searchParameters);

        TermsAggregation terms = searchParameters.getAggregations().get(SUPPLIERS_FACET).terms();
        assertEquals("bcpg%3Asuppliers", terms.field());
        assertEquals(Integer.valueOf(10), terms.size());
    }

    @Test
    public void aFirstSearchAfterPageIsStillAPagedSearch() {
        IndexSearchRequest request = new IndexSearchRequest();
        request.setSearchAfter(List.of());
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();

        request.applyTo(searchParameters);

        assertFalse(request.isEmpty());
        assertTrue(searchParameters.isSearchAfterPaging());
        assertTrue(searchParameters.hasExtras());
    }

    @Test
    public void aCopyDoesNotSeeLaterConditions() {
        IndexSearchRequest request = new IndexSearchRequest();
        IndexSearchRequest copy = request.copy();

        request.addFilter(IndexCondition.terms(WUSED, List.of(NODE_A)));

        assertTrue(copy.isEmpty());
    }

    @Test
    public void aKnnConditionBecomesAKnnClauseOnTheVectorField() {
        IndexSearchRequest request = new IndexSearchRequest();
        request.setKnn(new IndexKnn(new float[] { 1f }, 7, List.of(IndexCondition.terms(WUSED, List.of(NODE_A)))));
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();

        request.applyTo(searchParameters);

        assertFalse(request.isEmpty());
        assertTrue(searchParameters.hasExtras());
        assertEquals(IndexContract.EMBEDDING_FIELD, searchParameters.getKnnClause().orElseThrow().field());
        assertEquals(7, searchParameters.getKnnClause().orElseThrow().k());
        assertEquals(1, searchParameters.getKnnClause().orElseThrow().filters().size());
        assertFalse(request.copy().isEmpty());
    }

    @Test
    public void aSeededKnnConditionKeepsItsSeedForTheSubsystem() {
        IndexSearchRequest request = new IndexSearchRequest();
        request.setKnn(IndexKnn.like("seed-id", 5, List.of("composition")));
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();

        request.applyTo(searchParameters);

        assertTrue(searchParameters.getKnnClause().orElseThrow().isSeeded());
        assertEquals("seed-id", searchParameters.getKnnClause().orElseThrow().seedId());
        assertEquals(IndexContract.EMBEDDING_ASPECT_VECTOR_FIELD, searchParameters.getKnnClause().orElseThrow().field());
    }

    @Test
    public void theMinimumSimilarityOfTheKnnConditionReachesTheKnnClause() {
        IndexSearchRequest request = new IndexSearchRequest();
        request.setKnn(new IndexKnn(new float[] { 1f }, 7, List.of()));
        request.setKnnMinSimilarity(0.6f);
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();

        request.applyTo(searchParameters);

        assertEquals(0.6f, searchParameters.getKnnClause().orElseThrow().minSimilarity(), 1e-6f);
    }

    @Test
    public void aLineFacetCountsTheEntitiesOfTheNestedLines() {
        IndexFacet facet = new IndexFacet("ing", "bcpg%3AingListIng", "dl_ingList", 5);

        assertEquals("{\"aggregations\":{\"facet\":{\"aggregations\":{\"values\":{\"aggregations\":{\"entities\":{\"reverse_nested\":{}}},"
                + "\"terms\":{\"field\":\"dl_ingList.bcpg%3AingListIng\",\"size\":5}}},\"nested\":{\"path\":\"dl_ingList\"}}}}",
                toJson(IndexSearchRequest.facetAggregation(facet)));
    }

    @Test
    public void aTopLevelFacetIsATermsAggregationOnTheKeywordField() {
        IndexFacet facet = new IndexFacet("state", "bcpg%3AproductState_untokenized", 15);

        assertEquals("{\"aggregations\":{\"facet\":{\"terms\":{\"field\":\"bcpg%3AproductState_untokenized\",\"size\":15}}}}",
                toJson(IndexSearchRequest.facetAggregation(facet)));
    }

    @Test
    public void aDateRangeFacetIsADateRangeAggregationOnEpochMilliseconds() {
        IndexRangeFacet facet = new IndexRangeFacet("created", "cm%3Acreated", true,
                List.of(new IndexRangeFacet.Range("NOW|", 1000L, IndexRangeFacet.OPEN_TO), new IndexRangeFacet.Range("|NOW", IndexRangeFacet.OPEN_FROM, 1000L)));

        assertEquals("{\"aggregations\":{\"facet\":{\"date_range\":{\"field\":\"cm%3Acreated\",\"format\":\"epoch_millis\",\"ranges\":[{\"from\":1000.0,\"key\":\"NOW|\"},"
                + "{\"key\":\"|NOW\",\"to\":1000.0}]}}}}", toJson(IndexSearchRequest.aggregationOf(facet)));
    }

    @Test
    public void aSizeRangeFacetIsARangeAggregation() {
        IndexRangeFacet facet = new IndexRangeFacet("size", "cm%3Acontent%2Esize", false, List.of(new IndexRangeFacet.Range("0|10240", 0L, 10240L)));

        assertEquals("{\"aggregations\":{\"facet\":{\"range\":{\"field\":\"cm%3Acontent%2Esize\",\"ranges\":[{\"from\":\"0\",\"key\":\"0|10240\","
                + "\"to\":\"10240\"}]}}}}", toJson(IndexSearchRequest.aggregationOf(facet)));
    }

    @Test
    public void aRangeFacetIsSentUnderItsName() {
        IndexSearchRequest request = new IndexSearchRequest();
        request.addFacet(new IndexRangeFacet("size", "cm%3Acontent%2Esize", false, List.of(new IndexRangeFacet.Range("0|10240", 0L, 10240L))));
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();

        request.applyTo(searchParameters);

        assertTrue(searchParameters.getAggregations().get("size").isRange());
    }

    /**
     * Serialises an aggregation as the request body carries it, under the name {@code facet}.
     */
    private static String toJson(Aggregation aggregation) {
        return SearchRequest.of(r -> r.aggregations("facet", aggregation)).toJsonString();
    }
}
