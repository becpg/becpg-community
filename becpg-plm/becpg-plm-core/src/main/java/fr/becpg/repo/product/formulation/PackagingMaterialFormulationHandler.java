package fr.becpg.repo.product.formulation;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.util.Pair;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.model.PackModel;
import fr.becpg.repo.formulation.FormulationBaseHandler;
import fr.becpg.repo.product.data.PackagingMaterialData;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.ProductSpecificationData;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.packaging.VariantPackagingData;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.PackMaterialListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.repo.repository.AlfrescoRepository;

/**
 * <p>
 * PackagingMaterialFormulationHandler class.
 * </p>
 *
 * @author evelyne
 * @version $Id: $Id
 */
public class PackagingMaterialFormulationHandler extends FormulationBaseHandler<ProductData> {

	/** Constant <code>logger</code> */
	private static final Log logger = LogFactory.getLog(PackagingMaterialFormulationHandler.class);

	private NodeService nodeService;

	private AlfrescoRepository<ProductData> alfrescoRepository;

	/**
	 * <p>
	 * Setter for the field <code>nodeService</code>.
	 * </p>
	 *
	 * @param nodeService
	 *            a {@link org.alfresco.service.cmr.repository.NodeService}
	 *            object.
	 */
	public void setNodeService(NodeService nodeService) {
		this.nodeService = nodeService;
	}

	/**
	 * <p>
	 * Setter for the field <code>alfrescoRepository</code>.
	 * </p>
	 *
	 * @param alfrescoRepository
	 *            a {@link fr.becpg.repo.repository.AlfrescoRepository} object.
	 */
	public void setAlfrescoRepository(AlfrescoRepository<ProductData> alfrescoRepository) {
		this.alfrescoRepository = alfrescoRepository;
	}

	/** {@inheritDoc} */
	@Override
	public boolean process(ProductData formulatedProduct) {

		if (!(formulatedProduct.getAspects().contains(BeCPGModel.ASPECT_ENTITY_TPL) || (formulatedProduct instanceof ProductSpecificationData))) {

			if (alfrescoRepository.hasDataList(formulatedProduct.getNodeRef(), PackModel.PACK_MATERIAL_LIST_TYPE)) {

				// no compo, no packagingList => no formulation
				if (formulatedProduct.getAspects().contains(BeCPGModel.ASPECT_ENTITY_TPL)
						|| (!formulatedProduct.hasCompoListEl(FormulationFilters.EFFECTIVE_VARIANT_COMPO)
								&& !formulatedProduct.hasPackagingListEl(FormulationFilters.EFFECTIVE_VARIANT_PACKAGING))) {

					calculateMaterialWeight(formulatedProduct);
					CompositePackMaterials.rollUp(formulatedProduct.getPackMaterialList());

					return true;
				}
				MaterialContributions contributions = calculateMaterialOfComposition(formulatedProduct);

				if (formulatedProduct.getPackagingList(FormulationFilters.EFFECTIVE_VARIANT_PACKAGING) != null) {
					for (PackagingListDataItem packagingItem : formulatedProduct.getPackagingList(FormulationFilters.EFFECTIVE_VARIANT_PACKAGING)) {
						calculateTareByMaterialItem(packagingItem, contributions, 1);
					}
				}

				if (formulatedProduct.getPackMaterialList() == null) {
					formulatedProduct.setPackMaterialList(new ArrayList<>());
				}

				updatePackMaterialList(formulatedProduct, contributions);

				// add detailable aspect
				for (PackMaterialListDataItem packMaterialListDataItem : formulatedProduct.getPackMaterialList()) {
					if (!packMaterialListDataItem.getAspects().contains(BeCPGModel.ASPECT_DETAILLABLE_LIST_ITEM)) {
						packMaterialListDataItem.getAspects().add(BeCPGModel.ASPECT_DETAILLABLE_LIST_ITEM);
					}

				}

			}
		}
		return true;
	}

	/**
	 * Updates the material lines of the product from the contributions of its composition
	 * and packaging (see {@link PackMaterialListUpdate}).
	 *
	 * @param formulatedProduct the formulated product
	 * @param contributions what its composition and packaging bring
	 */
	private void updatePackMaterialList(ProductData formulatedProduct, MaterialContributions contributions) {
		new PackMaterialListUpdate(formulatedProduct, contributions).apply();
	}

