package fr.becpg.repo.product.formulation;

import java.math.BigDecimal;

import fr.becpg.repo.product.data.packaging.VariantPackagingData;

/**
 * Tares of the logistic units of a product (inner pack, case, pallet), in kg.
 *
 * The inner, secondary and tertiary packaging carried by the components of the composition count for each unit of
 * the product, like its primary tare: a case of 50 products holds the packaging share of 50 units of each component,
 * and a pallet holds whole cases (#31701).
 *
 * @param tarePrimary the primary tare of one unit of the product, its components included
 * @param own the packaging of the product itself
 * @param composition the inner, secondary and tertiary tare of the components for one unit of the product
 */
public record LogisticTares(BigDecimal tarePrimary, VariantPackagingData own, VariantPackagingData composition) {

	/**
	 * Tare of an inner pack: (unit tare + inner tare of the components) per product, times the products of the pack,
	 * plus the inner packaging of the product.
	 *
	 * @param productPerInnerPack the number of products of an inner pack
	 * @return the tare of an inner pack
	 */
	public BigDecimal innerTare(int productPerInnerPack) {
		return tarePrimary.add(composition.getTareInner()).multiply(BigDecimal.valueOf(productPerInnerPack)).add(own.getTareInner());
	}

	/**
	 * Tare of a case: (unit tare + secondary tare of the components) per product, times the products of the case,
	 * plus the secondary packaging of the product.
	 *
	 * @param productPerBoxes the number of products of a case
	 * @return the tare of a case
	 */
	public BigDecimal secondaryTare(int productPerBoxes) {
		return tarePrimary.add(composition.getTareSecondary()).multiply(BigDecimal.valueOf(productPerBoxes)).add(own.getTareSecondary());
	}

	/**
	 * Tare of a pallet: the tare of its cases, plus the tertiary tare of the components for each product it holds,
	 * plus the tertiary packaging of the product.
	 *
	 * @param productPerBoxes the number of products of a case
	 * @param boxesPerPallet the number of cases of a pallet
	 * @return the tare of a pallet
	 */
	public BigDecimal tertiaryTare(int productPerBoxes, int boxesPerPallet) {
		BigDecimal casesTare = secondaryTare(productPerBoxes).multiply(BigDecimal.valueOf(boxesPerPallet));
		BigDecimal componentsTare = composition.getTareTertiary().multiply(BigDecimal.valueOf((long) productPerBoxes * boxesPerPallet));
		return casesTare.add(componentsTare).add(own.getTareTertiary());
	}
}
