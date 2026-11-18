package fr.becpg.repo.product.formulation.nutrient;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Formats the labelled values of one nutrient for one regulation. A value rounded
 * with a step declared by the product is shown as it was rounded: the display rules
 * of the regulation (such as the European {@code "< 0,01"} for salt) are written for
 * its own rounding and would hide the extra precision. The value keeps the decimals of
 * the step, trailing zeros included (salt at 0.001 g shows {@code 1,020}).
 *
 * @param roundingStep the step declared by the product the value was rounded with, {@code null} for the rule of the regulation
 * @param nutCode the regulatory code of the nutrient
 * @param measurementPrecision the measurement precision of the nutrient line
 * @param locale the locale driving the number formatting
 * @param regulationKey the key of the regulation
 * @author matthieu
 */
record RoundedNutrientDisplay(Double roundingStep, String nutCode, String measurementPrecision, Locale locale, String regulationKey) {

	private static final String INTEGER_PATTERN = "#,##0";
	private static final String DECIMAL_SEPARATOR = ".";
	private static final String DECIMAL_DIGIT = "0";

	/**
	 * Formats a value of the nutrient.
	 *
	 * @param value the raw value, in {@code nutUnit}, may be {@code null}
	 * @param roundedValue the rounded value, in the unit of the regulation
	 * @param nutUnit the unit of the raw value, may be {@code null}
	 * @return the text to display, {@code null} when there is no value
	 */
	String format(Double value, Double roundedValue, String nutUnit) {
		if (value == null) {
			return null;
		}
		if ((roundingStep != null) && (roundedValue != null)) {
			return new DecimalFormat(stepPattern(), new DecimalFormatSymbols(locale)).format(roundedValue);
		}
		return RegulationFormulationHelper.displayValue(value, roundedValue, nutCode, measurementPrecision, locale, regulationKey, nutUnit);
	}

	private String stepPattern() {
		int decimals = Math.max(0, BigDecimal.valueOf(roundingStep).stripTrailingZeros().scale());
		return decimals == 0 ? INTEGER_PATTERN : INTEGER_PATTERN + DECIMAL_SEPARATOR + DECIMAL_DIGIT.repeat(decimals);
	}
}
