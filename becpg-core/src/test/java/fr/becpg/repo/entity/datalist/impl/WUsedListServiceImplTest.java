package fr.becpg.repo.entity.datalist.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.namespace.QName;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.entity.datalist.WUsedListService.WUsedOperator;
import fr.becpg.repo.entity.datalist.data.MultiLevelListData;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.helper.impl.EntitySourceAssoc;

/**
 * Checks the where used calculation through several associations: every association is followed at every level, so
 * a product found through one list at a level is searched through the other lists at the next level (#33403).
 */
public class WUsedListServiceImplTest {

	private static final QName PROCESS_ASSOC = QName.createQName(BeCPGModel.BECPG_URI, "processListResource");

	private static final QName COMPO_ASSOC = QName.createQName(BeCPGModel.BECPG_URI, "compoListProduct");

	private static final QName PACKAGING_ASSOC = QName.createQName(BeCPGModel.BECPG_URI, "packagingListProduct");

	private static final int NO_DEPTH_LIMIT = -1;

	private static final NodeRef RESOURCE = new NodeRef("workspace://SpacesStore/resource");

	private static final NodeRef PRODUCT_USING_RESOURCE = new NodeRef("workspace://SpacesStore/product-using-resource");

	private static final NodeRef PRODUCT_USING_PRODUCT = new NodeRef("workspace://SpacesStore/product-using-product");

	private static final NodeRef PROCESS_LINE = new NodeRef("workspace://SpacesStore/process-line");

	private static final NodeRef COMPO_LINE = new NodeRef("workspace://SpacesStore/compo-line");

	private static final NodeRef PACKAGING_LINE = new NodeRef("workspace://SpacesStore/packaging-line");

	@Mock
	private AssociationService associationService;

	@Mock
	private PermissionService permissionService;

	@Mock
	private NodeService nodeService;

	@InjectMocks
	private WUsedListServiceImpl wUsedListService;

	private AutoCloseable mocks;

	@Before
	public void setUp() {
		mocks = MockitoAnnotations.openMocks(this);
		when(nodeService.exists(any(NodeRef.class))).thenReturn(true);
		when(permissionService.hasReadPermission(any(NodeRef.class))).thenReturn(AccessStatus.ALLOWED);
	}

	@After
	public void tearDown() throws Exception {
		mocks.close();
	}

	@Test
	public void productUsedInAnotherListIsFoundAtTheNextLevel() {
		givenUse(RESOURCE, PROCESS_ASSOC, PROCESS_LINE, PRODUCT_USING_RESOURCE);
		givenUse(PRODUCT_USING_RESOURCE, COMPO_ASSOC, COMPO_LINE, PRODUCT_USING_PRODUCT);

		MultiLevelListData wUsed = wUsedListService.getWUsedEntity(List.of(RESOURCE), WUsedOperator.AND, null,
				List.of(PROCESS_ASSOC, COMPO_ASSOC), NO_DEPTH_LIMIT);

		MultiLevelListData secondLevel = levelOf(levelOf(wUsed, PROCESS_LINE), COMPO_LINE);
		assertEquals(PRODUCT_USING_PRODUCT, secondLevel.getEntityNodeRef());
	}

	@Test
	public void listNotSelectedIsNotFollowed() {
		givenUse(RESOURCE, PROCESS_ASSOC, PROCESS_LINE, PRODUCT_USING_RESOURCE);
		givenUse(PRODUCT_USING_RESOURCE, COMPO_ASSOC, COMPO_LINE, PRODUCT_USING_PRODUCT);

		MultiLevelListData wUsed = wUsedListService.getWUsedEntity(List.of(RESOURCE), WUsedOperator.AND, null, List.of(PROCESS_ASSOC),
				NO_DEPTH_LIMIT);

		MultiLevelListData firstLevel = levelOf(wUsed, PROCESS_LINE);
		assertEquals(PRODUCT_USING_RESOURCE, firstLevel.getEntityNodeRef());
		assertTrue(firstLevel.getTree().isEmpty());
	}

	@Test
	public void linesFoundThroughEachListAreKeptAtTheSameLevel() {
		givenUse(RESOURCE, COMPO_ASSOC, COMPO_LINE, PRODUCT_USING_RESOURCE);
		givenUse(RESOURCE, PACKAGING_ASSOC, PACKAGING_LINE, PRODUCT_USING_PRODUCT);

		MultiLevelListData wUsed = wUsedListService.getWUsedEntity(List.of(RESOURCE), WUsedOperator.AND, null,
				List.of(COMPO_ASSOC, PACKAGING_ASSOC), NO_DEPTH_LIMIT);

		assertEquals(Set.of(COMPO_LINE, PACKAGING_LINE), wUsed.getTree().keySet());
	}

	private static MultiLevelListData levelOf(MultiLevelListData parent, NodeRef line) {
		MultiLevelListData level = parent.getTree().get(line);
		assertNotNull("Where used line not found: " + line, level);
		return level;
	}

	private void givenUse(NodeRef usedEntity, QName association, NodeRef line, NodeRef usingEntity) {
		when(associationService.getEntitySourceAssocs(eq(List.of(usedEntity)), eq(association), any(), anyBoolean(), any(), any()))
				.thenReturn(List.of(new EntitySourceAssoc(usingEntity, line, usedEntity)));
	}
}
