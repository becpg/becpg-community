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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The aspects vectorised on an instance: a pack chosen by business ({@code food}, {@code cosmetic}), then the aspects of
 * the instance, which replace the pack aspects of the same name or add to them, minus the disabled ones. Read from the
 * {@code embedding} object of the configuration of the {@code becpg-ai} publication channel:
 *
 * <pre>
 * "embedding": { "pack": "cosmetic", "locales": ["fr", "en"], "maxTextLength": 2000, "minFacts": 1,
 *                "nameFields": ["cm:name", "cm:title"],
 *                "aspects": [ { "name": "sensory", "types": ["bcpg:finishedProduct"],
 *                               "lists": [ { "list": "bcpg:organoList", "fields": ["bcpg:organoListOrgano", "bcpg:organoListValue"] } ] } ],
 *                "disabledAspects": ["claims"] }
 * </pre>
 *
 * @param locales the locales the texts are written in, one text per locale joined when they differ
 * @param maxTextLength the maximum number of characters of an aspect text
 * @param aspects the aspects, in order
 * @param version a fingerprint of the configuration, pack included
 * @param minFacts the minimum number of values, besides the name fields, an entity needs to be vectorised: a sheet that
 *            holds little more than its name gets a generic vector, close to any query, that floods the k-NN rankings
 * @param nameFields the fields that only name the entity, not counted as facts
 */
public record EmbeddingAspectConfig(List<Locale> locales, int maxTextLength, List<EmbeddingAspect> aspects, String version, int minFacts,
		List<String> nameFields) {

	/** Pack used when the channel names none. */
	public static final String DEFAULT_PACK = "food";

	/** Pack name that starts from no aspect. */
	public static final String NO_PACK = "none";

	private static final int DEFAULT_MAX_TEXT_LENGTH = 2000;

	private static final int DEFAULT_MIN_FACTS = 1;

	private static final List<String> DEFAULT_NAME_FIELDS = List.of("cm:name", "cm:title");

	/**
	 * @param embedding the {@code embedding} object of the channel configuration, {@code null} for the defaults
	 * @param packs reads a pack by name ({@code {"aspects": [...]}}), {@code null} when unknown
	 * @param defaultLocale the locale used when the configuration names none
	 * @return the configuration
	 * @throws IllegalArgumentException when the pack is unknown or an aspect malformed
	 */
	public static EmbeddingAspectConfig of(JSONObject embedding, Function<String, JSONObject> packs, Locale defaultLocale) {
		JSONObject json = embedding == null ? new JSONObject() : embedding;
		String packName = json.optString("pack", DEFAULT_PACK);
		Map<String, EmbeddingAspect> aspects = new LinkedHashMap<>();
		StringBuilder fingerprint = new StringBuilder(canonicalJson(json));
		if (!NO_PACK.equals(packName)) {
			JSONObject pack = packs.apply(packName);
			if (pack == null) {
				throw new IllegalArgumentException("Unknown embedding aspect pack " + packName);
			}
			fingerprint.append(canonicalJson(pack));
			addAll(aspects, pack.optJSONArray("aspects"));
		}
		addAll(aspects, json.optJSONArray("aspects"));
		JSONArray disabled = json.optJSONArray("disabledAspects");
		if (disabled != null) {
			for (int i = 0; i < disabled.length(); i++) {
				aspects.remove(disabled.optString(i));
			}
		}
		List<Locale> locales = new ArrayList<>();
		JSONArray localesJson = json.optJSONArray("locales");
		if (localesJson != null) {
			for (int i = 0; i < localesJson.length(); i++) {
				locales.add(Locale.forLanguageTag(localesJson.getString(i)));
			}
		}
		if (locales.isEmpty()) {
			locales.add(defaultLocale);
		}
		int maxTextLength = Math.max(1, json.optInt("maxTextLength", DEFAULT_MAX_TEXT_LENGTH));
		return new EmbeddingAspectConfig(List.copyOf(locales), maxTextLength,
				List.copyOf(aspects.values()), sha256(fingerprint.toString()), json.optInt("minFacts", DEFAULT_MIN_FACTS), nameFields(json));
	}

	private static String canonicalJson(Object value) {
		if (value instanceof JSONObject object) {
			List<String> keys = new ArrayList<>(object.keySet());
			Collections.sort(keys);
			StringBuilder out = new StringBuilder("{");
			for (int i = 0; i < keys.size(); i++) {
				if (i > 0) {
					out.append(',');
				}
				String key = keys.get(i);
				out.append(JSONObject.quote(key)).append(':').append(canonicalJson(object.opt(key)));
			}
			return out.append('}').toString();
		}
		if (value instanceof JSONArray array) {
			StringBuilder out = new StringBuilder("[");
			for (int i = 0; i < array.length(); i++) {
				if (i > 0) {
					out.append(',');
				}
				out.append(canonicalJson(array.opt(i)));
			}
			return out.append(']').toString();
		}
		if (value instanceof String text) {
			return JSONObject.quote(text);
		}
		return String.valueOf(value);
	}

	private static List<String> nameFields(JSONObject json) {
		JSONArray array = json.optJSONArray("nameFields");
		if (array == null) {
			return DEFAULT_NAME_FIELDS;
		}
		List<String> names = new ArrayList<>();
		for (int i = 0; i < array.length(); i++) {
			names.add(array.getString(i));
		}
		return List.copyOf(names);
	}

	private static void addAll(Map<String, EmbeddingAspect> aspects, JSONArray array) {
		if (array != null) {
			for (int i = 0; i < array.length(); i++) {
				EmbeddingAspect aspect = EmbeddingAspect.fromJson(array.getJSONObject(i));
				aspects.put(aspect.name(), aspect);
			}
		}
	}

	private static String sha256(String text) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)))
					.substring(0, 16);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
