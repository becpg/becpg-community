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
package fr.becpg.repo.search;

import java.io.Serializable;
import java.util.Optional;

import org.alfresco.service.cmr.repository.ContentData;
import org.alfresco.service.namespace.QName;

/**
 * A field of the content held by a d:content property, named as the search engines name it: the property followed by
 * {@code .mimetype} or {@code .size}, for instance {@code cm:content.mimetype}. The dictionary does not know such a
 * name; the index stores it as a field of its own.
 *
 * @param contentProperty the d:content property, for instance {@code cm:content}
 * @param attribute the field of the content
 */
public record ContentAttributeField(QName contentProperty, Attribute attribute) {

    private static final char ATTRIBUTE_SEPARATOR = '.';

    /**
     * The fields of a content the search counts.
     */
    public enum Attribute {

        /** The mimetype of the content, a keyword. */
        MIMETYPE("mimetype"),

        /** The size of the content in bytes, a number. */
        SIZE("size");

        private final String suffix;

        Attribute(String suffix) {
            this.suffix = suffix;
        }

        private static Optional<Attribute> ofSuffix(String suffix) {
            for (Attribute attribute : values()) {
                if (attribute.suffix.equals(suffix)) {
                    return Optional.of(attribute);
                }
            }
            return Optional.empty();
        }
    }

    /**
     * Splits a field name into its d:content property and its content field.
     *
     * @param field the field, for instance {@code {http://www.alfresco.org/model/content/1.0}content.size}
     * @return the content field, empty when the name does not end with a known content field
     */
    public static Optional<ContentAttributeField> of(QName field) {
        String localName = field.getLocalName();
        int separator = localName.lastIndexOf(ATTRIBUTE_SEPARATOR);
        if (separator <= 0) {
            return Optional.empty();
        }
        QName contentProperty = QName.createQName(field.getNamespaceURI(), localName.substring(0, separator));
        return Attribute.ofSuffix(localName.substring(separator + 1)).map(attribute -> new ContentAttributeField(contentProperty, attribute));
    }

    /**
     * Reads the field from the value of the d:content property.
     *
     * @param contentValue the value of the property, may be {@code null}
     * @return the mimetype or the size, empty when the property holds no content
     */
    public Optional<Serializable> read(Serializable contentValue) {
        if (!(contentValue instanceof ContentData contentData)) {
            return Optional.empty();
        }
        return switch (attribute) {
        case MIMETYPE -> Optional.ofNullable(contentData.getMimetype());
        case SIZE -> Optional.of(contentData.getSize());
        };
    }
}
