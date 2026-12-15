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

import org.alfresco.query.PagingResults;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.util.Pair;

/**
 * A page of search results with the warnings of the search that produced it, for the writers of the response to tell
 * the caller that the results may be incomplete.
 */
public class WarnedPagingResults implements PagingResults<NodeRef> {

	private final PagingResults<NodeRef> results;

	private final List<SearchWarning> warnings;

	/**
	 * Adds warnings to a page of results.
	 *
	 * @param results the page of results
	 * @param warnings the warnings of the search
	 */
	public WarnedPagingResults(PagingResults<NodeRef> results, List<SearchWarning> warnings) {
		this.results = results;
		this.warnings = List.copyOf(warnings);
	}

	/**
	 * Gives the warnings of the search that produced the page.
	 *
	 * @return the warnings, empty when the results are complete
	 */
	public List<SearchWarning> getWarnings() {
		return warnings;
	}

	/** {@inheritDoc} */
	@Override
	public List<NodeRef> getPage() {
		return results.getPage();
	}

	/** {@inheritDoc} */
	@Override
	public boolean hasMoreItems() {
		return results.hasMoreItems();
	}

	/** {@inheritDoc} */
	@Override
	public Pair<Integer, Integer> getTotalResultCount() {
		return results.getTotalResultCount();
	}

	/** {@inheritDoc} */
	@Override
	public String getQueryExecutionId() {
		return results.getQueryExecutionId();
	}
}
