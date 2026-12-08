/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.report;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.model.PLMModel;
import fr.becpg.model.PackModel;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.PackagingKitData;
import fr.becpg.repo.product.data.PackagingMaterialData;
import fr.becpg.repo.product.data.ProductData;
import fr.becpg.repo.product.data.constraints.PackagingLevel;
import fr.becpg.repo.product.data.productList.PackMaterialListDataItem;
import fr.becpg.repo.product.data.productList.PackagingListDataItem;
import fr.becpg.repo.repository.AlfrescoRepository;

/**
 * Unit tests of {@link CiteoProPackagingCollector}: which packagings the Citeo Pro identification lists.
 *
 * @author matthieu
 */
public class CiteoProPackagingCollectorTest {

	private static final double DELTA = 0.000001d;

	private final NodeRef yogurtRef = new NodeRef("workspace://SpacesStore/yogurt");

	private final NodeRef creamRef = new NodeRef("workspace://SpacesStore/cream");

	private final NodeRef jarRef = new NodeRef("workspace://SpacesStore/jar");

	private final NodeRef palletRef = new NodeRef("workspace://SpacesStore/pallet");

	private final NodeRef filmRef = new NodeRef("workspace://SpacesStore/film");

	private final NodeRef kitRef = new NodeRef("workspace://SpacesStore/kit");

	private final NodeRef wood = new NodeRef("workspace://SpacesStore/wood");

	private final NodeRef steel = new NodeRef("workspace://SpacesStore/steel");

	private AlfrescoRepository<ProductData> alfrescoRepository;

	private NodeService nodeService;

	private CiteoProPackagingCollector collector;

	@SuppressWarnings("unchecked")
	@Before
	public void setUp() {
		alfrescoRepository = mock(AlfrescoRepository.class);
		nodeService = mock(NodeService.class);
		collector = new CiteoProPackagingCollector(alfrescoRepository, nodeService);
		packaging(jarRef);
		packaging(palletRef);
		packaging(filmRef);
	}

	@Test
	public void onlyTheTertiaryPackagingsAreListed() {
		product(yogurtRef, line(jarRef, PackagingLevel.Primary), line(palletRef, PackagingLevel.Tertiary));

		assertEquals(Set.of(palletRef), collector.professionalPackagingsOf(List.of(yogurtRef)).keySet());
	}

	@Test
	public void aPackagingSharedByProductsIsListedOnceWithItsProducts() {
		product(yogurtRef, line(palletRef, PackagingLevel.Tertiary));
		product(creamRef, line(palletRef, PackagingLevel.Tertiary));

		Map<NodeRef, Set<NodeRef>> packagings = collector.professionalPackagingsOf(List.of(yogurtRef, creamRef));

		assertEquals(1, packagings.size());
		assertEquals(Set.of(yogurtRef, creamRef), packagings.get(palletRef));
	}

	@Test
	public void aReusedPackagingIsLeftOut() {
		product(yogurtRef, line(palletRef, PackagingLevel.Tertiary).withIsRecycle(true));

		assertTrue(collector.professionalPackagingsOf(List.of(yogurtRef)).isEmpty());
	}

	@Test
	public void aTertiaryKitIsUnfoldedIntoItsPackagings() {
		PackagingKitData kit = new PackagingKitData();
		kit.setNodeRef(kitRef);
		kit.getPackagingListView().setPackagingList(new ArrayList<>(List.of(line(palletRef, null), line(filmRef, null))));
		when(alfrescoRepository.findOne(kitRef)).thenReturn(kit);
		when(nodeService.getType(kitRef)).thenReturn(PLMModel.TYPE_PACKAGINGKIT);
		product(yogurtRef, line(kitRef, PackagingLevel.Tertiary));

		Map<NodeRef, Set<NodeRef>> packagings = collector.professionalPackagingsOf(List.of(yogurtRef));

		assertEquals(List.of(palletRef, filmRef), new ArrayList<>(packagings.keySet()));
		assertFalse(packagings.containsKey(kitRef));
	}

	@Test
	public void theWeightsAreInKilosByMaterialColumn() {
		when(nodeService.getProperty(wood, PackModel.PROP_PACK_MATERIAL_ECOTAXE_CATEGORY)).thenReturn("7.1");
		when(nodeService.getProperty(steel, PackModel.PROP_PACK_MATERIAL_ECOTAXE_CATEGORY)).thenReturn("1");
		((PackagingMaterialData) alfrescoRepository.findOne(palletRef)).setPackMaterialList(new ArrayList<>(
				List.of(PackMaterialListDataItem.build().withMaterial(wood).withWeight(25000d), PackMaterialListDataItem.build().withMaterial(steel).withWeight(150d))));

		Map<CiteoProMaterialFamily, Double> weights = collector.weightsOf(palletRef);

		assertEquals(25d, weights.get(CiteoProMaterialFamily.WOOD), DELTA);
		assertEquals(0.15d, weights.get(CiteoProMaterialFamily.STEEL), DELTA);
	}

	private void packaging(NodeRef nodeRef) {
		PackagingMaterialData packaging = new PackagingMaterialData();
		packaging.setNodeRef(nodeRef);
		when(alfrescoRepository.findOne(nodeRef)).thenReturn(packaging);
		when(nodeService.getType(nodeRef)).thenReturn(PLMModel.TYPE_PACKAGINGMATERIAL);
	}

	private void product(NodeRef nodeRef, PackagingListDataItem... lines) {
		FinishedProductData product = new FinishedProductData();
		product.setNodeRef(nodeRef);
		product.getPackagingListView().setPackagingList(new ArrayList<>(List.of(lines)));
		when(alfrescoRepository.findOne(nodeRef)).thenReturn(product);
	}

	private PackagingListDataItem line(NodeRef packaging, PackagingLevel level) {
		return PackagingListDataItem.build().withProduct(packaging).withPkgLevel(level);
	}
}
