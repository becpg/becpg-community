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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.junit.Test;

/**
 * Unit tests of the exact identifier ranking.
 */
public class ExactIdentifierRankerTest {

    private static final String BECPG_URI = "http://www.bcpg.fr/model/becpg/1.0";
    private static final QName CODE = QName.createQName(BECPG_URI, "code");
    private static final QName ERP_CODE = QName.createQName(BECPG_URI, "erpCode");
    private static final NodeRef FIRST = new NodeRef("workspace://SpacesStore/first");
    private static final NodeRef SECOND = new NodeRef("workspace://SpacesStore/second");
    private static final NodeRef THIRD = new NodeRef("workspace://SpacesStore/third");

    @Test
    public void entitiesWhoseIdentifierEqualsTheTextComeFirstInTheirOrder() {
        NodeService nodeService = mock(NodeService.class);
        NamespaceService namespaceService = mock(NamespaceService.class);
        when(namespaceService.getNamespaceURI("bcpg")).thenReturn(BECPG_URI);
        when(nodeService.getProperty(SECOND, ERP_CODE)).thenReturn(" pf-12 ");
        when(nodeService.getProperty(THIRD, CODE)).thenReturn("PF-12");
        when(nodeService.getProperty(FIRST, CODE)).thenReturn("PF-1");
        ExactIdentifierRanker ranker = new ExactIdentifierRanker(nodeService, namespaceService,
                new HybridSearchSettings(true, 50, 60, "bcpg:code, bcpg:erpCode"));

        assertEquals(List.of(SECOND, THIRD, FIRST), ranker.putExactMatchesFirst("PF-12", List.of(FIRST, SECOND, THIRD)));
    }
}
