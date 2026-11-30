package fr.becpg.repo.entity.datalist.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/**
 * Unit tests for the window computed by {@link DataListPagination}, in page mode and in explicit window mode.
 */
public class DataListPaginationTest {

    private static final int LIST_SIZE = 12;
    private static final int PAGE_SIZE = 5;

    @Test
    public void pageModeReturnsTheRequestedPage() {
        DataListPagination pagination = pageOf(2);

        assertEquals(Arrays.asList(5, 6, 7, 8, 9), pagination.paginate(fullList()));
        assertEquals(LIST_SIZE, pagination.getFullListSize());
        assertFalse(pagination.isWindowMode());
    }

    @Test
    public void pageModeReturnsTheLastPartialPage() {
        DataListPagination pagination = pageOf(3);

        assertEquals(Arrays.asList(10, 11), pagination.paginate(fullList()));
        assertFalse(pagination.hasMore(LIST_SIZE));
    }

    @Test
    public void pageModeDefaultsToTheFirstPage() {
        DataListPagination pagination = new DataListPagination();
        pagination.setPageSize(PAGE_SIZE);
        pagination.setPage(null);

        assertEquals(Arrays.asList(0, 1, 2, 3, 4), pagination.paginate(fullList()));
        assertTrue(pagination.hasMore(LIST_SIZE));
    }

    @Test
    public void pageBeyondTheEndReturnsAnEmptyPage() {
        DataListPagination pagination = pageOf(4);

        assertTrue(pagination.paginate(fullList()).isEmpty());
        assertEquals(LIST_SIZE, pagination.getFullListSize());
        assertFalse(pagination.hasMore(LIST_SIZE));
    }

    @Test
    public void pageZeroReturnsAnEmptyPage() {
        assertTrue(pageOf(0).paginate(fullList()).isEmpty());
    }

    @Test
    public void emptyListReturnsAnEmptyPage() {
        DataListPagination pagination = pageOf(1);

        assertTrue(pagination.paginate(Collections.emptyList()).isEmpty());
        assertEquals(0, pagination.getFullListSize());
        assertFalse(pagination.hasMore(0));
    }

    @Test
    public void nullListGivesAnEmptyWindow() {
        DataListPagination pagination = pageOf(1);

        assertTrue(pagination.paginate((List<Integer>) null).isEmpty());
        assertEquals(0, pagination.getFullListSize());
    }

    @Test
    public void windowTakesPrecedenceOverPage() {
        DataListPagination pagination = windowOf(3, 4);
        pagination.setPage(3);

        assertEquals(Arrays.asList(3, 4, 5, 6), pagination.paginate(fullList()));
        assertTrue(pagination.isWindowMode());
        assertEquals(3, pagination.getWindowStart());
        assertEquals(4, pagination.getWindowSize());
        assertTrue(pagination.hasMore(LIST_SIZE));
    }

    @Test
    public void windowReturnsTheLastPartialWindow() {
        DataListPagination pagination = windowOf(10, 50);

        assertEquals(Arrays.asList(10, 11), pagination.paginate(fullList()));
        assertFalse(pagination.hasMore(LIST_SIZE));
    }

    @Test
    public void windowEndingOnTheLastItemHasNoMore() {
        DataListPagination pagination = windowOf(7, 5);

        assertEquals(Arrays.asList(7, 8, 9, 10, 11), pagination.paginate(fullList()));
        assertFalse(pagination.hasMore(LIST_SIZE));
    }

    @Test
    public void windowBeyondTheEndReturnsAnEmptyPage() {
        DataListPagination pagination = windowOf(40, 10);

        assertTrue(pagination.paginate(fullList()).isEmpty());
        assertFalse(pagination.hasMore(LIST_SIZE));
    }

    @Test
    public void windowOnAnEmptyListReturnsAnEmptyPage() {
        DataListPagination pagination = windowOf(0, 10);

        assertTrue(pagination.paginate(Collections.emptyList()).isEmpty());
        assertFalse(pagination.hasMore(0));
    }

    @Test
    public void windowWithoutMaxItemsFallsBackOnThePageSize() {
        DataListPagination pagination = windowOf(2, null);

        assertEquals(Arrays.asList(2, 3, 4, 5, 6), pagination.paginate(fullList()));
    }

    @Test
    public void windowWithoutStartIndexStartsAtTheFirstItem() {
        DataListPagination pagination = windowOf(null, 3);
        pagination.setPage(2);

        assertEquals(Arrays.asList(0, 1, 2), pagination.paginate(fullList()));
    }

    @Test
    public void windowOfZeroItemsReturnsOnlyTheTotals() {
        DataListPagination pagination = windowOf(0, 0);

        assertTrue(pagination.paginate(fullList()).isEmpty());
        assertEquals(LIST_SIZE, pagination.getFullListSize());
        assertTrue(pagination.hasMore(LIST_SIZE));
    }

    @Test
    public void negativeWindowIsBoundedToTheStartOfTheList() {
        assertEquals(Arrays.asList(0, 1), windowOf(-5, 2).paginate(fullList()));
        assertTrue(windowOf(4, -1).paginate(fullList()).isEmpty());
    }

    @Test
    public void hugeWindowDoesNotOverflow() {
        DataListPagination pagination = windowOf(Integer.MAX_VALUE - 1, Integer.MAX_VALUE);

        assertTrue(pagination.paginate(fullList()).isEmpty());
        assertEquals(Integer.MAX_VALUE, pagination.getWindowEnd());
    }

    private DataListPagination pageOf(int page) {
        DataListPagination pagination = new DataListPagination();
        pagination.setPageSize(PAGE_SIZE);
        pagination.setPage(page);
        return pagination;
    }

    private DataListPagination windowOf(Integer startIndex, Integer maxItems) {
        DataListPagination pagination = new DataListPagination();
        pagination.setPageSize(PAGE_SIZE);
        pagination.setStartIndex(startIndex);
        pagination.setMaxItems(maxItems);
        return pagination;
    }

    private List<Integer> fullList() {
        List<Integer> list = new ArrayList<>(LIST_SIZE);
        for (int i = 0; i < LIST_SIZE; i++) {
            list.add(i);
        }
        return list;
    }
}
