package fr.becpg.repo.project.workload;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.security.authority.AuthorityDAO;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.AuthorityService;
import org.alfresco.service.cmr.security.AuthorityType;
import org.alfresco.service.cmr.security.PermissionService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.util.StopWatch;

import fr.becpg.model.ProjectModel;
import fr.becpg.repo.entity.EntityListDAO;
import fr.becpg.repo.project.TaskResourcesSearchField;
import fr.becpg.repo.project.data.projectList.TaskState;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.security.SecurityService;
import fr.becpg.repo.system.SystemConfigurationService;

/**
 * Reads the tasks overlapping the period through the search index, which applies the permissions of
 * the current user, then delegates the spreading to {@link WorkloadCalculator}.
 */
@Service("resourceWorkloadService")
public class ResourceWorkloadServiceImpl implements ResourceWorkloadService {

	private static final Log logger = LogFactory.getLog(ResourceWorkloadServiceImpl.class);

	private static final String CONF_DEFAULT_CAPACITY = "project.workload.defaultWeeklyCapacity";
	private static final String CONF_MAX_TASKS = "project.workload.maxTasks";
	private static final double FALLBACK_CAPACITY = 35d;
	private static final int FALLBACK_MAX_TASKS = 50000;
	private static final int ONE_WEEK = 1;
	private static final long SEARCH_MARGIN_DAYS = 1L;
	private static final String RANGE_MIN = "MIN";
	private static final String RANGE_MAX = "MAX";
	private static final String MIN_WORK = "0.01";

	private final WorkloadCalculator calculator = new WorkloadCalculator();

	@Autowired
	private NodeService nodeService;

	@Autowired
	@Qualifier("AuthorityService")
	private AuthorityService authorityService;

	@Autowired
	private AuthorityDAO authorityDAO;

	@Autowired
	@Qualifier("PermissionService")
	private PermissionService permissionService;

	@Autowired
	private EntityListDAO entityListDAO;

	@Autowired
	private SecurityService securityService;

	@Autowired
	private SystemConfigurationService systemConfigurationService;

	@Autowired
	private WorkloadTaskLoader taskLoader;

	/** {@inheritDoc} */
	@Override
	public WorkloadReport getWorkload(WorkloadQuery query) {
		StopWatch watch = new StopWatch();
		watch.start();
		int maxTasks = maxTasks();
		List<NodeRef> taskNodeRefs = findTasks(query.period(), query.siteId(), null, maxTasks);
		Map<NodeRef, WorkloadTask> tasks = taskLoader.load(taskNodeRefs);
		Map<String, ResourceWorkload> workloads = calculator.compute(tasks.values(), query.period());
		List<ResourceWorkloadRow> rows = toRows(workloads, teamMembers(query.group()));
		watch.stop();
		if (logger.isDebugEnabled()) {
			logger.debug("Workload of " + rows.size() + " resources over " + tasks.size() + " tasks computed in " + watch.getTotalTimeMillis()
					+ " ms");
		}
		return new WorkloadReport(query.period(), rows, tasks.size(), taskNodeRefs.size() >= maxTasks);
	}

	/** {@inheritDoc} */
	@Override
	public List<WorkloadTaskDetail> getTasks(NodeRef resource, LocalDate weekStart, String siteId) {
		WorkloadPeriod week = WorkloadPeriod.startingWeekOf(weekStart, ONE_WEEK);
		NodeRef indexedResource = isGroup(resource) ? resource : null;
		Map<NodeRef, WorkloadTask> tasks = taskLoader.load(findTasks(week, siteId, indexedResource, maxTasks()));
		List<WorkloadTaskDetail> details = new ArrayList<>();
		for (Map.Entry<NodeRef, WorkloadTask> entry : tasks.entrySet()) {
			double hours = calculator.weeklyHoursPerResource(entry.getValue(), week)[0];
			if ((hours > 0d) && entry.getValue().resources().contains(resource.toString())) {
				details.add(toDetail(entry.getKey(), entry.getValue(), hours));
			}
		}
		details.sort(Comparator.comparingDouble(WorkloadTaskDetail::hours).reversed());
		return details;
	}

	/** {@inheritDoc} */
	@Override
	public double getDefaultWeeklyCapacity() {
		String value = systemConfigurationService.confValue(CONF_DEFAULT_CAPACITY);
		try {
			return (value != null) && !value.isBlank() ? Double.parseDouble(value) : FALLBACK_CAPACITY;
		} catch (NumberFormatException e) {
			logger.warn("Invalid " + CONF_DEFAULT_CAPACITY + ": " + value);
			return FALLBACK_CAPACITY;
		}
	}

	private int maxTasks() {
		String value = systemConfigurationService.confValue(CONF_MAX_TASKS);
		try {
			return (value != null) && !value.isBlank() ? Integer.parseInt(value) : FALLBACK_MAX_TASKS;
		} catch (NumberFormatException e) {
			logger.warn("Invalid " + CONF_MAX_TASKS + ": " + value);
			return FALLBACK_MAX_TASKS;
		}
	}

