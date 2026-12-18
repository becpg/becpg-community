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

import org.alfresco.elasticsearch.shared.translator.AlfrescoQualifiedNameTranslator;
import org.alfresco.service.namespace.NamespacePrefixResolver;
import org.alfresco.service.namespace.QName;

/**
 * Names of the fields the beCPG search indexer writes in the OpenSearch documents, shared by every class of the query
 * side so that the contract with the indexer lives in one place.
 *
 * <ul>
 * <li>a property or a peer association is a top level field named after its prefixed QName, encoded by
 * {@link AlfrescoQualifiedNameTranslator} ({@code bcpg:suppliers} gives {@code bcpg%3Asuppliers}); association values
 * are full node references;</li>
 * <li>every document carries a {@value #TENANT_FIELD} keyword, {@value #DEFAULT_TENANT} for the default domain;</li>
 * <li>the data list lines of an entity are nested objects named {@value #NESTED_LIST_PREFIX} followed by the local name
 * of the list item type, whose fields use the same encoded names as top level fields;</li>
 * <li>closures computed by the indexer ({@link IndexClosure}) are keyword arrays of node references on the entity.</li>
 * </ul>
 */
public final class IndexContract {

    /** Keyword field holding the tenant domain of the document. */
    public static final String TENANT_FIELD = "TENANT";

    /** Value of {@link #TENANT_FIELD} for the default (non multi-tenant) domain. */
    public static final String DEFAULT_TENANT = "_DEFAULT_";

    /** Prefix of the nested field holding the lines of a data list. */
    public static final String NESTED_LIST_PREFIX = "dl_";

    /** Separator between a nested path and the field of a line. */
    public static final String PATH_SEPARATOR = ".";

    /** Name prefix of the aggregations added by beCPG, so that the Alfresco aggregation handler leaves them alone. */
    public static final String AGGREGATION_PREFIX = "becpg_";

    /** k-NN vector of an entity, written by the indexer when the entity vectors are enabled. */
    public static final String EMBEDDING_FIELD = "emb";

    /** Nested field holding one vector per aspect of the entity, written by the beCPG search indexer. */
    public static final String EMBEDDING_ASPECTS_FIELD = "emb_aspects";

    /** Aspect name, in {@link #EMBEDDING_ASPECTS_FIELD}. */
    public static final String EMBEDDING_ASPECT_NAME_FIELD = EMBEDDING_ASPECTS_FIELD + ".aspect";

    /** Aspect vector, in {@link #EMBEDDING_ASPECTS_FIELD}. */
    public static final String EMBEDDING_ASPECT_VECTOR_FIELD = EMBEDDING_ASPECTS_FIELD + ".emb";

    /** Suffix of the keyword field (or alias) the Alfresco mapping gives a facetable or untokenised property. */
    public static final String UNTOKENIZED_SUFFIX = "_untokenized";

    /** Name of the terms sub-aggregation of a facet on a data list line field. */
    public static final String FACET_VALUES_AGGREGATION = "values";

    /** Name of the reverse nested sub-aggregation counting the entities of a facet on a data list line field. */
    public static final String FACET_ENTITIES_AGGREGATION = "entities";

    /** Node database id, used as the tie-breaker of a search_after pagination. */
    public static final String NODE_DBID_FIELD = AlfrescoQualifiedNameTranslator.encode("sys:node-dbid");

    private IndexContract() {
    }

    /**
     * Gives the index field of a property or of a peer association.
     *
     * @param qName the property or association
     * @param namespaceResolver resolves the prefix of the QName
     * @return the encoded field name, for instance {@code bcpg%3Asuppliers}
     */
    public static String field(QName qName, NamespacePrefixResolver namespaceResolver) {
        return AlfrescoQualifiedNameTranslator.encode(qName.toPrefixString(namespaceResolver));
    }

    /**
     * Gives the keyword field of a top level property, on which a facet can be computed: the {@code _untokenized}
     * field or alias the Alfresco mapping adds to every non text property and to the facetable text properties.
     *
     * @param qName the property
     * @param namespaceResolver resolves the prefix of the QName
     * @return the encoded keyword field name, for instance {@code bcpg%3AproductState_untokenized}
     */
    public static String untokenizedField(QName qName, NamespacePrefixResolver namespaceResolver) {
        return field(qName, namespaceResolver) + UNTOKENIZED_SUFFIX;
    }

    /**
     * Gives the nested field holding the lines of a data list.
     *
     * @param listItemType the type of the data list items, for instance {@code bcpg:ingList}
     * @return the nested path, for instance {@code dl_ingList}
     */
    public static String nestedPath(QName listItemType) {
        return NESTED_LIST_PREFIX + listItemType.getLocalName();
    }

    /**
     * Gives the field of a data list line, prefixed by its nested path.
     *
     * @param path the nested path
     * @param lineField the encoded field of the line
     * @return the full field name, for instance {@code dl_ingList.bcpg%3AingListIng}
     */
    public static String nestedField(String path, String lineField) {
        return path + PATH_SEPARATOR + lineField;
    }
}
