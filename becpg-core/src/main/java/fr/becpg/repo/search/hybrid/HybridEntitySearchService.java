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

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;

import org.alfresco.service.cmr.repository.NodeRef;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import fr.becpg.repo.search.impl.SearchIndexerSettings;

/**
 * Hybrid AI search: fuses the lexical ranking with a k-NN ranking on the entity vectors, then puts the exact identifier
 * matches first.
 *
 * <p>The fusion is a reciprocal rank fusion computed here, over two requests, rather than the OpenSearch {@code hybrid}
 * query: that query needs the neural-search plugin, a search pipeline created on the cluster and the
 * {@code search_pipeline} parameter on the request, must be the top-level query (so the permission, alive and tenant
 * filters the Alfresco subsystem wraps around every query would have to be copied into each sub-query), and its RRF
 * processor only exists from OpenSearch 2.19. Two requests through the subsystem keep every security filter it builds,
 * work with the k-NN plugin alone, and cost one more round trip on a search limited to a few dozen hits.</p>
 *
 * <p>Off by default ({@code becpg.search.hybrid.enabled}) and only with the Elasticsearch subsystem. When becpg-ai gives
 * no vector, the lexical ranking is returned unchanged.</p>
 */
@Service("hybridEntitySearchService")
public class HybridEntitySearchService {

    private static final Log logger = LogFactory.getLog(HybridEntitySearchService.class);

    private static final String AFTS_FIELD_SEPARATOR = ":";
    private static final String AFTS_TYPE = "TYPE";

    private final HybridSearchSettings settings;
    private final SearchIndexerSettings searchIndexerSettings;
    private final QueryEmbeddingClient embeddingClient;
    private final KnnEntitySearcher knnSearcher;
    private final ExactIdentifierRanker exactRanker;

    /**
     * Creates the service.
     *
     * @param settings the hybrid search settings
     * @param searchIndexerSettings tells whether the Elasticsearch subsystem is active
     * @param embeddingClient computes the query vector
     * @param knnSearcher finds the nearest entities
     * @param exactRanker puts the exact identifier matches first
     */
    @Autowired
    public HybridEntitySearchService(HybridSearchSettings settings, SearchIndexerSettings searchIndexerSettings,
            QueryEmbeddingClient embeddingClient, KnnEntitySearcher knnSearcher, ExactIdentifierRanker exactRanker) {
        this.settings = settings;
        this.searchIndexerSettings = searchIndexerSettings;
        this.embeddingClient = embeddingClient;
        this.knnSearcher = knnSearcher;
        this.exactRanker = exactRanker;
    }

    /**
     * Tells whether a search text is answered by the hybrid search: the feature is on, the Elasticsearch subsystem is
     * active and the text is plain text, without AFTS field or type syntax.
     *
     * @param text the search text, may be {@code null}
     * @return {@code true} when the hybrid search applies
     */
    public boolean appliesTo(String text) {
        return isAvailable() && (text != null) && !text.isBlank() && !text.contains(AFTS_FIELD_SEPARATOR)
                && !text.toUpperCase().contains(AFTS_TYPE);
    }

    /**
     * @return whether the k-NN search can run: the feature is on and the Elasticsearch subsystem is active
     */
    public boolean isAvailable() {
        return settings.enabled() && searchIndexerSettings.isElasticsearchSubsystem();
    }

    /**
     * Gives the depth of the lexical ranking to fuse.
     *
     * @param pageSize the number of results asked
     * @return the number of lexical hits to read
     */
    public int lexicalDepth(int pageSize) {
        return Math.max(pageSize, settings.k());
    }

    /**
     * Ranks the entities of a plain text search.
     *
     * @param query the search text and its lexical result
     * @return the fused ranking, exact identifier matches first
     */
    public List<NodeRef> rank(HybridSearchQuery query) {
        return rank(query, UnaryOperator.identity());
    }

    /**
     * Ranks the entities of a plain text search whose other criteria the nearest entities must also match.
     *
     * @param query the search text and its lexical result
     * @param nearestFilter keeps, in their order, the nearest entities matching the other criteria of the search
     * @return the fused ranking, exact identifier matches first
     */
    public List<NodeRef> rank(HybridSearchQuery query, UnaryOperator<List<NodeRef>> nearestFilter) {
        Optional<float[]> vector = embeddingClient.embedQuery(query.text());
        if (vector.isEmpty()) {
            return query.lexicalHits();
        }
        List<NodeRef> nearest = nearest(query, vector.get(), nearestFilter);
        List<NodeRef> fused = ReciprocalRankFusion.fuse(List.of(query.lexicalHits(), nearest), settings.rankConstant());
        if (logger.isDebugEnabled()) {
            logger.debug("Hybrid search: " + query.lexicalHits().size() + " lexical and " + nearest.size() + " k-NN hits fused into "
                    + fused.size());
        }
        return exactRanker.putExactMatchesFirst(query.text(), fused);
    }

    /**
     * Ranks the entities of a plain text search by their distance to the text only: for a search by meaning, where the
     * words of the text are not expected in the entities (another language, a description of an effect).
     *
     * @param query the search text, its path and type; its lexical hits are the answer when no query vector is available
     * @return the exact identifier matches, then the nearest entities, then the other lexical hits; the lexical hits
     *         without query vector
     */
    public List<NodeRef> rankByMeaning(HybridSearchQuery query) {
        return rankByMeaning(query, UnaryOperator.identity());
    }

    /**
     * Ranks by meaning the entities of a plain text search whose other criteria the nearest entities must also match.
     *
     * @param query the search text, its path and type; its lexical hits are the answer when no query vector is available
     * @param nearestFilter keeps, in their order, the nearest entities matching the other criteria of the search
     * @return the exact identifier matches, then the nearest entities, then the other lexical hits
     */
    public List<NodeRef> rankByMeaning(HybridSearchQuery query, UnaryOperator<List<NodeRef>> nearestFilter) {
        Optional<float[]> vector = embeddingClient.embedQuery(query.text());
        if (vector.isEmpty()) {
            return query.lexicalHits();
        }
        Set<NodeRef> ranked = new LinkedHashSet<>(nearest(query, vector.get(), nearestFilter));
        ranked.addAll(query.lexicalHits());
        return exactRanker.putExactMatchesFirst(query.text(), new ArrayList<>(ranked));
    }

    private List<NodeRef> nearest(HybridSearchQuery query, float[] vector, UnaryOperator<List<NodeRef>> nearestFilter) {
        List<NodeRef> nearest;
        try {
            nearest = knnSearcher.findNearest(vector, query.path(), query.type(), query.aspects(), settings.k());
        } catch (RuntimeException e) {
            // An index whose vectors were enabled but not written yet has no knn_vector mapping: keep the lexical ranking
            logger.warn("k-NN search failed, the search keeps its lexical ranking: " + e.getMessage());
            return List.of();
        }
        return nearest.isEmpty() ? nearest : nearestFilter.apply(nearest);
    }
}
