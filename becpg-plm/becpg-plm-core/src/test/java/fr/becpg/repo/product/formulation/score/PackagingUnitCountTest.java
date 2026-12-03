/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Test;

import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.formulation.PackagingElement;

/**
 * Unit tests of {@link PackagingUnitCount}.
 *
 * @author matthieu
 */
public class PackagingUnitCountTest {

	private static final double LIGHT_UNIT_WEIGHT = 0.1d;

	private static final String SEAL = "PEEL_OFF_FOIL_LID";

	private final NodeRef jar = new NodeRef("workspace://SpacesStore/jar");

	private final NodeRef seal = new NodeRef("workspace://SpacesStore/seal");

	private final NodeRef material = new NodeRef("workspace://SpacesStore/material");

	@Test
	public void eachPieceOfEachElementIsAUnit() {
		PackagingUnitCount count = PackagingUnitCount.of(List.of(element(jar, null, 4.15d, 6d), element(seal, SEAL, 0.27d, 6d)), LIGHT_UNIT_WEIGHT);

		assertEquals(12, count.units());
		assertEquals(0, count.lightUnits());
	}

	@Test
	public void theMaterialsOfOneElementCountOnce() {
		PackagingUnitCount count = PackagingUnitCount.of(List.of(element(jar, null, 10d, 1d), element(jar, null, 2d, 1d)), LIGHT_UNIT_WEIGHT);

		assertEquals(1, count.units());
	}

	@Test
	public void aUnitLighterThanTheLimitIsCountedApart() {
		PackagingUnitCount count = PackagingUnitCount.of(List.of(element(jar, null, 12d, 1d), element(seal, SEAL, 0.05d, 2d)), LIGHT_UNIT_WEIGHT);

		assertEquals(1, count.units());
		assertEquals(2, count.lightUnits());
	}

	@Test
	public void aUnitWithoutWeightIsChargedInFull() {
		PackagingUnitCount count = PackagingUnitCount.of(List.of(element(jar, null, 0d, 1d)), LIGHT_UNIT_WEIGHT);

		assertEquals(1, count.units());
	}

	@Test
	public void noElementMeansNoUnit() {
		assertTrue(PackagingUnitCount.of(List.of(), LIGHT_UNIT_WEIGHT).isEmpty());
	}

	private PackagingElement element(NodeRef source, String featureCode, double unitWeight, double units) {
		return new PackagingElement(source, PackagingLevel.Primary, featureCode, material, unitWeight, unitWeight, units, null, false, null);
	}
}
