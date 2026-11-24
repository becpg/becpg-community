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
package fr.becpg.repo.helper.impl;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Unit tests of the person label built by {@link PersonAttributeExtractorPlugin} (#38806).
 */
public class PersonAttributeExtractorPluginTest {

	private static final String USER_ID = "d7145edb-f806-4e5d-b9c2-281595ee8e04";
	private static final String EMAIL = "jane.doe@example.com";

	@Test
	public void joinsFirstAndLastNames() {
		assertEquals("Jane Doe", PersonAttributeExtractorPlugin.formatDisplayName("Jane", "Doe", EMAIL, USER_ID));
	}

	@Test
	public void keepsASingleNameWithoutTrailingSpace() {
		assertEquals("Jane", PersonAttributeExtractorPlugin.formatDisplayName("Jane", null, EMAIL, USER_ID));
		assertEquals("Doe", PersonAttributeExtractorPlugin.formatDisplayName(null, "Doe", EMAIL, USER_ID));
	}

	@Test
	public void fallsBackOnEmailWhenNamesAreEmpty() {
		assertEquals(EMAIL, PersonAttributeExtractorPlugin.formatDisplayName(null, null, EMAIL, USER_ID));
		assertEquals(EMAIL, PersonAttributeExtractorPlugin.formatDisplayName(" ", "", EMAIL, USER_ID));
	}

	@Test
	public void fallsBackOnUserNameWhenNothingElseIsSet() {
		assertEquals(USER_ID, PersonAttributeExtractorPlugin.formatDisplayName(null, null, " ", USER_ID));
	}

	@Test
	public void neverReturnsNull() {
		assertEquals("", PersonAttributeExtractorPlugin.formatDisplayName(null, null, null, null));
	}

}
