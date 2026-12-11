package fr.becpg.repo.designer.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Unit tests for {@link MessagesBundleWriter}.
 *
 * @author matthieu
 */
public class MessagesBundleWriterTest {

	private static final String BASE_NAME = "client-custom";
	private static final long BUNDLE_ID = 42L;
	private static final String SET_LABEL_KEY = "client.forms.set.gate.label";
	private static final String TITLE_KEY = "client.title";
	private static final List<String> UI_LOCALES = List.of("en", "fr", "de", "es");

	@Rule
	public TemporaryFolder temporaryFolder = new TemporaryFolder();

	private File publishedDir;
	private File classPathDir;
	private final List<File> publishedFiles = new ArrayList<>();

	@Before
	public void setUp() throws IOException {
		publishedDir = temporaryFolder.newFolder("published");
		classPathDir = new File(temporaryFolder.getRoot(), "classes");
	}

	@Test
	public void testKeyMissingFromUserLanguageFallsBackToDefaultLanguageFile() throws IOException {
		publish("_en", SET_LABEL_KEY + "=Gate\n" + TITLE_KEY + "=Title\n");
		publish("_fr", TITLE_KEY + "=Titre\n");

		ResourceBundle frenchBundle = writeAndLoad(Locale.UK, Locale.FRENCH);

		assertEquals("Gate", frenchBundle.getString(SET_LABEL_KEY));
		assertEquals("Titre", frenchBundle.getString(TITLE_KEY));
	}

	@Test
	public void testUiLanguageWithoutFileUsesDefaultLanguageFile() throws IOException {
		publish("_en", SET_LABEL_KEY + "=Gate\n");
		publish("_de", SET_LABEL_KEY + "=Tor\n");

		assertEquals("Gate", writeAndLoad(Locale.UK, new Locale("es")).getString(SET_LABEL_KEY));
	}

	@Test
	public void testRootFileWinsOverDefaultLanguageFileAsFallback() throws IOException {
		publish("", SET_LABEL_KEY + "=Root gate\n");
		publish("_en", SET_LABEL_KEY + "=Gate\n");
		publish("_fr", TITLE_KEY + "=Titre\n");

		assertEquals("Root gate", writeAndLoad(Locale.UK, Locale.FRENCH).getString(SET_LABEL_KEY));
	}

	@Test
	public void testUserLanguageFileWinsOverFallback() throws IOException {
		publish("_en", SET_LABEL_KEY + "=Gate\n");
		publish("_de", SET_LABEL_KEY + "=Tor\n");

		assertEquals("Tor", writeAndLoad(Locale.UK, Locale.GERMAN).getString(SET_LABEL_KEY));
	}

	@Test
	public void testCountryVariantIsWrittenUnderItsFullLocale() throws IOException {
		publish("_en", SET_LABEL_KEY + "=Gate\n");
		publish("_en_US", SET_LABEL_KEY + "=US gate\n");

		assertEquals("US gate", writeAndLoad(Locale.UK, Locale.US).getString(SET_LABEL_KEY));
	}

	@Test
	public void testNoFallbackWithoutRootNorDefaultLanguageFile() throws IOException {
		publish("_de", SET_LABEL_KEY + "=Tor\n");

		assertFalse(writeAndLoad(Locale.UK, Locale.FRENCH).containsKey(SET_LABEL_KEY));
	}

	private void publish(String localeSuffix, String content) throws IOException {
		File file = new File(publishedDir, BASE_NAME + localeSuffix + MessagesFileName.PROPERTIES);
		Files.writeString(file.toPath(), content);
		publishedFiles.add(file);
	}

	private ResourceBundle writeAndLoad(Locale defaultLocale, Locale userLocale) throws IOException {
		MessagesBundleWriter writer = new MessagesBundleWriter(classPathDir, UI_LOCALES, defaultLocale);
		String bundleName = writer.write(BASE_NAME, publishedFiles, BUNDLE_ID);
		try (URLClassLoader classLoader = new URLClassLoader(new URL[] { classPathDir.toURI().toURL() }, null)) {
			return ResourceBundle.getBundle(bundleName, userLocale, classLoader);
		}
	}
}
