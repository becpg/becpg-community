<import resource="classpath:/alfresco/templates/org/alfresco/import/alfresco-util.js">

/*******************************************************************************
 *  Copyright (C) 2010-2026 beCPG. 
 *   
 *  This file is part of beCPG 
 *   
 *  beCPG is free software: you can redistribute it and/or modify 
 *  it under the terms of the GNU Lesser General Public License as published by 
 *  the Free Software Foundation, either version 3 of the License, or 
 *  (at your option) any later version. 
 *   
 *  beCPG is distributed in the hope that it will be useful, 
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of 
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the 
 *  GNU Lesser General Public License for more details. 
 *   
 *  You should have received a copy of the GNU Lesser General Public License along with beCPG.
 *   If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/

var DATAGRID_PREFS = "fr.becpg.formulation.dashlet.custom.datagrid-prefs";

var PREFS_SCOPE_PATTERN = /^[A-Za-z0-9_-]+$/;

var datagridPrefsRoot = DATAGRID_PREFS;

/** Control parameter of a form field offered in the column chooser but unticked by default. */
var HIDDEN_BY_DEFAULT_PARAM = "hiddenByDefault";

/**
 * Scopes the column preferences, ignoring any scope that is not a plain preference segment.
 */
function initDatagridPrefsRoot(prefsScope) {
	if (prefsScope != null && PREFS_SCOPE_PATTERN.test(prefsScope)) {
		datagridPrefsRoot = DATAGRID_PREFS + "." + prefsScope;
	}
}

var preferenceRoot = null;

/**
 * Reads the whole user preference tree, once per request.
 *
 * AlfrescoUtil.getPreferences() re-parses preferences.value on every single call - this web script
 * calls it twice per column - and blows up when no user is bound to the request context (the stock
 * "preferences" root object encodes a null user id). A missing preference must never fail the
 * column definitions, so any failure degrades to "no preference set".
 *
 * It also skips a missing segment of the path instead of stopping on it: a scoped path such as
 * datagrid-prefs.projectList.pjt_project would then read the unscoped datagrid-prefs.pjt_project.
 *
 * @method getPreferenceRoot
 * @return Object the preference tree, never null
 */
function getPreferenceRoot() {
	if (preferenceRoot === null) {
		preferenceRoot = {};
		try {
			var value = preferences.value;
			if (value) {
				preferenceRoot = jsonUtils.toObject(value);
			}
		} catch (e) {
			if (logger.isLoggingEnabled()) {
				logger.log("Unable to read the user preferences, falling back on an empty set: " + e);
			}
		}
	}

	return preferenceRoot;
}

/**
 * Resolves a dotted preference path, same contract as AlfrescoUtil.getPreferences.
 *
 * @method getPreference
 * @param filter
 *            The dotted preference path
 * @return The preference node or null when the path is not set
 */
function getPreference(filter) {
	var node = getPreferenceRoot(), parts = filter.split(".");

	for (var i = 0; i < parts.length; i++) {
		if ((node === null) || (typeof node !== "object") || !node[parts[i]]) {
			return null;
		}
		node = node[parts[i]];
	}

	return node;
}

/**
 * Retrieves the value of the given named argument from the URL arguments
 * 
 * @method getArgument
 * @param argName
 *            The name of the argument to locate
 * @param defValue
 *            The default value to use if the argument could not be found
 * @return The value or null if not found
 */
function getArgument(argName, defValue) {
	var result = args[argName];

	// if we don't have a result and a default has been defined, return that
	// instead
	if (result === null && typeof defValue !== "undefined") {
		result = defValue;
	}

	return result;
}

function getRequestHeader(headerName) {
	try {
		if (typeof request !== "undefined" && request !== null && typeof request.getHeader === "function") {
			return request.getHeader(headerName);
		}
	} catch (e) {
		// ignore
	}

	try {
		if (typeof headers !== "undefined" && headers !== null) {
			return headers[headerName] || headers[headerName.toLowerCase()];
		}
	} catch (e2) {
		// ignore
	}

	return null;
}

function extractWizardIdFromReferer(referer) {
	if (referer !== null) {
		var wizardIndex = referer.indexOf("/share/page/wizard");
		if (wizardIndex !== -1) {
			var wizardPart = referer.substring(wizardIndex);
			var idIndex = wizardPart.indexOf("id=");
			if (idIndex !== -1) {
				var start = idIndex + 3;
				var end = wizardPart.indexOf("&", start);
				if (end === -1) {
					end = wizardPart.length;
				}
				return wizardPart.substring(start, end);
			}
		}
	}
	return null;
}

