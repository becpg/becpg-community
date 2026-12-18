package fr.becpg.repo.system;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.alfresco.service.cmr.dictionary.ClassDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.BeCPGModel;

/**
 * Unit tests of {@link TypeConfigurationResolver}: a setting of a type is inherited by its sub-types.
 */
public class TypeConfigurationResolverTest {

	private static final String PREFIX = "beCPG.searchTemplate.";
	private static final QName PRODUCT = QName.createQName(BeCPGModel.BECPG_URI, "product");
	private static final QName RAW_MATERIAL = QName.createQName(BeCPGModel.BECPG_URI, "rawMaterial");
	private static final String PRODUCT_TEMPLATE = "%(cm:name bcpg:erpCode)";

	@Mock
	private SystemConfigurationService systemConfigurationService;
	@Mock
	private DictionaryService dictionaryService;
	@Mock
	private NamespaceService namespaceService;

	@InjectMocks
	private TypeConfigurationResolver resolver;

	private AutoCloseable mocks;

	@Before
	public void setUp() {
		mocks = MockitoAnnotations.openMocks(this);
		when(namespaceService.getPrefixes(BeCPGModel.BECPG_URI)).thenReturn(List.of(BeCPGModel.BECPG_PREFIX));
		ClassDefinition rawMaterialDef = mock(ClassDefinition.class);
		when(rawMaterialDef.getParentName()).thenReturn(PRODUCT);
		when(dictionaryService.getClass(RAW_MATERIAL)).thenReturn(rawMaterialDef);
		when(dictionaryService.getClass(PRODUCT)).thenReturn(mock(ClassDefinition.class));
	}

	@After
	public void tearDown() throws Exception {
		mocks.close();
	}

	@Test
	public void keyIsThePrefixedTypeWithAnUnderscore() {
		assertEquals("beCPG.searchTemplate.bcpg_rawMaterial", resolver.keyOf(PREFIX, RAW_MATERIAL));
	}

	@Test
	public void subTypeInheritsTheSettingOfItsParent() {
		when(systemConfigurationService.confValue("beCPG.searchTemplate.bcpg_product")).thenReturn(PRODUCT_TEMPLATE);

		assertEquals(Optional.of(PRODUCT_TEMPLATE), resolver.resolve(PREFIX, RAW_MATERIAL));
	}

	@Test
	public void ownSettingWinsOverTheParentOne() {
		when(systemConfigurationService.confValue("beCPG.searchTemplate.bcpg_product")).thenReturn(PRODUCT_TEMPLATE);
		when(systemConfigurationService.confValue("beCPG.searchTemplate.bcpg_rawMaterial")).thenReturn(" %(cm:name) ");

		assertEquals(Optional.of("%(cm:name)"), resolver.resolve(PREFIX, RAW_MATERIAL));
	}

	@Test
	public void blankSettingIsNoSetting() {
		when(systemConfigurationService.confValue("beCPG.searchTemplate.bcpg_rawMaterial")).thenReturn("  ");

		assertEquals(Optional.empty(), resolver.resolve(PREFIX, RAW_MATERIAL));
	}
}
