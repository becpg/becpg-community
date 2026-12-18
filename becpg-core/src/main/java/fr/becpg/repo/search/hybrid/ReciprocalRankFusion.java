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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reciprocal rank fusion of several rankings: the score of an item is the sum, over the rankings holding it, of
 * {@code 1 / (rankConstant + rank)}, ranks counted from 1.
 *
 * <p>It only uses the ranks, so the lexical score (BM25, unbounded) and the k-NN score (cosine) need no normalisation.
 * Ties keep the order in which the items were first met, lexical ranking first.</p>
 */
public final class ReciprocalRankFusion {

    private ReciprocalRankFusion() {
    }

    /**
     * Fuses rankings.
     *
     * @param <T> the ranked items
     * @param rankings the rankings, best first, in order of precedence for ties
     * @param rankConstant the rank constant, 60 in the original paper
     * @return the items of every ranking, best fused score first
     */
    public static <T> List<T> fuse(List<List<T>> rankings, int rankConstant) {
        Map<T, Double> scores = new LinkedHashMap<>();
        for (List<T> ranking : rankings) {
            for (int i = 0; i < ranking.size(); i++) {
                scores.merge(ranking.get(i), 1d / (rankConstant + i + 1), Double::sum);
            }
        }
        Map<T, Integer> firstSeen = new HashMap<>();
        List<T> fused = new ArrayList<>(scores.keySet());
        for (int i = 0; i < fused.size(); i++) {
            firstSeen.put(fused.get(i), i);
        }
        fused.sort((left, right) -> {
            int byScore = Double.compare(scores.get(right), scores.get(left));
            return byScore != 0 ? byScore : Integer.compare(firstSeen.get(left), firstSeen.get(right));
        });
        return fused;
    }
}
