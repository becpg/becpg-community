package org.alfresco.repo.search.impl.elasticsearch.query.language.lucene;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.apache.lucene.index.Term;
import org.apache.lucene.search.TermQuery;
import org.junit.Test;
import org.opensearch.client.opensearch._types.query_dsl.Query;

/**
 * Tests the beCPG conversion of keyword term queries into native term queries.
 */
public class QueryConverterTest {

    @Test
    public void typeTermBecomesANativeTermQuery() {
        Query query = QueryConverter.fromLuceneToElasticsearch(new TermQuery(new Term("TYPE", "bcpg\\:nut")));

        assertTrue(query.isTerm());
        assertEquals("TYPE", query.term().field());
        assertEquals("bcpg:nut", query.term().value().stringValue());
    }

    @Test
    public void propertyTermStaysAQueryString() {
        Query query = QueryConverter.fromLuceneToElasticsearch(new TermQuery(new Term("cm%3Aname", "MP")));

        assertTrue(query.isQueryString());
    }

    @Test
    public void unescapedWildcardStaysAQueryString() {
        assertFalse(QueryConverter.isNativeTermCandidate(new Term("TAG", "mp*")));
        assertTrue(QueryConverter.isNativeTermCandidate(new Term("TAG", "mp\\*")));
    }

    @Test
    public void unescapeKeepsEscapedBackslashes() {
        assertEquals("a\\b:c", QueryConverter.unescape("a\\\\b\\:c"));
    }
}
