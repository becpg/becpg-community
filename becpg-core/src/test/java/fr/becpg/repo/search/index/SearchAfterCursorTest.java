package fr.becpg.repo.search.index;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

/**
 * Unit tests of the page cursor tokens.
 */
public class SearchAfterCursorTest {

    private static final List<String> SORT_VALUES = List.of("1.25", "Valid, \"draft\"", "42");

    @Test
    public void aTokenGivesBackItsCursor() {
        SearchAfterCursor cursor = new SearchAfterCursor(3, SORT_VALUES);

        assertEquals(cursor, SearchAfterCursor.decode(cursor.encode()).orElseThrow());
    }

    @Test
    public void aTokenIsSafeInAnUrl() {
        String token = new SearchAfterCursor(2, SORT_VALUES).encode();

        assertTrue(token.matches("[A-Za-z0-9_-]+"));
    }

    @Test
    public void anUnreadableTokenIsIgnored() {
        assertFalse(SearchAfterCursor.decode("not a cursor").isPresent());
        assertFalse(SearchAfterCursor.decode(null).isPresent());
    }
}
