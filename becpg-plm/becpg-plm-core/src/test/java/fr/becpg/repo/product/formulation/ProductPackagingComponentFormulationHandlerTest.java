/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.model.PackModel;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.PackagingMaterialData;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.constraints.TareUnit;
import fr.becpg.repo.product.data.productList.PackagingComponentListDataItem;
import fr.becpg.repo.repository.AlfrescoRepository;

/**
 * Unit tests for {@link ProductPackagingComponentFormulationHandler}: the component list of a
 * finished product formulated from its packaging list.
 *
 * @author matthieu
 */
public class ProductPackagingComponentFormulationHandlerTest {

	private static final NodeRef BOTTLE_PACK = new NodeRef("workspace://SpacesStore/bottle-pack");

	private static final NodeRef CASE_PACK = new NodeRef("workspace://SpacesStore/case-pack");

	private static final NodeRef PP = new NodeRef("workspace://SpacesStore/mat-pp");

	private static final NodeRef GLASS = new NodeRef("workspace://SpacesStore/mat-glass");

	private static final NodeRef CARDBOARD = new NodeRef("workspace://SpacesStore/mat-cardboard");

	private static final String CASE_NAME = "Shipping case";

	private PackagingElementCollector collector;

	private AlfrescoRepository<ProductData> repository;

	private ProductPackagingComponentFormulationHandler handler;

	@SuppressWarnings("unchecked")
	@Before
	public void setUp() {
		collector = mock(PackagingElementCollector.class);
		repository = mock(AlfrescoRepository.class);
		NodeService nodeService = mock(NodeService.class);
		when(nodeService.getProperty(CASE_PACK, ContentModel.PROP_NAME)).thenReturn(CASE_NAME);
		when(nodeService.getProperty(BOTTLE_PACK, ContentModel.PROP_NAME)).thenReturn("Bottle 50 ml");

		handler = new ProductPackagingComponentFormulationHandler();
		handler.setPackagingElementCollector(collector);
		handler.setAlfrescoRepository(repository);
		handler.setNodeService(nodeService);
	}

	@Test
	public void listsOneLinePerComponentOfThePackagings() {
		FinishedProductData product = productWithList();
		when(collector.elementsOf(product)).thenReturn(List.of(
				new PackagingElement(BOTTLE_PACK, PackagingLevel.Primary, null, GLASS, 70d, 70d, 1d, 25d, true, "Bottle", "PCR"),
				new PackagingElement(BOTTLE_PACK, PackagingLevel.Primary, null, PP, 5d, 5d, 2d, 0d, true, "Cap/bouchon", null)));

		handler.process(product);

		List<PackagingComponentListDataItem> lines = product.getPackagingComponentList();
		assertEquals(2, lines.size());
		PackagingComponentListDataItem cap = lines.get(1);
		assertEquals("Cap/bouchon", cap.getComponent());
		assertEquals(BOTTLE_PACK, cap.getProduct());
		assertEquals(PackagingLevel.Primary, cap.getPkgLevel());
		assertEquals(PP, cap.getMaterial());
		assertEquals(10d, PackagingComponentMaterials.weightInKg(cap).doubleValue() * 1000d, 0.001d);
		assertEquals(12.5d, cap.getPerc(), 0.001d);
		assertEquals(0d, cap.getRecycledPerc(), 0.001d);
		assertTrue(cap.getFoodContact());
		assertEquals("PCR", lines.get(0).getRecycledOrigin());
		assertEquals(87.5d, lines.get(0).getPerc(), 0.001d);
	}

	@Test
	public void namesOnlyThePackagingOfAPackagingWithoutComponentList() {
		FinishedProductData product = productWithList();
		when(collector.elementsOf(product)).thenReturn(List.of(
				new PackagingElement(CASE_PACK, PackagingLevel.Secondary, null, CARDBOARD, 40d, 40d, 0.25d, 80d, false, CASE_NAME)));

		handler.process(product);

		PackagingComponentListDataItem line = product.getPackagingComponentList().get(0);
		assertNull(line.getComponent());
		assertEquals(CASE_PACK, line.getProduct());
		assertEquals(CARDBOARD, line.getMaterial());
		assertNull(line.getRecycledOrigin());
		assertEquals(100d, line.getPerc(), 0.001d);
	}

	@Test
	public void keepsManualLinesAndUpdatesFormulatedLinesInPlace() {
		FinishedProductData product = productWithList();
		PackagingComponentListDataItem manual = PackagingComponentListDataItem.build().withComponent("Leaflet").withTare(10d, TareUnit.g);
		manual.setIsManual(true);
		PackagingComponentListDataItem previousCap = formulatedCap();
		PackagingComponentListDataItem removedLine = PackagingComponentListDataItem.build().withComponent("Seal");
		removedLine.setProduct(BOTTLE_PACK);
		product.getPackagingComponentList().addAll(List.of(manual, previousCap, removedLine));
		when(collector.elementsOf(product)).thenReturn(List.of(
				new PackagingElement(BOTTLE_PACK, PackagingLevel.Primary, null, PP, 10d, 10d, 1d, 30d, true, "Cap/bouchon")));

		handler.process(product);

		List<PackagingComponentListDataItem> lines = product.getPackagingComponentList();
		assertEquals(2, lines.size());
		assertSame(manual, lines.get(0));
		assertSame(previousCap, lines.get(1));
		assertEquals(30d, previousCap.getRecycledPerc(), 0.001d);
		assertEquals(50d, manual.getPerc(), 0.001d);
		assertEquals(50d, previousCap.getPerc(), 0.001d);
	}

	@Test
	public void leavesPackagingEntitiesAndProductsWithoutTheListAlone() {
		PackagingMaterialData packaging = new PackagingMaterialData();
		handler.process(packaging);
		verify(collector, never()).elementsOf(any());

		FinishedProductData product = new FinishedProductData();
		when(repository.hasDataList(product, PackModel.TYPE_PACKAGING_COMPONENT_LIST)).thenReturn(false);
		handler.process(product);
		assertNull(product.getPackagingComponentList());
		assertFalse(ProductPackagingComponentFormulationHandler.isFormulatedFromPackagingList(packaging));
	}

	private FinishedProductData productWithList() {
		FinishedProductData product = new FinishedProductData();
		product.setName("Night cream");
		product.setPackagingComponentList(new ArrayList<>());
		when(repository.hasDataList(product, PackModel.TYPE_PACKAGING_COMPONENT_LIST)).thenReturn(true);
		return product;
	}

	private PackagingComponentListDataItem formulatedCap() {
		PackagingComponentListDataItem cap = PackagingComponentListDataItem.build().withComponent("Cap/bouchon").withMaterial(PP)
				.withRecycledPerc(0d);
		cap.setProduct(BOTTLE_PACK);
		cap.setPkgLevel(PackagingLevel.Primary);
		return cap;
	}
}
