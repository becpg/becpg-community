package fr.becpg.repo.project.workload;

import java.util.List;

/**
 * The workload plan of a period.
 *
 * @param period the weeks reported
 * @param rows the resources, sorted by name
 * @param taskCount the number of tasks read
 * @param truncated true when more tasks matched than the service reads in one request
 */
public record WorkloadReport(WorkloadPeriod period, List<ResourceWorkloadRow> rows, int taskCount, boolean truncated) {
}
