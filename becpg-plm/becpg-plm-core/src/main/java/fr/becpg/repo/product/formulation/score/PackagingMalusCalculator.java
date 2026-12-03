/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.alfresco.service.cmr.repository.NodeRef;

import fr.becpg.repo.product.formulation.PackagingElement;

/**
 * Packaging malus of the Green-Score, on the method of Open Food Facts: each element of the
 * packaging loses {@code (100 - score of its material) x ratio of its shape}, whatever its
 * weight, and the malus is {@code round(score / 10 - 10)}, never below {@value #WORST_MALUS}.
 * <p>
 * Within one packaging, the lines bearing the same packaging feature are one element: a jar
 * made of two materials counts once, on the average of their scores weighted by their weights.
 *
 * @author matthieu
 */
public final class PackagingMalusCalculator {

	/** Malus of a product whose packaging is unknown, and floor of the malus */
	public static final int WORST_MALUS = -15;

	private static final int BEST_MALUS = 0;

	private static final double BEST_SCORE = 100d;

	private static final double WORST_SCORE = 0d;

	/**
	 * What the calculator needs to know of a packaging material.
	 */
	public interface MaterialReference {

		/**
		 * @param material a packaging material
		 * @return its score from 0 to 100, {@code null} when it has none
		 */
		Integer scoreOf(NodeRef material);

		/**
		 * @param material a packaging material
		 * @return its code, {@code null} when it has none
		 */
		String codeOf(NodeRef material);
	}

	private record ElementKey(NodeRef source, String featureCode) {
	}

	private static final class ScoreAverage {

		private double weightedSum = 0d;

		private double weight = 0d;

		private double plainSum = 0d;

		private int count = 0;

		private void add(double score, double elementWeight) {
			weightedSum += score * elementWeight;
			weight += elementWeight;
			plainSum += score;
			count++;
		}

		private double value() {
			return weight > 0d ? weightedSum / weight : plainSum / count;
		}
	}

	private final PackagingScoreTable table;

	private final MaterialReference materials;

	/**
	 * <p>Constructor for PackagingMalusCalculator.</p>
	 *
	 * @param table the ratios and the material scores of the methodology
	 * @param materials the scores and codes of the packaging materials
	 */
	public PackagingMalusCalculator(PackagingScoreTable table, MaterialReference materials) {
		this.table = table;
		this.materials = materials;
	}

	/**
	 * Computes the malus of a packaging.
	 *
	 * @param elements the elements reaching the consumer
	 * @return the malus, from {@value #WORST_MALUS} to 0; {@value #WORST_MALUS} without any element
	 */
	public int malusOf(List<PackagingElement> elements) {
		if (elements.isEmpty()) {
			return WORST_MALUS;
		}
		double packagingScore = BEST_SCORE;
		for (Map.Entry<ElementKey, ScoreAverage> element : averageByElement(elements).entrySet()) {
			packagingScore -= (BEST_SCORE - element.getValue().value()) * table.ratioOf(element.getKey().featureCode());
		}
		long malus = Math.round((packagingScore / 10d) - 10d);
		return (int) Math.max(WORST_MALUS, Math.min(BEST_MALUS, malus));
	}

	private Map<ElementKey, ScoreAverage> averageByElement(List<PackagingElement> elements) {
		Map<ElementKey, ScoreAverage> averages = new LinkedHashMap<>();
		for (PackagingElement element : elements) {
			ElementKey key = new ElementKey(element.source(), element.featureCode());
			averages.computeIfAbsent(key, k -> new ScoreAverage()).add(scoreOf(element), element.weight());
		}
		return averages;
	}

	private double scoreOf(PackagingElement element) {
		if (element.material() == null) {
			return WORST_SCORE;
		}
		Optional<Double> coupleScore = table.scoreOf(materials.codeOf(element.material()), element.featureCode());
		if (coupleScore.isPresent()) {
			return coupleScore.get();
		}
		Integer score = materials.scoreOf(element.material());
		return score != null ? score : WORST_SCORE;
	}
}
