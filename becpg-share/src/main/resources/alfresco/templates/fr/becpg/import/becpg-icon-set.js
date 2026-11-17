/**
 * Icon set (sector) of the product type icons, chosen instance wide next to the theme.
 *
 * The value lives in the Surf site configuration, like the theme and the logo, so that every page
 * reads it without any extra call to the repository.
 */
var BECPG_ICON_SET_PROPERTY = "iconSet";
var BECPG_ICON_SET_DEFAULT = "food";
var BECPG_ICON_SETS = [ BECPG_ICON_SET_DEFAULT, "cereals", "aromas", "cosmetic" ];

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
