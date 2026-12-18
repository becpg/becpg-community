package fr.becpg.repo.license;

import fr.becpg.repo.system.SystemConfigurationService;

/**
 * The instance-wide switch of the AI module, {@code beCPG.ai.enabled}. An instance that did not subscribe to AI sets
 * it to {@code false}: the interface then shows no AI element and the repository starts no AI suggestion. Any other
 * value, or none, leaves AI on.
 */
public final class AiModuleSwitch {

	/** Configuration key of the switch. */
	public static final String CONF_AI_ENABLED = "beCPG.ai.enabled";

	private AiModuleSwitch() {
	}

	/**
	 * Tells whether AI is switched on for the instance.
	 *
	 * @param systemConfigurationService the configuration of the instance
	 * @return false only when {@code beCPG.ai.enabled} is {@code false}
	 */
	public static boolean isEnabled(SystemConfigurationService systemConfigurationService) {
		return !Boolean.FALSE.toString().equalsIgnoreCase(systemConfigurationService.confValue(CONF_AI_ENABLED));
	}
}
