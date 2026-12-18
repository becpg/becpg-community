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
package fr.becpg.repo.search.impl;

import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;

import fr.becpg.repo.search.SearchWarning;

/**
 * The targets of an association found by {@link NestedTargetFinder}.
 *
 * @param targets the targets kept, {@value NestedTargetFinder#MAX_TARGETS} at most
 * @param warnings the warnings of the lookup, empty when every matching target was kept
 */
public record NestedTargets(List<NodeRef> targets, List<SearchWarning> warnings) {

	/**
	 * Copies the lists, which may be views of larger ones.
	 *
	 * @param targets the targets kept
	 * @param warnings the warnings of the lookup
	 */
	public NestedTargets {
		targets = List.copyOf(targets);
		warnings = List.copyOf(warnings);
	}
}
