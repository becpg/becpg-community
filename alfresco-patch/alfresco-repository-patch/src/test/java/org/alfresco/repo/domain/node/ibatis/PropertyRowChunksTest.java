package org.alfresco.repo.domain.node.ibatis;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * Unit tests for {@link PropertyRowChunks}.
 */
public class PropertyRowChunksTest {

    @Test
    public void writesNothingForANodeWithoutProperty() {
        assertTrue(PropertyRowChunks.split(rows(0)).isEmpty());
    }

    @Test
    public void writesASinglePropertyOnItsOwn() {
        assertEquals(List.of(1), chunkSizes(1));
    }

    @Test
    public void splitsIntoDecreasingPowersOfTwo() {
        assertEquals(List.of(8, 4, 2), chunkSizes(14));
    }

    @Test
    public void fillsTheLargestChunkExactly() {
        assertEquals(List.of(32), chunkSizes(32));
    }

    @Test
    public void repeatsTheLargestChunkForAVeryWideNode() {
        assertEquals(List.of(32, 32, 32, 4, 1), chunkSizes(101));
    }

    @Test
    public void keepsEveryRowOnceAndInOrder() {
        List<Integer> rows = rows(77);
        List<Integer> written = new ArrayList<>();

        for (List<Integer> chunk : PropertyRowChunks.split(rows)) {
            written.addAll(chunk);
        }

        assertEquals(rows, written);
    }

    private static List<Integer> chunkSizes(int rowCount) {
        List<Integer> sizes = new ArrayList<>();
        for (List<Integer> chunk : PropertyRowChunks.split(rows(rowCount))) {
            sizes.add(chunk.size());
        }
        return sizes;
    }

    private static List<Integer> rows(int count) {
        List<Integer> rows = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            rows.add(i);
        }
        return rows;
    }
}
