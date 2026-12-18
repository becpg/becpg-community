/*
 *
 */
package fr.becpg.test.repo.web.scripts.remote;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringWriter;
import java.io.Writer;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.model.FileInfo;
import org.alfresco.service.cmr.repository.NodeRef;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.junit.Assert;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;

import fr.becpg.repo.entity.EntityService;
import fr.becpg.repo.product.data.RawMaterialData;
import fr.becpg.repo.product.data.SupplierData;
import fr.becpg.repo.search.BeCPGQueryBuilder;
import fr.becpg.test.RepoBaseTestCase;
import fr.becpg.test.utils.TestWebscriptExecuters;
import fr.becpg.test.utils.TestWebscriptExecuters.GetRequest;
import fr.becpg.test.utils.TestWebscriptExecuters.PostRequest;
import fr.becpg.test.utils.TestWebscriptExecuters.PutRequest;
import fr.becpg.test.utils.TestWebscriptExecuters.Response;

/**
 * The Class RemoteEntityWebScriptTest.
 *
 * @author matthieu
 */
public class RemoteEntityWebScriptIT extends RepoBaseTestCase {

	private static final Log logger = LogFactory.getLog(RemoteEntityWebScriptIT.class);

	private static final String AI_SEARCH_TOKEN = "Quokka35261";
	private static final String AI_SEARCH_RAW_MATERIAL = AI_SEARCH_TOKEN + " raw material";
	private static final String AI_SEARCH_SUPPLIER = AI_SEARCH_TOKEN + " supplier";
	private static final String AI_SEARCH_URL = "/becpg/remote/ai/search?mode=lexical&query=" + AI_SEARCH_TOKEN;
	private static final String RAW_MATERIAL_TYPE_PARAM = "&type=bcpg:rawMaterial";

	@Autowired
	private EntityService entityService;

	@Test
	public void testCRUDEntity() throws Exception {

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

			NodeRef nodeRef = BeCPGQueryBuilder.createQuery().selectNodeByPath(repositoryHelper.getCompanyHome(),
					"/app:company_home/cm:Exchange/cm:Import/cm:ImportToDo/cm:Abricot_x002c__x0020_nectar_x002c__x0020_pasteurisé");
			if (nodeRef != null) {
				nodeService.deleteNode(nodeRef);
			}

			return null;
		}, false, true);

		// Call webscript on raw material
		String url = "/becpg/remote/entity";

		Resource res = new ClassPathResource("beCPG/remote/entity.xml");
		Resource data = new ClassPathResource("beCPG/remote/data.xml");

		final NodeRef nodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

			Response response = TestWebscriptExecuters
					.sendRequest(new PutRequest(url, convertStreamToString(res.getInputStream()), "application/xml"), 200, "admin");
			logger.info("Resp : " + response.getContentAsString());

			NodeRef ret = parseNodeRef(response.getContentAsString());

			logger.info("Name : " + nodeService.getProperty(ret, ContentModel.PROP_NAME));

			Assert.assertTrue(nodeService.exists(ret));

			NodeRef imageNodeRef = entityService.getImageFolder(ret);

			Assert.assertNotNull(imageNodeRef);
			Assert.assertEquals(0, fileFolderService.list(imageNodeRef).size());

			return ret;
		}, false, true);
		// create product
		final NodeRef sfNodeRef = transactionService.getRetryingTransactionHelper().doInTransaction(() -> entityService.createDefaultImage(nodeRef),
				false, true);

		Response response = TestWebscriptExecuters.sendRequest(
				new PostRequest(url + "/data?nodeRef=" + sfNodeRef.toString(), convertStreamToString(data.getInputStream()), "application/xml"), 200,
				"admin");
		logger.info("Resp : " + response.getContentAsString());

		for (FileInfo file : fileFolderService.list(nodeRef)) {
			logger.info(file.getName());
			for (FileInfo file2 : fileFolderService.list(file.getNodeRef())) {
				logger.info("-- " + file2.getName());
			}
		}

		Assert.assertEquals(1, fileFolderService.list(entityService.getImageFolder(nodeRef)).size());

		transactionService.getRetryingTransactionHelper().doInTransaction(() -> {

			nodeService.deleteNode(nodeRef);
			return null;
		}, false, true);

	}

	/**
	 * The type parameter of the AI search restricts the lexical ranking: the advanced search used to replace it with
	 * the default entity type, so a supplier came back in a search of raw materials (#35261).
	 */
	@Test
	public void testAiSearchKeepsTheRequestedType() throws IOException {
		inWriteTx(() -> {
			RawMaterialData rawMaterial = new RawMaterialData();
			rawMaterial.setName(AI_SEARCH_RAW_MATERIAL);
			alfrescoRepository.create(getTestFolderNodeRef(), rawMaterial);
			SupplierData supplier = new SupplierData();
			supplier.setName(AI_SEARCH_SUPPLIER);
			alfrescoRepository.create(getTestFolderNodeRef(), supplier);
			return null;
		});
		waitForSolr();

		String anyType = searchForAi(AI_SEARCH_URL);
		String rawMaterialsOnly = searchForAi(AI_SEARCH_URL + RAW_MATERIAL_TYPE_PARAM);

		Assert.assertTrue(anyType.contains(AI_SEARCH_SUPPLIER));
		Assert.assertTrue(rawMaterialsOnly.contains(AI_SEARCH_RAW_MATERIAL));
		Assert.assertFalse(rawMaterialsOnly.contains(AI_SEARCH_SUPPLIER));
	}

	private String searchForAi(String url) throws IOException {
		return TestWebscriptExecuters.sendRequest(new GetRequest(url), 200, "admin").getContentAsString();
	}

	private NodeRef parseNodeRef(String contentAsString) {
		return new NodeRef(contentAsString);
	}

	public String convertStreamToString(InputStream is) throws IOException {
		if (is != null) {
			Writer writer = new StringWriter();

			char[] buffer = new char[1024];
			try (Reader reader = new BufferedReader(new InputStreamReader(is, "UTF-8"))) {
				int n;
				while ((n = reader.read(buffer)) != -1) {
					writer.write(buffer, 0, n);
				}
			} finally {
				is.close();
			}
			return writer.toString();
		} else {
			return "";
		}
	}

}
