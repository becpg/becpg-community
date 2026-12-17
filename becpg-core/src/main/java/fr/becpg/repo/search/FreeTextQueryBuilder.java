/*******************************************************************************
 * Copyright (C) 2010-2026 beCPG.
 *
 * This file is part of beCPG
 *
 * beCPG is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * beCPG is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License along with beCPG. If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.repo.search;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import fr.becpg.repo.helper.BeCPGQueryHelper;

/**
 * Turns a text typed by a user into an Alfresco full-text query, so that the text is searched and never read as query
 * syntax.
 * <p>
 * The words of the text are searched on the fields of the search template: every word must be found, a word of two
 * characters or more being also searched as the start of a word. Punctuation separates words, and "AND", "OR" or
 * "NOT" are searched as words. The whole text is also searched on the code fields, which the index keeps as they were
 * typed (keyword fields): as typed, upper-cased and lower-cased, as the start of the code, and, for a number, with or
 * without its leading zeros. A code holding punctuation, such as ".831" or "77-92-9", is thus found as a whole.
 * <p>
 * The class holds no state and is safe for concurrent use.
 */
public final class FreeTextQueryBuilder {

	/** Anything but a letter or a digit separates two words of a typed text. */
	private static final Pattern NON_WORD_CHARACTERS = Pattern.compile("[^\\p{L}\\p{N}]+");

	/** A code made of digits only, possibly padded with zeros. */
	private static final Pattern DIGITS = Pattern.compile("\\p{N}+");

	/** Leading zeros of a numeric code. */
	private static final Pattern LEADING_ZEROS = Pattern.compile("^0+");

	/** Blanks inside a typed text. */
	private static final Pattern BLANKS = Pattern.compile("[\\s\\p{Z}]");

	/** The fields of a search template, such as <code>%(cm:name bcpg:erpCode)</code>. */
	private static final Pattern TEMPLATE_SYNTAX = Pattern.compile("^%\\(|\\)$");

	/** Characters of the full-text syntax, or a leading inclusion or exclusion sign. */
	private static final Pattern FULL_TEXT_SYNTAX = Pattern.compile("[:\"()\\[\\]{}*?~^=|]|(^|\\s)[+\\-!]");

	/** Operators a user writes in capitals to combine words on the search page. */
	private static final Set<String> UPPER_CASE_OPERATORS = Set.of("AND", "OR", "NOT");

	/** Words the full-text grammar reads as operators, whatever their case. */
	private static final Set<String> OPERATOR_WORDS = Set.of("and", "or", "not", "to");

	private static final String WILDCARD = "*";
	private static final String ZERO_PADDING = "0*";
	private static final String AND = " AND ";
	private static final String OR = " OR ";
	private static final String QUOTE = "\"";
	private static final String FIELD_PREFIX = "@";
	private static final String FIELD_SEPARATOR = ":";
	private static final String ESCAPE = "\\";

	/** Shortest word searched as the start of a word: a single letter would match too many words. */
	private static final int MIN_PREFIX_LENGTH = 2;

	private FreeTextQueryBuilder() {
	}

	/**
	 * Builds the query of a suggestion search: every typed word, or the whole text on the code fields.
	 *
	 * @param typedText the text typed by the user
	 * @param codeFields the prefixed names of the keyword fields searched as codes, possibly empty
	 * @return the full-text query, empty when the text has nothing to search
	 */
	public static String suggestionQuery(String typedText, List<String> codeFields) {
		String wordsQuery = wordsQuery(typedText);
		String codeQuery = codeQuery(typedText, codeFields);
		if (wordsQuery.isEmpty() || codeQuery.isEmpty()) {
			return wordsQuery + codeQuery;
		}
		return group(wordsQuery) + OR + group(codeQuery);
	}

	/**
	 * Builds the query finding every typed word on the fields of the search template, AND being put between words.
	 *
	 * @param typedText the text typed by the user
	 * @return the full-text query, empty when the text holds no word
	 */
	public static String wordsQuery(String typedText) {
		List<String> wordQueries = new ArrayList<>();
		for (String word : splitWords(typedText)) {
			wordQueries.add(wordQuery(word));
		}
		return String.join(AND, wordQueries);
	}

	/**
	 * Builds the query finding the whole typed text on the code fields, whatever its case and its leading zeros.
	 *
	 * @param typedText the text typed by the user
	 * @param codeFields the prefixed names of the keyword fields searched as codes, possibly empty
	 * @return the full-text query, empty when there is no code field or the text holds a blank
	 */
	public static String codeQuery(String typedText, List<String> codeFields) {
		String code = typedText == null ? "" : typedText.trim();
		if (code.isEmpty() || codeFields.isEmpty() || BLANKS.matcher(code).find() || WILDCARD.equals(code)) {
			return "";
		}
		List<String> fieldQueries = new ArrayList<>();
		for (String codeField : codeFields) {
			for (String codePattern : codePatterns(code)) {
				fieldQueries.add(FIELD_PREFIX + escape(codeField) + FIELD_SEPARATOR + codePattern);
			}
		}
		return String.join(OR, fieldQueries);
	}

