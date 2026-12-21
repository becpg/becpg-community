<#macro renderDeliverables deliverables urlMap contentMap commentCounts>
	<#assign firstDel = true>
	<#list deliverables as deliverable>
		<#if deliverable?? && deliverable.hasPermission("Read")>
			<#if !firstDel>,</#if><#assign firstDel = false>
			<#escape x as jsonUtils.encodeJSONString(x)>
				{
					"name": "${deliverable.properties["pjt:dlDescription"]!""}",
					"sort": ${(deliverable.properties["bcpg:sort"]!0)?c},
					"nodeRef": "${deliverable.nodeRef}",
					"state": "${deliverable.properties["pjt:dlState"]!""}",
					"url": "${urlMap[deliverable.nodeRef.toString()]!""}",
					"completionPercent": "${deliverable.properties["pjt:completionPercent"]!""}",
					"commentCount": "${(commentCounts[deliverable.nodeRef.toString()]!0)?c}",
					"contents": [
					<#if contentMap[deliverable.nodeRef.toString()]??>
						<#assign firstContent = true>
						<#list contentMap[deliverable.nodeRef.toString()] as content>
							<#if content?? && content != "" && content.hasPermission("Read")>
								<#if !firstContent>,</#if><#assign firstContent = false>
								{
									"name": "${content.properties.name!""}",
									"nodeRef": "${content.nodeRef}",
									"type": "${content.typeShort}",
									"siteId": "${content.getSiteShortName()!""}",
									"path": "${content.displayPath!""}",
									"isContainer": ${content.isContainer?string}
								}
							</#if>
						</#list>
					</#if>
					]
				}
			</#escape>
		</#if>
	</#list>
</#macro>
{
	"tasks": [
	<#list results as entry>
		<#escape x as jsonUtils.encodeJSONString(x)>
		{
			"nodeRef": "${entry.nodeRef}",
			"status": ${entry.status?c},
			<#if entry.status == 200 && entry.task??>
			"task": {
				<#if entry.task.parent.hasPermission("Read") && entry.task.parent.parent.hasPermission("Read") && entry.task.parent.parent.parent.hasPermission("Read")>
				"entityNodeRef": "${entry.task.parent.parent.parent.nodeRef}",
				<#else>
				"entityNodeRef": "#access_forbidden",
				</#if>
				"name": "${entry.task.properties["pjt:tlTaskName"]!""}",
				"description": "${entry.task.properties["pjt:tlTaskDescription"]!""}",
				"state": "${entry.task.properties["pjt:tlState"]!""}",
				"completionPercent": "${entry.task.properties["pjt:completionPercent"]!""}",
				"commentCount": "${(entry.commentCounts[entry.task.nodeRef.toString()]!0)?c}",
				"nodeRef": "${entry.task.nodeRef}",
				"isRefusedEnabled": <#if entry.isRefusedEnabled?? && entry.isRefusedEnabled>true<#else>false</#if>,
				"deliverables": [
				<#if entry.deliverables??>
					<@renderDeliverables entry.deliverables entry.urlMap entry.contentMap entry.commentCounts/>
				</#if>
				]
			}
			<#else>
			"task": null
			</#if>
		}<#if entry_has_next>,</#if>
		</#escape>
	</#list>
	]
}
