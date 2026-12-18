/**
 * What the search page tells about the search itself: the chips of the applied filters, the notices
 * of incomplete results, the empty and error states, the search tips and the semantic search toggle.
 *
 * Mixed into beCPG.custom.Search, whose state (searchTerm, searchMode, options.searchQuery...) it reads.
 *
 * @namespace beCPG.component
 * @class beCPG.component.SearchFilters
 */
(function() {

	var Dom = YAHOO.util.Dom, Event = YAHOO.util.Event, Selector = YAHOO.util.Selector, KeyListener = YAHOO.util.KeyListener,
			$html = Alfresco.util.encodeHTML;

	var APPLIED_SUFFIX = "-applied", NOTICES_SUFFIX = "-notices", EMPTY_SUFFIX = "-empty", HELP_SUFFIX = "-help", HELP_BUTTON_SUFFIX = "-help-button",
			MODE_SUFFIX = "-mode", FORMS_SUFFIX = "-forms", SEARCH_TEXT_SUFFIX = "-search-text", REPO_LINK_SUFFIX = "-repo-link", HIDDEN_CLASS = "hidden",
			ACTIVE_CLASS = "is-active", EXPANDED_ATTRIBUTE = "aria-expanded", PRESSED_ATTRIBUTE = "aria-pressed", RESULTS_SUFFIX = "-results",
			EMPTY_RESULTS_CLASS = "is-empty";

	var CHIP_ATTRIBUTE = "data-chip", EDIT_ATTRIBUTE = "data-edit", ACTION_ATTRIBUTE = "data-action", DATATYPE_KEY = "datatype";

	/**
	 * The notice line: its "learn more" opens the search tips, its close button hides it until the next search
	 */
	var NOTICE_MORE_CLASS = "search-notice-more", NOTICE_DISMISS_CLASS = "search-notice-dismiss", INFO_SUFFIX = "-search-info";

	/**
	 * Thousands are grouped with a narrow no-break space, as French typography does
	 */
	var THOUSANDS_PATTERN = /\B(?=(\d{3})+(?!\d))/g, THOUSANDS_SEPARATOR = "\u202f";

	/**
	 * Names of the nodes a criterion points to, read in one call per search and kept for the page
	 */
	var PICKER_ITEMS_URL = "api/forms/picker/items", NODEREF_VALUE_TYPE = "nodeRef", VALUE_LIST_SEPARATOR = ",",
			EXCLUDED_CRITERION_PATTERN = /Not_added$/, INCLUDED_CRITERION_SUFFIX = "And_added", EDIT_CRITERION_EVENT = "editSearchCriterion";

	/**
	 * Fields the forms runtime adds next to a criterion to tell how to read it: they are no criterion
	 */
	var HELPER_CRITERION_PATTERN = /(_isListProperty|-mode)$/, LIST_PROPERTY_SUFFIX = "_isListProperty", EXACT_MATCH_PREFIX = "=";

	/**
	 * Search modes: the keywords one is the default; the others rank by meaning
	 */
	var LEXICAL_MODE = "lexical", HYBRID_MODE = "hybrid", HYBRID_STORAGE_KEY = "fr.becpg.search.hybridAvailable";

	/**
	 * How a criterion value reads: ranges "min|max", node references, booleans
	 */
	var RANGE_SEPARATOR = "|", DATE_RANGE_SUFFIX = "-date-range", RANGE_SUFFIX = "-range", NODEREF_PATTERN = /^\w+:\/\/\w+\/.+/, TRUE_VALUE = "true",
			FALSE_VALUE = "false", KEY_PREFIX_PATTERN = /^(prop|assoc)_[^_]+_/, KEY_SUFFIX_PATTERN = /(_added|-date-range|-range)$/,
			LABEL_END_PATTERN = /[\s:*]+$/;

	var CHIP_TERM = "term", CHIP_TAG = "tag", CHIP_TYPE = "type", CHIP_CRITERION = "criterion", CHIP_MODE = "mode", CHIP_SIMILAR = "similar";

	var ACTION_REPOSITORY = "repository", ACTION_CLEAR = "clear-filters", ACTION_ALL_TYPES = "all-types", ACTION_MEANING = "meaning", ACTION_HELP = "help",
			ACTION_RETRY = "retry";

	beCPG.component.SearchFilters = function() {
	};

	beCPG.component.SearchFilters.prototype = {

		/**
		 * Wires the chips row, the empty state, the tips and the mode switch.
		 *
		 * @method setupSearchFilters
		 */
		setupSearchFilters : function SearchFilters_setupSearchFilters() {
			this.searchMode = this.options.initialSearchMode || LEXICAL_MODE;
			this.hybridAvailable = this._getStoredHybridAvailable();
			this.appliedFilters = [];
			Event.on(this.id + APPLIED_SUFFIX, "click", this.onChipClick, this, true);
			Event.on(this.id + EMPTY_SUFFIX, "click", this.onEmptyStateClick, this, true);
			Event.on(this.id + MODE_SUFFIX, "click", this.onModeClick, this, true);
			Event.on(this.id + NOTICES_SUFFIX, "click", this.onNoticeClick, this, true);
			// the labels of the criteria come with the criteria form, loaded after the first results
			YAHOO.Bubbling.on("afterFormRuntimeInit", this.onCriteriaFormLoaded, this);
			this.setupHelp();
			this.updateModeSwitch();
		},

		/* ---------------------------------------------------------------- criteria */

		/**
		 * States whether a criterion holds a value, the criterion being one value, a list of values or,
		 * for a list of values of the criteria form, their comma separated text.
		 */
		_hasCriterionValue : function SearchFilters__hasCriterionValue(criteria, key, value) {
			var values = this._getValuesOf(criteria, key);
			for (var i = 0; i < values.length; i++) {
				if (this._isSameValue(values[i], value)) {
					return true;
				}
			}
			return false;
		},

		/**
		 * The criteria form matches a list value exactly with a leading "=": "=Valid" is "Valid".
		 */
		_isSameValue : function SearchFilters__isSameValue(first, second) {
			var strip = function(value) {
				return String(value).indexOf(EXACT_MATCH_PREFIX) === 0 ? String(value).substring(1) : String(value);
			};
			return strip(first) === strip(second);
		},

		/**
		 * The values of a criterion, the comma separated text of a list of the criteria form split.
		 */
		_getValuesOf : function SearchFilters__getValuesOf(criteria, key) {
			var values = this._getCriterionValues(criteria[key]);
			if (values.length === 1 && criteria[key + LIST_PROPERTY_SUFFIX] === TRUE_VALUE) {
				return String(values[0]).split(VALUE_LIST_SEPARATOR);
			}
			return values;
		},

		/**
		 * Adds a value to a criterion or lifts it: a multi-value criterion keeps the other values.
		 */
		_toggleCriterionValue : function SearchFilters__toggleCriterionValue(criteria, key, value, isMultiple) {
			if (this._hasCriterionValue(criteria, key, value)) {
				this._removeCriterionValue(criteria, key, value);
			} else if (isMultiple) {
				criteria[key] = this._getValuesOf(criteria, key).concat([ value ]);
			} else {
				criteria[key] = value;
			}
		},

		_removeCriterionValue : function SearchFilters__removeCriterionValue(criteria, key, value) {
			var isFormList = !YAHOO.lang.isArray(criteria[key]) && criteria[key + LIST_PROPERTY_SUFFIX] === TRUE_VALUE,
					values = this._getValuesOf(criteria, key), kept = [];
			for (var i = 0; i < values.length; i++) {
				if (!this._isSameValue(values[i], value)) {
					kept.push(values[i]);
				}
			}
			if (kept.length === 0) {
				delete criteria[key];
			} else if (isFormList || kept.length === 1) {
				criteria[key] = kept.join(VALUE_LIST_SEPARATOR);
			} else {
				criteria[key] = kept;
			}
		},

		_getCriterionValues : function SearchFilters__getCriterionValues(current) {
			if (YAHOO.lang.isArray(current)) {
				return current.slice(0);
			}
			return current !== undefined && current !== null && current !== "" ? [ current ] : [];
		},

		/* ---------------------------------------------------------------- applied filter chips */

		/**
		 * The chips of the search: its words, its type, each value of its criteria, its mode and the
		 * products it looks like.
		 *
		 * @method getAppliedFilters
		 * @return {Array} kind, field, label and the key and value to lift of each chip
		 */
		getAppliedFilters : function SearchFilters_getAppliedFilters() {
			var criteria = this._getSearchCriteria(), chips = [];
			if (this.similarState) {
				return [ this._getSimilarChip() ];
			}
			if (this.searchTerm) {
				chips.push(this._createChip(CHIP_TERM, this.msg("label.chip.term"), this.msg("label.chip.quoted", this.searchTerm)));
			}
			if (this.searchTag) {
				chips.push(this._createChip(CHIP_TAG, this.msg("label.tags"), this.searchTag));
			}
			if (criteria[DATATYPE_KEY]) {
				chips.push(this._createChip(CHIP_TYPE, this.msg("label.chip.type"), this.options.typeLabels[criteria[DATATYPE_KEY]] || criteria[DATATYPE_KEY]));
			}
			this._addCriterionChips(criteria, chips);
			if (this.searchMode !== LEXICAL_MODE) {
				chips.push(this._createChip(CHIP_MODE, this.msg("label.chip.mode"), this.msg("search.mode.semantic.value")));
			}
			return chips;
		},

		_addCriterionChips : function SearchFilters__addCriterionChips(criteria, chips) {
			for ( var key in criteria) {
				if (criteria.hasOwnProperty(key) && key !== DATATYPE_KEY && !HELPER_CRITERION_PATTERN.test(key)) {
					var values = this._getValuesOf(criteria, key);
					for (var i = 0; i < values.length; i++) {
						var chip = this._describeCriterion(key, values[i]);
						chip.kind = CHIP_CRITERION;
						chip.key = key;
						chip.value = values[i];
						chips.push(chip);
					}
				}
			}
		},

		_createChip : function SearchFilters__createChip(kind, field, label) {
			return {
				kind : kind,
				field : field,
				label : label
			};
		},

		/**
		 * Draws the chips again once the criteria form gives their labels.
		 *
		 * @method onCriteriaFormLoaded
		 */
		onCriteriaFormLoaded : function SearchFilters_onCriteriaFormLoaded() {
			var me = this;
			window.setTimeout(function() {
				me.renderAppliedFilters();
				if (me._isStateCardShown() && me.resultsCount === 0 && !me.similarState) {
					me.renderEmptyState();
				}
			}, 0);
		},

		_isStateCardShown : function SearchFilters__isStateCardShown() {
			return !Dom.hasClass(this.id + EMPTY_SUFFIX, HIDDEN_CLASS);
		},

		_isEmptyStateShown : function SearchFilters__isEmptyStateShown() {
			return this._isStateCardShown() && Dom.getElementsByClassName("search-empty-card", "div", this.id + EMPTY_SUFFIX).length > 0
					&& Dom.getElementsByClassName("search-error-card", "div", this.id + EMPTY_SUFFIX).length === 0;
		},

		/**
		 * The number of criteria picked, the words, type and mode left aside.
		 *
		 * @method getFilterCount
		 */
		getFilterCount : function SearchFilters_getFilterCount() {
			var chips = this.getAppliedFilters(), count = 0;
			for (var i = 0; i < chips.length; i++) {
				count += chips[i].kind === CHIP_CRITERION ? 1 : 0;
			}
			return count;
		},

		/**
		 * Draws the chips row under the search field, with a "clear filters" action once a criterion is picked.
		 *
		 * @method renderAppliedFilters
		 */
		renderAppliedFilters : function SearchFilters_renderAppliedFilters() {
			var container = Dom.get(this.id + APPLIED_SUFFIX);
			this.appliedFilters = this.getAppliedFilters();
			if (!container) {
				return;
			}
			var html = '<span class="search-applied-label">' + $html(this.msg("label.active-filters")) + '</span>' + this._renderChips(this.appliedFilters);
			if (this.getFilterCount() > 0 || this.searchMode !== LEXICAL_MODE) {
				html += '<button type="button" class="search-chips-clear" ' + ACTION_ATTRIBUTE + '="' + ACTION_CLEAR + '">'
						+ $html(this.msg("button.clear-filters")) + '</button>';
			}
			container.innerHTML = html;
			// the empty state lists the chips itself
			this._toggleClass(container, HIDDEN_CLASS, this.appliedFilters.length === 0 || this._isEmptyStateShown());
			if (this.updateFacetsToggle) {
				this.updateFacetsToggle();
			}
			this.resolveChipNodeNames();
		},

		_renderChips : function SearchFilters__renderChips(chips) {
			var html = '<ul class="search-chips">';
			for (var i = 0; i < chips.length; i++) {
				var text = chips[i].field ? chips[i].field + " : " + chips[i].label : chips[i].label;
				var body = (chips[i].field ? '<span class="search-chip-field">' + $html(chips[i].field) + '</span> ' : "") + $html(chips[i].label);
				html += '<li class="search-chip search-chip-' + chips[i].kind + '">'
						+ (chips[i].editable ? '<button type="button" class="search-chip-text search-chip-edit" ' + EDIT_ATTRIBUTE + '="' + i + '" title="'
								+ $html(this.msg("button.chip.edit", text)) + '">' + body + '</button>' : '<span class="search-chip-text">' + body + '</span>')
						+ '<button type="button" class="search-chip-remove" ' + CHIP_ATTRIBUTE + '="' + i + '" aria-label="'
						+ $html(this.msg("button.chip.remove", text)) + '" title="' + $html(this.msg("button.chip.remove", text)) + '"></button></li>';
			}
			return html + '</ul>';
		},

		/**
		 * A click on a chip lifts it; a click on "clear filters" lifts every criterion.
		 *
		 * @method onChipClick
		 */
		onChipClick : function SearchFilters_onChipClick(e) {
			var target = this._getChipButton(Event.getTarget(e));
			if (target.getAttribute(EDIT_ATTRIBUTE) !== null) {
				YAHOO.Bubbling.fire(EDIT_CRITERION_EVENT, {
					key : this.appliedFilters[parseInt(target.getAttribute(EDIT_ATTRIBUTE), 10)].key
				});
			} else if (target.getAttribute(CHIP_ATTRIBUTE) !== null) {
				this.removeAppliedFilter(this.appliedFilters[parseInt(target.getAttribute(CHIP_ATTRIBUTE), 10)]);
			} else if (target.getAttribute(ACTION_ATTRIBUTE) === ACTION_CLEAR) {
				this.clearFilters();
			}
		},

		/**
		 * The button a click landed in: the field name of a chip is a span inside its button.
		 */
		_getChipButton : function SearchFilters__getChipButton(target) {
			while (target && target.tagName !== "BUTTON" && target.parentNode) {
				target = target.parentNode;
			}
			return target && target.getAttribute ? target : document.body;
		},

		/**
		 * Lifts one chip, the others staying as they are.
		 *
		 * @method removeAppliedFilter
		 * @param chip {object} a chip of getAppliedFilters
		 */
		removeAppliedFilter : function SearchFilters_removeAppliedFilter(chip) {
			var criteria = this._getSearchCriteria();
			switch (chip ? chip.kind : null) {
			case CHIP_TERM:
				Dom.get(this.id + SEARCH_TEXT_SUFFIX).value = "";
				this.refreshSearch({
					searchTerm : ""
				});
				break;
			case CHIP_TAG:
				this.refreshSearch({
					searchTag : ""
				});
				break;
			case CHIP_TYPE:
				this.refreshSearch({
					searchQuery : ""
				});
				break;
			case CHIP_CRITERION:
				this._removeCriterionValue(criteria, chip.key, chip.value);
				this.refreshSearch({
					searchQuery : this._stringifyCriteria(criteria)
				});
				break;
			case CHIP_MODE:
				this.setSearchMode(LEXICAL_MODE);
				break;
			case CHIP_SIMILAR:
				this.clearSimilar();
				break;
			}
		},

		/**
		 * Lifts every criterion and the meaning mode; the words and the type stay.
		 *
		 * @method clearFilters
		 */
		clearFilters : function SearchFilters_clearFilters() {
			var datatype = this._getSearchCriteria()[DATATYPE_KEY], criteria = {};
			if (datatype) {
				criteria[DATATYPE_KEY] = datatype;
			}
			this.similarState = null;
			this.refreshSearch({
				searchQuery : this._stringifyCriteria(criteria),
				searchMode : LEXICAL_MODE
			});
		},

		_stringifyCriteria : function SearchFilters__stringifyCriteria(criteria) {
			for ( var key in criteria) {
				if (criteria.hasOwnProperty(key)) {
					return YAHOO.lang.JSON.stringify(criteria);
				}
			}
			return "";
		},

		/**
		 * The field and value labels of a criterion: those of its facet, else those of the criteria
		 * form, else the criterion made readable.
		 */
		_describeCriterion : function SearchFilters__describeCriterion(key, value) {
			var facetLabel = this.getFacetLabel ? this.getFacetLabel(key, String(value).replace(/^=/, "")) : {}, element = this._findFormElement(key);
			return {
				field : facetLabel.title || this._getFormFieldLabel(this._getLabelElement(key, element)) || this._humanizeKey(key),
				label : this._negateIfExcluded(key, facetLabel.label || this._getFormValueLabel(element, value) || this._formatCriterionValue(key, value, element)),
				editable : element !== null
			};
		},

		/**
		 * An excluding criterion ("...Not") is named after its including twin ("...And"): "Ingredients:
		 * without Wheat" rather than "Ingredients not present: without Wheat".
		 */
		_getLabelElement : function SearchFilters__getLabelElement(key, element) {
			var twin = EXCLUDED_CRITERION_PATTERN.test(key) ? this._findFormElement(key.replace(EXCLUDED_CRITERION_PATTERN, INCLUDED_CRITERION_SUFFIX)) : null;
			return twin || element;
		},

		/**
		 * A criterion excluding values ("...Not" of the search configuration) reads "without ...".
		 */
		_negateIfExcluded : function SearchFilters__negateIfExcluded(key, label) {
			return EXCLUDED_CRITERION_PATTERN.test(key) ? this.msg("label.chip.without", label) : label;
		},

		_findFormElement : function SearchFilters__findFormElement(key) {
			var container = Dom.get(this.id + FORMS_SUFFIX);
			if (!container) {
				return null;
			}
			var elements = Selector.query("[name]", container);
			for (var i = 0; i < elements.length; i++) {
				if (elements[i].name === key) {
					return elements[i];
				}
			}
			return null;
		},

		_getFormFieldLabel : function SearchFilters__getFormFieldLabel(element) {
			var field = element ? Dom.getAncestorByClassName(element, "form-field") : null, label = field ? field.getElementsByTagName("label")[0] : null;
			return label ? YAHOO.lang.trim(label.textContent).replace(LABEL_END_PATTERN, "") : null;
		},

		_getFormValueLabel : function SearchFilters__getFormValueLabel(element, value) {
			var select = element && element.tagName === "SELECT" ? element : (element ? Dom.get(element.id + "-entry") : null);
			if (select && select.options) {
				for (var i = 0; i < select.options.length; i++) {
					if (this._isSameValue(select.options[i].value, value)) {
						return YAHOO.lang.trim(select.options[i].text);
					}
				}
			}
			var display = element ? Dom.get(element.id + "-cntrl-currentValueDisplay") : null, text = display ? YAHOO.lang.trim(display.textContent) : "";
			return text.length !== 0 ? text : null;
		},

		/**
		 * "prop_bcpg_legalName" reads "Legal name" when nothing better is known.
		 */
		_humanizeKey : function SearchFilters__humanizeKey(key) {
			var name = key.replace(KEY_PREFIX_PATTERN, "").replace(KEY_SUFFIX_PATTERN, "").replace(/([a-z])([A-Z])/g, "$1 $2").toLowerCase();
			return name.charAt(0).toUpperCase() + name.substring(1);
		},

		_formatCriterionValue : function SearchFilters__formatCriterionValue(key, value, element) {
			if (key.indexOf(RANGE_SUFFIX) > 0 && value.indexOf(RANGE_SEPARATOR) >= 0) {
				return this._formatRange(value.split(RANGE_SEPARATOR), key.indexOf(DATE_RANGE_SUFFIX) > 0);
			}
			if (value === TRUE_VALUE || value === FALSE_VALUE) {
				return this.msg(value === TRUE_VALUE ? "label.chip.yes" : "label.chip.no");
			}
			if (NODEREF_PATTERN.test(value)) {
				return this._getNodeNames(value);
			}
			if (element && (element.type === "text" || element.tagName === "TEXTAREA")) {
				return this.msg("label.chip.contains", value);
			}
			return value;
		},

		/**
		 * The names of the nodes of a criterion value, a placeholder until they are read.
		 */
		_getNodeNames : function SearchFilters__getNodeNames(value) {
			var nodeRefs = value.split(VALUE_LIST_SEPARATOR), names = [];
			this.nodeNames = this.nodeNames || {};
			for (var i = 0; i < nodeRefs.length; i++) {
				var name = this.nodeNames[nodeRefs[i]];
				if (name === undefined) {
					return this.msg("label.chip.loading");
				}
				names.push(name);
			}
			return names.join(", ");
		},

		/**
		 * Reads in one call the names of the nodes the chips point to and not known yet, then draws
		 * the chips again.
		 *
		 * @method resolveChipNodeNames
		 */
		resolveChipNodeNames : function SearchFilters_resolveChipNodeNames() {
			var nodeRefs = this._getUnknownNodeRefs();
			if (nodeRefs.length === 0) {
				return;
			}
			Alfresco.util.Ajax.jsonPost({
				url : Alfresco.constants.PROXY_URI + PICKER_ITEMS_URL,
				dataObj : {
					items : nodeRefs,
					itemValueType : NODEREF_VALUE_TYPE
				},
				successCallback : {
					fn : function(response) {
						this._storeNodeNames(nodeRefs, response.json && response.json.data ? response.json.data.items : []);
					},
					scope : this
				},
				failureCallback : {
					fn : function() {
						this._storeNodeNames(nodeRefs, []);
					},
					scope : this
				}
			});
		},

		_getUnknownNodeRefs : function SearchFilters__getUnknownNodeRefs() {
			var criteria = this._getSearchCriteria(), unknown = [];
			this.nodeNames = this.nodeNames || {};
			for ( var key in criteria) {
				var values = criteria.hasOwnProperty(key) ? this._getCriterionValues(criteria[key]) : [];
				for (var i = 0; i < values.length; i++) {
					var nodeRefs = NODEREF_PATTERN.test(values[i]) ? values[i].split(VALUE_LIST_SEPARATOR) : [];
					for (var j = 0; j < nodeRefs.length; j++) {
						if (this.nodeNames[nodeRefs[j]] === undefined && !beCPG.util.contains(unknown, nodeRefs[j])) {
							unknown.push(nodeRefs[j]);
						}
					}
				}
			}
			return unknown;
		},

		/**
		 * Keeps the names read, a node the user cannot read or that no longer exists reading "unknown".
		 */
		_storeNodeNames : function SearchFilters__storeNodeNames(nodeRefs, items) {
			for (var i = 0; i < items.length; i++) {
				this.nodeNames[items[i].nodeRef] = items[i].name || items[i].title || this.msg("label.chip.unknown");
			}
			for (var j = 0; j < nodeRefs.length; j++) {
				if (this.nodeNames[nodeRefs[j]] === undefined) {
					this.nodeNames[nodeRefs[j]] = this.msg("label.chip.unknown");
				}
			}
			this.renderAppliedFilters();
			if (this._isEmptyStateShown() && this.resultsCount === 0) {
				this.renderEmptyState();
			}
		},

		_formatRange : function SearchFilters__formatRange(bounds, isDate) {
			var from = this._formatBound(bounds[0], isDate), to = this._formatBound(bounds[1], isDate);
			if (from && to) {
				return this.msg("label.chip.range", from, to);
			}
			return from ? this.msg("label.chip.range.from", from) : this.msg("label.chip.range.to", to);
		},

		_formatBound : function SearchFilters__formatBound(bound, isDate) {
			if (!bound) {
				return null;
			}
			if (isDate) {
				var date = Alfresco.util.fromISO8601(bound);
				return date ? Alfresco.util.formatDate(date, "dd/mm/yyyy") : bound;
			}
			return bound;
		},

		/* ---------------------------------------------------------------- notices, empty and error states */

		/**
		 * Tells, until the next search, why the results are incomplete: a filter on linked entities matched
		 * too many of them, the list stops at its cap, or the meaning mode was not available.
		 *
		 * @method renderNotices
		 * @param warnings {Array} code, fieldTitle, criteria and limit of each warning of the repository
		 */
		renderNotices : function SearchFilters_renderNotices(warnings) {
			var texts = [];
			for (var i = 0; YAHOO.lang.isArray(warnings) && i < warnings.length; i++) {
				texts.push(this.msg("message.search-warning." + warnings[i].code, warnings[i].limit, warnings[i].fieldTitle, warnings[i].criteria));
			}
			if (this.hasMoreResults) {
				texts.push(this.msg("message.search-cap", this.formatCount(this.options.maxSearchResults)));
			}
			if (this.requestedMode && this.appliedMode && this.requestedMode !== this.appliedMode) {
				texts.push(this.msg("message.search-mode-unavailable"));
			}
			this.setNotices(texts);
		},

		/**
		 * Shows the notices on one quiet line, or clears it with an empty list. A notice the user
		 * closed stays closed until the next search.
		 *
		 * @method setNotices
		 * @param texts {Array} the plain texts to show
		 */
		setNotices : function SearchFilters_setNotices(texts) {
			var container = Dom.get(this.id + NOTICES_SUFFIX);
			if (texts.length === 0 || this.noticesDismissed) {
				container.innerHTML = "";
				return;
			}
			container.innerHTML = '<div class="search-notice"><span class="search-notice-icon" aria-hidden="true"></span><p class="search-notice-text">'
					+ $html(texts.join(" ")) + '</p><button type="button" class="' + NOTICE_MORE_CLASS + '">' + $html(this.msg("button.notice.more"))
					+ '</button><button type="button" class="' + NOTICE_DISMISS_CLASS + '" aria-label="' + $html(this.msg("button.notice.dismiss")) + '" title="'
					+ $html(this.msg("button.notice.dismiss")) + '"></button></div>';
		},

		/**
		 * A new search shows its notices again, even those closed for the previous one.
		 *
		 * @method resetNotices
		 */
		resetNotices : function SearchFilters_resetNotices() {
			this.noticesDismissed = false;
			this.setNotices([]);
		},

		/**
		 * "Learn more" opens the search tips; the close button hides the line for this search.
		 *
		 * @method onNoticeClick
		 */
		onNoticeClick : function SearchFilters_onNoticeClick(e) {
			var target = this._getChipButton(Event.getTarget(e));
			if (Dom.hasClass(target, NOTICE_MORE_CLASS)) {
				this.showHelp(target);
			} else if (Dom.hasClass(target, NOTICE_DISMISS_CLASS)) {
				this.noticesDismissed = true;
				this.setNotices([]);
				Dom.get(this.id + INFO_SUFFIX).focus();
			}
		},

		/**
		 * A count with its thousands grouped: "1 000".
		 *
		 * @method formatCount
		 * @param count {number}
		 * @return {string}
		 */
		formatCount : function SearchFilters_formatCount(count) {
			return String(count).replace(THOUSANDS_PATTERN, THOUSANDS_SEPARATOR);
		},

		/**
		 * The empty state: what was searched, the chips to lift and the ways to widen the search.
		 *
		 * @method renderEmptyState
		 */
		renderEmptyState : function SearchFilters_renderEmptyState() {
			var html = '<div class="search-empty-card">';
			if (this.similarState) {
				html += '<h2 class="search-empty-title">' + $html(this.msg("message.similar.empty.title")) + '</h2><p>'
						+ $html(this.msg("message.similar.empty")) + '</p>' + this._renderChips(this.appliedFilters) + this._renderEmptyActions([ CHIP_SIMILAR ]);
			} else {
				html += '<h2 class="search-empty-title">' + $html(this.msg("message.empty.title")) + '</h2><p>' + $html(this._getEmptyStateText()) + '</p>';
				if (this.appliedFilters.length > 0) {
					html += '<p class="search-empty-label">' + $html(this.msg("message.empty.criteria")) + '</p>' + this._renderChips(this.appliedFilters);
				}
				html += this._renderEmptyActions(this._getEmptyStateActions());
			}
			this._showStateCard(html + '</div>');
			Dom.addClass(this.id + APPLIED_SUFFIX, HIDDEN_CLASS);
		},

		/**
		 * The error state: a plain message and a retry, the message of the server kept for support.
		 *
		 * @method renderErrorState
		 * @param detail {string} the message of the server, may be empty
		 */
		renderErrorState : function SearchFilters_renderErrorState(detail) {
			var html = '<div class="search-empty-card search-error-card" role="alert"><h2 class="search-empty-title">' + $html(this.msg("message.error.title"))
					+ '</h2><p>' + $html(this.msg("message.error.text")) + '</p>' + this._renderEmptyActions([ ACTION_RETRY ]);
			if (detail) {
				html += '<details class="search-error-detail"><summary>' + $html(this.msg("message.error.detail")) + '</summary><p>' + $html(detail)
						+ '</p></details>';
			}
			this._showStateCard(html + '</div>');
		},

		/**
		 * Hides the empty or error state.
		 *
		 * @method hideStateCard
		 */
		hideStateCard : function SearchFilters_hideStateCard() {
			var container = Dom.get(this.id + EMPTY_SUFFIX);
			container.innerHTML = "";
			Dom.addClass(container, HIDDEN_CLASS);
			Dom.removeClass(this.id + RESULTS_SUFFIX, EMPTY_RESULTS_CLASS);
		},

		_showStateCard : function SearchFilters__showStateCard(html) {
			var container = Dom.get(this.id + EMPTY_SUFFIX);
			container.innerHTML = html;
			Dom.removeClass(container, HIDDEN_CLASS);
			// the empty frame of the result table would sit under the card
			Dom.addClass(this.id + RESULTS_SUFFIX, EMPTY_RESULTS_CLASS);
		},

		_getEmptyStateText : function SearchFilters__getEmptyStateText() {
			var scope = this._getScopeText();
			return this.searchTerm ? this.msg("message.empty.term", this.searchTerm, scope) : this.msg("message.empty.criteria-only", scope);
		},

		_getScopeText : function SearchFilters__getScopeText() {
			if (this.searchRepository || !this.options.siteId) {
				return this.msg("message.scope.repository");
			}
			return this.searchAllSites ? this.msg("message.scope.all-sites") : this.msg("message.scope.site", this.options.siteTitle);
		},

		/**
		 * The ways out of an empty search that apply to this one.
		 */
		_getEmptyStateActions : function SearchFilters__getEmptyStateActions() {
			var actions = [], repoLink = Dom.get(this.id + REPO_LINK_SUFFIX);
			if (!this.searchRepository && repoLink && !Dom.hasClass(repoLink, HIDDEN_CLASS)) {
				actions.push(ACTION_REPOSITORY);
			}
			if (this.getFilterCount() > 0) {
				actions.push(ACTION_CLEAR);
			}
			if (this._getSearchCriteria()[DATATYPE_KEY]) {
				actions.push(ACTION_ALL_TYPES);
			}
			if (this.hybridAvailable && this.searchMode === LEXICAL_MODE && this.searchTerm) {
				actions.push(ACTION_MEANING);
			}
			actions.push(ACTION_HELP);
			return actions;
		},

		_renderEmptyActions : function SearchFilters__renderEmptyActions(actions) {
			var html = '<div class="search-empty-actions">';
			for (var i = 0; i < actions.length; i++) {
				html += '<button type="button" class="search-empty-action' + (i === 0 ? " is-primary" : "") + '" ' + ACTION_ATTRIBUTE + '="' + actions[i] + '">'
						+ $html(this.msg("button.empty." + actions[i])) + '</button>';
			}
			return html + '</div>';
		},

		/**
		 * Runs the way out picked in the empty or error state, or lifts one of its chips.
		 *
		 * @method onEmptyStateClick
		 */
		onEmptyStateClick : function SearchFilters_onEmptyStateClick(e) {
			var target = this._getChipButton(Event.getTarget(e)), action = target.getAttribute(ACTION_ATTRIBUTE);
			if (target.getAttribute(EDIT_ATTRIBUTE) !== null) {
				this.onChipClick(e);
				return;
			}
			if (target.getAttribute(CHIP_ATTRIBUTE) !== null) {
				this.removeAppliedFilter(this.appliedFilters[parseInt(target.getAttribute(CHIP_ATTRIBUTE), 10)]);
				return;
			}
			switch (action) {
			case ACTION_REPOSITORY:
				this.onRepositorySearch();
				break;
			case ACTION_CLEAR:
				this.clearFilters();
				break;
			case ACTION_ALL_TYPES:
				this.refreshSearch({
					searchQuery : ""
				});
				break;
			case ACTION_MEANING:
				this.setSearchMode(HYBRID_MODE);
				break;
			case ACTION_HELP:
				this.showHelp(target);
				break;
			case ACTION_RETRY:
				this.refreshSearch({});
				break;
			case CHIP_SIMILAR:
				this.clearSimilar();
				break;
			}
		},

		/* ---------------------------------------------------------------- search tips */

		/**
		 * The search tips open under the field, from its "?" button or from the empty state, and close
		 * with Escape, their close button or a click elsewhere, the focus going back where it came from.
		 *
		 * @method setupHelp
		 */
		setupHelp : function SearchFilters_setupHelp() {
			var help = Dom.get(this.id + HELP_SUFFIX), button = Dom.get(this.id + HELP_BUTTON_SUFFIX);
			if (!help || !button) {
				return;
			}
			Event.on(button, "click", function() {
				if (Dom.hasClass(help, HIDDEN_CLASS)) {
					this.showHelp(button);
				} else {
					this.hideHelp();
				}
			}, this, true);
			Event.on(Dom.getElementsByClassName("search-help-close", "button", help)[0], "click", this.hideHelp, this, true);
			new KeyListener(help, {
				keys : KeyListener.KEY.ESCAPE
			}, {
				fn : this.hideHelp,
				scope : this,
				correctScope : true
			}).enable();
			Event.on(document, "click", function(e) {
				var target = Event.getTarget(e);
				if (!Dom.hasClass(help, HIDDEN_CLASS) && !Dom.isAncestor(help, target) && target !== button && !Dom.isAncestor(button, target)
						&& target !== this.helpOpener) {
					this.hideHelp();
				}
			}, this, true);
		},

		/**
		 * @method showHelp
		 * @param opener {HTMLElement} the control the focus goes back to
		 */
		showHelp : function SearchFilters_showHelp(opener) {
			var help = Dom.get(this.id + HELP_SUFFIX);
			this.helpOpener = opener;
			this._toggleClass(Dom.getElementsByClassName("search-help-meaning", "p", help)[0], HIDDEN_CLASS, !this.hybridAvailable);
			Dom.removeClass(help, HIDDEN_CLASS);
			Dom.get(this.id + HELP_BUTTON_SUFFIX).setAttribute(EXPANDED_ATTRIBUTE, "true");
			help.setAttribute("tabindex", "-1");
			help.focus();
		},

		/**
		 * @method hideHelp
		 */
		hideHelp : function SearchFilters_hideHelp() {
			var help = Dom.get(this.id + HELP_SUFFIX), hadFocus = Dom.isAncestor(help, document.activeElement) || document.activeElement === help;
			Dom.addClass(help, HIDDEN_CLASS);
			Dom.get(this.id + HELP_BUTTON_SUFFIX).setAttribute(EXPANDED_ATTRIBUTE, "false");
			if (hadFocus && this.helpOpener && this.helpOpener.focus) {
				this.helpOpener.focus();
			}
		},

		/* ---------------------------------------------------------------- semantic search toggle */

		/**
		 * The "Semantic search" toggle runs the search again by meaning, or by keywords when it was on.
		 *
		 * @method onModeClick
		 */
		onModeClick : function SearchFilters_onModeClick(e) {
			Event.preventDefault(e);
			this.setSearchMode(this.searchMode === LEXICAL_MODE ? HYBRID_MODE : LEXICAL_MODE);
		},

		/**
		 * Runs the search in a mode, with the words of the field as they are now.
		 *
		 * @method setSearchMode
		 * @param mode {string} "lexical" or "hybrid"
		 */
		setSearchMode : function SearchFilters_setSearchMode(mode) {
			this.refreshSearch({
				searchMode : mode,
				searchTerm : YAHOO.lang.trim(Dom.get(this.id + SEARCH_TEXT_SUFFIX).value)
			});
		},

		/**
		 * Keeps what the last first page said about the meaning mode and shows the switch accordingly.
		 *
		 * @method onSearchModeResponse
		 * @param appliedMode {string} the mode the repository applied, undefined from an older repository
		 * @param hybridAvailable {boolean} whether it can rank by meaning, undefined from an older repository
		 */
		onSearchModeResponse : function SearchFilters_onSearchModeResponse(appliedMode, hybridAvailable) {
			this.appliedMode = appliedMode || LEXICAL_MODE;
			this.requestedMode = this.searchMode;
			this.hybridAvailable = hybridAvailable === true;
			this._storeHybridAvailable(this.hybridAvailable);
			this.updateModeSwitch();
		},

		/**
		 * Shows the toggle while the repository can rank by meaning, or while the page asks for it,
		 * pressed while the search runs by meaning.
		 *
		 * @method updateModeSwitch
		 */
		updateModeSwitch : function SearchFilters_updateModeSwitch() {
			var toggle = Dom.get(this.id + MODE_SUFFIX);
			if (!toggle) {
				return;
			}
			var isOn = this.searchMode !== LEXICAL_MODE;
			this._toggleClass(toggle, HIDDEN_CLASS, !this.hybridAvailable && !isOn);
			this._toggleClass(toggle, ACTIVE_CLASS, isOn);
			toggle.setAttribute(PRESSED_ATTRIBUTE, String(isOn));
			if (this.updateSimilarVisibility) {
				this.updateSimilarVisibility();
			}
		},

		_getStoredHybridAvailable : function SearchFilters__getStoredHybridAvailable() {
			try {
				return window.sessionStorage.getItem(HYBRID_STORAGE_KEY) === TRUE_VALUE;
			} catch (e) {
				return false;
			}
		},

		_storeHybridAvailable : function SearchFilters__storeHybridAvailable(isAvailable) {
			try {
				window.sessionStorage.setItem(HYBRID_STORAGE_KEY, String(isAvailable));
			} catch (e) {
				Alfresco.logger.warn("The search mode availability cannot be kept in this browser");
			}
		}
	};
})();
