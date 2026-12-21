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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;
import org.junit.Test;

import fr.becpg.repo.search.impl.SearchIndexerSettings;

/**
 * Unit tests of the hybrid AI search.
 */
public class HybridEntitySearchServiceTest {

    private static final String ELASTICSEARCH = "elasticsearch";
    private static final String CODES = "bcpg:code";
    private static final NodeRef LEXICAL = new NodeRef("workspace://SpacesStore/lexical");
    private static final NodeRef BOTH = new NodeRef("workspace://SpacesStore/both");
    private static final NodeRef NEAREST = new NodeRef("workspace://SpacesStore/nearest");
    private static final float[] VECTOR = { 1f };

    private final QueryEmbeddingClient embeddingClient = mock(QueryEmbeddingClient.class);
    private final KnnEntitySearcher knnSearcher = mock(KnnEntitySearcher.class);
    private final ExactIdentifierRanker exactRanker = mock(ExactIdentifierRanker.class);

    @Test
    public void appliesOnlyWhenEnabledOnElasticsearchToPlainText() {
        assertFalse(service(false, ELASTICSEARCH).appliesTo("tomato pizza"));
        assertFalse(service(true, "solr6").appliesTo("tomato pizza"));
        assertFalse(service(true, ELASTICSEARCH).appliesTo("cm:name:pizza"));
        assertFalse(service(true, ELASTICSEARCH).appliesTo("TYPE:\"bcpg:finishedProduct\""));
        assertFalse(service(true, ELASTICSEARCH).appliesTo(" "));
        assertTrue(service(true, ELASTICSEARCH).appliesTo("tomato pizza"));
        assertTrue(service(true, ELASTICSEARCH).appliesTo("type de farine prototype"));
    }

    @Test
    public void staysLexicalWithoutQueryVector() {
        when(embeddingClient.embedQuery("pizza")).thenReturn(Optional.empty());

        List<NodeRef> ranked = service(true, ELASTICSEARCH).rank(new HybridSearchQuery("pizza", List.of(LEXICAL), null));

        assertEquals(List.of(LEXICAL), ranked);
        verify(knnSearcher, never()).findNearest(any(), anyString(), any(), any(), anyInt());
    }

    @Test
    public void fusesTheLexicalAndNearestRankingsThenPutsExactMatchesFirst() {
        when(embeddingClient.embedQuery("pizza")).thenReturn(Optional.of(VECTOR));
        when(knnSearcher.findNearest(VECTOR, "", null, List.of(), 50)).thenReturn(List.of(NEAREST, BOTH));
        when(exactRanker.putExactMatchesFirst("pizza", List.of(BOTH, LEXICAL, NEAREST))).thenReturn(List.of(NEAREST, BOTH, LEXICAL));

        List<NodeRef> ranked = service(true, ELASTICSEARCH).rank(new HybridSearchQuery("pizza", List.of(LEXICAL, BOTH), null));

        assertEquals(List.of(NEAREST, BOTH, LEXICAL), ranked);
    }

    @Test
    public void theLexicalRankingIsReadAtLeastAsDeepAsTheNearestNeighbours() {
        assertEquals(50, service(true, ELASTICSEARCH).lexicalDepth(10));
        assertEquals(100, service(true, ELASTICSEARCH).lexicalDepth(100));
    }

    @Test
    public void ranksByMeaningTheNearestEntitiesOfTheTypeThenTheOtherLexicalHits() {
        QName rawMaterial = QName.createQName("http://www.bcpg.fr/model/becpg/1.0", "rawMaterial");
        when(embeddingClient.embedQuery("creamier")).thenReturn(Optional.of(VECTOR));
        when(knnSearcher.findNearest(VECTOR, "", rawMaterial, List.of("sensory"), 50)).thenReturn(List.of(NEAREST, BOTH));
        when(exactRanker.putExactMatchesFirst("creamier", List.of(NEAREST, BOTH, LEXICAL))).thenReturn(List.of(NEAREST, BOTH, LEXICAL));

        List<NodeRef> ranked = service(true, ELASTICSEARCH).rankByMeaning(new HybridSearchQuery("creamier", List.of(LEXICAL, BOTH), null,
                rawMaterial, List.of("sensory")));

        assertEquals(List.of(NEAREST, BOTH, LEXICAL), ranked);
    }

    @Test
    public void ranksByMeaningAsTheLexicalSearchWithoutQueryVector() {
        when(embeddingClient.embedQuery("creamier")).thenReturn(Optional.empty());

        assertEquals(List.of(LEXICAL), service(true, ELASTICSEARCH).rankByMeaning(new HybridSearchQuery("creamier", List.of(LEXICAL), null)));
    }

    @Test
    public void fusesOnlyTheNearestEntitiesTheFilterKeeps() {
        when(embeddingClient.embedQuery("pizza")).thenReturn(Optional.of(VECTOR));
        when(knnSearcher.findNearest(VECTOR, "", null, List.of(), 50)).thenReturn(List.of(NEAREST, BOTH));
        when(exactRanker.putExactMatchesFirst("pizza", List.of(BOTH, LEXICAL))).thenReturn(List.of(BOTH, LEXICAL));

        List<NodeRef> ranked = service(true, ELASTICSEARCH).rank(new HybridSearchQuery("pizza", List.of(BOTH, LEXICAL), null),
                nearest -> List.of(BOTH));

        assertEquals(List.of(BOTH, LEXICAL), ranked);
    }

    @Test
    public void ranksByMeaningOnlyTheNearestEntitiesTheFilterKeeps() {
        when(embeddingClient.embedQuery("pizza")).thenReturn(Optional.of(VECTOR));
        when(knnSearcher.findNearest(VECTOR, "", null, List.of(), 50)).thenReturn(List.of(NEAREST, BOTH));
        when(exactRanker.putExactMatchesFirst("pizza", List.of(BOTH, LEXICAL))).thenReturn(List.of(BOTH, LEXICAL));

        List<NodeRef> ranked = service(true, ELASTICSEARCH).rankByMeaning(new HybridSearchQuery("pizza", List.of(LEXICAL), null),
                nearest -> List.of(BOTH));

        assertEquals(List.of(BOTH, LEXICAL), ranked);
    }

    @Test
    public void keepsTheLexicalRankingWhenTheKnnSearchFails() {
        when(embeddingClient.embedQuery("pizza")).thenReturn(Optional.of(VECTOR));
        when(knnSearcher.findNearest(VECTOR, "", null, List.of(), 50)).thenThrow(new IllegalStateException("Field 'emb' is not knn_vector type"));
        when(exactRanker.putExactMatchesFirst("pizza", List.of(LEXICAL))).thenReturn(List.of(LEXICAL));

        assertEquals(List.of(LEXICAL), service(true, ELASTICSEARCH).rank(new HybridSearchQuery("pizza", List.of(LEXICAL), null)));
    }

    @Test
    public void parsesTheSearchModes() {
        assertEquals(SearchMode.AUTO, SearchMode.parse(null));
        assertEquals(SearchMode.SEMANTIC, SearchMode.parse(" Semantic "));
        assertThrows(IllegalArgumentException.class, () -> SearchMode.parse("vector"));
    }

    private HybridEntitySearchService service(boolean enabled, String subsystem) {
        return new HybridEntitySearchService(new HybridSearchSettings(enabled, 50, 60, CODES), new SearchIndexerSettings(subsystem, "", "", ""),
                embeddingClient, knnSearcher, exactRanker);
    }
}
