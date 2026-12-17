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

/**
 * A facet the index counts in the same request as the results: the most frequent values of a keyword field
 * ({@link IndexFacet}) or the documents falling into fixed ranges of a date or number field ({@link IndexRangeFacet}).
 */
public sealed interface IndexAggregation permits IndexFacet, IndexRangeFacet {

    /**
     * Gives the name under which the buckets are returned.
     *
     * @return the facet name
     */
    String name();
}
