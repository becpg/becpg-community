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
package fr.becpg.repo.product.formulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.alfresco.service.cmr.repository.NodeRef;

/**
 * Finds the ingredient lines whose bcpg:parentLevel chain comes back to themselves, such as a line that is its own
 * parent or two lines that are each other's parent (#39409). Such lines cannot be placed in the ingredient tree, so
 * formulation must stop and name them instead of computing on a broken hierarchy.
 *
 * The check works on the stored parent references: the repository does not attach a parent line that belongs to a
 * loop, so the loaded lines alone look like ordinary root lines.
 *
 * A line that only hangs under a loop, without being part of it, is not reported: fixing the loop fixes it too.
 *
 * @author matthieu
 */
public final class IngListParentLoopDetector {

    private IngListParentLoopDetector() {
    }

    /**
     * Returns the lines that belong to a parent loop, in the iteration order of the map.
     *
     * @param parentByLine the stored parent of each line, null for a root line; a parent missing from the keys ends
     *            the chain
     * @return the lines that are their own ancestor, empty when the hierarchy has no loop
     */
    public static List<NodeRef> findLinesInParentLoop(Map<NodeRef, NodeRef> parentByLine) {
        List<NodeRef> linesInLoop = new ArrayList<>();
        for (NodeRef line : parentByLine.keySet()) {
            if (isInParentLoop(line, parentByLine)) {
                linesInLoop.add(line);
            }
        }
        return linesInLoop;
    }

    /**
     * Walks up the parents of a line. A loop made of list lines is at most as long as the list, so the walk stops
     * there: a longer chain is a loop above the line, not through it.
     */
    private static boolean isInParentLoop(NodeRef line, Map<NodeRef, NodeRef> parentByLine) {
        NodeRef ancestor = parentByLine.get(line);
        for (int depth = 0; (ancestor != null) && (depth < parentByLine.size()); depth++) {
            if (ancestor.equals(line)) {
                return true;
            }
            ancestor = parentByLine.get(ancestor);
        }
        return false;
    }
}
