/*******************************************************************************
 *  Copyright (C) 2010-2026 beCPG. 
 *   
 *  This file is part of beCPG 
 *   
 *  beCPG is free software: you can redistribute it and/or modify 
 *  it under the terms of the GNU Lesser General Public License as published by 
 *  the Free Software Foundation, either version 3 of the License, or 
 *  (at your option) any later version. 
 *   
 *  beCPG is distributed in the hope that it will be useful, 
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of 
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the 
 *  GNU Lesser General Public License for more details. 
 *   
 *  You should have received a copy of the GNU Lesser General Public License along with beCPG.
 *   If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
/**
 * 
 * @namespace  beCPG.util
 */
(function() {

    var lockCount = 0;


    /**
     * Alfresco Slingshot aliases
     */
    var $siteURL = Alfresco.util.siteURL, $html = Alfresco.util.encodeHTML, $links = Alfresco.util.activateLinks;

    beCPG.util.incLockCount = function() {
        return ++lockCount;
    };

    beCPG.util.lockCount = function() {
        return lockCount;
    };

    /**
     * Browser storage key prefix of the Excel mode of the data grids, followed by the user name
     */
    var EXCEL_MODE_STORAGE_PREFIX = "fr.becpg.entityDataGrid.excelMode.", EXCEL_MODE_ON = "true", EXCEL_MODE_OFF = "false";

    var getExcelModeStorageKey = function() {
        return EXCEL_MODE_STORAGE_PREFIX + Alfresco.constants.USERNAME;
    };

    /**
     * Tells whether the user switched the data grids to Excel mode. The choice is plain
     * interface state: it stays in the browser, per user.
     *
     * @return {boolean} true when the Excel mode is on, false when it is off or cannot be read
     */
    beCPG.util.isExcelModeStored = function() {
        try {
            return window.localStorage.getItem(getExcelModeStorageKey()) === EXCEL_MODE_ON;
        } catch (e) {
            return false;
        }
    };

    /**
     * Remembers the Excel mode of the data grids for the user, in the browser.
     *
     * @param enabled {boolean} true to switch the Excel mode on
     */
    beCPG.util.storeExcelMode = function(enabled) {
        try {
            window.localStorage.setItem(getExcelModeStorageKey(), enabled ? EXCEL_MODE_ON : EXCEL_MODE_OFF);
        } catch (e) {
            Alfresco.logger.warn("Excel mode cannot be stored in this browser");
        }
    };

    /**
     * Builds the doclib thumbnail URL of a node. The thumbnail web script lets the browser cache
     * the image only when the URL carries lastModified, so pass the node modification date whenever
     * the caller has it.
     *
     * @param pNodeRef {string} node reference
     * @param lastModified {string|number} modification date or time of the node, optional
     * @return {string} the thumbnail URL
     */
    beCPG.util.thumbnailURL = function(pNodeRef, lastModified) {
        return Alfresco.constants.PROXY_URI + "api/node/" + new Alfresco.util.NodeRef(pNodeRef).uri
            + "/content/thumbnails/doclib?c=queue&ph=true"
            + (lastModified ? "&lastModified=" + encodeURIComponent(lastModified) : "");
    };


    beCPG.util.entityURL = function(siteId, pNodeRef, type, context, list) {

        var nodeRef = new Alfresco.util.NodeRef(pNodeRef);

        var redirect = "entity-data-lists?nodeRef=" + nodeRef.toString();

        if (type == "document" || type == "folder") {
            redirect = type + "-details?nodeRef=" + nodeRef.toString();
        }

        if (list == "wizard") {
            redirect = "wizard?nodeRef=" + nodeRef.toString() + "&id=supplier-" + type.replace("bcpg:", "");
        }


        if (context && context != null) {
            redirect = "context/" + context + "/" + redirect;
        }

        redirect = $siteURL(redirect,
            {
                site: siteId
            });

        if (list != "wizard") {
            if (list && list != null) {
                redirect += "&list=" + list;
            } else {

                if (type == "bcpg:finishedProduct" || type == "bcpg:semiFinishedProduct") {
                    redirect += "&list=compoList";
                }
                else if (type == "bcpg:packagingKit") {
                    redirect += "&list=packagingList";
                }
                else if (type == "pjt:project") {
                    redirect += "&list=taskList";
                } else if (!(type == "document" || type == "folder")) {
                    redirect += "&list=View-properties";
                }
            }
        }


        return redirect;

    };



    beCPG.util.entityDocumentsURL = function(siteId, path, name, isFullPath) {
        var url = null;
        if (path != null) {
            if (Alfresco.constants.PAGECONTEXT == "mine") {
                url = "/myfiles";
            }
            else if (Alfresco.constants.PAGECONTEXT == "shared") {
                url = "/sharedfiles";
            }
            else {
                url = Alfresco.util.isValueSet(siteId) ? "/documentlibrary" : "/repository";
            }

            if (isFullPath && Alfresco.constants.PAGECONTEXT != "mine") {
                url += '?path=' + encodeURIComponent(path + '/' + name);
            }
            else {
                if (url.indexOf("repository") > 0 || url.indexOf("sharedfiles") > 0) {
                    url += '?path=' + encodeURIComponent('/' + path.split('/').slice(2).join('/') + '/' + name);
                } else if (url.indexOf("myfiles") > 0) {
                    url += '?path=' + encodeURIComponent('/' + path.split('/').slice(4).join('/') + '/' + name);
                }
                else {
                    url += '?path=' + encodeURIComponent('/' + path + '/' + name);
                }

            }

            if (url !== null) {
                url = $siteURL(url,
                    {
                        site: siteId
                    });
            }
        }
        return url;

    };

    beCPG.util.sigFigs = function sigFigs(n, sig) {
        if (n && n != 0) {
            var fact = 1;
            if (n < 0) {
                n = Math.abs(n);
                fact = -1;
            }

            if (n >= Math.pow(10, sig)) {
                return fact * Math.round(n);
            } else {
                var mult = Math.pow(10,
                    sig - Math.floor(Math.log(n) / Math.LN10) - 1);
                return fact * (Math.round(n * mult) / mult);
            }
        }
        else {
            return n;
        }
    };

    beCPG.util.getJSLocale = function getJSLocale() {
        return Alfresco.constants.JS_LOCALE.replace("_", "-");
    };

    var DECIMAL_POINT = ".", DECIMAL_COMMA = ",";

    /**
     * Returns the decimal separator of the interface locale. Only the comma and the point are
     * supported: a locale writing its numbers with other digits keeps the point.
     *
     * @return {String} "," or "."
     */
    beCPG.util.getDecimalSeparator = function getDecimalSeparator() {
        return (1.5).toLocaleString(beCPG.util.getJSLocale()).indexOf(DECIMAL_COMMA) >= 0 ? DECIMAL_COMMA : DECIMAL_POINT;
    };

    /**
     * Writes a decimal number held with a point ("0.09", as the repository sends it) with the
     * decimal separator of the interface locale ("0,09" in French). Any other text is returned unchanged.
     *
     * @param value {String|Number} the value to display
     * @return {String} the value written with the locale separator
     */
    beCPG.util.localizeDecimal = function localizeDecimal(value) {
        var text = value != null ? String(value) : "";
        if (/^[-+]?\d*\.\d+(e[-+]?\d+)?$/i.test(text)) {
            return text.replace(DECIMAL_POINT, beCPG.util.getDecimalSeparator());
        }
        return text;
    };

    /**
     * Turns a decimal number typed with a comma or a point, and possibly grouped with spaces
     * ("1 234,5"), into the point notation the repository expects ("1234.5"), whatever the locale.
     * Any text that is not such a number is returned unchanged, so that validation still rejects it.
     *
     * @param value {String} the typed value
     * @return {String} the value with a point as decimal separator
     */
    beCPG.util.normalizeDecimal = function normalizeDecimal(value) {
        var text = value != null ? String(value) : "",
            compact = text.replace(/[\s  ]/g, "");
        if (/^[-+]?\d*[.,]?\d+(e[-+]?\d+)?$/i.test(compact) || /^[-+]?\d+[.,]$/.test(compact)) {
            return compact.replace(DECIMAL_COMMA, DECIMAL_POINT);
        }
        return text;
    };

    /**
     * Returns the locale that names the country of the displayed data: the content language of the
     * user when it carries a country (eg. "fr_CA"), the language of the interface otherwise, so
     * that a country-less content language ("en") does not hide the country of an "en_US" interface.
     */
    beCPG.util.getContentLocale = function getContentLocale() {
        var contentLocale = beCPG.constants ? beCPG.constants.CONTENT_LOCALE : null;
        if (contentLocale && contentLocale.indexOf("_") > 0) {
            return contentLocale;
        }
        return Alfresco.constants.JS_LOCALE;
    };

    /**
     * Languages written from right to left. "iw" is the legacy Java code of Hebrew.
     */
    var RIGHT_TO_LEFT_LANGUAGES = ["ar", "he", "iw", "fa", "ur", "ps", "yi", "dv", "ckb", "sd", "ug"];

    /**
     * Returns the writing direction of a locale, for the dir attribute of the element that shows a
     * value in that language: "rtl" for Arabic, Hebrew, Persian..., whatever the country ("ar_AE"),
     * "ltr" otherwise.
     *
     * @param locale {String} a locale such as "ar", "ar_AE" or "he-IL"
     * @return {String} "rtl" or "ltr"
     */
    beCPG.util.getTextDirection = function getTextDirection(locale) {
        if (locale) {
            var language = String(locale).toLowerCase().split(/[_-]/)[0];
            for (var i = 0; i < RIGHT_TO_LEFT_LANGUAGES.length; i++) {
                if (RIGHT_TO_LEFT_LANGUAGES[i] == language) {
                    return "rtl";
                }
            }
        }
        return "ltr";
    };

    /**
     * Marks an element that shows a value in a right-to-left language with dir="rtl", so that the
     * browser aligns it to the right and places punctuation and figures accordingly. Elements in
     * other languages are left untouched.
     *
     * @param element {HTMLElement} the element showing the value
     * @param locale {String} the locale of the value
     */
    beCPG.util.applyTextDirection = function applyTextDirection(element, locale) {
        if (element && beCPG.util.getTextDirection(locale) == "rtl") {
            element.setAttribute("dir", "rtl");
        }
    };

    /**
     * Returns the writing direction of the data the repository renders in the content language of
     * the user, which is the language of the interface when the profile sets none.
     *
     * @return {String} "rtl" or "ltr"
     */
    beCPG.util.getContentTextDirection = function getContentTextDirection() {
        var contentLocale = beCPG.constants ? beCPG.constants.CONTENT_LOCALE : null;
        return beCPG.util.getTextDirection(contentLocale || Alfresco.constants.JS_LOCALE);
    };

    beCPG.util.exp = function exp(val) {
        if (val == 0) {
            return "0";
        } else if (Math.abs(val) < 0.000001) {
            return beCPG.util.sigFigs(val * 1000000, 3).toLocaleString(beCPG.util.getJSLocale()) + "×10<sup>-6</sup>";
        } else if (Math.abs(val) < 0.01) {
            return beCPG.util.sigFigs(val * 1000, 3).toLocaleString(beCPG.util.getJSLocale()) + "×10<sup>-3</sup>";
        } else if (Math.abs(val) >= 1000000) {
            return beCPG.util.sigFigs(val / 1000000, 3).toLocaleString(beCPG.util.getJSLocale()) + "×10<sup>6</sup>";
        }
        return beCPG.util.sigFigs(val, 3).toLocaleString(beCPG.util.getJSLocale());
    };


    beCPG.util.formatNumber = function formatNumber(format, value) {
        if (isNaN(value)) {
            return value != null ? value : "";
        } else {
            return '<span title=' + value + '>' + (new Intl.NumberFormat(beCPG.util.getJSLocale(), format).format(value)) + '</span>';
        }
    };


    beCPG.util.convertUnit = function convertUnit(val, fromUnit, toUnit) {
        // by Default toUnit is kg or m or L or perc
        if (val != null && val !== "") {
            if (typeof val === "string") {
                val = val.replace(/\s/g, "").replace(",", ".");
            }

            val = Number(val);
            if (isNaN(val) || val === 0) {
                return val;
            }

            switch (fromUnit) {
                case "mo":
                    val = val * 30;
                    break;
                case "y":
                    val = val * 365;
                    break;
                case "ppm":
                    val = val / 10000;
                    break;
                case "pp":
                    val = val / 10;
                    break;
                case "g":
                case "milli":
                case "mL":
                case "mm":
                    val = val / 1000;
                    break;
                case "micro_m":
                    val = val / 1000000;
                    break;
                case "cL":
                case "cm":
                    val = val / 100;
                    break;
                case "gal":
                    val = val / 0.264172;
                    break;
                case "fl_oz":
                    val = val / 33.814;
                    break;
                case "cp":
                    val = val / 4.16667;
                    break;
                case "mg":
                case "micro":
                    val = val / 1000000;
                    break;
                case "micro_g":
                    val = val / 1000000000;
                    break;
                case "mega":
                    val = val * 1000000;
                    break;
                case "oz":
                    val = val / 35.27396195;
                    break;
                case "lb":
                    val = val / 2.204622622;
                    break;
                case "ft":
                    val = val / 3.28084;
                    break;
                case "in":
                    val = val / 39.37008;
                    break;
                case "mil":
                    val = val / 39370.079;
                    break;
                default:
                    break;
            }
            if (toUnit == "mm" || toUnit == "cm" || toUnit == "m" || toUnit == "micro_m" || toUnit == "g" || toUnit == "mL") {
                val = val * 1000;
            }

            val = Math.round(val * 1e12) / 1e12;
        }
        return val;
    };



    beCPG.util.createTextTooltip = function(msg, size) {
        var text = msg;
        if (text != null && (text.length > size || text.split(/\r\n|\r|\n/).length > (size / 25))) {
            var length = 0;
            for (var i = 0; i < text.length; ++i) {
                if (text[i] == '\n') {
                    length = length + 25;
                } else if (text[i] == '\r') {
                    length = length + 4;
                }
                length++;

                if (length > size) {
                    text = text.substring(0, i - 1).trim() + "...";
                    break;
                }
            }
            return '<div class="dt-tooltip">' + $links($html(text)) + '<span class="dt-tooltip-content">' + $links($html(msg)) + '</span></div>';
        }
        return $links($html(msg));
    }


    beCPG.util.encodeAttr = function(text, justified) {
        if (text === null || typeof text == "undefined") {
            return "";
        }

        var indent = justified === true ? "" : "&nbsp;&nbsp;&nbsp;";

        if (YAHOO.env.ua.ie > 0) {
            text = "" + text;
            return text.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/\n/g, "&#10;" + indent).replace(/"/g, "&quot;");
        }
        var me = arguments.callee;
        me.text.data = text;
        return me.div.innerHTML.replace(/\n/g, "&#10;" + indent).replace(/"/g, "&quot;");
    };
    beCPG.util.encodeAttr.div = document.createElement("div");
    beCPG.util.encodeAttr.text = document.createTextNode("");
    beCPG.util.encodeAttr.div.appendChild(beCPG.util.encodeAttr.text);


    beCPG.util.isEntity = function(record) {
        if (record && record.jsNode && beCPG.util.contains(record.jsNode.aspects, "bcpg:entityListsAspect")) {
            return true;
        }

        if (record && record.aspects !== null && beCPG.util.contains(record.aspects, "bcpg:entityListsAspect")) {
            return true;
        }
        return false;

    };

    beCPG.util.postActivity = function(siteId, activityType, title, page, data, callback) {
        // Mandatory parameter check
        if (!YAHOO.lang.isString(siteId) || siteId.length === 0 || !YAHOO.lang.isString(activityType) || activityType.length === 0 || !YAHOO.lang
            .isString(title) || title.length === 0 || !YAHOO.lang.isObject(data) === null || !(YAHOO.lang
                .isString(data.nodeRef) || YAHOO.lang.isString(data.parentNodeRef))) {
            return;
        }

        var config =
        {
            method: "POST",
            url: Alfresco.constants.PROXY_URI + "slingshot/activity/create",
            successCallback:
            {
                fn: callback,
                scope: this
            },
            failureCallback:
            {
                fn: callback,
                scope: this
            },
            dataObj: YAHOO.lang.merge(
                {
                    site: siteId,
                    type: activityType,
                    title: title,
                    page: page
                }, data)
        };

        Alfresco.util.Ajax.jsonRequest(config);

    };


    beCPG.util.updateMultiCheckboxesValue = function(checkboxesName, hiddenField, signalChange) {
        var listElement = document.getElementsByName(checkboxesName);

        if (listElement !== null) {
            var values = new Array();
            for (var k = 0; k < listElement.length; k++) {
                if (listElement[k].checked) {
                    values.push(listElement[k].value);
                }
            }

            YUIDom.get(hiddenField).value = values.join(",");

            if (signalChange) {
                YAHOO.Bubbling.fire("mandatoryControlValueUpdated", this);
            }
        }
    };

    beCPG.util.getRegulatoryCountryKey = function(loc) {
        var language = loc.split("_")[0];
        var country = loc.split("_").length > 1 ? loc.split("_")[1] : language.toUpperCase();
        if (country === "US" || country === "CA" || country === "AU" || country === "ID" || country === "HK" || country === "MY"
            || country === "IL" || country === "IN" || country === "KR"
            || country === "MA" || country === "MX" || country === "DZ"
            || country === "TR" || country === "SG" || country === "TH"
            || country === "PK" || country === "ZA" || country === "TN"
            || country === "EG" || country === "CL" || country === "UY"
            || country === "BR" || country === "TT" || country === "DO"
            || country === "PE" || country === "EC") {
            return country;
        } else if (language === "zh") {
            return "CN";
        } else if (language === "ru") {
            return "RU";
        } else if (country === "NZ") {
            return "AU";
        } else if (country === "PR") {
            return "US";
        } else if (country === "PY") {
            return "BR";
        } else if (country === "GT" || country === "PA" || country === "SV"
            || country === "HN" || country === "NI" || country === "CR") {
            return "CTA";
        } else if (country === "AE" || country === "BH" || country === "SA"
            || country === "QA" || country === "OM" || country === "KW") {
            return "GSO";
        } else if (country === "KE" || country === "NG" || country === "GH"
            || country === "CI" || country === "UG" || country === "MZ"
            || country === "MW" || country === "TZ" || country === "ZM"
            || country === "ZW" || country === "KH" || country === "MM"
            || country === "JO" || country === "IQ" || country === "PS"
            || country === "LB" || country === "SY" || country === "LK") {
            return "CODEX";
        } else if (country === "CO") {
            return "CO";
        }

        return "EU";
    };

    beCPG.util.renderHttpLink = function(fieldValue) {
        if (fieldValue) {
            var regex = /"([^"]+)":(https?:\/\/[^\s]+)|(?:https?:\/\/[^\s]+)/g;
            var match = regex.exec(fieldValue);
            if (match) {
                var anchorText = "";
                var href = "";

                if (match[1] && match[2]) {
                    anchorText = match[1];
                    href = match[2];
                } else {
                    anchorText = match[0];
                    href = match[0];
                }
                var a = document.createElement('a');
                a.textContent = anchorText;
                a.href = href;
                a.target = "_blank";
                a.rel = "noopener noreferrer";
                return a.outerHTML;
            }
        }
        return fieldValue;
    };

    Alfresco.util.getFileIcon.types =
    {
        "{http://www.alfresco.org/model/content/1.0}cmobject": "file",
        "cm:cmobject": "file",
        "{http://www.alfresco.org/model/content/1.0}content": "file",
        "cm:content": "file",
        "{http://www.alfresco.org/model/content/1.0}thumbnail": "file",
        "cm:thumbnail": "file",
        "{http://www.alfresco.org/model/content/1.0}folder": "folder",
        "cm:folder": "folder",
        "{http://www.alfresco.org/model/content/1.0}category": "category",
        "cm:category": "category",
        "{http://www.alfresco.org/model/content/1.0}person": "user",
        "cm:person": "user",
        "{http://www.alfresco.org/model/content/1.0}authorityContainer": "group",
        "cm:authorityContainer": "group",
        "tag": "tag",
        "{http://www.alfresco.org/model/site/1.0}sites": "site",
        "st:sites": "site",
        "{http://www.alfresco.org/model/site/1.0}site": "site",
        "st:site": "site",
        "{http://www.alfresco.org/model/transfer/1.0}transferGroup": "server-group",
        "trx:transferGroup": "server-group",
        "{http://www.alfresco.org/model/transfer/1.0}transferTarget": "server",
        "trx:transferTarget": "server",
        "{http://www.bcpg.fr/model/security/1.0}aclGroup": "aclGroup",
        "sec:aclGroup": "aclGroup",
        "{http://www.bcpg.fr/model/becpg/1.0}cost": "cost",
        "bcpg:cost": "cost",
        "{http://www.bcpg.fr/model/becpg/1.0}microbio": "microbio",
        "bcpg:microbio": "microbio",
        "{http://www.bcpg.fr/model/becpg/1.0}physicoChem": "physicoChem",
        "bcpg:physicoChem": "physicoChem",
        "{http://www.bcpg.fr/model/becpg/1.0}allergen": "allergen",
        "bcpg:allergen": "allergen",
        "{http://www.bcpg.fr/model/becpg/1.0}organo": "organo",
        "bcpg:organo": "organo",
        "{http://www.bcpg.fr/model/becpg/1.0}ing": "ing",
        "bcpg:ing": "ing",
        "{http://www.bcpg.fr/model/becpg/1.0}nut": "nut",
        "bcpg:nut": "nut",
        "{http://www.bcpg.fr/model/becpg/1.0}scoreDefinition": "scoreDefinition",
        "bcpg:scoreDefinition": "scoreDefinition",
        "{http://www.bcpg.fr/model/becpg/1.0}geoOrigin": "geoOrigin",
        "bcpg:geoOrigin": "geoOrigin",
        "{http://www.bcpg.fr/model/becpg/1.0}bioOrigin": "bioOrigin",
        "bcpg:bioOrigin": "bioOrigin",
        "{http://www.bcpg.fr/model/becpg/1.0}client": "client",
        "bcpg:client": "client",
        "{http://www.bcpg.fr/model/becpg/1.0}supplier": "supplier",
        "bcpg:supplier": "supplier",
        "{http://www.bcpg.fr/model/becpg/1.0}product": "product",
        "bcpg:product": "product",
        "{http://www.bcpg.fr/model/quality/1.0}controlPlan": "controlPlan",
        "qa:controlPlan": "controlPlan",
        "{http://www.bcpg.fr/model/quality/1.0}nc": "nc",
        "qa:nc": "nc",
        "{http://www.bcpg.fr/model/quality/1.0}controlPoint": "controlPoint",
        "qa:controlPoint": "controlPoint",
        "{http://www.bcpg.fr/model/quality/1.0}qualityControl": "qualityControl",
        "qa:qualityControl": "qualityControl",
        "{http://www.bcpg.fr/model/quality/1.0}workItemAnalysis": "workItemAnalysis",
        "qa:workItemAnalysis": "workItemAnalysis",
        "{http://www.bcpg.fr/model/becpg/1.0}systemEntity": "systemEntity",
        "bcpg:systemEntity": "systemEntity",
        "{http://www.bcpg.fr/model/becpg/1.0}finishedProduct": "finishedProduct",
        "bcpg:finishedProduct": "finishedProduct",
        "{http://www.bcpg.fr/model/becpg/1.0}semiFinishedProduct": "semiFinishedProduct",
        "bcpg:semiFinishedProduct": "semiFinishedProduct",
        "{http://www.bcpg.fr/model/becpg/1.0}rawMaterial": "rawMaterial",
        "bcpg:rawMaterial": "rawMaterial",
        "{http://www.bcpg.fr/model/becpg/1.0}localSemiFinishedProduct": "localSemiFinishedProduct",
        "bcpg:localSemiFinishedProduct": "localSemiFinishedProduct",
        "{http://www.bcpg.fr/model/becpg/1.0}packagingKit": "packagingKit",
        "bcpg:packagingKit": "packagingKit",
        "{http://www.bcpg.fr/model/becpg/1.0}packagingMaterial": "packagingMaterial",
        "bcpg:packagingMaterial": "packagingMaterial",
        "{http://www.bcpg.fr/model/becpg/1.0}resourceProduct": "resourceProduct",
        "bcpg:resourceProduct": "resourceProduct",
        "{http://www.bcpg.fr/model/ecm/1.0}changeOrder": "changeOrder",
        "ecm:changeOrder": "changeOrder",
        "{http://www.bcpg.fr/model/publication/1.0}productCatalog": "productCatalog",
        "bp:productCatalog": "productCatalog",
        "{http://www.bcpg.fr/model/becpg/1.0}productSpecification": "productSpecification",
        "bcpg:productSpecification": "productSpecification",
        "{http://www.bcpg.fr/model/becpg/1.0}productCollection": "productCollection",
        "bcpg:productCollection": "productCollection",
        "{http://www.bcpg.fr/model/quality/1.0}batch": "batch",
        "qa:batch": "batch",
        "{http://www.bcpg.fr/model/becpg/1.0}productMicrobioCriteria": "productMicrobioCriteria",
        "bcpg:productMicrobioCriteria": "productMicrobioCriteria",
        "{http://www.bcpg.fr/model/project/1.0}project": "project",
        "pjt:project": "project",
        "rep:reportTpl": "rptdesign",
        "{http://www.bcpg.fr/model/report/1.0}reportTpl": "rptdesign"
    };

    var TINYMCE_REPOSITION_EVENT = "ResizeWindow";

    /**
     * Keeps a TinyMCE contextual toolbar (e.g. the table toolbar) inside the editing area, so it
     * never covers the menu bar nor the editor toolbar.
     *
     * Used as the TinyMCE inline_toolbar_position_handler setting.
     *
     * @param rects {object} elementRect, contentAreaRect and panelRect, as client rectangles
     * @return {object} the panel rectangle, moved inside the content area when needed
     */
    beCPG.util.constrainInlineToolbar = function(rects) {
        var panelRect = rects.panelRect, contentAreaRect = rects.contentAreaRect;
        var top = Math.min(panelRect.top, contentAreaRect.bottom - panelRect.height);
        top = Math.max(top, contentAreaRect.top);

        return {
            left : panelRect.left,
            top : top,
            width : panelRect.width,
            height : panelRect.height,
            right : panelRect.right,
            bottom : top + panelRect.height
        };
    };

    /**
     * Repositions the TinyMCE contextual toolbars when the editor enters or leaves full screen, and
     * while it is in full screen whenever the page scrolls behind it: TinyMCE positions them in page
     * coordinates and only follows the scroll of the editing area, so they drift over the menu bar.
     *
     * Used as the TinyMCE setup setting.
     *
     * @param editor {tinymce.Editor} the editor being set up
     */
    beCPG.util.followFullscreenInlineToolbars = function(editor) {
        var repositionToolbars = function() {
            // "fire" was renamed "dispatch" in TinyMCE 6 and removed in TinyMCE 7
            if (editor.dispatch) {
                editor.dispatch(TINYMCE_REPOSITION_EVENT);
            } else {
                editor.fire(TINYMCE_REPOSITION_EVENT);
            }
        };

        editor.on("FullscreenStateChanged", function(e) {
            if (e.state) {
                YAHOO.util.Event.addListener(window, "scroll", repositionToolbars);
            } else {
                YAHOO.util.Event.removeListener(window, "scroll", repositionToolbars);
            }
            repositionToolbars();
        });

        editor.on("remove", function() {
            YAHOO.util.Event.removeListener(window, "scroll", repositionToolbars);
        });
    };

    /**
     * Comparison of entities: the "Compare..." action of the selection menus (search results,
     * document library, product repository) and the "Compare with..." action of an entity share the
     * same dialog. A selection compares between 2 and 10 entities, the first one being the reference.
     */
    var COMPARE_ENTITIES_ACTION = "onActionCompareEntities", COMPARE_MIN_ENTITIES = 2, COMPARE_MAX_ENTITIES = 10;

    /**
     * Opens the compare dialog of an entity, the entities to compare it with already picked.
     *
     * @param component {object} the component opening the dialog, its id prefixes the dialog
     * @param referenceNodeRef {string} the entity the others are compared with
     * @param otherNodeRefs {Array} the entities picked in the dialog, may be empty
     */
    beCPG.util.showEntityCompareDialog = function(component, referenceNodeRef, otherNodeRefs) {
        var dialogId = component.id + "-entityCompare",
            actionUrl = Alfresco.constants.PROXY_URI + "becpg/entity/compare/" + referenceNodeRef.replace(":/", "") + "/",
            templateUrl = Alfresco.constants.URL_SERVICECONTEXT + "modules/entity-compare/entity-compare?entityNodeRef=" + referenceNodeRef
                + (otherNodeRefs.length > 0 ? "&entities=" + encodeURIComponent(otherNodeRefs.join(",")) : "");

        var getPickedEntities = function() {
            return beCPG.util.joinNonEmpty([ YAHOO.util.Dom.get(dialogId + "-entities-added").value, YAHOO.util.Dom.get(dialogId + "-versions-added").value ]);
        };

        var dialog = new Alfresco.module.SimpleDialog(dialogId).setOptions({
            width: "33em",
            templateUrl: templateUrl,
            actionUrl: actionUrl,
            validateOnSubmit: false,
            firstFocus: dialogId + "-entities-field",
            doSetupFormsValidation: {
                // the report is refused beyond the limit: say it in the dialog rather than on an error page
                fn: function(form) {
                    form.addValidation(dialogId + "-entities-field", function() {
                        return beCPG.util.countValues(getPickedEntities()) <= COMPARE_MAX_ENTITIES;
                    }, null, "submit", Alfresco.util.message("message.compare-entities.too-many", null, COMPARE_MAX_ENTITIES));
                },
                scope: component
            },
            doBeforeFormSubmit: {
                fn: function() {
                    dialog.form.setAJAXSubmit(false);
                    dialog.hide();
                    var reportSelect = YAHOO.util.Dom.get(dialogId + "-reportTemplate"),
                        fileName = reportSelect.options[reportSelect.selectedIndex].getAttribute("fileName");

                    window.location.href = actionUrl + fileName + "?entities=" + getPickedEntities() + "&tplNodeRef=" + reportSelect.value
                        + "&noCache=" + new Date().getTime();
                },
                scope: component
            }
        });

        dialog.show();
    };

    /**
     * Counts the values of a list separated by commas.
     *
     * @param joined {string} the values separated by commas, may be empty
     * @return {number} the number of values
     */
    beCPG.util.countValues = function(joined) {
        return joined === "" ? 0 : joined.split(",").length;
    };

    /**
     * Joins the non empty values with a comma.
     *
     * @param values {Array} the values
     * @return {string} the joined values
     */
    beCPG.util.joinNonEmpty = function(values) {
        var kept = [];
        for (var i = 0; i < values.length; i++) {
            if (values[i] != null && values[i] !== "") {
                kept.push(values[i]);
            }
        }
        return kept.join(",");
    };

    /**
     * Compares the selected entities: the first one is the reference, the others are picked in the
     * compare dialog. Tells the user when the selection holds too few or too many entities.
     *
     * @param component {object} the component holding the selection
     * @param nodeRefs {Array} the selected entities, in the order of the list
     */
    beCPG.util.compareEntities = function(component, nodeRefs) {
        if (nodeRefs.length < COMPARE_MIN_ENTITIES || nodeRefs.length > COMPARE_MAX_ENTITIES) {
            Alfresco.util.PopupManager.displayMessage({
                text: Alfresco.util.message("message.compare-entities.selection-size", null, COMPARE_MIN_ENTITIES, COMPARE_MAX_ENTITIES)
            });
            return;
        }
        beCPG.util.showEntityCompareDialog(component, nodeRefs[0], nodeRefs.slice(1));
    };

    /**
     * Disables the "Compare..." entry of a selection menu while the selection holds fewer than two
     * entities that can be compared. An entry the permissions already disabled stays disabled.
     *
     * @param menu {YAHOO.widget.Menu} the selection menu
     * @param comparableCount {number} the number of selected entities that can be compared
     */
    beCPG.util.updateCompareMenuItem = function(menu, comparableCount) {
        var menuItems = menu.getItems();
        for (var i = 0; i < menuItems.length; i++) {
            var link = menuItems[i].element.firstChild, action = link ? link.firstChild : null;
            if (action != null && action.className === COMPARE_ENTITIES_ACTION && comparableCount < COMPARE_MIN_ENTITIES) {
                menuItems[i].cfg.setProperty("disabled", true);
            }
        }
    };

})();

