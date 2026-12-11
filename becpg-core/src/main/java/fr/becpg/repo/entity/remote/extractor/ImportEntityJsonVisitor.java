package fr.becpg.repo.entity.remote.extractor;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.policy.BehaviourFilter;
import org.alfresco.rest.framework.core.exceptions.InvalidArgumentException;
import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.ClassDefinition;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.AssociationRef;
import org.alfresco.service.cmr.repository.ContentService;
import org.alfresco.service.cmr.repository.ContentWriter;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.MimetypeService;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.repository.StoreRef;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.codec.binary.Base64InputStream;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import fr.becpg.common.BeCPGException;
import fr.becpg.model.BeCPGModel;
import fr.becpg.model.DataListModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.batch.WorkProviderFactory;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.entity.EntityListDAO;
import fr.becpg.repo.entity.remote.RemoteEntityFormat;
import fr.becpg.repo.entity.remote.RemoteEntityService;
import fr.becpg.repo.entity.remote.RemoteParams;
import fr.becpg.repo.entity.remote.RemoteServiceRegisty;
import fr.becpg.repo.entity.remote.extractor.ImportNodeLookupCache.TargetKey;
import fr.becpg.repo.entity.remote.extractor.RemoteJSONContext.JsonVisitNodeType;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.MLTextHelper;
import fr.becpg.repo.helper.TranslateHelper;
import fr.becpg.repo.search.BeCPGQueryBuilder;

