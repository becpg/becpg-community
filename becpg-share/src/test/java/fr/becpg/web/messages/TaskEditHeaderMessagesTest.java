package fr.becpg.web.messages;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

import org.junit.Test;

/**
 * beCPG ships the German bundle of Share's task edit header to replace Share's own wording, which translates the
 * Claim button of a pooled task as "Anspruch" (#39539). The file replaces Share's one, so it must keep every key.
 *
 * @author matthieu
 */
public class TaskEditHeaderMessagesTest {

    private static final Path GERMAN_BUNDLE = Paths
            .get("src/main/assembly/config/alfresco/site-webscripts/org/alfresco/components/workflow/task-edit-header.get_de.properties");
    private static final String SHARE_WORDING = "Anspruch";
    private static final int SHARE_KEY_COUNT = 17;

    @Test
    public void theClaimButtonReadsAufgabeUebernehmen() throws IOException {
        assertEquals("Aufgabe übernehmen", load().getProperty("button.claim"));
    }

    @Test
    public void noClaimMessageKeepsShareWording() throws IOException {
        Properties messages = load();
        for (String key : messages.stringPropertyNames()) {
            assertFalse(key, messages.getProperty(key).contains(SHARE_WORDING));
        }
    }

    @Test
    public void theBundleKeepsEveryKeyOfShare() throws IOException {
        assertEquals(SHARE_KEY_COUNT, load().size());
    }

    private static Properties load() throws IOException {
        Properties messages = new Properties();
        try (InputStream in = Files.newInputStream(GERMAN_BUNDLE)) {
            messages.load(in);
        }
        return messages;
    }
}
