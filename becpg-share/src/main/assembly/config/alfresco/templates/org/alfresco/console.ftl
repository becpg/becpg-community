<#include "include/alfresco-template.ftl" />
<#-- Overrides the Alfresco console template (alfresco/templates of the config assembly: the copy in the
     share jar was shadowed by the one of share.war). The tool panel opens at 260px so that the longest tool
     names ("Composants du tableau de bord") fit on one line -->
<@templateHeader>
   <@markup id="resizer">
   <script type="text/javascript">//<![CDATA[
      new Alfresco.widget.Resizer("Console").setOptions(
      {
         initialWidth: 260
      });
   //]]></script>
   </@>
</@>

<@templateBody>
   <@markup id="alf-hd">
   <div id="alf-hd">
      <@region scope="global" id="share-header" chromeless="true"/>
   </div>
   </@>
   <@markup id="bd">
   <div id="bd">
      <div class="yui-t1" id="alfresco-console">
         <div id="yui-main">
            <div class="yui-b" id="alf-content">
               <@region id="ctool" scope="page" />
            </div>
         </div>
         <div class="yui-b" id="alf-filters">
            <@region id="tools" scope="page" />
         </div>
      </div>
      <@region id="html-upload" scope="template" />
      <@region id="flash-upload" scope="template" />
      <@region id="file-upload" scope="template" />
      <@region id="dnd-upload" scope="template"/>
   </div>
   </@>
</@>

<@templateFooter>
   <@markup id="alf-ft">
   <div id="alf-ft">
      <@region id="footer" scope="global" />
   </div>
   </@>
</@>