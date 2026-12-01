/*******************************************************************************
 * Copyright (C) 2010-2026 beCPG.
 *
 * This file is part of beCPG
 *
 * beCPG is free software: you can redistribute it and/or modify it under the
 * terms of the GNU Lesser General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option) any
 * later version.
 *
 * beCPG is distributed in the hope that it will be useful, but WITHOUT ANY
 * WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR
 * A PARTICULAR PURPOSE. See the GNU Lesser General Public License for more
 * details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with beCPG. If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/

/**
 * Reads the unit of a nutrient list line (#38976).
 *
 * The unit stored on a line carries the measure of the nutrient and the basis of the value,
 * "kcal/100g". The product grids show the basis once, in the column title, and only the measure in
 * the cells.
 */
beCPG.util.NutrientUnit = {

    /** What separates the measure from the basis, "kcal/100g". */
    BASIS_SEPARATOR: "/",

    /** A quantity followed by its unit, "/100g", "/2,2L". */
    QUANTIFIED_BASIS: /^(\/[0-9.,]+)\s*([^0-9.,\s].*)$/,

    /** Non-breaking space: the quantity of the basis never wraps away from its unit. */
    UNIT_SEPARATOR: " ",

    /**
     * Splits a unit into its measure and its basis.
     *
     * @param unit the unit of the line, "kcal/100g", "%" or null
     * @return {measure, basis}: "kcal" and "/100g"; the basis is "" when the unit has none
     */
    split: function NutrientUnit_split(unit) {
        if (unit == null) {
            return { measure: null, basis: "" };
        }
        var separator = unit.indexOf(this.BASIS_SEPARATOR);
        if (separator < 0) {
            return { measure: unit, basis: "" };
        }
        return { measure: unit.substring(0, separator), basis: unit.substring(separator) };
    },

    /**
     * Writes a basis for a column title, with a space between its quantity and its unit.
     *
     * @param basis the basis of the unit, "/100g"
     * @return the basis as read in a title, "/100 g"
     */
    formatBasis: function NutrientUnit_formatBasis(basis) {
        var match = this.QUANTIFIED_BASIS.exec(basis);
        return match != null ? match[1] + this.UNIT_SEPARATOR + match[2] : basis;
    }
};
