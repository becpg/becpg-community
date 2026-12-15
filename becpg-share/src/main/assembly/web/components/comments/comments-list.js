/**
 * Copyright (C) 2005-2014 Alfresco Software Limited.
 *
 * This file is part of Alfresco
 *
 * Alfresco is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Alfresco is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with Alfresco. If not, see <http://www.gnu.org/licenses/>.
 */

/**
 * CommentsList component.
 * 
 * Displays a list of comments and a editor for creating new ones.
 * 
 * @namespace Alfresco
 * @class Alfresco.CommentsList
 */
(function()
{
   /**
    * YUI Library aliases
    */
   var Dom = YAHOO.util.Dom,
      Selector = YAHOO.util.Selector;

   /**
    * Alfresco Slingshot aliases
    */
   var $html = Alfresco.util.encodeHTML,
      $userProfileLink = Alfresco.util.userProfileLink,
      $userAvatar = Alfresco.Share.userAvatar;

   /**
    * CommentsList constructor.
    * 
    * @param {String} htmlId The HTML id of the parent element
    * @return {Alfresco.CommentsList} The new Comment instance
    * @constructor
    */
   Alfresco.CommentsList = function Alfresco_CommentsList(htmlId)
   {
      Alfresco.CommentsList.superclass.constructor.call(this, "Alfresco.CommentsList", htmlId, ["datasource", "datatable", "paginator", "history", "animation"]);

      YAHOO.Bubbling.on("editorInitialized", this.onEditorInitialized, this);
      YAHOO.Bubbling.on("commentNode", this.onCommentNode, this);
      YAHOO.Bubbling.on("versionReverted", function(){ this.widgets.alfrescoDataTable.reloadDataTable(); }, this);
      YAHOO.Bubbling.on("metadataRefresh", function(){ this.widgets.alfrescoDataTable.reloadDataTable(); }, this);
     
      this.busy = false;
      this.hashChecked = false;
      return this;
   };
   
   YAHOO.extend(Alfresco.CommentsList, Alfresco.component.Base,
   {
      /**
       * Object container for initialization options
       *
       * @property options
       * @type object
       */
      options:
      {
         /**
          * Reference to the node to list and add comments for
          *
          * @property nodeRef
          * @type string
          */
         nodeRef: null,

         /**
          * Current siteId.
          * 
          * @property siteId
          * @type string
          */
         siteId: null,
         
         /**
          * The activity parameters if any
          *
          * @property activity
          * @type object
          */
         activity: null,
		 
		 externalUser: null,

         /**
          * Config parameters to pass into the editor.
          *
          * @property editorConfig
          * @type Object
          */
         editorConfig: {}
      },

      /**
       * Tells whether an action is currently ongoing.
       * 
       * @property busy
       * @type boolean
       * @see _setBusy/_releaseBusy
       */
      busy: null,

      /**
       * Flag indicating location.hash has been checked
       *
       * @property hashChecked
       * @type boolean
       */
      hashChecked: null,

      /**
       * Fired by YUI when parent element is available for scripting.
       * Component initialisation, including instantiation of YUI widgets and event listener binding.
       *
       * @method onReady
       */
      onReady: function CommentList_onReady()
      {
         var editFormWrapper = document.createElement("div");
         Dom.addClass(editFormWrapper, "comments-list");
         Dom.addClass(editFormWrapper, "hidden");
         Dom.get(this.id + "-body").appendChild(editFormWrapper);
         this.widgets.editFormWrapper = editFormWrapper;
         
         YAHOO.util.Event.addListener(window, "resize", function ()
         {
            if (this.currentEditedRowId)
            {
               this.synchronizeElements(this.widgets.editFormWrapper, this.currentEditedRowId + "-form-container");
            }
            this.resizeCommentDetails();
         }, this, true);
         
         this.setupCommentList();
         this.setupAddCommentForm();
      },
      
      /**
       * Resize Event handler to resize the comment area dynamically
       * See MNT-9780 - to handle long comments without breaks in words.
       */
      resizeCommentDetails: function CommentsList_resizeCommentDetails()
      {
         var width = Dom.get(this.id + "-body").offsetWidth,
             comments = YAHOO.util.Selector.query('div.comment-details', this.id + "-body");

         //MNT-10596 fix. Get Comments Container left and right paddings
         if (comments.length != 0)
         {
            var containerLeftPadding = window.getComputedStyle(comments[0], null).getPropertyValue('padding-left').replace("px",""),
                containerRightPadding = window.getComputedStyle(comments[0], null).getPropertyValue('padding-right').replace("px","");

            // normalize the comments width
            width = width - containerLeftPadding - containerRightPadding;
         }
         for (var i=0; i<comments.length; i++)
         {
            comments[i].style.width = width + "px";
         }
      },

      /**
       * Sets up the datatable to list comments
       *
       * @method setupCommentList
       */
      setupCommentList: function CommentsList_setupCommentList()
      {
         var url = Alfresco.constants.URL_SERVICECONTEXT + "components/node/" + this.options.nodeRef.replace(":/", "") + "/comments?reverse=true&threaded=true";
         this.widgets.alfrescoDataTable = new Alfresco.util.DataTable(
         {
            dataSource:
            {
               url: url,
               pagingResolver: function (currentSkipCount, currentMaxItems)
               {
                  // Comment webscript uses other pagination parameters than the default setting
                  return "startIndex=" + currentSkipCount + "&" + "pageSize=" + currentMaxItems;
               },
               config:
               {
                  responseSchema:
                  {
                     // result list & pagination response attributes are not using standard pattern
                     resultsList: "items",
                     metaFields:
                     {
                        paginationRecordOffset: "startIndex",
                        paginationRowsPerPage: "pageSize",
                        totalRecords: "total"
                     }
                  }
               },
               doBeforeParseData: this.bind(this.handlePermissions)
            },
            dataTable:
            {
               container: this.id + "-comments-list",
               columnDefinitions:
               [
                  { key: "comment", sortable: false, formatter: this.bind(this.renderCellComment) }
               ],
               config:
               {
                  MSG_EMPTY: this.msg("message.noComments")
               }
            },
            paginator:
            {
               history: false, // We don't want need each pagination to be added to the browser history
               config:
               {
                  containers: [ this.id + "-paginator-top", this.id + "-paginator-bottom" ],
                  rowsPerPage: this.options.maxItems
               }
            }
         });

         // Display the hr lines once the data has been loaded
         this.widgets.alfrescoDataTable.getDataTable().subscribe("beforeRenderEvent", function()
         {
            this.commentEntries = {};
            Dom.removeClass(Selector.query("hr.hidden"), "hidden");
         }, this, this);         // Display the hr lines once the data has been loaded
         this.widgets.alfrescoDataTable.getDataTable().subscribe("renderEvent", function()
         {
            this.resizeCommentDetails();
         }, this, this);
      },

      /**
       * Update UI to reflect current user's permissions
       *
       * @method handlePermissions
       */
      handlePermissions: function CommentsList_handlePermissions(oRequest, oFullResponse)
      {
         // Examine the user permissions on the parent node
         var permissions = oFullResponse.nodePermissions || {};
         this.canReply = permissions["create"] === true;
         if (permissions["create"])
         {
            Dom.removeClass(this.id + "-actions", "hidden");
         }
         else
         {
            Dom.addClass(this.id + "-actions", "hidden");
         }

         // Return response unmodified
         return oFullResponse;
      },

      /**
       * Sets up the form for adding comments
       *
       * @method setupAddCommentForm
       */
      setupAddCommentForm: function CommentsList_setupAddCommentForm()
      {
         Dom.get(this.id + '-add-form-container').innerHTML = this.formMarkup(this.id + '-add', Alfresco.constants.USERNAME, null, this.options.externalUser);
         this.widgets.addCommentEditor = this.setupCommentForm(this.id + '-add', this.options.nodeRef, false).editor;
      },

      /**
       * Sets up a form for a given domid
       *
       * @method setupCommentForm
       * @param rowId {string} The dom id in which the comment widgets are placed
       * @param nodeRef {string} The comments id/nodeRef
       * @param editMode {string} Set to true oif form shall be rendered in edit mode, false is create mode
       * @param replyTo {string} The nodeRef of the comment answered by the new comment, if any
       */
      setupCommentForm: function CommentsList_setupCommentForm(rowId, nodeRef, editMode, replyTo)
      {
         var formId = rowId + '-form',
            formContainer = Dom.get(rowId + '-form-container'),
            url;
         if (editMode)
         {
            url = 'api/comment/node/' + nodeRef.replace(':/', '');
         }
         else
         {
            url = 'api/node/' + nodeRef.replace(':/', '') + '/comments';
         }
         Dom.get(formId).setAttribute("action", Alfresco.constants.PROXY_URI + url);

         // register the submitButton
         var submitButton = new YAHOO.widget.Button(rowId + "-submit",
         {
            type: "submit"
         });
         submitButton.set("label", this.msg(editMode ? 'button.save' : (replyTo ? 'button.reply' : 'button.addComment')));
         submitButton.addClass("alf-primary-button");

         // register the cancel button
         var cancelButton = new YAHOO.widget.Button(rowId + "-cancel");
         cancelButton.subscribe("click", function()
         {
            if (this.widgets.commentForm != null)
            {
               this.widgets.commentForm.hideErrorContainer();
            }
            this.restoreEditForm();
         }, this, true);
         cancelButton.set("label", this.msg('button.cancel'));

         // TinyMCE keeps the editor of a form that was rebuilt under the same id, and since TinyMCE 5 looking an
         // editor up by id returns that stale one: drop it, or the mentions listen to an editor that left the page
         this.removeStaleEditor(rowId + '-content');

         // instantiate the simple editor we use for the form
         var editor = new Alfresco.util.RichEditor(Alfresco.constants.HTML_EDITOR, rowId + '-content', this.options.editorConfig);
         editor.addPageUnloadBehaviour(this.msg("message.unsavedChanges.comment"));
         editor.render();
         if (Alfresco.constants.HTML_EDITOR === 'tinyMCE')
         {
            new Alfresco.CommentMentions(editor);
         }

         // Add validation to the rich text editor
         var keyUpIdentifier;
         switch (Alfresco.constants.HTML_EDITOR)
         {
         case 'YAHOO.widget.SimpleEditor':
             keyUpIdentifier = 'editorKeyUp';
             break;
         case 'tinyMCE':
             keyUpIdentifier = 'change';
             break;
         default:
             keyUpIdentifier = 'onKeyUp';
         }
         
         editor.subscribe(keyUpIdentifier, function (e)
         {
            /**
             * Doing a form validation on every key stroke is process consuming, below we try to make sure we only do
             * a form validation if it's necessarry.
             * NOTE: Don't check for zero-length in commentsLength, due to HTML <br>, <span> tags, etc. possibly
             * being present. Only a "Select all" followed by delete will clean all tags, otherwise leftovers will
             * be there even if the form looks empty.
             */
            if (editor.getContent().length < 20 || !this.widgets.commentForm.isValid())
            {
               // Submit was disabled and something has been typed, validate and submit will be enabled
               editor.save();
               this.widgets.commentForm.validate()
            }
         }, this, true);

         // create the form that does the validation/submit
         if (this.widgets.commentForm != null)
         {
            this.widgets.commentForm.hideErrorContainer();
         }
         var commentForm = new Alfresco.forms.Form(formId);
         this.widgets.commentForm = commentForm;
         commentForm.addValidation(rowId + "-content", this.contentValidation, editor);
         commentForm.setSubmitElements(submitButton);
         commentForm.setAjaxSubmitMethod(editMode ? Alfresco.util.Ajax.PUT : Alfresco.util.Ajax.POST);
         commentForm.setAJAXSubmit(true,
         {
            successCallback:
            {
               fn: function CommentsList_success(response, args)
               {
                  this.restoreEditForm();
                  Dom.addClass(formContainer, "hidden");
                  this._releaseBusy();
                  this.widgets.alfrescoDataTable.reloadDataTable();
                  cancelButton.set("disabled", false);
               },
               scope: this
            },
            failureMessage: this.msg("message.savecomment.failure"),
            failureCallback:
            {
               fn: function CommentsList_success(response, args)
               {
                  this._releaseBusy();
                  cancelButton.set("disabled", false);
               },
               scope: this
            }
         });
         commentForm.setSubmitAsJSON(true);
         commentForm.doBeforeFormSubmit =
         {
            fn: function(form)
            {
               this._setBusy(this.msg("message.wait"));
               cancelButton.set("disabled", true);
               // Make sure the editors content is saved down to the form
               editor.save();
               editor.getEditor().undoManager.clear();
               editor.getEditor().nodeChanged();
            },
            scope: this
         };
         commentForm.doBeforeAjaxRequest =
         {
            fn: function(config, obj)
            {
               var restrictedAccessCheckbox = Dom.get(rowId + "-restricted-access");
			   if (restrictedAccessCheckbox) {
	               config.dataObj.restricted = restrictedAccessCheckbox ? restrictedAccessCheckbox.checked : false;
			   }
               if (replyTo)
               {
                  config.dataObj.replyTo = replyTo;
               }
               if (this.options.activity)
               {
                  config.dataObj.itemTitle = this.options.activity.itemTitle;
                  config.dataObj.page = this.options.activity.page;
                  config.dataObj.pageParams = YAHOO.lang.JSON.stringify(this.options.activity.pageParams);                  
               }
               return true;
            },
            scope: this
         };
         commentForm.init();
         return {
            form: commentForm,
            editor: editor
         }
      },
	  
      /**
       *  Content validation
       *
       * @method contentValidation
       */
      contentValidation: function CommentsList_contentValidation(field, editor, event, form)
      {
         // Make sure the editors content is saved down to the form
         editor.save();
         return Alfresco.forms.validation.mandatory(field, null, event, form);
      },

      /**
       * Removes the TinyMCE editor registered under an id when it no longer stands in the page
       *
       * @method removeStaleEditor
       * @param editorId {string} The id of the textarea the editor replaces
       */
      removeStaleEditor: function CommentsList_removeStaleEditor(editorId)
      {
         var staleEditor;
         if (Alfresco.constants.HTML_EDITOR !== 'tinyMCE' || typeof tinymce === "undefined")
         {
            return;
         }
         staleEditor = tinymce.get(editorId);
         if (staleEditor && !document.body.contains(staleEditor.getContainer()))
         {
            staleEditor.remove();
         }
      },

      /**
       * Restore UI after an edit operation
       *
       * @method restoreEditForm
       */
      restoreEditForm: function CommentsList_restoreEditForm()
      {
         if (this.currentEditedRowId)
         {
            // Restore the currently opened row
            var formContainer = Dom.get(this.currentEditedRowId + "-form-container"),
               commentContainer = Dom.get(this.currentEditedRowId + "-comment-container");
            if (formContainer && commentContainer)
            {
               // Hide form and display comment again
               Dom.removeClass(formContainer.parentNode, "theme-bg-color-4");
               Dom.addClass(formContainer, "hidden");
               Dom.removeClass(commentContainer, "hidden");
               Dom.addClass(this.widgets.editFormWrapper, "hidden");
            }
         }
         this.closeReplyForm();
         Dom.addClass(this.id + "-add-form-container", "hidden");
         Dom.removeClass(this.widgets.onAddCommentClick.get("element"), "hidden");
         
         // ALF-19935 - Enable pagination controls on restore edit form
         if (this.widgets.alfrescoDataTable.lastResultCount > this.options.maxItems)
         {
            var paginatorContainers = this.widgets.alfrescoDataTable.widgets.paginator._containers, index = 0;
            for (index = 0; index < paginatorContainers.length; ++index)
            {
               Dom.removeClass(paginatorContainers[index], "hidden");
            }
         }
      },

      /**
       * Renders a comment inside a cell
       *
       * @method renderCellComment
       */
      renderCellComment: function CommentsList_renderCellComment(elCell, oRecord, oColumn, oData)
      {
         var data = oRecord.getData(),
            recordId = oRecord.getId(),
            replies = data.replies || [],
            html = this.renderCommentEntry(recordId, data, false);

         if (replies.length > 0)
         {
            html += '<div class="comment-replies">';
            for (var i = 0; i < replies.length; i++)
            {
               html += this.renderCommentEntry(recordId + '-reply' + i, replies[i], true);
            }
            html += '</div>';
         }
         if (this.canReply)
         {
            html += '<div class="comment-reply-action">';
            html += '   <a href="#" name=".onReplyCommentClick" rel="' + recordId + '" class="' + this.id + ' reply-comment theme-color-1">' + this.msg("link.replyComment") + '</a>';
            html += '</div>';
            html += '<div id="' + this.id + '-' + recordId + '-reply-container" class="comment-reply-form hidden"></div>';
         }

         // Note! we will initialize form when somebody clicks edit or reply
         elCell.innerHTML = html;
      },

      /**
       * Renders a root comment or a reply, and remembers it for the edit and delete actions
       *
       * @method renderCommentEntry
       * @param entryId {string} The datatable record id, suffixed for a reply
       * @param data {object} The comment
       * @param isReply {boolean} Whether the comment is a reply
       * @return {string} The comment markup
       */
      renderCommentEntry: function CommentsList_renderCommentEntry(entryId, data, isReply)
      {
         var html = '',
            rowId = this.id + '-' + entryId,
            permissions = data.permissions,
            cssClass = 'comment-details' + (this.isRestrictedComment(data) ? ' comment-restricted' : '') + (isReply ? ' comment-reply' : '');

         this.commentEntries = this.commentEntries || {};
         this.commentEntries[entryId] = data;

         html += '<div class="comment-entry">';
         html += '<div id="' + rowId + '-comment-container" class="' + cssClass + '">';
         html += '   <div class="icon">' + $userAvatar(data.author.username) + '</div>';
         html += '   <div class="details">';
         html += '      <span class="info">';
         var firstName = data.author.firstName || "",
             lastName = data.author.lastName || "";
         if (firstName || lastName)
         {
            html += $userProfileLink(data.author.username, data.author.firstName + ' ' + data.author.lastName, 'class="theme-color-1"');
         }
         else
         {
            html += $html(data.author.username);
         }
         html += ' ' + Alfresco.util.relativeTime(Alfresco.util.fromISO8601(data.modifiedOnISO)) + '<br/>';
         html += '      </span>';
         html += '      <span class="comment-actions">';
         if (permissions["edit"])
         {
            html += '       <a href="#" name=".onEditCommentClick" rel="' + entryId + '" title="' + this.msg("link.editComment") + '" class="' + this.id + ' edit-comment">&nbsp;</a>';
         }
         if (permissions["delete"])
         {
            html += '       <a href="#" name=".onConfirmDeleteCommentClick" rel="' + entryId + '" title="' + this.msg("link.deleteComment") + '" class="' + this.id + ' delete-comment">&nbsp;</a>';
         }
         html += '      </span>';
         html += '      <div class="comment-content">' + (data.content || "") + '</div>';
         html += '   </div>';
         html += '   <div class="clear"></div>';
         html += '</div>';
         html += '<div id="' + rowId + '-form-container" class="comment-form hidden">';
         html += '   &nbsp;<!-- EMPTY SPACE FOR FLOATING COMMENT FORM -->';
         html += '</div>';
         html += '</div>';
         return html;
      },

      /**
       * Tells whether a comment is hidden from external users
       *
       * @method isRestrictedComment
       * @param data {object} The comment
       * @return {boolean} true when the comment is restricted
       */
      isRestrictedComment: function CommentsList_isRestrictedComment(data)
      {
         var restrictedAccess = data.node && data.node.properties ? data.node.properties["bcpg:restrictedAccess"] : data.restricted;
         return restrictedAccess === true || restrictedAccess === "true";
      },

      /**
       * Returns a rendered root comment or reply
       *
       * @method getCommentEntry
       * @param entryId {string} The datatable record id, suffixed for a reply
       * @return {object} The comment
       */
      getCommentEntry: function CommentsList_getCommentEntry(entryId)
      {
         var entries = this.commentEntries || {};
         return entries[entryId] || this.widgets.alfrescoDataTable.getData(entryId);
      },

      /**
       * Creates and returns the markup for a comment form
       *
       * @method formMarkup
       * @param rowId {string} Uniqiue dom id
       * @param userName {string} The username whose avatar should be displayed
       * @param comment {string} The actual comment
       * @param externalUser {boolean} Flag indicating if the user is an external user
       * @param reply {object} Set for a reply form: { restricted: whether the answered comment is restricted }
       */
      formMarkup: function CommentsList_formMarkup(rowId, userName, comment, externalUser, reply)
      {
         // todo: Move this to use js templating when we have it
         var html = '';
         html += '<div id="' + rowId + '-actual-form-container" class="comment-form">';
         html += '   <h2 class="thin dark">' + this.msg(comment ? "header.edit" : (reply ? "header.reply" : "header.add")) + '</h2>';
         html += $userAvatar(userName);
         html += '   <form id="' + rowId + '-form" method="POST" action="">';
         if (this.options.siteId)
         {
            html += '      <input type="hidden" name="site" value="' + encodeURIComponent(this.options.siteId) + '" />';
         }
         html += '      <textarea name="content" id="' + rowId + '-content" style="width: 100%">' + (comment || '') + '</textarea>';
         if (!externalUser) {
			 html += '      <div class="comment-restricted-option" title="' + this.msg("label.restrictedaccess.description") + '">';
	         var inheritedRestriction = reply && reply.restricted ? ' checked="checked" disabled="disabled"' : '';
	         html += '         <label for="' + rowId + '-restricted-access"><input type="checkbox" name="restricted" style="position: static; opacity: 1;" id="' + rowId + '-restricted-access" value="true"' + inheritedRestriction + ' />' + this.msg("label.restrictedaccess") + '</label>';
	         html += '      </div>';
		 }
         html += '      <div id="' + rowId + '-help" class="help-text hidden">' + this.msg("link.help") + '</div>';
         html += '      <div class="buttons">';
         html += '         <input type="submit" id="' + rowId + '-submit" value=""/>';
         html += '         <input type="reset"  id="' + rowId + '-cancel" value="" />';
         html += '      </div>';
         html += '   </form>';
         html += '   <div class="clear"></div>';
         html += '</div>';

         return html;
      },

      /**
       * Event handler called once editor is ready for use
       *
       * @method onEditorInitialized
       */
      onEditorInitialized: function CommentsList_onEditorInitialized()
      {
         if (!this.hashChecked && window.location.hash == "#comment")
         {
            this.hashChecked = true;
            // Ensure comments form is visible and in view
            this.onAddCommentClick(true);
            if (YAHOO.env.ua.ie == 11)
            {
               window.scrollTo(0, Dom.get(this.id + "-add-comment").offsetTop);
            }
            else
            {
               Dom.get(this.id + "-add-comment").scrollIntoView();
            }
         }
      },

      /**
       * Event handler called when another component wants to comment a nodeRef
       *
       * @method onCommentNode
       */
      onCommentNode: function CommentsList_onCommentNode(event, args)
      {
         if (this.options.nodeRef == args[1])
         {
            // Ensure comments form is visible and in view
            this.onAddCommentClick();
            if (YAHOO.env.ua.ie == 11)
            {
               window.scrollTo(0, Dom.get(this.id + "-add-comment").offsetTop);
            }
            else
            {
               Dom.get(this.id + "-add-comment").scrollIntoView();
            }
         }
      },

      /**
       * Called when the "onAddCommentClick" button has been clicked.
       * Will display the add comment form.
       *
       * @method onAddCommentClick
       */
      onAddCommentClick: function CommentsList_onAddCommentClick(hackArg)
      {
         this.restoreEditForm();
         
         // This is a quite unashamed hack that has been added to solve the issues raised
         // by ALF-18688. The forms runtime validation has tried to be applied in this
         // context and is not working properly between editing/adding/cancelling comments.
         // In order to resolve the issues this was the only fix that was found after several
         // hours of investigation. "hackArg" is only passed from "onEditorInitialized" function
         // which ensures the form renders correctly on page load, but without the hack the call
         // to "setupAddCommentForm" ensures posts are successful when adding a new comment after
         // editing an existing one.
         if (hackArg == null)
         {
            this.setupAddCommentForm();
         }
         Dom.addClass(this.widgets.onAddCommentClick.get("element"), "hidden");
         this.widgets.addCommentEditor.setContent("");
         this.widgets.addCommentEditor.save();
         Dom.removeClass(this.id + "-add-form-container", "hidden");
         this.widgets.addCommentEditor.focus();
         // FireFox specific hack - applying focus() to the editor on page load sometimes simply doesn't work
         // if the activeElement is still not the editor then try again after giving the page further time to init
         if (document.activeElement.nodeName != "IFRAME")
         {
            var editor = this.widgets.addCommentEditor;
            window.setTimeout(function() {
               editor.focus();
            }, 500);
         }
      },
      
      onHelpLinkClick: function CommentsList_onHelpLinkClick()
      {
         if (Dom.hasClass(this.id + "-add-help", "hidden"))
         {
            Dom.removeClass(this.id + "-add-help", "hidden");
         }
         else
         {
            Dom.addClass(this.id + "-add-help", "hidden");
         }
      },

      /**
       * Called when the "onEditCommentClick" button was clicked.
       * Will display an inline edit comment form.
       *
       * @method onEditCommentClick
       * @param recordId
       */
      onEditCommentClick: function CommentsList_onEditCommentClick(recordId)
      {
         // Hide previously opened form and restore row
         this.restoreEditForm();

         var comment = this.getCommentEntry(recordId),
            rowId = this.id + '-' + recordId,
            formContainer = Dom.get(rowId + '-form-container'),
            commentEl = Dom.get(rowId + '-comment-container');

         this.currentEditedRowId = rowId;

         // Hide the row and display the empty form container
         Dom.addClass(formContainer.parentNode, "theme-bg-color-4");
         Dom.addClass(commentEl, "hidden");
         Dom.removeClass(formContainer, "hidden");

         // Create form markup inside the absolute positioned div
         this.widgets.editFormWrapper.innerHTML = this.formMarkup(rowId, comment.author.username, comment.content, this.options.externalUser);

         var restrictedAccessCheckbox = Dom.get(rowId + "-restricted-access");
         if (restrictedAccessCheckbox)
         {
            restrictedAccessCheckbox.checked = this.isRestrictedComment(comment);
         }

         // Initialize form with editor
         this.widgets.editCommentEditor = this.setupCommentForm(rowId, comment.nodeRef, true).editor;

         // make sure the new form is placed above the empty form placeholder in the datatable
         this.synchronizeElements(this.widgets.editFormWrapper, formContainer);

         // Display the form
         Dom.removeClass(this.widgets.editFormWrapper, "hidden");
         
         // ALF-19935 - Disable pagination controls on edit comment
         var paginatorContainers = this.widgets.alfrescoDataTable.widgets.paginator._containers, index = 0;
         for (index = 0; index < paginatorContainers.length; ++index)
         {
            Dom.addClass(paginatorContainers[index], "hidden");
         }
         
         this.widgets.editCommentEditor.focus();
      },

      /**
       * Called when the "onReplyCommentClick" link was clicked.
       * Displays the reply form under the thread of the comment.
       *
       * @method onReplyCommentClick
       * @param recordId {string} The datatable record id of the root comment
       */
      onReplyCommentClick: function CommentsList_onReplyCommentClick(recordId)
      {
         this.restoreEditForm();

         var comment = this.widgets.alfrescoDataTable.getData(recordId),
            rowId = this.id + '-' + recordId + '-reply',
            container = Dom.get(rowId + '-container');

         container.innerHTML = this.formMarkup(rowId, Alfresco.constants.USERNAME, null, this.options.externalUser,
         {
            restricted: this.isRestrictedComment(comment)
         });
         Dom.removeClass(container, "hidden");
         this.currentReplyContainerId = container.id;
         this.widgets.replyCommentEditor = this.setupCommentForm(rowId, this.options.nodeRef, false, comment.nodeRef).editor;
         this.widgets.replyCommentEditor.focus();
      },

      /**
       * Hides the reply form currently opened, if any
       *
       * @method closeReplyForm
       */
      closeReplyForm: function CommentsList_closeReplyForm()
      {
         var container = this.currentReplyContainerId ? Dom.get(this.currentReplyContainerId) : null;
         if (container)
         {
            container.innerHTML = "";
            Dom.addClass(container, "hidden");
         }
         this.currentReplyContainerId = null;
      },

      /**
       * Helper function to position DOM elements
       *
       * @method synchronizeElements
       */
      synchronizeElements: function synchronizeElements(syncEl, sourceEl)
      {
         var sourceYuiEl = new YAHOO.util.Element(sourceEl),
            syncYuiEl = new YAHOO.util.Element(syncEl),
            region = YAHOO.util.Dom.getRegion(sourceYuiEl.get("id"));

         syncYuiEl.setStyle("position", "absolute");
         syncYuiEl.setStyle("left", region.left + "px");
         syncYuiEl.setStyle("top", region.top + "px");
         syncYuiEl.setStyle("width", region.width + "px");
         syncYuiEl.setStyle("height", region.height + "px");
      },

      /**
       * Called when the "onConfirmDeleteCommentClick" link was clicked.
       * Will display a confirmation dialog befpre deleting the comment.
       *
       * @method onConfirmDeleteCommentClick
       * @param recordId
       */
      onConfirmDeleteCommentClick: function CommentsList_onConfirmDeleteCommentClick(recordId)
      {
         var comment = this.getCommentEntry(recordId),
            me = this;
         Alfresco.util.PopupManager.displayPrompt(
         {
            title: this.msg("message.confirm.delete.title"),
            text: this.msg("message.confirm.delete"),
            buttons: [
            {
               text: this.msg("button.delete"),
               handler: function CommentsList_onConfirmDeleteCommentClick_delete()
               {
                  this.destroy();
                  me.deleteComment.call(me, comment);
               }
            },
            {
               text: this.msg("button.cancel"),
               handler: function CommentsList_onConfirmDeleteCommentClick_cancel()
               {
                  this.destroy();
               },
               isDefault: true
            }]
         });
      },

      /**
       * Will delete the comment.
       *
       * @method deleteComment
       */
      deleteComment: function CommentsList_deleteComment(comment)
      {
         // show busy message
         if (!this._setBusy(this.msg('message.wait')))
         {
            return;
         }

         
         // ajax request success handler
         var success = function CommentsList_deleteComment_success(response, object)
         {
            // remove busy message
            this._releaseBusy();
            if (this.widgets.alfrescoDataTable.lastResultCount == 1 &&
                this.widgets.alfrescoDataTable.currentSkipCount > 0)
            {
               var adt = this.widgets.alfrescoDataTable;
               adt.currentSkipCount = adt.currentSkipCount - adt.currentMaxItems;
            }
            this.widgets.alfrescoDataTable.reloadDataTable();
         };

         // ajax request failure handler
         var failure = function CommentsList_deleteComment_failure(response, object)
         {
            // remove busy message
            this._releaseBusy();
         };

         // put together the request url to delete the comment
         var url = Alfresco.constants.PROXY_URI + "api/comment/node/" + comment.nodeRef.replace(":/", ""),
            params = false;
         if (this.options.siteId)
         {
            url += params ? "&" : "?";
            url += "site=" + encodeURIComponent(this.options.siteId);
            params = true;
         }
         if (this.options.activity)
         {
            url += params ? "&" : "?";
            url += "itemTitle=" + encodeURIComponent(this.options.activity.itemTitle) + "&";
            url += "page=" + encodeURIComponent(this.options.activity.page) + "&";
            url += "pageParams=" + encodeURIComponent(YAHOO.lang.JSON.stringify(this.options.activity.pageParams));
            params = true;
         }
         
         // execute ajax request
         Alfresco.util.Ajax.jsonDelete(
         {
            url: url,
            successMessage: this.msg("message.delete.success"),
            successCallback:
            {
               fn: success,
               scope: this
            },
            failureMessage: this.msg("message.delete.failure"),
            failureCallback:
            {
               fn: failure,
               scope: this
            }
         });
      },


      /**
       * Displays the provided busyMessage but only in case
       * the component isn't busy set.
       *
       * @method _setBusy
       * @protected
       * @return true if the busy state was set, false if the component is already busy
       */
      _setBusy: function CommentsList__setBusy(busyMessage)
      {
         if (this.busy)
         {
            return false;
         }
         this.busy = true;
         this.widgets.busyMessage = Alfresco.util.PopupManager.displayMessage(
         {
            text: busyMessage,
            spanClass: "wait",
            displayTime: 0
         });
         return true;
      },

      /**
       * Removes the busy message and marks the component as non-busy
       *
       * @method _releaseBusy
       * @protected
       */
      _releaseBusy: function CommentsList__releaseBusy()
      {
         if (this.busy)
         {
            this.widgets.busyMessage.destroy();
            this.busy = false;
            return true;
         }
         else
         {
            return false;
         }
      }

   });
})();

