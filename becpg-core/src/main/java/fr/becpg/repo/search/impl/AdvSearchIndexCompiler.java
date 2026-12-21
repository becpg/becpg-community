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
package fr.becpg.repo.search.impl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.ChildAssociationRef;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.alfresco.service.namespace.RegexQNamePattern;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.search.index.IndexClauses;
import fr.becpg.repo.search.index.IndexClosure;
import fr.becpg.repo.search.index.IndexCondition;
import fr.becpg.repo.search.index.IndexContract;

/**
 * Compiles advanced search criteria into OpenSearch index conditions, when the Elasticsearch search subsystem is
 * active. On Solr the same criteria keep their database and Java post-filtering path.
 *
 * <p>Design (the index contract is described in {@link IndexContract}):</p>
 * <ul>
 * <li>association criterion {@code assoc_<prefix>_<name>_added}: a terms query on the association field, the values
 * being OR-ed; every {@code _or_added} criterion together forms one alternative;</li>
 * <li>data list filter of {@code search.json}: one nested query on {@code dl_<list type>} holding every line condition
 * (the associations and the properties of the filter) so that they hold on the same line; an {@code AND} operator with
 * several values gives one nested query per value; a {@code NOT} operator gives a must_not nested query;</li>
 * <li>data list item of the remote API ({@link #dataListItemKey(int, QName, String, NamespaceService)}): one nested
 * query per item holding all its attributes;</li>
 * <li>where-used, collections and specifications: a term query on the closure fields of {@link IndexClosure}.</li>
 * </ul>
 * <p>The criterion values are resolved as on the database path: unknown nodes are dropped, a person also stands for
 * the groups it belongs to, and an {@code OR} or {@code NOT} data list value also stands for the nodes linked to it by
 * {@code bcpg:linkedSearchAssociation}.</p>
 */
@Service("advSearchIndexCompiler")
public class AdvSearchIndexCompiler {

    private static final Log logger = LogFactory.getLog(AdvSearchIndexCompiler.class);

    /** Prefix of the remote data list item criteria. */
    public static final String DATALIST_ITEM_PREFIX = "datalist_";

    /** Separator between the item part and the attribute part of a remote data list item criterion. */
    public static final String DATALIST_ITEM_SEPARATOR = "__";

    private static final String PREFIX_ASSOC = "assoc_";
    private static final String SUFFIX_ADDED = "_added";
    private static final String SUFFIX_OR_ADDED = "_or_added";
    private static final String KEY_SEPARATOR = "_";
    private static final String QNAME_SEPARATOR = ":";
    private static final String OPERATOR_AND = "and";
    private static final String OPERATOR_NOT = "not";
    private static final String RANGE_MARKER = "-range";
    private static final String DATE_RANGE_MARKER = "-date-range";
    private static final String RANGE_SEPARATOR = "|";
    private static final String VALUE_SEPARATOR = ",";
    private static final String EQUALS_PREFIX = "=";

    private final NamespaceService namespaceService;

    private final NodeService nodeService;

    private final AssociationService associationService;

    private final EntityDictionaryService entityDictionaryService;

    /**
     * How a closure criterion with several values is compiled.
     */
    public enum ClosureMode {
        /** The closure holds at least one of the values. */
        ANY,
        /** The closure holds every value. */
        EACH,
        /** The closure holds none of the values. */
        NONE
    }

    /**
     * Creates the compiler.
     *
     * @param namespaceService resolves the prefixes
     * @param nodeService checks the criterion values
     * @param associationService reads the linked search associations
     * @param entityDictionaryService reads the data list types
     */
    @Autowired
    public AdvSearchIndexCompiler(@Qualifier("namespaceService") NamespaceService namespaceService, @Qualifier("nodeService") NodeService nodeService,
            AssociationService associationService,
            EntityDictionaryService entityDictionaryService) {
        this.namespaceService = namespaceService;
        this.nodeService = nodeService;
        this.associationService = associationService;
        this.entityDictionaryService = entityDictionaryService;
    }

