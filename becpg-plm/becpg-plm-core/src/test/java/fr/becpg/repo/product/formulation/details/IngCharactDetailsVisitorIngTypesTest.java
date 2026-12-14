package fr.becpg.repo.product.formulation.details;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Set;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Test;

import fr.becpg.repo.product.data.CharactDetails;
import fr.becpg.repo.product.data.FinishedProductData;
import fr.becpg.repo.product.data.RawMaterialData;
import fr.becpg.repo.product.data.productList.IngListDataItem;

/**
 * Unit tests for ingredient type filtering in {@link IngCharactDetailsVisitor}.
 */
public class IngCharactDetailsVisitorIngTypesTest {

	private static final NodeRef ING_BENZYL = new NodeRef("workspace://SpacesStore/ing-benzyl");
	private static final NodeRef TYPE_FLAVORING = new NodeRef("workspace://SpacesStore/type-flavoring");
	private static final NodeRef TYPE_CARRIER = new NodeRef("workspace://SpacesStore/type-carrier");

	@Test
	public void visitsOnlyPartItemsMatchingRequestedIngTypes() {
		IngCharactDetailsVisitor visitor = new IngCharactDetailsVisitor();
		CharactDetailsVisitorContext context = new CharactDetailsVisitorContext(
				new FinishedProductData(), 1, new CharactDetails(List.of(ING_BENZYL)));
		context.getTargetIngTypesByIng().put(ING_BENZYL, Set.of(List.of(TYPE_FLAVORING)));

		IngListDataItem matching = IngListDataItem.build().withIngredient(ING_BENZYL).withIngTypes(List.of(TYPE_FLAVORING));
		IngListDataItem nonMatching = IngListDataItem.build().withIngredient(ING_BENZYL).withIngTypes(List.of(TYPE_CARRIER));

		assertTrue(visitor.shouldVisitPartItem(context, new RawMaterialData(), matching));
		assertFalse(visitor.shouldVisitPartItem(context, new RawMaterialData(), nonMatching));
	}

	@Test
	public void compoListOverrideInContextTakesPrecedenceWhenFilteringDetails() {
		IngCharactDetailsVisitor visitor = new IngCharactDetailsVisitor();
		CharactDetailsVisitorContext context = new CharactDetailsVisitorContext(
				new FinishedProductData(), 1, new CharactDetails(List.of(ING_BENZYL)));
		context.getTargetIngTypesByIng().put(ING_BENZYL, Set.of(List.of(TYPE_CARRIER)));
		context.setCurrentCompoIngTypes(List.of(TYPE_CARRIER));

		IngListDataItem lineWithDifferentType = IngListDataItem.build().withIngredient(ING_BENZYL).withIngTypes(List.of(TYPE_FLAVORING));

		assertTrue(visitor.shouldVisitPartItem(context, new RawMaterialData(), lineWithDifferentType));
	}

}
