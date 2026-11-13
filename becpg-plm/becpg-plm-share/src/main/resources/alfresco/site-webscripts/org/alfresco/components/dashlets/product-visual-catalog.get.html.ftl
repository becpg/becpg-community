<@markup id="css" >
   <#-- CSS Dependencies -->
   <@link rel="stylesheet" type="text/css" href="${url.context}/res/components/dashlets/product-visual-catalog.css" group="product-visual-catalog" />
</@>

<@markup id="js">
   <#-- JavaScript Dependencies -->
   <@script type="text/javascript" src="${url.context}/res/components/dashlets/product-visual-catalog.js" group="product-visual-catalog"></@script>
</@>

<@markup id="html">
   <@uniqueIdDiv>
      <#assign el=args.htmlid?html>
      <#assign prefType = preferences.type!types[0].name>
      <#assign prefFilter = preferences.filter!"all">
      <#assign prefSort = preferences.sort!sorts[0].id>
      <#assign prefView = preferences.view!"grid">
      <#assign prefCriteria = preferences.criteria!"[]">
      <script type="text/javascript">//<![CDATA[
      (function()
      {
         new beCPG.dashlet.ProductVisualCatalog("${el}").setOptions(
         {
            siteId: "${siteId?js_string}",
            preferencesId: "${preferencesId?js_string}",
            catalogType: "${prefType?js_string}",
            filter: "${prefFilter?js_string}",
            sort: "${prefSort?js_string}",
            view: "${prefView?js_string}",
            savedCriteria: "${prefCriteria?js_string}",
            sorts: [<#list sorts as sort>{ id: "${sort.id?js_string}", field: "${sort.field?js_string}", ascending: ${(sort.ascending == "true")?string} }<#if sort_has_next>,</#if></#list>],
            criteria: [<#list criteria as criterion>{ id: "${criterion.id?js_string}", key: "${criterion.key?js_string}", ds: "${criterion.ds?js_string}" }<#if criterion_has_next>,</#if></#list>],
            thumbnailName: "${thumbnail.name?js_string}",
            thumbnailFallbackName: "${thumbnail.fallback?js_string}",
            isExternalUser: ${isbeCPGExternalUser?string},
            pageSize: ${pageSize?c}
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

      <div class="dashlet product-visual-catalog">
         <div class="title">${msg("header")}<span id="${el}-summary" class="pvc-summary"></span></div>
         <div class="toolbar flat-button pvc-toolbar">
            <div class="pvc-search">
               <input id="${el}-searchText" type="text" maxlength="1024" placeholder="${msg("search.placeholder")?html}" title="${msg("search.description")?html}" />
            </div>
            <span class="yui-button yui-menu-button" id="${el}-types">
               <span class="first-child">
                  <button type="button" tabindex="0"></button>
               </span>
            </span>
            <select id="${el}-types-menu">
            <#list types as type>
               <option value="${type.name?html}">${msg("type." + type.name)}</option>
            </#list>
            </select>
            <span class="yui-button yui-menu-button" id="${el}-filters">
               <span class="first-child">
                  <button type="button" tabindex="0"></button>
               </span>
            </span>
            <select id="${el}-filters-menu">
            <#list filters as filter>
               <option value="${filter.type?html}">${msg("filter." + filter.type)}</option>
            </#list>
            </select>
            <span id="${el}-criteria" class="pvc-criteria"></span>
            <span class="yui-button yui-menu-button pvc-add-criterion" id="${el}-addCriterion">
               <span class="first-child">
                  <button type="button" tabindex="0" title="${msg("criterion.add.description")?html}"></button>
               </span>
            </span>
            <select id="${el}-addCriterion-menu">
            <#list criteria as criterion>
               <option value="${criterion.id?html}">${msg("criterion." + criterion.id)}</option>
            </#list>
            </select>
            <span id="${el}-criterionPicker" class="pvc-criterion-picker hidden">
               <label id="${el}-criterionPickerLabel" for="${el}-criterionValues"></label>
               <select id="${el}-criterionValues"></select>
               <a href="#" class="pvc-picker-cancel" data-action="cancel-criterion" title="${msg("criterion.cancel")?html}"></a>
            </span>
            <span class="yui-button yui-menu-button pvc-sort" id="${el}-sorts">
               <span class="first-child">
                  <button type="button" tabindex="0"></button>
               </span>
            </span>
            <select id="${el}-sorts-menu">
            <#list sorts as sort>
               <option value="${sort.id?html}">${msg("sort." + sort.id)}</option>
            </#list>
            </select>
            <span class="pvc-view-toggle">
               <a href="#" id="${el}-viewGrid" class="pvc-view pvc-view-grid" data-action="view" data-view="grid" title="${msg("button.view.grid")?html}"></a>
               <a href="#" id="${el}-viewList" class="pvc-view pvc-view-list" data-action="view" data-view="list" title="${msg("button.view.list")?html}"></a>
            </span>
         </div>
         <div id="${el}-families" class="pvc-families"></div>
         <div class="body scrollableList" style="height: ${(args.height!"640")?html}px;">
            <div id="${el}-cards" class="pvc-cards"></div>
         </div>
         <div class="pvc-footer">
            <span id="${el}-range" class="pvc-range"></span>
            <span id="${el}-pages" class="pvc-pages"></span>
         </div>
      </div>
   </@>
</@>
