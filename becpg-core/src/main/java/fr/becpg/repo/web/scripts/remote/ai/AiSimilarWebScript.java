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
package fr.becpg.repo.web.scripts.remote.ai;

import java.io.IOException;
import java.util.List;
import java.util.Set;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.namespace.QName;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptException;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.repo.entity.remote.extractor.RemoteFieldReadAccess;
import fr.becpg.repo.search.hybrid.SimilarEntityQuery;
import fr.becpg.repo.search.hybrid.SimilarEntitySearchService;
import fr.becpg.repo.web.scripts.remote.AbstractEntityWebScript;

/**
 * Lists the entities that resemble an entity ({@code GET /becpg/remote/ai/similar?nodeRef=}), by the vectors the beCPG
 * search indexer stored for them. Same hit format as the AI search.
 *
 * <p>Parameters: {@code nodeRef} (required, an entity the user can read), {@code type} (the type of the results, the type
 * of the entity by default, {@code any} for every entity type), {@code aspects} (embedding aspects compared, the whole
 * entity by default), {@code maxResults}, {@code fields} (extra properties per hit), {@code includeCopies} (keep the
 * copies and branches of the entity, false by default).</p>
 */
public class AiSimilarWebScript extends AbstractEntityWebScript {

    private static final int DEFAULT_MAX_RESULTS = 10;

    private static final String PARAM_ASPECTS = "aspects";
    private static final String PARAM_FIELDS = "fields";
    private static final String PARAM_INCLUDE_COPIES = "includeCopies";
    private static final String ANY_TYPE = "any";

    private static final String SEED = "seed";
    private static final String COUNT = "count";
    private static final String ITEMS = "items";

    private SimilarEntitySearchService similarEntitySearchService;

    /**
     * @param similarEntitySearchService finds the similar entities
     */
    public void setSimilarEntitySearchService(SimilarEntitySearchService similarEntitySearchService) {
        this.similarEntitySearchService = similarEntitySearchService;
    }

    /** {@inheritDoc} */
    @Override
    protected void executeInternal(WebScriptRequest req, WebScriptResponse resp) throws IOException {
        NodeRef seed = readableSeed(req);
        List<NodeRef> similar = similarEntitySearchService.findSimilar(query(req, seed));
        write(resp, seed, hits(similar, AiRequestParameters.fields(req.getParameter(PARAM_FIELDS), namespaceService)));
    }

    private NodeRef readableSeed(WebScriptRequest req) {
        String nodeRef = req.getParameter(PARAM_NODEREF);
        if ((nodeRef == null) || nodeRef.isBlank() || !NodeRef.isNodeRef(nodeRef)) {
            throw new WebScriptException(Status.STATUS_BAD_REQUEST, "A nodeRef parameter is required");
        }
        return findEntity(req);
    }

    private SimilarEntityQuery query(WebScriptRequest req, NodeRef seed) {
        Integer maxResults = intParam(req, PARAM_MAX_RESULTS);
        if ((maxResults == null) || (maxResults <= 0) || (maxResults > maxResultsLimit())) {
            maxResults = DEFAULT_MAX_RESULTS;
        }
        return new SimilarEntityQuery(seed, resultType(req, seed), AiRequestParameters.aspects(req.getParameter(PARAM_ASPECTS)), maxResults,
                Boolean.parseBoolean(req.getParameter(PARAM_INCLUDE_COPIES)));
    }

    private QName resultType(WebScriptRequest req, NodeRef seed) {
        String type = req.getParameter(PARAM_TYPE);
        if (ANY_TYPE.equalsIgnoreCase(type)) {
            return null;
        }
        return AiRequestParameters.type(type, namespaceService).orElseGet(() -> nodeService.getType(seed));
    }

    private JSONArray hits(List<NodeRef> similar, Set<QName> projectedFields) {
        RemoteFieldReadAccess fieldReadAccess = new RemoteFieldReadAccess(securityService, nodeService, namespaceService);
        AiSearchHitWriter hitWriter = new AiSearchHitWriter(namespaceService, projectedFields, fieldReadAccess::canRead);
        JSONArray items = new JSONArray();
        for (NodeRef entity : similar) {
            if (nodeService.exists(entity)) {
                items.put(hitWriter.write(entity, nodeService.getType(entity), nodeService.getProperties(entity)));
            }
        }
        return items;
    }

    private static void write(WebScriptResponse resp, NodeRef seed, JSONArray items) throws IOException {
        JSONObject out = new JSONObject();
        out.put(SEED, seed.toString());
        out.put(COUNT, items.length());
        out.put(ITEMS, items);
        resp.setContentType("application/json");
        resp.setContentEncoding("UTF-8");
        resp.getWriter().write(out.toString());
        resp.setStatus(Status.STATUS_OK);
    }
}
