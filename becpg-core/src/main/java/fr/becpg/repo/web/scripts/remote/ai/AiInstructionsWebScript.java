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
 * <p>Instance MCP server instructions of the AI remote API ({@code /becpg/remote/ai/instructions}).</p>
 * <p>
 * Answers the Markdown file {@code System/AI/instructions.md}, created by init repo with the default instructions
 * and edited by the administrators of the instance, which becpg-ai serves in place of its default MCP server
 * instructions. The file is read as the system user, since the callers of the MCP tools have no access to the
 * {@code System} folder. Answers 204 when the file is missing or holds nothing but HTML comments: becpg-ai then
 * keeps its default instructions.
 */
public class AiInstructionsWebScript extends AbstractAiMarkdownFileWebScript {

	/** {@inheritDoc} */
	@Override
	protected String getFileName() {
		return RepoConsts.AI_INSTRUCTIONS_FILE_NAME;
	}
}
