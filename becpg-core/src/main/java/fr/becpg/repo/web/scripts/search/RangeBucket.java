package fr.becpg.repo.web.scripts.search;

/**
 * A fixed range of a date or size facet.
 *
 * @param value the value of the range criterion the search page sends back when the range is picked, for instance
 *            {@code NOW-7DAY|}
 * @param label the range as shown to the user
 * @param from the lower bound, included, {@link Long#MIN_VALUE} when open: epoch milliseconds for a date, bytes for a
 *            size
 * @param to the upper bound, excluded, {@link Long#MAX_VALUE} when open
 * @author matthieu
 */
public record RangeBucket(String value, String label, long from, long to) {

	/**
	 * Tells whether a value falls into the range.
	 *
	 * @param value the epoch milliseconds or the size
	 * @return {@code true} when within the bounds
	 */
	public boolean contains(long value) {
		return (value >= from) && (value < to);
	}
}
