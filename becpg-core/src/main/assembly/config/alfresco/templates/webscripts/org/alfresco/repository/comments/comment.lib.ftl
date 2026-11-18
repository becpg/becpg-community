<#-- Renders a person object. -->
<#macro renderPerson person fieldName>
<#escape x as jsonUtils.encodeJSONString(x)>
   "${fieldName}":
   {
   <#if person.assocs["cm:avatar"]??>
      "avatarRef": "${person.assocs["cm:avatar"][0].nodeRef?string}",
   </#if>
      "username": "${person.properties["cm:userName"]}",
      "firstName": "${person.properties["cm:firstName"]!""}",
      "lastName": "${person.properties["cm:lastName"]!""}"
   },
</#escape>
</#macro>

<#--
   This template renders a comment.
-->
<#macro commentJSON item parent>
<#assign isExternalUser=bTemplate.isCurrentUserExternal()>                                         
<#assign canModifyComment=bTemplate.canModifyComment(item.node)>
<#escape x as jsonUtils.encodeJSONString(x)>
{
   "url": "api/comment/node/${item.node.nodeRef?replace('://','/')}",
   "nodeRef": "${item.node.nodeRef}",
   "name": "${item.node.properties.name!''}",
   "title": "${item.node.properties.title!''}",
   "content": "${stringUtils.stripUnsafeHTML(item.node.content)}",
   "restricted": ${(item.node.properties["bcpg:restrictedAccess"]!false)?string},
   <#if item.node.assocs["bcpg:commentReplyTo"]??>
   "replyTo": "${item.node.assocs["bcpg:commentReplyTo"][0].nodeRef}",
   </#if>
   "isExternalUser": ${isExternalUser?string},
   <#if item.author??>
   <@renderPerson person=item.author fieldName="author" />
   <#else>
   "author":
   {
      "username": "${item.node.properties.creator}"
   },
   </#if>
   "createdOn": "${item.node.properties.created?string("MMM dd yyyy HH:mm:ss 'GMT'Z '('zzz')'")}",
   "modifiedOn": "${item.node.properties.modified?string("MMM dd yyyy HH:mm:ss 'GMT'Z '('zzz')'")}",
   "createdOnISO": "${xmldate(item.node.properties.created)}",
   "modifiedOnISO": "${xmldate(item.node.properties.modified)}",
   "isUpdated": ${item.isUpdated?string},
   "permissions":
   {
   <#if parent?? && (parent.isLocked || parent.hasAspect("cm:workingcopy"))>
      "edit": false,
      "delete": false
   <#else>
      "edit": ${(item.canEditComment && canModifyComment)?string},
      "delete": ${(item.node.hasPermission("Delete") && canModifyComment)?string}
   </#if>
   }
   <#if item.replies??>,
   "replies":
   [
   <#list item.replies as reply>
      <@commentJSON item=reply parent=parent /><#if reply_has_next>,</#if>
   </#list>
   ]
   </#if>
}
</#escape>
</#macro>