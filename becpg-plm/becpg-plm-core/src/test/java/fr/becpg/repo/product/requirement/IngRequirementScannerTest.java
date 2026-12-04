package fr.becpg.repo.product.requirement;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.when;

import java.util.List;

import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.BeCPGModel;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.ProductSpecificationData;
import fr.becpg.repo.product.data.ing.IngItem;
import fr.becpg.repo.product.data.ing.IngTypeItem;
import fr.becpg.repo.product.data.productList.ForbiddenIngListDataItem;
import fr.becpg.repo.product.data.productList.ForbiddenIngListDataItem.ReqQtyPercType;
import fr.becpg.repo.product.data.productList.IngListDataItem;
import fr.becpg.repo.regulatory.RequirementListDataItem;
import fr.becpg.repo.regulatory.RequirementType;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;

/**
 * Unit tests for {@link IngRequirementScanner} covering ingredient type filtering and {@code maxi} fallback.
 */
public class IngRequirementScannerTest {

	private static final NodeRef ING_BENZYL = new NodeRef("workspace://SpacesStore/ing-benzyl");
	private static final NodeRef ING_SORBATE = new NodeRef("workspace://SpacesStore/ing-sorbate");
	private static final NodeRef TYPE_FLAVORING = new NodeRef("workspace://SpacesStore/type-flavoring");
	private static final NodeRef TYPE_CARRIER = new NodeRef("workspace://SpacesStore/type-carrier");
	private static final NodeRef TYPE_PRESERVATIVE = new NodeRef("workspace://SpacesStore/type-preservative");

	@Mock
	private AlfrescoRepository<RepositoryEntity> alfrescoRepository;

	@Mock
	private NodeService mlNodeService;

	private IngRequirementScanner scanner;

	private AutoCloseable mocks;

	@Before
	public void setUp() {
		mocks = MockitoAnnotations.openMocks(this);
		scanner = new IngRequirementScanner();
		scanner.setAlfrescoRepository(alfrescoRepository);
		scanner.setMlNodeService(mlNodeService);

		when(mlNodeService.getProperty(ING_BENZYL, BeCPGModel.PROP_CHARACT_NAME)).thenReturn("Benzyl alcohol");
		when(mlNodeService.getProperty(ING_SORBATE, BeCPGModel.PROP_CHARACT_NAME)).thenReturn("Potassium sorbate");
	}

	@After
	public void tearDown() throws Exception {
		mocks.close();
	}

	@Test
	public void ruleWithIngTypesAppliesOnlyToMatchingFunction() {
		IngListDataItem flavorLine = IngListDataItem.build().withIngredient(ING_BENZYL).withQtyPerc(0.8d)
				.withIngTypes(List.of(TYPE_FLAVORING));
		IngListDataItem carrierLine = IngListDataItem.build().withIngredient(ING_BENZYL).withQtyPerc(2.0d)
				.withIngTypes(List.of(TYPE_CARRIER));

		FinishedProductData product = new FinishedProductData();
		product.setIngList(List.of(flavorLine, carrierLine));

		ForbiddenIngListDataItem rule = ForbiddenIngListDataItem.build()
				.withIngs(List.of(ING_BENZYL))
				.withIngTypes(List.of(TYPE_FLAVORING))
				.withQtyPercMaxi(1.0d);
		rule.setReqType(RequirementType.Forbidden);
		rule.setReqMessage(new MLText("Flavoring benzyl alcohol limit exceeded"));

		List<RequirementListDataItem> results = scanner.checkRequirements(product, List.of(specWith(rule)));

		assertTrue(results.isEmpty());
	}

	@Test
	public void ruleWithOnlyIngTypesSumsAllIngredientsOfThatType() {
		IngTypeItem preservativeType = new IngTypeItem();
		preservativeType.setNodeRef(TYPE_PRESERVATIVE);
		IngItem sorbate = new IngItem();
		sorbate.setNodeRef(ING_SORBATE);
		sorbate.setIngType(preservativeType);
		when(alfrescoRepository.findOne(ING_SORBATE)).thenReturn(sorbate);

		IngListDataItem benzylPreservative = IngListDataItem.build().withIngredient(ING_BENZYL).withQtyPerc(0.6d)
				.withIngTypes(List.of(TYPE_PRESERVATIVE));
		IngListDataItem sorbateDefault = IngListDataItem.build().withIngredient(ING_SORBATE).withQtyPerc(0.5d);

		FinishedProductData product = new FinishedProductData();
		product.setIngList(List.of(benzylPreservative, sorbateDefault));

		ForbiddenIngListDataItem rule = ForbiddenIngListDataItem.build()
				.withIngTypes(List.of(TYPE_PRESERVATIVE))
				.withQtyPercMaxi(1.0d);
		rule.setReqType(RequirementType.Forbidden);
		rule.setReqMessage(new MLText("Total preservatives exceeded"));

		List<RequirementListDataItem> results = scanner.checkRequirements(product, List.of(specWith(rule)));

		assertEquals(2, results.size());
		assertEquals(RequirementType.Forbidden, results.get(0).getReqType());
	}

	@Test
	public void maxiQtyPercTypeUsesMaxiWhenSetAndFallsBackToQtyPercWhenNull() {
		IngListDataItem lineWithoutMaxi = IngListDataItem.build().withIngredient(ING_BENZYL).withQtyPerc(1.5d);

		FinishedProductData product = new FinishedProductData();
		product.setIngList(List.of(lineWithoutMaxi));

		ForbiddenIngListDataItem rule = ForbiddenIngListDataItem.build()
				.withIngs(List.of(ING_BENZYL))
				.withQtyPercMaxi(1.0d);
		rule.setReqType(RequirementType.Forbidden);
		rule.setQtyPercType(ReqQtyPercType.Maxi);
		rule.setReqMessage(new MLText("Maxi limit exceeded"));

		List<RequirementListDataItem> fallbackResults = scanner.checkRequirements(product, List.of(specWith(rule)));
		assertEquals(1, fallbackResults.size());

		lineWithoutMaxi.setQtyPerc(0.5d);
		lineWithoutMaxi.setMaxi(1.2d);
		List<RequirementListDataItem> explicitMaxiResults = scanner.checkRequirements(product, List.of(specWith(rule)));
		assertEquals(1, explicitMaxiResults.size());
	}

	private ProductSpecificationData specWith(ForbiddenIngListDataItem rule) {
		ProductSpecificationData spec = new ProductSpecificationData();
		spec.setForbiddenIngList(List.of(rule));
		return spec;
	}

}
