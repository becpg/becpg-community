package fr.becpg.repo.supplier.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.List;
import java.util.Set;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.repository.StoreRef;
import org.alfresco.service.cmr.security.AuthorityService;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.util.GUID;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.model.ProjectModel;
import fr.becpg.model.SystemGroup;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.project.data.ProjectState;

/**
 * Unit tests for {@link SupplierPortalServiceImpl}: only an open project sent to a supplier blocks a
 * new supplier project, and only supplier accounts, never internal or administrator accounts, join
 * the <code>EXTERNAL_SUPPLIER_</code> group of a supplier.
 */
public class SupplierPortalServiceImplTest {

    private static final String SUPPLIER_PROJECT_NAME = "Supplier project";

    private static final String NPD_PROJECT_NAME = "NPD project";

    private static final String SUPPLIER_CODE = "SUP1";

    private static final String SUPPLIER_GROUP = PermissionService.GROUP_PREFIX + "EXTERNAL_SUPPLIER_" + SUPPLIER_CODE;

    private static final String SUPPLIER_USER = "supplier@example.com";

    private static final String INTERNAL_USER = "internal";

    private static final String ADMIN_USER = "admin";

    @Mock
    private AuthorityService authorityService;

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

    @Test
    public void selectSupplierAccountsDropsInternalAndAdminAccounts() {
        NodeRef supplier = person(SUPPLIER_USER, Collections.emptySet());
        NodeRef internal = person(INTERNAL_USER, Set.of(PermissionService.GROUP_PREFIX + SystemGroup.LicenseWriteNamed));
        NodeRef admin = adminPerson();

        assertEquals(List.of(supplier), supplierPortalService.selectSupplierAccounts(List.of(internal, supplier, admin)));
    }

    @Test
    public void selectSupplierAccountsRemovesDuplicatesAndNodesWithoutUserName() {
        NodeRef supplier = person(SUPPLIER_USER, Collections.emptySet());
        NodeRef noUserName = newNodeRef();

        assertEquals(List.of(supplier), supplierPortalService.selectSupplierAccounts(List.of(supplier, noUserName, supplier)));
    }

    @Test
    public void supplierGroupReceivesSupplierAccount() {
        NodeRef supplier = person(SUPPLIER_USER, Collections.emptySet());

        supplierPortalService.getOrCreateSupplierGroup(supplierWithCode(), List.of(supplier));

        verify(authorityService).addAuthority(SUPPLIER_GROUP, SUPPLIER_USER);
    }

    @Test
    public void supplierGroupRejectsInternalAndAdminAccounts() {
        NodeRef internal = person(INTERNAL_USER, Set.of(PermissionService.GROUP_PREFIX + SystemGroup.LicenseReadConcurrent));
        NodeRef admin = adminPerson();

        supplierPortalService.getOrCreateSupplierGroup(supplierWithCode(), List.of(internal, admin));

        verify(authorityService, never()).addAuthority(anyString(), eq(INTERNAL_USER));
        verify(authorityService, never()).addAuthority(anyString(), eq(ADMIN_USER));
    }

    private NodeRef supplierWithCode() {
        NodeRef supplierNodeRef = newNodeRef();
        when(nodeService.getProperty(supplierNodeRef, BeCPGModel.PROP_CODE)).thenReturn(SUPPLIER_CODE);
        when(authorityService.authorityExists(SUPPLIER_GROUP)).thenReturn(true);
        return supplierNodeRef;
    }

    private NodeRef adminPerson() {
        NodeRef admin = person(ADMIN_USER, Collections.emptySet());
        when(authorityService.isAdminAuthority(ADMIN_USER)).thenReturn(true);
        return admin;
    }

    private NodeRef person(String userName, Set<String> authorities) {
        NodeRef personNodeRef = newNodeRef();
        when(nodeService.getProperty(personNodeRef, ContentModel.PROP_USERNAME)).thenReturn(userName);
        when(authorityService.getAuthoritiesForUser(userName)).thenReturn(authorities);
        return personNodeRef;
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
