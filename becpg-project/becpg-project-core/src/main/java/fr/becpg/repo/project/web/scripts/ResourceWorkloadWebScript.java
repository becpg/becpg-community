package fr.becpg.repo.project.web.scripts;

import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.extensions.webscripts.AbstractWebScript;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptException;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.repo.ProjectRepoConsts;
import fr.becpg.repo.project.workload.ResourceWorkload;
import fr.becpg.repo.project.workload.ResourceWorkloadRow;
import fr.becpg.repo.project.workload.ResourceWorkloadService;
import fr.becpg.repo.project.workload.WorkloadPeriod;
import fr.becpg.repo.project.workload.WorkloadQuery;
import fr.becpg.repo.project.workload.WorkloadReport;
import fr.becpg.repo.project.workload.WorkloadTaskDetail;

/**
 * Serves the workload plan: hours per resource and per week, or, when a resource and a week are
 * given, the tasks behind that cell.
 */
public class ResourceWorkloadWebScript extends AbstractWebScript {

	private static final ZoneId PROJECT_ZONE = ProjectRepoConsts.PROJECT_TIMEZONE.toZoneId();
	private static final String PARAM_FROM = "from";
	private static final String PARAM_WEEKS = "weeks";
	private static final String PARAM_SITE = "site";
	private static final String PARAM_GROUP = "group";
	private static final String PARAM_RESOURCE = "resource";
	private static final String PARAM_WEEK = "week";
	private static final int DEFAULT_WEEKS = 12;
	private static final int MAX_WEEKS = 53;
	private static final int WEEKS_BEFORE_TODAY = 4;
	private static final String JSON_NODE_REF = "nodeRef";
	private static final String JSON_WEEKS = "weeks";
	private static final double ROUNDING = 100d;

	private ResourceWorkloadService resourceWorkloadService;

	/**
	 * @param resourceWorkloadService the workload service
	 */
	public void setResourceWorkloadService(ResourceWorkloadService resourceWorkloadService) {
		this.resourceWorkloadService = resourceWorkloadService;
	}

	/** {@inheritDoc} */
	@Override
	public void execute(WebScriptRequest req, WebScriptResponse res) throws IOException {
		try {
			String resource = req.getParameter(PARAM_RESOURCE);
			JSONObject json = (resource != null) && !resource.isBlank() ? tasksToJson(req, resource) : workloadToJson(req);
			res.setContentType("application/json");
			res.setContentEncoding("UTF-8");
			res.getWriter().write(json.toString());
		} catch (JSONException e) {
			throw new WebScriptException("Unable to serialize JSON", e);
		}
	}

	private JSONObject workloadToJson(WebScriptRequest req) throws JSONException {
		LocalDate from = parseDate(req.getParameter(PARAM_FROM), LocalDate.now(PROJECT_ZONE).minusWeeks(WEEKS_BEFORE_TODAY));
		WorkloadPeriod period = WorkloadPeriod.startingWeekOf(from, parseWeeks(req.getParameter(PARAM_WEEKS)));
		WorkloadReport report = resourceWorkloadService.getWorkload(new WorkloadQuery(period, req.getParameter(PARAM_SITE), req.getParameter(PARAM_GROUP)));

		JSONObject json = new JSONObject();
		JSONArray weeks = new JSONArray();
		for (int week = 0; week < period.weeks(); week++) {
			weeks.put(period.weekStart(week).toString());
		}
		json.put(JSON_WEEKS, weeks);
		json.put("today", LocalDate.now(PROJECT_ZONE).toString());
		json.put("taskCount", report.taskCount());
		json.put("truncated", report.truncated());
		json.put("defaultCapacity", resourceWorkloadService.getDefaultWeeklyCapacity());
		JSONArray resources = new JSONArray();
		for (ResourceWorkloadRow row : report.rows()) {
			resources.put(rowToJson(row, period.weeks()));
		}
		json.put("resources", resources);
		return json;
	}

	private JSONObject rowToJson(ResourceWorkloadRow row, int weekCount) throws JSONException {
		JSONObject json = new JSONObject();
		json.put(JSON_NODE_REF, row.nodeRef().toString());
		json.put("displayName", row.displayName());
		json.put("isGroup", row.group());
		json.put("capacity", row.capacity());
		json.put("capacityEditable", row.capacityEditable());
		JSONArray hours = new JSONArray();
		JSONArray tasks = new JSONArray();
		ResourceWorkload workload = row.workload();
		for (int week = 0; week < weekCount; week++) {
			hours.put(round(workload.getHours(week)));
			tasks.put(workload.getTaskCount(week));
		}
		json.put("hours", hours);
		json.put("tasks", tasks);
		return json;
	}

	private JSONObject tasksToJson(WebScriptRequest req, String resource) throws JSONException {
		if (!NodeRef.isNodeRef(resource)) {
			throw new WebScriptException(Status.STATUS_BAD_REQUEST, "Invalid resource: " + resource);
		}
		List<WorkloadTaskDetail> details = resourceWorkloadService.getTasks(new NodeRef(resource),
				parseDate(req.getParameter(PARAM_WEEK), LocalDate.now(PROJECT_ZONE)), req.getParameter(PARAM_SITE));
		JSONArray tasks = new JSONArray();
		for (WorkloadTaskDetail detail : details) {
			JSONObject task = new JSONObject();
			task.put(JSON_NODE_REF, detail.nodeRef().toString());
			task.put("name", detail.name());
			task.put("projectNodeRef", detail.projectNodeRef().toString());
			task.put("projectName", detail.projectName());
			task.put("state", detail.state());
			task.put("start", detail.start().toString());
			task.put("end", detail.end().toString());
			task.put("hours", round(detail.hours()));
			tasks.put(task);
		}
		return new JSONObject().put("tasks", tasks);
	}

	private LocalDate parseDate(String value, LocalDate defaultValue) {
		if ((value == null) || value.isBlank()) {
			return defaultValue;
		}
		try {
			return LocalDate.parse(value);
		} catch (DateTimeParseException e) {
			throw new WebScriptException(Status.STATUS_BAD_REQUEST, "Invalid date: " + value, e);
		}
	}

	private int parseWeeks(String value) {
		if ((value == null) || value.isBlank()) {
			return DEFAULT_WEEKS;
		}
		try {
			return Math.clamp(Integer.parseInt(value), 1, MAX_WEEKS);
		} catch (NumberFormatException e) {
			throw new WebScriptException(Status.STATUS_BAD_REQUEST, "Invalid number of weeks: " + value, e);
		}
	}

	private double round(double hours) {
		return Math.round(hours * ROUNDING) / ROUNDING;
	}
}