	/**
	 * <p>Update of the material lines of a product from the contributions of its composition and
	 * packaging. A composite reaching the product keeps its component lines, recomputed the same
	 * way, so that the detail of its layers is known on the product too (#38305).</p>
	 * <p>The user keeps the lines entered by hand: a manual line is left as is, and a manual
	 * component stays next to the formulated ones, its composite being then rolled up from all its
	 * components.</p>
	 */
	private final class PackMaterialListUpdate {

		private final ProductData formulatedProduct;

		private final List<PackMaterialListDataItem> packMaterials;

		private final MaterialContributions contributions;

		private final Set<PackMaterialListDataItem> toRemove = Collections.newSetFromMap(new IdentityHashMap<>());

		private final List<PackMaterialListDataItem> toRollUp = new ArrayList<>();

		private PackMaterialListUpdate(ProductData formulatedProduct, MaterialContributions contributions) {
			this.formulatedProduct = formulatedProduct;
			this.packMaterials = formulatedProduct.getPackMaterialList();
			this.contributions = contributions;
		}

		/**
		 * Updates, removes and adds the material lines, then rolls up the composites the user described.
		 */
		private void apply() {
			for (PackMaterialListDataItem packMaterial : CompositePackMaterials.materialsOf(packMaterials)) {
				updateMaterial(packMaterial);
			}
			packMaterials.removeIf(toRemove::contains);
			addNewMaterials();
			for (PackMaterialListDataItem composite : toRollUp) {
				CompositePackMaterials.rollUp(composite, packMaterials);
			}
		}

		/**
		 * Updates a material line, and its components, from what the product brings of its material.
		 *
		 * @param packMaterial a material line of the product, not a component
		 */
		private void updateMaterial(PackMaterialListDataItem packMaterial) {
			Pair<PackagingLevel, NodeRef> key = new Pair<>(packMaterial.getPkgLevel(), packMaterial.getPmlMaterial());
			MaterialContribution contribution = contributions.materials().remove(key);
			boolean hasManualComponent = CompositePackMaterials.hasManualComponent(packMaterial, packMaterials);
			if (Boolean.TRUE.equals(packMaterial.getIsManual())) {
				toRollUp.add(packMaterial);
			} else if (isEmpty(contribution) && !hasManualComponent) {
				toRemove.add(packMaterial);
				toRemove.addAll(CompositePackMaterials.componentsOf(packMaterial, packMaterials));
			} else {
				if (!isEmpty(contribution)) {
					applyContribution(packMaterial, contribution);
				}
				updateComponents(packMaterial, contributions.componentsOf(key));
				if (hasManualComponent) {
					toRollUp.add(packMaterial);
				}
			}
		}

		/**
		 * Updates the formulated components of a composite line, removing those no product brings
		 * any more and adding the new ones. Manual components are left as they are.
		 *
		 * @param composite a formulated material line of the product
		 * @param componentContributions the contributions of its components, by component material
		 */
		private void updateComponents(PackMaterialListDataItem composite, Map<NodeRef, MaterialContribution> componentContributions) {
			Map<NodeRef, MaterialContribution> remaining = new LinkedHashMap<>(componentContributions);
			for (PackMaterialListDataItem component : CompositePackMaterials.componentsOf(composite, packMaterials)) {
				MaterialContribution contribution = remaining.remove(component.getPmlMaterial());
				if (Boolean.TRUE.equals(component.getIsManual())) {
					continue;
				}
				if (isEmpty(contribution)) {
					toRemove.add(component);
				} else {
					applyContribution(component, contribution);
				}
			}
			CompositePackMaterials.addComponents(packMaterials, composite, newComponents(composite, remaining));
		}

