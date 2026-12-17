
<@markup id="customSearch-css" target="css"  action="after">
   <#-- CSS Dependencies -->
  <#include "../form/form.css.ftl"/>
  
   <@link rel="stylesheet" type="text/css" href="${url.context}/res/components/documentlibrary/actions.css" group="search"/>
   <@link rel="stylesheet" type="text/css" href="${url.context}/res/modules/documentlibrary/global-folder.css" group="search"/>
   <@link rel="stylesheet" type="text/css" href="${url.context}/res/components/people-finder/people-finder.css" group="search"/>
	
	
  <@link href="${url.context}/res/css/beCPG.css" group="search"/>
  <@link href="${url.context}/res/components/search/savedsearch-picker.css" group="search"/>
  <@link href="${url.context}/res/components/search/custom-search.css" group="search"/>
</@>

<@markup id="customSearch-js" target="js" action="replace">
   <#-- JavaScript Dependencies -->
   <#include "../form/form.js.ftl"/>
    <@script src="${url.context}/res/components/form/date-range.js" group="form"/>
    <@script src="${url.context}/res/components/form/number-range.js" group="form"/>
   
    <@script type="text/javascript" src="${url.context}/res/components/documentlibrary/actions.js" group="search"/>
    <@script type="text/javascript" src="${url.context}/res/modules/documentlibrary/doclib-actions.js" group="search"/> 
	<@script type="text/javascript" src="${url.context}/res/components/common/common-component-style-filter-chain.js" group="search"/>
	<@script type="text/javascript" src="${url.context}/res/components/documentlibrary/actions-util.js" group="search"/>
	<@script type="text/javascript" src="${url.context}/res/modules/simple-dialog.js" group="search"/>
	<@script type="text/javascript" src="${url.context}/res/modules/documentlibrary/global-folder.js" group="search"/>
	<@script type="text/javascript" src="${url.context}/res/modules/documentlibrary/copy-move-to.js" group="search"/>
	<@script type="text/javascript" src="${url.context}/res/components/people-finder/people-finder.js" group="search"/>

    <@script src="${url.context}/res/js/async-download.js" group="search"/>

	<@script src="${url.context}/res/components/search/search-lib.js" group="search"/>
	<@script src="${url.context}/res/components/search/search.js" group="search"/>

    <@script src="${url.context}/res/components/search/savedsearch-picker.js"  group="search" />
    <@script src="${url.context}/res/components/search/search-facets.js"  group="search" />
    <@script src="${url.context}/res/components/search/search-filters.js"  group="search" />
    <@script src="${url.context}/res/components/search/similar-entities.js"  group="search" />
    <@script src="${url.context}/res/components/search/custom-search.js"  group="search" />
  
   <@script src="${url.context}/res/components/search/advsearch.js" group="search"/>
   
</@>
<#--
<@markup id="customAction-js" target="widgets" action="after">
  <@script type="text/javascript" src="${url.context}/res/components/documentlibrary/becpg/core-docLibAction.js" group="custom-actions"/> 
  <@script type="text/javascript" src="${url.context}/res/components/documentlibrary/becpg/plm-docLibAction.js" group="custom-actions"/> 
</@>	
-->

