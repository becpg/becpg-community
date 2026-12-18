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
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.service.namespace.NamespacePrefixResolver;

import fr.becpg.repo.search.CriterionValues;

/**
 * The values of a facet the search criteria already hold: the facet marks them as selected, and counts its own values
 * as if they were not picked (disjunctive facet), so that the user can add another value of the same field.
 *
 * <p>The criteria of a field are those the search page writes for a picked value: the criterion the facet names (date
 * or size range, mimetype), otherwise {@code prop_<prefix>_<name>} and, for a node reference, its {@code _added}
 * variant. The values of a criterion are split as the advanced search reads them: on
 * {@link CriterionValues#SEPARATOR}, and also on commas for the node references of an {@code _added} criterion.</p>
 *
 * @param criterionKeys the criteria of the field present in the search
 * @param values the picked values
 */
public record FacetSelection(Set<String> criterionKeys, Set<String> values) {

	/** No value picked. */
	public static final FacetSelection NONE = new FacetSelection(Set.of(), Set.of());

	private static final String CRITERION_PREFIX = "prop_";

	private static final String NODE_REF_CRITERION_SUFFIX = "_added";

	private static final String PREFIX_SEPARATOR = ":";

	private static final String CRITERION_SEPARATOR = "_";

	private static final String NODE_REF_SEPARATOR = ",";

	private static final String EQUALS_PREFIX = "=";

	/**
	 * Copies the keys and values.
	 *
	 * @param criterionKeys the criteria of the field present in the search
	 * @param values the picked values
	 */
	public FacetSelection {
		criterionKeys = Set.copyOf(criterionKeys);
		values = Set.copyOf(values);
	}

	/**
	 * Reads the values of a facet picked in the search criteria.
	 *
	 * @param request the facet
	 * @param criteria the advanced search criteria, may be {@code null}
	 * @param namespaceResolver gives the prefix of the field
	 * @return the selection, {@link #NONE} when no value of the field is picked
	 */
	public static FacetSelection of(SearchFacetRequest request, Map<String, String> criteria, NamespacePrefixResolver namespaceResolver) {
		if ((criteria == null) || criteria.isEmpty()) {
			return NONE;
		}
		Set<String> keys = new LinkedHashSet<>();
		Set<String> values = new LinkedHashSet<>();
		for (String key : candidateKeys(request, namespaceResolver)) {
			List<String> keyValues = valuesOf(key, criteria.get(key));
			if (!keyValues.isEmpty()) {
				keys.add(key);
				values.addAll(keyValues);
			}
		}
		return keys.isEmpty() ? NONE : new FacetSelection(keys, values);
	}

	/**
	 * Gives the criteria a value of the facet can be picked under.
	 *
	 * @param request the facet
	 * @param namespaceResolver gives the prefix of the field
	 * @return the criterion names
	 */
	static List<String> candidateKeys(SearchFacetRequest request, NamespacePrefixResolver namespaceResolver) {
		return request.criterion(namespaceResolver).map(List::of).orElseGet(() -> {
			String key = CRITERION_PREFIX + request.field().toPrefixString(namespaceResolver).replace(PREFIX_SEPARATOR, CRITERION_SEPARATOR);
			return List.of(key, key + NODE_REF_CRITERION_SUFFIX);
		});
	}

	private static List<String> valuesOf(String key, String criterionValue) {
		List<String> values = new ArrayList<>();
		for (String value : CriterionValues.split(criterionValue)) {
			if (key.endsWith(NODE_REF_CRITERION_SUFFIX)) {
				addNodeRefs(values, value);
			} else {
				values.add(value.startsWith(EQUALS_PREFIX) ? value.substring(EQUALS_PREFIX.length()) : value);
			}
		}
		return values;
	}

	private static void addNodeRefs(List<String> values, String value) {
		for (String nodeRef : value.split(NODE_REF_SEPARATOR)) {
			String trimmed = nodeRef.replace("\"", "").trim();
			if (!trimmed.isEmpty()) {
				values.add(trimmed);
			}
		}
	}

	/**
	 * Tells whether a value of the facet is picked.
	 *
	 * @return {@code true} when the criteria hold a value of the field
	 */
	public boolean hasSelection() {
		return !criterionKeys.isEmpty();
	}

	/**
	 * Tells whether a value is picked.
	 *
	 * @param value a value of the facet
	 * @return {@code true} when the criteria hold it
	 */
	public boolean isSelected(String value) {
		return values.contains(value);
	}

	/**
	 * Gives the criteria without those of the field, to count the facet as if none of its values was picked.
	 *
	 * @param criteria the advanced search criteria
	 * @return a copy without the criteria of the field
	 */
	public Map<String, String> criteriaWithout(Map<String, String> criteria) {
		Map<String, String> others = new HashMap<>(criteria);
		others.keySet().removeAll(criterionKeys);
		return others;
	}
}
