package fr.becpg.repo.web.scripts.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;

import org.alfresco.model.ContentModel;
import org.alfresco.service.namespace.DynamicNamespacePrefixResolver;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.junit.Test;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.search.CriterionValues;

/**
 * Unit tests of the reading of the values picked in a facet.
 */
public class FacetSelectionTest {

    private static final String CM = NamespaceService.CONTENT_MODEL_1_0_URI;
    private static final QName PRODUCT_STATE = QName.createQName(BeCPGModel.BECPG_URI, "productState");
    private static final QName SUPPLIERS = QName.createQName(BeCPGModel.BECPG_URI, "suppliers");
    private static final QName MIMETYPE = QName.createQName(CM, "content.mimetype");
    private static final String STATE_KEY = "prop_bcpg_productState";
    private static final String SUPPLIERS_KEY = "prop_bcpg_suppliers_added";
    private static final String TERM_KEY = "prop_cm_name";
    private static final String SUPPLIER_A = "workspace://SpacesStore/a";
    private static final String SUPPLIER_B = "workspace://SpacesStore/b";

    private final DynamicNamespacePrefixResolver namespaces = namespaces();

    private static DynamicNamespacePrefixResolver namespaces() {
        DynamicNamespacePrefixResolver resolver = new DynamicNamespacePrefixResolver();
        resolver.registerNamespace(NamespaceService.CONTENT_MODEL_PREFIX, CM);
        resolver.registerNamespace(BeCPGModel.BECPG_PREFIX, BeCPGModel.BECPG_URI);
        return resolver;
    }

    private static SearchFacetRequest facet(QName field, FacetKind kind) {
        return new SearchFacetRequest(field, kind, "", 5, 1, List.of());
    }

    @Test
    public void theValuesOfAnArrayCriterionAreSelected() {
        Map<String, String> criteria = Map.of(STATE_KEY, CriterionValues.join(List.of("Valid", "=ToValidate")));

        FacetSelection selection = FacetSelection.of(facet(PRODUCT_STATE, FacetKind.VALUES), criteria, namespaces);

        assertTrue(selection.isSelected("Valid"));
        assertTrue(selection.isSelected("ToValidate"));
        assertFalse(selection.isSelected("Archived"));
    }

    @Test
    public void theNodeReferencesOfAnAddedCriterionAreSelected() {
        Map<String, String> criteria = Map.of(SUPPLIERS_KEY, SUPPLIER_A + "," + SUPPLIER_B);

        FacetSelection selection = FacetSelection.of(facet(SUPPLIERS, FacetKind.VALUES), criteria, namespaces);

        assertTrue(selection.isSelected(SUPPLIER_A));
        assertTrue(selection.isSelected(SUPPLIER_B));
    }

    @Test
    public void theNamedCriterionOfAFacetIsRead() {
        FacetSelection selection = FacetSelection.of(facet(MIMETYPE, FacetKind.MIMETYPE), Map.of("prop_mimetype", "application/pdf"), namespaces);

        assertTrue(selection.isSelected("application/pdf"));
    }

    @Test
    public void aFacetWithoutCriterionHasNoSelection() {
        assertFalse(FacetSelection.of(facet(PRODUCT_STATE, FacetKind.VALUES), Map.of(TERM_KEY, "x"), namespaces).hasSelection());
        assertFalse(FacetSelection.of(facet(PRODUCT_STATE, FacetKind.VALUES), null, namespaces).hasSelection());
    }

    @Test
    public void theOtherCriteriaAreKeptWithoutTheFieldOnes() {
        Map<String, String> criteria = Map.of(STATE_KEY, "Valid", SUPPLIERS_KEY, SUPPLIER_A, TERM_KEY, "x");

        FacetSelection selection = FacetSelection.of(facet(PRODUCT_STATE, FacetKind.VALUES), criteria, namespaces);

        assertEquals(Map.of(SUPPLIERS_KEY, SUPPLIER_A, TERM_KEY, "x"), selection.criteriaWithout(criteria));
    }
}
