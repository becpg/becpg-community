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
package fr.becpg.repo.web.scripts.remote.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.Serializable;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.json.JSONObject;
import org.junit.Test;
import org.mockito.Mockito;

import fr.becpg.model.BeCPGModel;

/**
 * Unit tests of the AI search hit: a field a security rule hides from the user is left out of the
 * code and of the projected fields (#37820).
 *
 * @author matthieu
 */
public class AiSearchHitWriterTest {

	private static final NodeRef PRODUCT = new NodeRef("workspace://SpacesStore/product");
	private static final QName FINISHED_PRODUCT = QName.createQName(BeCPGModel.BECPG_URI, "finishedProduct");
	private static final QName ERP_CODE = QName.createQName(BeCPGModel.BECPG_URI, "erpCode");
	private static final QName LEGAL_NAME = QName.createQName(BeCPGModel.BECPG_URI, "legalName");
	private static final Map<QName, Serializable> PROPERTIES = Map.of(ContentModel.PROP_NAME, "Product", BeCPGModel.PROP_CODE, "PF1",
			ERP_CODE, "ERP1", LEGAL_NAME, "Secret legal name");

	private final NamespaceService namespaceService = namespaceService();

	@Test
	public void readableFieldsAreWritten() {
		JSONObject hit = writer((node, field) -> true).write(PRODUCT, FINISHED_PRODUCT, PROPERTIES);

		assertEquals("PF1", hit.getString("code"));
		assertEquals("ERP1", hit.getJSONObject("fields").getString("bcpg:erpCode"));
	}

	@Test
	public void hiddenProjectedFieldIsLeftOut() {
		JSONObject hit = writer((node, field) -> !LEGAL_NAME.equals(field)).write(PRODUCT, FINISHED_PRODUCT, PROPERTIES);

		assertFalse(hit.getJSONObject("fields").has("bcpg:legalName"));
	}

	@Test
	public void hiddenCodeIsLeftOut() {
		JSONObject hit = writer((node, field) -> !BeCPGModel.PROP_CODE.equals(field)).write(PRODUCT, FINISHED_PRODUCT, PROPERTIES);

		assertFalse(hit.has("code"));
	}

	@Test
	public void nameStaysWhenEveryFieldIsHidden() {
		JSONObject hit = writer((node, field) -> false).write(PRODUCT, FINISHED_PRODUCT, PROPERTIES);

		assertEquals("Product", hit.getString("name"));
		assertFalse(hit.has("fields"));
	}

	@Test
	public void fieldsAreCheckedOnTheNodeFound() {
		BiPredicate<NodeRef, QName> canRead = (node, field) -> PRODUCT.equals(node);

		assertTrue(writer(canRead).write(PRODUCT, FINISHED_PRODUCT, PROPERTIES).has("code"));
	}

	private AiSearchHitWriter writer(BiPredicate<NodeRef, QName> canRead) {
		return new AiSearchHitWriter(namespaceService, Set.of(ERP_CODE, LEGAL_NAME), canRead);
	}

	private static NamespaceService namespaceService() {
		NamespaceService namespaceService = Mockito.mock(NamespaceService.class);
		Mockito.when(namespaceService.getPrefixes(BeCPGModel.BECPG_URI)).thenReturn(Set.of("bcpg"));
		Mockito.when(namespaceService.getPrefixes(ContentModel.PROP_NAME.getNamespaceURI())).thenReturn(Set.of("cm"));
		return namespaceService;
	}
}
