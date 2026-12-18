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
 * <p>A seeded clause has no vector yet: the subsystem reads the vector the indexer stored for the seed entity before
 * running the search ({@code BeCPGStandardSearchStrategy}).</p>
 *
 * @param field the vector field
 * @param vector the L2-normalised query vector, empty for a seeded clause until the seed vector is read
 * @param k the number of nearest neighbours
 * @param filters additional conditions every candidate matches
 * @param aspects the embedding aspects compared, empty for the whole entity
 * @param seedId the id of the entity whose stored vector is the query vector, {@code null} when the vector is given
 * @param minSimilarity the cosine similarity below which a neighbour is dropped, 0 to keep the k nearest
 */
public record KnnClause(String field, float[] vector, int k, List<Query> filters, List<String> aspects, String seedId, float minSimilarity) {

    /**
     * Copies the filters so that the clause cannot change once built.
     *
     * @param field the vector field
     * @param vector the L2-normalised query vector
     * @param k the number of nearest neighbours
     * @param filters additional conditions every candidate matches
     * @param aspects the embedding aspects compared
     * @param seedId the seed entity id, {@code null} when the vector is given
     * @param minSimilarity the cosine similarity below which a neighbour is dropped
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
        this(field, vector, k, filters, List.of(), null, 0f);
    }

    /**
     * A k-NN clause on some embedding aspects, with a given vector.
     *
     * @param field the vector field
     * @param vector the query vector
     * @param k the number of nearest neighbours
     * @param filters additional filters
     * @param aspects the embedding aspects compared, empty for the whole entity
     */
    public KnnClause(String field, float[] vector, int k, List<Query> filters, List<String> aspects) {
        this(field, vector, k, filters, aspects, null, 0f);
    }

    /**
     * @return whether the query vector is the stored vector of a seed entity, still to be read
     */
    public boolean isSeeded() {
        return seedId != null;
    }

    /**
     * @param seedVector the vector read for the seed entity
     * @return the same clause with that vector
     */
    public KnnClause withVector(float[] seedVector) {
        return new KnnClause(field, seedVector, k, filters, aspects, seedId, minSimilarity);
    }
}
