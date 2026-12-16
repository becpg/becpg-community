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
package fr.becpg.repo.search.embedding;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * One aspect of an entity turned into a vector: a named set of properties, associations and data list columns, for the
 * entity types it applies to. Names stay prefixed ({@code bcpg:ingList}); unknown names are skipped when the text is
 * built, so a pack written for every instance runs on an instance without some of its models.
 *
 * <p>JSON: {@code {"name", "types": [...], "fields": [...], "lists": [{"list", "fields": [...], "sort", "when": {...},
 * "max"}]}}. A field is a property or an association, or {@code assoc|property} for a property of the association target
 * (the function of an ingredient: {@code bcpg:ingListIng|bcpg:ingTypeV2}). {@code sort} names a numeric column, largest
 * first ({@code -} prefix optional). {@code when} keeps the rows whose columns have the given values, {@code "*"} standing for any non-empty value.</p>
 *
 * @param name the aspect name, as searched ({@code mode=semantic&aspects=...})
 * @param types the entity types, with their subtypes
 * @param fields the entity fields
 * @param lists the data lists
 */
public record EmbeddingAspect(String name, List<String> types, List<String> fields, List<ListSource> lists) {

	/**
	 * The rows of a data list read by an aspect.
	 *
	 * @param list the list item type ({@code bcpg:organoList})
	 * @param fields the columns, as for the entity fields
	 * @param sort the numeric column sorting the rows, largest first, or {@code null}
	 * @param when the column values a row must have, empty for every row
	 * @param max the maximum number of rows, 0 for no limit
	 */
	public record ListSource(String list, List<String> fields, String sort, java.util.Map<String, String> when, int max) {
	}

	/**
	 * @param json the aspect
	 * @return the aspect
	 * @throws IllegalArgumentException when the name is missing
	 */
	public static EmbeddingAspect fromJson(JSONObject json) {
		String name = json.optString("name", "").strip();
		if (name.isEmpty()) {
			throw new IllegalArgumentException("An embedding aspect needs a name: " + json);
		}
		List<ListSource> lists = new ArrayList<>();
		JSONArray listsJson = json.optJSONArray("lists");
		if (listsJson != null) {
			for (int i = 0; i < listsJson.length(); i++) {
				JSONObject list = listsJson.getJSONObject(i);
				java.util.Map<String, String> when = new java.util.LinkedHashMap<>();
				JSONObject whenJson = list.optJSONObject("when");
				if (whenJson != null) {
					for (String key : whenJson.keySet()) {
						when.put(key, String.valueOf(whenJson.get(key)));
					}
				}
				String sort = list.optString("sort", "").strip();
				lists.add(new ListSource(list.getString("list"), strings(list.optJSONArray("fields")),
						sort.isEmpty() ? null : sort.replaceFirst("^-", ""), when, list.optInt("max", 0)));
			}
		}
		return new EmbeddingAspect(name, strings(json.optJSONArray("types")), strings(json.optJSONArray("fields")), lists);
	}

	private static List<String> strings(JSONArray array) {
		List<String> values = new ArrayList<>();
		if (array != null) {
			for (int i = 0; i < array.length(); i++) {
				String value = array.optString(i, "").strip();
				if (!value.isEmpty()) {
					values.add(value);
				}
			}
		}
		return values;
	}
}