    /**
     * Compiles the association criteria ({@code assoc_<prefix>_<name>_added} and {@code _or_added}).
     *
     * @param criteria the advanced search criteria
     * @param excludedKeys the criteria handled elsewhere (data list filters, closures)
     * @return the clauses
     */
    public IndexClauses compileAssociations(Map<String, String> criteria, Set<String> excludedKeys) {
        IndexClauses clauses = new IndexClauses();
        List<IndexCondition> alternatives = new ArrayList<>();
        for (Map.Entry<String, String> criterion : criteria.entrySet()) {
            String key = criterion.getKey();
            if (isAssociationCriterion(key, criterion.getValue()) && !excludedKeys.contains(key)) {
                IndexCondition condition = IndexCondition.terms(associationField(key), toStrings(associationTargets(criterion.getValue())));
                if (key.endsWith(SUFFIX_OR_ADDED)) {
                    alternatives.add(condition);
                } else {
                    clauses.filter(condition);
                }
            }
        }
        if (!alternatives.isEmpty()) {
            clauses.filter(IndexCondition.anyOf(alternatives));
        }
        return clauses;
    }

    /**
     * Compiles a data list filter of the search configuration.
     *
     * @param filter the data list filter
     * @param criteria the advanced search criteria
     * @param emptyValueFallbacks for a line property, the property searched instead on the lines leaving it empty (the
     *            formulated nutrient value of a line without an entered value)
     * @return the clauses, empty when no association of the filter has a value
     */
    public IndexClauses compileDataListFilter(DataListSearchFilter filter, Map<String, String> criteria, Map<QName, QName> emptyValueFallbacks) {
        IndexClauses clauses = new IndexClauses();
        QName listType = listTypeOf(filter);
        if (listType == null) {
            logger.warn("No data list type found for the search filter " + filter.getName() + ", it is ignored");
            return clauses;
        }
        String path = IndexContract.nestedPath(listType);
        List<IndexCondition> lineConditions = propertyConditions(filter, criteria, emptyValueFallbacks);
        addAssociationLineClauses(clauses, path, filter, criteria, lineConditions);
        return clauses;
    }

    /**
     * Compiles the data list items sent by the remote API, one nested query per item.
     *
     * @param criteria the advanced search criteria
     * @return the clauses
     */
    public IndexClauses compileDataListItems(Map<String, String> criteria) {
        Map<String, List<IndexCondition>> lines = new LinkedHashMap<>();
        for (Map.Entry<String, String> criterion : criteria.entrySet()) {
            String key = criterion.getKey();
            int separator = key.indexOf(DATALIST_ITEM_SEPARATOR);
            if (key.startsWith(DATALIST_ITEM_PREFIX) && (separator > 0) && !isBlank(criterion.getValue())) {
                IndexCondition condition = itemAttributeCondition(key.substring(separator + DATALIST_ITEM_SEPARATOR.length()), criterion.getValue());
                lines.computeIfAbsent(key.substring(0, separator), k -> new ArrayList<>()).add(condition);
            }
        }
        IndexClauses clauses = new IndexClauses();
        for (Map.Entry<String, List<IndexCondition>> line : lines.entrySet()) {
            clauses.filter(IndexCondition.nested(IndexContract.nestedPath(itemListType(line.getKey())), line.getValue()));
        }
        return clauses;
    }

    /**
     * Compiles a closure criterion: where-used, collection or specification.
     *
     * @param closure the closure field
     * @param values the criterion value, comma separated node references
     * @param mode how several values combine
     * @return the clauses, empty when no value names an existing node
     */
    public IndexClauses compileClosure(IndexClosure closure, String values, ClosureMode mode) {
        IndexClauses clauses = new IndexClauses();
        List<String> nodeRefs = toStrings(existingNodes(values, false));
        if (nodeRefs.isEmpty()) {
            return clauses;
        }
        switch (mode) {
        case ANY -> clauses.filter(IndexCondition.terms(closure.field(), nodeRefs));
        case NONE -> clauses.exclude(IndexCondition.terms(closure.field(), nodeRefs));
        case EACH -> nodeRefs.forEach(nodeRef -> clauses.filter(IndexCondition.terms(closure.field(), List.of(nodeRef))));
        }
        return clauses;
    }

