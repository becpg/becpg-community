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
package fr.becpg.repo.autocomplete.impl.plugins;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.dictionary.IndexTokenisationMode;
import org.alfresco.service.cmr.dictionary.ClassDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.MLText;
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
import org.springframework.extensions.surf.util.I18NUtil;
import org.springframework.stereotype.Service;

import fr.becpg.api.BeCPGPublicApi;
import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.autocomplete.AutoCompleteExtractor;
import fr.becpg.repo.autocomplete.AutoCompletePage;
import fr.becpg.repo.autocomplete.AutoCompletePlugin;
import fr.becpg.repo.autocomplete.AutoCompleteService;
import fr.becpg.repo.autocomplete.impl.extractors.NodeRefAutoCompleteExtractor;
import fr.becpg.repo.autocomplete.impl.extractors.TargetAssocAutoCompleteExtractor;
import fr.becpg.repo.entity.AutoNumService;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.AttributeExtractorService;
import fr.becpg.repo.helper.BeCPGQueryHelper;
import fr.becpg.repo.helper.impl.EntitySourceAssoc;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.search.FreeTextQueryBuilder;
import fr.becpg.repo.system.SystemConfigurationService;

/**
 * <p>TargetAssocAutoCompletePlugin class.</p>
 *
 * <p>
 * Default autocomplete used to suggest target associations.
 * </p>
 *
 * <p>Example:</p>
 * <pre>
 * {@code
 * <control template="/org/alfresco/components/form/controls/autocomplete-association.ftl">
 *     <control-param name="ds">becpg/autocomplete/targetassoc/associations/bcpg:product?classNames=bcpg:entityTplAspect&amp;excludeProps=bcpg:entityTplEnabled%7Cfalse</control-param>
 *     <control-param name="pageLinkTemplate">entity-data-lists?list=View-properties&amp;nodeRef={nodeRef}</control-param>
 * </control>
 * }
 * </pre>
 *
 * <p>Datasources:</p>
 * <pre>
 * ds: /becpg/autocomplete/targetassoc/associations/{className}?classNames={classNames?}&amp;excludeProps={excludeProps?}&amp;path={path?}&amp;filter={}
 *
 * param: {className} type of item to retrieve.
 * param: {classNames} (optional) comma-separated list of classNames; can be used to filter by aspect or boost certain types (e.g., inc_ or ^).
 * param: {extra.searchTemplate} (optional) allows defining a custom search template.
 * </pre>
 *
 * <p>Examples:</p>
 * <pre>
 *   With aspect:
 *   classNames=bcpg:entityTplAspect
 *   Includes aspect (OR):
 *   classNames=inc_bcpg:entityTplAspect,inc_gs1:gs1Aspect
 *   Boost specific types:
 *   classNames=bcpg:rawMaterial^2
 *
 * param: {andProps} (optional/deprecated) comma-separated property|value pairs that items should have (filter=prop_to_filter|value).
 * param: {filter} (optional) same as andProps.
 * </pre>
 *
 * <p>Filter Examples:</p>
 * <pre>
 *  filter=prop_to_filter|value
 *	filter=cm:name|samplename
 *	filter=cm:name|{cm:title}
 *  filter=bcpg:code|{bcpg:code},cm:name|MP*
 *  filter=au:market|{au:market}
 *  filter=gs1:sortingBonusCriteria_or|{gs1:sortingBonusCriteria}  (when field is multiple; the default operator is AND; _or allows changing that).
 *  filter=bcpg:ingTypeV2|{htmlPropValue} (use the value of parent or parentAssoc control-param; @Since 4.2)
 * </pre>
 *
 * <p>Parameters:</p>
 * <pre>
 * param: {excludeProps} (optional) comma-separated property|value pairs that items should not have.
 * param: {excludeClassNames} (optional) comma-separated lists of classNames to exclude.
 * param: {path} (optional) retrieve items in a specific path; if the path doesn't contain /, it is relative to the current entity.
 * </pre>
 *
 * <p>Example Path:</p>
 * <pre>
 *  path=System/Characts/bcpg:entityLists/Contacts
 * </pre>
 *
 * <p>Additional Parameters:</p>
 * <pre>
 * param: {extra.filterByAssoc} return items that have the same association as the current entity.
 * </pre>
 *
 * <p>If a parent is provided, use it as the target association.</p>
 *
 * <p>If itemId is provided, use itemId as the entity; otherwise, use currentEntity.</p>
 *
 * <p>Examples:</p>
 * <pre>
 * becpg/autocomplete/product?extra.filterByAssoc=bcpg:plant
 * becpg/autocomplete/product?extra.filterByAssoc=bcpg:plant_or
 * </pre>
 *
 * <p>Example Control:</p>
 * <pre>
 * {@code
 *    <control template="/org/alfresco/components/form/controls/autocomplete-association.ftl">
 *       <control-param name="ds">becpg/autocomplete/targetassoc/associations/bcpg:entityV2?extra.filterByAssoc=bcpg:trademarkRef</control-param>
 *       <control-param name="parentAssoc">sample_plTrademark</control-param>
 *    </control>
 * }
 * </pre>
 *
 *
 * <pre>
 * param: {extra.getByAssoc} return items that are in association
 * </pre>
 *
 * <p>If a parent is provided, use it as the target association.</p>
 *
 * <p>If itemId is provided, use itemId as the entity; otherwise, use currentEntity.</p>
 *
 * <p>Examples:</p>
 * <pre>
 * becpg/autocomplete/bcpg:plant?extra.getByAssoc=bcpg:plant
 * </pre>
 *
 * <p>Example Control:</p>
 * <pre>
 * {@code
 *     <control template="/org/alfresco/components/form/controls/autocomplete-association.ftl">
 *          <control-param name="ds">becpg/autocomplete/targetassoc/associations/bcpg:ing?extra.getByAssoc=bcpg:linkedSearchAssociation&extra.characNameFormat={ml_bcpg:charactName} - {bcpg:casNumber}</control-param>
 *          <control-param name="parentAssoc">bcpg_ingListIng</control-param>
 *     </control>
 * }
 * </pre>
 *
 * @author matthieu
 * @version $Id: $Id
 */
