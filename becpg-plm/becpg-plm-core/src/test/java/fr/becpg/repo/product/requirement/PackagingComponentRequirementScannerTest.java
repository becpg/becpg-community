/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.requirement;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Locale;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.repository.AssociationRef;
import org.alfresco.service.cmr.repository.MLText;
import org.alfresco.service.cmr.repository.NodeRef;
import org.alfresco.service.cmr.repository.NodeService;
import org.alfresco.service.namespace.QName;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.model.BeCPGModel;
import fr.becpg.model.PLMModel;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.PackagingMaterialData;
import fr.becpg.repo.product.data.ProductSpecificationData;
import fr.becpg.repo.product.data.constraints.DeclarationType;
import fr.becpg.repo.product.data.constraints.TareUnit;
import fr.becpg.repo.product.data.productList.PackagingComponentListDataItem;
import fr.becpg.repo.regulatory.RequirementDataType;
import fr.becpg.repo.regulatory.RequirementListDataItem;
import fr.becpg.repo.regulatory.RequirementType;

/**
 * Unit tests for {@link PackagingComponentRequirementScanner}.
 *
 * @author matthieu
 */
public class PackagingComponentRequirementScannerTest {

	private static final NodeRef PACK_NODE = new NodeRef("workspace://SpacesStore/primary-pack");

	private static final NodeRef PET = new NodeRef("workspace://SpacesStore/mat-pet");

	private static final NodeRef PP = new NodeRef("workspace://SpacesStore/mat-pp");

	private static final NodeRef USAGE_COS = new NodeRef("workspace://SpacesStore/usage-cos");

	private static final NodeRef USAGE_AMM = new NodeRef("workspace://SpacesStore/usage-amm");

	private static final NodeRef EUROPE = new NodeRef("workspace://SpacesStore/country-europe");

	private static final NodeRef BOTTLE_PACK = new NodeRef("workspace://SpacesStore/bottle-pack");

	private static final String CAP = "Cap/bouchon";

	private static final NodeRef SPEC_NODE = new NodeRef("workspace://SpacesStore/spec-caps");

	private NodeService nodeService;

	private PackagingComponentRequirementScanner scanner;

	@Before
	public void setUp() {
		nodeService = mock(NodeService.class);
		when(nodeService.getProperty(PACK_NODE, ContentModel.PROP_NAME)).thenReturn("Primary pack");
		when(nodeService.getProperty(PET, BeCPGModel.PROP_LV_VALUE)).thenReturn("PET");
		when(nodeService.getProperty(PP, BeCPGModel.PROP_LV_VALUE)).thenReturn("PP");

		scanner = new PackagingComponentRequirementScanner() {
			@Override
			protected MLText message(String key, Object... arguments) {
				StringBuilder text = new StringBuilder(key);
				for (Object arg : arguments) {
					text.append('|').append(arg);
				}
				return new MLText(Locale.ENGLISH, text.toString());
			}
		};
		scanner.setMlNodeService(nodeService);
	}

	@Test
	public void raisesForbiddenWhenComponentBelowMinimumAndPassesCompliantComponent() {
		PackagingMaterialData packaging = packaging(
				PackagingComponentListDataItem.build().withComponent("Bottle").withMaterial(PET)
						.withTare(20d, TareUnit.g).withRecycledPerc(30d).withFoodContact(true),
				PackagingComponentListDataItem.build().withComponent("Cap").withMaterial(PP)
						.withTare(10d, TareUnit.g).withRecycledPerc(5d).withFoodContact(true));

		ProductSpecificationData spec = ProductSpecificationData.build().withName("PPWR COS");
		spec.setPackagingComponentList(List.of(
				PackagingComponentListDataItem.build().withComponent("Bottle").withMaterial(PET).withFoodContact(true)
						.withRecycledPerc(30d).withRegulatoryType(RequirementType.Forbidden),
				PackagingComponentListDataItem.build().withComponent("Cap").withMaterial(PP).withFoodContact(true)
						.withRecycledPerc(10d).withRegulatoryType(RequirementType.Forbidden)));

		List<RequirementListDataItem> results = scanner.checkRequirements(packaging, List.of(spec));

		assertEquals(1, results.size());
		RequirementListDataItem req = results.get(0);
		assertEquals(RequirementType.Forbidden, req.getReqType());
		assertEquals(RequirementDataType.Packaging, req.getReqDataType());
		assertTrue(req.getReqMessage().contains("Primary pack / Cap"));
		assertTrue(req.getReqMessage().contains("5.0|10.0"));
		assertEquals(List.of(PACK_NODE), req.getSources());
	}

