/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.details;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Unit tests of which characteristic details show a zero the component carries (#38271): nutrients
 * and the other simple characteristics do, claims do not since their 0 % stands for a blank claim.
 *
 * @author matthieu
 */
public class CharactDetailsZeroValueTest {

	@Test
	public void nutrientDetailsShowAZero() {
		assertTrue(new NutCharactDetailsVisitor().showsZeroValues());
	}

	@Test
	public void claimDetailsHideAZero() {
		assertFalse(new LabelClaimCharactDetailsVisitor().showsZeroValues());
	}
}
