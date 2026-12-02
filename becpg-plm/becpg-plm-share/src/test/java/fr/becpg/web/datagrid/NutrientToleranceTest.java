package fr.becpg.web.datagrid;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ScriptableObject;

/**
 * Unit tests for beCPG.util.NutrientTolerance of nutrient-unit.js (#38976): the tolerances shown under
 * a declared nutrient value, both sides for the EU, one side for Canada.
 */
public class NutrientToleranceTest {

    private static final Path SCRIPT_PATH = Path.of("src/main/assembly/web/modules/custom-entity-datagrid/nutrient-unit.js");

    private static final String NONE = "null";

    private Context context;

    private ScriptableObject scope;

    @Before
    public void setUp() throws IOException {
        context = Context.enter();
        scope = context.initStandardObjects();
        context.evaluateString(scope, "var beCPG = { util: {} };", "stub", 1, null);
        context.evaluateString(scope, Files.readString(SCRIPT_PATH, StandardCharsets.UTF_8), SCRIPT_PATH.toString(), 1, null);
    }

    @After
    public void tearDown() {
        Context.exit();
    }

    @Test
    public void readsTheSwappedHistoricalKeys() {
        String jsonData = "{tu: {EU: 36.6}, tl: {EU: 52.6}}";

        assertEquals("36.6", read(jsonData, "EU", "min"));
        assertEquals("52.6", read(jsonData, "EU", "max"));
        assertEquals("range", kind(jsonData, "EU"));
    }

    @Test
    public void readsTheBoundedSideOfACanadianNutrient() {
        String jsonData = "{tu: {CA: 31.5}, tl: {EU: 9}}";

        assertEquals(NONE, read(jsonData, "CA", "max"));
        assertEquals("min", kind(jsonData, "CA"));
        assertEquals("max", kind("{tl: {CA: 10}}", "CA"));
    }

    @Test
    public void leavesOutAMinimumOfZero() {
        assertEquals("max", kind("{tu: {CA: 0}, tl: {CA: 2.39}}", "CA"));
        assertEquals(NONE, evaluate("String(beCPG.util.NutrientTolerance.read({tu: {CA: 0}}, 'CA'))"));
    }

    @Test
    public void readsNoToleranceForARegulationWithout() {
        assertEquals(NONE, evaluate("String(beCPG.util.NutrientTolerance.read({v: {US: 40}}, 'US'))"));
    }

    private String read(String jsonData, String regulationKey, String side) {
        return evaluate("String(beCPG.util.NutrientTolerance.read(" + jsonData + ", '" + regulationKey + "')." + side + ")");
    }

    private String kind(String jsonData, String regulationKey) {
        return evaluate("var t = beCPG.util.NutrientTolerance; t.kind(t.read(" + jsonData + ", '" + regulationKey + "'))");
    }

    private String evaluate(String script) {
        return Context.toString(context.evaluateString(scope, script, "test", 1, null));
    }
}