		/**
		 * Adds a line, followed by its components, for each material no line of the product holds yet.
		 */
		private void addNewMaterials() {
			for (Map.Entry<Pair<PackagingLevel, NodeRef>, MaterialContribution> entry : contributions.materials().entrySet()) {
				if (!isEmpty(entry.getValue())) {
					PackMaterialListDataItem packMaterial = PackMaterialListDataItem.build().withMaterial(entry.getKey().getSecond())
							.withPkgLevel(entry.getKey().getFirst());
					applyContribution(packMaterial, entry.getValue());
					packMaterials.add(packMaterial);
					packMaterials.addAll(newComponents(packMaterial, contributions.componentsOf(entry.getKey())));
				}
			}
		}

		/**
		 * Builds the component lines of a composite.
		 *
		 * @param composite the composite line
		 * @param componentContributions the contributions of the components to build, by component material
		 * @return the new component lines
		 */
		private List<PackMaterialListDataItem> newComponents(PackMaterialListDataItem composite,
				Map<NodeRef, MaterialContribution> componentContributions) {
			List<PackMaterialListDataItem> components = new ArrayList<>();
			for (Map.Entry<NodeRef, MaterialContribution> entry : componentContributions.entrySet()) {
				if (!isEmpty(entry.getValue())) {
					PackMaterialListDataItem component = PackMaterialListDataItem.build().withMaterial(entry.getKey())
							.withPkgLevel(composite.getPkgLevel()).withParent(composite);
					applyContribution(component, entry.getValue());
					components.add(component);
				}
			}
			return components;
		}

		/**
		 * Sets the weight, share of the tare, recycled and bio-based shares and origins of a line.
		 *
		 * @param packMaterial the line to update
		 * @param contribution what the product brings of its material
		 */
		private void applyContribution(PackMaterialListDataItem packMaterial, MaterialContribution contribution) {
			packMaterial.setPmlWeight(contribution.weight().doubleValue());
			packMaterial.setPmlPerc(calculatePerc(formulatedProduct, packMaterial.getPkgLevel(), contribution.weight()));
			packMaterial.setPmlRecycledPercentage(contribution.recycledPercentage());
			packMaterial.setPmlBioBasedPercentage(contribution.bioBasedPercentage());
			packMaterial.setGeoOrigins(contribution.geoOriginList());
		}

		/**
		 * Whether a contribution brings no material.
		 *
		 * @param contribution a contribution, may be {@code null}
		 * @return {@code true} when there is no contribution or its weight is zero
		 */
		private boolean isEmpty(MaterialContribution contribution) {
			return (contribution == null) || (contribution.weight().doubleValue() == 0d);
		}
	}

	/**
	 * <p>calculatePerc.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @param packLevel a {@link fr.becpg.repo.product.data.constraints.PackagingLevel} object
	 * @param weight a {@link java.math.BigDecimal} object
	 * @return a {@link java.lang.Double} object
	 */
	private Double calculatePerc(ProductData formulatedProduct, PackagingLevel packLevel, BigDecimal weight) {
		BigDecimal tare = null;
		VariantPackagingData variantPackagingData = formulatedProduct.getDefaultVariantPackagingData();
		if (PackagingLevel.Secondary.equals(packLevel)) {
			tare = variantPackagingData.getTareSecondary();
		} else if (PackagingLevel.Tertiary.equals(packLevel)) {
			tare = variantPackagingData.getTareTertiary();
		} else if (PackagingLevel.Inner.equals(packLevel)) {
			tare = variantPackagingData.getTareInner();
		} else {
			tare = FormulationHelper.getTareInKg(formulatedProduct);
		}

		if (tare != null && tare.doubleValue() != 0d && weight != null) {
			return weight.divide(tare, MathContext.DECIMAL64).multiply(BigDecimal.valueOf(0.1d), MathContext.DECIMAL64).doubleValue();
		}
		return null;
	}

	/**
	 * <p>calculateMaterialWeight.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 */
	private void calculateMaterialWeight(ProductData formulatedProduct) {
		BigDecimal tare = FormulationHelper.getTareInKg(formulatedProduct);

		if (tare != null && tare.doubleValue() != 0d) {

			for (PackMaterialListDataItem packMateriDataItem : formulatedProduct.getPackMaterialList()) {
				if (packMateriDataItem.getPmlPerc() != null) {

					BigDecimal plmWeight = tare.multiply(BigDecimal.valueOf(packMateriDataItem.getPmlPerc())).multiply(BigDecimal.valueOf(10d),
							MathContext.DECIMAL64);
					packMateriDataItem.setPmlWeight(plmWeight.doubleValue());
				}
			}

		}

	}

