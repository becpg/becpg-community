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
package fr.becpg.repo.entity.datalist;

import java.util.List;

import org.alfresco.query.PagingRequest;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;

import fr.becpg.repo.entity.datalist.data.MultiLevelListData;

/**
 * <p>WUsedListService interface.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
public interface WUsedListService {
	
	public enum WUsedOperator {
		AND,OR
	}


	/**
	 * Calculate the WUsed entities of the item
	 *
	 * @param entityNodeRef item associated to datalists
	 * @param associationName a {@link org.alfresco.service.namespace.QName} object.
	 * @param maxDepthLevel a int.
	 * @return a {@link fr.becpg.repo.entity.datalist.data.MultiLevelListData} object.
	 */
	MultiLevelListData getWUsedEntity(NodeRef entityNodeRef, QName associationName, int maxDepthLevel);

	/**
	 * Calculate the WUsed entities of the item
	 *
	 * @param entityNodeRef item associated to datalists
	 * @param associationName a {@link org.alfresco.service.namespace.QName} object.
	 * @param maxDepthLevel a int.
	 * @param pagingRequest a {@link org.alfresco.query.PagingRequest} object.
	 * @return a {@link fr.becpg.repo.entity.datalist.data.MultiLevelListData} object.
	 */
	MultiLevelListData getWUsedEntity(NodeRef entityNodeRef, QName associationName, int maxDepthLevel, PagingRequest pagingRequest);
    
	/**
	 * Calculate the WUsed entities of the items
	 *
	 * @param entityNodeRefs item associated to datalists
	 * @param associationName a {@link org.alfresco.service.namespace.QName} object.
	 * @param filter a {@link fr.becpg.repo.entity.datalist.WUsedFilter} object.
	 * @param maxDepthLevel a int.
	 * @param operator a {@link fr.becpg.repo.entity.datalist.WUsedListService.WUsedOperator} object.
	 * @return a {@link fr.becpg.repo.entity.datalist.data.MultiLevelListData} object.
	 */
	MultiLevelListData getWUsedEntity(List<NodeRef> entityNodeRefs, WUsedOperator operator, WUsedFilter filter, QName associationName, int maxDepthLevel);

	/**
	 * Calculate the WUsed entities of the items
	 *
	 * @param entityNodeRefs item associated to datalists
	 * @param operator a {@link fr.becpg.repo.entity.datalist.WUsedListService.WUsedOperator} object.
	 * @param filter a {@link fr.becpg.repo.entity.datalist.WUsedFilter} object.
	 * @param associationName a {@link org.alfresco.service.namespace.QName} object.
	 * @param maxDepthLevel a int.
	 * @param pagingRequest a {@link org.alfresco.query.PagingRequest} object.
	 * @return a {@link fr.becpg.repo.entity.datalist.data.MultiLevelListData} object.
	 */
	MultiLevelListData getWUsedEntity(List<NodeRef> entityNodeRefs, WUsedOperator operator, WUsedFilter filter, QName associationName,
			int maxDepthLevel, PagingRequest pagingRequest);
	/**
	 * Calculate the WUsed entities of the items
	 *
	 * @param entityNodeRefs item associated to datalists
	 * @param associationName a {@link org.alfresco.service.namespace.QName} object.
	 * @param maxDepthLevel a int.
	 * @param operator a {@link fr.becpg.repo.entity.datalist.WUsedListService.WUsedOperator} object.
	 * @return a {@link fr.becpg.repo.entity.datalist.data.MultiLevelListData} object.
	 */
	MultiLevelListData getWUsedEntity(List<NodeRef> entityNodeRefs, WUsedOperator operator, QName associationName, int maxDepthLevel);

	/**
	 * Calculate the WUsed entities of the items
	 *
	 * @param entityNodeRefs item associated to datalists
	 * @param operator a {@link fr.becpg.repo.entity.datalist.WUsedListService.WUsedOperator} object.
	 * @param associationName a {@link org.alfresco.service.namespace.QName} object.
	 * @param maxDepthLevel a int.
	 * @param pagingRequest a {@link org.alfresco.query.PagingRequest} object.
	 * @return a {@link fr.becpg.repo.entity.datalist.data.MultiLevelListData} object.
	 */
	MultiLevelListData getWUsedEntity(List<NodeRef> entityNodeRefs, WUsedOperator operator, QName associationName, int maxDepthLevel,
			PagingRequest pagingRequest);

	/**
	 * Calculates the where used entities of the items through several associations: every association is followed at
	 * every level, so an entity used in one list can be found through another list at the next level.
	 *
	 * @param entityNodeRefs the items whose where used entities are calculated
	 * @param operator whether the entities must use all the items or one of them
	 * @param filter the filter applied to every level, null for none
	 * @param associationNames the datalist associations followed at every level
	 * @param maxDepthLevel the maximum depth, -1 for no limit
	 * @return the where used tree
	 */
	MultiLevelListData getWUsedEntity(List<NodeRef> entityNodeRefs, WUsedOperator operator, WUsedFilter filter, List<QName> associationNames,
			int maxDepthLevel);

}
