package fr.becpg.repo.product.formulation.labeling;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Locale;
import java.util.Optional;

import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.repository.StoreRef;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.util.GUID;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.model.BeCPGModel;

/**
 * Unit tests for {@link RepositoryLabelingDetailsLabels}: labels are read in
 * the locale of the reader.
 */
public class RepositoryLabelingDetailsLabelsTest {

    private static final String SOFT_WHEAT_FR = "blé tendre";
    private static final String SOFT_WHEAT_EN = "soft wheat";
    private static final String GERMANY_FR = "Allemagne";

    private final NodeRef ingredient = new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, GUID.generate());
    private final NodeRef country = new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, GUID.generate());
    private final NodeRef deleted = new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, GUID.generate());

    private final NodeService mlNodeService = mock(NodeService.class);

    private final PermissionService permissionService = mock(PermissionService.class);

    private RepositoryLabelingDetailsLabels labels;

    @Before
    public void setUp() {
        MLText legalName = new MLText(Locale.FRENCH, SOFT_WHEAT_FR);
        legalName.addValue(Locale.ENGLISH, SOFT_WHEAT_EN);
        when(mlNodeService.exists(ingredient)).thenReturn(true);
        when(mlNodeService.getProperty(ingredient, BeCPGModel.PROP_LEGAL_NAME)).thenReturn(legalName);
        when(mlNodeService.exists(country)).thenReturn(true);
        when(mlNodeService.getProperty(country, BeCPGModel.PROP_CHARACT_NAME)).thenReturn(new MLText(Locale.FRENCH, GERMANY_FR));
        when(permissionService.hasReadPermission(any(NodeRef.class))).thenReturn(AccessStatus.ALLOWED);
        labels = new RepositoryLabelingDetailsLabels(mlNodeService, permissionService, Locale.US);
    }

    @Test
    public void readsTheLegalNameInTheClosestLocale() {
        assertEquals(Optional.of(SOFT_WHEAT_EN), labels.findLegalName(ingredient, false));
    }

    @Test
    public void fallsBackOnTheLegalNameWithoutPluralLegalName() {
        assertEquals(Optional.of(SOFT_WHEAT_EN), labels.findLegalName(ingredient, true));
    }

    @Test
    public void fallsBackOnTheCharactNameWithoutLegalName() {
        assertEquals(Optional.of(GERMANY_FR), labels.findCharactLabel(country));
    }

    @Test
    public void findsNothingOnANodeTheReaderCannotRead() {
        when(permissionService.hasReadPermission(ingredient)).thenReturn(AccessStatus.DENIED);

        assertEquals(Optional.empty(), labels.findLegalName(ingredient, false));
    }

    @Test
    public void findsNothingOnADeletedNode() {
        assertEquals(Optional.empty(), labels.findLegalName(deleted, false));
    }

}
