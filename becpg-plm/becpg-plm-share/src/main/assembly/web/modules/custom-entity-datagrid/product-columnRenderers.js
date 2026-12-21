/*******************************************************************************
 * Copyright (C) 2010-2026 beCPG.
 * 
 * This file is part of beCPG
 * 
 * beCPG is free software: you can redistribute it and/or modify it under the
 * terms of the GNU Lesser General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option) any
 * later version.
 * 
 * beCPG is distributed in the hope that it will be useful, but WITHOUT ANY
 * WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR
 * A PARTICULAR PURPOSE. See the GNU Lesser General Public License for more
 * details.
 * 
 * You should have received a copy of the GNU Lesser General Public License
 * along with beCPG. If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
if (beCPG.module.EntityDataGridRenderers) {


    var NUMBER_FORMAT = { "maximumFractionDigits": 4 };
    /** Non-breaking space: a value never wraps away from its unit */
    var UNIT_SEPARATOR = "\u00A0";

    /** Decimals of the share of the daily reference intake drawn in its progress bar */
    var GDA_PERCENT_DIGITS = 1;

    /**
     * Writes a number in the language of the interface with a fixed number of decimals,
     * as toFixed does but with the decimal and grouping separators of that language.
     *
     * @param value {number} the number
     * @param digits {number} the decimals shown
     * @return {String} the localized number
     */
    var toLocaleFixed = function(value, digits) {
        return Number(value).toLocaleString(beCPG.util.getJSLocale(), { minimumFractionDigits: digits, maximumFractionDigits: digits });
    };

    /** Nutrient columns whose title carries the basis of the values, "Valeur (/100 g)" (#38976) */
    var BASIS_IN_TITLE_FIELDS = ["prop_bcpg_nutListValue", "prop_bcpg_nutListValuePrepared"];

    /**
     * Nutrient columns whose cells show the measure alone without a basis in their title: one
     * serving, and the limits, read on the basis of the value beside them, so that they stay narrow
     */
    var MEASURE_ONLY_FIELDS = ["prop_bcpg_nutListValuePerServing", "prop_bcpg_nutListMini", "prop_bcpg_nutListMaxi"];

    /**
     * Tells whether the cells of a nutrient column show the measure alone, either because a form
     * configuration wrote the basis in its title ("Valeur /100g") or because the column needs none.
     */
    var isBasisGivenByColumn = function(oColumn) {
        var title = oColumn.nutrientTitle != null ? oColumn.nutrientTitle : oColumn.label;
        return beCPG.util.contains(MEASURE_ONLY_FIELDS, oColumn.field)
            || (title != null && title.indexOf && (title.indexOf("100g") > 0 || title.indexOf("/") > 0));
    };

    /**
     * Writes the basis of the first line rendered in the title of the column, once per column.
     */
    var showBasisInTitle = function(scope, oColumn, basis) {
        if (oColumn.nutrientBasis == null) {
            oColumn.nutrientBasis = basis;
            oColumn.nutrientTitle = oColumn.label;
            oColumn.label = oColumn.label + " (" + beCPG.util.NutrientUnit.formatBasis(basis) + ")";
            if (oColumn._elThLabel && scope.widgets && scope.widgets.dataTable) {
                scope.widgets.dataTable.formatTheadCell(oColumn._elThLabel, oColumn, scope.widgets.dataTable.get("sortedBy"));
            }
        }
    };

    /**
     * Gives the unit written in a nutrient cell: the measure alone when the title of the column
     * gives the basis, the whole unit otherwise, so that a line on another basis than its column
     * still reads right.
     *
     * @param scope {object} the datagrid
     * @param oColumn {object} the column of the cell
     * @param unit {String} the unit of the line, "kcal/100g"
     * @return {String} the unit shown in the cell, "kcal"
     */
    var getNutrientCellUnit = function(scope, oColumn, unit) {
        if (unit == null) {
            return unit;
        }
        if (!beCPG.util.NutrientUnit) {
            // A page that does not load nutrient-unit.js keeps the former display
            return isBasisGivenByColumn(oColumn) ? unit.replace("/100g", "").replace("/100mL", "") : unit;
        }
        var parts = beCPG.util.NutrientUnit.split(unit);
        if (isBasisGivenByColumn(oColumn)) {
            return parts.measure;
        }
        if (parts.basis.length > 0 && oColumn.label && beCPG.util.contains(BASIS_IN_TITLE_FIELDS, oColumn.field)) {
            showBasisInTitle(scope, oColumn, parts.basis);
            if (oColumn.nutrientBasis == parts.basis) {
                return parts.measure;
            }
        }
        return unit;
    };

    var NUTDETAILS_EVENTCLASS = Alfresco.util.generateDomId(null, "nutDetails");
    var NUTDETAILS_ID_PREFIX = "nut-details-";

    /**
     * Regulations without a flag image: their details link keeps the information icon.
     */
    var REGULATIONS_WITHOUT_FLAG = ["CTA"];

    var SHOW_DYNAMIC_COLUMNS_CLASS = "show-dynamic-columns", BODY_SUFFIX = "-body";

    /**
     * URL of the flag of a regulation key (eg. "EU", "CA").
     */
    var getRegulationFlagUrl = function(regulationKey) {
        return Alfresco.constants.URL_CONTEXT + 'res/components/images/flags/' + regulationKey.split("_")[0].toLowerCase() + '.png';
    };

    /**
     * Reads the value a rounded value JSON holds for a regulation, null when there is none.
     * A value or a tolerance of 0 is a real one and must not be taken for a missing value.
     */
    var getRegulationValue = function(jsonData, valueKey, regulationKey) {
        if (jsonData[valueKey] && jsonData[valueKey][regulationKey] !== undefined && jsonData[valueKey][regulationKey] !== null) {
            return jsonData[valueKey][regulationKey];
        }
        return null;
    };
    var MAXIMUM_NUTRIENT_FRACTION_DIGITS = 5;

    /**
     * Number of decimals of the rounding step a product declared for a nutrient (#37516),
     * 0 when the rule of the regulation applies, so that 1.020 keeps its trailing zero.
     */
    var getRoundingStepFractionDigits = function(jsonData, regulationKey) {
        var step = getRegulationValue(jsonData, "step", regulationKey);
        if (step === null || !(step > 0)) {
            return 0;
        }
        var digits = 0;
        while (digits < MAXIMUM_NUTRIENT_FRACTION_DIGITS && Math.abs(Math.round(step) - step) > 1e-9) {
            step = step * 10;
            digits++;
        }
        return digits;
    };

    /**
     * Formats a nutrient figure in the language of the user.
     */
    var formatNutrientNumber = function(value, minimumFractionDigits) {
        return value.toLocaleString(beCPG.util.getJSLocale(), {
            minimumFractionDigits: minimumFractionDigits,
            maximumFractionDigits: MAXIMUM_NUTRIENT_FRACTION_DIGITS,
            useGrouping: true
        });
    };

    /**
     * Number of decimals a declared value of a regulation is shown with: one for an EU value
     * between 1 and 10, more when the product declared a finer rounding step.
     */
    var getDeclaredFractionDigits = function(jsonData, regulationKey, value) {
        var digits = (regulationKey == "EU" && value < 10 && value >= 1) ? 1 : 0;
        return Math.max(digits, getRoundingStepFractionDigits(jsonData, regulationKey));
    };

    /**
     * Reads the tolerances of a regulation (nutrient-unit.js), null when it has none.
     */
    var getTolerances = function(jsonData, regulationKey) {
        return beCPG.util.NutrientTolerance ? beCPG.util.NutrientTolerance.read(jsonData, regulationKey) : null;
    };

    /**
     * Writes tolerances as a range when both sides are bounded, else as the bounded side:
     * "36,6 - 52,6", "mini 31,5", "maxi 10".
     */
    var formatTolerances = function(scope, tolerances, prefix, minimumFractionDigits) {
        var kind = beCPG.util.NutrientTolerance.kind(tolerances);
        if (kind === beCPG.util.NutrientTolerance.RANGE) {
            return scope.msg(prefix + ".range", formatNutrientNumber(tolerances.min, minimumFractionDigits),
                formatNutrientNumber(tolerances.max, minimumFractionDigits));
        }
        var bound = kind === beCPG.util.NutrientTolerance.MIN ? tolerances.min : tolerances.max;
        return scope.msg(prefix + "." + kind, formatNutrientNumber(bound, minimumFractionDigits));
    };

    /**
     * Declared value of the regulation of the content language between its tolerances, on one
     * line: "36,6 < 44,6 < 52,6" (#38976).
     */
    var renderDeclaredValue = function(scope, jsonData, regulationKey, declaredValue, minimumFractionDigits) {
        var valueHtml = formatNutrientNumber(declaredValue, minimumFractionDigits);
        var tolerances = getTolerances(jsonData, regulationKey);
        if (tolerances === null) {
            return '<span class="green">' + valueHtml + '</span>';
        }
        var formatBound = function(bound) {
            return formatNutrientNumber(bound, minimumFractionDigits);
        };
        return '<span class="nut-declared" title="' + Alfresco.util.encodeHTML(scope.msg("nutrient.tolerance.title", regulationKey)) + '">'
            + beCPG.util.NutrientTolerance.renderBounded(tolerances, valueHtml, formatBound) + '</span>';
    };

    /**
     * Block of one regulation in the nutrient details popup: declared value, per serving,
     * tolerances and % of the daily value, with the words of the list columns.
     */
    var renderRegulationDetails = function(scope, jsonData, regulationKey, value) {
        var digits = getDeclaredFractionDigits(jsonData, regulationKey, value);
        var tolerances = getTolerances(jsonData, regulationKey);
        var perServing = getRegulationValue(jsonData, "vps", regulationKey);
        var gda = getRegulationValue(jsonData, "gda", regulationKey);
        return '<div><h3>' + scope.msg("nutrient.details.header", regulationKey + ' <img  title="' + regulationKey + '" src="'
                + getRegulationFlagUrl(regulationKey) + '" />') + '</h3>'
            + '<p>' + scope.msg("nutrient.details.value", formatNutrientNumber(value, digits)) + '</p>'
            + (perServing !== null ? '<p>' + scope.msg("nutrient.details.vps", formatNutrientNumber(perServing, 0)) + '</p>' : '')
            + (tolerances !== null ? '<p>' + formatTolerances(scope, tolerances, "nutrient.details.tolerance", digits) + '</p>' : '')
            + (gda !== null ? '<p>' + scope.msg("nutrient.details.gda", formatNutrientNumber(gda, 0)) + '</p>' : '')
            + '</div>';
    };

    /**
     * Specification bounds of the nutrient, apart from the regulations so that they are not
     * taken for tolerances.
     */
    var renderSpecificationDetails = function(scope, jsonData, regulationKey) {
        var min = getRegulationValue(jsonData, "min", regulationKey);
        var max = getRegulationValue(jsonData, "max", regulationKey);
        if (min === null && max === null) {
            return "";
        }
        return '<div><h3>' + scope.msg("nutrient.details.specification") + '</h3>'
            + (min !== null ? '<p>' + scope.msg("nutrient.details.min", formatNutrientNumber(min, 0)) + '</p>' : '')
            + (max !== null ? '<p>' + scope.msg("nutrient.details.max", formatNutrientNumber(max, 0)) + '</p>' : '')
            + '</div>';
    };

    /**
     * Body of the nutrient details popup: one block per regulation, then the specification.
     */
    var renderNutrientDetails = function(scope, jsonData, regulationKey) {
        var html = "";
        var keys = Object.keys(jsonData.v);
        for (var i = 0; i < keys.length; i++) {
            var value = getRegulationValue(jsonData, "v", keys[i]);
            if (keys[i] && value !== null) {
                html += renderRegulationDetails(scope, jsonData, keys[i], value);
            }
        }
        return html + renderSpecificationDetails(scope, jsonData, regulationKey);
    };

    var CHARACTDETAILS_EVENTCLASS = Alfresco.util.generateDomId(null, "charactDetails");
    var INGLISTING_INFO_EVENTCLASS = Alfresco.util.generateDomId(null, "ingListIngInfo");

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:product", "bcpg:supplier", "bcpg:client", "bcpg:entityV2", "bcpg:resourceProduct",
            "cm:content_bcpg:costDetailsListSource", "bcpg:product_bcpg:packagingListProduct", "bcpg:product_bcpg:compoListProduct", "bcpg:product_bcpg:productListProduct",
            "ecm:wulSourceItems", "ecm:rlSourceItems", "bcpg:psclSourceItem", "ecm:rlTargetItem", "ecm:culSourceItem", "ecm:culTargetItem", "ecm:cclSourceItem", "bcpg:product_bcpg:nutListSources"
            , "cm:cmobject_bcpg:lrComponents", "bcpg:product_gs1:cplProduct"],
        renderer: function(oRecord, data, label, scope, z, zz, elCell, oColumn) {

            var url = data.value ? beCPG.util.entityURL(data.siteId, data.value) : null, version = "";
            var toogleGroupButton = null;
            var padding = 0;
            var tr = scope.widgets.dataTable.getTrEl(elCell);

            if (oRecord.getData("itemData")["prop_bcpg_depthLevel"] && oRecord.getData("itemData")["prop_bcpg_depthLevel"].value) {
                padding = (oRecord.getData("itemData")["prop_bcpg_depthLevel"].value - 1) * 25;

                Dom.addClass(tr, "mtl-level-" + oRecord.getData("itemData")["prop_bcpg_depthLevel"].value);
            }

            if (label == "mpm:plProduct" || label == "bcpg:compoListProduct" || label == "bcpg:packagingListProduct" || label == "mpm:plResource" || label == "bcpg:productListProduct") {
                // datalist
                if (data.value != null && (data.metadata.indexOf("finishedProduct") != -1 || data.metadata.indexOf("semiFinishedProduct") != -1)) {
                    url = beCPG.util.entityURL(data.siteId, data.value, null, null, "compoList");
                } else if (data.value != null && (data.metadata.indexOf("packagingKit") != -1)) {
                    url = beCPG.util.entityURL(data.siteId, data.value, null, null, "packagingList");
                } else if (data.metadata.indexOf("localSemiFinishedProduct") != -1) {
                    url = null;
                }
                if (data.version && data.version !== "") {
                    version = '<span class="document-version">' + data.version + '</span>';
                }
                if (url != null) {
                    url += "&bcPath=true&bcList=" + scope.datalistMeta.name;
                }

                if (false === oRecord.getData("itemData")["isLeaf"]) {
                    toogleGroupButton = '<div id="group_' + (oRecord.getData("itemData")["open"] ? "expanded" : "collapsed") + '_' + oRecord.getData("nodeRef") + '" style="margin-left:' + padding
                        + 'px;" class="onCollapsedAndExpanded" ><a href="#" class="' + scope.id + '-action-link"><span class="gicon ggroup-'
                        + (oRecord.getData("itemData")["open"] ? "expanded" : "collapsed") + '"></span></a></div>';
                    Dom.addClass(tr, "mtl-" + (oRecord.getData("itemData")["open"] ? "expanded" : "collapsed"));

                } else if (true === oRecord.getData("itemData")["isLeaf"]) {
                    padding += 25;

                    Dom.addClass(tr, "mtl-leaf");
                }
            }

            if (label == "mpm:rplResourceRef" || label == "bcpg:nutListSources") {
                if (oColumn.hidden) {
                    oColumn.showAfterRender = true;
                }
            }

            return (toogleGroupButton != null ? toogleGroupButton : '') + '<span class="' + data.metadata + '" ' + (toogleGroupButton == null && padding != 0 ? 'style="margin-left:' + padding + 'px;"' : '') + '>'
                + (url != null ? '<a href="' + url + '">' : '')
                + Alfresco.util.encodeHTML(data.displayValue) + (url != null ? '</a>' : '') + '</span>' + version;

        }

    });


    /**
     * Indent of a list row under its parent, in pixels: none when the row has no depth level, as in the
     * lists without hierarchy where the level is empty, which used to give a negative indent that cut the
     * first letters of the cell.
     *
     * @param oRecord the data table record
     * @param step the indent of one level, in pixels
     * @return the left margin of the cell content
     */
    function depthIndent(oRecord, step) {
        var depthLevel = oRecord.getData("itemData")["prop_bcpg_depthLevel"];
        var level = depthLevel ? parseInt(depthLevel.value, 10) : 0;
        return level > 1 ? (level - 1) * step : 0;
    }

    function isDetailLinkLabel(label) {
        return label == "bcpg:ing_bcpg:ingListIng" || label == "bcpg:ingListIng"
            || label == "bcpg:allergen_bcpg:allergenListAllergen" || label == "bcpg:allergenListAllergen"
            || label == "bcpg:tox_bcpg:toxListTox" || label == "bcpg:toxListTox"
            || label == "bcpg:ing_bcpg:svhcListIng" || label == "bcpg:svhcListIng";
    }

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:ing_bcpg:ingListIng", "pjt:scoreCriterion_pjt:slScoreCriterion", "bcpg:allergenListAllergen", "bcpg:toxListTox", "bcpg:svhcListIng"],
        renderer: function(oRecord, data, label, scope, z, zz, elCell, oColumn) {
            var url = null;
            var toogleGroupButton = null;
            var padding = 0;
            if (scope.datalistMeta && scope.datalistMeta.name.indexOf("WUsed") > -1) {
                url = beCPG.util.entityURL(data.siteId, data.value);
            }

            var tr = scope.widgets.dataTable.getTrEl(elCell);

            if (oRecord.getData("itemData")["prop_bcpg_depthLevel"] && oRecord.getData("itemData")["prop_bcpg_depthLevel"].value) {
                padding = (oRecord.getData("itemData")["prop_bcpg_depthLevel"].value - 1) * 25;

                Dom.addClass(tr, "mtl-level-" + oRecord.getData("itemData")["prop_bcpg_depthLevel"].value);
            }


            if (false === oRecord.getData("itemData")["isLeaf"]) {
                toogleGroupButton = '<div id="group_' + (oRecord.getData("itemData")["open"] ? "expanded" : "collapsed") + '_' + oRecord.getData("nodeRef") + '" style="margin-left:' + padding
                    + 'px;" class="onCollapsedAndExpanded" ><a href="#" class="' + scope.id + '-action-link"><span class="gicon ggroup-'
                    + (oRecord.getData("itemData")["open"] ? "expanded" : "collapsed") + '"></span></a></div>';
                Dom.addClass(tr, "mtl-" + (oRecord.getData("itemData")["open"] ? "expanded" : "collapsed"));

            } else if (true === oRecord.getData("itemData")["isLeaf"]) {
                padding += 25;

                Dom.addClass(tr, "mtl-leaf");
            }

            var displayName = Alfresco.util.encodeHTML(data.displayValue);
            var content = '';

            var isTotalRow = (data.metadata == "total" || oRecord.getData("itemType") == "total");

            if (isTotalRow) {
                content = '<span class="total ' + (data.metadata || "") + '" ' + (toogleGroupButton == null && padding != 0 ? 'style="margin-left:' + padding + 'px;"' : '') + '>'
                    + displayName + '</span>';
            } else if (isDetailLinkLabel(label) && data.value) {
                content = '<span class="' + data.metadata + ' node-' + data.value + '" data-noderef="' + data.value + '" ' + (toogleGroupButton == null && padding != 0 ? 'style="margin-left:' + padding + 'px;"' : '') + '>'
                    + '<a class="' + INGLISTING_INFO_EVENTCLASS + '" title="' + (scope.msg("link.title.details") || "Details") + '" href="#" style="text-decoration: none;">' + displayName + '</a>'
                    + '</span>';
            } else {
                content = '<span class="' + data.metadata + '" ' + (toogleGroupButton == null && padding != 0 ? 'style="margin-left:' + padding + 'px;"' : '') + '>'
                    + (url != null ? '<a href="' + url + '">' : '')
                    + displayName + (url != null ? '</a>' : '') + '</span>';
            }

            return '<div class="mtl-label">' + (toogleGroupButton != null ? toogleGroupButton : '') + content + '</div>';
        }

    });


    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["ghs:hclDetail", "pjt:slScoreDetail"],
        renderer: function(oRecord, data, label, scope, z, zz, elCell, oColumn) {
            if (data.value && data.value != null && data.value.length > 0) {
                // Safeguard for undefined or null data
                var displayValue = Alfresco.util.encodeHTML(data.displayValue) || "";

                if (oColumn.hidden) {
                    oColumn.showAfterRender = true;
                }

                // Replace the placeholders in the format `{id:Value} percentage`
                return displayValue.replace(
                    /\{([^:}]+):([^}]+)\}/g, '<span class="bcpg_ingList#$1"><a class="charact-details '
                    + CHARACTDETAILS_EVENTCLASS + '" href="" ><b>$2</b></a></span>');
            }
            return "";
        }

    });


    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["boolean_bcpg:allergenListVoluntary", "boolean_bcpg:allergenListInVoluntary",
            "boolean_bcpg:allergenListOnSite", "boolean_bcpg:allergenListOnLine",
            "boolean_bcpg:packagingListIsMaster", "boolean_ecm:culTreated", "boolean_ecm:isWUsedImpacted"],
        renderer: function(oRecord, data, label, scope) {
            if (data.value) {
                return '<span class="red">' + Alfresco.util.encodeHTML(data.displayValue) + '</span>';
            }
            return Alfresco.util.encodeHTML(data.displayValue);
        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["boolean_bcpg:allergenListIsCleaned"],
        renderer: function(oRecord, data, label, scope) {
            if (data.value) {
                return '<span class="green">' + Alfresco.util.encodeHTML(data.displayValue) + '</span>';
            }
            return Alfresco.util.encodeHTML(data.displayValue);
        }

    });


    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:ingListDeclType"],
        renderer: function(oRecord, data, label, scope, z, zz, elCell, oColumn) {
            if (data.value && data.value == "Omit") {
                var elTr = scope.widgets.dataTable.getTrEl(elCell);
                Dom.setStyle(elTr, 'background-color', "#ffebee");
                Dom.setStyle(elTr, "opacity", "0.8");
            }
            return Alfresco.util.encodeHTML(data.displayValue);
        }

    });



    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:ingListFlags"],
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {
            var flagCode = YAHOO.lang.isArray(data.value) ? data.value.join("") : data.value;
            if (flagCode == null || String(flagCode).replace(/\s/g, "") === "") {
                return "";
            }
            var flagLabel = (data.displayValue != null && String(data.displayValue).replace(/\s/g, "") !== "") ? data.displayValue : flagCode;
            YAHOO.util.Dom.addClass(elCell, "ing-list-flags-cell");
            var flagClass = "ing-list-flag-" + String(flagCode).toLowerCase().replace(/_/g, "-");
            flagLabel = Alfresco.util.encodeHTML(flagLabel);
            return '<span class="ing-list-flag ' + flagClass + '" title="' + flagLabel + '">' + flagLabel + '</span>';
        }

    });


    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:lclClaimValue"],
        renderer: function(oRecord, data, label, scope) {
            if ("true" === data.value) {
                return '<span class="red">' + Alfresco.util.encodeHTML(data.displayValue) + '</span>';
            } else if ("suitable" === data.value) {
                return '<span class="blue">' + Alfresco.util.encodeHTML(data.displayValue) + '</span>';
            } else if ("certified" === data.value) {
                return '<span class="green">' + Alfresco.util.encodeHTML(data.displayValue) + '</span>';
            }
            return Alfresco.util.encodeHTML(data.displayValue);
        }

    });


    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "bcpg:allergenListDecisionTree",
        renderer: function(oRecord, data, label, scope) {
            var ret = "";
            if (data.value) {
                var values = eval(data.value);

                for (var i = 0; i < values.length; i++) {
                    if (ret.length > 0) {
                        ret += ", ";
                    }
                    var msgKey = values[i].cid == "-" ? "form.control.decision-tree.empty" : "form.control.decision-tree.allergenList."
                        + values[i].qid + "." + values[i].cid;

                    ret += values[i].qid.toUpperCase() + ": " + scope.msg(msgKey);
                }
            }
            return ret;
        }
    });

    function safeParseJSON(value) {
        if (!value) {
            return null;
        }
        try {
            return JSON.parse(value);
        } catch (e) {
            return null;
        }
    }

    function valueOrBlank(value) {
        return value === null || typeof value === "undefined" ? "" : value;
    }

    function appendTooltipLine(lines, line) {
        if (line) {
            lines.push(line);
        }
    }

    function renderEcoScore(scope, itemData) {
        var detailsProp = itemData["prop_bcpg_ecoScoreDetails"];
        var details = safeParseJSON(detailsProp ? detailsProp.value : null);
        var scoreProp = itemData["prop_bcpg_ecoScore"];
        var classProp = itemData["prop_bcpg_ecoScoreClass"];

        var score = null;
        if (details && typeof details.ecoScore !== "undefined") {
            score = details.ecoScore;
        } else if (scoreProp && typeof scoreProp.value !== "undefined") {
            score = scoreProp.value;
        }

        var scoreClass = null;
        if (details && details.scoreClass) {
            scoreClass = details.scoreClass;
        } else if (classProp && classProp.value) {
            scoreClass = classProp.value;
        }

        if (!details && (score === null || typeof score === "undefined")) {
            return "";
        }

        var tooltip = details ? buildEcoScoreTooltip(scope, details) : buildEcoScoreFallbackTooltip(scope, score, scoreClass);
        var badgeClass = getEcoScoreBadgeClass(scoreClass);

        // encodeAttr and not encodeHTML: the latter turns newlines into "<br />", which a title
        // attribute renders literally. encodeAttr emits "&#10;" instead (#29832).
        var html = '<div class="eco-score-cell"' + (tooltip ? ' title="' + beCPG.util.encodeAttr(tooltip) + '"' : '') + '>';
        if (badgeClass) {
            html += '<span class="ecoscore-class ' + badgeClass + '" aria-hidden="true"></span>';
        }
        html += '</div>';
        return html;
    }

    function formatScoreValue(value, appendPercent) {
        if (value === null || typeof value === "undefined" || value === "") {
            return "";
        }
        var num = parseFloat(value);
        var result = !isNaN(num) ? Math.round(num).toString() : value.toString();
        if (appendPercent) {
            result += "%";
        }
        return result;
    }

    function getEcoScoreBadgeClass(scoreClass) {
        if (!scoreClass) {
            return "";
        }
        var upper = scoreClass.toString().toUpperCase();
        // the badges predate the A+ and F classes of 2024: each shows the badge next to it
        if (upper === "A+") {
            upper = "A";
        } else if (upper === "F") {
            upper = "E";
        }
        if (upper === "A" || upper === "B" || upper === "C" || upper === "D" || upper === "E") {
            return "ecoscore-class-" + upper.toLowerCase();
        }
        return "ecoscore-class-error";
    }

    function buildEcoScoreTooltip(scope, details) {
        var lines = [];
        appendTooltipLine(lines, scope.msg("ecoscore.score", valueOrBlank(details.ecoScore)));
        appendTooltipLine(lines, scope.msg("ecoscore.class", valueOrBlank(details.scoreClass)));
        appendTooltipLine(lines, scope.msg("ecoscore.acvScore", valueOrBlank(details.acvScore)));
        appendTooltipLine(lines, scope.msg("ecoscore.claimBonus", valueOrBlank(details.claimBonus)));
        appendTooltipLine(lines, scope.msg("ecoscore.transportScore", valueOrBlank(details.transportScore)));
        appendTooltipLine(lines, scope.msg("ecoscore.politicalScore", valueOrBlank(details.politicalScore)));
        appendTooltipLine(lines, scope.msg("ecoscore.packagingMalus", valueOrBlank(details.packagingMalus)));
        return lines.join("\n");
    }

    function buildNutriScoreFallbackTooltip(scope, score, nutrientClass) {
        var lines = [];
        if (score !== null && typeof score !== "undefined" && score !== "") {
            lines.push(scope.msg("nutriscore.score", formatScoreValue(score, false)));
        }
        if (nutrientClass) {
            lines.push(scope.msg("nutriscore.class", nutrientClass));
        }
        return lines.join("\n");
    }

    function buildEcoScoreFallbackTooltip(scope, score, scoreClass) {
        var lines = [];
        if (score !== null && typeof score !== "undefined" && score !== "") {
            lines.push(scope.msg("ecoscore.score", formatScoreValue(score, true)));
        }
        if (scoreClass) {
            lines.push(scope.msg("ecoscore.class", scoreClass));
        }
        return lines.join("\n");
    }

    function renderNutrientScore(scope, itemData) {
        var detailsProp = itemData["prop_bcpg_nutrientProfilingDetails"];
        var details = safeParseJSON(detailsProp ? detailsProp.value : null);
        var scoreProp = itemData["prop_bcpg_nutrientProfilingScore"];
        var classProp = itemData["prop_bcpg_nutrientProfilingClass"];

        var score = null;
        if (details && typeof details.nutriScore !== "undefined") {
            score = details.nutriScore;
        } else if (scoreProp && typeof scoreProp.value !== "undefined") {
            score = scoreProp.value;
        }

        var nutrientClass = details && details.nutrientClass ? details.nutrientClass : null;
        if (!nutrientClass && classProp && classProp.value) {
            nutrientClass = classProp.value;
        }

        if (!details && nutrientClass === null && (score === null || typeof score === "undefined")) {
            return "";
        }

        var tooltip = details ? buildNutrientTooltip(scope, details) : buildNutriScoreFallbackTooltip(scope, score, nutrientClass);
        // encodeAttr and not encodeHTML: see renderEcoScore (#29832).
        var html = '<div class="nutrient-score-cell"' + (tooltip ? ' title="' + beCPG.util.encodeAttr(tooltip) + '"' : '') + '>';

        html += buildNutrientClassRow(nutrientClass);
        html += '</div>';
        return html;
    }

    function buildNutrientClassRow(selectedClass) {
        var letters = ["A", "B", "C", "D", "E"];
        var html = '<span class="nutrient-class">';
        for (var i = 0; i < letters.length; i++) {
            var letter = letters[i];
            var lower = letter.toLowerCase();
            var classes = "nutrient-class-" + lower;
            if (selectedClass && selectedClass.toString().toUpperCase() === letter) {
                classes = "selected " + classes;
            }
            html += '<span class="' + classes + '">' + letter + '</span>';
        }
        html += '</span>';
        return html;
    }

    function buildNutrientTooltip(scope, details) {
        var lines = [];
        appendTooltipLine(lines, scope.msg("nutriscore.display.finalScore", valueOrBlank(details.aScore), valueOrBlank(details.cScore), valueOrBlank(details.nutriScore)));
        appendTooltipLine(lines, scope.msg("nutriscore.display.class", valueOrBlank(details.classLowerValue), valueOrBlank(details.nutriScore), valueOrBlank(details.classUpperValue), valueOrBlank(details.nutrientClass)));

        if (details.parts) {
            addNutrientPartLine(scope, lines, details, "ENER-KJO", "nutriscore.display.energy");
            addNutrientPartLine(scope, lines, details, "FAT", "nutriscore.display.totalfat");
            addNutrientPartLine(scope, lines, details, "FASAT", "nutriscore.display.satfat");
            addNutrientPartLine(scope, lines, details, "SUGAR", "nutriscore.display.totalsugar");
            addNutrientPartLine(scope, lines, details, "NA", details.displaySaltScore ? "nutriscore.display.salt" : "nutriscore.display.sodium");
            addNutrientPartLine(scope, lines, details, "FRUIT_VEGETABLE", "nutriscore.display.percfruitsandveg");
            addNutrientPartLine(scope, lines, details, "PSACNS", "nutriscore.display.nspfibre");
            addNutrientPartLine(scope, lines, details, "FIBTG", "nutriscore.display.aoacfibre");
            if (details.hasProteinScore) {
                addNutrientPartLine(scope, lines, details, "PRO-", "nutriscore.display.protein");
            }
        }

        if (details.nonNutritiveSugars && details.nonNutritiveSugars.length > 0) {
            appendTooltipLine(lines, scope.msg("nutriscore.display.nns", details.nonNutritiveSugars.join(",")));
        }

        return lines.join("\n");
    }

    function addNutrientPartLine(scope, lines, details, partKey, labelKey) {
        if (!details.parts) {
            return;
        }
        var part = details.parts[partKey];
        if (part) {
            appendTooltipLine(lines, scope.msg(labelKey, valueOrBlank(part.lowerValue), valueOrBlank(part.value), valueOrBlank(part.upperValue), valueOrBlank(part.score)));
        }
    }

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:ecoScoreDetails"],
        renderer: function(oRecord, data, label, scope) {
            var itemData = oRecord.getData("itemData");
            return renderEcoScore(scope, itemData);
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:nutrientProfilingDetails"],
        renderer: function(oRecord, data, label, scope) {
            var itemData = oRecord.getData("itemData");
            return renderNutrientScore(scope, itemData);
        }
    });

    /** Value of a property of the row, null when the datagrid did not extract it. */
    function scoreRowProp(oRecord, name) {
        var itemData = oRecord.getData("itemData");
        return itemData && itemData[name] ? itemData[name].value : null;
    }

    /** Property of the definition the score points to, null when it is not extracted. */
    function scoreDefProp(oRecord, name) {
        var itemData = oRecord.getData("itemData");
        var target = itemData ? itemData["dt_bcpg_rslScoreDef"] : null;
        if (!target || !target[0] || !target[0]["itemData"] || !target[0]["itemData"][name]) {
            return null;
        }
        return target[0]["itemData"][name].value;
    }

    function isManualScore(oRecord) {
        var isManual = scoreRowProp(oRecord, "prop_bcpg_rslIsManual");
        return isManual === true || isManual === "true";
    }

    /**
     * The breakdown of a score entered by hand is only rewritten around the entry by the next
     * formulation: until then the row, not the breakdown, holds the verdict to draw.
     */
    function withManualVerdict(details, scoreClass, value) {
        if (!details.manual) {
            details.computedClass = details["class"];
            details.computedValue = details.value;
            details.manual = true;
        }
        details["class"] = scoreClass;
        details.value = value;
        return details;
    }

    /**
     * A score entered by hand carries no breakdown: its badge is rebuilt from the verdict
     * of the row and the scale of its definition, otherwise the cell would stay empty.
     */
    function scoreDetailsOrVerdict(oRecord, data) {
        var details = beCPG.util.score.parseDetails(data ? data.value : null);
        var scoreClass = scoreRowProp(oRecord, "prop_bcpg_rslClass");
        var value = scoreRowProp(oRecord, "prop_bcpg_rslValue");

        if (details) {
            return isManualScore(oRecord) ? withManualVerdict(details, scoreClass, value) : details;
        }

        if ((scoreClass === null || scoreClass === "") && (value === null || value === "")) {
            return null;
        }

        return {
            code: scoreDefProp(oRecord, "prop_bcpg_scoreDefCode"),
            scale: scoreDefProp(oRecord, "prop_bcpg_scoreDefScale"),
            unit: scoreDefProp(oRecord, "prop_bcpg_scoreDefUnit"),
            "class": scoreClass,
            value: value,
            parts: []
        };
    }

    // Generic score of the score framework: the rendering is driven by the scale carried
    // by the normalized detail, so a new score needs no renderer of its own.
    // Score column of the score list: a mark and its axes read as a tree, like the composition
    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:rslScoreDef"],
        renderer: function(oRecord, data, label, scope, z, zz, elCell) {
            var itemData = oRecord.getData("itemData");
            var depth = itemData && itemData["prop_bcpg_depthLevel"] ? itemData["prop_bcpg_depthLevel"].value : 0;
            var padding = depth * 25;
            var tr = scope.widgets.dataTable.getTrEl(elCell);
            var toggle = "";

            if (depth) {
                Dom.addClass(tr, "mtl-level-" + depth);
            }

            if (false === itemData["isLeaf"]) {
                var open = itemData["open"];
                toggle = '<div id="group_' + (open ? "expanded" : "collapsed") + '_' + oRecord.getData("nodeRef")
                    + '" style="margin-left:' + padding + 'px;" class="onCollapsedAndExpanded">'
                    + '<a href="#" class="' + scope.id + '-action-link"><span class="gicon ggroup-'
                    + (open ? "expanded" : "collapsed") + '"></span></a></div>';
                Dom.addClass(tr, "mtl-" + (open ? "expanded" : "collapsed"));
            } else if (true === itemData["isLeaf"]) {
                // a score standing on its own is not a leaf of anything, it stays flush left
                if (depth) {
                    padding += 25;
                }
                Dom.addClass(tr, "mtl-leaf");
            }

            return toggle + '<span style="margin-left:' + padding + 'px;">'
                + Alfresco.util.encodeHTML(data.displayValue) + "</span>";
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:rslDetails"],
        renderer: function(oRecord, data, label, scope) {
            if (!beCPG.util.score) {
                return "";
            }

            var details = scoreDetailsOrVerdict(oRecord, data);
            if (!details) {
                return "";
            }

            var badge = beCPG.util.score.renderBadge(details, scope, oRecord.getData("nodeRef"));

            // the error log has no column of its own, it shows as the warning pictogram
            var error = scoreRowProp(oRecord, "prop_bcpg_rslErrorLog");
            if (error) {
                badge = '<span class="lcl-formulated-error" title="' + Alfresco.util.encodeHTML(error) + '">' + badge + "</span>";
            }

            return '<div class="score-badge-cell">' + badge + "</div>";
        }
    });

    // Category of a score: the value of the product property its definition names, a list key
    // such as "Beverages", shown in the language of the user when the bundle names it.
    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:rslCategory"],
        renderer: function(oRecord, data) {
            var value = data && data.value ? data.value.toString() : "";
            if (!value) {
                return "";
            }

            var key = "score.category." + value;
            var label = Alfresco.util.message(key);
            return Alfresco.util.encodeHTML(label !== key ? label : (data.displayValue || value));
        }
    });

    /** Decimals a score figure is shown with: the REP amounts are computed to the fourth decimal of a euro cent */
    var SCORE_FRACTION_DIGITS = 6;

    /** Significant digits kept to clear the noise of floating point arithmetic */
    var SCORE_NOISE_FREE_PRECISION = 12;

    // Value of a score and points of a score threshold: shown as computed and stored, not rounded to
    // the four decimals of the grid, so that a contribution of 0,03625 EUR does not read 0,0362.
    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:rslValue", "bcpg:stlPoints"],
        renderer: function(oRecord, data) {
            if (!data || data.value === null || typeof data.value === "undefined" || data.value === "") {
                return "";
            }
            var num = parseFloat(data.value);
            if (isNaN(num)) {
                return Alfresco.util.encodeHTML(data.displayValue || data.value.toString());
            }
            num = parseFloat(num.toPrecision(SCORE_NOISE_FREE_PRECISION));
            return Alfresco.util.encodeHTML(num.toLocaleString(beCPG.util.getJSLocale(), { maximumFractionDigits: SCORE_FRACTION_DIGITS }));
        }
    });

    // Logos of a score: the row carries the image, the class alone would say little.
    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:sblClass"],
        renderer: function(oRecord, data, label, scope) {
            var nodeRef = oRecord.getData("nodeRef");
            var verdict = Alfresco.util.encodeHTML(data && data.value ? data.value.toString() : "");

            if (!nodeRef) {
                return verdict;
            }

            // the file name is not extracted by the grid, the content endpoint does without it
            var url = Alfresco.constants.PROXY_URI_RELATIVE + "api/node/content/" + nodeRef.replace(":/", "");

            return '<span class="score-badge"><img class="score-badge-img" src="' + url + '" alt="' + verdict
                + '" onerror="this.style.display=\'none\';" /></span> ' + verdict;
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["cm:cmobject_bcpg:allergenListVolSources", "cm:cmobject_bcpg:allergenListInVolSources", "bcpg:irlIng", "bcpg:irlSources"],
        renderer: function(oRecord, data, label, scope) {
            if (data.metadata == "ing") {
                if (data.value) {
                    return '<span class="' + data.metadata + ' node-' + data.value + '" data-noderef="' + data.value + '">'
                        + '<a class="' + INGLISTING_INFO_EVENTCLASS + '" title="' + (scope.msg("link.title.details") || "Details") + '" href="#" style="text-decoration: none;">'
                        + Alfresco.util.encodeHTML(data.displayValue) + '</a></span>';
                }
                return '<span class="' + data.metadata + '" >' + Alfresco.util.encodeHTML(data.displayValue) + '</span>';
            }
            return '<span class="' + data.metadata + '" ><a href="' + beCPG.util.entityURL(data.siteId, data.value) + '">'
                + Alfresco.util.encodeHTML(data.displayValue) + '</a></span>';
        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:rclReqType", "bcpg:filReqType", "ecm:culReqType"],
        renderer: function(oRecord, data, label, scope) {
            if (data.value != null && data.value.length > 0) {
                return '<span class="reqType' + data.value + '">' + Alfresco.util.encodeHTML(scope.msg("data.reqtype." + data.value.toLowerCase())) + '</span>';
            }
            return Alfresco.util.encodeHTML(data.displayValue);
        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["ecm:rlRevisionType", "ecm:culRevision"],
        renderer: function(oRecord, data, _label, scope) {

            if (data.value != null) {
                if (oRecord.getData("itemData")["prop_ecm_culReqError"]) {
                    var error = oRecord.getData("itemData")["prop_ecm_culReqError"].value;
                    if (error != null) {
                        return '<span class="lcl-formulated-error" title="' + Alfresco.util.encodeHTML(error) + '">'
                            + scope.msg("data.revisiontype." + data.value.toLowerCase()) + '</span>';
                    }
                }
                return scope.msg("data.revisiontype." + data.value.toLowerCase());

            }
            return Alfresco.util.encodeHTML(data.displayValue);

        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["qa:slControlPoint", "qa:clControlPoint"],
        renderer: function(_oRecord, data, _label, _scope) {
            var url = beCPG.util.entityURL(data.siteId, data.value);
            return '<span class="controlPoint"><a href="' + url + '">' + Alfresco.util.encodeHTML(data.displayValue) + '</a></span>';

        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["qa:stockList"],
        renderer: function(_oRecord, data, _label, scope) {
            var url = scope._buildCellUrl(data);
            if (scope.datalistMeta && scope.datalistMeta.name.indexOf("WUsed") > -1) {
                url = beCPG.util.entityURL(data.siteId, data.value);
            }
            return '<span class="' + data.metadata + '"><a href="' + url + '">' + Alfresco.util.encodeHTML(data.displayValue) + '</a></span>';

        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bp:pubChannelListChannel"],
        renderer: function(_oRecord, data, _label, scope) {
            if (scope.datalistMeta && scope.datalistMeta.name.indexOf("WUsed") > -1) {
                return '<span class="' + data.metadata + '"><a href="' + beCPG.util.entityURL(data.siteId, data.value) + '">'
                    + Alfresco.util.encodeHTML(data.displayValue) + '</a></span>';
            }
            return '<span class="' + data.metadata + '">' + Alfresco.util.encodeHTML(data.displayValue) + '</span>';

        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bp:pubChannelError", "bp:pubChannelListError"],
        renderer: function(oRecord, data, ___label__, scope, _z, _zz, _elCell, oColumn) {
            if (!data || !data.value) {
                return "";
            }

            var strValue = String(data.value);

            var rowId = (oRecord && oRecord.getData("nodeRef"))
                ? oRecord.getData("nodeRef")
                : Alfresco.util.generateDomId();

            var uid = "pce-"
                + rowId.replace(/[^a-zA-Z0-9_-]/g, "_")
                + "-"
                + String(oColumn.key).replace(/[^a-zA-Z0-9_-]/g, "_");

            var encodedValue = Alfresco.util.encodeHTML(strValue);

            var firstLine = strValue.split("\n")[0].trim();
            if (firstLine.length > 40) {
                firstLine = firstLine.substring(0, 40) + "\u2026";
            }
            var encodedFirst = Alfresco.util.encodeHTML(firstLine);

            var panelId = uid + "-panel";
            var codeId  = uid + "-code";

            var copyMessage = Alfresco.util.encodeHTML(
                scope.msg("message.copy-to-clipboard.success")
            ).replace(/\\/g, "\\\\").replace(/'/g, "\\'");

            var toggleScript =
                "var p=document.getElementById('" + panelId + "');" +
                "if(p.style.display==='none'){" +
                "p.style.display='block';" +
                "}else{" +
                "var el=document.getElementById('" + codeId + "');" +
                "var illValue=el?el.innerHTML:'';" +
                "var plainValue=el?el.textContent:'';" +
                "var listener=function(e){" +
                "e.clipboardData.setData('text/html',illValue);" +
                "e.clipboardData.setData('text/plain',plainValue);" +
                "e.preventDefault();" +
                "};" +
                "document.addEventListener('copy',listener);" +
                "document.execCommand('copy');" +
                "document.removeEventListener('copy',listener);" +
                "Alfresco.util.PopupManager.displayMessage({text:'" + copyMessage + "'});" +
                "YAHOO.Bubbling.fire('scopedActiveDataListChanged');" +
                "p.style.display='none';" +
                "}";

            return '<div>' +
                '<a href="#" class="theme-color-2 error"' +
                ' onclick="' + toggleScript + ' return false;">' +
                    encodedFirst +
                '</a>' +
                '<div id="' + panelId + '" class="pub-channel-panel" style="display:none;">' +
                    '<div class="yui-g info pub-channel-info">' +
                        '<pre id="' + codeId + '" class="pub-channel-code"' +
                        ' onclick="' + toggleScript + ' return false;"' +
                        ' style="cursor:pointer;">' +
                            encodedValue +
                        '</pre>' +
                    '</div>' +
                '</div>' +
            '</div>';
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["qa:clCharacts"],
        renderer: function(_oRecord, data, _label, _scope) {
            return '<span class="' + data.metadata + '">' + Alfresco.util.encodeHTML(data.displayValue) + '</span>';
        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["ecm:wulTargetItem"],
        renderer: function(oRecord, data, label, scope) {

            var url = beCPG.util.entityURL(data.siteId, data.value);

            return '<span class="' + data.metadata + '" ' + '>' + (url != null ? '<a href="' + url + '">' : '') + Alfresco.util.encodeHTML(data.displayValue) + (url != null ? '</a>' : '') + '</span>';
        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "cm:name",
        renderer: function(oRecord, data, label, scope) {

            var type = oRecord.getData("itemType");

            var title = null;
            if (data && data.value) {
                var itemData = oRecord.getData("itemData");
                if (type == "bcpg:labelingRuleList" && itemData && itemData["prop_cm_title"] && itemData["prop_cm_title"].value != null) {
                    title = itemData["prop_cm_title"].value;
                }

                if (!title || !title.trim()) {
                    title = data.value;
                }
            }


            if (type && type.split(":").length > 1) {
                var metadata = type.split(":")[1];

                if (metadata) {
                    var entityUrl = beCPG.util.entityURL(oRecord.getData("siteId"), oRecord.getData("nodeRef"), type, null, "View-properties");

                    if (entityUrl) {
                        return '<span class="' + metadata + '" ><a class="theme-color-1" href="' + entityUrl + '">' + Alfresco.util.encodeHTML(title) + '</a></span>';
                    }
                }
            }

            return Alfresco.util.encodeHTML(title);
        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["qa:clState", "qa:slSampleState", "qa:qcState"],
        renderer: function(oRecord, data, label, scope) {
            if (data.value != null) {
                if (data.value == "Compliant") {
                    return '<span class="green">' + Alfresco.util.encodeHTML(data.displayValue) + '</span>';
                } else if (data.value == "NonCompliant") {
                    return '<span class="red">' + Alfresco.util.encodeHTML(data.displayValue) + '</span>';
                }

            }
            return Alfresco.util.encodeHTML(data.displayValue);
        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:productState", "bcpg:supplierState", "bcpg:clientState", "bcpg:documentState",
            "bcpg:productCollectionState", "ecm:ecoState", "qa:batchState", "qa:ncState", "qa:qcState"],
        renderer: function(oRecord, data, label, scope) {
            if (data.value != null && data.value !== "") {
                return '<span class="product-state entity-' + data.value + '">'
                    + Alfresco.util.encodeHTML(data.displayValue) + '</span>';
            }
            return Alfresco.util.encodeHTML(data.displayValue);
        }

    });

    // The components of a composite packaging material are indented under it (#38305). A material
    // line can also be unfolded into the packagings and components bringing it, rows the
    // repository computes on demand and that are no item of the list (#38156).
    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["pack:packMaterial_pack:pmlMaterial"],
        renderer: function(oRecord, data, label, scope, z, zz, elCell) {

            var padding = 0;
            var toogleGroupButton = null;
            var itemData = oRecord.getData("itemData");
            var tr = scope.widgets.dataTable.getTrEl(elCell);
            var depthLevel = itemData["prop_bcpg_depthLevel"];

            if (depthLevel && depthLevel.value) {
                padding = (depthLevel.value - 1) * 25;

                Dom.addClass(tr, "mtl-level-" + depthLevel.value);
            }

            if (false === itemData["isLeaf"]) {
                var state = itemData["open"] ? "expanded" : "collapsed";
                toogleGroupButton = '<div id="group_' + state + '_' + oRecord.getData("nodeRef") + '" style="margin-left:' + padding
                    + 'px;" class="onCollapsedAndExpanded" ><a href="#" class="' + scope.id + '-action-link"><span class="gicon ggroup-'
                    + state + '"></span></a></div>';
                Dom.addClass(tr, "mtl-" + state);

            } else if (true === itemData["isLeaf"]) {
                padding += 25;

                Dom.addClass(tr, "mtl-leaf");
            }

            if ("materialSource" === oRecord.getData("itemType")) {
                Dom.addClass(tr, "material-source");
            }

            return '<div class="mtl-label">' + (toogleGroupButton != null ? toogleGroupButton : '') + '<span class="' + (data.metadata || "") + '" '
                + (toogleGroupButton == null && padding != 0 ? 'style="margin-left:' + padding + 'px;"' : '') + '>'
                + Alfresco.util.encodeHTML(data.displayValue) + '</span></div>';
        }

    });

    // The packaging level of a material line reads as a badge, each level under its own pictogram:
    // the item itself, the inner pack, the case and the pallet (#38156).
    var PACKAGING_LEVEL_ICONS = {
        Primary: '<rect x="2.5" y="2.5" width="7" height="7" rx="1"/>',
        Inner: '<rect x="1.5" y="1.5" width="9" height="9" rx="1"/><rect x="4.5" y="4.5" width="3" height="3"/>',
        Secondary: '<rect x="1.5" y="3.5" width="9" height="7"/><path d="M1.5 6.5h9M6 3.5v3"/>',
        Tertiary: '<rect x="2.5" y="1.5" width="7" height="5.5"/><path d="M1 9h10M2.5 9v1.5M6 9v1.5M9.5 9v1.5"/>'
    };

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["pack:pmlLevel"],
        renderer: function(oRecord, data) {
            if (!data || !data.value) {
                return "";
            }
            var icon = PACKAGING_LEVEL_ICONS[data.value];

            return '<span class="packaging-level packaging-level-' + Alfresco.util.encodeHTML(data.value) + '">'
                + (icon ? '<svg viewBox="0 0 12 12" width="12" height="12" fill="none" stroke="currentColor" stroke-width="1.2" aria-hidden="true">'
                    + icon + '</svg>' : '')
                + Alfresco.util.encodeHTML(data.displayValue) + '</span>';
        }

    });

    // Packaging components carry their hierarchy on a free-text column, so none of the
    // association renderers above applies and the rows used to be drawn flat even though
    // the level and the parent were stored (#34468).
    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["pack:pclComponent", "pack:splComponent"],
        renderer: function(oRecord, data, label, scope, z, zz, elCell) {

            var padding = 0;
            var toogleGroupButton = null;
            var tr = scope.widgets.dataTable.getTrEl(elCell);
            var depthLevel = oRecord.getData("itemData")["prop_bcpg_depthLevel"];

            if (depthLevel && depthLevel.value) {
                padding = (depthLevel.value - 1) * 25;

                Dom.addClass(tr, "mtl-level-" + depthLevel.value);
            }

            if (false === oRecord.getData("itemData")["isLeaf"]) {
                toogleGroupButton = '<div id="group_' + (oRecord.getData("itemData")["open"] ? "expanded" : "collapsed") + '_' + oRecord.getData("nodeRef") + '" style="margin-left:' + padding
                    + 'px;" class="onCollapsedAndExpanded" ><a href="#" class="' + scope.id + '-action-link"><span class="gicon ggroup-'
                    + (oRecord.getData("itemData")["open"] ? "expanded" : "collapsed") + '"></span></a></div>';
                Dom.addClass(tr, "mtl-" + (oRecord.getData("itemData")["open"] ? "expanded" : "collapsed"));

            } else if (true === oRecord.getData("itemData")["isLeaf"]) {
                padding += 25;

                Dom.addClass(tr, "mtl-leaf");
            }

            return (toogleGroupButton != null ? toogleGroupButton : '') + '<span class="' + (data.metadata || "") + '" '
                + (toogleGroupButton == null && padding != 0 ? 'style="margin-left:' + padding + 'px;"' : '') + '>'
                + Alfresco.util.encodeHTML(data.displayValue) + '</span>';
        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:allergen", "bcpg:ing", "bcpg:geoOrigin", "bcpg:bioOrigin", "bcpg:geo", "bcpg:microbio", "bcpg:organo", "bcpg:listValue"
            , "bcpg:linkedSearchAssociation"],
        renderer: function(oRecord, data, label, scope) {
            var url = null;
            if (scope.datalistMeta && scope.datalistMeta.name.indexOf("WUsed") > -1) {
                url = beCPG.util.entityURL(data.siteId, data.value);
            }

            if (oRecord.getData("itemData")["prop_bcpg_depthLevel"] != null) {
                var padding = depthIndent(oRecord, 25);
                return '<span class="' + data.metadata + '" style="margin-left:' + padding + 'px;">' + (url != null ? '<a href="' + url + '">' : '')
                    + Alfresco.util.encodeHTML(data.displayValue) + (url != null ? '</a>' : '') + '</span>';
            }

            return '<span class="' + data.metadata + '" >' + (url != null ? '<a href="' + url + '">' : '') + Alfresco.util.encodeHTML(data.displayValue) + (url != null ? '</a>' : '') + '</span>';
        }

    });




    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "bcpg:physicoChem",
        renderer: function(oRecord, data, label, scope) {

            var url = null;
            if (scope.datalistMeta && scope.datalistMeta.name.indexOf("WUsed") > -1) {
                url = beCPG.util.entityURL(data.siteId, data.value);
            }

            var title = "";
            var cssClass = data.metadata;
            var isFormulated = oRecord.getData("itemData")["prop_bcpg_physicoChemIsFormulated"].value;
            var error = extractErrorMessage(oRecord.getData("itemData")["dt_bcpg_reqCtrlList"], "Physicochem");
            if (error) {
                cssClass = "physicoChem-formulated-error";
                title = Alfresco.util.encodeHTML(error);
            } else if (isFormulated) {
                cssClass = "physicoChem-formulated";
            }

            if (oRecord.getData("itemData")["prop_bcpg_depthLevel"] != null) {
                var padding = depthIndent(oRecord, 25);
                return '<span class="' + cssClass + '" style="margin-left:' + padding + 'px;" title="' + title + '">'
                    + (url != null ? '<a href="' + url + '">' : '') + Alfresco.util.encodeHTML(data.displayValue)
                    + (url != null ? '</a>' : '') + '</span>';
            }

            return '<span class="' + cssClass + '" title="' + title + '">' + (url != null ? '<a href="' + url + '">' : '') + Alfresco.util.encodeHTML(data.displayValue) + (url != null ? '</a>' : '') + '</span>';
        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "bcpg:nut",
        renderer: function(oRecord, data, label, scope) {

            var url = null;
            if (scope.datalistMeta && scope.datalistMeta.name.indexOf("WUsed") > -1) {
                url = beCPG.util.entityURL(data.siteId, data.value);
            }

            var title = "";
            var cssClass = data.metadata;
            if (oRecord.getData("itemData")["prop_bcpg_nutListIsFormulated"]) {
                var message = extractErrorMessage(oRecord.getData("itemData")["dt_bcpg_reqCtrlList"], "Nutrient");
                if (message) {
                    cssClass = "nut-formulated-error";
                    title = Alfresco.util.encodeHTML(message);
                } else if (oRecord.getData("itemData")["prop_bcpg_nutListIsFormulated"].value) {
                    cssClass = "nut-formulated";
                }
            }

            if (oRecord.getData("itemData")["prop_bcpg_depthLevel"] != null) {
                var padding = depthIndent(oRecord, 25);
                return '<span class="' + cssClass + '" style="margin-left:' + padding + 'px;" title="' + title + '">'
                    + (url != null ? '<a href="' + url + '">' : '') + Alfresco.util.encodeHTML(data.displayValue)
                    + (url != null ? '</a>' : '') + '</span>';
            }

            return '<span class="' + cssClass + '" title="' + title + '">' + (url != null ? '<a href="' + url + '">' : '') + Alfresco.util.encodeHTML(data.displayValue) + (url != null ? '</a>' : '') + '</span>';
        }

    });



    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:nutListValue", "bcpg:nutListMini", "bcpg:nutListMaxi", "bcpg:nutListValuePrepared", "bcpg:nutListValuePerServing"
            , "bcpg:nutListReductionValue", "bcpg:nutListReferenceValue"],
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {
            var ret = "";

            var unit = oRecord._oData.itemData.prop_bcpg_nutListUnit ? oRecord._oData.itemData.prop_bcpg_nutListUnit.value : null
            if (oColumn.field == "prop_bcpg_nutListValuePrepared" && oRecord._oData.itemData.prop_bcpg_nutListUnitPrepared != null
                && oRecord._oData.itemData.prop_bcpg_nutListUnitPrepared.value != null) {
                unit = oRecord._oData.itemData.prop_bcpg_nutListUnitPrepared.value;
            }

            unit = getNutrientCellUnit(scope, oColumn, unit);

            var key = "prop_bcpg_nutListFormulatedValue";

            if (oColumn.field == "prop_bcpg_nutListMini") {
                key = "prop_bcpg_nutListFormulatedMini";
            } else if (oColumn.field == "prop_bcpg_nutListMaxi") {
                key = "prop_bcpg_nutListFormulatedMaxi";
            } else if (oColumn.field == "prop_bcpg_nutListValuePrepared") {
                key = "prop_bcpg_nutListFormulatedValuePrepared";
            } else if (oColumn.field == "prop_bcpg_nutListValuePerServing") {
                key = "prop_bcpg_nutListFormulatedValuePerServing";
            } else if (oColumn.field == "prop_bcpg_nutListReductionValue") {
                key = "prop_bcpg_nutListReductionFormulatedValue";
                unit = "%";
            } else if (oColumn.field == "prop_bcpg_nutListReferenceValue") {
                key = null;
            }

            if (data.value != null) {
                if (unit != null && unit.length > 0) {
                    ret += data.value.toLocaleString(beCPG.util.getJSLocale()) + UNIT_SEPARATOR + unit;
                } else {
                    ret += data.value.toLocaleString(beCPG.util.getJSLocale());
                }
            }



            var formulatedValue = key == null ? null : oRecord.getData("itemData")[key];
            if (formulatedValue != null && formulatedValue.value != null) {
                if (ret.length > 0) {
                    ret += '&nbsp;&nbsp;(' + beCPG.util.exp(formulatedValue.value) + ')';
                } else {
                    if (unit != null && unit.length > 0) {
                        ret += beCPG.util.exp(formulatedValue.value) + UNIT_SEPARATOR + unit;
                    } else {
                        ret += beCPG.util.exp(formulatedValue.value);
                    }
                }
            }
            return ret;
        }

    });


    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:nutListRoundedValue", "bcpg:nutListRoundedValuePrepared"],
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {
            var ret = "";

            if (data.value != null) {

                var key = beCPG.util.getRegulatoryCountryKey(beCPG.util.getContentLocale());
                var jsonData = JSON.parse(data.value);
                if (jsonData && jsonData.v) {
                    if (jsonData.v[key] != null) {
                        var minimumFractionDigits = getDeclaredFractionDigits(jsonData, key, jsonData.v[key]);
                        var declaredValue = key == "US" ? getRegulationValue(jsonData, "vps", key) : jsonData.v[key];
                        if (declaredValue !== null) {
                            ret += renderDeclaredValue(scope, jsonData, key, declaredValue, key == "US" ? 0 : minimumFractionDigits);
                        }

                        var nutName = oRecord._oData.itemData.assoc_bcpg_nutListNut[0].displayValue || '';
                        ret += '<div id="' + NUTDETAILS_ID_PREFIX + oColumn.field + "-" + oRecord.getData("nodeRef") + '" class="nut-details hidden" ><div class="hd">'
                            + Alfresco.util.encodeHTML(nutName) + '</div><div class="bd" >' + renderNutrientDetails(scope, jsonData, key) + '</div></div>';

                        ret += '<span class="node-' + oColumn.field + "-" + oRecord.getData("nodeRef") + '">';
                        var flagStyle = '';
                        if (REGULATIONS_WITHOUT_FLAG.indexOf(key) < 0) {
                            flagStyle = ' style="background-image:url(\'' + getRegulationFlagUrl(key) + '\');background-position:left center;"';
                        }
                        ret += '<a class="show-details ' + NUTDETAILS_EVENTCLASS + '" title="' + scope.msg("link.title.nut-details") + ' (' + key + ')"' + flagStyle + ' href="" >';
                        ret += "&nbsp;";
                        ret += "</a></span>";
                    }
                }
            }

            return ret;

        }
    });

    var nutPanels = [];

    /**
     * Details of a nutrient cell that no popup has been built from yet. Building the popup moves
     * the details out of the cell to the page body, so details still found in the cell come
     * from a new rendering of the grid, after a formulation for instance.
     */
    var findRenderedNutrientDetails = function(owner, panelId) {
        var renderedDetails = Dom.getElementsBy(function(el) {
            return el.id === panelId;
        }, "div", owner.parentNode)[0];
        if (!renderedDetails && !nutPanels[panelId]) {
            renderedDetails = Dom.get(panelId);
        }
        return renderedDetails;
    };

    /**
     * Builds the details popup again from the details rendered in the cell, so that it does not
     * keep showing the values of the previous formulation (#38742).
     */
    var rebuildNutrientDetailsPanel = function(renderedDetails, panelId) {
        if (nutPanels[panelId]) {
            nutPanels[panelId].destroy();
            nutPanels[panelId] = null;
        }
        Dom.removeClass(renderedDetails, "hidden");
        nutPanels[panelId] = Alfresco.util.createYUIPanel(renderedDetails, { draggable: true, width: "auto" });
    };

    /**
     * Shows the details popup of a nutrient cell, built from the latest rendering of the cell.
     */
    var showNutrientDetails = function(owner, panelId) {
        var renderedDetails = findRenderedNutrientDetails(owner, panelId);
        if (renderedDetails) {
            rebuildNutrientDetailsPanel(renderedDetails, panelId);
        }
        if (nutPanels[panelId]) {
            nutPanels[panelId].show();
        }
    };

    YAHOO.Bubbling.addDefaultAction(NUTDETAILS_EVENTCLASS, function(layer, args) {
        var owner = YAHOO.Bubbling.getOwnerByTagName(args[1].anchor, "span");
        if (owner !== null) {
            showNutrientDetails(owner, NUTDETAILS_ID_PREFIX + owner.className.replace("node-", ""));
        }
        return true;
    });


    YAHOO.Bubbling.addDefaultAction(CHARACTDETAILS_EVENTCLASS, function(layer, args) {
        var owner = YAHOO.Bubbling.getOwnerByTagName(args[1].anchor, "span");
        if (owner !== null) {
            var splitted = owner.className.split("#");

            var dt = Alfresco.util.ComponentManager.find({
                name: "beCPG.module.EntityDataGrid"
            })[0];


            var url = Alfresco.constants.URL_SERVICECONTEXT + "modules/entity-charact-details/entity-charact-details" + "?entityNodeRef="
                + dt.options.entityNodeRef + "&itemType="
                + encodeURIComponent(splitted[0].replace("_", ":")) + "&dataListName="
                + encodeURIComponent(dt.datalistMeta.name) + "&dataListItems=workspace://SpacesStore/" + splitted[1];

            dt._showPanel(url, dt.id, null, "60em");

        }
        return true;
    });


    YAHOO.Bubbling.addDefaultAction(INGLISTING_INFO_EVENTCLASS, function(layer, args) {
        var owner = YAHOO.Bubbling.getOwnerByTagName(args[1].anchor, "span");
        if (owner !== null) {
            var nodeRef = owner.getAttribute("data-noderef");
            if (!nodeRef) {
                var match = owner.className.match(/node-([^\s]+)/);
                if (match) {
                    nodeRef = match[1];
                }
            }
            if (nodeRef) {
                var dt = Alfresco.util.ComponentManager.find({
                    name: "beCPG.module.EntityDataGrid"
                })[0];
                if (dt) {
                    var popupId = dt.id + "-ingInfoDetails";
                    var infoDetails = new Alfresco.module.SimpleDialog(popupId);
                    
                    var originalOnTemplateLoaded = infoDetails.onTemplateLoaded;
                    infoDetails.onTemplateLoaded = function(response) {
                        originalOnTemplateLoaded.call(this, response);
                        var dialogEl = Dom.get(this.id + "-dialog") || Dom.get(this.id);
                        var titleEl = Dom.get(this.id + "-dialogTitle") || YAHOO.util.Selector.query(".hd", dialogEl)[0];
                        if (titleEl) {
                            titleEl.innerHTML = dt.msg("link.title.details") || "Details";
                        }
                        var submitBtn = Dom.get(this.id + "-form-submit");
                        var cancelBtn = Dom.get(this.id + "-form-cancel");
                        if (submitBtn) {
                            Dom.setStyle(submitBtn, "display", "none");
                        }
                        if (cancelBtn) {
                            Dom.setStyle(cancelBtn, "display", "none");
                        }
                        var buttonsDiv = YAHOO.util.Selector.query(".bdft", dialogEl)[0];
                        if (buttonsDiv) {
                            Dom.setStyle(buttonsDiv, "display", "none");
                        }
                        var bodyDiv = YAHOO.util.Selector.query(".bd", dialogEl)[0];
                        if (bodyDiv) {
                            Dom.setStyle(bodyDiv, "maxHeight", "60vh");
                            Dom.setStyle(bodyDiv, "overflow", "auto");
                        }
                        if (this.dialog) {
                            this.dialog.show();
                            var dialogY = Dom.getY(dialogEl);
                            if (dialogY !== null) {
                                window.scrollTo(0, dialogY - 50);
                            }
                        }
                    };
                    
                    infoDetails.setOptions({
                        width: "60em",
                        templateUrl: YAHOO.lang.substitute(
                            Alfresco.constants.URL_SERVICECONTEXT
                            + "components/form?popup=true&itemKind={itemKind}&itemId={itemId}&mode={mode}&submitType={submitType}&showCancelButton=true&siteId={siteId}",
                            {
                                itemKind: "node",
                                itemId: nodeRef,
                                mode: "view",
                                submitType: "json",
                                siteId: dt.options.siteId || ""
                            }),
                        actionUrl: null,
                        destroyOnHide: true,
                        doBeforeDialogShow: {
                            fn: function(p_form, p_dialog) {
                                var dialogId = p_dialog.id;
                                Alfresco.util.populateHTML([dialogId + "-dialogTitle", dt.msg("link.title.details") || "Details"]);
                                Dom.addClass(dialogId + "-dialog", "large-dialog");
                            },
                            scope: dt
                        },
                        onSuccess: {
                            fn: function() {
                                Alfresco.util.PopupManager.displayMessage({
                                    text: dt.msg("message.details.success")
                                });
                            },
                            scope: dt
                        },
                        onFailure: {
                            fn: function() {
                                Alfresco.util.PopupManager.displayMessage({
                                    text: dt.msg("message.details.failure")
                                });
                            },
                            scope: dt
                        }
                    }).show();
                }
            }
        }
        return true;
    });


    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:allergenListQtyPerc", "bcpg:allergenRegulatoryThreshold", "bcpg:allergenInVoluntaryRegulatoryThreshold", "bcpg:svhcListQtyPerc"
            , "bcpg:ingListQtyPerc", "bcpg:ingListQtyPercWithYield", "bcpg:ingListQtyPercWithSecondaryYield"
            , "bcpg:lclPercentClaim", "bcpg:lclPercentApplicable"
        ],
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {
            if (data.value != null) {
                var forceUnit = oColumn.forceUnit;

                if (!forceUnit) {
                    forceUnit = "none";
                }

                if (oColumn.hidden) {
                    oColumn.showAfterRender = true;
                }
                var sigFig = 5;

                var unit, qty, isTotal = oRecord.getData("itemType") == "total";
                if (data.value == 0) {
                    // The total row keeps its unit, like the other totals of the row
                    return isTotal ? '<span class="total">0' + UNIT_SEPARATOR + (forceUnit == "ppm" ? "ppm" : "%") + "</span>" : "0";
                } else if ((Math.abs(data.value) < 0.01 && forceUnit != "perc") || forceUnit == "ppm") {
                    qty = data.value * 10000;
                    unit = UNIT_SEPARATOR + "ppm";
                } else {
                    qty = data.value;
                    unit = UNIT_SEPARATOR + "%";
                }

                if (isTotal) {
                    return '<span class="total">' + beCPG.util.sigFigs(qty, 7).toLocaleString(beCPG.util.getJSLocale(), { maximumFractionDigits: 20 }) + unit + "</span>";
                }

                if (oColumn.numberFormat) {
                    return beCPG.util.formatNumber(oColumn.numberFormat, qty) + unit;
                }

                return Alfresco.util.encodeHTML(beCPG.util.sigFigs(qty, sigFig).toLocaleString(beCPG.util.getJSLocale(), { maximumFractionDigits: 20 }) + unit);
            }
            return "";
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["", "bcpg:regulatoryResult"],
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {
            if (data.value != null && data.displayValue != null) {

                var color = null;

                if (data.value == "PROHIBITED") {
                    color = "rgb(255, 106, 106)";
                } else if (data.value == "PERMITTED") {
                    color = "rgb(190, 229, 84)";
                } else if (data.value == "ERROR") {
                    color = "orange";
                }

                if (color) {
                    elCell.style = 'background-color:' + color + ';';
                }

                return Alfresco.util.encodeHTML(data.displayValue);

            }
            return "";
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:profitability"],
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {
            if (data.value === null || typeof data.value === "undefined" || data.value === "") {
                return "";
            }

            var num = parseFloat(data.value);

            var text = data.displayValue != null ? data.displayValue.toString() : "" + data.value;
            if (!isNaN(num) && text.indexOf("%") < 0) {
                text += UNIT_SEPARATOR + "%";
            }

            if (isNaN(num)) {
                return Alfresco.util.encodeHTML(text);
            }

            var cssClass = num < 0 ? "red" : (num > 0 ? "green" : "");

            return '<span class="' + cssClass + '">' + Alfresco.util.encodeHTML(text) + '</span>';
        }
    });


    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "bcpg:cost",
        renderer: function(oRecord, data, label, scope) {

            var url = null;
            if (scope.datalistMeta && scope.datalistMeta.name.indexOf("WUsed") > -1) {
                url = beCPG.util.entityURL(data.siteId, data.value);
            }

            var title = "";
            var cssClass = data.metadata;

            if (oRecord.getData("itemData")["prop_bcpg_costListIsFormulated"]) {
                var message = extractErrorMessage(oRecord.getData("itemData")["dt_bcpg_reqCtrlList"], "Cost");
                if (message) {
                    cssClass = "cost-formulated-error";
                    title = Alfresco.util.encodeHTML(message);
                } else if (oRecord.getData("itemData")["prop_bcpg_costListIsFormulated"].value) {
                    cssClass = "cost-formulated";
                }
            }

            if (oRecord.getData("itemData")["prop_bcpg_depthLevel"] != null) {
                var padding = depthIndent(oRecord, 25);
                return '<span class="' + cssClass + '" style="margin-left:' + padding + 'px;" title="' + title + '">'
                    + (url != null ? '<a href="' + url + '">' : '') + Alfresco.util.encodeHTML(data.displayValue)
                    + (url != null ? '</a>' : '') + '</span>';
            }

            return '<span class="' + cssClass + '" title="' + title + '">' + (url != null ? '<a href="' + url + '">' : '') + Alfresco.util.encodeHTML(data.displayValue) + (url != null ? '</a>' : '') + '</span>';
        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "bcpg:lca",
        renderer: function(oRecord, data, label, scope) {

            var url = null;
            if (scope.datalistMeta && scope.datalistMeta.name.indexOf("WUsed") > -1) {
                url = beCPG.util.entityURL(data.siteId, data.value);
            }

            var title = "";
            var cssClass = data.metadata;

            if (oRecord.getData("itemData")["prop_bcpg_lcaListIsFormulated"]) {
                var message = extractErrorMessage(oRecord.getData("itemData")["dt_bcpg_reqCtrlList"], "Lca");
                if (message) {
                    cssClass = "lca-formulated-error";
                    title = Alfresco.util.encodeHTML(message);
                } else if (oRecord.getData("itemData")["prop_bcpg_lcaListIsFormulated"].value) {
                    cssClass = "lca-formulated";
                }
            }

            if (oRecord.getData("itemData")["prop_bcpg_depthLevel"] != null) {
                var padding = depthIndent(oRecord, 25);
                return '<span class="' + cssClass + '" style="margin-left:' + padding + 'px;" title="' + title + '">'
                    + (url != null ? '<a href="' + url + '">' : '') + Alfresco.util.encodeHTML(data.displayValue)
                    + (url != null ? '</a>' : '') + '</span>';
            }

            return '<span class="' + cssClass + '" title="' + title + '">' + (url != null ? '<a href="' + url + '">' : '') + Alfresco.util.encodeHTML(data.displayValue) + (url != null ? '</a>' : '') + '</span>';
        }

    });


    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "bcpg:dynamicCharactValue",
        renderer: function(oRecord, data, label, scope) {
            if (data.value != null) {
                var error = oRecord.getData("itemData")["prop_bcpg_dynamicCharactErrorLog"].value;
                if (error == null) {
                    var color = oRecord.getData("itemData")["prop_bcpg_dynamicCharactGroupColor"].value;
                    if (!color) {
                        color = "000000";
                    }
                    // backward compatibility
                    if (color.indexOf("#") < 0) {
                        color = '#' + color;
                    }

                    if (data.value.indexOf && data.value.indexOf("\"comp\":") > -1) {
                        var json = JSON.parse(data.value);
                        if (json) {


                            var ret = "", i = 0, refValue = null, className, currValue = null;
                            json.comp.sort(function(a, b) {
                                if (a.name == null) {
                                    return -1;
                                } else if (b.name == null) {
                                    return 1;
                                }
                                return a.name.localeCompare(b.name);
                            });

                            for (i = 0; i < json.comp.length; i++) {
                                if (json.comp[i].value) {
                                    if (i == 0) {
                                        refValue = beCPG.util.sigFigs(parseFloat(json.comp[i].value), 4);
                                        ret += '<span style="color:' + color + ';">' + beCPG.util.formatNumber(NUMBER_FORMAT, json.comp[i].value)
                                            + '</span>';
                                    } else {
                                        currValue = beCPG.util.sigFigs(parseFloat(json.comp[i].value), 4);
                                        if (currValue != Number.NaN && refValue != Number.NaN) {
                                            if (refValue == currValue) {
                                                className = "dynaCompEquals";
                                            } else {
                                                className = (refValue < currValue) ? "dynaCompIncrease" : "dynaCompDecrease";
                                            }
                                        } else {
                                            className = "dynaCompNone";
                                        }
                                        ret += '<span  class="' + className + '" >(<a title="' + json.comp[i].name + '" href="'
                                            + beCPG.util.entityURL(json.comp[i].siteId, json.comp[i].nodeRef, json.comp[i].itemType)
                                            + '">' + beCPG.util.formatNumber(NUMBER_FORMAT, json.comp[i].value) + '</a>)</span>';
                                    }
                                }
                            }
                            return ret;
                        }
                    }

                    if (data.displayValue != null && data.displayValue.indexOf("@html") == 0) {
                        return data.displayValue.replace("@html", "");
                    }

                    return '<span style="color:' + color + ';">' + Alfresco.util.encodeHTML(data.displayValue) + '</span>';
                }

                return '<span class="dyna' + data.value.replace("#", "") + '" title="' + Alfresco.util.encodeHTML(error) + '">'
                    + Alfresco.util.encodeHTML(error.substring(0, 7)) + '</span>';
            }
            return Alfresco.util.encodeHTML(data.displayValue);
        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "bcpg:nrErrorLog",
        renderer: function(oRecord, data, label, scope) {
            if (data.value != null) {
                return '<span class="notificationError">' + Alfresco.util.encodeHTML(data.value) + '</span>';
            }
            return "";
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "bcpg:labelClaim",
        renderer: function(oRecord, data, label, scope) {

            if (scope.datalistMeta && scope.datalistMeta.name.indexOf("WUsed") > -1) {
                var url = beCPG.util.entityURL(data.siteId, data.value);
                return '<span class="' + data.metadata + '">' + (url != null ? '<a href="' + url + '">' : '') + Alfresco.util.encodeHTML(data.displayValue) + (url != null ? '</a>' : '') + '</span>';
            }

            var isFormulated = oRecord.getData("itemData")["prop_bcpg_lclIsFormulated"] != null
                ? oRecord.getData("itemData")["prop_bcpg_lclIsFormulated"].value : false;
            if (isFormulated) {
                var error = extractErrorMessage(oRecord.getData("itemData")["dt_bcpg_reqCtrlList"], "Labelclaim");
                if (error) {
                    return '<span class="lcl-formulated-error" title="' + Alfresco.util.encodeHTML(error) + '">'
                        + Alfresco.util.encodeHTML(data.displayValue) + '</span>';
                }
                var description = oRecord.getData("itemData")["dt_bcpg_lclLabelClaim"][0]["itemData"]["prop_cm_description"] != null
                    ? oRecord.getData("itemData")["dt_bcpg_lclLabelClaim"][0]["itemData"]["prop_cm_description"].displayValue : "";

                return '<span class="lcl-formulated"  title="' + Alfresco.util.encodeHTML(description) + '">'
                    + Alfresco.util.encodeHTML(data.displayValue) + '</span>';

            }

            return '<span>' + Alfresco.util.encodeHTML(data.displayValue) + '</span>';
        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "bcpg:rclReqMessage",
        renderer: function(oRecord, data, label, scope) {

            if (scope.datalistMeta && scope.datalistMeta.name.indexOf("WUsed") > -1) {
                return data.displayValue;
            } else {
                var reqType = oRecord.getData("itemData")["prop_bcpg_rclReqType"].value;
                var reqProducts = oRecord.getData("itemData")["prop_bcpg_rclSourcesV2"];
                var html = "";
                html += '<div class="rclReq-details">';
                if (reqType) {
                    html += '   <div class="icon" ><span class="reqType' + reqType + '" title="' +
                        Alfresco.util.encodeHTML(scope.msg("data.reqtype." + reqType.toLowerCase())) + '">&nbsp;</span></div>';
                }
                html += '      <div class="rclReq-title">' + Alfresco.util.encodeHTML(data.displayValue) + '</div>';
                html += '      <div class="rclReq-content"><ul>';

                if (reqProducts) {
                    for (var i in reqProducts) {
                        var product = reqProducts[i], pUrl = beCPG.util.entityURL(product.siteId, product.value);

                        if (product.metadata.indexOf("finishedProduct") != -1 || product.metadata.indexOf("semiFinishedProduct") != -1) {
                            pUrl = beCPG.util.entityURL(product.siteId, product.value, null, null, "compoList");
                        } else if (product.metadata.indexOf("packagingKit") != -1) {
                            pUrl = beCPG.util.entityURL(product.siteId, product.value, null, null, "packagingList");
                        }

                        if (pUrl) {
                            pUrl += "&bcPath=true&bcList=" + scope.datalistMeta.name;
                        }

                        html += '<li><span class="' + product.metadata + '" ><a href="' + pUrl + '">'
                            + Alfresco.util.encodeHTML(product.displayValue) + '</a></span></li>';

                    }
                }
                + '</ul></div>';
                html += '   </div>';
                html += '   <div class="clear"></div>';
                html += '</div>';

                return html;
            }
        }

    });





    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "bcpg:dynamicCharactTitle",
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {

            var title = null;
            if (data.displayValue != null) {
                title = oRecord.getData("itemData")["prop_cm_title"].value;
                if (title == null || title.length == 0) {
                    title = data.displayValue;
                }
            }

            var column = oRecord.getData("itemData")["prop_bcpg_dynamicCharactColumn"].value;

            if (column != null && column.length > 0) {

                // Shown only once the switch of the card toolbar asks for them (formulation-view.js)
                if (!Dom.hasClass(scope.id + BODY_SUFFIX, SHOW_DYNAMIC_COLUMNS_CLASS)) {
                    Dom.addClass(elCell.parentNode.parentNode, "hidden");
                }

                return "<b>" + Alfresco.util.encodeHTML(title) + "</b>";
            }

            return Alfresco.util.encodeHTML(title);
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "bcpg:lrLocales",
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {
            if (data.value != null) {

                if (oColumn.hidden) {
                    oColumn.showAfterRender = true;
                }
                if (oColumn.label == "") {
                    oColumn.showAfterRenderSize = 16;
                }

                var country = data.value[0];

                if (country.indexOf("_") > 0) {
                    country = country.split("_")[1].toLowerCase();
                }

                return '<img  title="' + scope.msg('locale.name.' + data.value[0]) + '" src="' + Alfresco.constants.URL_RESCONTEXT + '/components/images/flags/' + country + '.png" />';
            }
            return "";
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "bcpg:dynamicCharactGroupColor",
        renderer: function(oRecord, data, label, scope) {
            var color = oRecord.getData("itemData")["prop_bcpg_dynamicCharactGroupColor"].value;
            if (!color) {
                color = "000000";
            }
            // backward compatibility
            if (color.indexOf("#") < 0) {
                color = '#' + color;
            }
            return '<div style="background-color:' + color
                + ';width:15px;height:15px;border: 1px solid; border-radius: 5px;margin-left:15px;"></div></div>';
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "bcpg:dynamicCharactColumn",
        renderer: function(oRecord, data, label, scope) {

            if (data.value != null && data.value.length > 0) {
                var title = oRecord.getData("itemData")["prop_cm_title"].value;
                if (title == null || title.length == "") {
                    title = oRecord.getData("itemData")["prop_bcpg_dynamicCharactTitle"].value;
                }

                YAHOO.Bubbling.fire("columnRenamed", {
                    columnId: "prop_" + data.value,
                    label: title
                });
            }

            return null;
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:variantColumn1", "bcpg:variantColumn2", "bcpg:variantColumn3", "bcpg:variantColumn4", "bcpg:variantColumn5"],
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {

            if (data.value != null) {
                if (oColumn.label == "") {
                    var columnLabel = scope.msg("becpg.forms.variant") + " " + label.charAt(label.length - 1);
                    YAHOO.Bubbling.fire("columnRenamed", {
                        columnId: "prop_" + label.replace(":", "_"),
                        label: columnLabel
                    });
                    Dom.removeClass(elCell.parentNode, "yui-dt-hidden");
                }
                if (scope.datalistMeta.name == "nutList") {
                    return beCPG.util.sigFigs(data.value, 3).toLocaleString(beCPG.util.getJSLocale());
                }
                return data.displayValue;
            }
            return "";
        }
    });

    YAHOO.Bubbling.on("onDatalistColumnsReady", function(layer, args) {
        var obj = args[1];
        if (obj != null) {
            if (obj.entityDatagrid.entity && obj.entityDatagrid.entity.compareWithEntities
                && obj.entityDatagrid.entity.compareWithEntities.length > 0) {

                var scope = obj.entityDatagrid;
                var oColumn = scope.widgets.dataTable.getColumn("prop_bcpg_compareWithDynColumn");
                if (oColumn != null) {
                    var precColumn = obj.entityDatagrid.widgets.dataTable.getColumn(oColumn.getKeyIndex() - 1);
                    var ind = "";
                    scope.entity.compareWithEntities.sort(function(a, b) {
                        return a.name.localeCompare(b.name);
                    });

                    for (var j = 0, jj = scope.entity.compareWithEntities.length; j < jj; j++) {
                        ind += "'";
                        var compareWithEntity = scope.entity.compareWithEntities[j];
                        scope.widgets.dataTable.insertColumn({
                            key: "dynCompareWith-" + compareWithEntity.nodeRef,
                            label: "<span title='" + compareWithEntity.name + "' >" + precColumn.label + ind + "</span>",
                            className: precColumn.className ? precColumn.className : "",
                            sortable: true,
                            editor: scope.rendererHelper.getCellEditor(scope, {
                                dataType: "double",
                                mandatory: true,
                                fieldRef: precColumn.getField()
                            }, scope.options.saveFieldUrl),
                            formatter: function(elCell, oR, oC, oData) {
                                if (oData != null) {
                                    elCell.innerHTML = oData.displayValue;
                                }
                                return null;
                            }
                        }, oColumn.getKeyIndex() + j + 1);
                    }
                }
            }
        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "bcpg:compareWithDynColumn",
        renderer: function(oRecord, data, label, scope, z, zz, elCell, oColumn) {
            if (data.value != null && data.value.indexOf && data.value.indexOf("\"comp\":") > -1) {
                var json = JSON.parse(data.value);
                if (json) {

                    var numberFormat = NUMBER_FORMAT;
                    var qtyColumn = scope.widgets.dataTable.getColumn("prop_bcpg_compoListQtySubFormula");

                    if (qtyColumn.numberFormat) {
                        numberFormat = qtyColumn.numberFormat;
                    }


                    for (var i = 0; i < json.comp.length; i++) {
                        if (json.comp[i].value) {

                            var newColumn = scope.widgets.dataTable.getColumn("dynCompareWith-" + json.comp[i].nodeRef);
                            scope.widgets.dataTable.updateCell(oRecord, newColumn, {
                                value: json.comp[i].value,
                                displayValue: beCPG.util.formatNumber(numberFormat, json.comp[i].value),
                                itemNodeRef: json.comp[i].itemNodeRef
                            }, false);
                        }
                    }
                }
            }
            return null;
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "bcpg:variantIds",
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {
            var variants = data.value, isInDefault = !variants || variants.length < 1;

            if (data.value != null && data.value.length > 0) {

                if (oColumn.hidden) {
                    oColumn.showAfterRender = true;
                }
                if (oColumn.label == "") {
                    oColumn.showAfterRenderSize = 16;
                }
            }

            if (isInDefault) {
                return "<span  class='variant-common'>&nbsp;</span>";
            }

            var cssClass = "variant"
            var style = "";

            if (data.metadata != null) {
                var splitted = data.metadata.split(",")[0].split("#");
                cssClass = splitted[0];

                if (splitted.length > 0) {
                    var variantColor = "#" + splitted[1];
                    if (cssClass != "variant-default" && variantColor != null && variantColor.length > 0) {
                        style = "style=\"background-color:" + variantColor + "\"";
                    }
                }
            }
            if (oColumn.label != "") {
                return "<span " + style + " title=\"" + data.displayValue + "\" class='" + cssClass + "'>&nbsp;</span>&nbsp;" + data.displayValue;
            }

            return "<span " + style + " title=\"" + data.displayValue + "\" class='" + cssClass + "'>&nbsp;</span>";
        }

    });


    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:startEffectivity", "bcpg:endEffectivity"],
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {


            if (scope.options.extraDataParams != null && scope.options.extraDataParams.indexOf("effectiveFilterOn=" + (!oColumn.hidden)) > 0) {
                if (oColumn.hidden) {
                    oColumn.showAfterRender = true;
                } else {
                    oColumn.hideAfterRender = true;
                }
            }

            if (label == "bcpg:startEffectivity") {
                var now = new Date();
                var past = false;
                var future = false;
                var startEffectivity = data.value;
                var endEffectivity = oRecord.getData("itemData")["prop_bcpg_endEffectivity"];

                if (startEffectivity != null && now.getTime() < Alfresco.util.fromISO8601(startEffectivity).getTime()) {
                    future = true;
                }

                if (!future && endEffectivity != null && endEffectivity.value != null && now.getTime() > Alfresco.util.fromISO8601(endEffectivity.value).getTime()) {
                    past = true;
                }

                if (past || future) {
                    var elTr = scope.widgets.dataTable.getTrEl(elCell);
                    if (past) {
                        Dom.setStyle(elTr, 'background-color', "#ffebee");
                    } else {
                        Dom.setStyle(elTr, 'background-color', "#e8f5e9");
                    }
                    Dom.setStyle(elTr, "opacity", "0.5");
                }
            }

            if (data.value != null) {
                return Alfresco.util.formatDate(data.value, "shortDate");
            }
            return "";
        }
    });



    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "pack:labelingPosition",
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {
            if (data.value != null) {
                if (oColumn.hidden) {
                    oColumn.showAfterRender = true;
                }
                if (oColumn.label == "") {
                    oColumn.showAfterRenderSize = 16;
                }
                return "<span title=\"" + data.displayValue + "\" class='labeling-aspect'>&nbsp;</span>";
            }
            return "";
        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "bcpg:entityDataListState",
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {
            if (data.value != null) {
                if (oRecord._oData.itemData.prop_bcpg_entityDataListState && oRecord._oData.itemData.prop_bcpg_entityDataListState.value == "Valid") {
                    if (oColumn.hidden) {
                        oColumn.showAfterRender = true;
                    }
                    if (oColumn.label == "") {
                        oColumn.showAfterRenderSize = 16;
                    }
                    Dom.removeClass(elCell.parentNode, "yui-dt-hidden");
                    return "<span class='locked'></span>";
                }
            }
            return "";
        }
    });

    /**
     * Tells whether an empty reworked label can be started from the generated one: the line has a
     * generated label and the page is the labeling view, which handles the action (#38976).
     */
    var canReworkLabel = function(oRecord) {
        var generatedLabel = oRecord.getData("itemData")["prop_bcpg_illValue"];
        return beCPG.component.LabelingView != null && generatedLabel != null && generatedLabel.value != null;
    };

    /**
     * Writes the button that starts the reworked label from the generated one, in place of the
     * "No labels" card.
     *
     * @param actionId {String} the id read by the labeling view: html id, node and field
     * @param scope {object} the datagrid
     * @return {String} the HTML of the button
     */
    var renderReworkLabelButton = function(actionId, scope) {
        return '<span id="' + actionId + '" class="reworkIllManualValue"><a href="#" title="'
            + Alfresco.util.encodeHTML(scope.msg("label.labelling.rework.title")) + '" class="labeling-rework">'
            + Alfresco.util.encodeHTML(scope.msg("label.labelling.rework")) + '</a></span>';
    };

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:illValue", "bcpg:illManualValue"],
        renderer: function(oRecord, data, label, scope) {

            var html = '', displayValue = data.displayValue,
                htmlId = "id-" + oRecord._sId, suffix = "bcpg_illValue",
                editPermission = oRecord.getData().permissions.userAccess.edit,
                dirAttribute = '';

            if (label == "bcpg:illManualValue" && data.value == null && editPermission && canReworkLabel(oRecord)) {
                return renderReworkLabelButton(htmlId + "#" + oRecord._oData.nodeRef + "#" + label, scope);
            }

            if (data.value != null) {
                if (data.displayValue == null || data.displayValue == "") {
                    displayValue = "<i>" + scope.msg("label.labelling.available") + "</i>";
                }
            } else {
                if (data.displayValue == null || data.displayValue == "") {
                    displayValue = "<i>" + scope.msg("label.labelling.empty") + "</i>";
                }
            }

            // The label falls back to another language when it has no value in the content language,
            // so the browser takes the direction from the text itself rather than from the user locale.
            if (data.displayValue != null && data.displayValue != "" && beCPG.util.getContentTextDirection() == "rtl") {
                dirAttribute = ' dir="auto"';
            }

            html += '<div class="note rounded"><div id="' + htmlId + suffix + '"' + dirAttribute + ' > ' + displayValue + '</div>';

            var nodeRef = oRecord._oData.nodeRef;
            html += '<div class="labeling-action-container">';

            if (label == "bcpg:illValue") {


                if (editPermission) {
                    html += '<span id="' + htmlId + "#" + nodeRef + "#" + label + '" class="copyToIllManualValue"><a href="#" title="' + scope.msg("label.copy.to.illManualValue.title") + '" class="labeling-action copy-to"></a> </span>';
                    html += '<span>&nbsp;</span>';
                }
                html += '<span id="' + htmlId + "#" + nodeRef + "#" + suffix + '" class="onCopyToClipboard"><a href="#" title="' + scope.msg("label.copy.to.clipboard.title") + '" class="labeling-action clipboard"></a> </span>';
                html += '<span>&nbsp;&nbsp;</span>';
            }
            if (label == "bcpg:illManualValue") {
                if (editPermission) {
                    html += '<span id="' + htmlId + "#" + nodeRef + "#" + label + "#false" + '" class="onShowTranslation"><a href="#" title="' + scope.msg("label.edit.translation.title") + '" class="labeling-action edit-translation"></a> </span>';
                    html += '<span>&nbsp;</span>';
                }
                html += '<span id="' + htmlId + "#" + nodeRef + "#" + label + "#diff-bcpg:illValue" + '" class="onShowTranslation"><a href="#" title="' + scope.msg("label.show.diff.title") + '" class="labeling-action show-diff"></a> </span>';
                html += '<span>&nbsp;&nbsp;</span>';

            }


            if (data.value != null) {
                html += '<span id="' + htmlId + "#" + nodeRef + "#" + label + "#true" + '" class="onShowTranslation"><a href="#" title="' + scope.msg("label.show.translation.title") + '" class="labeling-action show-translation" ></a></span>';
                html += '</div>';
            }


            html += '</div>';
            return html;
        }

    });


    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["ecm:cclSourceValue", "ecm:cclTargetValue"],
        renderer: function(oRecord, data, label, scope) {
            if (data.displayValue != null && data.displayValue.length > 0) {
                return data.displayValue;
            }
            return "";
        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["ecm:wulLink"],
        renderer: function(oRecord, data, label, scope) {
            var additionalProps = Object.entries(oRecord.getData("itemData")["dt_ecm_wulLink"][0].itemData);

            var ret = [];

            var columns = null;

            for (var i = 0; i < scope.datalistColumns.length; i++) {
                if (scope.datalistColumns[i].name == "ecm:wulLink" && scope.datalistColumns[i].type == "entity") {
                    columns = scope.datalistColumns[i].columns;
                    break;
                }
            }
			
            for (var i = 0; i < additionalProps.length; i++) {
                var propName = additionalProps[i][0];
                var propValue = additionalProps[i][1];
                var label = null;
                if (propName.startsWith("prop_")) {
                    if (propValue && propValue.displayValue) {
                        for (var j = 0; j < columns.length; j++) {
                            if (columns[j].name == propName.replace("prop_", "").replace("_", ":")) {
                                label = columns[j].label;
                                break;
                            }
                        }
						
                        ret.push(label + ": " + propValue.displayValue);
                    }
                }
            }

            return ret.join(", ");
        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "boolean_bcpg:lrIsActive",
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {
            if (oColumn.hidden) {
                oColumn.showAfterRender = true;
            }
            if (oColumn.label == "") {
                oColumn.showAfterRenderSize = 16;
            }
            if (data.value) {
                return "<span  class='rule-enabled'>&nbsp;</span>";
            }
            return "<span  class='rule-disabled'>&nbsp;</span>";
        }
    });


    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:dynamicCharactColumn1", "bcpg:dynamicCharactColumn2", "bcpg:dynamicCharactColumn3", "bcpg:dynamicCharactColumn4",
            "bcpg:dynamicCharactColumn5", "bcpg:dynamicCharactColumn6", "bcpg:dynamicCharactColumn7", "bcpg:dynamicCharactColumn8",
            "bcpg:dynamicCharactColumn9", "bcpg:dynamicCharactColumn10"],
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {


            if (!oColumn.numberFormat) {
                oColumn.numberFormat = NUMBER_FORMAT;
            }

            if (oRecord.getData("itemData")["isMultiLevel"]) {

                var parts = oRecord.getData("itemData")["path"].split("/");
                var lastPart = parts[parts.length - 1];

                if (scope.subCompCache != null && scope.subCompCache["idx_" + oColumn.getKeyIndex() + lastPart] != null) {
                    return scope.subCompCache["idx_" + oColumn.getKeyIndex() + lastPart];
                }
                if (scope.subCache != null && scope.subCache["idx_" + oColumn.getKeyIndex()] != null) {
                    for (var j = 0; j < scope.subCache["idx_" + oColumn.getKeyIndex()].length; j++) {
                        var path = scope.subCache["idx_" + oColumn.getKeyIndex()][j].path;
                        if (path == oRecord.getData("itemData")["path"] && isDefined(scope.subCache["idx_" + oColumn.getKeyIndex()][j].value)) {
                            return beCPG.util.formatNumber(oColumn.numberFormat, scope.subCache["idx_" + oColumn.getKeyIndex()][j].value);
                        }
                    }
                }
                return "";
            }

            if (data.value && data.value.indexOf && data.value.indexOf("\"comp\":") > -1) {
                var json = JSON.parse(data.value);
                if (json) {
                    var ret = "", z = 0, refValue = null, className, currValue = null;
                    json.comp.sort(function(a, b) {
                        if (a.name == null) {
                            return -1;
                        } else if (b.name == null) {
                            return 1;
                        }
                        return a.name.localeCompare(b.name);
                    });
                    var refTab = [];
                    for (z = 0; z < json.comp.length; z++) {
                        var compareItem = json.comp[z];
                        if (compareItem) {
                            if (isDefined(compareItem.value)) {
                                if (z == 0) {
                                    refValue = beCPG.util.sigFigs(parseFloat(compareItem.value), 4);
                                    ret += '<span>' + beCPG.util.formatNumber(oColumn.numberFormat, compareItem.value) + '</span>';
                                } else {
                                    ret += extractComparison(refValue, compareItem, oColumn);
                                }
                            }
                            if (compareItem.sub) {
                                if (!scope.subCompCache) {
                                    scope.subCompCache = [];
                                }
                                for (var cx = 0; cx < compareItem.sub.length; cx++) {
                                    var subItem = compareItem.sub[cx];
                                    if (z == 0) {
                                        refTab[cx] = subItem.value;
                                    } else {
                                        var value = refTab[cx];
                                        var compValue = '<span>' + beCPG.util.formatNumber(oColumn.numberFormat, value) + '</span>';
                                        value = beCPG.util.sigFigs(parseFloat(compareItem.value), 4);
                                        compValue += extractComparison(value, subItem, oColumn);

                                        var parts = subItem.path.split("/");
                                        var lastPart = parts[parts.length - 1];
                                        scope.subCompCache["idx_" + oColumn.getKeyIndex() + lastPart] = compValue;
                                    }
                                }
                            }
                        }
                    }
                    return ret;
                }
            }

            if (data.value != null) {
                if (!oRecord.getData("itemData")["isMultiLevel"]) {
                    if (data.value.indexOf && data.value.indexOf("\"sub\":") > -1) {
                        var json = JSON.parse(data.value);
                        if (json) {
                            if (!scope.subCache) {
                                scope.subCache = [];
                            }
                            scope.subCache["idx_" + oColumn.getKeyIndex()] = json.sub;
                            if (isDefined(json.value)) {
                                return beCPG.util.formatNumber(oColumn.numberFormat, json.value);
                            }
                            return "";
                        }

                    }
                }
                if (data.value != null) {
                    return beCPG.util.formatNumber(oColumn.numberFormat, data.value);
                }
            }
            return "";

        }

    });

    // A computed value of 0 is a value to display: test null and undefined, not truthiness
    function isDefined(value) {
        return value !== null && value !== undefined;
    }

    function extractComparison(refValue, comparisonItem, oColumn) {
        var currValue = beCPG.util.sigFigs(parseFloat(comparisonItem.value), 4);
        var className = null;
        if (currValue != Number.NaN && refValue != Number.NaN) {
            if (refValue == currValue) {
                className = "dynaCompEquals";
            } else {
                className = (refValue < currValue) ? "dynaCompIncrease" : "dynaCompDecrease";
            }
        } else {
            className = "dynaCompNone";
        }
        return '<span  class="' + className + '" >(<a title="' + comparisonItem.name + '" href="'
            + beCPG.util.entityURL(comparisonItem.siteId, comparisonItem.nodeRef, comparisonItem.itemType) + '">'
            + beCPG.util.formatNumber(oColumn.numberFormat, comparisonItem.value) + '</a>)</span>';
    }

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "bcpg:compoListQty",
        renderer: function(oRecord, data, label, scope) {
            var qty = "";
            if (data.value != null) {
                var unit = "";
                if (Alfresco.constants.JS_LOCALE == "en_US") {
                    var absValue = Math.abs(data.value * 2.204622622);
                    var compoUnit = oRecord.getData("itemData")["prop_bcpg_compoListUnit"] != null ?
                        oRecord.getData("itemData")["prop_bcpg_compoListUnit"].value : "";
                    if ((absValue < 1 && compoUnit != "lb")
                        || compoUnit == "oz") {
                        qty = data.value * 35.27396195;
                        unit = UNIT_SEPARATOR + "oz";
                    } else {
                        qty = data.value * 2.204622622;
                        unit = UNIT_SEPARATOR + "lb";
                    }
                } else {
                    var absValue = Math.abs(data.value);
                    if (absValue < 0.0000001) {
                        qty = data.value * 1000000000;
                        unit = UNIT_SEPARATOR + "µg";
                    } else if (absValue < 0.0001) {
                        qty = data.value * 1000000;
                        unit = UNIT_SEPARATOR + "mg";
                    } else if (absValue < 1) {
                        qty = data.value * 1000;
                        unit = UNIT_SEPARATOR + "g";
                    } else if (absValue > 1000) {
                        qty = data.value / 1000;
                        unit = UNIT_SEPARATOR + "t";
                    } else {
                        qty = data.value;
                        unit = UNIT_SEPARATOR + "kg";
                    }
                }

                qty = beCPG.util.sigFigs(qty, 4).toLocaleString(beCPG.util.getJSLocale()) + unit;
            }

            return Alfresco.util.encodeHTML(qty);
        }
    });



    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:instruction"],
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {
            if (data.value != null && data.value.length > 0) {
                if (oColumn.label == "") {

                    if (oColumn.hidden) {
                        oColumn.showAfterRender = true;
                    }
                    if (oColumn.label == "") {
                        oColumn.showAfterRenderSize = 16;
                    }

                    // Strip the tags until none is left: one pass can rebuild a tag from the pieces of another
                    var title = data.displayValue.replace(/&nbsp;/gi, " "), previous;
                    do {
                        previous = title;
                        title = title.replace(/<(?:.|\n)*?>/gm, '');
                    } while (title !== previous);

                    return "<span title=\"" + title.replace(/\n/gm, " ").replace(/[<>"]/gm, "")
                        + "\" class='instructions'>&nbsp;</span>";
                } else {
                    return data.displayValue;
                }

            }
            return "";
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:glopValue"],
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {
            if (data && data.value != null && data.value.length > 0) {
                var glopValue = JSON.parse(data.value);

                if (glopValue.status == "optimal") {
                    return "<span style=\"color:green\">" + glopValue.value + "</span>";
                } else if (glopValue.status == "suboptimal") {
                    return "<span style=\"color:orange\">" + glopValue.value + "</span>";
                }
            }

            return "";
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:lclComments"],
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {
            if (data.mltextHasValue === true) {
                var displayValue = data.displayValue;
                if (displayValue == null || displayValue === "") {
                    displayValue = "<i>" + scope.msg("label.information.available") + "</i>";
                }

                var htmlId = "id-" + oRecord._sId;
                var nodeRef = oRecord._oData.nodeRef;
                var html = displayValue;
                html += '<span class="labeling-action-container">';
                html += '<span id="' + htmlId + "#" + nodeRef + "#" + label + "#true" + '" class="onShowTranslation">'
                    + '<a href="#" title="' + scope.msg("label.show.translation.title") + '" class="labeling-action show-translation"></a>'
                    + '</span>';
                html += "</span>";
                return html;
            }
            return "";
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "cm:cmobject_bcpg:lclMissingLabelClaims",
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {

            var missingSources = oRecord.getData("itemData")["assoc_bcpg_lclMissingLabelClaims"];

            //only put text on first result
            if (data.value != null && data.value.length > 0 && missingSources.length > 0 && i == 0) {
                var description = scope.msg("becpg.forms.help.lclMissingSources", missingSources.length);
                var tooltip = "";

                for (var source in missingSources) {
                    tooltip += missingSources[source].displayValue + "\n";

                }

                var tooltipText = scope.msg("becpg.forms.help.lclMissingSources.list", tooltip);

                return "<span class=\"lcl-formulated-error\" title=\"" + tooltipText + "\">" + description + "</span>";
            }
            return "";
        }
    });

    function extractErrorMessage(reqCtrlList, rclDataType) {

        var errorMessage = "";

        if (reqCtrlList) {
            for (var i in reqCtrlList) {
                var reqCtrl = reqCtrlList[i];

                var type = reqCtrl["itemData"]["prop_bcpg_rclDataType"];

                if (type && type.value == rclDataType && reqCtrl["itemData"]["prop_bcpg_rclReqMessage"]) {
                    errorMessage += reqCtrl["itemData"]["prop_bcpg_rclReqMessage"].value;

                    var sources = reqCtrl["itemData"]["prop_bcpg_rclSourcesV2"];

                    if (sources && sources.length > 0) {
                        errorMessage += ": ";
                        for (var index in sources) {
                            if (index >= 5) {
                                errorMessage += "...";
                            } else {
                                var source = sources[index];
                                if (index == 0) {
                                    errorMessage += source.displayValue;
                                } else {
                                    errorMessage += ("," + source.displayValue);
                                }
                            }
                        }
                    }
                }
            }
        }

        return errorMessage;
    }

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "bcpg:compoListVolume",
        renderer: function(oRecord, data, label, scope) {

            var qty = "";
            if (data.value != null) {
                var unit = "";
                if (data.value < 1) {
                    qty = data.value * 1000;
                    unit = UNIT_SEPARATOR + "mL";
                } else {
                    qty = data.value;
                    unit = UNIT_SEPARATOR + "L";
                }

                qty = beCPG.util.sigFigs(qty, 4).toLocaleString(beCPG.util.getJSLocale()) + unit;
            }

            return Alfresco.util.encodeHTML(qty);
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:compoListDeclType", "bcpg:packagingListPkgLevel"],
        renderer: function(oRecord, data, label, scope) {
            if (data.displayValue != null) {
                var msgKey = "data." + label.replace(":", "_").toLowerCase() + "." + data.displayValue.toLowerCase(), msgValue = scope.msg(msgKey);
                if (msgKey != msgValue) {
                    return Alfresco.util.encodeHTML(msgValue);
                }
            }
            return Alfresco.util.encodeHTML(data.displayValue);
        }
    });


    /**
     * Renders the completion gauge and the forbidden alerts counter of a product.
     *
     * @param oRecord {object} the datagrid record
     * @param data {object} the cell data holding the scores JSON
     * @param scope {object} the datagrid
     * @param i {number} the column index
     * @param localRequirements {boolean} true when the requirements are carried by the scores
     * @return {string} the HTML of the cell
     */
    var renderProductNotificationsCell = function(oRecord, data, scope, i, localRequirements) {
        var nodeRef = oRecord.getData("nodeRef"),
            scoreData = null,
            html = '';

        if (data.value) {
            try {
                scoreData = JSON.parse(data.value);
            } catch (e) {
                // error parsing
            }
        }

        if (scoreData) {
            var containerId = 'product-notifications-' + nodeRef.replace(/[:/]/g, '-') + '-' + i;

            html += '<div class="product-notifications" ><div id="' + containerId + '" class="flat-button product-notifications-container" ' +
                'data-node-ref="' + nodeRef + '" ' +
                'data-list="' + (scope.datalistMeta ? scope.datalistMeta.name : '') + '"></div></div>';

            setTimeout(function() {
                var container = document.getElementById(containerId);
                if (container && !container._productNotificationsInit) {
                    container._productNotificationsInit = true;

                    var toolbar = Alfresco.util.ComponentManager.find({
                        name: "beCPG.component.ProductListToolbar"
                    })[0];

                    var productNotifications = new beCPG.component.ProductNotifications(containerId);
                    productNotifications.setOptions({
                        entityNodeRef: nodeRef,
                        list: scope.datalistMeta ? scope.datalistMeta.name : '',
                        containerDiv: container,
                        scores: scoreData,
                        localRequirements: localRequirements
                    });

                    if (toolbar && toolbar.msg) {
                        productNotifications.msg = function(arg1, arg2, arg3, arg4) {
                            return toolbar.msg(arg1, arg2, arg3, arg4);
                        }
                    }
                }
            }, 10);
        }

        return html;
    };

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:entityScore"],
        renderer: function(oRecord, data, label, scope, i) {
            return renderProductNotificationsCell(oRecord, data, scope, i, false);
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["ecm:culEntityScore"],
        renderer: function(oRecord, data, label, scope, i) {
            return renderProductNotificationsCell(oRecord, data, scope, i, true);
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:regulatoryUsageRef"],
        renderer: function(oRecord, data, label, scope) {

            var url;

            if (data.displayValue) {
                var usages = oRecord.getData("itemData")["dt_bcpg_regulatoryUsageRef"];
                var countries = oRecord.getData("itemData")["dt_bcpg_regulatoryCountries"];
                if (oRecord.getData("itemData")["prop_bcpg_regulatoryRecipeId"]) {
                    var recipeId = oRecord.getData("itemData")["prop_bcpg_regulatoryRecipeId"].value;
                }
                if (usages && countries) {
                    var countriesParam = "";
                    for (var i in countries) {
                        var country = countries[i];
                        countriesParam += ("&countries=" + country.itemData["prop_bcpg_regulatoryCode"].value);
                    }
                    for (var i in usages) {
                        var usage = usages[i];
                        if (usage.nodeRef == data.value) {
                            var usageID = usage.itemData["prop_bcpg_regulatoryId"].value;
                            if (recipeId) {
                                url = "https://formula.decernis.com/recipes-analysis/analyze?recipe=" + recipeId + "&moduleId=1&removeRecipe=false&usage=" + usageID + countriesParam;
                            }
                        }
                    }
                }
            }

            return (url != null ? '<a href="' + url + '">' : '') + Alfresco.util.encodeHTML(data.displayValue);
        }
    });

    var REGULATORY_LABEL_SEPARATOR = " :: ",
        REGULATORY_MODULE_LABELS = ["COSMETIC", "FOOD"],
        CITATION_WEB_ADDRESS = /^(.*?)\s*<(https?:\/\/[^\s<>]+)>$/i;

    /**
     * Renders one part of a regulatory text written as "<usage> :: <text>". The module name the regulatory
     * service writes when it has no usage label is left out; a citation ending with "<http(s) address>"
     * shows its label as a link to that address.
     *
     * @param part {string} the part of the text
     * @param isCitation {boolean} true for a citation
     * @return {string} the HTML of the part
     */
    var renderRegulatoryTextPart = function(part, isCitation) {
        var separator = part.indexOf(REGULATORY_LABEL_SEPARATOR),
            usage = separator < 0 ? "" : part.substring(0, separator),
            text = separator < 0 ? part : part.substring(separator + REGULATORY_LABEL_SEPARATOR.length),
            html = isCitation ? renderCitationText(text) : Alfresco.util.encodeHTML(text);

        if (usage === "" || REGULATORY_MODULE_LABELS.indexOf(usage) >= 0) {
            return html;
        }
        return "<b>" + Alfresco.util.encodeHTML(usage) + "</b> : " + html;
    };

    /**
     * @param text {string} a citation, possibly ending with its web address between angle brackets
     * @return {string} the HTML of the citation, its label linked to its http or https address
     */
    var renderCitationText = function(text) {
        var match = CITATION_WEB_ADDRESS.exec(text);
        if (!match) {
            return Alfresco.util.encodeHTML(text);
        }
        return '<a href="' + Alfresco.util.encodeHTML(match[2]) + '" target="_blank" rel="noopener noreferrer">'
            + Alfresco.util.encodeHTML(match[1] || match[2]) + '</a>';
    };

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:irlCitation", "bcpg:irlRestrictionLevels", "bcpg:irlResultIndicator", "bcpg:irlUsages", "bcpg:irlPrecautions"],
        renderer: function(oRecord, data, label, scope) {

            if (data.displayValue) {
                var parts = data.displayValue.split(";;");
                var displayedData = "";
                for (var i in parts) {
                    var part = parts[i];
                    if (label != "bcpg:irlUsages") {
                        part = renderRegulatoryTextPart(part, label == "bcpg:irlCitation");
                    }
                    displayedData += "- " + part;
                    if (i != parts.length - 1) {
                        displayedData += "<br>";
                    }
                }
                return displayedData;
            }
            return Alfresco.util.encodeHTML(data.displayValue);
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:nutListGDAPerc"],
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {

            var percentValue = data.value;
            var nutColor = null;
            var key = beCPG.util.getRegulatoryCountryKey(beCPG.util.getContentLocale());
            var jsonData = null;

            if (oRecord.getData("itemData")["prop_bcpg_nutListRoundedValue"]
                && oRecord.getData("itemData")["prop_bcpg_nutListRoundedValue"].value != null) {
                jsonData = JSON.parse(oRecord.getData("itemData")["prop_bcpg_nutListRoundedValue"].value);
            }

            // Outside the EU, the % of the daily value comes from the regulation of the content language (#36630)
            var useRegulationDailyValue = key !== "EU" && jsonData !== null && jsonData.gda && jsonData.gda[key] != null;
            if (useRegulationDailyValue) {
                percentValue = jsonData.gda[key];
            }

            if (oRecord.getData("itemData")["dt_bcpg_nutListNut"] &&
                oRecord.getData("itemData")["dt_bcpg_nutListNut"].length > 0) {
                nutColor = oRecord.getData("itemData")["dt_bcpg_nutListNut"][0].color;
            }


            if (percentValue !== null && percentValue > 0 && nutColor != null && nutColor !== undefined) {


                var additionalProps = oRecord.getData("itemData")["dt_bcpg_nutListNut"][0].itemData;
                var nutValue = oRecord.getData("itemData")["prop_bcpg_nutListValue"].displayValue;
                var gda = additionalProps.prop_bcpg_nutGDA.value;
                var ul = additionalProps.prop_bcpg_nutUL.value;

                if (jsonData !== null && jsonData.ul && jsonData.ul[key]) {
                    ul = jsonData.ul[key];
                    if (useRegulationDailyValue) {
                        // "ul" of the rounded value holds the daily value of the regulation
                        gda = jsonData.ul[key];
                    }
                }

                var unit = additionalProps.prop_bcpg_nutUnit.displayValue;

                var ulExceeded = false;
                var red = "#F44336";
                var gray = "#cccccc";

                if (nutValue !== null && ul !== null && (nutValue > ul)) {
                    ulExceeded = true;
                    nutColor = red;
                }

                var hexColorSplit = /^#?([a-f\d]{2})([a-f\d]{2})([a-f\d]{2})$/i.exec(nutColor);
                var rgbColor = hexColorSplit ? {
                    r: parseInt(hexColorSplit[1], 16),
                    g: parseInt(hexColorSplit[2], 16),
                    b: parseInt(hexColorSplit[3], 16)
                } : null;

                var emptyBarColor = null;

                //background of unfilled part of progress bar
                if (percentValue < 100) {
                    emptyBarColor = ulExceeded ? red : gray;
                }

                var fontColor = "black";

                if (rgbColor && (rgbColor.r * 0.2126 + rgbColor.g * 0.7152 + rgbColor.b * 0.0722) < 186 && percentValue > 20) {
                    fontColor = "white";
                }

                var gdaReminder = null;
                if (gda != null && unit != null) {
                    gdaReminder = scope.msg("becpg.forms.help.gda-reminder", Number(gda).toLocaleString(beCPG.util.getJSLocale()), UNIT_SEPARATOR + unit);
                }

                var reminderColor = "black";

                if (percentValue > 80 || ulExceeded) {
                    reminderColor = fontColor;
                }

                var percentLabel = toLocaleFixed(percentValue, GDA_PERCENT_DIGITS) + UNIT_SEPARATOR + "%";
                var html = "<div class=\"progress-bar\" " + (emptyBarColor != null ? "style=\"background-color: " + emptyBarColor + ";\" " : "") + " title=\"" + percentLabel + (gdaReminder !== null ? " " + gdaReminder : "") + (ulExceeded ? "\n" + scope.msg("becpg.forms.help.ul-exceeded") : "") + "\";\">";
                if (gdaReminder !== null) {
                    html += "<div class =\"outer-progress-bar\" style=\"float: right; color: " + reminderColor + "\">" + gdaReminder + "</div>";
                }
                html += "<div class =\"inner-progress-bar\" style=\"width: " + Math.min(percentValue, 100) + "%; background-color: " + nutColor + (percentValue < 100 ? ";" : "") + ";\">";
                html += "	<div  style=\"color: " + fontColor + "; white-space: nowrap;\">" + percentLabel + "</div>";
                html += "</div>";
                html += "</div>";


                return html;
            } else if (percentValue !== null && percentValue > 0) {

                if (oColumn.numberFormat) {
                    return beCPG.util.formatNumber(oColumn.numberFormat, percentValue) + UNIT_SEPARATOR + "%";
                }

                return Alfresco.util.encodeHTML(beCPG.util.sigFigs(percentValue, 1).toLocaleString(beCPG.util.getJSLocale()) + UNIT_SEPARATOR + "%");
            } else {
                return "";
            }
        }
    });


    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "mltext_survey:questionLabel",
        renderer: function(oRecord, data, label, scope) {
            if (oRecord.getData("itemData")["prop_bcpg_depthLevel"] != null) {
                var padding = depthIndent(oRecord, 15);
                return '<span class="' + data.metadata + '" style="margin-left:' + padding + 'px;">' + Alfresco.util
                    .encodeHTML(data.displayValue) + '</span>';
            }
            return Alfresco.util.encodeHTML(data.displayValue);

        }

    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: ["bcpg:contactListEmail", "bcpg:supplierAccountRef"],
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {
            var itemData = oRecord.getData("itemData");
            var elTr = scope.widgets.dataTable.getTrEl(elCell);
            var accounts = itemData["assoc_bcpg_supplierAccountRef"];
            var accountMail = accounts != null && accounts.length > 0 ? accounts[0].metadata : "";
            var contactMail = itemData["prop_bcpg_contactListEmail"];
            if (contactMail) {
                contactMail = contactMail.displayValue.toLowerCase();
                if (accountMail != contactMail) {
                    Dom.setStyle(elTr, 'background-color', "rgb(255, 106, 106)");
                } else {
                    Dom.setStyle(elTr, 'background-color', "");
                }
            }
            return Alfresco.util.encodeHTML(data.displayValue);
        }
    });

    YAHOO.Bubbling.fire("registerDataGridRenderer", {
        propertyName: "qa:batchAllocationStockRefs",
        renderer: function(oRecord, data, label, scope, i, ii, elCell, oColumn) {
            var itemData = oRecord.getData("itemData");
            var elTr = scope.widgets.dataTable.getTrEl(elCell);
            var stockRefs = itemData["assoc_qa_batchAllocationStockRefs"];
            if (stockRefs && stockRefs.length > 0) {
                Dom.setStyle(elTr, "opacity", "0.6");
                Dom.setStyle(elTr, "background-color", "#f5f5f5");
            } else {
                Dom.setStyle(elTr, "opacity", "");
                Dom.setStyle(elTr, "background-color", "");
            }
            return data ? Alfresco.util.encodeHTML(data.displayValue) : "";
        }
    });

    YAHOO.Bubbling.on("dirtyDataTable", function(event, args) {
        if (args && args.length > 1 && args[1].column) {
            var field = args[1].column.field;
            if (field == "prop_bcpg_contactListEmail") {
                YAHOO.Bubbling.fire("refreshDataGrids", { updateOnly: true });
            }
        }
    }, this);


}
