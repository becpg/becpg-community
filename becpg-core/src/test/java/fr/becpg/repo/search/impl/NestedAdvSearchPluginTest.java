package fr.becpg.repo.search.impl;

import java.util.HashMap;
import java.util.Map;

import org.junit.Assert;
import org.junit.Test;

/**
 * Unit tests of the nested criteria a where-used filter sends to {@link NestedAdvSearchPlugin}.
 */
public class NestedAdvSearchPluginTest {

	private static final String COMPO_LIST_PRODUCT = "bcpg:compoListProduct";

	private static final String PRODUCT_STATE_KEY = "nested_bcpg_compoListProduct_prop_bcpg_productState";

	private static final String PRODUCT_STATE_PROPERTY = "prop_bcpg_productState";

	private static final String PRODUCT_STATE_CRITERION = "bcpg:productState";

	private static final String SELECTED_STATES = "=ToValidate,=Valid";

	private final NestedAdvSearchPlugin nestedAdvSearchPlugin = new NestedAdvSearchPlugin();

	@Test
	public void testTheListPropertyMarkerIsNotACriterion() {
		Map<String, String> filter = new HashMap<>();
		filter.put(PRODUCT_STATE_KEY, SELECTED_STATES);
		filter.put(PRODUCT_STATE_KEY + "_isListProperty", "true");

		Map<String, String> criteria = nestedAdvSearchPlugin.extractNested(filter).get(COMPO_LIST_PRODUCT);

		Assert.assertEquals(Map.of(PRODUCT_STATE_PROPERTY, SELECTED_STATES), criteria);
	}

	@Test
	public void testAFilterHoldingOnlyTheListPropertyMarkerIsNotFiltered() {
		Map<String, String> filter = Map.of(PRODUCT_STATE_KEY + "_isListProperty", "true");

		Assert.assertFalse(nestedAdvSearchPlugin.isSearchFiltered(filter));
	}

	@Test
	public void testTheExactMatchOperatorOfAListValueIsKept() {
		Map<String, String> criteria = nestedAdvSearchPlugin.cleanCriteria(Map.of(PRODUCT_STATE_PROPERTY, SELECTED_STATES));

		Assert.assertEquals(SELECTED_STATES, criteria.get(PRODUCT_STATE_CRITERION));
	}

}