function isWizardConfiguredForSkipSecurity(wizardId) {
	if (wizardId !== null) {
		var wizardsConfig = config.scoped["wizard"];
		if (wizardsConfig && wizardsConfig["wizards"] && wizardsConfig["wizards"].childrenMap && wizardsConfig["wizards"].childrenMap["wizard"]) {
			var wizards = wizardsConfig["wizards"].childrenMap["wizard"];
			for (var i = 0; i < wizards.size(); i++) {
				var wizard = wizards.get(i);
				if (wizard && wizard.attributes && wizard.attributes["id"] == wizardId) {
					return wizard.attributes["skipSecurityRules"] == "true";
				}
			}
		}
	}
	return false;
}

/**
 * Finds the configuration for the given item id, if there isn't any
 * configuration for the item null is returned.
 * 
 * @method getFormConfig
 * @param itemId
 *            The id of the item to retrieve for config for
 * @param formId
 *            The id of the specific form to lookup or null to get the default
 *            form
 * @return Object representing the configuration or null
 */
function getFormConfig(itemId, formId, mode, prefixedSiteId, prefixedEntityType, list) {
	var formConfig = null;
	
	// query for configuration for item
	var nodeConfig = config.scoped[itemId];

	if (nodeConfig !== null) {
		// get the forms configuration
		var formsConfig = nodeConfig.forms;

		if (formsConfig !== null) {
			if (formId !== null && formId.length > 0) {
				
				var prefixedList = list ? "-" + list : null;

				// look up the specific form
				if (prefixedEntityType!=null && prefixedEntityType.length > 0 && prefixedSiteId!=null && prefixedSiteId.length > 0 
				    && prefixedList &&  formsConfig.getForm(formId + prefixedEntityType + prefixedSiteId + prefixedList) !== null) {
					formId = formId + prefixedEntityType + prefixedSiteId + prefixedList;
			    } else if (prefixedSiteId!=null && prefixedSiteId.length > 0 && prefixedList && formsConfig.getForm(formId + prefixedSiteId + prefixedList) !== null) {
					formId = formId + prefixedSiteId + prefixedList;
				} else if(prefixedEntityType!=null && prefixedEntityType.length > 0 && prefixedList && formsConfig.getForm(formId + prefixedEntityType + prefixedList) !== null) {
					formId = formId + prefixedEntityType + prefixedList;
				} else if (prefixedList &&  formsConfig.getForm(formId + prefixedList) !== null) {
					formId = formId + prefixedList;
			    } else if (prefixedEntityType!=null && prefixedEntityType.length > 0 && prefixedSiteId!=null && prefixedSiteId.length > 0 
				    &&  formsConfig.getForm(formId + prefixedEntityType + prefixedSiteId) !== null) {
					formId = formId + prefixedEntityType + prefixedSiteId;
			    } else if (prefixedSiteId!=null && prefixedSiteId.length > 0 && formsConfig.getForm(formId + prefixedSiteId) !== null) {
					formId = formId + prefixedSiteId;
				} else if(prefixedEntityType!=null && prefixedEntityType.length > 0 && formsConfig.getForm(formId + prefixedEntityType ) !== null) {
					formId = formId + prefixedEntityType;
				}
				
				formConfig = formsConfig.getForm(formId);
			}

			if(formId == "export" && formConfig === null) { 
				formConfig = getFormConfig(itemId, "datagrid", mode, prefixedSiteId, prefixedEntityType, list);
			} else if(formId == "exportWUsed" && formConfig === null) { 
				formConfig = getFormConfig(itemId, "datagridWUsed", mode, prefixedSiteId, prefixedEntityType, list);
			}

			if (mode == "bulk-edit" && formConfig === null) {
				// look up the specific form
				formConfig = formsConfig.getForm("create");
			}
			

			// drop back to default form if formId config missing
			if (formConfig === null && formId != "taskList") {
				// look up the default form
				formConfig = formsConfig.defaultForm;
			}
		}
	}

	return formConfig;
}

/**
 * Returns the list of fields configured to be visible for the given mode. If
 * this method returns null or an empty list the component should attempt to
 * display ALL known data for the item, unless there are fields configured to be
 * hidden.
 * 
 * @method getVisibleFields
 * @param mode
 *            The mode the form is rendering, 'view', 'edit' or 'create'
 * @param formConfig
 *            The form configuration, maybe null
 * @return Array of field names or null
 */
