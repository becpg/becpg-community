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
package fr.becpg.repo.web.scripts.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.alfresco.query.PagingResults;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.util.Pair;
import org.junit.Test;

import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.search.SearchWarning;
import fr.becpg.repo.search.WarnedPagingResults;
import fr.becpg.repo.search.index.IndexPage;

/**
 * Unit tests of the search warnings added to the pages of the remote entity list.
 */
public class AbstractEntityWebScriptTest {

	private static final String SUPPLIERS = "bcpg:suppliers";
	private static final SearchWarning TRUNCATED = SearchWarning.nestedTargetsTruncated(new SearchWarning.Label(SUPPLIERS, SUPPLIERS), SUPPLIERS, 2000);

	private final BeCPGQueryBuilder queryBuilder = mock(BeCPGQueryBuilder.class);

	private final PagingResults<NodeRef> page = new IndexPage(List.of(), false, new Pair<>(0, 0), null);

	@Test
	public void aWarnedSearchGivesAWarnedPage() {
		when(queryBuilder.getWarnings()).thenReturn(List.of(TRUNCATED));

		PagingResults<NodeRef> results = AbstractEntityWebScript.withWarnings(page, queryBuilder);

		assertEquals(List.of(TRUNCATED), ((WarnedPagingResults) results).getWarnings());
	}

	@Test
	public void aCompleteSearchKeepsItsPage() {
		when(queryBuilder.getWarnings()).thenReturn(List.of());

		assertSame(page, AbstractEntityWebScript.withWarnings(page, queryBuilder));
	}
}
