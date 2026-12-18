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
package fr.becpg.repo.search;

import java.time.Duration;

/**
 * Waits for the search index to catch up with the repository.
 *
 * <p>Only the Elasticsearch/OpenSearch subsystem fed by the beCPG search indexer can be asked
 * when a given commit is searchable. On any other subsystem the methods answer {@code false} and
 * the caller falls back on its own way of waiting (for instance polling a marker node).</p>
 */
public interface SearchIndexService {

    /**
     * Blocks until every transaction committed up to the given time is searchable.
     *
     * @param commitTimeMs the commit time to wait for, in epoch milliseconds
     * @param timeout how long to wait at most
     * @return {@code true} once the indexer confirms the commit time is indexed, {@code false}
     *         when the search subsystem cannot be asked and the caller has to wait by itself
     * @throws fr.becpg.common.BeCPGException when the indexer times out, refuses the call or
     *         cannot be reached
     */
    boolean awaitIndexed(long commitTimeMs, Duration timeout);

    /**
     * Blocks until every transaction committed so far is searchable, that is up to the commit
     * time of the latest transaction of the repository.
     *
     * @param timeout how long to wait at most
     * @return {@code true} once the indexer confirms it, {@code false} when the search subsystem
     *         cannot be asked and the caller has to wait by itself
     * @throws fr.becpg.common.BeCPGException when the indexer times out, refuses the call or
     *         cannot be reached
     */
    boolean awaitLatestCommitIndexed(Duration timeout);
}
