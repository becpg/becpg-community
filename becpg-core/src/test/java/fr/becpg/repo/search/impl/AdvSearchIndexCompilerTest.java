package fr.becpg.repo.search.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.ClassDefinition;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.ChildAssociationRef;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.search.impl.AdvSearchIndexCompiler.ClosureMode;
import fr.becpg.repo.search.index.IndexClauses;
import fr.becpg.repo.search.index.IndexClosure;
import fr.becpg.repo.search.index.IndexCondition;
import fr.becpg.repo.search.index.IndexQueryFactory;

/**
 * Unit tests of the compilation of advanced search criteria into index conditions.
 */
public class AdvSearchIndexCompilerTest {

    private static final String BCPG_PREFIX = "bcpg";
    private static final String NODE_A = "workspace://SpacesStore/a";
    private static final String NODE_B = "workspace://SpacesStore/b";
    private static final String PERSON = "workspace://SpacesStore/person";
    private static final String GROUP = "workspace://SpacesStore/group";
    private static final String LINKED = "workspace://SpacesStore/linked";
    private static final String SUPPLIERS_KEY = "assoc_bcpg_suppliers_added";
    private static final String CLIENTS_KEY = "assoc_bcpg_clients_or_added";
    private static final String PLANTS_KEY = "assoc_bcpg_plants_or_added";
    private static final String ING_KEY = "assoc_bcpg_ingListIng_added";
    private static final String QTY_KEY = "prop_bcpg_ingListQtyPerc-range";
    private static final String SUPPLIERS_FIELD = "bcpg%3Asuppliers";
    private static final String ING_FIELD = "bcpg%3AingListIng";
    private static final String QTY_FIELD = "bcpg%3AingListQtyPerc";
    private static final String ING_LIST = "dl_ingList";
    private static final String OPERATOR_AND = "and";
    private static final String OPERATOR_NOT = "not";

    private static final QName ING_LIST_TYPE = QName.createQName(BeCPGModel.BECPG_URI, "ingList");
    private static final QName ING = QName.createQName(BeCPGModel.BECPG_URI, "ingListIng");
    private static final QName QTY = QName.createQName(BeCPGModel.BECPG_URI, "ingListQtyPerc");
    private static final QName FORMULATED_QTY = QName.createQName(BeCPGModel.BECPG_URI, "ingListFormulatedQtyPerc");

    private final NamespaceService namespaceService = mock(NamespaceService.class);
    private final NodeService nodeService = mock(NodeService.class);
    private final EntityDictionaryService entityDictionaryService = mock(EntityDictionaryService.class);
    private final AssociationService associationService = mock(AssociationService.class);
    private final AdvSearchIndexCompiler compiler = new AdvSearchIndexCompiler(namespaceService, nodeService, associationService,
            entityDictionaryService);

    @Before
    public void setUp() {
        when(namespaceService.getNamespaceURI(BCPG_PREFIX)).thenReturn(BeCPGModel.BECPG_URI);
        when(namespaceService.getPrefixes(BeCPGModel.BECPG_URI)).thenReturn(List.of(BCPG_PREFIX));
        when(nodeService.exists(any(NodeRef.class))).thenReturn(true);
        when(nodeService.getType(any(NodeRef.class))).thenReturn(BeCPGModel.TYPE_ENTITY_V2);
        when(entityDictionaryService.getProperty(QTY)).thenReturn(mock(PropertyDefinition.class));
    }

    @Test
    public void anAssociationCriterionIsATermsQueryOnItsField() {
        IndexClauses clauses = compiler.compileAssociations(Map.of(SUPPLIERS_KEY, NODE_A + "," + NODE_B), Set.of());

        assertEquals(List.of(IndexCondition.terms(SUPPLIERS_FIELD, List.of(NODE_A, NODE_B))), clauses.getFilters());
    }

    @Test
    public void orCriteriaFormOneAlternative() {
        Map<String, String> criteria = new HashMap<>();
        criteria.put(CLIENTS_KEY, NODE_A);
        criteria.put(PLANTS_KEY, NODE_B);

        IndexClauses clauses = compiler.compileAssociations(criteria, Set.of());

        assertEquals(1, clauses.getFilters().size());
        assertTrue(clauses.getFilters().get(0) instanceof IndexCondition.AnyOf anyOf && (anyOf.conditions().size() == 2));
    }

