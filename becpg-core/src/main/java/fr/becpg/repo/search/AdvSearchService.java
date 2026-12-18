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
import java.util.Map;
import java.util.stream.IntStream;

import org.alfresco.query.PagingResults;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;

import fr.becpg.repo.search.impl.SearchConfig;
import fr.becpg.repo.search.index.IndexPageRequest;

/**
 * do an advanced search query
 *
 * @author querephi
 * @version $Id: $Id
 */
public interface AdvSearchService {
	
	/** Constant <code>IGNORED_FIELDS</code> */
	List<String> IGNORED_FIELDS = IntStream.rangeClosed(1, 10)
			.mapToObj("prop_survey_advSearchResponseCommentType%d"::formatted)
			.toList();

	
	/**
	 * <p>createSearchQuery.</p>
	 *
	 * @param datatype a {@link org.alfresco.service.namespace.QName} object.
	 * @param term a {@link java.lang.String} object.
	 * @param tag a {@link java.lang.String} object.
	 * @param isRepo a boolean.
	 * @param siteId a {@link java.lang.String} object.
	 * @param containerId a {@link java.lang.String} object.
	 * @return a {@link fr.becpg.repo.search.BeCPGQueryBuilder} object.
	 */
	BeCPGQueryBuilder createSearchQuery(QName datatype, String term, String tag, boolean isRepo, String siteId, String containerId);

	/**
	 * Ranks the results of a query by relevance on the index: the configured clauses
	 * (<code>beCPG.search.relevanceBoosts</code>) raise the score of the nodes they match, such as the valid products
	 * or the finished products, without filtering any node out.
	 *
	 * @param queryBuilder the query, completed in place
	 */
	void addRelevanceBoosts(BeCPGQueryBuilder queryBuilder);


	/**
	 * <p>queryAdvSearch.</p>
	 *
	 * @param datatype a {@link org.alfresco.service.namespace.QName} object.
	 * @param beCPGQueryBuilder a {@link fr.becpg.repo.search.BeCPGQueryBuilder} object.
	 * @param criteria a {@link java.util.Map} object.
	 * @param maxResults a int.
	 * @return a {@link java.util.List} object.
	 */
	List<NodeRef> queryAdvSearch(QName datatype, BeCPGQueryBuilder beCPGQueryBuilder, Map<String, String> criteria, int maxResults);

	/**
	 * Runs the advanced search as {@link #queryAdvSearch(QName, BeCPGQueryBuilder, Map, int)} does, and tells whether
	 * the engine results were filtered in Java afterwards, so that what the engine computed with them (facets) can be
	 * trusted or not.
	 *
	 * @param datatype the searched type, may be {@code null}
	 * @param beCPGQueryBuilder the query, completed with the criteria
	 * @param criteria the advanced search criteria, may be {@code null}
	 * @param maxResults the maximum number of nodes
	 * @return the nodes and the post filtering flag
	 */
	AdvSearchResults queryAdvSearchResults(QName datatype, BeCPGQueryBuilder beCPGQueryBuilder, Map<String, String> criteria, int maxResults);

	/**
	 * Reads one page of an advanced search from the index, on the Elasticsearch subsystem: the first page and the pages
	 * whose cursor is sent back are read with search_after and give the cursor of the next page as their query
	 * execution id, with the exact total count.
	 *
	 * @param datatype the searched type, may be {@code null}
	 * @param beCPGQueryBuilder the query, completed with the criteria
	 * @param criteria the advanced search criteria, may be {@code null}
	 * @param pageRequest the page to read
	 * @return the page
	 */
	PagingResults<NodeRef> queryAdvSearchPage(QName datatype, BeCPGQueryBuilder beCPGQueryBuilder, Map<String, String> criteria, IndexPageRequest pageRequest);


	/**
	 * <p>getSearchConfig.</p>
	 *
	 * @return a {@link fr.becpg.repo.search.impl.SearchConfig} object.
	 */
	SearchConfig getSearchConfig();

}
