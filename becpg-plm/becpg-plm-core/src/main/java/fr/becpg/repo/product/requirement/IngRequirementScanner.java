package fr.becpg.repo.product.requirement;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.helper.MLTextHelper;
import fr.becpg.repo.product.data.EffectiveFilters;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.ProductSpecificationData;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.ForbiddenIngListDataItem;
import fr.becpg.repo.product.data.productList.IngListDataItem;
import fr.becpg.repo.regulatory.RegulatoryHelper;
import fr.becpg.repo.regulatory.RequirementDataType;
import fr.becpg.repo.regulatory.RequirementListDataItem;
import fr.becpg.repo.regulatory.RequirementType;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;

/**
 * <p>
 * IngRequirementScanner class.
 * </p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
public class IngRequirementScanner extends AbstractRequirementScanner<ForbiddenIngListDataItem> {

	/** Constant <code>logger</code> */
	private static Log logger = LogFactory.getLog(IngRequirementScanner.class);

	/** Constant <code>MESSAGE_NOTAUTHORIZED_ING="message.formulate.notauhorized.ing"</code> */
	private static final String MESSAGE_NOTAUTHORIZED_ING = "message.formulate.notauhorized.ing";

	/** Constant <code>MESSAGE_FORBIDDEN_ING="message.formulate.ingredient.forbidden"</code> */
	private static final String MESSAGE_FORBIDDEN_ING = "message.formulate.ingredient.forbidden";

	AlfrescoRepository<RepositoryEntity> alfrescoRepository;

	/**
	 * <p>
	 * Setter for the field <code>alfrescoRepository</code>.
	 * </p>
	 *
	 * @param alfrescoRepository
	 *            a {@link fr.becpg.repo.repository.AlfrescoRepository} object.
	 */
	public void setAlfrescoRepository(AlfrescoRepository<RepositoryEntity> alfrescoRepository) {
		this.alfrescoRepository = alfrescoRepository;
	}

	/** {@inheritDoc} */
	@Override
	public List<RequirementListDataItem> checkRequirements(ProductData productData, List<ProductSpecificationData> specifications) {

		List<RequirementListDataItem> reqCtrlMap = new ArrayList<>();

		if ((productData.getIngList() != null) && !productData.getIngList().isEmpty()) {

			for (Map.Entry<ProductSpecificationData, List<ForbiddenIngListDataItem>> entry : extractRequirements(specifications).entrySet()) {
				boolean checkAutorized = false;

				List<ForbiddenIngListDataItem> requirements = entry.getValue();
				ProductSpecificationData specification = entry.getKey();

				Set<NodeRef> visited = new HashSet<>();
				Map<String, List<NodeRef>> sources = new HashMap<>();

				if (productData.hasCompoListEl(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {
					for (CompoListDataItem compoListDataItem : productData.getCompoList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {
						if ((compoListDataItem.getProduct() != null)
								&& ((compoListDataItem.getQtySubFormula() != null) && (compoListDataItem.getQtySubFormula() > 0))) {
							ProductData componentProductData = (ProductData) alfrescoRepository.findOne(compoListDataItem.getProduct());
							checkILOfPart(compoListDataItem.getProduct(), compoListDataItem.getDeclType(), componentProductData, requirements,
									specification, sources, visited, productData);
						}
					}
				}

				for (ForbiddenIngListDataItem fil : requirements) {
					if (!RequirementType.Authorized.equals(fil.getReqType())) {
						processForbiddenRequirements(specification, productData, fil, reqCtrlMap, sources);
					} else {
						checkAutorized = true;
					}
				}

				if (checkAutorized) {
					processAuthorizedRequirements(productData, requirements, specification, reqCtrlMap);

				}
			}
		}

		return reqCtrlMap;

	}

	/**
	 * check the ingredients of the part according to the specification
	 *
	 * @param productNodeRef a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param declType a {@link fr.becpg.repo.product.data.constraints.DeclarationType} object
	 * @param componentProductData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param forbiddenIngredientsList a {@link java.util.List} object
	 * @param specification a {@link fr.becpg.repo.product.data.ProductSpecificationData} object
	 * @param sources a {@link java.util.Map} object
	 * @param visited a {@link java.util.Set} object
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 */
	private void checkILOfPart(NodeRef productNodeRef, DeclarationType declType, ProductData componentProductData,
			List<ForbiddenIngListDataItem> forbiddenIngredientsList, ProductSpecificationData specification, Map<String, List<NodeRef>> sources,
			Set<NodeRef> visited, ProductData productData) {

		if (!PLMModel.TYPE_LOCALSEMIFINISHEDPRODUCT.equals(mlNodeService.getType(productNodeRef)) && !visited.contains(productNodeRef)) {

			visited.add(productNodeRef);

			if ((componentProductData.getIngList() != null) && !componentProductData.getIngList().isEmpty()) {

				forbiddenIngredientsList.forEach(fil ->

				componentProductData.getIngList().forEach(ingListDataItem -> {

					if (!RequirementType.Authorized.equals(fil.getReqType()) && !isQtyCheck(fil)
							&& checkRuleMatchIng(ingListDataItem, fil, productData)) {
						// Look for raw material

						if (componentProductData.hasCompoListEl(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {
							for (CompoListDataItem compoListDataItem : componentProductData
									.getCompoList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {

								if ((compoListDataItem.getQtySubFormula() != null) && (compoListDataItem.getQtySubFormula() > 0)) {
									checkILOfPart(compoListDataItem.getProduct(), declType,
											(ProductData) alfrescoRepository.findOne(compoListDataItem.getProduct()), forbiddenIngredientsList,
											specification, sources, visited, productData);
								}
							}

						} else {
							String key = createReqSourceKey(fil, ingListDataItem);

							List<NodeRef> sourceList = sources.computeIfAbsent(key, f -> new ArrayList<>());
							sourceList.add(productNodeRef);
							sources.put(key, sourceList);
						}

					}

				}));

			}
		}
	}

	/**
	 * <p>processForbiddenRequirements.</p>
	 *
	 * @param specification a {@link fr.becpg.repo.product.data.ProductSpecificationData} object
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param fil a {@link fr.becpg.repo.product.data.productList.ForbiddenIngListDataItem} object
	 * @param reqCtrlMap a {@link java.util.List} object
	 * @param sources a {@link java.util.Map} object
	 */
	private void processForbiddenRequirements(ProductSpecificationData specification, ProductData productData, ForbiddenIngListDataItem fil,
			List<RequirementListDataItem> reqCtrlMap, Map<String, List<NodeRef>> sources) {

		Double totalQtyPerc = calculateQtyPerc(fil, productData);

		for (IngListDataItem ingListDataItem : productData.getIngList()) {
			if (checkRuleMatchIng(ingListDataItem, fil, productData)) {

				if (isQtyCheck(fil)) {

					Double filMaxQtyPerc = getFilMaxQtyPerc(productData, fil);
					Double filMinQtyPerc = getFilMinQtyPerc(productData, fil);

					Double qtyPerc = getQtyPerc(ingListDataItem, fil);

					if (!((totalQtyPerc == null) || (qtyPerc == null) || (totalQtyPerc == 0) || (qtyPerc == 0))) {
						boolean dontMatchQty = ((filMaxQtyPerc != null) && (filMaxQtyPerc <= totalQtyPerc))
								|| ((filMinQtyPerc != null) && (filMinQtyPerc >= totalQtyPerc));

						boolean isInfo = !dontMatchQty && Boolean.TRUE.equals(addInfoReqCtrl) && (fil.getReqMessage() != null)
								&& !fil.getReqMessage().isEmpty();

						if (dontMatchQty || isInfo) {
							RequirementListDataItem reqCtrl = createForbiddenReq(specification, fil, ingListDataItem, sources, productData, totalQtyPerc, !dontMatchQty);

							if (isInfo) {
								reqCtrl.setReqType(RequirementType.Info);
							} else if ((totalQtyPerc != null) && (filMaxQtyPerc != null) && (totalQtyPerc != 0)) {
								reqCtrl.setReqMaxQty((filMaxQtyPerc / totalQtyPerc) * 100d);
							} else if ((totalQtyPerc != null) && (filMinQtyPerc != null) && (totalQtyPerc != 0)) {
								reqCtrl.setReqMaxQty((filMinQtyPerc / totalQtyPerc) * 100d);
							}
							reqCtrlMap.add(reqCtrl);
						}
					}

				} else {
					RequirementListDataItem reqCtrl = createForbiddenReq(specification, fil, ingListDataItem, sources, productData, totalQtyPerc, false);
					reqCtrlMap.add(reqCtrl);
				}

			}

		}
	}

	/**
	 * <p>isQtyCheck.</p>
	 *
	 * @param fil a {@link fr.becpg.repo.product.data.productList.ForbiddenIngListDataItem} object
	 * @return a boolean
	 */
	private boolean isQtyCheck(ForbiddenIngListDataItem fil) {
		return (fil.getQtyPercMaxi() != null) || (fil.getQtyPercMini() != null);
	}

	/**
	 * <p>processAuthorizedRequirements.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param requirements a {@link java.util.List} object
	 * @param specification a {@link fr.becpg.repo.product.data.ProductSpecificationData} object
	 * @param reqCtrlMap a {@link java.util.List} object
	 */
	private void processAuthorizedRequirements(ProductData productData, List<ForbiddenIngListDataItem> requirements,
			ProductSpecificationData specification, List<RequirementListDataItem> reqCtrlMap) {
		for (IngListDataItem ingListDataItem : productData.getIngList()) {
			boolean autorized = false;

			for (ForbiddenIngListDataItem fil : requirements) {
				if (RequirementType.Authorized.equals(fil.getReqType()) && checkRuleMatchIng(ingListDataItem, fil, productData)) {
					autorized = true;
					if ((fil.getReqMessage() != null) && (fil.getReqMessage().getDefaultValue() != null)
							&& (!fil.getReqMessage().getDefaultValue().isEmpty())) {

						reqCtrlMap.add(RequirementListDataItem.build().ofType(RequirementType.Authorized).withMessage(fil.getReqMessage())
								.ofDataType(RequirementDataType.Specification)
								.withCharact(ingListDataItem.getNodeRef() != null ? ingListDataItem.getNodeRef() : ingListDataItem.getIng())
								.withSources(List.of(ingListDataItem.getIng())).withRegulatoryCode(extractRegulatoryId(fil, specification)));
					}
					break;
				}
			}

			if (!autorized) {
				reqCtrlMap.add(RequirementListDataItem.build().ofType(RequirementType.Forbidden)
						.withMessage(MLTextHelper.getI18NMessage(MESSAGE_NOTAUTHORIZED_ING)).ofDataType(RequirementDataType.Specification)
						.withCharact(ingListDataItem.getNodeRef() != null ? ingListDataItem.getNodeRef() : ingListDataItem.getIng())
						.withSources(List.of(ingListDataItem.getIng())).withRegulatoryCode(extractRegulatoryId(null, specification)));
			}

		}

	}

	/**
	 * <p>createForbiddenReq.</p>
	 *
	 * @param specification a {@link fr.becpg.repo.product.data.ProductSpecificationData} object
	 * @param fil a {@link fr.becpg.repo.product.data.productList.ForbiddenIngListDataItem} object
	 * @param ingListDataItem a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @param sources a {@link java.util.Map} object
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param totalQtyPerc a {@link java.lang.Double} object
	 * @param isAllowed a boolean
	 * @return a {@link fr.becpg.repo.regulatory.RequirementListDataItem} object
	 */
	private RequirementListDataItem createForbiddenReq(ProductSpecificationData specification, ForbiddenIngListDataItem fil,
			IngListDataItem ingListDataItem, Map<String, List<NodeRef>> sources, ProductData productData, Double totalQtyPerc, boolean isAllowed) {

		MLText curMessage = fil.getReqMessage();
		if ((curMessage == null) || curMessage.values().stream().noneMatch(mes -> (mes != null) && !mes.isEmpty())) {
			if (isQtyCheck(fil)) {
				String keyMessage = isAllowed ? "message.formulate.info.ingredient.notInRangeValue" : "message.formulate.ingredient.notInRangeValue";
				curMessage = MLTextHelper.getI18NMessage(keyMessage,
						mlNodeService.getProperty(ingListDataItem.getIng(), BeCPGModel.PROP_CHARACT_NAME),
						getFormattedValue(totalQtyPerc, productData, fil),
						getFormattedMini(fil),
						getFormattedMaxi(fil));
			} else {
				curMessage = MLTextHelper.getI18NMessage(MESSAGE_FORBIDDEN_ING,
						mlNodeService.getProperty(ingListDataItem.getIng(), BeCPGModel.PROP_CHARACT_NAME));
			}
		}

		if (logger.isDebugEnabled()) {
			logger.debug("Adding not respected for: " + curMessage);
		}

		String key = createReqSourceKey(fil, ingListDataItem);
		List<NodeRef> sourceList = sources.computeIfAbsent(key, f -> new ArrayList<>());
		if (!fil.getIngs().isEmpty() && sourceList.isEmpty()) {
			sourceList.add(ingListDataItem.getIng());
		}

		return RequirementListDataItem.build().ofType(fil.getReqType()).withMessage(curMessage)
				.withCharact(ingListDataItem.getNodeRef() != null ? ingListDataItem.getNodeRef() : ingListDataItem.getIng())
				.ofDataType(RequirementDataType.Specification).withRegulatoryCode(extractRegulatoryId(fil, specification)).withSources(sourceList);

	}

	private Double getCurrentQtyInUnit(Double totalQtyPerc, ProductData product, ForbiddenIngListDataItem fil) {
		if (totalQtyPerc == null) {
			return null;
		}
		String unit = fil.getQtyPercMaxiUnit();
		if (unit != null) {
			switch (unit) {
			case "%":
				return totalQtyPerc;
			case "mg/kg":
				return totalQtyPerc * 10000;
			case "mg/L": {
				Double density = product.getDensity();
				if ((density == null) || (density == 0d)) {
					density = 1d;
				}
				return totalQtyPerc * density * 10000;
			}
			default:
				break;
			}
		}
		return totalQtyPerc;
	}

	private Object getDisplayedValue(Double value, String unit, Locale locale) {
		if (value == null) {
			return "";
		}
		String formattedValue = NumberFormat.getInstance(locale).format(value);
		if (unit != null && !unit.isEmpty()) {
			return formattedValue + " " + unit;
		}
		return formattedValue;
	}

	private Object getFormattedValue(Double totalQtyPerc, ProductData product, ForbiddenIngListDataItem fil) {
		Double val = getCurrentQtyInUnit(totalQtyPerc, product, fil);
		if (val == null) {
			return MLTextHelper.getI18NMessage(SimpleListRequirementScanner.MESSAGE_UNDEFINED_VALUE);
		}
		String unit = fil.getQtyPercMaxiUnit();
		return MLTextHelper.createMLTextI18N(l -> String.valueOf(getDisplayedValue(val, unit, l)));
	}

	private Object getFormattedMini(ForbiddenIngListDataItem fil) {
		Double specMini = fil.getQtyPercMini();
		String unit = fil.getQtyPercMaxiUnit();
		return MLTextHelper.createMLTextI18N(l -> (specMini != null
				? getDisplayedValue(specMini, unit, l) + "<= "
				: ""));
	}

	private Object getFormattedMaxi(ForbiddenIngListDataItem fil) {
		Double specMaxi = fil.getQtyPercMaxi();
		String unit = fil.getQtyPercMaxiUnit();
		return MLTextHelper.createMLTextI18N(l -> (specMaxi != null
				? " <=" + getDisplayedValue(specMaxi, unit, l)
				: ""));
	}

	/**
	 * <p>createReqSourceKey.</p>
	 *
	 * @param fil a {@link fr.becpg.repo.product.data.productList.ForbiddenIngListDataItem} object
	 * @param ingListDataItem a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @return a {@link java.lang.String} object
	 */
	private String createReqSourceKey(ForbiddenIngListDataItem fil, IngListDataItem ingListDataItem) {
		return ingListDataItem.getIng() + "|" + RegulatoryHelper.normalizeIngTypes(ingListDataItem.getIngTypes()) + "|" + fil.hashCode();
	}

	/**
	 * <p>calculateQtyPerc.</p>
	 *
	 * @param fil a {@link fr.becpg.repo.product.data.productList.ForbiddenIngListDataItem} object
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @return a {@link java.lang.Double} object
	 */
	private Double calculateQtyPerc(ForbiddenIngListDataItem fil, ProductData productData) {
		Double totalQtyPerc = null;
		boolean hasIngFilter = !fil.getIngs().isEmpty();
		boolean hasIngTypeFilter = fil.getIngTypes() != null && !fil.getIngTypes().isEmpty();

		if (!hasIngFilter && !hasIngTypeFilter) {
			return null;
		}

		for (IngListDataItem ingListDataItem : productData.getIngList()) {
			if ((!hasIngFilter || fil.getIngs().contains(ingListDataItem.getIng()))
					&& (!hasIngTypeFilter || matchesIngTypes(ingListDataItem, fil))
					&& ((fil.getIngLevel() == null) || fil.getIngLevel().equals(ingListDataItem.getDepthLevel()))) {

				Double ingQtyPerc = getQtyPerc(ingListDataItem, fil);

				if (ingQtyPerc != null) {
					totalQtyPerc = (totalQtyPerc == null) ? ingQtyPerc : totalQtyPerc + ingQtyPerc;
				}
			}
		}

		return totalQtyPerc;
	}

	/**
	 * <p>getQtyPerc.</p>
	 *
	 * @param il a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @param fil a {@link fr.becpg.repo.product.data.productList.ForbiddenIngListDataItem} object
	 * @return a {@link java.lang.Double} object
	 */
	private Double getQtyPerc(IngListDataItem il, ForbiddenIngListDataItem fil) {
		if (fil.getQtyPercType() != null) {
			return switch (fil.getQtyPercType()) {
			case QtyPercWithYield -> il.getQtyPercWithYield();
			case QtyPercWithSecondaryYield -> il.getQtyPercWithSecondaryYield();
			case QtyPerc1 -> il.getQtyPerc1();
			case QtyPerc2 -> il.getQtyPerc2();
			case QtyPerc3 -> il.getQtyPerc3();
			case QtyPerc4 -> il.getQtyPerc4();
			case QtyPerc5 -> il.getQtyPerc5();
			case Mini -> il.getMini() != null ? il.getMini() : il.getQtyPerc();
			case Maxi -> il.getMaxi() != null ? il.getMaxi() : il.getQtyPerc();
			default -> il.getQtyPerc();
			};
		}
		return il.getQtyPerc();
	}

	/**
	 * <p>getFilQtyPerc.</p>
	 *
	 * @param product a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param fil a {@link fr.becpg.repo.product.data.productList.ForbiddenIngListDataItem} object
	 * @param isMaxi a boolean
	 * @return a {@link java.lang.Double} object
	 */
	private Double getFilQtyPerc(ProductData product, ForbiddenIngListDataItem fil, boolean isMaxi) {
		String unit = fil.getQtyPercMaxiUnit();
		Double quantity = isMaxi ? fil.getQtyPercMaxi() : fil.getQtyPercMini();
		if (quantity != null && unit != null) {
			switch (unit) {
			case "%":
				return quantity;
			case "mg/kg":
				return quantity / 10000;
			case "mg/L": {
				Double density = product.getDensity();
				if ((density == null) || (density == 0d)) {
					density = 1d;
				}
				return quantity / density / 10000;
			}
			default:
				break;
			}
		}
		return quantity;
	}

	/**
	 * <p>getFilMaxQtyPerc.</p>
	 *
	 * @param product a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param fil a {@link fr.becpg.repo.product.data.productList.ForbiddenIngListDataItem} object
	 * @return a {@link java.lang.Double} object
	 */
	private Double getFilMaxQtyPerc(ProductData product, ForbiddenIngListDataItem fil) {
		return getFilQtyPerc(product, fil, true);
	}

	/**
	 * <p>getFilMinQtyPerc.</p>
	 *
	 * @param product a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param fil a {@link fr.becpg.repo.product.data.productList.ForbiddenIngListDataItem} object
	 * @return a {@link java.lang.Double} object
	 */
	private Double getFilMinQtyPerc(ProductData product, ForbiddenIngListDataItem fil) {
		return getFilQtyPerc(product, fil, false);
	}

	/** {@inheritDoc} */
	@Override
	protected List<ForbiddenIngListDataItem> getDataListVisited(ProductData partProduct) {
		return ((ProductSpecificationData) partProduct).getForbiddenIngList() != null ? ((ProductSpecificationData) partProduct).getForbiddenIngList()
				: new ArrayList<>();
	}

	/**
	 * <p>checkRuleMatchIng.</p>
	 *
	 * @param ingListDataItem a {@link fr.becpg.repo.product.data.productList.IngListDataItem} object
	 * @param fil a {@link fr.becpg.repo.product.data.productList.ForbiddenIngListDataItem} object
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @return a boolean
	 */
	private boolean checkRuleMatchIng(IngListDataItem ingListDataItem, ForbiddenIngListDataItem fil, ProductData productData) {
	
		if (!matchBooleanFilter(fil.getIsGMO(), ingListDataItem.getIsGMO())) {
		    return false; // check next rule
		}

		if (!matchBooleanFilter(fil.getIsIonized(), ingListDataItem.getIsIonized())) {
		    return false; // check next rule
		}

		//Check same ing
		//Check level
		if ((!fil.getIngs().isEmpty() && !fil.getIngs().contains(ingListDataItem.getIng()))
				|| ((fil.getIngLevel() != null) && !fil.getIngLevel().equals(ingListDataItem.getDepthLevel()))) {
			return false;
		}

		// IngTypes
		if (fil.getIngTypes() != null && !fil.getIngTypes().isEmpty() && !matchesIngTypes(ingListDataItem, fil)) {
			return false;
		}

		// GeoOrigins
		if (!fil.getGeoOrigins().isEmpty()) {
			boolean hasGeoOrigin = false;
			for (NodeRef n : ingListDataItem.getGeoOrigin()) {
				if (fil.getGeoOrigins().contains(n)) {
					hasGeoOrigin = true;
				}
			}

			if (!hasGeoOrigin) {
				return false; // check next rule
			}
		}

		// Required GeoOrigins
		if (!fil.getRequiredGeoOrigins().isEmpty()) {
			boolean hasGeoOrigin = true;
			for (NodeRef n : ingListDataItem.getGeoOrigin()) {
				if (!fil.getRequiredGeoOrigins().contains(n)) {
					hasGeoOrigin = false;
				}
			}

			if (hasGeoOrigin) {
				return false; // check next rule
			}
		}

		// GeoTransfo
		if (!fil.getGeoTransfo().isEmpty()) {
			boolean hasGeoTransfo = false;
			for (NodeRef n : ingListDataItem.getGeoTransfo()) {
				if (fil.getGeoTransfo().contains(n)) {
					hasGeoTransfo = true;
				}
			}

			if (!hasGeoTransfo) {
				return false; // check next rule
			}
		}

		// BioOrigins
		if (!fil.getBioOrigins().isEmpty()) {
			boolean hasBioOrigin = false;
			for (NodeRef n : ingListDataItem.getBioOrigin()) {
				if (fil.getBioOrigins().contains(n)) {
					hasBioOrigin = true;
				}
			}
			if (!hasBioOrigin) {
				return false; // check next rule
			}

		}
		
		return checkRegulatoryUsageMatch(fil, productData);

	}
	
	private boolean matchesIngTypes(IngListDataItem ingListDataItem, ForbiddenIngListDataItem fil) {
		List<NodeRef> effectiveTypes = RegulatoryHelper.extractIngTypeNodeRefs(ingListDataItem, alfrescoRepository);
		for (NodeRef typeRef : effectiveTypes) {
			if (fil.getIngTypes().contains(typeRef)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * <p>matchBooleanFilter.</p>
	 *
	 * @param filterValue a {@link java.lang.String} object
	 * @param itemValue a {@link java.lang.Boolean} object
	 * @return a boolean
	 */
	private boolean matchBooleanFilter(String filterValue, Boolean itemValue) {
	    if (filterValue == null || filterValue.isEmpty()) {
	        return true;
	    }

	    Boolean filterBool = Boolean.valueOf(filterValue);

	    Boolean normalizedItem = (itemValue != null ? itemValue : Boolean.FALSE);

	    return filterBool.equals(normalizedItem);
	}

	/** {@inheritDoc} */
	@Override
	protected void mergeRequirements(List<ForbiddenIngListDataItem> ret, List<ForbiddenIngListDataItem> toAdd) {
		ret.addAll(toAdd);
	}

}
