<import resource="classpath:/alfresco/templates/fr/becpg/import/becpg-icon-set.js">

/**
 * Customise Site Pages component POST method.
 *
 * beCPG: overrides the Share script to save the icon set of the site with its theme. Surf module
 * extensions do not apply to a POST called as a service, hence the override.
 */

/**
 * @param iconSet {string} posted icon set, possibly null
 * @return {boolean} true when the value is "" (the site follows the instance icon set) or a known icon set
 */
function isSiteIconSet(iconSet) {
   return iconSet != null && (iconSet == "" || isBeCPGIconSet(iconSet));
}

function main()
{
   // Get clients json request as a "normal" js object literal
   var clientRequest = json.toString();
   var clientJSON = JSON.parse(clientRequest);

   // The site and pages we are modifiying
   var siteId = clientJSON.siteId;
   var newPages = clientJSON.pages;

   /**
    * The dashboard page always exists and can be used to save the pages.
    * Create a property named "sitePages" in the page's properties object
    * and store a json string representing the pages list.
    */

   // Cast from object string
   var newPagesString = jsonUtils.toJSONString(newPages) + "";
   // Apply the list of pages to the site object property
   var p = sitedata.getPage("site/" + siteId + "/dashboard");
   p.properties.sitePages = newPagesString;
   p.properties.dashboardSitePage = "true";

   // Theme override for the site
   p.properties.theme = clientJSON.themeId;

   // beCPG: icon set override for the site, "" to follow the instance icon set
   var iconSet = clientJSON.iconSetId != null ? String(clientJSON.iconSetId) : null;
   if (isSiteIconSet(iconSet))
   {
      p.properties[BECPG_ICON_SET_PROPERTY] = iconSet;
   }

   // beCPG (#39520): whether the site imposes its theme on its members
   p.properties[BECPG_THEME_FORCED_PROPERTY] = clientJSON.themeForced === true ? "true" : "false";

   // Save site object properties
   p.save();

   model.success = true;
}

main();
