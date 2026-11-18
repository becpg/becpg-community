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
 * Themes offered by the Application console tool. The stock Alfresco themes and the Magoani colour
 * variants stay installed for the instances that use them, but are no longer offered.
 */
var OFFERED_THEMES = ["ember-light", "magoani-cosmechic", "cosmechic-violet", "becpg", "magoani"];

/**
 * Keeps the offered themes and the current one in the theme list of the Application console tool.
 * The list is left as it is when none of the offered themes is installed.
 */
function filterThemes() {
    var kept = [];
    var offeredCount = 0;
    for (var i = 0; i < model.themes.length; i++) {
        var candidate = model.themes[i];
        var offered = OFFERED_THEMES.indexOf(String(candidate.id)) !== -1;
        if (offered) {
            offeredCount++;
        }
        if (offered || candidate.selected) {
            kept.push(candidate);
        }
    }
    if (offeredCount > 0) {
        model.themes = kept;
    }
}

filterThemes();
addIconSets();