@Service("targetAssocAutoCompletePlugin")
@BeCPGPublicApi
public class TargetAssocAutoCompletePlugin implements AutoCompletePlugin {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(TargetAssocAutoCompletePlugin.class);

	/** Constant <code>PROP_FILTER_BY_ASSOC="filterByAssoc"</code> */
	protected static final String PROP_FILTER_BY_ASSOC = "filterByAssoc";

	/** Constant <code>PROP_GET_BY_ASSOC="getByAssoc"</code> */
	protected static final String PROP_GET_BY_ASSOC = "getByAssoc";
	/** Constant <code>PROP_CHARAC_NAME_FORMAT="characNameFormat"</code> */
	protected static final String PROP_CHARAC_NAME_FORMAT = "characNameFormat";
	/** Constant <code>SOURCE_TYPE_TARGET_ASSOC="targetassoc"</code> */
	protected static final String SOURCE_TYPE_TARGET_ASSOC = "targetassoc";
	/** Constant <code>searchTemplate="%(cm:name bcpg:erpCode bcpg:code bcpg:l"{trunked}</code> */
	protected static final String DEFAULT_SEARCH_TEMPLATE = "%(cm:name bcpg:erpCode bcpg:code bcpg:legalName)";
	/** Constant <code>mixedSearchTemplate="%(cm:name bcpg:erpCode bcpg:code bcpg:c"{trunked}</code> */
	protected static final String MIXED_SEARCH_TEMPLATE = "%(cm:name bcpg:erpCode bcpg:code bcpg:charactName bcpg:legalName bcpg:lvValue)";
	/** Properties holding the label of a suggestion of any type, read in this order until one is set. */
	private static final List<QName> LABEL_PROPERTIES = List.of(BeCPGModel.PROP_CHARACT_NAME, BeCPGModel.PROP_LV_VALUE, ContentModel.PROP_NAME);
	/** Constant <code>charactSearchTemplate="%(bcpg:charactName bcpg:legalName)"</code> */
	protected static final String CHARACT_SEARCH_TEMPLATE = "%(bcpg:charactName bcpg:erpCode bcpg:legalName)";
	/** Constant <code>listValueSearchTemplate="%(bcpg:lvValue bcpg:legalName)"</code> */
	protected static final String LISTVALUE_SEARCH_TEMPLATE = "%(bcpg:lvValue bcpg:lvCode bcpg:legalName )";
	/** Constant <code>personSearchTemplate="%(cm:userName cm:firstName cm:lastName "{trunked}</code> */
	protected static final String PERSON_SEARH_TEMPLATE = "%(cm:userName cm:firstName cm:lastName cm:email)";

	/** Prefix of the system configuration key holding the search template of a target type, eg. <code>beCPG.autocomplete.searchTemplate.bcpg_geoOrigin</code> */
	protected static final String TYPE_SEARCH_TEMPLATE_CONF_PREFIX = "beCPG.autocomplete.searchTemplate.";

	/** Constant <code>PARAM_VALUES_SEPARATOR=","</code> */
	protected static final String PARAM_VALUES_SEPARATOR = ",";

	@Autowired
	@Qualifier("NodeService")
	protected NodeService nodeService;
	@Autowired
	protected NamespaceService namespaceService;
	@Autowired
	protected DictionaryService dictionaryService;
	@Autowired
	protected EntityDictionaryService entityDictionaryService;
	@Autowired
	protected AutoNumService autoNumService;
	@Autowired
	protected AttributeExtractorService attributeExtractorService;

	@Autowired
	protected TargetAssocAutoCompleteExtractor targetAssocValueExtractor;
	@Autowired
	protected AssociationService associationService;
	@Autowired
	private SystemConfigurationService systemConfigurationService;
	@Autowired
	private PermissionService permissionService;

	/** {@inheritDoc} */
	@Override
	public String[] getHandleSourceTypes() {
		return new String[] { SOURCE_TYPE_TARGET_ASSOC };
	}

	/** {@inheritDoc} */
	@Override
	public AutoCompletePage suggest(String sourceType, String query, Integer pageNum, Integer pageSize, Map<String, Serializable> props) {

		String path = (String) props.get(AutoCompleteService.PROP_PATH);
		String className = (String) props.get(AutoCompleteService.PROP_CLASS_NAME);
		String classNames = (String) props.get(AutoCompleteService.PROP_CLASS_NAMES);
		String[] arrClassNames = classNames != null ? classNames.split(PARAM_VALUES_SEPARATOR) : null;

		return suggestTargetAssoc(path, QName.createQName(className, namespaceService), query, pageNum, pageSize, arrClassNames, props);

	}

