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
package fr.becpg.repo.search;

import java.util.List;
import java.util.Map;

import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch._types.aggregations.Aggregate;

/**
 * Receives what an OpenSearch response carries beyond the node references: the beCPG aggregations and the sort values
 * of the last hit, from which the next search_after page starts.
 */
@FunctionalInterface
public interface BeCPGSearchResponseSink {

    /** A sink that ignores the response. */
    BeCPGSearchResponseSink NONE = (aggregations, lastSortValues) -> {
    };

    /**
     * Receives the response of a search.
     *
     * @param aggregations the beCPG aggregations, by name without their prefix
     * @param lastSortValues the sort values of the last hit, empty when there is no hit
     */
    void accept(Map<String, Aggregate> aggregations, List<FieldValue> lastSortValues);
}
