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

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.alfresco.model.ContentModel;
import org.alfresco.query.PagingResults;
import org.alfresco.repo.model.Repository;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.service.cmr.repository.ContentReader;
import org.alfresco.service.cmr.repository.ContentService;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.StoreRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.repository.Path;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.alfresco.util.ISO9075;
import org.alfresco.util.Pair;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StopWatch;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.cache.BeCPGCacheService;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.search.AdvSearchPlugin;
import fr.becpg.repo.search.AdvSearchQueryFilter;
import fr.becpg.repo.search.AdvSearchResults;
import fr.becpg.repo.search.AdvSearchService;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.repo.search.CriterionValues;
import fr.becpg.repo.search.FreeTextQueryBuilder;
import fr.becpg.repo.search.RelevanceBoostQueryBuilder;
import fr.becpg.repo.search.SearchTemplateResolver;
import fr.becpg.repo.search.index.IndexPage;
import fr.becpg.repo.search.index.IndexPageRequest;
import fr.becpg.repo.system.SystemConfigurationService;

/**
 * This class do a search on the repository (association, properties and
 * productLists), for the UI so it respects rights.
 *
 * @author querephi
 * @version $Id: $Id
 */

@Service("advSearchService")
public class AdvSearchServiceImpl implements AdvSearchService {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(AdvSearchServiceImpl.class);
	/** Constant <code>MAX_QUERY_FILTER_IDS=1000</code> */
	private static final int MAX_QUERY_FILTER_IDS = 1000;

	private static final String SUFFIX_OR_ADDED = "_or_added";
	/** Key of the clauses ranking the results of the search page by relevance. */
	private static final String RELEVANCE_BOOSTS_KEY = "beCPG.search.relevanceBoosts";
	private static final String PREFIX_ASSOC = "assoc_";
	private static final String EQUALS_PREFIX = "=";

	private static final int ISO_DATE_LENGTH = 10;

	/** Matches the "NOW" date token and its optional offset, as in "NOW+7DAY" or "NOW-1MONTH". */
	private static final Pattern DATE_RANGE_TOKEN_PATTERN = Pattern.compile("NOW(?:([+-])(\\d+)(DAY|WEEK|MONTH|YEAR)S?)?");

	@Autowired
	private NamespaceService namespaceService;

	@Autowired(required = false)
	private AdvSearchPlugin[] advSearchPlugins;

	@Autowired
	private NodeService nodeService;

	@Autowired
	private EntityDictionaryService entityDictionaryService;

	@Autowired
	private BeCPGCacheService beCPGCacheService;

	@Autowired
	private ContentService contentService;

	@Autowired
	private Repository repository;

	@Autowired
	private SearchIndexerSettings searchIndexerSettings;

	@Autowired
	private AdvSearchIndexCompiler advSearchIndexCompiler;

	@Autowired
	private SearchTemplateResolver searchTemplateResolver;

	@Autowired
	private SystemConfigurationService systemConfigurationService;

	/**
	 * Constant
	 * <code>CONFIG_PATH="/app:company_home/cm:System/cm:Config/c"{trunked}</code>
	 */
	public static final String CONFIG_PATH = "/app:company_home/cm:System/cm:Config/cm:search.json";
	/** Constant <code>SEARCH_CONFIG_CACHE_KEY="SEARCH_CONFIG"</code> */
	public static final String SEARCH_CONFIG_CACHE_KEY = "SEARCH_CONFIG";

	/**
	 * {@inheritDoc}
	 *
	 * <p>
	 * getSearchConfig.
	 * </p>
	 */
	@Override
	public SearchConfig getSearchConfig() {

		return beCPGCacheService.getFromCache(AdvSearchService.class.getName(), SEARCH_CONFIG_CACHE_KEY, () -> {
			SearchConfig searchConfig = new SearchConfig();

			NodeRef configNodeRef = BeCPGQueryBuilder.createQuery().selectNodeByPath(repository.getCompanyHome(), CONFIG_PATH);
			if (configNodeRef != null) {
				ContentReader reader = contentService.getReader(configNodeRef, ContentModel.PROP_CONTENT);
				String content = reader.getContentString();

				searchConfig.parse(content, namespaceService, entityDictionaryService);
			}
			return searchConfig;
		});
	}

	/** {@inheritDoc} */
	@Override
	public List<NodeRef> queryAdvSearch(QName datatype, BeCPGQueryBuilder beCPGQueryBuilder, Map<String, String> criteria, int maxResults) {
		return queryAdvSearchResults(datatype, beCPGQueryBuilder, criteria, maxResults).nodes();
	}

	/** {@inheritDoc} */
	@Override
	public AdvSearchResults queryAdvSearchResults(QName datatype, BeCPGQueryBuilder beCPGQueryBuilder, Map<String, String> criteria, int maxResults) {
		PreparedSearch prepared = prepareSearch(datatype, beCPGQueryBuilder, criteria);
		return runAndFilter(prepared, beCPGQueryBuilder, resultLimit(prepared, maxResults));
	}

