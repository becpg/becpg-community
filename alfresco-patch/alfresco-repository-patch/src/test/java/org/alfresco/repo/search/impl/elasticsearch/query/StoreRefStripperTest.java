package org.alfresco.repo.search.impl.elasticsearch.query;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.namespace.NamespacePrefixResolver;
import org.alfresco.service.namespace.QName;
import org.junit.Before;
import org.junit.Test;

/**
 * beCPG: a d:noderef property is searched by the bare node id the indexer stores, a peer association by its full
 * node reference.
 */
public class StoreRefStripperTest {

    private static final String BECPG_URI = "http://www.bcpg.fr/model/becpg/1.0";
    private static final QName HIERARCHY = QName.createQName(BECPG_URI, "productHierarchy1");
    private static final QName CLIENTS = QName.createQName(BECPG_URI, "clients");
    private static final QName STATE = QName.createQName(BECPG_URI, "productState");
    private static final String NODE_ID = "63db21dd-1023-4281-9b21-dd1023928144";
    private static final String NODE_REF = "workspace://SpacesStore/" + NODE_ID;

    private StoreRefStripper stripper;

    @Before
    public void setUp() {
        DictionaryService dictionaryService = mock(DictionaryService.class);
        NamespacePrefixResolver namespacePrefixResolver = mock(NamespacePrefixResolver.class);
        when(namespacePrefixResolver.getNamespaceURI(any())).thenReturn("http://www.alfresco.org/model/content/1.0");
        PropertyDefinition anyProperty = property(DataTypeDefinition.TEXT);
        when(dictionaryService.getProperty(any())).thenReturn(anyProperty);
        PropertyDefinition hierarchy = property(DataTypeDefinition.NODE_REF);
        when(dictionaryService.getProperty(HIERARCHY)).thenReturn(hierarchy);
        PropertyDefinition clients = property(DataTypeDefinition.NODE_REF);
        when(dictionaryService.getProperty(CLIENTS)).thenReturn(clients);
        AssociationDefinition clientsAssociation = mock(AssociationDefinition.class);
        when(dictionaryService.getAssociation(CLIENTS)).thenReturn(clientsAssociation);
        stripper = new StoreRefStripper(namespacePrefixResolver, dictionaryService, null);
    }

    @Test
    public void aNodeRefPropertyIsSearchedByItsNodeId() {
        assertEquals(NODE_ID, stripper.stripIfNeeded("@" + HIERARCHY, NODE_REF));
    }

    @Test
    public void aNodeRefPropertyWithoutPropertyPrefixIsSearchedByItsNodeId() {
        assertEquals(NODE_ID, stripper.stripIfNeeded(HIERARCHY.toString(), NODE_REF));
    }

    @Test
    public void anEscapedNodeRefIsSearchedByItsNodeId() {
        String escaped = "workspace\\:\\/\\/SpacesStore\\/63db21dd\\-1023\\-4281\\-9b21\\-dd1023928144";
        assertEquals(NODE_ID, stripper.stripIfNeeded(HIERARCHY.toString(), escaped));
    }

    @Test
    public void anAssociationKeepsItsFullNodeRef() {
        assertEquals(NODE_REF, stripper.stripIfNeeded("@" + CLIENTS, NODE_REF));
    }

    @Test
    public void aTextPropertyIsLeftAsItIs() {
        assertEquals(NODE_REF, stripper.stripIfNeeded("@" + STATE, NODE_REF));
    }

    @Test
    public void aFieldWithoutPropertyPrefixIsLeftAsItIs() {
        assertEquals(NODE_REF, stripper.stripIfNeeded("TYPE", NODE_REF));
    }

    private static PropertyDefinition property(QName dataTypeName) {
        DataTypeDefinition dataType = mock(DataTypeDefinition.class);
        when(dataType.getName()).thenReturn(dataTypeName);
        PropertyDefinition property = mock(PropertyDefinition.class);
        when(property.getDataType()).thenReturn(dataType);
        return property;
    }
}
