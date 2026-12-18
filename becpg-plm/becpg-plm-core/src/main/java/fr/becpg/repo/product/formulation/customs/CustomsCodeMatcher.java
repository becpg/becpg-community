/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.customs;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Tells whether a customs code (HS / CN) falls under a list of code prefixes, such as the headings
 * of an annex of a regulation ({@code 1806}, {@code 0102 21}, {@code 4401}).
 *
 * <p>Codes and prefixes are compared on their digits only, so {@code 1806.20.10}, {@code 1806 20 10}
 * and {@code 18062010} are the same code. A prefix without any digit is ignored.</p>
 *
 * @author matthieu
 */
public final class CustomsCodeMatcher {

	private final List<String> prefixes;

	/**
	 * Creates a matcher for a list of code prefixes.
	 *
	 * @param prefixes the code prefixes, as written in the regulation; may be {@code null}
	 */
	public CustomsCodeMatcher(Collection<String> prefixes) {
		this.prefixes = new ArrayList<>();
		if (prefixes != null) {
			for (String prefix : prefixes) {
				String digits = digitsOf(prefix);
				if (!digits.isEmpty()) {
					this.prefixes.add(digits);
				}
			}
		}
	}

	/**
	 * Whether the matcher holds at least one usable prefix.
	 *
	 * @return {@code true} when no prefix has any digit
	 */
	public boolean isEmpty() {
		return prefixes.isEmpty();
	}

	/**
	 * Whether one of the codes starts with one of the prefixes.
	 *
	 * @param codes the customs codes of a product; may be {@code null}
	 * @return {@code true} when at least one code falls under a prefix
	 */
	public boolean matchesAny(Collection<String> codes) {
		if (codes == null) {
			return false;
		}
		for (String code : codes) {
			if (matches(code)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Whether a code starts with one of the prefixes.
	 *
	 * @param code a customs code; may be {@code null}
	 * @return {@code true} when the code falls under a prefix
	 */
	public boolean matches(String code) {
		String digits = digitsOf(code);
		if (digits.isEmpty()) {
			return false;
		}
		for (String prefix : prefixes) {
			if (digits.startsWith(prefix)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Keeps the digits of a code, dropping spaces, dots and any other character.
	 *
	 * @param code a customs code or prefix; may be {@code null}
	 * @return its digits, empty when it has none
	 */
	static String digitsOf(String code) {
		if (code == null) {
			return "";
		}
		StringBuilder digits = new StringBuilder(code.length());
		for (char character : code.toCharArray()) {
			if (Character.isDigit(character)) {
				digits.append(character);
			}
		}
		return digits.toString();
	}
}
