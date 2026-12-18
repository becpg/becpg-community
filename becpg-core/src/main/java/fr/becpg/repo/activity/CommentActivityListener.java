package fr.becpg.repo.activity;

import java.io.Serializable;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.policy.BehaviourFilter;
import org.alfresco.repo.workflow.PackageManager;
import org.alfresco.repo.workflow.WorkflowModel;
import org.alfresco.service.cmr.repository.ContentReader;
import org.alfresco.service.cmr.repository.ContentService;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.PersonService;
import org.alfresco.service.cmr.version.Version;
import org.alfresco.service.cmr.version.VersionHistory;
import org.alfresco.service.cmr.version.VersionService;
import org.alfresco.service.cmr.workflow.WorkflowDefinition;
import org.alfresco.service.cmr.workflow.WorkflowPath;
import org.alfresco.service.cmr.workflow.WorkflowService;
import org.alfresco.service.cmr.workflow.WorkflowTask;
import org.alfresco.service.cmr.workflow.WorkflowTaskQuery;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONObject;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.activity.CommentMentionParser.CommentMentions;
import fr.becpg.repo.activity.data.ActivityListDataItem;
import fr.becpg.repo.activity.data.ActivityType;
import fr.becpg.repo.helper.AuthorityHelper;

/**
 * <p>CommentActivityListener class.</p>
 *
 * @author matthieu
 */
@Service
public class CommentActivityListener implements InitializingBean, EntityActivityListener {

	@Autowired
	private PersonService personService;

	@Autowired
	private ContentService contentService;

	@Autowired
	@Qualifier("WorkflowService")
	private WorkflowService workflowService;

	@Autowired
	private NodeService nodeService;

	@Autowired
	private BehaviourFilter policyBehaviourFilter;

	@Autowired
	private VersionService versionService;

	private PackageManager packageMgr;

	private static final String ADHOC_WORKFLOW_DEFINITION = "activiti$activitiAdhoc";

	private static final String ADHOC_TASK_NAME = "wf:adhocTask";

	private final CommentMentionParser mentionParser = new CommentMentionParser();

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(CommentActivityListener.class);

	/** {@inheritDoc} */
	@Override
	public void afterPropertiesSet() throws Exception {
		packageMgr = new PackageManager(workflowService, nodeService, policyBehaviourFilter, null);
	}

	/** {@inheritDoc} */
	@Override
	public void notify(NodeRef entityNodeRef, ActivityListDataItem activityListDataItem) {
		JSONObject activityData = new JSONObject(activityListDataItem.getActivityData());

		if (ActivityType.Comment.equals(activityListDataItem.getActivityType())) {

			NodeRef commentNodeRef = new NodeRef(activityData.getString("commentNodeRef"));

			ContentReader reader = contentService.getReader(commentNodeRef, ContentModel.PROP_CONTENT);

			if (reader != null) {
				String comment = reader.getContentString();
				sendCommentNotification(comment, entityNodeRef, commentNodeRef);
			}

		} else if (ActivityType.Version.equals(activityListDataItem.getActivityType())) {

			String versionLabel = activityData.getString("versionLabel");

			VersionHistory versionHistory = versionService.getVersionHistory(entityNodeRef);

			if (versionHistory != null) {
				Version version = versionHistory.getVersion(versionLabel);

				if (version != null) {
					sendCommentNotification(version.getDescription(), entityNodeRef, null);
				}
			}
		}
	}

	/**
	 * Notifies the users mentioned in a comment through an ad hoc task, or copies an edited comment into the task it
	 * already started. A user is notified only when the comment is visible to them: an external user mentioned in a
	 * restricted comment is ignored.
	 *
	 * @param comment the comment content, in HTML
	 * @param entityNodeRef the commented entity
	 * @param commentNodeRef the comment, null for a version description
	 */
	private void sendCommentNotification(String comment, NodeRef entityNodeRef, NodeRef commentNodeRef) {
		if (commentNodeRef == null) {
			return;
		}
		CommentMentions mentions = mentionParser.parse(comment);
		if (mentions.userNames().isEmpty()) {
			return;
		}
		MentionedComment mentionedComment = new MentionedComment(mentions.text(), entityNodeRef, commentNodeRef);
		String workflowInstanceId = (String) nodeService.getProperty(commentNodeRef, ContentModel.PROP_DESCRIPTION);
		if ((workflowInstanceId == null) || workflowInstanceId.isBlank()) {
			startMentionWorkflow(mentions.userNames(), mentionedComment);
		} else {
			updateMentionTask(workflowInstanceId, mentionedComment);
		}
	}

