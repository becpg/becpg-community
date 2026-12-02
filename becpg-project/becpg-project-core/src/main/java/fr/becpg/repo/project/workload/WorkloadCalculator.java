package fr.becpg.repo.project.workload;

import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Spreads the budgeted time of tasks over their working days, then sums it per resource and per week.
 * The budget is split evenly between the working days of the task and between its resources. A task
 * without any working day keeps its whole budget on its first day.
 */
public class WorkloadCalculator {

	/**
	 * Computes the weekly workload of every resource assigned to the tasks.
	 *
	 * @param tasks the tasks to spread
	 * @param period the weeks to report
	 * @return the workload of each resource, in order of first appearance
	 */
	public Map<String, ResourceWorkload> compute(Collection<WorkloadTask> tasks, WorkloadPeriod period) {
		Map<String, ResourceWorkload> workloads = new LinkedHashMap<>();
		for (WorkloadTask task : tasks) {
			if (carriesLoad(task, period)) {
				double[] hours = weeklyHoursPerResource(task, period);
				for (String resource : task.resources()) {
					workloads.computeIfAbsent(resource, id -> new ResourceWorkload(id, period.weeks())).addTask(hours);
				}
			}
		}
		return workloads;
	}

	/**
	 * Computes the hours one resource of the task spends on it, week by week.
	 *
	 * @param task the task to spread
	 * @param period the weeks to report
	 * @return one value per week of the period
	 */
	public double[] weeklyHoursPerResource(WorkloadTask task, WorkloadPeriod period) {
		double[] hours = new double[period.weeks()];
		if (!carriesLoad(task, period)) {
			return hours;
		}
		long workingDays = countWorkingDays(task);
		double hoursPerDay = task.work() / Math.max(workingDays, 1L) / task.resources().size();
		LocalDate last = task.end().isAfter(period.lastDay()) ? period.lastDay() : task.end();
		LocalDate day = task.start().isBefore(period.firstDay()) ? period.firstDay() : task.start();
		for (; !day.isAfter(last); day = day.plusDays(1)) {
			if (isLoaded(task, day, workingDays)) {
				hours[period.weekIndex(day)] += hoursPerDay;
			}
		}
		return hours;
	}

	private boolean carriesLoad(WorkloadTask task, WorkloadPeriod period) {
		return task.isPlannable() && period.overlaps(task.start(), task.end());
	}

	private boolean isLoaded(WorkloadTask task, LocalDate day, long workingDays) {
		return workingDays == 0L ? day.equals(task.start()) : task.workingDays().test(day);
	}

	private long countWorkingDays(WorkloadTask task) {
		long count = 0L;
		for (LocalDate day = task.start(); !day.isAfter(task.end()); day = day.plusDays(1)) {
			if (task.workingDays().test(day)) {
				count++;
			}
		}
		return count;
	}
}
