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
 * If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.repo.autocomplete.impl.plugins;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.repo.dictionary.constraint.ListOfValuesConstraint;
import org.alfresco.service.cmr.dictionary.ConstraintDefinition;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.NamespaceException;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.extensions.surf.util.I18NUtil;
import org.springframework.stereotype.Service;

import fr.becpg.api.BeCPGPublicApi;
import fr.becpg.config.format.PropertyFormats;
import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.autocomplete.AutoCompleteEntry;
import fr.becpg.repo.autocomplete.AutoCompletePage;
import fr.becpg.repo.autocomplete.AutoCompleteService;
import fr.becpg.repo.autocomplete.impl.extractors.NodeRefAutoCompleteExtractor;
import fr.becpg.repo.entity.EntityListDAO;
import fr.becpg.repo.search.BeCPGQueryBuilder;

/**
 * <p>DataListItemAutoCompletePlugin class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 *
 * Autocomplete plugin that suggest dataListItem from specific sources
 *
 * Possible source type ParentValue/DataListCharact
 *
 * Example:
 *
 * <pre>
 * {@code
 *
 *  Suggest current entity list (bcpg:ingList) and use attributeName (bcpg:ingListIng) as display name
 *
 *     <control-param name="ds">becpg/autocomplete/DataListCharact?className=bcpg:ingList&#38;attributeName=bcpg:ingListIng</control>
 *
 * Suggest entity list (bcpg:plant) where entity in assoc path (bcpg:clients) of the current entity
 *
 *     <control-param name="ds">becpg/autocomplete/DataListCharact?path=bcpg:clients&amp;className=bcpg:plant&amp;attributeName=cm:name
 *
 *  Suggest entity list (qa:stockList) where entity in assoc path (qa:product) of the current dataListitem
 *
 *     <control-param name="ds">becpg/autocomplete/DataListCharact?path=qa:product&amp;className=qa:stockList&amp;attributeName=qa:batchId&amp;filter=itemAsEntity</control-param>
 *     <control-param name="urlParamsToPass">itemId</control-param>
 *
 *  Suggest entity list (bcpg:contactList) where entity in html field bcpg_clients
 *
 *      <control-param name="ds">becpg/autocomplete/DataListCharact?className=bcpg:contactList&amp;attributeName=bcpg:contactListFirstName,bcpg:contactListLastName&amp;filter=parentAsEntity</control-param>
 *	    <control-param name="parentAssoc">bcpg_clients</control-param>
 *
 *	    <control-param name="ds">becpg/autocomplete/DataListCharact?className=bcpg:plant&amp;attributeName=cm:name&amp;filter=parentAsEntity</control-param>
 *	    <control-param name="parentAssoc">bcpg_clients</control-param>
 *
 *
 *  Suggest current entity list exclude current item
 *
 * 	    <control-param name="ds">becpg/autocomplete/ParentValue?className=bcpg:costList&#38;attributeName=bcpg:costListCost</control-param>
 *      <control-param name="urlParamsToPass">itemId</control-param>
 *
 *	    <control-param name="ds">becpg/autocomplete/ParentValue?className=bcpg:nutList&#38;attributeName=bcpg:nutListNut</control-param>
 *	    <control-param name="urlParamsToPass">itemId</control-param>
 *
 * }
 * </pre>
 *
 * Datasources:
 *
 * DataListCharact
 *
 * ds:  becpg/autocomplete/DataListCharact?path={path}&amp;className={className}&amp;attributeName={attributeName}&amp;filter={filter}
 * param: {className} type of dataListItem to retrieve
 * param: {path} specify a field name on the currentEntity to retrieve entity
 * param: {attributeName} attribute names coma separated list that is used to filter on and display title
 * param: {filter} (none,itemAsEntity, parentAsEntity)
 * control-param: {parent} (filter=parentAsEntity) htmlField that can be used as path
 * control-param: {urlParamsToPass} (filter=itemAsEntity)  itemId
 *
 * ParentValue
 *
 * ds:  becpg/autocomplete/ParentValue?className={className}&amp;attributeName={attributeName}&amp;extra.showFullPath=false
 * param: {showFullPath} false, show fullpath
 * param: {rootOnly} true, only suggest the items without a parent, limiting the hierarchy to one level
 * param: {className} type of dataListItem to retrieve exclude current item
 * param: {attributeName} attribute names coma separated list that is used to filter on and display title
 * control-param: {urlParamsToPass} itemId
 */
