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
 * Light or dark rendering of a theme, as the user chose it. {@link #SYSTEM} follows the setting of the
 * operating system through the <code>prefers-color-scheme</code> media query.
 */
public enum ColorScheme {

	LIGHT("light"), DARK("dark"), SYSTEM("system");

	private final String attributeValue;

	ColorScheme(String attributeValue) {
		this.attributeValue = attributeValue;
	}

	/**
	 * Returns the value written in the <code>data-bc-color-scheme</code> attribute of the page.
	 *
	 * @return the attribute value
	 */
	public String attributeValue() {
		return attributeValue;
	}

	/**
	 * Reads a stored preference, light when it is missing or unknown.
	 *
	 * @param value the stored value
	 * @return the color scheme
	 */
	public static ColorScheme fromPreference(String value) {
		for (ColorScheme scheme : values()) {
			if (scheme.attributeValue.equals(value)) {
				return scheme;
			}
		}
		return LIGHT;
	}
}
