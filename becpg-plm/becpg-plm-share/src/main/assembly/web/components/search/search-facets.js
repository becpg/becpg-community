/**
 * Facets of the search page: the column of filters counted over the results.
 *
 * Each facet is a collapsible group listing its first values, the others behind "Show more". A value
 * the repository marks as part of a multi-value facet adds to the values already picked in that facet
 * (any of them matches); any other facet keeps a single value. The generic facets of the Alfresco Search
 * Manager (creator, dates, size, format) start collapsed unless one of their values is picked; the business
 * facets (family, state, suppliers...) start open.
 *
 * Mixed into beCPG.custom.Search, whose criteria helpers it uses.
 *
 * @namespace beCPG.component
 * @class beCPG.component.SearchFacets
 */
(function() {

	var Dom = YAHOO.util.Dom, Event = YAHOO.util.Event, $html = Alfresco.util.encodeHTML;

	var FACETS_SUFFIX = "-facets", FACETS_TOGGLE_SUFFIX = "-facets-toggle", HIDDEN_CLASS = "hidden", SELECTED_CLASS = "selected",
			COLLAPSED_CLASS = "is-collapsed", GENERIC_FACET_PREFIX = "cm:", OPEN_CLASS = "is-open", EXPANDED_ATTRIBUTE = "aria-expanded", PRESSED_ATTRIBUTE = "aria-pressed";

	var VALUE_CLASS = "search-facet-value", TOGGLE_CLASS = "search-facet-toggle", MORE_CLASS = "search-facet-more",
			FACET_ATTRIBUTE = "data-facet", FIELD_ATTRIBUTE = "data-field", CRITERION_ATTRIBUTE = "data-criterion", VALUE_ATTRIBUTE = "data-value",
			MULTIPLE_ATTRIBUTE = "data-multiple", TRUE = "true";

	var PROPERTY_CRITERION_PREFIX = "prop_", NODEREF_CRITERION_SUFFIX = "_added", HIERARCHY_FIELD = "Hierarchy", NODEREF_PATTERN = /^\w+:\/\/\w+\/.+/,
			FIELD_SEPARATOR = ",", DEFAULT_FACETS_KEY = "default";

	/**
	 * Values listed before "Show more", and the address of the Search Manager
	 */
	var VISIBLE_VALUES = 5, SEARCH_MANAGER_PAGE = "dp/ws/faceted-search-config";

	beCPG.component.SearchFacets = function() {
	};

	beCPG.component.SearchFacets.prototype = {

		/**
		 * Listens to the clicks in the facet column and on its toggle of the narrow layouts.
		 *
		 * @method setupFacets
		 */
		setupFacets : function SearchFacets_setupFacets() {
			this.facetStates = {};
			this.facetLabels = {};
			Event.on(this.id + FACETS_SUFFIX, "click", this.onFacetClick, this, true);
			Event.on(this.id + FACETS_TOGGLE_SUFFIX, "click", this.onFacetsToggleClick, this, true);
		},

		/**
		 * Draws the facets of the search, the values already picked being marked.
		 *
		 * @method renderFacets
		 * @param facets {Array} field, label, multiple flag and values (value, label, count, selected) of each facet
		 * @param fromCriteria {boolean} true to read the picked values from the criteria, not from the facets
		 */
		renderFacets : function SearchFacets_renderFacets(facets, fromCriteria) {
			var criteria = this._getSearchCriteria(), body = "", focusKey = this._getFocusedFacetKey();
			this.lastFacets = facets;
			this.facetsFromCriteria = fromCriteria === true;
			this.facetLabels = {};
			for (var i = 0; i < facets.length; i++) {
				body += this._renderFacet(facets[i], criteria, i);
			}
			var container = Dom.get(this.id + FACETS_SUFFIX), hasFacets = body.length !== 0;
			container.innerHTML = hasFacets ? this._renderFacetsHeader() + body : "";
			this._toggleClass(container, HIDDEN_CLASS, !hasFacets);
			this._toggleClass(this.id + FACETS_TOGGLE_SUFFIX, HIDDEN_CLASS, !hasFacets);
			this._updateFacetsToggle();
			this._restoreFacetFocus(container, focusKey);
		},

		/**
		 * Draws the last facets again after a failed search, the values picked read from the criteria
		 * of the search: the column keeps showing what the chips say.
		 *
		 * @method renderLastFacets
		 */
		renderLastFacets : function SearchFacets_renderLastFacets() {
			if (this.lastFacets) {
				this.renderFacets(this.lastFacets, true);
			}
		},

		/**
		 * Hides the facets, a search that does not count them (the similar products) having no use for them.
		 *
		 * @method hideFacets
		 */
		hideFacets : function SearchFacets_hideFacets() {
			Dom.addClass(this.id + FACETS_SUFFIX, HIDDEN_CLASS);
			Dom.addClass(this.id + FACETS_TOGGLE_SUFFIX, HIDDEN_CLASS);
		},

		_renderFacetsHeader : function SearchFacets__renderFacetsHeader() {
			var html = '<div class="search-facets-header"><h2 class="search-facets-heading">' + $html(this.msg("label.filters")) + '</h2>';
			if (this.options.canConfigureFacets) {
				html += '<a class="search-facets-config" href="' + Alfresco.constants.URL_PAGECONTEXT + SEARCH_MANAGER_PAGE + '" target="_blank" rel="noopener" title="'
						+ $html(this.msg("label.configure-facets")) + '"><span class="visually-hidden">' + $html(this.msg("label.configure-facets"))
						+ '</span></a>';
			}
			return html + '</div>';
		},

		_renderFacet : function SearchFacets__renderFacet(facet, criteria, index) {
			var facetId = this.id + "-facet-" + index, title = this._getFacetTitle(facet), values = facet.values || [], selectedCount = 0, items = "";
			var state = this._getFacetState(facet, criteria);
			for (var i = 0; i < values.length; i++) {
				var isSelected = this._isFacetValueSelected(facet, values[i], criteria);
				selectedCount += isSelected ? 1 : 0;
				this._rememberFacetLabel(facet, values[i], title);
				items += this._renderFacetValue(facet, values[i], isSelected, i >= VISIBLE_VALUES && !state.expanded && !isSelected);
			}
			var html = '<section class="search-facet' + (state.collapsed ? " " + COLLAPSED_CLASS : "") + '" ' + FACET_ATTRIBUTE + '="' + $html(facet.field)
					+ '"><h3 class="search-facet-heading"><button type="button" class="' + TOGGLE_CLASS + '" ' + EXPANDED_ATTRIBUTE + '="'
					+ (!state.collapsed) + '" aria-controls="' + facetId + '"><span class="search-facet-title">' + $html(title) + '</span>'
					+ (selectedCount > 0 ? '<span class="search-facet-selected-count">' + $html(this.msg("label.facet.selected", selectedCount)) + '</span>' : "")
					+ '</button></h3><div id="' + facetId + '" class="search-facet-body"><ul class="search-facet-values">' + items + '</ul>';
			if (values.length > VISIBLE_VALUES) {
				html += '<button type="button" class="' + MORE_CLASS + '" ' + EXPANDED_ATTRIBUTE + '="' + state.expanded + '">'
						+ $html(state.expanded ? this.msg("button.facet.less") : this.msg("button.facet.more", values.length - VISIBLE_VALUES)) + '</button>';
			}
			return html + '</div></section>';
		},

		_renderFacetValue : function SearchFacets__renderFacetValue(facet, value, isSelected, isHidden) {
			var label = value.label || value.value, multiple = this._isMultipleFacet(facet);
			return '<li' + (isHidden ? ' class="' + HIDDEN_CLASS + '"' : "") + '><button type="button" class="' + VALUE_CLASS + (multiple ? " is-multiple" : "")
					+ (isSelected ? " " + SELECTED_CLASS : "") + '" ' + PRESSED_ATTRIBUTE + '="' + isSelected + '" ' + FIELD_ATTRIBUTE + '="'
					+ $html(facet.field) + '" ' + CRITERION_ATTRIBUTE + '="' + $html(facet.criterion || "") + '" ' + VALUE_ATTRIBUTE + '="'
					+ $html(value.value) + '" ' + MULTIPLE_ATTRIBUTE + '="' + multiple + '"><span class="search-facet-check" aria-hidden="true"></span>'
					+ '<span class="search-facet-label" title="' + $html(label) + '">' + $html(label)
					+ (value.parentLabel ? '<span class="search-facet-parent">' + $html(value.parentLabel) + '</span>' : "")
					+ '</span><span class="search-facet-count">' + value.count + '<span class="visually-hidden"> '
					+ $html(this.msg(value.count === 1 ? "label.facet.result" : "label.facet.results")) + '</span></span></button></li>';
		},

		/**
		 * The collapsed and expanded state of a facet: the one the user left it in, else collapsed for a
		 * generic facet without picked value, open for the others.
		 */
		_getFacetState : function SearchFacets__getFacetState(facet, criteria) {
			var state = this.facetStates[facet.field];
			if (!state) {
				state = {
					collapsed : this._isGenericFacet(facet) && !this._hasFacetSelection(facet, criteria),
					expanded : false
				};
				this.facetStates[facet.field] = state;
			}
			if (state.collapsed && this._hasFacetSelection(facet, criteria)) {
				state.collapsed = false;
			}
			return state;
		},

		_hasFacetSelection : function SearchFacets__hasFacetSelection(facet, criteria) {
			var values = facet.values || [];
			for (var i = 0; i < values.length; i++) {
				if (this._isFacetValueSelected(facet, values[i], criteria)) {
					return true;
				}
			}
			return false;
		},

		/**
		 * A generic facet is an Alfresco content facet (cm: creator, dates, size, format) that the search
		 * configuration does not list: it is useful but secondary to the business facets.
		 */
		_isGenericFacet : function SearchFacets__isGenericFacet(facet) {
			var datatype = this._getSearchCriteria().datatype || "", fields = this.options.facetFields[datatype]
					|| this.options.facetFields[DEFAULT_FACETS_KEY] || "";
			return facet.field.indexOf(GENERIC_FACET_PREFIX) === 0 && beCPG.util.contains(fields.split(FIELD_SEPARATOR), facet.field) === false;
		},

		/**
		 * A value is picked when the repository says so, else when the criteria of the search hold it.
		 */
		_isFacetValueSelected : function SearchFacets__isFacetValueSelected(facet, value, criteria) {
			if (!this.facetsFromCriteria && (value.selected === true || value.selected === false)) {
				return value.selected;
			}
			return this._hasCriterionValue(criteria, this._getFacetCriterionKey(facet.field, value.value, facet.criterion), value.value);
		},

		/**
		 * Only a facet the repository marks as multi-value takes several values; ranges never do.
		 */
		_isMultipleFacet : function SearchFacets__isMultipleFacet(facet) {
			return facet.multiple === true;
		},

		_rememberFacetLabel : function SearchFacets__rememberFacetLabel(facet, value, title) {
			var key = this._getFacetCriterionKey(facet.field, value.value, facet.criterion);
			this.facetLabels[key] = this.facetLabels[key] || {
				title : title,
				values : {}
			};
			this.facetLabels[key].values[value.value] = value.label || value.value;
		},

		/**
		 * The title and value label a facet gave to a criterion, for the applied filter chips.
		 *
		 * @method getFacetLabel
		 * @param key {string} the criterion
		 * @param value {string} its value
		 * @return {object} title and label, each null when no facet knows them
		 */
		getFacetLabel : function SearchFacets_getFacetLabel(key, value) {
			var labels = this.facetLabels ? this.facetLabels[key] : null;
			return {
				title : labels ? labels.title : null,
				label : labels && labels.values[value] !== undefined ? labels.values[value] : null
			};
		},

		/**
		 * The title of a facet: a Search Manager message key the repository does not know is
		 * looked up in the Share messages, the title sent by the repository being the fallback.
		 */
		_getFacetTitle : function SearchFacets__getFacetTitle(facet) {
			if (facet.labelKey) {
				var title = this.msg(facet.labelKey);
				if (title !== facet.labelKey) {
					return title;
				}
			}
			return facet.label;
		},

		/**
		 * The criterion a facet value becomes: the one the repository names (date or size range,
		 * mimetype), else a node of a hierarchy is matched by the hierarchy criterion, any other
		 * node by the "added" criterion of its property.
		 */
		_getFacetCriterionKey : function SearchFacets__getFacetCriterionKey(field, value, criterion) {
			if (criterion) {
				return criterion;
			}
			var key = PROPERTY_CRITERION_PREFIX + field.replace(":", "_");
			if (NODEREF_PATTERN.test(value) && field.indexOf(HIERARCHY_FIELD) < 0) {
				key += NODEREF_CRITERION_SUFFIX;
			}
			return key;
		},

		/**
		 * Dispatches a click in the facet column: a value, the title of a group or "show more".
		 *
		 * @method onFacetClick
		 */
		onFacetClick : function SearchFacets_onFacetClick(e) {
			var button = this._getClickedButton(Event.getTarget(e));
			if (!button) {
				return;
			}
			Event.preventDefault(e);
			if (Dom.hasClass(button, VALUE_CLASS)) {
				this._toggleFacetValue(button);
			} else if (Dom.hasClass(button, TOGGLE_CLASS)) {
				this._toggleFacetGroup(button);
			} else if (Dom.hasClass(button, MORE_CLASS)) {
				this._toggleMoreValues(button);
			}
		},

		_getClickedButton : function SearchFacets__getClickedButton(target) {
			var container = Dom.get(this.id + FACETS_SUFFIX);
			while (target && target !== container && target.tagName !== "BUTTON") {
				target = target.parentNode;
			}
			return target && target.tagName === "BUTTON" ? target : null;
		},

		/**
		 * Picking a value narrows the results, picking it again lifts it; in a multi-value facet the
		 * value is added to those already picked.
		 */
		_toggleFacetValue : function SearchFacets__toggleFacetValue(button) {
			var criteria = this._getSearchCriteria(), value = button.getAttribute(VALUE_ATTRIBUTE),
					key = this._getFacetCriterionKey(button.getAttribute(FIELD_ATTRIBUTE), value, button.getAttribute(CRITERION_ATTRIBUTE));
			this._toggleCriterionValue(criteria, key, value, button.getAttribute(MULTIPLE_ATTRIBUTE) === TRUE);
			this.refreshSearch({
				searchQuery : YAHOO.lang.JSON.stringify(criteria)
			});
		},

		_toggleFacetGroup : function SearchFacets__toggleFacetGroup(button) {
			var section = Dom.getAncestorByTagName(button, "section"), state = this.facetStates[section.getAttribute(FACET_ATTRIBUTE)] || {};
			state.collapsed = !Dom.hasClass(section, COLLAPSED_CLASS);
			this._toggleClass(section, COLLAPSED_CLASS, state.collapsed);
			button.setAttribute(EXPANDED_ATTRIBUTE, String(!state.collapsed));
		},

		_toggleMoreValues : function SearchFacets__toggleMoreValues(button) {
			var section = Dom.getAncestorByTagName(button, "section"), state = this.facetStates[section.getAttribute(FACET_ATTRIBUTE)] || {},
					items = section.getElementsByTagName("li");
			state.expanded = button.getAttribute(EXPANDED_ATTRIBUTE) !== TRUE;
			for (var i = VISIBLE_VALUES; i < items.length; i++) {
				var isSelected = Dom.hasClass(Dom.getFirstChild(items[i]), SELECTED_CLASS);
				this._toggleClass(items[i], HIDDEN_CLASS, !state.expanded && !isSelected);
			}
			button.setAttribute(EXPANDED_ATTRIBUTE, String(state.expanded));
			button.innerHTML = $html(state.expanded ? this.msg("button.facet.less") : this.msg("button.facet.more", items.length - VISIBLE_VALUES));
			if (state.expanded && items[VISIBLE_VALUES]) {
				Dom.getFirstChild(items[VISIBLE_VALUES]).focus();
			}
		},

		/**
		 * On a narrow screen the facets sit above the results behind a "Filters" button.
		 *
		 * @method onFacetsToggleClick
		 */
		onFacetsToggleClick : function SearchFacets_onFacetsToggleClick() {
			var container = Dom.get(this.id + FACETS_SUFFIX);
			this._toggleClass(container, OPEN_CLASS, !Dom.hasClass(container, OPEN_CLASS));
			this._updateFacetsToggle();
		},

		_updateFacetsToggle : function SearchFacets__updateFacetsToggle() {
			var toggle = Dom.get(this.id + FACETS_TOGGLE_SUFFIX), count = this.getFilterCount();
			if (toggle) {
				toggle.setAttribute(EXPANDED_ATTRIBUTE, String(Dom.hasClass(this.id + FACETS_SUFFIX, OPEN_CLASS)));
				toggle.innerHTML = $html(count > 0 ? this.msg("label.filters.count", count) : this.msg("label.filters"));
			}
		},

		/**
		 * The facet value holding the focus, so that the redrawn column gives it back.
		 */
		_getFocusedFacetKey : function SearchFacets__getFocusedFacetKey() {
			var focused = document.activeElement, container = Dom.get(this.id + FACETS_SUFFIX);
			if (!focused || !container || !Dom.isAncestor(container, focused)) {
				return null;
			}
			return {
				field : focused.getAttribute(FIELD_ATTRIBUTE) || (Dom.getAncestorByTagName(focused, "section") || focused).getAttribute(FACET_ATTRIBUTE),
				value : focused.getAttribute(VALUE_ATTRIBUTE)
			};
		},

		_restoreFacetFocus : function SearchFacets__restoreFacetFocus(container, focusKey) {
			if (!focusKey) {
				return;
			}
			var buttons = container.getElementsByTagName("button");
			for (var i = 0; i < buttons.length; i++) {
				var field = buttons[i].getAttribute(FIELD_ATTRIBUTE), value = buttons[i].getAttribute(VALUE_ATTRIBUTE);
				if (field === focusKey.field && value === focusKey.value) {
					buttons[i].focus();
					return;
				}
			}
			container.setAttribute("tabindex", "-1");
			container.focus();
		}
	};
})();