	@Test
	public void exemptsComponentsLighterThanMinWeightShare() {
		PackagingMaterialData packaging = packaging(
				PackagingComponentListDataItem.build().withComponent("Bottle").withMaterial(PET)
						.withTare(98d, TareUnit.g).withPerc(98d).withRecycledPerc(30d).withFoodContact(true),
				PackagingComponentListDataItem.build().withComponent("Label").withMaterial(PP)
						.withTare(2d, TareUnit.g).withPerc(2d).withFoodContact(false));

		ProductSpecificationData spec = ProductSpecificationData.build().withName("PPWR");
		spec.setPackagingComponentList(List.of(
				PackagingComponentListDataItem.build().withMaterial(PP).withRecycledPerc(35d).withPerc(5d)));

		List<RequirementListDataItem> results = scanner.checkRequirements(packaging, List.of(spec));

		assertTrue(results.isEmpty());
	}

	@Test
	public void raisesToleratedWhenRecycledRateIsNotStatedAndAboveMinWeightShare() {
		PackagingMaterialData packaging = packaging(
				PackagingComponentListDataItem.build().withComponent("Box").withMaterial(PP)
						.withTare(20d, TareUnit.g).withFoodContact(false));

		ProductSpecificationData spec = ProductSpecificationData.build().withName("PPWR");
		spec.setPackagingComponentList(List.of(
				PackagingComponentListDataItem.build().withMaterial(PP).withRecycledPerc(35d).withPerc(5d)));

		List<RequirementListDataItem> results = scanner.checkRequirements(packaging, List.of(spec));

		assertEquals(1, results.size());
		assertEquals(RequirementType.Tolerated, results.get(0).getReqType());
		assertTrue(results.get(0).getReqMessage().startsWith(PackagingComponentRequirementScanner.MESSAGE_NOT_STATED));
	}

	@Test
	public void inheritsSheetFoodContactAndSkipsOmittedComponents() {
		when(nodeService.getProperty(PACK_NODE, PLMModel.PROP_FOOD_CONTACT)).thenReturn(Boolean.TRUE);
		PackagingComponentListDataItem cap = PackagingComponentListDataItem.build().withComponent("Cap").withMaterial(PP)
				.withTare(10d, TareUnit.g).withRecycledPerc(5d);
		PackagingComponentListDataItem omitted = PackagingComponentListDataItem.build().withComponent("Crate").withMaterial(PP)
				.withTare(100d, TareUnit.g).withRecycledPerc(0d);
		omitted.setDeclType(DeclarationType.Omit);
		PackagingMaterialData packaging = packaging(cap, omitted);

		ProductSpecificationData spec = ProductSpecificationData.build().withName("PPWR");
		spec.setPackagingComponentList(List.of(
				PackagingComponentListDataItem.build().withMaterial(PP).withFoodContact(true).withRecycledPerc(10d)));

		List<RequirementListDataItem> results = scanner.checkRequirements(packaging, List.of(spec));

		assertEquals(1, results.size());
		assertTrue(results.get(0).getReqMessage().contains("Primary pack / Cap"));
	}

