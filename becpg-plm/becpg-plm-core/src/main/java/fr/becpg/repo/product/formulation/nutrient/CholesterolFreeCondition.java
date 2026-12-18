package fr.becpg.repo.product.formulation.nutrient;

import java.util.Map;
import java.util.Objects;

import fr.becpg.repo.product.data.productList.NutListDataItem;

/**
 * <p>Conditions of the Canadian "free of cholesterol" claim (Health Canada, table of permitted
 * nutrient content statements, items 19 and 27): less than 2 mg of cholesterol, at most 2 g of
 * saturated and trans fatty acids, and at most 15 % of the energy from them. Only a product meeting
 * them may declare its cholesterol as 0 mg.</p>
 *
 * <p>The amounts are those of a serving, or of 100 g when the product has no serving size: the
 * Canadian reference amount is not known to beCPG. A product without saturated fatty acid line
 * cannot be assessed and does not meet the conditions.</p>
 *
 * @param cholesterol the cholesterol, in mg
 * @param saturatedAndTransFat the saturated and trans fatty acids, in g, {@code null} when unknown
 * @param energy the energy, in kcal, {@code null} when unknown
 * @author matthieu
 */
public record CholesterolFreeCondition(double cholesterol, Double saturatedAndTransFat, Double energy) {

	private static final double CHOLESTEROL_THRESHOLD_MG = 2d;

	private static final double SATURATED_AND_TRANS_FAT_LIMIT_G = 2d;

	private static final double ENERGY_SHARE_LIMIT = 0.15d;

	private static final double FAT_ENERGY_KCAL_PER_G = 9d;

	private static final String MILLIGRAM = "mg";

	private static final String MICROGRAM = "µg";

	/**
	 * <p>Reads the conditions on the nutrient lines of a product.</p>
	 *
	 * @param linesByCode the nutrient lines of the product, by nutrient code
	 * @param servingSizeInKg the serving size of the product in kg, {@code null} to assess 100 g
	 * @return the conditions, {@code null} when the product has no cholesterol line
	 */
	public static CholesterolFreeCondition of(Map<String, NutListDataItem> linesByCode, Double servingSizeInKg) {
		NutListDataItem cholesterolLine = linesByCode.get(NutrientCode.Cholesterol);
		if ((cholesterolLine == null) || (cholesterolLine.getValue() == null)) {
			return null;
		}
		double basis = ((servingSizeInKg != null) && (servingSizeInKg > 0d)) ? servingSizeInKg * 10d : 1d;
		Double saturatedFat = gramsOf(linesByCode.get(NutrientCode.FatSaturated), basis);
		Double transFat = gramsOf(linesByCode.get(NutrientCode.FatTrans), basis);
		Double saturatedAndTransFat = null;
		if (saturatedFat != null) {
			saturatedAndTransFat = saturatedFat + Objects.requireNonNullElse(transFat, 0d);
		}
		return new CholesterolFreeCondition(gramsOf(cholesterolLine, basis) * 1000d, saturatedAndTransFat, energyOf(linesByCode, basis));
	}

	/**
	 * <p>Tells whether the product meets the "free of cholesterol" conditions.</p>
	 *
	 * @return {@code true} when every condition is met
	 */
	public boolean isMet() {
		if ((cholesterol >= CHOLESTEROL_THRESHOLD_MG) || (saturatedAndTransFat == null) || (saturatedAndTransFat > SATURATED_AND_TRANS_FAT_LIMIT_G)) {
			return false;
		}
		if (saturatedAndTransFat == 0d) {
			return true;
		}
		return (energy != null) && (energy > 0d) && (((saturatedAndTransFat * FAT_ENERGY_KCAL_PER_G) / energy) <= ENERGY_SHARE_LIMIT);
	}

	private static Double energyOf(Map<String, NutListDataItem> linesByCode, double basis) {
		NutListDataItem energyLine = linesByCode.getOrDefault(NutrientCode.EnergykcalUS, linesByCode.get(NutrientCode.Energykcal));
		return ((energyLine == null) || (energyLine.getValue() == null)) ? null : energyLine.getValue() * basis;
	}

	private static Double gramsOf(NutListDataItem line, double basis) {
		if ((line == null) || (line.getValue() == null)) {
			return null;
		}
		return line.getValue() * basis * gramFactor(line.getUnit());
	}

	private static double gramFactor(String unit) {
		if (unit == null) {
			return 1d;
		}
		if (unit.startsWith(MILLIGRAM)) {
			return 0.001d;
		}
		return unit.startsWith(MICROGRAM) ? 0.000001d : 1d;
	}
}
