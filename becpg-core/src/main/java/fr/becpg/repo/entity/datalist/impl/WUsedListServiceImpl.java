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
package fr.becpg.repo.entity.datalist.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.query.PagingRequest;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StopWatch;

import fr.becpg.repo.entity.datalist.WUsedFilter;
import fr.becpg.repo.entity.datalist.WUsedListService;
import fr.becpg.repo.entity.datalist.data.MultiLevelListData;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.impl.AssociationCriteriaFilter;
import fr.becpg.repo.helper.impl.EntitySourceAssoc;

/**
 * <p>WUsedListServiceImpl class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
@Service("wUsedListService")
public class WUsedListServiceImpl implements WUsedListService {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(WUsedListServiceImpl.class);

	/** Constant <code>MAX_LEVEL=50</code> */
	private static final int MAX_LEVEL = 50;

	@Autowired
	private AssociationService associationService;

	@Autowired
	private PermissionService permissionService;
	
	@Autowired
	private NodeService nodeService;

	/** {@inheritDoc} */
	@Override
	public MultiLevelListData getWUsedEntity(NodeRef entityNodeRef, QName associationName, int maxDepthLevel) {
		return getWUsedEntity(entityNodeRef, associationName, maxDepthLevel, null);
	}

	/** {@inheritDoc} */
	@Override
	public MultiLevelListData getWUsedEntity(NodeRef entityNodeRef, QName associationName, int maxDepthLevel, PagingRequest pagingRequest) {
		return findWUsedRoots(Collections.singletonList(entityNodeRef), WUsedOperator.AND,
				new WUsedTraversal(null, Collections.singletonList(associationName), maxDepthLevel, pagingRequest));
	}

	/** {@inheritDoc} */
	@Override
	public MultiLevelListData getWUsedEntity(List<NodeRef> entityNodeRefs, WUsedOperator operator, WUsedFilter filter, QName associationName,
			int maxDepthLevel) {
		return getWUsedEntity(entityNodeRefs, operator, filter, associationName, maxDepthLevel, null);
	}

	/** {@inheritDoc} */
	@Override
	public MultiLevelListData getWUsedEntity(List<NodeRef> entityNodeRefs, WUsedOperator operator, WUsedFilter filter, QName associationName,
			int maxDepthLevel, PagingRequest pagingRequest) {
		return findWUsedRoots(entityNodeRefs, operator,
				new WUsedTraversal(filter, Collections.singletonList(associationName), maxDepthLevel, pagingRequest));
	}

	/** {@inheritDoc} */
	@Override
	public MultiLevelListData getWUsedEntity(List<NodeRef> entityNodeRefs, WUsedOperator operator, QName associationName, int maxDepthLevel) {
		return getWUsedEntity(entityNodeRefs, operator, associationName, maxDepthLevel, null);
	}

	/** {@inheritDoc} */
	@Override
	public MultiLevelListData getWUsedEntity(List<NodeRef> entityNodeRefs, WUsedOperator operator, QName associationName, int maxDepthLevel,
			PagingRequest pagingRequest) {
		return findWUsedRoots(entityNodeRefs, operator,
				new WUsedTraversal(null, Collections.singletonList(associationName), maxDepthLevel, pagingRequest));
	}

	/** {@inheritDoc} */
	@Override
	public MultiLevelListData getWUsedEntity(List<NodeRef> entityNodeRefs, WUsedOperator operator, WUsedFilter filter, List<QName> associationNames,
			int maxDepthLevel) {
		return findWUsedRoots(entityNodeRefs, operator, new WUsedTraversal(filter, associationNames, maxDepthLevel, null));
	}

	/**
	 * Starts a where-used search at the first level.
	 *
	 * @param entityNodeRefs the used entities
	 * @param operator whether the items must use all the entities or one of them
	 * @param traversal the settings shared by every level of the search
	 * @return the where-used tree
	 */
	private MultiLevelListData findWUsedRoots(List<NodeRef> entityNodeRefs, WUsedOperator operator, WUsedTraversal traversal) {
		return findWUsedLevel(entityNodeRefs, operator, 0, new HashSet<>(), traversal);
	}

	/**
	 * Finds the items using the entities at one level, then the levels below.
	 *
	 * @param entityNodeRefs the used entities
	 * @param operator whether the items must use all the entities or one of them
	 * @param depthLevel the level of the entities
	 * @param parentNodeRefs the entities already visited on this branch
	 * @param traversal the settings shared by every level of the search
	 * @return the where-used tree of this level
	 */
	private MultiLevelListData findWUsedLevel(List<NodeRef> entityNodeRefs, WUsedOperator operator, int depthLevel, Set<NodeRef> parentNodeRefs,
			WUsedTraversal traversal) {

		StopWatch watch = null;
		if (logger.isDebugEnabled()) {
			watch = new StopWatch();
			watch.start();
		}

		MultiLevelListData ret = new MultiLevelListData(entityNodeRefs, depthLevel);

		if ((entityNodeRefs != null) && !entityNodeRefs.isEmpty() && !parentNodeRefs.contains(entityNodeRefs.get(0))) {
			parentNodeRefs.addAll(entityNodeRefs);

			WUsedFilter filter = traversal.filter();
			List<AssociationCriteriaFilter> criteriaFilters = (filter != null) ? filter.getCriteriaFilters() : null;
			boolean isOrOperator = WUsedOperator.OR.equals(operator);
			appendAssocs(ret, findSourceAssocs(entityNodeRefs, traversal.associationNames(), isOrOperator, criteriaFilters, traversal.pagingRequest()),
					depthLevel, parentNodeRefs, isOrOperator, traversal);

		}

		if (logger.isDebugEnabled() && (watch != null)) {
			watch.stop();
			logger.debug("Append wused assoc takes " + watch.getTotalTimeSeconds() + " seconds");
		}

		return ret;
	}

	/**
	 * Finds the datalist items using the entities through each association, the items of every association together.
	 *
	 * @param entityNodeRefs the used entities
	 * @param associationNames the datalist associations to search
	 * @param isOrOperator whether the items must use one of the entities rather than all of them
	 * @param criteriaFilters the criteria the items must match, null for none
	 * @param pagingRequest the paging of each search, null for none
	 * @return the items using the entities
	 */
	private List<EntitySourceAssoc> findSourceAssocs(List<NodeRef> entityNodeRefs, List<QName> associationNames, boolean isOrOperator,
			List<AssociationCriteriaFilter> criteriaFilters, PagingRequest pagingRequest) {
		List<EntitySourceAssoc> sourceAssocs = new ArrayList<>();
		for (QName associationName : associationNames) {
			sourceAssocs.addAll(
					associationService.getEntitySourceAssocs(entityNodeRefs, associationName, null, isOrOperator, criteriaFilters, pagingRequest));
		}
		return sourceAssocs;
	}

	/**
	 * <p>appendAssocs.</p>
	 *
	 * @param ret a {@link fr.becpg.repo.entity.datalist.data.MultiLevelListData} object
	 * @param associationRefs a {@link java.util.List} object
	 * @param depthLevel a int
	 * @param parentNodeRefs a {@link java.util.Set} object
	 * @param isOrOperator a boolean
	 * @param traversal the settings shared by every level of the search
	 */
	private void appendAssocs(MultiLevelListData ret, List<EntitySourceAssoc> associationRefs, int depthLevel, Set<NodeRef> parentNodeRefs,
			boolean isOrOperator, WUsedTraversal traversal) {

		int maxDepthLevel = traversal.maxDepthLevel();
		WUsedFilter filter = traversal.filter();
		Map<NodeRef, Boolean> permCache = traversal.permCache();

		Map<NodeRef, MultiLevelListData> tmp = new HashMap<>();

		if (isOrOperator) {

			for (NodeRef entityNodeRef : parentNodeRefs) {
				tmp.put(entityNodeRef, new MultiLevelListData(entityNodeRef, depthLevel + 1));
			}

			depthLevel++;
		}

		for (EntitySourceAssoc associationRef : associationRefs) {

			NodeRef nodeRef = associationRef.getDataListItemNodeRef();

			NodeRef rootNodeRef = associationRef.getEntityNodeRef();

			Boolean visible = permCache.get(rootNodeRef);

			if (visible == null) {
				visible = nodeService.exists(rootNodeRef) && (permissionService.hasReadPermission(rootNodeRef) == AccessStatus.ALLOWED);

				permCache.put(rootNodeRef, visible);
			}

			if (visible) {

				Set<NodeRef> curVisitedNodeRef = new HashSet<>(parentNodeRefs);

				MultiLevelListData multiLevelListData;
				// next level
				if ((maxDepthLevel < 0) || ((depthLevel + 1) < maxDepthLevel)) {
					multiLevelListData = findWUsedLevel(Collections.singletonList(rootNodeRef), WUsedOperator.AND, depthLevel + 1, curVisitedNodeRef,
							traversal);
				} else {
					multiLevelListData = new MultiLevelListData(rootNodeRef, depthLevel + 1);
				}
				if (tmp.containsKey(associationRef.getSourceNodeRef())) {
					tmp.get(associationRef.getSourceNodeRef()).getTree().put(nodeRef, multiLevelListData);
				} else {
					ret.getTree().put(nodeRef, multiLevelListData);
				}
			}

		}

		if (isOrOperator) {
			for (NodeRef entityNodeRef : parentNodeRefs) {
				MultiLevelListData entityLevel = tmp.get(entityNodeRef);
				if (filter != null) {
					filter.filter(entityLevel);
				}
				if (!entityLevel.getTree().isEmpty()) {
					ret.getTree().put(entityNodeRef, entityLevel);
				}
			}

		} else {
			if (filter != null) {
				filter.filter(ret);
			}
		}

	}

	/**
	 * Settings shared by every level of a where-used search.
	 *
	 * @param filter the filter applied to each level, null for none
	 * @param associationNames the datalist associations followed at every level
	 * @param maxDepthLevel the deepest level searched, negative for no limit
	 * @param permCache the read permission of each entity already checked
	 * @param pagingRequest the paging of each search, null for none
	 */
	private record WUsedTraversal(WUsedFilter filter, List<QName> associationNames, int maxDepthLevel, Map<NodeRef, Boolean> permCache,
			PagingRequest pagingRequest) {

		private WUsedTraversal(WUsedFilter filter, List<QName> associationNames, int maxDepthLevel, PagingRequest pagingRequest) {
			// -1 is the "all levels" value of the callers: it is capped to avoid an infinite loop
			this(filter, associationNames, (maxDepthLevel == -1) ? MAX_LEVEL : maxDepthLevel, new HashMap<>(), pagingRequest);
		}
	}

}
