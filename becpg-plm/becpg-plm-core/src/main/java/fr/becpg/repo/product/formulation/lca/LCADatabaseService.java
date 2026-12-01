package fr.becpg.repo.product.formulation.lca;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.model.Repository;
import org.alfresco.service.cmr.model.FileFolderService;
import org.alfresco.service.cmr.model.FileInfo;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.becpg.model.PLMModel;
import fr.becpg.repo.autocomplete.AutoCompleteEntry;
import fr.becpg.repo.autocomplete.AutoCompletePage;
import fr.becpg.repo.cache.BeCPGCacheService;
import fr.becpg.repo.helper.BeCPGQueryHelper;
import fr.becpg.repo.product.data.productList.LCAListDataItem;
import fr.becpg.repo.search.BeCPGQueryBuilder;

/**
 * <p>LCADatabaseService class.</p>
 *
 * @author valentin
 * @version $Id: $Id
 */
@Service("lcaDatabaseService")
public class LCADatabaseService {

	/** Constant <code>DATABASES_FOLDER="/app:company_home/cm:System/cm:LCADatab"{trunked}</code> */
	private static final String DATABASES_FOLDER = "/app:company_home/cm:System/cm:LCADatabases";

	/** Transaction cache of the parsed databases and of the indicators found by code */
	private static final String CACHE_KEY = LCADatabaseService.class.getName();

	/** Constant <code>DATA_CACHE_PREFIX="data."</code> */
	private static final String DATA_CACHE_PREFIX = "data.";

	/** Constant <code>DATABASES_CACHE_PREFIX="databases."</code> */
	private static final String DATABASES_CACHE_PREFIX = "databases.";

	/** Constant <code>INDICATOR_CACHE_PREFIX="indicator."</code> */
	private static final String INDICATOR_CACHE_PREFIX = "indicator.";

	private final NodeService nodeService;
	
	private final FileFolderService fileFolderService;
	
	private final Repository repositoryHelper;
	
	private final LCADatabasePlugin[] lcaPlugins;

	private final BeCPGCacheService beCPGCacheService;

	/**
	 * <p>Constructor for LCADatabaseService.</p>
	 *
	 * @param nodeService a {@link org.alfresco.service.cmr.repository.NodeService} object
	 * @param fileFolderService a {@link org.alfresco.service.cmr.model.FileFolderService} object
	 * @param repositoryHelper a {@link org.alfresco.repo.model.Repository} object
	 * @param lcaPlugins an array of {@link fr.becpg.repo.product.formulation.lca.LCADatabasePlugin} objects
	 * @param beCPGCacheService a {@link fr.becpg.repo.cache.BeCPGCacheService} object
	 */
	@Autowired
	public LCADatabaseService(@Qualifier("nodeService") NodeService nodeService,
			@Qualifier("fileFolderService") FileFolderService fileFolderService,
			@Qualifier("repositoryHelper") Repository repositoryHelper,
			LCADatabasePlugin[] lcaPlugins, BeCPGCacheService beCPGCacheService) {
		this.nodeService = nodeService;
		this.fileFolderService = fileFolderService;
		this.repositoryHelper = repositoryHelper;
		this.lcaPlugins = lcaPlugins;
		this.beCPGCacheService = beCPGCacheService;
	}

	/**
	 * <p>getPlugin.</p>
	 *
	 * @param databaseNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link fr.becpg.repo.product.formulation.lca.LCADatabasePlugin} object
	 */
	private LCADatabasePlugin getPlugin(NodeRef databaseNodeRef) {
		return findPlugin(databaseNodeRef).orElseThrow(
				() -> new IllegalStateException("unknown LCA database: " + nodeService.getProperty(databaseNodeRef, ContentModel.PROP_NAME)));
	}

	/**
	 * <p>findPlugin.</p>
	 *
	 * @param databaseNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return the plugin reading the database, empty when no plugin accepts its file name
	 */
	private Optional<LCADatabasePlugin> findPlugin(NodeRef databaseNodeRef) {
		String databaseFilename = (String) nodeService.getProperty(databaseNodeRef, ContentModel.PROP_NAME);
		if (databaseFilename == null) {
			return Optional.empty();
		}
		for (LCADatabasePlugin lcaDatabasePlugin : lcaPlugins) {
			if (lcaDatabasePlugin.acceptDatabaseFilename(databaseFilename)) {
				return Optional.of(lcaDatabasePlugin);
			}
		}
		return Optional.empty();
	}

