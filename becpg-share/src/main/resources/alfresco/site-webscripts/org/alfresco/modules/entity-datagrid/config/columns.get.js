<import resource="classpath:/alfresco/templates/org/alfresco/import/alfresco-util.js">
<import resource="classpath:/alfresco/site-webscripts/org/alfresco/modules/entity-datagrid/include/column-prefs.lib.js">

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

/** Reads the column choices of the entity type of the list first, see ColumnPrefsResolver. */
var columnPrefsResolver = null;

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

var NODE_REF_PATTERN = /^[a-z]+:\/\/[A-Za-z0-9]+\/[A-Za-z0-9-]+$/;

var preferenceRoot = null;

/**
 * Reads the whole user preference tree, once per request.
 *
 * AlfrescoUtil.getPreferences() re-parses preferences.value on every single call - this web script
 * calls it twice per column - and blows up when no user is bound to the request context (the stock
 * "preferences" root object encodes a null user id). A missing preference must never fail the
 * column definitions, so any failure degrades to "no preference set".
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
 * Parses the body of a repository response, without ever throwing.
 *
 * A connector error leaves the response body null and a proxy may answer HTML: eval() then raises a
 * SyntaxError that surfaces as a 500 to the browser, i.e. the "Could not read Data List Column
 * definitions" pop-up, instead of an empty column set.
 *
 * @method parseFormResponse
 * @param response
 *            The repository response
 * @return Object the parsed body or null when it is not JSON
 */
function parseFormResponse(response) {
	var body = null;

	try {
		// Response.toString() returns the raw body, which is null whenever the call failed
		body = response.response;
		if (!body || (body == "null")) {
			if (logger.isLoggingEnabled()) {
				logger.log("Empty form definition response");
			}
			return null;
		}

		return eval('(' + body + ')');
	} catch (e) {
		if (logger.isLoggingEnabled()) {
			logger.log("Unparseable form definition response: " + e + " - " + body);
		}
		return null;
	}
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
				// the create form of the list as it is shown on the entity (create-productSpecification) first
				if (prefixedEntityType != null && prefixedEntityType.length > 0) {
					formConfig = formsConfig.getForm("create" + prefixedEntityType);
				}
				if (formConfig === null) {
					formConfig = formsConfig.getForm("create");
				}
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
					var preferences = columnPrefsResolver.getColumnPreference(itemId.replace(":", "_") + "." + fieldId.replace(":", "_"));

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
	columnPrefsResolver = new ColumnPrefsResolver(datagridPrefsRoot, entityType, getPreference);

	/*
	 * withControls=true adds the field's <control> to every column.
	 *
	 * Opt-in, and deliberately per call rather than per instance: without the
	 * argument this web script answers exactly what it answered before, byte for
	 * byte, so Share's own datagrid is untouched. It exists because the columns
	 * carry the field's type but not the control the form configuration declares
	 * for it, and a client that renders its own grid - the supplier portal - has
	 * no other way to learn that bcpg:ingListIngTypes is filled from
	 * becpg/autocomplete/targetassoc/associations/bcpg:ingTypeItem. The
	 * information already crosses the wire for a form; it did not for a column.
	 */
	var withControls = getArgument("withControls") == "true";

	/*
	 * withDefaults=true adds the model's <default> to every column.
	 *
	 * Same opt-in rule as withControls: without the argument the answer is byte
	 * identical. A column is resolved without a node, so the value the repository
	 * returns with it is the model default and nothing else - which is what tells
	 * a client rendering its own grid that an unticked boolean legitimately means
	 * false, rather than a question nobody has answered.
	 */
	var withDefaults = getArgument("withDefaults") == "true";

	/*
	 * withSets=true adds the form set of every column, and the set hierarchy.
	 *
	 * Same opt-in rule: without the argument the answer is byte identical. A
	 * datagrid form lists the columns without any appearance, so the sets are
	 * read from the edit form of setsNodeRef - a row of the grid - which is the
	 * form the user knows the fields from. See getSetSources.
	 */
	var withSets = getArgument("withSets") == "true";

	var skipSecurityRules = false;
	var referer = getRequestHeader("Referer");
	if (referer !== null && referer.indexOf("/share/page/wizard") !== -1) {
		var wizardId = extractWizardIdFromReferer(referer);
		if (wizardId !== null && isWizardConfiguredForSkipSecurity(wizardId)) {
			skipSecurityRules = true;
		}
	}

	
	// This column set is per user: the column preferences and the security rules both filter it.
	// It must never be stored by a shared cache, and "no-cache" is the only thing the web script
	// framework can express - it has no "private" branch (WebScriptServletResponse.setCache), and
	// omitting "public" is not enough: a CDN or a corporate proxy stores a bare "max-age" response
	// all the same and serves it to another user, which was verified on dev on 2026-08-17 (an
	// answer built for an authenticated user came back on a request carrying no session at all).
	cache.neverCache = true;

	var prefixedSiteId = siteId ? "-" + siteId : "";
	
	var prefixedEntityType = "";
	
	if(entityType && entityType.includes(":")){
		prefixedEntityType = "-"+entityType.split(":")[1];
	}
	
	// pass form ui model to FTL
	model.withDefaults = withDefaults;
	model.columns = getColumns(itemType, list, formId, mode, prefixedSiteId, prefixedEntityType, entityNodeRef, null, skipSecurityRules, withControls);

	// getColumns returns nothing once it has set an error status, which must reach the client as is
	if (withSets && model.columns != null) {
		var setSources = getSetSources(itemType, getArgument("setsNodeRef"));
		assignColumnSets(model.columns, setSources);
		model.sets = getLabelledSets(setSources);
	}

}

