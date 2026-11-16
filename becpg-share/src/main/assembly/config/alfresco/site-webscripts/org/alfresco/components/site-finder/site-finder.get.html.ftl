<@markup id="css" >
   <#-- CSS Dependencies -->
   <@link href="${url.context}/res/components/site-finder/site-finder.css" group="site-finder"/>
   <@link href="${url.context}/res/modules/delete-site.css" group="site-finder"/>
</@>

<@markup id="js">
   <#-- JavaScript Dependencies -->
   <@script src="${url.context}/res/components/site-finder/site-finder.js" group="site-finder"/>
   <@script src="${url.context}/res/modules/delete-site.js" group="site-finder"/>
</@>

<@markup id="widgets">
   <@createWidgets group="site-finder"/>
   <@inlineScript group="site-finder">
      YAHOO.util.Event.addListener("${args.htmlid?js_string}-createSite", "click", function()
      {
         Alfresco.module.getCreateSiteInstance().show();
      });
   </@>
</@>

<@markup id="html">
   <@uniqueIdDiv>
      <#assign el=args.htmlid?html>
      <div id="${el}-body" class="site-finder">
         <div class="title"><label for="${el}-term">${msg("site-finder.heading")}</label></div>
         <div class="finder-wrapper">
            <div class="search-bar theme-bg-color-3">
               <div class="search-text"><input type="text" id="${el}-term" class="search-term" maxlength="256" placeholder="${msg("site-finder.placeholder")?html}" /></div>
               <div class="search-button"><button id="${el}-button">${msg("site-finder.search-button")}</button></div>
               <div class="create-site-button"><button type="button" id="${el}-createSite">${msg("site-finder.create-site")}</button></div>
            </div>
            <div id="${el}-sites" class="results"></div>
         </div>
      </div>
   </@>
</@>