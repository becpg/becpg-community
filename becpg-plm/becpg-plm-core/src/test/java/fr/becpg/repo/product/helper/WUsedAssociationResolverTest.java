package fr.becpg.repo.product.helper;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.ClassDefinition;
import org.alfresco.service.cmr.repository.NodeService;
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
import fr.becpg.repo.repository.RepositoryEntity;
import fr.becpg.repo.repository.RepositoryEntityDefReader;

/**
 * Checks which associations a change order can propagate its where used through: only the default pivot associations
 * of the lists a change order knows how to update, composition, packaging and process (#33403).
 */
public class WUsedAssociationResolverTest {

	private static final QName CUSTOM_COMPO_LIST = QName.createQName(BeCPGModel.BECPG_URI, "customCompoList");

	private static final QName CUSTOM_COMPO_LIST_PRODUCT = QName.createQName(BeCPGModel.BECPG_URI, "customCompoListProduct");

	private static final QName UNKNOWN_ASSOC = QName.createQName(BeCPGModel.BECPG_URI, "unknownAssoc");

	@Mock
	private NodeService nodeService;

	@Mock
	private EntityDictionaryService entityDictionaryService;

	@Mock
	private RepositoryEntityDefReader<RepositoryEntity> repositoryEntityDefReader;

	private final List<QName> defaultPivotAssocs = new ArrayList<>();

	private WUsedAssociationResolver resolver;

	private AutoCloseable mocks;

	@Before
	public void setUp() {
		mocks = MockitoAnnotations.openMocks(this);
		when(repositoryEntityDefReader.getDefaultPivotAssocs()).thenReturn(defaultPivotAssocs);
		when(entityDictionaryService.isSubClass(any(), any())).thenAnswer(invocation -> invocation.getArgument(0).equals(invocation.getArgument(1)));
		resolver = new WUsedAssociationResolver(nodeService, entityDictionaryService, repositoryEntityDefReader);
	}

	@After
	public void tearDown() throws Exception {
		mocks.close();
	}

	@Test
	public void pivotAssociationsOfTheUpdatableListsAreEligible() {
		givenPivot(PLMModel.ASSOC_COMPOLIST_PRODUCT, PLMModel.TYPE_COMPOLIST);
		givenPivot(PLMModel.ASSOC_PACKAGINGLIST_PRODUCT, PLMModel.TYPE_PACKAGINGLIST);
		givenPivot(MPMModel.ASSOC_PL_RESOURCE, MPMModel.TYPE_PROCESSLIST);

		assertEquals(List.of(PLMModel.ASSOC_COMPOLIST_PRODUCT, PLMModel.ASSOC_PACKAGINGLIST_PRODUCT, MPMModel.ASSOC_PL_RESOURCE),
				resolver.getEligibleWUsedAssociations());
	}

	@Test
	public void pivotAssociationOfAnotherListIsNotEligible() {
		givenPivot(PLMModel.ASSOC_COMPOLIST_PRODUCT, PLMModel.TYPE_COMPOLIST);
		givenPivot(PLMModel.ASSOC_NUTLIST_NUT, PLMModel.TYPE_NUTLIST);

		assertEquals(List.of(PLMModel.ASSOC_COMPOLIST_PRODUCT), resolver.getEligibleWUsedAssociations());
	}

	@Test
	public void pivotAssociationOfASubTypeOfAnUpdatableListIsEligible() {
		givenPivot(CUSTOM_COMPO_LIST_PRODUCT, CUSTOM_COMPO_LIST);
		when(entityDictionaryService.isSubClass(CUSTOM_COMPO_LIST, PLMModel.TYPE_COMPOLIST)).thenReturn(true);

		assertEquals(List.of(CUSTOM_COMPO_LIST_PRODUCT), resolver.getEligibleWUsedAssociations());
	}

	@Test
	public void pivotAssociationMissingFromTheDictionaryIsIgnored() {
		defaultPivotAssocs.add(UNKNOWN_ASSOC);
		givenPivot(PLMModel.ASSOC_COMPOLIST_PRODUCT, PLMModel.TYPE_COMPOLIST);

		assertEquals(List.of(PLMModel.ASSOC_COMPOLIST_PRODUCT), resolver.getEligibleWUsedAssociations());
	}

	@Test
	public void pivotAssociationDeclaredBySeveralListsIsEligibleOnce() {
		givenPivot(PLMModel.ASSOC_COMPOLIST_PRODUCT, PLMModel.TYPE_COMPOLIST);
		defaultPivotAssocs.add(PLMModel.ASSOC_COMPOLIST_PRODUCT);

		assertEquals(List.of(PLMModel.ASSOC_COMPOLIST_PRODUCT), resolver.getEligibleWUsedAssociations());
	}

	private void givenPivot(QName association, QName listType) {
		ClassDefinition listDefinition = mock(ClassDefinition.class);
		when(listDefinition.getName()).thenReturn(listType);
		AssociationDefinition associationDefinition = mock(AssociationDefinition.class);
		when(associationDefinition.getName()).thenReturn(association);
		when(associationDefinition.getSourceClass()).thenReturn(listDefinition);
		when(entityDictionaryService.getAssociation(association)).thenReturn(associationDefinition);
		defaultPivotAssocs.add(association);
	}
}
