package fr.becpg.repo.product.formulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Test;

public class IngListParentLoopDetectorTest {

    private static final String STORE_REF_PREFIX = "workspace://SpacesStore/";

    private static final NodeRef FIRST = line("first");
    private static final NodeRef SECOND = line("second");
    private static final NodeRef THIRD = line("third");

    @Test
    public void aTreeWithoutLoopReportsNothing() {
        Map<NodeRef, NodeRef> parentByLine = new LinkedHashMap<>();
        parentByLine.put(FIRST, null);
        parentByLine.put(SECOND, FIRST);
        parentByLine.put(THIRD, SECOND);

        assertTrue(IngListParentLoopDetector.findLinesInParentLoop(parentByLine).isEmpty());
    }

    @Test
    public void twoLinesThatAreEachOtherParentAreReported() {
        Map<NodeRef, NodeRef> parentByLine = new LinkedHashMap<>();
        parentByLine.put(FIRST, SECOND);
        parentByLine.put(SECOND, FIRST);

        assertEquals(Arrays.asList(FIRST, SECOND), IngListParentLoopDetector.findLinesInParentLoop(parentByLine));
    }

    @Test
    public void aLineThatIsItsOwnParentIsReported() {
        Map<NodeRef, NodeRef> parentByLine = new LinkedHashMap<>();
        parentByLine.put(FIRST, FIRST);

        assertEquals(Collections.singletonList(FIRST), IngListParentLoopDetector.findLinesInParentLoop(parentByLine));
    }

    @Test
    public void aLineHangingUnderALoopIsNotReported() {
        Map<NodeRef, NodeRef> parentByLine = new LinkedHashMap<>();
        parentByLine.put(FIRST, SECOND);
        parentByLine.put(SECOND, FIRST);
        parentByLine.put(THIRD, FIRST);

        assertEquals(Arrays.asList(FIRST, SECOND), IngListParentLoopDetector.findLinesInParentLoop(parentByLine));
    }

    @Test
    public void aParentOutsideTheCheckedLinesEndsTheChain() {
        Map<NodeRef, NodeRef> parentByLine = new LinkedHashMap<>();
        parentByLine.put(FIRST, line("calculatedLine"));
        parentByLine.put(SECOND, FIRST);

        assertTrue(IngListParentLoopDetector.findLinesInParentLoop(parentByLine).isEmpty());
    }

    @Test
    public void anEmptyListReportsNothing() {
        assertTrue(IngListParentLoopDetector.findLinesInParentLoop(Collections.emptyMap()).isEmpty());
    }

    private static NodeRef line(String id) {
        return new NodeRef(STORE_REF_PREFIX + id);
    }
}