	/**
	 * <p>calculateMaterialOfComposition.</p>
	 *
	 * @param formulatedProduct a {@link fr.becpg.repo.product.data.ProductData} object
	 * @return the contributions of the components
	 */
	private MaterialContributions calculateMaterialOfComposition(ProductData formulatedProduct) {

		MaterialContributions toUpdate = new MaterialContributions();
		if (!Boolean.TRUE.equals(formulatedProduct.getDropPackagingOfComponents())) {

			if (formulatedProduct.getCompoList(FormulationFilters.EFFECTIVE_VARIANT_COMPO) != null) {
				for (CompoListDataItem compoList : formulatedProduct.getCompoList(FormulationFilters.EFFECTIVE_VARIANT_COMPO)) {
					if (compoList.getProduct() != null) {

						ProductData compoProduct = alfrescoRepository.findOne(compoList.getProduct());
						if (compoProduct.getPackMaterialList() != null) {

							Double qtyUsed = compoList.getQtySubFormula();
							ProductUnit compoListUnit = compoList.getCompoListUnit();

							if ((qtyUsed != null) && (qtyUsed > 0)) {

								// get compoProduct qty
								Double compoProductQty = compoProduct.getQty();
								if (compoProductQty == null) {
									compoProductQty = 1d;
								}

								if (compoListUnit != null && compoListUnit.isP()) {
									if ((compoProduct.getUnit() != null) && !compoProduct.getUnit().isP()) {
										compoProductQty = 1d;
									}

								} else if (compoListUnit != null && (compoListUnit.isWeight() || compoListUnit.isVolume())) {
									compoProductQty = FormulationHelper.getNetWeight(compoProduct, 1d);
									qtyUsed = FormulationHelper.getQtyInKg(compoList);
								}

								MaterialSource source = new MaterialSource(compoProduct.getPackMaterialList(),
										scaleBy(qtyUsed, compoProductQty), PackMaterialListDataItem::getGeoOrigins);
								for (PackMaterialListDataItem packMateriDataItem : CompositePackMaterials.materialsOf(compoProduct.getPackMaterialList())) {
									if (packMateriDataItem.getPmlWeight() != null) {
										if ((compoProductQty != null) && !compoProductQty.isNaN() && !compoProductQty.isInfinite()
												&& (compoProductQty != 0d)) {

											PackagingLevel pkgLevel = packMateriDataItem.getPkgLevel();

											if (pkgLevel == null && compoProduct.isRawMaterial()) {
												pkgLevel = PackagingLevel.Primary;
											}

											Pair<PackagingLevel, NodeRef> key = new Pair<>(pkgLevel, packMateriDataItem.getPmlMaterial());

											accumulate(toUpdate, key, packMateriDataItem, source);
										} else {
											logger.error("QtyUsed/CompoProductQty is NaN or 0 or infinite:" + qtyUsed + " " + compoProductQty
													+ " for " + compoList.getProduct());
										}
									}
								}
							}
						}
					}
				}
			}
		}
		return toUpdate;
	}

	/**
	 * <p>calculateTareByMaterialItem.</p>
	 * <p>
	 * Recycled packaging is skipped: such a packaging is not destroyed by the product, so it
	 * contributes neither to the costs (already handled by the simple list handlers) nor to the
	 * packaging materials (see #35780). The check is done here so that it applies to the packaging
	 * list of the product as well as to the content of a packaging kit.
	 *
	 * @param dataItem a {@link fr.becpg.repo.product.data.productList.PackagingListDataItem} object
	 * @param toUpdate the contributions accumulated so far
	 * @param subQty a double
	 */
	private void calculateTareByMaterialItem(PackagingListDataItem dataItem, MaterialContributions toUpdate,
			double subQty) {

		if ((dataItem.getProduct() == null) || Boolean.TRUE.equals(dataItem.getIsRecycle())) {
			return;
		}

		if (nodeService.getType(dataItem.getProduct()).equals(PLMModel.TYPE_PACKAGINGKIT)) {
			if ((dataItem.getQty() != null) && ProductUnit.P.equals(dataItem.getPackagingListUnit())) {
				subQty *= dataItem.getQty();
			}
			ProductData packagingKitData = alfrescoRepository.findOne(dataItem.getProduct());
			if (packagingKitData.hasPackagingListEl()) {
				for (PackagingListDataItem p : packagingKitData.getPackagingList(FormulationFilters.EFFECTIVE_VARIANT_PACKAGING)) {
					calculateTareByMaterialItem(p, toUpdate, subQty);
				}
			}

		} else {
			calculateTareByMaterial(dataItem, toUpdate, subQty);
		}
	}

