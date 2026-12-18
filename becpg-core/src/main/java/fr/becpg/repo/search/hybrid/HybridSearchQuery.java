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

import org.alfresco.service.cmr.repository.NodeRef;

import org.alfresco.service.namespace.QName;

/**
 * A plain text AI search and its lexical result.
 *
 * @param text the search text
 * @param lexicalHits the entities found by the lexical search, best first
 * @param path the path the entities must be in, empty for the whole repository
 * @param type the entity type the k-NN search is restricted to, {@code null} for every entity
 * @param aspects the embedding aspects the k-NN search compares, empty for the whole entity
 */
public record HybridSearchQuery(String text, List<NodeRef> lexicalHits, String path, QName type, List<String> aspects) {

    /**
     * Copies the hits and replaces a missing path by an empty one.
     *
     * @param text the search text
     * @param lexicalHits the entities found by the lexical search, best first
     * @param path the path the entities must be in, empty or {@code null} for the whole repository
     * @param type the entity type, {@code null} for every entity
     * @param aspects the embedding aspects, {@code null} or empty for the whole entity
     */
    public HybridSearchQuery {
        lexicalHits = List.copyOf(lexicalHits);
        path = (path == null) ? "" : path;
        aspects = (aspects == null) ? List.of() : List.copyOf(aspects);
    }

    /**
     * A search on the whole entity.
     *
     * @param text the search text
     * @param lexicalHits the entities found by the lexical search, best first
     * @param path the path the entities must be in
     * @param type the entity type, {@code null} for every entity
     */
    public HybridSearchQuery(String text, List<NodeRef> lexicalHits, String path, QName type) {
        this(text, lexicalHits, path, type, List.of());
    }

    /**
     * A search on every entity type.
     *
     * @param text the search text
     * @param lexicalHits the entities found by the lexical search, best first
     * @param path the path the entities must be in, empty or {@code null} for the whole repository
     */
    public HybridSearchQuery(String text, List<NodeRef> lexicalHits, String path) {
        this(text, lexicalHits, path, null, List.of());
    }
}
