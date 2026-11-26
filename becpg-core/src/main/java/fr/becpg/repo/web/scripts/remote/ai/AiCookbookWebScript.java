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

import org.alfresco.model.ContentModel;
import org.alfresco.repo.security.authentication.AuthenticationUtil;
import org.alfresco.service.cmr.repository.ContentReader;
import org.alfresco.service.cmr.repository.ContentService;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.springframework.extensions.webscripts.AbstractWebScript;
import org.springframework.extensions.webscripts.Status;
import org.springframework.extensions.webscripts.WebScriptRequest;
import org.springframework.extensions.webscripts.WebScriptResponse;

import fr.becpg.repo.RepoConsts;
import fr.becpg.repo.helper.RepoService;

/**
 * <p>Instance cookbook of the AI remote API ({@code /becpg/remote/ai/cookbook}).</p>
 * <p>
 * Answers the Markdown file {@code System/AI/cookbook.md}, created by init repo and edited by the administrators
 * of the instance, which becpg-ai appends to its standard MCP cookbook. The file is read as the system user,
 * since the callers of the MCP tools have no access to the {@code System} folder. Answers 204 when the file is
 * missing or holds nothing but its explanatory HTML comment.
 */
public class AiCookbookWebScript extends AbstractWebScript {

	private static final String MARKDOWN_CONTENT_TYPE = "text/markdown";
	private static final String HTML_COMMENT_PATTERN = "(?s)<!--.*?-->";
	private static final String AI_FOLDER_PATH = RepoConsts.PATH_SYSTEM + RepoConsts.PATH_SEPARATOR + RepoConsts.PATH_AI;

	private RepoService repoService;
	private NodeService nodeService;
	private ContentService contentService;

	/**
	 * <p>Setter for the field <code>repoService</code>.</p>
	 *
	 * @param repoService a {@link fr.becpg.repo.helper.RepoService} object
	 */
	public void setRepoService(RepoService repoService) {
		this.repoService = repoService;
	}

	/**
	 * <p>Setter for the field <code>nodeService</code>.</p>
	 *
	 * @param nodeService a {@link org.alfresco.service.cmr.repository.NodeService} object
	 */
	public void setNodeService(NodeService nodeService) {
		this.nodeService = nodeService;
	}

	/**
	 * <p>Setter for the field <code>contentService</code>.</p>
	 *
	 * @param contentService a {@link org.alfresco.service.cmr.repository.ContentService} object
	 */
	public void setContentService(ContentService contentService) {
		this.contentService = contentService;
	}

	/** {@inheritDoc} */
	@Override
	public void execute(WebScriptRequest req, WebScriptResponse resp) throws IOException {
		String cookbook = AuthenticationUtil.runAsSystem(this::readCookbook);
		if (cookbook.isBlank()) {
			resp.setStatus(Status.STATUS_NO_CONTENT);
			return;
		}
		resp.setContentType(MARKDOWN_CONTENT_TYPE);
		resp.setContentEncoding("UTF-8");
		resp.getWriter().write(cookbook);
		resp.setStatus(Status.STATUS_OK);
	}

	private String readCookbook() {
		NodeRef folderNodeRef = repoService.getFolderByPath(AI_FOLDER_PATH);
		if (folderNodeRef == null) {
			return "";
		}
		NodeRef cookbookNodeRef = nodeService.getChildByName(folderNodeRef, ContentModel.ASSOC_CONTAINS, RepoConsts.AI_COOKBOOK_FILE_NAME);
		if (cookbookNodeRef == null) {
			return "";
		}
		ContentReader reader = contentService.getReader(cookbookNodeRef, ContentModel.PROP_CONTENT);
		if ((reader == null) || !reader.exists()) {
			return "";
		}
		return reader.getContentString().replaceAll(HTML_COMMENT_PATTERN, "").strip();
	}
}
