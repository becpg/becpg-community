package fr.becpg.repo.project.web.scripts;

import java.io.IOException;
import java.time.LocalDate;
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

import fr.becpg.repo.project.burnchart.BurnChart;
import fr.becpg.repo.project.burnchart.BurnChartReport;
import fr.becpg.repo.project.burnchart.BurnUnit;
import fr.becpg.repo.project.burnchart.ProjectBurnChartService;
import fr.becpg.repo.search.PaginatedSearchCache;

/**
 * Serves the burn chart of one project, or of the projects of a list the user has just displayed:
 * the list is found back from its query execution id, so the chart covers exactly the projects the
 * current filter returned.
 */
public class ProjectBurnChartWebScript extends AbstractWebScript {

	private static final String PARAM_NODEREF = "nodeRef";
	private static final String PARAM_QUERY_EXECUTION_ID = "queryExecutionId";
	private static final String PARAM_UNIT = "unit";
	private static final double ROUNDING = 100d;

	private ProjectBurnChartService projectBurnChartService;

	private PaginatedSearchCache paginatedSearchCache;

	/**
	 * @param projectBurnChartService the burn chart service
	 */
	public void setProjectBurnChartService(ProjectBurnChartService projectBurnChartService) {
		this.projectBurnChartService = projectBurnChartService;
	}

	/**
	 * @param paginatedSearchCache the cache holding the results of the displayed lists
	 */
	public void setPaginatedSearchCache(PaginatedSearchCache paginatedSearchCache) {
		this.paginatedSearchCache = paginatedSearchCache;
	}

	/** {@inheritDoc} */
	@Override
	public void execute(WebScriptRequest req, WebScriptResponse res) throws IOException {
		BurnChartReport report = projectBurnChartService.getBurnChart(findProjects(req), BurnUnit.parse(req.getParameter(PARAM_UNIT)));
		try {
			res.setContentType("application/json");
			res.setContentEncoding("UTF-8");
			res.getWriter().write(toJson(report).toString());
		} catch (JSONException e) {
			throw new WebScriptException("Unable to serialize JSON", e);
		}
	}

	private List<NodeRef> findProjects(WebScriptRequest req) {
		String nodeRef = req.getParameter(PARAM_NODEREF);
		if ((nodeRef != null) && !nodeRef.isBlank()) {
			if (!NodeRef.isNodeRef(nodeRef)) {
				throw new WebScriptException(Status.STATUS_BAD_REQUEST, "Invalid nodeRef: " + nodeRef);
			}
			return List.of(new NodeRef(nodeRef));
		}
		List<NodeRef> projects = paginatedSearchCache.getSearchResults(req.getParameter(PARAM_QUERY_EXECUTION_ID));
		if (projects == null) {
			throw new WebScriptException(Status.STATUS_GONE, "The project list is no longer available, reload it");
		}
		return projects;
	}

	private JSONObject toJson(BurnChartReport report) throws JSONException {
		BurnChart chart = report.chart();
		JSONObject json = new JSONObject();
		json.put("unit", report.unit().name().toLowerCase());
		json.put("projectCount", report.projectCount());
		json.put("requestedProjects", report.requestedProjects());
		json.put("truncated", report.truncated());
		JSONArray points = new JSONArray();
		for (int i = 0; i < chart.dates().size(); i++) {
			LocalDate date = chart.dates().get(i);
			JSONObject point = new JSONObject();
			point.put("date", date.toString());
			point.put("scope", round(chart.scope()[i]));
			point.put("ideal", round(chart.ideal()[i]));
			if (i <= chart.lastDoneIndex()) {
				point.put("done", round(chart.done()[i]));
			}
			points.put(point);
		}
		json.put("points", points);
		return json;
	}

	private double round(double value) {
		return Math.round(value * ROUNDING) / ROUNDING;
	}
}
