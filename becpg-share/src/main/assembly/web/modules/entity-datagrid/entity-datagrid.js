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
/**
 * Entity Data Lists: EntityDataGrid component.
 * 
 * @namespace beCPG
 * @class beCPG.component.EntityDataGrid
 */
(function() {

    /**
     * YUI Library aliases
     */
    var Dom = YAHOO.util.Dom, Event = YAHOO.util.Event, Bubbling = YAHOO.Bubbling;

    /**
     * Alfresco Slingshot aliases
     */
    var $html = Alfresco.util.encodeHTML, $links = Alfresco.util.activateLinks;

    /**
     * Prefix of the permissions a single selected row is enough to grant, the action
     * silently skipping the rows that do not carry them.
     */
    var ANY_ROW_PERMISSION_PREFIX = "any:";

    /**
     * Item type of the total row some lists (e.g. the ingredient list) get from the
     * repository, computed over the rows of the page.
     */
    var COMPUTED_TOTAL_ITEM_TYPE = "total";

    /**
     * Toolbar holding the Excel mode switch: without it on the page the mode stays off
     */
    var EXCEL_MODE_TOOLBAR = "beCPG.component.EntityDataListToolbar";

    var EXCEL_MODE_CLASS = "excel-mode", TOTAL_ROW_CLASS = "datagrid-total-row";

    /**
     * Column choices: saved per item type under the entity type carrying the list, read back by
     * the column definitions (ColumnPrefsResolver) with a fallback on the choices of the item type
     */
    var COLUMN_PREFS_ROOT = "fr.becpg.formulation.dashlet.custom.datagrid-prefs",
        COLUMN_PREFS_ENTITY_TYPE_SEGMENT = "entityType",
        COLUMN_PREFS_ENTITY_TYPE_PATTERN = /^[A-Za-z0-9]+:[A-Za-z0-9_-]+$/;

    /**
     * Excel mode: the columns come with their form control, which tells how a cell is edited, and
     * with their default value, which a blank row starts with
     */
    var EXCEL_MODE_COLUMNS_PARAM = "&withControls=true&withDefaults=true";

    /**
     * Excel mode: class of the one cell the keyboard acts on, and the keys opening its editor
     * when it is closed
     */
    var ACTIVE_CELL_CLASS = "excel-active-cell", STICKY_CELL_CLASS = "sticky", STICKY_OFFSET_PROPERTY = "--datagrid-sticky-offset", KEY_TAB = 9, KEY_ENTER = 13, KEY_F2 = 113,
        KEY_DOWN_EVENT = "keydown", EDITOR_BLUR_EVENT = "editorBlurEvent", TABLE_BLUR_EVENT = "tableBlurEvent";

    var CellNavigation = beCPG.module.EntityDataGridCellNavigation;

    /**
     * Names shared with the cell editors, which save through the same form service
     */
    var GridConstants = beCPG.module.EntityDataGridConstants, NODE_REF_FIELD = GridConstants.NODE_REF_FIELD,
        ITEM_TYPE_FIELD = "itemType", CHECKBOX_ID_PREFIX = "checkbox-", ROW_ADD_EVENT = "rowAddEvent", RESIZE_EVENT = "resize", SCROLL_EVENT = "scroll";

    /**
     * Excel mode: number of blank rows added each time the user scrolls down to the last one, the
     * most the grid ever holds, the fewest kept under a list that already fills the grid, and the
     * height a blank row is counted for before one is drawn (a little more than it takes, so that
     * the rows that fit never make the grid scroll)
     */
    var BLANK_ROW_COUNT = 20, MAX_BLANK_ROWS = 500, MIN_BLANK_ROWS = 3, BLANK_ROW_HEIGHT = 40;

    /**
     * Record fields of a blank row: the flag telling it has no node yet, and the item being
     * created from it while its first value is saved
     */
    var BLANK_ROW_FLAG = "blankRow", BLANK_ROW_CREATION = "blankRowCreation";

    /**
     * Record field of a blank row holding the values typed so far, keyed by form field name,
     * until every mandatory column has one and the row can become an item
     */
    var BLANK_ROW_PENDING = "blankRowPending", ITEM_DATA_FIELD = "itemData", PROPERTY_TYPE = "property", LIST_CONSTRAINT = "LIST",
        LIST_LABEL_SEPARATOR = "|";

    var BLANK_ROW_CLASS = "datagrid-blank-row", BLANK_ROW_SAVING_CLASS = "datagrid-blank-row-saving",
        BLANK_ROW_PENDING_CLASS = "datagrid-blank-row-pending";

    /**
     * Class of the "Add" button shown in the message of an empty list the user can add rows to
     */
    var EMPTY_ADD_BUTTON_CLASS = "datagrid-empty-add", BODY_SUFFIX = "-body", GRID_SUFFIX = "-grid";

    /**
     * Class of the selection cell of a row the user can drag to reorder, and class of the card of a
     * list that shows such rows, so that a theme can line the header up with the drag handles
     */
    var SORT_HANDLE_CLASS = "datagrid-sort-handle", SORTABLE_GRID_CLASS = "datagrid-sortable";

    /**
     * Class of the header of an icon column whose renderer fixes its width (showAfterRenderSize), so
     * that a theme does not widen it to the size of a labelled column
     */
    var ICON_COLUMN_CLASS = "bcpg-col-icon";

    /**
     * Class of the header and cells of numeric property columns, so that a theme can align them
     * consistently, and the numeric data types it applies to (with or without the "d:" prefix)
     */
    var NUMBER_COLUMN_CLASS = "bcpg-col-number", NUMBER_DATA_TYPES = ["int", "long", "float", "double"],
        DATA_TYPE_PREFIX = "d:";

    /**
     * Distance to the bottom of the grid, in pixels, under which more blank rows are added,
     * and the gap left between the grid and the bottom of the window in Excel mode
     */
    var SCROLL_END_MARGIN = 60, VIEWPORT_BOTTOM_MARGIN = 16;

    /**
     * Class of the card of a view holding a grid, which sets the height of that grid
     */
    var DASHLET_CLASS = "dashlet";

    /**
     * Form service calls creating a list item and updating it, the ones the create and edit dialogs submit to
     */
    var TYPE_FORM_URL = "api/type/{itemType}/formprocessor", NODE_FORM_URL = GridConstants.NODE_FORM_URL,
        DESTINATION_FIELD = "alf_destination", ADDED_SUFFIX = GridConstants.ADDED_SUFFIX, ASSOCIATION_TYPE = GridConstants.ASSOCIATION_TYPE;

    /**
     * Create dialog of the grid and the parts of its form a value is written to
     */
    var CREATE_DIALOG_SUFFIX = "-editDetails", FORM_SUFFIX = "-form", FIELD_SEPARATOR = "_",
        ASSOCIATION_PICKER_SUFFIX = "-cntrl-added", PROPERTY_PICKER_SUFFIX = "-added", PICKER_REFRESH_EVENT = "refreshContent";

    var ROW_NEEDS_FORM_MSG = "message.excel-mode.row-needs-form", SAVE_FAILURE_MSG = GridConstants.SAVE_FAILURE_MSG;

    /**
     * Accessible names of the row checkboxes and of the selection menu of the first column
     */
    var SELECT_ROW_MSG = "label.select-row", SELECT_MENU_MSG = "menu.select";

    /**
     * Counter of the rows of the list, shown in its bar since the rows load on scroll without paginator
     */
    var ROW_COUNT_SUFFIX = "-rowCount", ROW_COUNT_ONE_MSG = "label.row-count.one", ROW_COUNT_MSG = "label.row-count",
        ROW_COUNT_PARTIAL_MSG = "label.row-count.partial", HIDDEN_CLASS = "hidden";

    /**
     * Delay after which the values kept for a create dialog are dropped: its form did not load
     */
    var CREATE_DIALOG_PREFILL_TIMEOUT = 10000;

    /**
     * Warnings of the repository about incomplete results, one message per warning code
     */
    var SEARCH_WARNING_MSG_PREFIX = "message.search-warning.", SEARCH_WARNING_SEPARATOR = " ", SEARCH_WARNING_DISPLAY_TIME = 8;

    var toggleClass = function(el, className, enabled) {
        Dom[enabled ? "addClass" : "removeClass"](el, className);
    };

    var hasEntries = function(object) {
        for (var key in object) {
            if (object.hasOwnProperty(key)) {
                return true;
            }
        }
        return false;
    };

    /**
     * Rows a grid loads first when nothing else is configured, the largest first load that can be
     * configured, and the most rows one scroll to the end of the list adds to the loaded ones
     */
    var DEFAULT_PAGE_SIZE = 50, MAX_PAGE_SIZE = 500, MAX_LOADED_ROWS_STEP = 1000;

    /**
     * Column widths dragged by the user: browser storage key prefix, DataTable event, smallest
     * width taken back from the storage, and starting width of the characteristic column
     */
    var COLUMN_WIDTHS_STORAGE_PREFIX = "fr.becpg.entityDataGrid.columnWidths.", COLUMN_RESIZE_EVENT = "columnResizeEvent",
        MIN_COLUMN_WIDTH = 20, CHARACT_COLUMN_WIDTH = 220, ASSOCIATION_KEY_PREFIX = "assoc_";

    /**
     * Cache buster of the column configuration, kept in the browser: posting it to the repository
     * preferences cost one write per grid of the page on every formulation or export (#37683)
     */
    var COLUMN_CACHE_TIMESTAMP_PREF = "fr.becpg.column.cache.timeStamp";

    /**
     * Characteristic column fitted to its longest name while the user has not dragged it: narrowest
     * and widest width, share of the grid it may take at most, cell padding added to the name width,
     * the change under which the column is left as it is, and the rows measured at most so that a
     * long list loaded by scrolling is not walked in full on every render
     */
    var PIVOT_MIN_WIDTH = 150, PIVOT_MAX_WIDTH = 350, PIVOT_MAX_GRID_SHARE = 0.25, PIVOT_CELL_PADDING = 8,
        PIVOT_WIDTH_TOLERANCE = 2, PIVOT_MEASURED_ROWS = 300, LABEL_CLASS = "mtl-label", LABEL_TAG = "div";

    /**
     * Frozen characteristic column: DataTable event telling the mouse entered a cell, attribute
     * giving its cut name in full, and tag of the links a click follows without editing the cell
     */
    var CELL_MOUSEOVER_EVENT = "cellMouseoverEvent", TITLE_ATTRIBUTE = "title", LINK_TAG = "a";

    /**
     * Each scroll to the end of the list loads that many times the rows already shown, so that a few
     * large requests are made rather than many small ones
     */
    var LOADED_ROWS_GROWTH = 2;

    /**
     * Gives the number of rows to ask for once the end of the loaded rows is reached: the loaded
     * rows are doubled, by MAX_LOADED_ROWS_STEP rows at most, so that a long list is loaded to its
     * last row without asking for thousands of rows more than the scroll calls for.
     *
     * @param loadedRows {number} the rows asked for so far
     * @return {number} the rows to ask for next
     */
    var nextLoadedRows = function(loadedRows) {
        return Math.min(loadedRows * LOADED_ROWS_GROWTH, loadedRows + MAX_LOADED_ROWS_STEP);
    };

    /**
     * Gives the size of the page holding the rows that follow the loaded ones. The server pages a
     * list by page number and page size, so the size divides the loaded rows: the loaded rows are
     * halved down to MAX_LOADED_ROWS_STEP, which keeps them a whole number of pages.
     *
     * @param loadedRows {number} the rows loaded so far, all of them asked for in one first page
     * @return {number} the size of the next page, a divisor of the loaded rows
     */
    var nextPageSize = function(loadedRows) {
        var pageSize = loadedRows;
        while (pageSize > MAX_LOADED_ROWS_STEP && pageSize % LOADED_ROWS_GROWTH === 0) {
            pageSize = pageSize / LOADED_ROWS_GROWTH;
        }
        return pageSize;
    };

    /**
     * Key of the instance wide page size among the configured page sizes, the other keys being list names
     */
    var GLOBAL_PAGE_SIZE_KEY = "";

    /**
     * Reads a page size coming from the configuration or from the browser storage.
     *
     * @param value {string|number} the raw page size
     * @return {number|null} the page size, null when it is missing or out of bounds
     */
    var toPageSize = function(value) {
        var pageSize = parseInt(value, 10);
        return (isNaN(pageSize) || pageSize < 1 || pageSize > MAX_PAGE_SIZE) ? null : pageSize;
    };

    /**
     * Entity DataGrid constructor.
     * 
     * @param htmlId
     *            {String} The HTML id of the parent element
     * @return {beCPG.component.EntityDataGrid} The new EntityDataGrid instance
     * @constructor
     */
    beCPG.module.EntityDataGrid = function(htmlId, scopeable) {

        beCPG.module.EntityDataGrid.superclass.constructor.call(this, "beCPG.module.EntityDataGrid", htmlId, [
            "button", "container", "datasource", "datatable", "paginator", "animation", "history"]);

        //Fix message popup #17918
        Alfresco.util.PopupManager.zIndex = 2000;

        // Initialise prototype properties
        this.rendererHelper = beCPG.module.EntityDataRendererHelper;
        this.datalistMeta = {};
        this.datalistColumns = {};
        this.dataRequestFields = [];
        this.dataResponseFields = [];
        this.currentPage = 1;
        this.showingMoreActions = false;
        this.currentFilter =
        {
            filterId: "all",
            filterData: ""
        };
        this.selectedItems = {};
        this.afterDataGridUpdate = [];
        this.extraAfterDataGridUpdate = [];

        this.scopeId = "";
        if (scopeable) {
            this.scopeId = htmlId;
        }

        this.services.preferences = new Alfresco.service.Preferences();
        this.services.localPreferences = new beCPG.service.LocalPreferences();

        /**
         * Decoupled event listeners
         */

        // Data Lists components events
        Bubbling.on("activeDataListChanged", this.onActiveDataListChanged, this);
        Bubbling.on("dataListDetailsUpdated", this.onDataListDetailsUpdated, this);
        Bubbling.on("refreshDataGrids", this.onDataGridRefresh, this);
        Bubbling.on("versionChangeFilter", this.onChangeFilter, this);
        Bubbling.on("changeSelectedColumns", this.onChangeSelectedColumns, this);
        Bubbling.on("excelModeChanged", this.onExcelModeChanged, this);
        Bubbling.on("afterFormRuntimeInit", this.onCreateFormReady, this);

        Bubbling.on(this.scopeId + "columnRenamed", this.onColumnRenamed, this);


        // Local Events
        Bubbling.on(this.scopeId + "scopedActiveDataListChanged", this.onActiveDataListChanged, this);
        Bubbling.on(this.scopeId + "userAccess", this.onUserAccess, this);
        Bubbling.on(this.scopeId + "filterChanged", this.onFilterChanged, this);
        Bubbling.on(this.scopeId + "changeFilter", this.onChangeFilter, this);

        Bubbling.on(this.scopeId + "dataItemCreated", this.onDataItemCreated, this);
        Bubbling.on(this.scopeId + "dataItemUpdated", this.onDataItemUpdated, this);
        Bubbling.on(this.scopeId + "dataItemsDeleted", this.onDataItemsDeleted, this);
        Bubbling.on(this.scopeId + "dataItemsDuplicated", this.onDataGridRefresh, this);
        Bubbling.on(this.scopeId + "refreshDataGrid", this.onDataGridRefresh, this);
        Bubbling.on(this.scopeId + "selectedItemsChanged", this.onSelectedItemsChanged, this);

        // Form filter
        Bubbling.on("beforeFormRuntimeInit", this.onBeforeFormRuntimeInit, this);

        /* Deferred list population until DOM ready */
        this.deferredListPopulation = new Alfresco.util.Deferred(["onReady", "onActiveDataListChanged"],
            {
                fn: this.populateDataGrid,
                scope: this
            });

        return this;
    };

    /**
     * Extend from Alfresco.component.Base
     */
    YAHOO.extend(beCPG.module.EntityDataGrid, Alfresco.component.Base);

    /**
     * Augment prototype with Common Actions module
     */
    YAHOO.lang.augmentProto(beCPG.module.EntityDataGrid, beCPG.module.EntityDataGridActions);

    /**
     * Augment prototype with main class implementation, ensuring overwrite is
     * enabled
     */
    YAHOO.lang
        .augmentObject(
            beCPG.module.EntityDataGrid.prototype,
            {
                /**
                 * Object container for initialization options
                 * 
                 * @property options
                 * @type object
                 */
                options:
                {
                    /**
                     * Current siteId.
                     * 
                     * @property siteId
                     * @type string
                     * @default ""
                     */
                    siteId: "",

                    /**
                     * Flag indicating whether pagination is available
                     * or not.
                     * 
                     * @property usePagination
                     * @type boolean
                     * @default false
                     */
                    usePagination: false,

                    /**
                     * Display bottom pagination
                     */

                    displayBottomPagination: true,

                    /**
                     * Display top pagination
                     */

                    displayTopPagination: true,

                    /**
                     * Flag indicating whether filter is available or
                     * not.
                     * 
                     * @property useFilter
                     * @type boolean
                     * @default false
                     */
                    useFilter: false,

                    /**
                     * Instruction show to resolve filter id & data to
                     * url parameters
                     * 
                     * @property filterParameters
                     * @type Array
                     * @default []
                     */
                    filterParameters: [],
                    /**
                     * Can column be sorted
                     */
                    sortable: false,
                    /**
                     * 
                     */
                    localSort: false,
                    /**
                     * Sort Url
                     */
                    sortUrl: null,

                    /**
                     * Initial page to show on load (otherwise taken
                     * from URL hash).
                     * 
                     * @property initialPage
                     * @type int
                     */
                    initialPage: 1,

                    /**
                     * Number of items per page
                     * 
                     * @property pageSize
                     * @type int
                     */
                    pageSize: 50,

                    /**
                     * Initial filter to show on load.
                     * 
                     * @property initialFilter
                     * @type object
                     */
                    initialFilter: {},

                    /**
                     * Delay time value for "More Actions" popup, in
                     * milliseconds
                     * 
                     * @property actionsPopupTimeout
                     * @type int
                     * @default 500
                     */
                    actionsPopupTimeout: 500,

                    /**
                     * Delay before showing "loading" message for slow
                     * data requests
                     * 
                     * @property loadingMessageDelay
                     * @type int
                     * @default 1000
                     */
                    loadingMessageDelay: 1000,

                    /**
                     * How many actions to display before the "More..."
                     * container
                     * 
                     * @property splitActionsAt
                     * @type int
                     * @default 3
                     */
                    splitActionsAt: 1,

                    /**
                     * Current entityNodeRef.
                     * 
                     * @property entityNodeRef
                     * @type string
                     * @default ""
                     */
                    entityNodeRef: "",

                    /**
                     * Type of the entity holding the list, for a datagrid shown outside of the
                     * entity page, where no entity is published to it (wizard steps).
                     * 
                     * @property entityType
                     * @type string
                     * @default ""
                     */
                    entityType: "",

                    /**
                     * Allow to provide extraParams to backend
                     */
                    extraParams: null,

                    /**
                     * Current list.
                     * 
                     * @property list
                     * @type string
                     * @default ""
                     */
                    list: "",

                    /**
                     * Data Url
                     */
                    dataUrl: Alfresco.constants.PROXY_URI + "slingshot/datalists/data/node/",

                    /**
                     * Item Data Url
                     */
                    itemUrl: Alfresco.constants.PROXY_URI + "slingshot/datalists/item/node/",

                    /**
                     * Column Info Url
                     */

                    columnsUrl: Alfresco.constants.URL_SERVICECONTEXT + "module/entity-datagrid/config/columns",

                    /**
                     * Save field Url
                     */
                    saveFieldUrl: null,

                    /** Override Params * */

                    /**
                     * Item type : Force item Type let it null for
                     * default
                     */
                    itemType: null,

                    /**
                     * Specify a column to groupBy
                     */
                    groupBy: null,

                    /**
                     * Specify a sort plugin
                     */
                    sortId: null,

                    /**
                     * Specify a group formater
                     */
                    groupFormater: null,
                    /**
                     * Specify hidden columns
                     */
                    hiddenColumns: [],
                    /**
                     * Specify hidden only columns
                     */
                    hiddenOnlyColumns: [],

                    /**
                     * Extra data Params
                     */
                    extraDataParams: "&repo=true",

                    /**
                     * Form width when creating/editing
                     */
                    formWidth: "34em",

                    /**
                     * Should register history event
                     */
                    initHistoryManager: true,

                    /**
                     * Should use historyManager
                     */
                    useHistoryManager: true,
                    /**
                     * Load data when ready
                     */
                    forceLoad: false,

                    /**
                     * Excel mode: keeps blank rows under the rows of the list. Off for the side
                     * grids of a view (formulation, labeling), the main grid holds them.
                     *
                     * @property showBlankRows
                     * @type boolean
                     * @default true
                     */
                    showBlankRows: true,

                    /**
                     * Use post method
                     */
                    postMethod: true,

                    /**
                     * columnForm id
                     */
                    columnFormId: null,

                    /**
                     * Scope of the column preferences: pages showing the same item type with another form
                     * (e.g. the project list and the product repository) use their own scope, so that a
                     * column choice made on one page does not hide columns on the other
                     */
                    columnPrefsScope: null,

                    /**
                     * filter formId
                     */
                    filterFormId: "filter",


                    /**
                     * Allow to customize column
                     */
                    configurableColumns: true,

                    /**
                     * Set by a view whose extra drawing after an update skips the blank rows of the Excel mode
                     */
                    blankRowsWithExtraUpdates: false,

                    readOnly: false
                },

                /**
                 * Current page being browsed.
                 * 
                 * @property currentPage
                 * @type int
                 * @default 1
                 */
                currentPage: null,

                /**
                 * current Page Size
                 */
                pageSize: null,

                /**
                 * Current sort
                 */
                currentSort: null,

                /**
                 * Current sort dir
                 */
                currentSortDir: null,

                /**
                 * Used to speedUp path pagination
                 */
                queryExecutionId: null,

                /**
                 * Incremented every time the active data list changes. Columns and data requests
                 * carry the token they were fired with, so a response that arrives after the user
                 * switched to another list is dropped instead of overwriting the displayed list.
                 *
                 * @property activeListToken
                 * @type number
                 */
                activeListToken: 0,

                /**
                 * Incremented by every refresh of the total row computed by the repository.
                 * Only the response of the latest refresh is displayed, so that a late
                 * response cannot put back the values of an earlier save.
                 *
                 * @property computedTotalRefreshToken
                 * @type number
                 */
                computedTotalRefreshToken: 0,

                /**
                 * True while the latest refresh of the total row has not answered yet: any
                 * cell saved meanwhile requests a new refresh, whatever its field, since the
                 * pending response may have been read before that save.
                 *
                 * @property computedTotalRefreshPending
                 * @type boolean
                 */
                computedTotalRefreshPending: false,


                /**
                 * Current filter to filter document list.
                 * 
                 * @property currentFilter
                 * @type object
                 */
                currentFilter: null,

                /**
                 * Object literal of selected states for visible items
                 * (indexed by nodeRef).
                 * 
                 * @property selectedItems
                 * @type object
                 */
                selectedItems: null,


                /**
                 * Is all page selected
                 * (indexed by nodeRef).
                 * 
                 * @property allPages
                 * @type boolean
                 */
                allPages: false,

                /**
                 * Current actions menu being shown
                 * 
                 * @property currentActionsMenu
                 * @type object
                 * @default null
                 */
                currentActionsMenu: null,

                /**
                 * Whether "More Actions" pop-up is currently visible.
                 * 
                 * @property showingMoreActions
                 * @type boolean
                 * @default false
                 */
                showingMoreActions: null,

                /**
                 * Deferred actions menu element when showing "More
                 * Actions" pop-up.
                 * 
                 * @property deferredActionsMenu
                 * @type object
                 * @default null
                 */
                deferredActionsMenu: null,

                /**
                 * Show thumbnails
                 */
                showThumbnails: false,

                /**
                 * Deferred function calls for after a data grid update
                 * 
                 * @property afterDataGridUpdate
                 * @type array
                 */
                afterDataGridUpdate: null,

                /**
                 * Deferred function calls for after a data grid update
                 * and not deleted after
                 * 
                 * @property extraAfterDataGridUpdate
                 * @type array
                 */

                extraAfterDataGridUpdate: null,

                /**
                 * Data List metadata retrieved from the Repository
                 * 
                 * @param datalistMeta
                 * @type Object
                 */
                datalistMeta: null,
                /**
                 * Entity informations
                 */
                entity: null,

                /**
                 * Data List columns from Form configuration
                 * 
                 * @param datalistColumns
                 * @type Object
                 */
                datalistColumns: null,

                /**
                 * Fields sent in the data request
                 * 
                 * @param dataRequestFields
                 * @type Object
                 */
                dataRequestFields: null,

                /**
                 * Fields returned from the data request
                 * 
                 * @param dataResponseFields
                 * @type Object
                 */
                dataResponseFields: null,

                /**
                 * Registered metadata renderer helper
                 * 
                 * @property rendererHelper
                 * @type object
                 */
                rendererHelper: null,

                /**
                 * Scope Id
                 * 
                 * @property scopeId
                 * @type string
                 */
                scopeId: "",

                /**
                 * The form filters runTime
                 */
                formsFilterRuntime: null,

                /**
                 * DataTable Cell Renderers
                 */

                /**
                 * Returns selector custom datacell formatter
                 * 
                 * @method fnRenderCellSelected
                 */
                fnRenderCellSelected: function EntityDataGrid_fnRenderCellSelected() {
                    var scope = this;

                    /**
                     * Selector custom datacell formatter
                     * 
                     * @method renderCellSelected
                     * @param elCell
                     *            {object}
                     * @param oRecord
                     *            {object}
                     * @param oColumn
                     *            {object}
                     * @param oData
                     *            {object|string}
                     */
                    return function EntityDataGrid_renderCellSelected(elCell, oRecord, oColumn, oData) {
                        Dom.setStyle(elCell, "width", oColumn.width + "px");
                        Dom.setStyle(elCell.parentNode, "width", oColumn.width + "px");

                        var userAccess = oRecord.getData("permissions").userAccess;
                        if (scope.options.sortable) {

                            if (userAccess.sort) {
                                YAHOO.util.Dom.addClass(elCell.parentNode, SORT_HANDLE_CLASS);
                            }
                        }
                        if (userAccess.select === undefined || userAccess.select === null || userAccess.select) {
                            elCell.innerHTML = '<input class="dt-check" id="' + CHECKBOX_ID_PREFIX + oRecord.getId() + '" type="checkbox" name="fileChecked" value="' + oData + '"'
                                + ' aria-label="' + $html(scope.msg(SELECT_ROW_MSG, scope._getRowLabel(oRecord))) + '"' + (scope.selectedItems[oData] ? ' checked="checked">'
                                : '>') +
                                '<label class="dt-check" for="' + CHECKBOX_ID_PREFIX + oRecord.getId() + '"></label>';
                        }
                    };
                },

                /**
                 * Name of a row for assistive technologies: the text of the first column holding a value
                 * other than a number (a level or a quantity names no row), else of the first column
                 * holding any value, else the position of the row.
                 *
                 * @method _getRowLabel
                 * @param oRecord {YAHOO.widget.Record} the row
                 * @return {string} the plain text naming the row
                 */
                _getRowLabel: function EntityDataGrid__getRowLabel(oRecord) {
                    var itemData = oRecord.getData("itemData") || {};
                    var label = this._findFieldText(itemData, false);
                    if (label === "") {
                        label = this._findFieldText(itemData, true);
                    }
                    return label !== "" ? label : String(this.widgets.dataTable.getRecordIndex(oRecord) + 1);
                },

                /**
                 * Display value of the first column of a row holding one, the first value of a
                 * multi-valued column.
                 *
                 * @method _findFieldText
                 * @param itemData {object} the fields of the row
                 * @param acceptNumbers {boolean} true to take a numeric value too
                 * @return {string} the display value, empty when no column holds one
                 */
                _findFieldText: function EntityDataGrid__findFieldText(itemData, acceptNumbers) {
                    for (var i = 0, ii = this.dataResponseFields.length; i < ii; i++) {
                        var field = itemData[this.dataResponseFields[i]], value = YAHOO.lang.isArray(field) ? field[0] : field;
                        if (value != null && value.displayValue != null && value.displayValue !== ""
                            && (acceptNumbers || typeof value.value !== "number")) {
                            return String(value.displayValue);
                        }
                    }
                    return "";
                },

                fnRenderCellThumbnail: function EntityDataGrid_fnRenderCellThumbnail() {

                    /**
                     * Selector custom datacell formatter
                     * 
                     * @method renderCellSelected
                     * @param elCell
                     *            {object}
                     * @param oRecord
                     *            {object}
                     * @param oColumn
                     *            {object}
                     * @param oData
                     *            {object|string}
                     */
                    return function EntityDataGrid_function_renderCellThumbnail(elCell, oRecord, oColumn, oData) {
                        var columnWidth = 100, record = oRecord.getData(), desc = "";

                        record.jsNode = {};
                        record.jsNode.type = record.nodeType;

                        var thumbName = record.itemData["prop_cm_name"].value, extn = thumbName
                            .substring(thumbName.lastIndexOf("."));

                        desc = '<span class="thumbnail"><img src="' + beCPG.util.thumbnailURL(record.nodeRef, record.modifiedTime || record.modifiedOn)
                            + '" alt="' + extn + '" title="' + $html(thumbName) + '" /></span>';

                        oColumn.width = columnWidth;

                        Dom.setStyle(elCell, "width", oColumn.width + "px");
                        Dom.setStyle(elCell.parentNode, "width", oColumn.width + "px");

                        elCell.innerHTML = desc;
                    };
                },

                fnRenderCellSelectedHeader: function EntityDataGrid_fnRenderCellSelectedHeader() {

                    this.timeStampId = (new Date()).getTime();

                    var ret = "";
                    ret += "<div id=\"" + this.id + "-" + this.timeStampId + "itemSelect-div\" class=\"item-select hidden\">";
                    ret += "<button id=\"" + this.id + "-" + this.timeStampId + "itemSelect-button\" name=\"datagrid-itemSelect-button\">&nbsp;</button>";
                    ret += "<div id=\"" + this.id + "-" + this.timeStampId + "itemSelect-menu\" class=\"yuimenu\">";
                    ret += "   <div class=\"bd\">";
                    ret += "      <ul>";
                    ret += "         <li><a href=\"#\"><span class=\"selectAll\">" + this.msg("menu.select.all") + "</span></a></li>";
                    ret += "         <li><a href=\"#\"><span class=\"selectInvert\">" + this.msg("menu.select.invert") + "</span></a></li>";
                    ret += "         <li><a href=\"#\"><span class=\"selectNone\">" + this.msg("menu.select.none") + "</span></a></li>";
                    ret += "         <li><a href=\"#\"><span class=\"selectAllPages\">" + this.msg("menu.select.allPages") + "</span></a></li>";
                    ret += "      </ul>";
                    ret += "   </div>";
                    ret += " </div>";
                    ret += " </div>";

                    return ret;
                },

                fnRenderCellActionsHeader: function EntityDataGrid_fnRenderCellActionsHeader() {
                    var ret = "";
                    if (this.options.configurableColumns) {

                        ret += "<div id=\"" + this.id + "-" + this.timeStampId + "columns-confContainerDiv\" class=\"columns-conf\">";
                        ret += "<span class=\"yui-button yui-push-button\" id=\"" + this.id + "-" + this.timeStampId + "columns-confButton\">";
                        ret += "   <span class=\"first-child\">";
                        ret += "         <button type=\"button\"  id=\"" + this.id + "-" + this.timeStampId + "columns-confButton-button\" title=\"" + this.msg("button.columns-conf.description") + "\">&nbsp;</button>";
                        ret += "   </span>";
                        ret += "</span>";
                        ret += "</div>";

                    }
                    return ret;
                },


                /**
                 * Returns actions custom datacell formatter
                 * 
                 * @method fnRenderCellActions
                 */
                fnRenderCellActions: function EntityDataGrid_fnRenderCellActions() {
                    var scope = this;

                    /**
                     * Actions custom datacell formatter
                     * 
                     * @method renderCellActions
                     * @param elCell
                     *            {object}
                     * @param oRecord
                     *            {object}
                     * @param oColumn
                     *            {object}
                     * @param oData
                     *            {object|string}
                     */
                    return function EntityDataGrid_renderCellActions(elCell, oRecord, oColumn, oData) {
                        Dom.setStyle(elCell, "width", oColumn.width + "px");
                        Dom.setStyle(elCell.parentNode, "width", oColumn.width + "px");

                        elCell.innerHTML = scope.isBlankRow(oRecord) ? "" : '<div id="' + scope.id + '-actions-' + oRecord.getId() + '" class="hidden"></div>';
                    };
                },
                /**
                 * Add color to row, and mark the rows the Excel mode lays out on their own: the
                 * blank rows and the total row computed by the repository
                 */
                rowFormatter: function EntityDataGrid_rowFormatter(elTr, oRecord) {
                    if (oRecord.getData("color") && oRecord.getData("color").length > 0 && oRecord.getData("color") != "000000") {
                        Dom.setStyle(elTr, 'background-color', oRecord.getData("color"));
                    }
                    toggleClass(elTr, BLANK_ROW_CLASS, oRecord.getData(BLANK_ROW_FLAG) === true);
                    toggleClass(elTr, BLANK_ROW_SAVING_CLASS, oRecord.getData(BLANK_ROW_CREATION) != null);
                    toggleClass(elTr, BLANK_ROW_PENDING_CLASS, oRecord.getData(BLANK_ROW_PENDING) != null);
                    toggleClass(elTr, TOTAL_ROW_CLASS, oRecord.getData(ITEM_TYPE_FIELD) === COMPUTED_TOTAL_ITEM_TYPE);
                    return true;
                },

                /**
                 * Releases the listeners the grid holds outside of its own elements.
                 *
                 * @method destroy
                 */
                destroy: function EntityDataGrid_destroy() {
                    Event.removeListener(window, RESIZE_EVENT, this._fitGridToViewport);
                    beCPG.module.EntityDataGrid.superclass.destroy.call(this);
                },

                /**
                 * Build the cell Url
                 */
                _buildCellUrl: function EntityDataGridRenderers__buildCellUrl(data) {

                    var containerType = "document", url = null;
                    if (data.metadata != null && data.metadata.length) {
                        containerType = (data.metadata == "container" ? 'folder' : 'document');
                    }

                    if (data.siteId) {
                        url = Alfresco.constants.URL_PAGECONTEXT + "site/" + data.siteId + "/" + containerType + '-details?nodeRef=' + data.value;
                    }
                    else {
                        url = Alfresco.constants.URL_PAGECONTEXT + containerType + '-details?nodeRef=' + data.value;
                    }
                    return url;

                },

                /**
                 * Fired by YUI when parent element is available for
                 * scripting
                 * 
                 * @method onReady
                 */
                onReady: function EntityDataGrid_onReady() {
                    var me = this;

                    // new row button, left out of the toolbar of some lists
                    if (!(this.options.readOnly == "true" || this.options.readOnly === true) && Dom.get(this.id + "-newRowButton") !== null) {
                        this.widgets.newRowButton = Alfresco.util.createYUIButton(this, "newRowButton",
                            this.onActionCreate,
                            {
                                disabled: true,
                                value: "create"
                            });
                            

                          this.widgets.newRowButton.set("disabled", true);
                     }

                    Event.on(window, RESIZE_EVENT, this._fitGridToViewport, this, true);
                    // On the card, not on the grid: building the YUI DataTable purges the listeners of its container
                    Event.on(this.id + BODY_SUFFIX, "click", this._onEmptyMessageClick, this, true);

                    // Selected Items menu button
                    this.widgets.selectedItems = Alfresco.util.createYUIButton(this, "selectedItems-button",
                        this.onSelectedItems,
                        {
                            type: "menu",
                            menu: "selectedItems-menu",
                            lazyloadmenu: false,
                            disabled: true
                        });

                    // Hook action events
                    var fnActionHandler = function EntityDataGrid_fnActionHandler(layer, args) {
                        var owner = Bubbling.getOwnerByTagName(args[1].anchor, "div");
                        if (owner !== null) {
                            if (typeof me[owner.className] == "function") {
                                args[1].stop = true;
                                var record = null;
                                if (args[1].target) {
                                    record = me.widgets.dataTable.getRecord(args[1].target.offsetParent);
                                }
                                if (record === null) {
                                    record = me.widgets.dataTable.getRecord(args[1].anchor);
                                }
                                if (record !== null) {
                                    me[owner.className].call(me, record.getData(), owner);
                                } else {
                                    me[owner.className].call(me, owner, owner);
                                }
                            }
                        }
                        return true;
                    };
                    Bubbling.addDefaultAction(me.id + "-action-link", fnActionHandler);
                    Bubbling.addDefaultAction(me.id + "-show-more", fnActionHandler);

                    // DataList Actions module
                    this.modules.actions = new Alfresco.module.DataListActions();

                    // Reference to Data Grid component (required by
                    // actions
                    // module)
                    this.modules.dataGrid = this;

                    // Assume no list chosen for now
                    Dom.removeClass(this.id + "-selectListMessage", "hidden");



                    // Filter forms
                    if (this.options.useFilter) {

                        this.widgets.filterFormSubmit = Alfresco.util.createYUIButton(this,
                            "filterform-submit", this.onFilterFormSubmit);
                        this.widgets.filterFormSubmit = Alfresco.util.createYUIButton(this, "filterform-clear",
                            this.onFilterFormClear);

                        this.widgets.filterForm = Alfresco.util.createYUIButton(this, "filterform-button",
                            null,
                            {
                                type: "menu",
                                menu: "filterform-panel",
                                lazyloadmenu: false
                            });

                        this.widgets.filterForm.set("disabled", true);

                        this.widgets.filterForm.getMenu().subscribe("show", function(p_sType, p_aArgs) {
                            me.populateFilterForm();

                        });


                    }

                    // Toolbar contribs
                    if (Dom.get("toolbar-contribs-" + this.id)) {
                        var controls = Dom.getChildren("toolbar-contribs-" + this.id);
                        if (controls) {
                            for (var el in controls) {
                                (new YAHOO.util.Element("toolbar-contribs")).appendChild(controls[el]);
                            }
                        }
                    }

                    this.deferredListPopulation.fulfil("onReady");

                    if (this.options.forceLoad) {
                        this.populateDataGrid();
                    }




                    // Finally show the component body here to prevent
                    // UI
                    // artifacts on YUI button decoration
                    Dom.setStyle(this.id + "-body", "visibility", "visible");

                },

                /**
                 * Fired by YUI when History Manager is initialised and
                 * available for scripting. Component initialisation,
                 * including instantiation of YUI widgets and event
                 * listener binding.
                 * 
                 * @method onHistoryManagerReady
                 */
                onHistoryManagerReady: function EntityDataGrid_onHistoryManagerReady() {
                    // Fire changeFilter event for first-time population
                    Bubbling.fire(this.scopeId + "changeFilter", YAHOO.lang.merge(
                        {
                            datagridFirstTimeNav: true
                        }, this.options.initialFilter));
                },

                /**
                 * Display an error message pop-up
                 * 
                 * @private
                 * @method _onDataListFailure
                 * @param response
                 *            {Object} Server response object from Ajax
                 *            request wrapper
                 * @param message
                 *            {Object} Object literal of the format:
                 * 
                 * <pre>
                 *       title: Dialog title string
                 *       text: Dialog body message
                 * </pre>
                 */
                _onDataListFailure: function EntityDataGrid__onDataListFailure(p_response, p_message) {
                    if (p_message != null && p_message.listToken !== undefined
                        && p_message.listToken !== this.activeListToken) {
                        // the user already switched to another list: nothing to report nor to retry
                        return;
                    }

                    var status = p_response != null && p_response.serverResponse != null ? p_response.serverResponse.status : null;

                    // A lost session is not a form configuration problem: re-run the login flow
                    // instead of reporting a misleading error the user cannot act upon.
                    if (status === 401 || status === 403) {
                        window.location.reload(true);
                        return;
                    }

                    // Any other failure here is transient (repository restart, proxy error, ticket
                    // renewal, network blip): retry once silently before reporting anything.
                    if (!this.columnsRetried) {
                        this.columnsRetried = true;
                        YAHOO.lang.later(1000, this, this.populateDataGrid);
                        return;
                    }

                    Alfresco.util.PopupManager.displayPrompt(
                        {
                            title: p_message.title,
                            text: p_message.text,
                            modal: true,
                            buttons: [
                                {
                                    text: this.msg("button.ok"),
                                    handler: function EntityDataGrid__onDataListFailure_OK() {
                                        this.destroy();
                                    },
                                    isDefault: true
                                }]
                        });

                },

                /**
                 * Renders Data List metadata, i.e. title and
                 * description
                 * 
                 * @method renderDataListMeta
                 */
                renderDataListMeta: function EntityDataGrid_renderDataListMeta() {
                    if (!YAHOO.lang.isObject(this.datalistMeta) || !this.datalistMeta.title) {
                        return;
                    }

                    Alfresco.util.populateHTML([this.id + "-title",
                    $html(this.datalistMeta.title)], [
                        this.id + "-description", $links($html(this.datalistMeta.description, true))]);
                },

                /**
                 * Retrieves the Data List from the Repository
                 * 
                 * @method populateDataGrid
                 */
                populateDataGrid: function EntityDataGrid_populateDataGrid() {

                    if (!YAHOO.lang.isObject(this.datalistMeta)) {
                        return;
                    }


                    this.renderDataListMeta();

                    // Read once per build of the grid: columns, editors and rows must all follow the same mode
                    this.excelMode = this._readExcelMode();

                    // Query the visible columns for this list's item
                    // type. The token pins the response to the list that was
                    // active when the request was fired.
                    var listToken = this.activeListToken;

                    Alfresco.util.Ajax.jsonGet(
                        {
                            url: this._getColumnUrl(this.options.columnFormId) + (this.isExcelMode() ? EXCEL_MODE_COLUMNS_PARAM : ""),
                            successCallback:
                            {
                                fn: this.onDatalistColumns,
                                obj:
                                {
                                    listToken: listToken
                                },
                                scope: this
                            },
                            failureCallback:
                            {
                                fn: this._onDataListFailure,
                                obj:
                                {
                                    title: this.msg("message.error.columns.title"),
                                    text: this.msg("message.error.columns.description"),
                                    listToken: listToken
                                },
                                scope: this
                            }
                        });
                },

                /**
                 * Tells whether the grid is in Excel mode: one click opens the cell editor and
                 * associations and list values are picked from an autocomplete inside the cell.
                 * The mode is the one the grid was built with, whatever was switched since in another tab.
                 *
                 * @method isExcelMode
                 * @return {boolean} true when the Excel mode is on for an editable grid of an entity page
                 */
                isExcelMode: function EntityDataGrid_isExcelMode() {
                    return this.excelMode === true;
                },

                /**
                 * Reads the Excel mode the user chose, kept in the browser as plain interface state.
                 *
                 * @method _readExcelMode
                 * @private
                 * @return {boolean} true when the Excel mode is on and the grid is an editable grid of an entity page
                 */
                _readExcelMode: function EntityDataGrid__readExcelMode() {
                    return this.options.saveFieldUrl != null && Alfresco.util.ComponentManager.find({ name: EXCEL_MODE_TOOLBAR }).length > 0
                        && beCPG.util.isExcelModeStored();
                },

                /**
                 * Rebuilds the grid when the Excel mode is switched from the toolbar: building it reads the mode again.
                 *
                 * @method onExcelModeChanged
                 */
                onExcelModeChanged: function EntityDataGrid_onExcelModeChanged() {
                    if (this.options.saveFieldUrl != null && this.widgets.dataTable) {
                        this.populateDataGrid();
                    }
                },

                /**
                 * Reloads one row from the repository, so that a cell saved in place shows what
                 * the repository computed (display values, formulated columns).
                 *
                 * @method reloadRecord
                 * @param record {YAHOO.widget.Record} the row to reload
                 * @param column {YAHOO.widget.Column} the column that was saved, told to the listeners of the change
                 */
                reloadRecord: function EntityDataGrid_reloadRecord(record, column) {
                    Alfresco.util.Ajax.jsonPost(
                        {
                            url: this._getItemUrl(record.getData(NODE_REF_FIELD)),
                            dataObj: this._buildDataGridParams(),
                            successCallback:
                            {
                                fn: function EntityDataGrid_reloadRecord_success(response) {
                                    var reloaded = (response.json && response.json.item) ? this._replaceRecord(record, response.json.item) : null;
                                    Bubbling.fire("dirtyDataTable", { "record": reloaded !== null ? reloaded : record, "column": column });
                                },
                                scope: this
                            },
                            failureCallback:
                            {
                                fn: function EntityDataGrid_reloadRecord_failure() {
                                    this._updateDataGrid.call(this, { page: this.currentPage });
                                },
                                scope: this
                            }
                        });
                },

                /**
                 * Gives the URL loading one item of the list as a row of the grid.
                 *
                 * @method _getItemUrl
                 * @private
                 * @param nodeRef {String} the nodeRef of the item
                 * @return {String} the URL to post the grid parameters to
                 */
                _getItemUrl: function EntityDataGrid__getItemUrl(nodeRef) {
                    return this.options.itemUrl + new Alfresco.util.NodeRef(nodeRef).uri
                        + ((this.options.entityNodeRef != null && this.options.entityNodeRef.length > 0) ? "?entityNodeRef=" + this.options.entityNodeRef + "&" : "?")
                        + "itemType=" + encodeURIComponent(this._getItemType()) + "&dataListName=" + encodeURIComponent(this._getDataListName())
                        + "&site=" + this.options.siteId;
                },

                /**
                 * Replaces the data of a row and keeps the open cell editor on it: the DataTable
                 * swaps the record of an updated row for a new one, which an editor opened on the
                 * row meanwhile would otherwise keep saving to the record that left the table.
                 *
                 * @method _replaceRecord
                 * @private
                 * @param record {YAHOO.widget.Record} the row to update
                 * @param item {Object} the item loaded from the repository
                 * @return {YAHOO.widget.Record} the record now holding the item, null when the row left the table
                 */
                _replaceRecord: function EntityDataGrid__replaceRecord(record, item) {
                    var dataTable = this.widgets.dataTable, index = dataTable.getRecordIndex(record), editor = dataTable.getCellEditor();
                    if (!YAHOO.lang.isNumber(index)) {
                        return null;
                    }
                    dataTable.updateRow(index, item);
                    if (editor && editor.isActive && editor.getRecord() === record) {
                        editor._oRecord = dataTable.getRecord(index);
                    }
                    if (this.activeCell != null && this.activeCell.record === record) {
                        this.activeCell.record = dataTable.getRecord(index);
                    }
                    return dataTable.getRecord(index);
                },

                /**
                 * Shows the item created from a blank row above the blank rows, so that the items
                 * stay together whichever blank row was typed in. The item is drawn even when its
                 * blank row left the table, the page having been reloaded while it was created.
                 *
                 * @method _showCreatedItem
                 * @private
                 * @param record {YAHOO.widget.Record} the blank row the item was typed in
                 * @param item {Object} the item loaded from the repository
                 */
                _showCreatedItem: function EntityDataGrid__showCreatedItem(record, item) {
                    var dataTable = this.widgets.dataTable, index = dataTable.getRecordIndex(record);
                    if (record === this._findRecordByParameter(true, BLANK_ROW_FLAG)) {
                        this._replaceRecord(record, item);
                        return;
                    }
                    if (YAHOO.lang.isNumber(index)) {
                        dataTable.deleteRow(index);
                    }
                    if (this._findRecordByParameter(item.nodeRef, NODE_REF_FIELD) === null) {
                        dataTable.addRow(item, this._getCreatedItemIndex(null));
                    }
                    this._moveCellEditor(record, this._findRecordByParameter(item.nodeRef, NODE_REF_FIELD));
                },

                /**
                 * Moves the cell editor open on a row that left the table, and the active cell of
                 * the Excel mode, to the row that took its place.
                 *
                 * @method _moveCellEditor
                 * @private
                 * @param oldRecord {YAHOO.widget.Record} the row that left the table
                 * @param newRecord {YAHOO.widget.Record} the row showing the same item, may be null
                 */
                _moveCellEditor: function EntityDataGrid__moveCellEditor(oldRecord, newRecord) {
                    var me = this, dataTable = this.widgets.dataTable, editor = dataTable.getCellEditor(), active = this.activeCell,
                        movesEditor = editor != null && editor.isActive && editor.getRecord() === oldRecord,
                        movesActiveCell = active != null && active.record === oldRecord;
                    if (newRecord === null || (!movesEditor && !movesActiveCell)) {
                        return;
                    }
                    var column = movesEditor ? editor.getColumn() : active.column;
                    var placeEditor = function EntityDataGrid__moveCellEditor_placeEditor() {
                        var elTd = dataTable.getTdEl({ record: newRecord, column: column });
                        if (elTd && movesActiveCell) {
                            me._setActiveCell(elTd);
                        }
                        if (elTd && movesEditor && editor.isActive && editor.getRecord() === newRecord) {
                            editor._elTd = elTd;
                            editor.move();
                        }
                        return elTd != null;
                    };
                    if (movesEditor) {
                        editor._oRecord = newRecord;
                    }
                    if (!placeEditor()) {
                        // The row of an added record is drawn later, by the render chain of the DataTable
                        var onRowAdded = function EntityDataGrid__moveCellEditor_onRowAdded(oArgs) {
                            if (oArgs.record === newRecord) {
                                dataTable.unsubscribe(ROW_ADD_EVENT, onRowAdded);
                                placeEditor();
                            }
                        };
                        dataTable.subscribe(ROW_ADD_EVENT, onRowAdded);
                    }
                },

                /**
                 * Excel mode: makes a cell the active cell and opens its editor, closing the one
                 * open on another cell. The cell is first scrolled clear of what would cover its
                 * editor: the frozen columns, the header and the total row.
                 *
                 * @method activateCell
                 * @param elCell {HTMLElement} the cell, or an element inside it
                 * @return {boolean} true when the editor of the cell is open
                 */
                activateCell: function EntityDataGrid_activateCell(elCell) {
                    var dataTable = this.widgets.dataTable, elTd = dataTable.getTdEl(elCell), editor;
                    if (!elTd) {
                        return false;
                    }
                    this._revealCell(elTd);
                    dataTable.showCellEditor(elTd);
                    editor = dataTable.getCellEditor();
                    if (editor && editor.isActive && editor.getTdEl() === elTd) {
                        this._setActiveCell(elTd);
                        return true;
                    }
                    this._clearActiveCell();
                    return false;
                },

                /**
                 * Excel mode: opens the editor of a cell the user clicks, or enters with Enter or
                 * F2, with the caret at the end of its text so that it can be completed. Typing
                 * over a cell or moving to it with the arrows still selects the whole text.
                 *
                 * @method _openCellEditorAtEnd
                 * @private
                 * @param elCell {HTMLElement} the cell, or an element inside it
                 */
                _openCellEditorAtEnd: function EntityDataGrid__openCellEditorAtEnd(elCell) {
                    if (this.activateCell(elCell)) {
                        // Deferred: the editor takes the focus and selects its text in a timeout
                        YAHOO.lang.later(0, this, this._moveCaretToEnd, this.widgets.dataTable.getCellEditor());
                    }
                },

                /**
                 * Puts the caret after the text of an open cell editor typed into: text, number or
                 * association (autocomplete) editor.
                 *
                 * @method _moveCaretToEnd
                 * @private
                 * @param editor {YAHOO.widget.BaseCellEditor} the cell editor
                 */
                _moveCaretToEnd: function EntityDataGrid__moveCaretToEnd(editor) {
                    var input = editor ? (editor.textbox || editor.textarea || null) : null, end;
                    if (input !== null && editor.isActive && editor === this.widgets.dataTable.getCellEditor()) {
                        end = input.value.length;
                        input.setSelectionRange(end, end);
                    }
                },

                /**
                 * Excel mode: the grid has one active cell of its own instead of the cell
                 * selection of the DataTable, whose arrow keys move a highlight without editing.
                 *
                 * @method _setupActiveCell
                 * @private
                 */
                _setupActiveCell: function EntityDataGrid__setupActiveCell() {
                    var dataTable = this.widgets.dataTable;
                    this.activeCell = null;
                    dataTable._handleSingleCellSelectionByKey = function EntityDataGrid_ignoreSelectionKey() {
                        return;
                    };
                    Event.on(dataTable.getTbodyEl(), KEY_DOWN_EVENT, this.onTableKeyDown, this, true);
                    dataTable.subscribe(EDITOR_BLUR_EVENT, this.onCellEditorBlur, this, true);
                    dataTable.subscribe(TABLE_BLUR_EVENT, this.onTableBlur, this, true);
                },

                _setActiveCell: function EntityDataGrid__setActiveCell(elTd) {
                    var dataTable = this.widgets.dataTable;
                    this._clearActiveCell();
                    Dom.addClass(elTd, ACTIVE_CELL_CLASS);
                    this.activeCell = { el: elTd, record: dataTable.getRecord(elTd), column: dataTable.getColumn(elTd) };
                },

                /**
                 * Tells whether a click landed on a link of a cell (details of a characteristic,
                 * entity page): the link is followed and the cell is not edited.
                 *
                 * @method _isLinkClick
                 * @private
                 * @param event {Event} the click event
                 * @return {boolean} true when the click target is a link or inside one
                 */
                _isLinkClick: function EntityDataGrid__isLinkClick(event) {
                    var target = Event.getTarget(event);
                    return target.tagName.toLowerCase() === LINK_TAG || Dom.getAncestorByTagName(target, LINK_TAG) !== null;
                },

                /**
                 * Frozen characteristic column: gives a name cut by the column width in full in
                 * the tooltip of its cell, and of its links, which would show their own instead.
                 *
                 * @method _showCutPivotName
                 * @private
                 * @param oArgs {Object} the DataTable event: target is the cell the mouse entered
                 */
                _showCutPivotName: function EntityDataGrid__showCutPivotName(oArgs) {
                    var elTd = oArgs.target, liner = elTd.firstChild, links, fullName;
                    if (!Dom.hasClass(elTd, STICKY_CELL_CLASS) || liner === null || !this._isTextCut(liner)) {
                        return;
                    }
                    fullName = YAHOO.lang.trim(liner.textContent.replace(/\s+/g, " "));
                    liner.setAttribute(TITLE_ATTRIBUTE, fullName);
                    links = liner.getElementsByTagName(LINK_TAG);
                    for (var i = 0; i < links.length; i++) {
                        links[i].setAttribute(TITLE_ATTRIBUTE, fullName);
                    }
                },

                /**
                 * Tells whether an element, or one of the elements inside it, is too narrow for
                 * its text: each level of the characteristic label cuts it with its own ellipsis.
                 *
                 * @method _isTextCut
                 * @private
                 * @param el {HTMLElement} the outermost element
                 * @return {boolean} true when some text is hidden
                 */
                _isTextCut: function EntityDataGrid__isTextCut(el) {
                    var nodes = [el].concat(Dom.getElementsBy(function() {
                        return true;
                    }, "*", el));
                    for (var i = 0; i < nodes.length; i++) {
                        if (nodes[i].clientWidth > 0 && nodes[i].scrollWidth > nodes[i].clientWidth) {
                            return true;
                        }
                    }
                    return false;
                },

                _clearActiveCell: function EntityDataGrid__clearActiveCell() {
                    if (this.activeCell != null) {
                        Dom.removeClass(this.activeCell.el, ACTIVE_CELL_CLASS);
                        this.activeCell = null;
                    }
                },

                /**
                 * Gives the element of the active cell. It is looked up from its record, the row
                 * may have been drawn again since the cell was activated.
                 *
                 * @method _getActiveCellEl
                 * @private
                 * @return {HTMLElement} the active cell, null when there is none or its row left the table
                 */
                _getActiveCellEl: function EntityDataGrid__getActiveCellEl() {
                    var active = this.activeCell, dataTable = this.widgets.dataTable, elTd;
                    if (active == null) {
                        return null;
                    }
                    elTd = dataTable.getTdEl({ record: active.record, column: active.column });
                    if (elTd === null && Dom.inDocument(active.el)) {
                        elTd = active.el;
                        active.record = dataTable.getRecord(elTd);
                    }
                    return elTd;
                },

                /**
                 * Scrolls the grid so that a cell is fully visible.
                 *
                 * @method _revealCell
                 * @private
                 * @param elTd {HTMLElement} the cell
                 */
                _revealCell: function EntityDataGrid__revealCell(elTd) {
                    var grid = Dom.get(this.id + "-grid"), cell = elTd.getBoundingClientRect(), view = this._getCellViewport(grid, elTd);
                    if (cell.left < view.left) {
                        grid.scrollLeft -= view.left - cell.left;
                    } else if (cell.right > view.right) {
                        grid.scrollLeft += Math.min(cell.right - view.right, cell.left - view.left);
                    }
                    if (cell.top < view.top) {
                        grid.scrollTop -= view.top - cell.top;
                    } else if (cell.bottom > view.bottom) {
                        grid.scrollTop += Math.min(cell.bottom - view.bottom, cell.top - view.top);
                    }
                },

                /**
                 * Gives the part of the grid a cell is not covered in: under the header, right of
                 * the frozen columns of its row and above the total row.
                 *
                 * @method _getCellViewport
                 * @private
                 * @param grid {HTMLElement} the scrolling box of the grid
                 * @param elTd {HTMLElement} the cell
                 * @return {Object} left, top, right and bottom, in window coordinates
                 */
                _getCellViewport: function EntityDataGrid__getCellViewport(grid, elTd) {
                    var dataTable = this.widgets.dataTable, box = grid.getBoundingClientRect(), row = elTd.parentNode,
                        headerRow = dataTable.getTheadEl().rows[0], totalRecord = this._findRecordByParameter(COMPUTED_TOTAL_ITEM_TYPE, ITEM_TYPE_FIELD),
                        totalRow = totalRecord !== null ? dataTable.getTrEl(totalRecord) : null,
                        view = { left: box.left, top: box.top, right: box.left + grid.clientWidth, bottom: box.top + grid.clientHeight };
                    if (headerRow && headerRow.cells.length > 0) {
                        view.top = headerRow.cells[0].getBoundingClientRect().bottom;
                    }
                    for (var i = 0; !Dom.hasClass(elTd, STICKY_CELL_CLASS) && i < row.cells.length; i++) {
                        if (Dom.hasClass(row.cells[i], STICKY_CELL_CLASS)) {
                            view.left = Math.max(view.left, row.cells[i].getBoundingClientRect().right);
                        }
                    }
                    if (totalRow && totalRow !== row && this.isExcelMode()) {
                        view.bottom -= totalRow.offsetHeight;
                    }
                    return view;
                },

                /**
                 * Keeps the open cell editor of the Excel mode over its cell when the grid scrolls
                 * or the window is resized: the editor lives outside of the grid.
                 *
                 * @method _repositionCellEditor
                 * @private
                 */
                _repositionCellEditor: function EntityDataGrid__repositionCellEditor() {
                    var editor = this.widgets.dataTable != null ? this.widgets.dataTable.getCellEditor() : null;
                    if (editor && editor.isActive && this.isExcelMode()) {
                        editor.move();
                    }
                },

                /**
                 * Excel mode keys of the grid itself, when the active cell has no editor open
                 * (after Escape, or once a picked value is saved): the arrows and Tab edit the
                 * neighbour cell, Enter and F2 edit the active cell, a character types over its value.
                 *
                 * @method onTableKeyDown
                 * @param event {HTMLEvent} the keydown event
                 */
                onTableKeyDown: function EntityDataGrid_onTableKeyDown(event) {
                    var dataTable = this.widgets.dataTable, elTd = dataTable.getCellEditor() ? null : this._getActiveCellEl(), move, neighbour;
                    if (elTd === null || event.ctrlKey || event.metaKey || event.altKey) {
                        return;
                    }
                    move = event.keyCode === KEY_TAB ? (event.shiftKey ? CellNavigation.MOVE_LEFT : CellNavigation.MOVE_RIGHT) : CellNavigation.getArrowMove(event.keyCode);
                    if (move !== null) {
                        neighbour = CellNavigation.findNeighbour(dataTable, elTd, move);
                        if (neighbour !== null) {
                            Event.preventDefault(event);
                            this.activateCell(neighbour);
                        }
                    } else if (event.keyCode === KEY_ENTER || event.keyCode === KEY_F2) {
                        Event.preventDefault(event);
                        this._openCellEditorAtEnd(elTd);
                    } else if (event.key != null && event.key.length === 1) {
                        this._typeOverCell(elTd);
                    }
                },

                /**
                 * Opens the editor of a cell for a character being typed: the input takes the
                 * focus right away, so that the character lands in it and replaces its content.
                 *
                 * @method _typeOverCell
                 * @private
                 * @param elTd {HTMLElement} the cell
                 */
                _typeOverCell: function EntityDataGrid__typeOverCell(elTd) {
                    var editor = this.activateCell(elTd) ? this.widgets.dataTable.getCellEditor() : null, input = editor ? (editor.textbox || editor.textarea) : null;
                    if (input) {
                        input.focus();
                        input.select();
                    }
                },

                /**
                 * Excel mode: a click out of the grid, or on a cell that is not edited, leaves no
                 * active cell. A click on an editable cell activates it right after.
                 *
                 * @method onCellEditorBlur
                 */
                onCellEditorBlur: function EntityDataGrid_onCellEditorBlur() {
                    this._clearActiveCell();
                },

                /**
                 * A click out of the grid. The flag lasts for the click only: the grid does not
                 * take the keyboard back to a blank row the user is leaving.
                 *
                 * @method onTableBlur
                 */
                onTableBlur: function EntityDataGrid_onTableBlur() {
                    if (!this.widgets.dataTable.getCellEditor()) {
                        this._clearActiveCell();
                    }
                    this.leavingTable = true;
                    YAHOO.lang.later(0, this, function EntityDataGrid_onTableBlur_done() {
                        this.leavingTable = false;
                    });
                },

                /**
                 * Tells whether a row is one of the blank rows of the Excel mode: a row without
                 * node, whose first value creates the item.
                 *
                 * @method isBlankRow
                 * @param record {YAHOO.widget.Record} the row
                 * @return {boolean} true for a blank row
                 */
                isBlankRow: function EntityDataGrid_isBlankRow(record) {
                    return record != null && record.getData(BLANK_ROW_FLAG) === true;
                },

                /**
                 * Tells whether the page shown takes blank rows: in Excel mode, at the end of a
                 * flat list the user may add items to. A view drawing over the rows (e.g. the
                 * Gantt chart) or showing a thumbnail per row is left alone, it reads every row
                 * as an item, and so is a side grid (option showBlankRows).
                 *
                 * @method _acceptsBlankRows
                 * @private
                 * @return {boolean} true when blank rows are to be kept under the rows of the list
                 */
                _acceptsBlankRows: function EntityDataGrid__acceptsBlankRows() {
                    var readOnly = this.options.readOnly == "true" || this.options.readOnly === true;
                    return this.widgets.dataTable != null && this.options.showBlankRows !== false && this.canCreateRows === true && !readOnly && this.options.groupBy == null
                        && !this.options.showThumbnails && this._extraUpdatesAcceptBlankRows() && this._getBlankRowDestination() !== null
                        && this._isLastPage() && this.isExcelMode();
                },

                /**
                 * Makes a column resizable and gives it the width the user last dragged it to.
                 * Until the user drags it, the characteristic column starts at a fixed width and is
                 * fitted to its names once the rows are drawn.
                 *
                 * @param colDef {Object} the column definition handed to the DataTable
                 * @param columnKey {string} the key of the column
                 * @param storedWidths {Object} the widths kept in this browser, by column key
                 */
                _applyColumnWidth: function EntityDataGrid__applyColumnWidth(colDef, columnKey, storedWidths) {
                    var storedWidth = parseInt(storedWidths[columnKey], 10);
                    if (colDef.resizeable === undefined) {
                        colDef.resizeable = true;
                    }
                    if (!isNaN(storedWidth) && storedWidth >= MIN_COLUMN_WIDTH) {
                        colDef.width = storedWidth;
                    } else if (colDef.width === undefined && colDef.className === STICKY_CELL_CLASS && columnKey.indexOf(ASSOCIATION_KEY_PREFIX) === 0) {
                        colDef.width = CHARACT_COLUMN_WIDTH;
                        colDef.fitToContent = true;
                    }
                },

                /**
                 * Fits the characteristic column to its longest name, between a narrowest width and
                 * a widest one that leaves room to the other columns; a longer name stays cut, with
                 * its full text in the tooltip. The width set here is not kept: only a dragged one is.
                 */
                _fitPivotColumn: function EntityDataGrid__fitPivotColumn() {
                    var dataTable = this.widgets.dataTable, column = this._getFittedPivotColumn();
                    if (column == null || dataTable.getRecordSet().getLength() === 0) {
                        return;
                    }
                    var width = Math.max(PIVOT_MIN_WIDTH, Math.min(this._getPivotMaxWidth(), this._measurePivotNames(column)));
                    if (Math.abs(width - column.width) > PIVOT_WIDTH_TOLERANCE) {
                        dataTable.setColumnWidth(column, width);
                    }
                },

                /**
                 * @return {YAHOO.widget.Column} the visible characteristic column still fitted to its names, or null
                 */
                _getFittedPivotColumn: function EntityDataGrid__getFittedPivotColumn() {
                    var keys = this.widgets.dataTable.getColumnSet().keys;
                    for (var i = 0; i < keys.length; i++) {
                        if (keys[i].fitToContent === true && !keys[i].hidden) {
                            return keys[i];
                        }
                    }
                    return null;
                },

                /**
                 * @return {number} the widest the characteristic column may be, in pixels
                 */
                _getPivotMaxWidth: function EntityDataGrid__getPivotMaxWidth() {
                    var grid = Dom.get(this.id + GRID_SUFFIX);
                    var gridShare = grid != null ? Math.round(grid.clientWidth * PIVOT_MAX_GRID_SHARE) : PIVOT_MAX_WIDTH;
                    return Math.max(PIVOT_MIN_WIDTH, Math.min(PIVOT_MAX_WIDTH, gridShare));
                },

                /**
                 * Reads, in one pass, the width the header and every drawn name of the column need,
                 * indentation and expand icon included.
                 *
                 * @param column {YAHOO.widget.Column} the characteristic column
                 * @return {number} the widest need, in pixels
                 */
                _measurePivotNames: function EntityDataGrid__measurePivotNames(column) {
                    var widest = this._measurePivotLiner(column.getThLinerEl());
                    var rows = this.widgets.dataTable.getTbodyEl().rows, cellIndex = column.getKeyIndex();
                    for (var i = 0, j = Math.min(rows.length, PIVOT_MEASURED_ROWS); i < j; i++) {
                        var cell = rows[i].cells[cellIndex];
                        if (cell != null) {
                            widest = Math.max(widest, this._measurePivotLiner(Dom.getFirstChild(cell)));
                        }
                    }
                    return widest;
                },

                /**
                 * @param liner {HTMLElement} the liner of a header or body cell
                 * @return {number} the width its content needs to be read in full, in pixels
                 */
                _measurePivotLiner: function EntityDataGrid__measurePivotLiner(liner) {
                    if (liner == null) {
                        return 0;
                    }
                    var label = Dom.getElementsByClassName(LABEL_CLASS, LABEL_TAG, liner)[0];
                    var name = label != null ? Dom.getLastChild(label) : null;
                    if (name == null) {
                        return liner.scrollWidth + PIVOT_CELL_PADDING;
                    }
                    return name.offsetLeft - liner.offsetLeft + name.scrollWidth + PIVOT_CELL_PADDING;
                },

                /**
                 * Browser storage key of the column widths, per user and per list: the widths
                 * belong to the screen they were set on, so they stay out of the user preferences.
                 */
                _getColumnWidthsStorageKey: function EntityDataGrid__getColumnWidthsStorageKey() {
                    var listName = this._getDataListName();
                    return listName != null ? COLUMN_WIDTHS_STORAGE_PREFIX + Alfresco.constants.USERNAME + "." + listName : null;
                },

                /**
                 * @return {Object} the widths kept in this browser for the list, by column key
                 */
                _readColumnWidths: function EntityDataGrid__readColumnWidths() {
                    var storageKey = this._getColumnWidthsStorageKey();
                    try {
                        return (storageKey != null && YAHOO.lang.JSON.parse(window.localStorage.getItem(storageKey))) || {};
                    } catch (e) {
                        return {};
                    }
                },

                /**
                 * Keeps the width a column was dragged to.
                 *
                 * @param event {Object} the DataTable resize event: column (YAHOO.widget.Column) and width (pixels)
                 */
                _onColumnResize: function EntityDataGrid__onColumnResize(event) {
                    var storageKey = this._getColumnWidthsStorageKey(), widths = this._readColumnWidths();
                    widths[event.column.getKey()] = event.width;
                    event.column.fitToContent = false;
                    try {
                        if (storageKey != null) {
                            window.localStorage.setItem(storageKey, YAHOO.lang.JSON.stringify(widths));
                        }
                    } catch (e) {
                        Alfresco.logger.warn("Column widths cannot be stored in this browser");
                    }
                },

                /**
                 * Tells the style sheet how wide the selection column is, so that the sticky
                 * column that follows stays right after it while the grid scrolls sideways.
                 */
                /**
                 * Applies what the cell renderers asked of their column while drawing the rows:
                 * an icon column sized to its icon, a column shown or hidden once the rows tell
                 * whether it holds values.
                 *
                 * @method _applyDeferredColumnChanges
                 * @private
                 */
                _applyDeferredColumnChanges: function EntityDataGrid__applyDeferredColumnChanges() {
                    var dataTable = this.widgets.dataTable, columns = dataTable.getColumnSet().keys;
                    for (var i = 0; i < columns.length; i++) {
                        var column = columns[i];
                        if (column.showAfterRenderSize) {
                            dataTable.setColumnWidth(column, column.showAfterRenderSize);
                            Dom.setStyle(column._elTh, "width", column.showAfterRenderSize + "px");
                            Dom.addClass(column._elTh, ICON_COLUMN_CLASS);
                            column.showAfterRenderSize = null;
                        }
                        if (column.showAfterRender == true) {
                            dataTable.showColumn(column);
                            column.showAfterRender = null;
                        }
                        if (column.hideAfterRender == true) {
                            dataTable.hideColumn(column);
                            column.hideAfterRender = null;
                        }
                    }
                },

                _offsetStickyColumn: function EntityDataGrid__offsetStickyColumn() {
                    var grid = Dom.get(this.id + "-grid"), firstCell = this.widgets.dataTable.getFirstTdEl();
                    var offset = firstCell != null && Dom.hasClass(firstCell, STICKY_CELL_CLASS) ? firstCell.offsetWidth : 0;
                    grid.style.setProperty(STICKY_OFFSET_PROPERTY, offset + "px");
                },

                /**
                 * Marks the card when its rows show drag handles. A class set once per render
                 * replaces a ":has()" selector, which restyled the whole grid on every row insertion.
                 *
                 * @method _markSortableGrid
                 */
                _markSortableGrid: function EntityDataGrid__markSortableGrid() {
                    var grid = Dom.get(this.id + GRID_SUFFIX);
                    toggleClass(this.id + BODY_SUFFIX, SORTABLE_GRID_CLASS, grid != null && grid.querySelector("td." + SORT_HANDLE_CLASS) != null);
                },

                /**
                 * Remembers how far the grid is scrolled sideways before it is built again with other
                 * columns: the table is narrower while it is drawn again, so the browser clamps the
                 * position and the user loses the columns he was looking at.
                 * A position already kept is not replaced, the grid may still be building.
                 *
                 * @method _keepGridScrollLeft
                 */
                _keepGridScrollLeft: function EntityDataGrid__keepGridScrollLeft() {
                    var grid = Dom.get(this.id + GRID_SUFFIX);
                    if (grid != null && this.keptGridScrollLeft == null) {
                        this.keptGridScrollLeft = grid.scrollLeft;
                    }
                },

                /**
                 * Scrolls the rebuilt grid back to the position kept by _keepGridScrollLeft, once.
                 *
                 * @method _restoreGridScrollLeft
                 */
                _restoreGridScrollLeft: function EntityDataGrid__restoreGridScrollLeft() {
                    var grid = Dom.get(this.id + GRID_SUFFIX);
                    if (grid != null && this.keptGridScrollLeft != null) {
                        grid.scrollLeft = this.keptGridScrollLeft;
                    }
                    this.keptGridScrollLeft = null;
                },

                /**
                 * Listens to the scroll of the grid and of the page, whichever page hosts the grid.
                 * Called each time the DataTable is built: building it purges every listener of
                 * the grid element, so the grid listener is added again, the page one only once.
                 *
                 * @method _listenToScroll
                 * @private
                 */
                _listenToScroll: function EntityDataGrid__listenToScroll() {
                    Event.on(this.id + "-grid", SCROLL_EVENT, this.onGridScroll, this, true);
                    if (this.listeningToScroll) {
                        return;
                    }
                    this.listeningToScroll = true;
                    // Native listener: YUI does not relay the scroll of the window on every page
                    var me = this;
                    window.addEventListener(SCROLL_EVENT, function() {
                        me._loadMoreRowsAtListEnd();
                    });
                },

                /**
                 * A view drawing something else from the rows (a Gantt chart) has to say that it
                 * copes with blank rows, which are records without an item behind them.
                 *
                 * @return {boolean} true when nothing drawn after an update is disturbed by blank rows
                 */
                _extraUpdatesAcceptBlankRows: function EntityDataGrid__extraUpdatesAcceptBlankRows() {
                    return this.extraAfterDataGridUpdate.length === 0 || this.options.blankRowsWithExtraUpdates === true;
                },

                /**
                 * @return {boolean} true when every row of the list is loaded
                 */
                _isLastPage: function EntityDataGrid__isLastPage() {
                    return !this.options.usePagination || this.totalRecords == null || this._getPageSize() >= this.totalRecords;
                },

                /**
                 * Counts the rows holding an item: neither the blank rows of the Excel mode nor the total row.
                 *
                 * @method _countItemRows
                 * @private
                 * @return {number} the number of item rows drawn
                 */
                _countItemRows: function EntityDataGrid__countItemRows() {
                    var recordSet = this.widgets.dataTable.getRecordSet(), count = 0, record;
                    for (var i = 0, ii = recordSet.getLength(); i < ii; i++) {
                        record = recordSet.getRecord(i);
                        if (!this.isBlankRow(record) && record.getData(ITEM_TYPE_FIELD) !== COMPUTED_TOTAL_ITEM_TYPE) {
                            count++;
                        }
                    }
                    return count;
                },

                /**
                 * Builds the text of the row counter: the rows of the list and, while scrolling has
                 * not loaded them all, how many of them are shown.
                 *
                 * @method _getRowCountLabel
                 * @private
                 * @param loaded {number} the item rows drawn
                 * @param total {number} the rows of the list
                 * @return {String} the label, empty for an empty list
                 */
                _getRowCountLabel: function EntityDataGrid__getRowCountLabel(loaded, total) {
                    if (total < 1) {
                        return "";
                    }
                    if (loaded < total) {
                        return this.msg(ROW_COUNT_PARTIAL_MSG, loaded, total);
                    }
                    return total === 1 ? this.msg(ROW_COUNT_ONE_MSG) : this.msg(ROW_COUNT_MSG, total);
                },

                /**
                 * Shows the number of rows of the list in its bar, hidden for an empty list.
                 *
                 * @method _updateRowCount
                 * @private
                 */
                _updateRowCount: function EntityDataGrid__updateRowCount() {
                    var counter = Dom.get(this.id + ROW_COUNT_SUFFIX);
                    if (!counter || this.widgets.dataTable == null) {
                        return;
                    }
                    var loaded = this._countItemRows(), total = this._isLastPage() ? loaded : Math.max(this.totalRecords, loaded),
                        label = this._getRowCountLabel(loaded, total);
                    counter.innerHTML = Alfresco.util.encodeHTML(label);
                    toggleClass(counter, HIDDEN_CLASS, label.length === 0);
                },

                /**
                 * Tells whether the end of the loaded rows is on screen, in a grid scrolling on
                 * its own as in a grid growing with the page. A grid that is not displayed never is.
                 *
                 * @return {boolean} true when the last loaded rows are visible or about to be
                 */
                _isListEndInView: function EntityDataGrid__isListEndInView() {
                    var grid = Dom.get(this.id + "-grid");
                    if (!grid || grid.offsetHeight === 0) {
                        return false;
                    }
                    if (grid.scrollHeight > grid.clientHeight + 1) {
                        return grid.scrollHeight - grid.scrollTop - grid.clientHeight < SCROLL_END_MARGIN;
                    }
                    return grid.getBoundingClientRect().bottom - Dom.getViewportHeight() < SCROLL_END_MARGIN;
                },

                /**
                 * Loads more rows once the end of the loaded ones comes on screen: the next page
                 * of the same query is appended, or the list is asked again from its first row
                 * when it is drawn from all of its rows (see _canAppendRows).
                 *
                 * @method _loadMoreRowsAtListEnd
                 * @private
                 */
                _loadMoreRowsAtListEnd: function EntityDataGrid__loadMoreRowsAtListEnd() {
                    if (this.loadingMoreRows || this.widgets.dataTable == null || this._isLastPage() || !this._isListEndInView()) {
                        return;
                    }
                    this.loadingMoreRows = true;
                    if (this._canAppendRows()) {
                        this._appendNextRows();
                    } else {
                        this._reloadWithMoreRows();
                    }
                },

                /**
                 * Tells whether the next rows can be appended to the loaded ones. A list whose
                 * groups, total row or extra drawing (a Gantt chart) are computed from all of its
                 * loaded rows is asked again from its first row instead, as are blank rows of the
                 * Excel mode, which stay the last rows.
                 *
                 * @return {boolean} true when the next page can be added under the loaded rows
                 */
                _canAppendRows: function EntityDataGrid__canAppendRows() {
                    return this.options.groupBy == null && this.extraAfterDataGridUpdate.length === 0
                        && !this._hasComputedTotalRow() && this._countBlankRows() === 0;
                },

                /**
                 * Appends the page that follows the loaded rows: the rows already drawn are left
                 * as they are, where asking the list again from its first row drew all of them
                 * again (about a second for a few hundred rows).
                 *
                 * @method _appendNextRows
                 * @private
                 */
                _appendNextRows: function EntityDataGrid__appendNextRows() {
                    var loadedRows = this._getPageSize(), pageSize = nextPageSize(loadedRows);
                    this._updateDataGrid.call(this, {
                        page: loadedRows / pageSize + 1,
                        pageSize: pageSize,
                        append: true,
                        onResponse: function() {
                            this.loadingMoreRows = false;
                        },
                        callback: function() {
                            // Later refreshes ask for every loaded row in one page
                            this.pageSize = loadedRows + pageSize;
                            this._afterRowsAppended();
                        }
                    });
                },

                /**
                 * Brings up to date what a render does for the rows it draws, after rows were
                 * appended without a render.
                 *
                 * @method _afterRowsAppended
                 * @private
                 */
                _afterRowsAppended: function EntityDataGrid__afterRowsAppended() {
                    this._applyDeferredColumnChanges();
                    this._addSortDnD();
                    this._fitPivotColumn();
                    this._offsetStickyColumn();
                    this._markSortableGrid();
                    this._updateRowCount();
                    Bubbling.fire(this.scopeId + "selectedFilesChanged");
                    // The appended rows may still not fill the screen
                    this._loadMoreRowsAtListEnd();
                },

                /**
                 * Asks the list again from its first row with more rows, keeping the scroll.
                 *
                 * @method _reloadWithMoreRows
                 * @private
                 */
                _reloadWithMoreRows: function EntityDataGrid__reloadWithMoreRows() {
                    var grid = Dom.get(this.id + "-grid"), gridScrollTop = grid.scrollTop, pageScrollTop = Dom.getDocumentScrollTop();
                    this.pageSize = nextLoadedRows(this._getPageSize());
                    this.afterDataGridUpdate.push(function() {
                        grid.scrollTop = gridScrollTop;
                        window.scrollTo(Dom.getDocumentScrollLeft(), pageScrollTop);
                    });
                    this._updateDataGrid.call(this, {
                        page: 1,
                        onResponse: function() {
                            this.loadingMoreRows = false;
                        }
                    });
                },

                /**
                 * Gives the node the item of a blank row is created in.
                 *
                 * @method _getBlankRowDestination
                 * @private
                 * @return {String} the nodeRef of the list, null when the grid shows no single list
                 */
                _getBlankRowDestination: function EntityDataGrid__getBlankRowDestination() {
                    var destination = this.datalistMeta.nodeRef != null ? this.datalistMeta.nodeRef : this.options.parentNodeRef;
                    return (destination != null && destination.length > 0) ? destination : null;
                },

                _countBlankRows: function EntityDataGrid__countBlankRows() {
                    var recordSet = this.widgets.dataTable != null ? this.widgets.dataTable.getRecordSet() : null, count = 0;
                    for (var i = 0, ii = recordSet != null ? recordSet.getLength() : 0; i < ii; i++) {
                        if (this.isBlankRow(recordSet.getRecord(i))) {
                            count++;
                        }
                    }
                    return count;
                },

                /**
                 * Gives the index blank rows are added at: above the total row computed by the
                 * repository, which stays the last row of the page, otherwise at the end.
                 *
                 * @method _getBlankRowIndex
                 * @private
                 * @return {number} the record index
                 */
                _getBlankRowIndex: function EntityDataGrid__getBlankRowIndex() {
                    var dataTable = this.widgets.dataTable, totalRecord = this._findRecordByParameter(COMPUTED_TOTAL_ITEM_TYPE, ITEM_TYPE_FIELD);
                    return totalRecord !== null ? dataTable.getRecordIndex(totalRecord) : dataTable.getRecordSet().getLength();
                },

                /**
                 * Builds blank rows: editable, but neither selectable nor sortable since they
                 * hold no node.
                 *
                 * @method _newBlankRows
                 * @private
                 * @param count {number} the number of rows
                 * @return {Array} the data of the rows
                 */
                _newBlankRows: function EntityDataGrid__newBlankRows(count) {
                    var rows = [], row;
                    for (var i = 0; i < count; i++) {
                        row = { nodeRef: null, itemType: this._getItemType(), itemData: {}, permissions: { userAccess: { edit: true, select: false, sort: false } } };
                        row[BLANK_ROW_FLAG] = true;
                        rows.push(row);
                    }
                    return rows;
                },

                /**
                 * Adds blank rows under the rows of the list until the page holds enough of them.
                 *
                 * @method _ensureBlankRows
                 * @private
                 * @param minimum {number} the number of blank rows wanted, the default number when omitted
                 */
                _ensureBlankRows: function EntityDataGrid__ensureBlankRows(minimum) {
                    if (!this._acceptsBlankRows()) {
                        return;
                    }
                    var missing = Math.min(minimum || this._countFittingBlankRows(), MAX_BLANK_ROWS) - this._countBlankRows();
                    if (missing > 0) {
                        this.widgets.dataTable.addRows(this._newBlankRows(missing), this._getBlankRowIndex());
                        // Drawing the blank rows can change the layout around the grid, as a window resize does
                        this._fitGridToViewport();
                    }
                },

                /**
                 * Counts the blank rows that fill the grid under the rows of the list: a short list
                 * gets no scroll bar over blank rows only, a list that fills the grid gets the fewest.
                 *
                 * @method _countFittingBlankRows
                 * @private
                 * @return {number} the number of blank rows wanted under the list
                 */
                _countFittingBlankRows: function EntityDataGrid__countFittingBlankRows() {
                    var grid = Dom.get(this.id + "-grid"), dataTable = this.widgets.dataTable;
                    if (!grid || !grid.clientHeight || !dataTable) {
                        return BLANK_ROW_COUNT;
                    }
                    var rows = dataTable.getTbodyEl().rows, used = dataTable.getTheadEl().offsetHeight, rowHeight = BLANK_ROW_HEIGHT;
                    for (var i = 0; i < rows.length; i++) {
                        var record = dataTable.getRecord(rows[i]);
                        if (record && this.isBlankRow(record)) {
                            rowHeight = Math.max(rows[i].offsetHeight, rowHeight);
                        } else {
                            used += rows[i].offsetHeight;
                        }
                    }
                    return Math.max(MIN_BLANK_ROWS, Math.floor((grid.clientHeight - used) / rowHeight));
                },

                /**
                 * Loads more rows when the grid is scrolled down to its last rows and, once the
                 * whole list is loaded, adds more blank rows in Excel mode. A sideways
                 * scroll adds none: it fires the same event without moving down the list.
                 *
                 * @method onGridScroll
                 */
                onGridScroll: function EntityDataGrid_onGridScroll() {
                    var grid = Dom.get(this.id + "-grid"), scrolledDown = grid.scrollTop !== this.lastGridScrollTop;
                    this.lastGridScrollTop = grid.scrollTop;
                    this._repositionCellEditor();
                    if (!scrolledDown) {
                        return;
                    }
                    if (!this._isLastPage()) {
                        this._loadMoreRowsAtListEnd();
                    } else if (grid.scrollHeight - grid.scrollTop - grid.clientHeight < SCROLL_END_MARGIN) {
                        this._ensureBlankRows(this._countBlankRows() + BLANK_ROW_COUNT);
                    }
                },

                /**
                 * Puts the rows back in the order of the Excel mode after a sort done in the
                 * browser: the rows of the list, the blank rows, then the total row.
                 *
                 * @method _keepBlankRowsLast
                 * @private
                 */
                _keepBlankRowsLast: function EntityDataGrid__keepBlankRowsLast() {
                    var me = this, rank = function(record) {
                        if (me.isBlankRow(record)) {
                            return 1;
                        }
                        return record.getData(ITEM_TYPE_FIELD) === COMPUTED_TOTAL_ITEM_TYPE ? 2 : 0;
                    };
                    if (this._countBlankRows() > 0) {
                        this.widgets.dataTable.getRecordSet().sortRecords(function(a, b) {
                            return rank(a) - rank(b);
                        });
                    }
                },

                /**
                 * In Excel mode the grid fills the window down to its bottom, so that the list
                 * scrolls between its header and its total row. Otherwise, and always for a side
                 * grid of a view or a grid held in a card, the height of the stylesheet applies.
                 *
                 * @method _fitGridToViewport
                 * @private
                 */
                _fitGridToViewport: function EntityDataGrid__fitGridToViewport() {
                    var grid = Dom.get(this.id + "-grid");
                    if (!grid) {
                        return;
                    }
                    if (!this.isExcelMode() || this._isSideGrid() || this._isCardGrid(grid)) {
                        Dom.setStyle(grid, "height", "");
                        return;
                    }
                    var top = grid.getBoundingClientRect().top + Dom.getDocumentScrollTop(),
                        height = Math.max(Dom.getViewportHeight() - top - VIEWPORT_BOTTOM_MARGIN, 0);
                    Dom.setStyle(grid, "height", height + "px");
                    this._keepPageInViewport(grid, height);
                    this._repositionCellEditor();
                },

                /**
                 * Takes back from the grid the height of what the page holds under it (footer,
                 * margins), so that the page does not scroll. Both heights are set before the
                 * browser paints: the grid does not jump.
                 *
                 * @method _keepPageInViewport
                 * @private
                 * @param grid {HTMLElement} the grid element
                 * @param height {number} the height the grid was given, in pixels
                 */
                _keepPageInViewport: function EntityDataGrid__keepPageInViewport(grid, height) {
                    var overflow = this._getPageOverflow();
                    if (overflow <= 0) {
                        return;
                    }
                    Dom.setStyle(grid, "height", Math.max(height - overflow, 0) + "px");
                    // The page is taller for another reason than the grid: the grid keeps the window height
                    if (this._getPageOverflow() >= overflow) {
                        Dom.setStyle(grid, "height", height + "px");
                    }
                },

                /**
                 * Tells how far the page runs under the bottom of the window.
                 *
                 * @method _getPageOverflow
                 * @private
                 * @return {number} the height of the page hidden under the window, in pixels
                 */
                _getPageOverflow: function EntityDataGrid__getPageOverflow() {
                    return Dom.getDocumentHeight() - Dom.getViewportHeight();
                },

                /**
                 * Tells whether the grid is held in a card of a view (composition card of the
                 * formulation view): the card sets the height of its grid.
                 *
                 * @method _isCardGrid
                 * @private
                 * @param grid {HTMLElement} the grid element
                 * @return {boolean} true for a grid held in a card
                 */
                _isCardGrid: function EntityDataGrid__isCardGrid(grid) {
                    return Dom.getAncestorByClassName(grid, DASHLET_CLASS) !== null;
                },

                /**
                 * Tells whether the grid is a side grid of a view (formulation, packaging panels),
                 * set up without blank rows: the main grid of the page holds them.
                 *
                 * @method _isSideGrid
                 * @private
                 * @return {boolean} true for a side grid
                 */
                _isSideGrid: function EntityDataGrid__isSideGrid() {
                    return this.options.showBlankRows === false;
                },

                /**
                 * Takes a value typed in a blank row of the Excel mode. The row keeps its values,
                 * shown in their cells, until every mandatory column has one: the item is then
                 * created with all of them at once. The values typed while the item is being
                 * created are saved on it right after.
                 *
                 * @method saveBlankRowCell
                 * @param record {YAHOO.widget.Record} the blank row
                 * @param edit {Object} column (the edited YAHOO.widget.Column), formData (the value, keyed by its
                 *           form field name: prop_x, assoc_x_added) and cell (the value as the cell shows it)
                 * @return {boolean} true when the caller may move to another cell, false when the grid moves
                 *         the editor itself, to the next mandatory cell of the row
                 */
                saveBlankRowCell: function EntityDataGrid_saveBlankRowCell(record, edit) {
                    var creation = record.getData(BLANK_ROW_CREATION), missing;
                    this._showPendingCell(record, edit);
                    if (creation != null) {
                        YAHOO.lang.augmentObject(creation.queue, edit.formData, true);
                        this._redrawRow(record);
                        return true;
                    }
                    this._keepPendingValues(record, edit.formData);
                    missing = this._getMissingMandatoryColumns(record);
                    if (missing.length === 0) {
                        this._createBlankRowItem(record, record.getData(BLANK_ROW_PENDING));
                        return true;
                    }
                    this._redrawRow(record);
                    return !this._editCellLater(record, this._getNextColumn(missing, edit.column));
                },

                /**
                 * Puts the value of an edit in the data its cell is drawn from, or takes it out when it was cleared.
                 *
                 * @method _showPendingCell
                 * @private
                 * @param record {YAHOO.widget.Record} the blank row
                 * @param edit {Object} the edit: column, formData, cell
                 */
                _showPendingCell: function EntityDataGrid__showPendingCell(record, edit) {
                    var itemData = record.getData(ITEM_DATA_FIELD), isEmpty = edit.cell == null || (YAHOO.lang.isArray(edit.cell) && edit.cell.length === 0);
                    if (isEmpty) {
                        delete itemData[edit.column.key];
                    } else {
                        itemData[edit.column.key] = edit.cell;
                    }
                },

                /**
                 * Adds values to the ones a blank row holds until it becomes an item. The row
                 * starts with the default values of its mandatory properties.
                 *
                 * @method _keepPendingValues
                 * @private
                 * @param record {YAHOO.widget.Record} the blank row
                 * @param formData {Object} the values, keyed by form field name; an empty one is dropped
                 */
                _keepPendingValues: function EntityDataGrid__keepPendingValues(record, formData) {
                    var pending = record.getData(BLANK_ROW_PENDING) || this._getDefaultValues(record);
                    for (var field in formData) {
                        if (formData.hasOwnProperty(field) && formData[field] === "") {
                            delete pending[field];
                        } else if (formData.hasOwnProperty(field)) {
                            pending[field] = formData[field];
                        }
                    }
                    record.setData(BLANK_ROW_PENDING, pending);
                },

                /**
                 * Gives the default values of the mandatory properties of the list, and shows
                 * them in the cells of a blank row the user did not fill.
                 *
                 * @method _getDefaultValues
                 * @private
                 * @param record {YAHOO.widget.Record} the blank row
                 * @return {Object} the default values, keyed by form field name
                 */
                _getDefaultValues: function EntityDataGrid__getDefaultValues(record) {
                    var defaults = {}, itemData = record.getData(ITEM_DATA_FIELD), column, value;
                    for (var i = 0, ii = this.datalistColumns.length; i < ii; i++) {
                        column = this.datalistColumns[i];
                        value = column.defaultValue;
                        if (column.type == PROPERTY_TYPE && value != null && value !== "" && this._isMandatoryColumn(column)) {
                            defaults[column.formsName] = value;
                            if (itemData[column.formsName] == null) {
                                itemData[column.formsName] = { value: value, displayValue: this._getListLabel(column, value) };
                            }
                        }
                    }
                    return defaults;
                },

                /**
                 * Gives the label of a value of a list constraint, declared as "value|label".
                 *
                 * @method _getListLabel
                 * @private
                 * @param column {Object} the column description
                 * @param value {String} the value
                 * @return {String} the label, the value itself when the column has no label for it
                 */
                _getListLabel: function EntityDataGrid__getListLabel(column, value) {
                    var constraints = column.constraints || [], allowedValues, parts;
                    for (var i = 0; i < constraints.length; i++) {
                        allowedValues = (constraints[i].type === LIST_CONSTRAINT && constraints[i].parameters) ? constraints[i].parameters.allowedValues : null;
                        for (var j in allowedValues) {
                            if (allowedValues.hasOwnProperty(j)) {
                                parts = String(allowedValues[j]).split(LIST_LABEL_SEPARATOR);
                                if (parts[0] === String(value)) {
                                    return parts.length > 1 ? parts[1] : parts[0];
                                }
                            }
                        }
                    }
                    return value;
                },

                /**
                 * Tells whether a blank row needs a value in a column before it becomes an item:
                 * a mandatory column the user sees and can edit.
                 *
                 * @method _isMandatoryColumn
                 * @private
                 * @param column {Object} the column description
                 * @return {boolean} true when the column must be filled
                 */
                _isMandatoryColumn: function EntityDataGrid__isMandatoryColumn(column) {
                    var tableColumn = column.mandatory === true ? this.widgets.dataTable.getColumn(column.formsName) : null;
                    return tableColumn != null && !tableColumn.hidden && tableColumn.editor != null;
                },

                _getFormField: function EntityDataGrid__getFormField(column) {
                    return column.type == ASSOCIATION_TYPE ? column.formsName + ADDED_SUFFIX : column.formsName;
                },

                /**
                 * Lists the mandatory columns a blank row has no value for yet.
                 *
                 * @method _getMissingMandatoryColumns
                 * @private
                 * @param record {YAHOO.widget.Record} the blank row
                 * @return {Array} the column descriptions, in the order of the list
                 */
                _getMissingMandatoryColumns: function EntityDataGrid__getMissingMandatoryColumns(record) {
                    var pending = record.getData(BLANK_ROW_PENDING) || {}, missing = [], column;
                    for (var i = 0, ii = this.datalistColumns.length; i < ii; i++) {
                        column = this.datalistColumns[i];
                        if (this._isMandatoryColumn(column) && !pending.hasOwnProperty(this._getFormField(column))) {
                            missing.push(column);
                        }
                    }
                    return missing;
                },

                /**
                 * Tells whether a cell of a blank row is a mandatory cell still to fill, once the
                 * row holds a first value.
                 *
                 * @method isMissingMandatoryCell
                 * @param record {YAHOO.widget.Record} the blank row
                 * @param tableColumn {YAHOO.widget.Column} the column of the cell
                 * @return {boolean} true when the row waits for a value in that cell
                 */
                isMissingMandatoryCell: function EntityDataGrid_isMissingMandatoryCell(record, tableColumn) {
                    var pending = record.getData(BLANK_ROW_PENDING), column = this.datalistColumns[tableColumn.key];
                    return pending != null && YAHOO.lang.isObject(column) && this._isMandatoryColumn(column)
                        && !pending.hasOwnProperty(this._getFormField(column));
                },

                /**
                 * Gives the mandatory column to fill next: the first one right of the cell just
                 * edited, else the first one of the row.
                 *
                 * @method _getNextColumn
                 * @private
                 * @param columns {Array} the column descriptions still to fill, not empty
                 * @param editedColumn {YAHOO.widget.Column} the column just edited
                 * @return {Object} the column description
                 */
                _getNextColumn: function EntityDataGrid__getNextColumn(columns, editedColumn) {
                    var dataTable = this.widgets.dataTable;
                    for (var i = 0; i < columns.length; i++) {
                        if (dataTable.getColumn(columns[i].formsName).getKeyIndex() > editedColumn.getKeyIndex()) {
                            return columns[i];
                        }
                    }
                    return columns[0];
                },

                /**
                 * Draws a row again from its record: its classes and every cell.
                 *
                 * @method _redrawRow
                 * @private
                 * @param record {YAHOO.widget.Record} the row
                 */
                _redrawRow: function EntityDataGrid__redrawRow(record) {
                    var dataTable = this.widgets.dataTable, elTr = dataTable.getTrEl(record);
                    if (!elTr) {
                        return;
                    }
                    this.rowFormatter(elTr, record);
                    for (var i = 0; i < elTr.cells.length; i++) {
                        dataTable.formatCell(elTr.cells[i].firstChild, record, dataTable.getColumn(elTr.cells[i]));
                    }
                },

                /**
                 * Opens the editor of a cell of a blank row once the edit in progress is over,
                 * unless the user is clicking out of the grid.
                 *
                 * @method _editCellLater
                 * @private
                 * @param record {YAHOO.widget.Record} the blank row
                 * @param column {Object} the column description of the cell
                 * @return {boolean} true when the editor is going to open
                 */
                _editCellLater: function EntityDataGrid__editCellLater(record, column) {
                    if (this.leavingTable === true) {
                        return false;
                    }
                    YAHOO.lang.later(0, this, this._editCell, [record, column.formsName]);
                    return true;
                },

                /**
                 * Opens the editor of a cell, unless the user opened another one meanwhile.
                 *
                 * @method _editCell
                 * @private
                 * @param record {YAHOO.widget.Record} the row
                 * @param columnKey {String} the key of the column
                 */
                _editCell: function EntityDataGrid__editCell(record, columnKey) {
                    var dataTable = this.widgets.dataTable, elTd = dataTable.getTdEl({ record: record, column: dataTable.getColumn(columnKey) });
                    if (elTd && !dataTable.getCellEditor()) {
                        this.activateCell(elTd);
                    }
                },

                /**
                 * Creates the item of a blank row through the form service, as the create dialog does.
                 *
                 * @method _createBlankRowItem
                 * @private
                 * @param record {YAHOO.widget.Record} the blank row
                 * @param formData {Object} the values the row holds, keyed by form field name
                 */
                _createBlankRowItem: function EntityDataGrid__createBlankRowItem(record, formData) {
                    var creation = { record: record, formData: formData, queue: {}, nodeRef: null }, dataObj = YAHOO.lang.merge(formData);
                    dataObj[DESTINATION_FIELD] = this._getBlankRowDestination();
                    record.setData(BLANK_ROW_CREATION, creation);
                    record.setData(BLANK_ROW_PENDING, null);
                    this._redrawRow(record);

                    Alfresco.util.Ajax.jsonPost(
                        {
                            url: Alfresco.constants.PROXY_URI + YAHOO.lang.substitute(TYPE_FORM_URL, { itemType: encodeURIComponent(this._getItemType()) }),
                            dataObj: dataObj,
                            successCallback:
                            {
                                fn: function EntityDataGrid__createBlankRowItem_success(response) {
                                    creation.nodeRef = response.json.persistedObject;
                                    this._saveBlankRowQueue(creation);
                                },
                                scope: this
                            },
                            failureCallback:
                            {
                                fn: function EntityDataGrid__createBlankRowItem_failure() {
                                    this._onBlankRowCreationFailed(creation);
                                },
                                scope: this
                            }
                        });
                },

                /**
                 * Saves on the created item the values typed in its row meanwhile, then shows
                 * the item. The row stays a blank row until then, so that the values typed while
                 * a request is running keep being queued instead of racing with it.
                 *
                 * @method _saveBlankRowQueue
                 * @private
                 * @param creation {Object} the item being created: record, nodeRef, queue
                 */
                _saveBlankRowQueue: function EntityDataGrid__saveBlankRowQueue(creation) {
                    if (!hasEntries(creation.queue)) {
                        this._showBlankRowItem(creation);
                        return;
                    }
                    var dataObj = creation.queue;
                    creation.queue = {};

                    Alfresco.util.Ajax.jsonPost(
                        {
                            url: Alfresco.constants.PROXY_URI + YAHOO.lang.substitute(NODE_FORM_URL, { uri: new Alfresco.util.NodeRef(creation.nodeRef).uri }),
                            dataObj: dataObj,
                            successCallback:
                            {
                                fn: function EntityDataGrid__saveBlankRowQueue_success() {
                                    this._saveBlankRowQueue(creation);
                                },
                                scope: this
                            },
                            failureCallback:
                            {
                                fn: function EntityDataGrid__saveBlankRowQueue_failure() {
                                    Alfresco.util.PopupManager.displayMessage({ text: this.msg(SAVE_FAILURE_MSG) });
                                    this._saveBlankRowQueue(creation);
                                },
                                scope: this
                            }
                        });
                },

                /**
                 * Loads the created item and turns its blank row into the row of that item.
                 *
                 * @method _showBlankRowItem
                 * @private
                 * @param creation {Object} the item being created: record, nodeRef, queue
                 */
                _showBlankRowItem: function EntityDataGrid__showBlankRowItem(creation) {
                    Alfresco.util.Ajax.jsonPost(
                        {
                            url: this._getItemUrl(creation.nodeRef),
                            dataObj: this._buildDataGridParams(),
                            successCallback:
                            {
                                fn: function EntityDataGrid__showBlankRowItem_success(response) {
                                    if (hasEntries(creation.queue)) {
                                        this._saveBlankRowQueue(creation);
                                    } else if (response.json && response.json.item) {
                                        this._onBlankRowItemLoaded(creation, response.json.item);
                                    }
                                },
                                scope: this
                            },
                            failureCallback:
                            {
                                fn: function EntityDataGrid__showBlankRowItem_failure() {
                                    this._updateDataGrid.call(this, { page: this.currentPage });
                                },
                                scope: this
                            }
                        });
                },

                _onBlankRowItemLoaded: function EntityDataGrid__onBlankRowItemLoaded(creation, item) {
                    this.queryExecutionId = null;
                    this._showCreatedItem(creation.record, item);
                    Bubbling.fire("dirtyDataTable");
                    this._ensureBlankRows();
                    if (this._hasComputedTotalRow()) {
                        this._reloadComputedTotal();
                    }
                },

                /**
                 * The repository refused the item: the row goes back to an empty blank row and the
                 * create dialog collects what the item needs, filled with the values typed so far.
                 *
                 * @method _onBlankRowCreationFailed
                 * @private
                 * @param creation {Object} the item that could not be created
                 */
                _onBlankRowCreationFailed: function EntityDataGrid__onBlankRowCreationFailed(creation) {
                    creation.record.setData(BLANK_ROW_CREATION, null);
                    creation.record.setData(ITEM_DATA_FIELD, {});
                    this._redrawRow(creation.record);
                    this._openCreateDialog(YAHOO.lang.merge(creation.formData, creation.queue));
                },

                /**
                 * Opens the create dialog of the list, to be filled with values typed in a blank row.
                 * When another dialog is already loading the values cannot follow: the user is told
                 * they were not saved.
                 *
                 * @method _openCreateDialog
                 * @private
                 * @param formData {Object} the values, keyed by form field name
                 */
                _openCreateDialog: function EntityDataGrid__openCreateDialog(formData) {
                    if (this.formDialogPending) {
                        Alfresco.util.PopupManager.displayMessage({ text: this.msg(SAVE_FAILURE_MSG) });
                        return;
                    }
                    this.createDialogPrefill = formData;
                    YAHOO.lang.later(CREATE_DIALOG_PREFILL_TIMEOUT, this, this._dropCreateDialogPrefill, formData);
                    Alfresco.util.PopupManager.displayMessage({ text: this.msg(ROW_NEEDS_FORM_MSG) });
                    this.onActionCreate();
                },

                /**
                 * Forgets the values kept for a create dialog whose form never loaded, so that
                 * they do not end up in the next dialog the user opens.
                 *
                 * @method _dropCreateDialogPrefill
                 * @private
                 * @param formData {Object} the values that were kept
                 */
                _dropCreateDialogPrefill: function EntityDataGrid__dropCreateDialogPrefill(formData) {
                    if (this.createDialogPrefill === formData) {
                        this.createDialogPrefill = null;
                    }
                },

                /**
                 * Fills the create dialog with the values typed in a blank row, once its form is ready.
                 *
                 * @method onCreateFormReady
                 * @param layer {object} Event fired
                 * @param args {array} Event parameters (the form runtime)
                 */
                onCreateFormReady: function EntityDataGrid_onCreateFormReady(layer, args) {
                    var dialogId = this.id + CREATE_DIALOG_SUFFIX, prefill = this.createDialogPrefill,
                        runtime = args[1] != null ? args[1].runtime : null;
                    if (prefill == null || runtime == null || runtime.formId !== dialogId + FORM_SUFFIX) {
                        return;
                    }
                    this.createDialogPrefill = null;
                    for (var field in prefill) {
                        if (prefill.hasOwnProperty(field)) {
                            this._prefillCreateField(dialogId, field, prefill[field]);
                        }
                    }
                },

                /**
                 * Writes one value in the create dialog. An autocomplete keeps its value in a
                 * hidden input and is told to load the label of that value.
                 *
                 * @method _prefillCreateField
                 * @private
                 * @param dialogId {String} the id of the create dialog
                 * @param field {String} the form field name (prop_x, assoc_x_added)
                 * @param value {String} the value
                 */
                _prefillCreateField: function EntityDataGrid__prefillCreateField(dialogId, field, value) {
                    var suffixStart = field.length - ADDED_SUFFIX.length,
                        isAssociation = suffixStart > 0 && field.indexOf(ADDED_SUFFIX, suffixStart) === suffixStart,
                        fieldId = dialogId + FIELD_SEPARATOR + (isAssociation ? field.substring(0, suffixStart) : field),
                        picker = Dom.get(fieldId + (isAssociation ? ASSOCIATION_PICKER_SUFFIX : PROPERTY_PICKER_SUFFIX)), input = Dom.get(fieldId);
                    if (picker) {
                        picker.value = value;
                        Bubbling.fire(fieldId + PICKER_REFRESH_EVENT, value, this);
                    } else if (input) {
                        input.value = value;
                    }
                },

                /**
                 * Applies a refresh of the page to its rows when blank rows sit between them: the
                 * rows of the list and the total row are updated in place, in the order the
                 * repository gives them, and the blank rows are left as they are. A page that
                 * no longer holds the same number of items is replaced as a whole.
                 *
                 * @method _updateRowsAroundBlankRows
                 * @private
                 * @param sRequest {String} the request
                 * @param oResponse {Object} the parsed response
                 * @param oPayload {Object} the payload of the request
                 */
                _updateRowsAroundBlankRows: function EntityDataGrid__updateRowsAroundBlankRows(sRequest, oResponse, oPayload) {
                    var dataTable = this.widgets.dataTable, recordSet = dataTable.getRecordSet(), itemRecords = [], record;
                    for (var i = 0, ii = recordSet.getLength(); i < ii; i++) {
                        record = recordSet.getRecord(i);
                        if (!this.isBlankRow(record)) {
                            itemRecords.push(record);
                        }
                    }
                    if (itemRecords.length !== oResponse.results.length) {
                        dataTable.onDataReturnReplaceRows.call(dataTable, sRequest, oResponse, oPayload);
                        return;
                    }
                    for (var j = 0; j < itemRecords.length; j++) {
                        this._replaceRecord(itemRecords[j], oResponse.results[j]);
                    }
                    // As the DataTable does after updating its rows: total count and query id follow the response
                    dataTable._handleDataReturnPayload(sRequest, oResponse, oPayload);
                },

                _getColumnUrl: function(formId) {

                    var columnUrl = this.options.columnsUrl + "?itemType=" + encodeURIComponent(this._getItemType()) + "&list=" + encodeURIComponent(this._getDataListName()) + (formId != null ? "&formId=" + formId : "") + (this.options.siteId ? "&siteId=" + this.options.siteId : "")
                        + (this._getEntityType() != null ? "&entityType=" + encodeURIComponent(this._getEntityType()) : "")
                        + (this.options.entityNodeRef != null ? "&entityNodeRef=" + encodeURIComponent(this.options.entityNodeRef) : "")
                        + (this.options.columnPrefsScope != null ? "&prefsScope=" + encodeURIComponent(this.options.columnPrefsScope) : "");


                    var cacheTimeStamp = this.cacheTimeStamp

                    if (!cacheTimeStamp) {
                        cacheTimeStamp = this.services.localPreferences.get(COLUMN_CACHE_TIMESTAMP_PREF);
                    }

                    if (cacheTimeStamp && cacheTimeStamp != null) {
                        columnUrl = columnUrl + ("&noCache=" + cacheTimeStamp);
                    }

                    return columnUrl;
                },

                /**
                 * Populate filter form
                 */
                populateFilterForm: function EntityDataGrid_populateFilterForm() {
                    if (!this.isFilterFormLoaded) {
                        var listName = this._getDataListName();
                        this.isFilterFormLoaded = true;
                        var filterFormUrl = YAHOO.lang
                            .substitute(
                                Alfresco.constants.URL_SERVICECONTEXT + "module/entity-datagrid/filter/form?itemKind={itemKind}&siteId={siteId}&list={list}&itemId={itemId}&formId={formId}&submitType=json&showCancelButton=false&showCaption=false&showSubmitButton=false"
                                // the entity type picks the filter of the list as it is shown on that entity (filter-productSpecification)
                                + (this._getEntityType() != null ? "&entityType=" + encodeURIComponent(this._getEntityType()) : "") + ((this.options.entityNodeRef != null && this.options.entityNodeRef.length > 0) ? "&entityNodeRef=" + this.options.entityNodeRef
                                    : ""),
                                {
                                    itemKind: "type",
                                    itemId: this._getItemType(),
                                    formId: this.options.filterFormId != null ? this.options.filterFormId : "filter",
                                    siteId: this.options.siteId,
                                    list: listName
                                });

                        Alfresco.util.Ajax.request(
                            {
                                url: filterFormUrl,
                                dataObj:
                                {
                                    htmlid: this.id + "-filterForm"
                                },
                                successCallback:
                                {
                                    fn: this.onFilterFormTemplateLoaded,
                                    scope: this
                                },
                                failureCallback:
                                {
                                    fn: function() {
                                        this.isFilterFormLoaded = false;
                                        if (this.widgets.filterForm != null) {
                                            this.widgets.filterForm.set("disabled", true);
                                        }
                                    },
                                    scope: this
                                },
                                scope: this,
                                execScripts: true
                            });
                    }
                },
                /**
                 * Event callback when filtr template has been loaded
                 * 
                 * @method onFilterFormTemplateLoaded
                 * @param response
                 *            {object} Server response from load
                 *            template XHR request
                 */
                onFilterFormTemplateLoaded: function EntityDataGrid_onFilterFormTemplateLoaded(response) {
                    Dom.get(this.id + "-filterform").innerHTML = response.serverResponse.responseText;
                    if (this.widgets.filterForm != null) {
                        this.widgets.filterForm.set("disabled", false);
                    }

                },

                onFilterFormSubmit: function EntityDataGrid_onFilterFormSubmit() {
                    Bubbling.fire(this.scopeId + "changeFilter",
                        {
                            filterOwner: this.id,
                            filterId: "filterform",
                            filterData: YAHOO.lang.JSON.stringify(
                                this.cleanFilterData(this.formsFilterRuntime.getFormData())).replace(/\|/g,
                                    "$ML$")
                        });

                    this.widgets.filterForm.getMenu().hide();

                },

                onFilterFormClear: function EntityDataGrid_onFilterFormClear() {
                    this.onChangeFilter(null, [null, { filterOwner: this.id, filterId: "all" }]);

                    this.formsFilterRuntime.reset();

                    // Object pickers (associations, including cm:authority) keep their own
                    // selection state and rendered list, which a native form reset leaves
                    // untouched. Clear them first: redrawing a picker also rewrites its hidden
                    // input, which would otherwise undo the defaults restored just below.
                    this.clearFilterObjectFinders(this.formsFilterRuntime.form);

                    var hiddenFields = YAHOO.util.Selector.query('input[type=hidden]', this.formsFilterRuntime.form);
                    for (var j = 0; j < hiddenFields.length; j++) {
                        if (hiddenFields[j].getAttribute("data-default") !== null) {
                            hiddenFields[j].value = hiddenFields[j].getAttribute("data-default");
                        } else {
                            hiddenFields[j].value = "";
                        }
                    }


                    this.widgets.filterForm.getMenu().hide();
                },

                /**
                 * Empties every object picker of the filter form (associations, including
                 * cm:authority). Resetting the selection then firing "renderCurrentValue" lets
                 * each picker redraw its own current values and sync its hidden input, exactly
                 * as Alfresco.ObjectFinder does on its own "remove all" action.
                 *
                 * @method clearFilterObjectFinders
                 * @param form {HTMLElement} the filter form element
                 */
                clearFilterObjectFinders: function EntityDataGrid_clearFilterObjectFinders(form) {
                    if (form == null) {
                        return;
                    }
                    var containers = YAHOO.util.Selector.query('div.object-finder', form);
                    for (var i = 0; i < containers.length; i++) {
                        var finder = Alfresco.util.ComponentManager.get(containers[i].id);
                        if (finder == null) {
                            continue;
                        }
                        finder.selectedItems = {};
                        finder.singleSelectedItem = null;
                        Bubbling.fire("renderCurrentValue", { eventGroup: finder });
                    }
                },

                cleanFilterData: function EntityDataGrid_cleanFilterData(formData) {
                    var ret = {};
                    if (formData != null) {
                        for (var key in formData) {
                            if (formData[key].length > 0) {
                                ret[key] = formData[key];
                            }
                        }
                    }
                    return ret;
                },
                /**
                 * Event handler called when the
                 * "onBeforeFormRuntimeInit" event is received.
                 * 
                 * @method onBeforeFormRuntimeInit
                 * @param layer
                 *            {String} Event type
                 * @param args
                 *            {Object} Event arguments
                 * 
                 * <pre>
                 *    args.[1].runtime: Alfresco.forms.Form instance
                 * </pre>
                 */
                onBeforeFormRuntimeInit: function ExtDataGrid_onBeforeFormRuntimeInit(layer, args) {
                    // Get filter form runtime


                    if (this.formsFilterRuntime == null && args[1].eventGroup == this.id + "-filterForm-form") {
                        var me = this;
                        this.formsFilterRuntime = args[1].runtime;
                        this.formsFilterRuntime.validations = [];
                        this.formsFilterRuntime.ajaxSubmit = true;
                        this.formsFilterRuntime._submitInvoked = function() { me.onFilterFormSubmit(); return false; };
                    }

                },

                /**
                 * Data List column definitions returned from the
                 * Repository
                 * 
                 * @method onDatalistColumns
                 * @param response
                 *            {Object} Ajax data structure
                 */
                onDatalistColumns: function EntityDataGrid_onDatalistColumns(response, obj) {
                    if (obj != null && obj.listToken !== this.activeListToken) {
                        // Late answer for a list the user already left: rebuilding the grid here
                        // would show the previous list's columns under the current list's rows.
                        return;
                    }

                    this.columnsRetried = false;
                    this.datalistColumns = response.json.columns;
                    // Set-up YUI History Managers and Paginator
                    this._setupHistoryManagers();
                    // DataSource set-up and event registration
                    this._setupDataSource();
                    // DataTable set-up and event registration
                    this._setupDataTable();
                    // Hide "no list" message
                    Dom.addClass(this.id + "-selectListMessage", "hidden");
                    if (this.widgets.newRowButton != null) {
                        this.widgets.newRowButton.set("disabled", false);
                    }

                    if (this.widgets.filterForm != null) {
                        this.widgets.filterForm.set("disabled", false);
                    }

                    Bubbling.fire(this.scopeId + "onDatalistColumnsReady",
                        {
                            entityDatagrid: this
                        });


                    if (this.options.useHistoryManager) {
                        // Continue only when History Manager fires its
                        // onReady
                        // event
                        YAHOO.util.History.onReady(this.onHistoryManagerReady, this, true);
                    } else {
                        this.onHistoryManagerReady.call(this);
                    }
                },

                /**
                 * History Manager set-up and event registration
                 * 
                 * @method _setupHistoryManagers
                 */
                _setupHistoryManagers: function EntityDataGrid__setupHistoryManagers() {
                    /**
                     * YUI History - filter
                     */
                    var bookmarkedFilter = YAHOO.util.History.getBookmarkedState(this.scopeId + "filter");
                    bookmarkedFilter = bookmarkedFilter === null ? "all"
                        : (YAHOO.env.ua.gecko > 0) ? bookmarkedFilter : window.escape(bookmarkedFilter);

                    try {
                        while (bookmarkedFilter != (bookmarkedFilter = decodeURIComponent(bookmarkedFilter))) {
                        }
                    }
                    catch (e1) {
                        // Catch "malformed URI sequence" exception
                    }

                    var fnDecodeBookmarkedFilter = function EntityDataGrid_fnDecodeBookmarkedFilter(strFilter) {
                        var filters = strFilter.split("|"), filterObj =
                        {
                            filterId: window.unescape(filters[0] || ""),
                            filterData: window.unescape((filters[1] || "")).replace(/\$ML\$/g, "|")
                        };

                        filterObj.filterOwner = Alfresco.util.FilterManager.getOwner(filterObj.filterId);
                        return filterObj;
                    };

                    this.options.initialFilter = fnDecodeBookmarkedFilter(bookmarkedFilter);

                    // Register History Manager filter update callback
                    YAHOO.util.History.register(this.scopeId + "filter", bookmarkedFilter,
                        function EntityDataGrid_onHistoryManagerFilterChanged(newFilter) {
                            // Firefox fix
                            if (YAHOO.env.ua.gecko > 0) {
                                newFilter = window.unescape(newFilter);
                            }
                            this.queryExecutionId = null;
                            this._updateDataGrid.call(this,
                                {
                                    filter: fnDecodeBookmarkedFilter(newFilter)
                                });
                        }, null, this);

                    if (this.options.initHistoryManager && this.options.useHistoryManager) {
                        try {
                            YAHOO.util.History.initialize("yui-history-field", "yui-history-iframe");
                        }
                        catch (e2) {
                            /*
                             * The only exception that gets thrown here
                             * is when the browser is not supported
                             * (Opera, or not A-grade)
                             */
                            var obj = args[1];
                            if ((obj !== null) && (obj.entityDataGridModule !== null)) {
                                obj.entityDataGridModule.onHistoryManagerReady();
                            }
                        }
                    }
                    else {
                        Bubbling.fire("dataGridReady",
                            {
                                entityDataGridModule: this
                            });

                    }

                },
                /**
                 * DataGrid View Filter changed event handler
                 * 
                 * @method onFilterChanged
                 * @param layer
                 *            {object} Event fired (unused)
                 * @param args
                 *            {array} Event parameters (new filterId)
                 */
                onFilterChanged: function EntityDataGrid_onFilterChanged(layer, args) {
                    var obj = args[1];
                    if ((obj !== null) && (obj.filterId !== null)) {
                        obj.filterOwner = obj.filterOwner || Alfresco.util.FilterManager.getOwner(obj.filterId);

                        // Should be a filterId in the arguments
                        this.currentFilter = Alfresco.util.cleanBubblingObject(obj);
                    }
                },

                /**
                 * DataSource set-up and event registration
                 * 
                 * @method _setupDataSource
                 * @protected
                 */
                _setupDataSource: function EntityDataGrid__setupDataSource() {
                    var me = this;

                    this.dataRequestFields = [];
                    this.dataResponseFields = [];
                    for (var i = 0, ii = this.datalistColumns.length; i < ii; i++) {
                        var column = this.datalistColumns[i], columnName = column.name.replace(":", "_"), fieldLookup = (column.type == "property" ? "prop"
                            : "assoc");

                        if ((column.dataType == "nested" || column.dataType == "nested_column") && column.columns) {
                            fieldLookup = "dt";
                            fieldLookup += "_" + columnName;
                            for (var j = 0; j < column.columns.length; j++) {
                                var nestedColumn = column.columns[j];
                                columnName += "|" + nestedColumn.name.replace(":", "_");
                            }

                        }
                        else {
                            fieldLookup += "_" + columnName;
                        }

                        this.dataRequestFields.push(columnName);
                        this.dataResponseFields.push(fieldLookup);
                        this.datalistColumns[fieldLookup] = column;
                    }

                    // DataSource definition
                    this.widgets.dataSource = new YAHOO.util.DataSource(me._getDataUrl(),
                        {
                            connMethodPost: me.options.postMethod,
                            responseType: YAHOO.util.DataSource.TYPE_JSON,
                            responseSchema:
                            {
                                resultsList: "items",
                                metaFields:
                                {
                                    startIndex: "startIndex",
                                    totalRecords: "totalRecords",
                                    queryExecutionId: "queryExecutionId",
                                    warnings: "warnings"
                                }
                            }
                        });

                    if (me.options.postMethod) {
                        this.widgets.dataSource.connMgr.setDefaultPostHeader(Alfresco.util.Ajax.JSON);
                    }

                    // Intercept data returned from data webscript to
                    // extract
                    // custom metadata
                    this.widgets.dataSource.doBeforeCallback = function EntityDataGrid_doBeforeCallback(
                        oRequest, oFullResponse, oParsedResponse) {
                        // Container userAccess event
                        var permissions = oFullResponse.metadata.parent.permissions;
                        me.canCreateRows = !!(permissions && permissions.userAccess && permissions.userAccess.create);
                        if (permissions && permissions.userAccess) {
                            Bubbling.fire(me.scopeId + "userAccess",
                                {
                                    userAccess: permissions.userAccess
                                });
                        }

                        return oParsedResponse;
                    };
                },

                _getDataListName: function() {
                    return this.datalistMeta.name != null ? this.datalistMeta.name
                        : this.options.list;
                },

                /**
                 * Gives the preference path the column choices of an item type are saved to: under
                 * the entity type carrying the list when it is known, under the item type alone otherwise.
                 */
                _getColumnPrefsPath: function EntityDataGrid__getColumnPrefsPath(itemType) {
                    var path = COLUMN_PREFS_ROOT + (this.options.columnPrefsScope != null ? "." + this.options.columnPrefsScope : ""),
                        entityType = this._getEntityType();
                    if (entityType != null && COLUMN_PREFS_ENTITY_TYPE_PATTERN.test(entityType)) {
                        path += "." + COLUMN_PREFS_ENTITY_TYPE_SEGMENT + "." + entityType.replace(":", "_");
                    }
                    return path + "." + itemType.replace(":", "_");
                },

                _getEntityType: function() {
                    if (this.entity != null) {
                        return this.entity.type;
                    }
                    return this.options.entityType != null && this.options.entityType.length > 0 ? this.options.entityType : null;
                },

                _getItemType: function() {
                    return this.options.itemType != null ? this.options.itemType
                        : this.datalistMeta.itemType;
                },

                _getDataUrl: function() {
                    var listNodeRef = this.datalistMeta.nodeRef != null ? new Alfresco.util.NodeRef(
                        this.datalistMeta.nodeRef) : null;
                    return this.options.dataUrl + (listNodeRef != null ? listNodeRef.uri : "") + ((this.options.entityNodeRef != null && this.options.entityNodeRef.length > 0) ? "?entityNodeRef=" + this.options.entityNodeRef + "&"
                        : "?") + "itemType=" + encodeURIComponent(this._getItemType()) + "&dataListName=" + encodeURIComponent(this._getDataListName()) + "&pageSize=" + encodeURIComponent(this._getPageSize()) + "&site=" + this.options.siteId + this._buildSortParam() + this.options.extraDataParams + "&readOnly=" + this.options.readOnly;
                },

                /**
                 * Tells the user that the rows are incomplete, for instance when a filter on a linked entity
                 * matched more entities than the repository looks for. The repository only sends the warnings
                 * when it runs the search, not when the next rows are read from the same results.
                 *
                 * @param warnings {Array} code, fieldTitle, criteria and limit of each warning, may be undefined
                 */
                _showSearchWarnings: function(warnings) {
                    if (!YAHOO.lang.isArray(warnings) || warnings.length === 0) {
                        return;
                    }
                    var texts = [];
                    for (var i = 0; i < warnings.length; i++) {
                        texts.push(this.msg(SEARCH_WARNING_MSG_PREFIX + warnings[i].code, warnings[i].limit, warnings[i].fieldTitle,
                            warnings[i].criteria));
                    }
                    Alfresco.util.PopupManager.displayMessage({
                        text: texts.join(SEARCH_WARNING_SEPARATOR),
                        displayTime: SEARCH_WARNING_DISPLAY_TIME
                    });
                },

                /**
                 * Number of rows asked to the repository: the first load, then more as the list is scrolled.
                 */
                _getPageSize: function() {
                    return this.pageSize != null ? this.pageSize : this._getDefaultPageSize();
                },

                /**
                 * Page size configured in the share configuration (EntityDataLists / page-sizes),
                 * for this list or else for the whole instance.
                 *
                 * @param key {string} a list name, or GLOBAL_PAGE_SIZE_KEY
                 * @return {number|null} the configured page size, if any
                 */
                _getConfiguredPageSize: function(key) {
                    var configured = beCPG.constants != null ? beCPG.constants.DATAGRID_PAGE_SIZES : null;
                    return (configured != null && key != null) ? toPageSize(configured[key]) : null;
                },

                /**
                 * Default page size: the one configured for the list, else the one the component
                 * asked for, else the one configured for the instance.
                 */
                _getDefaultPageSize: function() {
                    var listPageSize = this._getConfiguredPageSize(this._getDataListName());
                    if (listPageSize != null) {
                        return listPageSize;
                    }
                    if (this.options.pageSize !== DEFAULT_PAGE_SIZE) {
                        return this.options.pageSize;
                    }
                    var globalPageSize = this._getConfiguredPageSize(GLOBAL_PAGE_SIZE_KEY);
                    return globalPageSize != null ? globalPageSize : DEFAULT_PAGE_SIZE;
                },

                /**
                 * DataTable set-up and event registration
                 * 
                 * @method _setupDataTable
                 * @protected
                 */
                _setupDataTable: function EntityDataGrid__setupDataTable() {

                    var me = this;

                    // YUI DataTable column definitions
                    var columnDefinitions = [
                        {
                            key: "nodeRef",
                            label: this.fnRenderCellSelectedHeader(),
                            sortable: false,
                            formatter: this.fnRenderCellSelected(),
                            className: "sticky",
                            width: 16
                        }];

                    if (this.options.showThumbnails) {
                        columnDefinitions.push({
                            key: "thumbnail",
                            label: "",
                            sortable: false,
                            formatter: this.fnRenderCellThumbnail(),
                            width: 100
                        }

                        );
                    }


                    delete me.widgets.itemSelect;


                    function createColumnDef(columnKey, column, sticky) {
                        var hidden = column.label == "hidden" || (beCPG.util.contains(
                            me.options.hiddenOnlyColumns, columnKey));

                        var colDef = {
                            key: columnKey,
                            label: column.label == "hidden" ? "" : column.label,
                            hidden: hidden,
                            sortable: (column.type == "property" || column.type == "association"),
                            sortOptions:
                            {
                                field: column.formsName,
                                sortFunction: me.rendererHelper.getSortFunction()
                            },
                            formatter: me.rendererHelper.getCellFormatter(me),
                            editor: me.options.saveFieldUrl != null ? me.rendererHelper.getCellEditor(
                                me, column, me.options.saveFieldUrl) : null
                        };


                        if (sticky && !hidden) {
                            colDef.className = STICKY_CELL_CLASS;
                        } else if (me._isNumberColumn(column)) {
                            colDef.className = NUMBER_COLUMN_CLASS;
                        }


                        if (column.options != null) {
                            try {
                                var joptions = YAHOO.lang.JSON.parse(
                                    column.options);
                                /* Syntax example
                                    {maxAutoWidth:100,resizeable:true,minWidth:150}
                                */
                                if (joptions) {
                                    for (var key in joptions) {
                                        colDef[key] = joptions[key];
                                    }
                                }
                            } catch (e) {
                                console.log("ERROR cannot parse options: " + column.options)
                            }
                        } else if (hidden) {
                            colDef.width = 0;
                        }
                        if (!hidden) {
                            me._applyColumnWidth(colDef, columnKey, storedWidths);
                        }
                        return colDef;

                    }

                    var storedWidths = this._readColumnWidths();

                    // Only the first displayed column is sticky: a hidden one leaves its turn to the next
                    var sticky = true, isStickyTaken = function() {
                        return columnDefinitions[columnDefinitions.length - 1].className === STICKY_CELL_CLASS;
                    };

                    for (var i = 0, ii = this.datalistColumns.length; i < ii; i++) {
                        var column = this.datalistColumns[i];
                        var key = this.dataResponseFields[i];
                        if ((this.options.hiddenColumns.length < 1 || !beCPG.util.contains(
                            this.options.hiddenColumns, key)) && column.label != "datasource") {
                            if (column.dataType == "nested_column") {
                                for (var j = 0; j < column.columns.length; j++) {
                                    var nestedColumn = column.columns[j];
                                    if (nestedColumn.label != "datasource") {
                                        columnDefinitions.push(createColumnDef("nested_" + key + "|" + (nestedColumn.type == "property" ? "prop"
                                            : "assoc") + "_" + nestedColumn.name.replace(":", "_"), nestedColumn, sticky));
                                        sticky = sticky && !isStickyTaken();
                                    }
                                }
                            } else {
                                columnDefinitions.push(createColumnDef(key, column, sticky));
                                sticky = sticky && !isStickyTaken();
                            }
                        }
                    }

                    // var isThemeBecpg = Dom.hasClass("Share", "yui-skin-becpg");

                    // Add actions as last column
                    columnDefinitions.push(
                        {
                            key: "actions",
                            label: this.fnRenderCellActionsHeader(),
                            sortable: false,
                            formatter: this.fnRenderCellActions(),
                            width: 60
                        });

                    delete me.widgets.columnConfigurer;

                    // DataTable definition

                    if (!YAHOO.widget.GroupedDataTable) {
                        YAHOO.widget.GroupedDataTable = YAHOO.widget.DataTable;
                    }

                    var dataTableOptions =
                    {
                        initialLoad: false,
                        dynamicData: false,
                        "MSG_EMPTY": this.msg("message.empty"),
                        "MSG_ERROR": this.msg("message.error"),
                        "MSG_NOGROUP": this.msg("message.nogroup"),
                        "MSG_SORTASC": this.msg("message.sortasc"),
                        "MSG_SORTDESC": this.msg("message.sortdesc"),
                        paginator: null,
                        groupBy: this.options.groupBy,
                        groupFormater: this.options.groupFormater,
                        formatRow: this.rowFormatter

                    };

                    if (this.options.saveFieldUrl != null) {
                        dataTableOptions.selectionMode = "singlecell";
                    }

                    this.widgets.dataTable = new YAHOO.widget.GroupedDataTable(this.id + "-grid",
                        columnDefinitions, this.widgets.dataSource, dataTableOptions);

                    toggleClass(this.id + "-grid", EXCEL_MODE_CLASS, this.isExcelMode());
                    this._listenToScroll();
                    this.widgets.dataTable.subscribe(COLUMN_RESIZE_EVENT, this._onColumnResize, this, true);

                    // Update totalRecords with value from server
                    this.widgets.dataTable.handleDataReturnPayload = function EntityDataGrid_handleDataReturnPayload(
                        oRequest, oResponse, oPayload) {
                        if (me.options.usePagination && me.currentSort != null) {
                            me.widgets.dataTable.set("sortedBy", { key: me.currentSort, dir: me.currentSortDir });
                        }
                        me.totalRecords = oResponse.meta.totalRecords;
                        me.queryExecutionId = oResponse.meta.queryExecutionId;
                        me._showSearchWarnings(oResponse.meta.warnings);
                        return oResponse.meta;
                    };

                    // Override abstract function within DataTable to
                    // set
                    // custom error message
                    this.widgets.dataTable.doBeforeLoadData = function EntityDataGrid_doBeforeLoadData(
                        sRequest, oResponse, oPayload) {
                        if (!oResponse || oResponse.error) {
                            try {
                                var response = YAHOO.lang.JSON.parse(oResponse.responseText);
                                me.widgets.dataTable.set("MSG_ERROR", response.message);
                            }
                            catch (e) {
                                me._setDefaultDataTableErrors(me.widgets.dataTable);
                            }
                        }

                        // We don't get an renderEvent for an empty
                        // recordSet,
                        // but we'd like one anyway
                        if (oResponse.results.length === 0) {
                            this.fireEvent("renderEvent",
                                {
                                    type: "renderEvent"
                                });
                        }

                        // Must return true to have the "Loading..."
                        // message
                        // replaced by the error message
                        return true;
                    };

                    // Override default function so the "Loading..."
                    // message is
                    // suppressed
                    this.widgets.dataTable.doBeforeSortColumn = function DataGrid_doBeforeSortColumn(oColumn,
                        sSortDir) {

                        if (!me.options.localSort
                            && oColumn.key.indexOf("assoc_") != 0
                            && oColumn.key.indexOf("prop_bcpg_dynamicCharactColumn") != 0) {
                            if (oColumn.key.indexOf("prop_") == 0) {
                                me.currentSort = oColumn.key;
                                me.currentSortDir = sSortDir;
                                me.currentPage = 1;
                                me.pageSize = null;
                                me.queryExecutionId = null;
                                me._updateDataGrid.call(me);
                                return false;
                            } else {
                                me.currentSort = null;
                                return true;
                            }
                        } else {

                            me.currentSort = null;

                            // Change when dynamic sort

                            var oSortedBy = this.get("sortedBy") || {};
                            var bSorted = (oSortedBy.key === oColumn.key) ? true : false;

                            // Is there a custom sort handler function
                            // defined?
                            var sortFnc = (oColumn.sortOptions && YAHOO.lang
                                .isFunction(oColumn.sortOptions.sortFunction)) ?
                                // Custom sort function
                                oColumn.sortOptions.sortFunction : null;

                            // Sort the Records
                            if (!bSorted || sortFnc) {
                                // Default sort function if necessary
                                sortFnc = sortFnc || this.get("sortFunction");
                                // Get the field to sort
                                var sField = (oColumn.sortOptions && oColumn.sortOptions.field) ? oColumn.sortOptions.field
                                    : oColumn.field;

                                // Sort the Records
                                this._oRecordSet.sortRecords(sortFnc,
                                    ((sSortDir == YAHOO.widget.DataTable.CLASS_DESC) ? true : false), sField);
                            }
                            // Just reverse the Records
                            else {
                                this._oRecordSet.reverseRecords();
                            }

                            me._keepBlankRowsLast();

                            // Update UI via sortedBy
                            this.render();
                            this.set("sortedBy",
                                {
                                    key: oColumn.key,
                                    dir: sSortDir,
                                    column: oColumn
                                });

                            return false;
                        }

                    };

                    // File checked handler
                    this.widgets.dataTable.subscribe("checkboxClickEvent", function(e) {
                        var id = e.target.value;
                        this.selectedItems[id] = e.target.checked;
                        if (!e.target.checked) {
                            this.allPages = false;
                        }
                        Bubbling.fire(this.scopeId + "selectedItemsChanged");
                    }, this, true);


                    // Rendering complete event handler
                    this.widgets.dataTable.subscribe("renderEvent", function() {


                        if (this.widgets.columnConfigurer == null) {
                            this.widgets.columnConfigurer = Alfresco.util.createYUIButton(this, me.timeStampId + "columns-confButton",
                                this.onActionColumnConf);

                        }

                        this._applyDeferredColumnChanges();

                        // Item Select menu button
                        if (this.widgets.itemSelect == null) {
                            this.widgets.itemSelect = Alfresco.util.createYUIButton(this, me.timeStampId + "itemSelect-button",
                                this.onItemSelect,
                                {
                                    type: "menu",
                                    menu: me.timeStampId + "itemSelect-menu",
                                    disabled: false
                                });

                            this.widgets.itemSelect.set("title", this.msg(SELECT_MENU_MSG));

                            // Enable item select menu
                            Dom.removeClass(me.id + "-" + me.timeStampId + "itemSelect-div", "hidden");


                        }

                        // IE6 fix for long filename rendering issue
                        if (YAHOO.env.ua.ie < 7) {
                            var ie6fix = this.widgets.dataTable.getTableEl().parentNode;
                            ie6fix.className = ie6fix.className;
                        }

                        for (var i = 0, j = this.extraAfterDataGridUpdate.length; i < j; i++) {
                            this.extraAfterDataGridUpdate[i].call(this);
                        }

                        // Deferred functions specified?
                        for (var i = 0, j = this.afterDataGridUpdate.length; i < j; i++) {
                            this.afterDataGridUpdate[i].call(this);
                        }
                        this.afterDataGridUpdate = [];

                        this._fitGridToViewport();
                        this._fitPivotColumn();
                        this._offsetStickyColumn();
                        this._markSortableGrid();
                        this._updateRowCount();
                        this._restoreGridScrollLeft();
                        // A list shorter than the screen has no end to scroll to
                        this._loadMoreRowsAtListEnd();
                        // The rows were drawn again, their cells may show other items
                        if (!this.widgets.dataTable.getCellEditor()) {
                            this._clearActiveCell();
                        }
                        // Deferred: an empty list fires this event before its rows are replaced
                        YAHOO.lang.later(0, this, this._ensureBlankRows);

                    }, this, true);

                    // Enable row highlighting
                    this.widgets.dataTable.subscribe("rowMouseoverEvent", this.onEventHighlightRow, this, true);
                    this.widgets.dataTable.subscribe(CELL_MOUSEOVER_EVENT, this._showCutPivotName, this, true);
                    this.widgets.dataTable
                        .subscribe("rowMouseoutEvent", this.onEventUnhighlightRow, this, true);

                    // Editor
                    if (this.options.saveFieldUrl != null) {

                        var showCellEditor = function(oArgs) {

                            var elTarget = oArgs.target;

                            var elTargetCell = me.widgets.dataTable.getTdEl(elTarget);
                            if (elTargetCell) {
                                var elCell = me.widgets.dataTable.getTdEl(elTargetCell);

                                if (Dom.hasClass(elCell, YAHOO.widget.DataTable.CLASS_SELECTED)) {
                                    me.widgets.dataTable.onEventShowCellEditor(oArgs);
                                }
                            }

                        };

                        this.widgets.dataTable.subscribe("cellClickEvent", function(oArgs) {

                            var column = me.widgets.dataTable.getColumn(oArgs.target);

                            if (me.isExcelMode() && me._isLinkClick(oArgs.event)) {
                                me._setActiveCell(oArgs.target);
                            } else if (me.isExcelMode() && column.editor != null) {
                                me._openCellEditorAtEnd(oArgs.target);
                            } else if (me.isExcelMode()) {
                                me._clearActiveCell();
                            } else if (column.editor != null) {
                                me.widgets.dataTable.focus();
                                showCellEditor(oArgs);
                                me.widgets.dataTable.onEventSelectCell(oArgs);
                            }

                        });
                        this.widgets.dataTable.subscribe("tbodyKeyEvent", function(oArgs) {
                            var nKey = Event.getCharCode(oArgs.event);

                            if (!me.isExcelMode() && ((nKey > 47 && nKey < 90) || (nKey > 95 && nKey < 106))) {
                                showCellEditor(
                                    {
                                        target: this.getLastSelectedCell()
                                    });

                            }

                        });

                        this.widgets.dataTable.subscribe("cellSelectEvent",
                            this.widgets.dataTable.clearTextSelection);

                        if (this.isExcelMode()) {
                            this._setupActiveCell();
                        }
                    }

                    if (this.options.sortable) {

                        var ddGroup = "group-" + me.id;

                        // ////////////////////////////////////////////////////////////////////////////
                        // Create DD Event
                        // ////////////////////////////////////////////////////////////////////////////
                        me.widgets.dataTable.dtdTargets = {};

                        var onRowSelect = function(ev) {
                            if (me.widgets.dataTable.getRecord(Event.getTarget(ev)) != null) {
                                var userAccess = me.widgets.dataTable.getRecord(Event.getTarget(ev)).getData(
                                    "permissions").userAccess;
                                if (userAccess.sort) {

                                    var par = me.widgets.dataTable.getTrEl(Event.getTarget(ev)), destIndex = null, ddRow = new YAHOO.util.DDProxy(
                                        par.id, ddGroup), proxyEl = null, srcEl = null, destEl = null;

                                    ddRow.handleMouseDown(ev.event);

                                    /**
                                     * Once we start dragging a row, we
                                     * make the proxyEl look like the
                                     * src Element. We get also cache
                                     * all the data related to the row
                                     * 
                                     * @return void
                                     * @static
                                     * @method startDrag
                                     */
                                    ddRow.startDrag = function() {
                                        proxyEl = this.getDragEl();
                                        srcEl = this.getEl();
                                        srcIndex = srcEl.sectionRowIndex;

                                        // Make the proxy look like the
                                        // source element
                                        Dom.setStyle(srcEl, "visibility", "hidden");
                                        proxyEl.innerHTML = "<table><tbody>" + srcEl.innerHTML + "</tbody></table>";
                                    };

                                    /**
                                     * Once we end dragging a row, we
                                     * swap the proxy with the real
                                     * element.
                                     * 
                                     * @param x :
                                     *            The x Coordinate
                                     * @param y :
                                     *            The y Coordinate
                                     * @return void
                                     * @static
                                     * @method endDrag
                                     */
                                    ddRow.endDrag = function(x, y) {
                                        Dom.setStyle(proxyEl, "visibility", "hidden");
                                        Dom.setStyle(srcEl, "visibility", "");

                                        if (me.options.sortUrl) {
                                            var destRecord = me.widgets.dataTable.getRecord(destIndex);
                                            if (me.isBlankRow(destRecord)) {
                                                // No item to sort against: the row goes back where it was dragged from
                                                me.widgets.dataTable.render();
                                            } else if (destRecord != null) {
                                                dstData = destRecord.getData();
                                                srcData = me.widgets.dataTable.getRecord(srcEl).getData();

                                                if (dstData && srcData) {

                                                    var url = me.options.sortUrl + "/" + dstData.nodeRef
                                                        .replace(":/", "") + "?selectedNodeRefs=" + srcData.nodeRef;

                                                    Alfresco.util.Ajax
                                                        .jsonPost(
                                                            {
                                                                url: url,
                                                                successCallback:
                                                                {
                                                                    fn: function EntityDataGrid_onActionEdit_refreshFailure(
                                                                        response) {
                                                                        me.queryExecutionId = null;

                                                                        me._updateDataGrid.call(me,
                                                                            {
                                                                                page: me.currentPage
                                                                            });
                                                                    },
                                                                    scope: this
                                                                },
                                                                failureCallback:
                                                                {
                                                                    fn: function EntityDataGrid_onActionEdit_refreshFailure(
                                                                        response) {
                                                                        Alfresco.util.PopupManager
                                                                            .displayMessage(
                                                                                {
                                                                                    text: me
                                                                                        .msg("message.details.failure")
                                                                                });
                                                                    },
                                                                    scope: this
                                                                }
                                                            });
                                                }
                                            }

                                        }

                                    };

                                    /**
                                     * @param e :
                                     *            The drag event
                                     * @param id :
                                     *            The id of the row
                                     *            being dragged
                                     * @return void
                                     * @static
                                     * @method onDragOver
                                     */
                                    ddRow.onDragOver = function(e, id) {
                                        // Reorder rows as user drags
                                        destEl = Dom.get(id);

                                        if (destEl != null && destEl.nodeName.toLowerCase() === "tr") {
                                            destIndex = destEl.sectionRowIndex;
                                            Dom.addClass(id, "elementDragOverHighlight");
                                        }
                                    };

                                    /**
                                     * @param e :
                                     *            The drag event
                                     * @param id :
                                     *            The id of the row
                                     *            being dragged
                                     * @return void
                                     * @static
                                     * @method onDragOver
                                     */
                                    ddRow.onDragOut = function(e, id) {
                                        // Reorder rows as user drags
                                        var tmp = Dom.get(id);

                                        if (tmp != null && tmp.nodeName.toLowerCase() === "tr") {
                                            Dom.removeClass(id, "elementDragOverHighlight");
                                        }
                                    };

                                }
                            }
                        };

                        this.widgets.dataTable.subscribe('cellMousedownEvent', onRowSelect);

                        // ////////////////////////////////////////////////////////////////////////////
                        // Create DDTarget instances when new row is
                        // added
                        // ////////////////////////////////////////////////////////////////////////////
                        this.widgets.dataTable.subscribe("rowAddEvent", function(e) {
                            if (e.record) {
                                var id = e.record.getId();
                                me.widgets.dataTable.dtdTargets[id] = new YAHOO.util.DDTarget(id, ddGroup);
                            }
                        });

                        // ////////////////////////////////////////////////////////////////////////////
                        // Delete DDTarget instances when row is deleted
                        // ////////////////////////////////////////////////////////////////////////////
                        this.widgets.dataTable.subscribe("rowDeleteEvent", function(e) {
                            if (e.record) {
                                var id = e.record.getId();
                                me.widgets.dataTable.dtdTargets[id].unreg();
                                delete me.widgets.dataTable.dtdTargets[id];
                            }
                        });

                    }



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
                onItemSelect: function EntityDataGrid_onItemSelect(sType, aArgs, p_obj) {
                    var domEvent = aArgs[0], eventTarget = aArgs[1];

                    // Select based upon the className of the clicked
                    // item
                    this.selectItems(Alfresco.util.findEventClass(eventTarget));
                    Event.preventDefault(domEvent);
                },

                /**
                 * Custom event handler to highlight row.
                 * 
                 * @method onEventHighlightRow
                 * @param oArgs.event
                 *            {HTMLEvent} Event object.
                 * @param oArgs.target
                 *            {HTMLElement} Target element.
                 */
                onEventHighlightRow: function EntityDataGrid_onEventHighlightRow(oArgs) {

                    // Call through to get the row highlighted by YUI
                    this.widgets.dataTable.onEventHighlightRow.call(this.widgets.dataTable, oArgs);

                    // elActions is the element id of the active table
                    // cell
                    // where we'll inject the actions
                    var elActions = Dom.get(this.id + "-actions-" + oArgs.target.id);

                    // Inject the correct action elements into the
                    // actionsId
                    // element
                    if (elActions && elActions.firstChild === null) {

                        // Clone the actionSet template node from the
                        // DOM
                        var record = this.widgets.dataTable.getRecord(oArgs.target.id), clone = Dom.get(
                            this.id + "-actionSet").cloneNode(true);

                        // Token replacement
                        clone.innerHTML = YAHOO.lang.substitute(window.unescape(clone.innerHTML), this
                            .getActionUrls(record));

                        // Generate an id
                        clone.id = elActions.id + "_a";

                        // Simple view by default
                        Dom.addClass(clone, "simple");

                        // Trim the items in the clone depending on the
                        // user's
                        // access
                        var userAccess = record.getData("permissions").userAccess, actionLabels = record
                            .getData("actionLabels") || {};

                        // Inject the current filterId to allow
                        // filter-scoped
                        // actions
                        userAccess["filter-" + this.currentFilter.filterId] = true;

                        // Remove any actions the user doesn't have
                        // permission
                        // for
                        var actions = YAHOO.util.Selector.query("div", clone), action, aTag, spanTag, actionPermissions, aP, i, ii, j, jj;

                        for (i = 0, ii = actions.length; i < ii; i++) {
                            action = actions[i];
                            aTag = action.firstChild;
                            spanTag = aTag.firstChild;
                            if (spanTag && actionLabels[action.className]) {
                                spanTag.innerHTML = $html(actionLabels[action.className]);
                            }

                            if (aTag.rel !== "") {
                                actionPermissions = aTag.rel.split(",");
                                for (j = 0, jj = actionPermissions.length; j < jj; j++) {
                                    aP = actionPermissions[j];
                                    // Support "negative" permissions
                                    if ((aP.charAt(0) == "~") ? !!userAccess[aP.substring(1)] : !userAccess[aP]) {
                                        clone.removeChild(action);
                                        break;
                                    }
                                }
                            }
                        }

                        // Need the "More >" container?
                        var splitAt = this.options.splitActionsAt;
                        actions = YAHOO.util.Selector.query("div", clone);
                        if (actions.length > splitAt) {
                            var moreContainer = Dom.get(this.id + "-moreActions").cloneNode(true);
                            var containerDivs = YAHOO.util.Selector.query("div", moreContainer);
                            // Insert the two necessary DIVs before the
                            // splitAt
                            // action item
                            Dom.insertBefore(containerDivs[0], actions[splitAt]);
                            Dom.insertBefore(containerDivs[1], actions[splitAt]);
                            // Now make action items after the split,
                            // children of
                            // the 2nd DIV
                            var moreActions = actions.slice(splitAt);
                            for (var index in moreActions) {
                                if (moreActions.hasOwnProperty(index)) {
                                    containerDivs[1].appendChild(moreActions[index]);
                                }
                            }
                        }

                        elActions.appendChild(clone);
                    }

                    if (this.showingMoreActions) {
                        this.deferredActionsMenu = elActions;
                    }
                    else if (!Dom.hasClass(document.body, "masked")) {
                        this.currentActionsMenu = elActions;
                        // Show the actions
                        Dom.removeClass(elActions, "hidden");
                        this.deferredActionsMenu = null;
                    }

                },

                /**
                 * Custom event handler to unhighlight row.
                 * 
                 * @method onEventUnhighlightRow
                 * @param oArgs.event
                 *            {HTMLEvent} Event object.
                 * @param oArgs.target
                 *            {HTMLElement} Target element.
                 */
                onEventUnhighlightRow: function EntityDataGrid_onEventUnhighlightRow(oArgs) {
                    // Call through to get the row unhighlighted by YUI
                    this.widgets.dataTable.onEventUnhighlightRow.call(this.widgets.dataTable, oArgs);

                    var elActions = Dom.get(this.id + "-actions-" + (oArgs.target.id));

                    // Don't hide unless the More Actions drop-down is
                    // showing,
                    // or a dialog mask is present
                    if (!this.showingMoreActions || Dom.hasClass(document.body, "masked")) {
                        // Just hide the action links, rather than
                        // removing them
                        // from the DOM
                        Dom.addClass(elActions, "hidden");
                        this.deferredActionsMenu = null;
                    }
                },

                onCollapsedAndExpanded: function EntityDataGrid_onCollapsedAndExpanded(layer, args) {

                    var nodeRef = args.id.split("_")[2], expand = "collapsed" === args.id.split("_")[1],
                        url = Alfresco.constants.PROXY_URI + "becpg/entity/datalists/openclose?nodeRef=" + nodeRef + "&expand=" + expand, me = this;
                    Alfresco.util.Ajax
                        .jsonPost(
                            {
                                url: url,
                                successCallback:
                                {
                                    fn: function EntityDataGrid_onCollapsedAndExpanded(
                                        response) {
                                        me.queryExecutionId = null;

                                        me._updateDataGrid.call(me,
                                            {
                                                page: me.currentPage
                                            });
                                    },
                                    scope: this
                                }
                            });
                },


                /**
                 * The urls to be used when creating links in the action
                 * cell
                 * 
                 * @method getActionUrls
                 * @param record
                 *            {YAHOO.widget.Record | Object} A data
                 *            record, or object literal describing the
                 *            item in the list
                 * @return {object} Object literal containing URLs to be
                 *         substituted in action placeholders
                 */
                getActionUrls: function EntityDataGrid_getActionUrls(record) {
                    var recordData = YAHOO.lang.isFunction(record.getData) ? record.getData() : record, nodeRef = recordData.nodeRef;

                    return (
                        {
                            editMetadataUrl: "edit-dataitem?nodeRef=" + nodeRef
                        });
                },

                /**
                 * Public functions Functions designed to be called form
                 * external sources
                 */

                /**
                 * Public function to get array of selected items
                 * 
                 * @method getSelectedItems
                 * @return {Array} Currently selected items
                 */
                getSelectedItems: function EntityDataGrid_getSelectedItems() {
                    var items = [], recordSet = this.widgets.dataTable.getRecordSet(), startRecord = 0, endRecord = recordSet
                        .getLength(), record;

                    for (var i = startRecord; i <= endRecord; i++) {
                        record = recordSet.getRecord(i);
                        if (record != null && !this.isBlankRow(record) && this.selectedItems[record.getData(NODE_REF_FIELD)]) {
                            items.push(record.getData());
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
                selectItems: function EntityDataGrid_selectItems(p_selectType) {
                    var recordSet = this.widgets.dataTable.getRecordSet(), len = recordSet.getLength(), record, check, i, fnCheck;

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

                    // Each row is matched to its own checkbox: the blank rows and the total row have none
                    for (i = 0; i < len; i++) {
                        record = recordSet.getRecord(i);
                        check = Dom.get(CHECKBOX_ID_PREFIX + record.getId());
                        if (check && !this.isBlankRow(record)) {
                            this.selectedItems[record.getData(NODE_REF_FIELD)] = check.checked = fnCheck(record.getData("type"), check.checked);
                        }
                    }

                    Bubbling.fire(this.scopeId + "selectedItemsChanged");
                },
                /**
                 * Tells whether a permission is granted as soon as one selected row
                 * carries it, instead of requiring every one of them.
                 *
                 * @method _isAnyRowPermission
                 * @param permission
                 *            {String} Permission read from the action
                 *            configuration
                 * @return {Boolean} True when a single matching row is enough
                 */
                _isAnyRowPermission: function DataListToolbar__isAnyRowPermission(permission) {
                    return permission.indexOf(ANY_ROW_PERMISSION_PREFIX) === 0;
                },
                /**
                 * Selected Items Changed event handler. Determines
                 * whether to enable or disable the multi-item action
                 * drop-down
                 * 
                 * @method onSelectedItemsChanged
                 * @param layer
                 *            {object} Event fired
                 * @param args
                 *            {array} Event parameters (depends on event
                 *            type)
                 */
                onSelectedItemsChanged: function DataListToolbar_onSelectedItemsChanged(layer, args) {

                    if (this.allPages && Dom.get(this.id + "-message") != null) {
                        Dom.get(this.id + "-message").innerHTML = '<span class="info">' + this.msg("message.edit.allPages", this.totalRecords) + '</span>';
                        Dom.removeClass(this.id + "-message", "hidden");
                    } else {
                        Dom.addClass(this.id + "-message", "hidden");
                    }

                    var items = this.getSelectedItems(), item, userAccess = {}, anyUserAccess = {}, itemAccess, menuItems = this.widgets.selectedItems
                        .getMenu().getItems(), menuItem, actionPermissions, permission, disabled, i, ii, disabledForAllPages;

                    // Check each item for user permissions
                    for (i = 0, ii = items.length; i < ii; i++) {
                        item = items[i];

                        // Required user access level - logical AND of
                        // each
                        // item's permissions, and logical OR of them for
                        // the actions asking for a single matching row
                        itemAccess = item.permissions.userAccess;
                        for (var index in itemAccess) {
                            if (itemAccess.hasOwnProperty(index)) {
                                userAccess[index] = (userAccess[index] === undefined ? itemAccess[index]
                                    : userAccess[index] && itemAccess[index]);
                                anyUserAccess[index] = anyUserAccess[index] || itemAccess[index];
                            }
                        }
                    }

                    // Now go through the menu items, setting the
                    // disabled flag
                    // appropriately
                    for (var index in menuItems) {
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
                                        if (actionPermissions[i] == "allPages") {
                                            disabledForAllPages = false;
                                        } else if (this._isAnyRowPermission(actionPermissions[i])) {
                                            permission = actionPermissions[i].substring(ANY_ROW_PERMISSION_PREFIX.length);
                                            if (!anyUserAccess[permission]) {
                                                disabled = true;
                                                break;
                                            }
                                        } else if (!userAccess[actionPermissions[i]]) {
                                            disabled = true;
                                            break;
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
                    if (beCPG.util.updateCompareMenuItem) {
                        beCPG.util.updateCompareMenuItem(this.widgets.selectedItems.getMenu(), this.allPages ? 0 : items.length);
                    }
                },
                /**
                 * Deselect currectly selected assets.
                 * 
                 * @method onActionDeselectAll
                 */
                onActionDeselectAll: function DataListToolbar_onActionDeselectAll() {
                    this.selectItems("selectNone");
                },
                /**
                 * User Access event handler
                 * 
                 * @method onUserAccess
                 * @param layer
                 *            {object} Event fired
                 * @param args
                 *            {array} Event parameters (depends on event
                 *            type)
                 */
                onUserAccess: function DataListToolbar_onUserAccess(layer, args) {
                    var obj = args[1];
                    if (obj && obj.userAccess) {
                        var widget, widgetPermissions, orPermissions, orMatch;
                        for (var index in this.widgets) {
                            if (this.widgets.hasOwnProperty(index)) {
                                widget = this.widgets[index];

                                // Skip if this action specifies
                                // "no-access-check"
                                if (widget["get"] && widget.get("srcelement") != null && widget
                                    .get("srcelement").className != "no-access-check") {
                                    // Default to disabled: must be
                                    // enabled via
                                    // permission
                                    widget.set("disabled", false);
                                    if (typeof widget.get("value") == "string") {
                                        // Comma-separation indicates
                                        // "AND"
                                        widgetPermissions = widget.get("value").split(",");
                                        for (var i = 0, ii = widgetPermissions.length; i < ii; i++) {
                                            // Pipe-separation is a
                                            // special case and
                                            // indicates an "OR" match.
                                            // The matched
                                            // permission is stored in
                                            // "activePermission" on the
                                            // widget.
                                            if (widgetPermissions[i].indexOf("|") !== -1) {
                                                orMatch = false;
                                                orPermissions = widgetPermissions[i].split("|");
                                                for (var j = 0, jj = orPermissions.length; j < jj; j++) {
                                                    if (obj.userAccess[orPermissions[j]]) {
                                                        orMatch = true;
                                                        widget.set("activePermission", orPermissions[j], true);
                                                        break;
                                                    }
                                                }
                                                if (!orMatch) {
                                                    widget.set("disabled", true);
                                                    break;
                                                }
                                            }
                                            else if (!obj.userAccess[widgetPermissions[i]]) {
                                                widget.set("disabled", true);
                                                break;
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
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
                onSelectedItems: function EntityDataGrid_onSelectedItems(sType, aArgs, p_obj) {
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
                 * Show more actions pop-up.
                 * 
                 * @method onActionShowMore
                 * @param record
                 *            {object} Object literal representing file
                 *            or folder to be actioned
                 * @param elMore
                 *            {element} DOM Element of "More Actions"
                 *            link
                 */
                onActionShowMore: function EntityDataGrid_onActionShowMore(record, elMore) {
                    var me = this;

                    // Fix "More Actions" hover style
                    Dom.addClass(elMore.firstChild, "highlighted");

                    // Get the pop-up div, sibling of the "More Actions"
                    // link
                    var elMoreActions = Dom.getNextSibling(elMore);
                    Dom.removeClass(elMoreActions, "hidden");
                    me.showingMoreActions = true;

                    // Hide pop-up timer function
                    var fnHidePopup = function DL_oASM_fnHidePopup() {
                        // Need to rely on the "elMoreActions" enclosed
                        // variable, as MSIE doesn't support
                        // parameter passing for timer functions.
                        Event.removeListener(elMoreActions, "mouseover");
                        Event.removeListener(elMoreActions, "mouseout");
                        Dom.removeClass(elMore.firstChild, "highlighted");
                        Dom.addClass(elMoreActions, "hidden");
                        me.showingMoreActions = false;
                        if (me.deferredActionsMenu !== null) {
                            Dom.addClass(me.currentActionsMenu, "hidden");
                            me.currentActionsMenu = me.deferredActionsMenu;
                            me.deferredActionsMenu = null;
                            Dom.removeClass(me.currentActionsMenu, "hidden");
                        }
                    };

                    // Initial after-click hide timer - 4x the mouseOut
                    // timer delay
                    if (elMoreActions.hideTimerId) {
                        window.clearTimeout(elMoreActions.hideTimerId);
                    }
                    elMoreActions.hideTimerId = window.setTimeout(fnHidePopup,
                        me.options.actionsPopupTimeout * 4);

                    // Mouse over handler
                    var onMouseOver = function DLSM_onMouseOver(e, obj) {
                        // Clear any existing hide timer
                        if (obj.hideTimerId) {
                            window.clearTimeout(obj.hideTimerId);
                            obj.hideTimerId = null;
                        }
                    };

                    // Mouse out handler
                    var onMouseOut = function DLSM_onMouseOut(e, obj) {
                        var elTarget = Event.getTarget(e);
                        var related = elTarget.relatedTarget;

                        // In some cases we should ignore this mouseout
                        // event
                        if ((related !== obj) && (!Dom.isAncestor(obj, related))) {
                            if (obj.hideTimerId) {
                                window.clearTimeout(obj.hideTimerId);
                            }
                            obj.hideTimerId = window.setTimeout(fnHidePopup, me.options.actionsPopupTimeout);
                        }
                    };

                    Event.on(elMoreActions, "mouseover", onMouseOver, elMoreActions);
                    Event.on(elMoreActions, "mouseout", onMouseOut, elMoreActions);
                },

                /**
                 * BUBBLING LIBRARY EVENT HANDLERS FOR PAGE EVENTS
                 * Disconnected event handlers for inter-component event
                 * notification
                 */

                /**
                 * Current DataList changed event handler
                 * 
                 * @method onActiveDataListChanged
                 * @param layer
                 *            {object} Event fired (unused)
                 * @param args
                 *            {array} Event parameters (unused)
                 */
                onActiveDataListChanged: function EntityDataGrid_onActiveDataListChanged(layer, args) {
                    var obj = args[1];

                    if ((obj !== null)) {

                        // invalidates every columns/data request still in flight for the previous list
                        this.activeListToken++;

                        if (obj.dataList) {
                            if (this.datalistMeta != null && this.datalistMeta.name != null) {
                                Dom.removeClass(this.id + "-body", this.datalistMeta.name);
                                if (obj.dataList.name != null) {
                                    Dom.addClass(this.id + "-body", obj.dataList.name);
                                    if (this.scopeId == "") {
                                        var queryParams = new URLSearchParams(window.location.search);
                                        queryParams.set("list", obj.dataList.name);
                                        history.replaceState(null, null, "?" + queryParams.toString());
                                    }
                                }
                            }


                            this.datalistMeta = obj.dataList;
                            if (obj.dataList.itemType != null && obj.force == true) {
                                this.options.itemType = obj.dataList.itemType;
                            }

                            if (obj.dataList.showThumbnails != null) {
                                this.options.showThumbnails = obj.dataList.showThumbnails;
                            }

                            this.parentInputNodeRef = null;
                        }

                        if (obj.clearCache != null && obj.clearCache == true && obj.cacheTimeStamp) {
                            this.cacheTimeStamp = obj.cacheTimeStamp;
                            this.services.localPreferences.set(COLUMN_CACHE_TIMESTAMP_PREF, obj.cacheTimeStamp);
                            // Same list, new columns (column picker): the grid keeps its sideways position
                            if (!obj.dataList) {
                                this._keepGridScrollLeft();
                            }
                        }

                        if (obj.extraDataParams != null) {
                            this.options.extraDataParams = obj.extraDataParams;
                        }

                        if (obj.entity) {
                            this.entity = obj.entity;
                        }
                        this.currentPage = 1;
                        this.pageSize = null;
                        // The token above drops the response of a load of more rows still in flight,
                        // so nothing else would clear its flag and the grid would stop at its first rows
                        this.loadingMoreRows = false;

                        this.currentSort = null;
                        this.currentSortDir = null;

                        this.queryExecutionId = null;
                        this.showingMoreActions = false;

                        // A new column selection reloads the same list: its filter still applies
                        if (obj.keepFilter !== true) {
                            this._resetFilter();
                        }

                        this.selectedItems = {};
                        this.afterDataGridUpdate = [];
                        this.extraAfterDataGridUpdate = [];

                        if (obj.list != null && (this.options.list == null || this.options.list.length < 1)) {
                            this.options.list = obj.list;
                        }

                        // Could happen more than once, so check return
                        // value of
                        // fulfill()
                        if (!this.deferredListPopulation.fulfil("onActiveDataListChanged")) {
                            this.populateDataGrid();
                        }
                    }

                },

                /**
                 * Drops the filter in place and its form, so that another list opens unfiltered.
                 *
                 * @method _resetFilter
                 * @private
                 */
                _resetFilter: function EntityDataGrid__resetFilter() {
                    this.isFilterFormLoaded = false;

                    if (this.currentFilter != null && this.currentFilter.filterId != "all") {
                        this.currentFilter =
                        {
                            filterId: "all",
                            filterData: ""
                        };

                        var objNav = {};
                        objNav[this.scopeId + "filter"] = "all";
                        YAHOO.util.History.multiNavigate(objNav);
                    }

                    if (this.formsFilterRuntime != null) {
                        this.formsFilterRuntime.reset();
                        this.formsFilterRuntime = null;
                    }
                    if (this.widgets.filterForm != null) {
                        this.widgets.filterForm.getMenu().hide();
                    }
                },

                onChangeSelectedColumns: function EntityDataGrid_onChangeSelectedColumns(layer, args) {
                    var obj = args[1];
                    // the column chooser of one grid must not save its choices for the other grids of the page
                    if (obj.datagridId != null && obj.datagridId !== this.id) {
                        return;
                    }
                    this._keepGridScrollLeft();
                    var itemType = this.options.itemType != null ? this.options.itemType : this.datalistMeta.itemType;
                    if (!this.services.preferences) {
                        this.services.preferences = new Alfresco.service.Preferences();
                    }
                    this.cacheTimeStamp = (new Date().getTime());
                    this.services.localPreferences.set(COLUMN_CACHE_TIMESTAMP_PREF, this.cacheTimeStamp);
                    // the columns stay in the repository preferences: the server renders the grid from them
                    this.services.preferences.set(this._getColumnPrefsPath(itemType), obj.selectedColumns);

                },
                /**
                 * Data List modified event handler
                 * 
                 * @method onDataListDetailsUpdated
                 * @param layer
                 *            {object} Event fired (unused)
                 * @param args
                 *            {array} Event parameters (unused)
                 */
                onDataListDetailsUpdated: function EntityDataGrid_onDataListDetailsUpdated(layer, args) {
                    var obj = args[1];
                    if ((obj !== null) && (obj.dataList !== null)) {
                        this.dataListMeta = obj.dataList;
                        this.renderDataListMeta();
                    }
                },

                /**
                 * DataGrid Refresh Required event handler
                 * 
                 * @method onDataGridRefresh
                 * @param layer
                 *            {object} Event fired (unused)
                 * @param args
                 *            {array} Event parameters (unused)
                 */
                onDataGridRefresh: function EntityDataGrid_onDataGridRefresh(layer, args) {
                    this.queryExecutionId = null;
                    var obj = args[1];
                    if ((obj !== null) && obj.clearCache != null && obj.clearCache == true && obj.cacheTimeStamp) {
                        this.cacheTimeStamp = obj.cacheTimeStamp;
                        this.services.localPreferences.set(COLUMN_CACHE_TIMESTAMP_PREF, obj.cacheTimeStamp);
                    }

                    this._updateDataGrid.call(this,
                        {
                            page: this.currentPage,
                            updateOnly: args[1] != null && args[1].updateOnly ? args[1].updateOnly : false,
                            callback: args[1] != null && args[1].updateOnly ? args[1].callback : null
                        });
                },

                /**
                 * DataList View change filter request event handler
                 * 
                 * @method onChangeFilter
                 * @param layer
                 *            {object} Event fired (unused)
                 * @param args
                 *            {array} Event parameters (new filterId)
                 */
                onChangeFilter: function EntityDataGrid_onChangeFilter(layer, args) {
                    var obj = args[1];
                    if ((obj !== null) && (obj.filterId !== null)) {
                        // Should be a filter in the arguments
                        var filter = Alfresco.util.cleanBubblingObject(obj), strFilter = YAHOO.lang.substitute(
                            "{filterId}|{filterData}", filter, function(p_key, p_value, p_meta) {
                                return typeof p_value == "undefined" ? "" : window.escape(p_value);
                            }), aFilters = strFilter.split("|");

                        // Remove trailing blank entry
                        if (aFilters[1].length === 0) {
                            strFilter = aFilters[0];
                        }

                        if (this.options.usePagination) {
                            this.currentPage = 1;
                            this.pageSize = null;
                        }
                        this.queryExecutionId = null;

                        // Initial navigation won't fire the History
                        // event
                        if (obj.datagridFirstTimeNav || !this.options.useHistoryManager) {
                            this._updateDataGrid.call(this,
                                {
                                    filter: filter,
                                    page: this.currentPage
                                });
                        }
                        else {
                            var objNav = {};
                            objNav[this.scopeId + "filter"] = strFilter;
                            YAHOO.util.History.multiNavigate(objNav);
                        }
                    }
                },

                /**
                 * Data Item created event handler
                 * 
                 * @method onDataItemCreated
                 * @param layer
                 *            {object} Event fired
                 * @param args
                 *            {array} Event parameters (depends on event
                 *            type)
                 */
                onDataItemCreated: function EntityDataGrid_onDataItemCreated(layer, args) {
                    var obj = args[1];
                    if (obj && (obj.nodeRef !== null)) {

                        this.queryExecutionId = null;

                        if (this._hasComputedTotalRow()) {
                            // inserting the new row alone would leave the total computed by the repository stale
                            this._reloadPageWithCreatedItem(obj);
                        }
                        else {
                            this._insertCreatedItem(obj);
                        }
                    }
                },

                /**
                 * Fetches the item just created and inserts it in the current page, after its
                 * last sibling when that one is displayed, otherwise before the total row or
                 * at the end of the page.
                 * 
                 * @method _insertCreatedItem
                 * @private
                 * @param obj
                 *            {object} the dataItemCreated event parameters (nodeRef, optional callback)
                 */
                _insertCreatedItem: function EntityDataGrid__insertCreatedItem(obj) {
                    var nodeRef = new Alfresco.util.NodeRef(obj.nodeRef), url = this._getItemUrl(obj.nodeRef);

                    // Reload the node's metadata
                    Alfresco.util.Ajax
                        .jsonPost(
                            {
                                url: url,
                                dataObj: this._buildDataGridParams(),
                                successCallback:
                                {
                                    fn: function EntityDataGrid_onDataItemCreated_refreshSuccess(response) {

                                        if (response.json && (response.json.item !== null)) {
                                            var item = response.json.item;

                                            var fnAfterUpdate = function EntityDataGrid_onDataItemCreated_refreshSuccess_fnAfterUpdate() {
                                                var recordFound = this._findRecordByParameter(nodeRef,
                                                    "nodeRef");
                                                if (recordFound !== null) {
                                                    var el = this.widgets.dataTable.getTrEl(recordFound);
                                                    Alfresco.util.Anim.pulse(el);
                                                }

                                                if (obj.callback) {
                                                    obj.callback.call(response.json.item);
                                                }
                                            };
                                            this.afterDataGridUpdate.push(fnAfterUpdate);

                                            var index = this._getCreatedItemIndex(response.json.lastSiblingNodeRef);
                                            if (index !== null) {
                                                this.widgets.dataTable.addRow(item, index);
                                            }

                                            Bubbling.fire("dirtyDataTable");

                                        }
                                    },
                                    scope: this
                                },
                                failureCallback:
                                {
                                    fn: function EntityDataGrid_onDataItemCreated_refreshFailure(response) {
                                        Alfresco.util.PopupManager.displayMessage(
                                            {
                                                text: this.msg("message.create.refresh.failure")
                                            });
                                    },
                                    scope: this
                                }
                            });
                },

                /**
                 * Gives the index where a created item goes in the current page: right after
                 * its last sibling when that one is displayed, otherwise before the blank rows of
                 * the Excel mode or the total row computed by the repository when the page holds
                 * some. Without such a row, an
                 * item whose last sibling is not displayed (collapsed level, other page) is
                 * not inserted, and an item without sibling goes at the end of the page.
                 * 
                 * @method _getCreatedItemIndex
                 * @private
                 * @param lastSiblingNodeRef
                 *            {String} the nodeRef of the item's last sibling, may be null
                 * @return {number} the record index to insert the item at, null not to insert it
                 */
                _getCreatedItemIndex: function EntityDataGrid__getCreatedItemIndex(lastSiblingNodeRef) {
                    var dataTable = this.widgets.dataTable;
                    var prevRecord = lastSiblingNodeRef != null ? this._findRecordByParameter(lastSiblingNodeRef, "nodeRef") : null;
                    if (prevRecord !== null) {
                        return dataTable.getRecordIndex(prevRecord) + 1;
                    }
                    var blankRecord = this._findRecordByParameter(true, BLANK_ROW_FLAG);
                    if (blankRecord !== null) {
                        return dataTable.getRecordIndex(blankRecord);
                    }
                    var totalRecord = this._findRecordByParameter(COMPUTED_TOTAL_ITEM_TYPE, "itemType");
                    if (totalRecord !== null) {
                        return dataTable.getRecordIndex(totalRecord);
                    }
                    return lastSiblingNodeRef != null ? null : dataTable.getRecordSet().getLength();
                },

                /**
                 * Reloads the current page so that it shows the item just created together
                 * with the total row recomputed by the repository, then highlights the item.
                 * When the item belongs to another page of the list, it is inserted in the
                 * current one instead, so that the user still sees it.
                 * 
                 * @method _reloadPageWithCreatedItem
                 * @private
                 * @param obj
                 *            {object} the dataItemCreated event parameters (nodeRef, optional callback)
                 */
                _reloadPageWithCreatedItem: function EntityDataGrid__reloadPageWithCreatedItem(obj) {
                    var fnAfterUpdate = function EntityDataGrid__reloadPageWithCreatedItem_fnAfterUpdate() {
                        var recordFound = this._findRecordByParameter(obj.nodeRef, "nodeRef");
                        if (recordFound === null) {
                            this._insertCreatedItem(obj);
                            return;
                        }
                        Alfresco.util.Anim.pulse(this.widgets.dataTable.getTrEl(recordFound));
                        if (obj.callback) {
                            obj.callback.call(recordFound.getData());
                        }
                        Bubbling.fire("dirtyDataTable");
                    };
                    this.afterDataGridUpdate.push(fnAfterUpdate);

                    this._updateDataGrid.call(this,
                        {
                            page: this.currentPage
                        });
                },

                /**
                 * Data Item updated event handler
                 * 
                 * @method onDataItemUpdated
                 * @param layer
                 *            {object} Event fired
                 * @param args
                 *            {array} Event parameters (depends on event
                 *            type)
                 */
                onDataItemUpdated: function EntityDataGrid_onDataItemUpdated(layer, args) {
                    var obj = args[1];
                    if (obj && (obj.nodeRef !== null)) {
                        var nodeRef = new Alfresco.util.NodeRef(obj.nodeRef);
                        var fnAfterUpdate = function EntityDataGrid_onDataItemCreated_refreshSuccess_fnAfterUpdate() {
                            var recordFound = this._findRecordByParameter(nodeRef, "nodeRef");
                            if (recordFound !== null) {
                                var el = this.widgets.dataTable.getTrEl(recordFound);
                                Alfresco.util.Anim.pulse(el);
                            }

                            if (obj.callback) {
                                obj.callback.call(recordFound);
                            }

                            Bubbling.fire("dirtyDataTable");
                        };

                        this.afterDataGridUpdate.push(fnAfterUpdate);

                        this._updateDataGrid.call(this,
                            {
                                page: this.currentPage
                            });


                    }
                },

                /**
                 * Data Items deleted event handler
                 * 
                 * @method onDataItemsDeleted
                 * @param layer
                 *            {object} Event fired
                 * @param args
                 *            {array} Event parameters (depends on event
                 *            type)
                 */
                onDataItemsDeleted: function EntityDataGrid_onDataItemsDeleted(layer, args) {
                    var obj = args[1];
                    if (obj && (obj.items !== null)) {
                        var recordFound, el;

                        for (var i = 0, ii = obj.items.length; i < ii; i++) {
                            recordFound = this._findRecordByParameter(obj.items[i].nodeRef, "nodeRef");
                            if (recordFound !== null) {
                                el = this.widgets.dataTable.getTrEl(recordFound);
                                Alfresco.util.Anim.fadeOut(el);
                            }
                        }

                        this.queryExecutionId = null;

                        var fnAfterDelete = function EntityDataGrid_onDataItemCreated_refreshSuccess_fnAfterUpdate() {
                            Bubbling.fire("dirtyDataTable");
                        };

                        this.afterDataGridUpdate.push(fnAfterDelete);

                        this._updateDataGrid.call(this,
                            {
                                page: this.currentPage
                            });
                    }
                },

                onColumnRenamed: function EntityDataGrid_onColumnRenamed(layer, args) {
                    var obj = args[1];
                    if (obj && (obj.columnId !== null)) {

                        var oColumn = this.widgets.dataTable.getColumn(obj.columnId);
                        if (oColumn) {
                            var reflow = false;
                            if (oColumn.hidden) {
                                this.widgets.dataTable.showColumn(oColumn);
                                reflow = true;
                            }

                            oColumn.label = obj.label;
                            this.widgets.dataTable.formatTheadCell(oColumn._elThLabel, oColumn,
                                this.widgets.dataTable.get("sortedBy"));


                        }
                    }
                },

                /**
                 * PRIVATE FUNCTIONS
                 */

                /**
                 * Searches the recordSet for the next item of a record
                 * with the given parameter value
                 * 
                 * @method _findNextRecordByParameter
                 * @private
                 * @param p_value
                 *            {string} Value to find (to get the
                 *            previous)
                 * @param p_parameter
                 *            {string} Parameter to look for the value
                 *            in
                 */
                _findNextItemByParameter: function EntityDataGrid__findNextItemByParameter(p_value,
                    p_parameter) {
                    var recordSet = this.widgets.dataTable.getRecordSet();
                    for (var i = 0, j = recordSet.getLength(); i < j; i++) {
                        if (recordSet.getRecord(i).getData(p_parameter) == p_value) {
                            if ((i + 1) != j) {
                                return recordSet.getRecord(i + 1).getData();
                            }
                        }
                    }
                    return null;
                },
                /**
                 * Searches the recordSet for the prev item of a record
                 * with the given parameter value
                 * 
                 * @method _findPrevItemByParameter
                 * @private
                 * @param p_value
                 *            {string} Value to find (to get the
                 *            previous)
                 * @param p_parameter
                 *            {string} Parameter to look for the value
                 *            in
                 */
                _findPrevItemByParameter: function EntityDataGrid__findNextItemByParameter(p_value,
                    p_parameter) {
                    var recordSet = this.widgets.dataTable.getRecordSet();
                    for (var i = 0, j = recordSet.getLength(); i < j; i++) {
                        if (recordSet.getRecord(i).getData(p_parameter) == p_value) {
                            if ((i - 1) >= 0) {
                                return recordSet.getRecord(i - 1).getData();
                            }
                        }
                    }
                    return null;
                },
                /**
                 * Resets the YUI DataTable errors to our custom
                 * messages NOTE: Scope could be YAHOO.widget.DataTable,
                 * so can't use "this"
                 * 
                 * @method _setDefaultDataTableErrors
                 * @private
                 * @param dataTable
                 *            {object} Instance of the DataTable
                 */
                _setDefaultDataTableErrors: function EntityDataGrid__setDefaultDataTableErrors(dataTable) {
                    var msg = Alfresco.util.message;
                    dataTable.set("MSG_EMPTY", this._getEmptyMessage());
                    dataTable.set("MSG_ERROR", msg("message.error", "beCPG.module.EntityDataGrid"));
                },

                /**
                 * Builds the message of an empty list. When the toolbar lets the user add rows, the
                 * message carries an "Add" button too, so that the first row can be created from there.
                 *
                 * @method _getEmptyMessage
                 * @private
                 * @return {String} The message HTML
                 */
                _getEmptyMessage: function EntityDataGrid__getEmptyMessage() {
                    var msg = Alfresco.util.message, message = $html(msg("message.empty", "beCPG.module.EntityDataGrid"));
                    if (this._canAddRowFromEmptyMessage()) {
                        message += '<button type="button" class="' + EMPTY_ADD_BUTTON_CLASS + '">'
                            + $html(msg("button.new-row", "beCPG.module.EntityDataGrid")) + '</button>';
                    }
                    return message;
                },

                /**
                 * Tells whether the toolbar "Add" button is shown and enabled
                 *
                 * @method _canAddRowFromEmptyMessage
                 * @private
                 * @return {boolean} true when the user can add a row
                 */
                _canAddRowFromEmptyMessage: function EntityDataGrid__canAddRowFromEmptyMessage() {
                    var button = this.widgets.newRowButton;
                    return button != null && !button.get("disabled") && button.get("element").offsetParent !== null;
                },

                /**
                 * Tells whether a column shows a numeric property
                 *
                 * @method _isNumberColumn
                 * @private
                 * @param column {Object} the column definition sent by the server
                 * @return {boolean} true for an int, long, float or double property
                 */
                _isNumberColumn: function EntityDataGrid__isNumberColumn(column) {
                    var dataType = column.type == "property" && column.dataType ? String(column.dataType) : "";
                    if (dataType.indexOf(DATA_TYPE_PREFIX) === 0) {
                        dataType = dataType.substring(DATA_TYPE_PREFIX.length);
                    }
                    return beCPG.util.contains(NUMBER_DATA_TYPES, dataType);
                },

                /**
                 * Opens the create dialog when the "Add" button of the empty list message is clicked
                 *
                 * @method _onEmptyMessageClick
                 * @private
                 * @param event {Object} the click event
                 */
                _onEmptyMessageClick: function EntityDataGrid__onEmptyMessageClick(event) {
                    if (Dom.hasClass(Event.getTarget(event), EMPTY_ADD_BUTTON_CLASS)) {
                        Event.stopEvent(event);
                        this.onActionCreate();
                    }
                },

                /**
                 * Updates all Data Grid data by calling repository
                 * webscript with current list details
                 * 
                 * @method _updateDataGrid
                 * @private
                 * @param p_obj.filter
                 *            {object} Optional filter to navigate with
                 * @param p_obj.isStale
                 *            {function} Optional, tells whether a newer request supersedes
                 *            this one: its response is then dropped
                 * @param p_obj.onResponse
                 *            {function} Optional, called once the response of a request that
                 *            is not stale arrived, successful or not
                 */
                _updateDataGrid: function EntityDataGrid__updateDataGrid(p_obj) {
                    p_obj = p_obj || {};
                    // pins this request to the currently active list (see activeListToken)
                    var listToken = this.activeListToken;
                    if (!p_obj.append && !p_obj.updateOnly) {
                        // rows asked for next by an earlier request no longer follow the rows to come
                        this.rowsLoadCount = (this.rowsLoadCount || 0) + 1;
                    }
                    var rowsLoad = this.rowsLoadCount;
                    var successFilter = YAHOO.lang.merge({}, p_obj.filter !== undefined ? p_obj.filter
                        : this.currentFilter), loadingMessage = null, timerShowLoadingMessage = null, me = this, params =
                        {
                            filter: successFilter,
                            page: p_obj.page,
                            pageSize: p_obj.pageSize
                        };

                    // Clear the current document list if the data
                    // webscript is
                    // taking too long
                    var fnShowLoadingMessage = function EntityDataGrid_fnShowLoadingMessage() {
                        // Check the timer still exists. This is to
                        // prevent IE
                        // firing the event after we cancelled it. Which
                        // is
                        // "useful".
                        if (timerShowLoadingMessage) {
                            loadingMessage = Alfresco.util.PopupManager.displayMessage(
                                {
                                    displayTime: 0,
                                    text: '<span class="wait">' + $html(this.msg("message.loading")) + '</span>',
                                    noEscape: true
                                });

                            if (YAHOO.env.ua.ie > 0) {
                                this.loadingMessageShowing = true;
                            }
                            else {
                                loadingMessage.showEvent.subscribe(function() {
                                    this.loadingMessageShowing = true;
                                }, this, true);
                            }
                        }
                    };

                    // Reset the custom error messages
                    this._setDefaultDataTableErrors(this.widgets.dataTable);

                    // More Actions menu no longer relevant
                    this.showingMoreActions = false;

                    // Slow data webscript message
                    this.loadingMessageShowing = false;
                    // Rows appended under the loaded ones leave the grid usable: no message over the page
                    timerShowLoadingMessage = p_obj.append ? null : YAHOO.lang.later(this.options.loadingMessageDelay, this,
                        fnShowLoadingMessage);
                    var destroyLoaderMessage = null;
                    destroyLoaderMessage = function EntityDataGrid__uDG_destroyLoaderMessage() {
                        if (timerShowLoadingMessage) {
                            // Stop the "slow loading" timed function
                            timerShowLoadingMessage.cancel();
                            timerShowLoadingMessage = null;
                        }

                        if (loadingMessage) {
                            if (this.loadingMessageShowing) {
                                // Safe to destroy
                                loadingMessage.destroy();
                                loadingMessage = null;
                            }
                            else {
                                // Wait and try again later. Scope
                                // doesn't get set
                                // correctly with "this"
                                if (destroyLoaderMessage != null) {
                                    YAHOO.lang.later(100, me, destroyLoaderMessage);
                                }
                            }
                        }
                    };

                    var successHandler = function EntityDataGrid__uDG_successHandler(sRequest, oResponse,
                        oPayload) {
                        destroyLoaderMessage();

                        if (listToken !== this.activeListToken) {
                            // rows of a list the user already left: keep what is displayed
                            return;
                        }

                        if (p_obj.isStale && p_obj.isStale.call(this)) {
                            // a newer request of the same kind supersedes this response
                            return;
                        }

                        if (p_obj.onResponse) {
                            p_obj.onResponse.call(this);
                        }

                        if (p_obj.append) {
                            if (rowsLoad === this.rowsLoadCount) {
                                this.widgets.dataTable.onDataReturnAppendRows.call(this.widgets.dataTable,
                                    sRequest, oResponse, oPayload);
                                p_obj.callback.call(this);
                            }
                        }
                        // In Excel mode too: that refresh keeps the open cell editor and the active cell on their row
                        else if (p_obj.updateOnly && this.scopeId == "" && (this.isExcelMode() || this._countBlankRows() > 0)) {
                            this._updateRowsAroundBlankRows(sRequest, oResponse, oPayload);
                            if (p_obj.callback) {
                                p_obj.callback.call(this);
                            }
                        }
                        else if (p_obj.updateOnly && this.scopeId == "") {
                            this.widgets.dataTable.onDataReturnUpdateRows.call(this.widgets.dataTable,
                                sRequest, oResponse, oPayload);
                            if (p_obj.callback) {
                                p_obj.callback.call(this);
                            }

                        }
                        else {
                            // Updating the DataGrid may change the item
                            // selection
                            var fnAfterUpdate = function EntityDataGrid__uDG_sH_fnAfterUpdate() {
                                Bubbling.fire(this.scopeId + "selectedFilesChanged");
                            };
                            this.afterDataGridUpdate.push(fnAfterUpdate);
                            this.afterDataGridUpdate.push(this._addSortDnD);

                            this.currentFilter = successFilter;
                            this.currentPage = p_obj.page || 1;
                            Bubbling.fire(this.scopeId + "filterChanged", successFilter);

                            this.widgets.dataTable.onDataReturnReplaceRows.call(this.widgets.dataTable,
                                sRequest, oResponse, oPayload);
                        }
                    };

                    var failureHandler = function EntityDataGrid__uDG_failureHandler(sRequest, oResponse) {
                        destroyLoaderMessage();

                        if (listToken !== this.activeListToken) {
                            // failure of a list the user already left: do not report it on the new one
                            return;
                        }

                        if (p_obj.onResponse && !(p_obj.isStale && p_obj.isStale.call(this))) {
                            p_obj.onResponse.call(this);
                        }

                        // Clear out deferred functions
                        this.afterDataGridUpdate = [];

                        if (oResponse.status == 401) {
                            // Our session has likely timed-out, so
                            // refresh to
                            // offer the login page
                            window.location.reload(true);
                        }
                        else {
                            try {
                                var response = YAHOO.lang.JSON.parse(oResponse.responseText);
                                this.widgets.dataTable.set("MSG_ERROR", response.message);
                                this.widgets.dataTable.showTableMessage(response.message,
                                    YAHOO.widget.DataTable.CLASS_ERROR);
                                if (oResponse.status == 404) {
                                    // Site or container not found -
                                    // deactivate
                                    // controls
                                    Bubbling.fire("deactivateAllControls");
                                }
                            }
                            catch (e) {
                                this._setDefaultDataTableErrors(this.widgets.dataTable);
                            }
                        }
                    };

                    // Update the DataSource
                    var requestParams = this._buildDataGridParams(params);

                    if (me.options.postMethod) {
                        this.widgets.dataSource.connMgr.setDefaultPostHeader(Alfresco.util.Ajax.JSON);
                        requestParams = YAHOO.lang.JSON.stringify(requestParams);

                        if (Alfresco.util.CSRFPolicy.isFilterEnabled()) {
                            this.widgets.dataSource.connMgr.initHeader(Alfresco.util.CSRFPolicy.getHeader(),
                                Alfresco.util.CSRFPolicy.getToken(), false);
                        }

                    }
                    else {
                        requestParams = "&metadata=" + encodeURIComponent(YAHOO.lang.JSON
                            .stringify(requestParams));
                    }

                    this.widgets.dataSource.sendRequest(requestParams,
                        {
                            success: successHandler,
                            failure: failureHandler,
                            scope: this
                        });
                },
                /**
                 * Build URI parameter string for doclist JSON data
                 * webscript
                 * 
                 * @method _buildDataGridParams
                 * @param p_obj.filter
                 *            {string} [Optional] Current filter
                 * @return {Object} Request parameters. Can be given
                 *         directly to Alfresco.util.Ajax, but must be
                 *         JSON.stringified elsewhere.
                 */
                _buildDataGridParams: function EntityDataGrid__buildDataGridParams(p_obj) {

                    var request =
                    {
                        fields: this.dataRequestFields,
                        page: p_obj && p_obj.page ? p_obj.page : this.currentPage,
                        pageSize: p_obj && p_obj.pageSize ? p_obj.pageSize : this._getPageSize(),
                        extraParams: this.options.extraParams
                    };

                    if (this.currentSort != null) {
                        request.sort = this.currentSort.replace("prop_", "").replace("_", ":") + "|" + ((this.currentSortDir == "yui-dt-asc") ? "true" : "false");
                    }

                    if (this.queryExecutionId != null) {
                        request.queryExecutionId = this.queryExecutionId;
                    }

                    if (p_obj && p_obj.filter) {
                        request.filter =
                        {
                            filterOwner: p_obj.filter.filterOwner,
                            filterId: p_obj.filter.filterId,
                            filterData: p_obj.filter.filterData,
                            filterParams: this._createFilterURLParameters(p_obj.filter,
                                this.options.filterParameters)
                        };
                    }

                    return request;
                },

                /**
                 * @returns {String}
                 */
                _buildSortParam: function EntityDataGrid__buildSortParam() {
                    var sortUrl = "";
                    if (this.options.sortId != null) {
                        sortUrl += "&sortId=" + this.options.sortId;
                    }
                    return sortUrl;
                },
                /**
                 * Searches the current recordSet for a record with the
                 * given parameter value
                 * 
                 * @method _findRecordByParameter
                 * @private
                 * @param p_value
                 *            {string} Value to find
                 * @param p_parameter
                 *            {string} Parameter to look for the value
                 *            in
                 */
                _findRecordByParameter: function EntityDataGrid__findRecordByParameter(p_value, p_parameter) {
                    var recordSet = this.widgets.dataTable.getRecordSet();
                    for (var i = 0, j = recordSet.getLength(); i < j; i++) {
                        if (recordSet.getRecord(i).getData(p_parameter) == p_value) {
                            return recordSet.getRecord(i);
                        }
                    }
                    return null;
                },

                /**
                 * Tells whether the displayed page holds a total row computed by the
                 * repository (e.g. the ingredient list total), which only a reload of the
                 * page brings up to date.
                 *
                 * @method _hasComputedTotalRow
                 * @private
                 * @return {boolean} true when the page holds such a total row
                 */
                _hasComputedTotalRow: function EntityDataGrid__hasComputedTotalRow() {
                    return this._findRecordByParameter(COMPUTED_TOTAL_ITEM_TYPE, "itemType") !== null;
                },

                /**
                 * Tells whether the total row computed by the repository sums the given
                 * field (it carries a numeric value for it), i.e. whether a change of that
                 * field makes the total stale.
                 *
                 * @method _isComputedTotalField
                 * @private
                 * @param field
                 *            {String} the datagrid field, e.g. prop_bcpg_ingListQtyPerc
                 * @return {boolean} true when the total row carries that field
                 */
                _isComputedTotalField: function EntityDataGrid__isComputedTotalField(field) {
                    var totalRecord = this._findRecordByParameter(COMPUTED_TOTAL_ITEM_TYPE, "itemType");
                    var totalColumn = totalRecord !== null ? totalRecord.getData("itemData")[field] : null;
                    return totalColumn != null && YAHOO.lang.isNumber(totalColumn.value);
                },

                /**
                 * Refreshes the rows of the current page in place after a cell edit, when
                 * the edited field is summed by a total row computed by the repository, or
                 * when such a refresh is still pending. Any other edit, and any list without
                 * such a row, sends no request.
                 *
                 * @method refreshComputedTotal
                 * @param field
                 *            {String} the datagrid field that was just saved
                 */
                refreshComputedTotal: function EntityDataGrid_refreshComputedTotal(field) {
                    if (this.computedTotalRefreshPending || this._isComputedTotalField(field)) {
                        this._reloadComputedTotal();
                    }
                },

                /**
                 * Refreshes the rows of the current page in place, the total row computed by the
                 * repository included. The latest refresh wins over the ones still running.
                 *
                 * @method _reloadComputedTotal
                 * @private
                 */
                _reloadComputedTotal: function EntityDataGrid__reloadComputedTotal() {
                    var refreshToken = ++this.computedTotalRefreshToken;
                    this.computedTotalRefreshPending = true;
                    this._updateDataGrid.call(this,
                        {
                            page: this.currentPage,
                            updateOnly: true,
                            isStale: function EntityDataGrid_refreshComputedTotal_isStale() {
                                return refreshToken !== this.computedTotalRefreshToken;
                            },
                            onResponse: function EntityDataGrid_refreshComputedTotal_onResponse() {
                                this.computedTotalRefreshPending = false;
                            }
                        });
                },

                /**
                 * Takes a filter and looks for its url parameter
                 * representation
                 * 
                 * @method createFilterURLParameters
                 * @param filter
                 *            {object} The filter to create url
                 *            parameters for
                 * @param filterParameters
                 *            {Array} List of configured filter
                 *            parameters that shall create url
                 *            parameters
                 * @return URL parameters created from the instructions
                 *         in filterParameters based on data from the
                 *         filter OR null no instructions were found
                 * @override
                 */
                _createFilterURLParameters: function DateFilter_createFilterURLParameters(filter,
                    filterParameters) {
                    if (YAHOO.lang.isString(filter.filterData)) {
                        var filterParameter;
                        for (var fpi = 0, fpil = filterParameters.length; fpi < fpil; fpi++) {
                            filterParameter = filterParameters[fpi];
                            if ((filter.filterId == filterParameter.id || filterParameter.id == "*") && (filter.filterData == filterParameter.data || filterParameter.data == "*")) {
                                return this._substituteParameters(filterParameter.parameters,
                                    {
                                        id: filter.filterId,
                                        data: filter.filterData
                                    });
                            }
                        }
                    }
                    return null;
                },

                /**
                 * Takes a template and performs substituion against
                 * "Obj" and according to date instructions as described
                 * below. Assumes the template data may contain date
                 * instructions where the instructions are placed inside
                 * curly brackets: "param={attr}" - the name of an
                 * attribute in "obj" "param={0dt}" - the current date
                 * time in iso8601 format "param={1d}" - the current
                 * date (time set to end of day) and rolled l days
                 * forward "param={-2d}" - the current date (time set to
                 * end of day) and rolled 2 days backward
                 * 
                 * @param template
                 *            The template containing attributes from
                 *            obj and dates to resolve
                 * @param obj
                 *            Contains runtime values
                 */
                _substituteParameters: function(template, obj) {
                    var unresolvedTokens = template.match(/{[^}]+}/g);
                    if (unresolvedTokens) {
                        var resolvedTokens = {}, name, value, date;
                        for (var i = 0, il = unresolvedTokens.length; i < il; i++) {
                            name = unresolvedTokens[i].substring(1, unresolvedTokens[i].length - 1);
                            value = name;
                            date = new Date();
                            if (/^[\-\+]?\d+(d|dt)$/.test(value)) {
                                if (/^[\-\+]?\d+(d)$/.test(value)) {
                                    // Only date (and not datetime) that
                                    // was requested
                                    date.setHours(11);
                                    date.setMinutes(59);
                                    date.setSeconds(59);
                                    date.setMilliseconds(999);
                                }
                                date.setDate(date.getDate() + parseInt(value));
                                value = date;
                            }
                            else {
                                value = obj[name];
                            }
                            resolvedTokens[name] = Alfresco.util.isDate(value) ? Alfresco.util.toISO8601(value)
                                : value;
                        }
                        return YAHOO.lang.substitute(template, resolvedTokens);
                    }
                    return template;
                }

            }, true);
})();
