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
package fr.becpg.repo.autocomplete.impl.extractors;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.repo.security.permissions.AccessDeniedException;
import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.namespace.NamespaceException;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.becpg.config.format.PropertyFormats;
import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.AttributeExtractorService;
import fr.becpg.repo.security.SecurityService;
import fr.becpg.repo.system.TypeConfigurationResolver;

/**
 * Reads what tells a suggestion from its homonyms: a line of details (codes, supplier, family) and its state, as the
 * system configuration sets them per type.
 * <p>
 * <code>beCPG.autocomplete.details.&lt;type&gt;</code> lists the fields of the line, comma separated; fields joined by
 * <code>&gt;</code> make one part, such as a family and its sub-family. A field is a property or an association, of
 * which the first readable target is shown. <code>beCPG.autocomplete.state.&lt;type&gt;</code> names the state
 * property. Both are inherited from the parent types. A field the user may not read, by its security rules or by the
 * permissions of the target node, is left out.
 */
@Service("suggestionDetailsReader")
public class SuggestionDetailsReader {

	/** Metadata key of the line of details. */
	public static final String DETAILS_KEY = "details";
	/** Metadata key of the state value. */
	public static final String STATE_KEY = "state";
	/** Metadata key of the state label, in the language of the user. */
	public static final String STATE_LABEL_KEY = "stateLabel";
	/** State of a deleted suggestion, also the end of its CSS class {@code ac-state-Deleted}. */
	static final String DELETED_STATE = "Deleted";

	/** Key prefix of the fields of the line of details of a type. */
	static final String DETAILS_CONF_PREFIX = "beCPG.autocomplete.details.";
	/** Key prefix of the state property of a type. */
	static final String STATE_CONF_PREFIX = "beCPG.autocomplete.state.";

	private static final String PART_SEPARATOR = ",";
	private static final String FIELD_SEPARATOR = ">";
	private static final String DETAILS_JOINER = " · ";
	private static final String HIERARCHY_JOINER = " > ";

	private static final Log logger = LogFactory.getLog(SuggestionDetailsReader.class);

	@Autowired
	@Qualifier("NodeService")
	private NodeService nodeService;
	@Autowired
	private NamespaceService namespaceService;
	@Autowired
	private DictionaryService dictionaryService;
	@Autowired
	private AttributeExtractorService attributeExtractorService;
	@Autowired
	private AssociationService associationService;
	@Autowired
	private SecurityService securityService;
	@Autowired
	private PermissionService permissionService;
	@Autowired
	private TypeConfigurationResolver typeConfigurationResolver;

	/**
	 * Adds the details and the state of a suggestion to its metadata, when its type has some.
	 *
	 * @param nodeRef the suggested node
	 * @param type its type
	 * @param metadatas the metadata of the suggestion, completed in place
	 */
	public void addDetails(NodeRef nodeRef, QName type, Map<String, String> metadatas) {
		SuggestionLayout layout = layoutOf(type);
		if (!layout.isEmpty()) {
			ReadableFields readableFields = new ReadableFields(nodeRef, type, securityService.getFieldsWithRules(nodeRef, type));
			Map<QName, Serializable> properties = nodeService.getProperties(nodeRef);
			String details = readDetails(layout, readableFields, properties);
			if (!details.isEmpty()) {
				metadatas.put(DETAILS_KEY, details);
			}
			addState(layout, readableFields, properties, metadatas);
		}
		markDeleted(nodeRef, metadatas);
	}

	/**
	 * Shows a deleted suggestion as such, in place of its state: the search offers deleted characteristics so that
	 * the entities still using them can be found.
	 *
	 * @param nodeRef the suggested node
	 * @param metadatas the metadata of the suggestion, completed in place
	 */
	private void markDeleted(NodeRef nodeRef, Map<String, String> metadatas) {
		if (Boolean.TRUE.equals(nodeService.getProperty(nodeRef, BeCPGModel.PROP_IS_DELETED))) {
			PropertyDefinition definition = dictionaryService.getProperty(BeCPGModel.PROP_IS_DELETED);
			metadatas.put(STATE_KEY, DELETED_STATE);
			metadatas.put(STATE_LABEL_KEY, definition != null ? definition.getTitle(dictionaryService) : DELETED_STATE);
		}
	}

	private SuggestionLayout layoutOf(QName type) {
		return SuggestionLayout.parse(typeConfigurationResolver.resolve(DETAILS_CONF_PREFIX, type).orElse(""),
				typeConfigurationResolver.resolve(STATE_CONF_PREFIX, type).orElse(""));
	}

