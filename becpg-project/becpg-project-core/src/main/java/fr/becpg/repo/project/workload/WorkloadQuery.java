package fr.becpg.repo.project.workload;

/**
 * What a user asks the workload plan for.
 *
 * @param period the weeks to report
 * @param siteId the site the tasks must belong to, null for the whole repository
 * @param group the authority name of the team to restrict the resources to, null for everybody
 */
public record WorkloadQuery(WorkloadPeriod period, String siteId, String group) {
}
