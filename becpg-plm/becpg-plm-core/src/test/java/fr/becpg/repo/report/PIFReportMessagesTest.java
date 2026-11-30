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
 * Checks that every message the PIF report template looks up is defined in the PIF bundles, which are the only ones
 * stored next to the template on every instance.
 */
public class PIFReportMessagesTest {

    private static final String TEMPLATE_FOLDER = "beCPG/birt/document/product/default/";
    private static final String TEMPLATE = TEMPLATE_FOLDER + "PIFReport.rptdesign";
    private static final List<String> BUNDLES = List.of("PIFReport.properties", "PIFReport_en.properties", "PIFReport_fr.properties");

    private static final Pattern KEY_ATTRIBUTE = Pattern.compile("key=\"([^\"]+)\"");
    private static final Pattern MESSAGE_LOOKUP = Pattern.compile("getMessage\\(\\s*\"([^\"]+)\"");
    private static final Pattern REPORT_KEY_LITERAL = Pattern.compile("\"(becpg\\.report\\.[A-Za-z0-9_.]+)\"");

    @Test
    public void everyMessageOfTheTemplateIsDefinedInEachPifBundle() throws IOException {
        Set<String> keys = readTemplateKeys();
        assertTrue("The template should look up messages", keys.size() > 10);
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
    public void yesAndNoColumnsUseThePifKeys() throws IOException {
        Set<String> keys = readTemplateKeys();
        assertTrue(keys.contains("becpg.report.pif.yes"));
        assertTrue(keys.contains("becpg.report.pif.no"));
        assertTrue("yes and no come from the product report bundle, absent next to the template", !keys.contains("yes") && !keys.contains("no"));
    }

    /**
     * Collects the keys of the localized texts and the keys given as literals to the message lookups of the template.
     *
     * @return the message keys of the template
     * @throws IOException if the template cannot be read
     */
    private static Set<String> readTemplateKeys() throws IOException {
        String template = new String(readResource(TEMPLATE), StandardCharsets.UTF_8).replace("&quot;", "\"");
        Set<String> keys = new TreeSet<>();
        for (Pattern pattern : new Pattern[] { KEY_ATTRIBUTE, MESSAGE_LOOKUP, REPORT_KEY_LITERAL }) {
            Matcher matcher = pattern.matcher(template);
            while (matcher.find()) {
                keys.add(matcher.group(1));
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
        try (InputStream in = PIFReportMessagesTest.class.getClassLoader().getResourceAsStream(TEMPLATE_FOLDER + name)) {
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
        try (InputStream in = PIFReportMessagesTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull("Missing resource " + path, in);
            return in.readAllBytes();
        }
    }
}
