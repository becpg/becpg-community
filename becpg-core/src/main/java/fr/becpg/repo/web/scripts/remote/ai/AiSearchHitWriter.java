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
package fr.becpg.repo.web.scripts.remote.ai;

import java.io.Serializable;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.NamespacePrefixResolver;
import org.alfresco.service.namespace.QName;
import org.json.JSONObject;

import fr.becpg.model.BeCPGModel;

/**
 * Writes one compact hit of the AI search ({@code /becpg/remote/ai/search}): node reference, type,
 * name, code and the projected fields. The code and the projected fields go through the field read
 * check, so a field a security rule hides from the user is left out, as in the remote export (#37820).
 * The name stays: it identifies the node, like in the remote export.
 *
 * @author matthieu
 */
class AiSearchHitWriter {

	private static final String NODE_REF = "nodeRef";
	private static final String TYPE = "type";
	private static final String NAME = "name";
	private static final String CODE = "code";
	private static final String FIELDS = "fields";

	private final NamespacePrefixResolver namespaceResolver;
	private final Set<QName> projectedFields;
	private final BiPredicate<NodeRef, QName> canReadField;

	/**
	 * @param namespaceResolver resolves the prefixes written in the hit
	 * @param projectedFields the fields asked for by the caller, may be empty
	 * @param canReadField whether the user may read a field of a node
	 */
	AiSearchHitWriter(NamespacePrefixResolver namespaceResolver, Set<QName> projectedFields, BiPredicate<NodeRef, QName> canReadField) {
		this.namespaceResolver = namespaceResolver;
		this.projectedFields = projectedFields;
		this.canReadField = canReadField;
	}

	/**
	 * Builds the hit of a node.
	 *
	 * @param nodeRef the node found
	 * @param type the type of the node
	 * @param properties the properties of the node
	 * @return the hit
	 */
	JSONObject write(NodeRef nodeRef, QName type, Map<QName, Serializable> properties) {
		JSONObject hit = new JSONObject();
		hit.put(NODE_REF, nodeRef.toString());
		hit.put(TYPE, type.toPrefixString(namespaceResolver));
		putIfPresent(hit, NAME, properties.get(ContentModel.PROP_NAME));
		if (canReadField.test(nodeRef, BeCPGModel.PROP_CODE)) {
			putIfPresent(hit, CODE, properties.get(BeCPGModel.PROP_CODE));
		}
		JSONObject fields = readableFields(nodeRef, properties);
		if (fields.length() > 0) {
			hit.put(FIELDS, fields);
		}
		return hit;
	}

	private JSONObject readableFields(NodeRef nodeRef, Map<QName, Serializable> properties) {
		JSONObject fields = new JSONObject();
		for (QName field : projectedFields) {
			Serializable value = properties.get(field);
			if ((value != null) && canReadField.test(nodeRef, field)) {
				fields.put(field.toPrefixString(namespaceResolver), value.toString());
			}
		}
		return fields;
	}

	private static void putIfPresent(JSONObject hit, String key, Serializable value) {
		if (value != null) {
			hit.put(key, value.toString());
		}
	}
}
