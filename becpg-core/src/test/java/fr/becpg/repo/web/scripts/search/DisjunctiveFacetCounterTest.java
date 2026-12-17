package fr.becpg.repo.web.scripts.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.alfresco.service.namespace.DynamicNamespacePrefixResolver;
import org.alfresco.service.namespace.QName;
import org.junit.Test;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.search.CriterionValues;
import fr.becpg.repo.web.scripts.search.DisjunctiveFacetCounter.CountedFacet;

/**
 * Unit tests of the counting of the facets whose values are picked.
 */
public class DisjunctiveFacetCounterTest {

    private static final QName PRODUCT_STATE = QName.createQName(BeCPGModel.BECPG_URI, "productState");
    private static final QName PLANT = QName.createQName(BeCPGModel.BECPG_URI, "plant");
    private static final String STATE_KEY = "prop_bcpg_productState";
    private static final String PLANT_KEY = "prop_bcpg_plant";
    private static final String VALID = "Valid";
    private static final String TO_VALIDATE = "ToValidate";
    private static final String ARCHIVED = "Archived";
    private static final String PLANT_A = "PlantA";

    private final SearchFacetRequest stateFacet = new SearchFacetRequest(PRODUCT_STATE, FacetKind.VALUES, "", 5, 1, List.of());
    private final SearchFacetRequest plantFacet = new SearchFacetRequest(PLANT, FacetKind.VALUES, "", 5, 1, List.of());
    private final List<Map<String, String>> searchedCriteria = new ArrayList<>();

    private static DynamicNamespacePrefixResolver namespaces() {
        DynamicNamespacePrefixResolver resolver = new DynamicNamespacePrefixResolver();
        resolver.registerNamespace(BeCPGModel.BECPG_PREFIX, BeCPGModel.BECPG_URI);
        return resolver;
    }

    private static Optional<SearchFacetCounter.Facet> facetOf(SearchFacetRequest request, String... values) {
        List<SearchFacetCounter.FacetValue> facetValues = new ArrayList<>();
        for (String value : values) {
            facetValues.add(new SearchFacetCounter.FacetValue(value, value, 1));
        }
        return Optional.of(new SearchFacetCounter.Facet(request, facetValues));
    }

    private DisjunctiveFacetCounter counter(Map<String, String> criteria, DisjunctiveFacetCounter.CriteriaSearch criteriaSearch) {
        return new DisjunctiveFacetCounter(criteria, namespaces(), request -> facetOf(request, VALID), criteriaSearch);
    }

    private Optional<SearchFacetCounter.Facet> searchAllStates(Map<String, String> criteria, SearchFacetRequest request) {
        searchedCriteria.add(criteria);
        return facetOf(request, VALID, TO_VALIDATE, ARCHIVED);
    }

    @Test
    public void aFacetWithoutPickedValueIsCountedOverTheResults() {
        List<CountedFacet> facets = counter(Map.of(), this::searchAllStates).count(List.of(stateFacet));

        assertEquals(1, facets.get(0).facet().values().size());
        assertTrue(searchedCriteria.isEmpty());
        assertFalse(facets.get(0).selection().hasSelection());
    }

    @Test
    public void aFacetWithPickedValuesIsCountedWithoutItsOwnCriterionOnly() {
        Map<String, String> criteria = Map.of(STATE_KEY, CriterionValues.join(List.of(VALID, TO_VALIDATE)), PLANT_KEY, PLANT_A);

        List<CountedFacet> facets = counter(criteria, this::searchAllStates).count(List.of(stateFacet));

        assertEquals(List.of(Map.of(PLANT_KEY, PLANT_A)), searchedCriteria);
        assertEquals(3, facets.get(0).facet().values().size());
        assertTrue(facets.get(0).selection().isSelected(TO_VALIDATE));
        assertFalse(facets.get(0).selection().isSelected(ARCHIVED));
    }

    @Test
    public void oneSearchIsRunPerFacetWithPickedValues() {
        Map<String, String> criteria = Map.of(STATE_KEY, VALID);

        counter(criteria, this::searchAllStates).count(List.of(stateFacet, plantFacet));

        assertEquals(1, searchedCriteria.size());
    }

    @Test
    public void aFailedSearchFallsBackOnTheResults() {
        DisjunctiveFacetCounter counter = counter(Map.of(STATE_KEY, VALID), (criteria, request) -> {
            throw new IllegalStateException("index unavailable");
        });

        List<CountedFacet> facets = counter.count(List.of(stateFacet));

        assertEquals(List.of(VALID), List.of(facets.get(0).facet().values().get(0).value()));
        assertTrue(facets.get(0).selection().isSelected(VALID));
    }
}
