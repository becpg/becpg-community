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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.json.JSONObject;
import org.junit.Test;
import org.springframework.web.client.RestTemplate;

import fr.becpg.repo.authentication.BeCPGTicketService;
import fr.becpg.repo.system.SystemConfigurationService;

/**
 * Unit tests of the query vector client.
 */
public class QueryEmbeddingClientTest {

    private static final float PRECISION = 1e-6f;

    @Test
    public void readsAndNormalisesTheFirstVector() {
        float[] vector = QueryEmbeddingClient.parseFirstVector("{\"model\":\"m\",\"dimension\":2,\"vectors\":[[3,4]]}")
                .flatMap(QueryEmbeddingClient::normalize).orElseThrow();

        assertArrayEquals(new float[] { 0.6f, 0.8f }, vector, PRECISION);
        JSONObject body = new JSONObject(QueryEmbeddingClient.requestBody("pizza"));
        assertEquals("pizza", body.getJSONArray("texts").getString(0));
        assertEquals("query", body.getString("kind"));
    }

    @Test
    public void noVectorWithoutAnswerOrForANullOrNonFiniteVector() {
        assertTrue(QueryEmbeddingClient.parseFirstVector("{\"vectors\":[]}").isEmpty());
        assertTrue(QueryEmbeddingClient.normalize(new float[] { 0f, 0f }).isEmpty());
        assertTrue(QueryEmbeddingClient.normalize(new float[] { Float.NaN, 1f }).isEmpty());
        assertTrue(QueryEmbeddingClient.normalize(new float[] { Float.POSITIVE_INFINITY, 1f }).isEmpty());
    }

    @Test
    public void becpgAiIsNotCalledWhenItIsNotConfigured() {
        SystemConfigurationService configuration = mock(SystemConfigurationService.class);
        BeCPGTicketService ticketService = mock(BeCPGTicketService.class);
        when(configuration.confValue("beCPG.ai.serverUrl")).thenReturn("");

        assertTrue(new QueryEmbeddingClient(configuration, ticketService).embedQuery("pizza").isEmpty());
        verifyNoInteractions(ticketService);
    }

    @Test
    public void cachesNormalisedQueryVectorAcrossRepeatedCalls() {
        SystemConfigurationService configuration = mock(SystemConfigurationService.class);
        BeCPGTicketService ticketService = mock(BeCPGTicketService.class);
        RestTemplate restTemplate = mock(RestTemplate.class);
        when(configuration.confValue("beCPG.ai.serverUrl")).thenReturn("https://ai.example.test/");
        when(ticketService.getCurrentAuthToken()).thenReturn("TICKET_1");
        when(restTemplate.postForObject(eq("https://ai.example.test/internal/ai/embed"), any(), eq(String.class)))
                .thenReturn("{\"vectors\":[[3,4]]}");

        QueryEmbeddingClient client = new QueryEmbeddingClient(configuration, ticketService, restTemplate);
        float[] first = client.embedQuery("pizza").orElseThrow();
        float[] second = client.embedQuery("pizza").orElseThrow();

        assertArrayEquals(new float[] { 0.6f, 0.8f }, first, PRECISION);
        assertArrayEquals(new float[] { 0.6f, 0.8f }, second, PRECISION);
        verify(restTemplate, times(1)).postForObject(anyString(), any(), eq(String.class));
    }
}