@Service("dataListItemAutoCompletePlugin")
@BeCPGPublicApi
public class DataListItemAutoCompletePlugin extends TargetAssocAutoCompletePlugin {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(DataListItemAutoCompletePlugin.class);

	/** Constant <code>SOURCE_TYPE_PARENT_VALUE="ParentValue"</code> */
	private static final String SOURCE_TYPE_PARENT_VALUE = "ParentValue";
	/** Constant <code>SOURCE_TYPE_DATA_LIST_CHARACT="DataListCharact"</code> */
	private static final String SOURCE_TYPE_DATA_LIST_CHARACT = "DataListCharact";
	/** Constant <code>FILTER_PARENT_AS_ENTITY="parentAsEntity"</code> */
	private static final String FILTER_PARENT_AS_ENTITY = "parentAsEntity";
	/** Constant <code>FILTER_ITEM_AS_ENTITY="itemAsEntity"</code> */
	private static final String FILTER_ITEM_AS_ENTITY = "itemAsEntity";
	/** Extra parameter limiting the suggestions to the items without a parent. */
	private static final String EXTRA_PARAM_ROOT_ONLY = "rootOnly";

	@Autowired
	private EntityListDAO entityListDAO;

	/** {@inheritDoc} */
	@Override
	public String[] getHandleSourceTypes() {
		return new String[] { SOURCE_TYPE_PARENT_VALUE, SOURCE_TYPE_DATA_LIST_CHARACT };
	}

	/** {@inheritDoc} */
	@Override
	public AutoCompletePage suggest(String sourceType, String query, Integer pageNum, Integer pageSize, Map<String, Serializable> props) {

		List<NodeRef> entityNodeRefs = new ArrayList<>();

		NodeRef itemId = null;
		String listName = null;
		boolean showFullPath = false;
		boolean rootOnly = false;

		@SuppressWarnings("unchecked")
		Map<String, String> extras = (HashMap<String, String>) props.get(AutoCompleteService.EXTRA_PARAM);
		if (extras != null) {
			if (extras.get(AutoCompleteService.EXTRA_PARAM_ITEMID) != null) {
				itemId = new NodeRef(extras.get(AutoCompleteService.EXTRA_PARAM_ITEMID));
			}
			if (extras.get(AutoCompleteService.EXTRA_PARAM_LIST) != null) {
				listName = extras.get(AutoCompleteService.EXTRA_PARAM_LIST);
			}
			
			if (extras.get("showFullPath") != null) {
				showFullPath = "true".equalsIgnoreCase(extras.get("showFullPath"));
			}
			rootOnly = Boolean.parseBoolean(extras.get(EXTRA_PARAM_ROOT_ONLY));
		}
		String parent = (String) props.get(AutoCompleteService.PROP_PARENT);

		String queryFilter = (String) props.get(AutoCompleteService.PROP_FILTER);
		if ((queryFilter != null) && FILTER_PARENT_AS_ENTITY.equals(queryFilter) && (parent != null)) {
			queryFilter = null;
			if (!parent.isEmpty()) {
				String[] splitted = parent.split(",");

				for (String node : splitted) {
					if (NodeRef.isNodeRef(node)) {
						entityNodeRefs.add(new NodeRef(node));
						parent = null;
					}
				}

			}
		} else if ((queryFilter != null) && FILTER_ITEM_AS_ENTITY.equals(queryFilter) && (itemId != null)) {
			entityNodeRefs.add(itemId);
			itemId = null;
			queryFilter = null;
		} else if (((String) props.get(AutoCompleteService.PROP_ENTITYNODEREF) != null)

				&& NodeRef.isNodeRef((String) props.get(AutoCompleteService.PROP_ENTITYNODEREF))) {
			entityNodeRefs.add(new NodeRef((String) props.get(AutoCompleteService.PROP_ENTITYNODEREF)));
		}

		if (!entityNodeRefs.isEmpty()) {

			List<NodeRef> dataListNodeRefs = new ArrayList<>();
			String className = (String) props.get(AutoCompleteService.PROP_CLASS_NAME);
			QName type = QName.createQName(className, namespaceService);

			for (NodeRef entityNodeRef : entityNodeRefs) {

				String path = (String) props.get(AutoCompleteService.PROP_PATH);
				if ((path != null) && !path.isEmpty()) {
					if (path.contains(":") || path.contains("{")) {
						try {
							QName assocQname = QName.createQName(path, namespaceService);

							NodeRef targetAssocNodeRef = associationService.getTargetAssoc(entityNodeRefs.get(0), assocQname);
							if (targetAssocNodeRef != null) {
								entityNodeRef = targetAssocNodeRef;
							}

						} catch (NamespaceException e) {
							logger.warn("Wrong path assoc:" + path);
						}
					} else {
						listName = path;
					}
				}

				if (logger.isDebugEnabled()) {
					logger.debug("ParentValue sourceType: " + sourceType + " - entityNodeRef: " + entityNodeRef);
				}

				NodeRef listsContainerNodeRef = entityListDAO.getListContainer(entityNodeRef);
				if (listsContainerNodeRef != null) {
					NodeRef dataListNodeRef;
					if (listName == null) {
						dataListNodeRef = entityListDAO.getList(listsContainerNodeRef, type);
					} else {
						dataListNodeRef = entityListDAO.getList(listsContainerNodeRef, listName);
					}

					if (dataListNodeRef != null) {
						dataListNodeRefs.add(dataListNodeRef);
					} else {
						logger.warn("No datalists found for type: " + (listName != null ? listName : type));
					}
				}

			}

			if (!dataListNodeRefs.isEmpty()) {

				String attributeNames = (String) props.get(AutoCompleteService.PROP_ATTRIBUTE_NAME);
				Set<QName> attributeQNames = new HashSet<>();
				if (attributeNames != null) {
					for (String attributeName : attributeNames.split(",")) {
						attributeQNames.add(QName.createQName(attributeName, namespaceService));
					}
				}

				ItemAcceptance acceptance = new ItemAcceptance(sourceType, itemId, rootOnly);
				PropertyDefinition propertyDef = dictionaryService.getProperty(attributeQNames.iterator().next());
				if ((attributeQNames.size() == 1) && isListOfValues(propertyDef) && (queryFilter == null || queryFilter.isBlank()) && (parent == null)) {
					return suggestFromListOfValues(acceptance, dataListNodeRefs, type, propertyDef, query, pageNum, pageSize);
				} else if (propertyDef != null) {
					return suggestFromProp(dataListNodeRefs, itemId, type, attributeQNames, query, queryFilter, parent, pageNum, pageSize);
				} else {
					return suggestFromAssoc(acceptance, dataListNodeRefs, type, attributeQNames.iterator().next(), query, pageNum, pageSize, showFullPath);
				}
			}

		}
		return new AutoCompletePage(new ArrayList<>(), pageNum, pageSize, null);
	}

