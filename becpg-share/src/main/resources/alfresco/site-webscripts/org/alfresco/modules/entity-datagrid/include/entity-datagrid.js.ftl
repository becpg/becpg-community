 <#include "../../../components/form/form.js.ftl"/>
 
<@script src="${url.context}/res/components/form/date-range.js" group="entity-datalists"/>
<@script src="${url.context}/res/components/form/number-range.js" group="entity-datalists"/>
<@script src="${url.context}/res/modules/entity-datagrid/entity-columnRenderer.js" group="entity-datalists"></@script>
<@script src="${url.context}/res/modules/entity-datagrid/entity-actions.js" group="entity-datalists"></@script>
<@script src="${url.context}/res/modules/custom-entity-datagrid/custom-entity-actions.js" group="entity-datalists"></@script>
<@script src="${url.context}/res/modules/entity-datagrid/entity-datagrid.js" group="entity-datalists"></@script>
<@script src="${url.context}/res/modules/custom-entity-datagrid/custom-columnRenderers.js" group="entity-datalists"></@script>
<@script src="${url.context}/res/components/comments/comments-list.js" group="comments"/>


<#if config.scoped["EntityDataLists"]?exists && config.scoped["EntityDataLists"].dependencies?exists && config.scoped["EntityDataLists"].dependencies.getChildren("js")?exists>
   <#list config.scoped["EntityDataLists"].dependencies.getChildren("js") as jsFile>
      <@script type="text/javascript" src="${url.context}/res${jsFile.getAttribute('src')}" group="entity-datalists"/>
   </#list>
</#if>

<#-- Default page sizes of the grids, from the share configuration:
     <config evaluator="string-compare" condition="EntityDataLists">
        <page-sizes>
           <page-size value="100" />                 (whole instance)
           <page-size list="ingList" value="200" />  (one list, wins over the instance value)
        </page-sizes>
     </config>
     The page size a user last chose for a list wins over both. -->
<#if config.scoped["EntityDataLists"]?exists && config.scoped["EntityDataLists"]["page-sizes"]?exists>
   <@inlineScript group="entity-datalists">
      beCPG.constants = beCPG.constants || {};
      beCPG.constants.DATAGRID_PAGE_SIZES = {
      <#list config.scoped["EntityDataLists"]["page-sizes"].getChildren("page-size") as pageSize>
         "${(pageSize.getAttribute("list")!"")?js_string}" : "${(pageSize.getAttribute("value")!"")?js_string}"<#if pageSize_has_next>,</#if>
      </#list>
      };
   </@inlineScript>
</#if>
