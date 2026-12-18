<#assign el=args.htmlid?html>

<#-- Level of a used percentage: ok below 70, warning below 85, critical above -->
<#function usageLevel percent>
   <#if percent gte 85><#return "critical"></#if>
   <#if percent gte 70><#return "warning"></#if>
   <#return "ok">
</#function>

<#macro ringKpi label percent detail>
   <div class="kpi kpi-ring kpi-${usageLevel(percent)}">
      <div class="kpi-ring-figure" style="--kpi-value: ${percent?string("0")};"><span>${percent?string("0")} %</span></div>
      <div class="kpi-label">${label}</div>
      <#if detail?length &gt; 0><div class="kpi-detail">${detail}</div></#if>
   </div>
</#macro>

<#-- A count that opens its detail panel: the link id is wired in becpg-admin.js -->
<#macro numberKpi label value id>
   <a href="#" id="${el}-${id}" class="kpi kpi-number kpi-link">
      <div class="kpi-figure">${value}</div>
      <div class="kpi-label">${label}</div>
   </a>
</#macro>

<#-- A licence line: label, used share of the allowance as a bar, used / allowed -->
<#macro licence label used allowed>
   <#if allowed &gt; 0>
      <#assign share = used * 100 / allowed>
      <#if share &gt; 100><#assign share = 100></#if>
   <#elseif used &gt; 0>
      <#assign share = 100>
   <#else>
      <#assign share = 0>
   </#if>
   <div class="licence<#if used gt allowed> licence-exceeded</#if>">
      <span class="licence-label">${label?replace(":", "")}</span>
      <span class="licence-bar"><span style="width: ${share?string("0")}%;"></span></span>
      <span class="licence-count">${used} / ${allowed}</span>
   </div>
</#macro>

<#-- A module licence line: a quota of 0 means the module is not activated, a negative one that it is unlimited -->
<#macro moduleLicence label used allowed>
   <#if allowed &gt; 0>
      <@licence label=label used=used allowed=allowed />
   <#else>
      <div class="licence<#if allowed == 0> licence-disabled</#if>">
         <span class="licence-label">${label?replace(":", "")}</span>
         <span class="licence-bar"><span style="width: 0%;"></span></span>
         <span class="licence-count"><#if allowed == 0>${msg("label.licence.disabled")}<#else>${used} / ${msg("label.licence.unlimited")}</#if></span>
      </div>
   </#if>
</#macro>

<@markup id="css" >
   <#-- CSS Dependencies -->
 <@link rel="stylesheet" type="text/css" href="${url.context}/res/components/console/becpg-admin.css" group="becpg-admin" />
</@>

<@markup id="js">
   <#-- JavaScript Dependencies -->
   <@script type="text/javascript" src="${url.context}/res/components/console/consoletool.js" group="becpg-admin" ></@script>
   <@script type="text/javascript" src="${url.context}/res/components/console/becpg-admin.js" group="becpg-admin" ></@script>
</@>


<@markup id="widgets">
   <@createWidgets group="becpg-admin"/> 		
</@>

