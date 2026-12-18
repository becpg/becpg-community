package fr.becpg.repo.project.impl;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.ProjectModel;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.AttributeExtractorService;

/**
 * Unit tests of the order of the tasks in the resources view: resource name, then start date.
 */
public class ResourcesSortPluginTest {

	private static final String STORE = "workspace://SpacesStore/";
	private static final NodeRef ANNA = new NodeRef(STORE + "anna");
	private static final NodeRef BOB = new NodeRef(STORE + "bob");
	private static final NodeRef ANNA_LATE_TASK = new NodeRef(STORE + "t1");
	private static final NodeRef ANNA_EARLY_TASK = new NodeRef(STORE + "t2");
	private static final NodeRef BOB_TASK = new NodeRef(STORE + "t3");
	private static final NodeRef UNASSIGNED_TASK = new NodeRef(STORE + "t4");

	@Mock
	private NodeService nodeService;

	@Mock
	private AssociationService associationService;

	@Mock
	private AttributeExtractorService attributeExtractorService;

	@InjectMocks
	private ResourcesSortPlugin plugin;

	private AutoCloseable mocks;

	@Before
	public void setUp() {
		mocks = MockitoAnnotations.openMocks(this);
		when(attributeExtractorService.extractPropName(ANNA)).thenReturn("anna");
		when(attributeExtractorService.extractPropName(BOB)).thenReturn("Bob");
		mockTask(ANNA_LATE_TASK, ANNA, new Date(2000L));
		mockTask(ANNA_EARLY_TASK, ANNA, new Date(1000L));
		mockTask(BOB_TASK, BOB, new Date(500L));
		mockTask(UNASSIGNED_TASK, null, new Date(100L));
	}

	@After
	public void tearDown() throws Exception {
		mocks.close();
	}

	@Test
	public void sortsByResourceNameThenByStartDateAndPutsUnassignedTasksLast() {
		List<NodeRef> tasks = new ArrayList<>(List.of(UNASSIGNED_TASK, BOB_TASK, ANNA_LATE_TASK, ANNA_EARLY_TASK));

		plugin.sort(tasks, new HashMap<>());

		assertEquals(List.of(ANNA_EARLY_TASK, ANNA_LATE_TASK, BOB_TASK, UNASSIGNED_TASK), tasks);
	}

	@Test
	public void readsTheNameOfAResourceOnceForAllItsTasks() {
		List<NodeRef> tasks = new ArrayList<>(List.of(ANNA_LATE_TASK, ANNA_EARLY_TASK, BOB_TASK));

		plugin.sort(tasks, new HashMap<>());

		verify(attributeExtractorService, times(1)).extractPropName(ANNA);
		verify(associationService, times(1)).getTargetAssoc(ANNA_LATE_TASK, ProjectModel.ASSOC_TL_RESOURCES);
	}

	private void mockTask(NodeRef task, NodeRef resource, Date start) {
		when(associationService.getTargetAssoc(task, ProjectModel.ASSOC_TL_RESOURCES)).thenReturn(resource);
		when(nodeService.getProperty(task, ProjectModel.PROP_TL_START)).thenReturn(start);
	}
}
