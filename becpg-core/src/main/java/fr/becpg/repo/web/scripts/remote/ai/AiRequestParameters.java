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
package fr.becpg.repo.web.scripts.remote.ai;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.alfresco.service.namespace.NamespacePrefixResolver;
import org.alfresco.service.namespace.QName;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptException;

/**
 * Parses the parameters shared by the AI search webscripts: projected {@code fields}, embedding {@code aspects} and
 * entity {@code type}.
 */
final class AiRequestParameters {

    /** Hard cap on the number of projected fields, to keep the per-hit cost bounded. */
    static final int MAX_PROJECTION_FIELDS = 20;

    private static final String LIST_SEPARATOR = ",";

    private AiRequestParameters() {
    }

    /**
     * Parses a comma-separated {@code fields} parameter into a bounded set of property names. Unknown prefixes and
     * malformed names are skipped, to keep the search resilient.
     *
     * @param fields the parameter value, may be null
     * @param namespaces resolves the prefixes
     * @return the fields, at most {@link #MAX_PROJECTION_FIELDS}
     */
    static Set<QName> fields(String fields, NamespacePrefixResolver namespaces) {
        Set<QName> ret = new LinkedHashSet<>();
        for (String field : names(fields)) {
            try {
                ret.add(QName.createQName(field, namespaces));
            } catch (RuntimeException e) {
                continue;
            }
            if (ret.size() >= MAX_PROJECTION_FIELDS) {
                break;
            }
        }
        return ret;
    }

    /**
     * @param aspects a comma-separated {@code aspects} parameter, may be null
     * @return the embedding aspect names, empty for the whole entity
     */
    static List<String> aspects(String aspects) {
        return names(aspects);
    }

    /**
     * Parses the {@code type} parameter.
     *
     * @param type the parameter value, may be null
     * @param namespaces resolves the prefix
     * @return the type, empty when the parameter is absent
     * @throws WebScriptException 400 when the type cannot be resolved
     */
    static Optional<QName> type(String type, NamespacePrefixResolver namespaces) {
        if ((type == null) || type.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(QName.createQName(type.strip(), namespaces));
        } catch (RuntimeException e) {
            throw new WebScriptException(Status.STATUS_BAD_REQUEST, "Unknown type " + type);
        }
    }

    private static List<String> names(String value) {
        List<String> names = new ArrayList<>();
        if ((value == null) || value.isBlank()) {
            return names;
        }
        for (String name : value.split(LIST_SEPARATOR)) {
            if (!name.isBlank()) {
                names.add(name.strip());
            }
        }
        return names;
    }
}
