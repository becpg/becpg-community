package fr.becpg.repo.project.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.repo.workflow.WorkflowModel;
import org.alfresco.repo.workflow.WorkflowNotificationUtils;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.workflow.WorkflowDefinition;
import org.alfresco.service.cmr.workflow.WorkflowInstance;
import org.alfresco.service.cmr.workflow.WorkflowPath;
import org.alfresco.service.cmr.workflow.WorkflowService;
import org.alfresco.service.cmr.workflow.WorkflowTask;
import org.alfresco.service.namespace.QName;
import org.alfresco.service.transaction.TransactionService;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.ProjectModel;
import fr.becpg.repo.entity.AutoNumService;
import fr.becpg.repo.helper.MLTextHelper;
import fr.becpg.repo.project.data.ProjectData;
import fr.becpg.repo.project.data.projectList.TaskListDataItem;

public class ProjectWorkflowServiceImplTest {

    private static final String PROJECT_MANAGER_ROLE = "GROUP_PROJECT_pjt_projectManager";

    private static final String WORKFLOW_NAME = "activiti$projectAdhoc";

    private static final String WORKFLOW_DEF_ID = "activiti$projectAdhoc:1:100";

    private static final String WORKFLOW_ID = "activiti$123";

    private static final String WORKFLOW_TASK_ID = "activiti$456";

    private final NodeRef projectNodeRef = new NodeRef("workspace://SpacesStore/project");

    private final NodeRef taskNodeRef = new NodeRef("workspace://SpacesStore/task-1");

    private final NodeRef roleNodeRef = new NodeRef("workspace://SpacesStore/role-project-manager");

    private final NodeRef userNodeRef = new NodeRef("workspace://SpacesStore/user-one");

    private final NodeRef packageNodeRef = new NodeRef("workspace://SpacesStore/wf-package");

    @Mock
    private WorkflowService workflowService;

    @Mock
    private NodeService nodeService;

    @Mock
    private AutoNumService autoNumService;

    @Mock
    private WorkflowNotificationUtils workflowNotificationUtils;

    @Mock
    private TransactionService transactionService;

    @InjectMocks
    private ProjectWorkflowServiceImpl projectWorkflowService;

    private AutoCloseable mocks;

    private MockedStatic<MLTextHelper> mlTextHelperMock;

