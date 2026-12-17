package fr.becpg.repo.helper.json;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.util.ISO8601DateFormat;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import fr.becpg.repo.search.CriterionValues;

/**
 * <p>JsonHelper class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
public final class JsonHelper {
	
	
	/**
	 * <p>Constructor for JsonHelper.</p>
	 */
	private JsonHelper() {
		//Singleton
	}
	
	
    /** Constant <code>MAPPER</code> */
    public static final ObjectMapper MAPPER = new ObjectMapper();
	
	/**
	 * Reads the advanced search criteria of a JSON object. A criterion given as an array of values, such as several
	 * values picked in one facet, has its values joined by {@link CriterionValues#SEPARATOR}; an empty array gives no
	 * criterion.
	 *
	 * @param jsonObject the criteria, by name
	 * @return the criteria values, by name
	 * @throws org.json.JSONException when a criterion is neither a value nor an array of values
	 */
	public static Map<String, String> extractCriteria(JSONObject jsonObject) throws JSONException {

		Map<String, String> criteriaMap = new HashMap<>();

		Iterator<String> iterator = jsonObject.keys();

		while (iterator.hasNext()) {

			String key = iterator.next();
			JSONArray values = jsonObject.optJSONArray(key);
			if (values == null) {
				criteriaMap.put(key, jsonObject.getString(key));
			} else if (!values.isEmpty()) {
				criteriaMap.put(key, CriterionValues.join(toStrings(values)));
			}
		}

		return criteriaMap;

	}

	private static List<String> toStrings(JSONArray values) {
		List<String> strings = new ArrayList<>(values.length());
		for (int i = 0; i < values.length(); i++) {
			strings.add(values.optString(i));
		}
		return strings;
	}
	
	/**
	 * <p>createJsonObject.</p>
	 *
	 * @return a {@link fr.becpg.repo.helper.json.JsonData} object
	 */
	public static JsonData createJsonObject() {
		return new JsonData(MAPPER.createObjectNode());
	}
	
	/**
	 * <p>createJsonArray.</p>
	 *
	 * @return a {@link fr.becpg.repo.helper.json.JsonData} object
	 */
	public static JsonData createJsonArray() {
		return new JsonData(MAPPER.createArrayNode());
	}

	/**
	 * <p>formatValue.</p>
	 *
	 * @param value a {@link java.lang.Object} object.
	 * @return a {@link java.lang.Object} object.
	 */
	public static Object formatValue(Object value) {
		if (value != null) {
			if (value instanceof Date) {
				return ISO8601DateFormat.format((Date) value);
			} else if (value instanceof Double) {
				Double d = (Double) value;
				if (d.isInfinite()) {
					return 0 == d.compareTo(Double.POSITIVE_INFINITY) ? "23456789012E777" : "-23456789012E777";
				} else if(d.isNaN()) {
					return null;
				}
			} else if (value instanceof Float) {
				Float f = (Float) value;
				if (f.isInfinite()) {
					return 0 == f.compareTo(Float.POSITIVE_INFINITY) ? "23456789012E777" : "-23456789012E777";
				} else if(f.isNaN()) {
					return null;
				}
			} else if (value instanceof NodeRef) {
				return value.toString();
			} 
		}
		return value;
	}
	
	/**
	 * <p>serialize.</p>
	 *
	 * @param object a {@link java.lang.Object} object
	 * @return a {@link java.lang.String} object
	 */
	public static String serialize(Object object) {
		try {
			return MAPPER.writeValueAsString(object);
		} catch (JsonProcessingException e) {
			throw new JsonException(e);
		}
	}
	
	/**
	 * <p>readTree.</p>
	 *
	 * @param json a {@link java.lang.String} object
	 * @return a {@link com.fasterxml.jackson.databind.JsonNode} object
	 */
	public static JsonData read(String json) {
		try {
			return new JsonData(MAPPER.readTree(json));
		} catch (JsonProcessingException e) {
			throw new JsonException(e);
		}
	}
	
	/**
	 * <p>read.</p>
	 *
	 * @param file a {@link java.io.File} object
	 * @return a {@link fr.becpg.repo.helper.json.JsonData} object
	 */
	public static JsonData read(File file) {
		try {
			return new JsonData(MAPPER.readTree(file));
		} catch (IOException e) {
			throw new JsonException(e);
		}
	}
	
}
