/**
 * Similar products: the entities that look like one or several others, read from
 * "becpg/remote/ai/similar" (one call per entity, the results merged).
 *
 * beCPG.util.findSimilarEntities serves any page (the product page among them); the
 * beCPG.component.SimilarEntitiesSearch mixin shows them in the search page, in place of the
 * results, behind a "Similar to: ..." chip that brings the search back.
 *
 * @namespace beCPG.component
 * @class beCPG.component.SimilarEntitiesSearch
 */
(function() {

	/**
	 * Turns the "Similar products" actions of the search page (results menu and row menu) on or off
	 */
	var SIMILAR_ACTION_ENABLED = true;

	var SIMILAR_URL = "becpg/remote/ai/similar", SEARCH_URL = "becpg/search", MAX_SEEDS = 5, MAX_RESULTS_PER_SEED = 20, COMPOSITION_ASPECTS = "composition",
			SIMILAR_MENU_SUFFIX = "-similar-menu", ENTITY_TYPE = "entity", CODE_PROPERTY = "prop_bcpg_code";

	/**
	 * The similar products compare the vectors of the search indexer: they are offered only while the search runs by
	 * meaning, the mode the repository offers when those vectors exist
	 */
	var LEXICAL_MODE = "lexical", HIDDEN_CLASS = "hidden";

	/**
	 * Reads the entities similar to the given ones, most similar first: one call per entity (the first
	 * MAX_SEEDS), merged rank by rank, without duplicates nor the given entities themselves.
	 *
	 * @param nodeRefs {Array} the entities to compare with
	 * @param options {object} aspects ("composition"... or empty for the whole sheet), type, maxResults
	 * @param callback {object} fn and scope, called with items (nodeRef, type, name, code, fields),
	 *            failedCount and seedCount
	 */
	beCPG.util.findSimilarEntities = function(nodeRefs, options, callback) {
		var seeds = nodeRefs.slice(0, MAX_SEEDS), responses = [], pending = seeds.length, failedCount = 0;
		if (seeds.length === 0) {
			callback.fn.call(callback.scope, {
				items : [],
				failedCount : 0,
				seedCount : 0
			});
			return;
		}
		var onDone = function(index, items, hasFailed) {
			responses[index] = items;
			failedCount += hasFailed ? 1 : 0;
			pending--;
			if (pending === 0) {
				callback.fn.call(callback.scope, {
					items : beCPG.util.mergeSimilarEntities(seeds, responses),
					failedCount : failedCount,
					seedCount : seeds.length
				});
			}
		};
		for (var i = 0; i < seeds.length; i++) {
			beCPG.util.requestSimilarEntities(seeds[i], options, i, onDone);
		}
	};

	/**
	 * The one call of the similar entities of one entity.
	 */
	beCPG.util.requestSimilarEntities = function(nodeRef, options, index, onDone) {
		var url = Alfresco.constants.PROXY_URI + SIMILAR_URL + "?nodeRef=" + encodeURIComponent(nodeRef) + "&maxResults="
				+ (options.maxResults || MAX_RESULTS_PER_SEED);
		if (options.aspects) {
			url += "&aspects=" + encodeURIComponent(options.aspects);
		}
		if (options.type) {
			url += "&type=" + encodeURIComponent(options.type);
		}
		Alfresco.util.Ajax.jsonGet({
			url : url,
			successCallback : {
				fn : function(response) {
					onDone(index, response.json && response.json.items ? response.json.items : [], false);
				}
			},
			failureCallback : {
				fn : function() {
					onDone(index, [], true);
				}
			}
		});
	};

	/**
	 * Merges the lists rank by rank: the most similar of each entity first, then the second ones...
	 */
	beCPG.util.mergeSimilarEntities = function(seeds, responses) {
		var seen = {}, merged = [], rank = 0, hasMore = true;
		for (var i = 0; i < seeds.length; i++) {
			seen[seeds[i]] = true;
		}
		while (hasMore) {
			hasMore = false;
			for (var j = 0; j < responses.length; j++) {
				var item = responses[j] ? responses[j][rank] : null;
				if (item) {
					hasMore = true;
					if (!seen[item.nodeRef]) {
						seen[item.nodeRef] = true;
						merged.push(item);
					}
				}
			}
			rank++;
		}
		return merged;
	};

	beCPG.component.SimilarEntitiesSearch = function() {
	};

	beCPG.component.SimilarEntitiesSearch.prototype = {

		/**
		 * The "Similar products" entry of the results actions menu opens a sub-menu: the whole sheet or
		 * the composition. It is removed when the action is turned off, and shown only in the semantic mode.
		 *
		 * @method setupSimilarEntities
		 * @param actionsMenu {YAHOO.widget.Menu} the results actions menu
		 */
		setupSimilarEntities : function SimilarEntitiesSearch_setupSimilarEntities(actionsMenu) {
			this.similarMenuItem = this._findSubmenuItem(actionsMenu, this.id + SIMILAR_MENU_SUFFIX);
			if (this.similarMenuItem && !SIMILAR_ACTION_ENABLED) {
				actionsMenu.removeItem(this.similarMenuItem, this.similarMenuItem.groupIndex);
				this.similarMenuItem = null;
			}
			this.updateSimilarVisibility();
		},

		/**
		 * Shows the "Similar products" entry of the results actions menu while the similar products can be searched.
		 *
		 * @method updateSimilarVisibility
		 */
		updateSimilarVisibility : function SimilarEntitiesSearch_updateSimilarVisibility() {
			if (this.similarMenuItem && this.similarMenuItem.element) {
				YAHOO.util.Dom[this.isSimilarEnabled() ? "removeClass" : "addClass"](this.similarMenuItem.element, HIDDEN_CLASS);
			}
		},

		/**
		 * @method isSimilarEnabled
		 * @return {boolean} whether the similar products can be searched: the action is on and the search runs by meaning
		 */
		isSimilarEnabled : function SimilarEntitiesSearch_isSimilarEnabled() {
			return SIMILAR_ACTION_ENABLED && !!this.searchMode && this.searchMode !== LEXICAL_MODE;
		},

		_findSubmenuItem : function SimilarEntitiesSearch__findSubmenuItem(menu, submenuId) {
			var items = menu.getItems();
			for (var i = 0; i < items.length; i++) {
				var submenu = items[i].cfg.getProperty("submenu");
				if (submenu && submenu.id === submenuId) {
					return items[i];
				}
			}
			return null;
		},

		/**
		 * The action needs at least one selected entity, and no other similar search running.
		 *
		 * @method updateSimilarButton
		 */
		updateSimilarButton : function SimilarEntitiesSearch_updateSimilarButton() {
			if (this.similarMenuItem) {
				this.similarMenuItem.cfg.setProperty("disabled", this.similarLoading === true || this._getSimilarSeeds().length === 0);
			}
		},

		_getSimilarSeeds : function SimilarEntitiesSearch__getSimilarSeeds() {
			var items = this.getSelectedItems(), seeds = [];
			for (var i = 0; i < items.length; i++) {
				if (items[i].type === ENTITY_TYPE) {
					seeds.push({
						nodeRef : items[i].nodeRef,
						name : items[i].displayName || items[i].name
					});
				}
			}
			return seeds;
		},

		/**
		 * Lists the entities similar to the selected ones in place of the results.
		 *
		 * @method findSimilarEntities
		 * @param byComposition {boolean} true to compare the compositions only
		 * @param givenSeeds {Array} nodeRef and name of the entities to compare with, the selection when not given
		 */
		findSimilarEntities : function SimilarEntitiesSearch_findSimilarEntities(byComposition, givenSeeds) {
			var seeds = givenSeeds || this._getSimilarSeeds(), nodeRefs = [];
			if (seeds.length === 0) {
				return;
			}
			for (var i = 0; i < seeds.length; i++) {
				nodeRefs.push(seeds[i].nodeRef);
			}
			var state = {
				seeds : seeds,
				byComposition : byComposition
			};
			this.similarState = state;
			this.similarLoading = true;
			this.showSearchLoading(this.msg("message.similar.searching"));
			this.updateSimilarButton();
			beCPG.util.findSimilarEntities(nodeRefs, {
				aspects : byComposition ? COMPOSITION_ASPECTS : null
			}, {
				fn : function(result) {
					if (this.similarState === state) {
						this.onSimilarEntitiesFound(result);
					}
				},
				scope : this
			});
		},

		/**
		 * Fills the result list with the similar entities, the facets and the paging put aside.
		 *
		 * @method onSimilarEntitiesFound
		 */
		onSimilarEntitiesFound : function SimilarEntitiesSearch_onSimilarEntitiesFound(result) {
			this.similarLoading = false;
			if (!this.similarState) {
				return;
			}
			if (result.seedCount > 0 && result.failedCount === result.seedCount) {
				this.hideSearchLoading();
				this.updateSimilarButton();
				this.renderAppliedFilters();
				this.renderErrorState(this.msg("message.similar.failure"));
				return;
			}
			this.hideFacets();
			this.setNotices(result.failedCount > 0 ? [ this.msg("message.similar.partial") ] : []);
			if (result.items.length === 0) {
				this.showRecords([]);
				return;
			}
			this._loadSimilarRows(result.items);
		},

		/**
		 * Reads the similar entities as the search lists them (state, hierarchy, clients...) and shows them most
		 * similar first; an entity the search does not return keeps the row built from the similar call.
		 *
		 * @param items {Array} the similar entities, most similar first
		 */
		_loadSimilarRows : function SimilarEntitiesSearch__loadSimilarRows(items) {
			var state = this.similarState, ids = [];
			for (var i = 0; i < items.length; i++) {
				ids.push("ID:\"" + items[i].nodeRef + "\"");
			}
			var url = Alfresco.constants.PROXY_URI + SEARCH_URL + "?site=&repo=true&tag=&sort=&query=&rootNode=&page=1"
					+ "&maxResults=" + items.length + "&pageSize=" + items.length
					+ "&metadataFields=" + encodeURIComponent(this.options.metadataFields || "")
					+ "&term=" + encodeURIComponent(ids.join(" OR "));
			var showRows = function(rows) {
				if (this.similarState === state) {
					this.showRecords(this._orderSimilarRows(items, rows));
				}
			};
			Alfresco.util.Ajax.jsonGet({
				url : url,
				successCallback : {
					fn : function(response) {
						showRows.call(this, response.json && response.json.items ? response.json.items : []);
					},
					scope : this
				},
				failureCallback : {
					fn : function() {
						showRows.call(this, []);
					},
					scope : this
				}
			});
		},

		/**
		 * Puts the rows of the search in the order of similarity.
		 *
		 * @param items {Array} the similar entities, most similar first
		 * @param rows {Array} the rows the search returned, in any order
		 * @return {Array} one row per similar entity
		 */
		_orderSimilarRows : function SimilarEntitiesSearch__orderSimilarRows(items, rows) {
			var rowsByNodeRef = {}, ordered = [];
			for (var i = 0; i < rows.length; i++) {
				rowsByNodeRef[rows[i].nodeRef] = rows[i];
			}
			for (var j = 0; j < items.length; j++) {
				ordered.push(rowsByNodeRef[items[j].nodeRef] || this._buildSimilarRecord(items[j]));
			}
			return ordered;
		},

		/**
		 * A result row from what the similar entities call tells: name, code and type.
		 */
		_buildSimilarRecord : function SimilarEntitiesSearch__buildSimilarRecord(item) {
			var itemData = {};
			if (item.code) {
				itemData[CODE_PROPERTY] = {
					label : this.msg("label.code"),
					value : item.code,
					displayValue : item.code
				};
			}
			return {
				nodeRef : item.nodeRef,
				name : item.name,
				displayName : item.name,
				type : ENTITY_TYPE,
				itemType : item.type,
				itemData : itemData,
				site : null,
				path : null,
				size : -1,
				tags : [],
				aspects : [],
				permissions : {
					userAccess : {}
				}
			};
		},

		/**
		 * The chip of the similar search: the entities compared, the first ones named.
		 */
		_getSimilarChip : function SimilarEntitiesSearch__getSimilarChip() {
			var seeds = this.similarState.seeds, names = [];
			for (var i = 0; i < seeds.length && i < 2; i++) {
				names.push(seeds[i].name);
			}
			var label = seeds.length > 2 ? this.msg("label.chip.similar.more", names.join(", "), seeds.length - 2) : names.join(", ");
			return {
				kind : "similar",
				field : this.msg(this.similarState.byComposition ? "label.chip.similar.composition" : "label.chip.similar"),
				label : label
			};
		},

		/**
		 * Brings the search back in place of the similar entities.
		 *
		 * @method clearSimilar
		 */
		clearSimilar : function SimilarEntitiesSearch_clearSimilar() {
			this.similarState = null;
			this.similarLoading = false;
			this.refreshSearch({});
		}
	};
})();
