package fr.becpg.repo.project.kanban;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Chooses the columns of the board grouped by task in progress: the most frequent names get a
 * column, and the columns follow the order in which those tasks come in the project plans.
 */
public class TaskNameRanking {

	private static final Comparator<TaskNameColumn> MOST_FREQUENT_FIRST = Comparator.comparingInt(TaskNameColumn::count).reversed()
			.thenComparing(TaskNameColumn::name);
	private static final Comparator<TaskNameColumn> PLAN_ORDER = Comparator.comparingDouble(TaskNameColumn::position)
			.thenComparing(TaskNameColumn::name);

	/**
	 * Ranks the names of the tasks in progress.
	 *
	 * @param tasks the tasks in progress
	 * @param maxColumns the maximum number of columns
	 * @return the columns, and how many tasks are left without one
	 */
	public TaskNameColumns rank(Collection<CurrentTask> tasks, int maxColumns) {
		List<TaskNameColumn> byFrequency = new ArrayList<>(countByName(tasks));
		byFrequency.sort(MOST_FREQUENT_FIRST);
		List<TaskNameColumn> columns = new ArrayList<>(byFrequency.subList(0, Math.min(Math.max(maxColumns, 0), byFrequency.size())));
		int otherCount = 0;
		for (TaskNameColumn other : byFrequency.subList(columns.size(), byFrequency.size())) {
			otherCount += other.count();
		}
		columns.sort(PLAN_ORDER);
		return new TaskNameColumns(columns, otherCount, false);
	}

	private Collection<TaskNameColumn> countByName(Collection<CurrentTask> tasks) {
		Map<String, TaskNameColumn> columns = new LinkedHashMap<>();
		for (CurrentTask task : tasks) {
			if ((task.name() != null) && !task.name().isBlank()) {
				columns.merge(task.name(), new TaskNameColumn(task.name(), 1, task.position()), this::add);
			}
		}
		return columns.values();
	}

	private TaskNameColumn add(TaskNameColumn total, TaskNameColumn task) {
		int count = total.count() + task.count();
		return new TaskNameColumn(total.name(), count, ((total.position() * total.count()) + task.position()) / count);
	}
}
