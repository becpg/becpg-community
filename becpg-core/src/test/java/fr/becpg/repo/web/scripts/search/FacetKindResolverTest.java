package fr.becpg.repo.web.scripts.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.alfresco.model.ContentModel;
import org.alfresco.service.cmr.dictionary.AssociationDefinition;
import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.namespace.QName;
import org.junit.Before;
import org.junit.Test;

/**
 * Unit tests of the kinds of facet {@link FacetKindResolver} gives.
 */
public class FacetKindResolverTest {

	private static final String CM = ContentModel.PROP_CONTENT.getNamespaceURI();
	private static final QName MIMETYPE = QName.createQName(CM, "content.mimetype");
	private static final QName SIZE = QName.createQName(CM, "content.size");
	private static final QName FROM = QName.createQName(CM, "from");
	private static final QName NAME_SIZE = QName.createQName(CM, "name.size");
	private static final QName SUPPLIERS = QName.createQName("http://www.bcpg.fr/model/becpg/1.0", "suppliers");

	private final DictionaryService dictionaryService = mock(DictionaryService.class);

	@Before
	public void setUp() {
		property(ContentModel.PROP_CONTENT, DataTypeDefinition.CONTENT);
		property(ContentModel.PROP_NAME, DataTypeDefinition.TEXT);
		property(ContentModel.PROP_CREATED, DataTypeDefinition.DATETIME);
		property(FROM, DataTypeDefinition.DATE);
		when(dictionaryService.getAssociation(SUPPLIERS)).thenReturn(mock(AssociationDefinition.class));
	}

	private void property(QName name, QName dataType) {
		PropertyDefinition property = mock(PropertyDefinition.class);
		DataTypeDefinition dataTypeDefinition = mock(DataTypeDefinition.class);
		when(dataTypeDefinition.getName()).thenReturn(dataType);
		when(property.getDataType()).thenReturn(dataTypeDefinition);
		when(dictionaryService.getProperty(name)).thenReturn(property);
	}

	private Optional<FacetKind> kindOf(QName field) {
		return new FacetKindResolver(dictionaryService, true).kindOf(field);
	}

	@Test
	public void aTextPropertyCountsItsValues() {
		assertEquals(Optional.of(FacetKind.VALUES), kindOf(ContentModel.PROP_NAME));
	}

	@Test
	public void aDateOrDatetimePropertyCountsDateRanges() {
		assertEquals(Optional.of(FacetKind.DATE), kindOf(ContentModel.PROP_CREATED));
		assertEquals(Optional.of(FacetKind.DATE), kindOf(FROM));
	}

	@Test
	public void theContentFieldsCountMimetypesAndSizes() {
		assertEquals(Optional.of(FacetKind.MIMETYPE), kindOf(MIMETYPE));
		assertEquals(Optional.of(FacetKind.SIZE), kindOf(SIZE));
	}

	@Test
	public void aContentPropertyIsCountedOnlyThroughItsFields() {
		assertTrue(kindOf(ContentModel.PROP_CONTENT).isEmpty());
	}

	@Test
	public void aContentFieldOfAPropertyThatHoldsNoContentIsUnknown() {
		assertTrue(kindOf(NAME_SIZE).isEmpty());
	}

	@Test
	public void anAssociationIsCountedOnlyWhenTheIndexCountsIt() {
		assertEquals(Optional.of(FacetKind.VALUES), kindOf(SUPPLIERS));
		assertTrue(new FacetKindResolver(dictionaryService, false).kindOf(SUPPLIERS).isEmpty());
	}
}
