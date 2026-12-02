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
    var CHART_HEIGHT = 300;
    var MIN_CHART_WIDTH = 400;
    var COLOR_SCOPE = "#8c8c8c";
    var COLOR_DONE = "#2e9e6b";
    var COLOR_IDEAL = "#e0a030";
    var VAR_SCOPE = "--pjv-neutral";
    var VAR_DONE = "--pjv-success";
    var VAR_IDEAL = "--pjv-warn";
    var STATUS_GONE = 410;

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
            var html = '<div class="burnchart-bar"><span id="' + this.id + '-burnchart-scope" class="burnchart-scope"></span>'
                    + '<a href="#" id="' + this.id + '-burnchart-all" class="burnchart-all hidden">' + $html(this.msg("burnchart.all")) + '</a>'
                    + '<label for="' + this.id + '-burnchart-unit">' + $html(this.msg("burnchart.unit")) + '</label>'
                    + '<select id="' + this.id + '-burnchart-unit">';
            for (var i = 0; i < UNITS.length; i++)
            {
                html += '<option value="' + UNITS[i] + '">' + $html(this.msg("burnchart.unit." + UNITS[i])) + '</option>';
            }
            html += '</select><label for="' + this.id + '-burnchart-mode">' + $html(this.msg("burnchart.mode")) + '</label>'
                    + '<select id="' + this.id + '-burnchart-mode"><option value="' + MODE_UP + '">' + $html(this.msg("burnchart.mode.up"))
                    + '</option><option value="' + MODE_DOWN + '">' + $html(this.msg("burnchart.mode.down")) + '</option></select></div>'
                    + '<div id="' + this.id + '-burnchart-canvas" class="burnchart-canvas"></div>';
            Dom.get(this.id + "-burnchart").innerHTML = html;

            Event.on(this.id + "-burnchart-unit", "change", function()
            {
                this.unit = Dom.get(this.id + "-burnchart-unit").value;
                this.load();
            }, this, true);
            Event.on(this.id + "-burnchart-mode", "change", function()
            {
                this.mode = Dom.get(this.id + "-burnchart-mode").value;
                this._draw();
            }, this, true);
            Event.on(this.id + "-burnchart-all", "click", function(e)
            {
                Event.stopEvent(e);
                this.showProject(null);
            }, this, true);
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

        _chartOptions : function ProjectBurnChart__chartOptions(canvasId, width)
        {
            var up = this.mode == MODE_UP;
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
                    axisGrid_strokeStyle : "lightgray",
                    line_lineWidth : 2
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
