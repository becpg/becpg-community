package fr.becpg.repo.system;

/**
 * The keys of the system configuration that several classes read: each is declared once, here, so that its readers
 * cannot drift apart. A key read by one class only stays a private constant of that class.
 */
public final class SystemConfigurationKeys {

	/**
	 * Instance-wide switch of the AI module. An instance that did not subscribe to AI sets it to {@code false}: the
	 * interface then shows no AI element and the repository answers no AI call. Any other value, or none, leaves AI
	 * on: read it with {@code true} as the default.
	 */
	public static final String AI_ENABLED = "beCPG.ai.enabled";

	private SystemConfigurationKeys() {
	}
}
