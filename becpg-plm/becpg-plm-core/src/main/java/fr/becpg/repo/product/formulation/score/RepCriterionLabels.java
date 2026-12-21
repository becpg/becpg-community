/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import org.alfresco.service.cmr.dictionary.ConstraintDefinition;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.namespace.QName;

import fr.becpg.repo.dictionary.constraint.DynListConstraint;
import fr.becpg.repo.entity.EntityDictionaryService;

/**
 * Names a criterion of the packaging eco-organisation as the user selected it: the label of its
 * value in the list of the property holding it, such as « Plastique rigide et noir de carbone »
 * for the malus {@code C27M_100001}, rather than its code.
 *
 * @author matthieu
 */
final class RepCriterionLabels {

	private final EntityDictionaryService entityDictionaryService;

	/**
	 * @param entityDictionaryService the dictionary the list of values of a property is read from
	 */
	RepCriterionLabels(EntityDictionaryService entityDictionaryService) {
		this.entityDictionaryService = entityDictionaryService;
	}

	/**
	 * @param property the property holding the criterion, such as {@code gs1:sortingMalusCriteria}
	 * @param code the code of the criterion
	 * @return the label of the criterion in the language of the user, its code when its list does not name it
	 */
	String labelOf(QName property, String code) {
		PropertyDefinition definition = entityDictionaryService.getProperty(property);
		if ((definition == null) || (code == null)) {
			return code;
		}
		for (ConstraintDefinition constraint : definition.getConstraints()) {
			if (constraint.getConstraint() instanceof DynListConstraint listOfValues) {
				String label = listOfValues.getDisplayLabel(code);
				return (label == null) || label.isBlank() ? code : label;
			}
		}
		return code;
	}

	/**
	 * Writes a label to follow a word in a sentence: « Emballages de groupement » becomes « emballages de
	 * groupement » after « Malus », while a label opening on an acronym, « PVC », is kept as it is.
	 *
	 * @param label a label, may be {@code null}
	 * @return the label with its first letter in lower case when only that letter is a capital
	 */
	static String asContinuation(String label) {
		if ((label == null) || (label.length() < 2) || !Character.isUpperCase(label.charAt(0)) || !Character.isLowerCase(label.charAt(1))) {
			return label;
		}
		return Character.toLowerCase(label.charAt(0)) + label.substring(1);
	}
}
