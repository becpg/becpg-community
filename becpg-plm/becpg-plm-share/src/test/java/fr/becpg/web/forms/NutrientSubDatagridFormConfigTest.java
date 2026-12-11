package fr.becpg.web.forms;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.io.InputStream;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;

import org.junit.BeforeClass;
import org.junit.Test;
import org.w3c.dom.Document;
import org.xml.sax.SAXException;

/**
 * The GDA, UL and unit of a nutrient are shown in the nutrient list of a product through the sub-datagrid form of
 * bcpg:nut. They belong to the nutrient characteristic, so they are read only there (#39320) and stay editable on the
 * nutrient itself.
 */
public class NutrientSubDatagridFormConfigTest {

    private static final String FORM_CONFIG = "alfresco/forms/becpg-plm-form-config.xml";

    private static final String READ_ONLY = "//config[@evaluator='model-type'][@condition='bcpg:nut']/forms/form[@id='%s']/appearance/field[@id='%s']/@read-only";

    private static final String SUB_DATAGRID = "sub-datagrid";

    private static final String DATAGRID = "datagrid";

    private static final String TRUE = "true";

    private static final XPath XPATH = XPathFactory.newInstance().newXPath();

    private static Document formConfig;

    @BeforeClass
    public static void readConfig() throws IOException, ParserConfigurationException, SAXException {
        try (InputStream config = NutrientSubDatagridFormConfigTest.class.getClassLoader().getResourceAsStream(FORM_CONFIG)) {
            formConfig = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(config);
        }
    }

    @Test
    public void gdaIsReadOnlyInTheProductNutrientList() throws XPathExpressionException {
        assertEquals(TRUE, readOnly(SUB_DATAGRID, "bcpg:nutGDA"));
    }

    @Test
    public void upperLimitIsReadOnlyInTheProductNutrientList() throws XPathExpressionException {
        assertEquals(TRUE, readOnly(SUB_DATAGRID, "bcpg:nutUL"));
    }

    @Test
    public void unitIsReadOnlyInTheProductNutrientList() throws XPathExpressionException {
        assertEquals(TRUE, readOnly(SUB_DATAGRID, "bcpg:nutUnit"));
    }

    @Test
    public void gdaStaysEditableInTheNutrientGrid() throws XPathExpressionException {
        assertEquals("", readOnly(DATAGRID, "bcpg:nutGDA"));
    }

    private static String readOnly(String formId, String fieldId) throws XPathExpressionException {
        return XPATH.evaluate(String.format(READ_ONLY, formId, fieldId), formConfig);
    }
}
