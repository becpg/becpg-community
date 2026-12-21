/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.NodeService;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PackModel;
import fr.becpg.repo.formulation.FormulationBaseHandler;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.SemiFinishedProductData;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.constraints.TareUnit;
import fr.becpg.repo.product.data.productList.PackagingComponentListDataItem;
import fr.becpg.repo.repository.AlfrescoRepository;

/**
 * <p>
 * Formulates the packaging component list ({@code pack:packagingComponentList}) of a finished or
 * semi-finished product from its packaging list: one line per element the
 * {@link PackagingElementCollector} reaches, packaging kits unfolded at every level.
 * </p>
 * <p>
 * A packaging detailed by a component list brings one line per declared component; any other
 * packaging brings one line per material of its own material list. Each line carries the level of
 * the packaging line, the packaging, the component, the material, the weight per product, the
 * weight share, the recycled content and origin and the contact with the product, so that the
 * component requirements of the product specifications are checked against the regulatory usages
 * and countries of the product itself.
 * </p>
 * <p>
 * The lines are formulated: they are rebuilt at each formulation, a line marked as manual
 * ({@code bcpg:isManualListItem}) being kept as is and counted in the weight shares.
 * </p>
 *
 * @author matthieu
 */
public class ProductPackagingComponentFormulationHandler extends FormulationBaseHandler<ProductData> {

	private static final Log logger = LogFactory.getLog(ProductPackagingComponentFormulationHandler.class);

