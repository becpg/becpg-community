package org.alfresco.repo.search.impl.elasticsearch.query.language;

import java.io.IOException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.LongSupplier;

/**
 * Bounded, time limited cache of the index field types read from the OpenSearch mapping.
 *
 * <p>The key is the pair (index name, field name). Both resolved types and "field not mapped"
 * answers are kept until their time to live runs out, because a query asks again for the same
 * fields over and over. A failed lookup is never kept, so the next query asks the server again,
 * exactly as the uncached resolver did.</p>
 *
 * <p>Thread-safe: the map is guarded by the instance monitor, and the loader runs outside of it so
 * a slow mapping request never blocks the other queries. Two threads missing the same key at the
 * same time may both load it, which is harmless.</p>
 */
public class EsFieldTypeCache {

    /**
     * Reads the type of one field from the index mapping.
     */
    @FunctionalInterface
    public interface FieldTypeLoader {

        /**
         * Loads the field type.
         *
         * @return the field type, or empty when the field is not mapped
         * @throws IOException when the mapping cannot be read
         */
        Optional<String> load() throws IOException;
    }

    private static final String KEY_SEPARATOR = "\u0000";

    private final int maxEntries;
    private final long ttlMillis;
    private final LongSupplier clock;
    private final Map<String, CachedFieldType> entries;

    /**
     * Creates a cache.
     *
     * @param maxEntries the maximum number of fields kept, the least recently used being dropped first
     * @param ttl how long a field type is trusted before the mapping is read again
     * @param clock the source of the current time in milliseconds
     */
    public EsFieldTypeCache(int maxEntries, Duration ttl, LongSupplier clock) {
        if (maxEntries <= 0 || ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("The field type cache needs a positive size and time to live");
        }
        this.maxEntries = maxEntries;
        this.ttlMillis = ttl.toMillis();
        this.clock = clock;
        this.entries = new LinkedHashMap<>(16, 0.75f, true);
    }

    /**
     * Returns the cached type of a field, loading it when it is missing or expired.
     *
     * @param indexName the index the field belongs to
     * @param fieldName the index field name
     * @param loader reads the field type from the mapping on a cache miss
     * @return the field type, or empty when the field is not mapped or the mapping cannot be read
     */
    public Optional<String> getOrLoad(String indexName, String fieldName, FieldTypeLoader loader) {
        String key = String.join(KEY_SEPARATOR, indexName, fieldName);
        CachedFieldType cached = find(key);
        if (cached != null) {
            return cached.type();
        }
        try {
            Optional<String> type = loader.load();
            store(key, type);
            return type;
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    /**
     * Drops every cached field type, for instance once the content model mapping has changed.
     */
    public synchronized void invalidateAll() {
        entries.clear();
    }

    /**
     * Gives the number of entries held, expired ones included.
     *
     * @return the number of cached fields
     */
    public synchronized int size() {
        return entries.size();
    }

    private synchronized CachedFieldType find(String key) {
        CachedFieldType cached = entries.get(key);
        if ((cached != null) && (cached.expiresAt() <= clock.getAsLong())) {
            entries.remove(key);
            return null;
        }
        return cached;
    }

    private synchronized void store(String key, Optional<String> type) {
        entries.put(key, new CachedFieldType(type, clock.getAsLong() + ttlMillis));
        if (entries.size() > maxEntries) {
            String eldestKey = entries.keySet().iterator().next();
            entries.remove(eldestKey);
        }
    }

    private record CachedFieldType(Optional<String> type, long expiresAt) {
    }
}
