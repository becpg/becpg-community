package fr.becpg.repo.web.scripts.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.function.UnaryOperator;

import org.junit.Test;

/**
 * Unit tests of the fixed ranges of {@link FacetRangeBuckets}.
 */
public class FacetRangeBucketsTest {

	private static final LocalDate TODAY = LocalDate.of(2026, 12, 17);
	private static final UnaryOperator<String> KEYS = key -> key;

	private final List<RangeBucket> dates = FacetRangeBuckets.dateBuckets(TODAY, ZoneOffset.UTC, KEYS);

	private static long startOf(LocalDate day) {
		return day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
	}

	@Test
	public void theDateRangesGoFromTodayToOlderThanAYear() {
		assertEquals(List.of("NOW|", "NOW-7DAY|", "NOW-30DAY|", "NOW-6MONTH|", "NOW-1YEAR|", "|NOW-1YEAR"),
				dates.stream().map(RangeBucket::value).toList());
	}

	@Test
	public void aDateRangeStartsAtTheBeginningOfItsFirstDay() {
		assertEquals(startOf(TODAY), dates.get(0).from());
		assertEquals(startOf(LocalDate.of(2026, 12, 10)), dates.get(1).from());
		assertEquals(startOf(LocalDate.of(2026, 6, 17)), dates.get(3).from());
	}

	@Test
	public void theOlderRangeEndsWhereTheLastYearStarts() {
		RangeBucket older = dates.get(5);

		assertTrue(older.contains(startOf(LocalDate.of(2025, 12, 17)) - 1));
		assertFalse(older.contains(startOf(LocalDate.of(2025, 12, 17))));
	}

	@Test
	public void theDateRangesAreLabelledWithTheirMessage() {
		assertEquals("becpg.search.facet.date.today", dates.get(0).label());
		assertEquals("becpg.search.facet.date.older", dates.get(5).label());
	}

	@Test
	public void theSizeRangesFollowEachOther() {
		List<RangeBucket> sizes = FacetRangeBuckets.sizeBuckets(KEYS);

		assertEquals(6, sizes.size());
		assertEquals("0|10240", sizes.get(0).value());
		assertEquals("10240|102400", sizes.get(1).value());
		assertEquals("134217728|", sizes.get(5).value());
		assertEquals(sizes.get(0).to(), sizes.get(1).from());
		assertTrue(sizes.get(5).contains(Long.MAX_VALUE - 1));
	}

	@Test
	public void aSizeOnABoundBelongsToTheUpperRange() {
		List<RangeBucket> sizes = FacetRangeBuckets.sizeBuckets(KEYS);

		assertFalse(sizes.get(0).contains(10240L));
		assertTrue(sizes.get(1).contains(10240L));
	}
}
