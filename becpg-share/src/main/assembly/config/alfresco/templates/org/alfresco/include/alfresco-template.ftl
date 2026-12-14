<#import "../import/alfresco-common.ftl" as common />
<#--
   CONSTANTS & HELPERS
-->
<#-- Global flags retrieved from share-config (or share-config-custom) -->
<#assign DEBUG=(common.globalConfig("client-debug", "false") = "true")>
<#assign AUTOLOGGING=(common.globalConfig("client-debug-autologging", "false") = "true")>
<#-- allow theme to be specified in url args - helps debugging themes -->
<#assign theme = (page.url.args.theme!theme)?html />
<#-- beCPG: a colour variant keeps its own theme id but also carries the skin class of its base theme,
     so every rule of the base applies and the variant only redefines the colour tokens -->
<#assign themeBases = { "magoani-cosmechic": "ember-light", "cosmechic-violet": "ember-light" } />
<#assign themeSkinClasses = "yui-skin-" + theme />
<#if themeBases[theme]??><#assign themeSkinClasses = themeSkinClasses + " yui-skin-" + themeBases[theme] /></#if>
<#-- beCPG (#39520): light or dark rendering chosen by the user, set by fr.becpg.web.theme.BeCPGPageView for the
     themes that offer a dark rendering; written on <html> so that the first paint is already in the right scheme -->
<#assign bcpgColorScheme = (context.properties["becpgColorScheme"])!"light" />
<#if !["light", "dark", "system"]?seq_contains(bcpgColorScheme)><#assign bcpgColorScheme = "light" /></#if>
<#--
   UTILITY METHODS
   - <@script> & <@link> macros are now directives to improve resource handling
-->
<#--
   TEMPLATE MACROS
-->
<#--
   Template "templateHeader" macro.
   Includes preloaded YUI assets and essential site-wide libraries.
-->
<#macro templateHeader doctype="strict">
<#if doctype = "strict">
<!DOCTYPE html PUBLIC "-//W3C//DTD XHTML 1.0 Strict//EN" "http://www.w3.org/TR/xhtml1/DTD/xhtml1-strict.dtd">
<#else>
<!DOCTYPE html PUBLIC "-//W3C//DTD XHTML 1.0 Transitional//EN" "http://www.w3.org/TR/xhtml1/DTD/xhtml1-transitional.dtd">
</#if>
<html xmlns="http://www.w3.org/1999/xhtml" lang="${locale}" xml:lang="${locale}" data-bc-color-scheme="${bcpgColorScheme?html}">
<head>
   <title><@region id="head-title" scope="global" chromeless="true"/></title>
   <meta http-equiv="X-UA-Compatible" content="IE=Edge" />
   <#--  beCPG Mobile Fix -->
   <meta name="viewport" content="initial-scale=1.0" />
   <#--  No Robots -->
   <meta name="robots" content="noindex,nofollow">
   <meta charset="utf-8"/>
   
   <#-- This MUST be placed before the <@outputJavaScript> directive to ensure that the Alfresco namespace
        gets setup before any of the other Alfresco JavaScript dependencies try to make use of it. -->
   <@markup id="messages">
      <#-- Common i18n msg properties -->
      <@generateMessages type="text/javascript" src="${url.context}/noauth/messages.js" locale="${locale}"/>
   </@markup>
   <@markup id="dojoBootstrap">
      <@region scope="global" id="bootstrap" chromeless="true"/>
   </@>
   
   <#-- This is where the JavaScript and CSS dependencies will initially be added through the use of the 
        <@script> and <@link> directives. The JavaScript can be moved through the use 
        of the <@relocateJavaScript> directive (i.e. to move it to the end of the page). These directives 
        must be placed before directives that add dependencies to them otherwise those resources will
        be placed in the output of the ${head} variable (i.e. this applied to all usage of those directives
        in *.head.ftl files) -->
   <@outputJavaScript/>
   <@outputCSS/>
   
   <#-- Common Resources -->
   <@region id="head-resources" scope="global" chromeless="true"/>
   
   <#-- Template Resources (nested content from < @templateHeader > call) -->
   <#nested>
   
   <@markup id="resources">
   <#-- Additional template resources -->
   </@markup>

   <#-- Component Resources from .get.head.ftl files or from dependency directives processed before the
        <@outputJavaScript> and <@outputCSS> directives. -->
   ${head}

   <@markup id="ipadStylesheets">
   <#assign tabletCSS><@checksumResource src="${url.context}/res/css/tablet.css"/></#assign>
   <!-- Android & iPad CSS overrides -->
   <script type="text/javascript">
    //<![CDATA[
      if (navigator.userAgent.indexOf(" Android ") !== -1 || navigator.userAgent.indexOf("iPad;") !== -1 || navigator.userAgent.indexOf("iPhone;") !== -1 )
      {
         document.write("<link media='only screen and (max-device-width: 1024px)' rel='stylesheet' type='text/css' href='${tabletCSS}'/>");
         document.write("<link rel='stylesheet' type='text/css' href='${tabletCSS}'/>");
      }
      //]]>
   </script>
   </@markup>
