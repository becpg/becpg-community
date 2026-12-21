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
package fr.becpg.repo.search.embedding;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.ClassDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.NamespaceException;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.extensions.surf.util.I18NUtil;
import org.springframework.stereotype.Service;

import fr.becpg.repo.entity.EntityListDAO;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.AttributeExtractorService;

/**
 * Writes, for each entity, one text per aspect of {@link EmbeddingAspectConfig}: a line per entity field
 * ({@code <field title>: <values>}) and per data list ({@code <list title>: <row>; <row>}), the values as a user reads them
 * (association targets by their name, booleans by the title of the true ones, numbers without trailing zeros, dates left
 * out), in each configured locale. Run as a user who can read the entities (the system user for the indexer).
 */
@Service("embeddingTextService")
public class EmbeddingTextService {

	private static final Log logger = LogFactory.getLog(EmbeddingTextService.class);

	private static final String HOP = "|";
	private static final String LABEL_SEPARATOR = ": ";
	private static final String VALUE_SEPARATOR = ", ";
	private static final String ROW_SEPARATOR = "; ";
	private static final String LINE_SEPARATOR = "\n";
	private static final String ANY_VALUE = "*";
	private static final Pattern HTML_TAG = Pattern.compile("<[^>]*>");
	private static final Pattern BLANKS = Pattern.compile("\\s+");

	private final NodeService nodeService;
	private final DictionaryService dictionaryService;
	private final NamespaceService namespaceService;
	private final EntityListDAO entityListDAO;
	private final AssociationService associationService;
	private final AttributeExtractorService attributeExtractorService;

	/**
	 * @param nodeService reads the properties
	 * @param dictionaryService gives the titles and the types
	 * @param namespaceService resolves the prefixed names
	 * @param entityListDAO reads the data lists
	 * @param associationService reads the association targets
	 * @param attributeExtractorService names the targets
	 */
	public EmbeddingTextService(@Qualifier("nodeService") NodeService nodeService, @Qualifier("dictionaryService") DictionaryService dictionaryService,
			@Qualifier("namespaceService") NamespaceService namespaceService,
			EntityListDAO entityListDAO, AssociationService associationService, AttributeExtractorService attributeExtractorService) {
		this.nodeService = nodeService;
		this.dictionaryService = dictionaryService;
		this.namespaceService = namespaceService;
		this.entityListDAO = entityListDAO;
		this.associationService = associationService;
		this.attributeExtractorService = attributeExtractorService;
	}

	/**
	 * The text of one aspect.
	 *
	 * @param aspect the aspect name
	 * @param text its text, never blank
	 */
	public record AspectText(String aspect, String text) {
	}

	/**
	 * @param entities the entities
	 * @param config the aspects
	 * @return the texts of each existing entity that has one, in the order of the entities
	 */
	public Map<NodeRef, List<AspectText>> build(Collection<NodeRef> entities, EmbeddingAspectConfig config) {
		Map<NodeRef, List<AspectText>> texts = new LinkedHashMap<>();
		Locale locale = I18NUtil.getLocale();
		Locale contentLocale = I18NUtil.getContentLocale();
		try {
			for (NodeRef entity : entities) {
				if (nodeService.exists(entity)) {
					List<AspectText> aspects = buildEntity(entity, config);
					if (!aspects.isEmpty()) {
						texts.put(entity, aspects);
					}
				}
			}
		} finally {
			I18NUtil.setLocale(locale);
			I18NUtil.setContentLocale(contentLocale);
		}
		return texts;
	}

