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
package fr.becpg.repo.search.impl;

import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.search.SearchWarning;

/**
 * Unit tests of the warnings {@link NestedAdvSearchPlugin} passes from the target lookup to the query.
 */
public class NestedAdvSearchPluginTest {

	private static final String BCPG_PREFIX = "bcpg";
	private static final QName SUPPLIERS = QName.createQName(BeCPGModel.BECPG_URI, "suppliers");
	private static final Map<String, String> CRITERIA = Map.of("nested_bcpg_suppliers_prop_bcpg_legalName", "Acme");
	private static final SearchWarning TRUNCATED = SearchWarning.nestedTargetsTruncated(new SearchWarning.Label("bcpg:suppliers", "Suppliers"),
			"Legal name", NestedTargetFinder.MAX_TARGETS);

	@Mock
	private NamespaceService namespaceService;

	@Mock
	private NestedTargetFinder nestedTargetFinder;

	@Mock
	private AdvSearchIndexCompiler advSearchIndexCompiler;

	@InjectMocks
	private NestedAdvSearchPlugin plugin;

	private final BeCPGQueryBuilder queryBuilder = mock(BeCPGQueryBuilder.class, Answers.RETURNS_SELF);

	@Before
	public void setUp() {
		MockitoAnnotations.openMocks(this);
		when(namespaceService.getNamespaceURI(BCPG_PREFIX)).thenReturn(BeCPGModel.BECPG_URI);
	}

	@Test
	public void aTruncatedLookupWarnsTheQuery() {
		when(nestedTargetFinder.findTargets(any(), anyMap())).thenReturn(new NestedTargets(List.of(), List.of(TRUNCATED)));

		plugin.addIndexQuery(null, CRITERIA, null, queryBuilder);

		verify(queryBuilder).addWarning(TRUNCATED);
	}

	@Test
	public void aCompleteLookupAddsNoWarning() {
		when(nestedTargetFinder.findTargets(any(), anyMap())).thenReturn(new NestedTargets(List.of(), List.of()));

		plugin.addIndexQuery(null, CRITERIA, null, queryBuilder);

		verify(queryBuilder, never()).addWarning(any());
	}

	@Test
	public void theQueryIsRestrictedToTheTargetsKept() {
		List<NodeRef> kept = List.of(new NodeRef("workspace://SpacesStore/supplier"));
		when(nestedTargetFinder.findTargets(any(), anyMap())).thenReturn(new NestedTargets(kept, List.of(TRUNCATED)));

		assertTrue(plugin.addIndexQuery(null, CRITERIA, null, queryBuilder));

		verify(advSearchIndexCompiler).compileAssociationTargets(null, SUPPLIERS, kept);
	}
}
