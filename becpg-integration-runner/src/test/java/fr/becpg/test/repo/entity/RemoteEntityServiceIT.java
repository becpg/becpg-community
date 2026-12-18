/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.test.repo.entity;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import org.alfresco.query.ListBackedPagingResults;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.NamespaceService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Assert;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import com.fasterxml.jackson.databind.JsonNode;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;

import fr.becpg.common.BeCPGException;
import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.entity.remote.RemoteEntityFormat;
import fr.becpg.repo.entity.remote.RemoteEntityService;
import fr.becpg.repo.entity.remote.RemoteParams;
import fr.becpg.test.utils.JSONCompareHelper;
import fr.becpg.repo.helper.json.JsonHelper;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.repo.sample.StandardChocolateEclairTestProduct;
import fr.becpg.test.BeCPGPLMTestHelper;
import fr.becpg.test.PLMBaseTestCase;

/**
 * The Class RemoteEntityServiceTest.
 *
 * @author matthieu
 */
public class RemoteEntityServiceIT extends PLMBaseTestCase {

	private static final Log logger = LogFactory.getLog(RemoteEntityServiceIT.class);

	private static final String COMPO_LIST = "bcpg:compoList";

	private static final String RAW_MATERIAL_NAME = "MP imported twice";

	private static final String PARENT_LINE_NAME = "parent-line";

	private static final String IMPORTED_COMPO_LIST_NAME = "cm:compoList";

	private static final String CUSTOM_COMPO_LIST_NAME = "customCompoList";

	private static final String NAME_SEPARATOR = "|";

	private static final String DATALISTS = "datalists";

	@Autowired
	private RemoteEntityService remoteEntityService;
	
	@Autowired
	private NamespaceService namespaceService;

