package fr.becpg.repo.search.index;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;
import org.opensearch.client.opensearch._types.FieldValue;

/**
 * Unit tests of the page cursor tokens.
 */
public class SearchAfterCursorTest {

    private static final long MODIFIED_MILLIS = 1797328831134L;
    private static final String TEXT_VALUE = "Valid, \"draft\"";
    private static final List<FieldValue> SORT_VALUES = List.of(FieldValue.of(1.25d), FieldValue.of(TEXT_VALUE), FieldValue.of(MODIFIED_MILLIS),
            FieldValue.NULL, FieldValue.of(42L));

    @Test
    public void aTokenGivesBackItsCursor() {
        SearchAfterCursor cursor = new SearchAfterCursor(3, SORT_VALUES);

        SearchAfterCursor decoded = SearchAfterCursor.decode(cursor.encode()).orElseThrow();

        assertEquals(3, decoded.page());
        assertEquals(cursor.encode(), decoded.encode());
    }

    @Test
    public void aDateSortValueStaysANumberSoThatTheIndexDoesNotParseItAsADateString() {
        SearchAfterCursor decoded = SearchAfterCursor.decode(new SearchAfterCursor(2, SORT_VALUES).encode()).orElseThrow();

        assertTrue(decoded.sortValues().get(2).isLong());
        assertEquals(MODIFIED_MILLIS, decoded.sortValues().get(2).longValue());
        assertEquals(String.valueOf(MODIFIED_MILLIS), decoded.sortValues().get(2)._toJsonString());
    }

    @Test
    public void everySortValueKeepsItsJsonType() {
        List<FieldValue> decoded = SearchAfterCursor.decode(new SearchAfterCursor(2, SORT_VALUES).encode()).orElseThrow().sortValues();

        assertTrue(decoded.get(0).isDouble());
        assertEquals(TEXT_VALUE, decoded.get(1).stringValue());
        assertTrue(decoded.get(3).isNull());
        assertTrue(decoded.get(4).isLong());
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
