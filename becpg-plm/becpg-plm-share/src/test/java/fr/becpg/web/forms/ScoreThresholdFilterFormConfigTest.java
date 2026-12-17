package fr.becpg.web.forms;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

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
 * Checks the filter of the score threshold list (#39794): without a dedicated filter form, the
 * datagrid falls back on the default form and filters on the "lower bound included" checkbox,
 * which has no empty state and hides every threshold where the property is not set.
 */
public class ScoreThresholdFilterFormConfigTest {

    private static final String FORM_CONFIG = "alfresco/forms/becpg-plm-form-config.xml";

    private static final String FILTER_FIELDS = "//config[@evaluator='model-type'][@condition='bcpg:scoreThresholdList']/forms/form[@id='filter']/field-visibility/show/@id";

    private static final String SCORE_DEFINITION = "bcpg:stlScoreDef";

    private static final String CRITERION_CODE = "bcpg:stlNutCode";

    private static final String CATEGORY = "bcpg:stlCategory";

    private static final XPath XPATH = XPathFactory.newInstance().newXPath();

    private static List<String> filterFields;

    @BeforeClass
    public static void readFilterFields() throws IOException, ParserConfigurationException, SAXException, XPathExpressionException {
        filterFields = readValues((NodeList) XPATH.evaluate(FILTER_FIELDS, parse(FORM_CONFIG), XPathConstants.NODESET));
    }

    @Test
    public void filtersOnTheIndexedCriteriaOnly() {
        assertEquals(List.of(SCORE_DEFINITION, CRITERION_CODE, CATEGORY), filterFields);
    }

    private static List<String> readValues(NodeList nodes) {
        List<String> values = new ArrayList<>(nodes.getLength());
        for (int i = 0; i < nodes.getLength(); i++) {
            values.add(nodes.item(i).getNodeValue());
        }
        return values;
    }

    private static Document parse(String path) throws IOException, ParserConfigurationException, SAXException {
        try (InputStream config = ScoreThresholdFilterFormConfigTest.class.getClassLoader().getResourceAsStream(path)) {
            return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(config);
        }
    }
}
