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

/**
 * What a write that asked to wait for the search index ({@code waitForIndex}) knows of the index once committed.
 */
public enum IndexWaitStatus {

    /** The write is searchable: the indexer confirmed its commit time, or it wrote nothing. */
    INDEXED,

    /** The indexer did not confirm the commit time in time, or could not be reached: the write is committed but may not be searchable yet. */
    NOT_INDEXED,

    /** The search subsystem cannot tell when a commit is searchable (Solr, or no beCPG search indexer): nothing was awaited. */
    NOT_SUPPORTED
}
