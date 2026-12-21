package fr.becpg.repo.system;

import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.Assert;
import org.junit.Test;

/**
 * Unit tests of the boolean reading of a configuration value: {@code true} and {@code false} are read whatever their
 * case, and anything else, or nothing, gives the default the caller names.
 */
public class SystemConfigurationServiceTest {

	private static final String KEY = "beCPG.some.switch";

	private final SystemConfigurationService configuration = mock(SystemConfigurationService.class, CALLS_REAL_METHODS);

	@Test
	public void readsTrueWhateverItsCase() {
		when(configuration.confValue(KEY)).thenReturn("TRUE");

		Assert.assertTrue(configuration.confBooleanValue(KEY, false));
	}

	@Test
	public void readsFalseWhateverItsCase() {
		when(configuration.confValue(KEY)).thenReturn("False");

		Assert.assertFalse(configuration.confBooleanValue(KEY, true));
	}

	@Test
	public void readsAValueSurroundedBySpaces() {
		when(configuration.confValue(KEY)).thenReturn(" false ");

		Assert.assertFalse(configuration.confBooleanValue(KEY, true));
	}

	@Test
	public void givesTheDefaultWhenTheValueIsNotSet() {
		Assert.assertTrue(configuration.confBooleanValue(KEY, true));
		Assert.assertFalse(configuration.confBooleanValue(KEY, false));
	}

	@Test
	public void givesTheDefaultWhenTheValueIsBlank() {
		when(configuration.confValue(KEY)).thenReturn(" ");

		Assert.assertTrue(configuration.confBooleanValue(KEY, true));
		Assert.assertFalse(configuration.confBooleanValue(KEY, false));
	}

	@Test
	public void givesTheDefaultWhenTheValueIsNeitherTrueNorFalse() {
		when(configuration.confValue(KEY)).thenReturn("no");

		Assert.assertTrue(configuration.confBooleanValue(KEY, true));
		Assert.assertFalse(configuration.confBooleanValue(KEY, false));
	}
}
