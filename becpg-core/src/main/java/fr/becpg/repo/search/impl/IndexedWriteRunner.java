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

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.alfresco.repo.transaction.RetryingTransactionHelper.RetryingTransactionCallback;
import org.alfresco.service.transaction.TransactionService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.becpg.common.BeCPGException;
import fr.becpg.repo.search.IndexWaitStatus;
import fr.becpg.repo.search.IndexedWrite;
import fr.becpg.repo.search.SearchIndexService;

/**
 * Runs a write and, when the caller asks for it ({@code waitForIndex}), returns only once the write is searchable.
 *
 * <p>Waiting needs the commit time of the write, known once it is committed: the write then runs in a transaction of
 * its own, the id of that transaction is kept before the commit, its commit time read after it, and the beCPG search
 * indexer is awaited for it ({@link SearchIndexService#awaitIndexed(long, Duration)}). A write that does not ask to
 * wait, or any write when the search subsystem cannot tell when a commit is searchable (Solr, no indexer URL), runs in
 * the transaction of the caller, as before.</p>
 *
 * <p>Thread-safe: the runner holds no mutable state.</p>
 */
@Service("indexedWriteRunner")
public class IndexedWriteRunner {

    private static final Log logger = LogFactory.getLog(IndexedWriteRunner.class);

    private final TransactionService transactionService;

    private final SearchIndexService searchIndexService;

    private final SearchIndexerSettings searchIndexerSettings;

    private final LatestCommitTimeReader commitTimeReader;

    /**
     * Creates the runner.
     *
     * @param transactionService runs the write in its own transaction
     * @param searchIndexService awaits the indexer
     * @param searchIndexerSettings tells whether the indexer can be awaited
     * @param commitTimeReader reads the id and the commit time of the write transaction
     */
    @Autowired
    public IndexedWriteRunner(@Qualifier("TransactionService") TransactionService transactionService, SearchIndexService searchIndexService,
            SearchIndexerSettings searchIndexerSettings, LatestCommitTimeReader commitTimeReader) {
        this.transactionService = transactionService;
        this.searchIndexService = searchIndexService;
        this.searchIndexerSettings = searchIndexerSettings;
        this.commitTimeReader = commitTimeReader;
    }

    /**
     * Runs a write.
     *
     * @param <T> the type of the write result
     * @param write the write, which may run more than once when its own transaction is retried
     * @param waitForIndex whether to return only once the write is searchable
     * @param timeout how long to wait for the index at most
     * @return the write result, with the index status when the caller asked to wait
     */
    public <T> IndexedWrite<T> write(RetryingTransactionCallback<T> write, boolean waitForIndex, Duration timeout) {
        if (!waitForIndex) {
            return IndexedWrite.notAwaited(runInCallerTransaction(write));
        }
        if (!searchIndexerSettings.isIndexerAvailable()) {
            return IndexedWrite.awaited(runInCallerTransaction(write), IndexWaitStatus.NOT_SUPPORTED);
        }
        AtomicReference<Optional<Long>> transactionId = new AtomicReference<>(Optional.empty());
        T result = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
            T written = write.execute();
            transactionId.set(commitTimeReader.readCurrentTransactionId());
            return written;
        }, false, true);
        return IndexedWrite.awaited(result, awaitTransaction(transactionId.get(), timeout));
    }

    private <T> T runInCallerTransaction(RetryingTransactionCallback<T> write) {
        return transactionService.getRetryingTransactionHelper().doInTransaction(write, false, false);
    }

    /**
     * Waits for the indexer to index a committed transaction.
     *
     * @param transactionId the transaction, empty when it wrote nothing
     * @param timeout how long to wait at most
     * @return the index status of the transaction
     */
    IndexWaitStatus awaitTransaction(Optional<Long> transactionId, Duration timeout) {
        Optional<Long> commitTime = transactionId.flatMap(commitTimeReader::readCommitTime);
        if (commitTime.isEmpty()) {
            return IndexWaitStatus.INDEXED;
        }
        try {
            return searchIndexService.awaitIndexed(commitTime.get(), timeout) ? IndexWaitStatus.INDEXED : IndexWaitStatus.NOT_SUPPORTED;
        } catch (BeCPGException e) {
            logger.warn("The write committed at " + commitTime.get() + " may not be searchable yet: " + e.getMessage());
            return IndexWaitStatus.NOT_INDEXED;
        }
    }
}
