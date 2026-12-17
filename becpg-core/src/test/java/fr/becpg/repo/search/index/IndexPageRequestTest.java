package fr.becpg.repo.search.index;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.util.Pair;
import org.junit.Test;
import org.opensearch.client.opensearch._types.FieldValue;

/**
 * Unit tests of the choice between search_after and offset paging.
 */
public class IndexPageRequestTest {

    private static final int PAGE_SIZE = 25;
    private static final List<FieldValue> SORT_VALUES = List.of(FieldValue.of(42L));
    private static final NodeRef NODE = new NodeRef("workspace://SpacesStore/a");

    @Test
    public void theFirstPageIsReadWithSearchAfter() {
        IndexPageRequest request = IndexPageRequest.of(null, PAGE_SIZE, null);

        assertEquals(1, request.page());
        assertTrue(request.searchAfterPaging());
    }

    @Test
    public void theCursorOfTheRequestedPageIsUsed() {
        String token = new SearchAfterCursor(2, SORT_VALUES).encode();

        IndexPageRequest request = IndexPageRequest.of(2, PAGE_SIZE, token);

        assertTrue(request.searchAfterPaging());
        assertEquals(42L, request.cursor().orElseThrow().sortValues().get(0).longValue());
    }

    @Test
    public void aCursorAloneGivesItsPage() {
        IndexPageRequest request = IndexPageRequest.of(null, PAGE_SIZE, new SearchAfterCursor(4, SORT_VALUES).encode());

        assertEquals(4, request.page());
        assertTrue(request.searchAfterPaging());
    }

    @Test
    public void aJumpToAnotherPageIsReadWithAnOffset() {
        IndexPageRequest request = IndexPageRequest.of(5, PAGE_SIZE, new SearchAfterCursor(2, SORT_VALUES).encode());

        assertEquals(5, request.page());
        assertFalse(request.searchAfterPaging());
    }

    @Test
    public void aPageWithMoreResultsGivesTheCursorOfTheNext() {
        IndexPage page = IndexPageRequest.of(1, PAGE_SIZE, null).toPage(new IndexPage(List.of(NODE), true, new Pair<>(30, 30), null), SORT_VALUES);

        assertEquals(new SearchAfterCursor(2, SORT_VALUES).encode(), SearchAfterCursor.decode(page.getQueryExecutionId()).orElseThrow().encode());
    }

    @Test
    public void theLastPageGivesNoCursor() {
        IndexPage page = IndexPageRequest.of(1, PAGE_SIZE, null).toPage(new IndexPage(List.of(NODE), false, new Pair<>(1, 1), null), SORT_VALUES);

        assertNull(page.getQueryExecutionId());
    }
}