    @Test
    public void aPersonAlsoStandsForItsGroups() {
        NodeRef person = new NodeRef(PERSON);
        when(nodeService.getType(person)).thenReturn(ContentModel.TYPE_PERSON);
        when(nodeService.getParentAssocs(eq(person), eq(ContentModel.ASSOC_MEMBER), any()))
                .thenReturn(List.of(new ChildAssociationRef(ContentModel.ASSOC_MEMBER, new NodeRef(GROUP), ContentModel.ASSOC_MEMBER, person)));

        IndexClauses clauses = compiler.compileAssociations(Map.of(SUPPLIERS_KEY, PERSON), Set.of());

        assertEquals(List.of(IndexCondition.terms(SUPPLIERS_FIELD, List.of(PERSON, GROUP))), clauses.getFilters());
    }

    @Test
    public void excludedCriteriaAreLeftToTheirCompiler() {
        assertTrue(compiler.compileAssociations(Map.of(SUPPLIERS_KEY, NODE_A), Set.of(SUPPLIERS_KEY)).isEmpty());
    }

    @Test
    public void aDataListFilterIsOneNestedQueryOnTheSameLine() {
        Map<String, String> criteria = Map.of(ING_KEY, NODE_A, QTY_KEY, "10|50");

        IndexClauses clauses = compiler.compileDataListFilter(ingFilter(null), criteria, Map.of());

        assertEquals("{\"nested\":{\"path\":\"dl_ingList\",\"query\":{\"bool\":{\"filter\":["
                + "{\"range\":{\"dl_ingList.bcpg%3AingListQtyPerc\":{\"gte\":\"10\",\"lte\":\"50\"}}},"
                + "{\"term\":{\"dl_ingList.bcpg%3AingListIng\":{\"value\":\"workspace://SpacesStore/a\"}}}]}},\"score_mode\":\"none\"}}",
                IndexQueryFactory.toQuery(clauses.getFilters().get(0)).toJsonString());
    }

    @Test
    public void aLineLeavingThePropertyEmptyIsSearchedOnItsFallback() {
        when(entityDictionaryService.getProperty(FORMULATED_QTY)).thenReturn(mock(PropertyDefinition.class));
        Map<String, String> criteria = Map.of(ING_KEY, NODE_A, QTY_KEY, "10|");

        IndexClauses clauses = compiler.compileDataListFilter(ingFilter(null), criteria, Map.of(QTY, FORMULATED_QTY));

        assertEquals("{\"nested\":{\"path\":\"dl_ingList\",\"query\":{\"bool\":{\"filter\":["
                + "{\"bool\":{\"minimum_should_match\":\"1\",\"should\":["
                + "{\"range\":{\"dl_ingList.bcpg%3AingListQtyPerc\":{\"gte\":\"10\"}}},"
                + "{\"bool\":{\"filter\":[{\"bool\":{\"must_not\":[{\"exists\":{\"field\":\"dl_ingList.bcpg%3AingListQtyPerc\"}}]}},"
                + "{\"range\":{\"dl_ingList.bcpg%3AingListFormulatedQtyPerc\":{\"gte\":\"10\"}}}]}}]}},"
                + "{\"term\":{\"dl_ingList.bcpg%3AingListIng\":{\"value\":\"workspace://SpacesStore/a\"}}}]}},\"score_mode\":\"none\"}}",
                IndexQueryFactory.toQuery(clauses.getFilters().get(0)).toJsonString());
    }

    @Test
    public void anAndOperatorGivesOneNestedQueryPerValue() {
        IndexClauses clauses = compiler.compileDataListFilter(ingFilter(OPERATOR_AND), Map.of(ING_KEY, NODE_A + "," + NODE_B), Map.of());

        assertEquals(List.of(nestedIng(NODE_A), nestedIng(NODE_B)), clauses.getFilters());
    }

    @Test
    public void aNotOperatorExcludesTheMatchingLines() {
        IndexClauses clauses = compiler.compileDataListFilter(ingFilter(OPERATOR_NOT), Map.of(ING_KEY, NODE_A), Map.of());

        assertTrue(clauses.getFilters().isEmpty());
        assertEquals(List.of(nestedIng(NODE_A)), clauses.getExclusions());
    }

    @Test
    public void anOrValueAlsoStandsForTheNodesLinkedToItForTheSearch() {
        linkForSearch(LINKED, NODE_A);

        IndexClauses clauses = compiler.compileDataListFilter(ingFilter(null), Map.of(ING_KEY, NODE_A), Map.of());

        assertTrue(IndexQueryFactory.toQuery(clauses.getFilters().get(0)).toJsonString().contains(LINKED));
    }

