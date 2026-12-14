package fr.becpg.repo.autocomplete;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.when;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.helper.AttributeExtractorService;
import fr.becpg.repo.product.data.ing.IngItem;
import fr.becpg.repo.product.data.ing.IngTypeItem;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;

/**
 * Unit tests for {@link IngTypeAutoCompletePlugin}.
 */
public class IngTypeAutoCompletePluginTest {

	private static final NodeRef ING_REF = new NodeRef("workspace://SpacesStore/ing-1");
	private static final NodeRef TYPE_ANTIOXIDANT = new NodeRef("workspace://SpacesStore/type-antioxidant");
	private static final NodeRef TYPE_FRAGRANCE = new NodeRef("workspace://SpacesStore/type-fragrance");

	@Mock
	private NodeService nodeService;

	@Mock
	private EntityDictionaryService entityDictionaryService;

	@Mock
	private AlfrescoRepository<RepositoryEntity> alfrescoRepository;

	@Mock
	private AttributeExtractorService attributeExtractorService;

	private IngTypeAutoCompletePlugin plugin;

	private AutoCloseable mocks;

	@Before
	public void setUp() {
		mocks = MockitoAnnotations.openMocks(this);
		plugin = new IngTypeAutoCompletePlugin() {
			{
				this.nodeService = IngTypeAutoCompletePluginTest.this.nodeService;
				this.entityDictionaryService = IngTypeAutoCompletePluginTest.this.entityDictionaryService;
			}

			@Override
			protected AutoCompleteExtractor<NodeRef> getTargetAssocValueExtractor() {
				return values -> {
					List<AutoCompleteEntry> entries = new ArrayList<>();
					for (NodeRef value : values) {
						entries.add(new AutoCompleteEntry(value.toString(), value.getId(), "bcpg:ingTypeItem"));
					}
					return entries;
				};
			}
		};
		plugin.setAlfrescoRepository(alfrescoRepository);
		when(nodeService.exists(ING_REF)).thenReturn(true);
		when(nodeService.getType(ING_REF)).thenReturn(PLMModel.TYPE_ING);
		when(entityDictionaryService.isSubClass(PLMModel.TYPE_ING, PLMModel.TYPE_ING)).thenReturn(true);
		when(nodeService.getProperty(TYPE_ANTIOXIDANT, BeCPGModel.PROP_LV_VALUE)).thenReturn("ANTIOXIDANT");
		when(nodeService.getProperty(TYPE_FRAGRANCE, BeCPGModel.PROP_LV_VALUE)).thenReturn("FRAGRANCE");
		when(attributeExtractorService.extractPropName(TYPE_ANTIOXIDANT)).thenReturn("ANTIOXIDANT");
		when(attributeExtractorService.extractPropName(TYPE_FRAGRANCE)).thenReturn("FRAGRANCE");

		IngTypeItem primary = new IngTypeItem();
		primary.setNodeRef(TYPE_ANTIOXIDANT);
		IngItem ingItem = new IngItem();
		ingItem.setNodeRef(ING_REF);
		ingItem.setIngType(primary);
		ingItem.setIngTypes(List.of(TYPE_ANTIOXIDANT, TYPE_FRAGRANCE));
		when(alfrescoRepository.findOne(ING_REF)).thenReturn(ingItem);
	}

	@After
	public void tearDown() throws Exception {
		mocks.close();
	}

	@Test
	public void wildcardQueryReturnsAllAllowedTypesOfParentIngredient() {
		Map<String, Serializable> props = new HashMap<>();
		props.put(AutoCompleteService.PROP_PARENT, ING_REF.toString());

		AutoCompletePage page = plugin.suggest("ingType", "*", 1, 10, props);

		assertEquals(2, page.getResults().size());
		assertEquals(TYPE_ANTIOXIDANT.toString(), page.getResults().get(0).getValue());
		assertEquals(TYPE_FRAGRANCE.toString(), page.getResults().get(1).getValue());
	}

	@Test
	public void queryFiltersAllowedTypesOfParentIngredient() {
		Map<String, Serializable> props = new HashMap<>();
		props.put(AutoCompleteService.PROP_PARENT, ING_REF.toString());

		AutoCompletePage page = plugin.suggest("ingType", "frag", 1, 10, props);

		assertEquals(1, page.getResults().size());
		assertEquals(TYPE_FRAGRANCE.toString(), page.getResults().get(0).getValue());
	}

}
