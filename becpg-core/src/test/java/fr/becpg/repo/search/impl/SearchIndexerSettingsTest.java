package fr.becpg.repo.search.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Unit tests for {@link SearchIndexerSettings}.
 */
public class SearchIndexerSettingsTest {

    private static final String INDEXER_URL = "http://indexer:8080";

    private static final String SECRET = "s3cr3t";

    @Test
    public void testIndexerIsAvailableOnElasticsearchWithUrl() {
        assertTrue(new SearchIndexerSettings("elasticsearch", INDEXER_URL, "", "").isIndexerAvailable());
    }

    @Test
    public void testIndexerIsNotAvailableOnSolr() {
        assertFalse(new SearchIndexerSettings("solr6", INDEXER_URL, SECRET, "").isIndexerAvailable());
    }

    @Test
    public void testIndexerIsNotAvailableWithoutUrl() {
        assertFalse(new SearchIndexerSettings("elasticsearch", " ", SECRET, "").isIndexerAvailable());
    }

    @Test
    public void testTrailingSlashesAreRemovedFromTheUrl() {
        assertEquals(INDEXER_URL, new SearchIndexerSettings("elasticsearch", INDEXER_URL + "//", "", "").indexerBaseUrl());
    }

    @Test
    public void testToStringHidesTheSecret() {
        assertFalse(new SearchIndexerSettings("elasticsearch", INDEXER_URL, SECRET, "").toString().contains(SECRET));
    }

    @Test
    public void testElasticsearchSubsystemIsDetectedWithoutIndexer() {
        assertTrue(new SearchIndexerSettings(" ElasticSearch ", "", "", "").isElasticsearchSubsystem());
        assertFalse(new SearchIndexerSettings("solr6", INDEXER_URL, "", "").isElasticsearchSubsystem());
    }

    @Test
    public void testAwaitPathOfASingleInstanceIndexer() {
        assertEquals("/becpg/api/v1/await", new SearchIndexerSettings("elasticsearch", INDEXER_URL, "", " ").awaitPath());
    }

    @Test
    public void testAwaitPathOfAMultiInstanceIndexer() {
        assertEquals("/becpg/api/v1/instances/inst63/await", new SearchIndexerSettings("elasticsearch", INDEXER_URL, "", "inst63").awaitPath());
    }
}
