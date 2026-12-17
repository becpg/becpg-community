package fr.becpg.repo.web.scripts.search;

import java.util.Optional;
import java.util.Set;

import org.alfresco.service.cmr.dictionary.DataTypeDefinition;
import org.alfresco.service.cmr.dictionary.DictionaryService;
import org.alfresco.service.cmr.dictionary.PropertyDefinition;
import org.alfresco.service.namespace.QName;

import fr.becpg.repo.search.ContentAttributeField;

/**
 * Tells how the search counts the facet of a field: the values of a property, the dates of a date property in fixed
 * ranges, the mimetypes or the sizes of a content, the targets of an association when the index counts them.
 *
 * @author matthieu
 */
public class FacetKindResolver {

	private static final Set<QName> DATE_DATA_TYPES = Set.of(DataTypeDefinition.DATE, DataTypeDefinition.DATETIME);

	private final DictionaryService dictionaryService;

	private final boolean countsAssociations;

	/**
	 * <p>Constructor for FacetKindResolver.</p>
	 *
	 * @param dictionaryService reads the property and association definitions
	 * @param countsAssociations whether the search subsystem counts associations, which only the index does
	 */
	public FacetKindResolver(DictionaryService dictionaryService, boolean countsAssociations) {
		this.dictionaryService = dictionaryService;
		this.countsAssociations = countsAssociations;
	}

	/**
	 * Gives how a field is counted.
	 *
	 * @param field the property, association or content field
	 * @return the kind of facet, empty when the field cannot be counted
	 */
	public Optional<FacetKind> kindOf(QName field) {
		PropertyDefinition property = dictionaryService.getProperty(field);
		if (property != null) {
			return kindOfDataType(property.getDataType().getName());
		}
		if (dictionaryService.getAssociation(field) != null) {
			return countsAssociations ? Optional.of(FacetKind.VALUES) : Optional.empty();
		}
		return ContentAttributeField.of(field).filter(contentField -> isContentProperty(contentField.contentProperty())).map(FacetKindResolver::kindOf);
	}

	/**
	 * A content counts through its mimetype or size fields, not as a value of its own.
	 */
	private static Optional<FacetKind> kindOfDataType(QName dataType) {
		if (DataTypeDefinition.CONTENT.equals(dataType)) {
			return Optional.empty();
		}
		return Optional.of(DATE_DATA_TYPES.contains(dataType) ? FacetKind.DATE : FacetKind.VALUES);
	}

	private boolean isContentProperty(QName property) {
		PropertyDefinition definition = dictionaryService.getProperty(property);
		return (definition != null) && DataTypeDefinition.CONTENT.equals(definition.getDataType().getName());
	}

	private static FacetKind kindOf(ContentAttributeField contentField) {
		return contentField.attribute() == ContentAttributeField.Attribute.SIZE ? FacetKind.SIZE : FacetKind.MIMETYPE;
	}
}
