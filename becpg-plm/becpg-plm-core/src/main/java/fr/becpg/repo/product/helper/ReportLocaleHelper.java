package fr.becpg.repo.product.helper;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.helper.MLTextHelper;

/**
 * Locale rules shared by the product reports and the labeling: which characteristics a report
 * language displays, and how a list of names is separated in that language.
 *
 * <p>Generic Arabic ({@code ar} without a country) follows the Saudi Arabian regulation, as the
 * nutrient regulation does (GSO): a characteristic restricted to {@code ar_SA} is displayed in a
 * generic Arabic report.</p>
 *
 * <p>Stateless and thread-safe.</p>
 */
public final class ReportLocaleHelper {

	private static final String ARABIC_LANGUAGE = "ar";

	private static final Locale GENERIC_ARABIC = Locale.of(ARABIC_LANGUAGE);

	private static final Locale SAUDI_ARABIC = Locale.of(ARABIC_LANGUAGE, "SA");

	private static final String LATIN_COMMA = ",";

	private static final String ARABIC_COMMA = "،";

	private ReportLocaleHelper() {
	}

	/**
	 * Tells whether a report language is one of the report locales of a characteristic.
	 *
	 * @param reportLocales the report locales of the characteristic, as stored in {@code rep:reportLocales}
	 * @param locale the language of the report or of the label
	 * @return true if the locale is listed, generic Arabic being listed through {@code ar_SA}
	 */
	public static boolean isLocaleListed(List<String> reportLocales, Locale locale) {
		Set<Locale> locales = MLTextHelper.extractLocales(reportLocales);
		if (locales.contains(locale)) {
			return true;
		}
		return GENERIC_ARABIC.equals(locale) && locales.contains(SAUDI_ARABIC);
	}

	/**
	 * Returns the separator of a list of names (allergens...) in a report language.
	 *
	 * @param locale the language of the report
	 * @return {@link RepoConsts#LABEL_SEPARATOR}, with the Arabic comma for Arabic
	 */
	public static String getListSeparator(Locale locale) {
		if ((locale != null) && ARABIC_LANGUAGE.equals(locale.getLanguage())) {
			return RepoConsts.LABEL_SEPARATOR.replace(LATIN_COMMA, ARABIC_COMMA);
		}
		return RepoConsts.LABEL_SEPARATOR;
	}
}
