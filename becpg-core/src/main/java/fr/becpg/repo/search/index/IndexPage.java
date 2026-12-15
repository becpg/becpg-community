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

import org.alfresco.query.PagingResults;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.util.Pair;

/**
 * A page of nodes read from the index, carrying the cursor of the next page as its query execution id, so that the
 * wrappers of {@link PagingResults} hand it over unchanged.
 */
public class IndexPage implements PagingResults<NodeRef> {

    private final List<NodeRef> nodes;

    private final boolean hasMore;

    private final Pair<Integer, Integer> totalResultCount;

    private final String nextCursor;

    /**
     * Creates the page.
     *
     * @param nodes the nodes of the page
     * @param hasMore whether a page follows
     * @param totalResultCount the total number of results, as {@link PagingResults#getTotalResultCount()} gives it
     * @param nextCursor the cursor of the next page, {@code null} when it is read with an offset or there is none
     */
    public IndexPage(List<NodeRef> nodes, boolean hasMore, Pair<Integer, Integer> totalResultCount, String nextCursor) {
        this.nodes = List.copyOf(nodes);
        this.hasMore = hasMore;
        this.totalResultCount = totalResultCount;
        this.nextCursor = nextCursor;
    }

    /** {@inheritDoc} */
    @Override
    public List<NodeRef> getPage() {
        return nodes;
    }

    /** {@inheritDoc} */
    @Override
    public boolean hasMoreItems() {
        return hasMore;
    }

    /** {@inheritDoc} */
    @Override
    public Pair<Integer, Integer> getTotalResultCount() {
        return totalResultCount;
    }

    /**
     * Gives the cursor of the next page.
     *
     * @return the cursor token, {@code null} when there is none
     */
    @Override
    public String getQueryExecutionId() {
        return nextCursor;
    }
}
