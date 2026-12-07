/**
 * Burn chart of the projects of the list, or of one of them: scope, work done and ideal line over
 * time, as a burn-up or as a burn-down.
 *
 * @namespace beCPG
 * @class beCPG.component.ProjectBurnChart
 */
(function()
{
    var Dom = YAHOO.util.Dom, Event = YAHOO.util.Event, $html = Alfresco.util.encodeHTML;

    var BURNCHART_URL = "becpg/project/burnchart";
    var MODE_UP = "up";
    var MODE_DOWN = "down";
    var UNITS = [ "tasks", "days", "hours" ];
    var CHART_HEIGHT = 360;
    var MIN_CHART_WIDTH = 400;
    var RESIZE_DELAY = 180;
    var COLOR_SCOPE = "#8c8c8c";
    var COLOR_DONE = "#2e9e6b";
    var COLOR_IDEAL = "#e0a030";
    var COLOR_GRID = "#e3e0d8";
    var VAR_SCOPE = "--pjv-neutral";
    var VAR_DONE = "--pjv-success";
    var VAR_IDEAL = "--pjv-warn";
    var VAR_LINE = "--pjv-line";
    var STATUS_GONE = 410;
    var STORAGE_PREFIX = "becpg.project.burnchart.";

    /**
     * @param htmlId {String} id of the project list component, the chart is drawn in "<htmlId>-burnchart"
     * @param projectList {beCPG.component.ProjectList} the list the chart follows
     * @constructor
     */
    beCPG.component.ProjectBurnChart = function(htmlId, projectList)
    {
        this.id = htmlId;
        this.projectList = projectList;
        this.unit = UNITS[0];
        this.mode = MODE_UP;
        this.project = null;
        this.report = null;
        this.resizeTimer = null;
        return this;
    };

    beCPG.component.ProjectBurnChart.prototype =
    {
        /**
         * Draws the controls. The chart itself is loaded each time the list is refreshed.
         *
         * @method init
         */
        init : function ProjectBurnChart_init()
        {
            this._restorePrefs();
            var html = '<div class="burnchart-bar">'
                    + '<div class="burnchart-bar-left"><span id="' + this.id + '-burnchart-scope" class="burnchart-scope"></span>'
                    + '<button type="button" id="' + this.id + '-burnchart-all" class="burnchart-all hidden">&larr; ' + $html(this.msg("burnchart.all")) + '</button></div>'
                    + '<div class="burnchart-bar-controls">'
                    + '<span class="burnchart-segmented" id="' + this.id + '-burnchart-mode" role="group" aria-label="' + $html(this.msg("burnchart.mode")) + '">'
                    + '<button type="button" data-mode="' + MODE_UP + '" aria-pressed="' + (this.mode == MODE_UP ? "true" : "false") + '"'
                    + (this.mode == MODE_UP ? ' class="burnchart-seg-active"' : '') + '>' + $html(this.msg("burnchart.mode.up")) + '</button>'
                    + '<button type="button" data-mode="' + MODE_DOWN + '" aria-pressed="' + (this.mode == MODE_DOWN ? "true" : "false") + '"'
                    + (this.mode == MODE_DOWN ? ' class="burnchart-seg-active"' : '') + '>' + $html(this.msg("burnchart.mode.down")) + '</button>'
                    + '</span>'
                    + '<span class="burnchart-segmented" id="' + this.id + '-burnchart-unit" role="group" aria-label="' + $html(this.msg("burnchart.unit")) + '">';
            for (var i = 0; i < UNITS.length; i++)
            {
                var unitActive = UNITS[i] == this.unit;
                html += '<button type="button" data-unit="' + UNITS[i] + '" aria-pressed="' + (unitActive ? "true" : "false") + '"'
                        + (unitActive ? ' class="burnchart-seg-active"' : '') + '>' + $html(this.msg("burnchart.unit." + UNITS[i])) + '</button>';
            }
            html += '</span></div></div>'
                    + '<div id="' + this.id + '-burnchart-kpis" class="burnchart-kpis"></div>'
                    + '<div id="' + this.id + '-burnchart-canvas" class="burnchart-canvas"></div>';
            Dom.get(this.id + "-burnchart").innerHTML = html;

            Event.on(this.id + "-burnchart-unit", "click", function(e)
            {
                var btn = Event.getTarget(e);
                var unit = btn && btn.getAttribute ? btn.getAttribute("data-unit") : null;
                if (unit && unit !== this.unit)
                {
                    this.unit = unit;
                    this._savePrefs();
                    this._syncSegmented(this.id + "-burnchart-unit", "data-unit", unit);
                    this.load();
                }
            }, this, true);
            Event.on(this.id + "-burnchart-mode", "click", function(e)
            {
                var btn = Event.getTarget(e);
                var mode = btn && btn.getAttribute ? btn.getAttribute("data-mode") : null;
                if (mode && mode !== this.mode)
                {
                    this.mode = mode;
                    this._savePrefs();
                    this._syncSegmented(this.id + "-burnchart-mode", "data-mode", mode);
                    this._draw();
                }
            }, this, true);
            Event.on(this.id + "-burnchart-all", "click", function(e)
            {
                Event.stopEvent(e);
                this.showProject(null);
            }, this, true);
            Event.on(window, "resize", this._onResize, this, true);
        },

        _storageKey : function ProjectBurnChart__storageKey()
        {
            return STORAGE_PREFIX + (this.projectList.options && this.projectList.options.siteId ? this.projectList.options.siteId : "default");
        },

        _restorePrefs : function ProjectBurnChart__restorePrefs()
        {
            try
            {
                var raw = window.localStorage ? window.localStorage.getItem(this._storageKey()) : null;
                if (raw)
                {
                    var prefs = JSON.parse(raw);
                    if (prefs.mode == MODE_UP || prefs.mode == MODE_DOWN)
                    {
                        this.mode = prefs.mode;
                    }
                    if (prefs.unit && UNITS.indexOf(prefs.unit) !== -1)
                    {
                        this.unit = prefs.unit;
                    }
                }
            }
            catch (e)
            {
                // localStorage unavailable
            }
        },

        _savePrefs : function ProjectBurnChart__savePrefs()
        {
            try
            {
                if (window.localStorage)
                {
                    window.localStorage.setItem(this._storageKey(), JSON.stringify({
                        mode : this.mode,
                        unit : this.unit
                    }));
                }
            }
            catch (e)
            {
                // localStorage unavailable
            }
        },

        _syncSegmented : function ProjectBurnChart__syncSegmented(containerId, attr, activeValue)
        {
            var container = Dom.get(containerId);
            if (!container)
            {
                return;
            }
            var buttons = container.getElementsByTagName("button");
            for (var i = 0; i < buttons.length; i++)
            {
                var active = buttons[i].getAttribute(attr) === activeValue;
                buttons[i].setAttribute("aria-pressed", String(active));
                if (active)
                {
                    Dom.addClass(buttons[i], "burnchart-seg-active");
                }
                else
                {
                    Dom.removeClass(buttons[i], "burnchart-seg-active");
                }
            }
        },

        _onResize : function ProjectBurnChart__onResize()
        {
            var me = this;
            if (this.resizeTimer)
            {
                window.clearTimeout(this.resizeTimer);
            }
            this.resizeTimer = window.setTimeout(function()
            {
                me.resizeTimer = null;
                var canvas = Dom.get(me.id + "-burnchart-canvas");
                if (me.report && canvas && canvas.offsetWidth > 0)
                {
                    me._draw();
                }
            }, RESIZE_DELAY);
        },

        msg : function ProjectBurnChart_msg()
        {
            return this.projectList.msg.apply(this.projectList, arguments);
        },

        /**
         * Restricts the chart to one project, or back to every project of the list.
         *
         * @method showProject
         * @param project {object} project record data, null for the whole list
         */
        showProject : function ProjectBurnChart_showProject(project)
        {
            this.project = project;
            this.load();
        },

        /**
         * Loads the chart of the selected project, or of the projects the list has just returned.
         *
         * @method load
         */
        load : function ProjectBurnChart_load()
        {
            var url = Alfresco.constants.PROXY_URI + BURNCHART_URL + "?unit=" + this.unit;
            if (this.project)
            {
                url += "&nodeRef=" + encodeURIComponent(this.project.nodeRef);
            }
            else if (this.projectList.queryExecutionId)
            {
                url += "&queryExecutionId=" + encodeURIComponent(this.projectList.queryExecutionId);
            }
            else
            {
                return;
            }
            Alfresco.util.Ajax.jsonGet(
            {
                url : url,
                successCallback :
                {
                    fn : function(response)
                    {
                        this.report = response.json;
                        this._draw();
                    },
                    scope : this
                },
                failureCallback :
                {
                    fn : this._onFailure,
                    scope : this
                }
            });
        },

        /**
         * The results of the list are kept for a while only: once gone, the list is asked again.
         */
        _onFailure : function ProjectBurnChart__onFailure(response)
        {
            if (response.serverResponse && response.serverResponse.status == STATUS_GONE)
            {
                this.projectList.queryExecutionId = null;
                this.projectList.populateDataGrid();
            }
            else
            {
                Dom.get(this.id + "-burnchart-canvas").innerHTML = '<div class="burnchart-empty">' + $html(this.msg("burnchart.failure")) + '</div>';
            }
        },

        _draw : function ProjectBurnChart__draw()
        {
            var report = this.report, canvasId = this.id + "-burnchart-canvas", plotId = this.id + "-burnchart-plot", me = this;
            if (!report)
            {
                return;
            }
            this._drawScope();
            this._drawKpis();
            if (report.points.length === 0)
            {
                Dom.get(canvasId).innerHTML = '<div class="burnchart-empty">' + $html(this.msg("burnchart.empty")) + '</div>';
                return;
            }
            // the chart library sizes the element it draws in: each drawing gets a new one
            Dom.get(canvasId).innerHTML = '<div id="' + plotId + '"></div>';
            var width = Math.max(MIN_CHART_WIDTH, Dom.get(canvasId).offsetWidth);
            require(dojoConfig, [ "bccc" ], function(pvc)
            {
                new pvc.LineChart(me._chartOptions(plotId, width)).setData(me._dataset(), {
                    crosstabMode : false
                }).render();
            });
        },

        _drawScope : function ProjectBurnChart__drawScope()
        {
            var report = this.report, label;
            if (this.project)
            {
                var name = this.project.itemData && this.project.itemData["prop_cm_name"] ? this.project.itemData["prop_cm_name"].displayValue : "";
                label = this.msg("burnchart.scope.project", name);
                Dom.removeClass(this.id + "-burnchart-all", "hidden");
            }
            else
            {
                label = this.msg(report.truncated ? "burnchart.scope.truncated" : "burnchart.scope.list", report.projectCount,
                        report.requestedProjects);
                Dom.addClass(this.id + "-burnchart-all", "hidden");
            }
            Dom.get(this.id + "-burnchart-scope").innerHTML = $html(label);
        },

        _drawKpis : function ProjectBurnChart__drawKpis()
        {
            var container = Dom.get(this.id + "-burnchart-kpis");
            if (!container)
            {
                return;
            }
            var points = this.report && this.report.points ? this.report.points : [];
            if (points.length === 0)
            {
                container.innerHTML = "";
                return;
            }
            var latest = null;
            for (var i = points.length - 1; i >= 0; i--)
            {
                if (points[i].done !== undefined && points[i].done !== null)
                {
                    latest = points[i];
                    break;
                }
            }
            if (!latest)
            {
                latest = points[points.length - 1];
            }
            var scope = latest.scope || 0;
            var done = latest.done || 0;
            var remaining = Math.max(0, scope - done);
            var pct = scope > 0 ? Math.round((done / scope) * 100) : 0;
            var delta = latest.ideal !== undefined && latest.ideal !== null ? (done - latest.ideal) : 0;
            var deltaClass = delta >= 0 ? "burnchart-kpi-good" : "burnchart-kpi-late";
            var deltaPrefix = delta > 0 ? "+" : "";

            container.innerHTML = this._kpiMarkup(this.msg("burnchart.kpi.scope"), this._formatMetric(scope), "")
                    + this._kpiMarkup(this.msg("burnchart.kpi.done"), this._formatMetric(done) + " (" + pct + "%)", "")
                    + this._kpiMarkup(this.msg("burnchart.kpi.remaining"), this._formatMetric(remaining), "")
                    + this._kpiMarkup(this.msg("burnchart.kpi.variance"), deltaPrefix + this._formatMetric(delta), deltaClass);
        },

        _kpiMarkup : function ProjectBurnChart__kpiMarkup(label, value, extraClass)
        {
            return '<div class="burnchart-kpi' + (extraClass ? " " + extraClass : "") + '">'
                    + '<span class="burnchart-kpi-label">' + $html(label) + '</span>'
                    + '<span class="burnchart-kpi-value">' + $html(value) + '</span></div>';
        },

        _formatMetric : function ProjectBurnChart__formatMetric(value)
        {
            var rounded = Math.round(value * 10) / 10;
            return String(rounded);
        },

        _chartOptions : function ProjectBurnChart__chartOptions(canvasId, width)
        {
            var up = this.mode == MODE_UP;
            var idealSeries = this.msg("burnchart.series.ideal");
            return {
                canvas : canvasId,
                width : width,
                height : CHART_HEIGHT,
                animate : false,
                selectable : false,
                hoverable : true,
                timeSeries : true,
                timeSeriesFormat : "%Y-%m-%d",
                legend : true,
                legendPosition : "bottom",
                dotsVisible : false,
                axisGrid : true,
                orthoAxisTitle : this.msg("burnchart.unit." + this.report.unit),
                colors : up ? [ this._color(VAR_SCOPE, COLOR_SCOPE), this._color(VAR_DONE, COLOR_DONE), this._color(VAR_IDEAL, COLOR_IDEAL) ]
                        : [ this._color(VAR_DONE, COLOR_DONE), this._color(VAR_IDEAL, COLOR_IDEAL) ],
                extensionPoints :
                {
                    axisGrid_strokeStyle : this._color(VAR_LINE, COLOR_GRID),
                    line_lineWidth : 2,
                    line_strokeDasharray : function(scene)
                    {
                        return scene && scene.getSeries && scene.getSeries() === idealSeries ? "6 4" : null;
                    }
                }
            };
        },

        /**
         * The series take the colours of the theme, published as custom properties on the component.
         */
        _color : function ProjectBurnChart__color(property, fallback)
        {
            var value = window.getComputedStyle(Dom.get(this.id + "-burnchart")).getPropertyValue(property);
            value = value ? value.replace(/^\s+|\s+$/g, "") : "";
            return value.charAt(0) == "#" ? value : fallback;
        },

        /**
         * Relational dataset: series, date, value. A burn-down shows what is left of the final scope.
         */
        _dataset : function ProjectBurnChart__dataset()
        {
            var points = this.report.points, rows = [], up = this.mode == MODE_UP;
            var finalScope = points[points.length - 1].scope;

            if (up)
            {
                this._addSeries(rows, this.msg("burnchart.series.scope"), function(point) { return point.scope; });
            }
            this._addSeries(rows, this.msg(up ? "burnchart.series.done" : "burnchart.series.remaining"), function(point)
            {
                if (point.done === undefined)
                {
                    return null;
                }
                return up ? point.done : point.scope - point.done;
            });
            this._addSeries(rows, this.msg("burnchart.series.ideal"), function(point) { return up ? point.ideal : finalScope - point.ideal; });

            return {
                resultset : rows,
                metadata : [
                {
                    colIndex : 0,
                    colType : "String",
                    colName : "series"
                },
                {
                    colIndex : 1,
                    colType : "String",
                    colName : "date"
                },
                {
                    colIndex : 2,
                    colType : "Numeric",
                    colName : "value"
                } ]
            };
        },

        _addSeries : function ProjectBurnChart__addSeries(rows, name, getValue)
        {
            var points = this.report.points;
            for (var i = 0; i < points.length; i++)
            {
                var value = getValue(points[i]);
                if (value !== null)
                {
                    rows.push([ name, points[i].date, value ]);
                }
            }
        }
    };
})();
