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
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Locale;

import org.json.JSONObject;
import org.junit.Test;

public class EmbeddingAspectConfigTest {

	private static EmbeddingAspectConfig config(String json) {
		return EmbeddingAspectConfig.of(json == null ? null : new JSONObject(json), EmbeddingAspectConfigService::readPack, Locale.FRENCH);
	}

	@Test
	public void appliesTheFoodPackWithoutConfiguration() {
		EmbeddingAspectConfig config = config(null);

		assertEquals(List.of("identity", "composition", "sensory", "claims"), config.aspects().stream().map(EmbeddingAspect::name).toList());
		assertEquals(List.of(Locale.FRENCH), config.locales());
		EmbeddingAspect.ListSource ingredients = config.aspects().get(1).lists().get(0);
		assertEquals("bcpg:ingListQtyPerc", ingredients.sort());
		assertEquals(20, ingredients.max());
	}

	@Test
	public void replacesAddsAndDisablesAspectsOverThePack() {
		EmbeddingAspectConfig config = config("""
				{"pack": "cosmetic", "locales": ["fr", "en"], "disabledAspects": ["claims"],
				 "aspects": [{"name": "sensory", "lists": [{"list": "xx:panelList", "fields": ["xx:descriptor"]}]},
				             {"name": "toxicology", "types": ["bcpg:rawMaterial"], "lists": [{"list": "bcpg:toxList", "fields": ["bcpg:toxListIng"]}]}]}""");

		assertEquals(List.of("identity", "composition", "sensory", "toxicology"), config.aspects().stream().map(EmbeddingAspect::name).toList());
		assertEquals("xx:panelList", config.aspects().get(2).lists().get(0).list());
		assertEquals(List.of(Locale.FRENCH, Locale.ENGLISH), config.locales());
	}

	@Test
	public void changesVersionWithTheConfiguration() {
		assertNotEquals(config("{\"pack\": \"food\"}").version(), config("{\"pack\": \"food\", \"locales\": [\"en\"]}").version());
		assertEquals(config("{\"pack\": \"food\", \"minFacts\": 2}").version(), config("{\"minFacts\": 2, \"pack\": \"food\"}").version());
		assertEquals(1, config("{\"maxTextLength\": -5}").maxTextLength());
	}

	@Test
	public void needsOneFactBesidesTheNameAndTitleByDefault() {
		EmbeddingAspectConfig config = config(null);

		assertEquals(1, config.minFacts());
		assertEquals(List.of("cm:name", "cm:title"), config.nameFields());
	}

	@Test
	public void readsTheMinimumFactsAndTheNameFieldsOfTheChannel() {
		EmbeddingAspectConfig config = config("{\"minFacts\": 0, \"nameFields\": [\"cm:name\", \"bcpg:legalName\"]}");

		assertEquals(0, config.minFacts());
		assertEquals(List.of("cm:name", "bcpg:legalName"), config.nameFields());
	}

	@Test
	public void startsFromNoAspectWithoutPack() {
		assertTrue(config("{\"pack\": \"none\"}").aspects().isEmpty());
	}

	@Test
	public void refusesAnUnknownPackOrAnAspectWithoutName() {
		assertThrows(IllegalArgumentException.class, () -> config("{\"pack\": \"chemistry\"}"));
		assertThrows(IllegalArgumentException.class, () -> config("{\"aspects\": [{\"fields\": [\"cm:name\"]}]}"));
		assertEquals(null, EmbeddingAspectConfigService.readPack("../secret"));
	}
}
