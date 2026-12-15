package fr.becpg.repo.search.impl;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

import org.alfresco.service.namespace.NamespaceService;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.cache.BeCPGCacheService;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.search.AdvSearchPlugin;
import fr.becpg.repo.search.AdvSearchQueryFilter;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.search.index.IndexClauses;

/**
 * Unit tests of the batch loading guard and of the index compilation switch of {@link AdvSearchServiceImpl}.
 */
public class AdvSearchServiceImplTest {

	private static final String PLUGINS_FIELD = "advSearchPlugins";

	private static final String SUPPLIERS_KEY = "assoc_bcpg_suppliers_added";
	private static final String SUPPLIER = "workspace://SpacesStore/s1";
	private static final String BCPG_PREFIX = "bcpg";

	@Mock
	private BeCPGCacheService beCPGCacheService;

	@Mock
	private SearchIndexerSettings searchIndexerSettings;

	@Mock
	private NamespaceService namespaceService;

	@Mock
	private EntityDictionaryService entityDictionaryService;

	@Mock
	private AdvSearchIndexCompiler advSearchIndexCompiler;

	private final AdvSearchPlugin plugin = mock(AdvSearchPlugin.class);

	@InjectMocks
	private AdvSearchServiceImpl advSearchService;

	private final BeCPGQueryBuilder queryBuilder = mock(BeCPGQueryBuilder.class, Answers.RETURNS_SELF);

	@Before
	public void setUp() throws ReflectiveOperationException {
		MockitoAnnotations.openMocks(this);
		Field plugins = AdvSearchServiceImpl.class.getDeclaredField(PLUGINS_FIELD);
		plugins.setAccessible(true);
		plugins.set(advSearchService, new AdvSearchPlugin[] { plugin });
		when(beCPGCacheService.getFromCache(anyString(), anyString(), any())).thenReturn(new SearchConfig());
		when(advSearchIndexCompiler.compileDataListItems(anyMap())).thenReturn(new IndexClauses());
		when(namespaceService.getNamespaceURI(BCPG_PREFIX)).thenReturn(BeCPGModel.BECPG_URI);
		when(plugin.buildQueryFilter(any(), any(), any())).thenReturn(AdvSearchQueryFilter.empty());
	}

	@Test
	public void onElasticsearchAPluginCompilingItsCriteriaIsNoLongerAskedToFilter() {
		when(searchIndexerSettings.isElasticsearchSubsystem()).thenReturn(true);
		when(plugin.addIndexQuery(any(), anyMap(), any(), any())).thenReturn(true);

		advSearchService.queryAdvSearch(null, queryBuilder, supplierCriteria(), RepoConsts.MAX_RESULTS_256);

		verify(plugin, never()).buildQueryFilter(any(), any(), any());
		verify(plugin, never()).filter(any(), any(), any(), any());
		verify(queryBuilder).maxResults(RepoConsts.MAX_RESULTS_256);
	}

	@Test
	public void onSolrThePluginsKeepTheirDatabasePath() {
		advSearchService.queryAdvSearch(null, queryBuilder, supplierCriteria(), RepoConsts.MAX_RESULTS_256);

		verify(plugin, never()).addIndexQuery(any(), anyMap(), any(), any());
		verify(plugin).filter(any(), any(), any(), any());
	}

	@Test
	public void testASearchBeyondTheCapRunsUnlimitedAndNeverLoadsItsNodesInBatches() {
		advSearchService.queryAdvSearch(null, queryBuilder, new HashMap<>(), RepoConsts.MAX_RESULTS_5000);

		verify(queryBuilder).maxResults(RepoConsts.MAX_RESULTS_UNLIMITED);

		verify(queryBuilder).bulkFetchEnabled(false);
	}

	private static Map<String, String> supplierCriteria() {
		Map<String, String> criteria = new HashMap<>();
		criteria.put(SUPPLIERS_KEY, SUPPLIER);
		return criteria;
	}

	@Test
	public void testACappedSearchKeepsTheBatchLoadingItWasGiven() {
		advSearchService.queryAdvSearch(null, queryBuilder, new HashMap<>(), RepoConsts.MAX_RESULTS_1000);

		verify(queryBuilder, never()).bulkFetchEnabled(false);
	}
}
