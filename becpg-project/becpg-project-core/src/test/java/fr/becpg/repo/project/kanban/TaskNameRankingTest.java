package fr.becpg.repo.project.kanban;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * Unit tests of the choice and of the order of the columns of the board grouped by task in progress.
 */
public class TaskNameRankingTest {

	private static final String BRIEF = "Brief";
	private static final String DEVELOPMENT = "Development";
	private static final String VALIDATION = "Validation";
	private static final String LAUNCH = "Launch";

	private final TaskNameRanking ranking = new TaskNameRanking();

	@Test
	public void columnsFollowTheOrderOfTheProjectPlans() {
		List<CurrentTask> tasks = tasks(VALIDATION, 30, 3);
		tasks.addAll(tasks(BRIEF, 10, 1));
		tasks.addAll(tasks(DEVELOPMENT, 20, 2));

		TaskNameColumns columns = ranking.rank(tasks, 10);

		assertEquals(List.of(BRIEF, DEVELOPMENT, VALIDATION), names(columns));
	}

	@Test
	public void tasksSharingANameAreCountedTogether() {
		TaskNameColumns columns = ranking.rank(tasks(BRIEF, 10, 4), 10);

		assertEquals(1, columns.columns().size());
		assertEquals(4, columns.columns().get(0).count());
	}

	@Test
	public void theLeastFrequentNamesAreLeftToTheOtherColumn() {
		List<CurrentTask> tasks = tasks(BRIEF, 10, 5);
		tasks.addAll(tasks(DEVELOPMENT, 20, 4));
		tasks.addAll(tasks(VALIDATION, 30, 2));
		tasks.addAll(tasks(LAUNCH, 40, 1));

		TaskNameColumns columns = ranking.rank(tasks, 2);

		assertEquals(List.of(BRIEF, DEVELOPMENT), names(columns));
		assertEquals(3, columns.otherCount());
	}

	@Test
	public void theAveragePositionOrdersNamesUsedAtDifferentRanks() {
		List<CurrentTask> tasks = tasks(VALIDATION, 10, 1);
		tasks.addAll(tasks(VALIDATION, 50, 1));
		tasks.addAll(tasks(DEVELOPMENT, 20, 1));

		TaskNameColumns columns = ranking.rank(tasks, 10);

		assertEquals(List.of(DEVELOPMENT, VALIDATION), names(columns));
	}

	@Test
	public void tasksWithoutANameGetNoColumn() {
		List<CurrentTask> tasks = tasks(null, 10, 2);
		tasks.addAll(tasks(" ", 10, 1));

		TaskNameColumns columns = ranking.rank(tasks, 10);

		assertTrue(columns.columns().isEmpty());
		assertEquals(0, columns.otherCount());
	}

	private List<CurrentTask> tasks(String name, int position, int count) {
		List<CurrentTask> tasks = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			tasks.add(new CurrentTask(name, position));
		}
		return tasks;
	}

	private List<String> names(TaskNameColumns columns) {
		List<String> names = new ArrayList<>();
		for (TaskNameColumn column : columns.columns()) {
			names.add(column.name());
		}
		return names;
	}
}
