package fr.becpg.repo.autocomplete;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.ClassDefinition;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.MPMModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.product.helper.WUsedAssociationResolver;

/**
 * Checks the suggestions of the lists a change order can propagate its where used through (#33403).
 */
public class WUsedAssocsAutoCompletePluginTest {

	private static final String ALL = "*";

	private static final String SOURCE_TYPE = "wUsedAssocs";

	private static final int PAGE_SIZE = 10;

	@Mock
	private WUsedAssociationResolver wUsedAssociationResolver;

	@Mock
	private EntityDictionaryService entityDictionaryService;

	@Mock
	private NamespaceService namespaceService;

	private final List<QName> eligibleAssocs = new ArrayList<>();

	private WUsedAssocsAutoCompletePlugin plugin;

	private AutoCloseable mocks;

	@Before
	public void setUp() {
		mocks = MockitoAnnotations.openMocks(this);
		when(wUsedAssociationResolver.getEligibleWUsedAssociations()).thenReturn(eligibleAssocs);
		when(namespaceService.getPrefixes(BeCPGModel.BECPG_URI)).thenReturn(List.of("bcpg"));
		when(namespaceService.getPrefixes(MPMModel.MPM_URI)).thenReturn(List.of("mpm"));
		plugin = new WUsedAssocsAutoCompletePlugin(wUsedAssociationResolver, entityDictionaryService, namespaceService);
	}

	@After
	public void tearDown() throws Exception {
		mocks.close();
	}

	@Test
	public void eligibleAssociationsAreSuggestedWithTheTitleOfTheirList() {
		givenEligible(PLMModel.ASSOC_COMPOLIST_PRODUCT, "Composition", "Product");
		givenEligible(MPMModel.ASSOC_PL_RESOURCE, "Process", "Resource");

		List<AutoCompleteEntry> suggestions = suggest(ALL);

		assertEquals(List.of("bcpg:compoListProduct", "mpm:plResource"), suggestions.stream().map(AutoCompleteEntry::getValue).toList());
		assertEquals(List.of("Composition (Product)", "Process (Resource)"), suggestions.stream().map(AutoCompleteEntry::getName).toList());
	}

	@Test
	public void onlyListsMatchingTheQueryAreSuggested() {
		givenEligible(PLMModel.ASSOC_COMPOLIST_PRODUCT, "Composition", "Product");
		givenEligible(PLMModel.ASSOC_PACKAGINGLIST_PRODUCT, "Packaging", "Product");

		List<AutoCompleteEntry> suggestions = suggest("pack");

		assertEquals(List.of("bcpg:packagingListProduct"), suggestions.stream().map(AutoCompleteEntry::getValue).toList());
	}

	private List<AutoCompleteEntry> suggest(String query) {
		return plugin.suggest(SOURCE_TYPE, query, 1, PAGE_SIZE, null).getResults();
	}

	private void givenEligible(QName association, String listTitle, String associationTitle) {
		ClassDefinition listDefinition = mock(ClassDefinition.class);
		when(listDefinition.getTitle(any())).thenReturn(listTitle);
		AssociationDefinition associationDefinition = mock(AssociationDefinition.class);
		when(associationDefinition.getTitle(any())).thenReturn(associationTitle);
		when(associationDefinition.getSourceClass()).thenReturn(listDefinition);
		when(entityDictionaryService.getAssociation(association)).thenReturn(associationDefinition);
		eligibleAssocs.add(association);
	}
}