    /**
     * Compiles a criterion on the targets of an association ({@code nested_*} criteria): the entity, or one line of its
     * data list when the association belongs to a data list line, points at one of the targets.
     *
     * @param datatype the searched type, may be {@code null}
     * @param association the association
     * @param targets the targets found by the criteria on their properties; none gives a condition no entity matches
     * @return the condition on the association field
     */
    public IndexCondition compileAssociationTargets(QName datatype, QName association, Collection<NodeRef> targets) {
        IndexCondition condition = IndexCondition.terms(IndexContract.field(association, namespaceService), toStrings(targets));
        QName lineType = lineTypeOf(association, datatype);
        return lineType != null ? IndexCondition.nested(IndexContract.nestedPath(lineType), List.of(condition)) : condition;
    }

    /**
     * Gives the data list line type an association belongs to, when the searched entities reach it through their lines.
     *
     * @param association the association
     * @param datatype the searched type, may be {@code null}
     * @return the line type, {@code null} for an association of the entity itself
     */
    private QName lineTypeOf(QName association, QName datatype) {
        AssociationDefinition definition = entityDictionaryService.getAssociation(association);
        if (definition == null) {
            return null;
        }
        QName sourceType = definition.getSourceClass().getName();
        boolean isLine = entityDictionaryService.isSubClass(sourceType, BeCPGModel.TYPE_ENTITYLIST_ITEM);
        return (isLine && ((datatype == null) || !entityDictionaryService.isSubClass(datatype, sourceType))) ? sourceType : null;
    }

    /**
     * Builds the criterion key of an attribute of a remote data list item.
     *
     * @param itemIndex the index of the item in the query
     * @param listType the data list item type
     * @param attributeKey the attribute criterion key, for instance {@code assoc_bcpg_ingListIng_added}
     * @param namespaceService resolves the prefix of the list type
     * @return the key, for instance {@code datalist_0_bcpg_ingList__assoc_bcpg_ingListIng_added}
     */
    public static String dataListItemKey(int itemIndex, QName listType, String attributeKey, NamespaceService namespaceService) {
        String listKey = listType.toPrefixString(namespaceService).replace(QNAME_SEPARATOR, KEY_SEPARATOR);
        return DATALIST_ITEM_PREFIX + itemIndex + KEY_SEPARATOR + listKey + DATALIST_ITEM_SEPARATOR + attributeKey;
    }

    /**
     * Gives the attribute part of a remote data list item criterion key, or the key itself for any other criterion.
     *
     * @param criterionKey the criterion key
     * @return the attribute criterion key
     */
    public static String attributeKeyOf(String criterionKey) {
        int separator = criterionKey.indexOf(DATALIST_ITEM_SEPARATOR);
        if (criterionKey.startsWith(DATALIST_ITEM_PREFIX) && (separator > 0)) {
            return criterionKey.substring(separator + DATALIST_ITEM_SEPARATOR.length());
        }
        return criterionKey;
    }

    private void addAssociationLineClauses(IndexClauses clauses, String path, DataListSearchFilter filter, Map<String, String> criteria,
            List<IndexCondition> lineConditions) {
        FilterLines lines = new FilterLines(path, lineConditions);
        for (DataListSearchFilterField assocFilter : filter.getAssocsFilters()) {
            String value = fieldValue(assocFilter, criteria);
            if (!isBlank(value)) {
                String operator = assocFilter.getOperator();
                String field = IndexContract.field(assocFilter.getAttributeQname(), namespaceService);
                lines.add(operator, field, toStrings(existingNodes(value, !OPERATOR_AND.equals(operator))));
            }
        }
        lines.addTo(clauses);
    }

    /**
     * Accumulates the association conditions of one data list filter: those shared by the matching line, those of an
     * {@code AND} operator (one line per value) and those of a {@code NOT} operator (lines to exclude).
     */
    private static final class FilterLines {

        private final String path;
        private final List<IndexCondition> sharedConditions;
        private final List<IndexCondition> notConditions;
        private final int propertyConditionCount;
        private final Map<String, List<String>> eachValuesByField = new LinkedHashMap<>();
        private boolean positive;

        private FilterLines(String path, List<IndexCondition> propertyConditions) {
            this.path = path;
            this.sharedConditions = new ArrayList<>(propertyConditions);
            this.notConditions = new ArrayList<>(propertyConditions);
            this.propertyConditionCount = propertyConditions.size();
        }