	/**
	 * <p>calculateTareByMaterial.</p>
	 *
	 * @param dataItem a {@link fr.becpg.repo.product.data.productList.PackagingListDataItem} object
	 * @param toUpdate the contributions accumulated so far
	 * @param subQty a double
	 */
	private void calculateTareByMaterial(PackagingListDataItem dataItem, MaterialContributions toUpdate,
			double subQty) {

		// Keep materials of primary packaging (without packaging kit)
		if ((dataItem.getProduct() != null)) {

			PackagingMaterialData packagingProduct = (PackagingMaterialData) alfrescoRepository.findOne(dataItem.getProduct());

			BigDecimal tare = FormulationHelper.getTareInKg(dataItem, packagingProduct).multiply(BigDecimal.valueOf(subQty * 1000d));

			if (hasPackMaterialList(packagingProduct)) {

				MaterialSource source = new MaterialSource(packagingProduct.getPackMaterialList(), scaleByTare(tare, packagingProduct),
						packMaterial -> geoOriginsOf(packMaterial, packagingProduct));
				for (PackMaterialListDataItem packMateriDataItem : CompositePackMaterials.materialsOf(packagingProduct.getPackMaterialList())) {
					if (packMateriDataItem.getPmlWeight() != null) {
						Pair<PackagingLevel, NodeRef> key = new Pair<>(dataItem.getPkgLevel(), packMateriDataItem.getPmlMaterial());
						accumulate(toUpdate, key, packMateriDataItem, source);
					}
				}

			} else if ((packagingProduct.getPackagingMaterials() != null) && (!packagingProduct.getPackagingMaterials().isEmpty())) {

				BigDecimal tareByMaterial = tare.divide(BigDecimal.valueOf(packagingProduct.getPackagingMaterials().size()), MathContext.DECIMAL64);
				for (NodeRef packagingMaterial : packagingProduct.getPackagingMaterials()) {

					Pair<PackagingLevel, NodeRef> key = new Pair<>(dataItem.getPkgLevel(), packagingMaterial);

					toUpdate.add(key, MaterialContribution.ofVirginMaterial(tareByMaterial, packagingProduct.getGeoOrigins()));
				}
			}
		}
	}

	/**
	 * <p>Adds what a material line brings, and what each of its components brings when it is a
	 * composite, to the contributions accumulated under that key.</p>
	 *
	 * @param toUpdate the contributions accumulated so far
	 * @param key the packaging level and material the line contributes to
	 * @param packMaterial a material line of the contributing product, with a weight
	 * @param source the material list of the contributing product and how it scales
	 */
	private void accumulate(MaterialContributions toUpdate, Pair<PackagingLevel, NodeRef> key, PackMaterialListDataItem packMaterial,
			MaterialSource source) {
		toUpdate.add(key, source.contributionOf(packMaterial));
		for (PackMaterialListDataItem component : CompositePackMaterials.componentsOf(packMaterial, source.packMaterials())) {
			if ((component.getPmlWeight() != null) && (component.getPmlMaterial() != null)) {
				toUpdate.addComponent(key, component.getPmlMaterial(), source.contributionOf(component));
			}
		}
	}

	/**
	 * Turns a weight of the material list of a component into the weight it brings through a
	 * composition line. Only applied once the quantities are known to be valid numbers.
	 *
	 * @param qtyUsed the quantity of the component used
	 * @param compoProductQty the quantity the material list of the component is expressed for
	 * @return the scaling of the weights of its material list
	 */
	private static UnaryOperator<BigDecimal> scaleBy(Double qtyUsed, Double compoProductQty) {
		return weight -> weight.multiply(BigDecimal.valueOf(qtyUsed)).divide(BigDecimal.valueOf(compoProductQty), MathContext.DECIMAL64);
	}

