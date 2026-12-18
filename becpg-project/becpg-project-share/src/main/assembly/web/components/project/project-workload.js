/**
 * Workload plan of the project resources: one row per person or group, one column per week, the
 * cell holds the hours planned and turns orange then red as it nears and exceeds the capacity.
 *
 * @namespace beCPG
 * @class beCPG.component.ProjectWorkload
 */
(function()
{
    var Dom = YAHOO.util.Dom, Event = YAHOO.util.Event, $html = Alfresco.util.encodeHTML;

    var WORKLOAD_URL = "becpg/project/workload";
    var GROUPS_URL = "api/groups?shortNameFilter=*&maxItems=250&sortBy=displayName";
    var WEEKS = 12;
    var WEEKS_BEFORE_TODAY = 4;
    var DAYS_PER_WEEK = 7;
    var HIGH_LOAD_RATIO = 0.8;
    var MS_PER_DAY = 24 * 3600 * 1000;
    var CLASS_CELL = "workload-cell";
    var CLASS_SELECTED = "workload-selected";
    var CLASS_CAPACITY = "workload-capacity";
    var CLASS_EDITABLE = "workload-capacity-editable";
    var ATTR_RESOURCE = "data-resource";
    var ATTR_WEEK = "data-week";
    var ATTR_TASK = "data-task";
    var ATTR_PROJECT = "data-project";
    var PROP_CAPACITY = "prop_pjt_weeklyCapacity";
    var STORAGE_PREFIX = "becpg.project.workload.";

    /**
     * @param htmlId {String} id of the project list component, the plan is drawn in "<htmlId>-workload"
     * @param projectList {beCPG.component.ProjectList} the list, used for messages and task dialogs
     * @constructor
     */
    beCPG.component.ProjectWorkload = function(htmlId, projectList)
    {
        this.id = htmlId;
        this.projectList = projectList;
        this.from = null;
        this.group = "";
        this.selected = null;
        this.report = null;
        this.collapsed = false;
        return this;
    };

    beCPG.component.ProjectWorkload.prototype =
    {
        /**
         * Draws the controls, then loads the plan of the default period.
         *
         * @method init
         */
        init : function ProjectWorkload_init()
        {
            this._restorePrefs();
            var container = Dom.get(this.id + "-workload");
            container.innerHTML = '<div class="workload-bar">'
                    + '<span class="workload-nav-group">'
                    + '<button type="button" id="' + this.id + '-workload-previous" class="workload-nav" aria-label="' + $html(this.msg("workload.previous")) + '">&lsaquo;</button>'
                    + '<button type="button" id="' + this.id + '-workload-today" class="workload-nav">' + $html(this.msg("workload.today")) + '</button>'
                    + '<button type="button" id="' + this.id + '-workload-next" class="workload-nav" aria-label="' + $html(this.msg("workload.next")) + '">&rsaquo;</button>'
                    + '</span>'
                    + '<label for="' + this.id + '-workload-team">' + $html(this.msg("workload.team")) + '</label>'
                    + '<select id="' + this.id + '-workload-team"><option value="">' + $html(this.msg("workload.team.all")) + '</option></select>'
                    + '<span class="workload-legend">'
                    + '<span class="workload-legend-item workload-legend-ok">&lt; 80%</span>'
                    + '<span class="workload-legend-item workload-legend-high">80-100%</span>'
                    + '<span class="workload-legend-item workload-legend-over">&gt; 100%</span>'
                    + '</span>'
                    + '<span id="' + this.id + '-workload-info" class="workload-info"></span>'
                    + '<button type="button" id="' + this.id + '-workload-toggle" class="workload-toggle" aria-expanded="' + String(!this.collapsed) + '">'
                    + $html(this.msg(this.collapsed ? "workload.expand" : "workload.collapse")) + '</button></div>'
                    + '<div id="' + this.id + '-workload-body" class="workload-body' + (this.collapsed ? " hidden" : "") + '">'
                    + '<div id="' + this.id + '-workload-table" class="workload-table"></div>'
                    + '<div id="' + this.id + '-workload-tasks" class="workload-tasks"></div>'
                    + '</div>';

            Event.on(this.id + "-workload-previous", "click", function() { this._shift(-1); }, this, true);
            Event.on(this.id + "-workload-next", "click", function() { this._shift(1); }, this, true);
            Event.on(this.id + "-workload-today", "click", function() { this.from = null; this.load(); }, this, true);
            Event.on(this.id + "-workload-team", "change", this._onTeamChange, this, true);
            Event.on(this.id + "-workload-toggle", "click", this._onToggleCollapse, this, true);
            Event.on(this.id + "-workload-table", "click", this._onTableClick, this, true);
            Event.on(this.id + "-workload-tasks", "click", this._onTaskClick, this, true);
            YAHOO.Bubbling.on(this.projectList.scopeId + "dataItemUpdated", this.load, this);

            this._loadTeams();
            this.load();
        },

        _storageKey : function ProjectWorkload__storageKey()
        {
            return STORAGE_PREFIX + (this.projectList.options && this.projectList.options.siteId ? this.projectList.options.siteId : "default");
        },

        _restorePrefs : function ProjectWorkload__restorePrefs()
        {
            try
            {
                var raw = window.localStorage ? window.localStorage.getItem(this._storageKey()) : null;
                if (raw)
                {
                    var prefs = JSON.parse(raw);
                    if (typeof prefs.group === "string")
                    {
                        this.group = prefs.group;
                    }
                    if (typeof prefs.collapsed === "boolean")
                    {
                        this.collapsed = prefs.collapsed;
                    }
                }
            }
            catch (e)
            {
                // localStorage unavailable
            }
        },

        _savePrefs : function ProjectWorkload__savePrefs()
        {
            try
            {
                if (window.localStorage)
                {
                    window.localStorage.setItem(this._storageKey(), JSON.stringify({
                        group : this.group,
                        collapsed : this.collapsed
                    }));
                }
            }
            catch (e)
            {
                // localStorage unavailable
            }
        },

        msg : function ProjectWorkload_msg()
        {
            return this.projectList.msg.apply(this.projectList, arguments);
        },

        /**
         * Loads the plan of the current period and team.
         *
         * @method load
         */
        load : function ProjectWorkload_load()
        {
            var url = Alfresco.constants.PROXY_URI + WORKLOAD_URL + "?weeks=" + WEEKS + "&group=" + encodeURIComponent(this.group)
                    + "&site=" + encodeURIComponent(this.projectList.options.siteId || "") + (this.from ? "&from=" + this.from : "");

            Dom.addClass(this.id + "-workload-table", "workload-loading");
            if (!this.report)
            {
                // the first computation of a period can take several seconds on a large repository
                Dom.get(this.id + "-workload-table").innerHTML = '<div class="workload-empty">' + $html(this.msg("workload.loading")) + '</div>';
            }
            Alfresco.util.Ajax.jsonGet(
            {
                url : url,
                successCallback :
                {
                    fn : function(response)
                    {
                        this.report = response.json;
                        this.from = this.report.weeks[0];
                        this._render();
                    },
                    scope : this
                },
                failureMessage : this.msg("workload.failure")
            });
        },

        _shift : function ProjectWorkload__shift(direction)
        {
            var first = this._parseDate(this.from || this._defaultFrom());
            this.from = this._formatDate(new Date(first.getTime() + (direction * WEEKS_BEFORE_TODAY * DAYS_PER_WEEK * MS_PER_DAY)));
            this.selected = null;
            this.load();
        },

        _defaultFrom : function ProjectWorkload__defaultFrom()
        {
            return this.report ? this.report.weeks[0] : this._formatDate(new Date());
        },

        _onTeamChange : function ProjectWorkload__onTeamChange()
        {
            this.group = Dom.get(this.id + "-workload-team").value;
            this.selected = null;
            this._savePrefs();
            this.load();
        },

        _onToggleCollapse : function ProjectWorkload__onToggleCollapse()
        {
            this.collapsed = !this.collapsed;
            this._savePrefs();
            var body = Dom.get(this.id + "-workload-body");
            var toggle = Dom.get(this.id + "-workload-toggle");
            if (this.collapsed)
            {
                Dom.addClass(body, "hidden");
            }
            else
            {
                Dom.removeClass(body, "hidden");
            }
            toggle.setAttribute("aria-expanded", String(!this.collapsed));
            toggle.innerHTML = $html(this.msg(this.collapsed ? "workload.expand" : "workload.collapse"));
        },

        _loadTeams : function ProjectWorkload__loadTeams()
        {
            Alfresco.util.Ajax.jsonGet(
            {
                url : Alfresco.constants.PROXY_URI + GROUPS_URL,
                successCallback :
                {
                    fn : function(response)
                    {
                        var groups = response.json.data || [], select = Dom.get(this.id + "-workload-team");
                        for (var i = 0; i < groups.length; i++)
                        {
                            var option = document.createElement("option");
                            option.value = groups[i].fullName;
                            option.appendChild(document.createTextNode(groups[i].displayName));
                            select.appendChild(option);
                        }
                        if (this.group)
                        {
                            select.value = this.group;
                        }
                    },
                    scope : this
                }
            });
        },

        _render : function ProjectWorkload__render()
        {
            var report = this.report, html = '<table><thead><tr><th class="workload-resource">' + $html(this.msg("workload.resource"))
                    + '</th><th class="' + CLASS_CAPACITY + '">' + $html(this.msg("workload.capacity")) + '</th>';

            for (var w = 0; w < report.weeks.length; w++)
            {
                html += '<th class="workload-week' + (this._isCurrentWeek(report.weeks[w]) ? " workload-current" : "") + '">'
                        + $html(this._weekLabel(report.weeks[w])) + '</th>';
            }
            html += '</tr></thead><tbody>';
            for (var r = 0; r < report.resources.length; r++)
            {
                html += this._renderRow(report.resources[r]);
            }
            html += '</tbody>';
            if (report.resources.length > 0)
            {
                html += this._renderTotalFooter(report);
            }
            html += '</table>';
            if (report.resources.length === 0)
            {
                html += '<div class="workload-empty">' + $html(this.msg("workload.empty")) + '</div>';
            }

            Dom.removeClass(this.id + "-workload-table", "workload-loading");
            Dom.get(this.id + "-workload-table").innerHTML = html;
            Dom.get(this.id + "-workload-info").innerHTML = $html(this.msg(report.truncated ? "workload.info.truncated" : "workload.info",
                    report.taskCount));
            this._renderTasks();
        },

        _renderRow : function ProjectWorkload__renderRow(resource)
        {
            var html = '<tr><th class="workload-resource' + (resource.isGroup ? " workload-group" : "") + '">' + $html(resource.displayName)
                    + '</th><td class="' + CLASS_CAPACITY + (resource.capacityEditable ? " " + CLASS_EDITABLE : "") + '" ' + ATTR_RESOURCE + '="'
                    + $html(resource.nodeRef) + '" title="' + $html(this.msg(this._capacityTitleKey(resource))) + '">'
                    + this._formatHours(resource.capacity) + '</td>';

            for (var w = 0; w < resource.hours.length; w++)
            {
                var hours = resource.hours[w], selected = this.selected && this.selected.resource == resource.nodeRef
                        && this.selected.week == this.report.weeks[w];
                html += '<td class="' + CLASS_CELL + ' ' + this._loadClass(hours, resource.capacity) + (selected ? " " + CLASS_SELECTED : "") + '" '
                        + ATTR_RESOURCE + '="' + $html(resource.nodeRef) + '" ' + ATTR_WEEK + '="' + this.report.weeks[w] + '" title="'
                        + $html(this.msg("workload.cell.title", this._formatHours(hours), this._formatHours(resource.capacity), resource.tasks[w]))
                        + '">' + (hours > 0 ? this._formatHours(hours) : "") + '</td>';
            }
            return html + '</tr>';
        },

        _renderTotalFooter : function ProjectWorkload__renderTotalFooter(report)
        {
            var totalCapacity = 0, weekTotals = [];
            for (var w = 0; w < report.weeks.length; w++)
            {
                weekTotals.push(0);
            }
            for (var r = 0; r < report.resources.length; r++)
            {
                var res = report.resources[r];
                totalCapacity += res.capacity || 0;
                for (var j = 0; j < res.hours.length; j++)
                {
                    weekTotals[j] += res.hours[j] || 0;
                }
            }
            var html = '<tfoot><tr class="workload-total-row"><th class="workload-resource">' + $html(this.msg("workload.total"))
                    + '</th><td class="' + CLASS_CAPACITY + '">' + this._formatHours(totalCapacity) + '</td>';
            for (var k = 0; k < weekTotals.length; k++)
            {
                var h = weekTotals[k];
                html += '<td class="workload-total-cell ' + this._loadClass(h, totalCapacity) + '">' + (h > 0 ? this._formatHours(h) : "") + '</td>';
            }
            return html + '</tr></tfoot>';
        },

        _capacityTitleKey : function ProjectWorkload__capacityTitleKey(resource)
        {
            if (resource.isGroup)
            {
                return "workload.capacity.group";
            }
            return resource.capacityEditable ? "workload.capacity.edit" : "workload.capacity.readonly";
        },

        _loadClass : function ProjectWorkload__loadClass(hours, capacity)
        {
            if (hours <= 0)
            {
                return "workload-none";
            }
            if (capacity <= 0 || hours > capacity)
            {
                return "workload-over";
            }
            return hours >= capacity * HIGH_LOAD_RATIO ? "workload-high" : "workload-ok";
        },

        _onTableClick : function ProjectWorkload__onTableClick(e)
        {
            var target = Event.getTarget(e);
            if (Dom.hasClass(target, CLASS_CELL) && !Dom.hasClass(target, "workload-none"))
            {
                this.selected =
                {
                    resource : target.getAttribute(ATTR_RESOURCE),
                    week : target.getAttribute(ATTR_WEEK)
                };
                this._render();
            }
            else if (Dom.hasClass(target, CLASS_EDITABLE) && target.getAttribute(ATTR_RESOURCE))
            {
                this._openInlineCapacityEditor(target, target.getAttribute(ATTR_RESOURCE));
            }
        },

        /**
         * Inline numeric input inside the capacity cell (replaces window.prompt).
         */
        _openInlineCapacityEditor : function ProjectWorkload__openInlineCapacityEditor(cell, resourceNodeRef)
        {
            var resource = this._findResource(resourceNodeRef);
            if (!resource || !resource.capacityEditable || cell.getElementsByTagName("input").length > 0)
            {
                return;
            }
            var me = this, originalText = cell.innerHTML, committed = false;
            var input = document.createElement("input");
            input.type = "number";
            input.step = "0.5";
            input.min = "0";
            input.className = "workload-capacity-input";
            input.value = resource.capacity;
            cell.innerHTML = "";
            cell.appendChild(input);
            input.focus();
            input.select();

            var cancel = function()
            {
                if (!committed)
                {
                    committed = true;
                    cell.innerHTML = originalText;
                }
            };
            var commit = function()
            {
                if (committed)
                {
                    return;
                }
                committed = true;
                var parsed = parseFloat(input.value);
                if (isNaN(parsed) || parsed < 0 || parsed === resource.capacity)
                {
                    cell.innerHTML = originalText;
                    return;
                }
                me._saveCapacity(resourceNodeRef, parsed);
            };
            Event.on(input, "keydown", function(ev)
            {
                var key = ev.keyCode || ev.which;
                if (key === 13)
                {
                    Event.stopEvent(ev);
                    commit();
                }
                else if (key === 27)
                {
                    Event.stopEvent(ev);
                    cancel();
                }
            });
            Event.on(input, "blur", commit);
        },

        _saveCapacity : function ProjectWorkload__saveCapacity(resourceNodeRef, capacityValue)
        {
            var data = {};
            data[PROP_CAPACITY] = String(capacityValue);
            Alfresco.util.Ajax.jsonPost(
            {
                url : Alfresco.constants.PROXY_URI + "api/node/" + resourceNodeRef.replace(":/", "") + "/formprocessor",
                dataObj : data,
                successCallback :
                {
                    fn : this.load,
                    scope : this
                },
                failureMessage : this.msg("workload.capacity.failure")
            });
        },

        _findResource : function ProjectWorkload__findResource(nodeRef)
        {
            for (var i = 0; i < this.report.resources.length; i++)
            {
                if (this.report.resources[i].nodeRef == nodeRef)
                {
                    return this.report.resources[i];
                }
            }
            return null;
        },

        _renderTasks : function ProjectWorkload__renderTasks()
        {
            var container = Dom.get(this.id + "-workload-tasks"), selected = this.selected;
            if (!selected || !this._findResource(selected.resource))
            {
                container.innerHTML = "";
                return;
            }
            Alfresco.util.Ajax.jsonGet(
            {
                url : Alfresco.constants.PROXY_URI + WORKLOAD_URL + "?resource=" + encodeURIComponent(selected.resource) + "&week=" + selected.week
                        + "&site=" + encodeURIComponent(this.projectList.options.siteId || ""),
                successCallback :
                {
                    fn : function(response)
                    {
                        if (this.selected === selected)
                        {
                            container.innerHTML = this._tasksMarkup(response.json.tasks);
                        }
                    },
                    scope : this
                }
            });
        },

        _tasksMarkup : function ProjectWorkload__tasksMarkup(tasks)
        {
            var resource = this._findResource(this.selected.resource);
            var html = '<div class="workload-tasks-card"><div class="workload-tasks-header"><h3>'
                    + $html(this.msg("workload.tasks.title", resource.displayName, this._weekLabel(this.selected.week)))
                    + '</h3><button type="button" class="workload-tasks-close" aria-label="' + $html(this.msg("workload.tasks.close")) + '">&times;</button></div><ul>';
            for (var i = 0; i < tasks.length; i++)
            {
                var task = tasks[i];
                html += '<li><a href="#" class="workload-task-link" ' + ATTR_TASK + '="' + $html(task.nodeRef) + '" ' + ATTR_PROJECT + '="' + $html(task.projectNodeRef)
                        + '" title="' + $html(this.msg("workload.tasks.edit")) + '">' + $html(task.projectName + " - " + task.name) + '</a>'
                        + '<span class="workload-task-meta"><span class="workload-task-dates">' + $html(this._dayLabel(task.start) + " - " + this._dayLabel(task.end)) + '</span>'
                        + '<span class="workload-task-hours">' + this._formatHours(task.hours) + '</span></span></li>';
            }
            return html + '</ul></div>';
        },

        _onTaskClick : function ProjectWorkload__onTaskClick(e)
        {
            var target = Event.getTarget(e);
            if (Dom.hasClass(target, "workload-tasks-close"))
            {
                Event.stopEvent(e);
                this.selected = null;
                this._render();
                return;
            }
            if (target.getAttribute(ATTR_TASK))
            {
                Event.stopEvent(e);
                this.projectList.onActionShowTask("node-" + target.getAttribute(ATTR_TASK) + "|" + target.getAttribute(ATTR_PROJECT));
            }
        },

        _formatHours : function ProjectWorkload__formatHours(hours)
        {
            return this.msg("workload.hours", Math.round(hours * 10) / 10);
        },

        _isCurrentWeek : function ProjectWorkload__isCurrentWeek(weekStart)
        {
            var days = (this._parseDate(this.report.today).getTime() - this._parseDate(weekStart).getTime()) / MS_PER_DAY;
            return days >= 0 && days < DAYS_PER_WEEK;
        },

        _weekLabel : function ProjectWorkload__weekLabel(isoDate)
        {
            return this._dayLabel(isoDate);
        },

        _dayLabel : function ProjectWorkload__dayLabel(isoDate)
        {
            var parts = isoDate.split("-");
            return parts[2] + "/" + parts[1];
        },

        _parseDate : function ProjectWorkload__parseDate(isoDate)
        {
            var parts = isoDate.split("-");
            return new Date(Date.UTC(parseInt(parts[0], 10), parseInt(parts[1], 10) - 1, parseInt(parts[2], 10)));
        },

        _formatDate : function ProjectWorkload__formatDate(date)
        {
            var month = date.getUTCMonth() + 1, day = date.getUTCDate();
            return date.getUTCFullYear() + "-" + (month < 10 ? "0" : "") + month + "-" + (day < 10 ? "0" : "") + day;
        }
    };
})();
