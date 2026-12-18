package fr.becpg.repo.web.scripts.search;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

import org.alfresco.repo.search.impl.solr.facet.SolrFacetProperties;
import org.alfresco.service.namespace.QName;

/**
 * Lists the facets of a search: the facets configured for the searched type in the beCPG search configuration first,
 * then the filters of the Alfresco Search Manager that are enabled and scoped to the searched site, in the Search
 * Manager order. A field is counted once, under its first entry.
 *
 * @author matthieu
 */
public class SearchFacetRequestFactory {

	/** Most values shown by a facet of the beCPG search configuration. */
	static final int DEFAULT_MAX_VALUES = 15;

	/** Scope of a Search Manager filter restricted to some sites. */
	static final String SCOPED_SITES = "SCOPED_SITES";

	private static final int DEFAULT_HIT_THRESHOLD = 1;

	private static final String NO_DISPLAY_NAME = "";

	private final Function<QName, Optional<FacetKind>> kinds;

	private final Function<FacetKind, List<RangeBucket>> buckets;

	/**
	 * <p>Constructor for SearchFacetRequestFactory.</p>
	 *
	 * @param kinds gives how a field is counted, empty when it cannot be
	 * @param buckets gives the fixed ranges of a kind of facet, empty for a facet of values
	 */
	public SearchFacetRequestFactory(Function<QName, Optional<FacetKind>> kinds, Function<FacetKind, List<RangeBucket>> buckets) {
		this.kinds = kinds;
		this.buckets = buckets;
	}

	/**
	 * Keeps the Search Manager filters a search shows: the enabled ones, those restricted to some sites only when the
	 * search runs in one of them, as the Alfresco faceted search page does.
	 *
	 * @param facets the Search Manager filters, in their display order
	 * @param siteId the site searched, empty or {@code null} for a search across sites
	 * @return the filters shown, in the same order
	 */
	public static List<SolrFacetProperties> inScope(List<SolrFacetProperties> facets, String siteId) {
		List<SolrFacetProperties> shown = new ArrayList<>(facets.size());
		for (SolrFacetProperties facet : facets) {
			if (Boolean.TRUE.equals(facet.isEnabled()) && isInScope(facet, siteId)) {
				shown.add(facet);
			}
		}
		return shown;
	}

	private static boolean isInScope(SolrFacetProperties facet, String siteId) {
		if (!SCOPED_SITES.equals(facet.getScope())) {
			return true;
		}
		return (siteId != null) && (facet.getScopedSites() != null) && facet.getScopedSites().contains(siteId);
	}

	/**
	 * Lists the facets of a search, without duplicate and without the fields that cannot be counted.
	 *
	 * @param typeFields the fields of the beCPG search configuration for the searched type
	 * @param configuredFacets the Search Manager filters shown, see {@link #inScope(List, String)}
	 * @return the facets, in display order
	 */
	public List<SearchFacetRequest> create(List<QName> typeFields, List<SolrFacetProperties> configuredFacets) {
		Map<QName, SearchFacetRequest> requests = new LinkedHashMap<>();
		for (QName field : typeFields) {
			kinds.apply(field).ifPresent(kind -> requests.putIfAbsent(field,
					new SearchFacetRequest(field, kind, NO_DISPLAY_NAME, DEFAULT_MAX_VALUES, DEFAULT_HIT_THRESHOLD, buckets.apply(kind))));
		}
		for (SolrFacetProperties facet : configuredFacets) {
			QName field = facet.getFacetQName();
			if ((field != null) && !requests.containsKey(field)) {
				kinds.apply(field).ifPresent(kind -> requests.put(field, toRequest(facet, kind)));
			}
		}
		return new ArrayList<>(requests.values());
	}

	private SearchFacetRequest toRequest(SolrFacetProperties facet, FacetKind kind) {
		int maxValues = facet.getMaxFilters() > 0 ? facet.getMaxFilters() : DEFAULT_MAX_VALUES;
		int hitThreshold = Math.max(facet.getHitThreshold(), DEFAULT_HIT_THRESHOLD);
		return new SearchFacetRequest(facet.getFacetQName(), kind, Objects.toString(facet.getDisplayName(), NO_DISPLAY_NAME), maxValues, hitThreshold,
				buckets.apply(kind));
	}
}
