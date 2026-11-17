/*******************************************************************************
 * Copyright (C) 2010-2026 beCPG.
 * 
 * This file is part of beCPG
 * 
 * beCPG is free software: you can redistribute it and/or modify it under the
 * terms of the GNU Lesser General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option) any
 * later version.
 * 
 * beCPG is distributed in the hope that it will be useful, but WITHOUT ANY
 * WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR
 * A PARTICULAR PURPOSE. See the GNU Lesser General Public License for more
 * details.
 * 
 * You should have received a copy of the GNU Lesser General Public License
 * along with beCPG. If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
(function() {

	var Dom = YAHOO.util.Dom, FOOTER_CLASS = "sticky-footer", FOOTER_ID = "alf-ft", REFIT_EVENTS = [ "dataGridReady", "refreshFloatingHeader" ];

	/**
	 * Keeps a dashlet view (a resizable list above a row of lists) as tall as the window: the view gets the
	 * height left between its top and the page footer. The view style lays it out as a column whose lower row
	 * takes what the upper list leaves, so the lower lists follow the resize handle of the upper one and stay
	 * on the footer. The upper list taller than the window pushes the footer down and the page scrolls.
	 *
	 * @param viewId {String} the id of the view element
	 * @constructor
	 */
	beCPG.component.DashletViewLayout = function(viewId) {
		this.viewId = viewId;
		YAHOO.util.Event.addListener(window, "resize", this.fit, this, true);
		for (var i = 0; i < REFIT_EVENTS.length; i++) {
			YAHOO.Bubbling.on(REFIT_EVENTS[i], this.fit, this);
		}
		this.fit();
		return this;
	};

	beCPG.component.DashletViewLayout.prototype = {

		/**
		 * Gives the view the height left in the window. Run again whenever the page above the view changes,
		 * as the lists load or the full screen layout hides the page header.
		 *
		 * @method fit
		 */
		fit : function DashletViewLayout_fit() {
			var view = Dom.get(this.viewId);
			if (view !== null) {
				Dom.setStyle(view, "min-height", this.getAvailableHeight(view) + "px");
			}
		},

		/**
		 * Measures the height left to the view: the window height minus what the page shows above and below
		 * it. The view is first made as tall as the window, so that the footer leaves the window bottom and
		 * sits right under the content, where the space below the view can be measured.
		 *
		 * @method getAvailableHeight
		 * @param view {HTMLElement} the view element
		 * @return {Number} the height in pixels, never negative
		 */
		getAvailableHeight : function DashletViewLayout_getAvailableHeight(view) {
			var windowHeight = Dom.getViewportHeight(), footer = this.getFooter(), viewTop, spaceBelow = 0;
			Dom.setStyle(view, "min-height", windowHeight + "px");
			viewTop = Dom.getY(view);
			if (footer !== null) {
				spaceBelow = Dom.getY(footer) + footer.offsetHeight - viewTop - view.offsetHeight;
			}
			return Math.max(0, windowHeight - viewTop - spaceBelow);
		},

		/**
		 * @method getFooter
		 * @return {HTMLElement} the page footer, or null when the page has none
		 */
		getFooter : function DashletViewLayout_getFooter() {
			var footers = Dom.getElementsByClassName(FOOTER_CLASS, "div", document.body);
			return footers.length > 0 ? footers[0] : Dom.get(FOOTER_ID);
		}
	};

})();