function getVisibleFields(mode, formConfig) {
	var visibleFields = null;

	if (formConfig !== null) {
		// get visible fields for the current mode
		switch (mode) {
			case "view":
				visibleFields = formConfig.visibleViewFieldNames;
				break;
			case "edit":
				visibleFields = formConfig.visibleEditFieldNames;
				break;
			case "create":
				visibleFields = formConfig.visibleCreateFieldNames;
				break;
			default:
				visibleFields = formConfig.visibleViewFieldNames;
				break;
		}
	}

	if (logger.isLoggingEnabled()) {
		var listOfVisibleFields = visibleFields;
		if (visibleFields !== null) {
			listOfVisibleFields = "[" + visibleFields.join(",") + "]";
		}
		logger.log("Fields configured to be visible for " + mode + " mode = " + listOfVisibleFields);
	}

	return visibleFields;
}

/**
 * Creates an Object to represent the body of the POST request to send to the
 * form service.
 * 
 * @method createPostBody
 * @param itemKind
 *            The kind of item
 * @param itemId
 *            The id of the item
 * @param visibleFields
 *            List of fields to get data for
 * @param formConfig
 *            The form configuration object
 * @return Object representing the POST body
 */
function createPostBody(itemKind, itemId, visibleFields, formConfig, mode, entityNodeRef, skipSecurityRules) {
	var postBody = {};

	postBody.itemKind = itemKind;
	postBody.itemId = itemId.replace(":/", "");
	if(entityNodeRef!=null){
		postBody.entityNodeRef = entityNodeRef;
	}
	postBody.formId = formConfig.id;
	if (skipSecurityRules === true) {
		postBody.skipSecurityRules = true;
	}

	if (visibleFields !== null) {
		// create list of fields to show and a list of
		// those fields to 'force'
		var postBodyFields = [];
		var postBodyForcedFields = [];
		var fieldId = null;
		for (var f = 0; f < visibleFields.length; f++) {
			fieldId = visibleFields[f];
			if (fieldId.indexOf("dataList_") < 0 && fieldId.indexOf("entity_") < 0) {

				postBodyFields.push(fieldId);
				if (formConfig.isFieldForced(fieldId) || mode == "datagrid-prefs") {
					postBodyForcedFields.push(fieldId);
				} else  {
					var preferences = getPreference(datagridPrefsRoot + "." + itemId.replace(":", "_") + "." + fieldId.replace(":", "_"));
					
					if(existInPref(preferences) && isChecked(preferences)){
						postBodyForcedFields.push(fieldId);
					}
					
				}

			}
		}

		postBody.fields = postBodyFields;
		if (postBodyForcedFields.length > 0) {
			postBody.force = postBodyForcedFields;
		}
	}

	return postBody;
}

/**
 * Main entrypoint for component webscript logic
 * 
 * @method main
 */
function main() {
	var itemType = getArgument("itemType"), list = getArgument("list"), formId = getArgument("formId")
	, mode = getArgument("mode"), noCache = getArgument("noCache"), siteId = getArgument("siteId")
	, entityType = getArgument("entityType"), entityNodeRef = getArgument("entityNodeRef")
	, prefsScope = getArgument("prefsScope");

	initDatagridPrefsRoot(prefsScope);

	var skipSecurityRules = false;
	var referer = getRequestHeader("Referer");
	if (referer !== null && referer.indexOf("/share/page/wizard") !== -1) {
		var wizardId = extractWizardIdFromReferer(referer);
		if (wizardId !== null && isWizardConfiguredForSkipSecurity(wizardId)) {
			skipSecurityRules = true;
		}
	}

	
	cache.maxAge = 3600; // in seconds
	cache.neverCache=false;
	cache.isPublic=false;
	cache.mustRevalidate=true;
	
	if (noCache) {
	   cache.lastModified = new Date(noCache);	
	}

	var prefixedSiteId = siteId ? "-" + siteId : "";
	
	var prefixedEntityType = "";
	
	if(entityType && entityType.includes(":")){
		prefixedEntityType = "-"+entityType.split(":")[1];
	}
	
	// pass form ui model to FTL
	model.columns = getColumns(itemType, list, formId, mode, prefixedSiteId, prefixedEntityType, entityNodeRef, null, skipSecurityRules);

}

