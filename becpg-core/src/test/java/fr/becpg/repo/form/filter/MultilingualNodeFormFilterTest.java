package fr.becpg.repo.form.filter;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Locale;

import org.alfresco.repo.forms.FormData;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.springframework.extensions.surf.util.I18NUtil;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.system.SystemConfigurationRegistry;
import fr.becpg.repo.system.SystemConfigurationService;

/**
 * Unit tests of {@link MultilingualNodeFormFilter}: an edit form posting back, unchanged, the
 * fallback value of another language must not store it in the content locale.
 */
public class MultilingualNodeFormFilterTest {

	private static final String FIELD_NAME = "prop_bcpg_legalName";

	private static final String PREFIXED_PROPERTY = "bcpg:legalName";

	private static final String DISABLED_FIELDS_KEY = "beCPG.multilinguale.disabledMLTextFields";

	private static final String FRENCH_VALUE = "Sucre cristal";

	private static final NodeRef NODE_REF = new NodeRef("workspace://SpacesStore/product");

	private final DictionaryService dictionaryService = mock(DictionaryService.class);

	private final NamespaceService namespaceService = mock(NamespaceService.class);

	private final NodeService mlNodeService = mock(NodeService.class);

	private final SystemConfigurationService systemConfigurationService = mock(SystemConfigurationService.class);

	private final QName propertyQName = QName.createQName(BeCPGModel.BECPG_URI, "legalName");

	private final MultilingualNodeFormFilter filter = new MultilingualNodeFormFilter();

	private MockedStatic<SystemConfigurationRegistry> registry;

	private Locale previousContentLocale;

	@Before
	public void setUp() {
		registry = mockStatic(SystemConfigurationRegistry.class);
		registry.when(SystemConfigurationRegistry::instance).thenReturn(systemConfigurationService);

		when(namespaceService.getNamespaceURI(BeCPGModel.BECPG_PREFIX)).thenReturn(BeCPGModel.BECPG_URI);
		when(namespaceService.getPrefixes(BeCPGModel.BECPG_URI)).thenReturn(List.of(BeCPGModel.BECPG_PREFIX));
		PropertyDefinition propertyDef = mlTextPropertyDefinition();
		when(dictionaryService.getProperty(propertyQName)).thenReturn(propertyDef);
		when(mlNodeService.exists(NODE_REF)).thenReturn(true);

		filter.setDictionaryService(dictionaryService);
		filter.setNamespaceService(namespaceService);
		filter.setMlNodeService(mlNodeService);

		previousContentLocale = I18NUtil.getContentLocale();
		I18NUtil.setContentLocale(Locale.ENGLISH);
	}

	@After
	public void tearDown() {
		I18NUtil.setContentLocale(previousContentLocale);
		registry.close();
	}

	@Test
	public void unchangedFallbackIsNotSaved() {
		storeValue(new MLText(Locale.FRENCH, FRENCH_VALUE));

		assertFalse(submit(FRENCH_VALUE, NODE_REF).hasFieldData(FIELD_NAME));
	}

	@Test
	public void unchangedFallbackWithTextAreaLineBreaksIsNotSaved() {
		storeValue(new MLText(Locale.FRENCH, "Sucre\ncristal"));

		assertFalse(submit("Sucre\r\ncristal ", NODE_REF).hasFieldData(FIELD_NAME));
	}

	@Test
	public void changedValueIsSaved() {
		storeValue(new MLText(Locale.FRENCH, FRENCH_VALUE));

		assertTrue(submit("Crystal sugar", NODE_REF).hasFieldData(FIELD_NAME));
	}

	@Test
	public void valueOfContentLanguageIsSaved() {
		MLText stored = new MLText(Locale.FRENCH, FRENCH_VALUE);
		stored.addValue(Locale.US, "Crystal sugar");
		storeValue(stored);

		assertTrue(submit(FRENCH_VALUE, NODE_REF).hasFieldData(FIELD_NAME));
	}

	@Test
	public void creationIsUntouched() {
		assertTrue(submit(FRENCH_VALUE, null).hasFieldData(FIELD_NAME));
	}

	@Test
	public void disabledMultilingualFieldIsUntouched() {
		storeValue(new MLText(Locale.FRENCH, FRENCH_VALUE));
		when(systemConfigurationService.confValue(DISABLED_FIELDS_KEY)).thenReturn(PREFIXED_PROPERTY);

		assertTrue(submit(FRENCH_VALUE, NODE_REF).hasFieldData(FIELD_NAME));
	}

	@Test
	public void multivaluedMultilingualFieldIsUntouched() {
		storeValue(new MLText(Locale.FRENCH, FRENCH_VALUE));
		when(dictionaryService.getProperty(propertyQName).isMultiValued()).thenReturn(true);

		assertTrue(submit(FRENCH_VALUE, NODE_REF).hasFieldData(FIELD_NAME));
	}

	@Test
	public void plainTextFieldIsUntouched() {
		storeValue(new MLText(Locale.FRENCH, FRENCH_VALUE));
		DataTypeDefinition textType = mock(DataTypeDefinition.class);
		when(textType.getName()).thenReturn(DataTypeDefinition.TEXT);
		when(dictionaryService.getProperty(propertyQName).getDataType()).thenReturn(textType);

		assertTrue(submit(FRENCH_VALUE, NODE_REF).hasFieldData(FIELD_NAME));
	}

	private FormData submit(String value, NodeRef nodeRef) {
		FormData data = new FormData();
		data.addFieldData(FIELD_NAME, value);
		filter.beforePersist(nodeRef, data);
		return data;
	}

	private void storeValue(MLText value) {
		when(mlNodeService.getProperty(NODE_REF, propertyQName)).thenReturn(value);
	}

	private PropertyDefinition mlTextPropertyDefinition() {
		DataTypeDefinition dataType = mock(DataTypeDefinition.class);
		when(dataType.getName()).thenReturn(DataTypeDefinition.MLTEXT);
		PropertyDefinition propertyDef = mock(PropertyDefinition.class);
		when(propertyDef.getName()).thenReturn(propertyQName);
		when(propertyDef.getDataType()).thenReturn(dataType);
		return propertyDef;
	}
}
