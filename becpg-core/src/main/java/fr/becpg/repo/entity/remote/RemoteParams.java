package fr.becpg.repo.entity.remote;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import org.alfresco.service.namespace.NamespaceException;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * <p>RemoteParams class.</p>
 *
 * @author matthieu
 */
public class RemoteParams {

	//Export

	/** Constant <code>PARAM_APPEND_CODE="appendCode"</code> */
	public static final String PARAM_APPEND_CODE = "appendCode";

	/** Constant <code>PARAM_APPEND_ERP_CODE="appendErpCode"</code> */
	public static final String PARAM_APPEND_ERP_CODE = "appendErpCode";

	/** Constant <code>PARAM_APPEND_MLTEXT_CONSTRAINT="appendMlTextConstraint"</code> */
	public static final String PARAM_APPEND_MLTEXT_CONSTRAINT = "appendMlTextConstraint";

	/** Constant <code>PARAM_APPEND_NODEREF="appendNodeRef"</code> */
	public static final String PARAM_APPEND_NODEREF = "appendNodeRef";

	/** Constant <code>PARAM_UPDATE_ENTITY_NODEREFS="updateEntityNodeRefs"</code> */
	public static final String PARAM_UPDATE_ENTITY_NODEREFS = "updateEntityNodeRefs";

	/** Constant <code>PARAM_REPLACE_HISTORY_NODEREFS="replaceHistoryNodeRefs"</code> */
	public static final String PARAM_REPLACE_HISTORY_NODEREFS = "replaceHistoryNodeRefs";
	
	/** Constant <code>PARAM_APPEND_CONTENT="appendContent"</code> */
	public static final String PARAM_APPEND_CONTENT = "appendContent";

	/**
	 * Constant <code>PARAM_APPEND_PARENT="appendParent"</code>
	 * <p>
	 * Opt-in flag, <b>OFF by default</b>: when set, the JSON serialisation of a listing row
	 * ({@link fr.becpg.repo.entity.remote.extractor.RemoteJSONContext.JsonVisitNodeType#ENTITY_LIST})
	 * also carries its primary parent ({@code parent} + {@code path}) and, for a datalist item, the
	 * nodeRef of the entity owning the list ({@code entityId}). Left unset the output is unchanged.
	 */
	public static final String PARAM_APPEND_PARENT = "appendParent";

	/** Constant <code>PARAM_IS_INITIAL_VERSION="isInitialVersion"</code> */
	public static final String PARAM_IS_INITIAL_VERSION = "isInitialVersion";

	//Import

	/** Constant <code>PARAM_REPLACE_EXISTING_LISTS="replaceExistingLists"</code> */
	public static final String PARAM_REPLACE_EXISTING_LISTS = "replaceExistingLists";

	/** Constant <code>PARAM_DATALISTS_TO_REPLACE="dataListsToReplace"</code> */
	public static final String PARAM_DATALISTS_TO_REPLACE = "dataListsToReplace";

	/**
	 * Constant <code>PARAM_KEEP_DATALIST_NAMES="keepDataListNames"</code>
	 * <p>
	 * Opt-in flag, <b>OFF by default</b>: when set, a datalist created by the import keeps the name given
	 * by its key ({@code type|listName}), so that two lists of the same type, such as {@code surveyList}
	 * and {@code surveyList@1}, stay apart. Left unset, a new named list is renamed after its type, as
	 * before. Set when an entity is restored from the JSON of one of its versions.
	 */
	public static final String PARAM_KEEP_DATALIST_NAMES = "keepDataListNames";

	/** Constant <code>PARAM_FAIL_ON_ASSOC_NOT_FOUND="failOnAssociationNotFound"</code> */
	public static final String PARAM_FAIL_ON_ASSOC_NOT_FOUND = "failOnAssociationNotFound";

	/** Constant <code>PARAM_IGNORE_PATH_FOR_SEARCH="ignorePathOnSearch"</code> */
	public static final String PARAM_IGNORE_PATH_FOR_SEARCH = "ignorePathOnSearch";

	/** Constant <code>PARAM_APPEND_MLTEXT="appendMlText"</code> */
	public static final String PARAM_APPEND_MLTEXT = "appendMlText";
	
	/** Constant <code>PARAM_APPEND_NESTED_DATALIST_TYPE="appendNestedDataListType"</code> */
	public static final String PARAM_APPEND_NESTED_DATALIST_TYPE = "appendNestedDataListType";

	/** Constant <code>PARAM_APPEND_REPORT_PROPS="appendReportProps"</code> */
	public static final String PARAM_APPEND_REPORT_PROPS = "appendReportProps";

	private RemoteEntityFormat format;

