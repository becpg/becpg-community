/*
 * Copyright (c) 2009, Shlomy Gantz BlueBrick Inc. All rights reserved. Redistribution and use in source and binary
 * forms, with or without modification, are permitted provcurrDivIDed that the following conditions are met: *
 * Redistributions of source code must retain the above copyright notice, this list of conditions and the following
 * disclaimer. * Redistributions in binary form must reproduce the above copyright notice, this list of conditions and
 * the following disclaimer in the documentation and/or other materials provcurrDivIDed with the distribution. * Neither
 * the name of Shlomy Gantz or BlueBrick Inc. nor the names of its contributors may be used to endorse or promote
 * products derived from this software without specific prior written permission. thIS SOFTWARE IS PROvcurrDivIDED BY
 * SHLOMY GANTZ/BLUEBRICK INC. ''AS IS'' AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, thE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL SHLOMY
 * GANTZ/BLUEBRICK INC. BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR
 * BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY thEORY OF LIABILITY, WHEthER IN CONtrACT, StrICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OthERWISE) ARISING IN ANY WAY OUT OF thE USE OF thIS SOFTWARE, EVEN IF ADVISED OF thE
 * POSSIBILITY OF SUCH DAMAGE.
 */

/**
 * JSGantt component is a UI control that displays gantt charts based by using CSS and HTML
 * 
 * @module jsgantt
 * @title JSGantt
 */

var JSGantt;
if (!JSGantt) {
	JSGantt = {};

}

JSGantt.PREF_GANTT_FORMAT = "fr.becpg.gantt.format";
JSGantt.FORMATS = ["minute", "hour", "day", "week", "month", "quarter"];
JSGantt.MINUTE_MS = 60 * 1000;
JSGantt.HOUR_MS = 60 * JSGantt.MINUTE_MS;
JSGantt.DAY_MS = 24 * JSGantt.HOUR_MS;

