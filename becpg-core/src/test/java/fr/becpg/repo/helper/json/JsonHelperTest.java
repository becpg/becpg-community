package fr.becpg.repo.helper.json;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.util.List;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Test;

import fr.becpg.repo.search.CriterionValues;

/**
 * Unit tests of the reading of the advanced search criteria.
 */
public class JsonHelperTest {

    private static final String DATATYPE = "datatype";
    private static final String PRODUCT_STATE = "prop_bcpg_productState";

    @Test
    public void aStringCriterionIsKeptAsItIs() {
        Map<String, String> criteria = JsonHelper.extractCriteria(new JSONObject("{\"datatype\":\"bcpg:finishedProduct\",\"prop_bcpg_productState\":\"Valid\"}"));

        assertEquals("bcpg:finishedProduct", criteria.get(DATATYPE));
        assertEquals("Valid", criteria.get(PRODUCT_STATE));
    }

    @Test
    public void anArrayCriterionJoinsItsValues() {
        Map<String, String> criteria = JsonHelper.extractCriteria(new JSONObject("{\"prop_bcpg_productState\":[\"Valid\",\"ToValidate\"]}"));

        assertEquals(List.of("Valid", "ToValidate"), CriterionValues.split(criteria.get(PRODUCT_STATE)));
    }

    @Test
    public void anEmptyArrayGivesNoCriterion() {
        Map<String, String> criteria = JsonHelper.extractCriteria(new JSONObject("{\"prop_bcpg_productState\":[]}"));

        assertFalse(criteria.containsKey(PRODUCT_STATE));
    }
}
