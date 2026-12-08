package fr.becpg.repo.product.formulation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.QName;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.becpg.model.GS1Model;
import fr.becpg.model.PLMModel;
import fr.becpg.model.PackModel;
import fr.becpg.repo.product.data.EffectiveFilters;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.packaging.PackagingData;
import fr.becpg.repo.product.data.packaging.VariantPackagingData;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.variant.filters.VariantFilters;
import fr.becpg.repo.variant.model.VariantData;

/**
 * <p>PackagingHelper class.</p>
 *
 * @author matthieu
 * @version $Id: $Id
 */
@Service
public class PackagingHelper implements InitializingBean {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(PackagingHelper.class);

	/** Constant <code>instance</code> */
	private static PackagingHelper instance = null;

	private final NodeService nodeService;

	protected final AlfrescoRepository<ProductData> alfrescoRepository;

	@Autowired
	/**
	 * <p>Constructor for PackagingHelper.</p>
	 *
	 * @param nodeService a {@link org.alfresco.service.cmr.repository.NodeService} object
	 * @param alfrescoRepository a {@link fr.becpg.repo.repository.AlfrescoRepository} object
	 */
	public PackagingHelper(@Qualifier("nodeService") NodeService nodeService,
			@Qualifier("alfrescoRepository") AlfrescoRepository<ProductData> alfrescoRepository) {
		this.nodeService = nodeService;
		this.alfrescoRepository = alfrescoRepository;
	}

	/** {@inheritDoc} */
	@Override
	public void afterPropertiesSet() {
		instance = this;
	}

	/**
	 * <p>getDefaultVariantPackagingData.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object.
	 * @return a {@link fr.becpg.repo.product.data.packaging.VariantPackagingData} object.
	 */
	public VariantPackagingData getDefaultVariantPackagingData(ProductData productData) {
		return getDefaultVariantPackagingData(productData, new HashSet<>());
	}

	private VariantPackagingData getDefaultVariantPackagingData(ProductData productData, Set<NodeRef> visited) {
		PackagingData packagingData = getPackagingData(productData, visited);
		return packagingData.getVariants().get(getDefaultVariant(productData));
	}

	/**
	 * <p>getPackagingData.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object.
	 * @return a {@link fr.becpg.repo.product.data.packaging.PackagingData} object.
	 */
	public PackagingData getPackagingData(ProductData productData) {
		return getPackagingData(productData, new HashSet<>());
	}

