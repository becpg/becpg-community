(function() {
    var Dom = YAHOO.util.Dom, Bubbling = YAHOO.Bubbling;
    var $siteURL = Alfresco.util.siteURL;

    beCPG.component.WizardMgr = function(htmlId) {
        beCPG.component.WizardMgr.superclass.constructor.call(this, "beCPG.component.WizardMgr", htmlId);
        Bubbling.on("beforeFormRuntimeInit", this.onBeforeFormRuntimeInit, this);
        return this;
    };

    var nextAllowed = true, button, firstStepTab, validationInProgress = false, isNavigatingBack = false;

    function setNextAllowed(val) {
        if (!button) button = $(".wizard-mgr").find(".actions a[href$='#next']")[0].parentElement;
        if (!firstStepTab && val) firstStepTab = $("li.first");
        nextAllowed = val;
        button.classList[val ? "remove" : "add"]("disabled");
    }

    function setReadOnlyClass(element, readOnly) {
        if (!element) return;
        element.classList[readOnly ? "add" : "remove"]("read-only");
    }

    YAHOO.extend(beCPG.component.WizardMgr, Alfresco.component.Base, {
        currentIndex: 0,
        taskAssigned: null,
        options: {
            siteId: "", nodeRef: "", destination: "", draft: false,
            allSteps: false, readOnly: false, wizardStruct: [],
            enforceTask: false, skipSecurityRules:false
        },

        onReady: function() {
            var me = this;

            if (Dom.get(this.id + '-tabview')) {
                this.widgets.tabView = new YAHOO.widget.TabView(this.id + '-tabview');
            }

            this.widgets.wizard = jQuery("#" + this.id + "-wizard").steps({
                stepsOrientation: "vertical",
                enableCancelButton: true,
                showFinishButtonAlways: this.options.draft,
                enableAllSteps: this.options.allSteps,
                enableKeyNavigation: false,
                labels: {
                    cancel: me.msg("wizard.cancel.button"),
                    current: me.msg("wizard.current.step"),
                    pagination: me.msg("wizard.pagination"),
                    finish: me.msg("wizard.finish.button"),
                    next: me.msg("wizard.next.button"),
                    previous: me.msg("wizard.previous.button"),
                    loading: me.msg("wizard.loading.msg")
                },
                onStepChanging: function(__event, currentIndex, newIndex) {

                    if (isNavigatingBack) {
                        isNavigatingBack = false;
                        return true;
                    }

                    var step = me.options.wizardStruct[currentIndex];
                    var stepReadOnly = me.options.readOnly || step.readOnly || step.valid;
                    
                    if (currentIndex > newIndex && step && (step.type === "form" || step.type === "survey")) {
                        if (!stepReadOnly) {
                            me.showStepChangeConfirmation(function() {
                                isNavigatingBack = true;
                                me.widgets.wizard.steps("previous");
                            });
                            return false;
                        }
                    }

                    if (currentIndex > newIndex) return true;
                    if (!nextAllowed || validationInProgress) return false;

                    if (!step) return true;

                    if (step.type === "form" || step.type === "survey") {
                        if (step.form) {
                            validationInProgress = true;
                            // A step shown read-only (no assigned task, validated list) has nothing to
                            // submit: validating its empty mandatory fields would block the navigation
                            var isValid = stepReadOnly ||
                                 step.form.validate(Alfresco.forms.Form.NOTIFICATION_LEVEL_CONTAINER);
                            if (isValid && !(stepReadOnly)) {
                                Dom.get(me.id + "-step-" + step.id + "-form-submit").click();
                            } else if (!isValid) {
                                var formFields = Dom.get(me.id + "-step-" + step.id + "-form-fields");
                                var invalidField = Dom.getElementsByClassName("invalid", null, formFields)[0] ||
                                                   Dom.getElementsByClassName("mandatory", null, formFields)[0];
                                if (invalidField) {
                                    invalidField.scrollIntoView({ block: "center" });
                                    setTimeout(function() {
                                        if (YAHOO.lang.isFunction(invalidField.focus)) {
                                            invalidField.focus();
                                        }
                                    }, 50);
                                }
                            }
                            validationInProgress = false;
                            return isValid;
                        }
                    }
                    return true;
                },
                onStepChanged: function(__event, currentIndex, priorIndex) {
                    setNextAllowed(false);
       
                    me.currentIndex = currentIndex;
                    me.handleStepTransition(priorIndex, currentIndex);
                },
                onFinished: function(__event, currentIndex) {
                    return me.handleFinish(currentIndex);
                },
                onCanceled: function(__event, __currentIndex) {
                    me.handleCancel();
                }
            });

            this.options.wizardStruct.forEach(function(step, i) {
                step.index = i;
                me.widgets.wizard.steps("add", {
                    title: me.msg(step.label),
                    content: "<div id='" + me.id + "-step-" + step.id + "'>" + me.msg("wizard.loading.msg") + "</div>"
                });
                if (i === 0) me.loadStep(step);
            });
        },

        handleStepTransition: function(priorIndex, currentIndex) {
            var step = this.options.wizardStruct[priorIndex];
            var nextStep = this.options.wizardStruct[currentIndex];

            if (!step || !nextStep) return;

            var forward = currentIndex > priorIndex;
            var isFormStep = step.type === "form" || step.type === "survey";
            var stepReadOnly = this.options.readOnly || step.readOnly || step.valid;

            if (isFormStep && forward && !stepReadOnly) return;

            if (forward) nextStep.nodeRef = step.nodeRef;

            if (forward && step.nextStepWebScript && (!isFormStep || stepReadOnly)) {
                this.executeWebScript(step, nextStep);
            } else {
                this.loadStep(nextStep);
            }
        },

        executeWebScript: function(step, nextStep) {
            var url = YAHOO.lang.substitute(Alfresco.constants.PROXY_URI + step.nextStepWebScript, {
                nodeRef: step.nodeRef
            });

            Alfresco.util.Ajax.jsonRequest({
                url: url, method: "GET",
                successCallback: {
                    fn: function(response) {
                        // A 200 without nodeRef (e.g. becpg/project/path when the folder is missing)
                        // keeps the step on its default nodeRef.
                        if (response.json && response.json.nodeRef) {
                            nextStep.nodeRef = response.json.nodeRef;
                        }
                        this.loadStep(nextStep);
                    },
                    scope: this
                },
                failureCallback: {
                    fn: function() {
                        this.onNextStepWebScriptFailure(nextStep);
                    },
                    scope: this
                }
            });
        },

        /**
         * The next step cannot be resolved: tell the user and go back to the previous step, which is
         * reloaded on the node already created so that the missing data can be completed. A late
         * answer, once the user has left the step, is ignored.
         *
         * @method onNextStepWebScriptFailure
         * @param nextStep {object} the step the webscript was resolving
         */
        onNextStepWebScriptFailure: function(nextStep) {
            if (this.currentIndex !== nextStep.index) return;

            Alfresco.util.PopupManager.displayPrompt({
                title: this.msg("message.failure"),
                text: this.msg("wizard.nextstep.failure")
            });
            isNavigatingBack = true;
            this.widgets.wizard.steps("previous");
        },

        handleFinish: function(currentIndex) {
            var step = this.options.wizardStruct[currentIndex];
            if (!step) return true;

            if (this.isEditableFormStep(step)) {
                return this.submitFinishStep(step);
            }

            this._navigateForward(this.options.wizardStruct[0].nodeRef);
            return true;
        },

        /**
         * A form or survey step that owns a forms runtime and is still editable: it is the only kind of
         * step that has something to submit on finish. A read-only survey still instantiates a forms
         * runtime (its FormUI is created with mode POST whatever the view mode), so the runtime alone
         * does not mean the step is editable.
         *
         * @method isEditableFormStep
         * @param step {object} wizard step
         * @return {boolean}
         */
        isEditableFormStep: function(step) {
            var stepReadOnly = this.options.readOnly || step.readOnly || step.valid;
            return (step.type === "form" || step.type === "survey") && !!step.form && !stepReadOnly;
        },

        /**
         * Validates and submits the last editable step; the navigation happens in onFormSubmit once
         * the submit has succeeded.
         *
         * @method submitFinishStep
         * @param step {object} wizard step
         * @return {boolean} false when the form is invalid
         */
        submitFinishStep: function(step) {
            validationInProgress = true;
            var isValid = step.form.validate(Alfresco.forms.Form.NOTIFICATION_LEVEL_CONTAINER);
            validationInProgress = false;
            if (!isValid) return false;

            step.finish = true;
            Dom.get(this.id + "-step-" + step.id + "-form-submit").click();
            return true;
        },

        handleCancel: function() {
            var me = this;
            this.showStepChangeConfirmation(function() {
                if (me.options.nodeRef === "" && me.options.wizardStruct[0].nodeRef) {
                    me.deleteAndNavigate();
                } else {
                    me._navigateForward();
                }
            });
        },

        showStepChangeConfirmation: function(callback) {
            var me = this;
            Alfresco.util.PopupManager.displayPrompt({
                title: me.msg("message.confirm.cancel.title"),
                text: me.msg("message.confirm.cancel.description"),
                buttons: [{
                    text: me.msg("wizard.ok.button"),
                    handler: function() {
                        this.destroy();
                        callback();
                    }
                }, {
                    text: me.msg("wizard.cancel.button"),
                    handler: function() { this.destroy(); },
                    isDefault: true
                }]
            });
        },

        deleteAndNavigate: function() {
            Alfresco.util.Ajax.request({
                method: Alfresco.util.Ajax.DELETE,
                url: Alfresco.constants.PROXY_URI + "slingshot/doclib/action/file/node/" +
                    this.options.wizardStruct[0].nodeRef.replace("://", "/"),
                successCallback: {
                    fn: this._navigateForward,
                    scope: this
                }
            });
        },

        onBeforeFormRuntimeInit: function(__layer, args) {
            var splitted = args[1].eventGroup.split("-step-");
            if (splitted.length !== 2) return;

            var stepId = splitted[1];
            var step = this.options.wizardStruct.find(function(s) {
                return s.id + "-form" === stepId;
            });

            if (step) {
                step.form = args[1].runtime;
                step.form.setAJAXSubmit(true, {
                    successCallback: { fn: this.onFormSubmit, scope: this },
                    failureCallback: { fn: this.onFormSubmitFailure, scope: this }
                });
            }
        },

        onFormSubmitFailure: function(response) {
            if (response.json && response.json.message) {
                var errorMsg = response.json.message;
                var pattern = /Failed to execute script 'workspace:\/\/SpacesStore\/[a-zA-Z-0-9-]{36}': [0-9]{8}/;
                var match = errorMsg.match(pattern);
                if (match) errorMsg = errorMsg.split(match[0])[1];

                Alfresco.util.PopupManager.displayPrompt({
                    title: this.msg("message.failure"),
                    text: errorMsg
                });
            }
        },

        onFormSubmit: function(response) {
            var nextStep = this.options.wizardStruct[this.currentIndex];
            if (!nextStep) return;

            if (nextStep.finish) {
                this._navigateForward(this.options.wizardStruct[0].nodeRef);
                return;
            }

            var step = this.options.wizardStruct[this.currentIndex - 1];
            if (step) {
                if (response.json && response.json.persistedObject) {
                    step.nodeRef = response.json.persistedObject;
                }
                if (!step.nodeRef) return;
                if (step.nextStepWebScript) {
                    this.executeWebScript(step, nextStep);
                } else {
                    nextStep.nodeRef = step.nodeRef;
                    this.loadStep(nextStep);
                }
            }
        },

        loadStep: function(step) {
            this.updateStepTitle(step);
            this.updateStepClass(step);

            if (!step.nodeRef) step.nodeRef = this.options.nodeRef;
            if (step.nodeRefStepIndex != null) {
                step.nodeRef = this.options.wizardStruct[step.nodeRefStepIndex].nodeRef;
            }

            var readOnly = this.options.readOnly || step.readOnly || step.valid;
            var me = this;

            this.checkValidation(step, readOnly, function(validated, datalists) {
                var url = me.buildStepUrl(step, readOnly, validated);
                if (url && (!step.loaded || (step.type !== "entityDataList" && step.type !== "documents"))) {
                    me.loadStepContent(step, url, readOnly, validated, datalists);
                } else {
                    setNextAllowed(step.index !== me.options.wizardStruct.length - 1);
                }
            });
        },

        updateStepTitle: function(step) {
            var titleEl = Dom.get(this.id + "-wizardTitle");
            if (!step.title) {
                titleEl.innerHTML = "";
                Dom.addClass(this.id + "-wizardTitle", "hidden");
            } else {
                titleEl.innerHTML = this.msg(step.title);
                Dom.removeClass(this.id + "-wizardTitle", "hidden");
            }
        },

        updateStepClass: function(step) {
            var className = "entity-data-lists";
            var element = Dom.get(this.id + "-wizard-p-" + step.index);
            if (step.type === "entityDataList") {
                Dom.addClass(element, className);
            } else {
                Dom.removeClass(element, className);
            }
        },

        configureDocumentReadOnlyActions: function(stepDOM) {
             stepDOM.classList.add("documents-read-only");

            var hideSelectors = [".document-upload-new-version", ".document-delete", ".document-edit-properties", 
                                 ".file-upload", ".create-content", ".onActionDelete", ".selected-items", ".onActionAddCommentClick"],
                downloadActions = YAHOO.util.Selector.query(".document-download", stepDOM),
                i,
                j,
                hiddenActions;

            for (i = 0; i < hideSelectors.length; i++) {
                hiddenActions = YAHOO.util.Selector.query(hideSelectors[i], stepDOM);
                for (j = 0; j < hiddenActions.length; j++) {
                    Dom.setStyle(hiddenActions[j], "display", "none");
                    Dom.setStyle(hiddenActions[j], "visibility", "hidden");
                }
            }

            for (i = 0; i < downloadActions.length; i++) {
                Dom.removeClass(downloadActions[i], "hidden");
                Dom.setStyle(downloadActions[i], "display", "inline-block");
                Dom.setStyle(downloadActions[i], "visibility", "visible");
            }
        },

        checkValidation: function(step, readOnly, callback) {
            if (!readOnly && step.nodeRef && step.nodeRef.length > 0) {
                // Build URL with security parameters based on wizard configuration
                var url = Alfresco.constants.PROXY_URI + "becpg/security/entitylists/check/" + step.nodeRef.replace(":/", "");
                var params = [];
                var me = this;
                
                // Add checkTaskAssignment parameter if wizard requires it
                if (this.options.enforceTask && me.taskAssigned === null) {
                    params.push("checkTaskAssignment=true");
                }
                
                // Add skipSecurityRules parameter if wizard requires it
                if (this.options.skipSecurityRules) {
                    params.push("skipSecurityRules=true");
                }
                
                // Append parameters to URL if any
                if (params.length > 0) {
                    url += "?" + params.join("&");
                }
                
                // Always call the new security check webscript
                Alfresco.util.Ajax.jsonGet({
                    url: url,
                    successCallback: {
                        fn: function(response) {
                            if (me.taskAssigned === null) {
                               me.taskAssigned = !!response.json.hasAssignedTask;
                            }
                            var datalists = response.json.datalists;
                            
                            var accessMode = response.json.accessMode;
                            if (accessMode === 1) { // READ_ACCESS
                                step.valid = true;
                                callback(true, datalists);
                                return;
                            }

                            // If enforceTask is enabled and no task assigned, make read-only
                            if (this.options.enforceTask && !me.taskAssigned) {
                                step.valid = true;
                                callback(true, datalists);
                                return;
                            }
                            
                            // Check datalists validation
                            var listName = step.type === "form" ? "View-properties" :
                                step.type === "documents" ? "View-documents" : step.listId;
                            var validated = datalists.some(function(dl) {
                                return dl.name === listName && dl.state === "Valid";
                            });
                            callback(validated, datalists);
                        },
                        scope: me
                    },
                    failureCallback: {
                        fn: function() {
                            // On error, default to read-only for safety
                            callback(true, null);
                        },
                        scope: me
                    }
                });
            } else {
                // Don't fetch for readonly steps - just call callback
                callback(readOnly, null);
            }
        },

        buildStepUrl: function(step, readOnly, validated) {
            var baseUrl = Alfresco.constants.URL_SERVICECONTEXT + "components/";
            var params = {
                nodeRef: step.nodeRef,
                title: encodeURIComponent(step.label),
                formId: step.formId || ""
            };

            switch (step.type) {
                case "form":
                    var formParams = {
                        mode: readOnly || validated ? "view" : (step.nodeRef && step.nodeRef.length > 0) ? "edit" : "create",
                        itemKind: (step.nodeRef && step.nodeRef.length > 0) ? "node" : "type",
                        itemId: (step.nodeRef && step.nodeRef.length > 0) ? step.nodeRef : step.itemId,
                        destination: this.options.destination,
                        formId: params.formId
                    };
                    
                    // Add security parameters to form URL if wizard requires them
                    var queryParams = [];
                    if (this.options.skipSecurityRules) {
                        queryParams.push("skipSecurityRules=true");
                    }
                    if (this.options.enforceTask) {
                        queryParams.push("checkTaskAssignment=true");
                    }
                    
                    var formUrl = baseUrl + "form?destination={destination}&formId={formId}&itemId={itemId}&itemKind={itemKind}&mode={mode}&submitType=json&showCancelButton=false&showSubmitButton=true";
                    if (queryParams.length > 0) {
                        formUrl += "&" + queryParams.join("&");
                    }
                    
                    return YAHOO.lang.substitute(formUrl, formParams);
                    
                case "entityDataList":
                    return YAHOO.lang.substitute(baseUrl + "entity-charact-views/simple-view?list={list}&nodeRef={nodeRef}&itemType={itemType}&title={title}&formId={formId}&readOnly={readOnly}",
                        YAHOO.lang.merge(params, {
                            list: step.listId,
                            itemType: step.itemId,
                            readOnly: String(readOnly || validated)
                        }));
                case "documents":
                    return YAHOO.lang.substitute(baseUrl + "entity-charact-views/simple-documents-view?nodeRef={nodeRef}", params);
                case "survey":
                    var surveyParams = YAHOO.lang.merge(params, {
                        list: step.listId,
                        itemType: step.itemId
                    });
                    var surveyUrl = baseUrl + "survey/survey-form?list={list}&nodeRef={nodeRef}&itemType={itemType}&title={title}";
                    if (readOnly || validated) surveyUrl += "&mode=view";
                    if (this.options.skipSecurityRules) {
                        surveyUrl += "&skipSecurityRules=true";
                    }
                    return YAHOO.lang.substitute(surveyUrl, surveyParams);
                default:
                    return null;
            }
        },

        loadStepContent: function(step, url, readOnly, validated, datalists) {
            var me = this;
            Alfresco.util.Ajax.request({
                url: url,
                dataObj: { htmlid: this.id + "-step-" + step.id },
                successCallback: {
                    fn: function(response) {
                        var stepDOM = Dom.get(me.id + "-step-" + step.id);
                        stepDOM.innerHTML = response.serverResponse.responseText;
                        
                        var stepAnchor = me.widgets.wizard.steps("getStepAnchor");

                        if(validated  && !stepAnchor.parent().hasClass("Valid")){
                             stepAnchor.parent().addClass("Valid");
                             step.valid = true;
                        }
                        
                        if (step.type === "form" && (readOnly || validated)) {
                            stepDOM.classList.add("properties-view");
                        }


                        setReadOnlyClass(stepDOM, readOnly || validated);
                        setReadOnlyClass(Dom.get(me.id + "-body"), readOnly || validated);

                        if (step.type === "documents" && (readOnly || validated)) {
                            me.configureDocumentReadOnlyActions(stepDOM);
                        }

                        step.loaded = true;
                        if (step.type === "entityDataList") {
                            me.loadDataList(step, datalists);
                        } else {
                            setNextAllowed(step.index !== me.options.wizardStruct.length - 1);
                        }
                    }
                },
                execScripts: true
            });
        },

        loadDataList: function(step, datalists) {
            var me = this;
            function processDataLists(lists) {
                var list = lists.find(function(l) { return l.name === step.listId; });
                if (list) {
                    YAHOO.Bubbling.fire("simpleView-" + me.id + "-step-" + step.id + "scopedActiveDataListChanged", {
                        list: list.name, dataList: list, entity: null
                    });
                }
                setNextAllowed(step.index !== me.options.wizardStruct.length - 1);
            }

            if (datalists) {
                processDataLists(datalists);
            } else if (step.nodeRef && step.nodeRef.length > 0) {
                Alfresco.util.Ajax.jsonGet({
                    url: Alfresco.constants.PROXY_URI + "becpg/entitylists/node/" + step.nodeRef.replace(":/", ""),
                    successCallback: {
                        fn: function(response) { processDataLists(response.json.datalists); }
                    }
                });
            } else {
                // No datalists and no nodeRef - still need to enable next button
                setNextAllowed(step.index !== me.options.wizardStruct.length - 1);
            }
        },

        _navigateForward: function(nodeRef) {
            if (YAHOO.lang.isObject(nodeRef)) {
                window.location.href = $siteURL("entity-data-lists?list=View-properties&nodeRef=" + nodeRef.toString());
            } else if (document.referrer) {
                if (document.referrer.match(/documentlibrary([?]|$)/) || document.referrer.match(/repository([?]|$)/)) {
                    history.go(-1);
                } else {
                    document.location.href = document.referrer;
                }
            } else if (this.options.siteId) {
                window.location.href = $siteURL("documentlibrary");
            } else {
                window.location.href = Alfresco.constants.PORTLET ? $siteURL("repository") : Alfresco.constants.URL_CONTEXT;
            }
        }
    });
})();