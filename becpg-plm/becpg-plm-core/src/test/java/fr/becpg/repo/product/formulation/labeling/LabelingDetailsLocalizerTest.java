package fr.becpg.repo.product.formulation.labeling;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.StoreRef;
import org.alfresco.util.GUID;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;
import org.junit.Before;
import org.junit.Test;

/**
 * Unit tests for {@link LabelingDetailsLocalizer}: the labeling details tree
 * stored at formulation is translated into the locale of the reader.
 */
public class LabelingDetailsLocalizerTest {

    private static final String WHEAT_FLOUR_FR = "farine de blé";
    private static final String WHEAT_FLOUR_EN = "wheat flour";
    private static final String WHEAT_FLOUR_EN_CAPITALIZED = "Wheat flour";
    private static final String EMULSIFIERS_EN = "Emulsifiers";
    private static final String GERMANY_FR = "Allemagne";
    private static final String GERMANY_EN = "Germany";
    private static final String DETAIL = "Detail";
    private static final String DETAIL_FR = "Détailler";
    private static final String DETAIL_EN = "Detail";

    private final NodeRef wheatFlour = newNodeRef();
    private final NodeRef emulsifier = newNodeRef();
    private final NodeRef germany = newNodeRef();

    private final FakeLabels labels = new FakeLabels();

    private LabelingDetailsLocalizer localizer;

    @Before
    public void setUp() {
        labels.legalNames.put(wheatFlour, WHEAT_FLOUR_EN_CAPITALIZED);
        labels.pluralLegalNames.put(emulsifier, EMULSIFIERS_EN);
        labels.charactLabels.put(germany, GERMANY_EN);
        labels.declarationTypes.put(DETAIL, DETAIL_EN);
        localizer = new LabelingDetailsLocalizer(labels);
    }

    @Test
    public void translatesTheLegalNameOfATranslatableNode() throws ParseException {
        JSONObject node = translatableNode(wheatFlour, WHEAT_FLOUR_FR);

        assertEquals(WHEAT_FLOUR_EN_CAPITALIZED, localizeChild(node).get(LabelingDetailsLocalizer.LEGAL));
    }

    @Test
    public void keepsAFixedLegalName() throws ParseException {
        JSONObject node = translatableNode(wheatFlour, WHEAT_FLOUR_FR);
        node.put(LabelingDetailsLocalizer.FIXED_LEGAL, true);

        assertEquals(WHEAT_FLOUR_FR, localizeChild(node).get(LabelingDetailsLocalizer.LEGAL));
    }

    @Test
    public void returnsATreeFormulatedBeforeTranslationAsStored() throws ParseException {
        JSONObject root = rootWith(translatableNode(wheatFlour, WHEAT_FLOUR_FR));
        root.remove(LabelingDetailsLocalizer.LOCALIZABLE);

        assertEquals(root.toJSONString(), localizer.localize(root.toJSONString()));
    }

    @Test
    public void keepsTheStoredLegalNameWhenTheNodeHasNoTranslation() throws ParseException {
        JSONObject node = translatableNode(newNodeRef(), WHEAT_FLOUR_FR);

        assertEquals(WHEAT_FLOUR_FR, localizeChild(node).get(LabelingDetailsLocalizer.LEGAL));
    }

    @Test
    public void showsTheTranslatedNameWithoutTheDecorationOfAnotherLanguage() throws ParseException {
        JSONObject node = translatableNode(wheatFlour, "farine de <b>blé</b>");
        node.put(LabelingDetailsLocalizer.BASE_LEGAL, WHEAT_FLOUR_FR);

        assertEquals(WHEAT_FLOUR_EN_CAPITALIZED, localizeChild(node).get(LabelingDetailsLocalizer.LEGAL));
    }

    @Test
    public void keepsTheDecoratedNameWhenTheTranslationIsTheSame() throws ParseException {
        JSONObject node = translatableNode(wheatFlour, "<b>" + WHEAT_FLOUR_EN_CAPITALIZED + "</b>");
        node.put(LabelingDetailsLocalizer.BASE_LEGAL, WHEAT_FLOUR_EN_CAPITALIZED);

        assertEquals("<b>" + WHEAT_FLOUR_EN_CAPITALIZED + "</b>", localizeChild(node).get(LabelingDetailsLocalizer.LEGAL));
    }

    @Test
    public void uncapitalizesTheTranslatedNameWhenTheLabelingDoes() throws ParseException {
        JSONObject root = rootWith(translatableNode(wheatFlour, WHEAT_FLOUR_FR));
        root.put(LabelingDetailsLocalizer.UNCAPITALIZE, true);

        assertEquals(WHEAT_FLOUR_EN, firstChild(localize(root)).get(LabelingDetailsLocalizer.LEGAL));
    }

