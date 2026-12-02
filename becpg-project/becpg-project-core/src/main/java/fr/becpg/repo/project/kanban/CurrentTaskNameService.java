package fr.becpg.repo.project.kanban;

/**
 * Tells which tasks the projects are currently on, to lay a board out with one column per task.
 */
public interface CurrentTaskNameService {

	/**
	 * Ranks the names of the tasks in progress the current user can read.
	 *
	 * @param siteId the site the projects belong to, null or blank for the whole repository
	 * @param mine true to keep the tasks assigned to the current user only
	 * @param maxColumns the maximum number of columns
	 * @return the columns of the board
	 */
	TaskNameColumns getCurrentTaskNames(String siteId, boolean mine, int maxColumns);
}
