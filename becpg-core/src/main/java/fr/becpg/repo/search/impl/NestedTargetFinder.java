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
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.ClassAttributeDefinition;
import org.alfresco.service.cmr.dictionary.ClassDefinition;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.search.SearchWarning;
import fr.becpg.repo.search.index.IndexCondition;
import fr.becpg.repo.search.index.IndexContract;

/**
 * Finds, with one query on the index, the targets of an association matching the {@code nested_*} criteria of an
 * advanced search, on the Elasticsearch subsystem.
 *
 * <p>The criteria are those of the target node, keyed by prefixed name:</p>
 * <ul>
 * <li>a property matches its value as a full text clause (a phrase, or the value itself when it holds a
 * {@code *} wildcard);</li>
 * <li>an association holds one of the comma separated node references;</li>
 * <li>a path {@code <association>|<attribute>} follows an association of the target with a nested query of its own,
 * and {@code <data list type>|<attribute>} asks one line of a data list of the target to hold the value.</li>
 * </ul>
 * <p>The targets are few by design (a supplier, a material); at most {@value #MAX_TARGETS} are kept. When the criteria
 * match more, the search is restricted to the first ones and the result carries a
 * {@link SearchWarning.Code#NESTED_TARGETS_TRUNCATED} warning for the user.</p>
 */
@Service("nestedTargetFinder")
public class NestedTargetFinder {

    private static final Log logger = LogFactory.getLog(NestedTargetFinder.class);

    /** Maximum number of targets the entities are searched on. */
    static final int MAX_TARGETS = 2000;

    /** Maximum depth of chained nested association paths. */
    static final int MAX_PATH_DEPTH = 5;

    private static final String PATH_SEPARATOR = "|";

    private static final String WILDCARD = "*";

    private static final String RANGE_SEPARATOR = "..";

    private static final String STARTS_WITH = "^";

    private static final String RANGE_MIN = "MIN";

    private static final String RANGE_MAX = "MAX";

    private static final String QUOTE = "\"";

    private static final String VALUE_SEPARATOR = ",";

    private static final String TITLE_SEPARATOR = ", ";

    private static final String PATH_TITLE_SEPARATOR = " > ";

    private final EntityDictionaryService entityDictionaryService;

    private final NamespaceService namespaceService;

    /**
     * Creates the finder.
     *
     * @param entityDictionaryService reads the association and type definitions
     * @param namespaceService resolves the prefixes of the criteria
     */
    @Autowired
    public NestedTargetFinder(EntityDictionaryService entityDictionaryService, @Qualifier("namespaceService") NamespaceService namespaceService) {
        this.entityDictionaryService = entityDictionaryService;
        this.namespaceService = namespaceService;
    }

    /**
     * Finds the targets of an association matching criteria. One more target than the cap is asked to tell a complete
     * list from a truncated one.
     *
     * @param association the association whose targets are searched
     * @param targetCriteria the criteria on the target, value by prefixed attribute name or path
     * @return the targets, {@value #MAX_TARGETS} at most, and the warnings when some were left out
     */
    public NestedTargets findTargets(QName association, Map<String, String> targetCriteria) {
        return findTargets(association, targetCriteria, 0);
    }

    private NestedTargets findTargets(QName association, Map<String, String> targetCriteria, int depth) {
        BeCPGQueryBuilder query = newQuery().maxResults(MAX_TARGETS + 1);
        AssociationDefinition definition = entityDictionaryService.getAssociation(association);
        if (definition != null) {
            query.inType(definition.getTargetClass().getName());
        }
        for (Map.Entry<String, String> criterion : targetCriteria.entrySet()) {
            addCriterion(query, criterion.getKey(), criterion.getValue(), depth);
        }
        List<NodeRef> found = query.list();
        List<SearchWarning> warnings = new ArrayList<>(query.getWarnings());
        if (found.size() > MAX_TARGETS) {
            logger.warn("The nested criteria " + targetCriteria + " on " + association + " match more than " + MAX_TARGETS
                    + " targets: the search is restricted to the first ones");
            warnings.add(SearchWarning.nestedTargetsTruncated(label(association, definition), criteriaTitles(targetCriteria), MAX_TARGETS));
            return new NestedTargets(found.subList(0, MAX_TARGETS), warnings);
        }
        return new NestedTargets(found, warnings);
    }

    /**
     * Creates the query on the targets.
     *
     * @return a new query
     */
    BeCPGQueryBuilder newQuery() {
        return BeCPGQueryBuilder.createQuery();
    }

    /**
     * Adds one criterion on the target to the query.
     *
     * @param query the query on the targets
     * @param key the prefixed attribute name or path
     * @param value the criterion value
     */
    void addCriterion(BeCPGQueryBuilder query, String key, String value) {
        addCriterion(query, key, value, 0);
    }

