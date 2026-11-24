package fr.becpg.repo.product.formulation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

import fr.becpg.repo.RepoConsts;

/**
 * Unit tests of the normalization of the document type destination path (#38287).
 */
public class DocumentDestinationPathTest {

	private static final String SUPPLIER_DOCUMENTS_FOLDER_NAME = "Documents fournisseur";

	private static final String SUB_FOLDER = "x";

	@Test
	public void testNullPathGivesSupplierDocuments() {
		assertEquals(List.of(RepoConsts.PATH_SUPPLIER_DOCUMENTS), DocumentDestinationPath.of(null).segments());
	}

	@Test
	public void testBlankPathGivesSupplierDocuments() {
		assertEquals(List.of(RepoConsts.PATH_SUPPLIER_DOCUMENTS), DocumentDestinationPath.of("   ").segments());
	}

	@Test
	public void testDotGivesEntityRoot() {
		assertTrue(DocumentDestinationPath.of(".").isEntityRoot());
	}

	@Test
	public void testDotSlashGivesEntityRoot() {
		assertTrue(DocumentDestinationPath.of("./").isEntityRoot());
	}

	@Test
	public void testPathKeyIsKept() {
		DocumentDestinationPath path = DocumentDestinationPath.of(RepoConsts.PATH_SUPPLIER_DOCUMENTS);

		assertFalse(path.isEntityRoot());
		assertEquals(List.of(RepoConsts.PATH_SUPPLIER_DOCUMENTS), path.segments());
	}

	@Test
	public void testLeadingDotSlashAndTrailingSlashAreRemoved() {
		assertEquals(List.of(SUPPLIER_DOCUMENTS_FOLDER_NAME), DocumentDestinationPath.of("./Documents fournisseur/").segments());
	}

	@Test
	public void testSubFolderGivesTwoSegments() {
		assertEquals(List.of(RepoConsts.PATH_SUPPLIER_DOCUMENTS, SUB_FOLDER), DocumentDestinationPath.of("SupplierDocuments/x").segments());
	}

	@Test
	public void testBlanksAndEmptySegmentsAreIgnored() {
		assertEquals(List.of(RepoConsts.PATH_SUPPLIER_DOCUMENTS, SUB_FOLDER),
				DocumentDestinationPath.of("  /SupplierDocuments// x /  ").segments());
	}

	@Test
	public void testParentFolderSegmentIsIgnored() {
		assertEquals(List.of(SUB_FOLDER), DocumentDestinationPath.of("../x").segments());
	}
}
