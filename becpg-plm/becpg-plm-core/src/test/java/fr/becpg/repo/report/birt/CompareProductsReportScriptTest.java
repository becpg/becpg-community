package fr.becpg.repo.report.birt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.After;
import org.junit.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ImporterTopLevel;
import org.mozilla.javascript.ScriptableObject;

/**
 * Unit tests for the script of the simplified comparison report, CompareProducts.rptdesign (#38448):
 * number reading, percentage of the net weight, decimals, cost unit and indentation. The initialize
 * script of the template is run with Rhino, as BIRT runs it, with the BIRT Formatter and report
 * context stubbed on the JDK.
 */
public class CompareProductsReportScriptTest {

    private static final String TEMPLATE_PATH = "beCPG/birt/system/CompareProducts.rptdesign";

    private static final Pattern INITIALIZE_SCRIPT = Pattern.compile("<method name=\"initialize\"><!\\[CDATA\\[(.*?)\\]\\]></method>",
            Pattern.DOTALL);

    private static final String BIRT_STUBS = """
            var Formatter = { format: function(value, pattern) {
                return String(new java.text.DecimalFormat(pattern, java.text.DecimalFormatSymbols.getInstance(reportLocale)).format(value));
            } };
            var reportContext = { getLocale: function() { return reportLocale; } };
            """;

    private static final String NO_BREAK_SPACE = " ";

    private Context context;

    private ScriptableObject scope;

    @After
    public void tearDown() {
        Context.exit();
    }

    @Test
    public void readsTheDecimalCommaOfAFrenchQuantity() {
        loadTemplate(Locale.FRANCE);
        assertEquals("0.835", evaluate("String(toNum('0,835'))"));
    }

    @Test
    public void readsALoneCommaAsDecimalWhenTheLocaleDoesNotGroupWithIt() {
        loadTemplate(Locale.FRANCE);
        assertEquals("1.5", evaluate("String(toNum('1,500'))"));
    }

    @Test
    public void readsALoneCommaAsThousandsInEnglish() {
        loadTemplate(Locale.ENGLISH);
        assertEquals("1500", evaluate("String(toNum('1,500'))"));
    }

    @Test
    public void showsTheQuantityAsAPercentageOfTheNetWeight() {
        loadTemplate(Locale.ENGLISH);
        assertEquals("25 %", evaluate("CMP_NW[1] = 0.4; formatPerc('0.1', 1)"));
    }

    @Test
    public void showsTheWeightWhenTheProductHasNoNetWeight() {
        loadTemplate(Locale.ENGLISH);
        assertEquals("250 g", evaluate("formatPerc('0.25', 2)"));
    }

    @Test
    public void appendsTheUnitToACost() {
        loadTemplate(Locale.ENGLISH);
        assertEquals("1.6700 €/kg", evaluate("CMP_UNIT['Raw material cost|1'] = '€/kg'; fmtNum('1.67', 'bcpg:costListValue', 'Raw material cost', 1)"));
    }

    @Test
    public void roundsAToxicityToAnInteger() {
        loadTemplate(Locale.ENGLISH);
        assertEquals("100", evaluate("fmtNum('99.6', 'bcpg:toxListValue', null, 1)"));
    }

    @Test
    public void keepsUpToSixDecimalsWithoutTrailingZeros() {
        loadTemplate(Locale.ENGLISH);
        assertEquals("0.000123|100|2.5", evaluate("fmtNum('0.0001234', 'bcpg:nutListValue', null, 1) + '|' "
                + "+ fmtNum('99.99999999999999', 'bcpg:nutListValue', null, 1) + '|' + fmtNum('2.50', 'bcpg:nutListValue', null, 1)"));
    }

    @Test
    public void formatsANumberGroupedByThousands() {
        loadTemplate(Locale.ENGLISH);
        assertEquals("1,448.8667", evaluate("fmtNum('1,448.8667', 'bcpg:nutListValue', null, 1)"));
    }

    @Test
    public void leavesAValueThatIsNotANumberAsItIs() {
        loadTemplate(Locale.ENGLISH);
        assertEquals("Red|1.2.3", evaluate("fmtNum('Red', 'bcpg:pclValue', null, 1) + '|' + fmtNum('1.2.3', 'bcpg:pclValue', null, 1)"));
    }

    @Test
    public void indentsAComponentUnderItsPhase() {
        loadTemplate(Locale.ENGLISH);
        String label = evaluate("CMP_DEPTH['Water'] = 2; CMP_DEPTH['Phase A'] = 1; compoLabel('Water') + '|' + compoLabel('Phase A')");
        assertTrue(label, label.startsWith(NO_BREAK_SPACE.repeat(4) + "Water|Phase A"));
    }

    private void loadTemplate(Locale locale) {
        context = Context.enter();
        scope = new ImporterTopLevel(context);
        ScriptableObject.putProperty(scope, "reportLocale", Context.javaToJS(locale, scope));
        context.evaluateString(scope, BIRT_STUBS, "birt-stubs", 1, null);
        context.evaluateString(scope, readInitializeScript(), TEMPLATE_PATH, 1, null);
    }

    private String evaluate(String script) {
        return Context.toString(context.evaluateString(scope, script, "test", 1, null));
    }

    private static String readInitializeScript() {
        try (InputStream in = CompareProductsReportScriptTest.class.getClassLoader().getResourceAsStream(TEMPLATE_PATH)) {
            Matcher matcher = INITIALIZE_SCRIPT.matcher(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            if (!matcher.find()) {
                throw new IllegalStateException("No initialize script in " + TEMPLATE_PATH);
            }
            return matcher.group(1);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + TEMPLATE_PATH, e);
        }
    }
}
