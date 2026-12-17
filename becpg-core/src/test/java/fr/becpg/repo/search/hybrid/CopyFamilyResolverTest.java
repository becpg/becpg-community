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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.AssociationRef;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.QName;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.model.BeCPGModel;

public class CopyFamilyResolverTest {

    private static final NodeRef ROOT = new NodeRef("workspace://SpacesStore/root");
    private static final NodeRef COPY = new NodeRef("workspace://SpacesStore/copy");
    private static final NodeRef BRANCH_OF_COPY = new NodeRef("workspace://SpacesStore/branch");

    private final NodeService nodeService = mock(NodeService.class);
    private final List<AssociationRef> links = new ArrayList<>();
    private final CopyFamilyResolver resolver = new CopyFamilyResolver(nodeService);

    @Before
    public void answerTheLinks() {
        when(nodeService.exists(any(NodeRef.class))).thenReturn(true);
        when(nodeService.getTargetAssocs(any(NodeRef.class), any(QName.class))).thenAnswer(invocation -> linksFrom(invocation.getArgument(0),
                invocation.getArgument(1)));
    }

    @Test
    public void anEntityThatIsNeitherACopyNorABranchIsItsOwnRoot() {
        assertEquals(ROOT, resolver.rootOf(ROOT));
    }

    @Test
    public void theRootOfABranchOfACopyIsTheOriginalEntity() {
        links.add(new AssociationRef(BRANCH_OF_COPY, BeCPGModel.ASSOC_BRANCH_FROM_ENTITY, COPY));
        links.add(new AssociationRef(COPY, ContentModel.ASSOC_ORIGINAL, ROOT));

        assertEquals(ROOT, resolver.rootOf(BRANCH_OF_COPY));
    }

    @Test
    public void aCycleOfCopiesStopsTheWalk() {
        links.add(new AssociationRef(ROOT, ContentModel.ASSOC_ORIGINAL, COPY));
        links.add(new AssociationRef(COPY, ContentModel.ASSOC_ORIGINAL, ROOT));

        assertEquals(ROOT, resolver.rootOf(ROOT));
    }

    private List<AssociationRef> linksFrom(NodeRef source, QName association) {
        List<AssociationRef> ret = new ArrayList<>();
        for (AssociationRef link : links) {
            if (link.getSourceRef().equals(source) && link.getTypeQName().equals(association)) {
                ret.add(link);
            }
        }
        return ret;
    }
}
