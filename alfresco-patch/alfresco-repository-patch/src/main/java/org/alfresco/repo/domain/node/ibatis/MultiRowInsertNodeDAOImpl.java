package org.alfresco.repo.domain.node.ibatis;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.alfresco.repo.domain.node.NodePropertyEntity;
import org.alfresco.repo.domain.node.NodePropertyKey;
import org.alfresco.repo.domain.node.NodePropertyValue;
import org.mybatis.spring.SqlSessionTemplate;

/**
 * Writes the properties of a node with multi-row inserts.
 * <p>
 * The stock DAO sends one insert per property: its batch hooks are empty, so a node with twenty
 * properties costs twenty round trips to the database. Creating or copying an entity writes
 * thousands of properties, and those round trips dominate the time of the request.
 * <p>
 * The rows written and their order are the same as with the stock DAO.
 */
public class MultiRowInsertNodeDAOImpl extends NodeDAOImpl.MySQL {

    private static final String INSERT_NODE_PROPERTIES = "alfresco.node.insert_NodeProperties";

    private SqlSessionTemplate propertySqlSessionTemplate;

    /**
     * Sets the session used by the multi-row insert. The parent classes keep theirs private.
     *
     * @param propertySqlSessionTemplate the repository SQL session
     */
    public void setPropertySqlSessionTemplate(SqlSessionTemplate propertySqlSessionTemplate) {
        this.propertySqlSessionTemplate = propertySqlSessionTemplate;
    }

    /** {@inheritDoc} */
    @Override
    protected void insertNodeProperties(Long nodeId, Map<NodePropertyKey, NodePropertyValue> persistableProps) {
        for (List<NodePropertyEntity> chunk : PropertyRowChunks.split(toRows(nodeId, persistableProps))) {
            propertySqlSessionTemplate.insert(INSERT_NODE_PROPERTIES, chunk);
        }
    }

    private List<NodePropertyEntity> toRows(Long nodeId, Map<NodePropertyKey, NodePropertyValue> persistableProps) {
        List<NodePropertyEntity> rows = new ArrayList<>(persistableProps.size());
        for (Map.Entry<NodePropertyKey, NodePropertyValue> entry : persistableProps.entrySet()) {
            NodePropertyEntity row = new NodePropertyEntity();
            row.setNodeId(nodeId);
            row.setKey(entry.getKey());
            row.setValue(entry.getValue());
            rows.add(row);
        }
        return rows;
    }
}
