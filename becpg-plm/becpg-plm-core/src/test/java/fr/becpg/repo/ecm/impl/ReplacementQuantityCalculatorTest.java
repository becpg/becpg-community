package fr.becpg.repo.ecm.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.util.Pair;
import org.junit.Test;

import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;

/**
 * Unit tests for {@link ReplacementQuantityCalculator}.
 */
public class ReplacementQuantityCalculatorTest {

	private static final double DELTA = 1e-9;

	private static final NodeRef SOURCE_A = new NodeRef("workspace://SpacesStore/source-a");
	private static final NodeRef SOURCE_B = new NodeRef("workspace://SpacesStore/source-b");
	private static final NodeRef TARGET = new NodeRef("workspace://SpacesStore/target");

	@Test
	public void packagingReplacementKeepsTheReplacedLineQuantityWhenTheComponentAppearsTwice() {
		PackagingListDataItem firstPeriod = packaging("line-1", SOURCE_A, 0.005d, ProductUnit.kg);
		PackagingListDataItem secondPeriod = packaging("line-2", SOURCE_A, 0.005d, ProductUnit.kg);

		Pair<Double, ProductUnit> qty = ReplacementQuantityCalculator.sumPackaging(List.of(SOURCE_A), firstPeriod,
				List.of(firstPeriod, secondPeriod));

		assertEquals(0.005d, qty.getFirst(), DELTA);
	}

	@Test
	public void compoReplacementKeepsTheReplacedLineQuantityWhenTheComponentAppearsTwice() {
		CompoListDataItem firstPeriod = compo("line-1", SOURCE_A, 0.005d);
		CompoListDataItem secondPeriod = compo("line-2", SOURCE_A, 0.005d);

		Pair<Double, ProductUnit> qty = ReplacementQuantityCalculator.sumCompo(List.of(SOURCE_A), secondPeriod,
				List.of(firstPeriod, secondPeriod), TARGET);

		assertEquals(0.005d, qty.getFirst(), DELTA);
	}

	@Test
	public void mergeOfDifferentSourcesAddsTheirQuantities() {
		CompoListDataItem lineA = compo("line-a", SOURCE_A, 2d);
		CompoListDataItem lineB = compo("line-b", SOURCE_B, 3d);

		Pair<Double, ProductUnit> qty = ReplacementQuantityCalculator.sumCompo(List.of(SOURCE_A, SOURCE_B), lineA, List.of(lineA, lineB),
				TARGET);

		assertEquals(5d, qty.getFirst(), DELTA);
	}

	@Test
	public void mergeIntoOneOfTheSourcesAppliesTheTargetDensityAndUnit() {
		CompoListDataItem lineA = compo("line-a", SOURCE_A, 2d).withUnit(ProductUnit.L);
		lineA.setQtySubFormula(4d);
		CompoListDataItem lineB = compo("line-b", SOURCE_B, 3d);

		Pair<Double, ProductUnit> qty = ReplacementQuantityCalculator.sumCompo(List.of(SOURCE_A, SOURCE_B), lineB, List.of(lineA, lineB),
				SOURCE_A);

		assertEquals(10d, qty.getFirst(), DELTA);
		assertEquals(ProductUnit.L, qty.getSecond());
	}

	@Test
	public void packagingQuantitiesAreConvertedToTheReplacedLineUnit() {
		PackagingListDataItem lineA = packaging("line-a", SOURCE_A, 1d, ProductUnit.kg);
		PackagingListDataItem lineB = packaging("line-b", SOURCE_B, 500d, ProductUnit.g);

		Pair<Double, ProductUnit> qty = ReplacementQuantityCalculator.sumPackaging(List.of(SOURCE_A, SOURCE_B), lineA,
				List.of(lineA, lineB));

		assertEquals(1.5d, qty.getFirst(), DELTA);
	}

	@Test
	public void packagingLineInAnUnconvertibleUnitIsLeftOut() {
		PackagingListDataItem lineA = packaging("line-a", SOURCE_A, 1d, ProductUnit.kg);
		PackagingListDataItem lineB = packaging("line-b", SOURCE_B, 2d, ProductUnit.P);

		Pair<Double, ProductUnit> qty = ReplacementQuantityCalculator.sumPackaging(List.of(SOURCE_A, SOURCE_B), lineA,
				List.of(lineA, lineB));

		assertEquals(1d, qty.getFirst(), DELTA);
	}

	@Test
	public void lineWithoutQuantityCountsAsZero() {
		CompoListDataItem lineA = compo("line-a", SOURCE_A, null);

		Pair<Double, ProductUnit> qty = ReplacementQuantityCalculator.sumCompo(List.of(SOURCE_A), lineA, List.of(lineA), TARGET);

		assertEquals(0d, qty.getFirst(), DELTA);
	}

	@Test
	public void replacedLineIsCountedWhenTheEntityListIsMissing() {
		CompoListDataItem lineA = compo("line-a", SOURCE_A, 2d);

		Pair<Double, ProductUnit> qty = ReplacementQuantityCalculator.sumCompo(List.of(SOURCE_A), lineA, null, TARGET);

		assertEquals(2d, qty.getFirst(), DELTA);
	}

	@Test
	public void unitsThatCannotBeConvertedGiveNoFactor() {
		assertNull(ReplacementQuantityCalculator.calculateUnitFactor(ProductUnit.kg, ProductUnit.P));
		assertEquals(1000d, ReplacementQuantityCalculator.calculateUnitFactor(ProductUnit.g, ProductUnit.kg), DELTA);
	}

	private static CompoListDataItem compo(String id, NodeRef component, Double qty) {
		CompoListDataItem line = CompoListDataItem.build().withProduct(component).withQty(qty).withUnit(ProductUnit.kg);
		line.setNodeRef(new NodeRef("workspace://SpacesStore/" + id));
		return line;
	}

	private static PackagingListDataItem packaging(String id, NodeRef component, Double qty, ProductUnit unit) {
		PackagingListDataItem line = PackagingListDataItem.build().withProduct(component).withQty(qty).withUnit(unit);
		line.setNodeRef(new NodeRef("workspace://SpacesStore/" + id));
		return line;
	}
}
