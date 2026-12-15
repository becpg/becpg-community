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

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.namespace.QName;

/**
 * Builds the {@link DictionaryService} given to the query builders of the Elasticsearch subsystem.
 *
 * <p>The returned service answers {@link DictionaryService#getProperty(QName)} for a peer association with an
 * {@link AssociationPropertyDefinition}, so that every AFTS and Lucene form of an association
 * ({@code @bcpg:suppliers}, {@code =bcpg:suppliers}, {@code ={uri}suppliers}, {@code ISNOTNULL}) is translated to a
 * query on its keyword field. Every other call, including {@code getAllProperties}, is delegated unchanged, so that the
 * {@code ALL} and {@code TEXT} expansions do not search association fields.</p>
 *
 * <p>No cache is kept: the wrapper is a few fields around the association definition the dictionary already caches,
 * so a model reload is seen at once.</p>
 */
public final class AssociationAwareDictionaryServiceFactory {

    private static final String GET_PROPERTY = "getProperty";

    private AssociationAwareDictionaryServiceFactory() {
    }

    /**
     * Wraps a dictionary service.
     *
     * @param dictionaryService the dictionary service of the repository
     * @return the association-aware dictionary service
     */
    public static DictionaryService create(DictionaryService dictionaryService) {
        return (DictionaryService) Proxy.newProxyInstance(DictionaryService.class.getClassLoader(), new Class<?>[] { DictionaryService.class },
                new AssociationAwareHandler(dictionaryService));
    }

    /**
     * Resolves a property, or a peer association seen as a property.
     *
     * @param dictionaryService the dictionary service of the repository
     * @param qName the property or association
     * @return the definition, {@code null} when the QName is neither a property nor a peer association
     */
    static PropertyDefinition resolveProperty(DictionaryService dictionaryService, QName qName) {
        PropertyDefinition property = dictionaryService.getProperty(qName);
        if (property != null) {
            return property;
        }
        AssociationDefinition association = dictionaryService.getAssociation(qName);
        if (association == null || association.isChild()) {
            return null;
        }
        return new AssociationPropertyDefinition(association, dictionaryService.getDataType(DataTypeDefinition.NODE_REF));
    }

    private static final class AssociationAwareHandler implements InvocationHandler {

        private final DictionaryService delegate;

        private AssociationAwareHandler(DictionaryService delegate) {
            this.delegate = delegate;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            if (isSinglePropertyLookup(method)) {
                return resolveProperty(delegate, (QName) args[0]);
            }
            try {
                return method.invoke(delegate, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        }

        private static boolean isSinglePropertyLookup(Method method) {
            return GET_PROPERTY.equals(method.getName()) && method.getParameterCount() == 1 && QName.class.equals(method.getParameterTypes()[0]);
        }
    }
}