	/**
	 * Builds the query of the text of the search page: the text as the user wrote it, possibly with the full-text
	 * syntax, and, when it is a plain single word, the same text searched as a code. A text the full-text grammar
	 * cannot read is searched word by word.
	 *
	 * @param term the text of the search page
	 * @param codeFields the prefixed names of the keyword fields searched as codes, possibly empty
	 * @return the full-text query
	 */
	public static String searchTermQuery(String term, List<String> codeFields) {
		String textQuery = BeCPGQueryHelper.isValidFTSQuery(term) ? term : wordsQuery(term);
		String codeQuery = isPlainText(term) ? codeQuery(term, codeFields) : "";
		if (codeQuery.isEmpty()) {
			return textQuery.isEmpty() ? term : textQuery;
		}
		if (textQuery.isEmpty()) {
			return codeQuery;
		}
		return group(textQuery) + OR + group(codeQuery);
	}

	/**
	 * Tells whether a text holds no full-text syntax: no field, quote, group, wildcard, fuzziness, boost, range,
	 * operator word or prefix.
	 *
	 * @param term the text
	 * @return true when the text is plain text
	 */
	static boolean isPlainText(String term) {
		if ((term == null) || FULL_TEXT_SYNTAX.matcher(term).find()) {
			return false;
		}
		for (String word : BLANKS.split(term.trim())) {
			if (UPPER_CASE_OPERATORS.contains(word)) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Gives the patterns a code is searched with: its start as typed, upper-cased and lower-cased, and for a number,
	 * the same number padded with zeros and the number without its own leading zeros.
	 *
	 * @param code the typed code, without blank
	 * @return the escaped patterns, without duplicate
	 */
	static List<String> codePatterns(String code) {
		Set<String> patterns = new LinkedHashSet<>();
		patterns.add(escape(code) + WILDCARD);
		patterns.add(escape(code.toUpperCase(Locale.ROOT)) + WILDCARD);
		patterns.add(escape(code.toLowerCase(Locale.ROOT)) + WILDCARD);
		if (DIGITS.matcher(code).matches()) {
			String unpadded = LEADING_ZEROS.matcher(code).replaceFirst("");
			if (!unpadded.isEmpty()) {
				patterns.add(ZERO_PADDING + unpadded);
				patterns.add(unpadded + WILDCARD);
			}
		}
		return new ArrayList<>(patterns);
	}

	/**
	 * Lists the fields of a search template.
	 *
	 * @param searchTemplate the template, such as <code>%(cm:name bcpg:erpCode)</code>, possibly null
	 * @return the prefixed field names, in their order
	 */
	public static List<String> templateFields(String searchTemplate) {
		List<String> fields = new ArrayList<>();
		if (searchTemplate != null) {
			for (String field : TEMPLATE_SYNTAX.matcher(searchTemplate.trim()).replaceAll("").trim().split("\\s+")) {
				if (!field.isBlank()) {
					fields.add(field);
				}
			}
		}
		return fields;
	}

	/**
	 * Builds a search template from its fields.
	 *
	 * @param fields the prefixed field names
	 * @return the template, such as <code>%(cm:name bcpg:erpCode)</code>
	 */
	public static String toTemplate(Iterable<String> fields) {
		return "%(" + String.join(" ", fields) + ")";
	}

	/**
	 * Escapes every character of a term that is neither a letter nor a digit, so that the full-text grammar reads it
	 * as a character of the term.
	 *
	 * @param term the term
	 * @return the escaped term
	 */
	static String escape(String term) {
		StringBuilder escaped = new StringBuilder(term.length() * 2);
		term.codePoints().forEach(codePoint -> {
			if (!Character.isLetterOrDigit(codePoint)) {
				escaped.append(ESCAPE);
			}
			escaped.appendCodePoint(codePoint);
		});
		return escaped.toString();
	}

	private static List<String> splitWords(String typedText) {
		List<String> words = new ArrayList<>();
		if (typedText != null) {
			for (String word : NON_WORD_CHARACTERS.split(typedText.trim())) {
				if (!word.isEmpty()) {
					words.add(word);
				}
			}
		}
		return words;
	}

	/**
	 * Builds the query of one word: the word itself and, from two characters, the words it starts. An operator word
	 * is quoted, to be searched as a word.
	 *
	 * @param word a word made of letters and digits
	 * @return the query of the word
	 */
	private static String wordQuery(String word) {
		if (OPERATOR_WORDS.contains(word.toLowerCase(Locale.ROOT))) {
			return QUOTE + word + QUOTE;
		}
		if (word.codePointCount(0, word.length()) < MIN_PREFIX_LENGTH) {
			return word;
		}
		return group(word + WILDCARD + OR + word);
	}

	private static String group(String query) {
		return "(" + query + ")";
	}
}
