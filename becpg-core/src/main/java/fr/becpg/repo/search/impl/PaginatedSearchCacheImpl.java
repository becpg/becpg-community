package fr.becpg.repo.search.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map.Entry;
import java.util.function.Supplier;

import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.util.GUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import fr.becpg.repo.cache.BeCPGCacheService;
import fr.becpg.repo.entity.datalist.data.MultiLevelListData;
import fr.becpg.repo.search.PaginatedSearchCache;

/**
 * <p>PaginatedSearchCacheImpl class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
@Service("paginatedSearchCache")
public class PaginatedSearchCacheImpl  implements PaginatedSearchCache {

		/** Constant <code>CACHE_KEY="PaginatedSearchCache.class.getName()"</code> */
		private static final String CACHE_KEY = PaginatedSearchCache.class.getName();
		
		/** Constant <code>CACHE_KEY_MULTI_LEVEL="PaginatedSearchCache.class.getName()+.m"{trunked}</code> */
		private static final String CACHE_KEY_MULTI_LEVEL = PaginatedSearchCache.class.getName()+".multiLevel";

		private static final String CACHE_KEY_DEFERRED = PaginatedSearchCache.class.getName() + ".deferred";
		
	
		@Autowired
		BeCPGCacheService beCPGCacheService;

	
		/** {@inheritDoc} */
		/**
		 * <p>Scopes a query identifier to the user it was issued for.</p>
		 *
		 * The identifier travels to the client and comes back on the next page, so it must not be enough
		 * on its own to read the results back: a cached list is the outcome of a search run with one
		 * user's permissions, and it is not filtered again on the way out.
		 *
		 * @param queryId a {@link java.lang.String} object
		 * @return the cache key for the current user
		 */
		private String cacheKey(String queryId) {
			String userName = AuthenticationUtil.getFullyAuthenticatedUser();

			return ((userName != null) ? userName : AuthenticationUtil.SYSTEM_USER_NAME) + "|" + queryId;
		}

		@Override
		public List<NodeRef> getSearchResults(String queryId) {
			List<NodeRef> ret = null;
			
			if(queryId!=null){
				ret =  beCPGCacheService.getFromCache(CACHE_KEY, cacheKey(queryId));
				if( ret == null){
					MultiLevelListData data = getSearchMultiLevelResults(queryId);
					if(data!=null){
						ret = extract(data);
					}
				}
				if (ret == null) {
					ret = runDeferredSearch(queryId);
				}
			}
			
			return ret;
		}
		
		/**
		 * <p>extract.</p>
		 *
		 * @param data a {@link fr.becpg.repo.entity.datalist.data.MultiLevelListData} object
		 * @return a {@link java.util.List} object
		 */
		private List<NodeRef> extract(MultiLevelListData data) {
			List<NodeRef> ret = new ArrayList<>();
			
			for (Entry<NodeRef, MultiLevelListData> entry : data.getTree().entrySet()) {
				NodeRef nodeRef = entry.getKey();
				ret.add(nodeRef);
				ret.addAll(extract(entry.getValue()));
			}
			
			return ret;
		}

		/** {@inheritDoc} */
		@Override
		public String storeSearchResults(List<NodeRef> results) {
			String queryExecutionId = GUID.generate();
			beCPGCacheService.storeInCache(CACHE_KEY, cacheKey(queryExecutionId), results);
			return queryExecutionId;
		}
		
		

		/** {@inheritDoc} */
		/**
		 * Runs a search kept by {@link #storeSearchQuery(Supplier)} and keeps its result list under the same identifier.
		 *
		 * @param queryId the identifier
		 * @return the result list, {@code null} when no search is kept under the identifier
		 */
		private List<NodeRef> runDeferredSearch(String queryId) {
			Supplier<List<NodeRef>> search = beCPGCacheService.getFromCache(CACHE_KEY_DEFERRED, cacheKey(queryId));
			if (search == null) {
				return null;
			}
			List<NodeRef> results = search.get();
			beCPGCacheService.storeInCache(CACHE_KEY, cacheKey(queryId), results);
			return results;
		}

		@Override
		public String storeSearchQuery(Supplier<List<NodeRef>> search) {
			String queryExecutionId = GUID.generate();
			beCPGCacheService.storeInCache(CACHE_KEY_DEFERRED, cacheKey(queryExecutionId), search);
			return queryExecutionId;
		}

		@Override
		public boolean containsSearch(String queryId) {
			return (beCPGCacheService.getFromCache(CACHE_KEY, cacheKey(queryId)) != null)
					|| (beCPGCacheService.getFromCache(CACHE_KEY_DEFERRED, cacheKey(queryId)) != null);
		}

		@Override
		public MultiLevelListData getSearchMultiLevelResults(String queryId) {
			if(queryId!=null){
				return beCPGCacheService.getFromCache(CACHE_KEY_MULTI_LEVEL, cacheKey(queryId));
			}
			return null;
		}

		/** {@inheritDoc} */
		@Override
		public String storeMultiLevelSearchResults(MultiLevelListData listData) {
			String queryExecutionId = GUID.generate();
			beCPGCacheService.storeInCache(CACHE_KEY_MULTI_LEVEL, cacheKey(queryExecutionId), listData);
			return queryExecutionId;
		}
	
}