	/**
	 * <p>Databases of the LCA folder read by the plugin of a method.</p>
	 *
	 * @param method the method of the plugin, such as {@code Ecobalyse}
	 * @return the databases, never null
	 */
	public List<NodeRef> findDatabases(String method) {
		return beCPGCacheService.getFromTransactionCache(CACHE_KEY, DATABASES_CACHE_PREFIX + method, () -> {
			List<NodeRef> databases = new ArrayList<>();
			for (FileInfo database : getLCADatabases()) {
				Optional<LCADatabasePlugin> plugin = findPlugin(database.getNodeRef());
				if (plugin.isPresent() && method.equals(plugin.get().getMethod())) {
					databases.add(database.getNodeRef());
				}
			}
			return databases;
		});
	}

	/**
	 * <p>Entries of a database, parsed once per transaction: a formulation reads it for
	 * every component.</p>
	 *
	 * @param databaseNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return the entries by identifier
	 */
	private Map<String, LCAData> extractData(NodeRef databaseNodeRef) {
		return beCPGCacheService.getFromTransactionCache(CACHE_KEY, DATA_CACHE_PREFIX + databaseNodeRef,
				() -> getPlugin(databaseNodeRef).extractData(databaseNodeRef));
	}
	
	/**
	 * <p>getLCADatabases.</p>
	 *
	 * @return a {@link java.util.List} object
	 */
	public List<FileInfo> getLCADatabases() {
		NodeRef dbFolderNR = BeCPGQueryBuilder.createQuery().inDB().selectNodeByPath(repositoryHelper.getCompanyHome(), DATABASES_FOLDER);
		if (dbFolderNR != null) {
			return fileFolderService.listFiles(dbFolderNR);
		} else {
			return new ArrayList<>();
		}
	}
	
	/**
	 * <p>suggest.</p>
	 *
	 * @param databaseNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param query a {@link java.lang.String} object
	 * @param pageNum a {@link java.lang.Integer} object
	 * @param pageSize a {@link java.lang.Integer} object
	 * @return a {@link fr.becpg.repo.autocomplete.AutoCompletePage} object
	 */
	public AutoCompletePage suggest(NodeRef databaseNodeRef, String query, Integer pageNum, Integer pageSize) {

		List<LCAData> matches = new ArrayList<>();
		LCADatabasePlugin plugin = getPlugin(databaseNodeRef);
		Map<String, LCAData> lcaData = plugin.extractData(databaseNodeRef);
		
		String preparedQuery = BeCPGQueryHelper.prepareQuery(query).replace("*", "");

		matches.addAll(lcaData.values().stream().filter(res -> BeCPGQueryHelper.isQueryMatch(query, res.getValue()))
						.limit(100).collect(Collectors.toList()));

		matches.sort((o1, o2) -> {

			if (BeCPGQueryHelper.isAllQuery(query)) {
				return o1.getValue().compareTo(o2.getValue());
			}

			String value = BeCPGQueryHelper.prepareQueryForSorting(o1.getValue()).replace("*", "").replace(preparedQuery, "A");
			String value2 = BeCPGQueryHelper.prepareQueryForSorting(o2.getValue()).replace("*", "").replace(preparedQuery, "A");

			return value.compareTo(value2);

		});

		return new AutoCompletePage(matches, pageNum, pageSize, values -> {
			List<AutoCompleteEntry> suggestions = new ArrayList<>();
			if (values != null) {
				for (LCAData value : values) {
					suggestions.add(new AutoCompleteEntry(value.getId(), value.toString(), "category"));
				}
			}
			return suggestions;
		});
	}

	/**
	 * <p>Turns one entry of an LCA database into the lines of an LCA list.</p>
	 *
	 * @param databaseNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param entity the identifier of the entry in the database
	 * @return a {@link java.util.List} object, never null
	 */
	public List<LCAListDataItem> extractLCAList(NodeRef databaseNodeRef, String entity) {
		LCAData efpData = extractData(databaseNodeRef).get(entity);

		if (efpData == null) {
			return new ArrayList<>();
		}

		return toLCAList(efpData, getPlugin(databaseNodeRef).getMethod());
	}