	private PackagingData getPackagingData(ProductData productData, Set<NodeRef> visited) {
		PackagingData packagingData = new PackagingData(productData.getVariants());
		if (productData.hasPackagingListEl()) {
			for (PackagingListDataItem dataItem : productData.getPackagingList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {
				if(dataItem.getProduct()!=null) {
					loadPackagingItem(dataItem, packagingData, dataItem.getVariants(), 1d);
				}
			}
		}

		inheritComponentMasters(productData, packagingData, visited);

		for (VariantPackagingData variantPackagingData : packagingData.getVariants().values()) {
			if (productData.getAspects().contains(GS1Model.ASPECT_MEASURES_ASPECT)) {
				if (variantPackagingData.isManualPrimary()) {

					variantPackagingData.setWidth((Double) nodeService.getProperty(productData.getNodeRef(), GS1Model.PROP_WIDTH));
					variantPackagingData.setHeight((Double) nodeService.getProperty(productData.getNodeRef(), GS1Model.PROP_HEIGHT));
					variantPackagingData.setDepth((Double) nodeService.getProperty(productData.getNodeRef(), GS1Model.PROP_DEPTH));
				}
				if (variantPackagingData.isManualSecondary()) {
					variantPackagingData.setSecondaryWidth((Double) nodeService.getProperty(productData.getNodeRef(), GS1Model.PROP_SECONDARY_WIDTH));
					variantPackagingData
							.setSecondaryHeight((Double) nodeService.getProperty(productData.getNodeRef(), GS1Model.PROP_SECONDARY_HEIGHT));
					variantPackagingData.setSecondaryDepth((Double) nodeService.getProperty(productData.getNodeRef(), GS1Model.PROP_SECONDARY_DEPTH));
				}

			}
			if (variantPackagingData.isManualTertiary()) {
				variantPackagingData.setTertiaryWidth((Double) nodeService.getProperty(productData.getNodeRef(), GS1Model.PROP_TERTIARY_WIDTH));
				variantPackagingData.setTertiaryDepth((Double) nodeService.getProperty(productData.getNodeRef(), GS1Model.PROP_TERTIARY_DEPTH));
			}
			if (productData.getAspects().contains(GS1Model.ASPECT_INNERPACK_ASPECT)) {
				if (variantPackagingData.isManualInner()) {
					variantPackagingData.setProductPerInnerPack((Integer) nodeService.getProperty(productData.getNodeRef(), GS1Model.PROP_PRODUCT_PER_INNER_PACK));
					variantPackagingData.setInnerPackPerBox((Integer) nodeService.getProperty(productData.getNodeRef(), GS1Model.PROP_INNERPACK_PER_BOX));
					variantPackagingData.setInnerWidth((Double) nodeService.getProperty(productData.getNodeRef(), GS1Model.PROP_INNERPACK_WIDTH));
					variantPackagingData.setInnerHeight((Double) nodeService.getProperty(productData.getNodeRef(), GS1Model.PROP_INNERPACK_HEIGHT));
					variantPackagingData.setInnerDepth((Double) nodeService.getProperty(productData.getNodeRef(), GS1Model.PROP_INNERPACK_DEPTH));
				}
			}
			if(variantPackagingData.isManualPalletInformations()) {
				variantPackagingData
				.setProductPerBoxes((Integer) nodeService.getProperty(productData.getNodeRef(), PackModel.PROP_PALLET_PRODUCTS_PER_BOX));
		
				if (productData.getAspects().contains(PackModel.ASPECT_PALLET)) {
					extractPalletInformations(productData.getNodeRef(), variantPackagingData);
				}
			}
			
		}

		return packagingData;
	}

	/**
	 * Gives the levels without master packaging the dimensions of the master packaging of a component, the first
	 * one in composition order, a component taking them from its own components in turn (#31701). Raw materials
	 * are skipped, as for the composition tare, and nothing is inherited when the packaging of the components
	 * is dropped.
	 *
	 * @param productData the product whose packaging data is completed
	 * @param packagingData its packaging data, read from its own packaging list
	 * @param visited the products already walked on the current branch, guarding against a cyclic composition
	 */
	private void inheritComponentMasters(ProductData productData, PackagingData packagingData, Set<NodeRef> visited) {
		if (!hasLevelWithoutMaster(packagingData) || Boolean.TRUE.equals(productData.getDropPackagingOfComponents())) {
			return;
		}
		NodeRef productNodeRef = productData.getNodeRef();
		if ((productNodeRef != null) && !visited.add(productNodeRef)) {
			return;
		}
		try {
			Set<PackagingLevel> inheritedLevels = EnumSet.noneOf(PackagingLevel.class);
			for (CompoListDataItem compoList : productData
					.getCompoList(Arrays.asList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE), new VariantFilters<>()))) {
				VariantPackagingData component = getComponentPackagingData(compoList, visited);
				if (component != null) {
					warnOnIgnoredMasters(productData, inheritedLevels, component);
					inheritedLevels.addAll(newlyInheritedLevels(packagingData, component));
				}
			}
		} finally {
			visited.remove(productNodeRef);
		}
	}

	/**
	 * Gives every variant the master dimensions of the component it still lacks.
	 *
	 * @return the levels the component gave to the product
	 */
	private static Set<PackagingLevel> newlyInheritedLevels(PackagingData packagingData, VariantPackagingData component) {
		Set<PackagingLevel> levels = EnumSet.noneOf(PackagingLevel.class);
		for (VariantPackagingData variantPackagingData : packagingData.getVariants().values()) {
			Set<PackagingLevel> before = levelsWithMaster(variantPackagingData);
			variantPackagingData.inheritMasterDimensions(component);
			Set<PackagingLevel> after = levelsWithMaster(variantPackagingData);
			after.removeAll(before);
			levels.addAll(after);
		}
		return levels;
	}

	private static void warnOnIgnoredMasters(ProductData productData, Set<PackagingLevel> inheritedLevels, VariantPackagingData component) {
		Set<PackagingLevel> ignored = levelsWithMaster(component);
		ignored.retainAll(inheritedLevels);
		if (!ignored.isEmpty()) {
			logger.warn("Several components give a master packaging at level " + ignored + ", the first one is kept for: " + productData.getName());
		}
	}

	private static Set<PackagingLevel> levelsWithMaster(VariantPackagingData variantPackagingData) {
		Set<PackagingLevel> levels = EnumSet.noneOf(PackagingLevel.class);
		if (!variantPackagingData.isManualPrimary()) {
			levels.add(PackagingLevel.Primary);
		}
		if (!variantPackagingData.isManualSecondary()) {
			levels.add(PackagingLevel.Secondary);
		}
		if (!variantPackagingData.isManualTertiary()) {
			levels.add(PackagingLevel.Tertiary);
		}
		return levels;
	}

	private VariantPackagingData getComponentPackagingData(CompoListDataItem compoList, Set<NodeRef> visited) {
		if ((compoList.getProduct() == null) || PLMModel.TYPE_RAWMATERIAL.equals(nodeService.getType(compoList.getProduct()))) {
			return null;
		}
		ProductData subProduct = alfrescoRepository.findOne(compoList.getProduct());
		if (!subProduct.hasPackagingListEl() && !subProduct.hasCompoListEl()) {
			return null;
		}
		return getDefaultVariantPackagingData(subProduct, visited);
	}

	private static boolean hasLevelWithoutMaster(PackagingData packagingData) {
		for (VariantPackagingData variantPackagingData : packagingData.getVariants().values()) {
			if (variantPackagingData.hasLevelWithoutMaster()) {
				return true;
			}
		}
		return false;
	}

	/**
	 * <p>getDefaultVariant.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @return a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 */
	private NodeRef getDefaultVariant(ProductData productData) {
		NodeRef defaultVariantNodeRef = null;
		if (productData.getVariants() != null) {
			for (VariantData variantData : productData.getVariants()) {
				if (Boolean.TRUE.equals(variantData.getIsDefaultVariant())) {
					defaultVariantNodeRef = variantData.getNodeRef();
				}
			}
		}
		return defaultVariantNodeRef;
	}

	/**
	 * <p>loadPackagingItem.</p>
	 *
	 * @param dataItem a {@link fr.becpg.repo.product.data.productList.PackagingListDataItem} object
	 * @param packagingData a {@link fr.becpg.repo.product.data.packaging.PackagingData} object
	 * @param currentVariants a {@link java.util.List} object
	 * @param subQty a double
	 */
	private void loadPackagingItem(PackagingListDataItem dataItem, PackagingData packagingData,  List<NodeRef> currentVariants , double subQty) {

		if (nodeService.getType(dataItem.getProduct()).equals(PLMModel.TYPE_PACKAGINGKIT)) {
			loadPackagingKit(dataItem, packagingData, currentVariants, subQty);
		} else {
			loadPackaging(dataItem, packagingData, currentVariants, subQty);
		}
	}

	/**
	 * <p>loadPackaging.</p>
	 *
	 * @param dataItem a {@link fr.becpg.repo.product.data.productList.PackagingListDataItem} object
	 * @param packagingData a {@link fr.becpg.repo.product.data.packaging.PackagingData} object
	 * @param currentVariants a {@link java.util.List} object
	 * @param subQty a double
	 */
	private void loadPackaging(PackagingListDataItem dataItem, PackagingData packagingData, List<NodeRef> currentVariants, double subQty) {
		QName nodeType = nodeService.getType(dataItem.getProduct());

		// Sum tare (don't take in account packagingKit)
		if ((dataItem.getPkgLevel() != null) && !PLMModel.TYPE_PACKAGINGKIT.equals(nodeType) && (dataItem.getProduct() != null)) {
			for (VariantPackagingData variantPackagingData : packagingData.getVariantPackagingData(currentVariants)) {
				BigDecimal tare = FormulationHelper.getTareInKg(dataItem, alfrescoRepository.findOne(dataItem.getProduct())).multiply( BigDecimal.valueOf(subQty));

				if (PackagingLevel.Primary.equals(dataItem.getPkgLevel())) {
					variantPackagingData.addTarePrimary(tare);

					if (Boolean.TRUE.equals(dataItem.getIsMaster())) {

						variantPackagingData.setManualPrimary(false);
						variantPackagingData.setWidth((Double) nodeService.getProperty(dataItem.getProduct(), PackModel.PROP_WIDTH));
						variantPackagingData.setHeight((Double) nodeService.getProperty(dataItem.getProduct(), PackModel.PROP_HEIGHT));
						variantPackagingData.setDepth((Double) nodeService.getProperty(dataItem.getProduct(), PackModel.PROP_LENGTH));
						variantPackagingData.setPackagingTypeCode((String) nodeService.getProperty(dataItem.getProduct(), GS1Model.PROP_PACKAGING_TYPE_CODE));
						variantPackagingData
								.setPackagingTermsAndConditionsCode((String) nodeService.getProperty(dataItem.getProduct(), GS1Model.PROP_PACKAGINGTERMSANSCONDITION_CODE));
						
					}

				} else if (PackagingLevel.Secondary.equals(dataItem.getPkgLevel())) {
					variantPackagingData.addTareSecondary(tare);

					if (Boolean.TRUE.equals(dataItem.getIsMaster())) {

						variantPackagingData.setManualSecondary(false);
						variantPackagingData
								.setSecondaryWidth((Double) nodeService.getProperty(dataItem.getProduct(), PackModel.PROP_WIDTH));
						variantPackagingData
								.setSecondaryHeight((Double) nodeService.getProperty(dataItem.getProduct(), PackModel.PROP_HEIGHT));
						variantPackagingData
								.setSecondaryDepth((Double) nodeService.getProperty(dataItem.getProduct(), PackModel.PROP_LENGTH));
						variantPackagingData.setSecondaryPackagingTypeCode((String) nodeService.getProperty(dataItem.getProduct(), GS1Model.PROP_PACKAGING_TYPE_CODE));

					}

				} else if (PackagingLevel.Tertiary.equals(dataItem.getPkgLevel())) {
					
					if (Boolean.TRUE.equals(dataItem.getIsMaster())) {
						variantPackagingData.setManualTertiary(false);
						variantPackagingData.setTertiaryWidth((Double) nodeService.getProperty(dataItem.getProduct(), PackModel.PROP_WIDTH));
						variantPackagingData.setTertiaryDepth((Double) nodeService.getProperty(dataItem.getProduct(), PackModel.PROP_LENGTH));
						variantPackagingData.setTertiaryPackagingTypeCode((String) nodeService.getProperty(dataItem.getProduct(), GS1Model.PROP_PACKAGING_TYPE_CODE));
					}
				
					variantPackagingData.addTareTertiary(tare);
				} else if (PackagingLevel.Inner.equals(dataItem.getPkgLevel())) {

					if (Boolean.TRUE.equals(dataItem.getIsMaster())) {
						variantPackagingData.setManualInner(false);
						variantPackagingData.setInnerWidth((Double) nodeService.getProperty(dataItem.getProduct(), PackModel.PROP_WIDTH));
						variantPackagingData.setInnerHeight((Double) nodeService.getProperty(dataItem.getProduct(), PackModel.PROP_HEIGHT));
						variantPackagingData.setInnerDepth((Double) nodeService.getProperty(dataItem.getProduct(), PackModel.PROP_LENGTH));
					}
					variantPackagingData.addTareInner(tare);
				}
			}
		}

		if (nodeService.hasAspect(dataItem.getProduct(), PackModel.ASPECT_PALLET) && PackagingLevel.Secondary.equals(dataItem.getPkgLevel())
				&& ProductUnit.PP.equals(dataItem.getPackagingListUnit()) && PLMModel.TYPE_PACKAGINGKIT.equals(nodeType)) {
			logger.debug("load pallet aspect ");
			for (VariantPackagingData variantPackagingData : packagingData.getVariantPackagingData(currentVariants)) {
				variantPackagingData.setManualPalletInformations(false);

				// product per box and boxes per pallet
				if (dataItem.getQty() != null) {
					logger.debug("setProductPerBoxes " + dataItem.getQty().intValue());
					variantPackagingData.setProductPerBoxes(dataItem.getQty().intValue());
				}

				extractPalletInformations(dataItem.getProduct(), variantPackagingData);
				
				if (Boolean.TRUE.equals(dataItem.getIsMaster())) {
					variantPackagingData.setManualTertiary(false);
					variantPackagingData.setTertiaryWidth((Double) nodeService.getProperty(dataItem.getProduct(), GS1Model.PROP_TERTIARY_WIDTH));
					variantPackagingData.setTertiaryDepth((Double) nodeService.getProperty(dataItem.getProduct(), GS1Model.PROP_TERTIARY_DEPTH));
				}

			}

		}
		
		// Extract productPerInnerPack from Inner packaging lines with ProductUnit.PP
		if (PackagingLevel.Inner.equals(dataItem.getPkgLevel()) && ProductUnit.PP.equals(dataItem.getPackagingListUnit())) {
			logger.debug("load inner packaging aspect ");
			for (VariantPackagingData variantPackagingData : packagingData.getVariantPackagingData(currentVariants)) {
				// product per inner pack
				if (dataItem.getQty() != null) {
					logger.debug("setProductPerInnerPack " + dataItem.getQty().intValue());
					variantPackagingData.setProductPerInnerPack(dataItem.getQty().intValue());
				}
			}
		}
	}


	/**
	 * <p>extractPalletInformations.</p>
	 *
	 * @param product a {@link org.alfresco.service.cmr.repository.NodeRef} object
	 * @param variantPackagingData a {@link fr.becpg.repo.product.data.packaging.VariantPackagingData} object
	 */
	private void extractPalletInformations(NodeRef product, VariantPackagingData variantPackagingData) {

		variantPackagingData.setPalletLayers((Integer) nodeService.getProperty(product, PackModel.PROP_PALLET_LAYERS));
		variantPackagingData.setBoxesPerPallet((Integer) nodeService.getProperty(product, PackModel.PROP_PALLET_BOXES_PER_PALLET));
		variantPackagingData.setPalletBoxesPerLastLayer((Integer) nodeService.getProperty(product, PackModel.PROP_PALLET_BOXES_PER_LAST_LAYER));
		variantPackagingData.setPalletStackingMaxWeight((Double) nodeService.getProperty(product, PackModel.PROP_PALLET_STACKING_MAX_WEIGHT));
		variantPackagingData.setPalletBoxesPerLayer((Integer) nodeService.getProperty(product, PackModel.PROP_PALLET_BOXES_PER_LAYER));
		variantPackagingData.setPalletHeight((Double) nodeService.getProperty(product, PackModel.PROP_PALLET_HEIGHT));
		variantPackagingData.setPalletNumberOnGround((Integer) nodeService.getProperty(product, PackModel.PROP_PALLET_NUMBER_ON_GROUND));
		variantPackagingData.setPalletTypeCode((String) nodeService.getProperty(product, GS1Model.PROP_PALLET_TYPE_CODE));
		variantPackagingData
				.setPlatformTermsAndConditionsCode((String) nodeService.getProperty(product, GS1Model.PROP_PLATFORMTERMSANSCONDITION_CODE));

	}

	

	// manage 2 level depth
	/**
	 * <p>loadPackagingKit.</p>
	 *
	 * @param dataItem a {@link fr.becpg.repo.product.data.productList.PackagingListDataItem} object
	 * @param packagingData a {@link fr.becpg.repo.product.data.packaging.PackagingData} object
	 * @param currentVariants a {@link java.util.List} object
	 * @param subQty a double
	 */
	private void loadPackagingKit(PackagingListDataItem dataItem, PackagingData packagingData,  List<NodeRef> currentVariants, double subQty) {

		if (dataItem.getQty()!=null &&  ProductUnit.P.equals(dataItem.getPackagingListUnit()) ) {
			subQty *= dataItem.getQty();
		}
		
		loadPackaging(dataItem, packagingData, currentVariants, subQty);
		ProductData packagingKitData = alfrescoRepository.findOne(dataItem.getProduct());
		if (packagingKitData.hasPackagingListEl()) {
			for (PackagingListDataItem p : packagingKitData.getPackagingList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {
				loadPackagingItem(p,packagingData, currentVariants, subQty);
			}
		}
	}

	/**
	 * <p>flatPackagingList.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object.
	 * @return a {@link java.util.List} object.
	 */
	public static List<PackagingListDataItem> flatPackagingList(ProductData productData) {
		return instance.flatPackagingList(productData, 1d);
	}

	/**
	 * #31701: aggregates the SECONDARY / TERTIARY / INNER packaging tare (kg) declared on the
	 * sub-components of the composition, scaled by each component quantity, so that a secondary
	 * packaging (e.g. a "caisse") placed at a lower composition level is counted at every level -
	 * exactly as the primary tare already is.
	 * <p>
	 * Only secondary/tertiary/inner levels are returned: the primary tare of components is already
	 * aggregated separately (see {@link FormulationHelper#getTareInKg(CompoListDataItem, ProductData)}).
	 * The returned holder carries the composition contribution to be added flat to the product secondary /
	 * tertiary / inner tare, without re-multiplication by productPerBoxes / boxesPerPallet.
	 *
	 * @param productData the product whose composition is walked
	 * @return a {@link fr.becpg.repo.product.data.packaging.VariantPackagingData} holding the aggregated secondary/tertiary/inner tare
	 */
	public static VariantPackagingData getCompositionTareByLevel(ProductData productData) {
		return instance.doGetCompositionTareByLevel(productData, new HashSet<>());
	}

	/**
	 * Walks the composition, guarding against a recipe that refers to itself: a cyclic composition
	 * would otherwise recurse until the stack overflows and fail the whole formulation.
	 *
	 * @param productData the product whose composition is walked
	 * @param visited the products already walked on the current branch
	 * @return the aggregated secondary/tertiary/inner tare
	 */
	private VariantPackagingData doGetCompositionTareByLevel(ProductData productData, Set<NodeRef> visited) {
		VariantPackagingData ret = new VariantPackagingData();

		NodeRef productNodeRef = productData.getNodeRef();

		if ((productNodeRef != null) && !visited.add(productNodeRef)) {
			logger.warn("Cycle detected in composition, skipping packaging tare of: " + productData.getName());
			return ret;
		}

		try {
			appendCompositionTareByLevel(productData, ret, visited);
		} finally {
			visited.remove(productNodeRef);
		}

		return ret;
	}

	/**
	 * Adds to the given holder the secondary/tertiary/inner tare of every sub-component of the
	 * composition, scaled by its quantity.
	 *
	 * @param productData the product whose composition is walked
	 * @param ret the holder being filled
	 * @param visited the products already walked on the current branch
	 */
	private void appendCompositionTareByLevel(ProductData productData, VariantPackagingData ret, Set<NodeRef> visited) {

		if (Boolean.TRUE.equals(productData.getDropPackagingOfComponents())) {
			return;
		}

		for (CompoListDataItem compoList : productData
				.getCompoList(Arrays.asList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE), new VariantFilters<>()))) {

			if ((compoList.getProduct() == null) || PLMModel.TYPE_RAWMATERIAL.equals(nodeService.getType(compoList.getProduct()))) {
				continue;
			}

			ProductData subProduct = alfrescoRepository.findOne(compoList.getProduct());

			if (!subProduct.hasPackagingListEl() && !subProduct.hasCompoListEl()) {
				continue;
			}

			BigDecimal qtyFactor = FormulationHelper.getPackagingListQtyForProduct(compoList, subProduct);
			if ((qtyFactor == null) || (qtyFactor.doubleValue() == 0d)) {
				continue;
			}

			VariantPackagingData subOwn = getDefaultVariantPackagingData(subProduct);
			VariantPackagingData subComposition = doGetCompositionTareByLevel(subProduct, visited);

			BigDecimal subSecondary = (subOwn != null ? subOwn.getTareSecondary() : BigDecimal.ZERO).add(subComposition.getTareSecondary());
			BigDecimal subTertiary = (subOwn != null ? subOwn.getTareTertiary() : BigDecimal.ZERO).add(subComposition.getTareTertiary());
			BigDecimal subInner = (subOwn != null ? subOwn.getTareInner() : BigDecimal.ZERO).add(subComposition.getTareInner());

			ret.addTareSecondary(subSecondary.multiply(qtyFactor));
			ret.addTareTertiary(subTertiary.multiply(qtyFactor));
			ret.addTareInner(subInner.multiply(qtyFactor));
		}
	}

	/**
	 * <p>flatPackagingList.</p>
	 *
	 * @param productData a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param subQty a {@link java.lang.Double} object
	 * @return a {@link java.util.List} object
	 */
	private List<PackagingListDataItem> flatPackagingList(ProductData productData, Double subQty) {
		List<PackagingListDataItem> ret = new ArrayList<>();
		for (PackagingListDataItem dataItem : productData.getPackagingList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE))) {
			if (dataItem.getProduct() != null) {

				QName nodeType = nodeService.getType(dataItem.getProduct());

				if (!PLMModel.TYPE_PACKAGINGKIT.equals(nodeType)) {

					PackagingListDataItem item = dataItem.copy();
					item.setQty(item.getQty() * subQty);

					ret.add(item);
				} else {
					ProductData subProduct = alfrescoRepository.findOne(dataItem.getProduct());
					
					if(!(nodeService.hasAspect(dataItem.getProduct(), PackModel.ASPECT_PALLET) && PackagingLevel.Secondary.equals(dataItem.getPkgLevel())
								&& ProductUnit.PP.equals(dataItem.getPackagingListUnit()))	) {
						subQty *= FormulationHelper.getQty(dataItem);
					}
					
					
					ret.addAll(flatPackagingList(subProduct, subQty));
				}
			}

		}

		for (CompoListDataItem compoList : productData
				.getCompoList(Arrays.asList(new EffectiveFilters<>(EffectiveFilters.EFFECTIVE), new VariantFilters<>()))) {
			if (compoList.getProduct() != null) {
				QName nodeType = nodeService.getType(compoList.getProduct());

				if (!PLMModel.TYPE_RAWMATERIAL.equals(nodeType)) {

					ProductData subProduct = alfrescoRepository.findOne(compoList.getProduct());

					ProductUnit compoListUnit = compoList.getCompoListUnit();
					Double qty = compoList.getQtySubFormula();
	

					if ((subProduct != null) && (compoListUnit != null) && (qty != null)) {

						Double productQty = subProduct.getQty();
						if (productQty == null) {
							productQty = 1d;
						}

						if (compoListUnit.isP()) {
							if ((subProduct.getUnit() != null) && !subProduct.getUnit().isP()) {
								productQty = 1d;
							}

						} else if (compoListUnit.isWeight() || compoListUnit.isVolume()) {

							productQty = FormulationHelper.getNetQtyInLorKg(subProduct, 1d);
							qty = FormulationHelper.getQtyInKg(compoList);

						}

						if ((qty != null) && !qty.isNaN() && !qty.isInfinite() && (productQty != null) && !productQty.isNaN()
								&& !productQty.isInfinite() && (productQty != 0d)) {

							subQty *= qty / productQty;
						}

					}

					ret.addAll(flatPackagingList(subProduct, subQty));
				}
			}
		}

		return ret;

	}

}
