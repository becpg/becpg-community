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
package fr.becpg.repo.system;

import java.util.Optional;

import org.alfresco.service.cmr.dictionary.ClassDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Reads a setting of a type from the system configuration, inherited from the parent types.
 * <p>
 * The setting of a type is read under its key prefix followed by the prefixed type name, the colon being replaced by
 * an underscore, for instance <code>beCPG.searchTemplate.bcpg_rawMaterial</code>. When the type has no such setting,
 * the setting of its parent type applies, then the one of the parent of its parent, and so on: a setting of
 * <code>bcpg:product</code> applies to every product type. The values come from the system configuration of the
 * administration, then from <code>alfresco-global.properties</code> and the beCPG configuration files.
 * <p>
 * The class holds no state and is safe for concurrent use; the system configuration caches the values.
 */
@Service("typeConfigurationResolver")
public class TypeConfigurationResolver {

	private static final char PREFIX_SEPARATOR = ':';
	private static final char KEY_SEPARATOR = '_';

	@Autowired
	private SystemConfigurationService systemConfigurationService;

	@Autowired
	private DictionaryService dictionaryService;

	@Autowired
	private NamespaceService namespaceService;

	/**
	 * Reads the setting of a type, or of its nearest parent type that has one.
	 *
	 * @param keyPrefix the key prefix of the setting, ending with a dot, such as <code>beCPG.searchTemplate.</code>
	 * @param type the type
	 * @return the setting, empty when neither the type nor its parents have one
	 */
	public Optional<String> resolve(String keyPrefix, QName type) {
		QName currentType = type;
		while (currentType != null) {
			String value = systemConfigurationService.confValue(keyOf(keyPrefix, currentType));
			if ((value != null) && !value.isBlank()) {
				return Optional.of(value.trim());
			}
			currentType = parentOf(currentType);
		}
		return Optional.empty();
	}

	/**
	 * Gives the key of the setting of a type.
	 *
	 * @param keyPrefix the key prefix of the setting
	 * @param type the type
	 * @return the key, such as <code>beCPG.searchTemplate.bcpg_rawMaterial</code>
	 */
	public String keyOf(String keyPrefix, QName type) {
		return keyPrefix + type.toPrefixString(namespaceService).replace(PREFIX_SEPARATOR, KEY_SEPARATOR);
	}

	private QName parentOf(QName type) {
		ClassDefinition classDefinition = dictionaryService.getClass(type);
		return classDefinition == null ? null : classDefinition.getParentName();
	}
}
