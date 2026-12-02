package fr.becpg.repo.project.burnchart;

import java.time.LocalDate;

/**
 * A task as a burn chart sees it.
 *
 * @param created the day the task entered the scope of its project
 * @param completed the day the task was completed, null while it is not
 * @param weight what the task counts for, in the unit of the chart
 */
public record BurnTask(LocalDate created, LocalDate completed, double weight) {
}
