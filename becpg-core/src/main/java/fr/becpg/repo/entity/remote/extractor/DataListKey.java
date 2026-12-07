package fr.becpg.repo.entity.remote.extractor;

/**
 * Key of a datalist in the JSON format of the remote API: {@code type}, {@code type|listName},
 * {@code type@itemType} or {@code type@itemType|listName}.
 * <p>
 * The item type separator is only read in the type part: a list name may itself hold it, as the
 * secondary survey lists {@code surveyList@1} to {@code surveyList@3} do.
 *
 * @param listType the qualified type of the datalist, e.g. {@code survey:surveyList}
 * @param itemType the qualified type of the items of the datalist
 * @param listName the name of the datalist, empty for the default list of its type
 */
record DataListKey(String listType, String itemType, String listName) {

    private static final String NAME_SEPARATOR = "|";

    private static final String ITEM_TYPE_SEPARATOR = "@";

    /**
     * Parses the key of a datalist.
     *
     * @param key the key of the datalist in the JSON payload
     * @return the parsed key
     */
    static DataListKey parse(String key) {
        int nameIndex = key.indexOf(NAME_SEPARATOR);
        String typePart = nameIndex < 0 ? key : key.substring(0, nameIndex);
        String listName = nameIndex < 0 ? "" : key.substring(nameIndex + 1);

        int itemTypeIndex = typePart.indexOf(ITEM_TYPE_SEPARATOR);
        if (itemTypeIndex < 0) {
            return new DataListKey(typePart, typePart, listName);
        }
        return new DataListKey(typePart.substring(0, itemTypeIndex), typePart.substring(itemTypeIndex + 1), listName);
    }

    /**
     * Returns the list type followed by the list name when there is one.
     *
     * @return the qualified list name
     */
    String qualifiedListName() {
        return listName.isEmpty() ? listType : String.join(NAME_SEPARATOR, listType, listName);
    }
}
