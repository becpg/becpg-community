/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Test;

import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.PackagingMaterialData;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.constraints.TareUnit;
import fr.becpg.repo.product.data.productList.PackagingComponentListDataItem;

/**
 * Unit tests for {@link PackagingComponentFormulationHandler}, focusing on weight share
 * computation ({@code pack:pclPerc}) across declared and omitted components.
 *
 * @author matthieu
 */
public class PackagingComponentFormulationHandlerTest {

	private static final NodeRef PET = new NodeRef("workspace://SpacesStore/pet-mat");

	private static final NodeRef PP = new NodeRef("workspace://SpacesStore/pp-mat");

	private final PackagingComponentFormulationHandler handler = new PackagingComponentFormulationHandler();

	@Test
	public void computesWeightShareForEachDeclaredComponent() {
		PackagingComponentListDataItem bottle = PackagingComponentListDataItem.build()
				.withComponent("Bottle").withMaterial(PET).withTare(80d, TareUnit.g).withRecycledPerc(30d);
		PackagingComponentListDataItem cap = PackagingComponentListDataItem.build()
				.withComponent("Cap").withMaterial(PP).withTare(20d, TareUnit.g).withRecycledPerc(10d);

		PackagingMaterialData packaging = new PackagingMaterialData();
		packaging.setName("Primary pack");
		packaging.setPackagingComponentList(List.of(bottle, cap));

		handler.process(packaging);

		assertEquals(80d, bottle.getPerc(), 0.001d);
		assertEquals(20d, cap.getPerc(), 0.001d);
	}

	@Test
	public void omitsExcludedComponentsFromWeightShareAndClearsTheirPerc() {
		PackagingComponentListDataItem bottle = PackagingComponentListDataItem.build()
				.withComponent("Bottle").withMaterial(PET).withTare(100d, TareUnit.g);
		PackagingComponentListDataItem crate = PackagingComponentListDataItem.build()
				.withComponent("Crate").withMaterial(PP).withTare(400d, TareUnit.g).withPerc(50d);
		crate.setDeclType(DeclarationType.Omit);

		PackagingMaterialData packaging = new PackagingMaterialData();
		packaging.setName("Returnable pack");
		packaging.setPackagingComponentList(List.of(bottle, crate));

		handler.process(packaging);

		assertEquals(100d, bottle.getPerc(), 0.001d);
		assertNull(crate.getPerc());
	}

	@Test
	public void leavesTheComponentsListedOnAFinishedProductToItsOwnFormulation() {
		PackagingComponentListDataItem cap = PackagingComponentListDataItem.build()
				.withComponent("Cap").withMaterial(PP).withTare(20d, TareUnit.g).withPerc(10d);

		FinishedProductData product = new FinishedProductData();
		product.setName("Night cream");
		product.setPackagingComponentList(List.of(cap));

		handler.process(product);

		assertEquals(10d, cap.getPerc(), 0.001d);
		assertNull(product.getTare());
	}

	@Test
	public void leavesWeightShareNullWhenTotalWeightIsZero() {
		PackagingComponentListDataItem label = PackagingComponentListDataItem.build()
				.withComponent("Label").withMaterial(PP).withTare(0d, TareUnit.g);

		PackagingMaterialData packaging = new PackagingMaterialData();
		packaging.setName("Empty pack");
		packaging.setPackagingComponentList(List.of(label));

		handler.process(packaging);

		assertNull(label.getPerc());
	}
}
