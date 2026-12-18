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

/**
 * The theme settings that apply to one page: the global theme of the application, the theme of the site
 * the page belongs to, and the theme the user chose, each possibly empty.
 *
 * @param globalTheme the theme chosen in Admin Tools &gt; Application
 * @param globalForced whether the administrator imposed the global theme on every user
 * @param siteTheme the theme chosen in Customize Site, empty outside a site
 * @param siteForced whether the site manager imposed the site theme on the members
 * @param userTheme the theme the user chose in the profile
 */
public record ThemeSettings(String globalTheme, boolean globalForced, String siteTheme, boolean siteForced, String userTheme) {
}
