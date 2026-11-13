var PREFERENCES_ROOT = "org.alfresco.share.product.visual.catalog.dashlet";

var DEFAULT_PAGE_SIZE = 20;

var DASHBOARD_SLOT_PATTERN = /component-(\d+)-(\d+)/;

/**
 * Reads the elements of the given name in the dashlet configuration and keeps their attributes.
 *
 * @param elementName the name of the configuration elements
 * @param attributeNames the attributes to copy
 * @return the list of elements as plain objects
 */
function getConfigElements(elementName, attributeNames)
{
   var myConfig = new XML(config.script), elements = [];

   for each (var xmlElement in myConfig.descendants(elementName))
   {
      var element = {};
      for (var i = 0; i < attributeNames.length; i++)
      {
         element[attributeNames[i]] = xmlElement.attribute(attributeNames[i]).toString();
      }
      elements.push(element);
   }
   return elements;
}

function getPageSize()
{
   var pageSize = parseInt(new XML(config.script)["page-size"].toString(), 10);

   return isNaN(pageSize) || pageSize <= 0 ? DEFAULT_PAGE_SIZE : pageSize;
}

/**
 * Builds the id of the dashlet preferences. They are kept apart for each site and for each
 * dashboard slot, so that two catalogs put on the same dashboard keep their own filter.
 *
 * @param site the short name of the current site, or null on the user dashboard
 * @return the preferences id
 */
function getPreferencesId(site)
{
   var preferencesId = PREFERENCES_ROOT, slot = DASHBOARD_SLOT_PATTERN.exec(String(args.htmlid));

   if (site != null && site.length > 0)
   {
      preferencesId += "." + site;
   }
   if (slot != null)
   {
      preferencesId += ".slot" + slot[1] + "x" + slot[2];
   }
   return preferencesId;
}

/**
 * Reads the preferences saved under the given id. The path is followed strictly: a missing level
 * gives no preferences at all, never those of a sibling component sharing part of the path.
 *
 * @param preferencesId the dotted id of the preferences
 * @return the saved preferences, empty when there are none
 */
function readPreferences(preferencesId)
{
   var current = jsonUtils.toObject(preferences.value), segments = preferencesId.split(".");

   for (var i = 0; i < segments.length; i++)
   {
      if (current == null || typeof current != "object" || !current[segments[i]])
      {
         return {};
      }
      current = current[segments[i]];
   }
   return typeof current == "object" ? current : {};
}

function main()
{
   var site = page.url.templateArgs.site, preferencesId = getPreferencesId(site);

   model.isbeCPGExternalUser = (user != null && user.capabilities["isbeCPGExternalUser"] != null && user.capabilities["isbeCPGExternalUser"] == true) || false;
   model.preferencesId = preferencesId;
   model.preferences = readPreferences(preferencesId);
   model.filters = getConfigElements("filter", [ "type" ]);
   model.types = getConfigElements("type", [ "name" ]);
   model.sorts = getConfigElements("sort", [ "id", "field", "ascending" ]);
   model.criteria = getConfigElements("criterion", [ "id", "key", "ds" ]);
   model.thumbnail = getConfigElements("thumbnail", [ "name", "fallback" ])[0];
   model.pageSize = getPageSize();
   model.siteId = site != null ? site : "";
}

main();
