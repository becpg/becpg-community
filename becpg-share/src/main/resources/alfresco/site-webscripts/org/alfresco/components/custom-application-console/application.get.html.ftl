<#-- Icon set of the product type icons, right after the theme of the Application console tool -->
<@markup id="becpg-icon-set" target="theme" action="after">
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