	/**
	 * Turns a weight of the material list of a packaging into the weight it brings through a
	 * packaging line, the list being expressed for the tare of the packaging.
	 *
	 * @param tare the weight of the packaging line, in grams
	 * @param packagingProduct the packaging
	 * @return the scaling of the weights of its material list
	 */
	private static UnaryOperator<BigDecimal> scaleByTare(BigDecimal tare, PackagingMaterialData packagingProduct) {
		BigDecimal productTare = FormulationHelper.getTareInKg(packagingProduct);
		if ((productTare == null) || (productTare.doubleValue() == 0d)) {
			return weight -> weight.multiply(tare);
		}
		BigDecimal productTareInGrams = productTare.multiply(BigDecimal.valueOf(1000d));
		return weight -> weight.multiply(tare).divide(productTareInGrams, MathContext.DECIMAL64);
	}

	/**
	 * <p>Gives the geographical origins to attach to a material coming from a packaging.</p>
	 *
	 * The origins declared on the material line win; the packaging falls back on its own
	 * <code>bcpg:productGeoOrigin</code> when its materials carry none.
	 *
	 * @param packMaterialListDataItem a {@link fr.becpg.repo.product.data.productList.PackMaterialListDataItem} object
	 * @param packagingProduct a {@link fr.becpg.repo.product.data.PackagingMaterialData} object
	 * @return a {@link java.util.List} object
	 */
	private List<NodeRef> geoOriginsOf(PackMaterialListDataItem packMaterialListDataItem, PackagingMaterialData packagingProduct) {
		if ((packMaterialListDataItem.getGeoOrigins() != null) && !packMaterialListDataItem.getGeoOrigins().isEmpty()) {
			return packMaterialListDataItem.getGeoOrigins();
		}
		return packagingProduct.getGeoOrigins();
	}

	/**
	 * <p>Tells whether the packaging details its materials in a packMaterialList.</p>
	 *
	 * The entity template of a packaging material always creates the datalist, so its mere existence
	 * says nothing: only a filled list takes precedence over the <code>pack:pmMaterialRefs</code>
	 * associations.
	 *
	 * @param packagingProduct a {@link fr.becpg.repo.product.data.PackagingMaterialData} object
	 * @return true when the packaging has at least one packMaterialList line
	 */
	private boolean hasPackMaterialList(PackagingMaterialData packagingProduct) {
		return (packagingProduct.getPackMaterialList() != null) && !packagingProduct.getPackMaterialList().isEmpty();
	}

	/**
	 * <p>The material list of a product contributing to the formulated product, with the factor
	 * turning its weights into weights of the formulated product and the origins of its lines.</p>
	 *
	 * @param packMaterials the material list of the contributing product
	 * @param scale turns a weight of that list into a weight of the formulated product
	 * @param geoOrigins gives the geographical origins of a line of that list
	 */
	private record MaterialSource(List<PackMaterialListDataItem> packMaterials, UnaryOperator<BigDecimal> scale,
			Function<PackMaterialListDataItem, List<NodeRef>> geoOrigins) {

		/**
		 * What a line of the list brings to the formulated product.
		 *
		 * @param packMaterial a line of the list, with a weight
		 * @return its contribution
		 */
		MaterialContribution contributionOf(PackMaterialListDataItem packMaterial) {
			return MaterialContribution.of(packMaterial, scale.apply(BigDecimal.valueOf(packMaterial.getPmlWeight())), geoOrigins.apply(packMaterial));
		}
	}

