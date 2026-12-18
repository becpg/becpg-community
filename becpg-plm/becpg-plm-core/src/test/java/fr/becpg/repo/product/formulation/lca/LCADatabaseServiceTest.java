package fr.becpg.repo.product.formulation.lca;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.model.Repository;
import org.alfresco.service.cmr.model.FileFolderService;
import org.alfresco.service.cmr.model.FileInfo;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import fr.becpg.repo.cache.BeCPGCacheService;
import fr.becpg.repo.product.data.productList.LCAListDataItem;
import fr.becpg.repo.search.BeCPGQueryBuilder;

/**
 * Unit tests of the lookup of an entry of an LCA database.
 */
public class LCADatabaseServiceTest {

	private static final String METHOD = "Ecobalyse";

	private static final String CLIMATE_CHANGE = "CLIMATE_CHANGE";

	private static final String ENTRY_ID = "38788025-a65e-4edf-a92f-aab0b89b0d61";

	private static final String ENTRY_NAME = "Soft wheat FR";

	private static final NodeRef DATABASE = new NodeRef("workspace://SpacesStore/ecobalyse-database");

	private static final NodeRef OTHER_DATABASE = new NodeRef("workspace://SpacesStore/agribalyse-database");

	private static final NodeRef FOLDER = new NodeRef("workspace://SpacesStore/lca-databases");

	private static final NodeRef CLIMATE_CHANGE_LCA = new NodeRef("workspace://SpacesStore/climate-change");

	private final NodeService nodeService = mock(NodeService.class);

	private final FileFolderService fileFolderService = mock(FileFolderService.class);

	private final LCADatabasePlugin plugin = mock(LCADatabasePlugin.class);

	private final BeCPGCacheService cacheService = mock(BeCPGCacheService.class);

	private final LCADatabaseService service = new LCADatabaseService(nodeService, fileFolderService, mock(Repository.class),
			new LCADatabasePlugin[] { plugin }, cacheService);

	private MockedStatic<BeCPGQueryBuilder> queryBuilderStatic;

	@Before
	public void setUp() {
		when(cacheService.getFromTransactionCache(anyString(), anyString(), any()))
				.thenAnswer(invocation -> ((Supplier<?>) invocation.getArgument(2)).get());

		givenDatabaseFile(DATABASE, "ecobalyse-food.csv");
		givenDatabaseFile(OTHER_DATABASE, "agribalyse.csv");
		when(plugin.acceptDatabaseFilename(any())).thenAnswer(invocation -> ((String) invocation.getArgument(0)).startsWith("ecobalyse"));
		when(plugin.getMethod()).thenReturn(METHOD);
		when(plugin.extractData(DATABASE)).thenReturn(entries());

		BeCPGQueryBuilder queryBuilder = mock(BeCPGQueryBuilder.class, RETURNS_SELF);
		when(queryBuilder.list()).thenReturn(List.of(CLIMATE_CHANGE_LCA));
		when(queryBuilder.selectNodeByPath(any(), any())).thenReturn(FOLDER);
		queryBuilderStatic = mockStatic(BeCPGQueryBuilder.class);
		queryBuilderStatic.when(BeCPGQueryBuilder::createQuery).thenReturn(queryBuilder);
	}

	@After
	public void tearDown() {
		queryBuilderStatic.close();
	}

	@Test
	public void entryIsFoundByIdentifier() {
		List<LCAListDataItem> lcaList = service.findLCAList(DATABASE, List.of("unknown", ENTRY_ID));

		assertEquals(1, lcaList.size());
		assertEquals(CLIMATE_CHANGE_LCA, lcaList.get(0).getLca());
		assertEquals(2.9d, lcaList.get(0).getValue(), 0d);
		assertEquals(METHOD, lcaList.get(0).getMethod());
	}

	@Test
	public void entryIsFoundByNameIgnoringCase() {
		assertEquals(1, service.findLCAList(DATABASE, List.of("soft WHEAT fr")).size());
	}

	@Test
	public void missingEntryGivesAnEmptyList() {
		assertTrue(service.findLCAList(DATABASE, List.of("unknown")).isEmpty());
	}

	@Test
	public void databasesAreFilteredByTheMethodOfTheirPlugin() {
		FileInfo ecobalyse = fileInfo(DATABASE);
		FileInfo agribalyse = fileInfo(OTHER_DATABASE);
		when(fileFolderService.listFiles(FOLDER)).thenReturn(List.of(agribalyse, ecobalyse));

		assertEquals(List.of(DATABASE), service.findDatabases(METHOD));
	}

	private void givenDatabaseFile(NodeRef database, String fileName) {
		when(nodeService.getProperty(database, ContentModel.PROP_NAME)).thenReturn(fileName);
	}

	private FileInfo fileInfo(NodeRef nodeRef) {
		FileInfo fileInfo = mock(FileInfo.class);
		when(fileInfo.getNodeRef()).thenReturn(nodeRef);
		return fileInfo;
	}

	private Map<String, LCAData> entries() {
		Map<String, LCAData> entries = new LinkedHashMap<>();
		entries.put(ENTRY_ID, new LCAData(ENTRY_ID, ENTRY_NAME, 120d).withImpact(CLIMATE_CHANGE, 2.9d));
		return entries;
	}

}
