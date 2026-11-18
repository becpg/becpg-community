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
package fr.becpg.repo.web.scripts.remote;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.alfresco.query.PagingResults;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.NamespaceException;
import org.alfresco.service.namespace.NamespacePrefixResolver;
import org.alfresco.service.namespace.QName;
import org.alfresco.util.Pair;

/**
 * Leaves out of a remote search the entities it matched through a field the user may not read. Without
 * it, a search filtered on a field hidden by a security rule (<code>=bcpg:erpCode:"X"</code>) would tell
 * the value of that field by returning the entity or not, even though the field itself is left out of
 * the answer (#37820).
 *
 * @author matthieu
 */
public class QueriedFieldsReadFilter {

	/** <code>bcpg:erpCode:</code>, <code>@bcpg\:erpCode:</code>, <code>=bcpg:erpCode:</code> in a full text query. */
	private static final Pattern PREFIXED_FIELD = Pattern.compile("(?<![\\w:/{}.])([A-Za-z][\\w-]*)\\\\?:([A-Za-z_][\\w-]*)\\s*:");

	/** <code>@{uri}erpCode:</code> in a full text query. */
	private static final Pattern URI_FIELD = Pattern.compile("\\{([^}\\s]+)\\}([A-Za-z_][\\w-]*)\\s*:");

	/** <code>prop_bcpg_erpCode</code>, <code>prop_bcpg_qty-range</code>, <code>assoc_bcpg_supplier_added</code> criteria. */
	private static final Pattern CRITERION_FIELD = Pattern.compile("^(?:prop|assoc)_([A-Za-z][A-Za-z0-9]*)_(.+?)(?:-date-range|-range|_added)?$");

	private final Set<QName> queriedFields;
	private final BiPredicate<NodeRef, QName> canReadField;

	/**
	 * @param queriedFields the fields the search filters on
	 * @param canReadField whether the user may read a field of a node
	 */
	public QueriedFieldsReadFilter(Set<QName> queriedFields, BiPredicate<NodeRef, QName> canReadField) {
		this.queriedFields = Set.copyOf(queriedFields);
		this.canReadField = canReadField;
	}

	/**
	 * Fields a remote search filters on, from its full text query and its advanced criteria. A prefix the
	 * repository does not know is skipped: it names no field.
	 *
	 * @param ftsQuery the full text query, may be null
	 * @param criteria the advanced search criteria, may be null
	 * @param namespaceResolver resolves the prefixes of the query
	 * @return the fields, empty when the search filters on none
	 */
	public static Set<QName> queriedFields(String ftsQuery, Map<String, String> criteria, NamespacePrefixResolver namespaceResolver) {
		Set<QName> fields = new HashSet<>();
		if (ftsQuery != null) {
			addPrefixedFields(fields, PREFIXED_FIELD.matcher(ftsQuery), namespaceResolver);
			addUriFields(fields, URI_FIELD.matcher(ftsQuery));
		}
		if (criteria != null) {
			for (String criterion : criteria.keySet()) {
				addPrefixedFields(fields, CRITERION_FIELD.matcher(criterion), namespaceResolver);
			}
		}
		return fields;
	}

	/**
	 * Whether the search filters on no field, so that nothing has to be checked.
	 *
	 * @return true when the search filters on no field
	 */
	public boolean isEmpty() {
		return queriedFields.isEmpty();
	}

	/**
	 * Entities the user may read every queried field of, in their order.
	 *
	 * @param nodes the entities found
	 * @return the entities kept
	 */
	public List<NodeRef> readable(List<NodeRef> nodes) {
		if (isEmpty()) {
			return nodes;
		}
		List<NodeRef> kept = new ArrayList<>(nodes.size());
		for (NodeRef node : nodes) {
			if (isReadable(node)) {
				kept.add(node);
			}
		}
		return kept;
	}

	/**
	 * A page of results without the entities matched through a field the user may not read. The total is
	 * lowered by the entities left out of the page, so that it does not count them either.
	 *
	 * @param results the page found
	 * @return the page kept
	 */
	public PagingResults<NodeRef> readable(PagingResults<NodeRef> results) {
		List<NodeRef> page = readable(results.getPage());
		int leftOut = results.getPage().size() - page.size();
		if (leftOut == 0) {
			return results;
		}
		Pair<Integer, Integer> total = results.getTotalResultCount();
		Pair<Integer, Integer> keptTotal = new Pair<>(lowered(total.getFirst(), leftOut), lowered(total.getSecond(), leftOut));
		return new PagingResults<>() {
			@Override
			public List<NodeRef> getPage() {
				return page;
			}

			@Override
			public boolean hasMoreItems() {
				return results.hasMoreItems();
			}

			@Override
			public Pair<Integer, Integer> getTotalResultCount() {
				return keptTotal;
			}

			@Override
			public String getQueryExecutionId() {
				return results.getQueryExecutionId();
			}
		};
	}

	private boolean isReadable(NodeRef node) {
		for (QName field : queriedFields) {
			if (!canReadField.test(node, field)) {
				return false;
			}
		}
		return true;
	}

	private static Integer lowered(Integer count, int leftOut) {
		return count != null ? Math.max(0, count - leftOut) : null;
	}

	private static void addPrefixedFields(Set<QName> fields, Matcher matcher, NamespacePrefixResolver namespaceResolver) {
		while (matcher.find()) {
			try {
				fields.add(QName.createQName(matcher.group(1), matcher.group(2), namespaceResolver));
			} catch (NamespaceException e) {
				// Not a field: a value or a prefix the repository does not know
			}
		}
	}

	private static void addUriFields(Set<QName> fields, Matcher matcher) {
		while (matcher.find()) {
			fields.add(QName.createQName(matcher.group(1), matcher.group(2)));
		}
	}
}