	/**
	 * A project role is not indexed under the person holding it: only a group can narrow the search.
	 * The search reads a date-only upper bound as the start of that day, in the time zone of the
	 * server: the window is one day wider on each side, the calculator keeps the exact days.
	 */
	private List<NodeRef> findTasks(WorkloadPeriod period, String siteId, NodeRef indexedResource, int maxTasks) {
		if (securityService.computeAccessMode(null, ProjectModel.TYPE_PROJECT, ProjectModel.TYPE_TASK_LIST) == SecurityService.NONE_ACCESS) {
			return List.of();
		}
		BeCPGQueryBuilder queryBuilder = BeCPGQueryBuilder.createQuery().ofType(ProjectModel.TYPE_TASK_LIST).excludeDefaults()
				.andBetween(ProjectModel.PROP_TL_START, RANGE_MIN, period.lastDay().plusDays(SEARCH_MARGIN_DAYS).toString())
				.andBetween(ProjectModel.PROP_TL_END, period.firstDay().minusDays(SEARCH_MARGIN_DAYS).toString(), RANGE_MAX)
				.andBetween(ProjectModel.PROP_TL_WORK, MIN_WORK, RANGE_MAX)
				.excludeProp(ProjectModel.PROP_TL_STATE, TaskState.Cancelled.toString())
				.excludeProp(ProjectModel.PROP_TL_STATE, TaskState.Refused.toString())
				.excludeProp(ProjectModel.PROP_TL_IS_GROUP, Boolean.TRUE.toString())
				.excludeProp(ProjectModel.PROP_TL_IS_MILESTONE, Boolean.TRUE.toString()).inIndex().bulkFetchEnabled(true)
				.maxResults(maxTasks);
		if (indexedResource != null) {
			queryBuilder.andPropEquals(TaskResourcesSearchField.get(), indexedResource.toString());
		}
		if ((siteId != null) && !siteId.isBlank()) {
			queryBuilder.inSite(siteId, null);
		}
		return queryBuilder.list();
	}

	private Set<String> teamMembers(String group) {
		if ((group == null) || group.isBlank()) {
			return Set.of();
		}
		Set<String> members = new HashSet<>();
		addAuthority(members, group);
		for (String user : authorityService.getContainedAuthorities(AuthorityType.USER, group, false)) {
			addAuthority(members, user);
		}
		return members;
	}

	private void addAuthority(Set<String> members, String authorityName) {
		NodeRef authority = authorityDAO.getAuthorityNodeRefOrNull(authorityName);
		if (authority != null) {
			members.add(authority.toString());
		}
	}

	private List<ResourceWorkloadRow> toRows(Map<String, ResourceWorkload> workloads, Set<String> team) {
		double defaultCapacity = getDefaultWeeklyCapacity();
		List<ResourceWorkloadRow> rows = new ArrayList<>();
		for (ResourceWorkload workload : workloads.values()) {
			NodeRef resource = new NodeRef(workload.getResource());
			if ((team.isEmpty() || team.contains(workload.getResource())) && nodeService.exists(resource)) {
				rows.add(toRow(resource, workload, defaultCapacity));
			}
		}
		rows.sort(Comparator.comparing(ResourceWorkloadRow::displayName, String.CASE_INSENSITIVE_ORDER));
		return rows;
	}

	private ResourceWorkloadRow toRow(NodeRef resource, ResourceWorkload workload, double defaultCapacity) {
		if (isGroup(resource)) {
			String groupName = authorityDAO.getAuthorityName(resource);
			double capacity = 0d;
			for (String user : authorityService.getContainedAuthorities(AuthorityType.USER, groupName, false)) {
				capacity += personCapacity(authorityDAO.getAuthorityNodeRefOrNull(user), defaultCapacity);
			}
			return new ResourceWorkloadRow(resource, authorityService.getAuthorityDisplayName(groupName), true, capacity, false, workload);
		}
		return new ResourceWorkloadRow(resource, personName(resource), false, personCapacity(resource, defaultCapacity),
				canEditCapacity(resource), workload);
	}

	/**
	 * The capacity is a property of the person: whoever may write that node may change it.
	 */
	private boolean canEditCapacity(NodeRef person) {
		return permissionService.hasPermission(person, PermissionService.WRITE_PROPERTIES) == AccessStatus.ALLOWED;
	}

	private boolean isGroup(NodeRef resource) {
		return ContentModel.TYPE_AUTHORITY_CONTAINER.equals(nodeService.getType(resource));
	}

	private double personCapacity(NodeRef person, double defaultCapacity) {
		Double capacity = person != null ? (Double) nodeService.getProperty(person, ProjectModel.PROP_WEEKLY_CAPACITY) : null;
		return capacity != null ? capacity : defaultCapacity;
	}

	private String personName(NodeRef person) {
		String firstName = (String) nodeService.getProperty(person, ContentModel.PROP_FIRSTNAME);
		String lastName = (String) nodeService.getProperty(person, ContentModel.PROP_LASTNAME);
		String fullName = ((firstName != null ? firstName : "") + " " + (lastName != null ? lastName : "")).trim();
		return fullName.isEmpty() ? (String) nodeService.getProperty(person, ContentModel.PROP_USERNAME) : fullName;
	}

	private WorkloadTaskDetail toDetail(NodeRef taskNodeRef, WorkloadTask task, double hours) {
		NodeRef projectNodeRef = entityListDAO.getEntity(taskNodeRef);
		return new WorkloadTaskDetail(taskNodeRef, (String) nodeService.getProperty(taskNodeRef, ProjectModel.PROP_TL_TASK_NAME), projectNodeRef,
				(String) nodeService.getProperty(projectNodeRef, ContentModel.PROP_NAME),
				(String) nodeService.getProperty(taskNodeRef, ProjectModel.PROP_TL_STATE), task.start(), task.end(), hours);
	}
}
