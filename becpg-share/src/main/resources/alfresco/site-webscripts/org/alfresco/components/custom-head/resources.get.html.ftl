
<@markup id="custom-alfrescoResources" target="alfrescoResources" action="after">
 	<@script type="text/javascript" src="${url.context}/res/js/beCPG.js" group="template-common"/>
    <@script type="text/javascript" src="${url.context}/res/js/beCPGUtils.js" group="template-common"/>
    <@inlineScript group="template-common">
      beCPG.constants = beCPG.constants || {};
      beCPG.constants.AI_AUTH_TOKEN = "${beCPGAuthTocken!''}";
      beCPG.constants.AI_ENABLED = ${isAIEnable?string};
      beCPG.constants.AI_LOCKED = ${isAILocked?string};
      beCPG.constants.REGULATORY_USER = ${isRegulatoryUser?string};
      beCPG.constants.CONTENT_LOCALE = <#if userContentLocale??>"${userContentLocale?js_string}"<#else>null</#if>;
   </@>
    <@script type="text/javascript" src="${url.context}/res/components/basket/basket-service.js"  group="template-common" />
    <@script type="text/javascript" src="${url.context}/res/components/preferences/local-preferences-service.js"  group="template-common" />
    <@script type="text/javascript" src="${url.context}/res/components/entity-suggestions/suggestion-service.js"  group="template-common" />
</@markup>



<@markup id="custom-css-alfrescoResources" target="resources" action="after">
    <#if !user.isGuest>
    <link rel="stylesheet" type="text/css" href="${url.context}/proxy/alfresco/becpg/entity/icons.css" />
    </#if>
    <@link rel="stylesheet" type="text/css" href="${url.context}/res/css/beCPG.css" group="template-common" />
    <@link rel="stylesheet" type="text/css" href="${url.context}/res/css/beCPG-iconsets.css" group="template-common" />
    <@link rel="stylesheet" type="text/css" href="${url.context}/res/components/entity-suggestions/entity-suggestions.css" group="template-common" />
	<#if user.capabilities["isbeCPGExternalUser"]?? && user.capabilities["isbeCPGExternalUser"] >
    	<@link rel="stylesheet" type="text/css" href="${url.context}/res/css/external.css" group="template-common" />
   	</#if>
    <#-- Ember Light review layer (#37314), also carried by the colour variants built on Ember Light -->
    <#if ["ember-light", "magoani-cosmechic", "cosmechic-violet"]?seq_contains(theme)>
    <@link rel="stylesheet" type="text/css" href="${url.context}/res/themes/ember-light/embre-review.css" group="template-common" />
    <@script type="text/javascript" src="${url.context}/res/themes/ember-light/embre-review.js" group="template-common"/>
    </#if>
</@markup>