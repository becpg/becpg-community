<import resource="classpath:/alfresco/templates/fr/becpg/import/becpg-icon-set.js">

var BECPG_ICON_SET_FIELD = "console-options-iconset-menu";

/**
 * Persists the icon set posted by the Application console tool. A missing or unknown value is ignored.
 */
function saveIconSet() {
    var iconSet = json.has(BECPG_ICON_SET_FIELD) ? String(json.get(BECPG_ICON_SET_FIELD)) : null;
    if (user.isAdmin && isBeCPGIconSet(iconSet)) {
        var siteConfiguration = context.getSiteConfiguration();
        if (String(siteConfiguration.getProperty(BECPG_ICON_SET_PROPERTY)) != iconSet) {
            siteConfiguration.setProperty(BECPG_ICON_SET_PROPERTY, iconSet);
            siteConfiguration.save();
        }
    }
}

saveIconSet();

var BECPG_THEME_FORCED_FIELD = "console-options-theme-forced";

/**
 * Persists whether the theme of the application is imposed on every user (#39520). An unchecked box is
 * not posted, hence false.
 */
function saveThemeForced() {
    if (user.isAdmin) {
        var forced = json.has(BECPG_THEME_FORCED_FIELD) && String(json.get(BECPG_THEME_FORCED_FIELD)) == "true";
        var siteConfiguration = context.getSiteConfiguration();
        if (String(siteConfiguration.getProperty(BECPG_THEME_FORCED_PROPERTY)) != String(forced)) {
            siteConfiguration.setProperty(BECPG_THEME_FORCED_PROPERTY, String(forced));
            siteConfiguration.save();
        }
    }
}

saveThemeForced();
