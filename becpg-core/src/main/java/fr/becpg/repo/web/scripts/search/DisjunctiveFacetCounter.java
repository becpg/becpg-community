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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import org.alfresco.service.namespace.NamespacePrefixResolver;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

/**
 * Counts the facets of a search so that several values of one field can be picked (disjunctive facets).
 *
 * <p>A facet none of whose values is picked is counted over the results of the search. A facet with picked values is
 * counted over the results of the same search without its own criteria, the criteria of the other fields still
 * applying: its other values keep their real counts and can be added to the selection. That costs one more search per
 * facet with a picked value; when it fails, the facet is counted over the results of the search, as before.</p>
 */
public class DisjunctiveFacetCounter {

	private static final Log logger = LogFactory.getLog(DisjunctiveFacetCounter.class);

	/**
	 * A facet with the values picked in it.
	 *
	 * @param facet the counted facet
	 * @param selection the values picked, {@link FacetSelection#NONE} for none
	 */
	public record CountedFacet(SearchFacetCounter.Facet facet, FacetSelection selection) {
	}

	/**
	 * Counts one facet over the results of the search run with other criteria.
	 */
	@FunctionalInterface
	public interface CriteriaSearch {

		/**
		 * Counts a facet over the results of the search with these criteria.
		 *
		 * @param criteria the advanced search criteria to search with
		 * @param request the facet to count
		 * @return the facet, empty when no value reaches its hit threshold
		 */
		Optional<SearchFacetCounter.Facet> count(Map<String, String> criteria, SearchFacetRequest request);
	}

	private final Map<String, String> criteria;

	private final NamespacePrefixResolver namespaceResolver;

	private final Function<SearchFacetRequest, Optional<SearchFacetCounter.Facet>> resultsCount;

	private final CriteriaSearch criteriaSearch;

	/**
	 * Creates the counter of a search.
	 *
	 * @param criteria the advanced search criteria of the search, may be {@code null}
	 * @param namespaceResolver gives the prefix of the facet fields
	 * @param resultsCount counts a facet over the results of the search
	 * @param criteriaSearch counts a facet over the results of the search run with other criteria
	 */
	public DisjunctiveFacetCounter(Map<String, String> criteria, NamespacePrefixResolver namespaceResolver,
			Function<SearchFacetRequest, Optional<SearchFacetCounter.Facet>> resultsCount, CriteriaSearch criteriaSearch) {
		this.criteria = criteria != null ? Map.copyOf(criteria) : Map.of();
		this.namespaceResolver = namespaceResolver;
		this.resultsCount = resultsCount;
		this.criteriaSearch = criteriaSearch;
	}

	/**
	 * Counts the facets.
	 *
	 * @param requests the facets asked
	 * @return the facets having at least one value, in the asked order
	 */
	public List<CountedFacet> count(List<SearchFacetRequest> requests) {
		List<CountedFacet> facets = new ArrayList<>(requests.size());
		for (SearchFacetRequest request : requests) {
			FacetSelection selection = FacetSelection.of(request, criteria, namespaceResolver);
			Optional<SearchFacetCounter.Facet> facet = selection.hasSelection() ? countWithoutOwnSelection(request, selection)
					: resultsCount.apply(request);
			facet.ifPresent(counted -> facets.add(new CountedFacet(counted, selection)));
		}
		return facets;
	}

	private Optional<SearchFacetCounter.Facet> countWithoutOwnSelection(SearchFacetRequest request, FacetSelection selection) {
		try {
			return criteriaSearch.count(selection.criteriaWithout(criteria), request);
		} catch (RuntimeException e) {
			logger.warn("Counting the facet " + request.field() + " without its picked values failed, counting it over the results: " + e.getMessage());
			if (logger.isDebugEnabled()) {
				logger.debug("Disjunctive facet count failure", e);
			}
			return resultsCount.apply(request);
		}
	}
}
