package fr.becpg.web.config.forms;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

import org.springframework.extensions.surf.RequestContext;
import org.springframework.extensions.surf.support.ThreadLocalRequestContext;

/**
 * Request-scoped cache of the parsed node metadata used by the form configuration evaluators.
 *
 * <p>Alfresco already caches the metadata response for the request, but each <code>node-type</code> and
 * <code>aspect</code> evaluator parses it again. A form lookup on a node runs about six hundred of them, which
 * costs 300 to 550 ms of CPU on a finished product. This cache parses each response once per request.</p>
 *
 * <p>The cache lives in the values of the Surf request context, so it is confined to one request thread and
 * needs no synchronisation.</p>
 *
 * @author matthieu
 */
public final class NodeMetadataSummaryCache {

    static final String CACHE_KEY = "becpg.forms.nodeMetadataSummaries";

    private NodeMetadataSummaryCache() {
    }

    /**
     * Returns the type and aspects read from a metadata response, parsed once per request.
     *
     * @param jsonResponse the body of the <code>/api/metadata</code> response
     * @return the summary of the node
     */
    public static NodeMetadataSummary summaryOf(String jsonResponse) {
        RequestContext requestContext = ThreadLocalRequestContext.getRequestContext();
        if (requestContext == null) {
            return NodeMetadataSummary.parse(jsonResponse);
        }
        return summaryOf(jsonResponse, requestContext.getValuesMap());
    }

    /**
     * Returns the summary of a metadata response from the given request values, parsing it on the first call.
     *
     * <p>The responses are the keys: Alfresco hands every evaluator the same cached string instance, whose hash
     * is computed once and whose equality check stops at the identity test.</p>
     *
     * @param jsonResponse the body of the <code>/api/metadata</code> response
     * @param requestValues the values of the current request context
     * @return the summary of the node
     */
    static NodeMetadataSummary summaryOf(String jsonResponse, Map<String, Serializable> requestValues) {
        return summariesOf(requestValues).computeIfAbsent(jsonResponse, NodeMetadataSummary::parse);
    }

    @SuppressWarnings("unchecked")
    private static HashMap<String, NodeMetadataSummary> summariesOf(Map<String, Serializable> requestValues) {
        Serializable summaries = requestValues.get(CACHE_KEY);
        if (summaries instanceof HashMap) {
            return (HashMap<String, NodeMetadataSummary>) summaries;
        }
        HashMap<String, NodeMetadataSummary> created = new HashMap<>();
        requestValues.put(CACHE_KEY, created);
        return created;
    }
}
