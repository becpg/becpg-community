package fr.becpg.repo.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;

import org.junit.Before;
import org.junit.Test;
import org.mockito.Answers;
import org.mockito.ArgumentMatcher;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.impl.AssociationCriteriaFilter;
import fr.becpg.repo.helper.impl.EntitySourceAssoc;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.search.impl.AdvSearchIndexCompiler;
import fr.becpg.repo.search.impl.AdvSearchIndexCompiler.ClosureMode;
import fr.becpg.repo.search.impl.DataListSearchFilter;
import fr.becpg.repo.search.impl.SearchConfig;
import fr.becpg.repo.search.index.IndexClauses;
import fr.becpg.repo.search.index.IndexClosure;

/**
 * Unit tests of the compilation of the product criteria into index conditions.
 */
public class ProductAdvSearchPluginTest {

    private static final String COMPO_KEY = "assoc_bcpg_compoListProduct_added";
    private static final String RESPECTED_SPECS_KEY = "assoc_bcpg_advRespectedProductSpecs_added";
    private static final String NOT_RESPECTED_SPECS_KEY = "assoc_bcpg_advNotRespectedProductSpecs_added";
    private static final String COMPONENT = "workspace://SpacesStore/component";
    private static final String SPEC = "workspace://SpacesStore/spec";
    private static final String NUT_KEY = "assoc_bcpg_advNlNut1_added";
    private static final String NUT_RANGE_KEY = "prop_bcpg_advNlValue1-range";
    private static final String NUT = "workspace://SpacesStore/saturated";
    private static final String NUT_FILTER = "{\"dataListSearchFilters\": {\"nut2\": ["
            + "{\"attribute\": \"bcpg:nutListNut\", \"listType\": \"bcpg:nutList\", \"htmlId\": \"" + NUT_KEY + "\"},"
            + "{\"attribute\": \"bcpg:nutListValue\", \"htmlId\": \"" + NUT_RANGE_KEY + "\"}]}}";
    private static final NodeRef ENTERED = new NodeRef("workspace://SpacesStore/entered");
    private static final NodeRef FORMULATED = new NodeRef("workspace://SpacesStore/formulated");
    private static final NodeRef FORCED = new NodeRef("workspace://SpacesStore/forced");

    @Mock
    private AdvSearchIndexCompiler advSearchIndexCompiler;

    @Mock
    private EntityDictionaryService entityDictionaryService;

    @Mock
    private AssociationService associationService;

    @Mock
    private NodeService nodeService;

    @Mock
    private NamespaceService namespaceService;

    @InjectMocks
    private ProductAdvSearchPlugin plugin;

