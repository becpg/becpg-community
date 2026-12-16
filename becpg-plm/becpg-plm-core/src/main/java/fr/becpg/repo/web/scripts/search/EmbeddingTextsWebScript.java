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
package fr.becpg.repo.web.scripts.search;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.service.cmr.repository.NodeRef;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.extensions.webscripts.AbstractWebScript;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptException;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.repo.search.embedding.EmbeddingAspectConfig;
import fr.becpg.repo.search.embedding.EmbeddingAspectConfigService;
import fr.becpg.repo.search.embedding.EmbeddingTextService;

/**
 * {@code POST /api/solr/becpg/embedding-texts} {@code {"nodeRefs": [...]}}: the text of each aspect of each entity, for the
 * beCPG search indexer, which turns them into vectors. Under {@code /api/solr}, so the repository checks the search shared
 * secret (or the certificate) before the script runs, as for the model and content calls of the indexer; the texts are
 * built as the system user, the search filtering the entities by their readers afterwards.
 *
 * <p>Answer: {@code {"configVersion", "items": [{"nodeRef", "aspects": [{"name", "text"}]}]}}; a missing entity, or one
 * without text, is left out.</p>
 */
public class EmbeddingTextsWebScript extends AbstractWebScript {

	/** Most entities per call: the indexer asks by batch. */
	static final int MAX_NODES = 200;

	private EmbeddingAspectConfigService embeddingAspectConfigService;
	private EmbeddingTextService embeddingTextService;

	/**
	 * @param embeddingAspectConfigService the aspects of the instance
	 */
	public void setEmbeddingAspectConfigService(EmbeddingAspectConfigService embeddingAspectConfigService) {
		this.embeddingAspectConfigService = embeddingAspectConfigService;
	}

	/**
	 * @param embeddingTextService the text builder
	 */
	public void setEmbeddingTextService(EmbeddingTextService embeddingTextService) {
		this.embeddingTextService = embeddingTextService;
	}

	/** {@inheritDoc} */
	@Override
	public void execute(WebScriptRequest req, WebScriptResponse resp) throws IOException {
		List<NodeRef> nodeRefs = readNodeRefs(req);
		JSONObject out = AuthenticationUtil.runAsSystem(() -> {
			EmbeddingAspectConfig config = embeddingAspectConfigService.getConfig();
			Map<NodeRef, List<EmbeddingTextService.AspectText>> texts = embeddingTextService.build(nodeRefs, config);
			JSONArray items = new JSONArray();
			for (Map.Entry<NodeRef, List<EmbeddingTextService.AspectText>> entry : texts.entrySet()) {
				JSONArray aspects = new JSONArray();
				for (EmbeddingTextService.AspectText text : entry.getValue()) {
					aspects.put(new JSONObject().put("name", text.aspect()).put("text", text.text()));
				}
				items.put(new JSONObject().put("nodeRef", entry.getKey().toString()).put("aspects", aspects));
			}
			return new JSONObject().put("configVersion", config.version()).put("items", items);
		});
		resp.setContentType("application/json");
		resp.setContentEncoding("UTF-8");
		resp.getWriter().write(out.toString());
		resp.setStatus(Status.STATUS_OK);
	}

	/**
	 * @param req the request
	 * @return the requested entities
	 */
	static List<NodeRef> readNodeRefs(WebScriptRequest req) throws IOException {
		try {
			JSONArray array = new JSONObject(req.getContent().getContent()).getJSONArray("nodeRefs");
			if (array.length() > MAX_NODES) {
				throw new WebScriptException(Status.STATUS_BAD_REQUEST, "At most " + MAX_NODES + " nodeRefs per call");
			}
			List<NodeRef> nodeRefs = new ArrayList<>(array.length());
			for (int i = 0; i < array.length(); i++) {
				String value = array.getString(i);
				nodeRefs.add(NodeRef.isNodeRef(value) ? new NodeRef(value) : new NodeRef("workspace://SpacesStore/" + value));
			}
			return nodeRefs;
		} catch (JSONException | IllegalArgumentException e) {
			throw new WebScriptException(Status.STATUS_BAD_REQUEST, "Expected {\"nodeRefs\": [...]}");
		}
	}
}
