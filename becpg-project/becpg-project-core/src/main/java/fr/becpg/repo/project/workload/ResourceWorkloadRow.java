package fr.becpg.repo.project.workload;

import org.alfresco.service.cmr.repository.NodeRef;

/**
 * One line of the workload plan: a person or a group, its weekly capacity and its load.
 *
 * @param nodeRef the person or group node
 * @param displayName the name shown to the user
 * @param group true when the resource is a group
 * @param capacity the weekly capacity, in hours
 * @param capacityEditable true when the current user may change the capacity
 * @param workload the weekly hours and task counts
 */
public record ResourceWorkloadRow(NodeRef nodeRef, String displayName, boolean group, double capacity, boolean capacityEditable,
		ResourceWorkload workload) {
}
