/*******************************************************************************
 * Copyright (C) 2010-2026 beCPG. 
 *  
 * This file is part of beCPG 
 *  
 * beCPG is free software: you can redistribute it and/or modify 
 * it under the terms of the GNU Lesser General Public License as published by 
 * the Free Software Foundation, either version 3 of the License, or 
 * (at your option) any later version. 
 *  
 * beCPG is distributed in the hope that it will be useful, 
 * but WITHOUT ANY WARRANTY; without even the implied warranty of 
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the 
 * GNU Lesser General Public License for more details. 
 *  
 * You should have received a copy of the GNU Lesser General Public License along with beCPG. If not, see <http://www.gnu.org/licenses/>.
 ******************************************************************************/
package fr.becpg.repo.olap.webscripts;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.extensions.webscripts.AbstractWebScript;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptException;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.model.SystemGroup;
import fr.becpg.repo.license.ModuleAccessGuard;
import fr.becpg.repo.olap.OlapService;
import fr.becpg.repo.olap.data.OlapChart;
import fr.becpg.repo.olap.data.OlapChartData;
/**
 * Act as a proxy for OLAP queries
 *
 * @author "Matthieu Laborie"
 * @version $Id: $Id
 */
public class OlapChartWebScript  extends AbstractWebScript
{
	
	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(OlapChartWebScript.class);
	
	/** Constant <code>PARAM_QUERY_ID="olapQueryId"</code> */
	private static final String PARAM_QUERY_ID = "olapQueryId";
	
	private static final String NOT_LICENSED_ANSWER = "{\"error\":\"olapNotLicensed\"}";

	private static final String CONTENT_TYPE_JSON = "application/json";

	private OlapService olapService;

	private ModuleAccessGuard moduleAccessGuard;

	/**
	 * @param moduleAccessGuard the access rule of the licensed modules
	 */
	public void setModuleAccessGuard(ModuleAccessGuard moduleAccessGuard) {
		this.moduleAccessGuard = moduleAccessGuard;
	}

	
	
    /**
     * <p>Setter for the field <code>olapService</code>.</p>
     *
     * @param olapService a {@link fr.becpg.repo.olap.OlapService} object.
     */
    public void setOlapService(OlapService olapService) {
		this.olapService = olapService;
	}

  
	/* (non-Javadoc)
     * @see org.springframework.extensions.webscripts.WebScript#execute(org.springframework.extensions.webscripts.WebScriptRequest, org.springframework.extensions.webscripts.WebScriptResponse)
     */
	/** {@inheritDoc} */
    @Override
	public void execute(WebScriptRequest req, WebScriptResponse res) throws WebScriptException
    {
    	logger.debug("Call OlapChartWebScript");
    	
    	if (!moduleAccessGuard.isGrantedToCurrentUser(SystemGroup.OlapUser)) {
    		refuse(res);
    		return;
    	}

    	String olapQueryId = req.getParameter(PARAM_QUERY_ID);
    	String mdx = req.getParameter("mdx");
    	String cube = req.getParameter("cube");

    	try {
	    
	    	if (mdx != null && cube != null) {
	    		OlapChartData data = new OlapChartData();
	    		try {
	    			data = olapService.runMdxQuery(cube, mdx);
	    		} catch (Exception e) {
	    			logger.error(e, e);
	    		}
	    		String jsonString = data.toJSONObject().toString();
		    	res.getWriter().write(jsonString);
	    	} else if(olapQueryId!=null){
	    		OlapChartData data = new OlapChartData();
	    		if(!olapQueryId.isEmpty()){
	    			try {
	    				data  = olapService.retrieveChartData(olapQueryId);
	    			} catch (Exception e) {
	    	    		logger.error(e, e);
	    			}
		   
	    		}
	    		String jsonString = data.toJSONObject().toString();
		    	res.getWriter().write(jsonString);
		
	    	    		
	    	} else {
	    		List<OlapChart> charts = new ArrayList<>();
	    		try {
	    			charts=  olapService.retrieveOlapCharts();
	    		} catch (Exception e) {
    	    		logger.error(e, e);
    			}
	    		
	    		JSONObject ret = new JSONObject();
	    		JSONArray obj = new JSONArray();
				for (OlapChart olapChart : charts) {
					obj.put(olapChart.toJSONObject());
				}
		    	ret.put("queries",obj);
		    	JSONObject metadata = new JSONObject();
		    	metadata.put("olapSSOUrl", olapService.getSSOUrl());
		    	metadata.put("olapQueriesFolder", olapService.getOlapQueriesFolder());
		    	ret.put("metadata",metadata);
		    	
		    	String jsonString = ret.toString();
		    	res.getWriter().write(jsonString);
		    
	    	}
	    	res.setContentEncoding("UTF-8");
	    	res.setContentType("application/json");
	    	
    		
    	} catch (Exception e) {
    		logger.error(e, e);
    		throw new WebScriptException(Status.STATUS_INTERNAL_SERVER_ERROR, e.getMessage());
		}
    	
    	
    }

	private void refuse(WebScriptResponse res) {
		res.setStatus(Status.STATUS_FORBIDDEN);
		res.setContentEncoding("UTF-8");
		res.setContentType(CONTENT_TYPE_JSON);
		try {
			res.getWriter().write(NOT_LICENSED_ANSWER);
		} catch (IOException e) {
			throw new WebScriptException(Status.STATUS_INTERNAL_SERVER_ERROR, e.getMessage(), e);
		}
	}
}
