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

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

/**
 * Puts first the entities whose identifier (code, ERP code, EAN by default) equals the search text, ignoring case and
 * surrounding blanks: someone typing a code wants that entity, whatever the similarity of its description says.
 */
@Service("exactIdentifierRanker")
public class ExactIdentifierRanker {

    private final NodeService nodeService;
    private final NamespaceService namespaceService;
    private final HybridSearchSettings settings;

    /**
     * Creates the ranker.
     *
     * @param nodeService reads the identifiers of the candidates
     * @param namespaceService resolves the configured property names
     * @param settings gives the identifier properties
     */
    @Autowired
    public ExactIdentifierRanker(@Qualifier("nodeService") NodeService nodeService,
            @Qualifier("namespaceService") NamespaceService namespaceService, HybridSearchSettings settings) {
        this.nodeService = nodeService;
        this.namespaceService = namespaceService;
        this.settings = settings;
    }

    /**
     * Moves the exact matches in front, keeping the order of both groups.
     *
     * @param text the search text
     * @param ranking the fused ranking
     * @return the same entities, exact matches first
     */
    public List<NodeRef> putExactMatchesFirst(String text, List<NodeRef> ranking) {
        String wanted = text.trim().toLowerCase(Locale.ROOT);
        List<QName> identifiers = identifierProperties();
        List<NodeRef> exact = new ArrayList<>();
        List<NodeRef> others = new ArrayList<>();
        for (NodeRef nodeRef : ranking) {
            (hasIdentifier(nodeRef, identifiers, wanted) ? exact : others).add(nodeRef);
        }
        exact.addAll(others);
        return exact;
    }

    private boolean hasIdentifier(NodeRef nodeRef, List<QName> identifiers, String wanted) {
        for (QName identifier : identifiers) {
            if (matches(nodeService.getProperty(nodeRef, identifier), wanted)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matches(Serializable value, String wanted) {
        if (value instanceof Collection<?> values) {
            return values.stream().anyMatch(element -> (element != null) && wanted.equals(element.toString().trim().toLowerCase(Locale.ROOT)));
        }
        return (value != null) && wanted.equals(value.toString().trim().toLowerCase(Locale.ROOT));
    }

    private List<QName> identifierProperties() {
        List<QName> properties = new ArrayList<>();
        for (String name : settings.exactMatchFieldNames()) {
            properties.add(QName.createQName(name, namespaceService));
        }
        return properties;
    }
}
