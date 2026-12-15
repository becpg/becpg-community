/*
 * #%L
 * Alfresco Repository
 * %%
 * Copyright (C) 2005 - 2026 Alfresco Software Limited
 * %%
 * This file is part of the Alfresco software.
 * If the software was purchased under a paid Alfresco license, the terms of
 * the paid license agreement will prevail.  Otherwise, the software is
 * provided under the following open source license terms:
 *
 * Alfresco is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Alfresco is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Alfresco. If not, see <http://www.gnu.org/licenses/>.
 * #L%
 */
package org.alfresco.repo.search.impl.elasticsearch.query.language;

import java.io.IOException;
import java.time.Duration;
import java.util.Optional;

import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.mapping.FieldMapping;
import org.opensearch.client.opensearch.indices.GetFieldMappingRequest;
import org.opensearch.client.opensearch.indices.GetFieldMappingResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;

import org.alfresco.repo.dictionary.DictionaryDAO;
import org.alfresco.repo.dictionary.DictionaryListener;
import org.alfresco.repo.search.impl.elasticsearch.client.ElasticsearchHttpClientFactory;

/**
 * beCPG patch: the upstream resolver sends a GET _mapping/field request to OpenSearch every time an AFTS or CMIS clause asks for the type of a field (exact term
 * {@code =prop:value} clauses, {@code prop:TODAY}), that is once or twice per clause of every query. The field types are now kept in a bounded cache for
 * {@value #CACHE_TTL_SECONDS} seconds and dropped when the dictionary is reloaded, which is when the content model synchronisation pushes new fields to the
 * mapping. A field type cannot change in an existing OpenSearch mapping, so a cached answer only goes stale when a new field gets mapped, which the time to live
 * and the dictionary listener both cover.
 */
public class EsTypeResolver implements ApplicationContextAware, DisposableBean
{
    private static final Logger LOGGER = LoggerFactory.getLogger(EsTypeResolver.class);

    private static final String DICTIONARY_DAO_BEAN = "dictionaryDAO";

    private static final int CACHE_MAX_ENTRIES = 10_000;

    private static final long CACHE_TTL_SECONDS = 60;

    private final ElasticsearchHttpClientFactory elasticsearchHttpClientFactory;

    private final EsFieldTypeCache fieldTypeCache = new EsFieldTypeCache(CACHE_MAX_ENTRIES, Duration.ofSeconds(CACHE_TTL_SECONDS),
            System::currentTimeMillis);

    public EsTypeResolver(ElasticsearchHttpClientFactory elasticsearchHttpClientFactory)
    {
        this.elasticsearchHttpClientFactory = elasticsearchHttpClientFactory;
    }

    public Optional<String> resolve(String esFieldName)
    {
        String index = elasticsearchHttpClientFactory.getIndexName();
        return fieldTypeCache.getOrLoad(index, esFieldName, () -> loadFieldType(index, esFieldName));
    }

    private Optional<String> loadFieldType(String index, String esFieldName) throws IOException
    {
        OpenSearchClient client = elasticsearchHttpClientFactory.getElasticsearchClient();
        GetFieldMappingRequest request = new GetFieldMappingRequest.Builder().fields(esFieldName).index(index).build();

        return Optional.ofNullable(client.indices().getFieldMapping(request))
                .map(GetFieldMappingResponse::result)
                .map(indexMapping -> indexMapping.get(index))
                .map(fieldMapping -> fieldMapping.mappings().get(esFieldName))
                .map(FieldMapping::mapping)
                .map(metadataFieldMapping -> metadataFieldMapping.get(esFieldName))
                .map(source -> source._kind().jsonValue());
    }

    /**
     * Registers a dictionary listener that empties the cache whenever the dictionary is reloaded. The listener only holds the cache, since the dictionary offers
     * no way to unregister it when the search subsystem is restarted.
     */
    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException
    {
        if (applicationContext.containsBean(DICTIONARY_DAO_BEAN))
        {
            applicationContext.getBean(DICTIONARY_DAO_BEAN, DictionaryDAO.class).registerListener(new FieldTypeCacheInvalidator(fieldTypeCache));
        }
        else
        {
            LOGGER.warn("No {} bean found: the field type cache will only expire after {} seconds", DICTIONARY_DAO_BEAN, CACHE_TTL_SECONDS);
        }
    }

    @Override
    public void destroy()
    {
        fieldTypeCache.invalidateAll();
    }

    private static final class FieldTypeCacheInvalidator implements DictionaryListener
    {
        private final EsFieldTypeCache cache;

        private FieldTypeCacheInvalidator(EsFieldTypeCache cache)
        {
            this.cache = cache;
        }

        @Override
        public void onDictionaryInit()
        {
            cache.invalidateAll();
        }

        @Override
        public void afterDictionaryDestroy()
        {
            cache.invalidateAll();
        }

        @Override
        public void afterDictionaryInit()
        {
            cache.invalidateAll();
        }
    }
}
