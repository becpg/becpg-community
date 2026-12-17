package fr.becpg.repo.search.index;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.alfresco.repo.dictionary.Facetable;
import org.alfresco.repo.dictionary.IndexTokenisationMode;
import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.ClassDefinition;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.model.BeCPGModel;

/**
 * Unit tests of the index fields {@link IndexFacetResolver} counts facets on.
 */
public class IndexFacetResolverTest {

    private static final String BCPG = BeCPGModel.BECPG_URI;
    private static final QName PRODUCT = QName.createQName(BCPG, "product");
    private static final QName ING_LIST = QName.createQName(BCPG, "ingList");
    private static final QName STATE = QName.createQName(BCPG, "productState");
    private static final QName NAME = QName.createQName(BCPG, "legalName");
    private static final QName SUPPLIERS = QName.createQName(BCPG, "suppliers");
    private static final QName ING = QName.createQName(BCPG, "ingListIng");
    private static final QName QTY = QName.createQName(BCPG, "ingListQtyPerc");
    private static final int SIZE = 15;
    private static final String CM = "http://www.alfresco.org/model/content/1.0";
    private static final QName CONTENT = QName.createQName(CM, "content");
    private static final QName CREATED = QName.createQName(CM, "created");
    private static final QName MIMETYPE = QName.createQName(CM, "content.mimetype");
    private static final QName CONTENT_SIZE = QName.createQName(CM, "content.size");
    private static final List<IndexRangeFacet.Range> RANGES = List.of(new IndexRangeFacet.Range("NOW|", 0L, IndexRangeFacet.OPEN_TO));

    private final DictionaryService dictionaryService = mock(DictionaryService.class);

    private final NamespaceService namespaceService = mock(NamespaceService.class);

    private final IndexFacetResolver resolver = new IndexFacetResolver(dictionaryService, namespaceService);

    @Before
    public void setUp() {
        when(namespaceService.getPrefixes(BCPG)).thenReturn(List.of(BeCPGModel.BECPG_PREFIX));
        when(namespaceService.getPrefixes(CM)).thenReturn(List.of("cm"));
        when(dictionaryService.isSubClass(ING_LIST, BeCPGModel.TYPE_ENTITYLIST_ITEM)).thenReturn(true);
    }

    @Test
    public void anUntokenisedTextIsCountedOnItsUntokenizedField() {
        property(STATE, PRODUCT, DataTypeDefinition.TEXT, IndexTokenisationMode.FALSE, Facetable.UNSET);

        IndexFacet facet = resolver.resolve(STATE, PRODUCT, SIZE).orElseThrow();

        assertEquals("bcpg%3AproductState_untokenized", facet.field());
        assertEquals("bcpg:productState", facet.name());
    }

    @Test
    public void aTokenisedTextThatIsNotFacetableIsLeftToTheResultList() {
        property(NAME, PRODUCT, DataTypeDefinition.TEXT, IndexTokenisationMode.TRUE, Facetable.UNSET);

        assertTrue(resolver.resolve(NAME, PRODUCT, SIZE).isEmpty());
    }

    @Test
    public void anAssociationIsCountedOnItsNodeReferenceField() {
        association(SUPPLIERS, PRODUCT);

        IndexFacet facet = resolver.resolve(SUPPLIERS, PRODUCT, SIZE).orElseThrow();

        assertEquals("bcpg%3Asuppliers", facet.field());
        assertFalse(facet.isNested());
    }

    @Test
    public void aLineAssociationIsCountedOnTheNestedLines() {
        association(ING, ING_LIST);

        IndexFacet facet = resolver.resolve(ING, PRODUCT, SIZE).orElseThrow();

        assertEquals("dl_ingList", facet.path());
        assertEquals("bcpg%3AingListIng", facet.field());
    }

    @Test
    public void aLineFieldIsTopLevelWhenTheLinesThemselvesAreSearched() {
        property(QTY, ING_LIST, DataTypeDefinition.DOUBLE, IndexTokenisationMode.TRUE, Facetable.UNSET);
        when(dictionaryService.isSubClass(ING_LIST, ING_LIST)).thenReturn(true);

        IndexFacet facet = resolver.resolve(QTY, ING_LIST, SIZE).orElseThrow();

        assertEquals("bcpg%3AingListQtyPerc_untokenized", facet.field());
    }