        private void add(String operator, String field, List<String> nodeRefs) {
            if (OPERATOR_NOT.equals(operator)) {
                if (!nodeRefs.isEmpty()) {
                    notConditions.add(IndexCondition.terms(field, nodeRefs));
                }
                return;
            }
            positive = true;
            if (OPERATOR_AND.equals(operator) && (nodeRefs.size() > 1)) {
                eachValuesByField.put(field, nodeRefs);
            } else {
                sharedConditions.add(IndexCondition.terms(field, nodeRefs));
            }
        }

        private void addTo(IndexClauses clauses) {
            if (positive && eachValuesByField.isEmpty()) {
                clauses.filter(IndexCondition.nested(path, sharedConditions));
            }
            for (Map.Entry<String, List<String>> each : eachValuesByField.entrySet()) {
                for (String nodeRef : each.getValue()) {
                    List<IndexCondition> line = new ArrayList<>(sharedConditions);
                    line.add(IndexCondition.terms(each.getKey(), List.of(nodeRef)));
                    clauses.filter(IndexCondition.nested(path, line));
                }
            }
            if (notConditions.size() > propertyConditionCount) {
                clauses.exclude(IndexCondition.nested(path, notConditions));
            }
        }
    }

    private List<IndexCondition> propertyConditions(DataListSearchFilter filter, Map<String, String> criteria, Map<QName, QName> emptyValueFallbacks) {
        List<IndexCondition> conditions = new ArrayList<>();
        for (DataListSearchFilterField propFilter : filter.getPropFilters()) {
            String value = fieldValue(propFilter, criteria);
            QName attribute = propFilter.getAttributeQname();
            if (!isBlank(value) && (entityDictionaryService.getProperty(attribute) != null)) {
                boolean isRange = (propFilter.getHtmlId() != null) && propFilter.getHtmlId().contains(RANGE_MARKER);
                conditions.add(lineValueCondition(attribute, emptyValueFallbacks.get(attribute), value, isRange));
            }
        }
        return conditions;
    }

    /**
     * Matches the value of a line property or, on the lines leaving it empty, the value of its fallback property.
     */
    private IndexCondition lineValueCondition(QName attribute, QName fallback, String value, boolean isRange) {
        String field = IndexContract.field(attribute, namespaceService);
        IndexCondition condition = propertyCondition(field, value, isRange);
        if ((fallback == null) || (entityDictionaryService.getProperty(fallback) == null)) {
            return condition;
        }
        IndexCondition fallbackCondition = propertyCondition(IndexContract.field(fallback, namespaceService), value, isRange);
        return IndexCondition.anyOf(List.of(condition, IndexCondition.allOf(List.of(IndexCondition.missing(field), fallbackCondition))));
    }

    private static IndexCondition propertyCondition(String field, String value, boolean isRange) {
        String cleanValue = value.startsWith(EQUALS_PREFIX) ? value.substring(EQUALS_PREFIX.length()) : value;
        if (isRange) {
            int separator = cleanValue.indexOf(RANGE_SEPARATOR);
            String from = separator < 0 ? cleanValue : cleanValue.substring(0, separator);
            String to = separator < 0 ? null : cleanValue.substring(separator + RANGE_SEPARATOR.length());
            return IndexCondition.range(field, from, to);
        }
        List<String> values = new ArrayList<>();
        for (String part : cleanValue.split(VALUE_SEPARATOR)) {
            values.add(part.trim());
        }
        return IndexCondition.terms(field, values);
    }

    private IndexCondition itemAttributeCondition(String attributeKey, String value) {
        if (attributeKey.startsWith(PREFIX_ASSOC)) {
            return IndexCondition.terms(associationField(attributeKey), toStrings(associationTargets(value)));
        }
        String propertyKey = attributeKey.substring(attributeKey.indexOf(KEY_SEPARATOR) + 1);
        boolean isRange = propertyKey.endsWith(RANGE_MARKER);
        String propertyName = isRange ? propertyKey.substring(0, propertyKey.length() - rangeSuffixLength(propertyKey)) : propertyKey;
        String field = IndexContract.field(toQName(propertyName), namespaceService);
        if (isRange) {
            return propertyCondition(field, value, true);
        }
        return IndexCondition.terms(field, List.of(value.startsWith(EQUALS_PREFIX) ? value.substring(EQUALS_PREFIX.length()) : value));
    }

