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
import java.util.Optional;
import java.util.Set;

import org.alfresco.repo.dictionary.Facetable;
import org.alfresco.repo.dictionary.IndexTokenisationMode;
import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.ClassDefinition;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.namespace.NamespacePrefixResolver;
import org.alfresco.service.namespace.QName;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.search.ContentAttributeField;

/**
 * Finds the keyword field of the index on which the facet of a property or of an association is counted, following the
 * mapping conventions of the Alfresco Elasticsearch subsystem and of the beCPG search indexer:
 *
 * <ul>
 * <li>a field of a data list line, when the searched type is not the line type itself, is counted on the nested
 * {@code dl_<list>} objects, under its encoded name: the indexer writes line texts, node references and numbers as
 * keywords or numbers;</li>
 * <li>a peer association is its encoded field, a keyword of full node references;</li>
 * <li>a non text property (node reference, category, number, boolean) is its {@code _untokenized} alias;</li>
 * <li>a text property has an {@code _untokenized} keyword only when it is not tokenised, tokenised both ways or
 * facetable;</li>
 * <li>the mimetype of a content ({@code cm:content.mimetype}) is a keyword of its own.</li>
 * </ul>
 *
 * <p>The ranges of a top level date property and of the size of a content ({@code cm:content.size}) are counted on the
 * field itself ({@link #resolveRange(QName, QName, List)}).</p>
 *
 * <p>Any other field (multilingual or tokenised text, dates of data list lines, child associations, unknown names) has
 * no index field to count on: the caller keeps counting it over the results.</p>
 */
public class IndexFacetResolver {

    private static final Set<QName> KEYWORD_DATA_TYPES = Set.of(DataTypeDefinition.NODE_REF, DataTypeDefinition.CATEGORY, DataTypeDefinition.INT,
            DataTypeDefinition.LONG, DataTypeDefinition.FLOAT, DataTypeDefinition.DOUBLE, DataTypeDefinition.BOOLEAN);

    private static final Set<QName> DATE_DATA_TYPES = Set.of(DataTypeDefinition.DATE, DataTypeDefinition.DATETIME);

    private static final Set<QName> LINE_TEXT_DATA_TYPES = Set.of(DataTypeDefinition.TEXT, DataTypeDefinition.MLTEXT);

    private final DictionaryService dictionaryService;

    private final NamespacePrefixResolver namespaceResolver;

    /**
     * Creates the resolver.
     *
     * @param dictionaryService reads the property and association definitions
     * @param namespaceResolver resolves the prefixes of the field names
     */
    public IndexFacetResolver(DictionaryService dictionaryService, NamespacePrefixResolver namespaceResolver) {
        this.dictionaryService = dictionaryService;
        this.namespaceResolver = namespaceResolver;
    }

    /**
     * Gives the index facet of a field, named after its prefixed QName.
     *
     * @param field the property or association
     * @param searchedType the type searched, {@code null} for any type
     * @param size the maximum number of values
     * @return the facet, empty when the index has no keyword to count the field on
     */
    public Optional<IndexFacet> resolve(QName field, QName searchedType, int size) {
        String name = field.toPrefixString(namespaceResolver);
        Optional<ContentAttributeField> contentField = contentFieldOf(field);
        if (contentField.isPresent()) {
            return contentField.get().attribute() == ContentAttributeField.Attribute.MIMETYPE
                    ? Optional.of(new IndexFacet(name, IndexContract.untokenizedField(field, namespaceResolver), size))
                    : Optional.empty();
        }
        AssociationDefinition association = dictionaryService.getAssociation(field);
        if (association != null) {
            return association.isChild() ? Optional.empty() : Optional.of(facetOn(name, field, association.getSourceClass(), searchedType, size));
        }
        PropertyDefinition property = dictionaryService.getProperty(field);
        if (property == null) {
            return Optional.empty();
        }
        if (isLineOf(property.getContainerClass(), searchedType)) {
            return hasLineKeyword(property) ? Optional.of(lineFacet(name, field, property.getContainerClass(), size)) : Optional.empty();
        }
        return hasKeyword(property) ? Optional.of(new IndexFacet(name, IndexContract.untokenizedField(field, namespaceResolver), size)) : Optional.empty();
    }

    /**
     * Gives the range facet of a field, named after its prefixed QName: a top level date property or the size of a
     * content.
     *
     * @param field the date property or the content size field
     * @param searchedType the type searched, {@code null} for any type
     * @param ranges the ranges to count, epoch milliseconds for a date
     * @return the range facet, empty when the index cannot count the field in ranges
     */
    public Optional<IndexRangeFacet> resolveRange(QName field, QName searchedType, List<IndexRangeFacet.Range> ranges) {
        String name = field.toPrefixString(namespaceResolver);
        String indexField = IndexContract.field(field, namespaceResolver);
        Optional<ContentAttributeField> contentField = contentFieldOf(field);
        if (contentField.isPresent()) {
            return contentField.get().attribute() == ContentAttributeField.Attribute.SIZE
                    ? Optional.of(new IndexRangeFacet(name, indexField, false, ranges))
                    : Optional.empty();
        }
        PropertyDefinition property = dictionaryService.getProperty(field);
        if ((property == null) || !DATE_DATA_TYPES.contains(property.getDataType().getName()) || isLineOf(property.getContainerClass(), searchedType)) {
            return Optional.empty();
        }
        return Optional.of(new IndexRangeFacet(name, indexField, true, ranges));
    }

    /**
     * Gives the content field a name designates, when its property is a d:content one.
     */
    private Optional<ContentAttributeField> contentFieldOf(QName field) {
        return ContentAttributeField.of(field).filter(contentField -> isContentProperty(contentField.contentProperty()));
    }

    private boolean isContentProperty(QName property) {
        PropertyDefinition definition = dictionaryService.getProperty(property);
        return (definition != null) && DataTypeDefinition.CONTENT.equals(definition.getDataType().getName());
    }

    private IndexFacet facetOn(String name, QName field, ClassDefinition owner, QName searchedType, int size) {
        if (isLineOf(owner, searchedType)) {
            return lineFacet(name, field, owner, size);
        }
        return new IndexFacet(name, IndexContract.field(field, namespaceResolver), size);
    }

    private IndexFacet lineFacet(String name, QName field, ClassDefinition listType, int size) {
        return new IndexFacet(name, IndexContract.field(field, namespaceResolver), IndexContract.nestedPath(listType.getName()), size);
    }

    /**
     * Tells whether a field belongs to a data list line seen from another type, that is through the nested lines.
     */
    private boolean isLineOf(ClassDefinition owner, QName searchedType) {
        if ((owner == null) || !dictionaryService.isSubClass(owner.getName(), BeCPGModel.TYPE_ENTITYLIST_ITEM)) {
            return false;
        }
        return (searchedType == null) || !dictionaryService.isSubClass(searchedType, owner.getName());
    }

    private static boolean hasLineKeyword(PropertyDefinition property) {
        QName dataType = property.getDataType().getName();
        return KEYWORD_DATA_TYPES.contains(dataType) || LINE_TEXT_DATA_TYPES.contains(dataType);
    }

    private static boolean hasKeyword(PropertyDefinition property) {
        QName dataType = property.getDataType().getName();
        if (KEYWORD_DATA_TYPES.contains(dataType)) {
            return true;
        }
        return DataTypeDefinition.TEXT.equals(dataType) && isUntokenisedText(property);
    }

    private static boolean isUntokenisedText(PropertyDefinition property) {
        return (property.getIndexTokenisationMode() != IndexTokenisationMode.TRUE) || (property.getFacetable() == Facetable.TRUE);
    }
}
