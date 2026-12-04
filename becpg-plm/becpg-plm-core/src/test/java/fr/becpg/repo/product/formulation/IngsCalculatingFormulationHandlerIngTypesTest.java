package fr.becpg.repo.product.formulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import fr.becpg.model.PLMModel;
import fr.becpg.repo.helper.AssociationService;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.RawMaterialData;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.ing.IngItem;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.IngListDataItem;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;

/**
 * Unit tests for {@link IngsCalculatingFormulationHandler} covering ingredient type overrides
 * (composite key {@code ing + parent + ingTypes}) and {@code maxi} fallback aggregation.
 */
public class IngsCalculatingFormulationHandlerIngTypesTest {

	private static final NodeRef ING_BENZYL = new NodeRef("workspace://SpacesStore/ing-benzyl");
	private static final NodeRef ING_WATER = new NodeRef("workspace://SpacesStore/ing-water");
	private static final NodeRef TYPE_FLAVORING = new NodeRef("workspace://SpacesStore/type-flavoring");
	private static final NodeRef TYPE_CARRIER = new NodeRef("workspace://SpacesStore/type-carrier");
	private static final NodeRef TYPE_SOLVENT = new NodeRef("workspace://SpacesStore/type-solvent");
	private static final NodeRef RM1_REF = new NodeRef("workspace://SpacesStore/rm-1");
	private static final NodeRef RM2_REF = new NodeRef("workspace://SpacesStore/rm-2");

	@Mock
	private NodeService nodeService;

	@Mock
	private AssociationService associationService;

	@Mock
	private AlfrescoRepository<RepositoryEntity> alfrescoRepository;

	private IngsCalculatingFormulationHandler handler;

	private AutoCloseable mocks;

	@Before
	public void setUp() {
		mocks = MockitoAnnotations.openMocks(this);
		handler = new IngsCalculatingFormulationHandler();
		handler.setNodeService(nodeService);
		handler.setAssociationService(associationService);
		handler.setAlfrescoRepository(alfrescoRepository);

		when(alfrescoRepository.hasDataList(any(RepositoryEntity.class), eq(PLMModel.TYPE_INGLIST))).thenReturn(true);
		when(alfrescoRepository.findOne(ING_BENZYL)).thenReturn(ingItem(ING_BENZYL, "Benzyl alcohol"));
		when(alfrescoRepository.findOne(ING_WATER)).thenReturn(ingItem(ING_WATER, "Water"));
	}

	@After
	public void tearDown() throws Exception {
		mocks.close();
	}

	@Test
	public void sameIngredientWithDifferentIngTypesProducesSeparateLines() {
		RawMaterialData rm1 = rawMaterial(RM1_REF, List.of(
				IngListDataItem.build().withIngredient(ING_BENZYL).withQtyPerc(100d).withIngTypes(List.of(TYPE_FLAVORING))));
		RawMaterialData rm2 = rawMaterial(RM2_REF, List.of(
				IngListDataItem.build().withIngredient(ING_BENZYL).withQtyPerc(100d).withIngTypes(List.of(TYPE_CARRIER))));

		FinishedProductData fp = finishedProduct(List.of(
				compoItem(RM1_REF, 60d, null),
				compoItem(RM2_REF, 40d, null)));

		handler.process(fp);

		assertEquals(2, fp.getIngList().size());
		IngListDataItem first = fp.getIngList().get(0);
		IngListDataItem second = fp.getIngList().get(1);
		assertEquals(List.of(TYPE_FLAVORING), first.getIngTypes());
		assertEquals(60d, first.getQtyPerc(), 0.001d);
		assertEquals(List.of(TYPE_CARRIER), second.getIngTypes());
		assertEquals(40d, second.getQtyPerc(), 0.001d);
	}

	@Test
	public void compoListIngTypesOverridesAllIngredientsOfComponent() {
		RawMaterialData rm1 = rawMaterial(RM1_REF, List.of(
				IngListDataItem.build().withIngredient(ING_BENZYL).withQtyPerc(70d).withIngTypes(List.of(TYPE_FLAVORING)),
				IngListDataItem.build().withIngredient(ING_WATER).withQtyPerc(30d)));

		FinishedProductData fp = finishedProduct(List.of(
				compoItem(RM1_REF, 100d, List.of(TYPE_CARRIER))));

		handler.process(fp);

		assertEquals(2, fp.getIngList().size());
		for (IngListDataItem item : fp.getIngList()) {
			assertEquals(List.of(TYPE_CARRIER), item.getIngTypes());
		}
	}

