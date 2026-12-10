package fr.becpg.web.theme;

import static org.junit.Assert.assertEquals;

import org.json.simple.parser.ParseException;
import org.junit.Test;

/**
 * Unit tests of the reading of the display preferences answered by the repository.
 */
public class UserDisplayPreferencesTest {

	@Test
	public void readsThemeAndColorScheme() throws ParseException {
		UserDisplayPreferences preferences = UserDisplayPreferences.fromJson("{\"fr\":{\"becpg\":{\"ui\":{\"theme\":\"becpg\",\"colorScheme\":\"dark\"}}}}");
		assertEquals(new UserDisplayPreferences("becpg", ColorScheme.DARK), preferences);
	}

	@Test
	public void missingBranchMeansNoPreference() throws ParseException {
		assertEquals(UserDisplayPreferences.NONE, UserDisplayPreferences.fromJson("{\"org\":{\"alfresco\":{}}}"));
	}

	@Test
	public void unknownColorSchemeFallsBackToLight() throws ParseException {
		UserDisplayPreferences preferences = UserDisplayPreferences.fromJson("{\"fr\":{\"becpg\":{\"ui\":{\"colorScheme\":\"sepia\"}}}}");
		assertEquals(new UserDisplayPreferences("", ColorScheme.LIGHT), preferences);
	}
}
