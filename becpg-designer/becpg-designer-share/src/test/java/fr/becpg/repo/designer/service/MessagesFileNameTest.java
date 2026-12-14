package fr.becpg.repo.designer.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Locale;

import org.junit.Test;

/**
 * Unit tests for {@link MessagesFileName}.
 *
 * @author matthieu
 */
public class MessagesFileNameTest {

	private static final String BASE_NAME = "pasquier-custom";

	@Test
	public void testRootBundleHasNoLocale() {
		MessagesFileName messagesFileName = MessagesFileName.parse(BASE_NAME + ".properties");

		assertEquals(BASE_NAME, messagesFileName.baseName());
		assertEquals("", messagesFileName.locale());
		assertFalse(messagesFileName.hasLocale());
	}

	@Test
	public void testLanguageLocale() {
		MessagesFileName messagesFileName = MessagesFileName.parse(BASE_NAME + "_fr.properties");

		assertEquals(BASE_NAME, messagesFileName.baseName());
		assertEquals("fr", messagesFileName.locale());
	}

	@Test
	public void testCountryVariantIsKeptWhole() {
		MessagesFileName messagesFileName = MessagesFileName.parse(BASE_NAME + "_en_US.properties");

		assertEquals(BASE_NAME, messagesFileName.baseName());
		assertEquals("en_US", messagesFileName.locale());
	}

	@Test
	public void testLanguageFileMatchesLocaleLanguageWhateverTheCase() {
		assertTrue(MessagesFileName.parse(BASE_NAME + "_en.properties").isLanguage(Locale.UK));
		assertTrue(MessagesFileName.parse(BASE_NAME + "_FR.properties").isLanguage(Locale.FRANCE));
	}

	@Test
	public void testRootAndCountryVariantAreNotLanguageFiles() {
		assertFalse(MessagesFileName.parse(BASE_NAME + ".properties").isLanguage(Locale.UK));
		assertFalse(MessagesFileName.parse(BASE_NAME + "_en_US.properties").isLanguage(Locale.US));
		assertFalse(MessagesFileName.parse(BASE_NAME + "_de.properties").isLanguage(Locale.UK));
	}

	@Test
	public void testRootFileName() {
		assertEquals(BASE_NAME + ".properties", MessagesFileName.parse(BASE_NAME + "_en_US.properties").rootFileName());
	}
}
