/**
 * The row menu of the search results: the "more" button of a result opens the actions on that result
 * (open it, here or in a new tab, its where-used, the products similar to it, its comparison with the
 * selected products and its folder).
 *
 * The menu follows the ARIA menu pattern: the arrow keys, Home and End move between its entries, Escape
 * closes it and gives the focus back to its button, Tab closes it.
 *
 * Mixed into beCPG.custom.Search, whose results, selection and similar products it uses.
 *
 * @namespace beCPG.component
 * @class beCPG.component.SearchRowMenu
 */
(function() {

	var Dom = YAHOO.util.Dom, Event = YAHOO.util.Event, KEY = YAHOO.util.KeyListener.KEY, $html = Alfresco.util.encodeHTML;

	var ROW_MENU_SUFFIX = "-row-menu", RESULTS_SUFFIX = "-results", BUTTON_CLASS = "search-row-menu-button", ITEM_CLASS = "search-row-menu-item",
			HIDDEN_CLASS = "hidden", RECORD_ATTRIBUTE = "data-record", ACTION_ATTRIBUTE = "data-action", EXPANDED_ATTRIBUTE = "aria-expanded";

	var ACTION_OPEN = "open", ACTION_OPEN_TAB = "open-tab", ACTION_WUSED = "wused", ACTION_SIMILAR_SHEET = "similar-sheet",
			ACTION_SIMILAR_COMPOSITION = "similar-composition", ACTION_COMPARE = "compare", ACTION_FOLDER = "folder";

	var ENTITY_TYPE = "entity", PRODUCT_ASPECT = "bcpg:productAspect", WUSED_PAGE = "wused", MENU_GAP = 4, VIEWPORT_MARGIN = 8;

	beCPG.component.SearchRowMenu = function() {
	};

	beCPG.component.SearchRowMenu.prototype = {

		/**
		 * Listens to the "more" buttons of the results and to the menu they open.
		 *
		 * @method setupRowMenu
		 */
		setupRowMenu : function SearchRowMenu_setupRowMenu() {
			this.rowMenu = Dom.get(this.id + ROW_MENU_SUFFIX);
			Event.on(this.id + RESULTS_SUFFIX, "click", this.onRowMenuButtonClick, this, true);
			Event.on(this.rowMenu, "click", this.onRowMenuClick, this, true);
			Event.on(this.rowMenu, "keydown", this.onRowMenuKeyDown, this, true);
			Event.on(document, "mousedown", function(e) {
				var target = Event.getTarget(e);
				if (this.rowMenuOpener && !Dom.isAncestor(this.rowMenu, target) && target !== this.rowMenuOpener && !Dom.isAncestor(this.rowMenuOpener, target)) {
					this.closeRowMenu(false);
				}
			}, this, true);
		},

		/**
		 * The "more" button of a result row.
		 *
		 * @method renderRowMenuButton
		 * @param oRecord {object} the result
		 * @param name {string} its name
		 * @return {string} the HTML of the button
		 */
		renderRowMenuButton : function SearchRowMenu_renderRowMenuButton(oRecord, name) {
			var label = $html(this.msg("label.row.actions", name));
			return '<button type="button" class="' + BUTTON_CLASS + '" ' + RECORD_ATTRIBUTE + '="' + $html(oRecord.getId())
					+ '" aria-haspopup="menu" aria-expanded="false" aria-controls="' + this.id + ROW_MENU_SUFFIX + '" aria-label="' + label + '" title="' + label
					+ '"></button>';
		},

		/**
		 * Opens the menu of a row, or closes it when it is open on that row.
		 *
		 * @method onRowMenuButtonClick
		 */
		onRowMenuButtonClick : function SearchRowMenu_onRowMenuButtonClick(e) {
			var target = Event.getTarget(e), button = Dom.hasClass(target, BUTTON_CLASS) ? target : Dom.getAncestorByClassName(target, BUTTON_CLASS);
			if (!button) {
				return;
			}
			Event.preventDefault(e);
			if (this.rowMenuOpener === button) {
				this.closeRowMenu(true);
			} else {
				this.openRowMenu(button);
			}
		},

		/**
		 * @method openRowMenu
		 * @param button {HTMLElement} the "more" button of the row
		 */
		openRowMenu : function SearchRowMenu_openRowMenu(button) {
			var record = this.widgets.dataTable.getRecord(button.getAttribute(RECORD_ATTRIBUTE));
			if (!record) {
				return;
			}
			this.closeRowMenu(false);
			this.rowMenuRecord = record;
			this.rowMenuOpener = button;
			this.rowMenu.setAttribute("aria-label", button.getAttribute("aria-label"));
			this.rowMenu.innerHTML = this._renderRowMenuItems(record);
			Dom.removeClass(this.rowMenu, HIDDEN_CLASS);
			button.setAttribute(EXPANDED_ATTRIBUTE, "true");
			this._placeRowMenu(button);
			this._getRowMenuItems()[0].focus();
		},

		/**
		 * @method closeRowMenu
		 * @param returnFocus {boolean} true to give the focus back to the button of the row
		 */
		closeRowMenu : function SearchRowMenu_closeRowMenu(returnFocus) {
			var opener = this.rowMenuOpener;
			if (!opener) {
				return;
			}
			Dom.addClass(this.rowMenu, HIDDEN_CLASS);
			this.rowMenu.innerHTML = "";
			opener.setAttribute(EXPANDED_ATTRIBUTE, "false");
			this.rowMenuOpener = null;
			this.rowMenuRecord = null;
			if (returnFocus && opener.focus) {
				opener.focus();
			}
		},

		/**
		 * Right-aligned under its button, kept inside the window.
		 */
		_placeRowMenu : function SearchRowMenu__placeRowMenu(button) {
			var buttonXY = Dom.getXY(button), x = buttonXY[0] + button.offsetWidth - this.rowMenu.offsetWidth;
			Dom.setXY(this.rowMenu, [ Math.max(x, Dom.getDocumentScrollLeft() + VIEWPORT_MARGIN), buttonXY[1] + button.offsetHeight + MENU_GAP ]);
		},

		_renderRowMenuItems : function SearchRowMenu__renderRowMenuItems(record) {
			var url = this._getBrowseUrlForRecord(record), isEntity = record.getData("type") === ENTITY_TYPE, folder = this.getRecordFolder(record),
					html = this._renderRowMenuLink(ACTION_OPEN, this.msg("menu.row.open"), url, false)
							+ this._renderRowMenuLink(ACTION_OPEN_TAB, this.msg("menu.row.open-new-tab"), url, true);
			if (isEntity) {
				html += '<div class="search-row-menu-separator" role="separator"></div>'
						+ this._renderRowMenuLink(ACTION_WUSED, this.msg("button.wused"), this._getRowWUsedUrl(record), false);
			}
			if (isEntity && this.isSimilarEnabled()) {
				html += this._renderRowMenuSimilar();
			}
			if (this._getRowCompareNodeRefs(record).length > 1) {
				html += this._renderRowMenuButton(ACTION_COMPARE, this.msg("menu.row.compare"));
			}
			if (folder) {
				html += '<div class="search-row-menu-separator" role="separator"></div>'
						+ this._renderRowMenuLink(ACTION_FOLDER, this.msg("link.title.open-folder"), folder.url, false);
			}
			return html;
		},

		_renderRowMenuSimilar : function SearchRowMenu__renderRowMenuSimilar() {
			var headingId = this.id + ROW_MENU_SUFFIX + "-similar";
			return '<div role="group" aria-labelledby="' + headingId + '"><span id="' + headingId + '" class="search-row-menu-heading" aria-hidden="true">'
					+ $html(this.msg("button.similar")) + '</span>' + this._renderRowMenuButton(ACTION_SIMILAR_SHEET, this.msg("menu.similar.sheet"))
					+ this._renderRowMenuButton(ACTION_SIMILAR_COMPOSITION, this.msg("menu.similar.composition")) + '</div>';
		},

		_renderRowMenuLink : function SearchRowMenu__renderRowMenuLink(action, label, url, isNewTab) {
			return '<a role="menuitem" tabindex="-1" class="' + ITEM_CLASS + ' search-row-menu-' + action + '" ' + ACTION_ATTRIBUTE + '="' + action + '" href="'
					+ $html(url) + '"' + (isNewTab ? ' target="_blank" rel="noopener"' : "") + '>' + $html(label) + '</a>';
		},

		_renderRowMenuButton : function SearchRowMenu__renderRowMenuButton(action, label) {
			return '<button type="button" role="menuitem" tabindex="-1" class="' + ITEM_CLASS + ' search-row-menu-' + action + '" ' + ACTION_ATTRIBUTE + '="'
					+ action + '">' + $html(label) + '</button>';
		},

		/**
		 * The where-used page of one entity.
		 */
		_getRowWUsedUrl : function SearchRowMenu__getRowWUsedUrl(record) {
			return Alfresco.constants.URL_PAGECONTEXT + WUSED_PAGE + "?type=" + encodeURIComponent(record.getData("itemType")) + "&nodeRefs="
					+ encodeURIComponent(record.getData("nodeRef"));
		},

		/**
		 * The products compared from a row: the product of the row first, then the selected ones; empty
		 * when the row is no product.
		 */
		_getRowCompareNodeRefs : function SearchRowMenu__getRowCompareNodeRefs(record) {
			var nodeRef = record.getData("nodeRef");
			if (!Alfresco.util.arrayContains(record.getData("aspects") || [], PRODUCT_ASPECT)) {
				return [];
			}
			var nodeRefs = [ nodeRef ], selected = this._getSelectedProductNodeRefs();
			for (var i = 0; i < selected.length; i++) {
				if (selected[i] !== nodeRef) {
					nodeRefs.push(selected[i]);
				}
			}
			return nodeRefs;
		},

		/**
		 * Runs the entry picked; a link entry opens its page by itself.
		 *
		 * @method onRowMenuClick
		 */
		onRowMenuClick : function SearchRowMenu_onRowMenuClick(e) {
			var target = Event.getTarget(e), item = Dom.hasClass(target, ITEM_CLASS) ? target : Dom.getAncestorByClassName(target, ITEM_CLASS);
			if (!item || !this.rowMenuRecord) {
				return;
			}
			var record = this.rowMenuRecord, action = item.getAttribute(ACTION_ATTRIBUTE);
			if (item.tagName === "A") {
				this.closeRowMenu(false);
				return;
			}
			Event.preventDefault(e);
			this.closeRowMenu(true);
			if (action === ACTION_SIMILAR_SHEET || action === ACTION_SIMILAR_COMPOSITION) {
				this.findSimilarEntities(action === ACTION_SIMILAR_COMPOSITION, [ {
					nodeRef : record.getData("nodeRef"),
					name : record.getData("displayName") || record.getData("name")
				} ]);
			} else if (action === ACTION_COMPARE) {
				beCPG.util.compareEntities(this, this._getRowCompareNodeRefs(record));
			}
		},

		/**
		 * @method onRowMenuKeyDown
		 */
		onRowMenuKeyDown : function SearchRowMenu_onRowMenuKeyDown(e) {
			var items = this._getRowMenuItems(), index = items.indexOf(document.activeElement);
			switch (e.keyCode) {
			case KEY.DOWN:
				this._focusRowMenuItem(e, items, (index + 1) % items.length);
				break;
			case KEY.UP:
				this._focusRowMenuItem(e, items, (index - 1 + items.length) % items.length);
				break;
			case KEY.HOME:
				this._focusRowMenuItem(e, items, 0);
				break;
			case KEY.END:
				this._focusRowMenuItem(e, items, items.length - 1);
				break;
			case KEY.ESCAPE:
				Event.stopEvent(e);
				this.closeRowMenu(true);
				break;
			case KEY.TAB:
				// the focus goes on from the button of the row
				this.closeRowMenu(true);
				break;
			}
		},

		_focusRowMenuItem : function SearchRowMenu__focusRowMenuItem(e, items, index) {
			Event.preventDefault(e);
			items[index].focus();
		},

		_getRowMenuItems : function SearchRowMenu__getRowMenuItems() {
			return Array.prototype.slice.call(Dom.getElementsByClassName(ITEM_CLASS, null, this.rowMenu));
		}
	};
})();
