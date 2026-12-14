/*******************************************************************************
 *  Copyright (C) 2010-2026 beCPG.
 *
 *  This file is part of beCPG
 *
 *  beCPG is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU Lesser General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  beCPG is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU Lesser General Public License for more details.
 *
 *  You should have received a copy of the GNU Lesser General Public License along with beCPG.
 *   If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.web.theme;

import java.io.Serializable;
import java.util.Map;

import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;

/**
 * The display preferences of a user (theme and color scheme), as stored by the repository under
 * <code>fr.becpg.ui</code>. Kept in the HTTP session, hence serializable and immutable.
 *
 * @param theme the theme the user chose, empty to follow the site
 * @param colorScheme the light or dark rendering the user chose
 */
public record UserDisplayPreferences(String theme, ColorScheme colorScheme) implements Serializable {

	/** Preference branch read from the repository */
	public static final String PREFERENCE_FILTER = "fr.becpg.ui";

	/** Preferences of a user who chose nothing */
	public static final UserDisplayPreferences NONE = new UserDisplayPreferences("", ColorScheme.LIGHT);

	private static final String[] PREFERENCE_PATH = { "fr", "becpg", "ui" };

	private static final String THEME_KEY = "theme";

	private static final String COLOR_SCHEME_KEY = "colorScheme";

	/**
	 * Reads the preferences from the JSON answered by <code>/api/people/{user}/preferences</code>.
	 *
	 * @param json the JSON of the preferences
	 * @return the display preferences, {@link #NONE} when the user chose nothing
	 * @throws ParseException if the answer is not JSON
	 */
	public static UserDisplayPreferences fromJson(String json) throws ParseException {
		Map<?, ?> branch = (JSONObject) new JSONParser().parse(json);
		for (String key : PREFERENCE_PATH) {
			if (!(branch.get(key) instanceof Map<?, ?> child)) {
				return NONE;
			}
			branch = child;
		}
		return new UserDisplayPreferences(stringValue(branch, THEME_KEY), ColorScheme.fromPreference(stringValue(branch, COLOR_SCHEME_KEY)));
	}

	private static String stringValue(Map<?, ?> branch, String key) {
		Object value = branch.get(key);
		return value instanceof String text ? text : "";
	}
}
