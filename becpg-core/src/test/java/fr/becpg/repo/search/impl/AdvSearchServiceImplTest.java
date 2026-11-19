package fr.becpg.repo.search.impl;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.HashMap;

import org.junit.Before;
import org.junit.Test;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.cache.BeCPGCacheService;
import fr.becpg.repo.search.AdvSearchPlugin;
import fr.becpg.repo.search.BeCPGQueryBuilder;

/**
 * Unit tests of the batch loading guard of {@link AdvSearchServiceImpl}.
 */
public class AdvSearchServiceImplTest {

	private static final String PLUGINS_FIELD = "advSearchPlugins";

	@Mock
	private BeCPGCacheService beCPGCacheService;

	@InjectMocks
	private AdvSearchServiceImpl advSearchService;

	private final BeCPGQueryBuilder queryBuilder = mock(BeCPGQueryBuilder.class, Answers.RETURNS_SELF);

	@Before
	public void setUp() throws ReflectiveOperationException {
		MockitoAnnotations.openMocks(this);
		Field plugins = AdvSearchServiceImpl.class.getDeclaredField(PLUGINS_FIELD);
		plugins.setAccessible(true);
		plugins.set(advSearchService, new AdvSearchPlugin[0]);
		when(beCPGCacheService.getFromCache(anyString(), anyString(), any())).thenReturn(new SearchConfig());
	}

	@Test
	public void testASearchBeyondTheCapRunsUnlimitedAndNeverLoadsItsNodesInBatches() {
		advSearchService.queryAdvSearch(null, queryBuilder, new HashMap<>(), RepoConsts.MAX_RESULTS_5000);

		verify(queryBuilder).maxResults(RepoConsts.MAX_RESULTS_UNLIMITED);

		verify(queryBuilder).bulkFetchEnabled(false);
	}

	@Test
	public void testACappedSearchKeepsTheBatchLoadingItWasGiven() {
		advSearchService.queryAdvSearch(null, queryBuilder, new HashMap<>(), RepoConsts.MAX_RESULTS_1000);

		verify(queryBuilder, never()).bulkFetchEnabled(false);
	}
}
