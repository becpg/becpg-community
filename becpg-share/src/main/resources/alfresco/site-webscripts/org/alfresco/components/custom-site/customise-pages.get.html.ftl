<#-- Icon set of the site, saved with the site theme. Rendered before the page markup, then moved under the
     theme by becpg-customise-pages.js, the Share template having no markup of its own around the theme -->
<@markup id="becpg-site-icon-set-js" target="js" action="after">
   <@script src="${url.context}/res/components/site/becpg-customise-pages.js" group="site"/>
</@markup>

<@markup id="becpg-site-icon-set" target="html" action="before">
   <#assign el=args.htmlid?html/>
   <div id="${el}-iconset" class="bcpg-site-icon-set hidden">
      <label class="bcpg-theme-forced"><input type="checkbox" id="${el}-theme-forced"<#if siteThemeForced!false> checked="checked"</#if> /> ${msg("label.themeForced")?html}</label>
      <div class="bcpg-icon-set-note">${msg("label.themeForced.note")?html}</div>
      <h2>${msg("header.iconSet")}</h2>
      <div class="flat-button">
         <select id="${el}-iconset-menu">
            <#list iconSets![] as iconSet>
            <option value="${iconSet.id}"<#if iconSet.selected> selected="selected"</#if>><#if iconSet.id?has_content>${msg("iconSet." + iconSet.id)?html}<#else>${msg("label.applicationIconSet")?html}</#if></option>
            </#list>
         </select>
      </div>
      <div class="bcpg-icon-set-note">${msg("label.iconSet.note")?html}</div>
   </div>
</@markup>
