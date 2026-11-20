package fr.becpg.web.config.forms;

import java.io.Serializable;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

/**
 * Type and aspects of a node, read from the response of the repository <code>/api/metadata</code> web script.
 *
 * <p>The form configuration evaluators only need these two values, while the response carries every property of
 * the node: on a finished product it weighs 30 to 50 KB, most of it the <code>bcpg:entityScore</code> JSON.</p>
 *
 * @param type the short QName of the node type, empty when the response has none
 * @param aspects the short QNames of the node aspects
 * @author matthieu
 */
public record NodeMetadataSummary(String type, Set<String> aspects) implements Serializable {

    private static final long serialVersionUID = 1L;

    private static final Log logger = LogFactory.getLog(NodeMetadataSummary.class);

    private static final String JSON_TYPE = "type";

    private static final String JSON_ASPECTS = "aspects";

    /** Summary of a response that could not be read: matches no type and no aspect. */
    public static final NodeMetadataSummary EMPTY = new NodeMetadataSummary("", Collections.emptySet());

    /**
     * Reads the type and the aspects of a node from a metadata response.
     *
     * @param jsonResponse the body of the <code>/api/metadata</code> response
     * @return the summary, {@link #EMPTY} when the response is not valid JSON
     */
    public static NodeMetadataSummary parse(String jsonResponse) {
        try {
            JSONObject json = new JSONObject(new JSONTokener(jsonResponse));
            return new NodeMetadataSummary(json.optString(JSON_TYPE, ""), readAspects(json.optJSONArray(JSON_ASPECTS)));
        } catch (JSONException e) {
            logger.warn("Failed to read the node type and aspects from the metadata service response", e);
            return EMPTY;
        }
    }

    private static Set<String> readAspects(JSONArray aspectsArray) {
        if (aspectsArray == null) {
            return Collections.emptySet();
        }
        Set<String> aspects = HashSet.newHashSet(aspectsArray.length());
        for (int i = 0; i < aspectsArray.length(); i++) {
            aspects.add(aspectsArray.optString(i));
        }
        return Collections.unmodifiableSet(aspects);
    }
}
