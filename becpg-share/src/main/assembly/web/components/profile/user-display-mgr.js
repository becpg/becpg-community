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
 * Display preferences of the user (#39520): the theme and the light or dark appearance. Both are user
 * preferences of the repository; Share reads them once per session, so the page is reloaded with the
 * becpgReloadDisplay parameter, which makes Share read them again.
 *
 * @namespace beCPG
 * @class beCPG.component.UserDisplayManager
 */
(function() {
	var Dom = YAHOO.util.Dom,
		Event = YAHOO.util.Event;

	var THEME_PREFERENCE = "fr.becpg.ui.theme";

	var COLOR_SCHEME_PREFERENCE = "fr.becpg.ui.colorScheme";

	var RELOAD_PARAMETER = "becpgReloadDisplay";

	/**
	 * @param htmlId {String} the HTML id of the component element
	 * @constructor
	 */
	beCPG.component.UserDisplayManager = function UserDisplayManager_constructor(htmlId) {
		beCPG.component.UserDisplayManager.superclass.constructor.call(this, "beCPG.component.UserDisplayManager", htmlId, ["button"]);
		this.preferences = new Alfresco.service.Preferences();
		return this;
	};

	YAHOO.extend(beCPG.component.UserDisplayManager, Alfresco.component.Base, {
		options: {
			/**
			 * Ids of the themes that offer a dark appearance
			 *
			 * @property darkModeThemes
			 * @type Array
			 */
			darkModeThemes: []
		},

		/**
		 * @method onReady
		 */
		onReady: function UserDisplayManager_onReady() {
			this.widgets.saveButton = Alfresco.util.createYUIButton(this, "save", this.onSave);
			Event.addListener(this.id + "-theme", "change", this.updateColorSchemeState, this, true);
			this.updateColorSchemeState();
		},

		/**
		 * Disables the appearance for a chosen theme that has no dark appearance. With the theme of the site,
		 * the appearance stays available: it applies whenever the site theme offers it.
		 *
		 * @method updateColorSchemeState
		 */
		updateColorSchemeState: function UserDisplayManager_updateColorSchemeState() {
			var theme = Dom.get(this.id + "-theme").value;
			Dom.get(this.id + "-colorScheme").disabled = theme !== "" && !Alfresco.util.arrayContains(this.options.darkModeThemes, theme);
		},

		/**
		 * Saves the theme, then the appearance, then reloads the page.
		 *
		 * @method onSave
		 */
		onSave: function UserDisplayManager_onSave() {
			var themeMenu = Dom.get(this.id + "-theme"),
				colorScheme = Dom.get(this.id + "-colorScheme").value,
				failure = {
					fn: this.onSaveFailure,
					scope: this
				};
			this.widgets.saveButton.set("disabled", true);
			this.preferences.set(COLOR_SCHEME_PREFERENCE, colorScheme, {
				successCallback: {
					fn: function UserDisplayManager_onColorSchemeSaved() {
						if (themeMenu.disabled) {
							this.reloadPage();
						} else {
							this.preferences.set(THEME_PREFERENCE, themeMenu.value, {
								successCallback: {
									fn: this.reloadPage,
									scope: this
								},
								failureCallback: failure
							});
						}
					},
					scope: this
				},
				failureCallback: failure
			});
		},

		/**
		 * Reloads the page with the parameter that makes Share read the display preferences again.
		 *
		 * @method reloadPage
		 */
		reloadPage: function UserDisplayManager_reloadPage() {
			var url = window.location.href.replace(/#.*$/, "");
			window.location.href = url + (url.indexOf("?") === -1 ? "?" : "&") + RELOAD_PARAMETER + "=true";
		},

		/**
		 * @method onSaveFailure
		 */
		onSaveFailure: function UserDisplayManager_onSaveFailure() {
			this.widgets.saveButton.set("disabled", false);
			Alfresco.util.PopupManager.displayPrompt({
				text: this.msg("message.failure")
			});
		}
	});
})();
