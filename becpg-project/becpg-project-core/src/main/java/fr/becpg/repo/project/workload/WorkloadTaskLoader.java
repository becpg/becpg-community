package fr.becpg.repo.project.workload;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import org.alfresco.repo.security.authority.AuthorityDAO;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.namespace.QName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.becpg.model.ProjectModel;
import fr.becpg.repo.ProjectRepoConsts;
import fr.becpg.repo.entity.EntityListDAO;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.project.CalendarService;
import fr.becpg.repo.project.ProjectService;
import fr.becpg.repo.project.data.ProjectState;
import fr.becpg.repo.project.data.projectList.TaskState;
import fr.becpg.repo.project.impl.CalendarWorkingDayProvider;
import fr.becpg.repo.project.impl.ProjectHelper;
import fr.becpg.repo.project.impl.WorkingDayProvider;

/**
 * Turns task nodes into {@link WorkloadTask}, from their current state in the repository: project roles are resolved to the people holding them,
 * working days come from the calendar of the project. A loader instance serves one request and keeps
 * what it reads about projects, calendars and authorities for the tasks that follow.
 */
@Service("workloadTaskLoader")
public class WorkloadTaskLoader {

	private static final ZoneId PROJECT_ZONE = ProjectRepoConsts.PROJECT_TIMEZONE.toZoneId();

	@Autowired
	private NodeService nodeService;

	@Autowired
	private EntityListDAO entityListDAO;

	@Autowired
	private AssociationService associationService;

	@Autowired
	private ProjectService projectService;

	@Autowired
	private CalendarService calendarService;

	@Autowired
	private AuthorityDAO authorityDAO;

	@Autowired
	@Qualifier("PermissionService")
	private PermissionService permissionService;

	/**
	 * Reads the tasks, leaving out those of cancelled projects and of projects the current user cannot read.
	 *
	 * @param taskNodeRefs the task nodes
	 * @return the tasks, keyed by node
	 */
	public Map<NodeRef, WorkloadTask> load(Collection<NodeRef> taskNodeRefs) {
		Session session = new Session();
		Map<NodeRef, WorkloadTask> tasks = HashMap.newHashMap(taskNodeRefs.size());
		for (NodeRef taskNodeRef : taskNodeRefs) {
			NodeRef projectNodeRef = session.project(taskNodeRef);
			if ((projectNodeRef != null) && session.isActive(projectNodeRef)) {
				Map<QName, Serializable> properties = nodeService.getProperties(taskNodeRef);
				if (carriesLoad(properties)) {
					tasks.put(taskNodeRef, toTask(taskNodeRef, projectNodeRef, properties, session));
				}
			}
		}
		return tasks;
	}

	/**
	 * The tasks come from the search index, which lags a few seconds behind the repository: a task
	 * cancelled, refused or turned into a parent task since then is left out on its current state.
	 */
	private boolean carriesLoad(Map<QName, Serializable> properties) {
		String state = (String) properties.get(ProjectModel.PROP_TL_STATE);
		return !TaskState.Cancelled.toString().equals(state) && !TaskState.Refused.toString().equals(state)
				&& !Boolean.TRUE.equals(properties.get(ProjectModel.PROP_TL_IS_GROUP))
				&& !Boolean.TRUE.equals(properties.get(ProjectModel.PROP_TL_IS_MILESTONE));
	}

	private WorkloadTask toTask(NodeRef taskNodeRef, NodeRef projectNodeRef, Map<QName, Serializable> properties, Session session) {
		return new WorkloadTask(taskNodeRef.toString(), toLocalDate(properties.get(ProjectModel.PROP_TL_START)),
				toLocalDate(properties.get(ProjectModel.PROP_TL_END)), (Double) properties.get(ProjectModel.PROP_TL_WORK),
				session.resolveResources(taskNodeRef, projectNodeRef, properties), session.workingDays(projectNodeRef));
	}

	private static LocalDate toLocalDate(Serializable date) {
		return date instanceof Date value ? value.toInstant().atZone(PROJECT_ZONE).toLocalDate() : null;
	}

	/**
	 * Request-scoped memory of what has been read about projects, calendars and authorities.
	 */
	private class Session {

		private final Map<NodeRef, NodeRef> projectsByTaskList = new HashMap<>();
		private final Map<NodeRef, Boolean> activeProjects = new HashMap<>();
		private final Map<NodeRef, Predicate<LocalDate>> projectCalendars = new HashMap<>();
		private final Map<NodeRef, Predicate<LocalDate>> calendars = new HashMap<>();
		private final Map<NodeRef, Boolean> roles = new HashMap<>();
		private final Predicate<LocalDate> defaultCalendar = memoize(new CalendarWorkingDayProvider(calendarService, null));

		/**
		 * The tasks of a project share the same parent list: the project is looked up once per list.
		 */
		NodeRef project(NodeRef taskNodeRef) {
			NodeRef taskList = nodeService.getPrimaryParent(taskNodeRef).getParentRef();
			return projectsByTaskList.computeIfAbsent(taskList, list -> entityListDAO.getEntity(taskNodeRef));
		}

		/**
		 * A task can stay readable while its project no longer is, for instance while a change of
		 * permissions is still spreading down the project: such a task is left out with its project.
		 */
		boolean isActive(NodeRef projectNodeRef) {
			return activeProjects.computeIfAbsent(projectNodeRef,
					project -> (permissionService.hasPermission(project, PermissionService.READ) == AccessStatus.ALLOWED)
							&& !ProjectState.Cancelled.toString().equals(nodeService.getProperty(project, ProjectModel.PROP_PROJECT_STATE)));
		}

		Predicate<LocalDate> workingDays(NodeRef projectNodeRef) {
			return projectCalendars.computeIfAbsent(projectNodeRef, project -> {
				NodeRef calendar = associationService.getTargetAssoc(project, ProjectModel.ASSOC_PROJECT_CALENDAR);
				return calendar == null ? defaultCalendar
						: calendars.computeIfAbsent(calendar, ref -> memoize(new CalendarWorkingDayProvider(calendarService, ref)));
			});
		}

		List<String> resolveResources(NodeRef taskNodeRef, NodeRef projectNodeRef, Map<QName, Serializable> properties) {
			List<String> resources = new ArrayList<>();
			for (NodeRef resource : readResources(taskNodeRef, properties)) {
				if (isRole(resource)) {
					projectService.extractResources(projectNodeRef, List.of(resource)).forEach(person -> resources.add(person.toString()));
				} else {
					resources.add(resource.toString());
				}
			}
			return resources;
		}

		private boolean isRole(NodeRef resource) {
			return roles.computeIfAbsent(resource, ref -> ProjectHelper.isRoleAuhtority(authorityDAO.getAuthorityName(ref)));
		}

		@SuppressWarnings("unchecked")
		private List<NodeRef> readResources(NodeRef taskNodeRef, Map<QName, Serializable> properties) {
			Serializable index = properties.get(ProjectModel.PROP_TL_RESOURCES_ASSOC_INDEX);
			if (index instanceof List<?> indexed) {
				return (List<NodeRef>) indexed;
			}
			if (index instanceof NodeRef single) {
				return List.of(single);
			}
			return associationService.getTargetAssocs(taskNodeRef, ProjectModel.ASSOC_TL_RESOURCES);
		}

		private Predicate<LocalDate> memoize(WorkingDayProvider provider) {
			Map<LocalDate, Boolean> days = new HashMap<>();
			return day -> days.computeIfAbsent(day, date -> provider.isWorkingDay(Date.from(date.atStartOfDay(PROJECT_ZONE).toInstant())));
		}
	}
}