	private String readDetails(SuggestionLayout layout, ReadableFields readableFields, Map<QName, Serializable> properties) {
		List<String> parts = new ArrayList<>();
		for (List<String> part : layout.parts()) {
			List<String> values = new ArrayList<>();
			for (String field : part) {
				String value = readField(field, readableFields, properties);
				if ((value != null) && !value.isBlank()) {
					values.add(value);
				}
			}
			if (!values.isEmpty()) {
				parts.add(String.join(HIERARCHY_JOINER, values));
			}
		}
		return String.join(DETAILS_JOINER, parts);
	}

	private void addState(SuggestionLayout layout, ReadableFields readableFields, Map<QName, Serializable> properties, Map<String, String> metadatas) {
		QName stateField = toQName(layout.stateField());
		if ((stateField == null) || !isReadable(readableFields, stateField)) {
			return;
		}
		Serializable state = properties.get(stateField);
		if (state != null) {
			metadatas.put(STATE_KEY, state.toString());
			metadatas.put(STATE_LABEL_KEY, readProperty(stateField, state));
		}
	}

	/**
	 * Reads the text of a field, a property or the first readable target of an association.
	 *
	 * @param field the prefixed field name
	 * @param readableFields the fields the user may read
	 * @param properties the properties of the node
	 * @return the text, or null when the field is unknown, unreadable or empty
	 */
	private String readField(String field, ReadableFields readableFields, Map<QName, Serializable> properties) {
		QName fieldQName = toQName(field);
		if ((fieldQName == null) || !isReadable(readableFields, fieldQName)) {
			return null;
		}
		try {
			if (dictionaryService.getProperty(fieldQName) != null) {
				Serializable value = properties.get(fieldQName);
				return value == null ? null : readProperty(fieldQName, value);
			}
			AssociationDefinition associationDef = dictionaryService.getAssociation(fieldQName);
			return associationDef == null ? null : readFirstTarget(readableFields.nodeRef(), fieldQName);
		} catch (AccessDeniedException e) {
			logger.debug("Suggestion detail not readable: " + field);
			return null;
		}
	}

	private String readProperty(QName propertyQName, Serializable value) {
		PropertyDefinition propertyDef = dictionaryService.getProperty(propertyQName);
		return attributeExtractorService.getStringValue(propertyDef, value, new PropertyFormats(false));
	}

	private String readFirstTarget(NodeRef nodeRef, QName associationQName) {
		for (NodeRef targetNodeRef : associationService.getTargetAssocs(nodeRef, associationQName)) {
			if (AccessStatus.ALLOWED.equals(permissionService.hasReadPermission(targetNodeRef))) {
				return attributeExtractorService.extractPropName(targetNodeRef);
			}
		}
		return null;
	}

	private QName toQName(String field) {
		if ((field == null) || field.isBlank()) {
			return null;
		}
		try {
			return QName.createQName(field, namespaceService);
		} catch (NamespaceException e) {
			logger.warn("Unknown field in the suggestion details configuration: " + field);
			return null;
		}
	}

	/**
	 * The fields a user may read on a node: every field without security rule, and the ruled ones the rules leave
	 * readable.
	 *
	 * @param nodeRef the node
	 * @param type its type
	 * @param ruledFields the prefixed names of the fields of the type a security rule is set on
	 */
	private record ReadableFields(NodeRef nodeRef, QName type, Set<String> ruledFields) {
	}

	/**
	 * Tells whether the user may read a field of a node, by the security rules set on its type.
	 *
	 * @param readableFields the node and the fields of its type a rule is set on
	 * @param field the field
	 * @return true when no rule hides the field
	 */
	private boolean isReadable(ReadableFields readableFields, QName field) {
		if (!readableFields.ruledFields().contains(field.toPrefixString(namespaceService))) {
			return true;
		}
		return securityService.computeAccessMode(readableFields.nodeRef(), readableFields.type(), field) != SecurityService.NONE_ACCESS;
	}

	/**
	 * Where the details of a suggestion come from.
	 *
	 * @param parts the parts of the line of details, each made of fields
	 * @param stateField the prefixed name of the state property, empty when the type has none
	 */
	record SuggestionLayout(List<List<String>> parts, String stateField) {

		/**
		 * Reads the configuration of a type.
		 *
		 * @param details the fields of the line, comma separated, the fields of a part joined by "&gt;"
		 * @param stateField the state property, possibly empty
		 * @return the layout
		 */
		static SuggestionLayout parse(String details, String stateField) {
			List<List<String>> parts = new ArrayList<>();
			for (String part : details.split(PART_SEPARATOR)) {
				List<String> fields = new ArrayList<>();
				for (String field : part.split(FIELD_SEPARATOR)) {
					if (!field.isBlank()) {
						fields.add(field.trim());
					}
				}
				if (!fields.isEmpty()) {
					parts.add(fields);
				}
			}
			return new SuggestionLayout(parts, stateField.trim());
		}

		boolean isEmpty() {
			return parts.isEmpty() && stateField.isEmpty();
		}
	}
}
