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
package fr.becpg.repo.web.scripts.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.opensearch.client.opensearch._types.aggregations.Aggregate;
import org.opensearch.client.opensearch._types.aggregations.Aggregation;
import org.opensearch.client.opensearch._types.aggregations.Buckets;
import org.opensearch.client.opensearch._types.aggregations.FiltersAggregate;
import org.opensearch.client.opensearch._types.aggregations.FiltersBucket;
import org.opensearch.client.opensearch._types.aggregations.StringTermsAggregate;
import org.opensearch.client.opensearch._types.aggregations.StringTermsBucket;

import fr.becpg.model.BeCPGModel;

/**
 * Unit tests of {@link EntityAggregationTranslator}.
 */
public class EntityAggregationTranslatorTest {

    private static final String BCPG_PREFIX = "bcpg";
    private static final String CM_PREFIX = "cm";
    private static final QName DOC_STATE = QName.createQName(BeCPGModel.BECPG_URI, "documentState");
    private static final QName SUPPLIERS = QName.createQName(BeCPGModel.BECPG_URI, "suppliers");
    private static final QName CM_TO = QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, "to");

    private final DictionaryService dictionaryService = mock(DictionaryService.class);
    private final NamespaceService namespaceService = mock(NamespaceService.class);
    private final EntityAggregationTranslator translator = new EntityAggregationTranslator(dictionaryService, namespaceService);

    @Before
    public void setUp() {
        when(namespaceService.getNamespaceURI(BCPG_PREFIX)).thenReturn(BeCPGModel.BECPG_URI);
        when(namespaceService.getPrefixes(BeCPGModel.BECPG_URI)).thenReturn(List.of(BCPG_PREFIX));
        when(namespaceService.getNamespaceURI(CM_PREFIX)).thenReturn(NamespaceService.CONTENT_MODEL_1_0_URI);
        when(namespaceService.getPrefixes(NamespaceService.CONTENT_MODEL_1_0_URI)).thenReturn(List.of(CM_PREFIX));
        when(dictionaryService.getProperty(DOC_STATE)).thenReturn(mock(PropertyDefinition.class));
        when(dictionaryService.getProperty(CM_TO)).thenReturn(mock(PropertyDefinition.class));
        when(dictionaryService.getProperty(ContentModel.PROP_NAME)).thenReturn(mock(PropertyDefinition.class));
        when(dictionaryService.getAssociation(SUPPLIERS)).thenReturn(mock(AssociationDefinition.class));
    }

    @Test
    public void parsesTermsRangeWithSubAggAndAncestors() {
        JSONObject json = new JSONObject("""
                {
                  "state": { "terms": { "field": "bcpg:documentState", "size": 50 } },
                  "supplier": { "terms": { "field": "bcpg:suppliers", "size": 10 } },
                  "expiry": {
                    "range": {
                      "field": "cm:to",
                      "ranges": [
                        { "key": "expired", "to": "2026-12-16T10:00:00.000Z" },
                        { "key": "30", "from": "2026-12-16T10:00:00.000Z", "to": "2027-01-15T10:00:00.000Z" }
                      ]
                    },
                    "aggregations": {
                      "state": { "terms": { "field": "bcpg:documentState", "size": 25 } }
                    }
                  },
                  "bySupplier": {
                    "ancestors": {
                      "type": "bcpg:supplier",
                      "include": ["workspace://SpacesStore/s1", "workspace://SpacesStore/s2"],
                      "size": 100
                    }
                  }
                }
                """);

        Map<String, Aggregation> parsed = translator.parseAggregations(json);

        assertEquals(4, parsed.size());
        assertEquals("bcpg%3AdocumentState_untokenized", parsed.get("state").terms().field());
        assertEquals(Integer.valueOf(50), parsed.get("state").terms().size());
        assertEquals("bcpg%3Asuppliers", parsed.get("supplier").terms().field());
        assertTrue(parsed.get("expiry").filters().filters().isKeyed());
        assertEquals(2, parsed.get("expiry").filters().filters().keyed().size());
        assertEquals(1, parsed.get("expiry").aggregations().size());
        assertEquals("ANCESTOR", parsed.get("bySupplier").terms().field());
        assertEquals(List.of("workspace://SpacesStore/s1", "workspace://SpacesStore/s2"),
                parsed.get("bySupplier").terms().include().terms());
    }

    @Test
    public void rejectsUnknownFieldAndExcessiveNesting() {
        JSONObject unknown = new JSONObject("""
                { "bad": { "terms": { "field": "bcpg:doesNotExist" } } }
                """);
        assertThrows(IllegalArgumentException.class, () -> translator.parseAggregations(unknown));

        JSONObject tooDeep = new JSONObject("""
                { "a": { "terms": { "field": "cm:name" }, "aggregations": {
                    "b": { "terms": { "field": "cm:name" }, "aggregations": {
                      "c": { "terms": { "field": "cm:name" }, "aggregations": {
                        "d": { "terms": { "field": "cm:name" } }
                      }}
                    }}
                }}}
                """);
        assertThrows(IllegalArgumentException.class, () -> translator.parseAggregations(tooDeep));
    }

    @Test
    public void formatsTermsAndKeyedFiltersWithSubAggregations() {
        Aggregate stateAgg = Aggregate.of(a -> a.sterms(StringTermsAggregate.of(s -> s
                .docCountErrorUpperBound(0L)
                .sumOtherDocCount(2L)
                .buckets(Buckets.of(b -> b.array(List.of(
                        StringTermsBucket.of(tb -> tb.key("Valid").docCount(10L)),
                        StringTermsBucket.of(tb -> tb.key("Simulation").docCount(3L)))))))));

        Map<String, FiltersBucket> keyed = new LinkedHashMap<>();
        keyed.put("expired", FiltersBucket.of(fb -> fb.docCount(4L).aggregations(Map.of("state", stateAgg))));
        Aggregate expiryAgg = Aggregate.of(a -> a.filters(FiltersAggregate.of(f -> f
                .buckets(Buckets.of(b -> b.keyed(keyed))))));

        Map<String, Aggregate> results = new LinkedHashMap<>();
        results.put("state", stateAgg);
        results.put("expiry", expiryAgg);

        JSONObject out = translator.formatAggregations(results);
        assertEquals(2L, out.getJSONObject("state").getLong("otherCount"));
        JSONArray stateBuckets = out.getJSONObject("state").getJSONArray("buckets");
        assertEquals("Valid", stateBuckets.getJSONObject(0).getString("key"));
        assertEquals(10L, stateBuckets.getJSONObject(0).getLong("count"));

        JSONObject expiredBucket = out.getJSONObject("expiry").getJSONArray("buckets").getJSONObject(0);
        assertEquals("expired", expiredBucket.getString("key"));
        assertEquals(4L, expiredBucket.getLong("count"));
        assertEquals(2, expiredBucket.getJSONObject("aggregations").getJSONObject("state").getJSONArray("buckets").length());
    }
}
