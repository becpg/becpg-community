package fr.becpg.web.theme;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Optional;
import java.util.Set;

import org.junit.Test;

/**
 * Unit tests of the theme resolution order.
 */
public class ThemeResolverTest {

	private static final String GLOBAL = "ember-light";

	private static final String SITE = "magoani";

	private static final String USER = "becpg";

	private static final String REMOVED = "removed-theme";

	private final ThemeResolver resolver = new ThemeResolver(Set.of(GLOBAL, SITE, USER)::contains);

	@Test
	public void imposedGlobalThemeWinsOverEverything() {
		assertEquals(Optional.of(GLOBAL), resolver.resolve(new ThemeSettings(GLOBAL, true, SITE, true, USER)));
	}

	@Test
	public void imposedSiteThemeWinsOverTheUserChoice() {
		assertEquals(Optional.of(SITE), resolver.resolve(new ThemeSettings(GLOBAL, false, SITE, true, USER)));
	}

	@Test
	public void siteFollowingTheApplicationImposesTheGlobalTheme() {
		assertEquals(Optional.of(GLOBAL), resolver.resolve(new ThemeSettings(GLOBAL, false, "", true, USER)));
	}

	@Test
	public void userChoiceWinsOverSiteAndGlobalThemes() {
		assertEquals(Optional.of(USER), resolver.resolve(new ThemeSettings(GLOBAL, false, SITE, false, USER)));
	}

	@Test
	public void siteThemeAppliesWithoutUserChoice() {
		assertEquals(Optional.of(SITE), resolver.resolve(new ThemeSettings(GLOBAL, false, SITE, false, "")));
	}

	@Test
	public void globalThemeAppliesOutsideASite() {
		assertEquals(Optional.of(GLOBAL), resolver.resolve(new ThemeSettings(GLOBAL, false, null, false, null)));
	}

	@Test
	public void removedUserThemeFallsBackToTheSiteTheme() {
		assertEquals(Optional.of(SITE), resolver.resolve(new ThemeSettings(GLOBAL, false, SITE, false, REMOVED)));
	}

	@Test
	public void imposedButRemovedGlobalThemeLetsTheNextSettingApply() {
		assertEquals(Optional.of(USER), resolver.resolve(new ThemeSettings(REMOVED, true, SITE, false, USER)));
	}

	@Test
	public void noInstalledThemeGivesNothing() {
		assertTrue(resolver.resolve(new ThemeSettings(null, false, null, false, REMOVED)).isEmpty());
	}
}
