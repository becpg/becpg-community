package fr.becpg.repo.project.burnchart;

import java.time.LocalDate;
import java.util.List;

/**
 * A project as a burn chart sees it.
 *
 * @param start the start date of the project, null when unknown
 * @param due the due date of the project, null when unknown
 * @param tasks the tasks in the scope of the project
 */
public record BurnProject(LocalDate start, LocalDate due, List<BurnTask> tasks) {

	/**
	 * @return the sum of the weights of the tasks
	 */
	public double totalWeight() {
		double total = 0d;
		for (BurnTask task : tasks) {
			total += task.weight();
		}
		return total;
	}
}
