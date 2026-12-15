package fr.becpg.repo.search.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Map;

import org.junit.Test;

import fr.becpg.common.BeCPGException;

/**
 * Unit tests for {@link SearchIndexServiceImpl}.
 */
public class SearchIndexServiceImplTest {

    private static final String ELASTICSEARCH = "elasticsearch";

    private static final String SOLR = "solr6";

    private static final String INDEXER_URL = "http://indexer:8080/";

    private static final String SECRET = "s3cr3t";

    private static final Duration TIMEOUT = Duration.ofSeconds(240);

    private static final long COMMIT_TIME = 1_765_800_000_000L;

    private final RecordingHttpClient httpClient = new RecordingHttpClient();

    private final LatestCommitTimeReader commitTimeReader = mock(LatestCommitTimeReader.class);

    @Test
    public void testSolrSubsystemFallsBackWithoutCallingTheIndexer() {
        SearchIndexServiceImpl service = service(new SearchIndexerSettings(SOLR, INDEXER_URL, SECRET, ""));

        assertFalse(service.awaitIndexed(COMMIT_TIME, TIMEOUT));
        assertNull(httpClient.uri);
    }

    @Test
    public void testElasticsearchWithoutIndexerUrlFallsBack() {
        SearchIndexServiceImpl service = service(new SearchIndexerSettings(ELASTICSEARCH, "", "", ""));

        assertFalse(service.awaitLatestCommitIndexed(TIMEOUT));
        assertNull(httpClient.uri);
    }

    @Test
    public void testOkAnswerMeansIndexed() {
        httpClient.status = 200;

        assertTrue(indexerService().awaitIndexed(COMMIT_TIME, TIMEOUT));
    }

    @Test
    public void testAwaitRequestCarriesCommitTimeTimeoutAndSecret() {
        httpClient.status = 200;

        indexerService().awaitIndexed(COMMIT_TIME, TIMEOUT);

        assertEquals(URI.create("http://indexer:8080/becpg/api/v1/await?commitTime=1765800000000&timeoutMs=240000"), httpClient.uri);
        assertEquals(Map.of(SearchIndexServiceImpl.SECRET_HEADER, SECRET), httpClient.headers);
        assertTrue(httpClient.requestTimeout.compareTo(TIMEOUT) > 0);
    }

    @Test
    public void testLatestCommitTimeIsAwaited() {
        httpClient.status = 200;
        when(commitTimeReader.readLatestCommitTime()).thenReturn(COMMIT_TIME);

        indexerService().awaitLatestCommitIndexed(TIMEOUT);

        assertTrue(httpClient.uri.getQuery().contains("commitTime=" + COMMIT_TIME));
    }

    @Test(expected = BeCPGException.class)
    public void testIndexerTimeoutThrows() {
        httpClient.status = 408;

        indexerService().awaitIndexed(COMMIT_TIME, TIMEOUT);
    }

    @Test(expected = BeCPGException.class)
    public void testRefusedCallThrows() {
        httpClient.status = 401;

        indexerService().awaitIndexed(COMMIT_TIME, TIMEOUT);
    }

    @Test(expected = BeCPGException.class)
    public void testUnreachableIndexerThrows() {
        httpClient.failure = new IOException("Connection refused");

        indexerService().awaitIndexed(COMMIT_TIME, TIMEOUT);
    }

    @Test
    public void testInterruptionIsKeptOnTheThread() {
        httpClient.interrupted = true;
        try {
            indexerService().awaitIndexed(COMMIT_TIME, TIMEOUT);
        } catch (BeCPGException e) {
            assertTrue(Thread.interrupted());
        }
    }

    private SearchIndexServiceImpl indexerService() {
        return service(new SearchIndexerSettings(ELASTICSEARCH, INDEXER_URL, SECRET, ""));
    }

    private SearchIndexServiceImpl service(SearchIndexerSettings settings) {
        return new SearchIndexServiceImpl(settings, httpClient, commitTimeReader);
    }

    private static final class RecordingHttpClient implements SearchIndexerHttpClient {

        private int status;

        private IOException failure;

        private boolean interrupted;

        private URI uri;

        private Map<String, String> headers;

        private Duration requestTimeout;

        @Override
        public int get(URI requestUri, Map<String, String> requestHeaders, Duration timeout) throws IOException, InterruptedException {
            this.uri = requestUri;
            this.headers = requestHeaders;
            this.requestTimeout = timeout;
            if (failure != null) {
                throw failure;
            }
            if (interrupted) {
                throw new InterruptedException();
            }
            return status;
        }
    }
}
