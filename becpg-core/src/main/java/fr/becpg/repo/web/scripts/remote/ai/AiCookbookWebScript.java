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

import fr.becpg.repo.RepoConsts;

/**
 * <p>Instance cookbook of the AI remote API ({@code /becpg/remote/ai/cookbook}).</p>
 * <p>
 * Answers the Markdown file {@code System/AI/cookbook.md}, created by init repo and edited by the administrators
 * of the instance, which becpg-ai appends to its standard MCP cookbook. The file is read as the system user,
 * since the callers of the MCP tools have no access to the {@code System} folder. Answers 204 when the file is
 * missing or holds nothing but its explanatory HTML comment.
 */
public class AiCookbookWebScript extends AbstractAiMarkdownFileWebScript {

	/** {@inheritDoc} */
	@Override
	protected String getFileName() {
		return RepoConsts.AI_COOKBOOK_FILE_NAME;
	}
}
