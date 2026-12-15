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
package fr.becpg.repo.search.index;

/**
 * Closures the beCPG search indexer computes on an entity: keyword arrays of the node references the entity is related
 * to through several hops, so that a where-used or a collection query is a single term query.
 */
public enum IndexClosure {

    /** Every component used by the entity composition, at any level. */
    WUSED_COMPO("becpg_wused_compo"),

    /** Every packaging used by the entity, at any level. */
    WUSED_PACKAGING("becpg_wused_packaging"),

    /** Every resource used by the entity process, at any level. */
    WUSED_RESOURCE("becpg_wused_resource"),

    /** Every product collection listing the entity. */
    COLLECTIONS("becpg_collections"),

    /** Every specification the entity respects. */
    SPECS_RESPECTED("becpg_specs_respected"),

    /** Every specification the entity does not respect. */
    SPECS_NOT_RESPECTED("becpg_specs_not_respected");

    private final String field;

    IndexClosure(String field) {
        this.field = field;
    }

    /**
     * Gives the index field of the closure.
     *
     * @return the keyword field name
     */
    public String field() {
        return field;
    }
}
