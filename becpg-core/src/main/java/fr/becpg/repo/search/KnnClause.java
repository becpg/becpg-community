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

import java.util.List;

import org.opensearch.client.opensearch._types.query_dsl.Query;

/**
 * A k-NN search on a vector field of the index, carried by {@link BeCPGSearchParameters}.
 *
 * <p>The query the subsystem builds (AFTS query, permissions, alive and tenant filters) and the given filters become the
 * {@code filter} of the {@code knn} query, so the candidates are filtered inside the graph search rather than after it.</p>
 *
 * @param field the vector field
 * @param vector the L2-normalised query vector
 * @param k the number of nearest neighbours
 * @param filters additional conditions every candidate matches
 */
public record KnnClause(String field, float[] vector, int k, List<Query> filters, List<String> aspects) {

    /**
     * Copies the filters so that the clause cannot change once built.
     *
     * @param field the vector field
     * @param vector the L2-normalised query vector
     * @param k the number of nearest neighbours
     * @param filters additional conditions every candidate matches
     */
    public KnnClause {
        filters = List.copyOf(filters);
        aspects = List.copyOf(aspects);
    }

    /**
     * A k-NN clause on one vector field of the entity.
     *
     * @param field the vector field
     * @param vector the query vector
     * @param k the number of nearest neighbours
     * @param filters additional filters
     */
    public KnnClause(String field, float[] vector, int k, List<Query> filters) {
        this(field, vector, k, filters, List.of());
    }
}
