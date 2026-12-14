package fr.becpg.repo.supplier.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.List;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.repository.StoreRef;
import org.alfresco.util.GUID;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.model.ProjectModel;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.project.data.ProjectState;

/**
 * Unit tests for {@link SupplierPortalServiceImpl#findOpenSupplierProject(NodeRef)}: only an open
 * project sent to a supplier blocks a new supplier project, not any project working on the entity.
 */
public class SupplierPortalServiceImplTest {

    private static final String SUPPLIER_PROJECT_NAME = "Supplier project";

    private static final String NPD_PROJECT_NAME = "NPD project";

    @Mock
    private AssociationService associationService;

    @Mock
    private NodeService nodeService;

    @InjectMocks
    private SupplierPortalServiceImpl supplierPortalService;

    private final NodeRef entityNodeRef = newNodeRef();

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        when(associationService.getSourcesAssocs(entityNodeRef, BeCPGModel.ASSOC_BRANCH_FROM_ENTITY)).thenReturn(Collections.emptyList());
    }

    @Test
    public void openProjectWithoutSupplierAccountsIsNotASupplierProject() {
        NodeRef npdProject = project(NPD_PROJECT_NAME, ProjectState.InProgress, Collections.emptyList());
        projectsOnEntity(npdProject);

        assertNull(supplierPortalService.findOpenSupplierProject(entityNodeRef));
    }

    @Test
    public void openProjectWithSupplierAccountsIsFound() {
        NodeRef npdProject = project(NPD_PROJECT_NAME, ProjectState.InProgress, Collections.emptyList());
        NodeRef supplierProject = project(SUPPLIER_PROJECT_NAME, ProjectState.InProgress, List.of(newNodeRef()));
        projectsOnEntity(npdProject, supplierProject);

        assertEquals(SUPPLIER_PROJECT_NAME, supplierPortalService.findOpenSupplierProject(entityNodeRef));
    }

    @Test
    public void completedSupplierProjectDoesNotBlock() {
        NodeRef supplierProject = project(SUPPLIER_PROJECT_NAME, ProjectState.Completed, List.of(newNodeRef()));
        projectsOnEntity(supplierProject);

        assertNull(supplierPortalService.findOpenSupplierProject(entityNodeRef));
    }

    private void projectsOnEntity(NodeRef... projects) {
        when(associationService.getSourcesAssocs(entityNodeRef, ProjectModel.ASSOC_PROJECT_ENTITY)).thenReturn(List.of(projects));
    }

    private NodeRef project(String name, ProjectState state, List<NodeRef> supplierAccounts) {
        NodeRef projectNodeRef = newNodeRef();
        when(nodeService.getProperty(projectNodeRef, ProjectModel.PROP_PROJECT_STATE)).thenReturn(state.toString());
        when(nodeService.getProperty(projectNodeRef, ContentModel.PROP_NAME)).thenReturn(name);
        when(associationService.getTargetAssocs(projectNodeRef, PLMModel.ASSOC_SUPPLIER_ACCOUNTS)).thenReturn(supplierAccounts);
        return projectNodeRef;
    }

    private static NodeRef newNodeRef() {
        return new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, GUID.generate());
    }
}
