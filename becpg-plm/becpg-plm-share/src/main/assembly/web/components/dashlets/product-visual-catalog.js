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
 *  You should have received a copy of the GNU Lesser General Public License along with beCPG. If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
/**
 * Dashboard visual product catalog: the products as a grid of cards, filtered on the criteria
 * the user saved (family, sub-family, brand, entity template) so that the dashboard opens on
 * his own products.
 *
 * @namespace beCPG
 * @class beCPG.dashlet.ProductVisualCatalog
 */
(function() {
   /**
    * YUI Library aliases
    */
   var Dom = YAHOO.util.Dom, Event = YAHOO.util.Event;

   /**
    * Alfresco Slingshot aliases
    */
   var $html = Alfresco.util.encodeHTML, $relTime = Alfresco.util.relativeTime;

   var COMPONENT_NAME = "beCPG.dashlet.ProductVisualCatalog";

   var PREFERENCE_TYPE = ".type", PREFERENCE_FILTER = ".filter", PREFERENCE_SORT = ".sort", PREFERENCE_VIEW = ".view", PREFERENCE_CRITERIA = ".criteria";

   var DATA_URL = "becpg/entity/datalists/data/node", DOCUMENT_LIBRARY_CONTAINER = "documentLibrary";

   var FILTER_FORM = "filterform", FILTER_ALL = "all", FILTER_FAVOURITES = "favourites";

   var FIELD_NAME = "prop_cm_name", FIELD_STATE = "prop_bcpg_productState", FIELD_FAMILY = "prop_bcpg_productHierarchy1", FIELD_SCORE = "prop_bcpg_entityScore", FIELD_MODIFIED = "prop_cm_modified";

   var REQUESTED_FIELDS = [ "cm_name", "bcpg_productState", "bcpg_productHierarchy1", "bcpg_entityScore", "cm_modified" ];

   var SEARCHED_PROPERTIES = [ "cm:name", "cm:title", "bcpg:code", "bcpg:erpCode" ];

   var NO_FAVOURITE_QUERY = 'ID:"none"';

   var VIEW_GRID = "grid", VIEW_LIST = "list";

   var LIST_PROPERTIES = "View-properties", LIST_REPORTS = "View-reports", LIST_WIZARD = "wizard";

   var SCORE_HIGH = 90, SCORE_MEDIUM = 60;

   var TYPE_PLACEHOLDER = /\{type\}/g, CRITERION_VALUES_PAGE_SIZE = 500, ALL_VALUES_QUERY = "*";

   var MIN_SEARCH_LENGTH = 2, ENTER_KEY = 13;

   /**
    * The next cards load when the end of the list is that close, in pixels; the list scrolls in the dashlet body
    */
   var SCROLL_END_MARGIN = 200, SCROLL_EVENT = "scroll", SCROLLABLE_BODY_CLASS = "scrollableList";

   var ACTION_ATTRIBUTE = "data-action", ACTION_FAVOURITE = "favourite", ACTION_FAMILY = "family", ACTION_VIEW = "view", ACTION_REMOVE_CRITERION = "remove-criterion", ACTION_CANCEL_CRITERION = "cancel-criterion", ACTION_CLEAR_CRITERIA = "clear-criteria";

   var CLASS_HIDDEN = "hidden", CLASS_SELECTED = "selected", CLASS_ENABLED = "enabled", CLASS_LIST_VIEW = "pvc-list-view", CLASS_MISSING_VISUAL = "pvc-visual-missing", CLASS_ICON_VISUAL = "pvc-visual-icon";

   /**
    * A product without a picture gets the type icon of the repository icon set as thumbnail
    * (generic-<type>-<size>.png, see EntityServiceImpl): a square of one of these sizes. The card first
    * shows the small doclib rendition, a PNG that keeps the transparency of the icon (the larger
    * imgpreview rendition is a JPEG, which turns it black); only a picture is then replaced by the
    * larger rendition, and an icon is framed instead of being stretched like a photo.
    */
   var ICON_VISUAL_SIZES = [16, 24, 32, 48, 64, 128], PICTURE_ATTRIBUTE = "data-picture", FALLBACK_ATTRIBUTE = "data-fallback";

   /**
    * Count messages have a ".single" variant for one item
    */
   var SINGLE_MESSAGE_SUFFIX = ".single";

   /**
    * ProductVisualCatalog constructor.
    *
    * @param {String}
    *            htmlId The HTML id of the parent element
    * @return {beCPG.dashlet.ProductVisualCatalog} The new component instance
    * @constructor
    */
   beCPG.dashlet.ProductVisualCatalog = function ProductVisualCatalog_constructor(htmlId) {
      beCPG.dashlet.ProductVisualCatalog.superclass.constructor.call(this, COMPONENT_NAME, htmlId, [ "button", "container", "menu" ]);

      this.services.preferences = new Alfresco.service.Preferences();
      this.items = [];
      this.activeCriteria = [];
      this.favourites = {};

      return this;
   };

   YAHOO.extend(beCPG.dashlet.ProductVisualCatalog, Alfresco.component.Base, {

      options : {
         siteId : "",
         preferencesId : "",
         catalogType : "",
         filter : FILTER_ALL,
         sort : "",
         view : VIEW_GRID,
         savedCriteria : "[]",
         sorts : [],
         criteria : [],
         thumbnailName : "imgpreview",
         thumbnailFallbackName : "doclib",
         isExternalUser : false,
         pageSize : 20
      },

      searchTerm : "",

      selectedFamily : null,

      currentPage : 1,

      totalRecords : 0,

      queryExecutionId : null,

      pendingCriterion : null,

      /**
       * Guards against a slow response overwriting the cards of a more recent request.
       */
      lastRequestId : 0,

      /**
       * Fired by YUI when parent element is available for scripting
       *
       * @method onReady
       */
      onReady : function ProductVisualCatalog_onReady() {
         this.restoreSavedState();
         this.createMenus();
         this.renderCriteria();
         this.applyView();

         Event.addListener(this.id, "click", this.onClick, this, true);
         Event.addListener(this.id + "-searchText", "keydown", this.onSearchKeyDown, this, true);
         Event.addListener(this.id + "-criterionValues", "change", this.onCriterionValueChange, this, true);
         this.listenToScroll();

         this.reload();
      },

      /**
       * Brings back the filter the user left, dropping the values the configuration no longer offers.
       *
       * @method restoreSavedState
       */
      restoreSavedState : function ProductVisualCatalog_restoreSavedState() {
         this.currentType = this.pickValue(this.getMenuValues("types"), this.options.catalogType);
         this.currentFilter = this.pickValue(this.getMenuValues("filters"), this.options.filter);
         this.currentSort = this.pickValue(this.getMenuValues("sorts"), this.options.sort);
         this.currentView = this.options.view === VIEW_LIST ? VIEW_LIST : VIEW_GRID;
         this.activeCriteria = this.parseSavedCriteria(this.options.savedCriteria);
         this.favourites = this.readFavourites();
      },

      getMenuValues : function ProductVisualCatalog_getMenuValues(menuName) {
         var select = Dom.get(this.id + "-" + menuName + "-menu"), values = [];

         for (var i = 0; i < select.options.length; i++) {
            values.push(select.options[i].value);
         }
         return values;
      },

      pickValue : function ProductVisualCatalog_pickValue(values, preferred) {
         return Alfresco.util.arrayContains(values, preferred) ? preferred : values[0];
      },

      parseSavedCriteria : function ProductVisualCatalog_parseSavedCriteria(savedCriteria) {
         var parsed = [], kept = [];

         try {
            parsed = YAHOO.lang.JSON.parse(savedCriteria);
         } catch (e) {
            parsed = [];
         }
         for (var i = 0; YAHOO.lang.isArray(parsed) && i < parsed.length; i++) {
            if (this.findCriterion(parsed[i].id) !== null && parsed[i].value) {
               kept.push(parsed[i]);
            }
         }
         return kept;
      },

      readFavourites : function ProductVisualCatalog_readFavourites() {
         var saved = Alfresco.util.findValueByDotNotation(this.services.preferences.get(), Alfresco.service.Preferences.FAVOURITE_FOLDERS), favourites = {};

         if (YAHOO.lang.isString(saved)) {
            var nodeRefs = saved.split(",");
            for (var i = 0; i < nodeRefs.length; i++) {
               if (nodeRefs[i].length > 0) {
                  favourites[nodeRefs[i]] = true;
               }
            }
         }
         return favourites;
      },

      /**
       * Toolbar menus
       */

      createMenus : function ProductVisualCatalog_createMenus() {
         this.widgets.types = this.createMenu("types", this.onTypeChange);
         this.widgets.filters = this.createMenu("filters", this.onFilterChange);
         this.widgets.sorts = this.createMenu("sorts", this.onSortChange);
         this.widgets.addCriterion = this.createMenu("addCriterion", this.onAddCriterion);

         this.setMenuLabel(this.widgets.types, this.msg("type." + this.currentType));
         this.setMenuLabel(this.widgets.filters, this.msg("filter." + this.currentFilter));
         this.setMenuLabel(this.widgets.sorts, this.msg("sort.label", this.msg("sort." + this.currentSort)));
         this.setMenuLabel(this.widgets.addCriterion, this.msg("criterion.add"));

         if (this.options.criteria.length === 0) {
            Dom.addClass(this.id + "-addCriterion", CLASS_HIDDEN);
         }
      },

      createMenu : function ProductVisualCatalog_createMenu(name, handler) {
         return Alfresco.util.createYUIButton(this, name, handler, {
            type : "menu",
            menu : name + "-menu",
            lazyloadmenu : false
         });
      },

      setMenuLabel : function ProductVisualCatalog_setMenuLabel(menuButton, label) {
         menuButton.set("label", beCPG.util.withMenuArrow($html(label)));
      },

      onTypeChange : function ProductVisualCatalog_onTypeChange(p_sType, p_aArgs) {
         var menuItem = p_aArgs[1];

         if (menuItem && menuItem.value !== this.currentType) {
            this.currentType = menuItem.value;
            this.setMenuLabel(this.widgets.types, this.msg("type." + this.currentType));
            this.savePreference(PREFERENCE_TYPE, this.currentType);
            this.dropTypeBoundCriteria();
            this.hideCriterionPicker();
            this.reload();
         }
      },

      onFilterChange : function ProductVisualCatalog_onFilterChange(p_sType, p_aArgs) {
         var menuItem = p_aArgs[1];

         if (menuItem) {
            this.currentFilter = menuItem.value;
            this.setMenuLabel(this.widgets.filters, this.msg("filter." + this.currentFilter));
            this.savePreference(PREFERENCE_FILTER, this.currentFilter);
            this.reload();
         }
      },

      onSortChange : function ProductVisualCatalog_onSortChange(p_sType, p_aArgs) {
         var menuItem = p_aArgs[1];

         if (menuItem) {
            this.currentSort = menuItem.value;
            this.setMenuLabel(this.widgets.sorts, this.msg("sort.label", this.msg("sort." + this.currentSort)));
            this.savePreference(PREFERENCE_SORT, this.currentSort);
            this.reload();
         }
      },

      savePreference : function ProductVisualCatalog_savePreference(suffix, value) {
         this.services.preferences.set(this.options.preferencesId + suffix, value);
      },

      /**
       * Saved criteria
       */

      findCriterion : function ProductVisualCatalog_findCriterion(criterionId) {
         for (var i = 0; i < this.options.criteria.length; i++) {
            if (this.options.criteria[i].id === criterionId) {
               return this.options.criteria[i];
            }
         }
         return null;
      },

      isTypeBound : function ProductVisualCatalog_isTypeBound(criterion) {
         return criterion.ds.search(TYPE_PLACEHOLDER) !== -1;
      },

      /**
       * A family or a template belongs to one type: it would match nothing once the type changes.
       *
       * @method dropTypeBoundCriteria
       */
      dropTypeBoundCriteria : function ProductVisualCatalog_dropTypeBoundCriteria() {
         var kept = [];

         for (var i = 0; i < this.activeCriteria.length; i++) {
            if (!this.isTypeBound(this.findCriterion(this.activeCriteria[i].id))) {
               kept.push(this.activeCriteria[i]);
            }
         }
         if (kept.length !== this.activeCriteria.length) {
            this.activeCriteria = kept;
            this.saveCriteria();
         }
      },

      saveCriteria : function ProductVisualCatalog_saveCriteria() {
         this.savePreference(PREFERENCE_CRITERIA, YAHOO.lang.JSON.stringify(this.activeCriteria));
         this.renderCriteria();
      },

      renderCriteria : function ProductVisualCatalog_renderCriteria() {
         var html = "";

         for (var i = 0; i < this.activeCriteria.length; i++) {
            html += '<span class="pvc-criterion">' + $html(this.getCriterionText(this.activeCriteria[i]));
            html += '<a href="#" class="pvc-criterion-remove" ' + ACTION_ATTRIBUTE + '="' + ACTION_REMOVE_CRITERION + '" data-criterion="' + $html(this.activeCriteria[i].id) + '" title="' + $html(this
                  .msg("criterion.remove")) + '"></a></span>';
         }
         Dom.get(this.id + "-criteria").innerHTML = html;
         this.renderCriterionMenuState();
      },

      /**
       * Shows on the filter button how many criteria apply, and checks their entries in its menu.
       *
       * @method renderCriterionMenuState
       */
      renderCriterionMenuState : function ProductVisualCatalog_renderCriterionMenuState() {
         var count = this.activeCriteria.length, menuItems = this.widgets.addCriterion.getMenu().getItems();

         this.setMenuLabel(this.widgets.addCriterion, count > 0 ? this.msg("criterion.add.count", count) : this.msg("criterion.add"));
         for (var i = 0; i < menuItems.length; i++) {
            menuItems[i].cfg.setProperty("checked", this.isCriterionActive(menuItems[i].value));
         }
      },

      isCriterionActive : function ProductVisualCatalog_isCriterionActive(criterionId) {
         for (var i = 0; i < this.activeCriteria.length; i++) {
            if (this.activeCriteria[i].id === criterionId) {
               return true;
            }
         }
         return false;
      },

      getCriterionText : function ProductVisualCatalog_getCriterionText(activeCriterion) {
         return this.msg("criterion.chip", this.msg("criterion." + activeCriterion.id), activeCriterion.label);
      },

      getCriteriaText : function ProductVisualCatalog_getCriteriaText() {
         var texts = [];

         for (var i = 0; i < this.activeCriteria.length; i++) {
            texts.push(this.getCriterionText(this.activeCriteria[i]));
         }
         return texts.join(", ");
      },

      onAddCriterion : function ProductVisualCatalog_onAddCriterion(p_sType, p_aArgs) {
         var menuItem = p_aArgs[1], criterion = menuItem ? this.findCriterion(menuItem.value) : null;

         if (criterion !== null) {
            this.pendingCriterion = criterion;
            this.loadCriterionValues(criterion);
         }
      },

      loadCriterionValues : function ProductVisualCatalog_loadCriterionValues(criterion) {
         var dataSource = criterion.ds.replace(TYPE_PLACEHOLDER, encodeURIComponent(this.currentType));

         Alfresco.util.Ajax.jsonGet({
            url : Alfresco.constants.PROXY_URI + dataSource + (dataSource.indexOf("?") === -1 ? "?" : "&") + "q=" + encodeURIComponent(ALL_VALUES_QUERY) + "&pageSize=" + CRITERION_VALUES_PAGE_SIZE,
            successCallback : {
               fn : function ProductVisualCatalog_onCriterionValues(response) {
                  if (this.pendingCriterion === criterion) {
                     this.showCriterionPicker(criterion, response.json && response.json.result ? response.json.result : []);
                  }
               },
               scope : this
            },
            failureMessage : this.msg("message.criterion.failure")
         });
      },

      showCriterionPicker : function ProductVisualCatalog_showCriterionPicker(criterion, values) {
         var select = Dom.get(this.id + "-criterionValues"), html = '<option value="">' + $html(this.msg(values.length > 0 ? "criterion.choose" : "criterion.empty")) + '</option>';

         for (var i = 0; i < values.length; i++) {
            html += '<option value="' + $html(values[i].value) + '">' + $html(values[i].name) + '</option>';
         }
         select.innerHTML = html;
         Dom.get(this.id + "-criterionPickerLabel").innerHTML = $html(this.msg("criterion." + criterion.id));
         Dom.removeClass(this.id + "-criterionPicker", CLASS_HIDDEN);
         select.focus();
      },

      hideCriterionPicker : function ProductVisualCatalog_hideCriterionPicker() {
         this.pendingCriterion = null;
         Dom.addClass(this.id + "-criterionPicker", CLASS_HIDDEN);
      },

      onCriterionValueChange : function ProductVisualCatalog_onCriterionValueChange() {
         var select = Dom.get(this.id + "-criterionValues"), option = select.options[select.selectedIndex];

         if (this.pendingCriterion !== null && option && option.value) {
            this.setCriterion(this.pendingCriterion.id, option.value, option.text);
            this.hideCriterionPicker();
            this.reload();
         }
      },

      setCriterion : function ProductVisualCatalog_setCriterion(criterionId, value, label) {
         this.removeCriterion(criterionId);
         this.activeCriteria.push({
            id : criterionId,
            value : value,
            label : label
         });
         this.saveCriteria();
      },

      removeCriterion : function ProductVisualCatalog_removeCriterion(criterionId) {
         var kept = [];

         for (var i = 0; i < this.activeCriteria.length; i++) {
            if (this.activeCriteria[i].id !== criterionId) {
               kept.push(this.activeCriteria[i]);
            }
         }
         this.activeCriteria = kept;
      },

      /**
       * Click dispatching
       */

      onClick : function ProductVisualCatalog_onClick(e) {
         var el = this.findActionElement(Event.getTarget(e));

         if (el !== null) {
            Event.preventDefault(e);
            this.runAction(el.getAttribute(ACTION_ATTRIBUTE), el);
         }
      },

      findActionElement : function ProductVisualCatalog_findActionElement(el) {
         var root = Dom.get(this.id);

         while (el && el !== root && el.getAttribute) {
            if (el.getAttribute(ACTION_ATTRIBUTE)) {
               return el;
            }
            el = el.parentNode;
         }
         return null;
      },

      runAction : function ProductVisualCatalog_runAction(action, el) {
         if (action === ACTION_FAVOURITE) {
            this.toggleFavourite(el);
         } else if (action === ACTION_FAMILY) {
            this.selectFamily(el.getAttribute("data-family"));
         } else if (action === ACTION_VIEW) {
            this.setView(el.getAttribute("data-view"));
         } else if (action === ACTION_REMOVE_CRITERION) {
            this.removeCriterion(el.getAttribute("data-criterion"));
            this.saveCriteria();
            this.reload();
         } else if (action === ACTION_CANCEL_CRITERION) {
            this.hideCriterionPicker();
         } else if (action === ACTION_CLEAR_CRITERIA) {
            this.activeCriteria = [];
            this.saveCriteria();
            this.reload();
         }
      },

      /**
       * Grid or list
       */

      setView : function ProductVisualCatalog_setView(view) {
         if (view !== this.currentView) {
            this.currentView = view === VIEW_LIST ? VIEW_LIST : VIEW_GRID;
            this.savePreference(PREFERENCE_VIEW, this.currentView);
            this.applyView();
         }
      },

      applyView : function ProductVisualCatalog_applyView() {
         var isList = this.currentView === VIEW_LIST;

         Dom[isList ? "addClass" : "removeClass"](this.id + "-cards", CLASS_LIST_VIEW);
         Dom[isList ? "addClass" : "removeClass"](this.id + "-viewList", CLASS_SELECTED);
         Dom[isList ? "removeClass" : "addClass"](this.id + "-viewGrid", CLASS_SELECTED);
      },

      /**
       * Search
       */

      onSearchKeyDown : function ProductVisualCatalog_onSearchKeyDown(e) {
         if (Event.getCharCode(e) === ENTER_KEY) {
            Event.preventDefault(e);
            this.searchTerm = this.cleanSearchTerm(Dom.get(this.id + "-searchText").value);
            this.reload();
         }
      },

      /**
       * The term is quoted inside a full text query: a quote or a backslash would break out of it.
       *
       * @method cleanSearchTerm
       */
      cleanSearchTerm : function ProductVisualCatalog_cleanSearchTerm(text) {
         var term = YAHOO.lang.trim(text.replace(/["\\()]/g, " "));

         return term.replace(/\*/g, "").length < MIN_SEARCH_LENGTH ? "" : term;
      },

      /**
       * Data loading
       */

      reload : function ProductVisualCatalog_reload() {
         this.queryExecutionId = null;
         this.loadPage(1);
      },

      /**
       * Loads the next cards when the end of the list comes into view, the body of the dashlet
       * being the element that scrolls.
       *
       * @method listenToScroll
       */
      listenToScroll : function ProductVisualCatalog_listenToScroll() {
         var me = this;

         this.scrollBody = Dom.getAncestorByClassName(Dom.get(this.id + "-cards"), SCROLLABLE_BODY_CLASS);
         if (this.scrollBody) {
            this.scrollBody.addEventListener(SCROLL_EVENT, function() {
               me.loadMoreWhenAtEnd();
            });
         }
      },

      hasMoreCards : function ProductVisualCatalog_hasMoreCards() {
         return this.items.length < this.totalRecords;
      },

      /**
       * Also called once the cards are drawn: a list shorter than the body has no end to scroll to.
       *
       * @method loadMoreWhenAtEnd
       */
      loadMoreWhenAtEnd : function ProductVisualCatalog_loadMoreWhenAtEnd() {
         var body = this.scrollBody;

         if (body && !this.loadingCards && this.hasMoreCards() && body.scrollHeight - body.scrollTop - body.clientHeight < SCROLL_END_MARGIN) {
            this.loadPage(this.currentPage + 1);
         }
      },

      /**
       * Loads a page of cards: the first one replaces the list, the next ones are added under it.
       *
       * @method loadPage
       * @param page {number} the page, from 1
       */
      loadPage : function ProductVisualCatalog_loadPage(page) {
         var requestId = ++this.lastRequestId;

         this.currentPage = page;
         this.loadingCards = true;
         if (page === 1) {
            Dom.addClass(this.id + "-cards", "pvc-loading");
         }

         Alfresco.util.Ajax.jsonPost({
            url : this.getDataUrl(),
            dataObj : this.buildRequest(page),
            successCallback : {
               fn : function ProductVisualCatalog_onPageLoaded(response) {
                  if (requestId === this.lastRequestId) {
                     this.loadingCards = false;
                     this.onPageLoaded(response.json || {}, page > 1);
                  }
               },
               scope : this
            },
            failureCallback : {
               fn : function ProductVisualCatalog_onPageFailed() {
                  if (requestId === this.lastRequestId) {
                     this.loadingCards = false;
                     if (page > 1) {
                        // The cards already shown stay: the next scroll asks for the page again
                        this.currentPage = page - 1;
                        Alfresco.util.PopupManager.displayMessage({ text : this.msg("message.load.failure") });
                     } else {
                        this.onPageLoaded({}, false);
                        this.showMessage(this.msg("message.load.failure"), "");
                     }
                  }
               },
               scope : this
            }
         });
      },

      getDataUrl : function ProductVisualCatalog_getDataUrl() {
         var hasSite = this.options.siteId.length > 0;

         return Alfresco.constants.PROXY_URI + DATA_URL + "?itemType=" + encodeURIComponent("bcpg:" + this.currentType) + "&dataListName=" + encodeURIComponent(this.currentType) + "&pageSize=" + this.options.pageSize + "&site=" + encodeURIComponent(this.options.siteId) + (hasSite ? "&repo=false&container=" + DOCUMENT_LIBRARY_CONTAINER
               : "&repo=true") + "&readOnly=true";
      },

      buildRequest : function ProductVisualCatalog_buildRequest(page) {
         var request = {
            fields : REQUESTED_FIELDS,
            page : page,
            pageSize : this.options.pageSize,
            sort : this.buildSort(),
            filter : this.buildFilter()
         };

         if (this.queryExecutionId !== null) {
            request.queryExecutionId = this.queryExecutionId;
         }
         return request;
      },

      buildSort : function ProductVisualCatalog_buildSort() {
         for (var i = 0; i < this.options.sorts.length; i++) {
            if (this.options.sorts[i].id === this.currentSort) {
               return this.options.sorts[i].field + "|" + this.options.sorts[i].ascending;
            }
         }
         return "";
      },

      /**
       * The saved criteria travel as advanced search criteria, the search term and the favourites
       * as a full text query: both are understood by the repository list webscript as they are.
       *
       * @method buildFilter
       */
      buildFilter : function ProductVisualCatalog_buildFilter() {
         var filter = {
            filterId : FILTER_FORM,
            filterData : YAHOO.lang.JSON.stringify(this.buildSearchCriteria())
         }, fullTextQuery = this.buildFullTextQuery();

         if (fullTextQuery.length > 0) {
            filter.filterParams = "fts(" + fullTextQuery + ")";
         }
         return filter;
      },

      buildSearchCriteria : function ProductVisualCatalog_buildSearchCriteria() {
         var searchCriteria = {};

         if (this.currentFilter !== FILTER_ALL && this.currentFilter !== FILTER_FAVOURITES) {
            searchCriteria[FIELD_STATE] = this.currentFilter;
         }
         for (var i = 0; i < this.activeCriteria.length; i++) {
            searchCriteria[this.findCriterion(this.activeCriteria[i].id).key] = this.activeCriteria[i].value;
         }
         return searchCriteria;
      },

      buildFullTextQuery : function ProductVisualCatalog_buildFullTextQuery() {
         var clauses = [];

         if (this.searchTerm.length > 0) {
            clauses.push(this.buildTermClause(this.searchTerm));
         }
         if (this.currentFilter === FILTER_FAVOURITES) {
            clauses.push(this.buildFavouritesClause());
         }
         return clauses.join(" AND ");
      },

      buildTermClause : function ProductVisualCatalog_buildTermClause(term) {
         var parts = [];

         for (var i = 0; i < SEARCHED_PROPERTIES.length; i++) {
            parts.push(SEARCHED_PROPERTIES[i] + ':"' + term + '"');
         }
         return "(" + parts.join(" OR ") + ")";
      },

      buildFavouritesClause : function ProductVisualCatalog_buildFavouritesClause() {
         var parts = [];

         for ( var nodeRef in this.favourites) {
            if (this.favourites.hasOwnProperty(nodeRef) && this.favourites[nodeRef]) {
               parts.push('ID:"' + nodeRef + '"');
            }
         }
         return parts.length > 0 ? "(" + parts.join(" OR ") + ")" : NO_FAVOURITE_QUERY;
      },

      /**
       * @method onPageLoaded
       * @param json {Object} the page of items
       * @param isNextPage {boolean} true when the items come under the cards already shown
       */
      onPageLoaded : function ProductVisualCatalog_onPageLoaded(json, isNextPage) {
         var items = json.items || [];

         this.items = isNextPage ? this.items.concat(items) : items;
         this.totalRecords = json.totalRecords || 0;
         this.queryExecutionId = json.queryExecutionId || null;
         if (!isNextPage) {
            this.selectedFamily = null;
            if (this.scrollBody) {
               this.scrollBody.scrollTop = 0;
            }
         }
         if (items.length === 0) {
            // A page shorter than announced: nothing more to ask for
            this.totalRecords = this.items.length;
         }

         Dom.removeClass(this.id + "-cards", "pvc-loading");
         this.renderFamilies();
         this.renderCards();
         this.renderSummary();
         this.renderFooter();
         this.loadMoreWhenAtEnd();
      },

      /**
       * Family chips: a quick filter over the cards of the displayed page
       */

      getFieldValue : function ProductVisualCatalog_getFieldValue(item, field, key) {
         var data = item.itemData ? item.itemData[field] : null;

         if (YAHOO.lang.isArray(data)) {
            data = data[0];
         }
         return data && data[key] !== undefined && data[key] !== null ? data[key] : "";
      },

      getFamily : function ProductVisualCatalog_getFamily(item) {
         return String(this.getFieldValue(item, FIELD_FAMILY, "displayValue"));
      },

      countFamilies : function ProductVisualCatalog_countFamilies() {
         var counts = {}, families = [];

         for (var i = 0; i < this.items.length; i++) {
            var family = this.getFamily(this.items[i]);
            if (family.length > 0) {
               if (!counts.hasOwnProperty(family)) {
                  counts[family] = 0;
                  families.push(family);
               }
               counts[family]++;
            }
         }
         families.sort();
         return {
            names : families,
            counts : counts
         };
      },

      renderFamilies : function ProductVisualCatalog_renderFamilies() {
         var families = this.countFamilies(), html = "";

         if (families.names.length > 1) {
            html += this.renderFamilyChip(null, this.msg("family.all"), this.items.length);
            for (var i = 0; i < families.names.length; i++) {
               html += this.renderFamilyChip(families.names[i], families.names[i], families.counts[families.names[i]]);
            }
         }
         Dom.get(this.id + "-families").innerHTML = html;
      },

      renderFamilyChip : function ProductVisualCatalog_renderFamilyChip(family, label, count) {
         var isSelected = family === this.selectedFamily;

         return '<a href="#" class="pvc-family-chip' + (isSelected ? " " + CLASS_SELECTED : "") + '" ' + ACTION_ATTRIBUTE + '="' + ACTION_FAMILY + '" data-family="' + $html(family === null ? ""
               : family) + '">' + $html(label) + ' <span class="pvc-family-count">' + count + '</span></a>';
      },

      selectFamily : function ProductVisualCatalog_selectFamily(family) {
         this.selectedFamily = family ? family : null;
         this.renderFamilies();
         this.renderCards();
      },

      /**
       * Cards
       */

      renderCards : function ProductVisualCatalog_renderCards() {
         var html = "";

         for (var i = 0; i < this.items.length; i++) {
            if (this.selectedFamily === null || this.getFamily(this.items[i]) === this.selectedFamily) {
               html += this.renderCard(this.items[i], i);
            }
         }
         if (html.length === 0) {
            this.showEmptyMessage();
         } else {
            this.replaceCards(html);
            this.watchVisuals();
         }
      },

      showMessage : function ProductVisualCatalog_showMessage(title, description) {
         this.replaceCards(this.renderMessage(title, description, ""));
      },

      /**
       * No product to show: when saved criteria apply, they are the likely cause, so the message offers to remove them.
       *
       * @method showEmptyMessage
       */
      showEmptyMessage : function ProductVisualCatalog_showEmptyMessage() {
         var action = "";

         if (this.activeCriteria.length > 0) {
            action = '<button type="button" class="pvc-empty-action" ' + ACTION_ATTRIBUTE + '="' + ACTION_CLEAR_CRITERIA + '">' + $html(this.msg("criteria.clear")) + '</button>';
         }
         this.replaceCards(this.renderMessage(this.msg("empty.product.title"), this.msg("empty.product.description"), action));
      },

      renderMessage : function ProductVisualCatalog_renderMessage(title, description, actionHtml) {
         return '<div class="pvc-empty"><h3>' + $html(title) + '</h3><span>' + $html(description) + '</span>' + actionHtml + '</div>';
      },

      /**
       * The listeners watching the visuals of the cards being replaced are released first:
       * YUI would otherwise keep them, and the images they hold, for as long as the page lives.
       *
       * @method replaceCards
       */
      replaceCards : function ProductVisualCatalog_replaceCards(html) {
         var cards = Dom.get(this.id + "-cards");

         Event.purgeElement(cards, true);
         cards.innerHTML = html;
      },

      /**
       * The row level date is already formatted by the repository: the relative label needs the ISO value of the field.
       *
       * @return {string} HTML, the relative time helper already returns markup
       */
      getModifiedLabel : function ProductVisualCatalog_getModifiedLabel(item) {
         var modified = this.getFieldValue(item, FIELD_MODIFIED, "value");
         return modified ? $relTime(modified) : $html(String(item.modifiedOn || ""));
      },

      renderCard : function ProductVisualCatalog_renderCard(item, index) {
         var html = '<div class="pvc-card" data-index="' + index + '">';

         html += this.renderVisual(item) + this.renderScore(item);
         html += '<div class="pvc-info"><h3 class="pvc-name"><a class="theme-color-1" href="' + this.getEntityUrl(item, LIST_PROPERTIES) + '">' + $html(this.getName(item)) + '</a></h3>';
         html += '<div class="pvc-meta">' + this.renderState(item) + '<span class="pvc-family">' + $html(this.getFamily(item)) + '</span></div>';
         html += '<div class="pvc-modified">' + this.msg("card.modified", this.getModifiedLabel(item)) + '</div></div>';
         html += this.renderActions(item) + '</div>';

         return html;
      },

      getName : function ProductVisualCatalog_getName(item) {
         return String(this.getFieldValue(item, FIELD_NAME, "displayValue"));
      },

      getSiteId : function ProductVisualCatalog_getSiteId(item) {
         return item.site && item.site.shortName ? item.site.shortName : null;
      },

      /**
       * An external user reads the entity through its supplier group, not through a site membership:
       * he is sent to the wizard, outside the site context, like in the product catalog dashlet.
       *
       * @method getEntityUrl
       */
      getEntityUrl : function ProductVisualCatalog_getEntityUrl(item, list) {
         if (this.options.isExternalUser) {
            return beCPG.util.entityURL(null, item.nodeRef, item.itemType, null, LIST_WIZARD);
         }
         return beCPG.util.entityURL(this.getSiteId(item), item.nodeRef, item.itemType, null, list);
      },

      getThumbnailUrl : function ProductVisualCatalog_getThumbnailUrl(item, thumbnailName) {
         return Alfresco.constants.PROXY_URI + "api/node/" + new Alfresco.util.NodeRef(item.nodeRef).uri + "/content/thumbnails/" + encodeURIComponent(thumbnailName) + "?c=queue&ph=false&lastModified=" + encodeURIComponent(item.modifiedOn || "");
      },

      renderVisual : function ProductVisualCatalog_renderVisual(item) {
         return '<a class="pvc-visual" href="' + this.getEntityUrl(item, LIST_PROPERTIES) + '" aria-label="' + $html(this.getName(item)) + '"><img loading="lazy" alt="" src="' + this.getThumbnailUrl(item, this.options.thumbnailFallbackName) + '" ' + PICTURE_ATTRIBUTE + '="' + this
               .getThumbnailUrl(item, this.options.thumbnailName) + '" /><span class="pvc-missing-label">' + $html(this.msg("card.visual.missing")) + '</span></a>';
      },

      /**
       * Image events do not bubble: each visual is watched to frame a type icon or move a picture to the
       * larger rendition once the small one is loaded, and to fall back on the small rendition, then on the
       * missing visual placeholder, on error.
       *
       * @method watchVisuals
       */
      watchVisuals : function ProductVisualCatalog_watchVisuals() {
         var images = Dom.get(this.id + "-cards").getElementsByTagName("img");

         for (var i = 0; i < images.length; i++) {
            Event.addListener(images[i], "error", this.onVisualError, images[i], this);
            Event.addListener(images[i], "load", this.onVisualLoad, images[i], this);
            if (images[i].complete && images[i].naturalWidth > 0) {
               this.showVisual(images[i]);
            }
         }
      },

      onVisualLoad : function ProductVisualCatalog_onVisualLoad(e, image) {
         this.showVisual(image);
      },

      /**
       * Runs once, on the small rendition: a type icon is framed, a picture moves to the larger rendition.
       *
       * @method showVisual
       */
      showVisual : function ProductVisualCatalog_showVisual(image) {
         var picture = image.getAttribute(PICTURE_ATTRIBUTE);

         if (!picture) {
            return;
         }
         image.removeAttribute(PICTURE_ATTRIBUTE);
         if (this.isIconVisual(image)) {
            Dom.addClass(image.parentNode, CLASS_ICON_VISUAL);
         } else {
            image.setAttribute(FALLBACK_ATTRIBUTE, image.src);
            image.src = picture;
         }
      },

      isIconVisual : function ProductVisualCatalog_isIconVisual(image) {
         return image.naturalWidth === image.naturalHeight && beCPG.util.contains(ICON_VISUAL_SIZES, image.naturalWidth);
      },

      onVisualError : function ProductVisualCatalog_onVisualError(e, image) {
         var fallback = image.getAttribute(FALLBACK_ATTRIBUTE);

         image.removeAttribute(PICTURE_ATTRIBUTE);
         if (fallback) {
            image.removeAttribute(FALLBACK_ATTRIBUTE);
            image.src = fallback;
         } else {
            Dom.addClass(image.parentNode, CLASS_MISSING_VISUAL);
         }
      },

      getScore : function ProductVisualCatalog_getScore(item) {
         var raw = this.getFieldValue(item, FIELD_SCORE, "value"), score = null;

         try {
            score = raw ? parseFloat(YAHOO.lang.JSON.parse(raw).global) : null;
         } catch (e) {
            score = null;
         }
         return score === null || isNaN(score) ? null : Math.max(0, Math.min(100, Math.floor(score)));
      },

      renderScore : function ProductVisualCatalog_renderScore(item) {
         var score = this.getScore(item), level = "low";

         if (score === null) {
            return "";
         }
         if (score >= SCORE_HIGH) {
            level = "high";
         } else if (score >= SCORE_MEDIUM) {
            level = "medium";
         }
         return '<span class="pvc-score pvc-score-' + level + '" title="' + $html(this.msg("card.score")) + '">' + $html(this.msg("card.score.value", score)) + '</span>';
      },

      getStateLabel : function ProductVisualCatalog_getStateLabel(state) {
         var key = "filter." + state, label = this.msg(key);

         return label === key ? state : label;
      },

      renderState : function ProductVisualCatalog_renderState(item) {
         var state = String(this.getFieldValue(item, FIELD_STATE, "value"));

         if (state.length === 0) {
            return "";
         }
         return '<span class="product-state entity-' + $html(state) + '"><span class="state-bracket">[</span>' + $html(this.getStateLabel(state)) + '<span class="state-bracket">]</span></span>';
      },

      renderActions : function ProductVisualCatalog_renderActions(item) {
         var html = '<div class="pvc-actions">' + this.renderFavourite(item);

         if (!this.options.isExternalUser) {
            html += '<a class="pvc-action pvc-action-reports" href="' + this.getEntityUrl(item, LIST_REPORTS) + '" title="' + $html(this.msg("card.action.reports")) + '"></a>';
            html += '<a class="pvc-action pvc-action-characteristics" href="' + this.getEntityUrl(item, null) + '" title="' + $html(this.msg("card.action.characteristics")) + '"></a>';
         }
         return html + '</div>';
      },

      renderFavourite : function ProductVisualCatalog_renderFavourite(item) {
         var isFavourite = this.favourites[item.nodeRef] === true;

         return '<a href="#" class="pvc-action pvc-action-favourite' + (isFavourite ? " " + CLASS_ENABLED : "") + '" ' + ACTION_ATTRIBUTE + '="' + ACTION_FAVOURITE + '" data-noderef="' + $html(item.nodeRef) + '" title="' + $html(this
               .msg(isFavourite ? "card.favourite.remove" : "card.favourite.add")) + '"></a>';
      },

      /**
       * Favourites, kept in the same preference as the product catalog dashlet and the document library
       */

      toggleFavourite : function ProductVisualCatalog_toggleFavourite(el) {
         var nodeRef = el.getAttribute("data-noderef"), isFavourite = this.favourites[nodeRef] !== true;

         this.showFavourite(el, nodeRef, isFavourite);
         this.services.preferences[isFavourite ? "add" : "remove"].call(this.services.preferences, Alfresco.service.Preferences.FAVOURITE_FOLDERS, nodeRef, {
            failureCallback : {
               fn : function ProductVisualCatalog_onFavouriteFailed() {
                  this.showFavourite(el, nodeRef, !isFavourite);
                  Alfresco.util.PopupManager.displayPrompt({
                     text : this.msg("message.favourite.failure")
                  });
               },
               scope : this
            }
         });
      },

      showFavourite : function ProductVisualCatalog_showFavourite(el, nodeRef, isFavourite) {
         this.favourites[nodeRef] = isFavourite;
         Dom[isFavourite ? "addClass" : "removeClass"](el, CLASS_ENABLED);
         el.title = this.msg(isFavourite ? "card.favourite.remove" : "card.favourite.add");
      },

      /**
       * Title bar summary, footer and pager
       */

      renderSummary : function ProductVisualCatalog_renderSummary() {
         var criteriaText = this.getCriteriaText(), countText = this.countMsg("summary.count", this.totalRecords, this.totalRecords);

         Dom.get(this.id + "-summary").innerHTML = $html(criteriaText.length > 0 ? this.msg("summary.filtered", criteriaText, countText) : countText);
      },

      /**
       * Message whose noun agrees with a count: the ".single" variant is used for one item
       *
       * @method countMsg
       * @param {string} key the message key of the plural form
       * @param {number} count the number the noun agrees with
       * @return {string} the message, formatted with the remaining arguments
       */
      countMsg : function ProductVisualCatalog_countMsg(key, count) {
         var args = Array.prototype.slice.call(arguments, 2);

         args.unshift(count === 1 ? key + SINGLE_MESSAGE_SUFFIX : key);
         return this.msg.apply(this, args);
      },

      renderFooter : function ProductVisualCatalog_renderFooter() {
         var range = "";

         if (this.items.length > 0) {
            range = this.countMsg("footer.range", this.totalRecords, 1, this.items.length, this.totalRecords);
         }
         Dom.get(this.id + "-range").innerHTML = $html(range);
      }

   });
})();
