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

/**
 * Reads the regulatory tolerances of a declared nutrient value (#38976).
 *
 * The rounded value of a nutrient line holds, per regulation, the declared value and its
 * tolerances. Their historical keys are swapped: "tu" holds the minimum tolerated value, "tl" the
 * maximum. A regulation may bound both sides (EU), one side (Canada) or none.
 */
beCPG.util.NutrientTolerance = {

    /** Both sides are bounded. */
    RANGE: "range",

    /** Only the minimum is bounded. */
    MIN: "min",

    /** Only the maximum is bounded. */
    MAX: "max",

    /** Between a bound and the declared value: a "<" kept with its figures by narrow no-break spaces. */
    BOUND_SEPARATOR: "&#8239;&lt;&#8239;",

    /**
     * Reads the tolerances of a regulation. A minimum of 0 bounds nothing and is left out.
     *
     * @param jsonData the parsed rounded value of the line
     * @param regulationKey the regulation, "EU", "CA"
     * @return {min, max}, the unbounded side being null; null when the regulation has no tolerance
     */
    read: function NutrientTolerance_read(jsonData, regulationKey) {
        var min = this.readValue(jsonData, "tu", regulationKey);
        var max = this.readValue(jsonData, "tl", regulationKey);
        if (min !== null && min <= 0) {
            min = null;
        }
        return (min === null && max === null) ? null : { min: min, max: max };
    },

    /**
     * Tells which sides of the tolerances are bounded.
     *
     * @param tolerances tolerances read by read()
     * @return RANGE, MIN or MAX
     */
    kind: function NutrientTolerance_kind(tolerances) {
        if (tolerances.min !== null && tolerances.max !== null) {
            return this.RANGE;
        }
        return tolerances.min !== null ? this.MIN : this.MAX;
    },

    /**
     * Writes the declared value between its tolerances on one line, "36,6 < 44,6 < 52,6": the
     * bounds in red, the value in green, the unbounded side left out ("44,6 < 52,6").
     *
     * @param tolerances tolerances read by read(), or null
     * @param valueHtml the declared value, already formatted
     * @param formatBound function writing a bound as text
     * @return the HTML of the line
     */
    renderBounded: function NutrientTolerance_renderBounded(tolerances, valueHtml, formatBound) {
        var html = '<span class="green">' + valueHtml + '</span>';
        if (tolerances === null) {
            return html;
        }
        if (tolerances.min !== null) {
            html = '<span class="red">' + formatBound(tolerances.min) + '</span>' + this.BOUND_SEPARATOR + html;
        }
        if (tolerances.max !== null) {
            html += this.BOUND_SEPARATOR + '<span class="red">' + formatBound(tolerances.max) + '</span>';
        }
        return html;
    },

    /**
     * Reads one value of a regulation, null when there is none. A value of 0 is a real one.
     */
    readValue: function NutrientTolerance_readValue(jsonData, valueKey, regulationKey) {
        var values = jsonData[valueKey];
        if (values && values[regulationKey] !== undefined && values[regulationKey] !== null) {
            return values[regulationKey];
        }
        return null;
    }
};
