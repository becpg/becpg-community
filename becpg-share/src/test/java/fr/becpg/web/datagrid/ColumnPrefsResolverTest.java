package fr.becpg.web.datagrid;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ScriptableObject;

/**
 * Unit tests for the ColumnPrefsResolver of column-prefs.lib.js (#38544), run with Rhino as Share runs
 * its web scripts.
 */
public class ColumnPrefsResolverTest {

    private static final String LIB_PATH = "alfresco/site-webscripts/org/alfresco/modules/entity-datagrid/include/column-prefs.lib.js";

    private static final String ROOT = "fr.becpg.formulation.dashlet.custom.datagrid-prefs";

    private static final String MINI_COLUMN = "bcpg_nutList.bcpg_nutListMini";

    private static final String ITEM_TYPE_CHOICE = "item-type";

    private static final String ENTITY_TYPE_CHOICE = "entity-type";

    private Context context;

    private ScriptableObject scope;

    @Before
    public void setUp() throws IOException {
        context = Context.enter();
        scope = context.initStandardObjects();
        context.evaluateString(scope, readLib(), LIB_PATH, 1, null);
        context.evaluateString(scope, "var saved = {}; function read(path) { return saved[path] !== undefined ? saved[path] : null; }", "stub", 1,
                null);
    }

    @After
    public void tearDown() {
        Context.exit();
    }

    @Test
    public void readsTheChoicesOfTheEntityTypeFirst() {
        save(ROOT + ".bcpg_nutList", "{}");
        save(ROOT + ".bcpg_nutList.bcpg_nutListMini", quote(ITEM_TYPE_CHOICE));
        save(ROOT + ".entityType.bcpg_finishedProduct.bcpg_nutList", "{}");
        save(ROOT + ".entityType.bcpg_finishedProduct.bcpg_nutList.bcpg_nutListMini", quote(ENTITY_TYPE_CHOICE));

        assertEquals(ENTITY_TYPE_CHOICE, resolve("'bcpg:finishedProduct'", MINI_COLUMN));
    }

    @Test
    public void fallsBackOnTheChoicesOfTheItemType() {
        save(ROOT + ".bcpg_nutList", "{}");
        save(ROOT + ".bcpg_nutList.bcpg_nutListMini", quote(ITEM_TYPE_CHOICE));
        save(ROOT + ".entityType.bcpg_finishedProduct.bcpg_nutList", "{}");

        assertEquals(ITEM_TYPE_CHOICE, resolve("'bcpg:productSpecification'", MINI_COLUMN));
    }

    @Test
    public void keepsTheEntityTypeChoicesWholeWhenAColumnIsMissing() {
        save(ROOT + ".bcpg_nutList.bcpg_nutListMini", quote(ITEM_TYPE_CHOICE));
        save(ROOT + ".entityType.bcpg_finishedProduct.bcpg_nutList", "{}");

        assertEquals("null", resolve("'bcpg:finishedProduct'", MINI_COLUMN));
    }

    @Test
    public void readsTheItemTypeChoicesWithoutEntityType() {
        save(ROOT + ".bcpg_nutList.bcpg_nutListMini", quote(ITEM_TYPE_CHOICE));

        assertEquals(ITEM_TYPE_CHOICE, resolve("null", MINI_COLUMN));
    }

    @Test
    public void ignoresAnEntityTypeThatIsNotAPrefixedName() {
        save(ROOT + ".bcpg_nutList.bcpg_nutListMini", quote(ITEM_TYPE_CHOICE));
        save(ROOT + ".entityType.x.y.bcpg_nutList", "{}");

        assertEquals(ITEM_TYPE_CHOICE, resolve("'x.y'", MINI_COLUMN));
    }

    @Test
    public void readsNestedColumnsUnderTheSameItemType() {
        save(ROOT + ".entityType.bcpg_finishedProduct.bcpg_compoList", "{}");
        save(ROOT + ".entityType.bcpg_finishedProduct.bcpg_compoList.compoListProduct_bcpg_code", quote(ENTITY_TYPE_CHOICE));

        assertEquals(ENTITY_TYPE_CHOICE, resolve("'bcpg:finishedProduct'", "bcpg_compoList.compoListProduct_bcpg_code"));
    }

    private void save(String path, String jsValue) {
        context.evaluateString(scope, "saved['" + path + "'] = " + jsValue + ";", "save", 1, null);
    }

    private String resolve(String jsEntityType, String prefKey) {
        Object result = context.evaluateString(scope,
                "String(new ColumnPrefsResolver('" + ROOT + "', " + jsEntityType + ", read).getColumnPreference('" + prefKey + "'))", "resolve", 1,
                null);
        return Context.toString(result);
    }

    private static String quote(String value) {
        return "'" + value + "'";
    }

    private static String readLib() throws IOException {
        try (InputStream in = ColumnPrefsResolverTest.class.getClassLoader().getResourceAsStream(LIB_PATH)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
