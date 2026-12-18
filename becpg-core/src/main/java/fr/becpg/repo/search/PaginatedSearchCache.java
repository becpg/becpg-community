package fr.becpg.repo.search;

import java.util.List;
import java.util.function.Supplier;

import org.alfresco.service.cmr.repository.NodeRef;

import fr.becpg.repo.entity.datalist.data.MultiLevelListData;

/**
 * <p>PaginatedSearchCache interface.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
public interface PaginatedSearchCache {
	
	/**
	 * <p>getSearchResults.</p>
	 *
	 * @param queryId a {@link java.lang.String} object.
	 * @return a {@link java.util.List} object.
	 */
	public List<NodeRef> getSearchResults(String queryId);
	
	/**
	 * <p>storeSearchResults.</p>
	 *
	 * @param results a {@link java.util.List} object.
	 * @return a {@link java.lang.String} object.
	 */
	public String storeSearchResults(List<NodeRef> results);

	/**
	 * Keeps a search whose result list is only computed when {@link #getSearchResults(String)} first asks for it, for a
	 * search read page by page from the index whose whole list only the actions on all pages need.
	 *
	 * @param search runs the search, as the user reading the results
	 * @return the identifier of the result list
	 */
	public String storeSearchQuery(Supplier<List<NodeRef>> search);

	/**
	 * Tells whether a result list, or a search kept by {@link #storeSearchQuery(Supplier)}, is known under an
	 * identifier for the current user, without running the search.
	 *
	 * @param queryId the identifier
	 * @return {@code true} when known
	 */
	public boolean containsSearch(String queryId);

	/**
	 * <p>getSearchMultiLevelResults.</p>
	 *
	 * @param queryExecutionId a {@link java.lang.String} object.
	 * @return a {@link fr.becpg.repo.entity.datalist.data.MultiLevelListData} object.
	 */
	public MultiLevelListData getSearchMultiLevelResults(String queryExecutionId);

	/**
	 * <p>storeMultiLevelSearchResults.</p>
	 *
	 * @param listData a {@link fr.becpg.repo.entity.datalist.data.MultiLevelListData} object.
	 * @return a {@link java.lang.String} object.
	 */
	public String storeMultiLevelSearchResults(MultiLevelListData listData);

}
