package fr.becpg.repo.web.scripts.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.StoreRef;
import org.alfresco.service.namespace.QName;
import org.junit.Test;

import fr.becpg.repo.search.index.FacetBucket;

/**
 * Unit tests of {@link SearchFacetCounter}.
 */
public class SearchFacetCounterTest {

	private static final String NAMESPACE = "http://www.bcpg.fr/model/becpg/1.0";
	private static final QName STATE = QName.createQName(NAMESPACE, "productState");
	private static final QName CLIENTS = QName.createQName(NAMESPACE, "clients");
	private static final QName MODIFIED = QName.createQName(NAMESPACE, "modified");
	private static final String VALID = "Valid";
	private static final String SIMULATION = "Simulation";
	private static final String VALID_LABEL = "Validé";
	private static final String DELETED_FAMILY_UUID = "17e76bd8-184e-4960-9722-ede4dbb39389";
	private static final String FAMILY_LABEL = "Quiches";
	private static final long NOW = 1_000_000L;
	private static final RangeBucket LAST_WEEK = new RangeBucket("NOW-7DAY|", "Last 7 days", NOW - 7, Long.MAX_VALUE);
	private static final RangeBucket OLDER = new RangeBucket("|NOW-1YEAR", "Older", Long.MIN_VALUE, NOW - 365);

	private final Map<NodeRef, Map<QName, Serializable>> properties = new HashMap<>();

