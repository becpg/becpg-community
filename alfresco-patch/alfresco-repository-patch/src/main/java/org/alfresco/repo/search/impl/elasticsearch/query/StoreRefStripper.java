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
package org.alfresco.repo.search.impl.elasticsearch.query;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.alfresco.repo.search.impl.parsers.AlfrescoFunctionEvaluationContext;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.NamespacePrefixResolver;
import org.alfresco.service.namespace.QName;

public class StoreRefStripper
{
    private static final Pattern STOREREF_REGEX_PATTERN = Pattern.compile("([^\"]*:\\/\\/[^\"]*)");

    private static final Pattern QUERY_ESCAPE = Pattern.compile("\\\\(.)");

    /** beCPG: ElasticsearchConstants.CM_CATEGORIES, whose artifact this patch module does not depend on. */
    private static final String CM_CATEGORIES = "cm:categories";

    private static final String PROPERTY_FIELD_PREFIX = "@";

    private static final String NAMESPACE_START = "{";

    private final AlfrescoFunctionEvaluationContext functionContext;

    private final DictionaryService dictionaryService;

    public StoreRefStripper(NamespacePrefixResolver namespacePrefixResolver, DictionaryService dictionaryService,
            String namespace)
    {
        this.dictionaryService = dictionaryService;
        this.functionContext = new AlfrescoFunctionEvaluationContext(namespacePrefixResolver, dictionaryService,
                namespace);
    }

    public String stripIfNeeded(String fieldName, String phrase)
    {
        if (requiresStrippingStoreRef(fieldName))
        {
            return stripStoreRefFromNodeRef(phrase);
        }
        return phrase;
    }

    private boolean requiresStrippingStoreRef(String fieldName)
    {
        return fieldName != null && (fieldName.equals(
                functionContext.getLuceneFieldName(CM_CATEGORIES)) || isNodeRefProperty(fieldName));
    }

    /**
     * beCPG: the indexer stores a d:noderef property as the bare node id, like cm:categories, while a query gives the
     * full node reference (an advanced search on a product hierarchy found nothing). The field comes as
     * {@code @{uri}name} or, from a {@code {uri}name:(value)} clause, as {@code {uri}name}. A peer association, which the
     * beCPG dictionary wrapper also presents as a d:noderef property, is stored with its full node reference.
     */
    boolean isNodeRefProperty(String fieldName)
    {
        String qualifiedName = fieldName.startsWith(PROPERTY_FIELD_PREFIX) ? fieldName.substring(PROPERTY_FIELD_PREFIX.length()) : fieldName;
        if (!qualifiedName.startsWith(NAMESPACE_START))
        {
            return false;
        }
        QName qName = QName.createQName(qualifiedName);
        PropertyDefinition property = dictionaryService.getProperty(qName);
        return property != null && DataTypeDefinition.NODE_REF.equals(property.getDataType().getName())
                && dictionaryService.getAssociation(qName) == null;
    }

    private String stripStoreRefFromNodeRef(String phrase)
    {
        if (phrase == null)
        {
            return phrase;
        }
        // beCPG: an unquoted value keeps the query parser escaping (workspace\:\/\/SpacesStore\/...)
        Matcher matcher = STOREREF_REGEX_PATTERN
                .matcher(QUERY_ESCAPE.matcher(phrase).replaceAll("$1"));
        if (matcher.find())
        {
            NodeRef nodeRef = new NodeRef(matcher.group(1));
            return nodeRef.getId();
        }
        return phrase;
    }
}
