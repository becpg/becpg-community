package fr.becpg.repo.search.elasticsearch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;
import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch._types.SortOrder;
import org.opensearch.client.opensearch._types.aggregations.Aggregation;
import org.opensearch.client.opensearch._types.query_dsl.Query;
import org.opensearch.client.opensearch.core.SearchRequest;

import fr.becpg.repo.search.BeCPGSearchParameters;
import fr.becpg.repo.search.KnnClause;
import fr.becpg.repo.search.index.IndexClosure;
import fr.becpg.repo.search.index.IndexCondition;
import fr.becpg.repo.search.index.IndexContract;
import fr.becpg.repo.search.index.IndexQueryFactory;

/**
 * Unit tests of the merge of the beCPG extras into the request of the Elasticsearch subsystem.
 */
public class SearchRequestExtenderTest {

    private static final String INDEX = "alfresco";
    private static final String NODE_A = "workspace://SpacesStore/a";
    private static final String FACET = "suppliers";
    private static final FieldValue SORT_VALUE = FieldValue.of(42L);
    private static final long MODIFIED_MILLIS = 1797328831134L;

    @Test
    public void aRequestWithoutExtraIsLeftUnchanged() {
        SearchRequest request = request();

        assertSame(request, SearchRequestExtender.extend(request, new BeCPGSearchParameters()));
    }

    @Test
    public void clausesWrapTheSecuredQuery() {
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();
        searchParameters.addFilterClause(closure());
        searchParameters.addMustNotClause(closure());

        SearchRequest extended = SearchRequestExtender.extend(request(), searchParameters);

        assertEquals("{\"bool\":{\"filter\":[{\"term\":{\"becpg_wused_compo\":{\"value\":\"workspace://SpacesStore/a\"}}}],"
                + "\"must\":[{\"match_all\":{}}],\"must_not\":[{\"term\":{\"becpg_wused_compo\":{\"value\":\"workspace://SpacesStore/a\"}}}]}}",
                extended.query().toJsonString());
        assertEquals(Integer.valueOf(10), extended.from());
    }

    @Test
    public void aggregationsArePrefixed() {
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();
        searchParameters.addAggregation(FACET, Aggregation.of(a -> a.terms(t -> t.field("bcpg%3Asuppliers"))));

        SearchRequest extended = SearchRequestExtender.extend(request(), searchParameters);

        assertTrue(extended.aggregations().containsKey(IndexContract.AGGREGATION_PREFIX + FACET));
    }

    @Test
    public void searchAfterStartsAtZeroAndSortsOnTheNodeDbid() {
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();
        searchParameters.setSearchAfter(List.of(SORT_VALUE));

        SearchRequest extended = SearchRequestExtender.extend(request(), searchParameters);

        assertEquals(Integer.valueOf(0), extended.from());
        assertEquals(List.of(SORT_VALUE), extended.searchAfterVals());
        assertTrue(extended.sort().get(0).isScore());
        assertEquals(IndexContract.NODE_DBID_FIELD, extended.sort().get(1).field().field());
    }

    @Test
    public void searchAfterCountsTheTotalHitsExactlyAfterTheRelevanceAndTheTieBreaker() {
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();
        searchParameters.setSearchAfter(List.of(SORT_VALUE));

        SearchRequest extended = SearchRequestExtender.extend(request(), searchParameters);

        assertEquals("{\"from\":0,\"query\":{\"match_all\":{}},\"search_after\":[42],\"size\":20,"
                + "\"sort\":[{\"_score\":{\"order\":\"desc\"}},{\"sys%3Anode%2Ddbid\":{\"order\":\"asc\"}}],\"track_total_hits\":true}",
                extended.toJsonString());
    }

    @Test
    public void aDateSortValueIsSentBackAsANumber() {
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();
        searchParameters.setSearchAfter(List.of(FieldValue.of(MODIFIED_MILLIS), SORT_VALUE));

        SearchRequest extended = SearchRequestExtender.extend(request(), searchParameters);

        assertTrue(extended.toJsonString().contains("\"search_after\":[" + MODIFIED_MILLIS + ",42]"));
    }

    @Test
    public void theTieBreakerIsNotAddedTwice() {
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();
        searchParameters.setSearchAfter(List.of());
        SearchRequest sorted = request().toBuilder().sort(s -> s.field(f -> f.field(IndexContract.NODE_DBID_FIELD).order(SortOrder.Desc))).build();

        SearchRequest extended = SearchRequestExtender.extend(sorted, searchParameters);

        assertEquals(1, extended.sort().size());
        assertTrue(extended.searchAfterVals().isEmpty());
    }

    @Test
    public void aKnnSearchIsFilteredByTheSecuredQueryAndTheExtraClauses() {
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();
        searchParameters.setKnnClause(new KnnClause(IndexContract.EMBEDDING_FIELD, new float[] { 0.5f, 0.25f }, 5, List.of(closure())));

        SearchRequest extended = SearchRequestExtender.extend(request(), searchParameters);

        assertEquals("{\"knn\":{\"emb\":{\"vector\":[0.5,0.25],\"k\":5,\"filter\":{\"bool\":{\"filter\":[{\"match_all\":{}},"
                + "{\"term\":{\"becpg_wused_compo\":{\"value\":\"workspace://SpacesStore/a\"}}}]}}}}}", extended.query().toJsonString());
    }

    @Test
    public void aMinimumSimilarityBecomesAMinimumScoreAboveOne() {
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();
        searchParameters.setKnnClause(new KnnClause(IndexContract.EMBEDDING_FIELD, new float[] { 0.5f, 0.25f }, 5, List.of(), List.of(), null, 0.6f));

        SearchRequest extended = SearchRequestExtender.extend(request(), searchParameters);

        assertEquals(1.6d, extended.minScore(), 1e-6);
    }

    @Test
    public void aKnnSearchWithoutMinimumSimilarityKeepsTheKNearest() {
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();
        searchParameters.setKnnClause(new KnnClause(IndexContract.EMBEDDING_FIELD, new float[] { 0.5f, 0.25f }, 5, List.of()));

        assertNull(SearchRequestExtender.extend(request(), searchParameters).minScore());
    }

    @Test
    public void anAspectKnnSearchComparesTheNestedAspectsThenFiltersTheEntitiesBySecuredQuery() {
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();
        searchParameters.setKnnClause(new KnnClause(IndexContract.EMBEDDING_ASPECT_VECTOR_FIELD, new float[] { 0.5f, 0.25f }, 5,
                List.of(), List.of("sensory")));

        SearchRequest extended = SearchRequestExtender.extend(request(), searchParameters);

        assertEquals("{\"bool\":{\"filter\":[{\"match_all\":{}}],\"must\":[{\"nested\":{\"path\":\"emb_aspects\",\"query\":"
                + "{\"knn\":{\"emb_aspects.emb\":{\"vector\":[0.5,0.25],\"k\":25,\"filter\":{\"terms\":{\"emb_aspects.aspect\":"
                + "[\"sensory\"]}}}}},\"score_mode\":\"max\"}}]}}", extended.query().toJsonString());
    }

    private static SearchRequest request() {
        return SearchRequest.of(r -> r.index(INDEX).query(q -> q.matchAll(m -> m)).from(10).size(20));
    }

    private static Query closure() {
        return IndexQueryFactory.toQuery(IndexCondition.terms(IndexClosure.WUSED_COMPO.field(), List.of(NODE_A)));
    }
}
