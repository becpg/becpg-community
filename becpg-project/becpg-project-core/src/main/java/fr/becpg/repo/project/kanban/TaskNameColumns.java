package fr.becpg.repo.project.kanban;

import java.util.List;

/**
 * The columns of the board grouped by task in progress.
 *
 * @param columns the most frequent task names, in the order of the project plans
 * @param otherCount the number of tasks in progress whose name has no column
 * @param truncated true when more tasks are in progress than the board reads
 */
public record TaskNameColumns(List<TaskNameColumn> columns, int otherCount, boolean truncated) {
}
