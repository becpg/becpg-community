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
package fr.becpg.repo.entity.datalist.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.StringWriter;
import java.util.List;

import org.alfresco.service.cmr.security.PermissionService;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.repo.entity.datalist.PaginatedExtractedItems;
import fr.becpg.repo.entity.datalist.data.DataListFilter;
import fr.becpg.repo.entity.datalist.data.DataListPagination;
import fr.becpg.repo.search.SearchWarning;
import fr.becpg.repo.search.SearchWarningJson;

/**
 * Unit tests of the search warnings in the JSON of the data list grids.
 */
public class JSONDataListOutputWriterTest {

	private static final String SUPPLIERS = "bcpg:suppliers";
	private static final int PAGE_SIZE = 25;
	private static final SearchWarning TRUNCATED = SearchWarning.nestedTargetsTruncated(new SearchWarning.Label(SUPPLIERS, SUPPLIERS), SUPPLIERS, 2000);

	@Mock
	private PermissionService permissionService;

	@InjectMocks
	private JSONDataListOutputWriter writer;

	private final DataListFilter dataListFilter = mock(DataListFilter.class);

	private final DataListPagination pagination = new DataListPagination();

	@Before
	public void setUp() {
		MockitoAnnotations.openMocks(this);
		when(dataListFilter.getPagination()).thenReturn(pagination);
	}

	@Test
	public void theWarningsOfTheSearchAreSentWithTheItems() throws IOException {
		pagination.addWarnings(List.of(TRUNCATED));

		JSONObject json = write();

		assertEquals(SUPPLIERS, json.getJSONArray(SearchWarningJson.WARNINGS).getJSONObject(0).getString(SearchWarningJson.FIELD));
	}

	@Test
	public void rowsReadFromTheCachedSearchHaveNoWarning() throws IOException {
		JSONObject json = write();

		assertFalse(json.has(SearchWarningJson.WARNINGS));
	}

	private JSONObject write() throws IOException {
		WebScriptResponse response = mock(WebScriptResponse.class);
		StringWriter body = new StringWriter();
		when(response.getWriter()).thenReturn(body);

		writer.write(null, response, dataListFilter, new PaginatedExtractedItems(PAGE_SIZE));

		return new JSONObject(body.toString());
	}
}