	private JSONObject jsonParams;

	private boolean appendParent = false;

	private boolean enforceFieldSecurity = false;

	private Set<QName> filteredProperties = new HashSet<>();
	private Set<QName> ignoredFields = new HashSet<>();
	private Set<String> filteredLists = new HashSet<>();
	private Map<QName, Set<QName>> filteredAssocProperties = new HashMap<>();
	
	/**
	 * <p>Constructor for RemoteParams.</p>
	 *
	 * @param format a {@link fr.becpg.repo.entity.remote.RemoteEntityFormat} object
	 */
	public RemoteParams(RemoteEntityFormat format) {
		this.format = format;
	}

	/**
	 * <p>Getter for the field <code>format</code>.</p>
	 *
	 * @return a {@link fr.becpg.repo.entity.remote.RemoteEntityFormat} object
	 */
	public RemoteEntityFormat getFormat() {
		return format;
	}

	/**
	 * <p>Setter for the field <code>jsonParams</code>.</p>
	 *
	 * @param jsonParams a {@link org.json.JSONObject} object
	 */
	public void setJsonParams(JSONObject jsonParams) {
		this.jsonParams = jsonParams;
	}


	/**
	 * <p>isAppendParent.</p>
	 *
	 * Whether the parent of a listing row should be serialized, see {@link #PARAM_APPEND_PARENT}.
	 * Defaults to <code>false</code> so that the output stays unchanged for every existing consumer.
	 *
	 * @return a boolean
	 */
	public boolean isAppendParent() {
		return appendParent;
	}

	/**
	 * <p>Setter for the field <code>appendParent</code>.</p>
	 *
	 * @param appendParent a boolean
	 */
	public void setAppendParent(boolean appendParent) {
		this.appendParent = appendParent;
	}

	/**
	 * Whether the fields hidden from the current user by a security rule are left out of the export.
	 * <p>
	 * Set only by the remote export webscripts, never from the request: the same export also feeds the
	 * version archive and the backup taken before a deletion, which must keep every field whoever
	 * triggers them. Defaults to <code>false</code>.
	 *
	 * @return a boolean
	 */
	public boolean isEnforceFieldSecurity() {
		return enforceFieldSecurity;
	}

	/**
	 * <p>Setter for the field <code>enforceFieldSecurity</code>.</p>
	 *
	 * @param enforceFieldSecurity a boolean
	 */
	public void setEnforceFieldSecurity(boolean enforceFieldSecurity) {
		this.enforceFieldSecurity = enforceFieldSecurity;
	}

	/**
	 * <p>Getter for the field <code>filteredAssocProperties</code>.</p>
	 *
	 * @return a {@link java.util.Map} object
	 */
	public Map<QName, Set<QName>> getFilteredAssocProperties() {
		return filteredAssocProperties;
	}

	/**
	 * <p>Getter for the field <code>jsonParams</code>.</p>
	 *
	 * @return a {@link org.json.JSONObject} object
	 */
	public JSONObject getJsonParams() {
		return jsonParams;
	}

	/**
	 * <p>Getter for the field <code>filteredProperties</code>.</p>
	 *
	 * @return a {@link java.util.Set} object
	 */
	public Set<QName> getFilteredProperties() {
		return filteredProperties;
	}

	/**
	 * <p>Getter for the field <code>ignoredFields</code>.</p>
	 *
	 * @return a {@link java.util.Set} object
	 */
	public Set<QName> getIgnoredFields() {
		return ignoredFields;
	}

	/**
	 * <p>Getter for the field <code>filteredLists</code>.</p>
	 *
	 * @return a {@link java.util.Set} object
	 */
	public Set<String> getFilteredLists() {
		return filteredLists;
	}
	
	/**
	 * <p>Setter for the field <code>filteredProperties</code>.</p>
	 *
	 * @param filteredProperties a {@link java.util.Set} object
	 */
	public void setFilteredProperties(Set<QName> filteredProperties) {
		this.filteredProperties = filteredProperties;
	}

	/**
	 * <p>Setter for the field <code>filteredLists</code>.</p>
	 *
	 * @param filteredLists a {@link java.util.Set} object
	 */
	public void setFilteredLists(Set<String> filteredLists) {
		this.filteredLists = filteredLists;
	}

	/**
	 * <p>Setter for the field <code>filteredAssocProperties</code>.</p>
	 *
	 * @param filteredAssocProperties a {@link java.util.Map} object
	 */
	public void setFilteredAssocProperties(Map<QName, Set<QName>> filteredAssocProperties) {
		this.filteredAssocProperties = filteredAssocProperties;
	}

