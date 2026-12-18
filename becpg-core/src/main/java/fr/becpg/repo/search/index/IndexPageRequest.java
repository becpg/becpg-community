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

import java.util.List;
import java.util.Optional;

import org.alfresco.query.PagingResults;
import org.alfresco.service.cmr.repository.NodeRef;
import org.opensearch.client.opensearch._types.FieldValue;

import fr.becpg.repo.search.BeCPGQueryBuilder;

/**
 * One page of results asked to the index, on the Elasticsearch subsystem.
 *
 * <ul>
 * <li>the first page, and any page whose cursor the caller sends back, is read with search_after: the request has no
 * offset, counts the total hits exactly and gives the cursor of the next page;</li>
 * <li>a page reached without its cursor (a jump to page n) is read with an offset, as before.</li>
 * </ul>
 *
 * @param page the page number, from 1
 * @param pageSize the number of results of a page
 * @param cursor the position of the page when it is read with search_after from the second page on
 * @param searchAfterPaging whether the page is read with search_after
 */
public record IndexPageRequest(int page, int pageSize, Optional<SearchAfterCursor> cursor, boolean searchAfterPaging) {

    private static final int FIRST_PAGE = 1;

    /**
     * Builds the request of a page: with search_after for the first page or when the cursor starts the requested page,
     * with an offset otherwise.
     *
     * @param page the requested page, {@code null} or below 1 for the page the cursor starts, or the first one
     * @param pageSize the number of results of a page
     * @param cursorToken the cursor sent back by the caller, may be {@code null}
     * @return the page request
     */
    public static IndexPageRequest of(Integer page, int pageSize, String cursorToken) {
        Optional<SearchAfterCursor> cursor = SearchAfterCursor.decode(cursorToken);
        int requestedPage = ((page != null) && (page >= FIRST_PAGE)) ? page : cursor.map(SearchAfterCursor::page).orElse(FIRST_PAGE);
        if (cursor.isPresent() && (cursor.get().page() == requestedPage)) {
            return new IndexPageRequest(requestedPage, pageSize, cursor, true);
        }
        return new IndexPageRequest(requestedPage, pageSize, Optional.empty(), requestedPage == FIRST_PAGE);
    }

    /**
     * Asks the page to a query.
     *
     * @param queryBuilder the query
     */
    public void applyTo(BeCPGQueryBuilder queryBuilder) {
        queryBuilder.maxResults(pageSize).page(page);
        if (searchAfterPaging) {
            queryBuilder.searchAfter(cursor.map(SearchAfterCursor::sortValues).orElse(List.of()));
        }
    }

    /**
     * Completes the results of the page with the cursor of the next one.
     *
     * @param results the results of the page
     * @param nextSearchAfter the sort values of the last hit of the page
     * @return the page, whose query execution id is the cursor of the next page when there is one
     */
    public IndexPage toPage(PagingResults<NodeRef> results, List<FieldValue> nextSearchAfter) {
        String nextCursor = null;
        if (searchAfterPaging && results.hasMoreItems() && !nextSearchAfter.isEmpty()) {
            nextCursor = new SearchAfterCursor(page + 1, nextSearchAfter).encode();
        }
        return new IndexPage(results.getPage(), results.hasMoreItems(), results.getTotalResultCount(), nextCursor);
    }
}
