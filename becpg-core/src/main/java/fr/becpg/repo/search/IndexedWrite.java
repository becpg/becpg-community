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

import java.util.Optional;

/**
 * The result of a write and, when it asked to wait for the search index, what the index knows of it.
 *
 * @param <T> the type of the write result
 * @param result the result of the write
 * @param indexStatus the index status, empty when the write did not ask to wait
 */
public record IndexedWrite<T>(T result, Optional<IndexWaitStatus> indexStatus) {

    /**
     * Builds the result of a write that did not ask to wait for the index.
     *
     * @param <T> the type of the write result
     * @param result the result of the write
     * @return the result, without index status
     */
    public static <T> IndexedWrite<T> notAwaited(T result) {
        return new IndexedWrite<>(result, Optional.empty());
    }

    /**
     * Builds the result of a write that waited for the index.
     *
     * @param <T> the type of the write result
     * @param result the result of the write
     * @param indexStatus what the index knows of the write
     * @return the result with its index status
     */
    public static <T> IndexedWrite<T> awaited(T result, IndexWaitStatus indexStatus) {
        return new IndexedWrite<>(result, Optional.of(indexStatus));
    }
}
