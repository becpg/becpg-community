package fr.becpg.repo.project.burnchart;

import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;

/**
 * Burn chart of one project or of a set of projects, rebuilt from the current state of their tasks:
 * the end date of a completed task is the day it was completed, its creation date the day it
 * entered the scope.
 */
public interface ProjectBurnChartService {

	/**
	 * Computes the chart of the projects the current user can read, up to the configured maximum.
	 *
	 * @param projectNodeRefs the projects, most relevant first
	 * @param unit what to count
	 * @return the chart and the number of projects it covers
	 */
	BurnChartReport getBurnChart(List<NodeRef> projectNodeRefs, BurnUnit unit);
}
