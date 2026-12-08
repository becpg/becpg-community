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
 * OlapGraph component.
 * 
 * @author "Matthieu Laborie <matthieu.laborie@becpg.fr>
 * @namespace beCPG
 * @class beCPG.component.OlapGraph
 */
(function() {

   /**
    * Preferences
    */
   var PREFERENCES_OLAP = "fr.becpg.olap.chart.dashlet", PREF_QUERY = "query", PREF_CHART_TYPE = "chartType";

   /**
    * Dashboard OlapChart constructor.
    * 
    * @param {String}
    *            htmlId The HTML id of the parent element
    * @return {beCPG.component.OlapChart } The new component instance
    * @constructor
    */
   beCPG.dashlet.OlapChart = function(fieldHtmlId) {
      this.id = fieldHtmlId;

      beCPG.dashlet.OlapChart.superclass.constructor.call(this, "beCPG.dashlet.OlapChart", fieldHtmlId, [ "button",
            "container", "menu", "datasource" ]);

      // Initialise prototype properties
      this.preferencesService = new Alfresco.service.Preferences();
      // the chart type only lays out the dashlet: it stays in the browser, the query stays on the server (#37683)
      this.localPreferencesService = new beCPG.service.LocalPreferences();

   };

   YAHOO.extend(beCPG.dashlet.OlapChart, Alfresco.component.Base, {

      /**
       * dataSource
       */
      dataSource : null,
      
      /**
       * dataSource for ccc charts 
       */
      cDataSource : null,

      /**
       * saiku-ui
       */
      saikuUrl : null,

      /**
       * Object container for initialization options
       * 
       * @property options
       * @type object
       */
      options : {

         /**
          * Current siteId.
          * 
          * @property siteId
          * @type string
          */
         siteId : "",

         /**
          * Component region ID.
          * 
          * @property regionId
          * @type string
          */
         regionId : ""
      },

      /**
       * @param menuItem
       */
      onChartSelected : function OlapChart_onChartSelected(menuItem) {
         var scope = this;
         if (menuItem) {
            scope.chartPicker.value = encodeURIComponent(menuItem.value);
            scope.preferencesService.set(scope.getPreference(PREF_QUERY), scope.chartPicker.value, {
               successCallback : {
                  fn : scope.onChartClicked(scope),
                  scope : this
               }
            });
         }

      },

      /**
       * @param ev
       */
      onChartClicked : function(ev) {
         this.loadChartData();
      },
      /**
       * @param menuItem
       */
      onChartTypeSelected : function OlapChart_onChartSelected(menuItem) {
         var scope = this;
         if (menuItem) {
            scope.chartTypePicker.value = menuItem.value;
            scope.localPreferencesService.set(scope.getPreference(PREF_CHART_TYPE), scope.chartTypePicker.value);
            scope.render();
         }
      },
      /**
       * @param suffix
       * @returns {String}
       */
      getPreference : function OlapChart_getPreference(suffix) {
         var opt = this.options;
         return PREFERENCES_OLAP + "." + opt.regionId + (opt.siteId ? ("." + opt.siteId) : "") + (suffix ? "." + suffix
               : "");

      },

      /**
       * @returns {OlapChart_onReady}
       */
      onReady : function OlapChart_onReady() {

         var me = this;

         // A menu button rather than a split button: the whole button opens the list, a click on the label
         // only reloaded the chart and left the users thinking the picker was broken
         this.chartPicker = new YAHOO.widget.Button(me.id + "-charPicker-button", {
            type : "menu",
            menu : me.id + "-charPicker-select",
            lazyloadmenu : true
         });

         this.chartTypePicker = new YAHOO.widget.Button(me.id + "-chartTypePicker-button", {
            type : "menu",
            menu : me.id + "-chartTypePicker-select",
            lazyloadmenu : false
         });

         this.chartPicker.getMenu().subscribe("click", function(p_sType, p_aArgs) {
            var menuItem = p_aArgs[1];
            if (menuItem) {
               me.chartPicker.set("label", beCPG.util.withMenuArrow(menuItem.cfg.getProperty("text")));
               me.onChartSelected.call(me, menuItem);
            }
         });

         this.chartTypePicker.getMenu().subscribe("click", function(p_sType, p_aArgs) {
            var menuItem = p_aArgs[1];
            if (menuItem) {
               me.chartTypePicker.set("label", beCPG.util.withMenuArrow(menuItem.cfg.getProperty("text")));
               me.onChartTypeSelected.call(me, menuItem);
            }
         });

         Alfresco.util.Ajax.request({
            url : Alfresco.constants.PROXY_URI + "becpg/olap/chart",
            successCallback : {
               fn : me.fillQueries,
               scope : this
            },
            failureCallback : {
               fn : function() {
                  // DO nothing
               },
               scope : this
            }
         });

      },

      /**
       * @param response
       */
      fillQueries : function OlapChart_fillQueries(response) {

         var me = this, json = response.json,items = [];

         if (json !== null) {
            for (var i = 0; i < json.queries.length; i++) {
               items.push({
                  text : json.queries[i].queryName,
                  value : json.queries[i].queryId
               });
            }

            // #3529 sort queries by name
            items.sort(function (a, b){
         	   return a.text.toLowerCase().localeCompare(b.text.toLowerCase());
            });

            me.chartPicker.getMenu().addItems(items);
            me.chartPicker.getMenu().render(document.body);
            // Without a saved preference the dashlet shows the first query, otherwise it stays empty
            if (items.length > 0) {
               me.selectMenuValue(me.chartPicker, encodeURIComponent(items[0].value));
            }

            me.saikuUrl = json.metadata.olapSSOUrl;

         }

         // Load preferences to override default filter and range
         me.selectMenuValue(me.chartTypePicker, "barChart");

         this.preferencesService.request(me.getPreference(), {
            successCallback : {
               fn : function(p_oResponse) {
                  var queryPreference = Alfresco.util.findValueByDotNotation(p_oResponse.json, me
                        .getPreference(PREF_QUERY), null);
                  if (queryPreference !== null && me.hasMenuValue(me.chartPicker, queryPreference)) {
                     me.selectMenuValue(me.chartPicker, queryPreference);
                  }

                  var chartTypePreference = me.localPreferencesService.get(me.getPreference(PREF_CHART_TYPE));
                  if (chartTypePreference !== null) {
                     me.selectMenuValue(me.chartTypePicker, chartTypePreference);

                  }
                  me.loadChartData();
               },
               scope : this
            },
            failureCallback : {
               fn : function() {
                  var chartTypePreference = me.localPreferencesService.get(me.getPreference(PREF_CHART_TYPE));
                  if (chartTypePreference !== null) {
                     me.selectMenuValue(me.chartTypePicker, chartTypePreference);
                  }
                  me.loadChartData();
               },
               scope : this
            }
         });

      },

      /**
       * @param picker
       * @param value
       */
      selectMenuValue : function OlapChart_selectMenuValue(picker, value) {
         picker.value = value;
         var menuItem = this.findMenuItem(picker, value);
         if (menuItem !== null) {
            picker.set("label", beCPG.util.withMenuArrow(menuItem.cfg.getProperty("text")));
         }
      },

      /**
       * Tells whether the picker menu still offers a value, a saved query may have been deleted since.
       *
       * @param picker the YUI menu button
       * @param value the value as kept by the picker
       * @return true when a menu item carries this value
       */
      hasMenuValue : function OlapChart_hasMenuValue(picker, value) {
         return this.findMenuItem(picker, value) !== null;
      },

      /**
       * The query picker keeps its value URI-encoded (see onChartSelected) while its menu items carry the raw
       * query id, so both sides are compared encoded; the chart type ids are plain words, unchanged by the encoding.
       *
       * @param picker the YUI menu button
       * @param value the value as kept by the picker
       * @return the matching menu item, or null
       */
      findMenuItem : function OlapChart_findMenuItem(picker, value) {
         var menuItems = picker.getMenu().getItems();
         for (var i = 0; i < menuItems.length; i++) {
            if (encodeURIComponent(menuItems[i].value) === value) {
               return menuItems[i];
            }
         }
         return null;
      },

      /**
       * 
       */
      loadChartData : function OlapChart_loadChartData() {
         if (this.chartPicker.value !== null && this.chartPicker.value.length > 0) {
            Alfresco.util.Ajax.request({
               url : Alfresco.constants.PROXY_URI + "becpg/olap/chart?olapQueryId=" + this.chartPicker.value,
               successCallback : {
                  fn : this.processData,
                  scope : this
               },
               failureCallback : {
                  fn : function() {
                     // DO nothing
                  },
                  scope : this
               }
            });
         }
      },
      
      
      
      /**
       * @param response
       * @returns {OlapChart_processData}
       */
      processData : function OlapChart_processData(response) {

         this.data = response.json;

         this.cDataSource = {};
         this.cDataSource.metadata = this.data.metadatas;
         this.cDataSource.resultset = this.data.resultsets;
		  
         var myFieldDefs = [];
         this.columnDefs = [];
         this.seriesDef = [];
         this.barChartSeriesDef = [];

         for (var i in this.data.metadatas) {
            myFieldDefs.push("col" + i);
            this.columnDefs.push({
               key : "col" + i,
               label : this.data.metadatas[i].colName
            });
            if (i > 0) {
               this.seriesDef.push({
                  displayName : this.data.metadatas[i].colName,
                  yField : "col" + i
               });
               this.barChartSeriesDef.push({
                  displayName : this.data.metadatas[i].colName,
                  xField : "col" + i
               });
            }
         }

         this.dataSource = new YAHOO.util.DataSource(this.data.resultsets);
         this.dataSource.responseType = YAHOO.util.DataSource.TYPE_JSARRAY;
         this.dataSource.responseSchema = {
            fields : myFieldDefs
         };

         this.render();

      },
      
      /**
       * Show toolTip message 
       */
      showTooltipMessage : function OlapChart_render(scene){
    	  return scene.vars.series.label + 
	       "<br /> " + scene.vars.category.label + 
	       "<br /> "    + scene.vars.value.value ;
      },
      
      /**
       * Render OLAP Chart
       */
      render : function OlapChart_render() {
        var me = this;

      require(dojoConfig,["bccc"], function(pvc){
         if (me.dataSource !== null) {
        	 
        	var elWidth = document.getElementById(me.id+"-chartContainer").offsetWidth;
         	var elHieght = document.getElementById(me.id+"-chartContainer").offsetHeight;

            if (me.chartTypePicker.value == "lineChart") {
            	new pvc.LineChart({
        	        canvas: me.id + "-chart",
        	        width:  elWidth,
        	        height: elHieght,
        	        dotsVisible: true,
        	        baseAxisSize: 40,
        	        baseAxisDomainRoundMode: 'nice',
        	        // Panels/legend
            	    legend: true,
            	    legendPosition: 'bottom',
                    legendAlign: 'center',
                    legendDot_shape: 'circle',
        	        animate:    true,
        	        selectable: true,
        	        hoverable:  true,
        	        tooltipFormat : function(scene){
        	        	return me.showTooltipMessage(scene);
        	        }
        	    })
        	    .setData(me.cDataSource, {crosstabMode: true})
        	    .render();
            	
            } else if (me.chartTypePicker.value == "barChart") {

            	new pvc.BarChart({
            	    canvas: me.id + "-chart",
            	    width:  elWidth,
            	    height: elHieght,
            	    orientation: 'horizontal',
            	    axisGrid: true,
            	    axisGrid_strokeStyle: '#F7F8F9',
            	    axisLabel_font: 'normal 10px "Open Sans"',   
            	    panelSizeRatio: 0.3,
            	    // Panels/legend
            	    legend: true,
            	    legendPosition: 'bottom',
                    legendAlign: 'center',
            	    animate:    true,
            	    selectable: true,
            	    hoverable:  true,
            	    tooltipFormat : function(scene){
         		       return me.showTooltipMessage(scene);
         		 }

            	})
            	.setData(me.cDataSource, {crosstabMode: true})
            	.render();

            } else if (me.chartTypePicker.value == "columnChart") {
            	new pvc.BarChart({
           		 canvas: me.id + "-chart",
           		 width:  elWidth,
           		 height: elHieght,
           		 panelSizeRatio: 0.3,
           		 // Panels/legend
           		 legend: true,
           		 legendPosition: 'bottom',
           		 legendAlign: 'center',
           		 animate: true,
           		 baseAxisGrid: true,
           		 selectable: true,
           		 tooltipFormat : function(scene){
           			return me.showTooltipMessage(scene);
        		 }
           	    })
           	    .setData(me.cDataSource, {crosstabMode: true})
           	    .render();

            } else if (me.chartTypePicker.value == "pieChart") {
            	new pvc.PieChart({
            	    canvas: me.id + "-chart",
            	    width:  elWidth,
            	    height: elHieght,
            	    valuesVisible: true,
            	    valuesFont: 'lighter 11px "Open Sans"',
            	    explodedSliceRadius: '10%',
            	    slice_offsetRadius: function(scene) {
            	        return scene.isSelected() ? '10%' : 0;
            	    },
            	    // Panels/legend
            	    legend: true,
            	    legendPosition: 'right',
                    legendAlign: 'center',
                    legendDot_shape: 'circle',
                    legendLabel_textStyle: function(scene) {
                        var colorScale = me.panel.axes.color.scale;
                        return colorScale(me.getValue());
                    },
            	    selectable: true,
            	    hoverable:  true,
            	    tooltipFormat : function(scene){
            	    	return me.showTooltipMessage(scene);
         		 }
            	})
            	.setData(me.cDataSource, {crosstabMode: true})
            	.render();
            	
            } else if (me.chartTypePicker.value == "chartData") {
               new YAHOO.widget.DataTable(me.id + "-chart", me.columnDefs, me.dataSource);
            }
         }
      });
      },
      openSaikuClick : function OlapChart_openSaikuClick() {
         if (this.saikuUrl !== null) {
            window.open(this.saikuUrl);
         }
      }

   });

})();