(function() {


	JSGantt.register = function(parentComponent) {
		JSGantt.scope = parentComponent;

		JSGantt.msg = function(key) {
			return Alfresco.util.message.call(parentComponent, key, parentComponent.name, Array.prototype.slice.call(arguments).slice(1));
		};
	};



	/**
	 * Creates a task (one row) in gantt object
	 * 
	 * @class TaskItem
	 * @namespace JSGantt
	 * @constructor
	 * @for JSGantt
	 * @param pID
	 *            {String} Task unique numeric ID
	 * @param pName
	 *            {String} Task Name
	 * @param pStart
	 *            {Date} Task start date/time (not required for pGroup=1 )
	 * @param pEnd
	 *            {Date} Task end date/time, you can set the end time to 12:00 to indicate half-day (not required for
	 *            pGroup=1 )
	 * @param pColor
	 *            {String} Task bar RGB value
	 * @param pLink
	 *            {String} Task URL, clicking on the task will redirect to this url. Leave empty if you do not with the
	 *            Task also serve as a link
	 * @param pMile
	 *            {Boolean} Determines whether task is a milestone (1=Yes,0=No)
	 * @param pRes
	 *            {String} Resource to perform the task
	 * @param pComp
	 *            {Number} Percent complete (Number between 0 and 100)
	 * @param pGroup
	 *            {Boolean}
	 * @param pParent
	 *            {Number} ID of the parent task
	 * @param pOpen
	 *            {Boolean}
	 * @param pDepend
	 *            {String} Comma seperated list of IDs this task depends on
	 * @param pCaption
	 *            {String} Caption to be used instead of default caption (Resource). note : you should use
	 *            setCaption("Caption") in order to display the caption
	 * @return void
	 */
	JSGantt.TaskItem = function(pID, pName, pStart, pEnd, pColor, pLink, pMile, pRes, pComp, pGroup, pParent, pOpen,
		pDepend, pCaption, pLineColor, pSubProject, pTargetStart, pTargetEnd, pIsCritical) {




		/**
		 * the name of the attribute.
		 * 
		 * @property vcurrDivID
		 * @type String
		 * @default pID
		 * @private
		 */
		var vID = pID;

		/**
		 * @property vName
		 * @type String
		 * @default pName
		 * @private
		 */
		var vName = pName;

		/**
		 * @property vStart
		 * @type Datetime
		 * @default new Date()
		 * @private
		 */
		var vStart = JSGantt.parseDateStr(pStart);

		/**
		 * @property vEnd
		 * @type Datetime
		 * @default new Date()
		 * @private
		 */
		var vEnd = JSGantt.parseDateStr(pEnd);

		/**
		 * @property vColor
		 * @type String
		 * @default pColor
		 * @private
		 */
		var vColor = pColor;

		/**
		 * @property vLineColor
		 * @type String
		 * @default pColor
		 * @private
		 */
		var vLineColor = pLineColor;

		/**
		 * @property vLink
		 * @type String
		 * @default pLink
		 * @private
		 */
		var vLink = pLink;

		/**
		 * @property vMile
		 * @type Boolean
		 * @default pMile
		 * @private
		 */
		var vMile = pMile;

		/**
		 * @property vRes
		 * @type String
		 * @default pRes
		 * @private
		 */
		var vRes = pRes;

		/**
		 * @property vComp
		 * @type Number
		 * @default pComp
		 * @private
		 */
		var vComp = pComp;

		/**
		 * @property vGroup
		 * @type Boolean
		 * @default pGroup
		 * @private
		 */
		var vGroup = pGroup;

		/**
		 * @property vParent
		 * @type Number
		 * @default pParent
		 * @private
		 */
		var vParent = pParent;

		/**
		 * @property vOpen
		 * @type Boolean
		 * @default pOpen
		 * @private
		 */
		var vOpen = pOpen;

		/**
		 * @property vDepend
		 * @type String
		 * @default pDepend
		 * @private
		 */
		var vDepend = pDepend;

		/**
		 * @property vCaption
		 * @type String
		 * @default pCaption
		 * @private
		 */
		var vCaption = pCaption;

		/**
		 * @property vLevel
		 * @type Number
		 * @default 0
		 * @private
		 */
		var vLevel = 1;

		/**
		 * @property vNumKid
		 * @type Number
		 * @default 0
		 * @private
		 */
		var vNumKid = 0;

		/**
		 * @property vVisible
		 * @type Boolean
		 * @default 0
		 * @private
		 */
		var vVisible = 1;

		/**
		*  Planned dates
		*/
		var vTargetStart = pTargetStart != null ? JSGantt.parseDateStr(pTargetStart) : null;

		var vTargetEnd = pTargetEnd != null ? JSGantt.parseDateStr(pTargetEnd) : null;

		/**
		 * Sub project
		 */
		var vSubProject = pSubProject;

		/**
		* critical task  
		*/
		var vIsCritical = pIsCritical;

		var x1 = 0, y1 = 0, x2 = 0, y2 = 0;

		/**
		 * Unique row identifier, may differ from the task ID when the same task
		 * appears several times in the chart (e.g. resources view)
		 */
		var vRowId = null;

		/**
		 * Late flag, set by the caller that knows the planned dates or the delay of the task
		 */
		var vLate = false;

		/**
		 * Tells if the task is late
		 *
		 * @method getLate
		 * @return {Boolean}
		 */
		this.getLate = function() {
			return vLate;
		};

		/**
		 * Flags the task as late, its bar gets the gtask-late class
		 *
		 * @method setLate
		 * @param pLate
		 *            {Boolean}
		 * @return {void}
		 */
		this.setLate = function(pLate) {
			vLate = pLate === true;
		};

		/**
		 * Returns task ID
		 *
		 * @method getID
		 * @return {String}
		 */
		this.getID = function() {
			return vID;
		};
		/**
		 * Returns the unique row identifier used to build the row DOM ids
		 *
		 * @method getRowId
		 * @return {String}
		 */
		this.getRowId = function() {
			return vRowId !== null ? vRowId : vID;
		};
		/**
		 * Sets the unique row identifier
		 *
		 * @method setRowId
		 * @return {Void}
		 */
		this.setRowId = function(pRowId) {
			vRowId = pRowId;
		};
		/**
		 * Returns task name
		 * 
		 * @method getName
		 * @return {String}
		 */
		this.getName = function() {
			return vName;
		};
		/**
		 * Returns task start date
		 * 
		 * @method getStart
		 * @return {Datetime}
		 */
		this.getStart = function() {
			return vStart;
		};
		/**
		 * Returns task end date
		 * 
		 * @method getEnd
		 * @return {Datetime}
		 */
		this.getEnd = function() {
			return vMile ? vStart : vEnd;
		};

		/**
		 * Returns task start date
		 * 
		 * @method getTargetStart
		 * @return {Datetime}
		 */
		this.getTargetStart = function() {
			return vTargetStart;
		};
		/**
		 * Returns task end date
		 * 
		 * @method getTargetEnd
		 * @return {Datetime}
		 */
		this.getTargetEnd = function() {
			return vTargetEnd;
		};

		/**
		 * Returns task bar color (i.e. 00FF00)
		 * 
		 * @method getColor
		 * @return {String}
		 */
		this.getColor = function() {
			return vColor;
		};

		/**
		 * Returns Line color (i.e. 00FF00)
		 * 
		 * @method getColor
		 * @return {String}
		 */
		this.getLineColor = function() {
			return vLineColor;
		};

		/**
		 * Returns task URL (i.e. http://www.jsgantt.com)
		 * 
		 * @method getLink
		 * @return {String}
		 */
		this.getLink = function() {
			return vLink;
		};

		/**
		 * Returns whether task is a milestone (1=Yes,0=No)
		 * 
		 * @method getMile
		 * @return {Boolean}
		 */
		this.getMile = function() {
			return vMile;
		};

		/**
		 * Returns task dependencies as list of values (i.e. 123,122)
		 * 
		 * @method getDepend
		 * @return {String}
		 */
		this.getDepend = function() {
			if (vDepend) {
				return vDepend;
			}
			return null;
		};

		/**
		 * Returns task caption (if it exists)
		 * 
		 * @method getCaption
		 * @return {String}
		 */
		this.getCaption = function() {
			if (vCaption) {
				return vCaption;
			}
			return '';
		};

		/**
		 * Returns task resource name as string
		 * 
		 * @method getResource
		 * @return {String}
		 */
		this.getResource = function() {
			if (typeof (vRes) !== 'undefined' && vRes !== null) {
				return vRes;
			}
			return '&nbsp;';

		};

		/**
		 * Returns task completion percent as numeric value
		 * 
		 * @method getCompVal
		 * @return {Integer}
		 */
		this.getCompVal = function() {
			if (vComp) {
				return vComp;
			}
			return 0;

		};

		/**
		 * Returns task completion percent as formatted string (##%)
		 * 
		 * @method getCompStr
		 * @return {String}
		 */
		this.getCompStr = function() {
			if (vComp) {
				return vComp + '%';
			}
			return '';
		};

		/**
		 * Returns task duration as a fortmatted string based on the current selected format
		 * 
		 * @method getDuration
		 * @param vFormat
		 *            {String} selected format (minute,hour,day,week,month)
		 * @return {String}
		 */
		this.getDuration = function(vFormat) {
			var tmpPer = null, vDuration = null;

			if (vMile) {
				vDuration = '-';
			} else if (vFormat === 'hour') {
				tmpPer = Math.ceil((this.getEnd() - this.getStart()) / (60 * 60 * 1000));
				if (tmpPer === 1) {
					vDuration = '1 ' + JSGantt.msg("jsgantt.hour");
				} else {
					vDuration = tmpPer + ' ' + JSGantt.msg("jsgantt.hours");
				}
			}

			else if (vFormat === 'minute') {
				tmpPer = Math.ceil((this.getEnd() - this.getStart()) / (60 * 1000));
				if (tmpPer === 1) {
					vDuration = '1 ' + JSGantt.msg("jsgantt.minute");
				} else {
					vDuration = tmpPer + ' ' + JSGantt.msg("jsgantt.minutes");
				}
			}

			else { // if(vFormat == 'day') {
				tmpPer = Math.ceil((this.getEnd() - this.getStart()) / (24 * 60 * 60 * 1000) + 1);
				if (tmpPer === 1) {
					vDuration = '1 ' + JSGantt.msg("jsgantt.day");
				} else {
					vDuration = tmpPer + ' ' + JSGantt.msg("jsgantt.days");
				}
			}

			return vDuration;
		};

		/**
		 * Returns task parent ID
		 * 
		 * @method getParent
		 * @return {Number}
		 */
		this.getParent = function() {
			return vParent;
		};

		/**
		 * Returns whether task is a group (1=Yes,0=No)
		 * 
		 * @method getGroup
		 * @return {Integer}
		 */
		this.getGroup = function() {
			return vGroup;
		};

		/**
		 * 
		 */
		this.getSubProject = function() {
			return vSubProject;
		}

		/**
		 *
		 */
		this.getIsCritical = function() {
			return vIsCritical;
		};


		/**
		 * Returns whether task is open (1=Yes,0=No)
		 * 
		 * @method getOpen
		 * @return {Integer}
		 */
		this.getOpen = function() {
			return vOpen;
		};

		/**
		 * Returns task tree level (0,1,2,3...)
		 * 
		 * @method getLevel
		 * @return {Integer}
		 */
		this.getLevel = function() {
			return vLevel;
		};

		/**
		 * Returns the number of child tasks
		 * 
		 * @method getNumKids
		 * @return {Number}
		 */
		this.getNumKids = function() {
			return vNumKid;
		};
		/**
		 * Returns the X position of the left side of the task bar on the graph (right side)
		 * 
		 * @method getStartX
		 * @return {Number}
		 */
		this.getStartX = function() {
			return x1;
		};

		/**
		 * Returns the Y position of the top of the task bar on the graph (right side)
		 * 
		 * @method getStartY
		 * @return {Number}
		 */
		this.getStartY = function() {
			return y1;
		};

		/**
		 * Returns the X position of the right of the task bar on the graph (right side)
		 * 
		 * @method getEndX
		 * @return {Int}
		 */
		this.getEndX = function() {
			return x2;
		};

		/**
		 * Returns the Y position of the bottom of the task bar on the graph (right side)
		 * 
		 * @method getEndY
		 * @return {Number}
		 */
		this.getEndY = function() {
			return y2;
		};

		/**
		 * Returns whether task is visible (1=Yes,0=No)
		 * 
		 * @method getVisible
		 * @return {Boolean}
		 */
		this.getVisible = function() {
			return vVisible;
		};

		/**
		 * Set task dependencies
		 * 
		 * @method setDepend
		 * @param pDepend
		 *            {String} A comma delimited list of task IDs the current task depends on.
		 * @return {void}
		 */
		this.setDepend = function(ppDepend) {
			vDepend = ppDepend;
		};

		/**
		 * Set task start date/time
		 * 
		 * @method setStart
		 * @param pStart
		 *            {Datetime}
		 * @return {void}
		 */
		this.setStart = function(ppStart) {
			vStart = ppStart;
		};

		/**
		 * Set task end date/time
		 * 
		 * @method setEnd
		 * @param pEnd
		 *            {Datetime}
		 * @return {void}
		 */
		this.setEnd = function(ppEnd) {
			vEnd = ppEnd;
		};

		/**
		 * Set task tree level (0,1,2,3...)
		 * 
		 * @method setLevel
		 * @param pLevel
		 *            {Number}
		 * @return {void}
		 */
		this.setLevel = function(pLevel) {
			vLevel = pLevel;
		};

		/**
		 * Set Number of children for the task
		 * 
		 * @method setNumKid
		 * @param pNumKid
		 *            {Number}
		 * @return {void}
		 */
		this.setNumKid = function(pNumKid) {
			vNumKid = pNumKid;
		};

		/**
		 * Set task completion percentage
		 * 
		 * @method setCompVal
		 * @param pCompVal
		 *            {Number}
		 * @return {void}
		 */
		this.setCompVal = function(pCompVal) {
			vComp = pCompVal;
		};

		/**
		 * Set a task bar starting position (left)
		 * 
		 * @method setStartX
		 * @param pX
		 *            {Number}
		 * @return {void}
		 */
		this.setStartX = function(pX) {
			x1 = pX;
		};

		/**
		 * Set a task bar starting position (top)
		 * 
		 * @method setStartY
		 * @param pY
		 *            {Number}
		 * @return {String}
		 */
		this.setStartY = function(pY) {
			y1 = pY;
		};

		/**
		 * Set a task bar starting position (right)
		 * 
		 * @method setEndX
		 * @param pX
		 *            {Number}
		 * @return {String}
		 */
		this.setEndX = function(pX) {
			x2 = pX;
		};

		/**
		 * Set a task bar starting position (bottom)
		 * 
		 * @method setEndY
		 * @param pY
		 *            {Number}
		 * @return {String}
		 */
		this.setEndY = function(pY) {
			y2 = pY;
		};

		/**
		 * Set task open/closed
		 * 
		 * @method setOpen
		 * @param pOpen
		 *            {Boolean}
		 * @return {void}
		 */
		this.setOpen = function(ppOpen) {
			vOpen = ppOpen;
		};

		/**
		 * Set task visibility
		 * 
		 * @method setVisible
		 * @param pVisible
		 *            {Boolean}
		 * @return {void}
		 */
		this.setVisible = function(pVisible) {
			vVisible = pVisible;
		};

	};

	/**
	 * Creates the gant chart. for example:
	 * <p>
	 * var g = new JSGantt.GanttChart('g',document.getElementById('GanttChartdiv'), 'day');
	 * </p>
	 * var g = new JSGantt.GanttChart( - assign the gantt chart to a javascript variable called 'g' 'g' - the name of the
	 * variable that was just assigned (will be used later so that gantt object can reference itself)
	 * document.getElementById('GanttChartdiv') - reference to the div that will hold the gantt chart 'day' - default
	 * format will be by day
	 * 
	 * @class GanttChart
	 * @param pGanttVar
	 *            {String} the name of the gantt chart variable
	 * @param pDiv
	 *            {String} reference to the div that will hold the gantt chart
	 * @param pFormat
	 *            {String} default format (minute,hour,day,week,month,quarter)
	 * @return void
	 */

	JSGantt.GanttChart = function(pGanttVar, pDiv, pFormat, pIsMultilevel) {


		var preferences = new Alfresco.service.Preferences();

		/**
		 * the name of the gantt chart variable
		 * 
		 * @property vGanttVar
		 * @type String
		 * @default pGanttVar
		 * @private
		 */
		var vGanttVar = pGanttVar;
		/**
		 * the name of the gantt chart div
		 * 
		 * @property vDiv
		 * @type String
		 * @default pDiv
		 * @private
		 */
		var vDiv = pDiv;
		/**
		 * Flag telling if the sticky headers scroll listener is already bound
		 *
		 * @property vStickyHeadersBound
		 * @type Boolean
		 * @default false
		 * @private
		 */
		var vStickyHeadersBound = false;
		/**
		 * Selected format (minute,hour,day,week,month)
		 *
		 * @property vFormat
		 * @type String
		 * @default pFormat
		 * @private
		 */
		var vFormat = 'day';

		if (pFormat != null && pFormat.length > 0) {
			vFormat = pFormat;
		} else {
			vFormat = Alfresco.util.findValueByDotNotation(preferences.get(), JSGantt.PREF_GANTT_FORMAT);
			if (!vFormat) {
				vFormat = 'day';
			}
		}

		var vIsMultilevel = pIsMultilevel;


		/**
		 * Show resource column
		 * 
		 * @property vShowRes
		 * @type Number
		 * @default 1
		 * @private
		 */
		var vShowRes = 0;

		/**
		 * Element the format switch is drawn in, the header of the list when null
		 *
		 * @property vFormatSelectorHost
		 * @type HTMLElement
		 * @default null
		 */
		var vFormatSelectorHost = null;

		/**
		 * Header of the name column, the "jsgantt.name" message when null
		 *
		 * @property vNameLabel
		 * @type String
		 * @default null
		 */
		var vNameLabel = null;
		/**
		 * Show duration column
		 * 
		 * @property vShowDur
		 * @type Number
		 * @default 1
		 * @private
		 */
		var vShowDur = 1;
		/**
		 * Show percent complete column
		 * 
		 * @property vShowComp
		 * @type Number
		 * @default 1
		 * @private
		 */
		var vShowComp = 0;
		/**
		 * Show start date column
		 * 
		 * @property vShowStartDate
		 * @type Number
		 * @default 1
		 * @private
		 */
		var vShowStartDate = 0;
		/**
		 * Show end date column
		 * 
		 * @property vShowEndDate
		 * @type Number
		 * @default 1
		 * @private
		 */
		var vShowEndDate = 0;
		/**
		 * Show select checkbox
		 * 
		 * @property vShowSelect
		 * @type Number
		 * @default 0
		 * @private
		 */
		var vShowSelect = 1;

		/**
		 * Factor to augment col width
		 * 
		 * @property vColWidthFactor
		 * @type Number
		 * @default 1
		 * @private
		 */
		var vColWidthFactor = 1;
		/**
		 * Date input format
		 * 
		 * @property vDateInputFormat
		 * @type String
		 * @default "mm/dd/yyyy"
		 * @private
		 */
		var vDateInputFormat = "mm/dd/yyyy";
		/**
		 * Date display format
		 * 
		 * @property vDateDisplayFormat
		 * @type String
		 * @default "mm/dd/yy"
		 * @private
		 */
		var vDateDisplayFormat = "mm/dd/yy";

		var vNumUnits = 0;
		var vCaptionType = "";
		var vDepId = 1;
		var vTaskList = [];
		var vFormatArr = ["day", "week", "month", "quarter"];
		var vQuarterArr = [1, 1, 1, 2, 2, 2, 3, 3, 3, 4, 4, 4];
		var vMonthDaysArr = [31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31];
		//var vMonthWeeksArr = [5,  4,  4,  5,  4,  4,  5,  4,  5,  4,  4,  4];    
		var vMonthArr = Alfresco.util.message("months.long").split(",");


		/**
		 * Set current display format (minute/hour/day/week/month/quarter) Only the first 4 arguments are used, for
		 * example: <code>
		 * g.setFormatArr("day","week","month");
		 * </code> will show 3 formatting options (day/week/month)
		 * at the bottom right of the gantt chart
		 * 
		 * @method setFormatArr
		 * @return {void}
		 */
		this.setFormatArr = function() {
			vFormatArr = new Array();
			for (var i = 0; i < arguments.length; i++) {
				vFormatArr[i] = arguments[i];
			}
			if (vFormatArr.length > 4) {
				vFormatArr.length = 4;
			}
		};
		/**
		 * Show/Hide resource column
		 * 
		 * @param pShow
		 *            {Number} 1=Show,0=Hide
		 * @method setShowRes
		 * @return {void}
		 */
		this.setShowRes = function(pShow) {
			vShowRes = pShow;
		};
		/**
		 * Show/Hide duration column
		 * 
		 * @param pShow
		 *            {Number} 1=Show,0=Hide
		 * @method setShowDur
		 * @return {void}
		 */
		this.setShowDur = function(pShow) {
			vShowDur = pShow;
		};
		/**
		 * Show/Hide duration column
		 * 
		 * @param pShow
		 *            {Number} 1=Show,0=Hide
		 * @method setShowDur
		 * @return {void}
		 */
		this.setShowSelect = function(pShowSelect) {
			vShowSelect = pShowSelect;
		};
		/**
		 * Show/Hide duration column
		 * 
		 * @param pShow
		 *            {Number} 1=Show,0=Hide
		 * @method setShowDur
		 * @return {void}
		 */
		this.setColWidthFactor = function(pColWidthFactor) {
			vColWidthFactor = pColWidthFactor;
		};
		/**
		 * Show/Hide completed column
		 * 
		 * @param pShow
		 *            {Number} 1=Show,0=Hide
		 * @method setShowComp
		 * @return {void}
		 */
		this.setShowComp = function(pShow) {
			vShowComp = pShow;
		};
		/**
		 * Show/Hide start date column
		 * 
		 * @param pShow
		 *            {Number} 1=Show,0=Hide
		 * @method setShowStartDate
		 * @return {void}
		 */
		this.setShowStartDate = function(pShow) {
			vShowStartDate = pShow;
		};
		/**
		 * Show/Hide end date column
		 * 
		 * @param pShow
		 *            {Number} 1=Show,0=Hide
		 * @method setShowEndDate
		 * @return {void}
		 */
		this.setShowEndDate = function(pShow) {
			vShowEndDate = pShow;
		};
		/**
		 * Overall date input format
		 * 
		 * @param pShow
		 *            {String} (mm/dd/yyyy,dd/mm/yyyy,yyyy-mm-dd)
		 * @method setDateInputFormat
		 * @return {void}
		 */
		this.setDateInputFormat = function(pShow) {
			vDateInputFormat = pShow;
		};
		/**
		 * Overall date display format
		 * 
		 * @param pShow
		 *            {String} (mm/dd/yyyy,dd/mm/yyyy,yyyy-mm-dd)
		 * @method setDateDisplayFormat
		 * @return {void}
		 */
		this.setDateDisplayFormat = function(pShow) {
			vDateDisplayFormat = pShow;
		};
		/**
		 * Set gantt caption
		 * 
		 * @param pType
		 *            {String}
		 *            <p>
		 *            Caption-Displays a custom caption set in TaskItem<br>
		 *            Resource-Displays task resource<br>
		 *            Duration-Displays task duration<br>
		 *            Complete-Displays task percent complete
		 *            </p>
		 * @method setCaptionType
		 * @return {void}
		 */
		this.setCaptionType = function(pType) {
			vCaptionType = pType;
		};
		/**
		 * Set current display format and redraw gantt chart (minute/hour/day/week/month/quarter)
		 * 
		 * @param pFormat
		 *            {String} (mm/dd/yyyy,dd/mm/yyyy,yyyy-mm-dd)
		 * @method setFormat
		 * @return {void}
		 */
		this.setFormat = function(ppFormat) {
			vFormat = ppFormat;
			preferences.set(JSGantt.PREF_GANTT_FORMAT, ppFormat);
			this.Draw();
		};

		this.getFormat = function() {
			return vFormat;
		};
		/**
		 * Returns whether resource column is shown
		 * 
		 * @method getShowRes
		 * @return {Number}
		 */
		this.getShowRes = function() {
			return vShowRes;
		};
		/**
		 * Returns whether duration column is shown
		 * 
		 * @method getShowDur
		 * @return {Number}
		 */
		this.getShowDur = function() {
			return vShowDur;
		};
		/**
		 * Returns whether percent complete column is shown
		 * 
		 * @method getShowComp
		 * @return {Number}
		 */
		this.getShowComp = function() {
			return vShowComp;
		};
		/**
		 * Returns whether start date column is shown
		 * 
		 * @method getShowStartDate
		 * @return {Number}
		 */
		this.getShowStartDate = function() {
			return vShowStartDate;
		};
		/**
		 * Returns whether end date column is shown
		 * 
		 * @method getShowEndDate
		 * @return {Number}
		 */
		this.getShowEndDate = function() {
			return vShowEndDate;
		};
		/**
		 * Returns date input format
		 * 
		 * @method getDateInputFormat
		 * @return {String}
		 */
		this.getDateInputFormat = function() {
			return vDateInputFormat;
		};
		/**
		 * Returns current display format
		 * 
		 * @method getDateDisplayFormat
		 * @return {String}
		 */
		this.getDateDisplayFormat = function() {
			return vDateDisplayFormat;
		};
		/**
		 * Returns current gantt caption type
		 * 
		 * @method getCaptionType
		 * @return {String}
		 */
		this.getCaptionType = function() {
			return vCaptionType;
		};
		/**
		 * Calculates X/Y coordinates of a task and sets the Start and End properties of the TaskItem
		 * 
		 * @method CalcTaskXY
		 * @return {Void}
		 */
		this.CalcTaskXY = function() {
			var vList = this.getList();

			for (var i = 0; i < vList.length; i++) {
				var vcurrDivID = vList[i].getRowId();
				var vBarDiv = document.getElementById("bardiv_" + vcurrDivID);
				var vParDiv = document.getElementById("childgrid_" + vcurrDivID);

				if (vBarDiv) {
					vList[i].setStartX(vBarDiv.offsetLeft);
					vList[i].setStartY(vParDiv.offsetTop + vBarDiv.offsetTop + 6);
					vList[i].setEndX(vBarDiv.offsetLeft + vBarDiv.offsetWidth);
					vList[i].setEndY(vParDiv.offsetTop + vBarDiv.offsetTop + 6);
				}

			}
		};

		/**
		 * Adds a TaskItem to the Gantt object task list array
		 * 
		 * @method AddTaskItem
		 * @return {Void}
		 */
		this.AddTaskItem = function(value) {
			vTaskList.push(value);
		};
		/**
		 * Returns task list Array
		 * 
		 * @method getList
		 * @return {Array}
		 */
		this.getList = function() {
			return vTaskList;
		};

		/**
		 * Clears dependency lines between tasks
		 * 
		 * @method clearDependencies
		 * @return {Void}
		 */
		this.clearDependencies = function() {
			var divParent = document.getElementById('rightside');
			var depLine;
			var vMaxId = vDepId;
			for (var i = 1; i < vMaxId; i++) {
				depLine = document.getElementById("line" + i);
				if (depLine) {
					divParent.removeChild(depLine);
				}
			}
			vDepId = 1;
		};

		this.updateTaskTitleMaxWidth = function() {
			var nodes = YAHOO.util.Selector.query('td.ggTaskTitle span.task-title a.theme-color-1');
			if (nodes.length === 0) {
				return;
			}
			var tdNode = nodes[0].parentNode.parentNode.parentNode.parentNode;
			var sizeTd = YAHOO.util.Dom.getRegion(tdNode);
			for (var i = 0; i < nodes.length; i++) {
				YAHOO.util.Dom.setStyle(nodes[i], 'max-width', (sizeTd.width - 110) + 'px');
			}
		};

		this.scrollToY = function(yPos, vDivEl) {
			var me = this;
			var col1 = YAHOO.util.Dom.get('leftside');
			var scrollDiv = YAHOO.util.Dom.get('rightside');
			var computeContainerWidth = function() {
				return parseInt(YAHOO.util.Dom.getStyle(vDivEl, 'width').replace("px", ""), 10);
			};
			var size = computeContainerWidth();
			var max = (size - 350);
			var resize = new YAHOO.util.Resize('leftside', {
				handles: ['r'],
				minWidth: 350,
				maxWidth: max
			});

			var applyLayout = function(newWidth) {
				var sizeDiv = computeContainerWidth();
				var effectiveWidth = newWidth || parseInt(YAHOO.util.Dom.getStyle(col1, 'width'), 10);
				if (isNaN(effectiveWidth) || effectiveWidth <= 0) {
					effectiveWidth = Math.min(Math.max(350, Math.floor(sizeDiv * 0.4)), sizeDiv - 200);
					YAHOO.util.Dom.setStyle(col1, 'width', effectiveWidth + 'px');
				}
				YAHOO.util.Dom.setStyle(col1, 'height', '');
				var rightWidth = Math.max(sizeDiv - effectiveWidth - 6, 200);
				YAHOO.util.Dom.setStyle(scrollDiv, 'width', rightWidth + 'px');
				me.updateTaskTitleMaxWidth();
			};

			resize.on('resize', function(ev) {
				applyLayout(ev.width);
			});

			applyLayout();

			if (yPos) {
				scrollDiv.scrollLeft = yPos;
			}
		};

		/**
		 * Draw a straight line (colored one-pixel wide div), need to parameterize doc item
		 * 
		 * @method sLine
		 * @return {Void}
		 */
		this.sLine = function(x1, y1, x2, y2) {

			var vLeft = Math.min(x1, x2);
			var vTop = Math.min(y1, y2);
			var vWid = Math.abs(x2 - x1) + 1;
			var vHgt = Math.abs(y2 - y1) + 1;

			var vDoc = document.getElementById('rightside');

			// retrieve div
			var oDiv = document.createElement('div');
			oDiv.className = "ggline";
			oDiv.id = "line" + vDepId++;

			oDiv.style.left = vLeft + "px";
			oDiv.style.top = vTop + "px";
			oDiv.style.width = vWid + "px";
			oDiv.style.height = vHgt + "px";

			vDoc.appendChild(oDiv);

		};

		/**
		 * Draw a diaganol line (calc line x,y pairs and draw multiple one-by-one sLines)
		 * 
		 * @method dLine
		 * @return {Void}
		 */
		this.dLine = function(x1, y1, x2, y2) {

			var dx = x2 - x1;
			var dy = y2 - y1;
			var x = x1;
			var y = y1;

			var n = Math.max(Math.abs(dx), Math.abs(dy));
			dx = dx / n;
			dy = dy / n;
			for (var i = 0; i <= n; i++) {
				var vx = Math.round(x);
				var vy = Math.round(y);
				this.sLine(vx, vy, vx, vy);
				x += dx;
				y += dy;
			}

		};

		/**
		 * Draw dependency line between two points (task 1 end -> task 2 start)
		 * 
		 * @method drawDependency
		 * @return {Void}
		 */
		this.drawDependency = function(x1, y1, x2, y2) {

			var shareBody = Dom.get("Share");
			var isThemeBecpg = Dom.hasClass(shareBody, "yui-skin-becpg") || Dom.hasClass(shareBody, "yui-skin-ember-light")
				|| (shareBody !== null && /(^|\s)yui-skin-magoani(-alt\d+)?(\s|$)/.test(shareBody.className));
			var spacerSize = isThemeBecpg ? 16 : 12;

			if (x1 + spacerSize < x2) {
				this.sLine(x1, y1, x1 + 4, y1);
				this.sLine(x1 + 4, y1, x1 + 4, y2);
				this.sLine(x1 + 4, y2, x2 - 1, y2);

				//Arrow
				this.dLine(x2 - 2, y2, x2 - 5, y2 - 4);
				this.dLine(x2 - 2, y2, x2 - 5, y2 + 4);
				//            this.dLine(x2 - 2, y2, x2 - 3, y2 - 2);
				//            this.dLine(x2 - 2, y2, x2 - 3, y2 + 2);
			} else {
				this.sLine(x1, y1, x1 + 4, y1);
				this.sLine(x1 + 4, y1, x1 + 4, y2 - spacerSize);
				this.sLine(x1 + 4, y2 - spacerSize, x2 - (spacerSize + 4), y2 - spacerSize);
				this.sLine(x2 - (spacerSize + 4), y2 - spacerSize, x2 - (spacerSize + 4), y2);
				this.sLine(x2 - (spacerSize + 4), y2, x2 - 2, y2);

				//Arrow
				this.dLine(x2 - 1, y2, x2 - 5, y2 - 4);
				this.dLine(x2 - 1, y2, x2 - 5, y2 + 4);
				//            this.dLine(x2 - 2, y2, x2 - 3, y2 - 2);
				//            this.dLine(x2 - 2, y2, x2 - 3, y2 + 2);
			}
		};

		/**
		 * Draw all task dependencies
		 * 
		 * @method DrawDependencies
		 * @return {Void}
		 */
		this.DrawDependencies = function() {

			// First recalculate the x,y
			this.CalcTaskXY();

			this.clearDependencies();

			var vList = this.getList();
			for (var i = 0; i < vList.length; i++) {

				var vDepend = vList[i].getDepend();
				if (vDepend) {

					var vDependStr = vDepend + '';
					var vDepList = vDependStr.split(',');
					var n = vDepList.length;

					for (var k = 0; k < n; k++) {
						var vTask = this.getArrayLocationByID(vDepList[k]);

						if (vTask != null && vList[vTask].getVisible() == 1 && vList[i].getVisible() == 1) {

							if (vList[vTask].getMile()) {
								this.drawDependency(vList[vTask].getEndX() - 251, vList[vTask].getEndY() + 1, vList[i].getStartX() - 1,
									vList[i].getStartY() + 1);
							} else {
								this.drawDependency(vList[vTask].getEndX() + 1, vList[vTask].getEndY() + 1, vList[i].getStartX() - 1,
									vList[i].getStartY() + 1);
							}


						}
					}
				}
			}
		};

		/**
		 * Find location of TaskItem based on the task ID
		 * 
		 * @method getArrayLocationByID
		 * @return {Void}
		 */
		this.getArrayLocationByID = function(pId) {

			var vList = this.getList();
			for (var i = 0; i < vList.length; i++) {
				if (vList[i].getID() == pId)
					return i;
			}

			return null;
		};

		/**
		 * Draw gantt chart
		 * 
		 * @method Draw
		 * @return {Void}
		 */
		this.Draw = function() {

			var vMaxDate = null;
			var vMinDate = null;
			var vTmpDate = new Date();
			var vNxtDate = new Date();
			var vCurrDate = new Date();
			var vCurrPosY = 0;
			var vTaskLeft = 0;
			var vTaskRight = 0;
			var vcurrDivID = 0;
			var vMainTable = "";
			var vLeftTable = "";
			var vRightTable = "";
			var vDateRowStr = "";
			var vColWidth = 0;
			var vColUnit = 0;
			var vChartWidth = 0;
			var vNumDays = 0;
			var vDayWidth = 0;
			var vStr = "";
			var colNumber = 2;
			var vMargin = 0;

			if (vShowRes === 1) {
				colNumber++;
			}
			if (vShowDur === 1) {
				colNumber++;
			}
			if (vShowComp === 1) {
				colNumber++;
			}
			if (vShowStartDate === 1) {
				colNumber++;
			}
			if (vShowEndDate === 1) {
				colNumber++;
			}

			if (vTaskList.length > 0) {

				// Process all tasks preset parent date and completion %
				JSGantt.processRows(vTaskList, 0, -1, 1, 1, vIsMultilevel);

				// get overall min/max dates plus padding
				vMinDate = JSGantt.getMinDate(vTaskList, vFormat);
				vMaxDate = JSGantt.getMaxDate(vTaskList, vFormat);

				// Calculate chart width variables. vColWidth can be altered
				// manually
				// to change each column width
				// May be smart to make this a parameter of GanttChart or set it
				// based
				// on existing pWidth parameter
				if (vFormat == 'day' || vFormat == 'hour' || vFormat == 'minute') {
					vColWidth = 22 * vColWidthFactor;
					vColUnit = 1;
				} else if (vFormat == 'week') {
					vColWidth = 37 * vColWidthFactor;
					vColUnit = 7;
				} else if (vFormat == 'month') {
					vColWidth = 37 * vColWidthFactor;
					vColUnit = 30;
				} else if (vFormat == 'quarter') {
					vColWidth = 60 * vColWidthFactor;
					vColUnit = 90;
				}

				// The period runs on until the chart fills the pane it is drawn in, counted from today when the
				// chart opens scrolled to today, otherwise the dates stop short of the right edge
				JSGantt.extendMaxDate(vMaxDate, vFormat, vMinDate, JSGantt.getDaysToToday(vMinDate, vMaxDate)
					+ vDiv.offsetWidth * JSGantt.CHART_PANE_SHARE * vColUnit / vColWidth);

				vNumDays = (vMaxDate.getTime() - vMinDate.getTime()) / (24 * 60 * 60 * 1000);
				vNumUnits = vNumDays / vColUnit;

				vChartWidth = vNumUnits * vColWidth + 1;
				vDayWidth = (vColWidth / vColUnit) + (1 / vColUnit);

				vMainTable = '<div class="yui-gd yui-dt">';

				// DRAW the Left-side of the chart (names, resources, comp%)
				vLeftTable = '<div class="yui-u first" id="leftside"><table cellSpacing="0" cellPadding="0" border="0"><colgroup>';

				vLeftTable += '<col class="ggtaskCheckbox"/><col class="ggTaskTitle  ggCol' + colNumber + '"></col>';

				if (vShowRes === 1) {
					vLeftTable += '<col class="ggCol' + colNumber + '"></col>';
				}
				if (vShowDur === 1) {
					vLeftTable += '<col class="ggCol' + colNumber + '"></col>';
				}
				if (vShowComp === 1) {
					vLeftTable += '<col class="ggCol' + colNumber + '"></col>';
				}
				if (vShowStartDate === 1) {
					vLeftTable += '<col class="ggCol' + colNumber + '"></col>';
				}
				if (vShowEndDate === 1) {
					vLeftTable += '<col class="ggCol' + colNumber + '"></col>';
				}


				vLeftTable += '</colgroup><thead><tr class="gheader">';


				// The format switch sits in the header of the list unless the page gave it a place of its own
				vLeftTable += '<th  colspan="' + colNumber + '">' + (vFormatSelectorHost ? '' : this.renderFormatSelector());

				vLeftTable += '</th></tr>';

				vLeftTable += '<tr class="gheader">' + ' <th colspan="2" class="gname-head"><nobr>'
					+ (vNameLabel !== null ? vNameLabel : JSGantt.msg("jsgantt.name")) + '</nobr></th>';



				if (vShowRes === 1) {
					vLeftTable += '  <th class="nowrap" >' + JSGantt.msg("jsgantt.resource") + '</th>';
				}
				if (vShowDur === 1) {
					vLeftTable += '  <th  class="nowrap" >' + JSGantt.msg("jsgantt.duration") + '</th>';
				}
				if (vShowComp === 1) {
					vLeftTable += '  <th  class="nowrap" >' + JSGantt.msg("jsgantt.percomp") + '</th>';
				}
				if (vShowStartDate === 1) {
					vLeftTable += '  <th class="nowrap" >' + JSGantt.msg("jsgantt.begin") + '</th>';
				}
				if (vShowEndDate === 1) {
					vLeftTable += '  <th>' + JSGantt.msg("jsgantt.end") + '</th>';
				}

				vLeftTable += '</tr></thead><tbody class="yui-dt-data">';

				// Assign a unique row id per entry, the same task can appear under several groups (resources view)
				var vSeenIds = {};
				for (var vIdx = 0; vIdx < vTaskList.length; vIdx++) {
					var vTmpID = vTaskList[vIdx].getID();
					if (vSeenIds[vTmpID] === undefined) {
						vSeenIds[vTmpID] = 0;
						vTaskList[vIdx].setRowId(vTmpID);
					} else {
						vSeenIds[vTmpID]++;
						vTaskList[vIdx].setRowId(vTmpID + '_dup' + vSeenIds[vTmpID]);
					}
				}

				for (var i = 0; i < vTaskList.length; i++) {

					var vRowType = "row";
					if (vTaskList[i].getGroup()) {
						vRowType = "group";
					}

					vcurrDivID = vTaskList[i].getRowId();

					var vLineColorStyle = vTaskList[i].getLineColor() ? 'style="background-color:'
						+ vTaskList[i].getLineColor() + '"' : "";

					if (vTaskList[i].getVisible() === 0) {
						vLeftTable += '<tr id="child_' + vcurrDivID + '" class="g' + vRowType + ' hidden" ' + vLineColorStyle + ' onMouseover="g.mouseOver(this,\'' + vcurrDivID + '\',\'left\',\'' + vRowType + '\')" onMouseout="g.mouseOut(this,\'' + vcurrDivID + '\',\'left\',\'' + vRowType + '\')">';
					} else {
						vLeftTable += '<tr id="child_' + vcurrDivID + '"  class="g' + vRowType + '" ' + vLineColorStyle + ' onMouseover="g.mouseOver(this,\'' + vcurrDivID + '\',\'left\',\'' + vRowType + '\')" onMouseout="g.mouseOut(this,\'' + vcurrDivID + '\',\'left\',\'' + vRowType + '\')">';
					}

					if (vShowSelect === 1) {
						vLeftTable += '<td class="ggtaskCheckbox"><input type="checkbox" id="taskChecked-' + vcurrDivID + '" name="taskChecked" onclick="g.selectItem(this,\'' + vTaskList[i].getID() + '\');"  ' + (JSGantt.scope.selectedItems[vTaskList[i].getID()] ? ' checked="checked">'
							: '>') + '<label for="taskChecked-' + vcurrDivID + '"></label></td>';
					}


					vLeftTable += '  <td class="ggTaskTitle ggCol' + colNumber + '">';

					vMargin = (vTaskList[i].getLevel() - 1) * 25;


					if (vTaskList[i].getGroup()) {
						var gcssClass = "ggroup-collapsed";

						if (vTaskList[i].getOpen() == 1) {
							gcssClass = "ggroup-expanded";
						}

						if (vTaskList[i].getSubProject() != null || vIsMultilevel) {
							vLeftTable += '<div id="group_' + (vTaskList[i].getOpen() ? "expanded" : "collapsed") + '_' + vcurrDivID + '" style="margin-left:' + vMargin
								+ 'px;" class="onCollapsedAndExpanded" ><a href="#" class="' + JSGantt.scope.id + '-action-link"><span class="gicon '
								+ (gcssClass) + '"></span></a></div>';
						} else {
							vLeftTable += '<div style="margin-left:' + vMargin + 'px;" id="group_' + vcurrDivID + '" class="gicon ' + gcssClass + '" onclick="JSGantt.folder(\'' + vcurrDivID + '\',' + vGanttVar + ');' + vGanttVar + '.DrawDependencies();"></div>';
						}
					} else {

						vLeftTable += '<span  style="margin-left:' + vMargin + 'px;">&nbsp;</span>';
					}

					if (vTaskList[i].getSubProject() != null) {
						vLeftTable += '<span class="project-title task-title" > ' + vTaskList[i].getName() + '</span></td>';
					} else {
						vLeftTable += '<span class="task-title" > ' + vTaskList[i].getName() + '</span></td>';
					}

					if (vShowRes === 1) {
						vLeftTable += '  <td class="ggCol' + colNumber + '"  ><nobr>' + vTaskList[i].getResource() + '</nobr></td>';
					}
					if (vShowDur === 1) {
						vLeftTable += '  <td class="ggCol' + colNumber + '"  ><nobr>' + vTaskList[i].getDuration(vFormat) + '</nobr></td>';
					}
					if (vShowComp === 1) {

						vLeftTable += '  <td class="ggCol' + colNumber + '"  ><nobr>' + vTaskList[i].getCompStr() + '</nobr></td>';
					}
					if (vShowStartDate === 1) {
						vLeftTable += '  <td class="ggCol' + colNumber + '"  ><nobr>' + JSGantt.formatDateStr(vTaskList[i].getStart(),
							vDateDisplayFormat) + '</nobr></td>';
					}
					if (vShowEndDate === 1) {
						vLeftTable += '  <td class="ggCol' + colNumber + '"  ><nobr>' + JSGantt.formatDateStr(vTaskList[i].getEnd(),
							vDateDisplayFormat) + '</nobr></td>';
					}

					vLeftTable += '</tr>';

				}

				// DRAW the date format selector at bottom left. Another potential
				// GanttChart parameter to hide/show this selector
				vLeftTable += '</td></tr>';

				vLeftTable += '</tbody></table></td>';

				vMainTable += vLeftTable + "</div>";

				// Draw the Chart Rows
				vRightTable = '<div class="scroll yui-u" id="rightside">' + '<table style="width: ' + vChartWidth + 'px;" cellSpacing="0" cellPadding="0" border="0">' + '<thead><tr class="gheader">';

				vTmpDate.setFullYear(vMinDate.getFullYear(), vMinDate.getMonth(), vMinDate.getDate());
				vTmpDate.setHours(0);
				vTmpDate.setMinutes(0);

				// Major Date Header
				while (vTmpDate.getTime() <= vMaxDate.getTime()) {
					vStr = vTmpDate.getFullYear() + '';
					vStr = vStr.substring(0, 4);

					if (vFormat == 'minute') {
						vRightTable += '<th class="gdatehead"   colspan="60">';
						vRightTable += JSGantt.formatDateStr(vTmpDate, vDateDisplayFormat) + ' ' + vTmpDate.getHours() + ':00 -' + vTmpDate
							.getHours() + ':59 </th>';
						vTmpDate.setHours(vTmpDate.getHours() + 1);
					}

					if (vFormat == 'hour') {
						vRightTable += '<th class="gdatehead"   colspan="24">';
						vRightTable += JSGantt.formatDateStr(vTmpDate, vDateDisplayFormat) + '</th>';
						vTmpDate.setDate(vTmpDate.getDate() + 1);
					}

					if (vFormat == 'day') {

						vRightTable += '<th class="gdatehead"   colspan="7"><center>' + vTmpDate.getDate() + ' - ';
						vTmpDate.setDate(vTmpDate.getDate() + 6);
						vRightTable += JSGantt.formatDateStr(vTmpDate, vDateDisplayFormat) + '</center></th>';
						vTmpDate.setDate(vTmpDate.getDate() + 1);
					} else if (vFormat == 'week') {
						vRightTable += '<th class="gdatehead"  width=' + vColWidth + 'px><center>' + vStr + '</center></th>';
						vTmpDate.setDate(vTmpDate.getDate() + 7);
					} else if (vFormat == 'month') {
						vRightTable += '<th class="gdatehead"  width=' + vColWidth + 'px><center>' + vStr + '</center></th>';
						vTmpDate.setDate(vTmpDate.getDate() + 1);
						while (vTmpDate.getDate() > 1) {
							vTmpDate.setDate(vTmpDate.getDate() + 1);
						}
					} else if (vFormat == 'quarter') {
						vRightTable += '<th class="gdatehead"   width=' + vColWidth + 'px><center>' + vStr + '</center></th>';
						vTmpDate.setDate(vTmpDate.getDate() + 81);
						while (vTmpDate.getDate() > 1) {
							vTmpDate.setDate(vTmpDate.getDate() + 1);
						}
					}

				}

				vRightTable += '</tr><tr class="gheader">';

				// Minor Date header and Cell Rows
				vTmpDate.setFullYear(vMinDate.getFullYear(), vMinDate.getMonth(), vMinDate.getDate());
				vNxtDate.setFullYear(vMinDate.getFullYear(), vMinDate.getMonth(), vMinDate.getDate());
				var vNumCols = 0;



				while (vTmpDate.getTime() <= vMaxDate.getTime()) {
					var cssClass = "ghead", vHeader = "";

					if (vFormat == 'minute') {

						if (vTmpDate.getMinutes() === 0) {
							cssClass = "ghead current";
							vCurrPosY = vColWidth * vNumCols;
						}

						vHeader = vTmpDate.getMinutes();
						vTmpDate.setMinutes(vTmpDate.getMinutes() + 1);
					}

					else if (vFormat == 'hour') {

						if (vTmpDate.getHours() === 0) {
							cssClass = "ghead current";
							vCurrPosY = vColWidth * vNumCols;
						}
						vHeader = vTmpDate.getHours();
						vTmpDate.setHours(vTmpDate.getHours() + 1);
					}
					else if (vFormat == 'day') {

						if (vTmpDate.getDay() % 6 === 0) {
							cssClass = "gheadwkend";
						}

						if (JSGantt.formatDateStr(vCurrDate, 'shortDate') == JSGantt.formatDateStr(vTmpDate, 'shortDate')) {
							cssClass += " current";
							vCurrPosY = vColWidth * vNumCols;
						}

						vHeader = vTmpDate.getDate();
						vTmpDate.setDate(vTmpDate.getDate() + 1);

					}

					else if (vFormat == 'week') {

						vNxtDate.setDate(vNxtDate.getDate() + 7);
						if (vCurrDate >= vTmpDate && vCurrDate < vNxtDate) {
							cssClass = "ghead current";
							vCurrPosY = vColWidth * vNumCols;
						}
						var dateFormat = JSGantt.msg("jsgantt.dateformat");
						if (dateFormat == 'mm/dd/yyyy') {
							vHeader = (vTmpDate.getMonth() + 1) + '/' + vTmpDate.getDate();
						} else {
							vHeader = vTmpDate.getDate() + '/' + (vTmpDate.getMonth() + 1);
						}
						vTmpDate.setDate(vTmpDate.getDate() + 7);

					}
					else if (vFormat == 'month') {

						vNxtDate.setFullYear(vTmpDate.getFullYear(), vTmpDate.getMonth(), vMonthDaysArr[vTmpDate.getMonth()]);
						if (vCurrDate >= vTmpDate && vCurrDate < vNxtDate) {
							cssClass = "ghead current";
							vCurrPosY = vColWidth * vNumCols;
						}
						vHeader = vMonthArr[vTmpDate.getMonth()].substr(0, 3);
						vTmpDate.setDate(vTmpDate.getDate() + 1);

						while (vTmpDate.getDate() > 1) {
							vTmpDate.setDate(vTmpDate.getDate() + 1);
						}

					}

					else if (vFormat === 'quarter') {

						vNxtDate.setDate(vNxtDate.getDate() + 122);
						if (vTmpDate.getMonth() === 0 || vTmpDate.getMonth() === 1 || vTmpDate.getMonth() === 2)
							vNxtDate.setFullYear(vTmpDate.getFullYear(), 2, 31);
						else if (vTmpDate.getMonth() === 3 || vTmpDate.getMonth() === 4 || vTmpDate.getMonth() === 5)
							vNxtDate.setFullYear(vTmpDate.getFullYear(), 5, 30);
						else if (vTmpDate.getMonth() === 6 || vTmpDate.getMonth() === 7 || vTmpDate.getMonth() === 8)
							vNxtDate.setFullYear(vTmpDate.getFullYear(), 8, 30);
						else if (vTmpDate.getMonth() === 9 || vTmpDate.getMonth() === 10 || vTmpDate.getMonth() === 11)
							vNxtDate.setFullYear(vTmpDate.getFullYear(), 11, 31);

						if (vCurrDate >= vTmpDate && vCurrDate < vNxtDate) {
							cssClass = "ghead current";
							vCurrPosY = vColWidth * vNumCols;
						}

						vHeader = JSGantt.msg("jsgantt.quarter").substr(0, 3) + '. ' + vQuarterArr[vTmpDate.getMonth()];
						vTmpDate.setDate(vTmpDate.getDate() + 81);
						while (vTmpDate.getDate() > 1) {
							vTmpDate.setDate(vTmpDate.getDate() + 1);
						}

					}

					vDateRowStr += this.renderDateHeaderCell(cssClass, vColWidth, vHeader);
					vNumCols++;

				}

				vRightTable += vDateRowStr + '</tr>';
				vRightTable += '</thead></table>';

				// Draw each row

				for (i = 0; i < vTaskList.length; i++) {

					vTmpDate.setFullYear(vMinDate.getFullYear(), vMinDate.getMonth(), vMinDate.getDate());
					var vTaskStart = vTaskList[i].getStart();
					var vTaskEnd = vTaskList[i].getEnd();


					vcurrDivID = vTaskList[i].getRowId();

					// vNumUnits = Math.ceil((vTaskList[i].getEnd() -
					// vTaskList[i].getStart()) / (24 * 60 * 60 * 1000)) + 1;
					vNumUnits = (vTaskList[i].getEnd() - vTaskStart) / (24 * 60 * 60 * 1000) + 1;
					if (vFormat == 'hour' || vFormat == 'minute') {
						vNumUnits = (vTaskList[i].getEnd() - vTaskStart) / (60 * 1000) + 1;
					}

					if (vTaskList[i].getVisible() === 0) {
						vRightTable += '<div id="childgrid_' + vcurrDivID + '" style="position:relative;" class="hidden" >';
					} else {
						vRightTable += '<div id="childgrid_' + vcurrDivID + '" style="position:relative">';
					}

					var vTimeFactor = (24 * 60 * 60 * 1000);

					if (vFormat == 'minute') {
						vTimeFactor = (60 * 1000);

					} else if (vFormat == 'hour') {
						vTimeFactor = (60 * 60 * 1000);
					}

					vTaskRight = (vTaskEnd.getTime() - vTaskStart.getTime()) / (vTimeFactor) + 1 / vColUnit;
					vTaskLeft = Math.ceil((vTaskStart.getTime() - vMinDate.getTime()) / (vTimeFactor));

					if (g.getCaptionType()) {
						var vCaptionStr = '';
						switch (g.getCaptionType()) {
							case 'Caption':
								vCaptionStr = vTaskList[i].getCaption();
								break;
							case 'Resource':
								vCaptionStr = vTaskList[i].getResource();
								break;
							case 'Duration':
								vCaptionStr = vTaskList[i].getDuration(vFormat);
								break;
							case 'Complete':
								vCaptionStr = vTaskList[i].getCompStr();
								break;
							case 'Name':
								vCaptionStr = vTaskList[i].getName();
								break;
							case 'Dates':
								vCaptionStr = JSGantt.formatDateStr(vTaskList[i].getStart(), vDateDisplayFormat) + ' - '
									+ JSGantt.formatDateStr(vTaskList[i].getEnd(), vDateDisplayFormat);
								break;
						}
					}


					var vClass = "row";
					if (vTaskList[i].getMile()) {
						vClass = "mile";
					} else if (vTaskList[i].getGroup()) {
						vClass = "group";
					}

					vLineColorStyle = vTaskList[i].getLineColor() ? 'style="background-color:'
						+ vTaskList[i].getLineColor() + '"' : "";

					vRightTable += '<div><table style="width: ' + vChartWidth + 'px;"><tbody class="yui-dt-data">'
						+ '<tr id="childrow_' + vcurrDivID + '" ' + vLineColorStyle + ' class="g' + vClass + '" onMouseover="g.mouseOver(this,\''
						+ vcurrDivID + '\',\'right\',\'' + vClass + '\')" onMouseout="g.mouseOut(this,\''
						+ vcurrDivID + '\',\'right\',\'' + vClass + '\')">'
						+ this.renderGridCell(vChartWidth) + '</tr></tbody></table></div>';


					if (vTaskList[i].getMile()) {

						// Build date string for Title
						vDateRowStr = JSGantt.formatDateStr(vTaskStart, vDateDisplayFormat);

						vRightTable += this.renderMile(vcurrDivID, vTaskLeft, vDayWidth, vDateRowStr, vCaptionStr, vTaskList[i]);


					} else {

						// Build date string for Title
						vDateRowStr = JSGantt.formatDateStr(vTaskStart, vDateDisplayFormat) + ' - ' + JSGantt.formatDateStr(
							vTaskEnd, vDateDisplayFormat);

						// Draw Group Bar which has outer div with inner group div and
						// several small divs to left and right to create angled-end
						// indicators
						if (vTaskList[i].getGroup()) {

							var m = 0, milesDiv = "", vTaskLeftCustom = 0, vDateRowStrCustom = "";

							for (m = i + 1; m < vTaskList.length; m++) {
								if (!vTaskList[m].getGroup() && vTaskList[m].getMile() && vTaskList[m].getParent() == vcurrDivID) {

									vTaskLeftCustom = Math.ceil((vTaskList[m].getStart().getTime() - vMinDate.getTime()) / (vTimeFactor));

									vDateRowStrCustom = JSGantt.formatDateStr(vTaskList[m].getStart(), vDateDisplayFormat);

									if (vDayWidth < 6) {
										vTaskLeftCustom = vTaskLeftCustom - Math.ceil(6 / vDayWidth);
									}

									milesDiv += '<div style="position:absolute;top:5px; left:' +
										Math.ceil(vTaskLeftCustom * (vDayWidth) + 1) + 'px; z-index:1; background-color:#'
										+ vTaskList[m].getColor() + ';" title="' + vDateRowStrCustom + '" class="milestone" >&nbsp;</div>';
								}
							}


							vRightTable += milesDiv + this.renderGroup(vcurrDivID, vTaskLeft, vTaskRight, vDayWidth, vDateRowStr, vCaptionStr, vTaskList[i]);

						} else {


							// Draw planned task
							var vTaskTargetStart = vTaskList[i].getTargetStart();
							var vTaskTargetEnd = vTaskList[i].getTargetEnd();

							if (vTaskTargetStart != null && vTaskTargetEnd != null) {
								var vTargetTaskRight = (vTaskTargetEnd.getTime() - vTaskTargetStart.getTime()) / (vTimeFactor) + 1 / vColUnit;
								var vTargetTaskLeft = Math.ceil((vTaskTargetStart.getTime() - vMinDate.getTime()) / (vTimeFactor));


								vRightTable += this.renderPlanTask(vcurrDivID, vTargetTaskLeft, vTargetTaskRight, vDayWidth,
									JSGantt.formatDateStr(vTaskTargetStart, vDateDisplayFormat) + ' - ' + JSGantt.formatDateStr(vTaskTargetEnd, vDateDisplayFormat), vTaskList[i]);
							}

							// Draw Task Bar which has outer div with enclosed colored
							// bar
							// div, and opaque completion div
							vRightTable += this.renderTask(vcurrDivID, vTaskLeft, vTaskRight, vDayWidth, vDateRowStr, vCaptionStr, vTaskList[i]);


						}


					}
					vRightTable += '</div>';

				}


				vMainTable += vRightTable + this.renderToday(vMinDate, vMaxDate, vDayWidth) + '</div></div>';

				vDiv.innerHTML = vMainTable;
				this.paintGrid(vDiv, vFormat);
				if (vFormatSelectorHost) {
					vFormatSelectorHost.innerHTML = this.renderFormatSelector();
				}

			}


			this.scrollToY(vCurrPosY, vDiv);

			this.bindStickyHeaders();

		};

		/**
		 * Keep the gantt headers (columns and dates rows) visible when scrolling the page vertically
		 *
		 * @method bindStickyHeaders
		 * @return {Void}
		 */
		this.bindStickyHeaders = function() {
			if (vDiv == null) {
				return;
			}
			if (vDiv._ganttStickyCleanup) {
				vDiv._ganttStickyCleanup();
				vDiv._ganttStickyCleanup = null;
			}
			var me = this;
			var rafId = null;
			var scheduleUpdate = function() {
				if (rafId !== null) {
					return;
				}
				if (window.requestAnimationFrame) {
					rafId = window.requestAnimationFrame(function() {
						rafId = null;
						me.updateStickyHeaders();
					});
				} else {
					me.updateStickyHeaders();
				}
			};
			YAHOO.util.Event.addListener(window, "scroll", scheduleUpdate);
			YAHOO.util.Event.addListener(window, "resize", scheduleUpdate);
			var resizeObserver = null;
			if (window.ResizeObserver) {
				var workloadEl = document.querySelector(".project-workload");
				if (workloadEl) {
					resizeObserver = new window.ResizeObserver(scheduleUpdate);
					resizeObserver.observe(workloadEl);
				}
			}
			vDiv._ganttStickyCleanup = function() {
				YAHOO.util.Event.removeListener(window, "scroll", scheduleUpdate);
				YAHOO.util.Event.removeListener(window, "resize", scheduleUpdate);
				if (resizeObserver) {
					resizeObserver.disconnect();
				}
				if (rafId !== null && window.cancelAnimationFrame) {
					window.cancelAnimationFrame(rafId);
					rafId = null;
				}
			};
			vStickyHeadersBound = true;
			this.updateStickyHeaders();
		};

		/**
		 * Translates the gantt table headers so that they stay visible on vertical scroll
		 *
		 * @method updateStickyHeaders
		 * @return {Void}
		 */
		this.updateStickyHeaders = function() {
			if (vDiv == null || vDiv.getElementsByTagName == null) {
				return;
			}
			var vTables = vDiv.getElementsByTagName("table");
			for (var i = 0; i < vTables.length; i++) {
				var vTable = vTables[i];
				var vHead = vTable.tHead;
				if (vHead != null && vTable.getBoundingClientRect != null) {
					var vRect = vTable.getBoundingClientRect();
					var vOffset = 0;
					if (vRect.top < 0 && vRect.bottom > vHead.offsetHeight) {
						vOffset = Math.min(-vRect.top, Math.max(vTable.offsetHeight - vHead.offsetHeight, 0));
					}
					if (vOffset > 0) {
						vHead.style.transform = "translateY(" + Math.round(vOffset) + "px)";
						YAHOO.util.Dom.addClass(vHead, "ghead-floating");
					} else {
						vHead.style.transform = "";
						YAHOO.util.Dom.removeClass(vHead, "ghead-floating");
					}
				}
			}
		};

		/**
		 * Gives the format switch a place outside the chart, a toolbar for instance
		 *
		 * @method setFormatSelectorHost
		 * @param pHost
		 *            {HTMLElement} - Element the switch is drawn in
		 */
		this.setFormatSelectorHost = function(pHost) {
			vFormatSelectorHost = pHost;
		};

		/**
		 * Sets the header of the name column, "Name" by default
		 *
		 * @method setNameLabel
		 * @param pLabel
		 *            {String} - Header text
		 */
		this.setNameLabel = function(pLabel) {
			vNameLabel = pLabel;
		};

		/**
		 * Format switch (day, week, month, quarter...) of the chart header
		 *
		 * @method renderFormatSelector
		 * @return {String} html
		 */
		this.renderFormatSelector = function() {
			var vEnabledFormats = vFormatArr.join();
			var vHtml = '<span class="gformat-title">' + JSGantt.msg("jsgantt.format") + ':&nbsp;</span><span class="gformats">';

			for (var i = 0; i < JSGantt.FORMATS.length; i++) {
				var vName = JSGantt.FORMATS[i];
				if (vEnabledFormats.indexOf(vName) != -1) {
					var vChecked = vFormat == vName;
					vHtml += '<label class="gformat' + (vChecked ? ' gformat-selected' : '') + '"><input type="radio" name="radFormat" value="' + vName + '"'
						+ (vChecked ? ' checked' : ' onclick="JSGantt.changeFormat(\'' + vName + '\',' + vGanttVar + ');"') + '>'
						+ '<span>' + JSGantt.msg("jsgantt." + vName) + '</span></label>';
				}
			}

			return vHtml + '</span><button type="button" class="gtoday-btn" onclick="JSGantt.scrollToToday(' + vGanttVar + ');">'
				+ JSGantt.msg("jsgantt.today") + '</button>';
		};

		/**
		 * Smoothly centers the horizontal Gantt viewport on the today marker line
		 *
		 * @method scrollToToday
		 * @return {Void}
		 */
		this.scrollToToday = function() {
			var vRight = YAHOO.util.Dom.get("rightside");
			if (!vRight) {
				return;
			}
			var vToday = vRight.querySelector ? vRight.querySelector(".gtoday") : null;
			if (!vToday) {
				return;
			}
			var vTarget = Math.max(0, vToday.offsetLeft - Math.floor(vRight.clientWidth / 2));
			if (vRight.scrollTo) {
				vRight.scrollTo({ left: vTarget, behavior: "smooth" });
			} else {
				vRight.scrollLeft = vTarget;
			}
		};

		/**
		 * Vertical marker of the current date, empty when today is outside the chart
		 *
		 * @method renderToday
		 * @return {String} html
		 */
		this.renderToday = function(vMinDate, vMaxDate, vDayWidth) {
			var vToday = new Date();
			if (vToday.getTime() < vMinDate.getTime() || vToday.getTime() > vMaxDate.getTime()) {
				return '';
			}

			var vTimeFactor = JSGantt.DAY_MS;
			if (vFormat == 'minute') {
				vTimeFactor = JSGantt.MINUTE_MS;
			} else if (vFormat == 'hour') {
				vTimeFactor = JSGantt.HOUR_MS;
			}

			var vLeft = Math.ceil((vToday.getTime() - vMinDate.getTime()) / vTimeFactor * vDayWidth);
			return '<div class="gtoday" style="left:' + vLeft + 'px"><span class="gtoday-label">' + JSGantt.msg("jsgantt.today") + '</span></div>';
		};

		/**
		 * CSS classes telling the state of a bar: late and/or done
		 *
		 * @method getBarStateClass
		 * @return {String} classes, each one prefixed by a space
		 */
		this.getBarStateClass = function(vTask, vPrefix) {
			return (vTask.getLate() ? ' ' + vPrefix + '-late' : '') + (vTask.getCompVal() >= 100 ? ' ' + vPrefix + '-done' : '');
		};

		/**
		 * Title attribute holding the text of a caption, which jsgantt.css cuts with an ellipsis
		 *
		 * @method renderCaptionTitle
		 * @param vCaptionHtml {String} caption markup
		 * @return {String} the attribute, empty when there is no caption
		 */
		this.renderCaptionTitle = function(vCaptionHtml) {
			if (vCaptionHtml == null || vCaptionHtml.length === 0) {
				return '';
			}
			return ' title="' + String(vCaptionHtml).replace(/<[^>]*>/g, '').replace(/"/g, '&quot;') + '"';
		};

		this.renderCaption = function(vCaptionStr, vTask, vLeft) {
			var vCompStr = vTask.getCompStr();
			if ((vCaptionStr == null || vCaptionStr.length === 0) && vCompStr.length === 0) {
				return '';
			}
			return '<div class="gcaption"' + this.renderCaptionTitle(vCaptionStr) + ' style="top:-3px; left:' + vLeft + 'px">'
				+ (vCompStr.length > 0 ? '<span class="gcaption-comp">' + vCompStr + '</span>' : '')
				+ '<span class="gcaption-text">' + (vCaptionStr != null ? vCaptionStr : '') + '</span></div>';
		};

		this.renderMile = function(vcurrDivID, vTaskLeft, vDayWidth, vDateRowStr, vCaptionStr, vTask) {
			if (vDayWidth < 6) {
				vTaskLeft = vTaskLeft - Math.ceil(6 / vDayWidth);
			}

			return '<div id="bardiv_' + vcurrDivID + '" style="position:absolute; top:3px; left:' + Math
				.ceil(vTaskLeft * (vDayWidth) + 1) + 'px; height: 16px; width:266px; overflow:hidden;z-index:2;">' + '  <div id="taskbar_' + vcurrDivID + '" title="' + vDateRowStr
				+ '"  class="milestone ' + (vTask.getCompVal() < 100 ? "" : "completed") + '" style="background-color:#' + vTask.getColor() + ';">&nbsp;</div>'
				+ ((vCaptionStr != null && vCaptionStr.length > 0) ? '<div class="gcaption"' + this.renderCaptionTitle(vCaptionStr) + ' style="top:0px; left:20px">' + vCaptionStr + '</div>' : '') + '</div>';

		};

		this.renderTask = function(vcurrDivID, vTaskLeft, vTaskRight, vDayWidth, vDateRowStr, vCaptionStr, vTask) {
			return '<div id="bardiv_' + vcurrDivID + '" class="gtaskdiv" style="position:absolute; left:'
				+ Math.ceil(vTaskLeft * (vDayWidth) - 1) + 'px; height:18px;z-index:2; width:'
				+ Math.ceil((vTaskRight) * (vDayWidth) - 1) + 'px">' + '<div id="taskbar_' + vcurrDivID + '" title="' + vDateRowStr
				+ '" class="gtask' + (vTask.getIsCritical() ? ' critical' : '') + this.getBarStateClass(vTask, 'gtask') + '" style="background-color:#' + vTask.getColor() + '; --gtask-legend-color:#' + vTask.getColor() + '; width:' + Math.ceil((vTaskRight) * (vDayWidth) - 1) + 'px;"  >'
				+ '<div class="gcomplete" style="width:' + vTask.getCompStr() + ';">' + '</div>' + '</div>'
				+ this.renderCaption(vCaptionStr, vTask, Math.ceil((vTaskRight) * (vDayWidth) - 1) + 6) + '</div>';

		};

		this.renderPlanTask = function(vcurrDivID, vTaskLeft, vTaskRight, vDayWidth, vDateRowStr, vTask) {

			return '<div id="planbardiv_' + vcurrDivID + '" class="gtaskplandiv" style="position:absolute; left:'
				+ Math.ceil(vTaskLeft * (vDayWidth) - 2) + 'px; height:18px;z-index:2; width:'
				+ Math.ceil((vTaskRight) * (vDayWidth) - 1) + 'px">' + '<div id="taskbarplan_' + vcurrDivID + '" title="' + vDateRowStr
				+ '" class="gtaskplan" style="background-color:#' + vTask.getColor() + '; width:' + Math.ceil((vTaskRight) * (vDayWidth) - 1) + 'px;"  >'
				+ '</div></div>';

		};

		this.renderGroup = function(vcurrDivID, vTaskLeft, vTaskRight, vDayWidth, vDateRowStr, vCaptionStr, vTask) {
			return '<div id="bardiv_' + vcurrDivID + '" class="ggtaskdiv" style="position:absolute; top:8px; left:'
				+ Math.ceil(vTaskLeft * (vDayWidth) - 1) + 'px; height: 7px; width:'
				+ Math.ceil((vTaskRight) * (vDayWidth) - 1) + 'px">' + '<div id="taskbar_' + vcurrDivID + '" title="' + vDateRowStr + '" class="ggtask' + this.getBarStateClass(vTask, 'ggtask') + '" style="width:'
				+ Math.ceil((vTaskRight) * (vDayWidth) - 1) + 'px;">'
				+ '<div class="ggcomplete" style="width:' + vTask.getCompStr() + '" ></div></div>'
				+ this.renderCaption(vCaptionStr, vTask, Math.ceil((vTaskRight) * (vDayWidth) - 1) + 6) + '</div>';
		};


		this.renderDateHeaderCell = function(cssClass, vColWidth, vHeader) {
			return '<th class="' + cssClass + '"  ><div style="width: ' + vColWidth + 'px">' + vHeader + '</div></th>';
		};

		/**
		 * Single cell of a task row. The day columns are not repeated in every row: weekends and
		 * today are painted behind the bars by paintGrid, a chart over several years would
		 * otherwise build hundreds of thousands of cells.
		 *
		 * @method renderGridCell
		 * @param pChartWidth
		 *            {Number} - Estimated width of the chart, used until paintGrid measures it
		 * @return {String} the cell markup
		 */
		this.renderGridCell = function(pChartWidth) {
			return '<td class="ghead ggridrow"><div style="width: var(--gantt-grid-width, ' + pChartWidth + 'px)">&nbsp;&nbsp;</div></td>';
		};

		/**
		 * Paints the weekends and today behind every task row, from the positions of the date
		 * header cells, through CSS variables set on the chart container.
		 *
		 * @method paintGrid
		 * @param pDiv
		 *            {HTMLElement} - Chart container
		 * @param pFormat
		 *            {String} - Current format (minute,hour,day...)
		 * @return {Void}
		 */
		this.paintGrid = function(pDiv, pFormat) {
			var vHeaderRows = YAHOO.util.Dom.getElementsByClassName("gheader", "tr", pDiv);
			if (vHeaderRows.length === 0 || vHeaderRows[vHeaderRows.length - 1].cells.length < 2) {
				return;
			}
			var vCells = vHeaderRows[vHeaderRows.length - 1].cells, vOrigin = vCells[0].offsetLeft, vPitch = vCells[1].offsetLeft - vOrigin;
			var vImages = [], vSizes = [], vPositions = [], vRepeats = [];
			var vToday = JSGantt.findGridCell(vCells, function(pIndex) {
				return YAHOO.util.Dom.hasClass(vCells[pIndex], "current");
			});
			if (vToday >= 0) {
				vImages.push("linear-gradient(var(--gantt-today), var(--gantt-today))");
				vSizes.push(vPitch + "px 100%");
				vPositions.push((vCells[vToday].offsetLeft - vOrigin) + "px 0");
				vRepeats.push("no-repeat");
			}
			var vSaturday = pFormat == "day" ? JSGantt.findGridCell(vCells, function(pIndex) {
				return pIndex + 1 < vCells.length && YAHOO.util.Dom.hasClass(vCells[pIndex], "gheadwkend")
					&& YAHOO.util.Dom.hasClass(vCells[pIndex + 1], "gheadwkend");
			}) : -1;
			if (vSaturday >= 0) {
				vImages.push("linear-gradient(to right, var(--gantt-weekend) " + (2 * vPitch) + "px, transparent " + (2 * vPitch) + "px)");
				vSizes.push((7 * vPitch) + "px 100%");
				vPositions.push(((vCells[vSaturday].offsetLeft - vOrigin) % (7 * vPitch)) + "px 0");
				vRepeats.push("repeat-x");
			}
			pDiv.style.setProperty("--gantt-grid-width", YAHOO.util.Dom.getAncestorByTagName(vCells[0], "table").offsetWidth + "px");
			pDiv.style.setProperty("--gantt-grid-image", vImages.length > 0 ? vImages.join(", ") : "none");
			pDiv.style.setProperty("--gantt-grid-size", vSizes.join(", ") || "auto");
			pDiv.style.setProperty("--gantt-grid-position", vPositions.join(", ") || "0 0");
			pDiv.style.setProperty("--gantt-grid-repeat", vRepeats.join(", ") || "no-repeat");
		};

		/**
		 * Select nodeRef when checkbox click
		 */
		this.selectItem = function(input, id) {

			JSGantt.scope.selectedItems[id] = input.checked;
			YAHOO.Bubbling.fire(JSGantt.scope.scopeId + "selectedItemsChanged");
		};

		/**
		 * Mouseover behaviour for gantt row
		 * 
		 * @method mouseOver
		 * @return {Void}
		 */
		this.mouseOver = function(pObj, pID, pPos) {
			var vcurrDivID = 'childrow_' + pID;
			if (pPos == 'right') {
				vcurrDivID = 'child_' + pID;
			}

			Dom.addClass(pObj, "highlight");
			Dom.addClass(vcurrDivID, "highlight");
		};

		/**
		 * Mouseout behaviour for gantt row
		 * 
		 * @method mouseOut
		 * @return {Void}
		 */
		this.mouseOut = function(pObj, pID, pPos) {
			var vcurrDivID = 'childrow_' + pID;
			if (pPos == 'right') {
				vcurrDivID = 'child_' + pID;
			}

			Dom.removeClass(pObj, "highlight");
			Dom.removeClass(vcurrDivID, "highlight");

		};

	}; // GanttChart

	/**
	 * @class
	 */

	/**
	 * Recursively process task tree ... set min, max dates of parent tasks and identfy task level.
	 * 
	 * @method processRows
	 * @param pList
	 *            {Array} - Array of TaskItem Objects
	 * @param pID
	 *            {Number} - task ID
	 * @param pRow
	 *            {Number} - Row in chart
	 * @param pLevel
	 *            {Number} - Current tree level
	 * @param pOpen
	 *            {Boolean}
	 * @return void
	 */
	JSGantt.processRows = function(pList, pID, pRow, pLevel, pOpen, pIsMultilevel) {

		var vMinDate = new Date();
		var vMaxDate = new Date();
		var vMinSet = 0;
		var vMaxSet = 0;
		var vList = pList;
		var vLevel = pLevel;
		var vNumKid = 0;
		var vVisible = pOpen;

		for (var i = 0; i < pList.length; i++) {
			if (pList[i].getParent() == pID) {
				vVisible = pOpen;
				pList[i].setVisible(vVisible);
				if (vVisible == 1 && pList[i].getOpen() === 0) {
					vVisible = 0;
				}

				pList[i].setLevel(vLevel);
				vNumKid++;

				if (pList[i].getGroup() === 1) {
					JSGantt.processRows(vList, pList[i].getID(), i, vLevel + 1, vVisible, pIsMultilevel);
				}

				if (!pIsMultilevel) {
					if (vMinSet === 0 || pList[i].getStart() < vMinDate) {
						vMinDate = pList[i].getStart();
						vMinSet = 1;
					}

					if (vMaxSet === 0 || pList[i].getEnd() > vMaxDate) {
						vMaxDate = pList[i].getEnd();
						vMaxSet = 1;
					}
				}
			}

		}

		if (pRow >= 0 && !pList[pRow].getMile() && pList[pRow].getSubProject() == null) {
			if (!pIsMultilevel) {
				pList[pRow].setStart(vMinDate);
				pList[pRow].setEnd(vMaxDate);
			}
			pList[pRow].setNumKid(vNumKid);

		}

	};

	/**
	 * Determine the minimum date of all tasks and set lower bound based on format
	 * 
	 * @method getMinDate
	 * @param pList
	 *            {Array} - Array of TaskItem Objects
	 * @param pFormat
	 *            {String} - current format (minute,hour,day...)
	 * @return {Datetime}
	 */
	JSGantt.getMinDate = function getMinDate(pList, pFormat) {

		var vDate = new Date(), vStart;

		vDate.setFullYear(pList[0].getStart().getFullYear(), pList[0].getStart().getMonth(), pList[0].getStart()
			.getDate());

		// Parse all Task End dates to find min
		for (var i = 0; i < pList.length; i++) {
			vStart = pList[i].getStart();
			if (vStart.getTime() < vDate.getTime())
				vDate.setFullYear(pList[i].getStart().getFullYear(), pList[i].getStart().getMonth(), pList[i].getStart()
					.getDate());
		}

		if (pFormat == 'minute' || pFormat == 'hour') {
			vDate.setHours(0);
			vDate.setMinutes(0);
		}
		// Adjust min date to specific format boundaries (first of week or first
		// of
		// month)
		else if (pFormat == 'day') {
			vDate.setDate(vDate.getDate() - 1);
			while (vDate.getDay() % 7 > 0) {
				vDate.setDate(vDate.getDate() - 1);
			}

		}

		else if (pFormat == 'week') {
			vDate.setDate(vDate.getDate() - 7);
			while (vDate.getDay() % 7 > 0) {
				vDate.setDate(vDate.getDate() - 1);
			}

		}

		else if (pFormat == 'month') {
			while (vDate.getDate() > 1) {
				vDate.setDate(vDate.getDate() - 1);
			}
		}

		else if (pFormat == 'quarter') {
			if (vDate.getMonth() === 0 || vDate.getMonth() === 1 || vDate.getMonth() === 2) {
				vDate.setFullYear(vDate.getFullYear(), 0, 1);
			} else if (vDate.getMonth() === 3 || vDate.getMonth() === 4 || vDate.getMonth() === 5) {
				vDate.setFullYear(vDate.getFullYear(), 3, 1);
			} else if (vDate.getMonth() === 6 || vDate.getMonth() === 7 || vDate.getMonth() === 8) {
				vDate.setFullYear(vDate.getFullYear(), 6, 1);
			} else if (vDate.getMonth() === 9 || vDate.getMonth() === 10 || vDate.getMonth() === 11) {
				vDate.setFullYear(vDate.getFullYear(), 9, 1);
			}

		}

		return (vDate);

	};

	/**
	 * Used to determine the minimum date of all tasks and set lower bound based on format
	 * 
	 * @method getMaxDate
	 * @param pList
	 *            {Array} - Array of TaskItem Objects
	 * @param pFormat
	 *            {String} - current format (minute,hour,day...)
	 * @return {Datetime}
	 */
	JSGantt.getMaxDate = function(pList, pFormat) {
		var vDate = new Date();

		vDate.setFullYear(pList[0].getEnd().getFullYear(), pList[0].getEnd().getMonth(), pList[0].getEnd().getDate());

		// Parse all Task End dates to find max
		for (var i = 0; i < pList.length; i++) {
			if (pList[i].getEnd().getTime() > vDate.getTime()) {
				// vDate.setFullYear(pList[0].getEnd().getFullYear(),
				// pList[0].getEnd().getMonth(), pList[0].getEnd().getDate());
				vDate.setTime(pList[i].getEnd().getTime());
			}
		}



		if (pFormat == 'minute') {
			vDate.setHours(vDate.getHours() + 1);
			vDate.setMinutes(59);
		}

		if (pFormat == 'hour') {
			vDate.setHours(vDate.getHours() + 2);
		}

		// Adjust max date to specific format boundaries (end of week or end of
		// month)
		if (pFormat == 'day') {


			vDate.setDate(vDate.getDate() + 1);

			if (vDate.getDay() == 0) {
				vDate.setDate(vDate.getDate() + 1);
			}

			while (vDate.getDay() % 6 > 0) {
				vDate.setDate(vDate.getDate() + 1);
			}

		}

		if (pFormat == 'week') {
			// For weeks, what is the last logical boundary?
			vDate.setDate(vDate.getDate() + 11);

			while (vDate.getDay() % 6 > 0) {
				vDate.setDate(vDate.getDate() + 1);
			}

		}

		// Set to last day of current Month
		if (pFormat == 'month') {
			while (vDate.getDay() > 1) {
				vDate.setDate(vDate.getDate() + 1);
			}

			vDate.setDate(vDate.getDate() - 1);
		}

		// Set to last day of current Quarter
		if (pFormat == 'quarter') {
			if (vDate.getMonth() === 0 || vDate.getMonth() === 1 || vDate.getMonth() === 2)
				vDate.setFullYear(vDate.getFullYear(), 2, 31);
			else if (vDate.getMonth() === 3 || vDate.getMonth() === 4 || vDate.getMonth() === 5)
				vDate.setFullYear(vDate.getFullYear(), 5, 30);
			else if (vDate.getMonth() === 6 || vDate.getMonth() === 7 || vDate.getMonth() === 8)
				vDate.setFullYear(vDate.getFullYear(), 8, 30);
			else if (vDate.getMonth() === 9 || vDate.getMonth() === 10 || vDate.getMonth() === 11)
				vDate.setFullYear(vDate.getFullYear(), 11, 31);

		}

		return (vDate);

	};

	/**
	 * Share of the width of the Gantt taken by the chart, next to the list of tasks
	 */
	JSGantt.CHART_PANE_SHARE = 0.66;

	/**
	 * Index of the first header cell that matches a test.
	 *
	 * @method findGridCell
	 * @param pCells
	 *            {HTMLCollection} - Date header cells
	 * @param pTest
	 *            {Function} - Test on a cell index
	 * @return {Number} the index, -1 when no cell matches
	 */
	JSGantt.findGridCell = function(pCells, pTest) {
		for (var i = 0; i < pCells.length; i++) {
			if (pTest(i)) {
				return i;
			}
		}
		return -1;
	};

	/**
	 * Days from the first date of the chart to today, 0 when today is outside the chart
	 *
	 * @method getDaysToToday
	 * @param pMinDate
	 *            {Date} - First date of the chart
	 * @param pMaxDate
	 *            {Date} - Last date of the chart
	 * @return {Number} days
	 */
	JSGantt.getDaysToToday = function(pMinDate, pMaxDate) {
		var vNow = new Date().getTime();
		if (vNow <= pMinDate.getTime() || vNow > pMaxDate.getTime()) {
			return 0;
		}
		return (vNow - pMinDate.getTime()) / JSGantt.DAY_MS;
	};

	/**
	 * Pushes the last date of the chart forward, by whole weeks or whole quarters so that it
	 * stays on a boundary of the format, until the chart spans a number of days.
	 *
	 * @method extendMaxDate
	 * @param pMaxDate
	 *            {Date} - Last date of the chart, moved in place
	 * @param pFormat
	 *            {String} - Current format (minute,hour,day...)
	 * @param pMinDate
	 *            {Date} - First date of the chart
	 * @param pDays
	 *            {Number} - Days the chart has to span
	 */
	JSGantt.extendMaxDate = function(pMaxDate, pFormat, pMinDate, pDays) {
		var vDayTime = 24 * 60 * 60 * 1000, vMaxSteps = 1000;
		for (var i = 0; i < vMaxSteps && (pMaxDate.getTime() - pMinDate.getTime()) / vDayTime < pDays; i++) {
			if (pFormat == 'quarter') {
				pMaxDate.setFullYear(pMaxDate.getFullYear(), pMaxDate.getMonth() + 4, 0);
			} else {
				pMaxDate.setDate(pMaxDate.getDate() + 7);
			}
		}
	};

	/**
	 * Change display format of current gantt chart
	 * 
	 * @method changeFormat
	 * @param pFormat
	 *            {String} - Current format (minute,hour,day...)
	 * @param ganttObj
	 *            {GanttChart} - the gantt object
	 * @return {void}
	 */
	JSGantt.changeFormat = function(pFormat, ganttObj) {

		if (ganttObj) {
			ganttObj.setFormat(pFormat);
			ganttObj.DrawDependencies();
		} else {
			alert('Chart undefined');
		}
	};

	/**
	 * Centers the Gantt chart horizontal scroll on today's marker
	 *
	 * @method scrollToToday
	 * @param ganttObj {GanttChart} - the gantt object
	 * @return {void}
	 */
	JSGantt.scrollToToday = function(ganttObj) {
		if (ganttObj && ganttObj.scrollToToday) {
			ganttObj.scrollToToday();
		}
	};

	/**
	 * Open/Close and hide/show children of specified task
	 * 
	 * @method folder
	 * @param pID
	 *            {Number} - Task ID
	 * @param ganttObj
	 *            {GanttChart} - the gantt object
	 * @return {void}
	 */
	JSGantt.folder = function(pID, ganttObj) {

		var vList = ganttObj.getList();

		for (var i = 0; i < vList.length; i++) {
			if (vList[i].getID() == pID) {

				if (vList[i].getOpen() == 1) {
					vList[i].setOpen(0);
					JSGantt.toogleDiv(pID, ganttObj, 0);
					Dom.removeClass('group_' + pID, "ggroup-expanded");
					Dom.addClass('group_' + pID, "ggroup-collapsed");

				} else {

					vList[i].setOpen(1);
					JSGantt.toogleDiv(pID, ganttObj, 1);
					Dom.removeClass('group_' + pID, "ggroup-collapsed");
					Dom.addClass('group_' + pID, "ggroup-expanded");

				}


			}
		}
	};

	/**
	 * Toogle children of a task
	 * 
	 * @method hide
	 * @param pID
	 *            {Number} - Task ID
	 * @param ganttObj
	 *            {GanttChart} - the gantt object
	 * @param pShow
	 *            {pShow} - 0/1 hide or show div
	 * @return {void}
	 */
	JSGantt.toogleDiv = function(pID, ganttObj, pShow) {
		var vList = ganttObj.getList();
		var vCurrRowID = 0;

		for (var i = 0; i < vList.length; i++) {
			if (vList[i].getParent() == pID) {
				vCurrRowID = vList[i].getRowId();
				if (pShow == 0) {
					Dom.addClass('child_' + vCurrRowID, "hidden");
					Dom.addClass('childgrid_' + vCurrRowID, "hidden");
				} else {
					Dom.removeClass('child_' + vCurrRowID, "hidden");
					Dom.removeClass('childgrid_' + vCurrRowID, "hidden");
				}
				vList[i].setVisible(pShow);
				if (vList[i].getGroup() == 1) {
					JSGantt.toogleDiv(vList[i].getID(), ganttObj, pShow);
				}
			}

		}
	};


	/**
	 * Parse dates based on gantt date format setting as defined in JSGantt.GanttChart.setDateInputFormat()
	 * 
	 * @method parseDateStr
	 * @param pDateStr
	 *            {String} - A string that contains the date (i.e. "01/01/09")
	 * @return {Datetime}
	 */
	JSGantt.parseDateStr = function(pDateStr) {
		if (pDateStr === null || pDateStr.length < 1) {
			return new Date();
		}
		if (pDateStr instanceof Date) {
			return pDateStr;
		}

		var ret = Alfresco.util.fromISO8601(pDateStr);
		if (ret === null) {
			return new Date();
		}

		return ret;
	};

	/**
	 * Display a formatted date based on gantt date format setting as defined in
	 * JSGantt.GanttChart.setDateDisplayFormat()
	 * 
	 * @method formatDateStr
	 * @param pDate
	 *            {Date} - A javascript date object
	 * @param pFormatStr
	 *            {String} - the date format (mm/dd/yyyy,dd/mm/yyyy,yyyy-mm-dd...)
	 * @return {String}
	 */
	JSGantt.formatDateStr = function(pDate, pFormatStr) {

		return Alfresco.util.formatDate(pDate, pFormatStr);

	};

})();
