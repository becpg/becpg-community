/*******************************************************************************
 *  Copyright (C) 2010-2026 beCPG.
 *
 *  This file is part of beCPG
 *
 *  beCPG is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU Lesser General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  beCPG is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU Lesser General Public License for more details.
 *
 *  You should have received a copy of the GNU Lesser General Public License along with beCPG.
 *   If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.web.theme;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * Chooses the theme of a page, from the strongest setting to the weakest:
 * <ol>
 * <li>the global theme, when the administrator imposed it;</li>
 * <li>the site theme, when the site manager imposed it; a site that follows the application theme then
 * imposes the application theme on its members;</li>
 * <li>the theme the user chose;</li>
 * <li>the site theme;</li>
 * <li>the global theme.</li>
 * </ol>
 * A theme that is not installed (renamed, removed) is skipped and the next setting applies.
 * Stateless and thread-safe.
 */
public final class ThemeResolver {

	private final Predicate<String> installedTheme;

	/**
	 * Creates a resolver.
	 *
	 * @param installedTheme tells whether a theme id names an installed theme
	 */
	public ThemeResolver(Predicate<String> installedTheme) {
		this.installedTheme = installedTheme;
	}

	/**
	 * Chooses the theme of a page.
	 *
	 * @param settings the theme settings that apply to the page
	 * @return the id of the theme to apply, empty when no setting names an installed theme
	 */
	public Optional<String> resolve(ThemeSettings settings) {
		if (settings.globalForced() && isInstalled(settings.globalTheme())) {
			return Optional.of(settings.globalTheme());
		}
		if (settings.siteForced()) {
			Optional<String> siteTheme = firstInstalled(settings.siteTheme(), settings.globalTheme());
			if (siteTheme.isPresent()) {
				return siteTheme;
			}
		}
		return firstInstalled(settings.userTheme(), settings.siteTheme(), settings.globalTheme());
	}

	private Optional<String> firstInstalled(String... themes) {
		for (String theme : themes) {
			if (isInstalled(theme)) {
				return Optional.of(theme);
			}
		}
		return Optional.empty();
	}

	private boolean isInstalled(String theme) {
		return (theme != null) && !theme.isBlank() && installedTheme.test(theme);
	}
}
