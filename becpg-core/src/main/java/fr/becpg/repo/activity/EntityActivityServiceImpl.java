package fr.becpg.repo.activity;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.alfresco.model.ContentModel;
import org.alfresco.model.DataListModel;
import org.alfresco.repo.dictionary.constraint.ListOfValuesConstraint;
import org.alfresco.repo.forum.CommentService;
import org.alfresco.repo.policy.BehaviourFilter;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.service.cmr.activities.ActivityService;
import org.alfresco.service.cmr.dictionary.ConstraintDefinition;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.ContentReader;
import org.alfresco.service.cmr.repository.ContentService;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.version.VersionType;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.alfresco.util.ISO8601DateFormat;
import org.alfresco.util.Pair;
import org.alfresco.util.transaction.TransactionSupportUtil;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.extensions.surf.util.I18NUtil;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.activity.data.ActivityEvent;
import fr.becpg.repo.activity.data.ActivityListDataItem;
import fr.becpg.repo.activity.data.ActivityType;
import fr.becpg.repo.activity.data.DataListStateTransition;
import fr.becpg.repo.activity.helper.AuditActivityHelper;
import fr.becpg.repo.audit.model.AuditQuery;
import fr.becpg.repo.audit.model.AuditScope;
import fr.becpg.repo.audit.model.AuditType;
import fr.becpg.repo.audit.plugin.impl.ActivityAuditPlugin;
import fr.becpg.repo.audit.service.BeCPGAuditService;
import fr.becpg.repo.batch.BatchInfo;
import fr.becpg.repo.batch.BatchPriority;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.entity.EntityListDAO;
import fr.becpg.repo.entity.EntityService;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.AttributeExtractorService;
import fr.becpg.repo.helper.LargeTextHelper;
import fr.becpg.repo.helper.json.JsonData;
import fr.becpg.repo.helper.json.JsonHelper;