	/**
	 * {@inheritDoc}
	 *
	 * <p>When a plugin still filters the results in Java, the page is cut from the filtered list, as before.</p>
	 */
	@Override
	public PagingResults<NodeRef> queryAdvSearchPage(QName datatype, BeCPGQueryBuilder beCPGQueryBuilder, Map<String, String> criteria,
			IndexPageRequest pageRequest) {
		PreparedSearch prepared = prepareSearch(datatype, beCPGQueryBuilder, criteria);
		if (prepared.isFilteredAfterQuery()) {
			List<NodeRef> nodes = runAndFilter(prepared, beCPGQueryBuilder, RepoConsts.MAX_RESULTS_UNLIMITED).nodes();
			return pageOf(nodes, pageRequest);
		}
		pageRequest.applyTo(beCPGQueryBuilder.ofType(datatype));
		PagingResults<NodeRef> results = beCPGQueryBuilder.pagingResults();
		return pageRequest.toPage(results, beCPGQueryBuilder.getNextSearchAfter());
	}

	/**
	 * What the criteria became once added to the query.
	 *
	 * @param datatype the searched type
	 * @param criteria the advanced search criteria
	 * @param searchConfig the search configuration
	 * @param postFilteringPlugins the plugins whose criteria the index did not take
	 * @param searchFiltered whether one of those plugins has a criterion to filter on
	 * @param queryFilter the query filter built by those plugins
	 * @param queryFilterApplied whether the query filter was added to the query
	 */
	private record PreparedSearch(QName datatype, Map<String, String> criteria, SearchConfig searchConfig, List<AdvSearchPlugin> postFilteringPlugins,
			boolean searchFiltered, AdvSearchQueryFilter queryFilter, boolean queryFilterApplied) {

		private boolean isPostFiltered() {
			return !queryFilterApplied || queryFilter.requiresPostFiltering();
		}

		private boolean isFilteredAfterQuery() {
			return searchFiltered && isPostFiltered();
		}
	}

	/**
	 * Adds the criteria to the query: the index conditions on the Elasticsearch subsystem, the query filter of the
	 * plugins and the property criteria.
	 */
	private PreparedSearch prepareSearch(QName datatype, BeCPGQueryBuilder beCPGQueryBuilder, Map<String, String> criteria) {
		SearchConfig searchConfig = getSearchConfig();
		logger.debug("advSearch, dataType=" + datatype + ", \ncriteria=" + criteria + "\nplugins: " + Arrays.asList(advSearchPlugins));
		replaceIndexedAssocs(criteria);
		List<AdvSearchPlugin> postFilteringPlugins = addIndexQuery(datatype, beCPGQueryBuilder, criteria, searchConfig);
		boolean searchFiltered = isSearchFiltered(postFilteringPlugins, criteria);
		AdvSearchQueryFilter queryFilter = buildQueryFilter(postFilteringPlugins, datatype, criteria, searchConfig);
		boolean queryFilterApplied = applyQueryFilter(beCPGQueryBuilder, queryFilter);
		addCriteriaMap(beCPGQueryBuilder, criteria, ignoredFields(datatype, searchConfig));
		return new PreparedSearch(datatype, criteria, searchConfig, postFilteringPlugins, searchFiltered, queryFilter, queryFilterApplied);
	}

	private Set<String> ignoredFields(QName datatype, SearchConfig searchConfig) {
		Set<String> ignoredFields = new HashSet<>(IGNORED_FIELDS);
		if (advSearchPlugins != null) {
			for (AdvSearchPlugin advSearchPlugin : advSearchPlugins) {
				ignoredFields.addAll(advSearchPlugin.getIgnoredFields(datatype, searchConfig));
			}
		}
		return ignoredFields;
	}

	/**
	 * Gives the number of nodes to read: every node when they are filtered afterwards, 1000 at most otherwise.
	 */
	private static int resultLimit(PreparedSearch prepared, int maxResults) {
		int limit = maxResults;
		if (prepared.searchFiltered() || (limit > RepoConsts.MAX_RESULTS_1000)) {
			limit = RepoConsts.MAX_RESULTS_UNLIMITED;
		} else if (limit <= 0) {
			limit = RepoConsts.MAX_RESULTS_1000;
		}
		if (prepared.queryFilterApplied() && !prepared.queryFilter().requiresPostFiltering() && (limit == RepoConsts.MAX_RESULTS_UNLIMITED)) {
			limit = RepoConsts.MAX_RESULTS_1000;
		}
		return limit;
	}

	private AdvSearchResults runAndFilter(PreparedSearch prepared, BeCPGQueryBuilder beCPGQueryBuilder, int maxResults) {
		StopWatch watch = new StopWatch();
		watch.start();
		if (maxResults == RepoConsts.MAX_RESULTS_UNLIMITED) {
			// An unlimited search is filtered afterwards: batch loading would bring every node found, kept or not
			beCPGQueryBuilder.bulkFetchEnabled(false);
		}
		List<NodeRef> nodes = beCPGQueryBuilder.maxResults(maxResults).ofType(prepared.datatype()).inDBIfPossible().list();
		watch.stop();
		if (watch.getTotalTimeSeconds() > 5 && prepared.searchFiltered()) {
			Map<String, String> criteria = prepared.criteria();
			logger.warn("Slow advSearch query for user " + AuthenticationUtil.getRunAsUser() + ", executed in " + watch.getTotalTimeSeconds() + " seconds. Consider indexing assocs: "
					+ String.join(", ", criteria.keySet().stream().filter(k -> k.startsWith(PREFIX_ASSOC))
							.filter(k -> criteria.get(k) != null && !criteria.get(k).isBlank()).toList()));
		}
		if (prepared.isPostFiltered()) {
			nodes = filterWithPlugins(prepared, nodes);
		}
		return new AdvSearchResults(nodes, prepared.isFilteredAfterQuery());
	}

