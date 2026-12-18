package fr.becpg.repo.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import fr.becpg.repo.helper.BeCPGQueryHelper;

/**
 * Unit tests of {@link RelevanceBoostQueryBuilder}: the boosts raise scores and never filter a node out.
 */
public class RelevanceBoostQueryBuilderTest {

	@Test
	public void boostsEndWithAClauseMatchingEveryNode() {
		String query = RelevanceBoostQueryBuilder.boostQuery(List.of("bcpg:productState:Valid^8", " TYPE:\"bcpg:finishedProduct\"^4 "));

		assertEquals("bcpg:productState:Valid^8 OR TYPE:\"bcpg:finishedProduct\"^4 OR ISNODE:T", query);
		assertTrue(BeCPGQueryHelper.isValidFTSQuery(query));
	}

	@Test
	public void noBoostGivesNoClause() {
		assertEquals("", RelevanceBoostQueryBuilder.boostQuery(List.of()));
		assertEquals("", RelevanceBoostQueryBuilder.boostQuery(Arrays.asList(" ", null)));
	}
}
