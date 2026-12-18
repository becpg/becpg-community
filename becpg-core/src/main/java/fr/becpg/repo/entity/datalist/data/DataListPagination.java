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
package fr.becpg.repo.entity.datalist.data;

import java.util.ArrayList;
import java.util.List;

import org.alfresco.query.PagingResults;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.util.Pair;

import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.search.SearchWarning;

/**
 * DataList Pagination container
 *
 * @author matthieu
 * @version $Id: $Id
 */
public class DataListPagination {

	private int maxResults;

	private int pageSize;

	private int fullListSize;

	private int page = 1;
	
	private String queryExecutionId = null;

	private Integer startIndex = null;

	private Integer maxItems = null;

	private final List<SearchWarning> warnings = new ArrayList<>();

	/**
	 * Keeps the warnings of the search that produced the list, to send them with the page.
	 *
	 * @param searchWarnings the warnings of the search
	 */
	public void addWarnings(List<SearchWarning> searchWarnings) {
		warnings.addAll(searchWarnings);
	}

	/**
	 * Gives the warnings of the search run for this request, empty when the list was read from the cache or is complete.
	 *
	 * @return the warnings
	 */
	public List<SearchWarning> getWarnings() {
		return List.copyOf(warnings);
	}

	/**
	 * <p>Getter for the field <code>maxResults</code>.</p>
	 *
	 * @return a int.
	 */
	public int getMaxResults() {
		return maxResults;
	}

	/**
	 * <p>Setter for the field <code>maxResults</code>.</p>
	 *
	 * @param maxResults a {@link java.lang.Integer} object.
	 */
	public void setMaxResults(Integer maxResults) {
		if (maxResults == null) {
			maxResults = -1;
		}
		this.maxResults = maxResults;
	}

	/**
	 * <p>Getter for the field <code>pageSize</code>.</p>
	 *
	 * @return a int.
	 */
	public int getPageSize() {
		return pageSize;
	}

	/**
	 * <p>Setter for the field <code>pageSize</code>.</p>
	 *
	 * @param pageSize a {@link java.lang.Integer} object.
	 */
	public void setPageSize(Integer pageSize) {
		if (pageSize == null) {
			pageSize = RepoConsts.DATA_LISTS_PAGESIZE;
		}
		this.pageSize = pageSize;
	}

	/**
	 * <p>Getter for the field <code>fullListSize</code>.</p>
	 *
	 * @return a int.
	 */
	public int getFullListSize() {
		return fullListSize;
	}

	/**
	 * <p>Setter for the field <code>fullListSize</code>.</p>
	 *
	 * @param fullListSize a int.
	 */
	public void setFullListSize(int fullListSize) {
		this.fullListSize = fullListSize;
	}

	/**
	 * <p>Getter for the field <code>page</code>.</p>
	 *
	 * @return a int.
	 */
	public int getPage() {
		return page;
	}

	/**
	 * <p>Setter for the field <code>page</code>.</p>
	 *
	 * @param page a {@link java.lang.Integer} object.
	 */
	public void setPage(Integer page) {
		if (page == null) {
			page = 1;
		}
		this.page = page;
	}


	/**
	 * <p>Getter for the field <code>queryExecutionId</code>.</p>
	 *
	 * @return a {@link java.lang.String} object.
	 */
	public String getQueryExecutionId() {
		return queryExecutionId;
	}

	/**
	 * <p>Setter for the field <code>queryExecutionId</code>.</p>
	 *
	 * @param queryExecutionId a {@link java.lang.String} object.
	 */
	public void setQueryExecutionId(String queryExecutionId) {
		this.queryExecutionId = queryExecutionId;
	}
	
	/**
	 * <p>Getter for the field <code>startIndex</code>.</p>
	 *
	 * @return the zero-based index of the first requested item, or null when the classic page mode applies
	 */
	public Integer getStartIndex() {
		return startIndex;
	}

	/**
	 * Sets the zero-based index of the first requested item. Providing it (or <code>maxItems</code>) switches
	 * the pagination to the explicit window mode, which takes precedence over <code>page</code>.
	 *
	 * @param startIndex the zero-based index of the first requested item, null to keep the classic page mode
	 */
	public void setStartIndex(Integer startIndex) {
		this.startIndex = startIndex;
	}

	/**
	 * <p>Getter for the field <code>maxItems</code>.</p>
	 *
	 * @return the maximum number of items of the explicit window, or null when not provided
	 */
	public Integer getMaxItems() {
		return maxItems;
	}