function getColumns(itemType, list, formIdArgs, mode, prefixedSiteId, prefixedEntityType, entityNodeRef , nestedPrefKey, skipSecurityRules) {
	
	var columns = [], defaultColumns = [], ret = [];

	if (itemType != null && itemType.length > 0) {
		// get the config for the form
		// beCPG : WUsed

		var formId = mode == "bulk-edit" ? "bulk-edit" : "datagrid";

		if (formIdArgs == null || formIdArgs.length == 0) {
			if (list != null && list.indexOf("WUsed") == 0) {
				formId = "datagridWUsed";
			} else if (list == "sub-datagrid") {
				formId = "sub-datagrid";
			}
		} else {
			if(formIdArgs == "export" && list != null && list.indexOf("WUsed") == 0){
				formId = "exportWUsed";
			} else {
				formId = formIdArgs;
			}
		}

		var formConfig = getFormConfig(itemType, formId, mode, prefixedSiteId, prefixedEntityType, list);
			
		if (formConfig != null) {
			
		
			// get the configured visible fields
			var visibleFields = getVisibleFields(mode == "bulk-edit" ? "edit" : "view", formConfig);

			// build the JSON object to send to the server
			var postBody = createPostBody("type", itemType, visibleFields, formConfig, mode, entityNodeRef, skipSecurityRules);


			// make remote call to service
			var connector = remote.connect("alfresco");
		
			
			var json = connector.post("/becpg/form", jsonUtils.toJSONString(postBody), "application/json");

			if (logger.isLoggingEnabled()) {
				logger.log("json = " + json);
			}

			if (json.status == 401) {
				status.setCode(json.status, "Not authenticated");
				return;
			}

			var formModel = eval('(' + json + ')');
			var override = false;

			// if we got a successful response attempt to render the form
			if (json.status == 200) {
				columns = formModel.fields;
				override = formModel.override;
			} else {
				if (logger.isLoggingEnabled()) {
					logger.log("error = " + formModel.message);
				}
				columns = [];
			}
			
           	// get default fields
			if(mode == "datagrid-prefs"){			
				postBody.force = [];
				var jsonDefaultFields = connector.post("/becpg/form", jsonUtils.toJSONString(postBody), "application/json");
				formModel = eval('(' + jsonDefaultFields + ')');			
			    defaultColumns = formModel.fields;
			}

			
			if(override){
				var nestedFields= [];
				for (var i in visibleFields) {
					var fieldId = visibleFields[i];
					if (fieldId.indexOf("dataList_") == 0
					|| fieldId.indexOf("entity_") == 0
					) {
					  nestedFields.push(fieldId);
					}	
				}
				
				visibleFields = [];
				for (var j in columns) {
					visibleFields.push(columns[j].name);
				}
				
				 visibleFields.push.apply(visibleFields, nestedFields);
				
			}

			for (var i in visibleFields) {

				  var fieldId = visibleFields[i], name, column;
				  var prefKey =  itemType.replace(":", "_") + "."  + fieldId.replace(":", "_");
				   if(nestedPrefKey){
					    prefKey =nestedPrefKey+"_"+fieldId.replace(":", "_");
				   } 
				   
					var preferences = getPreference(datagridPrefsRoot + "." + prefKey);

				if (fieldId.indexOf("dataList_") == 0) {

					name = fieldId.replace("dataList_", "");
					column = {
						type: "dataList",
						name: name,
						"dataType": "nested"
					};
					
				 if(!override){

						if (formConfig.fields[fieldId].label != null || formConfig.fields[fieldId].labelId != null) {
							column.label = formConfig.fields[fieldId].label != null ? formConfig.fields[fieldId].label
								: formConfig.fields[fieldId].labelId;
						}
	
						if (formConfig.fields[fieldId].getHelpText() != null) {
							column.help = formConfig.fields[fieldId].getHelpText();
						}
					}


					column.columns = getColumns(name + "", "sub-datagrid", null, mode, null, null, null, null, skipSecurityRules);

					ret.push(column);

				} else if (fieldId.indexOf("entity_") == 0) {
					var splitted = fieldId.replace("entity_", "").replace("_asColumn","").split("_");
					name = splitted[0];
					column = {
						type: "entity",
						name: name,
						"dataType": (fieldId.indexOf("_asColumn") > 0) ? "nested_column" : "nested"
					};

					if(!override){
						if (formConfig.fields[fieldId].label != null || formConfig.fields[fieldId].labelId != null) {
							column.label = formConfig.fields[fieldId].label != null ? formConfig.fields[fieldId].label
								: formConfig.fields[fieldId].labelId;
						}
	
						if (formConfig.fields[fieldId].getHelpText() != null) {
							column.help = formConfig.fields[fieldId].getHelpText();
						}
					}
					
					var subPrefKey =  itemType.replace(":", "_") + "."  + name.replace(":", "_");
					
					if (splitted[1].includes("@")) {
						var formSplitted = splitted[1].split("@");
						column.columns = getColumns(formSplitted[0] + "", "sub-datagrid", formSplitted[1] + "", mode, null, null, null, subPrefKey, skipSecurityRules);
					} else if (formIdArgs != null && formIdArgs.length > 0) {
						column.columns = getColumns(splitted[1] + "", "sub-datagrid", "sub-datagrid-" + formIdArgs, mode, null, null, null, subPrefKey, skipSecurityRules);
					} else {
						column.columns = getColumns(splitted[1] + "", "sub-datagrid", null, mode, null, null, null, subPrefKey, skipSecurityRules);
					}

					ret.push(column);

				} else {

					for (var j in columns) {
						if (columns[j].name == fieldId) {
							if(!override){
								
								if (formConfig.fields[fieldId].label != null || formConfig.fields[fieldId].labelId != null) {
									columns[j].label = formConfig.fields[fieldId].label != null ? formConfig.fields[fieldId].label
										: formConfig.fields[fieldId].labelId;
								} 
	
								if (formConfig.fields[fieldId].getHelpText() != null) {
									columns[j].help = formConfig.fields[fieldId].getHelpText();
								}
								
								
								columns[j].readOnly = formConfig.fields[fieldId].isReadOnly();
								
							}	
							
							if (mode == "datagrid-prefs") {

								if(existInPref(preferences)){
									columns[j].checked = isChecked(preferences);
								} else {
									if((isDefault(fieldId, defaultColumns) || formConfig.isFieldForced(fieldId)) && !isHiddenByDefault(formConfig.fields[fieldId])) {
										columns[j].checked = true;
									} else {
										columns[j].checked = false;
									}
									
								}
								
							} else {
								if (mode != "bulk-edit" && !isShown(preferences, formConfig.fields[fieldId])) {
									columns[j].label = "datasource";
								}
							}

							ret.push(columns[j]);
						}
					}
				}

			}

		}
	}

	return ret;
}



