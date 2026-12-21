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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.namespace.QName;
import org.junit.Before;
import org.junit.Test;

public class SimilarEntitySearchServiceTest {

    private static final QName RAW_MATERIAL = QName.createQName("http://www.bcpg.fr/model/becpg/1.0", "rawMaterial");
    private static final NodeRef SEED = new NodeRef("workspace://SpacesStore/seed");
    private static final NodeRef COPY = new NodeRef("workspace://SpacesStore/copy");
    private static final NodeRef LOOKALIKE_A = new NodeRef("workspace://SpacesStore/a");
    private static final NodeRef LOOKALIKE_B = new NodeRef("workspace://SpacesStore/b");

    private final KnnEntitySearcher knnSearcher = mock(KnnEntitySearcher.class);
    private final CopyFamilyResolver copyFamilyResolver = mock(CopyFamilyResolver.class);
    private final PermissionService permissionService = mock(PermissionService.class);
    private final SimilarEntitySearchService service = new SimilarEntitySearchService(knnSearcher, copyFamilyResolver, permissionService);

    @Before
    public void givenTheNearestEntities() {
        when(permissionService.hasReadPermission(SEED)).thenReturn(AccessStatus.ALLOWED);
        when(knnSearcher.findNearestTo(any(NodeRef.class), any(), anyList(), anyInt())).thenReturn(List.of(SEED, COPY, LOOKALIKE_A, LOOKALIKE_B));
        when(copyFamilyResolver.rootOf(SEED)).thenReturn(SEED);
        when(copyFamilyResolver.rootOf(COPY)).thenReturn(SEED);
        when(copyFamilyResolver.rootOf(LOOKALIKE_A)).thenReturn(LOOKALIKE_A);
        when(copyFamilyResolver.rootOf(LOOKALIKE_B)).thenReturn(LOOKALIKE_B);
    }

    @Test
    public void leavesOutTheSeedAndItsCopies() {
        assertEquals(List.of(LOOKALIKE_A, LOOKALIKE_B), service.findSimilar(new SimilarEntityQuery(SEED, RAW_MATERIAL, List.of(), 10, false)));
    }

    @Test
    public void keepsTheCopiesWhenAsked() {
        assertEquals(List.of(COPY, LOOKALIKE_A, LOOKALIKE_B), service.findSimilar(new SimilarEntityQuery(SEED, RAW_MATERIAL, List.of(), 10, true)));
    }

    @Test
    public void stopsAtTheMaximumNumberOfResults() {
        assertEquals(List.of(LOOKALIKE_A), service.findSimilar(new SimilarEntityQuery(SEED, RAW_MATERIAL, List.of(), 1, false)));
    }

    @Test
    public void asksForMoreCandidatesThanResultsOnTheGivenTypeAndAspects() {
        service.findSimilar(new SimilarEntityQuery(SEED, RAW_MATERIAL, List.of("composition"), 10, false));

        verify(knnSearcher).findNearestTo(SEED, RAW_MATERIAL, List.of("composition"), 31);
    }

    @Test
    public void boundsTheCandidates() {
        assertEquals(SimilarEntitySearchService.MAX_CANDIDATES, SimilarEntitySearchService.candidates(5000));
    }

    @Test
    public void findsNothingWhenTheKnnSearchFails() {
        when(knnSearcher.findNearestTo(any(NodeRef.class), any(), anyList(), anyInt())).thenThrow(new IllegalStateException("Field 'emb' is not knn_vector type"));

        assertEquals(List.of(), service.findSimilar(new SimilarEntityQuery(SEED, RAW_MATERIAL, List.of(), 10, false)));
    }

    @Test
    public void findsNothingWhenCallerCannotReadTheSeed() {
        when(permissionService.hasReadPermission(SEED)).thenReturn(AccessStatus.DENIED);

        assertEquals(List.of(), service.findSimilar(new SimilarEntityQuery(SEED, RAW_MATERIAL, List.of(), 10, false)));
    }
}
