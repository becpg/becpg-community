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
 * AutoCompletePicker component.
 * 
 * @author "Matthieu Laborie <matthieu.laborie@becpg.fr>"
 * @namespace beCPG
 * @class beCPG.component.AutoCompletePicker
 */
(function() {
    /**
     * YUI Library aliases
     */
    var Dom = YAHOO.util.Dom, Event = YAHOO.util.Event, Lang = YAHOO.util.Lang, Element = YAHOO.util.Element;

    /**
     * Class of the field while its choices are being fetched, so that the click on the field shows at
     * once that the list is coming
     */
    var LOADING_CLASS = "ac-loading";

    /**
     * Class of the choices of a dialog field while they float over the page
     */
    var FLOATING_CHOICES_CLASS = "ac-floating";

    /**
     * Gap in pixels kept between the floating choices, their field and the window edges
     */
    var FLOATING_CHOICES_GAP = 8;

    /**
     * Containers whose fields get floating choices: the dialogs, and the filter panels that clip a list
     * opened from their last row.
     */
    var FLOATING_CHOICES_HOSTS = ["yui-panel", "filterform-panel"];

    /**
     * Colors a suggestion may carry: a hexadecimal, a named or a functional CSS color, nothing that could close
     * the style attribute
     */
    var SAFE_COLOR = /^(#[0-9a-fA-F]{3,8}|[a-zA-Z]+|(rgb|rgba|hsl|hsla)\([0-9.,%\s]+\))$/;

    /**
     * Escapes a server value before it is written into the HTML of the choices, as a text or an attribute.
     *
     * @param value {string} the value, possibly null
     * @return {string} the escaped value, empty for null
     */
    function AutoCompletePicker_escape(value) {
        if (value === null || value === undefined) {
            return "";
        }
        return String(value).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    }

    /**
     * Shortest text that triggers a search while typing: the toggle still lists every choice
     */
    var MIN_QUERY_LENGTH = 2;

    /**
     * Delay in seconds between the last key and the search
     */
    var QUERY_DELAY = 0.25;

    /**
     * Number of answers the data source keeps, so that going back to a text already typed costs no request
     */
    var MAX_CACHE_ENTRIES = 50;

    /**
     * Query listing every choice
     */
    var ALL_QUERY = "*";

    /**
     * Class of the row telling that nothing matches the typed text
     */
    var EMPTY_ROW_CLASS = "ac-empty";

    /**
     * Class of the list item holding that row, which cannot be picked
     */
    var EMPTY_ITEM_CLASS = "ac-empty-item";

    /**
     * Metadata keys of a suggestion: its second line, its state and the label of that state
     */
    var DETAILS_KEY = "details", STATE_KEY = "state", STATE_LABEL_KEY = "stateLabel";

    /**
     * A letter or a digit, once lower-cased and stripped of its accents: the other characters separate words
     */
    var WORD_CHARACTER = /[0-9a-z\u00df-\u024f\u0370-\u03ff\u0400-\u04ff\u3040-\u30ff\u4e00-\u9fff]/;

    /**
     * Combining accents left by the decomposition of an accented letter
     */
    var COMBINING_MARKS = /[\u0300-\u036f]/g;

    /**
     * Lower-cases a character and strips its accent, the way the search compares texts.
     *
     * @param character {string} one character
     * @return {string} the folded character, possibly longer (ligatures)
     */
    function AutoCompletePicker_foldCharacter(character) {
        var folded = character.normalize ? character.normalize("NFD").replace(COMBINING_MARKS, "") : character;
        return folded.replace("\u0153", "oe").replace("\u0152", "OE").replace("\u00e6", "ae").replace("\u00c6", "AE").toLowerCase();
    }

    /**
     * Splits a typed text into its folded words.
     *
     * @param query {string} the typed text
     * @return {Array} the folded words, empty for the query listing every choice
     */
    function AutoCompletePicker_queryWords(query) {
        var words = [], word = "", text = query === ALL_QUERY ? "" : (query || "");
        for (var i = 0; i <= text.length; i++) {
            var folded = i < text.length ? AutoCompletePicker_foldCharacter(text.charAt(i)) : " ";
            if (WORD_CHARACTER.test(folded.charAt(0))) {
                word += folded;
            } else if (word.length > 0) {
                words.push(word);
                word = "";
            }
        }
        return words;
    }

    /**
     * Marks the characters of a name that start one of its words with a typed word.
     *
     * @param name {string} the name
     * @param words {Array} the folded typed words
     * @return {Array} one boolean per character of the name
     */
    function AutoCompletePicker_matchedCharacters(name, words) {
        var folded = "", origins = [], marked = [];
        for (var i = 0; i < name.length; i++) {
            var foldedCharacter = AutoCompletePicker_foldCharacter(name.charAt(i));
            for (var j = 0; j < foldedCharacter.length; j++) {
                folded += foldedCharacter.charAt(j);
                origins.push(i);
            }
            marked.push(false);
        }
        for (var w = 0; w < words.length; w++) {
            var start = folded.indexOf(words[w]);
            while (start >= 0) {
                if (start === 0 || !WORD_CHARACTER.test(folded.charAt(start - 1))) {
                    for (var k = start; k < start + words[w].length; k++) {
                        marked[origins[k]] = true;
                    }
                }
                start = folded.indexOf(words[w], start + 1);
            }
        }
        return marked;
    }

    /**
     * Escapes a name and highlights the starts of its words that the typed words match, whatever their case and
     * accents.
     *
     * @param name {string} the name, possibly null
     * @param query {string} the typed text
     * @return {string} the escaped name with its matches in mark elements
     */
    function AutoCompletePicker_highlight(name, query) {
        var text = name === null || name === undefined ? "" : String(name),
            marked = AutoCompletePicker_matchedCharacters(text, AutoCompletePicker_queryWords(query)),
            html = "", open = false;
        for (var i = 0; i < text.length; i++) {
            if (marked[i] !== open) {
                html += marked[i] ? "<mark>" : "</mark>";
                open = marked[i];
            }
            html += AutoCompletePicker_escape(text.charAt(i));
        }
        return open ? html + "</mark>" : html;
    }

    /**
     * Reads a metadata of a suggestion.
     *
     * @param metadatas {Array} the metadata of the suggestion, as key and value
     * @param key {string} the metadata key
     * @return {string} its value, or null
     */
    function AutoCompletePicker_metadata(metadatas, key) {
        if (metadatas) {
            for (var i = 0; i < metadatas.length; i++) {
                if (metadatas[i] && metadatas[i].key === key) {
                    return metadatas[i].value;
                }
            }
        }
        return null;
    }

    /**
     * Writes the second line of a suggestion: its state as a chip and the details telling it from its homonyms.
     *
     * @param metadatas {Array} the metadata of the suggestion
     * @return {string} the HTML of the line, empty when the suggestion has no detail
     */
    function AutoCompletePicker_detailsLine(metadatas) {
        var details = AutoCompletePicker_metadata(metadatas, DETAILS_KEY),
            state = AutoCompletePicker_metadata(metadatas, STATE_KEY),
            stateLabel = AutoCompletePicker_metadata(metadatas, STATE_LABEL_KEY), html = "";
        if (state) {
            html += "<span class='ac-state ac-state-" + AutoCompletePicker_escape(state.replace(/[^A-Za-z0-9_-]/g, "")) + "'>"
                + AutoCompletePicker_escape(stateLabel || state) + "</span>";
        }
        if (details) {
            html += "<span class='ac-details'>" + AutoCompletePicker_escape(details) + "</span>";
        }
        return html.length > 0 ? "<span class='ac-choice-meta'>" + html + "</span>" : "";
    }

    /**
     * Keeps a color only when it is a plain CSS color.
     *
     * @param color {string} the color of a suggestion, possibly null
     * @return {string} the color, or an empty string when it is not a plain CSS color
     */
    function AutoCompletePicker_safeColor(color) {
        return color && SAFE_COLOR.test(color) ? color : "";
    }

    /**
     * Tells whether a field lies in a dialog or a filter panel.
     *
     * @param fieldBody {HTMLElement} the element holding the input and its toggle
     * @return {boolean} true when the choices of the field should float over the page
     */
    function AutoCompletePicker_isInFloatingHost(fieldBody) {
        for (var i = 0; i < FLOATING_CHOICES_HOSTS.length; i++) {
            if (Dom.getAncestorByClassName(fieldBody, FLOATING_CHOICES_HOSTS[i])) {
                return true;
            }
        }
        return false;
    }

    /**
     * Places the floating choices under their field, or above it when the room below is too short, within
     * the window width.
     *
     * @param container {HTMLElement} the container of the choices
     * @param fieldBody {HTMLElement} the element holding the input and its toggle
     */
    function AutoCompletePicker_placeFloatingChoices(container, fieldBody) {
        var field = fieldBody.getBoundingClientRect(),
            roomBelow = window.innerHeight - field.bottom - FLOATING_CHOICES_GAP,
            roomAbove = field.top - FLOATING_CHOICES_GAP;
        container.style.setProperty("--ac-width", field.width + "px");
        container.style.setProperty("--ac-room", Math.max(roomBelow, roomAbove) + "px");
        var choices = container.firstChild,
            height = choices ? choices.offsetHeight : 0,
            width = choices ? choices.offsetWidth : field.width,
            top = height > roomBelow && roomAbove > roomBelow ? field.top - height - FLOATING_CHOICES_GAP : field.bottom,
            left = Math.max(FLOATING_CHOICES_GAP, Math.min(field.left, window.innerWidth - width - FLOATING_CHOICES_GAP));
        container.style.setProperty("--ac-top", top + "px");
        container.style.setProperty("--ac-left", left + "px");
    }

    beCPG.component.AutoCompletePicker = function AutoCompletePicker_constructor(controlId, fieldHtmlId, isAssoc) {
        beCPG.component.AutoCompletePicker.superclass.constructor.call(this, "beCPG.component.AutoCompletePicker",
            controlId, ["button", "menu", "container"]);

        YAHOO.Bubbling.on("beforeFormRuntimeInit", this.beforeFormRuntimeInit, this);

        this.controlId = controlId;
        this.fieldHtmlId = fieldHtmlId;
        this.isAssoc = isAssoc;

        YAHOO.Bubbling.on(this.fieldHtmlId + "refreshContent", this.refreshContent, this);
        YAHOO.Bubbling.on("formContainerDestroyed", this.onFormContainerDestroyed, this);
        YAHOO.Bubbling.on("mandatoryControlValueUpdated", this.checkParentField, this);


        return this;
    };

    /**
     * Extend from Alfresco.component.Base
     */
    YAHOO.extend(beCPG.component.AutoCompletePicker, Alfresco.component.Base);

    /**
     * Augment prototype with main class implementation, ensuring overwrite is
     * enabled
     */
    YAHOO
        .extend(
            beCPG.component.AutoCompletePicker,
            Alfresco.component.Base,
            {

                objectRenderer: new Alfresco.ObjectRenderer(this),

                openOnce: false,

                /**
                 * Object container for initialization options
                 * 
                 * @property options
                 * @type object
                 */
                options:
                {
                    currentValue: "",
                    mode: "view",
                    formId: null,
                    readOnly: false,
                    multipleSelectMode: true,
                    targetLinkTemplate: null,
                    dsStr: null,
                    parentFieldHtmlId: null,
                    isMandatory: false,
                    isLocalProxy: false,
                    showColor: false,
                    showToolTip: false,
                    showPage: true,
                    saveTitle: true,
                    urlParamsToPass: null,
                    isParentMode: false
                },

                /**
                 * Notification that form is being destroyed.
                 * 
                 * @method onFormContainerDestroyed
                 * @param layer
                 *            {object} Event fired (unused)
                 * @param args
                 *            {array} Event parameters
                 */
                onFormContainerDestroyed: function AutoCompletePicker_onFormContainerDestroyed(layer, args) {
                    var form = args[1];

                    if ((form == null || (form != null && form.id == this.options.formId)) && this.widgets.oAC) {
                        this.widgets.oAC.destroy();
                        delete this.widgets.oAC
                    }
                },

                /**
                 * Destroy method - deregister Bubbling event handlers
                 * 
                 * @method destroy
                 */
                destroy: function AutoCompletePicker_destroy() {
                    try {
                        YAHOO.Bubbling.unsubscribe("formContainerDestroyed", this.onFormContainerDestroyed, this);
                        YAHOO.Bubbling.unsubscribe(this.fieldHtmlId + "refreshContent", this.refreshContent, this);
                        YAHOO.Bubbling.unsubscribe("beforeFormRuntimeInit", this.beforeFormRuntimeInit, this);
                        YAHOO.Bubbling.unsubscribe("mandatoryControlValueUpdated", this.checkParentField, this);
                    } catch (e) {
                        // Ignore
                    }
                    beCPG.component.AutoCompletePicker.superclass.destroy.call(this);
                },

                /**
                 * Fired by YUI when parent element is available for
                 * scripting. Component initialisation, including
                 * instantiation of YUI widgets and event listener
                 * binding.
                 * 
                 * @method onReady
                 */
                onReady: function AutoCompletePicker_onReady() {

                    var me = this, previewTooltip = null, q = "";

                    // Start by loading new Item
                    me.loadItems();

                    if (me.options.mode != "view" && !this.options.readOnly) {

                        var oDS = null, bToggler = null, previewTooltips = [], previewTooltipsData = {}, initialValue = "";

                        // Use an XHRDataSource
                        if (this.options.isLocalProxy) {
                            oDS = new YAHOO.util.XHRDataSource(
                                Alfresco.constants.URL_SERVICECONTEXT + me.options.dsStr);
                        }
                        else {
                            oDS = new YAHOO.util.XHRDataSource(Alfresco.constants.PROXY_URI + me.options.dsStr);
                        }

                        // Set the responseType
                        oDS.responseType = YAHOO.util.XHRDataSource.TYPE_JSON;
                        oDS.maxCacheEntries = MAX_CACHE_ENTRIES;
                        // A slow answer to an older text must not replace the choices of the text typed since
                        oDS.connXhrMode = "cancelStaleRequests";

                        // Define the schema of the JSON results
                        oDS.responseSchema =
                        {
                            resultsList: "result",
                            fields: ["value", "name", "cssClass", "metadatas"],
                            metaFields:
                            {
                                page: "page",
                                pageSize: "pageSize",
                                fullListSize: "fullListSize"
                            }
                        };
                        // Instantiate the AutoComplete
                        me.widgets.oAC = new YAHOO.widget.AutoComplete(me.fieldHtmlId, me.fieldHtmlId + "-container", oDS);
                        me.widgets.oAC.queryDelay = QUERY_DELAY;
                        me.widgets.oAC.minQueryLength = MIN_QUERY_LENGTH;
                        me.widgets.oAC.page = 1;
                        me.widgets.oAC.maxResultsDisplayed = 15;
                        me.widgets.oAC.forceSelection = false;


                        if (Dom.get(me.fieldHtmlId).hasFocus) {
                            me.widgets.oAC._onTextboxFocus(this, me.widgets.oAC);
                        }


                        if (me.options.multipleSelectMode) {
                            // attach event to basket
                            Event.delegate(me.controlId + "-basket", "click", function(e, matchedEl, container) {
                                var nodeRef = matchedEl.id.split('ac-close-' + me.fieldHtmlId + '-')[1];
                                me.removeFromBasket(nodeRef);
                                YAHOO.Bubbling.fire("mandatoryControlValueUpdated", me.widgets.oAC.getInputEl());
                                Event.preventDefault(e);
                                Event.stopPropagation(e);
                            }, "span.ac-closebutton");

                            Event.on(Dom.get(me.fieldHtmlId).form, "reset", function(e) {
                                me.widgets.oAC._clearSelection();
                                Dom.get(me.controlId + "-basket").innerHTML = "";
                                var inputOrig = Dom.get(me.controlId + "-orig"), inputAdded = Dom
                                    .get(me.controlId + "-added"), inputRemoved = Dom
                                        .get(me.controlId + "-removed");
                                if (inputOrig != null) {
                                    inputAdded.value = inputOrig.value;
                                }
                                else {
                                    inputAdded.value = "";
                                }
                                if (inputRemoved != null) {
                                    inputRemoved.value = "";
                                }
                            });

                        }




                        // The webservice needs additional parameters
                        me.widgets.oAC.generateRequest = function(sQuery) {

                            me.openOnce = true;

                            if (me.options.multipleSelectMode && sQuery.indexOf("%2C%20") > 0) {
                                var arrQuery = sQuery.split("%2C%20");
                                sQuery = arrQuery[arrQuery.length - 1];
                            }

                            var oParentField = null;

                            if (me.options.parentFieldHtmlId != null) {
                                var parentElem = null;
                                if (me.isAssoc) {
                                    oParentField = me.getValuesFromId(me.options.parentFieldHtmlId);
                                } else {
                                    parentElem = Dom.get(me.options.parentFieldHtmlId);
                                    if (parentElem != null) {
                                        oParentField = parentElem.value;
                                    }
                                }

                            }

                            if (oParentField != null) {
                                q = Lang.substitute("q={query}&parent={parent}&page={page}",
                                    {
                                        query: sQuery,
                                        parent: oParentField,
                                        page: me.widgets.oAC.page
                                    });
                            }
                            else {
                                q = Lang.substitute("q={query}&page={page}",
                                    {
                                        query: sQuery,
                                        page: me.widgets.oAC.page
                                    });
                            }

                            if (me.options.urlParamsToPass != null) {
                                q = q + "&" + me.options.urlParamsToPass;
                            }

                            if (me.options.dsStr.indexOf("?") > 0) {
                                return "&" + q;
                            }
                            return "?" + q;

                        };

                        me._setHeaderText(me.msg("autocomplete.header.msg"));

                        if (me.options.showToolTip) {
                            previewTooltip = new YAHOO.widget.Tooltip("previewTooltip",
                                {
                                    container: me.fieldHtmlId + "-container",
                                    width: "108px",
                                    showDelay: 500,
                                    zIndex: 9999
                                });

                            previewTooltip.contextTriggerEvent
                                .subscribe(function(type, args) {
                                    var context = args[0];
                                    var nodeRef = context.id.split('ac-choice-' + me.fieldHtmlId + '-')[1]
                                        .replace(":/", "");

                                    var metadatas = previewTooltipsData[context.id], title = "", description = "", width = 108;
                                    if (metadatas != null) {
                                        for (var i = 0; i < metadatas.length; i++) {
                                            if (metadatas[i].key == "title") {
                                                title = metadatas[i].value;
                                            }
                                            if (metadatas[i].key == "description") {
                                                description = metadatas[i].value;
                                            }
                                        }

                                    }
                                    var html = "<table><tr><td>"
                                        + '<img src="' + Alfresco.constants.PROXY_URI_RELATIVE + "api/node/"
                                        + AutoCompletePicker_escape(nodeRef) + "/content/thumbnails/doclib?c=queue&ph=true" + '" />'
                                        + "</td><td>";
                                    if (title != null && title.length > 0) {
                                        width = 350;
                                        html += "<h3>" + AutoCompletePicker_escape(title) + "</h3>";
                                    }
                                    if (description != null && description.length > 0) {
                                        width = 350;
                                        html += "<p>" + AutoCompletePicker_escape(description) + "</p>";
                                    }

                                    html += "</td></table>";

                                    this.cfg.setProperty("text", html);
                                    this.cfg.setProperty("width", width + "px");

                                });
                        }

                        me.widgets.oAC.formatResult = function(oResultData, sQuery, sResultMatch) {
                            if (me.options.showToolTip) {
                                previewTooltips.push("ac-choice-" + me.fieldHtmlId + "-" + oResultData[0]);
                                previewTooltipsData["ac-choice-" + me.fieldHtmlId + "-" + oResultData[0]] = oResultData[3];
                            }


                            getColor = function(metadatas) {
                                var color = null;
                                for (key in metadatas) {
                                    obj = metadatas[key];
                                    if (obj["key"] == "color") {
                                        color = obj["value"];
                                    }
                                }
                                return color;
                            }

                            var showColorSpan = "";
                            if (me.options.showColor) {
                                showColorSpan = "<span class='show-color' style='background:" + AutoCompletePicker_safeColor(getColor(oResultData[3])) + "'>&nbsp;</span>";
                            }

                            if (oResultData[2] === EMPTY_ROW_CLASS) {
                                return "<span class='" + EMPTY_ROW_CLASS + "'>" + AutoCompletePicker_escape(oResultData[1]) + "</span>";
                            }

                            return showColorSpan + "<span id='ac-choice-" + me.fieldHtmlId + "-" + AutoCompletePicker_escape(oResultData[0]) + "' class='"
                                + AutoCompletePicker_escape(oResultData[2]) + "'>" + "<span class='ac-choice-label'><span class='ctn-fav'></span> "
                                + AutoCompletePicker_highlight(oResultData[1], decodeURIComponent(sQuery || "")) + "</span>"
                                + AutoCompletePicker_detailsLine(oResultData[3]) + "</span>";
                        };

                        // Toggle button
                        bToggler = Dom.get(me.fieldHtmlId + "-toggle-autocomplete");

                        // Add focus to selected element
                        Event.on(me.fieldHtmlId + "-autocomplete", "click", function(e) {
                            if (!me.widgets.oAC.isContainerOpen()) {
                                me.widgets.oAC.getInputEl().focus();
                            }

                        });

                        Event.on(bToggler, "click", function(e) {
                            if (me.widgets.oAC.isContainerOpen()) {
                                me.widgets.oAC.collapseContainer();
                            }
                            else {
                                me.widgets.oAC.getInputEl().focus();
                                initialValue = me.widgets.oAC.getInputEl().value;
                                setTimeout(function() { // For IE
                                    me._sendAllQuery();
                                }, 0);
                            }
                            me.widgets.oAC.page = 1;
                            previewTooltips = [];
                            previewTooltipsData = {};
                            Event.preventDefault(e);
                            Event.stopPropagation(e);
                        });

                        me._showLoadingWhileQuerying(me.widgets.oAC, Dom.get(me.fieldHtmlId + "-autocomplete"));
                        me._showEmptyResult(me.widgets.oAC);
                        me._keepChoicesInView(me.widgets.oAC);
                        me._floatChoicesOverDialog(me.widgets.oAC, Dom.get(me.fieldHtmlId + "-autocomplete"));

                        me.widgets.oAC.containerExpandEvent.subscribe(function() {
                            Dom.addClass(bToggler, "openToggle");
                        });
                        me.widgets.oAC.containerCollapseEvent.subscribe(function() {
                            Dom.removeClass(bToggler, "openToggle");
                            me.widgets.oAC.page = 1;
                            previewTooltips = [];
                            previewTooltipsData = {};
                        });

                        me.widgets.oAC.doBeforeLoadData = function(sQuery, oResponse, oPayload) {
                            me._addEmptyRow(sQuery, oResponse);
                            if (me.options.showPage) {
                                me.widgets.oAC.fullListSize = oResponse.meta.fullListSize;
                                me.widgets.oAC.pageSize = oResponse.meta.pageSize;
                                me.widgets.oAC.page = oResponse.meta.page;
                            }
                            return true;
                        };


                        me.widgets.oAC.doBeforeExpandContainer = function(elTextbox, elContainer, sQuery, aResults) {
                            if (!me.options.showPage || parseInt(me.widgets.oAC.fullListSize) < parseInt(me.widgets.oAC.pageSize) + 1) {
                                me.widgets.oAC.setFooter("");
                            }
                            else {
                                me.widgets.oAC.setFooter("<div class='ac-footer'><div id='" + me.fieldHtmlId + "-container-paging'></div></div>");
                                var oACPagination = new YAHOO.widget.Paginator(
                                    {
                                        rowsPerPage: me.widgets.oAC.pageSize,
                                        totalRecords: me.widgets.oAC.fullListSize,
                                        containers: me.fieldHtmlId + '-container-paging',
                                        initialPage: parseInt(me.widgets.oAC.page),
                                        template: "{PreviousPageLink} {PageLinks} {NextPageLink}",
                                        previousPageLinkLabel: me
                                            .msg("autocomplete.pagination.previousPageLinkLabel"),
                                        nextPageLinkLabel: me
                                            .msg("autocomplete.pagination.nextPageLinkLabel")
                                    });
                                oACPagination.subscribe('changeRequest', function(state) {
                                    me.widgets.oAC.page = state.page;
                                    previewTooltips = [];
                                    previewTooltipsData = {};
                                    setTimeout(function() { // For IE
                                        var input = me.widgets.oAC.getInputEl().value;
                                        if (input == initialValue) {
                                            me._sendAllQuery();
                                        }
                                        else {
                                            me.widgets.oAC.sendQuery(input);
                                        }
                                    }, 0);
                                });
                                oACPagination.render();

                            }
                            if (me.options.showToolTip && previewTooltip != null) {
                                previewTooltip.cfg.setProperty("context", previewTooltips);
                            }

                            //Force the autocomplete content width to be equals or grater than it's footer width.
                            me.observer = new MutationObserver(function(mutations) {
                                if (me.widgets.oAC) {
                                    mutations.forEach(function(mutationRecord) {
                                        var footerWidth = me.widgets.oAC._elFooter.scrollWidth,
                                            contentWidth = me.widgets.oAC._elContent.style.width.replace('px', '');
                                        if (footerWidth > contentWidth) {
                                            me.widgets.oAC._elContent.style.width = footerWidth + "px";
                                        }
                                    });
                                }
                            });
                            me.observer.observe(me.widgets.oAC._elContent, { attributes: true, attributeFilter: ['style'] });

                            return true;
                        };

                        me.widgets.oAC.textboxKeyEvent.subscribe(function() {
                            me.widgets.oAC.page = 1;
                            previewTooltips = [];
                            // FIX #33135-regression : toute frappe clavier est une action
                            // utilisateur → marquer le champ DOM pour autoriser checkParentField
                            // des enfants. Si le champ est vidé (Suppr), on fire l'événement
                            // immédiatement pour que l'enfant se vide sans attendre le blur.
                            var inputEl = me.widgets.oAC.getInputEl();
                            if (inputEl) {
                                inputEl._userModified = true;
                                if (!inputEl.value || inputEl.value === '') {
                                    YAHOO.Bubbling.fire("mandatoryControlValueUpdated", inputEl);
                                }
                            }
                        });

                        me.widgets.oAC.textboxBlurEvent
                            .subscribe(function() {

                                if (me.openOnce && (!me.widgets.oAC._bOverContainer || (me.widgets.oAC._nKeyCode == 9))) {
                                    // Current query needs to be
                                    // validated as a selection
                                    if (!me.widgets.oAC._bItemSelected) {
                                        var elMatchListItem = me.widgets.oAC._textMatchesOption();
                                        // Container is closed or
                                        // current query doesn't
                                        // match any result
                                        if (!me.widgets.oAC._bContainerOpen || (me.widgets.oAC._bContainerOpen && (elMatchListItem === null))) {
                                            // Force selection is
                                            // enabled so clear the
                                            // current query
                                            me.widgets.oAC._clearSelection();
                                            // FIX #33135-regression : l'utilisateur a effacé
                                            // le parent manuellement → marquer le DOM element
                                            me.widgets.oAC.getInputEl()._userModified = true;
                                            YAHOO.Bubbling.fire("mandatoryControlValueUpdated", me.widgets.oAC.getInputEl());
                                        }
                                    }
                                }

                                if (!me.options.multipleSelectMode && me.isAssoc) {
                                    if (me.widgets.oAC.getInputEl().value == null || me.widgets.oAC.getInputEl().value.length < 1) {
                                        var inputOrig = Dom.get(me.controlId + "-orig"), inputAdded = Dom
                                            .get(me.controlId + "-added"), inputRemoved = Dom
                                                .get(me.controlId + "-removed");
                                        if (inputOrig != null && inputOrig.value != "") {
                                            inputRemoved.value = inputOrig.value;
                                        }
                                        inputAdded.value = "";
                                    }
                                }

                            });

                        me.widgets.oAC.itemSelectEvent.subscribe(function(type, args) {
                            var selectedObj = args[2], itemValue = selectedObj[0], itemTitle = selectedObj[1];

                            // FIX #33135-regression : marquer l'élément DOM du champ courant
                            // comme modifié par l'utilisateur, pour que checkParentField des
                            // enfants puisse détecter une vraie action utilisateur.
                            var inputEl = me.widgets.oAC.getInputEl();
                            if (inputEl) { inputEl._userModified = true; }

                            if (me.isAssoc || me.options.multipleSelectMode) {

                                var inputAdded = Dom.get(me.controlId + "-added");

                                if (!me.options.multipleSelectMode || me.options.isParentMode) {
                                    var inputOrig = Dom.get(me.controlId + "-orig"), inputRemoved = Dom
                                        .get(me.controlId + "-removed");
                                    if (inputOrig != null) {
                                        if (inputOrig.value != itemValue) {
                                            if (inputOrig.value != "") {
                                                inputRemoved.value = inputOrig.value;
                                            }
                                            inputAdded.value = itemValue;
                                        }
                                        else {
                                            inputRemoved.value = "";
                                            inputAdded.value = "";
                                        }
                                    }
                                    else {
                                        inputAdded.value = itemValue;
                                    }
                                }
                                else {
                                    if (inputAdded.value != "") {
                                        inputAdded.value += ",";
                                    }

                                    inputAdded.value += itemValue;

                                }
                            }

                            // FIX #33240 / #33135 : Pour les propriétés (non-assoc, single select),
                            // le hidden "-added" n'était jamais renseigné → valeur absente au POST.
                            if (!me.options.multipleSelectMode && !me.isAssoc) {
                                var inputAddedProp = Dom.get(me.controlId + "-added");
                                if (inputAddedProp) {
                                    inputAddedProp.value = itemValue;
                                }
                            }

                            if (me.options.multipleSelectMode) {
                                me.addToBasket(Dom.get(me.controlId + "-basket"), itemTitle, itemValue);
                                me.widgets.oAC.getInputEl().value = "";
                            }
                            else {
                                if (me.options.saveTitle) {
                                    me.widgets.oAC.getInputEl().value = itemTitle;
                                }
                                else {
                                    me.widgets.oAC.getInputEl().value = itemValue;
                                }
                            }

                            YAHOO.Bubbling.fire("mandatoryControlValueUpdated", me.widgets.oAC.getInputEl());

                            return true;

                        });

                        Dom.removeClass(me.widgets.oAC.getInputEl(), "hidden");

                    }
                    else if ((me.options.mode == "view" || me.options.readOnly) || !me.options.multipleSelectMode && !me.isAssoc) {
                        Dom.removeClass(me.fieldHtmlId + "-values", "hidden");
                    }

                },

                // FIX #33240 / #33135 / #33135-regression :
                //
                // Problème 1 — garde self :
                //   Si parentFieldHtmlId == fieldHtmlId, le champ se vidait lui-même → on sort.
                //
                // Problème 2 — vidage des hidden fields :
                //   _clearSelection() effaçait l'affichage mais pas les hidden fields
                //   → la valeur obsolète partait quand même au POST.
                //
                // Problème 3 — régression au chargement (cas productHierarchy1/2) :
                //   renderItems() fire mandatoryControlValueUpdated au boot, ce qui
                //   déclenchait checkParentField et vidait la Sous-famille dès l'ouverture.
                //   Correctif : on n'agit que si le parent a été modifié par l'utilisateur,
                //   ce qu'on détecte via le flag parentUserModified positionné par
                //   itemSelectEvent et textboxBlurEvent (actions utilisateur réelles uniquement).
                checkParentField: function(layer, args) {
                    // Garde 1 : ne jamais se vider soi-même
                    if (this.options.parentFieldHtmlId === this.fieldHtmlId) {
                        return;
                    }

                    if (this.options.parentFieldHtmlId != null && args != null && args[1].id == this.options.parentFieldHtmlId) {

                        // Garde 2 : n'agir que si c'est une vraie modification utilisateur,
                        // pas le fire automatique émis par renderItems() au chargement.
                        // Le flag _userModified est posé sur l'élément DOM du parent par
                        // itemSelectEvent et textboxBlurEvent de l'instance parente.
                        var parentInputEl = Dom.get(this.options.parentFieldHtmlId);
                        if (!parentInputEl || !parentInputEl._userModified) {
                            return;
                        }

                        // Vider l'affichage
                        if (this.widgets && this.widgets.oAC) {
                            this.widgets.oAC._clearSelection();
                        }
                        // Vider aussi les hidden fields pour que le POST ne renvoie pas la valeur obsolète
                        var inputOrig = Dom.get(this.controlId + "-orig"),
                            inputAdded = Dom.get(this.controlId + "-added"),
                            inputRemoved = Dom.get(this.controlId + "-removed"),
                            basket = Dom.get(this.controlId + "-basket");

                        if (this.options.multipleSelectMode) {
                            if (basket) { basket.innerHTML = ""; }
                            if (inputAdded) { inputAdded.value = ""; }
                            if (inputRemoved) { inputRemoved.value = ""; }
                        } else {
                            if (this.isAssoc && inputOrig && inputOrig.value !== "" && inputRemoved) {
                                inputRemoved.value = inputOrig.value;
                            }
                            if (inputAdded) { inputAdded.value = ""; }
                        }
                    }
                },

                /**
                 * @param basket
                 * @param itemTitle
                 * @param itemValue
                 */
                addToBasket: function AutoCompletePicker_addToBasket(basket, itemTitle, itemValue) {

                    var displayVal = "<span id='ac-m-selected-" + this.fieldHtmlId + "-" + AutoCompletePicker_escape(itemValue) + "' class='ac-m-selected'>";
                    if (this.options.isParentMode && basket != null && basket.innerHTML != '') {
                        displayVal += "<span  class='ac-parent-sep' >&nbsp;</span>";
                    }
                    displayVal += "<span class='ac-m-selected-body'>";
                    displayVal += AutoCompletePicker_escape(itemTitle);
                    displayVal += "</span>";
                    displayVal += "<span id='ac-close-" + this.fieldHtmlId + "-" + AutoCompletePicker_escape(itemValue) + "' class='ac-closebutton' ></span>";

                    displayVal += "</span>";

                    basket.innerHTML += displayVal;

                },
                /**
                 * @param nodeRef
                 */
                removeFromBasket: function AutoCompletePicker_removeFromBasket(nodeRef) {

                    var basket = new Element(this.controlId + "-basket"), inputAdded = Dom
                        .get(this.controlId + "-added");

                    basket.removeChild(Dom.get("ac-m-selected-" + this.fieldHtmlId + "-" + nodeRef));

                    if (this.isAssoc && Dom.get(this.controlId + "-removed")) {
                        var inputRemoved = Dom.get(this.controlId + "-removed");
                        if (inputRemoved.value != "") {
                            inputRemoved.value += ",";
                        }
                        inputRemoved.value += nodeRef;
                    }

                    if (inputAdded) {
                        inputAdded.value = inputAdded.value.replace("," + nodeRef, "").replace(nodeRef + ",",
                            "").replace(nodeRef, "");
                    }
                },

                /**
                 * 
                 */
                loadItems: function AutoCompletePicker_loadItems() {

                    var me = this;

                    if (me.options.currentValue != "") {

                        if (me.isAssoc) {

                            Alfresco.util.Ajax.jsonRequest(
                                {
                                    url: Alfresco.constants.PROXY_URI + "api/forms/picker/items",
                                    method: "POST",
                                    dataObj:
                                    {
                                        items: me.options.currentValue.split(",")
                                    },
                                    successCallback:
                                    {
                                        fn: function(response) {
                                            var items = response.json.data.items, selectedItems = {};
                                            for (var i = 0, il = items.length; i < il; i++) {
                                                selectedItems[items[i].nodeRef] = items[i];
                                            }
                                            me.renderItems(selectedItems);
                                        },
                                        scope: this
                                    }
                                });
                        }
                        else if (me.options.multipleSelectMode) {
                            var basket = Dom.get(me.controlId + "-basket");
                            if (basket) {
                                basket.innerHTML = "";
                                var items = me.options.currentValue.split(",");
                                for (var i = 0, il = items.length; i < il; i++) {

                                    me.addToBasket(basket, items[i], items[i]);
                                }
                            }
                        }
                    }
                },

                /**
                 * @param items
                 */
                renderItems: function AutoCompletePicker_renderItems(items) {


                    if (items === null) {
                        Dom.get(this.fieldHtmlId + "-values").innerHTML = "<span class=\"error\">" + this
                            .msg("form.control.object-picker.current.failure") + "</span>";
                        Dom.removeClass(this.fieldHtmlId + "-values", "hidden");
                    }
                    else {
                        var displayValue = "", link;
                        // multiple selection
                        if (this.options.mode == "view" || this.options.readOnly) {
                            for (var key in items) {
                                var item = items[key];
                                if (displayValue != "") {
                                    displayValue += ", ";
                                }
                                if (this.options.targetLinkTemplate != null) {

                                    link = Alfresco.util.siteURL(Lang.substitute(
                                        this.options.targetLinkTemplate, item),
                                        {
                                            site: item.site
                                        });

                                    displayValue += this.objectRenderer.renderItem(item, 16,
                                        "<div>{icon} <a href='" + AutoCompletePicker_escape(link) + "'>{name}</a></div>");
                                }
                                else {
                                    displayValue += AutoCompletePicker_escape(item.name);
                                }
                            }
                            Dom.get(this.fieldHtmlId + "-values").innerHTML = displayValue;
                            Dom.removeClass(this.fieldHtmlId + "-values", "hidden");
                        }
                        else {
                            if (this.options.multipleSelectMode) {
                                var basket = Dom.get(this.controlId + "-basket");
                                if (basket) {
                                    basket.innerHTML = "";
                                    for (var key in items) {
                                        var item = items[key];
                                        this.addToBasket(basket, item.name, item.nodeRef);
                                    }
                                }
                            }
                            else {
                                var htmlInput = Dom.get(this.fieldHtmlId);
                                for (var key in items) {
                                    var item = items[key];
                                    displayValue += item.name;
                                }
                                htmlInput.value = displayValue;
                                YAHOO.Bubbling.fire("mandatoryControlValueUpdated", htmlInput);
                                Dom.removeClass(this.fieldHtmlId, "hidden");
                            }
                        }
                    }

                },

                getValues: function AutoCompletePicker_getValues() {
                    return this.getValuesFromId(this.controlId);
                },

                getInnerText: function AutoCompletePicker_getInnerText() {
                    var basket = Dom.get(this.controlId + "-basket");
                    return basket.innerText;
                },

                getValuesFromId: function AutoCompletePicker_getValues(controlId) {
                    var inputAdded = Dom.get(controlId + "-added");
                    inputOrig = Dom.get(controlId + "-orig"), inputRemoved = Dom
                        .get(controlId + "-removed"), orig = [], removed = [], ret = [];

                    if (inputAdded != null && inputAdded.value.length > 0) {
                        ret = inputAdded.value.split(",");
                    }

                    if (inputOrig != null && inputOrig.value.length > 0) {
                        orig = inputOrig.value.split(",");
                    }

                    if (inputRemoved != null && inputRemoved.value.length > 0) {
                        removed = inputRemoved.value.split(",");
                    }

                    for (var i in orig) {
                        var add = true;
                        for (var j in removed) {
                            if (orig[i] == removed[j]) {
                                add = false;
                                break;
                            }
                        }
                        if (add) {
                            ret.push(orig[i]);
                        }
                    }

                    return ret.join();
                },

                refreshContent: function(layer, args) {
                    this.options.currentValue = args[1];
                    this.loadItems();
                },

                /**
                 * Marks the field as loading from the moment a query is sent until its results, or an error, come back.
                 *
                 * @method _showLoadingWhileQuerying
                 * @param autoComplete {YAHOO.widget.AutoComplete} the autocomplete of the field
                 * @param fieldBody {HTMLElement} the element holding the input and its toggle
                 * @private
                 */
                _showLoadingWhileQuerying: function AutoCompletePicker__showLoadingWhileQuerying(autoComplete, fieldBody) {
                    var me = this, stopLoading = function() {
                        Dom.removeClass(fieldBody, LOADING_CLASS);
                        me._setHeaderText(me.msg("autocomplete.header.msg"));
                    };
                    autoComplete.dataRequestEvent.subscribe(function() {
                        Dom.addClass(fieldBody, LOADING_CLASS);
                        me._setHeaderText(me.msg("autocomplete.loading.msg"));
                    });
                    autoComplete.dataReturnEvent.subscribe(stopLoading);
                    autoComplete.dataErrorEvent.subscribe(stopLoading);
                },

                /**
                 * Writes the header of the choices, read aloud by screen readers when it changes.
                 *
                 * @method _setHeaderText
                 * @param text {string} the header text
                 * @private
                 */
                _setHeaderText: function AutoCompletePicker__setHeaderText(text) {
                    this.widgets.oAC.setHeader("<div class='ac-header' aria-live='polite'><span>" + AutoCompletePicker_escape(text) + "</span></div>");
                },

                /**
                 * Lists every choice, which the toggle and the pager of that list ask for whatever the shortest
                 * text searched while typing.
                 *
                 * @method _sendAllQuery
                 * @private
                 */
                _sendAllQuery: function AutoCompletePicker__sendAllQuery() {
                    var autoComplete = this.widgets.oAC, minQueryLength = autoComplete.minQueryLength;
                    autoComplete.minQueryLength = 0;
                    try {
                        autoComplete.sendQuery(ALL_QUERY);
                    } finally {
                        autoComplete.minQueryLength = minQueryLength;
                    }
                },

                /**
                 * Replaces an empty answer to a typed text by a row telling that nothing matches it, so that the
                 * list does not silently stay closed.
                 *
                 * @method _addEmptyRow
                 * @param query {string} the query, URI encoded
                 * @param response {object} the answer of the data source
                 * @private
                 */
                _addEmptyRow: function AutoCompletePicker__addEmptyRow(query, response) {
                    var typed = decodeURIComponent(query || "");
                    if (response.error || (response.results && response.results.length > 0) || typed === ALL_QUERY) {
                        return;
                    }
                    response.results = [{
                        value: "",
                        name: this.msg("autocomplete.empty.msg", typed),
                        cssClass: EMPTY_ROW_CLASS,
                        metadatas: []
                    }];
                    response.meta = response.meta || {};
                    response.meta.fullListSize = 0;
                },

                /**
                 * The row telling that nothing matches cannot be picked: its list item is marked, and selecting it,
                 * with the mouse or the keyboard, does nothing.
                 *
                 * @method _showEmptyResult
                 * @param autoComplete {YAHOO.widget.AutoComplete} the autocomplete of the field
                 * @private
                 */
                _showEmptyResult: function AutoCompletePicker__showEmptyResult(autoComplete) {
                    var selectItem = autoComplete._selectItem, isEmptyItem = function(listItem) {
                        return listItem && listItem._oResultData && listItem._oResultData[2] === EMPTY_ROW_CLASS;
                    };
                    autoComplete._selectItem = function(listItem) {
                        if (!isEmptyItem(listItem)) {
                            selectItem.call(this, listItem);
                        }
                    };
                    autoComplete.containerPopulateEvent.subscribe(function() {
                        var listItems = autoComplete._elList.childNodes;
                        for (var i = 0; i < listItems.length; i++) {
                            if (isEmptyItem(listItems[i]) && listItems[i].style.display !== "none") {
                                Dom.addClass(listItems[i], EMPTY_ITEM_CLASS);
                            } else {
                                Dom.removeClass(listItems[i], EMPTY_ITEM_CLASS);
                            }
                        }
                    });
                },

                /**
                 * The themes cap the height of the choices so that the pager stays under them: each new page
                 * starts at its first choice, and the choice reached with the arrow keys is scrolled into view.
                 *
                 * @method _keepChoicesInView
                 * @param autoComplete {YAHOO.widget.AutoComplete} the autocomplete of the field
                 * @private
                 */
                _keepChoicesInView: function AutoCompletePicker__keepChoicesInView(autoComplete) {
                    autoComplete.dataReturnEvent.subscribe(function() {
                        autoComplete._elBody.scrollTop = 0;
                    });
                    autoComplete.itemArrowToEvent.subscribe(function(type, args) {
                        args[1].scrollIntoView({ block: "nearest" });
                    });
                },

                /**
                 * In a dialog or a filter panel, the choices float over the page instead of lengthening the
                 * scrolling body of the dialog or being clipped by the panel: they open under the field, or
                 * above it when the room below is too short, and follow the field while the page scrolls.
                 *
                 * @method _floatChoicesOverDialog
                 * @param autoComplete {YAHOO.widget.AutoComplete} the autocomplete of the field
                 * @param fieldBody {HTMLElement} the element holding the input and its toggle
                 * @private
                 */
                _floatChoicesOverDialog: function AutoCompletePicker__floatChoicesOverDialog(autoComplete, fieldBody) {
                    if (!fieldBody || !AutoCompletePicker_isInFloatingHost(fieldBody)) {
                        return;
                    }
                    var container = autoComplete._elContainer,
                        place = function() {
                            AutoCompletePicker_placeFloatingChoices(container, fieldBody);
                        };
                    autoComplete.containerExpandEvent.subscribe(function() {
                        Dom.addClass(container, FLOATING_CHOICES_CLASS);
                        place();
                        window.addEventListener("scroll", place, true);
                        window.addEventListener("resize", place);
                    });
                    autoComplete.dataReturnEvent.subscribe(function() {
                        setTimeout(place, 0);
                    });
                    autoComplete.containerCollapseEvent.subscribe(function() {
                        window.removeEventListener("scroll", place, true);
                        window.removeEventListener("resize", place);
                        Dom.removeClass(container, FLOATING_CHOICES_CLASS);
                    });
                },

                beforeFormRuntimeInit: function(layer, args) {
                    var me = this, formRuntime = args[1].runtime;
                    if (this.options.multipleSelectMode && this.fieldHtmlId.indexOf(formRuntime.formId.replace("-form", "")) > -1) {

                        for (var j = 0; j < args[1].runtime.validations.length; j++) {

                            if (args[1].runtime.validations[j].fieldId == this.fieldHtmlId) {
                                args[1].runtime.validations[j].handler = function mandatory(field, args, event,
                                    form) {
                                    var values = me.getValues();

                                    return YAHOO.lang.trim(values).length !== 0;
                                };

                            }
                        }

                    }

                }

            });
})();