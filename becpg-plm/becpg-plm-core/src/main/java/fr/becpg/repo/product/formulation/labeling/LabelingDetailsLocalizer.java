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
 * You should have received a copy of the GNU Lesser General Public License along with beCPG.
 *  If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.repo.product.formulation.labeling;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.StoreRef;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;

/**
 * Translates the labeling details tree stored at formulation
 * ({@code bcpg:illLogValue}) into the locale of the user reading it.
 *
 * The tree is written in the locale of the user who formulated the product.
 * Only trees flagged {@link #LOCALIZABLE} at formulation are translated, so
 * trees formulated before are returned as they were. A legal name flagged
 * {@link #FIXED_LEGAL} (rename rule, CEE code, aggregate label) is kept, and
 * every value that cannot be resolved keeps the stored one.
 *
 * @author matthieu
 */
public class LabelingDetailsLocalizer {

    /** Legal name of the node, decorated (allergens, footnotes). */
    public static final String LEGAL = "legal";
    /** Characteristic name of the node. */
    public static final String NAME = "name";
    /** Node reference of the component. */
    public static final String NODE_REF = "nodeRef";
    /** CSS class of the node in the details popup. */
    public static final String CSS_CLASS = "cssClass";
    /** Child nodes. */
    public static final String CHILDREN = "children";
    /** Translated declaration type label. */
    public static final String DECLARATION = "decl";
    /** Declaration type code. */
    public static final String DECLARATION_TYPE = "declType";
    /** Set on the root of a tree that carries what its translation needs. */
    public static final String LOCALIZABLE = "localizable";
    /** Set when the legal name does not come from the component and must be kept. */
    public static final String FIXED_LEGAL = "fixedLegal";
    /** Set when the plural legal name was used. */
    public static final String PLURAL = "plural";
    /** Legal name before its decoration, stored only when it differs from the legal name. */
    public static final String BASE_LEGAL = "base";
    /** Set on the root when legal names are uncapitalized. */
    public static final String UNCAPITALIZE = "uncapitalize";
    /** Allergen names. */
    public static final String ALLERGENS = "allergens";
    /** Allergen node ids, in the order of {@link #ALLERGENS}. */
    public static final String ALLERGEN_REFS = "allergenRefs";
    /** Geographic origin names. */
    public static final String GEO_ORIGINS = "geoOrigins";
    /** Geographic origin node ids, in the order of {@link #GEO_ORIGINS}. */
    public static final String GEO_ORIGIN_REFS = "geoOriginRefs";
    /** Bio origin names. */
    public static final String BIO_ORIGINS = "bioOrigins";
    /** Bio origin node ids, in the order of {@link #BIO_ORIGINS}. */
    public static final String BIO_ORIGIN_REFS = "bioOriginRefs";

    private static final Pattern NODE_ID_PATTERN = Pattern.compile("[0-9a-fA-F-]{36}");

    private static final Log logger = LogFactory.getLog(LabelingDetailsLocalizer.class);

    private final LabelingDetailsLabels labels;

    /**
     * Creates a localizer reading its labels from the given source.
     *
     * @param labels the labels in the locale of the reader
     */
    public LabelingDetailsLocalizer(LabelingDetailsLabels labels) {
        this.labels = labels;
    }

    /**
     * Translates a labeling details tree.
     *
     * @param jsonTree the tree stored at formulation, may be null or empty
     * @return the translated tree, or the input when it cannot be parsed
     */
    public String localize(String jsonTree) {
        if ((jsonTree == null) || jsonTree.isBlank()) {
            return jsonTree;
        }
        try {
            JSONObject root = (JSONObject) new JSONParser().parse(jsonTree);
            if (!Boolean.TRUE.equals(root.get(LOCALIZABLE))) {
                return jsonTree;
            }
            localizeNode(root, Boolean.TRUE.equals(root.get(UNCAPITALIZE)));
            return root.toJSONString();
        } catch (ParseException | ClassCastException e) {
            logger.warn("Cannot translate labeling details, returning them as stored: " + e.getMessage());
            return jsonTree;
        }
    }

    private void localizeNode(JSONObject node, boolean uncapitalize) {
        localizeDeclaration(node);
        localizeCharacts(node, ALLERGEN_REFS, ALLERGENS);
        localizeCharacts(node, GEO_ORIGIN_REFS, GEO_ORIGINS);
        localizeCharacts(node, BIO_ORIGIN_REFS, BIO_ORIGINS);
        if (!Boolean.TRUE.equals(node.get(FIXED_LEGAL))) {
            findNodeRef(node.get(NODE_REF)).ifPresent(nodeRef -> localizeNames(node, nodeRef, uncapitalize));
        }
        if (node.get(CHILDREN) instanceof List<?> children) {
            for (Object child : children) {
                if (child instanceof JSONObject childNode) {
                    localizeNode(childNode, uncapitalize);
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void localizeDeclaration(JSONObject node) {
        if (node.get(DECLARATION_TYPE) instanceof String declarationType) {
            labels.findDeclarationTypeLabel(declarationType).ifPresent(label -> node.put(DECLARATION, label));
        }
    }

    @SuppressWarnings("unchecked")
    private void localizeCharacts(JSONObject node, String refsKey, String namesKey) {
        if ((node.get(refsKey) instanceof List<?> refs) && (node.get(namesKey) instanceof List<?> names) && (refs.size() == names.size())) {
            JSONArray localized = new JSONArray();
            for (int i = 0; i < refs.size(); i++) {
                Object storedName = names.get(i);
                localized.add(findNodeRef(refs.get(i)).flatMap(labels::findCharactLabel).map(Object.class::cast).orElse(storedName));
            }
            node.put(namesKey, localized);
        }
    }

    @SuppressWarnings("unchecked")
    private void localizeNames(JSONObject node, NodeRef nodeRef, boolean uncapitalize) {
        Optional<String> legalName = labels.findLegalName(nodeRef, Boolean.TRUE.equals(node.get(PLURAL)));
        legalName.map(name -> uncapitalize ? LabelingLegalNames.uncapitalize(name) : name)
                .filter(name -> !name.equals(storedBaseLegalName(node)))
                .ifPresent(name -> node.put(LEGAL, name));
        labels.findCharactName(nodeRef).ifPresent(name -> node.put(NAME, name));
    }

    /**
     * Returns the legal name stored at formulation, before its decoration. When
     * the translation gives the same name, the decorated legal name (allergens,
     * footnotes) is kept; otherwise the translated name replaces it without
     * decoration, the allergens and origins being listed apart.
     */
    private static Object storedBaseLegalName(JSONObject node) {
        Object base = node.get(BASE_LEGAL);
        return base != null ? base : node.get(LEGAL);
    }

    private static Optional<NodeRef> findNodeRef(Object value) {
        if (value instanceof String reference) {
            if (NodeRef.isNodeRef(reference)) {
                return Optional.of(new NodeRef(reference));
            }
            if (NODE_ID_PATTERN.matcher(reference).matches()) {
                return Optional.of(new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, reference));
            }
        }
        return Optional.empty();
    }

}
