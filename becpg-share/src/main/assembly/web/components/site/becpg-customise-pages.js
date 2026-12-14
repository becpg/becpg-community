/**
 * Customize Site page: icon set of the site, chosen under the site theme and saved with it.
 *
 * The Share component posts a fixed set of fields, so the icon set menu is added by a template extension
 * and this script sends its value with the request the component builds when the user saves.
 */
(function() {
    var Dom = YAHOO.util.Dom, Selector = YAHOO.util.Selector;

    var ICON_SET_BLOCK_SUFFIX = "-iconset", ICON_SET_MENU_SUFFIX = "-iconset-menu", ICON_SET_FIELD = "iconSetId",
        THEME_FORCED_SUFFIX = "-theme-forced", THEME_FORCED_FIELD = "themeForced";

    var proto = Alfresco.CustomisePages.prototype, baseOnReady = proto.onReady, baseOnSaveButtonClick = proto.onSaveButtonClick;

    /**
     * Moves the icon set block, rendered before the component markup, right under the site theme.
     *
     * @param componentId {string} id of the component element
     */
    function placeIconSetBlock(componentId) {
        var block = Dom.get(componentId + ICON_SET_BLOCK_SUFFIX), themeSeparator = Selector.query("hr", componentId, true);
        if (block && themeSeparator) {
            themeSeparator.parentNode.insertBefore(block, themeSeparator);
            Dom.removeClass(block, "hidden");
        }
    }

    proto.onReady = function BeCPGCustomisePages_onReady() {
        baseOnReady.apply(this, arguments);
        placeIconSetBlock(this.id);
    };

    /**
     * Adds the chosen icon set and whether the site imposes its theme to the request the Share component
     * sends for the pages and the theme.
     */
    proto.onSaveButtonClick = function BeCPGCustomisePages_onSaveButtonClick() {
        var menu = Dom.get(this.id + ICON_SET_MENU_SUFFIX), themeForced = Dom.get(this.id + THEME_FORCED_SUFFIX),
            ajax = Alfresco.util.Ajax, baseJsonRequest = ajax.jsonRequest;
        if (menu || themeForced) {
            ajax.jsonRequest = function BeCPGCustomisePages_jsonRequest(config) {
                if (menu) {
                    config.dataObj[ICON_SET_FIELD] = menu.value;
                }
                if (themeForced) {
                    config.dataObj[THEME_FORCED_FIELD] = themeForced.checked;
                }
                return baseJsonRequest.apply(ajax, arguments);
            };
        }
        try {
            baseOnSaveButtonClick.apply(this, arguments);
        } finally {
            ajax.jsonRequest = baseJsonRequest;
        }
    };
})();
