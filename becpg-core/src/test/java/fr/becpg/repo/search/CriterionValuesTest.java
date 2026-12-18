package fr.becpg.repo.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

/**
 * Unit tests of the values of a criterion picked several times.
 */
public class CriterionValuesTest {

    private static final String VALID = "Valid";
    private static final String TO_VALIDATE = "ToValidate";
    private static final String WITH_COMMA = "Valid, draft";

    @Test
    public void joinedValuesAreSplitBack() {
        String criterion = CriterionValues.join(List.of(VALID, WITH_COMMA));

        assertTrue(CriterionValues.isMultiple(criterion));
        assertEquals(List.of(VALID, WITH_COMMA), CriterionValues.split(criterion));
    }

    @Test
    public void aPlainValueIsASingleValue() {
        assertFalse(CriterionValues.isMultiple(WITH_COMMA));
        assertEquals(List.of(WITH_COMMA), CriterionValues.split(WITH_COMMA));
    }

    @Test
    public void blankValuesAreLeftOut() {
        assertEquals(VALID, CriterionValues.join(List.of(" ", VALID, "")));
        assertTrue(CriterionValues.split(null).isEmpty());
    }

    @Test
    public void nodeReferencesBecomeCommaSeparated() {
        assertEquals(VALID + "," + TO_VALIDATE, CriterionValues.toCommaSeparated(CriterionValues.join(List.of(VALID, TO_VALIDATE))));
    }
}
