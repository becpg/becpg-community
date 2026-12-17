package fr.becpg.repo.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.alfresco.repo.search.impl.solr.facet.SolrFacetConfig;
import org.alfresco.repo.search.impl.solr.facet.SolrFacetProperties;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.junit.BeforeClass;
import org.junit.Test;

import fr.becpg.repo.web.scripts.search.FacetTypeScope;

/**
 * Unit tests of the default Search Manager filters beCPG PLM ships in {@code solr-facets-config.properties}, read by
 * the Alfresco parser as the repository reads them.
 */
public class PlmDefaultSearchFiltersTest {

	private static final String DEFAULT_FILTERS = "/alfresco/module/becpg-plm-core/solr-facets-config.properties";
	private static final String INHERITANCE = "default,custom";
	private static final Map<String, String> NAMESPACES = Map.of("bcpg", "http://www.bcpg.fr/model/becpg/1.0", "qa",
			"http://www.bcpg.fr/model/quality/1.0", "cm", NamespaceService.CONTENT_MODEL_1_0_URI);

	private static NamespaceService namespaceService;
	private static Map<String, SolrFacetProperties> filters;

	@BeforeClass
	public static void readDefaultFilters() throws IOException {
		namespaceService = mock(NamespaceService.class);
		when(namespaceService.getNamespaceURI(anyString())).thenAnswer(invocation -> NAMESPACES.get(invocation.getArgument(0, String.class)));
		Properties properties = new Properties();
		try (InputStream in = PlmDefaultSearchFiltersTest.class.getResourceAsStream(DEFAULT_FILTERS)) {
			properties.load(in);
		}
		BootstrappedFacetConfig config = new BootstrappedFacetConfig(properties);
		config.setNamespaceService(namespaceService);
		config.bootstrap();
		filters = config.getDefaultFacets();
	}

	private static SolrFacetProperties filterOn(String field) {
		QName fieldQName = QName.createQName(field, namespaceService);
		for (SolrFacetProperties filter : filters.values()) {
			if (fieldQName.equals(filter.getFacetQName())) {
				return filter;
			}
		}
		throw new AssertionError("No default filter on " + field);
	}

	private static List<QName> typesOf(String field) {
		return new FacetTypeScope(namespaceService, QName::equals).typesOf(filterOn(field));
	}

	@Test
	public void everyFilterIsAnEnabledDefaultFilter() {
		assertEquals(9, filters.size());
		for (SolrFacetProperties filter : filters.values()) {
			assertTrue(filter.getFilterID(), filter.isDefault() && Boolean.TRUE.equals(filter.isEnabled()));
		}
	}

	@Test
	public void theFilterIdsOrderTheFiltersAsTheProductSearchShowsThem() {
		List<String> productFilters = List.of(filterOn("bcpg:productHierarchy1").getFilterID(), filterOn("bcpg:productHierarchy2").getFilterID(),
				filterOn("bcpg:productState").getFilterID(), filterOn("bcpg:nutrientProfilingClass").getFilterID(),
				filterOn("bcpg:clients").getFilterID(), filterOn("bcpg:suppliers").getFilterID());
		List<String> sorted = new ArrayList<>(productFilters);
		sorted.sort(String::compareTo);

		assertEquals(sorted, productFilters);
	}

	@Test
	public void theFamilyServesEveryProductType() {
		assertEquals(List.of(QName.createQName("bcpg:product", namespaceService)), typesOf("bcpg:productHierarchy1"));
	}

	@Test
	public void theSuppliersServeRawMaterialsAndPackaging() {
		assertEquals(3, typesOf("bcpg:suppliers").size());
	}

	@Test
	public void aFilterOfASingleTypeKeepsItsType() {
		assertEquals(List.of(QName.createQName("qa:nc", namespaceService)), typesOf("qa:ncState"));
	}

	@Test
	public void theTitlesAreMessageKeys() {
		assertEquals("becpg.search.facet.family", filterOn("bcpg:productHierarchy1").getDisplayName());
	}

	/**
	 * Runs the bootstrap of the Alfresco facet configuration, which parses the properties.
	 */
	private static class BootstrappedFacetConfig extends SolrFacetConfig {

		BootstrappedFacetConfig(Properties properties) {
			super(properties, INHERITANCE);
		}

		void bootstrap() {
			onBootstrap(null);
		}
	}
}
