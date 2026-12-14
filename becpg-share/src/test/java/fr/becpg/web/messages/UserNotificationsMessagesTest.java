package fr.becpg.web.messages;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

import org.junit.Test;

/**
 * Share ships its own {@code user-notifications.get} bundle in these languages. Its file wins over the beCPG
 * translations packaged in {@code share-becpg-i18n}, and it lacks the beCPG notification labels, which then fall back
 * on the server language (French labels in a German session, #29743). beCPG therefore ships the bundle in every one of
 * these languages, with all the keys of the base bundle.
 *
 * @author matthieu
 */
public class UserNotificationsMessagesTest {

    private static final Path PROFILE_FOLDER = Paths
            .get("src/main/assembly/config/alfresco/site-webscripts/org/alfresco/components/profile");
    private static final String BUNDLE_NAME = "user-notifications.get";
    private static final String PROPERTIES_EXTENSION = ".properties";
    private static final List<String> LANGUAGES_SHIPPED_BY_SHARE = Arrays.asList("de", "es", "fr", "it", "ja", "nb", "nl", "pt_BR",
            "ru", "zh_CN");

    @Test
    public void everyLanguageShippedByShareDefinesAllTheBeCPGLabels() throws IOException {
        Properties baseBundle = load(PROFILE_FOLDER.resolve(BUNDLE_NAME + PROPERTIES_EXTENSION));
        for (String language : LANGUAGES_SHIPPED_BY_SHARE) {
            Path bundlePath = PROFILE_FOLDER.resolve(BUNDLE_NAME + "_" + language + PROPERTIES_EXTENSION);
            assertTrue(bundlePath.getFileName() + " is missing", Files.exists(bundlePath));
            Properties bundle = load(bundlePath);
            for (String key : baseBundle.stringPropertyNames()) {
                String label = bundle.getProperty(key);
                assertNotNull(bundlePath.getFileName() + " has no " + key, label);
                assertFalse(bundlePath.getFileName() + " has an empty " + key, label.isBlank());
            }
        }
    }

    private static Properties load(Path bundle) throws IOException {
        Properties messages = new Properties();
        try (InputStream in = Files.newInputStream(bundle)) {
            messages.load(in);
        }
        return messages;
    }
}
