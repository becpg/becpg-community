package fr.becpg.repo.activity;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.Serializable;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.ContentReader;
import org.alfresco.service.cmr.repository.ContentService;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.PersonService;
import org.alfresco.service.cmr.workflow.WorkflowDefinition;
import org.alfresco.service.cmr.workflow.WorkflowService;
import org.alfresco.service.cmr.workflow.WorkflowTask;
import org.alfresco.service.cmr.workflow.WorkflowTaskQuery;
import org.alfresco.service.namespace.QName;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.activity.data.ActivityListDataItem;
import fr.becpg.repo.activity.data.ActivityType;
import fr.becpg.repo.helper.AuthorityHelper;

/**
 * Unit tests for the mention notifications of {@link CommentActivityListener}.
 */
public class CommentActivityListenerTest {

	private static final String SUPPLIER = "supplier";
	private static final String EMPLOYEE = "employee";
	private static final String MENTION_WORKFLOW_ID = "activiti$42";

	private final NodeRef entityNodeRef = new NodeRef("workspace://SpacesStore/entity");
	private final NodeRef commentNodeRef = new NodeRef("workspace://SpacesStore/comment");

	@Mock
	private PersonService personService;

	@Mock
	private ContentService contentService;

	@Mock
	private WorkflowService workflowService;

	@Mock
	private NodeService nodeService;

	@InjectMocks
	private CommentActivityListener listener;

	private AutoCloseable mocks;

	private MockedStatic<AuthorityHelper> authorityHelper;

	@Before
	public void setUp() throws Exception {
		mocks = MockitoAnnotations.openMocks(this);
		authorityHelper = mockStatic(AuthorityHelper.class);
		authorityHelper.when(() -> AuthorityHelper.isExternalUser(SUPPLIER)).thenReturn(true);
		when(personService.personExists(any())).thenReturn(true);
		WorkflowDefinition adhocDefinition = mock(WorkflowDefinition.class);
		when(workflowService.getDefinitionByName(any())).thenReturn(adhocDefinition);
		when(workflowService.queryTasks(any(WorkflowTaskQuery.class), anyBoolean())).thenReturn(Collections.emptyList());
		when(nodeService.getProperty(entityNodeRef, ContentModel.PROP_NAME)).thenReturn("Product");
		listener.afterPropertiesSet();
	}

	@After
	public void tearDown() throws Exception {
		authorityHelper.close();
		mocks.close();
	}

	@Test
	public void shouldNotNotifyAnExternalUserMentionedInARestrictedComment() {
		givenComment("<p>@" + SUPPLIER + " please check</p>", true);

		listener.notify(entityNodeRef, commentActivity());

		verify(workflowService, never()).startWorkflow(any(), any());
	}

	@Test
	public void shouldNotifyAnExternalUserMentionedInAPublicComment() {
		givenComment("<p>@" + SUPPLIER + " please check</p>", false);

		listener.notify(entityNodeRef, commentActivity());

		verify(workflowService, times(1)).startWorkflow(any(), any());
	}

	@Test
	public void shouldNotifyAnInternalUserMentionedInARestrictedComment() {
		givenComment("<p>@" + EMPLOYEE + " please check</p>", true);

		listener.notify(entityNodeRef, commentActivity());

		verify(workflowService, times(1)).startWorkflow(any(), any());
	}

	@Test
	public void shouldNotCopyARestrictedCommentIntoTheTaskOfAnExternalUser() {
		givenComment("<p>@" + EMPLOYEE + " please check</p>", true);
		givenMentionTaskAssignedTo(SUPPLIER);

		listener.notify(entityNodeRef, commentActivity());

		verify(workflowService, never()).updateTask(any(), any(), any(), any());
	}

	@Test
	public void shouldUpdateTheMentionTaskOnceWhenTheEditedCommentMentionsSeveralUsers() {
		givenComment("<p>@" + EMPLOYEE + " @" + SUPPLIER + " please check</p>", false);
		givenMentionTaskAssignedTo(EMPLOYEE);

		listener.notify(entityNodeRef, commentActivity());

		verify(workflowService, times(1)).updateTask(any(), any(), any(), any());
	}

	private void givenMentionTaskAssignedTo(String assignee) {
		Map<QName, Serializable> properties = new HashMap<>();
		properties.put(ContentModel.PROP_OWNER, assignee);
		WorkflowTask task = new WorkflowTask("activiti$task", null, "wf:adhocTask", null, null, null, null, properties);
		when(workflowService.queryTasks(any(WorkflowTaskQuery.class), anyBoolean())).thenReturn(List.of(task));
		when(nodeService.getProperty(commentNodeRef, ContentModel.PROP_DESCRIPTION)).thenReturn(MENTION_WORKFLOW_ID);
	}

	private void givenComment(String content, boolean restricted) {
		ContentReader reader = mock(ContentReader.class);
		when(reader.getContentString()).thenReturn(content);
		when(contentService.getReader(commentNodeRef, ContentModel.PROP_CONTENT)).thenReturn(reader);
		when(nodeService.getProperty(commentNodeRef, BeCPGModel.PROP_RESTRICTED_ACCESS)).thenReturn(restricted);
	}

	private ActivityListDataItem commentActivity() {
		ActivityListDataItem activity = new ActivityListDataItem();
		activity.setActivityType(ActivityType.Comment);
		activity.setActivityData(new JSONObject().put("commentNodeRef", commentNodeRef.toString()).toString());
		return activity;
	}
}
