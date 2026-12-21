package fr.becpg.repo.system;

import java.util.List;

/**
 * <p>SystemConfigurationService interface.</p>
 *
 * @author matthieu
 * Store/Get system prop value in database
 * @version $Id: $Id
 */
public interface SystemConfigurationService {

	/**
	 * <p>listValue.</p>
	 *
	 * @param propKey a {@link java.lang.String} object
	 * @return a {@link java.util.List} object
	 */
	List<String> listValue(String propKey);

	/**
	 * <p>confValue.</p>
	 *
	 * @param propKey a {@link java.lang.String} object
	 * @return a {@link java.lang.String} object
	 */
	String confValue(String propKey);	

	/**
	 * Reads a configuration value as a boolean.
	 *
	 * @param propKey the key of the configuration value
	 * @param defaultValue the answer when the value is not set, blank, or neither {@code true} nor {@code false}
	 * @return the value when it is {@code true} or {@code false}, whatever its case, the default otherwise
	 */
	default boolean confBooleanValue(String propKey, boolean defaultValue) {
		String value = confValue(propKey);
		if (value == null) {
			return defaultValue;
		}
		String trimmedValue = value.trim();
		if (Boolean.TRUE.toString().equalsIgnoreCase(trimmedValue)) {
			return true;
		}
		return !Boolean.FALSE.toString().equalsIgnoreCase(trimmedValue) && defaultValue;
	}
	/**
	 * <p>resetConfValue.</p>
	 *
	 * @param propKey a {@link java.lang.String} object
	 */
	void resetConfValue(String propKey);	
	/**
	 * <p>updateConfValue.</p>
	 *
	 * @param propKey a {@link java.lang.String} object
	 * @param value a {@link java.lang.String} object
	 */
	void updateConfValue(String propKey, String value);
	
	
	
}
