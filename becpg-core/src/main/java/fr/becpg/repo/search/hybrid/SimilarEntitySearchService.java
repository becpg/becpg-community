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
import java.util.List;
import java.util.function.Predicate;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.PermissionService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

/**
 * Finds the entities that resemble an entity, by the vectors the beCPG search indexer stored for them: no embedding
 * model is called, the vector of the seed entity is read from the index. The seed entity, and by default its copies and
 * branches, are left out: they resemble it by construction.
 */
@Service("similarEntitySearchService")
public class SimilarEntitySearchService {

    private static final Log logger = LogFactory.getLog(SimilarEntitySearchService.class);

    /** Candidates asked per result, room for the copies left out. */
    static final int CANDIDATES_PER_RESULT = 3;

    /** Upper bound of the k-NN candidates. */
    static final int MAX_CANDIDATES = 1000;

    private final KnnEntitySearcher knnSearcher;
    private final CopyFamilyResolver copyFamilyResolver;
    private final PermissionService permissionService;

    /**
     * Creates the service.
     *
     * @param knnSearcher runs the k-NN search from the seed vector
     * @param copyFamilyResolver tells the copies and branches of the seed entity
     * @param permissionService verifies that the caller can read the seed entity
     */
    @Autowired
    public SimilarEntitySearchService(KnnEntitySearcher knnSearcher, CopyFamilyResolver copyFamilyResolver,
            @Qualifier("permissionService") PermissionService permissionService) {
        this.knnSearcher = knnSearcher;
        this.copyFamilyResolver = copyFamilyResolver;
        this.permissionService = permissionService;
    }

    /**
     * Finds the entities that resemble an entity.
     *
     * @param query the seed entity, the type and aspects compared, the maximum number of results
     * @return the entities readable by the user, most similar first; empty when the caller cannot read the seed entity,
     *         the seed entity has no stored vector or the index cannot answer a k-NN search
     */
    public List<NodeRef> findSimilar(SimilarEntityQuery query) {
        if ((query.maxResults() <= 0) || (permissionService.hasReadPermission(query.seed()) != AccessStatus.ALLOWED)) {
            return List.of();
        }
        List<NodeRef> nearest = nearestTo(query);
        Predicate<NodeRef> kept = keptFilter(query);
        List<NodeRef> similar = new ArrayList<>();
        for (NodeRef entity : nearest) {
            if (similar.size() >= query.maxResults()) {
                break;
            }
            if (kept.test(entity)) {
                similar.add(entity);
            }
        }
        if (logger.isDebugEnabled()) {
            logger.debug("Similar entities of " + query.seed() + ": " + similar.size() + " kept among " + nearest.size() + " nearest");
        }
        return similar;
    }

    private List<NodeRef> nearestTo(SimilarEntityQuery query) {
        try {
            return knnSearcher.findNearestTo(query.seed(), query.type(), query.aspects(), candidates(query.maxResults()));
        } catch (RuntimeException e) {
            // An index whose vectors were enabled but not written yet has no knn_vector mapping
            logger.warn("k-NN search of the entities similar to " + query.seed() + " failed: " + e.getMessage());
            return List.of();
        }
    }

    static int candidates(int maxResults) {
        if (maxResults <= 0) {
            return 1;
        }
        return (int) Math.min(MAX_CANDIDATES, ((long) maxResults * CANDIDATES_PER_RESULT) + 1L);
    }

    private Predicate<NodeRef> keptFilter(SimilarEntityQuery query) {
        Predicate<NodeRef> notSeed = entity -> !entity.equals(query.seed());
        if (query.includeCopies()) {
            return notSeed;
        }
        NodeRef seedRoot = copyFamilyResolver.rootOf(query.seed());
        return notSeed.and(entity -> !seedRoot.equals(copyFamilyResolver.rootOf(entity)));
    }
}