	@Test
	public void testRemoteEntity() throws FileNotFoundException {

		// create product
		final NodeRef sfNodeRef = transactionService.getRetryingTransactionHelper()
				.doInTransaction(() -> BeCPGPLMTestHelper.createMultiLevelProduct(getTestFolderNodeRef()), false, true);

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			try {

				File tempFile = File.createTempFile("remoteEntity", "xml");
				File tempFile2 = File.createTempFile("remoteEntity2", "xml");

				List<NodeRef> entities = new ArrayList<>();
				entities.add(sfNodeRef);

				remoteEntityService.listEntities(new ListBackedPagingResults<>(entities), new FileOutputStream(tempFile2), new RemoteParams(RemoteEntityFormat.xml));

				remoteEntityService.getEntity(sfNodeRef, new FileOutputStream(tempFile),new RemoteParams(RemoteEntityFormat.xml));

				nodeService.deleteNode(sfNodeRef);

				NodeRef tmpNodeRef = remoteEntityService.createOrUpdateEntity(sfNodeRef, new FileInputStream(tempFile), new RemoteParams(RemoteEntityFormat.xml));

				remoteEntityService.getEntity(tmpNodeRef, new FileOutputStream(tempFile2), new RemoteParams(RemoteEntityFormat.xml));

				remoteEntityService.getEntityData(tmpNodeRef, new FileOutputStream(tempFile2), new RemoteParams(RemoteEntityFormat.xml));

				remoteEntityService.getEntityData(tmpNodeRef, new FileOutputStream(tempFile),new RemoteParams(RemoteEntityFormat.xml));

				remoteEntityService.addOrUpdateEntityData(tmpNodeRef, new FileInputStream(tempFile), new RemoteParams(RemoteEntityFormat.xml));

				tempFile.delete();

			} catch (BeCPGException e) {
				logger.error(e, e);
				Assert.fail(e.getMessage());
			}

			return null;
		}, false, true);
	}
	
	@Test
	public void testRemoteJSONEntityRegression() throws IOException {
		NodeRef productNodeRef = inWriteTx(() -> {
			StandardChocolateEclairTestProduct testProduct = new StandardChocolateEclairTestProduct.Builder()
					.withAlfrescoRepository(alfrescoRepository)
					.withNodeService(nodeService)
					.withDestFolder(getTestFolderNodeRef())
					.withCompo(true)
					.withIngredients(true)
					.withClaim(true)
					.withLabeling(true)
					.withSurvey(true)
					.withStocks(true)
					.withScoreList(true)
					.withProcess(true)
					.withNuts(true).build();
			return testProduct.createTestProduct().getNodeRef();
		});
		
		inWriteTx(() -> {
			productService.formulate(productNodeRef);
			return null;
		});
		
		File tempFile = inWriteTx(() -> {
			File tempFile1 = File.createTempFile("remoteEntity", "json");
			remoteEntityService.getEntity(productNodeRef, new FileOutputStream(tempFile1), new RemoteParams(RemoteEntityFormat.json_all));
			return tempFile1;
		});
		
		ClassPathResource res = new ClassPathResource("beCPG/remote/entity_json_all.json");
		
		String expectedJsonEntity = res.getContentAsString(StandardCharsets.UTF_8);
		String actualJsonEntity = JsonHelper.read(tempFile).toString();
		
		JSONObject expectedJson = new JSONObject(expectedJsonEntity);
		JSONObject actualJson = new JSONObject(actualJsonEntity);
		
		JSONCompareHelper comparator = new JSONCompareHelper.Builder()
				.withAllowNewEntries(true)
				.withAllowReordering(true)
				.withIgnoredPath("entity.attributes.cm:contains")
				.withIgnoredFields(Set.of("parent", "metadata", "id", "cm:name", "bcpg:code", "cm:creator",
						"cm:modifier", "cm:created", "cm:modified", "bcpg:startEffectivity", "bcpg:formulatedDate", "bcpg:illLogValue",
						"bcpg:entityScore", "bcpg:sort", "bcpg:reqCtrlList", "bcpg:nutListRoundedValue"))
				.build();
		comparator.assertEquals(expectedJson, actualJson);
	}

	@Test
	public void testRemoteJSONEntity() throws FileNotFoundException {

		// create product
		final NodeRef sfNodeRef = transactionService.getRetryingTransactionHelper()
				.doInTransaction(() -> BeCPGPLMTestHelper.createMultiLevelProduct(getTestFolderNodeRef()), false, true);

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			try {

				File tempFile = File.createTempFile("remoteEntity", "json");
				File tempFile2 = File.createTempFile("remoteEntitySchema", "json");

			
				remoteEntityService.getEntity(sfNodeRef, new FileOutputStream(tempFile),new RemoteParams(RemoteEntityFormat.json));
				remoteEntityService.getEntity(sfNodeRef, new FileOutputStream(tempFile2), new RemoteParams(RemoteEntityFormat.json_schema));
				
				 JsonSchemaFactory factory = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012);
				    JsonSchema jsonSchema = factory.getSchema(new FileInputStream(tempFile2));
				    JsonNode jsonNode = JsonHelper.MAPPER.readTree(tempFile);
				    Set<ValidationMessage> errors = jsonSchema.validate(jsonNode);
				    
				 assertTrue(errors.isEmpty());

				tempFile.delete();
				tempFile2.delete();

			} catch (Exception e) {
				logger.error(e, e);
				Assert.fail(e.getMessage());
			}

			return null;
		}, false, true);
	}

	
	
	@Test
	public void testRemoteFullXmlEntity() throws FileNotFoundException {

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			try {
				ruleService.disableRules();
				ClassPathResource res = new ClassPathResource("beCPG/remote/entity_fullxml.xml");

				NodeRef tmpNodeRef = remoteEntityService.createOrUpdateEntity(null, res.getInputStream(), new RemoteParams(RemoteEntityFormat.xml));
				Assert.assertNotNull(tmpNodeRef);

			} catch (BeCPGException e) {
				logger.error(e, e);
				Assert.fail(e.getMessage());
			} finally {
				ruleService.enableRules();
			}

			return null;
		}, false, true);
	}

	/**
	 * Test Remote filters
	 */
	@Test
	public void testRemoteEntityFilteredListsAndFields() {
		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			// Get Filtered Entity
			Set<String> filteredLists = Set.of( "compoList" );
			Set<String> filteredFields = Set.of( "bcpg:legalName", "bcpg:compoListProduct|cm:name" );
			NodeRef nodeRef = createFinishedProduct();
			OutputStream out = new ByteArrayOutputStream();
			RemoteParams params = new RemoteParams(RemoteEntityFormat.xml);
			params.setFilteredLists(filteredLists);
			params.setFilteredFields(filteredFields, namespaceService);
			
			remoteEntityService.getEntity(nodeRef, out,params);
			ByteArrayOutputStream buffer = (ByteArrayOutputStream) out;
			String xmlString = new String(buffer.toByteArray());

			try {
				// Parse XML
				DocumentBuilderFactory domFactory = DocumentBuilderFactory.newInstance();
				domFactory.setNamespaceAware(true);
				DocumentBuilder builder = domFactory.newDocumentBuilder();
				Document doc = builder.parse(new ByteArrayInputStream(xmlString.getBytes()));
				Element entity = (Element) doc.getFirstChild();
				// erpCode Property
				assertTrue(entity.hasAttribute("erpCode"));
				assertEquals("Extract Property erpCode", "erp0001", entity.getAttribute("erpCode"));

				// Properties/Assoc filter
				NodeList properties = entity.getChildNodes();
				int checks = 0;
				for (int j = 0; j < properties.getLength(); j++) {
					if (properties.item(j) instanceof Element) {
						Element property = ((Element) properties.item(j));
						String propName = property.getNodeName();
						if ("bcpg:legalName".equals(propName)) {
							checks++;
						}
						assertFalse("Entity property filter : " + propName, propName.equals("bcpg:netVolume"));
						assertFalse("Entity property filter : " + propName, propName.equals("bcpg:productUnit"));
						assertFalse("Entity property filter : " + propName, propName.equals("bcpg:erpCode"));
					}
				}

				assertEquals("Entity property filter : ", 1, checks);

				// Lists filter
				NodeList dataLists = entity.getElementsByTagName("dl:dataList");
				for (int i = 0; i < dataLists.getLength(); i++) {
					Element dataList = ((Element) dataLists.item(i));
					assertEquals("Entity list filter ", "compoList", dataList.getAttribute("name"));
				}

				// Extract assoc properties
				checks = 0;
				NodeList compoProductList = entity.getElementsByTagName("bcpg:compoListProduct");
				for (int i = 0; i < compoProductList.getLength(); i++) {
					Element compoProduct = ((Element) compoProductList.item(i));
					Element assoc = (Element) compoProduct.getChildNodes().item(0);
					NodeList assocProperties = assoc.getChildNodes();

					for (int j = 0; j < properties.getLength(); j++) {
						if (assocProperties.item(j) instanceof Element) {
							Element assocProp = ((Element) assocProperties.item(j));
							assertEquals("Entity assoc properties extraction : ", "cm:name", assocProp.getNodeName());
							assertEquals("Entity assoc properties extraction : ", "MP test filtered entity", assocProp.getTextContent());
							checks++;
						}
					}
				}
				assertEquals("Entity assoc properties extraction", 1, checks);

			} catch (Exception e) {
				logger.error(e);
			}

			return null;
		}, false, true);

	}

	/**
	 * A d:noderef property left pointing to a deleted node is dropped from the export instead of failing it: the
	 * regulatory check reads bcpg:parentLevel, and one dead parent line must not block the whole recipe.
	 */
	@Test
	public void testRemoteJSONEntitySkipsADanglingNodeRefProperty() {
		NodeRef productNodeRef = createFinishedProduct();
		NodeRef compoListItemNodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			NodeRef deletedTarget = BeCPGPLMTestHelper.createRawMaterial(getTestFolderNodeRef(), "MP deleted parent");
			FinishedProductData product = (FinishedProductData) alfrescoRepository.findOne(productNodeRef);
			NodeRef itemNodeRef = product.getCompoListView().getCompoList().get(0).getNodeRef();
			nodeService.setProperty(itemNodeRef, BeCPGModel.PROP_PARENT_LEVEL, deletedTarget);
			nodeService.deleteNode(deletedTarget);
			return itemNodeRef;
		}, false, true);

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			RemoteParams params = new RemoteParams(RemoteEntityFormat.json);
			params.setFilteredLists(Set.of("compoList"));
			params.setFilteredFields(Set.of("bcpg:compoListQty", "bcpg:parentLevel"), namespaceService);
			ByteArrayOutputStream out = new ByteArrayOutputStream();

			remoteEntityService.getEntity(productNodeRef, out, params);

			String json = out.toString(StandardCharsets.UTF_8);
			assertTrue(json.contains(compoListItemNodeRef.getId()));
			assertFalse(json.contains("bcpg:parentLevel"));
			return null;
		}, false, true);
	}

	/**
	 * A JSON document that designates the same raw material and the same folder several times, and whose first
	 * line points to a parent line declared after it, is imported with every reference resolved.
	 */
	@Test
	public void testRemoteJSONImportResolvesRepeatedAndInEntityTargets() {
		NodeRef rawMaterialNodeRef = inWriteTx(() -> BeCPGPLMTestHelper.createRawMaterial(getTestFolderNodeRef(), RAW_MATERIAL_NAME));
		String folderPath = inReadTx(() -> nodeService.getPath(getTestFolderNodeRef()).toPrefixString(namespaceService));
		NodeRef productNodeRef = inWriteTx(() -> importJson(null, importedProduct(folderPath)));
		String compoListPath = inReadTx(() -> compoListPath(productNodeRef));

		inWriteTx(() -> importJson(productNodeRef, importedProduct(folderPath).put(DATALISTS, compoLines(folderPath, compoListPath))));

		inReadTx(() -> {
			FinishedProductData product = (FinishedProductData) alfrescoRepository.findOne(productNodeRef);
			List<CompoListDataItem> compoList = product.getCompoListView().getCompoList();
			assertEquals(3, compoList.size());
			int childLines = 0;
			for (CompoListDataItem line : compoList) {
				assertEquals(rawMaterialNodeRef, line.getProduct());
				if (line.getParent() != null) {
					assertEquals(PARENT_LINE_NAME, line.getParent().getName());
					childLines++;
				}
			}
			assertEquals(2, childLines);
			return null;
		});
	}

	/**
	 * Without the keepDataListNames parameter, an API import keeps renaming a new named list after
	 * its type: only the restoration of a version asks to keep the imported name.
	 */
	@Test
	public void testRemoteJSONImportRenamesNamedListByDefault() {
		String folderPath = inReadTx(() -> nodeService.getPath(getTestFolderNodeRef()).toPrefixString(namespaceService));
		JSONObject datalists = new JSONObject().put(String.join(NAME_SEPARATOR, COMPO_LIST, CUSTOM_COMPO_LIST_NAME), new JSONArray());

		NodeRef productNodeRef = inWriteTx(() -> importJson(null, importedProduct(folderPath).put(DATALISTS, datalists)));

		NodeRef customListNodeRef = inReadTx(() -> entityListDAO.getList(entityListDAO.getListContainer(productNodeRef), CUSTOM_COMPO_LIST_NAME));
		assertNull(customListNodeRef);
	}

	private NodeRef importJson(NodeRef entityNodeRef, JSONObject entity) {
		String json = new JSONObject().put("entity", entity).toString();
		return remoteEntityService.createOrUpdateEntity(entityNodeRef, new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)),
				new RemoteParams(RemoteEntityFormat.json));
	}

	private JSONObject importedProduct(String folderPath) {
		JSONObject entity = new JSONObject();
		entity.put("type", "bcpg:finishedProduct");
		entity.put("path", folderPath);
		entity.put("cm:name", "imported-finished-product");
		return entity;
	}

	/**
	 * The composition list is named after the entity template when the template has one, and by the import
	 * otherwise: the path of the in-entity target has to follow.
	 */
	private String compoListPath(NodeRef productNodeRef) {
		NodeRef listNodeRef = entityListDAO.getList(entityListDAO.getListContainer(productNodeRef), PLMModel.TYPE_COMPOLIST);
		String listName = listNodeRef != null ? nodeService.getPrimaryParent(listNodeRef).getQName().toPrefixString(namespaceService)
				: IMPORTED_COMPO_LIST_NAME;
		return "~/bcpg:entityLists/" + listName;
	}

	private JSONObject compoLines(String folderPath, String compoListPath) {
		JSONObject datalists = new JSONObject();
		datalists.append(COMPO_LIST, compoLine(folderPath, "first-child-line", 1d, compoListPath));
		datalists.append(COMPO_LIST, compoLine(folderPath, PARENT_LINE_NAME, 2d, null));
		datalists.append(COMPO_LIST, compoLine(folderPath, "second-child-line", 3d, compoListPath));
		return datalists;
	}

	private JSONObject compoLine(String folderPath, String name, double qty, String parentLinePath) {
		JSONObject product = new JSONObject();
		product.put("type", "bcpg:rawMaterial");
		product.put("path", folderPath);
		product.put("cm:name", RAW_MATERIAL_NAME);

		JSONObject attributes = new JSONObject();
		attributes.put("cm:name", name);
		attributes.put("bcpg:compoListQty", qty);
		attributes.put("bcpg:compoListUnit", "kg");
		attributes.put("bcpg:compoListProduct", product);
		if (parentLinePath != null) {
			JSONObject parentLine = new JSONObject();
			parentLine.put("type", COMPO_LIST);
			parentLine.put("path", parentLinePath);
			parentLine.put("cm:name", PARENT_LINE_NAME);
			attributes.put("bcpg:parentLevel", parentLine);
		}

		JSONObject line = new JSONObject();
		line.put("type", COMPO_LIST);
		line.put("cm:name", name);
		line.put("attributes", attributes);
		return line;
	}

	private NodeRef createFinishedProduct() {
		// Create finished composite product with ActivityList
		return transactionService.getRetryingTransactionHelper().doInTransaction(() -> {
			// Create product
			NodeRef rawMaterialNodeRef = BeCPGPLMTestHelper.createRawMaterial(getTestFolderNodeRef(), "MP test filtered entity");
			FinishedProductData productData = new FinishedProductData();
			productData.setParentNodeRef(getTestFolderNodeRef());
			productData.setName("finished-product");
			productData.setLegalName("finished-product legalName");
			productData.setNetVolume(1d);
			productData.setErpCode("erp0001");
			productData.setUnit(ProductUnit.kg);
			List<CompoListDataItem> compoList = new LinkedList<>();
			CompoListDataItem compoListItem = CompoListDataItem.build().withParent(null).withQty(1d).withQtyUsed(1d).withUnit(ProductUnit.P).withLossPerc(0d).withDeclarationType(DeclarationType.Declare).withProduct(rawMaterialNodeRef);
			compoList.add(compoListItem);
			productData.getCompoListView().setCompoList(compoList);
			List<PackagingListDataItem> packList = new ArrayList<>();
			productData.getPackagingListView().setPackagingList(packList);
			alfrescoRepository.save(productData);
			return productData.getNodeRef();

		}, false, true);
	}

}
