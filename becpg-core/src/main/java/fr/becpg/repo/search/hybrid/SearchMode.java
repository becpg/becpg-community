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

import java.util.Locale;

/**
 * Ranking asked for an AI search ({@code mode} parameter of {@code /becpg/remote/ai/search}).
 */
public enum SearchMode {

    /** Hybrid when the hybrid search is enabled and the text is plain text, lexical otherwise (the default). */
    AUTO,
    /** Lexical ranking only. */
    LEXICAL,
    /** Lexical and k-NN rankings fused; lexical when the vectors are not available. */
    HYBRID,
    /** k-NN ranking only, exact identifier matches first; lexical when the vectors are not available. */
    SEMANTIC;

    /**
     * @param value the parameter value, case insensitive, {@code null} or blank for {@link #AUTO}
     * @return the mode
     * @throws IllegalArgumentException if the value names no mode
     */
    public static SearchMode parse(String value) {
        if ((value == null) || value.isBlank()) {
            return AUTO;
        }
        return valueOf(value.strip().toUpperCase(Locale.ROOT));
    }
}