    @Test
    public void aNotValueAlsoExcludesTheNodesLinkedToItForTheSearch() {
        linkForSearch(LINKED, NODE_A);

        IndexClauses clauses = compiler.compileDataListFilter(ingFilter(OPERATOR_NOT), Map.of(ING_KEY, NODE_A), Map.of());

        assertTrue(IndexQueryFactory.toQuery(clauses.getExclusions().get(0)).toJsonString().contains(LINKED));
    }

    @Test
    public void anAndValueStandsForItselfOnly() {
        linkForSearch(LINKED, NODE_A);

        IndexClauses clauses = compiler.compileDataListFilter(ingFilter(OPERATOR_AND), Map.of(ING_KEY, NODE_A), Map.of());

        assertEquals(List.of(nestedIng(NODE_A)), clauses.getFilters());
    }

    @Test
    public void aPropertyAloneDoesNotFilter() {
        assertTrue(compiler.compileDataListFilter(ingFilter(null), Map.of(QTY_KEY, "10|"), Map.of()).isEmpty());
    }

    @Test
    public void theListTypeComesFromTheAssociationWhenTheFilterHasNone() {
        AssociationDefinition association = mock(AssociationDefinition.class);
        ClassDefinition ingList = mock(ClassDefinition.class);
        when(ingList.getName()).thenReturn(ING_LIST_TYPE);
        when(association.getSourceClass()).thenReturn(ingList);
        when(entityDictionaryService.getAssociation(ING)).thenReturn(association);
        DataListSearchFilter filter = ingFilter(null);
        filter.getAssocsFilters().get(0).setSourceTypeQname(null);

        IndexClauses clauses = compiler.compileDataListFilter(filter, Map.of(ING_KEY, NODE_A), Map.of());

        assertEquals(List.of(nestedIng(NODE_A)), clauses.getFilters());
    }

    @Test
    public void eachRemoteDataListItemIsOneNestedQuery() {
        Map<String, String> criteria = new HashMap<>();
        criteria.put(AdvSearchIndexCompiler.dataListItemKey(0, ING_LIST_TYPE, ING_KEY, namespaceService), NODE_A);
        criteria.put(AdvSearchIndexCompiler.dataListItemKey(0, ING_LIST_TYPE, QTY_KEY, namespaceService), "10|");
        criteria.put(AdvSearchIndexCompiler.dataListItemKey(1, ING_LIST_TYPE, ING_KEY, namespaceService), NODE_B);

        IndexClauses clauses = compiler.compileDataListItems(criteria);

        assertEquals(2, clauses.getFilters().size());
        assertTrue(clauses.getFilters().contains(nestedIng(NODE_B)));
        assertTrue(clauses.getFilters().contains(IndexCondition.nested(ING_LIST,
                List.of(IndexCondition.terms(ING_FIELD, List.of(NODE_A)), IndexCondition.range(QTY_FIELD, "10", ""))))
                || clauses.getFilters().contains(IndexCondition.nested(ING_LIST,
                        List.of(IndexCondition.range(QTY_FIELD, "10", ""), IndexCondition.terms(ING_FIELD, List.of(NODE_A))))));
    }

    @Test
    public void theAttributeKeyOfARemoteDataListItemIsReadBack() {
        String key = AdvSearchIndexCompiler.dataListItemKey(3, ING_LIST_TYPE, ING_KEY, namespaceService);

        assertEquals("datalist_3_bcpg_ingList__assoc_bcpg_ingListIng_added", key);
        assertEquals(ING_KEY, AdvSearchIndexCompiler.attributeKeyOf(key));
        assertEquals(ING_KEY, AdvSearchIndexCompiler.attributeKeyOf(ING_KEY));
    }

    @Test
    public void aClosureCombinesItsValuesAsAsked() {
        String values = NODE_A + "," + NODE_B;
        String field = IndexClosure.SPECS_NOT_RESPECTED.field();

        assertEquals(List.of(IndexCondition.terms(field, List.of(NODE_A, NODE_B))),
                compiler.compileClosure(IndexClosure.SPECS_NOT_RESPECTED, values, ClosureMode.ANY).getFilters());
        assertEquals(List.of(IndexCondition.terms(field, List.of(NODE_A)), IndexCondition.terms(field, List.of(NODE_B))),
                compiler.compileClosure(IndexClosure.SPECS_NOT_RESPECTED, values, ClosureMode.EACH).getFilters());
        assertEquals(List.of(IndexCondition.terms(field, List.of(NODE_A, NODE_B))),
                compiler.compileClosure(IndexClosure.SPECS_NOT_RESPECTED, values, ClosureMode.NONE).getExclusions());
    }

