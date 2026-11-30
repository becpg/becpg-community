/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.activity.data;

import java.io.Serializable;
import java.util.Objects;
import java.util.Optional;

import fr.becpg.model.EntityListState;

/**
 * Change of the validation state of a data list, from one state to another.
 *
 * A list without any state is to be validated, so a missing or blank state is read as {@link EntityListState#ToValidate}.
 *
 * @param beforeState the state of the list before the change
 * @param afterState the state of the list after the change
 * @author valentin
 */
public record DataListStateTransition(String beforeState, String afterState) {

	/**
	 * Builds the transition between two raw values of the list state property.
	 *
	 * @param before the property value before the update, possibly null
	 * @param after the property value after the update, possibly null
	 * @return the transition, or empty when the effective state did not change
	 */
	public static Optional<DataListStateTransition> between(Serializable before, Serializable after) {
		String beforeState = effectiveState(before);
		String afterState = effectiveState(after);
		if (Objects.equals(beforeState, afterState)) {
			return Optional.empty();
		}
		return Optional.of(new DataListStateTransition(beforeState, afterState));
	}

	private static String effectiveState(Serializable state) {
		if ((state == null) || state.toString().isBlank()) {
			return EntityListState.ToValidate.toString();
		}
		return state.toString();
	}
}