	/**
	 * Sets the maximum number of items of the explicit window. Providing it (or <code>startIndex</code>)
	 * switches the pagination to the explicit window mode. Zero is allowed and returns no item, only the totals.
	 *
	 * @param maxItems the maximum number of items to return, null to fall back on <code>pageSize</code>
	 */
	public void setMaxItems(Integer maxItems) {
		this.maxItems = maxItems;
	}

	/**
	 * Tells whether an explicit window (<code>startIndex</code> and/or <code>maxItems</code>) was requested.
	 *
	 * @return true when the explicit window takes precedence over <code>page</code>/<code>pageSize</code>
	 */
	public boolean isWindowMode() {
		return (startIndex != null) || (maxItems != null);
	}

	/**
	 * Zero-based index of the first item of the requested window, whatever the mode.
	 *
	 * @return <code>startIndex</code> in window mode, <code>(page - 1) * pageSize</code> otherwise, never negative
	 */
	public int getWindowStart() {
		if (isWindowMode()) {
			return (startIndex != null) ? Math.max(startIndex, 0) : 0;
		}
		return clampToInt(((long) page - 1) * pageSize);
	}

	/**
	 * Zero-based exclusive index of the end of the requested window, whatever the mode.
	 *
	 * @return <code>startIndex + maxItems</code> in window mode (<code>pageSize</code> when <code>maxItems</code>
	 *         is not provided), <code>page * pageSize</code> otherwise, never lower than {@link #getWindowStart()}
	 */
	public int getWindowEnd() {
		int windowStart = getWindowStart();
		long windowEnd = isWindowMode() ? (long) windowStart + getWindowMaxItems() : (long) page * pageSize;
		return Math.max(clampToInt(windowEnd), windowStart);
	}

	/**
	 * Number of items asked for in window mode.
	 *
	 * @return <code>maxItems</code>, or <code>pageSize</code> when it is not provided
	 */
	private int getWindowMaxItems() {
		return (maxItems != null) ? maxItems : pageSize;
	}

	/**
	 * Number of items of the requested window, whatever the mode.
	 *
	 * @return the distance between {@link #getWindowStart()} and {@link #getWindowEnd()}
	 */
	public int getWindowSize() {
		return getWindowEnd() - getWindowStart();
	}

	/**
	 * Tells whether items remain after the requested window.
	 *
	 * @param totalSize the size of the full list the window was taken from
	 * @return true when the full list holds items beyond {@link #getWindowEnd()}
	 */
	public boolean hasMore(int totalSize) {
		return getWindowEnd() < totalSize;
	}

	/**
	 * Extracts the requested window from the full list and records the full list size. A window starting
	 * beyond the end of the list (the list shrank since the previous request) yields an empty list.
	 *
	 * @param list the full list, may be null
	 * @param <T> the item type
	 * @return the items of the requested window, empty when the given list is null
	 */
	public <T> List<T> paginate(List<T> list) {
		if (list == null) {
			fullListSize = 0;
			return new ArrayList<>();
		}
		fullListSize = list.size();
		int fromIndex = Math.min(getWindowStart(), fullListSize);
		int toIndex = Math.min(getWindowEnd(), fullListSize);
		return list.subList(fromIndex, toIndex);
	}

	/**
	 * Brings an index computed as a long back into the non-negative int range.
	 *
	 * @param value the computed index
	 * @return the index, bounded to <code>[0, Integer.MAX_VALUE]</code>
	 */
	private static int clampToInt(long value) {
		return Math.clamp(value, 0, Integer.MAX_VALUE);
	}

	/**
	 * <p>paginate.</p>
	 *
	 * @param pageOfNodeInfos a {@link org.alfresco.query.PagingResults} object.
	 * @return a {@link java.util.List} object.
	 */
	public List<NodeRef> paginate(PagingResults<NodeRef> pageOfNodeInfos) {
   		    List<NodeRef> ret = pageOfNodeInfos.getPage();

	        Pair<Integer, Integer> totalResultCount = pageOfNodeInfos.getTotalResultCount();
	        if (totalResultCount != null)
	        {
	            fullListSize =  (totalResultCount.getSecond() != null ? totalResultCount.getSecond() : -1);
	        }
	        queryExecutionId = pageOfNodeInfos.getQueryExecutionId();
	        
		return ret;
	}
	

	/** {@inheritDoc} */
	@Override
	public String toString() {
		return "DataListPagination [maxResults=" + maxResults + ", pageSize=" + pageSize + ", fullListSize=" + fullListSize + ", page=" + page + ", startIndex=" + startIndex + ", maxItems=" + maxItems + "]";
	}

	



	
	
}