    @Test
    public void aClosureOnUnknownNodesIsIgnored() {
        when(nodeService.exists(any(NodeRef.class))).thenReturn(false);

        assertTrue(compiler.compileClosure(IndexClosure.WUSED_COMPO, NODE_A, ClosureMode.ANY).isEmpty());
    }

    private static IndexCondition nestedIng(String nodeRef) {
        return IndexCondition.nested(ING_LIST, List.of(IndexCondition.terms(ING_FIELD, List.of(nodeRef))));
    }

    private static DataListSearchFilter ingFilter(String operator) {
        DataListSearchFilter filter = new DataListSearchFilter("ing1");
        DataListSearchFilterField ing = new DataListSearchFilterField();
        ing.setAttributeQname(ING);
        ing.setHtmlId(ING_KEY);
        ing.setSourceTypeQname(ING_LIST_TYPE);
        if (operator != null) {
            ing.setOperator(operator);
        }
        DataListSearchFilterField qty = new DataListSearchFilterField();
        qty.setAttributeQname(QTY);
        qty.setHtmlId(QTY_KEY);
        filter.getAssocsFilters().add(ing);
        filter.getPropFilters().add(qty);
        return filter;
    }

    @Test
    public void nestedTargetsOfAnEntityAssociationAreATermsQueryOnItsField() {
        QName suppliers = QName.createQName(BeCPGModel.BECPG_URI, "suppliers");
        sourceOf(suppliers, BeCPGModel.TYPE_ENTITY_V2);

        IndexCondition condition = compiler.compileAssociationTargets(BeCPGModel.TYPE_ENTITY_V2, suppliers, List.of(new NodeRef(NODE_A)));

        assertEquals("{\"term\":{\"bcpg%3Asuppliers\":{\"value\":\"workspace://SpacesStore/a\"}}}", IndexQueryFactory.toQuery(condition).toJsonString());
    }

    @Test
    public void nestedTargetsOfALineAssociationAreSearchedOnTheNestedLines() {
        sourceOf(ING, ING_LIST_TYPE);
        when(entityDictionaryService.isSubClass(ING_LIST_TYPE, BeCPGModel.TYPE_ENTITYLIST_ITEM)).thenReturn(true);

        IndexCondition condition = compiler.compileAssociationTargets(BeCPGModel.TYPE_ENTITY_V2, ING, List.of(new NodeRef(NODE_A), new NodeRef(NODE_B)));

        assertEquals("{\"nested\":{\"path\":\"dl_ingList\",\"query\":{\"bool\":{\"filter\":[{\"terms\":{\"dl_ingList.bcpg%3AingListIng\":"
                + "[\"workspace://SpacesStore/a\",\"workspace://SpacesStore/b\"]}}]}},\"score_mode\":\"none\"}}",
                IndexQueryFactory.toQuery(condition).toJsonString());
    }

    @Test
    public void noNestedTargetMatchesNoEntity() {
        QName suppliers = QName.createQName(BeCPGModel.BECPG_URI, "suppliers");

        IndexCondition condition = compiler.compileAssociationTargets(null, suppliers, List.of());

        assertEquals("{\"terms\":{\"bcpg%3Asuppliers\":[]}}", IndexQueryFactory.toQuery(condition).toJsonString());
    }

    private void linkForSearch(String source, String target) {
        when(associationService.getSourcesAssocs(new NodeRef(target), BeCPGModel.ASSOC_LINKED_SEARCH_ASSOCIATION))
                .thenReturn(List.of(new NodeRef(source)));
    }

    private void sourceOf(QName association, QName sourceType) {
        AssociationDefinition definition = mock(AssociationDefinition.class);
        ClassDefinition sourceClass = mock(ClassDefinition.class);
        when(sourceClass.getName()).thenReturn(sourceType);
        when(definition.getSourceClass()).thenReturn(sourceClass);
        when(entityDictionaryService.getAssociation(association)).thenReturn(definition);
    }
}
