package fr.becpg.repo.web.scripts.search;

import static org.junit.Assert.assertEquals;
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

import java.io.IOException;
import java.io.StringWriter;
import java.util.List;

import org.alfresco.service.ServiceRegistry;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.NamespaceService;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Answers;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.repo.search.AdvSearchResults;
import fr.becpg.repo.search.AdvSearchService;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.search.SearchWarning;
import fr.becpg.repo.search.SearchWarningJson;

/**
 * Unit tests of the batch loading decision of {@link SearchWebScript}.
 */
public class SearchWebScriptTest {

	private static final String FACET_FIELDS = "bcpg:productState,cm:creator";
	private static final String SECOND_PAGE = "2";
	private static final String SUPPLIERS = "bcpg:suppliers";
	private static final SearchWarning TRUNCATED = SearchWarning.nestedTargetsTruncated(new SearchWarning.Label(SUPPLIERS, SUPPLIERS), SUPPLIERS, 2000);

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
	public void testSearchManagerFacetsOfTheFirstPageReadEveryResult() {
		when(request.getParameter(SearchWebScript.PARAM_SEARCH_MANAGER_FACETS)).thenReturn("true");

		assertTrue(webScript.readsEveryResult(request));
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

	@Test
	public void theWarningsOfTheSearchAreSentWithThePage() throws IOException, JSONException {
		when(queryBuilder.getWarnings()).thenReturn(List.of(TRUNCATED));

		JSONObject response = execute();

		assertEquals(SearchWarning.Code.NESTED_TARGETS_TRUNCATED.name(), response.getJSONArray(SearchWarningJson.WARNINGS).getJSONObject(0).getString(SearchWarningJson.CODE));
	}

	@Test
	public void aCompleteSearchSendsNoWarning() throws IOException, JSONException {
		JSONObject response = execute();

		assertFalse(response.has(SearchWarningJson.WARNINGS));
	}

	private JSONObject execute() throws IOException, JSONException {
		ServiceRegistry serviceRegistry = mock(ServiceRegistry.class);
		when(serviceRegistry.getNodeService()).thenReturn(mock(NodeService.class));
		webScript.setServiceRegistry(serviceRegistry);
		when(advSearchService.queryAdvSearchResults(isNull(), eq(queryBuilder), any(), anyInt())).thenReturn(new AdvSearchResults(List.of(), false));
		WebScriptResponse response = mock(WebScriptResponse.class);
		StringWriter body = new StringWriter();
		when(response.getWriter()).thenReturn(body);

		webScript.execute(request, response);

		return new JSONObject(body.toString());
	}
}
