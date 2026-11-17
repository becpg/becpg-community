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
 * beCPG root namespace.
 * 
 * @namespace beCPG
 */
// Ensure beCPG root object exists
if (typeof beCPG == "undefined" || !beCPG)
{
   var beCPG = {};
}

/**
 * beCPG top-level service namespace.
 * 
 * @namespace beCPG
 * @class beCPG.service
 */
beCPG.service = beCPG.service || {};

/**
 * beCPG top-level component namespace.
 * 
 * @namespace beCPG
 * @class beCPG.component
 */
beCPG.component = beCPG.component || {};

/**
 * beCPG top-level module namespace.
 * 
 * @namespace beCPG
 * @class beCPG.module
 */
beCPG.module = beCPG.module || {};

/**
 * beCPG top-level widget namespace.
 * 
 * @namespace beCPG
 * @class beCPG.widget
 */
beCPG.widget = beCPG.widget || {};

/**
 * beCPG top-level dashlet namespace.
 * 
 * @namespace beCPG
 * @class beCPG.dashlet
 */
beCPG.dashlet = beCPG.dashlet || {};

/**
 * beCPG top-level util namespace.
 * 
 * @namespace beCPG
 * @class beCPG.util
 */
beCPG.util = beCPG.util || {};
/**
 * beCPG top-level util namespace.
 * 
 * @namespace beCPG
 * @class beCPG.custom
 */
beCPG.custom = beCPG.custom || {};

/**
 * beCPG top-level util namespace.
 * @namespace beCPG
 * @class beCPG.constants
 */
beCPG.constants = beCPG.constants || {};

/**
 * Class of the confirmation messages shown by beCPG.util.displaySuccessMessage
 */
beCPG.constants.SUCCESS_MESSAGE_CLASS = "bcpg-toast-success";

/**
 * Shows a confirmation message. Unlike a plain Alfresco.util.PopupManager.displayMessage, the message
 * carries the success class, so that the theme can give it a success look and move it out of the
 * page centre where it hides the data that was just changed.
 *
 * @method displaySuccessMessage
 * @param text {String} The message, plain text
 * @return {YAHOO.widget.Dialog} The message dialog
 */
beCPG.util.displaySuccessMessage = function(text) {
    var message = Alfresco.util.PopupManager.displayMessage({
        text : text,
        spanClass : "message " + beCPG.constants.SUCCESS_MESSAGE_CLASS
    });
    YAHOO.util.Dom.addClass(message.element, beCPG.constants.SUCCESS_MESSAGE_CLASS);
    return message;
};

/**
 * Class of the arrow appended to menu button labels
 */
beCPG.constants.MENU_ARROW_CLASS = "menu-button-arrow";

/**
 * Menu arrow as a character: Alfresco.constants.MENU_ARROW_SYMBOL is its HTML entity, which a
 * label read back from the page holds as this character
 */
beCPG.constants.MENU_ARROW_CHARACTER = "\u25BE";

/**
 * Appends the menu arrow to a menu button label. The arrow is wrapped in its own element, so that a
 * theme drawing its own chevron can hide it while the other themes keep it.
 *
 * @method withMenuArrow
 * @param label {String} The button label, HTML
 * @return {String} The label followed by the arrow, HTML
 */
beCPG.util.withMenuArrow = function(label) {
    return label + " <span class=\"" + beCPG.constants.MENU_ARROW_CLASS + "\">" + Alfresco.constants.MENU_ARROW_SYMBOL + "</span>";
};

/**
 * Wraps the menu arrow that Alfresco components append as text to a button label (dashlet
 * filters such as the activities or My sites ones) the way beCPG.util.withMenuArrow does, so that
 * every menu button arrow can be styled. Labels without a trailing arrow are left unchanged.
 *
 * @method wrapTrailingMenuArrow
 * @param label {String} The button label, HTML
 * @return {String} The label with its trailing arrow wrapped
 */
beCPG.util.wrapTrailingMenuArrow = function(label) {
    var trimmed = typeof label === "string" ? YAHOO.lang.trim(label) : "",
        arrows = [Alfresco.constants.MENU_ARROW_SYMBOL, beCPG.constants.MENU_ARROW_CHARACTER], arrow;
    for (var i = 0; i < arrows.length; i++) {
        arrow = arrows[i];
        if (arrow && trimmed.length > arrow.length && trimmed.lastIndexOf(arrow) === trimmed.length - arrow.length) {
            return beCPG.util.withMenuArrow(YAHOO.lang.trim(trimmed.substring(0, trimmed.length - arrow.length)));
        }
    }
    return label;
};

/**
 * Button types whose label may end with a menu arrow: only their label is rewritten
 */
beCPG.constants.MENU_BUTTON_TYPES = ["menu", "split"];

/*
 * Alfresco components (dashlet filters) set menu button labels with the arrow as text: the
 * label setter of the YUI menu and split buttons wraps it, push buttons are left untouched.
 */
(function() {
    if (YAHOO.widget.Button && YAHOO.widget.Button.prototype._setLabel) {
        var setLabel = YAHOO.widget.Button.prototype._setLabel;
        YAHOO.widget.Button.prototype._setLabel = function beCPG_Button_setLabel(label) {
            var isMenuButton = beCPG.util.contains(beCPG.constants.MENU_BUTTON_TYPES, this.get("type"));
            setLabel.call(this, isMenuButton ? beCPG.util.wrapTrailingMenuArrow(label) : label);
        };
    }
})();

/**
 * Utility method for arrays
 */
beCPG.util.contains = function(array, obj) {
  if(!array || array === null ){
	  return false;
  }
  
	var i = array.length;

   while (i--) {
       if (array[i] === obj) {
           return true;
       }
   }
   return false;
};
