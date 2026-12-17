package fr.becpg.repo.web.scripts.search;

import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * The fixed ranges of the date and size facets, the same as the Alfresco faceted search.
 *
 * <p>The date ranges hold the last days up to now and overlap (a node created today is also in the last 7 days), the
 * last one holding what is older than a year. Their criterion values use the {@code NOW} tokens the advanced search
 * resolves to a day, so that a range picked stays relative to the day the search runs. The size ranges do not
 * overlap.</p>
 *
 * @author matthieu
 */
public final class FacetRangeBuckets {

	private static final String RANGE_SEPARATOR = "|";

	private static final String NOW = "NOW";

	private static final String DATE_LABEL_PREFIX = "becpg.search.facet.date.";

	private static final String SIZE_LABEL_PREFIX = "becpg.search.facet.size.";

	private static final long KB = 1024L;

	private static final long MB = KB * KB;

	/**
	 * The date ranges up to now: the days they go back and the token of their first day.
	 */
	private enum DateRange {
		TODAY("today", Period.ZERO, NOW),
		LAST_WEEK("last-week", Period.ofDays(7), "NOW-7DAY"),
		LAST_MONTH("last-month", Period.ofDays(30), "NOW-30DAY"),
		LAST_SIX_MONTHS("last-six-months", Period.ofMonths(6), "NOW-6MONTH"),
		LAST_YEAR("last-year", Period.ofYears(1), "NOW-1YEAR");

		private final String labelKey;
		private final Period period;
		private final String token;

		DateRange(String labelKey, Period period, String token) {
			this.labelKey = labelKey;
			this.period = period;
			this.token = token;
		}
	}

	private static final String OLDER_LABEL_KEY = "older";

	/**
	 * The size ranges, in bytes.
	 */
	private enum SizeRange {
		UP_TO_10_KB("0-10KB", 0L, 10 * KB),
		UP_TO_100_KB("10-100KB", 10 * KB, 100 * KB),
		UP_TO_1_MB("100KB-1MB", 100 * KB, MB),
		UP_TO_16_MB("1-16MB", MB, 16 * MB),
		UP_TO_128_MB("16-128MB", 16 * MB, 128 * MB),
		OVER_128_MB("over128MB", 128 * MB, Long.MAX_VALUE);

		private final String labelKey;
		private final long from;
		private final long to;

		SizeRange(String labelKey, long from, long to) {
			this.labelKey = labelKey;
			this.from = from;
			this.to = to;
		}
	}

	private FacetRangeBuckets() {
	}

	/**
	 * Gives the date ranges of a day.
	 *
	 * @param today the day the search runs
	 * @param zone the time zone the days start in
	 * @param labels gives the label of a message key
	 * @return the ranges, most recent first, then the older one
	 */
	public static List<RangeBucket> dateBuckets(LocalDate today, ZoneId zone, UnaryOperator<String> labels) {
		List<RangeBucket> buckets = new ArrayList<>(DateRange.values().length + 1);
		for (DateRange range : DateRange.values()) {
			buckets.add(new RangeBucket(range.token + RANGE_SEPARATOR, labels.apply(DATE_LABEL_PREFIX + range.labelKey),
					startOfDay(today.minus(range.period), zone), Long.MAX_VALUE));
		}
		buckets.add(new RangeBucket(RANGE_SEPARATOR + DateRange.LAST_YEAR.token, labels.apply(DATE_LABEL_PREFIX + OLDER_LABEL_KEY), Long.MIN_VALUE,
				startOfDay(today.minus(DateRange.LAST_YEAR.period), zone)));
		return buckets;
	}

	/**
	 * Gives the content size ranges.
	 *
	 * @param labels gives the label of a message key
	 * @return the ranges, smallest first
	 */
	public static List<RangeBucket> sizeBuckets(UnaryOperator<String> labels) {
		List<RangeBucket> buckets = new ArrayList<>(SizeRange.values().length);
		for (SizeRange range : SizeRange.values()) {
			String upperBound = range.to == Long.MAX_VALUE ? "" : String.valueOf(range.to);
			buckets.add(new RangeBucket(range.from + RANGE_SEPARATOR + upperBound, labels.apply(SIZE_LABEL_PREFIX + range.labelKey), range.from,
					range.to));
		}
		return buckets;
	}

	private static long startOfDay(LocalDate day, ZoneId zone) {
		return day.atStartOfDay(zone).toInstant().toEpochMilli();
	}
}
