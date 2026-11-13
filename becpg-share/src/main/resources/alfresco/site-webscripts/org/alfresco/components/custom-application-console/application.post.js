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
