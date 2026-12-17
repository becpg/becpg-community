package fr.becpg.repo.web.scripts.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Optional;

import org.alfresco.model.ContentModel;
import org.alfresco.service.namespace.DynamicNamespacePrefixResolver;
import org.alfresco.service.namespace.NamespaceService;
import org.alfresco.service.namespace.QName;
import org.junit.Test;

/**
 * Unit tests of the advanced search criterion of a {@link SearchFacetRequest}.
 */
public class SearchFacetRequestTest {

	private static final String CM = NamespaceService.CONTENT_MODEL_1_0_URI;
	private static final QName MIMETYPE = QName.createQName(CM, "content.mimetype");
	private static final QName SIZE = QName.createQName(CM, "content.size");
	private static final QName PREVIEW_MIMETYPE = QName.createQName(CM, "preview.mimetype");

	private final DynamicNamespacePrefixResolver namespaces = namespaces();

	private static DynamicNamespacePrefixResolver namespaces() {
		DynamicNamespacePrefixResolver resolver = new DynamicNamespacePrefixResolver();
		resolver.registerNamespace(NamespaceService.CONTENT_MODEL_PREFIX, CM);
		return resolver;
	}

	private Optional<String> criterionOf(QName field, FacetKind kind) {
		return new SearchFacetRequest(field, kind, "", 5, 1, List.of()).criterion(namespaces);
	}

	@Test
	public void aFacetOfValuesUsesTheDefaultCriterionOfItsField() {
		assertTrue(criterionOf(ContentModel.PROP_CREATOR, FacetKind.VALUES).isEmpty());
	}

	@Test
	public void aDateFacetIsADateRangeCriterion() {
		assertEquals(Optional.of("prop_cm_created-date-range"), criterionOf(ContentModel.PROP_CREATED, FacetKind.DATE));
	}

	@Test
	public void aSizeFacetIsANumberRangeCriterion() {
		assertEquals(Optional.of("prop_cm_content.size-range"), criterionOf(SIZE, FacetKind.SIZE));
	}

	@Test
	public void theMimetypeOfTheMainContentIsTheMimetypeCriterion() {
		assertEquals(Optional.of("prop_mimetype"), criterionOf(MIMETYPE, FacetKind.MIMETYPE));
		assertTrue(criterionOf(PREVIEW_MIMETYPE, FacetKind.MIMETYPE).isEmpty());
	}
}