</head>
</#macro>

<#--
   Template "templateBody" macro.
   Pulls in main template body.
-->
<#macro templateBody type="">
<#-- beCPG: icon set chosen in Admin Tools > Application, read from the site configuration like the theme,
     unless the site chose its own in Customize Site, read from the site dashboard page like the site theme.
     The default set (food) adds no class; see /res/css/beCPG-iconsets.css. "none" keeps the default product
     icons and only takes the characteristic icons out of the data lists (bcpg-no-list-icons, see beCPG.css) -->
<#assign bcpgIconSet=(sitedata.siteConfiguration.properties["iconSet"])!"" />
<#if (page.url.templateArgs.site)?has_content>
   <#assign bcpgSiteIconSet=(sitedata.getPage("site/" + page.url.templateArgs.site + "/dashboard").properties["iconSet"])!"" />
   <#if bcpgSiteIconSet?has_content><#assign bcpgIconSet=bcpgSiteIconSet /></#if>
</#if>
<body id="Share" class="${themeSkinClasses} alfresco-share ${type} claro<#if ["cereals", "aromas", "cosmetic"]?seq_contains(bcpgIconSet)> bcpg-iconset-${bcpgIconSet}<#elseif bcpgIconSet == "none"> bcpg-no-list-icons</#if>">
   <div class="sticky-wrapper">
      <div id="doc3">
<#-- Template-specific body markup -->
<#nested>
      </div>
      <div class="sticky-push"></div>
   </div>
</#macro>

<#--
   Template "templateFooter" macro.
   Pulls in template footer.
-->
<#macro templateFooter>
   <div class="sticky-footer">
<#-- Template-specific footer markup -->
<#nested>
   </div>
<#-- This function call MUST come after all other component includes. -->
   <div id="alfresco-yuiloader"></div>
   <#-- <@relocateJavaScript/> -->
   
   <script type="text/javascript">//<![CDATA[
Alfresco.util.YUILoaderHelper.loadComponents(true);
<#-- Security - ensure user has a currently authenticated Session when viewing a user auth page e.g. when Back button is used -->
<#if page?? && (page.authentication="user" || page.authentication="admin")>
Alfresco.util.Ajax.jsonGet({
   url: Alfresco.constants.URL_CONTEXT + "service/modules/authenticated?noCache=" + new Date().getTime() + "&a=${page.authentication?html}"
});
</#if>
   //]]></script>
</body>
</html>
</#macro>

<#--
   Template "templateHtmlEditorAssets" macro.
   @deprecated These files are now brought in for every page from the extendable components/resources.get.html webscript.
-->
<#macro templateHtmlEditorAssets></#macro>
