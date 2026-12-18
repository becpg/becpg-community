package fr.becpg.repo.designer.service;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Writes the classpath resource bundle built from the published messages files sharing one base name.
 * <p>
 * A key missing from the language of the user must still resolve to a label. The root of the bundle therefore
 * carries the fallback messages: the root file when it is published, otherwise the file of the JVM default
 * language. Every UI language gets a file, so that the lookup never leaves the bundle for the JVM default locale.
 * </p>
 *
 * @author matthieu
 */
class MessagesBundleWriter {

	private static final String LOCALE_SEPARATOR = "_";
	private static final String BUNDLE_ID_SEPARATOR = "-";
	private static final String NO_LOCALE = "";
	private static final String NO_CONTENT = "";

	private final File classPathDir;
	private final List<String> uiLocales;
	private final Locale defaultLocale;

	/**
	 * Creates a writer.
	 *
	 * @param classPathDir the classpath directory receiving the bundle files
	 * @param uiLocales the locales of the UI languages
	 * @param defaultLocale the JVM default locale, whose language is the fallback when no root file is published
	 */
	MessagesBundleWriter(File classPathDir, List<String> uiLocales, Locale defaultLocale) {
		this.classPathDir = classPathDir;
		this.uiLocales = uiLocales;
		this.defaultLocale = defaultLocale;
	}

	/**
	 * Writes the bundle of a base name.
	 *
	 * @param baseName the base name shared by the files
	 * @param files the published messages files of this base name
	 * @param bundleId the identifier making the bundle name unique
	 * @return the name of the written bundle
	 * @throws IOException if a file cannot be read or written
	 */
	String write(String baseName, List<File> files, long bundleId) throws IOException {
		String bundleName = baseName + BUNDLE_ID_SEPARATOR + bundleId;
		String fallbackContent = readFallbackContent(files);
		Files.createDirectories(classPathDir.toPath());
		writeBundleFile(bundleName, NO_LOCALE, fallbackContent);
		for (String uiLocale : uiLocales) {
			writeBundleFile(bundleName, uiLocale, fallbackContent);
		}
		for (File file : files) {
			writeLocaleFile(bundleName, file);
		}
		return bundleName;
	}

	private String readFallbackContent(List<File> files) throws IOException {
		Optional<File> fallbackFile = findFile(files, false).or(() -> findFile(files, true));
		if (fallbackFile.isPresent()) {
			return Files.readString(fallbackFile.get().toPath());
		}
		return NO_CONTENT;
	}

	private Optional<File> findFile(List<File> files, boolean ofDefaultLanguage) {
		for (File file : files) {
			MessagesFileName messagesFileName = MessagesFileName.parse(file.getName());
			boolean matches = ofDefaultLanguage ? messagesFileName.isLanguage(defaultLocale) : !messagesFileName.hasLocale();
			if (matches) {
				return Optional.of(file);
			}
		}
		return Optional.empty();
	}

	private void writeLocaleFile(String bundleName, File file) throws IOException {
		MessagesFileName messagesFileName = MessagesFileName.parse(file.getName());
		if (messagesFileName.hasLocale()) {
			writeBundleFile(bundleName, messagesFileName.locale(), Files.readString(file.toPath()));
		}
	}

	private void writeBundleFile(String bundleName, String locale, String content) throws IOException {
		String localeSuffix = locale.isBlank() ? NO_LOCALE : LOCALE_SEPARATOR + locale;
		File bundleFile = new File(classPathDir, bundleName + localeSuffix + MessagesFileName.PROPERTIES);
		Files.writeString(bundleFile.toPath(), content, StandardCharsets.UTF_8);
	}
}
