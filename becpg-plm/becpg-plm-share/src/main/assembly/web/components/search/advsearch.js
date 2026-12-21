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
	var FORM_PANEL_HASH = "panel=form", FORM_PANEL_ALIGNMENT = [ "tl", "bl" ], FORM_PANEL_ZINDEX = 100, SHOW_FACETS_EVENT = "showSearchFacets";

	/**
	 * Criteria grouped in sets are shown one set at a time, behind a tab bar
	 */
	var SET_SELECTOR = "div.set", SET_CLASS = "set", SET_TITLE_SELECTOR = ".set-bordered-panel-heading, .set-panel-heading", TABS_CLASS = "adv-search-tabs",
			TAB_SELECTED_CLASS = "selected", TABBED_FORM_CLASS = "adv-search-tabbed", HIDDEN_CLASS = "hidden", MIN_TABBED_SETS = 2;

	/**
	 * Keys moving between the tabs of the criteria, and the count of filled criteria of each tab
	 */
	var KEY = YAHOO.util.KeyListener.KEY, TAB_COUNT_CLASS = "adv-search-tab-count", TAB_LABEL_CLASS = "adv-search-tab-label";

	/**
	 * Floating lists of the fields (autocomplete, calendar, menus) live outside the panel; a click in them is
	 * not a click outside. The body of a tabbed form lays its tabs out as a vertical list.
	 */
	var FLOATING_PICKER_CLASSES = [ "yui-ac-container", "yui-calcontainer", "yui-ac" ], TABBED_BODY_CLASS = "adv-search-tabbed-body",
			TAB_TITLE_PREFIX = /^crit\u00e8res\s+(sur\s+(les|le|la|l')\s*|de\s+|d')/i;

	/**
	 * Events of the search page: its criteria changed in place, or a chip asks for its criterion
	 */
	/**
	 * The type picked in the type menu is kept in the user preferences: the page searches it when the request
	 * names no type (search.get.js). "all" stands for every type.
	 */
	var SEARCH_TYPE_PREFERENCE = "fr.becpg.search.type", ALL_SEARCH_TYPES = "all";

	var CRITERIA_CHANGED_EVENT = "searchCriteriaChanged", EDIT_CRITERION_EVENT = "editSearchCriterion", DATATYPE_KEY = "datatype",
			MODE_ARGUMENT_PATTERN = /[?&]m=([^&]*)/, IGNORED_FIELD_NAME = "-", HELPER_FIELD_PATTERN = /(_removed|_isListProperty|-mode)$/, FIELD_CONTROL_SUFFIXES = [ "-cntrl-autocomplete-input", "-autocomplete",
					"-entry", "-cntrl-date", "-cntrl-min", "" ];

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
		Bubbling.on(CRITERIA_CHANGED_EVENT, this.onSearchCriteriaChanged, this);
		Bubbling.on(EDIT_CRITERION_EVENT, this.onEditSearchCriterion, this);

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
				// The panel opens under any type: without one it tells to pick it first and lists the types.
				// It is a menu of its own, opened from the filters column or from a chip
				this.widgets.formPanel = new YAHOO.widget.Menu(this.id + "-adv-search-panel", {
					zindex : FORM_PANEL_ZINDEX,
					// the panel closes itself on a click really outside it: the YUI rule closed it when a field of
					// a tab opened its own floating list, or when a click re-rendered the clicked element
					clicktohide : false,
					constraintoviewport : true
				});
				this.widgets.formPanel.render();
				this._setupFormPanel();
			}

			// search YUI button and menus
			this.widgets.searchButton1 = Alfresco.util.createYUIButton(this, "search-button-1", this.onSearchClick);
			this.widgets.searchButton2 = Alfresco.util.createYUIButton(this, "search-button-2", this.onSearchClick);

			this.widgets.formButton = Alfresco.util.createYUIButton(this, "selected-form-button", function(p_sType, p_aArgs) {
				var form = this._findFormByLabel(YAHOO.lang.trim(p_aArgs[1].element.textContent));
				if (form) {
					this.selectForm(form);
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
			} else {
				this._showTypeChoice(true);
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
		 * The type menu is split in groups: a picked entry is found by its label.
		 */
		_findFormByLabel : function ADVSearch__findFormByLabel(label) {
			for (var i = 0; i < this.options.searchForms.length; i++) {
				if (this.options.searchForms[i].label === label) {
					return this.options.searchForms[i];
				}
			}
			return null;
		},

		/**
		 * Makes a type the one searched: its criteria form shows in the panel, or, for all types,
		 * the panel lists the types to pick from.
		 *
		 * @method selectForm
		 * @param form {object} a search form
		 */
		selectForm : function ADVSearch_selectForm(form) {
			this._saveSearchType(form);
			this.widgets.formButton.set("label", form.label + " " + Alfresco.constants.MENU_ARROW_SYMBOL);
			this.widgets.formButton.set("title", form.description);
			if (form.type == null) {
				this.currentForm = null;
				this._hideForms();
				this._showTypeChoice(true);
				this._updateFilterButtonLabel(0);
			} else {
				this._showTypeChoice(false);
				this.renderFormTemplate(form);
			}
		},

		/**
		 * Remembers the picked type for the next searches of the user.
		 */
		_saveSearchType : function ADVSearch__saveSearchType(form) {
			if (!this.preferencesService) {
				this.preferencesService = new Alfresco.service.Preferences();
			}
			this.preferencesService.set(SEARCH_TYPE_PREFERENCE, form.type != null ? form.type : ALL_SEARCH_TYPES);
		},

		_hideForms : function ADVSearch__hideForms() {
			var children = Dom.get(this.id + "-forms").children;
			for (var i = 0; i < children.length; i++) {
				Dom.addClass(children[i], HIDDEN_CLASS);
			}
		},

		/**
		 * Without a type the panel has no criteria: it says so and lists the types, a click on one
		 * loading its criteria in place.
		 */
		_showTypeChoice : function ADVSearch__showTypeChoice(isShown) {
			var hint = Dom.get(this.id + "-forms-hint"), types = Dom.get(this.id + "-forms-types");
			if (!hint || !types) {
				return;
			}
			if (isShown && types.children.length === 0) {
				this._renderTypeChoice(types);
			}
			Dom[isShown ? "removeClass" : "addClass"](hint, HIDDEN_CLASS);
			Dom[isShown ? "removeClass" : "addClass"](types, HIDDEN_CLASS);
			// nothing to reset without criteria
			Dom[isShown ? "addClass" : "removeClass"](this.id + "-adv-reset", HIDDEN_CLASS);
		},

		_renderTypeChoice : function ADVSearch__renderTypeChoice(container) {
			for (var i = 0; i < this.options.searchForms.length; i++) {
				var form = this.options.searchForms[i];
				if (form.type != null) {
					var button = document.createElement("button");
					button.type = "button";
					button.className = "adv-search-type";
					button.appendChild(document.createTextNode(form.label));
					Event.on(button, "click", this._createTypeChoiceHandler(form), this, true);
					container.appendChild(button);
				}
			}
		},

		_createTypeChoiceHandler : function ADVSearch__createTypeChoiceHandler(form) {
			return function(e) {
				Event.stopEvent(e);
				this.selectForm(form);
			};
		},

		/**
		 * The criteria panel: its button tells whether it is open, Escape and "Close" shut it and give
		 * the focus back to the button, "Reset" empties the criteria.
		 *
		 * @method _setupFormPanel
		 */
		_setupFormPanel : function ADVSearch__setupFormPanel() {
			var menu = this.widgets.formPanel, panel = Dom.get(this.id + "-adv-search-panel"), button = this._getFilterButtonElement();
			menu.subscribe("show", function() {
				button.setAttribute("aria-expanded", "true");
				this._focusFirstCriterion();
			}, this, true);
			menu.subscribe("hide", function() {
				button.setAttribute("aria-expanded", "false");
				if (Dom.isAncestor(panel, document.activeElement) || document.activeElement === document.body) {
					button.focus();
				}
			}, this, true);
			Event.on(panel, "keydown", function(e) {
				if (e.keyCode === KEY.ESCAPE) {
					Event.stopEvent(e);
					this.closeFormPanel();
				}
			}, this, true);
			Event.on(this.id + "-adv-close", "click", this.closeFormPanel, this, true);
			Event.on(this.id + "-adv-reset", "click", this.resetCriteria, this, true);
			// a click outside the panel closes it on mouse down: the click on the button then must not open it again
			Event.on(button, "mousedown", function() {
				this.formPanelWasOpen = this._isFormPanelOpen();
			}, this, true);
			Event.on(button, "click", this.onFormPanelButtonClick, this, true);
			Event.on(document, "mousedown", function(e) {
				if (this._isFormPanelOpen() && this._isOutsideFormPanel(Event.getTarget(e), panel, button)) {
					this.widgets.formPanel.hide();
				}
			}, this, true);
		},

		/**
		 * A click is outside the panel unless it lands in the panel, on its button, in a floating list or
		 * calendar a field opened, or on an element no longer in the page (re-rendered by the click).
		 */
		_isOutsideFormPanel : function ADVSearch__isOutsideFormPanel(target, panel, button) {
			if (!target || !document.documentElement.contains(target)) {
				return false;
			}
			return !Dom.getAncestorBy(target, function(el) {
				return el === panel || el === button || Dom.hasClass(el, FLOATING_PICKER_CLASSES[0]) || Dom.hasClass(el, FLOATING_PICKER_CLASSES[1])
						|| Dom.hasClass(el, FLOATING_PICKER_CLASSES[2]);
			}) && target !== panel && target !== button;
		},

		/**
		 * Opens the criteria panel, or closes it when it is open.
		 *
		 * @method onFormPanelButtonClick
		 */
		onFormPanelButtonClick : function ADVSearch_onFormPanelButtonClick(e) {
			var wasOpen = this.formPanelWasOpen !== undefined ? this.formPanelWasOpen : this._isFormPanelOpen();
			this.formPanelWasOpen = undefined;
			Event.preventDefault(e);
			if (wasOpen) {
				this.closeFormPanel();
			} else {
				this.showFormPanel();
			}
		},

		/**
		 * Opens the criteria panel under its button, the filters column being opened first when the
		 * user closed it.
		 *
		 * @method showFormPanel
		 */
		showFormPanel : function ADVSearch_showFormPanel() {
			var menu = this.widgets.formPanel, button = this._getFilterButtonElement();
			if (button.offsetParent === null) {
				Bubbling.fire(SHOW_FACETS_EVENT);
			}
			menu.cfg.setProperty("context", [ button, FORM_PANEL_ALIGNMENT[0], FORM_PANEL_ALIGNMENT[1] ]);
			menu.show();
			menu.align();
		},

		_isFormPanelOpen : function ADVSearch__isFormPanelOpen() {
			return this.widgets.formPanel != null && this.widgets.formPanel.cfg.getProperty("visible") === true;
		},

		_getFilterButtonElement : function ADVSearch__getFilterButtonElement() {
			return Dom.get(this.id + "-adv-search-button");
		},

		/**
		 * @method closeFormPanel
		 */
		closeFormPanel : function ADVSearch_closeFormPanel() {
			this.widgets.formPanel.hide();
			this._getFilterButtonElement().focus();
		},

		/**
		 * Empties every criterion of the current form, the search running only on "Search".
		 *
		 * @method resetCriteria
		 */
		resetCriteria : function ADVSearch_resetCriteria() {
			if (!this.currentForm || !this.currentForm.runtime) {
				return;
			}
			var elForm = Dom.get(this.currentForm.runtime.formId);
			for (var i = 0; i < elForm.elements.length; i++) {
				this._clearElement(elForm.elements[i]);
			}
			Bubbling.fire("formContentsUpdated");
			this._updateTabCounts(elForm);
		},

		_clearElement : function ADVSearch__clearElement(element) {
			if (element.type === "button" || element.type === "submit") {
				return;
			}
			if (element.type === "checkbox" || element.type === "radio") {
				element.checked = false;
			} else if (element.tagName === "SELECT") {
				for (var j = 0; j < element.options.length; j++) {
					element.options[j].selected = false;
				}
				element.selectedIndex = element.multiple ? -1 : 0;
			} else {
				this._applySavedValue(element, "");
			}
		},

		_focusFirstCriterion : function ADVSearch__focusFirstCriterion() {
			var panel = Dom.get(this.id + "-adv-search-panel"), tab = Selector.query("ul." + TABS_CLASS + " li." + TAB_SELECTED_CLASS, panel, true);
			var target = tab || Selector.query("input:not([type=hidden]), select, textarea, button.adv-search-type", panel, true);
			if (target && target.offsetParent !== null) {
				target.focus();
			}
		},

		/**
		 * The search page changed its criteria in place (a facet, a chip): the form follows.
		 *
		 * @method onSearchCriteriaChanged
		 */
		onSearchCriteriaChanged : function ADVSearch_onSearchCriteriaChanged(layer, args) {
			var previous = this._parseQuery(args[1].previousQuery), next = this._parseQuery(args[1].searchQuery);
			this.options.savedQuery = args[1].searchQuery;
			if (!this.currentForm || !this.currentForm.runtime) {
				return;
			}
			var elForm = Dom.get(this.currentForm.runtime.formId), keys = this._getChangedKeys(previous, next);
			for (var i = 0; i < elForm.elements.length; i++) {
				if (beCPG.util.contains(keys, elForm.elements[i].name)) {
					this._applySavedValue(elForm.elements[i], this._toFieldValue(next[elForm.elements[i].name]));
				}
			}
			Bubbling.fire("formContentsUpdated");
			this._updateTabCounts(elForm);
		},

		_getChangedKeys : function ADVSearch__getChangedKeys(previous, next) {
			var keys = [], key;
			for (key in previous) {
				if (previous.hasOwnProperty(key) && YAHOO.lang.JSON.stringify(previous[key]) !== YAHOO.lang.JSON.stringify(next[key])) {
					keys.push(key);
				}
			}
			for (key in next) {
				if (next.hasOwnProperty(key) && !previous.hasOwnProperty(key)) {
					keys.push(key);
				}
			}
			return keys;
		},

		_parseQuery : function ADVSearch__parseQuery(query) {
			try {
				return query && query.length !== 0 ? YAHOO.lang.JSON.parse(query) : {};
			} catch (e) {
				return {};
			}
		},

		/**
		 * A multi-value criterion of the facets fills a form field as a comma separated list.
		 */
		_toFieldValue : function ADVSearch__toFieldValue(value) {
			if (value === undefined || value === null) {
				return "";
			}
			return YAHOO.lang.isArray(value) ? value.join(",") : value;
		},

		/**
		 * A chip asks for its criterion: the panel opens on the tab holding it, the focus on its field.
		 *
		 * @method onEditSearchCriterion
		 */
		onEditSearchCriterion : function ADVSearch_onEditSearchCriterion(layer, args) {
			if (!this.widgets.formPanel || !this.currentForm || !this.currentForm.runtime) {
				return;
			}
			var elForm = Dom.get(this.currentForm.runtime.formId), element = this._findNamedElement(elForm, args[1].key);
			this.showFormPanel();
			if (element) {
				this._selectTabOf(elForm, element);
				this._focusField(element);
			}
		},

		_findNamedElement : function ADVSearch__findNamedElement(elForm, name) {
			for (var i = 0; i < elForm.elements.length; i++) {
				if (elForm.elements[i].name === name) {
					return elForm.elements[i];
				}
			}
			return null;
		},

		_selectTabOf : function ADVSearch__selectTabOf(elForm, element) {
			var tabs = Selector.query("ul." + TABS_CLASS, elForm, true), sets = this._getTopLevelSets(elForm);
			for (var i = 0; tabs && i < sets.length; i++) {
				if (Dom.isAncestor(sets[i], element)) {
					this._selectSetTab(tabs, sets, i);
					return;
				}
			}
		},

		/**
		 * Focuses the visible control of a field: its picker, its list or its own input.
		 */
		_focusField : function ADVSearch__focusField(element) {
			for (var i = 0; i < FIELD_CONTROL_SUFFIXES.length; i++) {
				var control = FIELD_CONTROL_SUFFIXES[i].length !== 0 ? Dom.get(element.id + FIELD_CONTROL_SUFFIXES[i]) : element;
				if (control && control.offsetParent !== null && control.focus) {
					control.focus();
					return;
				}
			}
			var field = Dom.getAncestorByClassName(element, "form-field"), focusable = field ? Selector.query("input:not([type=hidden]), select, textarea, button", field, true) : null;
			if (focusable) {
				focusable.focus();
			}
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
		 * Turns the sets of a criteria form into tabs, once per form: a long form then fits the panel
		 * instead of running down the page. The tabs follow the ARIA tab pattern (arrow keys, Home and
		 * End) and each one counts its filled criteria.
		 *
		 * @method _showSetsAsTabs
		 * @private
		 */
		_showSetsAsTabs : function ADVSearch__showSetsAsTabs(formEl) {
			var sets = this._getTopLevelSets(formEl);
			if (sets.length < MIN_TABBED_SETS || Dom.hasClass(formEl, TABBED_FORM_CLASS)) {
				this._watchCriteriaCount(formEl);
				return;
			}
			Dom.addClass(formEl, TABBED_FORM_CLASS);
			var tabs = document.createElement("ul");
			tabs.className = TABS_CLASS;
			tabs.setAttribute("role", "tablist");
			tabs.setAttribute("aria-label", this.msg("label.criteria-tabs"));
			for (var i = 0; i < sets.length; i++) {
				tabs.appendChild(this._createSetTab(formEl, sets[i], i));
			}
			tabs.setAttribute("aria-orientation", "vertical");
			Dom.addClass(sets[0].parentNode, TABBED_BODY_CLASS);
			sets[0].parentNode.insertBefore(tabs, sets[0]);
			Event.on(tabs, "click", function(e) {
				var tab = Dom.getAncestorByTagName(Event.getTarget(e), "li") || Event.getTarget(e);
				if (tab.tagName === "LI") {
					this._selectSetTab(tabs, sets, Array.prototype.indexOf.call(tabs.children, tab));
				}
			}, this, true);
			Event.on(tabs, "keydown", function(e) {
				this._onTabKeyDown(e, tabs, sets);
			}, this, true);
			this._selectSetTab(tabs, sets, 0);
			this._watchCriteriaCount(formEl);
		},

		_createSetTab : function ADVSearch__createSetTab(formEl, set, index) {
			var title = Selector.query(SET_TITLE_SELECTOR, set, true), tab = document.createElement("li"), label = document.createElement("span"),
					count = document.createElement("span");
			set.id = set.id || formEl.id + "-set-" + index;
			tab.id = formEl.id + "-tab-" + index;
			tab.setAttribute("role", "tab");
			tab.setAttribute("aria-controls", set.id);
			set.setAttribute("role", "tabpanel");
			set.setAttribute("aria-labelledby", tab.id);
			label.className = TAB_LABEL_CLASS;
			var fullTitle = title ? title.textContent.replace(/\s+/g, " ").trim() : String(index + 1);
			label.appendChild(document.createTextNode(this._shortTabTitle(fullTitle)));
			tab.setAttribute("title", fullTitle);
			count.className = TAB_COUNT_CLASS + " " + HIDDEN_CLASS;
			tab.appendChild(label);
			tab.appendChild(count);
			return tab;
		},

		/**
		 * "Critères sur les ingrédients" reads "Ingrédients" in the list of tabs, the full title staying as
		 * its tooltip.
		 */
		_shortTabTitle : function ADVSearch__shortTabTitle(title) {
			var shortTitle = title.replace(TAB_TITLE_PREFIX, "");
			return shortTitle.length > 0 ? shortTitle.charAt(0).toUpperCase() + shortTitle.substring(1) : title;
		},

		/**
		 * Up/left and down/right move to the previous and next tab, Home and End to the first and last.
		 */
		_onTabKeyDown : function ADVSearch__onTabKeyDown(e, tabs, sets) {
			var current = Array.prototype.indexOf.call(tabs.children, Event.getTarget(e)), last = sets.length - 1, next = null;
			switch (e.keyCode) {
			case KEY.UP:
			case KEY.LEFT:
				next = current <= 0 ? last : current - 1;
				break;
			case KEY.DOWN:
			case KEY.RIGHT:
				next = current >= last ? 0 : current + 1;
				break;
			case KEY.HOME:
				next = 0;
				break;
			case KEY.END:
				next = last;
				break;
			}
			if (next !== null && current >= 0) {
				Event.preventDefault(e);
				this._selectSetTab(tabs, sets, next);
				tabs.children[next].focus();
			}
		},

		/**
		 * Counts again the filled criteria of each tab and of the whole form whenever a field changes.
		 */
		_watchCriteriaCount : function ADVSearch__watchCriteriaCount(formEl) {
			if (formEl.getAttribute("data-counted") === "true") {
				this._updateTabCounts(formEl);
				return;
			}
			formEl.setAttribute("data-counted", "true");
			var update = function() {
				this._updateTabCounts(formEl);
			};
			Event.on(formEl, "change", update, this, true);
			Event.on(formEl, "input", update, this, true);
			Bubbling.on("formContentsUpdated", function() {
				var me = this;
				window.setTimeout(function() {
					me._updateTabCounts(formEl);
				}, 0);
			}, this);
			this._updateTabCounts(formEl);
		},

		_updateTabCounts : function ADVSearch__updateTabCounts(formEl) {
			var tabs = Selector.query("ul." + TABS_CLASS, formEl, true), sets = this._getTopLevelSets(formEl);
			for (var i = 0; tabs && i < sets.length; i++) {
				var count = this._countFilledCriteria(sets[i]), badge = Dom.getElementsByClassName(TAB_COUNT_CLASS, "span", tabs.children[i])[0];
				badge.innerHTML = count > 0 ? String(count) : "";
				badge.setAttribute("aria-label", this.msg("label.criteria-count", count));
				Dom[count > 0 ? "removeClass" : "addClass"](badge, HIDDEN_CLASS);
			}
			if (!Dom.hasClass(formEl.parentNode, HIDDEN_CLASS)) {
				this._updateFilterButtonLabel(this._countFilledCriteria(formEl));
			}
		},

		/**
		 * The named fields of a part of the form holding a value; the empty "-" fields of the forms
		 * runtime and the removed values of the pickers do not count.
		 */
		_countFilledCriteria : function ADVSearch__countFilledCriteria(container) {
			var elements = Selector.query("[name]", container), names = [];
			for (var i = 0; i < elements.length; i++) {
				var element = elements[i], name = element.name;
				if (name && name !== IGNORED_FIELD_NAME && !HELPER_FIELD_PATTERN.test(name) && !beCPG.util.contains(names, name) && this._hasValue(element)) {
					names.push(name);
				}
			}
			return names.length;
		},

		_hasValue : function ADVSearch__hasValue(element) {
			if (element.type === "button" || element.type === "submit") {
				return false;
			}
			if (element.type === "checkbox" || element.type === "radio") {
				return element.checked && element.value !== "" && element.value !== "false";
			}
			var value = YAHOO.lang.trim(String(element.value || ""));
			return value.length !== 0 && value !== "|";
		},

		_updateFilterButtonLabel : function ADVSearch__updateFilterButtonLabel(count) {
			if (this.widgets.formPanel) {
				var label = count > 0 ? this.msg("search.form.filter.count", count) : this.msg("search.form.filter"),
						labelElement = Selector.query(".search-criteria-label", this._getFilterButtonElement(), true);
				if (labelElement) {
					labelElement.textContent = label;
				}
			}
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
				var isSelected = i === index;
				Dom[isSelected ? "removeClass" : "addClass"](sets[i], HIDDEN_CLASS);
				Dom[isSelected ? "addClass" : "removeClass"](tabs.children[i], TAB_SELECTED_CLASS);
				tabs.children[i].setAttribute("aria-selected", String(isSelected));
				tabs.children[i].setAttribute("tabindex", isSelected ? "0" : "-1");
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
			this.showFormPanel();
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

				// display cached form element
				Dom.removeClass(form.htmlid, "hidden");
				me._showSetsAsTabs(Dom.get(form.htmlid));
				me._openFormPanelWhenAsked();

				// a form loaded from the open panel keeps the focus in the panel, else it goes to the search field
				if (me._isFormPanelOpen()) {
					me._focusFirstCriterion();
				} else {
					Dom.get(me.id + "-search-text").focus();
				}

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
					var element = elForm.elements[i], name = element.name;
					if (name != undefined && name !== IGNORED_FIELD_NAME) {
						var savedValue = this._toFieldValue(savedQuery[name]);
						if (savedValue !== "") {
							this._applySavedValue(element, savedValue);
						}
					}
				}

				Bubbling.fire("formContentsUpdated");
			}
		},

		/**
		 * Sets a value of the search criteria into a form field, an empty value clearing it: check
		 * boxes, radio groups, ranges, pickers and the hidden fields of lists each take it their way.
		 *
		 * @method _applySavedValue
		 * @param element {HTMLElement} a named element of the form
		 * @param savedValue {string} the value, "" to clear
		 */
		_applySavedValue : function ADVSearch__applySavedValue(element, savedValue) {
			var name = element.name;
			if (element.type === "checkbox") {
				element.checked = (savedValue === "true");
			} else if (element.type === "radio") {
				// radio groups such as boolean.ftl submit the value of the checked radio (e.g. "=true" in search mode)
				element.checked = (element.value === savedValue);
			} else if (name.match("-range$") == "-range") {
				this._applyRangeValue(element, savedValue);
			} else if (name.indexOf("assoc_") === 0 && name.indexOf("_added") > 0) {
				element.value = savedValue;
				this._refreshAutocomplete(element, savedValue);
			} else if (name.indexOf("assoc_") !== 0) {
				element.value = savedValue;
				if (element.type === "hidden") {
					this._refreshAutocomplete(element, savedValue);
				}
			}
			// reverse value setting doesn't work with checkboxes or multi-select boxes because of the
			// hidden field used to store the underlying field value
			if (element.type === "hidden") {
				this._applyEntryValue(element, savedValue);
			}
		},

		_applyRangeValue : function ADVSearch__applyRangeValue(element, savedValue) {
			var cntrl = Dom.get(element.id + "-cntrl-min"), separator = savedValue.indexOf("|");
			if (cntrl) {
				cntrl.value = separator < 0 ? "" : savedValue.substring(0, separator);
				Dom.get(element.id + "-cntrl-max").value = separator < 0 ? "" : savedValue.substring(separator + 1);
			}
			// a date range control handles the value of its hidden field
			element.value = savedValue;
		},

		_refreshAutocomplete : function ADVSearch__refreshAutocomplete(element, savedValue) {
			var cleanElementId = element.id.split("-")[0];
			if (Dom.get(cleanElementId + "-autocomplete") != null) {
				Bubbling.fire(cleanElementId + "refreshContent", savedValue, this);
			}
		},

		_applyEntryValue : function ADVSearch__applyEntryValue(element, savedValue) {
			var cntrl = Dom.get(element.id + "-entry");
			if (!cntrl) {
				return;
			}
			switch (cntrl.type) {
			case "checkbox":
				cntrl.checked = (savedValue === "true");
				break;
			case "select-multiple":
				var values = savedValue.split(",");
				for (var k = 0; k < cntrl.options.length; k++) {
					var optionValue = cntrl.options[k].value;
					cntrl.options[k].selected = optionValue !== ""
							&& (beCPG.util.contains(values, optionValue) || beCPG.util.contains(values, optionValue.replace(/^=/, "")));
				}
				break;
			default:
				cntrl.value = savedValue;
				break;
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
					query : encodeURIComponent(YAHOO.lang.JSON.stringify(this._keepOtherCriteria(this.cleanFilterData(formData)))),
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

			window.location.href = url + this._getModeArgument();
		},

		/**
		 * The criteria the form does not hold (the facets of the Search Manager, the values of a
		 * multi-value facet) stay in the search, as long as the type does not change.
		 */
		_keepOtherCriteria : function ADVSearch__keepOtherCriteria(criteria) {
			var current = this._parseQuery(this.options.savedQuery), elForm = Dom.get(this.currentForm.runtime.formId);
			if (current[DATATYPE_KEY] !== criteria[DATATYPE_KEY]) {
				return criteria;
			}
			for ( var key in current) {
				if (!current.hasOwnProperty(key)) {
					continue;
				}
				var isFormField = this._findNamedElement(elForm, key) !== null;
				if (!isFormField && criteria[key] === undefined) {
					criteria[key] = current[key];
				} else if (YAHOO.lang.isArray(current[key]) && criteria[key] === current[key].join(",")) {
					criteria[key] = current[key];
				}
			}
			return criteria;
		},

		/**
		 * The search by meaning, when the page runs one, stays on with the new criteria.
		 */
		_getModeArgument : function ADVSearch__getModeArgument() {
			var match = window.location.search.match(MODE_ARGUMENT_PATTERN);
			return match ? "&m=" + match[1] : "";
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
