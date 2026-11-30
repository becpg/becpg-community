package fr.becpg.repo.web.scripts.search;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.alfresco.service.namespace.NamespaceService;
import org.json.JSONException;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Answers;
import org.springframework.extensions.webscripts.WebScriptRequest;

import fr.becpg.repo.search.AdvSearchService;
import fr.becpg.repo.search.BeCPGQueryBuilder;

/**
 * Unit tests of the batch loading decision of {@link SearchWebScript}.
 */
public class SearchWebScriptTest {

	private static final String FACET_FIELDS = "bcpg:productState,cm:creator";
	private static final String SECOND_PAGE = "2";

	private final SearchWebScript webScript = new SearchWebScript();
	private final WebScriptRequest request = mock(WebScriptRequest.class);
	private final AdvSearchService advSearchService = mock(AdvSearchService.class);
	private final BeCPGQueryBuilder queryBuilder = mock(BeCPGQueryBuilder.class, Answers.RETURNS_SELF);

	@Before
	public void setUp() {
		webScript.setAdvSearchService(advSearchService);
		webScript.setNamespaceService(mock(NamespaceService.class));
		when(advSearchService.createSearchQuery(isNull(), isNull(), isNull(), anyBoolean(), isNull(), isNull())).thenReturn(queryBuilder);
	}

	@Test
	public void testFacetsOfTheFirstPageReadEveryResult() {
		when(request.getParameter(SearchWebScript.PARAM_FACET_FIELDS)).thenReturn(FACET_FIELDS);

		assertTrue(webScript.readsEveryResult(request));
	}

	@Test
	public void testASearchWithoutFacetsReadsOnlyItsPage() {
		assertFalse(webScript.readsEveryResult(request));
	}

	@Test
	public void testBlankFacetFieldsReadOnlyThePage() {
		when(request.getParameter(SearchWebScript.PARAM_FACET_FIELDS)).thenReturn(" ");

		assertFalse(webScript.readsEveryResult(request));
	}

	@Test
	public void testFollowingPagesReadOnlyThePage() {
		when(request.getParameter(SearchWebScript.PARAM_FACET_FIELDS)).thenReturn(FACET_FIELDS);
		when(request.getParameter(AbstractSearchWebScript.PARAM_PAGE)).thenReturn(SECOND_PAGE);

		assertFalse(webScript.readsEveryResult(request));
	}

	@Test
	public void testTheSearchLoadsItsNodesInBatchesWhenFacetsAreRequested() throws JSONException {
		when(request.getParameter(SearchWebScript.PARAM_FACET_FIELDS)).thenReturn(FACET_FIELDS);

		webScript.doSearch(request, null);

		verify(queryBuilder).bulkFetchEnabled(true);
		verify(advSearchService).queryAdvSearch(isNull(), eq(queryBuilder), any(), anyInt());
	}

	@Test
	public void testTheSearchLeavesBatchLoadingOffWithoutFacets() throws JSONException {
		webScript.doSearch(request, null);

		verify(queryBuilder).bulkFetchEnabled(false);
	}
}
