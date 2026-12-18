package fr.becpg.repo.project.formulation;

import static org.junit.Assert.assertEquals;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Test;

import fr.becpg.repo.formulation.FormulateException;
import fr.becpg.repo.project.data.projectList.TaskListDataItem;
import fr.becpg.repo.project.data.projectList.TaskState;
import fr.becpg.repo.project.impl.DefaultWorkingDayProvider;
import fr.becpg.repo.project.impl.ProjectHelper;
import fr.becpg.repo.project.impl.WorkingDayProvider;

/**
 * Unit tests of the backward scheduling of a Planning project from its due date.
 */
public class PlanningTargetStartCalculatorTest {

	private static final String DATE_FORMAT = "dd/MM/yyyy";

	private static final String WEDNESDAY_2_DECEMBER = "02/12/2026";

	private static final String FRIDAY_4_DECEMBER = "04/12/2026";

	private static final String MONDAY_7_DECEMBER = "07/12/2026";

	private static final String MONDAY_14_DECEMBER = "14/12/2026";

	private static final String TUESDAY_15_DECEMBER = "15/12/2026";

	private static final String WEDNESDAY_16_DECEMBER = "16/12/2026";

	private static final String FRIDAY_18_DECEMBER = "18/12/2026";

	private static final int TWO_DAYS = 2;

	private static final int THREE_DAYS = 3;

	private static final int FOUR_DAYS = 4;

	private static final int FIVE_DAYS = 5;

	private final Map<TaskWrapper, WorkingDayProvider> calendars = new HashMap<>();

	private final PlanningTargetStartCalculator calculator = new PlanningTargetStartCalculator(
			task -> calendars.getOrDefault(task, new DefaultWorkingDayProvider()));

	private int taskCount = 0;

	@Test
	public void chainedTasksStartTheirTotalDurationBeforeTheDueDate() throws ParseException {
		TaskWrapper first = createTask(FIVE_DAYS);
		TaskWrapper last = createTask(FIVE_DAYS);
		link(first, last);

		assertEquals(parseDate(MONDAY_7_DECEMBER), calculator.calculate(parseDate(FRIDAY_18_DECEMBER), Set.of(first, last)));
	}

	@Test
	public void dayOffInTheCalendarOfALateTaskMovesTheStartEarlier() throws ParseException {
		TaskWrapper first = createTask(FIVE_DAYS);
		TaskWrapper last = createTask(FIVE_DAYS);
		link(first, last);
		calendars.put(last, new DaysOffProvider(WEDNESDAY_16_DECEMBER));

		assertEquals(parseDate(FRIDAY_4_DECEMBER), calculator.calculate(parseDate(FRIDAY_18_DECEMBER), Set.of(first, last)));
	}

	@Test
	public void longestParallelTaskGivesTheStart() throws ParseException {
		TaskWrapper longTask = createTask(FIVE_DAYS);
		TaskWrapper shortTask = createTask(TWO_DAYS);

		assertEquals(parseDate(MONDAY_14_DECEMBER), calculator.calculate(parseDate(FRIDAY_18_DECEMBER), Set.of(longTask, shortTask)));
	}

	@Test
	public void cancelledTaskTakesNoTime() throws ParseException {
		TaskWrapper first = createTask(FIVE_DAYS);
		TaskWrapper cancelled = createTask(THREE_DAYS);
		cancelled.getTask().setTaskState(TaskState.Cancelled);
		TaskWrapper last = createTask(FIVE_DAYS);
		link(first, cancelled);
		link(cancelled, last);

		assertEquals(parseDate(MONDAY_7_DECEMBER), calculator.calculate(parseDate(FRIDAY_18_DECEMBER), Set.of(first, cancelled, last)));
	}

	@Test
	public void successorStartingOnADayOffOfItsPredecessorCalendarIsNotOverrun() throws ParseException {
		TaskWrapper first = createTask(FIVE_DAYS);
		TaskWrapper last = createTask(FOUR_DAYS);
		link(first, last);
		calendars.put(first, new DaysOffProvider(TUESDAY_15_DECEMBER));

		assertEquals(parseDate(MONDAY_7_DECEMBER), calculator.calculate(parseDate(FRIDAY_18_DECEMBER), Set.of(first, last)));
	}

	@Test
	public void taskCancelledWhileInProgressKeepsItsDuration() throws ParseException {
		TaskWrapper first = createTask(FIVE_DAYS);
		TaskWrapper cancelled = createTask(THREE_DAYS);
		cancelled.getTask().setTaskState(TaskState.Cancelled);
		cancelled.getTask().setPreviousTaskState(TaskState.InProgress);
		TaskWrapper last = createTask(FIVE_DAYS);
		link(first, cancelled);
		link(cancelled, last);

		assertEquals(parseDate(WEDNESDAY_2_DECEMBER), calculator.calculate(parseDate(FRIDAY_18_DECEMBER), Set.of(first, cancelled, last)));
	}

	@Test
	public void secondCalculationIgnoresTheTasksOfTheFirstOne() throws ParseException {
		TaskWrapper first = createTask(FIVE_DAYS);
		TaskWrapper last = createTask(FIVE_DAYS);
		link(first, last);
		calculator.calculate(parseDate(FRIDAY_18_DECEMBER), Set.of(first, last));

		assertEquals(parseDate(MONDAY_14_DECEMBER), calculator.calculate(parseDate(FRIDAY_18_DECEMBER), Set.of(createTask(FIVE_DAYS))));
	}

	@Test
	public void projectWithoutTaskStartsOnTheDueDate() throws ParseException {
		assertEquals(parseDate(FRIDAY_18_DECEMBER), calculator.calculate(parseDate(FRIDAY_18_DECEMBER), Set.of()));
	}

	@Test(expected = FormulateException.class)
	public void cyclicTasksAreRejected() throws ParseException {
		TaskWrapper first = createTask(FIVE_DAYS);
		TaskWrapper second = createTask(FIVE_DAYS);
		link(first, second);
		link(second, first);

		calculator.calculate(parseDate(FRIDAY_18_DECEMBER), Set.of(first, second));
	}

	private TaskWrapper createTask(int duration) {
		taskCount++;
		TaskWrapper wrapper = new TaskWrapper();
		wrapper.setTask(TaskListDataItem.build().withNodeRef(new NodeRef("workspace://SpacesStore/task-" + taskCount))
				.withTaskName("Task " + taskCount).withTaskState(TaskState.Planned).withDuration(duration));
		return wrapper;
	}

	private static void link(TaskWrapper previous, TaskWrapper next) {
		previous.getDescendants().add(next);
		next.getAncestors().add(previous);
	}

	private static Date parseDate(String date) throws ParseException {
		return ProjectHelper.removeTime(new SimpleDateFormat(DATE_FORMAT).parse(date));
	}

	/**
	 * Week ends and the given days are off.
	 */
	private static final class DaysOffProvider extends DefaultWorkingDayProvider {

		private final Set<String> daysOff;

		private DaysOffProvider(String... daysOff) {
			this.daysOff = Set.of(daysOff);
		}

		@Override
		public boolean isWorkingDay(Date date) {
			return super.isWorkingDay(date) && !daysOff.contains(new SimpleDateFormat(DATE_FORMAT).format(date));
		}
	}
}
