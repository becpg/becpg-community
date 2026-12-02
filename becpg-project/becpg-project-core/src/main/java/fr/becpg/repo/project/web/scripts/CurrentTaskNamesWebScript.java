package fr.becpg.repo.project.web.scripts;

import java.io.IOException;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.extensions.webscripts.AbstractWebScript;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptException;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.repo.project.kanban.CurrentTaskNameService;
import fr.becpg.repo.project.kanban.TaskNameColumn;
import fr.becpg.repo.project.kanban.TaskNameColumns;

/**
 * Serves the columns of the board grouped by task in progress.
 */
public class CurrentTaskNamesWebScript extends AbstractWebScript {

	private static final String PARAM_SITE = "site";
	private static final String PARAM_MINE = "mine";
	private static final String PARAM_MAX = "max";
	private static final int DEFAULT_COLUMNS = 12;
	private static final int MAX_COLUMNS = 30;

	private CurrentTaskNameService currentTaskNameService;

	/**
	 * @param currentTaskNameService the service ranking the task names
	 */
	public void setCurrentTaskNameService(CurrentTaskNameService currentTaskNameService) {
		this.currentTaskNameService = currentTaskNameService;
	}

	/** {@inheritDoc} */
	@Override
	public void execute(WebScriptRequest req, WebScriptResponse res) throws IOException {
		TaskNameColumns columns = currentTaskNameService.getCurrentTaskNames(req.getParameter(PARAM_SITE),
				Boolean.parseBoolean(req.getParameter(PARAM_MINE)), parseMax(req.getParameter(PARAM_MAX)));
		try {
			res.setContentType("application/json");
			res.setContentEncoding("UTF-8");
			res.getWriter().write(toJson(columns).toString());
		} catch (JSONException e) {
			throw new WebScriptException("Unable to serialize JSON", e);
		}
	}

	private JSONObject toJson(TaskNameColumns columns) throws JSONException {
		JSONArray names = new JSONArray();
		for (TaskNameColumn column : columns.columns()) {
			names.put(new JSONObject().put("name", column.name()).put("count", column.count()));
		}
		return new JSONObject().put("columns", names).put("others", columns.otherCount()).put("truncated", columns.truncated());
	}

	private int parseMax(String value) {
		if ((value == null) || value.isBlank()) {
			return DEFAULT_COLUMNS;
		}
		try {
			return Math.clamp(Integer.parseInt(value), 1, MAX_COLUMNS);
		} catch (NumberFormatException e) {
			throw new WebScriptException(Status.STATUS_BAD_REQUEST, "Invalid number of columns: " + value, e);
		}
	}
}