<@markup id="html">
 <@uniqueIdDiv>
	<div id="${el}-body" class="becpg-admin-console">
		<#if user.isAdmin> 
			 <div class="yui-g">
					 <div class="yui-u first system-info-container">	
						<div class="header-bar">
				         <div class="title">${msg("label.informations")}</div>
				      </div>      
				      <div class="section">
				         <div class="kpi-row">
				            <@ringKpi label=msg("kpi.memory") percent=memoryPerc detail=usedMem?string("0") + " / " + systemInfo.maxMemory?string("0") + " Mo" />
				            <@ringKpi label=msg("kpi.disk") percent=diskPerc detail="" />
				            <@numberKpi label=msg("kpi.connectedUsers") value=systemInfo.connectedUsers id="connected-users-kpi" />
				            <@numberKpi label=msg("kpi.batchCounts") value=systemInfo.batchCounts id="batch-counts-kpi" />
				         </div>
				         <div class="licences">
				            <div class="licences-title">${msg("label.licences")}</div>
				            <@licence label=msg("label.namedReadUsers") used=systemInfo.namedReadUsers allowed=systemInfo.license.allowedNamedRead />
				            <@licence label=msg("label.namedWriteUsers") used=systemInfo.namedWriteUsers allowed=systemInfo.license.allowedNamedWrite />
				            <@licence label=msg("label.concurrentReadUsers") used=systemInfo.concurrentReadUsers allowed=systemInfo.license.allowedConcurrentRead />
				            <@licence label=msg("label.concurrentWriteUsers") used=systemInfo.concurrentWriteUsers allowed=systemInfo.license.allowedConcurrentWrite />
				            <@licence label=msg("label.concurrentSupplierUsers") used=systemInfo.concurrentSupplierUsers allowed=systemInfo.license.allowedConcurrentSupplier />
				            <@moduleLicence label=msg("label.olapUsers") used=systemInfo.olapUsers allowed=systemInfo.license.allowedOlapNamed />
				            <@moduleLicence label=msg("label.aiUsers") used=systemInfo.aiUsers allowed=systemInfo.license.allowedAiNamed />
				            <@moduleLicence label=msg("label.regulatoryUsers") used=systemInfo.regulatoryUsers allowed=systemInfo.license.allowedRegulatoryNamed />
				         </div>
				         <div class="infos">
				            <label>${msg("label.becpgSchema")}</label>
				            <#if versionDate??>
				               <span class="info">${version?string} - ${versionDate?datetime}</span><br/>
				            <#else>
				               <span class="info">${systemInfo.becpgSchema}</span><br/>
				            </#if>
				            <label>${msg("label.totalMemory")}</label>
				            <span class="info">${systemInfo.totalMemory?string("0")} Mo</span><br/>
				            <label>${msg("label.freeMemory")}</label>
				            <span class="info">${freeMem?string("0")} Mo</span><br/>
				            <#if systemInfo.withoutLicenseUsers?? && systemInfo.withoutLicenseUsers &gt; 0>
				               <label>${msg("label.withoutLicenseUsers")}</label>
				               <span class="error">${systemInfo.withoutLicenseUsers?string("0")}</span><br/>
				            </#if>
				         </div>
				      </div>
					</div>
					<div class="yui-u system-action-container">
				     	<div class="header-bar">
				         <div class="title">${msg("label.actions")}</div>
				      </div>      
				      <div class="section">
				      <@markup id="actions">
					    	<div class="action">
					    		<button type="button" name="${el}-init-repo-button" id="${el}-init-repo-button">${msg("button.init-repo")}</button>
					    		<label for="${el}-init-repo-button">${msg("label.init-repo")}</label>   		
					    	</div>
					  		  <div class="action">
					    		<button type="button" name="${el}-empty-cache" id="${el}-empty-cache-button">${msg("button.empty-cache")}</button>
					    		<label for="${el}-empty-cache-button">${msg("label.empty-cache")}</label>    		
					  		  </div>
					  		  <div class="action">
					    		<button type="button" name="${el}-show-users" id="${el}-show-users-button">${msg("button.show-users")}</button>
					    		<label for="${el}-show-users-button">${msg("label.show-users")}</label>    		
					  		  </div>
					  		  <div class="action">
					    		<button type="button" name="${el}-show-batches" id="${el}-show-batches-button">${msg("button.show-batches")}</button>
					    		<label for="${el}-show-batches-button">${msg("label.show-batches")}</label>    		
					  		  </div>
						</div>
					 </@markup>	
				    </div>
			   </div>
		   </#if>
			<div class="yui-g">
				<div class="yui-u first system-charact-container">	
					<div class="header-bar">
			         <div class="title">${msg("label.characts")}</div>
			      </div>      
			      <div class="section">
			      <#list systemEntities as item>
				     		 <div class="action">				
				     		 	${msg("label.characts.edit")}<a href="${url.context}/page/entity-data-lists?nodeRef=${item.nodeRef}"><span class="systemEntity">${item.name}</span></a>
				     		 	<#if item.title?? && item.title?length &gt; 0 && item.title != item.name><span>(${item.title})</span></#if>
				    		   <#if item.description??  && item.description?length &gt; 0 ><p>${item.description}</p></#if>
					    	</div>
					</#list>
					</div>
				</div>
				<div class="yui-u system-folder-container">
			     	<div class="header-bar">
			         <div class="title">${msg("label.systemFolders")}</div>
			      </div>      
			      <div class="section">
			        <#list systemFolders as item>
						<div class="action">				
							${msg("label.systemFolder.access")}<a href="${url.context}/page/repository#filter=path|${item.urlPath?url}"><span class="systemFolder">${item.name}</span></a>
				    		<#if item.title?? && item.title?length &gt; 0 && item.title != item.name><span>(${item.title})</span></#if>
				    		<#if item.description??  && item.description?length &gt; 0 ><p>${item.description}</p></#if>
				    	</div>
				    </#list>
					</div>
			    </div>
		   </div>
	</div>
</@>
</@>