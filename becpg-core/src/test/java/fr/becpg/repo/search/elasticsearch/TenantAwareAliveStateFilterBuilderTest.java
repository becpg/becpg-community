package fr.becpg.repo.search.elasticsearch;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.alfresco.repo.tenant.TenantService;
import fr.becpg.repo.search.index.IndexContract;
import org.alfresco.service.cmr.search.SearchParameters;
import org.junit.Test;

/**
 * Unit tests of the tenant filter added next to the alive filter.
 */
public class TenantAwareAliveStateFilterBuilderTest {

    private static final String ALIVE = "{\"term\":{\"ALIVE\":{\"value\":\"true\"}}}";
    private static final String TENANT = "acme";

    private final TenantService tenantService = mock(TenantService.class);
    private final TenantAwareAliveStateFilterBuilder builder = new TenantAwareAliveStateFilterBuilder(tenantService);

    @Test
    public void aSearchExcludingTheTenantFilterOnlyKeepsLiveNodes() {
        SearchParameters searchParameters = new SearchParameters();
        searchParameters.setExcludeTenantFilter(true);

        assertEquals(ALIVE, builder.getAliveStateFilter(searchParameters).toJsonString());
    }

    @Test
    public void aTenantUserOnlySeesTheDocumentsOfItsTenant() {
        when(tenantService.getCurrentUserDomain()).thenReturn(TENANT);

        assertEquals("{\"bool\":{\"filter\":[" + ALIVE + ",{\"term\":{\"TENANT\":{\"value\":\"acme\"}}}]}}",
                builder.getAliveStateFilter(new SearchParameters()).toJsonString());
    }

    @Test
    public void theDefaultDomainAlsoSeesTheDocumentsWithoutTenant() {
        when(tenantService.getCurrentUserDomain()).thenReturn("");

        assertEquals("{\"bool\":{\"filter\":[" + ALIVE + ",{\"bool\":{\"minimum_should_match\":\"1\",\"should\":[{\"term\":{\"TENANT\":{\"value\":\""
                + IndexContract.DEFAULT_TENANT + "\"}}},{\"bool\":{\"must_not\":[{\"exists\":{\"field\":\"TENANT\"}}]}}]}}]}}",
                builder.getAliveStateFilter(new SearchParameters()).toJsonString());
    }
}