	private List<NodeRef> filterWithPlugins(PreparedSearch prepared, List<NodeRef> nodes) {
		List<NodeRef> filtered = nodes;
		for (AdvSearchPlugin advSearchPlugin : prepared.postFilteringPlugins()) {
			StopWatch watch = new StopWatch();
			watch.start();
			filtered = advSearchPlugin.filter(filtered, prepared.datatype(), prepared.criteria(), prepared.searchConfig());
			watch.stop();
			if (logger.isDebugEnabled()) {
				logger.debug("query filter " + advSearchPlugin.getClass().getName() + " executed in  " + watch.getTotalTimeSeconds()
						+ " seconds, new size: " + filtered.size());
			}
		}
		return filtered;
	}

	private static PagingResults<NodeRef> pageOf(List<NodeRef> nodes, IndexPageRequest pageRequest) {
		int start = Math.min((pageRequest.page() - 1) * pageRequest.pageSize(), nodes.size());
		int end = Math.min(start + pageRequest.pageSize(), nodes.size());
		return new IndexPage(nodes.subList(start, end), end < nodes.size(), new Pair<>(nodes.size(), nodes.size()), null);
	}

	/**
	 * Compiles the criteria into index conditions when the Elasticsearch search subsystem is active: the remote data
	 * list items, then the criteria of every plugin able to do it. On Solr nothing is compiled.
	 *
	 * @param datatype the searched type
	 * @param queryBuilder the query receiving the index conditions
	 * @param criteria the advanced search criteria
	 * @param searchConfig the search configuration
	 * @return the plugins whose criteria still need the query filter and the post filtering
	 */
	private List<AdvSearchPlugin> addIndexQuery(QName datatype, BeCPGQueryBuilder queryBuilder, Map<String, String> criteria, SearchConfig searchConfig) {
		List<AdvSearchPlugin> plugins = advSearchPlugins != null ? Arrays.asList(advSearchPlugins) : List.of();
		if ((criteria == null) || !searchIndexerSettings.isElasticsearchSubsystem() || !isIndexed(datatype)) {
			return plugins;
		}
		advSearchIndexCompiler.compileDataListItems(criteria).addTo(queryBuilder);
		List<AdvSearchPlugin> postFilteringPlugins = new ArrayList<>();
		for (AdvSearchPlugin plugin : plugins) {
			if (!plugin.addIndexQuery(datatype, criteria, searchConfig, queryBuilder)) {
				postFilteringPlugins.add(plugin);
			}
		}
		return postFilteringPlugins;
	}

	/**
	 * Tells whether the searched type is in the index. Most data list item types are not: their grids are filtered on the
	 * database, where an index condition would match nothing.
	 *
	 * @param datatype the searched type, {@code null} for any type
	 * @return {@code true} when the documents of that type are indexed
	 */
	private static boolean isIndexed(QName datatype) {
		return (datatype == null) || !BeCPGQueryBuilder.isExcludedFromIndex(datatype);
	}

	/**
	 * <p>buildQueryFilter.</p>
	 *
	 * @param plugins the plugins still filtering on the database path
	 * @param datatype a {@link org.alfresco.service.namespace.QName} object
	 * @param criteria a {@link java.util.Map} object
	 * @param searchConfig a {@link fr.becpg.repo.search.impl.SearchConfig} object
	 * @return a {@link fr.becpg.repo.search.AdvSearchQueryFilter} object
	 */
	private AdvSearchQueryFilter buildQueryFilter(List<AdvSearchPlugin> plugins, QName datatype, Map<String, String> criteria, SearchConfig searchConfig) {
		AdvSearchQueryFilter queryFilter = AdvSearchQueryFilter.empty();
		for (AdvSearchPlugin advSearchPlugin : plugins) {
			queryFilter.merge(advSearchPlugin.buildQueryFilter(datatype, criteria, searchConfig));
		}
		return queryFilter;
	}

	/**
	 * <p>applyQueryFilter.</p>
	 *
	 * @param beCPGQueryBuilder a {@link fr.becpg.repo.search.BeCPGQueryBuilder} object
	 * @param queryFilter a {@link fr.becpg.repo.search.AdvSearchQueryFilter} object
	 * @return a boolean
	 */
	private boolean applyQueryFilter(BeCPGQueryBuilder beCPGQueryBuilder, AdvSearchQueryFilter queryFilter) {
		if (queryFilter.hasIncludeIds()) {
			if (queryFilter.getIncludeIds().isEmpty()) {
				beCPGQueryBuilder.andID(new NodeRef(StoreRef.STORE_REF_WORKSPACE_SPACESSTORE, "dummy"));
				return true;
			}
			if (queryFilter.getIncludeIds().size() > MAX_QUERY_FILTER_IDS) {
				return false;
			}
			beCPGQueryBuilder.andIDs(queryFilter.getIncludeIds());
		}
		if (!queryFilter.getExcludeIds().isEmpty()) {
			if (queryFilter.getExcludeIds().size() > MAX_QUERY_FILTER_IDS) {
				return false;
			}
			beCPGQueryBuilder.andNotIDs(queryFilter.getExcludeIds());
		}
		return queryFilter.hasIncludeIds() || !queryFilter.getExcludeIds().isEmpty();
	}