/**
 * CommentMentions component.
 *
 * Suggests the users to mention when "@" is typed in a comment editor, and inserts "@userName" for the one picked:
 * the repository notifies the users mentioned this way. The users come from the people API, which already limits an
 * external user to the users they are allowed to see.
 *
 * @namespace Alfresco
 * @class Alfresco.CommentMentions
 */
(function()
{
   /**
    * YUI Library aliases
    */
   var Dom = YAHOO.util.Dom,
      Event = YAHOO.util.Event;

   /**
    * Alfresco Slingshot aliases
    */
   var $html = Alfresco.util.encodeHTML;

   /**
    * The "@" that starts a word, and the text typed after it up to the caret
    */
   var MENTION_QUERY_PATTERN = /(?:^|[\s(\[])@(\S{1,60})$/;

   /**
    * The zero width character TinyMCE puts where a formatting starts at the caret: it is not a separator
    */
   var CARET_FILLER_PATTERN = /\uFEFF/g;

   var SEARCH_DELAY_MS = 300,
      MAX_SUGGESTIONS = 8,
      MAX_SEARCH_RESULTS = 50,
      KEY_TAB = 9,
      KEY_ENTER = 13,
      KEY_ESCAPE = 27,
      KEY_UP = 38,
      KEY_DOWN = 40,
      LIST_CLASS = "comment-mentions",
      SELECTED_CLASS = "selected";

   /**
    * CommentMentions constructor.
    *
    * @param {Alfresco.util.RichEditor} richEditor The TinyMCE comment editor
    * @return {Alfresco.CommentMentions} The new instance
    * @constructor
    */
   Alfresco.CommentMentions = function Alfresco_CommentMentions(richEditor)
   {
      var me = this;
      this.editor = richEditor.getEditor();
      this.people = [];
      this.selectedIndex = -1;
      this.query = null;
      this.requestCount = 0;
      this.searchTimer = null;
      this.listEl = null;

      this.editor.on("keydown", function(e) { me.onKeyDown(e); }, true);
      this.editor.on("keyup", function(e) { me.onKeyUp(e); });
      this.editor.on("blur", function() { me.hide(); });
      this.editor.on("remove", function() { me.destroy(); });
      return this;
   };

   Alfresco.CommentMentions.prototype =
   {
      /**
       * Moves in or picks from the open suggestion list, before the editor handles the key
       *
       * @method onKeyDown
       * @param e {object} The TinyMCE key event
       */
      onKeyDown: function CommentMentions_onKeyDown(e)
      {
         if (!this.isOpen())
         {
            return;
         }
         switch (e.keyCode)
         {
            case KEY_DOWN:
               this.highlight(this.selectedIndex + 1);
               break;
            case KEY_UP:
               this.highlight(this.selectedIndex - 1);
               break;
            case KEY_ENTER:
            case KEY_TAB:
               this.pick(this.selectedIndex);
               break;
            case KEY_ESCAPE:
               this.hide();
               break;
            default:
               return;
         }
         e.preventDefault();
      },

      /**
       * Searches the users matching the text typed after "@", or closes the list when the caret left the mention
       *
       * @method onKeyUp
       * @param e {object} The TinyMCE key event
       */
      onKeyUp: function CommentMentions_onKeyUp(e)
      {
         var me = this;
         if (e.keyCode === KEY_ESCAPE || (this.isOpen() && (e.keyCode === KEY_UP || e.keyCode === KEY_DOWN || e.keyCode === KEY_ENTER || e.keyCode === KEY_TAB)))
         {
            return;
         }
         window.clearTimeout(this.searchTimer);
         this.query = this.readMentionQuery();
         if (this.query === null)
         {
            this.hide();
            return;
         }
         this.searchTimer = window.setTimeout(function() { me.search(me.query); }, SEARCH_DELAY_MS);
      },

      /**
       * Reads the mention being typed before the caret
       *
       * @method readMentionQuery
       * @return {object} The typed text and its position in the editor, or null when no mention is being typed
       */
      readMentionQuery: function CommentMentions_readMentionQuery()
      {
         var range = this.editor.selection.getRng(),
            match;
         if (!range || !range.collapsed || range.startContainer.nodeType !== 3)
         {
            return null;
         }
         match = MENTION_QUERY_PATTERN.exec(range.startContainer.data.substring(0, range.startOffset).replace(CARET_FILLER_PATTERN, ""));
         if (!match || (match.index === 0 && match[0].charAt(0) === "@" && !this.followsSeparator(range.startContainer)))
         {
            return null;
         }
         return {
            text: match[1],
            node: range.startContainer,
            start: range.startOffset - match[1].length - 1,
            end: range.startOffset
         };
      },

      /**
       * Tells whether the text before a text node, in the same block, ends with a separator. The repository reads a
       * mention only when it starts a word, inline elements such as bold text leaving no space in between.
       *
       * @method followsSeparator
       * @param textNode {Text} The text node the mention starts
       * @return {boolean} true at the start of the block, after a line break or after a space or an opening bracket
       */
      followsSeparator: function CommentMentions_followsSeparator(textNode)
      {
         var block = this.editor.dom.getParent(textNode, this.editor.dom.isBlock) || this.editor.getBody(),
            range = this.editor.getDoc().createRange(),
            textBefore;
         if (textNode.previousSibling && textNode.previousSibling.nodeName === "BR")
         {
            return true;
         }
         range.setStart(block, 0);
         range.setEnd(textNode, 0);
         textBefore = range.toString().replace(CARET_FILLER_PATTERN, "");
         return textBefore.length === 0 || /[\s(\[]$/.test(textBefore);
      },

      /**
       * Asks the people API for the users matching the query; only the answer to the latest request is shown
       *
       * @method search
       * @param query {object} The mention being typed
       */
      search: function CommentMentions_search(query)
      {
         var requestId = ++this.requestCount;
         Alfresco.util.Ajax.jsonGet(
         {
            url: Alfresco.constants.PROXY_URI + "api/people?filter=" + encodeURIComponent(query.text) + "&maxResults=" + MAX_SEARCH_RESULTS,
            successCallback:
            {
               fn: function CommentMentions_onSearchSuccess(response)
               {
                  if (requestId === this.requestCount && this.query === query)
                  {
                     this.show(response.json.people || []);
                  }
               },
               scope: this
            },
            failureCallback:
            {
               fn: this.hide,
               scope: this
            }
         });
      },

      /**
       * Shows the users found under the mention being typed
       *
       * @method show
       * @param people {Array} The users returned by the people API
       */
      show: function CommentMentions_show(people)
      {
         var html = "",
            i;
         this.people = people.slice(0, MAX_SUGGESTIONS);
         if (this.people.length === 0)
         {
            this.hide();
            return;
         }
         for (i = 0; i < this.people.length; i++)
         {
            html += this.renderPerson(this.people[i]);
         }
         this.getListEl().innerHTML = html;
         // Dom.setXY cannot place a hidden element
         Dom.removeClass(this.listEl, "hidden");
         this.placeUnderQuery();
         this.highlight(0);
      },

      /**
       * Renders one suggested user: full name, then email address or user name
       *
       * @method renderPerson
       * @param person {object} The user
       * @return {string} The list item markup
       */
      renderPerson: function CommentMentions_renderPerson(person)
      {
         var fullName = YAHOO.lang.trim((person.firstName || "") + " " + (person.lastName || "")) || person.userName;
         return '<li>' + $html(fullName) + '<span class="comment-mentions-detail">' + $html(person.email || person.userName) + '</span></li>';
      },

      /**
       * Places the list right under the mention being typed, the editor being an iframe
       *
       * @method placeUnderQuery
       */
      placeUnderQuery: function CommentMentions_placeUnderQuery()
      {
         var frameXY = Dom.getXY(this.editor.iframeElement),
            range = this.editor.getDoc().createRange(),
            rect;
         range.setStart(this.query.node, this.query.start);
         range.setEnd(this.query.node, this.query.end);
         rect = range.getBoundingClientRect();
         Dom.setXY(this.listEl, [frameXY[0] + rect.left, frameXY[1] + rect.bottom + 2]);
      },

      /**
       * Highlights a suggestion, the list wrapping around at both ends
       *
       * @method highlight
       * @param index {int} The suggestion to highlight
       */
      highlight: function CommentMentions_highlight(index)
      {
         var items = this.listEl.getElementsByTagName("li");
         this.selectedIndex = (index + items.length) % items.length;
         Dom.removeClass(items, SELECTED_CLASS);
         Dom.addClass(items[this.selectedIndex], SELECTED_CLASS);
      },

      /**
       * Replaces the mention being typed by "@userName" of the picked user
       *
       * @method pick
       * @param index {int} The picked suggestion
       */
      pick: function CommentMentions_pick(index)
      {
         var person = this.people[index],
            query = this.query,
            range;
         this.hide();
         if (!person || !query || query.end > query.node.length)
         {
            return;
         }
         range = this.editor.getDoc().createRange();
         range.setStart(query.node, query.start);
         range.setEnd(query.node, query.end);
         this.editor.selection.setRng(range);
         this.editor.insertContent("@" + $html(person.userName) + "&nbsp;");
         this.editor.focus();
      },

      /**
       * @method isOpen
       * @return {boolean} true when suggestions are shown
       */
      isOpen: function CommentMentions_isOpen()
      {
         return this.listEl !== null && !Dom.hasClass(this.listEl, "hidden");
      },

      /**
       * @method hide
       */
      hide: function CommentMentions_hide()
      {
         window.clearTimeout(this.searchTimer);
         this.query = null;
         this.requestCount++;
         if (this.listEl !== null)
         {
            Dom.addClass(this.listEl, "hidden");
         }
         this.selectedIndex = -1;
      },

      /**
       * Removes the list from the page with its editor
       *
       * @method destroy
       */
      destroy: function CommentMentions_destroy()
      {
         window.clearTimeout(this.searchTimer);
         if (this.listEl !== null)
         {
            Event.purgeElement(this.listEl);
            this.listEl.parentNode.removeChild(this.listEl);
            this.listEl = null;
         }
      },

      /**
       * Creates the list on first use, in the page and not in the editor iframe so it is not clipped by the editor
       *
       * @method getListEl
       * @return {HTMLElement} The list
       */
      getListEl: function CommentMentions_getListEl()
      {
         if (this.listEl === null)
         {
            this.listEl = document.createElement("ul");
            Dom.addClass(this.listEl, LIST_CLASS);
            Dom.addClass(this.listEl, "hidden");
            document.body.appendChild(this.listEl);
            Event.on(this.listEl, "mousedown", this.onListMouseDown, this, true);
         }
         return this.listEl;
      },

      /**
       * Picks the clicked suggestion, keeping the focus in the editor
       *
       * @method onListMouseDown
       * @param e {object} The DOM event
       */
      onListMouseDown: function CommentMentions_onListMouseDown(e)
      {
         var item = Dom.hasClass(Event.getTarget(e), "comment-mentions-detail") ? Event.getTarget(e).parentNode : Event.getTarget(e),
            items = this.listEl.getElementsByTagName("li"),
            i;
         Event.preventDefault(e);
         for (i = 0; i < items.length; i++)
         {
            if (items[i] === item)
            {
               this.pick(i);
               return;
            }
         }
      }
   };
})();
