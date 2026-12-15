package fr.becpg.repo.search.index;

import static org.junit.Assert.assertEquals;

import java.util.List;

import org.junit.Test;

/**
 * Unit tests of the OpenSearch queries built by {@link IndexQueryFactory}.
 */
public class IndexQueryFactoryTest {

    private static final String SUPPLIERS = "bcpg%3Asuppliers";
    private static final String ING = "bcpg%3AingListIng";
    private static final String QTY = "bcpg%3AingListQtyPerc";
    private static final String ING_LIST = "dl_ingList";
    private static final String NODE_A = "workspace://SpacesStore/a";
    private static final String NODE_B = "workspace://SpacesStore/b";

    @Test
    public void aSingleValueGivesATermQuery() {
        assertEquals("{\"term\":{\"bcpg%3Asuppliers\":{\"value\":\"workspace://SpacesStore/a\"}}}",
                IndexQueryFactory.toQuery(IndexCondition.terms(SUPPLIERS, List.of(NODE_A))).toJsonString());
    }

    @Test
    public void severalValuesGiveATermsQuery() {
        assertEquals("{\"terms\":{\"bcpg%3Asuppliers\":[\"workspace://SpacesStore/a\",\"workspace://SpacesStore/b\"]}}",
                IndexQueryFactory.toQuery(IndexCondition.terms(SUPPLIERS, List.of(NODE_A, NODE_B))).toJsonString());
    }

    @Test
    public void aMissingBoundLeavesTheRangeOpen() {
        assertEquals("{\"range\":{\"bcpg%3AingListQtyPerc\":{\"gte\":\"10\"}}}",
                IndexQueryFactory.toQuery(IndexCondition.range(QTY, "10", "")).toJsonString());
    }

    @Test
    public void aNestedConditionPrefixesTheLineFieldsWithItsPath() {
        IndexCondition line = IndexCondition.nested(ING_LIST, List.of(IndexCondition.terms(ING, List.of(NODE_A)), IndexCondition.range(QTY, "10", "50")));

        assertEquals("{\"nested\":{\"path\":\"dl_ingList\",\"query\":{\"bool\":{\"filter\":["
                + "{\"term\":{\"dl_ingList.bcpg%3AingListIng\":{\"value\":\"workspace://SpacesStore/a\"}}},"
                + "{\"range\":{\"dl_ingList.bcpg%3AingListQtyPerc\":{\"gte\":\"10\",\"lte\":\"50\"}}}]}},\"score_mode\":\"none\"}}",
                IndexQueryFactory.toQuery(line).toJsonString());
    }

    @Test
    public void anAlternativeNeedsOneMatchingCondition() {
        IndexCondition anyOf = IndexCondition.anyOf(List.of(IndexCondition.terms(SUPPLIERS, List.of(NODE_A)), IndexCondition.terms(ING, List.of(NODE_B))));

        assertEquals("{\"bool\":{\"minimum_should_match\":\"1\",\"should\":["
                + "{\"term\":{\"bcpg%3Asuppliers\":{\"value\":\"workspace://SpacesStore/a\"}}},"
                + "{\"term\":{\"bcpg%3AingListIng\":{\"value\":\"workspace://SpacesStore/b\"}}}]}}",
                IndexQueryFactory.toQuery(anyOf).toJsonString());
    }
}
