/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import fr.becpg.repo.score.data.ScoreDefinitionItem;
import fr.becpg.repo.score.data.ScoreThresholdListDataItem;

/**
 * Parameters of the packaging malus of the Green-Score, read from the thresholds of its
 * definition so that they change with the methodology and never with the code:
 * <ul>
 * <li>category {@value #CATEGORY_RATIO}: the criterion code is a GS1 packaging feature, the
 * points are its ratio (lid 0.2, seal 0.1);</li>
 * <li>category {@value #CATEGORY_MATERIAL_SCORE}: the criterion code is a material code and a
 * packaging feature joined by {@value #COUPLE_SEPARATOR}, the points are the score of that
 * material used as that feature (aluminium as a seal).</li>
 * </ul>
 * An element without feature is a container, whose ratio is always {@value #CONTAINER_RATIO},
 * as is the ratio of a feature the table does not know.
 *
 * @author matthieu
 */
public final class PackagingScoreTable {

	/** Category of the threshold lines giving the ratio of a packaging feature */
	public static final String CATEGORY_RATIO = "ratio";

	/** Category of the threshold lines giving the score of a material used as a packaging feature */
	public static final String CATEGORY_MATERIAL_SCORE = "materialScore";

	/** Joins the material code and the packaging feature in a criterion code */
	public static final String COUPLE_SEPARATOR = "+";

	private static final double CONTAINER_RATIO = 1d;

	private final Map<String, Double> ratios = new HashMap<>();

	private final Map<String, Double> materialScores = new HashMap<>();

	private PackagingScoreTable() {
		// Built by its factories
	}

	/**
	 * A table without any line: every element counts as a container.
	 *
	 * @return the empty table
	 */
	public static PackagingScoreTable empty() {
		return new PackagingScoreTable();
	}

	/**
	 * Reads the table from the thresholds of a score definition.
	 *
	 * @param definition the definition of the Green-Score
	 * @return its table, empty when the definition holds no threshold
	 */
	public static PackagingScoreTable of(ScoreDefinitionItem definition) {
		PackagingScoreTable table = new PackagingScoreTable();
		if (definition.getThresholdList() != null) {
			for (ScoreThresholdListDataItem threshold : definition.getThresholdList()) {
				table.read(threshold);
			}
		}
		return table;
	}

	/**
	 * Ratio an element weighs with in the packaging score.
	 *
	 * @param featureCode the GS1 packaging feature of the element, {@code null} for a container
	 * @return its ratio, 1 for a container or an unknown feature
	 */
	public double ratioOf(String featureCode) {
		return featureCode == null ? CONTAINER_RATIO : ratios.getOrDefault(featureCode, CONTAINER_RATIO);
	}

	/**
	 * Score of a material when it is used as a given packaging feature.
	 *
	 * @param materialCode the code of the material, may be {@code null}
	 * @param featureCode the GS1 packaging feature, may be {@code null}
	 * @return the score of the couple, empty when the table states none
	 */
	public Optional<Double> scoreOf(String materialCode, String featureCode) {
		if ((materialCode == null) || (featureCode == null)) {
			return Optional.empty();
		}
		return Optional.ofNullable(materialScores.get(materialCode + COUPLE_SEPARATOR + featureCode));
	}

	private void read(ScoreThresholdListDataItem threshold) {
		if ((threshold.getNutCode() == null) || (threshold.getPoints() == null)) {
			return;
		}
		String code = threshold.getNutCode().trim();
		if (CATEGORY_RATIO.equals(threshold.getCategory())) {
			ratios.put(code, threshold.getPoints());
		} else if (CATEGORY_MATERIAL_SCORE.equals(threshold.getCategory())) {
			materialScores.put(code, threshold.getPoints());
		}
	}
}