	/**
	 * Replaces an association criterion by a criterion on the property that mirrors it, when the model defines one.
	 *
	 * @param criteria the advanced search criteria, changed in place
	 * @deprecated since 26.3.0: the mirror properties {@code <association>AssocIndex} only let Solr search an association as a property. On OpenSearch, becpg-search-indexer indexes the associations themselves as keyword fields, searched through {@code AssociationAwareDictionaryServiceFactory}; the mechanism stays active as long as Solr is supported and goes away with it. On OpenSearch the mirror property is still searched here, which gives the same
	 *             nodes as the association field as long as the property is maintained.
	 */
	@Deprecated(since = "26.3.0", forRemoval = true)
	private void replaceIndexedAssocs(Map<String, String> criteria) {
		if (criteria != null) {
			Map<String, String> toAdd = new HashMap<>();
			Set<String> toRemove = new HashSet<>();
			for (Map.Entry<String, String> entry : criteria.entrySet()) {
				String key = entry.getKey();
				if (key.startsWith(PREFIX_ASSOC)) {
					String assocName = key.replace(PREFIX_ASSOC, "").replace(SUFFIX_OR_ADDED, "").replace("_added", "").replace("_", ":");
					QName assocQName = QName.createQName(assocName, namespaceService);
					QName assocIndexQName = entityDictionaryService.getAssocIndexQName(assocQName);
					if (assocIndexQName != null) {
						String value = entry.getValue();
						String suffix = key.endsWith(SUFFIX_OR_ADDED) ? SUFFIX_OR_ADDED : "_added";
						String newKey = "prop_" + assocIndexQName.toPrefixString().replace(":", "_") + suffix;
						toAdd.put(newKey, value);
						toRemove.add(key);
					}
				}
			}
			criteria.putAll(toAdd);
			for (String keyToRemove : toRemove) {
				criteria.remove(keyToRemove);
			}
		}
	}

	/** {@inheritDoc} */
	@Override
	public BeCPGQueryBuilder createSearchQuery(QName datatype, String term, String tag, boolean isRepo, String siteId, String containerId) {
		BeCPGQueryBuilder beCPGQueryBuilder = BeCPGQueryBuilder.createQuery();
		// Simple keyword search and tag specific search
		if ((term != null) && !term.isEmpty()) {
			addTermQuery(beCPGQueryBuilder, datatype, cleanFTSQuery(term));
		} else if ((tag != null) && !tag.isEmpty()) {
			beCPGQueryBuilder.andFTSQuery("TAG:\"" + tag + "\"");
		}

		// we processed the search terms, so suffix the PATH query

		if (!isRepo) {
			beCPGQueryBuilder.inSite(siteId, containerId);
		} else {
			if(ContentModel.TYPE_CONTENT.equals(datatype)){
				beCPGQueryBuilder.excludeAspect(BeCPGModel.ASPECT_ENTITY_HISTORY);
			}
		}

		if (datatype != null) {
			beCPGQueryBuilder.ofType(datatype);
		}

		beCPGQueryBuilder.excludeSearch();

		return beCPGQueryBuilder;
	}

	/**
	 * Searches the text on the fields of the default search template and of the searched type, and, when it is a plain
	 * code, on the code fields whatever its case and its leading zeros.
	 *
	 * @param queryBuilder the query, completed in place
	 * @param datatype the searched type, null for every type
	 * @param term the search text
	 */
	private void addTermQuery(BeCPGQueryBuilder queryBuilder, QName datatype, String term) {
		String searchTemplate = searchTemplateResolver.searchPageTemplate(datatype);
		queryBuilder.inSearchTemplate(searchTemplate);
		queryBuilder.andFTSQuery(FreeTextQueryBuilder.searchTermQuery(term, searchTemplateResolver.codeFields(searchTemplate)));
	}

	/** {@inheritDoc} */
	@Override
	public void addRelevanceBoosts(BeCPGQueryBuilder queryBuilder) {
		String boostQuery = RelevanceBoostQueryBuilder.boostQuery(systemConfigurationService.listValue(RELEVANCE_BOOSTS_KEY));
		if (!boostQuery.isEmpty()) {
			queryBuilder.andFTSQuery(boostQuery);
		}
	}

