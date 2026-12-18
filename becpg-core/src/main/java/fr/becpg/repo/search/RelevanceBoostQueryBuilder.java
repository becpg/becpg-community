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

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the clause that ranks the results of a search by relevance on the index, without filtering them: each
 * configured clause, such as <code>@bcpg\:productState:Valid^8</code> or <code>TYPE:"bcpg:finishedProduct"^4</code>,
 * raises the score of the nodes it matches, and a last clause matching every node keeps the others. The paging stays on
 * the index.
 * <p>
 * The class holds no state and is safe for concurrent use.
 */
public final class RelevanceBoostQueryBuilder {

	/** Matches every node, so that the boost clause filters nothing out. */
	static final String EVERY_NODE = "ISNODE:T";

	private static final String OR = " OR ";

	private RelevanceBoostQueryBuilder() {
	}

	/**
	 * Builds the boost clause.
	 *
	 * @param boostClauses the full-text clauses raising the score of the nodes they match, blank ones ignored
	 * @return the clause, empty when there is nothing to boost
	 */
	public static String boostQuery(List<String> boostClauses) {
		List<String> clauses = new ArrayList<>();
		for (String boostClause : boostClauses) {
			if ((boostClause != null) && !boostClause.isBlank()) {
				clauses.add(boostClause.trim());
			}
		}
		if (clauses.isEmpty()) {
			return "";
		}
		clauses.add(EVERY_NODE);
		return String.join(OR, clauses);
	}
}
