/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.alfresco.service.cmr.dictionary.ConstraintDefinition;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.model.GS1Model;
import fr.becpg.repo.dictionary.constraint.DynListConstraint;
import fr.becpg.repo.entity.EntityDictionaryService;

/**
 * Unit tests of {@link RepCriterionLabels}: how a bonus or malus criterion is named in the score breakdown.
 *
 * @author matthieu
 */
public class RepCriterionLabelsTest {

	private static final String MALUS_CODE = "C27M_100001";

	private static final String MALUS_LABEL = "Plastique rigide et noir de carbone";

	private EntityDictionaryService entityDictionaryService;

	private DynListConstraint listOfValues;

	private RepCriterionLabels labels;

	@Before
	public void setUp() {
		entityDictionaryService = mock(EntityDictionaryService.class);
		listOfValues = mock(DynListConstraint.class);
		ConstraintDefinition constraint = mock(ConstraintDefinition.class);
		when(constraint.getConstraint()).thenReturn(listOfValues);
		PropertyDefinition definition = mock(PropertyDefinition.class);
		when(definition.getConstraints()).thenReturn(List.of(constraint));
		when(entityDictionaryService.getProperty(GS1Model.PROP_SORTING_MALUS_CRITERIA)).thenReturn(definition);
		labels = new RepCriterionLabels(entityDictionaryService);
	}

	@Test
	public void aCriterionIsNamedByTheLabelOfItsListValue() {
		when(listOfValues.getDisplayLabel(MALUS_CODE)).thenReturn(MALUS_LABEL);

		assertEquals(MALUS_LABEL, labels.labelOf(GS1Model.PROP_SORTING_MALUS_CRITERIA, MALUS_CODE));
	}

	@Test
	public void aCriterionWithoutLabelKeepsItsCode() {
		when(listOfValues.getDisplayLabel(MALUS_CODE)).thenReturn(" ");

		assertEquals(MALUS_CODE, labels.labelOf(GS1Model.PROP_SORTING_MALUS_CRITERIA, MALUS_CODE));
	}

	@Test
	public void aPropertyWithoutListKeepsTheCode() {
		assertEquals(MALUS_CODE, labels.labelOf(GS1Model.PROP_SORTING_BONUS_CRITERIA, MALUS_CODE));
	}

	@Test
	public void aLabelFollowingAWordStartsInLowerCase() {
		assertEquals("emballages de groupement", RepCriterionLabels.asContinuation("Emballages de groupement"));
	}

	@Test
	public void aLabelOpeningOnAnAcronymIsKept() {
		assertEquals("PVC et PS", RepCriterionLabels.asContinuation("PVC et PS"));
		assertEquals("C27M_1009", RepCriterionLabels.asContinuation("C27M_1009"));
		assertNull(RepCriterionLabels.asContinuation(null));
	}
}
