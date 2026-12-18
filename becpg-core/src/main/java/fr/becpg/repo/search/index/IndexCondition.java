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
package fr.becpg.repo.search.index;

import java.util.List;

/**
 * A condition on the OpenSearch index that the AFTS language cannot express: a term set on an association or closure
 * field, a range, a missing field, a nested data list line, or an alternative or a conjunction of such conditions.
 *
 * <p>Field names are the encoded index names of {@link IndexContract}. Inside a {@link Nested} condition they are
 * relative to the line: {@link IndexQueryFactory} prefixes them with the nested path.</p>
 */
public sealed interface IndexCondition permits IndexCondition.Terms, IndexCondition.Range, IndexCondition.Missing, IndexCondition.Nested, IndexCondition.AnyOf,
        IndexCondition.AllOf {

    /**
     * The field holds at least one of the values.
     *
     * @param field the encoded field name
     * @param values the accepted values, at least one
     */
    record Terms(String field, List<String> values) implements IndexCondition {

        /**
         * Copies the values so that the condition cannot change afterwards.
         *
         * @param field the encoded field name
         * @param values the accepted values, at least one
         */
        public Terms {
            values = List.copyOf(values);
        }
    }

    /**
     * The field lies between two inclusive bounds; a missing bound leaves that side open.
     *
     * @param field the encoded field name
     * @param from the lower bound, or {@code null}
     * @param to the upper bound, or {@code null}
     */
    record Range(String field, String from, String to) implements IndexCondition {
    }

    /**
     * One line of a nested data list matches every condition at once.
     *
     * @param path the nested path, for instance {@code dl_ingList}
     * @param conditions the conditions on the same line, with fields relative to the line
     */
    /**
     * A field without any value.
     *
     * @param field the field
     */
    record Missing(String field) implements IndexCondition {
    }

    record Nested(String path, List<IndexCondition> conditions) implements IndexCondition {

        /**
         * Copies the conditions so that the condition cannot change afterwards.
         *
         * @param path the nested path
         * @param conditions the conditions on the same line
         */
        public Nested {
            conditions = List.copyOf(conditions);
        }
    }

    /**
     * At least one of the conditions holds.
     *
     * @param conditions the alternatives
     */
    record AnyOf(List<IndexCondition> conditions) implements IndexCondition {

        /**
         * Copies the alternatives so that the condition cannot change afterwards.
         *
         * @param conditions the alternatives
         */
        public AnyOf {
            conditions = List.copyOf(conditions);
        }
    }

    /**
     * Builds a {@link Terms} condition.
     *
     * @param field the encoded field name
     * @param values the accepted values
     * @return the condition
     */
    /**
     * Every condition at once.
     *
     * @param conditions the conditions
     */
    record AllOf(List<IndexCondition> conditions) implements IndexCondition {

        public AllOf {
            conditions = List.copyOf(conditions);
        }
    }

    static IndexCondition terms(String field, List<String> values) {
        return new Terms(field, values);
    }

    /**
     * Builds a {@link Range} condition.
     *
     * @param field the encoded field name
     * @param from the lower bound, or {@code null}
     * @param to the upper bound, or {@code null}
     * @return the condition
     */
    static IndexCondition range(String field, String from, String to) {
        return new Range(field, from, to);
    }

    /**
     * Builds a {@link Nested} condition.
     *
     * @param path the nested path
     * @param conditions the conditions on the same line
     * @return the condition
     */
    static IndexCondition nested(String path, List<IndexCondition> conditions) {
        return new Nested(path, conditions);
    }

    /**
     * Builds an {@link AnyOf} condition.
     *
     * @param conditions the alternatives
     * @return the condition
     */
    static IndexCondition anyOf(List<IndexCondition> conditions) {
        return new AnyOf(conditions);
    }

    static IndexCondition missing(String field) {
        return new Missing(field);
    }

    static IndexCondition allOf(List<IndexCondition> conditions) {
        return new AllOf(conditions);
    }
}
