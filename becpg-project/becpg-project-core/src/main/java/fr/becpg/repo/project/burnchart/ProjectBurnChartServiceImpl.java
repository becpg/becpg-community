package fr.becpg.repo.project.burnchart;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.util.StopWatch;

import fr.becpg.model.ProjectModel;
import fr.becpg.repo.ProjectRepoConsts;
import fr.becpg.repo.entity.EntityListDAO;
import fr.becpg.repo.project.data.projectList.TaskState;
import fr.becpg.repo.system.SystemConfigurationService;

/**
 * Reads the task lists straight from the repository, project by project.
 */
@Service("projectBurnChartService")
public class ProjectBurnChartServiceImpl implements ProjectBurnChartService {

	private static final Log logger = LogFactory.getLog(ProjectBurnChartServiceImpl.class);

	private static final String CONF_MAX_PROJECTS = "project.burnchart.maxProjects";
	private static final int FALLBACK_MAX_PROJECTS = 500;
	private static final ZoneId PROJECT_ZONE = ProjectRepoConsts.PROJECT_TIMEZONE.toZoneId();

	private final BurnChartCalculator calculator = new BurnChartCalculator();

	@Autowired
	private NodeService nodeService;

	@Autowired
	@Qualifier("PermissionService")
	private PermissionService permissionService;

	@Autowired
	private EntityListDAO entityListDAO;

	@Autowired
	private SystemConfigurationService systemConfigurationService;

	/** {@inheritDoc} */
	@Override
	public BurnChartReport getBurnChart(List<NodeRef> projectNodeRefs, BurnUnit unit) {
		StopWatch watch = new StopWatch();
		watch.start();
		int maxProjects = maxProjects();
		List<BurnProject> projects = new ArrayList<>();
		for (NodeRef projectNodeRef : projectNodeRefs) {
			if (projects.size() >= maxProjects) {
				break;
			}
			if (isReadableProject(projectNodeRef)) {
				projects.add(toBurnProject(projectNodeRef, unit));
			}
		}
		BurnChart chart = calculator.compute(projects, LocalDate.now(PROJECT_ZONE));
		watch.stop();
		if (logger.isDebugEnabled()) {
			logger.debug("Burn chart of " + projects.size() + " projects computed in " + watch.getTotalTimeMillis() + " ms");
		}
		return new BurnChartReport(chart, unit, projects.size(), projectNodeRefs.size());
	}

	private int maxProjects() {
		String value = systemConfigurationService.confValue(CONF_MAX_PROJECTS);
		try {
			return (value != null) && !value.isBlank() ? Integer.parseInt(value) : FALLBACK_MAX_PROJECTS;
		} catch (NumberFormatException e) {
			logger.warn("Invalid " + CONF_MAX_PROJECTS + ": " + value);
			return FALLBACK_MAX_PROJECTS;
		}
	}

	private boolean isReadableProject(NodeRef projectNodeRef) {
		return nodeService.exists(projectNodeRef) && ProjectModel.TYPE_PROJECT.equals(nodeService.getType(projectNodeRef))
				&& (permissionService.hasPermission(projectNodeRef, PermissionService.READ) == AccessStatus.ALLOWED);
	}

	private BurnProject toBurnProject(NodeRef projectNodeRef, BurnUnit unit) {
		List<BurnTask> tasks = new ArrayList<>();
		NodeRef listContainer = entityListDAO.getListContainer(projectNodeRef);
		NodeRef taskList = listContainer != null ? entityListDAO.getList(listContainer, ProjectModel.TYPE_TASK_LIST) : null;
		if (taskList != null) {
			for (NodeRef taskNodeRef : entityListDAO.getListItems(taskList, ProjectModel.TYPE_TASK_LIST)) {
				Map<QName, Serializable> properties = nodeService.getProperties(taskNodeRef);
				if (isInScope(properties)) {
					tasks.add(toBurnTask(properties, unit));
				}
			}
		}
		return new BurnProject(toLocalDate(nodeService.getProperty(projectNodeRef, ProjectModel.PROP_PROJECT_START_DATE)),
				toLocalDate(nodeService.getProperty(projectNodeRef, ProjectModel.PROP_PROJECT_DUE_DATE)), tasks);
	}

	/**
	 * A parent task only sums up its children, a cancelled or refused one is no longer to be done.
	 */
	private boolean isInScope(Map<QName, Serializable> properties) {
		String state = (String) properties.get(ProjectModel.PROP_TL_STATE);
		return !Boolean.TRUE.equals(properties.get(ProjectModel.PROP_TL_IS_GROUP)) && !TaskState.Cancelled.toString().equals(state)
				&& !TaskState.Refused.toString().equals(state);
	}

	private BurnTask toBurnTask(Map<QName, Serializable> properties, BurnUnit unit) {
		boolean isCompleted = TaskState.Completed.toString().equals(properties.get(ProjectModel.PROP_TL_STATE));
		LocalDate completed = isCompleted ? toLocalDate(properties.get(ProjectModel.PROP_TL_END)) : null;
		return new BurnTask(scopeEntry(properties, completed), completed, weight(properties, unit));
	}

	/**
	 * A task enters the scope when it is created, unless it started or was completed before: an
	 * imported or backdated task was already part of the project at that time.
	 */
	private LocalDate scopeEntry(Map<QName, Serializable> properties, LocalDate completed) {
		LocalDate entry = toLocalDate(properties.get(ContentModel.PROP_CREATED));
		for (LocalDate candidate : new LocalDate[] { toLocalDate(properties.get(ProjectModel.PROP_TL_START)), completed }) {
			if ((candidate != null) && ((entry == null) || candidate.isBefore(entry))) {
				entry = candidate;
			}
		}
		return entry;
	}

	private double weight(Map<QName, Serializable> properties, BurnUnit unit) {
		Serializable value = switch (unit) {
			case HOURS -> properties.get(ProjectModel.PROP_TL_WORK);
			case DAYS -> properties.get(ProjectModel.PROP_TL_DURATION);
			case TASKS -> 1d;
		};
		return value instanceof Number number ? number.doubleValue() : 0d;
	}

	private static LocalDate toLocalDate(Serializable date) {
		return date instanceof Date value ? value.toInstant().atZone(PROJECT_ZONE).toLocalDate() : null;
	}
}
