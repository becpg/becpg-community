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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import fr.becpg.repo.search.BeCPGQueryBuilder;

/**
 * Index conditions compiled from advanced search criteria: those every result must match and those no result may
 * match.
 */
public class IndexClauses {

    private final List<IndexCondition> filters = new ArrayList<>();

    private final List<IndexCondition> exclusions = new ArrayList<>();

    /**
     * Requires every result to match the condition.
     *
     * @param condition the condition
     * @return this object
     */
    public IndexClauses filter(IndexCondition condition) {
        filters.add(condition);
        return this;
    }

    /**
     * Excludes the documents matching the condition.
     *
     * @param condition the condition
     * @return this object
     */
    public IndexClauses exclude(IndexCondition condition) {
        exclusions.add(condition);
        return this;
    }

    /**
     * Adds the clauses of another object.
     *
     * @param other the other clauses
     * @return this object
     */
    public IndexClauses addAll(IndexClauses other) {
        filters.addAll(other.filters);
        exclusions.addAll(other.exclusions);
        return this;
    }

    /**
     * Gives the conditions every result must match.
     *
     * @return the conditions, unmodifiable
     */
    public List<IndexCondition> getFilters() {
        return Collections.unmodifiableList(filters);
    }

    /**
     * Gives the conditions no result may match.
     *
     * @return the conditions, unmodifiable
     */
    public List<IndexCondition> getExclusions() {
        return Collections.unmodifiableList(exclusions);
    }

    /**
     * Tells whether there is no clause.
     *
     * @return {@code true} when empty
     */
    public boolean isEmpty() {
        return filters.isEmpty() && exclusions.isEmpty();
    }

    /**
     * Adds every clause to a query.
     *
     * @param queryBuilder the query
     */
    public void addTo(BeCPGQueryBuilder queryBuilder) {
        for (IndexCondition filter : filters) {
            queryBuilder.andIndexCondition(filter);
        }
        for (IndexCondition exclusion : exclusions) {
            queryBuilder.andNotIndexCondition(exclusion);
        }
    }
}
