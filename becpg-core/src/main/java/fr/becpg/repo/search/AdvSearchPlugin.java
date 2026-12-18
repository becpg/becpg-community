package fr.becpg.repo.search;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;

import fr.becpg.repo.search.impl.SearchConfig;

/**
 * <p>AdvSearchPlugin interface.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
public interface AdvSearchPlugin {

	/**
	 * <p>filter.</p>
	 *
	 * @param nodes a {@link java.util.List} object.
	 * @param datatype a {@link org.alfresco.service.namespace.QName} object.
	 * @param criteria a {@link java.util.Map} object.
	 * @param searchConfig a {@link fr.becpg.repo.search.impl.SearchConfig} object.
	 * @return a {@link java.util.List} object.
	 */
	List<NodeRef> filter(List<NodeRef> nodes, QName datatype, Map<String, String> criteria, SearchConfig searchConfig);

	/**
	 * <p>buildQueryFilter.</p>
	 *
	 * @param datatype a {@link org.alfresco.service.namespace.QName} object
	 * @param criteria a {@link java.util.Map} object
	 * @param searchConfig a {@link fr.becpg.repo.search.impl.SearchConfig} object
	 * @return a {@link fr.becpg.repo.search.AdvSearchQueryFilter} object
	 */
	default AdvSearchQueryFilter buildQueryFilter(QName datatype, Map<String, String> criteria, SearchConfig searchConfig) {
		AdvSearchQueryFilter queryFilter = AdvSearchQueryFilter.empty();
		queryFilter.setRequiresPostFiltering(isSearchFiltered(criteria));
		return queryFilter;
	}

	/**
	 * Compiles the criteria of this plugin into index conditions added to the query, when the Elasticsearch search
	 * subsystem is active. A plugin returning <code>true</code> is no longer asked for a query filter nor for a post
	 * filtering; a plugin returning <code>false</code> (the default) keeps its database and Java path.
	 *
	 * @param datatype the searched type
	 * @param criteria the advanced search criteria
	 * @param searchConfig the search configuration
	 * @param queryBuilder the query receiving the index conditions
	 * @return <code>true</code> when every criterion of the plugin is answered by the index
	 */
	default boolean addIndexQuery(QName datatype, Map<String, String> criteria, SearchConfig searchConfig, BeCPGQueryBuilder queryBuilder) {
		return false;
	}

	/**
	 * <p>getIgnoredFields.</p>
	 *
	 * @param datatype a {@link org.alfresco.service.namespace.QName} object.
	 * @param searchConfig a {@link fr.becpg.repo.search.impl.SearchConfig} object.
	 * @return a {@link java.util.Set} object.
	 */
	Set<String> getIgnoredFields(QName datatype, SearchConfig searchConfig);

	/**
	 * <p>isSearchFiltered.</p>
	 *
	 * @param criteria a {@link java.util.Map} object
	 * @return a boolean
	 */
	boolean isSearchFiltered(Map<String, String> criteria);

}
