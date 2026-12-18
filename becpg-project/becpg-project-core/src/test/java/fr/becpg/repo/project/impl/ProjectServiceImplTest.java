package fr.becpg.repo.project.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.admin.SysAdminParams;
import org.alfresco.repo.policy.BehaviourFilter;
import org.alfresco.repo.security.authority.AuthorityDAO;
import org.alfresco.service.cmr.repository.AssociationRef;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.repository.Path;
import org.alfresco.service.cmr.repository.ScriptService;
import org.alfresco.service.namespace.NamespaceService;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.ProjectModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.project.data.PlanningMode;
import fr.becpg.repo.project.data.ProjectData;
import fr.becpg.repo.project.data.ProjectState;
import fr.becpg.repo.project.data.projectList.DeliverableListDataItem;
import fr.becpg.repo.project.data.projectList.TaskListDataItem;
import fr.becpg.repo.project.data.projectList.TaskManualDate;
import fr.becpg.repo.project.data.projectList.TaskState;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.search.index.FacetBucket;

public class ProjectServiceImplTest {

    private static final String SCRIPT_NAME = "/cm:apply-effectivity-date.js";

    private static final String OUTSIDE_SCRIPTS_PATH = "/app:company_home/cm:Documents";

    private final NodeRef scriptNodeRef = new NodeRef("workspace://SpacesStore/deliverable-script");

    private final NodeRef projectNodeRef = new NodeRef("workspace://SpacesStore/project");

    private final NodeRef roleGroupNodeRef = new NodeRef("workspace://SpacesStore/role-project-manager");

    private final NodeRef userNodeRef = new NodeRef("workspace://SpacesStore/user-one");

    private static final String PROJECT_MANAGER_ROLE = "GROUP_PROJECT_pjt_projectManager";

    private final Date initialStartDate = ProjectHelper.removeTime(new Date(1793750400000L));

    private final Date newStartDate = ProjectHelper.removeTime(new Date(1794182400000L));

    @Mock
    private NodeService nodeService;

    @Mock
    private NamespaceService namespaceService;

    @Mock
    private ScriptService scriptService;

    @Mock
    private BehaviourFilter policyBehaviourFilter;

    @Mock
    private ProjectFormulationAuditFilter projectFormulationAuditFilter;

    @Mock
    private SysAdminParams sysAdminParams;

    @Mock
    private AlfrescoRepository<RepositoryEntity> alfrescoRepository;

    @Mock
    private AuthorityDAO authorityDAO;

    @InjectMocks
    private ProjectServiceImpl projectService;

    private AutoCloseable mocks;

    private final AtomicBoolean runningAudited = new AtomicBoolean();

    private final AtomicBoolean scriptRunAudited = new AtomicBoolean();

    private DeliverableListDataItem deliverable;

