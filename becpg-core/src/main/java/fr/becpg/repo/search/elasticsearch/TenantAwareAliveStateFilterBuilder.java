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


import org.alfresco.repo.search.impl.elasticsearch.query.filter.AliveStateFilterBuilder;
import org.alfresco.repo.tenant.TenantService;
import org.alfresco.service.cmr.search.SearchParameters;
import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch._types.query_dsl.Query;
import org.opensearch.client.opensearch._types.query_dsl.QueryBuilders;

import fr.becpg.repo.search.index.IndexContract;

/**
 * Restricts every search of the Elasticsearch subsystem to live nodes of the tenant of the current user.
 *
 * <p>Upstream ignores {@link SearchParameters#getExcludeTenantFilter()}; this builder honours it at the place where the
 * subsystem already adds its {@code ALIVE} filter, so that the main query, the filter queries, both search strategies
 * and every query language are covered. The tenant is the domain of the current user, {@value IndexContract#DEFAULT_TENANT}
 * for the default domain, compared with the {@value IndexContract#TENANT_FIELD} keyword written by the indexer. For the
 * default domain a document without that field also matches, so that documents indexed before the field existed stay
 * visible.</p>
 */
public class TenantAwareAliveStateFilterBuilder extends AliveStateFilterBuilder {

    private static final String AT_LEAST_ONE = "1";

    private final TenantService tenantService;

    /**
     * Creates the builder.
     *
     * @param tenantService gives the domain of the current user
     */
    public TenantAwareAliveStateFilterBuilder(TenantService tenantService) {
        this.tenantService = tenantService;
    }

    /** {@inheritDoc} */
    @Override
    public Query getAliveStateFilter(SearchParameters searchParameters) {
        if (searchParameters.getExcludeTenantFilter()) {
            return aliveTermQuery(true);
        }
        return QueryBuilders.bool().filter(aliveTermQuery(true)).filter(tenantFilter(currentTenant())).build().toQuery();
    }

    /**
     * Builds the filter matching the documents of a tenant.
     *
     * @param tenant the tenant domain, {@value IndexContract#DEFAULT_TENANT} for the default domain
     * @return the filter query
     */
    static Query tenantFilter(String tenant) {
        Query tenantTerm = QueryBuilders.term().field(IndexContract.TENANT_FIELD).value(FieldValue.of(tenant)).build().toQuery();
        if (!IndexContract.DEFAULT_TENANT.equals(tenant)) {
            return tenantTerm;
        }
        Query withoutTenant = QueryBuilders.bool().mustNot(QueryBuilders.exists().field(IndexContract.TENANT_FIELD).build().toQuery()).build().toQuery();
        return QueryBuilders.bool().should(tenantTerm).should(withoutTenant).minimumShouldMatch(AT_LEAST_ONE).build().toQuery();
    }

    private String currentTenant() {
        String domain = tenantService.getCurrentUserDomain();
        return domain == null || domain.isEmpty() ? IndexContract.DEFAULT_TENANT : domain;
    }
}
