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
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.model.ContentModel;
import org.alfresco.query.PagingResults;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.NamespacePrefixResolver;
import org.alfresco.service.namespace.QName;
import org.alfresco.util.Pair;
import org.junit.Test;
import org.mockito.Mockito;

import fr.becpg.model.BeCPGModel;

/**
 * Unit tests of the filter that keeps a remote search from telling the value of a field the user may
 * not read (#37820).
 *
 * @author matthieu
 */
public class QueriedFieldsReadFilterTest {

	private static final QName ERP_CODE = QName.createQName(BeCPGModel.BECPG_URI, "erpCode");
	private static final NodeRef HIDDEN = new NodeRef("workspace://SpacesStore/hidden");
	private static final NodeRef VISIBLE = new NodeRef("workspace://SpacesStore/visible");

	private final NamespacePrefixResolver namespaceResolver = namespaceResolver();

	@Test
	public void exactMatchOnAFieldIsFound() {
		assertEquals(Set.of(ERP_CODE), QueriedFieldsReadFilter.queriedFields("=bcpg:erpCode:\"X\"", null, namespaceResolver));
	}

	@Test
	public void escapedAndUriFieldsAreFound() {
		assertEquals(Set.of(ERP_CODE), QueriedFieldsReadFilter.queriedFields("@bcpg\\:erpCode:X", null, namespaceResolver));
		assertEquals(Set.of(ERP_CODE),
				QueriedFieldsReadFilter.queriedFields("@{" + BeCPGModel.BECPG_URI + "}erpCode:X", null, namespaceResolver));
	}

	@Test
	public void typeAndPlainWordsAreNoFields() {
		assertTrue(QueriedFieldsReadFilter.queriedFields("TYPE:\"bcpg:finishedProduct\" AND quiche", null, namespaceResolver).isEmpty());
	}

	@Test
	public void criteriaFieldsAreFound() {
		Map<String, String> criteria = Map.of("prop_bcpg_erpCode", "X", "prop_cm_name-range", "a|b");

		assertEquals(Set.of(ERP_CODE, ContentModel.PROP_NAME), QueriedFieldsReadFilter.queriedFields(null, criteria, namespaceResolver));
	}

	@Test
	public void remoteDataListItemFieldsAreFound() {
		Map<String, String> criteria = Map.of("datalist_0_bcpg_ingList__prop_bcpg_erpCode", "X");

		assertEquals(Set.of(ERP_CODE), QueriedFieldsReadFilter.queriedFields(null, criteria, namespaceResolver));
	}

	@Test
	public void entityMatchedThroughAHiddenFieldIsLeftOut() {
		QueriedFieldsReadFilter filter = new QueriedFieldsReadFilter(Set.of(ERP_CODE), (node, field) -> !HIDDEN.equals(node));

		assertEquals(List.of(VISIBLE), filter.readable(List.of(HIDDEN, VISIBLE)));
	}

	@Test
	public void totalDoesNotCountTheEntitiesLeftOut() {
		QueriedFieldsReadFilter filter = new QueriedFieldsReadFilter(Set.of(ERP_CODE), (node, field) -> !HIDDEN.equals(node));

		PagingResults<NodeRef> kept = filter.readable(page(List.of(HIDDEN, VISIBLE), new Pair<>(2, 2)));

		assertEquals(List.of(VISIBLE), kept.getPage());
		assertEquals(new Pair<>(1, 1), kept.getTotalResultCount());
	}

	@Test
	public void searchWithoutFieldKeepsEverything() {
		List<NodeRef> nodes = List.of(HIDDEN, VISIBLE);

		assertSame(nodes, new QueriedFieldsReadFilter(Set.of(), (node, field) -> false).readable(nodes));
	}

	@SuppressWarnings("unchecked")
	private static PagingResults<NodeRef> page(List<NodeRef> nodes, Pair<Integer, Integer> total) {
		PagingResults<NodeRef> page = Mockito.mock(PagingResults.class);
		Mockito.when(page.getPage()).thenReturn(nodes);
		Mockito.when(page.getTotalResultCount()).thenReturn(total);
		return page;
	}

	private static NamespacePrefixResolver namespaceResolver() {
		NamespacePrefixResolver resolver = Mockito.mock(NamespacePrefixResolver.class);
		Mockito.when(resolver.getNamespaceURI("bcpg")).thenReturn(BeCPGModel.BECPG_URI);
		Mockito.when(resolver.getNamespaceURI("cm")).thenReturn(ContentModel.PROP_NAME.getNamespaceURI());
		return resolver;
	}
}
