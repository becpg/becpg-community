package fr.becpg.web.config.forms;

import org.alfresco.web.config.forms.NodeTypeEvaluator;

/**
 * <code>node-type</code> form configuration evaluator that parses the node metadata once per request.
 *
 * <p>Registered in place of the Alfresco evaluator in <code>becpg-form-config.xml</code>; it matches exactly
 * the same nodes, see {@link NodeMetadataSummaryCache} for why it exists.</p>
 *
 * @author matthieu
 */
public class CachedNodeTypeEvaluator extends NodeTypeEvaluator {

    /** {@inheritDoc} */
    @Override
    protected boolean checkJsonAgainstCondition(String condition, String jsonResponseString) {
        return condition.equals(NodeMetadataSummaryCache.summaryOf(jsonResponseString).type());
    }
}