	// Advanced search form data search.
	// Supplied as json in the standard Alfresco Forms data structure:
	//    prop_<name>:value|assoc_<name>:value
	//    name = namespace_propertyname|pseudopropertyname
	//    value = string value - comma separated for multi-value, no escaping yet!
	// - underscore represents colon character in name
	// - pseudo property is one of any cm:content url property: mimetype|encoding|size
	// - always string values - interogate DD for type data
	// - an additional "-mode" suffixed parameter for a value is allowed to specify
	//   either an AND or OR join condition for multi-value property searches
	/**
	 * <p>addCriteriaMap.</p>
	 *
	 * @param queryBuilder a {@link fr.becpg.repo.search.BeCPGQueryBuilder} object
	 * @param criteriaMap a {@link java.util.Map} object
	 * @param ignoredFields a {@link java.util.Set} object
	 */
	private void addCriteriaMap(BeCPGQueryBuilder queryBuilder, Map<String, String> criteriaMap, Set<String> ignoredFields) {
		if ((criteriaMap != null) && !criteriaMap.isEmpty()) {

			boolean useSubCats = false;



			for (Map.Entry<String, String> criterion : criteriaMap.entrySet()) {

				String key = criterion.getKey();
				String propValue = criterion.getValue();
				String modePropValue = criteriaMap.get(key + "-mode");

				if (!propValue.isEmpty() && !ignoredFields.contains(key)) {
					// properties
					if (key.startsWith("prop_") && !key.endsWith("-mode")) {

						// found a property - is it namespace_propertyname or
						// pseudo property format?
						String propName = key.substring(5);
						if (propName.contains("_")) {

							propName = propName.replace("_", ":");

							// special case for range packed properties
							if (propName.endsWith("-range")) {

								// currently support text based ranges (usually
								// numbers) or date ranges
								// range value is packed with a | character
								// separator

								// if neither value is specified then there is
								// no need to add the term
								if (!propValue.isEmpty()) {

									String from;
									String to;
									int sepindex = propValue.indexOf("|");
									if (propName.endsWith("-date-range")) {
										// date range found
										propName = propName.substring(0, propName.length() - "-date-range".length());

										// work out if "from" and/or "to" are
										// specified - use MIN and MAX
										// otherwise, and resolve each bound to
										// its "YYYY-MM-DD" day
										String rawFrom = (sepindex < 0) ? propValue : propValue.substring(0, sepindex);
										from = (sepindex == 0 ? "MIN" : resolveDateRangeValue(rawFrom));
										to = (sepindex == (propValue.length() - 1) ? "MAX" : resolveDateRangeValue(propValue.substring(sepindex + 1)));
									} else {
										// simple range found
										propName = propName.substring(0, propName.length() - "-range".length());

										// work out if "min" and/or "max" are
										// specified - use MIN and MAX otherwise
										from = (sepindex == 0 ? "MIN" : propValue.substring(0, sepindex));
										to = (sepindex == (propValue.length() - 1) ? "MAX" : propValue.substring(sepindex + 1));
									}

									queryBuilder.andBetween(QName.createQName(propName, namespaceService), from, to);

								}

							} else if (propName.contains("Hierarchy")) {
								String hierarchiesQuery = anyOf(hierarchyQueries(propName, propValue));
								if (!hierarchiesQuery.isEmpty()) {
									queryBuilder.andFTSQuery(hierarchiesQuery);
								}

							} else if (propName.endsWith(":added")) {

								List<String> nodes = new ArrayList<>();
								String[] results = CriterionValues.toCommaSeparated(propValue).split(",");
								for (String result : results) {
									result = result.replace("\"", "");
									nodes.add(result);
								}

								String propNameReplaced = propName.replace(":added", "");

								String nodesString = nodes.toString().replace(", ", "\" OR @" + propNameReplaced + ":\"")
										.replaceAll(Pattern.quote("["), "\"").replaceAll(Pattern.quote("]"), "\"");

								StringBuilder query = new StringBuilder();
								query.append("@");
								query.append(propNameReplaced);
								query.append(":");
								query.append(nodesString);

								queryBuilder.andFTSQuery(query.toString());

							} else if (propName.endsWith("depthLevel")) {
								Integer maxLevel = null;
								try {
									maxLevel = Integer.parseInt(propValue);
								} catch (Exception e) {
									// do nothing
								}
								if ((maxLevel != null) && (maxLevel > 0)) {
									queryBuilder.andBetween(QName.createQName(propName, namespaceService), "0", propValue);
								}
							} else if (propName.indexOf("cm:taggable") != -1) {
								queryBuilder.andFTSQuery(processDefaultTagProperty(CriterionValues.toCommaSeparated(propValue).split(",")));
							} else if (isCategoryProperty(criteriaMap, key)) {
								// If there's no suffix it means this property holds the value for categories
								if ((propName.indexOf("usesubcats") == -1) && (propName.indexOf("isCategory") == -1)) {
									// Determines if the checkbox use sub categories was clicked
									if ("true".equals(criteriaMap.get(key + "_usesubcats"))) {
										useSubCats = true;
									}

									// Build list of category terms to search for
									String catQuery = "";
									String[] cats = CriterionValues.toCommaSeparated(propValue).split(",");
									if (propName.indexOf("cm:categories") != -1) {
										catQuery = processDefaultCategoryProperty(cats, useSubCats);
									}

									if (!catQuery.isBlank()) {

										queryBuilder.andFTSQuery(catQuery);

									}
								}
							} else if (CriterionValues.isMultiple(propValue)) {
								queryBuilder.andFTSQuery(anyPropertyValueQuery(QName.createQName(propName, namespaceService), propValue));
							} else if (!propValue.startsWith("=") && (isMultiValueProperty(propValue, modePropValue) || isListProperty(criteriaMap, key))) {
								if (propName.indexOf("isListProperty") == -1) {
									queryBuilder.andFTSQuery(processMultiValue(propName, propValue, modePropValue, false));
								}
							} else if (!propName.endsWith("-entry")) {
								// beCPG - bug fix : pb with operator -,
								// AND, OR
								// poivre AND -noir
								// poivre AND noir
								// sushi AND (saumon OR thon) AND -dorade
								// formQuery += (first ? "" : " AND ") +

								if(propValue.startsWith("=")) {
									queryBuilder.andPropEquals(QName.createQName(propName, namespaceService), propValue.replaceFirst("=",""));
								} else if (isNodeRefCriterion(QName.createQName(propName, namespaceService), propValue)) {
									queryBuilder.andPropEquals(QName.createQName(propName, namespaceService), propValue);
								} else {
									queryBuilder.andPropQuery(QName.createQName(propName, namespaceService), cleanValue(propValue));
								}
							}
						} else {

							if (CriterionValues.isMultiple(propValue)) {
								queryBuilder.andFTSQuery(processMultiValue(propName, CriterionValues.toCommaSeparated(propValue), null, true));
							} else if (isMultiValueProperty(propValue, modePropValue)) {
								queryBuilder.andFTSQuery(processMultiValue(propName, propValue, modePropValue, true));
							} else {
								// pseudo cm:content property - e.g.
								// mimetype,size
								// or encoding
								queryBuilder.andFTSQuery("cm:content." + propName + ":\"" + propValue + "\"");
							}

						}

					}
				}
			}

		}

	}

