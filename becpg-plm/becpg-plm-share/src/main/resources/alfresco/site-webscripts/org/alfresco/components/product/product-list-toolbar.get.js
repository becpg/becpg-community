<import resource="classpath:/alfresco/templates/org/alfresco/import/alfresco-util.js">
<import resource="classpath:alfresco/site-webscripts/org/alfresco/components/product/product-list.lib.js">
<import resource="classpath:alfresco/site-webscripts/org/alfresco/components/product/product-create-menu.lib.js">

/**
 * "Create..." menu (ProductCreateMenu): the entities are created in the document library of the
 * site; out of a site there is no destination, so no menu.
 */
var DOCUMENT_LIBRARY_CONTAINER = "documentLibrary", PAGE_LINK = "pagelink";

function getTypes()
{
   var myConfig = new XML(config.script),
      types = [];

   for each (var xmlType in myConfig..type)
   {
      types.push(
      {
         name: xmlType.@name.toString(),
         parameters: xmlType.@parameters.toString(),
         filter: xmlType.@filter.toString()
      });
   }
   return types;
}

function readJson(path)
{
   var result = remote.call(path);
   return result.status.code == 200 ? JSON.parse(String(result.response)) : null;
}

/**
 * Tells whether the user may create in a folder.
 */
function canCreateIn(nodeRef)
{
   var json = readJson("/slingshot/doclib2/node/" + nodeRef.replace(":/", "")),
      node = json != null && json.item != null ? json.item.node : null,
      permissions = node != null && node.permissions != null ? node.permissions.user : null;
   return permissions != null && permissions.CreateChildren === true;
}

/**
 * Gives the document library of the site when the user can create in it, null otherwise.
 */
function getCreateDestination(site)
{
   var json = readJson("/slingshot/doclib/containers/" + encodeURIComponent(site)), containers = json != null ? json.containers : [];
   for (var i = 0; i < containers.length; i++)
   {
      if (containers[i].name == DOCUMENT_LIBRARY_CONTAINER)
      {
         return canCreateIn(containers[i].nodeRef) ? containers[i].nodeRef : null;
      }
   }
   return null;
}

/**
 * Reads the page links of the document library create menu, in their menu order. An entry asking
 * for a permission of its own (change order) is left out.
 */
function getCreatePageLinks()
{
   var links = [], createContentConfig = config.scoped["DocumentLibrary"]["create-content"];
   var contentConfigs = createContentConfig !== null ? createContentConfig.getChildren("content") : null;
   for (var i = 0; contentConfigs !== null && i < contentConfigs.size(); i++)
   {
      var contentConfig = contentConfigs.get(i), attr = contentConfig.attributes, params = contentConfig.getChildren("param");
      if (String(attr["type"]) == PAGE_LINK && params.size() > 0 && contentConfig.getChildren("permissions").size() == 0)
      {
         links.push(
         {
            icon: String(attr["icon"] || attr["id"]),
            label: String(attr["label"] || "create-content." + attr["id"]),
            index: parseInt(attr["index"] || "0", 10),
            page: String(params.get(0).value || "").replace(/\s+$/, "")
         });
      }
   }
   return links.sort(function(link1, link2) { return link1.index - link2.index; });
}

/**
 * Gives the entries of the create menu, none out of a site or without the right to create in its
 * document library.
 */
function getCreateEntities(site, types)
{
   var destination = site ? getCreateDestination(site) : null, typeNames = [];
   if (destination === null)
   {
      return [];
   }
   for (var t = 0; t < types.length; t++)
   {
      typeNames.push(types[t].name);
   }
   return ProductCreateMenu.getEntries(getCreatePageLinks(), typeNames, { site: String(site), destination: destination });
}

/* Get filters */
function getFilters()
{
   var myConfig = new XML(config.script),
      filters = [];

   for each (var xmlFilter in myConfig..filter)
   {
      filters.push(
      {
         type: xmlFilter.@type.toString(),
         parameters: xmlFilter.@parameters.toString()
      });
   }
   return filters;
}

function main()
{

	var site = page.url.templateArgs.site;
	var prefsId = getProductListPrefsId(site);
	
	model.preferences = AlfrescoUtil.getPreferences(prefsId);
	
	model.selectedType = getProductListType(model.preferences);
	model.selectedFilter = page.url.args.filter ? page.url.args.filter : (model.preferences.filter!=null ? model.preferences.filter: "all");
	model.showThumbnails = model.preferences.showThumbnails !== null ? (model.preferences.showThumbnails) : false;

	
	// Widget instantiation metadata...
	var productListToolbar = {
	   id : "ProductListToolbar", 
	   name : "beCPG.component.ProductListToolbar",
	   options : {
	      siteId : (site != null) ? site : "",
	      selectedType: model.selectedType,
	      selectedFilter: model.selectedFilter,
		  showThumbnails: model.showThumbnails,
		  filters: getFilters(),
		  types: getTypes(),
	      prefsId : prefsId
          
	   }
	};
	
	model.filters = getFilters();
	model.types = getTypes();
	model.createEntities = getCreateEntities(site, model.types);
	model.widgets = [productListToolbar];
}


main();
