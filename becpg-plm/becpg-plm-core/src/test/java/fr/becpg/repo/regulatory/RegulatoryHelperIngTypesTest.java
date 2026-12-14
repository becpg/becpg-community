package fr.becpg.repo.regulatory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;

import org.alfresco.service.cmr.repository.NodeRef;
import org.junit.Test;

import fr.becpg.repo.product.data.ing.IngItem;
import fr.becpg.repo.product.data.ing.IngTypeItem;
import fr.becpg.repo.product.data.productList.CompoListDataItem;
import fr.becpg.repo.product.data.productList.IngListDataItem;
import fr.becpg.repo.repository.AlfrescoRepository;
import fr.becpg.repo.repository.RepositoryEntity;

/**
 * Unit tests for ingredient type resolution helpers in {@link RegulatoryHelper} and {@link IngItem}.
 */
public class RegulatoryHelperIngTypesTest {

	private static final NodeRef ING_REF = new NodeRef("workspace://SpacesStore/ing-1");
	private static final NodeRef TYPE_A = new NodeRef("workspace://SpacesStore/type-a");
	private static final NodeRef TYPE_B = new NodeRef("workspace://SpacesStore/type-b");
	private static final NodeRef TYPE_C = new NodeRef("workspace://SpacesStore/type-c");

	@Test
	public void normalizeDeduplicatesSortsAndSkipsNulls() {
		List<NodeRef> normalized = RegulatoryHelper.normalizeIngTypes(Arrays.asList(TYPE_B, null, TYPE_A, TYPE_B));
		assertEquals(List.of(TYPE_A, TYPE_B), normalized);
	}

	@Test
	public void compoListOverrideTakesPrecedenceOverIngList() {
		CompoListDataItem compo = CompoListDataItem.build().withIngTypes(List.of(TYPE_C));
		IngListDataItem ing = IngListDataItem.build().withIngTypes(List.of(TYPE_A));

		assertEquals(List.of(TYPE_C), RegulatoryHelper.resolveEffectiveIngTypes(compo, ing));
	}

	@Test
	public void ingListUsedWhenCompoListHasNoOverride() {
		CompoListDataItem compo = CompoListDataItem.build();
		IngListDataItem ing = IngListDataItem.build().withIngTypes(List.of(TYPE_B, TYPE_A));

		assertEquals(List.of(TYPE_A, TYPE_B), RegulatoryHelper.resolveEffectiveIngTypes(compo, ing));
	}

	@Test
	@SuppressWarnings("unchecked")
	public void extractIngTypeNodeRefsFallsBackToPrimaryIngType() {
		AlfrescoRepository<RepositoryEntity> repo = mock(AlfrescoRepository.class);
		IngTypeItem primary = new IngTypeItem();
		primary.setNodeRef(TYPE_A);
		IngItem ingItem = new IngItem();
		ingItem.setNodeRef(ING_REF);
		ingItem.setIngType(primary);
		when(repo.findOne(ING_REF)).thenReturn(ingItem);

		IngListDataItem line = IngListDataItem.build().withIngredient(ING_REF);

		assertEquals(List.of(TYPE_A), RegulatoryHelper.extractIngTypeNodeRefs(line, repo));
	}

	@Test
	public void ingItemGetAllIngTypesMergesPrimaryAndAllowedWithoutDuplicates() {
		IngTypeItem primary = new IngTypeItem();
		primary.setNodeRef(TYPE_A);
		IngItem ingItem = new IngItem();
		ingItem.setIngType(primary);
		ingItem.setIngTypes(List.of(TYPE_B, TYPE_A, TYPE_C));

		assertEquals(List.of(TYPE_A, TYPE_B, TYPE_C), ingItem.getAllIngTypes());
	}

	@Test
	public void emptyInputsReturnEmptyLists() {
		assertTrue(RegulatoryHelper.normalizeIngTypes(null).isEmpty());
		assertTrue(RegulatoryHelper.resolveEffectiveIngTypes((CompoListDataItem) null, null).isEmpty());
	}

}
