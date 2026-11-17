<#include "/org/alfresco/components/form/controls/common/editorparams.inc.ftl" />

<#assign el=args.htmlid?html>
<#assign label=args.label!"">
<#assign guessedLabel="">
<#assign description="">
<#assign columnWidth="60">
<#if args.columnWidth??>
   <#assign columnWidth=args.columnWidth>
</#if>
<#assign readOnly=args.readonly??>
<#assign currentLocale=currentLocale!"">
<#assign editReference=args.allowCurrentLocale?? && !readOnly>
<#assign referenceField="">
<#list mlFields as mlField>
   <#if mlField.locale == currentLocale><#assign referenceField=mlField></#if>
   <#if mlField.label??><#assign guessedLabel=mlField.label></#if>
   <#if mlField.description??><#assign description=mlField.description></#if>
</#list>
<#if args.label??><#assign fieldLabel=label><#else><#assign fieldLabel=guessedLabel></#if>

<#macro flag country title="">
   <img class="icon16_11" title="${title?html}" src="${url.context}/res/components/images/flags/${country?lower_case}.png" alt="" />
</#macro>

<#macro languageEntry mlField isReference>
   <li class="ml-lang<#if isReference> ml-lang-ref</#if>" data-locale="${mlField.locale?html}" tabindex="0">
      <@flag mlField.country mlField.localeLabel />
      <span class="ml-lang-text">
         <span class="ml-lang-name">${mlField.localeLabel?html}</span>
         <span class="ml-lang-status"><#if isReference>${msg("reference")}</#if></span>
      </span>
      <#if !isReference && !readOnly><a href="#" class="ml-lang-remove" title="${msg("locale.remove")}">&#215;</a></#if>
   </li>
</#macro>

