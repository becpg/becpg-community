<import resource="classpath:/alfresco/templates/fr/becpg/import/becpg-icon-set.js">

/**
 * Adds the icon sets to the model of the Customize Site page, the first entry ("") following the instance
 * icon set chosen in Admin Tools > Application.
 */
function addSiteIconSets() {
    var selected = getSiteIconSet(page.url.templateArgs.site);
    model.iconSets = [ {
        id : "",
        selected : selected == ""
    } ];
    for (var i = 0; i < BECPG_ICON_SETS.length; i++) {
        model.iconSets.push({
            id : BECPG_ICON_SETS[i],
            selected : BECPG_ICON_SETS[i] == selected
        });
    }
}

addSiteIconSets();

/**
 * Tells the Customize Site page whether the site imposes its theme on its members (#39520).
 */
function addSiteThemeForced() {
    var dashboard = sitedata.getPage("site/" + page.url.templateArgs.site + "/dashboard");
    model.siteThemeForced = dashboard != null && String(dashboard.properties[BECPG_THEME_FORCED_PROPERTY]) == "true";
}

addSiteThemeForced();
