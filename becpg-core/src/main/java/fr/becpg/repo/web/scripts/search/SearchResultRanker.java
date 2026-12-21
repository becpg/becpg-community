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
package fr.becpg.repo.web.scripts.search;

import java.util.List;
import java.util.function.UnaryOperator;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;

import fr.becpg.repo.search.hybrid.HybridEntitySearchService;
import fr.becpg.repo.search.hybrid.HybridSearchQuery;
import fr.becpg.repo.search.hybrid.SearchMode;

/**
 * Ranks the result list of the search page by the meaning of its text when the user asks for it.
 * <p>
 * The search page stays lexical unless the user picks the hybrid or the meaning mode, the hybrid search is enabled and
 * the text is plain text. The nearest entities are kept only when they match the other criteria of the search (site,
 * type, advanced search fields), which the caller checks.
 */
public final class SearchResultRanker {

	private final HybridEntitySearchService hybridEntitySearchService;

	/**
	 * @param hybridEntitySearchService the hybrid search, {@code null} when it is not deployed
	 */
	public SearchResultRanker(HybridEntitySearchService hybridEntitySearchService) {
		this.hybridEntitySearchService = hybridEntitySearchService;
	}

	/**
	 * @return whether the search page can offer the ranking by meaning
	 */
	public boolean isAvailable() {
		return (hybridEntitySearchService != null) && hybridEntitySearchService.isAvailable();
	}

	/**
	 * Gives the ranking a search gets: the hybrid or meaning mode asked when it applies to the text, the lexical one
	 * otherwise. The automatic mode stays lexical on the search page, whose users choose the mode themselves.
	 *
	 * @param askedMode the mode asked by the user
	 * @param term the search text, may be {@code null}
	 * @return the mode applied
	 */
	public SearchMode effectiveMode(SearchMode askedMode, String term) {
		boolean byMeaning = (askedMode == SearchMode.HYBRID) || (askedMode == SearchMode.SEMANTIC);
		if (!byMeaning || (hybridEntitySearchService == null) || !hybridEntitySearchService.appliesTo(term)) {
			return SearchMode.LEXICAL;
		}
		return askedMode;
	}

	/**
	 * Ranks the lexical result list.
	 *
	 * @param query the mode applied, the search text and the searched type
	 * @param lexical the lexical result list, best first
	 * @param criteriaFilter keeps, in their order, the nearest entities matching the other criteria of the search
	 * @return the ranked list, the lexical one unchanged in the lexical mode
	 */
	public List<NodeRef> rank(RankingQuery query, List<NodeRef> lexical, UnaryOperator<List<NodeRef>> criteriaFilter) {
		HybridSearchQuery hybridQuery = new HybridSearchQuery(query.term(), lexical, query.path(), query.type());
		return switch (query.mode()) {
		case HYBRID -> hybridEntitySearchService.rank(hybridQuery, criteriaFilter);
		case SEMANTIC -> hybridEntitySearchService.rankByMeaning(hybridQuery, criteriaFilter);
		default -> lexical;
		};
	}

	/**
	 * What a ranking needs to know of the search.
	 *
	 * @param mode the mode applied
	 * @param term the search text
	 * @param type the searched type, {@code null} for every entity
	 * @param path optional path scope (site or folder), {@code null} for repository-wide
	 */
	public record RankingQuery(SearchMode mode, String term, QName type, String path) {

		/**
		 * Creates a repository-wide ranking query without path scope.
		 *
		 * @param mode the mode applied
		 * @param term the search text
		 * @param type the searched type, {@code null} for every entity
		 */
		public RankingQuery(SearchMode mode, String term, QName type) {
			this(mode, term, type, null);
		}
	}
}
