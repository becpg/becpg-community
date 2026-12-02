package fr.becpg.repo.project.burnchart;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Builds the series of a burn chart from the tasks of one or several projects. The scope grows when
 * tasks are added, the done series when they are completed, and the ideal line is the sum of the
 * straight lines going from the start to the due date of each project.
 */
public class BurnChartCalculator {

	private static final int DAYS_PER_WEEK = 7;
	private static final int MAX_POINTS = 60;

	/**
	 * Computes the chart.
	 *
	 * @param projects the projects to aggregate
	 * @param today the day after which nothing can be done yet
	 * @return the series, empty when no project has a date
	 */
	public BurnChart compute(Collection<BurnProject> projects, LocalDate today) {
		List<LocalDate> dates = buildDates(projects, today);
		double[] scope = new double[dates.size()];
		double[] done = new double[dates.size()];
		double[] ideal = new double[dates.size()];
		int lastDoneIndex = -1;
		for (int i = 0; i < dates.size(); i++) {
			LocalDate date = dates.get(i);
			if (!date.isAfter(today)) {
				lastDoneIndex = i;
			}
			for (BurnProject project : projects) {
				scope[i] += weightAt(project, date, false);
				done[i] += date.isAfter(today) ? 0d : weightAt(project, date, true);
				ideal[i] += idealAt(project, date);
			}
		}
		return new BurnChart(dates, scope, done, ideal, lastDoneIndex);
	}

	private double weightAt(BurnProject project, LocalDate date, boolean completedOnly) {
		double weight = 0d;
		for (BurnTask task : project.tasks()) {
			LocalDate reference = completedOnly ? task.completed() : task.created();
			// a task without creation date has always been in the scope
			if (completedOnly ? ((reference != null) && !reference.isAfter(date)) : ((reference == null) || !reference.isAfter(date))) {
				weight += task.weight();
			}
		}
		return weight;
	}

	private double idealAt(BurnProject project, LocalDate date) {
		if ((project.start() == null) || (project.due() == null) || date.isBefore(project.start())) {
			return 0d;
		}
		long length = ChronoUnit.DAYS.between(project.start(), project.due());
		if ((length <= 0L) || !date.isBefore(project.due())) {
			return project.totalWeight();
		}
		return (project.totalWeight() * ChronoUnit.DAYS.between(project.start(), date)) / length;
	}

	private List<LocalDate> buildDates(Collection<BurnProject> projects, LocalDate today) {
		LocalDate first = null;
		LocalDate last = null;
		for (BurnProject project : projects) {
			first = earliest(first, project.start());
			last = latest(last, project.due());
			for (BurnTask task : project.tasks()) {
				first = earliest(first, task.created());
				last = latest(last, task.completed());
			}
		}
		List<LocalDate> dates = new ArrayList<>();
		if ((first == null) || (last == null)) {
			return dates;
		}
		last = (last.isBefore(today) && first.isBefore(today)) ? today : last;
		long step = stepInDays(first, last);
		for (LocalDate date = first; date.isBefore(last); date = date.plusDays(step)) {
			dates.add(date);
		}
		dates.add(last);
		return dates;
	}

	private long stepInDays(LocalDate first, LocalDate last) {
		long weeks = (ChronoUnit.DAYS.between(first, last) / DAYS_PER_WEEK) + 1;
		return DAYS_PER_WEEK * Math.max(1L, (long) Math.ceil((double) weeks / MAX_POINTS));
	}

	private LocalDate earliest(LocalDate current, LocalDate candidate) {
		return (candidate != null) && ((current == null) || candidate.isBefore(current)) ? candidate : current;
	}

	private LocalDate latest(LocalDate current, LocalDate candidate) {
		return (candidate != null) && ((current == null) || candidate.isAfter(current)) ? candidate : current;
	}
}