    @Before
    public void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        AuthenticationUtil.setFullyAuthenticatedUser("admin");
        mlTextHelperMock = Mockito.mockStatic(MLTextHelper.class);
        mlTextHelperMock.when(() -> MLTextHelper.getUserContentLocale(nodeService, userNodeRef)).thenReturn(Locale.ENGLISH);
        when(nodeService.getProperty(roleNodeRef, ContentModel.PROP_AUTHORITY_NAME)).thenReturn(PROJECT_MANAGER_ROLE);
        when(nodeService.getType(roleNodeRef)).thenReturn(ContentModel.TYPE_AUTHORITY_CONTAINER);
        when(nodeService.getType(userNodeRef)).thenReturn(ContentModel.TYPE_PERSON);
        when(nodeService.getProperty(userNodeRef, ContentModel.PROP_USERNAME)).thenReturn("user1");
    }

    @After
    public void tearDown() throws Exception {
        mlTextHelperMock.close();
        AuthenticationUtil.clearCurrentSecurityContext();
        mocks.close();
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testStartWorkflowExcludesUnresolvedRoleFromGroupAssignees() {
        ProjectData project = createProject();
        TaskListDataItem task = createTask(List.of(userNodeRef, roleNodeRef));

        WorkflowDefinition definition = new WorkflowDefinition(WORKFLOW_DEF_ID, WORKFLOW_NAME, "1", "Adhoc", "Adhoc workflow", null);
        WorkflowInstance instance = new WorkflowInstance(WORKFLOW_ID, definition, "", null, null, null, true, null, null);
        WorkflowPath path = new WorkflowPath(WORKFLOW_ID, instance, null, true);
        WorkflowTask startTask = mock(WorkflowTask.class);
        when(startTask.getId()).thenReturn("activiti$start");

        when(workflowService.createPackage(null)).thenReturn(packageNodeRef);
        when(workflowService.getDefinitionByName(WORKFLOW_NAME)).thenReturn(definition);
        when(workflowService.startWorkflow(eq(WORKFLOW_DEF_ID), any())).thenReturn(path);
        when(workflowService.getStartTask(WORKFLOW_ID)).thenReturn(startTask);
        when(workflowService.queryTasks(any(), anyBoolean())).thenReturn(List.of());

        projectWorkflowService.startWorkflow(project, task, List.of());

        ArgumentCaptor<Map<QName, Serializable>> propsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(workflowService).startWorkflow(eq(WORKFLOW_DEF_ID), propsCaptor.capture());
        Map<QName, Serializable> workflowProps = propsCaptor.getValue();
        assertEquals(List.of(userNodeRef), workflowProps.get(WorkflowModel.ASSOC_ASSIGNEES));
        assertNull(workflowProps.get(WorkflowModel.ASSOC_GROUP_ASSIGNEES));
    }

    @Test
    public void testCheckWorkflowInstanceCancelsWhenOnlyUnresolvedRoleRemains() {
        ProjectData project = createProject();
        TaskListDataItem task = createTask(List.of(roleNodeRef));
        task.setWorkflowInstance(WORKFLOW_ID);

        WorkflowInstance activeInstance = new WorkflowInstance(WORKFLOW_ID, null, "", null, null, null, true, null, null);
        when(workflowService.getWorkflowById(WORKFLOW_ID)).thenReturn(activeInstance);

        projectWorkflowService.checkWorkflowInstance(project, task, List.of());

        assertEquals("", task.getWorkflowInstance());
        verify(workflowService).cancelWorkflow(WORKFLOW_ID);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testCheckWorkflowInstanceIgnoresUnresolvedRoleWhenUpdatingOwner() {
        ProjectData project = createProject();
        TaskListDataItem task = createTask(List.of(userNodeRef, roleNodeRef));
        task.setWorkflowInstance(WORKFLOW_ID);

        WorkflowInstance activeInstance = new WorkflowInstance(WORKFLOW_ID, null, "", null, null, null, true, null, null);
        WorkflowTask wfTask = mock(WorkflowTask.class);
        Map<QName, Serializable> currentProps = new HashMap<>();
        currentProps.put(ProjectModel.ASSOC_WORKFLOW_TASK, taskNodeRef);
        currentProps.put(ContentModel.PROP_OWNER, "otherUser");
        when(wfTask.getId()).thenReturn(WORKFLOW_TASK_ID);
        when(wfTask.getProperties()).thenReturn(currentProps);
        when(workflowService.getWorkflowById(WORKFLOW_ID)).thenReturn(activeInstance);
        when(workflowService.queryTasks(any(), eq(false))).thenReturn(List.of(wfTask));

        projectWorkflowService.checkWorkflowInstance(project, task, List.of());

        ArgumentCaptor<Map<QName, Serializable>> propsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(workflowService).updateTask(eq(WORKFLOW_TASK_ID), propsCaptor.capture(), eq(null), eq(null));
        assertEquals("user1", propsCaptor.getValue().get(ContentModel.PROP_OWNER));
        assertEquals(List.of(), propsCaptor.getValue().get(WorkflowModel.ASSOC_POOLED_ACTORS));
    }

    private ProjectData createProject() {
        ProjectData project = new ProjectData();
        project.setNodeRef(projectNodeRef);
        project.setCode("PJ001");
        project.setName("Test project");
        return project;
    }

    private TaskListDataItem createTask(List<NodeRef> resources) {
        return TaskListDataItem.build()
                .withNodeRef(taskNodeRef)
                .withTaskName("Task 1")
                .withResources(new ArrayList<>(resources))
                .withWorkflowName(WORKFLOW_NAME);
    }
}
