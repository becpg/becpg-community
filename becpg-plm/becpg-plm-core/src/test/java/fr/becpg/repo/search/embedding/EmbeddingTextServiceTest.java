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
package fr.becpg.repo.search.embedding;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.dictionary.TypeDefinition;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.json.JSONObject;
import org.junit.Test;

import fr.becpg.repo.entity.EntityListDAO;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.AttributeExtractorService;

public class EmbeddingTextServiceTest {

	private static final String BCPG = "http://www.bcpg.fr/model/becpg/1.0";
	private static final QName FINISHED = QName.createQName(BCPG, "finishedProduct");
	private static final QName PRODUCT = QName.createQName(BCPG, "product");
	private static final QName ORGANO_LIST = QName.createQName(BCPG, "organoList");
	private static final QName ORGANO = QName.createQName(BCPG, "organoListOrgano");
	private static final QName VALUE = QName.createQName(BCPG, "organoListValue");
	private static final QName NAME = QName.createQName("http://www.alfresco.org/model/content/1.0", "name");
	private static final NodeRef ENTITY = new NodeRef("workspace://SpacesStore/entity");
	private static final NodeRef CONTAINER = new NodeRef("workspace://SpacesStore/container");
	private static final NodeRef LIST = new NodeRef("workspace://SpacesStore/list");
	private static final NodeRef ROW1 = new NodeRef("workspace://SpacesStore/row1");
	private static final NodeRef ROW2 = new NodeRef("workspace://SpacesStore/row2");
	private static final NodeRef TEXTURE = new NodeRef("workspace://SpacesStore/texture");
	private static final NodeRef COLOUR = new NodeRef("workspace://SpacesStore/colour");

	private final NodeService nodeService = mock(NodeService.class);
	private final DictionaryService dictionaryService = mock(DictionaryService.class);
	private final NamespaceService namespaceService = mock(NamespaceService.class);
	private final EntityListDAO entityListDAO = mock(EntityListDAO.class);
	private final AssociationService associationService = mock(AssociationService.class);
	private final AttributeExtractorService attributeExtractorService = mock(AttributeExtractorService.class);

	@Test
	public void writesTheEntityFieldsAndTheRowsOfTheListsOfEachApplicableAspect() {
		givenAnEntityWithTwoSensoryRows("ivoire");

		Map<NodeRef, List<EmbeddingTextService.AspectText>> texts = build("""
				{"pack": "none", "aspects": [
				  {"name": "identity", "fields": ["cm:name", "bcpg:unknownField"]},
				  {"name": "sensory", "types": ["bcpg:product"], "lists": [{"list": "bcpg:organoList", "fields": ["bcpg:organoListOrgano", "bcpg:organoListValue"]}]},
				  {"name": "packaging", "types": ["bcpg:packagingMaterial"], "fields": ["cm:name"]}]}""");

		assertEquals(List.of(new EmbeddingTextService.AspectText("identity", "Name: Crème dessert vanille"),
				new EmbeddingTextService.AspectText("sensory", "Sensory: Texture, onctueuse; Colour, ivoire")), texts.get(ENTITY));
	}

	@Test
	public void keepsOnlyTheRowsWithAValueWhenTheConditionIsAnyValue() {
		givenAnEntityWithTwoSensoryRows(null);

		Map<NodeRef, List<EmbeddingTextService.AspectText>> texts = build("""
				{"pack": "none", "aspects": [{"name": "sensory", "lists": [{"list": "bcpg:organoList",
				  "fields": ["bcpg:organoListOrgano", "bcpg:organoListValue"], "when": {"bcpg:organoListValue": "*"}}]}]}""");

		assertEquals(List.of(new EmbeddingTextService.AspectText("sensory", "Sensory: Texture, onctueuse")), texts.get(ENTITY));
	}

	@Test
	public void givesNoTextToAnEntityThatHoldsNothingButItsName() {
		givenAnEntityWithTwoSensoryRows("ivoire");

		Map<NodeRef, List<EmbeddingTextService.AspectText>> texts = build("""
				{"pack": "none", "aspects": [{"name": "identity", "fields": ["cm:name"]}]}""");

		assertTrue(texts.isEmpty());
	}

