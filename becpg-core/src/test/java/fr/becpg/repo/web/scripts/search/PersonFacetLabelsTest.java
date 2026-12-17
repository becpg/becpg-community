package fr.becpg.repo.web.scripts.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Map;
import java.util.Optional;

import org.alfresco.model.ContentModel;
import org.junit.Test;

/**
 * Unit tests of the labels of the facets holding user names.
 */
public class PersonFacetLabelsTest {

    private static final String LOGIN = "jdoe";
    private static final String UNNAMED_LOGIN = "robot";

    private final PersonFacetLabels labels = new PersonFacetLabels(login -> Map.of(LOGIN, "John Doe", UNNAMED_LOGIN, "").get(login));

    @Test
    public void aCreatorIsLabelledWithTheNameOfThePerson() {
        assertEquals(Optional.of("John Doe"), labels.labelOf(ContentModel.PROP_CREATOR, LOGIN));
        assertEquals(Optional.of("John Doe"), labels.labelOf(ContentModel.PROP_MODIFIER, LOGIN));
    }

    @Test
    public void aPersonWithoutNameIsLabelledWithTheLogin() {
        assertEquals(Optional.of(UNNAMED_LOGIN), labels.labelOf(ContentModel.PROP_CREATOR, UNNAMED_LOGIN));
        assertEquals(Optional.of("unknown"), labels.labelOf(ContentModel.PROP_CREATOR, "unknown"));
    }

    @Test
    public void anotherFieldIsNotAPersonField() {
        assertTrue(labels.labelOf(ContentModel.PROP_NAME, LOGIN).isEmpty());
    }
}