	@Test
	public void sameIngredientWithSameIngTypesInDifferentOrderMergesIntoOneLine() {
		RawMaterialData rm1 = rawMaterial(RM1_REF, List.of(
				IngListDataItem.build().withIngredient(ING_BENZYL).withQtyPerc(100d)
						.withIngTypes(List.of(TYPE_FLAVORING, TYPE_CARRIER))));
		RawMaterialData rm2 = rawMaterial(RM2_REF, List.of(
				IngListDataItem.build().withIngredient(ING_BENZYL).withQtyPerc(100d)
						.withIngTypes(List.of(TYPE_CARRIER, TYPE_FLAVORING))));

		FinishedProductData fp = finishedProduct(List.of(
				compoItem(RM1_REF, 30d, null),
				compoItem(RM2_REF, 70d, null)));

		handler.process(fp);

		assertEquals(1, fp.getIngList().size());
		assertEquals(100d, fp.getIngList().get(0).getQtyPerc(), 0.001d);
		assertEquals(List.of(TYPE_CARRIER, TYPE_FLAVORING), fp.getIngList().get(0).getIngTypes());
	}

	@Test
	public void reformulationReusesExistingLinesWithoutDuplicating() {
		RawMaterialData rm1 = rawMaterial(RM1_REF, List.of(
				IngListDataItem.build().withIngredient(ING_BENZYL).withQtyPerc(100d).withIngTypes(List.of(TYPE_SOLVENT))));
		FinishedProductData fp = finishedProduct(List.of(compoItem(RM1_REF, 100d, null)));

		handler.process(fp);
		String firstName = fp.getIngList().get(0).getName();

		handler.process(fp);

		assertEquals(1, fp.getIngList().size());
		assertEquals(firstName, fp.getIngList().get(0).getName());
	}

	@Test
	public void maxiFallsBackToQtyPercForComponentsWithoutMaxiWhenAnotherDefinesMaxi() {
		IngListDataItem rm1Ing = IngListDataItem.build().withIngredient(ING_WATER).withQtyPerc(80d);
		rm1Ing.setMaxi(90d);
		IngListDataItem rm1Filler = IngListDataItem.build().withIngredient(ING_BENZYL).withQtyPerc(20d);
		IngListDataItem rm2Ing = IngListDataItem.build().withIngredient(ING_WATER).withQtyPerc(60d);
		IngListDataItem rm2Filler = IngListDataItem.build().withIngredient(ING_BENZYL).withQtyPerc(40d);

		rawMaterial(RM1_REF, List.of(rm1Ing, rm1Filler));
		rawMaterial(RM2_REF, List.of(rm2Ing, rm2Filler));

		FinishedProductData fp = finishedProduct(List.of(
				compoItem(RM1_REF, 50d, null),
				compoItem(RM2_REF, 50d, null)));

		handler.process(fp);

		assertEquals(2, fp.getIngList().size());
		IngListDataItem waterLine = fp.getIngList().stream().filter(i -> ING_WATER.equals(i.getIng())).findFirst().orElseThrow();
		assertEquals(70d, waterLine.getQtyPerc(), 0.001d);
		assertEquals(75d, waterLine.getMaxi(), 0.001d);
	}

	@Test
	public void maxiRemainsNullWhenNoComponentDefinesMaxi() {
		rawMaterial(RM1_REF, List.of(
				IngListDataItem.build().withIngredient(ING_WATER).withQtyPerc(80d),
				IngListDataItem.build().withIngredient(ING_BENZYL).withQtyPerc(20d)));
		rawMaterial(RM2_REF, List.of(
				IngListDataItem.build().withIngredient(ING_WATER).withQtyPerc(60d),
				IngListDataItem.build().withIngredient(ING_BENZYL).withQtyPerc(40d)));

		FinishedProductData fp = finishedProduct(List.of(
				compoItem(RM1_REF, 50d, null),
				compoItem(RM2_REF, 50d, null)));

		handler.process(fp);

		assertEquals(2, fp.getIngList().size());
		IngListDataItem waterLine = fp.getIngList().stream().filter(i -> ING_WATER.equals(i.getIng())).findFirst().orElseThrow();
		assertEquals(70d, waterLine.getQtyPerc(), 0.001d);
		assertNull(waterLine.getMaxi());
	}

	private RawMaterialData rawMaterial(NodeRef nodeRef, List<IngListDataItem> ingList) {
		RawMaterialData rm = new RawMaterialData();
		rm.setNodeRef(nodeRef);
		rm.setIngList(new ArrayList<>(ingList));
		when(alfrescoRepository.findOne(nodeRef)).thenReturn(rm);
		return rm;
	}

	private FinishedProductData finishedProduct(List<CompoListDataItem> compoList) {
		FinishedProductData fp = new FinishedProductData();
		fp.getCompoListView().setCompoList(new ArrayList<>(compoList));
		fp.setIngList(new ArrayList<>());
		return fp;
	}

	private CompoListDataItem compoItem(NodeRef productRef, Double qtyKg, List<NodeRef> ingTypes) {
		CompoListDataItem item = CompoListDataItem.build()
				.withProduct(productRef)
				.withQty(qtyKg)
				.withQtyUsed(qtyKg)
				.withUnit(ProductUnit.kg);
		if (ingTypes != null) {
			item.setIngTypes(new ArrayList<>(ingTypes));
		}
		return item;
	}

	private IngItem ingItem(NodeRef nodeRef, String name) {
		IngItem ing = new IngItem();
		ing.setNodeRef(nodeRef);
		ing.setCharactName(name);
		return ing;
	}

}