	/**
	 * <p>Turns the first entry of a database matching one of the keys into the lines of an
	 * LCA list. The keys are matched on the identifier of the entries first, then on their
	 * name ignoring case.</p>
	 *
	 * @param databaseNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param keys the identifiers or names the entry may be known by, in order of preference
	 * @return a {@link java.util.List} object, empty when no entry matches
	 */
	public List<LCAListDataItem> findLCAList(NodeRef databaseNodeRef, List<String> keys) {
		Optional<LCAData> entry = findEntry(extractData(databaseNodeRef), keys);

		if (entry.isEmpty()) {
			return new ArrayList<>();
		}

		return toLCAList(entry.get(), getPlugin(databaseNodeRef).getMethod());
	}

	/**
	 * <p>findEntry.</p>
	 *
	 * @param lcaData the entries of a database by identifier
	 * @param keys the identifiers or names the entry may be known by
	 * @return a {@link java.util.Optional} object
	 */
	private Optional<LCAData> findEntry(Map<String, LCAData> lcaData, List<String> keys) {
		for (String key : keys) {
			if (lcaData.containsKey(key)) {
				return Optional.of(lcaData.get(key));
			}
		}
		for (String key : keys) {
			for (LCAData data : lcaData.values()) {
				if (key.equalsIgnoreCase(data.getValue())) {
					return Optional.of(data);
				}
			}
		}
		return Optional.empty();
	}

	/**
	 * <p>toLCAList.</p>
	 *
	 * @param lcaData an entry of a database
	 * @param method the method of the database
	 * @return the lines of the indicators the repository holds
	 */
	private List<LCAListDataItem> toLCAList(LCAData lcaData, String method) {
		List<LCAListDataItem> items = new ArrayList<>();

		for (Map.Entry<String, Double> impact : lcaData.getImpacts().entrySet()) {
			LCAListDataItem item = createLCAListDataItem(impact.getKey(), impact.getValue());
			if (item != null) {
				item.setMethod(method);
				items.add(item);
			}
		}

		return items;
	}

	/**
	 * <p>createLCAListDataItem.</p>
	 *
	 * @param lcaCode the indicator code, as held by {@code bcpg:lcaCode}
	 * @param lcaValue the impact value
	 * @return the line, or null when the repository holds no indicator for that code
	 */
	private LCAListDataItem createLCAListDataItem(String lcaCode, Double lcaValue) {
		if (lcaValue == null) {
			return null;
		}

		Optional<NodeRef> lca = findIndicator(lcaCode);

		if (lca.isEmpty()) {
			return null;
		}

		LCAListDataItem item = new LCAListDataItem();
		item.setLca(lca.get());
		item.setValue(lcaValue);

		return item;
	}

	/**
	 * <p>Indicator holding a code, looked up once per transaction.</p>
	 *
	 * @param lcaCode the indicator code, as held by {@code bcpg:lcaCode}
	 * @return a {@link java.util.Optional} object
	 */
	private Optional<NodeRef> findIndicator(String lcaCode) {
		return beCPGCacheService.getFromTransactionCache(CACHE_KEY, INDICATOR_CACHE_PREFIX + lcaCode, () -> {
			List<NodeRef> lca = BeCPGQueryBuilder.createQuery().inDB().ofType(PLMModel.TYPE_LCA).andPropEquals(PLMModel.PROP_LCA_CODE, lcaCode)
					.list();
			return ((lca == null) || lca.isEmpty()) ? Optional.empty() : Optional.of(lca.get(0));
		});
	}

	/**
	 * <p>extractScore.</p>
	 *
	 * @param databaseNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param entity a {@link java.lang.String} object
	 * @return a {@link java.lang.Double} object
	 */
	public Double extractScore(NodeRef databaseNodeRef, String entity) {
		LCAData data = extractData(databaseNodeRef).get(entity);
		return data.getScore();
	}

	/**
	 * <p>getMethod.</p>
	 *
	 * @param databaseNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @return a {@link java.lang.String} object
	 */
	public String getMethod(NodeRef databaseNodeRef) {
		LCADatabasePlugin plugin = getPlugin(databaseNodeRef);
		return plugin.getMethod();
	}

}