<div id="${el}-dialog" class="multilingual-form<#if readOnly> multilingual-form-readonly</#if>">
   <div id="${el}-dialogTitle" class="hd">
      <#if !readOnly>${msg("title")}<#elseif args.title??>${args.title?html}<#else>${msg("title.read")}</#if>
      <#if fieldLabel?has_content><span class="ml-subtitle">${fieldLabel?html}</span></#if>
   </div>
   <div class="bd">
      <form id="${el}-form" action="" method="post" class="form-container">
         <div class="ml-body">
            <div class="ml-langs">
               <ul id="${el}-lang-list" class="ml-lang-list">
                  <#if referenceField?has_content && !editReference>
                     <@languageEntry referenceField true />
                  </#if>
                  <#list mlFields?sort_by(["localeLabel"]) as mlField>
                     <#if mlField.locale != currentLocale || editReference || (readOnly && !referenceField?has_content)>
                        <@languageEntry mlField false />
                     </#if>
                  </#list>
               </ul>
               <#if !readOnly && !showAll>
                  <div class="ml-add">
                     <select id="${el}-locale-picker" name="-" title="${msg("locale.add")}">
                        <option value="-">+ ${msg("locale.add")}</option>
                        <#list langs?sort_by(["label"]) as language>
                           <#if currentLocale != language.key || args.allowCurrentLocale??>
                              <option value="${language.key?html}">${language.label?html}</option>
                           </#if>
                        </#list>
                     </select>
                  </div>
               </#if>
            </div>
            <div class="ml-editor">
               <#if referenceField?has_content && !editReference>
                  <div class="ml-reference" id="${el}-reference">
                     <div class="ml-reference-title"><@flag referenceField.country /> ${msg("reference.text")} &#183; ${referenceField.localeLabel?html}</div>
                     <div class="ml-reference-value" id="${el}-reference-value"><#if args.htmlEditor?? || readOnly>${stringUtils.stripUnsafeHTML(referenceField.value!"")}<#else>${(referenceField.value!"")?html}</#if></div>
                  </div>
               </#if>
               <div class="ml-panels" id="${el}-panels">
                  <#list mlFields?sort_by(["localeLabel"]) as mlField>
                     <#if mlField.locale != currentLocale || editReference || (readOnly && !referenceField?has_content)>
                        <#assign mlFieldHtmlId = "${el}-${mlField.locale}">
                        <div class="ml-panel form-field" data-locale="${mlField.locale?html}" style="display:none">
                           <div class="ml-panel-head">
                              <label for="${mlFieldHtmlId}"><@flag mlField.country /> ${mlField.localeLabel?html}</label>
                              <#if !readOnly>
                                 <button type="button" class="ml-translate" data-locale="${mlField.locale?html}" title="${msg("translate.suggest")}">${msg("translate.from.reference")}</button>
                              </#if>
                           </div>
                           <#if readOnly>
                              <div class="ml-readonly-value" title="${(mlField.description!"")?html}" name="${mlField.locale?html}" id="${mlFieldHtmlId}">${stringUtils.stripUnsafeHTML(mlField.value!"")}</div>
                           <#elseif !args.htmlEditor??>
                              <#if args.textarea??>
                                 <textarea rows="5" cols="${columnWidth?html}" title="${(mlField.description!"")?html}" tabindex="0"
                                     name="${mlField.locale?html}" id="${mlFieldHtmlId}"
                                     <#if args.maxLength??> maxLength="${args.maxLength?html}" </#if>
                                     >${(mlField.value!"")?html}</textarea>
                              <#else>
                                 <input type="text" title="${(mlField.description!"")?html}" tabindex="0"
                                     name="${mlField.locale?html}" id="${mlFieldHtmlId}" value="${(mlField.value!"")?html}"
                                     <#if args.maxLength??> maxLength="${args.maxLength?html}" </#if>
                                     ></input>
                              </#if>
                           <#else>
                              <script type="text/javascript">//<![CDATA[
                              (function() {
                                 if (this.editors === undefined) {
                                    this.editors = {};
                                 }
                                 var editor = new Alfresco.RichTextControl("${mlFieldHtmlId}").setOptions(
                                 {
                                    currentValue: "${mlField.value?js_string}",
                                    <@editorParameters mlField />
                                 }).setMessages(${messages});
                                 this.editors["${mlFieldHtmlId}"] = editor;
                              })();
                              //]]></script>
                              <textarea rows="5" columns="${columnWidth?html}" title="${(mlField.description!"")?html}" tabindex="0"
                                  id="${mlFieldHtmlId}" name="${mlField.locale?html}"
                                  <#if args.maxLength??> maxLength="${args.maxLength?html}" </#if>
                                  >${(mlField.value!"")?html}</textarea>
                           </#if>
                        </div>
                     </#if>
                  </#list>
                  <div id="${el}-added-locale-container"></div>
               </div>
               <div class="ml-empty" id="${el}-empty" style="display:none"><#if readOnly>${msg("empty.read")}<#else>${msg("empty")}</#if></div>
            </div>
         </div>
         <div class="bdft">
            <span class="ml-count" id="${el}-count"></span>
            <#if !args.hideCancel??><input type="button" id="${el}-cancel" value="${msg("button.cancel")}" tabindex="0" /></#if>
            <input type="button" id="${el}-ok" value="${msg("button.ok")}" tabindex="0" />
         </div>
      </form>
   </div>
