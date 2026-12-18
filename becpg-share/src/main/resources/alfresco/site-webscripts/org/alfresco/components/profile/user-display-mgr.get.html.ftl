<#-- Display preferences of the user (#39520) -->
<@markup id="css">
   <@link href="${url.context}/res/components/profile/user-display-mgr.css" group="profile"/>
</@>
<@markup id="js">
   <@script src="${url.context}/res/components/profile/user-display-mgr.js" group="profile"/>
</@>
<@markup id="html">
   <@uniqueIdDiv>
      <#assign el=args.htmlid?html/>
      <script type="text/javascript">//<![CDATA[
         new beCPG.component.UserDisplayManager("${el}").setOptions(
         {
            darkModeThemes: [<#list darkModeThemes as themeId>"${themeId?js_string}"<#if themeId_has_next>,</#if></#list>]
         }).setMessages(${messages});
      //]]></script>
      <#-- Same markup as the forms of the other profile tabs (Language), so that every theme lays it out alike -->
      <div id="${el}-body" class="user-display-mgr form-container">
         <form id="${el}-form" onsubmit="return false;">
            <div class="form-fields">
               <div class="set">
                  <div class="set-bordered-panel">
                     <div class="set-bordered-panel-heading">${msg("header.display")}</div>
                     <div class="set-bordered-panel-body">
                        <div class="form-field">
                           <label for="${el}-theme">${msg("label.theme")}:</label>
                           <select id="${el}-theme"<#if themeForced> disabled="disabled"</#if>>
                              <option value="">${msg("option.siteTheme")?html}</option>
                              <#list themes as theme>
                              <option value="${theme.id?html}"<#if theme.selected> selected="selected"</#if>>${theme.title?html}</option>
                              </#list>
                           </select>
                           <div class="user-display-note">${msg(themeForced?string("note.themeForced", "note.siteMayImpose"))?html}</div>
                        </div>
                        <div class="form-field">
                           <label for="${el}-colorScheme">${msg("label.colorScheme")}:</label>
                           <select id="${el}-colorScheme">
                              <#list colorSchemes as scheme>
                              <option value="${scheme}"<#if scheme == colorScheme> selected="selected"</#if>>${msg("option.colorScheme." + scheme)?html}</option>
                              </#list>
                           </select>
                           <div class="user-display-note">${msg("note.colorScheme")?html}</div>
                        </div>
                     </div>
                  </div>
               </div>
            </div>
            <div class="form-buttons">
               <span class="yui-button yui-submit-button alf-primary-button" id="${el}-save">
                  <span class="first-child"><button type="button">${msg("button.save")}</button></span>
               </span>
            </div>
         </form>
      </div>
   </@>
</@>
