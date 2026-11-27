package fr.becpg.repo.activity.policy;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.LinkedHashSet;
import java.util.Set;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.policy.BehaviourFilter;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.QName;
import org.alfresco.util.transaction.TransactionSupportUtil;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.activity.EntityActivityService;
import fr.becpg.repo.activity.data.ActivityEvent;
import fr.becpg.repo.activity.data.ActivityType;
import fr.becpg.repo.entity.EntityDictionaryService;

/**
 * Unit tests of the activities {@link EntityActivityPolicy} posts before commit for the list items
 * of an entity.
 */
public class EntityActivityPolicyTest {

	private static final QName TYPE_PRODUCT = QName.createQName(BeCPGModel.BECPG_URI, "finishedProduct");

	private static final QName TYPE_NUT_LIST = QName.createQName(BeCPGModel.BECPG_URI, "nutList");

	private static final NodeRef ENTITY = new NodeRef("workspace://SpacesStore/entity");

	private static final NodeRef FIRST_ITEM = new NodeRef("workspace://SpacesStore/first-item");

	private static final NodeRef SECOND_ITEM = new NodeRef("workspace://SpacesStore/second-item");

	private final NodeService nodeService = mock(NodeService.class);

	private final BehaviourFilter policyBehaviourFilter = mock(BehaviourFilter.class);

	private final EntityDictionaryService entityDictionaryService = mock(EntityDictionaryService.class);

	private final EntityActivityService entityActivityService = mock(EntityActivityService.class);

	private final EntityActivityPolicy policy = new EntityActivityPolicy();

	/**
	 * Wires the policy on mocks describing one product and two items of one of its lists, inside a
	 * transaction whose queues the policy reads.
	 */
	@Before
	public void setUp() {
		TransactionSynchronizationManager.initSynchronization();

		policy.setNodeService(nodeService);
		policy.setPolicyBehaviourFilter(policyBehaviourFilter);
		policy.setEntityDictionaryService(entityDictionaryService);
		policy.setEntityActivityService(entityActivityService);

		when(policyBehaviourFilter.isEnabled(ContentModel.ASPECT_AUDITABLE)).thenReturn(true);
		givenNode(ENTITY, TYPE_PRODUCT);
		givenNode(FIRST_ITEM, TYPE_NUT_LIST);
		givenNode(SECOND_ITEM, TYPE_NUT_LIST);
		when(entityDictionaryService.isSubClass(TYPE_PRODUCT, BeCPGModel.TYPE_ENTITY_V2)).thenReturn(true);
		when(entityDictionaryService.isSubClass(TYPE_NUT_LIST, BeCPGModel.TYPE_ENTITYLIST_ITEM)).thenReturn(true);
	}

	@After
	public void tearDown() {
		TransactionSynchronizationManager.clearSynchronization();
	}

	@Test
	public void postsOneActivityForAnEntityCreatedWithItsListItems() {
		Set<NodeRef> created = queue(EntityActivityPolicy.KEY_QUEUE_CREATED, ENTITY, FIRST_ITEM, SECOND_ITEM);

		policy.doBeforeCommit(EntityActivityPolicy.KEY_QUEUE_CREATED, created);

		verify(entityActivityService).postEntityActivity(ENTITY, ActivityType.Entity, ActivityEvent.Create, null);
		verify(entityActivityService, never()).postDatalistActivity(any(), any(), any(), any());
	}

	@Test
	public void postsAnActivityForAnItemAddedToAnExistingEntity() {
		Set<NodeRef> created = queue(EntityActivityPolicy.KEY_QUEUE_CREATED, FIRST_ITEM);

		policy.doBeforeCommit(EntityActivityPolicy.KEY_QUEUE_CREATED, created);

		verify(entityActivityService).postDatalistActivity(eq(ENTITY), eq(FIRST_ITEM), eq(ActivityEvent.Create), any());
	}

	@Test
	public void postsNoActivityForAnItemUpdatedWhileItsEntityIsCreated() {
		queue(EntityActivityPolicy.KEY_QUEUE_CREATED, ENTITY);
		Set<NodeRef> updated = queue(EntityActivityPolicy.KEY_QUEUE_UPDATED, FIRST_ITEM);

		policy.doBeforeCommit(EntityActivityPolicy.KEY_QUEUE_UPDATED, updated);

		verify(entityActivityService, never()).postDatalistActivity(any(), any(), any(), any());
	}

	private void givenNode(NodeRef nodeRef, QName type) {
		when(nodeService.exists(nodeRef)).thenReturn(true);
		when(nodeService.getType(nodeRef)).thenReturn(type);
		when(entityActivityService.getEntityNodeRefForActivity(nodeRef, type)).thenReturn(ENTITY);
	}

	private static Set<NodeRef> queue(String key, NodeRef... nodeRefs) {
		Set<NodeRef> pendingNodes = new LinkedHashSet<>();
		for (NodeRef nodeRef : nodeRefs) {
			pendingNodes.add(nodeRef);
		}
		TransactionSupportUtil.bindResource(key, pendingNodes);
		return pendingNodes;
	}
}