	/**
	 * Suggest target class according to query
	 *
	 * Query path : +PATH:"/app:company_home/cm:System/cm:Lists/cm:Nuts/*"
	 * +TYPE:"bcpg:nut" +@cm\:name:"Nut1*".
	 *
	 * @param type
	 *            the type
	 * @param query
	 *            the query
	 * @param props a {@link java.util.Map} object.
	 * @return the map
	 * @param path a {@link java.lang.String} object.
	 * @param pageNum a {@link java.lang.Integer} object.
	 * @param pageSize a {@link java.lang.Integer} object.
	 * @param arrClassNames an array of {@link java.lang.String} objects.
	 */
	@SuppressWarnings("unchecked")
	public AutoCompletePage suggestTargetAssoc(String path, QName type, String query, Integer pageNum, Integer pageSize, String[] arrClassNames,
			Map<String, Serializable> props) {

		if (logger.isDebugEnabled() && (arrClassNames != null)) {
			logger.debug("suggestTargetAssoc with arrClassNames : " + Arrays.toString(arrClassNames));
		}

		Map<String, String> extras = null;

		if (props != null) {
			extras = (HashMap<String, String>) props.get(AutoCompleteService.EXTRA_PARAM);
			if (extras != null) {
				String assocName = extras.get(PROP_GET_BY_ASSOC);
				final String characNameFormat = extras.get(PROP_CHARAC_NAME_FORMAT);
				
				if ((assocName != null) && (!assocName.isBlank())) {
					return new AutoCompletePage(getByAssoc(assocName, props), pageNum, pageSize, getTargetAssocValueExtractor(), characNameFormat);
				}

			}
		}

		BeCPGQueryBuilder queryBuilder = BeCPGQueryBuilder.createQuery();

		queryBuilder.excludeArchivedEntities();

		boolean includeDeleted = (props != null) && props.containsKey(AutoCompleteService.PROP_INCLUDE_DELETED)
				&& (Boolean) props.get(AutoCompleteService.PROP_INCLUDE_DELETED);
		if (!includeDeleted) {
			queryBuilder.excludeProp(BeCPGModel.PROP_IS_DELETED, "true");
		}

		String template = DEFAULT_SEARCH_TEMPLATE;
		if (entityDictionaryService.isSubClass(type, BeCPGModel.TYPE_CHARACT)) {
			template = CHARACT_SEARCH_TEMPLATE;
			if (isAllQuery(query)) {
				queryBuilder.addSort(BeCPGModel.PROP_CHARACT_NAME, true);
			}
		} else if (entityDictionaryService.isSubClass(type, BeCPGModel.TYPE_LIST_VALUE)) {
			template = LISTVALUE_SEARCH_TEMPLATE;
			if (isAllQuery(query)) {
				queryBuilder.addSort(BeCPGModel.PROP_LV_VALUE, true);
			}
		} else if (entityDictionaryService.isSubClass(type, ContentModel.TYPE_PERSON)) {
			template = PERSON_SEARH_TEMPLATE;
			if (isAllQuery(query)) {
				queryBuilder.addSort(ContentModel.PROP_LASTNAME, true);
			}
		} else if (arrClassNames != null) {
			for (String className : arrClassNames) {
				QName classQName;
				if (className.contains("^")) {
					String[] splitted = className.split("\\^");
					classQName = QName.createQName(splitted[0], namespaceService);
				} else {
					classQName = QName.createQName(className.replace("inc_", ""), namespaceService);
				}
				if (entityDictionaryService.isSubClass(classQName, BeCPGModel.TYPE_CHARACT)) {
					template = MIXED_SEARCH_TEMPLATE;
					break;
				}
			}
		} else if (isAllQuery(query)) {
			queryBuilder.addSort(ContentModel.PROP_NAME, true);
		}
		
		template = resolveTypeSearchTemplate(type, template);

		if ((extras != null) && extras.containsKey(AutoCompleteService.EXTRA_PARAM_SEARCH_TEMPLATE)) {
			template = extras.get(AutoCompleteService.EXTRA_PARAM_SEARCH_TEMPLATE);
		}

		queryBuilder.ofType(type).excludeDefaults().inSearchTemplate(template).locale(I18NUtil.getContentLocale()).andOperator().ftsLanguage();

		List<NodeRef> suggestions;
		if (isAllQuery(query)) {
			suggestions = suggestAll(queryBuilder, type, path, arrClassNames, pageSize, props);
		} else {
			String suggestionQuery = FreeTextQueryBuilder.suggestionQuery(query, codeFields(template));
			if (suggestionQuery.isEmpty()) {
				suggestions = List.of();
			} else {
				queryBuilder.andFTSQuery(suggestionQuery);
				suggestions = suggestByRelevance(queryBuilder, query, type, path, arrClassNames, pageSize, props);
			}
		}

		return new AutoCompletePage(suggestions, pageNum, pageSize, getTargetAssocValueExtractor(), extras != null ? extras.get(PROP_CHARAC_NAME_FORMAT) : null);

	}

