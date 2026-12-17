package fr.becpg.repo.web.scripts.search;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.regex.Pattern;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.StoreRef;
import org.alfresco.service.namespace.QName;

import fr.becpg.repo.search.index.FacetBucket;

/**
 * Counts, over the nodes a search found, how many carry each value of a few properties. The counts
 * are made on the result list itself rather than asked to the index, so they hold whatever served
 * the search (database, index, or a filter applied afterwards). On the Elasticsearch subsystem the
 * counts can come from the index instead ({@link #toFacet(QName, List)}), labelled and ordered the
 * same way.
 *
 * Dates are left out: one value per day makes no useful filter. So is a node reference without label, a deleted or
 * unreadable node still referenced by some results: its raw reference would mean nothing to the user.
 *
 * @author matthieu
 */
public final class SearchFacetCounter {

	/**
	 * One value of a facet.
	 *
	 * @param value the value, as the search criteria expect it
	 * @param label the value as shown to the user
	 * @param count the number of nodes carrying it
	 */
	public record FacetValue(String value, String label, int count) {
	}

	/**
	 * The values found for one property, the most frequent first.
	 *
	 * @param field the property
	 * @param values its values
	 */
	public record Facet(QName field, List<FacetValue> values) {
	}

	private static final Pattern BARE_UUID = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

	private final BiFunction<NodeRef, QName, Serializable> valueReader;

	private final BiFunction<QName, Serializable, String> labelResolver;

	private final int maxValues;

	/**
	 * <p>Constructor for SearchFacetCounter.</p>
	 *
	 * @param valueReader reads the value of a property on a node
	 * @param labelResolver gives the label of a value of a property
	 * @param maxValues the most values kept per facet
	 */
	public SearchFacetCounter(BiFunction<NodeRef, QName, Serializable> valueReader, BiFunction<QName, Serializable, String> labelResolver,
			int maxValues) {
		this.valueReader = valueReader;
		this.labelResolver = labelResolver;
		this.maxValues = maxValues;
	}

	/**
	 * Counts the values of the given properties over the nodes.
	 *
	 * @param nodes the nodes found by the search
	 * @param fields the properties to count
	 * @return one facet per property having at least one value
	 */
	public List<Facet> count(List<NodeRef> nodes, List<QName> fields) {
		List<Facet> facets = new ArrayList<>(fields.size());
		for (QName field : fields) {
			List<FacetValue> values = countField(nodes, field);
			if (!values.isEmpty()) {
				facets.add(new Facet(field, values));
			}
		}
		return facets;
	}

	/**
	 * Builds the facet of a field from the values the index counted.
	 *
	 * @param field the property or association
	 * @param buckets the values and their counts, as returned by the index
	 * @return the facet, empty when no value was counted
	 */
	public Optional<Facet> toFacet(QName field, List<FacetBucket> buckets) {
		Map<String, Integer> counts = new LinkedHashMap<>();
		Map<String, Serializable> rawValues = new LinkedHashMap<>();
		for (FacetBucket bucket : buckets) {
			if (!bucket.value().isBlank()) {
				String value = toNodeRefIfUuid(bucket.value());
				counts.put(value, (int) bucket.count());
				rawValues.put(value, toValue(value));
			}
		}
		return counts.isEmpty() ? Optional.empty() : Optional.of(new Facet(field, toFacetValues(field, counts, rawValues)));
	}

	/**
	 * The index stores the d:noderef and d:category properties as bare uuids, whereas the Java counting and the facet
	 * filters of the UI use full node references.
	 */
	static String toNodeRefIfUuid(String indexValue) {
		return BARE_UUID.matcher(indexValue).matches() ? new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, indexValue).toString()
				: indexValue;
	}

	private static Serializable toValue(String indexValue) {
		return NodeRef.isNodeRef(indexValue) ? new NodeRef(indexValue) : indexValue;
	}

	private List<FacetValue> countField(List<NodeRef> nodes, QName field) {
		Map<String, Integer> counts = new LinkedHashMap<>();
		Map<String, Serializable> rawValues = new LinkedHashMap<>();
		for (NodeRef node : nodes) {
			for (Serializable value : valuesOf(valueReader.apply(node, field))) {
				String key = value.toString();
				counts.merge(key, 1, Integer::sum);
				rawValues.putIfAbsent(key, value);
			}
		}
		return toFacetValues(field, counts, rawValues);
	}

	private List<FacetValue> toFacetValues(QName field, Map<String, Integer> counts, Map<String, Serializable> rawValues) {
		List<FacetValue> values = new ArrayList<>(counts.size());
		for (Map.Entry<String, Integer> entry : counts.entrySet()) {
			Serializable rawValue = rawValues.get(entry.getKey());
			String label = labelResolver.apply(field, rawValue);
			if (hasText(label)) {
				values.add(new FacetValue(entry.getKey(), label, entry.getValue()));
			} else if (!(rawValue instanceof NodeRef)) {
				values.add(new FacetValue(entry.getKey(), rawValue.toString(), entry.getValue()));
			}
		}
		values.sort(Comparator.comparingInt(FacetValue::count).reversed().thenComparing(FacetValue::label, String.CASE_INSENSITIVE_ORDER));
		return values.size() > maxValues ? new ArrayList<>(values.subList(0, maxValues)) : values;
	}

	private static boolean hasText(String label) {
		return (label != null) && !label.isBlank();
	}

	/**
	 * Flattens a property value into the values to count: each element of a multiple value, none
	 * for an empty value or a date.
	 */
	private static List<Serializable> valuesOf(Serializable value) {
		List<Serializable> values = new ArrayList<>();
		if (value instanceof Collection<?> collection) {
			for (Object element : collection) {
				addCountable(values, element);
			}
		} else {
			addCountable(values, value);
		}
		return values;
	}

	private static void addCountable(List<Serializable> values, Object value) {
		if (value instanceof Serializable serializable && !(value instanceof Date) && !value.toString().isBlank()) {
			values.add(serializable);
		}
	}
}
