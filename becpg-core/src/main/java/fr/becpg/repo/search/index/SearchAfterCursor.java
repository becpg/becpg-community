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

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.opensearch.client.opensearch._types.FieldValue;

/**
 * The position of a search_after page, handed to the caller as an opaque token: the number of the page it starts and
 * the sort values of the last hit of the previous page.
 *
 * <p>The token is the URL-safe Base64 of {@code {"page": n, "after": [...]}}; it carries no node data, only the sort
 * values (score, sort fields and node database id) of one hit, and a forged token can only move the page start.</p>
 *
 * <p>The sort values keep their JSON type: OpenSearch gives a date sort value as epoch milliseconds and parses a string
 * search_after value with the date format of the field, so a number sent back as a string fails the whole search.</p>
 *
 * @param page the number of the page the cursor starts, from 2
 * @param sortValues the sort values of the last hit of the previous page
 */
public record SearchAfterCursor(int page, List<FieldValue> sortValues) {

    private static final Log logger = LogFactory.getLog(SearchAfterCursor.class);

    private static final String PAGE = "page";

    private static final String AFTER = "after";

    /**
     * Copies the sort values so that the cursor cannot change afterwards.
     *
     * @param page the number of the page the cursor starts
     * @param sortValues the sort values of the last hit of the previous page
     */
    public SearchAfterCursor {
        sortValues = List.copyOf(sortValues);
    }

    /**
     * Writes the cursor as a token.
     *
     * @return the URL-safe token
     */
    public String encode() {
        JSONArray after = new JSONArray();
        for (FieldValue sortValue : sortValues) {
            after.put(sortValue.isNull() ? JSONObject.NULL : sortValue._get());
        }
        JSONObject json = new JSONObject();
        json.put(PAGE, page);
        json.put(AFTER, after);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.toString().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Reads a token written by {@link #encode()}.
     *
     * @param token the token, may be {@code null}
     * @return the cursor, empty when the token is blank or not a cursor
     */
    public static Optional<SearchAfterCursor> decode(String token) {
        if ((token == null) || token.isBlank()) {
            return Optional.empty();
        }
        try {
            JSONObject json = new JSONObject(new String(Base64.getUrlDecoder().decode(token.trim()), StandardCharsets.UTF_8));
            return Optional.of(new SearchAfterCursor(json.getInt(PAGE), toFieldValues(json.getJSONArray(AFTER))));
        } catch (IllegalArgumentException | JSONException e) {
            if (logger.isDebugEnabled()) {
                logger.debug("Ignoring an unreadable page cursor: " + e.getMessage());
            }
            return Optional.empty();
        }
    }

    private static List<FieldValue> toFieldValues(JSONArray array) {
        List<FieldValue> values = new ArrayList<>(array.length());
        for (int i = 0; i < array.length(); i++) {
            values.add(toFieldValue(array.get(i)));
        }
        return values;
    }

    /**
     * Reads one sort value with its JSON type.
     *
     * @param value a value of the JSON array
     * @return the field value
     */
    static FieldValue toFieldValue(Object value) {
        return switch (value) {
        case Integer number -> FieldValue.of(number.longValue());
        case Long number -> FieldValue.of(number);
        case BigInteger number -> FieldValue.of(number.longValue());
        case Number number -> FieldValue.of(number.doubleValue());
        case Boolean bool -> FieldValue.of(bool);
        case String text -> FieldValue.of(text);
        default -> JSONObject.NULL.equals(value) ? FieldValue.NULL : FieldValue.of(value.toString());
        };
    }
}
