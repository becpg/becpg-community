<import resource="classpath:/alfresco/site-webscripts/org/alfresco/modules/entity-datagrid/include/actions.lib.js">


function main()
{
   if(page.url.args.list!=null){
	model.listName = page.url.args.list;
   }
	
   model.pagination = args.pagination!=null ? args.pagination!="false" : false;
   model.filter = args.filter!=null ? args.filter!="false" : false;
   
   parseActions(model.listName);

   //Widget instantiation metadata...
   var entityDataGrid = {
    id : "entityDataGrid", 
    name : "beCPG.module.EntityDataGrid",
    options : {
       siteId : (page.url.templateArgs.site != null) ? page.url.templateArgs.site : "",
       usePagination: model.pagination,
       useFilter: model.filter,
       entityNodeRef: page.url.args.nodeRef!=null ?page.url.args.nodeRef : "",
       list:  model.listName!=null ? model.listName : "",
       sortable : true,
       sortUrl : page.url.context+"/proxy/alfresco/becpg/entity/datalists/sort/node",
       dataUrl : page.url.context+"/proxy/alfresco/" +  (args.dataUrl!=null ? args.dataUrl :"becpg/entity/datalists/data/node/"),
       itemUrl : page.url.context+"/proxy/alfresco/" +  (args.itemUrl!=null ? args.itemUrl :"becpg/entity/datalists/item/node/"),
       saveFieldUrl : page.url.context+"/proxy/alfresco/becpg/bulkedit/save"
      }
   };

   var formDatagridView = {
	      id : "formDatagridView", 
	      name : "beCPG.component.FormDataGrid",
	      options : {
	          nodeRef : page.url.args.nodeRef,
	          formId : model.listName,
	          formlessListIds : getFormlessListIds(page.url.args.nodeRef, model.listName)
	       }
	  };

   model.widgets = [entityDataGrid,formDatagridView];
}

/**
 * Lists the known data lists that declare no form for the type of the entity, so that the side
 * panel does not ask the form component for them: it answers such a request with an HTTP 400.
 * The lookup is the one the form component does (scoped config of the node).
 *
 * @param nodeRef the entity node
 * @param listName the list displayed first
 * @return the ids of the lists without a form, empty when the lookup is not possible
 */
function getFormlessListIds(nodeRef, listName)
{
   var formlessListIds = [];
   if (nodeRef == null || nodeRef.length < 1)
   {
      return formlessListIds;
   }
   try
   {
      var formsConfig = config.scoped[nodeRef]["forms"], listIds = getKnownListIds(listName);
      for (var i = 0; i < listIds.length; i++)
      {
         if (formsConfig == null || formsConfig.getForm(listIds[i]) == null)
         {
            formlessListIds.push(listIds[i]);
         }
      }
   }
   catch (e)
   {
      logger.warn("Unable to read the form config of " + nodeRef + ": " + e);
      return [];
   }
   return formlessListIds;
}

/**
 * @param listName the list displayed first
 * @return the list ids declared in the EntityDataLists config, plus the displayed one
 */
function getKnownListIds(listName)
{
   var listIds = [], listsConfig = config.scoped["EntityDataLists"]["lists"];
   if (listName != null && listName.length > 0)
   {
      listIds.push(String(listName));
   }
   if (listsConfig != null)
   {
      var children = listsConfig.getChildren();
      for (var i = 0; i < children.size(); i++)
      {
         var listId = String(children.get(i).attributes["id"]);
         if (listIds.indexOf(listId) < 0)
         {
            listIds.push(listId);
         }
      }
   }
   return listIds;
}


main();