	@Test
	public void vectorisesANameOnlyEntityWhenNoFactIsRequired() {
		givenAnEntityWithTwoSensoryRows("ivoire");

		Map<NodeRef, List<EmbeddingTextService.AspectText>> texts = build("""
				{"pack": "none", "minFacts": 0, "aspects": [{"name": "identity", "fields": ["cm:name"]}]}""");

		assertEquals(List.of(new EmbeddingTextService.AspectText("identity", "Name: Crème dessert vanille")), texts.get(ENTITY));
	}

	@Test
	public void removesTheMarkupOfRichTextValues() {
		assertEquals("Farine de blé T55 (gluten)", EmbeddingTextService.plainText("<p>Farine de blé T55 <b>(gluten)</b></p>"));
	}

	private void givenAnEntityWithTwoSensoryRows(String secondValue) {
		when(namespaceService.getNamespaceURI("bcpg")).thenReturn(BCPG);
		when(namespaceService.getNamespaceURI("cm")).thenReturn("http://www.alfresco.org/model/content/1.0");
		PropertyDefinition name = property("Name");
		PropertyDefinition value = property("Value");
		AssociationDefinition organo = mock(AssociationDefinition.class);
		when(organo.getTitle(dictionaryService)).thenReturn("Characteristic");
		TypeDefinition organoList = mock(TypeDefinition.class);
		when(organoList.getTitle(dictionaryService)).thenReturn("Sensory");
		when(dictionaryService.getProperty(NAME)).thenReturn(name);
		when(dictionaryService.getProperty(VALUE)).thenReturn(value);
		when(dictionaryService.getAssociation(ORGANO)).thenReturn(organo);
		when(dictionaryService.getClass(ORGANO_LIST)).thenReturn(organoList);
		when(dictionaryService.getClass(PRODUCT)).thenReturn(mock(TypeDefinition.class));
		when(dictionaryService.isSubClass(FINISHED, PRODUCT)).thenReturn(true);
		when(nodeService.exists(any(NodeRef.class))).thenReturn(true);
		when(nodeService.getType(ENTITY)).thenReturn(FINISHED);
		when(nodeService.getProperty(ENTITY, NAME)).thenReturn("Crème dessert vanille");
		when(entityListDAO.getListContainer(ENTITY)).thenReturn(CONTAINER);
		when(entityListDAO.getList(CONTAINER, ORGANO_LIST)).thenReturn(LIST);
		when(entityListDAO.getListItems(LIST, ORGANO_LIST)).thenReturn(List.of(ROW1, ROW2));
		when(associationService.getTargetAssocs(ROW1, ORGANO)).thenReturn(List.of(TEXTURE));
		when(associationService.getTargetAssocs(ROW2, ORGANO)).thenReturn(List.of(COLOUR));
		when(attributeExtractorService.extractPropName(TEXTURE)).thenReturn("Texture");
		when(attributeExtractorService.extractPropName(COLOUR)).thenReturn("Colour");
		when(nodeService.getProperty(ROW1, VALUE)).thenReturn("onctueuse");
		when(nodeService.getProperty(ROW2, VALUE)).thenReturn(secondValue);
	}

	private Map<NodeRef, List<EmbeddingTextService.AspectText>> build(String configJson) {
		EmbeddingAspectConfig config = EmbeddingAspectConfig.of(new JSONObject(configJson), EmbeddingAspectConfigService::readPack, Locale.FRENCH);
		return new EmbeddingTextService(nodeService, dictionaryService, namespaceService, entityListDAO, associationService,
				attributeExtractorService).build(List.of(ENTITY), config);
	}

	private PropertyDefinition property(String title) {
		PropertyDefinition definition = mock(PropertyDefinition.class);
		when(definition.getTitle(dictionaryService)).thenReturn(title);
		return definition;
	}
}