	@Test
	public void respectsRegulatoryUsageFilteringAndCustomMessage() {
		PackagingMaterialData packaging = packaging(
				PackagingComponentListDataItem.build().withComponent("Cap").withMaterial(PP)
						.withTare(20d, TareUnit.g).withRecycledPerc(0d).withFoodContact(true));
		packaging.setRegulatoryUsagesRef(List.of(USAGE_AMM));

		MLText customMsg = new MLText(Locale.ENGLISH, "Cap rejected");
		ProductSpecificationData spec = ProductSpecificationData.build().withName("PPWR");
		spec.setPackagingComponentList(List.of(
				PackagingComponentListDataItem.build().withMaterial(PP).withFoodContact(true).withRecycledPerc(10d)
						.withRegulatoryUsagesRef(List.of(USAGE_COS)).withRegulatoryMessage(customMsg)));

		assertTrue(scanner.checkRequirements(packaging, List.of(spec)).isEmpty());

		packaging.setRegulatoryUsagesRef(List.of(USAGE_COS));
		List<RequirementListDataItem> results = scanner.checkRequirements(packaging, List.of(spec));
		assertEquals(1, results.size());
		assertEquals("Cap rejected", results.get(0).getReqMessage());
	}

	@Test
	public void raisesForbiddenWhenRuleForbidsMaterialWithoutRecycledThreshold() {
		PackagingMaterialData packaging = packaging(
				PackagingComponentListDataItem.build().withComponent("Cap").withMaterial(PP)
						.withTare(10d, TareUnit.g).withRecycledPerc(50d).withFoodContact(true));

		ProductSpecificationData spec = ProductSpecificationData.build().withName("No PP caps");
		spec.setPackagingComponentList(List.of(
				PackagingComponentListDataItem.build().withComponent("Cap").withMaterial(PP)
						.withRegulatoryType(RequirementType.Forbidden)));

		List<RequirementListDataItem> results = scanner.checkRequirements(packaging, List.of(spec));

		assertEquals(1, results.size());
		assertTrue(results.get(0).getReqMessage().startsWith(PackagingComponentRequirementScanner.MESSAGE_FORBIDDEN));
	}

	@Test
	public void raisesOnFinishedProductComponentsMatchingItsOwnUsagesAndCountries() {
		when(nodeService.getProperty(BOTTLE_PACK, ContentModel.PROP_NAME)).thenReturn("Cosmetic bottle");
		FinishedProductData product = finishedProduct(formulatedLine(CAP, 2d, 0d), formulatedLine("Bottle", 18d, 50d));
		ProductSpecificationData spec = minimumRecycledCapSpecification();

		List<RequirementListDataItem> results = scanner.checkRequirements(product, List.of(spec));

		assertEquals(1, results.size());
		assertEquals(RequirementType.Forbidden, results.get(0).getReqType());
		assertTrue(results.get(0).getReqMessage().contains("Cosmetic bottle / " + CAP));
		assertEquals(List.of(BOTTLE_PACK), results.get(0).getSources());
	}

	@Test
	public void skipsFinishedProductOutsideTheUsagesOfTheSpecification() {
		FinishedProductData product = finishedProduct(formulatedLine(CAP, 2d, 0d), formulatedLine("Bottle", 18d, 50d));
		product.setRegulatoryUsagesRef(List.of(USAGE_AMM));

		assertTrue(scanner.checkRequirements(product, List.of(minimumRecycledCapSpecification())).isEmpty());
	}

	@Test
	public void readsTheRecycledRateOfTheSpecificationAsAMinimum() {
		FinishedProductData product = finishedProduct(formulatedLine(CAP, 2d, 12d), formulatedLine("Bottle", 18d, 50d));

		assertTrue(scanner.checkRequirements(product, List.of(minimumRecycledCapSpecification())).isEmpty());
	}

	@Test
	public void exemptsComponentsBelowTheWeightShareOfTheSpecification() {
		FinishedProductData product = finishedProduct(formulatedLine(CAP, 2d, 0d), formulatedLine("Bottle", 98d, 50d));

		assertTrue(scanner.checkRequirements(product, List.of(minimumRecycledCapSpecification())).isEmpty());
	}