    private static int rangeSuffixLength(String propertyKey) {
        return propertyKey.endsWith(DATE_RANGE_MARKER) ? DATE_RANGE_MARKER.length() : RANGE_MARKER.length();
    }

    private QName itemListType(String itemKey) {
        String withoutPrefix = itemKey.substring(DATALIST_ITEM_PREFIX.length());
        return toQName(withoutPrefix.substring(withoutPrefix.indexOf(KEY_SEPARATOR) + 1));
    }

    private QName listTypeOf(DataListSearchFilter filter) {
        List<DataListSearchFilterField> fields = new ArrayList<>(filter.getAssocsFilters());
        fields.addAll(filter.getPropFilters());
        for (DataListSearchFilterField field : fields) {
            if (field.getSourceTypeQname() != null) {
                return field.getSourceTypeQname();
            }
        }
        return fields.isEmpty() ? null : containerTypeOf(fields.get(0).getAttributeQname());
    }

    private QName containerTypeOf(QName attribute) {
        AssociationDefinition association = entityDictionaryService.getAssociation(attribute);
        if (association != null) {
            return association.getSourceClass().getName();
        }
        PropertyDefinition property = entityDictionaryService.getProperty(attribute);
        return property != null ? property.getContainerClass().getName() : null;
    }

    private String associationField(String criterionKey) {
        String name = criterionKey.substring(PREFIX_ASSOC.length());
        name = name.endsWith(SUFFIX_OR_ADDED) ? name.substring(0, name.length() - SUFFIX_OR_ADDED.length())
                : name.substring(0, name.length() - SUFFIX_ADDED.length());
        return IndexContract.field(toQName(name), namespaceService);
    }

    private QName toQName(String keyName) {
        return QName.createQName(keyName.replaceFirst(KEY_SEPARATOR, QNAME_SEPARATOR), namespaceService);
    }

    private Set<NodeRef> associationTargets(String values) {
        Set<NodeRef> targets = new LinkedHashSet<>();
        for (NodeRef nodeRef : existingNodes(values, false)) {
            targets.add(nodeRef);
            if (ContentModel.TYPE_PERSON.equals(nodeService.getType(nodeRef))) {
                for (ChildAssociationRef group : nodeService.getParentAssocs(nodeRef, ContentModel.ASSOC_MEMBER, RegexQNamePattern.MATCH_ALL)) {
                    targets.add(group.getParentRef());
                }
            }
        }
        return targets;
    }

    private List<NodeRef> existingNodes(String values, boolean withLinkedSearch) {
        List<NodeRef> nodeRefs = new ArrayList<>();
        for (String value : values.split(RepoConsts.MULTI_VALUES_SEPARATOR)) {
            String trimmed = value.trim();
            if (!trimmed.isEmpty() && NodeRef.isNodeRef(trimmed)) {
                NodeRef nodeRef = new NodeRef(trimmed);
                if (nodeService.exists(nodeRef)) {
                    nodeRefs.add(nodeRef);
                    if (withLinkedSearch) {
                        nodeRefs.addAll(associationService.getSourcesAssocs(nodeRef, BeCPGModel.ASSOC_LINKED_SEARCH_ASSOCIATION));
                    }
                }
            }
        }
        return nodeRefs;
    }

    private static String fieldValue(DataListSearchFilterField field, Map<String, String> criteria) {
        return field.getValue() != null ? field.getValue() : criteria.get(field.getHtmlId());
    }

    private static boolean isAssociationCriterion(String key, String value) {
        return key.startsWith(PREFIX_ASSOC) && key.endsWith(SUFFIX_ADDED) && !isBlank(value);
    }

    private static List<String> toStrings(Iterable<NodeRef> nodeRefs) {
        List<String> ret = new ArrayList<>();
        for (NodeRef nodeRef : nodeRefs) {
            ret.add(nodeRef.toString());
        }
        return ret;
    }

    private static boolean isBlank(String value) {
        return (value == null) || value.isBlank();
    }
}
