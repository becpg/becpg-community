package fr.becpg.repo.project.formulation;

import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import fr.becpg.repo.formulation.FormulateException;
import fr.becpg.repo.project.data.projectList.TaskState;
import fr.becpg.repo.project.impl.ProjectHelper;
import fr.becpg.repo.project.impl.WorkingDayProvider;

/**
 * Computes the target start date of a project in Planning mode from its due date. Tasks are scheduled backward
 * from the due date, each one with its own calendar, so that the last task ends on the due date once the planned
 * dates are calculated forward from the returned start.
 *
 * Not thread-safe: create one instance per formulation.
 */
public class PlanningTargetStartCalculator {

	private static final String CYCLIC_DEPENDENCY_MESSAGE = "Cyclic dependency, algorithm stopped!";

	private final Function<TaskWrapper, WorkingDayProvider> providers;

	private final Map<TaskWrapper, Date> latestStarts = new HashMap<>();

	/**
	 * Creates a calculator.
	 *
	 * @param providers gives the working day provider of the calendar of a task
	 */
	public PlanningTargetStartCalculator(Function<TaskWrapper, WorkingDayProvider> providers) {
		this.providers = providers;
	}

	/**
	 * Computes the latest start of every task from the due date and returns the earliest of them.
	 *
	 * @param dueDate the due date of the project, without time
	 * @param tasks the tasks of the project
	 * @return the target start date of the project, the due date when no task is scheduled
	 * @throws FormulateException if the tasks depend on each other in a cycle
	 */
	public Date calculate(Date dueDate, Set<TaskWrapper> tasks) {
		latestStarts.clear();
		Set<TaskWrapper> remaining = scheduledTasks(tasks);
		while (!remaining.isEmpty()) {
			if (!scheduleReadyTasks(dueDate, remaining)) {
				throw new FormulateException(CYCLIC_DEPENDENCY_MESSAGE);
			}
		}
		Date targetStart = dueDate;
		for (Date latestStart : latestStarts.values()) {
			if (latestStart.before(targetStart)) {
				targetStart = latestStart;
			}
		}
		return targetStart;
	}

	private static Set<TaskWrapper> scheduledTasks(Set<TaskWrapper> tasks) {
		Set<TaskWrapper> scheduled = new HashSet<>();
		for (TaskWrapper task : tasks) {
			if ((task.getTask() != null) && !task.isParent()) {
				scheduled.add(task);
			}
		}
		return scheduled;
	}

	private boolean scheduleReadyTasks(Date dueDate, Set<TaskWrapper> remaining) {
		boolean progress = false;
		for (Iterator<TaskWrapper> it = remaining.iterator(); it.hasNext();) {
			TaskWrapper task = it.next();
			if (latestStarts.keySet().containsAll(scheduledSuccessors(task))) {
				latestStarts.put(task, calculateLatestStart(task, calculateLatestEnd(task, dueDate)));
				it.remove();
				progress = true;
			}
		}
		return progress;
	}

	private static Set<TaskWrapper> scheduledSuccessors(TaskWrapper task) {
		Set<TaskWrapper> successors = new HashSet<>();
		for (TaskWrapper descendant : task.getDescendants()) {
			if ((descendant.getTask() != null) && !descendant.isParent()) {
				successors.add(descendant);
			}
		}
		return successors;
	}

	/**
	 * The latest end of a task is the due date for a last task. Otherwise the forward planning starts a successor
	 * on the next working day of the calendar of its predecessor, so the predecessor must end before the last
	 * working day of its own calendar that is not after the latest start of each successor.
	 */
	private Date calculateLatestEnd(TaskWrapper task, Date dueDate) {
		WorkingDayProvider provider = providers.apply(task);
		Date latestEnd = null;
		for (TaskWrapper successor : scheduledSuccessors(task)) {
			Date successorStart = latestStarts.get(successor);
			Date lastWorkingDay = provider.isWorkingDay(successorStart) ? successorStart
					: ProjectHelper.calculatePrevEndDate(successorStart, provider);
			Date end = ProjectHelper.calculatePrevEndDate(lastWorkingDay, provider);
			if ((latestEnd == null) || end.before(latestEnd)) {
				latestEnd = end;
			}
		}
		return latestEnd != null ? latestEnd : dueDate;
	}

	/**
	 * As in the forward planning, a task cancelled before it started takes no time and a task without duration
	 * ends the day it starts.
	 */
	private Date calculateLatestStart(TaskWrapper task, Date latestEnd) {
		WorkingDayProvider provider = providers.apply(task);
		if (task.isCancelled() && !TaskState.InProgress.equals(task.getTask().getPreviousTaskState())) {
			return ProjectHelper.calculateNextStartDate(latestEnd, provider);
		}
		Integer duration = task.getDuration();
		return duration != null ? ProjectHelper.calculateStartDate(latestEnd, duration, provider) : latestEnd;
	}
}
