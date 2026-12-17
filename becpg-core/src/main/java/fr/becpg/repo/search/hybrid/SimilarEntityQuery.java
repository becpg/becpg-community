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
 * A search of the entities that resemble an entity.
 *
 * @param seed the entity the results must resemble
 * @param type the type of the results, {@code null} for every entity type
 * @param aspects the embedding aspects compared, empty for the whole entity
 * @param maxResults the maximum number of results
 * @param includeCopies whether the copies and branches of the seed entity are kept
 */
public record SimilarEntityQuery(NodeRef seed, QName type, List<String> aspects, int maxResults, boolean includeCopies) {

    /**
     * Copies the aspects so that the query cannot change once built.
     *
     * @param seed the entity the results must resemble
     * @param type the type of the results, {@code null} for every entity type
     * @param aspects the embedding aspects compared, empty for the whole entity
     * @param maxResults the maximum number of results
     * @param includeCopies whether the copies and branches of the seed entity are kept
     */
    public SimilarEntityQuery {
        aspects = List.copyOf(aspects);
    }
}