/**
 * <p>EntityActivityServiceImpl class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
@Service("entityActivityService")
public class EntityActivityServiceImpl implements EntityActivityService {

	/** Constant <code>NO_ACTIVITY_MESSAGE="No activity on entity template or pendi"{trunked}</code> */
	private static final String NO_ACTIVITY_MESSAGE = "No activity on entity template or pending delete node";

	/** Constant <code>logger</code> */
	private static Log logger = LogFactory.getLog(EntityActivityServiceImpl.class);

	/** Constant <code>ML_TEXT_SIZE_LIMIT=200</code> */
	public static final int ML_TEXT_SIZE_LIMIT = 200;

	/**
	 * Character budget of an activity payload, derived from the byte budget of the audit column at
	 * the worst case of four UTF-8 bytes per character, so that the payload fits whatever the script
	 * it is written in.
	 */
	private static final int MAX_ACTIVITY_DATA_LENGTH = LargeTextHelper.MAX_LOCALE_SIZE_BYTES / 4;

	/** Constant <code>EXPORT_ACTIVITY="fr.becpg.export"</code> */
	private static final String EXPORT_ACTIVITY = "fr.becpg.export";

	private static final String KEY_RECENT_ACTIVITIES = EntityActivityServiceImpl.class.getName() + ".recentActivities";

	private static final long MERGE_WINDOW_MS = 60L * 60L * 1000L;

	/** Constant <code>SORT_MAP</code> */
	private static final Map<String, Boolean> SORT_MAP;
	static {
		SORT_MAP = new LinkedHashMap<>();
		SORT_MAP.put("@cm:created", true);
	}

	@Autowired
	private EntityActivityCleaner entityActivityCleaner;

	@Autowired
	private EntityListDAO entityListDAO;

	@Autowired
	private EntityService entityService;

	@Autowired
	private AssociationService associationService;

	@Autowired
	private NodeService nodeService;

	@Autowired
	private AttributeExtractorService attributeExtractorService;

	@Autowired
	private CommentService commentService;

	@Autowired
	private ContentService contentService;

	@Autowired
	private EntityDictionaryService entityDictionaryService;

	@Autowired
	private EntityActivityListener[] entityActivityListeners;

	@Autowired
	private EntityActivityPlugin[] entityActivityPlugins;

	@Autowired
	NamespaceService namespaceService;

	@Autowired
	public DictionaryService dictionaryService;

	@Autowired
	private BehaviourFilter policyBehaviourFilter;

	@Autowired
	private ActivityService activityService;

	@Autowired
	private BeCPGAuditService beCPGAuditService;

	/** {@inheritDoc} */
	@Override
	public boolean isMatchingStateProperty(QName propName) {

		for (EntityActivityPlugin entityActivityPlugin : entityActivityPlugins) {
			if (entityActivityPlugin.isMatchingStateProperty(propName)) {
				return true;
			}
		}

		return false;
	}

	/** {@inheritDoc} */
	@Override
	public boolean isIgnoreStateProperty(QName propName) {

		for (EntityActivityPlugin entityActivityPlugin : entityActivityPlugins) {
			if (entityActivityPlugin.isIgnoreStateProperty(propName)) {
				return true;
			}
		}

		return false;
	}

	/** {@inheritDoc} */
	@Override
	public boolean postCommentActivity(NodeRef entityNodeRef, NodeRef commentNodeRef, ActivityEvent activityEvent) {
		return postCommentActivity(entityNodeRef, commentNodeRef, activityEvent, true) != null;
	}

	/** {@inheritDoc} */
	@Override
	public ActivityListDataItem postCommentActivity(NodeRef entityNodeRef, NodeRef commentNodeRef, ActivityEvent activityEvent,
			boolean notifyObservers) {
		if (commentNodeRef != null) {
			try {
				policyBehaviourFilter.disableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
				NodeRef activityListNodeRef = getActivityList(entityNodeRef);

				// No list no activity
				if (activityListNodeRef != null) {

					if (nodeService.hasAspect(activityListNodeRef, ContentModel.ASPECT_PENDING_DELETE)) {
						logger.debug(NO_ACTIVITY_MESSAGE);
						return null;
					}

					ActivityListDataItem activityListDataItem = new ActivityListDataItem();
					JSONObject data = new JSONObject();
					data.put(PROP_COMMENT_NODEREF, commentNodeRef);
					data.put(PROP_ACTIVITY_EVENT, activityEvent.toString());

					NodeRef itemNodeRef = commentService.getDiscussableAncestor(commentNodeRef);

					QName itemType = nodeService.getType(itemNodeRef);

					if (entityDictionaryService.isSubClass(itemType, BeCPGModel.TYPE_ENTITYLIST_ITEM)) {
						data.put(PROP_DATALIST_NODEREF, itemNodeRef);

						NodeRef charactNodeRef = getMatchingCharactNodeRef(itemNodeRef);

						if (charactNodeRef != null) {
							data.put(PROP_TITLE, attributeExtractorService.extractPropName(charactNodeRef));
						} else if (attributeExtractorService.hasAttributeExtractorPlugin(itemNodeRef)) {
							data.put(PROP_TITLE, attributeExtractorService.extractPropName(itemNodeRef));
						} else {
							data.put(PROP_TITLE, attributeExtractorService.extractMetadata(itemType, itemNodeRef));
						}

					} else if (entityDictionaryService.isSubClass(itemType, BeCPGModel.TYPE_ENTITY_V2)) {
						if (itemNodeRef != entityNodeRef) {
							data.put(PROP_ENTITY_NODEREF, itemNodeRef);
						}
					} else {
						// Case comment on other nodes under entity
						return null;
					}

					if (!data.has(PROP_TITLE) || (data.get(PROP_TITLE) == null)) {
						data.put(PROP_TITLE, attributeExtractorService.extractPropName(itemType, itemNodeRef));
					}
					data.put(PROP_CLASSNAME, attributeExtractorService.extractMetadata(itemType, itemNodeRef));

					activityListDataItem.setActivityType(ActivityType.Comment);
					activityListDataItem.setActivityData(data.toString());
					activityListDataItem.setParentNodeRef(activityListNodeRef);

					recordAuditActivity(entityNodeRef, activityListDataItem);

					if (notifyObservers) {
						notifyListeners(entityNodeRef, activityListDataItem);
					}

					return activityListDataItem;
				}
			} catch (JSONException e) {
				logger.error(e, e);
			} finally {
				policyBehaviourFilter.enableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
			}
		}

		return null;

	}

	/** {@inheritDoc} */
	@Override
	public boolean postContentActivity(NodeRef entityNodeRef, NodeRef contentNodeRef, ActivityEvent activityEvent) {
		if ((contentNodeRef != null) && !nodeService.hasAspect(contentNodeRef, ContentModel.ASPECT_WORKING_COPY)) {
			try {
				policyBehaviourFilter.disableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
				NodeRef activityListNodeRef = getActivityList(entityNodeRef);

				// No list no activity
				if (activityListNodeRef != null) {

					if (nodeService.hasAspect(activityListNodeRef, ContentModel.ASPECT_PENDING_DELETE)) {
						logger.debug(NO_ACTIVITY_MESSAGE);
						return false;
					}

					// Project activity
					ActivityListDataItem activityListDataItem = new ActivityListDataItem();
					JSONObject data = new JSONObject();
					data.put(PROP_CONTENT_NODEREF, contentNodeRef);
					data.put(PROP_ACTIVITY_EVENT, activityEvent.toString());

					data.put(PROP_TITLE, nodeService.getProperty(contentNodeRef, ContentModel.PROP_NAME));

					activityListDataItem.setActivityType(ActivityType.Content);
					activityListDataItem.setActivityData(data.toString());
					activityListDataItem.setParentNodeRef(activityListNodeRef);

					recordAuditActivity(entityNodeRef, activityListDataItem);

					notifyListeners(entityNodeRef, activityListDataItem);

					return true;
				}
			} catch (JSONException e) {
				logger.error(e, e);
			} finally {
				policyBehaviourFilter.enableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
			}
		}

		return false;

	}

	/** {@inheritDoc} */
	@Override
	public boolean postChangeOrderActivity(NodeRef entityNodeRef, NodeRef changeOrderNodeRef) {
		return postGenericActivity(entityNodeRef, changeOrderNodeRef, ActivityType.ChangeOrder);
	}
	
	/** {@inheritDoc} */
	@Override
	public boolean postComplianceCheckActivity(NodeRef entityNodeRef) {
		return postGenericActivity(entityNodeRef, entityNodeRef, ActivityType.ComplianceCheck);
	}

	/**
	 * <p>postGenericActivity.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param subjectNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param activityType a {@link fr.becpg.repo.activity.data.ActivityType} object
	 * @return a boolean
	 */
	private boolean postGenericActivity(NodeRef entityNodeRef, NodeRef subjectNodeRef, ActivityType activityType) {
		try {
			policyBehaviourFilter.disableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
			NodeRef activityListNodeRef = getActivityList(entityNodeRef);
			if (activityListNodeRef != null) {
				ActivityListDataItem activityListDataItem = new ActivityListDataItem();
				JSONObject data = new JSONObject();
				data.put(PROP_TITLE, nodeService.getProperty(subjectNodeRef, ContentModel.PROP_NAME));
				data.put(PROP_ENTITY_NODEREF, subjectNodeRef);
				activityListDataItem.setActivityType(activityType);
				activityListDataItem.setActivityData(data.toString());
				activityListDataItem.setParentNodeRef(activityListNodeRef);
				recordAuditActivity(entityNodeRef, activityListDataItem);
				notifyListeners(entityNodeRef, activityListDataItem);
				return true;
			}
		} finally {
			policyBehaviourFilter.enableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
		}
		return false;
	}

	/** {@inheritDoc} */
	@Override
	public boolean postMergeBranchActivity(NodeRef branchNodeRef, NodeRef branchToNodeRef, VersionType versionType, String description) {
		if ((branchNodeRef != null) && (branchToNodeRef != null)) {
			try {
				policyBehaviourFilter.disableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
				NodeRef activityListNodeRef = getActivityList(branchToNodeRef);

				// No list no activity
				if (activityListNodeRef != null) {

					if (nodeService.hasAspect(activityListNodeRef, ContentModel.ASPECT_PENDING_DELETE)) {
						logger.debug(NO_ACTIVITY_MESSAGE);
						return false;
					}

					// Project activity
					ActivityListDataItem activityListDataItem = new ActivityListDataItem();
					JSONObject data = new JSONObject();

					data.put(PROP_TITLE, nodeService.getProperty(branchToNodeRef, ContentModel.PROP_NAME));
					data.put(PROP_BRANCH_TITLE, nodeService.getProperty(branchNodeRef, ContentModel.PROP_NAME));

					activityListDataItem.setActivityType(ActivityType.Merge);
					activityListDataItem.setActivityData(data.toString());
					activityListDataItem.setParentNodeRef(activityListNodeRef);

					recordAuditActivity(branchToNodeRef, activityListDataItem);

					notifyListeners(branchToNodeRef, activityListDataItem);
					return true;
				}
			} catch (JSONException e) {
				logger.error(e, e);
			} finally {
				policyBehaviourFilter.enableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
			}
		}

		return false;

	}

	/** {@inheritDoc} */
	@Override
	public boolean postDatalistActivity(NodeRef entityNodeRef, NodeRef datalistNodeRef, ActivityEvent activityEvent,
			Map<QName, Pair<Serializable, Serializable>> updatedProperties) {
		if ((datalistNodeRef != null)) {
			try {
				policyBehaviourFilter.disableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
				NodeRef activityListNodeRef = getActivityList(entityNodeRef);

				// No list no activity
				if (activityListNodeRef != null) {

					if (nodeService.hasAspect(activityListNodeRef, ContentModel.ASPECT_PENDING_DELETE)) {
						logger.debug(NO_ACTIVITY_MESSAGE);
						return false;
					}

					// Project activity
					ActivityListDataItem activityListDataItem = new ActivityListDataItem();
					JSONObject data = new JSONObject();
					data.put(PROP_DATALIST_NODEREF, datalistNodeRef);
					data.put(PROP_ACTIVITY_EVENT, activityEvent.toString());
					data.put(PROP_ENTITY_NODEREF, entityNodeRef);
					data.put(PROP_ENTITY_TYPE, nodeService.getType(entityNodeRef));
					data.put(PROP_PARENT_NAME,
							nodeService.getProperty(nodeService.getPrimaryParent(datalistNodeRef).getParentRef(), ContentModel.PROP_NAME));

					QName type = nodeService.getType(datalistNodeRef);

					data.put(PROP_CLASSNAME, attributeExtractorService.extractMetadataKey(type, datalistNodeRef));
					data.put(PROP_DATALIST_TYPE, entityDictionaryService.toPrefixString(type));

					NodeRef charactNodeRef = getMatchingCharactNodeRef(datalistNodeRef);

					if (charactNodeRef != null) {
						QName charactType = nodeService.getType(charactNodeRef);
						if (charactType != null) {
							data.put(PROP_CHARACT_TYPE, attributeExtractorService.extractMetadata(charactType, charactNodeRef));
						}
						data.put(PROP_CHARACT_NODEREF, charactNodeRef);
						data.put(PROP_TITLE, attributeExtractorService.extractPropName(charactNodeRef));
					} else {
						data.put(PROP_TITLE, attributeExtractorService.extractPropName(datalistNodeRef));
					}
					if (activityEvent.equals(ActivityEvent.Update) && (updatedProperties != null)) {
						List<JSONObject> properties = new ArrayList<>();
						for (Map.Entry<QName, Pair<Serializable, Serializable>> entry : updatedProperties.entrySet()) {
							JSONObject property = new JSONObject();

							processMLTexts(entry);

							property.put(PROP_TITLE, entry.getKey());

							Serializable before = processEntry(entry.getValue().getFirst(), entry.getKey());
							property.put(BEFORE, before);

							if (entry.getKey().equals(ContentModel.PROP_NAME)) {
								property.put(AFTER, data.get(PROP_TITLE));
							} else {
								Serializable after = processEntry(entry.getValue().getSecond(), entry.getKey());
								property.put(AFTER, after);
							}
							properties.add(property);
						}
						data.put(PROP_PROPERTIES, new JSONArray(properties));
					}
					if (!activityEvent.equals(ActivityEvent.Update) || (updatedProperties != null)) {
						activityListDataItem.setActivityType(ActivityType.Datalist);
						activityListDataItem.setActivityData(data.toString());
						activityListDataItem.setParentNodeRef(activityListNodeRef);

						mergeWithLastActivity(activityListDataItem);

						recordAuditActivity(entityNodeRef, activityListDataItem);

						notifyListeners(entityNodeRef, activityListDataItem);
					}

					return true;
				}
			} catch (JSONException e) {
				logger.error(e, e);
			} finally {
				policyBehaviourFilter.enableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
			}
		}
		return false;

	}

	/** {@inheritDoc} */
	@Override
	public void postDataListCopyActivity(NodeRef entityNodeRef, NodeRef sourceEntityNodeRef, NodeRef datalistNodeRef, String action) {
		if ((datalistNodeRef != null)) {
			try {
				policyBehaviourFilter.disableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
				NodeRef activityListNodeRef = getActivityList(entityNodeRef);

				// No list no activity
				if (activityListNodeRef != null) {
					if (nodeService.hasAspect(activityListNodeRef, ContentModel.ASPECT_PENDING_DELETE)) {
						logger.debug(NO_ACTIVITY_MESSAGE);
						return;
					}

					// Project activity
					ActivityListDataItem activityListDataItem = new ActivityListDataItem();
					JSONObject data = new JSONObject();
					data.put(PROP_DATALIST_NODEREF, datalistNodeRef);
					data.put(PROP_ACTIVITY_EVENT, action);
					data.put(PROP_ENTITY_NODEREF, entityNodeRef);
					data.put(PROP_ENTITY_TYPE, nodeService.getType(sourceEntityNodeRef).toPrefixString(namespaceService).split(":")[1]);

					String type = (String) nodeService.getProperty(datalistNodeRef, DataListModel.PROP_DATALIST_ITEM_TYPE);
					data.put(PROP_CLASSNAME, type.split(":")[1]);

					data.put(PROP_TITLE, nodeService.getProperty(sourceEntityNodeRef, BeCPGModel.PROP_CODE) + " - "
							+ attributeExtractorService.extractPropName(sourceEntityNodeRef));
					activityListDataItem.setActivityType(ActivityType.DatalistCopy);
					activityListDataItem.setActivityData(data.toString());
					activityListDataItem.setParentNodeRef(activityListNodeRef);

					mergeWithLastActivity(activityListDataItem);
					recordAuditActivity(entityNodeRef, activityListDataItem);
					notifyListeners(entityNodeRef, activityListDataItem);

				}
			} catch (JSONException e) {
				logger.error(e, e);
			} finally {
				policyBehaviourFilter.enableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
			}
		}

	}

	/** {@inheritDoc} */
	@Override
	public void postDataListStateActivity(NodeRef listNodeRef, DataListStateTransition transition) {
		NodeRef entityNodeRef = entityListDAO.getEntityFromList(listNodeRef);
		NodeRef activityListNodeRef = getActivityList(entityNodeRef);
		if ((activityListNodeRef == null) || nodeService.hasAspect(activityListNodeRef, ContentModel.ASPECT_PENDING_DELETE)) {
			logger.debug(NO_ACTIVITY_MESSAGE);
			return;
		}
		try {
			policyBehaviourFilter.disableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
			ActivityListDataItem activityListDataItem = new ActivityListDataItem();
			activityListDataItem.setActivityType(ActivityType.DatalistState);
			activityListDataItem.setActivityData(buildDataListStateData(listNodeRef, transition).put(PROP_ENTITY_NODEREF, entityNodeRef).toString());
			activityListDataItem.setParentNodeRef(activityListNodeRef);
			recordAuditActivity(entityNodeRef, activityListDataItem);
			notifyListeners(entityNodeRef, activityListDataItem);
		} catch (JSONException e) {
			logger.error("Cannot record the state activity of list " + listNodeRef, e);
		} finally {
			policyBehaviourFilter.enableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
		}
	}

	private JSONObject buildDataListStateData(NodeRef listNodeRef, DataListStateTransition transition) throws JSONException {
		JSONObject data = new JSONObject();
		data.put(PROP_DATALIST_NODEREF, listNodeRef);
		data.put(PROP_CLASSNAME, getDataListClassName(listNodeRef));
		data.put(PROP_TITLE, getDataListTitle(listNodeRef));
		data.put(PROP_BEFORE_STATE, transition.beforeState());
		data.put(PROP_AFTER_STATE, transition.afterState());
		return data;
	}

	/**
	 * Returns the title shown in the data lists menu: the list title, or its name when it has none.
	 */
	private Serializable getDataListTitle(NodeRef listNodeRef) {
		Serializable title = nodeService.getProperty(listNodeRef, ContentModel.PROP_TITLE);
		if ((title == null) || title.toString().isBlank()) {
			return nodeService.getProperty(listNodeRef, ContentModel.PROP_NAME);
		}
		return title;
	}

	private String getDataListClassName(NodeRef listNodeRef) {
		String itemType = (String) nodeService.getProperty(listNodeRef, DataListModel.PROP_DATALIST_ITEM_TYPE);
		if (itemType == null) {
			return nodeService.getType(listNodeRef).getLocalName();
		}
		return QName.createQName(itemType, namespaceService).getLocalName();
	}

	/** {@inheritDoc} */
	@Override
	public boolean postDataListDeleteFromTemplateActivity(NodeRef entityNodeRef, NodeRef templateNodeRef, String listType) {
		try {
			policyBehaviourFilter.disableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
			NodeRef activityListNodeRef = getActivityList(entityNodeRef);
			// No list no activity
			if (activityListNodeRef != null) {
				if (nodeService.hasAspect(activityListNodeRef, ContentModel.ASPECT_PENDING_DELETE)) {
					logger.debug(NO_ACTIVITY_MESSAGE);
					return false;
				}

				ActivityListDataItem activityListDataItem = new ActivityListDataItem();
				JSONObject data = new JSONObject();
				data.put(PROP_ENTITY_NODEREF, templateNodeRef);
				data.put(PROP_CLASSNAME, listType.split(":")[1]);
				data.put(PROP_TITLE, attributeExtractorService.extractPropName(templateNodeRef));
				data.put(PROP_ENTITY_TYPE, nodeService.getType(templateNodeRef).toPrefixString(namespaceService).split(":")[1]);
				activityListDataItem.setActivityType(ActivityType.DatalistDeleteFromTemplate);
				activityListDataItem.setActivityData(data.toString());
				activityListDataItem.setParentNodeRef(activityListNodeRef);

				mergeWithLastActivity(activityListDataItem);
				recordAuditActivity(entityNodeRef, activityListDataItem);
				notifyListeners(entityNodeRef, activityListDataItem);
				return true;
			}
		} catch (JSONException e) {
			logger.error(e, e);
		} finally {
			policyBehaviourFilter.enableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
		}
		return false;
	}

	/**
	 * <p>processMLTexts.</p>
	 *
	 * @param entry a {@link java.util.Map.Entry} object
	 */
	private void processMLTexts(Map.Entry<QName, Pair<Serializable, Serializable>> entry) {
		MLText mlTextBefore = null;
		MLText mlTextAfter = null;
		MLText newMlTextBefore = null;
		MLText newMlTextAfter = null;
		if (entry.getValue().getFirst() instanceof MLText mlText) {
			mlTextBefore = mlText;
		}
		if (entry.getValue().getSecond() instanceof MLText mlText) {
			mlTextAfter = mlText;
		}
		if (mlTextBefore != null) {
			newMlTextBefore = compareMLTexts(mlTextBefore, mlTextAfter);
		}
		if (mlTextAfter != null) {
			newMlTextAfter = compareMLTexts(mlTextAfter, mlTextBefore);
		}
		// Replace the activity entry with shortened copies without mutating the live property values
		if ((newMlTextBefore != null) || (newMlTextAfter != null)) {
			Serializable before = newMlTextBefore != null ? newMlTextBefore : entry.getValue().getFirst();
			Serializable after = newMlTextAfter != null ? newMlTextAfter : entry.getValue().getSecond();
			entry.setValue(new Pair<>(before, after));
		}
	}

	/**
	 * <p>processEntry.</p>
	 *
	 * @param ent a {@link java.io.Serializable} object
	 * @param key a {@link org.alfresco.service.namespace.QName} object
	 * @return a {@link java.io.Serializable} object
	 */
	private Serializable processEntry(Serializable ent, QName key) {
		PropertyDefinition propDef = entityDictionaryService.getProperty(key);

		if (ent instanceof Date date) {
			ent = ISO8601DateFormat.format(date);
		} else if ((ent instanceof Pair) || (ent instanceof NodeRef)) {
			ent = ent.toString();
		} else if (ent instanceof List) {
			ent = new ArrayList<>(((List<?>) ent).stream().map(Object::toString).toList());
		}
		return processWithConstraints(ent, propDef);

	}

	/**
	 * <p>processWithConstraints.</p>
	 *
	 * @param ent a {@link java.io.Serializable} object
	 * @param propDef a {@link org.alfresco.service.cmr.dictionary.PropertyDefinition} object
	 * @return a {@link java.io.Serializable} object
	 */
	private Serializable processWithConstraints(Serializable ent, PropertyDefinition propDef) {
		if ((propDef != null) && (propDef.getConstraints() != null)) {
			for (ConstraintDefinition constraint : propDef.getConstraints()) {
				if (constraint.getConstraint() instanceof ListOfValuesConstraint lvc) {
					if (ent instanceof List<?> list) {
						return new ArrayList<>(list.stream().map(o -> lvc.getDisplayLabel(o.toString(), dictionaryService)).toList());
					} else if (ent != null) {
						return lvc.getDisplayLabel(ent.toString(), dictionaryService);
					}
				}
			}
		}
		
		if (ent instanceof String text) {
			return LargeTextHelper.elipse(text, ML_TEXT_SIZE_LIMIT);
		}
		if (ent instanceof List<?> list) {
			return new ArrayList<>(list.stream().map(value -> LargeTextHelper.elipse(value.toString(), ML_TEXT_SIZE_LIMIT)).toList());
		}
		return ent;
	}

	/**
	 * <p>compareMLTexts.</p>
	 *
	 * @param mlText a {@link org.alfresco.service.cmr.repository.MLText} object
	 * @param otherMlText a {@link org.alfresco.service.cmr.repository.MLText} object
	 * @return a {@link org.alfresco.service.cmr.repository.MLText} object
	 */
	private MLText compareMLTexts(MLText mlText, MLText otherMlText) {
		MLText elipsedMlText = LargeTextHelper.elipse(mlText);
		MLText newMlText = new MLText();

		for (Entry<Locale, String> entry : elipsedMlText.entrySet()) {
			Locale locale = entry.getKey();
			String text = entry.getValue();
			newMlText.put(locale, text);
			if ((text != null) && (text.length() > ML_TEXT_SIZE_LIMIT)) {
				String otherText = otherMlText != null ? otherMlText.get(locale) : null;
				if ((otherText == null) || (otherText.length() <= ML_TEXT_SIZE_LIMIT)) {
					text = LargeTextHelper.elipse(text, ML_TEXT_SIZE_LIMIT);
				} else {
					Pair<String, String> diffs = LargeTextHelper.createTextDiffs(text, otherText);
					text = diffs.getFirst().replace(" ", "").isEmpty() ? text : diffs.getFirst();
					text = LargeTextHelper.elipse(text, ML_TEXT_SIZE_LIMIT);
				}
				newMlText.put(locale, text);
			}
		}
		return newMlText;
	}

	/**
	 * <p>recordAuditActivity.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param activityListDataItem a {@link fr.becpg.repo.activity.data.ActivityListDataItem} object
	 */
	private void recordAuditActivity(NodeRef entityNodeRef, ActivityListDataItem activityListDataItem) {

		Date createdDate = activityListDataItem.getCreatedDate() != null ? activityListDataItem.getCreatedDate() : new Date();
		String activityData = fitToAuditColumn(activityListDataItem.getActivityData());

		try (AuditScope auditScope = beCPGAuditService.startAudit(AuditType.ACTIVITY)) {
			auditScope.putAttribute(ActivityAuditPlugin.ENTITY_NODEREF, entityNodeRef.toString());
			auditScope.putAttribute(ActivityAuditPlugin.PROP_BCPG_AL_USER_ID, activityListDataItem.getUserId());
			auditScope.putAttribute(ActivityAuditPlugin.PROP_BCPG_AL_TYPE, activityListDataItem.getActivityType().toString());
			auditScope.putAttribute(ActivityAuditPlugin.PROP_BCPG_AL_DATA, activityData);
			auditScope.putAttribute(ActivityAuditPlugin.PROP_CM_CREATED, ISO8601DateFormat.format(createdDate));
		}

		recentActivities().recorded(entityNodeRef, recordedActivity(activityListDataItem, activityData, createdDate));
	}

	/**
	 * Describes an activity as the audit would return it, before the audit has given it an identifier.
	 *
	 * @param activityListDataItem the activity being recorded
	 * @param activityData the data actually stored
	 * @param createdDate the creation date actually stored
	 * @return a copy of the activity, without identifier
	 */
	private ActivityListDataItem recordedActivity(ActivityListDataItem activityListDataItem, String activityData, Date createdDate) {
		ActivityListDataItem recorded = new ActivityListDataItem();
		recorded.setUserId(activityListDataItem.getUserId());
		recorded.setActivityType(activityListDataItem.getActivityType());
		recorded.setActivityData(activityData);
		recorded.setCreated(createdDate);
		return recorded;
	}

	/**
	 * Returns the activities kept for the current transaction, or an empty cache outside of one.
	 *
	 * @return the cache of the recent activities
	 */
	private RecentActivityCache recentActivities() {
		if (!TransactionSupportUtil.isActualTransactionActive()) {
			return new RecentActivityCache();
		}
		RecentActivityCache cache = TransactionSupportUtil.getResource(KEY_RECENT_ACTIVITIES);
		if (cache == null) {
			cache = new RecentActivityCache();
			TransactionSupportUtil.bindResource(KEY_RECENT_ACTIVITIES, cache);
		}
		return cache;
	}

	/**
	 * <p>Shortens an activity payload that would not fit the audit column. The audit stores every
	 * attribute in <code>alf_prop_string_value</code>, capped in bytes, and an oversized value makes
	 * the whole transaction fail instead of only losing the activity.</p>
	 *
	 * <p>Only the <code>properties</code> array grows without bound: {@link #mergeWithLastActivity}
	 * carries the properties of the previous activity over to the new one, so a long editing session
	 * on the same entity keeps piling them up. It is therefore the array that is pruned, oldest
	 * entries first, rather than the string being cut: a cut payload is no longer parseable JSON and
	 * would break every reader.</p>
	 *
	 * @param activityData a {@link java.lang.String} object
	 * @return an activity payload that fits the audit column
	 */
	private String fitToAuditColumn(String activityData) {
		if (LargeTextHelper.fitsInProperty(activityData)) {
			return activityData;
		}

		try {
			JSONObject data = new JSONObject(activityData);
			JSONArray properties = data.optJSONArray(PROP_PROPERTIES);
			data.remove(PROP_PROPERTIES);

			if (properties != null) {
				data.put(PROP_PROPERTIES, keepFittingProperties(properties, data.toString().length()));
			}

			String prunedData = data.toString();

			if (LargeTextHelper.fitsInProperty(prunedData)) {
				logger.warn("Activity data too large for the audit column, properties were pruned: " + data.optString(PROP_TITLE));
				return prunedData;
			}
		} catch (JSONException e) {
			logger.error("Cannot prune an oversized activity data", e);
		}

		logger.error("Activity data still too large for the audit column once pruned, it had to be cut");

		return LargeTextHelper.elipse(activityData, MAX_ACTIVITY_DATA_LENGTH);
	}

	/**
	 * <p>keepFittingProperties.</p>
	 *
	 * @param properties a {@link org.json.JSONArray} object
	 * @param usedLength the length already taken by the rest of the payload
	 * @return the most recent properties that still fit the audit column
	 */
	private JSONArray keepFittingProperties(JSONArray properties, int usedLength) {
		JSONArray kept = new JSONArray();
		int remainingLength = MAX_ACTIVITY_DATA_LENGTH - usedLength;

		for (int i = 0; i < properties.length(); i++) {
			Object property = properties.get(i);
			remainingLength -= property.toString().length();
			if (remainingLength < 0) {
				break;
			}
			kept.put(property);
		}
		return kept;
	}

	/**
	 * <p>deleteAuditActivity.</p>
	 *
	 * @param lastActivity a {@link fr.becpg.repo.activity.data.ActivityListDataItem} object
	 */
	private void deleteAuditActivity(ActivityListDataItem lastActivity) {
		if (lastActivity.getId() == null) {
			logger.warn("Cannot delete an activity recorded in the current transaction, its audit identifier is unknown");
			return;
		}
		beCPGAuditService.deleteAuditEntries(AuditType.ACTIVITY, lastActivity.getId(), lastActivity.getId() + 1);
		recentActivities().deleted(lastActivity.getId());
	}

	// TODO Slow better to have it async
	/**
	 * <p>mergeWithLastActivity.</p>
	 *
	 * @param newActivity a {@link fr.becpg.repo.activity.data.ActivityListDataItem} object
	 */
	private void mergeWithLastActivity(ActivityListDataItem newActivity) {
		Calendar cal = Calendar.getInstance();
		cal.add(Calendar.HOUR, -1);

		NodeRef activityListNodeRef = newActivity.getParentNodeRef();

		NodeRef entityNodeRef = nodeService.getPrimaryParent(nodeService.getPrimaryParent(activityListNodeRef).getParentRef()).getParentRef();

		List<ActivityListDataItem> sortedActivityList = findMergeCandidates(entityNodeRef);

		if (mergesWithUnsavedActivity(sortedActivityList, newActivity)) {
			recentActivities().evict(entityNodeRef);
			sortedActivityList = findMergeCandidates(entityNodeRef);
		}

		for (ActivityListDataItem lastActivity : sortedActivityList) {

			JsonData lastActivityData = null;

			JsonData newActivityData = null;
			try {
				lastActivityData = JsonHelper.read(lastActivity.getActivityData());
				newActivityData = JsonHelper.read(newActivity.getActivityData());
				if (isSameActivity(new ActivityPair(lastActivity, lastActivityData, newActivity, newActivityData))) {

					deleteAuditActivity(lastActivity);

					if (logger.isDebugEnabled()) {
						logger.debug("Merge with the last activity " + lastActivity.getActivityType());
					}

					return;
					// Add previous updated properties in the data of the last activity
				} else if (isPropertyUpdateOfSameItem(new ActivityPair(lastActivity, lastActivityData, newActivity, newActivityData))) {

					// Check if the last activity is less than 4 hours old, otherwise do not merge it
					if (sortedActivityList.size() == 1) {
						cal.add(Calendar.HOUR, -3);
						Date createdDate = lastActivity.getCreatedDate();

						if ((createdDate != null) && (createdDate.compareTo(cal.getTime()) < 0)) {
							continue;
						}
					}

					JsonData lastActivityProperties = lastActivityData.get(PROP_PROPERTIES);
					JsonData newActivityProperties = newActivityData.get(PROP_PROPERTIES);
					for (JsonData lastProperty : lastActivityProperties) {
						boolean isSameProperty = false;
						for (JsonData newProperty : newActivityProperties) {
							if (newProperty.get(PROP_TITLE).equals(lastProperty.get(PROP_TITLE))) {
								isSameProperty = true;
								PropertyDefinition property = dictionaryService.getProperty(QName.createQName(lastProperty.get(PROP_TITLE).getString()));

								if ((property == null) || (property.getDataType() == null)
										|| (!DataTypeDefinition.TEXT.equals(property.getDataType().getName()))) {
									if (lastProperty.has(BEFORE)) {
										newProperty.put(BEFORE, lastProperty.get(BEFORE));
									} else {
										newProperty.put(BEFORE, "");
									}
								}

							}
						}
						if (!isSameProperty) {
							newActivityProperties.put(lastProperty);
						}
					}
					newActivityData.put(PROP_PROPERTIES, newActivityProperties);
					newActivity.setActivityData(newActivityData.toString());

					deleteAuditActivity(lastActivity);

				}

			} catch (JSONException e) {
				logger.error("parse json", e);
			}

		}
	}

	/**
	 * Returns the activities a new activity of the entity may be merged with: those recorded during
	 * the last hour, or the last one when none was recorded that recently. They are read from the
	 * audit once per entity and transaction.
	 *
	 * @param entityNodeRef the entity
	 * @return the merge candidates, newest first
	 */
	private List<ActivityListDataItem> findMergeCandidates(NodeRef entityNodeRef) {
		RecentActivityCache cache = recentActivities();
		Optional<List<ActivityListDataItem>> cached = cache.findMergeCandidates(entityNodeRef);
		if (cached.isPresent()) {
			return cached.get();
		}
		loadMergeCandidates(cache, entityNodeRef);
		return cache.findMergeCandidates(entityNodeRef).orElseThrow();
	}

	/**
	 * Reads from the audit the activities of the entity recorded during the last hour, or its last
	 * activity when none was recorded that recently, and hands them to the cache.
	 *
	 * @param cache the cache to load
	 * @param entityNodeRef the entity
	 */
	private void loadMergeCandidates(RecentActivityCache cache, NodeRef entityNodeRef) {
		Date now = new Date();
		AuditQuery auditQuery = AuditQuery.createQuery().asc(false).dbAsc(false).sortBy(ActivityAuditPlugin.PROP_CM_CREATED)
				.timeRange(new Date(now.getTime() - MERGE_WINDOW_MS), now).filter(ActivityAuditPlugin.ENTITY_NODEREF, entityNodeRef.toString());

		List<ActivityListDataItem> recentActivities = parseActivities(beCPGAuditService.listAuditEntries(AuditType.ACTIVITY, auditQuery));

		if (!recentActivities.isEmpty()) {
			cache.loadRecent(entityNodeRef, recentActivities);
			return;
		}

		auditQuery.timeRange(null, null).maxResults(1);
		cache.loadLast(entityNodeRef, parseActivities(beCPGAuditService.listAuditEntries(AuditType.ACTIVITY, auditQuery)));
	}

	/**
	 * Turns audit entries into activities.
	 *
	 * @param results the audit entries
	 * @return the activities, in the same order
	 */
	private List<ActivityListDataItem> parseActivities(List<JSONObject> results) {
		List<ActivityListDataItem> activities = new ArrayList<>(results.size());
		for (JSONObject result : results) {
			activities.add(AuditActivityHelper.parseActivity(result));
		}
		return activities;
	}

	/**
	 * Tells whether the new activity would replace an activity recorded in this transaction, whose
	 * audit identifier is not known yet: the candidates must then be read from the audit again.
	 *
	 * @param candidates the merge candidates
	 * @param newActivity the activity being posted
	 * @return true when a candidate to delete has no identifier
	 */
	private boolean mergesWithUnsavedActivity(List<ActivityListDataItem> candidates, ActivityListDataItem newActivity) {
		for (ActivityListDataItem candidate : candidates) {
			if ((candidate.getId() == null) && isMergeable(candidate, newActivity)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Tells whether the new activity would replace or take over the last one.
	 *
	 * @param lastActivity a merge candidate
	 * @param newActivity the activity being posted
	 * @return true when the last activity would be deleted
	 */
	private boolean isMergeable(ActivityListDataItem lastActivity, ActivityListDataItem newActivity) {
		try {
			ActivityPair pair = new ActivityPair(lastActivity, JsonHelper.read(lastActivity.getActivityData()), newActivity,
					JsonHelper.read(newActivity.getActivityData()));
			return isSameActivity(pair) || isPropertyUpdateOfSameItem(pair);
		} catch (JSONException e) {
			logger.error("parse json", e);
			return false;
		}
	}

	/**
	 * Tells whether the new activity repeats the last one, which it then replaces.
	 *
	 * @param pair the last and the new activity
	 * @return true when both describe the same action
	 */
	private boolean isSameActivity(ActivityPair pair) {
		return (pair.last().getActivityData().equals(pair.next().getActivityData()) || (!pair.nextData().has(PROP_TITLE)
				&& !pair.lastData().has(PROP_TITLE) && pair.next().getActivityType().equals(ActivityType.Datalist)
				&& pair.lastData().get(PROP_CLASSNAME).equals(pair.nextData().get(PROP_CLASSNAME))
				&& pair.lastData().get(PROP_ACTIVITY_EVENT).equals(pair.nextData().get(PROP_ACTIVITY_EVENT))))
				&& pair.last().getUserId().equals(pair.next().getUserId())
				&& pair.last().getActivityType().equals(pair.next().getActivityType());
	}

	/**
	 * Tells whether the new activity updates the properties of the same item as the last one, whose
	 * changes it then takes over.
	 *
	 * @param pair the last and the new activity
	 * @return true when both update the same item
	 */
	private boolean isPropertyUpdateOfSameItem(ActivityPair pair) {
		JsonData lastData = pair.lastData();
		JsonData nextData = pair.nextData();
		return nextData.has(PROP_PROPERTIES) && lastData.has(PROP_PROPERTIES)
				&& nextData.get(PROP_ACTIVITY_EVENT).equals(lastData.get(PROP_ACTIVITY_EVENT))
				&& pair.next().getUserId().equals(pair.last().getUserId())
				&& pair.next().getActivityType().equals(pair.last().getActivityType()) && nextData.has(PROP_TITLE)
				&& lastData.has(PROP_TITLE) && nextData.get(PROP_TITLE).equals(lastData.get(PROP_TITLE))
				&& ((!nextData.has(PROP_CLASSNAME) && !lastData.has(PROP_CLASSNAME)) || (nextData.has(PROP_CLASSNAME)
						&& lastData.has(PROP_CLASSNAME) && nextData.get(PROP_CLASSNAME).equals(lastData.get(PROP_CLASSNAME))));
	}

	/**
	 * The last activity of an entity and the new one, with their parsed data.
	 *
	 * @param last the last activity
	 * @param lastData the parsed data of the last activity
	 * @param next the new activity
	 * @param nextData the parsed data of the new activity
	 */
	private record ActivityPair(ActivityListDataItem last, JsonData lastData, ActivityListDataItem next, JsonData nextData) {
	}

	/** {@inheritDoc} */
	@Override
	public boolean postStateChangeActivity(NodeRef entityNodeRef, NodeRef datalistNodeRef, String beforeState, String afterState) {
		if ((entityNodeRef != null) && (beforeState != null) && (afterState != null)) {
			try {
				policyBehaviourFilter.disableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
				NodeRef activityListNodeRef = getActivityList(entityNodeRef);

				// No list no activity
				if (activityListNodeRef != null) {

					if (nodeService.hasAspect(activityListNodeRef, ContentModel.ASPECT_PENDING_DELETE)) {
						logger.debug(NO_ACTIVITY_MESSAGE);
						return false;
					}

					ActivityListDataItem activityListDataItem = new ActivityListDataItem();
					JSONObject data = new JSONObject();

					data.put(PROP_ENTITY_NODEREF, entityNodeRef);

					if (datalistNodeRef != null) {

						data.put(PROP_DATALIST_NODEREF, datalistNodeRef);

						QName type = nodeService.getType(datalistNodeRef);

						data.put(PROP_CLASSNAME, attributeExtractorService.extractMetadata(type, datalistNodeRef));

						NodeRef charactNodeRef = getMatchingCharactNodeRef(datalistNodeRef);

						if (charactNodeRef != null) {
							data.put(PROP_TITLE, attributeExtractorService.extractPropName(charactNodeRef));
						} else {
							data.put(PROP_TITLE, attributeExtractorService.extractPropName(datalistNodeRef));
						}

					} else {
						data.put(PROP_TITLE, attributeExtractorService.extractPropName(entityNodeRef));
					}

					data.put(PROP_BEFORE_STATE, beforeState);
					data.put(PROP_AFTER_STATE, afterState);
					activityListDataItem.setActivityType(ActivityType.State);
					activityListDataItem.setActivityData(data.toString());
					activityListDataItem.setParentNodeRef(activityListNodeRef);

					recordAuditActivity(entityNodeRef, activityListDataItem);

					notifyListeners(entityNodeRef, activityListDataItem);

					return true;

				}

			} catch (JSONException e) {
				logger.error(e, e);
			} finally {
				policyBehaviourFilter.enableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
			}
		}

		return false;

	}

	/** {@inheritDoc} */
	@Override
	public boolean postMoveActivity(NodeRef entityNodeRef, NodeRef oldParentNodeRef, NodeRef newParentNodeRef) {
		if ((entityNodeRef != null) && (oldParentNodeRef != null) && (newParentNodeRef != null)) {
			try {
				policyBehaviourFilter.disableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
				NodeRef activityListNodeRef = getActivityList(entityNodeRef);

				// No list no activity
				if (activityListNodeRef != null) {

					if (nodeService.hasAspect(activityListNodeRef, ContentModel.ASPECT_PENDING_DELETE)) {
						logger.debug(NO_ACTIVITY_MESSAGE);
						return false;
					}

					ActivityListDataItem activityListDataItem = new ActivityListDataItem();
					JSONObject data = new JSONObject();

					data.put(PROP_ENTITY_NODEREF, entityNodeRef);
					data.put(PROP_TITLE, nodeService.exists(entityNodeRef) ? (String) nodeService.getProperty(entityNodeRef, ContentModel.PROP_NAME) : entityNodeRef.toString());

					String oldParentName = nodeService.exists(oldParentNodeRef) ? (String) nodeService.getProperty(oldParentNodeRef, ContentModel.PROP_NAME) : oldParentNodeRef.toString();
					String newParentName = nodeService.exists(newParentNodeRef) ? (String) nodeService.getProperty(newParentNodeRef, ContentModel.PROP_NAME) : newParentNodeRef.toString();

					data.put(PROP_BEFORE_STATE, oldParentName);
					data.put(PROP_AFTER_STATE, newParentName);
					data.put("beforeStateNodeRef", oldParentNodeRef.toString());
					data.put("afterStateNodeRef", newParentNodeRef.toString());
					activityListDataItem.setActivityType(ActivityType.Move);
					activityListDataItem.setActivityData(data.toString());
					activityListDataItem.setParentNodeRef(activityListNodeRef);

					recordAuditActivity(entityNodeRef, activityListDataItem);

					notifyListeners(entityNodeRef, activityListDataItem);

					return true;

				}

			} catch (JSONException e) {
				logger.error(e, e);
			} finally {
				policyBehaviourFilter.enableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
			}
		}

		return false;

	}

	/** {@inheritDoc} */
	@Override
	public boolean postVersionActivity(NodeRef entityNodeRef, NodeRef versionNodeRef, String versionLabel) {
		if ((entityNodeRef != null) && (versionNodeRef != null)) {
			try {
				policyBehaviourFilter.disableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
				NodeRef activityListNodeRef = getActivityList(entityNodeRef);

				// No list no activity
				if (activityListNodeRef != null) {

					if (nodeService.hasAspect(activityListNodeRef, ContentModel.ASPECT_PENDING_DELETE)) {
						logger.debug(NO_ACTIVITY_MESSAGE);
						return false;
					}

					// Project activity
					ActivityListDataItem activityListDataItem = new ActivityListDataItem();
					JSONObject data = new JSONObject();

					data.put(PROP_TITLE, nodeService.getProperty(entityNodeRef, ContentModel.PROP_NAME));
					data.put(PROP_VERSION_NODEREF, versionNodeRef);
					data.put(PROP_VERSION_LABEL, versionLabel);

					activityListDataItem.setActivityType(ActivityType.Version);
					activityListDataItem.setActivityData(data.toString());
					activityListDataItem.setParentNodeRef(activityListNodeRef);

					recordAuditActivity(entityNodeRef, activityListDataItem);

					notifyListeners(entityNodeRef, activityListDataItem);
					return true;
				}
			} catch (JSONException e) {
				logger.error(e, e);
			} finally {
				policyBehaviourFilter.enableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
			}
		}

		return false;
	}

	/** {@inheritDoc} */
	@Override
	public void mergeActivities(NodeRef fromNodeRef, NodeRef toNodeRef) {

		AuditQuery auditQuery = AuditQuery.createQuery().filter(ActivityAuditPlugin.ENTITY_NODEREF, toNodeRef.toString())
				.maxResults(RepoConsts.MAX_RESULTS_1000000);

		List<JSONObject> fromActivities = beCPGAuditService.listAuditEntries(AuditType.ACTIVITY, auditQuery);

		for (JSONObject fromActivity : fromActivities) {
			ActivityListDataItem activityItem = AuditActivityHelper.parseActivity(fromActivity);
			recordAuditActivity(fromNodeRef, activityItem);
		}

	}

	/** {@inheritDoc} */
	@Override
	public boolean postEntityActivity(NodeRef entityNodeRef, ActivityType activityType, ActivityEvent activityEvent,
			Map<QName, Pair<Serializable, Serializable>> updatedProperties) {
		try {
			policyBehaviourFilter.disableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);

			NodeRef activityListNodeRef = getActivityList(entityNodeRef);

			// No list no activity
			if (activityListNodeRef != null) {

				if (nodeService.hasAspect(activityListNodeRef, ContentModel.ASPECT_PENDING_DELETE)) {
					logger.debug(NO_ACTIVITY_MESSAGE);
					return false;
				}

				ActivityListDataItem activityListDataItem = new ActivityListDataItem();
				// Don't save System activities
				if (!AuthenticationUtil.getSystemUserName().equals(activityListDataItem.getUserId())) {

					JSONObject data = new JSONObject();
					if (activityEvent != null) {
						data.put(PROP_ACTIVITY_EVENT, activityEvent.toString());
					}

					data.put(PROP_ENTITY_NODEREF, entityNodeRef);
					data.put(PROP_ENTITY_TYPE, nodeService.getType(entityNodeRef));
					data.put(PROP_TITLE, nodeService.getProperty(entityNodeRef, ContentModel.PROP_NAME));
					if ((activityEvent != null) && activityEvent.equals(ActivityEvent.Update)) {
						if (activityType.equals(ActivityType.AspectsAddition)) {
							data.put(ADDED_ASPECTS, extractAspectNames(updatedProperties.keySet()));
						} else if (activityType.equals(ActivityType.AspectsRemoval)) {
							data.put(REMOVED_ASPECTS, extractAspectNames(updatedProperties.keySet()));
						} else if (updatedProperties != null) {
							List<JSONObject> properties = new ArrayList<>();
							for (Map.Entry<QName, Pair<Serializable, Serializable>> entry : updatedProperties.entrySet()) {
								JSONObject property = new JSONObject();

								property.put(PROP_TITLE, entry.getKey());

								processMLTexts(entry);

								Serializable before = processEntry(entry.getValue().getFirst(), entry.getKey());
								property.put(BEFORE, before);

								if (data.has(PROP_TITLE) && (data.get(PROP_TITLE) != null) && entry.getKey().equals(ContentModel.PROP_NAME)) {
									property.put(AFTER, data.get(PROP_TITLE));
								} else {
									Serializable after = processEntry(entry.getValue().getSecond(), entry.getKey());
									property.put(AFTER, after);
								}
								properties.add(property);
							}
							data.put(PROP_PROPERTIES, new JSONArray(properties));
						}
					}

					if (!ActivityType.Entity.equals(activityType) || (activityEvent == null) || !ActivityEvent.Update.equals(activityEvent)
							|| (updatedProperties != null)) {
						activityListDataItem.setActivityType(activityType);
						activityListDataItem.setActivityData(data.toString());
						activityListDataItem.setParentNodeRef(activityListNodeRef);

						mergeWithLastActivity(activityListDataItem);
						recordAuditActivity(entityNodeRef, activityListDataItem);
						notifyListeners(entityNodeRef, activityListDataItem);
					}

					return true;
				}
			}
		} catch (JSONException e) {
			logger.error(e, e);
		} finally {
			policyBehaviourFilter.enableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
		}
		return false;
	}

	/**
	 * <p>extractAspectNames.</p>
	 *
	 * @param aspectQNames a {@link java.util.Set} object
	 * @return a {@link java.lang.String} object
	 */
	private String extractAspectNames(Set<QName> aspectQNames) {
		return aspectQNames.stream()
				.map(q -> entityDictionaryService.getAspect(q).getTitle(entityDictionaryService) != null
						? entityDictionaryService.getAspect(q).getTitle(entityDictionaryService)
						: q.toPrefixString(namespaceService))
				.collect(Collectors.joining(", "));
	}

	/**
	 * <p>notifyListeners.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param activityListDataItem a {@link fr.becpg.repo.activity.data.ActivityListDataItem} object
	 */
	private void notifyListeners(NodeRef entityNodeRef, ActivityListDataItem activityListDataItem) {

		for (EntityActivityListener entityActivityListener : entityActivityListeners) {

			entityActivityListener.notify(entityNodeRef, activityListDataItem);
		}

	}

	/**
	 * <p>getMatchingCharactNodeRef.</p>
	 *
	 * @param listItemNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	private NodeRef getMatchingCharactNodeRef(NodeRef listItemNodeRef) {
		try {
			QName pivotAssoc = entityDictionaryService.getDefaultPivotAssoc(nodeService.getType(listItemNodeRef));
			if (pivotAssoc != null) {
				NodeRef part = associationService.getTargetAssoc(listItemNodeRef, pivotAssoc);
				if ((part != null)) {
					return part;
				}
			}
		} catch (IllegalArgumentException e) {
			if (logger.isDebugEnabled()) {
				logger.debug(e, e);
			}
		}

		return null;
	}

	/**
	 * <p>getActivityList.</p>
	 *
	 * @param projectNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	private NodeRef getActivityList(NodeRef projectNodeRef) {
		NodeRef listNodeRef = null;
		NodeRef listContainerNodeRef = entityListDAO.getListContainer(projectNodeRef);
		if (listContainerNodeRef != null) {
			listNodeRef = entityListDAO.getList(listContainerNodeRef, BeCPGModel.TYPE_ACTIVITY_LIST);
		}
		return listNodeRef;

	}

	/** {@inheritDoc} */
	@Override
	public JSONObject postActivityLookUp(ActivityType activityType, String value) {

		if (value != null) {
			try {
				JSONTokener tokener = new JSONTokener(value);
				JSONObject jsonObject = new JSONObject(tokener);
				if (activityType.equals(ActivityType.Comment)) {
					NodeRef commentNodeRef = new NodeRef((String) jsonObject.get(PROP_COMMENT_NODEREF));
					ActivityEvent activityEvent = ActivityEvent.valueOf((String) jsonObject.get(PROP_ACTIVITY_EVENT));
					if (nodeService.exists(commentNodeRef)) {
						ContentReader reader = contentService.getReader(commentNodeRef, ContentModel.PROP_CONTENT);
						if (reader != null) {
							String content = reader.getContentString();
							jsonObject.put("content", content);
						}
					} else if (!ActivityEvent.Delete.equals(activityEvent)) {

						jsonObject.put("content", I18NUtil.getMessage("entity.activity.comment.deleted"));
					}

				}

				return jsonObject;
			} catch (Exception e) {
				logger.warn("Cannot parse " + value, e);
			}
		}

		return null;
	}

	/** {@inheritDoc} */
	@Override
	public void clearAllActivities(NodeRef entityTplNodeRef) {
		try {
			policyBehaviourFilter.disableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
			NodeRef activityListNodeRef = getActivityList(entityTplNodeRef);
			if (activityListNodeRef != null) {
				AuditQuery auditQuery = AuditQuery.createQuery().asc(false).dbAsc(false).sortBy(ActivityAuditPlugin.PROP_CM_CREATED)
						.filter(ActivityAuditPlugin.ENTITY_NODEREF, entityTplNodeRef.toString()).maxResults(RepoConsts.MAX_RESULTS_1000000);

				List<ActivityListDataItem> sortedActivityList = new ArrayList<>();

				List<JSONObject> results = beCPGAuditService.listAuditEntries(AuditType.ACTIVITY, auditQuery);

				for (JSONObject result : results) {
					sortedActivityList.add(AuditActivityHelper.parseActivity(result));
				}

				for (ActivityListDataItem activity : sortedActivityList) {
					deleteAuditActivity(activity);
				}

			}
		} finally {
			policyBehaviourFilter.enableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
		}

	}

	/** {@inheritDoc} */
	@Override
	public NodeRef getEntityNodeRefForActivity(NodeRef nodeRef, QName itemType) {
		if (nodeService.exists(nodeRef) && !nodeService.hasAspect(nodeRef, ContentModel.ASPECT_WORKING_COPY)
				&& !nodeService.hasAspect(nodeRef, BeCPGModel.ASPECT_COMPOSITE_VERSION)) {
			return entityService.getEntityNodeRef(nodeRef, itemType);
		}
		return null;
	}

	/** {@inheritDoc} */
	@Override
	public void postExportActivity(NodeRef entityNodeRef, QName dataType, String fileName) {

		if (entityNodeRef != null) {
			logger.info("Exporting:" + fileName + " " + dataType + " " + entityNodeRef + " " + AuthenticationUtil.getFullyAuthenticatedUser());
			postEntityExportActivity(entityNodeRef, dataType, fileName);
		} else {
			logger.info("Exporting:" + fileName + " " + dataType + " " + AuthenticationUtil.getFullyAuthenticatedUser());
			postAlfrescoExportActivity(fileName);
		}
	}

	/**
	 * <p>postAlfrescoExportActivity.</p>
	 *
	 * @param fileName a {@link java.lang.String} object
	 */
	private void postAlfrescoExportActivity(String fileName) {
		JSONObject data = new JSONObject();

		try {
			data.put("title", fileName);
		} catch (JSONException e) {
			logger.error(e.getMessage(), e);
		}

		activityService.postActivity(EXPORT_ACTIVITY, null, "export", data.toString());
	}

	/**
	 * <p>postEntityExportActivity.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param dataType a {@link org.alfresco.service.namespace.QName} object
	 * @param fileName a {@link java.lang.String} object
	 */
	private void postEntityExportActivity(NodeRef entityNodeRef, QName dataType, String fileName) {
		try {
			policyBehaviourFilter.disableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);

			NodeRef activityListNodeRef = getActivityList(entityNodeRef);

			// No list no activity
			if (activityListNodeRef != null) {

				NodeRef listContainerNodeRef = entityListDAO.getListContainer(entityNodeRef);
				NodeRef datalistNodeRef = null;

				if (listContainerNodeRef != null) {
					datalistNodeRef = entityListDAO.getList(listContainerNodeRef, dataType);
				}

				ActivityListDataItem activityListDataItem = new ActivityListDataItem();
				// Don't save System activities
				if (!AuthenticationUtil.getSystemUserName().equals(activityListDataItem.getUserId())) {
					JSONObject data = new JSONObject();

					data.put(PROP_TITLE, fileName);
					if (datalistNodeRef != null) {
						data.put(PROP_CLASSNAME, entityDictionaryService.toPrefixString(dataType).split(":")[1]);
					}

					activityListDataItem.setActivityType(ActivityType.Export);
					activityListDataItem.setActivityData(data.toString());
					activityListDataItem.setParentNodeRef(activityListNodeRef);

					recordAuditActivity(entityNodeRef, activityListDataItem);

					notifyListeners(entityNodeRef, activityListDataItem);

				}
			}
		} catch (JSONException e) {
			logger.error(e, e);
		} finally {
			policyBehaviourFilter.enableBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);
		}
	}

	/** {@inheritDoc} */
	@Override
	public BatchInfo cleanActivities() {
		return entityActivityCleaner.cleanActivities(BatchPriority.VERY_LOW);
	}

}