	@Test
	public void readsAnUntickedContactBoxAsAnyContact() {
		PackagingMaterialData packaging = packaging(
				PackagingComponentListDataItem.build().withComponent("Cap").withMaterial(PP)
						.withTare(10d, TareUnit.g).withRecycledPerc(0d).withFoodContact(true));
		ProductSpecificationData spec = ProductSpecificationData.build().withName("PPWR");
		spec.setPackagingComponentList(List.of(
				PackagingComponentListDataItem.build().withMaterial(PP).withFoodContact(false).withRecycledPerc(10d)));

		assertEquals(1, scanner.checkRequirements(packaging, List.of(spec)).size());
	}

	@Test
	public void leavesToThePackagingARequirementItRaisesForTheSameSpecification() {
		FinishedProductData product = finishedProduct(formulatedLine(CAP, 2d, 0d), formulatedLine("Bottle", 18d, 50d));
		ProductSpecificationData spec = minimumRecycledCapSpecification();
		linkTargets(BOTTLE_PACK, PLMModel.ASSOC_PRODUCT_SPECIFICATIONS, SPEC_NODE);
		linkTargets(BOTTLE_PACK, PLMModel.ASSOC_REGULATORY_COUNTRIES, EUROPE);

		linkTargets(BOTTLE_PACK, PLMModel.ASSOC_REGULATORY_USAGE_REF, USAGE_AMM);
		assertEquals(1, scanner.checkRequirements(product, List.of(spec)).size());

		linkTargets(BOTTLE_PACK, PLMModel.ASSOC_REGULATORY_USAGE_REF, USAGE_COS);
		assertTrue(scanner.checkRequirements(product, List.of(spec)).isEmpty());
	}

	private void linkTargets(NodeRef source, QName assocQName, NodeRef target) {
		when(nodeService.getTargetAssocs(source, assocQName)).thenReturn(List.of(new AssociationRef(source, assocQName, target)));
	}

	private ProductSpecificationData minimumRecycledCapSpecification() {
		ProductSpecificationData spec = ProductSpecificationData.build().withName("Caps Europe cosmetics");
		spec.setNodeRef(SPEC_NODE);
		spec.setPackagingComponentList(List.of(PackagingComponentListDataItem.build().withComponent(CAP).withMaterial(PP)
				.withFoodContact(true).withRecycledPerc(10d).withPerc(5d).withRegulatoryType(RequirementType.Forbidden)
				.withRegulatoryCountriesRef(List.of(EUROPE)).withRegulatoryUsagesRef(List.of(USAGE_COS))));
		return spec;
	}

	private FinishedProductData finishedProduct(PackagingComponentListDataItem... lines) {
		FinishedProductData product = new FinishedProductData();
		product.setNodeRef(new NodeRef("workspace://SpacesStore/finished-product"));
		product.setName("Night cream");
		product.setRegulatoryUsagesRef(List.of(USAGE_COS));
		product.setRegulatoryCountriesRef(List.of(EUROPE));
		product.setPackagingComponentList(List.of(lines));
		return product;
	}

	private PackagingComponentListDataItem formulatedLine(String component, double grams, double recycledPerc) {
		PackagingComponentListDataItem line = PackagingComponentListDataItem.build().withComponent(component).withMaterial(PP)
				.withTare(grams, TareUnit.g).withRecycledPerc(recycledPerc).withFoodContact(true);
		line.setProduct(BOTTLE_PACK);
		return line;
	}

	private PackagingMaterialData packaging(PackagingComponentListDataItem... items) {
		PackagingMaterialData packaging = new PackagingMaterialData();
		packaging.setNodeRef(PACK_NODE);
		packaging.setName("Primary pack");
		packaging.setPackagingComponentList(List.of(items));
		return packaging;
	}
}
