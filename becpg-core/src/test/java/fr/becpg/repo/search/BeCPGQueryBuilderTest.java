package fr.becpg.repo.search;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Unit tests of the exact values {@link BeCPGQueryBuilder} puts in a query.
 */
public class BeCPGQueryBuilderTest {

	private static final String CODE = "PF-1";
	private static final String QUOTED_VALUE = "\"R-Cœur\" reusable packaging";
	private static final String ESCAPED_VALUE = "\\\"R-Cœur\\\" reusable packaging";

	@Test
	public void escapesTheQuotesOfAnExactValue() {
		assertEquals(ESCAPED_VALUE, BeCPGQueryBuilder.escapeQuotes(QUOTED_VALUE));
	}

	@Test
	public void keepsAValueWithoutQuotesUnchanged() {
		assertEquals(CODE, BeCPGQueryBuilder.escapeQuotes(CODE));
	}
}