	/**
	 * <p>suggestFromProp.</p>
	 *
	 * @param dataListNodeRefs a {@link java.util.List} object
	 * @param itemId a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param datalistType a {@link org.alfresco.service.namespace.QName} object
	 * @param propertyQNames a {@link java.util.Set} object
	 * @param query a {@link java.lang.String} object
	 * @param queryFilter a {@link java.lang.String} object
	 * @param parent a {@link java.lang.String} object
	 * @param pageNum a {@link java.lang.Integer} object
	 * @param pageSize a {@link java.lang.Integer} object
	 * @return a {@link fr.becpg.repo.autocomplete.AutoCompletePage} object
	 */
	private AutoCompletePage suggestFromProp(List<NodeRef> dataListNodeRefs, NodeRef itemId, QName datalistType, Set<QName> propertyQNames,
			String query, String queryFilter, String parent, Integer pageNum, Integer pageSize) {
		List<NodeRef> ret = new ArrayList<>();
		for (NodeRef dataListNodeRef : dataListNodeRefs) {
			BeCPGQueryBuilder beCPGQueryBuilder = BeCPGQueryBuilder.createQuery().ofType(datalistType).parent(dataListNodeRef);

			if (propertyQNames.size() == 1) {
				beCPGQueryBuilder.andPropQuery(propertyQNames.iterator().next(), prepareQuery(query));
			} else {
				StringBuilder searchTemplate = new StringBuilder();
				searchTemplate.append("%(");
				for (QName propertyQName : propertyQNames) {
					searchTemplate.append(" " + entityDictionaryService.toPrefixString(propertyQName));
				}
				searchTemplate.append(")");

				beCPGQueryBuilder.excludeDefaults().inSearchTemplate(searchTemplate.toString()).locale(I18NUtil.getContentLocale()).andOperator()
						.ftsLanguage();

				if (!isAllQuery(query)) {
					StringBuilder ftsQuery = new StringBuilder();
					if (query.length() > 2) {
						ftsQuery.append("(" + prepareQuery(query.trim()) + ") OR ");
					}
					ftsQuery.append("(" + query + ")");
					beCPGQueryBuilder.andFTSQuery(ftsQuery.toString());
				}

			}

			if ((queryFilter != null) && (!queryFilter.isBlank())) {
				String[] splitted = queryFilter.split("\\|");
				beCPGQueryBuilder.andPropEquals(QName.createQName(splitted[0], namespaceService), splitted[1]);
			}

			if (parent != null) {
				if (!parent.isEmpty() && NodeRef.isNodeRef(parent)) {
					beCPGQueryBuilder.andPropEquals(BeCPGModel.PROP_PARENT_LEVEL, parent);
				} else {
					beCPGQueryBuilder.andPropEquals(BeCPGModel.PROP_DEPTH_LEVEL, String.valueOf(RepoConsts.DEFAULT_LEVEL));
				}
			}

			if (itemId != null) {
				beCPGQueryBuilder.andNotID(itemId);
			}
			if (logger.isDebugEnabled()) {
				logger.debug("suggestDatalistItem for query : " + beCPGQueryBuilder.toString());
			}
			ret.addAll(beCPGQueryBuilder.maxResults(RepoConsts.MAX_SUGGESTIONS).list());

		}
		return new AutoCompletePage(ret, pageNum, pageSize, new NodeRefAutoCompleteExtractor(propertyQNames, nodeService));
	}

