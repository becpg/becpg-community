package fr.becpg.repo.search.elasticsearch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.alfresco.repo.dictionary.IndexTokenisationMode;
import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.ClassDefinition;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.namespace.QName;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.model.BeCPGModel;

/**
 * Unit tests of the association-aware dictionary given to the query builders of the Elasticsearch subsystem.
 */
public class AssociationAwareDictionaryServiceFactoryTest {

    private static final QName SUPPLIERS = QName.createQName(BeCPGModel.BECPG_URI, "suppliers");
    private static final QName CODE = QName.createQName(BeCPGModel.BECPG_URI, "code");
    private static final QName ENTITY_LISTS = QName.createQName(BeCPGModel.BECPG_URI, "entityLists");
    private static final QName UNKNOWN = QName.createQName(BeCPGModel.BECPG_URI, "unknown");
    private static final QName PRODUCT = QName.createQName(BeCPGModel.BECPG_URI, "product");

    private final DictionaryService dictionaryService = mock(DictionaryService.class);
    private final DataTypeDefinition nodeRefType = mock(DataTypeDefinition.class);
    private final PropertyDefinition codeProperty = mock(PropertyDefinition.class);
    private DictionaryService associationAwareDictionary;

    @Before
    public void setUp() {
        when(dictionaryService.getDataType(DataTypeDefinition.NODE_REF)).thenReturn(nodeRefType);
        when(dictionaryService.getProperty(CODE)).thenReturn(codeProperty);
        AssociationDefinition suppliers = association(false);
        AssociationDefinition entityLists = association(true);
        when(dictionaryService.getAssociation(SUPPLIERS)).thenReturn(suppliers);
        when(dictionaryService.getAssociation(ENTITY_LISTS)).thenReturn(entityLists);
        when(dictionaryService.getAllProperties(null)).thenReturn(List.of(CODE));
        associationAwareDictionary = AssociationAwareDictionaryServiceFactory.create(dictionaryService);
    }

    @Test
    public void aPropertyIsReturnedAsIs() {
        assertSame(codeProperty, associationAwareDictionary.getProperty(CODE));
    }

    @Test
    public void aPeerAssociationIsAMultiValuedUntokenisedNodeRefProperty() {
        PropertyDefinition property = associationAwareDictionary.getProperty(SUPPLIERS);

        assertEquals(SUPPLIERS, property.getName());
        assertSame(nodeRefType, property.getDataType());
        assertTrue(property.isMultiValued());
        assertTrue(property.isIndexed());
        assertEquals(IndexTokenisationMode.FALSE, property.getIndexTokenisationMode());
        assertEquals(PRODUCT, property.getContainerClass().getName());
    }

    @Test
    public void aChildAssociationIsNotAProperty() {
        assertNull(associationAwareDictionary.getProperty(ENTITY_LISTS));
    }

    @Test
    public void anUnknownNameIsNotAProperty() {
        assertNull(associationAwareDictionary.getProperty(UNKNOWN));
    }

    @Test
    public void theListOfPropertiesIsUnchanged() {
        assertEquals(List.of(CODE), List.copyOf(associationAwareDictionary.getAllProperties(null)));
    }

    private static AssociationDefinition association(boolean isChild) {
        AssociationDefinition association = mock(AssociationDefinition.class);
        ClassDefinition source = mock(ClassDefinition.class);
        when(source.getName()).thenReturn(PRODUCT);
        when(association.getName()).thenReturn(isChild ? ENTITY_LISTS : SUPPLIERS);
        when(association.isChild()).thenReturn(isChild);
        when(association.getSourceClass()).thenReturn(source);
        return association;
    }
}
