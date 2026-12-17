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

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.alfresco.repo.dictionary.IndexTokenisationMode;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.namespace.NamespaceException;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import fr.becpg.repo.system.SystemConfigurationService;
import fr.becpg.repo.system.TypeConfigurationResolver;

/**
 * Tells which fields a text is searched on for a type, in the association suggestions and in the quick search of the
 * search page alike.
 * <p>
 * The fields of a type are set by <code>beCPG.searchTemplate.&lt;type&gt;</code>, for instance
 * <code>beCPG.searchTemplate.bcpg_rawMaterial=%(cm:name bcpg:erpCode bcpg:code bcpg:eanCode)</code>, and are
 * inherited from the parent types. The former key <code>beCPG.autocomplete.searchTemplate.&lt;type&gt;</code> is still
 * read when the new one is not set. The search page searches the fields of
 * <code>beCPG.defaultSearchTemplate</code> together with the fields of the searched type.
 * <p>
 * The fields the index keeps as typed (untokenised, such as the ERP code) are the code fields: the typed text is also
 * searched on them as a whole code, see {@link FreeTextQueryBuilder#codeQuery(String, List)}.
 */
@Service("searchTemplateResolver")
public class SearchTemplateResolver {

	/** Key prefix of the search template of a type. */
	public static final String SEARCH_TEMPLATE_PREFIX = "beCPG.searchTemplate.";

	/** Key prefix of the search template of a type in the association suggestions, before 26.3. */
	static final String LEGACY_AUTOCOMPLETE_PREFIX = "beCPG.autocomplete.searchTemplate.";

	/** Key of the search template of the search page. */
	static final String DEFAULT_SEARCH_TEMPLATE_KEY = "beCPG.defaultSearchTemplate";

	private static final String PREFIX_SEPARATOR = ":";

	private static final Log logger = LogFactory.getLog(SearchTemplateResolver.class);

	@Autowired
	private TypeConfigurationResolver typeConfigurationResolver;

	@Autowired
	private SystemConfigurationService systemConfigurationService;

	@Autowired
	private DictionaryService dictionaryService;

	@Autowired
	private NamespaceService namespaceService;

	/**
	 * Gives the search template set for a type or for its nearest parent type.
	 *
	 * @param type the searched type
	 * @return the template, empty when no type of its hierarchy has one
	 */
	public Optional<String> templateOf(QName type) {
		if (type == null) {
			return Optional.empty();
		}
		Optional<String> template = typeConfigurationResolver.resolve(SEARCH_TEMPLATE_PREFIX, type);
		if (template.isPresent()) {
			return template;
		}
		return typeConfigurationResolver.resolve(LEGACY_AUTOCOMPLETE_PREFIX, type);
	}

	/**
	 * Gives the search template of the search page: the fields of the default template, then the fields set for the
	 * searched type.
	 *
	 * @param datatype the searched type, null when every type is searched
	 * @return the template
	 */
	public String searchPageTemplate(QName datatype) {
		Set<String> fields = new LinkedHashSet<>(FreeTextQueryBuilder.templateFields(systemConfigurationService.confValue(DEFAULT_SEARCH_TEMPLATE_KEY)));
		templateOf(datatype).ifPresent(template -> fields.addAll(FreeTextQueryBuilder.templateFields(template)));
		return FreeTextQueryBuilder.toTemplate(fields);
	}

	/**
	 * Lists the fields of a template the index keeps as typed, on which the text is also searched as a code.
	 *
	 * @param template the search template
	 * @return the prefixed names of its untokenised properties
	 */
	public List<String> codeFields(String template) {
		List<String> codeFields = new ArrayList<>();
		for (String field : FreeTextQueryBuilder.templateFields(template)) {
			if (isUntokenised(field)) {
				codeFields.add(field);
			}
		}
		return codeFields;
	}

	private boolean isUntokenised(String field) {
		if (!field.contains(PREFIX_SEPARATOR)) {
			return false;
		}
		try {
			PropertyDefinition propertyDef = dictionaryService.getProperty(QName.createQName(field, namespaceService));
			return (propertyDef != null) && IndexTokenisationMode.FALSE.equals(propertyDef.getIndexTokenisationMode());
		} catch (NamespaceException e) {
			logger.debug("Unknown field in search template: " + field);
			return false;
		}
	}
}
