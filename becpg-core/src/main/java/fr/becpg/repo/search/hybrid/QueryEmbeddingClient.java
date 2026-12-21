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
import java.util.Optional;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

import fr.becpg.repo.authentication.BeCPGTicketService;
import fr.becpg.repo.helper.RestTemplateHelper;
import fr.becpg.repo.system.SystemConfigurationService;

/**
 * Computes the vector of a search text with becpg-ai ({@code POST <beCPG.ai.serverUrl>/internal/ai/embed}).
 *
 * <p>Same arrangement as the suggestion proxy: the address is {@code beCPG.ai.serverUrl} and the caller is the current
 * user, authenticated by the ticket {@link BeCPGTicketService#getCurrentAuthToken()} builds. The vector is L2-normalised
 * like the ones the indexer writes. Any failure (becpg-ai not configured, unreachable, refusing) gives no vector: the
 * search then stays lexical.</p>
 */
@Service("queryEmbeddingClient")
public class QueryEmbeddingClient {

    private static final Log logger = LogFactory.getLog(QueryEmbeddingClient.class);

    private static final String CONF_AI_SERVER_URL = "beCPG.ai.serverUrl";
    private static final String EMBED_PATH = "/internal/ai/embed";
    private static final String TICKET_HEADER = "BECPG_TICKET";
    private static final String TEXTS = "texts";
    private static final String KIND = "kind";
    /** Tells the embedding service the text is a search, which models trained for retrieval embed apart from documents. */
    private static final String QUERY_KIND = "query";
    private static final String VECTORS = "vectors";
    private static final String TRAILING_SLASHES = "/+$";

    private final SystemConfigurationService systemConfigurationService;
    private final BeCPGTicketService beCPGTicketService;

    /**
     * Creates the client.
     *
     * @param systemConfigurationService reads {@code beCPG.ai.serverUrl}
     * @param beCPGTicketService builds the ticket of the current user
     */
    @Autowired
    public QueryEmbeddingClient(SystemConfigurationService systemConfigurationService, BeCPGTicketService beCPGTicketService) {
        this.systemConfigurationService = systemConfigurationService;
        this.beCPGTicketService = beCPGTicketService;
    }

    /**
     * Computes the vector of a search text.
     *
     * @param text the search text
     * @return the L2-normalised vector, empty when becpg-ai gives none
     */
    public Optional<float[]> embedQuery(String text) {
        String baseUrl = systemConfigurationService.confValue(CONF_AI_SERVER_URL);
        if ((baseUrl == null) || baseUrl.isBlank()) {
            return Optional.empty();
        }
        try {
            String answer = RestTemplateHelper.getRestTemplate().postForObject(baseUrl.trim().replaceAll(TRAILING_SLASHES, "") + EMBED_PATH,
                    new HttpEntity<>(requestBody(text), headers()), String.class);
            return parseFirstVector(answer).flatMap(QueryEmbeddingClient::normalize);
        } catch (RestClientException | JSONException e) {
            logger.warn("No query vector from becpg-ai, the AI search stays lexical: " + e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Builds the request body.
     *
     * @param text the search text
     * @return {@code {"texts": [text], "kind": "query"}}
     */
    static String requestBody(String text) {
        return new JSONObject().put(TEXTS, new JSONArray(List.of(text))).put(KIND, QUERY_KIND).toString();
    }

    /**
     * Reads the first vector of a becpg-ai answer.
     *
     * @param answer the answer body
     * @return the vector, empty when the answer holds none
     */
    static Optional<float[]> parseFirstVector(String answer) {
        if (answer == null) {
            return Optional.empty();
        }
        JSONArray vectors = new JSONObject(answer).optJSONArray(VECTORS);
        if ((vectors == null) || vectors.isEmpty()) {
            return Optional.empty();
        }
        JSONArray components = vectors.getJSONArray(0);
        float[] vector = new float[components.length()];
        for (int i = 0; i < vector.length; i++) {
            vector[i] = (float) components.getDouble(i);
        }
        return Optional.of(vector);
    }

    /**
     * Scales a vector to length 1, so that the inner product of the index is the cosine similarity.
     *
     * @param vector the vector
     * @return the unit vector, empty for a null vector
     */
    static Optional<float[]> normalize(float[] vector) {
        double squares = 0;
        for (float component : vector) {
            squares += (double) component * component;
        }
        if ((squares == 0) || !Double.isFinite(squares)) {
            return Optional.empty();
        }
        double norm = Math.sqrt(squares);
        float[] unit = new float[vector.length];
        for (int i = 0; i < vector.length; i++) {
            unit[i] = (float) (vector[i] / norm);
        }
        return Optional.of(unit);
    }

    private HttpHeaders headers() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
        headers.set(TICKET_HEADER, beCPGTicketService.getCurrentAuthToken());
        return headers;
    }
}
