package fr.becpg.repo.entity.remote.extractor;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Unit tests for {@link DataListKey}.
 */
public class DataListKeyTest {

    private static final String NAME_SEPARATOR = "|";

    private static final String ITEM_TYPE_SEPARATOR = "@";

    private static final String SURVEY_LIST = "survey:surveyList";

    private static final String SECONDARY_SURVEY_LIST_NAME = "surveyList@1";

    private static final String PACKAGING_LIST = "bcpg:packagingList";

    private static final String PACKAGING_LIST_NAME = "packagingList";

    private static final String PACKAGING_KIT = "bcpg:packagingKit";

    private static final String COMPO_LIST = "bcpg:compoList";

    private static final String COMPO_LIST_NAME = "compoList";

    private static final String NO_NAME = "";

    @Test
    public void defaultListKeepsItsTypeAndHasNoName() {
        DataListKey key = DataListKey.parse(SURVEY_LIST);

        assertEquals(new DataListKey(SURVEY_LIST, SURVEY_LIST, NO_NAME), key);
        assertEquals(SURVEY_LIST, key.qualifiedListName());
    }

    @Test
    public void listNameHoldingAnAtSignIsNotReadAsAnItemType() {
        DataListKey key = DataListKey.parse(named(SURVEY_LIST, SECONDARY_SURVEY_LIST_NAME));

        assertEquals(new DataListKey(SURVEY_LIST, SURVEY_LIST, SECONDARY_SURVEY_LIST_NAME), key);
        assertEquals(named(SURVEY_LIST, SECONDARY_SURVEY_LIST_NAME), key.qualifiedListName());
    }

    @Test
    public void nestedItemTypeIsReadFromTheTypePart() {
        DataListKey key = DataListKey.parse(nested(PACKAGING_LIST, PACKAGING_KIT));

        assertEquals(new DataListKey(PACKAGING_LIST, PACKAGING_KIT, NO_NAME), key);
        assertEquals(PACKAGING_LIST, key.qualifiedListName());
    }

    @Test
    public void namedListWithNestedItemTypeKeepsBothParts() {
        DataListKey key = DataListKey.parse(named(nested(PACKAGING_LIST, PACKAGING_KIT), PACKAGING_LIST_NAME));

        assertEquals(new DataListKey(PACKAGING_LIST, PACKAGING_KIT, PACKAGING_LIST_NAME), key);
        assertEquals(named(PACKAGING_LIST, PACKAGING_LIST_NAME), key.qualifiedListName());
    }

    @Test
    public void nestedItemTypeAndListNameHoldingAnAtSignAreBothKept() {
        DataListKey key = DataListKey.parse(named(nested(SURVEY_LIST, SURVEY_LIST), SECONDARY_SURVEY_LIST_NAME));

        assertEquals(new DataListKey(SURVEY_LIST, SURVEY_LIST, SECONDARY_SURVEY_LIST_NAME), key);
    }

    @Test
    public void namedListKeepsItsTypeAsItemType() {
        DataListKey key = DataListKey.parse(named(COMPO_LIST, COMPO_LIST_NAME));

        assertEquals(new DataListKey(COMPO_LIST, COMPO_LIST, COMPO_LIST_NAME), key);
        assertEquals(named(COMPO_LIST, COMPO_LIST_NAME), key.qualifiedListName());
    }

    @Test
    public void emptyListNameFallsBackToTheDefaultList() {
        DataListKey key = DataListKey.parse(COMPO_LIST + NAME_SEPARATOR);

        assertEquals(new DataListKey(COMPO_LIST, COMPO_LIST, NO_NAME), key);
        assertEquals(COMPO_LIST, key.qualifiedListName());
    }

    private static String named(String typePart, String listName) {
        return String.join(NAME_SEPARATOR, typePart, listName);
    }

    private static String nested(String listType, String itemType) {
        return String.join(ITEM_TYPE_SEPARATOR, listType, itemType);
    }
}
