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
package fr.becpg.repo.search.elasticsearch;

import java.util.List;
import java.util.Locale;

import org.alfresco.repo.dictionary.Facetable;
import org.alfresco.repo.dictionary.IndexTokenisationMode;
import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.ClassDefinition;
import org.alfresco.service.cmr.dictionary.ConstraintDefinition;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.ModelDefinition;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.i18n.MessageLookup;
import org.alfresco.service.namespace.QName;

/**
 * A peer association seen as a multi-valued, untokenised {@code d:noderef} property, so that the AFTS and Lucene
 * parsers of the Elasticsearch subsystem resolve {@code @bcpg:suppliers}, {@code bcpg:suppliers} and
 * {@code {uri}suppliers} to the {@code bcpg%3Asuppliers} keyword field the beCPG indexer writes, exactly as they do for
 * a {@code d:noderef} property.
 *
 * <p>Titles, descriptions, model and container class come from the association.</p>
 */
public class AssociationPropertyDefinition implements PropertyDefinition {

    private final AssociationDefinition association;

    private final DataTypeDefinition nodeRefType;

    /**
     * Wraps an association.
     *
     * @param association the peer association
     * @param nodeRefType the {@code d:noderef} data type of the dictionary
     */
    public AssociationPropertyDefinition(AssociationDefinition association, DataTypeDefinition nodeRefType) {
        this.association = association;
        this.nodeRefType = nodeRefType;
    }

    @Override
    public ModelDefinition getModel() {
        return association.getModel();
    }

    @Override
    public QName getName() {
        return association.getName();
    }

    @Override
    public String getTitle() {
        return association.getTitle();
    }

    @Override
    public String getDescription() {
        return association.getDescription();
    }

    @Override
    public String getTitle(MessageLookup messageLookup) {
        return association.getTitle(messageLookup);
    }

    @Override
    public String getTitle(MessageLookup messageLookup, Locale locale) {
        return association.getTitle(messageLookup);
    }

    @Override
    public String getDescription(MessageLookup messageLookup) {
        return association.getDescription(messageLookup);
    }

    @Override
    public String getDescription(MessageLookup messageLookup, Locale locale) {
        return association.getDescription(messageLookup);
    }

    @Override
    public String getDefaultValue() {
        return null;
    }

    @Override
    public DataTypeDefinition getDataType() {
        return nodeRefType;
    }

    @Override
    public ClassDefinition getContainerClass() {
        return association.getSourceClass();
    }

    @Override
    public boolean isOverride() {
        return false;
    }

    @Override
    public boolean isMultiValued() {
        return true;
    }

    @Override
    public boolean isMandatory() {
        return false;
    }

    @Override
    public boolean isMandatoryEnforced() {
        return false;
    }

    @Override
    public boolean isProtected() {
        return association.isProtected();
    }

    @Override
    public boolean isIndexed() {
        return true;
    }

    @Override
    public boolean isStoredInIndex() {
        return false;
    }

    @Override
    public IndexTokenisationMode getIndexTokenisationMode() {
        return IndexTokenisationMode.FALSE;
    }

    @Override
    public Facetable getFacetable() {
        return Facetable.UNSET;
    }

    @Override
    public boolean isIndexedAtomically() {
        return true;
    }

    @Override
    public List<ConstraintDefinition> getConstraints() {
        return List.of();
    }
}
