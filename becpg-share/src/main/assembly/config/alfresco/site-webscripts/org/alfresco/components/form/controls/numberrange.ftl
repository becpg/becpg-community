<#assign viewFormat>${msg("form.control.date-picker.view.date.format")}</#assign>

<div class="form-field">
   <#assign controlId = fieldHtmlId + "-cntrl">
   
   <script type="text/javascript">//<![CDATA[
   (function()
   {
      var numberRange = new Alfresco.NumberRange("${controlId}", "${fieldHtmlId}").setMessages(
         ${messages}
      );
      // beCPG: a bound typed with the decimal comma of the user locale is searched with a point
      numberRange._updateCurrentValue = function()
      {
         YAHOO.util.Dom.get(this.valueHtmlId).value = beCPG.util.normalizeDecimal(this.currentMinNumber) + "|" +
               beCPG.util.normalizeDecimal(this.currentMaxNumber);
      };
   })();
   //]]></script>
   
   <label for="${controlId}">${field.label?html}:</label>
   
   <input id="${fieldHtmlId}" type="hidden" name="${field.name}-range" value="" />
  
   <div id="${controlId}" >
      <div class="yui-g number-range">
         <div class="yui-u first">
            <span>${msg("form.control.range.min")}:</span>
            <#-- min value -->
            <input id="${controlId}-min" name="-" type="text" aria-label="${field.label?html} - ${msg("form.control.range.min")?html}" autocomplete="off" class="number number-range" <#if field.description??>title="${field.description}"</#if> tabindex="0" />
         </div>
         <div class="yui-u">
            <span>${msg("form.control.range.max")}:</span>
            <#-- max value -->
            <input id="${controlId}-max" name="-" type="text" aria-label="${field.label?html} - ${msg("form.control.range.max")?html}"  autocomplete="off" class="number number-range" <#if field.description??>title="${field.description}"</#if> tabindex="0" />
            <#if !(field.control.params.isSearch??)>
             <#if !field.disabled || (field.control.params.forceEditable?? && field.control.params.forceEditable == "true")>
                 <@formLib.renderFieldHelp field=field />
             </#if>
            </#if> 
         </div>
      </div>
   </div>
   
</div>