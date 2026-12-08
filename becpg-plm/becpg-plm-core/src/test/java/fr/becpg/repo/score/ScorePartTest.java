/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.score;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import org.json.JSONObject;
import org.junit.Test;

/**
 * Unit tests of {@link ScorePart} serialisation.
 */
public class ScorePartTest {

	private static final String STEP_CODE = "PPWRSUBSTANCES_DECLARED";

	private static final String CLAIM_CODE = "PPWR_HEAVY_METALS";

	@Test
	public void theCriterionSurvivesTheJsonRoundTrip() {
		ScorePart part = new ScorePart(STEP_CODE).withCriterion(CLAIM_CODE);

		ScorePart parsed = ScorePart.parse(part.toJSON());

		assertEquals(STEP_CODE, parsed.getCode());
		assertEquals(CLAIM_CODE, parsed.getCriterion());
	}

	@Test
	public void aPartWithoutCriterionWritesNoCriterionKey() {
		JSONObject json = new ScorePart(STEP_CODE).toJSON();

		assertFalse(json.has(ScorePart.CRITERION));
		assertNull(ScorePart.parse(json).getCriterion());
	}
}
