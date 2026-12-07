/*
 *  Copyright (C) 2010-2026 beCPG. All rights reserved.
 */
package fr.becpg.repo.product.formulation;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Before;
import org.junit.Test;

import fr.becpg.repo.product.data.productList.LabelClaimListDataItem;

/**
 * Unit tests for {@link LabelClaimFormulationHandler#synchronizeTemplate}.
 */
public class LabelClaimFormulationHandlerTest {

	private static final NodeRef CLAIM_A = new NodeRef("workspace://SpacesStore/claim-a");
	private static final NodeRef CLAIM_B = new NodeRef("workspace://SpacesStore/claim-b");
	private static final NodeRef CLAIM_C = new NodeRef("workspace://SpacesStore/claim-c");
	private static final NodeRef CLAIM_D = new NodeRef("workspace://SpacesStore/claim-d");
	private static final NodeRef CLAIM_MANUAL = new NodeRef("workspace://SpacesStore/claim-manual");

	private LabelClaimFormulationHandler handler;

	@Before
	public void setUp() {
		handler = new LabelClaimFormulationHandler();
	}

	@Test
	public void sortsProductClaimsUsingTemplateOrderAndPowerOfTen() {
		List<LabelClaimListDataItem> templateClaims = List.of(
				claimItem(CLAIM_C, 1),
				claimItem(CLAIM_A, 2),
				claimItem(CLAIM_B, 3));
		List<LabelClaimListDataItem> productClaims = new ArrayList<>(List.of(
				claimItem(CLAIM_A, 1),
				claimItem(CLAIM_B, 2),
				claimItem(CLAIM_C, 3)));

		handler.synchronizeTemplate(templateClaims, productClaims, 2, false);

		assertEquals(Integer.valueOf(200), sortOf(productClaims, CLAIM_A));
		assertEquals(Integer.valueOf(300), sortOf(productClaims, CLAIM_B));
		assertEquals(Integer.valueOf(100), sortOf(productClaims, CLAIM_C));
	}

	@Test
	public void emptySpecificationListPreservesTemplateOrder() {
		List<LabelClaimListDataItem> templateClaims = List.of(
				claimItem(CLAIM_C, 1),
				claimItem(CLAIM_A, 2),
				claimItem(CLAIM_B, 3));
		List<LabelClaimListDataItem> productClaims = new ArrayList<>(List.of(
				claimItem(CLAIM_A, 1),
				claimItem(CLAIM_B, 2),
				claimItem(CLAIM_C, 3)));

		handler.synchronizeTemplate(templateClaims, productClaims, 2, false);
		handler.synchronizeTemplate(new ArrayList<>(), productClaims, 3, true);

		assertEquals(Integer.valueOf(100), sortOf(productClaims, CLAIM_C));
		assertEquals(Integer.valueOf(200), sortOf(productClaims, CLAIM_A));
		assertEquals(Integer.valueOf(300), sortOf(productClaims, CLAIM_B));
	}

	@Test
	public void partialSpecificationOnlyReordersItsOwnClaims() {
		List<LabelClaimListDataItem> templateClaims = List.of(
				claimItem(CLAIM_C, 1),
				claimItem(CLAIM_A, 2),
				claimItem(CLAIM_B, 3));
		List<LabelClaimListDataItem> specClaims = List.of(
				claimItem(CLAIM_B, 1),
				claimItem(CLAIM_D, 2));
		List<LabelClaimListDataItem> productClaims = new ArrayList<>(List.of(
				claimItem(CLAIM_A, 1),
				claimItem(CLAIM_B, 2),
				claimItem(CLAIM_C, 3)));

		handler.synchronizeTemplate(templateClaims, productClaims, 2, false);
		handler.synchronizeTemplate(specClaims, productClaims, 3, true);

		assertEquals(4, productClaims.size());
		assertEquals(Integer.valueOf(100), sortOf(productClaims, CLAIM_C));
		assertEquals(Integer.valueOf(200), sortOf(productClaims, CLAIM_A));
		assertEquals(Integer.valueOf(1000), sortOf(productClaims, CLAIM_B));
		assertEquals(Integer.valueOf(2000), sortOf(productClaims, CLAIM_D));
	}

	@Test
	public void manualClaimIsNumberedAfterPreviousTemplateClaim() {
		List<LabelClaimListDataItem> templateClaims = List.of(
				claimItem(CLAIM_C, 1),
				claimItem(CLAIM_A, 2));
		List<LabelClaimListDataItem> productClaims = new ArrayList<>(List.of(
				claimItem(CLAIM_C, 1),
				claimItem(CLAIM_MANUAL, 99),
				claimItem(CLAIM_A, 2)));

		handler.synchronizeTemplate(templateClaims, productClaims, 2, false);

		assertEquals(Integer.valueOf(100), sortOf(productClaims, CLAIM_C));
		assertEquals(Integer.valueOf(101), sortOf(productClaims, CLAIM_MANUAL));
		assertEquals(Integer.valueOf(200), sortOf(productClaims, CLAIM_A));
	}

	@Test
	public void highSortExponentIsCappedWithoutIntegerOverflow() {
		List<LabelClaimListDataItem> specClaims = List.of(claimItem(CLAIM_A, 2));
		List<LabelClaimListDataItem> productClaims = new ArrayList<>(List.of(claimItem(CLAIM_A, 1)));

		handler.synchronizeTemplate(specClaims, productClaims, 15, true);

		assertEquals(Integer.valueOf(2_000_000), sortOf(productClaims, CLAIM_A));
	}

	private LabelClaimListDataItem claimItem(NodeRef claimRef, Integer sort) {
		LabelClaimListDataItem item = new LabelClaimListDataItem();
		item.setLabelClaim(claimRef);
		item.setSort(sort);
		return item;
	}

	private Integer sortOf(List<LabelClaimListDataItem> items, NodeRef claimRef) {
		for (LabelClaimListDataItem item : items) {
			if (claimRef.equals(item.getLabelClaim())) {
				return item.getSort();
			}
		}
		return null;
	}
}