    @Test
    public void usesThePluralLegalNameWhenThePluralWasUsed() throws ParseException {
        JSONObject node = translatableNode(emulsifier, "Émulsifiants");
        node.put(LabelingDetailsLocalizer.PLURAL, true);

        assertEquals(EMULSIFIERS_EN, localizeChild(node).get(LabelingDetailsLocalizer.LEGAL));
    }

    @Test
    public void translatesTheDeclarationType() throws ParseException {
        JSONObject node = new JSONObject();
        node.put(LabelingDetailsLocalizer.DECLARATION, DETAIL_FR);
        node.put(LabelingDetailsLocalizer.DECLARATION_TYPE, DETAIL);

        assertEquals(DETAIL_EN, localizeChild(node).get(LabelingDetailsLocalizer.DECLARATION));
    }

    @Test
    public void translatesTheGeoOriginsAndKeepsTheUnknownOnes() throws ParseException {
        JSONObject node = new JSONObject();
        node.put(LabelingDetailsLocalizer.GEO_ORIGINS, jsonArray(GERMANY_FR, "Belgique"));
        node.put(LabelingDetailsLocalizer.GEO_ORIGIN_REFS, jsonArray(germany.getId(), newNodeRef().getId()));

        assertEquals(List.of(GERMANY_EN, "Belgique"), localizeChild(node).get(LabelingDetailsLocalizer.GEO_ORIGINS));
    }

    @Test
    public void translatesTheNodesOfEveryLevel() throws ParseException {
        JSONObject child = translatableNode(wheatFlour, WHEAT_FLOUR_FR);
        JSONObject ingType = translatableNode(emulsifier, "Émulsifiants");
        ingType.put(LabelingDetailsLocalizer.CHILDREN, jsonArray(child));

        assertEquals(WHEAT_FLOUR_EN_CAPITALIZED, firstChild(localizeChild(ingType)).get(LabelingDetailsLocalizer.LEGAL));
    }

    @Test
    public void returnsAnUnparsableTreeAsStored() {
        String tree = "{not json";

        assertSame(tree, localizer.localize(tree));
    }

    @Test
    public void returnsAnEmptyTreeAsStored() {
        assertEquals("", localizer.localize(""));
    }

    private JSONObject localizeChild(JSONObject node) throws ParseException {
        return firstChild(localize(rootWith(node)));
    }

    private JSONObject localize(JSONObject root) throws ParseException {
        return (JSONObject) new JSONParser().parse(localizer.localize(root.toJSONString()));
    }

    @SuppressWarnings("unchecked")
    private static JSONObject rootWith(JSONObject child) {
        JSONObject root = new JSONObject();
        root.put(LabelingDetailsLocalizer.NAME, "root");
        root.put(LabelingDetailsLocalizer.LOCALIZABLE, true);
        root.put(LabelingDetailsLocalizer.CHILDREN, jsonArray(child));
        return root;
    }

    private static JSONObject firstChild(JSONObject node) {
        return (JSONObject) ((List<?>) node.get(LabelingDetailsLocalizer.CHILDREN)).get(0);
    }

    @SuppressWarnings("unchecked")
    private static JSONObject translatableNode(NodeRef nodeRef, String legal) {
        JSONObject node = new JSONObject();
        node.put(LabelingDetailsLocalizer.NODE_REF, nodeRef.toString());
        node.put(LabelingDetailsLocalizer.LEGAL, legal);
        return node;
    }

    @SuppressWarnings("unchecked")
    private static JSONArray jsonArray(Object... values) {
        JSONArray array = new JSONArray();
        for (Object value : values) {
            array.add(value);
        }
        return array;
    }

    private static NodeRef newNodeRef() {
        return new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, GUID.generate());
    }

    private static final class FakeLabels implements LabelingDetailsLabels {

        private final Map<NodeRef, String> legalNames = new HashMap<>();
        private final Map<NodeRef, String> pluralLegalNames = new HashMap<>();
        private final Map<NodeRef, String> charactLabels = new HashMap<>();
        private final Map<String, String> declarationTypes = new HashMap<>();

        @Override
        public Optional<String> findLegalName(NodeRef nodeRef, boolean plural) {
            return Optional.ofNullable(plural ? pluralLegalNames.get(nodeRef) : legalNames.get(nodeRef));
        }

        @Override
        public Optional<String> findCharactName(NodeRef nodeRef) {
            return Optional.empty();
        }

        @Override
        public Optional<String> findCharactLabel(NodeRef nodeRef) {
            return Optional.ofNullable(charactLabels.get(nodeRef));
        }

        @Override
        public Optional<String> findDeclarationTypeLabel(String declarationType) {
            return Optional.ofNullable(declarationTypes.get(declarationType));
        }
    }

}
