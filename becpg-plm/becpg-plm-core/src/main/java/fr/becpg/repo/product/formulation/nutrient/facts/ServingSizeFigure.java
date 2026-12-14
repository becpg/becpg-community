/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation.nutrient.facts;

import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.regex.Pattern;

import fr.becpg.repo.product.data.constraints.ProductUnit;

/**
 * Writes the serving size figure of a nutrition facts panel (#36056).
 * <p>
 * The FDA and Health Canada state a metric serving in whole grams or millilitres, rounded to the
 * nearest unit: 37.5 g is printed 38g. Only the printed figure is rounded; the nutrient values of the
 * panel stay computed on the real serving. A serving below one unit keeps its decimals so that the
 * panel never reads a 0 g or a doubled serving, and the other units (oz, cup...) keep two decimals.
 * </p>
 *
 * @author matthieu
 */
final class ServingSizeFigure {

	/** Serving size shown without trailing zeros: "55g" and not "55.0g". */
	private static final String DECIMAL_PATTERN = "#.##";

	private static final String WHOLE_PATTERN = "#";

	private static final double SMALLEST_WHOLE_SERVING = 1d;

	private ServingSizeFigure() {
	}

	/**
	 * Formats the serving size figure, without its unit.
	 *
	 * @param servingSize the serving size, in its unit
	 * @param unit the unit of the serving size, may be {@code null}
	 * @param numberLocale the locale giving the decimal separator
	 * @return the figure to print
	 */
	static String format(double servingSize, ProductUnit unit, Locale numberLocale) {
		DecimalFormat format = new DecimalFormat(isWholeServing(servingSize, unit) ? WHOLE_PATTERN : DECIMAL_PATTERN,
				DecimalFormatSymbols.getInstance(numberLocale));
		format.setRoundingMode(RoundingMode.HALF_UP);
		return format.format(servingSize);
	}

	/**
	 * Tells whether a serving wording typed by the user already states the serving weight as it is,
	 * decimals included ("37.5g", "37,5 g"), so that the rounded weight is not appended to it.
	 *
	 * @param wording the serving wording
	 * @param servingSize the serving size, may be {@code null}
	 * @param unit the unit of the serving size, may be {@code null}
	 * @return {@code true} when the wording holds the figure followed by its unit
	 */
	static boolean isStatedIn(String wording, Double servingSize, ProductUnit unit) {
		if ((servingSize == null) || (unit == null)) {
			return false;
		}
		String figure = new DecimalFormat(DECIMAL_PATTERN, DecimalFormatSymbols.getInstance(Locale.US)).format(servingSize);
		String anySeparator = Pattern.quote(figure).replace(".", "\\E[.,]\\Q");
		return Pattern.compile("(^|[^0-9.,])" + anySeparator + "\\s*" + Pattern.quote(unit.toString()) + "(?![A-Za-z])", Pattern.CASE_INSENSITIVE)
				.matcher(wording).find();
	}

	private static boolean isWholeServing(double servingSize, ProductUnit unit) {
		return ((unit == ProductUnit.g) || (unit == ProductUnit.mL)) && (servingSize >= SMALLEST_WHOLE_SERVING);
	}
}