</div>
<script type="text/javascript">//<![CDATA[
(function() {
   var Dom = YAHOO.util.Dom, Event = YAHOO.util.Event, Selector = YAHOO.util.Selector;

   var EL = "${el}", FLAGS_URL = "${url.context}/res/components/images/flags/", READ_ONLY = ${readOnly?string};
   var MSG_TRANSLATED = "${msg("status.translated")?js_string}", MSG_TODO = "${msg("status.todo")?js_string}",
       MSG_COUNT = "${msg("count")?js_string}", MSG_REMOVE = "${msg("locale.remove")?js_string}",
       MSG_TRANSLATE = "${msg("translate.from.reference")?js_string}", MSG_SUGGEST = "${msg("translate.suggest")?js_string}";

   var richEditors = function() {
      if (window.editors === undefined) {
         window.editors = {};
      }
      return window.editors;
   };

   var fieldOf = function(locale) {
      return document.getElementById(EL + "-" + locale);
   };

   var byLocale = function(className, locale) {
      var nodes = Selector.query("." + className, EL + "-form");
      for (var i = 0; i < nodes.length; i++) {
         if (nodes[i].getAttribute("data-locale") === locale) {
            return nodes[i];
         }
      }
      return null;
   };

   var valueOf = function(locale) {
      var field = fieldOf(locale), editor = richEditors()[EL + "-" + locale];
      if (editor && editor.editor && editor.editor.getContent) {
         try {
            return editor.editor.getContent() || "";
         } catch (e) {
            return field ? field.value || "" : "";
         }
      }
      if (!field) {
         return "";
      }
      return field.value !== undefined ? field.value : field.innerHTML;
   };

   var setValue = function(locale, value) {
      var field = fieldOf(locale), editor = richEditors()[EL + "-" + locale];
      if (editor && editor.editor && editor.editor.setContent) {
         editor.editor.setContent(value);
      }
      if (field) {
         field.value = value;
      }
   };

   var isBlank = function(value) {
      return String(value).replace(/<[^>]*>/g, "").replace(/&nbsp;/g, " ").replace(/\s+/g, "") === "";
   };

   var refreshStatus = function() {
      var entries = Selector.query(".ml-lang", EL + "-form"), filled = 0, total = 0;
      for (var i = 0; i < entries.length; i++) {
         var entry = entries[i], status = Selector.query(".ml-lang-status", entry, true);
         if (Dom.hasClass(entry, "ml-lang-removed")) {
            continue;
         }
         total++;
         if (Dom.hasClass(entry, "ml-lang-ref")) {
            filled++;
            continue;
         }
         var translated = !isBlank(valueOf(entry.getAttribute("data-locale")));
         if (translated) {
            filled++;
         }
         Dom.removeClass(entry, translated ? "ml-lang-todo" : "ml-lang-done");
         Dom.addClass(entry, translated ? "ml-lang-done" : "ml-lang-todo");
         status.innerHTML = translated ? MSG_TRANSLATED : MSG_TODO;
      }
      var count = document.getElementById(EL + "-count");
      if (count) {
         count.innerHTML = MSG_COUNT.replace("{0}", filled).replace("{1}", total);
      }
   };

   var select = function(locale) {
      var entries = Selector.query(".ml-lang", EL + "-form"), panels = Selector.query(".ml-panel", EL + "-form"), i, found = false;
      for (i = 0; i < entries.length; i++) {
         var selected = entries[i].getAttribute("data-locale") === locale;
         Dom[selected ? "addClass" : "removeClass"](entries[i], "ml-lang-selected");
      }
      for (i = 0; i < panels.length; i++) {
         var visible = panels[i].getAttribute("data-locale") === locale;
         panels[i].style.display = visible ? "" : "none";
         found = found || visible;
      }
      Dom.setStyle(EL + "-empty", "display", found ? "none" : "");
   };

   var selectFirst = function() {
      var entries = Selector.query(".ml-lang", EL + "-form");
      for (var i = 0; i < entries.length; i++) {
         if (!Dom.hasClass(entries[i], "ml-lang-ref") && !Dom.hasClass(entries[i], "ml-lang-removed")) {
            select(entries[i].getAttribute("data-locale"));
            return;
         }
      }
      select(null);
   };

   var remove = function(locale) {
      var entry = byLocale("ml-lang", locale);
      setValue(locale, "");
      Dom.addClass(entry, "ml-lang-removed");
      selectFirst();
      refreshStatus();
   };

   var suggestTranslate = function(locale) {
      Alfresco.util.Ajax.request({
         method : Alfresco.util.Ajax.GET,
         url : Alfresco.constants.PROXY_URI + "becpg/form/multilingual/field/${field?js_string}?suggest=true&nodeRef=${nodeRef?js_string}&target=" + encodeURIComponent(locale),
         successCallback : {
            fn : function(resp) {
               if (resp.json && resp.json.translatedText) {
                  setValue(locale, resp.json.translatedText);
                  refreshStatus();
               }
            },
            scope : this
         }
      });
   };

   var countryOf = function(locale) {
      return (locale.indexOf("_") > 0 ? locale.split("_")[1] : locale).toLowerCase();
   };

   var createPanel = function(locale, localeLabel) {
      var fieldId = EL + "-" + locale, flag = "<img class=\"icon16_11\" src=\"" + FLAGS_URL + countryOf(locale) + ".png\" alt=\"\"/>";
      var entry = document.createElement("li");
      entry.className = "ml-lang ml-lang-todo";
      entry.setAttribute("data-locale", locale);
      entry.setAttribute("tabindex", "0");
      entry.innerHTML = flag + "<span class=\"ml-lang-text\"><span class=\"ml-lang-name\">" + Alfresco.util.encodeHTML(localeLabel)
            + "</span><span class=\"ml-lang-status\"></span></span><a href=\"#\" class=\"ml-lang-remove\" title=\"" + MSG_REMOVE + "\">&#215;</a>";
      document.getElementById(EL + "-lang-list").appendChild(entry);

      var html = "<div class=\"ml-panel-head\"><label for=\"" + fieldId + "\">" + flag + " " + Alfresco.util.encodeHTML(localeLabel) + "</label>"
            + "<button type=\"button\" class=\"ml-translate\" data-locale=\"" + locale + "\" title=\"" + MSG_SUGGEST + "\">" + MSG_TRANSLATE + "</button></div>";
      <#if args.textarea??>
         <#if args.htmlEditor??>
         <#assign addedField = {"control": {"params": {"editorAppearance": "custom", "branding": false, "editorWidth": "'100%'", "editorParameters": defaultEditorParameters + ", directionality: beCPG.util.getTextDirection(locale)" }}}>
      richEditors()[fieldId] = new Alfresco.RichTextControl(fieldId).setOptions(
      {
         currentValue: "",
         <@editorParameters addedField />
      }).setMessages(${messages});
         </#if>
      html += "<textarea rows=\"5\" cols=\"${columnWidth?html?js_string}\" title=\"${description?html?js_string}\" tabindex=\"0\" name=\"" + locale + "\" id=\"" + fieldId + "\"" <#if args.maxLength??>+ " maxLength=\"${args.maxLength?html?js_string}\""</#if> + "></textarea>";
      <#else>
      html += "<input type=\"text\" title=\"${description?html?js_string}\" tabindex=\"0\" name=\"" + locale + "\" id=\"" + fieldId + "\"" <#if args.maxLength??>+ " maxLength=\"${args.maxLength?html?js_string}\""</#if> + "></input>";
      </#if>
      var panel = document.createElement("div");
      panel.className = "ml-panel form-field";
      panel.setAttribute("data-locale", locale);
      panel.innerHTML = html;
      document.getElementById(EL + "-added-locale-container").appendChild(panel);
      beCPG.util.applyTextDirection(document.getElementById(fieldId), locale);
   };

   var addLocale = function() {
      var picker = document.getElementById(EL + "-locale-picker"), option = picker.options[picker.selectedIndex], locale = option.value;
      picker.selectedIndex = 0;
      if (locale === "-") {
         return;
      }
      var entry = byLocale("ml-lang", locale);
      if (entry) {
         Dom.removeClass(entry, "ml-lang-removed");
      } else {
         createPanel(locale, option.text);
      }
      select(locale);
      refreshStatus();
   };

   var onClick = function(event) {
      var target = Event.getTarget(event), entry = Dom.hasClass(target, "ml-lang") ? target : Dom.getAncestorByClassName(target, "ml-lang");
      if (Dom.hasClass(target, "ml-lang-remove")) {
         Event.stopEvent(event);
         remove(entry.getAttribute("data-locale"));
      } else if (Dom.hasClass(target, "ml-translate")) {
         Event.stopEvent(event);
         suggestTranslate(target.getAttribute("data-locale"));
      } else if (entry && !Dom.hasClass(entry, "ml-lang-ref")) {
         select(entry.getAttribute("data-locale"));
      }
   };

   // The dialog runs these scripts before it inserts the markup, hence the wait for the form
   Event.onContentReady(EL + "-form", function() {
      var form = document.getElementById(EL + "-form");
      var localeFields = Selector.query(".ml-panel [name]", form);
      for (var i = 0; i < localeFields.length; i++) {
         beCPG.util.applyTextDirection(localeFields[i], localeFields[i].getAttribute("name"));
      }
      Event.on(form, "click", onClick);
      Event.on(form, "keyup", refreshStatus);
      Event.on(EL + "-locale-picker", "change", addLocale);
      selectFirst();
      refreshStatus();
      if (!READ_ONLY) {
         // Rich text editors live in an iframe whose key strokes never reach the form
         var timer = YAHOO.lang.later(1500, this, function() {
            if (document.getElementById(EL + "-form")) {
               refreshStatus();
            } else {
               timer.cancel();
            }
         }, null, true);
      }
   });
})();
//]]></script>
