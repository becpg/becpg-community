package fr.becpg.repo.project.workload;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import org.junit.Test;

/**
 * Unit tests of the spreading of the budgeted time over the working days, the resources and the weeks.
 */
public class WorkloadCalculatorTest {

	private static final double DELTA = 0.0001d;
	private static final String ANNA = "anna";
	private static final String BOB = "bob";
	private static final LocalDate MONDAY = LocalDate.of(2026, 11, 30);
	private static final Predicate<LocalDate> WEEK_DAYS = day -> (day.getDayOfWeek() != DayOfWeek.SATURDAY)
			&& (day.getDayOfWeek() != DayOfWeek.SUNDAY);
	private static final WorkloadPeriod TWO_WEEKS = new WorkloadPeriod(MONDAY, 2);

	private final WorkloadCalculator calculator = new WorkloadCalculator();

	@Test
	public void spreadsTheBudgetEvenlyOverTheWorkingDays() {
		// Monday to the next Friday: 10 working days, 5 in each week
		WorkloadTask task = task(MONDAY, MONDAY.plusDays(11), 40d, ANNA);

		assertArrayEquals(new double[] { 20d, 20d }, calculator.weeklyHoursPerResource(task, TWO_WEEKS), DELTA);
	}

	@Test
	public void sharesTheBudgetBetweenTheResources() {
		WorkloadTask task = task(MONDAY, MONDAY.plusDays(4), 40d, ANNA, BOB);

		Map<String, ResourceWorkload> workloads = calculator.compute(List.of(task), TWO_WEEKS);

		assertEquals(20d, workloads.get(ANNA).getHours(0), DELTA);
		assertEquals(20d, workloads.get(BOB).getHours(0), DELTA);
	}

	@Test
	public void keepsOnlyTheShareOfTheBudgetThatFallsInsideThePeriod() {
		// 10 working days, the first 5 before the period
		WorkloadTask task = task(MONDAY.minusDays(7), MONDAY.plusDays(4), 40d, ANNA);

		assertArrayEquals(new double[] { 20d, 0d }, calculator.weeklyHoursPerResource(task, TWO_WEEKS), DELTA);
	}

	@Test
	public void sumsTheTasksOfAResourceAndCountsThem() {
		WorkloadTask first = task(MONDAY, MONDAY.plusDays(4), 30d, ANNA);
		WorkloadTask second = task(MONDAY.plusDays(2), MONDAY.plusDays(2), 8d, ANNA);

		ResourceWorkload workload = calculator.compute(List.of(first, second), TWO_WEEKS).get(ANNA);

		assertEquals(38d, workload.getHours(0), DELTA);
		assertEquals(2, workload.getTaskCount(0));
		assertEquals(0, workload.getTaskCount(1));
	}

	@Test
	public void putsTheWholeBudgetOnTheFirstDayOfATaskWithoutWorkingDay() {
		LocalDate saturday = MONDAY.plusDays(5);
		WorkloadTask task = task(saturday, saturday.plusDays(1), 6d, ANNA);

		assertArrayEquals(new double[] { 6d, 0d }, calculator.weeklyHoursPerResource(task, TWO_WEEKS), DELTA);
	}

	@Test
	public void ignoresTasksWithoutBudgetResourceOrDates() {
		List<WorkloadTask> tasks = List.of(task(MONDAY, MONDAY.plusDays(4), null, ANNA), task(MONDAY, MONDAY.plusDays(4), 0d, ANNA),
				task(MONDAY, MONDAY.plusDays(4), 10d), task(null, MONDAY, 10d, ANNA), task(MONDAY.plusDays(4), MONDAY, 10d, ANNA));

		assertTrue(calculator.compute(tasks, TWO_WEEKS).isEmpty());
	}

	@Test
	public void ignoresTasksOutsideThePeriod() {
		WorkloadTask task = task(MONDAY.plusDays(14), MONDAY.plusDays(18), 40d, ANNA);

		assertTrue(calculator.compute(List.of(task), TWO_WEEKS).isEmpty());
	}

	@Test
	public void startsThePeriodOnTheMondayOfTheGivenDay() {
		WorkloadPeriod period = WorkloadPeriod.startingWeekOf(MONDAY.plusDays(3), 2);

		assertEquals(MONDAY, period.firstDay());
		assertEquals(MONDAY.plusDays(13), period.lastDay());
		assertEquals(1, period.weekIndex(MONDAY.plusDays(7)));
	}

	private WorkloadTask task(LocalDate start, LocalDate end, Double work, String... resources) {
		return new WorkloadTask("task", start, end, work, List.of(resources), WEEK_DAYS);
	}
}
