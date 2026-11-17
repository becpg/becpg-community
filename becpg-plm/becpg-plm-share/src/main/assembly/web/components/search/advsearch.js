/**
 * Copyright (C) 2005-2012 Alfresco Software Limited.
 * 
 * This file is part of Alfresco
 * 
 * Alfresco is free software: you can redistribute it and/or modify it under the
 * terms of the GNU Lesser General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option) any
 * later version.
 * 
 * Alfresco is distributed in the hope that it will be useful, but WITHOUT ANY
 * WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR
 * A PARTICULAR PURPOSE. See the GNU Lesser General Public License for more
 * details.
 * 
 * You should have received a copy of the GNU Lesser General Public License
 * along with Alfresco. If not, see <http://www.gnu.org/licenses/>.
 */

/**
 * Advanced Search component.
 * 
 * @namespace Alfresco
 * @class Alfresco.AdvancedSearch
 */
(function() {
	/**
	 * YUI Library aliases
	 */
	var Dom = YAHOO.util.Dom, Event = YAHOO.util.Event, Bubbling = YAHOO.Bubbling, Selector = YAHOO.util.Selector;

	/**
	 * Hash asking for the criteria panel to be open on arrival, and how that panel aligns on its button
	 */
	var FORM_PANEL_HASH = "panel=form", FORM_PANEL_ALIGNMENT = [ "tr", "bl" ];

	/**
	 * Criteria grouped in sets are shown one set at a time, behind a tab bar
	 */
	var SET_SELECTOR = "div.set", SET_CLASS = "set", SET_TITLE_SELECTOR = ".set-bordered-panel-heading, .set-panel-heading", TABS_CLASS = "adv-search-tabs",
			TAB_SELECTED_CLASS = "selected", TABBED_FORM_CLASS = "adv-search-tabbed", HIDDEN_CLASS = "hidden", MIN_TABBED_SETS = 2;

	/**
	 * Advanced Search constructor.
	 * 
	 * @param {String}
	 *            htmlId The HTML id of the parent element
	 * @return {Alfresco.AdvancedSearch} The new AdvancedSearch instance
	 * @constructor
	 */
	Alfresco.AdvancedSearch = function(htmlId) {
		Alfresco.AdvancedSearch.superclass.constructor.call(this, "Alfresco.AdvancedSearch", htmlId, [ "button", "container" ]);

		Bubbling.on("beforeFormRuntimeInit", this.onBeforeFormRuntimeInit, this);
		Bubbling.on("afterFormRuntimeInit", this.onAfterFormRuntimeInit, this);
		Bubbling.on("objectFinderReady", this.onObjectFinderReady, this);

		return this;
	};

	YAHOO.extend(Alfresco.AdvancedSearch, Alfresco.component.Base, {
		/**
		 * Object container for initialization options
		 * 
		 * @property options
		 * @type object
		 */
		options : {
			/**
			 * Current siteId
			 * 
			 * @property siteId
			 * @type string
			 */
			siteId : "",

			/**
			 * Search Form objects, for example: { id: "advanced-search", type:
			 * "cm:content", label: "Content", description: "All types of
			 * content" }
			 * 
			 * @property searchForms
			 * @type Array
			 */
			searchForms : [],

			/**
			 * Previously saved query, if any
			 * 
			 * @property savedQuery
			 * @type string
			 */
			savedQuery : "",

			/**
			 * It is possible to disable searching entire repo via config
			 * 
			 * @property searchScope - "repo" or "all_sites" or a siteid
			 * @type string
			 */
			searchScope : ""
		},

		/**
		 * Currently visible Search Form object
		 */
		currentForm : null,

		/**
		 * Fired by YUI when parent element is available for scripting.
		 * Component initialisation, including instantiation of YUI widgets and
		 * event listener binding.
		 * 
		 * @method onReady
		 */
		onReady : function ADVSearch_onReady() {
			var me = this, domId = this.id + "-form-list", elList = Dom.get(domId);

			// see if a saved query json string is provided
			var defaultForm = this.options.searchForms[0];
			if (this.options.savedQuery.length !== 0) {
				var savedQuery = YAHOO.lang.JSON.parse(this.options.savedQuery);
				if (savedQuery.datatype) {
					for ( var f in this.options.searchForms) {
						var form = this.options.searchForms[f];
						if (form.type === savedQuery.datatype) {
							// found previous form datatype -
							// use as first form
							// to display
							defaultForm = form;
							break;
						}
					}
				}
			}

			if (Dom.get(this.id + "-adv-search-button") != null) {

				this.widgets.formPanel = Alfresco.util.createYUIButton(this, "adv-search-button", null, {
					label : this.msg("search.form.filter") + " " + Alfresco.constants.MENU_ARROW_SYMBOL,
					title : this.msg("search.form.filter"),
					type : "menu",
					menu : "adv-search-panel",
					menualignment : FORM_PANEL_ALIGNMENT,
					disabled : true
				});

			}

			// search YUI button and menus
			this.widgets.searchButton1 = Alfresco.util.createYUIButton(this, "search-button-1", this.onSearchClick);
			this.widgets.searchButton2 = Alfresco.util.createYUIButton(this, "search-button-2", this.onSearchClick);

			this.widgets.formButton = Alfresco.util.createYUIButton(this, "selected-form-button", function(p_sType, p_aArgs) {
				// update selected item menu button
				// label
				var form = this.options.searchForms[p_aArgs[1].index];
				this.widgets.formButton.set("label", form.label + " " + Alfresco.constants.MENU_ARROW_SYMBOL);
				this.widgets.formButton.set("title", form.description);

				if (form.type == null) {
					if (this.widgets.formPanel != null) {
						this.widgets.formPanel.set("disabled", true);
					}
					this.currentForm = null;
				} else {
					// render the appropriate form
					// template
					this.renderFormTemplate(form);
				}

			}, {
				label : defaultForm.label + " " + Alfresco.constants.MENU_ARROW_SYMBOL,
				title : defaultForm.description,
				type : "menu",
				menu : "selected-form-list"
			});

			if (defaultForm.type != null) {
				// render initial form template
				this.renderFormTemplate(defaultForm, true);
			}

			// register the "enter" event on the search text
			// field
			var queryInput = Dom.get(this.id + "-search-text");
			this.widgets.enterListener = new YAHOO.util.KeyListener(queryInput, {
				keys : YAHOO.util.KeyListener.KEY.ENTER
			}, {
				fn : me._searchEnterHandler,
				scope : this,
				correctScope : true
			}, "keydown").enable();

			// Finally show the component body here to prevent
			// UI artifacts on
			// YUI button decoration
			Dom.setStyle(this.id + "-body", "visibility", "visible");
		},

		/**
		 * DEFAULT ACTION EVENT HANDLERS Handlers for standard events fired from
		 * YUI widgets, e.g. "click"
		 */

		/**
		 * Loads or retrieves from cache the Form template for a given content
		 * type
		 * 
		 * @method renderFormTemplate
		 * @param form
		 *            {Object} Form descriptor to render template for
		 * @param repopulate
		 *            {boolean} If true, repopulate form instance based on
		 *            supplied data
		 */
		/**
		 * Turns the sets of a criteria form into tabs, once per form: a long form then fits
		 * the panel instead of running down the page.
		 *
		 * @method _showSetsAsTabs
		 * @private
		 */
		_showSetsAsTabs : function ADVSearch__showSetsAsTabs(formEl) {
			var sets = this._getTopLevelSets(formEl);
			if (sets.length < MIN_TABBED_SETS || Dom.hasClass(formEl, TABBED_FORM_CLASS)) {
				return;
			}
			Dom.addClass(formEl, TABBED_FORM_CLASS);
			var tabs = document.createElement("ul");
			tabs.className = TABS_CLASS;
			for (var i = 0; i < sets.length; i++) {
				var title = Selector.query(SET_TITLE_SELECTOR, sets[i], true), tab = document.createElement("li");
				tab.appendChild(document.createTextNode(title ? title.textContent.replace(/\s+/g, " ").trim() : String(i + 1)));
				tabs.appendChild(tab);
			}
			sets[0].parentNode.insertBefore(tabs, sets[0]);
			Event.on(tabs, "click", function(e) {
				var tab = Event.getTarget(e);
				if (tab.tagName === "LI") {
					this._selectSetTab(tabs, sets, Array.prototype.indexOf.call(tabs.children, tab));
				}
			}, this, true);
			this._selectSetTab(tabs, sets, 0);
		},

		/**
		 * The sets of a form that no other set holds: a nested set stays inside its tab.
		 */
		_getTopLevelSets : function ADVSearch__getTopLevelSets(formEl) {
			var sets = formEl ? Selector.query(SET_SELECTOR, formEl) : [], topLevelSets = [];
			for (var i = 0; i < sets.length; i++) {
				if (!Dom.getAncestorBy(sets[i], function(el) {
					return Dom.hasClass(el, SET_CLASS);
				})) {
					topLevelSets.push(sets[i]);
				}
			}
			return topLevelSets;
		},

		_selectSetTab : function ADVSearch__selectSetTab(tabs, sets, index) {
			for (var i = 0; i < sets.length; i++) {
				if (i === index) {
					Dom.removeClass(sets[i], HIDDEN_CLASS);
					Dom.addClass(tabs.children[i], TAB_SELECTED_CLASS);
				} else {
					Dom.addClass(sets[i], HIDDEN_CLASS);
					Dom.removeClass(tabs.children[i], TAB_SELECTED_CLASS);
				}
			}
		},

		/**
		 * Opens the criteria panel once, when the page was reached with "#panel=form": the old
		 * advanced search address lands there.
		 *
		 * @method _openFormPanelWhenAsked
		 * @private
		 */
		_openFormPanelWhenAsked : function ADVSearch__openFormPanelWhenAsked() {
			if (this.widgets.formPanel == null || this.formPanelOpened || window.location.hash.indexOf(FORM_PANEL_HASH) === -1) {
				return;
			}
			this.formPanelOpened = true;
			// The request is served: a reload or a back navigation keeps the results without the panel
			window.history.replaceState(null, "", window.location.pathname + window.location.search);
			var menu = this.widgets.formPanel.getMenu();
			menu.cfg.setProperty("context", [ this.widgets.formPanel.get("element"), FORM_PANEL_ALIGNMENT[0], FORM_PANEL_ALIGNMENT[1] ]);
			menu.show();
			menu.align();
		},

		renderFormTemplate : function ADVSearch_renderFormTemplate(form, repopulate) {
			// update current form state
			this.currentForm = form;
			this.currentForm.repopulate = repopulate;

			var me = this;

			var containerDiv = Dom.get(this.id + "-forms");

			var visibleFormFn = function() {
				// hide visible form if any
				for (var i = 0, c = containerDiv.children; i < c.length; i++) {
					if (!Dom.hasClass(c[i], "hidden")) {
						Dom.addClass(c[i], "hidden");
						break;
					}
				}

				if (me.widgets.formPanel != null) {
					me.widgets.formPanel.set("disabled", false);
				}

				// display cached form element
				Dom.removeClass(form.htmlid, "hidden");
				me._showSetsAsTabs(Dom.get(form.htmlid));
				me._openFormPanelWhenAsked();

				// reset focus to search input textbox
				Dom.get(this.id + "-search-text").focus();

			};

			if (!form.htmlid) {
				// generate child container div for this form
				var htmlid = this.id + "_" + containerDiv.children.length;
				var formDiv = document.createElement("div");
				formDiv.id = htmlid;
				Dom.addClass(formDiv, "hidden");
				Dom.addClass(formDiv, "share-form");

				// cache htmlid so we know the form is present
				// on the form
				form.htmlid = htmlid;

				// load the form component for the appropriate
				// type
				var formUrl = YAHOO.lang.substitute(Alfresco.constants.URL_SERVICECONTEXT
						+ "components/form?itemKind=type&itemId={itemId}&formId={formId}&siteId={siteId}&mode=edit&showSubmitButton=false&showCancelButton=false", {
					itemId : form.type,
					formId : form.id,
					siteId: me.options.siteId!=null ? me.options.siteId : ""
				});
				var formData = {
					htmlid : htmlid
				};
				Alfresco.util.Ajax.request({
					url : formUrl,
					dataObj : formData,
					successCallback : {
						fn : function ADVSearch_onFormTemplateLoaded(response) {
							// Inject the template from the XHR
							// request into the
							// child container div
							formDiv.innerHTML = response.serverResponse.responseText;
							containerDiv.appendChild(formDiv);

							visibleFormFn.call(this);
						},
						scope : this
					},
					failureMessage : "Could not load form component '" + formUrl + "'.",
					scope : this,
					execScripts : true
				});
			} else {
				visibleFormFn.call(this);
			}
		},

		/**
		 * Repopulate currently displayed Form fields based on saved query data
		 * 
		 * @method repopulateCurrentForm
		 */
		repopulateCurrentForm : function ADVSearch_repopulateCurrentForm() {
			if (this.options.savedQuery.length !== 0) {
				var savedQuery = YAHOO.lang.JSON.parse(this.options.savedQuery);
				var elForm = Dom.get(this.currentForm.runtime.formId);				
				
				for (var i = 0, j = elForm.elements.length; i < j; i++) {
					var element = elForm.elements[i];
					var name = element.name;
					if (name != undefined && name !== "-") {
						var savedValue = savedQuery[name];
		
						if (savedValue !== undefined && savedValue !== "") {
							if (element.type === "checkbox") {
								element.checked = (savedValue === "true");
							} else if (element.type === "radio") {
								// radio groups such as boolean.ftl submit the value of the checked radio (e.g. "=true" in search mode)
								element.checked = (element.value === savedValue);
							} else if (name.match("-range$") == "-range") {
								// found number range?
								var cntrl = Dom.get(element.id + "-cntrl-min");
								if (cntrl) {
									// populate number range
									// elements
									cntrl.value = savedValue.substring(0, savedValue.indexOf("|"));
									cntrl = Dom.get(element.id + "-cntrl-max");
									cntrl.value = savedValue.substring(savedValue.indexOf("|") + 1, savedValue.length);
									// set range value to the
									// input hidden field
									cntrl = Dom.get(element.id);
									cntrl.value = savedValue;
								} else {
									// probably date range -
									// just set value and
									// control will handle it
									element.value = savedValue;
								}
							} else if (name.indexOf("assoc_") == 0 && name.indexOf("_added") > 0) {
								element.value = savedValue;
								
								var cleanElementId = element.id.split("-")[0];
	
								if(Dom.get(cleanElementId + "-autocomplete") != null){
									Bubbling.fire(cleanElementId + "refreshContent", savedValue, this );
								}
								
								
								
							} else if(name.indexOf("assoc_") != 0){
								element.value = savedValue;
								
								if (element.type === "hidden" ) {
									var cleanElementId = element.id.split("-")[0];
									
									if(Dom.get(cleanElementId + "-autocomplete") != null){
											Bubbling.fire(cleanElementId + "refreshContent", savedValue, this );
									}			
								}
										
								
							}
							

							// reverse value setting doesn't
							// work with
							// checkboxes or multi-select boxes
							// because of the
							// hidden field used to store the
							// underlying field
							// value
							if (element.type === "hidden") {
								// hidden fields could be a part
								// of a checkbox
								// or similar in the Forms
								// runtime
								// so look if there is a entry
								// element attached
								// this hidden field and set the
								// value
								var cntrl = Dom.get(element.id + "-entry");
								if (cntrl) {
									switch (cntrl.type) {
									case "checkbox":
										cntrl.checked = (savedValue === "true");
										break;
									case "select-multiple":
										if (cntrl.options) {
											for (var k in cntrl.options) {
												var option = cntrl.options[k];
												if (option.value && savedValue.includes(option.value)) {
													option.selected = true;
												}
											}
										}
										break;
									default:
										cntrl.value = savedValue;
										break;
									}
								}
							}
						}
					}
				}

				Bubbling.fire("formContentsUpdated");
			}
		},

		/**
		 * Event handler that gets fired when user clicks the Search button.
		 * 
		 * @method onSearchClick
		 * @param e
		 *            {object} DomEvent
		 * @param obj
		 *            {object} Object passed back from addListener method
		 */
		onSearchClick : function ADVSearch_onSearchClick(e, obj) {
			var url = "";
			if (this.currentForm != null) {
				// retrieve form data structure directly from
				// the runtime
				var formData = this.currentForm.runtime.getFormData();

				// add DD type to form data structure
				formData.datatype = this.currentForm.type;

				// build and execute url for search page
				url = YAHOO.lang.substitute(Alfresco.constants.URL_PAGECONTEXT + this.options.searchPath, {
					site : (this.options.siteId.length !== 0 ? ("site/" + this.options.siteId + "/") : ""),
					terms : encodeURIComponent(Dom.get(this.id + "-search-text").value),
					query : encodeURIComponent(YAHOO.lang.JSON.stringify(this.cleanFilterData(formData))),
					scope : this.options.searchScope.toString(),
					repo : (this.options.searchScope.toString() == "repo") ? "true" : "false"
				});
			} else {
				url = YAHOO.lang.substitute(Alfresco.constants.URL_PAGECONTEXT + "{site}search?t={terms}&r={repo}", {
					site : (this.options.siteId.length !== 0 ? ("site/" + this.options.siteId + "/") : ""),
					terms : encodeURIComponent(Dom.get(this.id + "-search-text").value),
					scope : this.options.searchScope.toString(),
					repo : (this.options.searchScope.toString() == "repo") ? "true" : "false"
				});
			}

			window.location.href = url;
		},
		

        cleanFilterData : function ADVSearch_cleanFilterData(formData)
        {
            var ret = {};
            if (formData != null)
            {
                for ( var key in formData)
                {
                    if (formData[key].length > 0)
                    {
                        ret[key] = formData[key];
                    }
                }
            }
            return ret;
        },

		/**
		   * Will populate the form objectFinder with selectedItems when its ready
		   *
		   * @method onObjectFinderReady
		   * @param layer {object} Event fired (unused)
		   * @param args {array} Event parameters
		   */
		onObjectFinderReady: function ADVSearch_onObjectFinderReady(layer, args) {

			if (this.options.savedQuery.length !== 0) {
				var savedQuery = YAHOO.lang.JSON.parse(this.options.savedQuery);

				var objectFinder = args[1].eventGroup;
				var savedValue = savedQuery[objectFinder.options.field+"_added"];
				if (savedValue !== undefined && savedValue !== "") {
					objectFinder.selectItems(savedValue);
				}

			}
		},

		/**
		 * Event handler called when the "beforeFormRuntimeInit" event is
		 * received
		 */
		onBeforeFormRuntimeInit : function ADVSearch_onBeforeFormRuntimeInit(layer, args) {
			if (!this._isCriteriaForm(args[1].runtime)) {
				return;
			}
			// extract the current form runtime - so we can
			// reference it later
			this.currentForm.runtime = args[1].runtime;

			// remove Forms Runtime validators on the advanced search form
			this.currentForm.runtime.validations = {};
// beCPG  TODO if we keep that we need to remove isSearch from all advSearch forms
//			var nodes = this.currentForm.runtime.getFieldsByType("select");
//			for (var i = 0, ii = nodes.length; i < ii; i++) {
//				if (nodes[i].classList.contains("non-tokenised")) {
//					var options = nodes[i].options;
//					for (var j = 0, jj = options.length; j < jj; j++) {
//						if (options[j].value != "") {
//							options[j].value = '\"' + options[j].value + '\"';
//						}
//					}
//				}
//			}

			// Repopulate current form from url query data?
			if (this.currentForm.repopulate) {
				this.currentForm.repopulate = false;
				this.repopulateCurrentForm();
			}
		},

		/**
		 * Event handler called when the "afterFormRuntimeInit" event is
		 * received
		 */
		onAfterFormRuntimeInit : function ADVSearch_onAfterFormRuntimeInit(layer, args) {
			if (!this._isCriteriaForm(args[1].runtime)) {
				return;
			}
			// extract the current form runtime - so we can
			// reference it later
			var me = this;
			
			this.currentForm.runtime = args[1].runtime;
			var form = (Dom.get(this.currentForm.runtime.formId));
			Event.removeListener(form, "submit");
			form.setAttribute("onsubmit", "return false;");
			
			form.onkeypress = function(e){
				if(e.keyCode == 13){
					
					me._searchEnterHandler();
				}
			};
		},

		/**
		 * Tells a criteria form of this component from another form of the page, such as the
		 * dialog saving a search: only the criteria forms are turned into a search.
		 *
		 * @method _isCriteriaForm
		 * @private
		 */
		_isCriteriaForm : function ADVSearch__isCriteriaForm(runtime) {
			return runtime != null && runtime.formId != null && runtime.formId.indexOf(this.id + "_") === 0;
		},

		/**
		 * Search text box ENTER key event handler
		 * 
		 * @method _searchEnterHandler
		 */
		_searchEnterHandler : function ADVSearch__searchEnterHandler(e, args) {
			this.onSearchClick(e, args);
		}
	});
})();
