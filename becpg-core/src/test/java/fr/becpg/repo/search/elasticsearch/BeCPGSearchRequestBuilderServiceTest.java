package fr.becpg.repo.search.elasticsearch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import java.util.List;
import java.util.Map;

import org.alfresco.repo.search.impl.elasticsearch.query.SearchRequestWrapper;
import org.alfresco.service.cmr.search.SearchParameters;
import org.alfresco.util.Pair;
import org.junit.Test;
import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch.core.SearchRequest;

import fr.becpg.repo.search.BeCPGSearchParameters;

/**
 * Unit tests of the wrapping of the upstream request by {@link BeCPGSearchRequestBuilderService}.
 */
public class BeCPGSearchRequestBuilderServiceTest {

    private static final Map<String, String> BUCKETS = Map.of("site", "swsdp");
    private static final Map<String, Pair<String, String>> COMPLEMENTARY_BUCKETS = Map.of("other", new Pair<>("site", "label"));

    @Test
    public void plainSearchParametersKeepTheUpstreamRequest() {
        SearchRequestWrapper wrapper = wrapper();

        assertSame(wrapper, BeCPGSearchRequestBuilderService.extended(wrapper, new SearchParameters()));
    }

    @Test
    public void extrasKeepTheBucketTranslators() {
        BeCPGSearchParameters searchParameters = new BeCPGSearchParameters();
        searchParameters.setSearchAfter(List.of(FieldValue.of(1L)));

        SearchRequestWrapper extended = BeCPGSearchRequestBuilderService.extended(wrapper(), searchParameters);

        assertEquals(1L, extended.searchRequest().searchAfterVals().get(0).longValue());
        assertEquals(BUCKETS, extended.bucketsTranslator());
        assertEquals(COMPLEMENTARY_BUCKETS, extended.complementaryBucketsTranslator());
    }

    private static SearchRequestWrapper wrapper() {
        SearchRequest request = SearchRequest.of(r -> r.index("alfresco").query(q -> q.matchAll(m -> m)));
        return SearchRequestWrapper.builder().searchRequest(request).bucketsTranslator(BUCKETS).complementaryBucketsTranslator(COMPLEMENTARY_BUCKETS)
                .build();
    }
}
