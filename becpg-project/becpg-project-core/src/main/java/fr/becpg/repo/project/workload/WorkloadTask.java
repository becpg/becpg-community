package fr.becpg.repo.project.workload;

import java.time.LocalDate;
import java.util.List;
import java.util.function.Predicate;

/**
 * What the workload computation needs to know about a task.
 *
 * @param id the task identifier
 * @param start the first day of the task
 * @param end the last day of the task
 * @param work the budgeted time, in hours
 * @param resources the identifiers of the resources sharing the work
 * @param workingDays tells whether a day is worked in the calendar of the task
 */
public record WorkloadTask(String id, LocalDate start, LocalDate end, Double work, List<String> resources, Predicate<LocalDate> workingDays) {

	/**
	 * A task carries a load when it has a budget, at least one resource and consistent dates.
	 *
	 * @return true when the task can be spread over its days
	 */
	public boolean isPlannable() {
		return (work != null) && (work > 0d) && (start != null) && (end != null) && !end.isBefore(start) && (resources != null)
				&& !resources.isEmpty();
	}
}
