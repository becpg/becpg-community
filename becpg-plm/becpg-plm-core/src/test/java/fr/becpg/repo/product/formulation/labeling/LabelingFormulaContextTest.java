package fr.becpg.repo.product.formulation.labeling;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Locale;

import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.repository.StoreRef;
import org.alfresco.util.GUID;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.extensions.surf.util.I18NUtil;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.product.data.FinishedProductData;

/**
 * Unit tests for {@link LabelingFormulaContext}: the precautionary labelling of
 * {@link LabelingFormulaContext#renderPALAllergens()}, rendered only when a PAL framework is selected, and the
 * precision of the quantity columns of a labeling table row.
 */
public class LabelingFormulaContextTest {

    private static final String SESAME = "Sesame";

    private static final String VITAL_3 = "VITAL_3";

    private static final String QTY_ROW_FORMAT = "<td>{1,number,0.000%}</td>";

    private static final String WITH_YIELD_ROW_FORMAT = "<td>{4,number,0.000%}</td>";

    private static final String DEFAULT_ROW_FORMAT = "<td>{1,number,0.#%}</td><td>{4,number,0.#%}</td>";

    private static final String NO_QTY_ROW_FORMAT = "<td>{0}</td><td>{2}</td>";

    private static final String QUOTED_BRACES_ROW_FORMAT = "<td>'{1}'</td><td>{4,number,0.#%}</td>";

    private static final String UNTYPED_QTY_ROW_FORMAT = "<td>{0}</td><td>{1}</td><td>{14}</td>";

    private final NodeRef sesameNodeRef = new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, GUID.generate());

    private final FinishedProductData product = new FinishedProductData();

    private LabelingFormulaContext labelingFormulaContext;

    private Locale previousLocale;

    private Locale previousContentLocale;

    @Before
    public void setUp() {
        previousLocale = I18NUtil.getLocale();
        I18NUtil.setLocale(Locale.ENGLISH);
        previousContentLocale = I18NUtil.getContentLocale();
        I18NUtil.setContentLocale(Locale.ENGLISH);

        NodeService mlNodeService = mock(NodeService.class);
        when(mlNodeService.getProperty(sesameNodeRef, BeCPGModel.PROP_LEGAL_NAME)).thenReturn(new MLText(Locale.ENGLISH, SESAME));

        labelingFormulaContext = new LabelingFormulaContext(mlNodeService, mock(AssociationService.class), null, null, null, null);
        labelingFormulaContext.setEntity(product);
        labelingFormulaContext.addInVolAllergens(List.of(sesameNodeRef));
    }

    @After
    public void tearDown() {
        I18NUtil.setLocale(previousLocale);
        I18NUtil.setContentLocale(previousContentLocale);
    }

    @Test
    public void rendersInvoluntaryAllergensWhenFrameworkSelected() {
        product.setAllergenRegulatoryFramework(VITAL_3);

        assertEquals(SESAME, labelingFormulaContext.renderPALAllergens());
    }

    @Test
    public void rendersNothingWithoutFramework() {
        assertEquals("", labelingFormulaContext.renderPALAllergens());
    }

    @Test
    public void rendersNothingWithBlankFramework() {
        product.setAllergenRegulatoryFramework(" ");

        assertEquals("", labelingFormulaContext.renderPALAllergens());
    }

    @Test
    public void roundingGapRowKeepsTheDecimalsOfTheRowFormat() {
        assertEquals("<td>45.234%</td>", formatRow(QTY_ROW_FORMAT, 0.45234d, null, true));
    }

    @Test
    public void roundingGapRowDropsTheBinaryNoiseOfTheSum() {
        assertEquals("<td>30.000%</td>", formatRow(QTY_ROW_FORMAT, 0.1d + 0.2d, null, true));
    }

    @Test
    public void roundingGapRowShowsTheDecimalsTheGapHolds() {
        assertEquals("<td>45.15%</td><td>40%</td>", formatRow(DEFAULT_ROW_FORMAT, 0.4515d, 0.4d, true));
    }

    @Test
    public void otherRowsKeepTheDecimalsOfTheRowFormat() {
        assertEquals("<td>1.200%</td>", formatRow(QTY_ROW_FORMAT, 0.012d, null, false));
    }

    @Test
    public void quantityAfterYieldAloneIsFormattedAsTheQuantityAfterYield() {
        assertEquals("<td>33.333%</td>", formatRow(WITH_YIELD_ROW_FORMAT, 0.45234d, 0.3333333d, true));
    }

    @Test
    public void rowShowingOnlyTheQuantityAfterYieldIsLeftOutWhenThatQuantityIsSkipped() {
        assertFalse(LabelingFormulaContext.DisplayedQtyColumns.of(WITH_YIELD_ROW_FORMAT).isRowDisplayed(false, true));
    }

    @Test
    public void rowShowingOnlyTheQuantityAfterYieldIsKeptWhenThatQuantityIsShown() {
        assertTrue(LabelingFormulaContext.DisplayedQtyColumns.of(WITH_YIELD_ROW_FORMAT).isRowDisplayed(true, false));
    }

    @Test
    public void rowShowingOnlyTheQuantityIsLeftOutWhenTheQuantityIsSkipped() {
        assertFalse(LabelingFormulaContext.DisplayedQtyColumns.of(QTY_ROW_FORMAT).isRowDisplayed(true, false));
    }

    @Test
    public void rowShowingBothQuantitiesIsKeptWhileOneIsShown() {
        assertTrue(LabelingFormulaContext.DisplayedQtyColumns.of(DEFAULT_ROW_FORMAT).isRowDisplayed(false, true));
    }

    @Test
    public void rowShowingBothQuantitiesIsLeftOutWhenBothAreSkipped() {
        assertFalse(LabelingFormulaContext.DisplayedQtyColumns.of(DEFAULT_ROW_FORMAT).isRowDisplayed(true, true));
    }

    @Test
    public void rowShowingNoQuantityIsKeptWhileOneQuantityIsNotSkipped() {
        assertTrue(LabelingFormulaContext.DisplayedQtyColumns.of(NO_QTY_ROW_FORMAT).isRowDisplayed(true, false));
    }

    @Test
    public void rowShowingNoQuantityIsLeftOutWhenBothAreSkipped() {
        assertFalse(LabelingFormulaContext.DisplayedQtyColumns.of(NO_QTY_ROW_FORMAT).isRowDisplayed(true, true));
    }

    @Test
    public void quotedBracesAreNotTakenForAQuantityColumn() {
        assertEquals(new LabelingFormulaContext.DisplayedQtyColumns(false, true),
                LabelingFormulaContext.DisplayedQtyColumns.of(QUOTED_BRACES_ROW_FORMAT));
    }

    @Test
    public void untypedArgumentIsAQuantityColumnButNotAnotherIndexStartingWithTheSameDigit() {
        assertEquals(new LabelingFormulaContext.DisplayedQtyColumns(true, false),
                LabelingFormulaContext.DisplayedQtyColumns.of(UNTYPED_QTY_ROW_FORMAT));
    }

    @Test
    public void missingRowFormatShowsNoQuantity() {
        assertEquals(new LabelingFormulaContext.DisplayedQtyColumns(false, false), LabelingFormulaContext.DisplayedQtyColumns.of(null));
    }

    private String formatRow(String rowFormat, Double qtyPerc, Double qtyPercWithYield, boolean isForce100Perc) {
        return labelingFormulaContext.getHtmlTableRowFormat(rowFormat, null, qtyPerc, qtyPercWithYield, isForce100Perc)
                .format(new Object[] { "", qtyPerc, "", "", qtyPercWithYield });
    }

}