	/**
	 * <p>The contributions to the formulated product, by packaging level and material, and for
	 * a composite material by component material as well.</p>
	 *
	 * @param materials the contributions by packaging level and material
	 * @param components the contributions of the components of each composite, by component material
	 */
	private record MaterialContributions(Map<Pair<PackagingLevel, NodeRef>, MaterialContribution> materials,
			Map<Pair<PackagingLevel, NodeRef>, Map<NodeRef, MaterialContribution>> components) {

		MaterialContributions() {
			this(new LinkedHashMap<>(), new LinkedHashMap<>());
		}

		/**
		 * Adds a contribution to the material already accumulated under that key.
		 *
		 * @param key the packaging level and material
		 * @param contribution the contribution to add
		 */
		void add(Pair<PackagingLevel, NodeRef> key, MaterialContribution contribution) {
			materials.merge(key, contribution, MaterialContribution::add);
		}

		/**
		 * Adds the contribution of a component to the composite accumulated under that key.
		 *
		 * @param key the packaging level and material of the composite
		 * @param componentMaterial the material of the component
		 * @param contribution the contribution to add
		 */
		void addComponent(Pair<PackagingLevel, NodeRef> key, NodeRef componentMaterial, MaterialContribution contribution) {
			components.computeIfAbsent(key, k -> new LinkedHashMap<>()).merge(componentMaterial, contribution, MaterialContribution::add);
		}

		/**
		 * The contributions of the components of the composite accumulated under that key.
		 *
		 * @param key the packaging level and material of the composite
		 * @return the contributions by component material, empty for a mono-material
		 */
		Map<NodeRef, MaterialContribution> componentsOf(Pair<PackagingLevel, NodeRef> key) {
			return components.getOrDefault(key, Map.of());
		}
	}

	/**
	 * <p>What one packaging material of one packaging level contributes to the formulated product.</p>
	 *
	 * @param weight the material weight, in grams
	 * @param recycledWeight the share of that weight made of recycled material, in grams
	 * @param bioBasedWeight the share of that weight made of bio-based plastic, in grams
	 * @param geoOrigins the geographical origins declared by the contributing material lines
	 */
	private record MaterialContribution(BigDecimal weight, BigDecimal recycledWeight, BigDecimal bioBasedWeight, Set<NodeRef> geoOrigins) {

		private static final BigDecimal HUNDRED = BigDecimal.valueOf(100d);

		static MaterialContribution of(PackMaterialListDataItem packMaterial, BigDecimal weight, List<NodeRef> geoOrigins) {
			return new MaterialContribution(weight, shareOf(weight, packMaterial.getPmlRecycledPercentage()),
					shareOf(weight, packMaterial.getPmlBioBasedPercentage()), toSet(geoOrigins));
		}

		static MaterialContribution ofVirginMaterial(BigDecimal weight, List<NodeRef> geoOrigins) {
			return new MaterialContribution(weight, BigDecimal.ZERO, BigDecimal.ZERO, toSet(geoOrigins));
		}

		MaterialContribution add(MaterialContribution other) {
			Set<NodeRef> mergedGeoOrigins = new LinkedHashSet<>(geoOrigins);
			mergedGeoOrigins.addAll(other.geoOrigins);
			return new MaterialContribution(weight.add(other.weight), recycledWeight.add(other.recycledWeight),
					bioBasedWeight.add(other.bioBasedWeight), mergedGeoOrigins);
		}

		Double recycledPercentage() {
			return percentageOf(recycledWeight);
		}

		/**
		 * The bio-based share stays empty when no contributing material declares one, so
		 * that products without bio-based plastic keep an empty column.
		 */
		Double bioBasedPercentage() {
			return bioBasedWeight.signum() == 0 ? null : percentageOf(bioBasedWeight);
		}

		List<NodeRef> geoOriginList() {
			return new ArrayList<>(geoOrigins);
		}

		private Double percentageOf(BigDecimal share) {
			if (weight.doubleValue() == 0d) {
				return null;
			}
			return share.divide(weight, MathContext.DECIMAL64).multiply(HUNDRED).doubleValue();
		}

		private static BigDecimal shareOf(BigDecimal weight, Double percentage) {
			return BigDecimal.valueOf(percentage != null ? percentage : 0d).multiply(weight).divide(HUNDRED, MathContext.DECIMAL64);
		}

		private static Set<NodeRef> toSet(List<NodeRef> geoOrigins) {
			return geoOrigins != null ? new LinkedHashSet<>(geoOrigins) : new LinkedHashSet<>();
		}
	}
}
