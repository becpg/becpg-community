package fr.becpg.repo.project.kanban;

/**
 * What the board needs to know about a task in progress.
 *
 * @param name the name of the task
 * @param position the rank of the task in its project
 */
public record CurrentTask(String name, int position) {
}
