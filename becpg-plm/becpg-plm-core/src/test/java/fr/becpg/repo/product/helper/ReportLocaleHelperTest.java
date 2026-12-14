package fr.becpg.repo.product.helper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Locale;

import org.junit.Test;

/**
 * Unit tests of the report locale rules: which characteristics a report language displays and how
 * it separates a list of names.
 */
public class ReportLocaleHelperTest {

	private static final Locale GENERIC_ARABIC = Locale.of("ar");

	private static final Locale EGYPTIAN_ARABIC = Locale.of("ar", "EG");

	private static final Locale FRENCH = Locale.FRENCH;

	private static final Locale CANADIAN_FRENCH = Locale.CANADA_FRENCH;

	private static final List<String> GULF_LOCALES = List.of("fr", "ar_AE", "ar_SA");

	private static final String LATIN_SEPARATOR = ", ";

	private static final String ARABIC_SEPARATOR = "، ";

	@Test
	public void displaysACharactInAListedLocale() {
		assertTrue(ReportLocaleHelper.isLocaleListed(GULF_LOCALES, FRENCH));
	}

	@Test
	public void hidesACharactInALocaleThatIsNotListed() {
		assertFalse(ReportLocaleHelper.isLocaleListed(GULF_LOCALES, EGYPTIAN_ARABIC));
	}

	@Test
	public void displaysACharactInGenericArabicWhenSaudiArabicIsListed() {
		assertTrue(ReportLocaleHelper.isLocaleListed(GULF_LOCALES, GENERIC_ARABIC));
	}

	@Test
	public void hidesACharactInGenericArabicWhenOnlyAnotherArabicCountryIsListed() {
		assertFalse(ReportLocaleHelper.isLocaleListed(List.of("ar_EG", "ar_MA"), GENERIC_ARABIC));
	}

	@Test
	public void displaysACharactInGenericArabicWhenGenericArabicIsListed() {
		assertTrue(ReportLocaleHelper.isLocaleListed(List.of("ar"), GENERIC_ARABIC));
	}

	@Test
	public void keepsTheExactMatchForOtherLanguagesWithoutCountry() {
		assertFalse(ReportLocaleHelper.isLocaleListed(List.of("fr_CA"), FRENCH));
		assertFalse(ReportLocaleHelper.isLocaleListed(List.of("fr"), CANADIAN_FRENCH));
	}

	@Test
	public void readsALocalePrecededByAByteOrderMark() {
		assertTrue(ReportLocaleHelper.isLocaleListed(List.of("fr", "﻿ar_SA"), Locale.of("ar", "SA")));
	}

	@Test
	public void separatesNamesWithTheArabicCommaInArabic() {
		assertEquals(ARABIC_SEPARATOR, ReportLocaleHelper.getListSeparator(GENERIC_ARABIC));
		assertEquals(ARABIC_SEPARATOR, ReportLocaleHelper.getListSeparator(EGYPTIAN_ARABIC));
	}

	@Test
	public void separatesNamesWithTheLatinCommaInOtherLanguages() {
		assertEquals(LATIN_SEPARATOR, ReportLocaleHelper.getListSeparator(FRENCH));
		assertEquals(LATIN_SEPARATOR, ReportLocaleHelper.getListSeparator(null));
	}
}
