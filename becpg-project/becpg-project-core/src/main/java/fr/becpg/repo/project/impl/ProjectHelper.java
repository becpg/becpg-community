/*******************************************************************************
 * Copyright (C) 2010-2026 beCPG.
 *
 * This file is part of beCPG
 *
 * beCPG is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * beCPG is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License along with beCPG. If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.repo.project.impl;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.lang.NonNull;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.ProjectModel;
import fr.becpg.repo.ProjectRepoConsts;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.project.ProjectActivityService;
import fr.becpg.repo.project.data.ProjectData;
import fr.becpg.repo.project.data.ProjectState;
import fr.becpg.repo.project.data.projectList.DeliverableListDataItem;
import fr.becpg.repo.project.data.projectList.DeliverableScriptOrder;
import fr.becpg.repo.project.data.projectList.DeliverableState;
import fr.becpg.repo.project.data.projectList.TaskListDataItem;
import fr.becpg.repo.project.data.projectList.TaskManualDate;
import fr.becpg.repo.project.data.projectList.TaskState;
import fr.becpg.repo.project.formulation.TaskWrapper;

/**
 * <p>ProjectHelper class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
@SuppressWarnings("deprecation")
public class ProjectHelper {

	/**
	 * <p>Constructor for ProjectHelper.</p>
	 */
	private ProjectHelper() {
		//Do Nothing
	}

	/** Constant <code>DURATION_DEFAULT=1</code> */
	private static final int DURATION_DEFAULT = 1;
	/** Constant <code>DURATION_NEXT_DAY=2</code> */
	private static final int DURATION_NEXT_DAY = 2;
	/** Constant <code>MAX_ITERATIONS=366</code> */
	private static final int MAX_ITERATIONS = 366;

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(ProjectHelper.class);

	/**
	 * <p>isOnHold.</p>
	 *
	 * @param projectData a {@link fr.becpg.repo.project.data.ProjectData} object.
	 * @return a boolean.
	 */
	public static boolean isOnHold(ProjectData projectData) {
		return projectData.getAspects().contains(ContentModel.ASPECT_CHECKED_OUT)
				|| projectData.getAspects().contains(ContentModel.ASPECT_WORKING_COPY)
				|| projectData.getAspects().contains(BeCPGModel.ASPECT_COMPOSITE_VERSION)
				|| ProjectState.Cancelled.equals(projectData.getProjectState()) || ProjectState.OnHold.equals(projectData.getProjectState());
	}

	/*
	 * Return all tasks including subproject tasks exclude groups
	 */
	/**
	 * <p>getNextTasks.</p>
	 *
	 * @param projectData a {@link fr.becpg.repo.project.data.ProjectData} object.
	 * @param taskListNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 * @return a {@link java.util.List} object.
	 */
	@Deprecated
	public static List<TaskListDataItem> getNextTasks(ProjectData projectData, NodeRef taskListNodeRef) {

		List<TaskListDataItem> taskList = new ArrayList<>();
		if (projectData.getTaskList() != null) {
			for (TaskListDataItem p : projectData.getTaskList()) {
				// taskNodeRef is null when we start project
				if (p.getPrevTasks().contains(taskListNodeRef) || ((taskListNodeRef == null)
						&& ((p.getIsGroup() == null) || !p.getIsGroup() || (p.getSubProject() != null)) && p.getPrevTasks().isEmpty())) {
					taskList.add(p);
				}
			}
		}
		return taskList;
	}

	/**
	 * <p>getPrevTasks.</p>
	 *
	 * @param projectData a {@link fr.becpg.repo.project.data.ProjectData} object.
	 * @param taskListDataItem a {@link fr.becpg.repo.project.data.projectList.TaskListDataItem} object.
	 * @return a {@link java.util.List} object.
	 */
	private static List<TaskListDataItem> getPrevTasks(ProjectData projectData, TaskListDataItem taskListDataItem) {

		List<TaskListDataItem> taskList = new ArrayList<>();
		if (taskListDataItem.getPrevTasks() != null) {
			for (TaskListDataItem p : projectData.getTaskList()) {
				if (taskListDataItem.getPrevTasks().contains(p.getNodeRef())) {
					taskList.add(p);
				}
			}
		}
		return taskList;
	}

	/**
	 * <p>getBrethrenTask.</p>
	 *
	 * @param projectData a {@link fr.becpg.repo.project.data.ProjectData} object.
	 * @param nextTask a {@link fr.becpg.repo.project.data.projectList.TaskListDataItem} object.
	 * @return a {@link java.util.List} object.
	 */
	public static List<TaskListDataItem> getBrethrenTask(ProjectData projectData, TaskListDataItem nextTask) {
		List<TaskListDataItem> taskList = new ArrayList<>();
		for (TaskListDataItem t : projectData.getTaskList()) {
			for (NodeRef taskListNodeRef : t.getPrevTasks()) {
				if (!taskList.contains(t) && nextTask.getPrevTasks().contains(taskListNodeRef)
						&& (((t.getParent() != null) && t.getParent().equals(nextTask.getParent()))
								|| ((t.getParent() == null) && (nextTask.getParent() == null)))) {
					taskList.add(t);
				}
			}
		}
		return taskList;
	}

	/**
	 * <p>isPreviousTask.</p>
	 *
	 * @param project a {@link fr.becpg.repo.project.data.ProjectData} object
	 * @param taskNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a boolean
	 */
	public static boolean isPreviousTask(ProjectData project, NodeRef taskNodeRef) {
		for (TaskListDataItem otherTask : project.getTaskList()) {
			if (otherTask.getPrevTasks().contains(taskNodeRef)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * <p>reOpenRefusePath.</p>
	 *
	 * @param projectData a {@link fr.becpg.repo.project.data.ProjectData} object.
	 * @param nextTask a {@link fr.becpg.repo.project.data.projectList.TaskListDataItem} object.
	 * @param refusedTask a {@link fr.becpg.repo.project.data.projectList.TaskListDataItem} object.
	 * @param refusedTasksToReopen a {@link java.util.List} object.
	 * @param projectActivityService a {@link fr.becpg.repo.project.ProjectActivityService} object.
	 */
	public static void reOpenRefusePath(ProjectData projectData, TaskListDataItem nextTask, TaskListDataItem refusedTask,
			List<NodeRef> refusedTasksToReopen, ProjectActivityService projectActivityService) {

		if (nextTask.equals(refusedTask)) {
			setTaskState(nextTask, TaskState.InProgress, projectActivityService);
			reOpenDeliverables(projectData, nextTask);

		} else {
			reOpenRefusedTask(projectData, nextTask, refusedTasksToReopen, projectActivityService);
			// Reopen brethen
			for (TaskListDataItem brotherTask : getBrethrenTask(projectData, nextTask)) {
				reOpenRefusedTask(projectData, brotherTask, refusedTasksToReopen, projectActivityService);
			}

			for (TaskListDataItem prevTask : getPrevTasks(projectData, nextTask)) {
				reOpenRefusePath(projectData, prevTask, refusedTask, refusedTasksToReopen, projectActivityService);
			}

		}

	}

	/**
	 * <p>reOpenRefusedTask.</p>
	 *
	 * @param projectData a {@link fr.becpg.repo.project.data.ProjectData} object
	 * @param nextTask a {@link fr.becpg.repo.project.data.projectList.TaskListDataItem} object
	 * @param refusedTasksToReopen a {@link java.util.List} object
	 * @param projectActivityService a {@link fr.becpg.repo.project.ProjectActivityService} object
	 */
	private static void reOpenRefusedTask(ProjectData projectData, TaskListDataItem nextTask, List<NodeRef> refusedTasksToReopen,
			ProjectActivityService projectActivityService) {

		if ((refusedTasksToReopen == null) || refusedTasksToReopen.isEmpty() || refusedTasksToReopen.contains(nextTask.getNodeRef())) {
			if (!TaskState.Refused.equals(nextTask.getTaskState())) {
				setTaskState(nextTask, TaskState.Planned, projectActivityService);
			} else {
				nextTask.setIsRefused(true);
			}
			reOpenDeliverables(projectData, nextTask);
		} else if (TaskState.Refused.equals(nextTask.getTaskState())) {
			nextTask.setIsRefused(true);
			reOpenDeliverables(projectData, nextTask);
		}
	}

	/**
	 * <p>reOpenDeliverables.</p>
	 *
	 * @param projectData a {@link fr.becpg.repo.project.data.ProjectData} object
	 * @param nextTask a {@link fr.becpg.repo.project.data.projectList.TaskListDataItem} object
	 */
	private static void reOpenDeliverables(ProjectData projectData, TaskListDataItem nextTask) {
		List<DeliverableListDataItem> nextDeliverables = ProjectHelper.getDeliverables(projectData, nextTask.getNodeRef());
		for (DeliverableListDataItem dl : nextDeliverables) {
			if (dl.getTasks().size() == 1) {
				dl.setState(DeliverableState.Planned);
			}
		}

	}

	/**
	 * <p>getDeliverables.</p>
	 *
	 * @param projectData a {@link fr.becpg.repo.project.data.ProjectData} object.
	 * @param taskListNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 * @return a {@link java.util.List} object.
	 */
	public static List<DeliverableListDataItem> getDeliverables(ProjectData projectData, NodeRef taskListNodeRef) {

		List<DeliverableListDataItem> deliverableList = new ArrayList<>();
		if (projectData.getDeliverableList() != null) {
			for (DeliverableListDataItem d : projectData.getDeliverableList()) {
				if ((d.getTasks() != null) && d.getTasks().contains(taskListNodeRef)) {
					deliverableList.add(d);
				}
			}
		}
		return deliverableList;
	}

	/**
	 * <p>getLastEndDate.</p>
	 *
	 * @param tasks a {@link java.util.Set} object.
	 * @return a {@link java.util.Date} object.
	 */
	public static Date getLastEndDate(Set<TaskWrapper> tasks) {
		Date endDate = null;
		for (TaskWrapper task : tasks) {
			if ((task.getTask() != null) && (task.getTask().getEnd() != null)) {
				if (!task.isCancelled() && !task.isParent() && ((endDate == null) || task.getTask().getEnd().after(endDate))) {
					endDate = task.getTask().getEnd();
				}
			}
		}

		return endDate;
	}

	/**
	 * <p>getFirstStartDate.</p>
	 *
	 * @param tasks a {@link java.util.Set} object.
	 * @return a {@link java.util.Date} object.
	 */
	public static Date getFirstStartDate(Set<TaskWrapper> tasks) {

		return tasks.stream().filter(e -> e.isRoot() && ((e.getTask() != null) && (e.getTask().getStart() != null))).map(e -> e.getTask().getStart())
				.min(Date::compareTo).orElse(null);
	}

	/**
	 * <p>setTaskStartDate.</p>
	 *
	 * @param t a {@link fr.becpg.repo.project.data.projectList.TaskListDataItem} object.
	 * @param startDate a {@link java.util.Date} object.
	 */
	public static void setTaskStartDate(TaskListDataItem t, Date startDate) {
		if (isStartDateComputed(t)) {
			if (logger.isDebugEnabled()) {
				logger.debug("setTaskStartDate: " + t.getTaskName() + ", state: " + t.getTaskState() + ", start: " + startDate + ", is group:"
						+ t.getIsGroup());
			}
			t.setStart(removeTime(startDate));
		}
	}

	/**
	 * Tells whether the start date of a task is computed by the planning, from its predecessors or
	 * from the project start date, rather than kept as it is.
	 *
	 * @param t the task
	 * @return true when the planning sets the task start date
	 */
	public static boolean isStartDateComputed(TaskListDataItem t) {
		return (Boolean.TRUE.equals(t.getIsGroup()) || t.isPlanned() || TaskState.OnHold.equals(t.getTaskState())
				|| TaskState.Cancelled.equals(t.getTaskState()) || (TaskState.InProgress.equals(t.getTaskState()) && (t.getStart() == null)))
				&& !TaskManualDate.Start.equals(t.getManualDate());
	}

	/**
	 * <p>setTaskEndDate.</p>
	 *
	 * @param t a {@link fr.becpg.repo.project.data.projectList.TaskListDataItem} object.
	 * @param endDate a {@link java.util.Date} object.
	 */
	public static void setTaskEndDate(TaskListDataItem t, Date endDate) {
		if ((t.getIsGroup() || t.isPlanned() || TaskState.OnHold.equals(t.getTaskState()) || TaskState.Cancelled.equals(t.getTaskState())
				|| TaskState.InProgress.equals(t.getTaskState())) && !TaskManualDate.End.equals(t.getManualDate())) {
			if (logger.isDebugEnabled()) {
				logger.debug(
						"setTaskEndDate: " + t.getTaskName() + ", state: " + t.getTaskState() + ", end: " + endDate + ", is group:" + t.getIsGroup());
			}

			t.setEnd(removeTime(endDate));
		}
	}

	/**
	 * <p>removeTime.</p>
	 *
	 * @param date a {@link java.util.Date} object.
	 * @return a {@link java.util.Date} object.
	 */
	public static Date removeTime(Date date) {
		if (date == null) {
			return null;
		}

		Calendar localCal = Calendar.getInstance();
		localCal.setTime(date);

		Calendar gmtCal = Calendar.getInstance(ProjectRepoConsts.PROJECT_TIMEZONE);
		gmtCal.clear();
		gmtCal.set(Calendar.YEAR, localCal.get(Calendar.YEAR));
		gmtCal.set(Calendar.MONTH, localCal.get(Calendar.MONTH));
		gmtCal.set(Calendar.DAY_OF_MONTH, localCal.get(Calendar.DAY_OF_MONTH));

		return gmtCal.getTime();
	}

	/**
	 * Returns the given date if it is already a working day, otherwise advances forward
	 * to the next working day. Never shifts a date that is already a working day.
	 *
	 * @param date     a {@link java.util.Date} object.
	 * @param provider a {@link fr.becpg.repo.project.impl.WorkingDayProvider} object.
	 * @return a {@link java.util.Date} object.
	 */
	public static Date findNextWorkingDay(Date date, @NonNull WorkingDayProvider provider) {
		return findNextWorkingDay(date, true, provider);
	}

	/**
	 * Advances the given date to the nearest working day in the specified direction.
	 * If the date is already a working day, it is returned unchanged.
	 *
	 * @param date     a {@link java.util.Date} object.
	 * @param isPlanned if true, advances forward; if false, moves backward.
	 * @param provider a {@link fr.becpg.repo.project.impl.WorkingDayProvider} object.
	 * @return a {@link java.util.Date} object.
	 */
	private static Date findNextWorkingDay(Date date, boolean isPlanned, WorkingDayProvider provider) {
		Calendar calendar = Calendar.getInstance(ProjectRepoConsts.PROJECT_TIMEZONE);
		calendar.setTime(date);
		int iterations = 0;
		while (!isWorkingDate(calendar, provider)) {
			calendar.add(Calendar.DATE, isPlanned ? 1 : -1);
			if (++iterations > MAX_ITERATIONS) {
				// Giving up here returns a date up to MAX_ITERATIONS days away from the one asked for,
				// which silently shifts the whole planning. Say so, and name the calendar to check.
				logger.warn("No working day found within " + MAX_ITERATIONS + " days looking "
						+ (isPlanned ? "forward" : "backward") + " from " + date + " using " + provider
						+ " - returning " + calendar.getTime() + ", check the non working days of that calendar");
				break;
			}
		}
		return calendar.getTime();
	}

	/**
	 * <p>calculateNextDate.</p>
	 *
	 * @param startDate a {@link java.util.Date} object.
	 * @param duration a {@link java.lang.Integer} object.
	 * @param isPlanned a boolean.
	 * @return a {@link java.util.Date} object.
	 * @param provider a {@link fr.becpg.repo.project.impl.WorkingDayProvider} object
	 */
	public static Date calculateNextDate(Date startDate, Integer duration, boolean isPlanned, @NonNull WorkingDayProvider provider) {

		if (logger.isDebugEnabled()) {
			logger.debug("calculateNextDate - startDate: " + startDate);
			logger.debug("calculateNextDate - duration: " + duration);
		}

		if (startDate == null) {
			return null;
		}

		if (duration == null) {
			duration = DURATION_DEFAULT;
		}

		Calendar calendar = Calendar.getInstance(ProjectRepoConsts.PROJECT_TIMEZONE);
		calendar.setTime(startDate);
		// Only an unbroken run of non working days means a calendar without working days:
		// a long duration crosses more than MAX_ITERATIONS week-end days in total.
		int consecutiveNonWorkingDays = 0;

		int i = 1;
		while (i < duration) {
			if (isPlanned) {
				calendar.add(Calendar.DATE, 1);
			} else {
				calendar.add(Calendar.DATE, -1);
			}
			if (isWorkingDate(calendar, provider)) {
				i++;
				consecutiveNonWorkingDays = 0;
			} else {
				consecutiveNonWorkingDays++;
			}

			if (consecutiveNonWorkingDays > MAX_ITERATIONS) {
				logger.warn("Gave up after " + MAX_ITERATIONS + " consecutive non working days while looking for " + duration
						+ " working days from " + startDate + " using " + provider + " - returning " + calendar.getTime()
						+ ", which is short of the requested duration");
				return calendar.getTime();
			}
		}

		if (logger.isDebugEnabled()) {
			logger.debug("calculateNextDate - next date: " + calendar.getTime());
		}
		return calendar.getTime();
	}

	/**
	 * <p>isWorkingDate.</p>
	 *
	 * @param calendar a {@link java.util.Calendar} object.
	 * @param provider a {@link fr.becpg.repo.project.impl.WorkingDayProvider} object.
	 * @return a boolean.
	 */
	public static boolean isWorkingDate(Calendar calendar, @NonNull WorkingDayProvider provider) {
		return provider.isWorkingDay(calendar.getTime());
	}

	/**
	 * <p>calculateTaskDuration.</p>
	 *
	 * @param startDate a {@link java.util.Date} object.
	 * @param endDate a {@link java.util.Date} object.
	 * @param provider a {@link fr.becpg.repo.project.impl.WorkingDayProvider} object.
	 * @return a {@link java.lang.Integer} object.
	 */
	public static Integer calculateTaskDuration(Date startDate, Date endDate, @NonNull WorkingDayProvider provider) {

		if ((startDate == null) || (endDate == null)) {
			logger.debug("calculateTaskDuration - startDate or endDate is null. startDate: " + startDate + " - endDate: " + endDate);
			return null;
		}

		if (startDate.after(endDate)) {
			logger.debug("calculateTaskDuration - startDate is after endDate : " + startDate + " - " + endDate);
			return null;
		}

		int duration = 1;
		Calendar startDateCal = Calendar.getInstance(ProjectRepoConsts.PROJECT_TIMEZONE);
		startDateCal.setTime(startDate);

		Calendar endDateCal = Calendar.getInstance(ProjectRepoConsts.PROJECT_TIMEZONE);
		endDateCal.setTime(endDate);
		int consecutiveNonWorkingDays = 0;
		while (startDateCal.before(endDateCal)) {
			if (isWorkingDate(startDateCal, provider)) {
				duration++;
				consecutiveNonWorkingDays = 0;
			} else {
				consecutiveNonWorkingDays++;
			}
			startDateCal.add(Calendar.DAY_OF_MONTH, 1);
			if (consecutiveNonWorkingDays > MAX_ITERATIONS) {
				logger.warn("Gave up after " + MAX_ITERATIONS + " consecutive non working days while counting the working days between "
						+ startDate + " and " + endDate + " using " + provider + " - returning a partial duration of "
						+ duration);
				return duration;
			}

		}

		if (logger.isDebugEnabled()) {
			logger.debug("calculateTaskDuration startDate: " + startDate + " - endDate: " + endDate + " - duration: " + duration);
		}
		return duration;
	}

	/**
	 * <p>calculateEndDate.</p>
	 * If startDate falls on a non-working day, advances to the first working day before counting duration.
	 *
	 * @param startDate a {@link java.util.Date} object.
	 * @param duration a {@link java.lang.Integer} object.
	 * @param provider a {@link fr.becpg.repo.project.impl.WorkingDayProvider} object.
	 * @return a {@link java.util.Date} object.
	 */
	public static Date calculateEndDate(Date startDate, Integer duration, @NonNull WorkingDayProvider provider) {
		if (startDate == null) {
			return null;
		}
		Date effectiveStart = findNextWorkingDay(startDate, true, provider);
		return calculateNextDate(effectiveStart, duration, true, provider);
	}

	/**
	 * <p>calculateNextStartDate.</p>
	 *
	 * @param endDate a {@link java.util.Date} object.
	 * @param provider a {@link fr.becpg.repo.project.impl.WorkingDayProvider} object.
	 * @return a {@link java.util.Date} object.
	 */
	public static Date calculateNextStartDate(Date endDate, @NonNull WorkingDayProvider provider) {
		return calculateNextDate(endDate, DURATION_NEXT_DAY, true, provider);
	}

	/**
	 * <p>calculateStartDate.</p>
	 *
	 * @param endDate a {@link java.util.Date} object.
	 * @param duration a {@link java.lang.Integer} object.
	 * @param provider a {@link fr.becpg.repo.project.impl.WorkingDayProvider} object.
	 * @return a {@link java.util.Date} object.
	 */
	public static Date calculateStartDate(Date endDate, Integer duration, @NonNull WorkingDayProvider provider) {
		return calculateNextDate(endDate, duration, false, provider);
	}

	/**
	 * <p>calculatePrevEndDate.</p>
	 *
	 * @param startDate a {@link java.util.Date} object.
	 * @param provider a {@link fr.becpg.repo.project.impl.WorkingDayProvider} object.
	 * @return a {@link java.util.Date} object.
	 */
	public static Date calculatePrevEndDate(Date startDate, @NonNull WorkingDayProvider provider) {
		return calculateNextDate(startDate, DURATION_NEXT_DAY, false, provider);
	}

	/**
	 * <p>setTaskState.</p>
	 *
	 * @param task a {@link fr.becpg.repo.project.data.projectList.TaskListDataItem} object.
	 * @param state a {@link fr.becpg.repo.project.data.projectList.TaskState} object.
	 * @param projectActivityService a {@link fr.becpg.repo.project.ProjectActivityService} object.
	 */
	public static void setTaskState(TaskListDataItem task, TaskState state, ProjectActivityService projectActivityService) {
		if (!state.equals(task.getTaskState())) {
			projectActivityService.postTaskStateChangeActivity(task.getNodeRef(), null, task.getTaskState().toString(), state.toString(), true);
			task.setTaskState(state);
		}
	}

	/**
	 * <p>resetProperties.</p>
	 *
	 * @param classQName a {@link org.alfresco.service.namespace.QName} object.
	 * @param properties a {@link java.util.Map} object.
	 * @return a {@link java.util.Map} object.
	 */
	public static Map<QName, Serializable> resetProperties(QName classQName, Map<QName, Serializable> properties) {

		if (ProjectModel.TYPE_TASK_LIST.equals(classQName)) {
			properties.remove(ProjectModel.PROP_TL_START);
			properties.remove(ProjectModel.PROP_TL_END);
			properties.remove(ProjectModel.PROP_TL_WORKFLOW_INSTANCE);
			properties.remove(ProjectModel.PROP_TL_WORKFLOW_TASK_INSTANCE);
			properties.remove(ProjectModel.PROP_COMPLETION_PERCENT);
			if (properties.containsKey(ProjectModel.PROP_TL_STATE) && !TaskState.OnHold.toString().equals(properties.get(ProjectModel.PROP_TL_STATE))
					&& !TaskState.Cancelled.toString().equals(properties.get(ProjectModel.PROP_TL_STATE))) {
				properties.put(ProjectModel.PROP_TL_STATE, TaskState.Planned);
			}
		} else if (ProjectModel.TYPE_DELIVERABLE_LIST.equals(classQName)) {
			properties.computeIfPresent(ProjectModel.PROP_DL_STATE, (k, v) -> DeliverableState.Planned);
		}

		return properties;
	}

	/**
	 * <p>hasPlannedDuration.</p>
	 *
	 * @param task a {@link fr.becpg.repo.project.data.projectList.TaskListDataItem} object.
	 * @return a boolean.
	 */
	public static boolean hasPlannedDuration(TaskListDataItem task) {
		return (task != null) && ((task.getDuration() != null) || (Boolean.TRUE.equals(task.getIsMilestone())));
	}

	/**
	 * <p>findAncestorTask.</p>
	 *
	 * @param task a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param associationService a {@link fr.becpg.repo.helper.AssociationService} object
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	public static NodeRef findAncestorTask(NodeRef task, AssociationService associationService) {
		NodeRef previousTask = associationService.getTargetAssoc(task, ProjectModel.ASSOC_TL_PREV_TASKS);
		if (previousTask != null) {
			return findAncestorTask(previousTask, associationService);
		}
		return task;
	}

	/**
	 * <p>isRoleAuhtority.</p>
	 *
	 * @param authorityName a {@link java.lang.String} object
	 * @return a boolean
	 */
	public static boolean isRoleAuhtority(String authorityName) {
		return (authorityName != null) && authorityName.startsWith(PermissionService.GROUP_PREFIX + ProjectRepoConsts.PROJECT_GROUP_PREFIX);
	}

	/**
	 * Checks whether the given authority node is a project role group.
	 *
	 * @param nodeService the node service used to read the authority name
	 * @param resource the authority node reference
	 * @return {@code true} if the node is a project role authority
	 */
	public static boolean isRoleAuthority(NodeService nodeService, NodeRef resource) {
		if (resource == null) {
			return false;
		}
		Serializable authorityName = nodeService.getProperty(resource, ContentModel.PROP_AUTHORITY_NAME);
		return (authorityName instanceof String name) && isRoleAuhtority(name);
	}

	/**
	 * Filters out unresolved project role authorities from a task resource list.
	 *
	 * @param nodeService the node service used to inspect authority names
	 * @param resources the task resources
	 * @return a list containing only concrete users and groups
	 */
	public static List<NodeRef> filterAssignableResources(NodeService nodeService, List<NodeRef> resources) {
		List<NodeRef> assignable = new ArrayList<>();
		if (resources != null) {
			for (NodeRef resource : resources) {
				if (!isRoleAuthority(nodeService, resource)) {
					assignable.add(resource);
				}
			}
		}
		return assignable;
	}

	/**
	 * <p>createDeliverable.</p>
	 *
	 * @param name a {@link java.lang.String} object
	 * @param description a {@link java.lang.String} object
	 * @param order a {@link fr.becpg.repo.project.data.projectList.DeliverableScriptOrder} object
	 * @param task a {@link fr.becpg.repo.project.data.projectList.TaskListDataItem} object
	 * @param content a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link fr.becpg.repo.project.data.projectList.DeliverableListDataItem} object
	 */
	public static DeliverableListDataItem createDeliverable(String name, String description, DeliverableScriptOrder order, TaskListDataItem task,
			NodeRef content) {

		DeliverableListDataItem del = new DeliverableListDataItem();

		del.setName(name);
		del.setDescription(description);
		del.setState(DeliverableState.Planned);
		del.setScriptOrder(order);
		del.setContent(content);
		del.setTasks(new ArrayList<>());
		del.getTasks().add(task.getNodeRef());

		return del;
	}
}