	private List<AspectText> buildEntity(NodeRef entity, EmbeddingAspectConfig config) {
		QName type = nodeService.getType(entity);
		List<AspectText> texts = new ArrayList<>();
		int facts = 0;
		for (EmbeddingAspect aspect : config.aspects()) {
			if (!appliesTo(aspect, type)) {
				continue;
			}
			Set<String> variants = new LinkedHashSet<>();
			int aspectFacts = 0;
			for (Locale locale : config.locales()) {
				I18NUtil.setLocale(locale);
				I18NUtil.setContentLocale(locale);
				AspectContent content = aspectContent(entity, aspect, config.nameFields());
				if (!content.text().isBlank()) {
					variants.add(content.text());
				}
				aspectFacts = Math.max(aspectFacts, content.facts());
			}
			facts += aspectFacts;
			String text = String.join(LINE_SEPARATOR, variants);
			if (!text.isBlank()) {
				texts.add(new AspectText(aspect.name(), text.length() > config.maxTextLength() ? text.substring(0, config.maxTextLength()) : text));
			}
		}
		if (facts < config.minFacts()) {
			if (logger.isDebugEnabled()) {
				logger.debug("No embedding text for " + entity + ": " + facts + " facts besides its name, " + config.minFacts() + " needed");
			}
			return List.of();
		}
		return texts;
	}