	/**
	 * Resolves a date-range bound to the "YYYY-MM-DD" form expected by the search engine.
	 *
	 * The engine does not evaluate date arithmetic on range bounds, so the "NOW" token and its
	 * offsets are computed here; any other value is an ISO date of which only the day part is kept.
	 *
	 * @param value the raw range bound (ISO date or "NOW" token)
	 * @return the bound as a "YYYY-MM-DD" date
	 */
	private static String resolveDateRangeValue(String value) {
		Matcher matcher = DATE_RANGE_TOKEN_PATTERN.matcher(value.trim().toUpperCase());
		if (matcher.matches()) {
			return shiftToday(matcher.group(1), matcher.group(2), matcher.group(3)).toString();
		}
		return value.length() > ISO_DATE_LENGTH ? value.substring(0, ISO_DATE_LENGTH) : value;
	}

	/**
	 * Shifts the current day by the offset of a "NOW" token.
	 *
	 * @param sign the offset sign, or <code>null</code> for a bare "NOW"
	 * @param amount the offset amount
	 * @param unit the offset unit (DAY, WEEK, MONTH or YEAR)
	 * @return the shifted day
	 */
	private static LocalDate shiftToday(String sign, String amount, String unit) {
		LocalDate today = LocalDate.now();
		if (unit == null) {
			return today;
		}
		long offset = "-".equals(sign) ? -Long.parseLong(amount) : Long.parseLong(amount);
		return switch (unit) {
		case "WEEK" -> today.plusWeeks(offset);
		case "MONTH" -> today.plusMonths(offset);
		case "YEAR" -> today.plusYears(offset);
		default -> today.plusDays(offset);
		};
	}

	/**
	 * <p>cleanFTSQuery.</p>
	 *
	 * @param query a {@link java.lang.String} object
	 * @return a {@link java.lang.String} object
	 */
	private String cleanFTSQuery(String query) {
		return query.replace("#", "");
	}

	/**
	 * <p>Cleans a property criterion value before it is injected in the FTS query.</p>
	 *
	 * The dot is kept: it is a legal word character in the FTS grammar and belongs to the
	 * indexed value of untokenised properties such as cm:creator or bcpg:erpCode.
	 *
	 * @param propValue a {@link java.lang.String} object
	 * @return a {@link java.lang.String} object
	 */
	private String cleanValue(String propValue) {
		String cleanQuery = propValue.replace("#", "").replace("%", "");

		if (cleanQuery.contains("\",\"")) {
			cleanQuery = cleanQuery.replace("\",\"", "\" OR \"");
		}

		return escapeValue(cleanQuery);
	}