    @Before
    public void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        deliverable = new DeliverableListDataItem();
        deliverable.setContent(scriptNodeRef);
        when(nodeService.exists(scriptNodeRef)).thenReturn(true);
        doAnswer(invocation -> {
            runningAudited.set(true);
            try {
                invocation.getArgument(0, Runnable.class).run();
            } finally {
                runningAudited.set(false);
            }
            return null;
        }).when(projectFormulationAuditFilter).runAudited(any(Runnable.class));
        doAnswer(invocation -> {
            scriptRunAudited.set(runningAudited.get());
            return null;
        }).when(scriptService).executeScript(eq(scriptNodeRef), eq(ContentModel.PROP_CONTENT), anyMap());
    }

    @After
    public void tearDown() throws Exception {
        mocks.close();
    }

    @Test
    public void testDeliverableScriptRunsAudited() {
        givenScriptPath(RepoConsts.SCRIPTS_FULL_PATH + SCRIPT_NAME);

        projectService.runScript(new ProjectData(), new TaskListDataItem(), deliverable);

        verify(scriptService).executeScript(eq(scriptNodeRef), eq(ContentModel.PROP_CONTENT), anyMap());
        assertTrue(scriptRunAudited.get());
    }

    @Test
    public void testScriptOutsideDataDictionaryIsIgnored() {
        givenScriptPath(OUTSIDE_SCRIPTS_PATH + SCRIPT_NAME);

        projectService.runScript(new ProjectData(), new TaskListDataItem(), deliverable);

        verify(projectFormulationAuditFilter, never()).runAudited(any(Runnable.class));
        verify(scriptService, never()).executeScript(any(NodeRef.class), any(), anyMap());
    }

    @Test
    public void testNewStartDateMovesRootTask() {
        TaskListDataItem rootTask = createTask("root", TaskState.Planned);
        givenProject(PlanningMode.Planning, ProjectState.Planned, rootTask);

        projectService.updateProjectStartDate(projectNodeRef, newStartDate);

        verify(nodeService).setProperty(rootTask.getNodeRef(), ProjectModel.PROP_TL_START, newStartDate);
    }

    @Test
    public void testNewStartDateKeepsSuccessorTask() {
        TaskListDataItem rootTask = createTask("root", TaskState.Planned);
        TaskListDataItem successorTask = createTask("successor", TaskState.Planned);
        successorTask.getPrevTasks().add(rootTask.getNodeRef());
        givenProject(PlanningMode.Planning, ProjectState.Planned, rootTask, successorTask);

        projectService.updateProjectStartDate(projectNodeRef, newStartDate);

        verify(nodeService, never()).setProperty(same(successorTask.getNodeRef()), any(), any());
    }

    @Test
    public void testNewStartDateKeepsManualStartTask() {
        TaskListDataItem manualTask = createTask("manual", TaskState.Planned);
        manualTask.setManualDate(TaskManualDate.Start);
        givenProject(PlanningMode.Planning, ProjectState.Planned, manualTask);

        projectService.updateProjectStartDate(projectNodeRef, newStartDate);

        verify(nodeService, never()).setProperty(same(manualTask.getNodeRef()), any(), any());
    }

    @Test
    public void testNewStartDateMovesSubProjectRootTask() {
        TaskListDataItem subProjectTask = createTask("subProject", TaskState.Planned);
        subProjectTask.setSubProject(new NodeRef("workspace://SpacesStore/sub-project"));
        givenProject(PlanningMode.Planning, ProjectState.Planned, subProjectTask);

        projectService.updateProjectStartDate(projectNodeRef, newStartDate);

        verify(nodeService).setProperty(subProjectTask.getNodeRef(), ProjectModel.PROP_TL_START, newStartDate);
    }

    @Test
    public void testNewStartDateMovesCancelledRootTask() {
        TaskListDataItem cancelledTask = createTask("cancelled", TaskState.Cancelled);
        givenProject(PlanningMode.Planning, ProjectState.Planned, cancelledTask);

        projectService.updateProjectStartDate(projectNodeRef, newStartDate);

        verify(nodeService).setProperty(cancelledTask.getNodeRef(), ProjectModel.PROP_TL_START, newStartDate);
    }

    @Test
    public void testNewStartDateIgnoredOnInProgressProject() {
        TaskListDataItem rootTask = createTask("root", TaskState.Planned);
        givenProject(PlanningMode.Planning, ProjectState.InProgress, rootTask);

        projectService.updateProjectStartDate(projectNodeRef, newStartDate);

        verify(nodeService, never()).setProperty(same(rootTask.getNodeRef()), any(), any());
    }

    @Test
    public void testNewStartDateIgnoredInRetroPlanning() {
        TaskListDataItem rootTask = createTask("root", TaskState.Planned);
        givenProject(PlanningMode.RetroPlanning, ProjectState.Planned, rootTask);

        projectService.updateProjectStartDate(projectNodeRef, newStartDate);

        verify(nodeService, never()).setProperty(same(rootTask.getNodeRef()), any(), any());
    }

    @Test
    public void testNewStartDateIgnoredOnTemplate() {
        TaskListDataItem rootTask = createTask("root", TaskState.Planned);
        givenProject(PlanningMode.Planning, ProjectState.Planned, rootTask);
        when(nodeService.hasAspect(projectNodeRef, BeCPGModel.ASPECT_ENTITY_TPL)).thenReturn(true);

        projectService.updateProjectStartDate(projectNodeRef, newStartDate);

        verify(nodeService, never()).setProperty(same(rootTask.getNodeRef()), any(), any());
    }

    @Test
    public void testExtractResourcesDropsUnresolvedRoleByDefault() {
        givenProjectManagerRoleNamespace();
        when(authorityDAO.getAuthorityName(roleGroupNodeRef)).thenReturn(PROJECT_MANAGER_ROLE);
        when(nodeService.getTargetAssocs(projectNodeRef, ProjectModel.ASSOC_PROJECT_MANAGER)).thenReturn(List.of());

        List<NodeRef> result = projectService.extractResources(projectNodeRef, List.of(roleGroupNodeRef));

        assertTrue(result.isEmpty());
    }

    @Test
    public void testExtractResourcesKeepsUnresolvedRoleWhenRequested() {
        givenProjectManagerRoleNamespace();
        when(authorityDAO.getAuthorityName(roleGroupNodeRef)).thenReturn(PROJECT_MANAGER_ROLE);
        when(nodeService.getTargetAssocs(projectNodeRef, ProjectModel.ASSOC_PROJECT_MANAGER)).thenReturn(List.of());

        List<NodeRef> result = projectService.extractResources(projectNodeRef, List.of(roleGroupNodeRef), true);

        assertEquals(List.of(roleGroupNodeRef), result);
    }

    @Test
    public void testExtractResourcesResolvesRoleOnceAssociationIsFilled() {
        givenProjectManagerRoleNamespace();
        when(authorityDAO.getAuthorityName(roleGroupNodeRef)).thenReturn(PROJECT_MANAGER_ROLE);
        when(nodeService.getTargetAssocs(projectNodeRef, ProjectModel.ASSOC_PROJECT_MANAGER))
                .thenReturn(List.of(new AssociationRef(projectNodeRef, ProjectModel.ASSOC_PROJECT_MANAGER, userNodeRef)));

        List<NodeRef> result = projectService.extractResources(projectNodeRef, List.of(roleGroupNodeRef), true);

        assertEquals(List.of(userNodeRef), result);
    }

    @Test
    public void testExtractResourcesDeduplicatesConcreteAndResolvedRoleUser() {
        givenProjectManagerRoleNamespace();
        when(authorityDAO.getAuthorityName(userNodeRef)).thenReturn("user1");
        when(authorityDAO.getAuthorityName(roleGroupNodeRef)).thenReturn(PROJECT_MANAGER_ROLE);
        when(nodeService.getTargetAssocs(projectNodeRef, ProjectModel.ASSOC_PROJECT_MANAGER))
                .thenReturn(List.of(new AssociationRef(projectNodeRef, ProjectModel.ASSOC_PROJECT_MANAGER, userNodeRef)));

        List<NodeRef> result = projectService.extractResources(projectNodeRef, List.of(userNodeRef, roleGroupNodeRef), true);

        assertEquals(List.of(userNodeRef), result);
    }

    @Test
    public void testIsRoleFieldMatchesExistingRoleGroup() {
        givenProjectManagerRoleNamespace();
        when(authorityDAO.getAuthorityNodeRefOrNull(PROJECT_MANAGER_ROLE)).thenReturn(roleGroupNodeRef);

        assertTrue(projectService.isRoleField(ProjectModel.ASSOC_PROJECT_MANAGER));
        assertFalse(projectService.isRoleField(ProjectModel.PROP_PROJECT_STATE));
        assertFalse(projectService.isRoleField(null));
    }

    private void givenProjectManagerRoleNamespace() {
        when(namespaceService.getNamespaceURI("pjt")).thenReturn(ProjectModel.PROJECT_URI);
        when(namespaceService.getPrefixes(ProjectModel.PROJECT_URI)).thenReturn(List.of("pjt"));
    }

    private void givenProject(PlanningMode planningMode, ProjectState projectState, TaskListDataItem... tasks) {
        ProjectData projectData = new ProjectData();
        projectData.setNodeRef(projectNodeRef);
        projectData.setTaskList(new ArrayList<>(List.of(tasks)));
        when(nodeService.getProperty(projectNodeRef, ProjectModel.PROP_PROJECT_PLANNING_MODE)).thenReturn(planningMode.toString());
        when(nodeService.getProperty(projectNodeRef, ProjectModel.PROP_PROJECT_STATE)).thenReturn(projectState.toString());
        when(alfrescoRepository.findOne(projectNodeRef)).thenReturn(projectData);
    }

    private TaskListDataItem createTask(String name, TaskState taskState) {
        return TaskListDataItem.build().withNodeRef(new NodeRef("workspace://SpacesStore/" + name)).withTaskName(name)
                .withTaskState(taskState).withStart(initialStartDate).withPrevTasks(new ArrayList<>());
    }

    private void givenScriptPath(String prefixPath) {
        Path path = mock(Path.class);
        when(path.toPrefixString(namespaceService)).thenReturn(prefixPath);
        when(nodeService.getPath(scriptNodeRef)).thenReturn(path);
    }

    @Test
    public void theLegendsAreCountedByOneFacetOfTheIndex() {
        NodeRef design = new NodeRef("workspace://SpacesStore/design");
        NodeRef quality = new NodeRef("workspace://SpacesStore/quality");
        BeCPGQueryBuilder queryBuilder = mock(BeCPGQueryBuilder.class, Answers.RETURNS_SELF);
        when(queryBuilder.getFacets()).thenReturn(Map.of("legends", List.of(new FacetBucket("design", 21))));
        try (MockedStatic<BeCPGQueryBuilder> builder = mockStatic(BeCPGQueryBuilder.class)) {
            builder.when(BeCPGQueryBuilder::isIndexQuerySupported).thenReturn(true);
            builder.when(BeCPGQueryBuilder::createQuery).thenReturn(queryBuilder);

            Map<NodeRef, Long> counts = projectService.getNbProjectsByLegends(List.of(design, quality), null);

            assertEquals(Map.of(design, 21L, quality, 0L), counts);
            verify(queryBuilder).facet("legends", ProjectModel.PROP_PROJECT_LEGENDS, 2);
            verify(queryBuilder, never()).indexedCount();
        }
    }

    @Test
    public void withoutIndexEachLegendIsCounted() {
        NodeRef design = new NodeRef("workspace://SpacesStore/design");
        BeCPGQueryBuilder queryBuilder = mock(BeCPGQueryBuilder.class, Answers.RETURNS_SELF);
        when(queryBuilder.indexedCount()).thenReturn(4L);
        try (MockedStatic<BeCPGQueryBuilder> builder = mockStatic(BeCPGQueryBuilder.class)) {
            builder.when(BeCPGQueryBuilder::isIndexQuerySupported).thenReturn(false);
            builder.when(BeCPGQueryBuilder::createQuery).thenReturn(queryBuilder);

            assertEquals(Map.of(design, 4L), projectService.getNbProjectsByLegends(List.of(design), null));
        }
    }
}