	/**
	 * <p>Tells whether a property holds the codes of a list of values.</p>
	 *
	 * @param propertyDef the property definition, may be <code>null</code>
	 * @return true when the property is constrained by a list of values
	 */
	private boolean isListOfValues(PropertyDefinition propertyDef) {
		if (propertyDef != null) {
			for (ConstraintDefinition constraintDef : propertyDef.getConstraints()) {
				if (constraintDef.getConstraint() instanceof ListOfValuesConstraint) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * <p>Suggests the list items whose list-of-values property label matches the query.</p>
	 *
	 * Such a property stores the code of the value, in a non-tokenised field: neither a prefix
	 * search nor the label the user types can find it in the index. The items of the entity lists are
	 * few, so they are matched in memory on their translated label, which is also what is displayed.
	 *
	 * @param acceptance which items may be suggested
	 * @param dataListNodeRefs the lists to read
	 * @param datalistType the type of the list items
	 * @param propertyDef the list-of-values property used to match and display the items
	 * @param query the text typed by the user
	 * @param pageNum the page number
	 * @param pageSize the page size
	 * @return the matching items, labelled with their translated value
	 */
	private AutoCompletePage suggestFromListOfValues(ItemAcceptance acceptance, List<NodeRef> dataListNodeRefs, QName datalistType,
			PropertyDefinition propertyDef, String query, Integer pageNum, Integer pageSize) {
		PropertyFormats propertyFormats = new PropertyFormats(false);
		List<AutoCompleteEntry> result = new ArrayList<>();
		for (NodeRef dataListNodeRef : dataListNodeRefs) {
			for (NodeRef dataListItemNodeRef : entityListDAO.getListItems(dataListNodeRef, datalistType)) {
				String label = attributeExtractorService.getStringValue(propertyDef,
						nodeService.getProperty(dataListItemNodeRef, propertyDef.getName()), propertyFormats);
				if ((label != null) && isQueryMatch(query, label) && accepts(dataListItemNodeRef, acceptance)) {
					result.add(new AutoCompleteEntry(dataListItemNodeRef.toString(), label, datalistType.getLocalName()));
				}
			}
		}
		return new AutoCompletePage(result, pageNum, pageSize, null);
	}

	/**
	 * <p>suggestFromAssoc.</p>
	 *
	 * @param acceptance which items may be suggested
	 * @param dataListNodeRefs a {@link java.util.List} object
	 * @param datalistType a {@link org.alfresco.service.namespace.QName} object
	 * @param associationQName a {@link org.alfresco.service.namespace.QName} object
	 * @param query a {@link java.lang.String} object
	 * @param pageNum a {@link java.lang.Integer} object
	 * @param pageSize a {@link java.lang.Integer} object
	 * @param showFullPath a boolean
	 * @return a {@link fr.becpg.repo.autocomplete.AutoCompletePage} object
	 */
	private AutoCompletePage suggestFromAssoc(ItemAcceptance acceptance, List<NodeRef> dataListNodeRefs, QName datalistType,
			QName associationQName, String query, Integer pageNum, Integer pageSize, boolean showFullPath) {

		List<AutoCompleteEntry> result = new ArrayList<>();
		for (NodeRef dataListNodeRef : dataListNodeRefs) {
			for (NodeRef dataListItemNodeRef : entityListDAO.getListItems(dataListNodeRef, datalistType)) {
				if (accepts(dataListItemNodeRef, acceptance)) {
					NodeRef targetNode = associationService.getTargetAssoc(dataListItemNodeRef, associationQName);

					if (targetNode != null) {
						QName type = nodeService.getType(targetNode);
						String name = attributeExtractorService.extractPropName(type, targetNode);

						if (isQueryMatch(query, name)) {
							String cssClass = attributeExtractorService.extractMetadata(type, targetNode);
						
							
							if (SOURCE_TYPE_DATA_LIST_CHARACT.equals(acceptance.sourceType())) {
								result.add(new AutoCompleteEntry(targetNode.toString(), name, cssClass));
							} else {
								if(showFullPath) {
								   name = extractHierarchyFullName(dataListItemNodeRef,associationQName, new HashSet<>() );
								}
								
								result.add(new AutoCompleteEntry(dataListItemNodeRef.toString(), name, cssClass));
							}

						}
					}
				}
			}
		}
		return new AutoCompletePage(result, pageNum, pageSize, null);
	}

	/**
	 * <p>extractHierarchyFullName.</p>
	 *
	 * @param dataListItemNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param associationQName a {@link org.alfresco.service.namespace.QName} object
	 * @param visited a {@link java.util.Set} object
	 * @return a {@link java.lang.String} object
	 */
	private String extractHierarchyFullName(NodeRef dataListItemNodeRef, QName associationQName, Set<NodeRef> visited) {
		visited.add(dataListItemNodeRef);

		NodeRef targetNode = associationService.getTargetAssoc(dataListItemNodeRef, associationQName);
		String res = "";
		if (targetNode != null) {
			res = extractHierarchyName(targetNode);
			NodeRef parent = (NodeRef) nodeService.getProperty(dataListItemNodeRef, BeCPGModel.PROP_PARENT_LEVEL);
			if ((parent != null) && !visited.contains(parent)) {
				res = extractHierarchyFullName(parent, associationQName, visited) + " > " + res;
			}
		}
		return res;
	}

	/**
	 * <p>extractHierarchyName.</p>
	 *
	 * @param nodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link java.lang.String} object
	 */
	private String extractHierarchyName(NodeRef nodeRef) {
		QName type = nodeService.getType(nodeRef);
		return attributeExtractorService.extractPropName(type, nodeRef);
	}

	/**
	 * <p>Tells whether a list item may be suggested.</p>
	 *
	 * @param dataListItemNodeRef the candidate list item
	 * @param acceptance which items may be suggested
	 * @return true when the item may be suggested
	 */
	private boolean accepts(NodeRef dataListItemNodeRef, ItemAcceptance acceptance) {

		if (dataListItemNodeRef.equals(acceptance.itemId())) {
			return false;
		}

		if (acceptance.rootOnly() && (nodeService.getProperty(dataListItemNodeRef, BeCPGModel.PROP_PARENT_LEVEL) != null)) {
			return false;
		}

		if (SOURCE_TYPE_PARENT_VALUE.equals(acceptance.sourceType())) {
			return !isChildOf(dataListItemNodeRef, acceptance.itemId());
		}

		return true;
	}

	/**
	 * <p>Which list items may be suggested.</p>
	 *
	 * @param sourceType the autocomplete source type
	 * @param itemId the item being edited, excluded with its descendants for a ParentValue, may be <code>null</code>
	 * @param rootOnly whether only the items without a parent may be suggested
	 */
	private record ItemAcceptance(String sourceType, NodeRef itemId, boolean rootOnly) {
	}

	/**
	 * <p>isChildOf.</p>
	 *
	 * @param dataListItemNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param itemId a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a boolean
	 */
	private boolean isChildOf(NodeRef dataListItemNodeRef, NodeRef itemId) {

		NodeRef parentNodeRef = (NodeRef) nodeService.getProperty(dataListItemNodeRef, BeCPGModel.PROP_PARENT_LEVEL);

		if (parentNodeRef != null) {
			if (parentNodeRef.equals(itemId)) {
				return true;
			}
			if (parentNodeRef.equals(dataListItemNodeRef)) {
				return true;
			}
			return isChildOf(parentNodeRef, itemId);
		}

		return false;
	}

}
