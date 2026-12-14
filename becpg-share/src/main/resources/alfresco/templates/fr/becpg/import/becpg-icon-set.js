/**
 * Icon set (sector) of the product type icons, chosen instance wide next to the theme, and per site next
 * to the site theme.
 *
 * The instance value lives in the Surf site configuration, like the theme and the logo, and the site value
 * on the site dashboard page, like the site theme, so that every page reads them without any extra call to
 * the repository.
 */
var BECPG_ICON_SET_PROPERTY = "iconSet";
/** Theme imposed on every user (site configuration) or on the members of a site (site dashboard), #39520 */
var BECPG_THEME_FORCED_PROPERTY = "themeForced";
var BECPG_ICON_SET_DEFAULT = "food";
/** "none" keeps the default product type icons and leaves the characteristic icons out of the data lists */
var BECPG_ICON_SETS = [ BECPG_ICON_SET_DEFAULT, "cereals", "aromas", "cosmetic", "none" ];

/**
 * @param value {string} candidate icon set identifier
 * @return {boolean} true when the value is one of the known icon sets
 */
function isBeCPGIconSet(value) {
    for (var i = 0; i < BECPG_ICON_SETS.length; i++) {
        if (BECPG_ICON_SETS[i] == value) {
            return true;
        }
    }
    return false;
}

/**
 * @param value {string} raw value, possibly null or unknown
 * @return {string} the matching icon set identifier, the default one otherwise
 */
function toBeCPGIconSet(value) {
    var candidate = value != null ? String(value) : "";
    return isBeCPGIconSet(candidate) ? candidate : BECPG_ICON_SET_DEFAULT;
}

/**
 * @return {string} the icon set stored in the site configuration, the default one when none is stored
 */
function getBeCPGIconSet() {
    var siteConfiguration = context.getSiteConfiguration();
    return toBeCPGIconSet(siteConfiguration != null ? siteConfiguration.getProperty(BECPG_ICON_SET_PROPERTY) : null);
}

/**
 * @param siteId {string} short name of the site
 * @return {object} the dashboard page of the site, where Share keeps the site theme, or null
 */
function getSiteDashboardPage(siteId) {
    return siteId ? sitedata.getPage("site/" + siteId + "/dashboard") : null;
}

/**
 * @param siteId {string} short name of the site
 * @return {string} the icon set chosen for the site, or "" when the site follows the instance icon set
 */
function getSiteIconSet(siteId) {
    var dashboardPage = getSiteDashboardPage(siteId);
    var value = dashboardPage != null ? dashboardPage.properties[BECPG_ICON_SET_PROPERTY] : null;
    var candidate = value != null ? String(value) : "";
    return isBeCPGIconSet(candidate) ? candidate : "";
}
