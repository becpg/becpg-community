package fr.becpg.repo.autocomplete.impl.extractors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.QName;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.system.TypeConfigurationResolver;

/**
 * Unit tests of the state a suggestion shows when it is deleted.
 */
public class SuggestionDetailsReaderTest {

	private static final NodeRef ORIGIN = new NodeRef("workspace://SpacesStore/origin");
	private static final QName GEO_ORIGIN = QName.createQName(BeCPGModel.BECPG_URI, "geoOrigin");
	private static final String DELETED_TITLE = "Supprimé";

	@Mock
	private NodeService nodeService;

	@Mock
	private DictionaryService dictionaryService;

	@Mock
	private TypeConfigurationResolver typeConfigurationResolver;

	@InjectMocks
	private SuggestionDetailsReader reader;

	private AutoCloseable mocks;

	@Before
	public void setUp() {
		mocks = MockitoAnnotations.openMocks(this);
		when(typeConfigurationResolver.resolve(anyString(), any(QName.class))).thenReturn(Optional.empty());
		PropertyDefinition isDeleted = mock(PropertyDefinition.class);
		when(isDeleted.getTitle(dictionaryService)).thenReturn(DELETED_TITLE);
		when(dictionaryService.getProperty(BeCPGModel.PROP_IS_DELETED)).thenReturn(isDeleted);
	}

	@After
	public void tearDown() throws Exception {
		mocks.close();
	}

	@Test
	public void aDeletedSuggestionShowsTheDeletedState() {
		when(nodeService.getProperty(ORIGIN, BeCPGModel.PROP_IS_DELETED)).thenReturn(true);
		Map<String, String> metadatas = new HashMap<>();

		reader.addDetails(ORIGIN, GEO_ORIGIN, metadatas);

		assertEquals(SuggestionDetailsReader.DELETED_STATE, metadatas.get(SuggestionDetailsReader.STATE_KEY));
		assertEquals(DELETED_TITLE, metadatas.get(SuggestionDetailsReader.STATE_LABEL_KEY));
	}

	@Test
	public void anActiveSuggestionShowsNoState() {
		when(nodeService.getProperty(ORIGIN, BeCPGModel.PROP_IS_DELETED)).thenReturn(false);
		Map<String, String> metadatas = new HashMap<>();

		reader.addDetails(ORIGIN, GEO_ORIGIN, metadatas);

		assertFalse(metadatas.containsKey(SuggestionDetailsReader.STATE_KEY));
	}
}
