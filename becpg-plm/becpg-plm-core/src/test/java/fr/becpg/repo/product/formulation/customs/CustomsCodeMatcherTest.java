/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.customs;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/**
 * Unit tests for {@link CustomsCodeMatcher}.
 *
 * @author matthieu
 */
public class CustomsCodeMatcherTest {

	private final CustomsCodeMatcher annexI = new CustomsCodeMatcher(List.of("1806", "0102 21", "ex 0201", "4401"));

	@Test
	public void matchesCodeUnderHeading() {
		assertTrue(annexI.matches("18062010"));
	}

	@Test
	public void ignoresSeparatorsOfCodeAndPrefix() {
		assertTrue(annexI.matches("1806.20.10"));
		assertTrue(annexI.matches("0102 21 10"));
	}

	@Test
	public void readsPartialHeadingMarkedEx() {
		assertTrue(annexI.matches("02013000"));
	}

	@Test
	public void rejectsCodeOutsidePrefixes() {
		assertFalse(annexI.matches("19059080"));
		assertFalse(annexI.matches("010229"));
	}

	@Test
	public void rejectsCodeShorterThanPrefix() {
		assertFalse(annexI.matches("18"));
	}

	@Test
	public void rejectsMissingOrBlankCode() {
		assertFalse(annexI.matches(null));
		assertFalse(annexI.matches(" "));
	}

	@Test
	public void matchesAnyCodeOfProduct() {
		assertTrue(annexI.matchesAny(List.of("19059080", "4401 10 00")));
		assertFalse(annexI.matchesAny(List.of("19059080")));
		assertFalse(annexI.matchesAny(null));
	}

	@Test
	public void ignoresPrefixesWithoutDigits() {
		CustomsCodeMatcher matcher = new CustomsCodeMatcher(Arrays.asList(null, "", "ex"));

		assertTrue(matcher.isEmpty());
		assertFalse(matcher.matches("18062010"));
	}
}
