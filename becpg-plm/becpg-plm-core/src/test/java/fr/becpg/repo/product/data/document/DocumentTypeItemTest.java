package fr.becpg.repo.product.data.document;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/**
 * Unit tests of the linked entity types of a document type, as loaded from an imported document type (#38287).
 */
public class DocumentTypeItemTest {

	private static final String RAW_MATERIAL = "bcpg:rawMaterial";

	private static final String PACKAGING_MATERIAL = "bcpg:packagingMaterial";

	private static final String EMPTY_CELL = "";

	@Test
	public void testEmptyImportedCellGivesNoLinkedType() {
		DocumentTypeItem documentType = new DocumentTypeItem();
		documentType.setLinkedTypes(List.of(EMPTY_CELL));

		assertTrue(documentType.getLinkedTypes().isEmpty());
	}

	@Test
	public void testEmptyImportedCellDoesNotSynchroniseTheType() {
		DocumentTypeItem documentType = new DocumentTypeItem();
		documentType.setLinkedTypes(List.of(EMPTY_CELL));

		assertFalse(documentType.isSynchronisedDocumentType());
	}

	@Test
	public void testLinkedTypesAreTrimmedAndBlanksDropped() {
		DocumentTypeItem documentType = new DocumentTypeItem();
		documentType.setLinkedTypes(Arrays.asList(RAW_MATERIAL, " " + PACKAGING_MATERIAL, "  ", null));

		assertEquals(List.of(RAW_MATERIAL, PACKAGING_MATERIAL), documentType.getLinkedTypes());
	}

	@Test
	public void testLinkedTypeSynchronisesTheType() {
		DocumentTypeItem documentType = DocumentTypeItem.builder().withLinkedTypes(List.of(RAW_MATERIAL));

		assertTrue(documentType.isSynchronisedDocumentType());
	}

	@Test
	public void testNullLinkedTypesStayNull() {
		DocumentTypeItem documentType = new DocumentTypeItem();
		documentType.setLinkedTypes(null);

		assertNull(documentType.getLinkedTypes());
	}
}
