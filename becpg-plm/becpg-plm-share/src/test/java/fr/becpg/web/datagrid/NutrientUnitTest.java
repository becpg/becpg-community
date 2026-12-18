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
 * Unit tests for beCPG.util.NutrientUnit of nutrient-unit.js (#38976): the measure goes in the cells
 * of a nutrient grid, the basis in the title of the column.
 */
public class NutrientUnitTest {

    private static final Path SCRIPT_PATH = Path.of("src/main/assembly/web/modules/custom-entity-datagrid/nutrient-unit.js");

    private static final String NON_BREAKING_SPACE = " ";

    private static final String NO_BASIS = "";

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
    public void splitsTheMeasureFromTheBasis() {
        assertEquals("kcal", measureOf("'kcal/100g'"));
        assertEquals("/100g", basisOf("'kcal/100g'"));
    }

    @Test
    public void splitsALiquidBasis() {
        assertEquals("mg", measureOf("'mg/100mL'"));
        assertEquals("/100mL", basisOf("'mg/100mL'"));
    }

    @Test
    public void keepsAUnitWithoutBasisWhole() {
        assertEquals("%", measureOf("'%'"));
        assertEquals(NO_BASIS, basisOf("'%'"));
    }

    @Test
    public void readsNoUnit() {
        assertEquals("null", measureOf("null"));
        assertEquals(NO_BASIS, basisOf("null"));
    }

    @Test
    public void spacesTheQuantityOfTheBasisFromItsUnit() {
        assertEquals("/100" + NON_BREAKING_SPACE + "g", formatBasis("/100g"));
        assertEquals("/100" + NON_BREAKING_SPACE + "mL", formatBasis("/100mL"));
        assertEquals("/2,2" + NON_BREAKING_SPACE + "L", formatBasis("/2,2L"));
    }

    @Test
    public void keepsABasisWithoutQuantity() {
        assertEquals("/kg", formatBasis("/kg"));
    }

    private String measureOf(String jsUnit) {
        return evaluate("String(beCPG.util.NutrientUnit.split(" + jsUnit + ").measure)");
    }

    private String basisOf(String jsUnit) {
        return evaluate("beCPG.util.NutrientUnit.split(" + jsUnit + ").basis");
    }

    private String formatBasis(String basis) {
        return evaluate("beCPG.util.NutrientUnit.formatBasis('" + basis + "')");
    }

    private String evaluate(String script) {
        return Context.toString(context.evaluateString(scope, script, "test", 1, null));
    }
}
