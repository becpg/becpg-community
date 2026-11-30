package fr.becpg.repo.activity.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Optional;

import org.junit.Test;

/**
 * Unit tests of the state transition of a data list, which decides whether a validation activity is recorded.
 *
 * @author valentin
 */
public class DataListStateTransitionTest {

	private static final String VALID = "Valid";

	private static final String TO_VALIDATE = "ToValidate";

	private static final String BLANK = "";

	@Test
	public void validatingListIsATransition() {
		Optional<DataListStateTransition> transition = DataListStateTransition.between(TO_VALIDATE, VALID);

		assertEquals(Optional.of(new DataListStateTransition(TO_VALIDATE, VALID)), transition);
	}

	@Test
	public void reopeningListIsATransition() {
		Optional<DataListStateTransition> transition = DataListStateTransition.between(VALID, TO_VALIDATE);

		assertEquals(Optional.of(new DataListStateTransition(VALID, TO_VALIDATE)), transition);
	}

	@Test
	public void validatingListWithoutStateStartsFromToValidate() {
		Optional<DataListStateTransition> transition = DataListStateTransition.between(null, VALID);

		assertEquals(Optional.of(new DataListStateTransition(TO_VALIDATE, VALID)), transition);
	}

	@Test
	public void reopeningListToBlankStateEndsOnToValidate() {
		Optional<DataListStateTransition> transition = DataListStateTransition.between(VALID, BLANK);

		assertEquals(Optional.of(new DataListStateTransition(VALID, TO_VALIDATE)), transition);
	}

	@Test
	public void unchangedStateIsNoTransition() {
		assertTrue(DataListStateTransition.between(VALID, VALID).isEmpty());
	}

	@Test
	public void initialisingListToValidateIsNoTransition() {
		assertTrue(DataListStateTransition.between(null, TO_VALIDATE).isEmpty());
	}

	@Test
	public void missingStateOnBothSidesIsNoTransition() {
		assertTrue(DataListStateTransition.between(null, null).isEmpty());
	}
}
