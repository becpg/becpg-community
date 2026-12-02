/**
 * @namespace beCPG
 * @class beCPG.component.ProjectList
 */

var g; // gantt var

(function()
{
    /**
     * YUI Library aliases
     */
    var Dom = YAHOO.util.Dom, Event = YAHOO.util.Event, Selector = YAHOO.util.Selector;

    /**
     * Alfresco Slingshot aliases
     */
    var $html = Alfresco.util.encodeHTML;

    var VIEW_DATATABLE = "dataTable";
    var VIEW_RESOURCES = "resources";
    var VIEW_KANBAN = "kanban";
    var VIEW_BURN = "burn";
    var FORM_SIMPLE = "datagrid-simple";
    var FILTER_FORM_ID = "filterform";
    // Colour of the Gantt bars that follow no legend
    var DEFAULT_COLOR = "FFBC00";
    var LEGEND_ACTIVE_CLASS = "legend-pill-active";
    var LEGEND_PILL_CLASS = "legend-pill";
    var PROP_PROJECT_LEGENDS = "prop_pjt_projectLegends";
    var TOOLBAR_LEFT_SELECTOR = "div.project-list-toolbar div.header-bar div.left";
    var FILTERS_IN_TOOLBAR_CLASS = "filters-in-toolbar";
    var ACTION_SHOW_COMMENTS = "onActionShowComments";
    var COMMENT_COUNT_CLASS = "comment-count";
    var COMMENTS_PAGE_URL = "/comments?reverse=true&startIndex=0&pageSize=1";
    var QUICK_COMMENT_WIDTH = "30em";
    // above the sticky header cells of the datagrid
    var QUICK_COMMENT_Z_INDEX = 20;


    /**
     * DocumentList constructor.
     * 
     * @param htmlId
     *            {String} The HTML id of the parent element
     * @return {beCPG.component.ProjectList} The new DocumentList instance
     * @constructor
     */
    beCPG.component.ProjectList = function(htmlId, view)
    {

        this.view = view;

        beCPG.component.ProjectList.superclass.constructor.call(this, htmlId);
        this.options.bulkEditFormId = "bulk-edit";

        /**
         * Decoupled event listeners
         */
        YAHOO.Bubbling.on("filterChanged", this.onFilterChanged, this);
        YAHOO.Bubbling.on("simpleDetailedChanged", this.onSimpleDetailed, this);
        
        this.services.preferences = new Alfresco.service.Preferences();

        if (view == "resources")
        {

            this.setOptions(
            {
                sortable : false,
                localSort : true,
                usePagination : true,
                displayTopPagination : false,
                configurableColumns : false,
                columnPrefsScope : "projectList",
                useFilter : true,
                itemType : "pjt:taskList",
                list : "projectList",
                sortId : "TaskResources",
                extraParams : "resources",
                formWidth : "65em"

            });

        } else if(view == "tasks"){
        	 this.setOptions(
        	            {
        	                sortable : false,
        	                localSort : false,
        	                usePagination : true,
        	                displayTopPagination : false,
        	                configurableColumns : false,
        	                columnPrefsScope : "projectList",
        	                useFilter : true,
        	                itemType : "pjt:taskList",
        	                list : "projectList",
        	                columnFormId: "projectList",
        	                saveFieldUrl : Alfresco.constants.PROXY_URI + "becpg/bulkedit/save",
        	                extraParams : "tasks",
        	                hiddenColumns : [ "prop_fm_commentCount" ]
        	            });
        	
        	
        } else {
            this
                    .setOptions(
                    {
                        sortable : false,
                        localSort : false,
                        usePagination : true,
                        displayTopPagination : false,
                        useFilter : true,
                        configurableColumns : false,
                        columnPrefsScope : "projectList",
                        itemType : "pjt:project",
                        list : "projectList",
                        columnFormId : view == "gantt" ? "datagrid-gantt" : (view == VIEW_BURN ? FORM_SIMPLE : null),
                        groupBy : "prop_pjt_projectHierarchy2",
                        sortId : "ProjectList",
                        saveFieldUrl : Alfresco.constants.PROXY_URI + "becpg/bulkedit/save",
                        groupFormater : function(args, record)
                        {

                            var groupName = "";
                            if (record.getData("itemData")["prop_pjt_projectHierarchy1"] != null && record
                                    .getData("itemData")["prop_pjt_projectHierarchy1"].displayValue != null)
                            {
                                groupName += record.getData("itemData")["prop_pjt_projectHierarchy1"].displayValue;
                            }


                            if (record.getData("itemData")["prop_pjt_projectHierarchy2"] != null && record
                                    .getData("itemData")["prop_pjt_projectHierarchy2"].displayValue != null)
                            {
                            	 if (groupName.length > 0 )
                                 {
                                     groupName += " - ";
                                 }
                            	
                                groupName += record.getData("itemData")["prop_pjt_projectHierarchy2"].displayValue;
                            }

                            return groupName;
                        },
                        hiddenColumns : [ "prop_pjt_projectHierarchy1", "prop_pjt_projectHierarchy2" ],
                        formWidth : "65em"

                    });
        }

        return this;
    };

    /**
     * Extend from Alfresco.component.Base
     */
    YAHOO.extend(beCPG.component.ProjectList, beCPG.module.EntityDataGrid);

    /**
     * Augment prototype with Actions module
     */
    YAHOO.lang.augmentProto(beCPG.component.ProjectList, beCPG.component.ProjectCommons);

    /**
     * Augment prototype with main class implementation, ensuring overwrite is
     * enabled
     */
    YAHOO.lang
            .augmentObject(
                    beCPG.component.ProjectList.prototype,
                    {
                        view : "dataTable",
                        /**
                         * State definition
                         */
                        taskLegends : [],

                        /**
                         * Fired by YUI when parent element is available for
                         * scripting. Initial History Manager event registration
                         * 
                         * @method onReady
                         */
                        onReady : function PL_onReady()
                        {
							var defaultFilter = "projects.InProgress";
							
							if (this.view == "resources" || this.view == "tasks")
						    {
								defaultFilter = "tasks.InProgress";
							
								if(this.options.filter == null){
		                        	this.options.filter = {
		                        			"filterId" : "tasks",
		                        			"filterData" : "InProgress"
		                        		};
		                        } 
                        	
							} else {
									if(this.options.filter == null){
		                        		this.options.filter = {
		                        			"filterId" : "projects",
		                        			"filterData" : "InProgress"
		                        		};
		                        	}
                        	
							} 


                            this._moveFiltersToToolbar();

                            this.widgets.filter = Alfresco.util.createYUIButton(this, "filters", this.onMenuFilterChanged, {
                                type : "menu",
                                menu : "filters-menu",
                                lazyloadmenu : false,
                                zindex: 99
                             });

                            this.widgets.filter.getMenu().subscribe("beforeShow", function () {
                            	this.cfg.setProperty("zindex", 99);
                            });
                            

                            var filterKey = (this.options.filter.filterId ? this.options.filter.filterId + (this.options.filter.filterData ? "." + this.options.filter.filterData : "") : defaultFilter );
                            this.widgets.filter.set("label", this.msg("filter."+filterKey)+ " " + Alfresco.constants.MENU_ARROW_SYMBOL);
                            
                        	
                            JSGantt.register(this);

                            var url = Alfresco.constants.PROXY_URI + "becpg/project/info" + (this.options.siteId != null && this.options.siteId.length > 0 ? "?site=" + this.options.siteId
                                    : "");

                            Alfresco.util.Ajax
                                    .request(
                                    {
                                        url : url,
                                        successCallback :
                                        {
                                            fn : function(response)
                                            {

                                                var data = response.json.legends;
                                                
                                                data.sort(function (a, b){
                                                    if(a!=null && a.sort!=null	
                                                    		&& b!=null && b.sort!=null	){
                                                    	return a.sort - b.sort;
                                                    }
                                                	return 0;
                                                });

                                                this.options.parentNodeRef = response.json.parentNodeRef;

                                                this.renderLegends(data);

                                                if (this.view == "gantt")
                                                {
                                                    this.options.pageSize = 10;
                                                    this.options.columnFormId = "datagrid-gantt";
                                                    this.initGantt();
                                                }

                                                if (this.view == VIEW_RESOURCES)
                                                {
                                                    this.initResources();
                                                    this.initWorkload();
                                                }

                                                if (this.view == VIEW_BURN)
                                                {
                                                    this.initBurnChart();
                                                }

                                                if (this.view == VIEW_KANBAN)
                                                {
                                                    this.initKanban();
                                                    return;
                                                }
                                                
                                                if(this.view == "dataTable"){
	                                           		 if(this.options.simpleView){
	                                           			 this.options.columnFormId = "datagrid-simple";
	                                           		 } 
                                           	 	}

                                                this.initDataTable();

                                            },
                                            scope : this
                                        },
                                        failureCallback :
                                        {
                                            fn : function()
                                            {
                                                // DO nothing
                                            },
                                            scope : this
                                        }
                                    });

                        },
                        /**
                         * The filter menu sits next to the view buttons, the bar of the list is left to the legends.
                         *
                         * @method _moveFiltersToToolbar
                         */
                        _moveFiltersToToolbar : function PL__moveFiltersToToolbar()
                        {
                            var holder = Dom.get(this.id + "-filters-holder"), toolbar = Selector.query(TOOLBAR_LEFT_SELECTOR, document, true);
                            if (holder && toolbar)
                            {
                                toolbar.appendChild(holder);
                                Dom.addClass(this.id + "-body", FILTERS_IN_TOOLBAR_CLASS);
                            }
                        },

                        /**
                         * Draws the task legends as filter pills: colour, label and number of projects.
                         *
                         * @method renderLegends
                         * @param legends {Array} legends returned by the project info webscript
                         */
                        renderLegends : function PL_renderLegends(legends)
                        {
                            var html = "";
                            this.taskLegends = [];

                            for (var i = 0; i < legends.length; i++)
                            {
                                var taskLegend = this._toTaskLegend(legends[i]);
                                this.taskLegends.push(taskLegend);
                                html += this._getLegendPill(taskLegend, this.taskLegends.length - 1);
                            }

                            Dom.get(this.id + "-legend").innerHTML = html;
                            this._updateLegendSelection(this.options.filter);
                        },

                        _toTaskLegend : function PL__toTaskLegend(legend)
                        {
                            return {
                                id : legend.nodeRef,
                                label : this.getLegendLabel(legend),
                                color : this.getLegendColor(legend),
                                nbProjects : legend.nbProjects
                            };
                        },

                        _getLegendUrl : function PL__getLegendUrl(taskLegend)
                        {
                            var filterData = {
                                "prop_pjt_projectState" : "InProgress",
                                "prop_pjt_projectLegends" : taskLegend.id
                            };
                            return Alfresco.util.siteURL("project-list?view=" + this.view + "#filter=" + FILTER_FORM_ID + "|"
                                    + encodeURIComponent(YAHOO.lang.JSON.stringify(filterData)));
                        },

                        _getLegendPill : function PL__getLegendPill(taskLegend, index)
                        {
                            return '<a id="' + this.id + '-legend-' + index + '" class="legend-pill" href="' + this._getLegendUrl(taskLegend) + '">'
                                    + '<span class="task-legend" style="background-color:#' + taskLegend.color + '"></span>'
                                    + '<span class="legend-pill-label">' + $html(taskLegend.label) + '</span>'
                                    + '<span class="legend-pill-count">' + $html(taskLegend.nbProjects) + '</span></a>';
                        },

                        /**
                         * Highlights the legend pill the current filter is restricted to.
                         *
                         * @method _updateLegendSelection
                         * @param filter {object} current filter
                         */
                        _updateLegendSelection : function PL__updateLegendSelection(filter)
                        {
                            var filterData = "";
                            if (filter && filter.filterId == FILTER_FORM_ID && filter.filterData)
                            {
                                filterData = YAHOO.lang.isString(filter.filterData) ? filter.filterData : YAHOO.lang.JSON.stringify(filter.filterData);
                            }
                            for (var i = 0; i < this.taskLegends.length; i++)
                            {
                                var pill = Dom.get(this.id + "-legend-" + i);
                                if (pill && filterData.indexOf(this.taskLegends[i].id) > -1)
                                {
                                    Dom.addClass(pill, LEGEND_ACTIVE_CLASS);
                                }
                                else if (pill)
                                {
                                    Dom.removeClass(pill, LEGEND_ACTIVE_CLASS);
                                }
                            }
                        },

                        initDataTable : function PL_initDataTable()
                        {
                            beCPG.component.ProjectList.superclass.onReady.call(this);

                            this.populateDataGrid();

                            this.initTaskHandlers();

                        },

                        _buildDataGridParams : function EntityDataGrid__buildDataGridParams(p_obj)
                        {

                            var fields = this.dataRequestFields;

                            if (this.view == "resources")
                            {
                                fields = [ "pjt_tlTaskName", "pjt_tlIsMilestone", "pjt_tlDuration", "pjt_tlResources",
                                        "pjt_tlTaskLegend", "pjt_tlState", "pjt_completionPercent", "pjt_tlRealDuration", "pjt_tlStart",
                                        "pjt_tlEnd", "pjt_tlWorkflowInstance", "fm_commentCount",
                                        "pjt_project|cm_name|pjt_projectHierarchy1|pjt_projectHierarchy2|pjt_completionPercent|bcpg_code" ];

                            }
                            
                            

                            var request =
                            {
                                fields : fields,
                                page : p_obj && p_obj.page ? p_obj.page : this.currentPage,
                                pageSize: p_obj && p_obj.pageSize ? p_obj.pageSize : this._getPageSize(),
                                extraParams : this.options.extraParams
                            };
                            
                            if(this.currentSort!=null){
								request.sort = this.currentSort.replace("prop_","").replace("_",":")+"|"+((this.currentSortDir == "yui-dt-asc") ? "true" : "false");
							}
							if(this.queryExecutionId != null) {
								request.queryExecutionId = this.queryExecutionId;
							}
							if(this.options.filter.filterId && p_obj.filter.filterId != FILTER_FORM_ID){
								p_obj.filter = this.options.filter;
							}

                            if (p_obj && p_obj.filter)
                            {
                                request.filter =
                                {
                                    filterOwner : p_obj.filter.filterOwner,
                                    filterId : p_obj.filter.filterId,
                                    filterData : p_obj.filter.filterData,
                                    filterParams : this._createFilterURLParameters(p_obj.filter,
                                    		this.options.filterParameters)
                                };
                            }

                            return request;

                        },

                        initGantt : function PL_initGantt()
                        {

                            var fnDrawGantt = function PL_onReady_fnDrawGantt()
                            {
                                var recordSet = this.widgets.dataTable.getRecordSet();
                                if (recordSet.getLength() != 0)
                                {
                                    g = new JSGantt.GanttChart('g', Dom.get(this.id + "-gantt"), g != null ? g
                                            .getFormat() : null, false);
                                    g.setDateInputFormat("mediumDate");
                                    g.setDateDisplayFormat("mediumDate");
                                    g.setCaptionType('Resource');
                                    g.setFormatSelectorHost(Dom.get(this.id + "-gantt-formats"));

                                     for (var i = 0; i < recordSet.getLength(); i++)
                                     {

                                         var oRecord = recordSet.getRecord(i);
                                         var oData = oRecord.getData();
                                         var itemData = oData.itemData || {};
                                         var projectId = oData.nodeRef;

                                         var projectState = itemData["prop_pjt_projectState"] != null ? itemData["prop_pjt_projectState"].value : "";
                                         var title = '<span class="' + this.getOverdueClass(oData) + ' gantt-project-state-' + $html(projectState) + '">' + this
                                                 .getProjectTitle(oData) + '</span>';

                                         var initiator = itemData["assoc_pjt_projectManager"] != null ? itemData["assoc_pjt_projectManager"].displayValue : null;

                                         if (initiator && initiator != null && initiator.length > 0)
                                         {
                                             initiator = '<span class="resource-title">' + $html(initiator) + '</span>';
                                         }
                                         var percent = itemData["prop_pjt_completionPercent"] != null ? itemData["prop_pjt_completionPercent"].value : 0;

                                         var dates = this.extractDates(oData);

                                         var projectItem = new JSGantt.TaskItem(projectId, title, dates.start, dates.due,
                                                 DEFAULT_COLOR, '', 0, initiator, percent, 1, 0, 0);
                                         projectItem.setLate(this.getOverdueDays(oData) > 0);
                                         g.AddTaskItem(projectItem);

                                         var start = dates.start;

                                         var taskList = itemData["dt_pjt_taskList"];

                                         for (var j in taskList)
                                         {
                                             var task = taskList[j];
                                             if (!task || !task.nodeRef || !task["itemData"]) continue;
                                             var tItemData = task["itemData"];
                                             var taskId = task.nodeRef;
                                             var precTaskIds = "";
                                             if (tItemData["assoc_pjt_tlPrevTasks"])
                                             {
                                                 for ( var z in tItemData["assoc_pjt_tlPrevTasks"])
                                                 {
                                                     var precTaskId = tItemData["assoc_pjt_tlPrevTasks"][z].value;
                                                     if (precTaskIds.length > 0)
                                                     {
                                                         precTaskIds += ",";
                                                     }
                                                     precTaskIds += precTaskId;

                                                     if (this.cache[precTaskId] != null && this.cache[precTaskId].end != null && this.cache[precTaskId].end
                                                             .getTime() > start.getTime())
                                                     {
                                                         start = this.cache[precTaskId].end;
                                                     }

                                                 }
                                             }
                                             

                                             var pParent = projectId;

                                             if (tItemData["prop_bcpg_parentLevel"] && tItemData["prop_bcpg_parentLevel"].value != null)
                                             {
                                                   pParent = tItemData["prop_bcpg_parentLevel"].value;
                                             }
                                             var pGroup = (!tItemData["prop_pjt_tlIsGroup"] || !tItemData["prop_pjt_tlIsGroup"].value) ? 0 : 1;


                                             var tlIsMilestone = (tItemData["prop_pjt_tlIsMilestone"] && tItemData["prop_pjt_tlIsMilestone"].value);
                                             var tlPercent = (tItemData["prop_pjt_completionPercent"] && tItemData["prop_pjt_completionPercent"].value != null) ? tItemData["prop_pjt_completionPercent"].value : 0;

                                             var taskOwner = null;
                                             
                                             if(tItemData["assoc_pjt_tlResources"] && tItemData["assoc_pjt_tlResources"].length>0){
                                             	taskOwner = "";
                                             	for(var zz in  tItemData["assoc_pjt_tlResources"]){
                                             		taskOwner += '<span class="resource-title">' + tItemData["assoc_pjt_tlResources"][zz].displayValue + '</span>';                               	
                                             	}
                                             }
  

                                             var tdates = this.cache[taskId];
                                             if (!tdates)
                                             {
                                                 tdates = this.extractDates(task, start, true);
                                                 this.cache[taskId] = tdates;
                                             }

                                             var taskItem = new JSGantt.TaskItem(taskId, this.getTaskTitle(task,
                                                     oData.nodeRef), tdates.start, tdates.end, this
                                                     .getTaskColor(task), null, tlIsMilestone ? 1 : 0, taskOwner,
                                                     tlPercent, pGroup, pParent, 1, precTaskIds);
                                             taskItem.setLate(this.getTaskOverdueDays(task) > 0);
                                             g.AddTaskItem(taskItem);

                                         }

                                     }

                                    g.Draw();
                                    g.DrawDependencies();

                                }
                                else
                                {
                                    Alfresco.util.populateHTML([ this.id + "-gantt",
                                            "<div class=\"yui-dt-liner\">" + this.msg("message.empty") + "</div>" ]);
                                }

                            };
                            this.cache = [];
                            this.extraAfterDataGridUpdate.push(fnDrawGantt);

                        },
                        

                        initResources : function PL_initResources()
                        {

                            var fnDrawGantt = function PL_onReady_fnDrawGantt()
                            {
                                var recordSet = this.widgets.dataTable.getRecordSet();
                                if (recordSet.getLength() != 0)
                                {
                                    g = new JSGantt.GanttChart('g', Dom.get(this.id + "-gantt"), g != null ? g
                                            .getFormat() : null, false);
                                    g.setDateInputFormat("mediumDate");
                                    g.setDateDisplayFormat("mediumDate");
                                    g.setCaptionType('Resource');
                                    g.setFormatSelectorHost(Dom.get(this.id + "-gantt-formats"));
                                    g.setNameLabel(this.msg("jsgantt.resource-task"));
                                    var resourceGroups = this._groupTasksByResource(recordSet);

                                    for (var i = 0; i < resourceGroups.length; i++)
                                    {
                                        this._addResourceGroup(resourceGroups[i]);
                                    }

                                    g.Draw();
                                    g.DrawDependencies();

                                }
                                else
                                {
                                    Alfresco.util.populateHTML([ this.id + "-gantt",
                                            "<div class=\"yui-dt-liner\">" + this.msg("message.empty") + "</div>" ]);
                                }

                            };
                            this.cache = [];
                            this.extraAfterDataGridUpdate.push(fnDrawGantt);

                        },

                        /**
                         * Weekly workload of the resources, above their Gantt.
                         *
                         * @method initWorkload
                         */
                        initWorkload : function PL_initWorkload()
                        {
                            this.widgets.workload = new beCPG.component.ProjectWorkload(this.id, this);
                            this.widgets.workload.init();
                        },

                        /**
                         * Burn chart of the projects of the list, reloaded each time the list changes.
                         *
                         * @method initBurnChart
                         */
                        initBurnChart : function PL_initBurnChart()
                        {
                            var burnChart = new beCPG.component.ProjectBurnChart(this.id, this);
                            burnChart.init();
                            this.widgets.burnChart = burnChart;
                            this.extraAfterDataGridUpdate.push(function PL_fnLoadBurnChart()
                            {
                                burnChart.load();
                            });
                        },

                        /**
                         * Kanban board: the cards replace the grid, which is never loaded.
                         *
                         * @method initKanban
                         */
                        initKanban : function PL_initKanban()
                        {
                            // the grid, which normally reveals the component once ready, is not started in this view
                            Dom.setStyle(this.id + "-body", "visibility", "visible");
                            this.widgets.kanban = new beCPG.component.ProjectKanban(this.id, this);
                            this.widgets.kanban.legend = this._getLegendOfUrl();
                            this._selectKanbanLegend(this.widgets.kanban.legend);
                            this.widgets.kanban.init();
                            Event.on(this.id + "-legend", "click", this.onKanbanLegendClick, this, true);
                        },

                        /**
                         * A legend pill links to the list filtered on that legend: the board, which has
                         * no grid to filter, reads the legend from that link.
                         *
                         * @method _getLegendOfUrl
                         * @return {String} node reference of the legend, null when the URL has none
                         */
                        _getLegendOfUrl : function PL__getLegendOfUrl()
                        {
                            var match = /filter=filterform(?:\||%7C)([^&]*)/.exec(window.location.hash);
                            try
                            {
                                return match ? YAHOO.lang.JSON.parse(decodeURIComponent(match[1]))[PROP_PROJECT_LEGENDS] || null : null;
                            }
                            catch (e)
                            {
                                return null;
                            }
                        },

                        _selectKanbanLegend : function PL__selectKanbanLegend(legend)
                        {
                            this.options.filter =
                            {
                                filterId : FILTER_FORM_ID,
                                filterData : legend || ""
                            };
                            this._updateLegendSelection(this.options.filter);
                        },

                        /**
                         * Restricts the board to the legend of the pill, or shows every legend again
                         * when the pill was already the selected one.
                         *
                         * @method onKanbanLegendClick
                         */
                        onKanbanLegendClick : function PL_onKanbanLegendClick(e)
                        {
                            var target = Event.getTarget(e), pill = Dom.hasClass(target, LEGEND_PILL_CLASS) ? target
                                    : Dom.getAncestorByClassName(target, LEGEND_PILL_CLASS);
                            if (!pill)
                            {
                                return;
                            }
                            Event.stopEvent(e);
                            var legend = this.taskLegends[parseInt(pill.id.split("-legend-").pop(), 10)].id;
                            legend = this.widgets.kanban.legend == legend ? null : legend;
                            this._selectKanbanLegend(legend);
                            this.widgets.kanban.setLegend(legend);
                        },

                        /**
                         * Restricts the burn chart to the project of the row.
                         *
                         * @method onActionShowBurnChart
                         * @param item {object} record data of the row
                         */
                        onActionShowBurnChart : function PL_onActionShowBurnChart(item)
                        {
                            if (this.widgets.burnChart && item && item.nodeRef)
                            {
                                this.widgets.burnChart.showProject(item);
                            }
                        },

                        /**
                         * The Kanban board has no grid to refresh: it reloads its own columns.
                         *
                         * @method onDataItemUpdated
                         */
                        onDataItemUpdated : function PL_onDataItemUpdated(layer, args)
                        {
                            if (this.view == VIEW_KANBAN)
                            {
                                this.widgets.kanban.load();
                            }
                            else
                            {
                                beCPG.component.ProjectList.superclass.onDataItemUpdated.call(this, layer, args);
                            }
                        },

                        /**
                         * Groups the tasks of the page by resource, in order of first appearance. A task
                         * assigned to several resources appears under each of them.
                         *
                         * @method _groupTasksByResource
                         * @param recordSet {YAHOO.widget.RecordSet} tasks of the current page
                         * @return {Array} groups of {resource, tasks}
                         */
                        _groupTasksByResource : function PL__groupTasksByResource(recordSet)
                        {
                            var groups = [], groupsByResource = {};

                            for (var i = 0; i < recordSet.getLength(); i++)
                            {
                                var task = recordSet.getRecord(i).getData(), resources = task["itemData"]["assoc_pjt_tlResources"] || [];

                                for (var j = 0; j < resources.length; j++)
                                {
                                    var resourceId = resources[j].value;
                                    if (!groupsByResource[resourceId])
                                    {
                                        groupsByResource[resourceId] = {
                                            resource : resources[j],
                                            tasks : []
                                        };
                                        groups.push(groupsByResource[resourceId]);
                                    }
                                    groupsByResource[resourceId].tasks.push(task);
                                }
                            }
                            return groups;
                        },

                        _addResourceGroup : function PL__addResourceGroup(resourceGroup)
                        {
                            var resourceId = resourceGroup.resource.value, taskCount = resourceGroup.tasks.length;
                            var title = '<span class="resource-title">' + $html(resourceGroup.resource.displayValue) + '</span>'
                                    + '<span class="resource-task-count">' + this.msg(taskCount > 1 ? "resources.tasks.count" : "resources.tasks.one", taskCount) + '</span>';

                            g.AddTaskItem(new JSGantt.TaskItem(resourceId, title, null, null, DEFAULT_COLOR, '', 0, '', 0, 1, 0, 1));

                            for (var i = 0; i < taskCount; i++)
                            {
                                this._addResourceTask(resourceId, resourceGroup.tasks[i]);
                            }
                        },

                        _addResourceTask : function PL__addResourceTask(resourceId, task)
                        {
                            var itemData = task["itemData"], project = itemData["dt_pjt_project"]["itemData"], taskId = task.nodeRef;
                            var tdates = this.cache[taskId];
                            if (!tdates)
                            {
                                tdates = this.extractDates(task, new Date(), true);
                                this.cache[taskId] = tdates;
                            }

                            var taskNameField = itemData["prop_pjt_tlTaskName"], originalTaskName = taskNameField.displayValue;
                            var projectCode = project["prop_bcpg_code"] ? project["prop_bcpg_code"].displayValue : null;
                            // Supplier referencing projects have no code: the task name stands alone
                            taskNameField.displayValue = projectCode ? projectCode + " - " + originalTaskName : originalTaskName;
                            var taskTitle = this.getTaskTitle(task, null);
                            taskNameField.displayValue = originalTaskName;

                            var taskItem = new JSGantt.TaskItem(taskId, taskTitle, tdates.start, tdates.end, this.getTaskColor(task), null,
                                    itemData["prop_pjt_tlIsMilestone"].value ? 1 : 0, $html(project["prop_cm_name"].displayValue),
                                    itemData["prop_pjt_completionPercent"].value, 0, resourceId, 1);
                            taskItem.setLate(this.getTaskOverdueDays(task) > 0);
                            g.AddTaskItem(taskItem);
                        },

                        /**
                         * Fired when the currently active filter has changed
                         * 
                         * @method onFilterChanged
                         * @param layer
                         *            {string} the event source
                         * @param args
                         *            {object} arguments object
                         */
                        onFilterChanged : function PL_onFilterChanged(layer, args)
                        {
                        	this.queryExecutionId = null;
                            var filter = Alfresco.util.cleanBubblingObject(args[1]);
                            filter = (this.options.filter.filterId && filter.filterId != FILTER_FORM_ID) ? this.options.filter : filter; 
                            this.options.filter = filter;
                            this._updateLegendSelection(filter);
                          
                            if (filter.filterId == FILTER_FORM_ID || filter.filterId == "all" || filter.filterId == "my-projects")
                            {
                            	this.widgets.filter.set("label", $html(this
                                        .msg("filter." + filter.filterId))+ " " + Alfresco.constants.MENU_ARROW_SYMBOL);
                            	
                            }
                            else if (filter.filterId == "tag")
                            {
                            	this.widgets.filter.set("label", $html(this.msg(
                                        "filter." + filter.filterId, filter.filterData))+ " " + Alfresco.constants.MENU_ARROW_SYMBOL);
                            	
                            }
                            else
                            {
                            	this.widgets.filter.set("label", $html(this
                                        .msg("filter." + filter.filterId + (filter.filterData ? "." + filter.filterData
                                                : ""), filter.filterData))+ " " + Alfresco.constants.MENU_ARROW_SYMBOL);
                            	
                            }

                        },
                        
                        

                        onMenuFilterChanged : function PTL_onFilterChange(p_sType, p_aArgs) {
                           var menuItem = p_aArgs[1];
                           if (menuItem) {
                          	 this.queryExecutionId = null;
                          	var value = menuItem.value;
                              var me = this

                              me.widgets.filter.set("label", menuItem.cfg.getProperty("text")+ " " + Alfresco.constants.MENU_ARROW_SYMBOL);
         
                              var filterObj = {
                                       filterOwner: me.name,
                                       filterId: value.split("|")[0]
                                    };

                              if("all" != filterObj.filterId &&  value.split("|").length>1){
                            	  filterObj.filterData = value.split("|")[1];
                              } else {
                            	  filterObj.filterData = "";
                              }
                              
                              
                              this.options.filter = filterObj;
                              this.services.preferences.set("org.alfresco.share.project.list."+this.view+"." + (this.options.siteId != null && this.options.siteId.length>0 ? this.options.siteId : "home") + ".filter", this.options.filter);
                              
                              YAHOO.Bubbling.fire("changeFilter", filterObj);
                           }
                        },
                        
                        

                        onSimpleDetailed : function PL_onSimpleDetailed(layer, args) {
                        	 var simpleViewMode = Alfresco.util.cleanBubblingObject(args[1]);
                        	 this.queryExecutionId = null;
                        	 if(this.view == "dataTable"){
                        		 if(simpleViewMode.simpleView){
                        			 this.options.simpleView = true;
                        			 this.options.columnFormId = "datagrid-simple";
                        		 } else {
                        			 this.options.simpleView = false;
                        			 this.options.columnFormId = null;
                        		 }
                        		 
                        		 this.populateDataGrid();
                        	 }
                        	 
                         },

                        /**
                         * Adds the number of comments to the comment action of the highlighted row.
                         *
                         * @method onEventHighlightRow
                         * @param oArgs.target {HTMLElement} highlighted row
                         */
                        onEventHighlightRow : function PL_onEventHighlightRow(oArgs)
                        {
                            beCPG.component.ProjectList.superclass.onEventHighlightRow.call(this, oArgs);
                            this._showCommentCount(oArgs.target.id);
                        },

                        _showCommentCount : function PL__showCommentCount(recordId)
                        {
                            var elActions = Dom.get(this.id + "-actions-" + recordId), record = this.widgets.dataTable.getRecord(recordId);
                            var link = elActions ? Selector.query("div." + ACTION_SHOW_COMMENTS + " a", elActions, true) : null;
                            if (!link || !record || Selector.query("span." + COMMENT_COUNT_CLASS, link, true))
                            {
                                return;
                            }
                            var count = this._getCommentCount(record.getData());
                            if (count > 0)
                            {
                                var badge = document.createElement("span");
                                badge.className = COMMENT_COUNT_CLASS;
                                badge.innerHTML = $html(count);
                                link.appendChild(badge);
                            }
                        },

                        _getCommentCount : function PL__getCommentCount(item)
                        {
                            var commentCount = item.itemData ? item.itemData["prop_fm_commentCount"] : null;
                            return (commentCount && commentCount.value) ? Number(commentCount.value) : 0;
                        },

                        /**
                         * Comments a project from its row without leaving the list. Tasks keep the full comment dialog.
                         *
                         * @method onActionShowComments
                         * @param item {object} record data of the row
                         * @param owner {HTMLElement} element of the action, the popup is anchored to it
                         */
                        onActionShowComments : function PL_onActionShowComments(item, owner)
                        {
                            if (this.view == VIEW_DATATABLE && item && item.nodeRef)
                            {
                                this.showQuickComment(item, this._getQuickCommentAnchor(item, owner));
                            }
                            else
                            {
                                beCPG.component.ProjectList.superclass.onActionShowComments.call(this, item);
                            }
                        },

                        /**
                         * The action is also reachable from the "more" menu, which lives outside the table: fall back on the row of the record.
                         *
                         * @method _getQuickCommentAnchor
                         * @param item {object} record data of the row
                         * @param owner {HTMLElement} element of the action
                         * @return {HTMLElement} last cell of the row, or null when the row is not displayed
                         */
                        _getQuickCommentAnchor : function PL__getQuickCommentAnchor(item, owner)
                        {
                            var cell = owner && owner.nodeType ? Dom.getAncestorByTagName(owner, "td") : null, row;
                            if (!cell)
                            {
                                row = this.widgets.dataTable.getTrEl(this._findRecordByParameter(item.nodeRef, "nodeRef"));
                                cell = row ? row.cells[row.cells.length - 1] : null;
                            }
                            return cell;
                        },

                        /**
                         * Quick comment popup: last comment of the project, input area, cancel and send.
                         *
                         * @method showQuickComment
                         * @param project {object} project record data
                         * @param anchor {HTMLElement} element the popup is aligned with
                         */
                        showQuickComment : function PL_showQuickComment(project, anchor)
                        {
                            this._destroyQuickComment();

                            var panelId = this.id + "-quick-comment", panelEl = document.createElement("div");
                            panelEl.id = panelId;
                            panelEl.className = "project-quick-comment";
                            panelEl.innerHTML = this._getQuickCommentMarkup(panelId, project);

                            var config = {
                                width : QUICK_COMMENT_WIDTH,
                                modal : false,
                                zIndex : QUICK_COMMENT_Z_INDEX
                            };
                            if (anchor)
                            {
                                config.fixedcenter = false;
                            }
                            this.widgets.quickCommentPanel = Alfresco.util.createYUIPanel(panelEl, config);
                            this._bindQuickComment(project);
                            this.widgets.quickCommentPanel.show();
                            this._alignQuickComment(anchor);
                            this._loadLastComment(project.nodeRef);
                            Dom.get(panelId + "-content").focus();
                        },

                        /**
                         * Places the popup under the row, its right edge on the right edge of the anchor cell.
                         *
                         * @method _alignQuickComment
                         * @param anchor {HTMLElement} cell of the row, null keeps the popup centred
                         */
                        _alignQuickComment : function PL__alignQuickComment(anchor)
                        {
                            var panel = this.widgets.quickCommentPanel, region = anchor ? Dom.getRegion(anchor) : null;
                            if (region)
                            {
                                panel.cfg.setProperty("xy", [ Math.max(0, region.right - panel.element.offsetWidth), region.bottom ]);
                            }
                        },

                        _getQuickCommentMarkup : function PL__getQuickCommentMarkup(panelId, project)
                        {
                            var name = project.itemData && project.itemData["prop_cm_name"] ? project.itemData["prop_cm_name"].displayValue : "";
                            return '<div class="hd">' + $html(this.msg("quick-comment.title", name)) + '</div>'
                                    + '<div class="bd">'
                                    + '<div id="' + panelId + '-last" class="quick-comment-last hidden"></div>'
                                    + '<textarea id="' + panelId + '-content" class="quick-comment-content" rows="3" placeholder="'
                                    + $html(this.msg("quick-comment.placeholder")) + '"></textarea>'
                                    + '<div class="quick-comment-footer">'
                                    + '<a href="#" id="' + panelId + '-all" class="quick-comment-all">' + $html(this.msg("quick-comment.all")) + '</a>'
                                    + '<button type="button" id="' + panelId + '-cancel">' + $html(this.msg("button.cancel")) + '</button>'
                                    + '<button type="button" id="' + panelId + '-send">' + $html(this.msg("quick-comment.send")) + '</button>'
                                    + '</div></div>';
                        },

                        _bindQuickComment : function PL__bindQuickComment(project)
                        {
                            var me = this, panelId = this.id + "-quick-comment";

                            this.widgets.quickCommentCancel = Alfresco.util.createYUIButton(this, "quick-comment-cancel", this._hideQuickComment);
                            this.widgets.quickCommentSend = Alfresco.util.createYUIButton(this, "quick-comment-send", function()
                            {
                                me._sendQuickComment(project);
                            });
                            this.widgets.quickCommentSend.addClass("alf-primary-button");
                            this.widgets.quickCommentSend.addClass("quick-comment-send");

                            YAHOO.util.Event.on(panelId + "-all", "click", function(e)
                            {
                                YAHOO.util.Event.stopEvent(e);
                                me._hideQuickComment();
                                me.onActionCommentProject("node-" + project.nodeRef);
                            });
                        },

                        _hideQuickComment : function PL__hideQuickComment()
                        {
                            if (this.widgets.quickCommentPanel)
                            {
                                this.widgets.quickCommentPanel.hide();
                            }
                        },

                        /**
                         * The previous popup is only destroyed when a new one opens: destroying it from one
                         * of its own buttons would remove the button while YUI still handles its click.
                         */
                        _destroyQuickComment : function PL__destroyQuickComment()
                        {
                            if (this.widgets.quickCommentPanel)
                            {
                                this.widgets.quickCommentCancel.destroy();
                                this.widgets.quickCommentSend.destroy();
                                this.widgets.quickCommentPanel.destroy();
                                this.widgets.quickCommentCancel = this.widgets.quickCommentSend = this.widgets.quickCommentPanel = null;
                            }
                        },

                        /**
                         * Loads the last comment of the project. The popup may have been opened on another
                         * project before the answer comes back: only the answer of the project shown is drawn.
                         */
                        _loadLastComment : function PL__loadLastComment(nodeRef)
                        {
                            this.quickCommentNodeRef = nodeRef;
                            Alfresco.util.Ajax.jsonGet(
                            {
                                url : Alfresco.constants.URL_SERVICECONTEXT + "components/node/" + nodeRef.replace(":/", "") + COMMENTS_PAGE_URL,
                                successCallback :
                                {
                                    fn : function(response)
                                    {
                                        var items = response.json ? response.json.items : null;
                                        if (this.quickCommentNodeRef === nodeRef && items && items.length > 0)
                                        {
                                            this._renderLastComment(items[0]);
                                        }
                                    },
                                    scope : this
                                }
                            });
                        },

                        _renderLastComment : function PL__renderLastComment(comment)
                        {
                            var container = Dom.get(this.id + "-quick-comment-last");
                            if (!container)
                            {
                                return;
                            }
                            var author = comment.author || {}, authorName = ((author.firstName || "") + " " + (author.lastName || "")).replace(/^\s+|\s+$/g, "");
                            // relativeTime returns markup
                            var date = comment.modifiedOnISO ? Alfresco.util.relativeTime(Alfresco.util.fromISO8601(comment.modifiedOnISO)) : "";

                            // The comment body is rich text already sanitised by the repository, as in the comment list
                            container.innerHTML = '<div class="quick-comment-meta"><span class="quick-comment-author">' + $html(authorName || author.username || "")
                                    + '</span><span class="quick-comment-date">' + date + '</span></div>'
                                    + '<div class="quick-comment-text">' + (comment.content || "") + '</div>';
                            Dom.removeClass(container, "hidden");
                        },

                        _sendQuickComment : function PL__sendQuickComment(project)
                        {
                            var field = Dom.get(this.id + "-quick-comment-content"), text = field ? field.value.replace(/^\s+|\s+$/g, "") : "";
                            if (text.length === 0)
                            {
                                field.focus();
                                return;
                            }

                            var comment = {
                                content : "<p>" + $html(text).replace(/\r?\n/g, "<br />") + "</p>"
                            };
                            if (project.siteId)
                            {
                                comment.site = project.siteId;
                            }

                            this.widgets.quickCommentSend.set("disabled", true);
                            Alfresco.util.Ajax.jsonPost(
                            {
                                url : Alfresco.constants.PROXY_URI + "api/node/" + project.nodeRef.replace(":/", "") + "/comments",
                                dataObj : comment,
                                successCallback :
                                {
                                    fn : function()
                                    {
                                        this._hideQuickComment();
                                        Alfresco.util.PopupManager.displayMessage(
                                        {
                                            text : this.msg("quick-comment.success")
                                        });
                                        YAHOO.Bubbling.fire(this.scopeId + "dataItemUpdated",
                                        {
                                            nodeRef : project.nodeRef
                                        });
                                    },
                                    scope : this
                                },
                                failureCallback :
                                {
                                    fn : function()
                                    {
                                        this.widgets.quickCommentSend.set("disabled", false);
                                        Alfresco.util.PopupManager.displayMessage(
                                        {
                                            text : this.msg("quick-comment.failure")
                                        });
                                    },
                                    scope : this
                                }
                            });
                        },

                        /**
                         * Data Item created event handler
                         * 
                         * @method onDataItemCreated
                         * @param layer
                         *            {object} Event fired
                         * @param args
                         *            {array} Event parameters (depends on event
                         *            type)
                         */
                        onDataItemCreated : function EntityDataGrid_onDataItemCreated(layer, args)
                        {
                        	var obj = args[1], instance = this;
                            if (obj && (obj.nodeRef !== null))
                            {
                                this.queryExecutionId = null;
                                window.location = beCPG.util.entityURL(instance.options.siteId,
                                		obj.nodeRef , "pjt:project",null,"View-properties");
                                                
                            }
                        }
                    }, true);

})();
