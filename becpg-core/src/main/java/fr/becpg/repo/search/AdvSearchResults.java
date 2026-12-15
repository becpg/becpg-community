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
package fr.becpg.repo.search;

import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;

/**
 * The nodes found by an advanced search, and whether a plugin filtered them in Java after the query ran.
 *
 * <p>When nothing was filtered after the query, what the engine computed along with the results (facets, total count,
 * next search_after position) describes the nodes returned; otherwise it describes a larger set and the caller has to
 * work on the nodes themselves.</p>
 *
 * @param nodes the nodes found
 * @param filteredAfterQuery whether a plugin removed nodes from the engine results
 */
public record AdvSearchResults(List<NodeRef> nodes, boolean filteredAfterQuery) {
}
