package fr.becpg.repo.project.kanban;

/**
 * One column of the board: the tasks in progress sharing a name.
 *
 * @param name the name of the tasks
 * @param count the number of tasks in progress with that name
 * @param position the average rank of those tasks in their projects
 */
public record TaskNameColumn(String name, int count, double position) {
}