	/**
	 * A comment that mentions users, as its mention task needs it.
	 *
	 * @param text the comment text without its mentions
	 * @param entityNodeRef the commented entity
	 * @param commentNodeRef the comment
	 */
	private record MentionedComment(String text, NodeRef entityNodeRef, NodeRef commentNodeRef) {
	}

	/**
	 * Tells whether a user may receive the mention task of a comment.
	 *
	 * @param commentNodeRef the comment
	 * @param userName the mentioned or assigned user, may be null
	 * @return false for an unknown user, or for an external user when the comment is restricted
	 */
	private boolean canBeNotified(NodeRef commentNodeRef, String userName) {
		if ((userName == null) || !personService.personExists(userName)) {
			return false;
		}
		boolean restricted = Boolean.TRUE.equals(nodeService.getProperty(commentNodeRef, BeCPGModel.PROP_RESTRICTED_ACCESS));
		if (restricted && AuthorityHelper.isExternalUser(userName)) {
			if (logger.isDebugEnabled()) {
				logger.debug("External user " + userName + " is not notified of the restricted comment " + commentNodeRef);
			}
			return false;
		}
		return true;
	}

	/**
	 * Starts the mention task of a comment, assigned to the first mentioned user who may receive it, and keeps the
	 * workflow id on the comment so that an edit updates the same task.
	 *
	 * @param userNames the mentioned users, in the order they appear
	 * @param mentionedComment the comment
	 */
	private void startMentionWorkflow(List<String> userNames, MentionedComment mentionedComment) {
		for (String userName : userNames) {
			if (canBeNotified(mentionedComment.commentNodeRef(), userName)) {
				startMentionWorkflow(userName, mentionedComment);
				return;
			}
		}
	}

	/**
	 * Starts an ad hoc task assigned to a user, carrying the comment text and the commented entity.
	 *
	 * @param userName the assignee
	 * @param mentionedComment the comment
	 */
	private void startMentionWorkflow(String userName, MentionedComment mentionedComment) {
		NodeRef entityNodeRef = mentionedComment.entityNodeRef();
		String itemName = (String) nodeService.getProperty(entityNodeRef, ContentModel.PROP_NAME);
		NodeRef packageRef = packageMgr.create(null);

		Map<QName, Serializable> params = new HashMap<>();
		params.put(WorkflowModel.ASSOC_PACKAGE, packageRef);
		params.put(WorkflowModel.PROP_WORKFLOW_DESCRIPTION, mentionedComment.text());
		params.put(WorkflowModel.ASSOC_ASSIGNEE, (Serializable) Arrays.asList(personService.getPerson(userName)));
		params.put(WorkflowModel.PROP_WORKFLOW_PRIORITY, 2);
		params.put(WorkflowModel.PROP_SEND_EMAIL_NOTIFICATIONS, true);

		nodeService.addChild(packageRef, entityNodeRef, WorkflowModel.ASSOC_PACKAGE_CONTAINS,
				QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, QName.createValidLocalName(itemName)));

		WorkflowDefinition workflowDefinition = workflowService.getDefinitionByName(ADHOC_WORKFLOW_DEFINITION);
		WorkflowPath workflowPath = workflowService.startWorkflow(workflowDefinition.getId(), params);

		if ((workflowPath != null) && (workflowPath.getInstance() != null)) {
			nodeService.setProperty(mentionedComment.commentNodeRef(), ContentModel.PROP_DESCRIPTION, workflowPath.getInstance().getId());
		} else {
			logger.warn("Workflow started for comment " + mentionedComment.commentNodeRef() + " but returned a null workflowPath or instance.");
		}
	}

	/**
	 * Copies the edited comment into its mention task, unless the task is assigned to a user the comment is no longer
	 * visible to: a comment restricted after it was posted must not reach the external user it first mentioned.
	 *
	 * @param workflowInstanceId the mention workflow kept on the comment
	 * @param mentionedComment the edited comment
	 */
	private void updateMentionTask(String workflowInstanceId, MentionedComment mentionedComment) {
		WorkflowTaskQuery tasksQuery = new WorkflowTaskQuery();
		tasksQuery.setTaskState(null);
		tasksQuery.setActive(null);
		tasksQuery.setProcessId(workflowInstanceId);
		List<WorkflowTask> tasks = workflowService.queryTasks(tasksQuery, true);

		if (tasks != null) {
			for (WorkflowTask task : tasks) {
				if (ADHOC_TASK_NAME.equals(task.getName())) {
					Map<QName, Serializable> taskProperties = task.getProperties();
					if (canBeNotified(mentionedComment.commentNodeRef(), (String) taskProperties.get(ContentModel.PROP_OWNER))) {
						taskProperties.put(WorkflowModel.PROP_DESCRIPTION, mentionedComment.text());
						workflowService.updateTask(task.getId(), taskProperties, null, null);
					}
					return;
				}
			}
		}
	}

}
