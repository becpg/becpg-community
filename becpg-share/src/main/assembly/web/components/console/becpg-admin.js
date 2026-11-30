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
 * AdminConsole tool component.
 * 
 * @namespace Extras
 * @class beCPG.component.AdminConsole
 */
(function() {

	var Dom = YAHOO.util.Dom;

	/**
	 * beCPGAdminConsole constructor.
	 * 
	 * @param {String}
	 *            htmlId The HTML id of the parent element
	 * @return {Extras.ConsoleCreateUsers} The new ConsoleCreateUsers instance
	 * @constructor
	 */
	beCPG.component.AdminConsole = function(htmlId) {

		beCPG.component.AdminConsole.superclass.constructor.call(this, "beCPG.component.AdminConsole", htmlId, [
			"button", "menu", "container", "json", "paginator"]);

		return this;
	};

	YAHOO
		.extend(beCPG.component.AdminConsole, Alfresco.component.Base,
			{
				/**
				 * Object container for initialization options
				 * 
				 * @property options
				 * @type object
				 */
				options: {},

				/**
				 * Fired by YUI when parent element is available for scripting. Component initialisation, including
				 * instantiation of YUI widgets and event listener binding.
				 * 
				 * @method onReady
				 */
				onReady: function AdminConsole_onReady() {


					this.widgets.initRepoButton = Alfresco.util.createYUIButton(this, "init-repo-button",
						this.onInitRepoClick);
					this.widgets.emptyCacheButton = Alfresco.util.createYUIButton(this, "empty-cache-button",
						this.onEmptyCacheClick);

					this.widgets.showUsersButton = Alfresco.util.createYUIButton(this, "show-users-button",
						this.onShowUsersClick);

					this.widgets.showBatchesButton = Alfresco.util.createYUIButton(this, "show-batches-button",
						this.onShowBatchesClick);

					this.bindKpiLink("connected-users-kpi", this.onShowUsersClick);
					this.bindKpiLink("batch-counts-kpi", this.onShowBatchesClick);

					YAHOO.util.Event.addListener(document, "keydown", this.onDocumentKeyDown, this, true);
				},

				/**
				 * Opens a modal detail panel that closes with its cross, the Escape key or a click on the veil.
				 *
				 * @method openDetailPanel
				 * @param {HTMLElement} panelDiv panel markup
				 * @param {object} config YUI panel configuration
				 * @return {YAHOO.widget.Panel} the shown panel
				 */
				openDetailPanel: function AdminConsole_openDetailPanel(panelDiv, config) {
					var panel = Alfresco.util.createYUIPanel(panelDiv, config);
					Dom.addClass(panel.element, "becpg-panel");
					panel.show();
					if (panel.mask) {
						YAHOO.util.Event.addListener(panel.mask, "click", function() {
							panel.hide();
						});
					}
					return panel;
				},

				/**
				 * Closes the topmost open detail panel when Escape is pressed.
				 *
				 * @method onDocumentKeyDown
				 * @param {object} e DomEvent
				 */
				onDocumentKeyDown: function AdminConsole_onDocumentKeyDown(e) {
					if (e.keyCode !== YAHOO.util.KeyListener.KEY.ESCAPE) {
						return;
					}
					var panels = [this.widgets.errorsPanel, this.widgets.panel];
					for (var i = 0; i < panels.length; i++) {
						if (panels[i] && panels[i].cfg && panels[i].cfg.getProperty("visible")) {
							panels[i].hide();
							return;
						}
					}
				},

				/**
				 * Opens a detail panel when its indicator is clicked.
				 *
				 * @method bindKpiLink
				 * @param {string} kpiId id suffix of the indicator link
				 * @param {function} handler panel opener
				 */
				bindKpiLink: function AdminConsole_bindKpiLink(kpiId, handler) {
					YAHOO.util.Event.addListener(this.id + "-" + kpiId, "click", function(e) {
						YAHOO.util.Event.preventDefault(e);
						handler.call(this, e);
					}, this, true);
				},


				/**
				 * Initialize repository click event handler
				 * 
				 * @method onInitRepoClick
				 * @param e
				 *            {object} DomEvent
				 * @param args
				 *            {array} Event parameters (depends on event type)
				 */
				onInitRepoClick: function AdminConsole_onInitRepoClick(e, args) {
					// Disable the button temporarily
					this.widgets.initRepoButton.set("disabled", true);

					Alfresco.util.Ajax.request({
						url: Alfresco.constants.URL_SERVICECONTEXT + "modules/init-repo",
						method: Alfresco.util.Ajax.GET,
						responseContentType: Alfresco.util.Ajax.JSON,
						successCallback: {
							fn: this.onInitRepoSuccess,
							scope: this
						},
						failureCallback: {
							fn: this.onInitRepoFailure,
							scope: this
						}
					});
				},

				/**
				 * Init repo success handler
				 * 
				 * @method onInitRepoSuccess
				 * @param response
				 *            {object} Server response
				 */
				onInitRepoSuccess: function AdminConsole_onInitRepoSuccess(response) {
					Alfresco.util.PopupManager.displayMessage({
						text: this.msg("message.init-repo.success")
					});
					this.widgets.initRepoButton.set("disabled", false);
				},

				/**
				 * Init repo failure handler
				 * 
				 * @method onInitRepoFailure
				 * @param response
				 *            {object} Server response
				 */
				onInitRepoFailure: function AdminConsole_onInitRepoFailure(response) {
					if (response.json.message !== null) {
						Alfresco.util.PopupManager.displayPrompt({
							text: response.json.message
						});
					} else {
						Alfresco.util.PopupManager.displayMessage({
							text: this.msg("message.init-repo.failure")
						});
					}
					this.widgets.initRepoButton.set("disabled", false);
				},

				/**
				 * Empty cache click event handler
				 * 
				 * @method onEmptyCacheClick
				 * @param e
				 *            {object} DomEvent
				 * @param args
				 *            {array} Event parameters (depends on event type)
				 */
				onEmptyCacheClick: function AdminConsole_onEmptyCacheClick(e, args) {
					// Disable the button temporarily
					this.widgets.emptyCacheButton.set("disabled", true);

					Alfresco.util.Ajax.request({
						url: Alfresco.constants.PROXY_URI + "/becpg/admin/repository/reload-cache",
						method: Alfresco.util.Ajax.GET,
						responseContentType: Alfresco.util.Ajax.JSON,
						successCallback: {
							fn: this.emptyCacheSuccess,
							scope: this
						},
						failureCallback: {
							fn: this.emptyCacheFailure,
							scope: this
						}
					});
				},

				/**
				 * emptyCache success handler
				 * 
				 * @method emptyCacheRepoSuccess
				 * @param response
				 *            {object} Server response
				 */
				emptyCacheSuccess: function AdminConsole_emptyCacheRepoSuccess(response) {
					Alfresco.util.PopupManager.displayMessage({
						text: this.msg("message.empty-cache.success")
					});
					this.widgets.emptyCacheButton.set("disabled", false);
				},

				/**
				 * emptyCache failure handler
				 * 
				 * @method emptyCacheFailure
				 * @param response
				 *            {object} Server response
				 */
				emptyCacheFailure: function AdminConsole_emptyCacheFailure(response) {
					if (response.json.message !== null) {
						Alfresco.util.PopupManager.displayPrompt({
							text: response.json.message
						});
					} else {
						Alfresco.util.PopupManager.displayMessage({
							text: this.msg("message.empty-cache.failure")
						});
					}
					this.widgets.emptyCacheButton.set("disabled", false);
				},

				onShowUsersClick: function AdminConsole_onShowUsersClick(e, args) {

					Alfresco.util.Ajax.request({
						url: Alfresco.constants.PROXY_URI + "/becpg/admin/repository/show-users",
						method: Alfresco.util.Ajax.GET,
						responseContentType: Alfresco.util.Ajax.JSON,
						successCallback: {
							fn: function(response) {
								if (response.json) {
									var containerDiv = document.createElement("div");
									var panelTitle = this.msg("kpi.connectedUsers");

									var ret = '<div id="' + this.id + '-show-users-panel" class="connected-users-panel">' +
									          '<div class="bd">' +
									          '<div class="connected-users-title">' + Alfresco.util.encodeHTML(panelTitle) + '</div>' +
									          '<div class="connected-users-table-wrapper">' +
									          '<table class="users-table">';

									var usersList = (response.json && response.json.users) ? response.json.users : [];

									for (var j = 0; j < usersList.length; j++) {
										var user = usersList[j];
										var licenseGroup = user.licenseGroup || "nolicense";
										var isNoLicense = licenseGroup === "nolicense";
										var nameClass = isNoLicense ? "no-license-user" : "theme-color-1";
										var licenseLabel = this.msg("becpg.group." + licenseGroup);

										ret += '<tr>';
										ret += '<td class="user-cell">';
										ret += '<div class="user-info">';
										ret += '<span class="avatar" title="' + Alfresco.util.encodeHTML(user.fullName) + '">';
										ret += Alfresco.Share.userAvatar(user.username, 32);
										ret += '</span><span class="username"><a class="' + nameClass + '" tabindex="0" href="/share/page/user/' + encodeURIComponent(user.username) + '/profile">' + Alfresco.util.encodeHTML(user.fullName) + '</a></span>';
										ret += '</div>';
										ret += '</td>';
										ret += '<td class="user-license">';
										ret += '<span class="license-badge license-' + licenseGroup + '">' + Alfresco.util.encodeHTML(licenseLabel) + '</span>';
										ret += '</td>';
										ret += '</tr>';
									}

									ret += '</table></div></div></div>';

									containerDiv.innerHTML = ret;

									var panelDiv = Dom.getFirstChild(containerDiv);
									this.widgets.panel = this.openDetailPanel(panelDiv, { draggable: false, width: "55em" });

								}
							},
							scope: this
						}
					});
				},
				
				onShowBatchesClick: function AdminConsole_onShowBatchesClick(e, args) {
				    var self = this;

				    // Create the panel structure
				    var panelDiv = this.createBatchPanelHTML();

				    // Initialize YUI Panel
				    this.widgets.panel = this.openDetailPanel(panelDiv, {
				        draggable: false,
				        fixedcenter: true,
				        width: "55em"
				    });
				    this.widgets.panel.center();

				    // Get references to list containers
				    var ulCurrent = panelDiv.querySelector(".batches-current");
				    var ulQueue = panelDiv.querySelector(".batches-queue");
				    var ulErrors = panelDiv.querySelector(".batches-errors");

				    ulCurrent.innerHTML = '<li class="batch-empty">' + this.msg("label.task.loading") + '</li>';
				    ulQueue.innerHTML = '<li class="batch-empty">' + this.msg("label.task.loading") + '</li>';
				    ulErrors.innerHTML = '<li class="batch-empty">' + this.msg("label.task.loading") + '</li>';

				    // Start polling for updates
				    var intervalId = setInterval(function() {
				        self.updateBatchPanel(ulCurrent, ulQueue, ulErrors, false);
				    }, 500);

				    // Initial update
				    this.updateBatchPanel(ulCurrent, ulQueue, ulErrors, true);

				    // Clean up interval on panel close
				    this.widgets.panel.subscribe("hide", function() {
				        clearInterval(intervalId);
				    });
				},

				createBatchPanelHTML: function() {
				    var containerDiv = document.createElement("div");
				    var panelTitle = this.msg("kpi.batchCounts");
				    var ret = '<div id="' + this.id + '-show-batches-panel" class="batch-management-panel">' +
				              '<div class="bd">' +
				              '<div class="batch-panel-title">' + Alfresco.util.encodeHTML(panelTitle) + '</div>' +
				              '<div class="batch-section">' +
				                '<div class="batch-header">' +
				                  '<span class="batch-header-title">' + this.msg("label.task.current") + '</span>' +
				                '</div>' +
				                '<div class="batch-list-wrapper">' +
				                  '<ul class="batches batches-current"></ul>' +
				                '</div>' +
				              '</div>' +
				              '<div class="batch-section">' +
				                '<div class="batch-header">' +
				                  '<span class="batch-header-title">' + this.msg("label.task.pending") + '</span>' +
				                '</div>' +
				                '<div class="batch-list-wrapper">' +
				                  '<ul class="batches batches-queue"></ul>' +
				                '</div>' +
				              '</div>' +
				              '<div class="batch-section">' +
				                '<div class="batch-header">' +
				                  '<span class="batch-header-title">' + this.msg("label.task.errors") + '</span>' +
				                '</div>' +
				                '<div class="batch-list-wrapper">' +
				                  '<ul class="batches batches-errors"></ul>' +
				                '</div>' +
				              '</div>' +
				              '</div></div>';
				    containerDiv.innerHTML = ret;
				    return Dom.getFirstChild(containerDiv);
				},

				updateBatchPanel: function(ulCurrent, ulQueue, ulErrors, isInitial) {
				    var self = this;
				    
				    Alfresco.util.Ajax.request({
				        url: Alfresco.constants.PROXY_URI + "/becpg/batch/queue",
				        method: Alfresco.util.Ajax.GET,
				        responseContentType: Alfresco.util.Ajax.JSON,
				        successCallback: {
				            fn: function(response) {
				                if (response.json) {
				                    self.updateCurrentBatch(ulCurrent, response.json.last);
				                    self.updateQueueBatches(ulQueue, response.json.queue);
				                    self.updateErrorBatches(ulErrors, response.json.errors);
				                    if (isInitial && self.widgets.panel) {
				                        self.widgets.panel.center();
				                    }
				                }
				            }
				        },
				        scope: this
				    });
				},

				updateCurrentBatch: function(ulCurrent, lastBatch) {
				    var self = this;
				    
				    if (!lastBatch) {
				        ulCurrent.innerHTML = '<li class="batch-empty">' + this.msg("label.task.no-active") + '</li>';
				        return;
				    }

				    var batch = JSON.parse(lastBatch);
				    var batchDescId = this.formatBatchDescription(batch);
				    var percent = batch.percentCompleted;

				    if (percent === 100) {
				        ulCurrent.innerHTML = '<li class="batch-empty">' + this.msg("label.task.no-active") + '</li>';
				        return;
				    }

				    // Update existing or create new
				    if (ulCurrent.querySelector('.batch-item')) {
				        this.updateBatchItem(ulCurrent.querySelector('.batch-item'), batch, batchDescId, percent);
				    } else {
				        ulCurrent.innerHTML = '';
				        var batchItem = this.createBatchItem(batch, batchDescId, percent, true);
				        ulCurrent.appendChild(batchItem);
				    }
				},

				updateQueueBatches: function(ulQueue, queue) {
				    if (!queue || queue.length === 0) {
				        ulQueue.innerHTML = '<li class="batch-empty">' + this.msg("label.task.no-pending") + '</li>';
				        return;
				    }

				    ulQueue.innerHTML = '';

				    for (var i = 0; i < queue.length; i++) {
				        var batch = JSON.parse(queue[i]);
				        var batchDescId = this.formatBatchDescription(batch);
				        var percent = batch.percentCompleted;

				        var batchItem = this.createBatchItem(batch, batchDescId, percent, false);
				        ulQueue.appendChild(batchItem);
				    }
				},

				updateErrorBatches: function(ulErrors, errors) {
				    if (!errors) {
				        ulErrors.innerHTML = '<li class="batch-empty">' + this.msg("label.task.no-errors") + '</li>';
				        return;
				    }

				    var errorBatches = JSON.parse(errors);
				    
				    if (!errorBatches || errorBatches.length === 0) {
				        ulErrors.innerHTML = '<li class="batch-empty">' + this.msg("label.task.no-errors") + '</li>';
				        return;
				    }

				    ulErrors.innerHTML = '';

				    for (var i = 0; i < errorBatches.length; i++) {
				        var errorBatch = errorBatches[i];
				        var errorItem = this.createErrorBatchItem(errorBatch);
				        ulErrors.appendChild(errorItem);
				    }
				},

				formatBatchDescription: function(batch) {
				    var desc = batch.batchDescId;
				    
				    if (batch.stepCount) {
				        desc += " (" + batch.stepCount + "/" + batch.stepsMax + ")";
				    }
				    
				    if (batch.currentItem && batch.totalItems) {
				        desc += " - " + batch.currentItem + " / " + batch.totalItems;
				    }
				    
				    return desc;
				},

				createBatchItem: function(batch, description, percent, isCurrent) {
				    var self = this;
				    var li = document.createElement("li");
				    li.className = "batch-item" + (isCurrent ? " batch-item-current" : "");
				    li.id = "batch-" + batch.batchId;

				    var html = '<div class="batch-item-header">' +
				                 '<div class="batch-item-info">' +
				                   '<span class="batch-title">' + Alfresco.util.encodeHTML(description) + '</span>' +
				                 '</div>' +
				                 '<div class="batch-item-actions">' +
				                   '<a href="#" class="batch-cancel-link" title="' + this.msg("label.task.cancel") + '"><span class="removeIcon"></span></a>' +
				                 '</div>' +
				               '</div>';

				    if (percent !== undefined && percent !== null && isCurrent) {
				        html += '<div class="batch-progress-container">' +
				                    '<div class="batch-progress-bar">' +
				                        '<div class="batch-progress-fill" style="width: ' + percent + '%;"></div>' +
				                    '</div>' +
				                    '<span class="batch-progress-text">' + percent + '%</span>' +
				                '</div>';
				    }

				    li.innerHTML = html;

				    var cancelLink = li.querySelector('.batch-cancel-link');
				    cancelLink.onclick = function(e) {
				        YAHOO.util.Event.preventDefault(e);
				        self.handleBatchAction(batch.batchId, isCurrent, cancelLink);
				    };

				    if (percent === 100 || batch.cancelled) {
				        cancelLink.style.display = 'none';
				    }

				    return li;
				},

				createErrorBatchItem: function(errorBatch) {
				    var self = this;
				    var li = document.createElement("li");
				    li.className = "batch-item batch-error-item";
				    li.id = "error-batch-" + errorBatch.batchId;

				    var title = errorBatch.batchDesc || errorBatch.batchId;

				    var html = '<div class="batch-item-header">' +
				                 '<div class="batch-item-info">' +
				                   '<span class="batch-title">' + Alfresco.util.encodeHTML(title) + '</span>' +
				                   '<span class="batch-error-count-badge" title="' + this.msg("label.task.batchErrors.total", errorBatch.numberOfNodes) + '">' + errorBatch.numberOfNodes + '</span>' +
				                 '</div>' +
				               '</div>';

				    li.innerHTML = html;

				    li.onclick = function(e) {
				        YAHOO.util.Event.preventDefault(e);
				        self.handleViewErrorsBatch(errorBatch.batchId, title, li);
				    };

				    return li;
				},

				updateBatchItem: function(batchItem, batch, description, percent) {
				    var title = batchItem.querySelector('.batch-title');
				    if (title) {
				        title.innerText = description;
				    }

				    var progressFill = batchItem.querySelector('.batch-progress-fill');
				    var progressText = batchItem.querySelector('.batch-progress-text');
				    
				    if (progressFill && progressText) {
				        progressFill.style.width = percent + "%";
				        progressText.innerText = percent + "%";
				    }

				    var cancelLink = batchItem.querySelector('.batch-cancel-link');
				    if (cancelLink && (percent === 100 || batch.cancelled)) {
				        cancelLink.style.display = 'none';
				    }
				},

				handleBatchAction: function(batchId, isCurrent, button) {
				    var self = this;
				    var action = isCurrent ? 'cancel' : 'remove';

				    Alfresco.util.Ajax.request({
				        url: Alfresco.constants.PROXY_URI + "/becpg/batch/" + action + "/" + encodeURIComponent(batchId),
				        method: Alfresco.util.Ajax.GET,
				        responseContentType: Alfresco.util.Ajax.JSON,
				        successCallback: {
				            fn: function() {
				                var batchItem = Dom.get("batch-" + batchId);
				                if (batchItem) {
				                    batchItem.parentNode.removeChild(batchItem);
				                }
				            }
				        },
				        failureCallback: {
				            fn: function() {
				                Alfresco.util.PopupManager.displayMessage({
				                    text: self.msg("message.cancel.failure")
				                });
				            }
				        }
				    });
				},

				handleRetryBatch: function(batchId, button) {
				    var self = this;
				    
				    Alfresco.util.Ajax.request({
				        url: Alfresco.constants.PROXY_URI + "/becpg/batch/retry/" + encodeURIComponent(batchId),
				        method: Alfresco.util.Ajax.POST,
				        responseContentType: Alfresco.util.Ajax.JSON,
				        failureCallback: {
				            fn: function(response) {
				                Alfresco.util.PopupManager.displayMessage({
				                    text: self.msg("message.retry.failure")
				                });
				            }
				        }
				    });
				},
				
				handleRetryBatchEntry: function(batchId, nodeRef, buttonElement, onComplete) {
				    var self = this;

				    Alfresco.util.Ajax.request({
				        url: Alfresco.constants.PROXY_URI + "/becpg/batch/retry/" + encodeURIComponent(batchId) + "?nodeRef=" + encodeURIComponent(nodeRef),
				        method: Alfresco.util.Ajax.POST,
				        responseContentType: Alfresco.util.Ajax.JSON,
				        successCallback: {
				            fn: function() {
				                if (typeof onComplete === "function") {
				                    onComplete();
				                }
				            }
				        },
				        failureCallback: {
				            fn: function() {
				                if (buttonElement) {
				                    buttonElement.disabled = false;
				                }
				                Alfresco.util.PopupManager.displayMessage({
				                    text: self.msg("message.retry.failure")
				                });
				            }
				        }
				    });
				},

				renderBatchErrorRows: function(entities) {
				    var ret = '';
				    for (var i = 0; i < entities.length; i++) {
				        var item = entities[i];
				        var entityUrl = (window.beCPG && beCPG.util && beCPG.util.entityURL) ?
				            beCPG.util.entityURL(item.siteId, item.nodeRef, item.type) :
				            Alfresco.constants.URL_PAGECONTEXT + "entity-data-lists?nodeRef=" + encodeURIComponent(item.nodeRef);

				        var iconName = Alfresco.util.getFileIcon(item.name || "", item.type, 16);
				        var iconSrc = Alfresco.constants.URL_RESCONTEXT + "components/images/filetypes/" + iconName;

				        ret += '<tr data-noderef="' + Alfresco.util.encodeHTML(item.nodeRef) + '">';
				        ret += '<td class="col-entity">';
				        ret += '<div class="entity-cell-info">';
				        ret += '<img class="entity-icon" src="' + iconSrc + '" width="16" height="16" alt="" />';
				        ret += '<span class="entity-name"><a class="theme-color-1" href="' + Alfresco.util.encodeHTML(entityUrl) + '" target="_blank">' + Alfresco.util.encodeHTML(item.name || item.nodeRef) + '</a></span>';
				        if (item.code) {
				            ret += '<span class="entity-code">(' + Alfresco.util.encodeHTML(item.code) + ')</span>';
				        }
				        ret += '</div>';
				        ret += '</td>';

				        ret += '<td class="col-error">';
				        if (item.error) {
				            ret += '<div class="batch-error-message" title="' + Alfresco.util.encodeHTML(item.error) + '">' + Alfresco.util.encodeHTML(item.error) + '</div>';
				        } else {
				            ret += '<span class="batch-error-none">-</span>';
				        }
				        ret += '</td>';

				        ret += '<td class="col-action">';
				        ret += '<button type="button" class="batch-entity-retry-btn" title="' + this.msg("label.task.batchErrors.retrySingle") + '"><span class="retryIcon"></span></button>';
				        ret += '</td>';
				        ret += '</tr>';
				    }
				    return ret;
				},

				loadBatchErrorsPage: function(batchId, pageIndex, pageSize, panelDiv) {
				    var self = this;
				    var offset = pageIndex * pageSize;
				    var tableWrapper = panelDiv.querySelector('.batch-errors-table-wrapper');
				    var countElement = panelDiv.querySelector('.batch-errors-count');
				    var paginatorContainer = panelDiv.querySelector('.paginator');
				    var paginatorId = paginatorContainer ? paginatorContainer.id : (self.id + "-batch-errors-paginator");

				    Alfresco.util.Ajax.request({
				        url: Alfresco.constants.PROXY_URI + "/becpg/batch/errors/" + encodeURIComponent(batchId) + "?offset=" + offset + "&limit=" + pageSize,
				        method: Alfresco.util.Ajax.GET,
				        responseContentType: Alfresco.util.Ajax.JSON,
				        successCallback: {
				            fn: function(response) {
				                if (response.json) {
				                    var data = response.json;
				                    var entities = data.entities || [];
				                    var totalCount = data.total !== undefined ? data.total : entities.length;

				                    if (totalCount === 0 || entities.length === 0) {
				                        if (pageIndex > 0 && totalCount > 0) {
				                            self.loadBatchErrorsPage(batchId, pageIndex - 1, pageSize, panelDiv);
				                            return;
				                        }
				                        tableWrapper.innerHTML = '<div class="batch-empty">' + self.msg("label.task.batchErrors.no-errors") + '</div>';
				                        if (countElement) {
				                            Dom.setStyle(countElement, "display", "none");
				                        }
				                        if (paginatorContainer) {
				                            Dom.setStyle(paginatorContainer, "display", "none");
				                        }
				                        return;
				                    }

				                    var tableHtml = '<table class="batch-errors-table">' +
				                                   '<thead>' +
				                                   '<tr>' +
				                                   '<th class="col-entity">' + self.msg("label.task.batchErrors.entity") + '</th>' +
				                                   '<th class="col-error">' + self.msg("label.task.batchErrors.error") + '</th>' +
				                                   '<th class="col-action">' + self.msg("label.task.batchErrors.action") + '</th>' +
				                                   '</tr>' +
				                                   '</thead>' +
				                                   '<tbody>' +
				                                   self.renderBatchErrorRows(entities) +
				                                   '</tbody></table>';
				                    tableWrapper.innerHTML = tableHtml;

				                    var totalPages = Math.ceil(totalCount / pageSize);
				                    if (totalPages <= 1) {
				                        if (paginatorContainer) {
				                            Dom.setStyle(paginatorContainer, "display", "none");
				                        }
				                        if (countElement) {
				                            Dom.setStyle(countElement, "display", "block");
				                            countElement.innerText = self.msg("label.task.batchErrors.total", totalCount);
				                        }
				                    } else {
				                        if (countElement) {
				                            Dom.setStyle(countElement, "display", "none");
				                        }
				                        if (paginatorContainer) {
				                            Dom.setStyle(paginatorContainer, "display", "block");
				                        }
				                        if (!self.widgets.errorsPaginator && typeof YAHOO.widget.Paginator !== "undefined") {
				                            self.widgets.errorsPaginator = new YAHOO.widget.Paginator({
				                                containers: [paginatorId],
				                                rowsPerPage: pageSize,
				                                pageLinks: 5,
				                                template: "{CurrentPageReport} {PreviousPageLink} {PageLinks} {NextPageLink}",
				                                pageReportTemplate: self.msg("pagination.template.page-report"),
				                                previousPageLinkLabel: self.msg("pagination.previousPageLinkLabel"),
				                                nextPageLinkLabel: self.msg("pagination.nextPageLinkLabel"),
				                                previousPageTitle: self.msg("pagination.previousPageTitle"),
				                                nextPageTitle: self.msg("pagination.nextPageTitle"),
				                                firstPageTitle: self.msg("pagination.firstPageTitle"),
				                                lastPageTitle: self.msg("pagination.lastPageTitle"),
				                                pageLinkTitle: self.msg("pagination.pageLinkTitle")
				                            });
				                            self.widgets.errorsPaginator.subscribe("changeRequest", function(state) {
				                                self.loadBatchErrorsPage(batchId, state.page - 1, pageSize, panelDiv);
				                            });
				                        }
				                        if (self.widgets.errorsPaginator) {
				                            self.widgets.errorsPaginator.set('totalRecords', totalCount);
				                            self.widgets.errorsPaginator.setPage(pageIndex + 1, true);
				                            self.widgets.errorsPaginator.render();
				                        }
				                    }

				                    if (pageIndex === 0 && self.widgets.errorsPanel) {
				                        self.widgets.errorsPanel.center();
				                    }

				                    var retryRowBtns = tableWrapper.querySelectorAll('.batch-entity-retry-btn');
				                    for (var r = 0; r < retryRowBtns.length; r++) {
				                        (function(btn) {
				                            btn.onclick = function(e) {
				                                YAHOO.util.Event.preventDefault(e);
				                                var tr = Dom.getAncestorByTagName(btn, "tr");
				                                var nodeRef = tr.getAttribute('data-noderef');
				                                btn.disabled = true;
				                                self.handleRetryBatchEntry(batchId, nodeRef, btn, function() {
				                                    self.loadBatchErrorsPage(batchId, pageIndex, pageSize, panelDiv);
				                                });
				                            };
				                        })(retryRowBtns[r]);
				                    }
				                }
				            }
				        },
				        failureCallback: {
				            fn: function() {
				                tableWrapper.innerHTML = '<div class="batch-empty">' + self.msg("label.task.batchErrors.no-errors") + '</div>';
				            }
				        },
				        scope: this
				    });
				},

				handleViewErrorsBatch: function(batchId, batchDesc, button) {
				    var self = this;
				    var pageSize = 20;
				    var titleDesc = batchDesc || batchId;
				    var panelTitle = self.msg("label.task.batchErrors.title", titleDesc);

				    var paginatorId = self.id + "-batch-errors-paginator";
				    var containerDiv = document.createElement("div");
				    var ret = '<div id="' + self.id + '-batch-errors-panel" class="batch-errors-panel">' +
				              '<div class="bd">' +
				              '<div class="batch-errors-title">' + Alfresco.util.encodeHTML(panelTitle) + '</div>' +
				              '<div class="batch-errors-table-wrapper">' +
				                '<div class="batch-empty">' + self.msg("label.task.loading") + '</div>' +
				              '</div>' +
				              '<div class="batch-errors-footer">' +
				                '<div class="batch-errors-count"></div>' +
				                '<div id="' + paginatorId + '" class="paginator yui-pg-container" style="display: none;"></div>' +
				                '<div class="batch-errors-actions">' +
				                  '<button type="button" class="batch-errors-retry-all-btn">' + self.msg("label.task.batchErrors.retryAll") + '</button>' +
				                '</div>' +
				              '</div>' +
				              '</div></div>';

				    containerDiv.innerHTML = ret;
				    var panelDiv = Dom.getFirstChild(containerDiv);

				    if (self.widgets.errorsPaginator) {
				        self.widgets.errorsPaginator.destroy();
				        self.widgets.errorsPaginator = null;
				    }

				    if (self.widgets.errorsPanel) {
				        self.widgets.errorsPanel.destroy();
				    }

				    self.widgets.errorsPanel = self.openDetailPanel(panelDiv, {
				        draggable: false,
				        fixedcenter: true,
				        width: "60em"
				    });
				    self.widgets.errorsPanel.center();

				    var retryAllBtn = panelDiv.querySelector('.batch-errors-retry-all-btn');
				    if (retryAllBtn) {
				        retryAllBtn.onclick = function(e) {
				            YAHOO.util.Event.preventDefault(e);
				            self.handleRetryBatch(batchId, retryAllBtn);
				            self.widgets.errorsPanel.hide();
				        };
				    }

				    self.loadBatchErrorsPage(batchId, 0, pageSize, panelDiv);
				}
			});
})();
