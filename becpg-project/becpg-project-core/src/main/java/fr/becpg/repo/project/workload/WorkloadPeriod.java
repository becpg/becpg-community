package fr.becpg.repo.project.workload;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;

/**
 * A run of whole weeks, starting on a Monday, over which the workload is spread.
 *
 * @param firstDay the Monday of the first week
 * @param weeks the number of weeks
 */
public record WorkloadPeriod(LocalDate firstDay, int weeks) {

	private static final int DAYS_PER_WEEK = 7;

	/**
	 * Builds the period whose first week contains the given day.
	 *
	 * @param day any day of the first week
	 * @param weeks the number of weeks
	 * @return the period
	 */
	public static WorkloadPeriod startingWeekOf(LocalDate day, int weeks) {
		return new WorkloadPeriod(day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)), weeks);
	}

	/**
	 * @return the Sunday of the last week
	 */
	public LocalDate lastDay() {
		return firstDay.plusDays(((long) weeks * DAYS_PER_WEEK) - 1);
	}

	/**
	 * @param index the zero-based index of a week
	 * @return the Monday of that week
	 */
	public LocalDate weekStart(int index) {
		return firstDay.plusDays((long) index * DAYS_PER_WEEK);
	}

	/**
	 * @param day a day inside the period
	 * @return the zero-based index of the week of that day
	 */
	public int weekIndex(LocalDate day) {
		return (int) (ChronoUnit.DAYS.between(firstDay, day) / DAYS_PER_WEEK);
	}

	/**
	 * @param start the first day of a range
	 * @param end the last day of a range
	 * @return true when the range shares at least one day with the period
	 */
	public boolean overlaps(LocalDate start, LocalDate end) {
		return !end.isBefore(firstDay) && !start.isAfter(lastDay());
	}
}
