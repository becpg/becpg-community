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
 * counts can come from the index instead ({@link #toFacet(SearchFacetRequest, List)}), labelled and ordered the
 * same way.
 *
 * A date or size facet counts fixed ranges instead of values, in the order of its ranges. A facet of values leaves out
 * the dates, one value per day making no useful filter, and a node reference without label, a deleted or unreadable
 * node still referenced by some results: its raw reference would mean nothing to the user. Each facet keeps the values
 * reaching its hit threshold, at most its maximum number of values.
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
	 * The values found for one facet, the most frequent first, or its ranges in their order.
	 *
	 * @param request the facet asked
	 * @param values its values
	 */
	public record Facet(SearchFacetRequest request, List<FacetValue> values) {

		/**
		 * Gives the field counted.
		 *
		 * @return the property, association or content field
		 */
		public QName field() {
			return request.field();
		}
	}

	private static final Pattern BARE_UUID = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

	private final BiFunction<NodeRef, QName, Serializable> valueReader;

	private final BiFunction<QName, Serializable, String> labelResolver;

	/**
	 * <p>Constructor for SearchFacetCounter.</p>
	 *
	 * @param valueReader reads the value of a field on a node: a property, or the mimetype or size of a content
	 * @param labelResolver gives the label of a value of a field
	 */
	public SearchFacetCounter(BiFunction<NodeRef, QName, Serializable> valueReader, BiFunction<QName, Serializable, String> labelResolver) {
		this.valueReader = valueReader;
		this.labelResolver = labelResolver;
	}

	/**
	 * Counts the values, or the ranges, of a facet over the nodes.
	 *
	 * @param nodes the nodes found by the search
	 * @param request the facet to count
	 * @return the facet, empty when no value reaches its hit threshold
	 */
	public Optional<Facet> count(List<NodeRef> nodes, SearchFacetRequest request) {
		List<FacetValue> values = request.kind().isRange() ? countRanges(nodes, request) : countField(nodes, request);
		return shownFacet(request, values);
	}

	/**
	 * Builds a facet from the values, or the ranges, the index counted.
	 *
	 * @param request the facet asked
	 * @param buckets the values or range keys and their counts, as returned by the index
	 * @return the facet, empty when no value reaches its hit threshold
	 */
	public Optional<Facet> toFacet(SearchFacetRequest request, List<FacetBucket> buckets) {
		if (request.kind().isRange()) {
			Map<String, Integer> counts = new LinkedHashMap<>();
			for (FacetBucket bucket : buckets) {
				counts.put(bucket.value(), (int) bucket.count());
			}
			return shownFacet(request, toRangeValues(request, counts));
		}
		Map<String, Integer> counts = new LinkedHashMap<>();
		Map<String, Serializable> rawValues = new LinkedHashMap<>();
		for (FacetBucket bucket : buckets) {
			if (!bucket.value().isBlank()) {
				String value = toNodeRefIfUuid(bucket.value());
				counts.put(value, (int) bucket.count());
				rawValues.put(value, toValue(value));
			}
		}
		return shownFacet(request, toFacetValues(request, counts, rawValues));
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

	private static Optional<Facet> shownFacet(SearchFacetRequest request, List<FacetValue> values) {
		List<FacetValue> shown = new ArrayList<>(values.size());
		for (FacetValue value : values) {
			if ((value.count() >= request.hitThreshold()) && (shown.size() < request.maxValues())) {
				shown.add(value);
			}
		}
		return shown.isEmpty() ? Optional.empty() : Optional.of(new Facet(request, shown));
	}

	private List<FacetValue> countField(List<NodeRef> nodes, SearchFacetRequest request) {
		Map<String, Integer> counts = new LinkedHashMap<>();
		Map<String, Serializable> rawValues = new LinkedHashMap<>();
		for (NodeRef node : nodes) {
			for (Serializable value : valuesOf(valueReader.apply(node, request.field()))) {
				String key = value.toString();
				counts.merge(key, 1, Integer::sum);
				rawValues.putIfAbsent(key, value);
			}
		}
		return toFacetValues(request, counts, rawValues);
	}

	private List<FacetValue> toFacetValues(SearchFacetRequest request, Map<String, Integer> counts, Map<String, Serializable> rawValues) {
		List<FacetValue> values = new ArrayList<>(counts.size());
		for (Map.Entry<String, Integer> entry : counts.entrySet()) {
			Serializable rawValue = rawValues.get(entry.getKey());
			String label = labelResolver.apply(request.field(), rawValue);
			if (hasText(label)) {
				values.add(new FacetValue(entry.getKey(), label, entry.getValue()));
			} else if (!(rawValue instanceof NodeRef)) {
				values.add(new FacetValue(entry.getKey(), rawValue.toString(), entry.getValue()));
			}
		}
		values.sort(Comparator.comparingInt(FacetValue::count).reversed().thenComparing(FacetValue::label, String.CASE_INSENSITIVE_ORDER));
		return values;
	}

	/**
	 * Counts the nodes having a value in each range, a node with several values once per range.
	 */
	private List<FacetValue> countRanges(List<NodeRef> nodes, SearchFacetRequest request) {
		Map<String, Integer> counts = new LinkedHashMap<>();
		for (NodeRef node : nodes) {
			List<Long> values = rangeValuesOf(valueReader.apply(node, request.field()));
			for (RangeBucket bucket : request.buckets()) {
				if (containsAny(bucket, values)) {
					counts.merge(bucket.value(), 1, Integer::sum);
				}
			}
		}
		return toRangeValues(request, counts);
	}

	private static boolean containsAny(RangeBucket bucket, List<Long> values) {
		for (Long value : values) {
			if (bucket.contains(value)) {
				return true;
			}
		}
		return false;
	}

	private static List<FacetValue> toRangeValues(SearchFacetRequest request, Map<String, Integer> counts) {
		List<FacetValue> values = new ArrayList<>(request.buckets().size());
		for (RangeBucket bucket : request.buckets()) {
			int count = counts.getOrDefault(bucket.value(), 0);
			if (count > 0) {
				values.add(new FacetValue(bucket.value(), bucket.label(), count));
			}
		}
		return values;
	}

	private static boolean hasText(String label) {
		return (label != null) && !label.isBlank();
	}

	/**
	 * Flattens a date or number value into the values to place in ranges: epoch milliseconds for a date.
	 */
	private static List<Long> rangeValuesOf(Serializable value) {
		List<Long> values = new ArrayList<>();
		for (Object element : elementsOf(value)) {
			if (element instanceof Date date) {
				values.add(date.getTime());
			} else if (element instanceof Number number) {
				values.add(number.longValue());
			}
		}
		return values;
	}

	/**
	 * Flattens a property value into the values to count: each element of a multiple value, none
	 * for an empty value or a date.
	 */
	private static List<Serializable> valuesOf(Serializable value) {
		List<Serializable> values = new ArrayList<>();
		for (Object element : elementsOf(value)) {
			addCountable(values, element);
		}
		return values;
	}

	private static Collection<?> elementsOf(Serializable value) {
		if (value instanceof Collection<?> collection) {
			return collection;
		}
		return value == null ? List.of() : List.of(value);
	}

	private static void addCountable(List<Serializable> values, Object value) {
		if (value instanceof Serializable serializable && !(value instanceof Date) && !value.toString().isBlank()) {
			values.add(serializable);
		}
	}
}
