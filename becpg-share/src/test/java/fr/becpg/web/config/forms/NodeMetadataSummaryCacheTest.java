package fr.becpg.web.config.forms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.junit.Before;
import org.junit.Test;

/**
 * Covers the parsing of the node metadata response and its reuse within a request.
 *
 * @author matthieu
 */
public class NodeMetadataSummaryCacheTest {

    private static final String PRODUCT_METADATA = """
            {"nodeRef":"workspace://SpacesStore/49023f10","type":"bcpg:finishedProduct",
             "aspects":["cm:titled","bcpg:entityScoreAspect"],
             "properties":{"bcpg:entityScore":"{\\"catalogs\\":[{\\"score\\":100}]}"}}
            """;

    private static final String RAW_MATERIAL_METADATA = """
            {"type":"bcpg:rawMaterial","aspects":["cm:titled"]}
            """;

    private Map<String, Serializable> requestValues;

    @Before
    public void setUp() {
        requestValues = new HashMap<>();
    }

    @Test
    public void readsTypeAndAspects() {
        NodeMetadataSummary summary = NodeMetadataSummary.parse(PRODUCT_METADATA);

        assertEquals("bcpg:finishedProduct", summary.type());
        assertEquals(Set.of("cm:titled", "bcpg:entityScoreAspect"), summary.aspects());
    }

    @Test
    public void readsResponseWithoutAspects() {
        NodeMetadataSummary summary = NodeMetadataSummary.parse("{\"type\":\"cm:folder\"}");

        assertEquals("cm:folder", summary.type());
        assertTrue(summary.aspects().isEmpty());
    }

    @Test
    public void matchesNothingOnInvalidResponse() {
        assertSame(NodeMetadataSummary.EMPTY, NodeMetadataSummary.parse("<html>Session expired</html>"));
    }

    @Test
    public void parsesSameResponseOncePerRequest() {
        NodeMetadataSummary first = NodeMetadataSummaryCache.summaryOf(PRODUCT_METADATA, requestValues);

        assertSame(first, NodeMetadataSummaryCache.summaryOf(PRODUCT_METADATA, requestValues));
    }

    @Test
    public void keepsOneSummaryPerNode() {
        NodeMetadataSummary product = NodeMetadataSummaryCache.summaryOf(PRODUCT_METADATA, requestValues);
        NodeMetadataSummary rawMaterial = NodeMetadataSummaryCache.summaryOf(RAW_MATERIAL_METADATA, requestValues);

        assertNotSame(product, rawMaterial);
        assertEquals("bcpg:rawMaterial", rawMaterial.type());
    }

    @Test
    public void doesNotShareSummariesBetweenRequests() {
        NodeMetadataSummary first = NodeMetadataSummaryCache.summaryOf(PRODUCT_METADATA, requestValues);

        assertNotSame(first, NodeMetadataSummaryCache.summaryOf(PRODUCT_METADATA, new HashMap<>()));
    }

    @Test
    public void nodeTypeEvaluatorMatchesExactType() {
        CachedNodeTypeEvaluator evaluator = new CachedNodeTypeEvaluator();

        assertTrue(evaluator.checkJsonAgainstCondition("bcpg:finishedProduct", PRODUCT_METADATA));
        assertFalse(evaluator.checkJsonAgainstCondition("bcpg:product", PRODUCT_METADATA));
    }

    @Test
    public void aspectEvaluatorMatchesPresentAspect() {
        CachedAspectEvaluator evaluator = new CachedAspectEvaluator();

        assertTrue(evaluator.checkJsonAgainstCondition("bcpg:entityScoreAspect", PRODUCT_METADATA));
        assertFalse(evaluator.checkJsonAgainstCondition("cm:versionable", PRODUCT_METADATA));
    }
}