	/**
	 * <p>setFilteredFields.</p>
	 *
	 * @param fields a {@link java.util.List} object.
	 * @param namespaceService a {@link org.alfresco.service.namespace.NamespaceService} object
	 */
	public void setFilteredFields(Set<String> fields, NamespaceService namespaceService) {

		if ((fields != null) && !fields.isEmpty()) {
			for (String el : fields) {
				try {
					boolean isRejected = false;

					if (el.startsWith("!")) {
						el = el.replace("!", "");
						isRejected = true;
					}

					String[] assoc = el.split("\\|");
					if (isValidQNameString(assoc[0])) {
						QName propQname = QName.createQName(assoc[0], namespaceService);
						if ((assoc.length > 1)) {
							if (isValidQNameString(assoc[1])) {
								QName assocPropQName = QName.createQName(assoc[1], namespaceService);
								if (filteredAssocProperties.containsKey(propQname)) {
									filteredAssocProperties.get(propQname).add(assocPropQName);
								} else {
									Set<QName> tmp = new HashSet<>();
									tmp.add(assocPropQName);
									filteredAssocProperties.put(propQname, tmp);
								}
							}
						} else {
							if (isRejected) {
								ignoredFields.add(propQname);
							} else {
								filteredProperties.add(propQname);
							}
						}
					}
				} catch (NamespaceException e) {
					//Do Nothing
				}
			}
		}

	}

	/**
	 * Whether a property can be discarded before resolving its prefixed name and its
	 * definition, both of which are paid once per property and per row.
	 *
	 * Only a positive property filter allows the shortcut: an {@code assoc|property}
	 * request is answered by the association branch and a rejection filter ({@code !field})
	 * says what to drop rather than what to keep.
	 *
	 * @param assocName the association being visited, or {@code null} for the node itself
	 * @param propQName the raw property QName
	 * @return true when the property is certainly not wanted
	 */
	public boolean canSkipProperty(QName assocName, QName propQName) {
		if (!ignoredFields.isEmpty()) {
			return false;
		}
		if ((assocName != null) && filteredAssocProperties.containsKey(assocName)) {
			return false;
		}
		if (filteredProperties.isEmpty()) {
			return false;
		}
		return !filteredProperties.contains(propQName);
	}

	/**
	 * Whether serialising a node under this filter needs its child and target
	 * associations walked, a traversal otherwise paid for every row of a listing.
	 *
	 * A requested field name lands in the properties set whether it denotes a property
	 * or an association, hence the dictionary lookup passed in to tell them apart.
	 *
	 * @param isAssociation tells whether a QName is an association in the model
	 * @return true when the associations must be visited
	 */
	public boolean requiresAssociations(Predicate<QName> isAssociation) {
		if (!filteredAssocProperties.isEmpty() || !ignoredFields.isEmpty()) {
			return true;
		}
		if (filteredProperties.isEmpty()) {
			return true;
		}
		if (isAssociation == null) {
			return true;
		}
		for (QName property : filteredProperties) {
			if (isAssociation.test(property)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * <p>isValidQNameString.</p>
	 *
	 * @param qName a {@link java.lang.String} object.
	 * @return a boolean.
	 */
	protected boolean isValidQNameString(String qName) {
		if (qName.startsWith("/")) {
			return false;
		}
		String[] qnameArray = qName.split(":");
		return qnameArray.length > 1;
	}

	/**
	 * <p>extractParams.</p>
	 *
	 * @param paramKey a {@link java.lang.String} object
	 * @param defaultValue a T object
	 * @return a T object
	 * @throws org.json.JSONException if any.
	 * @param <T> a T class
	 */
	@SuppressWarnings("unchecked")
	public <T> T extractParams(String paramKey, T defaultValue) throws JSONException {
		if ((jsonParams != null) && jsonParams.has(paramKey)) {
			return (T) jsonParams.get(paramKey);
		}

		return defaultValue;
	}

	/**
	 * <p>shouldExtractList.</p>
	 *
	 * @param listName a {@link java.lang.String} object
	 * @return a boolean
	 */
	public boolean shouldExtractList(String listName) {
		if ((filteredLists != null) && !filteredLists.isEmpty()) {

			boolean rejected = false;
			for (String list : filteredLists) {
				if (list.startsWith("!")) {
					rejected = true;
				}
				if (list.equals("!" + listName)) {
					return false;
				}

				if (list.equals(listName)) {
					return true;
				}
			}

			return rejected;

		}

		return true;
	}

	/**
	 * <p>shouldExtractField.</p>
	 *
	 * @param field a {@link org.alfresco.service.namespace.QName} object
	 * @return a boolean
	 */
	public boolean shouldExtractField(QName field) {
		return !ignoredFields.contains(field);
	}

}
