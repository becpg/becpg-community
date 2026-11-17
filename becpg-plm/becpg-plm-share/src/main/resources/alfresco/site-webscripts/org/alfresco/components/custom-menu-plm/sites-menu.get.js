/**
 * Tags each site of the header sites menu with its short name, so the theme can show the same
 * type icon as the My sites dashlet (the product sites share one preset, their short name tells
 * them apart).
 */
var SITE_ICON_CLASS_PREFIX = " site-";

function addSiteIconClasses(menuItems) {
   if (menuItems) {
      for (var i = 0; i < menuItems.length; i++) {
         var itemConfig = menuItems[i].config;
         if (itemConfig && itemConfig.siteShortName) {
            itemConfig.iconClass += SITE_ICON_CLASS_PREFIX + itemConfig.siteShortName;
         }
      }
   }
}

if (model.sitesMenu) {
   addSiteIconClasses(model.sitesMenu.widgetsRecent);
   addSiteIconClasses(model.sitesMenu.widgetsFavourites);
}
