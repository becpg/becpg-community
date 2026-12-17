package fr.becpg.repo.web.scripts.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.search.impl.solr.facet.SolrFacetProperties;
import org.alfresco.service.namespace.QName;
import org.junit.Test;

/**
 * Unit tests of the facet list {@link SearchFacetRequestFactory} merges from the beCPG search configuration and the
 * Search Manager.
 */
public class SearchFacetRequestFactoryTest {

	private static final String BCPG = "http://www.bcpg.fr/model/becpg/1.0";
	private static final QName STATE = QName.createQName(BCPG, "productState");
	private static final QName UNKNOWN = QName.createQName(BCPG, "unknown");
	private static final QName MIMETYPE = QName.createQName(ContentModel.PROP_CONTENT.getNamespaceURI(), "content.mimetype");
	private static final String SITE = "simulation";
	private static final String FORMATS = "faceted-search.facet-menu.facet.formats";
	private static final List<RangeBucket> DATE_BUCKETS = List.of(new RangeBucket("NOW|", "Today", 0L, Long.MAX_VALUE));

	private final SearchFacetRequestFactory factory = new SearchFacetRequestFactory(SearchFacetRequestFactoryTest::kindOf,
			kind -> kind == FacetKind.DATE ? DATE_BUCKETS : List.of());

	private static Optional<FacetKind> kindOf(QName field) {
		if (UNKNOWN.equals(field)) {
			return Optional.empty();
		}
		if (ContentModel.PROP_CREATED.equals(field)) {
			return Optional.of(FacetKind.DATE);
		}
		return Optional.of(MIMETYPE.equals(field) ? FacetKind.MIMETYPE : FacetKind.VALUES);
	}

	private static SolrFacetProperties.Builder filter(String filterId, QName field) {
		return new SolrFacetProperties.Builder().filterID(filterId).facetQName(field).displayName(FORMATS).maxFilters(5).hitThreshold(2)
				.scope("ALL").isEnabled(true);
	}

	@Test
	public void theTypeFacetsComeFirstThenTheSearchManagerOnesInTheirOrder() {
		List<SearchFacetRequest> requests = factory.create(List.of(STATE),
				List.of(filter("filter_created", ContentModel.PROP_CREATED).build(), filter("filter_mimetype", MIMETYPE).build()));

		assertEquals(List.of(STATE, ContentModel.PROP_CREATED, MIMETYPE), requests.stream().map(SearchFacetRequest::field).toList());
	}

	@Test
	public void aFieldIsCountedOnceUnderItsFirstEntry() {
		List<SearchFacetRequest> requests = factory.create(List.of(STATE), List.of(filter("filter_state", STATE).build()));

		assertEquals(1, requests.size());
		assertEquals("", requests.get(0).displayName());
		assertEquals(SearchFacetRequestFactory.DEFAULT_MAX_VALUES, requests.get(0).maxValues());
	}

	@Test
	public void aSearchManagerFacetKeepsItsTitleAndLimits() {
		SearchFacetRequest request = factory.create(List.of(), List.of(filter("filter_mimetype", MIMETYPE).build())).get(0);

		assertEquals(FacetKind.MIMETYPE, request.kind());
		assertEquals(FORMATS, request.displayName());
		assertEquals(5, request.maxValues());
		assertEquals(2, request.hitThreshold());
	}

	@Test
	public void aDateFacetCarriesTheDateRanges() {
		SearchFacetRequest request = factory.create(List.of(), List.of(filter("filter_created", ContentModel.PROP_CREATED).build())).get(0);

		assertEquals(DATE_BUCKETS, request.buckets());
	}

	@Test
	public void aFieldThatCannotBeCountedIsLeftOut() {
		assertTrue(factory.create(List.of(UNKNOWN), List.of(filter("filter_unknown", UNKNOWN).build())).isEmpty());
	}

	@Test
	public void aMissingMaxFiltersOrHitThresholdFallsBackOnTheDefaults() {
		SolrFacetProperties facet = filter("filter_state", STATE).maxFilters(0).hitThreshold(0).build();

		SearchFacetRequest request = factory.create(List.of(), List.of(facet)).get(0);

		assertEquals(SearchFacetRequestFactory.DEFAULT_MAX_VALUES, request.maxValues());
		assertEquals(1, request.hitThreshold());
	}

	@Test
	public void aDisabledFilterIsNotShown() {
		SolrFacetProperties disabled = filter("filter_state", STATE).isEnabled(false).build();

		assertTrue(SearchFacetRequestFactory.inScope(List.of(disabled), SITE).isEmpty());
	}

	@Test
	public void aFilterOfAllSitesOrWithoutScopeIsShownEverywhere() {
		SolrFacetProperties all = filter("filter_all", STATE).build();
		SolrFacetProperties none = filter("filter_none", MIMETYPE).scope(null).build();

		assertEquals(List.of(all, none), SearchFacetRequestFactory.inScope(List.of(all, none), null));
	}

	@Test
	public void aFilterScopedToSomeSitesIsShownInThoseSitesOnly() {
		SolrFacetProperties scoped = filter("filter_scoped", STATE).scope(SearchFacetRequestFactory.SCOPED_SITES).scopedSites(Set.of(SITE)).build();

		assertEquals(List.of(scoped), SearchFacetRequestFactory.inScope(List.of(scoped), SITE));
		assertTrue(SearchFacetRequestFactory.inScope(List.of(scoped), "other").isEmpty());
		assertTrue(SearchFacetRequestFactory.inScope(List.of(scoped), "").isEmpty());
		assertTrue(SearchFacetRequestFactory.inScope(List.of(scoped), null).isEmpty());
	}
}
