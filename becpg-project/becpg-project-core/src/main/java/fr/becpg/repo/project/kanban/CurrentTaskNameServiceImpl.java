package fr.becpg.repo.project.kanban;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.PersonService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.ProjectModel;
import fr.becpg.repo.project.data.projectList.TaskState;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.security.SecurityService;
import fr.becpg.repo.system.SystemConfigurationService;

/**
 * Reads the tasks in progress through the search index, which applies the permissions of the
 * current user, then delegates the choice of the columns to {@link TaskNameRanking}.
 */
@Service("currentTaskNameService")
public class CurrentTaskNameServiceImpl implements CurrentTaskNameService {

	private static final Log logger = LogFactory.getLog(CurrentTaskNameServiceImpl.class);

	private static final String CONF_MAX_TASKS = "project.kanban.maxTasks";
	private static final int FALLBACK_MAX_TASKS = 20000;

	private final TaskNameRanking ranking = new TaskNameRanking();

	@Autowired
	private NodeService nodeService;

	@Autowired
	private PersonService personService;

	@Autowired
	private SecurityService securityService;

	@Autowired
	private SystemConfigurationService systemConfigurationService;

	/** {@inheritDoc} */
	@Override
	public TaskNameColumns getCurrentTaskNames(String siteId, boolean mine, int maxColumns) {
		int maxTasks = maxTasks();
		List<NodeRef> taskNodeRefs = findTasksInProgress(siteId, mine, maxTasks);
		List<CurrentTask> tasks = new ArrayList<>(taskNodeRefs.size());
		for (NodeRef taskNodeRef : taskNodeRefs) {
			tasks.add(toCurrentTask(nodeService.getProperties(taskNodeRef)));
		}
		TaskNameColumns columns = ranking.rank(tasks, maxColumns);
		if (logger.isDebugEnabled()) {
			logger.debug(columns.columns().size() + " task names ranked over " + tasks.size() + " tasks in progress");
		}
		return new TaskNameColumns(columns.columns(), columns.otherCount(), taskNodeRefs.size() >= maxTasks);
	}

	private List<NodeRef> findTasksInProgress(String siteId, boolean mine, int maxTasks) {
		if (securityService.computeAccessMode(null, ProjectModel.TYPE_PROJECT, ProjectModel.TYPE_TASK_LIST) == SecurityService.NONE_ACCESS) {
			return List.of();
		}
		BeCPGQueryBuilder queryBuilder = BeCPGQueryBuilder.createQuery().ofType(ProjectModel.TYPE_TASK_LIST).excludeDefaults()
				.andPropEquals(ProjectModel.PROP_TL_STATE, TaskState.InProgress.toString())
				.excludeProp(ProjectModel.PROP_TL_IS_EXCLUDE_FROM_SEARCH, Boolean.TRUE.toString())
				.excludeProp(ProjectModel.PROP_TL_IS_GROUP, Boolean.TRUE.toString()).inIndex().bulkFetchEnabled(true).maxResults(maxTasks);
		if (mine) {
			NodeRef currentUser = personService.getPerson(AuthenticationUtil.getFullyAuthenticatedUser());
			queryBuilder.andPropEquals(resourcesField(), currentUser.toString());
		}
		if ((siteId != null) && !siteId.isBlank()) {
			queryBuilder.inSite(siteId, null);
		}
		return queryBuilder.list();
	}

	/**
	 * Gives the field holding the resources of a task: the association itself on the OpenSearch index, which indexes it
	 * directly, its mirror property on Solr, which does not index associations.
	 *
	 * @return the association or its mirror property
	 */
	static QName resourcesField() {
		return BeCPGQueryBuilder.isIndexQuerySupported() ? ProjectModel.ASSOC_TL_RESOURCES : resourcesMirror();
	}

	@SuppressWarnings("removal")
	private static QName resourcesMirror() {
		return ProjectModel.PROP_TL_RESOURCES_ASSOC_INDEX;
	}

	private CurrentTask toCurrentTask(Map<QName, Serializable> properties) {
		Serializable position = properties.get(BeCPGModel.PROP_SORT);
		return new CurrentTask((String) properties.get(ProjectModel.PROP_TL_TASK_NAME), position instanceof Number rank ? rank.intValue() : 0);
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
}