	private boolean appliesTo(EmbeddingAspect aspect, QName type) {
		if (aspect.types().isEmpty()) {
			return true;
		}
		for (String name : aspect.types()) {
			QName candidate = qname(name);
			if (candidate != null && dictionaryService.isSubClass(type, candidate)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * The text of an aspect in the current locale, and its number of facts: the values of its fields that do not only
	 * name the entity, and the rows of its lists.
	 */
	private record AspectContent(String text, int facts) {
	}

	private AspectContent aspectContent(NodeRef entity, EmbeddingAspect aspect, List<String> nameFields) {
		List<String> lines = new ArrayList<>();
		int facts = 0;
		for (String field : aspect.fields()) {
			List<String> values = values(entity, field);
			if (!values.isEmpty()) {
				lines.add(title(field) + LABEL_SEPARATOR + String.join(VALUE_SEPARATOR, values));
				facts += nameFields.contains(field) ? 0 : values.size();
			}
		}
		for (EmbeddingAspect.ListSource list : aspect.lists()) {
			List<String> rows = rows(entity, list);
			if (!rows.isEmpty()) {
				lines.add(title(list.list()) + LABEL_SEPARATOR + String.join(ROW_SEPARATOR, rows));
				facts += rows.size();
			}
		}
		return new AspectContent(String.join(LINE_SEPARATOR, lines), facts);
	}

	private List<String> rows(NodeRef entity, EmbeddingAspect.ListSource source) {
		QName listType = qname(source.list());
		NodeRef container = listType == null ? null : entityListDAO.getListContainer(entity);
		NodeRef list = container == null ? null : entityListDAO.getList(container, listType);
		if (list == null) {
			return List.of();
		}
		List<NodeRef> items = new ArrayList<>(entityListDAO.getListItems(list, listType));
		items.removeIf(item -> !kept(item, source));
		QName sort = source.sort() == null ? null : qname(source.sort());
		if (sort != null) {
			items.sort(Comparator.comparingDouble((NodeRef item) -> number(nodeService.getProperty(item, sort))).reversed());
		}
		List<String> rows = new ArrayList<>();
		for (NodeRef item : items) {
			if (source.max() > 0 && rows.size() >= source.max()) {
				break;
			}
			List<String> cells = new ArrayList<>();
			for (String field : source.fields()) {
				cells.addAll(values(item, field));
			}
			if (!cells.isEmpty()) {
				rows.add(String.join(VALUE_SEPARATOR, cells));
			}
		}
		return rows;
	}

	private boolean kept(NodeRef item, EmbeddingAspect.ListSource source) {
		for (Map.Entry<String, String> condition : source.when().entrySet()) {
			if (!meets(item, condition.getKey(), condition.getValue())) {
				return false;
			}
		}
		return true;
	}

	private boolean meets(NodeRef item, String field, String expected) {
		if (ANY_VALUE.equals(expected)) {
			return !values(item, field).isEmpty();
		}
		QName property = qname(field);
		Serializable value = property == null ? null : nodeService.getProperty(item, property);
		return value != null && expected.equalsIgnoreCase(value.toString());
	}

	/**
	 * @param node an entity or a list row
	 * @param field a property, an association, or {@code assoc|property}
	 * @return its values as text, empty when unknown or empty
	 */
	List<String> values(NodeRef node, String field) {
		int hop = field.indexOf(HOP);
		QName first = qname(hop < 0 ? field : field.substring(0, hop));
		if (first == null) {
			return List.of();
		}
		AssociationDefinition association = dictionaryService.getAssociation(first);
		if (association != null) {
			List<String> values = new ArrayList<>();
			for (NodeRef target : associationService.getTargetAssocs(node, first)) {
				if (hop < 0) {
					addIfPresent(values, attributeExtractorService.extractPropName(target));
				} else {
					values.addAll(values(target, field.substring(hop + 1)));
				}
			}
			return distinct(values);
		}
		PropertyDefinition property = dictionaryService.getProperty(first);
		return property == null || hop >= 0 ? List.of() : propertyValues(property, nodeService.getProperty(node, first));
	}

	private List<String> propertyValues(PropertyDefinition property, Serializable value) {
		List<String> values = new ArrayList<>();
		if (value instanceof Collection<?> collection) {
			for (Object element : collection) {
				if (element instanceof Serializable serializable) {
					values.addAll(propertyValues(property, serializable));
				}
			}
		} else if (value instanceof Boolean flag) {
			if (flag) {
				addIfPresent(values, property.getTitle(dictionaryService));
			}
		} else if (value instanceof Number number) {
			if (Double.isFinite(number.doubleValue())) {
				values.add(new BigDecimal(number.toString()).stripTrailingZeros().toPlainString());
			}
		} else if (value instanceof NodeRef target) {
			if (nodeService.exists(target)) {
				addIfPresent(values, attributeExtractorService.extractPropName(target));
			}
		} else if (value instanceof MLText text) {
			addIfPresent(values, plainText(text.getClosestValue(I18NUtil.getContentLocale())));
		} else if (value instanceof String text) {
			addIfPresent(values, plainText(text));
		}
		return values;
	}

	private String title(String name) {
		QName qname = qname(name.contains(HOP) ? name.substring(0, name.indexOf(HOP)) : name);
		String title = null;
		if (qname != null) {
			PropertyDefinition property = dictionaryService.getProperty(qname);
			AssociationDefinition association = property == null ? dictionaryService.getAssociation(qname) : null;
			ClassDefinition type = property == null && association == null ? dictionaryService.getClass(qname) : null;
			if (property != null) {
				title = property.getTitle(dictionaryService);
			} else if (association != null) {
				title = association.getTitle(dictionaryService);
			} else if (type != null) {
				title = type.getTitle(dictionaryService);
			}
		}
		return title == null || title.isBlank() ? name.substring(name.indexOf(':') + 1) : title;
	}

	private QName qname(String prefixed) {
		try {
			QName qname = QName.createQName(prefixed.strip(), namespaceService);
			return dictionaryService.getProperty(qname) != null || dictionaryService.getAssociation(qname) != null
					|| dictionaryService.getClass(qname) != null ? qname : null;
		} catch (NamespaceException e) {
			return null;
		}
	}

	private static double number(Serializable value) {
		return value instanceof Number number ? number.doubleValue() : 0d;
	}

	/**
	 * Removes the markup of a rich text value (legal names hold HTML): the model reads words, not tags.
	 *
	 * @param text a text value, may be null
	 * @return the text without tags and with single spaces, null when the value is null
	 */
	static String plainText(String text) {
		return text == null ? null : BLANKS.matcher(HTML_TAG.matcher(text).replaceAll(" ")).replaceAll(" ").strip();
	}

	private static void addIfPresent(List<String> values, String value) {
		if (value != null && !value.isBlank()) {
			values.add(value.strip());
		}
	}

	private static List<String> distinct(List<String> values) {
		return new ArrayList<>(new LinkedHashSet<>(values));
	}
}
