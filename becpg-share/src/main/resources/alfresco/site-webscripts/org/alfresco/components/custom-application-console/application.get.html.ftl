<#-- Icon set of the product type icons, right after the theme of the Application console tool -->
<@markup id="becpg-icon-set" target="theme" action="after">
   <#-- #39520: the theme above applies to every user, who can no longer choose another one -->
   <div class="row">
      <div class="label">&nbsp;</div>
      <div class="bcpg-theme-forced"><label><input type="checkbox" id="console-options-theme-forced" name="console-options-theme-forced" value="true"<#if themeForced!false> checked="checked"</#if> /> ${msg("label.themeForced")?html}</label></div>
   </div>
   <div class="row">
      <div class="label">${msg("label.iconSet")}:</div>
      <div class="flat-button">
         <select id="console-options-iconset-menu" name="console-options-iconset-menu">
            <#list iconSets![] as iconSet>
            <option value="${iconSet.id}"<#if iconSet.selected> selected="selected"</#if>>${msg("iconSet." + iconSet.id)?html}</option>
            </#list>
         </select>
      </div>
   </div>
   <div class="row bcpg-icon-set-note-row">
      <div class="label">&nbsp;</div>
      <div class="bcpg-icon-set-note">${msg("label.iconSet.note")?html}</div>
   </div>
</@markup>
