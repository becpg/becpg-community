package fr.becpg.web.product;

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
 * Unit tests for the "Create..." menu of the product repository, product-create-menu.lib.js (#38472),
 * run with Rhino as Share runs its web scripts.
 */
public class ProductCreateMenuTest {

    private static final String LIB_PATH = "alfresco/site-webscripts/org/alfresco/components/product/product-create-menu.lib.js";

    private static final String LINKS = "["
            + "{icon: 'plain-text', label: 'create-content.text', page: 'create-content?destination={nodeRef}&itemId=cm:content&mimeType=text/plain'},"
            + "{icon: 'finishedProduct', label: 'menu.create-content.finishedProduct', page: 'create-content?destination={nodeRef}&itemId=bcpg:finishedProduct&formId=create&isEntity=true'},"
            + "{icon: 'localSemiFinishedProduct', label: 'menu.create-content.localSemiFinishedProduct', page: 'create-content?destination={nodeRef}&itemId=bcpg:localSemiFinishedProduct&formId=create&isEntity=true'},"
            + "{icon: 'nc', label: 'menu.create-content.nc', page: 'create-content?destination={nodeRef}&itemId=qa:nc&formId=create&isEntity=true'},"
            + "{icon: 'entity', label: 'menu.create-content.entity', page: 'create-content?destination={nodeRef}&itemId=bcpg:entityV2&formId=create-entity&isEntity=true'}"
            + "]";

    private static final String TARGET = "{site: 'products', destination: 'workspace://SpacesStore/doclib'}";

    private Context context;

    private ScriptableObject scope;

    @Before
    public void setUp() throws IOException {
        context = Context.enter();
        scope = context.initStandardObjects();
        context.evaluateString(scope, readLib(), LIB_PATH, 1, null);
    }

    @After
    public void tearDown() {
        Context.exit();
    }

    @Test
    public void keepsTheTypesOfTheTypeMenuInTheirMenuOrder() {
        assertEquals("finishedProduct,nc", evaluate(entries("['qa_nc', 'finishedProduct', 'product', 'document']") + ".map(function(e) { return e.icon; }).join(',')"));
    }

    @Test
    public void pointsTheEntriesToTheDocumentLibraryOfTheSite() {
        assertEquals("site/products/create-content?destination=workspace://SpacesStore/doclib&itemId=bcpg:finishedProduct&formId=create&isEntity=true&siteId=products",
                evaluate(entries("['finishedProduct']") + "[0].url"));
    }

    @Test
    public void keepsTheLabelOfTheDocumentLibraryEntry() {
        assertEquals("menu.create-content.nc", evaluate(entries("['qa_nc']") + "[0].label"));
    }

    @Test
    public void offersNothingWhenNoTypeOfTheTypeMenuCanBeCreated() {
        assertEquals("0", evaluate(entries("['product', 'document']") + ".length"));
    }

    @Test
    public void readsPrefixedAndBareTypeNames() {
        assertEquals("qa:nc|bcpg:finishedProduct",
                evaluate("ProductCreateMenu.toTypeQName('qa_nc') + '|' + ProductCreateMenu.toTypeQName('finishedProduct')"));
    }

    private static String entries(String typeNames) {
        return "ProductCreateMenu.getEntries(" + LINKS + ", " + typeNames + ", " + TARGET + ")";
    }

    private String evaluate(String script) {
        return Context.toString(context.evaluateString(scope, script, "test", 1, null));
    }

    private static String readLib() throws IOException {
        try (InputStream in = ProductCreateMenuTest.class.getClassLoader().getResourceAsStream(LIB_PATH)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
