package fr.becpg.repo.search;

import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.PLMModel;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.search.impl.AdvSearchIndexCompiler;
import fr.becpg.repo.search.impl.AdvSearchIndexCompiler.ClosureMode;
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

    @Mock
    private AdvSearchIndexCompiler advSearchIndexCompiler;

    @Mock
    private EntityDictionaryService entityDictionaryService;

    @InjectMocks
    private ProductAdvSearchPlugin plugin;

    private final BeCPGQueryBuilder queryBuilder = mock(BeCPGQueryBuilder.class, Answers.RETURNS_SELF);

    @Before
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        when(entityDictionaryService.isSubClass(any(), any())).thenReturn(true);
        when(advSearchIndexCompiler.compileAssociations(anyMap(), anySet())).thenReturn(new IndexClauses());
        when(advSearchIndexCompiler.compileClosure(any(), anyString(), any())).thenReturn(new IndexClauses());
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
