/*******************************************************************************
 * Copyright (C) 2010-2026 beCPG.
 *
 * This file is part of beCPG
 *
 * beCPG is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * beCPG is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License along with beCPG. If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.repo.search;

import java.util.Collection;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Writes the {@link SearchWarning}s of a search in the JSON responses, the same way for the data list grids, the search
 * page and the remote API:
 *
 * <pre>
 * "warnings": [{"code": "NESTED_TARGETS_TRUNCATED", "field": "bcpg:suppliers", "fieldTitle": "Suppliers",
 *               "criteria": "Country", "limit": 2000}]
 * </pre>
 */
public final class SearchWarningJson {

	/** Key of the warnings array in a JSON response. */
	public static final String WARNINGS = "warnings";

	/** Key of the warning code. */
	public static final String CODE = "code";

	/** Key of the prefixed name of the field. */
	public static final String FIELD = "field";

	/** Key of the title of the field. */
	public static final String FIELD_TITLE = "fieldTitle";

	/** Key of the titles of the criteria. */
	public static final String CRITERIA = "criteria";

	/** Key of the limit reached. */
	public static final String LIMIT = "limit";

	private SearchWarningJson() {
		// Utility class
	}

	/**
	 * Adds the warnings to a JSON object, under {@value #WARNINGS}; nothing is added when there is none.
	 *
	 * @param json the JSON object of the response
	 * @param warnings the warnings of the search
	 * @throws JSONException when the JSON cannot be written
	 */
	public static void putWarnings(JSONObject json, Collection<SearchWarning> warnings) throws JSONException {
		if (!warnings.isEmpty()) {
			json.put(WARNINGS, toJSONArray(warnings));
		}
	}

	/**
	 * Converts the warnings to a JSON array.
	 *
	 * @param warnings the warnings
	 * @return one JSON object by warning
	 * @throws JSONException when the JSON cannot be written
	 */
	public static JSONArray toJSONArray(Collection<SearchWarning> warnings) throws JSONException {
		JSONArray array = new JSONArray();
		for (SearchWarning warning : warnings) {
			array.put(toJSON(warning));
		}
		return array;
	}

	private static JSONObject toJSON(SearchWarning warning) throws JSONException {
		JSONObject json = new JSONObject();
		json.put(CODE, warning.code().name());
		json.put(FIELD, warning.field().name());
		json.put(FIELD_TITLE, warning.field().title());
		json.put(CRITERIA, warning.criteria());
		json.put(LIMIT, warning.limit());
		return json;
	}
}
