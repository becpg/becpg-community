/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.model.GS1Model;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.PackagingKitData;
import fr.becpg.repo.product.data.PackagingMaterialData;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.constraints.ProductUnit;
import fr.becpg.repo.product.data.constraints.TareUnit;
import fr.becpg.repo.product.data.packaging.VariantPackagingData;
import fr.becpg.repo.product.data.productList.PackMaterialListDataItem;
import fr.becpg.repo.product.data.productList.PackagingComponentListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.repo.repository.AlfrescoRepository;

/**
 * Unit tests of {@link PackagingElementCollector}: how a packaging list unfolds into elements.
 *
 * @author matthieu
 */
public class PackagingElementCollectorTest {

	private static final String LID = "LID";

	private static final String SEAL = "PEEL_OFF_FOIL_LID";

	private final NodeRef productRef = new NodeRef("workspace://SpacesStore/product");

	private final NodeRef jarRef = new NodeRef("workspace://SpacesStore/jar");

	private final NodeRef sealRef = new NodeRef("workspace://SpacesStore/seal");

	private final NodeRef kitRef = new NodeRef("workspace://SpacesStore/kit");

	private final NodeRef plastic = new NodeRef("workspace://SpacesStore/plastic");

	private final NodeRef aluminium = new NodeRef("workspace://SpacesStore/aluminium");

	private AlfrescoRepository<ProductData> alfrescoRepository;

	private NodeService nodeService;

	private PackagingElementCollector collector;

	private FinishedProductData product;

	@SuppressWarnings("unchecked")
	@Before
	public void setUp() {
		alfrescoRepository = mock(AlfrescoRepository.class);
		nodeService = mock(NodeService.class);
		collector = new PackagingElementCollector(alfrescoRepository, nodeService);
		product = new FinishedProductData();
	}

	@Test
	public void aPackagingWithComponentsGivesOneElementPerDeclaredComponent() {
		PackagingMaterialData jar = packaging(jarRef);
		jar.setPackagingComponentList(new ArrayList<>(List.of(
				PackagingComponentListDataItem.build().withMaterial(plastic).withTare(12d, TareUnit.g),
				PackagingComponentListDataItem.build().withMaterial(plastic).withTare(4d, TareUnit.g).withFeatureCode(LID), omitted())));
		withPackaging(PackagingListDataItem.build().withProduct(jarRef).withPkgLevel(PackagingLevel.Primary));

		List<PackagingElement> elements = collector.elementsOf(product);

		assertEquals(2, elements.size());
		assertNull(elements.get(0).featureCode());
		assertEquals(12d, elements.get(0).weight(), 0.0001d);
		assertEquals(LID, elements.get(1).featureCode());
		assertEquals(jarRef, elements.get(1).source());
		assertEquals(PackagingLevel.Primary, elements.get(1).level());
	}

	@Test
	public void aPackagingWithoutComponentsTakesItsFeatureFromItsSheet() {
		PackagingMaterialData seal = packaging(sealRef);
		seal.setPackMaterialList(new ArrayList<>(List.of(PackMaterialListDataItem.build().withMaterial(aluminium).withWeight(0.97d))));
		when(nodeService.getProperty(sealRef, GS1Model.PROP_PACKAGING_FEATURE_CODE)).thenReturn(SEAL);
		withPackaging(PackagingListDataItem.build().withProduct(sealRef).withPkgLevel(PackagingLevel.Primary));

		List<PackagingElement> elements = collector.elementsOf(product);

		assertEquals(1, elements.size());
		assertEquals(SEAL, elements.get(0).featureCode());
		assertEquals(aluminium, elements.get(0).material());
	}

	@Test
	public void aPackagingWithoutAnyMaterialIsStillAnElement() {
		packaging(jarRef);
		withPackaging(PackagingListDataItem.build().withProduct(jarRef).withPkgLevel(PackagingLevel.Primary));

		List<PackagingElement> elements = collector.elementsOf(product);

		assertEquals(1, elements.size());
		assertNull(elements.get(0).material());
	}

	@Test
	public void piecesMultiplyThroughTheLineAndTheComponent() {
		PackagingMaterialData jar = packaging(jarRef);
		jar.setPackagingComponentList(new ArrayList<>(
				List.of(PackagingComponentListDataItem.build().withMaterial(plastic).withTare(4d, TareUnit.g).withQty(2d).withRecycledPerc(30d))));
		withPackaging(PackagingListDataItem.build().withProduct(jarRef).withQty(6d).withUnit(ProductUnit.P).withPkgLevel(PackagingLevel.Primary));

		PackagingElement element = collector.elementsOf(product).get(0);

		assertEquals(12d, element.units(), 0.0001d);
		assertEquals(4d, element.unitWeight(), 0.0001d);
		assertEquals(8d, element.weight(), 0.0001d);
		assertEquals(Double.valueOf(30d), element.recycledPercentage());
	}

	@Test
	public void theOriginOfTheRecycledMaterialIsCarriedWithTheComponent() {
		PackagingMaterialData jar = packaging(jarRef);
		PackagingComponentListDataItem component = PackagingComponentListDataItem.build().withMaterial(plastic).withTare(4d, TareUnit.g)
				.withRecycledPerc(30d);
		component.setRecycledOrigin("OtherStreams");
		jar.setPackagingComponentList(new ArrayList<>(List.of(component)));
		withPackaging(PackagingListDataItem.build().withProduct(jarRef).withQty(6d).withUnit(ProductUnit.P).withPkgLevel(PackagingLevel.Primary));

		PackagingElement element = collector.elementsOf(product).get(0);

		assertEquals("OtherStreams", element.recycledOrigin());
		assertEquals(7.2d, element.productRecycledWeight(), 0.0001d);
	}

