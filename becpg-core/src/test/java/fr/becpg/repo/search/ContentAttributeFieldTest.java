package fr.becpg.repo.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Locale;
import java.util.Optional;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.ContentData;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.junit.Test;

/**
 * Unit tests of {@link ContentAttributeField}.
 */
public class ContentAttributeFieldTest {

    private static final String CM = NamespaceService.CONTENT_MODEL_1_0_URI;
    private static final String PDF = "application/pdf";
    private static final ContentData CONTENT = new ContentData("store://content.bin", PDF, 2048L, "UTF-8", Locale.ENGLISH);

    @Test
    public void aContentFieldNameSplitsIntoItsPropertyAndAttribute() {
        ContentAttributeField field = ContentAttributeField.of(QName.createQName(CM, "content.mimetype")).orElseThrow();

        assertEquals(ContentModel.PROP_CONTENT, field.contentProperty());
        assertEquals(ContentAttributeField.Attribute.MIMETYPE, field.attribute());
    }

    @Test
    public void aPropertyNameIsNotAContentField() {
        assertTrue(ContentAttributeField.of(ContentModel.PROP_NAME).isEmpty());
        assertTrue(ContentAttributeField.of(QName.createQName(CM, "content.encoding")).isEmpty());
    }

    @Test
    public void theAttributesAreReadFromTheContentData() {
        assertEquals(Optional.of(PDF), ContentAttributeField.of(QName.createQName(CM, "content.mimetype")).orElseThrow().read(CONTENT));
        assertEquals(Optional.of(2048L), ContentAttributeField.of(QName.createQName(CM, "content.size")).orElseThrow().read(CONTENT));
    }

    @Test
    public void aNodeWithoutContentHasNoAttribute() {
        assertTrue(ContentAttributeField.of(QName.createQName(CM, "content.size")).orElseThrow().read(null).isEmpty());
    }
}
