package fr.becpg.repo.project.workload;

import java.time.LocalDate;

import org.alfresco.service.cmr.repository.NodeRef;

/**
 * A task behind one cell of the workload plan.
 *
 * @param nodeRef the task
 * @param name the task name
 * @param projectNodeRef the project of the task
 * @param projectName the project name
 * @param state the task state
 * @param start the first day of the task
 * @param end the last day of the task
 * @param hours the hours the resource spends on the task during the week
 */
public record WorkloadTaskDetail(NodeRef nodeRef, String name, NodeRef projectNodeRef, String projectName, String state, LocalDate start,
		LocalDate end, double hours) {
}
