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
package fr.becpg.repo.search.elasticsearch;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch.core.GetRequest;
import org.opensearch.client.opensearch.core.GetResponse;

import fr.becpg.repo.search.index.IndexContract;

/**
 * Reads the vector the beCPG search indexer stored for an entity, to search the entities that resemble it: the vector of
 * its whole text ({@code emb}), or of the first of the given aspects it has ({@code emb_aspects}).
 *
 * <p>The document is read by id, without the permission filter: the caller checked that the user can read the seed
 * entity, and the vector only ranks the entities the secured k-NN query returns.</p>
 */
final class SeedVectorReader {

    private static final String ASPECT_NAME = "aspect";
    private static final String ASPECT_VECTOR = "emb";
    private static final List<String> SOURCE_FIELDS = List.of(IndexContract.EMBEDDING_FIELD, IndexContract.EMBEDDING_ASPECTS_FIELD);

    private SeedVectorReader() {
    }

    /**
     * Reads the stored vector of an entity.
     *
     * @param client the OpenSearch client
     * @param index the content index
     * @param seedId the id of the entity document
     * @param aspects the aspects wanted, in order of preference, empty for the whole text
     * @return the L2-normalised vector, empty when the entity has no such vector
     * @throws IOException when OpenSearch cannot be read
     */
    @SuppressWarnings("rawtypes")
    static Optional<float[]> read(OpenSearchClient client, String index, String seedId, List<String> aspects) throws IOException {
        GetResponse<Map> response = client.get(GetRequest.of(get -> get.index(index).id(seedId).sourceIncludes(SOURCE_FIELDS)), Map.class);
        if (!response.found() || (response.source() == null)) {
            return Optional.empty();
        }
        return vectorOf(sourceOf(response.source()), aspects);
    }

    /**
     * Picks the vector of a document source.
     *
     * @param source the {@code _source} of the entity document
     * @param aspects the aspects wanted, in order of preference, empty for the whole text
     * @return the L2-normalised vector, empty when the document has none
     */
    static Optional<float[]> vectorOf(Map<String, Object> source, List<String> aspects) {
        if (aspects.isEmpty()) {
            return normalized(source.get(IndexContract.EMBEDDING_FIELD));
        }
        for (String aspect : aspects) {
            Optional<float[]> vector = aspectVector(source.get(IndexContract.EMBEDDING_ASPECTS_FIELD), aspect);
            if (vector.isPresent()) {
                return vector;
            }
        }
        return Optional.empty();
    }

    private static Optional<float[]> aspectVector(Object aspectVectors, String aspect) {
        if (aspectVectors instanceof List<?> entries) {
            for (Object entry : entries) {
                if ((entry instanceof Map<?, ?> aspectVector) && aspect.equals(aspectVector.get(ASPECT_NAME))) {
                    return normalized(aspectVector.get(ASPECT_VECTOR));
                }
            }
        }
        return Optional.empty();
    }

    private static Optional<float[]> normalized(Object values) {
        if (!(values instanceof List<?> numbers) || numbers.isEmpty()) {
            return Optional.empty();
        }
        float[] vector = new float[numbers.size()];
        double norm = 0d;
        for (int i = 0; i < vector.length; i++) {
            if (!(numbers.get(i) instanceof Number number)) {
                return Optional.empty();
            }
            vector[i] = number.floatValue();
            norm += (double) vector[i] * vector[i];
        }
        if (norm == 0d) {
            return Optional.empty();
        }
        float scale = (float) (1d / Math.sqrt(norm));
        for (int i = 0; i < vector.length; i++) {
            vector[i] *= scale;
        }
        return Optional.of(vector);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> sourceOf(Map<?, ?> source) {
        return (Map<String, Object>) source;
    }
}
