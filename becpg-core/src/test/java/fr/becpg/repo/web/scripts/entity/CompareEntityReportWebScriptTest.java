package fr.becpg.repo.web.scripts.entity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertThrows;

import java.util.ArrayList;
import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Test;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptException;

/**
 * Unit tests for the entities read by {@link CompareEntityReportWebScript} (#38474).
 */
public class CompareEntityReportWebScriptTest {

    private static final String NODE_REF_PREFIX = "workspace://SpacesStore/entity";

    @Test
    public void readsTheEntitiesInTheirOrder() {
        List<NodeRef> entities = CompareEntityReportWebScript.parseEntities(NODE_REF_PREFIX + "1," + NODE_REF_PREFIX + "2");

        assertEquals(List.of(new NodeRef(NODE_REF_PREFIX + "1"), new NodeRef(NODE_REF_PREFIX + "2")), entities);
    }

    @Test
    public void readsNoEntityWhenNoneIsGiven() {
        assertTrue(CompareEntityReportWebScript.parseEntities(null).isEmpty());
        assertTrue(CompareEntityReportWebScript.parseEntities("").isEmpty());
    }

    @Test
    public void acceptsTenEntities() {
        assertEquals(10, CompareEntityReportWebScript.parseEntities(joinNodeRefs(10)).size());
    }

    @Test
    public void refusesMoreThanTenEntities() {
        String elevenEntities = joinNodeRefs(11);

        WebScriptException exception = assertThrows(WebScriptException.class, () -> CompareEntityReportWebScript.parseEntities(elevenEntities));

        assertEquals(Status.STATUS_BAD_REQUEST, exception.getStatus());
    }

    private static String joinNodeRefs(int count) {
        List<String> nodeRefs = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            nodeRefs.add(NODE_REF_PREFIX + i);
        }
        return String.join(",", nodeRefs);
    }
}
