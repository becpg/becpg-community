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
package fr.becpg.repo.search.hybrid;

import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.search.BeCPGQueryBuilder;

/**
 * Finds the entities nearest to a vector, through the search subsystem: the AFTS part of the query (entity types, no
 * system or version node, optional path) and the permission, alive and tenant filters the subsystem adds become the
 * filter of the k-NN search ({@link BeCPGQueryBuilder#andKnn(float[], int)}).
 */
@Service("knnEntitySearcher")
public class KnnEntitySearcher {

    private final float minSimilarity;

    /**
     * Creates the searcher.
     *
     * @param minSimilarity the cosine similarity below which a neighbour is dropped ({@code becpg.search.knn.min-similarity},
     *            0 by default to keep the k nearest); the right value depends on the embedding model
     */
    public KnnEntitySearcher(@Value("${becpg.search.knn.min-similarity:0}") float minSimilarity) {
        this.minSimilarity = minSimilarity;
    }

    /**
     * Finds the nearest entities.
     *
     * @param vector the L2-normalised query vector
     * @param path the path the entities must be in, empty for the whole repository
     * @param k the number of nearest neighbours
     * @return the entities, nearest first
     */
    public List<NodeRef> findNearest(float[] vector, String path, int k) {
        return findNearest(vector, path, null, k);
    }

    /**
     * Finds the nearest entities of a type.
     *
     * @param vector the L2-normalised query vector
     * @param path the path the entities must be in, empty for the whole repository
     * @param type the entity type, {@code null} for every entity
     * @param k the number of nearest neighbours
     * @return the entities, nearest first
     */
    public List<NodeRef> findNearest(float[] vector, String path, QName type, int k) {
        return findNearest(vector, path, type, List.of(), k);
    }

    /**
     * Finds the entities of a type whose given embedding aspects are the nearest.
     *
     * @param vector the L2-normalised query vector
     * @param path the path the entities must be in, empty for the whole repository
     * @param type the entity type, {@code null} for every entity
     * @param aspects the embedding aspects compared, empty for the whole entity
     * @param k the number of nearest neighbours
     * @return the entities, nearest first
     */
    public List<NodeRef> findNearest(float[] vector, String path, QName type, List<String> aspects, int k) {
        BeCPGQueryBuilder queryBuilder = entityQuery(path, type);
        if (!aspects.isEmpty()) {
            return queryBuilder.andKnnOnAspects(vector, k, aspects).knnMinSimilarity(minSimilarity).maxResults(k).list();
        }
        return queryBuilder.andKnn(vector, k).knnMinSimilarity(minSimilarity).maxResults(k).list();
    }

    /**
     * Finds the entities of a type nearest to an entity, by the vectors the indexer stored for it (its whole text, or its
     * best aspect among the given ones). The seed entity is among them; none are found when it has no stored vector.
     *
     * @param seed the entity the results must resemble
     * @param type the entity type, {@code null} for every entity
     * @param aspects the embedding aspects compared, empty for the whole entity
     * @param k the number of nearest neighbours
     * @return the entities, nearest first
     */
    public List<NodeRef> findNearestTo(NodeRef seed, QName type, List<String> aspects, int k) {
        return entityQuery("", type).andKnnLike(seed, k, aspects).knnMinSimilarity(minSimilarity).maxResults(k).list();
    }

    private static BeCPGQueryBuilder entityQuery(String path, QName type) {
        BeCPGQueryBuilder queryBuilder = BeCPGQueryBuilder.createQuery().excludeDefaults()
                .ofType(type == null ? BeCPGModel.TYPE_ENTITY_V2 : type);
        if (!path.isBlank()) {
            queryBuilder.inPath(path);
        }
        return queryBuilder;
    }
}