	/**
	 * Lists every suggestion, sorted on its label without case nor accents: the search engine sorts on the label as
	 * stored, which puts "abricot" after "Zeste". People keep the order of the search engine, sorted on their last
	 * name.
	 *
	 * @param queryBuilder the suggestion query
	 * @param type the type of the suggested items
	 * @param path the path filter
	 * @param arrClassNames the class filter
	 * @param pageSize the page size
	 * @param props the autocomplete parameters
	 * @return the suggestions sorted on their label
	 */
	private List<NodeRef> suggestAll(BeCPGQueryBuilder queryBuilder, QName type, String path, String[] arrClassNames, Integer pageSize,
			Map<String, Serializable> props) {
		List<QName> labelProperties = resolveLabelProperties(type);
		if (labelProperties.isEmpty() || isFilteredByAssoc(props)) {
			return filter(queryBuilder, path, arrClassNames, pageSize, props);
		}
		queryBuilder.bulkFetchEnabled(true);
		return BeCPGQueryHelper.sortByFoldedLabel(filter(queryBuilder, path, arrClassNames, pageSize, props),
				nodeRef -> readLabel(nodeRef, labelProperties));
	}

	/**
	 * Lists the fields of a search template the index keeps as typed, such as the ERP code: the typed text is also
	 * searched on them as a whole code, whatever its case and its leading zeros.
	 *
	 * @param searchTemplate the search template
	 * @return the prefixed names of the untokenised fields of the template
	 */
	protected List<String> codeFields(String searchTemplate) {
		List<String> codeFields = new ArrayList<>();
		for (String field : FreeTextQueryBuilder.templateFields(searchTemplate)) {
			if (isUntokenised(field)) {
				codeFields.add(field);
			}
		}
		return codeFields;
	}

