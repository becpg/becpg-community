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
package fr.becpg.repo.search.impl;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Configuration of the beCPG search indexer, read from the global properties.
 *
 * @param subsystemName the search subsystem in use ({@code index.subsystem.name})
 * @param indexerUrl the base URL of the beCPG search indexer ({@code becpg.search.indexer.url}), empty when there is none
 * @param indexerSecret the shared secret sent to the indexer ({@code becpg.search.indexer.secret}), empty when there is none
 */
@Component("searchIndexerSettings")
public record SearchIndexerSettings(
        @Value("${index.subsystem.name:solr6}") String subsystemName,
        @Value("${becpg.search.indexer.url:}") String indexerUrl,
        @Value("${becpg.search.indexer.secret:}") String indexerSecret) {

    private static final String ELASTICSEARCH_SUBSYSTEM = "elasticsearch";

    private static final String TRAILING_SLASHES = "/+$";

    /**
     * Tells whether the indexer can be asked: the Elasticsearch subsystem is active and the indexer URL is set.
     *
     * @return {@code true} when the indexer can be asked
     */
    public boolean isIndexerAvailable() {
        return isElasticsearchSubsystem() && !trimmed(indexerUrl).isEmpty();
    }

    /**
     * Tells whether the Elasticsearch (OpenSearch) search subsystem is the active one.
     *
     * @return {@code true} when {@code index.subsystem.name} is {@code elasticsearch}
     */
    public boolean isElasticsearchSubsystem() {
        return ELASTICSEARCH_SUBSYSTEM.equalsIgnoreCase(trimmed(subsystemName));
    }

    /**
     * Tells whether a secret has to be sent to the indexer.
     *
     * @return {@code true} when a secret is configured
     */
    public boolean hasSecret() {
        return !trimmed(indexerSecret).isEmpty();
    }

    /**
     * Gives the indexer base URL without its trailing slashes.
     *
     * @return the base URL, empty when there is none
     */
    public String indexerBaseUrl() {
        return trimmed(indexerUrl).replaceAll(TRAILING_SLASHES, "");
    }

    /**
     * Describes the settings without the secret, so they can be logged safely.
     *
     * @return the subsystem name, the indexer URL and whether a secret is set
     */
    @Override
    public String toString() {
        return "SearchIndexerSettings[subsystemName=" + subsystemName + ", indexerUrl=" + indexerUrl + ", secret=" + (hasSecret() ? "***" : "none") + "]";
    }

    private static String trimmed(String value) {
        return value != null ? value.trim() : "";
    }
}
