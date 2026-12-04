package fr.becpg.repo.report.entity.impl;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.alfresco.service.cmr.repository.NodeRef;

import fr.becpg.repo.report.entity.EntityReportData;
import fr.becpg.repo.report.entity.impl.DefaultEntityReportExtractor.DefaultExtractorContextCallBack;
import org.dom4j.Element;

/**
 * <p>DefaultExtractorContext class.</p>
 *
 * @author matthieu
 */
public class DefaultExtractorContext {

	private static final String ROOT_ENTITY_PREFIX = "entity_";
	private static final Pattern ASSOC_NAMES_SEPARATOR = Pattern.compile("[,;\\s]+");

	boolean isInDataListContext = false;

	Map<String, String> preferences;
	Map<String, Boolean> cache = HashMap.newHashMap(4);

	Set<NodeRef> extractedNodes = new HashSet<>();
	Set<NodeRef> extractedImages = new HashSet<>();

	EntityReportData reportData = new EntityReportData();

	private boolean isInfiniteLoop = false;
	private NodeRef rootNodeRef;
	private Set<String> filteredParams = new HashSet<>();
	private String reportKindCode = "";

	/**
	 * <p>Constructor for DefaultExtractorContext.</p>
	 *
	 * @param preferences a {@link java.util.Map} object
	 */
	public DefaultExtractorContext(Map<String, String> preferences) {
		this(preferences, null);
	}

	/**
	 * <p>Constructor for DefaultExtractorContext.</p>
	 *
	 * @param preferences a {@link java.util.Map} object
	 * @param rootNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	public DefaultExtractorContext(Map<String, String> preferences, NodeRef rootNodeRef) {
		super();
		this.preferences = preferences;
		this.rootNodeRef = rootNodeRef;
	}

	/**
	 * <p>Getter for the field <code>rootNodeRef</code>.</p>
	 *
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	public NodeRef getRootNodeRef() {
		return rootNodeRef;
	}

	/**
	 * <p>Setter for the field <code>rootNodeRef</code>.</p>
	 *
	 * @param rootNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	public void setRootNodeRef(NodeRef rootNodeRef) {
		this.rootNodeRef = rootNodeRef;
	}
	
	/**
	 * <p>setInfiniteLoop.</p>
	 *
	 * @param isInfiniteLoop a boolean
	 */
	public void setInfiniteLoop(boolean isInfiniteLoop) {
		this.isInfiniteLoop = isInfiniteLoop;
	}

	/**
	 * <p>Getter for the field <code>cache</code>.</p>
	 *
	 * @return a {@link java.util.Map} object
	 */
	public Map<String, Boolean> getCache() {
		return cache;
	}

	/**
	 * <p>Getter for the field <code>preferences</code>.</p>
	 *
	 * @return a {@link java.util.Map} object
	 */
	public Map<String, String> getPreferences() {
		return preferences;
	}

	/**
	 * <p>Getter for the field <code>extractedNodes</code>.</p>
	 *
	 * @return a {@link java.util.Set} object
	 */
	public Set<NodeRef> getExtractedNodes() {
		return extractedNodes;
	}

	
	/**
	 * <p>Getter for the field <code>extractedImages</code>.</p>
	 *
	 * @return a {@link java.util.Set} object
	 */
	public Set<NodeRef> getExtractedImages() {
		return extractedImages;
	}

	/**
	 * <p>Getter for the field <code>reportData</code>.</p>
	 *
	 * @return a {@link fr.becpg.repo.report.entity.EntityReportData} object
	 */
	public EntityReportData getReportData() {
		return reportData;
	}

	/**
	 * <p>prefsContains.</p>
	 *
	 * @param key a {@link java.lang.String} object
	 * @param defaultValue a {@link java.lang.String} object
	 * @param query a {@link java.lang.String} object
	 * @return a boolean
	 */
	public boolean prefsContains(String key, String defaultValue, String query) {
		if (((defaultValue != null) && defaultValue.contains(query))
				|| (preferences.containsKey(key) && preferences.get(key).contains(query))) {
			return true;
		}

		return false;
	}

	/**
	 * Tells whether an association is listed in the system configuration or in the report preferences.
	 * Both sources are tested independently, so report preferences add to the system configuration
	 * instead of replacing it. Names are matched exactly, separated by commas, semicolons or blanks.
	 * A name prefixed with <code>entity_</code> only matches on the root entity of the report, at the
	 * first level: the root reached again through a deeper association no longer counts as the root,
	 * otherwise its <code>entity_</code> associations would be extracted once more.
	 *
	 * @param key the preference key, e.g. assocsToExtract
	 * @param defaultValue the system configuration value
	 * @param prefixedAssocName the prefixed association name, e.g. bcpg:plants
	 * @param nodeRef the node the association is read from
	 * @return true if the association must be extracted on this node
	 */
	public boolean prefsContainsAssoc(String key, String defaultValue, String prefixedAssocName, NodeRef nodeRef) {
		boolean isRoot = (rootNodeRef != null) && rootNodeRef.equals(nodeRef) && extractedNodes.isEmpty();
		return listsAssoc(defaultValue, prefixedAssocName, isRoot) || listsAssoc(preferences.get(key), prefixedAssocName, isRoot);
	}

