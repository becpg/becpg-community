package fr.becpg.repo.project.formulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.PersonService;
import org.alfresco.service.namespace.NamespaceService;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.ProjectModel;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.project.CalendarService;
import fr.becpg.repo.project.ProjectActivityService;
import fr.becpg.repo.project.ProjectService;
import fr.becpg.repo.project.ProjectWorkflowService;
import fr.becpg.repo.project.data.PlanningMode;
import fr.becpg.repo.project.data.ProjectData;
import fr.becpg.repo.project.data.ProjectState;
import fr.becpg.repo.project.data.projectList.TaskListDataItem;
import fr.becpg.repo.project.data.projectList.TaskState;
import fr.becpg.repo.project.impl.DefaultWorkingDayProvider;
import fr.becpg.repo.project.impl.ProjectHelper;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.system.SystemConfigurationService;

public class TaskFormulationHandlerTest {

    private static final String PROJECT_MANAGER_ROLE = "GROUP_PROJECT_pjt_projectManager";

    private static final String WORKFLOW_NAME = "activiti$projectAdhoc";

    private static final String DATE_FORMAT = "dd/MM/yyyy";

    private static final String MONDAY_7_DECEMBER = "07/12/2026";

    private static final String WEDNESDAY_9_DECEMBER = "09/12/2026";

    private static final String MONDAY_14_DECEMBER = "14/12/2026";

    private static final String FRIDAY_18_DECEMBER = "18/12/2026";

    private static final String FRIDAY_4_DECEMBER = "04/12/2026";

    private static final String WEDNESDAY_16_DECEMBER = "16/12/2026";

    private static final int FIVE_DAYS = 5;

    private final NodeRef projectNodeRef = new NodeRef("workspace://SpacesStore/project");

    private final NodeRef taskNodeRef = new NodeRef("workspace://SpacesStore/task-1");

    private final NodeRef lastTaskNodeRef = new NodeRef("workspace://SpacesStore/task-2");

    private final NodeRef calendarNodeRef = new NodeRef("workspace://SpacesStore/calendar-wednesday-off");

    private final NodeRef roleNodeRef = new NodeRef("workspace://SpacesStore/role-project-manager");

    private final NodeRef userNodeRef = new NodeRef("workspace://SpacesStore/user-one");

    @Mock
    private ProjectWorkflowService projectWorkflowService;

    @Mock
    private ProjectService projectService;

    @Mock
    private ProjectActivityService projectActivityService;

    @Mock
    private NodeService nodeService;

    @Mock
    private AlfrescoRepository<ProjectData> alfrescoRepository;

    @Mock
    private PersonService personService;

    @Mock
    private SystemConfigurationService systemConfigurationService;

    @Mock
    private EntityDictionaryService entityDictionaryService;

    @Mock
    private NamespaceService namespaceService;

    @Mock
    private CalendarService calendarService;

    private TaskFormulationHandler handler;

    private AutoCloseable mocks;

    @Before
    public void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        handler = new TaskFormulationHandler();
        handler.setProjectWorkflowService(projectWorkflowService);
        handler.setProjectService(projectService);
        handler.setProjectActivityService(projectActivityService);
        handler.setNodeService(nodeService);
        handler.setAlfrescoRepository(alfrescoRepository);
        handler.setPersonService(personService);
        handler.setSystemConfigurationService(systemConfigurationService);
        handler.setEntityDictionaryService(entityDictionaryService);
        handler.setNamespaceService(namespaceService);
        handler.setCalendarService(calendarService);

