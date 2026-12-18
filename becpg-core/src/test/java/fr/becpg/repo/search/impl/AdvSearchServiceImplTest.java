package fr.becpg.repo.search.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.query.PagingResults;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.alfresco.util.Pair;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.MockitoAnnotations;
import org.opensearch.client.opensearch._types.FieldValue;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.cache.BeCPGCacheService;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.search.AdvSearchPlugin;
import fr.becpg.repo.search.AdvSearchQueryFilter;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.search.CriterionValues;
import fr.becpg.repo.search.index.IndexClauses;
import fr.becpg.repo.search.index.IndexPage;
import fr.becpg.repo.search.index.IndexPageRequest;
import fr.becpg.repo.search.index.SearchAfterCursor;

/**
 * Unit tests of the batch loading guard and of the index compilation switch of {@link AdvSearchServiceImpl}.
 */
public class AdvSearchServiceImplTest {

	private static final String PLUGINS_FIELD = "advSearchPlugins";

	private static final String SUPPLIERS_KEY = "assoc_bcpg_suppliers_added";
	private static final String SUPPLIER = "workspace://SpacesStore/s1";
	private static final String BCPG_PREFIX = "bcpg";
	private static final NodeRef NODE_A = new NodeRef("workspace://SpacesStore/a");
	private static final NodeRef NODE_B = new NodeRef("workspace://SpacesStore/b");
	private static final NodeRef NODE_C = new NodeRef("workspace://SpacesStore/c");
	private static final FieldValue SORT_SCORE = FieldValue.of(1.5d);
	private static final FieldValue SORT_DBID = FieldValue.of(42L);
	private static final String PJT_PREFIX = "pjt";
	private static final String PJT_URI = "http://www.bcpg.fr/model/project/1.0";
	private static final QName PROJECT_LEGENDS = QName.createQName(PJT_URI, "projectLegends");
	private static final QName PROJECT_STATE = QName.createQName(PJT_URI, "projectState");
	private static final String LEGEND = "workspace://SpacesStore/271eb3f5-d31a-4814-bf43-0bf484687bea";
	private static final NodeRef DELETED_HIERARCHY = new NodeRef("workspace://SpacesStore/17e76bd8-184e-4960-9722-ede4dbb39389");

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

	@Mock
	private NodeService nodeService;

