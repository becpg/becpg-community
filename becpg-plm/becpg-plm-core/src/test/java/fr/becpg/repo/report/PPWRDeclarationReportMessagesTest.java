package fr.becpg.repo.report;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * Checks that every message the PPWR declaration of conformity looks up, in its template and in its aggregate
 * definition, is defined in each of its bundles, which are the only ones stored next to the template on every
 * instance.
 */
public class PPWRDeclarationReportMessagesTest {

	private static final String TEMPLATE_FOLDER = "beCPG/birt/document/product/default/";
	private static final String TEMPLATE = TEMPLATE_FOLDER + "PPWRDeclarationReport.rptdesign";
	private static final String AGGREGATE = TEMPLATE_FOLDER + "PPWRDeclarationReport.agg.json";
	private static final List<String> BUNDLES = List.of("PPWRDeclarationReport.properties", "PPWRDeclarationReport_fr.properties",
			"PPWRDeclarationReport_es.properties", "PPWRDeclarationReport_it.properties", "PPWRDeclarationReport_nl.properties",
			"PPWRDeclarationReport_sv.properties", "PPWRDeclarationReport_fi.properties", "PPWRDeclarationReport_ru.properties",
			"PPWRDeclarationReport_pt.properties");

	/** Keys the template builds at run time from a prefix and a status, an article or a score step. */
	private static final List<String> DYNAMIC_KEYS = List.of("becpg.report.ppwr.status.YES", "becpg.report.ppwr.status.NO",
			"becpg.report.ppwr.status.NA", "becpg.report.ppwr.status.NOT_STATED", "becpg.report.ppwr.status.NOT_EVALUATED",
			"becpg.report.ppwr.status.TO_COMPLETE", "becpg.report.ppwr.article.5.1", "becpg.report.ppwr.article.5.4",
			"becpg.report.ppwr.article.5.5", "becpg.report.ppwr.article.BPA", "becpg.report.ppwr.article.6", "becpg.report.ppwr.article.7",
			"becpg.report.ppwr.article.9", "becpg.report.ppwr.article.10", "becpg.report.ppwr.article.11",
			"becpg.report.ppwr.step.PPWRSUBSTANCES_REFUSED", "becpg.report.ppwr.step.PPWRSUBSTANCES_NOT_STATED",
			"becpg.report.ppwr.step.PPWRRECYCLED_BELOW_MINIMUM", "becpg.report.ppwr.step.PPWRRECYCLED_NOT_STATED");

	private static final Pattern KEY_ATTRIBUTE = Pattern.compile("key=\"([^\"]+)\"");
	private static final Pattern REPORT_KEY_LITERAL = Pattern.compile("\"(becpg\\.report\\.ppwr\\.[A-Za-z0-9_.]+)\"");

	private static final String KEY_PREFIX_END = ".";

	@Test
	public void everyMessageOfTheDeclarationIsDefinedInEachBundle() throws IOException {
		Set<String> keys = readKeys();
		assertTrue("The template should look up messages", keys.size() > 40);
		for (String bundle : BUNDLES) {
			Properties messages = readBundle(bundle);
			Set<String> missing = new TreeSet<>();
			for (String key : keys) {
				if (!messages.containsKey(key)) {
					missing.add(key);
				}
			}
			assertTrue("Messages missing from " + bundle + ": " + missing, missing.isEmpty());
		}
	}

	@Test
	public void theSuppliersDeclarationsAreCollectedFromEveryPackaging() throws IOException {
		String aggregate = new String(readResource(AGGREGATE), StandardCharsets.UTF_8);
		assertTrue(aggregate.contains("\"scope\": \"PACKAGING_CHILDREN\""));
		assertTrue(aggregate.contains("bcpg:documentTypeRef|bcpg:charactName=PPWR declaration of conformity"));
		assertTrue("Every packaging level is collected", !aggregate.contains("pkgLevel"));
	}

	/**
	 * Collects the keys of the localized texts of the template and of the aggregate definition, and the keys the
	 * template builds at run time.
	 *
	 * @return the message keys of the declaration
	 * @throws IOException if a resource cannot be read
	 */
	private static Set<String> readKeys() throws IOException {
		String sources = new String(readResource(TEMPLATE), StandardCharsets.UTF_8).replace("&quot;", "\"")
				+ new String(readResource(AGGREGATE), StandardCharsets.UTF_8);
		Set<String> keys = new TreeSet<>(DYNAMIC_KEYS);
		for (Pattern pattern : new Pattern[] { KEY_ATTRIBUTE, REPORT_KEY_LITERAL }) {
			Matcher matcher = pattern.matcher(sources);
			while (matcher.find()) {
				if (!matcher.group(1).endsWith(KEY_PREFIX_END)) {
					keys.add(matcher.group(1));
				}
			}
		}
		return keys;
	}

	/**
	 * Reads a bundle stored next to the template.
	 *
	 * @param name the file name of the bundle
	 * @return its messages
	 * @throws IOException if the bundle cannot be read
	 */
	private static Properties readBundle(String name) throws IOException {
		Properties properties = new Properties();
		try (InputStream in = PPWRDeclarationReportMessagesTest.class.getClassLoader().getResourceAsStream(TEMPLATE_FOLDER + name)) {
			assertNotNull("Missing bundle " + name, in);
			properties.load(in);
		}
		return properties;
	}

	/**
	 * Reads a resource of the module.
	 *
	 * @param path the classpath of the resource
	 * @return its bytes
	 * @throws IOException if the resource cannot be read
	 */
	private static byte[] readResource(String path) throws IOException {
		try (InputStream in = PPWRDeclarationReportMessagesTest.class.getClassLoader().getResourceAsStream(path)) {
			assertNotNull("Missing resource " + path, in);
			return in.readAllBytes();
		}
	}
}
