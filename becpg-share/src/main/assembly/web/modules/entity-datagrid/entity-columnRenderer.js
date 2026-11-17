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
 * Entity Data Grid column renderers
 * 
 * @namespace beCPG
 * @class beCPG.component.EntityDataGridRenderers
 */
(function() {

	/**
	 * YUI Library aliases
	 */
	var Bubbling = YAHOO.Bubbling;

	/**
	 * Alfresco Slingshot aliases
	 */
	var $html = Alfresco.util.encodeHTML, $links = Alfresco.util.activateLinks, $userProfile = Alfresco.util.userProfileLink, $isValueSet = Alfresco.util.isValueSet;

	var Dom = YAHOO.util.Dom, Event = YAHOO.util.Event;

	var AUTOCOMPLETE_TEMPLATE_PATTERN = /autocomplete(-association)?\.ftl$/, DEFAULT_ASSOCIATION_DS = "becpg/autocomplete/targetassoc/associations/",
		VALUE_SEPARATOR = ",", MIN_EDITOR_WIDTH = 240, MIN_LIST_EDITOR_WIDTH = 120;

	var AUTOCOMPLETE_EDITOR_TYPE = "autocomplete", AUTOCOMPLETE_EDITOR_ID_PREFIX = "yui-autocompleteceditor",
		AUTOCOMPLETE_EDITOR_CLASS = "yui-dt-editor-autocomplete", BASKET_CLASS = "ac-cell-basket", FIELD_CLASS = "yui-ac ac-cell-field",
		INPUT_CLASS = "yui-ac-input", RESULTS_CLASS = "ac-cell-results", CHIP_CLASS = "ac-cell-chip", CHIP_REMOVE_CLASS = "ac-cell-chip-remove",
		CHIP_INDEX_ATTRIBUTE = "data-index";

	/**
	 * Names shared with the grid, which saves the cells of its blank rows through the same form service
	 */
	var GridConstants = {
		NODE_REF_FIELD: "nodeRef",
		ASSOCIATION_TYPE: "association",
		ADDED_SUFFIX: "_added",
		NODE_FORM_URL: "api/node/{uri}/formprocessor",
		SAVE_FAILURE_MSG: "message.details.failure"
	};

	var KEY_TAB = 9, KEY_ENTER = 13, KEY_LEFT = 37, KEY_UP = 38, KEY_RIGHT = 39, KEY_DOWN = 40, LINE_BREAK = "\n",
		SINGLE_CELL_SELECTION = "singlecell", TEXTAREA_HINT_MSG = "inline-edit.textarea.hint";

	/**
	 * Moves of the active cell of the Excel mode, and the arrow key asking for each of them
	 */
	var MOVE_LEFT = "left", MOVE_UP = "up", MOVE_RIGHT = "right", MOVE_DOWN = "down", ARROW_MOVES = {};
	ARROW_MOVES[KEY_LEFT] = MOVE_LEFT;
	ARROW_MOVES[KEY_UP] = MOVE_UP;
	ARROW_MOVES[KEY_RIGHT] = MOVE_RIGHT;
	ARROW_MOVES[KEY_DOWN] = MOVE_DOWN;

	/**
	 * Excel mode: class of an editor laid over its cell, of one opening as a panel under it (calendar,
	 * radio buttons), and of the mandatory cells a blank row still misses before it becomes an item
	 */
	var EXCEL_EDITOR_CLASS = "excel-cell-editor", EXCEL_PANEL_EDITOR_CLASS = "excel-cell-editor-panel",
		MISSING_MANDATORY_CLASS = "excel-missing-mandatory";

	/**
	 * Text styles of a cell its editor takes over, so that the text does not move when the editor opens
	 */
	var CELL_TEXT_STYLES = ["fontFamily", "fontSize", "fontWeight", "lineHeight", "textAlign"];

	/**
	 * Text alignments of a cell whose editor does not start at its text (the text does not start
	 * on the left), and the largest share of the cell width the indentation of a tree cell may take
	 */
	var NOT_LEFT_TEXT_ALIGNS = ["right", "center", "end"], MAX_TEXT_INDENT_RATIO = 0.5;

	var ITEM_DATA_FIELD = "itemData", PERMISSIONS_FIELD = "permissions", DATE_DISPLAY_MSG = "date-format.defaultDateOnly",
		BOOLEAN_TRUE = "true", BOOLEAN_FALSE = "false", BOOLEAN_TRUE_MSG = "data.boolean.true", BOOLEAN_FALSE_MSG = "data.boolean.false",
		BOOLEAN_EMPTY_MSG = "data.boolean.empty", NO_VALUE = "";

	/**
	 * Query asking an autocomplete for every value, as the toggle of the form autocomplete does
	 */
	var ALL_VALUES_QUERY = "*";

	var SUGGESTION_FIELDS = ["value", "name", "cssClass", "metadatas"], LOADING_CLASS = "ac-cell-loading", LIST_EDITOR_CLASS = "ac-cell-list",
		TOGGLE_CLASS = "ac-cell-toggle", TOGGLE_HREF = "#";

	/**
	 * A list of values opens once the cell editor holds the focus: opened any sooner, the
	 * focus the DataTable moves around while showing the editor closes it again.
	 */
	var LIST_OPEN_DELAY = 50;

	var ASSOCIATION_TYPE = GridConstants.ASSOCIATION_TYPE, ADDED_SUFFIX = GridConstants.ADDED_SUFFIX, REMOVED_SUFFIX = "_removed",
		NODE_REF_FIELD = GridConstants.NODE_REF_FIELD, DATE_PATTERN = "yyyy-mm-dd";

	/**
	 * Hides a cell editor at the end of an edit and gives the keyboard focus back to the grid.
	 * In Excel mode the grid scrolls inside its own box: focusing its rows must not scroll it,
	 * the next click would land on another cell.
	 */
	var hideCellEditor = function() {
		this.getContainerEl().style.display = "none";
		if (this._elIFrame) {
			this._elIFrame.style.display = "none";
		}
		this.isActive = false;
		this.getDataTable()._oCellEditor = null;
		if (CellEditorSupport.isExcel(this)) {
			CellEditorSupport.focusQuietly(this.getDataTable().getTbodyEl());
		} else {
			this.getDataTable().focus();
		}
	};

	/**
	 * Ties a cell editor to its grid: how it hides, its button labels and, in Excel mode, its
	 * layout over the cell.
	 */
	/**
	 * Fills the text box of a number cell editor with the decimal separator of the user locale; the
	 * validator accepts both separators and the value saved keeps a point.
	 */
	var resetDecimalForm = function() {
		this.textbox.value = YAHOO.lang.isValue(this.value) ? beCPG.util.localizeDecimal(this.value) : "";
	};

	var bindCellEditor = function(editor, scope) {
		editor.grid = scope;
		editor._hide = hideCellEditor;
		editor.LABEL_CANCEL = scope.msg("button.cancel");
		editor.LABEL_SAVE = scope.msg("button.save");
		if (isExcelMode(scope)) {
			editor.move = function() {
				CellEditorSupport.fitToCell(this);
			};
		}
	};

	/**
	 * Tells whether a grid runs in Excel mode. The renderers also serve components that have no such mode.
	 */
	var isExcelMode = function(scope) {
		return typeof scope.isExcelMode === "function" && scope.isExcelMode();
	};

	/**
	 * Tells whether a record is one of the blank rows of the Excel mode, which has no node yet.
	 */
	var isBlankRow = function(scope, record) {
		return typeof scope.isBlankRow === "function" && scope.isBlankRow(record);
	};

	/**
	 * Keeps the values of a list whose label holds the typed text, all of them when nothing is typed.
	 */
	var filterListOptions = function(listOptions, query) {
		var text = YAHOO.lang.trim(query).toLowerCase(), matches = [];
		for (var i = 0; i < listOptions.length; i++) {
			if (text === "" || text === ALL_VALUES_QUERY || String(listOptions[i].name).toLowerCase().indexOf(text) > -1) {
				matches.push(listOptions[i]);
			}
		}
		return matches;
	};

	/**
	 * Gives the stored value as a selection of the list editor: the repository may hand a boolean
	 * or a number where the list holds its text, so the value kept is the one of the matching option.
	 */
	var toListSelection = function(listOptions, value) {
		for (var i = 0; i < listOptions.length; i++) {
			if (String(listOptions[i].value) === String(value)) {
				return { value: listOptions[i].value, displayValue: listOptions[i].name };
			}
		}
		return { value: value, displayValue: value };
	};

	/**
	 * Values of a yes/no column for the in-cell list editor; a column that may stay empty gets a third one.
	 */
	var toBooleanListOptions = function(scope, column) {
		var listOptions = [{ value: BOOLEAN_TRUE, name: scope.msg(BOOLEAN_TRUE_MSG) }, { value: BOOLEAN_FALSE, name: scope.msg(BOOLEAN_FALSE_MSG) }];
		if (!column.mandatory) {
			listOptions.push({ value: NO_VALUE, name: scope.msg(BOOLEAN_EMPTY_MSG) });
		}
		return listOptions;
	};

	/**
	 * Turns the options of a drop-down editor into the suggestions of the in-cell list editor.
	 */
	var toListOptions = function(dropdownOptions) {
		var listOptions = [];
		for (var i = 0; i < dropdownOptions.length; i++) {
			var option = dropdownOptions[i];
			listOptions.push(YAHOO.lang.isObject(option) ? { value: option.value, name: option.label } : { value: option, name: option });
		}
		return listOptions;
	};

	/**
	 * Keyboard and concurrency rules shared by every cell editor of the grid: Enter saves,
	 * Alt+Enter breaks the line, Tab saves and edits the next editable cell of the row.
	 * One editor instance serves all the cells of its column, so each edit gets a session number:
	 * the answer of a save only touches the editor when it is still on the edit that sent it.
	 */
	var CellEditorSupport = {

		/**
		 * Starts a new edit, to be called once the editor is attached to a cell.
		 */
		startSession: function CellEditorSupport_startSession(editor) {
			editor.editSession = (editor.editSession || 0) + 1;
			editor.savingSession = null;
		},

		isSaving: function CellEditorSupport_isSaving(editor) {
			return editor.savingSession === editor.editSession;
		},

		/**
		 * Tells whether the editor is still showing the edit a save was sent for.
		 */
		isOnSession: function CellEditorSupport_isOnSession(editor, session) {
			return editor.isActive && editor.editSession === session;
		},

		/**
		 * Marks the editor as saving. Outside of the Excel mode the DataTable is disabled until
		 * the answer; in Excel mode it stays usable: a disabled DataTable opens no editor, so
		 * the click or key moving to the next cell while a value is being saved would be lost.
		 */
		block: function CellEditorSupport_block(editor) {
			if (!CellEditorSupport.isExcel(editor)) {
				editor.block();
			}
		},

		/**
		 * Tells whether the editor belongs to a grid running in Excel mode.
		 */
		isExcel: function CellEditorSupport_isExcel(editor) {
			return editor.grid != null && isExcelMode(editor.grid);
		},

		listenToKeys: function CellEditorSupport_listenToKeys(editor) {
			Event.on(editor.getContainerEl(), "keydown", CellEditorSupport.onKeyDown, editor, true);
			Event.on(editor.getContainerEl(), "input", CellEditorSupport.growTextArea, editor, true);
			editor.subscribe("showEvent", function() {
				var input = editor.textbox || editor.textarea;
				editor.shownInput = editor.getInputValue();
				editor.shownText = input ? input.value : null;
				CellEditorSupport.growTextArea.call(editor);
			});
		},

		/**
		 * Excel mode: a text area starts at the size of its cell and grows with its lines.
		 */
		growTextArea: function CellEditorSupport_growTextArea() {
			var textarea = this.textarea;
			if (textarea && CellEditorSupport.isExcel(this)) {
				textarea.style.height = textarea.style.minHeight;
				textarea.style.height = Math.max(textarea.scrollHeight, parseFloat(textarea.style.minHeight) || 0) + "px";
			}
		},

		/**
		 * Keys common to every editor: Tab and Shift+Tab save and edit the next or previous
		 * editable cell of the row, Alt+Enter breaks the line of a text area, Enter saves it.
		 * The Excel mode adds its own keys.
		 */
		onKeyDown: function CellEditorSupport_onKeyDown(event) {
			if (event.keyCode === KEY_TAB) {
				Event.stopEvent(event);
				CellEditorSupport.moveFrom(this, event.shiftKey ? MOVE_LEFT : MOVE_RIGHT);
			} else if (event.keyCode === KEY_ENTER && this.textarea && event.altKey) {
				Event.preventDefault(event);
				CellEditorSupport.insertAtCaret(this.textarea, LINE_BREAK);
				CellEditorSupport.growTextArea.call(this);
			} else if (CellEditorSupport.isExcel(this)) {
				CellEditorSupport.onExcelKeyDown(this, event);
			} else if (event.keyCode === KEY_ENTER && this.textarea && !event.shiftKey) {
				Event.preventDefault(event);
				this.save();
			}
		},

		/**
		 * Keys of the Excel mode: Enter saves and edits the cell below, an arrow saves and edits
		 * the cell it points to once the caret has nowhere left to go in the editor.
		 */
		onExcelKeyDown: function CellEditorSupport_onExcelKeyDown(editor, event) {
			var move = event.keyCode === KEY_ENTER ? CellEditorSupport.getEnterMove(editor, event) : CellEditorSupport.getArrowMove(editor, event);
			if (move !== null) {
				Event.preventDefault(event);
				CellEditorSupport.moveFrom(editor, move);
			}
		},

		/**
		 * Enter that just picked a suggestion keeps the cell, Shift+Enter breaks the line of a text area.
		 */
		getEnterMove: function CellEditorSupport_getEnterMove(editor, event) {
			return (editor.pickedOnKey === true || (editor.textarea && event.shiftKey)) ? null : MOVE_DOWN;
		},

		/**
		 * Gives the move an arrow key asks for, null when the key belongs to the editor: a
		 * selection being extended, the suggestions of an autocomplete (the down arrow opens
		 * them), a drop-down or radio buttons, or a caret that can still move in the text.
		 */
		getArrowMove: function CellEditorSupport_getArrowMove(editor, event) {
			var move = CellNavigation.getArrowMove(event.keyCode), input = editor.textbox || editor.textarea,
				vertical = move === MOVE_UP || move === MOVE_DOWN;
			if (move === null || event.shiftKey || event.ctrlKey || event.altKey || event.metaKey) {
				return null;
			}
			if (editor.autoComplete && vertical && (editor.listWasOpen === true || move === MOVE_DOWN)) {
				return null;
			}
			if (!input) {
				return editor.calendar ? move : null;
			}
			return CellEditorSupport.isCaretAtEdge(editor, input, move) ? move : null;
		},

		/**
		 * Tells whether the caret cannot go further in the direction of a move: the text is
		 * still selected as the editor opened it, or the caret sits on the edge the move leaves by.
		 */
		isCaretAtEdge: function CellEditorSupport_isCaretAtEdge(editor, input, move) {
			var value = input.value, start = input.selectionStart, end = input.selectionEnd;
			if (start === 0 && end === value.length && value === editor.shownText) {
				return true;
			}
			if (move === MOVE_LEFT) {
				return end === 0;
			}
			if (move === MOVE_RIGHT) {
				return start === value.length;
			}
			if (!editor.textarea) {
				return true;
			}
			return move === MOVE_UP ? value.substring(0, start).indexOf(LINE_BREAK) === -1 : value.indexOf(LINE_BREAK, end) === -1;
		},

		/**
		 * Ends the edit and edits the cell a move leads to.
		 */
		moveFrom: function CellEditorSupport_moveFrom(editor, move) {
			if (CellEditorSupport.leave(editor)) {
				CellEditorSupport.editNeighbour(editor, move);
			}
		},

		/**
		 * Ends the edit before moving to another cell: a typed value is saved, the other
		 * editors already save on change and are only closed.
		 *
		 * @return {boolean} false when the caller must not move to another cell: the value is invalid
		 *         and the editor stays open, or the grid took the edit over (next mandatory cell of a
		 *         blank row, create dialog)
		 */
		leave: function CellEditorSupport_leave(editor) {
			if (editor.textbox || editor.textarea) {
				return editor.save() !== false;
			}
			editor.cancel();
			return true;
		},

		/**
		 * Tells whether a text editor still holds the text it opened with.
		 */
		isUntouched: function CellEditorSupport_isUntouched(editor, inputValue) {
			return (editor.textbox != null || editor.textarea != null) && YAHOO.lang.isString(inputValue) && inputValue === editor.shownInput;
		},

		insertAtCaret: function CellEditorSupport_insertAtCaret(textarea, text) {
			var start = textarea.selectionStart, value = textarea.value;
			textarea.value = value.substring(0, start) + text + value.substring(textarea.selectionEnd);
			textarea.selectionStart = textarea.selectionEnd = start + text.length;
		},

		/**
		 * Edits the editable cell a move leads to, if any. The cell is looked up from the
		 * record: the row of the editor may have been redrawn since it opened.
		 */
		editNeighbour: function CellEditorSupport_editNeighbour(editor, move) {
			var dataTable = editor.getDataTable(), elTd = dataTable.getTdEl({ record: editor.getRecord(), column: editor.getColumn() }) || editor.getTdEl(),
				elCell = CellNavigation.findNeighbour(dataTable, elTd, move);
			if (elCell && CellEditorSupport.isExcel(editor)) {
				editor.grid.activateCell(elCell);
			} else if (elCell) {
				if (dataTable.get("selectionMode") === SINGLE_CELL_SELECTION) {
					dataTable.unselectAllCells();
					dataTable.selectCell(elCell);
				}
				dataTable.showCellEditor(elCell);
			}
		},

		/**
		 * Focuses an element without scrolling it into view.
		 */
		focusQuietly: function CellEditorSupport_focusQuietly(el) {
			YAHOO.lang.later(0, el, function() {
				try {
					el.focus({ preventScroll: true });
				} catch (e) {
					Alfresco.logger.debug("Element cannot take the focus: " + e);
				}
			});
		},

		/**
		 * Lays an editor of the Excel mode exactly over its cell. A text editor takes the box
		 * and the text styles of the cell; the other editors (calendar, radio buttons) open
		 * as a panel from the corner of the cell.
		 */
		fitToCell: function CellEditorSupport_fitToCell(editor) {
			var container = editor.getContainerEl(), elTd = editor.getTdEl(), box = elTd.getBoundingClientRect(), input = editor.textbox || editor.textarea;
			Dom.addClass(container, EXCEL_EDITOR_CLASS);
			container.style.left = (box.left + Dom.getDocumentScrollLeft()) + "px";
			container.style.top = (box.top + Dom.getDocumentScrollTop()) + "px";
			container.style.minWidth = box.width + "px";
			container.style.minHeight = box.height + "px";
			if (input) {
				container.style.width = box.width + "px";
				CellEditorSupport.copyCellStyle(elTd, input, box);
			} else {
				Dom.addClass(container, EXCEL_PANEL_EDITOR_CLASS);
			}
		},

		/**
		 * Gives the input of an editor the height, the text styles and the text offsets of its cell.
		 */
		copyCellStyle: function CellEditorSupport_copyCellStyle(elTd, input, box) {
			var liner = Dom.getFirstChild(elTd) || elTd, linerBox = liner.getBoundingClientRect(),
				padding = function(side) {
					return parseFloat(Dom.getStyle(liner, "padding" + side)) || 0;
				};
			for (var i = 0; i < CELL_TEXT_STYLES.length; i++) {
				Dom.setStyle(input, CELL_TEXT_STYLES[i], Dom.getStyle(liner, CELL_TEXT_STYLES[i]));
			}
			input.style.height = input.style.minHeight = box.height + "px";
			input.style.paddingLeft = CellEditorSupport.getTextIndent(liner, box, linerBox.left - box.left + padding("Left")) + "px";
			input.style.paddingRight = (box.right - linerBox.right + padding("Right")) + "px";
			input.style.paddingTop = input.style.paddingBottom = (linerBox.top - box.top + padding("Top")) + "px";
		},

		/**
		 * Left offset of the editor text: where the text of the cell starts, so that a tree cell
		 * keeps the indentation of its level and the room of its type icon, at most half the cell.
		 *
		 * @param liner {HTMLElement} the liner of the cell
		 * @param box {DOMRect} the box of the cell
		 * @param linerOffset {Number} the left offset of the liner content, used when the text does not start on the left
		 * @return {Number} the left padding of the editor, in pixels
		 */
		getTextIndent: function CellEditorSupport_getTextIndent(liner, box, linerOffset) {
			var textLeft = beCPG.util.contains(NOT_LEFT_TEXT_ALIGNS, Dom.getStyle(liner, "textAlign")) ? null : CellEditorSupport.getTextLeft(liner);
			if (textLeft === null) {
				return linerOffset;
			}
			return Math.max(linerOffset, Math.min(textLeft - box.left, box.width * MAX_TEXT_INDENT_RATIO));
		},

		/**
		 * @param el {HTMLElement} an element
		 * @return {Number} the left of the first visible text of the element in the viewport, null when it has no text
		 */
		getTextLeft: function CellEditorSupport_getTextLeft(el) {
			var walker = document.createTreeWalker(el, NodeFilter.SHOW_TEXT, null, false), range, node;
			while ((node = walker.nextNode()) !== null) {
				if (YAHOO.lang.trim(node.nodeValue) !== "") {
					range = document.createRange();
					range.selectNodeContents(node);
					return range.getBoundingClientRect().left;
				}
			}
			return null;
		}
	};

	/**
	 * Finds the cells the keyboard moves to: the next editable cell in a direction, skipping
	 * the cells that cannot be edited (no editor, hidden column, read only row such as the total row).
	 */
	var CellNavigation = {

		MOVE_LEFT: MOVE_LEFT,

		MOVE_RIGHT: MOVE_RIGHT,

		isEditable: function CellNavigation_isEditable(dataTable, elCell) {
			var column = elCell.nodeType === 1 ? dataTable.getColumn(elCell) : null, record = column ? dataTable.getRecord(elCell) : null;
			return column != null && column.editor != null && elCell.offsetWidth > 0 && record != null
				&& record.getData(PERMISSIONS_FIELD).userAccess.edit ? true : false;
		},

		/**
		 * @param dataTable {YAHOO.widget.DataTable} the table
		 * @param elTd {HTMLElement} the cell to move from
		 * @param move {String} left, up, right or down
		 * @return {HTMLElement} the next editable cell of the row or of the column, null when there is none
		 */
		findNeighbour: function CellNavigation_findNeighbour(dataTable, elTd, move) {
			var horizontal = move === MOVE_LEFT || move === MOVE_RIGHT, backwards = move === MOVE_LEFT || move === MOVE_UP,
				el = horizontal ? elTd : elTd.parentNode, elCell;
			el = backwards ? el.previousSibling : el.nextSibling;
			while (el) {
				elCell = horizontal ? el : (el.cells ? el.cells[elTd.cellIndex] : null);
				if (elCell && CellNavigation.isEditable(dataTable, elCell)) {
					return elCell;
				}
				el = backwards ? el.previousSibling : el.nextSibling;
			}
			return null;
		},

		/**
		 * @param keyCode {number} the code of a key
		 * @return {String} the move an arrow key asks for, null for any other key
		 */
		getArrowMove: function CellNavigation_getArrowMove(keyCode) {
			return ARROW_MOVES.hasOwnProperty(keyCode) ? ARROW_MOVES[keyCode] : null;
		}
	};

	/**
	 * Shows a cell of a blank row of the Excel mode. The row holds no item yet: its pending
	 * values are shown as plain text, the renderers of the columns expect an item. The
	 * mandatory cells still to fill before the row becomes an item are marked.
	 */
	var formatBlankRowCell = function(datagrid, elCell, oRecord, oColumn) {
		var data = oRecord.getData(ITEM_DATA_FIELD)[oColumn.key], entries = data == null ? [] : (YAHOO.lang.isArray(data) ? data : [data]), labels = [];
		for (var i = 0; i < entries.length; i++) {
			labels.push($html(entries[i].displayValue));
		}
		elCell.innerHTML = labels.join(VALUE_SEPARATOR + " ");
		Dom[datagrid.isMissingMandatoryCell(oRecord, oColumn) ? "addClass" : "removeClass"](elCell.parentNode, MISSING_MANDATORY_CLASS);
	};

	/**
	 * Cell editor of the Excel mode: an autocomplete typed straight into the cell, for an
	 * association or a list of values. A single value is saved as soon as it is picked; several
	 * values are gathered as removable chips and saved with Enter, Tab or a click outside the editor.
	 *
	 * The suggestions come from an autocomplete URL or, for a list constraint, from the allowed
	 * values: the editor then opens its list straight away, as a drop-down would.
	 *
	 * @param oConfigs {Object} dsUrl (autocomplete URL) or listOptions (allowed values, as value and name),
	 *           multiple (several values allowed)
	 * @constructor
	 */
	beCPG.widget = beCPG.widget || {};
	beCPG.widget.AutoCompleteCellEditor = function(oConfigs) {
		oConfigs = oConfigs || {};
		this._sId = this._sId || Dom.generateId(null, AUTOCOMPLETE_EDITOR_ID_PREFIX);
		beCPG.widget.AutoCompleteCellEditor.superclass.constructor.call(this, AUTOCOMPLETE_EDITOR_TYPE, oConfigs);
	};

	YAHOO.lang.extend(beCPG.widget.AutoCompleteCellEditor, YAHOO.widget.BaseCellEditor, {

		dsUrl: null,

		listOptions: null,

		multiple: false,

		selection: null,

		renderForm: function AutoCompleteCellEditor_renderForm() {
			var container = this.getContainerEl();
			Dom.addClass(container, AUTOCOMPLETE_EDITOR_CLASS);

			this.basket = container.appendChild(document.createElement("div"));
			this.basket.className = BASKET_CLASS;

			if (this.listOptions != null) {
				Dom.addClass(container, LIST_EDITOR_CLASS);
			}

			this.fieldEl = container.appendChild(document.createElement("div"));
			this.fieldEl.className = FIELD_CLASS;
			this.textbox = this.fieldEl.appendChild(document.createElement("input"));
			this.textbox.type = "text";
			this.textbox.className = INPUT_CLASS;
			this.toggle = this.fieldEl.appendChild(document.createElement("a"));
			this.toggle.className = TOGGLE_CLASS;
			this.toggle.href = TOGGLE_HREF;
			this.toggle.tabIndex = -1;
			this.results = this.fieldEl.appendChild(document.createElement("div"));
			this.results.className = RESULTS_CLASS;

			// Registered ahead of the autocomplete, which closes its list while handling the key
			Event.on(this.textbox, "keydown", this._beforeAutoCompleteKey, this, true);
			this.autoComplete = this._createAutoComplete();
			Event.on(this.basket, "click", this._onBasketClick, this, true);
			Event.on(this.toggle, "mousedown", this._onToggleMouseDown, this, true);
			Event.on(this.toggle, "click", Event.preventDefault);
			Event.on(this.textbox, "keypress", this._onKeyPress, this, true);
			Event.on(this.textbox, "keydown", this._onKeyDown, this, true);
			Event.on(this.textbox, "keyup", this._onKeyUp, this, true);

			if (this.disableBtns) {
				this.handleDisabledBtns();
			}
		},

		_createRemoteDataSource: function AutoCompleteCellEditor__createRemoteDataSource() {
			var dataSource = new YAHOO.util.XHRDataSource(this.dsUrl);
			dataSource.responseType = YAHOO.util.XHRDataSource.TYPE_JSON;
			dataSource.responseSchema = { resultsList: "result", fields: SUGGESTION_FIELDS };
			return dataSource;
		},

		_createListDataSource: function AutoCompleteCellEditor__createListDataSource() {
			var listOptions = this.listOptions, dataSource = new YAHOO.util.FunctionDataSource(function(sQuery) {
				return filterListOptions(listOptions, decodeURIComponent(sQuery));
			});
			dataSource.responseType = YAHOO.util.DataSource.TYPE_JSARRAY;
			dataSource.responseSchema = { fields: SUGGESTION_FIELDS };
			return dataSource;
		},

		_createAutoComplete: function AutoCompleteCellEditor__createAutoComplete() {
			var me = this, isList = this.listOptions != null, separator = (isList || this.dsUrl.indexOf("?") > 0) ? "&" : "?",
				dataSource = isList ? this._createListDataSource() : this._createRemoteDataSource();

			var autoComplete = new YAHOO.widget.AutoComplete(this.textbox, this.results, dataSource);
			autoComplete.queryDelay = isList ? 0 : 0.3;
			autoComplete.minQueryLength = 0;
			autoComplete.maxResultsDisplayed = isList ? Math.max(this.listOptions.length, 1) : 15;
			autoComplete.forceSelection = false;
			autoComplete.applyLocalFilter = false;
			// A list opens by itself: Enter must not pick its first value before the user moved in it
			autoComplete.autoHighlight = !isList;
			autoComplete.generateRequest = function(sQuery) {
				return isList ? sQuery : separator + "q=" + sQuery + "&page=1";
			};
			autoComplete.formatResult = function(oResultData) {
				return "<span class=\"" + $html(oResultData[2] || "") + "\">" + $html(oResultData[1]) + "</span>";
			};
			autoComplete.itemSelectEvent.subscribe(function(sType, aArgs) {
				me.pick({ value: aArgs[2][0], displayValue: aArgs[2][1] });
			});
			this._showLoadingOf(autoComplete);
			return autoComplete;
		},

		/**
		 * Shows a loading indicator in the field for as long as suggestions are being fetched.
		 */
		_showLoadingOf: function AutoCompleteCellEditor__showLoadingOf(autoComplete) {
			var fieldEl = this.fieldEl, stopLoading = function() {
				Dom.removeClass(fieldEl, LOADING_CLASS);
			};
			autoComplete.dataRequestEvent.subscribe(function() {
				Dom.addClass(fieldEl, LOADING_CLASS);
			});
			autoComplete.dataReturnEvent.subscribe(stopLoading);
			autoComplete.dataErrorEvent.subscribe(stopLoading);
		},

		/**
		 * Tells whether the text was typed by the user, as opposed to the label of the current value.
		 */
		_isTextTyped: function AutoCompleteCellEditor__isTextTyped() {
			var text = YAHOO.lang.trim(this.textbox.value);
			if (text === "") {
				return false;
			}
			return this.multiple || this.selection.length === 0 || text !== this.selection[0].displayValue;
		},

		/**
		 * Opens the suggestions without typing: the ones matching the typed text, every value otherwise.
		 */
		openSuggestions: function AutoCompleteCellEditor_openSuggestions() {
			this.textBeforeSuggestions = this.textbox.value;
			this.autoComplete.sendQuery(this._isTextTyped() ? this.textbox.value : ALL_VALUES_QUERY);
		},

		/**
		 * Opens or closes the suggestions from the arrow of the field. The mouse press is
		 * swallowed so that the field keeps the focus: losing it would save and close the editor.
		 */
		_onToggleMouseDown: function AutoCompleteCellEditor__onToggleMouseDown(event) {
			Event.stopEvent(event);
			if (this.autoComplete.isContainerOpen()) {
				this.autoComplete.collapseContainer();
			} else {
				this.openSuggestions();
			}
		},

		/**
		 * Remembers what the suggestions looked like when a key went down: the grid keys of
		 * the Excel mode leave the arrows and Enter to an open list, and to a pick made by the key.
		 */
		_beforeAutoCompleteKey: function AutoCompleteCellEditor__beforeAutoCompleteKey() {
			this.listWasOpen = this.autoComplete != null && this.autoComplete.isContainerOpen();
			this.pickedOnKey = false;
		},

		_onKeyDown: function AutoCompleteCellEditor__onKeyDown(event) {
			if (event.keyCode === KEY_DOWN && !this.autoComplete.isContainerOpen()) {
				Event.preventDefault(event);
				this.openSuggestions();
			}
		},

		/**
		 * Moving up out of the suggestions makes the autocomplete write its query back in the
		 * field: the query for every value is not a text the user typed.
		 */
		_onKeyUp: function AutoCompleteCellEditor__onKeyUp(event) {
			if (event.keyCode === KEY_UP && this.textbox.value === ALL_VALUES_QUERY) {
				this.textbox.value = this.textBeforeSuggestions || "";
			}
		},

		/**
		 * Takes the picked suggestion: replaces the value and saves, or adds a chip.
		 */
		pick: function AutoCompleteCellEditor_pick(item) {
			this.pickedOnKey = true;
			if (!this.multiple) {
				var isEmptyChoice = item.value === NO_VALUE;
				this.selection = isEmptyChoice ? [] : [item];
				this.textbox.value = isEmptyChoice ? NO_VALUE : item.displayValue;
				this.save();
				return;
			}
			if (this._indexOf(item.value) < 0) {
				this.selection.push(item);
			}
			this.textbox.value = "";
			this._renderBasket();
			this.textbox.focus();
		},

		_indexOf: function AutoCompleteCellEditor__indexOf(value) {
			for (var i = 0; i < this.selection.length; i++) {
				if (this.selection[i].value === value) {
					return i;
				}
			}
			return -1;
		},

		_renderBasket: function AutoCompleteCellEditor__renderBasket() {
			var html = "";
			for (var i = 0; this.multiple && i < this.selection.length; i++) {
				html += "<span class=\"" + CHIP_CLASS + "\">" + $html(this.selection[i].displayValue)
					+ "<a href=\"#\" class=\"" + CHIP_REMOVE_CLASS + "\" " + CHIP_INDEX_ATTRIBUTE + "=\"" + i + "\">&#215;</a></span>";
			}
			this.basket.innerHTML = html;
		},

		_onBasketClick: function AutoCompleteCellEditor__onBasketClick(event) {
			var target = Event.getTarget(event);
			if (Dom.hasClass(target, CHIP_REMOVE_CLASS)) {
				Event.stopEvent(event);
				this.selection.splice(parseInt(target.getAttribute(CHIP_INDEX_ATTRIBUTE), 10), 1);
				this._renderBasket();
			}
		},

		_onKeyPress: function AutoCompleteCellEditor__onKeyPress(event) {
			if (event.keyCode === KEY_ENTER && !this.autoComplete.isContainerOpen()) {
				Event.preventDefault(event);
				this.save();
			}
		},

		handleDisabledBtns: function AutoCompleteCellEditor_handleDisabledBtns() {
			// Saving on blur is left to the DataTable editorBlurEvent
		},

		doAfterRender: function AutoCompleteCellEditor_doAfterRender() {
			CellEditorSupport.listenToKeys(this);
		},

		move: function AutoCompleteCellEditor_move() {
			this.textbox.style.width = Math.max(this.getTdEl().offsetWidth, this.listOptions != null ? MIN_LIST_EDITOR_WIDTH : MIN_EDITOR_WIDTH) + "px";
			beCPG.widget.AutoCompleteCellEditor.superclass.move.call(this);
		},

		resetForm: function AutoCompleteCellEditor_resetForm() {
			this.selection = (this.value || []).slice(0);
			this.textbox.value = (!this.multiple && this.selection.length > 0) ? this.selection[0].displayValue : "";
			this.textBeforeSuggestions = this.textbox.value;
			Dom.removeClass(this.fieldEl, LOADING_CLASS);
			this._renderBasket();
		},

		focus: function AutoCompleteCellEditor_focus() {
			// Deferred like the DataTable own focus calls, which would otherwise take the focus back
			this.getDataTable()._focusEl(this.textbox);
			this.textbox.select();
			if (this.listOptions != null) {
				YAHOO.lang.later(LIST_OPEN_DELAY, this, this._openList, this.editSession);
			}
		},

		_openList: function AutoCompleteCellEditor__openList(session) {
			if (this.isActive && this.editSession === session && !this.autoComplete.isContainerOpen()) {
				this.openSuggestions();
			}
		},

		/**
		 * The values to save. A single value whose text was emptied is cleared; a text that was
		 * typed without picking a suggestion leaves the value as it was.
		 */
		getInputValue: function AutoCompleteCellEditor_getInputValue() {
			if (!this.multiple && YAHOO.lang.trim(this.textbox.value) === "") {
				return [];
			}
			return this.selection;
		}
	});

	YAHOO.lang.augmentObject(beCPG.widget.AutoCompleteCellEditor, YAHOO.widget.BaseCellEditor);

	beCPG.module.EntityDataGridConstants = GridConstants;

	beCPG.module.EntityDataGridCellNavigation = CellNavigation;

	/**
	 * Entity DataGrid Renderers constructor.
	 * 
	 * @param htmlId
	 *           {String} The HTML id of the parent element
	 * @return {beCPG.component.EntityDataGridRenderers} The new
	 *         EntityDataGridRenderers instance
	 * @constructor
	 */
	beCPG.module.EntityDataGridRenderers = function() {

		// Initialise prototype properties
		this.renderers = {};

		this._setupColumnRenderers();

		// Renderers
		Bubbling.on("registerDataGridRenderer", this.onRegisterRenderer, this);

		return this;
	};

	/**
	 * Augment prototype with main class implementation, ensuring overwrite is
	 * enabled
	 */
	YAHOO.lang.augmentObject(beCPG.module.EntityDataGridRenderers.prototype, {

		/**
		  * Registered metadata renderers. Register new renderers via
		  * registerRenderer() or "registerRenderer" bubbling event
		  * 
		  * @property renderers
		  * @type object
		  */
		renderers: null,

		/**
		  * Register a metadata renderer via Bubbling event
		  * 
		  * @method onRegisterRenderer
		  * @param layer
		  *           {object} Event fired (unused)
		  * @param args
		  *           {array} Event parameters (property name, rendering function)
		  */
		onRegisterRenderer: function EntityDataGridRenderers_onRegisterRenderer(layer, args) {
			var obj = args[1];
			if (obj && $isValueSet(obj.propertyName) && $isValueSet(obj.renderer)) {
				this.registerRenderer(obj.propertyName, obj.renderer);
			} else {
				Alfresco.logger.error("EntityDataGridRenderers_onRegisterRenderer: Custom renderer registion invalid: "
					+ obj);
			}
		},

		/**
		  * Register a metadata renderer
		  * 
		  * @method registerRenderer
		  * @param propertyName
		  *           {string} Property name to attach this renderer to
		  * @param renderer
		  *           {function} Rendering function
		  * @return {boolean} Success status of registration
		  */
		registerRenderer: function EntityDataGridRenderers_registerRenderer(propertyName, renderer) {
			if ($isValueSet(propertyName) && $isValueSet(renderer)) {
				if (propertyName instanceof Array) {
					for (var i in propertyName) {
						this.renderers[propertyName[i]] = renderer;
					}

				} else {
					this.renderers[propertyName] = renderer;
				}
				return true;
			}
			return false;
		},

		/**
		  * Configure standard column renderers
		  * 
		  * @method _setupMetadataRenderers
		  */
		_setupColumnRenderers: function EntityDataGridRenderers__setupMetadataRenderers() {


			/**
			  * Person
			  */
			this.registerRenderer("cm:person", function(oRecord, data, label, scope) {
				return '<span class="person">' + $userProfile(data.metadata, data.displayValue) + '</span>';
			});

			/**
			  * Boolean
			  */
			this.registerRenderer("boolean", function(oRecord, data, label, scope) {

				if (typeof data.value === 'undefined' || data.value === null || data.value === "") {
					return "";
				}

				var booleanValueTrue = scope.msg("data.boolean.true");
				var booleanValueFalse = scope.msg("data.boolean.false");
				return $html(data.value === true || data.value === "true" ? booleanValueTrue : booleanValueFalse);
			});

			/**
			  * Dates follow the date pattern of the user locale, as in the property form: the
			  * repository formats them with one pattern whatever the locale
			  */
			var createDateRenderer = function(dateFormatMsgKey) {
				return function(oRecord, data, label, scope, z, zz, elCell, oColumn) {
					var date = data.value != null && data.value !== "" ? Alfresco.util.fromISO8601(data.value) : null;
					var displayValue = date != null ? Alfresco.util.formatDate(date, scope.msg(dateFormatMsgKey)) : data.displayValue;

					if (oColumn != null && oColumn.tooltip) {
						return beCPG.util.createTextTooltip(displayValue, oColumn.tooltip);
					}
					return $html(displayValue);
				};
			};

			this.registerRenderer(["date", "datetime_cm:from", "datetime_cm:to"], createDateRenderer("date-format.defaultDateOnly"));

			this.registerRenderer("datetime", createDateRenderer("date-format.default"));

			/**
			  * Authority container
			  */
			this.registerRenderer("cm:authoritycontainer", function(oRecord, data, label, scope) {
				return '<span class="userGroup">' + $html(data.displayValue) + '</span>';
			});

			/**
			  * Content
			  */
			this.registerRenderer(["cm:content", "cm:cmobject", "cm:folder"], function(oRecord, data, label, scope) {
				var url = scope._buildCellUrl(data);
				var html = '<a href="' + url + '">';
				html += '<img src="'
					+ Alfresco.constants.URL_RESCONTEXT
					+ 'components/images/filetypes/'
					+ Alfresco.util.getFileIcon(data.displayValue, (data.metadata == "container" ? 'cm:folder' : null),
						16) + '" width="16" alt="' + $html(data.displayValue) + '" title="' + $html(data.displayValue)
					+ '" />';
				html += ' ' + $html(data.displayValue) + '</a>';
				return html;
			});

			this.registerRenderer(["content_cm:content"], function(oRecord, data, label, scope, z, zz, elCell, oColumn) {
				var nodeRef = new Alfresco.util.NodeRef(oRecord.getData("nodeRef"));

				oColumn.width = 100;

				YAHOO.util.Dom.setStyle(elCell, "width", oColumn.width + "px");
				YAHOO.util.Dom.setStyle(elCell.parentNode, "width", oColumn.width + "px");


				return '<span class="thumbnail"><img src="' + Alfresco.constants.PROXY_URI + 'api/node/' + nodeRef.uri
					+ '/content/thumbnails/doclib?c=queue&ph=true&timestamp=' + (new Date()).getTime() + '"  /></span>';

			});

			this.registerRenderer(
			    ["bcpg:httpLink1", "bcpg:httpLink2", "bcpg:httpLink3", "bcpg:httpLink4", "bcpg:httpLink5"],
			    function(oRecord, data, label, scope, z, zz, elCell, oColumn) {
			        var regex = /"([^"]+)":(https?:\/\/[^\s]+)|(?:https?:\/\/[^\s]+)/;

			        // Check if data.value exists and is not empty
			        if (typeof data.value === 'undefined' || data.value === null || data.value === "") {
			            return "";
			        }

			        var match = regex.exec(data.value);
			        var ret = Alfresco.util.encodeHTML(data.value);

			        if (match) {
			            var anchorText = "";
			            var href = "";

			            if (match[1] && match[2]) {
			                // If it's a markdown-style link
			                anchorText = match[1];  // Label
			                href = match[2];        // URL
			            } else {
			                // For a simple URL match
			                anchorText = match[0];
			                href = match[0];
			            }
			            ret = '<span class="link"><a href="' + Alfresco.util.encodeHTML(href) + '" target="_blank" rel="noopener noreferrer">' + Alfresco.util.encodeHTML(anchorText) + ' </a></span>';
			        }

			        return ret;
			    }
			);



		},

		/**
		  * Return data type-specific formatter
		  * 
		  * @method getCellFormatter
		  * @return {function} Function to render read-only value
		  */
		getCellFormatter: function EntityDataGridRenderers_getCellFormatter(datagrid) {
			var scope = this;
			/**
			  * Data Type custom formatter beCPG 
			  * beCPG objects
			  * 
			  * @method renderCellDataType
			  * @param elCell
			  *           {object}
			  * @param oRecord
			  *           {object}
			  * @param oColumn
			  *           {object}
			  * @param oData
			  *           {object|string}
			  */
			return function EntityDataGridRenderers_renderCellDataType(elCell, oRecord, oColumn, oData) {
				var html = "";

				// Populate potentially missing parameters
				if (!oRecord) {
					oRecord = this.getRecord(elCell);
				}
				if (!oColumn) {
					oColumn = this.getColumn(elCell.parentNode.cellIndex);
				}



				if (oRecord && oColumn) {

					var columnKey = oColumn.key;
					var nestedColumnKey = null;
					if (columnKey != null && columnKey.indexOf("nested_") == 0) {
						columnKey = oColumn.key.split("|")[0].replace("nested_", "");
						nestedColumnKey = oColumn.key.split("|")[1];
					}

					if (isBlankRow(datagrid, oRecord)) {
						formatBlankRowCell(datagrid, elCell, oRecord, oColumn);
						return;
					}
					if (elCell.parentNode.className.indexOf(MISSING_MANDATORY_CLASS) > -1) {
						Dom.removeClass(elCell.parentNode, MISSING_MANDATORY_CLASS);
					}

					if (!oData && oRecord.getData("itemData")) {
						oData = oRecord.getData("itemData")[columnKey];

						if (nestedColumnKey != null && oData) {
							if (YAHOO.lang.isArray(oData) && oData.length > 0 &&  oData[0] && oData[0].itemData) {
								oData = oData[0].itemData[nestedColumnKey];
							} else if (oData.itemData) {
								oData = oData.itemData[nestedColumnKey];
							}
						}
					}

					if (oData) {

						var datalistColumn = datagrid.datalistColumns[columnKey];
						if (nestedColumnKey != null && datalistColumn) {
							for (var j = 0; j < datalistColumn.columns.length; j++) {
								var nestedColumn = datalistColumn.columns[j];
								if (((nestedColumn.type == "property" ? "prop"
									: "assoc") + "_" + nestedColumn.name.replace(":", "_")) == nestedColumnKey) {
									datalistColumn = nestedColumn;
									break;
								}
							}
						}

						if (datalistColumn) {
							var isArray = YAHOO.lang.isArray(oData);
							oData = isArray ? oData : [oData];


							if (isArray) {
								html += "<ul>";
							}

							for (var i = 0, ii = oData.length, data; i < ii; i++) {
								data = oData[i];


								var p_type = datalistColumn.dataType, p_label = datalistColumn.name;

								var ret = "";
								try {
									if (scope.renderers.hasOwnProperty(p_type + "_" + p_label)
										&& typeof scope.renderers[p_type + "_" + p_label] === "function") {
										ret = scope.renderers[p_type + "_" + p_label].call(scope, oRecord, data, p_label,
											datagrid, i, ii, elCell, oColumn);
									} else if (scope.renderers.hasOwnProperty(p_label)
										&& typeof scope.renderers[p_label] === "function") {
										ret = scope.renderers[p_label].call(scope, oRecord, data, p_label, datagrid, i, ii, elCell, oColumn);
									} else if (scope.renderers.hasOwnProperty(p_type)
										&& typeof scope.renderers[p_type] === "function") {
										ret = scope.renderers[p_type].call(scope, oRecord, data, p_label, datagrid, i, ii, elCell, oColumn);
									} else {

										if (oColumn.numberFormat && data.value != null) {
											ret = beCPG.util.formatNumber(oColumn.numberFormat, data.value);
										} else {
											if (oColumn.tooltip) {
												ret = beCPG.util.createTextTooltip(data.displayValue, oColumn.tooltip);
											} else {
												ret = $links($html(data.displayValue));
											}
										}
									}
								} catch (e) {
									console.log("Error in column renderer:" + p_type + " - " + p_label + " error " + e);
								}

								if (isArray) {
									if (ret != null && ret.length > 0) {
										html += "<li>" + ret + "</li>";
									}
								} else {
									html += ret;
								}

							}

							if (isArray) {
								html += "</ul>";
							}

						}
					}
				}

				elCell.innerHTML = html;
			};
		},

		/**
		 * Tells whether a column is edited with an autocomplete inside the cell. Only in Excel
		 * mode, where the columns come with their form control, and only for the fields whose
		 * form control already is an autocomplete.
		 *
		 * @method isAutoCompleteColumn
		 * @param scope {beCPG.module.EntityDataGrid} the grid
		 * @param column {Object} the column description
		 * @return {boolean} true when the cell editor is an autocomplete
		 */
		isAutoCompleteColumn: function EntityDataGridRenderers_isAutoCompleteColumn(scope, column) {
			if (!YAHOO.widget.AutoComplete || !isExcelMode(scope)) {
				return false;
			}
			var control = column.control;
			if (!control || !control.template || !AUTOCOMPLETE_TEMPLATE_PATTERN.test(control.template)) {
				return false;
			}
			return column.type == ASSOCIATION_TYPE || (control.params != null && control.params.ds != null);
		},

		/**
		 * Builds the autocomplete URL of a column, as the form controls do.
		 *
		 * @method getAutoCompleteUrl
		 * @param scope {beCPG.module.EntityDataGrid} the grid
		 * @param column {Object} the column description
		 * @return {string} the autocomplete URL
		 */
		getAutoCompleteUrl: function EntityDataGridRenderers_getAutoCompleteUrl(scope, column) {
			var params = column.control.params || {}, ds = params.ds || (DEFAULT_ASSOCIATION_DS + column.dataType);
			if (scope.options.entityNodeRef) {
				ds += (ds.indexOf("?") > 0 ? "&" : "?") + "entityNodeRef=" + encodeURIComponent(scope.options.entityNodeRef);
			}
			if (params.excludeSources === "true") {
				ds += (ds.indexOf("?") > 0 ? "&" : "?") + "excludeSources=true";
			}
			return Alfresco.constants.PROXY_URI + ds;
		},

		/**
		 * Creates the Excel mode editor of an association, of a list of values served by an
		 * autocomplete, or of a list constraint whose allowed values are known.
		 *
		 * @method createAutoCompleteCellEditor
		 * @param scope {beCPG.module.EntityDataGrid} the grid
		 * @param column {Object} the column description
		 * @param settings {Object} saveFieldUrl (URL saving one property), listOptions (allowed values of a
		 *           list constraint, absent for an autocomplete)
		 * @return {beCPG.widget.AutoCompleteCellEditor} the editor
		 */
		createAutoCompleteCellEditor: function EntityDataGridRenderers_createAutoCompleteCellEditor(scope, column, settings) {
			var isAssociation = column.type == ASSOCIATION_TYPE, params = (column.control != null && column.control.params) || {},
				listOptions = settings.listOptions || null, saveFieldUrl = settings.saveFieldUrl,
				multiple = isAssociation ? (params.multipleSelectMode === "true" || column.endpointMany === true) : (column.repeating === true || params.multiple === "true");

			var editor = new beCPG.widget.AutoCompleteCellEditor({
				dsUrl: listOptions != null ? null : this.getAutoCompleteUrl(scope, column),
				listOptions: listOptions,
				multiple: multiple,
				disableBtns: true
			});

			// The repository hands the values of a multiple list constraint as one comma separated text
			var readListValue = function(value) {
				var codes = YAHOO.lang.isArray(value) ? value : (multiple ? String(value).split(VALUE_SEPARATOR) : [value]), items = [];
				for (var i = 0; i < codes.length; i++) {
					items.push(toListSelection(listOptions, codes[i]));
				}
				return items;
			};

			var readSelection = function(oData) {
				var entries = YAHOO.lang.isArray(oData) ? oData : [oData], values = [];
				for (var i = 0; i < entries.length; i++) {
					if (entries[i] && entries[i].value != null && entries[i].value !== "") {
						values = values.concat(listOptions != null ? readListValue(entries[i].value)
							: [{ value: entries[i].value, displayValue: entries[i].displayValue != null ? entries[i].displayValue : entries[i].value }]);
					}
				}
				return values;
			};

			editor.attach = function(oDataTable, elCell) {
				var elTd = oDataTable.getTdEl(elCell), oColumn = elTd ? oDataTable.getColumn(elTd) : null, oRecord = elTd ? oDataTable.getRecord(elTd) : null;
				if (!oColumn || !oRecord || !oRecord.getData().permissions.userAccess.edit) {
					return false;
				}
				editor._oDataTable = oDataTable;
				editor._elTd = elTd;
				editor._oColumn = oColumn;
				editor._oRecord = oRecord;

				editor.value = readSelection(oRecord.getData("itemData")[oColumn.getField()]);
				CellEditorSupport.startSession(editor);
				return true;
			};

			var valuesOf = function(items) {
				var values = [];
				for (var i = 0; i < items.length; i++) {
					values.push(items[i].value);
				}
				return values;
			};

			var without = function(values, excluded) {
				var kept = [];
				for (var i = 0; i < values.length; i++) {
					if (!beCPG.util.contains(excluded, values[i])) {
						kept.push(values[i]);
					}
				}
				return kept;
			};

			editor.save = function() {
				if (!this.isActive || CellEditorSupport.isSaving(this)) {
					return this.isActive;
				}

				var oSelf = this, session = this.editSession, record = this.getRecord(), curCol = this.getColumn(), newValues = valuesOf(this.getInputValue()),
					oldValues = valuesOf(this.value || []), added = without(newValues, oldValues), removed = without(oldValues, newValues);

				if ((added.length === 0 && removed.length === 0) || (column.mandatory && newValues.length === 0)) {
					this.cancel();
					return true;
				}

				if (isBlankRow(scope, record)) {
					var formData = {};
					formData[isAssociation ? column.formsName + ADDED_SUFFIX : column.formsName] = newValues.join(VALUE_SEPARATOR);
					var cell = this.getInputValue().slice(0);
					this._hide();
					return scope.saveBlankRowCell(record, { column: curCol, formData: formData, cell: cell });
				}

				var request = { successCallback: { fn: onSaved, scope: scope }, failureCallback: { fn: onFailed, scope: scope } };
				if (isAssociation) {
					request.url = Alfresco.constants.PROXY_URI
						+ YAHOO.lang.substitute(GridConstants.NODE_FORM_URL, { uri: new Alfresco.util.NodeRef(record.getData(NODE_REF_FIELD)).uri });
					request.dataObj = {};
					request.dataObj[column.formsName + ADDED_SUFFIX] = added.join(VALUE_SEPARATOR);
					request.dataObj[column.formsName + REMOVED_SUFFIX] = removed.join(VALUE_SEPARATOR);
				} else {
					// A column showing a property of another node is saved on that node, as the other editors do
					var nested = record.getData(curCol.getField()), isNested = nested != null && nested.itemNodeRef != null;
					request.url = saveFieldUrl;
					request.dataObj = { value: newValues.length > 0 ? newValues.join(VALUE_SEPARATOR) : null, field: isNested ? column.fieldRef : column.formsName,
						isMultiple: multiple, nodeRef: isNested ? nested.itemNodeRef : record.getData(NODE_REF_FIELD) };
				}

				function onSaved() {
					oSelf.unblock();
					if (CellEditorSupport.isOnSession(oSelf, session)) {
						oSelf._hide();
					}
					scope.reloadRecord(record, curCol);
				}

				function onFailed() {
					oSelf.unblock();
					if (CellEditorSupport.isOnSession(oSelf, session)) {
						oSelf.resetForm();
						oSelf.savingSession = null;
					}
					Alfresco.util.PopupManager.displayMessage({ text: scope.msg(GridConstants.SAVE_FAILURE_MSG) });
				}

				this.savingSession = session;
				CellEditorSupport.block(this);
				beCPG.util.incLockCount();
				Alfresco.util.Ajax.jsonPost(request);
				return true;
			};

			bindCellEditor(editor, scope);

			return editor;
		},

		/**
		 * Return data type-specific formatter
		 * 
		 * @method getCellFormatter
		 * @return {function} Function to render read-only value
		 */
		getCellEditor: function EntityDataGridRenderers__getCellEditor(scope, column, saveFieldUrl) {
			var editor = null, regexp = null;

			// Test permission
			if ((column.protectedField != null && column.protectedField) || (column.readOnly != null && column.readOnly)) {
				return null;
			}

			var repeating = column.repeating ? true : false;

			if (column.constraints != null) {
				for (var i in column.constraints) {

					switch (column.constraints[i].type) {
						case "REGEXP":
							regexp = column.constraints[i].parameters.expressions;
							break;
						case "LIST":
							var dropdownOptions = [];
							for (var j in column.constraints[i].parameters.allowedValues) {
								var val = column.constraints[i].parameters.allowedValues[j];
								if ((typeof val === 'string' || val instanceof String) && val.indexOf && val.indexOf("|") > -1) {
									val = val.split("|");
									if (val.length > 1) {
										dropdownOptions.push({ label: val[1], value: val[0] });
									} else {
										dropdownOptions.push(val[0]);
									}
								} else {
									dropdownOptions.push(val);
								}
							}
							if (YAHOO.widget.AutoComplete && isExcelMode(scope)) {
								return this.createAutoCompleteCellEditor(scope, column, { saveFieldUrl: saveFieldUrl, listOptions: toListOptions(dropdownOptions) });
							}
							if (column.repeating) {
								editor = new YAHOO.widget.CheckboxCellEditor({
									checkboxOptions: dropdownOptions,
									disableBtns: true
								});
							} else {
								editor = new YAHOO.widget.DropdownCellEditor({
									dropdownOptions: dropdownOptions,
									disableBtns: !(YAHOO.env.ua.ie > 0)
								});
							}
							break;
					}
				}

			}

			if (editor == null && this.isAutoCompleteColumn(scope, column)) {
				return this.createAutoCompleteCellEditor(scope, column, { saveFieldUrl: saveFieldUrl });
			}

			var dataType = column.dataType;
			if (dataType == null) {
				dataType = column.endpointType;
			}

			if (editor == null) {

				switch (dataType.toLowerCase()) {
					case "datetime":
					case "date":
						editor = new YAHOO.widget.DateCellEditor();
						// No buttons, a day is saved when it is picked. disableBtns stays false because
						// that is what makes the DataTable cancel on blur, instead of saving the day the
						// calendar preselects on an empty cell.
						editor.renderBtns = function() {
						};
						editor.renderForm = function() {
							// Calendar widget
							if (YAHOO.widget.Calendar) {
								var calContainer = this.getContainerEl().appendChild(document.createElement("div"));
								calContainer.id = this.getId() + "-dateContainer"; // Needed for Calendar constructor
								var calendar =
									new YAHOO.widget.Calendar(this.getId() + "-date",
										calContainer.id, this.calendarOptions);

								Alfresco.util.calI18nParams(calendar);

								calendar.render();
								calContainer.style.cssFloat = "none";

								// Bug 2528576
								calendar.hideEvent.subscribe(function() { this.cancel(); }, this, true);

								if (YAHOO.env.ua.ie) {
									var calFloatClearer = this.getContainerEl().appendChild(document.createElement("div"));
									calFloatClearer.style.clear = "both";
								}

								this.calendar = calendar;

								this.handleDisabledBtns();

							}
							else {
								YAHOO.log("Could not find YUI Calendar", "error", this.toString());
							}

						};

						break;
					case "boolean":
						if (YAHOO.widget.AutoComplete && isExcelMode(scope)) {
							return this.createAutoCompleteCellEditor(scope, column, { saveFieldUrl: saveFieldUrl, listOptions: toBooleanListOptions(scope, column) });
						}
						var booleanOptions = [{
							label: scope.msg("data.boolean.true"),
							value: true
						}, {
							label: scope.msg("data.boolean.false"),
							value: false
						}];
						if (!column.mandatory) {
							booleanOptions.push({
								label: scope.msg("data.boolean.empty"),
								value: ""
							});
						}
						editor = new YAHOO.widget.RadioCellEditor({
							radioOptions: booleanOptions,
							validator: function(oData) {
								if (!oData || oData.length < 1) {
									if (column.mandatory) {
										return undefined;
									}
									return null;
								}
								return oData;
							},
							disableBtns: true
						});
						editor.resetForm = function() {
							for (var i = 0, j = this.radios.length; i < j; i++) {
								var elRadio = this.radios[i];
								if (this.value === elRadio.value || this.value == null && elRadio.value == "") {
									elRadio.checked = true;
									return;
								}
							}
						};

						break;
					case "float":
					case "int":
					case "long":
					case "double":
						editor = new YAHOO.widget.TextboxCellEditor({
							validator: function(oData) {
								if (!oData || oData.length < 1) {
									if (column.mandatory) {
										return undefined;
									}
									return null;
								}

								//Convert to number
								try {
									var number = eval(oData.replace(/,/g, '.').replace(/[^-()\d/*+.eE]/g, ''));
								} catch (e) {
									return undefined;
								}

								// Validate
								if (YAHOO.lang.isNumber(number)) {
									return number;
								}

								return undefined;

							},
							disableBtns: true
						});
						editor.resetForm = resetDecimalForm;
						break;
					case "text":
					case "mltext":
						if (regexp == null) {
							editor = new YAHOO.widget.TextareaCellEditor({ disableBtns: true });
							editor.focus = function() {
								this.getDataTable()._focusEl(this.textarea);
								if (isExcelMode(scope)) {
									this.textarea.select();
								}
							};
							// The DataTable blur event is the only save on blur: the text area also loses
							// the focus when the editor hides, which would save a second time.
							editor.handleDisabledBtns = function() {
							};
						} else {
							editor = new YAHOO.widget.TextboxCellEditor({
								validator: function(oData) {
									if (oData.match(regexp)) {
										return oData;
									}
									return undefined;

								},
								disableBtns: true
							});

						}
						break;
					case "any":
						editor = new YAHOO.widget.TextboxCellEditor({
							validator: function(oData) {
								if (!oData || oData.length < 1) {
									if (column.mandatory) {
										return undefined;
									}
									return null;
								}

								//Convert to number
								try {
									if (!oData.match(/[a-zA-Z_]/)) {
										var number = eval(oData.replace(/,/g, '.').replace(/[^-()\d/*+.]/g, ''));

										// Validate
										if (YAHOO.lang.isNumber(number)) {
											return number;
										}
									}
								} catch (e) {
									return oData;
								}

								return oData;

							},
							disableBtns: true
						});
						break;

					default:
						return null;
				}

			}
			// Overide attach method
			/**
			 * Attach CellEditor for a new interaction.
			 * 
			 * @method attach
			 * @param oDataTable
			 *            {YAHOO.widget.DataTable} Associated
			 *            DataTable instance.
			 * @param elCell
			 *            {HTMLElement} Cell to edit.
			 */
			editor.attach = function(oDataTable, elCell) {
				var oColumn, oRecord, oData = null;

				// Validate
				if (oDataTable instanceof YAHOO.widget.DataTable) {

					editor._oDataTable = oDataTable;

					// Validate cell
					elCell = oDataTable.getTdEl(elCell);
					if (elCell) {
						editor._elTd = elCell;

						// Validate Column
						oColumn = oDataTable.getColumn(elCell);
						if (oColumn) {
							editor._oColumn = oColumn;

							// Validate Record
							oRecord = oDataTable.getRecord(elCell);
							editPermission = oRecord.getData().permissions.userAccess.edit;

							if (oRecord && editPermission) {
								editor._oRecord = oRecord;
								if (oData == null) {
									oData = oRecord.getData("itemData")[editor.getColumn().getField()];
								}
								var value = undefined;

								if (oRecord.getData(this.getColumn().getField()) != null) {
									oData = oRecord.getData(this.getColumn().getField());
								}
								oData = YAHOO.lang.isArray(oData) ? oData : [oData];
								if (oData[0]) {
									switch (dataType.toLowerCase()) {
										case "datetime":
											value = Alfresco.util.fromISO8601(oData[0].value);
											break;
										case "date":
											value = Alfresco.util.fromISO8601(oData[0].value);
											break;
										case "boolean":
											value = "" + oData[0].value;
											break;
										default:
											value = oData[0].value;
											break;
									}

									if (repeating && value != null && value.constructor !== Array) {
										value = value.split(",");
									}
								}
								editor.value = (value !== undefined) ? value : editor.defaultValue;
								CellEditorSupport.startSession(editor);
								return true;
							}
						}
					}
				}
			};

			/**
			 * Gives the text a value typed in a blank row is shown as, until the repository formats it.
			 */
			var toDisplayValue = function(cellEditor, inputValue, value) {
				if (cellEditor instanceof YAHOO.widget.DateCellEditor) {
					return Alfresco.util.formatDate(inputValue, scope.msg(DATE_DISPLAY_MSG));
				}
				if (cellEditor instanceof YAHOO.widget.RadioCellEditor) {
					return BOOLEAN_TRUE === value ? scope.msg(BOOLEAN_TRUE_MSG) : (BOOLEAN_FALSE === value ? scope.msg(BOOLEAN_FALSE_MSG) : "");
				}
				return value;
			};

			/**
			 * Hands a value typed in a blank row of the Excel mode to the grid, which keeps it
			 * until the row can become an item. An empty value only clears a value typed before.
			 */
			var saveInBlankRow = function(cellEditor, inputValue, value) {
				var formData = {}, record = cellEditor.getRecord(), curCol = cellEditor.getColumn(), isEmpty = value == null || value === "";
				if (isEmpty && record.getData(ITEM_DATA_FIELD)[curCol.key] == null) {
					cellEditor.cancel();
					return true;
				}
				formData[column.formsName || curCol.getField()] = isEmpty ? "" : value;
				cellEditor._hide();
				return scope.saveBlankRowCell(record, { column: curCol, formData: formData,
					cell: isEmpty ? null : { value: value, displayValue: toDisplayValue(cellEditor, inputValue, value) } });
			};

			/**
			 * Saves value of CellEditor and hides UI.
			 * 
			 * @method save
			 */
			editor.save = function() {
				// A calendar selects its day while the form is reset, before the edit starts
				if (!this.isActive || CellEditorSupport.isSaving(this)) {
					return this.isActive;
				}

				// Get new value
				var inputValue = this.getInputValue(), validValue = inputValue, oSelf = this, tmp = "", session = this.editSession,
					record = this.getRecord(), curCol = this.getColumn(), selectedLabel = null;

				if (CellEditorSupport.isUntouched(this, inputValue)) {
					this.cancel();
					return true;
				}

				// Validate new value
				if (this.validator) {
					validValue = this.validator.call(this.getDataTable(), inputValue, this.value, this);
					if (validValue === undefined) {
						if (this.resetInvalidData) {
							this.resetForm();
						}
						this.fireEvent("invalidDataEvent", {
							editor: this,
							oldData: this.value,
							newData: inputValue
						});
						return false;
					}
				}

				if (oSelf instanceof YAHOO.widget.DropdownCellEditor) {
					selectedLabel = oSelf.dropdown.options[oSelf.dropdown.selectedIndex].label;
				}

				if (oSelf instanceof YAHOO.widget.CheckboxCellEditor) {
					for (var i in validValue) {
						if (tmp.length > 0) {
							tmp += ",";
						}
						tmp += validValue[i];
					}
					validValue = tmp;
				}

				var finishSave = function(bSuccess, oNewValue) {
					var oOrigValue = oSelf.value, oDisplayValue, isOnSession = CellEditorSupport.isOnSession(oSelf, session);
					if (bSuccess) {
						// Update new value
						oDisplayValue = oNewValue;
						if (isOnSession) {
							oSelf.value = oNewValue;
						}

						if (oSelf instanceof YAHOO.widget.DateCellEditor) {
							oDisplayValue = Alfresco.util.formatDate(oNewValue, scope
								.msg("date-format.defaultDateOnly"));
							oNewValue = Alfresco.util.formatDate(oNewValue, "yyyy-mm-dd'T'HH:MM:ss");
						} else if (oSelf instanceof YAHOO.widget.RadioCellEditor) {

							oDisplayValue = "true" === oNewValue ? scope.msg("data.boolean.true") : ("false" === oNewValue ? scope.msg("data.boolean.false") : "");

						} else if (oSelf instanceof YAHOO.widget.DropdownCellEditor) {

							oDisplayValue = selectedLabel;

						} else if (oSelf instanceof YAHOO.widget.CheckboxCellEditor) {
							var values = oDisplayValue.split(",");
							var tmpDisplayValue = "";
							for (var val in values) {
								var allOptions = oSelf.checkboxOptions;
								for (var option in allOptions) {
									if (allOptions[option].value == values[val]) {
										if (tmpDisplayValue.length > 0) {
											tmpDisplayValue += ",";
										}
										tmpDisplayValue += allOptions[option].label;
									}
								}
							}
							oDisplayValue = tmpDisplayValue;
						}


						oSelf.getDataTable().updateCell(record, curCol, {
							value: oNewValue,
							displayValue: oDisplayValue
						});

						if (isOnSession) {
							oSelf._hide();
						}

						Bubbling.fire("dirtyDataTable", { "record": record, "column": curCol });

						if (typeof scope.refreshComputedTotal === "function") {
							scope.refreshComputedTotal(curCol.getField());
						}

						oSelf.fireEvent("saveEvent", {
							editor: oSelf,
							oldData: oOrigValue,
							newData: oNewValue
						});


					} else {
						if (isOnSession) {
							oSelf.resetForm();
							oSelf.savingSession = null;
						}
						oSelf.fireEvent("revertEvent", {
							editor: oSelf,
							oldData: oOrigValue,
							newData: oNewValue
						});
					}



					oSelf.unblock();
				};

				if (oSelf instanceof YAHOO.widget.DateCellEditor) {
					validValue = Alfresco.util.formatDate(validValue, DATE_PATTERN);
				}

				if (isBlankRow(scope, record)) {
					return saveInBlankRow(this, inputValue, validValue);
				}

				this.savingSession = session;
				CellEditorSupport.block(this);

				beCPG.util.incLockCount();

				var nodeRef = record.getData("nodeRef"), field = curCol.getField();

				if (record.getData(field) != null && record.getData(field).itemNodeRef != null) {
					nodeRef = record.getData(field).itemNodeRef;
					field = column.fieldRef;
				}

				Alfresco.util.Ajax.jsonPost({
					url: saveFieldUrl,
					dataObj: {
						value: validValue,
						field: field,
						isMultiple: repeating,
						nodeRef: nodeRef
					},
					successCallback: {
						fn: function(response) {
							finishSave(true, validValue);
						},
						scope: scope
					},
					failureCallback: {
						fn: function(response) {
							Alfresco.util.PopupManager.displayMessage({
								text: scope.msg("message.details.failure")
							});
							finishSave(false);
						},
						scope: scope
					}
				});

				return true;
			};

			editor.doAfterRender = function() {
				CellEditorSupport.listenToKeys(this);
				if (this.textarea) {
					this.textarea.title = scope.msg(TEXTAREA_HINT_MSG);
				}
			};
			/**
			 * Hides CellEditor UI at end of interaction.
			 * 
			 * @method _hide
			 */
			bindCellEditor(editor, scope);

			return editor;
		},


		/**
		  * Return data type-specific sorter
		  * 
		  * @method getSortFunction
		  * @return {function} Function to sort column by
		  */
		getSortFunction: function EntityDataGridRenderers_getSortFunction() {
			/**
			  * Data Type custom sorter
			  * 
			  * @method sortFunction
			  * @param a
			  *           {object} Sort record a
			  * @param b
			  *           {object} Sort record b
			  * @param desc
			  *           {boolean} Ascending/descending flag
			  * @param field
			  *           {String} Field to sort by
			  */
			return function EntityDataGridRenderers_sortFunction(a, b, desc, field) {
				var isTotalA = (a.getData("itemType") == "total" || (a.getData("itemData") && a.getData("itemData").itemType == "total"));
				var isTotalB = (b.getData("itemType") == "total" || (b.getData("itemData") && b.getData("itemData").itemType == "total"));

				if (isTotalA) {
					return (isTotalB) ? 0 : (desc ? -1 : 1);
				} else if (isTotalB) {
					return (desc ? 1 : -1);
				}

				var fieldA = a.getData().itemData[field], fieldB = b.getData().itemData[field];

				if (YAHOO.lang.isArray(fieldA)) {
					fieldA = fieldA[0];
				}
				if (YAHOO.lang.isArray(fieldB)) {
					fieldB = fieldB[0];
				}

				// Deal with empty values
				if (!YAHOO.lang.isValue(fieldA)) {
					return (!YAHOO.lang.isValue(fieldB)) ? 0 : 1;
				} else if (!YAHOO.lang.isValue(fieldB)) {
					return -1;
				}

				var valA = fieldA.value, valB = fieldB.value;

				if (valA && valA.indexOf && valA.indexOf("workspace://SpacesStore") == 0) {
					valA = fieldA.displayValue;
					valB = fieldB.displayValue;
				}

				return YAHOO.util.Sort.compare(valA, valB, desc);
			};
		}

	});

	beCPG.module.EntityDataRendererHelper = new beCPG.module.EntityDataGridRenderers();

})();
