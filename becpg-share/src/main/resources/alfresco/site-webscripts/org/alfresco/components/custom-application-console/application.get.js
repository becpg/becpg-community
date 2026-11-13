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

addIconSets();
