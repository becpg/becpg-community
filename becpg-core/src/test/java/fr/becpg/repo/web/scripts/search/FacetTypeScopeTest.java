package fr.becpg.repo.web.scripts.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.repo.search.impl.solr.facet.SolrFacetProperties;
import org.alfresco.repo.search.impl.solr.facet.SolrFacetProperties.CustomProperties;
import org.alfresco.service.namespace.NamespaceException;
import org.alfresco.service.namespace.NamespacePrefixResolver;
import org.alfresco.service.namespace.QName;
import org.junit.Test;

/**
 * Unit tests of the type scope {@link FacetTypeScope} gives to the Search Manager filters.
 */
public class FacetTypeScopeTest {

	private static final String BCPG_PREFIX = "bcpg";
	private static final String BCPG = "http://www.bcpg.fr/model/becpg/1.0";
	private static final QName PRODUCT = QName.createQName(BCPG, "product");
	private static final QName RAW_MATERIAL = QName.createQName(BCPG, "rawMaterial");
	private static final QName FINISHED_PRODUCT = QName.createQName(BCPG, "finishedProduct");
	private static final QName CLIENT = QName.createQName(BCPG, "client");
	private static final QName STATE = QName.createQName(BCPG, "productState");
	private static final Map<QName, QName> PARENTS = Map.of(RAW_MATERIAL, PRODUCT, FINISHED_PRODUCT, PRODUCT);

	private final FacetTypeScope scope = new FacetTypeScope(new BecpgPrefixResolver(), FacetTypeScopeTest::isSubClass);

	private static boolean isSubClass(QName type, QName ofType) {
		return type.equals(ofType) || ofType.equals(PARENTS.get(type));
	}

	private static SolrFacetProperties filter(String filterId, Serializable types) {
		SolrFacetProperties.Builder builder = new SolrFacetProperties.Builder().filterID(filterId).facetQName(STATE).isEnabled(true);
		if (types != null) {
			builder.customProperties(Set.of(new CustomProperties(FacetTypeScope.TYPES_PROPERTY_QNAME, types)));
		}
		return builder.build();
	}

	@Test
	public void aFilterOfASuperTypeServesItsSubtypes() {
		SolrFacetProperties products = filter("filter_family", new ArrayList<>(List.of("bcpg:product")));

		assertEquals(List.of(products), scope.select(List.of(products), RAW_MATERIAL));
	}

	@Test
	public void aFilterOfOtherTypesIsLeftOut() {
		SolrFacetProperties clients = filter("filter_client_state", "bcpg:client");

		assertTrue(scope.select(List.of(clients), RAW_MATERIAL).isEmpty());
	}

	@Test
	public void theTypedFiltersComeBeforeThoseOfEveryTypeInTheSearchManagerOrder() {
		SolrFacetProperties creator = filter("filter_creator", null);
		SolrFacetProperties family = filter("filter_family", new ArrayList<>(List.of("bcpg:rawMaterial", "bcpg:client")));
		SolrFacetProperties state = filter("filter_state", "bcpg:product");

		assertEquals(List.of(family, state, creator), scope.select(List.of(creator, family, state), RAW_MATERIAL));
	}

	@Test
	public void aSearchAcrossTypesKeepsTheFiltersOfEveryTypeOnly() {
		SolrFacetProperties creator = filter("filter_creator", null);
		SolrFacetProperties state = filter("filter_state", "bcpg:product");

		assertEquals(List.of(creator), scope.select(List.of(creator, state), null));
	}

	@Test
	public void anEmptyTypeListServesEveryType() {
		SolrFacetProperties emptied = filter("filter_state", new ArrayList<>());

		assertEquals(List.of(emptied), scope.select(List.of(emptied), CLIENT));
	}

	@Test
	public void aCommaSeparatedTextListsSeveralTypes() {
		assertEquals(List.of(FINISHED_PRODUCT, CLIENT), scope.typesOf(filter("filter_state", "bcpg:finishedProduct, bcpg:client")));
	}

	@Test
	public void aFullTypeNameIsRead() {
		assertEquals(List.of(CLIENT), scope.typesOf(filter("filter_state", CLIENT.toString())));
	}

	@Test
	public void aTypeOfAnUnknownPrefixIsLeftOut() {
		SolrFacetProperties projects = filter("filter_project_state", "pjt:project");

		assertTrue(scope.typesOf(projects).isEmpty());
		assertTrue(scope.select(List.of(projects), RAW_MATERIAL).isEmpty());
	}

	/**
	 * Knows the bcpg prefix only, as an instance without the project module knows no pjt prefix.
	 */
	private static class BecpgPrefixResolver implements NamespacePrefixResolver {

		@Override
		public String getNamespaceURI(String prefix) {
			if (BCPG_PREFIX.equals(prefix)) {
				return BCPG;
			}
			throw new NamespaceException("Unknown prefix " + prefix);
		}

		@Override
		public Collection<String> getPrefixes(String namespaceURI) {
			return BCPG.equals(namespaceURI) ? List.of(BCPG_PREFIX) : List.of();
		}

		@Override
		public Collection<String> getPrefixes() {
			return List.of(BCPG_PREFIX);
		}

		@Override
		public Collection<String> getURIs() {
			return List.of(BCPG);
		}
	}
}
