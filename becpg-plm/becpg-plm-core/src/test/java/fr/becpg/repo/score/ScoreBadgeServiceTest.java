/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.score;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.repo.score.data.ScoreBadgeListDataItem;
import fr.becpg.repo.score.data.ScoreDefinitionItem;

/**
 * Unit tests of {@link ScoreBadgeService}: the version of a computed score selects the
 * definition whose badges are used.
 *
 * @author matthieu
 */
public class ScoreBadgeServiceTest {

	private static final String GREENSCORE = "GREENSCORE";
	private static final String VERSION_2021 = "2021";
	private static final String VERSION_2024 = "2024";
	private static final String CLASS_A = "A";

	private static final NodeRef BADGE_2021_A = new NodeRef("workspace://SpacesStore/greenscore-2021-a");
	private static final NodeRef BADGE_2021_DEFAULT = new NodeRef("workspace://SpacesStore/greenscore-2021-default");

	private ScoreDefinitionService scoreDefinitionService;
	private ScoreBadgeService scoreBadgeService;

	@Before
	public void setUp() {
		scoreDefinitionService = mock(ScoreDefinitionService.class);
		scoreBadgeService = new ScoreBadgeService(scoreDefinitionService);

		ScoreDefinitionItem definition2021 = definition(VERSION_2021,
				List.of(badge(CLASS_A, BADGE_2021_A), badge("default", BADGE_2021_DEFAULT)));
		ScoreDefinitionItem definition2024 = definition(VERSION_2024, null);

		when(scoreDefinitionService.findByCode(GREENSCORE, VERSION_2021)).thenReturn(Optional.of(definition2021));
		when(scoreDefinitionService.findByCode(GREENSCORE, null)).thenReturn(Optional.of(definition2021));
		when(scoreDefinitionService.findByCode(GREENSCORE, VERSION_2024)).thenReturn(Optional.of(definition2024));
	}

	@Test
	public void testBadgeOfTheVersionOfTheScore() {
		assertEquals(Optional.of(BADGE_2021_A), scoreBadgeService.findBadge(GREENSCORE, VERSION_2021, CLASS_A));
	}

	@Test
	public void testVersionWithoutBadgeDoesNotBorrowThoseOfAnotherVersion() {
		assertTrue(scoreBadgeService.findBadge(GREENSCORE, VERSION_2024, CLASS_A).isEmpty());
	}

	@Test
	public void testNoVersionKeepsTheFirstDefinitionOfTheCode() {
		assertEquals(Optional.of(BADGE_2021_A), scoreBadgeService.findBadge(GREENSCORE, null, CLASS_A));
	}

	@Test
	public void testUnknownClassFallsBackOnTheDefaultBadge() {
		assertEquals(Optional.of(BADGE_2021_DEFAULT), scoreBadgeService.findBadge(GREENSCORE, VERSION_2021, "A+"));
	}

	private static ScoreDefinitionItem definition(String version, List<ScoreBadgeListDataItem> badges) {
		ScoreDefinitionItem definition = new ScoreDefinitionItem();
		definition.setCode(GREENSCORE);
		definition.setVersion(version);
		definition.setBadgeList(badges);
		return definition;
	}

	private static ScoreBadgeListDataItem badge(String scoreClass, NodeRef nodeRef) {
		ScoreBadgeListDataItem badge = new ScoreBadgeListDataItem();
		badge.setScoreClass(scoreClass);
		badge.setNodeRef(nodeRef);
		return badge;
	}
}
