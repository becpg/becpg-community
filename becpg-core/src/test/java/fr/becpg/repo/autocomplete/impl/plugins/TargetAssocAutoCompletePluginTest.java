package fr.becpg.repo.autocomplete.impl.plugins;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.Serializable;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.extensions.surf.util.I18NUtil;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.autocomplete.AutoCompleteService;
import fr.becpg.repo.entity.EntityDictionaryService;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.search.SearchTemplateResolver;

/**
 * Unit tests of the search template a target type gets from the system configuration, of the relevance order of
 * the suggestions (#37670), and of the read check on the targets of an association (#39452).
 */
public class TargetAssocAutoCompletePluginTest {

	private static final QName GEO_ORIGIN_TYPE = QName.createQName(BeCPGModel.BECPG_URI, "geoOrigin");

	private static final String GEO_ORIGIN_TEMPLATE = "%(bcpg:charactName bcpg:geoOriginISOCode)";

	private static final String DEFAULT_TEMPLATE = "%(bcpg:charactName bcpg:erpCode bcpg:legalName)";

	@Mock
	private NamespaceService namespaceService;

	private static final QName INGREDIENT_TYPE = QName.createQName(BeCPGModel.BECPG_URI, "ing");

	private static final NodeRef TAP_WATER = new NodeRef("workspace://SpacesStore/tap-water");

	private static final NodeRef WATER = new NodeRef("workspace://SpacesStore/water");

	@Mock
	private SearchTemplateResolver searchTemplateResolver;

	@Mock
	private NodeService nodeService;

	@Mock
	private EntityDictionaryService entityDictionaryService;

	@Mock
	private AssociationService associationService;

	@Mock
	private PermissionService permissionService;

	private static final String CONTACT_ASSOC = "bcpg:contacts";

	private static final QName CONTACT_ASSOC_QNAME = QName.createQName(BeCPGModel.BECPG_URI, "contacts");

	private static final NodeRef ENTITY = new NodeRef("workspace://SpacesStore/entity");

	private static final NodeRef PARENT = new NodeRef("workspace://SpacesStore/parent");

	private static final NodeRef READABLE_CONTACT = new NodeRef("workspace://SpacesStore/readable-contact");

	private static final NodeRef HIDDEN_CONTACT = new NodeRef("workspace://SpacesStore/hidden-contact");

	@InjectMocks
	private TargetAssocAutoCompletePlugin plugin;

	private AutoCloseable mocks;

	@Before
	public void setUp() {
		mocks = MockitoAnnotations.openMocks(this);
		when(namespaceService.getPrefixes(BeCPGModel.BECPG_URI)).thenReturn(List.of(BeCPGModel.BECPG_PREFIX));
		when(namespaceService.getNamespaceURI(BeCPGModel.BECPG_PREFIX)).thenReturn(BeCPGModel.BECPG_URI);
		when(permissionService.hasReadPermission(any(NodeRef.class))).thenReturn(AccessStatus.ALLOWED);
	}

	@After
	public void tearDown() throws Exception {
		mocks.close();
	}

	@Test
	public void testConfiguredTemplateReplacesDefault() {
		when(searchTemplateResolver.templateOf(GEO_ORIGIN_TYPE)).thenReturn(Optional.of(GEO_ORIGIN_TEMPLATE));

		assertEquals(GEO_ORIGIN_TEMPLATE, plugin.resolveTypeSearchTemplate(GEO_ORIGIN_TYPE, DEFAULT_TEMPLATE));
	}

	@Test
	public void testDefaultTemplateKeptWithoutConfiguration() {
		when(searchTemplateResolver.templateOf(GEO_ORIGIN_TYPE)).thenReturn(Optional.empty());

		assertEquals(DEFAULT_TEMPLATE, plugin.resolveTypeSearchTemplate(GEO_ORIGIN_TYPE, DEFAULT_TEMPLATE));
	}

	@Test
	public void testCharacteristicsRankedOnTheirNameNotOnTheirNodeName() {
		when(entityDictionaryService.isSubClass(INGREDIENT_TYPE, BeCPGModel.TYPE_CHARACT)).thenReturn(true);
		when(nodeService.getProperty(TAP_WATER, BeCPGModel.PROP_CHARACT_NAME)).thenReturn("Eau du r\u00e9seau");
		when(nodeService.getProperty(WATER, BeCPGModel.PROP_CHARACT_NAME)).thenReturn("Eau");
		when(nodeService.getProperty(WATER, ContentModel.PROP_NAME)).thenReturn("Eau du r\u00e9seau");

		assertEquals(List.of(WATER, TAP_WATER), sortByRelevance(INGREDIENT_TYPE, List.of(TAP_WATER, WATER)));
	}

