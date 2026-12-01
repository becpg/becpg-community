package fr.becpg.repo.product.formulation.ecobalyse;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Unit tests of the resolution of an Ecobalyse code against the bundled reference.
 */
public class EcobalyseIngredientServiceTest {

	private static final String SOFT_WHEAT_ALIAS = "soft-wheat-fr";

	private static final String SOFT_WHEAT_ID = "38788025-a65e-4edf-a92f-aab0b89b0d61";

	/** The French name the reference publishes for soft-wheat-fr */
	private static final String SOFT_WHEAT_LABEL = "Blé tendre FR";

	private final EcobalyseIngredientService service = new EcobalyseIngredientService();

	@Test
	public void codeResolvesByAlias() {
		assertEquals(SOFT_WHEAT_ID, service.findByCode(SOFT_WHEAT_ALIAS).orElseThrow().getId());
	}

	@Test
	public void codeResolvesByIdentifier() {
		assertEquals(SOFT_WHEAT_ALIAS, service.findByCode(SOFT_WHEAT_ID).orElseThrow().getAlias());
	}

	@Test
	public void codeResolvesByName() {
		assertEquals(SOFT_WHEAT_ALIAS, service.findByCode(SOFT_WHEAT_LABEL).orElseThrow().getAlias());
	}

	@Test
	public void nameIsMatchedIgnoringCaseAndSurroundingSpaces() {
		assertEquals(SOFT_WHEAT_ALIAS, service.findByCode("  blé TENDRE fr ").orElseThrow().getAlias());
	}

	@Test
	public void unknownCodeResolvesToNothing() {
		assertTrue(service.findByCode("not-an-ingredient").isEmpty());
	}

	@Test
	public void namesAreNotListedAmongTheCodes() {
		assertNull(service.getIngredients().get(SOFT_WHEAT_LABEL));
	}

}