/**
 * <p>ImportEntityJsonVisitor class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
public class ImportEntityJsonVisitor {

	/** Constant <code>logger</code> */
	private static Log logger = LogFactory.getLog(ImportEntityJsonVisitor.class);

	private Set<String> ignoredKeys = new HashSet<>();
	
	private Set<String> ignoredAssocs = new HashSet<>();

	private EntityDictionaryService entityDictionaryService;

	private NamespaceService namespaceService;

	private AssociationService associationService;

	private NodeService nodeService;

	private EntityListDAO entityListDAO;

	private ContentService contentService;

	private MimetypeService mimetypeService;

	private RemoteParams remoteParams;
	
	private PermissionService permissionService;

	private final BehaviourFilter policyBehaviourFilter;

	private ImportNodeLookupCache lookupCache;

	/**
	 * <p>Constructor for ImportEntityJsonVisitor.</p>
	 *
	 * @param remoteRegisty a {@link fr.becpg.repo.entity.remote.RemoteServiceRegisty} object
	 */
	public ImportEntityJsonVisitor(RemoteServiceRegisty remoteRegisty) {
		super();

		this.entityDictionaryService = remoteRegisty.entityDictionaryService();
		this.namespaceService = remoteRegisty.namespaceService();
		this.associationService = remoteRegisty.associationService();
		this.nodeService = remoteRegisty.nodeService();
		this.entityListDAO = remoteRegisty.entityListDAO();
		this.mimetypeService = remoteRegisty.mimetypeService();
		this.contentService = remoteRegisty.contentService();
		this.permissionService = remoteRegisty.permissionService();
		this.policyBehaviourFilter = remoteRegisty.policyBehaviourFilter();
		
		ignoredKeys.add(RemoteEntityService.ATTR_TYPE);
		ignoredKeys.add(RemoteEntityService.ATTR_NAME);
		ignoredKeys.add(RemoteEntityService.ATTR_PATH);
		ignoredKeys.add(RemoteEntityService.ATTR_NODEREF);
		ignoredKeys.add(RemoteEntityService.ELEM_ATTRIBUTES);
		ignoredKeys.add(RemoteEntityService.ELEM_DATALISTS);
		ignoredKeys.add(RemoteEntityService.ATTR_SITE);
		ignoredKeys.add(RemoteEntityService.ATTR_PARENT_ID);
		ignoredKeys.add(RemoteEntityService.ELEM_CONTENT);
		ignoredAssocs.add("cm:categories");
		
	}

	/**
	 * <p>visit.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 * @param in a {@link java.io.InputStream} object.
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 * @throws java.io.IOException if any.
	 * @throws org.json.JSONException if any.
	 * @throws fr.becpg.common.BeCPGException if any.
	 */
	public NodeRef visit(NodeRef entityNodeRef, InputStream in) throws IOException, JSONException {

		JSONTokener tokener = new JSONTokener(new InputStreamReader(in));
		JSONObject root = new JSONObject(tokener);

		if (logger.isDebugEnabled()) {
			logger.debug("Visiting: " + root.toString(3));
		}
		if (root.has(RemoteEntityService.ELEM_ENTITY)) {

			JSONObject entity = root.getJSONObject(RemoteEntityService.ELEM_ENTITY);

			remoteParams = new RemoteParams(RemoteEntityFormat.json);
			lookupCache = new ImportNodeLookupCache(nodeService::exists);

			if (entity.has(RemoteEntityService.ELEM_PARAMS)) {
				remoteParams.setJsonParams(entity.getJSONObject(RemoteEntityService.ELEM_PARAMS));
			}

			if (entityNodeRef != null) {
				entity.put(RemoteEntityService.ATTR_ID, entityNodeRef.getId());
			}

			RemoteJSONContext context = new RemoteJSONContext();
			NodeRef ret = null;
			int retryCount = 0;
			while (context.isRetry() && (retryCount < 3)) {
				if (retryCount == 1) {
					logger.debug("Last retry");
					context.setLastRetry(true);
				}
				context.setRetry(false);
				ret = visit(entity, JsonVisitNodeType.ENTITY, null, context);
				if (ret != null) {
					/*
					 * A retry replays the whole document, entity included. Without its id the
					 * entity is looked up again by findNode, and that lookup can fall back on
					 * the search index — which cannot see a node created by the transaction
					 * still running. The entity was then created a second time under the same
					 * name and the request died on DuplicateChildNodeNameException, after
					 * having done all of its work twice.
					 */
					entity.put(RemoteEntityService.ATTR_ID, ret.getId());
				}
				retryCount++;
				logger.debug("Retrying count:" + retryCount);
			}

			return ret;
		}

		throw new BeCPGException("No entity found in JSON");

	}

	/**
	 * <p>visit.</p>
	 *
	 * @param entity a {@link org.json.JSONObject} object
	 * @param jsonType a {@link fr.becpg.repo.entity.remote.extractor.RemoteJSONContext.JsonVisitNodeType} object
	 * @param assocName a {@link org.alfresco.service.namespace.QName} object
	 * @param context a {@link fr.becpg.repo.entity.remote.extractor.RemoteJSONContext} object
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @throws org.json.JSONException if any.
	 */
	private NodeRef visit(JSONObject entity, JsonVisitNodeType jsonType, QName assocName, RemoteJSONContext context) throws JSONException {

		QName type = null;

		QName propName = ContentModel.PROP_NAME;
		if (assocName == null) {
			assocName = ContentModel.ASSOC_CONTAINS;
		}

		boolean isInPath = false;
		String path = null;

		if (entity.has(RemoteEntityService.ATTR_TYPE)) {
			type = createQName(entity.getString(RemoteEntityService.ATTR_TYPE));
			propName = RemoteHelper.getPropName(type, entityDictionaryService);
		}

		if (entity.has(RemoteEntityService.ATTR_PATH)) {
			path = entity.getString(RemoteEntityService.ATTR_PATH);
			if (path.startsWith("~")) {
				isInPath = true;
				if (context.getEntityNodeRef() != null) {
					path = path.replace("~", context.getEntityPath(nodeService, namespaceService));
				} else {
					logger.debug("Path not found for: " + path);
					path = null;
				}
			}

		}

		NodeRef parentNodeRef = null;

		if (JsonVisitNodeType.CHILD_ASSOC.equals(jsonType) && (context.getCurrentNodeRef() != null)) {
			parentNodeRef = context.getCurrentNodeRef();
			isInPath = true;
		} else if (entity.has(RemoteEntityService.ATTR_PARENT_ID)) {
			parentNodeRef = new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, entity.getString(RemoteEntityService.ATTR_PARENT_ID));
			if (context.getCache().containsKey(parentNodeRef)) {
				parentNodeRef = context.getCache().get(parentNodeRef);
			}
		}

		if (((parentNodeRef == null) || !nodeService.exists(parentNodeRef))) {
			if (path != null) {
				parentNodeRef = findNodeByPath(path);
			} else {
				parentNodeRef = null;
			}

		}

		if (JsonVisitNodeType.ASSOC.equals(jsonType) && !isInPath && (parentNodeRef != null) && (context.getEntityNodeRef() != null)) {
			int i = 0;

			NodeRef folder = parentNodeRef;

			while ((folder != null) && (i < 4)) {
				i++;

				if (context.getEntityNodeRef().equals(folder)) {
					isInPath = true;
					break;
				}

				folder = nodeService.getPrimaryParent(folder).getParentRef();
			}
		}

		Map<QName, Serializable> properties = jsonToProperties(entity, context);
		Map<QName, List<NodeRef>> associations = jsonToAssocs(entity, context);

		if (!properties.containsKey(propName) && entity.has(RemoteEntityService.ATTR_NAME)) {
			properties.put(propName, entity.getString(RemoteEntityService.ATTR_NAME));
		}

		NodeRef entityNodeRef = null;
		NodeRef jsonEntityNodeRef = null;
		if (entity.has(RemoteEntityService.ATTR_ID)) {
			jsonEntityNodeRef = new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, entity.getString(RemoteEntityService.ATTR_ID));
			if (context.getCache().containsKey(jsonEntityNodeRef)) {
				entityNodeRef = context.getCache().get(jsonEntityNodeRef);
			} else {
				entityNodeRef = jsonEntityNodeRef;
			}

		}

		if ((entityNodeRef == null) || !nodeService.exists(entityNodeRef)) {

			if (JsonVisitNodeType.CHILD_ASSOC.equals(jsonType)) {
				if (parentNodeRef != null) {
					if (logger.isDebugEnabled()) {
						logger.debug("Try to find child: " + assocName + " " + (String) properties.get(propName));
					}
					entityNodeRef = nodeService.getChildByName(parentNodeRef, assocName, (String) properties.get(propName));
				}
			} else if (JsonVisitNodeType.ASSOC.equals(jsonType)) {
				entityNodeRef = findAssocTarget(new TargetKey(type, parentNodeRef, properties, associations));
			} else {
				entityNodeRef = findNode(type, parentNodeRef, properties, associations);
			}
			if (jsonEntityNodeRef != null) {
				context.getCache().put(jsonEntityNodeRef, entityNodeRef);
			}

		}

		if (JsonVisitNodeType.ASSOC.equals(jsonType)) {

			if (entityNodeRef == null) {

				String errMsg = "Cannot find node";
				if (assocName != null) {
					errMsg += " for association " + assocName.toPrefixString(namespaceService);
				}

				if (!properties.isEmpty()) {
					errMsg += ", with properties " + properties.toString();
				}
				if (!associations.isEmpty()) {
					errMsg += ", with associations " + associations.toString();
				}

				if (parentNodeRef != null) {
					errMsg += ", in path " + parentNodeRef;
				}

				errMsg += ", isInPath " + isInPath + ", lastRetry:" + context.isLastRetry();

				if (isInPath && !context.isLastRetry()) {
					// will be create later retry
					context.setRetry(true);
					logger.debug("Mark retring for :" + errMsg);
				} else {

					throw new BeCPGException(errMsg);
				}
			}

			return entityNodeRef;
		}
		
		if (JsonVisitNodeType.ENTITY.equals(jsonType) && entityNodeRef != null
				&& nodeService.hasAspect(entityNodeRef, BeCPGModel.ASPECT_ARCHIVED_ENTITY)) {
			throw new BeCPGException("Cannot update entity since it is archived: " + entityNodeRef);
		}

		if (entity.has(RemoteEntityService.ELEM_ATTRIBUTES)) {
			properties.putAll(jsonToProperties(entity.getJSONObject(RemoteEntityService.ELEM_ATTRIBUTES), context));
		}

		String name = null;

		if (properties.get(propName) instanceof String prop) {
			name = prop;
		} else if (properties.get(propName) instanceof MLText mlText) {
			name = mlText.getDefaultValue();
		}

		if ((name == null) || name.trim().isEmpty()) {
			name = RemoteEntityService.EMPTY_NAME_PREFIX + UUID.randomUUID().toString();
		}

		if (entityNodeRef == null) {

			if (parentNodeRef == null) {
				if (JsonVisitNodeType.CHILD_ASSOC.equals(jsonType)) {
					context.setRetry(true);
					if (logger.isDebugEnabled()) {
						logger.debug("Parent not found for child assoc retrying, with properties: " + properties.toString());
					}
					return null;
				}

				parentNodeRef = findNodeByPath(null);
			}

			if (logger.isDebugEnabled()) {
				logger.debug(" - Node not found creating: " + name + " in " + parentNodeRef);
			}
			
			if (permissionService.hasPermission(parentNodeRef, PermissionService.WRITE) != AccessStatus.ALLOWED) {
				throw new IllegalAccessError("You have no rights to perform this operation");
			}

			entityNodeRef = nodeService.createNode(parentNodeRef, assocName,
					QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, QName.createValidLocalName(name)), type, properties).getChildRef();

			if (jsonEntityNodeRef != null) {
				context.getCache().put(jsonEntityNodeRef, entityNodeRef);
			}

		} else {
			
			if (permissionService.hasPermission(entityNodeRef, PermissionService.WRITE) != AccessStatus.ALLOWED) {
				throw new IllegalAccessError("You have no rights to perform this operation");
			}

			for (Entry<QName, Serializable> prop : properties.entrySet()) {
				if (prop.getValue() == null) {
					nodeService.removeProperty(entityNodeRef, prop.getKey());
				} else {
					nodeService.setProperty(entityNodeRef, prop.getKey(), prop.getValue());
				}
			}
		}

		if (JsonVisitNodeType.ENTITY.equals(jsonType)) {
			context.setEntityNodeRef(entityNodeRef);
		}

		NodeRef prevCurrentNodeRef = context.getCurrentNodeRef();
		try {
			context.setCurrentNodeRef(entityNodeRef);
			if (entity.has(RemoteEntityService.ELEM_ATTRIBUTES)) {
				associations.putAll(jsonToAssocs(entity.getJSONObject(RemoteEntityService.ELEM_ATTRIBUTES), context));
			}

			for (Entry<QName, List<NodeRef>> assocEntry : associations.entrySet()) {
				associationService.update(entityNodeRef, assocEntry.getKey(), assocEntry.getValue());
			}

			if (entity.has(RemoteEntityService.ELEM_DATALISTS)) {
				visitDataLists(entityNodeRef, entity.getJSONObject(RemoteEntityService.ELEM_DATALISTS), context);
			}

			if (entity.has(RemoteEntityService.ELEM_CONTENT)) {
				visitContent(entityNodeRef, name, entity.getString(RemoteEntityService.ELEM_CONTENT));
			}

		} finally {
			context.setCurrentNodeRef(prevCurrentNodeRef);
		}

		return entityNodeRef;
	}

	/**
	 * <p>visitContent.</p>
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param fileName a {@link java.lang.String} object
	 * @param content a {@link java.lang.String} object
	 */
	private void visitContent(NodeRef entityNodeRef, String fileName, String content) {
		String mimetype = mimetypeService.guessMimetype(fileName);
		ContentWriter writer = contentService.getWriter(entityNodeRef, ContentModel.PROP_CONTENT, true);
		writer.setMimetype(mimetype);
		try (InputStream contentStream = new ByteArrayInputStream(content.getBytes());
				InputStream in = new Base64InputStream(contentStream, false, -1, null)) {
			writer.putContent(in);
		} catch (IOException e) {
			throw new BeCPGException("Cannot import JSON content");
		}

	}

	/**
	 * Finds the node an association points to. The same target is usually designated many times
	 * in one document, so it is searched once per import.
	 *
	 * @param target the description of the target
	 * @return the matching node, or {@code null} when none is found
	 */
	private NodeRef findAssocTarget(TargetKey target) {
		return lookupCache.resolveTarget(target,
				() -> findNode(target.type(), target.parentNodeRef(), target.properties(), target.associations()));
	}

	/**
	 * <p>findNode.</p>
	 *
	 * @param type a {@link org.alfresco.service.namespace.QName} object
	 * @param parentNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param properties a {@link java.util.Map} object
	 * @param associations a {@link java.util.Map} object
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	private NodeRef findNode(QName type, NodeRef parentNodeRef, Map<QName, Serializable> properties, Map<QName, List<NodeRef>> associations) {
		if (properties.isEmpty() && associations.isEmpty()) {
			return null;
		}

		if (logger.isDebugEnabled()) {
			logger.debug("Try to find node of type: " + type + " in " + parentNodeRef);
			if (!properties.isEmpty()) {
				logger.debug(" - properties : " + properties.toString());
			}
			if (!associations.isEmpty()) {
				logger.debug(" - assocs : " + associations.toString());
			}
		}

		BeCPGQueryBuilder queryBuilder = BeCPGQueryBuilder.createQuery();
		if (type != null) {
			queryBuilder = queryBuilder.ofType(type);
		}

		boolean ignorePath = false;
		if (properties.containsKey(BeCPGModel.PROP_CODE) || properties.containsKey(BeCPGModel.PROP_ERP_CODE)
				&& Boolean.TRUE.equals(remoteParams.extractParams(RemoteParams.PARAM_IGNORE_PATH_FOR_SEARCH, Boolean.FALSE))) {
			ignorePath = true;
		}

		if (parentNodeRef != null && !ignorePath) {
			queryBuilder = queryBuilder.inParent(parentNodeRef);
		}

		for (Entry<QName, Serializable> entry : properties.entrySet()) {
			if (entry.getValue() != null) {

				String stringValue = entry.getValue().toString();

				if (entry.getValue() instanceof MLText mlText) {
					stringValue = mlText.getDefaultValue();
				}

				queryBuilder = queryBuilder.andPropEquals(entry.getKey(), stringValue);
			}
		}

		if ((associations != null) && !associations.isEmpty()) {
			
			List<NodeRef> nodes = WorkProviderFactory.fromQueryBuilder(queryBuilder.excludeVersions().inDB().ftsLanguage()).collect();

			for (Map.Entry<QName, List<NodeRef>> nestedEntry : associations.entrySet()) {

				for (Iterator<NodeRef> iterator = nodes.iterator(); iterator.hasNext();) {
					NodeRef nodeRef = iterator.next();
					if (nodeService.exists(nodeRef)) {

						List<AssociationRef> assocRefs = nodeService.getTargetAssocs(nodeRef, nestedEntry.getKey());

						boolean foundMatch = false;

						for (AssociationRef assocRef : assocRefs) {
							if (nestedEntry.getValue().contains(assocRef.getTargetRef())) {
								foundMatch = true;
							}
						}

						if (!foundMatch) {
							iterator.remove();
						}
					}
				}

			}

			return (nodes != null) && !nodes.isEmpty() ? nodes.get(0) : null;

		} else {
			return queryBuilder.inDBIfPossible().excludeVersions().ftsLanguage().singleValue();
		}

	}

	/**
	 * Imports the datalists of an entity, creating each list that does not exist yet. Each key names
	 * one list, with the syntax read by {@link DataListKey}. Two lists of the same type, such as
	 * {@code surveyList} and {@code surveyList@1}, stay apart when
	 * {@link RemoteParams#PARAM_KEEP_DATALIST_NAMES} is set.
	 *
	 * @param entityNodeRef the entity receiving the datalists
	 * @param datalists the datalists of the payload, keyed by datalist key
	 * @param context a {@link fr.becpg.repo.entity.remote.extractor.RemoteJSONContext} object
	 * @throws org.json.JSONException if any.
	 */
	private void visitDataLists(NodeRef entityNodeRef, JSONObject datalists, RemoteJSONContext context) throws JSONException {

		boolean replaceExisting = remoteParams.extractParams(RemoteParams.PARAM_REPLACE_EXISTING_LISTS, false);
		String dataListsToReplace = remoteParams.extractParams(RemoteParams.PARAM_DATALISTS_TO_REPLACE, "");

		NodeRef listContainerNodeRef = entityListDAO.getListContainer(entityNodeRef);
		if (listContainerNodeRef == null) {
			listContainerNodeRef = entityListDAO.createListContainer(entityNodeRef);
		}

		Iterator<String> iterator = datalists.keys();

		while (iterator.hasNext()) {
			String key = iterator.next();
			DataListKey dataListKey = DataListKey.parse(key);

			QName dataListQName = createQName(dataListKey.listType());
			QName dataListTypeQName = createQName(dataListKey.itemType());

			String dataListName = getListName(dataListKey.qualifiedListName());

			NodeRef listNodeRef = entityListDAO.getList(listContainerNodeRef, dataListName);
			if (listNodeRef == null) {
				logger.debug("Creating list: " + dataListQName + " in " + listContainerNodeRef);
				listNodeRef = createList(listContainerNodeRef, dataListName, dataListQName);

				ClassDefinition classDef = entityDictionaryService.getClass(dataListQName);

				if (classDef != null) {
					MLText classTitleMLText = TranslateHelper.getTemplateTitleMLText(classDef.getName());
					MLText classDescritptionMLText = TranslateHelper.getTemplateDescriptionMLText(classDef.getName());

					nodeService.setProperty(listNodeRef, ContentModel.PROP_TITLE, classTitleMLText);
					nodeService.setProperty(listNodeRef, ContentModel.PROP_DESCRIPTION, classDescritptionMLText);
				}
			}

			Set<NodeRef> listItemToKeep = new HashSet<>();

			JSONArray items = datalists.getJSONArray(key);

			for (int i = 0; i < items.length(); i++) {
				JSONObject listItem = items.getJSONObject(i);
				listItem.put(RemoteEntityService.ATTR_PARENT_ID, listNodeRef.getId());
				if (!listItem.has(RemoteEntityService.ATTR_TYPE)) {
					listItem.put(RemoteEntityService.ATTR_TYPE, dataListTypeQName.toPrefixString(namespaceService));
				}
				try {
					listItemToKeep.add(visit(listItem, JsonVisitNodeType.DATALIST, null, context));
				} catch (BeCPGException e) {
					if (Boolean.TRUE.equals(remoteParams.extractParams(RemoteParams.PARAM_FAIL_ON_ASSOC_NOT_FOUND, Boolean.TRUE))) {
						throw e;
					}

				}
			}

			if (replaceExisting || dataListsToReplace.contains(key)) {
				for (NodeRef tmp : entityListDAO.getListItems(listNodeRef, dataListTypeQName)) {
					if (!listItemToKeep.contains(tmp)) {
						nodeService.addAspect(tmp, ContentModel.ASPECT_TEMPORARY, null);
						nodeService.deleteNode(tmp);
					}
				}
			}
		}

	}

	/**
	 * Creates a datalist, under the name the payload gives it when
	 * {@link RemoteParams#PARAM_KEEP_DATALIST_NAMES} is set.
	 * <p>
	 * {@code InitEntityListPolicy} renames a new list whose name is not the local name of its type: when
	 * a version is restored, a secondary list such as {@code surveyList@1} would then become the default
	 * list of its type, and the rows of both lists would be merged into it.
	 *
	 * @param listContainerNodeRef the container of the datalists of the entity
	 * @param dataListName the name of the list
	 * @param dataListQName the type of the list
	 * @return the created list
	 */
	private NodeRef createList(NodeRef listContainerNodeRef, String dataListName, QName dataListQName) {
		boolean keepDataListNames = remoteParams.extractParams(RemoteParams.PARAM_KEEP_DATALIST_NAMES, false);
		if (!keepDataListNames) {
			return entityListDAO.createList(listContainerNodeRef, dataListName, dataListQName);
		}
		policyBehaviourFilter.disableBehaviour(DataListModel.TYPE_DATALIST);
		try {
			return entityListDAO.createList(listContainerNodeRef, dataListName, dataListQName);
		} finally {
			policyBehaviourFilter.enableBehaviour(DataListModel.TYPE_DATALIST);
		}
	}

	/**
	 * <p>getListName.</p>
	 *
	 * @param qnameStr a {@link java.lang.String} object
	 * @return a {@link java.lang.String} object
	 */
	private String getListName(String qnameStr) {
		if ((qnameStr != null) && qnameStr.contains("|")) {
			return qnameStr.split("\\|")[1];
		}

		QName qname;

		if ((qnameStr != null) && (qnameStr.indexOf(QName.NAMESPACE_BEGIN) != -1)) {
			qname = QName.createQName(qnameStr);
		} else {
			qname = QName.createQName(qnameStr, namespaceService);
		}
		return qname.getLocalName();
	}

	/**
	 * <p>jsonToAssocs.</p>
	 *
	 * @param entity a {@link org.json.JSONObject} object
	 * @param context a {@link fr.becpg.repo.entity.remote.extractor.RemoteJSONContext} object
	 * @return a {@link java.util.Map} object
	 * @throws org.json.JSONException if any.
	 */
	private Map<QName, List<NodeRef>> jsonToAssocs(JSONObject entity, RemoteJSONContext context) throws JSONException {
		Map<QName, List<NodeRef>> assocs = new HashMap<>();

		Iterator<String> iterator = entity.keys();

		while (iterator.hasNext()) {
			String key = iterator.next();
			String propName = key;

			if (!ignoredKeys.contains(propName) && !ignoredAssocs.contains(propName)) {
				QName propQName = createQName(propName);
			
				AssociationDefinition ad = entityDictionaryService.getAssociation(propQName);
				if (ad != null) {
					List<NodeRef> tmp = new ArrayList<>();
					if (entity.has(key)) {
						Object assocValue = entity.get(key);
						if ((assocValue != null) && !JSONObject.NULL.equals(assocValue)) {

							if (assocValue instanceof JSONArray values) {

								for (int i = 0; i < values.length(); i++) {
									Object value = values.get(i);
									if (value instanceof JSONObject assocEntity) {
										appendAssoc(tmp, assocEntity, ad.getTargetClass().getName(), propQName, ad.isChild(), context);
									} else if (value instanceof String stringValue && NodeRef.isNodeRef(stringValue)) {
										NodeRef nodeRef = new NodeRef(stringValue);
										if (nodeService.exists(nodeRef)) {
											tmp.add(nodeRef);
										} else if (logger.isWarnEnabled()) {
											logger.warn("Association target node does not exist for "
													+ propQName.toPrefixString(namespaceService) + ": " + stringValue);
										}
									} else if (logger.isWarnEnabled()) {
										logger.warn("Unsupported association array value type '" + (value != null ? value.getClass() : null)
											+ "' for " + propQName.toPrefixString(namespaceService) + ", skipping value");
									}
								}
							} else if (assocValue instanceof JSONObject assocEntity) {

								appendAssoc(tmp, assocEntity, ad.getTargetClass().getName(), propQName, ad.isChild(), context);
							} else if (assocValue instanceof String stringValue && NodeRef.isNodeRef(stringValue)) {
								NodeRef nodeRef = new NodeRef(stringValue);
								if (nodeService.exists(nodeRef)) {
									tmp.add(nodeRef);
								} else if (logger.isWarnEnabled()) {
									logger.warn("Association target node does not exist for "
											+ propQName.toPrefixString(namespaceService) + ": " + stringValue);
								}
							} else if (logger.isWarnEnabled()) {
								logger.warn("Unsupported association value type '" + assocValue.getClass() + "' for "
										+ propQName.toPrefixString(namespaceService) + ", skipping value");
							}
						}
					}
					if (ad.isTargetMandatory() && tmp.isEmpty()) {
						throw new BeCPGException("Mandatory association not found: " + propQName.toPrefixString(namespaceService)
								+ " for node " + context.getCurrentNodeRef());
					}

					assocs.put(propQName, tmp);

				}
			}
		}

		return assocs;
	}

	/**
	 * <p>appendAssoc.</p>
	 *
	 * @param nodes a {@link java.util.List} object
	 * @param assocEntity a {@link org.json.JSONObject} object
	 * @param type a {@link org.alfresco.service.namespace.QName} object
	 * @param propQName a {@link org.alfresco.service.namespace.QName} object
	 * @param isChild a boolean
	 * @param context a {@link fr.becpg.repo.entity.remote.extractor.RemoteJSONContext} object
	 * @throws org.json.JSONException if any.
	 */
	private void appendAssoc(List<NodeRef> nodes, JSONObject assocEntity, QName type, QName propQName, boolean isChild, RemoteJSONContext context)
			throws JSONException {
		if (!assocEntity.has(RemoteEntityService.ATTR_TYPE)) {
			assocEntity.put(RemoteEntityService.ATTR_TYPE, type.toPrefixString(namespaceService));
		}

		try {
			NodeRef tmp = visit(assocEntity, isChild ? JsonVisitNodeType.CHILD_ASSOC : JsonVisitNodeType.ASSOC, propQName, context);
			if (tmp != null) {
				nodes.add(tmp);
			}
		} catch (BeCPGException e) {
			if (Boolean.TRUE.equals(remoteParams.extractParams(RemoteParams.PARAM_FAIL_ON_ASSOC_NOT_FOUND, Boolean.TRUE))) {
				throw e;
			}

		}

	}

	/**
	 * <p>jsonToProperties.</p>
	 *
	 * @param entity a {@link org.json.JSONObject} object
	 * @param context a {@link fr.becpg.repo.entity.remote.extractor.RemoteJSONContext} object
	 * @return a {@link java.util.Map} object
	 * @throws org.json.JSONException if any.
	 */
	@SuppressWarnings("unchecked")
	private Map<QName, Serializable> jsonToProperties(JSONObject entity, RemoteJSONContext context) throws JSONException {
		Map<QName, Serializable> nodeProps = new HashMap<>();

		Iterator<String> iterator = entity.keys();

		while (iterator.hasNext()) {

			String key = iterator.next();
			String propName = key;
			boolean isMlText = false;
			if (key.contains("_")) {
				propName = key.split("_")[0];
				isMlText = true;
			}

			if (!ignoredKeys.contains(propName)) {

				QName propQName = createQName(propName);

				PropertyDefinition pd = entityDictionaryService.getProperty(propQName);
				if (pd != null) {

					if (DataTypeDefinition.MLTEXT.equals(pd.getDataType().getName())) {

						String value = null;
						MLText mlValue = null;
						if (nodeProps.get(propQName) != null) {

							if (nodeProps.get(propQName) instanceof String prop) {
								value = prop;
							} else if (nodeProps.get(propQName) instanceof MLText mlText) {
								mlValue = mlText;
							}

						}

						if (key.contains("_")) {
							String[] keyParts = key.split("_");
							String localKey = keyParts.length > 0 ? keyParts[1] : "";
							if (keyParts.length > 2) {
								localKey += "_" + keyParts[2];
							}
							Locale locale = MLTextHelper.parseLocale(localKey);

							if (MLTextHelper.isSupportedLocale(locale)) {
								if (mlValue == null) {
									mlValue = new MLText();
								}

								if (entity.getString(key) != null) {
									mlValue.addValue(locale, entity.getString(key));
								} else {
									mlValue.removeValue(locale);
								}

								if (value != null) {
									mlValue.addValue(MLTextHelper.getNearestLocale(Locale.getDefault()), value);
								}
								nodeProps.put(propQName, mlValue);
							}

						} else {
							value = entity.get(key).toString();

							if (value.startsWith("{") && value.endsWith("}")) {

								MLText mlText = new MLText();

								String content = value.substring(1, value.length() - 1);

								String[] contents = content.split(",");

								for (String cont : contents) {
									if (cont.contains(":")) {
										String locale = cont.split(":")[0];

										Locale parseLocale = MLTextHelper.parseLocale(locale);

										if (MLTextHelper.isSupportedLocale(parseLocale)) {
											int index = cont.indexOf(":");
											String actualValue = cont.substring(index + 1);

											if (actualValue.length() > 1 && actualValue.startsWith("\"") && actualValue.endsWith("\"")) {
												actualValue = actualValue.substring(1, actualValue.length() - 1);
											}

											mlText.addValue(parseLocale, actualValue);
										}
									}
								}

								nodeProps.put(propQName, mlText);
							} else {
								if (mlValue != null) {
									mlValue.addValue(MLTextHelper.getNearestLocale(Locale.getDefault()), value);
									nodeProps.put(propQName, mlValue);
								} else {
									nodeProps.put(propQName, value);
								}
							}
						}

					} else if (!isMlText) {
						Serializable value = null;
						Object entityValue = entity.get(key);

						if (entityValue != null && !JSONObject.NULL.equals(entityValue)) {

							QName dataTypeName = pd.getDataType().getName();

							if (pd.isMultiValued() && entityValue instanceof JSONArray values) {
								value = new ArrayList<Serializable>();

								for (int i = 0; i < values.length(); i++) {
									Serializable val = getSerializableValue(values.get(i), dataTypeName, propQName, context);
									if (val != null) {
										((List<Serializable>) value).add(val);
									}
								}
							} else {
								value = getSerializableValue(entityValue, dataTypeName, propQName, context);
							}
							nodeProps.put(propQName, value);
						} else {
							nodeProps.put(propQName, null);
						}
					}

				}

			}

		}

		return nodeProps;
	}

	/**
	 * <p>getSerializableValue.</p>
	 *
	 * @param value a {@link java.lang.Object} object
	 * @param dataTypeName a {@link org.alfresco.service.namespace.QName} object
	 * @param propQName a {@link org.alfresco.service.namespace.QName} object
	 * @param context a {@link fr.becpg.repo.entity.remote.extractor.RemoteJSONContext} object
	 * @return a {@link java.io.Serializable} object
	 */
	private Serializable getSerializableValue(Object value, QName dataTypeName, QName propQName, RemoteJSONContext context) {
		if (DataTypeDefinition.NODE_REF.equals(dataTypeName) || DataTypeDefinition.CATEGORY.equals(dataTypeName)) {
			try {
				return visit((JSONObject) value, JsonVisitNodeType.ASSOC, propQName, context);
			} catch (BeCPGException e) {
				if (Boolean.TRUE.equals(remoteParams.extractParams(RemoteParams.PARAM_FAIL_ON_ASSOC_NOT_FOUND, Boolean.TRUE))) {
					throw e;
				}
				return null;
			}
		} else {

			if (value instanceof JSONArray array) {
				value = array.length() > 0 ? array.get(0) : null;
			}

			if (DataTypeDefinition.DATE.equals(dataTypeName) && (value instanceof String day)) {
				Optional<Date> parsedDay = RemoteHelper.parseDay(day);
				if (parsedDay.isPresent()) {
					return parsedDay.get();
				}
			}

			if (RemoteHelper.isJSONValue(propQName) || value instanceof JSONObject) {
				return value!=null ? value.toString(): null;
			} else if (value instanceof Serializable ret) {
				return ret;
			} else {
				logger.warn("PropQName value is not serializable: " + propQName);
				return null;
			}
		}
	}

	/**
	 * Finds the folder at the given path, falling back on the import folder when the path is
	 * empty or leads nowhere. Each path is resolved once per import.
	 *
	 * @param parentPath the path of the folder, or {@code null}
	 * @return the folder, or the import folder
	 */
	private NodeRef findNodeByPath(String parentPath) {
		NodeRef ret = null;

		if ((parentPath != null) && !parentPath.isEmpty()) {
			ret = lookupCache.resolvePath(parentPath, this::selectNodeByPath);
		}

		if (ret == null) {
			ret = lookupCache.resolvePath(RemoteEntityService.FULL_PATH_IMPORT_TO_DO, this::selectNodeByPath);
		}

		return ret;

	}

	private NodeRef selectNodeByPath(String path) {
		NodeRef rootNode = nodeService.getRootNode(RepoConsts.SPACES_STORE);
		return BeCPGQueryBuilder.createQuery().selectNodeByPath(rootNode, path);
	}

	/**
	 * Helper to create a QName from either a fully qualified or short-name
	 * QName string
	 *
	 * @param qnameStr
	 *            Fully qualified or short-name QName string
	 * @return QName
	 */
	public QName createQName(String qnameStr) {
		try {
			if ((qnameStr != null) && qnameStr.contains("|")) {
				qnameStr = qnameStr.split("\\|")[0];
			}

			QName qname;
			if ((qnameStr != null) && (qnameStr.indexOf(QName.NAMESPACE_BEGIN) != -1)) {
				qname = QName.createQName(qnameStr);
			} else {
				qname = QName.createQName(qnameStr, namespaceService);
			}
			return qname;
		} catch (Exception ex) {
			String msg = ex.getMessage();
			if (msg == null) {
				msg = "";
			}
			throw new InvalidArgumentException(qnameStr + " isn't a valid QName. " + msg);
		}

	}
}