	private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100d);

	private AlfrescoRepository<ProductData> alfrescoRepository;

	private PackagingElementCollector packagingElementCollector;

	private NodeService nodeService;

	/**
	 * <p>Setter for the field <code>alfrescoRepository</code>.</p>
	 *
	 * @param alfrescoRepository the repository the data lists are checked in
	 */
	public void setAlfrescoRepository(AlfrescoRepository<ProductData> alfrescoRepository) {
		this.alfrescoRepository = alfrescoRepository;
	}

	/**
	 * <p>Setter for the field <code>packagingElementCollector</code>.</p>
	 *
	 * @param packagingElementCollector the collector walking the packaging list
	 */
	public void setPackagingElementCollector(PackagingElementCollector packagingElementCollector) {
		this.packagingElementCollector = packagingElementCollector;
	}

	/**
	 * <p>Setter for the field <code>nodeService</code>.</p>
	 *
	 * @param nodeService the node service the packaging names are read with
	 */
	public void setNodeService(NodeService nodeService) {
		this.nodeService = nodeService;
	}

	/**
	 * Whether the component list of a product is formulated from its packaging list rather than
	 * entered by hand: true for a finished or semi-finished product, false for a packaging, a
	 * packaging kit or a product specification.
	 *
	 * @param product the product
	 * @return {@code true} when the component list of the product is formulated
	 */
	public static boolean isFormulatedFromPackagingList(ProductData product) {
		return (product instanceof FinishedProductData) || (product instanceof SemiFinishedProductData);
	}

	/** {@inheritDoc} */
	@Override
	public boolean process(ProductData formulatedProduct) {
		if (!accept(formulatedProduct)) {
			return true;
		}
		if (formulatedProduct.getPackagingComponentList() == null) {
			formulatedProduct.setPackagingComponentList(new ArrayList<>());
		}
		List<PackagingComponentListDataItem> lines = formulatedProduct.getPackagingComponentList();
		updateFormulatedLines(lines, packagingElementCollector.elementsOf(formulatedProduct));
		applyWeightShares(lines);
		if (logger.isDebugEnabled()) {
			logger.debug("Formulated " + lines.size() + " packaging component line(s) on " + formulatedProduct.getName());
		}
		return true;
	}

	private boolean accept(ProductData product) {
		if (!isFormulatedFromPackagingList(product) || product.getAspects().contains(BeCPGModel.ASPECT_ENTITY_TPL)) {
			return false;
		}
		return ((product.getPackagingComponentList() != null) && !product.getPackagingComponentList().isEmpty())
				|| alfrescoRepository.hasDataList(product, PackModel.TYPE_PACKAGING_COMPONENT_LIST);
	}

	/**
	 * Replaces the formulated lines by the lines of the elements, an existing line describing the
	 * same element being updated in place rather than recreated. Manual lines are left untouched.
	 */
	private void updateFormulatedLines(List<PackagingComponentListDataItem> lines, List<PackagingElement> elements) {
		List<PackagingComponentListDataItem> previousLines = formulatedLines(lines);
		lines.removeAll(previousLines);
		for (PackagingElement element : elements) {
			PackagingComponentListDataItem line = takeLineOf(element, previousLines);
			fillLine(line, element);
			lines.add(line);
		}
	}

	private List<PackagingComponentListDataItem> formulatedLines(List<PackagingComponentListDataItem> lines) {
		List<PackagingComponentListDataItem> formulatedLines = new ArrayList<>();
		for (PackagingComponentListDataItem line : lines) {
			if (!Boolean.TRUE.equals(line.getIsManual())) {
				formulatedLines.add(line);
			}
		}
		return formulatedLines;
	}

	private PackagingComponentListDataItem takeLineOf(PackagingElement element, List<PackagingComponentListDataItem> previousLines) {
		String component = componentOf(element);
		for (PackagingComponentListDataItem line : previousLines) {
			if (Objects.equals(line.getProduct(), element.source()) && (line.getPkgLevel() == element.level())
					&& Objects.equals(line.getComponent(), component) && Objects.equals(line.getMaterial(), element.material())) {
				previousLines.remove(line);
				return line;
			}
		}
		return PackagingComponentListDataItem.build();
	}

	/**
	 * Fills the line of one element: the quantity is the number of pieces one product carries and
	 * the tare the weight of one piece, so that the weight of the line is its weight per product.
	 */
	private void fillLine(PackagingComponentListDataItem line, PackagingElement element) {
		line.setComponent(componentOf(element));
		line.setMaterial(element.material());
		line.setQty(element.units());
		line.setTare(element.unitWeight());
		line.setTareUnit(TareUnit.g);
		line.setRecycledPerc(element.recycledPercentage());
		line.setRecycledOrigin(element.recycledOrigin());
		line.setFoodContact(element.foodContact());
		line.setFeatureCode(element.featureCode());
		line.setProduct(element.source());
		line.setPkgLevel(element.level());
		line.setDeclType(DeclarationType.Declare);
		line.setIsManual(Boolean.FALSE);
	}

	/**
	 * The collector labels an element of a packaging without component list with the name of the
	 * packaging, which is not a component: the line names its packaging only.
	 */
	private String componentOf(PackagingElement element) {
		if ((element.label() == null) || (element.source() == null)) {
			return element.label();
		}
		Object packagingName = nodeService.getProperty(element.source(), ContentModel.PROP_NAME);
		return Objects.equals(element.label(), packagingName) ? null : element.label();
	}

	private void applyWeightShares(List<PackagingComponentListDataItem> lines) {
		BigDecimal total = BigDecimal.ZERO;
		for (PackagingComponentListDataItem line : PackagingComponentMaterials.declaredComponents(lines)) {
			total = total.add(PackagingComponentMaterials.weightInKg(line));
		}
		for (PackagingComponentListDataItem line : lines) {
			boolean omitted = DeclarationType.Omit.equals(line.getDeclType());
			line.setPerc(omitted ? null : sharePerc(PackagingComponentMaterials.weightInKg(line), total));
		}
	}

	private Double sharePerc(BigDecimal part, BigDecimal total) {
		if (total.signum() == 0) {
			return null;
		}
		return part.divide(total, MathContext.DECIMAL64).multiply(ONE_HUNDRED).doubleValue();
	}
}
