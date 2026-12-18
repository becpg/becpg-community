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

/**
 * A warning raised while a search was compiled or run, telling the caller that the results may not be what the
 * criteria ask for. It is carried by the {@link BeCPGQueryBuilder} that ran the search and written in the JSON
 * responses with {@link SearchWarningJson}.
 *
 * @param code what happened
 * @param field the field the warning is about: its prefixed name and its title in the current locale
 * @param criteria the titles of the criteria involved, comma separated, empty when none
 * @param limit the limit that was reached, 0 when the warning is not about a limit
 */
public record SearchWarning(Code code, Label field, String criteria, int limit) {

	/**
	 * The kinds of warnings.
	 */
	public enum Code {
		/** More targets of an association matched {@code nested_*} criteria than the lookup keeps: results are incomplete. */
		NESTED_TARGETS_TRUNCATED
	}

	/**
	 * A dictionary name and its title.
	 *
	 * @param name the prefixed name
	 * @param title the title in the current locale, the name when there is none
	 */
	public record Label(String name, String title) {
	}

	/**
	 * Creates the warning of an association lookup that kept only the first targets matching the criteria.
	 *
	 * @param association the association whose targets were searched
	 * @param criteria the titles of the criteria on the targets
	 * @param limit the number of targets kept
	 * @return the warning
	 */
	public static SearchWarning nestedTargetsTruncated(Label association, String criteria, int limit) {
		return new SearchWarning(Code.NESTED_TARGETS_TRUNCATED, association, criteria, limit);
	}
}
