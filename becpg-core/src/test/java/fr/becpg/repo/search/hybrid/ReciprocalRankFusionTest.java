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
package fr.becpg.repo.search.hybrid;

import static org.junit.Assert.assertEquals;

import java.util.List;

import org.junit.Test;

/**
 * Unit tests of the reciprocal rank fusion.
 */
public class ReciprocalRankFusionTest {

    @Test
    public void itemsRankedByBothListsComeFirst() {
        List<String> fused = ReciprocalRankFusion.fuse(List.of(List.of("a", "b", "c"), List.of("c", "d", "a")), 60);

        assertEquals(List.of("a", "c", "b", "d"), fused);
    }

    @Test
    public void tiesKeepTheOrderOfTheFirstRanking() {
        List<String> fused = ReciprocalRankFusion.fuse(List.of(List.of("lexical"), List.of("knn")), 60);

        assertEquals(List.of("lexical", "knn"), fused);
    }
}