Alfresco.util.message = function(p_messageId, p_messageScope)
{
   var msg = p_messageId;

   if (typeof p_messageId != "string")
   {
      throw new Error("Missing or invalid argument: messageId");
   }

   var globalMsg = Alfresco.messages.global[p_messageId];
   if (typeof globalMsg == "string")
   {
      msg = globalMsg;
   }

   if ((typeof p_messageScope == "string") && (typeof Alfresco.messages.scope[p_messageScope] == "object"))
   {
      var scopeMsg = Alfresco.messages.scope[p_messageScope][p_messageId];
      if (typeof scopeMsg == "string")
      {
         msg = scopeMsg;
      }
   }
   
   var globalMsgForce = Alfresco.messages.global[p_messageId + ".force"];
   if (typeof globalMsgForce == "string")
   {
      msg = globalMsgForce;
   }

   // Search/replace tokens
   var tokens = [];
   if ((arguments.length == 3) && (typeof arguments[2] == "object"))
   {
      tokens = arguments[2];
   }
   else
   {
      tokens = Array.prototype.slice.call(arguments).slice(2);
   }

   // Emulate server-side I18NUtils implementation
   if (YAHOO.lang.isArray(tokens) && tokens.length > 0)
   {
      msg = msg.replace(/''/g, "'");
   }
   msg = YAHOO.lang.substitute(msg, tokens);

   return msg;
};
