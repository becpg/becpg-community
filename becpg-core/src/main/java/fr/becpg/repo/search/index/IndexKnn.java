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
 * A k-NN condition of a beCPG query: the nearest entities of a vector, among those matching the rest of the query.
 *
 * @param vector the L2-normalised query vector, empty when the vector is the one stored for a seed entity
 * @param k the number of nearest neighbours
 * @param filters additional conditions every candidate matches
 * @param aspects the embedding aspects compared, empty for the whole entity
 * @param seedId the id of the entity whose stored vector is the query vector, {@code null} when the vector is given
 */
public record IndexKnn(float[] vector, int k, List<IndexCondition> filters, List<String> aspects, String seedId) {

    private static final float[] NO_VECTOR = new float[0];

    /**
     * Copies the filters so that the condition cannot change once built.
     *
     * @param vector the L2-normalised query vector
     * @param k the number of nearest neighbours
     * @param filters additional conditions every candidate matches
     * @param aspects the embedding aspects compared ({@code emb_aspects}), empty for the whole entity ({@code emb})
     * @param seedId the seed entity id, {@code null} when the vector is given
     */
    public IndexKnn {
        filters = List.copyOf(filters);
        aspects = List.copyOf(aspects);
    }

    /**
     * A k-NN condition on the whole entity.
     *
     * @param vector the L2-normalised query vector
     * @param k the number of nearest neighbours
     * @param filters additional conditions every candidate matches
     */
    public IndexKnn(float[] vector, int k, List<IndexCondition> filters) {
        this(vector, k, filters, List.of(), null);
    }

    /**
     * A k-NN condition on some embedding aspects.
     *
     * @param vector the L2-normalised query vector
     * @param k the number of nearest neighbours
     * @param filters additional conditions every candidate matches
     * @param aspects the embedding aspects compared, empty for the whole entity
     */
    public IndexKnn(float[] vector, int k, List<IndexCondition> filters, List<String> aspects) {
        this(vector, k, filters, aspects, null);
    }

    /**
     * The entities nearest to a seed entity, by the vectors the indexer stored for it.
     *
     * @param seedId the id of the seed entity in the index
     * @param k the number of nearest neighbours
     * @param aspects the embedding aspects compared, empty for the whole entity
     * @return the condition
     */
    public static IndexKnn like(String seedId, int k, List<String> aspects) {
        return new IndexKnn(NO_VECTOR, k, List.of(), aspects, seedId);
    }
}
