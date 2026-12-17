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

/**
 * A range aggregation: the number of documents whose value falls into each of fixed ranges of a date or number field,
 * such as the creation date buckets (today, last 7 days...) or the content size buckets.
 *
 * <p>The ranges may overlap: a document is counted in every range holding its value.</p>
 *
 * @param name the name under which the buckets are returned
 * @param field the encoded field name, a top level date or number field
 * @param dates {@code true} for a date field, whose bounds are epoch milliseconds
 * @param ranges the ranges, each bucket being returned under the key of its range
 */
public record IndexRangeFacet(String name, String field, boolean dates, List<Range> ranges) implements IndexAggregation {

    /** Lower bound of a range open below. */
    public static final long OPEN_FROM = Long.MIN_VALUE;

    /** Upper bound of a range open above. */
    public static final long OPEN_TO = Long.MAX_VALUE;

    /**
     * Copies the ranges.
     *
     * @param name the name under which the buckets are returned
     * @param field the encoded field name
     * @param dates {@code true} for a date field
     * @param ranges the ranges
     */
    public IndexRangeFacet {
        ranges = List.copyOf(ranges);
    }

    /**
     * One range: from its lower bound included to its upper bound excluded.
     *
     * @param key the key of the bucket in the response
     * @param from the lower bound, {@link IndexRangeFacet#OPEN_FROM} when open
     * @param to the upper bound, {@link IndexRangeFacet#OPEN_TO} when open
     */
    public record Range(String key, long from, long to) {

        /**
         * Tells whether the range has a lower bound.
         *
         * @return {@code false} when open below
         */
        public boolean hasFrom() {
            return from != OPEN_FROM;
        }

        /**
         * Tells whether the range has an upper bound.
         *
         * @return {@code false} when open above
         */
        public boolean hasTo() {
            return to != OPEN_TO;
        }
    }
}
