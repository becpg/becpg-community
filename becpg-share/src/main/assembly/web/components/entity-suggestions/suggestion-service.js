/**
 * AI Suggestions Service.
 *
 * @namespace beCPG.service
 * @class beCPG.service.AiSuggestion
 */
(function() {

	var Dom = YAHOO.util.Dom, Event = YAHOO.util.Event;

	/**
	 * User preference holding the width of the docked suggestions panel
	 */
	var PREF_DOCKED_WIDTH = "fr.becpg.aiSuggestion.dockedWidth";

	/**
	 * Default size of the floating panel and margin kept around it inside the window
	 */
	var FLOATING_WIDTH = 750, FLOATING_HEIGHT = 650, VIEWPORT_MARGIN = 20;

	/**
	 * Docked panel sizing: a share of the window by default, bounded by a minimum width
	 * and by the room kept for the page (document preview) on its left
	 */
	var DOCKED_DEFAULT_RATIO = 0.45, DOCKED_DEFAULT_MIN_WIDTH = 600, DOCKED_MIN_WIDTH = 400, PAGE_MIN_WIDTH = 320;

	/**
	 * CSS custom property holding the width of the docked panel on the body, read by the components
	 * that must stay clear of it (AI chat launcher)
	 */
	var DOCKED_WIDTH_PROPERTY = "--suggestion-panel-width";

	/**
	 * CSS custom property holding the top of the docked panel: the bottom of a fixed Share header,
	 * so that the header never covers the title bar and the close button of the panel
	 */
	var DOCKED_TOP_PROPERTY = "--suggestion-panel-top";

	/**
	 * Id of the Share header
	 */
	var SHARE_HEADER_ID = "SHARE_HEADER";

	/**
	 * Class set on the iframe container while the suggestions application loads
	 */
	var LOADING_CLASS = "loading";

	/**
	 * AiSuggestion constructor.
	 *
	 * @return {beCPG.service.AiSuggestion} The new beCPG.service.AiSuggestion instance
	 * @constructor
	 */
	beCPG.service.AiSuggestion = function AiSuggestion_constructor() {
		beCPG.service.AiSuggestion.superclass.constructor.call(this);
		this.resizeData = {
			isResizing: false,
			startX: 0,
			startY: 0,
			startWidth: FLOATING_WIDTH,
			startHeight: FLOATING_HEIGHT,
			currentWidth: FLOATING_WIDTH,
			currentHeight: FLOATING_HEIGHT
		};
		this.docked = false;
		this.dockedWidth = null;
		return this;
	};

	YAHOO.extend(beCPG.service.AiSuggestion, Alfresco.service.BaseService,
		{
			/**
			 * Check if AI suggestions are available for the given record
			 *
			 * @method isEnabled
			 * @param record {object} Record object representing a node
			 * @return {boolean} True if AI suggestions are enabled for this node
			 */
			isEnabled: function(record) {
				if (!record || record.jsNode.isContainer) {
					return false;
				}

				// Check if the node has the bcpg:aiValidationAspect
				var node = record.node || {};
				var aspects = node.aspects || [];
				if (aspects.indexOf("bcpg:aiValidationAspect") === -1) {
					return false;
				}

				// Check if the node has the bcpg:aiValidationDate property and it's not empty
				var properties = record.jsNode.properties || {};
				var aiValidationDate = properties["bcpg:aiValidationDate"];

				return aiValidationDate !== undefined && aiValidationDate !== null && aiValidationDate !== "";
			},

			/**
			 * Show the AI suggestions panel for the given node reference
			 *
			 * @method showSuggestions
			 * @param record {object} Record object representing a node
			 * @param event {object} Optional event object (used for positioning the overlay)
			 * @param config {object} Optional configuration: { docked: true } shows the panel as a
			 *        resizable side panel on the right of the page instead of a floating overlay
			 * @return {boolean} True if suggestions were shown, false otherwise
			 */
			showSuggestions: function(record, event, config) {
				var me = this;
				var targetEl = me._findTargetElement(event);

				if (!me.widgets) {
					me.widgets = {};
				}
				me.docked = !!(config && config.docked);

				// Build the iframe URL for this node
				var listIdParam = record.listId ? '&listId=' + encodeURIComponent(record.listId) : '';
				var iframeUrl = Alfresco.constants.URL_CONTEXT + 'proxy/ai/suggestions?ticket=' +
				    beCPG.constants.AI_AUTH_TOKEN + '&nodeRef=' + record.nodeRef +
					'&locale=' + Alfresco.constants.JS_LOCALE + listIdParam;

				if (!me.widgets.overlay) {
					me._createOverlay(iframeUrl, targetEl);
					me.currentNodeRef = record.nodeRef;
					me.currentListId = record.listId || null;
				}
				else {
					// Check if nodeRef or listId has changed and update iframe src if needed
					if (me.currentNodeRef !== record.nodeRef || me.currentListId !== (record.listId || null)) {
						var iframe = me.widgets.overlay.element.getElementsByTagName("iframe")[0];
						if (iframe) {
							me._markLoading(me.widgets.overlay.element);
							iframe.src = iframeUrl;
							me.currentNodeRef = record.nodeRef;
							me.currentListId = record.listId || null;
						}
					}

					me.widgets.overlay.cfg.setProperty("context", me._getContext(targetEl));
				}

				me._applyLayout();
				me.widgets.overlay.show();

				return true;
			},

			/**
			 * Find the element the floating overlay is aligned on
			 *
			 * @method _findTargetElement
			 * @param event {object} Event or element the panel was opened from
			 * @return {HTMLElement} The anchor element
			 * @private
			 */
			_findTargetElement: function(event) {
				var targetEl = null;
				if (event) {
					if (event.nodeType) {
						targetEl = event;
					} else if (event.target) {
						targetEl = event.target;
						while (targetEl && !Dom.hasClass(targetEl, "ai-suggestion-action")) {
							targetEl = targetEl.parentNode;
						}
					}
				}
				return targetEl || Dom.getElementsByClassName("ai-suggestion-action", "a")[0];
			},

			/**
			 * Overlay context: under the anchor, refreshed when the window is resized
			 *
			 * @method _getContext
			 * @param targetEl {HTMLElement} The anchor element
			 * @return {Array} YUI overlay context configuration
			 * @private
			 */
			_getContext: function(targetEl) {
				return [targetEl, "tl", "bl", ["beforeShow", "windowResize"]];
			},

			/**
			 * Create the overlay holding the suggestions iframe and wire its buttons and handles
			 *
			 * @method _createOverlay
			 * @param iframeUrl {string} URL of the suggestions application
			 * @param targetEl {HTMLElement} The anchor element
			 * @private
			 */
			_createOverlay: function(iframeUrl, targetEl) {
				var me = this;
				var overlayEl = document.createElement("div");
				Dom.addClass(overlayEl, "yuimenu");
				Dom.addClass(overlayEl, "suggestion-overlay");
				overlayEl.innerHTML = me._buildOverlayHtml(iframeUrl);

				me.widgets.overlay = Alfresco.util.createYUIOverlay(overlayEl, {
					context: me._getContext(targetEl),
					constraintoviewport: true,
					effect: {
						effect: YAHOO.widget.ContainerEffect.FADE,
						duration: 0.25
					},
					visible: false
				}, {
					type: YAHOO.widget.Panel
				});
				me.widgets.overlay.render(Dom.get("doc3"));
				me.widgets.overlay.showEvent.subscribe(me._reservePageSpace, me, true);
				me.widgets.overlay.hideEvent.subscribe(me._releasePageSpace, me, true);

				Event.addListener(overlayEl, "click", function(e) {
					Event.stopPropagation(e);
				});

				me._initHeaderButtons(overlayEl);
				me._initCornerResize(overlayEl);
				me._initEdgeResize(overlayEl);
				me._initLoadingState(overlayEl);

				me.isIFrameLoaded = true;
			},

			/**
			 * Show the loading state until the iframe has loaded, now and on each later load
			 *
			 * @method _initLoadingState
			 * @param overlayEl {HTMLElement} The overlay element
			 * @private
			 */
			_initLoadingState: function(overlayEl) {
				var container = Dom.getElementsByClassName("suggestion-container", "div", overlayEl)[0];
				this._markLoading(overlayEl);
				Event.addListener(overlayEl.getElementsByTagName("iframe")[0], "load", function() {
					Dom.removeClass(container, LOADING_CLASS);
				});
			},

			/**
			 * Mark the iframe container as loading
			 *
			 * @method _markLoading
			 * @param overlayEl {HTMLElement} The overlay element
			 * @private
			 */
			_markLoading: function(overlayEl) {
				Dom.addClass(Dom.getElementsByClassName("suggestion-container", "div", overlayEl)[0], LOADING_CLASS);
			},

			/**
			 * Build the overlay markup: header with its buttons, the iframe and the resize handles
			 *
			 * @method _buildOverlayHtml
			 * @param iframeUrl {string} URL of the suggestions application
			 * @return {string} The overlay inner HTML
			 * @private
			 */
			_buildOverlayHtml: function(iframeUrl) {
				var titleText = Alfresco.util.message("label.tab.suggestions") || "Suggestions";
				var fullscreenTitle = Alfresco.util.message("button.suggestions.fullscreen") || "Fullscreen";
				var closeTitle = Alfresco.util.message("button.close") || "Close";
				var resizeTitle = Alfresco.util.message("button.suggestions.resize") || "Resize";

				return '' +
					'<div class="suggestion-overlay-header">' +
					'  <span class="suggestion-overlay-title">' + titleText + '</span>' +
					'  <div class="suggestion-overlay-actions">' +
					'    <button class="suggestion-overlay-btn-fullscreen" type="button" title="' + fullscreenTitle + '"></button>' +
					'    <button class="suggestion-overlay-btn-close" type="button" title="' + closeTitle + '"></button>' +
					'  </div>' +
					'</div>' +
					'<div class="bd suggestion-container">' +
					'  <iframe src="' + iframeUrl + '" referrerpolicy="origin" ' +
					'sandbox="allow-scripts allow-same-origin allow-forms allow-popups allow-popups-to-escape-sandbox"></iframe>' +
					'</div>' +
					'<div class="suggestion-overlay-edge-handle" title="' + resizeTitle + '"></div>' +
					'<div class="suggestion-overlay-resize-handle"></div>';
			},

			/**
			 * Wire the close and fullscreen buttons
			 *
			 * @method _initHeaderButtons
			 * @param overlayEl {HTMLElement} The overlay element
			 * @private
			 */
			_initHeaderButtons: function(overlayEl) {
				var me = this;
				Event.addListener(Dom.getElementsByClassName("suggestion-overlay-btn-close", "button", overlayEl)[0], "click", function(e) {
					me.widgets.overlay.hide();
					Event.stopEvent(e);
				});

				Event.addListener(Dom.getElementsByClassName("suggestion-overlay-btn-fullscreen", "button", overlayEl)[0], "click", function(e) {
					if (Dom.hasClass(overlayEl, "fullscreen")) {
						Dom.removeClass(overlayEl, "fullscreen");
					} else {
						Dom.addClass(overlayEl, "fullscreen");
					}
					me._applyLayout();
					Event.stopEvent(e);
				});
			},

			/**
			 * Size the panel for its current mode: floating (fixed size, kept inside the window)
			 * or docked (full height side panel whose width is the user preference)
			 *
			 * @method _applyLayout
			 * @private
			 */
			_applyLayout: function() {
				var overlayEl = this.widgets.overlay.innerElement;
				var iframe = overlayEl.getElementsByTagName("iframe")[0];

				if (this.docked) {
					Dom.addClass(overlayEl, "docked");
					overlayEl.style.width = this._getDockedWidth() + "px";
					overlayEl.style.setProperty(DOCKED_TOP_PROPERTY, this._getDockedTop() + "px");
					iframe.style.width = "";
					iframe.style.height = "";
				} else {
					Dom.removeClass(overlayEl, "docked");
					overlayEl.style.width = "";
					iframe.style.width = Math.min(this.resizeData.currentWidth, Dom.getViewportWidth() - VIEWPORT_MARGIN) + "px";
					iframe.style.height = this.resizeData.currentHeight + "px";
				}
				this._reservePageSpace();
			},

			/**
			 * Top of the docked panel: under the Share header when the theme keeps it fixed on top
			 * of the page, otherwise the top of the window
			 *
			 * @method _getDockedTop
			 * @return {number} The top in pixels
			 * @private
			 */
			_getDockedTop: function() {
				var headerEl = Dom.get(SHARE_HEADER_ID);
				if (headerEl && Dom.getStyle(headerEl, "position") === "fixed") {
					return Math.max(0, Math.round(headerEl.getBoundingClientRect().bottom));
				}
				return 0;
			},

			/**
			 * Width of the docked panel: the saved user preference, otherwise a share of the window
			 *
			 * @method _getDockedWidth
			 * @return {number} The width in pixels, kept within the window
			 * @private
			 */
			_getDockedWidth: function() {
				if (this.dockedWidth === null) {
					var savedWidth = parseInt(new beCPG.service.LocalPreferences().get(PREF_DOCKED_WIDTH), 10);
					this.dockedWidth = isNaN(savedWidth) ? Math.max(DOCKED_DEFAULT_MIN_WIDTH,
						Math.round(Dom.getViewportWidth() * DOCKED_DEFAULT_RATIO)) : savedWidth;
				}
				return this._clampDockedWidth(this.dockedWidth);
			},

			/**
			 * Keep a docked width between the minimum panel width and the room left for the page
			 *
			 * @method _clampDockedWidth
			 * @param width {number} The requested width in pixels
			 * @return {number} The bounded width in pixels
			 * @private
			 */
			_clampDockedWidth: function(width) {
				var maxWidth = Math.max(DOCKED_MIN_WIDTH, Dom.getViewportWidth() - PAGE_MIN_WIDTH);
				return Math.min(maxWidth, Math.max(DOCKED_MIN_WIDTH, width));
			},

			/**
			 * While the docked panel is visible, narrow the page so that the document preview
			 * stays fully visible on the left of the panel
			 *
			 * @method _reservePageSpace
			 * @private
			 */
			_reservePageSpace: function() {
				var overlayEl = this.widgets.overlay.innerElement;
				var isDockedBeside = this.docked && this.widgets.overlay.cfg.getProperty("visible") && !Dom.hasClass(overlayEl, "fullscreen");
				this._setPageMargin(isDockedBeside ? overlayEl.offsetWidth : 0);
			},

			/**
			 * Give the whole page back when the panel is hidden
			 *
			 * @method _releasePageSpace
			 * @private
			 */
			_releasePageSpace: function() {
				this._setPageMargin(0);
			},

			/**
			 * Set the right margin of the page and let the previewer refit to its new width
			 *
			 * @method _setPageMargin
			 * @param width {number} The margin in pixels, 0 to remove it
			 * @private
			 */
			_setPageMargin: function(width) {
				var pageEl = Dom.get("doc3");
				var margin = width > 0 ? width + "px" : "";
				if (pageEl && pageEl.style.marginRight !== margin) {
					pageEl.style.marginRight = margin;
					if (width > 0) {
						Dom.addClass(document.body, "suggestion-panel-docked");
						document.body.style.setProperty(DOCKED_WIDTH_PROPERTY, margin);
					} else {
						Dom.removeClass(document.body, "suggestion-panel-docked");
						document.body.style.removeProperty(DOCKED_WIDTH_PROPERTY);
					}
					this._notifyWindowResize();
				}
			},

			/**
			 * Fire a window resize so that width dependent components (document previewer) re-layout
			 *
			 * @method _notifyWindowResize
			 * @private
			 */
			_notifyWindowResize: function() {
				var resizeEvent = document.createEvent("UIEvents");
				resizeEvent.initUIEvent("resize", true, false, window, 0);
				window.dispatchEvent(resizeEvent);
			},

			/**
			 * Run a drag on a resize handle, the iframe ignoring the mouse meanwhile
			 *
			 * @method _trackDrag
			 * @param overlayEl {HTMLElement} The overlay element
			 * @param onMove {function} Called with the mouse event on each move
			 * @param onEnd {function} Called once the mouse button is released
			 * @private
			 */
			_trackDrag: function(overlayEl, onMove, onEnd) {
				var me = this;
				var iframe = overlayEl.getElementsByTagName("iframe")[0];
				var onMouseMove = function(event) {
					if (me.resizeData.isResizing) {
						onMove(event);
					}
				};
				var onMouseUp = function() {
					me.resizeData.isResizing = false;
					iframe.style.pointerEvents = "auto";
					Dom.removeClass(overlayEl, "being-resized");
					Event.removeListener(document, "mousemove", onMouseMove);
					Event.removeListener(document, "mouseup", onMouseUp);
					onEnd();
				};

				me.resizeData.isResizing = true;
				iframe.style.pointerEvents = "none";
				Dom.addClass(overlayEl, "being-resized");
				Event.addListener(document, "mousemove", onMouseMove);
				Event.addListener(document, "mouseup", onMouseUp);
			},

			/**
			 * Bottom right corner handle: resizes the floating panel in both directions
			 *
			 * @method _initCornerResize
			 * @param overlayEl {HTMLElement} The overlay element
			 * @private
			 */
			_initCornerResize: function(overlayEl) {
				var me = this;
				Event.addListener(Dom.getElementsByClassName("suggestion-overlay-resize-handle", "div", overlayEl)[0], "mousedown", function(e) {
					Event.preventDefault(e);
					if (me.docked || Dom.hasClass(overlayEl, "fullscreen")) {
						return;
					}
					var iframe = overlayEl.getElementsByTagName("iframe")[0];
					me.resizeData.startX = e.clientX;
					me.resizeData.startY = e.clientY;
					me.resizeData.startWidth = iframe.offsetWidth;
					me.resizeData.startHeight = iframe.offsetHeight;

					me._trackDrag(overlayEl, function(event) {
						me.resizeData.currentWidth = Math.max(350, me.resizeData.startWidth + event.clientX - me.resizeData.startX);
						me.resizeData.currentHeight = Math.max(400, me.resizeData.startHeight + event.clientY - me.resizeData.startY);
						iframe.style.width = me.resizeData.currentWidth + "px";
						iframe.style.height = me.resizeData.currentHeight + "px";
					}, function() {});
				});
			},

			/**
			 * Left edge handle: resizes the docked panel horizontally and saves the width
			 * as a user preference
			 *
			 * @method _initEdgeResize
			 * @param overlayEl {HTMLElement} The overlay element
			 * @private
			 */
			_initEdgeResize: function(overlayEl) {
				var me = this;
				Event.addListener(Dom.getElementsByClassName("suggestion-overlay-edge-handle", "div", overlayEl)[0], "mousedown", function(e) {
					Event.preventDefault(e);
					if (!me.docked || Dom.hasClass(overlayEl, "fullscreen")) {
						return;
					}
					me.resizeData.startX = e.clientX;
					me.resizeData.startWidth = overlayEl.offsetWidth;

					me._trackDrag(overlayEl, function(event) {
						me.dockedWidth = me._clampDockedWidth(me.resizeData.startWidth + me.resizeData.startX - event.clientX);
						overlayEl.style.width = me.dockedWidth + "px";
					}, function() {
						me._reservePageSpace();
						new beCPG.service.LocalPreferences().set(PREF_DOCKED_WIDTH, me.dockedWidth);
					});
				});
			}
		});
})();