    private void addCriterion(BeCPGQueryBuilder query, String key, String value, int depth) {
        int separator = key.indexOf(PATH_SEPARATOR);
        if (separator > 0) {
            addPathCriterion(query, toQName(key.substring(0, separator)), key.substring(separator + 1), value, depth);
        } else if (entityDictionaryService.getAssociation(toQName(key)) != null) {
            query.andIndexCondition(IndexCondition.terms(IndexContract.field(toQName(key), namespaceService), splitValues(value)));
        } else {
            addPropertyCriterion(query, toQName(key), value);
        }
    }

    /**
     * Keeps the operators of the data list grid filters: {@code a..b} is a range (open on an empty side), {@code ^a} a
     * prefix, anything else a full text clause.
     */
    private static void addPropertyCriterion(BeCPGQueryBuilder query, QName property, String value) {
        int range = value.indexOf(RANGE_SEPARATOR);
        if (range >= 0) {
            query.andBetween(property, boundOrDefault(value.substring(0, range), RANGE_MIN),
                    boundOrDefault(value.substring(range + RANGE_SEPARATOR.length()), RANGE_MAX));
        } else if (value.startsWith(STARTS_WITH)) {
            query.andPropQuery(property, value.substring(STARTS_WITH.length()) + WILDCARD);
        } else {
            query.andPropQuery(property, textQuery(value));
        }
    }

    private static String boundOrDefault(String bound, String openBound) {
        return bound.isBlank() ? openBound : bound.trim();
    }

    private void addPathCriterion(BeCPGQueryBuilder query, QName first, String rest, String value, int depth) {
        if (depth >= MAX_PATH_DEPTH) {
            logger.warn("Ignoring the nested criterion " + first + PATH_SEPARATOR + rest + ": maximum path depth " + MAX_PATH_DEPTH + " reached");
            return;
        }
        if (entityDictionaryService.getAssociation(first) != null) {
            NestedTargets reached = findTargets(first, Map.of(rest, value), depth + 1);
            reached.warnings().forEach(query::addWarning);
            query.andIndexCondition(IndexCondition.terms(IndexContract.field(first, namespaceService), toStrings(reached.targets())));
        } else if (entityDictionaryService.isSubClass(first, BeCPGModel.TYPE_ENTITYLIST_ITEM)) {
            IndexCondition line = IndexCondition.terms(IndexContract.field(toQName(rest), namespaceService), splitValues(value));
            query.andNested(first, List.of(line));
        } else {
            logger.warn("Ignoring the nested criterion " + first + PATH_SEPARATOR + rest + ": " + first + " is neither an association nor a data list type");
        }
    }

    private static String textQuery(String value) {
        if (value.contains(WILDCARD)) {
            return value;
        }
        return QUOTE + value.replace("\\", "\\\\").replace(QUOTE, "") + QUOTE;
    }

    private static List<String> splitValues(String value) {
        List<String> values = new ArrayList<>();
        for (String part : value.split(VALUE_SEPARATOR)) {
            if (!part.isBlank()) {
                values.add(part.trim());
            }
        }
        return values;
    }

    private static List<String> toStrings(List<NodeRef> nodeRefs) {
        List<String> values = new ArrayList<>(nodeRefs.size());
        for (NodeRef nodeRef : nodeRefs) {
            values.add(nodeRef.toString());
        }
        return values;
    }

    private SearchWarning.Label label(QName association, AssociationDefinition definition) {
        String name = association.toPrefixString(namespaceService);
        String title = definition != null ? entityDictionaryService.getTitle(definition, null) : null;
        return new SearchWarning.Label(name, title != null ? title : name);
    }

    /**
     * Gives the titles of the criteria, the attributes of a path being separated by {@value #PATH_TITLE_SEPARATOR}.
     */
    String criteriaTitles(Map<String, String> targetCriteria) {
        List<String> titles = new ArrayList<>(targetCriteria.size());
        for (String key : targetCriteria.keySet()) {
            List<String> pathTitles = new ArrayList<>();
            for (String part : key.split(Pattern.quote(PATH_SEPARATOR))) {
                pathTitles.add(attributeTitle(part));
            }
            titles.add(String.join(PATH_TITLE_SEPARATOR, pathTitles));
        }
        return String.join(TITLE_SEPARATOR, titles);
    }

    private String attributeTitle(String prefixedName) {
        QName name = toQName(prefixedName);
        ClassAttributeDefinition attribute = entityDictionaryService.getProperty(name);
        if (attribute == null) {
            attribute = entityDictionaryService.getAssociation(name);
        }
        String title = attribute != null ? entityDictionaryService.getTitle(attribute, null) : classTitle(name);
        return title != null ? title : prefixedName.trim();
    }

    private String classTitle(QName name) {
        ClassDefinition definition = entityDictionaryService.getClass(name);
        return definition != null ? definition.getTitle(entityDictionaryService) : null;
    }

    private QName toQName(String prefixedName) {
        return QName.createQName(prefixedName.trim(), namespaceService);
    }
}
