package fr.becpg.repo.product.formulation.labeling;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.alfresco.service.cmr.repository.InvalidNodeRefException;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.repository.StoreRef;
import org.alfresco.util.GUID;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.extensions.surf.util.I18NUtil;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.ing.CompositeLabeling;
import fr.becpg.repo.product.data.ing.IngItem;

/**
 * Unit tests for {@link LabelingFormulaContext#createJsonLog(boolean)}: the
 * labeling details tree carries what is needed to translate it when it is
 * read.
 */
public class LabelingFormulaContextJsonLogTest {

    private static final String WHEAT_FLOUR = "Wheat flour";
    private static final String GLUTEN = "Gluten";
    private static final String CEE_CODE = "E322";

    private final NodeRef flourNodeRef = newNodeRef();
    private final NodeRef glutenNodeRef = newNodeRef();

    private final NodeService mlNodeService = mock(NodeService.class);

    private LabelingFormulaContext labelingFormulaContext;

    private IngItem flour;

    private Locale previousLocale;

    @Before
    public void setUp() {
        previousLocale = I18NUtil.getLocale();
        I18NUtil.setLocale(Locale.ENGLISH);
        when(mlNodeService.exists(any(NodeRef.class))).thenReturn(true);
        when(mlNodeService.getType(any(NodeRef.class))).thenReturn(PLMModel.TYPE_ING);
        when(mlNodeService.getProperty(glutenNodeRef, BeCPGModel.PROP_LEGAL_NAME)).thenReturn(new MLText(Locale.ENGLISH, GLUTEN));
        when(mlNodeService.getProperty(flourNodeRef, BeCPGModel.PROP_LEGAL_NAME)).thenReturn(new MLText(Locale.ENGLISH, WHEAT_FLOUR));

        flour = new IngItem();
        flour.setNodeRef(flourNodeRef);
        flour.setName(WHEAT_FLOUR);
        flour.setLegalName(new MLText(Locale.ENGLISH, WHEAT_FLOUR));
        flour.setQty(1d);

        CompositeLabeling root = new CompositeLabeling(CompositeLabeling.ROOT);
        root.setQtyTotal(1d);
        root.add(flour);

        labelingFormulaContext = new LabelingFormulaContext(mlNodeService, mock(AssociationService.class), null, null, null, null);
        labelingFormulaContext.setEntity(new FinishedProductData());
        labelingFormulaContext.setCompositeLabeling(root);
    }

    @After
    public void tearDown() {
        I18NUtil.setLocale(previousLocale);
    }

    @Test
    public void flagsTheTreeAsLocalizable() throws ParseException {
        assertEquals(Boolean.TRUE, jsonLog().get(LabelingDetailsLocalizer.LOCALIZABLE));
    }

    @Test
    public void letsTheLegalNameOfAnIngredientBeTranslated() throws ParseException {
        assertNull(flourNode().get(LabelingDetailsLocalizer.FIXED_LEGAL));
    }

    @Test
    public void fixesTheLegalNameOfAnIngredientShownAsItsCEECode() throws ParseException {
        flour.setIngCEECode(CEE_CODE);
        labelingFormulaContext.setShowIngCEECode(true);

        assertEquals(Boolean.TRUE, flourNode().get(LabelingDetailsLocalizer.FIXED_LEGAL));
    }

    @Test
    public void fixesALegalNameThatIsNotTheOneOfTheNode() throws ParseException {
        flour.setLegalName(new MLText(Locale.ENGLISH, "Red fruits"));

        assertEquals(Boolean.TRUE, flourNode().get(LabelingDetailsLocalizer.FIXED_LEGAL));
    }

    @Test
    public void fixesTheLegalNameOfANodeCreatedByTheLabeling() throws ParseException {
        when(mlNodeService.exists(flourNodeRef)).thenReturn(false);
        when(mlNodeService.getProperty(flourNodeRef, BeCPGModel.PROP_LEGAL_NAME)).thenThrow(new InvalidNodeRefException(flourNodeRef));

        assertEquals(Boolean.TRUE, flourNode().get(LabelingDetailsLocalizer.FIXED_LEGAL));
    }

    @Test
    public void storesTheAllergenReferences() throws ParseException {
        flour.setAllergens(Set.of(glutenNodeRef));

        assertEquals(List.of(glutenNodeRef.getId()), flourNode().get(LabelingDetailsLocalizer.ALLERGEN_REFS));
    }

    @Test
    public void storesTheDeclarationTypeCode() throws ParseException {
        flour.setDeclarationType(DeclarationType.Detail);

        assertEquals(DeclarationType.Detail.toString(), flourNode().get(LabelingDetailsLocalizer.DECLARATION_TYPE));
    }

    @Test
    public void flagsTheRootWhenLegalNamesAreUncapitalized() throws ParseException {
        labelingFormulaContext.setUncapitalizeLegalName(true);

        assertEquals(Boolean.TRUE, jsonLog().get(LabelingDetailsLocalizer.UNCAPITALIZE));
    }

    private JSONObject flourNode() throws ParseException {
        return (JSONObject) ((List<?>) jsonLog().get(LabelingDetailsLocalizer.CHILDREN)).get(0);
    }

    private JSONObject jsonLog() throws ParseException {
        return (JSONObject) new JSONParser().parse(labelingFormulaContext.createJsonLog(false));
    }

    private static NodeRef newNodeRef() {
        return new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, GUID.generate());
    }

}