        when(nodeService.getProperty(roleNodeRef, ContentModel.PROP_AUTHORITY_NAME)).thenReturn(PROJECT_MANAGER_ROLE);
        when(systemConfigurationService.confValue("project.extractor.myProjectAttributes")).thenReturn("pjt:projectManager");
        when(namespaceService.getNamespaceURI("pjt")).thenReturn(ProjectModel.PROJECT_URI);
        when(entityDictionaryService.isAssoc(ProjectModel.ASSOC_PROJECT_MANAGER)).thenReturn(true);
        when(nodeService.getTargetAssocs(projectNodeRef, ProjectModel.ASSOC_PROJECT_MANAGER)).thenReturn(List.of());
    }

    @After
    public void tearDown() throws Exception {
        mocks.close();
    }

    @Test
    public void testUnresolvedRoleIsKeptAndResolvesOnNextFormulation() {
        TaskListDataItem task = createRootTask(List.of(roleNodeRef), List.of(roleNodeRef), List.of(roleNodeRef));
        ProjectData project = createInProgressProject(task);

        when(projectService.extractResources(projectNodeRef, List.of(roleNodeRef), true)).thenReturn(List.of(roleNodeRef));

        handler.process(project);

        assertEquals(TaskState.InProgress, task.getTaskState());
        assertEquals(List.of(roleNodeRef), task.getResources());
        assertEquals(List.of(roleNodeRef), task.getNotificationAuthorities());
        assertEquals(List.of(roleNodeRef), task.getObservers());
        verify(projectService, never()).updateProjectPermission(any(), any(), any(), anyBoolean());
        verify(projectWorkflowService, never()).startWorkflow(any(), any(), anyList());

        when(projectService.extractResources(projectNodeRef, List.of(roleNodeRef), true)).thenReturn(List.of(userNodeRef));

        handler.process(project);

        assertEquals(List.of(userNodeRef), task.getResources());
        assertEquals(List.of(userNodeRef), task.getNotificationAuthorities());
        assertEquals(List.of(userNodeRef), task.getObservers());
        verify(projectService).updateProjectPermission(projectNodeRef, taskNodeRef, userNodeRef, true);
        verify(projectWorkflowService).startWorkflow(eq(project), eq(task), anyList());
    }

    @Test
    public void testConcreteUserStartsWorkflowWhileUnresolvedRoleIsKept() {
        List<NodeRef> mixedResources = List.of(userNodeRef, roleNodeRef);
        TaskListDataItem task = createRootTask(mixedResources, List.of(), List.of());
        ProjectData project = createInProgressProject(task);

        when(projectService.extractResources(projectNodeRef, mixedResources, true)).thenReturn(mixedResources);
        when(projectService.extractResources(projectNodeRef, List.of(), true)).thenReturn(List.of());

        handler.process(project);

        assertEquals(mixedResources, task.getResources());
        verify(projectService).updateProjectPermission(projectNodeRef, taskNodeRef, userNodeRef, true);
        verify(projectService, never()).updateProjectPermission(projectNodeRef, taskNodeRef, roleNodeRef, true);
        verify(projectWorkflowService).startWorkflow(eq(project), eq(task), anyList());
    }

    @Test
    public void testPlanningWithoutDueDateTargetsTheStartDate() throws ParseException {
        ProjectData project = createPlannedProject(parseDate(MONDAY_7_DECEMBER), null, createPlannedTask(FIVE_DAYS));

        handler.process(project);

        assertEquals(parseDate(MONDAY_7_DECEMBER), project.getTargetStartDate());
    }

    @Test
    public void testPlanningWithDueDateTargetsTheDueDateMinusTheDuration() throws ParseException {
        Date dueDate = parseDate(FRIDAY_18_DECEMBER);
        TaskListDataItem task = createPlannedTask(FIVE_DAYS);
        ProjectData project = createPlannedProject(parseDate(MONDAY_7_DECEMBER), dueDate, task);

        handler.process(project);

        Date expectedTargetStart = ProjectHelper.calculateStartDate(dueDate, FIVE_DAYS, new DefaultWorkingDayProvider());
        assertEquals(parseDate(MONDAY_14_DECEMBER), expectedTargetStart);
        assertEquals(expectedTargetStart, project.getTargetStartDate());
        assertEquals(expectedTargetStart, task.getTargetStart());
        assertEquals(parseDate(MONDAY_7_DECEMBER), project.getStartDate());
    }

    @Test
    public void testPlanningWithTightDueDateTargetsBeforeTheStartDate() throws ParseException {
        ProjectData project = createPlannedProject(parseDate(MONDAY_7_DECEMBER), parseDate(WEDNESDAY_9_DECEMBER),
                createPlannedTask(FIVE_DAYS));

        handler.process(project);

        assertTrue(project.getTargetStartDate().before(project.getStartDate()));
    }

    @Test
    public void testPlanningWithDueDateEndsTheLastTaskOnTheDueDateWithItsOwnCalendar() throws ParseException {
        TaskListDataItem firstTask = createPlannedTask(FIVE_DAYS);
        TaskListDataItem lastTask = createPlannedTask(lastTaskNodeRef, FIVE_DAYS, List.of(taskNodeRef));
        ProjectData project = createPlannedProject(parseDate(MONDAY_7_DECEMBER), parseDate(FRIDAY_18_DECEMBER), firstTask, lastTask);
        givenWednesdayOffCalendarOn(lastTaskNodeRef);

        handler.process(project);

        assertEquals(parseDate(FRIDAY_18_DECEMBER), lastTask.getTargetEnd());
        assertEquals(parseDate(FRIDAY_4_DECEMBER), project.getTargetStartDate());
    }

    private void givenWednesdayOffCalendarOn(NodeRef task) {
        when(calendarService.getCalendar(task)).thenReturn(calendarNodeRef);
        when(calendarService.isWorkingDay(any(Date.class), eq(calendarNodeRef))).thenAnswer(invocation -> {
            Date date = invocation.getArgument(0);
            return new DefaultWorkingDayProvider().isWorkingDay(date)
                    && !WEDNESDAY_16_DECEMBER.equals(new SimpleDateFormat(DATE_FORMAT).format(date));
        });
    }

    private ProjectData createPlannedProject(Date startDate, Date dueDate, TaskListDataItem... tasks) {
        ProjectData project = new ProjectData();
        project.setNodeRef(projectNodeRef);
        project.setName("Planned project");
        project.setPlanningMode(PlanningMode.Planning);
        project.setProjectState(ProjectState.Planned);
        project.setStartDate(startDate);
        project.setDueDate(dueDate);
        project.setCreated(startDate);
        project.setTaskList(new ArrayList<>(List.of(tasks)));
        project.setDeliverableList(new ArrayList<>());
        return project;
    }

    private TaskListDataItem createPlannedTask(int duration) {
        return createPlannedTask(taskNodeRef, duration, List.of());
    }

    private TaskListDataItem createPlannedTask(NodeRef nodeRef, int duration, List<NodeRef> prevTasks) {
        TaskListDataItem task = TaskListDataItem.build()
                .withNodeRef(nodeRef)
                .withTaskName(nodeRef.getId())
                .withTaskState(TaskState.Planned)
                .withDuration(duration)
                .withPrevTasks(new ArrayList<>(prevTasks))
                .withResources(new ArrayList<>());
        task.setNotificationAuthorities(new ArrayList<>());
        task.setObservers(new ArrayList<>());
        return task;
    }

    private static Date parseDate(String date) throws ParseException {
        return ProjectHelper.removeTime(new SimpleDateFormat(DATE_FORMAT).parse(date));
    }

    private ProjectData createInProgressProject(TaskListDataItem task) {
        ProjectData project = new ProjectData();
        project.setNodeRef(projectNodeRef);
        project.setName("Test project");
        project.setPlanningMode(PlanningMode.Planning);
        project.setProjectState(ProjectState.InProgress);
        project.setStartDate(ProjectHelper.removeTime(new Date()));
        project.setCreated(new Date());
        project.setTaskList(new ArrayList<>(List.of(task)));
        project.setDeliverableList(new ArrayList<>());
        return project;
    }

    private TaskListDataItem createRootTask(List<NodeRef> resources, List<NodeRef> notificationAuthorities, List<NodeRef> observers) {
        TaskListDataItem task = TaskListDataItem.build()
                .withNodeRef(taskNodeRef)
                .withTaskName("Task 1")
                .withTaskState(TaskState.Planned)
                .withDuration(1)
                .withPrevTasks(new ArrayList<>())
                .withResources(new ArrayList<>(resources))
                .withWorkflowName(WORKFLOW_NAME);
        task.setNotificationAuthorities(new ArrayList<>(notificationAuthorities));
        task.setObservers(new ArrayList<>(observers));
        return task;
    }
}
