/**
 * Kanban board of the tasks or of the projects, one column per state or per legend. Each column
 * loads its own cards page by page, so a board stays light whatever the number of projects.
 * Dragging a card to another column changes its state or its legend.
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
            "pjt_tlTaskLegend", "pjt_tlIsMilestone", "pjt_project|cm_name|bcpg_code" ];
    var PROJECT_FIELDS = [ "cm_name", "bcpg_code", "pjt_projectState", "pjt_projectDueDate", "pjt_completionPercent", "pjt_projectManager",
            "pjt_projectLegends", "pjt_projectOverdue", "pjt_projectPriority" ];
    var CLASS_CARD = "kanban-card";
    var CLASS_DRAGGABLE = "kanban-draggable";
    var CLASS_DROP_OVER = "kanban-drop-over";
    var CLASS_MORE = "kanban-more";
    var ATTR_COLUMN = "data-column";
    var ATTR_CARD = "data-card";
    var MS_PER_DAY = 24 * 3600 * 1000;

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
            Dom.get(this.id + "-kanban").innerHTML = '<div class="kanban-bar">'
                    + this._selectMarkup("mode", [ MODE_TASKS, MODE_PROJECTS ])
                    + this._selectMarkup("group", [ GROUP_STATE, GROUP_LEGEND ])
                    + '<span class="kanban-mine"><input type="checkbox" id="' + this.id + '-kanban-mine"/><label for="' + this.id
                    + '-kanban-mine" id="' + this.id + '-kanban-mine-label"></label></span>'
                    + '</div><div id="' + this.id + '-kanban-board" class="kanban-board"></div>';

            Event.on(this.id + "-kanban-mode", "change", this._onControlChange, this, true);
            Event.on(this.id + "-kanban-group", "change", this._onControlChange, this, true);
            Event.on(this.id + "-kanban-mine", "click", this._onControlChange, this, true);
            Event.on(this.id + "-kanban-board", "click", this._onBoardClick, this, true);
            this.load();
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
            this.load();
        },

        /**
         * Rebuilds the columns and loads the first page of each.
         *
         * @method load
         */
        load : function ProjectKanban_load()
        {
            this._unregisterDragDrop();
            this.columns = this.groupBy == GROUP_STATE ? this._stateColumns() : this._legendColumns();
            this.cards = {};
            Dom.get(this.id + "-kanban-mine-label").innerHTML = $html(this.msg("kanban.mine." + this.mode));

            var html = "";
            for (var i = 0; i < this.columns.length; i++)
            {
                html += this._columnMarkup(this.columns[i], i);
            }
            Dom.get(this.id + "-kanban-board").innerHTML = html
                    || '<div class="kanban-empty">' + $html(this.msg("kanban.empty.legends")) + '</div>';

            for (var j = 0; j < this.columns.length; j++)
            {
                this._registerDropTarget(j);
                this._loadColumn(j);
            }
        },

        _stateColumns : function ProjectKanban__stateColumns()
        {
            var states = this.mode == MODE_TASKS ? TASK_STATES : PROJECT_STATES, columns = [];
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
                columns.push(
                {
                    value : legends[i].id,
                    label : legends[i].label,
                    color : legends[i].color
                });
            }
            return columns;
        },

        _columnMarkup : function ProjectKanban__columnMarkup(column, index)
        {
            var style = column.color ? ' style="border-top-color:#' + $html(column.color) + '"' : "";
            return '<div class="kanban-column kanban-column-' + $html(this.groupBy == GROUP_STATE ? column.value : GROUP_LEGEND) + '" '
                    + ATTR_COLUMN + '="' + index + '" id="' + this.id + '-kanban-column-' + index + '"' + style + '>'
                    + '<div class="kanban-column-title">' + $html(column.label) + '<span class="kanban-count" id="' + this.id
                    + '-kanban-count-' + index + '"></span></div><div class="kanban-cards" id="' + this.id + '-kanban-cards-' + index
                    + '"></div></div>';
        },

        /**
         * The legend board shows what is in progress, as the legend pills of the list do.
         */
        _columnFilter : function ProjectKanban__columnFilter(column)
        {
            var tasks = this.mode == MODE_TASKS;
            if (this.groupBy == GROUP_LEGEND)
            {
                var criteria = {
                    "prop_pjt_projectLegends" : column.value
                };
                criteria[tasks ? "prop_pjt_tlState" : "prop_pjt_projectState"] = STATE_IN_PROGRESS;
                return {
                    filterId : FILTER_FORM_ID,
                    filterData : YAHOO.lang.JSON.stringify(criteria),
                    filterParams : ""
                };
            }
            return {
                filterId : this.mine ? (tasks ? "my-tasks" : "my-projects") : (tasks ? "tasks" : "projects"),
                filterData : column.value,
                filterParams : "fts(+@pjt\\:" + (tasks ? "tlState" : "projectState") + ":\"" + column.value + "\")"
            };
        },

        _loadColumn : function ProjectKanban__loadColumn(index)
        {
            var column = this.columns[index], tasks = this.mode == MODE_TASKS, options = this.projectList.options;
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
            var container = Dom.get(this.id + "-kanban-cards-" + index), items = json.items || [], html = "";
            var more = Dom.getElementsByClassName(CLASS_MORE, "a", container)[0];
            if (more)
            {
                container.removeChild(more);
            }
            for (var i = 0; i < items.length; i++)
            {
                this.cards[items[i].nodeRef] = items[i];
                html += this._cardMarkup(items[i]);
            }
            var shown = ((this.columns[index].page - 1) * PAGE_SIZE) + items.length;
            if (json.totalRecords > shown)
            {
                html += '<a href="#" class="' + CLASS_MORE + '">' + $html(this.msg("kanban.more", json.totalRecords - shown)) + '</a>';
            }
            container.insertAdjacentHTML("beforeend", html);
            Dom.get(this.id + "-kanban-count-" + index).innerHTML = $html(json.totalRecords >= MAX_LISTED ? this.msg("kanban.count.max", MAX_LISTED)
                    : json.totalRecords);
            this._registerDraggables(container);
        },

        _cardMarkup : function ProjectKanban__cardMarkup(item)
        {
            var data = item.itemData, tasks = this.mode == MODE_TASKS;
            var draggable = this._isDraggable(item);
            var title = tasks ? this._value(data["prop_pjt_tlTaskName"]) : this._value(data["prop_cm_name"]);
            var subtitle = tasks ? this._projectLabel(data["dt_pjt_project"]) : this._value(data["prop_bcpg_code"]);
            var due = tasks ? data["prop_pjt_tlEnd"] : data["prop_pjt_projectDueDate"];
            var percent = data["prop_pjt_completionPercent"] && data["prop_pjt_completionPercent"].value ? data["prop_pjt_completionPercent"].value : 0;
            var people = tasks ? data["assoc_pjt_tlResources"] : data["assoc_pjt_projectManager"];

            return '<div class="' + CLASS_CARD + (draggable ? " " + CLASS_DRAGGABLE : "") + (this._isLate(item, due) ? " kanban-late" : "") + '" '
                    + ATTR_CARD + '="' + $html(item.nodeRef) + '" id="' + this.id + '-kanban-card-' + $html(item.nodeRef.split("/").pop()) + '">'
                    + this._legendMarkup(tasks ? data["assoc_pjt_tlTaskLegend"] : null)
                    + '<a href="#" class="kanban-card-title">' + $html(title) + '</a>'
                    + '<div class="kanban-card-subtitle">' + $html(subtitle) + '</div>'
                    + '<div class="kanban-card-footer"><span class="kanban-card-due">' + $html(due && due.value ? due.displayValue : "") + '</span>'
                    + '<span class="kanban-card-people">' + $html(this._names(people)) + '</span></div>'
                    + '<div class="kanban-progress"><div style="width:' + Math.min(100, Math.max(0, percent)) + '%"></div></div></div>';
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
                    return '<span class="kanban-card-legend" style="background-color:#' + $html(known[i].color) + '" title="'
                            + $html(known[i].label) + '"></span>';
                }
            }
            return "";
        },

        _isLate : function ProjectKanban__isLate(item, due)
        {
            var state = item.itemData[this.mode == MODE_TASKS ? "prop_pjt_tlState" : "prop_pjt_projectState"];
            if (!due || !due.value || !state || (state.value != STATE_IN_PROGRESS && state.value != STATE_PLANNED))
            {
                return false;
            }
            return Alfresco.util.fromISO8601(due.value).getTime() + MS_PER_DAY < new Date().getTime();
        },

        /**
         * The legends of a project are computed from its tasks: project cards do not move between legends.
         */
        _isDraggable : function ProjectKanban__isDraggable(item)
        {
            var canEdit = item.permissions && item.permissions.userAccess && item.permissions.userAccess.edit;
            return !!canEdit && !(this.mode == MODE_PROJECTS && this.groupBy == GROUP_LEGEND);
        },

        _onBoardClick : function ProjectKanban__onBoardClick(e)
        {
            var target = Event.getTarget(e);
            if (Dom.hasClass(target, CLASS_MORE))
            {
                Event.stopEvent(e);
                this._loadColumn(parseInt(Dom.getAncestorByClassName(target, "kanban-column").getAttribute(ATTR_COLUMN), 10));
            }
            else if (Dom.hasClass(target, "kanban-card-title"))
            {
                Event.stopEvent(e);
                this._openCard(this.cards[Dom.getAncestorByClassName(target, CLASS_CARD).getAttribute(ATTR_CARD)]);
            }
        },

        _openCard : function ProjectKanban__openCard(item)
        {
            if (this.mode == MODE_TASKS)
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
            var fromEl = Dom.getAncestorByClassName(cardEl, "kanban-column");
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
            var tasks = this.mode == MODE_TASKS;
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
                this._post(Alfresco.constants.PROXY_URI + "becpg/project/complete/task?nodeRef=" + item.nodeRef, {}, move);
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
            var cards = Dom.getElementsByClassName("kanban-cards", "div", move.toEl)[0];
            cards.insertBefore(move.cardEl, cards.firstChild);
            this._shiftCount(move.fromEl, -1);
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
