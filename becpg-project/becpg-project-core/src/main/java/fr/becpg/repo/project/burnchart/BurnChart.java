package fr.becpg.repo.project.burnchart;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * The series of a burn-up chart, one value per date. A burn-down is the scope minus the done series.
 *
 * @param dates the dates of the points, in ascending order
 * @param scope the total work known at each date
 * @param done the work completed at each date, only filled up to {@code lastDoneIndex}
 * @param ideal the work a steady progress from start to due date would have completed
 * @param lastDoneIndex the index of the last point that is not in the future, -1 when all are
 */
public record BurnChart(List<LocalDate> dates, double[] scope, double[] done, double[] ideal, int lastDoneIndex) {

	/**
	 * Compares the series by content, not by array identity.
	 *
	 * @param other the object to compare with
	 * @return {@code true} when both charts hold the same dates, series and last done index
	 */
	@Override
	public boolean equals(Object other) {
		return (other instanceof BurnChart(List<LocalDate> otherDates, double[] otherScope, double[] otherDone, double[] otherIdeal,
				int otherLastDoneIndex)) && (lastDoneIndex == otherLastDoneIndex) && Objects.equals(dates, otherDates)
				&& Arrays.equals(scope, otherScope) && Arrays.equals(done, otherDone) && Arrays.equals(ideal, otherIdeal);
	}

	/**
	 * Hashes the series by content, consistently with {@link #equals(Object)}.
	 *
	 * @return the hash code
	 */
	@Override
	public int hashCode() {
		return Objects.hash(dates, Arrays.hashCode(scope), Arrays.hashCode(done), Arrays.hashCode(ideal), lastDoneIndex);
	}

	/**
	 * Prints the series by content.
	 *
	 * @return the readable form of the chart
	 */
	@Override
	public String toString() {
		return "BurnChart[dates=" + dates + ", scope=" + Arrays.toString(scope) + ", done=" + Arrays.toString(done) + ", ideal="
				+ Arrays.toString(ideal) + ", lastDoneIndex=" + lastDoneIndex + "]";
	}
}