    private final BeCPGQueryBuilder queryBuilder = mock(BeCPGQueryBuilder.class, Answers.RETURNS_SELF);

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        when(entityDictionaryService.isSubClass(any(), any())).thenReturn(true);
        when(advSearchIndexCompiler.compileAssociations(anyMap(), anySet())).thenReturn(new IndexClauses());
        when(advSearchIndexCompiler.compileClosure(any(), anyString(), any())).thenReturn(new IndexClauses());
        when(advSearchIndexCompiler.compileDataListFilter(any(), anyMap(), anyMap())).thenReturn(new IndexClauses());
        when(namespaceService.getNamespaceURI("bcpg")).thenReturn(BeCPGModel.BECPG_URI);
        when(entityDictionaryService.isAssoc(PLMModel.ASSOC_NUTLIST_NUT)).thenReturn(true);
        when(entityDictionaryService.getProperty(any())).thenReturn(mock(PropertyDefinition.class));
        when(nodeService.exists(any(NodeRef.class))).thenReturn(true);
    }

    @Test
    public void onTheIndexANutrientValueFallsBackOnItsFormulatedValue() {
        SearchConfig searchConfig = nutSearchConfig();

        plugin.addIndexQuery(PLMModel.TYPE_FINISHEDPRODUCT, nutCriteria(), searchConfig, queryBuilder);

        verify(advSearchIndexCompiler).compileDataListFilter(any(DataListSearchFilter.class), anyMap(),
                eq(Map.of(PLMModel.PROP_NUTLIST_VALUE, PLMModel.PROP_NUTLIST_FORMULATED_VALUE)));
    }

    @Test
    public void inTheDatabaseALineWithoutEnteredValueIsMatchedOnItsFormulatedValue() {
        NodeRef enteredLine = new NodeRef("workspace://SpacesStore/enteredLine");
        NodeRef formulatedLine = new NodeRef("workspace://SpacesStore/formulatedLine");
        NodeRef forcedLine = new NodeRef("workspace://SpacesStore/forcedLine");
        when(associationService.getEntitySourceAssocs(anyList(), any(), any(), anyBoolean(), argThat(searches(PLMModel.PROP_NUTLIST_VALUE))))
                .thenReturn(new ArrayList<>(List.of(new EntitySourceAssoc(ENTERED, enteredLine, null))));
        when(associationService.getEntitySourceAssocs(anyList(), any(), any(), anyBoolean(), argThat(searches(PLMModel.PROP_NUTLIST_FORMULATED_VALUE))))
                .thenReturn(new ArrayList<>(List.of(new EntitySourceAssoc(FORMULATED, formulatedLine, null), new EntitySourceAssoc(FORCED, forcedLine, null))));
        when(nodeService.getProperty(forcedLine, PLMModel.PROP_NUTLIST_VALUE)).thenReturn(8d);

        List<NodeRef> found = plugin.filter(new ArrayList<>(List.of(ENTERED, FORMULATED, FORCED)), PLMModel.TYPE_FINISHEDPRODUCT, nutCriteria(),
                nutSearchConfig());

        assertEquals(List.of(ENTERED, FORMULATED), found);
    }

    private static ArgumentMatcher<List<AssociationCriteriaFilter>> searches(QName attribute) {
        return filters -> (filters != null) && filters.stream().anyMatch(f -> attribute.equals(f.getAttributeQname()));
    }

    private SearchConfig nutSearchConfig() {
        SearchConfig searchConfig = new SearchConfig();
        searchConfig.parse(NUT_FILTER, namespaceService, entityDictionaryService);
        return searchConfig;
    }

    private static Map<String, String> nutCriteria() {
        Map<String, String> criteria = new HashMap<>();
        criteria.put(NUT_KEY, NUT);
        criteria.put(NUT_RANGE_KEY, "50|60");
        return criteria;
    }

    @Test
    public void whereUsedAndSpecificationsBecomeClosureConditions() {
        Map<String, String> criteria = new HashMap<>();
        criteria.put(COMPO_KEY, COMPONENT);
        criteria.put(RESPECTED_SPECS_KEY, SPEC);
        criteria.put(NOT_RESPECTED_SPECS_KEY, SPEC);

        assertTrue(plugin.addIndexQuery(PLMModel.TYPE_FINISHEDPRODUCT, criteria, new SearchConfig(), queryBuilder));

        verify(advSearchIndexCompiler).compileClosure(IndexClosure.WUSED_COMPO, COMPONENT, ClosureMode.ANY);
        verify(advSearchIndexCompiler).compileClosure(IndexClosure.SPECS_NOT_RESPECTED, SPEC, ClosureMode.NONE);
        verify(advSearchIndexCompiler).compileClosure(IndexClosure.SPECS_NOT_RESPECTED, SPEC, ClosureMode.EACH);
    }

    @Test
    public void aSearchWithoutAssociationCriterionAddsNothing() {
        assertTrue(plugin.addIndexQuery(PLMModel.TYPE_FINISHEDPRODUCT, new HashMap<>(), new SearchConfig(), queryBuilder));

        verify(advSearchIndexCompiler, never()).compileAssociations(anyMap(), anySet());
    }

    @Test
    public void withoutTypeOnlyTheAssociationsAreCompiled() {
        Map<String, String> criteria = Map.of(COMPO_KEY, COMPONENT);

        plugin.addIndexQuery(null, criteria, new SearchConfig(), queryBuilder);

        verify(advSearchIndexCompiler).compileAssociations(eq(criteria), anySet());
        verify(advSearchIndexCompiler, never()).compileClosure(any(), anyString(), any());
    }
}