	@Test
	public void aPackagingForManyProductsIsSharedBetweenThem() {
		packaging(jarRef);
		withPackaging(PackagingListDataItem.build().withProduct(jarRef).withQty(720d).withUnit(ProductUnit.PP).withPkgLevel(PackagingLevel.Tertiary));

		assertEquals(1d / 720d, collector.elementsOf(product).get(0).units(), 0.000001d);
	}

	@Test
	public void aTertiaryPackagingInPiecesIsDividedByTheProductsPerPallet() {
		packaging(jarRef);
		VariantPackagingData packagingData = new VariantPackagingData();
		packagingData.setProductPerBoxes(12);
		packagingData.setBoxesPerPallet(120);
		product.setDefaultVariantPackagingData(packagingData);
		withPackaging(PackagingListDataItem.build().withProduct(jarRef).withQty(1d).withUnit(ProductUnit.P).withPkgLevel(PackagingLevel.Tertiary));

		assertEquals(1d / 1440d, collector.elementsOf(product).get(0).units(), 0.000001d);
	}

	@Test
	public void foodContactOfTheSheetAppliesToEveryComponent() {
		PackagingMaterialData jar = packaging(jarRef);
		jar.setPackagingComponentList(new ArrayList<>(List.of(PackagingComponentListDataItem.build().withMaterial(plastic).withTare(12d, TareUnit.g),
				PackagingComponentListDataItem.build().withMaterial(plastic).withTare(4d, TareUnit.g).withFeatureCode(LID))));
		when(nodeService.getProperty(jarRef, PLMModel.PROP_FOOD_CONTACT)).thenReturn(true);
		withPackaging(PackagingListDataItem.build().withProduct(jarRef).withPkgLevel(PackagingLevel.Primary));

		List<PackagingElement> elements = collector.elementsOf(product);

		assertTrue(elements.get(0).foodContact());
		assertTrue(elements.get(1).foodContact());
	}

	@Test
	public void foodContactOfAComponentStaysItsOwn() {
		PackagingMaterialData jar = packaging(jarRef);
		jar.setPackagingComponentList(new ArrayList<>(
				List.of(PackagingComponentListDataItem.build().withMaterial(plastic).withTare(12d, TareUnit.g).withFoodContact(true),
						PackagingComponentListDataItem.build().withMaterial(plastic).withTare(4d, TareUnit.g).withFeatureCode(LID))));
		withPackaging(PackagingListDataItem.build().withProduct(jarRef).withPkgLevel(PackagingLevel.Primary));

		List<PackagingElement> elements = collector.elementsOf(product);

		assertTrue(elements.get(0).foodContact());
		assertFalse(elements.get(1).foodContact());
	}

	@Test
	public void aReusedPackagingIsLeftOut() {
		packaging(jarRef);
		withPackaging(PackagingListDataItem.build().withProduct(jarRef).withPkgLevel(PackagingLevel.Primary).withIsRecycle(true));

		assertTrue(collector.elementsOf(product).isEmpty());
	}

	@Test
	public void aPackagingKitIsUnfolded() {
		packaging(jarRef);
		PackagingKitData kit = new PackagingKitData();
		kit.setNodeRef(kitRef);
		kit.getPackagingListView().setPackagingList(
				new ArrayList<>(List.of(PackagingListDataItem.build().withProduct(jarRef).withPkgLevel(PackagingLevel.Primary))));
		when(alfrescoRepository.findOne(kitRef)).thenReturn(kit);
		when(nodeService.getType(kitRef)).thenReturn(PLMModel.TYPE_PACKAGINGKIT);
		withPackaging(PackagingListDataItem.build().withProduct(kitRef).withPkgLevel(PackagingLevel.Primary));

		List<PackagingElement> elements = collector.elementsOf(product);

		assertEquals(1, elements.size());
		assertEquals(jarRef, elements.get(0).source());
	}

	@Test
	public void theMaterialsOfAMaterialListBelongToOneContainer() {
		product.setNodeRef(productRef);
		product.setPackMaterialList(new ArrayList<>(
				List.of(PackMaterialListDataItem.build().withMaterial(plastic).withWeight(12d).withPkgLevel(PackagingLevel.Primary),
						PackMaterialListDataItem.build().withMaterial(aluminium).withWeight(1d).withPkgLevel(PackagingLevel.Primary))));

		List<PackagingElement> elements = collector.materialElementsOf(product);

		assertEquals(2, elements.size());
		assertEquals(productRef, elements.get(0).source());
		assertEquals(productRef, elements.get(1).source());
		assertEquals(aluminium, elements.get(1).material());
		assertNull(elements.get(1).featureCode());
	}

	private PackagingComponentListDataItem omitted() {
		PackagingComponentListDataItem component = PackagingComponentListDataItem.build().withMaterial(aluminium).withTare(40d, TareUnit.g);
		component.setDeclType(DeclarationType.Omit);
		return component;
	}

	private PackagingMaterialData packaging(NodeRef nodeRef) {
		PackagingMaterialData packaging = new PackagingMaterialData();
		packaging.setNodeRef(nodeRef);
		when(alfrescoRepository.findOne(nodeRef)).thenReturn(packaging);
		when(nodeService.getType(nodeRef)).thenReturn(PLMModel.TYPE_PACKAGINGMATERIAL);
		return packaging;
	}

	private void withPackaging(PackagingListDataItem line) {
		product.getPackagingListView().setPackagingList(new ArrayList<>(List.of(line)));
	}
}
