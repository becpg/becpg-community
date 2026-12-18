package org.alfresco.repo.search.impl.elasticsearch.query.language;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.Test;

/**
 * Unit tests for {@link EsFieldTypeCache}.
 */
public class EsFieldTypeCacheTest {

    private static final String INDEX = "alfresco";

    private static final String OTHER_INDEX = "archive";

    private static final String FIELD = "bcpg%3Acode";

    private static final String TEXT_TYPE = "text";

    private static final String KEYWORD_TYPE = "keyword";

    private static final Duration TTL = Duration.ofSeconds(60);

    private final AtomicLong now = new AtomicLong(1_000_000L);

    private final AtomicInteger loads = new AtomicInteger();

    private final EsFieldTypeCache cache = new EsFieldTypeCache(2, TTL, now::get);

    @Test
    public void testSecondLookupIsServedFromCache() {
        cache.getOrLoad(INDEX, FIELD, countingLoader(TEXT_TYPE));
        Optional<String> type = cache.getOrLoad(INDEX, FIELD, countingLoader(KEYWORD_TYPE));

        assertEquals(Optional.of(TEXT_TYPE), type);
        assertEquals(1, loads.get());
    }

    @Test
    public void testUnmappedFieldIsCachedToo() {
        cache.getOrLoad(INDEX, FIELD, countingEmptyLoader());
        Optional<String> type = cache.getOrLoad(INDEX, FIELD, countingLoader(TEXT_TYPE));

        assertTrue(type.isEmpty());
        assertEquals(1, loads.get());
    }

    @Test
    public void testExpiredEntryIsLoadedAgain() {
        cache.getOrLoad(INDEX, FIELD, countingLoader(TEXT_TYPE));
        now.addAndGet(TTL.toMillis());

        Optional<String> type = cache.getOrLoad(INDEX, FIELD, countingLoader(KEYWORD_TYPE));

        assertEquals(Optional.of(KEYWORD_TYPE), type);
        assertEquals(2, loads.get());
    }

    @Test
    public void testFailedLoadIsNotCached() {
        Optional<String> failed = cache.getOrLoad(INDEX, FIELD, () -> {
            throw new IOException("connection refused");
        });
        Optional<String> type = cache.getOrLoad(INDEX, FIELD, countingLoader(TEXT_TYPE));

        assertTrue(failed.isEmpty());
        assertEquals(Optional.of(TEXT_TYPE), type);
    }

    @Test
    public void testFieldsAreKeptPerIndex() {
        cache.getOrLoad(INDEX, FIELD, countingLoader(TEXT_TYPE));
        Optional<String> type = cache.getOrLoad(OTHER_INDEX, FIELD, countingLoader(KEYWORD_TYPE));

        assertEquals(Optional.of(KEYWORD_TYPE), type);
        assertEquals(2, loads.get());
    }

    @Test
    public void testLeastRecentlyUsedEntryIsDroppedBeyondCapacity() {
        cache.getOrLoad(INDEX, "a", countingLoader(TEXT_TYPE));
        cache.getOrLoad(INDEX, "b", countingLoader(TEXT_TYPE));
        cache.getOrLoad(INDEX, "a", countingLoader(TEXT_TYPE));
        cache.getOrLoad(INDEX, "c", countingLoader(TEXT_TYPE));
        cache.getOrLoad(INDEX, "a", countingLoader(TEXT_TYPE));
        cache.getOrLoad(INDEX, "b", countingLoader(TEXT_TYPE));

        assertEquals(2, cache.size());
        assertEquals(4, loads.get());
    }

    @Test
    public void testInvalidateAllForcesReload() {
        cache.getOrLoad(INDEX, FIELD, countingLoader(TEXT_TYPE));
        cache.invalidateAll();

        Optional<String> type = cache.getOrLoad(INDEX, FIELD, countingLoader(KEYWORD_TYPE));

        assertEquals(Optional.of(KEYWORD_TYPE), type);
    }

    @Test(expected = IllegalArgumentException.class)
    public void testZeroTimeToLiveIsRejected() {
        new EsFieldTypeCache(1, Duration.ZERO, now::get);
    }

    private EsFieldTypeCache.FieldTypeLoader countingLoader(String type) {
        return () -> {
            loads.incrementAndGet();
            return Optional.of(type);
        };
    }

    private EsFieldTypeCache.FieldTypeLoader countingEmptyLoader() {
        return () -> {
            loads.incrementAndGet();
            return Optional.empty();
        };
    }
}
