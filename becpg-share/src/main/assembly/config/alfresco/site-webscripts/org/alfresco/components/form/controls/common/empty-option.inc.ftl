<#--
   Label of the empty option of a native drop-down list. In a search or filter form the empty option
   leaves the criterion out, so it reads "All"; in an edit or create form it clears the value, so it
   reads "None". A search form is told by its form id ("search", "filter", "ecmFilter"...) or by the
   "isSearch" parameter of the control.
-->
<#function isFilterFormField field>
   <#if field.control.params.isSearch??>
      <#return true>
   </#if>
   <#return args.formId?? && args.formId?lower_case?matches(".*(search|filter).*")>
</#function>

<#function emptyOptionLabel field>
   <#if isFilterFormField(field)>
      <#return msg("form.control.selectone.empty.all")>
   </#if>
   <#return msg("form.control.selectone.empty.none")>
</#function>
