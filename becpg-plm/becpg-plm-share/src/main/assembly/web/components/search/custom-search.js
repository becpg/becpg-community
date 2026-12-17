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

	var DEFAULT_FACETS_KEY = "default", FACETS_SUFFIX = "-facets", FACET_LINK_CLASS = "search-facet-value", FACET_SELECTED_CLASS = "selected", PROPERTY_CRITERION_PREFIX = "prop_",
			NODEREF_CRITERION_SUFFIX = "_added", HIERARCHY_FIELD = "Hierarchy",
			NODEREF_PATTERN = /^\w+:\/\/\w+\/.+/;

	/**
	 * Warnings of the repository about incomplete results, one message per warning code
	 */
	var SEARCH_WARNING_MSG_PREFIX = "message.search-warning.", SEARCH_WARNING_SEPARATOR = " ", SEARCH_WARNING_DISPLAY_TIME = 8;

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
										warnings : "warnings"
									}
								}
							});

							this.setupFacets();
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

							// setup of the datatable.
							this._setupDataTable();

							// set initial value and register the "enter" event
							// on the
							// search text field
							var queryInput = Dom.get(this.id + "-search-text");
							queryInput.value = this.options.initialSearchTerm;

							// this.widgets.enterListener = new
							// YAHOO.util.KeyListener(queryInput, {
							// keys : YAHOO.util.KeyListener.KEY.ENTER
							// }, {
							// fn : me._searchEnterHandler,
							// scope : this,
							// correctScope : true
							// }, "keydown").enable();

							// this.widgets.enterListener.enable();

							// search YUI button
							// this.widgets.searchButton =
							// Alfresco.util.createYUIButton(this,
							// "search-button", this.onSearchClick);
							// this._disableItems();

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
							// set initially selected sort button label
							var menuItems = this.widgets.sortButton.getMenu().getItems();
							for ( var m in menuItems) {
								if (menuItems[m].value === this.options.initialSort) {
									this.widgets.sortButton.set("label", this.msg("label.sortby", menuItems[m].cfg.getProperty("text")) + " "
											+ Alfresco.constants.MENU_ARROW_SYMBOL);
									break;
								}
							}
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

							if (Dom.get(this.id + "-wused")) {
								this.widgets.wUsedButton = Alfresco.util.createYUIButton(this, "wused", this.onWUsedClick);
							}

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

								// set initially selected export button label
								var menuItems = this.widgets.exportButton.getMenu().getItems();
								for ( var m in menuItems) {
									if (menuItems[m].value === "-") {
										this.widgets.exportButton.set("label", this.msg("label.export-search", menuItems[m].cfg.getProperty("text"))
												+ " " + Alfresco.constants.MENU_ARROW_SYMBOL);
										break;
									}
								}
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

							// Item Select menu button
							this.widgets.itemSelect = Alfresco.util.createYUIButton(this, "itemSelect-button", this.onItemSelect, {
								type : "menu",
								menu : "itemSelect-menu",
								disabled : false
							});

							// Selected Items menu button
							this.widgets.selectedItems = Alfresco.util.createYUIButton(this, "selectedItems-button", this.onSelectedItems, {
								type : "menu",
								menu : "selectedItems-menu",
								lazyloadmenu : false,
								disabled : true
							});

							

							// DocLib Actions module
					        this.modules.actions = new Alfresco.module.DoclibActions();
							
							// Finally show the component body here to prevent
							// UI
							// artifacts on YUI button decoration
							Dom.setStyle(this.id + "-body", "visibility", "visible");
						},
						/**
						 * Refresh the search page by full URL refresh
						 * 
						 * @method refreshSearch
						 * @param args
						 *            {object} search args
						 */
						refreshSearch : function Search_refreshSearch(args) {
							var searchTerm = this.searchTerm;
							if (args.searchTerm !== undefined) {
								searchTerm = args.searchTerm;
							}
							var searchTag = this.searchTag;
							if (args.searchTag !== undefined) {
								searchTag = args.searchTag;
							}
							var searchAllSites = this.searchAllSites;
							if (args.searchAllSites !== undefined) {
								searchAllSites = args.searchAllSites;
							}
							var searchRepository = this.searchRepository;
							if (args.searchRepository !== undefined) {
								searchRepository = args.searchRepository;
							}
							var searchSort = this.searchSort;
							if (args.searchSort !== undefined) {
								searchSort = args.searchSort;
							}
							var searchQuery = this.options.searchQuery;
							if (args.searchQuery !== undefined) {
								searchQuery = args.searchQuery;
							}

							// redirect back to the search page - with
							// appropriate site context
							var url = Alfresco.constants.URL_PAGECONTEXT;
							if (this.options.siteId.length !== 0) {
								url += "site/" + this.options.siteId + "/";
							}

							// add search data webscript arguments
							url += "search?t=" + encodeURIComponent(searchTerm);
							url += "&s=" + encodeURIComponent(searchSort);
							if (searchQuery.length !== 0) {
								// if we have a query (already encoded), then
								// apply it
								// most other options such as tag, terms are
								// trumped
								url += "&q=" + encodeURIComponent(searchQuery);
							} else if (searchTag.length !== 0) {
								url += "&tag=" + encodeURIComponent(searchTag);
							}
							url += "&a=" + searchAllSites + "&r=" + searchRepository;
							window.location = url;
						},

						_setupDataTable : function Search_setupDataTable() {
							/**
							 * DataTable Cell Renderers
							 * 
							 * Each cell has a custom renderer defined as a
							 * custom function. See YUI documentation for
							 * details. These MUST be inline in order to have
							 * access to the Alfresco.Search class (via the "me"
							 * variable).
							 */
							var me = this;

							/**
							 * Thumbnail custom datacell formatter
							 * 
							 * @method renderCellThumbnail
							 * @param elCell
							 *            {object}
							 * @param oRecord
							 *            {object}
							 * @param oColumn
							 *            {object}
							 * @param oData
							 *            {object|string}
							 */
							renderCellThumbnail = function Search_renderCellThumbnail(elCell, oRecord, oColumn, oData) {
								oColumn.width = 100;
								Dom.setStyle(elCell.parentNode, "width", oColumn.width + "px");
								//Dom.setStyle(elCell.parentNode, "background-color", "#f4f4f4");
								Dom.addClass(elCell, "thumbnail-cell");
								if (oRecord.getData("type") === "document") {
									Dom.addClass(elCell, "thumbnail");
								}

								elCell.innerHTML = me.buildThumbnailHtml(oRecord);
							};

							renderCellSelected = function(elCell, oRecord, oColumn, oData) {
								Dom.setStyle(elCell, "width", oColumn.width + "px");
								Dom.setStyle(elCell.parentNode, "width", oColumn.width + "px");

								var rowLabel = me.msg("label.select-row", oRecord.getData("displayName") || oRecord.getData("name") || "");
								elCell.innerHTML = '<input id="checkbox-' + oRecord.getId() + '" type="checkbox" name="fileChecked" value="' + oData
										+ '" aria-label="' + $html(rowLabel) + '"' + (me.selectedItems[oData] ? ' checked="checked">' : '>');

							};

							/**
							 * Description/detail custom cell formatter
							 * 
							 * @method renderCellDescription
							 * @param elCell
							 *            {object}
							 * @param oRecord
							 *            {object}
							 * @param oColumn
							 *            {object}
							 * @param oData
							 *            {object|string}
							 */
							renderCellDescription = function Search_renderCellDescription(elCell, oRecord, oColumn, oData) {
								// apply class to the appropriate TD cell
								Dom.addClass(elCell.parentNode, "description");

								// site and repository items render with
								// different
								// information available
								var site = oRecord.getData("site");
								var url = me._getBrowseUrlForRecord(oRecord);

								// displayname and link to details page
								var displayName = oRecord.getData("displayName");

								var metadata = oRecord.getData("metadata");
								
								var entityStateProps = [
										"prop_bcpg_productState",
								 		"prop_bcpg_supplierState",
								        "prop_bcpg_clientState",
								        "prop_bcpg_documentState",
								        "prop_bcpg_productCollectionState",
								        "prop_ecm_ecoState",
								        "prop_pjt_projectState",
								        "prop_qa_batchState",
								        "prop_qa_ncState",
								        "prop_qa_qcState"
								];

								var effectivityProps = [
										"prop_cm_from",
								 		"prop_cm_to"
								];

								var desc = '<span class="itemname ' + (metadata ? (' ' + metadata) : '') + '"><a href="' + url
										+ '" class="theme-color-1">' + $html(displayName);
										
										
								var itemData = oRecord.getData("itemData");
								
								if (itemData != null) {
								    var stateToDisplay = null;
								
								    for (var i = 0; i < entityStateProps.length; i++) {
								        var entityStateProp = entityStateProps[i];
								        if (itemData[entityStateProp] != null && itemData[entityStateProp].value != null) {
								            stateToDisplay = itemData[entityStateProp];
								            break;
								        }
								    }
								
								    if (stateToDisplay != null) {
								        desc += ' <span class="product-state entity-' + Alfresco.util.encodeHTML(stateToDisplay.value) + '"><span class="state-bracket">[</span>' + Alfresco.util.encodeHTML(stateToDisplay.displayValue) + '<span class="state-bracket">]</span></span>';
								    }
								}
										
								desc += '</a>';
								// add title (if any) to displayname area
								var title = oRecord.getData("title");
								if (title && title !== displayName) {
									desc += '&nbsp;<span class="title">(' + $html(title) + ')</span>';
								}

								desc += '</span>';
								
								
								// Nutriscore
								if(oRecord.getData("itemData")!=null &&  oRecord.getData("itemData")["prop_bcpg_nutrientProfilingClass"]!=null
										&&  oRecord.getData("itemData")["prop_bcpg_nutrientProfilingClass"].value!=null){
									var nutriScore = oRecord.getData("itemData")["prop_bcpg_nutrientProfilingClass"].value;
									desc += '<div class="nutriscore"><span class="nutrient-class">'
							      	if (nutriScore != "" 
							      	   && (
							      			 nutriScore == "A"
							      	       || nutriScore == "B"
							      	       || nutriScore == "C"
							      	       || nutriScore == "D"
							      	       || nutriScore == "E")){
							      		 desc += '<span class="'+( nutriScore == "A"? 'selected ':'' )+'nutrient-class-a">A</span>';
								         desc += '<span class="'+( nutriScore == "B"? 'selected ':'' )+'nutrient-class-b">B</span>';
								         desc += '<span class="'+( nutriScore == "C"? 'selected ':'' )+'nutrient-class-c">C</span>';
								         desc += '<span class="'+( nutriScore == "D"? 'selected ':'' )+'nutrient-class-d">D</span>';
								         desc += '<span class="'+( nutriScore == "E"? 'selected ':'' )+'nutrient-class-e">E</span>';
							      	}
									desc += '</span></div>';
								} 
								

								// description (if any)
								var txt = oRecord.getData("description");
								if (txt) {
									desc += '<div class="details meta ">';
									
									if(txt.length>200){
										desc += $html(txt.substring(0,200).trim())+"...";
									}  else {
										desc += $html(txt);
									}
									desc +='</div>';
								}

								// detailed information, includes site etc. type
								// specific
								desc += '<div class="details">';
								var type = oRecord.getData("type");
								desc += me.buildTextForType(type);

								// link to the site and other meta-data details
								if (site) {
									desc += ' ' + me.msg("message.insite");
									desc += ' <a href="' + Alfresco.constants.URL_PAGECONTEXT + 'site/' + $html(site.shortName) + '/dashboard">'
											+ $html(site.title) + '</a>';
								}
								if (oRecord.getData("size") !== -1) {
									desc += ' ' + me.msg("message.ofsize");
									desc += ' <span class="meta">' + Alfresco.util.formatFileSize(oRecord.getData("size")) + '</span>';
								}
								if (oRecord.getData("modifiedBy")) {
									desc += ' ' + me.msg("message.modifiedby");
									desc += ' <a href="' + Alfresco.constants.URL_PAGECONTEXT + 'user/'
											+ encodeURI(oRecord.getData("modifiedByUser")) + '/profile">' + $html(YAHOO.lang.trim(oRecord.getData("modifiedBy")))
											+ '</a>';
								}
								desc += ' ' + me.msg("message.modifiedon") + '&nbsp;<span class="meta">'
										+ oRecord.getData("modifiedOn") + '</span>';
								desc += '</div>';

								// folder path (if any)
								var path = oRecord.getData("path");
								desc += me.buildPath(type, path, site);

								// tags (if any)
								var tags = oRecord.getData("tags");
								if (tags && tags.length !== 0) {
									var i, j;
									desc += '<div class="details"><span class="tags">' + me.msg("label.tags") + ': ';
									for (i = 0, j = tags.length; i < j; i++) {
										desc += '<span id="' + me.id + '-' + $html(tags[i]) + '" class="searchByTag"><a class="search-tag" href="#">'
												+ $html(tags[i]) + '</a> </span>';
									}
									desc += '</span></div>';
								}
								var itemType = oRecord.getData("itemType"), itemData = oRecord.getData("itemData");
								if (itemData != null) {
									for (key in itemData) {
										if(key != null && entityStateProps.indexOf(key) == -1 && effectivityProps.indexOf(key) == -1 && key !="prop_bcpg_nutrientProfilingClass"){
											
											var item = itemData[key];
											var propName = key + (item.type == 'subtype' ? "_added" : "");
	
											if (item.displayValue != null && item.displayValue.length > 0) {
												desc += '<div class="details">' + $html(item.label) + ': ';
												
													desc += '<span id="' + me.id + '|' + $html(propName) + '|' + $html(item.value) + '|' + $html(itemType)
															+ '" class="searchByProp" ><a class="search-prop" href="#">' + $html(item.displayValue)
															+ '</a></span>';
												desc += '</div>';
											} else if (item.length > 0) {
												for (jj in item) {
													if (jj == 0) {
														desc += '<div class="details">' + $html(item[jj].label) + ': ';
													} else {
														desc += ",&nbsp;";
													}
													desc += '<span id="' + me.id + '|' + $html(propName) + '|' + $html(item[jj].value) + '|'
															+ $html(itemType) + '" class="searchByProp" ><a class="search-prop" href="#">'
															+ $html(item[jj].displayValue) + '</a></span>';
	
												}
												desc += '</div>';
	
											}
										}
									}
								
								    for (var i = 0; i < effectivityProps.length; i++) {
								        var effectivityProp = effectivityProps[i];
								        var effectivityItem = itemData[effectivityProp];
								        if (effectivityItem != null && effectivityItem.value != null) {
											
								            desc += '<div class="details">' + $html(effectivityItem.label) + ': ';
											
											desc += '<span id="' + me.id + '|' + $html(effectivityProp) + '|' + $html(effectivityItem.value) + '|' + $html(itemType)
													+ '" class="searchByProp" ><a class="search-prop" href="#">' + $html(effectivityItem.displayValue)
													+ '</a></span>';
											desc += '</div>';
								        }
								    }
								}

								elCell.innerHTML = desc;
							};

							// DataTable column defintions
							var columnDefinitions = [ {
								key : "nodeRef",
								label : "",
								sortable : false,
								formatter : renderCellSelected,
								width : 16,
								className : "search-select-cell-adv"
							},

							{
								key : "image",
								label : me.msg("message.preview"),
								sortable : false,
								formatter : renderCellThumbnail,
								width : 100
							}, {
								key : "summary",
								label : me.msg("label.description"),
								sortable : false,
								formatter : renderCellDescription
							} ];

							// DataTable definition
							this.widgets.dataTable = new YAHOO.widget.DataTable(this.id + "-results", columnDefinitions, this.widgets.dataSource, {
								renderLoopSize : Alfresco.util.RENDERLOOPSIZE,
								initialLoad : false,
								MSG_LOADING : ""
							});

							// show initial message
							this._setDefaultDataTableErrors(this.widgets.dataTable);
							if (this.options.initialSearchTerm.length === 0 && this.options.initialSearchTag.length === 0) {
								this.widgets.dataTable.set("MSG_EMPTY", "");
							}

							// Override abstract function within DataTable to
							// set
							// custom error message
							this.widgets.dataTable.doBeforeLoadData = function Search_doBeforeLoadData(sRequest, oResponse, oPayload) {
								if (oResponse.error) {
									try {
										var response = YAHOO.lang.JSON.parse(oResponse.responseText);
										me.widgets.dataTable.set("MSG_ERROR", response.message);
									} catch (e) {
										me._setDefaultDataTableErrors(me.widgets.dataTable);
									}

								} else if (oResponse.results) {
									// Pagination
									me.resultsCount = oResponse.meta.fullListSize;
									me.currentPage = oResponse.meta.page;
									me.queryExecutionId = oResponse.meta.queryExecutionId;
									// On the OpenSearch index the next page is read after the last hit of this one;
									// the repository ignores the cursor when another page is asked
									me.pageCursor = oResponse.meta.pageCursor || null;
									if (oResponse.meta.facets) {
										me.renderFacets(oResponse.meta.facets);
									}
									// The index runs the search again for each page: tell it once, with the first one
									if (me.currentPage <= 1) {
										me.showSearchWarnings(oResponse.meta.warnings);
									}

									// clear the empty error message
									me.widgets.dataTable.set("MSG_EMPTY", "");

									// update the results count, update
									// hasMoreResults.
									// The repository stops at the cap, except for filtered searches that it runs unbounded
									me.hasMoreResults = (me.resultsCount >= me.options.maxSearchResults);
									if (me.hasMoreResults) {
										oResponse.results = oResponse.results.slice(0, me.options.maxSearchResults);
										me.resultsCount = me.options.maxSearchResults;
									}

									// display help text if no results were
									// found
									if (me.resultsCount === 0) {
										Dom.removeClass(me.id + "-help", "hidden");
									}
								}
								// Must return true to have the "Loading..."
								// message
								// replaced by the error message
								return true;
							};

							// Once rows are on screen the list may still not fill the window: check again
							me.widgets.dataTable.subscribe(RENDER_EVENT, me.onResultsRendered, me, true);
							me.widgets.dataTable.subscribe(ROWS_ADD_EVENT, me.onResultsRendered, me, true);

							// File checked handler
							me.widgets.dataTable.subscribe("checkboxClickEvent", function(e) {
								var id = e.target.value;
								me.selectedItems[id] = e.target.checked;
								Bubbling.fire("selectedItemsChanged");
							}, this, true);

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
						 * A saved search was picked: its criteria become the search, the page keeping in
						 * mind which one it was so that it can still be edited or deleted after the reload.
						 * 
						 * @method onSavedSearchPicked
						 */
						onSavedSearchPicked : function Search_onSavedSearchPicked(layer, args) {
							var filter = args[1];
							if (!filter || filter.filterId !== FORM_FILTER_ID || !filter.filterData) {
								return;
							}
							this._storeSavedSearch(this.currentSavedSearchNodeRef);
							this.refreshSearch({
								searchQuery : filter.filterData.replace(MULTILINGUAL_SEPARATOR, "|")
							});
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
						 * Listens to the clicks on the facet values.
						 * 
						 * @method setupFacets
						 */
						setupFacets : function Search_setupFacets() {
							Event.on(this.id + FACETS_SUFFIX, "click", this.onFacetClick, this, true);
						},

						/**
						 * Tells the user that the results are incomplete, for instance when a filter on a
						 * linked entity matched more entities than the repository looks for.
						 * 
						 * @method showSearchWarnings
						 * @param warnings {Array} code, fieldTitle, criteria and limit of each warning, may be undefined
						 */
						showSearchWarnings : function Search_showSearchWarnings(warnings) {
							if (!YAHOO.lang.isArray(warnings) || warnings.length === 0) {
								return;
							}
							var texts = [];
							for (var i = 0; i < warnings.length; i++) {
								texts.push(this.msg(SEARCH_WARNING_MSG_PREFIX + warnings[i].code, warnings[i].limit, warnings[i].fieldTitle,
										warnings[i].criteria));
							}
							Alfresco.util.PopupManager.displayMessage({
								text : texts.join(SEARCH_WARNING_SEPARATOR),
								displayTime : SEARCH_WARNING_DISPLAY_TIME
							});
						},

						/**
						 * Draws the facets of the search, the values already picked being marked.
						 * 
						 * @method renderFacets
						 * @param facets {Array} field, label and values (value, label, count) of each facet
						 */
						renderFacets : function Search_renderFacets(facets) {
							var criteria = this._getSearchCriteria(), html = "";
							for (var i = 0; i < facets.length; i++) {
								html += this._renderFacet(facets[i], criteria);
							}
							var container = Dom.get(this.id + FACETS_SUFFIX);
							container.innerHTML = html;
							if (html.length === 0) {
								Dom.addClass(container, HIDDEN_CLASS);
							} else {
								Dom.removeClass(container, HIDDEN_CLASS);
							}
						},

						_renderFacet : function Search__renderFacet(facet, criteria) {
							var html = '<div class="search-facet"><div class="search-facet-title">' + $html(this._getFacetTitle(facet)) + '</div><ul>',
									criterion = facet.criterion || "";
							for (var i = 0; i < facet.values.length; i++) {
								var value = facet.values[i], key = this._getFacetCriterionKey(facet.field, value.value, criterion);
								html += '<li><a href="#" class="' + FACET_LINK_CLASS + (criteria[key] === value.value ? " " + FACET_SELECTED_CLASS : "")
										+ '" data-field="' + $html(facet.field) + '" data-criterion="' + $html(criterion) + '" data-value="'
										+ $html(value.value) + '"><span class="search-facet-label">' + $html(value.label)
										+ '</span><span class="search-facet-count">' + value.count + '</span></a></li>';
							}
							return html + '</ul></div>';
						},

						/**
						 * The title of a facet: a Search Manager message key the repository does not know is
						 * looked up in the Share messages, the title sent by the repository being the fallback.
						 */
						_getFacetTitle : function Search__getFacetTitle(facet) {
							if (facet.labelKey) {
								var title = this.msg(facet.labelKey);
								if (title !== facet.labelKey) {
									return title;
								}
							}
							return facet.label;
						},

						/**
						 * A facet value is a criterion of the search: picking it narrows the results,
						 * picking it again lifts it.
						 * 
						 * @method onFacetClick
						 */
						onFacetClick : function Search_onFacetClick(e) {
							var link = Event.getTarget(e);
							while (link && !Dom.hasClass(link, FACET_LINK_CLASS)) {
								link = link.parentNode;
							}
							if (!link || !Dom.hasClass(link, FACET_LINK_CLASS)) {
								return;
							}
							Event.preventDefault(e);
							var criteria = this._getSearchCriteria(), value = link.getAttribute("data-value"),
									key = this._getFacetCriterionKey(link.getAttribute("data-field"), value, link.getAttribute("data-criterion"));
							if (criteria[key] === value) {
								delete criteria[key];
							} else {
								criteria[key] = value;
							}
							this.refreshSearch({
								searchQuery : YAHOO.lang.JSON.stringify(criteria)
							});
						},

						/**
						 * The criteria of the search, as the advanced search form writes them.
						 */
						_getSearchCriteria : function Search__getSearchCriteria() {
							try {
								return this.options.searchQuery.length !== 0 ? YAHOO.lang.JSON.parse(this.options.searchQuery) : {};
							} catch (e) {
								return {};
							}
						},

						/**
						 * The criterion a facet value becomes: the one the repository names (date or size range,
						 * mimetype), else a node of a hierarchy is matched by the hierarchy criterion, any other
						 * node by the "added" criterion of its property.
						 */
						_getFacetCriterionKey : function Search__getFacetCriterionKey(field, value, criterion) {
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
						 * Switches the results between a list and a grid of cards, the choice being kept per user.
						 * 
						 * @method setupViewToggle
						 */
						setupViewToggle : function Search_setupViewToggle() {
							this.applyView(this._getStoredView());
							Event.on(this.id + VIEW_TOGGLE_SUFFIX, "click", function(e) {
								var target = Event.getTarget(e), view = target.getAttribute(VIEW_ATTRIBUTE);
								if (view) {
									Event.preventDefault(e);
									this.applyView(view);
									this._storeView(view);
								}
							}, this, true);
						},

						applyView : function Search_applyView(view) {
							var links = Dom.get(this.id + VIEW_TOGGLE_SUFFIX).getElementsByTagName("a");
							this.currentView = view;
							this._toggleClass(this.id + RESULTS_SUFFIX, GRID_VIEW_CLASS, view === GRID_VIEW);
							this._toggleClass(this.id + RESULTS_SUFFIX, SHEET_VIEW_CLASS, view === SHEET_VIEW);
							this._toggleClass(this.id + SHEET_COLUMNS_SUFFIX, VISIBLE_CLASS, view === SHEET_VIEW);
							for (var i = 0; i < links.length; i++) {
								this._toggleClass(links[i], FACET_SELECTED_CLASS, links[i].getAttribute(VIEW_ATTRIBUTE) === view);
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
							Event.on(Dom.getElementsByClassName(COLUMNS_BUTTON_CLASS, "a", container)[0], "click", this.onColumnsButtonClick, this, true);
							Event.on(this.columnsMenu, "change", this.onColumnChoiceChange, this, true);
							Event.on(document, "click", function(e) {
								if (!Dom.isAncestor(container, Event.getTarget(e))) {
									Dom.addClass(this.columnsMenu, HIDDEN_CLASS);
								}
							}, this, true);
						},

						onColumnsButtonClick : function Search_onColumnsButtonClick(e) {
							Event.preventDefault(e);
							if (Dom.hasClass(this.columnsMenu, HIDDEN_CLASS)) {
								this.columnsMenu.innerHTML = this._renderColumnChoices();
								Dom.removeClass(this.columnsMenu, HIDDEN_CLASS);
							} else {
								Dom.addClass(this.columnsMenu, HIDDEN_CLASS);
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
							var data = (oRecord.getData("itemData") || {})[oColumn.getKey().substring(SHEET_COLUMN_PREFIX.length)];
							elCell.innerHTML = this._getSheetValues(data).join(VALUE_SEPARATOR);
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
							if (results && results.getBoundingClientRect().bottom - Dom.getViewportHeight() < SCROLL_THRESHOLD) {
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

							this.widgets.dataSource.sendRequest(this._buildSearchParams(this.searchRepository, this.searchAllSites, this.searchTerm,
									this.searchTag, this.searchSort), {
								success : this.onMoreResultsLoaded,
								failure : this.onMoreResultsFailure,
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
							var key = param.split("|")[0], value = param.split("|")[1];
							type = param.split("|")[2];

							this.refreshSearch({
								searchTag : "",
								searchTerm : this.searchTerm,
								searchQuery :"{\"" + key + "\":\"" + value + "\",\"datatype\":\"" + type + "\"}"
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
							var site = searchAllSites ? "" : this.options.siteId;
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

						_disableItems : function Search__disableItems() {
							// disables "All Sites" link
							var toggleLink = Dom.get(this.id + "-all-sites-link");
							if (toggleLink) {
								Event.removeListener(toggleLink, "click");
								toggleLink.style.color = "#aaa";
							}
							// disables "Repository" link
							toggleLink = Dom.get(this.id + "-repo-link");
							if (toggleLink) {
								Event.removeListener(toggleLink, "click");
								toggleLink.style.color = "#aaa";
							}
							// disables Site link
							toggleLink = Dom.get(this.id + "-site-link");
							if (toggleLink) {
								Event.removeListener(toggleLink, "click");
								toggleLink.style.color = "#aaa";
							}
							// // disables Search button
							// this.widgets.searchButton.set("disabled", true);
							//
							// // disables KeyListener (Enter)
							// if (this.widgets.enterListener)
							// {
							// this.widgets.enterListener.disable();
							// }
						},

						/**
						 * Enables Search button and links
						 * 
						 * @method _enableItems
						 */
						_enableItems : function Search__enableItems() {
							// enables "All Sites" link
							var toggleLink = Dom.get(this.id + "-all-sites-link");
							if (toggleLink) {
								Event.addListener(toggleLink, "click", this.onAllSiteSearch, this, true);
								toggleLink.style.color = "";
							}
							// enables "Repository" link
							toggleLink = Dom.get(this.id + "-repo-link");
							if (toggleLink) {
								Event.addListener(toggleLink, "click", this.onRepositorySearch, this, true);
								toggleLink.style.color = "";
							}
							// enables "Site" link
							toggleLink = Dom.get(this.id + "-site-link");
							if (toggleLink) {
								Event.addListener(toggleLink, "click", this.onSiteSearch, this, true);
								toggleLink.style.color = "";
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
						 * Selected Item Menu
						 */

						/**
						 * @method onSelectedItemsChanged React on
						 *         onSelectedItemsChanged event
						 */
						onSelectedItemsChanged : function() {

							if (this.allPages) {
								Dom.get(this.id + "-message").innerHTML = '<span class="info">'
										+ this.msg("message.edit.allPages", this.totalRecords) + '</span>';
								Dom.removeClass(this.id + "-message", "hidden");
							} else {
								Dom.addClass(this.id + "-message", "hidden");
							}

							var items = this.getSelectedItems(), item, userAccess = {}, itemAccess, menuItems = this.widgets.selectedItems.getMenu()
									.getItems(), menuItem, actionPermissions, disabled, i, ii, disabledForAllPages;

							// Check each item for user permissions
							for (i = 0, ii = items.length; i < ii; i++) {
								item = items[i];
								
								if(!item.jsNode.isContainer){
									item.permissions.userAccess.content = true;
								}

								// Required user access level - logical AND of
								// each
								// item's permissions
								itemAccess = item.permissions.userAccess;
								for ( var index in itemAccess) {
									if (itemAccess.hasOwnProperty(index)) {
										userAccess[index] = (userAccess[index] === undefined ? itemAccess[index] : userAccess[index]
												&& itemAccess[index]);
									}
								}
							}

							// Now go through the menu items, setting the
							// disabled flag
							// appropriately
							for ( var index in menuItems) {
								if (menuItems.hasOwnProperty(index)) {
									// Defaulting to enabled
									menuItem = menuItems[index];
									disabled = false;
									disabledForAllPages = true;

									if (menuItem.element.firstChild) {
										// Check permissions required - stored
										// in "rel"
										// attribute in the DOM
										if (menuItem.element.firstChild.rel && menuItem.element.firstChild.rel !== "") {
											// Comma-separated indicates and
											// "AND" match
											actionPermissions = menuItem.element.firstChild.rel.split(",");
											for (i = 0, ii = actionPermissions.length; i < ii; i++) {
												// Disable if the user doesn't
												// have ALL the
												// permissions
												if (actionPermissions[i] != "allPages") {
													if ((!userAccess[actionPermissions[i]])) {
														disabled = true;
														break;
													}
												} else {
													disabledForAllPages = false;
												}
											}
										}

										if (this.allPages && (this.queryExecutionId == null || disabledForAllPages)) {
											disabled = true;
										}

										menuItem.cfg.setProperty("disabled", disabled);
									}
								}
							}
							this.widgets.selectedItems.set("disabled", (items.length === 0));
							beCPG.util.updateCompareMenuItem(this.widgets.selectedItems.getMenu(), this.allPages ? 0 : this._getSelectedProductNodeRefs().length);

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
						 * Selected Items button click handler
						 * 
						 * @method onSelectedItems
						 * @param sType
						 *            {string} Event type, e.g. "click"
						 * @param aArgs
						 *            {array} Arguments array, [0] = DomEvent,
						 *            [1] = EventTarget
						 * @param p_obj
						 *            {object} Object passed back from subscribe
						 *            method
						 */
						onSelectedItems : function Search_onSelectedItems(sType, aArgs, p_obj) {
							var domEvent = aArgs[0], eventTarget = aArgs[1];

							// Check mandatory docList module is present

							// Get the function related to the clicked item
							var fn = Alfresco.util.findEventClass(eventTarget);
							if (fn && (typeof this[fn] == "function")) {
								this[fn].call(this, this.getSelectedItems());
							}

							Event.preventDefault(domEvent);
						},

						/**
						 * Multi-item select button click handler
						 * 
						 * @method onItemSelect
						 * @param sType
						 *            {string} Event type, e.g. "click"
						 * @param aArgs
						 *            {array} Arguments array, [0] = DomEvent,
						 *            [1] = EventTarget
						 * @param p_obj
						 *            {object} Object passed back from subscribe
						 *            method
						 */
						onItemSelect : function Search_onItemSelect(sType, aArgs, p_obj) {
							
							var domEvent = aArgs[0], eventTarget = aArgs[1];

							// Select based upon the className of the clicked
							// item

							this.selectItems(Alfresco.util.findEventClass(eventTarget));
							Event.preventDefault(domEvent);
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

})();
