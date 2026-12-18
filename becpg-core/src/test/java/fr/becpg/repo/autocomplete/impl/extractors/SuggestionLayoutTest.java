package fr.becpg.repo.autocomplete.impl.extractors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

import fr.becpg.repo.autocomplete.impl.extractors.SuggestionDetailsReader.SuggestionLayout;

/**
 * Unit tests of the configuration of the second line of a suggestion.
 */
public class SuggestionLayoutTest {

	@Test
	public void partsAreCommaSeparatedAndFieldsOfAPartJoinedByGreaterThan() {
		SuggestionLayout layout = SuggestionLayout.parse("bcpg:code, bcpg:erpCode,bcpg:productHierarchy1 > bcpg:productHierarchy2,", " bcpg:productState ");

		assertEquals(List.of(List.of("bcpg:code"), List.of("bcpg:erpCode"), List.of("bcpg:productHierarchy1", "bcpg:productHierarchy2")),
				layout.parts());
		assertEquals("bcpg:productState", layout.stateField());
	}

	@Test
	public void noConfigurationGivesAnEmptyLayout() {
		assertTrue(SuggestionLayout.parse("", "").isEmpty());
		assertTrue(SuggestionLayout.parse(" , ", " ").isEmpty());
	}
}
