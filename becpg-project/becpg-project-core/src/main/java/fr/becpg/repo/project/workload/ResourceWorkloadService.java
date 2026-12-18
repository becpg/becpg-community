package fr.becpg.repo.project.workload;

import java.time.LocalDate;
import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;

/**
 * Weekly workload of the project resources, computed from the budgeted time of the tasks the
 * current user can read.
 */
public interface ResourceWorkloadService {

	/**
	 * Computes the workload plan.
	 *
	 * @param query the period and the optional site and team
	 * @return one row per resource carrying load during the period
	 */
	WorkloadReport getWorkload(WorkloadQuery query);

	/**
	 * Lists the tasks that load a resource during one week.
	 *
	 * @param resource the person or group
	 * @param weekStart any day of the week
	 * @param siteId the site the tasks must belong to, null for the whole repository
	 * @return the tasks, heaviest first
	 */
	List<WorkloadTaskDetail> getTasks(NodeRef resource, LocalDate weekStart, String siteId);

	/**
	 * @return the weekly capacity, in hours, of a person without a capacity of their own
	 */
	double getDefaultWeeklyCapacity();
}
