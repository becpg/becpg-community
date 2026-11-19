/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.copy;

import java.util.HashSet;
import java.util.Set;

import org.alfresco.service.namespace.QName;
import org.junit.Assert;
import org.junit.Test;

import fr.becpg.model.BeCPGModel;

/**
 * Unit tests for the default aspect selection of {@link BecpgCopyServiceImpl}.
 */
public class BecpgCopyServiceImplTest {

	@Test
	public void testDefaultAspectMissingOnSourceIsSkipped() {
		Set<QName> defaultAspects = Set.of(BeCPGModel.ASPECT_DEPTH_LEVEL, BeCPGModel.ASPECT_CODE, BeCPGModel.ASPECT_SORTABLE_LIST);
		Set<QName> sourceAspects = Set.of(BeCPGModel.ASPECT_SORTABLE_LIST);

		Assert.assertEquals(Set.of(BeCPGModel.ASPECT_SORTABLE_LIST), BecpgCopyServiceImpl.retainSourceAspects(defaultAspects, sourceAspects));
	}

	@Test
	public void testDefaultAspectsPresentOnSourceAreKept() {
		Set<QName> defaultAspects = Set.of(BeCPGModel.ASPECT_DEPTH_LEVEL, BeCPGModel.ASPECT_CODE);
		Set<QName> sourceAspects = Set.of(BeCPGModel.ASPECT_DEPTH_LEVEL, BeCPGModel.ASPECT_CODE, BeCPGModel.ASPECT_SORTABLE_LIST);

		Assert.assertEquals(defaultAspects, BecpgCopyServiceImpl.retainSourceAspects(defaultAspects, sourceAspects));
	}

	@Test
	public void testInputSetsAreNotModified() {
		Set<QName> defaultAspects = new HashSet<>(Set.of(BeCPGModel.ASPECT_DEPTH_LEVEL, BeCPGModel.ASPECT_SORTABLE_LIST));
		Set<QName> sourceAspects = Set.of(BeCPGModel.ASPECT_SORTABLE_LIST);

		BecpgCopyServiceImpl.retainSourceAspects(defaultAspects, sourceAspects);

		Assert.assertEquals(Set.of(BeCPGModel.ASPECT_DEPTH_LEVEL, BeCPGModel.ASPECT_SORTABLE_LIST), defaultAspects);
	}
}
