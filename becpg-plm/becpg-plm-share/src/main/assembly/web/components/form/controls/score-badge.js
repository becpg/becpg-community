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

/**
 * Renders a computed score from its normalized detail, whatever produced it.
 *
 * The detail follows the ScoreContext format:
 * { code, version, value, unit, class, range, scale, parts: [...], steps: [...] }
 *
 * The badge comes from the repository when the customer uploaded one under
 * /System/ScoreBadges/<code>/, and falls back on the shipped CSS classes otherwise.
 *
 * A scale drawn on the server by a marking template is asked to the repository instead, so
 * that the screen shows the very SVG the report prints; the drawing below is its fallback.
 */
(function() {

    if (typeof beCPG === "undefined" || !beCPG.util) {
        return;
    }

    var LETTER_CLASSES = ["A", "B", "C", "D", "E"];

    /** Wording of the front of pack marks, which name nutrients rather than codes. */
    var NUTRIENT_LABELS = {
        "ENER-KJO": "Energy", "ENER-E14": "Energy", "FAT": "Fat", "FASAT": "Saturates",
        "SUGAR": "Sugars", "NACL": "Salt", "NA": "Sodium", "FATRN": "Trans fat",
        "PRO-": "Protein", "FIBTG": "Fibre"
    };
    var MAX_STARS = 5;

    /**
     * Decimals a figure of a breakdown is shown with when its caller asks for no rounding: the
     * amounts are computed to the fourth decimal of a euro cent, so they show exactly as computed.
     */
    var EXACT_FRACTION_DIGITS = 6;

    /** Significant digits kept to clear the noise of floating point arithmetic, 0.1 + 0.2 showing 0.3 */
    var NOISE_FREE_PRECISION = 12;

    /** Scales a marking template draws on the server, see ScoreMarkingRenderer. */
    var SERVER_MARKING_SCALES = { Traffic: true };

    /**
     * Scores a marking template draws on the server, after the official artwork a customer may
     * have uploaded as a badge of the definition: the drawing only stands in for missing artwork.
     */
    var SERVER_MARKING_CODES = { ECOVADIS: true, ECOBEAUTYSCORE: true, GREENIMPACTINDEX: true };

    /**
     * A marking declares its size in points, which the browser reports as CSS pixels (1pt = 4/3px):
     * scaling back by 3/4 shows one drawing unit per pixel, the scale of the browser drawing.
     */
    var MARKING_ON_LOAD = "if(this.naturalHeight){this.style.height=Math.round(this.naturalHeight*0.75)+'px';}";

    beCPG.util.score = beCPG.util.score || {};

    /**
     * Parses a serialized score detail, returning null when it is absent or invalid.
     */
    function parseDetails(value) {
        if (!value) {
            return null;
        }
        try {
            return typeof value === "string" ? JSON.parse(value) : value;
        } catch (e) {
            return null;
        }
    }

    function isBlank(value) {
        return value === null || typeof value === "undefined" || value === "";
    }

    /**
     * Writes a figure in the language of the user, a decimal comma in French, without trailing zeros.
     * With no decimals given, the figure is shown as computed rather than rounded, so that each line
     * of a breakdown adds up to its total.
     */
    function formatNumber(value, decimals) {
        if (isBlank(value)) {
            return "";
        }
        var num = parseFloat(value);
        if (isNaN(num)) {
            return value.toString();
        }
        var digits = typeof decimals === "number" ? decimals : EXACT_FRACTION_DIGITS;
        num = parseFloat(num.toPrecision(NOISE_FREE_PRECISION));
        if (beCPG.util.getJSLocale) {
            return num.toLocaleString(beCPG.util.getJSLocale(), { maximumFractionDigits: digits });
        }
        return digits > 0 ? num.toFixed(digits).replace(/\.?0+$/, "") : num.toFixed(0);
    }

    /**
     * Wording of a nutrient on a front of pack mark, in the language of the user: the
     * label the threshold carries is the English data value, the code is what is translated.
     */
    function nutrientName(code, fallback) {
        var key = "score.part." + code;
        var translated = Alfresco.util.message(key);
        if (translated !== key) {
            return translated;
        }
        return fallback || NUTRIENT_LABELS[code] || code;
    }

    /**
     * Wording of a Nutri-Score line, its tokens being the bounds of the band the value falls in,
     * the value and the points it gives.
     */
    function nutriScoreLine(key, part) {
        if (!part) {
            return null;
        }
        return Alfresco.util.message(key, null, [formatBound(part.lowerValue), formatBound(part.value),
            formatBound(part.upperValue), formatBound(part.score)]);
    }

    /**
     * Formats a token in the language of the user, as the historical badge did; a bound such as
     * "-Inf" comes as text and is kept as it is.
     */
    function formatBound(value) {
        if (typeof value !== "number") {
            return isBlank(value) ? "" : value.toString();
        }
        return beCPG.util.getJSLocale ? value.toLocaleString(beCPG.util.getJSLocale(), { maximumFractionDigits: 3 }) : formatNumber(value, 3);
    }

    function pushLine(lines, line) {
        if (line !== null) {
            lines.push(line);
        }
    }

    /**
     * Explanation of the Nutri-Score from its own detail, as the historical badge gave it: the
     * negative and the positive components with the thresholds of each, the final score and the
     * bounds of the class (#37232).
     */
    function buildNutriScoreTooltip(source) {
        var parts = source.parts || {};
        var lines = [Alfresco.util.message("nutriscore.display.negative")];

        pushLine(lines, nutriScoreLine("nutriscore.display.energy", parts["ENER-KJO"]));
        pushLine(lines, source.category === "Fats" ? nutriScoreLine("nutriscore.display.totalfat", parts.FAT)
            : nutriScoreLine("nutriscore.display.satfat", parts.FASAT));
        pushLine(lines, nutriScoreLine("nutriscore.display.totalsugar", parts.SUGAR));
        pushLine(lines, nutriScoreLine(source.displaySaltScore ? "nutriscore.display.salt" : "nutriscore.display.sodium", parts.NA));
        if (source.nonNutritiveSugars && source.nonNutritiveSugars.length > 0) {
            lines.push(Alfresco.util.message("nutriscore.display.nns", null, [source.nonNutritiveSugars.join(",")]));
        }

        lines.push("", Alfresco.util.message("nutriscore.display.positive"));
        if (source.hasProteinScore) {
            pushLine(lines, nutriScoreLine("nutriscore.display.protein", parts["PRO-"]));
        }
        pushLine(lines, nutriScoreLine("nutriscore.display.percfruitsandveg", parts.FRUIT_VEGETABLE));
        pushLine(lines, nutriScoreLine("nutriscore.display.nspfibre", parts.PSACNS));
        pushLine(lines, nutriScoreLine("nutriscore.display.aoacfibre", parts.FIBTG));

        lines.push("", Alfresco.util.message("nutriscore.display.finalScore", null,
            [formatBound(source.aScore), formatBound(source.cScore), formatBound(source.nutriScore)]));
        lines.push("", Alfresco.util.message("nutriscore.display.class", null, [formatBound(source.classLowerValue),
            formatBound(source.nutriScore), formatBound(source.classUpperValue), formatBound(source.nutrientClass)]));

        return lines.join("\n");
    }

    /** Scores whose engine detail gives an explanation of its own, by code. */
    var SOURCE_TOOLTIPS = { NUTRISCORE: buildNutriScoreTooltip };

    /**
     * Text summary of a score, shown on hover: the verdict then one line per part, so the
     * breakdown is reachable without opening the detail panel.
     */
    function buildTooltip(details, scope) {
        if (details.source && !details.manual && SOURCE_TOOLTIPS[details.code]) {
            return SOURCE_TOOLTIPS[details.code](details.source);
        }

        var lines = [];
        var header = details.code || "";

        if (!isBlank(details["class"])) {
            header += " : " + details["class"];
        } else if (!isBlank(details.value)) {
            header += " : " + formatNumber(details.value) + (isBlank(details.unit) ? "" : " " + details.unit);
        }
        if (details.manual) {
            header += " (" + manualVerdictLabel(details, scope) + ")";
        }
        if (header) {
            lines.push(header);
        }

        appendTooltipParts(lines, details.parts, scope, false);

        // a score built by successive steps, the Green-Score being the case, carries its
        // breakdown in steps rather than in parts: the hover must show them just the same
        appendTooltipParts(lines, details.steps, scope, true);

        return lines.join("\n");
    }

    /**
     * <p>Appends one line per part to a tooltip.</p>
     *
     * @param lines the lines gathered so far
     * @param parts the parts or the steps of a score
     * @param scope the datagrid, for the wording of the parts
     * @param isStep whether the parts are the steps of the score
     */
    function appendTooltipParts(lines, parts, scope, isStep) {
        for (var i = 0; i < (parts || []).length; i++) {
            var part = parts[i];
            var line = isStep ? stepLabel(scope, part) : partLabel(scope, part);

            // the marks whose axes are graded on their own scale carry no value, only a class
            if (!isBlank(part["class"])) {
                line += " : " + part["class"];
            }
            if (!isBlank(part.value)) {
                line += " : " + formatNumber(part.value) + (isBlank(part.unit) ? "" : " " + part.unit);
            }
            if (!isBlank(part.contribution)) {
                line += " (" + formatNumber(part.contribution) + ")";
            }
            lines.push(line);
        }
    }

    /**
     * The repository badge of a class, taken from the version of the score: two versions sharing
     * a code may grade differently (Green-Score 2021 A to E, 2024 A+ to F).
     */
    function badgeUrl(details) {
        var url = Alfresco.constants.PROXY_URI + "becpg/score/badge/" + encodeURIComponent(details.code);
        if (!isBlank(details["class"])) {
            url += "/" + encodeURIComponent(details["class"]);
        }
        if (!isBlank(details.version)) {
            url += "?version=" + encodeURIComponent(details.version);
        }
        return url;
    }

    function markingUrl(nodeRef) {
        return Alfresco.constants.PROXY_URI + "becpg/score/marking/" + new Alfresco.util.NodeRef(nodeRef).uri;
    }

    /**
     * Emits an image with an inline fallback: when the image errors out, it is replaced by the
     * sibling span carrying the drawing of the browser.
     */
    function renderImageWithFallback(url, alt, cssClass, fallbackHtml, onLoad) {
        var fallbackId = Alfresco.util.generateDomId(null, "scoreBadgeFallback");
        var onError = "this.style.display='none';"
            + "var f=document.getElementById('" + fallbackId + "');if(f){f.style.display='inline-block';}";

        return '<img class="' + cssClass + '" src="' + url + '" alt="' + beCPG.util.encodeAttr(alt) + '"'
            + (onLoad ? ' onload="' + onLoad + '"' : '') + ' onerror="' + onError + '" />'
            + '<span id="' + fallbackId + '" style="display:none;">' + fallbackHtml + '</span>';
    }

    function renderRepositoryBadge(details, fallbackHtml) {
        if (isBlank(details.code)) {
            return fallbackHtml;
        }
        var alt = isBlank(details["class"]) ? details.code : details["class"];
        return renderImageWithFallback(badgeUrl(details), alt, "score-badge-img", fallbackHtml);
    }

    /**
     * The marking the server draws for a score line, the report printing the same SVG. It needs
     * the node of the line, which a caller rendering a bare detail does not have.
     */
    function renderServerMarking(details, nodeRef, fallbackHtml) {
        return renderImageWithFallback(markingUrl(nodeRef), details.code || "", "score-badge-marking", fallbackHtml,
            MARKING_ON_LOAD);
    }

    function isServerDrawn(details, nodeRef) {
        return !isBlank(nodeRef) && SERVER_MARKING_SCALES[details.scale] === true;
    }

    function isServerDrawnAfterArtwork(details, nodeRef) {
        return !isBlank(nodeRef) && SERVER_MARKING_CODES[details.code] === true;
    }

    /**
     * The marks are drawn as inline SVG rather than styled spans: a glyph centred by
     * text-anchor and dominant-baseline lands exactly in its shape, whatever the font and
     * the line height of the page, which no amount of padding on a span achieves.
     */
    function svgText(x, y, text, fill, size, weight) {
        return '<text x="' + x + '" y="' + y + '" text-anchor="middle" dominant-baseline="central"'
            + ' font-family="Arial, Helvetica, sans-serif" font-size="' + size + '"'
            + ' font-weight="' + (weight || "bold") + '" fill="' + fill + '">'
            + Alfresco.util.encodeHTML(text) + "</text>";
    }

    /**
     * Opens a mark. The label is carried by aria-label and not by an SVG title element: a
     * title inside the drawing shadows the title attribute of the enclosing badge, and the
     * reader would get the bare letter on hover instead of the whole breakdown.
     */
    function svgOpen(width, height, cssClass, title) {
        return '<svg class="' + cssClass + '" width="' + width + '" height="' + height + '"'
            + ' viewBox="0 0 ' + width + " " + height + '" role="img" aria-label="'
            + beCPG.util.encodeAttr(title || "") + '">';
    }

    var LETTER_COLOURS = { A: "#00853f", B: "#64bf21", C: "#ffc800", D: "#ff7600", E: "#ff0100" };

    /**
     * Each mark keeps its own look. Most of them grade from A to E, but a consumer recognises
     * them by their drawing, not by their letter: reusing the Nutri-Score strip everywhere
     * would make five different schemes look like one. A theme naming its own classes grades
     * on a scale of its own, the PPWR holding three grades and a failing one.
     */
    var LETTER_THEMES = {
        ANIMALWELFARE: {
            layout: "tag",
            colours: { A: "#00694e", B: "#3f9c6d", C: "#8cc06a", D: "#e0a02c", E: "#b0763a" },
            caption: "BIEN-ÊTRE ANIMAL"
        },
        NUTRIGRADE: {
            layout: "tag",
            colours: { A: "#00853f", B: "#64bf21", C: "#f0a30a", D: "#d0021b", E: "#d0021b" },
            caption: "NUTRI-GRADE"
        },
        FLORINDEX: {
            layout: "strip",
            colours: { A: "#1f6f4a", B: "#5aa469", C: "#c8b560", D: "#c98a3c", E: "#a8503a" }
        },
        GREENSCORE: {
            layout: "strip",
            classes: ["A+", "A", "B", "C", "D", "E", "F"],
            colours: { "A+": "#3d8b55", A: "#458b56", B: "#66c979", C: "#ecc244", D: "#e08537", E: "#d15032", F: "#b23a2c" }
        },
        PPWR: {
            layout: "strip",
            classes: ["A", "B", "C", "NR"],
            colours: { A: "#00853f", B: "#64bf21", C: "#ffc800", NR: "#ff0100" }
        }
    };

    function letterTheme(code) {
        var theme = LETTER_THEMES[code] || { layout: "strip", colours: LETTER_COLOURS };

        return {
            layout: theme.layout,
            colours: theme.colours,
            caption: theme.caption,
            classes: theme.classes || LETTER_CLASSES
        };
    }

    /**
     * Draws the whole scale with the reached class emphasised, the way the official marks
     * do, rather than the single chip that told nothing of the range.
     */
    function renderLetter(details) {
        var scoreClass = details["class"];

        if (isBlank(scoreClass)) {
            return "";
        }

        var upper = scoreClass.toString().toUpperCase();
        var theme = letterTheme(details.code);
        var reached = false;

        for (var c = 0; c < theme.classes.length; c++) {
            reached = reached || theme.classes[c] === upper;
        }
        if (!reached) {
            return '<span class="score-badge-error">' + Alfresco.util.encodeHTML(scoreClass.toString()) + "</span>";
        }

        return theme.layout === "tag" ? renderLetterTag(upper, theme) : renderLetterStrip(upper, theme);
    }

    /**
     * The scale laid out flat, every class shown and the reached one grown, which is how the
     * Nutri-Score and the Green-Score are printed.
     */
    function renderLetterStrip(upper, theme) {
        var cell = 17;
        var grown = 25;
        var height = grown + 4;
        var width = (theme.classes.length * cell) + (grown - cell) + 4;
        var html = svgOpen(width, height, "score-badge-scale", upper);
        var x = 2;

        for (var i = 0; i < theme.classes.length; i++) {
            var letter = theme.classes[i];
            var current = letter === upper;
            var size = current ? grown : cell;
            var y = (height - size) / 2;

            html += '<rect x="' + x + '" y="' + y + '" width="' + size + '" height="' + size + '" rx="3"'
                + ' fill="' + theme.colours[letter] + '"' + (current ? ' stroke="#333" stroke-width="1.5"' : "")
                + (current ? "" : ' opacity="0.45"') + " />";
            html += svgText(x + (size / 2), y + (size / 2), letter, "#fff", classFontSize(letter, current ? 16 : 11));

            x += size;
        }

        return html + "</svg>";
    }

    /** A grade named by more than one character has to shrink to stay inside its square */
    function classFontSize(letter, base) {
        return letter.length > 1 ? Math.round(base / letter.length) + 2 : base;
    }

    /**
     * A single plate bearing the class, its caption and the scale as pips underneath: the
     * marks that stamp one tag rather than a strip read this way.
     */
    function renderLetterTag(upper, theme) {
        var width = 62;
        var height = 62;
        var html = svgOpen(width, height, "score-badge-tag", upper);

        html += '<rect x="1" y="1" width="' + (width - 2) + '" height="' + (height - 2) + '" rx="9" fill="'
            + theme.colours[upper] + '" />';
        html += svgText(width / 2, 12, theme.caption, "#fff", 6);
        html += svgText(width / 2, 32, upper, "#fff", classFontSize(upper, 26));

        var pip = 7;
        var x = (width - (theme.classes.length * pip)) / 2;

        for (var i = 0; i < theme.classes.length; i++) {
            var current = theme.classes[i] === upper;

            html += '<circle cx="' + (x + (pip / 2)) + '" cy="52" r="' + (current ? 3 : 2)
                + '" fill="#fff"' + (current ? "" : ' opacity="0.45"') + " />";
            x += pip;
        }

        return html + "</svg>";
    }

    function renderStars(value) {
        if (isBlank(value)) {
            return "";
        }
        var stars = Math.max(0, Math.min(MAX_STARS, Math.round(parseFloat(value) * 2) / 2));
        var full = Math.floor(stars);
        var html = "";
        for (var i = 0; i < full; i++) {
            html += "★";
        }
        if (stars - full >= 0.5) {
            html += "½";
        }
        for (var j = Math.ceil(stars); j < MAX_STARS; j++) {
            html += "☆";
        }
        return '<span class="score-badge-stars">' + html + "</span>";
    }

    function renderWarnings(details) {
        var count = parseInt(details["class"], 10);
        if (isNaN(count)) {
            count = details.parts ? details.parts.length : 0;
        }

        var shape = warningShape(details.code);
        var html = "";

        for (var i = 0; i < count; i++) {
            var part = details.parts && details.parts[i] ? details.parts[i] : null;
            html += renderWarningMark(shape, part && part.label ? part.label : "!");
        }
        return html;
    }

    /**
     * One warning mark. The wording is stacked over as many lines as it has words, so a
     * three word mention stays inside its shape instead of overflowing it.
     */
    function renderWarningMark(shape, label) {
        if (shape === "rect") {
            return renderBrazilianMark(label);
        }

        var size = 54;
        var fill = shape === "circle" ? "#d0021b" : "#000";
        var html = svgOpen(size, size, "score-badge-warning", label);

        if (shape === "circle") {
            html += '<circle cx="27" cy="27" r="26" fill="' + fill + '" />';
        } else {
            html += '<polygon points="16,1 38,1 53,16 53,38 38,53 16,53 1,38 1,16" fill="' + fill + '" />';
        }

        var words = label.toString().split(/\s+/);
        var lineHeight = words.length > 3 ? 9 : 11;
        var top = 27 - (((words.length - 1) * lineHeight) / 2);

        for (var i = 0; i < words.length; i++) {
            html += svgText(27, top + (i * lineHeight), words[i], "#fff", words.length > 3 ? 7 : 8);
        }

        return html + "</svg>";
    }

    /**
     * The Brazilian mark: a black rectangle bearing a magnifying glass over the wording,
     * the lens standing for the reading the label invites.
     */
    function renderBrazilianMark(label) {
        var words = label.toString().split(/\s+/);
        var longest = 0;

        for (var w = 0; w < words.length; w++) {
            longest = Math.max(longest, words[w].length);
        }

        var size = 9;
        var textLeft = 40;
        // Arial bold runs at roughly 0.62 em per character, enough to size the plate
        var width = Math.max(88, textLeft + Math.ceil(longest * size * 0.62) + 8);
        var height = Math.max(56, (words.length * 11) + 18);
        var html = svgOpen(width, height, "score-badge-warning", label);

        html += '<rect x="1" y="1" width="' + (width - 2) + '" height="' + (height - 2)
            + '" fill="#000" stroke="#fff" stroke-width="2" />';

        var middle = height / 2;

        html += '<circle cx="19" cy="' + (middle - 4) + '" r="9" fill="none" stroke="#fff" stroke-width="3" />';
        html += '<line x1="26" y1="' + (middle + 3) + '" x2="33" y2="' + (middle + 10)
            + '" stroke="#fff" stroke-width="3" stroke-linecap="round" />';

        var lineHeight = 11;
        var top = middle - (((words.length - 1) * lineHeight) / 2);

        for (var i = 0; i < words.length; i++) {
            html += '<text x="' + textLeft + '" y="' + (top + (i * lineHeight)) + '" text-anchor="start"'
                + ' dominant-baseline="central" font-family="Arial, Helvetica, sans-serif" font-size="' + size
                + '" font-weight="bold" fill="#fff">'
                + Alfresco.util.encodeHTML(words[i]) + "</text>";
        }

        return html + "</svg>";
    }

    /**
     * Shape of a warning mark. Most of Latin America stamps a black octagon, Brazil a black
     * rectangle shaped like a magnifying glass and Israel a red circle.
     */
    function warningShape(code) {
        if (code === "WARNINGS_BR") {
            return "rect";
        }
        if (code === "WARNINGS_IL") {
            return "circle";
        }
        return "octagon";
    }

    /**
     * Colour of a traffic light. The threshold engine publishes its verdict as the label of
     * the part, the contribution only serves the schemes that score in points.
     */
    function trafficLevel(part) {
        var label = part && part.label ? part.label.toString().toLowerCase() : "";

        if (label.indexOf("low") === 0 || label.indexOf("faible") === 0) {
            return "low";
        }
        if (label.indexOf("medium") === 0 || label.indexOf("moyen") === 0) {
            return "medium";
        }
        if (label.indexOf("high") === 0 || label.indexOf("élev") === 0) {
            return "high";
        }

        if (part && part.contribution !== null && typeof part.contribution !== "undefined") {
            if (part.contribution <= 1) {
                return "low";
            }
            if (part.contribution <= 2) {
                return "medium";
            }
        }
        return "high";
    }

    var TRAFFIC_COLOURS = { low: "#008a3e", medium: "#f0a30a", high: "#d0021b" };

    /** Energy carries no verdict on the British mark, it is stated on a plain panel */
    var ENERGY_CODES = { "ENER-KJO": true, "ENER-KJ": true, "ENER-E14": true, "ENER-KCAL": true, ENERGY: true };

    function renderTraffic(details) {
        var parts = details.parts || [];
        var html = "";

        for (var i = 0; i < parts.length; i++) {
            html += ENERGY_CODES[parts[i].code] ? renderEnergyPanel(parts[i]) : renderTrafficLight(parts[i]);
        }
        return html;
    }

    /**
     * One panel of the British mark: the nutrient, the amount it holds and the verdict on
     * the coloured body, then the share of the reference intake on a white foot, the way
     * the Food Standards Agency lays it out.
     */
    function renderTrafficLight(part) {
        var level = trafficLevel(part);
        var name = nutrientName(part.code);
        var amount = isBlank(part.value) ? "" : formatNumber(part.value) + (isBlank(part.unit) ? "g" : part.unit);
        var verdict = part.label ? part.label.toString().toUpperCase() : "";

        var width = 64;
        var height = 78;
        var foot = 18;
        var ink = level === "medium" ? "#222" : "#fff";
        var html = svgOpen(width, height, "score-badge-traffic", name + " " + verdict);

        // the foot is clipped by the pill itself, so both share the very same rounded corners
        var clipId = Alfresco.util.generateDomId(null, "scoreTrafficClip");

        html += '<defs><clipPath id="' + clipId + '"><rect x="1" y="1" width="' + (width - 2) + '" height="'
            + (height - 2) + '" rx="8" /></clipPath></defs>';
        html += '<g clip-path="url(#' + clipId + ')">';
        html += '<rect x="0" y="0" width="' + width + '" height="' + height + '" fill="' + TRAFFIC_COLOURS[level] + '" />';
        html += '<rect x="0" y="' + (height - foot) + '" width="' + width + '" height="' + foot + '" fill="#fff" />';
        html += "</g>";

        html += svgText(width / 2, 15, name, ink, 11);
        html += svgText(width / 2, 34, amount, ink, 15);
        html += svgText(width / 2, 51, verdict, ink, 11);

        if (!isBlank(part.share)) {
            html += svgText(width / 2, height - (foot / 2) - 1, formatNumber(part.share, 0) + "% RI", "#222", 10);
        }

        return html + "</svg>";
    }

    /**
     * The energy panel of the British mark, stated in kilojoules and kilocalories without a
     * colour: energy is informative, it carries no verdict.
     */
    function renderEnergyPanel(part) {
        var width = 64;
        var height = 78;
        var amount = isBlank(part.value) ? "" : formatNumber(part.value) + (isBlank(part.unit) ? "" : part.unit);
        var html = svgOpen(width, height, "score-badge-traffic", "Energy " + amount);

        html += '<rect x="1" y="1" width="' + (width - 2) + '" height="' + (height - 2)
            + '" rx="8" fill="#fff" stroke="#222" stroke-width="1.5" />';
        html += svgText(width / 2, 20, nutrientName(part.code), "#222", 11);
        html += svgText(width / 2, 42, amount, "#222", 14);

        if (!isBlank(part.share)) {
            html += svgText(width / 2, 62, formatNumber(part.share, 0) + "% RI", "#222", 10);
        }

        return html + "</svg>";
    }

    /**
     * Numeric scale. A scheme that publishes no aggregated verdict, the reference intake
     * batteries being the case, is drawn as one cell per part instead of an empty span.
     */
    function renderNumeric(details) {
        if (isBlank(details.value) && details.parts && details.parts.length > 0) {
            return renderParts(details);
        }

        var html = '<span class="score-badge-value">' + formatNumber(details.value) + "</span>";
        if (!isBlank(details.unit)) {
            html += '<span class="score-badge-unit">' + Alfresco.util.encodeHTML(details.unit) + "</span>";
        }
        return html;
    }

    /**
     * One cell per part. A part expressed as a share of a reference intake is drawn as a
     * battery filled to that share, which is what the NutrInform mark shows.
     */
    function renderParts(details) {
        var html = "";

        for (var i = 0; i < details.parts.length; i++) {
            var part = details.parts[i];
            var name = nutrientName(part.code, part.label);
            var intake = part.unit === "%" ? part.value : part.share;

            if (isBlank(intake)) {
                html += '<span class="score-badge-part">'
                    + '<span class="score-badge-part-name">' + Alfresco.util.encodeHTML(name) + "</span>"
                    + '<span class="score-badge-part-amount">'
                    + Alfresco.util.encodeHTML(formatNumber(part.value) + (isBlank(part.unit) ? "" : " " + part.unit))
                    + "</span></span>";
            } else {
                html += renderBattery(name, Math.max(0, Math.min(100, parseFloat(intake))));
            }
        }
        return html;
    }

    /**
     * One battery of the NutrInform mark: the nutrient, a cell filled to the share of the
     * reference intake a portion covers, and that share written underneath.
     */
    function renderBattery(name, share) {
        var width = 58;
        var height = 46;
        var body = { x: 6, y: 16, w: 40, h: 13 };
        var html = svgOpen(width, height, "score-badge-battery", name);

        html += svgText(width / 2, 7, name, "#222", 9);

        html += '<rect x="' + body.x + '" y="' + body.y + '" width="' + body.w + '" height="' + body.h
            + '" rx="2" fill="#fff" stroke="#222" stroke-width="1.5" />';
        html += '<rect x="' + (body.x + body.w + 1) + '" y="' + (body.y + 4) + '" width="3" height="'
            + (body.h - 8) + '" rx="1" fill="#222" />';

        var filled = (body.w - 4) * (share / 100);

        if (filled > 0) {
            html += '<rect x="' + (body.x + 2) + '" y="' + (body.y + 2) + '" width="' + filled.toFixed(1)
                + '" height="' + (body.h - 4) + '" fill="#1f6fb2" />';
        }

        html += svgText(width / 2, height - 8, formatNumber(share, 1) + " %", "#222", 9, "normal");

        return html + "</svg>";
    }

    /**
     * Gauge of the Planet-score axes: the whole A to E range as a colour bar, with a marker
     * on the level the product reaches.
     */
    function renderGauge(scoreClass) {
        if (isBlank(scoreClass)) {
            return "";
        }

        var upper = scoreClass.toString().toUpperCase();
        var reached = LETTER_CLASSES.indexOf(upper);
        if (reached < 0) {
            return '<span class="score-badge-error">' + Alfresco.util.encodeHTML(scoreClass.toString()) + "</span>";
        }

        var step = 16;
        var bar = 8;
        var width = (LETTER_CLASSES.length * step) + 2;
        var height = 22;
        var top = 7;
        var html = svgOpen(width, height, "score-badge-gauge", upper);

        for (var i = 0; i < LETTER_CLASSES.length; i++) {
            var first = i === 0;
            var last = i === (LETTER_CLASSES.length - 1);
            var x = 1 + (i * step);

            html += '<rect x="' + x + '" y="' + top + '" width="' + step + '" height="' + bar + '"'
                + (first || last ? ' rx="4"' : "") + ' fill="' + LETTER_COLOURS[LETTER_CLASSES[i]] + '" />';
            // the rounded end must not round the inner side of the first and last cells
            if (first) {
                html += '<rect x="' + (x + 4) + '" y="' + top + '" width="' + (step - 4) + '" height="' + bar
                    + '" fill="' + LETTER_COLOURS[LETTER_CLASSES[i]] + '" />';
            }
            if (last) {
                html += '<rect x="' + x + '" y="' + top + '" width="' + (step - 4) + '" height="' + bar
                    + '" fill="' + LETTER_COLOURS[LETTER_CLASSES[i]] + '" />';
            }
        }

        // the cursor sits astride the bar on the level the product reaches
        var centre = 1 + (reached * step) + (step / 2);

        html += '<polygon points="' + centre + ',' + (top - 1) + " " + (centre - 4) + ',' + (top - 6) + " "
            + (centre + 4) + ',' + (top - 6) + '" fill="#333" />';
        html += '<rect x="' + (centre - 6) + '" y="' + (top - 1) + '" width="12" height="' + (bar + 2)
            + '" rx="3" fill="none" stroke="#333" stroke-width="2" />';
        html += svgText(centre, height - 3, upper, "#333", 8);

        return html + "</svg>";
    }

    /**
     * A mark states its themes side by side rather than a single verdict: one row per axis,
     * each with the gauge of the level it reaches.
     */
    function renderMark(details) {
        var parts = details.parts || [];
        if (parts.length === 0) {
            return "";
        }

        var html = "";
        for (var i = 0; i < parts.length; i++) {
            var part = parts[i];
            var name = NUTRIENT_LABELS[part.code] || part.code;
            html += '<span class="score-badge-mark-row">'
                + '<span class="score-badge-mark-name">' + Alfresco.util.encodeHTML(name) + "</span>"
                + renderGauge(part.label) + "</span>";
        }

        return '<span class="score-badge-mark">' + html + "</span>";
    }

    /** A named grade carries no order, its colour only tells the verdict apart */
    var GRADE_COLOURS = {
        EXCELLENT: "#00853f", "TRÈS BON": "#00853f", BON: "#64bf21", GOOD: "#64bf21",
        MOYEN: "#ffc800", MEDIOCRE: "#ff7600", "MÉDIOCRE": "#ff7600", POOR: "#ff7600",
        MAUVAIS: "#ff0100", BAD: "#ff0100",
        "1": "#00853f", "2": "#64bf21", "3": "#ff7600", "4": "#ff0100",
        PLATINUM: "#6f7d8c", GOLD: "#c9a227", SILVER: "#9aa4ad", BRONZE: "#a1663a",
        OK: "#00853f", KO: "#ff0100"
    };

    function renderGrade(details) {
        if (isBlank(details["class"])) {
            return renderNumeric(details);
        }

        var grade = details["class"].toString();
        var fill = GRADE_COLOURS[grade.toUpperCase()] || "#4a4a4a";
        var width = Math.max(26, Math.ceil(grade.length * 7.4) + 14);
        var height = 24;
        var html = svgOpen(width, height, "score-badge-grade", grade);

        html += '<rect x="1" y="1" width="' + (width - 2) + '" height="' + (height - 2) + '" rx="4" fill="' + fill + '" />';
        html += svgText(width / 2, height / 2, grade, "#fff", 12);

        return html + "</svg>";
    }

    /**
     * Renders the badge of a score, without its detail.
     *
     * @param details the parsed score detail
     * @param scope the datagrid or the form, for the wording
     * @param nodeRef the score line, optional; with it the server draws the scales it has a
     *            marking template for
     */
    beCPG.util.score.renderBadge = function(details, scope, nodeRef) {
        if (!details) {
            return "";
        }

        var scale = details.scale || "Numeric";
        var fallback;

        if (scale === "Letter") {
            fallback = renderLetter(details);
        } else if (scale === "Stars") {
            fallback = renderStars(details.value);
        } else if (scale === "Warnings") {
            fallback = renderWarnings(details);
        } else if (scale === "Traffic") {
            fallback = renderTraffic(details);
        } else if (scale === "Mark") {
            fallback = renderMark(details);
        } else if (scale === "Gauge") {
            fallback = renderGauge(details["class"]);
        } else if (scale === "Grade") {
            fallback = renderGrade(details);
        } else {
            fallback = renderNumeric(details);
        }

        // any score may carry its official artwork, the shipped CSS is only the fallback
        var body;
        if (isServerDrawn(details, nodeRef)) {
            body = renderServerMarking(details, nodeRef, fallback);
        } else if (isServerDrawnAfterArtwork(details, nodeRef)) {
            body = renderRepositoryBadge(details, renderServerMarking(details, nodeRef, fallback));
        } else {
            body = renderRepositoryBadge(details, fallback);
        }

        return '<span class="score-badge" title="' + beCPG.util.encodeAttr(buildTooltip(details, scope)) + '">' + body + "</span>";
    };

    /**
     * Wording of a key, null when the scope has no translation for it.
     */
    function translate(scope, key) {
        var translated = (scope && scope.msg) ? scope.msg(key) : key;
        return translated === key ? null : translated;
    }

    function partLabel(scope, part) {
        if (part.label) {
            return part.label;
        }

        return translate(scope, "score.part." + part.code) || part.code;
    }

    /**
     * A step may name both what it belongs to, by its code, and what it is, by its label:
     * the PPWR states each material under the packaging level it weighs in.
     */
    function stepLabel(scope, part) {
        var group = part.label ? translate(scope, "score.part." + part.code) : null;
        return group ? group + " \u00b7 " + part.label : partLabel(scope, part);
    }

    /**
     * States that the verdict was entered by hand, and the verdict the formulation reached.
     */
    function manualVerdictLabel(details, scope) {
        var label = translate(scope, "score.details.manual") || "Entered by hand";
        var computed = !isBlank(details.computedClass) ? details.computedClass : formatNumber(details.computedValue);

        if (!isBlank(computed)) {
            label += ", " + (translate(scope, "score.details.computed") || "computed") + " : " + computed;
        }
        return label;
    }

    function renderDetailRow(scope, part, isStep) {
        var html = '<tr' + (isStep ? ' class="score-details-step"' : "") + ">";
        html += "<td>" + Alfresco.util.encodeHTML(isStep ? stepLabel(scope, part) : partLabel(scope, part))
            + (isBlank(part["class"]) ? "" : ' <span class="score-details-class">'
                + Alfresco.util.encodeHTML(part["class"]) + "</span>") + "</td>";
        html += '<td class="score-details-number">' + formatNumber(part.value)
            + (isBlank(part.unit) ? "" : " " + Alfresco.util.encodeHTML(part.unit)) + "</td>";
        html += '<td class="score-details-number">' + formatNumber(part.weight) + "</td>";
        html += '<td class="score-details-number">' + formatNumber(part.contribution) + "</td>";
        html += '<td class="score-details-number">' + (isBlank(part.share) ? "" : formatNumber(part.share, 1) + " %") + "</td>";
        html += "</tr>";
        return html;
    }

    function byContributionDesc(left, right) {
        var leftValue = left.contribution === null || typeof left.contribution === "undefined" ? 0 : Math.abs(left.contribution);
        var rightValue = right.contribution === null || typeof right.contribution === "undefined" ? 0 : Math.abs(right.contribution);
        return rightValue - leftValue;
    }

    /**
     * Renders the breakdown of a score as a sortable table, replacing the concatenated
     * title tooltips that were unreadable past a handful of lines.
     */
    beCPG.util.score.renderDetails = function(scope, details) {
        if (!details) {
            return "";
        }

        var parts = (details.parts || []).slice(0).sort(byContributionDesc);
        var steps = details.steps || [];

        var html = details.manual
            ? '<div class="score-details-manual">' + Alfresco.util.encodeHTML(manualVerdictLabel(details, scope)) + "</div>"
            : "";

        if (parts.length === 0 && steps.length === 0) {
            return html;
        }

        html += '<table class="score-details"><thead><tr>';
        html += "<th>" + scope.msg("score.details.part") + "</th>";
        html += "<th>" + scope.msg("score.details.value") + "</th>";
        html += "<th>" + scope.msg("score.details.weight") + "</th>";
        html += "<th>" + scope.msg("score.details.contribution") + "</th>";
        html += "<th>" + scope.msg("score.details.share") + "</th>";
        html += "</tr></thead><tbody>";

        for (var i = 0; i < parts.length; i++) {
            html += renderDetailRow(scope, parts[i], false);
        }
        for (var j = 0; j < steps.length; j++) {
            html += renderDetailRow(scope, steps[j], true);
        }

        html += "</tbody></table>";
        return html;
    };

    beCPG.util.score.parseDetails = parseDetails;

    beCPG.util.score.formatNumber = formatNumber;

})();