	/**
	 * <p>
	 * escapeValue.
	 * </p>
	 *
	 * @param value
	 *            a {@link java.lang.String} object.
	 * @return a {@link java.lang.String} object.
	 */
	protected String escapeValue(String value) {
		StringBuilder buf = new StringBuilder();
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			if ((c == '{') || (c == '}') || (c == ':') || (c == '-') || (c == '/')) {
				buf.append('\\');
			}
			buf.append(c);
		}
		return buf.toString();
	}

	/**
	 * Gives the query of each value of a hierarchy criterion: the nodes of a hierarchy given by its node reference or
	 * its name, on the hierarchy property of the depth level of the first node found.
	 *
	 * @param propName the hierarchy property
	 * @param propValue the criterion value, holding one or several hierarchies
	 * @return the query of each value matching a hierarchy
	 */
	private List<String> hierarchyQueries(String propName, String propValue) {
		List<String> queries = new ArrayList<>();
		for (String hierarchy : CriterionValues.split(propValue)) {
			String hierarchyQuery = getHierarchyQuery(propName, hierarchy);
			if ((hierarchyQuery != null) && !hierarchyQuery.isEmpty()) {
				queries.add(hierarchyNodesQuery(propName, hierarchyQuery));
			}
		}
		return queries;
	}

	private String hierarchyNodesQuery(String propName, String hierarchyQuery) {
		List<String> hierarchyNodes = new ArrayList<>();
		for (String result : hierarchyQuery.split(",")) {
			hierarchyNodes.add(result.replace("\"", ""));
		}
		String hierarchyPropName = hierarchyPropertyName(propName, hierarchyNodes.get(0));
		String hierarchyNodesString = hierarchyNodes.toString().replace(", ", "\" OR @" + hierarchyPropName + ":\"")
				.replaceAll(Pattern.quote("["), "\"").replaceAll(Pattern.quote("]"), "\"");
		return "@" + hierarchyPropName + ":" + hierarchyNodesString;
	}

	private String hierarchyPropertyName(String propName, String firstNode) {
		String hierarchyPropName = propName;
		Integer depthLevel = getHierarchyLevel(new NodeRef(firstNode));
		if ((depthLevel != null) && !hierarchyPropName.contains(depthLevel.toString())) {
			hierarchyPropName = hierarchyPropName.replaceAll("\\d", depthLevel.toString());
		}
		if (entityDictionaryService.getProperty(QName.createQName(hierarchyPropName, namespaceService)) == null) {
			hierarchyPropName = propName;
		}
		return hierarchyPropName;
	}

	/**
	 * Builds the query matching any of the values of a property criterion, each value being matched as a single value
	 * criterion is: exactly when it starts with {@code =} or is a node reference of a d:noderef property, as a contained
	 * value otherwise.
	 *
	 * @param propQName the property
	 * @param propValue the criterion value, holding several values
	 * @return the FTS query
	 */
	String anyPropertyValueQuery(QName propQName, String propValue) {
		List<String> valueQueries = new ArrayList<>();
		for (String value : CriterionValues.split(propValue)) {
			valueQueries.add(propertyValueQuery(propQName, value));
		}
		return anyOf(valueQueries);
	}

	private String propertyValueQuery(QName propQName, String value) {
		if (value.startsWith(EQUALS_PREFIX)) {
			return exactValueQuery(propQName, value.substring(EQUALS_PREFIX.length()));
		}
		if (isNodeRefCriterion(propQName, value)) {
			return exactValueQuery(propQName, value);
		}
		return propQName + ":(" + cleanValue(value) + ")";
	}

	private static String exactValueQuery(QName propQName, String value) {
		return EQUALS_PREFIX + propQName + ":\"" + value.replace("\"", "\\\"") + "\"";
	}

	/**
	 * Joins queries with OR, each in its own group.
	 *
	 * @param queries the queries
	 * @return the query matching any of them, empty when there is none
	 */
	static String anyOf(List<String> queries) {
		if (queries.isEmpty()) {
			return "";
		}
		return "(" + String.join(") OR (", queries) + ")";
	}

	/**
	 * <p>getHierarchyQuery.</p>
	 *
	 * @param propName a {@link java.lang.String} object
	 * @param hierarchyName a {@link java.lang.String} object
	 * @return a {@link java.lang.String} object
	 */
	private String getHierarchyQuery(String propName, String hierarchyName) {
		List<NodeRef> nodes = null;

		StopWatch watch = null;
		if (logger.isDebugEnabled()) {
			watch = new StopWatch();
			watch.start();
		}

		if (!NodeRef.isNodeRef(hierarchyName)) {

			BeCPGQueryBuilder queryBuilder = BeCPGQueryBuilder.createQuery()
					.inSubPath(RepoConsts.PATH_SYSTEM + "/" + RepoConsts.PATH_PRODUCT_HIERARCHY + "/"
							+ BeCPGModel.ASSOC_ENTITYLISTS.toPrefixString(namespaceService))
					.inType(BeCPGModel.TYPE_LINKED_VALUE).andPropQuery(BeCPGModel.PROP_LKV_VALUE, hierarchyName);

			if (propName.endsWith("Hierarchy1")) {
				queryBuilder.andPropEquals(BeCPGModel.PROP_DEPTH_LEVEL, "1");
			}

			nodes = queryBuilder.list();
		}

		StringBuilder ret = new StringBuilder();
		if ((nodes != null) && !nodes.isEmpty()) {
			for (NodeRef node : nodes) {
				ret.append(" \"").append(node.toString()).append("\"");
			}
		} else {
			ret.append("\"").append(hierarchyName).append("\"");
		}

		if (logger.isDebugEnabled() && (watch != null)) {
			watch.stop();
			logger.debug("getHierarchyQuery executed in  " + watch.getTotalTimeSeconds() + " seconds ");
		}
		return ret.toString();
	}

	/**
	 * <p>getHierarchyLevel.</p>
	 *
	 * @param hierarchyNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return the depth level of the hierarchy, null when it no longer exists: products may still reference a deleted
	 *         hierarchy, and searching them by it must not fail
	 */
	private Integer getHierarchyLevel(NodeRef hierarchyNodeRef) {
		if (!nodeService.exists(hierarchyNodeRef)) {
			return null;
		}
		return (Integer) nodeService.getProperty(hierarchyNodeRef, BeCPGModel.PROP_DEPTH_LEVEL);
	}

	/**
	 * <p>isSearchFiltered.</p>
	 *
	 * @param plugins the plugins still filtering on the database path
	 * @param criteria a {@link java.util.Map} object
	 * @return a boolean
	 */
	private boolean isSearchFiltered(List<AdvSearchPlugin> plugins, Map<String, String> criteria) {
		for (AdvSearchPlugin advSearchPlugin : plugins) {
			if (advSearchPlugin.isSearchFiltered(criteria)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * <p>isMultiValueProperty.</p>
	 *
	 * @param propValue a {@link java.lang.String} object
	 * @param modePropValue a {@link java.lang.String} object
	 * @return a boolean
	 */
	boolean isMultiValueProperty(String propValue, String modePropValue) {
		return propValue.contains(",");
	}

	/**
	 * Helper method used to construct lucene query fragment for a multi-valued property.
	 *
	 * @param propName property name
	 * @param propValue property value (comma separated)
	 * @param operand logical operand that should be used
	 * @param pseudo is it a pseudo property
	 * @return lucene query with multi-valued property
	 */
	String processMultiValue(String propName, String propValue, String operand, boolean pseudo) {

		String[] multiValue = propValue.split(",");
		StringBuilder formQuery = new StringBuilder();
		if(operand == null || operand.isBlank()) {
			operand = "OR";
		}

		for (var i = 0; i < multiValue.length; i++) {

			if (i > 0) {
				formQuery.append(' ').append(operand).append(' ');
			}

			if (pseudo) {
				formQuery.append("(cm:content.").append(propName).append(":\"").append(multiValue[i]).append("\")");
			} else {
				formQuery.append(QName.createQName(propName, namespaceService)).append(":(")
						.append(cleanValue(multiValue[i])).append(")");
			}
		}

		return formQuery.toString();
	}

	/*
	 * @return true if it is tied to a list of properties, false otherwise
	 */
	/**
	 * <p>isListProperty.</p>
	 *
	 * @param criteriaMap a {@link java.util.Map} object
	 * @param prop a {@link java.lang.String} object
	 * @return a boolean
	 */
	private boolean isListProperty(Map<String, String> criteriaMap, String prop) {
		return (prop.indexOf("isListProperty") != -1) || criteriaMap.containsKey(prop + "_isListProperty");
	}

	/**
	 * Tells whether a criterion gives a node reference for a d:noderef property, such as the legends of a project. It
	 * is searched as an exact quoted value: the escaped contains clause found nothing on the database query engine.
	 *
	 * @param propQName the property of the criterion
	 * @param propValue the value of the criterion
	 * @return true for a node reference on a d:noderef property
	 */
	private boolean isNodeRefCriterion(QName propQName, String propValue) {
		if (!NodeRef.isNodeRef(propValue)) {
			return false;
		}
		PropertyDefinition property = entityDictionaryService.getProperty(propQName);
		return (property != null) && DataTypeDefinition.NODE_REF.equals(property.getDataType().getName());
	}

	/**
	 * Helper method used to determine whether the property is tied to categories.
	 *
	 * @param criteriaMap the list of the properties provided to the form
	 * @param prop property name
	 * @return true if it is tied to categories, false otherwise
	 */
	private boolean isCategoryProperty(Map<String, String> criteriaMap, String prop) {
		return (prop.indexOf("usesubcats") != -1) || (prop.indexOf("isCategory") != -1) || criteriaMap.containsKey(prop + "_usesubcats")
				|| criteriaMap.containsKey(prop + "_isCategory");
	}

	/**
	 * Helper method used to construct lucene query fragment for a default category property.
	 *
	 * @param cats the selected categories (array of string noderef)
	 * @param useSubCats boolean that indicates if should search also in subcategories
	 * @return lucene query with default category property
	 */
	private String processDefaultCategoryProperty(String[] cats, boolean useSubCats) {
		boolean firstCat = true;
		StringBuilder catQuery = new StringBuilder();
		final Map<String, String> cache = new HashMap<>();
		for (String cat : cats) {

			NodeRef catNode = new NodeRef(cat);

			final StringBuilder buf = new StringBuilder(128);
			final Path path = nodeService.getPath(catNode);
			for (final Path.Element e : path) {
					if (e instanceof Path.ChildAssocElement childAssocElement) {
					final QName qname = childAssocElement.getRef().getQName();
					if (qname != null) {
						String prefix = cache.get(qname.getNamespaceURI());
						if (prefix == null) {
							// first request for this namespace prefix, get and cache result
							Collection<String> prefixes = namespaceService.getPrefixes(qname.getNamespaceURI());
							prefix = !prefixes.isEmpty() ? prefixes.iterator().next() : "";
							cache.put(qname.getNamespaceURI(), prefix);
						}
						buf.append('/');
						if (!prefix.isEmpty()) {
							buf.append(prefix).append(':');
						}
						buf.append(ISO9075.encode(qname.getLocalName()));
					}
				} else {
					buf.append('/').append(e.toString());
				}
			}

			catQuery.append(firstCat ? "" : " OR ").append("PATH:\"").append(buf.toString()).append(useSubCats ? "//*\"" : "/member\"");

			firstCat = false;

		}
		return catQuery.toString();
	}

	/**
	 * Helper method used to construct lucene query fragment for tag property.
	 *
	 * @param cats the selected categories (array of string NodeRef)
	 * @return lucene query with custom tag property
	 */
	private String processDefaultTagProperty(String[] cats) {
		StringBuilder catQuery = new StringBuilder();

		boolean first = true;
		for (String cat : cats) {

			NodeRef catNode = new NodeRef(cat);

			catQuery.append(first ? "" : " OR ").append("TAG:\"").append(nodeService.getProperty(catNode, ContentModel.PROP_NAME)).append("\"");
			first = false;
		}

		return catQuery.toString();
	}

}
