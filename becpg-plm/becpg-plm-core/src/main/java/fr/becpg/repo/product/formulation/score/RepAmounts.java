/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.score;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Rounding rules of the packaging eco-organisation amounts, in euro: a euro cent is rounded to
 * its fourth decimal, the sixth of a euro, and each component of a contribution is rounded up.
 *
 * @author matthieu
 */
final class RepAmounts {

	private static final BigDecimal GRAMS_PER_KILO = BigDecimal.valueOf(1000d);

	private static final BigDecimal PERCENT = BigDecimal.valueOf(100d);

	/** A euro cent is rounded to its fourth decimal, the sixth of a euro */
	private static final int EURO_SCALE = 6;

	/** Scale at which the noise of floating point parameters is cleared */
	static final int NOISE_FREE_SCALE = 10;

	private RepAmounts() {
		// Static rules only
	}

	/**
	 * @param grams a weight in grams
	 * @param eurosPerKilo a tariff in euro per kilo
	 * @return the amount, rounded up
	 */
	static BigDecimal perKilo(BigDecimal grams, double eurosPerKilo) {
		return roundUp(grams.multiply(BigDecimal.valueOf(eurosPerKilo)).divide(GRAMS_PER_KILO));
	}

	/**
	 * @param amount an amount in euro
	 * @param rate a rate in percent
	 * @return the share of the amount, rounded up, zero for a zero rate
	 */
	static BigDecimal percentageRoundUp(BigDecimal amount, double rate) {
		if (rate == 0d) {
			return BigDecimal.ZERO;
		}
		return roundUp(amount.multiply(rateOf(rate)));
	}

	/**
	 * @param percent a rate in percent
	 * @return the rate as a fraction of one
	 */
	static BigDecimal rateOf(double percent) {
		return BigDecimal.valueOf(percent).divide(PERCENT);
	}

	/**
	 * @param value a figure computed from floating point parameters, such as a weight in grams
	 * @return the figure cleared of the noise of floating point arithmetic
	 */
	static double noiseFree(double value) {
		return BigDecimal.valueOf(value).setScale(NOISE_FREE_SCALE, RoundingMode.HALF_UP).doubleValue();
	}

	/**
	 * @param euros an amount in euro
	 * @return the amount rounded half up to the fourth decimal of a cent
	 */
	static BigDecimal round(BigDecimal euros) {
		return euros.setScale(EURO_SCALE, RoundingMode.HALF_UP);
	}

	/**
	 * @param euros an amount in euro
	 * @return the amount rounded up to the fourth decimal of a cent
	 */
	static BigDecimal roundUp(BigDecimal euros) {
		// the noise of floating point parameters is cleared first, or it would round a whole amount up
		return euros.setScale(NOISE_FREE_SCALE, RoundingMode.HALF_UP).setScale(EURO_SCALE, RoundingMode.UP);
	}
}
