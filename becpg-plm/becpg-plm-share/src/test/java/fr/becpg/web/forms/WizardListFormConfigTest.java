package fr.becpg.web.forms;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;

import org.junit.BeforeClass;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Checks the dialogs of the lists shown in the wizards (#34489): a list whose stock create or edit
 * form shows the report kinds must declare the wizard variant of that form, without the field,
 * since the wizards are filled in by suppliers.
 */
public class WizardListFormConfigTest {

    private static final String SHARE_CONFIG = "alfresco/becpg-plm-share-config.xml";

    private static final String FORM_CONFIG = "alfresco/forms/becpg-plm-form-config.xml";

    private static final String WIZARD_LIST_TYPES = "//wizard/step[@listId]/@itemId";

    private static final String FORMS_OF_TYPE = "//config[@evaluator='%s'][@condition='%s']/forms/form";

    private static final String REPORT_KINDS = "field-visibility/show[@id='rep:reportKinds']";

    private static final String ID = "id";

    private static final String DEFAULT_FORM = "";

    private static final String CREATE_EVALUATOR = "model-type";

    private static final String EDIT_EVALUATOR = "node-type";

    private static final String CREATE_WIZARD = "create-wizard";

    private static final String EDIT_WIZARD = "edit-wizard";

    private static final XPath XPATH = XPathFactory.newInstance().newXPath();

    private static Document formConfig;

    private static Set<String> wizardListTypes;

    @BeforeClass
    public static void readConfigs() throws IOException, ParserConfigurationException, SAXException, XPathExpressionException {
        formConfig = parse(FORM_CONFIG);
        wizardListTypes = new TreeSet<>();
        NodeList itemIds = (NodeList) XPATH.evaluate(WIZARD_LIST_TYPES, parse(SHARE_CONFIG), XPathConstants.NODESET);
        for (int i = 0; i < itemIds.getLength(); i++) {
            wizardListTypes.add(itemIds.item(i).getNodeValue());
        }
    }

    @Test
    public void readsTheListsOfTheWizards() {
        assertFalse(wizardListTypes.isEmpty());
    }

    @Test
    public void createDialogsOfWizardListsHideTheReportKinds() throws XPathExpressionException {
        assertEquals(List.of(), listsShowingReportKinds(CREATE_EVALUATOR, CREATE_WIZARD));
    }

    @Test
    public void editDialogsOfWizardListsHideTheReportKinds() throws XPathExpressionException {
        assertEquals(List.of(), listsShowingReportKinds(EDIT_EVALUATOR, EDIT_WIZARD));
    }

    private static List<String> listsShowingReportKinds(String evaluator, String wizardFormId) throws XPathExpressionException {
        List<String> faulty = new ArrayList<>();
        for (String listType : wizardListTypes) {
            NodeList forms = (NodeList) XPATH.evaluate(String.format(FORMS_OF_TYPE, evaluator, listType), formConfig, XPathConstants.NODESET);
            if (showsReportKinds(forms, DEFAULT_FORM) && (!declares(forms, wizardFormId) || showsReportKinds(forms, wizardFormId))) {
                faulty.add(listType);
            }
        }
        return faulty;
    }

    private static boolean declares(NodeList forms, String formId) {
        for (int i = 0; i < forms.getLength(); i++) {
            if (formId.equals(((Element) forms.item(i)).getAttribute(ID))) {
                return true;
            }
        }
        return false;
    }

    private static boolean showsReportKinds(NodeList forms, String formId) throws XPathExpressionException {
        for (int i = 0; i < forms.getLength(); i++) {
            Element form = (Element) forms.item(i);
            if (formId.equals(form.getAttribute(ID)) && (Boolean) XPATH.evaluate(REPORT_KINDS, form, XPathConstants.BOOLEAN)) {
                return true;
            }
        }
        return false;
    }

    private static Document parse(String path) throws IOException, ParserConfigurationException, SAXException {
        try (InputStream config = WizardListFormConfigTest.class.getClassLoader().getResourceAsStream(path)) {
            return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(config);
        }
    }
}
