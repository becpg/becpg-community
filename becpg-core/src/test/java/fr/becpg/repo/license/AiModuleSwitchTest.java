package fr.becpg.repo.license;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.Assert;
import org.junit.Test;

import fr.becpg.repo.system.SystemConfigurationService;

/**
 * Unit tests of {@link AiModuleSwitch}: AI stays on unless the instance switches it off.
 */
public class AiModuleSwitchTest {

	private final SystemConfigurationService configuration = mock(SystemConfigurationService.class);

	@Test
	public void aiIsOffOnlyWhenTheInstanceSaysFalse() {
		Assert.assertTrue(AiModuleSwitch.isEnabled(configuration));

		when(configuration.confValue(AiModuleSwitch.CONF_AI_ENABLED)).thenReturn("true");

		Assert.assertTrue(AiModuleSwitch.isEnabled(configuration));

		when(configuration.confValue(AiModuleSwitch.CONF_AI_ENABLED)).thenReturn("FALSE");

		Assert.assertFalse(AiModuleSwitch.isEnabled(configuration));

		when(configuration.confValue(AiModuleSwitch.CONF_AI_ENABLED)).thenReturn("no");

		Assert.assertTrue(AiModuleSwitch.isEnabled(configuration));
	}
}
