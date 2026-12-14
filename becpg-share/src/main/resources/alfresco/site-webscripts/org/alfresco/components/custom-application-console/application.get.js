<import resource="classpath:/alfresco/templates/fr/becpg/import/becpg-icon-set.js">

/**
 * Adds the icon sets to the model of the Application console tool.
 */
function addIconSets() {
    var selected = getBeCPGIconSet();
    model.iconSets = [];
    for (var i = 0; i < BECPG_ICON_SETS.length; i++) {
        model.iconSets.push({
            id : BECPG_ICON_SETS[i],
            selected : BECPG_ICON_SETS[i] == selected
        });
    }
}

/**
 * Themes listed first by the Application console tool, in this order. Every other installed theme
 * (the Magoani colour variants and the stock Alfresco themes) follows, so none of them is hidden.
 */
var FEATURED_THEMES = ["becpg", "ember-light", "cosmechic-violet", "magoani-cosmechic", "magoani"];

/**
 * Returns the position of a theme in the list: its featured rank, or after all featured themes.
 */
function themeRank(theme) {
    var rank = FEATURED_THEMES.indexOf(String(theme.id));
    return rank === -1 ? FEATURED_THEMES.length : rank;
}

/**
 * Puts the featured themes at the top of the theme list, keeping the installed order of the others.
 */
function sortThemes() {
    var indexed = [];
    for (var i = 0; i < model.themes.length; i++) {
        indexed.push({ theme : model.themes[i], index : i });
    }
    indexed.sort(function(a, b) {
        return (themeRank(a.theme) - themeRank(b.theme)) || (a.index - b.index);
    });
    var sorted = [];
    for (var j = 0; j < indexed.length; j++) {
        sorted.push(indexed[j].theme);
    }
    model.themes = sorted;
}

sortThemes();
addIconSets();
model.themeForced = String(context.getSiteConfiguration().getProperty(BECPG_THEME_FORCED_PROPERTY)) == "true";
