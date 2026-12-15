package fr.becpg.repo.search.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Optional;

import org.alfresco.repo.transaction.RetryingTransactionHelper;
import org.alfresco.repo.transaction.RetryingTransactionHelper.RetryingTransactionCallback;
import org.alfresco.service.transaction.TransactionService;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.common.BeCPGException;
import fr.becpg.repo.search.IndexWaitStatus;
import fr.becpg.repo.search.IndexedWrite;
import fr.becpg.repo.search.SearchIndexService;

/**
 * Unit tests of the writes waiting for the search index.
 */
public class IndexedWriteRunnerTest {

    private static final String RESULT = "written";
    private static final long TRANSACTION_ID = 7L;
    private static final long COMMIT_TIME = 1_700_000_000_000L;
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final TransactionService transactionService = mock(TransactionService.class);
    private final RetryingTransactionHelper transactionHelper = mock(RetryingTransactionHelper.class);
    private final SearchIndexService searchIndexService = mock(SearchIndexService.class);
    private final SearchIndexerSettings settings = mock(SearchIndexerSettings.class);
    private final LatestCommitTimeReader commitTimeReader = mock(LatestCommitTimeReader.class);
    private final IndexedWriteRunner runner = new IndexedWriteRunner(transactionService, searchIndexService, settings, commitTimeReader);
    private final RetryingTransactionCallback<String> write = () -> RESULT;

    @Before
    @SuppressWarnings("unchecked")
    public void setUp() {
        when(transactionService.getRetryingTransactionHelper()).thenReturn(transactionHelper);
        when(transactionHelper.doInTransaction(any(RetryingTransactionCallback.class), anyBoolean(), anyBoolean()))
                .thenAnswer(invocation -> ((RetryingTransactionCallback<Object>) invocation.getArgument(0)).execute());
        when(commitTimeReader.readCurrentTransactionId()).thenReturn(Optional.of(TRANSACTION_ID));
        when(commitTimeReader.readCommitTime(TRANSACTION_ID)).thenReturn(Optional.of(COMMIT_TIME));
    }

    @Test
    public void aWriteThatDoesNotWaitRunsInTheCallerTransaction() {
        IndexedWrite<String> written = runner.write(write, false, TIMEOUT);

        assertEquals(RESULT, written.result());
        assertTrue(written.indexStatus().isEmpty());
        verify(transactionHelper).doInTransaction(any(), eq(false), eq(false));
    }

    @Test
    public void onSolrNothingIsAwaited() {
        IndexedWrite<String> written = runner.write(write, true, TIMEOUT);

        assertEquals(Optional.of(IndexWaitStatus.NOT_SUPPORTED), written.indexStatus());
        verify(searchIndexService, never()).awaitIndexed(anyLong(), any());
    }

    @Test
    public void onTheIndexerTheCommitTimeOfTheWriteIsAwaitedAfterItsOwnTransaction() {
        when(settings.isIndexerAvailable()).thenReturn(true);
        when(searchIndexService.awaitIndexed(COMMIT_TIME, TIMEOUT)).thenReturn(true);

        IndexedWrite<String> written = runner.write(write, true, TIMEOUT);

        assertEquals(Optional.of(IndexWaitStatus.INDEXED), written.indexStatus());
        verify(transactionHelper).doInTransaction(any(), eq(false), eq(true));
    }

    @Test
    public void anIndexerTimeoutIsReportedNotThrown() {
        when(settings.isIndexerAvailable()).thenReturn(true);
        when(searchIndexService.awaitIndexed(COMMIT_TIME, TIMEOUT)).thenThrow(new BeCPGException("timeout"));

        IndexedWrite<String> written = runner.write(write, true, TIMEOUT);

        assertEquals(RESULT, written.result());
        assertEquals(Optional.of(IndexWaitStatus.NOT_INDEXED), written.indexStatus());
    }

    @Test
    public void aWriteThatChangedNothingIsSearchableAtOnce() {
        when(settings.isIndexerAvailable()).thenReturn(true);
        when(commitTimeReader.readCurrentTransactionId()).thenReturn(Optional.empty());

        IndexedWrite<String> written = runner.write(write, true, TIMEOUT);

        assertEquals(Optional.of(IndexWaitStatus.INDEXED), written.indexStatus());
        verify(searchIndexService, never()).awaitIndexed(anyLong(), any());
    }
}