	private static boolean listsAssoc(String assocNames, String prefixedAssocName, boolean isRoot) {
		if ((assocNames == null) || assocNames.isBlank()) {
			return false;
		}
		for (String token : ASSOC_NAMES_SEPARATOR.split(assocNames.trim())) {
			if (token.equals(prefixedAssocName) || (isRoot && token.equals(ROOT_ENTITY_PREFIX + prefixedAssocName))) {
				return true;
			}
		}
		return false;
	}

	/**
	 * <p>multiPrefsEquals.</p>
	 *
	 * @param key a {@link java.lang.String} object
	 * @param defaultValue a {@link java.lang.String} object
	 * @param query a {@link java.lang.String} object
	 * @return a boolean
	 */
	public boolean multiPrefsEquals(String key, String defaultValue, String query) {
		if (((defaultValue != null) && Arrays.asList(defaultValue.split(",")).contains(query))
				|| (preferences.containsKey(key) && Arrays.asList(preferences.get(key).split(",")).contains(query))) {
			return true;
		}

		return false;
	}

	/**
	 * <p>isPrefOn.</p>
	 *
	 * @param key a {@link java.lang.String} object
	 * @param defaultValue a {@link java.lang.Boolean} object
	 * @return a boolean
	 */
	public boolean isPrefOn(String key, Boolean defaultValue) {
		if (Boolean.TRUE.equals(defaultValue)
				|| (preferences.containsKey(key) && "true".equalsIgnoreCase(preferences.get(key)))) {
			return true;
		}

		return false;
	}

	/**
	 * <p>getPrefValue.</p>
	 *
	 * @param key a {@link java.lang.String} object
	 * @param defaultValue a {@link java.lang.String} object
	 * @return a {@link java.lang.String} object
	 */
	public String getPrefValue(String key, String defaultValue) {

		if (preferences.containsKey(key)) {
			return preferences.get(key);
		}

		return defaultValue;
	}

	/**
	 * <p>isNotEmptyPrefs.</p>
	 *
	 * @param key a {@link java.lang.String} object
	 * @param defaultValue a {@link java.lang.String} object
	 * @return a boolean
	 */
	public boolean isNotEmptyPrefs(String key, String defaultValue) {
		if (((defaultValue != null) && !defaultValue.isEmpty())
				|| (preferences.containsKey(key) && !preferences.get(key).isEmpty())) {
			return true;
		}

		return false;
	}

	/**
	 * <p>isInDataListContext.</p>
	 *
	 * @return a boolean
	 */
	public boolean isInDataListContext() {
		return isInDataListContext;
	}

	/**
	 * <p>doInDataListContext.</p>
	 *
	 * @param callBack a {@link fr.becpg.repo.report.entity.impl.DefaultEntityReportExtractor.DefaultExtractorContextCallBack} object
	 */
	public void doInDataListContext(DefaultExtractorContextCallBack callBack) {
		try {
			isInDataListContext = true;
			callBack.run();
		} finally {
			isInDataListContext = false;
		}

	}

	/**
	 * <p>isInfiniteLoop.</p>
	 *
	 * @return a boolean
	 */
	public boolean isInfiniteLoop() {
		return isInfiniteLoop;
	}

	public Set<String> getFilteredParams() {
		return filteredParams;
	}

	public void setFilteredParams(Set<String> filteredParams) {
		this.filteredParams = filteredParams;
	}

	public String getReportKindCode() {
		if (reportKindCode == null || reportKindCode.isEmpty()) {
			reportKindCode = preferences != null ? preferences.getOrDefault("reportKindCode", "") : "";
		}
		return reportKindCode;
	}

	public void setReportKindCode(String reportKindCode) {
		this.reportKindCode = reportKindCode;
	}

	public boolean isFilteredParam(String name) {
		return filteredParams != null && filteredParams.contains(name);
	}

	private Map<String, Element> productDataCache = new HashMap<>();

	public Element getCachedProductData(String cacheKey) {
		Element cached = productDataCache.get(cacheKey);
		return cached != null ? (Element) cached.clone() : null;
	}

	public void cacheProductData(String cacheKey, Element elt) {
		if (elt != null) {
			productDataCache.put(cacheKey, (Element) elt.clone());
		}
	}

}