	@Test
	public void testCharacteristicsReadTheirNameOnly() {
		when(entityDictionaryService.isSubClass(INGREDIENT_TYPE, BeCPGModel.TYPE_CHARACT)).thenReturn(true);

		assertEquals(List.of(BeCPGModel.PROP_CHARACT_NAME), plugin.resolveLabelProperties(INGREDIENT_TYPE));
	}

	@Test
	public void testNodeNameRanksNodesWithoutCharacteristicName() {
		when(nodeService.getProperty(TAP_WATER, ContentModel.PROP_NAME)).thenReturn("Eau du r\u00e9seau");
		when(nodeService.getProperty(WATER, ContentModel.PROP_NAME)).thenReturn("Eau");

		assertEquals(List.of(WATER, TAP_WATER), sortByRelevance(BeCPGModel.TYPE_ENTITY_V2, List.of(TAP_WATER, WATER)));
	}

	@Test
	public void testMultilingualNameRankedInContentLocale() {
		when(entityDictionaryService.isSubClass(BeCPGModel.TYPE_LIST_VALUE, BeCPGModel.TYPE_LIST_VALUE)).thenReturn(true);
		Locale previousLocale = I18NUtil.getContentLocale();
		I18NUtil.setContentLocale(Locale.FRENCH);
		try {
			when(nodeService.getProperty(TAP_WATER, BeCPGModel.PROP_LV_VALUE)).thenReturn(new MLText(Locale.FRENCH, "Eau du r\u00e9seau"));
			when(nodeService.getProperty(WATER, BeCPGModel.PROP_LV_VALUE)).thenReturn(new MLText(Locale.FRENCH, "Eau"));

			assertEquals(List.of(WATER, TAP_WATER), sortByRelevance(BeCPGModel.TYPE_LIST_VALUE, List.of(TAP_WATER, WATER)));
		} finally {
			I18NUtil.setContentLocale(previousLocale);
		}
	}

	@Test
	public void testPeopleAreNotRanked() {
		when(entityDictionaryService.isSubClass(ContentModel.TYPE_PERSON, ContentModel.TYPE_PERSON)).thenReturn(true);

		assertTrue(plugin.resolveLabelProperties(ContentModel.TYPE_PERSON).isEmpty());
	}

	@Test
	public void testUnreadableSourceListsNoTarget() {
		when(permissionService.hasReadPermission(PARENT)).thenReturn(AccessStatus.DENIED);

		assertTrue(plugin.getByAssoc(CONTACT_ASSOC, propsWithParent()).isEmpty());
		verify(associationService, never()).getTargetAssocs(any(NodeRef.class), any(QName.class));
	}

	@Test
	public void testUnreadableTargetsAreLeftOut() {
		when(associationService.getTargetAssocs(PARENT, CONTACT_ASSOC_QNAME)).thenReturn(List.of(HIDDEN_CONTACT, READABLE_CONTACT));
		when(permissionService.hasReadPermission(HIDDEN_CONTACT)).thenReturn(AccessStatus.DENIED);

		assertEquals(List.of(READABLE_CONTACT), plugin.getByAssoc(CONTACT_ASSOC, propsWithParent()));
	}

	@Test
	public void testCurrentEntityIsTheSourceWithoutParent() {
		Map<String, Serializable> props = new HashMap<>();
		props.put(AutoCompleteService.PROP_NODEREF, ENTITY.toString());
		when(associationService.getTargetAssocs(ENTITY, CONTACT_ASSOC_QNAME)).thenReturn(List.of(READABLE_CONTACT));

		assertEquals(List.of(READABLE_CONTACT), plugin.getByAssoc(CONTACT_ASSOC, props));
	}

	@Test
	public void testNoSourceListsNoTarget() {
		assertTrue(plugin.getByAssoc(CONTACT_ASSOC, new HashMap<>()).isEmpty());
	}

	@Test
	public void testDeletedSuggestionsComeAfterTheActiveOnes() {
		when(nodeService.getProperty(TAP_WATER, BeCPGModel.PROP_IS_DELETED)).thenReturn(true);
		when(nodeService.getProperty(WATER, BeCPGModel.PROP_IS_DELETED)).thenReturn(false);

		assertEquals(List.of(WATER, READABLE_CONTACT, TAP_WATER), plugin.activeFirst(List.of(TAP_WATER, WATER, READABLE_CONTACT)));
	}

	private Map<String, Serializable> propsWithParent() {
		Map<String, Serializable> props = new HashMap<>();
		props.put(AutoCompleteService.PROP_NODEREF, ENTITY.toString());
		props.put(AutoCompleteService.PROP_PARENT, PARENT.toString());
		return props;
	}

	private List<NodeRef> sortByRelevance(QName type, List<NodeRef> suggestions) {
		return plugin.sortByRelevance("eau", plugin.resolveLabelProperties(type), suggestions);
	}
}
