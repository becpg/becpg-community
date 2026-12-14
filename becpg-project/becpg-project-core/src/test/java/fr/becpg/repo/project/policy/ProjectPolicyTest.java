package fr.becpg.repo.project.policy;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.when;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.repo.policy.BehaviourFilter;
import org.alfresco.service.cmr.repository.AssociationRef;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.QName;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.ProjectModel;
import fr.becpg.repo.project.ProjectService;
import fr.becpg.repo.project.data.ProjectState;

public class ProjectPolicyTest {

    private static final QName CUSTOM_ROLE_PROP = QName.createQName("http://www.example.com/model/custom/1.0", "rdManager");

    private static final QName NON_ROLE_PROP = QName.createQName("http://www.example.com/model/custom/1.0", "notes");

    private final NodeRef projectNodeRef = new NodeRef("workspace://SpacesStore/project");

    private final NodeRef personNodeRef = new NodeRef("workspace://SpacesStore/person");

    @Mock
    private NodeService nodeService;

    @Mock
    private BehaviourFilter policyBehaviourFilter;

    @Mock
    private ProjectService projectService;

    private List<NodeRef> queuedNodes;

    private ProjectPolicy policy;

    private AutoCloseable mocks;

    @Before
    public void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        queuedNodes = new ArrayList<>();
        policy = new ProjectPolicy() {
            @Override
            protected void queueNode(NodeRef nodeRef) {
                queuedNodes.add(nodeRef);
            }
        };
        policy.setNodeService(nodeService);
        policy.setPolicyBehaviourFilter(policyBehaviourFilter);
        policy.setProjectService(projectService);

        when(policyBehaviourFilter.isEnabled(BeCPGModel.TYPE_SYSTEM_ENTITY)).thenReturn(true);
        when(nodeService.exists(projectNodeRef)).thenReturn(true);
        when(nodeService.hasAspect(projectNodeRef, BeCPGModel.ASPECT_ENTITY_TPL)).thenReturn(false);
        when(nodeService.getProperty(projectNodeRef, ProjectModel.PROP_PROJECT_STATE)).thenReturn(ProjectState.InProgress.toString());
    }

    @After
    public void tearDown() throws Exception {
        mocks.close();
    }

    @Test
    public void testOnCreateRoleAssociationQueuesInProgressProject() {
        when(projectService.isRoleField(ProjectModel.ASSOC_PROJECT_MANAGER)).thenReturn(true);

        policy.onCreateAssociation(new AssociationRef(projectNodeRef, ProjectModel.ASSOC_PROJECT_MANAGER, personNodeRef));

        assertEquals(List.of(projectNodeRef), queuedNodes);
    }

    @Test
    public void testOnCreateNonRoleAssociationDoesNotQueueProject() {
        when(projectService.isRoleField(ProjectModel.ASSOC_PROJECT_ENTITY)).thenReturn(false);

        policy.onCreateAssociation(new AssociationRef(projectNodeRef, ProjectModel.ASSOC_PROJECT_ENTITY, personNodeRef));

        assertTrue(queuedNodes.isEmpty());
    }

    @Test
    public void testOnCreateRoleAssociationDoesNotQueuePlannedOrTemplateProject() {
        when(projectService.isRoleField(ProjectModel.ASSOC_PROJECT_MANAGER)).thenReturn(true);
        when(nodeService.getProperty(projectNodeRef, ProjectModel.PROP_PROJECT_STATE)).thenReturn(ProjectState.Planned.toString());

        policy.onCreateAssociation(new AssociationRef(projectNodeRef, ProjectModel.ASSOC_PROJECT_MANAGER, personNodeRef));

        assertTrue(queuedNodes.isEmpty());

        when(nodeService.getProperty(projectNodeRef, ProjectModel.PROP_PROJECT_STATE)).thenReturn(ProjectState.InProgress.toString());
        when(nodeService.hasAspect(projectNodeRef, BeCPGModel.ASPECT_ENTITY_TPL)).thenReturn(true);

        policy.onCreateAssociation(new AssociationRef(projectNodeRef, ProjectModel.ASSOC_PROJECT_MANAGER, personNodeRef));

        assertTrue(queuedNodes.isEmpty());
    }

    @Test
    public void testOnUpdateRolePropertyQueuesInProgressProject() {
        when(projectService.isRoleField(CUSTOM_ROLE_PROP)).thenReturn(true);
        Map<QName, Serializable> before = new HashMap<>();
        Map<QName, Serializable> after = new HashMap<>();
        after.put(CUSTOM_ROLE_PROP, "user1");

        policy.onUpdateProperties(projectNodeRef, before, after);

        assertEquals(List.of(projectNodeRef), queuedNodes);
    }

    @Test
    public void testOnUpdateNonRolePropertyDoesNotQueueProject() {
        when(projectService.isRoleField(NON_ROLE_PROP)).thenReturn(false);
        Map<QName, Serializable> before = new HashMap<>();
        Map<QName, Serializable> after = new HashMap<>();
        after.put(NON_ROLE_PROP, "some text");

        policy.onUpdateProperties(projectNodeRef, before, after);

        assertTrue(queuedNodes.isEmpty());
    }
}
