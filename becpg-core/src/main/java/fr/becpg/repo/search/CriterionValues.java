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
import java.util.List;
import java.util.regex.Pattern;

/**
 * The values of an advanced search criterion picked several times, such as two values of one facet, which the search
 * combines with OR.
 *
 * <p>The criteria travel as a map of strings, so the values of a JSON array criterion are joined with
 * {@link #SEPARATOR}, a control character no form can type, rather than with the comma that a text value may hold. The
 * criteria that already read comma separated node references (associations, categories, tags) get them through
 * {@link #toCommaSeparated(String)}.</p>
 */
public final class CriterionValues {

    /** Joins the values of one criterion: the ASCII unit separator. */
    public static final String SEPARATOR = "\u001F";

    private static final String COMMA = ",";

    private CriterionValues() {
    }

    /**
     * Joins the values of a criterion, leaving out the blank ones.
     *
     * @param values the values
     * @return the criterion value, empty when no value is left
     */
    public static String join(List<String> values) {
        List<String> kept = new ArrayList<>(values.size());
        for (String value : values) {
            if ((value != null) && !value.isBlank()) {
                kept.add(value);
            }
        }
        return String.join(SEPARATOR, kept);
    }

    /**
     * Tells whether a criterion value holds several values.
     *
     * @param criterionValue the criterion value, may be {@code null}
     * @return {@code true} when it holds more than one value
     */
    public static boolean isMultiple(String criterionValue) {
        return (criterionValue != null) && criterionValue.contains(SEPARATOR);
    }

    /**
     * Splits a criterion value into its values.
     *
     * @param criterionValue the criterion value, may be {@code null}
     * @return the non blank values, a single one for a plain value
     */
    public static List<String> split(String criterionValue) {
        List<String> values = new ArrayList<>();
        if (criterionValue == null) {
            return values;
        }
        for (String value : criterionValue.split(Pattern.quote(SEPARATOR))) {
            if (!value.isBlank()) {
                values.add(value);
            }
        }
        return values;
    }

    /**
     * Gives the values as one comma separated value, for the criteria reading node references that way.
     *
     * @param criterionValue the criterion value
     * @return the values separated by commas
     */
    public static String toCommaSeparated(String criterionValue) {
        return String.join(COMMA, split(criterionValue));
    }
}
