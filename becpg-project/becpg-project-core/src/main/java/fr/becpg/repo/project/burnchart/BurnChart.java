package fr.becpg.repo.project.burnchart;

import java.time.LocalDate;
import java.util.List;

/**
 * The series of a burn-up chart, one value per date. A burn-down is the scope minus the done series.
 *
 * @param dates the dates of the points, in ascending order
 * @param scope the total work known at each date
 * @param done the work completed at each date, only filled up to {@code lastDoneIndex}
 * @param ideal the work a steady progress from start to due date would have completed
 * @param lastDoneIndex the index of the last point that is not in the future, -1 when all are
 */
public record BurnChart(List<LocalDate> dates, double[] scope, double[] done, double[] ideal, int lastDoneIndex) {
}
