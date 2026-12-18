package fr.becpg.repo.search;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.alfresco.repo.dictionary.IndexTokenisationMode;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.system.SystemConfigurationService;
import fr.becpg.repo.system.TypeConfigurationResolver;

/**
 * Unit tests of {@link SearchTemplateResolver}: one setting per type for the suggestions and the search page.
 */
public class SearchTemplateResolverTest {

	private static final QName PRODUCT = QName.createQName(BeCPGModel.BECPG_URI, "product");
	private static final QName ERP_CODE = QName.createQName(BeCPGModel.BECPG_URI, "erpCode");
	private static final QName LEGAL_NAME = QName.createQName(BeCPGModel.BECPG_URI, "legalName");

	@Mock
	private TypeConfigurationResolver typeConfigurationResolver;
	@Mock
	private SystemConfigurationService systemConfigurationService;
	@Mock
	private DictionaryService dictionaryService;
	@Mock
	private NamespaceService namespaceService;

	@InjectMocks
	private SearchTemplateResolver resolver;

	private AutoCloseable mocks;

	@Before
	public void setUp() {
		mocks = MockitoAnnotations.openMocks(this);
		when(namespaceService.getNamespaceURI(BeCPGModel.BECPG_PREFIX)).thenReturn(BeCPGModel.BECPG_URI);
		when(systemConfigurationService.confValue(SearchTemplateResolver.DEFAULT_SEARCH_TEMPLATE_KEY)).thenReturn("%(cm:name bcpg:erpCode TEXT)");
		when(typeConfigurationResolver.resolve(SearchTemplateResolver.SEARCH_TEMPLATE_PREFIX, PRODUCT))
				.thenReturn(Optional.of("%(cm:name bcpg:eanCode)"));
		when(typeConfigurationResolver.resolve(SearchTemplateResolver.LEGACY_AUTOCOMPLETE_PREFIX, PRODUCT)).thenReturn(Optional.empty());
	}

	@After
	public void tearDown() throws Exception {
		mocks.close();
	}

	@Test
	public void searchPageSearchesTheDefaultFieldsThenTheFieldsOfTheType() {
		assertEquals("%(cm:name bcpg:erpCode TEXT bcpg:eanCode)", resolver.searchPageTemplate(PRODUCT));
		assertEquals("%(cm:name bcpg:erpCode TEXT)", resolver.searchPageTemplate(null));
	}

	@Test
	public void formerAutocompleteKeyIsStillRead() {
		QName geoOrigin = QName.createQName(BeCPGModel.BECPG_URI, "geoOrigin");
		when(typeConfigurationResolver.resolve(SearchTemplateResolver.SEARCH_TEMPLATE_PREFIX, geoOrigin)).thenReturn(Optional.empty());
		when(typeConfigurationResolver.resolve(SearchTemplateResolver.LEGACY_AUTOCOMPLETE_PREFIX, geoOrigin)).thenReturn(Optional.of("%(bcpg:charactName)"));

		assertEquals(Optional.of("%(bcpg:charactName)"), resolver.templateOf(geoOrigin));
	}

	@Test
	public void codeFieldsAreTheUntokenisedProperties() {
		PropertyDefinition erpCodeDef = propertyIndexed(IndexTokenisationMode.FALSE);
		PropertyDefinition legalNameDef = propertyIndexed(IndexTokenisationMode.BOTH);
		when(dictionaryService.getProperty(ERP_CODE)).thenReturn(erpCodeDef);
		when(dictionaryService.getProperty(LEGAL_NAME)).thenReturn(legalNameDef);

		assertEquals(List.of("bcpg:erpCode"), resolver.codeFields("%(bcpg:legalName bcpg:erpCode TEXT bcpg:unknown)"));
	}

	private static PropertyDefinition propertyIndexed(IndexTokenisationMode mode) {
		PropertyDefinition propertyDef = mock(PropertyDefinition.class);
		when(propertyDef.getIndexTokenisationMode()).thenReturn(mode);
		return propertyDef;
	}
}
