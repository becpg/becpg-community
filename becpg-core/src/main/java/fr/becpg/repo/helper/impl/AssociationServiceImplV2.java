/*******************************************************************************
 * Copyright (C) 2010-2026 beCPG.
 *
 * This file is part of beCPG
 *
 * beCPG is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * beCPG is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License along with beCPG. If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.repo.helper.impl;

import java.io.Serializable;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.sql.DataSource;

import org.alfresco.model.ContentModel;
import org.alfresco.query.PagingRequest;
import org.alfresco.repo.cache.RefreshableCacheListener;
import org.alfresco.repo.cache.SimpleCache;
import org.alfresco.repo.coci.CheckOutCheckInServicePolicies;
import org.alfresco.repo.domain.node.Node;
import org.alfresco.repo.domain.node.NodeDAO;
import org.alfresco.repo.domain.qname.QNameDAO;
import org.alfresco.repo.node.NodeServicePolicies;
import org.alfresco.repo.policy.JavaBehaviour;
import org.alfresco.repo.search.impl.querymodel.impl.db.DBQuery;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.repo.tenant.TenantService;
import org.alfresco.repo.transaction.TransactionalResourceHelper;
import org.alfresco.repo.version.Version2Model;
import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.repository.AssociationExistsException;
import org.alfresco.service.cmr.repository.AssociationRef;
import org.alfresco.service.cmr.repository.ChildAssociationRef;
import org.alfresco.service.cmr.repository.InvalidNodeRefException;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.repository.StoreRef;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.alfresco.service.namespace.RegexQNamePattern;
import org.alfresco.util.Pair;
import org.alfresco.util.cache.AsynchronouslyRefreshedCacheRegistry;
import org.alfresco.util.cache.RefreshableCacheEvent;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.extensions.surf.util.I18NUtil;
import org.springframework.util.StopWatch;

import fr.becpg.common.BeCPGException;
import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.cache.impl.BeCPGCacheServiceImpl;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.MLTextHelper;
import fr.becpg.repo.helper.impl.AssociationCriteriaFilter.AssociationCriteriaFilterMode;
import fr.becpg.repo.policy.AbstractBeCPGPolicy;

/**
 * <p>AssociationServiceImpl class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
public class AssociationServiceImplV2 extends AbstractBeCPGPolicy implements AssociationService, NodeServicePolicies.OnCreateAssociationPolicy,
		NodeServicePolicies.OnCreateChildAssociationPolicy, NodeServicePolicies.OnDeleteAssociationPolicy,
		NodeServicePolicies.OnDeleteChildAssociationPolicy, NodeServicePolicies.OnDeleteNodePolicy, CheckOutCheckInServicePolicies.OnCheckIn,
		RefreshableCacheListener, NodeServicePolicies.OnUpdatePropertiesPolicy, NodeServicePolicies.OnRestoreNodePolicy, InitializingBean {

	/** Constant <code>EXCLUDE_PROP_MAP="excludePropMap"</code> */
	private static final String EXCLUDE_PROP_MAP = "excludePropMap";

	/** Constant <code>CRITERIA_FILTERS="criteriaFilters"</code> */
	private static final String CRITERIA_FILTERS = "criteriaFilters";

	/** Constant <code>FILTER_VALUES="filterValues"</code> */
	private static final String FILTER_VALUES = "filterValues";

	/** Constant <code>FIELD_NAME="fieldName"</code> */
	private static final String FIELD_NAME = "fieldName";

	/** Constant <code>Q_NAME_ID="qNameId"</code> */
	private static final String Q_NAME_ID = "qNameId";

	/** Constant <code>TO_RANGE="toRange"</code> */
	private static final String TO_RANGE = "toRange";

	/** Constant <code>FROM_RANGE="fromRange"</code> */
	private static final String FROM_RANGE = "fromRange";

	/** Constant <code>MODE="mode"</code> */
	private static final String MODE = "mode";

	/** Constant <code>ENTITY_FILTER="entityFilter"</code> */
	private static final String ENTITY_FILTER = "entityFilter";

	/** Constant <code>DATE_RANGE="dateRange"</code> */
	private static final String DATE_RANGE = "dateRange";

	/** Constant <code>INDEX="index"</code> */
	private static final String INDEX = "index";

	/** Constant <code>STORE_REF="storeRef"</code> */
	private static final String STORE_REF = "storeRef";

	/** Constant <code>TYPE_Q_NAME_IDS="typeQNameIds"</code> */
	private static final String TYPE_Q_NAME_IDS = "typeQNameIds";

	/** Constant <code>LIST_TYPE_Q_NAME="listTypeQName"</code> */
	private static final String LIST_TYPE_Q_NAME = "listTypeQName";

	/** Constant <code>ASPECT_Q_NAME_ID="aspectQNameId"</code> */
	private static final String ASPECT_Q_NAME_ID = "aspectQNameId";

	/** Constant <code>TYPE_Q_NAME_ID="typeQNameId"</code> */
	private static final String TYPE_Q_NAME_ID = "typeQNameId";

	/** Constant <code>DATA_LIST_ITEM_TYPE="dataListItemType"</code> */
	private static final String DATA_LIST_ITEM_TYPE = "dataListItemType";

	/** Constant <code>IS_ENTITY="isEntity"</code> */
	private static final String IS_ENTITY = "isEntity";

	/** Constant <code>OFFSET_PARAM="offset"</code> */
	private static final String OFFSET_PARAM = "offset";
	
	/** Constant <code>MAXRESULTS_PARAM="maxResults"</code> */
	private static final String MAXRESULTS_PARAM = "maxResults";

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(AssociationServiceImplV2.class);

	private EntityDictionaryService entityDictionaryService;

	private DataSource dataSource;

	private TenantService tenantService;

	private NamespaceService namespaceService;

	private CommonDataListSort commonDataListSort;

	private SqlSessionTemplate sqlSessionTemplate;

	private PermissionService permissionService;

	private NodeDAO nodeDAO;

	/**
	 * <p>Setter for the field <code>nodeDAO</code>.</p>
	 *
	 * @param nodeDAO a {@link org.alfresco.repo.domain.node.NodeDAO} object
	 */
	public void setNodeDAO(NodeDAO nodeDAO) {
		this.nodeDAO = nodeDAO;
	}

	/**
	 * <p>Setter for the field <code>permissionService</code>.</p>
	 *
	 * @param permissionService a {@link org.alfresco.service.cmr.security.PermissionService} object
	 */
	public void setPermissionService(PermissionService permissionService) {
		this.permissionService = permissionService;
	}

	//Immutable cluster cache
	private SimpleCache<AssociationCacheRegion, ChildAssocCacheEntry> childsAssocsCache;
	private SimpleCache<AssociationCacheRegion, Set<NodeRef>> assocsCache;

	private AsynchronouslyRefreshedCacheRegistry registry;

	/** Constant <code>ignoredAssocs</code> */
	private static Set<QName> ignoredAssocs = new HashSet<>();

	/** Constant <code>ignoredStoreRefs</code> */
	private static Set<StoreRef> ignoredStoreRefs = new HashSet<>();

	private QNameDAO qnameDAO;

	static {
		ignoredAssocs.add(ContentModel.ASSOC_ORIGINAL);
		ignoredStoreRefs.add(new StoreRef(StoreRef.PROTOCOL_WORKSPACE, Version2Model.STORE_ID));
	}

	/**
	 * <p>Setter for the field <code>sqlSessionTemplate</code>.</p>
	 *
	 * @param sqlSessionTemplate a {@link org.mybatis.spring.SqlSessionTemplate} object
	 */
	public void setSqlSessionTemplate(SqlSessionTemplate sqlSessionTemplate) {
		this.sqlSessionTemplate = sqlSessionTemplate;
	}

	/**
	 * <p>Setter for the field <code>registry</code>.</p>
	 *
	 * @param registry a {@link org.alfresco.util.cache.AsynchronouslyRefreshedCacheRegistry} object
	 */
	public void setRegistry(AsynchronouslyRefreshedCacheRegistry registry) {
		this.registry = registry;
	}

	/** {@inheritDoc} */
	@Override
	public void setNodeService(NodeService nodeService) {
		super.setNodeService(nodeService);
		commonDataListSort = new CommonDataListSort(nodeService);
	}

	/**
	 * <p>Setter for the field <code>entityDictionaryService</code>.</p>
	 *
	 * @param entityDictionaryService a {@link fr.becpg.repo.entity.EntityDictionaryService} object.
	 */
	public void setEntityDictionaryService(EntityDictionaryService entityDictionaryService) {
		this.entityDictionaryService = entityDictionaryService;
	}

	/**
	 * <p>Setter for the field <code>dataSource</code>.</p>
	 *
	 * @param dataSource a DataSource object.
	 */
	public void setDataSource(DataSource dataSource) {
		this.dataSource = dataSource;
	}

	/**
	 * <p>Setter for the field <code>tenantService</code>.</p>
	 *
	 * @param tenantService a {@link org.alfresco.repo.tenant.TenantService} object.
	 */
	public void setTenantService(TenantService tenantService) {
		this.tenantService = tenantService;
	}

	/**
	 * <p>Setter for the field <code>namespaceService</code>.</p>
	 *
	 * @param namespaceService a {@link org.alfresco.service.namespace.NamespaceService} object.
	 */
	public void setNamespaceService(NamespaceService namespaceService) {
		this.namespaceService = namespaceService;
	}

	/**
	 * <p>Setter for the field <code>qnameDAO</code>.</p>
	 *
	 * @param qnameDAO a {@link org.alfresco.repo.domain.qname.QNameDAO} object.
	 */
	public void setQnameDAO(QNameDAO qnameDAO) {
		this.qnameDAO = qnameDAO;
	}

	/**
	 * <p>Setter for the field <code>childsAssocsCache</code>.</p>
	 *
	 * @param childsAssocsCache a {@link org.alfresco.repo.cache.SimpleCache} object
	 */
	public void setChildsAssocsCache(SimpleCache<AssociationCacheRegion, ChildAssocCacheEntry> childsAssocsCache) {
		this.childsAssocsCache = childsAssocsCache;
	}

	/**
	 * <p>Setter for the field <code>assocsCache</code>.</p>
	 *
	 * @param assocsCache a {@link org.alfresco.repo.cache.SimpleCache} object
	 */
	public void setAssocsCache(SimpleCache<AssociationCacheRegion, Set<NodeRef>> assocsCache) {
		this.assocsCache = assocsCache;
	}

	/** Constant <code>UPDATE_ASSOC_COUNT="AssociationServiceImplV2.updateAssocCou"{trunked}</code> */
	private static final String UPDATE_ASSOC_COUNT = "AssociationServiceImplV2.updateAssocCount";

	/** {@inheritDoc} */
	@Override
	public void update(NodeRef nodeRef, QName qName, List<NodeRef> toUpdateNodeRefs) {

		List<NodeRef> dbAssocNodeRefs = getTargetAssocs(nodeRef, qName);
		Set<NodeRef> assocNodeRefs = new HashSet<>();
		if (toUpdateNodeRefs != null) {
			assocNodeRefs.addAll(toUpdateNodeRefs);
		}
		boolean hasChanged = false;
		boolean cachedTargetsAreStale = false;

		try {
			TransactionalResourceHelper.incrementCount(UPDATE_ASSOC_COUNT);

			if (dbAssocNodeRefs != null) {
				// remove from db
				for (NodeRef assocRef : dbAssocNodeRefs) {
					if (!assocNodeRefs.contains(assocRef)) {
						try {
							hasChanged = true;
							if (!nodeService.hasAspect(assocRef, ContentModel.ASPECT_PENDING_DELETE)) {
								nodeService.removeAssociation(nodeRef, assocRef, qName);
							}
						} catch (InvalidNodeRefException e) {
							logger.error("Node already deleted:" + nodeRef + " " + qName);
						}
					}
				}
			}

			Set<NodeRef> toRemoveNodeRefs = new HashSet<>();

			// add nodes that are not in db
			if (assocNodeRefs != null) {
				for (NodeRef assocNodeRef : assocNodeRefs) {
					if (!nodeService.exists(assocNodeRef) || nodeService.hasAspect(assocNodeRef, ContentModel.ASPECT_PENDING_DELETE)) {
						toRemoveNodeRefs.add(assocNodeRef);
						hasChanged = true;
					} else if (dbAssocNodeRefs != null && !dbAssocNodeRefs.contains(assocNodeRef)) {
						hasChanged = true;
						cachedTargetsAreStale |= !tryCreateAssociation(nodeRef, assocNodeRef, qName);
					}
				}
			}

			if (hasChanged) {
				assocNodeRefs.removeAll(toRemoveNodeRefs);

				if (cachedTargetsAreStale) {
					removeCachedAssoc(nodeRef, qName);
				} else {
					assocsCache.put(new AssociationCacheRegion(nodeRef, qName), assocNodeRefs);
				}

				updateAssocIndex(nodeRef, qName, assocNodeRefs);
			}
		} finally {
			TransactionalResourceHelper.decrementCount(UPDATE_ASSOC_COUNT, false);
		}

	}

	/**
	 * <p>tryCreateAssociation.</p>
	 *
	 * Creates the association, tolerating the case where the cached targets say it is missing
	 * while the database already holds it. The removal side has always tolerated the mirror case,
	 * a target the cache outlived; without the same tolerance here a stale entry aborts the whole
	 * caller, which for a report association means losing the formulation that asked for it.
	 *
	 * @param nodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param assocNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param qName a {@link org.alfresco.service.namespace.QName} object
	 * @return false when the association was already there, so the cached targets cannot be trusted
	 */
	private boolean tryCreateAssociation(NodeRef nodeRef, NodeRef assocNodeRef, QName qName) {
		try {
			nodeService.createAssociation(nodeRef, assocNodeRef, qName);
			return true;
		} catch (AssociationExistsException e) {
			logger.warn("Association '" + qName + "' from '" + nodeRef + "' to '" + assocNodeRef
					+ "' already exists, the cached targets were out of date", e);
			return false;
		}
	}

	/** {@inheritDoc} */
	@Override
	public void update(NodeRef nodeRef, QName qName, NodeRef assocNodeRef) {
		update(nodeRef, qName, assocNodeRef != null ? Arrays.asList(assocNodeRef) : null);

	}

	/** {@inheritDoc} */
	@Override
	public List<NodeRef> getTargetAssocs(NodeRef nodeRef, QName qName) {
		Set<NodeRef> cachedSet = getFromCache(assocsCache, new AssociationCacheRegion(nodeRef, qName),
				() -> nodeService.getTargetAssocs(nodeRef, qName).stream().map(AssociationRef::getTargetRef).collect(Collectors.toSet()));

		return new ArrayList<>(cachedSet);

	}

	/** {@inheritDoc} */
	@Override
	public NodeRef getTargetAssoc(NodeRef nodeRef, QName qName) {
		List<NodeRef> assocRefs = getTargetAssocs(nodeRef, qName);
		return (assocRefs != null) && !assocRefs.isEmpty() ? assocRefs.get(0) : null;
	}

	/** {@inheritDoc} */
	@Override
	public NodeRef getChildAssoc(NodeRef nodeRef, QName qName) {
		List<NodeRef> assocRefs = getChildAssocsImpl(nodeRef, qName, null, null);
		return !assocRefs.isEmpty() ? assocRefs.get(0) : null;
	}

	/** {@inheritDoc} */
	@Override
	public List<NodeRef> getChildAssocs(NodeRef nodeRef, QName qName) {
		return getChildAssocs(nodeRef, qName, null);
	}

	/** {@inheritDoc} */
	@Override
	public List<NodeRef> getChildAssocs(NodeRef nodeRef, QName qName, QName childTypeQName) {
		return getChildAssocsImpl(nodeRef, qName, childTypeQName, null);
	}

	/** {@inheritDoc} */
	@Override
	public List<NodeRef> getChildAssocs(NodeRef listNodeRef, QName qName, QName childTypeQName, @Nullable Map<String, Boolean> sortMap) {
		return getChildAssocsImpl(listNodeRef, qName, childTypeQName, sortMap);
	}

	/**
	 * <p>getChildAssocsImpl.</p>
	 *
	 * @param nodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param qName a {@link org.alfresco.service.namespace.QName} object
	 * @param childType a {@link org.alfresco.service.namespace.QName} object
	 * @param sortProps a {@link java.util.Map} object
	 * @return a {@link java.util.List} object
	 */
	private @Nonnull List<NodeRef> getChildAssocsImpl(final NodeRef nodeRef, final QName qName, final QName childType,
			final Map<String, Boolean> sortProps) {

		//Faster that in alfresco Search ?
		if ((childType != null) && (sortProps != null) && !sortProps.isEmpty() && !isDefaultSort(sortProps)) {
			// No cache if specific sort
			return dbChildAssocSearch(nodeRef, childType, sortProps);
		}

		//Common sort returning from search
		ChildAssocCacheEntry cachedAssocs = getChildAssocsByType(nodeRef, qName);

		return cachedAssocs.get(childType);
	}

	/** {@inheritDoc} */
	@Override
	public ChildAssocCacheEntry getChildAssocsByType(final NodeRef nodeRef, final QName qName) {
		return getFromCache(childsAssocsCache, new AssociationCacheRegion(nodeRef, qName), () -> {
			List<ChildAssociationRef> allAssocs = nodeService.getChildAssocs(nodeRef, qName, RegexQNamePattern.MATCH_ALL, true);

			ChildAssocCacheEntry childAssocCacheEntry = new ChildAssocCacheEntry(allAssocs.size());

			for (ChildAssociationRef assocRef : allAssocs) {
				NodeRef childRef = assocRef.getChildRef();
				if (nodeService.exists(childRef)) {
					QName type = nodeService.getType(childRef);
					childAssocCacheEntry.add(childRef, type);
				}
			}

			childAssocCacheEntry.sort(commonDataListSort);
			return childAssocCacheEntry;

		});
	}

	/**
	 * <p>isDefaultSort.</p>
	 *
	 * @param sortProps a {@link java.util.Map} object
	 * @return a boolean
	 */
	private boolean isDefaultSort(Map<String, Boolean> sortProps) {
		return (sortProps != null) && (sortProps.get("@bcpg:sort") != null) && sortProps.get("@bcpg:sort") && (sortProps.get("@cm:created") != null)
				&& sortProps.get("@cm:created");
	}

	/**
	 * <p>dbChildAssocSearch.</p>
	 *
	 * @param nodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param childType a {@link org.alfresco.service.namespace.QName} object
	 * @param sortProps a {@link java.util.Map} object
	 * @return a {@link java.util.List} object
	 */
	private List<NodeRef> dbChildAssocSearch(final NodeRef nodeRef, final QName childType, Map<String, Boolean> sortProps) {

		List<NodeRef> ret = new ArrayList<>();
		QName sortFieldQName = null;
		String sortDirection = null;
		String createSortDirection = "ASC";

		StoreRef storeRef = StoreRef.STORE_REF_WORKSPACE_SPACESSTORE;
		if (AuthenticationUtil.isMtEnabled()) {
			storeRef = tenantService.getName(storeRef);
		}

		int count = 0;
		for (Map.Entry<String, Boolean> entry : sortProps.entrySet()) {
			if ("cm:created".equals(entry.getKey().replace("@", ""))
					|| ("{http://www.alfresco.org/model/content/1.0}created").equals(entry.getKey().replace("@", ""))) {
				createSortDirection = Boolean.TRUE.equals(entry.getValue()) ? "ASC" : "DESC";
			} else {
				if (count > 0) {
					logger.warn("Only one sort dir is allowed in getChildAssocsImplV2");
					break;
				}

				if (entry.getKey().indexOf(QName.NAMESPACE_BEGIN) != -1) {
					sortFieldQName = QName.createQName(entry.getKey().replace("@", ""));
				} else {
					sortFieldQName = QName.createQName(entry.getKey().replace("@", ""), namespaceService);
				}
				sortDirection = Boolean.TRUE.equals(entry.getValue()) ? "ASC" : "DESC";
				count++;
			}
		}

		String sql = "select alf_node.uuid, alf_node.audit_created from alf_node ";

		String sortOrderSql = " order by alf_node.audit_created " + createSortDirection;

		if ((sortFieldQName != null) && (sortDirection != null)) {
			DataTypeDefinition dateType = entityDictionaryService.getProperty(sortFieldQName).getDataType();
			String fieldType = "string_value";
			sortOrderSql = " group by alf_node.uuid";
			if (DataTypeDefinition.INT.equals(dateType.getName()) || DataTypeDefinition.LONG.equals(dateType.getName())) {
				fieldType = "long_value";
			} else if (DataTypeDefinition.DOUBLE.equals(dateType.getName())) {
				fieldType = "double_value";
			} else if (DataTypeDefinition.FLOAT.equals(dateType.getName())) {
				fieldType = "float_value";
			} else if (DataTypeDefinition.BOOLEAN.equals(dateType.getName())) {
				fieldType = "boolean_value";
			}

			sql = "select alf_node.uuid, alf_node_properties." + fieldType + ", alf_node.audit_created " + "from alf_node "
					+ "left join alf_node_properties " + "on (alf_node_properties.node_id = alf_node.id "
					+ "and alf_node_properties.qname_id=(select id from alf_qname " + "where ns_id=(select id from alf_namespace where uri='"
					+ sortFieldQName.getNamespaceURI() + "') " + "and local_name='" + sortFieldQName.getLocalName() + "') ";

			if (DataTypeDefinition.MLTEXT.equals(dateType.getName())) {

				sql += "and alf_node_properties.locale_id in (select id from alf_locale where locale_str like '"
						+ MLTextHelper.localeKey(I18NUtil.getContentLocale()) + "%' ) ";
			}

			sql += ") ";

			sortOrderSql += " order by alf_node_properties." + fieldType + " " + sortDirection + ", alf_node.audit_created " + createSortDirection;

		}

		sql += "where alf_node.store_id=(select id from alf_store where protocol='" + storeRef.getProtocol() + "' and identifier='"
				+ storeRef.getIdentifier() + "') " + "and alf_node.type_qname_id=(select id from alf_qname "
				+ "where ns_id=(select id from alf_namespace where uri='" + childType.getNamespaceURI() + "') " + "and local_name='"
				+ childType.getLocalName() + "') " + "and id in (select child_node_id from alf_child_assoc where "
				+ "parent_node_id = (select id from alf_node where uuid='" + nodeRef.getId() + "'"
				+ " and store_id=(select id from alf_store where protocol='" + storeRef.getProtocol() + "'" + " and identifier='"
				+ storeRef.getIdentifier() + "') )) ";

		sql += sortOrderSql;

		if (logger.isTraceEnabled()) {
			logger.trace("Searching with: " + sql);
		}
		try (Connection con = dataSource.getConnection()) {

			try (PreparedStatement statement = con.prepareStatement(sql)) {
				try (java.sql.ResultSet res = statement.executeQuery()) {
					while (res.next()) {
						NodeRef tmp = new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, res.getString("uuid"));
						if (nodeService.exists(nodeRef)) {
							ret.add(tmp);
						}
					}
				}
			}
		} catch (SQLException e) {
			logger.error("Error running : " + sql, e);
			throw new BeCPGException(e.getMessage(), e);
		}

		return ret;

	}

	/** {@inheritDoc} */
	@Override
	public List<NodeRef> getSourcesAssocs(NodeRef nodeRef) {
		return getSourcesAssocs(nodeRef, null);
	}

	/** {@inheritDoc} */
	@Override
	public List<NodeRef> getSourcesAssocs(NodeRef nodeRef, QName qName) {
		return getSourcesAssocs(nodeRef, qName, false);
	}

	/** {@inheritDoc} */
	@Override
	public List<NodeRef> getSourcesAssocs(NodeRef nodeRef, QName qName, Boolean includeVersions) {
		return getSourcesAssocs(nodeRef, qName, includeVersions, null, null);
	}

	/** {@inheritDoc} */
	@Override
	public List<NodeRef> getSourcesAssocs(NodeRef nodeRef, QName qName, Boolean includeVersions, Integer maxResults, Integer offset) {
		return getSourcesAssocs(nodeRef, qName, includeVersions, maxResults, offset, false);
	}

	/** {@inheritDoc} */
	@Override
	public List<NodeRef> getSourcesAssocs(NodeRef nodeRef, QName qName, Boolean includeVersions, Integer maxResults, Integer offset,
			boolean checkPermissions) {
		Map<String, Object> params = new HashMap<>();
		if (qName == null) {
			params.put("qNameId", null);
		} else {
			Pair<Long, QName> qNamePair = qnameDAO.getQName(qName);
			if (qNamePair == null) {
				return new ArrayList<>();
			}
			params.put("qNameId", qNamePair.getFirst());
		}
		params.put("includeVersions", includeVersions != null && includeVersions.booleanValue());

		// The store has to be qualified for the tenant, exactly like the node below: the
		// query filters on it, so mixing a tenant node with the default store discards
		// every row and the caller sees no source association at all.
		StoreRef storeRef = StoreRef.STORE_REF_WORKSPACE_SPACESSTORE;
		if (AuthenticationUtil.isMtEnabled()) {
			storeRef = tenantService.getName(storeRef);
		}
		params.put("workspaceSpacesStoreId", nodeDAO.getStore(storeRef).getFirst());

		Pair<Long, NodeRef> nodePair = nodeDAO.getNodePair(tenantService.getName(nodeRef));
		params.put("targetId", nodePair.getFirst());
		Pair<Long, QName> aspectCompositeVersion = qnameDAO.getQName(BeCPGModel.ASPECT_COMPOSITE_VERSION);
		Long aspectQNameId = (aspectCompositeVersion != null) ? aspectCompositeVersion.getFirst() : -1;
		params.put("compositeVersionId", aspectQNameId);

		Set<String> authorisations = AuthenticationUtil.runAs(() -> permissionService.getAuthorisations(),
				AuthenticationUtil.getFullyAuthenticatedUser());

		Predicate<Node> permissionChecker = item -> canCurrentUserRead(item.getAclId(), authorisations);
		return queryItems("alfresco.node.select_SourcesAssocs", params, maxResults, offset, checkPermissions, permissionChecker).stream()
				.map(Node::getNodeRef).map(n -> tenantService.getBaseName(n)).toList();
	}

	/**
	 * <p>queryItems.</p>
	 *
	 * @param template a {@link java.lang.String} object
	 * @param params a {@link java.util.Map} object
	 * @param maxResults a {@link java.lang.Integer} object
	 * @param offset a {@link java.lang.Integer} object
	 * @param checkPermissions a boolean
	 * @param permissionChecker a {@link java.util.function.Predicate} object
	 * @param <T> a T class
	 * @return a {@link java.util.List} object
	 */
	private <T> List<T> queryItems(String template, Map<String, Object> params, Integer maxResults, Integer offset, boolean checkPermissions,
			Predicate<T> permissionChecker) {
		List<T> foundNodes = new ArrayList<>();
		if (checkPermissions) {
			Set<String> authorisations = AuthenticationUtil.runAs(() -> permissionService.getAuthorisations(),
					AuthenticationUtil.getFullyAuthenticatedUser());
			boolean isSystemReading = AuthenticationUtil.runAs(AuthenticationUtil::isRunAsUserTheSystemUser,
					AuthenticationUtil.getFullyAuthenticatedUser());
			boolean isAdminReading = AuthenticationUtil.runAs(() -> authorisations.contains(AuthenticationUtil.getAdminRoleName()),
					AuthenticationUtil.getFullyAuthenticatedUser());
			if (maxResults == null || maxResults == -1 || maxResults == Integer.MAX_VALUE) {
				maxResults = Integer.MAX_VALUE;
			}
			int batchStart = 0;
			int batchSize = 1000;
			params.put(OFFSET_PARAM, batchStart);
			params.put(MAXRESULTS_PARAM, batchSize);
			int offsetCount = 0;
			while (foundNodes.size() < maxResults) {
				params.put(OFFSET_PARAM, batchStart);
				List<T> nextResults = sqlSessionTemplate.selectList(template, params);
				for (T node : nextResults) {
					if (foundNodes.size() >= maxResults) {
						break;
					}
					if (isSystemReading || isAdminReading || permissionChecker.test(node)) {
						if (offset != null && offsetCount < offset) {
							offsetCount++;
						} else {
							foundNodes.add(node);
						}
					}
				}
				if (foundNodes.size() >= maxResults || nextResults.size() < batchSize) {
					break;
				} else {
					batchStart += batchSize;
				}
			}
			return foundNodes;
		}
		params.put(OFFSET_PARAM, offset);
		params.put(MAXRESULTS_PARAM, maxResults);
		foundNodes = sqlSessionTemplate.selectList(template, params);
		return foundNodes;
	}

	/**
	 * Checks if the current user has read permissions for the given ACL ID.
	 *
	 * @param aclId the ACL ID to check
	 * @param authorities the user's authorities
	 * @return true if the user can read, false otherwise
	 */
	protected boolean canCurrentUserRead(Long aclId, Set<String> authorities) {
		Set<String> aclReadersDenied = permissionService.getReadersDenied(aclId);
		for (String auth : aclReadersDenied) {
			if (authorities.contains(auth)) {
				return false;
			}
		}
		Set<String> aclReaders = permissionService.getReaders(aclId);
		for (String auth : aclReaders) {
			if (authorities.contains(auth)) {
				return true;
			}
		}
		return false;
	}

	/** {@inheritDoc} */
	@Override
	public List<EntitySourceAssoc> getEntitySourceAssocs(List<NodeRef> nodeRefs, QName assocQName, QName listTypeQname, boolean isOrOperator,
			List<AssociationCriteriaFilter> criteriaFilters) {
		return getEntitySourceAssocs(nodeRefs, assocQName, listTypeQname, isOrOperator, criteriaFilters, null);
	}

	/** {@inheritDoc} */
	@Override
	public List<EntitySourceAssoc> getEntitySourceAssocs(List<NodeRef> nodeRefs, QName assocQName, QName listTypeQname, boolean isOrOperator,
			List<AssociationCriteriaFilter> criteriaFilters, PagingRequest pagingRequest) {
		return getEntitySourceAssocs(nodeRefs, assocQName, listTypeQname, isOrOperator, criteriaFilters, pagingRequest, false);
	}

	/** {@inheritDoc} */
	@Override
	public List<EntitySourceAssoc> getEntitySourceAssocs(List<NodeRef> nodeRefs, QName assocTypeQName, QName listTypeQname, boolean isOrOperator,
			List<AssociationCriteriaFilter> criteriaFilters, PagingRequest pagingRequest, boolean checkPermissions) {
		List<EntitySourceAssoc> ret = null;

		StopWatch watch = null;
		if (logger.isDebugEnabled()) {
			watch = new StopWatch();
			watch.start();
		}

		if ((nodeRefs != null) && !nodeRefs.isEmpty()) {

			boolean isAnd = !isOrOperator && (nodeRefs.size() > 1);

			if (logger.isDebugEnabled()) {
				logger.debug("getEntitySourceAssocs");
				logger.debug(" - assocTypeQName : " + assocTypeQName);
				logger.debug(" - listTypeQname : " + listTypeQname);
				logger.debug(" - isOrOperator : " + isOrOperator);
				logger.debug(" - criteriaFilters : " + criteriaFilters);
			}

			if (isAnd) {
				for (NodeRef nodeRef : nodeRefs) {
					if (ret == null) {
						ret = internalEntitySourceAssocs(Arrays.asList(nodeRef), assocTypeQName, listTypeQname, criteriaFilters, pagingRequest,
								checkPermissions);
					} else {
						List<EntitySourceAssoc> tmp = internalEntitySourceAssocs(Arrays.asList(nodeRef), assocTypeQName, listTypeQname,
								criteriaFilters, pagingRequest, checkPermissions);

						for (Iterator<EntitySourceAssoc> iterator = ret.iterator(); iterator.hasNext();) {
							EntitySourceAssoc entitySourceAssoc = iterator.next();
							boolean remove = true;
							for (EntitySourceAssoc toAdd : tmp) {
								if (toAdd.getEntityNodeRef().equals(entitySourceAssoc.getEntityNodeRef())) {
									remove = false;
								}
							}
							if (remove) {
								iterator.remove();
							}
						}

					}
				}

			} else {
				ret = internalEntitySourceAssocs(nodeRefs, assocTypeQName, listTypeQname, criteriaFilters, pagingRequest, checkPermissions);
			}

		}

		if (logger.isDebugEnabled() && (watch != null)) {
			watch.stop();
			logger.debug("getEntitySourceAssocs  takes " + watch.getTotalTimeSeconds() + " seconds - size: " + (ret != null ? ret.size() : 0));
		}

		return ret;
	}

	/**
	 * <p>internalEntitySourceAssocs.</p>
	 *
	 * @param nodeRefs a {@link java.util.List} object
	 * @param assocTypeQName a {@link org.alfresco.service.namespace.QName} object
	 * @param listTypeQname a {@link org.alfresco.service.namespace.QName} object
	 * @param criteriaFilters a {@link java.util.List} object
	 * @param pagingRequest a {@link org.alfresco.query.PagingRequest} object
	 * @param checkPermissions a boolean
	 * @return a {@link java.util.List} object
	 */
	private List<EntitySourceAssoc> internalEntitySourceAssocs(List<NodeRef> nodeRefs, QName assocTypeQName, QName listTypeQname,
			List<AssociationCriteriaFilter> criteriaFilters, PagingRequest pagingRequest, boolean checkPermissions) {
		List<EntitySourceAssoc> ret = new ArrayList<>();

		if ((nodeRefs != null) && !nodeRefs.isEmpty()) {
			if (nodeRefs.size() <= 64 || pagingRequest != null) {
				return internalEntitySourceAssocsChunk(nodeRefs, assocTypeQName, listTypeQname, criteriaFilters, pagingRequest, checkPermissions);
			} else {
				int chunkSize = 64;
				for (int i = 0; i < nodeRefs.size(); i += chunkSize) {
					List<NodeRef> chunk = nodeRefs.subList(i, Math.min(i + chunkSize, nodeRefs.size()));
					List<EntitySourceAssoc> chunkResults = internalEntitySourceAssocsChunk(chunk, assocTypeQName, listTypeQname, criteriaFilters, null, checkPermissions);
					ret.addAll(chunkResults);
				}
			}
		}
		return ret;
	}

	private List<EntitySourceAssoc> internalEntitySourceAssocsChunk(List<NodeRef> nodeRefs, QName assocTypeQName, QName listTypeQname,
			List<AssociationCriteriaFilter> criteriaFilters, PagingRequest pagingRequest, boolean checkPermissions) {
		List<EntitySourceAssoc> ret = new ArrayList<>();

		if ((nodeRefs != null) && !nodeRefs.isEmpty()) {
			Map<String, Object> params = buildQueryParameters(nodeRefs, assocTypeQName, listTypeQname);

			if (params.isEmpty()) {
				if (logger.isDebugEnabled()) {
					logger.debug("Params are empty");
				}
				return ret;
			}

			if (criteriaFilters != null && !criteriaFilters.isEmpty()) {
				Map<String, Object> filterMap = buildCriteriaFilterMap(criteriaFilters);
				params.putAll(filterMap);
			}

			Predicate<Map<String, Object>> permissionChecker = item -> {
				NodeRef entityNodeRef = new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, (String) item.get("entity"));
				return AuthenticationUtil.runAs(() -> permissionService.hasReadPermission(entityNodeRef) == AccessStatus.ALLOWED,
						AuthenticationUtil.getFullyAuthenticatedUser());
			};

			Integer maxResults = pagingRequest == null ? null : pagingRequest.getMaxItems();
			Integer offset = pagingRequest == null ? null : pagingRequest.getSkipCount();

			List<Map<String, Object>> results = queryItems("alfresco.node.select_EntitySourceAssocs", params, maxResults, offset, checkPermissions,
					permissionChecker);

			for (Map<String, Object> res : results) {
				NodeRef entityNodeRef = new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, (String) res.get("entity"));
				NodeRef sourceNodeRef = new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, (String) res.get("targetNode"));
				NodeRef dataListItemNodeRef = new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, (String) res.get("dataListItem"));

				if ((boolean) params.get(IS_ENTITY)) {
					entityNodeRef = dataListItemNodeRef;
				} else if (listTypeQname == null) {
					Pair<Long, QName> entityType = qnameDAO.getQName((Long) res.get(DATA_LIST_ITEM_TYPE));
					if (!entityDictionaryService.isSubClass(entityType.getSecond(), BeCPGModel.TYPE_ENTITYLIST_ITEM)) {
						entityNodeRef = dataListItemNodeRef;
					}
				}
				ret.add(new EntitySourceAssoc(entityNodeRef, dataListItemNodeRef, sourceNodeRef));
			}
		}
		return ret;
	}

	/**
	 * <p>buildQueryParameters.</p>
	 *
	 * @param nodeRefs a {@link java.util.List} object
	 * @param assocTypeQName a {@link org.alfresco.service.namespace.QName} object
	 * @param listTypeQname a {@link org.alfresco.service.namespace.QName} object
	 * @return a {@link java.util.Map} object
	 */
	private Map<String, Object> buildQueryParameters(List<NodeRef> nodeRefs, QName assocTypeQName, QName listTypeQname) {
		Map<String, Object> queryParams = new HashMap<>();
		List<Long> nodeIds = new ArrayList<>();

		for (NodeRef nodeRef : nodeRefs) {
			Pair<Long, NodeRef> nodePair = nodeDAO.getNodePair(tenantService.getName(nodeRef));
			if (nodePair != null) {
				nodeIds.add(nodePair.getFirst());
			}
		}

		if (!nodeIds.isEmpty()) {
			int originalSize = nodeIds.size();
			int targetSize = 1;
			while (targetSize < originalSize) {
				targetSize *= 2;
			}
			Long lastId = nodeIds.get(originalSize - 1);
			while (nodeIds.size() < targetSize) {
				nodeIds.add(lastId);
			}
		}
		queryParams.put("nodeIds", nodeIds);

		Long typeQNameId = null;
		if (assocTypeQName != null) {
			Pair<Long, QName> typeQNamePair = qnameDAO.getQName(assocTypeQName);
			if (typeQNamePair != null) {
				typeQNameId = typeQNamePair.getFirst();
			} else {
				return Collections.emptyMap(); // No QName found, return empty map
			}
		}
		queryParams.put(TYPE_Q_NAME_ID, typeQNameId);

		Pair<Long, QName> aspectCompositeVersion = qnameDAO.getQName(BeCPGModel.ASPECT_COMPOSITE_VERSION);
		Long aspectQNameId = (aspectCompositeVersion != null) ? aspectCompositeVersion.getFirst() : -1;
		queryParams.put(ASPECT_Q_NAME_ID, aspectQNameId);

		if (listTypeQname == null) {
			AssociationDefinition assocDef = entityDictionaryService.getAssociation(assocTypeQName);
			if (assocDef != null && assocDef.getSourceClass() != null && !assocDef.getSourceClass().isAspect()) {
				listTypeQname = assocDef.getSourceClass().getName();
			}
		}
		queryParams.put(LIST_TYPE_Q_NAME, listTypeQname);

		boolean isEntity = (listTypeQname != null) && !entityDictionaryService.isSubClass(listTypeQname, BeCPGModel.TYPE_ENTITYLIST_ITEM);
		queryParams.put(IS_ENTITY, isEntity);

		List<Long> typeQNameIds = new ArrayList<>();
		if (listTypeQname != null) {
			Pair<Long, QName> typeQNamePair = qnameDAO.getQName(listTypeQname);
			if (typeQNamePair != null) {
				typeQNameIds.add(typeQNamePair.getFirst());
			} else {
				return Collections.emptyMap();
			}

			if (isEntity) {
				for (QName listSubTypeQname : entityDictionaryService.getSubTypes(listTypeQname)) {
					if (listTypeQname.equals(listSubTypeQname)) {
						typeQNamePair = qnameDAO.getQName(listSubTypeQname);
						if (typeQNamePair != null) {
							typeQNameIds.add(typeQNamePair.getFirst());
						}
					}
				}
			}
		}
		queryParams.put(TYPE_Q_NAME_IDS, typeQNameIds);

		StoreRef storeRef = StoreRef.STORE_REF_WORKSPACE_SPACESSTORE;
		if (AuthenticationUtil.isMtEnabled()) {
			storeRef = tenantService.getName(storeRef);
		}
		queryParams.put(STORE_REF, storeRef);

		return queryParams;
	}

	/**
	 * <p>buildCriteriaFilterMap.</p>
	 *
	 * @param criteriaFilters a {@link java.util.List} object
	 * @return a {@link java.util.Map} object
	 */
	private Map<String, Object> buildCriteriaFilterMap(List<AssociationCriteriaFilter> criteriaFilters) {
		Map<String, Object> filterMap = new HashMap<>();
		List<Map<String, Object>> processedFilters = new ArrayList<>();
		List<Map<String, Object>> auditFilters = new ArrayList<>();

		int index = 0;
		
		Map<Integer, Map<String, Object>> excludePropMap = new HashMap<>();
		
		for (AssociationCriteriaFilter criteriaFilter : criteriaFilters) {
			if (criteriaFilter.hasValue()) {
				Map<String, Object> filterEntry = new HashMap<>();
				filterEntry.put(INDEX, index);
				filterEntry.put(ENTITY_FILTER, criteriaFilter.isEntityFilter());
				filterEntry.put(DATE_RANGE, criteriaFilter.isDateRange());
				filterEntry.put(MODE, criteriaFilter.getMode().toString());
				QName criteriaAttribute = criteriaFilter.getAttributeQname();
				String fieldName = DBQuery.getFieldName(entityDictionaryService, criteriaAttribute, true);
				if (criteriaFilter.getFromRange() != null) {
					filterEntry.put(FROM_RANGE, criteriaFilter.getFromRange());
				}
				if (criteriaFilter.getToRange() != null) {
					filterEntry.put(TO_RANGE, criteriaFilter.getToRange());
				}
				Pair<Long, QName> qNameIdPair = qnameDAO.getQName(criteriaAttribute);
				if (qNameIdPair != null) {
					Long qNameId = qNameIdPair.getFirst();
					if (qNameId != null && fieldName != null) {
						filterEntry.put(Q_NAME_ID, qNameId);
						filterEntry.put(FIELD_NAME, fieldName);
						if (criteriaFilter.getValue() != null) {
							String[] values = criteriaFilter.getValue().split(",");
							List<Object> filterValues = formatFilterValues(fieldName, values);
							filterEntry.put(FILTER_VALUES, filterValues);
							if (AssociationCriteriaFilterMode.NOT_EQUALS.equals(criteriaFilter.getMode()) && !isAuditProperty(fieldName)) {
								Map<String, Object> exludeFilterMap = new HashMap<>();
								exludeFilterMap.put(FIELD_NAME, fieldName);
								exludeFilterMap.put(FILTER_VALUES, filterValues);
								excludePropMap.put(index, exludeFilterMap);
							}
						}
						if (isAuditProperty(fieldName)) {
							auditFilters.add(filterEntry);
						} else {
							processedFilters.add(filterEntry);
						}
						index++;
					}
				}
			} else if (criteriaFilter.getEntityType() != null && !criteriaFilter.getEntityType().isEmpty()) {
				try {
					QName typeQName = QName.createQName(criteriaFilter.getEntityType(), namespaceService);
					Pair<Long, QName> qNamePair = qnameDAO.getQName(typeQName);
					if (qNamePair != null) {
						filterMap.put("entityType", qNamePair.getFirst());
					}
				} catch (Exception e) {
					logger.error("Error resolving entityType: " + criteriaFilter.getEntityType(), e);
				}
			}
		}

		filterMap.put(CRITERIA_FILTERS, processedFilters);
		filterMap.put("auditFilters", auditFilters);
		filterMap.put(EXCLUDE_PROP_MAP, excludePropMap);
		return filterMap;
	}

	/**
	 * Formats equality filter values to match the property column type.
	 *
	 * @param fieldName the persisted field name
	 * @param values the raw filter values
	 * @return the typed filter values
	 */
	private List<Object> formatFilterValues(String fieldName, String[] values) {
		List<Object> filterValues = new ArrayList<>(values.length);
		for (String value : values) {
			filterValues.add(formatFilterValue(fieldName, value));
		}
		return filterValues;
	}

	/**
	 * Formats an equality filter value to match the property column type.
	 *
	 * @param fieldName the persisted field name
	 * @param value the raw filter value
	 * @return the typed filter value
	 */
	private Object formatFilterValue(String fieldName, String value) {
		String trimmedValue = value.trim();
		return switch (fieldName) {
		case "long_value" -> Long.valueOf(trimmedValue);
		case "float_value", "double_value" -> Double.valueOf(trimmedValue);
		case "boolean_value" -> parseBooleanFilterValue(trimmedValue);
		default -> trimmedValue;
		};
	}

	/**
	 * Parses a boolean filter value.
	 *
	 * @param value the raw boolean value
	 * @return the parsed boolean
	 */
	private Boolean parseBooleanFilterValue(String value) {
		if (Boolean.TRUE.toString().equalsIgnoreCase(value)) {
			return Boolean.TRUE;
		}
		if (Boolean.FALSE.toString().equalsIgnoreCase(value)) {
			return Boolean.FALSE;
		}
		throw new BeCPGException("Invalid boolean filter value: " + value);
	}
	
	/**
	 * <p>isAuditProperty.</p>
	 *
	 * @param fieldName a {@link java.lang.String} object
	 * @return a boolean
	 */
	private boolean isAuditProperty(String fieldName) {
		return "audit_created".equals(fieldName) || "audit_modified".equals(fieldName) || "audit_creator".equals(fieldName)
				|| "audit_modifier".equals(fieldName);
	}

	/** {@inheritDoc} */
	@Override
	public void doInit() {
		policyComponent.bindAssociationBehaviour(NodeServicePolicies.OnDeleteAssociationPolicy.QNAME, ContentModel.TYPE_CMOBJECT,
				new JavaBehaviour(this, "onDeleteAssociation"));
		policyComponent.bindAssociationBehaviour(NodeServicePolicies.OnCreateAssociationPolicy.QNAME, ContentModel.TYPE_CMOBJECT,
				new JavaBehaviour(this, "onCreateAssociation"));

		policyComponent.bindAssociationBehaviour(NodeServicePolicies.OnDeleteAssociationPolicy.QNAME, ContentModel.TYPE_AUTHORITY,
				new JavaBehaviour(this, "onDeleteAssociation"));
		policyComponent.bindAssociationBehaviour(NodeServicePolicies.OnCreateAssociationPolicy.QNAME, ContentModel.TYPE_AUTHORITY,
				new JavaBehaviour(this, "onCreateAssociation"));

		policyComponent.bindAssociationBehaviour(NodeServicePolicies.OnCreateChildAssociationPolicy.QNAME, ContentModel.TYPE_AUTHORITY,
				new JavaBehaviour(this, "onCreateChildAssociation"));
		policyComponent.bindAssociationBehaviour(NodeServicePolicies.OnDeleteChildAssociationPolicy.QNAME, ContentModel.TYPE_AUTHORITY,
				new JavaBehaviour(this, "onDeleteChildAssociation"));

		policyComponent.bindAssociationBehaviour(NodeServicePolicies.OnCreateChildAssociationPolicy.QNAME, ContentModel.TYPE_CMOBJECT,
				new JavaBehaviour(this, "onCreateChildAssociation"));

		policyComponent.bindAssociationBehaviour(NodeServicePolicies.OnDeleteChildAssociationPolicy.QNAME, ContentModel.TYPE_CMOBJECT,
				new JavaBehaviour(this, "onDeleteChildAssociation"));

		policyComponent.bindClassBehaviour(NodeServicePolicies.OnDeleteNodePolicy.QNAME, ContentModel.TYPE_CMOBJECT,
				new JavaBehaviour(this, "onDeleteNode"));
		policyComponent.bindClassBehaviour(NodeServicePolicies.OnDeleteNodePolicy.QNAME, ContentModel.TYPE_AUTHORITY,
				new JavaBehaviour(this, "onDeleteNode"));

		policyComponent.bindClassBehaviour(NodeServicePolicies.OnRestoreNodePolicy.QNAME, ContentModel.TYPE_CMOBJECT,
				new JavaBehaviour(this, "onRestoreNode"));
		policyComponent.bindClassBehaviour(NodeServicePolicies.OnRestoreNodePolicy.QNAME, ContentModel.TYPE_AUTHORITY,
				new JavaBehaviour(this, "onRestoreNode"));

		policyComponent.bindClassBehaviour(CheckOutCheckInServicePolicies.OnCheckIn.QNAME, ContentModel.TYPE_CMOBJECT,
				new JavaBehaviour(this, "onCheckIn"));
		policyComponent.bindClassBehaviour(CheckOutCheckInServicePolicies.OnCheckIn.QNAME, ContentModel.TYPE_AUTHORITY,
				new JavaBehaviour(this, "onCheckIn"));

		policyComponent.bindClassBehaviour(NodeServicePolicies.OnUpdatePropertiesPolicy.QNAME, BeCPGModel.ASPECT_SORTABLE_LIST,
				new JavaBehaviour(this, "onUpdateProperties"));

		super.disableOnCopyBehaviour(BeCPGModel.TYPE_ENTITYLIST_ITEM);

	}

	/** {@inheritDoc} */
	@Override
	public void onCopyComplete(QName classRef, NodeRef sourceNodeRef, NodeRef destinationRef, boolean copyToNewNode, Map<NodeRef, NodeRef> copyMap) {

		NodeRef listNodeRef = nodeService.getPrimaryParent(destinationRef).getParentRef();

		removeChildCachedAssoc(listNodeRef, ContentModel.ASSOC_CONTAINS);

		NodeRef listContainerNodeRef = nodeService.getPrimaryParent(listNodeRef).getParentRef();

		removeChildCachedAssoc(listContainerNodeRef, ContentModel.ASSOC_CONTAINS);

		super.onCopyComplete(classRef, sourceNodeRef, destinationRef, copyToNewNode, copyMap);
	}

	/** {@inheritDoc} */
	@Override
	public void onDeleteAssociation(AssociationRef associationRef) {
		if (TransactionalResourceHelper.getCount(UPDATE_ASSOC_COUNT) == 0) {
			if (!ignoredAssocs.contains(associationRef.getTypeQName())
					&& !ignoredStoreRefs.contains(tenantService.getBaseName(associationRef.getSourceRef().getStoreRef()))) {
				removeCachedAssoc(associationRef.getSourceRef(), associationRef.getTypeQName());
			}
		}
		removeFromAssocIndex(associationRef);
	}

	/** {@inheritDoc} */
	@Override
	public void onCreateAssociation(AssociationRef associationRef) {
		if (TransactionalResourceHelper.getCount(UPDATE_ASSOC_COUNT) == 0) {
			if (!ignoredAssocs.contains(associationRef.getTypeQName())
					&& !ignoredStoreRefs.contains(tenantService.getBaseName(associationRef.getSourceRef().getStoreRef()))) {
				removeCachedAssoc(associationRef.getSourceRef(), associationRef.getTypeQName());
			}
		}
		addToAssocIndex(associationRef);
	}

	/**
	 * Writes the targets of an association into its mirror property, when behaviours are disabled on the node (the
	 * association policies do it otherwise).
	 *
	 * @deprecated since 26.3.0: the mirror properties {@code <association>AssocIndex} only let Solr search an association as a property. On OpenSearch, becpg-search-indexer indexes the associations themselves as keyword fields, searched through {@code AssociationAwareDictionaryServiceFactory}; the mechanism stays active as long as Solr is supported and goes away with it.
	 */
	@Deprecated(since = "26.3.0", forRemoval = true)
	private void updateAssocIndex(NodeRef nodeRef, QName qName, Collection<NodeRef> assocNodeRefs) {
		QName indexQName = entityDictionaryService.getAssocIndexQName(qName);
		if (indexQName != null) {
			QName typeQName = nodeService.getType(nodeRef);
			if (!policyBehaviourFilter.isEnabled(nodeRef) || !policyBehaviourFilter.isEnabled(nodeRef, typeQName)) {
				nodeService.setProperty(nodeRef, indexQName, new ArrayList<>(assocNodeRefs));
			}
		}
	}

	/**
	 * Removes the target of a deleted association from its mirror property.
	 *
	 * @deprecated since 26.3.0: the mirror properties {@code <association>AssocIndex} only let Solr search an association as a property. On OpenSearch, becpg-search-indexer indexes the associations themselves as keyword fields, searched through {@code AssociationAwareDictionaryServiceFactory}; the mechanism stays active as long as Solr is supported and goes away with it.
	 */
	@Deprecated(since = "26.3.0", forRemoval = true)
	@SuppressWarnings("unchecked")
	private void removeFromAssocIndex(AssociationRef associationRef) {
		QName indexQName = entityDictionaryService.getAssocIndexQName(associationRef.getTypeQName());
		if (indexQName != null) {
			ArrayList<NodeRef> values = (ArrayList<NodeRef>) nodeService.getProperty(associationRef.getSourceRef(), indexQName);
			if (values != null) {
				values.remove(associationRef.getTargetRef());
				nodeService.setProperty(associationRef.getSourceRef(), indexQName, values);
			}
		}
	}

	/**
	 * Adds the target of a created association to its mirror property.
	 *
	 * @deprecated since 26.3.0: the mirror properties {@code <association>AssocIndex} only let Solr search an association as a property. On OpenSearch, becpg-search-indexer indexes the associations themselves as keyword fields, searched through {@code AssociationAwareDictionaryServiceFactory}; the mechanism stays active as long as Solr is supported and goes away with it.
	 */
	@Deprecated(since = "26.3.0", forRemoval = true)
	@SuppressWarnings("unchecked")
	private void addToAssocIndex(AssociationRef associationRef) {
		QName indexQName = entityDictionaryService.getAssocIndexQName(associationRef.getTypeQName());
		if (indexQName != null) {
			ArrayList<NodeRef> values = (ArrayList<NodeRef>) nodeService.getProperty(associationRef.getSourceRef(), indexQName);
			if (values == null) {
				values = new ArrayList<>();
			}
			values.add(associationRef.getTargetRef());
			nodeService.setProperty(associationRef.getSourceRef(), indexQName, values);
		}
	}

	/** {@inheritDoc} */
	@Override
	public void onRestoreNode(ChildAssociationRef associationRef) {
		removeChildCachedAssoc(associationRef.getParentRef(), associationRef.getTypeQName());

	}

	/** {@inheritDoc} */
	@Override
	public void onDeleteChildAssociation(ChildAssociationRef associationRef) {
		removeChildCachedAssoc(associationRef.getParentRef(), associationRef.getTypeQName());

	}

	/** {@inheritDoc} */
	@Override
	public void onCreateChildAssociation(ChildAssociationRef associationRef, boolean arg1) {
		removeChildCachedAssoc(associationRef.getParentRef(), associationRef.getTypeQName());

	}

	/** {@inheritDoc} */
	@Override
	public void onDeleteNode(ChildAssociationRef associationRef, boolean arg1) {
		removeChildCachedAssoc(associationRef.getParentRef(), associationRef.getTypeQName());
	}

	/** {@inheritDoc} */
	@Override
	public void onCheckIn(NodeRef nodeRef) {
		removeAllCacheAssocs(nodeRef);

	}

	/** {@inheritDoc} */
	@Override
	public void onUpdateProperties(NodeRef nodeRef, Map<QName, Serializable> before, Map<QName, Serializable> after) {
		Serializable beforeSort = before.get(BeCPGModel.PROP_SORT);
		Serializable afterSort = after.get(BeCPGModel.PROP_SORT);

		if (((beforeSort != null) && !beforeSort.equals(afterSort)) || ((beforeSort == null) && (afterSort != null))) {
			removeChildCachedAssoc(nodeService.getPrimaryParent(nodeRef).getParentRef(), ContentModel.ASSOC_CONTAINS);
		}
	}

	// Cache managment

	/**
	 * <p>removeCachedAssoc.</p>
	 *
	 * @param nodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param qName a {@link org.alfresco.service.namespace.QName} object
	 */
	private void removeCachedAssoc(NodeRef nodeRef, QName qName) {

		AssociationCacheRegion cacheKey = new AssociationCacheRegion(nodeRef, qName);
		assocsCache.remove(cacheKey);
	}

	/** {@inheritDoc} */
	@Override
	public void removeChildCachedAssoc(NodeRef nodeRef, QName qName) {
		childsAssocsCache.remove(new AssociationCacheRegion(nodeRef, qName));
	}

	/** {@inheritDoc} */
	@Override
	public void removeAllCacheAssocs(NodeRef nodeRef) {

		Map<QName, Set<NodeRef>> assocs = new HashMap<>();

		// get the list of target nodes for each association type
		List<AssociationRef> refs = nodeService.getTargetAssocs(nodeRef, RegexQNamePattern.MATCH_ALL);
		for (AssociationRef assocRef : refs) {
			Set<NodeRef> listItems = assocs.get(assocRef.getTypeQName());
			if (listItems == null) {
				listItems = new HashSet<>();
				assocs.put(assocRef.getTypeQName(), listItems);
				assocsCache.put(new AssociationCacheRegion(nodeRef, assocRef.getTypeQName()), listItems);
			}

			listItems.add(assocRef.getTargetRef());

		}

		childsAssocsCache.remove(new AssociationCacheRegion(nodeRef, ContentModel.ASSOC_CONTAINS));

	}

	/**
	 * <p>getFromCache.</p>
	 *
	 * @param cache a {@link org.alfresco.repo.cache.SimpleCache} object
	 * @param cacheKey a {@link fr.becpg.repo.helper.impl.AssociationCacheRegion} object
	 * @param callback a {@link java.util.function.Supplier} object
	 * @return a T object
	 * @param <T> a T class
	 */
	public <T> T getFromCache(SimpleCache<AssociationCacheRegion, T> cache, AssociationCacheRegion cacheKey, Supplier<T> callback) {
		if (ignoredAssocs.contains(cacheKey.getAssocQName())
				|| ignoredStoreRefs.contains(tenantService.getBaseName(cacheKey.getNodeRef().getStoreRef()))) {
			return callback.get();
		}

		T ret = cache.get(cacheKey);

		if (ret == null) {

			ret = callback.get();
			if ((ret != null)) {
				cache.put(cacheKey, ret);
			}
		}

		return ret;
	}

	/** {@inheritDoc} */
	@Override
	public void onRefreshableCacheEvent(RefreshableCacheEvent refreshableCacheEvent) {
		if (BeCPGCacheServiceImpl.class.getName().equals(refreshableCacheEvent.getCacheId()) && "all".equals(refreshableCacheEvent.getKey())) {
			if (logger.isInfoEnabled()) {
				logger.info("Clear associations caches: " + refreshableCacheEvent.getCacheId());
			}
			assocsCache.clear();
			childsAssocsCache.clear();
		}

	}

	/** {@inheritDoc} */
	@Override
	public String getCacheId() {
		return AssociationService.class.getName();
	}

	/** {@inheritDoc} */
	@Override
	public void afterPropertiesSet() throws Exception {
		registry.register(this);

	}
}
