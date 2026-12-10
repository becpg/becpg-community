<import resource="classpath:/alfresco/templates/fr/becpg/import/becpg-icon-set.js">

/**
 * Display preferences of the user (#39520): the theme, which applies unless the administrator or a site
 * imposes its own, and the light or dark rendering of the themes that offer one.
 */

/** Themes that offer a dark rendering: keep in line with the darkModeThemes of the pageViewResolver bean */
var DARK_MODE_THEMES = [ "ember-light" ];

var COLOR_SCHEMES = [ "light", "dark", "system" ];

/** Themes listed first, in this order, as in the Application console tool; the others follow by title */
var FEATURED_THEMES = [ "ember-light", "becpg", "cosmechic-violet", "magoani-cosmechic", "magoani" ];

/**
 * @param themeId {string} id of a theme
 * @return {number} its featured rank, or after all featured themes
 */
function themeRank(themeId) {
    var rank = FEATURED_THEMES.indexOf(String(themeId));
    return rank === -1 ? FEATURED_THEMES.length : rank;
}

/**
 * @return {object} the fr.becpg.ui branch of the user preferences, empty when unreadable
 */
function getDisplayPreferences() {
    try {
        var root = jsonUtils.toObject(preferences.value);
        return (root.fr && root.fr.becpg && root.fr.becpg.ui) ? root.fr.becpg.ui : {};
    } catch (e) {
        return {};
    }
}

/**
 * @param selectedTheme {string} theme stored in the user preferences
 * @return {Array} the installed themes, each with its id, title and whether it is the chosen one
 */
function getThemes(selectedTheme) {
    var themes = [], installed = sitedata.getObjects("theme");
    for (var i = 0; i < installed.length; i++) {
        themes.push({
            id : installed[i].id,
            title : installed[i].title,
            selected : installed[i].id == selectedTheme
        });
    }
    themes.sort(function(a, b) {
        return (themeRank(a.id) - themeRank(b.id)) || a.title.toLowerCase().localeCompare(b.title.toLowerCase());
    });
    return themes;
}

function main() {
    var display = getDisplayPreferences();
    model.themes = getThemes(display.theme || "");
    model.colorSchemes = COLOR_SCHEMES;
    model.colorScheme = display.colorScheme || "light";
    model.darkModeThemes = DARK_MODE_THEMES;
    model.themeForced = String(context.getSiteConfiguration().getProperty(BECPG_THEME_FORCED_PROPERTY)) == "true";
}

main();
