package org.alfresco.repo.domain.node.ibatis;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.repo.domain.node.NodePropertyEntity;
import org.alfresco.repo.domain.node.NodePropertyKey;
import org.alfresco.repo.domain.node.NodePropertyValue;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mybatis.spring.SqlSessionTemplate;

/**
 * Unit tests for {@link MultiRowInsertNodeDAOImpl}.
 */
public class MultiRowInsertNodeDAOImplTest {

    private static final String INSERT_NODE_PROPERTIES = "alfresco.node.insert_NodeProperties";

    private static final Long NODE_ID = 42L;

    private static final String VALUE_PREFIX = "value-";

    private final SqlSessionTemplate template = mock(SqlSessionTemplate.class);

    private final MultiRowInsertNodeDAOImpl nodeDAO = newNodeDAO();

    @Test
    public void writesNothingForANodeWithoutProperty() {
        nodeDAO.insertNodeProperties(NODE_ID, Map.of());

        verify(template, never()).insert(anyString(), any());
    }

    @Test
    public void writesTwentyPropertiesInTwoStatements() {
        nodeDAO.insertNodeProperties(NODE_ID, properties(20));

        assertEquals(List.of(16, 4), sentChunkSizes(2));
    }

    @Test
    public void writesEveryPropertyOfTheNodeOnceWithItsValue() {
        Map<NodePropertyKey, NodePropertyValue> properties = properties(7);

        nodeDAO.insertNodeProperties(NODE_ID, properties);

        List<NodePropertyEntity> rows = sentRows(3);
        assertEquals(properties.size(), rows.size());
        for (NodePropertyEntity row : rows) {
            assertEquals(NODE_ID, row.getNodeId());
            assertSame(properties.get(row.getKey()), row.getValue());
        }
    }

    private MultiRowInsertNodeDAOImpl newNodeDAO() {
        MultiRowInsertNodeDAOImpl dao = new MultiRowInsertNodeDAOImpl();
        dao.setPropertySqlSessionTemplate(template);
        return dao;
    }

    private List<Integer> sentChunkSizes(int statementCount) {
        List<Integer> sizes = new ArrayList<>();
        for (List<NodePropertyEntity> chunk : sentChunks(statementCount)) {
            sizes.add(chunk.size());
        }
        return sizes;
    }

    private List<NodePropertyEntity> sentRows(int statementCount) {
        List<NodePropertyEntity> rows = new ArrayList<>();
        for (List<NodePropertyEntity> chunk : sentChunks(statementCount)) {
            rows.addAll(chunk);
        }
        return rows;
    }

    @SuppressWarnings("unchecked")
    private List<List<NodePropertyEntity>> sentChunks(int statementCount) {
        ArgumentCaptor<Object> chunks = ArgumentCaptor.forClass(Object.class);
        verify(template, times(statementCount)).insert(eq(INSERT_NODE_PROPERTIES), chunks.capture());
        List<List<NodePropertyEntity>> sent = new ArrayList<>();
        for (Object chunk : chunks.getAllValues()) {
            sent.add(new ArrayList<>((List<NodePropertyEntity>) chunk));
        }
        return sent;
    }

    private static Map<NodePropertyKey, NodePropertyValue> properties(int count) {
        Map<NodePropertyKey, NodePropertyValue> properties = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) {
            NodePropertyKey key = new NodePropertyKey();
            key.setQnameId((long) i);
            key.setLocaleId(1L);
            key.setListIndex(-1);
            properties.put(key, new NodePropertyValue(DataTypeDefinition.TEXT, VALUE_PREFIX + i));
        }
        return properties;
    }
}