	private boolean isUntokenised(String field) {
		if (!field.contains(":")) {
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

	/**
	 * Runs the suggestion query and puts the suggestions whose label best matches the query first, keeping the search
	 * engine order between equally relevant ones. People are left in the search engine order, their label being made of
	 * several properties, and so are suggestions filtered by association, whose unbounded query is not bulk fetched.
	 *
	 * @param queryBuilder the suggestion query
	 * @param query the text typed by the user
	 * @param type the type of the suggested items
	 * @param path the path filter
	 * @param arrClassNames the class filter
	 * @param pageSize the page size
	 * @param props the autocomplete parameters
	 * @return the suggestions sorted by relevance
	 */
	private List<NodeRef> suggestByRelevance(BeCPGQueryBuilder queryBuilder, String query, QName type, String path, String[] arrClassNames,
			Integer pageSize, Map<String, Serializable> props) {
		List<QName> labelProperties = resolveLabelProperties(type);
		if (labelProperties.isEmpty() || isFilteredByAssoc(props)) {
			return filter(queryBuilder, path, arrClassNames, pageSize, props);
		}
		// Bulk fetch loads the missing nodes in a few batched queries, as ranking reads the label of every suggestion
		queryBuilder.bulkFetchEnabled(true);
		return sortByRelevance(query, labelProperties, filter(queryBuilder, path, arrClassNames, pageSize, props));
	}

	/**
	 * Tells whether the suggestions are filtered by the targets of an association.
	 *
	 * @param props the autocomplete parameters, may be null
	 * @return true when a filter by association is requested
	 */
	@SuppressWarnings("unchecked")
	private boolean isFilteredByAssoc(Map<String, Serializable> props) {
		if (props == null) {
			return false;
		}
		Map<String, String> extras = (Map<String, String>) props.get(AutoCompleteService.EXTRA_PARAM);
		if (extras == null) {
			return false;
		}
		String filterByAssoc = extras.get(PROP_FILTER_BY_ASSOC);
		return (filterByAssoc != null) && !filterByAssoc.isBlank();
	}

	/**
	 * Returns the properties a suggestion of the given type is labelled with, read in this order until one is set.
	 *
	 * @param type the type of the suggested items
	 * @return the label properties, empty when the suggestions are not ranked
	 */
	List<QName> resolveLabelProperties(QName type) {
		if (entityDictionaryService.isSubClass(type, ContentModel.TYPE_PERSON)) {
			return List.of();
		}
		if (entityDictionaryService.isSubClass(type, BeCPGModel.TYPE_CHARACT)) {
			return List.of(BeCPGModel.PROP_CHARACT_NAME);
		}
		if (entityDictionaryService.isSubClass(type, BeCPGModel.TYPE_LIST_VALUE)) {
			return List.of(BeCPGModel.PROP_LV_VALUE);
		}
		return LABEL_PROPERTIES;
	}

	/**
	 * Puts the suggestions whose label best matches the query first, keeping the search engine order between equally
	 * relevant ones.
	 *
	 * @param query the text typed by the user
	 * @param labelProperties the properties holding the label, read in this order until one is set
	 * @param suggestions the suggestions, in the search engine order
	 * @return the suggestions sorted by relevance
	 */
	List<NodeRef> sortByRelevance(String query, List<QName> labelProperties, List<NodeRef> suggestions) {
		return BeCPGQueryHelper.sortByRelevance(query, suggestions, nodeRef -> readLabel(nodeRef, labelProperties));
	}

	/**
	 * Reads the label a suggestion is searched and shown on.
	 *
	 * @param nodeRef the suggested node
	 * @param labelProperties the properties holding the label, read in this order until one is set
	 * @return the label, empty when the node has none
	 */
	protected String readLabel(NodeRef nodeRef, List<QName> labelProperties) {
		for (QName labelProperty : labelProperties) {
			Serializable label = nodeService.getProperty(nodeRef, labelProperty);
			if (label instanceof String text) {
				return text;
			}
			if (label instanceof MLText mlText) {
				return mlText.getClosestValue(I18NUtil.getContentLocale());
			}
		}
		return "";
	}

	/**
	 * Returns the search template the system configuration sets for a target type, so that a type
	 * searched on its own codes (eg. the ISO codes of a geographic origin) needs no control
	 * parameter on every form field pointing at it.
	 *
	 * @param type the type of the suggested items
	 * @param defaultTemplate the template used when the configuration sets none for the type
	 * @return the configured template, or <code>defaultTemplate</code>
	 */
	String resolveTypeSearchTemplate(QName type, String defaultTemplate) {
		String confKey = TYPE_SEARCH_TEMPLATE_CONF_PREFIX + type.toPrefixString(namespaceService).replace(':', '_');
		String configuredTemplate = systemConfigurationService.confValue(confKey);
		if ((configuredTemplate == null) || configuredTemplate.isBlank()) {
			return defaultTemplate;
		}
		return configuredTemplate;
	}

	/**
	 * Lists the targets of an association of the node the caller names ({@code extra.parent}, or the
	 * current entity), as far as the current user may read them (#39452).
	 *
	 * <p>The targets come from the association cache and their labels are read without any access
	 * check, so the check is made here: nothing when the source node is not readable, otherwise only
	 * the readable targets. {@link PermissionService#hasReadPermission(NodeRef)} caches its answer per
	 * ACL, so targets sharing a folder cost one evaluation and then a cache lookup each; the labels are
	 * still extracted for the requested page only.</p>
	 *
	 * @param assocName the association, as a prefixed name
	 * @param props the autocomplete properties
	 * @return the readable targets, in the order the association service gives them; empty when the source
	 *         is missing or unreadable
	 */
	List<NodeRef> getByAssoc(String assocName, Map<String, Serializable> props) {
		NodeRef sourceNodeRef = extractAssocSource(props);
		if ((sourceNodeRef == null) || !isReadable(sourceNodeRef)) {
			return Collections.emptyList();
		}
		QName assocQName = QName.createQName(assocName, namespaceService);
		return readableNodes(associationService.getTargetAssocs(sourceNodeRef, assocQName));
	}

	/**
	 * Node whose association is listed: {@code extra.parent} when it is a node reference, the current
	 * entity otherwise.
	 *
	 * @param props the autocomplete properties
	 * @return the source node, or null when the request names none
	 */
	private NodeRef extractAssocSource(Map<String, Serializable> props) {
		String propParent = (String) props.get(AutoCompleteService.PROP_PARENT);
		if ((propParent != null) && !propParent.isBlank() && NodeRef.isNodeRef(propParent)) {
			return new NodeRef(propParent);
		}
		return extractEntityNodeRef(props);
	}

	/**
	 * Keeps the nodes the current user may read, in their order.
	 *
	 * @param nodeRefs the nodes to filter
	 * @return the readable nodes
	 */
	private List<NodeRef> readableNodes(List<NodeRef> nodeRefs) {
		List<NodeRef> readable = new ArrayList<>(nodeRefs.size());
		for (NodeRef nodeRef : nodeRefs) {
			if (isReadable(nodeRef)) {
				readable.add(nodeRef);
			}
		}
		return readable;
	}

	private boolean isReadable(NodeRef nodeRef) {
		return AccessStatus.ALLOWED.equals(permissionService.hasReadPermission(nodeRef));
	}

	/**
	 * <p>filter.</p>
	 *
	 * @param queryBuilder a {@link fr.becpg.repo.search.BeCPGQueryBuilder} object
	 * @param path a {@link java.lang.String} object
	 * @param arrClassNames an array of {@link java.lang.String} objects
	 * @param pageSize a {@link java.lang.Integer} object
	 * @param props a {@link java.util.Map} object
	 * @return a {@link java.util.List} object
	 */
	@SuppressWarnings("unchecked")
	protected List<NodeRef> filter(BeCPGQueryBuilder queryBuilder, String path, String[] arrClassNames, Integer pageSize,
			Map<String, Serializable> props) {
		NodeRef entityNodeRef = extractEntityNodeRef(props);

		filterByPath(queryBuilder, path, entityNodeRef);

		// filter by classNames
		filterByClass(queryBuilder, arrClassNames);

		List<NodeRef> ret = null;

		if (props != null) {

			String propParent = (String) props.get(AutoCompleteService.PROP_PARENT);

			// exclude class
			String excludeClassNames = (String) props.get(AutoCompleteService.PROP_EXCLUDE_CLASS_NAMES);
			String[] arrExcludeClassNames = excludeClassNames != null ? excludeClassNames.split(PARAM_VALUES_SEPARATOR) : null;
			excludeByClass(queryBuilder, arrExcludeClassNames);

			String excluseProps = (String) props.get(AutoCompleteService.PROP_EXCLUDE_PROPS);
			String[] arrExcluseProps = excluseProps != null ? excluseProps.split(PARAM_VALUES_SEPARATOR) : null;
			excludeByProp(queryBuilder, arrExcluseProps);

			String andProps = (String) props.get(AutoCompleteService.PROP_AND_PROPS);
			filterByQueryFilter(queryBuilder, andProps, entityNodeRef, propParent);

			String queryFilter = (String) props.get(AutoCompleteService.PROP_FILTER);
			filterByQueryFilter(queryBuilder, queryFilter, entityNodeRef, propParent);

			Map<String, String> extras = (HashMap<String, String>) props.get(AutoCompleteService.EXTRA_PARAM);
			if (extras != null) {
				String filterByAssoc = extras.get(PROP_FILTER_BY_ASSOC);
				NodeRef targetNodeRef = null;
				if ((propParent != null) && !propParent.isBlank() && NodeRef.isNodeRef(propParent)) {
					targetNodeRef = new NodeRef(propParent);
				}
				if ((filterByAssoc != null) && (!filterByAssoc.isBlank())) {
					ret = filterByAssoc(queryBuilder, pageSize, entityNodeRef, filterByAssoc, targetNodeRef);
				}
			}
		}

		if (ret == null) {

			if (RepoConsts.MAX_RESULTS_UNLIMITED.equals(pageSize)) {
				queryBuilder.maxResults(RepoConsts.MAX_RESULTS_UNLIMITED);
			} else {
				queryBuilder.maxResults(RepoConsts.MAX_SUGGESTIONS);
			}

			ret = queryBuilder.list();
		}

		if ((props != null) && props.containsKey(AutoCompleteService.PROP_EXCLUDE_SOURCES)
				&& "true".equals(props.get(AutoCompleteService.PROP_EXCLUDE_SOURCES))) {
			String itemId = (String) props.get(AutoCompleteService.PROP_ITEM_ID);
			String fieldName = (String) props.get(AutoCompleteService.PROP_FIELD_NAME);
			excludeSources(ret, itemId, fieldName);
		}

		return ret;
	}

	/**
	 * <p>extractEntityNodeRef.</p>
	 *
	 * @param props a {@link java.util.Map} object
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	protected NodeRef extractEntityNodeRef(Map<String, Serializable> props) {
		NodeRef entityNodeRef = null;
		if (props != null) {

			String strNodeRef = (String) props.get(AutoCompleteService.PROP_NODEREF); //itemId
			if ((strNodeRef == null) || strNodeRef.isBlank()) {
				strNodeRef = (String) props.get(AutoCompleteService.PROP_ENTITYNODEREF);
			}

			if ((strNodeRef != null) && NodeRef.isNodeRef(strNodeRef)) {
				entityNodeRef = new NodeRef(strNodeRef);
			}

		}
		return entityNodeRef;
	}

	/**
	 * <p>excludeSources.</p>
	 *
	 * @param ret a {@link java.util.List} object
	 * @param itemId a {@link java.lang.String} object
	 * @param fieldName a {@link java.lang.String} object
	 */
	private void excludeSources(List<NodeRef> ret, String itemId, String fieldName) {
		if ((itemId != null) && NodeRef.isNodeRef(itemId) && (fieldName != null) && fieldName.startsWith("assoc_")) {
			QName fieldQName = QName.createQName(fieldName.split("assoc_")[1].replace("_", ":"), namespaceService);
			NodeRef rootNodeRef = new NodeRef(itemId);
			ret.removeAll(extractAllSources(rootNodeRef, fieldQName, new ArrayList<>()));
		}
	}

	/**
	 * <p>extractAllSources.</p>
	 *
	 * @param source a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param fieldQname a {@link org.alfresco.service.namespace.QName} object
	 * @param allSources a {@link java.util.List} object
	 * @return a {@link java.util.List} object
	 */
	private List<NodeRef> extractAllSources(NodeRef source, QName fieldQname, List<NodeRef> allSources) {
		if (!allSources.contains(source)) {
			allSources.add(source);
			List<EntitySourceAssoc> entitySourceAssocs = associationService.getEntitySourceAssocs(Arrays.asList(source), fieldQname, null, true,
					null);
			for (EntitySourceAssoc sourceSource : entitySourceAssocs) {
				extractAllSources(sourceSource.getDataListItemNodeRef(), fieldQname, allSources);
			}
		}
		return allSources;
	}

	/**
	 * <p>filterByAssoc.</p>
	 *
	 * @param queryBuilder a {@link fr.becpg.repo.search.BeCPGQueryBuilder} object
	 * @param pageSize a {@link java.lang.Integer} object
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param filterByAssoc a {@link java.lang.String} object
	 * @param targetNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link java.util.List} object
	 */
	private List<NodeRef> filterByAssoc(BeCPGQueryBuilder queryBuilder, Integer pageSize, NodeRef entityNodeRef, String filterByAssoc,
			NodeRef targetNodeRef) {

		List<NodeRef> ret = null;
		boolean isOrOperand = false;
		if (filterByAssoc.endsWith("_or")) {
			isOrOperand = true;
			filterByAssoc = filterByAssoc.replace("_or", "");
		}

		QName assocQName = QName.createQName(filterByAssoc, namespaceService);

		List<NodeRef> targetNodeRefs = null;

		if (targetNodeRef != null) {
			targetNodeRefs = Arrays.asList(targetNodeRef);
		} else if (entityNodeRef != null) {
			targetNodeRefs = associationService.getTargetAssocs(entityNodeRef, assocQName);
		}

		if ((targetNodeRefs != null) && !targetNodeRefs.isEmpty()) {

			if (logger.isDebugEnabled()) {
				logger.debug("Filter by assoc: " + filterByAssoc + " " + targetNodeRefs.toString());
			}

			List<NodeRef> tmp = queryBuilder.maxResults(RepoConsts.MAX_RESULTS_UNLIMITED).list();
			List<NodeRef> nodesToKeep = new ArrayList<>();

			List<EntitySourceAssoc> entitySourceAssocs = associationService.getEntitySourceAssocs(new ArrayList<>(targetNodeRefs), assocQName, null,
					isOrOperand, null);
			for (EntitySourceAssoc assocRef : entitySourceAssocs) {
				nodesToKeep.add(assocRef.getDataListItemNodeRef());
			}

			tmp.retainAll(nodesToKeep);
			if (!RepoConsts.MAX_RESULTS_UNLIMITED.equals(pageSize)) {
				ret = tmp.subList(0, Math.min(RepoConsts.MAX_SUGGESTIONS, tmp.size()));
			} else {
				ret = tmp;
			}
		}
		return ret;
	}

	/**
	 * <p>filterByPath.</p>
	 *
	 * @param queryBuilder a {@link fr.becpg.repo.search.BeCPGQueryBuilder} object
	 * @param path a {@link java.lang.String} object
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	private void filterByPath(BeCPGQueryBuilder queryBuilder, String path, NodeRef entityNodeRef) {

		if ((path != null) && !path.isEmpty()) {
			if (!path.contains("/") || path.startsWith(String.valueOf(QName.NAMESPACE_BEGIN))) {
				try {
					// an association name, prefixed or in its {uri}localName form: the latter holds slashes and is not a path
					QName assocQname = QName.resolveToQName(namespaceService, path);

					if (entityNodeRef != null) {
						NodeRef targetAssocNodeRef = associationService.getTargetAssoc(entityNodeRef, assocQname);
						if (targetAssocNodeRef != null) {

							String targetAssocPath = nodeService.getPath(targetAssocNodeRef).toPrefixString(namespaceService);
							if (logger.isDebugEnabled()) {
								logger.debug("Filtering by node  path:" + targetAssocPath);
							}

							queryBuilder.inPath(targetAssocPath + "/");
						}
					}
				} catch (NamespaceException e) {
					queryBuilder.inPath(path);
				}
			} else {
				queryBuilder.inPath(path);
			}
		}

	}

	/**
	 * <p>Getter for the field <code>targetAssocValueExtractor</code>.</p>
	 *
	 * @return a {@link fr.becpg.repo.autocomplete.AutoCompleteExtractor} object.
	 */
	protected AutoCompleteExtractor<NodeRef> getTargetAssocValueExtractor() {
		return targetAssocValueExtractor;
	}

	/**
	 * <p>filterByClass.</p>
	 *
	 * @param queryBuilder a {@link fr.becpg.repo.search.BeCPGQueryBuilder} object.
	 * @param arrClassNames an array of {@link java.lang.String} objects.
	 * @return a {@link fr.becpg.repo.search.BeCPGQueryBuilder} object.
	 */
	protected BeCPGQueryBuilder filterByClass(BeCPGQueryBuilder queryBuilder, String[] arrClassNames) {

		if (arrClassNames != null) {

			for (String className : arrClassNames) {
				boolean include = false;
				QName classQName;
				Integer boost = null;
				if (className.contains("^")) {
					String[] splitted = className.split("\\^");
					classQName = QName.createQName(splitted[0], namespaceService);
					boost = Integer.valueOf(splitted[1]);
				} else if (className.startsWith("inc_")) {
					include = true;
					classQName = QName.createQName(className.replace("inc_", ""), namespaceService);
				} else {
					classQName = QName.createQName(className, namespaceService);
				}
				ClassDefinition classDef = dictionaryService.getClass(classQName);
				if (classDef.isAspect()) {
					if (include) {
						queryBuilder.includeAspect(classQName);
					} else {
						queryBuilder.withAspect(classQName);
					}
				} else if (boost != null) {
					queryBuilder.inBoostedType(classQName, boost);
				} else {
					queryBuilder.inType(classQName);
				}
			}
		}

		return queryBuilder;
	}

	/**
	 * <p>filterByQueryFilter.</p>
	 *
	 * @param queryBuilder a {@link fr.becpg.repo.search.BeCPGQueryBuilder} object
	 * @param queryFilters a {@link java.lang.String} object
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param propParent a {@link java.lang.String} object
	 * @return a {@link fr.becpg.repo.search.BeCPGQueryBuilder} object
	 */
	protected BeCPGQueryBuilder filterByQueryFilter(BeCPGQueryBuilder queryBuilder, String queryFilters, NodeRef entityNodeRef, String propParent) {

		if ((queryFilters != null) && (!queryFilters.isEmpty())) {

			String[] arrQueryFilters = queryFilters.split(PARAM_VALUES_SEPARATOR);

			if (arrQueryFilters != null) {

				for (String queryFilter : arrQueryFilters) {
					String[] splitted = queryFilter.split("\\|");

					String filterValue = splitted[1];
					String propQName = splitted[0];
					if ((filterValue != null) && !filterValue.isEmpty()) {
						if (filterValue.contains("{")) {
							if (propParent != null) {
								filterValue = filterValue.replace("{htmlPropValue}", propParent);
								if (NodeRef.isNodeRef(propParent)) {
									filterValue = attributeExtractorService.extractExpr(filterValue, new NodeRef(propParent));
								}
							} else if (entityNodeRef != null) {
								filterValue = attributeExtractorService.extractExpr(filterValue, entityNodeRef);
							}
						}
						if ((filterValue != null) && !filterValue.isEmpty() && !filterValue.contains("{")) {
							boolean isOrOperand = false;
							if (propQName.endsWith("_or")) {
								isOrOperand = true;
								propQName = propQName.replace("_or", "");
							}

							if (filterValue.contains(",")) {
								if (isOrOperand) {
									queryBuilder.andPropQuery(QName.createQName(propQName, namespaceService), filterValue.replace(",", " or "));
								} else {
									queryBuilder.andPropQuery(QName.createQName(propQName, namespaceService), filterValue.replace(",", " and "));
								}
							} else {
								queryBuilder.andPropEquals(QName.createQName(propQName, namespaceService), filterValue);
							}
						}
					}
				}
			}
		}
		return queryBuilder;

	}

	/**
	 * <p>excludeByProp.</p>
	 *
	 * @param queryBuilder a {@link fr.becpg.repo.search.BeCPGQueryBuilder} object
	 * @param arrExcluseProps an array of {@link java.lang.String} objects
	 * @return a {@link fr.becpg.repo.search.BeCPGQueryBuilder} object
	 */
	protected BeCPGQueryBuilder excludeByProp(BeCPGQueryBuilder queryBuilder, String[] arrExcluseProps) {
		if (arrExcluseProps != null) {
			for (String excludeProp : arrExcluseProps) {
				if (excludeProp.contains("|")) {
					String[] splitted = excludeProp.split("\\|");
					QName propName = QName.createQName(splitted[0], namespaceService);
					queryBuilder.excludeProp(propName, splitted[1]);
				}
			}
		}
		return queryBuilder;
	}

	/**
	 * <p>excludeByClass.</p>
	 *
	 * @param queryBuilder a {@link fr.becpg.repo.search.BeCPGQueryBuilder} object
	 * @param arrClassNames an array of {@link java.lang.String} objects
	 * @return a {@link fr.becpg.repo.search.BeCPGQueryBuilder} object
	 */
	protected BeCPGQueryBuilder excludeByClass(BeCPGQueryBuilder queryBuilder, String[] arrClassNames) {

		if (arrClassNames != null) {

			for (String className : arrClassNames) {

				QName classQName = QName.createQName(className, namespaceService);
				ClassDefinition classDef = dictionaryService.getClass(classQName);

				if (classDef.isAspect()) {
					queryBuilder.excludeAspect(classQName);
				} else {
					queryBuilder.excludeType(classQName);
				}

			}
		}

		return queryBuilder;
	}

	/**
	 * <p>isAllQuery.</p>
	 *
	 * @param query a {@link java.lang.String} object.
	 * @return a boolean.
	 */
	protected boolean isAllQuery(String query) {
		return BeCPGQueryHelper.isAllQuery(query);
	}

	/**
	 * <p>prepareQuery.</p>
	 *
	 * @param query a {@link java.lang.String} object.
	 * @return a {@link java.lang.String} object.
	 */
	protected String prepareQuery(String query) {
		return BeCPGQueryHelper.prepareQuery(query);
	}

	/**
	 * <p>isQueryMatch.</p>
	 *
	 * @param query a {@link java.lang.String} object.
	 * @param entityName a {@link java.lang.String} object.
	 * @return a boolean.
	 */
	public boolean isQueryMatch(String query, String entityName) {
		return BeCPGQueryHelper.isQueryMatch(query, entityName);
	}

	/**
	 * Suggest a dalist item
	 *
	 * @param entityNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object.
	 * @param datalistType a {@link org.alfresco.service.namespace.QName} object.
	 * @param propertyQName a {@link org.alfresco.service.namespace.QName} object.
	 * @param query a {@link java.lang.String} object.
	 * @param pageNum a {@link java.lang.Integer} object.
	 * @param pageSize a {@link java.lang.Integer} object.
	 * @return a {@link fr.becpg.repo.autocomplete.AutoCompletePage} object.
	 */
	protected AutoCompletePage suggestDatalistItem(NodeRef entityNodeRef, QName datalistType, QName propertyQName, String query, Integer pageNum,
			Integer pageSize) {

		BeCPGQueryBuilder queryBuilder = BeCPGQueryBuilder.createQuery().ofType(datalistType).andPropQuery(propertyQName, prepareQuery(query))
				.inPath(nodeService.getPath(entityNodeRef).toPrefixString(namespaceService) + "/*/*").maxResults(RepoConsts.MAX_SUGGESTIONS);

		PropertyDefinition propertyDef = dictionaryService.getProperty(propertyQName);
		// Tokenised "false" or "both"
		if ((propertyDef != null) && (IndexTokenisationMode.BOTH.equals(propertyDef.getIndexTokenisationMode())
				|| (IndexTokenisationMode.FALSE.equals(propertyDef.getIndexTokenisationMode()) && isAllQuery(query)))) {
			queryBuilder.addSort(propertyQName, true);
		}

		return new AutoCompletePage(queryBuilder.list(), pageNum, pageSize, new NodeRefAutoCompleteExtractor(propertyQName, nodeService));
	}

}
