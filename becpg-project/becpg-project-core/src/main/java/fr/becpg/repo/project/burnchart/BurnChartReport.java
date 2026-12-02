package fr.becpg.repo.project.burnchart;

/**
 * A burn chart with what it covers.
 *
 * @param chart the series
 * @param unit the unit of the values
 * @param projectCount the number of projects aggregated
 * @param requestedProjects the number of projects asked for
 */
public record BurnChartReport(BurnChart chart, BurnUnit unit, int projectCount, int requestedProjects) {

	/**
	 * @return true when some of the requested projects were left out
	 */
	public boolean truncated() {
		return projectCount < requestedProjects;
	}
}
