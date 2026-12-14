package fr.becpg.repo.product.formulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.RawMaterialData;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.LCAListDataItem;
import fr.becpg.repo.product.formulation.ecobalyse.EcobalyseComplementsCalculator;
import fr.becpg.repo.product.formulation.ecobalyse.EcobalyseImpactProvider;

/**
 * Unit tests of the Ecobalyse hooks of the LCA formulation.
 */
public class LCACalculatingFormulationHandlerTest {

	private static final String ECOBALYSE_METHOD = "Ecobalyse";

	private static final double IMPORTED_SCORE = 120d;

	private static final NodeRef COMPONENT = new NodeRef("workspace://SpacesStore/component");

	private final EcobalyseComplementsCalculator complementsCalculator = mock(EcobalyseComplementsCalculator.class);

	private final EcobalyseImpactProvider impactProvider = mock(EcobalyseImpactProvider.class);

	private final LCACalculatingFormulationHandler handler = new LCACalculatingFormulationHandler();

	@Before
	public void setUp() {
		handler.setEcobalyseComplementsCalculator(complementsCalculator);
		handler.setEcobalyseImpactProvider(impactProvider);
	}

	@Test
	public void productWithACompositionGetsItsComplementsWhateverItsImportedMethod() {
		FinishedProductData product = new FinishedProductData();
		product.setLcaScoreMethod(ECOBALYSE_METHOD);
		product.withCompoList(new ArrayList<>(List.of(CompoListDataItem.build().withProduct(COMPONENT).withQty(1d))));

		handler.afterProcess(product);

		verify(complementsCalculator).addComplements(product);
	}

	@Test
	public void importedScoreOfAProductWithoutCompositionIsKept() {
		RawMaterialData rawMaterial = new RawMaterialData();
		rawMaterial.setLcaScoreMethod(ECOBALYSE_METHOD);
		rawMaterial.setLcaScore(IMPORTED_SCORE);

		handler.afterProcess(rawMaterial);

		verify(complementsCalculator, never()).addComplements(any());
		assertEquals(IMPORTED_SCORE, rawMaterial.getLcaScore(), 0d);
	}

	@Test
	public void componentImpactsComeFromTheEcobalyseProvider() {
		RawMaterialData component = new RawMaterialData();
		List<LCAListDataItem> impacts = new ArrayList<>();
		when(impactProvider.getLcaList(component)).thenReturn(impacts);

		assertSame(impacts, handler.getComponentDataListVisited(component));
	}

}