function getColumns(itemType, list, formIdArgs, mode, prefixedSiteId, prefixedEntityType, entityNodeRef , nestedPrefKey, skipSecurityRules, withControls) {
	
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

			var override = false;

			// if we got a successful response attempt to render the form
			if (json.status == 200) {
				// only a 200 carries a JSON body: parsing anything else (empty body on a connector
				// error, HTML error page from a proxy) throws and turns into a 500 for the client
				var formModel = parseFormResponse(json);
				if (formModel === null) {
					status.setCode(502, "Invalid form definition response");
					return;
				}
				columns = formModel.fields;
				override = formModel.override;
			} else {
				if (logger.isLoggingEnabled()) {
					logger.log("error = " + json.status + " " + json);
				}
				columns = [];
			}
			
			// The columns shown when nothing is forced, i.e. the ones ticked by default. Resolving
			// them costs a second form resolution, and it only settles the columns the user has no
			// preference for. Validating the column chooser writes a preference for every column it
			// offered, so from the second opening on the answer is built with a single call to the
			// repository.
			var defaultColumnsLoaded = false;

			var loadDefaultColumns = function() {
				if (!defaultColumnsLoaded) {
					defaultColumnsLoaded = true;
					postBody.force = [];
					var jsonDefaultFields = connector.post("/becpg/form", jsonUtils.toJSONString(postBody), "application/json");
					var defaultFieldsModel = jsonDefaultFields.status == 200 ? parseFormResponse(jsonDefaultFields) : null;
					if (defaultFieldsModel !== null) {
						defaultColumns = defaultFieldsModel.fields;
					}
				}

				return defaultColumns;
			};

			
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
				   
					var preferences = columnPrefsResolver.getColumnPreference(prefKey);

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


					column.columns = getColumns(name + "", "sub-datagrid", null, mode, null, null, null, null, skipSecurityRules, withControls);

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
						column.columns = getColumns(formSplitted[0] + "", "sub-datagrid", formSplitted[1] + "", mode, null, null, null, subPrefKey, skipSecurityRules, withControls);
					} else if (formIdArgs != null && formIdArgs.length > 0) {
						column.columns = getColumns(splitted[1] + "", "sub-datagrid", "sub-datagrid-" + formIdArgs, mode, null, null, null, subPrefKey, skipSecurityRules, withControls);
					} else {
						column.columns = getColumns(splitted[1] + "", "sub-datagrid", null, mode, null, null, null, subPrefKey, skipSecurityRules, withControls);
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

								if (withControls) {
									columns[j].control = getControl(formConfig.fields[fieldId], itemType);
								}

							}	
							
							if (mode == "datagrid-prefs") {

								if(existInPref(preferences)){
									columns[j].checked = isChecked(preferences);
								} else {
									if((formConfig.isFieldForced(fieldId) || isDefault(fieldId, loadDefaultColumns())) && !isHiddenByDefault(formConfig.fields[fieldId])) {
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



/**
 * The <control> a field declares, as a plain object the FTL can serialise.
 *
 * The template names the widget - autocomplete.ftl, textfield.ftl - and the
 * parameters carry what makes it work, first of all the "ds" of an autocomplete.
 * The values arrive as configured, whitespace included: a <control-param> written
 * on its own line carries the indentation of the XML, and trimming it here is the
 * only place where the caller cannot get it wrong.
 *
 * The datagrid form is asked first, then the item's DEFAULT form. That order is
 * not a convenience: a datagrid form lists the columns to show and almost never
 * repeats the control, while the default form is where the picker is described -
 * bcpg:ingListIngTypes declares its "ds" there and nowhere else. Share resolves
 * the same way when it edits a row, so a client rendering its own grid sees what
 * Share's editor sees.
 *
 * @method getControl
 * @param field The form configuration field of the resolved form
 * @param itemType The item type, to fall back on its default form
 * @return Object {template, params} or null when no form declares a control
 */
function getControl(field, itemType) {
	return mergeControl(
		readControl(field),
		readControl(getDefaultFormField(itemType, field != null ? field.id : null)));
}

/**
 * The resolved form's control completed by the default form's.
 *
 * A datagrid form often repeats the template and drops the parameters -
 * bcpg:ingListGeoOrigin declares its autocomplete-association.ftl and no "ds".
 * Taking that control as it stands would shadow the datasource the default form
 * declares, so the two are merged, the resolved form winning key by key.
 *
 * @method mergeControl
 * @param control the control of the resolved form, or null
 * @param fallback the control of the default form, or null
 * @return Object {template, params} or null when neither declares anything
 */
function mergeControl(control, fallback) {
	if (control == null) {
		return fallback;
	}
	if (fallback == null) {
		return control;
	}

	var params = {}, name;
	for (name in fallback.params) {
		params[name] = fallback.params[name];
	}
	for (name in control.params) {
		params[name] = control.params[name];
	}

	return {
		template: control.template != null ? control.template : fallback.template,
		params: params
	};
}

/**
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

/**
 * The same field, as the item's default form describes it.
 *
 * @method getDefaultFormField
 * @param itemType prefixed type, e.g. bcpg:ingList
 * @param fieldId the field to look up
 * @return the field configuration, or null
 */
function getDefaultFormField(itemType, fieldId) {
	if (itemType == null || fieldId == null) {
		return null;
	}
	var defaultForm = getDefaultForm(itemType);
	return defaultForm !== null && defaultForm.fields != null ? defaultForm.fields[fieldId] : null;
}

/**
 * The default form of a configuration scope.
 *
 * A type name only reaches the model-type configurations and a nodeRef only the
 * node-type ones: the two scopes are disjoint.
 *
 * @method getDefaultForm
 * @param scope a prefixed type, e.g. pjt:project, or a nodeRef
 * @return the form configuration, or null
 */
function getDefaultForm(scope) {
	var nodeConfig = config.scoped[scope];
	var formsConfig = nodeConfig !== null ? nodeConfig.forms : null;
	return formsConfig !== null ? formsConfig.defaultForm : null;
}

/**
 * The forms the sets of the columns are read from, in order of precedence.
 *
 * The edit form of a node comes first: it is the form the user knows the
 * fields from, and a client often declares its whole set hierarchy there and
 * nowhere else - the project tabs of a client configuration may only exist in
 * the node-type form. The default form of the type completes it, for the
 * columns the edit form leaves out and for a grid that shows no row.
 *
 * @method getSetSources
 * @param itemType prefixed type of the columns
 * @param setsNodeRef nodeRef of an item of that type, or null
 * @return Array of {form, owners}, the forms that declare at least one labelled set
 */
function getSetSources(itemType, setsNodeRef) {
	var sources = [];

	if (setsNodeRef != null && NODE_REF_PATTERN.test(setsNodeRef)) {
		appendSetSource(sources, getDefaultForm(setsNodeRef));
	}
	if (itemType != null && itemType.length > 0) {
		appendSetSource(sources, getDefaultForm(itemType));
	}

	return sources;
}

/**
 * @method appendSetSource
 * @param sources the sources being built
 * @param formConfig a form configuration, or null
 */
function appendSetSource(sources, formConfig) {
	var owners = getLabelledSetOwners(formConfig);
	for (var setId in owners) {
		if (owners[setId] !== null) {
			sources.push({ form: formConfig, owners: owners });
			return;
		}
	}
}

/**
 * Maps every set of the form to the set it is offered as: itself when it has a
 * label, its closest labelled ancestor otherwise. A layout set such as a bare
 * 2-column-set has nothing to show in a drop-down, its fields belong to the
 * panel around it. The default set, whose id is empty, is never offered: an
 * empty value stands for every set in the drop-down.
 *
 * @method getLabelledSetOwners
 * @param formConfig a form configuration, or null
 * @return Object set id to {id, label, labelId, parentId}, or to null when no set above is labelled
 */
function getLabelledSetOwners(formConfig) {
	var owners = {};
	if (formConfig !== null) {
		var rootSets = formConfig.rootSets;
		for (var i = 0; i < rootSets.length; i++) {
			collectSetOwners(rootSets[i], null, owners);
		}
	}
	return owners;
}

/**
 * @method collectSetOwners
 * @param formSet the set to walk down from
 * @param parentOwner the labelled set above, or null
 * @param owners the map being filled, in declaration order
 */
function collectSetOwners(formSet, parentOwner, owners) {
	var setId = "" + formSet.setId;
	var owner = parentOwner;

	if (setId.length > 0 && (hasText(formSet.labelId) || hasText(formSet.label))) {
		owner = {
			id: setId,
			label: hasText(formSet.label) ? "" + formSet.label : null,
			labelId: hasText(formSet.labelId) ? "" + formSet.labelId : null,
			parentId: parentOwner !== null ? parentOwner.id : null
		};
	}

	owners[setId] = owner;

	var children = formSet.children;
	for (var i = 0; i < children.length; i++) {
		collectSetOwners(children[i], owner, owners);
	}
}

/**
 * @method hasText
 * @param value a string, or null
 * @return true when the value is neither null nor empty
 */
function hasText(value) {
	return value != null && ("" + value).length > 0;
}

/**
 * Sets the "set" of every top level column, taken from the first source that
 * places the column in a labelled set.
 *
 * @method assignColumnSets
 * @param columns the columns built by getColumns
 * @param sources the sources built by getSetSources
 */
function assignColumnSets(columns, sources) {
	for (var i = 0; i < columns.length; i++) {
		for (var j = 0; j < sources.length && columns[i].set == null; j++) {
			var owner = getFieldSetOwner(sources[j], columns[i].name);
			if (owner != null) {
				columns[i].set = owner.id;
			}
		}
	}
}

/**
 * @method getFieldSetOwner
 * @param source a source built by getSetSources
 * @param fieldId the field to look up
 * @return the labelled set the form places the field in, or null
 */
function getFieldSetOwner(source, fieldId) {
	var field = source.form.fields != null ? source.form.fields[fieldId] : null;
	return field != null && field.set != null ? source.owners["" + field.set] : null;
}

/**
 * The labelled sets of every source, in declaration order so that a parent
 * comes before its children. A set declared by several sources is kept as the
 * first one declares it, the one assignColumnSets gives precedence to.
 *
 * @method getLabelledSets
 * @param sources the sources built by getSetSources
 * @return Array of {id, label, labelId, parentId}
 */
function getLabelledSets(sources) {
	var ret = [], seen = {};
	for (var i = 0; i < sources.length; i++) {
		var owners = sources[i].owners;
		for (var setId in owners) {
			if (owners[setId] !== null && owners[setId].id == setId && !seen[setId]) {
				seen[setId] = true;
				ret.push(owners[setId]);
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
