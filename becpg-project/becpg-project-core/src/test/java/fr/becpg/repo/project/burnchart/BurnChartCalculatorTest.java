package fr.becpg.repo.project.burnchart;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.Test;

/**
 * Unit tests of the burn chart series: scope, work done and ideal line.
 */
public class BurnChartCalculatorTest {

	private static final double DELTA = 0.0001d;
	private static final LocalDate START = LocalDate.of(2026, 11, 2);
	private static final LocalDate DUE = START.plusWeeks(4);
	private static final LocalDate TODAY = START.plusWeeks(2);

	private final BurnChartCalculator calculator = new BurnChartCalculator();

	@Test
	public void drawsOnePointPerWeekFromStartToDueDate() {
		BurnChart chart = calculator.compute(List.of(project(new BurnTask(START, null, 1d))), TODAY);

		assertEquals(5, chart.dates().size());
		assertEquals(START, chart.dates().get(0));
		assertEquals(DUE, chart.dates().get(4));
	}

	@Test
	public void countsATaskAsDoneFromItsCompletionDate() {
		BurnProject project = project(new BurnTask(START, START.plusWeeks(1), 3d), new BurnTask(START, null, 5d));

		BurnChart chart = calculator.compute(List.of(project), TODAY);

		assertEquals(0d, chart.done()[0], DELTA);
		assertEquals(3d, chart.done()[1], DELTA);
		assertEquals(3d, chart.done()[2], DELTA);
	}

	@Test
	public void stopsTheDoneSeriesToday() {
		BurnChart chart = calculator.compute(List.of(project(new BurnTask(START, START, 1d))), TODAY);

		assertEquals(2, chart.lastDoneIndex());
	}

	@Test
	public void growsTheScopeWhenATaskIsAddedLater() {
		BurnProject project = project(new BurnTask(START, null, 4d), new BurnTask(START.plusWeeks(1).plusDays(2), null, 2d));

		BurnChart chart = calculator.compute(List.of(project), TODAY);

		assertEquals(4d, chart.scope()[1], DELTA);
		assertEquals(6d, chart.scope()[2], DELTA);
		assertEquals(6d, chart.scope()[4], DELTA);
	}

	@Test
	public void drawsTheIdealLineStraightFromStartToDueDate() {
		BurnChart chart = calculator.compute(List.of(project(new BurnTask(START, null, 8d))), TODAY);

		assertEquals(0d, chart.ideal()[0], DELTA);
		assertEquals(4d, chart.ideal()[2], DELTA);
		assertEquals(8d, chart.ideal()[4], DELTA);
	}

	@Test
	public void sumsTheProjects() {
		BurnProject first = project(new BurnTask(START, START.plusWeeks(1), 2d));
		BurnProject second = project(new BurnTask(START, START.plusWeeks(2), 3d));

		BurnChart chart = calculator.compute(List.of(first, second), TODAY);

		assertEquals(5d, chart.scope()[0], DELTA);
		assertEquals(2d, chart.done()[1], DELTA);
		assertEquals(5d, chart.done()[2], DELTA);
	}

	@Test
	public void extendsTheChartToTodayWhenTheProjectIsOverdue() {
		BurnChart chart = calculator.compute(List.of(project(new BurnTask(START, null, 1d))), DUE.plusWeeks(2));

		assertEquals(DUE.plusWeeks(2), chart.dates().get(chart.dates().size() - 1));
		assertEquals(chart.dates().size() - 1, chart.lastDoneIndex());
	}

	@Test
	public void widensTheStepOfLongProjects() {
		BurnProject project = new BurnProject(START, START.plusYears(5), List.of(new BurnTask(START, null, 1d)));

		BurnChart chart = calculator.compute(List.of(project), TODAY);

		assertTrue(chart.dates().size() <= 61);
	}

	@Test
	public void returnsNoPointWithoutAnyDate() {
		BurnChart chart = calculator.compute(List.of(new BurnProject(null, null, List.of())), TODAY);

		assertTrue(chart.dates().isEmpty());
		assertEquals(-1, chart.lastDoneIndex());
	}

	private BurnProject project(BurnTask... tasks) {
		return new BurnProject(START, DUE, List.of(tasks));
	}
}
