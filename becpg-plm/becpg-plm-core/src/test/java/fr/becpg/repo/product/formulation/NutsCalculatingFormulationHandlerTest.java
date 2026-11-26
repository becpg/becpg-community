package fr.becpg.repo.product.formulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.model.PLMModel;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.LogisticUnitData;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;

/**
 * Unit tests of the products the nutrient formulation applies to (#37189) and of the method it writes on formulated
 * nutrients (#38849).
 */
public class NutsCalculatingFormulationHandlerTest {

	private static final NodeRef PRODUCT = new NodeRef("workspace://SpacesStore/product");

	private static final String STANDARD_FORMULATION_METHOD_CODE = "Formulation";

	private final NutsCalculatingFormulationHandler handler = new NutsCalculatingFormulationHandler();

	private AlfrescoRepository<RepositoryEntity> alfrescoRepository;

	@Before
	@SuppressWarnings("unchecked")
	public void setUp() {
		alfrescoRepository = mock(AlfrescoRepository.class);
		handler.setAlfrescoRepository(alfrescoRepository);
	}

	@Test
	public void logisticUnitWithoutNutrientListIsNotFormulated() {
		assertFalse(handler.accept(saved(LogisticUnitData.build())));
	}

	@Test
	public void logisticUnitWithNutrientListIsFormulated() {
		givenNutrientListExists();

		assertTrue(handler.accept(saved(LogisticUnitData.build())));
	}

	@Test
	public void finishedProductWithoutNutrientListKeepsBeingFormulated() {
		assertTrue(handler.accept(saved(new FinishedProductData())));
	}

	@Test
	public void formulatedMethodIsTheStandardListCodeWithoutAnyMessageBundle() {
		assertEquals(STANDARD_FORMULATION_METHOD_CODE, NutsCalculatingFormulationHandler.NUT_FORMULATED);
	}

	private void givenNutrientListExists() {
		when(alfrescoRepository.hasDataList(any(RepositoryEntity.class), eq(PLMModel.TYPE_NUTLIST))).thenReturn(true);
	}

	private static ProductData saved(ProductData product) {
		product.setNodeRef(PRODUCT);
		product.setNutList(new ArrayList<>());
		return product;
	}
}
