package fr.becpg.repo.project.workload;

/**
 * Hours and number of tasks of one resource, week by week.
 */
public class ResourceWorkload {

	private final String resource;
	private final double[] hours;
	private final int[] taskCounts;

	/**
	 * @param resource the resource identifier
	 * @param weeks the number of weeks of the period
	 */
	public ResourceWorkload(String resource, int weeks) {
		this.resource = resource;
		this.hours = new double[weeks];
		this.taskCounts = new int[weeks];
	}

	/**
	 * Adds the weekly hours of one task to the resource.
	 *
	 * @param taskHours the hours of the task for this resource, one value per week
	 */
	public void addTask(double[] taskHours) {
		for (int week = 0; week < hours.length; week++) {
			if (taskHours[week] > 0d) {
				hours[week] += taskHours[week];
				taskCounts[week]++;
			}
		}
	}

	/**
	 * @return the resource identifier
	 */
	public String getResource() {
		return resource;
	}

	/**
	 * @param week the zero-based index of a week
	 * @return the hours planned that week
	 */
	public double getHours(int week) {
		return hours[week];
	}

	/**
	 * @param week the zero-based index of a week
	 * @return the number of tasks carrying load that week
	 */
	public int getTaskCount(int week) {
		return taskCounts[week];
	}
}
