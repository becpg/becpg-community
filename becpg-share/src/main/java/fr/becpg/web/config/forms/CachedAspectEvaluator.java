package fr.becpg.web.config.forms;

import org.alfresco.web.config.forms.AspectEvaluator;

/**
 * <code>aspect</code> form configuration evaluator that parses the node metadata once per request.
 *
 * <p>Registered in place of the Alfresco evaluator in <code>becpg-form-config.xml</code>; it matches exactly
 * the same nodes, see {@link NodeMetadataSummaryCache} for why it exists.</p>
 *
 * @author matthieu
 */
public class CachedAspectEvaluator extends AspectEvaluator {

    /** {@inheritDoc} */
    @Override
    protected boolean checkJsonAgainstCondition(String condition, String jsonResponseString) {
        return NodeMetadataSummaryCache.summaryOf(jsonResponseString).aspects().contains(condition);
    }
}