	private static final QName COMPO_LIST = QName.createQName(BeCPGModel.BECPG_URI, "compoList");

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
		when(namespaceService.getNamespaceURI(PJT_PREFIX)).thenReturn(PJT_URI);
	}

	@Test
	public void aNodeRefOfANodeRefPropertyIsSearchedAsAnExactValue() {
		PropertyDefinition legends = property(DataTypeDefinition.NODE_REF);
		when(entityDictionaryService.getProperty(PROJECT_LEGENDS)).thenReturn(legends);

		advSearchService.queryAdvSearch(null, queryBuilder, new HashMap<>(Map.of("prop_pjt_projectLegends", LEGEND)), RepoConsts.MAX_RESULTS_256);

		verify(queryBuilder).andPropEquals(PROJECT_LEGENDS, LEGEND);
		verify(queryBuilder, never()).andPropQuery(any(), any());
	}

	@Test
	public void aTextValueIsStillSearchedAsAContainsClause() {
		PropertyDefinition state = property(DataTypeDefinition.TEXT);
		when(entityDictionaryService.getProperty(PROJECT_STATE)).thenReturn(state);

		advSearchService.queryAdvSearch(null, queryBuilder, new HashMap<>(Map.of("prop_pjt_projectState", "InProgress")), RepoConsts.MAX_RESULTS_256);

		verify(queryBuilder).andPropQuery(PROJECT_STATE, "InProgress");
	}

	@Test
	public void aDeletedHierarchyStillSearchesTheProductsReferencingIt() {
		when(nodeService.exists(DELETED_HIERARCHY)).thenReturn(false);

		advSearchService.queryAdvSearch(null, queryBuilder,
				new HashMap<>(Map.of("prop_bcpg_productHierarchy2", DELETED_HIERARCHY.toString())), RepoConsts.MAX_RESULTS_256);

		verify(queryBuilder).andFTSQuery(contains(DELETED_HIERARCHY.toString()));
		verify(nodeService, never()).getProperty(DELETED_HIERARCHY, BeCPGModel.PROP_DEPTH_LEVEL);
	}

	@Test
	public void severalValuesOfOneTextPropertyAreSearchedWithOr() {
		PropertyDefinition state = property(DataTypeDefinition.TEXT);
		when(entityDictionaryService.getProperty(PROJECT_STATE)).thenReturn(state);

		advSearchService.queryAdvSearch(null, queryBuilder,
				new HashMap<>(Map.of("prop_pjt_projectState", CriterionValues.join(List.of("InProgress", "Planned")))), RepoConsts.MAX_RESULTS_256);

		verify(queryBuilder).andFTSQuery("(" + PROJECT_STATE + ":(InProgress)) OR (" + PROJECT_STATE + ":(Planned))");
		verify(queryBuilder, never()).andPropQuery(any(), any());
	}

	@Test
	public void aTextValueHoldingACommaIsOneOfTheValues() {
		PropertyDefinition state = property(DataTypeDefinition.TEXT);
		when(entityDictionaryService.getProperty(PROJECT_STATE)).thenReturn(state);

		String query = advSearchService.anyPropertyValueQuery(PROJECT_STATE, CriterionValues.join(List.of("=Valid, draft", "=Archived")));

		assertEquals("(=" + PROJECT_STATE + ":\"Valid, draft\") OR (=" + PROJECT_STATE + ":\"Archived\")", query);
	}

	@Test
	public void severalNodeRefsOfANodeRefPropertyAreSearchedAsExactValues() {
		PropertyDefinition legends = property(DataTypeDefinition.NODE_REF);
		when(entityDictionaryService.getProperty(PROJECT_LEGENDS)).thenReturn(legends);

		String query = advSearchService.anyPropertyValueQuery(PROJECT_LEGENDS, CriterionValues.join(List.of(LEGEND, NODE_A.toString())));

		assertEquals("(=" + PROJECT_LEGENDS + ":\"" + LEGEND + "\") OR (=" + PROJECT_LEGENDS + ":\"" + NODE_A + "\")", query);
	}

	@Test
	public void severalHierarchiesAreSearchedWithOr() {
		advSearchService.queryAdvSearch(null, queryBuilder,
				new HashMap<>(Map.of("prop_bcpg_productHierarchy2", CriterionValues.join(List.of(DELETED_HIERARCHY.toString(), NODE_A.toString())))),
				RepoConsts.MAX_RESULTS_256);

		verify(queryBuilder).andFTSQuery("(@bcpg:productHierarchy2:\"" + DELETED_HIERARCHY + "\") OR (@bcpg:productHierarchy2:\"" + NODE_A + "\")");
	}

	@Test
	public void severalNodeRefsOfAnAddedCriterionAreSearchedWithOr() {
		advSearchService.queryAdvSearch(null, queryBuilder,
				new HashMap<>(Map.of("prop_bcpg_suppliers_added", CriterionValues.join(List.of(SUPPLIER, NODE_A.toString())))), RepoConsts.MAX_RESULTS_256);

		verify(queryBuilder).andFTSQuery("@bcpg:suppliers:\"" + SUPPLIER + "\" OR @bcpg:suppliers:\"" + NODE_A + "\"");
	}

	@Test
	public void severalMimetypesAreSearchedWithOr() {
		advSearchService.queryAdvSearch(null, queryBuilder,
				new HashMap<>(Map.of("prop_mimetype", CriterionValues.join(List.of("application/pdf", "image/png")))), RepoConsts.MAX_RESULTS_256);

		verify(queryBuilder).andFTSQuery("(cm:content.mimetype:\"application/pdf\") OR (cm:content.mimetype:\"image/png\")");
	}

	private static PropertyDefinition property(QName dataTypeName) {
		DataTypeDefinition dataType = mock(DataTypeDefinition.class);
		when(dataType.getName()).thenReturn(dataTypeName);
		PropertyDefinition property = mock(PropertyDefinition.class);
		when(property.getDataType()).thenReturn(dataType);
		return property;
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
	public void onElasticsearchADataListItemTypeOutOfTheIndexKeepsTheDatabasePath() {
		when(searchIndexerSettings.isElasticsearchSubsystem()).thenReturn(true);
		try (MockedStatic<BeCPGQueryBuilder> builder = mockStatic(BeCPGQueryBuilder.class)) {
			builder.when(() -> BeCPGQueryBuilder.isExcludedFromIndex(COMPO_LIST)).thenReturn(true);

			advSearchService.queryAdvSearch(COMPO_LIST, queryBuilder, supplierCriteria(), RepoConsts.MAX_RESULTS_256);
		}

		verify(plugin, never()).addIndexQuery(any(), anyMap(), any(), any());
		verify(advSearchIndexCompiler, never()).compileDataListItems(anyMap());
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

	@Test
	public void onElasticsearchTheFirstPageIsReadWithSearchAfterAndGivesTheCursorOfTheNext() {
		when(searchIndexerSettings.isElasticsearchSubsystem()).thenReturn(true);
		when(plugin.addIndexQuery(any(), anyMap(), any(), any())).thenReturn(true);
		when(queryBuilder.pagingResults()).thenReturn(new IndexPage(List.of(NODE_A, NODE_B), true, new Pair<>(5, 5), null));
		when(queryBuilder.getNextSearchAfter()).thenReturn(List.of(SORT_SCORE, SORT_DBID));

		PagingResults<NodeRef> page = advSearchService.queryAdvSearchPage(null, queryBuilder, supplierCriteria(), IndexPageRequest.of(1, 2, null));

		verify(queryBuilder).searchAfter(List.of());
		assertEquals(new SearchAfterCursor(2, List.of(SORT_SCORE, SORT_DBID)).encode(),
				SearchAfterCursor.decode(page.getQueryExecutionId()).orElseThrow().encode());
		assertEquals(Integer.valueOf(5), page.getTotalResultCount().getSecond());
	}

	@Test
	public void aSearchStillFilteredInJavaIsPagedOverTheFilteredList() {
		when(searchIndexerSettings.isElasticsearchSubsystem()).thenReturn(true);
		when(plugin.isSearchFiltered(anyMap())).thenReturn(true);
		when(queryBuilder.list()).thenReturn(List.of(NODE_A, NODE_B, NODE_C));
		when(plugin.filter(any(), any(), any(), any())).thenReturn(List.of(NODE_A, NODE_B, NODE_C));

		PagingResults<NodeRef> page = advSearchService.queryAdvSearchPage(null, queryBuilder, supplierCriteria(), IndexPageRequest.of(2, 2, null));

		assertEquals(List.of(NODE_C), page.getPage());
		assertNull(page.getQueryExecutionId());
		verify(queryBuilder, never()).searchAfter(any());
	}
}
