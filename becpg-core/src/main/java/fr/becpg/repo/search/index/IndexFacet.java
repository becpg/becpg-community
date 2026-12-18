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
 * A terms aggregation on a keyword field of the index, such as a property, an association or a closure.
 *
 * <p>A facet on a field of a data list line carries the nested path of the list: the values are then counted on the
 * lines and each bucket gives the number of entities having such a line.</p>
 *
 * @param name the name under which the buckets are returned
 * @param field the encoded field name, relative to the line for a nested facet
 * @param path the nested path of the data list, {@code null} for a top level field
 * @param size the maximum number of buckets
 */
public record IndexFacet(String name, String field, String path, int size) implements IndexAggregation {

    /**
     * Creates a facet on a top level field.
     *
     * @param name the name under which the buckets are returned
     * @param field the encoded field name
     * @param size the maximum number of buckets
     */
    public IndexFacet(String name, String field, int size) {
        this(name, field, null, size);
    }

    /**
     * Tells whether the field belongs to the lines of a data list.
     *
     * @return {@code true} for a nested facet
     */
    public boolean isNested() {
        return path != null;
    }
}
