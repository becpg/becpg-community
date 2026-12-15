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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * Unit tests of the JSON form of the {@link SearchWarning}s.
 */
public class SearchWarningJsonTest {

	private static final String SUPPLIERS = "bcpg:suppliers";
	private static final String SUPPLIERS_TITLE = "Suppliers";
	private static final String COUNTRY = "Country";
	private static final int LIMIT = 2000;

	private final SearchWarning warning = SearchWarning.nestedTargetsTruncated(new SearchWarning.Label(SUPPLIERS, SUPPLIERS_TITLE), COUNTRY, LIMIT);

	@Test
	public void aWarningGivesItsCodeFieldCriteriaAndLimit() throws Exception {
		JSONObject json = SearchWarningJson.toJSONArray(List.of(warning)).getJSONObject(0);

		assertEquals("NESTED_TARGETS_TRUNCATED", json.getString(SearchWarningJson.CODE));
		assertEquals(SUPPLIERS, json.getString(SearchWarningJson.FIELD));
		assertEquals(SUPPLIERS_TITLE, json.getString(SearchWarningJson.FIELD_TITLE));
		assertEquals(COUNTRY, json.getString(SearchWarningJson.CRITERIA));
		assertEquals(LIMIT, json.getInt(SearchWarningJson.LIMIT));
	}

	@Test
	public void theWarningsArePutUnderTheirKey() throws Exception {
		JSONObject response = new JSONObject();

		SearchWarningJson.putWarnings(response, List.of(warning));

		JSONArray warnings = response.getJSONArray(SearchWarningJson.WARNINGS);
		assertEquals(1, warnings.length());
	}

	@Test
	public void noWarningLeavesTheResponseUnchanged() throws Exception {
		JSONObject response = new JSONObject();

		SearchWarningJson.putWarnings(response, List.of());

		assertFalse(response.has(SearchWarningJson.WARNINGS));
	}
}
