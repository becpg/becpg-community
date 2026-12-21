// Declare namespace...
(function() {

	/**
	 * YUI Library aliases
	 */
	var Dom = YAHOO.util.Dom, Event = YAHOO.util.Event, Selector = YAHOO.util.Selector, Bubbling = YAHOO.Bubbling;

	/**
	 * Alfresco Slingshot aliases
	 */
	var $html = Alfresco.util.encodeHTML;

	/**
	 * Infinite scroll of the results
	 */
	var SHOW_MORE_BUTTON = "show-more", RESULTS_SUFFIX = "-results", BOTTOM_BAR_SUFFIX = "-search-bar-bottom", HIDDEN_CLASS = "hidden",
			SCROLL_EVENT = "scroll", RESIZE_EVENT = "resize", RENDER_EVENT = "renderEvent", ROWS_ADD_EVENT = "rowsAddEvent",
			QUERY_ARGUMENT = "q", SORT_ARGUMENT = "s";

	/**
	 * Distance in pixels between the end of the list and the bottom of the window under which the next results are loaded
	 */
	var SCROLL_THRESHOLD = 300;

	/**
	 * Every search is numbered: the answer of a search replaced by a newer one is dropped
	 */
	var searchRequestCount = 0;

	/**
	 * Aspect of the results the "Compare..." action of the selection menu compares
	 */
	var PRODUCT_ASPECT = "bcpg:productAspect";

	/**
	 * Facets: the properties counted over the results (those a type does not have give no facet),
	 * and how a picked value becomes a criterion of the search
	 */
	/**
	 * Saved searches are shared with the product repository: same type key, same form filter
	 */
	var SAVED_SEARCH_TYPE = "product-list", FORM_FILTER_ID = "filterform", PREFIX_SEPARATOR = ":", BECPG_PREFIX = "bcpg",
			MULTILINGUAL_SEPARATOR = /\$ML\$/g, SAVED_SEARCH_STORAGE_KEY = "fr.becpg.search.savedSearch", SAVED_SEARCH_DIALOG_WIDTH = "34em";

	var DEFAULT_FACETS_KEY = "default", SELECTED_CLASS = "selected", ACTIVE_CLASS = "is-active", PRESSED_ATTRIBUTE = "aria-pressed",
			EXPANDED_ATTRIBUTE = "aria-expanded", DISABLED_ATTRIBUTE = "aria-disabled";

	/**
	 * The search runs again in place, its address kept up to date, unless its type or scope changes:
	 * the criteria form, the export templates and the where-used action depend on them
	 */
	var MODE_ARGUMENT = "m", LEXICAL_MODE = "lexical", DATATYPE_KEY = "datatype", CRITERIA_CHANGED_EVENT = "searchCriteriaChanged",
			SEARCH_TEXT_SUFFIX = "-search-text", LOADING_SUFFIX = "-loading", LOADING_LABEL_SUFFIX = "-loading-label", INFO_SUFFIX = "-search-info", STALE_CLASS = "is-stale", SCOPE_LINK_SUFFIXES = [ "-all-sites-link",
					"-repo-link", "-site-link" ];

	/**
	 * Result rows, in the order of the product pages: name and state, then code, type, family,
	 * sub-family and date, then the other properties, the folder last
	 */
	var ENTITY_STATE_PROPS = [ "prop_bcpg_productState", "prop_bcpg_supplierState", "prop_bcpg_clientState", "prop_bcpg_documentState",
			"prop_bcpg_productCollectionState", "prop_ecm_ecoState", "prop_pjt_projectState", "prop_qa_batchState", "prop_qa_ncState", "prop_qa_qcState" ],
			EFFECTIVITY_PROPS = [ "prop_cm_from", "prop_cm_to" ], CODE_PROP = "prop_bcpg_code", NUTRISCORE_PROP = "prop_bcpg_nutrientProfilingClass",
			NUTRISCORE_CLASSES = [ "A", "B", "C", "D", "E" ], FAMILY_PATTERN = /Hierarchy1$/, SUB_FAMILY_PATTERN = /Hierarchy2$/, SUBTYPE = "subtype",
			ADDED_SUFFIX = "_added", DESCRIPTION_MAX_LENGTH = 200, FACT_SEPARATOR = '<span class="search-row-sep" aria-hidden="true"> \u00b7 </span>',
			HIERARCHY_SEPARATOR = '<span class="search-row-sep" aria-hidden="true"> \u203a </span>', DOCUMENT_TYPE = "document",
					FOLDER_TYPES = [ DOCUMENT_TYPE, "folder", "entity" ];

	/**
	 * Select-all boxes: the one of the results header and the one of the sheet header
	 */
	var SELECT_ALL_CLASS = "search-select-all", SELECT_ALL_SUFFIX = "-select-all", SHEET_NAME_CLASS = "yui-dt-col-sheetname",
			SHEET_NAME_LEFT_PROPERTY = "--search-sheet-name-left";

	/**
	 * The results actions menu: the selection, the actions on the selected results (enabled once a result
	 * is selected and the permissions allow them), the where-used and the similar products
	 */
	var SELECT_ACTIONS = [ "selectAll", "selectNone", "selectInvert" ], SIMILAR_SHEET_ACTION = "similar-sheet", SIMILAR_COMPOSITION_ACTION = "similar-composition",
			SELECTION_ATTRIBUTE = "data-selection", ALL_PAGES_PERMISSION = "allPages";

	/**
	 * List or grid of cards, kept per user in the browser
	 */
	var VIEW_TOGGLE_SUFFIX = "-view-toggle", VIEW_ATTRIBUTE = "data-view", GRID_VIEW = "grid", LIST_VIEW = "list", SHEET_VIEW = "sheet",
			GRID_VIEW_CLASS = "search-grid-view", SHEET_VIEW_CLASS = "search-sheet-view", VIEW_STORAGE_PREFIX = "fr.becpg.search.view.";

	/**
	 * Sheet view: the description and picture columns give way to one column per metadata field
	 */
	var LIST_COLUMNS = [ "image", "summary" ], SHEET_NAME_COLUMN = "sheet|name", SHEET_COLUMN_PREFIX = "sheet|",
			FIELD_PREFIXES = [ "prop_", "assoc_" ], FIELD_SEPARATOR = ",", VALUE_SEPARATOR = ", ";

	/**
	 * Sheet view: the picture column keeps a thumbnail size, and the columns the user picks are kept
	 * in the browser per user and per type
	 */
	var IMAGE_COLUMN = "image", SUMMARY_COLUMN = "summary", SHEET_THUMBNAIL_WIDTH = 40, LIST_THUMBNAIL_WIDTH = 100,
			COLUMNS_STORAGE_PREFIX = "fr.becpg.search.columns.", SHEET_COLUMNS_SUFFIX = "-sheet-columns", COLUMNS_MENU_CLASS = "search-sheet-columns-menu",
			COLUMNS_BUTTON_CLASS = "search-sheet-columns-button", THUMBNAIL_CHOICE = "thumbnail", CHOICE_ATTRIBUTE = "data-column", VISIBLE_CLASS = "visible";

	// Define constructor...
	beCPG.custom.Search = function CustomSearch_constructor(htmlId) {
		beCPG.custom.Search.superclass.constructor.call(this, htmlId);
		this.selectedItems = {};
		this.queryExecutionId = null;
		this.pageCursor = null;
		this.searchCriteria = null;

		YAHOO.Bubbling.on("selectedItemsChanged", this.onSelectedItemsChanged, this);
		YAHOO.Bubbling.on("registerAction", this.onRegisterAction, this);
		YAHOO.Bubbling.on("changeFilter", this.onSavedSearchPicked, this);

		return this;
	};

	// Extend default Search...
	YAHOO
			.extend(
					beCPG.custom.Search,
					Alfresco.Search,
					{
						options : {
							/**
							 * Current siteId
							 * 
							 * @property siteId
							 * @type string
							 */
							siteId : "",

							/**
							 * Current site title
							 * 
							 * @property siteTitle
							 * @type string
							 */
							siteTitle : "",

							/**
							 * Maximum number of results displayed.
							 * 
							 * @property maxSearchResults
							 * @type int
							 * @default 1000
							 */
							maxSearchResults : 1000,

							/**
							 * Properties counted in the facets, per searched type, from the "facets" element of
							 * the Search configuration. The "default" key serves the types not listed.
							 *
							 * @property facetFields
							 * @type object
							 */
							facetFields : {},

							/**
							 * Results page size.
							 * 
							 * @property pageSize
							 * @type int
							 * @default 50
							 */
							pageSize : 50,

							/**
							 * Search term to use for the initial search
							 * 
							 * @property initialSearchTerm
							 * @type string
							 * @default ""
							 */
							initialSearchTerm : "",

							/**
							 * Search tag to use for the initial search
							 * 
							 * @property initialSearchTag
							 * @type string
							 * @default ""
							 */
							initialSearchTag : "",

							/**
							 * metadata to display
							 */
							metadataFields : "",

							/**
							 * States whether all sites should be searched.
							 * 
							 * @property initialSearchAllSites
							 * @type boolean
							 */
							initialSearchAllSites : true,

							/**
							 * States whether repository should be searched.
							 * This is in preference to current or all sites.
							 * 
							 * @property initialSearchRepository
							 * @type boolean
							 */
							initialSearchRepository : false,

							/**
							 * Sort property to use for the initial search.
							 * Empty default value will use score relevance
							 * default.
							 * 
							 * @property initialSort
							 * @type string
							 * @default ""
							 */
							initialSort : "",

							/**
							 * Advanced Search query - forms data json format
							 * based search.
							 * 
							 * @property searchQuery
							 * @type string
							 * @default ""
							 */
							searchQuery : "",

							/**
							 * States that no criteria were given: the page lists the default
							 * type, a query the address does not carry.
							 * 
							 * @property defaultSearch
							 * @type boolean
							 */
							defaultSearch : false,

							/**
							 * Search root node.
							 * 
							 * @property searchRootNode
							 * @type string
							 * @default ""
							 */
							searchRootNode : "",

							/**
							 * Number of characters required for a search.
							 * 
							 * @property minSearchTermLength
							 * @type int
							 * @default 1
							 */
							minSearchTermLength : 1
						},
						/**
						 * Fired by YUI when parent element is available for
						 * scripting. Component initialisation, including
						 * instantiation of YUI widgets and event listener
						 * binding.
						 * 
						 * @method onReady
						 */
						onReady : function Search_onReady() {
							var me = this;

							// DataSource definition
							var uriSearchResults = Alfresco.constants.PROXY_URI_RELATIVE + "becpg/search?";
							this.widgets.dataSource = new YAHOO.util.DataSource(uriSearchResults, {
								responseType : YAHOO.util.DataSource.TYPE_JSON,
								connXhrMode : "queueRequests",
								responseSchema : {
									resultsList : "items",
									metaFields : {
										page : "page",
										pageSize : "pageSize",
										fullListSize : "fullListSize",
										queryExecutionId : "queryExecutionId",
										pageCursor : "pageCursor",
										facets : "facets",
										warnings : "warnings",
										searchMode : "searchMode",
										hybridAvailable : "hybridAvailable"
									}
								}
							});

							this.setupFacets();
							this.setupSearchFilters();
							this.setupViewToggle();
							this.setupSavedSearches();
							this.setupColumnPicker();

							// The results are loaded chunk by chunk when the end of the list comes on screen,
							// the button being the fallback when no scroll event can occur
							this.widgets.showMoreButton = Alfresco.util.createYUIButton(this, SHOW_MORE_BUTTON, this.loadMoreResults);
							// Native listeners: YUI does not relay the scroll of the window on this page
							var me = this, onWindowChange = function() {
								me.onResultsScroll();
							};
							window.addEventListener(SCROLL_EVENT, onWindowChange);
							window.addEventListener(RESIZE_EVENT, onWindowChange);
							// The sheet scrolls inside its own frame, under a header that stays in view
							Dom.get(this.id + RESULTS_SUFFIX).addEventListener(SCROLL_EVENT, onWindowChange);

							// setup of the datatable.
							this._setupDataTable();

							// set initial value of the search text field, the advanced search component
							// running the search on "enter"
							var queryInput = Dom.get(this.id + SEARCH_TEXT_SUFFIX);
							queryInput.value = this.options.initialSearchTerm;

							// trigger the initial search
							YAHOO.Bubbling.fire("onSearch", {
								searchTerm : this.options.initialSearchTerm,
								searchTag : this.options.initialSearchTag,
								searchSort : this.options.initialSort,
								searchAllSites : this.options.initialSearchAllSites,
								searchRepository : this.options.initialSearchRepository
							});

							// menu button for sort options
							this.widgets.sortButton = new YAHOO.widget.Button(this.id + "-sort-menubutton", {
								type : "menu",
								menu : this.id + "-sort-menu",
								menualignment : [ "tr", "br" ],
								lazyloadmenu : false
							});
							this.updateSortButton();
							// event handler for sort menu
							this.widgets.sortButton.getMenu().subscribe("click", function(p_sType, p_aArgs) {
								var menuItem = p_aArgs[1];
								if (menuItem) {
									me.refreshSearch({
										searchSort : menuItem.value
									});
								}
							});

							// bulk-edit YUI button
							this.widgets.bulkEditButton = Alfresco.util.createYUIButton(this, "bulk-edit", this.onBulkEditClick);

							this.setupActionsMenu();
							this.setupScope();
							this.setupRowMenu();

							/*
							 * beCPG : export search in report
							 */
							if (Dom.get(this.id + "-export-menubutton")) {
								// menu button for export options
								this.widgets.exportButton = new YAHOO.widget.Button(this.id + "-export-menubutton", {
									type : "menu",
									menu : this.id + "-export-menu",
									menualignment : [ "tr", "br" ],
									lazyloadmenu : false
								});

								// the empty choice only named the button
								var exportMenu = this.widgets.exportButton.getMenu(), menuItems = exportMenu.getItems();
								for (var m = 0; m < menuItems.length; m++) {
									if (menuItems[m].value === "-") {
										exportMenu.removeItem(menuItems[m]);
										break;
									}
								}
								this.widgets.exportButton.set("label", this.msg("button.export") + " " + Alfresco.constants.MENU_ARROW_SYMBOL);
								this.widgets.exportButton.set("title", this.msg("label.export-search"));
								// event handler for export menu
								this.widgets.exportButton.getMenu().subscribe("click", function(p_sType, p_aArgs) {
									var menuItem = p_aArgs[1];
									if (menuItem) {
										me.exportSearch({
											reportTpl : menuItem.value,
											reportFileName : menuItem.srcElement.attributes["fileName"].value,
											reportTplName : menuItem.srcElement.attributes["reportTplName"].value
										});
									}
								});

							}

							// Hook action events
							var fnActionHandler = function Search_fnActionHandler(layer, args) {
								var owner = YAHOO.Bubbling.getOwnerByTagName(args[1].anchor, "span");
								if (owner !== null) {
									if (typeof me[owner.className] == "function") {
										args[1].stop = true;
										var tagId = owner.id.substring(me.id.length + 1);
										me[owner.className].call(me, tagId);
									}
								}
								return true;
							};
							YAHOO.Bubbling.addDefaultAction("search-tag", fnActionHandler);
							YAHOO.Bubbling.addDefaultAction("search-prop", fnActionHandler);

							// DocLib Actions module
					        this.modules.actions = new Alfresco.module.DoclibActions();
							
							// Finally show the component body here to prevent
							// UI
							// artifacts on YUI button decoration
							Dom.setStyle(this.id + "-body", "visibility", "visible");
						},
						/**
						 * Runs the search again with new arguments: in place, the address of the page kept
						 * up to date, unless the type or the scope changes, which reloads the page.
						 * 
						 * @method refreshSearch
						 * @param args
						 *            {object} searchTerm, searchTag, searchSort, searchQuery, searchAllSites,
						 *            searchRepository and searchMode, each one kept when not given
						 */
						refreshSearch : function Search_refreshSearch(args) {
							var next = this._getNextSearch(args), url = this._buildPageUrl(next);
							this.similarState = null;
							if (this._requiresPageLoad(next)) {
								if (this._getDatatype(this.options.searchQuery) !== "" && this._getDatatype(next.searchQuery) === "") {
									var navigate = function() {
										window.location = url;
									};
									new Alfresco.service.Preferences().set("fr.becpg.search.type", "all", {
										successCallback : { fn : navigate },
										failureCallback : { fn : navigate }
									});
									return;
								}
								window.location = url;
								return;
							}
							try {
								window.history.replaceState(null, "", url);
							} catch (e) {
								Alfresco.logger.warn("The address of the search cannot be updated");
							}
							var previousQuery = this.options.searchQuery;
							this.options.searchQuery = next.searchQuery;
							this.options.defaultSearch = false;
							this.searchMode = next.searchMode;
							Dom.get(this.id + SEARCH_TEXT_SUFFIX).value = next.searchTerm;
							this.updateModeSwitch();
							if (previousQuery !== next.searchQuery) {
								Bubbling.fire(CRITERIA_CHANGED_EVENT, {
									searchQuery : next.searchQuery,
									previousQuery : previousQuery
								});
							}
							this._disableItems();
							this._performSearch(next);
						},

						_getNextSearch : function Search__getNextSearch(args) {
							var pick = function(value, current) {
								return value !== undefined ? value : current;
							};
							return {
								searchTerm : pick(args.searchTerm, this.searchTerm),
								searchTag : pick(args.searchTag, this.searchTag),
								searchAllSites : pick(args.searchAllSites, this.searchAllSites),
								searchRepository : pick(args.searchRepository, this.searchRepository),
								searchSort : pick(args.searchSort, this.searchSort),
								searchQuery : pick(args.searchQuery, this.options.searchQuery),
								searchMode : pick(args.searchMode, this.searchMode)
							};
						},

						/**
						 * The criteria form, the export templates and the where-used action belong to the type
						 * and scope the page was opened with: changing them reloads the page.
						 */
						_requiresPageLoad : function Search__requiresPageLoad(next) {
							var nextType = this._parseCriteria(next.searchQuery)[DATATYPE_KEY] || "", currentType = this._getSearchCriteria()[DATATYPE_KEY] || "";
							return nextType !== currentType || next.searchAllSites !== this.searchAllSites || next.searchRepository !== this.searchRepository;
						},

						/**
						 * The address of the search page for a search.
						 */
						_buildPageUrl : function Search__buildPageUrl(next) {
							var url = Alfresco.constants.URL_PAGECONTEXT;
							if (this.options.siteId.length !== 0) {
								url += "site/" + this.options.siteId + "/";
							}
							url += "search?t=" + encodeURIComponent(next.searchTerm);
							url += "&" + SORT_ARGUMENT + "=" + encodeURIComponent(next.searchSort);
							if (next.searchQuery.length !== 0) {
								// the query trumps the tag
								url += "&" + QUERY_ARGUMENT + "=" + encodeURIComponent(next.searchQuery);
							} else if (next.searchTag.length !== 0) {
								url += "&tag=" + encodeURIComponent(next.searchTag);
							}
							url += "&a=" + next.searchAllSites + "&r=" + next.searchRepository;
							if (next.searchMode && next.searchMode !== LEXICAL_MODE) {
								url += "&" + MODE_ARGUMENT + "=" + encodeURIComponent(next.searchMode);
							}
							return url;
						},

						/**
						 * Lists the results of a search in place of the current ones.
						 * 
						 * @method _performSearch
						 * @param args {object} searchTerm, searchTag, searchAllSites, searchRepository, searchSort
						 */
						_performSearch : function Search__performSearch(args) {
							var searchTerm = YAHOO.lang.trim(args.searchTerm || "");
							if (this.options.searchQuery.length === 0 && YAHOO.lang.trim(args.searchTag || "").length === 0
									&& searchTerm.replace(/\*/g, "").length < this.options.minSearchTermLength) {
								Alfresco.util.PopupManager.displayMessage({
									text : this.msg("message.minimum-length", this.options.minSearchTermLength)
								});
								this._enableItems();
								return;
							}
							this._setSearchState(args);
							this.showSearchLoading(this.msg("search.info.searching"));
							this.renderAppliedFilters();
							this.updateSortButton();
							var requestId = ++searchRequestCount;
							this.currentRequestId = requestId;
							this.widgets.dataSource.sendRequest(this._buildSearchParams(this.searchRepository, this.searchAllSites, this.searchTerm,
									this.searchTag, this.searchSort), {
								success : function(sRequest, oResponse, oPayload) {
									if (requestId === this.currentRequestId) {
										this.onSearchSuccess(sRequest, oResponse, oPayload);
									}
								},
								failure : function(sRequest, oResponse) {
									if (requestId === this.currentRequestId) {
										this.onSearchFailure(oResponse);
									}
								},
								scope : this
							});
						},

						_setSearchState : function Search__setSearchState(args) {
							this.searchTerm = YAHOO.lang.trim(args.searchTerm || "");
							this.searchTag = YAHOO.lang.trim(args.searchTag || "");
							this.searchAllSites = args.searchAllSites;
							this.searchRepository = args.searchRepository;
							this.searchSort = args.searchSort || "";
							this.currentPage = 1;
							this.resultsExhausted = false;
							this.loadingMoreResults = false;
							if (this.widgets.showMoreButton) {
								this.widgets.showMoreButton.set("disabled", false);
							}
							this.selectedItems = {};
						},

						/**
						 * Empties the list and tells that a search runs, the previous notices and states put away.
						 * 
						 * @method showSearchLoading
						 * @param text {string} what runs
						 */
						showSearchLoading : function Search_showSearchLoading(text) {
							var dataTable = this.widgets.dataTable;
							dataTable.deleteRows(0, dataTable.getRecordSet().getLength());
							dataTable.set("MSG_EMPTY", "");
							dataTable.render();
							Dom.addClass(this.id + BOTTOM_BAR_SUFFIX, HIDDEN_CLASS);
							this.hideStateCard();
							this.resetNotices();
							this.closeRowMenu(false);
							// The loading message shows where the results come, the count line only greys out until the new count
							Dom.get(this.id + LOADING_LABEL_SUFFIX).innerHTML = $html(text);
							Dom.addClass(this.id + INFO_SUFFIX, STALE_CLASS);
							Dom.removeClass(this.id + LOADING_SUFFIX, HIDDEN_CLASS);
							Dom.get(this.id + RESULTS_SUFFIX).setAttribute("aria-busy", "true");
						},

						/**
						 * @method hideSearchLoading
						 */
						hideSearchLoading : function Search_hideSearchLoading() {
							Dom.addClass(this.id + LOADING_SUFFIX, HIDDEN_CLASS);
							Dom.removeClass(this.id + INFO_SUFFIX, STALE_CLASS);
							Dom.get(this.id + RESULTS_SUFFIX).setAttribute("aria-busy", "false");
						},

						/**
						 * @method onSearchSuccess
						 */
						onSearchSuccess : function Search_onSearchSuccess(sRequest, oResponse, oPayload) {
							this.hideSearchLoading();
							this.widgets.dataTable.onDataReturnInitializeTable.call(this.widgets.dataTable, sRequest, oResponse, oPayload);
							this._updateResultsInfo();
							this.renderAppliedFilters();
							this.renderNotices(oResponse.meta ? oResponse.meta.warnings : null);
							this._showEmptyStateIfNoResult();
							if (!this.initialFocusDone) {
								this.initialFocusDone = true;
								Dom.get(this.id + SEARCH_TEXT_SUFFIX).focus();
							}
							Bubbling.fire("selectedItemsChanged");
							this._enableItems();
						},

						/**
						 * A failed search says so in plain words and offers to try again; the message of the
						 * server stays available for support.
						 * 
						 * @method onSearchFailure
						 */
						onSearchFailure : function Search_onSearchFailure(oResponse) {
							if (oResponse.status === 401) {
								// Session has likely timed-out, so refresh to display login page
								window.location.reload();
								return;
							}
							this.hideSearchLoading();
							this.resultsCount = 0;
							Dom.get(this.id + INFO_SUFFIX).innerHTML = $html(this.msg("message.error.title"));
							this.renderErrorState(oResponse.status === 408 ? this.msg("message.timeout") : this._getServerMessage(oResponse));
							this.renderAppliedFilters();
							this.renderLastFacets();
							this._enableItems();
						},

						_getServerMessage : function Search__getServerMessage(oResponse) {
							try {
								return YAHOO.lang.JSON.parse(oResponse.responseText).message || oResponse.statusText;
							} catch (e) {
								return oResponse.statusText;
							}
						},

						_showEmptyStateIfNoResult : function Search__showEmptyStateIfNoResult() {
							if (this.resultsCount === 0) {
								this.renderEmptyState();
							} else {
								this.hideStateCard();
							}
						},

						/**
						 * Lists rows built by the page (the similar products), without facets nor paging.
						 * 
						 * @method showRecords
						 * @param records {Array} the data of each row
						 */
						showRecords : function Search_showRecords(records) {
							this.hideSearchLoading();
							this.selectedItems = {};
							this.widgets.dataTable.onDataReturnInitializeTable.call(this.widgets.dataTable, "", {
								results : records,
								meta : {
									fullListSize : records.length,
									page : 1,
									local : true
								}
							}, {});
							this.resultsExhausted = true;
							this._updateResultsInfo();
							this.renderAppliedFilters();
							this._showEmptyStateIfNoResult();
							Bubbling.fire("selectedItemsChanged");
						},

						/**
						 * The results count and where they were found, or how many similar products there are.
						 * 
						 * @method _updateResultsInfo
						 */
						_updateResultsInfo : function Search__updateResultsInfo() {
							var count = this.resultsCount || 0, formattedCount = this.formatCount(count), html;
							if (this.similarState) {
								html = $html(this.msg(count <= 1 ? "search.info.similar.one" : "search.info.similar", formattedCount));
							} else {
								// the scope tabs show where the search ran: screen readers hear it with the count
								var key = this.hasMoreResults ? "search.info.more" : (count <= 1 ? "search.info.one" : "search.info.count");
								html = $html(YAHOO.lang.trim(this.msg(key, formattedCount, ""))) + '<span class="visually-hidden"> ' + $html(this._getScopeText()) + '</span>';
							}
							Dom.get(this.id + INFO_SUFFIX).innerHTML = html;
						},

						/**
						 * Shows the sort of the search; ranking by meaning sorts by relevance only.
						 * 
						 * @method updateSortButton
						 */
						updateSortButton : function Search_updateSortButton() {
							var button = this.widgets.sortButton;
							if (!button) {
								return;
							}
							var isLexical = this.searchMode === LEXICAL_MODE, sort = isLexical ? (this.searchSort || this.options.initialSort) : "",
									menuItems = button.getMenu().getItems();
							for (var i = 0; i < menuItems.length; i++) {
								if (menuItems[i].value === sort) {
									button.set("label", this.msg("label.sortby", menuItems[i].cfg.getProperty("text")) + " " + Alfresco.constants.MENU_ARROW_SYMBOL);
								}
							}
							button.set("disabled", !isLexical);
							button.set("title", isLexical ? "" : this.msg("label.sort.meaning"));
						},

						_setupDataTable : function Search_setupDataTable() {
							var me = this;

							var renderCellThumbnail = function Search_renderCellThumbnail(elCell, oRecord, oColumn) {
								oColumn.width = me.currentView === SHEET_VIEW ? SHEET_THUMBNAIL_WIDTH : LIST_THUMBNAIL_WIDTH;
								Dom.setStyle(elCell.parentNode, "width", oColumn.width + "px");
								Dom.addClass(elCell, "thumbnail-cell");
								if (oRecord.getData("type") === DOCUMENT_TYPE) {
									Dom.addClass(elCell, "thumbnail");
								}
								elCell.innerHTML = me.buildThumbnailHtml(oRecord);
							};

							var renderCellSelected = function Search_renderCellSelected(elCell, oRecord, oColumn, oData) {
								Dom.setStyle(elCell, "width", oColumn.width + "px");
								Dom.setStyle(elCell.parentNode, "width", oColumn.width + "px");
								var rowLabel = me.msg("label.select-row", oRecord.getData("displayName") || oRecord.getData("name") || "");
								elCell.innerHTML = '<input id="checkbox-' + oRecord.getId() + '" type="checkbox" name="fileChecked" value="' + $html(oData)
										+ '" aria-label="' + $html(rowLabel) + '"' + (me.selectedItems[oData] ? ' checked="checked">' : '>');
							};

							var renderCellDescription = function Search_renderCellDescription(elCell, oRecord) {
								Dom.addClass(elCell.parentNode, "description");
								elCell.innerHTML = me.buildResultSummary(oRecord);
							};

							var columnDefinitions = [ {
								key : "nodeRef",
								label : '<input type="checkbox" class="' + SELECT_ALL_CLASS + '" aria-label="' + $html(me.msg("label.select-all")) + '">',
								sortable : false,
								formatter : renderCellSelected,
								width : 16,
								className : "search-select-cell-adv"
							}, {
								key : "image",
								label : me.msg("message.preview"),
								sortable : false,
								formatter : renderCellThumbnail,
								width : LIST_THUMBNAIL_WIDTH
							}, {
								key : "summary",
								label : me.msg("label.description"),
								sortable : false,
								formatter : renderCellDescription
							} ];

							this.widgets.dataTable = new YAHOO.widget.DataTable(this.id + RESULTS_SUFFIX, columnDefinitions, this.widgets.dataSource, {
								renderLoopSize : Alfresco.util.RENDERLOOPSIZE,
								initialLoad : false,
								MSG_LOADING : ""
							});

							// The empty and error states are drawn by the page, not in a row of the table
							this.widgets.dataTable.set("MSG_EMPTY", "");
							this.widgets.dataTable.set("MSG_ERROR", "");

							this.widgets.dataTable.doBeforeLoadData = function Search_doBeforeLoadData(sRequest, oResponse) {
								if (!oResponse.error && oResponse.results) {
									me.onResultsLoaded(oResponse);
								}
								// Must return true to have the "Loading..." message replaced
								return true;
							};

							// Once rows are on screen the list may still not fill the window: check again
							me.widgets.dataTable.subscribe(RENDER_EVENT, me.onResultsRendered, me, true);
							me.widgets.dataTable.subscribe(ROWS_ADD_EVENT, me.onResultsRendered, me, true);

							// File checked handler
							me.widgets.dataTable.subscribe("checkboxClickEvent", function(e) {
								me.selectedItems[e.target.value] = e.target.checked;
								Bubbling.fire("selectedItemsChanged");
							}, this, true);
							me.widgets.dataTable.subscribe("theadCheckboxClickEvent", function(e) {
								me.selectItems(e.target.checked ? "selectAll" : "selectNone");
							}, this, true);
						},

						/**
						 * Reads the paging, the facets and the search mode of a page of results; the count is
						 * capped at the most results the page lists.
						 * 
						 * @method onResultsLoaded
						 * @param oResponse {object} the parsed response
						 */
						onResultsLoaded : function Search_onResultsLoaded(oResponse) {
							var meta = oResponse.meta || {};
							this.resultsCount = meta.fullListSize;
							this.currentPage = meta.page;
							this.queryExecutionId = meta.queryExecutionId;
							// On the OpenSearch index the next page is read after the last hit of this one;
							// the repository ignores the cursor when another page is asked
							this.pageCursor = meta.pageCursor || null;
							if (meta.facets) {
								this.renderFacets(meta.facets);
							}
							if (this.currentPage <= 1 && !meta.local) {
								this.onSearchModeResponse(meta.searchMode, meta.hybridAvailable);
							}
							// The repository stops at the cap, except for filtered searches that it runs unbounded
							this.hasMoreResults = this.resultsCount >= this.options.maxSearchResults;
							if (this.hasMoreResults) {
								oResponse.results = oResponse.results.slice(0, this.options.maxSearchResults);
								this.resultsCount = this.options.maxSearchResults;
							}
						},

						/**
						 * The summary of a result, in the order of the product pages: name and state, then code,
						 * type, family, sub-family and date, the other properties, and the folder last.
						 * 
						 * @method buildResultSummary
						 * @param oRecord {object} the result
						 * @return {string} the HTML of the summary cell
						 */
						buildResultSummary : function Search_buildResultSummary(oRecord) {
							var itemData = oRecord.getData("itemData") || {};
							return this._renderRowHead(oRecord, itemData) + this._renderRowFacts(oRecord, itemData) + this._renderRowDescription(oRecord)
									+ this._renderRowProperties(oRecord, itemData) + this._renderRowMeta(oRecord);
						},

						/**
						 * The name, its state and its other name, the Nutri-Score and the row menu; the folder of the result
						 * is the tooltip of its name.
						 */
						_renderRowHead : function Search__renderRowHead(oRecord, itemData) {
							var displayName = oRecord.getData("displayName") || oRecord.getData("name"), title = oRecord.getData("title"),
									state = this._getEntityState(itemData), metadata = oRecord.getData("metadata"), folder = this.getRecordFolder(oRecord);
							var html = '<div class="search-row-head"><span class="itemname' + (metadata ? " " + $html(metadata) : "") + '"><a href="'
									+ $html(this._getBrowseUrlForRecord(oRecord)) + '" class="theme-color-1"'
									+ (folder ? ' title="' + $html(this.msg("message.infolderpath") + " : " + folder.text) + '"' : "") + '>' + $html(displayName) + '</a></span>';
							if (state) {
								html += '<span class="product-state entity-' + $html(state.value) + '">' + $html(state.displayValue) + '</span>';
							}
							if (title && title !== displayName) {
								html += '<span class="search-row-title">' + $html(title) + '</span>';
							}
							return html + this._renderNutriScore(itemData) + this.renderRowMenuButton(oRecord, displayName) + '</div>';
						},

						_getEntityState : function Search__getEntityState(itemData) {
							for (var i = 0; i < ENTITY_STATE_PROPS.length; i++) {
								var state = itemData[ENTITY_STATE_PROPS[i]];
								if (state && state.value) {
									return state;
								}
							}
							return null;
						},

						/**
						 * The Nutri-Score scale, the class reached named for screen readers.
						 */
						_renderNutriScore : function Search__renderNutriScore(itemData) {
							var nutriScore = itemData[NUTRISCORE_PROP] ? itemData[NUTRISCORE_PROP].value : null;
							if (!beCPG.util.contains(NUTRISCORE_CLASSES, nutriScore)) {
								return "";
							}
							var html = '<div class="nutriscore nutrient-score-cell" role="img" aria-label="' + $html(this.msg("label.nutriscore", nutriScore))
									+ '"><span class="nutrient-class" aria-hidden="true">';
							for (var i = 0; i < NUTRISCORE_CLASSES.length; i++) {
								var letter = NUTRISCORE_CLASSES[i];
								html += '<span class="' + (letter === nutriScore ? SELECTED_CLASS + " " : "") + 'nutrient-class-' + letter.toLowerCase() + '">' + letter
										+ '</span>';
							}
							return html + '</span></div>';
						},

						/**
						 * Code, type, family and sub-family, on one line.
						 */
						_renderRowFacts : function Search__renderRowFacts(oRecord, itemData) {
							var facts = [], code = itemData[CODE_PROP], itemType = oRecord.getData("itemType");
							if (code && code.displayValue) {
								facts.push('<span class="search-row-code">' + $html(code.displayValue) + '</span>');
							}
							facts.push('<span class="search-row-type">' + $html(this._getTypeLabel(oRecord)) + '</span>');
							var hierarchy = this._renderHierarchy(itemData, itemType);
							if (hierarchy) {
								facts.push(hierarchy);
							}
							return '<div class="details search-row-facts">' + facts.join(FACT_SEPARATOR) + '</div>';
						},

						/**
						 * The last change, the site and the size of a file, on the last line.
						 */
						_renderRowMeta : function Search__renderRowMeta(oRecord) {
							var facts = [], site = oRecord.getData("site"), modified = this._renderModified(oRecord);
							if (modified) {
								facts.push('<span class="search-row-modified">' + modified + '</span>');
							}
							if (site) {
								facts.push(this.msg("message.insite") + ' <a href="' + Alfresco.constants.URL_PAGECONTEXT + 'site/' + $html(site.shortName) + '/dashboard">'
										+ $html(site.title) + '</a>');
							}
							if (oRecord.getData("size") > 0) {
								facts.push('<span class="meta">' + Alfresco.util.formatFileSize(oRecord.getData("size")) + '</span>');
							}
							return facts.length > 0 ? '<div class="details search-row-meta">' + facts.join(FACT_SEPARATOR) + '</div>' : "";
						},

						/**
						 * The folder of a result, as a text and as the address of the folder.
						 *
						 * @method getRecordFolder
						 * @param oRecord {object} the result
						 * @return {object} text and url, null when the result has no folder
						 */
						getRecordFolder : function Search_getRecordFolder(oRecord) {
							var type = oRecord.getData("type"), path = oRecord.getData("path"), site = oRecord.getData("site");
							if (!beCPG.util.contains(FOLDER_TYPES, type)) {
								return null;
							}
							if (site) {
								return {
									text : "/" + (path || ""),
									url : this.getBrowseUrlForFolderPath(path || "", site)
								};
							}
							return path ? {
								text : path,
								url : this.getBrowseUrlForFolderPath(path)
							} : null;
						},

						/**
						 * The type of an entity as the type menu names it; a document or a folder keeps its
						 * generic label.
						 */
						_getTypeLabel : function Search__getTypeLabel(oRecord) {
							var type = oRecord.getData("type"), typeLabel = type === "entity" ? this.options.typeLabels[oRecord.getData("itemType")] : null;
							return typeLabel || this.buildTextForType(type);
						},

						_renderHierarchy : function Search__renderHierarchy(itemData, itemType) {
							var levels = [];
							for ( var key in itemData) {
								if (itemData.hasOwnProperty(key) && (FAMILY_PATTERN.test(key) || SUB_FAMILY_PATTERN.test(key)) && itemData[key].displayValue) {
									levels[FAMILY_PATTERN.test(key) ? 0 : 1] = this._renderPropLink(key, itemData[key], itemType);
								}
							}
							var parts = [];
							for (var i = 0; i < levels.length; i++) {
								if (levels[i]) {
									parts.push(levels[i]);
								}
							}
							return parts.join(HIERARCHY_SEPARATOR);
						},

						_renderModified : function Search__renderModified(oRecord) {
							var modifiedOn = oRecord.getData("modifiedOn"), modifiedBy = oRecord.getData("modifiedBy");
							if (!modifiedOn) {
								return "";
							}
							var html = this.msg("label.row.modified", '<span class="meta">' + $html(modifiedOn) + '</span>');
							if (modifiedBy) {
								html += ' ' + this.msg("label.row.by") + ' <a href="' + Alfresco.constants.URL_PAGECONTEXT + 'user/'
										+ encodeURI(oRecord.getData("modifiedByUser")) + '/profile">' + $html(YAHOO.lang.trim(modifiedBy)) + '</a>';
							}
							return html;
						},

						_renderRowDescription : function Search__renderRowDescription(oRecord) {
							var text = oRecord.getData("description");
							if (!text) {
								return "";
							}
							var shortText = text.length > DESCRIPTION_MAX_LENGTH ? YAHOO.lang.trim(text.substring(0, DESCRIPTION_MAX_LENGTH)) + "…" : text;
							return '<div class="details search-row-description">' + $html(shortText) + '</div>';
						},

						/**
						 * The other properties of the result, each value searching for the results sharing it.
						 */
						_renderRowProperties : function Search__renderRowProperties(oRecord, itemData) {
							var itemType = oRecord.getData("itemType"), props = [], tags = this._renderRowTags(oRecord);
							for ( var key in itemData) {
								if (itemData.hasOwnProperty(key) && this._isOtherProperty(key)) {
									var prop = this._renderProperty(key, itemData[key], itemType);
									if (prop) {
										props.push(prop);
									}
								}
							}
							for (var i = 0; i < EFFECTIVITY_PROPS.length; i++) {
								var effectivity = itemData[EFFECTIVITY_PROPS[i]];
								if (effectivity && effectivity.value) {
									props.push(this._renderProperty(EFFECTIVITY_PROPS[i], effectivity, itemType));
								}
							}
							if (tags) {
								props.push(tags);
							}
							return props.length > 0 ? '<div class="details search-row-props">' + props.join("") + '</div>' : "";
						},

						_isOtherProperty : function Search__isOtherProperty(key) {
							return !beCPG.util.contains(ENTITY_STATE_PROPS, key) && !beCPG.util.contains(EFFECTIVITY_PROPS, key) && key !== NUTRISCORE_PROP
									&& key !== CODE_PROP && !FAMILY_PATTERN.test(key) && !SUB_FAMILY_PATTERN.test(key);
						},

						_renderProperty : function Search__renderProperty(key, item, itemType) {
							var entries = YAHOO.lang.isArray(item) ? item : [ item ], links = [], label = null;
							for (var i = 0; i < entries.length; i++) {
								if (entries[i] && entries[i].displayValue !== undefined && entries[i].displayValue !== null && String(entries[i].displayValue).length > 0) {
									label = label || entries[i].label;
									links.push(this._renderPropLink(key, entries[i], itemType));
								}
							}
							if (links.length === 0) {
								return "";
							}
							return '<span class="search-row-prop"><span class="search-row-prop-label">' + $html(label) + ' :</span> ' + links.join(", ") + '</span>';
						},

						/**
						 * A property value searching, on click, for the results of the same type sharing it.
						 */
						_renderPropLink : function Search__renderPropLink(key, item, itemType) {
							var propName = key + (item.type === SUBTYPE ? ADDED_SUFFIX : "");
							return '<span id="' + this.id + '|' + $html(propName) + '|' + $html(item.value) + '|' + $html(itemType)
									+ '" class="searchByProp"><a class="search-prop" href="#">' + $html(item.displayValue) + '</a></span>';
						},

						_renderRowTags : function Search__renderRowTags(oRecord) {
							var tags = oRecord.getData("tags");
							if (!tags || tags.length === 0) {
								return "";
							}
							var html = '<span class="search-row-prop search-row-tags"><span class="search-row-prop-label">' + $html(this.msg("label.tags")) + ' :</span> ';
							for (var i = 0; i < tags.length; i++) {
								html += '<span id="' + this.id + '-' + $html(tags[i]) + '" class="searchByTag"><a class="search-tag" href="#">' + $html(tags[i]) + '</a> </span>';
							}
							return html + '</span>';
						},

						/**
						 * Offers the saved searches of the type being searched, and saves the current one.
						 * 
						 * @method setupSavedSearches
						 */
						setupSavedSearches : function Search_setupSavedSearches() {
							if (!this.createSavedSearchMenu || !Dom.get(this.id + "-savedSearchPicker")) {
								return;
							}
							this.options.searchType = SAVED_SEARCH_TYPE;
							this.options.selectedType = this._getSavedSearchSelectedType();
							this.options.formWidth = SAVED_SEARCH_DIALOG_WIDTH;
							this.currentSavedSearchNodeRef = this._takeStoredSavedSearch();
							// A split button, as in the product repository: the button draws its own arrow, so the label carries none
							this.widgets.savedSearchPicker = new YAHOO.widget.Button({
								type : "split",
								label : this.msg("picker.saved-search.choose"),
								menu : [],
								container : Dom.get(this.id + "-savedSearchPicker"),
								lazyloadmenu : false
							});
							this.widgets.savedSearchMenu = this.widgets.savedSearchPicker.getMenu();
							this.createSavedSearchMenu();
							this.loadSavedSearchMenu();
						},

						/**
						 * The type of the search the way the product repository names it: "finishedProduct" for
						 * a beCPG type, "cm_content" for any other.
						 */
						_getSavedSearchSelectedType : function Search__getSavedSearchSelectedType() {
							var datatype = this._getSearchCriteria().datatype || "";
							var parts = datatype.split(PREFIX_SEPARATOR);
							return parts.length < 2 ? null : (parts[0] === BECPG_PREFIX ? parts[1] : parts.join("_"));
						},

						/**
						 * The filter the saved search picker stores: the criteria of this search.
						 */
						findCurrentFilter : function Search_findCurrentFilter() {
							return {
								filterOwner : this.id,
								filterId : FORM_FILTER_ID,
								filterData : this.options.searchQuery
							};
						},

						/**
						 * A saved search was picked: it replaces the whole search, its criteria with no term, tag nor
						 * meaning mode left from the previous one. When the type changes the page reloads: it keeps in
						 * mind which saved search it was so that it can still be edited or deleted afterwards. Kept
						 * only for that reload, it would otherwise come back on the next visit of the page.
						 * 
						 * @method onSavedSearchPicked
						 */
						onSavedSearchPicked : function Search_onSavedSearchPicked(layer, args) {
							var filter = args[1];
							if (!filter || filter.filterId !== FORM_FILTER_ID || !filter.filterData) {
								return;
							}
							var search = {
								searchQuery : filter.filterData.replace(MULTILINGUAL_SEPARATOR, "|"),
								searchTerm : "",
								searchTag : "",
								searchMode : LEXICAL_MODE
							};
							if (this._requiresPageLoad(this._getNextSearch(search))) {
								this._storeSavedSearch(this.currentSavedSearchNodeRef);
							}
							this.refreshSearch(search);
						},

						_storeSavedSearch : function Search__storeSavedSearch(nodeRef) {
							try {
								window.sessionStorage.setItem(SAVED_SEARCH_STORAGE_KEY, nodeRef || "");
							} catch (e) {
								Alfresco.logger.warn("The picked saved search cannot be kept in this browser");
							}
						},

						_takeStoredSavedSearch : function Search__takeStoredSavedSearch() {
							try {
								var nodeRef = window.sessionStorage.getItem(SAVED_SEARCH_STORAGE_KEY);
								window.sessionStorage.removeItem(SAVED_SEARCH_STORAGE_KEY);
								return nodeRef ? nodeRef : null;
							} catch (e) {
								return null;
							}
						},

						/**
						 * The criteria of the search, as the advanced search form writes them.
						 */
						_getSearchCriteria : function Search__getSearchCriteria() {
							return this._parseCriteria(this.options.searchQuery);
						},

						_parseCriteria : function Search__parseCriteria(searchQuery) {
							try {
								return searchQuery && searchQuery.length !== 0 ? YAHOO.lang.JSON.parse(searchQuery) : {};
							} catch (e) {
								return {};
							}
						},

						/**
						 * Switches the results between a list and a grid of cards, the choice being kept per user.
						 * 
						 * @method setupViewToggle
						 */
						setupViewToggle : function Search_setupViewToggle() {
							this.applyView(this._getStoredView());
							Event.on(this.id + VIEW_TOGGLE_SUFFIX, "click", function(e) {
								var target = Event.getTarget(e), button = target.tagName === "BUTTON" ? target : Dom.getAncestorByTagName(target, "button"),
										view = button ? button.getAttribute(VIEW_ATTRIBUTE) : null;
								if (view) {
									Event.preventDefault(e);
									this.applyView(view);
									this._storeView(view);
								}
							}, this, true);
						},

						applyView : function Search_applyView(view) {
							var links = Dom.get(this.id + VIEW_TOGGLE_SUFFIX).getElementsByTagName("button");
							this.currentView = view;
							this._toggleClass(this.id + RESULTS_SUFFIX, GRID_VIEW_CLASS, view === GRID_VIEW);
							this._toggleClass(this.id + RESULTS_SUFFIX, SHEET_VIEW_CLASS, view === SHEET_VIEW);
							this._toggleClass(this.id + SHEET_COLUMNS_SUFFIX, VISIBLE_CLASS, view === SHEET_VIEW);
							for (var i = 0; i < links.length; i++) {
								var isCurrent = links[i].getAttribute(VIEW_ATTRIBUTE) === view;
								this._toggleClass(links[i], SELECTED_CLASS, isCurrent);
								links[i].setAttribute(PRESSED_ATTRIBUTE, String(isCurrent));
							}
							if (view === SHEET_VIEW) {
								this._showSheetColumns();
							} else {
								this._hideSheetColumns();
							}
							this.onResultsScroll();
						},

						_toggleClass : function Search__toggleClass(el, className, isOn) {
							if (isOn) {
								Dom.addClass(el, className);
							} else {
								Dom.removeClass(el, className);
							}
						},

						/**
						 * Replaces the description by one column per metadata field the results carry.
						 * The labels come from the results: nothing is drawn before the first ones arrive.
						 * 
						 * @method _showSheetColumns
						 */
						_showSheetColumns : function Search__showSheetColumns() {
							var dataTable = this.widgets.dataTable, records = dataTable ? dataTable.getRecordSet().getRecords() : [];
							if (this.sheetColumnKeys || records.length === 0) {
								return;
							}
							var columnChoice = this._getStoredColumnChoice();
							dataTable.hideColumn(SUMMARY_COLUMN);
							if (columnChoice.thumbnail) {
								dataTable.setColumnWidth(dataTable.getColumn(IMAGE_COLUMN), SHEET_THUMBNAIL_WIDTH);
							} else {
								dataTable.hideColumn(IMAGE_COLUMN);
							}
							this.sheetColumnKeys = [ SHEET_NAME_COLUMN ];
							dataTable.insertColumn({
								key : SHEET_NAME_COLUMN,
								label : this.msg("label.name"),
								formatter : this.bind(this._renderSheetName)
							});
							var fields = this._getSheetFields(records, columnChoice.fields);
							for (var j = 0; j < fields.length; j++) {
								this.sheetColumnKeys.push(SHEET_COLUMN_PREFIX + fields[j].key);
								dataTable.insertColumn({
									key : SHEET_COLUMN_PREFIX + fields[j].key,
									label : $html(fields[j].label),
									formatter : this.bind(this._renderSheetValue)
								});
							}
							// The new columns are filled by a new rendering of the rows already loaded
							dataTable.render();
						},

						/**
						 * The name column stays in view at the right of the select and picture columns,
						 * whatever their width.
						 */
						_pinSheetNameColumn : function Search__pinSheetNameColumn() {
							var results = Dom.get(this.id + RESULTS_SUFFIX), headers = results.getElementsByTagName("th"), left = 0;
							for (var i = 0; i < headers.length && !Dom.hasClass(headers[i], SHEET_NAME_CLASS); i++) {
								left += headers[i].offsetWidth;
							}
							results.style.setProperty(SHEET_NAME_LEFT_PROPERTY, left + "px");
						},

						_hideSheetColumns : function Search__hideSheetColumns() {
							var dataTable = this.widgets.dataTable;
							if (!this.sheetColumnKeys) {
								return;
							}
							for (var i = 0; i < this.sheetColumnKeys.length; i++) {
								dataTable.removeColumn(dataTable.getColumn(this.sheetColumnKeys[i]));
							}
							for (var j = 0; j < LIST_COLUMNS.length; j++) {
								dataTable.showColumn(LIST_COLUMNS[j]);
							}
							dataTable.setColumnWidth(dataTable.getColumn(IMAGE_COLUMN), LIST_THUMBNAIL_WIDTH);
							this.sheetColumnKeys = null;
							dataTable.render();
						},

						/**
						 * The columns of the sheet, in the configured order: those the user picked or, until
						 * they pick some, the fields holding a value in at least one loaded result, a field
						 * the type never fills only adding an empty column.
						 * 
						 * @param records {Array} the loaded results
						 * @param pickedKeys {Array} the fields the user picked, null when they never did
						 */
						_getSheetFields : function Search__getSheetFields(records, pickedKeys) {
							var fields = this._getAvailableSheetFields(records, pickedKeys === null), shown = [];
							for (var i = 0; i < fields.length; i++) {
								if (pickedKeys === null || beCPG.util.contains(pickedKeys, fields[i].key)) {
									shown.push(fields[i]);
								}
							}
							return shown;
						},

						/**
						 * The metadata fields of the search configuration that the type of the results has.
						 * 
						 * @param records {Array} the loaded results
						 * @param mustBeFilled {boolean} true to keep only the fields holding a value
						 */
						_getAvailableSheetFields : function Search__getAvailableSheetFields(records, mustBeFilled) {
							var names = this.options.metadataFields.split(FIELD_SEPARATOR), fields = [];
							for (var i = 0; i < names.length; i++) {
								for (var j = 0; j < FIELD_PREFIXES.length; j++) {
									var key = FIELD_PREFIXES[j] + names[i], label = this._getFieldLabel(records, key, mustBeFilled);
									if (label) {
										fields.push({
											key : key,
											label : label
										});
										break;
									}
								}
							}
							return fields;
						},

						_getFieldLabel : function Search__getFieldLabel(records, key, mustBeFilled) {
							for (var i = 0; i < records.length; i++) {
								var data = (records[i].getData("itemData") || {})[key];
								if (data && data.label && (!mustBeFilled || this._getSheetValues(data).length > 0)) {
									return data.label;
								}
							}
							return null;
						},

						/**
						 * The columns the user picked for the type searched: the thumbnail flag and the field
						 * keys, null fields meaning they never picked any.
						 */
						_getStoredColumnChoice : function Search__getStoredColumnChoice() {
							try {
								var stored = window.localStorage.getItem(this._getColumnStorageKey());
								if (stored) {
									return YAHOO.lang.JSON.parse(stored);
								}
							} catch (e) {
								Alfresco.logger.warn("The picked columns cannot be read from this browser");
							}
							return {
								thumbnail : true,
								fields : null
							};
						},

						_storeColumnChoice : function Search__storeColumnChoice(choice) {
							try {
								window.localStorage.setItem(this._getColumnStorageKey(), YAHOO.lang.JSON.stringify(choice));
							} catch (e) {
								Alfresco.logger.warn("The picked columns cannot be kept in this browser");
							}
						},

						_getColumnStorageKey : function Search__getColumnStorageKey() {
							return COLUMNS_STORAGE_PREFIX + Alfresco.constants.USERNAME + "." + (this._getSearchCriteria().datatype || "");
						},

						/**
						 * The column picker of the sheet view: a list of check boxes, the thumbnail first.
						 * 
						 * @method setupColumnPicker
						 */
						setupColumnPicker : function Search_setupColumnPicker() {
							var container = Dom.get(this.id + SHEET_COLUMNS_SUFFIX);
							if (!container) {
								return;
							}
							this.columnsMenu = Dom.getElementsByClassName(COLUMNS_MENU_CLASS, "div", container)[0];
							this.columnsButton = Dom.getElementsByClassName(COLUMNS_BUTTON_CLASS, "button", container)[0];
							Event.on(this.columnsButton, "click", this.onColumnsButtonClick, this, true);
							Event.on(this.columnsMenu, "change", this.onColumnChoiceChange, this, true);
							Event.on(document, "click", function(e) {
								if (!Dom.isAncestor(container, Event.getTarget(e))) {
									this._closeColumnsMenu(false);
								}
							}, this, true);
							Event.on(container, "keydown", function(e) {
								if (e.keyCode === YAHOO.util.KeyListener.KEY.ESCAPE) {
									this._closeColumnsMenu(true);
								}
							}, this, true);
						},

						onColumnsButtonClick : function Search_onColumnsButtonClick(e) {
							Event.preventDefault(e);
							if (Dom.hasClass(this.columnsMenu, HIDDEN_CLASS)) {
								this.columnsMenu.innerHTML = this._renderColumnChoices();
								Dom.removeClass(this.columnsMenu, HIDDEN_CLASS);
								this.columnsButton.setAttribute(EXPANDED_ATTRIBUTE, "true");
								var firstChoice = this.columnsMenu.getElementsByTagName("input")[0];
								if (firstChoice) {
									firstChoice.focus();
								}
							} else {
								this._closeColumnsMenu(false);
							}
						},

						_closeColumnsMenu : function Search__closeColumnsMenu(returnFocus) {
							if (!this.columnsMenu || Dom.hasClass(this.columnsMenu, HIDDEN_CLASS)) {
								return;
							}
							Dom.addClass(this.columnsMenu, HIDDEN_CLASS);
							this.columnsButton.setAttribute(EXPANDED_ATTRIBUTE, "false");
							if (returnFocus) {
								this.columnsButton.focus();
							}
						},

						_renderColumnChoices : function Search__renderColumnChoices() {
							var records = this.widgets.dataTable.getRecordSet().getRecords(), choice = this._getStoredColumnChoice();
							var shown = this._getSheetFields(records, choice.fields), shownKeys = [], fields = this._getAvailableSheetFields(records, false);
							for (var i = 0; i < shown.length; i++) {
								shownKeys.push(shown[i].key);
							}
							var html = this._renderColumnChoice(THUMBNAIL_CHOICE, this.msg("label.thumbnail"), choice.thumbnail);
							for (var j = 0; j < fields.length; j++) {
								html += this._renderColumnChoice(fields[j].key, fields[j].label, beCPG.util.contains(shownKeys, fields[j].key));
							}
							return html;
						},

						_renderColumnChoice : function Search__renderColumnChoice(key, label, isChecked) {
							return '<label><input type="checkbox" ' + CHOICE_ATTRIBUTE + '="' + $html(key) + '"' + (isChecked ? ' checked="checked"' : "") + ' /> '
									+ $html(label) + '</label>';
						},

						/**
						 * Keeps the columns now checked and draws the sheet again with them.
						 * 
						 * @method onColumnChoiceChange
						 */
						onColumnChoiceChange : function Search_onColumnChoiceChange() {
							var boxes = this.columnsMenu.getElementsByTagName("input"), choice = {
								thumbnail : false,
								fields : []
							};
							for (var i = 0; i < boxes.length; i++) {
								var key = boxes[i].getAttribute(CHOICE_ATTRIBUTE);
								if (key === THUMBNAIL_CHOICE) {
									choice.thumbnail = boxes[i].checked;
								} else if (boxes[i].checked) {
									choice.fields.push(key);
								}
							}
							this._storeColumnChoice(choice);
							this._hideSheetColumns();
							this._showSheetColumns();
						},

						_getSheetValues : function Search__getSheetValues(data) {
							var entries = YAHOO.lang.isArray(data) ? data : (data ? [ data ] : []), values = [];
							for (var i = 0; i < entries.length; i++) {
								var text = entries[i].displayValue !== undefined ? entries[i].displayValue : entries[i].value;
								if (text !== null && text !== undefined && String(text).length > 0) {
									values.push($html(String(text)));
								}
							}
							return values;
						},

						_renderSheetName : function Search__renderSheetName(elCell, oRecord) {
							elCell.innerHTML = '<a href="' + this._getBrowseUrlForRecord(oRecord) + '" class="theme-color-1 ' + $html(oRecord.getData("metadata") || "")
									+ '">' + $html(oRecord.getData("displayName")) + '</a>';
						},

						_renderSheetValue : function Search__renderSheetValue(elCell, oRecord, oColumn) {
							var data = (oRecord.getData("itemData") || {})[oColumn.getKey().substring(SHEET_COLUMN_PREFIX.length)],
									html = this._getSheetValues(data).join(VALUE_SEPARATOR);
							// a long value is cut at the column width: its whole text stays at hand
							elCell.innerHTML = html.length !== 0 ? '<span title="' + html.replace(/"/g, "&quot;") + '">' + html + '</span>' : "";
						},

						_getStoredView : function Search__getStoredView() {
							try {
								return window.localStorage.getItem(VIEW_STORAGE_PREFIX + Alfresco.constants.USERNAME) || LIST_VIEW;
							} catch (e) {
								return LIST_VIEW;
							}
						},

						_storeView : function Search__storeView(view) {
							try {
								window.localStorage.setItem(VIEW_STORAGE_PREFIX + Alfresco.constants.USERNAME, view);
							} catch (e) {
								Alfresco.logger.warn("The search view cannot be stored in this browser");
							}
						},

						/**
						 * Shows the "show more" button while results remain to be loaded, then
						 * loads them straight away when the end of the list is already on screen.
						 * 
						 * @method onResultsRendered
						 */
						onResultsRendered : function Search_onResultsRendered() {
							if (this.currentView === SHEET_VIEW) {
								this._showSheetColumns();
								this._pinSheetNameColumn();
							}
							if (this._hasMoreResults()) {
								Dom.removeClass(this.id + BOTTOM_BAR_SUFFIX, HIDDEN_CLASS);
							} else {
								Dom.addClass(this.id + BOTTOM_BAR_SUFFIX, HIDDEN_CLASS);
							}
							this.onResultsScroll();
						},

						/**
						 * Loads the next results when the end of the list comes on screen.
						 * 
						 * @method onResultsScroll
						 */
						onResultsScroll : function Search_onResultsScroll() {
							var results = Dom.get(this.id + RESULTS_SUFFIX);
							if (!results) {
								return;
							}
							var isOwnScroll = results.scrollHeight > results.clientHeight + 1, remaining = isOwnScroll ? results.scrollHeight - results.scrollTop
									- results.clientHeight : results.getBoundingClientRect().bottom - Dom.getViewportHeight();
							if (remaining < SCROLL_THRESHOLD) {
								this.loadMoreResults();
							}
						},

						/**
						 * States whether results of the current search remain to be loaded,
						 * within the limit of the maximum number of results displayed.
						 * 
						 * @method _hasMoreResults
						 * @return {boolean}
						 */
						_hasMoreResults : function Search__hasMoreResults() {
							return !this.resultsExhausted && this.currentPage * this.options.pageSize < this.resultsCount;
						},

						/**
						 * Appends the next page of results to the list, one request at a time.
						 * 
						 * @method loadMoreResults
						 */
						loadMoreResults : function Search_loadMoreResults() {
							if (this.loadingMoreResults || !this._hasMoreResults()) {
								return;
							}
							this.loadingMoreResults = true;
							this.widgets.showMoreButton.set("disabled", true);
							this.currentPage++;

							var requestId = this.currentRequestId;
							this.widgets.dataSource.sendRequest(this._buildSearchParams(this.searchRepository, this.searchAllSites, this.searchTerm,
									this.searchTag, this.searchSort), {
								success : function(sRequest, oResponse, oPayload) {
									if (requestId === this.currentRequestId) {
										this.onMoreResultsLoaded(sRequest, oResponse, oPayload);
									}
								},
								failure : function(sRequest, oResponse) {
									if (requestId === this.currentRequestId) {
										this.onMoreResultsFailure(sRequest, oResponse);
									}
								},
								scope : this
							});
						},

						/**
						 * @method onMoreResultsLoaded
						 */
						onMoreResultsLoaded : function Search_onMoreResultsLoaded(sRequest, oResponse, oPayload) {
							this._endLoadingMoreResults();
							// An empty page means the cached result list is shorter than announced: stop asking for more
							this.resultsExhausted = !oResponse.results || oResponse.results.length === 0;
							this.widgets.dataTable.onDataReturnAppendRows.call(this.widgets.dataTable, sRequest, oResponse, oPayload);
						},

						/**
						 * @method onMoreResultsFailure
						 */
						onMoreResultsFailure : function Search_onMoreResultsFailure(sRequest, oResponse) {
							this._endLoadingMoreResults();
							// The page was not loaded: the "show more" button asks for it again
							this.currentPage--;
							Alfresco.util.PopupManager.displayMessage({
								text : this.msg("message.failure")
							});
						},

						_endLoadingMoreResults : function Search__endLoadingMoreResults() {
							this.loadingMoreResults = false;
							this.widgets.showMoreButton.set("disabled", false);
						},

						/**
						 * The default search is not in the address of the page: the pages opened from
						 * the results need it to work on the same list.
						 * 
						 * @method _getSearchUrlArguments
						 * @return {string} query string of the current search
						 */
						_getSearchUrlArguments : function Search__getSearchUrlArguments() {
							if (!this.options.defaultSearch) {
								return location.search;
							}
							return (location.search.length !== 0 ? location.search + "&" : "?") + QUERY_ARGUMENT + "="
									+ encodeURIComponent(this.options.searchQuery) + "&" + SORT_ARGUMENT + "=" + encodeURIComponent(this.searchSort);
						},

						/**
						 * Perform a search for a given prop value The tag is
						 * simply handled as search term
						 */
						searchByProp : function Search_searchProp(param) {
							var parts = param.split("|"), key = parts[0], value = parts[1], type = parts[2], query = {};
							query[key] = value;
							query.datatype = type;

							this.refreshSearch({
								searchTag : "",
								searchTerm : this.searchTerm,
								searchQuery : YAHOO.lang.JSON.stringify(query)
							});
						},
						/**
						 * Export the search page by full URL refresh
						 * 
						 * @method exportSearch
						 * @param args
						 *            {object} search args
						 */
						exportSearch : function Search_exportSearch(args) {

							var searchTerm = this.searchTerm;
							if (args.searchTerm !== undefined) {
								searchTerm = args.searchTerm;
							}
							var searchTag = this.searchTag;
							if (args.searchTag !== undefined) {
								searchTag = args.searchTag;
							}

							var searchSort = this.searchSort;
							if (args.searchSort !== undefined) {
								searchSort = args.searchSort;
							}
							var searchQuery = this.options.searchQuery;
							if (args.searchQuery !== undefined) {
								searchQuery = args.searchQuery;
							}
							
							var searchAllSites = this.searchAllSites;
					         if (args.searchAllSites !== undefined)
					         {
					            searchAllSites = args.searchAllSites;
					         }

							var searchRepository = this.searchRepository;
							if (args.searchRepository !== undefined) {
								searchRepository = args.searchRepository;
							}

							// call webscript
							var reportFileName = args.reportFileName;
							if (reportFileName) {
								var extIndex = reportFileName.lastIndexOf(".");
								var timestamp = Alfresco.util.formatDate(new Date(), "ddmmyyyy-HHMM");
								if (extIndex !== -1) {
									reportFileName = reportFileName.substring(0, extIndex) + "_" + timestamp + reportFileName.substring(extIndex);
								} else {
									reportFileName = reportFileName + "_" + timestamp;
								}
							}

							var url = Alfresco.constants.PROXY_URI + "becpg/report/exportsearch/" + args.reportTpl.replace("://", "/") + "/"
									+ encodeURIComponent(reportFileName);

							// add search data webscript arguments
							url += "?term=" + encodeURIComponent(searchTerm);
							if (searchSort.length !== 0) {
								url += "&sort=" + encodeURIComponent(searchSort);
							}
							if (searchQuery.length !== 0) {
								url += "&query=" + encodeURIComponent(searchQuery);
							} else {
								if (searchTag.length !== 0) {
									url += "&tag=" + encodeURIComponent(searchTag);
								}
							}
							
							 if(this.options.siteId.length !== 0 && !searchAllSites && !searchRepository) { 
							    url +="&site=" + this.options.siteId + "&repo=false"; } 
							 else {
								url += "&site=&repo=true";
							}
							
							beCPG.util.launchAsyncDownload(reportFileName, args.reportTplName , url);

						},

						onBulkEditClick : function Search_onBulkEditClick(e, obj) {

							// redirect back to the search page - with
							// appropriate site
							// context
							var url = Alfresco.constants.URL_PAGECONTEXT;

							// add search data webscript arguments
							url += "bulk-edit" + this._getSearchUrlArguments();

							window.location = url;
						},

						onWUsedClick : function Search_onWUsedClick(e, obj) {

							// redirect back to the search page - with
							// appropriate site
							// context
							var url = Alfresco.constants.URL_PAGECONTEXT;

							// add search data webscript arguments
							url += "wused" + this._getSearchUrlArguments();

							window.location = url;
						},

						/**
						 * Build URI parameter string for search JSON data
						 * webscript
						 * 
						 * @method _buildSearchParams
						 */
						_buildSearchParams : function Search__buildSearchParams(searchRepository, searchAllSites, searchTerm, searchTag, searchSort) {
							var site = searchAllSites ? "" : this.options.siteId, isLexical = !this.searchMode || this.searchMode === LEXICAL_MODE;
							// Ranking by meaning sorts by relevance only
							searchSort = isLexical ? searchSort : "";
							var params = YAHOO.lang
									.substitute(
											"site={site}&term={term}&tag={tag}&maxResults={maxResults}&sort={sort}&query={query}&repo={repo}&metadataFields={metadataFields}&page={page}&pageSize={pageSize}&rootNode={rootNode}",
											{
												site : encodeURIComponent(site),
												repo : searchRepository.toString(),
												term : encodeURIComponent(searchTerm),
												tag : encodeURIComponent(searchTag),
												sort : encodeURIComponent(searchSort),
												query : encodeURIComponent(this.options.searchQuery),
												rootNode : encodeURIComponent(this.options.searchRootNode),
												metadataFields : encodeURIComponent(this.options.metadataFields),
												page : this.currentPage,
												pageSize : this.options.pageSize,
												// Above 1000 the repository drops the cap entirely
												maxResults : this.options.maxSearchResults
											});
							if (!isLexical) {
								params += "&mode=" + encodeURIComponent(this.searchMode);
							}

							// A cached result list belongs to one set of criteria: without this, a new search
							// would come back with the identifier of the previous one, and the server would
							// serve its results instead of running the query again
							var criteria = params.replace(/&page=[^&]*/, "");
							if (this.searchCriteria !== criteria) {
								this.searchCriteria = criteria;
								this.queryExecutionId = null;
								this.pageCursor = null;
							}

							if (this.queryExecutionId) {
								params += "&queryExecutionId=" + encodeURIComponent(this.queryExecutionId);
							}
							if (this.pageCursor) {
								params += "&pageCursor=" + encodeURIComponent(this.pageCursor);
							}
							// The facets count the whole result list: the first page is enough to get them. The
							// filters of the Alfresco Search Manager follow those configured for the searched type
							var facetFields = this._getFacetFields();
							if (this.currentPage === 1) {
								params += "&searchManagerFacets=true";
								if (facetFields) {
									params += "&facetFields=" + encodeURIComponent(facetFields);
								}
							}

							return params;
						},

						/**
						 * The facet properties configured for the searched type, or those of the default entry.
						 */
						_getFacetFields : function Search__getFacetFields() {
							var datatype = this._getSearchCriteria().datatype || "";
							return this.options.facetFields[datatype] || this.options.facetFields[DEFAULT_FACETS_KEY] || "";
						},

						/**
						 * The scope buttons wait for the running search: a click then is ignored.
						 * 
						 * @method setupScope
						 */
						setupScope : function Search_setupScope() {
							var handlers = [ this.onAllSiteSearch, this.onRepositorySearch, this.onSiteSearch ];
							for (var i = 0; i < SCOPE_LINK_SUFFIXES.length; i++) {
								var button = Dom.get(this.id + SCOPE_LINK_SUFFIXES[i]);
								if (button) {
									Event.on(button, "click", this._createScopeHandler(button, handlers[i]), this, true);
								}
							}
						},

						_createScopeHandler : function Search__createScopeHandler(button, handler) {
							return function(e) {
								Event.preventDefault(e);
								if (button.getAttribute(DISABLED_ATTRIBUTE) !== "true" && !Dom.hasClass(button, ACTIVE_CLASS)) {
									handler.call(this, e);
								}
							};
						},

						_disableItems : function Search__disableItems() {
							this._setScopeDisabled(true);
						},

						/**
						 * Enables the scope buttons once the search is over.
						 * 
						 * @method _enableItems
						 */
						_enableItems : function Search__enableItems() {
							this._setScopeDisabled(false);
						},

						_setScopeDisabled : function Search__setScopeDisabled(isDisabled) {
							for (var i = 0; i < SCOPE_LINK_SUFFIXES.length; i++) {
								var button = Dom.get(this.id + SCOPE_LINK_SUFFIXES[i]);
								if (button) {
									button.setAttribute(DISABLED_ATTRIBUTE, String(isDisabled));
								}
							}
						},

						/**
						 * Public functions
						 * 
						 * Functions designed to be called form external sources
						 */

						/**
						 * Public function to get array of selected items
						 * 
						 * @method getSelectedItems
						 * @return {Array} Currently selected items
						 */
						getSelectedItems : function EntityDataGrid_getSelectedItems() {
							var items = [], recordSet = this.widgets.dataTable.getRecordSet(), startRecord = 0, endRecord = recordSet.getLength(), record;

							for (var i = startRecord; i <= endRecord; i++) {
								record = recordSet.getRecord(i);
								if (record != null && this.selectedItems[record.getData("nodeRef")]) {
									var node = record.getData();
									node.jsNode = {};
								    var isContainer = record._oData.type != "document" ? true : false;
								    node.jsNode.isContainer = isContainer;
									items.push(node);
								}
							}

							return items;
						},

						/**
						 * Public function to select items by specified groups
						 * 
						 * @method selectItems
						 * @param p_selectType
						 *            {string} Can be one of the following:
						 * 
						 * <pre>
						 * selectAll - all items
						 * selectNone - deselect all
						 * selectInvert - invert selection
						 * </pre>
						 */
						selectItems : function EntityDataGrid_selectItems(p_selectType) {
							var recordSet = this.widgets.dataTable.getRecordSet(), checks = Selector.query('input[type="checkbox"]',
									this.widgets.dataTable.getTbodyEl()), startRecord = 0, len = checks.length, record, i, fnCheck;

							switch (p_selectType) {
							case "selectAll":
							case "selectAllPages":
								fnCheck = function(assetType, isChecked) {
									return true;
								};
								break;

							case "selectNone":
								fnCheck = function(assetType, isChecked) {
									return false;
								};
								break;

							case "selectInvert":
								fnCheck = function(assetType, isChecked) {
									return !isChecked;
								};
								break;
							default:
								fnCheck = function(assetType, isChecked) {
									return isChecked;
								};
							}

							if (p_selectType == "selectAllPages") {
								this.allPages = true;
							} else {
								this.allPages = false;
							}

							for (i = 0; i < len; i++) {
								record = recordSet.getRecord(i + startRecord);
								this.selectedItems[record.getData("nodeRef")] = checks[i].checked = fnCheck(record.getData("type"), checks[i].checked);
							}

							Bubbling.fire("selectedItemsChanged");
						},

						/**
						 * The results actions menu: the selection, the actions on the selected results, the where-used
						 * and the similar products.
						 *
						 * @method setupActionsMenu
						 */
						setupActionsMenu : function Search_setupActionsMenu() {
							this.widgets.actionsButton = Alfresco.util.createYUIButton(this, "actions-button", this.onActionsMenu, {
								type : "menu",
								menu : "actions-menu",
								lazyloadmenu : false
							});
							this.widgets.actionsMenu = this.widgets.actionsButton.getMenu();
							this.setupSimilarEntities(this.widgets.actionsMenu);
							Event.on(this.id + SELECT_ALL_SUFFIX, "click", function(e) {
								this.selectItems(Event.getTarget(e).checked ? "selectAll" : "selectNone");
							}, this, true);
						},

						/**
						 * Runs the entry picked in the results actions menu, its class naming the action.
						 *
						 * @method onActionsMenu
						 * @param sType {string} event type
						 * @param aArgs {Array} [0] the DOM event, [1] the menu item
						 */
						onActionsMenu : function Search_onActionsMenu(sType, aArgs) {
							var menuItem = aArgs[1], action = menuItem ? Alfresco.util.findEventClass(menuItem) : null;
							if (aArgs[0]) {
								Event.preventDefault(aArgs[0]);
							}
							if (!action || (menuItem.cfg && menuItem.cfg.getProperty("disabled"))) {
								return;
							}
							if (beCPG.util.contains(SELECT_ACTIONS, action)) {
								this.selectItems(action);
							} else if (action === SIMILAR_SHEET_ACTION || action === SIMILAR_COMPOSITION_ACTION) {
								this.findSimilarEntities(action === SIMILAR_COMPOSITION_ACTION);
							} else if (typeof this[action] === "function") {
								this[action].call(this, this.getSelectedItems());
							}
						},

						/**
						 * The actions on the selected results follow the selection: each needs a selected result and the
						 * permissions its "rel" names on every one of them.
						 *
						 * @method onSelectedItemsChanged
						 */
						onSelectedItemsChanged : function Search_onSelectedItemsChanged() {
							if (!this.widgets.actionsMenu) {
								return;
							}
							var items = this.getSelectedItems(), userAccess = this._getSelectionAccess(items), menuItems = this.widgets.actionsMenu.getItems();
							for (var i = 0; i < menuItems.length; i++) {
								var link = menuItems[i].element.firstChild;
								if (link && link.getAttribute && link.getAttribute(SELECTION_ATTRIBUTE) === "true" && !menuItems[i].cfg.getProperty("submenu")) {
									menuItems[i].cfg.setProperty("disabled", items.length === 0 || !this._hasPermissions(link.rel, userAccess));
								}
							}
							this._updateSelectAllBox(items.length);
							this.updateSimilarButton();
							beCPG.util.updateCompareMenuItem(this.widgets.actionsMenu, this._getSelectedProductNodeRefs().length);
							this._updateDisabledStates(this.widgets.actionsMenu.getItems());
						},

						/**
						 * Screen readers hear the entries of the actions menu that cannot run now.
						 */
						_updateDisabledStates : function Search__updateDisabledStates(menuItems) {
							for (var i = 0; i < menuItems.length; i++) {
								var link = menuItems[i].element.firstChild;
								if (link && link.setAttribute) {
									link.setAttribute(DISABLED_ATTRIBUTE, String(menuItems[i].cfg.getProperty("disabled") === true));
								}
							}
						},

						/**
						 * The access the user has on every selected result: a permission counts when all of them grant it.
						 */
						_getSelectionAccess : function Search__getSelectionAccess(items) {
							var userAccess = {}, permission;
							for (var i = 0; i < items.length; i++) {
								items[i].permissions.userAccess.content = !items[i].jsNode.isContainer;
								var itemAccess = items[i].permissions.userAccess;
								if (i === 0) {
									for (permission in itemAccess) {
										if (itemAccess.hasOwnProperty(permission)) {
											userAccess[permission] = Boolean(itemAccess[permission]);
										}
									}
								} else {
									for (permission in userAccess) {
										if (userAccess.hasOwnProperty(permission)) {
											userAccess[permission] = userAccess[permission] && Boolean(itemAccess[permission]);
										}
									}
								}
							}
							return userAccess;
						},

						/**
						 * States whether the selection grants every permission of a comma separated list.
						 */
						_hasPermissions : function Search__hasPermissions(rel, userAccess) {
							var permissions = rel ? rel.split(",") : [];
							for (var i = 0; i < permissions.length; i++) {
								if (permissions[i] !== ALL_PAGES_PERMISSION && permissions[i].length !== 0 && !userAccess[permissions[i]]) {
									return false;
								}
							}
							return true;
						},

						/**
						 * The select-all boxes are checked when every loaded result is, mixed when some are.
						 */
						_updateSelectAllBox : function Search__updateSelectAllBox(selectedCount) {
							var total = this.widgets.dataTable.getRecordSet().getLength(),
									boxes = [ Dom.get(this.id + SELECT_ALL_SUFFIX), Dom.getElementsByClassName(SELECT_ALL_CLASS, "input", this.widgets.dataTable.getTheadEl())[0] ];
							for (var i = 0; i < boxes.length; i++) {
								if (boxes[i]) {
									boxes[i].checked = total > 0 && selectedCount === total;
									boxes[i].indeterminate = selectedCount > 0 && selectedCount < total;
									boxes[i].disabled = total === 0;
								}
							}
						},

						/**
						 * Compares the selected products, the first of the result list being the reference.
						 *
						 * @method onActionCompareEntities
						 */
						onActionCompareEntities : function Search_onActionCompareEntities() {
							beCPG.util.compareEntities(this, this._getSelectedProductNodeRefs());
						},

						_getSelectedProductNodeRefs : function Search__getSelectedProductNodeRefs() {
							var items = this.getSelectedItems(), nodeRefs = [];
							for (var i = 0; i < items.length; i++) {
								if (Alfresco.util.arrayContains(items[i].aspects, PRODUCT_ASPECT)) {
									nodeRefs.push(items[i].nodeRef);
								}
							}
							return nodeRefs;
						},

						/**
					       * Delete Multiple Records.
					       *
					       * @method onActionDelete
					       * @param records {object} Object literal representing one or more file(s) or folder(s) to be actioned
					       */
					      onActionDeleteMultiple: function DLTB_onActionDelete(records)
					      {
					         var me = this,
					            fileNames = [];
					         
					         // Handle a single record being provided...
					         if (typeof records.length === "undefined")
					         {
					            records = [records];
					         }
					         for (var i = 0, j = records.length; i < j; i++)
					         {
					            fileNames.push("<span class=\"" + (records[i].jsNode.isContainer ? "folder" : "document") + "\">" + $html(records[i].displayName) + "</span>");
					         }
					         
					         var confirmTitle = this.msg("title.multiple-delete.confirm"),
					            confirmMsg = this.msg("message.multiple-delete.confirm", records.length);

					         confirmMsg += "<div class=\"toolbar-file-list\">" + fileNames.join("") + "</div>";

					         Alfresco.util.PopupManager.displayPrompt(
					         {
					            title: confirmTitle,
					            text: confirmMsg,
					            noEscape: true,
					            modal: true,
					            buttons: [
					            {
					               text: this.msg("button.delete"),
					               handler: function DLTB_onActionDelete_delete()
					               {
					                  this.destroy();
					                  me._onActionDeleteConfirm.call(me, records);
					               }
					            },
					            {
					               text: this.msg("button.cancel"),
					               handler: function DLTB_onActionDelete_cancel()
					               {
					                  this.destroy();
					               },
					               isDefault: true
					            }]
					         });
					      },

					      /**
					       * Delete Multiple Records confirmed.
					       *
					       * @method _onActionDeleteConfirm
					       * @param records {array} Array containing records to be deleted
					       * @private
					       */
					      _onActionDeleteConfirm: function DLTB__onActionDeleteConfirm(records)
					      {
					         var multipleRecords = [], i, ii, me = this;
					         for (i = 0, ii = records.length; i < ii; i++)
					         {
					            multipleRecords.push(records[i].nodeRef);
					         }
					         
					         // Success callback function
					         var fnSuccess = function DLTB__oADC_success(data, records)
					         {
					            var result;
					            var successCount = 0;
					            
					            // Did the operation succeed?
					            if (!data.json.overallSuccess)
					            {
					               Alfresco.util.PopupManager.displayMessage(
					               {
					                  text: this.msg("message.multiple-delete.failure")
					               });
					               return;
					            }
					            
					            
					            for (i = 0, ii = data.json.totalResults; i < ii; i++)
					            {
					               result = data.json.results[i];
					               
					               if (result.success)
					               {
					                  
					                  successCount++;
					                
					               }
					            }
					          
					            Alfresco.util.PopupManager.displayMessage(
					            {
					               text: this.msg("message.multiple-delete.success", successCount)
					            });

								me.refreshSearch({});
					         };
					         
					         // Construct the data object for the genericAction call
					         this.modules.actions.genericAction(
					         {
					            success:
					            {
					               callback:
					               {
					                  fn: fnSuccess,
					                  scope: this,
					                  obj: records
					               }
					            },
					            failure:
					            {
					               message: this.msg("message.multiple-delete.failure")
					            },
					            webscript:
					            {
					               method: Alfresco.util.Ajax.DELETE,
					               name: "files"
					            },
					            wait:
					            {
					               message: this.msg("message.multiple-delete.please-wait")
					            },
					            config:
					            {
					               requestContentType: Alfresco.util.Ajax.JSON,
					               dataObj:
					               {
					                  nodeRefs: multipleRecords
					               }
					            }
					         });
					      }


					});

	if (Alfresco.doclib && Alfresco.doclib.Actions) {
		YAHOO.lang.augmentProto(beCPG.custom.Search, Alfresco.doclib.Actions);
		
	}

	// Saved searches: the same store and dialogs as the product repository
	if (beCPG.component.SavedSearchPicker) {
		YAHOO.lang.augmentProto(beCPG.custom.Search, beCPG.component.SavedSearchPicker);
	}

	// Facet column, applied filters and states, similar products, row menu
	YAHOO.lang.augmentProto(beCPG.custom.Search, beCPG.component.SearchFacets);
	YAHOO.lang.augmentProto(beCPG.custom.Search, beCPG.component.SearchFilters);
	YAHOO.lang.augmentProto(beCPG.custom.Search, beCPG.component.SimilarEntitiesSearch);
	YAHOO.lang.augmentProto(beCPG.custom.Search, beCPG.component.SearchRowMenu);

})();
