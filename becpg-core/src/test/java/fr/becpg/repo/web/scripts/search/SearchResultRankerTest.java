package fr.becpg.repo.web.scripts.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.function.UnaryOperator;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Test;

import fr.becpg.repo.search.hybrid.HybridEntitySearchService;
import fr.becpg.repo.search.hybrid.HybridSearchQuery;
import fr.becpg.repo.search.hybrid.SearchMode;
import fr.becpg.repo.web.scripts.search.SearchResultRanker.RankingQuery;

/**
 * Unit tests of {@link SearchResultRanker}.
 */
public class SearchResultRankerTest {

	private static final String TERM = "plus onctueux";
	private static final NodeRef LEXICAL = new NodeRef("workspace://SpacesStore/lexical");
	private static final NodeRef NEAREST = new NodeRef("workspace://SpacesStore/nearest");
	private static final UnaryOperator<List<NodeRef>> KEEP_ALL = UnaryOperator.identity();

	private final HybridEntitySearchService hybrid = mock(HybridEntitySearchService.class);

	@Test
	public void appliesTheAskedModeOnlyWhenTheHybridSearchAppliesToTheText() {
		when(hybrid.appliesTo(TERM)).thenReturn(true);

		SearchResultRanker ranker = new SearchResultRanker(hybrid);

		assertEquals(SearchMode.HYBRID, ranker.effectiveMode(SearchMode.HYBRID, TERM));
		assertEquals(SearchMode.SEMANTIC, ranker.effectiveMode(SearchMode.SEMANTIC, TERM));
		assertEquals(SearchMode.LEXICAL, ranker.effectiveMode(SearchMode.HYBRID, "cm:name:pizza"));
	}

	@Test
	public void theAutomaticModeStaysLexicalOnTheSearchPage() {
		when(hybrid.appliesTo(TERM)).thenReturn(true);

		assertEquals(SearchMode.LEXICAL, new SearchResultRanker(hybrid).effectiveMode(SearchMode.AUTO, TERM));
	}

	@Test
	public void staysLexicalAndUnavailableWithoutTheHybridSearch() {
		SearchResultRanker ranker = new SearchResultRanker(null);

		assertEquals(SearchMode.LEXICAL, ranker.effectiveMode(SearchMode.SEMANTIC, TERM));
		assertFalse(ranker.isAvailable());
	}

	@Test
	public void isAvailableWhenTheHybridSearchIs() {
		when(hybrid.isAvailable()).thenReturn(true);

		assertTrue(new SearchResultRanker(hybrid).isAvailable());
	}

	@Test
	public void fusesTheRankingsInTheHybridModeWithTheCriteriaFilter() {
		when(hybrid.rank(any(HybridSearchQuery.class), eq(KEEP_ALL))).thenReturn(List.of(NEAREST, LEXICAL));

		List<NodeRef> ranked = new SearchResultRanker(hybrid).rank(new RankingQuery(SearchMode.HYBRID, TERM, null), List.of(LEXICAL), KEEP_ALL);

		assertEquals(List.of(NEAREST, LEXICAL), ranked);
	}

	@Test
	public void ranksByMeaningInTheSemanticMode() {
		when(hybrid.rankByMeaning(any(HybridSearchQuery.class), eq(KEEP_ALL))).thenReturn(List.of(NEAREST));

		List<NodeRef> ranked = new SearchResultRanker(hybrid).rank(new RankingQuery(SearchMode.SEMANTIC, TERM, null), List.of(LEXICAL),
				KEEP_ALL);

		assertEquals(List.of(NEAREST), ranked);
	}

	@Test
	public void keepsTheLexicalListInTheLexicalMode() {
		List<NodeRef> lexical = List.of(LEXICAL);

		assertSame(lexical, new SearchResultRanker(hybrid).rank(new RankingQuery(SearchMode.LEXICAL, TERM, null), lexical, KEEP_ALL));
		verify(hybrid, never()).rank(any(), any());
	}

	@Test
	public void forwardsThePathToTheHybridSearchQuery() {
		String sitePath = "/app:company_home/st:sites/cm:demo/";
		HybridSearchQuery expected = new HybridSearchQuery(TERM, List.of(LEXICAL), sitePath, null);
		when(hybrid.rank(eq(expected), eq(KEEP_ALL))).thenReturn(List.of(NEAREST, LEXICAL));

		List<NodeRef> ranked = new SearchResultRanker(hybrid).rank(new RankingQuery(SearchMode.HYBRID, TERM, null, sitePath), List.of(LEXICAL),
				KEEP_ALL);

		assertEquals(List.of(NEAREST, LEXICAL), ranked);
		verify(hybrid).rank(eq(expected), eq(KEEP_ALL));
	}
}
