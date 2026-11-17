
<@markup id="css" >
   <#-- CSS Dependencies -->
  <@link rel="stylesheet" type="text/css" href="${url.context}/res/components/dashlets/product-catalog.css" group="product-catalog" />
</@>

<@markup id="js">
   <#-- JavaScript Dependencies -->
	<@script type="text/javascript" src="${url.context}/res/components/dashlets/product-catalog.js"  group="product-catalog"></@script>
</@>


<@markup id="html">
   <@uniqueIdDiv>
		<#include "../../include/alfresco-macros.lib.ftl" />
		<#assign el=args.htmlid?html>
		<#assign prefFilter = preferences.filter!"all">
		<#assign prefType = preferences.type!"finishedProduct">
		<#assign prefSimpleView = preferences.simpleView!false>
		<script type="text/javascript">//<![CDATA[
		(function()
		{
		    new beCPG.dashlet.BeCPGCatalog("${el}").setOptions(
		   {
		   	  catalogType: "${prefType?js_string}",
		      filter: "${prefFilter?js_string}",
		      types: [<#list types as type>"${type.name?js_string}:${type.filter?js_string}"<#if type_has_next>,</#if></#list>],
		      simpleView: ${prefSimpleView?string?js_string},
		      isExternalUser :${isbeCPGExternalUser?string},
		      maxItems: ${maxItems?c}
		   }).setMessages(${messages});
		   new Alfresco.widget.DashletResizer("${el}", "${instance.object.id}");
		   new Alfresco.widget.DashletTitleBarActions("${el}").setOptions(
		   {
		      actions:
		      [
		         {
		            cssClass: "help",
		            bubbleOnClick:
		            {
		               message: "${msg("dashlet.help")?js_string}"
		            },
		            tooltip: "${msg("dashlet.help.tooltip")?js_string}"
		         }
		      ]
		   });
		})();
		//]]></script>
		
		<div class="dashlet product-catalog">
		   <div class="title">${msg("header")}</div>
		   <div class="toolbar flat-button">
		      <div class="hidden">
		      	<div class="search-box">
			         <span id="${el}-search_more" class="yui-button yui-menu-button">
			            <span class="first-child" >
			               <button type="button" title="${msg("header.search.description")}" tabindex="0"></button>
			            </span>
			         </span>
			         <input id="${el}-searchText" type="text" maxlength="1024" aria-label="${msg("label.search-field")}" />
			      </div>
			      <div id="${el}-searchmenu_more" class="yuimenu yui-overlay yui-overlay-hidden">
			         <div class="bd">
			            <ul class="first-of-type">
			               <li><a title="${msg("header.advanced-search.description")}" href="${siteURL("advsearch")}">${msg("header.advanced-search.label")}</a></li>
			            </ul>
			         </div>
			      </div>
		         <span class="align-left yui-button yui-menu-button" id="${el}-types">
		            <span class="first-child">
		               <button type="button" tabindex="0"></button>
		            </span>
		         </span>
		         <select id="${el}-types-menu">
		         <#list types as type>
		            <option value="${type.name?html}">${msg("type." + type.name)}</option>
		         </#list>
		         </select>
		         <span class="align-left yui-button yui-menu-button" id="${el}-filters">
		            <span class="first-child">
		               <button type="button" tabindex="0"></button>
		            </span>
		         </span>
		         <select id="${el}-filters-menu">
		         <#list filters as filter>
		            <option value="${filter.type?html}">${msg("filter." + filter.type)}</option>
		         </#list>
		         </select>
		         <div id="${el}-simpleDetailed" class="align-right simple-detailed yui-buttongroup inline">
		            <span class="yui-button yui-radio-button simple-view<#if prefSimpleView> yui-button-checked yui-radio-button-checked</#if>">
		               <span class="first-child">
		                  <button type="button" tabindex="0" title="${msg("button.view.simple")}"></button>
		               </span>
		            </span>
		            <span class="yui-button yui-radio-button detailed-view<#if !prefSimpleView> yui-button-checked yui-radio-button-checked</#if>">
		               <span class="first-child">
		                  <button type="button" tabindex="0" title="${msg("button.view.detailed")}"></button>
		               </span>
		            </span>
		         </div>
		         <div class="clear"></div>
		      </div>
		   </div>
		   <div class="body scrollableList" <#if args.height??>style="height: ${args.height}px;"</#if>>
		      <div id="${el}-documents"></div>
		   </div>
		</div>

	</@>

</@>