    @Test
    public void aDateHasNoFacet() {
        property(QTY, PRODUCT, DataTypeDefinition.DATE, IndexTokenisationMode.TRUE, Facetable.UNSET);

        assertTrue(resolver.resolve(QTY, PRODUCT, SIZE).isEmpty());
    }

    @Test
    public void theMimetypeOfAContentIsCountedOnItsKeyword() {
        property(CONTENT, PRODUCT, DataTypeDefinition.CONTENT, IndexTokenisationMode.TRUE, Facetable.UNSET);

        IndexFacet facet = resolver.resolve(MIMETYPE, null, SIZE).orElseThrow();

        assertEquals("cm%3Acontent%2Emimetype_untokenized", facet.field());
        assertEquals("cm:content.mimetype", facet.name());
    }

    @Test
    public void theSizeOfAContentHasNoValueFacetButARangeFacet() {
        property(CONTENT, PRODUCT, DataTypeDefinition.CONTENT, IndexTokenisationMode.TRUE, Facetable.UNSET);

        assertTrue(resolver.resolve(CONTENT_SIZE, null, SIZE).isEmpty());
        IndexRangeFacet facet = resolver.resolveRange(CONTENT_SIZE, null, RANGES).orElseThrow();
        assertEquals("cm%3Acontent%2Esize", facet.field());
        assertFalse(facet.dates());
    }

    @Test
    public void aTopLevelDateIsCountedInDateRangesOnItsField() {
        property(CREATED, PRODUCT, DataTypeDefinition.DATETIME, IndexTokenisationMode.TRUE, Facetable.UNSET);

        IndexRangeFacet facet = resolver.resolveRange(CREATED, PRODUCT, RANGES).orElseThrow();

        assertEquals("cm%3Acreated", facet.field());
        assertEquals("cm:created", facet.name());
        assertTrue(facet.dates());
        assertEquals(RANGES, facet.ranges());
    }

    @Test
    public void aDateOfADataListLineHasNoRangeFacet() {
        property(QTY, ING_LIST, DataTypeDefinition.DATE, IndexTokenisationMode.TRUE, Facetable.UNSET);

        assertTrue(resolver.resolveRange(QTY, PRODUCT, RANGES).isEmpty());
    }

    @Test
    public void aTextHasNoRangeFacet() {
        property(STATE, PRODUCT, DataTypeDefinition.TEXT, IndexTokenisationMode.FALSE, Facetable.UNSET);

        assertTrue(resolver.resolveRange(STATE, PRODUCT, RANGES).isEmpty());
    }

    private void property(QName name, QName container, QName dataType, IndexTokenisationMode tokenisation, Facetable facetable) {
        PropertyDefinition property = mock(PropertyDefinition.class);
        DataTypeDefinition dataTypeDefinition = mock(DataTypeDefinition.class);
        when(dataTypeDefinition.getName()).thenReturn(dataType);
        when(property.getDataType()).thenReturn(dataTypeDefinition);
        when(property.getIndexTokenisationMode()).thenReturn(tokenisation);
        when(property.getFacetable()).thenReturn(facetable);
        ClassDefinition containerClass = classDefinition(container);
        when(property.getContainerClass()).thenReturn(containerClass);
        when(dictionaryService.getProperty(name)).thenReturn(property);
    }

    private void association(QName name, QName source) {
        AssociationDefinition association = mock(AssociationDefinition.class);
        ClassDefinition sourceClass = classDefinition(source);
        when(association.getSourceClass()).thenReturn(sourceClass);
        when(dictionaryService.getAssociation(name)).thenReturn(association);
    }

    private static ClassDefinition classDefinition(QName name) {
        ClassDefinition classDefinition = mock(ClassDefinition.class);
        when(classDefinition.getName()).thenReturn(name);
        return classDefinition;
    }
}
