package fr.becpg.repo.project.impl;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.ProjectModel;

/**
 * Unit tests of the order of the project list: hierarchy first, then the sorted property.
 */
public class ProjectListSortPluginTest {

	private static final String STORE = "workspace://SpacesStore/";
	private static final NodeRef BAKERY = new NodeRef(STORE + "bakery");
	private static final NodeRef DAIRY = new NodeRef(STORE + "dairy");
	private static final NodeRef OLD_BAKERY_PROJECT = new NodeRef(STORE + "p1");
	private static final NodeRef NEW_BAKERY_PROJECT = new NodeRef(STORE + "p2");
	private static final NodeRef DAIRY_PROJECT = new NodeRef(STORE + "p3");
	private static final NodeRef UNCLASSIFIED_PROJECT = new NodeRef(STORE + "p4");

	@Mock
	private NodeService nodeService;

	@InjectMocks
	private ProjectListSortPlugin plugin;

	private AutoCloseable mocks;

	@Before
	public void setUp() {
		mocks = MockitoAnnotations.openMocks(this);
		when(nodeService.getProperty(BAKERY, BeCPGModel.PROP_LKV_VALUE)).thenReturn("Bakery");
		when(nodeService.getProperty(DAIRY, BeCPGModel.PROP_LKV_VALUE)).thenReturn("Dairy");
		mockProject(OLD_BAKERY_PROJECT, BAKERY, new Date(1000L), "B");
		mockProject(NEW_BAKERY_PROJECT, BAKERY, new Date(2000L), "A");
		mockProject(DAIRY_PROJECT, DAIRY, new Date(3000L), "C");
		mockProject(UNCLASSIFIED_PROJECT, null, new Date(4000L), "D");
	}

	@After
	public void tearDown() throws Exception {
		mocks.close();
	}

	@Test
	public void sortsByHierarchyThenByMostRecentCreationByDefault() {
		List<NodeRef> projects = projects(UNCLASSIFIED_PROJECT, DAIRY_PROJECT, OLD_BAKERY_PROJECT, NEW_BAKERY_PROJECT);

		plugin.sort(projects, new HashMap<>());

		assertEquals(List.of(NEW_BAKERY_PROJECT, OLD_BAKERY_PROJECT, DAIRY_PROJECT, UNCLASSIFIED_PROJECT), projects);
	}

	@Test
	public void sortsByTheRequestedPropertyInsideAHierarchy() {
		List<NodeRef> projects = projects(OLD_BAKERY_PROJECT, NEW_BAKERY_PROJECT);

		plugin.sort(projects, Map.of("@" + ContentModel.PROP_NAME, true));

		assertEquals(List.of(NEW_BAKERY_PROJECT, OLD_BAKERY_PROJECT), projects);
	}

	@Test
	public void readsEachProjectAndEachHierarchyOnce() {
		List<NodeRef> projects = projects(UNCLASSIFIED_PROJECT, DAIRY_PROJECT, OLD_BAKERY_PROJECT, NEW_BAKERY_PROJECT);

		plugin.sort(projects, new HashMap<>());

		verify(nodeService, times(1)).getProperty(OLD_BAKERY_PROJECT, ContentModel.PROP_CREATED);
		verify(nodeService, times(1)).getProperty(BAKERY, BeCPGModel.PROP_LKV_VALUE);
	}

	private List<NodeRef> projects(NodeRef... nodeRefs) {
		return new ArrayList<>(List.of(nodeRefs));
	}

	private void mockProject(NodeRef project, NodeRef hierarchy, Date created, String name) {
		when(nodeService.getProperty(project, ProjectModel.PROP_PROJECT_HIERARCHY1)).thenReturn(hierarchy);
		when(nodeService.getProperty(project, ContentModel.PROP_CREATED)).thenReturn(created);
		when(nodeService.getProperty(project, ContentModel.PROP_NAME)).thenReturn(name);
	}
}