	private NodeRef node(QName field, Serializable value) {
		NodeRef nodeRef = new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, "node-" + properties.size());
		Map<QName, Serializable> values = new HashMap<>();
		values.put(field, value);
		properties.put(nodeRef, values);
		return nodeRef;
	}

	private final SearchFacetCounter counter = new SearchFacetCounter((nodeRef, field) -> properties.get(nodeRef).get(field),
			(field, value) -> VALID.equals(value) ? VALID_LABEL : null);

	private static SearchFacetRequest values(QName field, int maxValues) {
		return new SearchFacetRequest(field, FacetKind.VALUES, "", maxValues, 1, List.of());
	}

	private static SearchFacetRequest values(QName field) {
		return values(field, 10);
	}

	private static SearchFacetRequest ranges(QName field) {
		return new SearchFacetRequest(field, FacetKind.DATE, "", 10, 1, List.of(LAST_WEEK, OLDER));
	}

	@Test
	public void testCountsValuesMostFrequentFirst() {
		List<NodeRef> nodes = List.of(node(STATE, SIMULATION), node(STATE, VALID), node(STATE, VALID));

		List<SearchFacetCounter.FacetValue> values = counter.count(nodes, values(STATE)).orElseThrow().values();

		assertEquals(VALID, values.get(0).value());
		assertEquals(2, values.get(0).count());
		assertEquals(SIMULATION, values.get(1).value());
	}

	@Test
	public void testUsesTheLabelAndFallsBackOnTheValue() {
		List<NodeRef> nodes = List.of(node(STATE, VALID), node(STATE, VALID), node(STATE, SIMULATION));

		List<SearchFacetCounter.FacetValue> values = counter.count(nodes, values(STATE)).orElseThrow().values();

		assertEquals(VALID_LABEL, values.get(0).label());
		assertEquals(SIMULATION, values.get(1).label());
	}

	@Test
	public void testCountsEachElementOfAMultipleValue() {
		ArrayList<String> clients = new ArrayList<>(List.of("A", "B"));
		List<NodeRef> nodes = List.of(node(CLIENTS, clients), node(CLIENTS, new ArrayList<>(List.of("A"))));

		List<SearchFacetCounter.FacetValue> values = counter.count(nodes, values(CLIENTS)).orElseThrow().values();

		assertEquals(2, values.size());
		assertEquals("A", values.get(0).value());
		assertEquals(2, values.get(0).count());
	}

	@Test
	public void testLeavesOutDatesEmptyValuesAndEmptyFacets() {
		List<NodeRef> nodes = List.of(node(MODIFIED, new Date()), node(STATE, ""), node(STATE, null));

		assertTrue(counter.count(nodes, values(MODIFIED)).isEmpty());
		assertTrue(counter.count(nodes, values(STATE)).isEmpty());
	}

	@Test
	public void testKeepsAtMostTheGivenNumberOfValues() {
		List<NodeRef> nodes = List.of(node(STATE, "a"), node(STATE, "b"), node(STATE, "c"));

		assertEquals(2, counter.count(nodes, values(STATE, 2)).orElseThrow().values().size());
	}

	@Test
	public void testBuildsAFacetFromTheIndexBucketsLabelledAndSorted() {
		List<FacetBucket> buckets = List.of(new FacetBucket(SIMULATION, 1L), new FacetBucket(VALID, 4L));

		List<SearchFacetCounter.FacetValue> values = counter.toFacet(values(STATE), buckets).orElseThrow().values();

		assertEquals(VALID, values.get(0).value());
		assertEquals(VALID_LABEL, values.get(0).label());
		assertEquals(4, values.get(0).count());
		assertEquals(SIMULATION, values.get(1).label());
	}

	@Test
	public void testGivesNoFacetWhenTheIndexCountedNoValue() {
		assertTrue(counter.toFacet(values(CLIENTS), List.of(new FacetBucket(" ", 2L))).isEmpty());
	}

	@Test
	public void testLeavesOutANodeWithoutLabelFromTheIndexBuckets() {
		List<FacetBucket> buckets = List.of(new FacetBucket(DELETED_FAMILY_UUID, 11L), new FacetBucket(VALID, 4L));

		List<SearchFacetCounter.FacetValue> values = counter.toFacet(values(STATE), buckets).orElseThrow().values();

		assertEquals(1, values.size());
		assertEquals(VALID, values.get(0).value());
	}

	@Test
	public void testLeavesOutANodeWithoutLabelFromTheCountedResults() {
		NodeRef deletedFamily = new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, DELETED_FAMILY_UUID);
		List<NodeRef> nodes = List.of(node(STATE, deletedFamily), node(STATE, SIMULATION));

		List<SearchFacetCounter.FacetValue> values = counter.count(nodes, values(STATE)).orElseThrow().values();

		assertEquals(1, values.size());
		assertEquals(SIMULATION, values.get(0).value());
	}

	@Test
	public void testKeepsANodeThatHasALabel() {
		NodeRef family = new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, DELETED_FAMILY_UUID);
		SearchFacetCounter familyCounter = new SearchFacetCounter((nodeRef, field) -> null,
				(field, value) -> family.equals(value) ? FAMILY_LABEL : null);

		List<SearchFacetCounter.FacetValue> values = familyCounter.toFacet(values(STATE), List.of(new FacetBucket(DELETED_FAMILY_UUID, 2L)))
				.orElseThrow().values();

		assertEquals(FAMILY_LABEL, values.get(0).label());
	}

	@Test
	public void testBareUuidFromTheIndexBecomesANodeRef() {
		assertEquals("workspace://SpacesStore/54ac3995-c40b-4e4c-ac39-95c40bbe4c36",
				SearchFacetCounter.toNodeRefIfUuid("54ac3995-c40b-4e4c-ac39-95c40bbe4c36"));
		assertEquals("Simulation", SearchFacetCounter.toNodeRefIfUuid("Simulation"));
	}

	@Test
	public void testHidesTheValuesBelowTheHitThreshold() {
		List<NodeRef> nodes = List.of(node(STATE, VALID), node(STATE, VALID), node(STATE, SIMULATION));
		SearchFacetRequest request = new SearchFacetRequest(STATE, FacetKind.VALUES, "", 10, 2, List.of());

		List<SearchFacetCounter.FacetValue> values = counter.count(nodes, request).orElseThrow().values();

		assertEquals(1, values.size());
		assertEquals(VALID, values.get(0).value());
	}

	@Test
	public void testCountsTheDatesInEveryRangeHoldingThemInTheRangeOrder() {
		List<NodeRef> nodes = List.of(node(MODIFIED, new Date(NOW - 1)), node(MODIFIED, new Date(NOW - 400)), node(MODIFIED, new Date(NOW - 2)));

		List<SearchFacetCounter.FacetValue> values = counter.count(nodes, ranges(MODIFIED)).orElseThrow().values();

		assertEquals(List.of(new SearchFacetCounter.FacetValue(LAST_WEEK.value(), LAST_WEEK.label(), 2),
				new SearchFacetCounter.FacetValue(OLDER.value(), OLDER.label(), 1)), values);
	}

	@Test
	public void testLeavesOutTheEmptyRanges() {
		List<NodeRef> nodes = List.of(node(MODIFIED, new Date(NOW - 1)), node(MODIFIED, null));

		List<SearchFacetCounter.FacetValue> values = counter.count(nodes, ranges(MODIFIED)).orElseThrow().values();

		assertEquals(1, values.size());
		assertEquals(LAST_WEEK.value(), values.get(0).value());
	}

	@Test
	public void testCountsANumberInTheRangeHoldingIt() {
		SearchFacetRequest request = new SearchFacetRequest(CLIENTS, FacetKind.SIZE, "", 10, 1,
				List.of(new RangeBucket("0|10", "Small", 0L, 10L), new RangeBucket("10|", "Big", 10L, Long.MAX_VALUE)));

		List<SearchFacetCounter.FacetValue> values = counter.count(List.of(node(CLIENTS, 10L)), request).orElseThrow().values();

		assertEquals("10|", values.get(0).value());
	}

	@Test
	public void testBuildsARangeFacetFromTheIndexBucketsInTheRangeOrder() {
		List<FacetBucket> buckets = List.of(new FacetBucket(OLDER.value(), 3L), new FacetBucket(LAST_WEEK.value(), 5L));

		List<SearchFacetCounter.FacetValue> values = counter.toFacet(ranges(MODIFIED), buckets).orElseThrow().values();

		assertEquals(LAST_WEEK.label(), values.get(0).label());
		assertEquals(5, values.get(0).count());
		assertEquals(OLDER.value(), values.get(1).value());
	}

	@Test
	public void testGivesNoRangeFacetWhenEveryRangeIsEmpty() {
		assertTrue(counter.toFacet(ranges(MODIFIED), List.of(new FacetBucket(LAST_WEEK.value(), 0L))).isEmpty());
	}
}
