package fr.becpg.repo.product.formulation.nutrient;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.alfresco.util.Pair;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.core.io.ClassPathResource;

import fr.becpg.common.csv.CSVReader;

/**
 * <p>Abstract AbstractNutrientRegulation class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
public abstract class AbstractNutrientRegulation implements NutrientRegulation {

	/** Constant <code>logger</code> */
	protected static Log logger = LogFactory.getLog(AbstractNutrientRegulation.class);



	protected class NutrientDefinition {
		private Integer sort;
		private Integer depthLevel;
		private Boolean mandatory;
		private Boolean optional;
		private Boolean bold;
		private Double gda;
		private Double ul;
		private String unit;
		private Boolean showGDAPerc;

		public Integer getDepthLevel() {
			return depthLevel;
		}

		public NutrientDefinition(Integer sort, Integer depthLevel, Boolean mandatory, Boolean optional, Boolean bold, Double gda, Double ul,
				String unit, Boolean showGDAPerc) {
			super();
			this.sort = sort;
			this.depthLevel = depthLevel;
			this.mandatory = mandatory;
			this.optional = optional;
			this.bold = bold;
			this.gda = gda;
			this.ul = ul;
			this.unit = unit;
			this.showGDAPerc = showGDAPerc;
		}

		public Integer getSort() {
			return sort;
		}

		public Boolean getBold() {
			return bold;
		}

		public Boolean getMandatory() {
			return mandatory;
		}

		public Boolean getOptional() {
			return optional;
		}

		public Double getGda() {
			return gda;
		}

		public Double getUl() {
			return ul;
		}

		public String getUnit() {
			return unit;
		}

		public Boolean getShowGDAPerc() {
			return showGDAPerc;
		}

	}

	private Map<String, NutrientDefinition> definitions = null;



	private String path;
	
	/**
	 * <p>Constructor for AbstractNutrientRegulation.</p>
	 *
	 * @param path a {@link java.lang.String} object.
	 */
	protected AbstractNutrientRegulation(String path) {
		this.path = path;

	}

	/**
	 * <p>loadRegulation.</p>
	 */
	private void loadRegulation() {
		definitions = new LinkedHashMap<>();
		ClassPathResource resource = new ClassPathResource(path);
		try (InputStream in = resource.getInputStream();
				InputStreamReader inReader = new InputStreamReader(in, StandardCharsets.UTF_8);
				CSVReader csvReader = new CSVReader(inReader, ';', '"', 1)) {
			String[] line = null;
			// nutCode charactName sort depthLevel mandatory optionnal bold gda ul
			while ((line = csvReader.readNext()) != null) {
				definitions.put(line[0],
						new NutrientDefinition(parseInt(line[2]), parseInt(line[3]), "true".equals(line[4]), "true".equals(line[5]),
								"true".equals(line[6]), parseDouble(line[7]), parseDouble(line[8]), line[9], "true".equals(line[10])));
			}
		} catch (IOException e) {
			logger.error(e, e);
		}
	}

	/**
	 * <p>parseDouble.</p>
	 *
	 * @param value a {@link java.lang.String} object
	 * @return a {@link java.lang.Double} object
	 */
	private Double parseDouble(String value) {
		if (value != null && !value.trim().isEmpty()) {
			return Double.valueOf(value.trim().replace(",", "."));
		}

		return null;
	}

	/**
	 * <p>parseInt.</p>
	 *
	 * @param value a {@link java.lang.String} object
	 * @return a {@link java.lang.Integer} object
	 */
	private Integer parseInt(String value) {
		if (value != null && !value.isEmpty()) {
			return Integer.valueOf(value);
		}

		return null;
	}

	/** {@inheritDoc} */
	@Override
	public NutrientDefinition getNutrientDefinition(String nutCode) {
		//Defers loading
		if (definitions == null) {
			loadRegulation();
		}
		return definitions.get(nutCode);
	}

	/** {@inheritDoc} */
	@Override
	public Double round(Double value, String nutrientTypeCode, String nutUnit) {
		return round(value, nutrientTypeCode, nutUnit, NutrientToleranceCriteria.NONE);
	}

	/** {@inheritDoc} */
	@Override
	public Double round(Double value, String nutrientTypeCode, String nutUnit, NutrientToleranceCriteria criteria) {

		if (value == null) {
			return null;
		}
		if (Double.isInfinite(value) || Double.isNaN(value)) {
			return 0.0;
		}
		if (nutrientTypeCode != null && !nutrientTypeCode.isEmpty()) {
			return roundByCode(toRegulUnit(value, nutrientTypeCode, nutUnit), nutrientTypeCode, criteria);
		}
		return roundValue(value, 1d);
	}
	
	/** {@inheritDoc} */
	@Override
	public Pair<Double,Double> tolerances(Double value, String nutrientTypeCode, String nutUnit) {
		return tolerances(value, nutrientTypeCode, nutUnit, false);
	}

	/** {@inheritDoc} */
	@Override
	public Pair<Double,Double> tolerances(Double value, String nutrientTypeCode, String nutUnit, boolean isClaimed) {
		return tolerances(value, nutrientTypeCode, nutUnit, NutrientToleranceCriteria.ofClaim(isClaimed));
	}

	/** {@inheritDoc} */
	@Override
	public Pair<Double,Double> tolerances(Double value, String nutrientTypeCode, String nutUnit, NutrientToleranceCriteria criteria) {

		if (value == null) {
			return null;
		}

		if (Double.isInfinite(value) || Double.isNaN(value)) {
			return null;
		}
		if (nutrientTypeCode != null && !nutrientTypeCode.isEmpty()) {
			return tolerancesByCode(toRegulUnit(value, nutrientTypeCode, nutUnit), nutrientTypeCode, criteria);
		}
		return null;
	}



	/**
	 * <p>Converts a value expressed in the unit of the nutrient list to the unit of the regulation.</p>
	 *
	 * <p>The rounded values stored on the nutrient list are expressed in the unit of the regulation
	 * (eg. g for the EU sodium) whereas the raw values are expressed in the unit of the nutrient
	 * itself (eg. mg/100g): every rule reading a raw value has to go through this method first.</p>
	 *
	 * @param value a {@link java.lang.Double} object
	 * @param nutrientTypeCode a {@link java.lang.String} object
	 * @param nutUnit a {@link java.lang.String} object
	 * @return a {@link java.lang.Double} object
	 */
	protected Double toRegulUnit(Double value, String nutrientTypeCode, String nutUnit) {
		String regulUnit = nutUnit;
		NutrientDefinition def = getNutrientDefinition(nutrientTypeCode);
		if (def != null) {
			regulUnit = def.getUnit();
		}
		if (logger.isDebugEnabled()) {
			logger.debug("toRegulUnit : nutrientTypeCode " + nutrientTypeCode + " value " + value + " nutUnit " + nutUnit + " regulUnit "
					+ regulUnit);
		}
		return convertValue(value, nutUnit, regulUnit);
	}

	/** {@inheritDoc} */
	@Override
	public String displayValue(Double value, Double roundedValue, String nutrientTypeCode, String measurementPrecision, Locale locale) {
		return displayValue(value, roundedValue, nutrientTypeCode, measurementPrecision, locale, null);
	}

	/** {@inheritDoc} */
	@Override
	public String displayValue(Double value, Double roundedValue, String nutrientTypeCode, String measurementPrecision, Locale locale,
			String nutUnit) {
		if (nutrientTypeCode != null && !nutrientTypeCode.isEmpty()) {
			return displayValueByCode(toRegulUnit(value, nutrientTypeCode, nutUnit), roundedValue, nutrientTypeCode, measurementPrecision, locale);
		}
		return formatDouble(roundedValue, locale);
	}

	/**
	 * <p>formatDouble.</p>
	 *
	 * @param value a {@link java.lang.Double} object.
	 * @param locale a {@link java.util.Locale} object.
	 * @return a {@link java.lang.String} object.
	 */
	protected String formatDouble(Double value, Locale locale) {
		if (value != null) {
			DecimalFormatSymbols symbols = new DecimalFormatSymbols(locale);
			DecimalFormat df = new DecimalFormat("#,###.######", symbols);
			return df.format(value);
		} else {
			return null;
		}
	}

	/**
	 * <p>roundValue.</p>
	 *
	 * @param value a {@link java.lang.Double} object.
	 * @param delta a {@link java.lang.Double} object.
	 * @return a {@link java.lang.Double} object.
	 */
	protected Double roundValue(Double value, Double delta) {
		if (value != null && delta!=null ) {
			
			if(delta == 0) {
				return 0d;
			}
			
			return BigDecimal.valueOf(delta).multiply(BigDecimal.valueOf(value).divide(BigDecimal.valueOf(delta), MathContext.DECIMAL64)
			        .setScale(0, RoundingMode.HALF_UP)).doubleValue();

		} else {
			return null;
		}
	}

	/**
	 * <p>isVitamin.</p>
	 *
	 * @param nutrientTypeCode a {@link java.lang.String} object.
	 * @return a boolean.
	 */
	protected boolean isVitamin(String nutrientTypeCode) {
		if (nutrientTypeCode != null) {
			if (nutrientTypeCode.equals(NutrientCode.FolicAcid) || nutrientTypeCode.equals(NutrientCode.VitA)
					|| nutrientTypeCode.equals(NutrientCode.VitC) || nutrientTypeCode.equals(NutrientCode.VitD)
					|| nutrientTypeCode.equals(NutrientCode.VitE) || nutrientTypeCode.equals(NutrientCode.VitK1)
					|| nutrientTypeCode.equals(NutrientCode.VitK2) || nutrientTypeCode.equals(NutrientCode.VitB1)
					|| nutrientTypeCode.equals(NutrientCode.VitB2) || nutrientTypeCode.equals(NutrientCode.VitB3)
					|| nutrientTypeCode.equals(NutrientCode.PantoAcid) || nutrientTypeCode.equals(NutrientCode.VitB6)
					|| nutrientTypeCode.equals(NutrientCode.VitB12) || nutrientTypeCode.equals(NutrientCode.Thiamin)
					|| nutrientTypeCode.equals(NutrientCode.Riboflavin) || nutrientTypeCode.equals(NutrientCode.Niacin)
					|| nutrientTypeCode.equals(NutrientCode.Folate) || nutrientTypeCode.equals(NutrientCode.FolateDFE)
					|| nutrientTypeCode.equals(NutrientCode.Biotin) || nutrientTypeCode.equals(NutrientCode.Choline)
					|| nutrientTypeCode.equals(NutrientCode.Retinol) || nutrientTypeCode.equals(NutrientCode.BetaCarotene)
					|| nutrientTypeCode.equals(NutrientCode.BetaCrypt) || nutrientTypeCode.equals(NutrientCode.Lycopene)
					|| nutrientTypeCode.equals(NutrientCode.AlphaCarot) || nutrientTypeCode.equals(NutrientCode.ProvitaminA)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * <p>isMineral.</p>
	 *
	 * @param nutrientTypeCode a {@link java.lang.String} object.
	 * @return a boolean.
	 */
	protected boolean isMineral(String nutrientTypeCode) {
		if (nutrientTypeCode != null) {
			if (nutrientTypeCode.equals(NutrientCode.Calcium) || nutrientTypeCode.equals(NutrientCode.Sodium)
					|| nutrientTypeCode.equals(NutrientCode.Potassium) || nutrientTypeCode.equals(NutrientCode.Iron)
					|| nutrientTypeCode.equals(NutrientCode.Salt) || nutrientTypeCode.equals(NutrientCode.Copper)
					|| nutrientTypeCode.equals(NutrientCode.Phosphorus) || nutrientTypeCode.equals(NutrientCode.Magnesium)
					|| nutrientTypeCode.equals(NutrientCode.Zinc) || nutrientTypeCode.equals(NutrientCode.Iodine)
					|| nutrientTypeCode.equals(NutrientCode.Selenium) || nutrientTypeCode.equals(NutrientCode.Fluoride)
					|| nutrientTypeCode.equals(NutrientCode.Manganese) || nutrientTypeCode.equals(NutrientCode.Chromium)
					|| nutrientTypeCode.equals(NutrientCode.Starch) || nutrientTypeCode.equals(NutrientCode.Molybdenum)
					|| nutrientTypeCode.equals(NutrientCode.Chloride)) {
				return true;
			}
		}
		return false;
	}

	/** {@inheritDoc} */
	public Double convertValue(Double value, String nutUnit, String regulUnit) {

		if (value != null && nutUnit != null && regulUnit != null) {
			// convert mg to g
			double coef = 1d;
			if (nutUnit.startsWith("mg") && regulUnit.startsWith("g")) {
				coef = 1000;
			} else if (nutUnit.startsWith("µg") && regulUnit.startsWith("g")) {
				coef = 1000000;
			} else if (nutUnit.startsWith("µg") && regulUnit.startsWith("mg")) {
				coef = 1000;
			} else if (nutUnit.startsWith("g") && regulUnit.startsWith("mg")) {
				coef = 0.001;
			} else if (nutUnit.startsWith("g") && regulUnit.startsWith("µg")) {
				coef = 0.000001;
			} else if (nutUnit.startsWith("mg") && regulUnit.startsWith("µg")) {
				coef = 0.001;
			}
			if (logger.isDebugEnabled()) {
				logger.debug("value " + value + " coef " + coef);
			}
			return value / coef;
		} else {
			return value;
		}
	}

	/*
	 * (***) NOTES FOR ROUNDING % Daily Value (DV):
	 * 
	 * To calculate % DV, divide either the actual (unrounded) quantitative amount or the declared (rounded) amount by the appropriate RDI or DRV. Use whichever amount will provide the greatest
	 * consistency on the food label and prevent unnecessary consumer confusion 109.9(d)(7)(2). When %DV values fall between two whole numbers, rounding shall be as follows: for values exactly halfway
	 * between two whole numbers or higher (e.g., 2.5 to 2.990 the values shall round up (e.g., 3%) for values less than halfway between two whole numbers (e.g., 2.01 to 2.49) the values shall round
	 * down (e.g., 2%).
	 */
	/** {@inheritDoc} */
	@Override
	public Double roundGDA(Double value, String nutrientTypeCode) {
		if (value == null) {
			return null;
		}
		return roundValue(value, 1d);
	}

	/**
	 * <p>roundByCode.</p>
	 *
	 * @param value a {@link java.lang.Double} object.
	 * @param nutrientTypeCode a {@link java.lang.String} object.
	 * @return a {@link java.lang.Double} object.
	 */
	protected abstract Double roundByCode(Double value, String nutrientTypeCode);

	/**
	 * <p>Rounds a value in the unit of the regulation, knowing what the product says about the line.
	 * Overridden by the regulations whose rounding depends on the product; by default the value is
	 * rounded alone.</p>
	 *
	 * @param value the value, in the unit of the regulation
	 * @param nutrientTypeCode the nutrient code
	 * @param criteria what is known about the line and the product
	 * @return the rounded value
	 */
	protected Double roundByCode(Double value, String nutrientTypeCode, NutrientToleranceCriteria criteria) {
		return roundByCode(value, nutrientTypeCode);
	}

	
	/**
	 * <p>displayValueByCode.</p>
	 *
	 * @param value a {@link java.lang.Double} object.
	 * @param roundedValue a {@link java.lang.Double} object.
	 * @param nutrientTypeCode a {@link java.lang.String} object.
	 * @param locale a {@link java.util.Locale} object.
	 * @return a {@link java.lang.String} object.
	 * @param measurementPrecision a {@link java.lang.String} object
	 */
	protected String displayValueByCode(Double value, Double roundedValue, String nutrientTypeCode, String measurementPrecision, Locale locale) {
		return formatDouble(roundedValue, locale);
	}
	

	/**
	 * <p>tolerancesByCode.</p>
	 *
	 * @param value a {@link java.lang.Double} object
	 * @param nutrientTypeCode a {@link java.lang.String} object
	 * @return a {@link org.alfresco.util.Pair} object
	 */
	protected Pair<Double, Double> tolerancesByCode(Double value, String nutrientTypeCode) {
		return null;
	}

	/**
	 * <p>tolerancesByCode.</p>
	 *
	 * <p>Claim-aware variant. By default it ignores the claim flag and delegates to the standard
	 * {@link #tolerancesByCode(Double, String)}. Regulations that support claim tolerances
	 * (EU Table 3) override this method.</p>
	 *
	 * @param value a {@link java.lang.Double} object
	 * @param nutrientTypeCode a {@link java.lang.String} object
	 * @param isClaimed whether the nutrient is subject to a claim
	 * @return a {@link org.alfresco.util.Pair} object
	 */
	protected Pair<Double, Double> tolerancesByCode(Double value, String nutrientTypeCode, boolean isClaimed) {
		return tolerancesByCode(value, nutrientTypeCode);
	}

	/**
	 * <p>tolerancesByCode.</p>
	 *
	 * <p>Criteria-aware variant. By default it only keeps the claim flag and delegates to
	 * {@link #tolerancesByCode(Double, String, boolean)}. Regulations that tell added nutrients
	 * apart (Canadian class I) override this method.</p>
	 *
	 * @param value a {@link java.lang.Double} object expressed in the unit of the regulation
	 * @param nutrientTypeCode a {@link java.lang.String} object
	 * @param criteria what is known about the nutrient line
	 * @return the (maximum, minimum) tolerated values, or {@code null} when the regulation has none
	 */
	protected Pair<Double, Double> tolerancesByCode(Double value, String nutrientTypeCode, NutrientToleranceCriteria criteria) {
		return tolerancesByCode(value, nutrientTypeCode, criteria.claimed());
	}

}
