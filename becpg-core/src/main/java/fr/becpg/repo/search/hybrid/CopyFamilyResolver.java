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

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.security.permissions.AccessDeniedException;
import org.alfresco.service.cmr.repository.AssociationRef;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.QName;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;

/**
 * Tells the copies and branches of an entity apart from the entities that only resemble it: the entities of a family
 * share the root reached by going up their {@code cm:original} (copy) and {@code bcpg:branchFromEntity} (branch)
 * associations. Their vectors are nearly identical, so a search of similar entities leaves them out.
 */
@Service("copyFamilyResolver")
public class CopyFamilyResolver {

    /** Bounds the walk up a chain of copies, and stops it on a cycle. */
    static final int MAX_DEPTH = 10;

    private static final List<QName> SOURCE_ASSOCIATIONS = List.of(ContentModel.ASSOC_ORIGINAL, BeCPGModel.ASSOC_BRANCH_FROM_ENTITY);

    private final NodeService nodeService;

    /**
     * Creates the resolver.
     *
     * @param nodeService reads the copy and branch associations
     */
    public CopyFamilyResolver(@Qualifier("nodeService") NodeService nodeService) {
        this.nodeService = nodeService;
    }

    /**
     * Finds the root of the family of an entity: the entity it was copied or branched from, recursively.
     *
     * @param entity the entity
     * @return the root, the entity itself when it is neither a copy nor a branch
     */
    public NodeRef rootOf(NodeRef entity) {
        Set<NodeRef> visited = new HashSet<>();
        NodeRef current = entity;
        while (visited.add(current) && (visited.size() <= MAX_DEPTH)) {
            Optional<NodeRef> source = sourceOf(current);
            if (source.isEmpty()) {
                return current;
            }
            current = source.get();
        }
        return current;
    }

    private Optional<NodeRef> sourceOf(NodeRef entity) {
        try {
            for (QName association : SOURCE_ASSOCIATIONS) {
                for (AssociationRef source : nodeService.getTargetAssocs(entity, association)) {
                    if (nodeService.exists(source.getTargetRef())) {
                        return Optional.of(source.getTargetRef());
                    }
                }
            }
        } catch (AccessDeniedException e) {
            return Optional.empty();
        }
        return Optional.empty();
    }
}