<@markup id="customSearch-html" target="html" action="replace">
   <@uniqueIdDiv>
      <#assign el=args.htmlid>
      <#assign searchconfig=config.scoped['Search']['search']>
      <div id="${el}-body" class="search">
         <#assign context=searchconfig.getChildValue('repository-search')!"context">
         <#if context != "always">
         <div class="search-scope" role="group" aria-label="${msg('label.search-scope')?html}">
            <button type="button" id="${el}-repo-link" class="search-scope-option<#if searchRepo> is-active</#if><#if context == "none"> hidden</#if>" aria-pressed="${searchRepo?c}">${msg('message.repository')}</button>
            <button type="button" id="${el}-all-sites-link" class="search-scope-option<#if searchAllSites && !searchRepo> is-active</#if>" aria-pressed="${(searchAllSites && !searchRepo)?c}">${msg('message.allsites')}</button>
            <#if siteId?length != 0><button type="button" id="${el}-site-link" class="search-scope-option<#if !searchAllSites && !searchRepo> is-active</#if>" aria-pressed="${(!searchAllSites && !searchRepo)?c}">${msg('message.singlesite', siteTitle)?html}</button></#if>
         </div>
         </#if>
         <div class="search-box-adv">
            <div class="search-field">
               <input type="text" class="terms" name="${el}-search-text" id="${el}-search-text" value="" maxlength="1024" placeholder="${msg('search.placeholder')?html}" aria-label="${msg('label.search-terms')?html}" />
               <div id="${el}-mode" class="search-mode hidden" role="group" aria-label="${msg('label.search-mode')?html}">
                  <button type="button" class="search-mode-option is-active" data-mode="lexical" aria-pressed="true">${msg('search.mode.lexical')}</button>
                  <button type="button" class="search-mode-option" data-mode="hybrid" aria-pressed="false" title="${msg('search.mode.hybrid.tooltip')?html}" aria-describedby="${el}-mode-hint">${msg('search.mode.hybrid')}</button>
                  <span id="${el}-mode-hint" class="visually-hidden">${msg('search.mode.hybrid.tooltip')?html}</span>
               </div>
               <button type="button" id="${el}-help-button" class="search-help-button" aria-expanded="false" aria-controls="${el}-help" title="${msg('help.button')?html}"><span class="visually-hidden">${msg('help.button')}</span></button>
            </div>
            <div class="search-type">
               <#-- component to show list of forms, displays current form -->
               <span class="selected-form-button">
                  <span id="${el}-selected-form-button" class="yui-button yui-menu-button">
                     <span class="first-child">
                        <button type="button" tabindex="0" title="${msg('label.search-type')?html}"></button>
                     </span>
                  </span>
               </span>
               <#-- menu list of available forms, grouped by family of types -->
               <div id="${el}-selected-form-list" style="visibility:hidden; position:absolute" class="yuimenu search-type-menu">
                  <div class="bd">
                     <ul class="first-of-type">
                        <#list searchForms as f><#if !(f.type??)>
                        <li><span class="form-type-name" tabindex="0">${f.label?html}</span></li>
                        </#if></#list>
                     </ul>
                     <#list searchFormGroups as g>
                     <h6>${g.label?html}</h6>
                     <ul>
                        <#list g.forms as f>
                        <li><span class="form-type-name" tabindex="0">${f.label?html}</span></li>
                        </#list>
                     </ul>
                     </#list>
                  </div>
               </div>
            </div>
            <div class="search-filter">
               <span class="adv-search-button">
                  <span id="${el}-adv-search-button" class="yui-button yui-menu-button">
                     <span class="first-child">
                        <button type="button" tabindex="0" aria-label="${msg("search.form.filter")?html}" aria-haspopup="dialog" aria-expanded="false"></button>
                     </span>
                  </span>
               </span>
               <div id="${el}-adv-search-panel" style="visibility:hidden; position:absolute" class="yuimenu" role="dialog" aria-label="${msg("search.form.filter")?html}">
                  <div class="bd">
                     <p id="${el}-forms-hint" class="adv-search-hint hidden">${msg("search.form.choose-type")}</p>
                     <div id="${el}-forms-types" class="adv-search-types hidden"></div>
                     <div id="${el}-forms" class="forms-container form-fields"></div>
                     <div class="yui-gc form-row adv-search-footer">
                        <button type="button" id="${el}-adv-reset" class="adv-search-secondary">${msg("button.reset-criteria")}</button>
                        <button type="button" id="${el}-adv-close" class="adv-search-secondary">${msg("button.close")}</button>
                        <div class="yui-u align-right">
                           <span id="${el}-search-button-2" class="yui-button yui-push-button search-icon">
                              <span class="first-child">
                                 <button type="button">${msg('button.search')}</button>
                              </span>
                           </span>
                        </div>
                     </div>
                  </div>
               </div>
            </div>
            <div class="search-submit">
               <span id="${el}-search-button-1" class="yui-button yui-push-button search-icon">
                  <span class="first-child">
                     <button type="button">${msg('button.search')}</button>
                  </span>
               </span>
            </div>
            <div id="${el}-savedSearchPicker" class="savedSearchPicker"></div>
         </div>

         <div id="${el}-help" class="search-help hidden" role="dialog" aria-labelledby="${el}-help-title">
            <div class="search-help-header">
               <h2 id="${el}-help-title" class="search-help-title">${msg("help.title")}</h2>
               <button type="button" class="search-help-close" title="${msg("button.close")?html}"><span class="visually-hidden">${msg("button.close")}</span></button>
            </div>
            <p class="search-help-intro">${msg("help.intro")}</p>
            <dl class="search-help-examples">
               <#list ["words", "phrase", "wildcard", "code"] as example>
               <dt><code>${msg("help.example." + example)?html}</code></dt>
               <dd>${msg("help.result." + example)?html}</dd>
               </#list>
            </dl>
            <p class="search-help-more">${msg("help.filters")}</p>
            <p class="search-help-more search-help-meaning hidden">${msg("help.meaning")}</p>
         </div>

         <div class="yui-ge search-bar theme-bg-color-3">
            <div class="yui-u first">
               <div class="item-select">
                  <button id="${el}-itemSelect-button" name="bulk-edit-itemSelect-button">${msg("menu.select")}&nbsp;&#9662;</button>
                  <div id="${el}-itemSelect-menu" class="yuimenu" style="visibility:hidden;">
                     <div class="bd">
                        <ul>
                           <li><a href="#"><span class="selectAll">${msg("menu.select.all")}</span></a></li>
                           <li><a href="#"><span class="selectInvert">${msg("menu.select.invert")}</span></a></li>
                           <li><a href="#"><span class="selectNone">${msg("menu.select.none")}</span></a></li>
                        </ul>
                     </div>
                  </div>
               </div>
               <div class="selected-items">
                  <button class="no-access-check" id="${el}-selectedItems-button" name="bulkedit-selectedItems-button">${msg("menu.selected-items")}&nbsp;&#9662;</button>
                  <div id="${el}-selectedItems-menu" class="yuimenu" style="visibility:hidden">
                     <div class="bd">
                        <ul>
                           <li><a type="" rel="" href="#" ><span class="onActionDownload">${msg("menu.selected-items.download")}</span></a></li>
                           <li><a type="" rel="" href="#" ><span class="onActionAssignWorkflow">${msg("menu.selected-items.assign-process")}</span></a></li>
                           <li><a type="" rel="content" href="#" ><span class="onActionQuickShare">${msg("menu.selected-items.quick-share")}</span></a></li>
                           <li><a type="" rel="content" href="#" ><span class="onActionAddToBasket">${msg("menu.selected-items.basket")}</span></a></li>
                           <li><a type="" rel="" href="#" ><span class="onActionCompareEntities">${msg("menu.selected-items.compare")}</span></a></li>
                           <li><a type="" rel="delete" href="#" ><span class="onActionDeleteMultiple">${msg("menu.selected-items.delete")}</span></a></li>
                        </ul>
                     </div>
                  </div>
               </div>

               <#-- beCPG : export -->
               <#if exportSearchTpls?has_content >
               <span class="yui-button yui-push-button" id="${el}-export-menubutton">
                  <span class="first-child"><button></button></span>
               </span>
               <select id="${el}-export-menu" >
                  <option value="-"></option>
                  <#list exportSearchTpls as exportSearchTpl>
                  <option value="${exportSearchTpl.nodeRef}" fileName="${exportSearchTpl.name}.${exportSearchTpl.format?lower_case}" reportTplName="${exportSearchTpl.reportTplName}">${exportSearchTpl.name}</option>
                  </#list>
               </select>
               </#if>
               <#-- beCPG : bulkedit -->
               <span id="${el}-bulk-edit" class="yui-button yui-push-button bulk-edit-button">
                  <button>
                     <span>${msg("button.bulkEdit")}</span>
                  </button>
               </span>

               <#if showWused >
               <span id="${el}-wused" class="yui-button yui-push-button wused-button">
                  <button>
                     <span>${msg("button.wused")}</span>
                  </button>
               </span>
               </#if>
               <span id="${el}-similar" class="yui-button yui-menu-button similar-button hidden">
                  <span class="first-child"><button type="button" aria-haspopup="menu">${msg("button.similar")}</button></span>
               </span>
               <div id="${el}-similar-menu" class="yuimenu" style="visibility:hidden">
                  <div class="bd">
                     <ul>
                        <li><a href="#"><span class="similar-sheet">${msg("menu.similar.sheet")}</span></a></li>
                        <li><a href="#"><span class="similar-composition">${msg("menu.similar.composition")}</span></a></li>
                     </ul>
                  </div>
               </div>
               <div class="yui-ge">
                  <div class="yui-u first align-center">
                     <div id="${el}-search-info" class="search-info" role="status" aria-live="polite">&nbsp;</div>
                  </div>
               </div>
            </div>
            <div class="yui-u align-right">
               <span id="${el}-view-toggle" class="search-view-toggle" role="group" aria-label="${msg("label.view")?html}">
                  <button type="button" class="search-view search-view-list" data-view="list" aria-pressed="false" title="${msg("button.view.list")?html}"><span class="visually-hidden">${msg("button.view.list")}</span></button><button type="button" class="search-view search-view-sheet" data-view="sheet" aria-pressed="false" title="${msg("button.view.sheet")?html}"><span class="visually-hidden">${msg("button.view.sheet")}</span></button><button type="button" class="search-view search-view-grid" data-view="grid" aria-pressed="false" title="${msg("button.view.grid")?html}"><span class="visually-hidden">${msg("button.view.grid")}</span></button>
               </span>
               <span id="${el}-sheet-columns" class="search-sheet-columns">
                  <button type="button" class="search-view search-sheet-columns-button" aria-haspopup="true" aria-expanded="false" aria-controls="${el}-sheet-columns-menu" title="${msg("button.columns")?html}"><span class="visually-hidden">${msg("button.columns")}</span></button>
                  <div id="${el}-sheet-columns-menu" class="search-sheet-columns-menu hidden" role="group" aria-label="${msg("button.columns")?html}"></div>
               </span>
               <span class="yui-button yui-push-button" id="${el}-sort-menubutton">
                  <span class="first-child"><button></button></span>
               </span>
               <select id="${el}-sort-menu" class="yuimenu hidden">
                  <#list sortFields as sort>
                  <option value="${sort.type!""}">${sort.label}</option>
                  </#list>
               </select>
            </div>
            <#-- The criteria of the search belong with its result count, in the same card -->
            <section id="${el}-applied" class="search-applied hidden" aria-label="${msg("label.applied-filters")?html}"></section>
         </div>

         <div id="${el}-notices" class="search-notices" role="status" aria-live="polite"></div>

         <div class="search-body">
            <button type="button" id="${el}-facets-toggle" class="search-facets-toggle hidden" aria-expanded="false" aria-controls="${el}-facets">${msg("label.filters")}</button>
            <div id="${el}-facets" class="search-facets hidden" aria-label="${msg("label.filters")?html}" role="region"></div>
            <div class="search-main">
               <div id="${el}-loading" class="search-loading hidden" role="status" aria-live="polite">
                  <p id="${el}-loading-label" class="search-loading-label"></p>
                  <div aria-hidden="true"><div class="search-skeleton-row"></div><div class="search-skeleton-row"></div><div class="search-skeleton-row"></div></div>
               </div>
               <div id="${el}-empty" class="search-empty hidden"></div>
               <div id="${el}-results" class="results"></div>

               <div id="${el}-search-bar-bottom" class="yui-gc search-bar search-bar-bottom theme-bg-color-3 hidden">
                  <div class="show-more">
                     <span id="${el}-show-more" class="yui-button yui-push-button">
                        <span class="first-child">
                           <button type="button">${msg("button.show-more")}</button>
                        </span>
                     </span>
                  </div>
               </div>
            </div>
         </div>
      </div>
      <#-- button the saved search picker clones -->
      <div id="custom-toolBar-template-button" class="hidden">
         <span class="yui-button yui-push-button">
            <span class="first-child">
               <button type="button"></button>
            </span>
         </span>
      </div>
   </@>
</@>
