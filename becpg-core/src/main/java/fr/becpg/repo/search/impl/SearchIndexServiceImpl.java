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

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Map;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import fr.becpg.common.BeCPGException;
import fr.becpg.repo.search.SearchIndexService;

/**
 * Asks the beCPG search indexer ({@code GET /becpg/api/v1/await}, or {@code /becpg/api/v1/instances/<id>/await} for a
 * multi-instance indexer) when a commit is searchable.
 *
 * <p>The indexer answers 200 once everything committed up to the given time is searchable and
 * 408 when its own wait runs out. Without the Elasticsearch subsystem or without an indexer URL
 * the service answers {@code false} so the caller can fall back on its own polling.</p>
 *
 * <p>Thread-safe: the service holds no mutable state.</p>
 */
@Service("searchIndexService")
public class SearchIndexServiceImpl implements SearchIndexService {

    private static final Log logger = LogFactory.getLog(SearchIndexServiceImpl.class);

    static final String SECRET_HEADER = "X-Becpg-Search-Secret";

    private static final String AWAIT_QUERY = "?commitTime=%d&timeoutMs=%d";

    /** Leaves the indexer time to answer 408 by itself before the HTTP request gives up. */
    private static final Duration REQUEST_GRACE = Duration.ofSeconds(10);

    private static final int HTTP_OK = 200;

    private static final int HTTP_REQUEST_TIMEOUT = 408;

    private final SearchIndexerSettings settings;

    private final SearchIndexerHttpClient httpClient;

    private final LatestCommitTimeReader latestCommitTimeReader;

    /**
     * Creates the service.
     *
     * @param settings the indexer configuration
     * @param httpClient the HTTP access to the indexer
     * @param latestCommitTimeReader reads the commit time of the latest transaction
     */
    @Autowired
    public SearchIndexServiceImpl(SearchIndexerSettings settings, SearchIndexerHttpClient httpClient, LatestCommitTimeReader latestCommitTimeReader) {
        this.settings = settings;
        this.httpClient = httpClient;
        this.latestCommitTimeReader = latestCommitTimeReader;
    }

    /** {@inheritDoc} */
    @Override
    public boolean awaitIndexed(long commitTimeMs, Duration timeout) {
        if (!settings.isIndexerAvailable()) {
            return false;
        }
        URI awaitUri = buildAwaitUri(commitTimeMs, timeout);
        int status = sendAwait(awaitUri, timeout);
        checkStatus(status, commitTimeMs, timeout);
        if (logger.isDebugEnabled()) {
            logger.debug("Search index caught up with commit time " + commitTimeMs);
        }
        return true;
    }

    /** {@inheritDoc} */
    @Override
    public boolean awaitLatestCommitIndexed(Duration timeout) {
        if (!settings.isIndexerAvailable()) {
            return false;
        }
        return awaitIndexed(latestCommitTimeReader.readLatestCommitTime(), timeout);
    }

    private URI buildAwaitUri(long commitTimeMs, Duration timeout) {
        return URI.create(settings.indexerBaseUrl() + settings.awaitPath() + String.format(AWAIT_QUERY, commitTimeMs, timeout.toMillis()));
    }

    private int sendAwait(URI awaitUri, Duration timeout) {
        try {
            return httpClient.get(awaitUri, secretHeaders(), timeout.plus(REQUEST_GRACE));
        } catch (IOException e) {
            throw new BeCPGException("Search indexer unreachable at " + settings.indexerBaseUrl() + ": " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BeCPGException("Interrupted while waiting for the search indexer", e);
        }
    }

    private Map<String, String> secretHeaders() {
        return settings.hasSecret() ? Map.of(SECRET_HEADER, settings.indexerSecret().trim()) : Map.of();
    }

    private void checkStatus(int status, long commitTimeMs, Duration timeout) {
        if (status == HTTP_REQUEST_TIMEOUT) {
            throw new BeCPGException("Search indexer did not index commit time " + commitTimeMs + " within " + timeout.toSeconds() + "s");
        }
        if (status != HTTP_OK) {
            throw new BeCPGException("Search indexer answered HTTP " + status + " when awaiting commit time " + commitTimeMs);
        }
    }
}