function isChecked(preferences) {
	if (existInPref(preferences)) {
		return preferences.checked;
	}

	return false;
}

/**
 * Whether the form offers the field in the column chooser but unticked, until the user ticks it:
 * <control><control-param name="hiddenByDefault">true</control-param></control> (#38056).
 *
 * @method isHiddenByDefault
 * @param field a form configuration field, or null
 * @return boolean
 */
function isHiddenByDefault(field) {
	var control = readControl(field);
	return control != null && control.params[HIDDEN_BY_DEFAULT_PARAM] === "true";
}

/**
 * Whether a column is shown in the grid: the user's choice when there is one, otherwise the
 * default of the form.
 *
 * @method isShown
 * @param preferences the column preference of the user, or undefined
 * @param field a form configuration field, or null
 * @return boolean
 */
function isShown(preferences, field) {
	if (existInPref(preferences)) {
		return isChecked(preferences);
	}
	return !isHiddenByDefault(field);
}

/**
 * The control a form field declares: its template and its control-param values (ported from #35846).
 *
 * @method readControl
 * @param field a form configuration field, or null
 * @return Object {template, params} or null when the field declares nothing
 */
function readControl(field) {
	var control = field != null ? field.control : null;
	if (control == null) {
		return null;
	}

	var params = {}, hasParam = false;
	// `getParams()` answers a ControlParam[], each carrying its own name and
	// value - not a Map, and not something for..in can walk under Rhino.
	var declared = control.params;
	if (declared != null) {
		for (var k = 0; k < declared.length; k++) {
			var param = declared[k];
			if (param != null && param.name != null) {
				params["" + param.name] = trimValue(param.value);
				hasParam = true;
			}
		}
	}

	var template = control.template != null ? "" + control.template : null;
	if (template == null && !hasParam) {
		return null;
	}

	return { template: template, params: params };
}

/**
 * A control-param value written on its own line in the XML carries the
 * indentation with it.
 *
 * @method trimValue
 * @param value
 * @return String
 */
function trimValue(value) {
	return value != null ? ("" + value).replace(/^\s+|\s+$/g, "") : "";
}

function existInPref(preferences) {
	if (typeof (preferences) !== "undefined" && preferences != null && typeof (preferences.checked) === "boolean") {
		return true;
	}

	return false;
}

function isDefault(fieldId, defaultColums) {
	for (var i in defaultColums) {
		if (defaultColums[i].name == fieldId) {
			return true;
		}
	}

	return false;
}



main();
