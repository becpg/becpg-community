
<@markup id="css" >
   <#include "../../modules/entity-datagrid/include/entity-datagrid.css.ftl"/>
	<@link href="${url.context}/res/modules/entity-charact-details/entity-charact-details.css" group="entity-datalists" />
	<@link href="${url.context}/res/components/entity-charact-views/form-datagrid-view.css" group="entity-datalists"/>
	
	<@link rel="stylesheet" type="text/css" href="${url.context}/res/ctools/tipsy.css" group="entity-datalists" />
</@>

<@markup id="js">
    <#include "../../modules/entity-datagrid/include/entity-datagrid.js.ftl"/>
  
	<@script src="${url.context}/res/modules/entity-charact-details/entity-charact-details.js" group="entity-datalists"/>
	<@script src="${url.context}/res/components/entity-charact-views/form-datagrid-view.js" group="entity-datalists"/>
	
</@>

<@markup id="resources">
   <!-- Additional entity resources -->
</@markup>


<@markup id="widgets">
  	<@createWidgets group="entity-datalists"/>
</@>


<@markup id="html">
   <@uniqueIdDiv>
		<#assign el = args.htmlid?html>
		<#include "../../modules/entity-datagrid/include/entity-datagrid.lib.ftl" />
		<!--[if IE]>
		<iframe id="yui-history-iframe" src="${url.context}/res/yui/history/assets/blank.html"></iframe> 
		<![endif]-->
		<input id="yui-history-field" type="hidden" ></input>
		<div id="toolbar-contribs-${el}" style="display:none;">
			<@dataGridToolbar  toolbarId=el filter=filter />
		</div>
		<@entityDataGrid showDataListTitle=true />
		<div class="hidden form-datagrid-view" id="${el}-formDatagridView" >
			<div class="edit-datagrid-form">
				 <h3 class="form-datagrid-view-title">${msg("label.form-metadata.title")}</h3>
				 <a href="#" class="form-datagrid-view-toggle" id="${el}-formDatagridToggle" aria-controls="${el}-formContainer" aria-expanded="true" title="${msg("label.form-metadata.collapse")}" aria-label="${msg("label.form-metadata.collapse")}"></a>
				 <span class="yui-button yui-push-button" id="${el}-edit-datagrid-form">
				     <span class="first-child">
				        <button type="button" tabindex="0" id="${el}-edit-datagrid-form-button" title="${msg("label.form-edit.button")}">&nbsp;</button>
				    </span>
				 </span>
			 </div>
		
			<div id="${el}-formContainer"></div>
		</div>
	</@>
</@>
