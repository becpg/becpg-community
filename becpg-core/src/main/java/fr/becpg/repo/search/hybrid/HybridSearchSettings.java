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
import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Settings of the hybrid AI search, read from the global properties. Off by default: without
 * {@code becpg.search.hybrid.enabled=true} the AI search sends exactly the same request as before.
 *
 * @param enabled whether the AI search fuses a k-NN search with the lexical one ({@code becpg.search.hybrid.enabled})
 * @param k the number of nearest neighbours read, also the depth of the lexical ranking ({@code becpg.search.hybrid.k})
 * @param rankConstant the rank constant of the reciprocal rank fusion ({@code becpg.search.hybrid.rank-constant})
 * @param exactMatchFields the identifiers whose exact match comes first, comma separated
 *            ({@code becpg.search.hybrid.exact-match-fields})
 */
@Component("hybridSearchSettings")
public record HybridSearchSettings(
        @Value("${becpg.search.hybrid.enabled:false}") boolean enabled,
        @Value("${becpg.search.hybrid.k:50}") int k,
        @Value("${becpg.search.hybrid.rank-constant:60}") int rankConstant,
        @Value("${becpg.search.hybrid.exact-match-fields:bcpg:code,bcpg:erpCode,bcpg:eanCode}") String exactMatchFields) {

    private static final String FIELD_SEPARATOR = ",";

    /**
     * Gives the identifiers whose exact match comes first.
     *
     * @return the prefixed property names, without blanks
     */
    public List<String> exactMatchFieldNames() {
        List<String> names = new ArrayList<>();
        if (exactMatchFields != null) {
            for (String name : Arrays.asList(exactMatchFields.split(FIELD_SEPARATOR))) {
                if (!name.isBlank()) {
                    names.add(name.trim());
                }
            }
        }
        return names;
    }
}
