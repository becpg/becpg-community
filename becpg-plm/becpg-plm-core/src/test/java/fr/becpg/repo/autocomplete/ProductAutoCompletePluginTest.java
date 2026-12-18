package fr.becpg.repo.autocomplete;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Unit tests of the state ranking of {@link ProductAutoCompletePlugin}: among equally relevant products, the valid
 * ones are suggested first.
 */
public class ProductAutoCompletePluginTest {

	@Test
	public void validComesBeforeToValidateBeforeSimulation() {
		assertEquals(0, ProductAutoCompletePlugin.rankOfState("Valid"));
		assertEquals(1, ProductAutoCompletePlugin.rankOfState("ToValidate"));
		assertEquals(2, ProductAutoCompletePlugin.rankOfState("Simulation"));
	}

	@Test
	public void otherOrMissingStateComesLast() {
		assertEquals(3, ProductAutoCompletePlugin.rankOfState("Refused"));
		assertEquals(3, ProductAutoCompletePlugin.rankOfState(null));
	}
}
