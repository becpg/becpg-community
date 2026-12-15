package fr.becpg.repo.search.elasticsearch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.alfresco.repo.search.impl.elasticsearch.query.language.lucene.LuceneQueryBuilder;
import org.alfresco.repo.search.impl.parsers.AlfrescoFunctionEvaluationContext;
import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.ClassDefinition;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.repository.StoreRef;
import org.alfresco.service.cmr.search.SearchParameters;
import org.alfresco.service.cmr.search.SearchService;
import org.alfresco.service.cmr.site.SiteService;
import org.alfresco.service.namespace.DynamicNamespacePrefixResolver;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.model.BeCPGModel;

/**
 * Runs the Alfresco query parsers of the Elasticsearch subsystem with the association-aware dictionary, to check that
 * an association reaches its {@code bcpg%3Asuppliers} index field.
 */
public class AssociationQueryParsingTest {

    private static final String BCPG_PREFIX = "bcpg";
    private static final QName SUPPLIERS = QName.createQName(BeCPGModel.BECPG_URI, "suppliers");
    private static final QName PRODUCT = QName.createQName(BeCPGModel.BECPG_URI, "product");
    private static final String SUPPLIERS_FIELD = "@" + SUPPLIERS;

    private final DynamicNamespacePrefixResolver namespaceResolver = new DynamicNamespacePrefixResolver();
    private DictionaryService associationAwareDictionary;

    @Before
    public void setUp() {
        namespaceResolver.registerNamespace(BCPG_PREFIX, BeCPGModel.BECPG_URI);
        namespaceResolver.registerNamespace(NamespaceService.CONTENT_MODEL_PREFIX, NamespaceService.CONTENT_MODEL_1_0_URI);
        DictionaryService dictionaryService = mock(DictionaryService.class);
        DataTypeDefinition nodeRefType = mock(DataTypeDefinition.class);
        when(nodeRefType.getName()).thenReturn(DataTypeDefinition.NODE_REF);
        when(dictionaryService.getDataType(DataTypeDefinition.NODE_REF)).thenReturn(nodeRefType);
        AssociationDefinition suppliers = suppliers();
        when(dictionaryService.getAssociation(SUPPLIERS)).thenReturn(suppliers);
        associationAwareDictionary = AssociationAwareDictionaryServiceFactory.create(dictionaryService);
    }

    @Test
    public void theUriFormOfAnAssociationIsAField() {
        AlfrescoFunctionEvaluationContext context = new AlfrescoFunctionEvaluationContext(namespaceResolver, associationAwareDictionary,
                NamespaceService.CONTENT_MODEL_1_0_URI);

        assertEquals(SUPPLIERS_FIELD, context.getLuceneFieldName(SUPPLIERS.toString()));
        assertEquals(SUPPLIERS_FIELD, context.getLuceneFieldName("bcpg:suppliers"));
    }

    @Test
    public void aLuceneAssociationQueryTargetsTheEncodedField() throws Exception {
        SearchParameters searchParameters = new SearchParameters();
        searchParameters.addStore(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE);
        searchParameters.setLanguage(SearchService.LANGUAGE_LUCENE);
        searchParameters.setQuery("@bcpg\\:suppliers:\"workspace://SpacesStore/a\"");

        String json = new LuceneQueryBuilder(namespaceResolver, associationAwareDictionary, mock(SiteService.class)).getQuery(searchParameters)
                .toJsonString();

        assertTrue(json, json.contains("bcpg%3Asuppliers"));
    }

    private static AssociationDefinition suppliers() {
        AssociationDefinition association = mock(AssociationDefinition.class);
        ClassDefinition source = mock(ClassDefinition.class);
        when(source.getName()).thenReturn(PRODUCT);
        when(association.getName()).thenReturn(SUPPLIERS);
        when(association.getSourceClass()).thenReturn(source);
        return association;
    }
}
