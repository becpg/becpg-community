package fr.becpg.web.forms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;

import org.junit.BeforeClass;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Checks the order of the columns of the product grids (#38976): what a user reads first sits on the
 * left, the rest follows, nothing is hidden.
 */
public class DatagridColumnOrderTest {

    private static final String FORM_CONFIG = "alfresco/forms/becpg-plm-form-config.xml";

    private static final String[] MESSAGE_BUNDLES = { "alfresco/messages/becpg-forms.properties", "alfresco/messages/becpg-forms_en.properties",
            "alfresco/messages/becpg-forms_fr.properties" };

    private static final String SHOWN_COLUMNS = "//config[@evaluator='model-type'][@condition='%s']/forms/form[@id='%s']/field-visibility/show/@id";

    private static final String FIELD_LABEL_ID = "//config[@evaluator='model-type'][@condition='%s']/forms/form[@id='%s']/appearance/field[@id='%s']/@label-id";

    private static final String DATAGRID = "datagrid";

    private static final String NUT_LIST = "bcpg:nutList";

    private static final String ALLERGEN_LIST = "bcpg:allergenList";

    private static final String ING_LIST = "bcpg:ingList";

    private static final String SPECIFICATION_DATAGRID = "datagrid-productSpecification";

    private static final String NUTRIENT = "bcpg:nutListNut";

    private static final String MINI = "bcpg:nutListMini";

    private static final String MAXI = "bcpg:nutListMaxi";

    private static final XPath XPATH = XPathFactory.newInstance().newXPath();

    private static Document formConfig;

    @BeforeClass
    public static void readConfig() throws IOException, ParserConfigurationException, SAXException {
        try (InputStream config = DatagridColumnOrderTest.class.getClassLoader().getResourceAsStream(FORM_CONFIG)) {
            formConfig = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(config);
        }
    }

    @Test
    public void nutrientGridShowsTheValuesBeforeTheLimits() throws XPathExpressionException {
        List<String> expected = List.of(NUTRIENT, "bcpg:nutListValue", "bcpg:nutListValuePerServing", "bcpg:nutListRoundedValue", "bcpg:nutListGDAPerc",
                "dataList_bcpg:reqCtrlList", MINI, MAXI, "bcpg:nutListLossPerc", "bcpg:nutListMethod");
        assertEquals(expected, shownAmong(NUT_LIST, DATAGRID, expected.toArray(new String[0])));
    }

    @Test
    public void specificationGridKeepsTheLimitsAfterTheNutrient() throws XPathExpressionException {
        List<String> expected = List.of(NUTRIENT, MINI, MAXI);
        assertEquals(expected, shownAmong(NUT_LIST, SPECIFICATION_DATAGRID, expected.toArray(new String[0])));
    }

    @Test
    public void allergenGridShowsThePresenceBeforeTheMeasures() throws XPathExpressionException {
        List<String> expected = List.of("bcpg:allergenListAllergen", "bcpg:allergenListVoluntary", "bcpg:allergenListInVoluntary",
                "bcpg:allergenListVolSources", "bcpg:allergenListInVolSources", "bcpg:allergenListQtyPerc", "bcpg:allergenListParticleWeight",
                "bcpg:allergenListParticleProteinPerc", "bcpg:allergenListOnLine", "bcpg:allergenListOnSite", "bcpg:allergenListIsCleaned");
        assertEquals(expected, shownAmong(ALLERGEN_LIST, DATAGRID, expected.toArray(new String[0])));
    }

    @Test
    public void ingredientGridShowsTheQuantitiesAndOriginsBeforeTheFlags() throws XPathExpressionException {
        List<String> expected = List.of("bcpg:ingListIng", "bcpg:ingListQtyPerc", "bcpg:ingListQtyPercWithYield", "bcpg:ingListGeoOrigin",
                "bcpg:ingListGeoTransfo", "bcpg:ingListBioOrigin", "bcpg:ingListIngTypes", "bcpg:ingListFlags", "bcpg:ingListClaims",
                "bcpg:ingListComments");
        assertEquals(expected, shownAmong(ING_LIST, DATAGRID, expected.toArray(new String[0])));
    }

    @Test
    public void ingredientQuantityTitlesHaveATranslation() throws XPathExpressionException, IOException {
        for (String field : List.of("bcpg:ingListQtyPerc", "bcpg:ingListQtyPercWithYield", "bcpg:ingListQtyPercWithSecondaryYield")) {
            String labelId = XPATH.evaluate(String.format(FIELD_LABEL_ID, ING_LIST, DATAGRID, field), formConfig);
            for (String bundle : MESSAGE_BUNDLES) {
                assertTrue(field + " in " + bundle, readBundle(bundle).containsKey(labelId));
            }
        }
    }

    private static List<String> shownAmong(String listType, String formId, String... columns) throws XPathExpressionException {
        List<String> watched = List.of(columns);
        List<String> shown = new ArrayList<>();
        NodeList ids = (NodeList) XPATH.evaluate(String.format(SHOWN_COLUMNS, listType, formId), formConfig, XPathConstants.NODESET);
        for (int i = 0; i < ids.getLength(); i++) {
            String id = ids.item(i).getNodeValue();
            if (watched.contains(id)) {
                shown.add(id);
            }
        }
        return shown;
    }

    private static Properties readBundle(String path) throws IOException {
        Properties bundle = new Properties();
        try (InputStream in = DatagridColumnOrderTest.class.getClassLoader().getResourceAsStream(path)) {
            bundle.load(in);
        }
        return bundle;
    }
}
