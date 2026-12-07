/**
 * Kanban board of the tasks or of the projects, one column per state, per legend or per task in
 * progress. Each column loads its own cards page by page, so a board stays light whatever the number
 * of projects. A legend picked in the bar of the list restricts the board to that legend.
 * Dragging a card to another column changes its state or its legend. On the boards without a
 * "Completed" column, a task is submitted from its card.
 *
 * @namespace beCPG
 * @class beCPG.component.ProjectKanban
 */
(function()
{
    var Dom = YAHOO.util.Dom, Event = YAHOO.util.Event, $html = Alfresco.util.encodeHTML;

    var MODE_TASKS = "tasks";
    var MODE_PROJECTS = "projects";
    var GROUP_STATE = "state";
    var GROUP_LEGEND = "legend";
    var GROUP_TASK = "task";
    var TASK_NAMES_URL = "becpg/project/kanban/tasknames";
    var MAX_TASK_COLUMNS = 12;
    var PROP_LEGENDS = "prop_pjt_projectLegends";
    var QUERY_AND = " AND ";
    var CLASS_HIDDEN = "hidden";
    var PAGE_SIZE = 20;
    // a list never returns more results than this
    var MAX_LISTED = 1000;
    var DD_GROUP = "project-kanban";
    var FILTER_FORM_ID = "filterform";
    var STATE_IN_PROGRESS = "InProgress";
    var STATE_COMPLETED = "Completed";
    var STATE_PLANNED = "Planned";
    var TASK_STATES = [ STATE_PLANNED, STATE_IN_PROGRESS, "OnHold", STATE_COMPLETED, "Cancelled" ];
    var PROJECT_STATES = [ STATE_PLANNED, STATE_IN_PROGRESS, "OnHold", STATE_COMPLETED, "Cancelled" ];
    var TASK_FIELDS = [ "pjt_tlTaskName", "pjt_tlState", "pjt_tlStart", "pjt_tlEnd", "pjt_completionPercent", "pjt_tlResources",
            "pjt_tlTaskLegend", "pjt_tlIsMilestone", "pjt_tlWork", "pjt_tlDuration", "pjt_project|cm_name|bcpg_code" ];
    var PROJECT_FIELDS = [ "cm_name", "bcpg_code", "pjt_projectState", "pjt_projectDueDate", "pjt_completionPercent", "pjt_projectManager" ];
    var CLASS_CARD = "kanban-card";
    var CLASS_DRAGGABLE = "kanban-draggable";
    var CLASS_DROP_OVER = "kanban-drop-over";
    var CLASS_MORE = "kanban-more";
    var CLASS_SUBMIT = "kanban-card-submit";
    var CLASS_COLUMN = "kanban-column";
    var CLASS_COLLAPSED = "kanban-column-collapsed";
    var CLASS_COLLAPSE_BTN = "kanban-column-collapse";
    var ATTR_COLUMN = "data-column";
    var ATTR_CARD = "data-card";
    var MS_PER_DAY = 24 * 3600 * 1000;
    var STORAGE_PREFIX = "becpg.project.kanban.";

    /**
     * @param htmlId {String} id of the project list component, the board is drawn in "<htmlId>-kanban"
     * @param projectList {beCPG.component.ProjectList} the list, used for messages, legends and dialogs
     * @constructor
     */
    beCPG.component.ProjectKanban = function(htmlId, projectList)
    {
        this.id = htmlId;
        this.projectList = projectList;
        this.mode = MODE_TASKS;
        this.groupBy = GROUP_STATE;
        this.mine = false;
        this.legend = null;
        this.filterText = "";
        this.collapsedColumns = {};
        this.columns = [];
        this.cards = {};
        this.dragDrops = [];
        return this;
    };

    beCPG.component.ProjectKanban.prototype =
    {
        /**
         * Draws the controls and loads the board.
         *
         * @method init
         */
        init : function ProjectKanban_init()
        {
            this._restorePrefs();
            Dom.get(this.id + "-kanban").innerHTML = '<div class="kanban-bar">'
                    + this._selectMarkup("mode", [ MODE_TASKS, MODE_PROJECTS ])
                    + this._selectMarkup("group", [ GROUP_STATE, GROUP_LEGEND, GROUP_TASK ])
                    + '<span class="kanban-mine"><input type="checkbox" id="' + this.id + '-kanban-mine"/><label for="' + this.id
                    + '-kanban-mine" id="' + this.id + '-kanban-mine-label"></label></span>'
                    + '<input type="search" id="' + this.id + '-kanban-filter" class="kanban-filter" placeholder="'
                    + $html(this.msg("kanban.filter.placeholder")) + '" aria-label="' + $html(this.msg("kanban.filter.placeholder")) + '" />'
                    + '</div><div id="' + this.id + '-kanban-board" class="kanban-board"></div>';

            Dom.get(this.id + "-kanban-mode").value = this.mode;
            Dom.get(this.id + "-kanban-group").value = this.groupBy;
            Dom.get(this.id + "-kanban-mine").checked = this.mine;

            Event.on(this.id + "-kanban-mode", "change", this._onControlChange, this, true);
            Event.on(this.id + "-kanban-group", "change", this._onControlChange, this, true);
            Event.on(this.id + "-kanban-mine", "click", this._onControlChange, this, true);
            Event.on(this.id + "-kanban-filter", "input", this._onFilterInput, this, true);
            Event.on(this.id + "-kanban-board", "click", this._onBoardClick, this, true);
            this.load();
        },

        _storageKey : function ProjectKanban__storageKey()
        {
            return STORAGE_PREFIX + (this.projectList.options && this.projectList.options.siteId ? this.projectList.options.siteId : "default");
        },

        _restorePrefs : function ProjectKanban__restorePrefs()
        {
            try
            {
                var raw = window.localStorage ? window.localStorage.getItem(this._storageKey()) : null;
                if (raw)
                {
                    var prefs = JSON.parse(raw);
                    if (prefs.mode == MODE_TASKS || prefs.mode == MODE_PROJECTS)
                    {
                        this.mode = prefs.mode;
                    }
                    if (prefs.groupBy == GROUP_STATE || prefs.groupBy == GROUP_LEGEND || prefs.groupBy == GROUP_TASK)
                    {
                        this.groupBy = prefs.groupBy;
                    }
                    if (typeof prefs.mine === "boolean")
                    {
                        this.mine = prefs.mine;
                    }
                    if (prefs.collapsedColumns && typeof prefs.collapsedColumns === "object")
                    {
                        this.collapsedColumns = prefs.collapsedColumns;
                    }
                }
            }
            catch (e)
            {
                // localStorage unavailable
            }
        },

        _savePrefs : function ProjectKanban__savePrefs()
        {
            try
            {
                if (window.localStorage)
                {
                    window.localStorage.setItem(this._storageKey(), JSON.stringify({
                        mode : this.mode,
                        groupBy : this.groupBy,
                        mine : this.mine,
                        collapsedColumns : this.collapsedColumns
                    }));
                }
            }
            catch (e)
            {
                // localStorage unavailable
            }
        },

        msg : function ProjectKanban_msg()
        {
            return this.projectList.msg.apply(this.projectList, arguments);
        },

        _selectMarkup : function ProjectKanban__selectMarkup(name, values)
        {
            var html = '<label for="' + this.id + '-kanban-' + name + '">' + $html(this.msg("kanban." + name)) + '</label><select id="' + this.id
                    + '-kanban-' + name + '">';
            for (var i = 0; i < values.length; i++)
            {
                html += '<option value="' + values[i] + '">' + $html(this.msg("kanban." + name + "." + values[i])) + '</option>';
            }
            return html + '</select>';
        },

        _onControlChange : function ProjectKanban__onControlChange()
        {
            this.mode = Dom.get(this.id + "-kanban-mode").value;
            this.groupBy = Dom.get(this.id + "-kanban-group").value;
            this.mine = Dom.get(this.id + "-kanban-mine").checked;
            this._savePrefs();
            this.load();
        },

        _onFilterInput : function ProjectKanban__onFilterInput()
        {
            var input = Dom.get(this.id + "-kanban-filter");
            this.filterText = input ? String(input.value || "").toLowerCase().replace(/^\s+|\s+$/g, "") : "";
            this._applyQuickFilter(Dom.get(this.id + "-kanban-board"));
        },

        _applyQuickFilter : function ProjectKanban__applyQuickFilter(root)
        {
            if (!root)
            {
                return;
            }
            var cards = Dom.getElementsByClassName(CLASS_CARD, "div", root);
            for (var i = 0; i < cards.length; i++)
            {
                var matches = !this.filterText || String(cards[i].textContent || "").toLowerCase().indexOf(this.filterText) !== -1;
                if (matches)
                {
                    Dom.removeClass(cards[i], CLASS_HIDDEN);
                }
                else
                {
                    Dom.addClass(cards[i], CLASS_HIDDEN);
                }
            }
        },

        /**
         * Restricts the board to one legend, or shows every legend again.
         *
         * @method setLegend
         * @param legend {String} node reference of the legend, null for all of them
         */
        setLegend : function ProjectKanban_setLegend(legend)
        {
            this.legend = legend;
            this.load();
        },

        /**
         * The board grouped by task in progress shows tasks, whatever the cards asked for.
         */
        _showsTasks : function ProjectKanban__showsTasks()
        {
            return this.mode == MODE_TASKS || this.groupBy == GROUP_TASK;
        },

        /**
         * A legend is searched through the filter form, which cannot be narrowed to the current user.
         */
        _ignoresMine : function ProjectKanban__ignoresMine()
        {
            return this.groupBy == GROUP_LEGEND || !!this.legend;
        },

        /**
         * Rebuilds the columns and loads the first page of each.
         *
         * @method load
         */
        load : function ProjectKanban_load()
        {
            this._unregisterDragDrop();
            this.cards = {};
            this.columns = [];
            Dom.get(this.id + "-kanban-mode").disabled = this.groupBy == GROUP_TASK;
            Dom.get(this.id + "-kanban-mine").disabled = this._ignoresMine();
            Dom.get(this.id + "-kanban-mine-label").innerHTML = $html(this.msg("kanban.mine." + (this._showsTasks() ? MODE_TASKS : MODE_PROJECTS)));

            if (this.groupBy == GROUP_TASK)
            {
                this._loadTaskColumns();
            }
            else
            {
                this._showColumns(this.groupBy == GROUP_STATE ? this._stateColumns() : this._legendColumns(), "kanban.empty.legends");
            }
        },

        _loadTaskColumns : function ProjectKanban__loadTaskColumns()
        {
            var options = this.projectList.options, mine = this.mine && !this._ignoresMine();
            Dom.get(this.id + "-kanban-board").innerHTML = "";
            Alfresco.util.Ajax.jsonGet(
            {
                url : Alfresco.constants.PROXY_URI + TASK_NAMES_URL + "?max=" + MAX_TASK_COLUMNS + "&mine=" + mine + "&site="
                        + encodeURIComponent(options.siteId || ""),
                successCallback :
                {
                    fn : function(response)
                    {
                        if (this.groupBy == GROUP_TASK)
                        {
                            this._showColumns(this._taskColumns(response.json), "kanban.empty.tasks");
                        }
                    },
                    scope : this
                },
                failureMessage : this.msg("kanban.failure")
            });
        },

        /**
         * One column per task name, then one for the tasks whose name has no column.
         */
        _taskColumns : function ProjectKanban__taskColumns(json)
        {
            var columns = [], names = [];
            for (var i = 0; i < json.columns.length; i++)
            {
                names.push(json.columns[i].name);
                columns.push(
                {
                    value : json.columns[i].name,
                    label : json.columns[i].name,
                    color : null
                });
            }
            if (json.others > 0)
            {
                columns.push(
                {
                    value : null,
                    label : this.msg("kanban.column.others"),
                    color : null,
                    excluded : names
                });
            }
            return columns;
        },

        _showColumns : function ProjectKanban__showColumns(columns, emptyMessage)
        {
            this.columns = columns;
            var html = "";
            for (var i = 0; i < this.columns.length; i++)
            {
                html += this._columnMarkup(this.columns[i], i);
            }
            Dom.get(this.id + "-kanban-board").innerHTML = html || '<div class="kanban-empty">' + $html(this.msg(emptyMessage)) + '</div>';

            for (var j = 0; j < this.columns.length; j++)
            {
                this._registerDropTarget(j);
                this._loadColumn(j);
            }
        },

        _stateColumns : function ProjectKanban__stateColumns()
        {
            var states = this._showsTasks() ? TASK_STATES : PROJECT_STATES, columns = [];
            for (var i = 0; i < states.length; i++)
            {
                columns.push(
                {
                    value : states[i],
                    label : this.msg("kanban.state." + states[i]),
                    color : null
                });
            }
            return columns;
        },

        _legendColumns : function ProjectKanban__legendColumns()
        {
            var legends = this.projectList.taskLegends || [], columns = [];
            for (var i = 0; i < legends.length; i++)
            {
                if (this.legend && this.legend != legends[i].id)
                {
                    continue;
                }
                columns.push(
                {
                    value : legends[i].id,
                    label : legends[i].label,
                    color : legends[i].color
                });
            }
            return columns;
        },

        _columnKey : function ProjectKanban__columnKey(column)
        {
            return this.groupBy + ":" + String(column.value || "");
        },

        _columnMarkup : function ProjectKanban__columnMarkup(column, index)
        {
            var dotStyle = column.color ? ' style="background-color:#' + $html(column.color) + '"' : "";
            var collapsed = !!this.collapsedColumns[this._columnKey(column)];
            return '<div class="kanban-column kanban-column-' + $html(this.groupBy == GROUP_STATE ? column.value : this.groupBy)
                    + (collapsed ? " " + CLASS_COLLAPSED : "") + '" '
                    + ATTR_COLUMN + '="' + index + '" id="' + this.id + '-kanban-column-' + index + '">'
                    + '<div class="kanban-column-title"><span class="kanban-column-heading"><span class="kanban-column-dot"' + dotStyle + '></span>'
                    + '<span class="kanban-column-label">' + $html(column.label) + '</span></span>'
                    + '<span class="kanban-column-meta">'
                    + '<span class="kanban-col-work" id="' + this.id + '-kanban-work-' + index + '"></span>'
                    + '<span class="kanban-count" id="' + this.id + '-kanban-count-' + index + '"></span>'
                    + '<button type="button" class="' + CLASS_COLLAPSE_BTN + '" aria-expanded="' + String(!collapsed) + '" title="'
                    + $html(this.msg(collapsed ? "kanban.column.expand" : "kanban.column.collapse")) + '">'
                    + (collapsed ? "&rsaquo;" : "&lsaquo;") + '</button>'
                    + '</span></div>'
                    + '<div class="kanban-cards" id="' + this.id + '-kanban-cards-' + index + '"></div></div>';
        },

        /**
         * The boards by legend and by task show what is in progress, as the legend pills of the list do.
         */
        _columnFilter : function ProjectKanban__columnFilter(column)
        {
            var tasks = this._showsTasks(), state = this.groupBy == GROUP_STATE ? column.value : STATE_IN_PROGRESS;
            var query = "+@pjt\\:" + (tasks ? "tlState" : "projectState") + ":\"" + state + "\""
                    + (this.groupBy == GROUP_TASK ? QUERY_AND + this._taskNameQuery(column) : "");
            if (this._ignoresMine())
            {
                var criteria = {};
                criteria[PROP_LEGENDS] = this.groupBy == GROUP_LEGEND ? column.value : this.legend;
                criteria[tasks ? "prop_pjt_tlState" : "prop_pjt_projectState"] = state;
                return {
                    filterId : FILTER_FORM_ID,
                    filterData : YAHOO.lang.JSON.stringify(criteria),
                    filterParams : this.groupBy == GROUP_TASK ? "fts(" + query + ")" : ""
                };
            }
            return {
                filterId : this.mine ? (tasks ? "my-tasks" : "my-projects") : (tasks ? "tasks" : "projects"),
                filterData : state,
                filterParams : "fts(" + query + ")"
            };
        },

        /**
         * Exact match on the task name, or on none of the names that have a column of their own.
         */
        _taskNameQuery : function ProjectKanban__taskNameQuery(column)
        {
            if (!column.excluded)
            {
                return "+" + this._taskNameTerm(column.value);
            }
            var terms = [];
            for (var i = 0; i < column.excluded.length; i++)
            {
                terms.push("-" + this._taskNameTerm(column.excluded[i]));
            }
            return terms.join(QUERY_AND);
        },

        _taskNameTerm : function ProjectKanban__taskNameTerm(name)
        {
            return "=@pjt\\:tlTaskName:\"" + String(name).replace(/\\/g, "\\\\").replace(/"/g, "\\\"") + "\"";
        },

        _loadColumn : function ProjectKanban__loadColumn(index)
        {
            var column = this.columns[index], tasks = this._showsTasks(), options = this.projectList.options;
            column.page = (column.page || 0) + 1;

            Alfresco.util.Ajax.jsonPost(
            {
                url : options.dataUrl + "?itemType=" + encodeURIComponent(tasks ? "pjt:taskList" : "pjt:project") + "&dataListName=projectList&pageSize="
                        + PAGE_SIZE + "&site=" + encodeURIComponent(options.siteId || "") + options.extraDataParams,
                dataObj :
                {
                    fields : tasks ? TASK_FIELDS : PROJECT_FIELDS,
                    page : column.page,
                    pageSize : PAGE_SIZE,
                    extraParams : tasks ? MODE_TASKS : null,
                    queryExecutionId : column.queryExecutionId,
                    filter : this._columnFilter(column)
                },
                successCallback :
                {
                    fn : function(response)
                    {
                        if (this.columns[index] === column)
                        {
                            column.queryExecutionId = response.json.queryExecutionId;
                            this._appendCards(index, response.json);
                        }
                    },
                    scope : this
                },
                failureMessage : this.msg("kanban.failure")
            });
        },

        _appendCards : function ProjectKanban__appendCards(index, json)
        {
            var column = this.columns[index], container = Dom.get(this.id + "-kanban-cards-" + index), items = (json.items || []).slice(0), html = "";
            var more = Dom.getElementsByClassName(CLASS_MORE, "a", container)[0];
            if (more)
            {
                container.removeChild(more);
            }
            this._sortByDueDate(items);
            column.workHours = column.workHours || 0;
            column.durationDays = column.durationDays || 0;
            for (var i = 0; i < items.length; i++)
            {
                this.cards[items[i].nodeRef] = items[i];
                if (this._showsTasks() && items[i].itemData)
                {
                    var workField = items[i].itemData["prop_pjt_tlWork"];
                    var durField = items[i].itemData["prop_pjt_tlDuration"];
                    if (workField && workField.value)
                    {
                        column.workHours += parseFloat(workField.value) || 0;
                    }
                    if (durField && durField.value)
                    {
                        column.durationDays += parseFloat(durField.value) || 0;
                    }
                }
                html += this._cardMarkup(items[i]);
            }
            var shown = ((column.page - 1) * PAGE_SIZE) + items.length;
            if (json.totalRecords > shown)
            {
                html += '<a href="#" class="' + CLASS_MORE + '">' + $html(this.msg("kanban.more", json.totalRecords - shown)) + '</a>';
            }
            else if (json.totalRecords === 0 && this.groupBy != GROUP_TASK)
            {
                html += '<div class="kanban-column-empty">' + $html(this.msg("kanban.column.empty")) + '</div>';
            }
            container.insertAdjacentHTML("beforeend", html);
            Dom.get(this.id + "-kanban-count-" + index).innerHTML = $html(json.totalRecords >= MAX_LISTED ? this.msg("kanban.count.max", MAX_LISTED)
                    : json.totalRecords);
            this._updateColumnWork(index, column);
            if (this.groupBy == GROUP_TASK && json.totalRecords === 0)
            {
                // the legend picked in the bar can leave a task name without any card
                Dom.addClass(this.id + "-kanban-column-" + index, CLASS_HIDDEN);
            }
            this._applyQuickFilter(container);
            this._registerDraggables(container);
        },

        _sortByDueDate : function ProjectKanban__sortByDueDate(items)
        {
            var dueKey = this._showsTasks() ? "prop_pjt_tlEnd" : "prop_pjt_projectDueDate";
            items.sort(function(a, b)
            {
                var da = a.itemData && a.itemData[dueKey] && a.itemData[dueKey].value ? Date.parse(a.itemData[dueKey].value) : Number.MAX_VALUE;
                var db = b.itemData && b.itemData[dueKey] && b.itemData[dueKey].value ? Date.parse(b.itemData[dueKey].value) : Number.MAX_VALUE;
                return (isNaN(da) ? Number.MAX_VALUE : da) - (isNaN(db) ? Number.MAX_VALUE : db);
            });
        },

        _updateColumnWork : function ProjectKanban__updateColumnWork(index, column)
        {
            var workEl = Dom.get(this.id + "-kanban-work-" + index);
            if (!workEl || !this._showsTasks())
            {
                return;
            }
            if (column.workHours > 0)
            {
                workEl.innerHTML = $html(this.msg("workload.hours", Math.round(column.workHours * 10) / 10));
            }
            else if (column.durationDays > 0)
            {
                workEl.innerHTML = $html(this.msg("kanban.days", Math.round(column.durationDays * 10) / 10));
            }
            else
            {
                workEl.innerHTML = "";
            }
        },

        _cardMarkup : function ProjectKanban__cardMarkup(item)
        {
            var data = item.itemData, tasks = this._showsTasks(), byTask = this.groupBy == GROUP_TASK;
            var draggable = this._isDraggable(item);
            var taskName = this._value(data["prop_pjt_tlTaskName"]), project = this._projectLabel(data["dt_pjt_project"]);
            var title = tasks ? (byTask ? project : taskName) : this._value(data["prop_cm_name"]);
            var subtitle = tasks ? (byTask ? taskName : project) : this._value(data["prop_bcpg_code"]);
            var due = tasks ? data["prop_pjt_tlEnd"] : data["prop_pjt_projectDueDate"];
            var percent = data["prop_pjt_completionPercent"] && data["prop_pjt_completionPercent"].value ? data["prop_pjt_completionPercent"].value : 0;
            var people = tasks ? data["assoc_pjt_tlResources"] : data["assoc_pjt_projectManager"];

            return '<div class="' + CLASS_CARD + (draggable ? " " + CLASS_DRAGGABLE : "") + (this._isLate(item, due) ? " kanban-late" : "") + '" '
                    + ATTR_CARD + '="' + $html(item.nodeRef) + '" id="' + this.id + '-kanban-card-' + $html(item.nodeRef.split("/").pop()) + '">'
                    + this._legendMarkup(tasks ? data["assoc_pjt_tlTaskLegend"] : null)
                    + '<div class="kanban-card-header"><a href="#" class="kanban-card-title">' + $html(title) + '</a>'
                    + (tasks && this._canEdit(item) ? this._submitMarkup() : "") + '</div>'
                    + '<div class="kanban-card-subtitle">' + $html(subtitle) + '</div>'
                    + '<div class="kanban-card-footer"><span class="kanban-card-due">' + $html(due && due.value ? due.displayValue : "") + '</span>'
                    + '<span class="kanban-card-people">' + $html(this._names(people)) + '</span></div>'
                    + '<div class="kanban-progress"><div style="width:' + Math.min(100, Math.max(0, percent)) + '%"></div></div></div>';
        },

        /**
         * The style sheet only shows the action on the boards without a "Completed" column to drag the card to.
         */
        _submitMarkup : function ProjectKanban__submitMarkup()
        {
            return '<a href="#" class="' + CLASS_SUBMIT + '" title="' + $html(this.msg("link.title.submit-task")) + '"></a>';
        },

        _value : function ProjectKanban__value(field)
        {
            return field && field.displayValue != null ? String(field.displayValue) : "";
        },

        _projectLabel : function ProjectKanban__projectLabel(project)
        {
            if (!project || !project.itemData)
            {
                return "";
            }
            var code = this._value(project.itemData["prop_bcpg_code"]), name = this._value(project.itemData["prop_cm_name"]);
            return code ? code + " - " + name : name;
        },

        _names : function ProjectKanban__names(associations)
        {
            var names = [];
            if (associations && associations.length === undefined)
            {
                associations = [ associations ];
            }
            for (var i = 0; associations && i < associations.length; i++)
            {
                names.push(associations[i].displayValue);
            }
            return names.join(", ");
        },

        _legendMarkup : function ProjectKanban__legendMarkup(legends)
        {
            if (!legends || legends.length === 0)
            {
                return "";
            }
            var known = this.projectList.taskLegends || [];
            for (var i = 0; i < known.length; i++)
            {
                if (known[i].id == legends[0].value)
                {
                    return '<div class="kanban-card-legend-tag"><span class="kanban-card-legend-dot" style="background-color:#' + $html(known[i].color)
                            + '"></span><span class="kanban-card-legend-label">' + $html(known[i].label) + '</span></div>';
                }
            }
            return "";
        },

        _isLate : function ProjectKanban__isLate(item, due)
        {
            var state = item.itemData[this._showsTasks() ? "prop_pjt_tlState" : "prop_pjt_projectState"];
            if (!due || !due.value || !state || (state.value != STATE_IN_PROGRESS && state.value != STATE_PLANNED))
            {
                return false;
            }
            return Alfresco.util.fromISO8601(due.value).getTime() + MS_PER_DAY < new Date().getTime();
        },

        _canEdit : function ProjectKanban__canEdit(item)
        {
            return !!(item.permissions && item.permissions.userAccess && item.permissions.userAccess.edit);
        },

        /**
         * The legends of a project are computed from its tasks, and a task is not renamed by moving
         * its card: those cards stay in their column.
         */
        _isDraggable : function ProjectKanban__isDraggable(item)
        {
            return this._canEdit(item) && this.groupBy != GROUP_TASK && !(this.mode == MODE_PROJECTS && this.groupBy == GROUP_LEGEND);
        },

        _onBoardClick : function ProjectKanban__onBoardClick(e)
        {
            var target = Event.getTarget(e);
            if (Dom.hasClass(target, CLASS_COLLAPSE_BTN))
            {
                Event.stopEvent(e);
                this._toggleColumnCollapse(Dom.getAncestorByClassName(target, CLASS_COLUMN), target);
            }
            else if (Dom.hasClass(target, CLASS_MORE))
            {
                Event.stopEvent(e);
                this._loadColumn(parseInt(Dom.getAncestorByClassName(target, CLASS_COLUMN).getAttribute(ATTR_COLUMN), 10));
            }
            else if (Dom.hasClass(target, "kanban-card-title"))
            {
                Event.stopEvent(e);
                this._openCard(this.cards[Dom.getAncestorByClassName(target, CLASS_CARD).getAttribute(ATTR_CARD)]);
            }
            else if (Dom.hasClass(target, CLASS_SUBMIT))
            {
                Event.stopEvent(e);
                this._confirmSubmit(Dom.getAncestorByClassName(target, CLASS_CARD));
            }
        },

        _toggleColumnCollapse : function ProjectKanban__toggleColumnCollapse(colEl, btn)
        {
            if (!colEl)
            {
                return;
            }
            var index = parseInt(colEl.getAttribute(ATTR_COLUMN), 10);
            var column = this.columns[index];
            var collapsed = !Dom.hasClass(colEl, CLASS_COLLAPSED);
            if (collapsed)
            {
                Dom.addClass(colEl, CLASS_COLLAPSED);
            }
            else
            {
                Dom.removeClass(colEl, CLASS_COLLAPSED);
            }
            if (btn)
            {
                btn.setAttribute("aria-expanded", String(!collapsed));
                btn.setAttribute("title", this.msg(collapsed ? "kanban.column.expand" : "kanban.column.collapse"));
                btn.innerHTML = collapsed ? "&rsaquo;" : "&lsaquo;";
            }
            if (column)
            {
                var key = this._columnKey(column);
                if (collapsed)
                {
                    this.collapsedColumns[key] = true;
                }
                else
                {
                    delete this.collapsedColumns[key];
                }
                this._savePrefs();
            }
        },

        _confirmSubmit : function ProjectKanban__confirmSubmit(cardEl)
        {
            var me = this;
            Alfresco.util.PopupManager.displayPrompt(
            {
                title : this.msg("message.confirm.submit-task.title"),
                text : this.msg("message.confirm.submit-task.description"),
                buttons : [
                {
                    text : this.msg("button.submit"),
                    handler : function()
                    {
                        this.destroy();
                        me._submitTask(cardEl);
                    }
                },
                {
                    text : this.msg("button.cancel"),
                    handler : function()
                    {
                        this.destroy();
                    },
                    isDefault : true
                } ]
            });
        },

        /**
         * A submitted task goes to the "Completed" column, or leaves a board that has none.
         */
        _submitTask : function ProjectKanban__submitTask(cardEl)
        {
            this._completeTask(this.cards[cardEl.getAttribute(ATTR_CARD)],
            {
                cardEl : cardEl,
                fromEl : Dom.getAncestorByClassName(cardEl, CLASS_COLUMN),
                toEl : this._columnElement(STATE_COMPLETED)
            });
        },

        _columnElement : function ProjectKanban__columnElement(state)
        {
            for (var i = 0; this.groupBy == GROUP_STATE && i < this.columns.length; i++)
            {
                if (this.columns[i].value == state)
                {
                    return Dom.get(this.id + "-kanban-column-" + i);
                }
            }
            return null;
        },

        _completeTask : function ProjectKanban__completeTask(item, move)
        {
            this._post(Alfresco.constants.PROXY_URI + "becpg/project/complete/task?nodeRef=" + item.nodeRef, {}, move);
        },

        _openCard : function ProjectKanban__openCard(item)
        {
            if (this._showsTasks())
            {
                var project = item.itemData["dt_pjt_project"];
                this.projectList.onActionShowTask("node-" + item.nodeRef + "|" + (project ? project.nodeRef : ""));
            }
            else
            {
                window.location = beCPG.util.entityURL(this.projectList.options.siteId, item.nodeRef, "pjt:project");
            }
        },

        _registerDropTarget : function ProjectKanban__registerDropTarget(index)
        {
            this.dragDrops.push(new YAHOO.util.DDTarget(this.id + "-kanban-column-" + index, DD_GROUP));
        },

        _registerDraggables : function ProjectKanban__registerDraggables(container)
        {
            var cards = Dom.getElementsByClassName(CLASS_DRAGGABLE, "div", container), me = this;
            for (var i = 0; i < cards.length; i++)
            {
                if (!cards[i].getAttribute("data-dd"))
                {
                    cards[i].setAttribute("data-dd", "true");
                    this.dragDrops.push(this._createDraggable(cards[i], me));
                }
            }
        },

        _createDraggable : function ProjectKanban__createDraggable(cardEl, me)
        {
            var dd = new YAHOO.util.DDProxy(cardEl, DD_GROUP,
            {
                resizeFrame : true
            });
            dd.onDragEnter = function(e, targetId)
            {
                Dom.addClass(targetId, CLASS_DROP_OVER);
            };
            dd.onDragOut = function(e, targetId)
            {
                Dom.removeClass(targetId, CLASS_DROP_OVER);
            };
            // by default the dragged element is left where the proxy was dropped: the card stays in the flow of its column
            dd.endDrag = function()
            {
            };
            dd.onDragDrop = function(e, targetId)
            {
                Dom.removeClass(targetId, CLASS_DROP_OVER);
                me._onCardDropped(cardEl, Dom.get(targetId));
            };
            return dd;
        },

        _unregisterDragDrop : function ProjectKanban__unregisterDragDrop()
        {
            for (var i = 0; i < this.dragDrops.length; i++)
            {
                this.dragDrops[i].unreg();
            }
            this.dragDrops = [];
        },

        _onCardDropped : function ProjectKanban__onCardDropped(cardEl, columnEl)
        {
            var fromEl = Dom.getAncestorByClassName(cardEl, CLASS_COLUMN);
            if (!columnEl || !fromEl || fromEl === columnEl || !columnEl.getAttribute(ATTR_COLUMN))
            {
                return;
            }
            var item = this.cards[cardEl.getAttribute(ATTR_CARD)];
            var from = this.columns[parseInt(fromEl.getAttribute(ATTR_COLUMN), 10)];
            var to = this.columns[parseInt(columnEl.getAttribute(ATTR_COLUMN), 10)];
            var move =
            {
                cardEl : cardEl,
                fromEl : fromEl,
                toEl : columnEl
            };
            if (this.groupBy == GROUP_LEGEND)
            {
                this._saveNode(item, this._legendChange(from, to), move);
            }
            else
            {
                this._changeState(item, from.value, to.value, move);
            }
        },

        _legendChange : function ProjectKanban__legendChange(from, to)
        {
            return {
                "assoc_pjt_tlTaskLegend_added" : to.value,
                "assoc_pjt_tlTaskLegend_removed" : from.value
            };
        },

        /**
         * Completing a task goes through the project service, which closes its workflow and starts
         * the next tasks. A task cannot go back to "Planned" and is only completed once started.
         */
        _changeState : function ProjectKanban__changeState(item, fromState, toState, move)
        {
            var tasks = this._showsTasks();
            if (tasks && (toState == STATE_PLANNED || (toState == STATE_COMPLETED && fromState != STATE_IN_PROGRESS)))
            {
                Alfresco.util.PopupManager.displayMessage(
                {
                    text : this.msg("kanban.transition.refused")
                });
                return;
            }
            if (tasks && toState == STATE_COMPLETED)
            {
                this._completeTask(item, move);
                return;
            }
            var data = {};
            data[tasks ? "prop_pjt_tlState" : "prop_pjt_projectState"] = toState;
            this._saveNode(item, data, move);
        },

        _saveNode : function ProjectKanban__saveNode(item, data, move)
        {
            this._post(Alfresco.constants.PROXY_URI + "api/node/" + item.nodeRef.replace(":/", "") + "/formprocessor", data, move);
        },

        _post : function ProjectKanban__post(url, data, move)
        {
            Alfresco.util.Ajax.jsonPost(
            {
                url : url,
                dataObj : data,
                successCallback :
                {
                    fn : function()
                    {
                        this._moveCard(move);
                    },
                    scope : this
                },
                failureMessage : this.msg("kanban.move.failure")
            });
        },

        /**
         * The card is moved on the page rather than read again: the lists come from the search
         * index, which only shows the change a few seconds later.
         */
        _moveCard : function ProjectKanban__moveCard(move)
        {
            this._shiftCount(move.fromEl, -1);
            if (!move.toEl)
            {
                move.cardEl.parentNode.removeChild(move.cardEl);
                return;
            }
            var cards = Dom.getElementsByClassName("kanban-cards", "div", move.toEl)[0];
            cards.insertBefore(move.cardEl, cards.firstChild);
            this._shiftCount(move.toEl, 1);
        },

        _shiftCount : function ProjectKanban__shiftCount(columnEl, delta)
        {
            var countEl = Dom.getElementsByClassName("kanban-count", "span", columnEl)[0], count = parseInt(countEl.innerHTML, 10);
            // a capped counter ("1000+") stays as it is
            if (String(count) == countEl.innerHTML)
            {
                countEl.innerHTML = count + delta;
            }
        }
    };
})();
