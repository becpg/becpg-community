package org.alfresco.repo.domain.node.ibatis;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits the property rows of a node into chunks that are each written by one multi-row insert.
 * <p>
 * Chunk sizes are powers of two, from {@link #LARGEST_CHUNK} down to one. A server-side prepared
 * statement is kept per distinct number of rows: a free chunk size would create one statement per
 * property count and per connection, whereas powers of two bound them to a handful while still
 * writing any node in very few round trips.
 */
final class PropertyRowChunks {

    static final int LARGEST_CHUNK = 32;

    private PropertyRowChunks() {
    }

    /**
     * Splits rows into consecutive chunks, largest first, keeping their order.
     *
     * @param rows the rows to split
     * @param <T> the type of a row
     * @return the chunks, each holding a power of two number of rows; empty when there is no row
     */
    static <T> List<List<T>> split(List<T> rows) {
        List<List<T>> chunks = new ArrayList<>();
        int start = 0;
        for (int size = LARGEST_CHUNK; size >= 1; size /= 2) {
            while ((rows.size() - start) >= size) {
                chunks.add(rows.subList(start, start + size));
                start += size;
            }
        }
        return chunks;
    }
}
