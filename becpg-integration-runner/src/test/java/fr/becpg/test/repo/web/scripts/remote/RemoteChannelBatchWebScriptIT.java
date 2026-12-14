/*******************************************************************************
 * Copyright (C) 2010-2026 beCPG.
 *
 * This file is part of beCPG
 *
 * beCPG is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * beCPG is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License along with beCPG. If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.test.repo.web.scripts.remote;

import static org.junit.Assert.assertThrows;

import java.io.IOException;
import java.io.Serializable;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import org.alfresco.model.ContentModel;
import org.alfresco.repo.node.integrity.IntegrityChecker;
import org.alfresco.repo.node.integrity.IntegrityException;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.security.AccessStatus;
import org.alfresco.service.cmr.security.PermissionService;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.json.JSONObject;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.extensions.webscripts.Status;

import fr.becpg.model.PublicationModel;
import fr.becpg.model.SystemGroup;
import fr.becpg.repo.entity.EntityListDAO;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.publication.PublicationChannelService.PublicationChannelStatus;
import fr.becpg.test.BeCPGTestHelper;
import fr.becpg.test.PLMBaseTestCase;
import fr.becpg.test.utils.TestWebscriptExecuters;
import fr.becpg.test.utils.TestWebscriptExecuters.PostRequest;
import fr.becpg.test.utils.TestWebscriptExecuters.PutRequest;
import fr.becpg.test.utils.TestWebscriptExecuters.Response;

public class RemoteChannelBatchWebScriptIT extends PLMBaseTestCase {

	private static final String CONNECTOR_PASSWORD = "PWD";
	private static final String CONNECTOR_ACCOUNT_TEST = "connector_account_test";
	private static final QName PROP_GS1_FUNCTIONAL_NAME = QName.createQName("http://www.bcpg.fr/model/gs1/1.0", "functionalName");
	private static final String FUNCTIONAL_NAME_OVER_35_CHARS = "Functional name longer than thirty-five characters";
	private static final String UPDATED_DESCRIPTION = "Updated description";

	@Autowired
	private EntityListDAO entityListDAO;

	@Autowired
	private fr.becpg.repo.entity.EntityFormatService entityFormatService;

	@Test
	public void testBatchAuthentication() throws IOException {
		inWriteTx(() -> {
			if (authenticationDAO.userExists(CONNECTOR_ACCOUNT_TEST)) {
				personService.deletePerson(CONNECTOR_ACCOUNT_TEST);
			}
			BeCPGTestHelper.createUser(CONNECTOR_ACCOUNT_TEST);
			return null;
		});

		JSONObject requestBody = new JSONObject();

		NodeRef channelNodeRef = createTestChannel("test-channel-auth");
		String channelId = (String) nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_ID);

		String url = "/becpg/remote/channel/batch/start?channelId=" + channelId;
		TestWebscriptExecuters.sendRequest(new PutRequest(url, requestBody.toString(), "application/json"), Status.STATUS_FORBIDDEN,
				CONNECTOR_ACCOUNT_TEST, CONNECTOR_PASSWORD);

		inWriteTx(() -> {
			authorityService.addAuthority(PermissionService.GROUP_PREFIX + SystemGroup.ApiConnector, CONNECTOR_ACCOUNT_TEST);
			return null;
		});

		TestWebscriptExecuters.sendRequest(new PutRequest(url, requestBody.toString(), "application/json"), Status.STATUS_BAD_REQUEST,
				CONNECTOR_ACCOUNT_TEST, CONNECTOR_PASSWORD);

		inWriteTx(() -> {
			if (authenticationDAO.userExists(CONNECTOR_ACCOUNT_TEST)) {
				personService.deletePerson(CONNECTOR_ACCOUNT_TEST);
			}
			BeCPGTestHelper.createUser(CONNECTOR_ACCOUNT_TEST);
			return null;
		});

		TestWebscriptExecuters.sendRequest(new PutRequest(url, requestBody.toString(), "application/json"), Status.STATUS_FORBIDDEN,
				CONNECTOR_ACCOUNT_TEST, CONNECTOR_PASSWORD);

		inWriteTx(() -> {
			nodeService.createAssociation(channelNodeRef, personService.getPerson(CONNECTOR_ACCOUNT_TEST),
					PublicationModel.ASSOC_PUBCHANNEL_ACCOUNTS);
			return null;
		});

		Response response = TestWebscriptExecuters.sendRequest(new PutRequest(url, requestBody.toString(), "application/json"),
				Status.STATUS_BAD_REQUEST, CONNECTOR_ACCOUNT_TEST, CONNECTOR_PASSWORD);

		assertNotNull(response);
	}

	@Test
	public void testBatchStart() throws IOException {
		inWriteTx(() -> {
			if (authenticationDAO.userExists(CONNECTOR_ACCOUNT_TEST)) {
				personService.deletePerson(CONNECTOR_ACCOUNT_TEST);
			}
			BeCPGTestHelper.createUser(CONNECTOR_ACCOUNT_TEST);
			authorityService.addAuthority(PermissionService.GROUP_PREFIX + SystemGroup.ApiConnector, CONNECTOR_ACCOUNT_TEST);
			return null;
		});

		NodeRef channelNodeRef = createTestChannel("test-channel-start");
		String channelId = (String) nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_ID);
		String url = "/becpg/remote/channel/batch/start?channelId=" + channelId;

		JSONObject attributes = new JSONObject();
		attributes.put("bp:pubChannelBatchId", "batch-001");
		JSONObject entity = new JSONObject();
		entity.put("attributes", attributes);
		JSONObject requestBody = new JSONObject();
		requestBody.put("entity", entity);

		TestWebscriptExecuters.sendRequest(new PutRequest(url, requestBody.toString(), "application/json"), Status.STATUS_OK, CONNECTOR_ACCOUNT_TEST,
				CONNECTOR_PASSWORD);

		inReadTx(() -> {
			assertEquals(PublicationChannelStatus.STARTED.toString(), nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_STATUS));
			assertEquals("batch-001", nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_BATCHID));
			assertNotNull(nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_BATCHSTARTTIME));
			assertNull(nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_BATCHENDTIME));
			return null;
		});
	}

	/**
	 * Test batch end with valid parameters.
	 */
	@Test
	public void testBatchEnd() throws IOException {
		inWriteTx(() -> {
			if (authenticationDAO.userExists(CONNECTOR_ACCOUNT_TEST)) {
				personService.deletePerson(CONNECTOR_ACCOUNT_TEST);
			}
			BeCPGTestHelper.createUser(CONNECTOR_ACCOUNT_TEST);
			authorityService.addAuthority(PermissionService.GROUP_PREFIX + SystemGroup.ApiConnector, CONNECTOR_ACCOUNT_TEST);
			return null;
		});
		// Create a test channel
		NodeRef channelNodeRef = createTestChannel("test-channel-end");
		String channelId = (String) nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_ID);

		inWriteTx(() -> {
			// Set initial batch properties
			nodeService.setProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_BATCHID, "batch-002");
			nodeService.setProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_BATCHSTARTTIME, new Date());
			return null;
		});

		// Prepare request body
		JSONObject requestBody = new JSONObject();
		JSONObject entity = new JSONObject();
		JSONObject attributes = new JSONObject();

		attributes.put("bp:pubChannelStatus", PublicationChannelStatus.COMPLETED.toString());
		attributes.put("bp:pubChannelFailCount", 2);
		attributes.put("bp:pubChannelReadCount", 100);
		attributes.put("bp:pubChannelLastSuccessBatchId", "batch-002");

		entity.put("attributes", attributes);
		requestBody.put("entity", entity);

		// Execute request
		String url = "/becpg/remote/channel/batch/end?channelId=" + channelId;
		Response response = TestWebscriptExecuters.sendRequest(new PutRequest(url, requestBody.toString(), "application/json"), 200,
				CONNECTOR_ACCOUNT_TEST, CONNECTOR_PASSWORD);

		assertEquals(200, response.getStatus());

		// Verify response
		JSONObject jsonResponse = new JSONObject(response.getContentAsString());
		assertEquals("SUCCESS", jsonResponse.getString("status"));
		assertEquals(channelId, jsonResponse.getString("channelId"));

		inReadTx(() -> {
			// Verify channel properties were updated
			assertEquals(PublicationChannelStatus.COMPLETED.toString(), nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_STATUS));
			assertEquals(2, nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_FAILCOUNT));
			assertEquals(100, nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_READCOUNT));
			assertNotNull(nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_BATCHENDTIME));
			assertNotNull(nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_BATCHDURATION));
			return null;
		});
	}

	/**
	 * Test batch acknowledgment with valid parameters.
	 */
	@Test
	public void testBatchAck() throws IOException {
		inWriteTx(() -> {
			if (authenticationDAO.userExists(CONNECTOR_ACCOUNT_TEST)) {
				personService.deletePerson(CONNECTOR_ACCOUNT_TEST);
			}
			BeCPGTestHelper.createUser(CONNECTOR_ACCOUNT_TEST);
			authorityService.addAuthority(PermissionService.GROUP_PREFIX + SystemGroup.ApiConnector, CONNECTOR_ACCOUNT_TEST);
			return null;
		});
		// Create a test channel and entity
		NodeRef channelNodeRef = createTestChannel("test-channel-ack");
		String channelId = inReadTx(() -> (String) nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_ID));
		NodeRef entityNodeRef = createTestEntity("test-entity");

		// Prepare request body
		JSONObject requestBody = new JSONObject();
		JSONObject entity = new JSONObject();
		JSONObject attributes = new JSONObject();

		attributes.put("bp:pubChannelListStatus", PublicationChannelStatus.COMPLETED.toString());
		attributes.put("bp:pubChannelListBatchId", "batch-003");

		entity.put("attributes", attributes);
		requestBody.put("entity", entity);

		// Execute request
		String url = "/becpg/remote/channel/batch/ack?channelId=" + channelId + "&nodeRef=" + entityNodeRef.toString();
		Response response = TestWebscriptExecuters.sendRequest(new PostRequest(url, requestBody.toString(), "application/json"), 200,
				CONNECTOR_ACCOUNT_TEST, CONNECTOR_PASSWORD);

		assertEquals(200, response.getStatus());

		// Verify response
		JSONObject jsonResponse = new JSONObject(response.getContentAsString());
		assertEquals("SUCCESS", jsonResponse.getString("status"));
		assertEquals(channelId, jsonResponse.getString("channelId"));
		assertEquals(entityNodeRef.toString(), jsonResponse.getString("nodeRef"));

		inReadTx(() -> {
			// Verify channel list item was created/updated
			NodeRef listContainer = entityListDAO.getListContainer(entityNodeRef);
			assertNotNull(listContainer);
			NodeRef listNodeRef = entityListDAO.getList(listContainer, PublicationModel.TYPE_PUBLICATION_CHANNEL_LIST);
			assertNotNull(listNodeRef);
			NodeRef channelListNodeRef = entityListDAO.getListItem(listNodeRef, PublicationModel.ASSOC_PUBCHANNELLIST_CHANNEL, channelNodeRef);
			assertNotNull(channelListNodeRef);
			
			assertEquals(PublicationChannelStatus.COMPLETED.toString(), nodeService.getProperty(channelListNodeRef, PublicationModel.PROP_PUBCHANNELLIST_STATUS));
			assertEquals("batch-003", nodeService.getProperty(channelListNodeRef, PublicationModel.PROP_PUBCHANNELLIST_BATCHID));
			assertNotNull(nodeService.getProperty(channelListNodeRef, PublicationModel.PROP_PUBCHANNELLIST_PUBLISHEDDATE));
			return null;
		});
	}

	/**
	 * Test batch acknowledgment on an entity holding a value that breaks a model constraint unrelated to the channel.
	 */
	@Test
	public void testBatchAckEntityWithConstraintViolation() throws IOException {
		inWriteTx(() -> {
			if (authenticationDAO.userExists(CONNECTOR_ACCOUNT_TEST)) {
				personService.deletePerson(CONNECTOR_ACCOUNT_TEST);
			}
			BeCPGTestHelper.createUser(CONNECTOR_ACCOUNT_TEST);
			authorityService.addAuthority(PermissionService.GROUP_PREFIX + SystemGroup.ApiConnector, CONNECTOR_ACCOUNT_TEST);
			return null;
		});
		NodeRef channelNodeRef = createTestChannel("test-channel-ack-constraint");
		String channelId = inReadTx(() -> (String) nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_ID));
		NodeRef entityNodeRef = createTestEntity("test-entity-constraint");

		inWriteTx(() -> {
			IntegrityChecker.setWarnInTransaction();
			nodeService.setProperty(entityNodeRef, PROP_GS1_FUNCTIONAL_NAME, FUNCTIONAL_NAME_OVER_35_CHARS);
			return null;
		});

		JSONObject attributes = new JSONObject();
		attributes.put("bp:pubChannelListStatus", PublicationChannelStatus.COMPLETED.toString());
		attributes.put("bp:pubChannelListBatchId", "batch-004");
		JSONObject requestBody = new JSONObject();
		requestBody.put("entity", new JSONObject().put("attributes", attributes));

		String url = "/becpg/remote/channel/batch/ack?channelId=" + channelId + "&nodeRef=" + entityNodeRef.toString();
		TestWebscriptExecuters.sendRequest(new PostRequest(url, requestBody.toString(), "application/json"), 200, CONNECTOR_ACCOUNT_TEST,
				CONNECTOR_PASSWORD);

		inReadTx(() -> {
			NodeRef listNodeRef = entityListDAO.getList(entityListDAO.getListContainer(entityNodeRef), PublicationModel.TYPE_PUBLICATION_CHANNEL_LIST);
			NodeRef channelListNodeRef = entityListDAO.getListItem(listNodeRef, PublicationModel.ASSOC_PUBCHANNELLIST_CHANNEL, channelNodeRef);
			assertEquals("batch-004", nodeService.getProperty(channelListNodeRef, PublicationModel.PROP_PUBCHANNELLIST_BATCHID));
			return null;
		});

		assertThrows(IntegrityException.class, () -> inWriteTx(() -> {
			nodeService.setProperty(entityNodeRef, ContentModel.PROP_DESCRIPTION, UPDATED_DESCRIPTION);
			return null;
		}));
	}

	/**
	 * Test batch acknowledgment by a channel account that cannot read the entity: answered as if the entity did not exist.
	 */
	@Test
	public void testBatchAckEntityNotReadableByChannelAccount() throws IOException {
		inWriteTx(() -> {
			if (authenticationDAO.userExists(CONNECTOR_ACCOUNT_TEST)) {
				personService.deletePerson(CONNECTOR_ACCOUNT_TEST);
			}
			BeCPGTestHelper.createUser(CONNECTOR_ACCOUNT_TEST);
			return null;
		});
		NodeRef channelNodeRef = createTestChannel("test-channel-ack-not-readable");
		String channelId = inReadTx(() -> (String) nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_ID));
		inWriteTx(() -> {
			nodeService.createAssociation(channelNodeRef, personService.getPerson(CONNECTOR_ACCOUNT_TEST), PublicationModel.ASSOC_PUBCHANNEL_ACCOUNTS);
			return null;
		});
		NodeRef entityNodeRef = createTestEntity("test-entity-not-readable");
		inWriteTx(() -> {
			permissionService.setInheritParentPermissions(entityNodeRef, false);
			return null;
		});
		assertEquals(AccessStatus.DENIED, inReadTx(() -> AuthenticationUtil.runAs(
				() -> permissionService.hasPermission(entityNodeRef, PermissionService.READ), CONNECTOR_ACCOUNT_TEST)));

		JSONObject attributes = new JSONObject();
		attributes.put("bp:pubChannelListStatus", PublicationChannelStatus.COMPLETED.toString());
		attributes.put("bp:pubChannelListBatchId", "batch-005");
		JSONObject requestBody = new JSONObject();
		requestBody.put("entity", new JSONObject().put("attributes", attributes));

		String url = "/becpg/remote/channel/batch/ack?channelId=" + channelId + "&nodeRef=" + entityNodeRef.toString();
		TestWebscriptExecuters.sendRequest(new PostRequest(url, requestBody.toString(), "application/json"), Status.STATUS_NOT_FOUND,
				CONNECTOR_ACCOUNT_TEST, CONNECTOR_PASSWORD);

		inReadTx(() -> {
			NodeRef listContainer = entityListDAO.getListContainer(entityNodeRef);
			NodeRef listNodeRef = listContainer != null ? entityListDAO.getList(listContainer, PublicationModel.TYPE_PUBLICATION_CHANNEL_LIST) : null;
			NodeRef channelListNodeRef = listNodeRef != null
					? entityListDAO.getListItem(listNodeRef, PublicationModel.ASSOC_PUBCHANNELLIST_CHANNEL, channelNodeRef)
					: null;
			assertNull(channelListNodeRef);
			return null;
		});
	}

	/**
	 * Test batch acknowledgment for an archived entity.
	 */
	@SuppressWarnings("unchecked")
	@Test
	public void testBatchAckArchivedEntity() throws IOException {
		inWriteTx(() -> {
			if (authenticationDAO.userExists(CONNECTOR_ACCOUNT_TEST)) {
				personService.deletePerson(CONNECTOR_ACCOUNT_TEST);
			}
			BeCPGTestHelper.createUser(CONNECTOR_ACCOUNT_TEST);
			authorityService.addAuthority(PermissionService.GROUP_PREFIX + SystemGroup.ApiConnector, CONNECTOR_ACCOUNT_TEST);
			return null;
		});

		// Create a test channel and entity
		NodeRef channelNodeRef = createTestChannel("test-channel-ack-archived");
		String channelId = inReadTx(() -> (String) nodeService.getProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_ID));
		NodeRef entityNodeRef = createTestEntity("test-entity-archived");

		// Archive the entity
		inWriteTx(() -> {
			nodeService.addAspect(entityNodeRef, fr.becpg.model.BeCPGModel.ASPECT_ARCHIVED_ENTITY, null);
			return null;
		});

		// Wait for the archiving background batch to finish converting the entity to JSON format
		boolean isArchived = false;
		for (int i = 0; i < 30; i++) {
			isArchived = inReadTx(() -> {
				return fr.becpg.model.BeCPGModel.EntityFormat.JSON.toString().equals(entityFormatService.getEntityFormat(entityNodeRef));
			});
			if (isArchived) {
				break;
			}
			try {
				Thread.sleep(1000);
			} catch (InterruptedException e) {
				// Ignore
			}
		}
		assertTrue("Entity was not archived in time", isArchived);

		// Prepare request body
		JSONObject requestBody = new JSONObject();
		JSONObject entity = new JSONObject();
		JSONObject attributes = new JSONObject();

		attributes.put("bp:pubChannelListStatus", PublicationChannelStatus.COMPLETED.toString());
		attributes.put("bp:pubChannelListBatchId", "batch-004");

		entity.put("attributes", attributes);
		requestBody.put("entity", entity);

		// Execute request
		String url = "/becpg/remote/channel/batch/ack?channelId=" + channelId + "&nodeRef=" + entityNodeRef.toString();
		Response response = TestWebscriptExecuters.sendRequest(new PostRequest(url, requestBody.toString(), "application/json"), 200,
				CONNECTOR_ACCOUNT_TEST, CONNECTOR_PASSWORD);

		assertEquals(200, response.getStatus());

		inReadTx(() -> {
			// Verify channel properties were updated on the archived entity
			java.util.List<String> publishedChannelIds = (java.util.List<String>) nodeService.getProperty(entityNodeRef, PublicationModel.PROP_PUBLISHED_CHANNELIDS);
			assertNotNull(publishedChannelIds);
			assertTrue(publishedChannelIds.contains(channelId));

			// Verify NO channel list container/item was created
			NodeRef listContainer = entityListDAO.getListContainer(entityNodeRef);
			if (listContainer != null) {
				NodeRef listNodeRef = entityListDAO.getList(listContainer, PublicationModel.TYPE_PUBLICATION_CHANNEL_LIST);
				if (listNodeRef != null) {
					NodeRef channelListNodeRef = entityListDAO.getListItem(listNodeRef, PublicationModel.ASSOC_PUBCHANNELLIST_CHANNEL, channelNodeRef);
					assertTrue(channelListNodeRef == null || !nodeService.exists(channelListNodeRef));
				}
			}
			return null;
		});
	}

	/**
	 * Helper method to create a test channel.
	 */
	private NodeRef createTestChannel(String channelId) {
		return inWriteTx(() -> {
			NodeRef channelNodeRef = createPublicationChannelNode(channelId);
			nodeService.setProperty(channelNodeRef, PublicationModel.PROP_PUBCHANNEL_ID, channelId);
			return channelNodeRef;
		});
	}

	/**
	 * Helper method to create a test entity.
	 */
	private NodeRef createTestEntity(String name) {
		return transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			return createFinishedProductNode(name);
		});
	}

	private NodeRef createFinishedProductNode(String name) {
		return inWriteTx(() -> {
			FinishedProductData productData = new FinishedProductData();
			productData.setParentNodeRef(getTestFolderNodeRef());
			productData.setName(name);
			alfrescoRepository.save(productData);
			return productData.getNodeRef();
		});
	}

	private NodeRef createPublicationChannelNode(String channelId) {
		return inWriteTx(() -> {
			Map<QName, Serializable> properties = new HashMap<>();
			properties.put(ContentModel.PROP_NAME, channelId);
			properties.put(PublicationModel.PROP_PUBCHANNEL_ID, channelId);
			properties.put(PublicationModel.PROP_PUBCHANNEL_LASTDATE, new Date());
			return nodeService.createNode(getTestFolderNodeRef(), ContentModel.ASSOC_CONTAINS,
					QName.createQName(NamespaceService.CONTENT_MODEL_1_0_URI, channelId), PublicationModel.TYPE_PUBLICATION_CHANNEL, properties)
					.getChildRef();
		});
	}
}
