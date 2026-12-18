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
package fr.becpg.repo.search.elasticsearch;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.Test;

public class SeedVectorReaderTest {

    private static final float DELTA = 1e-6f;

    @Test
    public void readsTheNormalisedWholeVectorWithoutAspect() {
        Optional<float[]> vector = SeedVectorReader.vectorOf(Map.of("emb", List.of(3d, 4d)), List.of());

        assertArrayEquals(new float[] { 0.6f, 0.8f }, vector.orElseThrow(), DELTA);
    }

    @Test
    public void readsTheFirstWantedAspectTheEntityHas() {
        Map<String, Object> source = Map.of("emb", List.of(1d, 0d), "emb_aspects",
                List.of(Map.of("aspect", "identity", "emb", List.of(0d, 2d)), Map.of("aspect", "composition", "emb", List.of(2d, 0d))));

        Optional<float[]> vector = SeedVectorReader.vectorOf(source, List.of("sensory", "composition", "identity"));

        assertArrayEquals(new float[] { 1f, 0f }, vector.orElseThrow(), DELTA);
    }

    @Test
    public void findsNoVectorWhenTheEntityHasNoneOfTheWantedAspects() {
        Map<String, Object> source = Map.of("emb", List.of(1d, 0d), "emb_aspects", List.of(Map.of("aspect", "identity", "emb", List.of(0d, 2d))));

        assertTrue(SeedVectorReader.vectorOf(source, List.of("sensory")).isEmpty());
    }

    @Test
    public void findsNoVectorInAnEmptyOrMalformedSource() {
        assertTrue(SeedVectorReader.vectorOf(Map.of(), List.of()).isEmpty());
        assertTrue(SeedVectorReader.vectorOf(Map.of("emb", List.of("a", "b")), List.of()).isEmpty());
        assertTrue(SeedVectorReader.vectorOf(Map.of("emb", List.of(0d, 0d)), List.of()).isEmpty());
    }
}
